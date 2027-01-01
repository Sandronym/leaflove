package com.leaflover.app

import com.leaflover.app.ui.components.PolaroidTapeLayout
import com.leaflover.app.ui.components.computePolaroidMetrics
import com.leaflover.app.ui.components.polaroidStyleFor
import com.leaflover.app.ui.components.polaroidTapeStrips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V121HausmeisterPolishTest {

    @Test
    fun everyPolaroidCarriesAtLeastTwoDeterministicTapeStrips() {
        val styles = (1L..48L).map { polaroidStyleFor(it) }
        // All four layouts are exercised across the sample and every card gets >= 2 strips.
        assertEquals(PolaroidTapeLayout.entries.toSet(), styles.map { it.tapeLayout }.toSet())
        styles.forEach { style ->
            val strips = polaroidTapeStrips(style)
            assertTrue("Layout ${style.tapeLayout} needs >= 2 tape strips", strips.size >= 2)
            strips.forEach { strip ->
                assertTrue("strip X ${strip.centerXFrac}", strip.centerXFrac in 0.02f..0.98f)
                assertTrue("strip Y ${strip.centerYFrac}", strip.centerYFrac in 0.0f..1.0f)
                assertTrue("strip length ${strip.lengthScale}", strip.lengthScale in 0.6f..1.2f)
                assertTrue("strip angle ${strip.angleDeg}", strip.angleDeg in -50f..50f)
            }
            // Each strip has its own arbitrary torn-end seed.
            assertTrue("strip ends should vary", strips.map { it.endSeed }.toSet().size >= 2)
        }
        // Deterministic across repeated calls.
        assertEquals(
            polaroidTapeStrips(polaroidStyleFor(7L)),
            polaroidTapeStrips(polaroidStyleFor(7L)),
        )
        // Per-plant tape placement/end randomness spans a broad range.
        val endSeeds = styles.map { it.tapeEndSeed }
        assertTrue(endSeeds.max() - endSeeds.min() > 0.7f)
        assertTrue(styles.map { it.tapeJitterX }.max() - styles.map { it.tapeJitterX }.min() > 1.2f)
    }

    @Test
    fun polaroidCornerRadiusIsReducedTo65PercentAndShadowLiftsMore() {
        val medium = computePolaroidMetrics(114f)
        assertEquals(114f * 0.056f * 0.65f, medium.cornerRadiusDp, 0.01f)
        val large = computePolaroidMetrics(220f)
        assertEquals(220f * 0.056f * 0.65f, large.cornerRadiusDp, 0.01f)
        // Deeper outward elevation than the previous 6.8% width (capped at 14dp).
        assertTrue(medium.shadowElevationDp > 114f * 0.068f)
        assertTrue(large.shadowElevationDp > 14f)
    }
}
