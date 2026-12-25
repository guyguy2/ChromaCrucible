package com.happypuppy.chromacrucible.ui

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
        val title = ModalLayoutCalculator.title(frame, hasResume = false)
        val settings = ModalLayoutCalculator.settings(frame)
        val about = ModalLayoutCalculator.about(frame)
        val setup = ModalLayoutCalculator.playSetup(frame)
        val pause = ModalLayoutCalculator.pause(frame)
        val end = ModalLayoutCalculator.end(frame)

        return listOf(
            CrucibleIconControlSpec("hud_pause", "Pause game", CrucibleControlTier.ICON_ONLY, "hud", geo.pauseButton),

            CrucibleIconControlSpec("title_high_scores", "Open high scores", CrucibleControlTier.ICON_AND_LABEL, "title", title.highScoresRect),
            CrucibleIconControlSpec("title_settings", "Open settings", CrucibleControlTier.ICON_AND_LABEL, "title", title.settingsRect),
            CrucibleIconControlSpec("title_about", "About Chroma Crucible", CrucibleControlTier.ICON_AND_LABEL, "title", title.aboutRect),

            CrucibleIconControlSpec("setup_back", "Back to title", CrucibleControlTier.ICON_AND_LABEL, "setup", setup.closeRect),

            CrucibleIconControlSpec("pause_restart", "Restart run", CrucibleControlTier.ICON_AND_LABEL, "pause", pause.rRestart),
            CrucibleIconControlSpec("pause_settings", "Open settings", CrucibleControlTier.ICON_AND_LABEL, "pause", pause.rSettings),
            CrucibleIconControlSpec("pause_menu", "Return to main menu", CrucibleControlTier.ICON_AND_LABEL, "pause", pause.rMenu),

            CrucibleIconControlSpec("end_menu", "Return to main menu", CrucibleControlTier.ICON_AND_LABEL, "end", end.menuRect),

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
