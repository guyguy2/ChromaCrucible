package com.happypuppy.chromacrucible.ui

import com.happypuppy.chromacrucible.platform.SafeAreaInsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiLayoutAndTouchTargetTest {

    @Test
    fun pixel10UltraWideMaintains48DpTouchTargetsAndSafeInsets() {
        // Pixel 10 landscape ~2400x1080, density ~2.625, with cutout left + gesture bottom
        val screenW = 2400f
        val screenH = 1080f
        val uiW = 1200f
        val uiH = 540f
        val frame = UiLayoutCalculator.computeFrame(
            uiWorldW = uiW,
            uiWorldH = uiH,
            cameraPosX = uiW * 0.5f,
            cameraPosY = uiH * 0.5f,
            safePx = SafeAreaInsets(left = 96f, top = 24f, right = 48f, bottom = 48f),
            screenW = screenW,
            screenH = screenH,
            gdxUnitsPerDp = 2.625f,
        )
        val geo = UiLayoutCalculator.computeGameplayControls(frame, leftHandedHud = false, autoFireEnabled = false)

        // 48dp * 2.625 * 0.5 = 63 world units minimum
        assertTrue("minTouchWorld=${frame.minTouchWorld} must be >= 60u", frame.minTouchWorld >= 60f)
        assertTrue(geo.pauseButton.w >= frame.minTouchWorld)
        assertTrue(geo.pauseButton.h >= frame.minTouchWorld)
        assertTrue(geo.swoopPad.radius * 2f >= frame.minTouchWorld)
        assertTrue(geo.fireOrBlastPad.radius * 2f >= frame.minTouchWorld)
        assertTrue(geo.claimPad.radius * 2f >= frame.minTouchWorld)
        assertNotNull(geo.secondaryBlastPad)
        assertTrue(geo.secondaryBlastPad!!.radius * 2f >= frame.minTouchWorld)

        // Controls stay inside safe content bounds
        assertTrue(geo.hudBar.x >= frame.contentLeft - 0.1f)
        assertTrue(geo.hudBar.x + geo.hudBar.w <= frame.contentRight + 0.1f)
        assertTrue(geo.fireOrBlastPad.cx + geo.fireOrBlastPad.radius <= frame.contentRight + 0.1f)
    }

    @Test
    fun ipadFourByThreeLogicalPointsMaintains48PtTargetsAndSafeClearance() {
        // iPad 4:3 in HdpiMode.Logical -> screen = 1024x768 pts, uiViewport = 960x720, gdxUnitsPerDp = 1.0
        val frame = UiLayoutCalculator.computeFrame(
            uiWorldW = 960f,
            uiWorldH = 720f,
            cameraPosX = 480f,
            cameraPosY = 360f,
            safePx = SafeAreaInsets(left = 0f, top = 24f, right = 0f, bottom = 20f),
            screenW = 1024f,
            screenH = 768f,
            gdxUnitsPerDp = 1.0f,
        )
        val geo = UiLayoutCalculator.computeGameplayControls(frame, leftHandedHud = false, autoFireEnabled = true)

        assertTrue(geo.pauseButton.w >= 48f)
        assertTrue(geo.swoopPad.radius * 2f >= 48f)
        assertTrue(geo.fireOrBlastPad.radius * 2f >= 48f)
        assertTrue(geo.claimPad.radius * 2f >= 48f)
        assertTrue(geo.hudBar.y + geo.hudBar.h <= frame.contentTop + 0.1f)
        assertTrue(geo.stickCenterY - geo.stickBaseRadius >= frame.contentBottom - 0.1f)
    }

    @Test
    fun standardModalCardsClampWithin420x460OnBothPhoneAndIpad() {
        val phoneFrame = UiLayoutCalculator.computeFrame(
            1200f, 540f, 600f, 270f,
            SafeAreaInsets(96f, 24f, 48f, 48f), 2400f, 1080f, 2.625f,
        )
        val phoneCard = UiLayoutCalculator.standardModalCard(phoneFrame)
        assertTrue(phoneCard.w <= 420f)
        assertTrue(phoneCard.h <= 460f)

        val ipadFrame = UiLayoutCalculator.computeFrame(
            960f, 720f, 480f, 360f,
            SafeAreaInsets(0f, 24f, 0f, 20f), 1024f, 768f, 1.0f,
        )
        val ipadCard = UiLayoutCalculator.standardModalCard(ipadFrame)
        assertTrue(ipadCard.w <= 420f)
        assertTrue(ipadCard.h <= 460f)
    }

    @Test
    fun settingsModalCardClampsWithin840x460InsideSafeArea() {
        val phoneFrame = UiLayoutCalculator.computeFrame(
            1200f, 540f, 600f, 270f,
            SafeAreaInsets(96f, 24f, 48f, 48f), 2400f, 1080f, 2.625f,
        )
        val card = UiLayoutCalculator.settingsModalCard(phoneFrame)
        assertTrue(card.w <= 840f)
        assertTrue(card.h <= 460f)
        assertTrue(card.x >= phoneFrame.contentLeft)
        assertTrue(card.x + card.w <= phoneFrame.contentRight)
    }

    @Test
    fun leftHandedHudMirrorsStickAndActionArcWithoutOverlap() {
        val frame = UiLayoutCalculator.computeFrame(
            1200f, 540f, 600f, 270f,
            SafeAreaInsets(60f, 20f, 40f, 30f), 2400f, 1080f, 2.6f,
        )
        val rightHand = UiLayoutCalculator.computeGameplayControls(frame, leftHandedHud = false, autoFireEnabled = true)
        val leftHand = UiLayoutCalculator.computeGameplayControls(frame, leftHandedHud = true, autoFireEnabled = true)

        assertTrue(rightHand.stickCenterX < frame.centerX)
        assertTrue(rightHand.fireOrBlastPad.cx > frame.centerX)
        assertTrue(leftHand.stickCenterX > frame.centerX)
        assertTrue(leftHand.fireOrBlastPad.cx < frame.centerX)
        assertEquals(true, leftHand.leftZoneMinX > frame.centerX)
        assertTrue(leftHand.pauseButton.x < frame.centerX)
    }
}
