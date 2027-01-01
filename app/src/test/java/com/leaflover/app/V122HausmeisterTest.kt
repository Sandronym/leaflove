package com.leaflover.app

import com.leaflover.app.domain.PERSONA_LABEL_MAX_CHARS
import com.leaflover.app.domain.PERSONA_LABEL_MAX_WORDS
import com.leaflover.app.domain.isValidPersonaLabel
import com.leaflover.app.domain.limitPersonaLabelInput
import com.leaflover.app.domain.plantStatusInfo
import com.leaflover.app.domain.sanitizePersonaLabel
import com.leaflover.app.domain.wateringCountdownLabel
import com.leaflover.app.ui.components.POLAROID_HALO_DISTANCE_SCALE
import com.leaflover.app.ui.components.POLAROID_HALO_LAYER_COUNT
import com.leaflover.app.ui.components.POLAROID_TAPE_LENGTH_BASE
import com.leaflover.app.ui.components.POLAROID_TAPE_MAX_ANGLE_DEVIATION_DEG
import com.leaflover.app.ui.components.PolaroidHaloColor
import com.leaflover.app.ui.components.PolaroidTapeLayout
import com.leaflover.app.ui.components.WOOD_BOTTOM_FADE_DP
import com.leaflover.app.ui.components.polaroidHaloExtentPx
import com.leaflover.app.ui.components.polaroidHaloLayerAlpha
import com.leaflover.app.ui.components.polaroidStyleFor
import com.leaflover.app.ui.components.polaroidTapeAxisDeviationDeg
import com.leaflover.app.ui.components.polaroidTapeOutsidePaperFraction
import com.leaflover.app.ui.components.polaroidTapeOverlapsCaption
import com.leaflover.app.ui.components.polaroidTapeStrips
import com.leaflover.app.ui.theme.AppThemeId
import com.leaflover.app.ui.theme.settingsGearTint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class V122HausmeisterTest {

    @Test
    fun tapeStripsStayMostlyOutsidePaperAndNeverCoverCaption() {
        val styles = (1L..64L).map { polaroidStyleFor(it) }
        assertEquals(5, PolaroidTapeLayout.entries.size)
        assertEquals(PolaroidTapeLayout.entries.toSet(), styles.map { it.tapeLayout }.toSet())

        var minOutside = 1f
        var maxRadialLength = 0f
        var minTangentialLength = Float.MAX_VALUE
        var maxDeviation = 0f
        var sawRadial = false
        var sawTangential = false
        styles.forEach { style ->
            val strips = polaroidTapeStrips(style)
            assertEquals("exactly two tapes for ${style.tapeLayout}", 2, strips.size)
            strips.forEach { strip ->
                val outside = polaroidTapeOutsidePaperFraction(strip)
                minOutside = minOf(minOutside, outside)
                assertTrue(
                    "strip outside fraction $outside for ${style.tapeLayout}",
                    outside >= 1f / 3f,
                )
                assertFalse(
                    "strip overlaps caption in ${style.tapeLayout}",
                    polaroidTapeOverlapsCaption(strip),
                )
                val deviation = polaroidTapeAxisDeviationDeg(strip)
                maxDeviation = maxOf(maxDeviation, deviation)
                assertTrue("axis deviation $deviation for ${style.tapeLayout}", deviation <= POLAROID_TAPE_MAX_ANGLE_DEVIATION_DEG)
                assertEquals(5f, POLAROID_TAPE_MAX_ANGLE_DEVIATION_DEG, 0.0001f)
                val lengthFraction = POLAROID_TAPE_LENGTH_BASE * strip.lengthScale
                assertTrue(
                    "tape length fraction $lengthFraction for ${style.tapeLayout}",
                    lengthFraction in 0.19f..0.32f,
                )
                assertTrue("delicate tape thickness ${strip.thicknessScale}", strip.thicknessScale in 0.6f..0.72f)
                if (strip.radial) {
                    sawRadial = true
                    maxRadialLength = maxOf(maxRadialLength, strip.lengthScale)
                } else {
                    sawTangential = true
                    minTangentialLength = minOf(minTangentialLength, strip.lengthScale)
                }
            }
        }
        assertTrue("expected radial strips across layouts", sawRadial)
        assertTrue("expected tangential strips across layouts", sawTangential)
        assertTrue("expected radial strips <= 0.63, got $maxRadialLength", maxRadialLength in 0.6f..0.63f)
        assertTrue(
            "tangential strips ($minTangentialLength) must be clearly longer than radial ($maxRadialLength)",
            minTangentialLength >= maxRadialLength * 1.10f,
        )
        assertTrue("minOutside=$minOutside", minOutside >= 1f / 3f)
        assertTrue("maxDeviation=$maxDeviation", maxDeviation <= 5f && maxDeviation > 0f)
    }

    @Test
    fun haloIsDarkAndFadesToTransparentAtSixtyPercentReach() {
        val r = PolaroidHaloColor.red
        val g = PolaroidHaloColor.green
        val b = PolaroidHaloColor.blue
        assertTrue("halo must be dark, not whitish", r < 0.2f && g < 0.2f && b < 0.2f)
        assertEquals(0.60f, POLAROID_HALO_DISTANCE_SCALE, 0.0001f)
        val elevation = 100f
        val oldReach = elevation * 0.55f * POLAROID_HALO_LAYER_COUNT * 0.42f
        assertEquals(oldReach * 0.60f, polaroidHaloExtentPx(elevation), 0.001f)
        assertTrue(polaroidHaloLayerAlpha(0) > polaroidHaloLayerAlpha(1))
        assertTrue(polaroidHaloLayerAlpha(1) > polaroidHaloLayerAlpha(2))
        assertEquals(0f, polaroidHaloLayerAlpha(POLAROID_HALO_LAYER_COUNT), 0f)
        assertEquals(0f, polaroidHaloLayerAlpha(POLAROID_HALO_LAYER_COUNT + 2), 0f)
    }

    @Test
    fun woodBottomFadeIsFastTenDpBand() {
        assertEquals(10f, WOOD_BOTTOM_FADE_DP, 0.001f)
    }

    @Test
    fun wateringCountdownUsesUnifiedWordingEverywhere() {
        assertEquals("💧 Gießen in 1 Tag", wateringCountdownLabel(1))
        assertEquals("💧 Gießen in 2 Tagen", wateringCountdownLabel(2))
        assertEquals("💧 Gießen in 12 Tagen", wateringCountdownLabel(12))

        val tomorrow = plantStatusInfo(nextWateringEpochDay = 101, todayEpochDay = 100, waterAmountMl = 100)
        assertEquals("💧 Gießen in 1 Tag", tomorrow.homeLabel)
        val later = plantStatusInfo(nextWateringEpochDay = 105, todayEpochDay = 100, waterAmountMl = 100)
        assertEquals("💧 Gießen in 5 Tagen", later.homeLabel)
        assertFalse(later.homeLabel.contains("Fühlt sich wohl"))
        assertFalse(later.homeLabel.contains("Noch"))
    }

    @Test
    fun personaLabelsAreLimitedToThreeWordsAnd35Chars() {
        assertEquals(3, PERSONA_LABEL_MAX_WORDS)
        assertEquals(35, PERSONA_LABEL_MAX_CHARS)

        assertEquals("Dramatische kleine Diva", sanitizePersonaLabel("Dramatische kleine Diva mit viel Theater"))
        assertTrue(sanitizePersonaLabel("Ein sehr langer Persönlichkeitsname der über 35 Zeichen geht").length <= 35)
        assertEquals("Skript-Persona", sanitizePersonaLabel("   ", fallback = "Skript-Persona"))
        assertEquals("", sanitizePersonaLabel("   ", fallback = ""))

        assertTrue(isValidPersonaLabel("Drei kleine Worte"))
        assertTrue(isValidPersonaLabel("Kurz"))
        assertFalse(isValidPersonaLabel(""))
        assertFalse(isValidPersonaLabel("eins zwei drei vier"))
        assertFalse(isValidPersonaLabel("x".repeat(36)))
        assertFalse(isValidPersonaLabel("Zeile\nZwei"))

        assertEquals("eins zwei drei", limitPersonaLabelInput("eins zwei drei vier fünf"))
        assertTrue(limitPersonaLabelInput("x".repeat(60)).length <= 35)
    }

    @Test
    fun settingsGearTintIsLighterGreenThanHeaderNotGold() {
        AppThemeId.entries.forEach { theme ->
            val palette = theme.palette
            val tint = settingsGearTint(palette.header, palette.leafGreen)
            assertTrue("gear must differ from header", tint != palette.header)
            assertTrue("gear must not be gold", tint != palette.gold)
            assertTrue(
                "gear should lean to green over red",
                tint.green >= tint.red,
            )
            if (!theme.isLight) {
                assertTrue(
                    "dark theme gear must be lighter than header",
                    tint.red + tint.green + tint.blue > palette.header.red + palette.header.green + palette.header.blue,
                )
            }
        }
    }
}
