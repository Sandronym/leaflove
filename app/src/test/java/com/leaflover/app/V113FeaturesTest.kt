package com.leaflover.app

import com.leaflover.app.data.HAUSMEISTER_GENERIC_REPLIES
import com.leaflover.app.data.HausmeisterEntry
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.formatHausmeisterNotesText
import com.leaflover.app.data.hausmeisterReplyFor
import com.leaflover.app.data.isTransientRetryableHttpCode
import com.leaflover.app.data.parsePhotoPlantRecognitionJson
import com.leaflover.app.data.shouldFallbackToNextModel
import com.leaflover.app.data.writeHausmeisterZipBundle
import com.leaflover.app.domain.CareField
import com.leaflover.app.domain.localFleetDocFallback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile

class V113FeaturesTest {

    @Test
    fun parsePhotoPlantRecognitionJsonExtractsSpeciesAndCareSuggestions() {
        val raw = """
            ```json
            {
              "scientific_name": "Dracaena trifasciata",
              "german_name": "Bogenhanf",
              "confidence_note": "Aufrechte, schwertförmige Blätter mit gelbem Rand.",
              "water_amount_ml": {"value": "150", "reason": "Wenig Wasser, gut abtrocknen lassen"},
              "water_interval_days": {"value": "14", "reason": "Sukkulent-ähnlich, verträgt Trockenheit"},
              "fertilizer_interval_days": {"value": "30", "reason": "Sparsam düngen"},
              "light_level": {"value": "Hell bis halbschattig", "reason": "Sehr anpassungsfähig"},
              "substrate_type": {"value": "Kakteenerde", "reason": "Sehr durchlässig"},
              "pot_material": {"value": "Terrakotta", "reason": "Verhindert Staunässe"},
              "toxic_to_pets": {"value": "true", "reason": "Leicht giftig für Katzen und Hunde"}
            }
            ```
        """.trimIndent()
        val parsed = parsePhotoPlantRecognitionJson(raw)
        assertNull(parsed.error)
        assertEquals("Dracaena trifasciata", parsed.scientificName)
        assertEquals("Bogenhanf", parsed.germanName)
        assertTrue(parsed.confidenceNote.orEmpty().contains("gelbem Rand"))
        assertEquals("150", parsed.suggestions[CareField.WATER_AMOUNT]?.value)
        assertEquals("14", parsed.suggestions[CareField.WATER_INTERVAL]?.value)
        assertEquals("Kakteenerde", parsed.suggestions[CareField.SUBSTRATE]?.value)
        assertEquals("true", parsed.suggestions[CareField.TOXIC_TO_PETS]?.value)

        // When photo is not a plant, error message is returned cleanly
        val notAPlant = parsePhotoPlantRecognitionJson(
            """{"scientific_name": "", "confidence_note": "Auf dem Bild ist eine Kaffeetasse zu sehen."}""",
        )
        assertEquals("", notAPlant.scientificName)
        assertTrue(notAPlant.error.orEmpty().contains("Kaffeetasse"))
    }

    @Test
    fun hausmeisterHas12DistinctGenericRepliesNeverExportedToTxtOrZip() {
        assertEquals(12, HAUSMEISTER_GENERIC_REPLIES.size)
        assertEquals(12, HAUSMEISTER_GENERIC_REPLIES.distinct().size)
        assertTrue(HAUSMEISTER_GENERIC_REPLIES.all { it.isNotBlank() })
        assertTrue(HAUSMEISTER_GENERIC_REPLIES.first().contains("Alles klar"))

        // Adjacent note IDs receive different replies and stay deterministic
        val replies = (1L..12L).map { hausmeisterReplyFor(it) }
        assertEquals(12, replies.distinct().size)
        assertNotEquals(hausmeisterReplyFor(1L), hausmeisterReplyFor(2L))
        assertEquals(hausmeisterReplyFor(4L), hausmeisterReplyFor(4L))

        // Verify replies are NEVER included in exported .txt or .zip bundle
        val entries = listOf(
            HausmeisterEntry(1L, 1_700_000_000_000L, "Pflanze: Gandalf", "Test-Feedback"),
        )
        val exportedTxt = formatHausmeisterNotesText(entries, "1.13.0", 19)
        HAUSMEISTER_GENERIC_REPLIES.forEach { reply ->
            assertFalse("Reply leaked into txt: $reply", exportedTxt.contains(reply))
        }

        val tmpDir = Files.createTempDirectory("hm_v113_test").toFile()
        try {
            val zipFile = File(tmpDir, "leaflover-hausmeister.zip")
            writeHausmeisterZipBundle(zipFile, exportedTxt, "Troubles", entries)
            ZipFile(zipFile).use { zip ->
                val notesInZip = zip.getInputStream(zip.getEntry("hausmeister-notizen.txt")).bufferedReader().readText()
                HAUSMEISTER_GENERIC_REPLIES.forEach { reply ->
                    assertFalse("Reply leaked into zip: $reply", notesInZip.contains(reply))
                }
            }
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun gemini503AndTransientErrorsTriggerRetryAndModelFallback() {
        assertTrue(isTransientRetryableHttpCode(503))
        assertTrue(isTransientRetryableHttpCode(500))
        assertTrue(isTransientRetryableHttpCode(502))
        assertTrue(isTransientRetryableHttpCode(504))
        assertTrue(isTransientRetryableHttpCode(429))
        assertFalse(isTransientRetryableHttpCode(404))
        assertFalse(isTransientRetryableHttpCode(400))
        assertFalse(isTransientRetryableHttpCode(401))

        assertTrue(shouldFallbackToNextModel(503))
        assertTrue(shouldFallbackToNextModel(404))
        assertTrue(shouldFallbackToNextModel(429))
        assertFalse(shouldFallbackToNextModel(401))
        assertFalse(shouldFallbackToNextModel(403))
        assertFalse(shouldFallbackToNextModel(400))
    }

    @Test
    fun localFleetDocFallbackHandlesRealTroublesLogQueriesOffline() {
        val maximus = PlantEntity(
            id = 7L,
            nickname = "Maximus",
            scientificName = "Scindapsus pictus",
            germanName = "Gefleckte Efeutute",
            room = "Wohnzimmer",
            waterAmountMl = 120,
            waterIntervalDays = 8,
            potType = "Terrakotta",
            toxicToPets = true,
            light = "Indirektes Licht",
            substrate = "Aroid-Mix",
            fertilizeDays = 14,
            imageRes = "plant_generic",
            heroImageRes = "plant_generic",
            nextWateringEpochDay = 20_000L,
            ownYear = 2025,
            createdAtEpochMs = 1_700_000_000_000L,
        )

        // Real troubles-log entry #4: "welche gattung ist eigentlich Maximus?"
        val genusReply = localFleetDocFallback("welche gattung ist eigentlich Maximus?", listOf(maximus))
        assertNotNull(genusReply)
        assertTrue(genusReply!!.text.contains("Maximus"))
        assertTrue(genusReply.text.contains("Scindapsus"))

        // Real troubles-log entry #1 & #2: creating Stella while Gemini returned 503
        val createReply = localFleetDocFallback(
            "Lege sie als Stella neu an und fülle ihr bedürfnisse richtig aus",
            listOf(maximus),
        )
        assertNotNull(createReply)
        assertTrue(createReply!!.text.contains("Foto"))
    }
}
