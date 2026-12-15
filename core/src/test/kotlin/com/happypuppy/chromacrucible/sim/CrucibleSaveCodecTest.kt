package com.happypuppy.chromacrucible.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrucibleSaveCodecTest {

    @Test
    fun decodeHandlesNullBlankAndCorruptPayloadsSafely() {
        assertEquals(CrucibleSaveData(), CrucibleSaveCodec.decode(null))
        assertEquals(CrucibleSaveData(), CrucibleSaveCodec.decode(""))
        assertEquals(CrucibleSaveData(), CrucibleSaveCodec.decode("GARBAGE\nbad=1"))
        assertEquals(1, CrucibleSaveCodec.decode("CCSAVE1\nunlocked_ta=not_a_num").unlockedTimeAttackWorld)
    }

    @Test
    fun encodeDecodeRoundTripPreservesAllFields() {
        val original = CrucibleSaveData(
            modernHighScores = listOf(HighScoreEntry(14200, 6, PresetMode.MODERN_TOUCH)),
            classicHighScores = listOf(HighScoreEntry(21500, 5, PresetMode.CLASSIC_BOUNCE)),
            timeAttackPbMs = listOf(195000L, 54000L, 0L, 62000L, 0L, 0L, 0L, 0L, 0L),
            timeAttackMedals = listOf(ParMedal.GOLD, ParMedal.GOLD, ParMedal.NONE, ParMedal.SILVER, ParMedal.NONE, ParMedal.NONE, ParMedal.NONE, ParMedal.NONE, ParMedal.NONE),
            unlockedTimeAttackWorld = 6,
            campaignResume = CampaignResumeSnapshot(
                realmId = 5,
                presetMode = PresetMode.CLASSIC_BOUNCE,
                score = 18400,
                integrity = 2,
                maxIntegrity = 2,
                sealsMask = SanctuarySeal.RETAIN_THRUST.bit or SanctuarySeal.EXTRA_INTEGRITY.bit,
                blastCharges = 2,
                maxBlastCharges = 4,
                campaignElapsedMs = 312000L,
            ),
            settings = CrucibleSettings(
                soundEnabled = false,
                musicEnabled = true,
                hapticsEnabled = false,
                reducedMotion = true,
                autoFireEnabled = false,
                autoClaimEnabled = true,
                controlScheme = ControlScheme.RELATIVE_DRAG,
                leftHandedHud = true,
                defaultPreset = PresetMode.CLASSIC_BOUNCE,
            ),
        )

        val encoded = CrucibleSaveCodec.encode(original)
        val decoded = CrucibleSaveCodec.decode(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun insertHighScoreSortsDescendingCapsAtFiveAndFlagsNewBest() {
        var list = emptyList<HighScoreEntry>()
        for (s in listOf(1000, 5000, 3000, 2000, 4000, 6000)) {
            val (next, _) = CrucibleSaveCodec.insertHighScore(list, s, 3, PresetMode.MODERN_TOUCH)
            list = next
        }
        assertEquals(5, list.size)
        assertEquals(listOf(6000, 5000, 4000, 3000, 2000), list.map { it.score })

        val (afterLow, isBestLow) = CrucibleSaveCodec.insertHighScore(list, 2500, 4, PresetMode.MODERN_TOUCH)
        assertFalse(isBestLow)
        assertEquals(5, afterLow.size)

        val (afterHigh, isBestHigh) = CrucibleSaveCodec.insertHighScore(afterLow, 9500, 8, PresetMode.MODERN_TOUCH)
        assertTrue(isBestHigh)
        assertEquals(9500, afterHigh.first().score)
    }

    @Test
    fun campaignResumeSnapshotRestoresEngineStateAccurately() {
        val snap = CampaignResumeSnapshot(
            realmId = 4,
            presetMode = PresetMode.CLASSIC_BOUNCE,
            score = 9200,
            integrity = 2,
            maxIntegrity = 2,
            sealsMask = SanctuarySeal.RETAIN_THRUST.bit,
            blastCharges = 2,
            maxBlastCharges = 3,
            campaignElapsedMs = 120000L,
        )
        val engine = CrucibleEngine(111L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, resumeSnapshot = snap)
        assertEquals(4, engine.currentRealmIndex)
        assertEquals(PresetMode.CLASSIC_BOUNCE, engine.presetMode)
        assertEquals(9200, engine.score)
        assertEquals(2, engine.orb.integrity)
        assertTrue(engine.orb.thrustersActive)
        assertEquals(2, engine.orb.smartBlastCharges)
    }

    @Test
    fun resumeCodecHandlesTruncatedLineWithoutThrowing() {
        val partial = "CCSAVE1\nresume=3,MODERN_TOUCH\nunlocked_ta=4\n"
        val decoded = CrucibleSaveCodec.decode(partial)
        assertNull(decoded.campaignResume)
        assertEquals(4, decoded.unlockedTimeAttackWorld)
        assertNotNull(decoded.settings)
    }
}
