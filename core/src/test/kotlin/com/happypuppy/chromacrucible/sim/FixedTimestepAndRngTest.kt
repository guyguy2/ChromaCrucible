package com.happypuppy.chromacrucible.sim

import com.happypuppy.chromacrucible.input.CrucibleControls
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FixedTimestepAndRngTest {

    @Test
    fun fixedTimestepAdvancesExactSixtyHzSteps() {
        val driver = FixedTimestepDriver()
        var steps = 0
        driver.advance(1f / 60f) { steps++ }
        assertEquals(1, steps)

        steps = 0
        driver.advance(0.025f) { steps++ }
        assertEquals(1, steps)
        assertTrue(driver.accumulator > 0f)
    }

    @Test
    fun fixedTimestepClampsLargeDeltaAndCapsAtFourSubsteps() {
        val driver = FixedTimestepDriver()
        var steps = 0
        driver.advance(0.50f) { steps++ }
        // Max clamped dt is 0.05f (< 3 * 0.016666668f by ~4e-9), so 2 steps run and remainder accumulates
        assertTrue("Expected 2..4 steps, got $steps", steps in 2..4)

        val driver2 = FixedTimestepDriver(stepSeconds = 0.01f, maxFrameDelta = 0.1f, maxSubStepsPerFrame = 4)
        steps = 0
        driver2.advance(0.1f) { steps++ }
        assertEquals(4, steps)
        assertEquals(0f, driver2.accumulator, 1e-5f)
    }

    @Test
    fun fixedTimestepIgnoresZeroOrNegativeDelta() {
        val driver = FixedTimestepDriver()
        var steps = 0
        driver.advance(0f) { steps++ }
        driver.advance(-0.2f) { steps++ }
        assertEquals(0, steps)
    }

    @Test
    fun fixedTimestepResetClearsAccumulator() {
        val driver = FixedTimestepDriver()
        driver.advance(0.01f) {}
        assertTrue(driver.accumulator > 0f)
        driver.reset()
        assertEquals(0f, driver.accumulator, 1e-6f)
    }

    @Test
    fun splitMix64SameSeedProducesIdenticalSequences() {
        val a = DeterministicRng(123456789L)
        val b = DeterministicRng(123456789L)
        repeat(50) {
            assertEquals(a.nextLong(), b.nextLong())
        }
    }

    @Test
    fun splitMix64DifferentSeedsDivergeImmediately() {
        val a = DeterministicRng(100L)
        val b = DeterministicRng(200L)
        assertNotEquals(a.nextLong(), b.nextLong())
    }

    @Test
    fun splitMix64FloatIntAndRangeStayInBounds() {
        val rng = DeterministicRng(42L)
        repeat(200) {
            val f = rng.nextFloat()
            assertTrue(f >= 0f && f < 1f)
            val r = rng.nextRange(-12.5f, 44.5f)
            assertTrue(r >= -12.5f && r <= 44.5f)
            val n = rng.nextInt(7)
            assertTrue(n in 0 until 7)
        }
    }

    @Test
    fun engineReplayDeterminismWithSameSeedAndInput() {
        val e1 = CrucibleEngine(98765L).apply { startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 98765L) }
        val e2 = CrucibleEngine(98765L).apply { startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 98765L) }
        val input = SimInput(moveX = 0.7f, moveY = 0.2f, fireHeld = true, autoFireEnabled = true)

        repeat(180) {
            e1.stepFrame(1f / 60f, input)
            e2.stepFrame(1f / 60f, input)
        }

        assertEquals(e1.orb.x, e2.orb.x, 1e-4f)
        assertEquals(e1.orb.y, e2.orb.y, 1e-4f)
        assertEquals(e1.score, e2.score)
        assertEquals(e1.familiar.x, e2.familiar.x, 1e-4f)
    }

    @Test
    fun simPackageHasZeroAndroidOrLibgdxImports() {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val simDir = if (File(cwd, "src/main/kotlin").exists()) {
            File(cwd, "src/main/kotlin/com/happypuppy/chromacrucible/sim")
        } else {
            File(cwd, "core/src/main/kotlin/com/happypuppy/chromacrucible/sim")
        }
        assertTrue("sim directory must exist: $simDir", simDir.exists())
        val files = simDir.listFiles { f -> f.extension == "kt" }?.toList().orEmpty()
        assertTrue("Expected >= 9 sim files", files.size >= 9)
        for (f in files) {
            val text = f.readText()
            assertFalse("${f.name} must not import android.*", text.contains("import android."))
            assertFalse("${f.name} must not import androidx.*", text.contains("import androidx."))
            assertFalse("${f.name} must not import com.badlogic.gdx.*", text.contains("import com.badlogic.gdx."))
        }
    }

    @Test
    fun highRefreshZeroSubstepLatchesOneShotInputs() {
        val engine = CrucibleEngine(401L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 401L)
        engine.orb.smartBlastCharges = 2
        engine.director.droplets.clear()
        engine.director.droplets.spawn(
            SectorTier.UPPER,
            PigmentColor.RED,
            engine.familiar.x + 120f,
            engine.familiar.y,
            0f,
            0f,
        )

        // First 120 Hz frame executes 0 fixed substeps, latching one-shot triggers
        engine.stepFrame(1f / 120f, SimInput(blastPressed = true, swoopTapped = true, autoFireEnabled = false))
        assertEquals(2, engine.orb.smartBlastCharges)
        assertEquals(FamiliarControlMode.ORBIT, engine.familiar.controlMode)

        // Second 120 Hz frame executes 1 fixed substep and consumes the latched triggers once
        engine.stepFrame(1f / 120f, SimInput(autoFireEnabled = false))
        assertEquals(1, engine.orb.smartBlastCharges)
        assertEquals(FamiliarControlMode.SWOOP_DASH, engine.familiar.controlMode)

        var blastEvents = 0
        var swoopEvents = 0
        for (i in 0 until engine.events.count) {
            when (engine.events.get(i).type) {
                SimEventType.SMART_BLAST -> blastEvents++
                SimEventType.FAMILIAR_SWOOP -> swoopEvents++
                else -> Unit
            }
        }
        assertEquals(1, blastEvents)
        assertEquals(1, swoopEvents)
    }

    @Test
    fun frameHitchDeduplicatesOneShotInputsAcrossSubsteps() {
        val engine = CrucibleEngine(402L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 402L)
        engine.orb.smartBlastCharges = 2

        // Multi-substep hitch frame must consume blastPressed only on the first substep
        engine.stepFrame(3f / 60f, SimInput(blastPressed = true, autoFireEnabled = false))
        assertEquals(1, engine.orb.smartBlastCharges)

        var blastEvents = 0
        for (i in 0 until engine.events.count) {
            if (engine.events.get(i).type == SimEventType.SMART_BLAST) blastEvents++
        }
        assertEquals(1, blastEvents)
    }

    @Test
    fun relativeDragDecayIsFramerateIndependent() {
        val at60Hz = CrucibleControls.computeDragDecay(1f / 60f)
        assertEquals(0.88f, at60Hz, 1e-4f)

        val at120Hz = CrucibleControls.computeDragDecay(1f / 120f)
        assertEquals(0.88f, at120Hz * at120Hz, 1e-4f)

        assertEquals(1f, CrucibleControls.computeDragDecay(0f), 1e-5f)
    }

    @Test
    fun timeAttackStopwatchMatchesTenSecondsWithinOneMillisecond() {
        val engine = CrucibleEngine(403L)
        engine.startTimeAttackRealm(1, seed = 403L)
        engine.orb.invulnTimer = 30f

        repeat(600) {
            engine.stepFrame(1f / 60f, SimInput(autoFireEnabled = false))
        }

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertTrue(
            "Expected realmElapsedMs in 9999..10001, got ${engine.realmElapsedMs}",
            engine.realmElapsedMs in 9_999L..10_001L,
        )
        assertTrue(
            "Expected runElapsedMs in 9999..10001, got ${engine.runElapsedMs}",
            engine.runElapsedMs in 9_999L..10_001L,
        )
    }
}
