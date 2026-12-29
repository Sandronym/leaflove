package com.leaflover.app

import com.leaflover.app.data.ReminderEntity
import com.leaflover.app.domain.adjustForQuietHours
import com.leaflover.app.domain.dueUnnotifiedReminders
import com.leaflover.app.domain.isInQuietHours
import com.leaflover.app.domain.nextAlarmTriggerEpochMs
import com.leaflover.app.domain.reminderNotificationKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderScheduleTest {
    private val zone = ZoneId.of("Europe/Vienna")

    private fun ms(day: Int, hour: Int, minute: Int = 0): Long =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun quietHoursDetectLateNightAndEarlyMorning() {
        assertTrue(isInQuietHours(ms(29, 22, 0), zone))
        assertTrue(isInQuietHours(ms(29, 23, 30), zone))
        assertTrue(isInQuietHours(ms(30, 6, 59), zone))
        assertFalse(isInQuietHours(ms(30, 7, 0), zone))
        assertFalse(isInQuietHours(ms(29, 18, 0), zone))
        assertFalse(isInQuietHours(ms(29, 21, 59), zone))
    }

    @Test
    fun adjustForQuietHoursShiftsToNextSevenAmOnlyWhenEnabled() {
        val late = ms(29, 23, 15)
        assertEquals(ms(30, 7, 0), adjustForQuietHours(late, quietHoursEnabled = true, zoneId = zone))
        assertEquals(late, adjustForQuietHours(late, quietHoursEnabled = false, zoneId = zone))

        val early = ms(30, 3, 20)
        assertEquals(ms(30, 7, 0), adjustForQuietHours(early, quietHoursEnabled = true, zoneId = zone))

        val daytime = ms(29, 18, 0)
        assertEquals(daytime, adjustForQuietHours(daytime, quietHoursEnabled = true, zoneId = zone))
    }

    @Test
    fun dueUnnotifiedRemindersSuppressesDuringQuietHoursAndSkipsNotified() {
        val r1 = ReminderEntity(id = 1, plantId = 1, dueAtEpochMs = ms(29, 18, 0), createdAtEpochMs = ms(20, 10))
        val r2 = ReminderEntity(id = 2, plantId = 2, dueAtEpochMs = ms(29, 19, 0), createdAtEpochMs = ms(20, 10))
        val r3 = ReminderEntity(id = 3, plantId = 3, dueAtEpochMs = ms(30, 18, 0), createdAtEpochMs = ms(20, 10))

        // At 19:30 with r1 already notified: only r2 is due.
        val notified = setOf(reminderNotificationKey(1, r1.dueAtEpochMs))
        val dueDay = dueUnnotifiedReminders(
            reminders = listOf(r1, r2, r3),
            nowMs = ms(29, 19, 30),
            notifiedKeys = notified,
            quietHoursEnabled = true,
            zoneId = zone,
        )
        assertEquals(listOf(2L), dueDay.map { it.id })

        // At 22:30 during quiet hours: suppressed.
        val dueNight = dueUnnotifiedReminders(
            reminders = listOf(r1, r2, r3),
            nowMs = ms(29, 22, 30),
            notifiedKeys = notified,
            quietHoursEnabled = true,
            zoneId = zone,
        )
        assertTrue(dueNight.isEmpty())
    }

    @Test
    fun nextAlarmTriggerSchedulesFutureAndDefersOverdueDuringQuietHours() {
        val rPast = ReminderEntity(id = 1, plantId = 1, dueAtEpochMs = ms(29, 18, 0), createdAtEpochMs = ms(20, 10))
        val rFuture = ReminderEntity(id = 2, plantId = 2, dueAtEpochMs = ms(30, 18, 0), createdAtEpochMs = ms(20, 10))

        // At 19:00 daytime: past unnotified is skipped (no busy-loop), picks tomorrow 18:00.
        assertEquals(
            ms(30, 18, 0),
            nextAlarmTriggerEpochMs(
                reminders = listOf(rPast, rFuture),
                nowMs = ms(29, 19, 0),
                notifiedKeys = emptySet(),
                quietHoursEnabled = true,
                zoneId = zone,
            ),
        )

        // At 23:00 during quiet hours: overdue rPast is deferred to 07:00 tomorrow!
        val nextAtNight = nextAlarmTriggerEpochMs(
            reminders = listOf(rPast, rFuture),
            nowMs = ms(29, 23, 0),
            notifiedKeys = emptySet(),
            quietHoursEnabled = true,
            zoneId = zone,
        )
        assertEquals(ms(30, 7, 0), nextAtNight)
        val zonedNext = Instant.ofEpochMilli(nextAtNight!!).atZone(zone)
        assertEquals(7, zonedNext.hour)

        // When all reminders are notified, returns null.
        val allNotified = setOf(
            reminderNotificationKey(1, rPast.dueAtEpochMs),
            reminderNotificationKey(2, rFuture.dueAtEpochMs),
        )
        assertNull(
            nextAlarmTriggerEpochMs(
                reminders = listOf(rPast, rFuture),
                nowMs = ms(29, 12, 0),
                notifiedKeys = allNotified,
                quietHoursEnabled = true,
                zoneId = zone,
            ),
        )
    }
}
