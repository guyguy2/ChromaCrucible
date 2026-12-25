package com.happypuppy.chromacrucible

import com.happypuppy.chromacrucible.platform.HapticKind
import com.happypuppy.chromacrucible.platform.PlatformBridge
import com.happypuppy.chromacrucible.platform.SafeAreaInsets
import com.happypuppy.chromacrucible.sim.CampaignResumeSnapshot
import com.happypuppy.chromacrucible.sim.CrucibleEngine
import com.happypuppy.chromacrucible.sim.CrucibleSaveCodec
import com.happypuppy.chromacrucible.sim.CrucibleSaveData
import com.happypuppy.chromacrucible.sim.PresetMode
import com.happypuppy.chromacrucible.sim.SanctuarySeal
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromaCrucibleGdxGameLifecycleTest {

    private class CountingPlatformBridge(
        var reducedMotionValue: Boolean = false,
    ) : PlatformBridge {
        var refreshMetricsCalls: Int = 0
        var reducedMotionCalls: Int = 0

        override val appVersionName: String = "1.0.0"
        override val appVersionCode: Int = 1
        override val privacyPolicyUrl: String = "https://example.invalid/privacy"
        override val rateAppSubtitle: String = "Rate"

        override fun gdxUnitsPerDp(): Float = 1f
        override fun safeAreaInsets(): SafeAreaInsets = SafeAreaInsets()
        override fun isSystemReducedMotion(): Boolean {
            reducedMotionCalls++
            return reducedMotionValue
        }

        override fun refreshMetrics() {
            refreshMetricsCalls++
        }

        override fun vibrate(kind: HapticKind) = Unit
        override fun openStoreReview() = Unit
        override fun openPrivacyPolicy() = Unit
        override fun onFirstFrameRendered() = Unit
    }

    private fun resolveCoreSource(relativePath: String): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val direct = File(cwd, relativePath)
        return if (direct.exists()) direct else File(cwd, "core/$relativePath")
    }

    @Test
    fun resizeBeforeCreate_doesNotThrow() {
        // gdx-backend-robovm invokes resize() via IOSUIViewController.viewDidLayoutSubviews
        // during UIWindow.setRootViewController(), before ApplicationAdapter.create() runs.
        val game = ChromaCrucibleGdxGame()
        game.resize(874, 402)
    }

    @Test
    fun reducedMotionAndMetricsRefreshOnLifecycleBoundariesNotPerFrameRender() {
        val bridge = CountingPlatformBridge(reducedMotionValue = false)
        val game = ChromaCrucibleGdxGame(platformBridge = bridge)

        game.syncPlatformReducedMotion()
        assertEquals(0, bridge.refreshMetricsCalls)
        assertEquals(1, bridge.reducedMotionCalls)

        bridge.reducedMotionValue = true
        game.resume()
        assertEquals(1, bridge.refreshMetricsCalls)
        assertEquals(2, bridge.reducedMotionCalls)

        val source = resolveCoreSource(
            "src/main/kotlin/com/happypuppy/chromacrucible/ChromaCrucibleGdxGame.kt",
        ).readText()
        val renderStart = source.indexOf("override fun render()")
        val pauseStart = source.indexOf("override fun pause()", startIndex = renderStart)
        assertTrue("Expected render() method in ChromaCrucibleGdxGame.kt", renderStart >= 0 && pauseStart > renderStart)
        val renderBody = source.substring(renderStart, pauseStart)
        assertFalse(
            "render() must not call platformBridge.isSystemReducedMotion() per frame",
            renderBody.contains("platformBridge.isSystemReducedMotion()"),
        )
        assertFalse(
            "render() must not call audio.applySettings per frame",
            renderBody.contains("audio.applySettings"),
        )
    }

    @Test
    fun campaignResumeSnapshotPersistsWhilePausedAndOverwritesStaleSnapshotOnRestart() {
        val engine = CrucibleEngine(4242L)
        val priorSnapshot = CampaignResumeSnapshot(
            realmId = 4,
            presetMode = PresetMode.CLASSIC_BOUNCE,
            score = 12_500,
            integrity = 2,
            maxIntegrity = 4,
            sealsMask = SanctuarySeal.RETAIN_THRUST.bit or SanctuarySeal.EXTRA_INTEGRITY.bit,
            blastCharges = 2,
            maxBlastCharges = 4,
            campaignElapsedMs = 185_000L,
        )
        engine.startCampaign(PresetMode.MODERN_TOUCH, resumeSnapshot = priorSnapshot)
        engine.pauseIfPlaying()

        val pausedSnap = engine.buildResumeSnapshot()
        assertNotNull("Paused campaign must still produce a resume snapshot", pausedSnap)
        val pausedEncoded = CrucibleSaveCodec.encode(CrucibleSaveData(campaignResume = pausedSnap))
        val pausedDecoded = CrucibleSaveCodec.decode(pausedEncoded).campaignResume
        assertEquals(4, pausedDecoded?.realmId)
        assertEquals(12_500, pausedDecoded?.score)

        // ConfirmRestart resets campaign to realm 1 and overwrites the stale realm-4 snapshot.
        engine.startCampaign(engine.presetMode, startRealmId = 1)
        val restartedSnap = engine.buildResumeSnapshot()
        assertNotNull("Restarted campaign must produce a fresh realm-1 resume snapshot", restartedSnap)
        val restartedEncoded = CrucibleSaveCodec.encode(CrucibleSaveData(campaignResume = restartedSnap))
        val restartedDecoded = CrucibleSaveCodec.decode(restartedEncoded).campaignResume
        assertNotNull(restartedDecoded)
        assertEquals(1, restartedDecoded?.realmId)
        assertEquals(0, restartedDecoded?.score)
        assertEquals(0, restartedDecoded?.sealsMask)
        assertEquals(0L, restartedDecoded?.campaignElapsedMs)
    }
}
