package com.happypuppy.chromacrucible.ui

import com.happypuppy.chromacrucible.platform.SafeAreaInsets
import kotlin.math.max
import kotlin.math.min

enum class ScreenRoute {
    SPLASH,
    TITLE,
    PLAY_SETUP,
    PLAYING,
    PAUSED,
    CONFIRM_RESTART,
    CONFIRM_MAIN_MENU,
    SANCTUARY_LAB,
    LEVEL_COMPLETE,
    GAME_OVER,
    CAMPAIGN_VICTORY,
    HIGH_SCORES,
    CONFIRM_RESET_SCORES,
    SETTINGS,
    ABOUT,
}

enum class BackKeyDecision {
    SKIP_SPLASH,
    PAUSE_GAME,
    RESUME_GAME,
    CANCEL_CONFIRM,
    RETURN_TO_HIGH_SCORES,
    CLOSE_SUB_MODAL,
    CONFIRM_MAIN_MENU,
    REQUEST_MAIN_MENU,
    UNHANDLED,
}

class RouteNavigator(initialRoute: ScreenRoute = ScreenRoute.SPLASH) {
    var route: ScreenRoute = initialRoute
    var routeBeforeSubModal: ScreenRoute = ScreenRoute.TITLE
        private set
    var routeBeforeConfirm: ScreenRoute = ScreenRoute.PAUSED
        private set
    var aboutOpenedFromSettings: Boolean = false
        private set

    fun openPlaySetup() {
        aboutOpenedFromSettings = false
        route = ScreenRoute.PLAY_SETUP
    }

    fun openHighScores() {
        aboutOpenedFromSettings = false
        if (route != ScreenRoute.CONFIRM_RESET_SCORES) {
            routeBeforeSubModal = if (route == ScreenRoute.TITLE || route == ScreenRoute.PAUSED) route else ScreenRoute.TITLE
        }
        route = ScreenRoute.HIGH_SCORES
    }

    fun openSettings() {
        if (route != ScreenRoute.ABOUT) {
            routeBeforeSubModal = route
        }
        aboutOpenedFromSettings = false
        route = ScreenRoute.SETTINGS
    }

    fun openAbout() {
        if (route == ScreenRoute.SETTINGS) {
            aboutOpenedFromSettings = true
        } else {
            aboutOpenedFromSettings = false
            routeBeforeSubModal = route
        }
        route = ScreenRoute.ABOUT
    }

    fun closeSubModal() {
        route = if (route == ScreenRoute.ABOUT && aboutOpenedFromSettings) {
            aboutOpenedFromSettings = false
            ScreenRoute.SETTINGS
        } else if (route == ScreenRoute.PLAY_SETUP || route == ScreenRoute.HIGH_SCORES) {
            aboutOpenedFromSettings = false
            ScreenRoute.TITLE
        } else {
            aboutOpenedFromSettings = false
            routeBeforeSubModal
        }
    }

    fun requestRestart() {
        routeBeforeConfirm = route
        route = ScreenRoute.CONFIRM_RESTART
    }

    fun requestMainMenu() {
        routeBeforeConfirm = route
        route = ScreenRoute.CONFIRM_MAIN_MENU
    }

    fun cancelConfirm(): ScreenRoute {
        route = routeBeforeConfirm
        return route
    }

    fun backKeyDecision(): BackKeyDecision = when (route) {
        ScreenRoute.SPLASH -> BackKeyDecision.SKIP_SPLASH
        ScreenRoute.PLAYING -> BackKeyDecision.PAUSE_GAME
        ScreenRoute.PAUSED -> BackKeyDecision.RESUME_GAME
        ScreenRoute.CONFIRM_RESTART, ScreenRoute.CONFIRM_MAIN_MENU -> BackKeyDecision.CANCEL_CONFIRM
        ScreenRoute.CONFIRM_RESET_SCORES -> BackKeyDecision.RETURN_TO_HIGH_SCORES
        ScreenRoute.SETTINGS, ScreenRoute.ABOUT, ScreenRoute.PLAY_SETUP, ScreenRoute.HIGH_SCORES -> BackKeyDecision.CLOSE_SUB_MODAL
        ScreenRoute.LEVEL_COMPLETE, ScreenRoute.GAME_OVER, ScreenRoute.CAMPAIGN_VICTORY -> BackKeyDecision.CONFIRM_MAIN_MENU
        ScreenRoute.SANCTUARY_LAB -> BackKeyDecision.REQUEST_MAIN_MENU
        ScreenRoute.TITLE -> BackKeyDecision.UNHANDLED
    }
}

