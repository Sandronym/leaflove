package com.leaflover.app

import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.VacationEntity
import com.leaflover.app.domain.WateringSchedule
import com.leaflover.app.domain.dayOfMonthLabel
import com.leaflover.app.domain.plantsDueOnDate
import com.leaflover.app.domain.shortWeekdayLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class V114PerformanceTest {

    private fun samplePlant(id: Long, nextDay: Long, interval: Int): PlantEntity = PlantEntity(
        id = id,
        nickname = "Plant$id",
        scientificName = "Monstera deliciosa",
        room = "Wohnzimmer",
        waterAmountMl = 200,
        waterIntervalDays = interval,
        potType = "Terrakotta",
        toxicToPets = true,
        light = "Hell",
        substrate = "Aroid-Mix",
        fertilizeDays = 14,
        imageRes = "plant_generic",
        heroImageRes = "plant_generic",
        nextWateringEpochDay = nextDay,
        ownYear = 2025,
        createdAtEpochMs = 1_700_000_000_000L,
    )

    @Test
    fun collectScheduledDaysMatchesPerDayCheckWithAndWithoutRules() {
        val today = LocalDate.of(2026, 5, 4).toEpochDay() // Monday
        val end = today + 120L
        val plants = listOf(
            samplePlant(1L, today - 2L, 7), // overdue -> shows on today
            samplePlant(2L, today + 3L, 5),
            samplePlant(3L, today + 6L, 10),
        )
        val vacations = listOf(
            VacationEntity(id = 1L, startEpochDay = today + 14L, endEpochDay = today + 21L),
        )

        // 1. Flexible mode (no rules)
        val flexibleSet = WateringSchedule.collectScheduledDays(
            plants = plants,
            todayEpochDay = today,
            endEpochDay = end,
        )
        for (d in today..end) {
            val expected = plantsDueOnDate(plants, d, today).isNotEmpty()
            assertEquals("Mismatch at flexible day +${d - today}", expected, d in flexibleSet)
        }

        // 2. Preferred watering days (Mon + Thu) + vacation blocking
        val prefDays = setOf(1, 4)
        val ruledSet = WateringSchedule.collectScheduledDays(
            plants = plants,
            todayEpochDay = today,
            endEpochDay = end,
            preferredDays = prefDays,
            vacations = vacations,
        )
        for (d in today..end) {
            val expected = plantsDueOnDate(plants, d, today, prefDays, vacations).isNotEmpty()
            assertEquals("Mismatch at ruled day +${d - today}", expected, d in ruledSet)
        }
    }

    @Test
    fun collectScheduledDaysRunsFastFor25PlantsOver3Years() {
        val today = LocalDate.of(2026, 5, 4).toEpochDay()
        val end = today + 1095L
        val plants = (1..25).map { idx ->
            samplePlant(idx.toLong(), today + (idx % 12), interval = 4 + (idx % 10))
        }
        val startNs = System.nanoTime()
        val result = WateringSchedule.collectScheduledDays(
            plants = plants,
            todayEpochDay = today,
            endEpochDay = end,
            preferredDays = setOf(1, 4),
            vacations = listOf(VacationEntity(1L, today + 30L, today + 44L)),
        )
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertTrue("Expected non-empty scheduled set", result.isNotEmpty())
        assertTrue("Precompute should finish well under 500ms, took ${elapsedMs}ms", elapsedMs < 500L)
    }

    @Test
    fun zeroAllocationDateLabelsMatchGermanFormat() {
        // 2026-05-04 is a Monday
        val monday = LocalDate.of(2026, 5, 4)
        val expectedWeekdays = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
        expectedWeekdays.forEachIndexed { idx, expected ->
            assertEquals(expected, shortWeekdayLabel(monday.plusDays(idx.toLong())))
        }
        assertEquals("01", dayOfMonthLabel(LocalDate.of(2026, 5, 1)))
        assertEquals("09", dayOfMonthLabel(LocalDate.of(2026, 5, 9)))
        assertEquals("10", dayOfMonthLabel(LocalDate.of(2026, 5, 10)))
        assertEquals("31", dayOfMonthLabel(LocalDate.of(2026, 5, 31)))
    }
}
