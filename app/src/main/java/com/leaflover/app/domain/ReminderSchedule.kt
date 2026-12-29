package com.leaflover.app.domain

import com.leaflover.app.data.ReminderEntity
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

const val QUIET_HOURS_START = 22
const val QUIET_HOURS_END = 7

/** True when [epochMs] falls inside the quiet-hours window (22:00–07:00 local time). */
fun isInQuietHours(
    epochMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): Boolean {
    val hour = Instant.ofEpochMilli(epochMs).atZone(zoneId).hour
    return hour >= QUIET_HOURS_START || hour < QUIET_HOURS_END
}

/** Shifts timestamps inside quiet hours (22:00–07:00) forward to the next 07:00. */
fun adjustForQuietHours(
    epochMs: Long,
    quietHoursEnabled: Boolean,
    zoneId: ZoneId = ZoneId.systemDefault(),
): Long {
    if (!quietHoursEnabled) return epochMs
    val zoned = Instant.ofEpochMilli(epochMs).atZone(zoneId)
    val hour = zoned.hour
    return when {
        hour >= QUIET_HOURS_START -> zoned.toLocalDate()
            .plusDays(1)
            .atTime(LocalTime.of(QUIET_HOURS_END, 0))
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
        hour < QUIET_HOURS_END -> zoned.toLocalDate()
            .atTime(LocalTime.of(QUIET_HOURS_END, 0))
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
        else -> epochMs
    }
}

/** Unique notification key for a reminder at a specific due timestamp (resets when rescheduled). */
fun reminderNotificationKey(reminderId: Long, dueAtEpochMs: Long): String =
    "$reminderId:$dueAtEpochMs"

/**
 * Returns enabled reminders that are due at [nowMs] and have not yet been notified.
 * During active quiet hours, returns an empty list so notifications wait until 07:00.
 */
fun dueUnnotifiedReminders(
    reminders: List<ReminderEntity>,
    nowMs: Long,
    notifiedKeys: Set<String>,
    quietHoursEnabled: Boolean,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<ReminderEntity> {
    if (quietHoursEnabled && isInQuietHours(nowMs, zoneId)) return emptyList()
    return reminders
        .filter { reminder ->
            reminder.enabled &&
                reminderNotificationKey(reminder.id, reminder.dueAtEpochMs) !in notifiedKeys &&
                adjustForQuietHours(reminder.dueAtEpochMs, quietHoursEnabled, zoneId) <= nowMs
        }
        .sortedBy { it.dueAtEpochMs }
}

/**
 * Computes the next trigger timestamp (in epoch ms) for AlarmManager, or null if no future alarm is needed.
 * Overdue unnotified reminders during quiet hours are scheduled for 07:00; overdue reminders during daytime
 * are skipped unless [includeOverdueNow] is true so AlarmManager never busy-loops in the past.
 */
fun nextAlarmTriggerEpochMs(
    reminders: List<ReminderEntity>,
    nowMs: Long,
    notifiedKeys: Set<String>,
    quietHoursEnabled: Boolean,
    zoneId: ZoneId = ZoneId.systemDefault(),
    includeOverdueNow: Boolean = false,
): Long? {
    val inQuietNow = quietHoursEnabled && isInQuietHours(nowMs, zoneId)
    val quietEndMs = if (inQuietNow) adjustForQuietHours(nowMs, true, zoneId) else nowMs
    return reminders
        .asSequence()
        .filter { it.enabled && reminderNotificationKey(it.id, it.dueAtEpochMs) !in notifiedKeys }
        .mapNotNull { reminder ->
            val adjusted = adjustForQuietHours(reminder.dueAtEpochMs, quietHoursEnabled, zoneId)
            when {
                adjusted > nowMs -> adjusted
                inQuietNow -> quietEndMs
                includeOverdueNow -> nowMs
                else -> null
            }
        }
        .minOrNull()
}
