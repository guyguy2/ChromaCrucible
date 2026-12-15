package com.happypuppy.chromacrucible.sim

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SectorWorldAndConduitTest {

    @Test
    fun wrapXHandlesNegativeAndOverflowCoordinates() {
        assertEquals(0f, SectorWorld.wrapX(0f), 1e-4f)
        assertEquals(0f, SectorWorld.wrapX(2880f), 1e-4f)
        assertEquals(120f, SectorWorld.wrapX(3000f), 1e-4f)
        assertEquals(2860f, SectorWorld.wrapX(-20f), 1e-4f)
    }

    @Test
    fun wrapDeltaXReturnsShortestSignedDistanceAcrossSeam() {
        assertEquals(40f, SectorWorld.wrapDeltaX(2860f, 20f), 1e-3f)
        assertEquals(-40f, SectorWorld.wrapDeltaX(20f, 2860f), 1e-3f)
        assertEquals(300f, SectorWorld.wrapDeltaX(100f, 400f), 1e-3f)
        assertTrue(SectorWorld.wrapDeltaX(0f, 1440f) in -1440f..1440f)
    }

    @Test
    fun heightmapsStayWithinValidFloorAndCeilingBands() {
        for (spec in RealmCatalog.realms) {
            val world = SectorWorld(spec)
            for (layer in world.layers) {
                var x = 0f
                while (x < SectorWorld.SECTOR_WIDTH) {
                    val fy = layer.floorY(x)
                    val cy = layer.ceilY(x)
                    assertTrue("floorY=$fy out of 44..130", fy in 44f..130f)
                    assertTrue("ceilY=$cy out of 456..504", cy in 456f..504f)
                    assertTrue(cy - fy > 300f)
                    x += 24f
                }
            }
        }
    }

    @Test
    fun conduitPadsFlattenTerrainSmoothly() {
        val world = SectorWorld(RealmCatalog.forId(1))
        val upper = world.layerFor(SectorTier.UPPER)
        val floorPortal = upper.portals().first { !it.isCeiling }
        assertEquals(64f, upper.floorY(floorPortal.x), 1f)
    }

    @Test
    fun floorNormalsAreUnitVectorsPointingUpward() {
        val layer = SectorWorld(RealmCatalog.forId(2)).layers.first()
        for (x in listOf(0f, 350f, 999f, 1800f, 2875f)) {
            val nx = layer.floorNormalX(x)
            val ny = layer.floorNormalY(x)
            assertEquals(1f, hypot(nx, ny), 1e-4f)
            assertTrue(ny > 0.5f)
        }
    }

    @Test
    fun twoTierAndThreeTierRealmsCreateExpectedLayers() {
        val w1 = SectorWorld(RealmCatalog.forId(1))
        assertEquals(2, w1.layers.size)
        assertEquals(listOf(SectorTier.UPPER, SectorTier.LOWER), w1.layers.map { it.tier })

        val w4 = SectorWorld(RealmCatalog.forId(4))
        assertEquals(3, w4.layers.size)
        assertEquals(listOf(SectorTier.UPPER, SectorTier.MIDDLE, SectorTier.LOWER), w4.layers.map { it.tier })
    }

    @Test
    fun findEnteringConduitDetectsFloorAndCeilingPortalsInsideCaptureZone() {
        val world = SectorWorld(RealmCatalog.forId(4))
        val upper = world.layerFor(SectorTier.UPPER)
        val portal = upper.portals().first { !it.isCeiling }

        val hit = world.findEnteringConduit(SectorTier.UPPER, portal.x + 10f, upper.floorY(portal.x) + 18f, 18f)
        assertNotNull(hit)
        assertEquals(SectorTier.MIDDLE, hit!!.toTier)

        val miss = world.findEnteringConduit(SectorTier.UPPER, portal.x + 80f, upper.floorY(portal.x) + 18f, 18f)
        assertNull(miss)
    }

    @Test
    fun landingYPlacesOrbClearOfDestinationAperture() {
        val world = SectorWorld(RealmCatalog.forId(1))
        val portal = world.portals.first { !it.isCeiling }
        val landingY = world.landingYForConduit(portal, 18f)
        val destLayer = world.layerFor(portal.toTier)
        assertTrue(landingY < destLayer.ceilY(portal.targetX) - 18f)
        assertTrue(landingY > destLayer.floorY(portal.targetX) + 100f)
    }

    @Test
    fun radarHintFlagsUpperAndLowerNeededColors() {
        val world = SectorWorld(RealmCatalog.forId(8)) // R upper, G middle, B lower
        val hintFromUpper = world.computeRadarHint(SectorTier.UPPER, needR = true, needG = true, needB = true)
        assertEquals(false, hintFromUpper.needUp)
        assertEquals(true, hintFromUpper.needDown)
        assertTrue((hintFromUpper.downColorsMask and SectorRadarHint.MASK_G) != 0)
        assertTrue((hintFromUpper.downColorsMask and SectorRadarHint.MASK_B) != 0)

        val hintFromMiddle = world.computeRadarHint(SectorTier.MIDDLE, needR = true, needG = false, needB = true)
        assertTrue(hintFromMiddle.needUp)
        assertTrue(hintFromMiddle.needDown)
        assertTrue((hintFromMiddle.upColorsMask and SectorRadarHint.MASK_R) != 0)
        assertTrue((hintFromMiddle.downColorsMask and SectorRadarHint.MASK_B) != 0)
    }

    @Test
    fun conduitWarpCancelsSwoopAndRelocatesOrbAndFamiliar() {
        val engine = CrucibleEngine(11L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 11L)
        val portal = engine.world.layerFor(SectorTier.UPPER).portals().first { !it.isCeiling }
        engine.orb.x = portal.x
        engine.orb.y = engine.world.layerFor(SectorTier.UPPER).floorY(portal.x) + 18f
        engine.familiar.controlMode = FamiliarControlMode.SWOOP_DASH

        // Step once to enter warp, then advance 0.6s to complete warp
        engine.stepFrame(1f / 60f, SimInput())
        assertTrue(engine.orb.warpTimer > 0f)
        assertEquals(FamiliarControlMode.ORBIT, engine.familiar.controlMode)

        repeat(40) {
            engine.stepFrame(1f / 60f, SimInput())
        }
        assertEquals(SectorTier.LOWER, engine.orb.currentTier)
        assertTrue(engine.orb.invulnTimer > 0.2f)
        assertTrue(abs(SectorWorld.wrapDeltaX(engine.orb.x, engine.familiar.x)) < 70f)
    }
}
