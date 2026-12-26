package com.happypuppy.chromacrucible.ui

import com.happypuppy.chromacrucible.platform.SafeAreaInsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max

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
        assertTrue(card.w <= UiLayoutCalculator.SETTINGS_CARD_MAX_W)
        assertTrue(card.h <= UiLayoutCalculator.SETTINGS_CARD_MAX_H)
        assertTrue(card.x >= phoneFrame.contentLeft - 0.1f)
        assertTrue(card.x + card.w <= phoneFrame.contentRight + 0.1f)
        assertTrue(card.y >= phoneFrame.contentBottom - 0.1f)
        assertTrue(card.y + card.h <= phoneFrame.contentTop + 0.1f)

        val ipadFrame = UiLayoutCalculator.computeFrame(
            960f, 720f, 480f, 360f,
            SafeAreaInsets(0f, 24f, 0f, 20f), 1024f, 768f, 1.0f,
        )
        val ipadCard = UiLayoutCalculator.settingsModalCard(ipadFrame)
        assertTrue(ipadCard.w <= UiLayoutCalculator.SETTINGS_CARD_MAX_W)
        assertTrue(ipadCard.h <= UiLayoutCalculator.CARD_MAX_H)
        assertTrue(ipadCard.y >= ipadFrame.contentBottom - 0.1f)
        assertTrue(ipadCard.y + ipadCard.h <= ipadFrame.contentTop + 0.1f)
    }

    @Test
    fun titleFourRowStackWithResumeNeverOverflowsAcrossPhoneAndTabletDensities() {
        val frames = listOf(
            "Pixel_10_2.625x" to UiLayoutCalculator.computeFrame(
                1200f, 540f, 600f, 270f,
                SafeAreaInsets(96f, 24f, 48f, 48f), 2400f, 1080f, 2.625f,
            ),
            "Phone_3.0x" to UiLayoutCalculator.computeFrame(
                1200f, 540f, 600f, 270f,
                SafeAreaInsets(96f, 24f, 48f, 48f), 2400f, 1080f, 3.0f,
            ),
            "Phone_3.5x" to UiLayoutCalculator.computeFrame(
                1200f, 540f, 600f, 270f,
                SafeAreaInsets(112f, 28f, 56f, 56f), 2800f, 1260f, 3.5f,
            ),
            "iPhone_16_Pro_Logical" to UiLayoutCalculator.computeFrame(
                1173.93f, 540f, 586.965f, 270f,
                SafeAreaInsets(59f, 0f, 59f, 21f), 874f, 402f, 1.0f,
            ),
            "iPad_4x3" to UiLayoutCalculator.computeFrame(
                960f, 720f, 480f, 360f,
                SafeAreaInsets(0f, 24f, 0f, 20f), 1024f, 768f, 1.0f,
            ),
        )

        for ((name, frame) in frames) {
            val t = ModalLayoutCalculator.title(frame, hasResume = true)
            val resume = t.resumeRect
            assertNotNull("$name must include resumeRect when hasResume=true", resume)
            resume!!

            val buttons = listOf(
                "resume" to resume,
                "play" to t.playRect,
                "timeAttack" to t.timeAttackRect,
                "highScores" to t.highScoresRect,
                "settings" to t.settingsRect,
                "about" to t.aboutRect,
            )
            for ((btnName, rect) in buttons) {
                assertTrue(
                    "$name $btnName h=${rect.h} < minTouchWorld=${frame.minTouchWorld}",
                    rect.h >= frame.minTouchWorld - 0.05f,
                )
                assertTrue(
                    "$name $btnName w=${rect.w} < minTouchWorld=${frame.minTouchWorld}",
                    rect.w >= frame.minTouchWorld - 0.05f,
                )
            }

            assertTrue(
                "$name timeAttack y=${t.timeAttackRect.y} < contentBottom=${frame.contentBottom}",
                t.timeAttackRect.y >= frame.contentBottom - 0.05f,
            )
            assertTrue(
                "$name top-right settings top=${t.settingsRect.y + t.settingsRect.h} > contentTop=${frame.contentTop}",
                t.settingsRect.y + t.settingsRect.h <= frame.contentTop + 0.05f,
            )
            assertTrue(
                "$name top-right about right=${t.aboutRect.x + t.aboutRect.w} > contentRight=${frame.contentRight}",
                t.aboutRect.x + t.aboutRect.w <= frame.contentRight + 0.05f,
            )
            assertTrue(
                "$name top-right highScores left=${t.highScoresRect.x} overlaps hero emblems (vesselRight=${frame.centerX + 12f + t.vesselSize})",
                t.highScoresRect.x >= frame.centerX + 12f + t.vesselSize + 16f,
            )
            assertTrue(
                "$name row1 resume top=${resume.y + resume.h} > bestPill.y-6=${t.bestPill.y - 6f}",
                resume.y + resume.h <= t.bestPill.y - 6f + 0.05f,
            )
            assertTrue(
                "$name orb top=${t.orbY + t.orbSize} > contentTop=${frame.contentTop}",
                t.orbY + t.orbSize <= frame.contentTop + 0.05f,
            )
            assertRectsNonOverlapping("$name Title", buttons + listOf("bestPill" to t.bestPill))
        }
    }

    @Test
    fun allModalInteractiveControlsMeetPhysical48DpFloorWithoutOverlap() {
        val frames = listOf(
            "Pixel_10" to UiLayoutCalculator.computeFrame(
                1200f, 540f, 600f, 270f,
                SafeAreaInsets(96f, 24f, 48f, 48f), 2400f, 1080f, 2.625f,
            ),
            "iPhone_16_Pro_Logical" to UiLayoutCalculator.computeFrame(
                1173.93f, 540f, 586.965f, 270f,
                SafeAreaInsets(59f, 0f, 59f, 21f), 874f, 402f, 1.0f,
            ),
            "iPad_4x3" to UiLayoutCalculator.computeFrame(
                960f, 720f, 480f, 360f,
                SafeAreaInsets(0f, 24f, 0f, 20f), 1024f, 768f, 1.0f,
            ),
            "Base_960x540" to UiLayoutCalculator.computeFrame(
                960f, 540f, 480f, 270f,
                SafeAreaInsets(0f, 0f, 0f, 0f), 960f, 540f, 1.0f,
            ),
        )

        for ((name, frame) in frames) {
            val floor = max(48f, frame.minTouchWorld)

            // Play Setup
            val setup = ModalLayoutCalculator.playSetup(frame)
            val setupCampaign = listOf(
                "campTab" to setup.campTab,
                "taTab" to setup.taTab,
                "modern" to setup.modernRect,
                "classic" to setup.classicRect,
                "launch" to setup.launchRect,
                "modalCloseX" to setup.modalCloseX,
            )
            assertModalControls("$name PlaySetup Campaign", setup.card, floor, setupCampaign)
            val setupTimeAttack = listOf(
                "campTab" to setup.campTab,
                "taTab" to setup.taTab,
                "sprint" to setup.launchRect,
                "modalCloseX" to setup.modalCloseX,
            ) + setup.realmCells.mapIndexed { idx, r -> "cell$idx" to r }
            assertModalControls("$name PlaySetup TimeAttack", setup.card, floor, setupTimeAttack)

            // Sanctuary Lab
            val sanctuary = ModalLayoutCalculator.sanctuary(frame, sealCount = 3)
            val sanctuaryControls = sanctuary.sealRects.mapIndexed { idx, r -> "seal$idx" to r } +
                listOf("skip" to sanctuary.skipRect)
            assertModalControls("$name Sanctuary", sanctuary.card, floor, sanctuaryControls)

            // Pause
            val pause = ModalLayoutCalculator.pause(frame)
            assertModalControls(
                "$name Pause",
                pause.card,
                floor,
                listOf(
                    "resume" to pause.rResume,
                    "restart" to pause.rRestart,
                    "settings" to pause.rSettings,
                    "menu" to pause.rMenu,
                ),
            )

            // Confirm
            val confirm = ModalLayoutCalculator.confirm(frame)
            assertModalControls(
                "$name Confirm",
                confirm.card,
                floor,
                listOf("stay" to confirm.stayRect, "confirm" to confirm.confirmRect),
            )

            // End
            val end = ModalLayoutCalculator.end(frame)
            assertModalControls(
                "$name End",
                end.card,
                floor,
                listOf("again" to end.againRect, "menu" to end.menuRect),
            )

            // High Scores
            val hs = ModalLayoutCalculator.highScores(frame)
            assertModalControls(
                "$name HighScores",
                hs.card,
                floor,
                listOf(
                    "tabModern" to hs.tabModern,
                    "tabClassic" to hs.tabClassic,
                    "tabMedals" to hs.tabMedals,
                    "reset" to hs.resetRect,
                    "modalCloseX" to hs.modalCloseX,
                ),
            )

            // Settings
            val settings = ModalLayoutCalculator.settings(frame)
            assertModalControls(
                "$name Settings",
                settings.card,
                floor,
                settings.allRowRects.mapIndexed { idx, r -> "row$idx" to r } +
                    listOf("modalCloseX" to settings.modalCloseX),
            )

            // About
            val about = ModalLayoutCalculator.about(frame)
            assertModalControls(
                "$name About",
                about.card,
                floor,
                listOf(
                    "privacy" to about.privacyRect,
                    "rate" to about.rateRect,
                    "modalCloseX" to about.modalCloseX,
                ),
            )
            assertRectsNonOverlapping(
                "$name About trustPill",
                listOf(
                    "trustPill" to about.trustPill,
                    "privacy" to about.privacyRect,
                    "rate" to about.rateRect,
                    "modalCloseX" to about.modalCloseX,
                ),
            )
        }
    }

    private fun assertModalControls(
        label: String,
        card: RectBounds,
        minTouchFloor: Float,
        controls: List<Pair<String, RectBounds>>,
    ) {
        for ((ctrlName, rect) in controls) {
            assertTrue(
                "$label $ctrlName w=${rect.w} < minTouch=$minTouchFloor",
                rect.w >= minTouchFloor - 0.05f,
            )
            assertTrue(
                "$label $ctrlName h=${rect.h} < minTouch=$minTouchFloor",
                rect.h >= minTouchFloor - 0.05f,
            )
            assertTrue("$label $ctrlName left out of card", rect.x >= card.x - 0.1f)
            assertTrue("$label $ctrlName right out of card", rect.x + rect.w <= card.x + card.w + 0.1f)
            assertTrue("$label $ctrlName bottom out of card", rect.y >= card.y - 0.1f)
            assertTrue("$label $ctrlName top out of card", rect.y + rect.h <= card.y + card.h + 0.1f)
        }
        assertRectsNonOverlapping(label, controls)
    }

    private fun assertRectsNonOverlapping(label: String, rects: List<Pair<String, RectBounds>>) {
        for (i in rects.indices) {
            val (nameA, a) = rects[i]
            for (j in i + 1 until rects.size) {
                val (nameB, b) = rects[j]
                val overlapX = a.x < b.x + b.w - 0.1f && a.x + a.w > b.x + 0.1f
                val overlapY = a.y < b.y + b.h - 0.1f && a.y + a.h > b.y + 0.1f
                assertTrue("$label: $nameA ($a) overlaps $nameB ($b)", !(overlapX && overlapY))
            }
        }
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
