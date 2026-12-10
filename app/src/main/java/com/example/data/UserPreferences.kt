package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "airhub_lite_prefs")

data class CompanionPreferences(
    val liveRelayEnabled: Boolean = true,
    val developerMode: Boolean = false,
    val hasCompletedPermissionOnboarding: Boolean = false,
    val lastCatchUpTimestampMs: Long = 0L,
    val lastCatchUpStatus: String = "Scheduled hourly",
    val lastFcmToken: String = "",
    val lastRealtimeSeenMs: Long = 0L,
    val colorMode: String = "system", // system | light | dark
    val appThemeId: String = "default", // default | emerald | ocean | sunset | midnight | rose
    val callBackgroundId: String = "telegram-pattern",
    val vrtPrefs: VrtPrefs = VrtPrefs(),
    val fontId: String = "default", // default | sans | mono | editorial | compact
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val pinnedChatIds: List<String> = emptyList(),
    val recentEmojis: List<String> = listOf("❤️", "😂", "🔥", "👍", "😍", "🙏", "🎉", "😭"),
    val emojiSkinTone: String = "",
    val perChatThemes: Map<String, String> = emptyMap()
)

object ForegroundAppState {
    private val _isAppInForeground = MutableStateFlow(false)
    val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    @Volatile
    var activeConversationId: String? = null

    @Volatile
    var activeGroupId: String? = null

    @Volatile
    var activeCallId: String? = null

    fun setAppForeground(inForeground: Boolean) {
        _isAppInForeground.value = inForeground
    }
}

class UserPreferences(private val context: Context) {

    private object Keys {
        val LIVE_RELAY_ENABLED = booleanPreferencesKey("live_relay_enabled")
        val DEVELOPER_MODE = booleanPreferencesKey("developer_mode")
        val PERMISSION_ONBOARDING_DONE = booleanPreferencesKey("permission_onboarding_done")
        val LAST_CATCH_UP_MS = longPreferencesKey("last_catch_up_ms")
        val LAST_CATCH_UP_STATUS = stringPreferencesKey("last_catch_up_status")
        val LAST_FCM_TOKEN = stringPreferencesKey("last_fcm_token")
        val LAST_REALTIME_SEEN_MS = longPreferencesKey("last_realtime_seen_ms")
        val COLOR_MODE = stringPreferencesKey("color_mode")
        val APP_THEME_ID = stringPreferencesKey("app_theme_id")
        val CALL_BG_ID = stringPreferencesKey("call_bg_id")
        val VRT_ENABLED = booleanPreferencesKey("vrt_enabled")
        val VRT_DURATION_MS = intPreferencesKey("vrt_duration_ms")
        val VRT_INTERVAL_MS = intPreferencesKey("vrt_interval_ms")
        val VRT_OPACITY_FADE = booleanPreferencesKey("vrt_opacity_fade")
        val FONT_ID = stringPreferencesKey("font_id")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val PINNED_CHATS_JSON = stringPreferencesKey("pinned_chats_json")
        val RECENT_EMOJIS_JSON = stringPreferencesKey("recent_emojis_json")
        val EMOJI_SKIN_TONE = stringPreferencesKey("emoji_skin_tone")
        val PER_CHAT_THEMES_JSON = stringPreferencesKey("per_chat_themes_json")
    }

    val preferencesFlow: Flow<CompanionPreferences> = context.dataStore.data.map { prefs ->
        CompanionPreferences(
            liveRelayEnabled = prefs[Keys.LIVE_RELAY_ENABLED] ?: true,
            developerMode = prefs[Keys.DEVELOPER_MODE] ?: false,
            hasCompletedPermissionOnboarding = prefs[Keys.PERMISSION_ONBOARDING_DONE] ?: false,
            lastCatchUpTimestampMs = prefs[Keys.LAST_CATCH_UP_MS] ?: 0L,
            lastCatchUpStatus = prefs[Keys.LAST_CATCH_UP_STATUS] ?: "Scheduled hourly",
            lastFcmToken = prefs[Keys.LAST_FCM_TOKEN].orEmpty(),
            lastRealtimeSeenMs = prefs[Keys.LAST_REALTIME_SEEN_MS] ?: 0L,
            colorMode = prefs[Keys.COLOR_MODE] ?: "system",
            appThemeId = prefs[Keys.APP_THEME_ID] ?: "default",
            callBackgroundId = prefs[Keys.CALL_BG_ID] ?: "telegram-pattern",
            vrtPrefs = VrtPrefs(
                enabled = prefs[Keys.VRT_ENABLED] ?: true,
                durationMs = (prefs[Keys.VRT_DURATION_MS] ?: 550).coerceIn(450, 650),
                intervalMs = (prefs[Keys.VRT_INTERVAL_MS] ?: 3200).coerceIn(1800, 7000),
                opacityFade = prefs[Keys.VRT_OPACITY_FADE] ?: true
            ),
            fontId = prefs[Keys.FONT_ID] ?: "default",
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            pinnedChatIds = decodeStringList(prefs[Keys.PINNED_CHATS_JSON]),
            recentEmojis = decodeStringList(prefs[Keys.RECENT_EMOJIS_JSON]).ifEmpty {
                listOf("❤️", "😂", "🔥", "👍", "😍", "🙏", "🎉", "😭")
            },
            emojiSkinTone = prefs[Keys.EMOJI_SKIN_TONE].orEmpty(),
            perChatThemes = decodeStringMap(prefs[Keys.PER_CHAT_THEMES_JSON])
        )
    }

