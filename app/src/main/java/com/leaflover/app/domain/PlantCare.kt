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
            homeLabel = wateringCountdownLabel(1),
            planLabel = "Fällig in 1 Tag",
        )
        else -> PlantStatusInfo(
            daysUntilWatering = days,
            isThirsty = false,
            homeLabel = wateringCountdownLabel(days),
            planLabel = "Fällig in $days Tagen",
        )
    }
}

/** Unified countdown wording for non-thirsty plants ("💧 Gießen in x Tagen"). */
fun wateringCountdownLabel(daysUntilWatering: Long): String =
    if (daysUntilWatering == 1L) {
        "💧 Gießen in 1 Tag"
    } else {
        "💧 Gießen in ${daysUntilWatering.coerceAtLeast(1L)} Tagen"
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
    preferredWateringDays: Set<Int> = emptySet(),
    vacations: List<com.leaflover.app.data.VacationEntity> = emptyList(),
): List<com.leaflover.app.data.PlantEntity> {
    return plants.filter { plant ->
        val due = plant.nextWateringEpochDay
        if (selectedEpochDay == todayEpochDay) {
            due <= todayEpochDay
        } else {
            selectedEpochDay > todayEpochDay && WateringSchedule.isScheduledWateringDay(
                plant = plant,
                epochDay = selectedEpochDay,
                preferredDays = preferredWateringDays,
                vacations = vacations,
                todayEpochDay = todayEpochDay,
            )
        }
    }
}

private val FMT_DAY_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)
private val FMT_FULL_WEEKDAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", Locale.GERMAN)

private val SHORT_WEEKDAYS_NO_DOT = arrayOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

fun nextWateringDateLabel(nextWateringEpochDay: Long, todayEpochDay: Long): String {
    val days = nextWateringEpochDay - todayEpochDay
    val date = LocalDate.ofEpochDay(nextWateringEpochDay)
    return when {
        days < 0 -> "Heute überfällig"
        days == 0L -> "Heute"
        days == 1L -> "Morgen, ${date.format(FMT_DAY_MONTH)}"
        else -> {
            val weekday = date.format(FMT_FULL_WEEKDAY)
            "$weekday, ${date.format(FMT_DAY_MONTH)}"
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

/** Short weekday label for the week strip, e.g. "Mo" (zero DateTimeFormatter allocation). */
fun shortWeekdayLabel(date: LocalDate): String =
    SHORT_WEEKDAYS_NO_DOT[(date.dayOfWeek.value - 1).coerceIn(0, 6)]

/** Two-digit day-of-month label, e.g. "07" (zero DateTimeFormatter allocation). */
fun dayOfMonthLabel(date: LocalDate): String {
    val d = date.dayOfMonth
    return if (d < 10) "0$d" else d.toString()
}

private val SHORT_WEEKDAYS_AT = mapOf(
    DayOfWeek.MONDAY to "Mo.",
    DayOfWeek.TUESDAY to "Di.",
    DayOfWeek.WEDNESDAY to "Mi.",
    DayOfWeek.THURSDAY to "Do.",
    DayOfWeek.FRIDAY to "Fr.",
    DayOfWeek.SATURDAY to "Sa.",
    DayOfWeek.SUNDAY to "So.",
)

private val SHORT_MONTHS_AT = listOf(
    "Jän.", "Feb.", "Mär.", "Apr.", "Mai", "Jun.",
    "Jul.", "Aug.", "Sep.", "Okt.", "Nov.", "Dez.",
)

/** Compact Austrian/German date format requested for plant detail: e.g. "Di. 22. Jän.". */
fun shortWateringDateLabel(epochDay: Long): String {
    val date = LocalDate.ofEpochDay(epochDay)
    val weekday = SHORT_WEEKDAYS_AT[date.dayOfWeek] ?: shortWeekdayLabel(date) + "."
    val month = SHORT_MONTHS_AT[(date.monthValue - 1).coerceIn(0, 11)]
    return "$weekday ${date.dayOfMonth}. $month"
}

/** Non-clickable watering time label on Planer cards, e.g. "Heute · 18:00" or "Di. 22. Jän. · 18:00". */
fun wateringScheduleTimeLabel(
    dueAtEpochMs: Long,
    todayEpochDay: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val zdt = Instant.ofEpochMilli(dueAtEpochMs).atZone(zoneId)
    val day = zdt.toLocalDate().toEpochDay()
    val time = String.format(Locale.GERMAN, "%02d:%02d", zdt.hour, zdt.minute)
    return when {
        day == todayEpochDay -> "Heute · $time"
        day == todayEpochDay + 1 -> "Morgen · $time"
        else -> "${shortWateringDateLabel(day)} · $time"
    }
}

/** Default target for Planer "Erinnern": same time of day, one day later (snapped to 5-min wheel steps). */
fun defaultSnoozeTargetEpochMs(
    currentDueAtEpochMs: Long?,
    nowEpochMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): Long {
    val nowZdt = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
    val dueZdt = currentDueAtEpochMs?.let { Instant.ofEpochMilli(it).atZone(zoneId) }
    val baseTime = dueZdt?.toLocalTime() ?: nowZdt.toLocalTime()
    val roundedTotalMinutes = ((baseTime.hour * 60 + baseTime.minute + 2) / 5) * 5
    val extraDay = if (roundedTotalMinutes >= 24 * 60) 1L else 0L
    val hour = (roundedTotalMinutes / 60) % 24
    val minute = roundedTotalMinutes % 60
    val baseDate = maxOf(nowZdt.toLocalDate(), dueZdt?.toLocalDate() ?: nowZdt.toLocalDate())
    return baseDate
        .plusDays(1L + extraDay)
        .atTime(hour, minute)
        .atZone(zoneId)
        .toInstant()
        .toEpochMilli()
}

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