fun shouldResetTargetsForModal(route: ScreenRoute): Boolean =
    route != ScreenRoute.TITLE && route != ScreenRoute.PLAYING && route != ScreenRoute.SPLASH

fun shouldRegisterHudPauseTarget(route: ScreenRoute): Boolean =
    route == ScreenRoute.PLAYING

class UiHitTargetList<T : Any>(capacity: Int = 28) {
    private val xs = FloatArray(capacity)
    private val ys = FloatArray(capacity)
    private val ws = FloatArray(capacity)
    private val hs = FloatArray(capacity)
    private val actions = arrayOfNulls<Any>(capacity)
    var count: Int = 0
        private set

    fun clear() {
        for (i in 0 until count) {
            actions[i] = null
        }
        count = 0
    }

    fun add(rect: RectBounds, action: T) {
        add(rect.x, rect.y, rect.w, rect.h, action)
    }

    fun add(x: Float, y: Float, w: Float, h: Float, action: T) {
        if (count >= actions.size) return
        val idx = count++
        xs[idx] = x
        ys[idx] = y
        ws[idx] = w
        hs[idx] = h
        actions[idx] = action
    }

    @Suppress("UNCHECKED_CAST")
    fun hitTest(px: Float, py: Float): T? {
        for (i in count - 1 downTo 0) {
            val x = xs[i]
            val y = ys[i]
            if (px >= x && px <= x + ws[i] && py >= y && py <= y + hs[i]) {
                return actions[i] as T?
            }
        }
        return null
    }
}

data class RectBounds(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
) {
    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= x + w && py >= y && py <= y + h
}

data class CircleBounds(
    val cx: Float,
    val cy: Float,
    val radius: Float,
) {
    fun contains(px: Float, py: Float): Boolean {
        val dx = px - cx
        val dy = py - cy
        return dx * dx + dy * dy <= radius * radius
    }
}

data class UiViewportFrame(
    val leftX: Float,
    val bottomY: Float,
    val worldW: Float,
    val worldH: Float,
    val safeLeft: Float,
    val safeTop: Float,
    val safeRight: Float,
    val safeBottom: Float,
    val minTouchWorld: Float,
) {
    val contentLeft: Float get() = leftX + safeLeft
    val contentRight: Float get() = leftX + worldW - safeRight
    val contentBottom: Float get() = bottomY + safeBottom
    val contentTop: Float get() = bottomY + worldH - safeTop
    val contentWidth: Float get() = max(120f, contentRight - contentLeft)
    val contentHeight: Float get() = max(120f, contentTop - contentBottom)
    val centerX: Float get() = leftX + worldW * 0.5f
    val centerY: Float get() = bottomY + worldH * 0.5f
}

data class GameplayControlGeometry(
    val hudBar: RectBounds,
    val pauseButton: RectBounds,
    val stickCenterX: Float,
    val stickCenterY: Float,
    val stickBaseRadius: Float,
    val stickKnobRadius: Float,
    val leftZoneMaxX: Float,
    val leftZoneMinX: Float,
    val leftZoneMaxY: Float,
    val swoopPad: CircleBounds,
    val fireOrBlastPad: CircleBounds,
    val secondaryBlastPad: CircleBounds?,
    val claimPad: CircleBounds,
)

object UiLayoutCalculator {
    const val BASE_WORLD_W = 960f
    const val BASE_WORLD_H = 540f
    const val STANDARD_CARD_MAX_W = 420f
    const val ABOUT_CARD_MAX_W = 500f
    const val ABOUT_TRUST_PILL_W = 400f
    const val CONFIRM_CARD_MAX_W = 480f
    const val END_CARD_MAX_W = 440f
    const val SETTINGS_CARD_MAX_W = 840f
    const val SETTINGS_CARD_MAX_H = 492f
    const val CARD_MAX_H = 460f
    const val TOUCH_FLOOR_DP = 48f
    const val HUD_UPGRADE_SLOT_W = 66f
    const val HUD_UPGRADE_SLOT_GAP = 4f
    const val HUD_UPGRADE_SLOT_COUNT = 7

