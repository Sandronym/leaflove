package com.leaflover.app

import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.WateringCandidate
import com.leaflover.app.domain.dayOfMonthLabel
import com.leaflover.app.domain.defaultSnoozeTargetEpochMs
import com.leaflover.app.domain.nextWateringDateLabel
import com.leaflover.app.domain.nextWateringEpochDay
import com.leaflover.app.domain.plantStatusInfo
import com.leaflover.app.domain.plantsDueOnDate
import com.leaflover.app.domain.shortWateringDateLabel
import com.leaflover.app.domain.shortWeekdayLabel
import com.leaflover.app.domain.vacationPlan
import com.leaflover.app.domain.wateringCalendarDays
import com.leaflover.app.domain.wateringScheduleTimeLabel
import com.leaflover.app.domain.wateringWeek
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

    @Test
    fun calendarCoversOneWeekBackAndTwoWeeksAhead() {
        val today = LocalDate.of(2026, 12, 28)
        val days = wateringCalendarDays(today)
        assertEquals(21, days.size)
        assertEquals(today.minusDays(7), days.first())
        assertEquals(today, days[7])
        assertEquals(today.plusDays(13), days.last())
        assertEquals(days.size, days.map { it.toEpochDay() }.toSet().size)
    }

    @Test
    fun plantsDueOnDateShowsOverdueOnTodayAndExactMatchesElsewhere() {
        val today = 100L
        val overdue = plant(id = 1, nextWatering = 98)
        val dueToday = plant(id = 2, nextWatering = 100)
        val tomorrow = plant(id = 3, nextWatering = 101)
        val later = plant(id = 4, nextWatering = 105)
        val plants = listOf(overdue, dueToday, tomorrow, later)

        assertEquals(
            listOf(1L, 2L),
            plantsDueOnDate(plants, selectedEpochDay = today, todayEpochDay = today).map { it.id },
        )
        assertEquals(
            listOf(3L),
            plantsDueOnDate(plants, selectedEpochDay = 101, todayEpochDay = today).map { it.id },
        )
        assertEquals(
            emptyList<Long>(),
            plantsDueOnDate(plants, selectedEpochDay = 99, todayEpochDay = today).map { it.id },
        )
    }

    private fun plant(id: Long, nextWatering: Long): PlantEntity = PlantEntity(
        id = id,
        nickname = "Pflanze $id",
        scientificName = "Monstera deliciosa",
        room = "Wohnzimmer",
        waterAmountMl = 100,
        waterIntervalDays = 7,
        potType = "Ton",
        toxicToPets = true,
        light = "Hell",
        substrate = "Aroid-Mix",
        fertilizeDays = 14,
        imageRes = "plant_monstera",
        heroImageRes = "plant_monstera",
        nextWateringEpochDay = nextWatering,
        ownYear = 2025,
        createdAtEpochMs = 0L,
    )

    @Test
    fun effectiveWateringDayUsesPostponedReminder() {
        val zone = java.time.ZoneId.of("Europe/Berlin")
        fun ms(value: String) = java.time.Instant.parse(value).toEpochMilli()
        val day = LocalDate.of(2026, 12, 28).toEpochDay()
        val effective = com.leaflover.app.domain.effectiveWateringEpochDay(day, null, zone)
        assertEquals(day, effective)
        // 23:30 UTC is already the next day in Berlin.
        assertEquals(
            day + 1,
            com.leaflover.app.domain.effectiveWateringEpochDay(day, ms("2026-12-28T23:30:00Z"), zone),
        )
        assertEquals(
            day,
            com.leaflover.app.domain.effectiveWateringEpochDay(day, ms("2026-12-20T10:00:00Z"), zone),
        )
    }

    @Test
    fun shortWateringDateLabelUsesAustrianCompactFormat() {
        val jan22 = LocalDate.of(2026, 1, 22).toEpochDay() // Thursday
        assertEquals("Do. 22. Jän.", shortWateringDateLabel(jan22))
        val mar3 = LocalDate.of(2026, 3, 3).toEpochDay() // Tuesday
        assertEquals("Di. 3. Mär.", shortWateringDateLabel(mar3))
    }

    @Test
    fun wateringScheduleTimeLabelFormatsTodayTomorrowAndFuture() {
        val zone = java.time.ZoneId.of("Europe/Vienna")
        val today = LocalDate.of(2026, 1, 20)
        val todayMs = today.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val tomorrowMs = today.plusDays(1).atTime(9, 30).atZone(zone).toInstant().toEpochMilli()
        val laterMs = today.plusDays(2).atTime(14, 15).atZone(zone).toInstant().toEpochMilli()

        assertEquals("Heute · 18:00", wateringScheduleTimeLabel(todayMs, today.toEpochDay(), zone))
        assertEquals("Morgen · 09:30", wateringScheduleTimeLabel(tomorrowMs, today.toEpochDay(), zone))
        assertEquals("Do. 22. Jän. · 14:15", wateringScheduleTimeLabel(laterMs, today.toEpochDay(), zone))
    }

    @Test
    fun defaultSnoozeTargetDefaultsToOneDayLaterSameTimeRoundedToFiveMinutes() {
        val zone = java.time.ZoneId.of("Europe/Vienna")
        val today = LocalDate.of(2026, 1, 20)
        val nowMs = today.atTime(10, 12).atZone(zone).toInstant().toEpochMilli()
        val dueMs = today.atTime(18, 17).atZone(zone).toInstant().toEpochMilli()

        val target = java.time.Instant.ofEpochMilli(
            defaultSnoozeTargetEpochMs(dueMs, nowMs, zone),
        ).atZone(zone)

        assertEquals(LocalDate.of(2026, 1, 21), target.toLocalDate())
        assertEquals(18, target.hour)
        assertEquals(15, target.minute)
    }
}
