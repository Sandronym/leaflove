package com.leaflover.app

import com.leaflover.app.ui.components.FAMILY_CARD_MIN_HEIGHT_DP
import com.leaflover.app.ui.components.FAMILY_POLAROID_ITEM_SPACING_DP
import com.leaflover.app.ui.components.FAMILY_POLAROID_MIN_WIDTH_DP
import com.leaflover.app.ui.components.FAMILY_POLAROID_VERTICAL_OVERHANG_DP
import com.leaflover.app.ui.components.MainTab
import com.leaflover.app.ui.components.POLAROID_TAPE_LENGTH_BASE
import com.leaflover.app.ui.components.POLAROID_TAPE_MAX_ANGLE_DEVIATION_DEG
import com.leaflover.app.ui.components.POLAROID_TAPE_THICKNESS_BASE
import com.leaflover.app.ui.components.polaroidStyleFor
import com.leaflover.app.ui.components.polaroidTapeOutsidePaperFraction
import com.leaflover.app.ui.components.polaroidTapeOverlapsCaption
import com.leaflover.app.ui.components.polaroidTapeStrips
import com.leaflover.app.ui.components.polaroidTapeTangentialDeviationDeg
import com.leaflover.app.ui.components.seamlessVerticalOffsetPx
import com.leaflover.app.ui.screens.PLANT_DETAIL_POLAROID_WIDTH_DP
import com.leaflover.app.ui.screens.PLANT_POLAROID_BOTTOM_PAPER_GAP_DP
import com.leaflover.app.ui.screens.PLANT_POLAROID_TOP_PAPER_GAP_DP
import com.leaflover.app.ui.screens.PLANT_STORY_HEIGHT_DP
import com.leaflover.app.ui.screens.plantPolaroidStageSpacing
import com.leaflover.app.ui.theme.LEAF_GLASS_WOOD_DARK_BASE_ALPHA
import com.leaflover.app.ui.theme.LEAF_GLASS_WOOD_LIGHT_BASE_ALPHA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Regression suite for all v1.24.0 Hausmeister notes (calibrated to Samsung Galaxy S24:
 * 1080×2340 px on 66.0×143.0 mm -> 16.3636 px/mm -> 5.4545 dp/mm at 3x).
 */
class V124HausmeisterTest {

    companion object {
        private const val S24_DP_PER_MM_X = 360f / 66.0f
        private const val S24_DP_PER_MM_Y = 780f / 143.0f
    }

    @Test
    fun note2_detailPolaroidShifted5mmUpAndWoodCropped7mmCloser() {
        val spacing = plantPolaroidStageSpacing()
        val oldGapDp = 72.7f // v1.23.1 equal top & bottom gap
        val shiftUpMm = (oldGapDp - spacing.topPaperGapDp) / S24_DP_PER_MM_Y
        val cropBottomMm = (oldGapDp - spacing.bottomPaperGapDp) / S24_DP_PER_MM_Y

        assertEquals(5.0f, shiftUpMm, 0.15f)
        assertEquals(7.0f, cropBottomMm, 0.15f)
        assertEquals(PLANT_POLAROID_TOP_PAPER_GAP_DP, spacing.topPaperGapDp, 0.01f)
        assertEquals(PLANT_POLAROID_BOTTOM_PAPER_GAP_DP, spacing.bottomPaperGapDp, 0.1f)
        assertTrue("Stage height must shrink cleanly from 442 dp", PLANT_STORY_HEIGHT_DP < 380f)
    }

    @Test
    fun note5_allTapeStripsAreTangentialAndSizedTo12mmBy25mmOnS24() {
        val detailPaperMm = PLANT_DETAIL_POLAROID_WIDTH_DP / S24_DP_PER_MM_X // 46.2 mm
        val styles = (1L..150L).map { polaroidStyleFor(it) }

        styles.forEach { style ->
            val strips = polaroidTapeStrips(style)
            val expected = if (style.tapeLayout == com.leaflover.app.ui.components.PolaroidTapeLayout.TOP_CENTER) 1 else 2
            assertEquals(expected, strips.size)
            strips.forEach { strip ->
                assertFalse("Strip must NEVER point radially toward center", strip.radial)
                val tangentialDev = polaroidTapeTangentialDeviationDeg(strip)
                assertTrue(
                    "Tangential deviation $tangentialDev° > 5° in ${style.tapeLayout}",
                    tangentialDev <= POLAROID_TAPE_MAX_ANGLE_DEVIATION_DEG,
                )

                val widthMm = POLAROID_TAPE_THICKNESS_BASE * strip.thicknessScale * detailPaperMm
                val lengthMm = POLAROID_TAPE_LENGTH_BASE * strip.lengthScale * detailPaperMm
                assertTrue("Tape width ${widthMm}mm outside 12±1mm in ${style.tapeLayout}", widthMm in 11.0f..13.0f)
                assertTrue("Tape length ${lengthMm}mm outside 25±5mm in ${style.tapeLayout}", lengthMm in 20.0f..30.0f)

                assertTrue(
                    "At least 1/3 outside paper required, got ${polaroidTapeOutsidePaperFraction(strip)}",
                    polaroidTapeOutsidePaperFraction(strip) >= 1f / 3f,
                )
                assertFalse("Caption must never be overlapped in ${style.tapeLayout}", polaroidTapeOverlapsCaption(strip))
            }
        }
    }

