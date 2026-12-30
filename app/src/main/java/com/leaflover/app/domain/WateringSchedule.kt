package com.leaflover.app.domain

import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.VacationEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/**
 * Watering-day snapping ("Gießtage") and vacation-blocking logic.
 *
 * - Regular waterings and cutting/ableger reminders snap to the closest preferred
 *   weekday (e.g. Monday & Thursday) and avoid falling inside a vacation window by
 *   blocking just before departure (or right after return if departure already passed).
 * - Medical/pest treatments (`ReminderKind.TREATMENT`) are NEVER snapped so exact
 *   treatment schedules stay precise on single days.
 */
object WateringSchedule {

    private val DAY_LABELS_SHORT = mapOf(
        1 to "Mo",
        2 to "Di",
        3 to "Mi",
        4 to "Do",
        5 to "Fr",
        6 to "Sa",
        7 to "So",
    )

    private val DAY_KEYWORDS = listOf(
        1 to listOf("montag", "montags"),
        2 to listOf("dienstag", "dienstags"),
        3 to listOf("mittwoch", "mittwochs"),
        4 to listOf("donnerstag", "donnerstags"),
        5 to listOf("freitag", "freitags"),
        6 to listOf("samstag", "samstags", "sonnabend"),
        7 to listOf("sonntag", "sonntags"),
    )

    fun shortLabel(isoDayOfWeek: Int): String = DAY_LABELS_SHORT[isoDayOfWeek] ?: ""

    fun formatDaysSummary(preferredDays: Set<Int>): String {
        val sorted = preferredDays.filter { it in 1..7 }.sorted()
        if (sorted.isEmpty()) return "Flexibel (alle Tage)"
        return sorted.joinToString(", ") { shortLabel(it) }
    }

    fun encodeDays(days: Set<Int>): String =
        days.filter { it in 1..7 }.sorted().joinToString(",")

