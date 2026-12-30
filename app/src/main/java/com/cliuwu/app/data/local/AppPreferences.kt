package com.cliuwu.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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

    suspend fun setSubtitleLanguage(language: String) {
        dataStore.edit { prefs -> prefs[SUBTITLE_LANGUAGE] = language }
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
        val DEFAULT_ADDONS_SEEDED = booleanPreferencesKey("default_addons_seeded")
        val DEFAULT_ADDON_PROCESSED = stringSetPreferencesKey("default_addon_processed")
        val DEFAULT_ADDON_FAILURES = stringPreferencesKey("default_addon_failures")
    }
}
