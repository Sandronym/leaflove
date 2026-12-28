package com.leaflover.app.data

import com.leaflover.app.domain.ALL_SHOPS_KEY
import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val telegramConnected: Boolean = true,
    val remindersEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = true,
    val preferredShopKey: String = ALL_SHOPS_KEY,
    val apiBaseUrl: String = DEFAULT_API_BASE_URL,
    val telegramBotUsername: String = "",
) {
    companion object {
        const val DEFAULT_API_BASE_URL = "http://127.0.0.1:8787"
    }
}

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun read(): AppSettings = AppSettings(
        telegramConnected = prefs.getBoolean(KEY_TELEGRAM, true),
        remindersEnabled = prefs.getBoolean(KEY_REMINDERS, true),
        quietHoursEnabled = prefs.getBoolean(KEY_QUIET_HOURS, true),
        preferredShopKey = prefs.getString(KEY_PREFERRED_SHOP, ALL_SHOPS_KEY) ?: ALL_SHOPS_KEY,
        apiBaseUrl = prefs.getString(KEY_API_BASE_URL, AppSettings.DEFAULT_API_BASE_URL)
            ?: AppSettings.DEFAULT_API_BASE_URL,
        telegramBotUsername = prefs.getString(KEY_TELEGRAM_BOT_USERNAME, "") ?: "",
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

    fun setPreferredShopKey(value: String) {
        prefs.edit().putString(KEY_PREFERRED_SHOP, value).apply()
        _settings.value = _settings.value.copy(preferredShopKey = value)
    }

    fun setApiBaseUrl(value: String) {
        val trimmed = value.trim().trimEnd('/')
        prefs.edit().putString(KEY_API_BASE_URL, trimmed).apply()
        _settings.value = _settings.value.copy(apiBaseUrl = trimmed)
    }

    fun setTelegramBotUsername(value: String) {
        val cleaned = value.trim().removePrefix("@")
        prefs.edit().putString(KEY_TELEGRAM_BOT_USERNAME, cleaned).apply()
        _settings.value = _settings.value.copy(telegramBotUsername = cleaned)
    }

    companion object {
        const val PREFS = "leavelover_settings"
        private const val KEY_TELEGRAM = "telegram_connected"
        private const val KEY_REMINDERS = "reminders_enabled"
        private const val KEY_QUIET_HOURS = "quiet_hours_enabled"
        private const val KEY_PREFERRED_SHOP = "preferred_shop"
        private const val KEY_API_BASE_URL = "api_base_url"
        private const val KEY_TELEGRAM_BOT_USERNAME = "telegram_bot_username"
    }
}
