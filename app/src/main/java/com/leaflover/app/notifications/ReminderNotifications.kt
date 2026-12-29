package com.leaflover.app.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.leaflover.app.MainActivity
import com.leaflover.app.R
import com.leaflover.app.data.LeafLoverDatabase
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ReminderEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.data.SettingsStore
import com.leaflover.app.domain.dueUnnotifiedReminders
import com.leaflover.app.domain.formatPlannerActionTitle
import com.leaflover.app.domain.nextAlarmTriggerEpochMs
import com.leaflover.app.domain.reminderNotificationKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Local Android notification scheduling and display for watering and planner reminders.
 * Replaces Telegram push reminders so the app works completely standalone.
 */
object ReminderNotifications {
    const val CHANNEL_ID = "leaflover_reminders"
    const val ACTION_CHECK_REMINDERS = "com.leaflover.app.action.CHECK_REMINDERS"
    const val ACTION_MARK_WATERED = "com.leaflover.app.action.MARK_WATERED"
    const val EXTRA_PLANT_ID = "extra_plant_id"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

    private const val PREFS_NOTIFIED = "leaflover_notified_reminders"
    private const val KEY_NOTIFIED_SET = "notified_keys"
    private const val ALARM_REQUEST_CODE = 7101
    private const val TEST_NOTIFICATION_ID = 99001
    private const val GROUPED_WATER_NOTIFICATION_ID = 99002

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Gieß- & Pflege-Erinnerungen",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Benachrichtigungen für fällige Pflanzen und Planer-Termine."
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun scheduleNextAsync(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { scheduleNext(appContext) }
        }
    }

    suspend fun scheduleNext(context: Context) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        ensureChannel(appContext)
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return@withContext
        val pending = checkPendingIntent(appContext)
        val settings = SettingsStore(appContext).settings.value
        if (!settings.remindersEnabled) {
            alarmManager.cancel(pending)
            return@withContext
        }
        val db = LeafLoverDatabase.get(appContext)
        val reminders = db.reminderDao().getAll()
        val notifiedKeys = readNotifiedKeys(appContext)
        val nextMs = nextAlarmTriggerEpochMs(
            reminders = reminders,
            nowMs = System.currentTimeMillis(),
            notifiedKeys = notifiedKeys,
            quietHoursEnabled = settings.quietHoursEnabled,
        )
        if (nextMs == null) {
            alarmManager.cancel(pending)
            return@withContext
        }
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, pending)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun checkAndNotify(context: Context) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        ensureChannel(appContext)
        val settings = SettingsStore(appContext).settings.value
        if (!settings.remindersEnabled) {
            scheduleNext(appContext)
            return@withContext
        }
        val db = LeafLoverDatabase.get(appContext)
        val reminders = db.reminderDao().getAll()
        val plants = db.plantDao().getAll().associateBy { it.id }
        val notifiedKeys = readNotifiedKeys(appContext).toMutableSet()
        val nowMs = System.currentTimeMillis()
        val due = dueUnnotifiedReminders(
            reminders = reminders,
            nowMs = nowMs,
            notifiedKeys = notifiedKeys,
            quietHoursEnabled = settings.quietHoursEnabled,
        )

        if (due.isNotEmpty() && hasNotificationPermission(appContext)) {
            val manager = NotificationManagerCompat.from(appContext)
            val waterDue = due.filter { it.kind == ReminderKind.WATER && it.plantId in plants }
            val otherDue = due.filter { it.kind != ReminderKind.WATER && it.plantId in plants }

            // Block multiple simultaneous waterings into one clean summary notification.
            if (waterDue.size > 1) {
                val duePlants = waterDue.mapNotNull { plants[it.plantId] }
                postGroupedWateringNotification(appContext, manager, duePlants)
                waterDue.forEach { notifiedKeys.add(reminderNotificationKey(it.id, it.dueAtEpochMs)) }
            } else {
                waterDue.forEach { reminder ->
                    val plant = plants[reminder.plantId] ?: return@forEach
                    postReminderNotification(appContext, manager, reminder, plant)
                    notifiedKeys.add(reminderNotificationKey(reminder.id, reminder.dueAtEpochMs))
                }
            }
            otherDue.forEach { reminder ->
                val plant = plants[reminder.plantId] ?: return@forEach
                postReminderNotification(appContext, manager, reminder, plant)
                notifiedKeys.add(reminderNotificationKey(reminder.id, reminder.dueAtEpochMs))
            }
            pruneAndStoreNotifiedKeys(appContext, notifiedKeys, reminders)
        }
        scheduleNext(appContext)
    }

    @SuppressLint("MissingPermission")
    fun sendTestNotification(context: Context): Boolean {
        val appContext = context.applicationContext
        ensureChannel(appContext)
        if (!hasNotificationPermission(appContext)) return false
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_leaf)
            .setContentTitle("LeafLover Erinnerungen aktiv 🌿")
            .setContentText("So melden sich deine Pflanzen, wenn Gießen oder ein Termin ansteht.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(appContext, TEST_NOTIFICATION_ID))
            .build()
        NotificationManagerCompat.from(appContext).notify(TEST_NOTIFICATION_ID, notification)
        return true
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context.applicationContext).cancel(notificationId)
    }

    @SuppressLint("MissingPermission")
    private fun postReminderNotification(
        context: Context,
        manager: NotificationManagerCompat,
        reminder: ReminderEntity,
        plant: PlantEntity,
    ) {
        val notificationId = (reminder.id.toInt() and 0x7FFFFFFF).coerceAtLeast(100)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_leaf)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context, notificationId))

        if (reminder.kind == ReminderKind.WATER) {
            builder
                .setContentTitle("${plant.nickname} hat Durst 💧")
                .setContentText("${plant.waterAmountMl} ml · ${plant.room}")
                .addAction(
                    0,
                    "Gegossen",
                    markWateredPendingIntent(context, plant.id, notificationId),
                )
        } else {
            val actionLabel = formatPlannerActionTitle(reminder.kind, reminder.note)
            builder
                .setContentTitle("${plant.nickname}: $actionLabel 📅")
                .setContentText("${plant.room} · Im Planer eingetragen")
        }
        manager.notify(notificationId, builder.build())
    }

    @SuppressLint("MissingPermission")
    private fun postGroupedWateringNotification(
        context: Context,
        manager: NotificationManagerCompat,
        plants: List<PlantEntity>,
    ) {
        val summary = plants.joinToString(", ") { "${it.nickname} (${it.waterAmountMl} ml)" }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_leaf)
            .setContentTitle("${plants.size} Pflanzen sind heute zum Gießen dran 💧")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context, GROUPED_WATER_NOTIFICATION_ID))
            .build()
        manager.notify(GROUPED_WATER_NOTIFICATION_ID, notification)
    }

    private fun checkPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_CHECK_REMINDERS
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun markWateredPendingIntent(
        context: Context,
        plantId: Long,
        notificationId: Int,
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_MARK_WATERED
            putExtra(EXTRA_PLANT_ID, plantId)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getBroadcast(
            context,
            notificationId + 50_000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun readNotifiedKeys(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_NOTIFIED, Context.MODE_PRIVATE)
            .getStringSet(KEY_NOTIFIED_SET, null)
            .orEmpty()
            .toSet()

    private fun pruneAndStoreNotifiedKeys(
        context: Context,
        keys: Set<String>,
        currentReminders: List<ReminderEntity>,
    ) {
        val activeKeys = currentReminders.mapTo(mutableSetOf()) {
            reminderNotificationKey(it.id, it.dueAtEpochMs)
        }
        val kept = keys.filterTo(mutableSetOf()) { it in activeKeys }
        context.getSharedPreferences(PREFS_NOTIFIED, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_NOTIFIED_SET, kept)
            .apply()
    }
}
