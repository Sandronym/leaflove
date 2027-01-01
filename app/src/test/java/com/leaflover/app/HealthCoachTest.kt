package com.leaflover.app

import com.leaflover.app.domain.HiddenPriority
import com.leaflover.app.domain.MessageKind
import com.leaflover.app.domain.MessageSender
import com.leaflover.app.domain.PlantCareContext
import com.leaflover.app.domain.apiPlantChatReplyFor
import com.leaflover.app.domain.apiPlantDocReplyFor
import com.leaflover.app.domain.parseSeasonalReminder
import com.leaflover.app.domain.plantChatReplyFor
import com.leaflover.app.domain.plantDocReplyFor
import com.leaflover.app.domain.shopCategoryByKey
import com.leaflover.app.domain.suggestedProductKeyFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class HealthCoachTest {
    private val brian = PlantCareContext(
        nickname = "Brian",
        scientificName = "Monstera deliciosa",
        waterAmountMl = 100,
        waterIntervalDays = 7,
        light = "Indirektes Licht",
        substrate = "Aroid-Mix",
        fertilizeDays = 14,
    )

    @Test
    fun brownSpotsProduceHealthCardWithProductRecommendation() {
        val reply = plantDocReplyFor("Warum wird dein Blatt hier braun?", brian, hasPhoto = true)
        assertEquals(MessageKind.HEALTH_CARD, reply.kind)
        assertTrue(reply.healthRelevant)
        assertEquals(HiddenPriority.HEALTH, reply.priority)
        assertEquals("Verdacht: Trockene Luft / Thripse", reply.diagnosisTitle)
        assertNotNull(reply.diagnosisBody)
        assertNotNull(reply.treatmentTip)
        assertEquals("nematoden", reply.productKey)
        assertNotNull(shopCategoryByKey(reply.productKey))
    }

    @Test
    fun pestKeywordsProducePestDiagnosis() {
        val reply = plantDocReplyFor("Ich habe kleine Tierchen entdeckt", brian)
        assertEquals("Verdacht: Schädlingsbefall", reply.diagnosisTitle)
        assertEquals("nematoden", reply.productKey)
        assertEquals(HiddenPriority.HEALTH, reply.priority)
    }

    @Test
    fun photoWithoutTextStillProducesHealthAssessment() {
        val reply = plantDocReplyFor("", brian, hasPhoto = true)
        assertEquals(MessageKind.HEALTH_CARD, reply.kind)
        assertTrue(reply.healthRelevant)
        assertEquals(HiddenPriority.HEALTH, reply.priority)
        assertEquals("Verdacht: Pflegestress", reply.diagnosisTitle)
    }

    @Test
    fun yellowLeavesSuggestNutrientOrWateringIssue() {
        val reply = plantDocReplyFor("Meine Pflanze hat gelbe Blätter", brian)
        assertEquals("Verdacht: Staunässe oder Nährstoffmangel", reply.diagnosisTitle)
        assertEquals("duenger", reply.productKey)
        assertTrue(reply.treatmentTip.orEmpty().contains("14"))
    }

    @Test
    fun rollingLeavesSuggestWaterStress() {
        val reply = plantDocReplyFor("Meine Blätter rollen sich ein", brian)
        assertEquals("Verdacht: Wasserstress / Luftfeuchtigkeit", reply.diagnosisTitle)
        assertEquals("aroid_mix", reply.productKey)
    }

    @Test
    fun normalWateringQuestionGetsTextReplyWithPlantData() {
        val reply = plantDocReplyFor("Wie oft sollte ich gießen?", brian)
        assertEquals(MessageKind.TEXT, reply.kind)
        assertFalse(reply.healthRelevant)
        assertEquals(HiddenPriority.NORMAL, reply.priority)
        assertNull(reply.diagnosisTitle)
        assertTrue(reply.text.contains("7"))
        assertTrue(reply.text.contains("100 ml"))
    }

    @Test
    fun generalChannelQuestionWithoutPlantContextStillAnswers() {
        val reply = plantDocReplyFor("Wie gieße ich Zimmerpflanzen richtig?", null)
        assertEquals(MessageKind.TEXT, reply.kind)
        assertTrue(reply.healthRelevant.not())
        assertTrue(reply.text.isNotBlank())
    }

    @Test
    fun greetingStaysNormalPriority() {
        val reply = plantDocReplyFor("Hallo PlantDoc", brian)
        assertEquals(MessageKind.TEXT, reply.kind)
        assertEquals(HiddenPriority.NORMAL, reply.priority)
        assertFalse(reply.healthRelevant)
    }

    @Test
    fun suggestedProductKeyMatchesSymptoms() {
        assertEquals("nematoden", suggestedProductKeyFor("Ich habe kleine Tierchen entdeckt"))
        assertEquals("nematoden", suggestedProductKeyFor("Braune Blattspitzen"))
        assertEquals("aroid_mix", suggestedProductKeyFor("Schimmel auf der Erde"))
        assertEquals("duenger", suggestedProductKeyFor("Gelbe Blätter"))
        assertNull(suggestedProductKeyFor("Hallo"))
        assertNull(suggestedProductKeyFor("   "))
    }

    @Test
    fun apiHealthReplyBecomesHealthCardWithProductCta() {
        val reply = apiPlantDocReplyFor(
            input = "Meine Pflanze hat gelbe Blätter",
            replyText = "Das deutet auf Staunässe hin. Hinweis: KI-Einschätzung ohne Gewähr.",
        )
        assertEquals(MessageKind.HEALTH_CARD, reply.kind)
        assertTrue(reply.healthRelevant)
        assertEquals(HiddenPriority.IMPORTANT, reply.priority)
        assertEquals("PlantDoc AI Einschätzung", reply.diagnosisTitle)
        assertTrue(reply.diagnosisBody.orEmpty().contains("Staunässe"))
        assertEquals("duenger", reply.productKey)
        assertNotNull(shopCategoryByKey(reply.productKey))
    }

    @Test
    fun apiReplyForPhotoStillProducesHealthCard() {
        val reply = apiPlantDocReplyFor(
            input = "",
            replyText = "Sieht nach Überwässerung aus.",
            hasPhoto = true,
        )
        assertEquals(MessageKind.HEALTH_CARD, reply.kind)
        assertTrue(reply.healthRelevant)
        assertEquals("duenger", reply.productKey)
    }

    @Test
    fun apiFriendlyReplyStaysNormalText() {
        val reply = apiPlantDocReplyFor(
            input = "Hallo PlantDoc",
            replyText = "Hallo! Schön, dass du da bist.",
        )
        assertEquals(MessageKind.TEXT, reply.kind)
        assertFalse(reply.healthRelevant)
        assertEquals(HiddenPriority.NORMAL, reply.priority)
        assertNull(reply.productKey)
        assertEquals("Hallo! Schön, dass du da bist.", reply.text)
    }

    @Test
    fun plantChatGreetsAsBrianNotPlantDoc() {
        val reply = plantChatReplyFor("hey brian was geht?", brian)
        assertEquals(MessageSender.PLANT, reply.sender)
        assertEquals(MessageKind.TEXT, reply.kind)
        assertFalse(reply.healthRelevant)
        assertTrue(reply.text.contains("Brian"))
        assertTrue(reply.text.contains("Monstera deliciosa"))
        assertFalse(reply.text.contains("Ich bin PlantDoc"))
        assertFalse(reply.text.contains("Notiert!"))
    }

    @Test
    fun plantChatExplainsCorrectionWithoutBecomingPlantDoc() {
        val reply = plantChatReplyFor("du solltest brian sein nicht der doc", brian)
        assertEquals(MessageSender.PLANT, reply.sender)
        assertTrue(reply.text.contains("Brian"))
        assertTrue(reply.text.contains("nicht PlantDoc"))
        assertTrue(reply.text.contains("Gesundheitsfragen"))
    }

    @Test
    fun plantChatHealthQuestionProducesPlantHealthCard() {
        val reply = plantChatReplyFor("Meine Blätter werden braun", brian)
        assertEquals(MessageSender.PLANT, reply.sender)
        assertEquals(MessageKind.HEALTH_CARD, reply.kind)
        assertTrue(reply.healthRelevant)
        assertEquals(HiddenPriority.HEALTH, reply.priority)
        assertEquals("Verdacht: Trockene Luft / Thripse", reply.diagnosisTitle)
        assertNotNull(reply.diagnosisBody)
        assertNotNull(reply.treatmentTip)
        assertEquals("nematoden", reply.productKey)
        assertTrue(reply.sender == MessageSender.PLANT)
    }

    @Test
    fun plantChatAnswersThirstAndLightInFirstPerson() {
        val thirst = plantChatReplyFor("Hast du Durst?", brian)
        assertEquals(MessageSender.PLANT, thirst.sender)
        assertTrue(thirst.text.contains("7"))
        assertTrue(thirst.text.contains("100 ml"))

        val light = plantChatReplyFor("Welches Licht magst du?", brian)
        assertEquals(MessageSender.PLANT, light.sender)
        assertTrue(light.text.contains("Indirektes Licht"))
    }

    @Test
    fun apiPlantChatReplyKeepsPlantSenderAndAddsDisclaimer() {
        val reply = apiPlantChatReplyFor(
            input = "Meine Pflanze hat gelbe Blätter",
            replyText = "Mir geht es nicht so gut.",
        )
        assertEquals(MessageSender.PLANT, reply.sender)
        assertEquals(MessageKind.TEXT, reply.kind)
        assertTrue(reply.healthRelevant)
        assertTrue(reply.text.contains("ohne Gewähr"))

        val casual = apiPlantChatReplyFor(
            input = "hey brian was geht?",
            replyText = "Mir geht's super!",
        )
        assertEquals(MessageSender.PLANT, casual.sender)
        assertFalse(casual.healthRelevant)
        assertEquals("Mir geht's super!", casual.text)
    }

    @Test
    fun parseSeasonalReminderMapsSeasonsToNextNoon() {
        val zone = ZoneId.of("Europe/Berlin")
        val nowDec = ZonedDateTime.of(2026, 12, 28, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

        val spring = parseSeasonalReminder("Erinnere mich im Frühling an die Ableger", nowDec, zone)
        assertNotNull(spring)
        assertEquals("spring", spring!!.seasonKey)
        assertEquals("Abschneidung", spring.note)
        assertEquals("01.03.2027 12:00", spring.formattedDue)

        val nowJan = ZonedDateTime.of(2026, 1, 15, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val summer = parseSeasonalReminder("Kalendereintrag im Sommer umtopfen", nowJan, zone)
        assertNotNull(summer)
        assertEquals("Umtopfen", summer!!.note)
        assertEquals("01.06.2026 12:00", summer.formattedDue)

        val dueZoned = Instant.ofEpochMilli(spring.dueAtEpochMs).atZone(zone)
        assertEquals(2027, dueZoned.year)
        assertEquals(3, dueZoned.monthValue)
        assertEquals(1, dueZoned.dayOfMonth)
        assertEquals(12, dueZoned.hour)

        assertNull(parseSeasonalReminder("Wie gieße ich im Winter?", nowDec, zone))
        assertNull(parseSeasonalReminder("Erinnere mich im Frühling um 18:00 an Ableger", nowDec, zone))
        assertNull(parseSeasonalReminder("Erinnere mich morgen im Frühling an Ableger", nowDec, zone))
    }

    @Test
    fun plantChatConfirmsSeasonalAblegerReminder() {
        val zone = ZoneId.of("Europe/Berlin")
        val nowDec = ZonedDateTime.of(2026, 12, 28, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
        val match = parseSeasonalReminder("Erinnere mich im Frühling an die Ableger", nowDec, zone)
        val reply = plantChatReplyFor("Erinnere mich im Frühling an die Ableger", brian, match)
        assertEquals(MessageSender.PLANT, reply.sender)
        assertTrue(reply.text.contains("Frühling"))
        assertTrue(reply.text.contains("01.03.2027 12:00"))
        assertTrue(reply.text.contains("Abschneidung"))
    }
}
