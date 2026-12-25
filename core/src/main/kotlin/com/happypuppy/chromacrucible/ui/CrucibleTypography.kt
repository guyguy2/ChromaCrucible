package com.happypuppy.chromacrucible.ui

/**
 * Pure-Kotlin typography scale tokens for Chroma Crucible's 960x540 virtual UI viewport
 * backed by `arcade_ui.fnt` (Inter bold, native size = 34 px).
 *
 * All total scales (`ARCADE_FONT_SCALE_FACTOR * logicalScale`) stay `<= 1.00f` to avoid
 * bitmap upscaling blur while keeping body/menu/HUD labels comfortably legible.
 */
object CrucibleTypography {
    const val ARCADE_FONT_NATIVE_SIZE = 34f
    const val ARCADE_FONT_SCALE_FACTOR = 0.85f
    const val FALLBACK_FONT_SCALE_FACTOR = 1.0f
    const val MAX_TOTAL_SCALE = 1.00f

    // Approximate equivalent Android sp multiplier on ~411dp tall landscape phones (411.4 / 540).
    const val WORLD_UNIT_TO_EQ_SP = 0.762f

    // Hero titles (kept <= 1.00 total scale to prevent upscaling blur)
    const val HERO_TITLE = 1.15f
    const val SPLASH_TITLE = 1.12f

    // Modal headers & About app name (~24-30 wu / 18-23 sp)
    const val MODAL_TITLE_LARGE = 0.96f
    const val MODAL_TITLE = 0.92f

    // Primary action CTAs (~20-23 wu / 15-17.5 sp)
    const val CTA_PRIMARY = 0.76f

    // Secondary buttons, settings rows, menu rows & tabs (~18.5-21 wu / 14-16 sp)
    const val CTA_SECONDARY = 0.68f
    const val ROW_LABEL = 0.66f
    const val TAB_LABEL = 0.64f

    // Subtitles, section headers, About pills, body copy & medals (~15-17 wu / 11.5-13 sp)
    const val SUBTITLE = 0.56f
    const val MEDAL_ROW = 0.54f

    // Gameplay HUD & touch control pads (>= 13.5 wu / >= 10.3 sp)
    const val HUD_SCORE = 0.66f
    const val HUD_CONTROL = 0.62f
    const val HUD_CONTROL_MEDIUM = 0.58f
    const val HUD_CONTROL_COMPACT = 0.52f
    const val HUD_SMALL = 0.52f
    const val HUD_SLOT = 0.48f

    // World-space popups & bonus banners
    const val WORLD_FLOATING = 0.64f
    const val WORLD_BANNER = 0.78f

    fun totalScale(fontScaleFactor: Float, logicalScale: Float): Float =
        fontScaleFactor * logicalScale

    fun worldUnits(logicalScale: Float, fontScaleFactor: Float = ARCADE_FONT_SCALE_FACTOR): Float =
        ARCADE_FONT_NATIVE_SIZE * totalScale(fontScaleFactor, logicalScale)

    fun equivalentSp(logicalScale: Float, fontScaleFactor: Float = ARCADE_FONT_SCALE_FACTOR): Float =
        worldUnits(logicalScale, fontScaleFactor) * WORLD_UNIT_TO_EQ_SP

    val ALL_LOGICAL_SCALES: Map<String, Float> = linkedMapOf(
        "HERO_TITLE" to HERO_TITLE,
        "SPLASH_TITLE" to SPLASH_TITLE,
        "MODAL_TITLE_LARGE" to MODAL_TITLE_LARGE,
        "MODAL_TITLE" to MODAL_TITLE,
        "CTA_PRIMARY" to CTA_PRIMARY,
        "CTA_SECONDARY" to CTA_SECONDARY,
        "ROW_LABEL" to ROW_LABEL,
        "TAB_LABEL" to TAB_LABEL,
        "SUBTITLE" to SUBTITLE,
        "MEDAL_ROW" to MEDAL_ROW,
        "HUD_SCORE" to HUD_SCORE,
        "HUD_CONTROL" to HUD_CONTROL,
        "HUD_CONTROL_MEDIUM" to HUD_CONTROL_MEDIUM,
        "HUD_CONTROL_COMPACT" to HUD_CONTROL_COMPACT,
        "HUD_SMALL" to HUD_SMALL,
        "HUD_SLOT" to HUD_SLOT,
        "WORLD_FLOATING" to WORLD_FLOATING,
        "WORLD_BANNER" to WORLD_BANNER,
    )
}
