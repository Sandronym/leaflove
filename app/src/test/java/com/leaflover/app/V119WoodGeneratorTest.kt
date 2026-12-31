package com.leaflover.app

import com.leaflover.app.ui.components.WoodBackboardId
import com.leaflover.app.ui.components.generateWoodPixels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class V119WoodGeneratorTest {

    @Test
    fun allSixPresetsExistAndResolveIndependently() {
        assertEquals(6, WoodBackboardId.entries.size)
        WoodBackboardId.entries.forEach { preset ->
            assertEquals(preset, WoodBackboardId.fromKey(preset.key))
        }
        assertEquals(WoodBackboardId.RUSTIC_HEARTH, WoodBackboardId.fromKey("unknown_key"))
    }

    @Test
    fun generatedWoodPixelsAreHorizontallySeamlessAcrossAllSixPresets() {
        val w = 256
        val h = 112
        WoodBackboardId.entries.forEach { preset ->
            val pixels = generateWoodPixels(preset, w, h)
            assertEquals(w * h, pixels.size)

            // Compare the mean RGB step across the periodic wrap seam (x = w-1 -> x = 0)
            // against the average interior horizontal step (x -> x+1).
            var seamDiffSum = 0.0
            var interiorDiffSum = 0.0
            for (y in 0 until h) {
                val row = y * w
                seamDiffSum += colorDistance(pixels[row + w - 1], pixels[row])
                interiorDiffSum += colorDistance(pixels[row + w / 2 - 1], pixels[row + w / 2])
            }
            val avgSeam = seamDiffSum / h
            val avgInterior = (interiorDiffSum / h).coerceAtLeast(1.0)
            // Seamless periodic noise ensures left/right boundary continuity matches interior pixels!
            assertTrue(
                "Preset ${preset.key} had visible seam: avgSeam=$avgSeam vs avgInterior=$avgInterior",
                avgSeam < avgInterior * 2.4 + 10.0,
            )
        }
    }

    @Test
    fun lightOakIsClearlyBrighterThanDarkWalnutAndResolutionIndependent() {
        val light = generateWoodPixels(WoodBackboardId.LIGHT_OAK, 192, 84)
        val walnut = generateWoodPixels(WoodBackboardId.DARK_WALNUT, 192, 84)
        val hiRes = generateWoodPixels(WoodBackboardId.RUSTIC_HEARTH, 448, 200)
        assertEquals(448 * 200, hiRes.size)

        val lightLuma = averageLuma(light)
        val walnutLuma = averageLuma(walnut)
        assertTrue(
            "Expected LIGHT_OAK ($lightLuma) to be substantially brighter than DARK_WALNUT ($walnutLuma)",
            lightLuma > walnutLuma + 55.0,
        )
    }

    private fun colorDistance(c1: Int, c2: Int): Double {
        val dr = abs(((c1 shr 16) and 0xFF) - ((c2 shr 16) and 0xFF))
        val dg = abs(((c1 shr 8) and 0xFF) - ((c2 shr 8) and 0xFF))
        val db = abs((c1 and 0xFF) - (c2 and 0xFF))
        return (dr + dg + db) / 3.0
    }

    private fun averageLuma(pixels: IntArray): Double {
        var sum = 0.0
        for (p in pixels) {
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            sum += 0.299 * r + 0.587 * g + 0.114 * b
        }
        return sum / pixels.size
    }
}
