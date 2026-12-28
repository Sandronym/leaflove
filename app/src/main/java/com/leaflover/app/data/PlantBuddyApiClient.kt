package com.leaflover.app.data

import com.leaflover.app.domain.plantImageFor
import com.leaflover.app.domain.ShopProduct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ApiHealth(
    val ok: Boolean,
    val model: String? = null,
    val botUsername: String? = null,
    val error: String? = null,
)

data class ApiReminder(
    val kind: String,
    val note: String,
    val dueAtEpochMs: Long,
    val plantName: String = "",
)

data class PendingPlant(val serverId: Long, val draft: NewPlantDraft)

data class ApiChatReply(
    val text: String? = null,
    val error: String? = null,
    val reminder: ApiReminder? = null,
    val reminders: List<ApiReminder> = emptyList(),
    val products: List<ShopProduct> = emptyList(),
)

/**
 * Minimal HTTP client for the local PlantBuddy API (see api_server.py).
 * Uses only HttpURLConnection so the app needs no extra networking dependency.
 */
class PlantBuddyApiClient(
    private val connectTimeoutMs: Int = 2_500,
    private val readTimeoutMs: Int = 30_000,
) {
    suspend fun health(baseUrl: String): ApiHealth = withContext(Dispatchers.IO) {
        try {
            val connection = open("${normalize(baseUrl)}/api/v1/health", "GET")
            try {
                val code = connection.responseCode
                val body = readBody(connection, code)
                if (code !in 200..299) {
                    return@withContext ApiHealth(ok = false, error = "HTTP $code")
                }
                val json = JSONObject(body)
                ApiHealth(
                    ok = json.optString("status") == "ok",
                    model = json.optString("model").ifBlank { null },
                    botUsername = json.optString("telegram_bot").ifBlank { null },
                )
            } finally {
                connection.disconnect()
            }
        } catch (exc: Exception) {
            ApiHealth(ok = false, error = exc.message ?: "Nicht erreichbar")
        }
    }

    /** Returns null if the server is unreachable or too old to know products. */
    suspend fun products(baseUrl: String): List<ShopProduct>? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = open("${normalize(baseUrl)}/api/v1/products", "GET")
            try {
                val code = connection.responseCode
                if (code !in 200..299) return@runCatching null
                parseProducts(JSONObject(readBody(connection, code)).optJSONArray("products"))
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    /** Plants PlantDoc created on the server that the app does not have yet. */
    suspend fun pendingPlants(baseUrl: String): List<PendingPlant> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = open("${normalize(baseUrl)}/api/v1/plants/pending", "GET")
            try {
                val code = connection.responseCode
                if (code !in 200..299) return@runCatching emptyList()
                val array = JSONObject(readBody(connection, code)).getJSONArray("plants")
                List(array.length()) { parsePendingPlant(array.getJSONObject(it)) }
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(emptyList())
    }

    suspend fun acknowledgePlants(baseUrl: String, ids: List<Long>) = withContext(Dispatchers.IO) {
        runCatching {
            val connection = open("${normalize(baseUrl)}/api/v1/plants/ack", "POST")
            try {
                connection.doOutput = true
                val body = JSONObject().put("ids", JSONArray(ids)).toString()
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                connection.responseCode
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun parsePendingPlant(json: JSONObject): PendingPlant {
        fun text(key: String) = if (json.isNull(key)) "" else json.optString(key).trim()
        fun number(key: String, fallback: Int) = json.optInt(key, 0).takeIf { it > 0 } ?: fallback
        val species = text("scientific_name")
        return PendingPlant(
            serverId = json.getLong("id"),
            draft = NewPlantDraft(
                nickname = text("nickname"),
                scientificName = species,
                room = text("room").ifEmpty { "Ohne Raum" },
                waterAmountMl = number("water_amount_ml", 100),
                waterIntervalDays = number("water_interval_days", 7),
                potType = text("pot_material").ifEmpty { "Topf unbekannt" },
                toxicToPets = text("toxicity_pets").startsWith("giftig", ignoreCase = true),
                imageRes = plantImageFor(species),
                light = text("light_level").ifEmpty { "Indirektes Licht" },
                substrate = text("substrate_type").ifEmpty { "Substrat unbekannt" },
                fertilizeDays = number("fertilizer_interval_days", 14),
            ),
        )
    }

    suspend fun sendMessage(
        baseUrl: String,
        messageWithMarker: String,
        expectedScope: String,
        mode: String = MODE_PLANTDOC,
        plantName: String? = null,
        plantSpecies: String? = null,
        plants: List<PlantEntity> = emptyList(),
    ): ApiChatReply =
        withContext(Dispatchers.IO) {
            try {
                val connection = open("${normalize(baseUrl)}/api/v1/chat", "POST")
                try {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    val payload = JSONObject()
                        .put("message", messageWithMarker)
                        .put("mode", mode)
                    if (!plantName.isNullOrBlank()) payload.put("plant_name", plantName)
                    if (!plantSpecies.isNullOrBlank()) payload.put("plant_species", plantSpecies)
                    if (plants.isNotEmpty()) {
                        val array = JSONArray()
                        plants.take(50).forEach { plant ->
                            val item = JSONObject()
                                .put("nickname", plant.nickname)
                                .put("scientific_name", plant.scientificName)
                                .put("room", plant.room)
                                .put("light_level", plant.light)
                                .put("substrate_type", plant.substrate)
                                .put("toxicity_pets", if (plant.toxicToPets) "giftig" else "ungiftig")
                            if (plant.waterAmountMl > 0) item.put("water_amount_ml", plant.waterAmountMl)
                            if (plant.waterIntervalDays > 0) item.put("water_interval_days", plant.waterIntervalDays)
                            if (plant.fertilizeDays > 0) item.put("fertilizer_interval_days", plant.fertilizeDays)
                            array.put(item)
                        }
                        payload.put("plants", array)
                    }
                    connection.outputStream.use { out ->
                        out.write(payload.toString().toByteArray(Charsets.UTF_8))
                    }
                    val code = connection.responseCode
                    val body = readBody(connection, code)
                    if (code !in 200..299) {
                        val error = runCatching { JSONObject(body).optString("error") }.getOrNull()
                            ?.ifBlank { null } ?: "HTTP $code"
                        return@withContext ApiChatReply(error = error)
                    }
                    val json = JSONObject(body)
                    val rawReply = json.optString("reply")
                    val parsed = ChatScopeMarkers.parseReply(rawReply)
                    if (parsed.scope != expectedScope) {
                        return@withContext ApiChatReply(error = "Antwort gehört zu einem anderen Chat")
                    }
                    if (parsed.text.isBlank()) {
                        return@withContext ApiChatReply(error = "Leere Antwort")
                    }
                    val parsedReminders = buildList {
                        val arr = json.optJSONArray("reminders")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                parseReminderJson(arr.optJSONObject(i))?.let(::add)
                            }
                        } else {
                            parseReminderJson(json.optJSONObject("reminder"))?.let(::add)
                        }
                    }
                    ApiChatReply(
                        text = parsed.text,
                        reminder = parsedReminders.firstOrNull(),
                        reminders = parsedReminders,
                        products = parseProducts(json.optJSONArray("products")),
                    )
                } finally {
                    connection.disconnect()
                }
            } catch (exc: Exception) {
                ApiChatReply(error = exc.message ?: "Nicht erreichbar")
            }
        }

    private fun parseReminderJson(reminderJson: JSONObject?): ApiReminder? {
        if (reminderJson == null) return null
        val dueMs = reminderJson.optLong("due_at_epoch_ms", 0L)
        val note = reminderJson.optString("note").trim()
        val kind = reminderJson.optString("kind").trim().ifBlank { ReminderKind.SEASONAL }
        val plantName = reminderJson.optString("plant_name").trim()
        return if (dueMs > 0L && note.isNotBlank()) {
            ApiReminder(kind = kind, note = note, dueAtEpochMs = dueMs, plantName = plantName)
        } else {
            null
        }
    }

    private fun open(url: String, method: String): HttpURLConnection {
        val connection = (URL(url).openConnection() as HttpURLConnection)
        connection.requestMethod = method
        connection.connectTimeout = connectTimeoutMs
        connection.readTimeout = readTimeoutMs
        connection.setRequestProperty("Accept", "application/json")
        return connection
    }

    private fun readBody(connection: HttpURLConnection, code: Int): String {
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
    }

    private fun normalize(baseUrl: String): String = baseUrl.trim().trimEnd('/')

    companion object {
        const val MODE_CHAT = "chat"
        const val MODE_PLANTDOC = "plantdoc"
    }
}
