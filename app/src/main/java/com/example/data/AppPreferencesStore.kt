package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.profDataStore: DataStore<Preferences> by preferencesDataStore(name = "prof_local_prefs")

enum class AccentMode(val wireValue: String, val label: String) {
    SYSTEM("system", "Android Default"),
    CUSTOM("custom", "Custom"),
    PROF("prof", "Match Prof");

    companion object {
        fun fromWire(raw: String?): AccentMode =
            entries.firstOrNull { it.wireValue == raw?.lowercase() } ?: SYSTEM
    }
}

enum class AppFontChoice(val wireValue: String, val label: String) {
    SOURCE_CODE_PRO("source_code_pro", "Source Code Pro"),
    SYSTEM("system", "System");

    companion object {
        fun fromWire(raw: String?): AppFontChoice =
            entries.firstOrNull { it.wireValue == raw?.lowercase() } ?: SOURCE_CODE_PRO
    }
}

data class LocalAppSettings(
    val accentMode: AccentMode = AccentMode.SYSTEM,
    val customAccentHex: String = "#3B82F6",
    val bubblesEnabled: Boolean = true,
    val overlayBubblesEnabled: Boolean = false,
    val pinnedSessionIds: List<String> = emptyList(),
    val activeSessionId: String? = null,
    val cachedThemeMode: ProfThemeMode = ProfThemeMode.DARK,
    val cachedReplyLength: Int = 3,
    val miniWindowWidthDp: Int = 340,
    val miniWindowHeightDp: Int = 420,
    val fontChoice: AppFontChoice = AppFontChoice.SOURCE_CODE_PRO,
    val fontScale: Float = 1.0f,
    val immersiveFullscreen: Boolean = false
)

class AppPreferencesStore(private val context: Context) {
    private object Keys {
        val ACCENT_MODE = stringPreferencesKey("accent_mode")
        val CUSTOM_ACCENT_HEX = stringPreferencesKey("custom_accent_hex")
        val BUBBLES_ENABLED = booleanPreferencesKey("bubbles_enabled")
        val OVERLAY_BUBBLES_ENABLED = booleanPreferencesKey("overlay_bubbles_enabled")
        val PINNED_SESSION_IDS = stringPreferencesKey("pinned_session_ids")
        val ACTIVE_SESSION_ID = stringPreferencesKey("active_session_id")
        val CACHED_THEME_MODE = stringPreferencesKey("cached_theme_mode")
        val CACHED_REPLY_LENGTH = intPreferencesKey("cached_reply_length")
        val MINI_WINDOW_WIDTH_DP = intPreferencesKey("mini_window_width_dp")
        val MINI_WINDOW_HEIGHT_DP = intPreferencesKey("mini_window_height_dp")
        val FONT_CHOICE = stringPreferencesKey("font_choice")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val IMMERSIVE_FULLSCREEN = booleanPreferencesKey("immersive_fullscreen")
    }

    val settings: Flow<LocalAppSettings> = context.profDataStore.data.map { prefs ->
        val rawPins = prefs[Keys.PINNED_SESSION_IDS].orEmpty()
        val parsedPins = rawPins.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .takeLast(8)
        LocalAppSettings(
            accentMode = AccentMode.fromWire(prefs[Keys.ACCENT_MODE]),
            customAccentHex = prefs[Keys.CUSTOM_ACCENT_HEX] ?: "#3B82F6",
            bubblesEnabled = prefs[Keys.BUBBLES_ENABLED] ?: true,
            overlayBubblesEnabled = prefs[Keys.OVERLAY_BUBBLES_ENABLED] ?: false,
            pinnedSessionIds = parsedPins,
            activeSessionId = prefs[Keys.ACTIVE_SESSION_ID]?.takeIf { it.isNotBlank() },
            cachedThemeMode = ProfThemeMode.fromWire(prefs[Keys.CACHED_THEME_MODE]),
            cachedReplyLength = (prefs[Keys.CACHED_REPLY_LENGTH] ?: 3).coerceIn(1, 5),
            miniWindowWidthDp = (prefs[Keys.MINI_WINDOW_WIDTH_DP] ?: 340).coerceIn(220, 1400),
            miniWindowHeightDp = (prefs[Keys.MINI_WINDOW_HEIGHT_DP] ?: 420).coerceIn(240, 1200),
            fontChoice = AppFontChoice.fromWire(prefs[Keys.FONT_CHOICE]),
            fontScale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(0.55f, 1.80f),
            immersiveFullscreen = prefs[Keys.IMMERSIVE_FULLSCREEN] ?: false
        )
    }

    suspend fun setAccentMode(mode: AccentMode) {
        context.profDataStore.edit { it[Keys.ACCENT_MODE] = mode.wireValue }
    }

    suspend fun setCustomAccentHex(hex: String) {
        val normalized = normalizeHex(hex)
        context.profDataStore.edit {
            it[Keys.CUSTOM_ACCENT_HEX] = normalized
            it[Keys.ACCENT_MODE] = AccentMode.CUSTOM.wireValue
        }
    }

    suspend fun setBubblesEnabled(enabled: Boolean) {
        context.profDataStore.edit { it[Keys.BUBBLES_ENABLED] = enabled }
    }

    suspend fun setOverlayBubblesEnabled(enabled: Boolean) {
        context.profDataStore.edit { it[Keys.OVERLAY_BUBBLES_ENABLED] = enabled }
    }

    suspend fun setPinnedSessionIds(ids: List<String>) {
        context.profDataStore.edit {
            it[Keys.PINNED_SESSION_IDS] = ids.distinct().takeLast(8).joinToString(",")
        }
    }

    suspend fun setActiveSessionId(sessionId: String?) {
        context.profDataStore.edit {
            if (sessionId.isNullOrBlank()) it.remove(Keys.ACTIVE_SESSION_ID)
            else it[Keys.ACTIVE_SESSION_ID] = sessionId
        }
    }

    suspend fun setCachedThemeMode(mode: ProfThemeMode) {
        context.profDataStore.edit { it[Keys.CACHED_THEME_MODE] = mode.wireValue }
    }

    suspend fun setCachedReplyLength(level: Int) {
        context.profDataStore.edit { it[Keys.CACHED_REPLY_LENGTH] = level.coerceIn(1, 5) }
    }

    suspend fun setMiniWindowSizeDp(widthDp: Int, heightDp: Int) {
        context.profDataStore.edit {
            it[Keys.MINI_WINDOW_WIDTH_DP] = widthDp.coerceIn(220, 1400)
            it[Keys.MINI_WINDOW_HEIGHT_DP] = heightDp.coerceIn(240, 1200)
        }
    }

    suspend fun setFontChoice(choice: AppFontChoice) {
        context.profDataStore.edit { it[Keys.FONT_CHOICE] = choice.wireValue }
    }

    suspend fun setFontScale(scale: Float) {
        context.profDataStore.edit { it[Keys.FONT_SCALE] = scale.coerceIn(0.55f, 1.80f) }
    }

    suspend fun setImmersiveFullscreen(enabled: Boolean) {
        context.profDataStore.edit { it[Keys.IMMERSIVE_FULLSCREEN] = enabled }
    }

    private fun normalizeHex(raw: String): String {
        val cleaned = raw.trim().removePrefix("#").uppercase()
        return if (cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'A'..'F' }) {
            "#$cleaned"
        } else {
            "#3B82F6"
        }
    }
}
