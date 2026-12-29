package com.leaflover.app

import com.leaflover.app.data.HausmeisterEntry
import com.leaflover.app.data.decodeHausmeisterEntries
import com.leaflover.app.data.encodeHausmeisterEntries
import com.leaflover.app.data.formatHausmeisterNotesText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class HausmeisterTest {
    private val zone = ZoneId.of("Europe/Vienna")

    @Test
    fun encodeAndDecodeRoundTripPreservesScreenAndText() {
        val t1 = ZonedDateTime.of(2026, 12, 29, 14, 30, 0, 0, zone).toInstant().toEpochMilli()
        val t2 = ZonedDateTime.of(2026, 12, 29, 15, 5, 0, 0, zone).toInstant().toEpochMilli()
        val original = listOf(
            HausmeisterEntry(1, t1, "Family", "Suchfeld sitzt super"),
            HausmeisterEntry(2, t2, "Pflanze: Brian", "Gießbutton könnte etwas größer sein"),
        )
        val decoded = decodeHausmeisterEntries(encodeHausmeisterEntries(original))
        assertEquals(original, decoded)
    }

    @Test
    fun formatNotesTextIncludesHeaderTimestampsAndScreenTags() {
        val t1 = ZonedDateTime.of(2026, 12, 29, 14, 35, 0, 0, zone).toInstant().toEpochMilli()
        val entries = listOf(
            HausmeisterEntry(1, t1, "Planer", "Urlaubs-Button war super leicht zu finden."),
        )
        val text = formatHausmeisterNotesText(
            entries = entries,
            appVersion = "1.8.0",
            versionCode = 14,
            zoneId = zone,
        )
        assertTrue(text.contains("LeafLover – Hausmeister-Notizen"))
        assertTrue(text.contains("App-Version: 1.8.0 (Build 14)"))
        assertTrue(text.contains("Einträge: 1"))
        assertTrue(text.contains("[29.12.2026 14:35] [Planer]"))
        assertTrue(text.contains("Urlaubs-Button war super leicht zu finden."))
    }

    @Test
    fun formatNotesTextHandlesEmptyList() {
        val text = formatHausmeisterNotesText(emptyList(), "1.9.0", 15, zone)
        assertTrue(text.contains("Einträge: 0"))
        assertTrue(text.contains("Noch keine Notizen"))
    }

    @Test
    fun updatedEntryKeepsIdScreenAndTimestampInExport() {
        val t1 = ZonedDateTime.of(2026, 12, 29, 14, 30, 0, 0, zone).toInstant().toEpochMilli()
        val original = HausmeisterEntry(7, t1, "Market", "Erster Entwurf")
        val edited = original.copy(text = "Korrigierte Hausmeister-Notiz")
        val roundTripped = decodeHausmeisterEntries(encodeHausmeisterEntries(listOf(edited)))
        assertEquals(listOf(edited), roundTripped)
        val txt = formatHausmeisterNotesText(roundTripped, "1.9.0", 15, zone)
        assertTrue(txt.contains("[29.12.2026 14:30] [Market]"))
        assertTrue(txt.contains("Korrigierte Hausmeister-Notiz"))
    }
}
