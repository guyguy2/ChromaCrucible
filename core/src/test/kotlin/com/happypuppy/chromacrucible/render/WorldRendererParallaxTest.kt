package com.happypuppy.chromacrucible.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldRendererParallaxTest {

    @Test
    fun parallaxOffsetMovesContinuouslyAcrossSectorWrapSeam() {
        val drawW = 1200f
        val beforeSeam = CrucibleWorldRenderer.computeParallaxOffset(2875f, drawW)
        val afterSeam = CrucibleWorldRenderer.computeParallaxOffset(2885f, drawW)

        assertEquals(-2.5f, afterSeam - beforeSeam, 1e-4f)
        assertTrue(beforeSeam > -drawW && beforeSeam <= 0f)
        assertTrue(afterSeam > -drawW && afterSeam <= 0f)
    }

    @Test
    fun parallaxOffsetHandlesNegativeUnwrappedCameraSmoothly() {
        val drawW = 1200f
        val p1 = CrucibleWorldRenderer.computeParallaxOffset(-5f, drawW)
        val p2 = CrucibleWorldRenderer.computeParallaxOffset(-15f, drawW)

        assertTrue("Expected p1 in (-drawW, 0], got $p1", p1 > -drawW && p1 <= 0f)
        assertTrue("Expected p2 in (-drawW, 0], got $p2", p2 > -drawW && p2 <= 0f)
        assertEquals(2.5f, p2 - p1, 1e-4f)
        assertEquals(0f, CrucibleWorldRenderer.computeParallaxOffset(100f, 0f), 1e-5f)
    }

    @Test
    fun multiLayerParallaxDepthOrderingAndDriftRespectsReducedMotion() {
        assertTrue(BackdropParallax.FAR_PARALLAX_FACTOR < BackdropParallax.LANDMARK_PARALLAX_FACTOR)
        assertTrue(BackdropParallax.LANDMARK_PARALLAX_FACTOR < BackdropParallax.MID_PARALLAX_FACTOR)
        assertTrue(BackdropParallax.MID_PARALLAX_FACTOR < BackdropParallax.MOTE_PARALLAX_FACTOR)

        val tileW = 960f
        val farT0 = BackdropParallax.computeLayerOffset(100f, tileW, BackdropParallax.FAR_PARALLAX_FACTOR, animTime = 0f, ambientDriftSpeed = BackdropParallax.FAR_AMBIENT_DRIFT_SPEED, reducedMotion = false)
        val farT2 = BackdropParallax.computeLayerOffset(100f, tileW, BackdropParallax.FAR_PARALLAX_FACTOR, animTime = 2f, ambientDriftSpeed = BackdropParallax.FAR_AMBIENT_DRIFT_SPEED, reducedMotion = false)
        assertEquals(-BackdropParallax.FAR_AMBIENT_DRIFT_SPEED * 2f, farT2 - farT0, 1e-3f)

        // Reduced motion freezes autonomous drift while keeping camera-coupled offset valid
        val reducedT0 = BackdropParallax.computeLayerOffset(100f, tileW, BackdropParallax.FAR_PARALLAX_FACTOR, animTime = 0f, ambientDriftSpeed = BackdropParallax.FAR_AMBIENT_DRIFT_SPEED, reducedMotion = true)
        val reducedT5 = BackdropParallax.computeLayerOffset(100f, tileW, BackdropParallax.FAR_PARALLAX_FACTOR, animTime = 5f, ambientDriftSpeed = BackdropParallax.FAR_AMBIENT_DRIFT_SPEED, reducedMotion = true)
        assertEquals(reducedT0, reducedT5, 1e-5f)

        // Midground scrolls faster than far sky for the same camera delta
        val midAt0 = BackdropParallax.computeLayerOffset(0f, tileW, BackdropParallax.MID_PARALLAX_FACTOR)
        val midAt200 = BackdropParallax.computeLayerOffset(200f, tileW, BackdropParallax.MID_PARALLAX_FACTOR)
        val farAt0 = BackdropParallax.computeLayerOffset(0f, tileW, BackdropParallax.FAR_PARALLAX_FACTOR)
        val farAt200 = BackdropParallax.computeLayerOffset(200f, tileW, BackdropParallax.FAR_PARALLAX_FACTOR)
        assertTrue(kotlin.math.abs(midAt200 - midAt0) > kotlin.math.abs(farAt200 - farAt0))
    }

    @Test
    fun animatedPhasesAndMotesStayBoundedAndFreezeUnderReducedMotion() {
        val moving = BackdropParallax.computeAnimatedPhase(animTime = 4f, speedRadPerSec = 0.5f, phaseOffset = 0.25f, reducedMotion = false)
        val frozen = BackdropParallax.computeAnimatedPhase(animTime = 4f, speedRadPerSec = 0.5f, phaseOffset = 0.25f, reducedMotion = true)
        assertEquals(2.25f, moving, 1e-5f)
        assertEquals(0.25f, frozen, 1e-5f)

        val spanW = 1200f
        for (i in 0 until BackdropParallax.MOTE_COUNT) {
            val x = BackdropParallax.computeMoteLocalX(i, spanW, unwrappedCameraX = 3456f, animTime = 12.5f, reducedMotion = false)
            val y = BackdropParallax.computeMoteY(i, minY = 56f, maxY = 484f, animTime = 12.5f, reducedMotion = false)
            val alpha = BackdropParallax.moteAlpha(i, animTime = 12.5f, reducedMotion = false)
            assertTrue("Mote $i x=$x out of [0, $spanW)", x >= 0f && x < spanW)
            assertTrue("Mote $i y=$y out of [56, 484]", y in 56f..484f)
            assertTrue("Mote $i alpha=$alpha out of calm bounds", alpha in 0.08f..0.42f)

            val rx0 = BackdropParallax.computeMoteLocalX(i, spanW, unwrappedCameraX = 120f, animTime = 0f, reducedMotion = true)
            val rx9 = BackdropParallax.computeMoteLocalX(i, spanW, unwrappedCameraX = 120f, animTime = 9f, reducedMotion = true)
            val ry0 = BackdropParallax.computeMoteY(i, minY = 56f, maxY = 484f, animTime = 0f, reducedMotion = true)
            val ry9 = BackdropParallax.computeMoteY(i, minY = 56f, maxY = 484f, animTime = 9f, reducedMotion = true)
            assertEquals(rx0, rx9, 1e-5f)
            assertEquals(ry0, ry9, 1e-5f)
        }
    }

    @Test
    fun tierVerticalOffsetAndMonochromeRevealBlendingBehavePredictably() {
        assertEquals(-12f, BackdropParallax.computeTierVerticalOffset(0, 3, 12f), 1e-4f)
        assertEquals(0f, BackdropParallax.computeTierVerticalOffset(1, 3, 12f), 1e-4f)
        assertEquals(12f, BackdropParallax.computeTierVerticalOffset(2, 3, 12f), 1e-4f)
        assertEquals(0f, BackdropParallax.computeTierVerticalOffset(0, 1, 12f), 1e-4f)

        val mono = BackdropParallax.blendRevealComponent(0.4f, 0.9f, reveal = 0f, voidActive = false)
        val full = BackdropParallax.blendRevealComponent(0.4f, 0.9f, reveal = 1f, voidActive = false)
        val voided = BackdropParallax.blendRevealComponent(0.4f, 0.9f, reveal = 1f, voidActive = true)
        assertEquals(0.4f, mono, 1e-5f)
        assertEquals(0.9f, full, 1e-5f)
        assertTrue(voided < 0.20f)
        assertNotEquals(mono, full)
    }
}
