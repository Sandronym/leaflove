package com.leaflover.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PlantEntity::class, ReminderEntity::class, MessageEntity::class, VacationEntity::class],
    version = 7,
    exportSchema = false,
)
abstract class LeafLoverDatabase : RoomDatabase() {
    abstract fun plantDao(): PlantDao
    abstract fun reminderDao(): ReminderDao
    abstract fun messageDao(): MessageDao
    abstract fun vacationDao(): VacationDao

    companion object {
        // Old spelling on purpose: renaming the file would lose existing data.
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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN products_json TEXT")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE plants ADD COLUMN germanName TEXT")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE plants ADD COLUMN potSizeCm INTEGER")
                db.execSQL("ALTER TABLE plants ADD COLUMN leafCount INTEGER")
                db.execSQL("ALTER TABLE plants ADD COLUMN leafSizeCm INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS vacations (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "startEpochDay INTEGER NOT NULL, endEpochDay INTEGER NOT NULL)",
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE plants ADD COLUMN personaKey TEXT")
            }
        }

        @Volatile
        private var instance: LeafLoverDatabase? = null

        fun get(context: Context): LeafLoverDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LeafLoverDatabase::class.java,
                    DB_NAME,
                ).addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                )
                    .build()
                    .also { instance = it }
            }
        }
    }
}
