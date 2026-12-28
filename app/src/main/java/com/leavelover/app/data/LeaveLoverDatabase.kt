package com.leavelover.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PlantEntity::class, ReminderEntity::class, MessageEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class LeaveLoverDatabase : RoomDatabase() {
    abstract fun plantDao(): PlantDao
    abstract fun reminderDao(): ReminderDao
    abstract fun messageDao(): MessageDao

    companion object {
        private const val DB_NAME = "leavelover.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE messages ADD COLUMN chat_mode TEXT NOT NULL DEFAULT 'chat'",
                )
                // Keep previously visible health entries in the PlantDoc timeline.
                db.execSQL(
                    "UPDATE messages SET chat_mode = 'plantdoc' " +
                        "WHERE sender = 'plantdoc' OR health_relevant = 1",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE reminders ADD COLUMN note TEXT NOT NULL DEFAULT ''",
                )
            }
        }

        @Volatile
        private var instance: LeaveLoverDatabase? = null

        fun get(context: Context): LeaveLoverDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LeaveLoverDatabase::class.java,
                    DB_NAME,
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
