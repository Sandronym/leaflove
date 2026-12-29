package com.leaflover.app

import com.leaflover.app.data.MessageEntity
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ReminderEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.data.VacationEntity
import com.leaflover.app.data.docMessages
import com.leaflover.app.data.plantChatMessages
import com.leaflover.app.domain.CareFacts
import com.leaflover.app.domain.CareField
import com.leaflover.app.domain.PLANT_CATEGORY
import com.leaflover.app.domain.WILLHABEN_KEY
import com.leaflover.app.domain.isWateringDay
import com.leaflover.app.domain.plannerEvents
import com.leaflover.app.domain.plantsDueOnDate
import com.leaflover.app.domain.plantsThirstyDuring
import com.leaflover.app.domain.rescheduledWateringDay
import com.leaflover.app.domain.shopCategoryByKey
import com.leaflover.app.domain.showsWillhaben
import com.leaflover.app.ui.components.StethoscopeIcon
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlannerTest {
    private fun plant(id: Long = 1, next: Long = 100, interval: Int = 7) = PlantEntity(
        id = id,
        nickname = "Pflanze $id",
        scientificName = "Monstera deliciosa",
        room = "Bad",
        waterAmountMl = 100,
        waterIntervalDays = interval,
        potType = "Ton",
        toxicToPets = false,
        light = "Hell",
        substrate = "Erde",
        fertilizeDays = 14,
        imageRes = "",
        heroImageRes = "",
        nextWateringEpochDay = next,
        ownYear = 2026,
        createdAtEpochMs = 0,
    )

    @Test
    fun futureWateringsRepeatWithTheInterval() {
        val plant = plant()
        assertTrue(isWateringDay(plant, 100))
        assertTrue(isWateringDay(plant, 107))
        assertFalse(isWateringDay(plant, 106))
        assertFalse(isWateringDay(plant, 93))
        assertEquals(1, plantsDueOnDate(listOf(plant), 114, 99).size)
        assertEquals(0, plantsDueOnDate(listOf(plant), 100, 102).size)
    }

    @Test
    fun plannerCombinesDatesAndVacationsInOrder() {
        val dayMs = 86_400_000L
        val reminders = listOf(
            ReminderEntity(id = 1, plantId = 1, dueAtEpochMs = 100 * dayMs, createdAtEpochMs = 0),
            ReminderEntity(id = 2, plantId = 1, kind = ReminderKind.TREATMENT, dueAtEpochMs = 105 * dayMs, createdAtEpochMs = 0, note = "Nematoden"),
            ReminderEntity(id = 3, plantId = 9, kind = ReminderKind.CUTTING, dueAtEpochMs = 101 * dayMs, createdAtEpochMs = 0),
        )
        val events = plannerEvents(listOf(plant()), reminders, listOf(VacationEntity(4, 102, 104)), ZoneOffset.UTC)
        assertEquals(listOf(4L, 2L), events.map { it.id })
        assertTrue(events[0].isVacation && events[0].coversDay(104) && !events[0].coversDay(105))
        assertEquals("Pflanze 1 · Nematoden", events[1].title)
        assertEquals(listOf(1L), plantsThirstyDuring(listOf(plant(), plant(2, next = 120)), 104).map { it.id })
    }

    @Test
    fun changedIntervalCountsFromTheLastWatering() {
        assertEquals(110, rescheduledWateringDay(107, 100, 7, 10, 101))
        assertEquals(110, rescheduledWateringDay(107, null, 7, 10, 101))
        assertEquals(106, rescheduledWateringDay(107, 100, 7, 3, 106))
    }

    @Test
    fun careSuggestionsTriggerImmediatelyOnceSpeciesIsSet() {
        val facts = CareFacts("Aloe vera", "", "", "", "", null, null, null)
        assertNull(facts.missingFor(CareField.WATER_AMOUNT))
        assertNull(facts.missingFor(CareField.LIGHT))
        assertNull(facts.missingFor(CareField.TOXIC_TO_PETS))
        assertNull(facts.copy(potSizeCm = 14).missingFor(CareField.WATER_INTERVAL))
        assertEquals("Art fehlt", facts.copy(scientificName = "").missingFor(CareField.LIGHT))
    }

    @Test
    fun willhabenAppearsOnlyForPlants() {
        val plants = PLANT_CATEGORY.key
        assertEquals(PLANT_CATEGORY, shopCategoryByKey(plants))
        assertTrue(showsWillhaben(plants, "all"))
        assertTrue(showsWillhaben(plants, WILLHABEN_KEY))
        assertFalse(showsWillhaben(plants, "bellaflora"))
        assertFalse(showsWillhaben("nematoden", WILLHABEN_KEY))
    }

    @Test
    fun docKeepsOldQuestionsAndPlantChatStaysSeparate() {
        fun message(id: Long, type: String, key: String, mode: String) = MessageEntity(
            id = id, scopeType = type, scopeKey = key, sender = "user", text = "x",
            createdAtEpochMs = id, chatMode = mode, kind = "text",
        )
        val all = listOf(
            message(1, "plant", "1", "chat"),
            message(2, "plant", "1", "plantdoc"),
            message(3, "user", "local", "chat"),
            message(4, "user", "local", "plantdoc"),
        )
        assertEquals(listOf(2L, 3L, 4L), docMessages(all).map { it.id })
        assertEquals(listOf(1L), plantChatMessages(all, plant()).map { it.id })
    }

    @Test
    fun stethoscopePathsAreValid() {
        assertEquals(5, StethoscopeIcon.root.count())
    }

    @Test
    fun upcomingEntriesSplitAfterTwoWeeks() {
        fun event(id: Long, start: Long, end: Long = start, kind: String = ReminderKind.CUTTING) =
            com.leaflover.app.domain.PlannerEvent(id, kind, "x", start, end)
        val events = listOf(
            event(1, 95),
            event(2, 114),
            event(3, 115),
            event(4, 90, 99, com.leaflover.app.domain.PLANNER_VACATION),
            event(5, 99, 101, com.leaflover.app.domain.PLANNER_VACATION),
        )
        val (upcoming, later) = com.leaflover.app.domain.splitUpcoming(events, 100)
        assertEquals(listOf(1L, 2L, 5L), upcoming.map { it.id })
        assertEquals(listOf(3L), later.map { it.id })
    }

    @Test
    fun waterStepsAndPurchaseReminder() {
        assertEquals(100, com.leaflover.app.domain.roundToWaterStep(120))
        assertEquals(150, com.leaflover.app.domain.roundToWaterStep(125))
        assertEquals(50, com.leaflover.app.domain.roundToWaterStep(0))
        assertEquals(86, com.leaflover.app.domain.purchaseReminderDay(100, 80))
        assertEquals(95, com.leaflover.app.domain.purchaseReminderDay(100, 95))
    }
}
