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
        val highScores = ModalLayoutCalculator.highScores(frame)
        val sanctuary = ModalLayoutCalculator.sanctuary(frame, sealCount = 3)

        return listOf(
            // Gameplay HUD
            CrucibleIconControlSpec("hud_pause", "Pause game", CrucibleControlTier.ICON_ONLY, "hud", geo.pauseButton),

            // Title screen (Tier 1 icon-only utility bar + Tier 2 mode CTAs)
            CrucibleIconControlSpec("title_high_scores", "Open high scores", CrucibleControlTier.ICON_ONLY, "title", title.highScoresRect),
            CrucibleIconControlSpec("title_settings", "Open settings", CrucibleControlTier.ICON_ONLY, "title", title.settingsRect),
            CrucibleIconControlSpec("title_about", "About Chroma Crucible", CrucibleControlTier.ICON_ONLY, "title", title.aboutRect),
            CrucibleIconControlSpec("title_campaign", "Start campaign", CrucibleControlTier.ICON_AND_LABEL, "title", title.playRect),
            CrucibleIconControlSpec("title_time_attack", "Start time attack", CrucibleControlTier.ICON_AND_LABEL, "title", title.timeAttackRect),

            // Play Setup modal
            CrucibleIconControlSpec("setup_close_x", "Close mode setup", CrucibleControlTier.ICON_ONLY, "setup", setup.modalCloseX),
            CrucibleIconControlSpec("setup_tab_campaign", "Campaign tab", CrucibleControlTier.ICON_AND_LABEL, "setup", setup.campTab),
            CrucibleIconControlSpec("setup_tab_time_attack", "Time attack tab", CrucibleControlTier.ICON_AND_LABEL, "setup", setup.taTab),
            CrucibleIconControlSpec("setup_modern", "Select Modern Touch preset", CrucibleControlTier.ICON_AND_LABEL, "setup", setup.modernRect),
            CrucibleIconControlSpec("setup_classic", "Select Classic Bounce preset", CrucibleControlTier.ICON_AND_LABEL, "setup", setup.classicRect),
            CrucibleIconControlSpec("setup_launch", "Launch selected mode", CrucibleControlTier.ICON_AND_LABEL, "setup", setup.launchRect),

            // Pause modal (Primary resume CTA + Tier 1 icon-only utility row)
            CrucibleIconControlSpec("pause_resume", "Resume game", CrucibleControlTier.ICON_AND_LABEL, "pause", pause.rResume),
            CrucibleIconControlSpec("pause_restart", "Restart run", CrucibleControlTier.ICON_ONLY, "pause", pause.rRestart),
            CrucibleIconControlSpec("pause_settings", "Open settings", CrucibleControlTier.ICON_ONLY, "pause", pause.rSettings),
            CrucibleIconControlSpec("pause_menu", "Return to main menu", CrucibleControlTier.ICON_ONLY, "pause", pause.rMenu),

            // End modal (Tier 1 icon-only Home + Primary Replay CTA)
            CrucibleIconControlSpec("end_menu", "Return to main menu", CrucibleControlTier.ICON_ONLY, "end", end.menuRect),
            CrucibleIconControlSpec("end_play_again", "Play again", CrucibleControlTier.ICON_AND_LABEL, "end", end.againRect),

            // High Scores modal
            CrucibleIconControlSpec("high_scores_close_x", "Close high scores", CrucibleControlTier.ICON_ONLY, "high_scores", highScores.modalCloseX),
            CrucibleIconControlSpec("high_scores_tab_modern", "Modern high scores tab", CrucibleControlTier.ICON_AND_LABEL, "high_scores", highScores.tabModern),
            CrucibleIconControlSpec("high_scores_tab_classic", "Classic high scores tab", CrucibleControlTier.ICON_AND_LABEL, "high_scores", highScores.tabClassic),
            CrucibleIconControlSpec("high_scores_tab_medals", "Time attack medals tab", CrucibleControlTier.ICON_AND_LABEL, "high_scores", highScores.tabMedals),
            CrucibleIconControlSpec("high_scores_reset", "Reset all high scores", CrucibleControlTier.ICON_AND_LABEL, "high_scores", highScores.resetRect),

            // Sanctuary Lab modal
            CrucibleIconControlSpec("sanctuary_next_realm", "Proceed to next realm", CrucibleControlTier.ICON_AND_LABEL, "sanctuary", sanctuary.skipRect),

            // Settings modal (Tier 1 close X + all 10 icon-backed rows)
            CrucibleIconControlSpec("settings_close_x", "Close settings", CrucibleControlTier.ICON_ONLY, "settings", settings.modalCloseX),
            CrucibleIconControlSpec("settings_sound", "Toggle sound effects", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rSound),
            CrucibleIconControlSpec("settings_music", "Toggle synth music", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rMusic),
            CrucibleIconControlSpec("settings_haptics", "Toggle haptics", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rHaptics),
            CrucibleIconControlSpec("settings_reduced_motion", "Toggle reduced motion", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rReduced),
            CrucibleIconControlSpec("settings_about", "Open about and privacy", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rAbout),
            CrucibleIconControlSpec("settings_default_preset", "Cycle default gameplay preset", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rPreset),
            CrucibleIconControlSpec("settings_control_scheme", "Toggle stick or relative drag control", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rScheme),
            CrucibleIconControlSpec("settings_auto_fire", "Toggle auto-fire", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rAutoFire),
            CrucibleIconControlSpec("settings_auto_claim", "Toggle auto-claim", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rAutoClaim),
            CrucibleIconControlSpec("settings_left_hud", "Toggle left-handed HUD", CrucibleControlTier.ICON_AND_LABEL, "settings", settings.rLeftHud),

            // About modal (Tier 1 close X + icon-backed links)
            CrucibleIconControlSpec("about_close_x", "Close about dialog", CrucibleControlTier.ICON_ONLY, "about", about.modalCloseX),
            CrucibleIconControlSpec("about_privacy", "Open privacy policy", CrucibleControlTier.ICON_AND_LABEL, "about", about.privacyRect),
            CrucibleIconControlSpec("about_rate", "Rate Chroma Crucible", CrucibleControlTier.ICON_AND_LABEL, "about", about.rateRect),
        )
    }
}
