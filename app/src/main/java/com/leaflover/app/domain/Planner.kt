package com.leaflover.app.domain

import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ReminderEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.data.VacationEntity
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/** One planner entry besides the regular waterings. */
data class PlannerEvent(
    val id: Long,
    val kind: String,
    val title: String,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val plantId: Long? = null,
    val rawNote: String = "",
) {
    val isVacation: Boolean get() = kind == PLANNER_VACATION
    val isNeighbor: Boolean get() = kind == ReminderKind.NEIGHBOR

    fun coversDay(epochDay: Long): Boolean = epochDay in startEpochDay..endEpochDay
}

const val PLANNER_VACATION = "vacation"

/** Maps a reminder kind + raw note to a concrete, meaningful care action (never bare "Erinnerung"). */
fun formatPlannerActionTitle(kind: String, rawNote: String): String {
    val clean = rawNote.trim()
    val lower = clean.lowercase()
    val isGeneric = clean.isEmpty() || lower == "erinnerung" || lower == "ableger" || lower == "pflege"
    if (!isGeneric) return clean

    return when (kind) {
        ReminderKind.CUTTING -> "Abschneidung"
        ReminderKind.TREATMENT -> "Spritzen / Behandlung"
        ReminderKind.PURCHASE -> "Besorgung"
        ReminderKind.NEIGHBOR -> "Netter Nachbar"
        else -> inferCareActionFromText(clean)
    }
}

/** Classifies a German text into a specific plant care action label. */
fun inferCareActionFromText(rawText: String, fallbackKind: String = ReminderKind.SEASONAL): String {
    val lower = rawText.trim().lowercase()
    return when {
        listOf("eintopf", "einpflanz").any { lower.contains(it) } -> "Ableger eintopfen"
        listOf("abschneid", "steckling", "ableger").any { lower.contains(it) } -> "Abschneidung"
        listOf("beschneid", "rückschnitt", "rueckschnitt", "stutz", "trim").any { lower.contains(it) } -> "Beschneidung"
        listOf("abwisch", "staub", "reinig", "duschen", "abdusch").any { lower.contains(it) } -> "Abwischen"
        listOf("düng", "dueng", "nährstoff").any { lower.contains(it) } -> "Düngen"
        listOf("spritz", "einsprüh", "einsprueh", "neem", "nematod", "raubmilb", "schädling").any { lower.contains(it) } -> "Spritzen"
        lower.contains("umtopf") -> "Umtopfen"
        listOf("kauf", "besorg", "bestell").any { lower.contains(it) } -> "Besorgung"
        fallbackKind == ReminderKind.CUTTING -> "Abschneidung"
        fallbackKind == ReminderKind.TREATMENT -> "Spritzen / Behandlung"
        fallbackKind == ReminderKind.PURCHASE -> "Besorgung"
        fallbackKind == ReminderKind.NEIGHBOR -> "Netter Nachbar"
        else -> "Pflegeaufgabe"
    }
}

