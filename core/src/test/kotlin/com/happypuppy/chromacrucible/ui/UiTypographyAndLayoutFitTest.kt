package com.happypuppy.chromacrucible.ui

import com.happypuppy.chromacrucible.platform.SafeAreaInsets
import com.happypuppy.chromacrucible.sim.ParMedal
import com.happypuppy.chromacrucible.sim.RealmCatalog
import com.happypuppy.chromacrucible.sim.SanctuarySeal
import com.happypuppy.chromacrucible.sim.UpgradeSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.min

class UiTypographyAndLayoutFitTest {

    private class BitmapFontMetrics(
        val size: Int,
        private val advances: Map<Int, Int>,
        private val widths: Map<Int, Int>,
        private val xOffsets: Map<Int, Int>,
    ) {
        fun measureWidth(text: String, totalScale: Float): Float {
            var px = 0f
            for (i in text.indices) {
                val id = text[i].code
                val adv = advances[id] ?: 20
                if (i == text.lastIndex) {
                    val lastExtent = (widths[id] ?: adv) + (xOffsets[id] ?: 0)
                    px += maxOf(adv, lastExtent)
                } else {
                    px += adv
                }
            }
            return px * totalScale
        }
    }

    private fun loadArcadeFontMetrics(): BitmapFontMetrics {
        val candidates = listOf(
            File("app/src/main/assets/fonts/arcade_ui.fnt"),
            File("../app/src/main/assets/fonts/arcade_ui.fnt"),
        )
        val fntFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate app/src/main/assets/fonts/arcade_ui.fnt from ${File(".").absolutePath}")

        var size = 0
        val advances = HashMap<Int, Int>()
        val widths = HashMap<Int, Int>()
        val xOffsets = HashMap<Int, Int>()
        val kvRegex = Regex("""(\w+)=(-?\d+)""")

        fntFile.forEachLine { line ->
            if (line.startsWith("info ")) {
                val kv = kvRegex.findAll(line).associate { it.groupValues[1] to it.groupValues[2].toInt() }
                size = kv["size"] ?: size
            } else if (line.startsWith("char id=")) {
                val kv = kvRegex.findAll(line).associate { it.groupValues[1] to it.groupValues[2].toInt() }
                val id = kv["id"] ?: return@forEachLine
                advances[id] = kv["xadvance"] ?: 20
                widths[id] = kv["width"] ?: 20
                xOffsets[id] = kv["xoffset"] ?: 0
            }
        }
        assertEquals("arcade_ui.fnt native size should match CrucibleTypography", CrucibleTypography.ARCADE_FONT_NATIVE_SIZE.toInt(), size)
        assertTrue("arcade_ui.fnt must define ASCII glyphs", advances.size >= 90)
        return BitmapFontMetrics(size, advances, widths, xOffsets)
    }

    private fun testFrames(): List<Pair<String, UiViewportFrame>> = listOf(
        "Pixel_10_2400x1080" to UiLayoutCalculator.computeFrame(
            uiWorldW = 1200f,
            uiWorldH = 540f,
            cameraPosX = 600f,
            cameraPosY = 270f,
            safePx = SafeAreaInsets(left = 96f, top = 24f, right = 48f, bottom = 48f),
            screenW = 2400f,
            screenH = 1080f,
            gdxUnitsPerDp = 2.625f,
        ),
        "iPad_1024x768" to UiLayoutCalculator.computeFrame(
            uiWorldW = 960f,
            uiWorldH = 720f,
            cameraPosX = 480f,
            cameraPosY = 360f,
            safePx = SafeAreaInsets(left = 0f, top = 24f, right = 0f, bottom = 20f),
            screenW = 1024f,
            screenH = 768f,
            gdxUnitsPerDp = 1.0f,
        ),
        "Base_960x540" to UiLayoutCalculator.computeFrame(
            uiWorldW = 960f,
            uiWorldH = 540f,
            cameraPosX = 480f,
            cameraPosY = 270f,
            safePx = SafeAreaInsets(left = 0f, top = 0f, right = 0f, bottom = 0f),
            screenW = 960f,
            screenH = 540f,
            gdxUnitsPerDp = 1.0f,
        ),
    )

