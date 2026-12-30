package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.novaDataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_settings")

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val ANIMATED_BG = booleanPreferencesKey("animated_bg")
        val DEFAULT_WATCH = stringPreferencesKey("default_watch")
        val OMNISAVE_TOKEN = stringPreferencesKey("omnisave_token")
        val WATCHLIST_IDS = stringSetPreferencesKey("saved_watchlist_ids")
    }

    val settingsFlow: Flow<AppSettings> = context.novaDataStore.data.map { prefs ->
        AppSettings(
            audioQuality = prefs[Keys.AUDIO_QUALITY] ?: "320kbps",
            animatedBackground = prefs[Keys.ANIMATED_BG] ?: true,
            defaultWatchFilter = prefs[Keys.DEFAULT_WATCH] ?: "all"
        )
    }

    suspend fun setAudioQuality(quality: String) {
        context.novaDataStore.edit { it[Keys.AUDIO_QUALITY] = quality }
    }

    suspend fun setAnimatedBackground(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.ANIMATED_BG] = enabled }
    }

    suspend fun setDefaultWatchFilter(filter: String) {
        context.novaDataStore.edit { it[Keys.DEFAULT_WATCH] = filter }
    }

    suspend fun getOmniSaveToken(): String? =
        context.novaDataStore.data.first()[Keys.OMNISAVE_TOKEN]

    suspend fun saveOmniSaveToken(token: String) {
        context.novaDataStore.edit { it[Keys.OMNISAVE_TOKEN] = token }
    }

    suspend fun clearOmniSaveToken() {
        context.novaDataStore.edit { it.remove(Keys.OMNISAVE_TOKEN) }
    }

    val watchlistIdsFlow: Flow<Set<String>> = context.novaDataStore.data.map { prefs ->
        prefs[Keys.WATCHLIST_IDS] ?: emptySet()
    }

    suspend fun toggleWatchlistId(subjectId: String): Boolean {
        var isNowSaved = false
        context.novaDataStore.edit { prefs ->
            val current = prefs[Keys.WATCHLIST_IDS] ?: emptySet()
            if (current.contains(subjectId)) {
                prefs[Keys.WATCHLIST_IDS] = current - subjectId
                isNowSaved = false
            } else {
                prefs[Keys.WATCHLIST_IDS] = current + subjectId
                isNowSaved = true
            }
        }
        return isNowSaved
    }
}
