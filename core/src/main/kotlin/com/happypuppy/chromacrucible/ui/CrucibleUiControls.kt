package com.happypuppy.chromacrucible.ui

import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin registry of icon-backed controls for Chroma Crucible (zero libGDX/Android imports).
 * Aligns with common_ui/STANDARDS.md Section 2.4 for JVM verification.
 */
enum class CrucibleControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
}

data class CrucibleIconControlSpec(
    val id: String,
    val contentDescription: String,
    val tier: CrucibleControlTier,
    val screen: String,
    val rect: RectBounds,
)

object CrucibleUiControls {
    const val MIN_TOUCH_SIZE: Float = 48f
    const val MIN_GAP: Float = 8f

    fun controlsFor(
        frame: UiViewportFrame,
        geo: GameplayControlGeometry,
    ): List<CrucibleIconControlSpec> {
        val settings = ModalLayoutCalculator.settings(frame)
        val about = ModalLayoutCalculator.about(frame)
        val setup = ModalLayoutCalculator.playSetup(frame)

        // Title button rects mirror CrucibleUiOverlay.renderTitleBackdropAndScreen
        val btnW = min(380f, frame.contentWidth - 40f)
        val btnH = max(50f, frame.minTouchWorld)
        val btnGap = 10f
        val pillY = frame.contentTop - 202f
        val startY = min(frame.centerY + 12f, pillY - 10f)
        val bx = frame.centerX - btnW * 0.5f
        val halfW = (btnW - 12f) * 0.5f
        val row2Y = startY - (btnH + btnGap)
        val row3Y = row2Y - (btnH + btnGap)
        val titleHsRect = RectBounds(bx + halfW + 12f, row2Y - btnH, halfW, btnH)
        val titleSetRect = RectBounds(bx, row3Y - btnH, halfW, btnH)
        val titleAboutRect = RectBounds(bx + halfW + 12f, row3Y - btnH, halfW, btnH)

        // Pause modal button rects mirror CrucibleUiOverlay.renderPauseModal
        val pCard = UiLayoutCalculator.standardModalCard(frame, desiredW = 400f, desiredH = 350f)
        val pPad = 22f
        val pInnerW = pCard.w - pPad * 2f
        val pBtnH = max(48f, min(58f, frame.minTouchWorld))
        val pResume = RectBounds(pCard.x + pPad, pCard.y + pCard.h - 68f - pBtnH, pInnerW, pBtnH)
        val pRestart = RectBounds(pCard.x + pPad, pResume.y - pBtnH - 12f, pInnerW, pBtnH)
        val pSettings = RectBounds(pCard.x + pPad, pRestart.y - pBtnH - 12f, (pInnerW - 10f) * 0.5f, pBtnH)
        val pMenu = RectBounds(pSettings.x + pSettings.w + 10f, pSettings.y, pSettings.w, pBtnH)

        // End modal main menu rect
        val eCard = UiLayoutCalculator.endModalCard(frame)
        val eMenu = RectBounds(eCard.x + pPad, eCard.y + 20f, eCard.w - pPad * 2f, pBtnH)

        return listOf(
            CrucibleIconControlSpec("hud_pause", "Pause game", CrucibleControlTier.ICON_ONLY, "hud", geo.pauseButton),

            CrucibleIconControlSpec("title_high_scores", "Open high scores", CrucibleControlTier.ICON_AND_LABEL, "title", titleHsRect),
            CrucibleIconControlSpec("title_settings", "Open settings", CrucibleControlTier.ICON_AND_LABEL, "title", titleSetRect),
            CrucibleIconControlSpec("title_about", "About Chroma Crucible", CrucibleControlTier.ICON_AND_LABEL, "title", titleAboutRect),

            CrucibleIconControlSpec("setup_back", "Back to title", CrucibleControlTier.ICON_AND_LABEL, "setup", setup.closeRect),

            CrucibleIconControlSpec("pause_restart", "Restart run", CrucibleControlTier.ICON_AND_LABEL, "pause", pRestart),
            CrucibleIconControlSpec("pause_settings", "Open settings", CrucibleControlTier.ICON_AND_LABEL, "pause", pSettings),
            CrucibleIconControlSpec("pause_menu", "Return to main menu", CrucibleControlTier.ICON_AND_LABEL, "pause", pMenu),

            CrucibleIconControlSpec("end_menu", "Return to main menu", CrucibleControlTier.ICON_AND_LABEL, "end", eMenu),

            CrucibleIconControlSpec("settings_close_x", "Close settings", CrucibleControlTier.ICON_ONLY, "settings", settings.modalCloseX),
            CrucibleIconControlSpec("settings_sound", "Toggle sound effects", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rSound),
            CrucibleIconControlSpec("settings_music", "Toggle synth music", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rMusic),
            CrucibleIconControlSpec("settings_haptics", "Toggle haptics", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rHaptics),
            CrucibleIconControlSpec("settings_reduced_motion", "Toggle reduced motion", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rReduced),
            CrucibleIconControlSpec("settings_about", "Open about and privacy", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rAbout),
            CrucibleIconControlSpec("settings_auto_fire", "Toggle auto-fire", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rAutoFire),
            CrucibleIconControlSpec("settings_auto_claim", "Toggle auto-claim", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rAutoClaim),
            CrucibleIconControlSpec("settings_left_hud", "Toggle left-handed HUD", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rLeftHud),

            CrucibleIconControlSpec("about_close_x", "Close about dialog", CrucibleControlTier.ICON_ONLY, "about", about.modalCloseX),
        )
    }
}
