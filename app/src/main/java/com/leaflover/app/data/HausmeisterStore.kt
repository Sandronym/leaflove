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
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class HausmeisterEntry(
    val id: Long,
    val createdAtEpochMs: Long,
    val screen: String,
    val text: String,
    val attachments: List<String> = emptyList(),
)

/**
 * Local feedback and bug-note log ("Hausmeister").
 * Persists structured entries in JSON, stores attached screenshots in
 * `filesDir/hausmeister/screenshots/`, keeps `hausmeister-notizen.txt` in sync,
 * and bundles notes + Troubles log + screenshots into a shareable `.zip`.
 */
class HausmeisterStore(
    context: Context,
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    private val dir = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
    val screenshotsDir = File(dir, SCREENSHOTS_DIR_NAME).apply { mkdirs() }
    private val jsonFile = File(dir, JSON_FILE_NAME)
    private val txtFile = File(dir, TXT_FILE_NAME)
    private val zipFile = File(dir, ZIP_FILE_NAME)
    private val mutex = Mutex()

    private val _entries = MutableStateFlow<List<HausmeisterEntry>>(emptyList())
    val entries: StateFlow<List<HausmeisterEntry>> = _entries.asStateFlow()
    @Volatile
    private var loaded = false

    /** Loads saved notes off the UI thread (safe to call multiple times). */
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

    private fun ensureLoadedLocked() {
        if (!loaded) {
            _entries.value = loadSync()
            loaded = true
        }
    }

    private fun loadSync(): List<HausmeisterEntry> = runCatching {
        if (jsonFile.exists()) decodeHausmeisterEntries(jsonFile.readText(Charsets.UTF_8)) else emptyList()
    }.getOrDefault(emptyList())

    suspend fun addEntry(
        screen: String,
        rawText: String,
        attachments: List<String> = emptyList(),
    ): HausmeisterEntry? {
        val cleanText = rawText.trim()
        val cleanAttachments = attachments.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanText.isEmpty() && cleanAttachments.isEmpty()) return null
        val effectiveText = cleanText.ifEmpty { "(Screenshot angehängt)" }
        val cleanScreen = screen.trim().ifBlank { "App" }
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                ensureLoadedLocked()
                val current = _entries.value
                val nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
                val entry = HausmeisterEntry(
                    id = nextId,
                    createdAtEpochMs = nowProvider(),
                    screen = cleanScreen,
                    text = effectiveText,
                    attachments = cleanAttachments,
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
                val removed = _entries.value.firstOrNull { it.id == id }
                val updated = _entries.value.filterNot { it.id == id }
                removed?.attachments?.forEach { path -> runCatching { File(path).delete() } }
                persistSync(updated)
                _entries.value = updated
            }
        }
    }

    suspend fun clearAll() {
        clearSelective(clearNotes = true, clearScreenshots = true)
    }

    suspend fun clearSelective(clearNotes: Boolean, clearScreenshots: Boolean) {
        if (!clearNotes && !clearScreenshots) return
        withContext(Dispatchers.IO) {
            mutex.withLock {
                ensureLoadedLocked()
                if (clearScreenshots) {
                    _entries.value.flatMap { it.attachments }.forEach { path -> runCatching { File(path).delete() } }
                    screenshotsDir.listFiles()?.forEach { runCatching { it.delete() } }
                }
                val updated = when {
                    clearNotes -> emptyList()
                    clearScreenshots -> _entries.value.map { it.copy(attachments = emptyList()) }
                    else -> _entries.value
                }
                persistSync(updated)
                _entries.value = updated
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

    /** Builds a `.zip` bundle with `hausmeister-notizen.txt`, `troubles-log.txt`, and all referenced screenshots. */
    fun exportZipBundle(troublesText: String): File {
        dir.mkdirs()
        val entriesSnapshot = _entries.value
        writeTextFileSync(entriesSnapshot)
        writeHausmeisterZipBundle(
            zipFile = zipFile,
            notesText = formatHausmeisterNotesText(
                entries = entriesSnapshot,
                appVersion = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
                zoneId = zoneId,
            ),
            troublesText = troublesText,
            entries = entriesSnapshot,
        )
        return zipFile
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
        const val SCREENSHOTS_DIR_NAME = "screenshots"
        const val JSON_FILE_NAME = "entries.json"
        const val TXT_FILE_NAME = "hausmeister-notizen.txt"
        const val ZIP_FILE_NAME = "leaflover-hausmeister.zip"
    }
}

fun hausmeisterZipAttachmentRef(entryId: Long, index: Int, originalPath: String): String {
    val ext = File(originalPath).extension.lowercase(Locale.ROOT).takeIf { it in setOf("jpg", "jpeg", "png", "webp") } ?: "jpg"
    return "screenshots/notiz_${entryId}_${index + 1}.$ext"
}

fun writeHausmeisterZipBundle(
    zipFile: File,
    notesText: String,
    troublesText: String,
    entries: List<HausmeisterEntry>,
) {
    zipFile.parentFile?.mkdirs()
    ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
        zos.putNextEntry(ZipEntry(HausmeisterStore.TXT_FILE_NAME))
        zos.write(notesText.toByteArray(Charsets.UTF_8))
        zos.closeEntry()

        zos.putNextEntry(ZipEntry(TroublesStore.TXT_FILE_NAME))
        zos.write(troublesText.toByteArray(Charsets.UTF_8))
        zos.closeEntry()

        val addedPaths = mutableSetOf<String>()
        entries.forEach { entry ->
            entry.attachments.forEachIndexed { idx, path ->
                val file = File(path)
                if (file.exists() && file.isFile) {
                    val zipRef = hausmeisterZipAttachmentRef(entry.id, idx, path)
                    if (addedPaths.add(zipRef)) {
                        zos.putNextEntry(ZipEntry(zipRef))
                        FileInputStream(file).use { input -> input.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
        }
    }
}

fun encodeHausmeisterEntries(entries: List<HausmeisterEntry>): String {
    val array = JSONArray()
    entries.forEach { entry ->
        val attArr = JSONArray()
        entry.attachments.forEach { attArr.put(it) }
        array.put(
            JSONObject()
                .put("id", entry.id)
                .put("created_at", entry.createdAtEpochMs)
                .put("screen", entry.screen)
                .put("text", entry.text)
                .put("attachments", attArr),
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
                val attArr = obj.optJSONArray("attachments")
                val attachments = buildList {
                    if (attArr != null) {
                        for (j in 0 until attArr.length()) {
                            val p = attArr.optString(j).trim()
                            if (p.isNotEmpty()) add(p)
                        }
                    }
                }
                if (text.isEmpty() && attachments.isEmpty()) continue
                add(
                    HausmeisterEntry(
                        id = obj.optLong("id", (i + 1).toLong()),
                        createdAtEpochMs = obj.optLong("created_at", 0L),
                        screen = obj.optString("screen").trim().ifBlank { "App" },
                        text = text.ifEmpty { "(Screenshot angehängt)" },
                        attachments = attachments,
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
            if (entry.attachments.isNotEmpty()) {
                val refs = entry.attachments.mapIndexed { idx, path ->
                    hausmeisterZipAttachmentRef(entry.id, idx, path)
                }
                appendLine("Screenshots: ${refs.joinToString(", ")}")
            }
        }
    }
}

/**
 * 12 friendly generic caretaker acknowledgements shown purely in the Hausmeister chat UI
 * for a pleasant conversational feel. Never persisted to JSON or exported to `.txt` / `.zip`.
 */
val HAUSMEISTER_GENERIC_REPLIES: List<String> = listOf(
    "Alles klar, verstehe! Danke für dein Feedback – ich schaue, was sich richten lässt.",
    "Notiert! Vielen Dank fürs Bescheidgeben, ich nehme mir das beim nächsten Rundgang vor.",
    "Super Hinweis, danke dir! Ich hab's mir direkt auf meinen Werkbank-Zettel geschrieben.",
    "Verstanden! Danke fürs genaue Hinschauen – ich kümmere mich darum.",
    "Danke für die Rückmeldung! Klingt nachvollziehbar, ich schau mir das in Ruhe an.",
    "Ist angekommen! Danke dir – ich prüfe, wie wir das sauber lösen können.",
    "Sehr hilfreich, danke! Ich packe das direkt mit auf meine To-do-Liste.",
    "Guter Punkt! Danke fürs Melden, ich sehe nach, was sich da verbessern lässt.",
    "Hab ich mir gemerkt – danke für deinen Tipp! Ich schaue bald drüber.",
    "Top, danke für den Hinweis! Ich behalte das im Blick und schaue, was machbar ist.",
    "Verstehe, das ergibt Sinn. Danke dir – ich werfe beim nächsten Update einen Blick drauf.",
    "Danke fürs Feedback! Liegt schon griffbereit im Werkzeugkasten – ich schau's mir an.",
)

/** Deterministically picks a varied UI-only Hausmeister reply for an entry without repeating adjacent replies. */
fun hausmeisterReplyFor(entryId: Long): String {
    val idx = Math.floorMod(((entryId - 1L) * 7L).toInt(), HAUSMEISTER_GENERIC_REPLIES.size)
    return HAUSMEISTER_GENERIC_REPLIES[idx]
}
