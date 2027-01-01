package com.leaflover.app

import com.leaflover.app.ui.components.POLAROID_ASPECT_HEIGHT_PER_WIDTH
import com.leaflover.app.ui.components.POLAROID_TAPE_LENGTH_BASE
import com.leaflover.app.ui.components.POLAROID_BOTTOM_OVERHANG_FACTOR
import com.leaflover.app.ui.components.PolaroidOrnament
import com.leaflover.app.ui.components.PolaroidStyle
import com.leaflover.app.ui.components.PolaroidTapeLayout
import com.leaflover.app.ui.components.computePolaroidMetrics
import com.leaflover.app.ui.components.polaroidStyleFor
import com.leaflover.app.ui.components.polaroidTapeOutsidePaperFraction
import com.leaflover.app.ui.components.polaroidTapeOverlapsCaption
import com.leaflover.app.ui.components.polaroidTapeStrips
import com.leaflover.app.ui.components.polaroidTapeStripCorners
import com.leaflover.app.ui.screens.PLANT_DETAIL_POLAROID_WIDTH_DP
import com.leaflover.app.ui.screens.PLANT_STORY_HEIGHT_DP
import com.leaflover.app.ui.screens.plantPolaroidStageSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class V123HausmeisterTest {

    @Test
    fun fiveTapeVariantsNeverRepeatWithFewerThanTwoOthersBetween() {
        assertEquals(5, PolaroidTapeLayout.entries.size)
        val layouts = (1L..100L).map { polaroidStyleFor(it).tapeLayout }

        // Same variant is never closer than 3 indices (i.e. at least 2 other variants between).
        layouts.indices.forEach { i ->
            for (gap in 1..2) {
                if (i + gap < layouts.size) {
                    assertNotEquals(
                        "Variant ${layouts[i]} repeated with only ${gap - 1} variant(s) between at $i/$i+$gap",
                        layouts[i],
                        layouts[i + gap],
                    )
                }
            }
        }
        // Every window of 5 plants exercises all 5 distinct variants.
        (0..layouts.size - 5).forEach { start ->
            assertEquals(5, layouts.subList(start, start + 5).toSet().size)
        }
    }

    @Test
    fun allFiveVariantsUseDistinctStripsWithSingleTopCenterSticker() {
        val signatures = mutableSetOf<String>()
        PolaroidTapeLayout.entries.forEach { layout ->
            val style = PolaroidStyle(
                rotationDegrees = 0f,
                tapeLayout = layout,
                tapeAngleJitter = 0f,
                ornament = PolaroidOrnament.LEAF_SPRIG,
                paperWarmthShift = 0f,
                tapeJitterX = 0f,
                tapeJitterY = 0f,
                tapeLengthScale = 1f,
                tapeEndSeed = 0.25f,
            )
            val strips = polaroidTapeStrips(style)
            val expected = if (layout == PolaroidTapeLayout.TOP_CENTER) 1 else 2
            assertEquals("$layout must use exactly $expected strip(s)", expected, strips.size)
            val signature = strips.joinToString("|") { strip ->
                val x = (strip.centerXFrac * 1000f).roundToInt()
                val y = (strip.centerYFrac * 1000f).roundToInt()
                val a = (strip.angleDeg * 10f).roundToInt()
                "$x:$y:$a:${strip.radial}"
            }
            assertTrue("Duplicate tape position variant for $layout", signatures.add(signature))
        }
        assertEquals(5, signatures.size)
    }

    @Test
    fun woodTopAndBottomGapsMatchStageHeight() {
        val spacing = plantPolaroidStageSpacing()
        val metrics = computePolaroidMetrics(PLANT_DETAIL_POLAROID_WIDTH_DP)
        assertTrue("top gap must be positive", spacing.topPaperGapDp > 0f)
        assertTrue("bottom gap must be positive", spacing.bottomPaperGapDp > 0f)
        assertEquals(
            "stage padding + tape overhang = paper top gap",
            spacing.topPaperGapDp,
            spacing.topPaddingDp + metrics.tapeOverhangTopDp,
            0.001f,
        )
        assertEquals(
            "top gap + paper + bottom gap = wood stage height",
            PLANT_STORY_HEIGHT_DP,
            spacing.topPaperGapDp + metrics.paperHeightDp + spacing.bottomPaperGapDp,
            0.001f,
        )
    }

    @Test
    fun layoutsStayTangentialWithoutMidSideTape() {
        fun blankStyle(layout: PolaroidTapeLayout, jx: Float = 0f, jy: Float = 0f, len: Float = 1f, angle: Float = 0f) =
            PolaroidStyle(
                rotationDegrees = 0f,
                tapeLayout = layout,
                tapeAngleJitter = angle,
                ornament = PolaroidOrnament.LEAF_SPRIG,
                paperWarmthShift = 0f,
                tapeJitterX = jx,
                tapeJitterY = jy,
                tapeLengthScale = len,
                tapeEndSeed = 0.25f,
            )

        // 1. Oben mittig: a single centered tangential sticker on the top edge.
        val topCenter = polaroidTapeStrips(blankStyle(PolaroidTapeLayout.TOP_CENTER))
        assertEquals(1, topCenter.size)
        assertTrue(topCenter.all { !it.radial && it.centerYFrac < 0.05f })
        assertTrue(topCenter.all { it.centerXFrac in 0.40f..0.60f })

        // 2. Obere Ecken: two tangential strips across top-left and top-right corners.
        val topCorners = polaroidTapeStrips(blankStyle(PolaroidTapeLayout.TOP_CORNERS))
        assertEquals(2, topCorners.size)
        assertTrue(topCorners.all { !it.radial && it.centerYFrac < 0.05f })
        assertTrue(topCorners.any { it.centerXFrac < 0.1f })
        assertTrue(topCorners.any { it.centerXFrac > 0.9f })

        // 3a/3b. Diagonale Balance: tangential top corner + tangential bottom opposite corner.
        val diagTlBr = polaroidTapeStrips(blankStyle(PolaroidTapeLayout.DIAG_TL_BR))
        assertEquals(2, diagTlBr.size)
        assertTrue(!diagTlBr[0].radial && diagTlBr[0].centerXFrac < 0.1f && diagTlBr[0].centerYFrac < 0.05f)
        assertFalse(diagTlBr[1].radial)
        assertTrue(diagTlBr[1].centerXFrac > 0.9f && diagTlBr[1].centerYFrac >= 1f)

        val diagTrBl = polaroidTapeStrips(blankStyle(PolaroidTapeLayout.DIAG_TR_BL))
        assertEquals(2, diagTrBl.size)
        assertTrue(!diagTrBl[0].radial && diagTrBl[0].centerXFrac > 0.9f && diagTrBl[0].centerYFrac < 0.05f)
        assertFalse(diagTrBl[1].radial)
        assertTrue(diagTrBl[1].centerXFrac < 0.1f && diagTrBl[1].centerYFrac >= 1f)

        // 5. Obere Kante: two tangential strips on the upper edge, asymmetric lengths.
        val edgePair = polaroidTapeStrips(blankStyle(PolaroidTapeLayout.TOP_EDGE_PAIR))
        assertEquals(2, edgePair.size)
        assertTrue(edgePair.all { !it.radial && it.centerYFrac < 0.05f })
        assertTrue(edgePair[0].centerXFrac < 0.5f && edgePair[1].centerXFrac > 0.5f)
        assertTrue(edgePair[1].lengthScale > edgePair[0].lengthScale)

        // Across heavy jitter, no tape ever drifts onto the bare left/right mid-sides.
        val styles = (1L..120L).map { polaroidStyleFor(it) }
        styles.forEach { style ->
            val expected = if (style.tapeLayout == PolaroidTapeLayout.TOP_CENTER) 1 else 2
            assertEquals(expected, polaroidTapeStrips(style).size)
            polaroidTapeStrips(style).forEach { strip ->
                assertFalse("No radial strips in ${style.tapeLayout}", strip.radial)
                assertTrue(
                    "Mid-side tape in ${style.tapeLayout}: y=${strip.centerYFrac}",
                    strip.centerYFrac <= 0.05f || strip.centerYFrac >= 0.99f,
                )
                assertFalse("Caption overlap in ${style.tapeLayout}", polaroidTapeOverlapsCaption(strip))
                assertTrue("Outside fraction ${polaroidTapeOutsidePaperFraction(strip)}", polaroidTapeOutsidePaperFraction(strip) >= 1f / 3f)
                val lengthFraction = POLAROID_TAPE_LENGTH_BASE * strip.lengthScale
                assertTrue("Length fraction $lengthFraction in ${style.tapeLayout}", lengthFraction in 0.43f..0.66f)
            }
        }
    }

    @Test
    fun symmetricOverhangKeepsEqualLayoutPadding() {
        val metrics = computePolaroidMetrics(PLANT_DETAIL_POLAROID_WIDTH_DP)
        assertEquals(0.115f, POLAROID_BOTTOM_OVERHANG_FACTOR, 0.0001f)
        assertEquals(PLANT_DETAIL_POLAROID_WIDTH_DP * 0.115f, metrics.tapeOverhangTopDp, 0.001f)
        assertEquals(PLANT_DETAIL_POLAROID_WIDTH_DP * 0.115f, metrics.tapeOverhangSideDp, 0.001f)
    }

}
