package com.happypuppy.chromacrucible.sim

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FamiliarSwoopAndMagnetTest {

    @Test
    fun familiarOrbitsNearSixtySixUnitsViaDampedSpring() {
        val layer = SectorWorld(RealmCatalog.forId(1)).layers.first()
        val orb = OrbState().apply { resetForPreset(PresetMode.MODERN_TOUCH, 0) }
        val fam = FamiliarState().apply { resetForPreset(PresetMode.MODERN_TOUCH, orb.x, orb.y) }
        val droplets = DropletPool()

        repeat(90) {
            FamiliarPhysics.step(fam, orb, layer, droplets, 0, false, 0f, 0f, 1f / 60f)
        }
        val dist = hypot(SectorWorld.wrapDeltaX(orb.x, fam.x), fam.y - orb.y)
        assertTrue("Expected orbit near 66u, got $dist", dist in 40f..90f)
    }

    @Test
    fun familiarSpringCrossesWraparoundSeamWithoutSpike() {
        val layer = SectorWorld(RealmCatalog.forId(1)).layers.first()
        val orb = OrbState().apply {
            resetForPreset(PresetMode.MODERN_TOUCH, 0)
            x = 2870f
            y = 260f
        }
        val fam = FamiliarState().apply {
            resetForPreset(PresetMode.MODERN_TOUCH, orb.x, orb.y)
            x = 12f
            y = 260f
        }
        val droplets = DropletPool()
        FamiliarPhysics.step(fam, orb, layer, droplets, 0, false, 0f, 0f, 1f / 60f)
        val delta = abs(SectorWorld.wrapDeltaX(orb.x, fam.x))
        assertTrue("Expected wrapped spring proximity, delta=$delta", delta < 80f)
    }

    @Test
    fun magnetRadiusScalesWithTierSealAndStarlightElixir() {
        val fam = FamiliarState().apply { activate(1, 200f, 200f) }
        assertEquals(65f, fam.magnetRadius(0), 1e-3f)
        fam.tier = 2
        assertEquals(95f, fam.magnetRadius(0), 1e-3f)
        fam.tier = 3
        assertEquals(125f, fam.magnetRadius(0), 1e-3f)

        val withSeal = fam.magnetRadius(SanctuarySeal.MAGNET_SURGE.bit)
        assertEquals(125f * 1.35f, withSeal, 1e-2f)

        fam.astralHaloTimer = 5f
        assertEquals(125f * 1.35f * 1.8f, fam.magnetRadius(SanctuarySeal.MAGNET_SURGE.bit), 1e-2f)
    }

    @Test
    fun passiveAutoMagnetPullsTinctaTowardNearbyDroplet() {
        val layer = SectorWorld(RealmCatalog.forId(1)).layers.first()
        val orb = OrbState().apply {
            resetForPreset(PresetMode.MODERN_TOUCH, 0)
            x = 400f
            y = 260f
        }
        val fam = FamiliarState().apply {
            activate(1, orb.x, orb.y)
            x = 400f
            y = 260f
        }
        val droplets = DropletPool()
        droplets.spawn(SectorTier.UPPER, PigmentColor.RED, 452f, 260f, 0f, 0f)

        repeat(25) {
            FamiliarPhysics.step(fam, orb, layer, droplets, 0, false, 0f, 0f, 1f / 60f)
        }
        assertTrue("Tincta should move toward droplet x=452, at ${fam.x}", fam.x > 418f)
    }

    @Test
    fun oneTapSwoopTargetsLowestAltitudeDropletWithinRange() {
        val orb = OrbState().apply {
            resetForPreset(PresetMode.MODERN_TOUCH, 0)
            x = 300f
            y = 260f
        }
        val fam = FamiliarState().apply {
            activate(1, orb.x, orb.y)
            x = 260f
            y = 260f
        }
        val droplets = DropletPool()
        val pickups = PickupPool()
        droplets.spawn(SectorTier.UPPER, PigmentColor.RED, 420f, 340f, 0f, 0f)
        droplets.spawn(SectorTier.UPPER, PigmentColor.RED, 490f, 140f, 0f, 0f)

        val triggered = FamiliarPhysics.triggerSwoop(fam, orb, droplets, pickups)
        assertTrue(triggered)
        assertEquals(FamiliarControlMode.SWOOP_DASH, fam.controlMode)
        assertEquals(490f, fam.swoopTargetX, 1e-3f)
        assertEquals(140f, fam.swoopTargetY, 1e-3f)
    }

    @Test
    fun swoopFallsBackToNearestPickupWhenNoDropletsActive() {
        val orb = OrbState().apply {
            resetForPreset(PresetMode.MODERN_TOUCH, 0)
            x = 300f
            y = 260f
        }
        val fam = FamiliarState().apply { activate(1, orb.x, orb.y) }
        val droplets = DropletPool()
        val pickups = PickupPool()
        pickups.spawnPrism(SectorTier.UPPER, 470f, 290f)

        FamiliarPhysics.triggerSwoop(fam, orb, droplets, pickups)
        assertEquals(470f, fam.swoopTargetX, 1e-3f)
        assertEquals(290f, fam.swoopTargetY, 1e-3f)
    }

    @Test
    fun swoopNeverFreezesAlembicLeftStickControl() {
        val engine = CrucibleEngine(55L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 55L)
        engine.director.droplets.spawn(SectorTier.UPPER, PigmentColor.RED, engine.orb.x + 180f, 220f, 0f, 0f)
        val startOrbX = engine.orb.x

        engine.stepFrame(1f / 60f, SimInput(moveX = 1f, swoopTapped = true))
        assertEquals(FamiliarControlMode.SWOOP_DASH, engine.familiar.controlMode)

        repeat(20) {
            engine.stepFrame(1f / 60f, SimInput(moveX = 1f))
        }
        assertTrue("Alembic must continue moving right during swoop", engine.orb.x > startOrbX + 30f)
    }

    @Test
    fun manualTetherClampsOffsetToTwoEightyUnits() {
        val layer = SectorWorld(RealmCatalog.forId(1)).layers.first()
        val orb = OrbState().apply {
            resetForPreset(PresetMode.MODERN_TOUCH, 0)
            x = 500f
            y = 260f
        }
        val fam = FamiliarState().apply { activate(1, orb.x, orb.y) }
        val droplets = DropletPool()

        FamiliarPhysics.step(fam, orb, layer, droplets, 0, tetherActive = true, tetherDeltaX = 900f, tetherDeltaY = 400f, dt = 1f / 60f)
        assertEquals(FamiliarControlMode.MANUAL_TETHER, fam.controlMode)
        val offsetLen = hypot(fam.tetherOffsetX, fam.tetherOffsetY)
        assertTrue("Offset $offsetLen must be <= 280u", offsetLen <= FamiliarState.MAX_TETHER_DIST + 0.01f)
    }

    @Test
    fun manualTetherAlsoDoesNotFreezeAlembic() {
        val engine = CrucibleEngine(77L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 77L)
        val startX = engine.orb.x
        repeat(20) {
            engine.stepFrame(1f / 60f, SimInput(moveX = 1f, tetherActive = true, tetherDeltaX = 8f, tetherDeltaY = 2f))
        }
        assertEquals(FamiliarControlMode.MANUAL_TETHER, engine.familiar.controlMode)
        assertTrue(engine.orb.x > startX + 30f)
    }

    @Test
    fun releasingManualTetherReturnsFamiliarToOrbitMode() {
        val layer = SectorWorld(RealmCatalog.forId(1)).layers.first()
        val orb = OrbState().apply { resetForPreset(PresetMode.MODERN_TOUCH, 0) }
        val fam = FamiliarState().apply { activate(1, orb.x, orb.y) }
        val droplets = DropletPool()

        FamiliarPhysics.step(fam, orb, layer, droplets, 0, tetherActive = true, tetherDeltaX = 40f, tetherDeltaY = 0f, dt = 1f / 60f)
        assertEquals(FamiliarControlMode.MANUAL_TETHER, fam.controlMode)

        FamiliarPhysics.step(fam, orb, layer, droplets, 0, tetherActive = false, tetherDeltaX = 0f, tetherDeltaY = 0f, dt = 1f / 60f)
        assertEquals(FamiliarControlMode.ORBIT, fam.controlMode)
    }
}