    suspend fun setLiveRelayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_RELAY_ENABLED] = enabled }
    }

    suspend fun setDeveloperMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEVELOPER_MODE] = enabled }
    }

    suspend fun setPermissionOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.PERMISSION_ONBOARDING_DONE] = completed }
    }

    suspend fun setColorMode(mode: String) {
        context.dataStore.edit { it[Keys.COLOR_MODE] = mode }
    }

    suspend fun setAppThemeId(themeId: String) {
        context.dataStore.edit { it[Keys.APP_THEME_ID] = themeId }
    }

    suspend fun setCallBackgroundId(bgId: String) {
        context.dataStore.edit { it[Keys.CALL_BG_ID] = bgId }
    }

    suspend fun setFontId(fontId: String) {
        context.dataStore.edit { it[Keys.FONT_ID] = fontId }
    }

    suspend fun setVrtPrefs(vrt: VrtPrefs) {
        context.dataStore.edit {
            it[Keys.VRT_ENABLED] = vrt.enabled
            it[Keys.VRT_DURATION_MS] = vrt.clampedDurationMs
            it[Keys.VRT_INTERVAL_MS] = vrt.clampedIntervalMs
            it[Keys.VRT_OPACITY_FADE] = vrt.opacityFade
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun togglePinnedChat(chatId: String) {
        context.dataStore.edit { prefs ->
            val current = decodeStringList(prefs[Keys.PINNED_CHATS_JSON]).toMutableList()
            if (current.contains(chatId)) current.remove(chatId) else current.add(0, chatId)
            prefs[Keys.PINNED_CHATS_JSON] = encodeStringList(current)
        }
    }

    suspend fun recordRecentEmoji(emoji: String) {
        context.dataStore.edit { prefs ->
            val current = decodeStringList(prefs[Keys.RECENT_EMOJIS_JSON]).toMutableList()
            current.remove(emoji)
            current.add(0, emoji)
            prefs[Keys.RECENT_EMOJIS_JSON] = encodeStringList(current.take(24))
        }
    }

    suspend fun setEmojiSkinTone(modifier: String) {
        context.dataStore.edit { it[Keys.EMOJI_SKIN_TONE] = modifier }
    }

    suspend fun setChatThemeOverride(chatKey: String, themeId: String?) {
        context.dataStore.edit { prefs ->
            val current = decodeStringMap(prefs[Keys.PER_CHAT_THEMES_JSON]).toMutableMap()
            if (themeId.isNullOrBlank()) current.remove(chatKey) else current[chatKey] = themeId
            prefs[Keys.PER_CHAT_THEMES_JSON] = encodeStringMap(current)
        }
    }

    suspend fun getLastCatchUpTimestampMs(): Long {
        return context.dataStore.data.first()[Keys.LAST_CATCH_UP_MS] ?: 0L
    }

    suspend fun recordCatchUpResult(timestampMs: Long, status: String) {
        context.dataStore.edit {
            it[Keys.LAST_CATCH_UP_MS] = timestampMs
            it[Keys.LAST_CATCH_UP_STATUS] = status
        }
    }

    suspend fun getLastRealtimeSeenMs(): Long {
        return context.dataStore.data.first()[Keys.LAST_REALTIME_SEEN_MS] ?: 0L
    }

    suspend fun updateLastRealtimeSeenMs(timestampMs: Long) {
        context.dataStore.edit {
            val prev = it[Keys.LAST_REALTIME_SEEN_MS] ?: 0L
            if (timestampMs > prev) {
                it[Keys.LAST_REALTIME_SEEN_MS] = timestampMs
            }
        }
    }

    suspend fun saveLastFcmToken(token: String) {
        context.dataStore.edit { it[Keys.LAST_FCM_TOKEN] = token }
    }

    suspend fun getLastFcmToken(): String {
        return context.dataStore.data.first()[Keys.LAST_FCM_TOKEN].orEmpty()
    }

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i)
                    if (v.isNotBlank()) add(v)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeStringList(list: List<String>): String =
        JSONArray(list).toString()

    private fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            buildMap {
                obj.keys().forEach { k ->
                    val v = obj.optString(k)
                    if (v.isNotBlank()) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeStringMap(map: Map<String, String>): String =
        org.json.JSONObject(map).toString()
}
