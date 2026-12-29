package com.leaflover.app.data

import com.leaflover.app.domain.PlantSpecies
import com.leaflover.app.domain.plantImageFor
import android.content.Context
import android.content.SharedPreferences
import androidx.room.withTransaction
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.ChatMode
import com.leaflover.app.domain.HiddenPriority
import com.leaflover.app.domain.MessageKind
import com.leaflover.app.domain.MessageScope
import com.leaflover.app.domain.MessageScopes
import com.leaflover.app.domain.MessageSender
import com.leaflover.app.domain.PlantDocReply
import com.leaflover.app.domain.nextWateringEpochDay
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class NewPlantDraft(
    val nickname: String,
    val scientificName: String,
    val room: String,
    val waterAmountMl: Int,
    val waterIntervalDays: Int,
    val potType: String,
    val toxicToPets: Boolean,
    val imageRes: String,
    val light: String = "Indirektes Licht",
    val substrate: String = "Aroid-Mix",
    val fertilizeDays: Int = 14,
    val germanName: String? = null,
)

class LeafLoverRepository(
    context: Context,
    private val db: LeafLoverDatabase = LeafLoverDatabase.get(context),
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    private val appContext = context.applicationContext
    private val statePrefs: SharedPreferences =
        appContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)

    private val plantDao = db.plantDao()
    private val reminderDao = db.reminderDao()
    private val messageDao = db.messageDao()

    val plants: Flow<List<PlantEntity>> = plantDao.observeAll()
    val reminders: Flow<List<ReminderEntity>> = reminderDao.observeAll()
    val messages: Flow<List<MessageEntity>> = messageDao.observeAll()

    fun todayEpochDay(nowMs: Long = nowProvider()): Long =
        Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate().toEpochDay()

    private fun epochMsAt(epochDay: Long, hour: Int, minute: Int = 0): Long =
        LocalDate.ofEpochDay(epochDay)
            .atTime(LocalTime.of(hour, minute))
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()

    /**
     * Seeds the demo fleet on first launch only. After the user deletes all data,
     * the app intentionally stays empty until demo data is restored or a plant is added.
     */
    suspend fun ensureSeedData() {
        if (plantDao.count() > 0) return
        if (!statePrefs.getBoolean(KEY_SEEDED_ONCE, false)) {
            seedDemoData()
        }
    }

    suspend fun restoreDemoData() {
        clearAllData()
        seedDemoData()
    }

    /** Names of plants removed here that the server has not been told about. */
    fun deletedPlantNames(): Set<String> =
        statePrefs.getStringSet(KEY_DELETED_PLANTS, null).orEmpty().toSet()

    fun forgetDeletedPlantNames(names: Set<String>) {
        statePrefs.edit().putStringSet(KEY_DELETED_PLANTS, deletedPlantNames() - names).apply()
    }

    suspend fun clearAllData() {
        val names = plantDao.getAll().map { it.nickname }
        statePrefs.edit().putStringSet(KEY_DELETED_PLANTS, deletedPlantNames() + names).apply()
        db.withTransaction {
            messageDao.deleteAll()
            reminderDao.deleteAll()
            plantDao.deleteAll()
        }
    }

    suspend fun insertMessage(message: MessageEntity): Long = messageDao.insert(message)

    suspend fun markWatered(plantId: Long): PlantEntity? {
        val plant = plantDao.getById(plantId) ?: return null
        val today = todayEpochDay()
        val next = nextWateringEpochDay(today, plant.waterIntervalDays)
        val dueAt = epochMsAt(next, WATERING_HOUR)
        db.withTransaction {
            plantDao.markWatered(plantId, today, next)
            upsertReminderDue(plantId, dueAt)
        }
        return plant
    }

    /** Takes over a watering recorded elsewhere (Telegram) if it is newer. */
    suspend fun applyWatering(nickname: String, wateredEpochDay: Long): PlantEntity? {
        val plant = plantDao.getAll().firstOrNull { it.nickname.equals(nickname, ignoreCase = true) }
            ?: return null
        if (wateredEpochDay > todayEpochDay()) return null
        if (plant.lastWateredEpochDay != null && plant.lastWateredEpochDay >= wateredEpochDay) return null
        val next = nextWateringEpochDay(wateredEpochDay, plant.waterIntervalDays)
        db.withTransaction {
            plantDao.markWatered(plant.id, wateredEpochDay, next)
            upsertReminderDue(plant.id, epochMsAt(next, WATERING_HOUR))
        }
        return plant
    }

    /** Schedules the plant's reminder for the next 18:00 (today, or tomorrow if already past). */
    suspend fun snoozeToEvening(plantId: Long): Long? {
        if (plantDao.getById(plantId) == null) return null
        val now = nowProvider()
        val today = todayEpochDay(now)
        var target = epochMsAt(today, WATERING_HOUR)
        if (target <= now) target = epochMsAt(today + 1, WATERING_HOUR)
        db.withTransaction {
            plantDao.setSnooze(plantId, target)
            upsertReminderDue(plantId, target)
        }
        return target
    }

    /** Schedules the plant's reminder for tomorrow at 09:00. */
    suspend fun snoozeLater(plantId: Long): Long? {
        if (plantDao.getById(plantId) == null) return null
        val target = epochMsAt(todayEpochDay() + 1, 9)
        db.withTransaction {
            plantDao.setSnooze(plantId, target)
            upsertReminderDue(plantId, target)
        }
        return target
    }

    suspend fun allPlants(): List<PlantEntity> = plantDao.getAll()

    suspend fun setSpecies(plantId: Long, species: PlantSpecies) {
        val plant = plantDao.getById(plantId) ?: return
        val image = if (plant.imageRes == "plant_generic") plantImageFor(species.scientificName) else plant.imageRes
        plantDao.update(
            plant.copy(
                scientificName = species.scientificName,
                germanName = species.germanName,
                imageRes = image,
                heroImageRes = if (image == plant.imageRes) plant.heroImageRes else image,
            ),
        )
    }

    suspend fun addPlant(draft: NewPlantDraft): Long {
        val now = nowProvider()
        val today = todayEpochDay(now)
        val interval = draft.waterIntervalDays.coerceAtLeast(1)
        val amount = draft.waterAmountMl.coerceAtLeast(1)
        val next = nextWateringEpochDay(today, interval)
        val year = Instant.ofEpochMilli(now).atZone(zoneId).year
        val plant = PlantEntity(
            nickname = draft.nickname.trim(),
            scientificName = draft.scientificName.trim(),
            room = draft.room.trim().ifEmpty { "Wohnzimmer" },
            waterAmountMl = amount,
            waterIntervalDays = interval,
            potType = draft.potType.trim().ifEmpty { "Terrakotta" },
            toxicToPets = draft.toxicToPets,
            light = draft.light,
            substrate = draft.substrate,
            fertilizeDays = draft.fertilizeDays,
            germanName = draft.germanName,
            imageRes = draft.imageRes,
            heroImageRes = draft.imageRes,
            lastWateredEpochDay = null,
            nextWateringEpochDay = next,
            ownYear = year,
            createdAtEpochMs = now,
        )
        return db.withTransaction {
            val id = plantDao.insert(plant)
            reminderDao.insert(
                ReminderEntity(
                    plantId = id,
                    dueAtEpochMs = epochMsAt(next, WATERING_HOUR),
                    createdAtEpochMs = now,
                ),
            )
            id
        }
    }

    private suspend fun upsertReminderDue(plantId: Long, dueAtEpochMs: Long) {
        val updated = reminderDao.updateDueForPlant(plantId, dueAtEpochMs)
        if (updated == 0) {
            reminderDao.insert(
                ReminderEntity(
                    plantId = plantId,
                    dueAtEpochMs = dueAtEpochMs,
                    createdAtEpochMs = nowProvider(),
                ),
            )
        }
    }

    suspend fun addCustomReminder(
        plantId: Long,
        kind: String,
        dueAtEpochMs: Long,
        note: String,
    ) {
        val cleanNote = note.trim().take(120)
        val existing = reminderDao.findByPlantKindAndNote(plantId, kind, cleanNote)
        if (existing != null) {
            reminderDao.updateDueById(existing.id, dueAtEpochMs)
        } else {
            reminderDao.insert(
                ReminderEntity(
                    plantId = plantId,
                    kind = kind,
                    dueAtEpochMs = dueAtEpochMs,
                    enabled = true,
                    createdAtEpochMs = nowProvider(),
                    note = cleanNote,
                ),
            )
        }
    }

    private suspend fun seedDemoData() {
        val now = nowProvider()
        val today = todayEpochDay(now)
        val minute = 60_000L
        val hour = 60 * minute
        val day = 24 * hour

        val brianId = plantDao.insert(
            PlantEntity(
                nickname = "Brian",
                scientificName = "Monstera deliciosa",
                room = "Wohnzimmer",
                waterAmountMl = 100,
                waterIntervalDays = 7,
                potType = "Terrakotta",
                toxicToPets = true,
                light = "Indirektes Licht",
                substrate = "Aroid-Mix",
                fertilizeDays = 14,
                imageRes = "plant_brian",
                heroImageRes = "hero_brian",
                lastWateredEpochDay = today - 7,
                nextWateringEpochDay = today,
                parentName = "Monstera-Oma",
                parentYear = 2021,
                ownYear = 2024,
                childName = "Brian Jr.",
                childYear = 2026,
                createdAtEpochMs = now - 30 * day,
            ),
        )
        val lunaId = plantDao.insert(
            PlantEntity(
                nickname = "Luna",
                scientificName = "Calathea orbifolia",
                room = "Schlafzimmer",
                waterAmountMl = 120,
                waterIntervalDays = 6,
                potType = "Keramik",
                toxicToPets = false,
                light = "Halbschatten, hohe Luftfeuchtigkeit",
                substrate = "Humusreich",
                fertilizeDays = 21,
                imageRes = "plant_luna",
                heroImageRes = "plant_luna",
                lastWateredEpochDay = today - 6,
                nextWateringEpochDay = today,
                parentName = "Calathea-Mutter",
                parentYear = 2022,
                ownYear = 2025,
                childName = null,
                childYear = null,
                createdAtEpochMs = now - 20 * day,
            ),
        )
        val freddyId = plantDao.insert(
            PlantEntity(
                nickname = "Freddy",
                scientificName = "Epipremnum aureum",
                room = "Büro",
                waterAmountMl = 80,
                waterIntervalDays = 7,
                potType = "Hängetopf",
                toxicToPets = true,
                light = "Halbschatten",
                substrate = "Aroid-Mix",
                fertilizeDays = 14,
                imageRes = "plant_freddy",
                heroImageRes = "plant_freddy",
                lastWateredEpochDay = today - 4,
                nextWateringEpochDay = today + 3,
                parentName = "Epipremnum-Steckling",
                parentYear = 2023,
                ownYear = 2024,
                childName = "Freddy Jr.",
                childYear = 2026,
                createdAtEpochMs = now - 10 * day,
            ),
        )

        // Watering reminders are stored exclusively in the reminders table, never as chat messages.
        reminderDao.insertAll(
            listOf(
                ReminderEntity(
                    plantId = brianId,
                    dueAtEpochMs = epochMsAt(today, WATERING_HOUR),
                    createdAtEpochMs = now - 30 * day,
                ),
                ReminderEntity(
                    plantId = lunaId,
                    dueAtEpochMs = epochMsAt(today, WATERING_HOUR),
                    createdAtEpochMs = now - 20 * day,
                ),
                ReminderEntity(
                    plantId = freddyId,
                    dueAtEpochMs = epochMsAt(today + 3, WATERING_HOUR),
                    createdAtEpochMs = now - 10 * day,
                ),
            ),
        )

        val brian = MessageScopes.plant(brianId)
        val monstera = MessageScopes.forGenus("Monstera deliciosa")
        val luna = MessageScopes.plant(lunaId)
        val calathea = MessageScopes.forGenus("Calathea orbifolia")
        val freddy = MessageScopes.plant(freddyId)
        val user = MessageScopes.user()

        val healthBody = "Die braunen Blattspitzen und Flecken deuten auf zu geringe Luftfeuchtigkeit oder beginnenden Thripse-Befall hin."
        val healthTip = "Blätter feucht abwischen, Luftfeuchtigkeit erhöhen und Schädlinge kontrollieren."

        val seededMessages = listOf(
            seedMessage(
                scope = user,
                sender = MessageSender.USER,
                text = "Im Winter läuft bei mir die Heizung fast durchgehend.",
                createdAt = now - 4 * day,
                healthRelevant = false,
                priority = HiddenPriority.NORMAL,
            ),
            seedMessage(
                scope = monstera,
                sender = MessageSender.PLANTDOC,
                text = "Monstera-Tipp: Braune Blattspitzen entstehen oft durch trockene Heizungsluft. Stelle die Pflanze luftfeucht und ohne direkte Mittagssonne.",
                createdAt = now - 3 * day,
                healthRelevant = true,
                priority = HiddenPriority.IMPORTANT,
            ),
            seedMessage(
                scope = brian,
                sender = MessageSender.PLANT,
                text = "Meine Blattspitzen fühlen sich ganz trocken an. 🌿",
                createdAt = now - 2 * day,
                healthRelevant = true,
                priority = HiddenPriority.IMPORTANT,
            ),
            seedMessage(
                scope = brian,
                sender = MessageSender.USER,
                text = "Warum wird dein Blatt hier braun? 🔍",
                createdAt = now - 20 * minute,
                healthRelevant = true,
                priority = HiddenPriority.IMPORTANT,
                kind = MessageKind.PHOTO_QUESTION,
                photoKey = "plant_brian",
                chatMode = ChatMode.PLANTDOC.wire,
            ),
            seedMessage(
                scope = brian,
                sender = MessageSender.PLANTDOC,
                text = "Verdacht: Trockene Luft / Thripse – $healthBody Tipp: $healthTip",
                createdAt = now - 18 * minute,
                healthRelevant = true,
                priority = HiddenPriority.HEALTH,
                kind = MessageKind.HEALTH_CARD,
                diagnosisTitle = "Verdacht: Trockene Luft / Thripse",
                diagnosisBody = healthBody,
                treatmentTip = healthTip,
                productKey = "nematoden",
            ),
            seedMessage(
                scope = luna,
                sender = MessageSender.PLANT,
                text = "Meine Blattränder rollen sich ein – ist die Luft zu trocken?",
                createdAt = now - 26 * minute,
                healthRelevant = true,
                priority = HiddenPriority.IMPORTANT,
            ),
            seedMessage(
                scope = luna,
                sender = MessageSender.PLANTDOC,
                text = "Calathea-Tipp: Eingerollte Blätter entstehen oft durch trockene Luft. Erhöhe die Luftfeuchtigkeit und gieße mit weichem, zimmerwarmem Wasser. Hinweis: KI-Einschätzung ohne Gewähr.",
                createdAt = now - 24 * minute,
                healthRelevant = true,
                priority = HiddenPriority.IMPORTANT,
            ),
            seedMessage(
                scope = calathea,
                sender = MessageSender.PLANTDOC,
                text = "Calathea-Arten mögen hohe Luftfeuchtigkeit und reagieren empfindlich auf Kalk im Gießwasser.",
                createdAt = now - 3 * day,
                healthRelevant = true,
                priority = HiddenPriority.NORMAL,
            ),
            seedMessage(
                scope = freddy,
                sender = MessageSender.PLANT,
                text = "Ich habe ein neues Blatt entrollt! 🌱",
                createdAt = now - 2 * day,
                healthRelevant = false,
                priority = HiddenPriority.NORMAL,
            ),
        )
        messageDao.insertAll(seededMessages)

        statePrefs.edit().putBoolean(KEY_SEEDED_ONCE, true).apply()
    }

    private fun seedMessage(
        scope: MessageScope,
        sender: String,
        text: String,
        createdAt: Long,
        healthRelevant: Boolean,
        priority: Int,
        kind: String = MessageKind.TEXT,
        photoKey: String? = null,
        diagnosisTitle: String? = null,
        diagnosisBody: String? = null,
        treatmentTip: String? = null,
        productKey: String? = null,
        chatMode: String = if (sender == MessageSender.PLANTDOC) {
            ChatMode.PLANTDOC.wire
        } else {
            ChatMode.CHAT.wire
        },
    ): MessageEntity = MessageEntity(
        scopeType = scope.type.wire,
        scopeKey = scope.key,
        sender = sender,
        text = text,
        createdAtEpochMs = createdAt,
        healthRelevant = healthRelevant,
        chatMode = chatMode,
        priority = priority,
        kind = kind,
        photoKey = photoKey,
        diagnosisTitle = diagnosisTitle,
        diagnosisBody = diagnosisBody,
        treatmentTip = treatmentTip,
        productKey = productKey,
    )

    companion object {
        private const val STATE_PREFS = "leavelover_state"
        private const val KEY_DELETED_PLANTS = "deleted_plants"
        private const val KEY_SEEDED_ONCE = "seeded_once"
        private const val WATERING_HOUR = 18
    }
}

fun PlantDocReply.toEntity(
    scope: MessageScope,
    createdAt: Long,
    chatMode: String = ChatMode.CHAT.wire,
    products: List<ShopProduct> = emptyList(),
): MessageEntity = MessageEntity(
    scopeType = scope.type.wire,
    scopeKey = scope.key,
    sender = sender,
    text = text,
    createdAtEpochMs = createdAt,
    healthRelevant = healthRelevant,
    chatMode = chatMode,
    priority = priority,
    kind = kind,
    diagnosisTitle = diagnosisTitle,
    diagnosisBody = diagnosisBody,
    treatmentTip = treatmentTip,
    productKey = productKey,
    productsJson = products.takeIf { it.isNotEmpty() }?.let(::encodeProducts),
)
