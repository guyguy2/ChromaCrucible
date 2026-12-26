package com.happypuppy.chromacrucible.render

import kotlin.math.PI
import kotlin.math.sin

/**
 * Pure-Kotlin multi-layer parallax & ambient background animation math.
 * Zero libGDX / Android imports so JVM unit tests execute deterministically.
 */
object BackdropParallax {
    const val FAR_PARALLAX_FACTOR: Float = 0.14f
    const val LANDMARK_PARALLAX_FACTOR: Float = 0.30f
    const val MID_PARALLAX_FACTOR: Float = 0.50f
    const val MOTE_PARALLAX_FACTOR: Float = 0.76f

    const val FAR_AMBIENT_DRIFT_SPEED: Float = 6.5f
    const val MID_AMBIENT_DRIFT_SPEED: Float = 0f
    const val TITLE_FAR_DRIFT_SPEED: Float = 9.0f
    const val TITLE_MID_DRIFT_SPEED: Float = 21.0f

    const val MOTE_COUNT: Int = 24
    const val TITLE_MOTE_COUNT: Int = 18

    private const val TWO_PI: Float = (2.0 * PI).toFloat()

    /**
     * Computes a continuous wrapped horizontal tile offset in (-tileWidth, 0f].
     * When [reducedMotion] is true, autonomous ambient drift is frozen to 0 while
     * camera-coupled parallax remains smooth across sector wrap boundaries.
     */
    fun computeLayerOffset(
        unwrappedCameraX: Float,
        tileWidth: Float,
        parallaxFactor: Float,
        animTime: Float = 0f,
        ambientDriftSpeed: Float = 0f,
        reducedMotion: Boolean = false,
    ): Float {
        if (tileWidth <= 0f) return 0f
        val drift = if (reducedMotion) 0f else animTime * ambientDriftSpeed
        val scroll = unwrappedCameraX * parallaxFactor + drift
        val raw = -(scroll % tileWidth)
        return when {
            raw > 0f -> raw - tileWidth
            raw <= -tileWidth -> raw + tileWidth
            else -> raw
        }
    }

    /**
     * Subtle vertical perspective offset by SectorTier index (0=UPPER, 1=MIDDLE, 2=LOWER)
     * so descending through conduits shifts midground depth cleanly without revealing edges.
     */
    fun computeTierVerticalOffset(tierIndex: Int, tierCount: Int, maxShift: Float = 14f): Float {
        if (tierCount <= 1 || maxShift <= 0f) return 0f
        val clamped = tierIndex.coerceIn(0, tierCount - 1)
        val norm = (clamped.toFloat() / (tierCount - 1).toFloat()) * 2f - 1f // -1 (UPPER) .. +1 (LOWER)
        return norm * maxShift
    }

    /**
     * Returns an animated phase/angle in radians, freezing at [phaseOffset] under [reducedMotion].
     */
    fun computeAnimatedPhase(
        animTime: Float,
        speedRadPerSec: Float,
        phaseOffset: Float = 0f,
        reducedMotion: Boolean = false,
    ): Float {
        return if (reducedMotion) phaseOffset else phaseOffset + animTime * speedRadPerSec
    }

    /**
     * Deterministic wrapped horizontal coordinate in [0, spanWidth) for background depth motes.
     */
    fun computeMoteLocalX(
        index: Int,
        spanWidth: Float,
        unwrappedCameraX: Float,
        animTime: Float,
        parallaxFactor: Float = MOTE_PARALLAX_FACTOR,
        reducedMotion: Boolean = false,
    ): Float {
        if (spanWidth <= 0f) return 0f
        val baseFraction = hashUnit(index, 17)
        val driftSpeed = if (reducedMotion) 0f else 10f + hashUnit(index, 31) * 18f
        val raw = (baseFraction * spanWidth - unwrappedCameraX * parallaxFactor - animTime * driftSpeed) % spanWidth
        return if (raw < 0f) raw + spanWidth else raw
    }

    /**
     * Deterministic vertical coordinate inside [minY, maxY] with gentle upward rise & sway.
     */
    fun computeMoteY(
        index: Int,
        minY: Float,
        maxY: Float,
        animTime: Float,
        reducedMotion: Boolean = false,
    ): Float {
        val height = (maxY - minY).coerceAtLeast(1f)
        val base = hashUnit(index, 53) * height
        if (reducedMotion) return minY + base
        val riseSpeed = 5f + hashUnit(index, 71) * 11f
        val yLinear = (base + animTime * riseSpeed) % height
        val sway = sin(animTime * (0.9f + hashUnit(index, 89) * 1.1f) + index * 1.37f) * 6f
        return (minY + yLinear + sway).coerceIn(minY, maxY)
    }

    fun moteRadius(index: Int): Float = 1.4f + hashUnit(index, 101) * 1.9f

    fun moteAlpha(index: Int, animTime: Float, reducedMotion: Boolean): Float {
        val base = 0.16f + hashUnit(index, 131) * 0.20f
        if (reducedMotion) return base
        val pulse = 0.72f + 0.28f * sin(animTime * (1.4f + hashUnit(index, 149) * 1.6f) + index * TWO_PI / MOTE_COUNT)
        return (base * pulse).coerceIn(0.08f, 0.42f)
    }

    /**
     * Blends a monochrome slate component with a target biome color component using
     * Crucible reveal progress and Void Ink blackout darkening.
     */
    fun blendRevealComponent(
        monoComponent: Float,
        colorComponent: Float,
        reveal: Float,
        voidActive: Boolean,
    ): Float {
        val t = reveal.coerceIn(0f, 1f)
        val blended = monoComponent + (colorComponent - monoComponent) * t
        val dark = if (voidActive) 0.18f else 1f
        return (blended * dark).coerceIn(0f, 1f)
    }

    fun hashUnit(index: Int, salt: Int): Float {
        var h = (index + 1) * 374761393 + salt * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return ((h and 0xFFFF).toFloat() / 65535f).coerceIn(0f, 1f)
    }
}
