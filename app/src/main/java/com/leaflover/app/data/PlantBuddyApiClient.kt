package com.leaflover.app.data

import com.leaflover.app.domain.CareFacts
import com.leaflover.app.domain.CareField
import com.leaflover.app.domain.CareSuggestion
import com.leaflover.app.domain.effectiveWateringEpochDay
import com.leaflover.app.domain.plantImageFor
import com.leaflover.app.domain.ShopProduct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId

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

data class ServerPlant(val draft: NewPlantDraft, val lastWateredEpochDay: Long?)

data class ServerWatering(val nickname: String, val epochDay: Long)

/** What the server knows and the app does not yet. */
data class FleetSync(
    val newPlants: List<ServerPlant>,
    val waterings: List<ServerWatering>,
    val changes: List<ServerChange>,
)

/** An edit the bot made; [fields] uses the server's field names. */
data class ServerChange(
    val id: Long,
    val op: String,
    val nickname: String,
    val fields: Map<String, String>,
)

/** Planner entry as sent to the server; dates are ISO dates. */
data class PlannerEntry(
    val type: String,
    val plant: String?,
    val note: String?,
    val date: String,
    val until: String?,
)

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

    /** Sends the whole fleet; returns null if the server could not process it. */
    suspend fun syncFleet(
        baseUrl: String,
        plants: List<PlantEntity>,
        ops: List<FleetOp>,
        confirmedChanges: Set<String>,
        planner: List<PlannerEntry>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): FleetSync? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = open("${normalize(baseUrl)}/api/v1/plants/sync", "POST")
            try {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                val body = JSONObject()
                    .put("plants", JSONArray(plants.map { fleetPlantJson(it, zoneId) }))
                    .put(
                        "ops",
                        JSONArray(ops.map { JSONObject().put("op", it.op).put("name", it.name).put("to", it.to) }),
                    )
                    .put("acked_changes", JSONArray(confirmedChanges.mapNotNull { it.toLongOrNull() }))
                    .put(
                        "events",
                        JSONArray(
                            planner.map {
                                JSONObject().put("type", it.type).put("plant", it.plant)
                                    .put("note", it.note).put("date", it.date).put("until", it.until)
                            },
                        ),
                    )
                    .toString()
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                if (code !in 200..299) return@runCatching null
                val json = JSONObject(readBody(connection, code))
                val newPlants = json.getJSONArray("new_plants")
                val watered = json.getJSONArray("watered")
                val changes = json.optJSONArray("changes") ?: JSONArray()
                FleetSync(
                    newPlants = List(newPlants.length()) { parseServerPlant(newPlants.getJSONObject(it)) },
                    waterings = List(watered.length()) {
                        val item = watered.getJSONObject(it)
                        ServerWatering(
                            nickname = item.getString("nickname"),
                            epochDay = LocalDate.parse(item.getString("last_watered_on")).toEpochDay(),
                        )
                    },
                    changes = List(changes.length()) {
                        val item = changes.getJSONObject(it)
                        val fields = item.getJSONObject("fields")
                        ServerChange(
                            id = item.getLong("id"),
                            op = item.getString("op"),
                            nickname = item.getString("nickname"),
                            fields = fields.keys().asSequence().associateWith { key -> fields.getString(key) },
                        )
                    },
                )
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    /** PlantDoc's care values, or null if the server did not answer. */
    suspend fun suggestCare(
        baseUrl: String,
        facts: CareFacts,
    ): Map<CareField, CareSuggestion>? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = open("${normalize(baseUrl)}/api/v1/care/suggest", "POST")
            try {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                val body = JSONObject()
                    .put("scientific_name", facts.scientificName)
                    .put("room", facts.room)
                    .put("light_level", facts.light)
                    .put("substrate_type", facts.substrate)
                    .put("pot_material", facts.pot)
                    .put("pot_size_cm", facts.potSizeCm)
                    .put("leaf_count", facts.leafCount)
                    .put("leaf_size_cm", facts.leafSizeCm)
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                if (code !in 200..299) return@runCatching null
                val json = JSONObject(readBody(connection, code)).getJSONObject("suggestions")
                CareField.entries.mapNotNull { field ->
                    json.optJSONObject(field.wireKey)?.let {
                        field to CareSuggestion(it.getString("value"), it.optString("reason"))
                    }
                }.toMap()
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    private fun plantJson(plant: PlantEntity): JSONObject {
        val item = JSONObject()
            .put("nickname", plant.nickname)
            .put("scientific_name", plant.scientificName)
            .put("room", plant.room)
            .put("light_level", plant.light)
            .put("substrate_type", plant.substrate)
            .put("pot_material", plant.potType)
            .put("pot_size_cm", plant.potSizeCm)
            .put("leaf_count", plant.leafCount)
            .put("leaf_size_cm", plant.leafSizeCm)
            .put("toxicity_pets", if (plant.toxicToPets) "giftig" else "ungiftig")
        if (plant.waterAmountMl > 0) item.put("water_amount_ml", plant.waterAmountMl)
        if (plant.waterIntervalDays > 0) item.put("water_interval_days", plant.waterIntervalDays)
        if (plant.fertilizeDays > 0) item.put("fertilizer_interval_days", plant.fertilizeDays)
        return item
    }

    private fun fleetPlantJson(plant: PlantEntity, zoneId: ZoneId): JSONObject {
        val nextDay = effectiveWateringEpochDay(plant.nextWateringEpochDay, plant.snoozedUntilEpochMs, zoneId)
        val item = plantJson(plant).put("next_watering_on", LocalDate.ofEpochDay(nextDay).toString())
        plant.lastWateredEpochDay?.let { item.put("last_watered_on", LocalDate.ofEpochDay(it).toString()) }
        return item
    }

    private fun parseServerPlant(json: JSONObject): ServerPlant {
        fun text(key: String) = if (json.isNull(key)) "" else json.optString(key).trim()
        fun number(key: String, fallback: Int) = json.optInt(key, 0).takeIf { it > 0 } ?: fallback
        val species = text("scientific_name")
        return ServerPlant(
            lastWateredEpochDay = text("last_watered_on").ifEmpty { null }
                ?.let { LocalDate.parse(it).toEpochDay() },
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
                potSizeCm = json.optInt("pot_size_cm", 0).takeIf { it > 0 },
                leafCount = json.optInt("leaf_count", 0).takeIf { it > 0 },
                leafSizeCm = json.optInt("leaf_size_cm", 0).takeIf { it > 0 },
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
                        payload.put("plants", JSONArray(plants.take(50).map(::plantJson)))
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