fun plannerEvents(
    plants: List<PlantEntity>,
    reminders: List<ReminderEntity>,
    vacations: List<VacationEntity>,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<PlannerEvent> {
    val names = plants.associate { it.id to it.nickname }
    val dates = reminders.filter { it.kind != ReminderKind.WATER && it.plantId in names }.map {
        val day = Instant.ofEpochMilli(it.dueAtEpochMs).atZone(zoneId).toLocalDate().toEpochDay()
        val formattedNote = formatPlannerActionTitle(it.kind, it.note)
        val title = if (it.kind == ReminderKind.NEIGHBOR) {
            if (formattedNote.startsWith("Netter Nachbar", ignoreCase = true)) {
                formattedNote
            } else {
                "Netter Nachbar · $formattedNote"
            }
        } else {
            "${names.getValue(it.plantId)} · $formattedNote"
        }
        PlannerEvent(
            id = it.id,
            kind = it.kind,
            title = title,
            startEpochDay = day,
            endEpochDay = day,
            plantId = it.plantId,
            rawNote = it.note,
        )
    }
    val trips = vacations.map {
        PlannerEvent(
            id = it.id,
            kind = PLANNER_VACATION,
            title = "Urlaub",
            startEpochDay = it.startEpochDay,
            endEpochDay = it.endEpochDay,
            rawNote = "Urlaub",
        )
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

/**
 * Mid-vacation neighbor care plan when a vacation lasts longer than at least one plant's
 * watering interval (even after watering the day before departure).
 */
data class VacationNeighborPlan(
    val visitEpochDays: List<Long>,
    val sensitivePlants: List<PlantEntity>,
) {
    val primaryVisitDay: Long get() = visitEpochDays.first()
}

fun vacationNeighborPlan(
    plants: List<PlantEntity>,
    startEpochDay: Long,
    endEpochDay: Long,
): VacationNeighborPlan? {
    val safeEnd = maxOf(startEpochDay, endEpochDay)
    val beforeDepartureDay = startEpochDay - 1L
    val sensitive = plants
        .filter { plant ->
            val interval = maxOf(1, plant.waterIntervalDays).toLong()
            beforeDepartureDay + interval <= safeEnd
        }
        .sortedBy { it.waterIntervalDays }
    if (sensitive.isEmpty()) return null

    val minInterval = maxOf(1, sensitive.minOf { it.waterIntervalDays }).toLong()
    val gapDays = (safeEnd + 1L) - beforeDepartureDay
    val visitsCount = ((gapDays - 1L) / minInterval).coerceIn(1L, 6L).toInt()
    val visitDays = (1..visitsCount)
        .map { idx ->
            (beforeDepartureDay + (gapDays * idx) / (visitsCount + 1L))
                .coerceIn(startEpochDay, safeEnd)
        }
        .distinct()
    return VacationNeighborPlan(
        visitEpochDays = visitDays,
        sensitivePlants = sensitive,
    )
}

/**
 * Other plants whose next watering falls within ±[windowDays] of [targetEpochDay]
 * (excluding [movedPlantId] and plants already scheduled on [targetEpochDay]).
 */
fun nearbyPlantsForReschedule(
    plants: List<PlantEntity>,
    movedPlantId: Long,
    targetEpochDay: Long,
    windowDays: Long = 2L,
): List<PlantEntity> = plants
    .filter { plant ->
        plant.id != movedPlantId &&
            plant.nextWateringEpochDay != targetEpochDay &&
            abs(plant.nextWateringEpochDay - targetEpochDay) <= windowDays
    }
    .sortedWith(
        compareBy<PlantEntity> { abs(it.nextWateringEpochDay - targetEpochDay) }
            .thenBy { it.nextWateringEpochDay }
            .thenBy { it.nickname },
    )

/**
 * Default selected day when opening the Planer tab:
 * - Today if any plant is overdue/due today or any non-vacation event is overdue/today.
 * - Otherwise the earliest upcoming watering day (or upcoming event day).
 */
fun initialPlannerSelectedDay(
    plants: List<PlantEntity>,
    events: List<PlannerEvent>,
    todayEpochDay: Long,
): Long {
    val hasOverdueOrTodayPlant = plants.any { it.nextWateringEpochDay <= todayEpochDay }
    val hasOverdueOrTodayEvent = events.any { !it.isVacation && it.startEpochDay <= todayEpochDay }
    if (hasOverdueOrTodayPlant || hasOverdueOrTodayEvent) return todayEpochDay

    val nextPlantDay = plants.map { it.nextWateringEpochDay }.filter { it >= todayEpochDay }.minOrNull()
    val nextEventDay = events
        .filter { (!it.isVacation && it.startEpochDay >= todayEpochDay) || (it.isVacation && it.endEpochDay >= todayEpochDay) }
        .map { maxOf(it.startEpochDay, todayEpochDay) }
        .minOrNull()

    return listOfNotNull(nextPlantDay, nextEventDay).minOrNull() ?: todayEpochDay
}

const val UPCOMING_HORIZON_DAYS = 365L

/** Unified entry rendered inside the 1-year "Kommende Termine" dialog. */
data class UpcomingScheduleItem(
    val key: String,
    val epochDay: Long,
    val kind: String,
    val title: String,
    val detail: String,
    val isOverdue: Boolean,
    val event: PlannerEvent? = null,
    val plantId: Long? = null,
)

/**
 * Builds the full 1-year chronological list of projected waterings + planner events
 * (cutting, treatment, purchase, vacation, neighbor) for the "Kommende Termine" window.
 */
fun upcomingScheduleEntries(
    plants: List<PlantEntity>,
    events: List<PlannerEvent>,
    vacations: List<VacationEntity>,
    preferredWateringDays: Set<Int>,
    todayEpochDay: Long,
    daysAhead: Long = UPCOMING_HORIZON_DAYS,
): List<UpcomingScheduleItem> {
    val horizonEnd = todayEpochDay + maxOf(1L, daysAhead)
    val items = ArrayList<UpcomingScheduleItem>(64)

    for (plant in plants) {
        val interval = maxOf(1, plant.waterIntervalDays)
        var cursor = plant.nextWateringEpochDay
        var guard = 0
        while (cursor <= horizonEnd && guard++ < 400) {
            val overdue = cursor < todayEpochDay
            val jumpDay = if (overdue) todayEpochDay else cursor
            items.add(
                UpcomingScheduleItem(
                    key = "w:${plant.id}:$cursor",
                    epochDay = jumpDay,
                    kind = ReminderKind.WATER,
                    title = "${plant.nickname} · ${plant.waterAmountMl} ml",
                    detail = plant.room,
                    isOverdue = overdue,
                    plantId = plant.id,
                ),
            )
            val baseForNext = maxOf(cursor, todayEpochDay)
            var next = WateringSchedule.computeNextWateringDay(
                baseEpochDay = baseForNext,
                intervalDays = interval,
                preferredDays = preferredWateringDays,
                vacations = vacations,
                todayEpochDay = todayEpochDay,
            )
            if (next <= cursor) {
                // The pre-vacation slot is already at/behind the cursor (e.g. the plant was
                // moved just before departure). Skip the blocking vacation and continue the
                // projection after the return instead of stopping the one-year list early.
                val blockingVacation = vacations
                    .filter { (it.startEpochDay - 1L) <= cursor && it.endEpochDay > cursor }
                    .maxByOrNull { it.endEpochDay }
                if (blockingVacation != null) {
                    val afterReturn = blockingVacation.endEpochDay + 1L
                    next = WateringSchedule.snapToPreferredDays(
                        targetEpochDay = afterReturn,
                        preferredDays = preferredWateringDays,
                        minEpochDay = maxOf(afterReturn, cursor + 1L),
                    )
                    var skipGuard = 0
                    while (skipGuard++ < 8) {
                        val conflict = vacations.firstOrNull {
                            next in it.startEpochDay..it.endEpochDay
                        } ?: break
                        val nextAfter = conflict.endEpochDay + 1L
                        next = WateringSchedule.snapToPreferredDays(
                            targetEpochDay = nextAfter,
                            preferredDays = preferredWateringDays,
                            minEpochDay = maxOf(nextAfter, cursor + 1L),
                        )
                    }
                    if (next <= cursor) next = afterReturn
                }
            }
            if (next <= cursor) break
            cursor = next
        }
    }

    for (event in events) {
        if (event.isVacation && event.endEpochDay < todayEpochDay) continue
        if (event.startEpochDay > horizonEnd) continue
        val overdue = !event.isVacation && event.endEpochDay < todayEpochDay
        val jumpDay = when {
            overdue -> todayEpochDay
            event.isVacation && event.startEpochDay < todayEpochDay -> todayEpochDay
            else -> event.startEpochDay
        }
        items.add(
            UpcomingScheduleItem(
                key = "e:${event.kind}:${event.id}",
                epochDay = jumpDay,
                kind = event.kind,
                title = event.title,
                detail = if (event.isVacation) "Urlaub" else "",
                isOverdue = overdue,
                event = event,
                plantId = event.plantId,
            ),
        )
    }

    return items.sortedWith(
        compareBy<UpcomingScheduleItem> { !it.isOverdue }
            .thenBy { it.epochDay }
            .thenBy { if (it.kind == ReminderKind.WATER) 1 else 0 }
            .thenBy { it.title },
    )
}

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
