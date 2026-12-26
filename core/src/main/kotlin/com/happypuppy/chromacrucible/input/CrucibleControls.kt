package com.happypuppy.chromacrucible.input

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.chromacrucible.sim.ControlScheme
import com.happypuppy.chromacrucible.sim.SimInput
import com.happypuppy.chromacrucible.sim.UpgradeBarState
import com.happypuppy.chromacrucible.sim.UpgradeSlot
import com.happypuppy.chromacrucible.ui.CrucibleTypography
import com.happypuppy.chromacrucible.ui.GameUiPalette
import com.happypuppy.chromacrucible.ui.GameUiPrimitives
import com.happypuppy.chromacrucible.ui.GameplayControlGeometry
import com.happypuppy.chromacrucible.ui.UiIcons
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow

class CrucibleControls {
    private var movePointerId: Int = -1
    private var swoopPointerId: Int = -1
    private var claimPointerId: Int = -1
    private var fireBlastPointerId: Int = -1
    private var secondaryBlastPointerId: Int = -1

    private var moveOriginX: Float = 0f
    private var moveOriginY: Float = 0f
    private var lastMoveX: Float = 0f
    private var lastMoveY: Float = 0f
    private var knobOffsetX: Float = 0f
    private var knobOffsetY: Float = 0f
    private var touchAxisX: Float = 0f
    private var touchAxisY: Float = 0f

    private var swoopDownX: Float = 0f
    private var swoopDownY: Float = 0f
    private var lastSwoopX: Float = 0f
    private var lastSwoopY: Float = 0f
    private var swoopHoldSec: Float = 0f
    private var swoopDragged: Boolean = false
    private var tetherDeltaX: Float = 0f
    private var tetherDeltaY: Float = 0f

    private var queuedSwoopTap: Boolean = false
    private var queuedClaim: Boolean = false
    private var queuedBlast: Boolean = false
    private var touchFireHeld: Boolean = false

    private val layout = GlyphLayout()
    private val scratchInput = SimInput()
    private var lastBlastCharges: Int = -1
    private var cachedBlastCountLabel: String = "0"

    fun reset() {
        movePointerId = -1
        swoopPointerId = -1
        claimPointerId = -1
        fireBlastPointerId = -1
        secondaryBlastPointerId = -1
        knobOffsetX = 0f
        knobOffsetY = 0f
        touchAxisX = 0f
        touchAxisY = 0f
        swoopHoldSec = 0f
        swoopDragged = false
        tetherDeltaX = 0f
        tetherDeltaY = 0f
        queuedSwoopTap = false
        queuedClaim = false
        queuedBlast = false
        touchFireHeld = false
    }

    fun onTouchDown(
        pointer: Int,
        ux: Float,
        uy: Float,
        geo: GameplayControlGeometry,
        scheme: ControlScheme,
        autoFireEnabled: Boolean,
    ): Boolean {
        if (swoopPointerId == -1 && geo.swoopPad.contains(ux, uy)) {
            swoopPointerId = pointer
            swoopDownX = ux
            swoopDownY = uy
            lastSwoopX = ux
            lastSwoopY = uy
            swoopHoldSec = 0f
            swoopDragged = false
            return true
        }
        if (claimPointerId == -1 && geo.claimPad.contains(ux, uy)) {
            claimPointerId = pointer
            queuedClaim = true
            return true
        }
        if (fireBlastPointerId == -1 && geo.fireOrBlastPad.contains(ux, uy)) {
            fireBlastPointerId = pointer
            if (autoFireEnabled) {
                queuedBlast = true
            } else {
                touchFireHeld = true
            }
            return true
        }
        val sec = geo.secondaryBlastPad
        if (secondaryBlastPointerId == -1 && sec != null && sec.contains(ux, uy)) {
            secondaryBlastPointerId = pointer
            queuedBlast = true
            return true
        }

        if (movePointerId == -1 && ux >= geo.leftZoneMinX && ux <= geo.leftZoneMaxX && uy <= geo.leftZoneMaxY) {
            movePointerId = pointer
            moveOriginX = ux
            moveOriginY = uy
            lastMoveX = ux
            lastMoveY = uy
            if (scheme == ControlScheme.STICK) {
                updateStick(ux, uy, geo)
            }
            return true
        }
        return false
    }

