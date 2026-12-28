package com.leavelover.app

import com.leavelover.app.domain.HiddenPriority
import com.leavelover.app.domain.MessageKind
import com.leavelover.app.domain.PlantCareContext
import com.leavelover.app.domain.apiPlantDocReplyFor
import com.leavelover.app.domain.plantDocReplyFor
import com.leavelover.app.domain.shopItemByKey
import com.leavelover.app.domain.suggestedProductKeyFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
        assertNotNull(shopItemByKey(reply.productKey))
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
        assertNotNull(shopItemByKey(reply.productKey))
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
}
