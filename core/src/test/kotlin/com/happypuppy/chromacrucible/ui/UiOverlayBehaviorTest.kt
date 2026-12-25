package com.happypuppy.chromacrucible.ui

import com.happypuppy.chromacrucible.platform.SafeAreaInsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiOverlayBehaviorTest {

    private fun pixel10Frame(): UiViewportFrame = UiLayoutCalculator.computeFrame(
        uiWorldW = 1200f,
        uiWorldH = 540f,
        cameraPosX = 600f,
        cameraPosY = 270f,
        safePx = SafeAreaInsets(left = 96f, top = 24f, right = 48f, bottom = 48f),
        screenW = 2400f,
        screenH = 1080f,
        gdxUnitsPerDp = 2.625f,
    )

    @Test
    fun modalHitTargetIsolationBlocksUnderlyingTitleAndHudTargets() {
        val frame = pixel10Frame()
        val geo = UiLayoutCalculator.computeGameplayControls(frame, leftHandedHud = false, autoFireEnabled = true)
        val title = ModalLayoutCalculator.title(frame, hasResume = true)
        val pauseRect = geo.pauseButton

        // Verify pure route isolation predicates
        assertFalse(shouldResetTargetsForModal(ScreenRoute.SPLASH))
        assertFalse(shouldResetTargetsForModal(ScreenRoute.TITLE))
        assertFalse(shouldResetTargetsForModal(ScreenRoute.PLAYING))
        assertTrue(shouldRegisterHudPauseTarget(ScreenRoute.PLAYING))
        assertFalse(shouldRegisterHudPauseTarget(ScreenRoute.TITLE))

        val modalRoutes = listOf(
            ScreenRoute.PLAY_SETUP,
            ScreenRoute.PAUSED,
            ScreenRoute.SETTINGS,
            ScreenRoute.SANCTUARY_LAB,
            ScreenRoute.GAME_OVER,
            ScreenRoute.LEVEL_COMPLETE,
            ScreenRoute.CAMPAIGN_VICTORY,
            ScreenRoute.HIGH_SCORES,
            ScreenRoute.ABOUT,
            ScreenRoute.CONFIRM_RESTART,
            ScreenRoute.CONFIRM_MAIN_MENU,
            ScreenRoute.CONFIRM_RESET_SCORES,
        )

        val targets = UiHitTargetList<UiAction>(28)
        for (route in modalRoutes) {
            assertTrue("Modal $route must reset underlying hit targets", shouldResetTargetsForModal(route))
            assertFalse("Modal $route must not register HUD pause target", shouldRegisterHudPauseTarget(route))

            // Simulate underlying Title + HUD backdrop registration
            targets.clear()
            targets.add(title.resumeRect!!, UiAction.ResumeCampaign)
            targets.add(title.playRect, UiAction.OpenSetup(timeAttack = false))
            targets.add(title.timeAttackRect, UiAction.OpenSetup(timeAttack = true))
            targets.add(title.highScoresRect, UiAction.OpenHighScores)
            targets.add(title.settingsRect, UiAction.OpenSettings)
            targets.add(title.aboutRect, UiAction.OpenAbout)
            if (shouldRegisterHudPauseTarget(route)) {
                targets.add(pauseRect, UiAction.PauseGame)
            }

            // Simulate modal barrier clear right before modal rendering
            if (shouldResetTargetsForModal(route)) {
                targets.clear()
            }

            // Register a single representative modal CTA outside pauseRect and title.settingsRect
            val modalCta = RectBounds(frame.leftX + 12f, frame.bottomY + 12f, 64f, 64f)
            targets.add(modalCta, UiAction.CloseSubModal)

            // Tapping HUD pause button or underlying Title CTAs must NOT fire underlying actions
            assertNull(
                "$route leaked HUD pause button",
                targets.hitTest(pauseRect.x + pauseRect.w * 0.5f, pauseRect.y + pauseRect.h * 0.5f),
            )
            assertNull(
                "$route leaked Title Campaign CTA",
                targets.hitTest(title.playRect.x + title.playRect.w * 0.5f, title.playRect.y + title.playRect.h * 0.5f),
            )
            assertNull(
                "$route leaked Title Settings CTA",
                targets.hitTest(title.settingsRect.x + title.settingsRect.w * 0.5f, title.settingsRect.y + title.settingsRect.h * 0.5f),
            )
            assertNull(
                "$route leaked Title About CTA",
                targets.hitTest(title.aboutRect.x + title.aboutRect.w * 0.5f, title.aboutRect.y + title.aboutRect.h * 0.5f),
            )

            // Tapping modal's own button works
            assertEquals(
                UiAction.CloseSubModal,
                targets.hitTest(modalCta.x + modalCta.w * 0.5f, modalCta.y + modalCta.h * 0.5f),
            )
        }
    }

    @Test
    fun routeNavigatorUnwindsNestedSettingsAboutFromTitleAndPaused() {
        // TITLE -> SETTINGS -> ABOUT -> Back -> SETTINGS -> Back -> TITLE
        val fromTitle = RouteNavigator(ScreenRoute.TITLE)
        fromTitle.openSettings()
        assertEquals(ScreenRoute.SETTINGS, fromTitle.route)
        fromTitle.openAbout()
        assertEquals(ScreenRoute.ABOUT, fromTitle.route)
        assertTrue(fromTitle.aboutOpenedFromSettings)

        assertEquals(BackKeyDecision.CLOSE_SUB_MODAL, fromTitle.backKeyDecision())
        fromTitle.closeSubModal()
        assertEquals(ScreenRoute.SETTINGS, fromTitle.route)
        assertFalse(fromTitle.aboutOpenedFromSettings)

        assertEquals(BackKeyDecision.CLOSE_SUB_MODAL, fromTitle.backKeyDecision())
        fromTitle.closeSubModal()
        assertEquals(ScreenRoute.TITLE, fromTitle.route)
        assertEquals(BackKeyDecision.UNHANDLED, fromTitle.backKeyDecision())

        // PAUSED -> SETTINGS -> ABOUT -> Close -> SETTINGS -> Close -> PAUSED
        val fromPaused = RouteNavigator(ScreenRoute.PAUSED)
        fromPaused.openSettings()
        assertEquals(ScreenRoute.SETTINGS, fromPaused.route)
        fromPaused.openAbout()
        assertEquals(ScreenRoute.ABOUT, fromPaused.route)

        fromPaused.closeSubModal()
        assertEquals(ScreenRoute.SETTINGS, fromPaused.route)
        fromPaused.closeSubModal()
        assertEquals(ScreenRoute.PAUSED, fromPaused.route)
        assertEquals(BackKeyDecision.RESUME_GAME, fromPaused.backKeyDecision())
    }

    @Test
    fun routeNavigatorSanctuaryBackPromptsConfirmAndCancelReturnsToSanctuary() {
        val nav = RouteNavigator(ScreenRoute.SANCTUARY_LAB)

        assertEquals(BackKeyDecision.REQUEST_MAIN_MENU, nav.backKeyDecision())
        nav.requestMainMenu()
        assertEquals(ScreenRoute.CONFIRM_MAIN_MENU, nav.route)
        assertEquals(ScreenRoute.SANCTUARY_LAB, nav.routeBeforeConfirm)

        assertEquals(BackKeyDecision.CANCEL_CONFIRM, nav.backKeyDecision())
        val restored = nav.cancelConfirm()
        assertEquals(ScreenRoute.SANCTUARY_LAB, restored)
        assertEquals(ScreenRoute.SANCTUARY_LAB, nav.route)
    }

    @Test
    fun routeNavigatorConfirmRestartAndResetScoresReturnProperly() {
        val nav = RouteNavigator(ScreenRoute.PAUSED)
        nav.requestRestart()
        assertEquals(ScreenRoute.CONFIRM_RESTART, nav.route)
        assertEquals(BackKeyDecision.CANCEL_CONFIRM, nav.backKeyDecision())
        assertEquals(ScreenRoute.PAUSED, nav.cancelConfirm())

        nav.route = ScreenRoute.TITLE
        nav.openHighScores()
        assertEquals(ScreenRoute.HIGH_SCORES, nav.route)
        nav.route = ScreenRoute.CONFIRM_RESET_SCORES
        assertEquals(BackKeyDecision.RETURN_TO_HIGH_SCORES, nav.backKeyDecision())
        nav.openHighScores()
        assertEquals(ScreenRoute.HIGH_SCORES, nav.route)
        nav.closeSubModal()
        assertEquals(ScreenRoute.TITLE, nav.route)
    }

    @Test
    fun startupSplashEntersCrossRevealPhaseWithSmoothBackdropFade() {
        val splash = StartupSplashController()
        val dt = 1f / 60f
        var sawRevealFrame = false
        var previousRevealBackdrop = 1.01f
        var monotonicDecrease = true

        for (step in 0 until 200) {
            if (!splash.isActive) break
            if (splash.isRevealingUnderlying) {
                sawRevealFrame = true
                assertEquals("Content must be faded out during reveal phase", 0f, splash.contentAlpha, 0.001f)
                val alpha = splash.backdropAlpha
                assertTrue("Backdrop alpha=$alpha must stay in [0, 1]", alpha in 0f..1f)
                if (alpha > previousRevealBackdrop + 0.0001f) {
                    monotonicDecrease = false
                }
                previousRevealBackdrop = alpha
            }
            splash.step(dt, reducedMotion = false)
        }

        assertTrue("Splash must pass through isRevealingUnderlying == true while active", sawRevealFrame)
        assertTrue("Backdrop alpha must decrease smoothly during cross-reveal", monotonicDecrease)
        assertTrue("Backdrop alpha should fade below 0.5 before completion", previousRevealBackdrop < 0.5f)
        assertFalse("Splash must finish cleanly", splash.isActive)
        assertEquals(0f, splash.backdropAlpha, 0.001f)
    }
}