    fun decodeDays(raw: String?): Set<Int> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
    }

    /**
     * Snaps [targetEpochDay] to the closest day whose ISO weekday (1=Mon..7=Sun) is in
     * [preferredDays], respecting [minEpochDay]. On equal distance, prefers the earlier
     * day (so plants don't dry out too long) unless that falls before [minEpochDay].
     */
    fun snapToPreferredDays(
        targetEpochDay: Long,
        preferredDays: Set<Int>,
        minEpochDay: Long = Long.MIN_VALUE,
    ): Long {
        val valid = preferredDays.filter { it in 1..7 }.toSet()
        if (valid.isEmpty()) return maxOf(targetEpochDay, minEpochDay)

        val clamped = maxOf(targetEpochDay, minEpochDay)
        val clampedDow = LocalDate.ofEpochDay(clamped).dayOfWeek.value
        if (clampedDow in valid) return clamped

        for (delta in 1..6) {
            val earlier = clamped - delta
            if (earlier >= minEpochDay && LocalDate.ofEpochDay(earlier).dayOfWeek.value in valid) {
                return earlier
            }
            val later = clamped + delta
            if (LocalDate.ofEpochDay(later).dayOfWeek.value in valid) {
                return later
            }
        }
        return clamped
    }

    /**
     * If [targetEpochDay] lands inside a vacation `[start..end]`, shifts it to a blocked
     * day right before departure (`start - 1`, snapped backward to a preferred day if
     * still >= [todayEpochDay]); if departure has already passed, shifts right after
     * return (`end + 1`, snapped forward to a preferred day).
     */
    fun blockAroundVacations(
        targetEpochDay: Long,
        vacations: List<VacationEntity>,
        preferredDays: Set<Int>,
        todayEpochDay: Long,
    ): Long {
        if (vacations.isEmpty()) return targetEpochDay
        val valid = preferredDays.filter { it in 1..7 }.toSet()
        var day = targetEpochDay
        var guard = 0
        while (guard++ < 8) {
            val conflict = vacations.firstOrNull { day in it.startEpochDay..it.endEpochDay } ?: break
            val beforeDay = conflict.startEpochDay - 1L
            if (beforeDay >= todayEpochDay) {
                day = if (valid.isEmpty()) {
                    beforeDay
                } else {
                    findNearestOnOrBefore(beforeDay, valid, todayEpochDay) ?: beforeDay
                }
            } else {
                val afterDay = conflict.endEpochDay + 1L
                day = if (valid.isEmpty()) {
                    afterDay
                } else {
                    findNearestOnOrAfter(afterDay, valid)
                }
            }
        }
        return day
    }

    private fun findNearestOnOrBefore(startDay: Long, validDays: Set<Int>, minDay: Long): Long? {
        for (delta in 0L..6L) {
            val candidate = startDay - delta
            if (candidate < minDay) return null
            if (LocalDate.ofEpochDay(candidate).dayOfWeek.value in validDays) return candidate
        }
        return null
    }

    private fun findNearestOnOrAfter(startDay: Long, validDays: Set<Int>): Long {
        for (delta in 0L..6L) {
            val candidate = startDay + delta
            if (LocalDate.ofEpochDay(candidate).dayOfWeek.value in validDays) return candidate
        }
        return startDay
    }

    /** Full next watering day calculation combining interval + preferred days + vacation blocking. */
    fun computeNextWateringDay(
        baseEpochDay: Long,
        intervalDays: Int,
        preferredDays: Set<Int>,
        vacations: List<VacationEntity>,
        todayEpochDay: Long,
    ): Long {
        val raw = baseEpochDay + maxOf(1, intervalDays).toLong()
        val snapped = snapToPreferredDays(
            targetEpochDay = raw,
            preferredDays = preferredDays,
            minEpochDay = maxOf(baseEpochDay + 1L, todayEpochDay),
        )
        return blockAroundVacations(
            targetEpochDay = snapped,
            vacations = vacations,
            preferredDays = preferredDays,
            todayEpochDay = todayEpochDay,
        )
    }

    /** Snaps an existing plant's scheduled day when watering days or vacations change. */
    fun reblockExistingDay(
        currentTargetDay: Long,
        preferredDays: Set<Int>,
        vacations: List<VacationEntity>,
        todayEpochDay: Long,
    ): Long {
        val snapped = snapToPreferredDays(
            targetEpochDay = currentTargetDay,
            preferredDays = preferredDays,
            minEpochDay = todayEpochDay,
        )
        return blockAroundVacations(
            targetEpochDay = snapped,
            vacations = vacations,
            preferredDays = preferredDays,
            todayEpochDay = todayEpochDay,
        )
    }

    /**
     * Projects future watering days for calendar display so dots align with preferred
     * watering days and vacation blocking.
     */
    fun isScheduledWateringDay(
        plant: PlantEntity,
        epochDay: Long,
        preferredDays: Set<Int>,
        vacations: List<VacationEntity>,
        todayEpochDay: Long,
    ): Boolean {
        if (epochDay < plant.nextWateringEpochDay) return false
        if (preferredDays.isEmpty() && vacations.isEmpty()) {
            return isWateringDay(plant, epochDay)
        }
        val interval = maxOf(1, plant.waterIntervalDays)
        var cursor = plant.nextWateringEpochDay
        if (cursor == epochDay) return true
        var steps = 0
        while (cursor < epochDay && steps++ < 120) {
            val next = computeNextWateringDay(
                baseEpochDay = cursor,
                intervalDays = interval,
                preferredDays = preferredDays,
                vacations = vacations,
                todayEpochDay = todayEpochDay,
            )
            if (next <= cursor) break
            cursor = next
            if (cursor == epochDay) return true
        }
        return false
    }

    /**
     * Precomputes the exact set of epoch days in `[todayEpochDay..endEpochDay]` on which at least
     * one plant is due for watering. Runs in O(plants × occurrences) ONCE instead of recomputing
     * per calendar cell on every scroll frame.
     */
    fun collectScheduledDays(
        plants: List<PlantEntity>,
        todayEpochDay: Long,
        endEpochDay: Long,
        preferredDays: Set<Int> = emptySet(),
        vacations: List<VacationEntity> = emptyList(),
    ): Set<Long> {
        if (plants.isEmpty() || endEpochDay < todayEpochDay) return emptySet()
        val result = HashSet<Long>(256)
        val hasRules = preferredDays.isNotEmpty() || vacations.isNotEmpty()
        for (plant in plants) {
            val due = plant.nextWateringEpochDay
            if (due <= todayEpochDay) {
                result.add(todayEpochDay)
            }
            val interval = maxOf(1, plant.waterIntervalDays).toLong()
            if (!hasRules) {
                var day = if (due < todayEpochDay) {
                    // Advance past today to the first scheduled occurrence after today
                    val delta = todayEpochDay - due
                    due + ((delta / interval) + 1L) * interval
                } else {
                    due
                }
                while (day <= endEpochDay) {
                    if (day >= todayEpochDay) result.add(day)
                    day += interval
                }
            } else {
                var cursor = due
                if (cursor in todayEpochDay..endEpochDay) {
                    result.add(cursor)
                }
                var steps = 0
                while (cursor < endEpochDay && steps++ < 220) {
                    val next = computeNextWateringDay(
                        baseEpochDay = cursor,
                        intervalDays = interval.toInt(),
                        preferredDays = preferredDays,
                        vacations = vacations,
                        todayEpochDay = todayEpochDay,
                    )
                    if (next <= cursor) break
                    cursor = next
                    if (cursor in todayEpochDay..endEpochDay) {
                        result.add(cursor)
                    }
                }
            }
        }
        return result
    }

    /**
     * Parses German chat intent for setting preferred watering days, e.g.
     * "ich gieße immer am liebsten am Montag" or "Gießtage Montag und Donnerstag".
     * Returns null if the message does not ask to set watering days, or a Set (possibly empty to reset).
     */
    fun parseWateringDaysIntent(rawText: String): Set<Int>? {
        val lower = rawText.trim().lowercase(Locale.GERMAN)
        if (lower.isEmpty()) return null
        val hasWaterCue = listOf(
            "gieß", "giess", "wässer", "waesser", "gießtag", "giesstag",
        ).any { lower.contains(it) }
        if (!hasWaterCue) return null

        val hasResetCue = listOf(
            "flexibel", "alle tage", "keine festen", "gießtage zurücksetzen", "giesstage zuruecksetzen", "gießtage löschen",
        ).any { lower.contains(it) }
        if (hasResetCue) return emptySet()

        val hasPreferenceCue = listOf(
            "immer", "am liebsten", "gießtag", "giesstag", "nur am", "nur an", "festleg", "stell", "definiere", "jeden ",
        ).any { lower.contains(it) }
        if (!hasPreferenceCue) return null

        val found = buildSet {
            DAY_KEYWORDS.forEach { (iso, words) ->
                if (words.any { w -> Regex("\\b$w\\b").containsMatchIn(lower) }) {
                    add(iso)
                }
            }
        }
        return found.takeIf { it.isNotEmpty() }
    }

    /** Formats interval label: "ca. alle 10 T." when watering-day snapping is active. */
    fun intervalChipLabel(intervalDays: Int, hasPreferredDays: Boolean): String =
        if (hasPreferredDays) "ca. alle $intervalDays T." else "alle $intervalDays T."

    fun intervalFullLabel(intervalDays: Int, hasPreferredDays: Boolean): String =
        if (hasPreferredDays) "ca. alle $intervalDays Tage" else "alle $intervalDays Tage"
}

