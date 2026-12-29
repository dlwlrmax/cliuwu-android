package com.cliuwu.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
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

    private companion object {
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val SUBTITLE_LANGUAGE = stringPreferencesKey("subtitle_language")
    }
}
