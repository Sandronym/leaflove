package com.leaflover.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.leaflover.app.data.LeafLoverRepository
import com.leaflover.app.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Handles scheduled reminder alarms, device reboot rescheduling, and notification actions. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ReminderNotifications.ACTION_CHECK_REMINDERS,
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    -> {
                        ReminderNotifications.checkAndNotify(appContext)
                    }

                    ReminderNotifications.ACTION_MARK_WATERED -> {
                        val plantId = intent.getLongExtra(ReminderNotifications.EXTRA_PLANT_ID, -1L)
                        val notificationId = intent.getIntExtra(ReminderNotifications.EXTRA_NOTIFICATION_ID, -1)
                        if (plantId > 0L) {
                            val days = SettingsStore(appContext).settings.value.preferredWateringDays
                            runCatching { LeafLoverRepository(appContext).markWatered(plantId, days) }
                        }
                        if (notificationId >= 0) {
                            ReminderNotifications.cancelNotification(appContext, notificationId)
                        }
                        ReminderNotifications.scheduleNext(appContext)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
