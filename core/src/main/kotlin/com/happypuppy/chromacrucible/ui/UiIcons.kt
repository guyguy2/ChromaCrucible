package com.happypuppy.chromacrucible.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.chromacrucible.sim.SanctuarySeal
import com.happypuppy.chromacrucible.sim.UpgradeSlot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation ShapeRenderer vector iconography for Chroma Crucible HUD,
 * gameplay pads, title/setup/pause/end/sanctuary/high-score/about buttons,
 * settings toggles, and modal close controls.
 *
 * Caller must have an active ShapeRenderer.begin(ShapeType.Filled) pass
 * (with GameUiPrimitives.enableAlphaBlend() already called for translucent passes).
 */
object UiIcons {
    private const val DEG_TO_RAD = (PI / 180.0).toFloat()

    // Precomputed 8-tooth gear unit vectors (zero per-frame trig)
    private val GEAR_COS = FloatArray(8) { i -> cos(i * 45.0 * PI / 180.0).toFloat() }
    private val GEAR_SIN = FloatArray(8) { i -> sin(i * 45.0 * PI / 180.0).toFloat() }

    // Precomputed 5-point star unit vectors (10 alternating outer/inner vertices)
    private val STAR_COS = FloatArray(10) { i -> cos((90.0 + i * 36.0) * PI / 180.0).toFloat() }
    private val STAR_SIN = FloatArray(10) { i -> sin((90.0 + i * 36.0) * PI / 180.0).toFloat() }

    // Precomputed 8-point starburst unit vectors (16 alternating outer/inner vertices)
    private val NOVA_COS = FloatArray(16) { i -> cos((90.0 + i * 22.5) * PI / 180.0).toFloat() }
    private val NOVA_SIN = FloatArray(16) { i -> sin((90.0 + i * 22.5) * PI / 180.0).toFloat() }