    private fun assertRectsDoNotOverlap(label: String, rects: List<Pair<String, RectBounds>>) {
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

    private fun assertFitsInsideCard(label: String, card: RectBounds, rect: RectBounds) {
        assertTrue("$label left out of card: ${rect.x} < ${card.x}", rect.x >= card.x - 0.1f)
        assertTrue("$label right out of card: ${rect.x + rect.w} > ${card.x + card.w}", rect.x + rect.w <= card.x + card.w + 0.1f)
        assertTrue("$label bottom out of card: ${rect.y} < ${card.y}", rect.y >= card.y - 0.1f)
        assertTrue("$label top out of card: ${rect.y + rect.h} > ${card.y + card.h}", rect.y + rect.h <= card.y + card.h + 0.1f)
    }

    private fun assertTouchFloor(label: String, rect: RectBounds, minTouchWorld: Float = 48f) {
        val floor = maxOf(48f, minTouchWorld)
        assertTrue("$label width ${rect.w} < $floor", rect.w >= floor - 0.05f)
        assertTrue("$label height ${rect.h} < $floor", rect.h >= floor - 0.05f)
    }

    @Test
    fun allTypographyTokensStayWithinNoUpscaleCapAndTargetSizingBands() {
        val base = CrucibleTypography.ARCADE_FONT_SCALE_FACTOR
        for ((name, logical) in CrucibleTypography.ALL_LOGICAL_SCALES) {
            val total = CrucibleTypography.totalScale(base, logical)
            assertTrue(
                "$name totalScale=$total exceeds 1.00f upscaling blur limit",
                total <= CrucibleTypography.MAX_TOTAL_SCALE,
            )
            val wu = CrucibleTypography.worldUnits(logical, base)
            val sp = CrucibleTypography.equivalentSp(logical, base)
            assertTrue("$name worldUnits=$wu below 13.5 wu floor", wu >= 13.5f)
            assertTrue("$name eqSp=$sp below 10.3 sp floor", sp >= 10.3f)
        }

        // Modal titles ~24-30 wu (18-23 sp) and About app name ~24-28 wu
        for (token in listOf(CrucibleTypography.MODAL_TITLE, CrucibleTypography.MODAL_TITLE_LARGE)) {
            val wu = CrucibleTypography.worldUnits(token)
            val sp = CrucibleTypography.equivalentSp(token)
            assertTrue("Modal title wu=$wu outside 24..30", wu in 24f..30f)
            assertTrue("Modal title sp=$sp outside 18..23", sp in 18f..23f)
        }
        assertTrue(
            "About app name wu outside 24..28",
            CrucibleTypography.worldUnits(CrucibleTypography.MODAL_TITLE) in 24f..28f,
        )

        // Primary CTAs ~20-23 wu (15-17.5 sp)
        val ctaWu = CrucibleTypography.worldUnits(CrucibleTypography.CTA_PRIMARY)
        val ctaSp = CrucibleTypography.equivalentSp(CrucibleTypography.CTA_PRIMARY)
        assertTrue("Primary CTA wu=$ctaWu outside 20..23", ctaWu in 20f..23f)
        assertTrue("Primary CTA sp=$ctaSp outside 15..17.5", ctaSp in 15f..17.5f)

        // Settings/menu rows & buttons ~18.5-21 wu (14-16 sp)
        for (token in listOf(CrucibleTypography.CTA_SECONDARY, CrucibleTypography.ROW_LABEL, CrucibleTypography.TAB_LABEL)) {
            val wu = CrucibleTypography.worldUnits(token)
            val sp = CrucibleTypography.equivalentSp(token)
            assertTrue("Row/menu button wu=$wu outside 18.5..21", wu in 18.49f..21f)
            assertTrue("Row/menu button sp=$sp outside 14..16", sp in 14f..16f)
        }

        // Subtitles / headers / About pills / medals ~15-17 wu (11.5-13 sp)
        for (token in listOf(CrucibleTypography.SUBTITLE, CrucibleTypography.MEDAL_ROW)) {
            val wu = CrucibleTypography.worldUnits(token)
            val sp = CrucibleTypography.equivalentSp(token)
            assertTrue("Subtitle/medal wu=$wu outside 15..17", wu in 15f..17f)
            assertTrue("Subtitle/medal sp=$sp outside 11.5..13", sp in 11.5f..13f)
        }
    }

    @Test
    fun allModalControlsAndTabsMeet48UnitTouchFloorAndStayNonOverlapping() {
        for ((name, frame) in testFrames()) {
            // Play Setup
            val setup = ModalLayoutCalculator.playSetup(frame)
            assertTouchFloor("$name PlaySetup.campTab", setup.campTab, frame.minTouchWorld)
            assertTouchFloor("$name PlaySetup.taTab", setup.taTab, frame.minTouchWorld)
            assertTouchFloor("$name PlaySetup.modernRect", setup.modernRect, frame.minTouchWorld)
            assertTouchFloor("$name PlaySetup.classicRect", setup.classicRect, frame.minTouchWorld)
            assertTouchFloor("$name PlaySetup.launchRect", setup.launchRect, frame.minTouchWorld)
            assertTouchFloor("$name PlaySetup.closeRect", setup.closeRect, frame.minTouchWorld)
            setup.realmCells.forEachIndexed { idx, cell ->
                assertTouchFloor("$name PlaySetup.realmCell[$idx]", cell, frame.minTouchWorld)
                assertFitsInsideCard("$name PlaySetup.realmCell[$idx]", setup.card, cell)
            }
            assertRectsDoNotOverlap(
                "$name PlaySetup Campaign",
                listOf(
                    "campTab" to setup.campTab,
                    "taTab" to setup.taTab,
                    "modern" to setup.modernRect,
                    "classic" to setup.classicRect,
                    "launch" to setup.launchRect,
                    "close" to setup.closeRect,
                ),
            )
            assertRectsDoNotOverlap(
                "$name PlaySetup TimeAttack",
                listOf(
                    "campTab" to setup.campTab,
                    "taTab" to setup.taTab,
                    "sprint" to setup.launchRect,
                    "close" to setup.closeRect,
                ) + setup.realmCells.mapIndexed { idx, r -> "cell$idx" to r },
            )

            // Sanctuary Lab
            val sanctuary = ModalLayoutCalculator.sanctuary(frame, sealCount = 3)
            sanctuary.sealRects.forEachIndexed { idx, r ->
                assertTouchFloor("$name Sanctuary.seal[$idx]", r, frame.minTouchWorld)
                assertFitsInsideCard("$name Sanctuary.seal[$idx]", sanctuary.card, r)
            }
            assertTouchFloor("$name Sanctuary.skipRect", sanctuary.skipRect, frame.minTouchWorld)
            assertFitsInsideCard("$name Sanctuary.skipRect", sanctuary.card, sanctuary.skipRect)
            assertRectsDoNotOverlap(
                "$name Sanctuary",
                sanctuary.sealRects.mapIndexed { idx, r -> "seal$idx" to r } + listOf("skip" to sanctuary.skipRect),
            )

            // Pause
            val pause = ModalLayoutCalculator.pause(frame)
            for ((btnName, rect) in listOf(
                "resume" to pause.rResume,
                "restart" to pause.rRestart,
                "settings" to pause.rSettings,
                "menu" to pause.rMenu,
            )) {
                assertTouchFloor("$name Pause.$btnName", rect, frame.minTouchWorld)
                assertFitsInsideCard("$name Pause.$btnName", pause.card, rect)
            }
            assertRectsDoNotOverlap(
                "$name Pause",
                listOf(
                    "resume" to pause.rResume,
                    "restart" to pause.rRestart,
                    "settings" to pause.rSettings,
                    "menu" to pause.rMenu,
                ),
            )

            // Confirm
            val confirm = ModalLayoutCalculator.confirm(frame)
            assertTouchFloor("$name Confirm.stay", confirm.stayRect, frame.minTouchWorld)
            assertTouchFloor("$name Confirm.confirm", confirm.confirmRect, frame.minTouchWorld)
            assertFitsInsideCard("$name Confirm.stay", confirm.card, confirm.stayRect)
            assertFitsInsideCard("$name Confirm.confirm", confirm.card, confirm.confirmRect)
            assertRectsDoNotOverlap("$name Confirm", listOf("stay" to confirm.stayRect, "confirm" to confirm.confirmRect))

            // End
            val end = ModalLayoutCalculator.end(frame)
            assertTouchFloor("$name End.again", end.againRect, frame.minTouchWorld)
            assertTouchFloor("$name End.menu", end.menuRect, frame.minTouchWorld)
            assertFitsInsideCard("$name End.again", end.card, end.againRect)
            assertFitsInsideCard("$name End.menu", end.card, end.menuRect)
            assertRectsDoNotOverlap("$name End", listOf("again" to end.againRect, "menu" to end.menuRect))

            // High Scores
            val hs = ModalLayoutCalculator.highScores(frame)
            assertTouchFloor("$name HighScores.tabModern", hs.tabModern, frame.minTouchWorld)
            assertTouchFloor("$name HighScores.tabClassic", hs.tabClassic, frame.minTouchWorld)
            assertTouchFloor("$name HighScores.tabMedals", hs.tabMedals, frame.minTouchWorld)
            assertTouchFloor("$name HighScores.resetRect", hs.resetRect, frame.minTouchWorld)
            assertTouchFloor("$name HighScores.closeRect", hs.closeRect, frame.minTouchWorld)
            assertRectsDoNotOverlap(
                "$name HighScores",
                listOf(
                    "tabModern" to hs.tabModern,
                    "tabClassic" to hs.tabClassic,
                    "tabMedals" to hs.tabMedals,
                    "reset" to hs.resetRect,
                    "close" to hs.closeRect,
                ),
            )
            // All 9 medal rows stay strictly above bottom buttons
            val lastMedalRowBottom = hs.medalStartY - 8f * hs.medalRowStep - CrucibleTypography.worldUnits(CrucibleTypography.MEDAL_ROW) * 0.5f
            assertTrue(
                "$name HighScores last medal row ($lastMedalRowBottom) collides with bottom buttons (${hs.closeRect.y + hs.closeRect.h})",
                lastMedalRowBottom > hs.closeRect.y + hs.closeRect.h + 4f,
            )

            // Settings
            val settings = ModalLayoutCalculator.settings(frame)
            settings.allRowRects.forEachIndexed { idx, r ->
                assertTouchFloor("$name Settings.row[$idx]", r, frame.minTouchWorld)
                assertFitsInsideCard("$name Settings.row[$idx]", settings.card, r)
            }
            assertTouchFloor("$name Settings.closeRect", settings.closeRect, frame.minTouchWorld)
            assertFitsInsideCard("$name Settings.closeRect", settings.card, settings.closeRect)
            assertTouchFloor("$name Settings.modalCloseX", settings.modalCloseX, frame.minTouchWorld)
            assertFitsInsideCard("$name Settings.modalCloseX", settings.card, settings.modalCloseX)
            val titleBot = settings.titleY - CrucibleTypography.worldUnits(CrucibleTypography.MODAL_TITLE) * 0.5f
            val headerTop = settings.headerY + CrucibleTypography.worldUnits(CrucibleTypography.SUBTITLE) * 0.5f
            assertTrue(
                "$name Settings title bottom ($titleBot) must clear section header top ($headerTop)",
                titleBot >= headerTop + 6f,
            )
            assertRectsDoNotOverlap(
                "$name Settings",
                settings.allRowRects.mapIndexed { idx, r -> "row$idx" to r } +
                    listOf("close" to settings.closeRect, "modalCloseX" to settings.modalCloseX),
            )

            // About
            val about = ModalLayoutCalculator.about(frame)
            assertEquals("$name About card width", 500f, about.card.w, 0.1f)
            assertEquals("$name About trust pill width", 400f, about.trustPill.w, 0.1f)
            assertTouchFloor("$name About.privacyRect", about.privacyRect, frame.minTouchWorld)
            assertTouchFloor("$name About.rateRect", about.rateRect, frame.minTouchWorld)
            assertTouchFloor("$name About.closeRect", about.closeRect, frame.minTouchWorld)
            assertTouchFloor("$name About.modalCloseX", about.modalCloseX, frame.minTouchWorld)
            assertFitsInsideCard("$name About.trustPill", about.card, about.trustPill)
            assertFitsInsideCard("$name About.privacyRect", about.card, about.privacyRect)
            assertFitsInsideCard("$name About.rateRect", about.card, about.rateRect)
            assertFitsInsideCard("$name About.closeRect", about.card, about.closeRect)
            assertFitsInsideCard("$name About.modalCloseX", about.card, about.modalCloseX)
            assertRectsDoNotOverlap(
                "$name About",
                listOf(
                    "trustPill" to about.trustPill,
                    "privacy" to about.privacyRect,
                    "rate" to about.rateRect,
                    "close" to about.closeRect,
                    "modalCloseX" to about.modalCloseX,
                ),
            )
            val footerBottom = about.footerY - CrucibleTypography.worldUnits(CrucibleTypography.ROW_LABEL) * 0.5f
            assertTrue(
                "$name About footer ($footerBottom) collides with action buttons (${about.privacyRect.y + about.privacyRect.h})",
                footerBottom > about.privacyRect.y + about.privacyRect.h + 8f,
            )
        }
    }

    @Test
    fun allEnlargedStringsFitInsideContainersWithArcadeFontMetrics() {
        val metrics = loadArcadeFontMetrics()
        val base = CrucibleTypography.ARCADE_FONT_SCALE_FACTOR

        fun assertFits(ctx: String, text: String, logicalScale: Float, availWidth: Float) {
            val tot = CrucibleTypography.totalScale(base, logicalScale)
            val w = metrics.measureWidth(text, tot)
            assertTrue(
                "$ctx: '$text' measured ${"%.1f".format(w)}u exceeds available ${"%.1f".format(availWidth)}u (tot=${"%.3f".format(tot)})",
                w <= availWidth,
            )
        }

        for ((name, frame) in testFrames()) {
            // Title screen
            val titleBtnW = min(380f, frame.contentWidth - 40f)
            val titleHalfW = (titleBtnW - 12f) * 0.5f
            assertFits("$name Title Hero", "CHROMA CRUCIBLE", CrucibleTypography.HERO_TITLE, frame.contentWidth - 20f)
            assertFits("$name Title Sub", "16-BIT ALCHEMICAL ARCADE", CrucibleTypography.SUBTITLE, frame.contentWidth - 20f)
            assertFits("$name Title Best Pill", "BEST SCORE: 999999", CrucibleTypography.SUBTITLE, 280f - 16f)
            assertFits("$name Title Resume", "RESUME REALM 8 (999999)", CrucibleTypography.CTA_SECONDARY, titleBtnW - 16f)
            assertFits("$name Title Campaign", "CAMPAIGN", CrucibleTypography.CTA_PRIMARY, titleBtnW - 16f)
            for (lbl in listOf("TIME ATTACK")) {
                assertFits("$name Title HalfBtn", lbl, CrucibleTypography.CTA_SECONDARY, titleHalfW - 12f)
            }
            for (lbl in listOf("HIGH SCORES", "SETTINGS", "ABOUT")) {
                assertFits("$name Title IconHalfBtn", lbl, CrucibleTypography.CTA_SECONDARY, titleHalfW - 34f)
            }

            // HUD upgrade slots & bar clearance (both right-handed and left-handed)
            for (leftHanded in listOf(false, true)) {
                val geo = UiLayoutCalculator.computeGameplayControls(frame, leftHandedHud = leftHanded, autoFireEnabled = false)
                val bar = geo.hudBar
                val pauseRect = geo.pauseButton
                val clusterLeft = if (leftHanded) pauseRect.x + pauseRect.w + 12f else bar.x + 12f
                val rightEdge = if (leftHanded) bar.x + bar.w - 14f else pauseRect.x - 12f
                val slotsX = UiLayoutCalculator.computeHudUpgradeBarOriginX(frame, geo, leftHanded)
                val totalSlotsW = UiLayoutCalculator.HUD_UPGRADE_SLOT_W * UiLayoutCalculator.HUD_UPGRADE_SLOT_COUNT +
                    UiLayoutCalculator.HUD_UPGRADE_SLOT_GAP * (UiLayoutCalculator.HUD_UPGRADE_SLOT_COUNT - 1)
                assertTrue(
                    "$name HUD(lh=$leftHanded) slots overlap left RGB bars ($slotsX <= ${clusterLeft + 168f})",
                    slotsX >= clusterLeft + 172f,
                )
                val scoreW = metrics.measureWidth("999999", CrucibleTypography.totalScale(base, CrucibleTypography.HUD_SCORE))
                val subW = metrics.measureWidth("R8 MIDDLE", CrucibleTypography.totalScale(base, CrucibleTypography.HUD_SMALL))
                val rightClusterLeft = rightEdge - maxOf(scoreW, subW)
                assertTrue(
                    "$name HUD(lh=$leftHanded) slots overlap right score cluster (${slotsX + totalSlotsW} >= $rightClusterLeft)",
                    slotsX + totalSlotsW <= rightClusterLeft - 8f,
                )

                for (slot in UpgradeSlot.entries.filter { it != UpgradeSlot.NONE }) {
                    assertFits("$name HUD Slot", slot.shortLabel, CrucibleTypography.HUD_SLOT, UiLayoutCalculator.HUD_UPGRADE_SLOT_W - 4f)
                    assertFits("$name Claim Pad", slot.shortLabel, CrucibleTypography.HUD_CONTROL_COMPACT, geo.claimPad.radius * 2f - 10f)
                }
                assertFits("$name Swoop Pad", "SWOOP", CrucibleTypography.HUD_CONTROL, geo.swoopPad.radius * 2f - 12f)
                assertFits("$name Fire Pad", "FIRE", CrucibleTypography.HUD_CONTROL, geo.fireOrBlastPad.radius * 2f - 12f)
                assertFits("$name Blast Primary Pad", "BLAST 3", CrucibleTypography.HUD_CONTROL_MEDIUM, geo.fireOrBlastPad.radius * 2f - 12f)
                assertFits("$name Blast Secondary Pad", "BLAST 3", CrucibleTypography.HUD_CONTROL_COMPACT, geo.secondaryBlastPad!!.radius * 2f - 10f)
            }

            // Play Setup
            val setup = ModalLayoutCalculator.playSetup(frame)
            assertFits("$name Setup Title", "SELECT MODE", CrucibleTypography.MODAL_TITLE, setup.innerW)
            assertFits("$name Setup Tab Camp", "CAMPAIGN", CrucibleTypography.TAB_LABEL, setup.campTab.w - 12f)
            assertFits("$name Setup Tab TA", "TIME ATTACK", CrucibleTypography.TAB_LABEL, setup.taTab.w - 12f)
            assertFits("$name Setup Modern Title", "MODERN TOUCH (1.0x)", CrucibleTypography.ROW_LABEL, setup.modernRect.w - 24f)
            assertFits("$name Setup Modern Desc", "3 Integrity, Tier-1 Tincta, Auto-Fire", CrucibleTypography.SUBTITLE, setup.modernRect.w - 24f)
            assertFits("$name Setup Classic Title", "CLASSIC BOUNCE (1.5x)", CrucibleTypography.ROW_LABEL, setup.classicRect.w - 24f)
            assertFits("$name Setup Classic Desc", "1-Hit Bounce, Unlock Tincta, 1.5x Score", CrucibleTypography.SUBTITLE, setup.classicRect.w - 24f)
            assertFits("$name Setup Launch", "LAUNCH CAMPAIGN", CrucibleTypography.CTA_PRIMARY, setup.launchRect.w - 16f)
            assertFits("$name Setup Sprint", "3-REALM ALCHEMIST SPRINT", CrucibleTypography.CTA_SECONDARY, setup.launchRect.w - 16f)
            for (lbl in listOf("R8", "LOCK")) {
                assertFits("$name Setup Cell", lbl, CrucibleTypography.TAB_LABEL, setup.realmCells[0].w - 8f)
            }
            for (medal in ParMedal.entries.filter { it != ParMedal.NONE }) {
                assertFits("$name Setup Cell Medal", medal.label, CrucibleTypography.MEDAL_ROW, setup.realmCells[0].w - 8f)
            }

            // Sanctuary Lab
            val sanct = ModalLayoutCalculator.sanctuary(frame, sealCount = 3)
            val sanctInnerW = sanct.innerW
            assertFits("$name Sanctuary Title", "SANCTUARY LAB", CrucibleTypography.MODAL_TITLE, sanctInnerW)
            assertFits("$name Sanctuary Sub", "Bind 1 Permanent Seal for Run", CrucibleTypography.SUBTITLE, sanctInnerW)
            for (seal in SanctuarySeal.entries) {
                assertFits("$name Seal Title", seal.title, CrucibleTypography.ROW_LABEL, sanctInnerW - 24f)
                assertFits("$name Seal Summary", seal.summary, CrucibleTypography.SUBTITLE, sanctInnerW - 24f)
            }

            // Confirm Modal
            val confirm = ModalLayoutCalculator.confirm(frame)
            val confirmInnerW = confirm.card.w - confirm.pad * 2f
            val confirmBtnW = confirm.stayRect.w
            for (title in listOf("RESTART RUN?", "LEAVE TO MENU?", "RESET ALL SCORES?")) {
                assertFits("$name Confirm Title", title, CrucibleTypography.MODAL_TITLE, confirmInnerW)
            }
            for (body in listOf(
                "Current realm progress will be reset.",
                "Campaign progress is auto-saved between realms.",
                "Current Time-Attack run will end.",
                "Clears Modern, Classic & Time-Attack records.",
            )) {
                assertFits("$name Confirm Body", body, CrucibleTypography.SUBTITLE, confirmInnerW)
            }
            for (btn in listOf("STAY", "CANCEL", "RESTART", "MAIN MENU", "RESET")) {
                assertFits("$name Confirm Btn", btn, CrucibleTypography.CTA_SECONDARY, confirmBtnW - 12f)
            }

            // End Modal
            val end = ModalLayoutCalculator.end(frame)
            val endInnerW = end.innerW
            for (title in listOf("AETHERIS RESTORED!", "TIME ATTACK COMPLETE", "ORB SHATTERED")) {
                assertFits("$name End Title", title, CrucibleTypography.MODAL_TITLE, endInnerW)
            }
            assertFits("$name End Detail TA", "TIME: 123.45s  MEDAL: BRONZE", CrucibleTypography.SUBTITLE, endInnerW)
            assertFits("$name End Detail Camp", "REALM 8/8  CRUCIBLE MIX: 100%", CrucibleTypography.SUBTITLE, endInnerW)

            // High Scores
            val hs = ModalLayoutCalculator.highScores(frame)
            assertFits("$name HS Title", "HIGH SCORES HALL", CrucibleTypography.MODAL_TITLE, hs.innerW)
            assertFits("$name HS Tab Modern", "MODERN", CrucibleTypography.TAB_LABEL, hs.tabModern.w - 8f)
            assertFits("$name HS Tab Classic", "CLASSIC", CrucibleTypography.TAB_LABEL, hs.tabClassic.w - 8f)
            assertFits("$name HS Tab Medals", "MEDALS", CrucibleTypography.TAB_LABEL, hs.tabMedals.w - 8f)
            assertFits("$name HS Reset", "RESET SCORES", CrucibleTypography.TAB_LABEL, hs.resetRect.w - 12f)
            assertFits("$name HS Done", "DONE", CrucibleTypography.CTA_PRIMARY, hs.closeRect.w - 12f)
            val medalTot = CrucibleTypography.totalScale(base, CrucibleTypography.MEDAL_ROW)
            val medalRowMaxW = hs.innerW - 12f
            for (idx in 0..8) {
                val leftText = if (idx == 0) "3-REALM SPRINT" else "R$idx ${RealmCatalog.forId(idx).name}"
                val rightText = "123.4s BRONZE"
                val combined = metrics.measureWidth(leftText, medalTot) + metrics.measureWidth(rightText, medalTot) + 16f
                assertTrue(
                    "$name HS Medal row '$leftText' + '$rightText' ($combined) exceeds $medalRowMaxW",
                    combined <= medalRowMaxW,
                )
            }

            // Settings
            val settings = ModalLayoutCalculator.settings(frame)
            val colW = settings.rSound.w
            assertFits("$name Settings Header L", "AUDIO & ACCESSIBILITY", CrucibleTypography.SUBTITLE, colW)
            assertFits("$name Settings Header R", "CONTROLS & GAMEPLAY", CrucibleTypography.SUBTITLE, colW)
            val rowTot = CrucibleTypography.totalScale(base, CrucibleTypography.ROW_LABEL)
            val settingToggleLabels = listOf(
                "Sound Effects",
                "Synth Music",
                "Haptics",
                "Reduced Motion",
                "Auto-Fire",
                "Auto-Claim",
                "Left-Handed HUD",
            )
            for (lbl in settingToggleLabels) {
                val needed = 48f + metrics.measureWidth(lbl, rowTot) + 12f + 46f + 14f
                assertTrue(
                    "$name Settings toggle row '$lbl' ($needed) exceeds colW=$colW",
                    needed <= colW,
                )
            }
            val aboutNeeded = 48f + metrics.measureWidth("About & Privacy", rowTot) + 16f + metrics.measureWidth("OPEN", rowTot) + 14f
            assertTrue("$name Settings About row ($aboutNeeded) exceeds colW=$colW", aboutNeeded <= colW)
            val settingPairs = listOf(
                "Default Preset" to "CLASSIC",
                "Left Control" to "STICK",
            )
            for ((lbl, value) in settingPairs) {
                val combined = metrics.measureWidth(lbl, rowTot) + metrics.measureWidth(value, rowTot) + 24f + 16f
                assertTrue(
                    "$name Settings row '$lbl' / '$value' ($combined) exceeds colW=$colW",
                    combined <= colW,
                )
            }
            assertFits("$name Settings Done", "DONE", CrucibleTypography.CTA_PRIMARY, settings.closeRect.w - 16f)

            // About
            val about = ModalLayoutCalculator.about(frame)
            val aboutInnerW = about.card.w - 40f
            assertFits("$name About AppName", "CHROMA CRUCIBLE", CrucibleTypography.MODAL_TITLE, aboutInnerW)
            assertFits("$name About Version", "v1.0.0 (1)", CrucibleTypography.SUBTITLE, aboutInnerW)
            assertFits("$name About TrustPill", "Offline - Ad-free - No data collected", CrucibleTypography.SUBTITLE, about.trustPill.w - 20f)
            assertFits("$name About Tagline", "Distill lost light across monochrome worlds.", CrucibleTypography.SUBTITLE, aboutInnerW)
            assertFits("$name About Footer", "Happy Puppy Apps", CrucibleTypography.ROW_LABEL, aboutInnerW)
            assertFits("$name About Privacy", "PRIVACY POLICY", CrucibleTypography.CTA_SECONDARY, about.privacyRect.w - 16f)
            assertFits("$name About Rate", "RATE APP", CrucibleTypography.CTA_SECONDARY, about.rateRect.w - 16f)
            assertFits("$name About Close", "CLOSE", CrucibleTypography.CTA_PRIMARY, about.closeRect.w - 16f)
        }
    }
}
