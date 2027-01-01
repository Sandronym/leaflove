package com.leaflover.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun openExternalUrl(context: Context, url: String, onError: () -> Unit = {}) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onError()
    } catch (_: SecurityException) {
        onError()
    }
}

/** Exact title used when offering to forward the "Netter Nachbar" visit to an external calendar. */
const val NEIGHBOR_CALENDAR_EVENT_TITLE = "Nachbarn Pflanzen gießen fragen"

/**
 * Opens the user's external calendar app prefilled with a plant-care event (e.g. "Nachbarn Pflanzen gießen fragen").
 * Uses Android's standard ACTION_INSERT intent — requires zero calendar permissions.
 */
fun openExternalCalendarEvent(
    context: Context,
    title: String,
    description: String,
    epochDay: Long,
    startHour: Int = 10,
    durationMinutes: Int = 30,
    onError: () -> Unit = {},
) {
    val zone = ZoneId.systemDefault()
    val startMs = LocalDate.ofEpochDay(epochDay)
        .atTime(LocalTime.of(startHour.coerceIn(0, 23), 0))
        .atZone(zone)
        .toInstant()
        .toEpochMilli()
    val endMs = startMs + durationMinutes.coerceAtLeast(15) * 60_000L
    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
        putExtra(CalendarContract.Events.TITLE, title)
        putExtra(CalendarContract.Events.DESCRIPTION, description)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onError()
    } catch (_: SecurityException) {
        onError()
    }
}

/** Formats a reminder timestamp relative to today ("Heute · 18:00", "Morgen · 09:00", ...). */
fun formatReminderTime(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val zoned = Instant.ofEpochMilli(epochMs).atZone(zone)
    val today = LocalDate.now(zone)
    val date = zoned.toLocalDate()
    val time = zoned.format(DateTimeFormatter.ofPattern("HH:mm", Locale.GERMAN))
    return when (date) {
        today -> "Heute · $time"
        today.plusDays(1) -> "Morgen · $time"
        today.minusDays(1) -> "Gestern · $time"
        else -> {
            val pattern = if (date.year != today.year) {
                "EEE, d. MMM yyyy · HH:mm"
            } else {
                "EEE, d. MMM · HH:mm"
            }
            zoned.format(DateTimeFormatter.ofPattern(pattern, Locale.GERMAN))
        }
    }
}

/** Formats a chat timestamp as "HH:mm" (or with date if it is not from today). */
fun formatChatTime(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val zoned = Instant.ofEpochMilli(epochMs).atZone(zone)
    val today = LocalDate.now(zone)
    val time = zoned.format(DateTimeFormatter.ofPattern("HH:mm", Locale.GERMAN))
    return if (zoned.toLocalDate() == today) {
        time
    } else {
        zoned.format(DateTimeFormatter.ofPattern("d. MMM, HH:mm", Locale.GERMAN))
    }
}

fun chatDateLabel(epochDay: Long): String {
    val date = LocalDate.ofEpochDay(epochDay)
    val today = LocalDate.now()
    return when (date) {
        today -> "Heute"
        today.minusDays(1) -> "Gestern"
        else -> date.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN))
    }
}