    fun drawPauseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val barW = 5.2f * scale
        val barH = 18.0f * scale
        val gap = 6.0f * scale
        val corner = 1.8f * scale
        val bottomY = cy - barH * 0.5f
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - gap * 0.5f - barW, bottomY, barW, barH, corner, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx + gap * 0.5f, bottomY, barW, barH, corner, color)
    }

    fun drawSettingsGearIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        val innerR = 7.4f * scale
        val outerR = 12.6f * scale
        val halfW = 2.4f * scale
        for (i in 0 until 8) {
            val ux = GEAR_COS[i]
            val uy = GEAR_SIN[i]
            val px = -uy * halfW
            val py = ux * halfW
            val x1 = cx + ux * innerR
            val y1 = cy + uy * innerR
            val x2 = cx + ux * outerR
            val y2 = cy + uy * outerR
            drawQuad(
                shapes,
                x1 - px, y1 - py,
                x1 + px, y1 + py,
                x2 + px * 0.82f, y2 + py * 0.82f,
                x2 - px * 0.82f, y2 - py * 0.82f,
            )
        }
        shapes.circle(cx, cy, 9.2f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 4.3f * scale, 16)
    }

    fun drawSpeakerIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        shapes.rect(cx - 8.5f * scale, cy - 3.6f * scale, 4.2f * scale, 7.2f * scale)
        drawQuad(
            shapes,
            cx - 4.6f * scale, cy - 3.6f * scale,
            cx + 1.0f * scale, cy - 8.2f * scale,
            cx + 1.0f * scale, cy + 8.2f * scale,
            cx - 4.6f * scale, cy + 3.6f * scale,
        )
        if (!muted) {
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 3.2f * scale, 5.0f * scale, startDeg = 48f, endDeg = -48f, segments = 8)
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 6.8f * scale, 8.6f * scale, startDeg = 52f, endDeg = -52f, segments = 10)
        } else {
            drawThickLine(shapes, cx - 8.8f * scale, cy - 7.8f * scale, cx + 9.4f * scale, cy + 7.8f * scale, 2.3f * scale)
        }
    }

    fun drawMusicIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx - 5.2f * scale, cy - 5.2f * scale, 3.0f * scale, 12)
        shapes.circle(cx + 4.4f * scale, cy - 3.8f * scale, 3.0f * scale, 12)
        shapes.rect(cx - 3.2f * scale, cy - 5.2f * scale, 2.2f * scale, 12.2f * scale)
        shapes.rect(cx + 6.4f * scale, cy - 3.8f * scale, 2.2f * scale, 12.6f * scale)
        drawQuad(
            shapes,
            cx - 3.2f * scale, cy + 7.0f * scale,
            cx + 8.6f * scale, cy + 9.2f * scale,
            cx + 8.6f * scale, cy + 6.4f * scale,
            cx - 3.2f * scale, cy + 4.2f * scale,
        )
        if (muted) {
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.0f * scale, cx + 9.0f * scale, cy + 8.5f * scale, 2.4f * scale)
        }
    }

    fun drawHapticsIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 4.6f * scale, cy - 8.2f * scale, 9.2f * scale, 16.4f * scale, 2.0f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 3.0f * scale, cy - 5.4f * scale, 6.0f * scale, 10.8f * scale, 1.0f * scale, bgCutout)
        shapes.color = color
        if (!muted) {
            shapes.rect(cx - 7.8f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx + 6.0f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx - 10.6f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
            shapes.rect(cx + 9.0f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
        } else {
            drawThickLine(shapes, cx - 8.8f * scale, cy - 7.8f * scale, cx + 8.8f * scale, cy + 7.8f * scale, 2.3f * scale)
        }
    }

    fun drawMotionIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, reduced: Boolean, scale: Float = 1f) {
        shapes.color = color
        val r = 5.4f * scale
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale + r, cy, cx + 3.0f * scale, cy - r)
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale - r, cy, cx + 3.0f * scale, cy - r)
        if (!reduced) {
            shapes.rect(cx - 9.4f * scale, cy + 3.2f * scale, 6.6f * scale, 2.0f * scale)
            shapes.rect(cx - 10.8f * scale, cy - 1.0f * scale, 7.6f * scale, 2.0f * scale)
            shapes.rect(cx - 8.4f * scale, cy - 5.2f * scale, 5.6f * scale, 2.0f * scale)
        } else {
            shapes.rect(cx - 9.2f * scale, cy - 1.0f * scale, 5.8f * scale, 2.0f * scale)
        }
    }

    fun drawReticleIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx, cy, 8.8f * scale, 20)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 6.3f * scale, 18)
        shapes.color = color
        val t = 2.2f * scale
        shapes.rect(cx - 11.4f * scale, cy - t * 0.5f, 6.4f * scale, t)
        shapes.rect(cx + 5.0f * scale, cy - t * 0.5f, 6.4f * scale, t)
        shapes.rect(cx - t * 0.5f, cy + 5.0f * scale, t, 6.4f * scale)
        shapes.rect(cx - t * 0.5f, cy - 11.4f * scale, t, 6.4f * scale)
        shapes.circle(cx, cy, 2.3f * scale, 10)
        if (muted) {
            drawThickLine(shapes, cx - 9.2f * scale, cy - 8.8f * scale, cx + 9.2f * scale, cy + 8.8f * scale, 2.3f * scale)
        }
    }

    fun drawStarIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        val rOut = 10.6f * scale
        val rIn = 4.6f * scale
        for (i in 0 until 10) {
            val next = (i + 1) % 10
            val r1 = if (i % 2 == 0) rOut else rIn
            val r2 = if (next % 2 == 0) rOut else rIn
            shapes.triangle(
                cx, cy,
                cx + STAR_COS[i] * r1, cy + STAR_SIN[i] * r1,
                cx + STAR_COS[next] * r2, cy + STAR_SIN[next] * r2,
            )
        }
        if (muted) {
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.4f * scale, cx + 9.0f * scale, cy + 8.4f * scale, 2.3f * scale)
        }
    }

    fun drawSwapArrowsIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.rect(cx - 7.8f * scale, cy + 2.4f * scale, 10.2f * scale, 2.3f * scale)
        shapes.triangle(cx + 2.2f * scale, cy + 7.0f * scale, cx + 2.2f * scale, cy + 0.0f * scale, cx + 8.0f * scale, cy + 3.5f * scale)
        shapes.rect(cx - 2.4f * scale, cy - 4.7f * scale, 10.2f * scale, 2.3f * scale)
        shapes.triangle(cx - 2.2f * scale, cy + 0.0f * scale, cx - 2.2f * scale, cy - 7.0f * scale, cx - 8.0f * scale, cy - 3.5f * scale)
    }

    fun drawTrophyIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx - 8.2f * scale, cy + 5.4f * scale, 4.4f * scale, 14)
        shapes.circle(cx + 8.2f * scale, cy + 5.4f * scale, 4.4f * scale, 14)
        shapes.color = bgCutout
        shapes.circle(cx - 8.2f * scale, cy + 5.4f * scale, 2.2f * scale, 12)
        shapes.circle(cx + 8.2f * scale, cy + 5.4f * scale, 2.2f * scale, 12)

        shapes.color = color
        drawQuad(
            shapes,
            cx - 8.4f * scale, cy + 11.2f * scale,
            cx + 8.4f * scale, cy + 11.2f * scale,
            cx + 5.4f * scale, cy - 1.2f * scale,
            cx - 5.4f * scale, cy - 1.2f * scale,
        )
        shapes.circle(cx, cy - 0.6f * scale, 5.4f * scale, 16)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 9.4f * scale, cy + 9.4f * scale, 18.8f * scale, 2.6f * scale, 1.2f * scale, color)
        shapes.rect(cx - 2.0f * scale, cy - 8.4f * scale, 4.0f * scale, 5.8f * scale)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 6.8f * scale, cy - 10.2f * scale, 13.6f * scale, 2.8f * scale, 1.2f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 8.6f * scale, cy - 12.2f * scale, 17.2f * scale, 2.6f * scale, 1.2f * scale, color)
    }

    fun drawInfoIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx, cy, 12.2f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 9.8f * scale, 22)

        shapes.color = color
        shapes.circle(cx, cy + 5.2f * scale, 1.85f * scale, 12)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 1.65f * scale,
            cy - 6.6f * scale,
            3.3f * scale,
            8.8f * scale,
            1.4f * scale,
            color,
        )
    }

    fun drawRestartIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val rMid = 10.0f * scale
        val halfThick = 2.0f * scale
        shapes.color = color
        drawArcStroke(shapes, cx, cy, rMid - halfThick, rMid + halfThick, startDeg = -20f, endDeg = -310f, segments = 20)
        drawClockwiseArrowhead(shapes, cx, cy, rMid, angleDeg = 50f, tipLen = 6.8f * scale, backLen = 1.6f * scale, barbHalfW = 5.4f * scale)
    }

    fun drawHomeIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx - 13.0f * scale, cy + 0.5f * scale,
            cx + 13.0f * scale, cy + 0.5f * scale,
            cx, cy + 12.0f * scale,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 9.4f * scale,
            cy - 11.0f * scale,
            18.8f * scale,
            12.4f * scale,
            2.0f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 3.2f * scale,
            cy - 11.2f * scale,
            6.4f * scale,
            7.6f * scale,
            1.4f * scale,
            bgCutout,
        )
    }

    fun drawBackArrowIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 3.2f * scale
        val leftX = cx - 9.2f * scale
        val rightX = cx + 9.4f * scale
        drawThickLine(shapes, leftX + 2.0f * scale, cy, rightX, cy, thick)
        drawThickLine(shapes, leftX, cy, cx - 1.2f * scale, cy + 7.6f * scale, thick)
        drawThickLine(shapes, leftX, cy, cx - 1.2f * scale, cy - 7.6f * scale, thick)
        shapes.circle(leftX, cy, thick * 0.5f, 8)
        shapes.circle(rightX, cy, thick * 0.5f, 8)
        shapes.circle(cx - 1.2f * scale, cy + 7.6f * scale, thick * 0.5f, 8)
        shapes.circle(cx - 1.2f * scale, cy - 7.6f * scale, thick * 0.5f, 8)
    }

    fun drawCloseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val d = 8.0f * scale
        val thick = 3.1f * scale
        drawThickLine(shapes, cx - d, cy - d, cx + d, cy + d, thick)
        drawThickLine(shapes, cx - d, cy + d, cx + d, cy - d, thick)
        shapes.circle(cx - d, cy - d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx - d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy - d, thick * 0.5f, 8)
    }

    fun drawUpChevronIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.6f * scale
        drawThickLine(shapes, cx - 6.0f * scale, cy - 2.4f * scale, cx, cy + 4.0f * scale, thick)
        drawThickLine(shapes, cx + 6.0f * scale, cy - 2.4f * scale, cx, cy + 4.0f * scale, thick)
        shapes.circle(cx, cy + 4.0f * scale, thick * 0.5f, 8)
    }

    fun drawDownChevronIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.6f * scale
        drawThickLine(shapes, cx - 6.0f * scale, cy + 2.4f * scale, cx, cy - 4.0f * scale, thick)
        drawThickLine(shapes, cx + 6.0f * scale, cy + 2.4f * scale, cx, cy - 4.0f * scale, thick)
        shapes.circle(cx, cy - 4.0f * scale, thick * 0.5f, 8)
    }

    fun drawRightChevronIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.8f * scale
        drawThickLine(shapes, cx - 3.6f * scale, cy + 6.4f * scale, cx + 3.6f * scale, cy, thick)
        drawThickLine(shapes, cx - 3.6f * scale, cy - 6.4f * scale, cx + 3.6f * scale, cy, thick)
        shapes.circle(cx + 3.6f * scale, cy, thick * 0.5f, 8)
        shapes.circle(cx - 3.6f * scale, cy + 6.4f * scale, thick * 0.5f, 8)
        shapes.circle(cx - 3.6f * scale, cy - 6.4f * scale, thick * 0.5f, 8)
    }

    fun drawForwardArrowIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 3.0f * scale
        val leftX = cx - 9.0f * scale
        val rightX = cx + 9.0f * scale
        drawThickLine(shapes, leftX, cy, rightX - 2.0f * scale, cy, thick)
        drawThickLine(shapes, rightX, cy, cx + 1.2f * scale, cy + 7.2f * scale, thick)
        drawThickLine(shapes, rightX, cy, cx + 1.2f * scale, cy - 7.2f * scale, thick)
        shapes.circle(leftX, cy, thick * 0.5f, 8)
        shapes.circle(rightX, cy, thick * 0.5f, 8)
        shapes.circle(cx + 1.2f * scale, cy + 7.2f * scale, thick * 0.5f, 8)
        shapes.circle(cx + 1.2f * scale, cy - 7.2f * scale, thick * 0.5f, 8)
    }

    fun drawPlayIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx - 6.8f * scale, cy + 9.2f * scale,
            cx - 6.8f * scale, cy - 9.2f * scale,
            cx + 9.4f * scale, cy,
        )
    }

    fun drawCheckmarkIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.8f * scale
        val x1 = cx - 6.4f * scale
        val y1 = cy - 0.4f * scale
        val x2 = cx - 1.6f * scale
        val y2 = cy - 5.2f * scale
        val x3 = cx + 7.0f * scale
        val y3 = cy + 5.6f * scale
        drawThickLine(shapes, x1, y1, x2, y2, thick)
        drawThickLine(shapes, x2, y2, x3, y3, thick)
        shapes.circle(x1, y1, thick * 0.5f, 8)
        shapes.circle(x2, y2, thick * 0.5f, 8)
        shapes.circle(x3, y3, thick * 0.5f, 8)
    }

    fun drawStopwatchIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        val dialCy = cy - 1.4f * scale
        shapes.color = color
        // Top crown button & stem
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 3.6f * scale, dialCy + 10.6f * scale, 7.2f * scale, 2.4f * scale, 1.0f * scale, color)
        shapes.rect(cx - 1.4f * scale, dialCy + 8.6f * scale, 2.8f * scale, 2.4f * scale)
        // Side pusher
        drawThickLine(shapes, cx + 6.4f * scale, dialCy + 6.6f * scale, cx + 9.2f * scale, dialCy + 9.4f * scale, 2.4f * scale)
        // Bezel ring
        shapes.circle(cx, dialCy, 9.6f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, dialCy, 7.1f * scale, 20)
        // Hands + pivot
        shapes.color = color
        drawThickLine(shapes, cx, dialCy, cx, dialCy + 5.2f * scale, 2.0f * scale)
        drawThickLine(shapes, cx, dialCy, cx + 4.0f * scale, dialCy + 1.8f * scale, 1.9f * scale)
        shapes.circle(cx, dialCy, 1.6f * scale, 10)
    }

    fun drawLockIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        val shackleCy = cy + 3.2f * scale
        // Shackle U-arch
        drawArcStroke(shapes, cx, shackleCy, 3.8f * scale, 6.2f * scale, startDeg = 0f, endDeg = 180f, segments = 12)
        shapes.rect(cx - 6.2f * scale, cy + 0.4f * scale, 2.4f * scale, 3.0f * scale)
        shapes.rect(cx + 3.8f * scale, cy + 0.4f * scale, 2.4f * scale, 3.0f * scale)
        // Padlock body
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 8.4f * scale,
            cy - 9.4f * scale,
            16.8f * scale,
            11.4f * scale,
            2.4f * scale,
            color,
        )
        // Keyhole cutout
        shapes.color = bgCutout
        shapes.circle(cx, cy - 3.0f * scale, 2.1f * scale, 12)
        shapes.rect(cx - 1.1f * scale, cy - 6.8f * scale, 2.2f * scale, 3.8f * scale)
    }

    fun drawShieldIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Outer shield silhouette (top crest + tapered base)
        drawQuad(
            shapes,
            cx - 8.8f * scale, cy + 8.0f * scale,
            cx, cy + 11.0f * scale,
            cx + 8.8f * scale, cy + 8.0f * scale,
            cx, cy + 1.5f * scale,
        )
        drawQuad(
            shapes,
            cx - 8.8f * scale, cy + 8.0f * scale,
            cx + 8.8f * scale, cy + 8.0f * scale,
            cx + 7.4f * scale, cy - 1.6f * scale,
            cx - 7.4f * scale, cy - 1.6f * scale,
        )
        shapes.triangle(
            cx - 7.4f * scale, cy - 1.6f * scale,
            cx + 7.4f * scale, cy - 1.6f * scale,
            cx, cy - 11.2f * scale,
        )
        // Subtle inner crest cutout
        shapes.color = bgCutout
        shapes.triangle(
            cx - 4.4f * scale, cy + 4.4f * scale,
            cx + 4.4f * scale, cy + 4.4f * scale,
            cx, cy - 5.8f * scale,
        )
        shapes.color = color
        shapes.circle(cx, cy + 1.2f * scale, 1.8f * scale, 10)
    }

    fun drawTrashIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Lid handle & lid bar
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 3.6f * scale, cy + 8.0f * scale, 7.2f * scale, 2.6f * scale, 1.0f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 9.4f * scale, cy + 5.6f * scale, 18.8f * scale, 2.8f * scale, 1.2f * scale, color)
        // Tapered bin body
        drawQuad(
            shapes,
            cx - 7.6f * scale, cy + 4.4f * scale,
            cx + 7.6f * scale, cy + 4.4f * scale,
            cx + 6.0f * scale, cy - 9.8f * scale,
            cx - 6.0f * scale, cy - 9.8f * scale,
        )
        // Vertical slat cutouts
        shapes.color = bgCutout
        val slatW = 1.7f * scale
        shapes.rect(cx - 3.8f * scale, cy - 6.8f * scale, slatW, 8.6f * scale)
        shapes.rect(cx - 0.85f * scale, cy - 6.8f * scale, slatW, 8.6f * scale)
        shapes.rect(cx + 2.1f * scale, cy - 6.8f * scale, slatW, 8.6f * scale)
    }

    fun drawMedalIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Ribbon tails below medallion
        drawQuad(
            shapes,
            cx - 5.4f * scale, cy - 2.0f * scale,
            cx - 1.2f * scale, cy - 2.0f * scale,
            cx - 3.0f * scale, cy - 11.4f * scale,
            cx - 7.2f * scale, cy - 9.6f * scale,
        )
        drawQuad(
            shapes,
            cx + 1.2f * scale, cy - 2.0f * scale,
            cx + 5.4f * scale, cy - 2.0f * scale,
            cx + 7.2f * scale, cy - 9.6f * scale,
            cx + 3.0f * scale, cy - 11.4f * scale,
        )
        // Medallion disc
        val discCy = cy + 2.6f * scale
        shapes.circle(cx, discCy, 8.2f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, discCy, 5.4f * scale, 18)
        shapes.color = color
        shapes.circle(cx, discCy, 3.0f * scale, 14)
    }

    fun drawModernTouchIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Outer orb aura ring
        shapes.circle(cx, cy, 10.2f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 7.6f * scale, 20)
        // Central orb + 3 integrity satellite pips
        shapes.color = color
        shapes.circle(cx, cy, 4.0f * scale, 14)
        shapes.circle(cx, cy + 9.4f * scale, 2.0f * scale, 10)
        shapes.circle(cx - 8.2f * scale, cy - 4.8f * scale, 2.0f * scale, 10)
        shapes.circle(cx + 8.2f * scale, cy - 4.8f * scale, 2.0f * scale, 10)
    }

    fun drawClassicBounceIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.4f * scale
        // Floor bounce line
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 9.6f * scale, cy - 9.2f * scale, 19.2f * scale, 2.4f * scale, 1.0f * scale, color)
        // V-bounce trajectory from upper-left to floor to upper-right orb
        drawThickLine(shapes, cx - 8.0f * scale, cy + 4.4f * scale, cx - 1.2f * scale, cy - 6.8f * scale, thick)
        drawThickLine(shapes, cx - 1.2f * scale, cy - 6.8f * scale, cx + 6.4f * scale, cy + 5.6f * scale, thick)
        // Bouncing orb at peak
        shapes.circle(cx + 6.8f * scale, cy + 6.2f * scale, 4.0f * scale, 14)
    }

    fun drawJoystickIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Arcade base pedestal
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 9.6f * scale, cy - 9.4f * scale, 19.2f * scale, 5.2f * scale, 2.2f * scale, color)
        // Stem
        shapes.rect(cx - 1.8f * scale, cy - 4.4f * scale, 3.6f * scale, 9.2f * scale)
        // Stick ball top
        shapes.circle(cx, cy + 6.0f * scale, 5.2f * scale, 18)
    }

    fun drawDragTouchIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Center touch dot
        shapes.circle(cx, cy, 3.2f * scale, 14)
        // 4 directional slide arrows (N/S/E/W)
        shapes.triangle(cx - 3.2f * scale, cy + 5.6f * scale, cx + 3.2f * scale, cy + 5.6f * scale, cx, cy + 10.6f * scale)
        shapes.triangle(cx - 3.2f * scale, cy - 5.6f * scale, cx + 3.2f * scale, cy - 5.6f * scale, cx, cy - 10.6f * scale)
        shapes.triangle(cx + 5.6f * scale, cy - 3.2f * scale, cx + 5.6f * scale, cy + 3.2f * scale, cx + 10.6f * scale, cy)
        shapes.triangle(cx - 5.6f * scale, cy - 3.2f * scale, cx - 5.6f * scale, cy + 3.2f * scale, cx - 10.6f * scale, cy)
    }

    fun drawBoltIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx + 2.4f * scale, cy + 10.6f * scale,
            cx - 7.2f * scale, cy - 0.8f * scale,
            cx + 1.0f * scale, cy - 0.8f * scale,
        )
        shapes.triangle(
            cx - 1.0f * scale, cy + 0.8f * scale,
            cx + 7.2f * scale, cy + 0.8f * scale,
            cx - 2.4f * scale, cy - 10.6f * scale,
        )
    }

    fun drawThrustIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.8f * scale
        // Double forward speed chevrons (>>)
        drawThickLine(shapes, cx - 8.2f * scale, cy + 6.4f * scale, cx - 1.2f * scale, cy, thick)
        drawThickLine(shapes, cx - 8.2f * scale, cy - 6.4f * scale, cx - 1.2f * scale, cy, thick)
        drawThickLine(shapes, cx + 0.8f * scale, cy + 6.4f * scale, cx + 7.8f * scale, cy, thick)
        drawThickLine(shapes, cx + 0.8f * scale, cy - 6.4f * scale, cx + 7.8f * scale, cy, thick)
        shapes.circle(cx - 1.2f * scale, cy, thick * 0.5f, 8)
        shapes.circle(cx + 7.8f * scale, cy, thick * 0.5f, 8)
    }

    fun drawHoverIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Levitating orb above twin cushion bars
        shapes.circle(cx, cy + 3.8f * scale, 4.8f * scale, 16)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 8.6f * scale, cy - 4.4f * scale, 17.2f * scale, 2.5f * scale, 1.2f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 5.4f * scale, cy - 8.6f * scale, 10.8f * scale, 2.3f * scale, 1.1f * scale, color)
    }

    fun drawTwinShotIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Upper parallel shot bolt
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 9.0f * scale, cy + 2.6f * scale, 12.6f * scale, 3.2f * scale, 1.4f * scale, color)
        shapes.triangle(cx + 2.6f * scale, cy + 7.0f * scale, cx + 2.6f * scale, cy + 1.4f * scale, cx + 9.4f * scale, cy + 4.2f * scale)
        // Lower parallel shot bolt
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 9.0f * scale, cy - 5.8f * scale, 12.6f * scale, 3.2f * scale, 1.4f * scale, color)
        shapes.triangle(cx + 2.6f * scale, cy - 1.4f * scale, cx + 2.6f * scale, cy - 7.0f * scale, cx + 9.4f * scale, cy - 4.2f * scale)
    }

    fun drawFamiliarWingIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Stylized swooping winged spirit silhouette
        shapes.triangle(
            cx, cy + 1.4f * scale,
            cx - 11.4f * scale, cy + 8.6f * scale,
            cx - 4.6f * scale, cy - 4.6f * scale,
        )
        shapes.triangle(
            cx, cy + 1.4f * scale,
            cx + 11.4f * scale, cy + 8.6f * scale,
            cx + 4.6f * scale, cy - 4.6f * scale,
        )
        shapes.triangle(
            cx - 4.2f * scale, cy - 1.4f * scale,
            cx + 4.2f * scale, cy - 1.4f * scale,
            cx, cy - 9.6f * scale,
        )
        shapes.circle(cx, cy + 2.2f * scale, 3.0f * scale, 12)
    }

    fun drawSprayFanIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.4f * scale
        val ox = cx - 8.4f * scale
        shapes.circle(ox, cy, 2.8f * scale, 12)
        // 3 diverging spray rays
        drawThickLine(shapes, ox, cy, cx + 7.6f * scale, cy + 7.4f * scale, thick)
        drawThickLine(shapes, ox, cy, cx + 9.2f * scale, cy, thick)
        drawThickLine(shapes, ox, cy, cx + 7.6f * scale, cy - 7.4f * scale, thick)
        shapes.circle(cx + 7.6f * scale, cy + 7.4f * scale, 2.0f * scale, 8)
        shapes.circle(cx + 9.2f * scale, cy, 2.0f * scale, 8)
        shapes.circle(cx + 7.6f * scale, cy - 7.4f * scale, 2.0f * scale, 8)
    }

    fun drawBlastNovaIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val rOut = 11.2f * scale
        val rIn = 4.8f * scale
        for (i in 0 until 16) {
            val next = (i + 1) % 16
            val r1 = if (i % 2 == 0) rOut else rIn
            val r2 = if (next % 2 == 0) rOut else rIn
            shapes.triangle(
                cx, cy,
                cx + NOVA_COS[i] * r1, cy + NOVA_SIN[i] * r1,
                cx + NOVA_COS[next] * r2, cy + NOVA_SIN[next] * r2,
            )
        }
    }

    fun drawMagnetIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Horseshoe U-arch at top, pole legs extending down
        val archCy = cy + 1.6f * scale
        drawArcStroke(shapes, cx, archCy, 4.4f * scale, 8.0f * scale, startDeg = 0f, endDeg = 180f, segments = 14)
        shapes.rect(cx - 8.0f * scale, cy - 7.8f * scale, 3.6f * scale, 9.6f * scale)
        shapes.rect(cx + 4.4f * scale, cy - 7.8f * scale, 3.6f * scale, 9.6f * scale)
        // Contrasting pole tip notches
        shapes.color = GameUiPalette.TEXT_PRIMARY
        shapes.rect(cx - 8.0f * scale, cy - 9.4f * scale, 3.6f * scale, 2.2f * scale)
        shapes.rect(cx + 4.4f * scale, cy - 9.4f * scale, 3.6f * scale, 2.2f * scale)
    }

    fun drawHeartVesselIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Crisp stylized alchemical heart/vessel
        shapes.circle(cx - 4.4f * scale, cy + 2.8f * scale, 4.8f * scale, 16)
        shapes.circle(cx + 4.4f * scale, cy + 2.8f * scale, 4.8f * scale, 16)
        shapes.triangle(
            cx - 8.9f * scale, cy + 1.4f * scale,
            cx + 8.9f * scale, cy + 1.4f * scale,
            cx, cy - 9.6f * scale,
        )
    }

    fun drawUpgradeSlotIcon(
        shapes: ShapeRenderer,
        slot: UpgradeSlot,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        when (slot) {
            UpgradeSlot.THRUST -> drawThrustIcon(shapes, cx, cy, color, scale)
            UpgradeSlot.HOVER -> drawHoverIcon(shapes, cx, cy, color, scale)
            UpgradeSlot.TWIN -> drawTwinShotIcon(shapes, cx, cy, color, scale)
            UpgradeSlot.FAMILIAR -> drawFamiliarWingIcon(shapes, cx, cy, color, scale)
            UpgradeSlot.SPRAY -> drawSprayFanIcon(shapes, cx, cy, color, scale)
            UpgradeSlot.BLAST -> drawBlastNovaIcon(shapes, cx, cy, color, scale)
            UpgradeSlot.AEGIS -> drawShieldIcon(shapes, cx, cy, color, bgCutout, scale)
            UpgradeSlot.NONE -> drawStarIcon(shapes, cx, cy, color, muted = false, scale = scale)
        }
    }

    fun drawSanctuarySealIcon(
        shapes: ShapeRenderer,
        seal: SanctuarySeal,
        cx: Float,
        cy: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        when (seal) {
            SanctuarySeal.RETAIN_THRUST -> drawThrustIcon(shapes, cx, cy, color, scale)
            SanctuarySeal.TWIN_INITIATE -> drawTwinShotIcon(shapes, cx, cy, color, scale)
            SanctuarySeal.MAGNET_SURGE -> drawMagnetIcon(shapes, cx, cy, color, scale)
            SanctuarySeal.EXTRA_INTEGRITY -> drawHeartVesselIcon(shapes, cx, cy, color, scale)
            SanctuarySeal.BLAST_RESERVOIR -> drawBlastNovaIcon(shapes, cx, cy, color, scale)
        }
    }

    /**
     * Pill toggle switch for boolean setting rows with a non-color checkmark cue when ON.
     */
    fun drawToggleSwitch(
        shapes: ShapeRenderer,
        rightX: Float,
        cy: Float,
        enabled: Boolean,
        activeColor: Color = GameUiPalette.ACCENT_PRIMARY,
    ) {
        val w = 48f
        val h = 26f
        val x = rightX - w
        val y = cy - h * 0.5f
        val trackColor = if (enabled) activeColor else GameUiPalette.TOGGLE_OFF_TRACK
        GameUiPrimitives.drawRoundedRectFilled(shapes, x, y, w, h, h * 0.5f, trackColor)

        val thumbR = 9.4f
        val thumbCx = if (enabled) x + w - h * 0.5f else x + h * 0.5f
        shapes.color = if (enabled) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        shapes.circle(thumbCx, cy, thumbR, 18)
        if (enabled) {
            drawCheckmarkIcon(shapes, thumbCx, cy, activeColor, 0.56f)
        }
    }

    private fun drawArcStroke(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        startDeg: Float,
        endDeg: Float,
        segments: Int,
    ) {
        val step = (endDeg - startDeg) / segments
        var prevRad = startDeg * DEG_TO_RAD
        var prevCos = cos(prevRad)
        var prevSin = sin(prevRad)
        for (i in 1..segments) {
            val nextRad = (startDeg + step * i) * DEG_TO_RAD
            val nextCos = cos(nextRad)
            val nextSin = sin(nextRad)
            drawQuad(
                shapes,
                cx + prevCos * rIn, cy + prevSin * rIn,
                cx + prevCos * rOut, cy + prevSin * rOut,
                cx + nextCos * rOut, cy + nextSin * rOut,
                cx + nextCos * rIn, cy + nextSin * rIn,
            )
            prevCos = nextCos
            prevSin = nextSin
        }
    }

    private fun drawClockwiseArrowhead(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rMid: Float,
        angleDeg: Float,
        tipLen: Float,
        backLen: Float,
        barbHalfW: Float,
    ) {
        val rad = angleDeg * DEG_TO_RAD
        val ux = cos(rad)
        val uy = sin(rad)
        val tx = uy
        val ty = -ux
        val ax = cx + ux * rMid
        val ay = cy + uy * rMid
        shapes.triangle(
            ax + tx * tipLen, ay + ty * tipLen,
            ax - tx * backLen + ux * barbHalfW, ay - ty * backLen + uy * barbHalfW,
            ax - tx * backLen - ux * barbHalfW, ay - ty * backLen - uy * barbHalfW,
        )
    }

    private fun drawThickLine(shapes: ShapeRenderer, x1: Float, y1: Float, x2: Float, y2: Float, thickness: Float) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1e-4f) return
        val nx = -dy / len * (thickness * 0.5f)
        val ny = dx / len * (thickness * 0.5f)
        drawQuad(
            shapes,
            x1 - nx, y1 - ny,
            x1 + nx, y1 + ny,
            x2 + nx, y2 + ny,
            x2 - nx, y2 - ny,
        )
    }

    private fun drawQuad(
        shapes: ShapeRenderer,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        x4: Float, y4: Float,
    ) {
        shapes.triangle(x1, y1, x2, y2, x3, y3)
        shapes.triangle(x1, y1, x3, y3, x4, y4)
    }
}
