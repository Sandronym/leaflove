package com.leaflover.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.leaflover.app.domain.ChatMode
import com.leaflover.app.domain.HiddenPriority

@Entity(tableName = "plants")
data class PlantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nickname: String,
    val scientificName: String,
    val germanName: String? = null,
    val room: String,
    val waterAmountMl: Int,
    val waterIntervalDays: Int,
    val potType: String,
    val toxicToPets: Boolean,
    val light: String,
    val substrate: String,
    val fertilizeDays: Int,
    val imageRes: String,
    val heroImageRes: String,
    val lastWateredEpochDay: Long? = null,
    val nextWateringEpochDay: Long,
    val snoozedUntilEpochMs: Long? = null,
    val parentName: String? = null,
    val parentYear: Int? = null,
    val ownYear: Int,
    val childName: String? = null,
    val childYear: Int? = null,
    val createdAtEpochMs: Long,
    val potSizeCm: Int? = null,
    val leafCount: Int? = null,
    val leafSizeCm: Int? = null,
    val personaKey: String? = null,
)

@Entity(tableName = "vacations")
data class VacationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startEpochDay: Long,
    val endEpochDay: Long,
)

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = PlantEntity::class,
            parentColumns = ["id"],
            childColumns = ["plantId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("plantId")],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val plantId: Long,
    val kind: String = ReminderKind.WATER,
    val dueAtEpochMs: Long,
    val enabled: Boolean = true,
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "note") val note: String = "",
)

object ReminderKind {
    const val WATER = "water"
    const val SEASONAL = "seasonal"
    const val CUTTING = "cutting"
    const val TREATMENT = "treatment"
    const val PURCHASE = "purchase"
    const val NEIGHBOR = "neighbor"
}

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["scopeType", "scopeKey"], name = "index_messages_scope"),
        Index(value = ["createdAtEpochMs"], name = "index_messages_created"),
    ],
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** "plant", "genus" or "user" */
    val scopeType: String,
    val scopeKey: String,
    /** "plant", "user" or "plantdoc" */
    val sender: String,
    val text: String,
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "health_relevant") val healthRelevant: Boolean = false,
    /** "chat" for the plant chat, "plantdoc" for PlantDoc AI. */
    @ColumnInfo(name = "chat_mode") val chatMode: String = ChatMode.CHAT.wire,
    /** Invisible priority marker: 0 normal, 1 important, 2 health. Never rendered. */
    @ColumnInfo(name = "priority") val priority: Int = HiddenPriority.NORMAL,
    /** "text", "photo_question" or "health_card" */
    val kind: String,
    val photoKey: String? = null,
    val diagnosisTitle: String? = null,
    val diagnosisBody: String? = null,
    val treatmentTip: String? = null,
    val productKey: String? = null,
    /** Products PlantDoc recommended with this message, as JSON. */
    @ColumnInfo(name = "products_json") val productsJson: String? = null,
)