    fun onTouchDragged(
        pointer: Int,
        ux: Float,
        uy: Float,
        geo: GameplayControlGeometry,
        scheme: ControlScheme,
    ): Boolean {
        if (pointer == movePointerId) {
            if (scheme == ControlScheme.STICK) {
                updateStick(ux, uy, geo)
            } else {
                val dx = ux - lastMoveX
                val dy = uy - lastMoveY
                lastMoveX = ux
                lastMoveY = uy
                if (hypot(dx, dy) >= 2.5f) {
                    touchAxisX = (touchAxisX + dx / 28f).coerceIn(-1f, 1f)
                    touchAxisY = (touchAxisY + dy / 28f).coerceIn(-1f, 1f)
                }
            }
            return true
        }
        if (pointer == swoopPointerId) {
            val totalMove = hypot(ux - swoopDownX, uy - swoopDownY)
            if (totalMove > 12f) {
                swoopDragged = true
            }
            val dx = ux - lastSwoopX
            val dy = uy - lastSwoopY
            lastSwoopX = ux
            lastSwoopY = uy
            if (swoopDragged) {
                tetherDeltaX += dx * 1.4f
                tetherDeltaY += dy * 1.4f
            }
            return true
        }
        return false
    }

    fun onTouchUp(pointer: Int): Boolean {
        return when (pointer) {
            movePointerId -> {
                movePointerId = -1
                knobOffsetX = 0f
                knobOffsetY = 0f
                touchAxisX = 0f
                touchAxisY = 0f
                true
            }
            swoopPointerId -> {
                if (!swoopDragged && swoopHoldSec < 0.25f) {
                    queuedSwoopTap = true
                }
                swoopPointerId = -1
                swoopDragged = false
                swoopHoldSec = 0f
                true
            }
            claimPointerId -> {
                claimPointerId = -1
                true
            }
            fireBlastPointerId -> {
                fireBlastPointerId = -1
                touchFireHeld = false
                true
            }
            secondaryBlastPointerId -> {
                secondaryBlastPointerId = -1
                true
            }
            else -> false
        }
    }

    fun onKeyDown(keycode: Int): Boolean {
        return when (keycode) {
            Input.Keys.SHIFT_LEFT, Input.Keys.SHIFT_RIGHT, Input.Keys.E -> {
                queuedClaim = true
                true
            }
            Input.Keys.J, Input.Keys.ENTER -> {
                queuedSwoopTap = true
                true
            }
            Input.Keys.K, Input.Keys.B -> {
                queuedBlast = true
                true
            }
            else -> false
        }
    }

    fun pollInput(
        dt: Float,
        autoFireEnabled: Boolean,
        autoClaimEnabled: Boolean,
        scheme: ControlScheme,
    ): SimInput {
        if (swoopPointerId != -1) {
            swoopHoldSec += dt
        }
        if (scheme == ControlScheme.RELATIVE_DRAG && movePointerId != -1) {
            // Gently decay relative drag delta toward zero if thumb pauses
            val decay = computeDragDecay(dt)
            touchAxisX *= decay
            touchAxisY *= decay
            if (abs(touchAxisX) < 0.04f) touchAxisX = 0f
            if (abs(touchAxisY) < 0.04f) touchAxisY = 0f
        }

        var kx = 0f
        var ky = 0f
        if (Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT)) kx -= 1f
        if (Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) kx += 1f
        if (Gdx.input.isKeyPressed(Input.Keys.W) || Gdx.input.isKeyPressed(Input.Keys.UP)) ky += 1f
        if (Gdx.input.isKeyPressed(Input.Keys.S) || Gdx.input.isKeyPressed(Input.Keys.DOWN)) ky -= 1f

        val mx = if (kx != 0f || ky != 0f) kx else touchAxisX
        val my = if (kx != 0f || ky != 0f) ky else touchAxisY
        val len = hypot(mx, my)
        val normX = if (len > 1f) mx / len else mx
        val normY = if (len > 1f) my / len else my

        val keyFire = Gdx.input.isKeyPressed(Input.Keys.SPACE)
        val swoopTap = queuedSwoopTap
        val claim = queuedClaim
        val blast = queuedBlast
        val tdx = tetherDeltaX
        val tdy = tetherDeltaY
        val tetherActive = swoopPointerId != -1 && (swoopDragged || swoopHoldSec >= 0.22f)

        queuedSwoopTap = false
        queuedClaim = false
        queuedBlast = false
        tetherDeltaX = 0f
        tetherDeltaY = 0f

