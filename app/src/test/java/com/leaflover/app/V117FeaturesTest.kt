package com.leaflover.app

import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.MessageKind
import com.leaflover.app.domain.PlantCareContext
import com.leaflover.app.domain.geminiPlantDocReplyFor
import com.leaflover.app.domain.plantDocReplyFor
import com.leaflover.app.domain.resolveGenusReferenceReply
import com.leaflover.app.domain.userAskedForProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V117FeaturesTest {

    private val maximus = PlantEntity(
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

    @Test
    fun productsOnlyWhenConcretelyAsked() {
        assertFalse(userAskedForProduct("Meine Blätter werden braun"))
        assertFalse(userAskedForProduct("Welche Pflege braucht Maximus?"))
        assertFalse(userAskedForProduct("Was hilft gegen Trauermücken?"))
        assertFalse(userAskedForProduct(""))
        assertTrue(userAskedForProduct("Welchen Dünger soll ich kaufen?"))
        assertTrue(userAskedForProduct("Empfiehl mir ein Produkt gegen Thripse"))
        assertTrue(userAskedForProduct("Wo bekomme ich Nematoden?"))
    }

    @Test
    fun geminiHealthCardWithoutExplicitProductHasNoProductCta() {
        val reply = geminiPlantDocReplyFor(
            input = "Meine Pflanze hat gelbe Blätter",
            replyText = "Beobachte erst einmal die Erde und den Gießrhythmus.",
            diagnosisTitle = "Verdacht: Staunässe",
            diagnosisBody = "Die Erde wirkt sehr feucht.",
            treatmentTip = "Erde antrocknen lassen.",
            productCategory = null,
            hasPhoto = false,
        )
        assertEquals(MessageKind.HEALTH_CARD, reply.kind)
        assertNull(reply.productKey)

        val withProduct = geminiPlantDocReplyFor(
            input = "Welchen Dünger soll ich kaufen?",
            replyText = "Ich empfehle einen flüssigen Grünpflanzendünger.",
            diagnosisTitle = "Pflegehinweis",
            diagnosisBody = "In der Wachstumsphase düngen.",
            treatmentTip = null,
            productCategory = "duenger",
            hasPhoto = false,
        )
        assertEquals("duenger", withProduct.productKey)
    }

    @Test
    fun ambiguousGenusQuestionUsesExactFleetNameFromRecentContext() {
        val reply = resolveGenusReferenceReply(
            input = "welche Pflanzengattung meine ich",
            plants = listOf(maximus),
            recentContext = listOf(
                "welche gattung ist eigentlich Maximus?",
                "Maximus ist bei dir als Scindapsus pictus (Gefleckte Efeutute) eingetragen (Gattung: Scindapsus).",
            ),
        )
        assertNotNull(reply)
        assertEquals(MessageKind.TEXT, reply!!.kind)
        assertTrue(reply.text.contains("Maximus"))
        assertTrue(reply.text.contains("Scindapsus"))
        assertFalse(reply.text.contains("Calathea"))
        assertFalse(reply.text.contains("Calathea monstera"))
        assertNull(reply.productKey)
    }

    @Test
    fun ambiguousGenusQuestionWithoutContextAsksWithExactFleetList() {
        val reply = resolveGenusReferenceReply(
            input = "welche Pflanzengattung meine ich",
            plants = listOf(maximus),
            recentContext = emptyList(),
        )
        assertNotNull(reply)
        assertTrue(reply!!.text.contains("Maximus"))
        assertTrue(reply.text.contains("Scindapsus pictus"))
        assertTrue(reply.text.contains("Gattung: Scindapsus"))
        assertFalse(reply.text.contains("Calathea"))
    }

    @Test
    fun directGenusQuestionIsLeftToFleetLookup() {
        assertNull(
            resolveGenusReferenceReply(
                input = "welche gattung ist eigentlich Maximus?",
                plants = listOf(maximus),
                recentContext = emptyList(),
            ),
        )
        assertNull(
            resolveGenusReferenceReply(
                input = "Welche Gattung ist Monstera deliciosa?",
                plants = listOf(maximus),
                recentContext = emptyList(),
            ),
        )
    }

    @Test
    fun vagueComplaintGetsObservationPlanInsteadOfInstantDiagnosis() {
        val context = PlantCareContext(
            nickname = "Brian",
            scientificName = "Monstera deliciosa",
            waterAmountMl = 100,
            waterIntervalDays = 7,
            light = "Indirektes Licht",
            substrate = "Aroid-Mix",
            fertilizeDays = 14,
        )
        val reply = plantDocReplyFor("Meine Pflanze ist irgendwie krank", context)
        assertEquals(MessageKind.TEXT, reply.kind)
        assertNull(reply.diagnosisTitle)
        assertNull(reply.productKey)
        assertTrue(reply.text.contains("Beobachte"))
    }
}
