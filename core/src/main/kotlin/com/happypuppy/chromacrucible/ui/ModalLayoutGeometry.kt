package com.happypuppy.chromacrucible.ui

import kotlin.math.max
import kotlin.math.min

data class PlaySetupLayout(
    val card: RectBounds,
    val pad: Float,
    val innerW: Float,
    val campTab: RectBounds,
    val taTab: RectBounds,
    val modernRect: RectBounds,
    val classicRect: RectBounds,
    val realmCells: List<RectBounds>,
    val launchRect: RectBounds,
    val closeRect: RectBounds,
)

data class HighScoresLayout(
    val card: RectBounds,
    val pad: Float,
    val innerW: Float,
    val tabModern: RectBounds,
    val tabClassic: RectBounds,
    val tabMedals: RectBounds,
    val resetRect: RectBounds,
    val closeRect: RectBounds,
    val listStartY: Float,
    val medalStartY: Float,
    val medalRowStep: Float,
)

data class SettingsLayout(
    val card: RectBounds,
    val leftX: Float,
    val rightX: Float,
    val titleY: Float,
    val headerY: Float,
    val rSound: RectBounds,
    val rMusic: RectBounds,
    val rHaptics: RectBounds,
    val rReduced: RectBounds,
    val rAbout: RectBounds,
    val rPreset: RectBounds,
    val rScheme: RectBounds,
    val rAutoFire: RectBounds,
    val rAutoClaim: RectBounds,
    val rLeftHud: RectBounds,
    val closeRect: RectBounds,
    val modalCloseX: RectBounds,
) {
    val allRowRects: List<RectBounds>
        get() = listOf(rSound, rMusic, rHaptics, rReduced, rAbout, rPreset, rScheme, rAutoFire, rAutoClaim, rLeftHud)
}

data class AboutLayout(
    val card: RectBounds,
    val trustPill: RectBounds,
    val privacyRect: RectBounds,
    val rateRect: RectBounds,
    val closeRect: RectBounds,
    val modalCloseX: RectBounds,
    val logoY: Float,
    val appNameY: Float,
    val versionY: Float,
    val taglineY: Float,
    val footerY: Float,
)

object ModalLayoutCalculator {

    fun playSetup(frame: UiViewportFrame): PlaySetupLayout {
        val card = UiLayoutCalculator.standardModalCard(frame, desiredW = 420f, desiredH = 456f)
        val pad = 18f
        val innerW = card.w - pad * 2f
        val tabW = (innerW - 10f) * 0.5f
        val tabH = max(48f, min(52f, frame.minTouchWorld))
        val tabY = card.y + card.h - 56f - tabH

        val campTab = RectBounds(card.x + pad, tabY, tabW, tabH)
        val taTab = RectBounds(card.x + pad + tabW + 10f, tabY, tabW, tabH)

        val closeH = max(48f, min(52f, frame.minTouchWorld))
        val closeRect = RectBounds(card.x + pad, card.y + 14f, innerW, closeH)
        val ctaH = max(48f, min(54f, frame.minTouchWorld))
        val launchRect = RectBounds(card.x + pad, closeRect.y + closeRect.h + 10f, innerW, ctaH)

        val modernRect = RectBounds(card.x + pad, tabY - 12f - 68f, innerW, 68f)
        val classicRect = RectBounds(card.x + pad, modernRect.y - 10f - 68f, innerW, 68f)

        val cols = 4
        val cellGap = 8f
        val cellW = (innerW - cellGap * (cols - 1)) / cols
        val cellH = 56f
        val row1Y = tabY - 14f - cellH
        val row2Y = row1Y - 10f - cellH
        val cells = List(8) { idx ->
            val col = idx % cols
            val row = idx / cols
            val cx = card.x + pad + col * (cellW + cellGap)
            val cy = if (row == 0) row1Y else row2Y
            RectBounds(cx, cy, cellW, cellH)
        }

        return PlaySetupLayout(
            card = card,
            pad = pad,
            innerW = innerW,
            campTab = campTab,
            taTab = taTab,
            modernRect = modernRect,
            classicRect = classicRect,
            realmCells = cells,
            launchRect = launchRect,
            closeRect = closeRect,
        )
    }

