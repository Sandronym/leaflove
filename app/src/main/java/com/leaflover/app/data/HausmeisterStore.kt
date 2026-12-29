package com.leaflover.app.data

import android.content.Context
import com.leaflover.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class HausmeisterEntry(
    val id: Long,
    val createdAtEpochMs: Long,
    val screen: String,
    val text: String,
)

/**
 * Local feedback and bug-note log ("Hausmeister").
 * Persists structured entries in JSON and keeps a shareable plain-text file
 * (`filesDir/hausmeister/hausmeister-notizen.txt`) always in sync.
 */
class HausmeisterStore(
    context: Context,
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    private val dir = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
    private val jsonFile = File(dir, JSON_FILE_NAME)
    private val txtFile = File(dir, TXT_FILE_NAME)
    private val mutex = Mutex()

    private val _entries = MutableStateFlow(loadSync())
    val entries: StateFlow<List<HausmeisterEntry>> = _entries.asStateFlow()

    init {
        runCatching { writeTextFileSync(_entries.value) }
    }

    private fun loadSync(): List<HausmeisterEntry> = runCatching {
        if (jsonFile.exists()) decodeHausmeisterEntries(jsonFile.readText(Charsets.UTF_8)) else emptyList()
    }.getOrDefault(emptyList())

    suspend fun addEntry(screen: String, rawText: String): HausmeisterEntry? {
        val cleanText = rawText.trim()
        if (cleanText.isEmpty()) return null
        val cleanScreen = screen.trim().ifBlank { "App" }
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                val current = _entries.value
                val nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
                val entry = HausmeisterEntry(
                    id = nextId,
                    createdAtEpochMs = nowProvider(),
                    screen = cleanScreen,
                    text = cleanText,
                )
                val updated = current + entry
                persistSync(updated)
                _entries.value = updated
                entry
            }
        }
    }

    suspend fun updateEntry(id: Long, rawText: String): HausmeisterEntry? {
        val cleanText = rawText.trim()
        if (cleanText.isEmpty()) return null
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                var edited: HausmeisterEntry? = null
                val updated = _entries.value.map { entry ->
                    if (entry.id == id) {
                        entry.copy(text = cleanText).also { edited = it }
                    } else {
                        entry
                    }
                }
                if (edited != null) {
                    persistSync(updated)
                    _entries.value = updated
                }
                edited
            }
        }
    }

    suspend fun deleteEntry(id: Long) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val updated = _entries.value.filterNot { it.id == id }
                persistSync(updated)
                _entries.value = updated
            }
        }
    }

    suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                persistSync(emptyList())
                _entries.value = emptyList()
            }
        }
    }

    fun exportText(): String = formatHausmeisterNotesText(
        entries = _entries.value,
        appVersion = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE,
        zoneId = zoneId,
    )

    fun exportFile(): File {
        dir.mkdirs()
        writeTextFileSync(_entries.value)
        return txtFile
    }

    private fun persistSync(list: List<HausmeisterEntry>) {
        dir.mkdirs()
        jsonFile.writeText(encodeHausmeisterEntries(list), Charsets.UTF_8)
        writeTextFileSync(list)
    }

    private fun writeTextFileSync(list: List<HausmeisterEntry>) {
        val text = formatHausmeisterNotesText(
            entries = list,
            appVersion = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            zoneId = zoneId,
        )
        txtFile.writeText(text, Charsets.UTF_8)
    }

    companion object {
        const val DIR_NAME = "hausmeister"
        const val JSON_FILE_NAME = "entries.json"
        const val TXT_FILE_NAME = "hausmeister-notizen.txt"
    }
}

fun encodeHausmeisterEntries(entries: List<HausmeisterEntry>): String {
    val array = JSONArray()
    entries.forEach { entry ->
        array.put(
            JSONObject()
                .put("id", entry.id)
                .put("created_at", entry.createdAtEpochMs)
                .put("screen", entry.screen)
                .put("text", entry.text),
        )
    }
    return array.toString()
}

fun decodeHausmeisterEntries(json: String?): List<HausmeisterEntry> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(json)
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val text = obj.optString("text").trim()
                if (text.isEmpty()) continue
                add(
                    HausmeisterEntry(
                        id = obj.optLong("id", (i + 1).toLong()),
                        createdAtEpochMs = obj.optLong("created_at", 0L),
                        screen = obj.optString("screen").trim().ifBlank { "App" },
                        text = text,
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())
}

private val HAUSMEISTER_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.GERMAN)

fun formatHausmeisterNotesText(
    entries: List<HausmeisterEntry>,
    appVersion: String,
    versionCode: Int,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String = buildString {
    appendLine("LeafLover – Hausmeister-Notizen")
    appendLine("App-Version: $appVersion (Build $versionCode)")
    appendLine("Einträge: ${entries.size}")
    appendLine("========================================")
    if (entries.isEmpty()) {
        appendLine()
        appendLine("(Noch keine Notizen vorhanden)")
    } else {
        entries.forEach { entry ->
            val stamp = Instant.ofEpochMilli(entry.createdAtEpochMs)
                .atZone(zoneId)
                .format(HAUSMEISTER_TIME_FORMATTER)
            appendLine()
            appendLine("[$stamp] [${entry.screen}]")
            appendLine(entry.text)
        }
    }
}
