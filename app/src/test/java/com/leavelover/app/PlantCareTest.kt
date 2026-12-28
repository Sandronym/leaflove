package com.leavelover.app

import com.leavelover.app.domain.WateringCandidate
import com.leavelover.app.domain.dayOfMonthLabel
import com.leavelover.app.domain.nextWateringDateLabel
import com.leavelover.app.domain.nextWateringEpochDay
import com.leavelover.app.domain.plantStatusInfo
import com.leavelover.app.domain.shortWeekdayLabel
import com.leavelover.app.domain.vacationPlan
import com.leavelover.app.domain.wateringWeek
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantCareTest {
    @Test
    fun plantDueTodayIsThirsty() {
        val status = plantStatusInfo(nextWateringEpochDay = 100, todayEpochDay = 100, waterAmountMl = 100)
        assertTrue(status.isThirsty)
        assertEquals(0L, status.daysUntilWatering)
        assertEquals("Durstig · Heute 100 ml", status.homeLabel)
        assertEquals("Heute fällig", status.planLabel)
    }

    @Test
    fun overduePlantIsThirsty() {
        val status = plantStatusInfo(nextWateringEpochDay = 98, todayEpochDay = 100, waterAmountMl = 80)
        assertTrue(status.isThirsty)
        assertEquals(-2L, status.daysUntilWatering)
        assertEquals("Überfällig · Heute 80 ml", status.homeLabel)
        assertEquals("Überfällig · Heute fällig", status.planLabel)
    }

    @Test
    fun plantDueTomorrowIsHappy() {
        val status = plantStatusInfo(nextWateringEpochDay = 101, todayEpochDay = 100, waterAmountMl = 100)
        assertFalse(status.isThirsty)
        assertEquals("Zufrieden · Morgen", status.homeLabel)
        assertEquals("Fällig in 1 Tag", status.planLabel)
    }

    @Test
    fun plantDueLaterShowsRemainingDays() {
        val status = plantStatusInfo(nextWateringEpochDay = 103, todayEpochDay = 100, waterAmountMl = 80)
        assertFalse(status.isThirsty)
        assertEquals("Zufrieden · Noch 3 Tage", status.homeLabel)
        assertEquals("Fällig in 3 Tagen", status.planLabel)
    }

    @Test
    fun wateringWeekStartsOnMondayAndHasSevenDays() {
        val week = wateringWeek(LocalDate.of(2026, 12, 31)) // Thursday
        assertEquals(7, week.size)
        assertEquals(DayOfWeek.MONDAY, week.first().dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 28), week.first())
        assertEquals(DayOfWeek.SUNDAY, week.last().dayOfWeek)
        assertEquals(LocalDate.of(2027, 1, 3), week.last())
    }

    @Test
    fun nextWateringDateLabelCoversAllCases() {
        val today = LocalDate.of(2026, 12, 31).toEpochDay()
        assertEquals("Heute überfällig", nextWateringDateLabel(today - 1, today))
        assertEquals("Heute", nextWateringDateLabel(today, today))
        assertTrue(nextWateringDateLabel(today + 1, today).startsWith("Morgen, 1."))
        val later = nextWateringDateLabel(today + 3, today)
        assertTrue(later.startsWith("Sonntag, 3."))
    }

    @Test
    fun nextWateringUsesAtLeastOneDay() {
        assertEquals(107L, nextWateringEpochDay(100, 7))
        assertEquals(101L, nextWateringEpochDay(100, 0))
        assertEquals(101L, nextWateringEpochDay(100, -5))
    }

    @Test
    fun weekdayAndDayLabelsAreGerman() {
        val date = LocalDate.of(2026, 12, 31)
        assertEquals("Do", shortWeekdayLabel(date))
        assertEquals("31", dayOfMonthLabel(date))
    }

    @Test
    fun vacationPlanListsOnlyPlantsDueWithinTripAndSortsByDueDate() {
        val candidates = listOf(
            WateringCandidate(1, "Brian", "Wohnzimmer", 101, 7, 100),
            WateringCandidate(2, "Freddy", "Büro", 110, 7, 80),
            WateringCandidate(3, "Luna", "Schlafzimmer", 100, 6, 120),
            WateringCandidate(4, "Pia", "Bad", 99, 5, 90),
        )
        val plan = vacationPlan(candidates, todayEpochDay = 100, tripDays = 7)
        assertEquals(listOf(4L, 3L, 1L), plan.map { it.id })
        assertEquals(listOf(-1L, 0L, 1L), plan.map { it.dueInDays })
        assertEquals(120, plan.first { it.id == 3L }.waterAmountMl)
    }

    @Test
    fun vacationPlanCanBeEmpty() {
        val plan = vacationPlan(
            listOf(WateringCandidate(1, "Freddy", "Büro", 110, 7, 80)),
            todayEpochDay = 100,
            tripDays = 7,
        )
        assertTrue(plan.isEmpty())
    }
}