    fun highScores(frame: UiViewportFrame): HighScoresLayout {
        val card = UiLayoutCalculator.standardModalCard(frame, desiredW = 420f, desiredH = 456f)
        val pad = 16f
        val innerW = card.w - pad * 2f
        val tabW = (innerW - 12f) / 3f
        val tabH = max(48f, min(52f, frame.minTouchWorld))
        val tabY = card.y + card.h - 54f - tabH

        val tMod = RectBounds(card.x + pad, tabY, tabW, tabH)
        val tCls = RectBounds(tMod.x + tabW + 6f, tabY, tabW, tabH)
        val tMed = RectBounds(tCls.x + tabW + 6f, tabY, tabW, tabH)

        val halfBtn = (innerW - 10f) * 0.5f
        val btnH = max(48f, min(54f, frame.minTouchWorld))
        val resetRect = RectBounds(card.x + pad, card.y + 14f, halfBtn, btnH)
        val closeRect = RectBounds(resetRect.x + halfBtn + 10f, card.y + 14f, halfBtn, btnH)

        return HighScoresLayout(
            card = card,
            pad = pad,
            innerW = innerW,
            tabModern = tMod,
            tabClassic = tCls,
            tabMedals = tMed,
            resetRect = resetRect,
            closeRect = closeRect,
            listStartY = tabY - 32f,
            medalStartY = tabY - 22f,
            medalRowStep = 28f,
        )
    }

    fun settings(frame: UiViewportFrame): SettingsLayout {
        val card = UiLayoutCalculator.settingsModalCard(frame)
        val pad = 18f
        val colGap = 16f
        val colW = (card.w - pad * 2f - colGap) * 0.5f
        val leftX = card.x + pad
        val rightX = leftX + colW + colGap
        val rowH = max(48f, min(50f, frame.minTouchWorld))
        val rowGap = 7f
        val topY = card.y + card.h - 136f
        val step = rowH + rowGap

        val closeW = 180f
        val closeH = max(48f, min(56f, frame.minTouchWorld))
        val closeRect = RectBounds(card.x + card.w - pad - closeW, card.y + 14f, closeW, closeH)
        val modalCloseXSize = max(48f, min(50f, frame.minTouchWorld))
        val modalCloseX = RectBounds(
            x = card.x + card.w - 10f - modalCloseXSize,
            y = card.y + card.h - 10f - modalCloseXSize,
            w = modalCloseXSize,
            h = modalCloseXSize,
        )

        return SettingsLayout(
            card = card,
            leftX = leftX,
            rightX = rightX,
            titleY = modalCloseX.y + modalCloseX.h * 0.5f,
            headerY = topY + rowH + 14f,
            rSound = RectBounds(leftX, topY, colW, rowH),
            rMusic = RectBounds(leftX, topY - step, colW, rowH),
            rHaptics = RectBounds(leftX, topY - 2f * step, colW, rowH),
            rReduced = RectBounds(leftX, topY - 3f * step, colW, rowH),
            rAbout = RectBounds(leftX, topY - 4f * step, colW, rowH),
            rPreset = RectBounds(rightX, topY, colW, rowH),
            rScheme = RectBounds(rightX, topY - step, colW, rowH),
            rAutoFire = RectBounds(rightX, topY - 2f * step, colW, rowH),
            rAutoClaim = RectBounds(rightX, topY - 3f * step, colW, rowH),
            rLeftHud = RectBounds(rightX, topY - 4f * step, colW, rowH),
            closeRect = closeRect,
            modalCloseX = modalCloseX,
        )
    }

    fun about(frame: UiViewportFrame): AboutLayout {
        val card = UiLayoutCalculator.aboutModalCard(frame)
        val pad = 20f
        val innerW = card.w - pad * 2f
        val btnH = max(48f, min(54f, frame.minTouchWorld))
        val halfW = (innerW - 10f) * 0.5f

        val closeRect = RectBounds(card.x + pad, card.y + 16f, innerW, btnH)
        val privacyRect = RectBounds(card.x + pad, closeRect.y + btnH + 10f, halfW, btnH)
        val rateRect = RectBounds(privacyRect.x + halfW + 10f, privacyRect.y, halfW, btnH)
        val modalCloseXSize = max(48f, min(50f, frame.minTouchWorld))
        val modalCloseX = RectBounds(
            x = card.x + card.w - 10f - modalCloseXSize,
            y = card.y + card.h - 10f - modalCloseXSize,
            w = modalCloseXSize,
            h = modalCloseXSize,
        )

        val pillW = min(UiLayoutCalculator.ABOUT_TRUST_PILL_W, innerW)
        val pillH = 34f
        val trustPill = RectBounds(
            x = card.x + (card.w - pillW) * 0.5f,
            y = card.y + card.h - 180f,
            w = pillW,
            h = pillH,
        )

        return AboutLayout(
            card = card,
            trustPill = trustPill,
            privacyRect = privacyRect,
            rateRect = rateRect,
            closeRect = closeRect,
            modalCloseX = modalCloseX,
            logoY = card.y + card.h - 72f,
            appNameY = card.y + card.h - 98f,
            versionY = card.y + card.h - 128f,
            taglineY = card.y + card.h - 208f,
            footerY = card.y + card.h - 240f,
        )
    }
}
