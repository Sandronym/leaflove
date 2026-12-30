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

object TroubleCategory {
    const val RULE_EXCEEDED = "RULE_EXCEEDED"
    const val OUT_OF_SCOPE = "OUT_OF_SCOPE"
    const val PROMPT_INJECTION = "PROMPT_INJECTION"
    const val AI_CONFUSION = "AI_CONFUSION"
    const val AI_ERROR = "AI_ERROR"
}

data class TroubleEntry(
    val id: Long,
    val createdAtEpochMs: Long,
    val source: String,
    val category: String,
    val userMessage: String,
    val assistantReply: String,
    val reason: String,
)

/**
 * Automatic diagnostic log ("Troubles") capturing chat boundary exceedances,
 * prompt-injection blocks, AI confusion, and capability limits. Exported alongside
 * Hausmeister notes inside the .zip bundle so a coding AI skill can review and
 * propose targeted improvements.
 */
class TroublesStore(
    context: Context,
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    private val dir = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
    private val jsonFile = File(dir, JSON_FILE_NAME)
    private val txtFile = File(dir, TXT_FILE_NAME)
    private val mutex = Mutex()

    private val _entries = MutableStateFlow<List<TroubleEntry>>(emptyList())
    val entries: StateFlow<List<TroubleEntry>> = _entries.asStateFlow()
    @Volatile
    private var loaded = false

    /** Loads saved trouble entries off the UI thread (safe to call multiple times). */
    suspend fun preload() {
        if (loaded) return
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!loaded) {
                    _entries.value = loadSync()
                    loaded = true
                }
            }
        }
    }

    private fun loadSync(): List<TroubleEntry> = runCatching {
        if (jsonFile.exists()) decodeTroubleEntries(jsonFile.readText(Charsets.UTF_8)) else emptyList()
    }.getOrDefault(emptyList())

    suspend fun log(
        source: String,
        category: String,
        userMessage: String,
        assistantReply: String,
        reason: String,
    ): TroubleEntry = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!loaded) {
                _entries.value = loadSync()
                loaded = true
            }
            val current = _entries.value
            val nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
            val entry = TroubleEntry(
                id = nextId,
                createdAtEpochMs = nowProvider(),
                source = source.trim().ifBlank { "Chat" },
                category = category.trim().ifBlank { TroubleCategory.AI_CONFUSION },
                userMessage = userMessage.trim().take(500),
                assistantReply = assistantReply.trim().take(500),
                reason = reason.trim().take(260),
            )
            val updated = (current + entry).takeLast(MAX_ENTRIES)
            persistSync(updated)
            _entries.value = updated
            entry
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

    fun exportText(): String = formatTroublesLogText(
        entries = _entries.value,
        appVersion = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE,
        zoneId = zoneId,
    )

    private fun persistSync(list: List<TroubleEntry>) {
        dir.mkdirs()
        jsonFile.writeText(encodeTroubleEntries(list), Charsets.UTF_8)
        writeTextFileSync(list)
    }

    private fun writeTextFileSync(list: List<TroubleEntry>) {
        val text = formatTroublesLogText(
            entries = list,
            appVersion = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            zoneId = zoneId,
        )
        txtFile.writeText(text, Charsets.UTF_8)
    }

    companion object {
        const val DIR_NAME = "troubles"
        const val JSON_FILE_NAME = "entries.json"
        const val TXT_FILE_NAME = "troubles-log.txt"
        private const val MAX_ENTRIES = 200
    }
}

fun encodeTroubleEntries(entries: List<TroubleEntry>): String {
    val arr = JSONArray()
    entries.forEach { e ->
        arr.put(
            JSONObject()
                .put("id", e.id)
                .put("created_at", e.createdAtEpochMs)
                .put("source", e.source)
                .put("category", e.category)
                .put("user_message", e.userMessage)
                .put("assistant_reply", e.assistantReply)
                .put("reason", e.reason),
        )
    }
    return arr.toString()
}

fun decodeTroubleEntries(json: String?): List<TroubleEntry> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    TroubleEntry(
                        id = obj.optLong("id", (i + 1).toLong()),
                        createdAtEpochMs = obj.optLong("created_at", 0L),
                        source = obj.optString("source").ifBlank { "Chat" },
                        category = obj.optString("category").ifBlank { TroubleCategory.AI_CONFUSION },
                        userMessage = obj.optString("user_message"),
                        assistantReply = obj.optString("assistant_reply"),
                        reason = obj.optString("reason"),
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())
}

private val TROUBLE_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.GERMAN)

fun formatTroublesLogText(
    entries: List<TroubleEntry>,
    appVersion: String,
    versionCode: Int,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String = buildString {
    appendLine("LeafLover – Troubles-Log (KI-Grenzen & Verwirrungen)")
    appendLine("App-Version: $appVersion (Build $versionCode)")
    appendLine("Einträge: ${entries.size}")
    appendLine("========================================")
    if (entries.isEmpty()) {
        appendLine()
        appendLine("(Keine Troubles aufgezeichnet)")
    } else {
        entries.forEach { entry ->
            val stamp = Instant.ofEpochMilli(entry.createdAtEpochMs)
                .atZone(zoneId)
                .format(TROUBLE_TIME_FORMATTER)
            appendLine()
            appendLine("[$stamp] [${entry.category}] [${entry.source}]")
            appendLine("Grund: ${entry.reason}")
            appendLine("User: ${entry.userMessage}")
            appendLine("Antwort: ${entry.assistantReply}")
        }
    }
}