    fun computeFrame(
        uiWorldW: Float,
        uiWorldH: Float,
        cameraPosX: Float,
        cameraPosY: Float,
        safePx: SafeAreaInsets,
        screenW: Float,
        screenH: Float,
        gdxUnitsPerDp: Float,
    ): UiViewportFrame {
        val leftX = cameraPosX - uiWorldW * 0.5f
        val bottomY = cameraPosY - uiWorldH * 0.5f
        val sx = if (screenW > 0f) uiWorldW / screenW else 1f
        val sy = if (screenH > 0f) uiWorldH / screenH else 1f
        val scaleToWorld = (sx + sy) * 0.5f
        val minTouchWorld = (TOUCH_FLOOR_DP * gdxUnitsPerDp * scaleToWorld).coerceAtLeast(48f)

        return UiViewportFrame(
            leftX = leftX,
            bottomY = bottomY,
            worldW = uiWorldW,
            worldH = uiWorldH,
            safeLeft = (safePx.left * sx).coerceAtLeast(10f),
            safeTop = (safePx.top * sy).coerceAtLeast(8f),
            safeRight = (safePx.right * sx).coerceAtLeast(10f),
            safeBottom = (safePx.bottom * sy).coerceAtLeast(8f),
            minTouchWorld = minTouchWorld,
        )
    }

    fun standardModalCard(frame: UiViewportFrame, desiredW: Float = 420f, desiredH: Float = 380f): RectBounds {
        val w = min(STANDARD_CARD_MAX_W, min(desiredW, frame.contentWidth - 24f)).coerceAtLeast(280f)
        val h = min(CARD_MAX_H, min(desiredH, frame.contentHeight - 20f)).coerceAtLeast(220f)
        return RectBounds(
            x = frame.centerX - w * 0.5f,
            y = frame.centerY - h * 0.5f,
            w = w,
            h = h,
        )
    }

    fun aboutModalCard(frame: UiViewportFrame): RectBounds {
        val w = min(ABOUT_CARD_MAX_W, frame.contentWidth - 24f).coerceAtLeast(320f)
        val h = min(CARD_MAX_H, min(456f, frame.contentHeight - 20f)).coerceAtLeast(280f)
        return RectBounds(
            x = frame.centerX - w * 0.5f,
            y = frame.centerY - h * 0.5f,
            w = w,
            h = h,
        )
    }

    fun confirmModalCard(frame: UiViewportFrame): RectBounds {
        val w = min(CONFIRM_CARD_MAX_W, frame.contentWidth - 24f).coerceAtLeast(320f)
        val h = min(CARD_MAX_H, min(244f, frame.contentHeight - 20f)).coerceAtLeast(210f)
        return RectBounds(
            x = frame.centerX - w * 0.5f,
            y = frame.centerY - h * 0.5f,
            w = w,
            h = h,
        )
    }

    fun endModalCard(frame: UiViewportFrame): RectBounds {
        val w = min(END_CARD_MAX_W, frame.contentWidth - 24f).coerceAtLeast(320f)
        val h = min(CARD_MAX_H, min(360f, frame.contentHeight - 20f)).coerceAtLeast(260f)
        return RectBounds(
            x = frame.centerX - w * 0.5f,
            y = frame.centerY - h * 0.5f,
            w = w,
            h = h,
        )
    }

    fun computeHudUpgradeBarOriginX(
        frame: UiViewportFrame,
        geo: GameplayControlGeometry,
        leftHandedHud: Boolean,
    ): Float {
        val bar = geo.hudBar
        val pauseRect = geo.pauseButton
        val clusterLeft = if (leftHandedHud) pauseRect.x + pauseRect.w + 12f else bar.x + 12f
        val rightEdge = if (leftHandedHud) bar.x + bar.w - 14f else pauseRect.x - 12f
        val totalSlotsW = HUD_UPGRADE_SLOT_W * HUD_UPGRADE_SLOT_COUNT + HUD_UPGRADE_SLOT_GAP * (HUD_UPGRADE_SLOT_COUNT - 1)
        val minX = clusterLeft + 176f
        val maxX = max(minX, rightEdge - 112f - totalSlotsW)
        return (frame.centerX - totalSlotsW * 0.5f).coerceIn(minX, maxX)
    }

