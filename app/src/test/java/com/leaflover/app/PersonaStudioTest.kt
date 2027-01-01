package com.leaflover.app

import com.leaflover.app.data.BackroomConfig
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.decodeBackroomConfig
import com.leaflover.app.data.encodeBackroomConfig
import com.leaflover.app.data.parseDistilledPersonaJson
import com.leaflover.app.domain.PLANT_PERSONAS
import com.leaflover.app.domain.PlantPersona
import com.leaflover.app.domain.ScriptDistiller
import com.leaflover.app.domain.isValidPersonaLabel
import com.leaflover.app.domain.personaForPlant
import com.leaflover.app.domain.sanitizePersonaLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonaStudioTest {

    @Test
    fun scriptDistillerExtractsColonAndScreenplayDialogueForCharacter() {
        val script = """
            1
            00:00:01,000 --> 00:00:04,500
            <i>JACK: Warum ist der Rum immer weg?</i>

            2
            00:00:05,000 --> 00:00:08,000
            ELIZABETH: Weil du ihn trinkst.

            JACK (leise)
            Das ist ein ganz ausgezeichneter Punkt, Miss Swann.
            (grinst)
            Aber der Kompass zeigt nicht nach Norden.

            WILL
            Wir müssen los!

            JACK: Klar soweit?
        """.trimIndent()

        val res = ScriptDistiller.extractSample(script, characterName = "Jack")
        assertTrue(res.filteredByCharacter)
        assertEquals(3, res.matchedLines)
        assertTrue(res.sampleText.contains("Warum ist der Rum immer weg?"))
        assertTrue(res.sampleText.contains("Das ist ein ganz ausgezeichneter Punkt, Miss Swann."))
        assertTrue(res.sampleText.contains("Aber der Kompass zeigt nicht nach Norden."))
        assertTrue(res.sampleText.contains("Klar soweit?"))
        assertFalse(res.sampleText.contains("00:00:01,000"))
        assertFalse(res.sampleText.contains("Weil du ihn trinkst."))
        assertFalse(res.sampleText.contains("Wir müssen los!"))
    }

    @Test
    fun scriptDistillerSamplesLongTextEvenlyWithinLimit() {
        val lines = (1..400).map { idx -> "Zeile Nummer $idx mit genug Inhalt zum Testen der Stichprobe." }
        val res = ScriptDistiller.extractSample(lines.joinToString("\n"), characterName = null, maxChars = 1500)
        assertFalse(res.filteredByCharacter)
        assertTrue(res.sampleText.length <= 1500)
        assertTrue(res.sampleText.contains("Zeile Nummer 1 "))
        assertTrue(res.sampleText.contains("Zeile Nummer 20"))
        assertTrue(res.sampleText.lines().size >= 15)
    }

    @Test
    fun scriptDistillerBuildsOfflineFallbackPersona() {
        val sample = ScriptDistiller.extractSample(
            rawText = "YODA: Viel zu lernen du noch hast.\nYODA: Geduld du haben musst, junger Gärtner.",
            characterName = "Yoda",
        )
        val fallback = ScriptDistiller.buildOfflineFallbackPersona(
            key = "yoda_stil",
            requestedName = "Weiser Yoda",
            characterName = "Yoda",
            sample = sample,
            extraNotes = "Oft Satzstellung umkehren",
        )
        assertEquals("yoda_stil", fallback.key)
        assertEquals("Weiser Yoda", fallback.label)
        assertTrue(fallback.isCustom)
        assertTrue(fallback.promptStyle.contains("Oft Satzstellung umkehren"))
        assertEquals(2, fallback.exampleLines.size)
        assertEquals("Textvorlage (Yoda)", fallback.sourceHint)
    }

    @Test
    fun parseDistilledPersonaJsonHandlesFencedJsonAndRejectsInvalid() {
        val raw = """
            ```json
            {
              "label": "Piraten-Kapitän",
              "prompt_style": "Du sprichst wie ein gewitzter, leicht chaotischer Piratenkapitän auf einer Fensterbank.",
              "speech_traits": "Kurze Zwischenfragen, 'Klar soweit?', blumige Vergleiche.",
              "example_lines": [
                "Warum ist das Gießwasser schon wieder weg? Klar soweit?",
                "Ein Schluck frisches Wasser, und die Segel stehen wieder stramm!"
              ]
            }
            ```
        """.trimIndent()
        val parsed = parseDistilledPersonaJson(raw, fallbackLabel = "Fallback", sourceHint = "Skript (Jack)")
        assertNotNull(parsed)
        assertEquals("piraten_kapitaen", parsed!!.key)
        assertEquals("Piraten-Kapitän", parsed.label)
        assertTrue(parsed.isCustom)
        assertEquals(2, parsed.exampleLines.size)
        assertEquals("Skript (Jack)", parsed.sourceHint)

        val block = parsed.toPromptBlock()
        assertTrue(block.contains("Persönlichkeit (Piraten-Kapitän):"))
        assertTrue(block.contains("Sprachmuster & Eigenheiten:"))
        assertTrue(block.contains("Klar soweit?"))

        assertNull(parseDistilledPersonaJson("kein json"))
        assertNull(parseDistilledPersonaJson("""{"label":"Leer","prompt_style":""}"""))
    }

    @Test
    fun distilledAndDecodedPersonaLabelsAreSanitizedToThreeWords() {
        val raw = """
            {
              "label": "Ein viel zu langer Persönlichkeitsname mit vielen Wörtern",
              "prompt_style": "Sprich wie ein gemütlicher Kapitän.",
              "speech_traits": "Kurz und herzlich.",
              "example_lines": ["Ahoi!"]
            }
        """.trimIndent()
        val parsed = parseDistilledPersonaJson(raw, fallbackLabel = "Fallback", sourceHint = "Skript")
        assertNotNull(parsed)
        assertEquals("Ein viel zu", parsed!!.label)
        assertTrue(isValidPersonaLabel(parsed.label))
        assertEquals(parsed.label, sanitizePersonaLabel(parsed.label))

        val legacy = """
            {
              "personas": [
                {
                  "key": "custom_alt",
                  "label": "Sehr gesprächiger grüner Fensterbankphilosoph",
                  "prompt_style": "Ruhig und weise.",
                  "speech_traits": "",
                  "example_lines": [],
                  "is_custom": true
                }
              ]
            }
        """.trimIndent()
        val decoded = decodeBackroomConfig(legacy)
        val custom = decoded.personas.first { it.key == "custom_alt" }
        assertEquals("Sehr gesprächiger grüner", custom.label)
        assertTrue(isValidPersonaLabel(custom.label))
        assertEquals(custom.label, sanitizePersonaLabel(custom.label))
    }

    @Test
    fun personaForPlantPrefersExplicitKeyAndFallsBackSafely() {
        val custom = PlantPersona(
            key = "pirat",
            label = "Piraten-Kapitän",
            promptStyle = "Ahoi vom Fensterbrett.",
            speechTraits = "Seemannsgarn.",
            exampleLines = listOf("Klar soweit?"),
            sourceHint = "Skript (Jack)",
            isCustom = true,
        )
        val catalog = PLANT_PERSONAS + custom
        val brianDefault = PlantEntity(
            id = 1L,
            nickname = "Brian",
            scientificName = "Monstera deliciosa",
            room = "Wohnzimmer",
            waterAmountMl = 250,
            waterIntervalDays = 7,
            potType = "Terrakotta",
            toxicToPets = true,
            light = "Hell indirekt",
            substrate = "Aroid-Mix",
            fertilizeDays = 14,
            imageRes = "monstera",
            heroImageRes = "monstera",
            nextWateringEpochDay = 20_000L,
            ownYear = 2024,
            createdAtEpochMs = 1_700_000_000_000L,
            personaKey = null,
        )
        assertEquals("dramatisch", personaForPlant(brianDefault, catalog).key)

        val brianPirate = brianDefault.copy(personaKey = "pirat")
        assertEquals("pirat", personaForPlant(brianPirate, catalog).key)

        val brianDeletedKey = brianDefault.copy(personaKey = "nicht_mehr_vorhanden")
        assertEquals("dramatisch", personaForPlant(brianDeletedKey, catalog).key)
    }

    @Test
    fun backroomConfigRoundTripsPersonasAndMigratesV111Config() {
        // Legacy v1.11.0 config without "personas" key must keep all 12 built-in defaults
        val legacy = decodeBackroomConfig("""{"hide_api_key_in_user_settings": false}""")
        assertEquals(PLANT_PERSONAS.size, legacy.personas.size)
        assertEquals("dramatisch", legacy.personas.first().key)

        val custom = PlantPersona(
            key = "detektiv_holmes",
            label = "Fensterbank-Holmes",
            promptStyle = "Du kombinierst scharfsinnig aus Licht, Luftfeuchte und Blattspannung.",
            speechTraits = "Präzise, leicht viktorianisch, 'Elementar!'.",
            exampleLines = listOf(
                "Elementar! Die Erde ist zwei Zentimeter tief knochentrocken.",
                "Ein leichter Zug von links – das Fenster war gekippt.",
            ),
            sourceHint = "Romanvorlage (Holmes)",
            isCustom = true,
        )
        val original = BackroomConfig(personas = PLANT_PERSONAS + custom)
        val roundTripped = decodeBackroomConfig(encodeBackroomConfig(original))
        assertEquals(original.personas, roundTripped.personas)
        val restored = roundTripped.personas.first { it.key == "detektiv_holmes" }
        assertTrue(restored.isCustom)
        assertEquals(2, restored.exampleLines.size)
        assertEquals("Romanvorlage (Holmes)", restored.sourceHint)
    }
}
