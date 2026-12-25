package com.happypuppy.chromacrucible.ui

import kotlin.math.max
import kotlin.math.min

data class TitleLayout(
    val bestPill: RectBounds,
    val resumeRect: RectBounds?,
    val playRect: RectBounds,
    val timeAttackRect: RectBounds,
    val highScoresRect: RectBounds,
    val settingsRect: RectBounds,
    val aboutRect: RectBounds,
    val orbSize: Float,
    val orbY: Float,
    val vesselSize: Float,
    val vesselY: Float,
    val titleY: Float,
    val subtitleY: Float,
)

data class PlaySetupLayout(
    val card: RectBounds,
    val pad: Float,
    val innerW: Float,
    val titleY: Float,
    val campTab: RectBounds,
    val taTab: RectBounds,
    val modernRect: RectBounds,
    val classicRect: RectBounds,
    val realmCells: List<RectBounds>,
    val launchRect: RectBounds,
    val closeRect: RectBounds,
)

data class SanctuaryLayout(
    val card: RectBounds,
    val pad: Float,
    val innerW: Float,
    val titleY: Float,
    val subtitleY: Float,
    val sealRects: List<RectBounds>,
    val skipRect: RectBounds,
)

data class PauseLayout(
    val card: RectBounds,
    val pad: Float,
    val innerW: Float,
    val titleY: Float,
    val rResume: RectBounds,
    val rRestart: RectBounds,
    val rSettings: RectBounds,
    val rMenu: RectBounds,
)

data class ConfirmLayout(
    val card: RectBounds,
    val pad: Float,
    val titleY: Float,
    val bodyY: Float,
    val stayRect: RectBounds,
    val confirmRect: RectBounds,
)

data class EndLayout(
    val card: RectBounds,
    val pad: Float,
    val innerW: Float,
    val titleY: Float,
    val scoreY: Float,
    val detailY: Float,
    val newBestY: Float,
    val againRect: RectBounds,
    val menuRect: RectBounds,
)

