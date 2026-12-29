package com.leaflover.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class PlantStatusInfo(
    val daysUntilWatering: Long,
    val isThirsty: Boolean,
    val homeLabel: String,
    val planLabel: String,
)

fun plantStatusInfo(
    nextWateringEpochDay: Long,
    todayEpochDay: Long,
    waterAmountMl: Int,
): PlantStatusInfo {
    val days = nextWateringEpochDay - todayEpochDay
    return when {
        days < 0 -> PlantStatusInfo(
            daysUntilWatering = days,
            isThirsty = true,
            homeLabel = "Überfällig · Heute $waterAmountMl ml",
            planLabel = "Überfällig · Heute fällig",
        )
        days == 0L -> PlantStatusInfo(
            daysUntilWatering = 0,
            isThirsty = true,
            homeLabel = "Durstig · Heute $waterAmountMl ml",
            planLabel = "Heute fällig",
        )
        days == 1L -> PlantStatusInfo(
            daysUntilWatering = 1,
            isThirsty = false,
            homeLabel = "Zufrieden · Morgen",
            planLabel = "Fällig in 1 Tag",
        )
        else -> PlantStatusInfo(
            daysUntilWatering = days,
            isThirsty = false,
            homeLabel = "Zufrieden · Noch $days Tage",
            planLabel = "Fällig in $days Tagen",
        )
    }
}

fun wateringWeek(today: LocalDate): List<LocalDate> {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (0L..6L).map { monday.plusDays(it) }
}

/** Horizontally slidable calendar window around today (one week back, two weeks ahead). */
fun wateringCalendarDays(
    today: LocalDate,
    daysBack: Long = 7,
    daysAhead: Long = 13,
): List<LocalDate> = (-daysBack..daysAhead).map { today.plusDays(it) }

/** Normalises a selected day so past overdue plants still show up on "today". */
fun plantsDueOnDate(
    plants: List<com.leaflover.app.data.PlantEntity>,
    selectedEpochDay: Long,
    todayEpochDay: Long,
): List<com.leaflover.app.data.PlantEntity> {
    return plants.filter { plant ->
        val due = plant.nextWateringEpochDay
        if (selectedEpochDay == todayEpochDay) {
            due <= todayEpochDay
        } else {
            selectedEpochDay > todayEpochDay && isWateringDay(plant, selectedEpochDay)
        }
    }
}

fun nextWateringDateLabel(nextWateringEpochDay: Long, todayEpochDay: Long): String {
    val days = nextWateringEpochDay - todayEpochDay
    val date = LocalDate.ofEpochDay(nextWateringEpochDay)
    val formatter = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)
    return when {
        days < 0 -> "Heute überfällig"
        days == 0L -> "Heute"
        days == 1L -> "Morgen, ${date.format(formatter)}"
        else -> {
            val weekday = date.format(DateTimeFormatter.ofPattern("EEEE", Locale.GERMAN))
            "$weekday, ${date.format(formatter)}"
        }
    }
}

fun nextWateringEpochDay(todayEpochDay: Long, intervalDays: Int): Long {
    return todayEpochDay + maxOf(1, intervalDays).toLong()
}

/** Next watering day including a postponed reminder. */
fun effectiveWateringEpochDay(
    nextWateringEpochDay: Long,
    snoozedUntilEpochMs: Long?,
    zoneId: ZoneId,
): Long {
    val snoozedDay = snoozedUntilEpochMs?.let {
        Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate().toEpochDay()
    }
    return maxOf(nextWateringEpochDay, snoozedDay ?: nextWateringEpochDay)
}

/** Short weekday label for the week strip, e.g. "Mo". */
fun shortWeekdayLabel(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("EE", Locale.GERMAN)).trimEnd('.')

fun dayOfMonthLabel(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("dd", Locale.GERMAN))

data class WateringCandidate(
    val id: Long,
    val nickname: String,
    val room: String,
    val nextWateringEpochDay: Long,
    val intervalDays: Int,
    val waterAmountMl: Int,
)

data class VacationItem(
    val id: Long,
    val nickname: String,
    val room: String,
    val dueInDays: Long,
    val intervalDays: Int,
    val waterAmountMl: Int,
)

/**
 * Plants that will be thirsty within [tripDays]. Negative [VacationItem.dueInDays]
 * means the plant is already overdue.
 */
fun vacationPlan(
    candidates: List<WateringCandidate>,
    todayEpochDay: Long,
    tripDays: Int = 7,
): List<VacationItem> {
    return candidates
        .map {
            VacationItem(
                id = it.id,
                nickname = it.nickname,
                room = it.room,
                dueInDays = it.nextWateringEpochDay - todayEpochDay,
                intervalDays = it.intervalDays,
                waterAmountMl = it.waterAmountMl,
            )
        }
        .filter { it.dueInDays <= tripDays }
        .sortedBy { it.dueInDays }
}
