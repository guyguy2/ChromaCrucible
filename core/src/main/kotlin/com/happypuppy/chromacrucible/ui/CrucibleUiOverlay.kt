package com.happypuppy.chromacrucible.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.chromacrucible.platform.PlatformBridge
import com.happypuppy.chromacrucible.render.CrucibleSprites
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
import com.happypuppy.chromacrucible.sim.SectorRadarHint
import com.happypuppy.chromacrucible.sim.UpgradeSlot
import kotlin.math.max
import kotlin.math.min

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

private class UiHitTarget {
    var x: Float = 0f
    var y: Float = 0f
    var w: Float = 0f
    var h: Float = 0f
    var action: UiAction? = null

    fun set(rect: RectBounds, act: UiAction) {
        x = rect.x
        y = rect.y
        w = rect.w
        h = rect.h
        action = act
    }

    fun set(x: Float, y: Float, w: Float, h: Float, act: UiAction) {
        this.x = x
        this.y = y
        this.w = w
        this.h = h
        action = act
    }

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= x + w && py >= y && py <= y + h
}

class CrucibleUiOverlay(
    private val sprites: CrucibleSprites,
    private val fontScaleFactor: Float,
    private val platformBridge: PlatformBridge,
) {
    private val layout = GlyphLayout()
    private val targets = Array(28) { UiHitTarget() }
    private var targetCount = 0

    var setupTimeAttackTab: Boolean = false
    var setupSelectedPreset: PresetMode = PresetMode.MODERN_TOUCH
    var highScoreTab: HighScoreTab = HighScoreTab.MODERN
    var isNewBestFlag: Boolean = false

    private val scratchRect = RectBounds(0f, 0f, 0f, 0f)
    private val tmpColor = Color(1f, 1f, 1f, 1f)

    fun handleTap(ux: Float, uy: Float): UiAction? {
        for (i in targetCount - 1 downTo 0) {
            val t = targets[i]
            if (t.contains(ux, uy)) {
                return t.action
            }
        }
        return null
    }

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
        targetCount = 0

        if (route == ScreenRoute.SPLASH) {
            renderSplash(batch, shapes, font, frame, splash)
            return
        }

        if (route == ScreenRoute.TITLE || route == ScreenRoute.PLAY_SETUP || route == ScreenRoute.HIGH_SCORES ||
            route == ScreenRoute.CONFIRM_RESET_SCORES || route == ScreenRoute.SETTINGS || route == ScreenRoute.ABOUT
        ) {
            if (engine.phase == GamePhase.READY) {
                renderTitleBackdropAndScreen(batch, shapes, font, frame, saveData)
            } else {
                renderGameplayHud(batch, shapes, font, frame, engine, geo, settings, animTime, reducedMotion)
            }
        } else {
            renderGameplayHud(batch, shapes, font, frame, engine, geo, settings, animTime, reducedMotion)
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
                confirmAction = UiAction.ConfirmRestart,
                stayAction = UiAction.ResumeGame,
            )
            ScreenRoute.CONFIRM_MAIN_MENU -> renderConfirmModal(
                batch, shapes, font, frame,
                title = "LEAVE TO MENU?",
                body = if (engine.gameMode == GameMode.CAMPAIGN) "Campaign progress is auto-saved between realms." else "Current Time-Attack run will end.",
                confirmLabel = "MAIN MENU",
                confirmAction = UiAction.ConfirmMainMenu,
                stayAction = UiAction.ResumeGame,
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
    ) {
        // Cover-aspect title backdrop
        batch.begin()
        val bg = sprites.bgTitleSanctum
        val scale = max(frame.worldW / bg.width.toFloat(), frame.worldH / bg.height.toFloat())
        val dw = bg.width * scale
        val dh = bg.height * scale
        batch.setColor(1f, 1f, 1f, 0.92f)
        batch.draw(bg, frame.leftX + (frame.worldW - dw) * 0.5f, frame.bottomY + (frame.worldH - dh) * 0.5f, dw, dh)
        batch.setColor(1f, 1f, 1f, 1f)

        // Hero Emblem + Title
        val orbSize = 72f
        batch.draw(sprites.orbAlembic, frame.centerX - orbSize - 10f, frame.contentTop - 92f, orbSize, orbSize)
        batch.draw(sprites.crucibleVessel, frame.centerX + 12f, frame.contentTop - 88f, 64f, 64f)

        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "CHROMA CRUCIBLE",
            frame.centerX,
            frame.contentTop - 122f,
            CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.HERO_TITLE),
            GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "16-BIT ALCHEMICAL ARCADE",
            frame.centerX,
            frame.contentTop - 156f,
            CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE),
            GameUiPalette.ACCENT_PRIMARY,
        )
        batch.end()

        // Best score chip & stacked CTAs inside <= 420u width
        val btnW = min(380f, frame.contentWidth - 40f)
        val hasResume = saveData.campaignResume != null
        val btnH = if (hasResume) max(50f, min(58f, frame.minTouchWorld)) else max(50f, frame.minTouchWorld)
        val btnGap = if (hasResume) 8f else 10f
        val pillH = 32f
        val pillY = frame.contentTop - 202f
        val rawStartY = if (hasResume) frame.centerY + 46f else frame.centerY + 12f
        val startY = min(rawStartY, pillY - 10f)
        val bx = frame.centerX - btnW * 0.5f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Best Score pill
        val pillW = 280f
        GameUiPrimitives.drawRoundedRectFilled(shapes, frame.centerX - pillW * 0.5f, pillY, pillW, pillH, 16f, GameUiPalette.SURFACE_HUD)

        var cy = startY
        if (hasResume) {
            val r = RectBounds(bx, cy - btnH, btnW, btnH)
            GameUiPrimitives.drawButtonFilled(shapes, r, GameUiPalette.ACCENT_SUCCESS, GameUiPalette.TEXT_PRIMARY)
            addTarget(r, UiAction.ResumeCampaign)
            cy -= (btnH + btnGap)
        }

        val playRect = RectBounds(bx, cy - btnH, btnW, btnH)
        GameUiPrimitives.drawButtonFilled(shapes, playRect, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.TEXT_PRIMARY)
        addTarget(playRect, UiAction.OpenSetup(timeAttack = false))
        cy -= (btnH + btnGap)

        val halfW = (btnW - 12f) * 0.5f
        val taRect = RectBounds(bx, cy - btnH, halfW, btnH)
        val hsRect = RectBounds(bx + halfW + 12f, cy - btnH, halfW, btnH)
        GameUiPrimitives.drawButtonFilled(shapes, taRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawButtonFilled(shapes, hsRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        addTarget(taRect, UiAction.OpenSetup(timeAttack = true))
        addTarget(hsRect, UiAction.OpenHighScores)
        cy -= (btnH + btnGap)

        val setRect = RectBounds(bx, cy - btnH, halfW, btnH)
        val aboutRect = RectBounds(bx + halfW + 12f, cy - btnH, halfW, btnH)
        GameUiPrimitives.drawButtonFilled(shapes, setRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, aboutRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        addTarget(setRect, UiAction.OpenSettings)
        addTarget(aboutRect, UiAction.OpenAbout)

        val secondaryCtaScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_SECONDARY)
        val primaryCtaScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)
        val hsTextCx = drawCenteredIconAndComputeTextCx(shapes, font, hsRect, "HIGH SCORES", secondaryCtaScale, iconR = 8.5f, gap = 6f) { icx, icy ->
            UiIcons.drawTrophyIcon(shapes, icx, icy, GameUiPalette.ACCENT_WARN, GameUiPalette.SURFACE_ELEVATED, 0.68f)
        }
        val setTextCx = drawCenteredIconAndComputeTextCx(shapes, font, setRect, "SETTINGS", secondaryCtaScale, iconR = 8.5f, gap = 7f) { icx, icy ->
            UiIcons.drawSettingsGearIcon(shapes, icx, icy, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.68f)
        }
        val aboutTextCx = drawCenteredIconAndComputeTextCx(shapes, font, aboutRect, "ABOUT", secondaryCtaScale, iconR = 8.5f, gap = 7f) { icx, icy ->
            UiIcons.drawInfoIcon(shapes, icx, icy, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.68f)
        }
        shapes.end()

        batch.begin()
        val best = saveData.overallBestScore()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "BEST SCORE: $best",
            frame.centerX,
            pillY + pillH * 0.5f,
            CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE),
            GameUiPalette.ACCENT_WARN,
        )

        var ty = startY
        if (hasResume) {
            val snap = saveData.campaignResume!!
            GameUiPrimitives.drawCenteredText(
                batch, font, layout,
                "RESUME REALM ${snap.realmId} (${snap.score})",
                frame.centerX,
                ty - btnH * 0.5f,
                secondaryCtaScale,
                GameUiPalette.BG_CANVAS,
            )
            ty -= (btnH + btnGap)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CAMPAIGN", frame.centerX, ty - btnH * 0.5f, primaryCtaScale, GameUiPalette.BG_CANVAS)
        ty -= (btnH + btnGap)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TIME ATTACK", taRect.x + taRect.w * 0.5f, taRect.y + taRect.h * 0.5f, secondaryCtaScale, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HIGH SCORES", hsTextCx, hsRect.y + hsRect.h * 0.5f, secondaryCtaScale, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", setTextCx, setRect.y + setRect.h * 0.5f, secondaryCtaScale, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABOUT", aboutTextCx, aboutRect.y + aboutRect.h * 0.5f, secondaryCtaScale, GameUiPalette.TEXT_PRIMARY)
        batch.end()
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
    ) {
        val bar = geo.hudBar
        val pauseRect = geo.pauseButton
        addTarget(pauseRect, UiAction.PauseGame)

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
            GameUiPrimitives.drawButtonFilled(shapes, RectBounds(sx, slotsY, slotW, slotsH), bg, border, 7f)
        }

        // Crucible % + Sector Radar vector up/down chevrons (pre-measured so no extra GL flush)
        val smallScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.HUD_SMALL)
        val pct = (engine.crucible.overallReveal * 100f).toInt()
        val pctText = "$pct%"
        val radar = engine.world.computeRadarHint(
            engine.orb.currentTier,
            engine.crucible.needRed(),
            engine.crucible.needGreen(),
            engine.crucible.needBlue(),
        )
        var chevronX = barStartX + measureTextWidth(font, pctText, smallScale) + 12f
        val radarCy = bar.y + 13f
        if (radar.needUp) {
            UiIcons.drawUpChevronIcon(shapes, chevronX, radarCy, GameUiPalette.ACCENT_PRIMARY, 0.85f)
            chevronX += 16f
        }
        if (radar.needDown) {
            UiIcons.drawDownChevronIcon(shapes, chevronX, radarCy, GameUiPalette.ACCENT_WARN, 0.85f)
        }
        shapes.end()

        // Text labels inside HUD bar
        batch.begin()
        val slotScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.HUD_SLOT)
        val scoreScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.HUD_SCORE)

        for (slotIdx in 1..7) {
            val slot = UpgradeSlot.fromSlot(slotIdx)
            val sx = slotsX + (slotIdx - 1) * (slotW + slotGap)
            val isCursor = engine.upgradeBar.cursorSlot == slotIdx
            val textColor = if (isCursor) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
            GameUiPrimitives.drawCenteredText(batch, font, layout, slot.shortLabel, sx + slotW * 0.5f, slotsY + slotsH * 0.5f, slotScale, textColor)
        }

        GameUiPrimitives.drawLeftText(batch, font, layout, pctText, barStartX, bar.y + 13f, smallScale, GameUiPalette.TEXT_PRIMARY)

        // Right Score & Realm/Timer cluster
        val rightEdge = if (settings.leftHandedHud) bar.x + bar.w - 14f else pauseRect.x - 12f
        val scoreStr = engine.score.toString().padStart(6, '0')
        GameUiPrimitives.drawRightText(batch, font, layout, scoreStr, rightEdge, bar.y + bar.h - 19f, scoreScale, GameUiPalette.TEXT_PRIMARY)

        val subText = if (engine.gameMode == GameMode.CAMPAIGN) {
            "R${engine.currentRealmIndex}/8 ${engine.orb.currentTier.label}"
        } else {
            val sec = engine.runElapsedMs / 1000f
            val whole = sec.toInt()
            val tenths = ((sec - whole) * 10).toInt()
            "R${engine.currentRealmIndex} ${whole}.${tenths}s"
        }
        GameUiPrimitives.drawRightText(batch, font, layout, subText, rightEdge, bar.y + 16f, smallScale, GameUiPalette.ACCENT_PRIMARY)

        // Active Anomaly indicator if any
        val anomalyBanner = when {
            engine.director.voidInkTimer > 0f -> "VOID INK ${engine.director.voidInkTimer.toInt() + 1}s"
            engine.director.prismMirageTimer > 0f -> "PRISM MIRAGE! BLAST TO PURGE"
            engine.familiar.astralHaloTimer > 0f -> "STARLIGHT HALO ${engine.familiar.astralHaloTimer.toInt() + 1}s"
            else -> null
        }
        if (anomalyBanner != null) {
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, anomalyBanner, frame.centerX, bar.y - 18f,
                CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.HUD_SCORE), GameUiPalette.ACCENT_WARN,
            )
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
        addTarget(m.closeRect, UiAction.CloseSubModal)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, m.campTab, if (!setupTimeAttackTab) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, m.taTab, if (setupTimeAttackTab) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, m.closeRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)

        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val tabScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.TAB_LABEL)
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)
        val secondaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_SECONDARY)
        val medalScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MEDAL_ROW)

        if (!setupTimeAttackTab) {
            addTarget(m.modernRect, UiAction.SelectSetupPreset(PresetMode.MODERN_TOUCH))
            addTarget(m.classicRect, UiAction.SelectSetupPreset(PresetMode.CLASSIC_BOUNCE))
            addTarget(m.launchRect, UiAction.StartCampaign(setupSelectedPreset))

            GameUiPrimitives.drawButtonFilled(
                shapes, m.modernRect, GameUiPalette.SURFACE_ELEVATED,
                if (setupSelectedPreset == PresetMode.MODERN_TOUCH) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE,
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, m.classicRect, GameUiPalette.SURFACE_ELEVATED,
                if (setupSelectedPreset == PresetMode.CLASSIC_BOUNCE) GameUiPalette.ACCENT_WARN else GameUiPalette.BORDER_SUBTLE,
            )
            GameUiPrimitives.drawButtonFilled(shapes, m.launchRect, GameUiPalette.ACCENT_SUCCESS, GameUiPalette.TEXT_PRIMARY)
            val backTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.closeRect, "BACK", secondaryScale, iconR = 8f, gap = 7f) { icx, icy ->
                UiIcons.drawBackArrowIcon(shapes, icx, icy, GameUiPalette.TEXT_PRIMARY, 0.72f)
            }
            shapes.end()

            batch.begin()
            GameUiPrimitives.drawCenteredText(batch, font, layout, "SELECT MODE", card.x + card.w * 0.5f, card.y + card.h - 24f, titleScale)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "CAMPAIGN", m.campTab.x + m.campTab.w * 0.5f, m.campTab.y + m.campTab.h * 0.5f, tabScale, if (!setupTimeAttackTab) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "TIME ATTACK", m.taTab.x + m.taTab.w * 0.5f, m.taTab.y + m.taTab.h * 0.5f, tabScale, if (setupTimeAttackTab) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)

            GameUiPrimitives.drawLeftText(batch, font, layout, "MODERN TOUCH (1.0x)", m.modernRect.x + 12f, m.modernRect.y + 46f, rowScale, GameUiPalette.ACCENT_PRIMARY)
            GameUiPrimitives.drawLeftText(batch, font, layout, "3 Integrity, Tier-1 Tincta, Auto-Fire", m.modernRect.x + 12f, m.modernRect.y + 20f, subScale, GameUiPalette.TEXT_SECONDARY)

            GameUiPrimitives.drawLeftText(batch, font, layout, "CLASSIC BOUNCE (1.5x)", m.classicRect.x + 12f, m.classicRect.y + 46f, rowScale, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawLeftText(batch, font, layout, "1-Hit Bounce, Unlock Tincta, 1.5x Score", m.classicRect.x + 12f, m.classicRect.y + 20f, subScale, GameUiPalette.TEXT_SECONDARY)

            GameUiPrimitives.drawCenteredText(batch, font, layout, "LAUNCH CAMPAIGN", m.launchRect.x + m.launchRect.w * 0.5f, m.launchRect.y + m.launchRect.h * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "BACK", backTextCx, m.closeRect.y + m.closeRect.h * 0.5f, secondaryScale)
            batch.end()
        } else {
            // Time Attack Realm 1..8 grid + 3-Realm Sprint CTA
            for (rId in 1..8) {
                val rect = m.realmCells[rId - 1]
                val unlocked = rId <= saveData.unlockedTimeAttackWorld
                if (unlocked) addTarget(rect, UiAction.StartTimeAttackRealm(rId))
                GameUiPrimitives.drawButtonFilled(
                    shapes, rect,
                    if (unlocked) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.BG_CANVAS,
                    if (unlocked) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE,
                )
            }

            addTarget(m.launchRect, UiAction.StartTimeAttackSprint)
            GameUiPrimitives.drawButtonFilled(shapes, m.launchRect, GameUiPalette.ACCENT_WARN, GameUiPalette.TEXT_PRIMARY)
            val backTextCx = drawCenteredIconAndComputeTextCx(shapes, font, m.closeRect, "BACK", secondaryScale, iconR = 8f, gap = 7f) { icx, icy ->
                UiIcons.drawBackArrowIcon(shapes, icx, icy, GameUiPalette.TEXT_PRIMARY, 0.72f)
            }
            shapes.end()

            batch.begin()
            GameUiPrimitives.drawCenteredText(batch, font, layout, "TIME ATTACK", card.x + card.w * 0.5f, card.y + card.h - 24f, titleScale)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "CAMPAIGN", m.campTab.x + m.campTab.w * 0.5f, m.campTab.y + m.campTab.h * 0.5f, tabScale, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "TIME ATTACK", m.taTab.x + m.taTab.w * 0.5f, m.taTab.y + m.taTab.h * 0.5f, tabScale, GameUiPalette.BG_CANVAS)

            for (rId in 1..8) {
                val rect = m.realmCells[rId - 1]
                val unlocked = rId <= saveData.unlockedTimeAttackWorld
                val medal = saveData.timeAttackMedals.getOrElse(rId) { ParMedal.NONE }
                val label = if (unlocked) "R$rId" else "LOCK"
                val labelY = if (medal != ParMedal.NONE) rect.y + rect.h * 0.68f else rect.y + rect.h * 0.5f
                GameUiPrimitives.drawCenteredText(batch, font, layout, label, rect.x + rect.w * 0.5f, labelY, tabScale, if (unlocked) GameUiPalette.TEXT_PRIMARY else GameUiPalette.TEXT_SECONDARY)
                if (medal != ParMedal.NONE) {
                    GameUiPrimitives.drawCenteredText(batch, font, layout, medal.label, rect.x + rect.w * 0.5f, rect.y + rect.h * 0.27f, medalScale, GameUiPalette.ACCENT_WARN)
                }
            }

            GameUiPrimitives.drawCenteredText(batch, font, layout, "3-REALM ALCHEMIST SPRINT", m.launchRect.x + m.launchRect.w * 0.5f, m.launchRect.y + m.launchRect.h * 0.5f, secondaryScale, GameUiPalette.BG_CANVAS)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "BACK", backTextCx, m.closeRect.y + m.closeRect.h * 0.5f, secondaryScale)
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
        val card = UiLayoutCalculator.standardModalCard(frame, desiredW = 420f, desiredH = 440f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, GameUiPalette.ACCENT_SUCCESS)

        val pad = 18f
        val innerW = card.w - pad * 2f
        val seals = engine.offeredSeals
        val rowH = 68f
        var ry = card.y + card.h - 146f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (seal in seals) {
            val rect = RectBounds(card.x + pad, ry, innerW, rowH)
            addTarget(rect, UiAction.SelectSanctuarySeal(seal))
            GameUiPrimitives.drawButtonFilled(shapes, rect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS)
            ry -= (rowH + 10f)
        }
        val skipH = max(48f, min(56f, frame.minTouchWorld))
        val skipRect = RectBounds(card.x + pad, card.y + 16f, innerW, skipH)
        addTarget(skipRect, UiAction.SkipSanctuary)
        GameUiPrimitives.drawButtonFilled(shapes, skipRect, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "SANCTUARY LAB", card.x + card.w * 0.5f, card.y + card.h - 28f, titleScale, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Bind 1 Permanent Seal for Run", card.x + card.w * 0.5f, card.y + card.h - 58f, subScale, GameUiPalette.TEXT_SECONDARY)

        ry = card.y + card.h - 146f
        for (seal in seals) {
            GameUiPrimitives.drawLeftText(batch, font, layout, seal.title, card.x + pad + 12f, ry + 46f, rowScale, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawLeftText(batch, font, layout, seal.summary, card.x + pad + 12f, ry + 20f, subScale, GameUiPalette.TEXT_SECONDARY)
            ry -= (rowH + 10f)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "NEXT REALM", skipRect.x + skipRect.w * 0.5f, skipRect.y + skipRect.h * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderPauseModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        frame: UiViewportFrame,
    ) {
        val card = UiLayoutCalculator.standardModalCard(frame, desiredW = 400f, desiredH = 350f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, GameUiPalette.ACCENT_PRIMARY)

        val pad = 22f
        val innerW = card.w - pad * 2f
        val btnH = max(48f, min(58f, frame.minTouchWorld))
        val rResume = RectBounds(card.x + pad, card.y + card.h - 68f - btnH, innerW, btnH)
        val rRestart = RectBounds(card.x + pad, rResume.y - btnH - 12f, innerW, btnH)
        val rSettings = RectBounds(card.x + pad, rRestart.y - btnH - 12f, (innerW - 10f) * 0.5f, btnH)
        val rMenu = RectBounds(rSettings.x + rSettings.w + 10f, rSettings.y, rSettings.w, btnH)

        addTarget(rResume, UiAction.ResumeGame)
        addTarget(rRestart, UiAction.RequestRestart)
        addTarget(rSettings, UiAction.OpenSettings)
        addTarget(rMenu, UiAction.RequestMainMenu)

        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE_LARGE)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)
        val secondaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_SECONDARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, rResume, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, rRestart, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, rSettings, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, rMenu, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER)
        val restartTextCx = drawCenteredIconAndComputeTextCx(shapes, font, rRestart, "RESTART", secondaryScale, iconR = 8.5f, gap = 7f) { icx, icy ->
            UiIcons.drawRestartIcon(shapes, icx, icy, GameUiPalette.ACCENT_WARN, 0.72f)
        }
        val setTextCx = drawCenteredIconAndComputeTextCx(shapes, font, rSettings, "SETTINGS", secondaryScale, iconR = 8.5f, gap = 6f) { icx, icy ->
            UiIcons.drawSettingsGearIcon(shapes, icx, icy, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.68f)
        }
        val menuTextCx = drawCenteredIconAndComputeTextCx(shapes, font, rMenu, "MAIN MENU", secondaryScale, iconR = 8.5f, gap = 6f) { icx, icy ->
            UiIcons.drawHomeIcon(shapes, icx, icy, GameUiPalette.ACCENT_DANGER, GameUiPalette.SURFACE_ELEVATED, 0.68f)
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAUSED", card.x + card.w * 0.5f, card.y + card.h - 34f, titleScale)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", rResume.x + rResume.w * 0.5f, rResume.y + btnH * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESTART", restartTextCx, rRestart.y + btnH * 0.5f, secondaryScale)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", setTextCx, rSettings.y + btnH * 0.5f, secondaryScale)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MAIN MENU", menuTextCx, rMenu.y + btnH * 0.5f, secondaryScale, GameUiPalette.ACCENT_DANGER)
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
        confirmAction: UiAction,
        stayAction: UiAction,
        stayLabel: String = "STAY",
    ) {
        val card = UiLayoutCalculator.confirmModalCard(frame)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, GameUiPalette.ACCENT_DANGER)

        val pad = 20f
        val btnW = (card.w - pad * 2f - 12f) * 0.5f
        val btnH = max(48f, min(58f, frame.minTouchWorld))
        val stayRect = RectBounds(card.x + pad, card.y + 22f, btnW, btnH)
        val confirmRect = RectBounds(stayRect.x + btnW + 12f, card.y + 22f, btnW, btnH)

        addTarget(stayRect, stayAction)
        addTarget(confirmRect, confirmAction)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, stayRect, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, confirmRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER)
        shapes.end()

        batch.begin()
        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)
        val secondaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, title, card.x + card.w * 0.5f, card.y + card.h - 38f, titleScale, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, body, card.x + card.w * 0.5f, card.y + card.h - 94f, subScale, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, stayLabel, stayRect.x + btnW * 0.5f, stayRect.y + btnH * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, confirmLabel, confirmRect.x + btnW * 0.5f, confirmRect.y + btnH * 0.5f, secondaryScale, GameUiPalette.ACCENT_DANGER)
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
        val card = UiLayoutCalculator.endModalCard(frame)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, frame, card, accent)

        val pad = 22f
        val innerW = card.w - pad * 2f
        val btnH = max(48f, min(58f, frame.minTouchWorld))
        val menuRect = RectBounds(card.x + pad, card.y + 20f, innerW, btnH)
        val againRect = RectBounds(card.x + pad, menuRect.y + btnH + 12f, innerW, btnH)
        addTarget(againRect, UiAction.PlayAgain)
        addTarget(menuRect, UiAction.ConfirmMainMenu)

        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val scoreScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE_LARGE)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)
        val secondaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_SECONDARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, againRect, accent)
        GameUiPrimitives.drawButtonFilled(shapes, menuRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        val endMenuTextCx = drawCenteredIconAndComputeTextCx(shapes, font, menuRect, "MAIN MENU", secondaryScale, iconR = 8.5f, gap = 7f) { icx, icy ->
            UiIcons.drawHomeIcon(shapes, icx, icy, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.72f)
        }
        shapes.end()

        val title = when (route) {
            ScreenRoute.CAMPAIGN_VICTORY -> "AETHERIS RESTORED!"
            ScreenRoute.LEVEL_COMPLETE -> "TIME ATTACK COMPLETE"
            else -> "ORB SHATTERED"
        }
        batch.begin()

        GameUiPrimitives.drawCenteredText(batch, font, layout, title, card.x + card.w * 0.5f, card.y + card.h - 36f, titleScale, accent)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SCORE: ${engine.score}", card.x + card.w * 0.5f, card.y + card.h - 86f, scoreScale)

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
        GameUiPrimitives.drawCenteredText(batch, font, layout, detail, card.x + card.w * 0.5f, card.y + card.h - 126f, subScale, GameUiPalette.TEXT_SECONDARY)

        if (isNewBestFlag) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "NEW BEST!", card.x + card.w * 0.5f, card.y + card.h - 162f, primaryScale, GameUiPalette.ACCENT_WARN)
        }

        GameUiPrimitives.drawCenteredText(batch, font, layout, "PLAY AGAIN", againRect.x + innerW * 0.5f, againRect.y + btnH * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MAIN MENU", endMenuTextCx, menuRect.y + btnH * 0.5f, secondaryScale)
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
        addTarget(m.closeRect, UiAction.CloseSubModal)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, m.tabModern, if (highScoreTab == HighScoreTab.MODERN) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, m.tabClassic, if (highScoreTab == HighScoreTab.CLASSIC) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, m.tabMedals, if (highScoreTab == HighScoreTab.MEDALS) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, m.resetRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawButtonFilled(shapes, m.closeRect, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val tabScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.TAB_LABEL)
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val medalScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MEDAL_ROW)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "HIGH SCORES HALL", card.x + card.w * 0.5f, card.y + card.h - 24f, titleScale, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MODERN", m.tabModern.x + m.tabModern.w * 0.5f, m.tabModern.y + m.tabModern.h * 0.5f, tabScale, if (highScoreTab == HighScoreTab.MODERN) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLASSIC", m.tabClassic.x + m.tabClassic.w * 0.5f, m.tabClassic.y + m.tabClassic.h * 0.5f, tabScale, if (highScoreTab == HighScoreTab.CLASSIC) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MEDALS", m.tabMedals.x + m.tabMedals.w * 0.5f, m.tabMedals.y + m.tabMedals.h * 0.5f, tabScale, if (highScoreTab == HighScoreTab.MEDALS) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)

        when (highScoreTab) {
            HighScoreTab.MODERN, HighScoreTab.CLASSIC -> {
                var ly = m.listStartY
                val list = if (highScoreTab == HighScoreTab.MODERN) saveData.modernHighScores else saveData.classicHighScores
                if (list.isEmpty()) {
                    GameUiPrimitives.drawCenteredText(batch, font, layout, "No runs recorded yet.", card.x + card.w * 0.5f, ly - 50f, rowScale, GameUiPalette.TEXT_SECONDARY)
                } else {
                    for ((idx, entry) in list.withIndex()) {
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
                    GameUiPrimitives.drawLeftText(batch, font, layout, label, card.x + m.pad + 6f, ly, medalScale)
                    GameUiPrimitives.drawRightText(batch, font, layout, valStr, card.x + card.w - m.pad - 6f, ly, medalScale, GameUiPalette.ACCENT_WARN)
                    ly -= m.medalRowStep
                }
            }
        }

        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET SCORES", m.resetRect.x + m.resetRect.w * 0.5f, m.resetRect.y + m.resetRect.h * 0.5f, tabScale, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DONE", m.closeRect.x + m.closeRect.w * 0.5f, m.closeRect.y + m.closeRect.h * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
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
        addTarget(m.closeRect, UiAction.CloseSubModal)
        addTarget(m.modalCloseX, UiAction.CloseSubModal)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, m.modalCloseX, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        UiIcons.drawCloseIcon(shapes, m.modalCloseX.x + m.modalCloseX.w * 0.5f, m.modalCloseX.y + m.modalCloseX.h * 0.5f, GameUiPalette.TEXT_PRIMARY, 0.85f)
        for (rect in m.allRowRects) {
            GameUiPrimitives.drawButtonFilled(shapes, rect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        }
        GameUiPrimitives.drawButtonFilled(shapes, m.closeRect, GameUiPalette.ACCENT_PRIMARY, null, 10f)

        // Leading icons + pill toggle switches on boolean rows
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
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", card.x + card.w * 0.5f, m.titleY, titleScale)
        GameUiPrimitives.drawLeftText(batch, font, layout, "AUDIO & ACCESSIBILITY", m.leftX, m.headerY, headerScale, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "CONTROLS & GAMEPLAY", m.rightX, m.headerY, headerScale, GameUiPalette.ACCENT_WARN)

        drawIconRowLabel(batch, font, m.rSound, "Sound Effects")
        drawIconRowLabel(batch, font, m.rMusic, "Synth Music")
        drawIconRowLabel(batch, font, m.rHaptics, "Haptics")
        drawIconRowLabel(batch, font, m.rReduced, "Reduced Motion")
        drawIconRowLabelWithValue(batch, font, m.rAbout, "About & Privacy", "OPEN", true)

        drawToggleRowText(batch, font, m.rPreset, "Default Preset", if (settings.defaultPreset == PresetMode.MODERN_TOUCH) "MODERN" else "CLASSIC", true)
        drawToggleRowText(batch, font, m.rScheme, "Left Control", if (settings.controlScheme == ControlScheme.STICK) "STICK" else "DRAG", true)
        drawIconRowLabel(batch, font, m.rAutoFire, "Auto-Fire")
        drawIconRowLabel(batch, font, m.rAutoClaim, "Auto-Claim")
        drawIconRowLabel(batch, font, m.rLeftHud, "Left-Handed HUD")

        GameUiPrimitives.drawCenteredText(batch, font, layout, "DONE", m.closeRect.x + m.closeRect.w * 0.5f, m.closeRect.y + m.closeRect.h * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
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
        active: Boolean,
    ) {
        val cy = rect.y + rect.h * 0.5f
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        GameUiPrimitives.drawLeftText(batch, font, layout, label, rect.x + 48f, cy, rowScale, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawRightText(
            batch, font, layout, value, rect.x + rect.w - 14f, cy, rowScale,
            if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
        )
    }

    private fun drawToggleRowText(
        batch: SpriteBatch,
        font: BitmapFont,
        rect: RectBounds,
        label: String,
        value: String,
        active: Boolean,
    ) {
        val cy = rect.y + rect.h * 0.5f
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        GameUiPrimitives.drawLeftText(batch, font, layout, label, rect.x + 12f, cy, rowScale, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawRightText(
            batch, font, layout, value, rect.x + rect.w - 12f, cy, rowScale,
            if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
        )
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
        addTarget(m.closeRect, UiAction.CloseSubModal)
        addTarget(m.modalCloseX, UiAction.CloseSubModal)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, m.modalCloseX, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        UiIcons.drawCloseIcon(shapes, m.modalCloseX.x + m.modalCloseX.w * 0.5f, m.modalCloseX.y + m.modalCloseX.h * 0.5f, GameUiPalette.TEXT_PRIMARY, 0.85f)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, m.trustPill.x, m.trustPill.y, m.trustPill.w, m.trustPill.h, m.trustPill.h * 0.5f, GameUiPalette.SURFACE_ELEVATED,
        )
        GameUiPrimitives.drawButtonFilled(shapes, m.privacyRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, m.rateRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawButtonFilled(shapes, m.closeRect, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        val titleScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.MODAL_TITLE)
        val subScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.SUBTITLE)
        val rowScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.ROW_LABEL)
        val secondaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_SECONDARY)
        val primaryScale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.CTA_PRIMARY)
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

        GameUiPrimitives.drawCenteredText(batch, font, layout, "PRIVACY POLICY", m.privacyRect.x + m.privacyRect.w * 0.5f, m.privacyRect.y + m.privacyRect.h * 0.5f, secondaryScale)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RATE APP", m.rateRect.x + m.rateRect.w * 0.5f, m.rateRect.y + m.rateRect.h * 0.5f, secondaryScale, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLOSE", m.closeRect.x + m.closeRect.w * 0.5f, m.closeRect.y + m.closeRect.h * 0.5f, primaryScale, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun addTarget(rect: RectBounds, action: UiAction) {
        if (targetCount >= targets.size) return
        targets[targetCount++].set(rect, action)
    }

    private fun addTarget(x: Float, y: Float, w: Float, h: Float, action: UiAction) {
        if (targetCount >= targets.size) return
        targets[targetCount++].set(x, y, w, h, action)
    }

    private fun measureTextWidth(font: BitmapFont, text: String, scale: Float): Float {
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
        val iconCy = rect.y + rect.h * 0.5f
        drawIcon(iconCx, iconCy)
        return iconCx + iconR + gap + textW * 0.5f
    }
}
