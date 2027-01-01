package com.leaflover.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.room.withTransaction
import com.leaflover.app.domain.ChatMode
import com.leaflover.app.domain.HiddenPriority
import com.leaflover.app.domain.MessageKind
import com.leaflover.app.domain.MessageScope
import com.leaflover.app.domain.MessageScopes
import com.leaflover.app.domain.MessageSender
import com.leaflover.app.domain.ParsedLineageShare
import com.leaflover.app.domain.PlantDocReply
import com.leaflover.app.domain.PlannerEvent
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.VacationNeighborPlan
import com.leaflover.app.domain.WateringSchedule
import com.leaflover.app.domain.formatPlannerActionTitle
import com.leaflover.app.domain.nextWateringEpochDay
import com.leaflover.app.domain.rescheduledWateringDay
import com.leaflover.app.domain.vacationNeighborPlan
import kotlinx.coroutines.flow.Flow
import java.io.File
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
    val heroImageRes: String = imageRes,
    val light: String = "Indirektes Licht",
    val substrate: String = "Aroid-Mix",
    val fertilizeDays: Int = 14,
    val germanName: String? = null,
    val potSizeCm: Int? = null,
    val leafCount: Int? = null,
    val leafSizeCm: Int? = null,
    val parentName: String? = null,
    val parentYear: Int? = null,
    val ownYear: Int? = null,
    val childName: String? = null,
    val childYear: Int? = null,
    val personaKey: String? = null,
)

/** Everything the edit screen can change; watering dates stay untouched. */
data class PlantEdit(
    val nickname: String,
    val scientificName: String,
    val germanName: String?,
    val room: String,
    val potType: String,
    val potSizeCm: Int?,
    val substrate: String,
    val light: String,
    val leafCount: Int?,
    val leafSizeCm: Int?,
    val waterAmountMl: Int,
    val waterIntervalDays: Int,
    val fertilizeDays: Int,
    val toxicToPets: Boolean,
    val imageRes: String,
    val heroImageRes: String,
    val personaKey: String? = null,
)

fun PlantEntity.toEdit(): PlantEdit = PlantEdit(
    nickname, scientificName, germanName, room, potType, potSizeCm, substrate, light,
    leafCount, leafSizeCm, waterAmountMl, waterIntervalDays, fertilizeDays, toxicToPets,
    imageRes, heroImageRes, personaKey,
)

class NameTakenException(name: String) : IllegalArgumentException("$name gibt es schon.")

