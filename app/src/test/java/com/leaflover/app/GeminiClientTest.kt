package com.leaflover.app

import com.leaflover.app.data.ReminderKind
import com.leaflover.app.data.extractCandidateText
import com.leaflover.app.data.mapGeminiHttpError
import com.leaflover.app.data.parseCareSuggestionsJson
import com.leaflover.app.data.parseDocReplyJson
import com.leaflover.app.data.parseMarketSearchJson
import com.leaflover.app.data.parsePlantChatReplyJson
import com.leaflover.app.data.pickBestGeminiModel
import com.leaflover.app.data.recommendedProductsForCategory
import com.leaflover.app.data.stripJsonCodeFence
import com.leaflover.app.domain.CareField
import com.leaflover.app.domain.MessageKind
import com.leaflover.app.domain.MessageSender
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.geminiPlantDocReplyFor
import com.leaflover.app.domain.personaForNickname
import com.leaflover.app.domain.searchProductsLocally
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class GeminiClientTest {
    private val zone = ZoneId.of("Europe/Vienna")

    @Test
    fun pickBestGeminiModelPrefersRequestedThenFallbackThenFlash() {
        assertEquals(
            "gemini-3.5-flash-lite",
            pickBestGeminiModel(
                listOf("models/gemini-2.5-flash", "models/gemini-3.5-flash-lite"),
                preferredModel = "gemini-3.5-flash-lite",
            ),
        )
        assertEquals(
            "gemini-2.5-flash-lite",
            pickBestGeminiModel(
                listOf("models/gemini-2.5-flash-lite", "models/gemini-2.5-pro"),
                preferredModel = "gemini-3.5-flash-lite",
            ),
        )
        assertEquals(
            "gemini-9-flash",
            pickBestGeminiModel(
                listOf("models/gemini-2.5-flash-tts", "models/gemini-9-flash"),
                preferredModel = "unknown",
            ),
        )
        assertNull(pickBestGeminiModel(emptyList()))
    }

    @Test
    fun stripJsonCodeFenceHandlesMarkdownAndWrapperText() {
        val fenced = "```json\n{\"reply\": \"Hallo\"}\n```"
        assertEquals("{\"reply\": \"Hallo\"}", stripJsonCodeFence(fenced))

        val noisy = "Hier ist die Antwort:\n{\"reply\": \"Okay\"} Danke!"
        assertEquals("{\"reply\": \"Okay\"}", stripJsonCodeFence(noisy))
    }

    @Test
    fun extractCandidateTextConcatenatesParts() {
        val body = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {"text": "{\"reply\": "},
                      {"text": "\"Alles gut\"}"}
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals("{\"reply\": \"Alles gut\"}", extractCandidateText(body))
    }

    @Test
    fun parseDocReplyJsonExtractsHealthCardCategoryAndReminders() {
        val raw = """
            ```json
            {
              "reply": "Das sieht stark nach Trauermücken aus.",
              "health_card": {
                "title": "Verdacht: Trauermücken",
                "body": "Kleine schwarze Mücken auf feuchter Erde.",
                "tip": "Erde antrocknen lassen und Nematoden gießen.",
                "product_category": "nematoden"
              },
              "product_category": "nematoden",
              "reminders": [
                {
                  "plant_name": "Brian",
                  "kind": "treatment",
                  "date": "2027-03-15",
                  "note": "Nematoden nachgießen"
                }
              ]
            }
            ```
        """.trimIndent()
        val parsed = parseDocReplyJson(raw, zone)
        assertEquals("Das sieht stark nach Trauermücken aus.", parsed.text)
        assertNotNull(parsed.healthCard)
        assertEquals("Verdacht: Trauermücken", parsed.healthCard?.title)
        assertEquals("nematoden", parsed.productCategory)
        assertEquals(1, parsed.reminders.size)
        val reminder = parsed.reminders.first()
        assertEquals("Brian", reminder.plantName)
        assertEquals(ReminderKind.TREATMENT, reminder.kind)
        assertEquals("Nematoden nachgießen", reminder.note)
        val dueDate = Instant.ofEpochMilli(reminder.dueAtEpochMs).atZone(zone).toLocalDate()
        assertEquals("2027-03-15", dueDate.toString())

        val entityReply = geminiPlantDocReplyFor(
            input = "Kleine Fliegen bei Brian",
            replyText = parsed.text.orEmpty(),
            diagnosisTitle = parsed.healthCard?.title,
            diagnosisBody = parsed.healthCard?.body,
            treatmentTip = parsed.healthCard?.tip,
            productCategory = parsed.productCategory,
            hasPhoto = false,
        )
        assertEquals(MessageKind.HEALTH_CARD, entityReply.kind)
        assertEquals("nematoden", entityReply.productKey)
    }

    @Test
    fun parseDocReplyJsonFallsBackGracefullyOnPlainText() {
        val parsed = parseDocReplyJson("Gieße Brian erst, wenn die Erde trocken ist.", zone)
        assertEquals("Gieße Brian erst, wenn die Erde trocken ist.", parsed.text)
        assertNull(parsed.healthCard)
        assertTrue(parsed.reminders.isEmpty())
    }

    @Test
    fun parsePlantChatReplyJsonDefaultsPlantNameOnReminders() {
        val raw = """
            {
              "reply": "Oh ja, vergiss mich im Frühling bloß nicht!",
              "reminders": [
                {"kind": "cutting", "date": "2027-04-01", "note": "Ableger schneiden"}
              ]
            }
        """.trimIndent()
        val parsed = parsePlantChatReplyJson(raw, defaultPlantName = "Brian", zoneId = zone)
        assertEquals("Oh ja, vergiss mich im Frühling bloß nicht!", parsed.text)
        assertEquals(1, parsed.reminders.size)
        assertEquals("Brian", parsed.reminders.first().plantName)
        assertEquals(ReminderKind.CUTTING, parsed.reminders.first().kind)
    }

    @Test
    fun parsePlantChatReplyJsonExtractsHealthCardAndProductCategory() {
        val raw = """
            {
              "reply": "Bei mir krabbelt es – schau mal auf die Erde.",
              "health_card": {
                "title": "Verdacht: Trauermücken",
                "body": "Kleine schwarze Mücken auf feuchter Erde.",
                "tip": "Erde antrocknen lassen und Nematoden gießen.",
                "product_category": "nematoden"
              },
              "product_category": "nematoden",
              "out_of_scope": false
            }
        """.trimIndent()
        val parsed = parsePlantChatReplyJson(raw, defaultPlantName = "Brian", zoneId = zone)
        assertEquals("Bei mir krabbelt es – schau mal auf die Erde.", parsed.text)
        assertNotNull(parsed.healthCard)
        assertEquals("Verdacht: Trauermücken", parsed.healthCard?.title)
        assertEquals("nematoden", parsed.productCategory)

        val reply = geminiPlantDocReplyFor(
            input = "Kleine Fliegen bei Brian",
            replyText = parsed.text.orEmpty(),
            diagnosisTitle = parsed.healthCard?.title,
            diagnosisBody = parsed.healthCard?.body,
            treatmentTip = parsed.healthCard?.tip,
            productCategory = parsed.productCategory,
            sender = MessageSender.PLANT,
        )
        assertEquals(MessageSender.PLANT, reply.sender)
        assertEquals(MessageKind.HEALTH_CARD, reply.kind)
        assertEquals("Verdacht: Trauermücken", reply.diagnosisTitle)
        assertEquals("nematoden", reply.productKey)

        val fallbackTitle = geminiPlantDocReplyFor(
            input = "Meine Blätter sind welk",
            replyText = "Ich fühle mich etwas schlapp.",
            diagnosisTitle = null,
            diagnosisBody = null,
            treatmentTip = null,
            productCategory = null,
            sender = MessageSender.PLANT,
        )
        assertEquals(MessageSender.PLANT, fallbackTitle.sender)
        assertEquals(MessageKind.HEALTH_CARD, fallbackTitle.kind)
        assertEquals("Pflanzen-Einschätzung", fallbackTitle.diagnosisTitle)

        val disabled = geminiPlantDocReplyFor(
            input = "Meine Blätter sind welk",
            replyText = "Ich fühle mich etwas schlapp.",
            diagnosisTitle = "Verdacht: Welke",
            diagnosisBody = "Zu wenig Wasser.",
            treatmentTip = null,
            productCategory = null,
            sender = MessageSender.PLANT,
            allowHealthCard = false,
        )
        assertEquals(MessageKind.TEXT, disabled.kind)
        assertFalse(disabled.healthRelevant)
    }

    @Test
    fun parseCareSuggestionsJsonCleansNumericUnits() {
        val raw = """
            {
              "water_amount_ml": {"value": "150 ml", "reason": "Für 18-cm-Topf"},
              "water_interval_days": {"value": "alle 7 Tage", "reason": "Monstera mag leichtes Antrocknen"},
              "fertilizer_interval_days": {"value": "14", "reason": "Wachstumsphase"},
              "light_level": {"value": "Helles indirektes Licht", "reason": "Kein Sonnenbrand"}
            }
        """.trimIndent()
        val map = parseCareSuggestionsJson(raw)
        assertEquals("150", map[CareField.WATER_AMOUNT]?.value)
        assertEquals("7", map[CareField.WATER_INTERVAL]?.value)
        assertEquals("14", map[CareField.FERTILIZE]?.value)
        assertEquals("Helles indirektes Licht", map[CareField.LIGHT]?.value)
    }

    @Test
    fun mapGeminiHttpErrorProducesFriendlyGermanMessages() {
        assertTrue(mapGeminiHttpError(403, """{"error":{"message":"API key not valid"}}""").contains("API-Key"))
        assertTrue(mapGeminiHttpError(429, "{}").contains("Limit"))
        assertTrue(mapGeminiHttpError(503, "{}").contains("503"))
    }

    @Test
    fun personasAreDeterministicAndDistinctForDemoPlants() {
        assertEquals("dramatisch", personaForNickname("Brian").key)
        assertEquals("poetisch", personaForNickname("Luna").key)
        assertEquals("cool", personaForNickname("Freddy").key)
        assertEquals(personaForNickname("Monstera 2").key, personaForNickname("monstera 2").key)
    }

    @Test
    fun recommendedProductsPicksCheapestAcrossDistinctShops() {
        val catalog = listOf(
            ShopProduct("nematoden", "SF-Nematoden Klein", "garten-bienen.at", 9.0, "Stk", "https://a.at/1"),
            ShopProduct("nematoden", "SF-Nematoden Groß", "garten-bienen.at", 14.0, "Stk", "https://a.at/2"),
            ShopProduct("nematoden", "Nematoden Gartenwelt", "gartenwelt.at", 11.5, "Stk", "https://b.at/1"),
            ShopProduct("duenger", "Dünger", "bellaflora.at", 7.0, null, "https://c.at/1"),
        )
        val picked = recommendedProductsForCategory(catalog, "nematoden", limit = 2)
        assertEquals(2, picked.size)
        assertEquals("SF-Nematoden Klein", picked[0].title)
        assertEquals("Nematoden Gartenwelt", picked[1].title)
    }

    @Test
    fun parseMarketSearchJsonMapsValidIndicesAndDeduplicates() {
        val catalog = listOf(
            ShopProduct("nematoden", "SF-Nematoden 5 Mio", "garten-bienen.at", 12.9, "Stk", "https://a.at/1", imageUrl = "https://a.at/1.jpg"),
            ShopProduct("gelbtafeln", "Gelbtafeln 10 Stk", "bellaflora.at", 6.99, "10 Stk", "https://b.at/2"),
        )
        val raw = """
            ```json
            {
              "summary": "Gegen Trauermücken helfen Nematoden im Boden und Gelbtafeln.",
              "matches": [
                {"id": 0, "reason": "Bekämpft Larven direkt in der Erde"},
                {"id": 0, "reason": "Duplikat"},
                {"id": 99, "reason": "Ungültig"},
                {"id": 1, "reason": "Fängt erwachsene Mücken ab"}
              ]
            }
            ```
        """.trimIndent()
        val res = parseMarketSearchJson(raw, catalog)
        assertEquals("Gegen Trauermücken helfen Nematoden im Boden und Gelbtafeln.", res.summary)
        assertEquals(2, res.matches.size)
        assertEquals("SF-Nematoden 5 Mio", res.matches[0].product.title)
        assertEquals("Bekämpft Larven direkt in der Erde", res.matches[0].reason)
        assertEquals("Gelbtafeln 10 Stk", res.matches[1].product.title)
    }

    @Test
    fun searchProductsLocallyUsesGermanSynonymsAndUmlautFolding() {
        val catalog = listOf(
            ShopProduct("nematoden", "SF-Nematoden gegen Larven", "garten-bienen.at", 12.9, null, "https://a.at/1"),
            ShopProduct("raubmilben", "Amblyseius Raubmilben", "garten-bienen.at", 15.9, null, "https://a.at/2"),
            ShopProduct("duenger", "Bio Grünpflanzendünger", "bellaflora.at", 8.99, null, "https://b.at/3"),
        )
        val fungusGnats = searchProductsLocally(catalog, "kleine Fliegen in der Erde")
        assertTrue(fungusGnats.any { it.category == "nematoden" })

        val thrips = searchProductsLocally(catalog, "Hilfe gegen Thripse")
        assertEquals("raubmilben", thrips.first().category)

        val fertilizer = searchProductsLocally(catalog, "Gruenpflanzenduenger")
        assertEquals("duenger", fertilizer.first().category)
    }
}
