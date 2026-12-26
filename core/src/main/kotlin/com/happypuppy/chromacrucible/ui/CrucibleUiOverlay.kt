package com.happypuppy.chromacrucible.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.chromacrucible.platform.PlatformBridge
import com.happypuppy.chromacrucible.render.BackdropParallax
import com.happypuppy.chromacrucible.render.CrucibleSprites
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.happypuppy.chromacrucible.sim.ControlScheme
import com.happypuppy.chromacrucible.sim.CrucibleEngine
import com.happypuppy.chromacrucible.sim.CrucibleSaveData
import com.happypuppy.chromacrucible.sim.CrucibleSettings
import com.happypuppy.chromacrucible.sim.GameMode
import com.happypuppy.chromacrucible.sim.GamePhase
import com.happypuppy.chromacrucible.sim.ParMedal
import com.happypuppy.chromacrucible.sim.PresetMode
import com.happypuppy.chromacrucible.sim.RealmCatalog
import com.happypuppy.chromacrucible.sim.SanctuarySeal
import com.happypuppy.chromacrucible.sim.SectorTier
import com.happypuppy.chromacrucible.sim.SectorWorld
import com.happypuppy.chromacrucible.sim.UpgradeSlot
import kotlin.math.max

sealed interface UiAction {
    data object SkipSplash : UiAction
    data object ResumeCampaign : UiAction
    data class OpenSetup(val timeAttack: Boolean) : UiAction
    data object OpenHighScores : UiAction
    data object OpenSettings : UiAction
    data object OpenAbout : UiAction
    data object CloseSubModal : UiAction
    data class StartCampaign(val preset: PresetMode) : UiAction
    data class StartTimeAttackRealm(val realmId: Int) : UiAction
    data object StartTimeAttackSprint : UiAction
    data object PauseGame : UiAction
    data object ResumeGame : UiAction
    data object RequestRestart : UiAction
    data object ConfirmRestart : UiAction
    data object RequestMainMenu : UiAction
    data object ConfirmMainMenu : UiAction
    data object CancelConfirm : UiAction
    data class SelectSanctuarySeal(val seal: SanctuarySeal) : UiAction
    data object SkipSanctuary : UiAction
    data object PlayAgain : UiAction
    data class SwitchHighScoreTab(val tab: HighScoreTab) : UiAction
    data object RequestResetScores : UiAction
    data object ConfirmResetScores : UiAction
    data object ToggleSound : UiAction
    data object ToggleMusic : UiAction
    data object ToggleHaptics : UiAction
    data object CycleDefaultPreset : UiAction
    data object ToggleControlScheme : UiAction
    data object ToggleAutoFire : UiAction
    data object ToggleAutoClaim : UiAction
    data object ToggleLeftHanded : UiAction
    data object ToggleReducedMotion : UiAction
    data object OpenPrivacyPolicy : UiAction
    data object OpenRateApp : UiAction
    data class ToggleSetupTab(val timeAttack: Boolean) : UiAction
    data class SelectSetupPreset(val preset: PresetMode) : UiAction
}

enum class HighScoreTab {
    MODERN,
    CLASSIC,
    MEDALS,
}

private enum class ConfirmIconKind {
    RESTART,
    HOME,
    TRASH,
}

