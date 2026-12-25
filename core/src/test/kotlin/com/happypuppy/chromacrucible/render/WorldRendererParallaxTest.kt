package com.happypuppy.chromacrucible.render

import org.junit.Assert.assertEquals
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
}
