package com.cliuwu.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cliuwu.app.data.account.StremioSession
import com.cliuwu.app.player.MpvConfig
import com.cliuwu.app.player.SubtitleStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.cliuwuDataStore by preferencesDataStore(name = "cliuwu_preferences")

class AppPreferences(context: Context) {
    private val dataStore = context.applicationContext.cliuwuDataStore

    val autoPlayNext: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[AUTO_PLAY_NEXT] ?: true
    }

    val subtitleLanguage: Flow<String> = dataStore.data.map { prefs ->
        prefs[SUBTITLE_LANGUAGE] ?: "vie"
    }

    val subtitleStyle: Flow<SubtitleStyle> = dataStore.data.map { prefs ->
        SubtitleStyle(
            fontSize = (prefs[SUBTITLE_FONT_SIZE] ?: 55).coerceIn(30, 80),
            fontFamily = MpvConfig.normalizeFontFamily(prefs[SUBTITLE_FONT] ?: "sans-serif"),
            color = MpvConfig.normalizeSubtitleColor(prefs[SUBTITLE_COLOR] ?: "#FFFFFF"),
            outlineSize = (prefs[SUBTITLE_OUTLINE] ?: 3.0).coerceIn(0.0, 8.0),
            position = (prefs[SUBTITLE_POSITION] ?: 90).coerceIn(10, 100),
            bold = prefs[SUBTITLE_BOLD] ?: false,
            italic = prefs[SUBTITLE_ITALIC] ?: false,
        )
    }

    val defaultPlaybackSpeed: Flow<Double> = dataStore.data.map { prefs ->
        (prefs[DEFAULT_PLAYBACK_SPEED] ?: 1.0).coerceIn(0.25, 3.0)
    }

    val hardwareDecoding: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[HARDWARE_DECODING] ?: true
    }

    val stremioAuthKey: Flow<String> = dataStore.data.map { prefs -> prefs[STREMIO_AUTH_KEY].orEmpty() }
    val stremioEmail: Flow<String> = dataStore.data.map { prefs -> prefs[STREMIO_EMAIL].orEmpty() }
    val stremioDisplayName: Flow<String> = dataStore.data.map { prefs -> prefs[STREMIO_NAME].orEmpty() }

    val defaultAddonsSeeded: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[DEFAULT_ADDONS_SEEDED] ?: false
    }

    val defaultAddonProcessed: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[DEFAULT_ADDON_PROCESSED] ?: emptySet()
    }

    val defaultAddonFailureAttempts: Flow<Map<String, Int>> = dataStore.data.map { prefs ->
        decodeAttempts(prefs[DEFAULT_ADDON_FAILURES])
    }

    suspend fun setDefaultAddonsSeeded(seeded: Boolean) {
        dataStore.edit { prefs -> prefs[DEFAULT_ADDONS_SEEDED] = seeded }
    }

    suspend fun markDefaultAddonProcessed(url: String) {
        dataStore.edit { prefs ->
            prefs[DEFAULT_ADDON_PROCESSED] = (prefs[DEFAULT_ADDON_PROCESSED] ?: emptySet()) + url
        }
    }

    suspend fun setDefaultAddonFailureAttempts(url: String, attempts: Int) {
        dataStore.edit { prefs ->
            val updated = decodeAttempts(prefs[DEFAULT_ADDON_FAILURES]).toMutableMap()
            if (attempts <= 0) {
                updated.remove(url)
            } else {
                updated[url] = attempts
            }
            prefs[DEFAULT_ADDON_FAILURES] = if (updated.isEmpty()) {
                ""
            } else {
                updated.entries.joinToString("\n") { (key, value) -> "$value\t$key" }
            }
        }
    }

    private fun decodeAttempts(raw: String?): Map<String, Int> =
        raw.orEmpty().lineSequence().mapNotNull { line ->
            val separator = line.indexOf('\t')
            if (separator <= 0) return@mapNotNull null
            val count = line.substring(0, separator).toIntOrNull() ?: return@mapNotNull null
            line.substring(separator + 1) to count
        }.toMap()

    suspend fun setAutoPlayNext(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun toggleAutoPlayNext() {
        dataStore.edit { prefs ->
            prefs[AUTO_PLAY_NEXT] = !(prefs[AUTO_PLAY_NEXT] ?: true)
        }
    }

    suspend fun setSubtitleLanguage(language: String) {
        dataStore.edit { prefs -> prefs[SUBTITLE_LANGUAGE] = language }
    }

    suspend fun setSubtitleFontSize(size: Int) {
        dataStore.edit { prefs -> prefs[SUBTITLE_FONT_SIZE] = size.coerceIn(30, 80) }
    }

    suspend fun setSubtitleFont(fontFamily: String) {
        dataStore.edit { prefs ->
            prefs[SUBTITLE_FONT] = MpvConfig.normalizeFontFamily(fontFamily)
        }
    }

    suspend fun setSubtitleColor(color: String) {
        dataStore.edit { prefs ->
            prefs[SUBTITLE_COLOR] = MpvConfig.normalizeSubtitleColor(color)
        }
    }

    suspend fun adjustSubtitleFontSize(delta: Int) {
        dataStore.edit { prefs ->
            val current = (prefs[SUBTITLE_FONT_SIZE] ?: 55).coerceIn(30, 80)
            prefs[SUBTITLE_FONT_SIZE] = (current + delta).coerceIn(30, 80)
        }
    }

    suspend fun adjustSubtitleOutlineSize(delta: Double) {
        dataStore.edit { prefs ->
            val current = (prefs[SUBTITLE_OUTLINE] ?: 3.0).coerceIn(0.0, 8.0)
            prefs[SUBTITLE_OUTLINE] = (current + delta).coerceIn(0.0, 8.0)
        }
    }

    suspend fun adjustSubtitlePosition(delta: Int) {
        dataStore.edit { prefs ->
            val current = (prefs[SUBTITLE_POSITION] ?: 90).coerceIn(10, 100)
            prefs[SUBTITLE_POSITION] = (current + delta).coerceIn(10, 100)
        }
    }

    suspend fun setSubtitleOutlineSize(size: Double) {
        dataStore.edit { prefs -> prefs[SUBTITLE_OUTLINE] = size.coerceIn(0.0, 8.0) }
    }

    suspend fun setSubtitlePosition(position: Int) {
        dataStore.edit { prefs -> prefs[SUBTITLE_POSITION] = position.coerceIn(10, 100) }
    }

    suspend fun setSubtitleBold(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[SUBTITLE_BOLD] = enabled }
    }

    suspend fun toggleSubtitleBold() {
        dataStore.edit { prefs ->
            prefs[SUBTITLE_BOLD] = !(prefs[SUBTITLE_BOLD] ?: false)
        }
    }

    suspend fun setSubtitleItalic(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[SUBTITLE_ITALIC] = enabled }
    }

    suspend fun toggleSubtitleItalic() {
        dataStore.edit { prefs ->
            prefs[SUBTITLE_ITALIC] = !(prefs[SUBTITLE_ITALIC] ?: false)
        }
    }

    suspend fun setDefaultPlaybackSpeed(speed: Double) {
        dataStore.edit { prefs -> prefs[DEFAULT_PLAYBACK_SPEED] = speed.coerceIn(0.25, 3.0) }
    }

    suspend fun toggleHardwareDecoding() {
        dataStore.edit { prefs ->
            prefs[HARDWARE_DECODING] = !(prefs[HARDWARE_DECODING] ?: true)
        }
    }

    suspend fun setStremioSession(session: StremioSession) {
        dataStore.edit { prefs ->
            prefs[STREMIO_AUTH_KEY] = session.authKey
            prefs[STREMIO_EMAIL] = session.email.orEmpty()
            prefs[STREMIO_NAME] = session.displayName.orEmpty()
        }
    }

    suspend fun clearStremioSession() {
        dataStore.edit { prefs ->
            prefs.remove(STREMIO_AUTH_KEY)
            prefs.remove(STREMIO_EMAIL)
            prefs.remove(STREMIO_NAME)
        }
    }

    suspend fun clearResumePositions() {
        dataStore.edit { prefs ->
            val keys = prefs.asMap().keys.filter { it.name.startsWith(com.cliuwu.app.player.PlaybackResume.positionKey("")) }
            keys.forEach { prefs.remove(it) }
        }
    }

    suspend fun resumePositionMs(key: String): Long =
        dataStore.data.first()[longPreferencesKey(key)] ?: 0L

    suspend fun setResumePositionMs(key: String, positionMs: Long) {
        dataStore.edit { prefs ->
            val preferenceKey = longPreferencesKey(key)
            if (positionMs > 0L) {
                prefs[preferenceKey] = positionMs
            } else {
                prefs.remove(preferenceKey)
            }
        }
    }

    suspend fun clearResumePosition(key: String) {
        dataStore.edit { prefs -> prefs.remove(longPreferencesKey(key)) }
    }

    private companion object {
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val SUBTITLE_LANGUAGE = stringPreferencesKey("subtitle_language")
        val SUBTITLE_FONT_SIZE = intPreferencesKey("subtitle_font_size")
        val SUBTITLE_FONT = stringPreferencesKey("subtitle_font")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitle_color")
        val SUBTITLE_OUTLINE = doublePreferencesKey("subtitle_outline")
        val SUBTITLE_POSITION = intPreferencesKey("subtitle_position")
        val SUBTITLE_BOLD = booleanPreferencesKey("subtitle_bold")
        val SUBTITLE_ITALIC = booleanPreferencesKey("subtitle_italic")
        val DEFAULT_PLAYBACK_SPEED = doublePreferencesKey("default_playback_speed")
        val HARDWARE_DECODING = booleanPreferencesKey("hardware_decoding")
        val STREMIO_AUTH_KEY = stringPreferencesKey("stremio_auth_key")
        val STREMIO_EMAIL = stringPreferencesKey("stremio_email")
        val STREMIO_NAME = stringPreferencesKey("stremio_name")
        val DEFAULT_ADDONS_SEEDED = booleanPreferencesKey("default_addons_seeded")
        val DEFAULT_ADDON_PROCESSED = stringSetPreferencesKey("default_addon_processed")
        val DEFAULT_ADDON_FAILURES = stringPreferencesKey("default_addon_failures")
    }
}
