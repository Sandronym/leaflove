package com.leavelover.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PlantEntity::class, ReminderEntity::class, MessageEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class LeaveLoverDatabase : RoomDatabase() {
    abstract fun plantDao(): PlantDao
    abstract fun reminderDao(): ReminderDao
    abstract fun messageDao(): MessageDao

    companion object {
        private const val DB_NAME = "leavelover.db"

        @Volatile
        private var instance: LeaveLoverDatabase? = null

        fun get(context: Context): LeaveLoverDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LeaveLoverDatabase::class.java,
                    DB_NAME,
                ).build().also { instance = it }
            }
        }
    }
}
