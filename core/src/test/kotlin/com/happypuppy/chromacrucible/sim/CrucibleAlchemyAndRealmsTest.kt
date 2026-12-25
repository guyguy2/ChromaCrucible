package com.happypuppy.chromacrucible.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrucibleAlchemyAndRealmsTest {

    @Test
    fun realmCatalogDefinesAllEightRealmsWithValidRecipesAndPars() {
        assertEquals(8, RealmCatalog.realms.size)
        for ((idx, spec) in RealmCatalog.realms.withIndex()) {
            assertEquals(idx + 1, spec.id)
            assertTrue(spec.totalTarget >= 12)
            assertTrue(spec.parGoldSec < spec.parSilverSec && spec.parSilverSec < spec.parBronzeSec)
            assertEquals(spec.tierCount, spec.tierColors.size)
        }
    }

    @Test
    fun crucibleTracksPrimaryAndCompositeChannelsAccurately() {
        val c = CrucibleState()
        c.resetForRealm(RealmCatalog.forId(4)) // 8R / 8G / 0B
        repeat(4) { c.collectDroplet(PigmentColor.RED) }
        repeat(8) { c.collectDroplet(PigmentColor.GREEN) }
        assertEquals(0.5f, c.rProgress, 1e-4f)
        assertEquals(1.0f, c.gProgress, 1e-4f)
        assertFalse(c.isComplete)
        repeat(4) { c.collectDroplet(PigmentColor.RED) }
        assertTrue(c.isComplete)
    }

    @Test
    fun overflowDropletsAwardBonusScoreAndBlastChargeWithoutPollution() {
        val c = CrucibleState()
        c.resetForRealm(RealmCatalog.forId(1)) // 12R / 0G / 0B

        val wrongColorRes = c.collectDroplet(PigmentColor.BLUE)
        assertTrue(wrongColorRes.overflow)
        assertEquals(150, wrongColorRes.baseScore)
        assertEquals(0.03f, wrongColorRes.blastChargeFraction, 1e-4f)
        assertEquals(0, c.filledB)
        assertEquals(0, c.filledR)

        repeat(12) { c.collectDroplet(PigmentColor.RED) }
        assertTrue(c.isComplete)
        val excessRed = c.collectDroplet(PigmentColor.RED)
        assertTrue(excessRed.overflow)
        assertEquals(12, c.filledR)
    }

    @Test
    fun completingCrucibleTriggersAndAdvancesShockwaveToFullColor() {
        val c = CrucibleState()
        c.resetForRealm(RealmCatalog.forId(1))
        repeat(11) { c.collectDroplet(PigmentColor.RED) }
        assertFalse(c.shockwaveActive)
        val finalRes = c.collectDroplet(PigmentColor.RED)
        assertTrue(finalRes.completedCrucibleNow)
        assertTrue(c.shockwaveActive)

        repeat(70) { c.stepShockwave(1f / 60f) }
        assertEquals(1.0f, c.shaderChannelMix(PigmentColor.RED), 1e-4f)
        assertEquals(1.0f, c.shaderChannelMix(PigmentColor.GREEN), 1e-4f)
        assertEquals(1.0f, c.shaderChannelMix(PigmentColor.BLUE), 1e-4f)
    }

    @Test
    fun unusedChannelsBridgeSmoothlyViaOverallRevealBeforeShockwave() {
        val c = CrucibleState()
        c.resetForRealm(RealmCatalog.forId(1)) // 12/0/0
        repeat(6) { c.collectDroplet(PigmentColor.RED) } // 50% overall
        assertEquals(0.5f, c.shaderChannelMix(PigmentColor.RED), 1e-4f)
        assertEquals(0.225f, c.shaderChannelMix(PigmentColor.GREEN), 1e-4f)
        assertEquals(0.225f, c.shaderChannelMix(PigmentColor.BLUE), 1e-4f)
    }

    @Test
    fun dropletExclusivityPreventsOrbFromCatchingInNormalPlay() {
        val engine = CrucibleEngine(12L)
        engine.startCampaign(PresetMode.CLASSIC_BOUNCE, 1, seed = 12L)
        // Classic mode starts with Tincta locked
        assertFalse(engine.familiar.active)
        engine.director.droplets.spawn(SectorTier.UPPER, PigmentColor.RED, engine.orb.x, engine.orb.y, 0f, 0f)
        engine.stepFrame(1f / 60f, SimInput())
        assertEquals(0, engine.crucible.filledR)
    }

    @Test
    fun completingRealmEntersBonusWaveThenSanctuaryLab() {
        val engine = CrucibleEngine(99L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 99L)
        // Fill 11 red droplets, then place 12th right on Tincta
        repeat(11) { engine.crucible.collectDroplet(PigmentColor.RED) }
        engine.director.droplets.spawn(SectorTier.UPPER, PigmentColor.RED, engine.familiar.x, engine.familiar.y, 0f, 0f)

        repeat(90) { engine.stepFrame(1f / 60f, SimInput()) }
        assertEquals(GamePhase.BONUS_WAVE, engine.phase)

        repeat(20 * 60 + 10) { engine.stepFrame(1f / 60f, SimInput()) }
        assertEquals(GamePhase.SANCTUARY_LAB, engine.phase)
        assertEquals(3, engine.offeredSeals.size)
    }

    @Test
    fun sanctuarySealAppliesPermanentBenefitAndAdvancesToNextRealm() {
        val engine = CrucibleEngine(101L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 101L)
        repeat(11) { engine.crucible.collectDroplet(PigmentColor.RED) }
        engine.director.droplets.spawn(SectorTier.UPPER, PigmentColor.RED, engine.familiar.x, engine.familiar.y, 0f, 0f)
        repeat(100) { engine.stepFrame(1f / 60f, SimInput()) }
        repeat(20 * 60 + 10) { engine.stepFrame(1f / 60f, SimInput()) }
        assertEquals(GamePhase.SANCTUARY_LAB, engine.phase)

        val prevMaxInt = engine.orb.maxIntegrity
        engine.selectSanctuarySeal(SanctuarySeal.EXTRA_INTEGRITY)
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(2, engine.currentRealmIndex)
        assertEquals(prevMaxInt + 1, engine.orb.maxIntegrity)
    }

    @Test
    fun timeAttackMedalsAwardGoldSilverBronzeAccurately() {
        val r1 = RealmCatalog.forId(1)
        assertEquals(ParMedal.GOLD, RealmCatalog.medalForRealm(1, ((r1.parGoldSec - 5f) * 1000).toLong()))
        assertEquals(ParMedal.SILVER, RealmCatalog.medalForRealm(1, ((r1.parSilverSec - 2f) * 1000).toLong()))
        assertEquals(ParMedal.BRONZE, RealmCatalog.medalForRealm(1, ((r1.parBronzeSec - 2f) * 1000).toLong()))
        assertEquals(ParMedal.NONE, RealmCatalog.medalForRealm(1, ((r1.parBronzeSec + 20f) * 1000).toLong()))

        assertEquals(ParMedal.GOLD, RealmCatalog.medalForSprint(180_000L))
        assertEquals(ParMedal.SILVER, RealmCatalog.medalForSprint(250_000L))
        assertEquals(ParMedal.BRONZE, RealmCatalog.medalForSprint(350_000L))
    }

    @Test
    fun bonusWaveHighHarvestAwardsExtraOrbIntegrity() {
        val engine = CrucibleEngine(303L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 303L)
        val beforeMax = engine.orb.maxIntegrity
        repeat(11) { engine.crucible.collectDroplet(PigmentColor.RED) }
        engine.director.droplets.spawn(SectorTier.UPPER, PigmentColor.RED, engine.familiar.x, engine.familiar.y, 0f, 0f)
        repeat(90) { engine.stepFrame(1f / 60f, SimInput()) }
        assertEquals(GamePhase.BONUS_WAVE, engine.phase)

        // Move Tincta onto every spawned bonus comet during the bonus wave
        repeat(20 * 60 + 10) {
            for (i in 0 until engine.director.droplets.capacity) {
                val d = engine.director.droplets.items[i]
                if (d.active) {
                    d.x = engine.familiar.x
                    d.y = engine.familiar.y
                }
            }
            engine.stepFrame(1f / 60f, SimInput())
        }
        assertEquals(GamePhase.SANCTUARY_LAB, engine.phase)
        assertTrue(engine.bonusExtraLifeAwarded)
        assertEquals(beforeMax + 1, engine.orb.maxIntegrity)
    }

    @Test
    fun buildResumeSnapshotWorksInPausedAndAdvancesRealmInSanctuaryLab() {
        val engine = CrucibleEngine(404L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 404L)
        engine.pauseIfPlaying()
        assertEquals(GamePhase.PAUSED, engine.phase)

        val pausedSnap = engine.buildResumeSnapshot()
        assertNotNull(pausedSnap)
        assertEquals(1, pausedSnap!!.realmId)

        engine.resumeFromPause()
        assertEquals(GamePhase.PLAYING, engine.phase)

        repeat(11) { engine.crucible.collectDroplet(PigmentColor.RED) }
        engine.director.droplets.spawn(SectorTier.UPPER, PigmentColor.RED, engine.familiar.x, engine.familiar.y, 0f, 0f)
        repeat(100) { engine.stepFrame(1f / 60f, SimInput()) }
        repeat(20 * 60 + 10) { engine.stepFrame(1f / 60f, SimInput()) }
        assertEquals(GamePhase.SANCTUARY_LAB, engine.phase)

        val sanctuarySnap = engine.buildResumeSnapshot()
        assertNotNull(sanctuarySnap)
        assertEquals(2, sanctuarySnap!!.realmId)
    }
}
