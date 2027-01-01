package com.leaflover.app.data

import android.content.Context
import android.content.SharedPreferences
import com.leaflover.app.domain.ALL_SHOPS_KEY
import com.leaflover.app.domain.WateringSchedule
import com.leaflover.app.ui.components.PolaroidVisualConfig
import com.leaflover.app.ui.components.SwipePhysicsConfig
import com.leaflover.app.ui.components.WoodBackboardId
import com.leaflover.app.ui.theme.AppThemeId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val aiEnabled: Boolean = true,
    val geminiApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val remindersEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = true,
    val preferredShopKey: String = ALL_SHOPS_KEY,
    val themeKey: String = AppThemeId.BOTANICAL_FOREST.key,
    /** Selected generative horizontal wood backboard behind plant Polaroids (independent of theme). */
    val woodBackboardKey: String = WoodBackboardId.RUSTIC_HEARTH.key,
    /** ISO day-of-week numbers (1=Mon..7=Sun). Empty means flexible (any day). */
    val preferredWateringDays: Set<Int> = emptySet(),
    /** Optional friendly UI-only caretaker replies in Hausmeister chat (never exported to .zip). */
    val hausmeisterRepliesEnabled: Boolean = true,
    /** Tunable swipe physics (hardness, acceleration, deceleration) for main tabs & plant side-slide. */
    val swipePhysics: SwipePhysicsConfig = SwipePhysicsConfig.Default,
    /** Once frozen by the user, keeps the calibrated swipe physics while hiding the slider in Settings. */
    val swipePhysicsLocked: Boolean = false,
    /** Live-tunable Polaroid/sticker geometry and Family info-card opacity. */
    val polaroidVisual: PolaroidVisualConfig = PolaroidVisualConfig.Default,
    /** Once frozen by the user, keeps calibrated Polaroid/sticker/opacity values and hides sliders. */
    val polaroidVisualLocked: Boolean = false,
) {
    val hasGeminiKey: Boolean
        get() = geminiApiKey.isNotBlank()

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
    }
}

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun read(): AppSettings = AppSettings(
        aiEnabled = if (prefs.contains(KEY_AI_ENABLED)) {
            prefs.getBoolean(KEY_AI_ENABLED, true)
        } else {
            prefs.getBoolean(LEGACY_KEY_TELEGRAM, true)
        },
        geminiApiKey = prefs.getString(KEY_GEMINI_API_KEY, "") ?: "",
        geminiModel = prefs.getString(KEY_GEMINI_MODEL, AppSettings.DEFAULT_GEMINI_MODEL)
            .orEmpty()
            .ifBlank { AppSettings.DEFAULT_GEMINI_MODEL },
        remindersEnabled = prefs.getBoolean(KEY_REMINDERS, true),
        quietHoursEnabled = prefs.getBoolean(KEY_QUIET_HOURS, true),
        preferredShopKey = prefs.getString(KEY_PREFERRED_SHOP, ALL_SHOPS_KEY) ?: ALL_SHOPS_KEY,
        themeKey = AppThemeId.fromKey(prefs.getString(KEY_THEME, AppThemeId.BOTANICAL_FOREST.key)).key,
        woodBackboardKey = WoodBackboardId.fromKey(prefs.getString(KEY_WOOD_BACKBOARD, WoodBackboardId.RUSTIC_HEARTH.key)).key,
        preferredWateringDays = WateringSchedule.decodeDays(prefs.getString(KEY_WATERING_DAYS, "")),
        hausmeisterRepliesEnabled = prefs.getBoolean(KEY_HAUSMEISTER_REPLIES, true),
        swipePhysics = SwipePhysicsConfig(
            hardness = prefs.getFloat(KEY_SWIPE_HARDNESS, SwipePhysicsConfig.DEFAULT_VALUE),
            acceleration = prefs.getFloat(KEY_SWIPE_ACCELERATION, SwipePhysicsConfig.DEFAULT_VALUE),
            deceleration = prefs.getFloat(KEY_SWIPE_DECELERATION, SwipePhysicsConfig.DEFAULT_DECELERATION),
        ).normalized(),
        swipePhysicsLocked = prefs.getBoolean(KEY_SWIPE_LOCKED, false),
        polaroidVisual = PolaroidVisualConfig(
            tapeLengthScale = prefs.getFloat(KEY_POLAROID_TAPE_LENGTH, PolaroidVisualConfig.DEFAULT_TAPE_LENGTH_SCALE),
            tapeWidthScale = prefs.getFloat(KEY_POLAROID_TAPE_WIDTH, PolaroidVisualConfig.DEFAULT_TAPE_WIDTH_SCALE),
            tapeAngleVariationDeg = prefs.getFloat(KEY_POLAROID_TAPE_ANGLE, PolaroidVisualConfig.DEFAULT_TAPE_ANGLE_VARIATION_DEG),
            polaroidAngleVariationDeg = prefs.getFloat(KEY_POLAROID_ANGLE, PolaroidVisualConfig.DEFAULT_POLAROID_ANGLE_VARIATION_DEG),
            plantInfoOpacity = prefs.getFloat(KEY_PLANT_INFO_OPACITY, PolaroidVisualConfig.DEFAULT_PLANT_INFO_OPACITY),
        ).normalized(),
        polaroidVisualLocked = prefs.getBoolean(KEY_POLAROID_VISUAL_LOCKED, false),
    )

    fun setAiEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_AI_ENABLED, value).apply()
        _settings.value = _settings.value.copy(aiEnabled = value)
    }

    fun setGeminiApiKey(value: String) {
        val cleaned = value.trim()
        prefs.edit()
            .putString(KEY_GEMINI_API_KEY, cleaned)
            .remove(KEY_GEMINI_VERIFIED_AT)
            .apply()
        _settings.value = _settings.value.copy(geminiApiKey = cleaned)
    }

    fun markGeminiVerified(model: String, nowMs: Long = System.currentTimeMillis()) {
        val cleaned = model.trim().ifBlank { AppSettings.DEFAULT_GEMINI_MODEL }
        prefs.edit()
            .putString(KEY_GEMINI_MODEL, cleaned)
            .putLong(KEY_GEMINI_VERIFIED_AT, nowMs)
            .apply()
        _settings.value = _settings.value.copy(geminiModel = cleaned)
    }

    /** Avoids waking the cellular/Wi-Fi modem on every cold start when Gemini was verified within [ttlMs]. */
    fun needsGeminiStartupCheck(
        nowMs: Long = System.currentTimeMillis(),
        ttlMs: Long = GEMINI_VERIFY_TTL_MS,
    ): Boolean {
        val current = _settings.value
        if (!current.aiEnabled || !current.hasGeminiKey) return false
        val last = prefs.getLong(KEY_GEMINI_VERIFIED_AT, 0L)
        return last <= 0L || (nowMs - last) >= ttlMs
    }

    fun setGeminiModel(value: String) {
        val cleaned = value.trim().ifBlank { AppSettings.DEFAULT_GEMINI_MODEL }
        prefs.edit().putString(KEY_GEMINI_MODEL, cleaned).apply()
        _settings.value = _settings.value.copy(geminiModel = cleaned)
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

    fun setThemeKey(value: String) {
        val canonical = AppThemeId.fromKey(value).key
        prefs.edit().putString(KEY_THEME, canonical).apply()
        _settings.value = _settings.value.copy(themeKey = canonical)
    }

    fun setWoodBackboardKey(value: String) {
        val canonical = WoodBackboardId.fromKey(value).key
        prefs.edit().putString(KEY_WOOD_BACKBOARD, canonical).apply()
        _settings.value = _settings.value.copy(woodBackboardKey = canonical)
    }

    fun setPreferredWateringDays(days: Set<Int>) {
        val normalized = days.filter { it in 1..7 }.toSet()
        prefs.edit().putString(KEY_WATERING_DAYS, WateringSchedule.encodeDays(normalized)).apply()
        _settings.value = _settings.value.copy(preferredWateringDays = normalized)
    }

    fun setHausmeisterRepliesEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_HAUSMEISTER_REPLIES, value).apply()
        _settings.value = _settings.value.copy(hausmeisterRepliesEnabled = value)
    }

    fun setSwipePhysics(physics: SwipePhysicsConfig) {
        val clean = physics.normalized()
        prefs.edit()
            .putFloat(KEY_SWIPE_HARDNESS, clean.hardness)
            .putFloat(KEY_SWIPE_ACCELERATION, clean.acceleration)
            .putFloat(KEY_SWIPE_DECELERATION, clean.deceleration)
            .apply()
        _settings.value = _settings.value.copy(swipePhysics = clean)
    }

    fun setSwipePhysicsLocked(locked: Boolean) {
        prefs.edit().putBoolean(KEY_SWIPE_LOCKED, locked).apply()
        _settings.value = _settings.value.copy(swipePhysicsLocked = locked)
    }

    fun setPolaroidVisual(config: PolaroidVisualConfig) {
        val clean = config.normalized()
        prefs.edit()
            .putFloat(KEY_POLAROID_TAPE_LENGTH, clean.tapeLengthScale)
            .putFloat(KEY_POLAROID_TAPE_WIDTH, clean.tapeWidthScale)
            .putFloat(KEY_POLAROID_TAPE_ANGLE, clean.tapeAngleVariationDeg)
            .putFloat(KEY_POLAROID_ANGLE, clean.polaroidAngleVariationDeg)
            .putFloat(KEY_PLANT_INFO_OPACITY, clean.plantInfoOpacity)
            .apply()
        _settings.value = _settings.value.copy(polaroidVisual = clean)
    }

    fun setPolaroidVisualLocked(locked: Boolean) {
        prefs.edit().putBoolean(KEY_POLAROID_VISUAL_LOCKED, locked).apply()
        _settings.value = _settings.value.copy(polaroidVisualLocked = locked)
    }

    companion object {
        const val PREFS = "leavelover_settings"
        private const val KEY_AI_ENABLED = "ai_enabled"
        private const val LEGACY_KEY_TELEGRAM = "telegram_connected"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_GEMINI_VERIFIED_AT = "gemini_verified_at_ms"
        private const val GEMINI_VERIFY_TTL_MS = 6L * 60L * 60L * 1000L // 6 hours
        private const val KEY_REMINDERS = "reminders_enabled"
        private const val KEY_QUIET_HOURS = "quiet_hours_enabled"
        private const val KEY_PREFERRED_SHOP = "preferred_shop"
        private const val KEY_THEME = "theme_key"
        private const val KEY_WOOD_BACKBOARD = "wood_backboard"
        private const val KEY_WATERING_DAYS = "preferred_watering_days"
        private const val KEY_HAUSMEISTER_REPLIES = "hausmeister_replies_enabled"
        private const val KEY_SWIPE_HARDNESS = "swipe_hardness"
        private const val KEY_SWIPE_ACCELERATION = "swipe_acceleration"
        private const val KEY_SWIPE_DECELERATION = "swipe_deceleration"
        private const val KEY_SWIPE_LOCKED = "swipe_physics_locked"
        private const val KEY_POLAROID_TAPE_LENGTH = "polaroid_tape_length"
        private const val KEY_POLAROID_TAPE_WIDTH = "polaroid_tape_width"
        private const val KEY_POLAROID_TAPE_ANGLE = "polaroid_tape_angle"
        private const val KEY_POLAROID_ANGLE = "polaroid_angle"
        private const val KEY_PLANT_INFO_OPACITY = "plant_info_opacity"
        private const val KEY_POLAROID_VISUAL_LOCKED = "polaroid_visual_locked"
    }
}