    @Test
    fun note7_hiddenDocTabMapsMarketCleanlyWithoutJumpingToFamily() {
        val threeTabs = visibleMainTabs(showDocTab = false)
        assertEquals(listOf(MainTab.FAMILY, MainTab.PLANNER, MainTab.MARKET), threeTabs)
        assertEquals(MainTab.MARKET, resolveMainTabForPage(threeTabs, 2))
        assertEquals(2, resolvePageForMainTab(threeTabs, MainTab.MARKET))
        assertEquals(0, resolvePageForMainTab(threeTabs, MainTab.DOC))

        val fourTabs = visibleMainTabs(showDocTab = true)
        assertEquals(listOf(MainTab.FAMILY, MainTab.PLANNER, MainTab.DOC, MainTab.MARKET), fourTabs)
        assertEquals(MainTab.DOC, resolveMainTabForPage(fourTabs, 2))
        assertEquals(MainTab.MARKET, resolveMainTabForPage(fourTabs, 3))
        assertEquals(3, resolvePageForMainTab(fourTabs, MainTab.MARKET))
    }

    @Test
    fun note9_familyPolaroids4mmLarger5mmLowerCard3mmGapAndExpandedNonRepeatingRotations() {
        // +4 mm larger Polaroids on S24 (was 102 dp -> now 124 dp)
        val polaroidGrowthMm = (FAMILY_POLAROID_MIN_WIDTH_DP - 102f) / S24_DP_PER_MM_X
        assertEquals(4.0f, polaroidGrowthMm, 0.15f)

        // Compact lower card min-height allows ~5 mm shorter info frame
        assertTrue(FAMILY_CARD_MIN_HEIGHT_DP <= 98f)

        // ~3 mm visible vertical gap between consecutive Polaroids on S24
        val visibleGapDp = FAMILY_POLAROID_VERTICAL_OVERHANG_DP * 2f + FAMILY_POLAROID_ITEM_SPACING_DP
        val visibleGapMm = visibleGapDp / S24_DP_PER_MM_Y
        assertEquals(3.0f, visibleGapMm, 0.25f)

        // Expanded ±9.4° rotation variation (+5° wider than previous ±4.4°),
        // never same rotation underneath, >= 2° difference across any 3 consecutive items,
        // even with sparse/non-consecutive plant IDs when slotIndex = list index.
        val sparsePlantIds = listOf(1L, 6L, 11L, 16L, 21L, 26L, 31L, 36L, 41L, 46L)
        val familyStyles = sparsePlantIds.mapIndexed { idx, id ->
            polaroidStyleFor(seed = id, slotIndex = idx.toLong())
        }
        assertTrue("Expected rotations extending past -7.5°", familyStyles.any { it.rotationDegrees <= -7.5f })
        assertTrue("Expected rotations extending past +7.5°", familyStyles.any { it.rotationDegrees >= 7.5f })

        for (i in familyStyles.indices) {
            for (gap in 1..2) {
                if (i + gap < familyStyles.size) {
                    val diff = abs(familyStyles[i].rotationDegrees - familyStyles[i + gap].rotationDegrees)
                    assertTrue(
                        "Consecutive Polaroids ($i vs ${i + gap}) too close in rotation: $diff°",
                        diff >= 2.0f,
                    )
                }
            }
        }
    }

    @Test
    fun note10_verticalFamilyWoodScrollWrapsSeamlesslyAndGlassIsSemiTransparent() {
        val periodPx = 2962f
        assertEquals(0f, seamlessVerticalOffsetPx(0f, periodPx), 0.001f)
        assertEquals(500f, seamlessVerticalOffsetPx(500f, periodPx), 0.001f)
        assertEquals(0f, seamlessVerticalOffsetPx(periodPx, periodPx), 0.001f)
        assertEquals(38f, seamlessVerticalOffsetPx(periodPx * 3f + 38f, periodPx), 0.01f)
        assertEquals(periodPx - 120f, seamlessVerticalOffsetPx(-120f, periodPx), 0.01f)

        // Semi-transparent glass card over wood (clearly < 0.70 so wood grain shines through in theme colors)
        assertTrue(LEAF_GLASS_WOOD_DARK_BASE_ALPHA in 0.40f..0.58f)
        assertTrue(LEAF_GLASS_WOOD_LIGHT_BASE_ALPHA in 0.52f..0.68f)
    }
}
