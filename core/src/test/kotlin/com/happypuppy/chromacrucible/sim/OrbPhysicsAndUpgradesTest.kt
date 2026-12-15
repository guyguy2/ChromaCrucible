package com.happypuppy.chromacrucible.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbPhysicsAndUpgradesTest {

    @Test
    fun presetsInitializeCorrectIntegrityAndFamiliarState() {
        val modern = OrbState().apply { resetForPreset(PresetMode.MODERN_TOUCH, 0) }
        assertEquals(3, modern.integrity)
        assertEquals(1, modern.familiarTier)
        assertEquals(1, modern.smartBlastCharges)

        val classic = OrbState().apply { resetForPreset(PresetMode.CLASSIC_BOUNCE, 0) }
        assertEquals(1, classic.integrity)
        assertEquals(0, classic.familiarTier)
        assertEquals(0, classic.smartBlastCharges)
    }

    @Test
    fun classicBounceHasStrongerGravityAndBounceThanModern() {
        val layer = SectorWorld(RealmCatalog.forId(1)).layers.first()
        val orbClassic = OrbState().apply {
            resetForPreset(PresetMode.CLASSIC_BOUNCE, 0)
            y = layer.floorY(x) + radius + 5f
            vy = -120f
        }
        val orbModern = OrbState().apply {
            resetForPreset(PresetMode.MODERN_TOUCH, 0)
            y = layer.floorY(x) + radius + 5f
            vy = -120f
        }

        OrbPhysics.step(orbClassic, layer, PresetMode.CLASSIC_BOUNCE, 0f, 0f, 0.05f)
        OrbPhysics.step(orbModern, layer, PresetMode.MODERN_TOUCH, 0f, 0f, 0.05f)

        assertTrue("Classic impulse ${orbClassic.vy} >= Modern ${orbModern.vy}", orbClassic.vy >= orbModern.vy)
    }

    @Test
    fun holdingDownDampsBouncePeakImpulse() {
        val layer = SectorWorld(RealmCatalog.forId(1)).layers.first()
        val normalOrb = OrbState().apply {
            resetForPreset(PresetMode.CLASSIC_BOUNCE, 0)
            y = layer.floorY(x) + radius + 0.1f
            vy = -120f
        }
        val dampedOrb = OrbState().apply {
            resetForPreset(PresetMode.CLASSIC_BOUNCE, 0)
            y = layer.floorY(x) + radius + 0.1f
            vy = -120f
        }
        OrbPhysics.step(normalOrb, layer, PresetMode.CLASSIC_BOUNCE, 0f, 0f, 1f / 60f)
        OrbPhysics.step(dampedOrb, layer, PresetMode.CLASSIC_BOUNCE, 0f, -1f, 1f / 60f)
        assertTrue(dampedOrb.vy < normalOrb.vy)
    }

    @Test
    fun thrustUpgradeIncreasesHorizontalSpeedAndQuickTurnBraking() {
        val layer = SectorWorld(RealmCatalog.forId(1)).layers.first()
        val baseOrb = OrbState().apply { resetForPreset(PresetMode.CLASSIC_BOUNCE, 0) }
        val thrustOrb = OrbState().apply {
            resetForPreset(PresetMode.CLASSIC_BOUNCE, 0)
            thrustersActive = true
        }
        repeat(30) {
            OrbPhysics.step(baseOrb, layer, PresetMode.CLASSIC_BOUNCE, 1f, 0f, 1f / 60f)
            OrbPhysics.step(thrustOrb, layer, PresetMode.CLASSIC_BOUNCE, 1f, 0f, 1f / 60f)
        }
        assertTrue(thrustOrb.vx > baseOrb.vx * 1.4f)
    }

    @Test
    fun hoverUpgradeDisablesGravityBounceAndAllowsFreeFlight() {
        val layer = SectorWorld(RealmCatalog.forId(1)).layers.first()
        val orb = OrbState().apply {
            resetForPreset(PresetMode.CLASSIC_BOUNCE, 0)
            hoverActive = true
            y = 280f
            vy = 0f
        }
        repeat(20) {
            OrbPhysics.step(orb, layer, PresetMode.CLASSIC_BOUNCE, 0f, 0f, 1f / 60f)
        }
        assertTrue("Hovering orb should stay near 280u, was ${orb.y}", orb.y in 265f..295f)

        repeat(20) {
            OrbPhysics.step(orb, layer, PresetMode.CLASSIC_BOUNCE, 0f, 1f, 1f / 60f)
        }
        assertTrue(orb.y > 305f)
    }

    @Test
    fun upgradeCursorCyclesOneThroughSevenAndWraps() {
        val bar = UpgradeBarState()
        assertEquals(0, bar.cursorSlot)
        for (expected in 1..7) {
            bar.stepCursor()
            assertEquals(expected, bar.cursorSlot)
        }
        bar.stepCursor()
        assertEquals(1, bar.cursorSlot)
    }

    @Test
    fun claimingThrustActivatesAndReclaimAwardsBonus() {
        val orb = OrbState().apply { resetForPreset(PresetMode.MODERN_TOUCH, 0) }
        val fam = FamiliarState()
        val bar = UpgradeBarState()
        bar.stepCursor() // slot 1 THRUST
        val first = bar.claim(orb, fam, PresetMode.MODERN_TOUCH) as ClaimOutcome.Activated
        assertEquals(UpgradeSlot.THRUST, first.slot)
        assertEquals(0, first.bonusScore)
        assertTrue(orb.thrustersActive)

        bar.stepCursor()
        val second = bar.claim(orb, fam, PresetMode.MODERN_TOUCH) as ClaimOutcome.Activated
        assertEquals(500, second.bonusScore)
        assertTrue(orb.speedBoostTimer > 1.0f)
    }

    @Test
    fun claimingHoverActivatesAndReclaimAwardsSevenFifty() {
        val orb = OrbState().apply { resetForPreset(PresetMode.MODERN_TOUCH, 0) }
        val fam = FamiliarState()
        val bar = UpgradeBarState()
        repeat(2) { bar.stepCursor() } // slot 2 HOVER
        bar.claim(orb, fam, PresetMode.MODERN_TOUCH)
        assertTrue(orb.hoverActive)

        repeat(2) { bar.stepCursor() }
        val second = bar.claim(orb, fam, PresetMode.MODERN_TOUCH) as ClaimOutcome.Activated
        assertEquals(750, second.bonusScore)
    }

    @Test
    fun claimingTwinProgressesToVerticalSupaBeams() {
        val orb = OrbState().apply { resetForPreset(PresetMode.MODERN_TOUCH, 0) }
        val fam = FamiliarState()
        val bar = UpgradeBarState()
        repeat(3) { bar.stepCursor() }
        bar.claim(orb, fam, PresetMode.MODERN_TOUCH)
        assertEquals(1, orb.twinLevel)

        repeat(3) { bar.stepCursor() }
        bar.claim(orb, fam, PresetMode.MODERN_TOUCH)
        assertEquals(2, orb.twinLevel)
    }

    @Test
    fun claimingFamiliarUnlocksAndUpgradesTiers() {
        val orb = OrbState().apply { resetForPreset(PresetMode.CLASSIC_BOUNCE, 0) }
        val fam = FamiliarState().apply { resetForPreset(PresetMode.CLASSIC_BOUNCE, orb.x, orb.y) }
        assertFalse(fam.active)

        val bar = UpgradeBarState()
        repeat(4) { bar.stepCursor() }
        bar.claim(orb, fam, PresetMode.CLASSIC_BOUNCE)
        assertTrue(fam.active)
        assertEquals(1, fam.tier)

        repeat(4) { bar.stepCursor() }
        bar.claim(orb, fam, PresetMode.CLASSIC_BOUNCE)
        assertEquals(2, fam.tier)
    }

    @Test
    fun claimingSprayAlternatesBetweenOrbAndFamiliar() {
        val orb = OrbState().apply { resetForPreset(PresetMode.MODERN_TOUCH, 0) }
        val fam = FamiliarState().apply { resetForPreset(PresetMode.MODERN_TOUCH, orb.x, orb.y) }
        val bar = UpgradeBarState()

        repeat(5) { bar.stepCursor() }
        bar.claim(orb, fam, PresetMode.MODERN_TOUCH)
        assertEquals(SprayOwner.ORB, orb.sprayOwner)

        repeat(5) { bar.stepCursor() }
        bar.claim(orb, fam, PresetMode.MODERN_TOUCH)
        assertEquals(SprayOwner.FAMILIAR, orb.sprayOwner)

        repeat(5) { bar.stepCursor() }
        bar.claim(orb, fam, PresetMode.MODERN_TOUCH)
        assertEquals(SprayOwner.ORB, orb.sprayOwner)
    }

    @Test
    fun claimingBlastAndAegisRespectCapsAndPresetDurations() {
        val orb = OrbState().apply { resetForPreset(PresetMode.MODERN_TOUCH, 0) }
        val fam = FamiliarState()
        val bar = UpgradeBarState()

        repeat(6) { bar.stepCursor() }
        bar.claim(orb, fam, PresetMode.MODERN_TOUCH)
        assertEquals(2, orb.smartBlastCharges)

        repeat(7) { bar.stepCursor() }
        bar.claim(orb, fam, PresetMode.MODERN_TOUCH)
        assertEquals(3, orb.shieldHits)
        assertEquals(10f, orb.shieldTimer, 1e-4f)

        val classicOrb = OrbState().apply { resetForPreset(PresetMode.CLASSIC_BOUNCE, 0) }
        repeat(7) { bar.stepCursor() }
        bar.claim(classicOrb, fam, PresetMode.CLASSIC_BOUNCE)
        assertEquals(2, classicOrb.shieldHits)
        assertEquals(6f, classicOrb.shieldTimer, 1e-4f)
    }
}
