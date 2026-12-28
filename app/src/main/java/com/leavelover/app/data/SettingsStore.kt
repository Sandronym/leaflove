package com.leavelover.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val telegramConnected: Boolean = true,
    val remindersEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = true,
)

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun read(): AppSettings = AppSettings(
        telegramConnected = prefs.getBoolean(KEY_TELEGRAM, true),
        remindersEnabled = prefs.getBoolean(KEY_REMINDERS, true),
        quietHoursEnabled = prefs.getBoolean(KEY_QUIET_HOURS, true),
    )

    fun setTelegramConnected(value: Boolean) {
        prefs.edit().putBoolean(KEY_TELEGRAM, value).apply()
        _settings.value = _settings.value.copy(telegramConnected = value)
    }

    fun setRemindersEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDERS, value).apply()
        _settings.value = _settings.value.copy(remindersEnabled = value)
    }

    fun setQuietHoursEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_QUIET_HOURS, value).apply()
        _settings.value = _settings.value.copy(quietHoursEnabled = value)
    }

    companion object {
        const val PREFS = "leavelover_settings"
        private const val KEY_TELEGRAM = "telegram_connected"
        private const val KEY_REMINDERS = "reminders_enabled"
        private const val KEY_QUIET_HOURS = "quiet_hours_enabled"
    }
}