        return scratchInput.set(
            moveX = normX,
            moveY = normY,
            fireHeld = touchFireHeld || keyFire,
            claimPressed = claim,
            swoopTapped = swoopTap,
            tetherActive = tetherActive,
            tetherDeltaX = tdx,
            tetherDeltaY = tdy,
            blastPressed = blast,
            autoFireEnabled = autoFireEnabled,
            autoClaimEnabled = autoClaimEnabled,
        )
    }

    fun render(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        fontScaleFactor: Float,
        geo: GameplayControlGeometry,
        upgradeBar: UpgradeBarState,
        blastCharges: Int,
        autoFireEnabled: Boolean,
        scheme: ControlScheme,
        pulseTime: Float,
        reducedMotion: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Left stick / relative drag ring
        val ringCx = if (scheme == ControlScheme.STICK) geo.stickCenterX else if (movePointerId != -1) moveOriginX else geo.stickCenterX
        val ringCy = if (scheme == ControlScheme.STICK) geo.stickCenterY else if (movePointerId != -1) moveOriginY else geo.stickCenterY
        shapes.setColor(0.067f, 0.094f, 0.173f, 0.48f)
        shapes.circle(ringCx, ringCy, geo.stickBaseRadius, 32)
        shapes.setColor(0.133f, 0.827f, 0.933f, if (movePointerId != -1) 0.82f else 0.45f)
        shapes.circle(ringCx + knobOffsetX, ringCy + knobOffsetY, geo.stickKnobRadius, 24)

        // SWOOP pad
        drawPadFill(shapes, geo.swoopPad.cx, geo.swoopPad.cy, geo.swoopPad.radius, GameUiPalette.ACCENT_PRIMARY, swoopPointerId != -1)

        // FIRE or BLAST primary pad
        val primaryAccent = if (autoFireEnabled) GameUiPalette.ACCENT_VIOLET else GameUiPalette.ACCENT_DANGER
        drawPadFill(shapes, geo.fireOrBlastPad.cx, geo.fireOrBlastPad.cy, geo.fireOrBlastPad.radius, primaryAccent, fireBlastPointerId != -1)

        // Optional secondary BLAST pad when Auto-Fire is OFF
        geo.secondaryBlastPad?.let { sec ->
            drawPadFill(shapes, sec.cx, sec.cy, sec.radius, GameUiPalette.ACCENT_VIOLET, secondaryBlastPointerId != -1)
        }

        // CLAIM pad (pulses amber/cyan when Upgrade Bar cursor > 0)
        val hasUpgradeReady = upgradeBar.cursorSlot > 0
        val readySlot = UpgradeSlot.fromSlot(upgradeBar.cursorSlot)
        val claimPulse = if (hasUpgradeReady && !reducedMotion) (0.5f + 0.5f * kotlin.math.sin(pulseTime * 7f)) else 1f
        val claimColor = if (hasUpgradeReady) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_SECONDARY
        shapes.setColor(
            claimColor.r,
            claimColor.g,
            claimColor.b,
            if (hasUpgradeReady) 0.25f + 0.25f * claimPulse else 0.14f,
        )
        shapes.circle(geo.claimPad.cx, geo.claimPad.cy, geo.claimPad.radius, 28)

        // Pad icons (zero-alloc vector glyphs inside the filled pass)
        UiIcons.drawFamiliarWingIcon(shapes, geo.swoopPad.cx, geo.swoopPad.cy + 9f, GameUiPalette.TEXT_PRIMARY, 1.05f)
        if (autoFireEnabled) {
            UiIcons.drawBlastNovaIcon(shapes, geo.fireOrBlastPad.cx, geo.fireOrBlastPad.cy + 9f, GameUiPalette.TEXT_PRIMARY, 1.08f)
        } else {
            UiIcons.drawReticleIcon(shapes, geo.fireOrBlastPad.cx, geo.fireOrBlastPad.cy, GameUiPalette.TEXT_PRIMARY, GameUiPalette.BG_CANVAS, muted = false, scale = 1.45f)
            geo.secondaryBlastPad?.let { sec ->
                UiIcons.drawBlastNovaIcon(shapes, sec.cx, sec.cy + 8f, GameUiPalette.TEXT_PRIMARY, 0.92f)
            }
        }
        if (readySlot != UpgradeSlot.NONE) {
            UiIcons.drawUpgradeSlotIcon(shapes, readySlot, geo.claimPad.cx, geo.claimPad.cy + 9f, GameUiPalette.ACCENT_WARN, GameUiPalette.BG_CANVAS, 0.96f)
        } else {
            UiIcons.drawStarIcon(shapes, geo.claimPad.cx, geo.claimPad.cy, GameUiPalette.TEXT_SECONDARY, muted = false, scale = 1.15f)
        }
        shapes.end()

        shapes.begin(ShapeRenderer.ShapeType.Line)
        shapes.setColor(0.133f, 0.827f, 0.933f, 0.65f)
        shapes.circle(ringCx, ringCy, geo.stickBaseRadius, 32)
        drawPadRing(shapes, geo.swoopPad.cx, geo.swoopPad.cy, geo.swoopPad.radius, GameUiPalette.ACCENT_PRIMARY, swoopPointerId != -1)
        drawPadRing(shapes, geo.fireOrBlastPad.cx, geo.fireOrBlastPad.cy, geo.fireOrBlastPad.radius, primaryAccent, fireBlastPointerId != -1)
        geo.secondaryBlastPad?.let { sec ->
            drawPadRing(shapes, sec.cx, sec.cy, sec.radius, GameUiPalette.ACCENT_VIOLET, secondaryBlastPointerId != -1)
        }
        shapes.setColor(claimColor.r, claimColor.g, claimColor.b, if (hasUpgradeReady) 0.95f else 0.45f)
        shapes.circle(geo.claimPad.cx, geo.claimPad.cy, geo.claimPad.radius, 28)
        shapes.end()

        // Concise pad sub-labels / numeric badges (FIRE & idle CLAIM are icon-only)
        batch.begin()
        val countScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.HUD_CONTROL_MEDIUM)
        val compactScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.HUD_CONTROL_COMPACT)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SWOOP", geo.swoopPad.cx, geo.swoopPad.cy - 17f, compactScale, GameUiPalette.TEXT_PRIMARY)

        if (blastCharges != lastBlastCharges) {
            lastBlastCharges = blastCharges
            cachedBlastCountLabel = blastCharges.toString()
        }

        if (autoFireEnabled) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, cachedBlastCountLabel, geo.fireOrBlastPad.cx, geo.fireOrBlastPad.cy - 18f, countScale, GameUiPalette.TEXT_PRIMARY)
        } else {
            geo.secondaryBlastPad?.let { sec ->
                GameUiPrimitives.drawCenteredText(batch, font, layout, cachedBlastCountLabel, sec.cx, sec.cy - 16f, compactScale, GameUiPalette.TEXT_PRIMARY)
            }
        }

        if (readySlot != UpgradeSlot.NONE) {
            GameUiPrimitives.drawCenteredText(
                batch,
                font,
                layout,
                readySlot.shortLabel,
                geo.claimPad.cx,
                geo.claimPad.cy - 15f,
                compactScale,
                GameUiPalette.ACCENT_WARN,
            )
        }
        batch.end()
    }

    private fun updateStick(ux: Float, uy: Float, geo: GameplayControlGeometry) {
        var dx = ux - geo.stickCenterX
        var dy = uy - geo.stickCenterY
        val len = hypot(dx, dy)
        if (len > geo.stickBaseRadius && len > 0f) {
            val s = geo.stickBaseRadius / len
            dx *= s
            dy *= s
        }
        knobOffsetX = dx
        knobOffsetY = dy

        val norm = (len / geo.stickBaseRadius).coerceAtMost(1f)
        val deadzone = 0.12f
        if (norm < deadzone || len == 0f) {
            touchAxisX = 0f
            touchAxisY = 0f
        } else {
            val remapped = ((norm - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
            touchAxisX = (dx / len) * remapped
            touchAxisY = (dy / len) * remapped
        }
    }

    private fun drawPadFill(shapes: ShapeRenderer, cx: Float, cy: Float, r: Float, accent: Color, active: Boolean) {
        shapes.setColor(accent.r, accent.g, accent.b, if (active) 0.44f else 0.22f)
        shapes.circle(cx, cy, r, 32)
    }

    private fun drawPadRing(shapes: ShapeRenderer, cx: Float, cy: Float, r: Float, accent: Color, active: Boolean) {
        shapes.setColor(accent.r, accent.g, accent.b, if (active) 0.95f else 0.65f)
        shapes.circle(cx, cy, r, 32)
    }

    companion object {
        internal fun computeDragDecay(dt: Float): Float = 0.88f.pow(dt.coerceAtLeast(0f) * 60f)
    }
}
