package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.RepeatMode
import com.example.data.model.SortOrder
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "user_preferences")

class UserPreferencesRepository(private val context: Context) {

    private object PreferencesKeys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val SHUFFLE_MODE = booleanPreferencesKey("shuffle_mode")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val LAST_SONG_ID = longPreferencesKey("last_song_id")
        val LAST_POSITION = longPreferencesKey("last_position")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { preferences ->
        val modeStr = preferences[PreferencesKeys.THEME_MODE] ?: ThemeMode.DARK.name
        try { ThemeMode.valueOf(modeStr) } catch (e: Exception) { ThemeMode.DARK }
    }

    val sortOrder: Flow<SortOrder> = context.dataStore.data.map { preferences ->
        val orderStr = preferences[PreferencesKeys.SORT_ORDER] ?: SortOrder.TITLE.name
        try { SortOrder.valueOf(orderStr) } catch (e: Exception) { SortOrder.TITLE }
    }

    val shuffleMode: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.SHUFFLE_MODE] ?: false
    }

    val repeatMode: Flow<RepeatMode> = context.dataStore.data.map { preferences ->
        val modeStr = preferences[PreferencesKeys.REPEAT_MODE] ?: RepeatMode.OFF.name
        try { RepeatMode.valueOf(modeStr) } catch (e: Exception) { RepeatMode.OFF }
    }

    val lastSongId: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.LAST_SONG_ID] ?: -1L
    }

    val lastPosition: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.LAST_POSITION] ?: 0L
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.THEME_MODE] = mode.name
        }
    }

    suspend fun setSortOrder(order: SortOrder) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SORT_ORDER] = order.name
        }
    }

    suspend fun setShuffleMode(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SHUFFLE_MODE] = enabled
        }
    }

    suspend fun setRepeatMode(mode: RepeatMode) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.REPEAT_MODE] = mode.name
        }
    }

    suspend fun saveLastSession(songId: Long, position: Long) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_SONG_ID] = songId
            preferences[PreferencesKeys.LAST_POSITION] = position
        }
    }
}