    fun settingsModalCard(frame: UiViewportFrame): RectBounds {
        val w = min(SETTINGS_CARD_MAX_W, frame.contentWidth - 24f).coerceAtLeast(320f)
        val desiredH = if (frame.minTouchWorld > 54f) SETTINGS_CARD_MAX_H else CARD_MAX_H
        val h = min(desiredH, frame.contentHeight - 12f).coerceAtLeast(280f)
        val safeCenterY = (frame.contentBottom + frame.contentTop) * 0.5f
        return RectBounds(
            x = frame.centerX - w * 0.5f,
            y = safeCenterY - h * 0.5f,
            w = w,
            h = h,
        )
    }

    fun computeGameplayControls(
        frame: UiViewportFrame,
        leftHandedHud: Boolean,
        autoFireEnabled: Boolean,
    ): GameplayControlGeometry {
        val minTouch = frame.minTouchWorld
        val hudH = max(64f, minTouch + 12f)
        val hudBar = RectBounds(
            x = frame.contentLeft,
            y = frame.contentTop - hudH,
            w = frame.contentWidth,
            h = hudH,
        )

        val pauseSize = max(48f, minTouch)
        val pauseButton = RectBounds(
            x = if (leftHandedHud) hudBar.x + 8f else hudBar.x + hudBar.w - pauseSize - 8f,
            y = hudBar.y + (hudBar.h - pauseSize) * 0.5f,
            w = pauseSize,
            h = pauseSize,
        )

        val minPadDiameter = max(84f, minTouch + 8f)
        val primaryRadius = max(46f, minPadDiameter * 0.5f)
        val claimRadius = max(42f, max(48f, minTouch) * 0.5f)
        val blastSmallRadius = max(42f, max(48f, minTouch) * 0.5f)

        val marginX = 24f
        val marginY = 24f
        val stickBaseRadius = 66f
        val stickKnobRadius = 28f

        val stickCenterY = frame.contentBottom + marginY + stickBaseRadius
        val primaryY = frame.contentBottom + marginY + primaryRadius
        val gap = 14f

        val stickCenterX: Float
        val fireBlastCenterX: Float
        val swoopCenterX: Float
        val claimCenterX: Float
        val leftZoneMinX: Float
        val leftZoneMaxX: Float

        if (!leftHandedHud) {
            stickCenterX = frame.contentLeft + marginX + stickBaseRadius
            fireBlastCenterX = frame.contentRight - marginX - primaryRadius
            swoopCenterX = fireBlastCenterX - primaryRadius * 2f - gap
            claimCenterX = swoopCenterX
            leftZoneMinX = frame.leftX
            leftZoneMaxX = frame.leftX + frame.worldW * 0.44f
        } else {
            stickCenterX = frame.contentRight - marginX - stickBaseRadius
            fireBlastCenterX = frame.contentLeft + marginX + primaryRadius
            swoopCenterX = fireBlastCenterX + primaryRadius * 2f + gap
            claimCenterX = swoopCenterX
            leftZoneMinX = frame.leftX + frame.worldW * 0.56f
            leftZoneMaxX = frame.leftX + frame.worldW
        }

        val swoopPad = CircleBounds(swoopCenterX, primaryY, primaryRadius)
        val fireOrBlastPad = CircleBounds(fireBlastCenterX, primaryY, primaryRadius)
        val claimPad = CircleBounds(claimCenterX, primaryY + primaryRadius + claimRadius + gap, claimRadius)
        val secondaryBlastPad = if (!autoFireEnabled) {
            CircleBounds(fireBlastCenterX, primaryY + primaryRadius + blastSmallRadius + gap, blastSmallRadius)
        } else {
            null
        }

        return GameplayControlGeometry(
            hudBar = hudBar,
            pauseButton = pauseButton,
            stickCenterX = stickCenterX,
            stickCenterY = stickCenterY,
            stickBaseRadius = stickBaseRadius,
            stickKnobRadius = stickKnobRadius,
            leftZoneMinX = leftZoneMinX,
            leftZoneMaxX = leftZoneMaxX,
            leftZoneMaxY = frame.bottomY + 360f,
            swoopPad = swoopPad,
            fireOrBlastPad = fireOrBlastPad,
            secondaryBlastPad = secondaryBlastPad,
            claimPad = claimPad,
        )
    }
}