fun plantPhotoDir(context: Context): File = File(context.filesDir, "plant_photos").apply { mkdirs() }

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
    private val vacationDao = db.vacationDao()

    val plants: Flow<List<PlantEntity>> = plantDao.observeAll()
    val reminders: Flow<List<ReminderEntity>> = reminderDao.observeAll()
    val messages: Flow<List<MessageEntity>> = messageDao.observeAll()
    val vacations: Flow<List<VacationEntity>> = vacationDao.observeAll()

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

    private suspend fun findPlant(name: String): PlantEntity? =
        plantDao.getAll().firstOrNull { it.nickname.equals(name, ignoreCase = true) }

    /** Saves the edit screen. Throws [NameTakenException] for a duplicate name. */
    suspend fun editPlant(plantId: Long, edit: PlantEdit, preferredWateringDays: Set<Int> = emptySet()) {
        val plant = plantDao.getById(plantId) ?: return
        val name = edit.nickname.trim()
        val other = findPlant(name)
        if (other != null && other.id != plantId) throw NameTakenException(name)
        storeEdit(plant, edit.copy(nickname = name), preferredWateringDays)
    }

    private suspend fun storeEdit(
        plant: PlantEntity,
        edit: PlantEdit,
        preferredWateringDays: Set<Int> = emptySet(),
    ) {
        val today = todayEpochDay()
        val vacations = vacationDao.getAll()
        val next = if (edit.waterIntervalDays == plant.waterIntervalDays) {
            plant.nextWateringEpochDay
        } else {
            val raw = rescheduledWateringDay(
                nextWateringEpochDay = plant.nextWateringEpochDay,
                lastWateredEpochDay = plant.lastWateredEpochDay,
                oldInterval = plant.waterIntervalDays,
                newInterval = edit.waterIntervalDays,
                todayEpochDay = today,
            )
            WateringSchedule.reblockExistingDay(raw, preferredWateringDays, vacations, today)
        }
        db.withTransaction {
            plantDao.update(
                plant.copy(
                    nickname = edit.nickname,
                    scientificName = edit.scientificName,
                    germanName = edit.germanName,
                    room = edit.room,
                    potType = edit.potType,
                    potSizeCm = edit.potSizeCm,
                    substrate = edit.substrate,
                    light = edit.light,
                    leafCount = edit.leafCount,
                    leafSizeCm = edit.leafSizeCm,
                    waterAmountMl = edit.waterAmountMl,
                    waterIntervalDays = edit.waterIntervalDays,
                    fertilizeDays = edit.fertilizeDays,
                    toxicToPets = edit.toxicToPets,
                    imageRes = edit.imageRes,
                    heroImageRes = edit.heroImageRes,
                    personaKey = edit.personaKey?.trim()?.ifBlank { null },
                    nextWateringEpochDay = next,
                ),
            )
            if (next != plant.nextWateringEpochDay) {
                upsertReminderDue(plant.id, epochMsAt(next, WATERING_HOUR))
            }
        }
    }

    suspend fun deletePlant(plantId: Long): PlantEntity? {
        val plant = plantDao.getById(plantId) ?: return null
        removePlant(plant)
        return plant
    }

    private suspend fun removePlant(plant: PlantEntity) = db.withTransaction {
        val scope = MessageScopes.plant(plant.id)
        messageDao.deleteScope(scope.type.wire, scope.key)
        // Reminders go with the plant (foreign key).
        plantDao.delete(plant.id)
    }

    suspend fun addPlannerEntry(
        plantId: Long,
        kind: String,
        note: String,
        epochDay: Long,
        preferredWateringDays: Set<Int> = emptySet(),
    ) {
        val today = todayEpochDay()
        val vacations = vacationDao.getAll()
        // Treatments & purchase reminders remain exact on their single day; cuttings/ableger block with watering days.
        val scheduledDay = if (kind == ReminderKind.CUTTING) {
            WateringSchedule.reblockExistingDay(epochDay, preferredWateringDays, vacations, today)
        } else {
            epochDay
        }
        val effectiveNote = formatPlannerActionTitle(kind, note).take(120)
        reminderDao.insert(
            ReminderEntity(
                plantId = plantId,
                kind = kind,
                dueAtEpochMs = epochMsAt(scheduledDay, PLANNER_HOUR),
                createdAtEpochMs = nowProvider(),
                note = effectiveNote,
            ),
        )
    }

    suspend fun deleteReminder(id: Long) = reminderDao.delete(id)

    suspend fun updatePlannerEvent(
        event: PlannerEvent,
        newStartEpochDay: Long,
        newEndEpochDay: Long,
        newNote: String,
        preferredWateringDays: Set<Int> = emptySet(),
    ) {
        if (event.isVacation) {
            val safeEnd = maxOf(newStartEpochDay, newEndEpochDay)
            vacationDao.updateById(event.id, newStartEpochDay, safeEnd)
            reblockSchedule(preferredWateringDays)
        } else {
            val cleanNote = formatPlannerActionTitle(event.kind, newNote).take(120)
            reminderDao.updateById(
                id = event.id,
                dueAtEpochMs = epochMsAt(newStartEpochDay, PLANNER_HOUR),
                note = cleanNote,
            )
        }
    }

    suspend fun addVacation(
        startEpochDay: Long,
        endEpochDay: Long,
        preferredWateringDays: Set<Int> = emptySet(),
    ): VacationNeighborPlan? {
        val safeEnd = maxOf(startEpochDay, endEpochDay)
        val allPlants = plantDao.getAll()
        val neighborPlan = vacationNeighborPlan(allPlants, startEpochDay, safeEnd)
        db.withTransaction {
            vacationDao.insert(
                VacationEntity(startEpochDay = startEpochDay, endEpochDay = safeEnd),
            )
            if (neighborPlan != null) {
                val anchorPlantId = neighborPlan.sensitivePlants.first().id
                val names = neighborPlan.sensitivePlants.joinToString(", ") { "${it.nickname} (${it.waterAmountMl} ml)" }
                val note = "Netter Nachbar: $names".take(120)
                neighborPlan.visitEpochDays.forEach { visitDay ->
                    reminderDao.insert(
                        ReminderEntity(
                            plantId = anchorPlantId,
                            kind = ReminderKind.NEIGHBOR,
                            dueAtEpochMs = epochMsAt(visitDay, 10),
                            createdAtEpochMs = nowProvider(),
                            note = note,
                        ),
                    )
                }
            }
        }
        reblockSchedule(preferredWateringDays)
        return neighborPlan
    }

    suspend fun deleteVacation(id: Long) = vacationDao.delete(id)

    /** Removes photos no plant uses any more, e.g. after a cancelled edit. */
    suspend fun deleteUnusedPhotos() {
        val used = plantDao.getAll().flatMap { listOf(it.imageRes, it.heroImageRes) }.toSet()
        plantPhotoDir(appContext).listFiles().orEmpty()
            .filter { it.absolutePath !in used }
            .forEach { it.delete() }
    }

    suspend fun clearAllData() {
        db.withTransaction {
            messageDao.deleteAll()
            reminderDao.deleteAll()
            plantDao.deleteAll()
            vacationDao.deleteAll()
        }
        deleteUnusedPhotos()
    }

    suspend fun insertMessage(message: MessageEntity): Long = messageDao.insert(message)

    suspend fun markWatered(
        plantId: Long,
        preferredWateringDays: Set<Int> = emptySet(),
    ): PlantEntity? {
        val plant = plantDao.getById(plantId) ?: return null
        val today = todayEpochDay()
        val vacations = vacationDao.getAll()
        val next = WateringSchedule.computeNextWateringDay(
            baseEpochDay = today,
            intervalDays = plant.waterIntervalDays,
            preferredDays = preferredWateringDays,
            vacations = vacations,
            todayEpochDay = today,
        )
        val dueAt = epochMsAt(next, WATERING_HOUR)
        db.withTransaction {
            plantDao.markWatered(plantId, today, next)
            upsertReminderDue(plantId, dueAt)
        }
        return plant
    }

    /** A watering entered in the planner; [ml] becomes the plant's usual amount. */
    suspend fun recordWatering(
        plantId: Long,
        epochDay: Long,
        ml: Int,
        preferredWateringDays: Set<Int> = emptySet(),
    ): PlantEntity? {
        val plant = plantDao.getById(plantId) ?: return null
        val today = todayEpochDay()
        if (epochDay > today) return null
        val vacations = vacationDao.getAll()
        val newer = plant.lastWateredEpochDay == null || epochDay >= plant.lastWateredEpochDay
        db.withTransaction {
            if (ml > 0 && ml != plant.waterAmountMl) plantDao.update(plant.copy(waterAmountMl = ml))
            if (newer) {
                val next = WateringSchedule.computeNextWateringDay(
                    baseEpochDay = epochDay,
                    intervalDays = plant.waterIntervalDays,
                    preferredDays = preferredWateringDays,
                    vacations = vacations,
                    todayEpochDay = today,
                )
                plantDao.markWatered(plant.id, epochDay, next)
                upsertReminderDue(plant.id, epochMsAt(next, WATERING_HOUR))
            }
        }
        return plant
    }

    /**
     * Re-snaps all existing plants' next waterings and cutting/ableger reminders onto the
     * configured preferred watering days and around vacations. Treatments stay untouched.
     */
    suspend fun reblockSchedule(preferredWateringDays: Set<Int>) {
        val today = todayEpochDay()
        val vacations = vacationDao.getAll()
        val allPlants = plantDao.getAll()
        val allReminders = reminderDao.getAll()
        db.withTransaction {
            allPlants.forEach { plant ->
                val baseTarget = if (plant.lastWateredEpochDay != null) {
                    nextWateringEpochDay(plant.lastWateredEpochDay, plant.waterIntervalDays)
                } else {
                    plant.nextWateringEpochDay
                }
                val blocked = if (preferredWateringDays.isEmpty() && vacations.isEmpty()) {
                    maxOf(baseTarget, today)
                } else {
                    WateringSchedule.reblockExistingDay(baseTarget, preferredWateringDays, vacations, today)
                }
                if (blocked != plant.nextWateringEpochDay) {
                    plantDao.update(plant.copy(nextWateringEpochDay = blocked, snoozedUntilEpochMs = null))
                    upsertReminderDue(plant.id, epochMsAt(blocked, WATERING_HOUR))
                }
            }
            allReminders.filter { it.kind == ReminderKind.CUTTING }.forEach { rem ->
                val remDay = Instant.ofEpochMilli(rem.dueAtEpochMs).atZone(zoneId).toLocalDate().toEpochDay()
                if (remDay >= today) {
                    val blocked = WateringSchedule.reblockExistingDay(remDay, preferredWateringDays, vacations, today)
                    if (blocked != remDay) {
                        reminderDao.updateDueById(rem.id, epochMsAt(blocked, PLANNER_HOUR))
                    }
                }
            }
        }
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

    /** Schedules the plant's watering reminder to a custom date & time picked by the user. */
    suspend fun snoozeUntil(plantId: Long, targetEpochMs: Long): Long? {
        if (plantDao.getById(plantId) == null) return null
        db.withTransaction {
            plantDao.setSnooze(plantId, targetEpochMs)
            upsertReminderDue(plantId, targetEpochMs)
        }
        return targetEpochMs
    }

    /**
     * Moves a plant's next watering directly to [targetEpochMs] as a one-time custom watering day,
     * deliberately bypassing preferred watering-day snapping for this cycle.
     */
    suspend fun rescheduleWatering(plantId: Long, targetEpochMs: Long): Long? {
        if (plantDao.getById(plantId) == null) return null
        val targetDay = Instant.ofEpochMilli(targetEpochMs).atZone(zoneId).toLocalDate().toEpochDay()
        db.withTransaction {
            plantDao.rescheduleWatering(plantId, targetDay, targetEpochMs)
            upsertReminderDue(plantId, targetEpochMs)
        }
        return targetDay
    }

    /** Moves multiple plants together onto a one-time custom watering date & time. */
    suspend fun reschedulePlantsWatering(plantIds: List<Long>, targetEpochMs: Long): Int {
        if (plantIds.isEmpty()) return 0
        val targetDay = Instant.ofEpochMilli(targetEpochMs).atZone(zoneId).toLocalDate().toEpochDay()
        var moved = 0
        db.withTransaction {
            plantIds.distinct().forEach { id ->
                if (plantDao.getById(id) != null) {
                    plantDao.rescheduleWatering(id, targetDay, targetEpochMs)
                    upsertReminderDue(id, targetEpochMs)
                    moved++
                }
            }
        }
        return moved
    }

    suspend fun allPlants(): List<PlantEntity> = plantDao.getAll()

    suspend fun addPlant(
        draft: NewPlantDraft,
        preferredWateringDays: Set<Int> = emptySet(),
        autoDisambiguateName: Boolean = false,
    ): Long {
        val now = nowProvider()
        val today = todayEpochDay(now)
        val vacations = vacationDao.getAll()
        val interval = draft.waterIntervalDays.coerceAtLeast(1)
        val amount = draft.waterAmountMl.coerceAtLeast(1)
        val next = WateringSchedule.computeNextWateringDay(
            baseEpochDay = today,
            intervalDays = interval,
            preferredDays = preferredWateringDays,
            vacations = vacations,
            todayEpochDay = today,
        )
        val year = draft.ownYear ?: Instant.ofEpochMilli(now).atZone(zoneId).year
        var nickname = draft.nickname.trim().ifBlank { "Neue Pflanze" }
        if (findPlant(nickname) != null) {
            if (!autoDisambiguateName) throw NameTakenException(nickname)
            var suffix = 2
            while (findPlant("$nickname $suffix") != null && suffix < 50) suffix++
            nickname = "$nickname $suffix"
        }
        val parentClean = draft.parentName?.trim()?.ifBlank { null }
        val parentPlant = parentClean?.let { findPlant(it) }
        val plant = PlantEntity(
            nickname = nickname,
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
            heroImageRes = draft.heroImageRes.ifBlank { draft.imageRes },
            lastWateredEpochDay = null,
            nextWateringEpochDay = next,
            parentName = parentPlant?.nickname ?: parentClean,
            parentYear = draft.parentYear ?: parentPlant?.ownYear,
            ownYear = year,
            childName = draft.childName?.trim()?.ifBlank { null },
            childYear = draft.childYear,
            createdAtEpochMs = now,
            potSizeCm = draft.potSizeCm,
            leafCount = draft.leafCount,
            leafSizeCm = draft.leafSizeCm,
            personaKey = draft.personaKey?.trim()?.ifBlank { null },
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
            // Link parent's childName if it was empty so legacy readers see it too.
            if (parentPlant != null && parentPlant.childName.isNullOrBlank()) {
                plantDao.update(parentPlant.copy(childName = nickname, childYear = year))
            }
            id
        }
    }

    /** Assigns (or clears) an explicit personality key on a single plant. */
    suspend fun setPlantPersona(plantId: Long, personaKey: String?): PlantEntity? {
        val plant = plantDao.getById(plantId) ?: return null
        val updated = plant.copy(personaKey = personaKey?.trim()?.ifBlank { null })
        plantDao.update(updated)
        return updated
    }

    /** Updates a plant's Stammbaum parent/child metadata. */
    suspend fun updatePlantLineage(
        plantId: Long,
        parentName: String? = null,
        parentYear: Int? = null,
        childName: String? = null,
        childYear: Int? = null,
    ): PlantEntity? {
        val plant = plantDao.getById(plantId) ?: return null
        val updated = plant.copy(
            parentName = parentName?.trim()?.ifBlank { null } ?: plant.parentName,
            parentYear = parentYear ?: plant.parentYear,
            childName = mergeChildNames(plant.childName, childName),
            childYear = childYear ?: plant.childYear,
        )
        plantDao.update(updated)
        return updated
    }

    /** Applies an imported LeafLover Stammbaum share block to the target plant (linking parent/children). */
    suspend fun applyLineageShare(targetPlantId: Long?, share: ParsedLineageShare): String? {
        val all = plantDao.getAll()
        val target = targetPlantId?.let { id -> all.firstOrNull { it.id == id } }
            ?: all.firstOrNull { it.nickname.equals(share.nickname, ignoreCase = true) }
            ?: all.firstOrNull { p -> share.children.any { it.name.equals(p.nickname, ignoreCase = true) } }
            ?: return null

        val isSamePlant = target.nickname.equals(share.nickname, ignoreCase = true)
        val isListedAsChild = share.children.any { it.name.equals(target.nickname, ignoreCase = true) }
        val isListedAsParent = !share.parentName.isNullOrBlank() && share.parentName.equals(target.nickname, ignoreCase = true)

        val updated = when {
            isSamePlant -> target.copy(
                parentName = share.parentName ?: target.parentName,
                parentYear = share.parentYear ?: target.parentYear,
                childName = share.children.fold(target.childName) { acc, c -> mergeChildNames(acc, c.name) },
                childYear = share.children.firstOrNull()?.year ?: target.childYear,
            )
            isListedAsChild -> target.copy(
                parentName = share.nickname,
                parentYear = share.ownYear ?: target.parentYear,
            )
            isListedAsParent -> target.copy(
                childName = mergeChildNames(target.childName, share.nickname),
                childYear = share.ownYear ?: target.childYear,
            )
            else -> target.copy(
                parentName = share.nickname,
                parentYear = share.ownYear ?: target.parentYear,
            )
        }
        plantDao.update(updated)
        return updated.nickname
    }

    private fun mergeChildNames(existing: String?, addition: String?): String? {
        val add = addition?.trim()?.ifBlank { null } ?: return existing
        val list = existing?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
        if (list.any { it.equals(add, ignoreCase = true) }) return existing
        return (list + add).joinToString(", ")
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
        preferredWateringDays: Set<Int> = emptySet(),
    ) {
        val cleanNote = formatPlannerActionTitle(kind, note).take(120)
        val effectiveDueMs = if (kind == ReminderKind.CUTTING && preferredWateringDays.isNotEmpty()) {
            val zdt = Instant.ofEpochMilli(dueAtEpochMs).atZone(zoneId)
            val today = todayEpochDay()
            val vacations = vacationDao.getAll()
            val snappedDay = WateringSchedule.reblockExistingDay(
                currentTargetDay = zdt.toLocalDate().toEpochDay(),
                preferredDays = preferredWateringDays,
                vacations = vacations,
                todayEpochDay = today,
            )
            epochMsAt(snappedDay, zdt.hour, zdt.minute)
        } else {
            dueAtEpochMs
        }
        val existing = reminderDao.findByPlantKindAndNote(plantId, kind, cleanNote)
        if (existing != null) {
            reminderDao.updateDueById(existing.id, effectiveDueMs)
        } else {
            reminderDao.insert(
                ReminderEntity(
                    plantId = plantId,
                    kind = kind,
                    dueAtEpochMs = effectiveDueMs,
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
        private const val PLANNER_HOUR = 9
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
