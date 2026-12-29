package com.leaflover.app.domain

import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ReminderEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.data.VacationEntity
import java.time.Instant
import java.time.ZoneId

/** One planner entry besides the regular waterings. */
data class PlannerEvent(
    val id: Long,
    val kind: String,
    val title: String,
    val startEpochDay: Long,
    val endEpochDay: Long,
) {
    val isVacation: Boolean get() = kind == PLANNER_VACATION

    fun coversDay(epochDay: Long): Boolean = epochDay in startEpochDay..endEpochDay
}

const val PLANNER_VACATION = "vacation"

fun plannerEvents(
    plants: List<PlantEntity>,
    reminders: List<ReminderEntity>,
    vacations: List<VacationEntity>,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<PlannerEvent> {
    val names = plants.associate { it.id to it.nickname }
    val dates = reminders.filter { it.kind != ReminderKind.WATER && it.plantId in names }.map {
        val day = Instant.ofEpochMilli(it.dueAtEpochMs).atZone(zoneId).toLocalDate().toEpochDay()
        PlannerEvent(
            id = it.id,
            kind = it.kind,
            title = "${names.getValue(it.plantId)} · ${it.note.ifBlank { "Erinnerung" }}",
            startEpochDay = day,
            endEpochDay = day,
        )
    }
    val trips = vacations.map {
        PlannerEvent(it.id, PLANNER_VACATION, "Urlaub", it.startEpochDay, it.endEpochDay)
    }
    return (dates + trips).sortedBy { it.startEpochDay }
}

/** True on the next watering day and on every regular one after it. */
fun isWateringDay(plant: PlantEntity, epochDay: Long): Boolean {
    val distance = epochDay - plant.nextWateringEpochDay
    return distance >= 0 && distance % maxOf(1, plant.waterIntervalDays) == 0L
}

/** Plants whose next watering falls before or into the trip. */
fun plantsThirstyDuring(plants: List<PlantEntity>, endEpochDay: Long): List<PlantEntity> =
    plants.filter { it.nextWateringEpochDay <= endEpochDay }.sortedBy { it.nextWateringEpochDay }

/** Next watering after the interval was changed from [oldInterval] to [newInterval]. */
fun rescheduledWateringDay(
    nextWateringEpochDay: Long,
    lastWateredEpochDay: Long?,
    oldInterval: Int,
    newInterval: Int,
    todayEpochDay: Long,
): Long {
    val base = lastWateredEpochDay ?: (nextWateringEpochDay - oldInterval)
    return maxOf(base + newInterval, todayEpochDay)
}

const val WATER_STEP_ML = 50

/** Rounds to the slider's 50 ml steps, at least one step. */
fun roundToWaterStep(ml: Int): Int =
    maxOf(WATER_STEP_ML, (ml + WATER_STEP_ML / 2) / WATER_STEP_ML * WATER_STEP_ML)

/** Two weeks before the treatment, but never in the past. */
fun purchaseReminderDay(treatmentEpochDay: Long, todayEpochDay: Long): Long =
    maxOf(todayEpochDay, treatmentEpochDay - 14)

const val UPCOMING_DAYS = 14L

/** Upcoming entries (overdue ones and the next 14 days) and the ones after that. */
fun splitUpcoming(events: List<PlannerEvent>, todayEpochDay: Long): Pair<List<PlannerEvent>, List<PlannerEvent>> {
    val open = events.filter { !it.isVacation || it.endEpochDay >= todayEpochDay }
    return open.partition { it.startEpochDay <= todayEpochDay + UPCOMING_DAYS }
}