class CrucibleUiOverlay(
    private val sprites: CrucibleSprites,
    private val fontScaleFactor: Float,
    private val platformBridge: PlatformBridge,
) {
    private val layout = GlyphLayout()
    private val targets = UiHitTargetList<UiAction>(28)

    var setupTimeAttackTab: Boolean = false
    var setupSelectedPreset: PresetMode = PresetMode.MODERN_TOUCH
    var highScoreTab: HighScoreTab = HighScoreTab.MODERN
    var isNewBestFlag: Boolean = false

    private val tmpColor = Color(1f, 1f, 1f, 1f)

    // Zero-alloc cached HUD formatting state
    private var lastHudPct: Int = Int.MIN_VALUE
    private val pctBuilder = StringBuilder(8)
    private var lastHudScore: Int = Int.MIN_VALUE
    private val scoreBuilder = StringBuilder(12)
    private var lastSubMode: GameMode? = null
    private var lastSubRealm: Int = Int.MIN_VALUE
    private var lastSubTier: SectorTier? = null
    private var lastSubTenths: Long = Long.MIN_VALUE
    private val subBuilder = StringBuilder(20)
    private var lastAnomalyKind: Int = 0
    private var lastAnomalySec: Int = Int.MIN_VALUE
    private val anomalyBuilder = StringBuilder(32)

    fun handleTap(ux: Float, uy: Float): UiAction? = targets.hitTest(ux, uy)

    fun render(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        route: ScreenRoute,
        frame: UiViewportFrame,
        engine: CrucibleEngine,
        saveData: CrucibleSaveData,
        settings: CrucibleSettings,
        geo: GameplayControlGeometry,
        splash: StartupSplashController,
        animTime: Float,
        reducedMotion: Boolean,
    ) {
        targets.clear()

        if (route == ScreenRoute.SPLASH) {
            if (splash.isRevealingUnderlying && engine.phase == GamePhase.READY) {
                renderTitleBackdropAndScreen(batch, shapes, font, frame, saveData, animTime, reducedMotion)
                targets.clear()
            }
            renderSplash(batch, shapes, font, frame, splash)
            return
        }

        val registerHudPause = shouldRegisterHudPauseTarget(route)
        if (route == ScreenRoute.TITLE || route == ScreenRoute.PLAY_SETUP || route == ScreenRoute.HIGH_SCORES ||
            route == ScreenRoute.CONFIRM_RESET_SCORES || route == ScreenRoute.SETTINGS || route == ScreenRoute.ABOUT
        ) {
            if (engine.phase == GamePhase.READY) {
                renderTitleBackdropAndScreen(batch, shapes, font, frame, saveData, animTime, reducedMotion)
            } else {
                renderGameplayHud(batch, shapes, font, frame, engine, geo, settings, animTime, reducedMotion, registerHudPause)
            }
        } else {
            renderGameplayHud(batch, shapes, font, frame, engine, geo, settings, animTime, reducedMotion, registerHudPause)
        }

        if (shouldResetTargetsForModal(route)) {
            targets.clear()
        }

        when (route) {
            ScreenRoute.TITLE -> Unit
            ScreenRoute.PLAYING -> Unit
            ScreenRoute.PLAY_SETUP -> renderPlaySetupModal(batch, shapes, font, frame, saveData)
            ScreenRoute.PAUSED -> renderPauseModal(batch, shapes, font, frame)
            ScreenRoute.CONFIRM_RESTART -> renderConfirmModal(
                batch, shapes, font, frame,
                title = "RESTART RUN?",
                body = "Current realm progress will be reset.",
                confirmLabel = "RESTART",
                confirmIcon = ConfirmIconKind.RESTART,
                confirmAction = UiAction.ConfirmRestart,
                stayAction = UiAction.ResumeGame,
            )
            ScreenRoute.CONFIRM_MAIN_MENU -> renderConfirmModal(
                batch, shapes, font, frame,
                title = "LEAVE TO MENU?",
                body = if (engine.gameMode == GameMode.CAMPAIGN) "Campaign progress is auto-saved between realms." else "Current Time-Attack run will end.",
                confirmLabel = "MAIN MENU",
                confirmIcon = ConfirmIconKind.HOME,
                confirmAction = UiAction.ConfirmMainMenu,
                stayAction = if (engine.phase == GamePhase.SANCTUARY_LAB) UiAction.CancelConfirm else UiAction.ResumeGame,
            )
            ScreenRoute.SANCTUARY_LAB -> renderSanctuaryLabModal(batch, shapes, font, frame, engine)
            ScreenRoute.LEVEL_COMPLETE,
            ScreenRoute.GAME_OVER,
            ScreenRoute.CAMPAIGN_VICTORY -> renderEndModal(batch, shapes, font, frame, route, engine)
            ScreenRoute.HIGH_SCORES -> renderHighScoresModal(batch, shapes, font, frame, saveData)
            ScreenRoute.CONFIRM_RESET_SCORES -> renderConfirmModal(
                batch, shapes, font, frame,
                title = "RESET ALL SCORES?",
                body = "Clears Modern, Classic & Time-Attack records.",
                confirmLabel = "RESET",
                confirmIcon = ConfirmIconKind.TRASH,
                confirmAction = UiAction.ConfirmResetScores,
                stayAction = UiAction.OpenHighScores,
                stayLabel = "CANCEL",
            )
            ScreenRoute.SETTINGS -> renderSettingsModal(batch, shapes, font, frame, settings)
            ScreenRoute.ABOUT -> renderAboutModal(batch, shapes, font, frame)
            ScreenRoute.SPLASH -> Unit
        }
    }

    private fun renderSplash(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
        splash: StartupSplashController,
    ) {
        addTarget(frame.leftX, frame.bottomY, frame.worldW, frame.worldH, UiAction.SkipSplash)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.setColor(GameUiPalette.BG_CANVAS.r, GameUiPalette.BG_CANVAS.g, GameUiPalette.BG_CANVAS.b, splash.backdropAlpha)
        shapes.rect(frame.leftX, frame.bottomY, frame.worldW, frame.worldH)
        shapes.end()

        val ca = splash.contentAlpha
        if (ca <= 0.01f) return

        val s = splash.contentScale
        batch.begin()
        sprites.happyPuppyLogo?.let { logo ->
            val size = 128f * s
            batch.setColor(1f, 1f, 1f, ca)
            batch.draw(logo, frame.centerX - size * 0.5f, frame.centerY + 26f, size, size)
        }
        tmpColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, ca)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "HAPPY PUPPY APPS PRESENTS", frame.centerX, frame.centerY + 4f,
            CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE) * s, tmpColor,
        )

        tmpColor.set(GameUiPalette.ACCENT_PRIMARY.r, GameUiPalette.ACCENT_PRIMARY.g, GameUiPalette.ACCENT_PRIMARY.b, ca)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "CHROMA CRUCIBLE", frame.centerX, frame.centerY - 38f,
            CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SPLASH_TITLE) * s, tmpColor,
        )

        tmpColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, ca * 0.78f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TAP TO SKIP", frame.centerX, frame.contentBottom + 36f,
            CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE), tmpColor,
        )
        batch.setColor(1f, 1f, 1f, 1f)
        batch.end()

        // Progress bar
        val barW = 220f
        val barH = 6f
        val barX = frame.centerX - barW * 0.5f
        val barY = frame.centerY - 76f
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.setColor(0.17f, 0.23f, 0.36f, ca * 0.85f)
        shapes.rect(barX, barY, barW, barH)
        shapes.setColor(GameUiPalette.ACCENT_PRIMARY.r, GameUiPalette.ACCENT_PRIMARY.g, GameUiPalette.ACCENT_PRIMARY.b, ca)
        shapes.rect(barX, barY, barW * splash.progress, barH)
        shapes.end()
    }

    private fun renderTitleBackdropAndScreen(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
        saveData: CrucibleSaveData,
        animTime: Float,
        reducedMotion: Boolean,
    ) {
        val hasResume = saveData.campaignResume != null
        val t = ModalLayoutCalculator.title(frame, hasResume)

        // 1. Seamlessly scrolling far celestial sanctum sky
        batch.begin()
        val bg = sprites.bgTitleSanctum
        val farScale = max(frame.worldW / bg.width.toFloat(), frame.worldH / bg.height.toFloat())
        val farW = bg.width * farScale
        val farH = bg.height * farScale
        val farOff = BackdropParallax.computeLayerOffset(
            unwrappedCameraX = 0f,
            tileWidth = farW,
            parallaxFactor = 0f,
            animTime = animTime,
            ambientDriftSpeed = BackdropParallax.TITLE_FAR_DRIFT_SPEED,
            reducedMotion = reducedMotion,
        )
        batch.setColor(1f, 1f, 1f, 0.96f)
        var fx = frame.leftX + farOff
        val fy = frame.bottomY + (frame.worldH - farH) * 0.5f
        while (fx < frame.leftX + frame.worldW) {
            batch.draw(bg, fx, fy, farW, farH)
            fx += farW
        }
        batch.setColor(1f, 1f, 1f, 1f)
        batch.end()

        // 2. Animated celestial astrolabe rings & rising prismatic motes behind midground
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        renderTitleAstrolabeAndMotes(shapes, frame, animTime, reducedMotion)
        shapes.end()

        // 3. Faster scrolling midground sanctuary islets + levitating hero emblems & title
        batch.begin()
        val midBg = sprites.bgTitleMid
        val midScale = max(frame.worldW / midBg.width.toFloat(), frame.worldH / midBg.height.toFloat())
        val midW = midBg.width * midScale
        val midH = midBg.height * midScale
        val midOff = BackdropParallax.computeLayerOffset(
            unwrappedCameraX = 0f,
            tileWidth = midW,
            parallaxFactor = 0f,
            animTime = animTime,
            ambientDriftSpeed = BackdropParallax.TITLE_MID_DRIFT_SPEED,
            reducedMotion = reducedMotion,
        )
        batch.setColor(1f, 1f, 1f, 0.90f)
        var mx = frame.leftX + midOff
        val my = frame.bottomY + (frame.worldH - midH) * 0.5f
        while (mx < frame.leftX + frame.worldW) {
            batch.draw(midBg, mx, my, midW, midH)
            mx += midW
        }
        batch.setColor(1f, 1f, 1f, 1f)

        // Hero Emblem + Title (subtle sinusoidal levitation bob when reduced motion is off)
        val orbBob = if (reducedMotion) 0f else sin(animTime * 2.1f) * 3.5f
        val vesselBob = if (reducedMotion) 0f else sin(animTime * 2.1f + 1.4f) * 3.0f
        batch.draw(sprites.orbAlembic, frame.centerX - t.orbSize - 10f, t.orbY + orbBob, t.orbSize, t.orbSize)
        batch.draw(sprites.crucibleVessel, frame.centerX + 12f, t.vesselY + vesselBob, t.vesselSize, t.vesselSize)

        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "CHROMA CRUCIBLE",
            frame.centerX,
            t.titleY,
            CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.HERO_TITLE),
            GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "16-BIT ALCHEMICAL ARCADE",
            frame.centerX,
            t.subtitleY,
            CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE),
            GameUiPalette.ACCENT_PRIMARY,
        )
        batch.end()

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Best Score pill
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, t.bestPill.x, t.bestPill.y, t.bestPill.w, t.bestPill.h, t.bestPill.h * 0.5f, GameUiPalette.SURFACE_HUD,
        )

        val resumeRect = t.resumeRect
        val resumeLabel = if (resumeRect != null) {
            val snap = saveData.campaignResume!!
            "RESUME REALM ${snap.realmId} (${snap.score})"
        } else {
            ""
        }
        val primaryCtaScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)
        val secondaryCtaScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_SECONDARY)

        val resumeTextCx = if (resumeRect != null) {
            GameUiPrimitives.drawButtonFilled(shapes, resumeRect, GameUiPalette.ACCENT_SUCCESS, GameUiPalette.TEXT_PRIMARY)
            addTarget(resumeRect, UiAction.ResumeCampaign)
            drawCenteredIconAndComputeTextCx(shapes, font, resumeRect, resumeLabel, secondaryCtaScale, iconR = 8f, gap = 8f) { icx, icy ->
                UiIcons.drawPlayIcon(shapes, icx, icy, GameUiPalette.BG_CANVAS, 0.78f)
            }
        } else {
            0f
        }

        GameUiPrimitives.drawButtonFilled(shapes, t.playRect, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY)
        addTarget(t.playRect, UiAction.OpenSetup(timeAttack = false))
        val playTextCx = drawCenteredIconAndComputeTextCx(shapes, font, t.playRect, "CAMPAIGN", primaryCtaScale, iconR = 9f, gap = 8f) { icx, icy ->
            UiIcons.drawPlayIcon(shapes, icx, icy, GameUiPalette.BG_CANVAS, 0.88f)
        }

        GameUiPrimitives.drawButtonFilled(shapes, t.timeAttackRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN)
        addTarget(t.timeAttackRect, UiAction.OpenSetup(timeAttack = true))
        val taTextCx = drawCenteredIconAndComputeTextCx(shapes, font, t.timeAttackRect, "TIME ATTACK", secondaryCtaScale, iconR = 9.5f, gap = 8f) { icx, icy ->
            UiIcons.drawStopwatchIcon(shapes, icx, icy, GameUiPalette.ACCENT_WARN, GameUiPalette.SURFACE_ELEVATED, 0.82f)
        }

        // Top-right Tier 1 icon-only utility buttons: High Scores, Settings, About
        GameUiPrimitives.drawButtonFilled(shapes, t.highScoresRect, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, t.settingsRect, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, t.aboutRect, GameUiPalette.SURFACE_HUD, GameUiPalette.BORDER_SUBTLE, 12f)
        addTarget(t.highScoresRect, UiAction.OpenHighScores)
        addTarget(t.settingsRect, UiAction.OpenSettings)
        addTarget(t.aboutRect, UiAction.OpenAbout)

        UiIcons.drawTrophyIcon(
            shapes,
            t.highScoresRect.x + t.highScoresRect.w * 0.5f,
            t.highScoresRect.y + t.highScoresRect.h * 0.5f,
            GameUiPalette.ACCENT_WARN,
            GameUiPalette.SURFACE_HUD,
            1.02f,
        )
        UiIcons.drawSettingsGearIcon(
            shapes,
            t.settingsRect.x + t.settingsRect.w * 0.5f,
            t.settingsRect.y + t.settingsRect.h * 0.5f,
            GameUiPalette.ACCENT_PRIMARY,
            GameUiPalette.SURFACE_HUD,
            1.02f,
        )
        UiIcons.drawInfoIcon(
            shapes,
            t.aboutRect.x + t.aboutRect.w * 0.5f,
            t.aboutRect.y + t.aboutRect.h * 0.5f,
            GameUiPalette.TEXT_PRIMARY,
            GameUiPalette.SURFACE_HUD,
            1.02f,
        )
        shapes.end()

        batch.begin()
        val best = saveData.overallBestScore()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "BEST SCORE: $best",
            frame.centerX,
            t.bestPill.y + t.bestPill.h * 0.5f,
            CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE),
            GameUiPalette.ACCENT_WARN,
        )

        if (resumeRect != null) {
            GameUiPrimitives.drawCenteredText(
                batch, font, layout,
                resumeLabel,
                resumeTextCx,
                resumeRect.y + resumeRect.h * 0.5f,
                secondaryCtaScale,
                GameUiPalette.BG_CANVAS,
            )
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CAMPAIGN", playTextCx, t.playRect.y + t.playRect.h * 0.5f, primaryCtaScale, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TIME ATTACK", taTextCx, t.timeAttackRect.y + t.timeAttackRect.h * 0.5f, secondaryCtaScale, GameUiPalette.ACCENT_WARN)
        batch.end()
    }

    private fun renderTitleAstrolabeAndMotes(
        shapes: ShapeRenderer,
        frame: UiViewportFrame,
        animTime: Float,
        reducedMotion: Boolean,
    ) {
        val cx = frame.centerX
        val cy = frame.centerY + 8f
        val outerR = minOf(frame.worldW, frame.worldH) * 0.44f
        val innerR = outerR * 0.78f
        val outerPhase = BackdropParallax.computeAnimatedPhase(animTime, 0.14f, 0.25f, reducedMotion)
        val innerPhase = BackdropParallax.computeAnimatedPhase(animTime, -0.22f, 1.10f, reducedMotion)

        // Subtle counter-rotating brass & cyan alchemical astrolabe rings framing the sanctum
        drawAstrolabeRing(shapes, cx, cy, outerR, 2.2f, outerPhase, GameUiPalette.ACCENT_WARN, 0.22f, 4)
        drawAstrolabeRing(shapes, cx, cy, innerR, 1.6f, innerPhase, GameUiPalette.ACCENT_PRIMARY, 0.18f, 3)

        // Orbiting prismatic node pips on outer astrolabe ring
        for (i in 0 until 4) {
            val a = outerPhase + i * (PI.toFloat() * 0.5f)
            val px = cx + cos(a) * outerR
            val py = cy + sin(a) * outerR
            val col = when (i) {
                0 -> GameUiPalette.PIGMENT_RED
                1 -> GameUiPalette.PIGMENT_GREEN
                2 -> GameUiPalette.PIGMENT_BLUE
                else -> GameUiPalette.ACCENT_WARN
            }
            shapes.setColor(col.r, col.g, col.b, 0.22f)
            shapes.circle(px, py, 8.5f, 12)
            shapes.setColor(col.r, col.g, col.b, 0.72f)
            shapes.circle(px, py, 3.6f, 10)
        }

        // Gently rising prismatic alchemical motes across the title sky
        val spanW = frame.worldW + 60f
        val minY = frame.bottomY + 24f
        val maxY = frame.bottomY + frame.worldH - 24f
        for (i in 0 until BackdropParallax.TITLE_MOTE_COUNT) {
            val mx = frame.leftX - 30f + BackdropParallax.computeMoteLocalX(
                index = i,
                spanWidth = spanW,
                unwrappedCameraX = 0f,
                animTime = animTime,
                parallaxFactor = 0f,
                reducedMotion = reducedMotion,
            )
            val my = BackdropParallax.computeMoteY(i, minY, maxY, animTime, reducedMotion)
            val r = BackdropParallax.moteRadius(i)
            val alpha = BackdropParallax.moteAlpha(i, animTime, reducedMotion)
            val col = when (i % 4) {
                0 -> GameUiPalette.ACCENT_PRIMARY
                1 -> GameUiPalette.ACCENT_WARN
                2 -> GameUiPalette.ACCENT_VIOLET
                else -> GameUiPalette.ACCENT_SUCCESS
            }
            shapes.setColor(col.r, col.g, col.b, alpha * 0.45f)
            shapes.circle(mx, my, r * 2.2f, 8)
            shapes.setColor(col.r, col.g, col.b, alpha * 1.15f)
            shapes.circle(mx, my, r, 8)
        }
    }

    private fun drawAstrolabeRing(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        radius: Float,
        thickness: Float,
        phaseRad: Float,
        color: Color,
        alpha: Float,
        arcCount: Int,
    ) {
        val rIn = radius - thickness * 0.5f
        val rOut = radius + thickness * 0.5f
        val sector = (2.0 * PI / arcCount).toFloat()
        val arcSpan = sector * 0.68f
        val segs = 12
        val step = arcSpan / segs
        shapes.setColor(color.r, color.g, color.b, alpha)
        for (k in 0 until arcCount) {
            val start = phaseRad + k * sector
            var a0 = start
            var c0 = cos(a0)
            var s0 = sin(a0)
            for (s in 1..segs) {
                val a1 = start + s * step
                val c1 = cos(a1)
                val s1 = sin(a1)
                shapes.triangle(cx + c0 * rIn, cy + s0 * rIn, cx + c0 * rOut, cy + s0 * rOut, cx + c1 * rOut, cy + s1 * rOut)
                shapes.triangle(cx + c0 * rIn, cy + s0 * rIn, cx + c1 * rOut, cy + s1 * rOut, cx + c1 * rIn, cy + s1 * rIn)
                c0 = c1
                s0 = s1
            }
        }
    }

    private fun renderGameplayHud(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
        engine: CrucibleEngine,
        geo: GameplayControlGeometry,
        settings: CrucibleSettings,
        animTime: Float,
        reducedMotion: Boolean,
        registerPauseTarget: Boolean,
    ) {
        val bar = geo.hudBar
        val pauseRect = geo.pauseButton
        if (registerPauseTarget) {
            addTarget(pauseRect, UiAction.PauseGame)
        }

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, bar.x, bar.y, bar.w, bar.h, 12f, GameUiPalette.SURFACE_HUD)

        // Pause button inside HUD bar
        GameUiPrimitives.drawButtonFilled(shapes, pauseRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        UiIcons.drawPauseIcon(shapes, pauseRect.x + pauseRect.w * 0.5f, pauseRect.y + pauseRect.h * 0.5f, GameUiPalette.TEXT_PRIMARY, 1.0f)

        // Left cluster start (offset past pause if left-handed)
        val clusterLeft = if (settings.leftHandedHud) pauseRect.x + pauseRect.w + 12f else bar.x + 12f

        // Orb Integrity pips
        for (i in 0 until engine.orb.maxIntegrity) {
            val pipX = clusterLeft + i * 16f
            val pipY = bar.y + bar.h - 16f
            shapes.color = if (i < engine.orb.integrity) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.BORDER_SUBTLE
            shapes.circle(pipX + 5f, pipY, 5.5f, 12)
        }

        // Crucible R/G/B progress bars
        val barStartX = clusterLeft
        val barW = 52f
        val rgbBarY = bar.y + bar.h * 0.44f
        val c = engine.crucible
        drawChannelMiniBar(shapes, barStartX, rgbBarY, barW, c.rProgress, c.targetR > 0, GameUiPalette.PIGMENT_RED)
        drawChannelMiniBar(shapes, barStartX + 58f, rgbBarY, barW, c.gProgress, c.targetG > 0, GameUiPalette.PIGMENT_GREEN)
        drawChannelMiniBar(shapes, barStartX + 116f, rgbBarY, barW, c.bProgress, c.targetB > 0, GameUiPalette.PIGMENT_BLUE)

        // Center 7-slot Upgrade Bar
        val slotW = UiLayoutCalculator.HUD_UPGRADE_SLOT_W
        val slotGap = UiLayoutCalculator.HUD_UPGRADE_SLOT_GAP
        val slotsX = UiLayoutCalculator.computeHudUpgradeBarOriginX(frame, geo, settings.leftHandedHud)
        val slotsY = bar.y + 10f
        val slotsH = bar.h - 20f

        for (slotIdx in 1..7) {
            val slot = UpgradeSlot.fromSlot(slotIdx)
            val sx = slotsX + (slotIdx - 1) * (slotW + slotGap)
            val isCursor = engine.upgradeBar.cursorSlot == slotIdx
            val isOwned = when (slot) {
                UpgradeSlot.THRUST -> engine.orb.thrustersActive
                UpgradeSlot.HOVER -> engine.orb.hoverActive
                UpgradeSlot.TWIN -> engine.orb.twinLevel > 0
                UpgradeSlot.FAMILIAR -> engine.familiar.active
                UpgradeSlot.SPRAY -> engine.orb.sprayOwner != com.happypuppy.chromacrucible.sim.SprayOwner.NONE
                UpgradeSlot.BLAST -> engine.orb.smartBlastCharges > 0
                UpgradeSlot.AEGIS -> engine.orb.shieldHits > 0
                UpgradeSlot.NONE -> false
            }
            val bg = when {
                isCursor -> GameUiPalette.ACCENT_WARN
                isOwned -> GameUiPalette.SURFACE_ELEVATED
                else -> GameUiPalette.BG_CANVAS
            }
            val border = when {
                isCursor -> GameUiPalette.TEXT_PRIMARY
                isOwned -> GameUiPalette.ACCENT_PRIMARY
                else -> GameUiPalette.BORDER_SUBTLE
            }
            val iconCol = when {
                isCursor -> GameUiPalette.BG_CANVAS
                isOwned -> GameUiPalette.ACCENT_PRIMARY
                else -> GameUiPalette.TEXT_SECONDARY
            }
            GameUiPrimitives.drawButtonFilled(shapes, sx, slotsY, slotW, slotsH, bg, border, 7f)
            UiIcons.drawUpgradeSlotIcon(shapes, slot, sx + slotW * 0.5f, slotsY + slotsH * 0.5f, iconCol, bg, 1.05f)
        }

        // Crucible % + Sector Radar vector up/down chevrons (pre-measured so no extra GL flush)
        val smallScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.HUD_SMALL)
        val pct = (engine.crucible.overallReveal * 100f).toInt()
        if (pct != lastHudPct) {
            lastHudPct = pct
            pctBuilder.setLength(0)
            pctBuilder.append(pct).append('%')
        }
        val radarMask = engine.world.computeRadarHintMask(
            engine.orb.currentTier,
            engine.crucible.needRed(),
            engine.crucible.needGreen(),
            engine.crucible.needBlue(),
        )
        var chevronX = barStartX + measureTextWidth(font, pctBuilder, smallScale) + 12f
        val radarCy = bar.y + 13f
        if ((radarMask and SectorWorld.RADAR_NEED_UP) != 0) {
            UiIcons.drawUpChevronIcon(shapes, chevronX, radarCy, GameUiPalette.ACCENT_PRIMARY, 0.85f)
            chevronX += 16f
        }
        if ((radarMask and SectorWorld.RADAR_NEED_DOWN) != 0) {
            UiIcons.drawDownChevronIcon(shapes, chevronX, radarCy, GameUiPalette.ACCENT_WARN, 0.85f)
        }
        shapes.end()

        // Text labels inside HUD bar
        batch.begin()
        val scoreScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.HUD_SCORE)

        GameUiPrimitives.drawLeftText(batch, font, layout, pctBuilder, barStartX, bar.y + 13f, smallScale, GameUiPalette.TEXT_PRIMARY)

        // Right Score & Realm/Timer cluster
        val rightEdge = if (settings.leftHandedHud) bar.x + bar.w - 14f else pauseRect.x - 12f
        val scoreVal = engine.score
        if (scoreVal != lastHudScore) {
            lastHudScore = scoreVal
            scoreBuilder.setLength(0)
            if (scoreVal >= 0) {
                val digits = when {
                    scoreVal < 10 -> 1
                    scoreVal < 100 -> 2
                    scoreVal < 1_000 -> 3
                    scoreVal < 10_000 -> 4
                    scoreVal < 100_000 -> 5
                    else -> 6
                }
                for (p in digits until 6) {
                    scoreBuilder.append('0')
                }
            }
            scoreBuilder.append(scoreVal)
        }
        GameUiPrimitives.drawRightText(batch, font, layout, scoreBuilder, rightEdge, bar.y + bar.h - 19f, scoreScale, GameUiPalette.TEXT_PRIMARY)

        val mode = engine.gameMode
        val realmIdx = engine.currentRealmIndex
        val tier = engine.orb.currentTier
        val totalTenths = if (mode == GameMode.CAMPAIGN) -1L else engine.runElapsedMs / 100L
        if (mode != lastSubMode || realmIdx != lastSubRealm || tier != lastSubTier || totalTenths != lastSubTenths) {
            lastSubMode = mode
            lastSubRealm = realmIdx
            lastSubTier = tier
            lastSubTenths = totalTenths
            subBuilder.setLength(0)
            if (mode == GameMode.CAMPAIGN) {
                subBuilder.append('R').append(realmIdx).append("/8 ").append(tier.label)
            } else {
                val whole = totalTenths / 10L
                val tenths = totalTenths % 10L
                subBuilder.append('R').append(realmIdx).append(' ').append(whole).append('.').append(tenths).append('s')
            }
        }
        GameUiPrimitives.drawRightText(batch, font, layout, subBuilder, rightEdge, bar.y + 16f, smallScale, GameUiPalette.ACCENT_PRIMARY)

        // Active Anomaly indicator if any
        val anomalyKind: Int
        val anomalySec: Int
        when {
            engine.director.voidInkTimer > 0f -> {
                anomalyKind = 1
                anomalySec = engine.director.voidInkTimer.toInt() + 1
            }
            engine.director.prismMirageTimer > 0f -> {
                anomalyKind = 2
                anomalySec = 0
            }
            engine.familiar.astralHaloTimer > 0f -> {
                anomalyKind = 3
                anomalySec = engine.familiar.astralHaloTimer.toInt() + 1
            }
            else -> {
                anomalyKind = 0
                anomalySec = 0
            }
        }
        if (anomalyKind != 0) {
            if (anomalyKind != lastAnomalyKind || anomalySec != lastAnomalySec) {
                lastAnomalyKind = anomalyKind
                lastAnomalySec = anomalySec
                anomalyBuilder.setLength(0)
                when (anomalyKind) {
                    1 -> anomalyBuilder.append("VOID INK ").append(anomalySec).append('s')
                    2 -> anomalyBuilder.append("PRISM MIRAGE! BLAST TO PURGE")
                    3 -> anomalyBuilder.append("STARLIGHT HALO ").append(anomalySec).append('s')
                }
            }
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, anomalyBuilder, frame.centerX, bar.y - 18f,
                CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.HUD_SCORE), GameUiPalette.ACCENT_WARN,
            )
        } else {
            lastAnomalyKind = 0
        }
        batch.end()
    }

    private fun drawChannelMiniBar(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        progress: Float,
        activeChannel: Boolean,
        color: Color,
    ) {
        val h = 7f
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(x, y, w, h)
        if (activeChannel) {
            shapes.color = color
            shapes.rect(x, y, w * progress.coerceIn(0f, 1f), h)
        }
    }

    private fun renderPlaySetupModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
        saveData: CrucibleSaveData,
    ) {
        val m = ModalLayoutCalculator.playSetup(frame)
        val card = m.card
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, GameUiPalette.ACCENT_PRIMARY)

        addTarget(m.campTab, UiAction.ToggleSetupTab(false))
        addTarget(m.taTab, UiAction.ToggleSetupTab(true))
        addTarget(m.modalCloseX, UiAction.CloseSubModal)

        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val tabScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.TAB_LABEL)
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)
        val secondaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_SECONDARY)
        val medalScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MEDAL_ROW)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, m.modalCloseX, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        UiIcons.drawCloseIcon(shapes, m.modalCloseX.x + m.modalCloseX.w * 0.5f, m.modalCloseX.y + m.modalCloseX.h * 0.5f, GameUiPalette.TEXT_PRIMARY, 0.85f)

        val campBg = if (!setupTimeAttackTab) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED
        val taBg = if (setupTimeAttackTab) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED
        val campFg = if (!setupTimeAttackTab) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        val taFg = if (setupTimeAttackTab) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        GameUiPrimitives.drawButtonFilled(shapes, m.campTab, campBg)
        GameUiPrimitives.drawButtonFilled(shapes, m.taTab, taBg)

        val campTabTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.campTab, "CAMPAIGN", tabScale, iconR = 7.5f, gap = 6f) { icx, icy ->
            UiIcons.drawPlayIcon(shapes, icx, icy, campFg, 0.72f)
        }
        val taTabTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.taTab, "TIME ATTACK", tabScale, iconR = 8f, gap = 5f) { icx, icy ->
            UiIcons.drawStopwatchIcon(shapes, icx, icy, taFg, taBg, 0.70f)
        }

        if (!setupTimeAttackTab) {
            addTarget(m.modernRect, UiAction.SelectSetupPreset(PresetMode.MODERN_TOUCH))
            addTarget(m.classicRect, UiAction.SelectSetupPreset(PresetMode.CLASSIC_BOUNCE))
            addTarget(m.launchRect, UiAction.StartCampaign(setupSelectedPreset))

            val modernSelected = setupSelectedPreset == PresetMode.MODERN_TOUCH
            val classicSelected = setupSelectedPreset == PresetMode.CLASSIC_BOUNCE
            GameUiPrimitives.drawButtonFilled(
                shapes, m.modernRect, GameUiPalette.SURFACE_ELEVATED,
                if (modernSelected) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE,
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, m.classicRect, GameUiPalette.SURFACE_ELEVATED,
                if (classicSelected) GameUiPalette.ACCENT_WARN else GameUiPalette.BORDER_SUBTLE,
            )
            UiIcons.drawModernTouchIcon(
                shapes, m.modernRect.x + 26f, m.modernRect.y + m.modernRect.h * 0.5f,
                if (modernSelected) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
                GameUiPalette.SURFACE_ELEVATED, 0.95f,
            )
            UiIcons.drawClassicBounceIcon(
                shapes, m.classicRect.x + 26f, m.classicRect.y + m.classicRect.h * 0.5f,
                if (classicSelected) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_SECONDARY,
                0.95f,
            )
            if (modernSelected) {
                shapes.color = GameUiPalette.ACCENT_PRIMARY
                shapes.circle(m.modernRect.x + m.modernRect.w - 18f, m.modernRect.y + m.modernRect.h * 0.70f, 9.5f, 18)
                UiIcons.drawCheckmarkIcon(shapes, m.modernRect.x + m.modernRect.w - 18f, m.modernRect.y + m.modernRect.h * 0.70f, GameUiPalette.BG_CANVAS, 0.58f)
            } else {
                shapes.color = GameUiPalette.ACCENT_WARN
                shapes.circle(m.classicRect.x + m.classicRect.w - 18f, m.classicRect.y + m.classicRect.h * 0.70f, 9.5f, 18)
                UiIcons.drawCheckmarkIcon(shapes, m.classicRect.x + m.classicRect.w - 18f, m.classicRect.y + m.classicRect.h * 0.70f, GameUiPalette.BG_CANVAS, 0.58f)
            }

            GameUiPrimitives.drawButtonFilled(shapes, m.launchRect, GameUiPalette.ACCENT_SUCCESS, GameUiPalette.TEXT_PRIMARY)
            val launchTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.launchRect, "LAUNCH CAMPAIGN", primaryScale, iconR = 8.5f, gap = 8f) { icx, icy ->
                UiIcons.drawPlayIcon(shapes, icx, icy, GameUiPalette.BG_CANVAS, 0.85f)
            }
            shapes.end()

            batch.begin()
            GameUiPrimitives.drawCenteredText(batch, font, layout, "SELECT MODE", card.x + card.w * 0.5f, m.titleY, titleScale)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "CAMPAIGN", campTabTextCx, m.campTab.y + m.campTab.h * 0.5f, tabScale, campFg)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "TIME ATTACK", taTabTextCx, m.taTab.y + m.taTab.h * 0.5f, tabScale, taFg)

            GameUiPrimitives.drawLeftText(batch, font, layout, "MODERN TOUCH (1.0x)", m.modernRect.x + 50f, m.modernRect.y + m.modernRect.h * 0.68f, rowScale, GameUiPalette.ACCENT_PRIMARY)
            GameUiPrimitives.drawLeftText(batch, font, layout, "3 Integrity, Tier-1 Tincta, Auto-Fire", m.modernRect.x + 50f, m.modernRect.y + m.modernRect.h * 0.29f, subScale, GameUiPalette.TEXT_SECONDARY)

            GameUiPrimitives.drawLeftText(batch, font, layout, "CLASSIC BOUNCE (1.5x)", m.classicRect.x + 50f, m.classicRect.y + m.classicRect.h * 0.68f, rowScale, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawLeftText(batch, font, layout, "1-Hit Bounce, Unlock Tincta, 1.5x", m.classicRect.x + 50f, m.classicRect.y + m.classicRect.h * 0.29f, subScale, GameUiPalette.TEXT_SECONDARY)

            GameUiPrimitives.drawCenteredText(batch, font, layout, "LAUNCH CAMPAIGN", launchTextCx, m.launchRect.y + m.launchRect.h * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
            batch.end()
        } else {
            // Time Attack Realm 1..8 grid + 3-Realm Sprint CTA
            for (rId in 1..8) {
                val rect = m.realmCells[rId - 1]
                val unlocked = rId <= saveData.unlockedTimeAttackWorld
                val medal = saveData.timeAttackMedals.getOrElse(rId) { ParMedal.NONE }
                if (unlocked) addTarget(rect, UiAction.StartTimeAttackRealm(rId))
                val cellBg = if (unlocked) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.BG_CANVAS
                GameUiPrimitives.drawButtonFilled(
                    shapes, rect,
                    cellBg,
                    if (unlocked) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE,
                )
                if (!unlocked) {
                    UiIcons.drawLockIcon(shapes, rect.x + rect.w * 0.5f, rect.y + rect.h * 0.5f, GameUiPalette.TEXT_SECONDARY, cellBg, 0.92f)
                } else if (medal != ParMedal.NONE) {
                    UiIcons.drawMedalIcon(shapes, rect.x + rect.w * 0.5f - 10f, rect.y + rect.h * 0.28f, medalColor(medal), cellBg, 0.62f)
                }
            }

            addTarget(m.launchRect, UiAction.StartTimeAttackSprint)
            GameUiPrimitives.drawButtonFilled(shapes, m.launchRect, GameUiPalette.ACCENT_WARN, GameUiPalette.TEXT_PRIMARY)
            val sprintTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.launchRect, "3-REALM ALCHEMIST SPRINT", secondaryScale, iconR = 8f, gap = 7f) { icx, icy ->
                UiIcons.drawBoltIcon(shapes, icx, icy, GameUiPalette.BG_CANVAS, 0.85f)
            }
            shapes.end()

            batch.begin()
            GameUiPrimitives.drawCenteredText(batch, font, layout, "TIME ATTACK", card.x + card.w * 0.5f, m.titleY, titleScale)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "CAMPAIGN", campTabTextCx, m.campTab.y + m.campTab.h * 0.5f, tabScale, campFg)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "TIME ATTACK", taTabTextCx, m.taTab.y + m.taTab.h * 0.5f, tabScale, taFg)

            for (rId in 1..8) {
                val rect = m.realmCells[rId - 1]
                val unlocked = rId <= saveData.unlockedTimeAttackWorld
                if (!unlocked) continue
                val medal = saveData.timeAttackMedals.getOrElse(rId) { ParMedal.NONE }
                val labelY = if (medal != ParMedal.NONE) rect.y + rect.h * 0.72f else rect.y + rect.h * 0.5f
                GameUiPrimitives.drawCenteredText(batch, font, layout, "R$rId", rect.x + rect.w * 0.5f, labelY, tabScale, GameUiPalette.TEXT_PRIMARY)
                if (medal != ParMedal.NONE) {
                    GameUiPrimitives.drawLeftText(batch, font, layout, medalShortBadge(medal), rect.x + rect.w * 0.5f + 2f, rect.y + rect.h * 0.28f, medalScale, medalColor(medal))
                }
            }

            GameUiPrimitives.drawCenteredText(batch, font, layout, "3-REALM ALCHEMIST SPRINT", sprintTextCx, m.launchRect.y + m.launchRect.h * 0.5f, secondaryScale, GameUiPalette.BG_CANVAS)
            batch.end()
        }
    }

    private fun renderSanctuaryLabModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
        engine: CrucibleEngine,
    ) {
        val seals = engine.offeredSeals
        val m = ModalLayoutCalculator.sanctuary(frame, seals.size)
        val card = m.card
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, GameUiPalette.ACCENT_SUCCESS)

        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in seals.indices) {
            val rect = m.sealRects[i]
            addTarget(rect, UiAction.SelectSanctuarySeal(seals[i]))
            GameUiPrimitives.drawButtonFilled(shapes, rect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS)
            UiIcons.drawSanctuarySealIcon(shapes, seals[i], rect.x + 26f, rect.y + rect.h * 0.5f, GameUiPalette.ACCENT_WARN, 0.96f)
        }
        addTarget(m.skipRect, UiAction.SkipSanctuary)
        GameUiPrimitives.drawButtonFilled(shapes, m.skipRect, GameUiPalette.ACCENT_PRIMARY)
        val nextTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.skipRect, "NEXT REALM", primaryScale, iconR = 8.5f, gap = 8f) { icx, icy ->
            UiIcons.drawForwardArrowIcon(shapes, icx, icy, GameUiPalette.BG_CANVAS, 0.80f)
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SANCTUARY LAB", card.x + card.w * 0.5f, m.titleY, titleScale, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Bind 1 Permanent Seal for Run", card.x + card.w * 0.5f, m.subtitleY, subScale, GameUiPalette.TEXT_SECONDARY)

        for (i in seals.indices) {
            val seal = seals[i]
            val rect = m.sealRects[i]
            GameUiPrimitives.drawLeftText(batch, font, layout, seal.title, rect.x + 50f, rect.y + rect.h * 0.68f, rowScale, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawLeftText(batch, font, layout, seal.summary, rect.x + 50f, rect.y + rect.h * 0.29f, subScale, GameUiPalette.TEXT_SECONDARY)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "NEXT REALM", nextTextCx, m.skipRect.y + m.skipRect.h * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderPauseModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
    ) {
        val m = ModalLayoutCalculator.pause(frame)
        val card = m.card
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, GameUiPalette.ACCENT_PRIMARY)

        addTarget(m.rResume, UiAction.ResumeGame)
        addTarget(m.rRestart, UiAction.RequestRestart)
        addTarget(m.rSettings, UiAction.OpenSettings)
        addTarget(m.rMenu, UiAction.RequestMainMenu)

        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE_LARGE)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, m.rResume, GameUiPalette.ACCENT_PRIMARY)
        val resumeTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.rResume, "RESUME", primaryScale, iconR = 8.5f, gap = 8f) { icx, icy ->
            UiIcons.drawPlayIcon(shapes, icx, icy, GameUiPalette.BG_CANVAS, 0.85f)
        }

        // Tier 1 icon-only utility row: Restart, Settings, Home
        GameUiPrimitives.drawButtonFilled(shapes, m.rRestart, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawButtonFilled(shapes, m.rSettings, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, m.rMenu, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER)
        UiIcons.drawRestartIcon(shapes, m.rRestart.x + m.rRestart.w * 0.5f, m.rRestart.y + m.rRestart.h * 0.5f, GameUiPalette.ACCENT_WARN, 1.12f)
        UiIcons.drawSettingsGearIcon(shapes, m.rSettings.x + m.rSettings.w * 0.5f, m.rSettings.y + m.rSettings.h * 0.5f, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 1.08f)
        UiIcons.drawHomeIcon(shapes, m.rMenu.x + m.rMenu.w * 0.5f, m.rMenu.y + m.rMenu.h * 0.5f, GameUiPalette.ACCENT_DANGER, GameUiPalette.SURFACE_ELEVATED, 1.08f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAUSED", card.x + card.w * 0.5f, m.titleY, titleScale)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", resumeTextCx, m.rResume.y + m.rResume.h * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderConfirmModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
        title: String,
        body: String,
        confirmLabel: String,
        confirmIcon: ConfirmIconKind,
        confirmAction: UiAction,
        stayAction: UiAction,
        stayLabel: String = "STAY",
    ) {
        val m = ModalLayoutCalculator.confirm(frame)
        val card = m.card
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, GameUiPalette.ACCENT_DANGER)

        addTarget(m.stayRect, stayAction)
        addTarget(m.confirmRect, confirmAction)

        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)
        val secondaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_SECONDARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, m.stayRect, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, m.confirmRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER)
        val confirmTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.confirmRect, confirmLabel, secondaryScale, iconR = 8f, gap = 6f) { icx, icy ->
            when (confirmIcon) {
                ConfirmIconKind.RESTART -> UiIcons.drawRestartIcon(shapes, icx, icy, GameUiPalette.ACCENT_DANGER, 0.72f)
                ConfirmIconKind.HOME -> UiIcons.drawHomeIcon(shapes, icx, icy, GameUiPalette.ACCENT_DANGER, GameUiPalette.SURFACE_ELEVATED, 0.68f)
                ConfirmIconKind.TRASH -> UiIcons.drawTrashIcon(shapes, icx, icy, GameUiPalette.ACCENT_DANGER, GameUiPalette.SURFACE_ELEVATED, 0.72f)
            }
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, title, card.x + card.w * 0.5f, m.titleY, titleScale, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, body, card.x + card.w * 0.5f, m.bodyY, subScale, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, stayLabel, m.stayRect.x + m.stayRect.w * 0.5f, m.stayRect.y + m.stayRect.h * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, confirmLabel, confirmTextCx, m.confirmRect.y + m.confirmRect.h * 0.5f, secondaryScale, GameUiPalette.ACCENT_DANGER)
        batch.end()
    }

    private fun renderEndModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
        route: ScreenRoute,
        engine: CrucibleEngine,
    ) {
        val accent = if (route == ScreenRoute.GAME_OVER) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_SUCCESS
        val m = ModalLayoutCalculator.end(frame)
        val card = m.card
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, accent)

        addTarget(m.againRect, UiAction.PlayAgain)
        addTarget(m.menuRect, UiAction.ConfirmMainMenu)

        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val scoreScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE_LARGE)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Tier 1 icon-only Home button + Primary Replay CTA
        GameUiPrimitives.drawButtonFilled(shapes, m.menuRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        UiIcons.drawHomeIcon(shapes, m.menuRect.x + m.menuRect.w * 0.5f, m.menuRect.y + m.menuRect.h * 0.5f, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 1.02f)

        GameUiPrimitives.drawButtonFilled(shapes, m.againRect, accent)
        val againTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.againRect, "PLAY AGAIN", primaryScale, iconR = 8.5f, gap = 8f) { icx, icy ->
            UiIcons.drawRestartIcon(shapes, icx, icy, GameUiPalette.BG_CANVAS, 0.80f)
        }
        shapes.end()

        val title = when (route) {
            ScreenRoute.CAMPAIGN_VICTORY -> "AETHERIS RESTORED!"
            ScreenRoute.LEVEL_COMPLETE -> "TIME ATTACK COMPLETE"
            else -> "ORB SHATTERED"
        }
        batch.begin()

        GameUiPrimitives.drawCenteredText(batch, font, layout, title, card.x + card.w * 0.5f, m.titleY, titleScale, accent)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SCORE: ${engine.score}", card.x + card.w * 0.5f, m.scoreY, scoreScale)

        val mixPct = (engine.crucible.overallReveal * 100f).toInt()
        val detail = if (engine.gameMode != GameMode.CAMPAIGN) {
            val hundredths = engine.runElapsedMs / 10L
            val whole = hundredths / 100L
            val frac = hundredths % 100L
            val fracStr = if (frac < 10L) "0$frac" else "$frac"
            "TIME: ${whole}.${fracStr}s  MEDAL: ${engine.lastEarnedMedal.label}"
        } else {
            "REALM ${engine.currentRealmIndex}/8  CRUCIBLE MIX: $mixPct%"
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, detail, card.x + card.w * 0.5f, m.detailY, subScale, GameUiPalette.TEXT_SECONDARY)

        if (isNewBestFlag) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "NEW BEST!", card.x + card.w * 0.5f, m.newBestY, primaryScale, GameUiPalette.ACCENT_WARN)
        }

        GameUiPrimitives.drawCenteredText(batch, font, layout, "PLAY AGAIN", againTextCx, m.againRect.y + m.againRect.h * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderHighScoresModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
        saveData: CrucibleSaveData,
    ) {
        val m = ModalLayoutCalculator.highScores(frame)
        val card = m.card
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, GameUiPalette.ACCENT_WARN)

        addTarget(m.tabModern, UiAction.SwitchHighScoreTab(HighScoreTab.MODERN))
        addTarget(m.tabClassic, UiAction.SwitchHighScoreTab(HighScoreTab.CLASSIC))
        addTarget(m.tabMedals, UiAction.SwitchHighScoreTab(HighScoreTab.MEDALS))
        addTarget(m.resetRect, UiAction.RequestResetScores)
        addTarget(m.modalCloseX, UiAction.CloseSubModal)

        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val tabScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.TAB_LABEL)
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val medalScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MEDAL_ROW)

        val modBg = if (highScoreTab == HighScoreTab.MODERN) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED
        val clsBg = if (highScoreTab == HighScoreTab.CLASSIC) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED
        val medBg = if (highScoreTab == HighScoreTab.MEDALS) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.SURFACE_ELEVATED
        val modFg = if (highScoreTab == HighScoreTab.MODERN) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        val clsFg = if (highScoreTab == HighScoreTab.CLASSIC) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        val medFg = if (highScoreTab == HighScoreTab.MEDALS) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, m.modalCloseX, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        UiIcons.drawCloseIcon(shapes, m.modalCloseX.x + m.modalCloseX.w * 0.5f, m.modalCloseX.y + m.modalCloseX.h * 0.5f, GameUiPalette.TEXT_PRIMARY, 0.85f)

        GameUiPrimitives.drawButtonFilled(shapes, m.tabModern, modBg)
        GameUiPrimitives.drawButtonFilled(shapes, m.tabClassic, clsBg)
        GameUiPrimitives.drawButtonFilled(shapes, m.tabMedals, medBg)
        val modTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.tabModern, "MODERN", tabScale, iconR = 6.8f, gap = 4.5f) { icx, icy ->
            UiIcons.drawModernTouchIcon(shapes, icx, icy, modFg, modBg, 0.62f)
        }
        val clsTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.tabClassic, "CLASSIC", tabScale, iconR = 6.8f, gap = 4.5f) { icx, icy ->
            UiIcons.drawClassicBounceIcon(shapes, icx, icy, clsFg, 0.62f)
        }
        val medTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.tabMedals, "MEDALS", tabScale, iconR = 6.8f, gap = 4.5f) { icx, icy ->
            UiIcons.drawMedalIcon(shapes, icx, icy, medFg, medBg, 0.62f)
        }

        GameUiPrimitives.drawButtonFilled(shapes, m.resetRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER)
        val resetTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.resetRect, "RESET SCORES", tabScale, iconR = 7.5f, gap = 6f) { icx, icy ->
            UiIcons.drawTrashIcon(shapes, icx, icy, GameUiPalette.ACCENT_DANGER, GameUiPalette.SURFACE_ELEVATED, 0.72f)
        }

        if (highScoreTab == HighScoreTab.MEDALS) {
            var ly = m.medalStartY
            for (idx in 0..8) {
                val medal = saveData.timeAttackMedals.getOrElse(idx) { ParMedal.NONE }
                if (medal != ParMedal.NONE) {
                    UiIcons.drawMedalIcon(shapes, card.x + m.pad + 9f, ly, medalColor(medal), GameUiPalette.SURFACE_CARD, 0.54f)
                }
                ly -= m.medalRowStep
            }
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HIGH SCORES", card.x + card.w * 0.5f, m.titleY, titleScale, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MODERN", modTextCx, m.tabModern.y + m.tabModern.h * 0.5f, tabScale, modFg)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLASSIC", clsTextCx, m.tabClassic.y + m.tabClassic.h * 0.5f, tabScale, clsFg)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MEDALS", medTextCx, m.tabMedals.y + m.tabMedals.h * 0.5f, tabScale, medFg)

        when (highScoreTab) {
            HighScoreTab.MODERN, HighScoreTab.CLASSIC -> {
                var ly = m.listStartY
                val list = if (highScoreTab == HighScoreTab.MODERN) saveData.modernHighScores else saveData.classicHighScores
                if (list.isEmpty()) {
                    GameUiPrimitives.drawCenteredText(batch, font, layout, "No runs recorded yet.", card.x + card.w * 0.5f, ly - 50f, rowScale, GameUiPalette.TEXT_SECONDARY)
                } else {
                    for (idx in list.indices) {
                        val entry = list[idx]
                        GameUiPrimitives.drawLeftText(batch, font, layout, "#${idx + 1}  ${entry.score}", card.x + m.pad + 10f, ly, rowScale)
                        GameUiPrimitives.drawRightText(batch, font, layout, "REALM ${entry.realmReached}", card.x + card.w - m.pad - 10f, ly, subScale, GameUiPalette.TEXT_SECONDARY)
                        ly -= 42f
                    }
                }
            }
            HighScoreTab.MEDALS -> {
                var ly = m.medalStartY
                for (idx in 0..8) {
                    val label = if (idx == 0) "3-REALM SPRINT" else "R$idx ${RealmCatalog.forId(idx).name}"
                    val pb = saveData.timeAttackPbMs.getOrElse(idx) { 0L }
                    val medal = saveData.timeAttackMedals.getOrElse(idx) { ParMedal.NONE }
                    val valStr = if (pb > 0L) {
                        val tenths = pb / 100L
                        "${tenths / 10L}.${tenths % 10L}s ${medal.label}"
                    } else {
                        "---"
                    }
                    val leftOffset = if (medal != ParMedal.NONE) 20f else 6f
                    GameUiPrimitives.drawLeftText(batch, font, layout, label, card.x + m.pad + leftOffset, ly, medalScale)
                    GameUiPrimitives.drawRightText(batch, font, layout, valStr, card.x + card.w - m.pad - 6f, ly, medalScale, medalColor(medal))
                    ly -= m.medalRowStep
                }
            }
        }

        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET SCORES", resetTextCx, m.resetRect.y + m.resetRect.h * 0.5f, tabScale, GameUiPalette.ACCENT_DANGER)
        batch.end()
    }

    private fun renderSettingsModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
        settings: CrucibleSettings,
    ) {
        val m = ModalLayoutCalculator.settings(frame)
        val card = m.card
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, GameUiPalette.ACCENT_PRIMARY)

        addTarget(m.rSound, UiAction.ToggleSound)
        addTarget(m.rMusic, UiAction.ToggleMusic)
        addTarget(m.rHaptics, UiAction.ToggleHaptics)
        addTarget(m.rReduced, UiAction.ToggleReducedMotion)
        addTarget(m.rAbout, UiAction.OpenAbout)

        addTarget(m.rPreset, UiAction.CycleDefaultPreset)
        addTarget(m.rScheme, UiAction.ToggleControlScheme)
        addTarget(m.rAutoFire, UiAction.ToggleAutoFire)
        addTarget(m.rAutoClaim, UiAction.ToggleAutoClaim)
        addTarget(m.rLeftHud, UiAction.ToggleLeftHanded)
        addTarget(m.modalCloseX, UiAction.CloseSubModal)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, m.modalCloseX, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        UiIcons.drawCloseIcon(shapes, m.modalCloseX.x + m.modalCloseX.w * 0.5f, m.modalCloseX.y + m.modalCloseX.h * 0.5f, GameUiPalette.TEXT_PRIMARY, 0.85f)
        GameUiPrimitives.drawButtonFilled(shapes, m.rSound, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, m.rMusic, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, m.rHaptics, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, m.rReduced, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, m.rAbout, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, m.rPreset, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, m.rScheme, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, m.rAutoFire, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, m.rAutoClaim, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, m.rLeftHud, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)

        // Leading icons + checkmark toggle switches / chevrons on all 10 setting rows
        val activeCol = GameUiPalette.ACCENT_PRIMARY
        val mutedCol = GameUiPalette.TEXT_SECONDARY
        UiIcons.drawSpeakerIcon(shapes, m.rSound.x + 24f, m.rSound.y + m.rSound.h * 0.5f, if (settings.soundEnabled) activeCol else mutedCol, !settings.soundEnabled, 0.85f)
        UiIcons.drawToggleSwitch(shapes, m.rSound.x + m.rSound.w - 14f, m.rSound.y + m.rSound.h * 0.5f, settings.soundEnabled)

        UiIcons.drawMusicIcon(shapes, m.rMusic.x + 24f, m.rMusic.y + m.rMusic.h * 0.5f, if (settings.musicEnabled) activeCol else mutedCol, !settings.musicEnabled, 0.85f)
        UiIcons.drawToggleSwitch(shapes, m.rMusic.x + m.rMusic.w - 14f, m.rMusic.y + m.rMusic.h * 0.5f, settings.musicEnabled)

        UiIcons.drawHapticsIcon(shapes, m.rHaptics.x + 24f, m.rHaptics.y + m.rHaptics.h * 0.5f, if (settings.hapticsEnabled) activeCol else mutedCol, GameUiPalette.SURFACE_ELEVATED, !settings.hapticsEnabled, 0.85f)
        UiIcons.drawToggleSwitch(shapes, m.rHaptics.x + m.rHaptics.w - 14f, m.rHaptics.y + m.rHaptics.h * 0.5f, settings.hapticsEnabled)

        UiIcons.drawMotionIcon(shapes, m.rReduced.x + 24f, m.rReduced.y + m.rReduced.h * 0.5f, if (settings.reducedMotion) activeCol else mutedCol, settings.reducedMotion, 0.85f)
        UiIcons.drawToggleSwitch(shapes, m.rReduced.x + m.rReduced.w - 14f, m.rReduced.y + m.rReduced.h * 0.5f, settings.reducedMotion)

        UiIcons.drawInfoIcon(shapes, m.rAbout.x + 24f, m.rAbout.y + m.rAbout.h * 0.5f, activeCol, GameUiPalette.SURFACE_ELEVATED, 0.82f)
        UiIcons.drawRightChevronIcon(shapes, m.rAbout.x + m.rAbout.w - 22f, m.rAbout.y + m.rAbout.h * 0.5f, activeCol, 0.92f)

        if (settings.defaultPreset == PresetMode.MODERN_TOUCH) {
            UiIcons.drawModernTouchIcon(shapes, m.rPreset.x + 24f, m.rPreset.y + m.rPreset.h * 0.5f, activeCol, GameUiPalette.SURFACE_ELEVATED, 0.85f)
        } else {
            UiIcons.drawClassicBounceIcon(shapes, m.rPreset.x + 24f, m.rPreset.y + m.rPreset.h * 0.5f, GameUiPalette.ACCENT_WARN, 0.85f)
        }

        if (settings.controlScheme == ControlScheme.STICK) {
            UiIcons.drawJoystickIcon(shapes, m.rScheme.x + 24f, m.rScheme.y + m.rScheme.h * 0.5f, activeCol, 0.85f)
        } else {
            UiIcons.drawDragTouchIcon(shapes, m.rScheme.x + 24f, m.rScheme.y + m.rScheme.h * 0.5f, GameUiPalette.ACCENT_WARN, 0.85f)
        }

        UiIcons.drawReticleIcon(shapes, m.rAutoFire.x + 24f, m.rAutoFire.y + m.rAutoFire.h * 0.5f, if (settings.autoFireEnabled) activeCol else mutedCol, GameUiPalette.SURFACE_ELEVATED, !settings.autoFireEnabled, 0.85f)
        UiIcons.drawToggleSwitch(shapes, m.rAutoFire.x + m.rAutoFire.w - 14f, m.rAutoFire.y + m.rAutoFire.h * 0.5f, settings.autoFireEnabled)

        UiIcons.drawStarIcon(shapes, m.rAutoClaim.x + 24f, m.rAutoClaim.y + m.rAutoClaim.h * 0.5f, if (settings.autoClaimEnabled) activeCol else mutedCol, !settings.autoClaimEnabled, 0.85f)
        UiIcons.drawToggleSwitch(shapes, m.rAutoClaim.x + m.rAutoClaim.w - 14f, m.rAutoClaim.y + m.rAutoClaim.h * 0.5f, settings.autoClaimEnabled)

        UiIcons.drawSwapArrowsIcon(shapes, m.rLeftHud.x + 24f, m.rLeftHud.y + m.rLeftHud.h * 0.5f, if (settings.leftHandedHud) activeCol else mutedCol, 0.85f)
        UiIcons.drawToggleSwitch(shapes, m.rLeftHud.x + m.rLeftHud.w - 14f, m.rLeftHud.y + m.rLeftHud.h * 0.5f, settings.leftHandedHud)
        shapes.end()

        batch.begin()
        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val headerScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", card.x + card.w * 0.5f, m.titleY, titleScale)
        GameUiPrimitives.drawLeftText(batch, font, layout, "AUDIO & ACCESSIBILITY", m.leftX, m.headerY, headerScale, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "CONTROLS & GAMEPLAY", m.rightX, m.headerY, headerScale, GameUiPalette.ACCENT_WARN)

        drawIconRowLabel(batch, font, m.rSound, "Sound Effects")
        drawIconRowLabel(batch, font, m.rMusic, "Synth Music")
        drawIconRowLabel(batch, font, m.rHaptics, "Haptics")
        drawIconRowLabel(batch, font, m.rReduced, "Reduced Motion")
        drawIconRowLabel(batch, font, m.rAbout, "About & Privacy")

        drawIconRowLabelWithValue(
            batch, font, m.rPreset, "Default Preset",
            if (settings.defaultPreset == PresetMode.MODERN_TOUCH) "MODERN" else "CLASSIC",
            if (settings.defaultPreset == PresetMode.MODERN_TOUCH) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_WARN,
        )
        drawIconRowLabelWithValue(
            batch, font, m.rScheme, "Left Control",
            if (settings.controlScheme == ControlScheme.STICK) "STICK" else "DRAG",
            if (settings.controlScheme == ControlScheme.STICK) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_WARN,
        )
        drawIconRowLabel(batch, font, m.rAutoFire, "Auto-Fire")
        drawIconRowLabel(batch, font, m.rAutoClaim, "Auto-Claim")
        drawIconRowLabel(batch, font, m.rLeftHud, "Left-Handed HUD")
        batch.end()
    }

    private fun drawIconRowLabel(
        batch: SpriteBatch,
        font: BitmapFont,
        rect: RectBounds,
        label: String,
    ) {
        val cy = rect.y + rect.h * 0.5f
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        GameUiPrimitives.drawLeftText(batch, font, layout, label, rect.x + 48f, cy, rowScale, GameUiPalette.TEXT_PRIMARY)
    }

    private fun drawIconRowLabelWithValue(
        batch: SpriteBatch,
        font: BitmapFont,
        rect: RectBounds,
        label: String,
        value: String,
        valueColor: Color,
    ) {
        val cy = rect.y + rect.h * 0.5f
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        GameUiPrimitives.drawLeftText(batch, font, layout, label, rect.x + 48f, cy, rowScale, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawRightText(batch, font, layout, value, rect.x + rect.w - 14f, cy, rowScale, valueColor)
    }

    private fun medalColor(medal: ParMedal): Color = when (medal) {
        ParMedal.GOLD -> GameUiPalette.MEDAL_GOLD
        ParMedal.SILVER -> GameUiPalette.MEDAL_SILVER
        ParMedal.BRONZE -> GameUiPalette.MEDAL_BRONZE
        ParMedal.NONE -> GameUiPalette.ACCENT_WARN
    }

    private fun medalShortBadge(medal: ParMedal): String = when (medal) {
        ParMedal.GOLD -> "G"
        ParMedal.SILVER -> "S"
        ParMedal.BRONZE -> "B"
        ParMedal.NONE -> ""
    }

    private fun renderAboutModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
    ) {
        val m = ModalLayoutCalculator.about(frame)
        val card = m.card
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, GameUiPalette.ACCENT_PRIMARY)

        addTarget(m.privacyRect, UiAction.OpenPrivacyPolicy)
        addTarget(m.rateRect, UiAction.OpenRateApp)
        addTarget(m.modalCloseX, UiAction.CloseSubModal)

        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        val secondaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_SECONDARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, m.modalCloseX, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        UiIcons.drawCloseIcon(shapes, m.modalCloseX.x + m.modalCloseX.w * 0.5f, m.modalCloseX.y + m.modalCloseX.h * 0.5f, GameUiPalette.TEXT_PRIMARY, 0.85f)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, m.trustPill.x, m.trustPill.y, m.trustPill.w, m.trustPill.h, m.trustPill.h * 0.5f, GameUiPalette.SURFACE_ELEVATED,
        )
        GameUiPrimitives.drawButtonFilled(shapes, m.privacyRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, m.rateRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN)
        val privacyTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.privacyRect, "PRIVACY POLICY", secondaryScale, iconR = 8f, gap = 7f) { icx, icy ->
            UiIcons.drawShieldIcon(shapes, icx, icy, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.72f)
        }
        val rateTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.rateRect, "RATE APP", secondaryScale, iconR = 8f, gap = 7f) { icx, icy ->
            UiIcons.drawStarIcon(shapes, icx, icy, GameUiPalette.ACCENT_WARN, muted = false, scale = 0.74f)
        }
        shapes.end()

        batch.begin()
        val centerX = card.x + card.w * 0.5f

        sprites.happyPuppyLogo?.let { logo ->
            batch.draw(logo, centerX - 28f, m.logoY, 56f, 56f)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CHROMA CRUCIBLE", centerX, m.appNameY, titleScale)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "v${platformBridge.appVersionName} (${platformBridge.appVersionCode})",
            centerX,
            m.versionY,
            subScale,
            GameUiPalette.ACCENT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "Offline - Ad-free - No data collected",
            centerX,
            m.trustPill.y + m.trustPill.h * 0.5f,
            subScale,
            GameUiPalette.ACCENT_SUCCESS,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "Distill lost light across monochrome worlds.",
            centerX,
            m.taglineY,
            subScale,
            GameUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "Happy Puppy Apps",
            centerX,
            m.footerY,
            rowScale,
            GameUiPalette.TEXT_PRIMARY,
        )

        GameUiPrimitives.drawCenteredText(batch, font, layout, "PRIVACY POLICY", privacyTextCx, m.privacyRect.y + m.privacyRect.h * 0.5f, secondaryScale)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RATE APP", rateTextCx, m.rateRect.y + m.rateRect.h * 0.5f, secondaryScale, GameUiPalette.ACCENT_WARN)
        batch.end()
    }

    private fun addTarget(rect: RectBounds, action: UiAction) {
        targets.add(rect, action)
    }

    private fun addTarget(x: Float, y: Float, w: Float, h: Float, action: UiAction) {
        targets.add(x, y, w, h, action)
    }

    private fun measureTextWidth(font: BitmapFont, text: CharSequence, scale: Float): Float {
        font.data.setScale(scale)
        layout.setText(font, text)
        return layout.width
    }

    private inline fun drawCenteredIconAndComputeTextCx(
        shapes: ShapeRenderer,
        font: BitmapFont,
        rect: RectBounds,
        text: String,
        scale: Float,
        iconR: Float,
        gap: Float,
        drawIcon: (Float, Float) -> Unit,
    ): Float {
        val textW = measureTextWidth(font, text, scale)
        val totalW = iconR * 2f + gap + textW
        val iconCx = rect.x + (rect.w - totalW) * 0.5f + iconR
        val iconCy = rect.y + rect.h * 0.5f - 1.5f
        drawIcon(iconCx, iconCy)
        return iconCx + iconR + gap + textW * 0.5f
    }
}
