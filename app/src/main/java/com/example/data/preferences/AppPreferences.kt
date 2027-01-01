package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.routaDataStore: DataStore<Preferences> by preferencesDataStore(name = "routa_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class AccentPreset { BLUE, TEAL, LAVENDER, SLATE, SAGE }
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    ARABIC("ar")
}
enum class SortOrder { CUSTOM, ALPHABETICAL, RECENTLY_USED }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val accentPreset: AccentPreset = AccentPreset.BLUE,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = true,
    val lockTimeoutSeconds: Int = 30,
    val hideCodesInBackground: Boolean = true,
    val screenshotProtection: Boolean = true,
    val clipboardClearSeconds: Int = 30,
    val duplicateDetection: Boolean = true,
    val hapticFeedback: Boolean = true,
    val animationsEnabled: Boolean = true,
    val defaultSort: SortOrder = SortOrder.CUSTOM
)

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val LANGUAGE = stringPreferencesKey("language")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val LOCK_TIMEOUT = intPreferencesKey("lock_timeout_seconds")
        val HIDE_IN_BACKGROUND = booleanPreferencesKey("hide_in_background")
        val SCREENSHOT_PROTECTION = booleanPreferencesKey("screenshot_protection")
        val CLIPBOARD_CLEAR = intPreferencesKey("clipboard_clear_seconds")
        val DUPLICATE_DETECTION = booleanPreferencesKey("duplicate_detection")
        val HAPTICS = booleanPreferencesKey("haptic_feedback")
        val ANIMATIONS = booleanPreferencesKey("animations_enabled")
        val DEFAULT_SORT = stringPreferencesKey("default_sort")
    }

    val settings: Flow<AppSettings> = context.routaDataStore.data.map { prefs ->
        AppSettings(
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: "") }
                .getOrDefault(ThemeMode.SYSTEM),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            accentPreset = runCatching { AccentPreset.valueOf(prefs[Keys.ACCENT_PRESET] ?: "") }
                .getOrDefault(AccentPreset.BLUE),
            language = runCatching { AppLanguage.valueOf(prefs[Keys.LANGUAGE] ?: "") }
                .getOrDefault(AppLanguage.SYSTEM),
            appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
            biometricEnabled = prefs[Keys.BIOMETRIC] ?: true,
            lockTimeoutSeconds = prefs[Keys.LOCK_TIMEOUT] ?: 30,
            hideCodesInBackground = prefs[Keys.HIDE_IN_BACKGROUND] ?: true,
            screenshotProtection = prefs[Keys.SCREENSHOT_PROTECTION] ?: true,
            clipboardClearSeconds = prefs[Keys.CLIPBOARD_CLEAR] ?: 30,
            duplicateDetection = prefs[Keys.DUPLICATE_DETECTION] ?: true,
            hapticFeedback = prefs[Keys.HAPTICS] ?: true,
            animationsEnabled = prefs[Keys.ANIMATIONS] ?: true,
            defaultSort = runCatching { SortOrder.valueOf(prefs[Keys.DEFAULT_SORT] ?: "") }
                .getOrDefault(SortOrder.CUSTOM)
        )
    }

    suspend fun setThemeMode(value: ThemeMode) = edit { it[Keys.THEME_MODE] = value.name }
    suspend fun setDynamicColor(value: Boolean) = edit { it[Keys.DYNAMIC_COLOR] = value }
    suspend fun setAccentPreset(value: AccentPreset) = edit { it[Keys.ACCENT_PRESET] = value.name }
    suspend fun setLanguage(value: AppLanguage) {
        context.getSharedPreferences(SYNC_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(SYNC_LANGUAGE_KEY, value.tag)
            .commit()
        edit { it[Keys.LANGUAGE] = value.name }
    }
    suspend fun setAppLockEnabled(value: Boolean) = edit { it[Keys.APP_LOCK] = value }
    suspend fun setBiometricEnabled(value: Boolean) = edit { it[Keys.BIOMETRIC] = value }
    suspend fun setLockTimeoutSeconds(value: Int) = edit { it[Keys.LOCK_TIMEOUT] = value }
    suspend fun setHideCodesInBackground(value: Boolean) = edit { it[Keys.HIDE_IN_BACKGROUND] = value }
    suspend fun setScreenshotProtection(value: Boolean) = edit { it[Keys.SCREENSHOT_PROTECTION] = value }
    suspend fun setClipboardClearSeconds(value: Int) = edit { it[Keys.CLIPBOARD_CLEAR] = value }
    suspend fun setDuplicateDetection(value: Boolean) = edit { it[Keys.DUPLICATE_DETECTION] = value }
    suspend fun setHapticFeedback(value: Boolean) = edit { it[Keys.HAPTICS] = value }
    suspend fun setAnimationsEnabled(value: Boolean) = edit { it[Keys.ANIMATIONS] = value }
    suspend fun setDefaultSort(value: SortOrder) = edit { it[Keys.DEFAULT_SORT] = value.name }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.routaDataStore.edit(block)
    }

    companion object {
        const val SYNC_PREFS_NAME = "routa_locale_cache"
        const val SYNC_LANGUAGE_KEY = "language_tag"

        fun readCachedLanguageTag(context: Context): String {
            return context.getSharedPreferences(SYNC_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(SYNC_LANGUAGE_KEY, "")
                .orEmpty()
        }
    }
}
