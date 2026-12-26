package com.happypuppy.chromacrucible.ui

import com.happypuppy.chromacrucible.platform.SafeAreaInsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UiIconControlsTest {

    private fun overlaps(a: RectBounds, b: RectBounds): Boolean =
        a.x < b.x + b.w - 0.1f && a.x + a.w > b.x + 0.1f &&
            a.y < b.y + b.h - 0.1f && a.y + a.h > b.y + 0.1f

    @Test
    fun registryHasUniqueIdsNonEmptyDescriptionsAndMeetsTouchFloor() {
        val frames = listOf(
            UiLayoutCalculator.computeFrame(
                1200f, 540f, 600f, 270f,
                SafeAreaInsets(96f, 24f, 48f, 48f), 2400f, 1080f, 2.625f,
            ),
            UiLayoutCalculator.computeFrame(
                960f, 720f, 480f, 360f,
                SafeAreaInsets(0f, 24f, 0f, 20f), 1024f, 768f, 1.0f,
            ),
            UiLayoutCalculator.computeFrame(
                960f, 540f, 480f, 270f,
                SafeAreaInsets(0f, 0f, 0f, 0f), 960f, 540f, 1.0f,
            ),
        )

        for (frame in frames) {
            val geo = UiLayoutCalculator.computeGameplayControls(frame, leftHandedHud = false, autoFireEnabled = true)
            val controls = CrucibleUiControls.controlsFor(frame, geo)
            assertTrue(controls.isNotEmpty())
            assertEquals("Duplicate icon control IDs", controls.size, controls.map { it.id }.toSet().size)

            for (ctrl in controls) {
                assertTrue("${ctrl.id} must have contentDescription", ctrl.contentDescription.isNotBlank())
                assertTrue("${ctrl.id} w=${ctrl.rect.w} < 48", ctrl.rect.w >= CrucibleUiControls.MIN_TOUCH_SIZE)
                assertTrue("${ctrl.id} h=${ctrl.rect.h} < 48", ctrl.rect.h >= CrucibleUiControls.MIN_TOUCH_SIZE)
            }

            val byScreen = controls.groupBy { it.screen }
            for ((screen, items) in byScreen) {
                for (i in items.indices) {
                    for (j in i + 1 until items.size) {
                        assertFalse(
                            "$screen: ${items[i].id} overlaps ${items[j].id}",
                            overlaps(items[i].rect, items[j].rect),
                        )
                    }
                }
            }

            val settings = ModalLayoutCalculator.settings(frame)
            val setTitleGap = settings.modalCloseX.x - (settings.card.x + settings.card.w * 0.5f + 72f)
            assertTrue("Settings close X clears centered title: gap=$setTitleGap", setTitleGap >= 16f)

            val about = ModalLayoutCalculator.about(frame)
            val aboutGap = about.modalCloseX.x - (about.card.x + about.card.w * 0.5f + 28f)
            assertTrue("About close X clears centered logo: gap=$aboutGap", aboutGap >= 16f)

            val setup = ModalLayoutCalculator.playSetup(frame)
            val setupGap = setup.modalCloseX.x - (setup.card.x + setup.card.w * 0.5f + 90f)
            assertTrue("PlaySetup close X clears centered title: gap=$setupGap", setupGap >= 16f)

            val highScores = ModalLayoutCalculator.highScores(frame)
            val hsGap = highScores.modalCloseX.x - (highScores.card.x + highScores.card.w * 0.5f + 90f)
            assertTrue("HighScores close X clears centered title: gap=$hsGap", hsGap >= 16f)

            // Verify Tier 1 icon-only utility buttons exist on key screens
            val iconOnlyIds = controls.filter { it.tier == CrucibleControlTier.ICON_ONLY }.map { it.id }.toSet()
            for (expected in listOf(
                "hud_pause",
                "title_high_scores",
                "title_settings",
                "title_about",
                "setup_close_x",
                "pause_restart",
                "pause_settings",
                "pause_menu",
                "end_menu",
                "high_scores_close_x",
                "settings_close_x",
                "about_close_x",
            )) {
                assertTrue("Expected Tier 1 icon-only control '$expected'", expected in iconOnlyIds)
            }
        }
    }

    @Test
    fun crucibleUiControlsStaysPureKotlin() {
        val file = listOf(
            File("src/main/kotlin/com/happypuppy/chromacrucible/ui/CrucibleUiControls.kt"),
            File("core/src/main/kotlin/com/happypuppy/chromacrucible/ui/CrucibleUiControls.kt"),
        ).firstOrNull { it.exists() } ?: error("CrucibleUiControls.kt not found")
        val text = file.readText()
        assertFalse(text.contains("import android."))
        assertFalse(text.contains("import androidx."))
        assertFalse(text.contains("import com.badlogic.gdx."))
    }
}
