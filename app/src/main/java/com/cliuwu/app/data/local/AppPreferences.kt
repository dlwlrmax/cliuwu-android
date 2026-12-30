package com.cliuwu.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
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
    }
}
