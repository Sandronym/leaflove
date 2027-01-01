package com.leaflover.app

import com.leaflover.app.ui.components.PolaroidTapeLayout
import com.leaflover.app.ui.components.computePolaroidMetrics
import com.leaflover.app.ui.components.polaroidStyleFor
import com.leaflover.app.ui.theme.AppThemeId
import com.leaflover.app.ui.theme.leafLookControlsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V117PolaroidGlassTest {

    @Test
    fun polaroidStyleIsDeterministicAndHitsAllFiveTapeLayouts() {
        val firstPass = (1L..5L).map { polaroidStyleFor(it) }
        val secondPass = (1L..5L).map { polaroidStyleFor(it) }
        assertEquals(firstPass, secondPass)

        // Five consecutive plants must display all five distinct tape layouts
        assertEquals(5, PolaroidTapeLayout.entries.size)
        val layouts = firstPass.map { it.tapeLayout }.toSet()
        assertEquals(PolaroidTapeLayout.entries.toSet(), layouts)

        // Rotations span the expanded ±9.4° range cleanly across a wide range of plant IDs
        val styles = (1L..40L).map { polaroidStyleFor(it) }
        styles.forEach { style ->
            assertTrue("Rotation ${style.rotationDegrees} out of range", style.rotationDegrees in -9.5f..9.5f)
            assertTrue("Tape jitter ${style.tapeAngleJitter} out of range", style.tapeAngleJitter in -5.0f..5.0f)
        }
        assertTrue("Expected both negative and positive rotations", styles.any { it.rotationDegrees < -7f } && styles.any { it.rotationDegrees > 7f })
    }

    @Test
    fun polaroidMetricsScaleProportionallyForAnySize() {
        val small = computePolaroidMetrics(44f)
        val medium = computePolaroidMetrics(114f)
        val large = computePolaroidMetrics(220f)

        // Strictly monotonic scaling with width
        assertTrue(small.paperHeightDp < medium.paperHeightDp && medium.paperHeightDp < large.paperHeightDp)
        assertTrue(small.photoSizeDp < medium.photoSizeDp && medium.photoSizeDp < large.photoSizeDp)
        assertTrue(small.chinHeightDp < medium.chinHeightDp && medium.chinHeightDp < large.chinHeightDp)
        assertTrue(small.captionFontSp < medium.captionFontSp && medium.captionFontSp < large.captionFontSp)

        // Consistent classic Polaroid aspect ratio (~1.18) independent of size
        val smallRatio = small.paperHeightDp / small.paperWidthDp
        val largeRatio = large.paperHeightDp / large.paperWidthDp
        assertEquals(smallRatio, largeRatio, 0.01f)
        assertTrue(small.photoSizeDp > 0f && small.chinHeightDp > 0f)
    }

    @Test
    fun leafLookControlsCoverAllThemesWithLightFlagMatching() {
        AppThemeId.entries.forEach { themeId ->
            val controls = leafLookControlsFor(themeId)
            assertEquals(themeId.isLight, controls.isLight)
            assertTrue(controls.glassTint.alpha == 1f)
            assertTrue(controls.polaroidPaper.alpha == 1f)
            assertTrue(controls.tapeBase.alpha == 1f)
        }
        val darkControls = leafLookControlsFor(AppThemeId.BOTANICAL_FOREST)
        val lightControls = leafLookControlsFor(AppThemeId.SUNLIT_GREENHOUSE)
        assertFalse(darkControls.isLight)
        assertTrue(lightControls.isLight)
    }
}