/** Deterministic offline botanical toxicity hint for common houseplant genera. */
object ToxicityKnowledge {
    private val TOXIC_GENERA = mapOf(
        "monstera" to "Enthält Calciumoxalat – giftig für Katzen & Hunde.",
        "epipremnum" to "Efeutute ist giftig für Katzen, Hunde & Kleintiere.",
        "scindapsus" to "Enthält Calciumoxalat – giftig für Haustiere.",
        "philodendron" to "Giftig für Katzen & Hunde (Calciumoxalat).",
        "dieffenbachia" to "Stark reizend & giftig für Haustiere und Kinder.",
        "spathiphyllum" to "Einblatt ist giftig für Katzen & Hunde.",
        "zamioculcas" to "Glücksfeder enthält reizende Oxalate – giftig für Tiere.",
        "ficus" to "Milchsaft ist reizend und giftig für Haustiere.",
        "alocasia" to "Giftig für Katzen & Hunde (Calciumoxalat).",
        "anthurium" to "Flamingoblume ist giftig für Katzen & Hunde.",
        "dracaena" to "Drachenbaum enthält Saponine – giftig für Katzen & Hunde.",
        "sansevieria" to "Bogenhanf ist giftig für Katzen & Hunde.",
        "hedera" to "Efeu ist giftig für Haustiere.",
        "syngonium" to "Purpurtute ist giftig für Katzen & Hunde.",
        "aglaonema" to "Kolbenfaden ist giftig für Katzen & Hunde.",
        "euphorbia" to "Milchsaft ist giftig und hautreizend.",
        "aloe" to "Aloe-Rinde (Aloin) ist für Katzen & Hunde giftig.",
        "lilium" to "Lilien sind hochgiftig für Katzen!",
        "cyclamen" to "Alpenveilchen ist giftig für Haustiere.",
        "schefflera" to "Strahlenaralie ist giftig für Katzen & Hunde.",
        "strelitzia" to "Leicht giftig für Katzen & Hunde.",
    )

    private val SAFE_GENERA = mapOf(
        "calathea" to "Korbmarante gilt als tierfreundlich & ungiftig.",
        "goeppertia" to "Korbmarante gilt als tierfreundlich & ungiftig.",
        "maranta" to "Pfeilwurz gilt als ungiftig für Haustiere.",
        "pilea" to "Ufopflanze gilt als ungiftig für Katzen & Hunde.",
        "chlorophytum" to "Grünlilie gilt als ungiftig für Haustiere.",
        "peperomia" to "Zwergpfeffer gilt als tierfreundlich.",
        "nephrolepis" to "Schwertfarn gilt als ungiftig für Haustiere.",
        "phalaenopsis" to "Schmetterlingsorchidee gilt als ungiftig für Haustiere.",
        "chamaedorea" to "Bergpalme gilt als tierfreundlich.",
        "beaucarnea" to "Elefantenfuß gilt als ungiftig für Haustiere.",
        "pachira" to "Glückskastanie gilt als tierfreundlich.",
        "haworthia" to "Gilt als ungiftig für Katzen & Hunde.",
        "saintpaulia" to "Usambaraveilchen gilt als tierfreundlich.",
        "howea" to "Kentiapalme gilt als ungiftig für Haustiere.",
        "asplenium" to "Nestfarn gilt als tierfreundlich.",
    )

    fun estimateToxicity(scientificName: String): CareSuggestion? {
        val genus = normalizeGenus(scientificName)
        if (genus.isBlank()) return null
        TOXIC_GENERA[genus]?.let { return CareSuggestion(value = "true", reason = it) }
        SAFE_GENERA[genus]?.let { return CareSuggestion(value = "false", reason = it) }
        return null
    }
}
