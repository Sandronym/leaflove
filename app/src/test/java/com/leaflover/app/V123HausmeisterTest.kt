package com.leaflover.app

import com.leaflover.app.ui.components.PolaroidOrnament
import com.leaflover.app.ui.components.PolaroidStyle
import com.leaflover.app.ui.components.PolaroidTapeLayout
import com.leaflover.app.ui.components.computePolaroidMetrics
import com.leaflover.app.ui.components.polaroidStyleFor
import com.leaflover.app.ui.components.polaroidTapeStrips
import com.leaflover.app.ui.screens.PLANT_DETAIL_POLAROID_WIDTH_DP
import com.leaflover.app.ui.screens.PLANT_STORY_HEIGHT_DP
import com.leaflover.app.ui.screens.plantPolaroidStageSpacing
import org.junit.Assert.assertEquals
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
    fun allFiveVariantsUseExactlyTwoStripsAtDistinctPositions() {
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
            assertEquals("$layout must use exactly two strips", 2, strips.size)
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
    fun woodTopGapToPolaroidEqualsBottomGap() {
        val spacing = plantPolaroidStageSpacing()
        val metrics = computePolaroidMetrics(PLANT_DETAIL_POLAROID_WIDTH_DP)
        assertTrue("top gap must be positive", spacing.topPaperGapDp > 0f)
        assertTrue("bottom gap must be positive", spacing.bottomPaperGapDp > 0f)
        assertEquals("top and bottom wood gaps must match", spacing.topPaperGapDp, spacing.bottomPaperGapDp, 0.001f)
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
}
