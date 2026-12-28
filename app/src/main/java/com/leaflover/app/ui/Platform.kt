package com.leaflover.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import java.time.Instant
import java.time.LocalDate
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