data class HighScoresLayout(
    val card: RectBounds,
    val pad: Float,
    val innerW: Float,
    val titleY: Float,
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

    fun title(frame: UiViewportFrame, hasResume: Boolean): TitleLayout {
        val btnW = min(380f, frame.contentWidth - 40f)
        val btnH = max(50f, frame.minTouchWorld)
        val btnGap = if (hasResume && frame.contentHeight < 560f) 6f else 10f
        val bottomMargin = if (hasResume && frame.contentHeight < 560f) 6f else 14f
        val rows = if (hasResume) 4 else 3
        val bx = frame.centerX - btnW * 0.5f
        val halfW = (btnW - 12f) * 0.5f

        val stackBottom = frame.contentBottom + bottomMargin
        val rowStep = btnH + btnGap
        val row4Y = stackBottom
        val row3Y = stackBottom + rowStep
        val row2Y = stackBottom + 2f * rowStep
        val row1Y = stackBottom + 3f * rowStep

        val settingsRect = RectBounds(bx, row4Y, halfW, btnH)
        val aboutRect = RectBounds(bx + halfW + 12f, row4Y, halfW, btnH)
        val timeAttackRect = RectBounds(bx, row3Y, halfW, btnH)
        val highScoresRect = RectBounds(bx + halfW + 12f, row3Y, halfW, btnH)
        val playRect = RectBounds(bx, row2Y, btnW, btnH)
        val resumeRect = if (hasResume) RectBounds(bx, row1Y, btnW, btnH) else null

        val stackTop = stackBottom + rows * btnH + (rows - 1) * btnGap
        val availHeader = frame.contentTop - stackTop

        val pillH: Float
        val pillY: Float
        val subtitleY: Float
        val titleY: Float
        val orbSize: Float
        val vesselSize: Float
        val orbY: Float
        val vesselY: Float
        if (availHeader < 215f) {
            pillH = 28f
            pillY = stackTop + 8f
            subtitleY = pillY + pillH + 16f
            titleY = subtitleY + 28f
            orbSize = 54f
            vesselSize = 48f
            orbY = min(frame.contentTop - orbSize - 4f, titleY + 24f)
            vesselY = orbY + (orbSize - vesselSize) * 0.5f
        } else {
            pillH = 32f
            pillY = max(stackTop + 10f, frame.contentTop - 202f)
            orbSize = 72f
            vesselSize = 64f
            orbY = frame.contentTop - 92f
            vesselY = frame.contentTop - 88f
            titleY = frame.contentTop - 122f
            subtitleY = frame.contentTop - 156f
        }

        val pillW = min(280f, frame.contentWidth - 40f)
        val bestPill = RectBounds(frame.centerX - pillW * 0.5f, pillY, pillW, pillH)

        return TitleLayout(
            bestPill = bestPill,
            resumeRect = resumeRect,
            playRect = playRect,
            timeAttackRect = timeAttackRect,
            highScoresRect = highScoresRect,
            settingsRect = settingsRect,
            aboutRect = aboutRect,
            orbSize = orbSize,
            orbY = orbY,
            vesselSize = vesselSize,
            vesselY = vesselY,
            titleY = titleY,
            subtitleY = subtitleY,
        )
    }

    fun playSetup(frame: UiViewportFrame): PlaySetupLayout {
        val card = UiLayoutCalculator.standardModalCard(frame, desiredW = 420f, desiredH = 456f)
        val pad = 18f
        val innerW = card.w - pad * 2f
        val minTouch = max(48f, frame.minTouchWorld)
        val gap = if (minTouch > 64f) 6f else 8f
        val padBottom = 10f
        val headerReserve = 42f
        val titleY = card.y + card.h - 21f

        val tabW = (innerW - 10f) * 0.5f
        val tabH = minTouch
        val tabY = card.y + card.h - headerReserve - tabH

        val campTab = RectBounds(card.x + pad, tabY, tabW, tabH)
        val taTab = RectBounds(card.x + pad + tabW + 10f, tabY, tabW, tabH)

        val closeH = minTouch
        val closeRect = RectBounds(card.x + pad, card.y + padBottom, innerW, closeH)
        val ctaH = minTouch
        val launchRect = RectBounds(card.x + pad, closeRect.y + closeRect.h + gap, innerW, ctaH)

        val bandBottom = launchRect.y + launchRect.h + gap
        val bandTop = tabY - gap
        val bandCenterY = (bandBottom + bandTop) * 0.5f

        val presetH = max(68f, minTouch)
        val presetTotalH = presetH * 2f + gap
        val modernY = bandCenterY + presetTotalH * 0.5f - presetH
        val classicY = modernY - gap - presetH
        val modernRect = RectBounds(card.x + pad, modernY, innerW, presetH)
        val classicRect = RectBounds(card.x + pad, classicY, innerW, presetH)

        val cols = 4
        val cellGap = 8f
        val cellW = (innerW - cellGap * (cols - 1)) / cols
        val cellH = max(56f, minTouch)
        val cellsTotalH = cellH * 2f + gap
        val row1Y = bandCenterY + cellsTotalH * 0.5f - cellH
        val row2Y = row1Y - gap - cellH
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
            titleY = titleY,
            campTab = campTab,
            taTab = taTab,
            modernRect = modernRect,
            classicRect = classicRect,
            realmCells = cells,
            launchRect = launchRect,
            closeRect = closeRect,
        )
    }

    fun sanctuary(frame: UiViewportFrame, sealCount: Int): SanctuaryLayout {
        val card = UiLayoutCalculator.standardModalCard(frame, desiredW = 420f, desiredH = 456f)
        val pad = 18f
        val innerW = card.w - pad * 2f
        val skipH = max(48f, frame.minTouchWorld)
        val rowH = max(68f, frame.minTouchWorld)
        val skipRect = RectBounds(card.x + pad, card.y + 12f, innerW, skipH)

        val bandBottom = skipRect.y + skipRect.h + 10f
        val bandTop = card.y + card.h - 72f
        val count = sealCount.coerceAtLeast(0)
        val sealGap = if (count > 1) {
            min(10f, max(4f, (bandTop - bandBottom - count * rowH) / (count - 1)))
        } else {
            0f
        }
        val totalH = if (count > 0) count * rowH + (count - 1) * sealGap else 0f
        val topSealTop = bandBottom + (bandTop - bandBottom + totalH) * 0.5f
        val sealRects = List(count) { idx ->
            RectBounds(
                x = card.x + pad,
                y = topSealTop - (idx + 1) * rowH - idx * sealGap,
                w = innerW,
                h = rowH,
            )
        }

        return SanctuaryLayout(
            card = card,
            pad = pad,
            innerW = innerW,
            titleY = card.y + card.h - 26f,
            subtitleY = card.y + card.h - 56f,
            sealRects = sealRects,
            skipRect = skipRect,
        )
    }

    fun pause(frame: UiViewportFrame): PauseLayout {
        val card = UiLayoutCalculator.standardModalCard(frame, desiredW = 400f, desiredH = 360f)
        val pad = 22f
        val innerW = card.w - pad * 2f
        val btnH = max(48f, frame.minTouchWorld)
        val gap = 10f
        val bandBottom = card.y + 18f
        val bandTop = card.y + card.h - 58f
        val totalH = 3f * btnH + 2f * gap
        val topRowTop = bandBottom + (bandTop - bandBottom + totalH) * 0.5f

        val rResume = RectBounds(card.x + pad, topRowTop - btnH, innerW, btnH)
        val rRestart = RectBounds(card.x + pad, rResume.y - btnH - gap, innerW, btnH)
        val halfW = (innerW - 10f) * 0.5f
        val rSettings = RectBounds(card.x + pad, rRestart.y - btnH - gap, halfW, btnH)
        val rMenu = RectBounds(rSettings.x + halfW + 10f, rSettings.y, halfW, btnH)

        return PauseLayout(
            card = card,
            pad = pad,
            innerW = innerW,
            titleY = card.y + card.h - 32f,
            rResume = rResume,
            rRestart = rRestart,
            rSettings = rSettings,
            rMenu = rMenu,
        )
    }

    fun confirm(frame: UiViewportFrame): ConfirmLayout {
        val card = UiLayoutCalculator.confirmModalCard(frame)
        val pad = 20f
        val btnW = (card.w - pad * 2f - 12f) * 0.5f
        val btnH = max(48f, frame.minTouchWorld)
        val stayRect = RectBounds(card.x + pad, card.y + 20f, btnW, btnH)
        val confirmRect = RectBounds(stayRect.x + btnW + 12f, card.y + 20f, btnW, btnH)

        return ConfirmLayout(
            card = card,
            pad = pad,
            titleY = card.y + card.h - 38f,
            bodyY = card.y + card.h - 94f,
            stayRect = stayRect,
            confirmRect = confirmRect,
        )
    }

    fun end(frame: UiViewportFrame): EndLayout {
        val card = UiLayoutCalculator.endModalCard(frame)
        val pad = 22f
        val innerW = card.w - pad * 2f
        val btnH = max(48f, frame.minTouchWorld)
        val menuRect = RectBounds(card.x + pad, card.y + 16f, innerW, btnH)
        val againRect = RectBounds(card.x + pad, menuRect.y + btnH + 10f, innerW, btnH)

        return EndLayout(
            card = card,
            pad = pad,
            innerW = innerW,
            titleY = card.y + card.h - 36f,
            scoreY = card.y + card.h - 86f,
            detailY = card.y + card.h - 126f,
            newBestY = card.y + card.h - 162f,
            againRect = againRect,
            menuRect = menuRect,
        )
    }

    fun highScores(frame: UiViewportFrame): HighScoresLayout {
        val card = UiLayoutCalculator.standardModalCard(frame, desiredW = 420f, desiredH = 456f)
        val pad = 16f
        val innerW = card.w - pad * 2f
        val minTouch = max(48f, frame.minTouchWorld)
        val headerReserve = 42f
        val titleY = card.y + card.h - 21f

        val tabW = (innerW - 12f) / 3f
        val tabH = minTouch
        val tabY = card.y + card.h - headerReserve - tabH

        val tMod = RectBounds(card.x + pad, tabY, tabW, tabH)
        val tCls = RectBounds(tMod.x + tabW + 6f, tabY, tabW, tabH)
        val tMed = RectBounds(tCls.x + tabW + 6f, tabY, tabW, tabH)

        val halfBtn = (innerW - 10f) * 0.5f
        val btnH = minTouch
        val resetRect = RectBounds(card.x + pad, card.y + 10f, halfBtn, btnH)
        val closeRect = RectBounds(resetRect.x + halfBtn + 10f, card.y + 10f, halfBtn, btnH)

        val medalStartY = tabY - 22f
        val medalRowStep = min(28f, (medalStartY - (closeRect.y + closeRect.h + 16f)) / 8f)

        return HighScoresLayout(
            card = card,
            pad = pad,
            innerW = innerW,
            titleY = titleY,
            tabModern = tMod,
            tabClassic = tCls,
            tabMedals = tMed,
            resetRect = resetRect,
            closeRect = closeRect,
            listStartY = tabY - 32f,
            medalStartY = medalStartY,
            medalRowStep = medalRowStep,
        )
    }

    fun settings(frame: UiViewportFrame): SettingsLayout {
        val card = UiLayoutCalculator.settingsModalCard(frame)
        val pad = 18f
        val colGap = 16f
        val colW = (card.w - pad * 2f - colGap) * 0.5f
        val leftX = card.x + pad
        val rightX = leftX + colW + colGap
        val minTouch = max(48f, frame.minTouchWorld)

        val modalCloseXSize = minTouch
        val modalCloseX = RectBounds(
            x = card.x + card.w - 8f - modalCloseXSize,
            y = card.y + card.h - 6f - modalCloseXSize,
            w = modalCloseXSize,
            h = modalCloseXSize,
        )
        val titleY = card.y + card.h - 22f
        val headerY = card.y + card.h - 52f

        val closeW = 180f
        val closeH = minTouch
        val closeRect = RectBounds(card.x + card.w - pad - closeW, card.y + 8f, closeW, closeH)

        val row0Top = min(modalCloseX.y - 3f, headerY - 14f)
        val availSpan = row0Top - (closeRect.y + closeRect.h + 6f)
        val rowGap = if (minTouch > 58f) 4f else 7f
        val rowH = min(minTouch, (availSpan - 4f * rowGap) / 5f).coerceAtLeast(48f)
        val topY = row0Top - rowH
        val step = rowH + rowGap

        return SettingsLayout(
            card = card,
            leftX = leftX,
            rightX = rightX,
            titleY = titleY,
            headerY = headerY,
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
        val minTouch = max(48f, frame.minTouchWorld)
        val btnH = minTouch
        val gap = if (minTouch > 64f) 6f else 8f
        val halfW = (innerW - 10f) * 0.5f

        val closeRect = RectBounds(card.x + pad, card.y + 12f, innerW, btnH)
        val privacyRect = RectBounds(card.x + pad, closeRect.y + btnH + gap, halfW, btnH)
        val rateRect = RectBounds(privacyRect.x + halfW + 10f, privacyRect.y, halfW, btnH)
        val modalCloseXSize = minTouch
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
            y = card.y + card.h - 170f,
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
            logoY = card.y + card.h - 68f,
            appNameY = card.y + card.h - 92f,
            versionY = card.y + card.h - 120f,
            taglineY = card.y + card.h - 196f,
            footerY = card.y + card.h - 226f,
        )
    }
}
