package com.leaflover.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantDao {
    @Query("SELECT * FROM plants ORDER BY id ASC")
    fun observeAll(): Flow<List<PlantEntity>>

    @Query("SELECT * FROM plants ORDER BY id ASC")
    suspend fun getAll(): List<PlantEntity>

    @Query("SELECT * FROM plants WHERE id = :id")
    suspend fun getById(id: Long): PlantEntity?

    @Query("SELECT COUNT(*) FROM plants")
    suspend fun count(): Int

    @Insert
    suspend fun insert(plant: PlantEntity): Long

    @Update
    suspend fun update(plant: PlantEntity)

    @Query(
        "UPDATE plants SET lastWateredEpochDay = :todayEpochDay, " +
            "nextWateringEpochDay = :nextEpochDay, snoozedUntilEpochMs = NULL WHERE id = :plantId",
    )
    suspend fun markWatered(plantId: Long, todayEpochDay: Long, nextEpochDay: Long)

    @Query("UPDATE plants SET snoozedUntilEpochMs = :untilEpochMs WHERE id = :plantId")
    suspend fun setSnooze(plantId: Long, untilEpochMs: Long?)

    @Query(
        "UPDATE plants SET nextWateringEpochDay = :nextEpochDay, " +
            "snoozedUntilEpochMs = :dueAtEpochMs WHERE id = :plantId",
    )
    suspend fun rescheduleWatering(plantId: Long, nextEpochDay: Long, dueAtEpochMs: Long)

    @Query("DELETE FROM plants WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM plants")
    suspend fun deleteAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY dueAtEpochMs ASC, id ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY dueAtEpochMs ASC, id ASC")
    suspend fun getAll(): List<ReminderEntity>

    @Insert
    suspend fun insert(reminder: ReminderEntity): Long

    @Insert
    suspend fun insertAll(reminders: List<ReminderEntity>)

    @Query("UPDATE reminders SET dueAtEpochMs = :dueAtEpochMs, enabled = 1 WHERE plantId = :plantId AND kind = 'water'")
    suspend fun updateDueForPlant(plantId: Long, dueAtEpochMs: Long): Int

    @Query("SELECT * FROM reminders WHERE plantId = :plantId AND kind = :kind AND note = :note LIMIT 1")
    suspend fun findByPlantKindAndNote(plantId: Long, kind: String, note: String): ReminderEntity?

    @Query("UPDATE reminders SET dueAtEpochMs = :dueAtEpochMs, enabled = 1 WHERE id = :id")
    suspend fun updateDueById(id: Long, dueAtEpochMs: Long): Int

    @Query("UPDATE reminders SET dueAtEpochMs = :dueAtEpochMs, note = :note, enabled = 1 WHERE id = :id")
    suspend fun updateById(id: Long, dueAtEpochMs: Long, note: String): Int

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM reminders")
    suspend fun deleteAll()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY createdAtEpochMs ASC, id ASC")
    fun observeAll(): Flow<List<MessageEntity>>

    @Query("SELECT COUNT(*) FROM messages")
    suspend fun count(): Int

    @Insert
    suspend fun insert(message: MessageEntity): Long

    @Insert
    suspend fun insertAll(messages: List<MessageEntity>)

    @Query("DELETE FROM messages WHERE scopeType = :scopeType AND scopeKey = :scopeKey")
    suspend fun deleteScope(scopeType: String, scopeKey: String)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()
}

@Dao
interface VacationDao {
    @Query("SELECT * FROM vacations ORDER BY startEpochDay ASC, id ASC")
    fun observeAll(): Flow<List<VacationEntity>>

    @Query("SELECT * FROM vacations ORDER BY startEpochDay ASC, id ASC")
    suspend fun getAll(): List<VacationEntity>

    @Insert
    suspend fun insert(vacation: VacationEntity): Long

    @Query("UPDATE vacations SET startEpochDay = :startEpochDay, endEpochDay = :endEpochDay WHERE id = :id")
    suspend fun updateById(id: Long, startEpochDay: Long, endEpochDay: Long): Int

    @Query("DELETE FROM vacations WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM vacations")
    suspend fun deleteAll()
}
