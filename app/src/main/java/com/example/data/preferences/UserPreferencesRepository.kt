package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.RepeatMode
import com.example.data.model.SortOrder
import com.example.data.model.StatusItem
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

        // Audio Enhancement Settings
        val AUDIO_ENHANCEMENT_ENABLED = booleanPreferencesKey("audio_enhancement_enabled")
        val ENHANCEMENT_STRENGTH = stringPreferencesKey("enhancement_strength")
        val EQUALIZER_PRESET = stringPreferencesKey("equalizer_preset")
        val BASS_BOOST_ENABLED = booleanPreferencesKey("bass_boost_enabled")
        val VOCAL_CLARITY_ENABLED = booleanPreferencesKey("vocal_clarity_enabled")
        val LOUDNESS_ENABLED = booleanPreferencesKey("loudness_enabled")
        val STEREO_BALANCE = floatPreferencesKey("stereo_balance")
        val MONO_ENABLED = booleanPreferencesKey("mono_enabled")
        val PREAMP_GAIN = floatPreferencesKey("preamp_gain")

        // EQ Bands
        val EQ_BAND_60 = floatPreferencesKey("eq_band_60")
        val EQ_BAND_120 = floatPreferencesKey("eq_band_120")
        val EQ_BAND_250 = floatPreferencesKey("eq_band_250")
        val EQ_BAND_500 = floatPreferencesKey("eq_band_500")
        val EQ_BAND_1K = floatPreferencesKey("eq_band_1k")
        val EQ_BAND_2K = floatPreferencesKey("eq_band_2k")
        val EQ_BAND_4K = floatPreferencesKey("eq_band_4k")
        val EQ_BAND_8K = floatPreferencesKey("eq_band_8k")
        val EQ_BAND_16K = floatPreferencesKey("eq_band_16k")

        // Layout Preferences
        val VIDEO_IS_GRID_VIEW = booleanPreferencesKey("video_is_grid_view")
        val MUSIC_IS_GRID_VIEW = booleanPreferencesKey("music_is_grid_view")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")

        // Vault & Status Preferences
        val VAULT_PIN = stringPreferencesKey("vault_pin")
        val VAULT_SONG_IDS = stringSetPreferencesKey("vault_song_ids")
        val VAULT_VIDEO_IDS = stringSetPreferencesKey("vault_video_ids")
        val MY_STATUS_TEXT = stringPreferencesKey("my_status_text")
        val MY_STATUS_ITEMS = stringSetPreferencesKey("my_status_items")
    }

    val vaultPin: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.VAULT_PIN] ?: "1234"
    }

    val vaultSongIds: Flow<Set<String>> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.VAULT_SONG_IDS] ?: emptySet()
    }

    val vaultVideoIds: Flow<Set<String>> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.VAULT_VIDEO_IDS] ?: emptySet()
    }

    val myStatusText: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.MY_STATUS_TEXT] ?: "In Studio Session"
    }

    val statusItems: Flow<List<StatusItem>> = context.dataStore.data.map { preferences ->
        val rawSet = preferences[PreferencesKeys.MY_STATUS_ITEMS] ?: emptySet()
        rawSet.mapNotNull { itemStr ->
            try {
                val parts = itemStr.split("::")
                if (parts.size >= 5) {
                    com.example.data.model.StatusItem(
                        id = parts[0],
                        text = parts[1],
                        songTitle = if (parts[2] == "null") null else parts[2],
                        songId = if (parts[3] == "null") null else parts[3].toLongOrNull(),
                        createdAt = parts[4].toLongOrNull() ?: System.currentTimeMillis()
                    )
                } else null
            } catch (e: Exception) {
                null
            }
        }.sortedByDescending { it.createdAt }
    }

    suspend fun setVaultPin(newPin: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.VAULT_PIN] = newPin
        }
    }

    suspend fun toggleSongVault(songId: Long) {
        context.dataStore.edit { preferences ->
            val current = preferences[PreferencesKeys.VAULT_SONG_IDS] ?: emptySet()
            val idStr = songId.toString()
            val updated = if (current.contains(idStr)) {
                current - idStr
            } else {
                current + idStr
            }
            preferences[PreferencesKeys.VAULT_SONG_IDS] = updated
        }
    }

    suspend fun toggleVideoVault(videoId: Long) {
        context.dataStore.edit { preferences ->
            val current = preferences[PreferencesKeys.VAULT_VIDEO_IDS] ?: emptySet()
            val idStr = videoId.toString()
            val updated = if (current.contains(idStr)) {
                current - idStr
            } else {
                current + idStr
            }
            preferences[PreferencesKeys.VAULT_VIDEO_IDS] = updated
        }
    }

    suspend fun setMyStatusText(status: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.MY_STATUS_TEXT] = status
        }
    }

    suspend fun addStatusItem(text: String, songTitle: String?, songId: Long?) {
        context.dataStore.edit { preferences ->
            val current = preferences[PreferencesKeys.MY_STATUS_ITEMS] ?: emptySet()
            val newItemId = System.currentTimeMillis().toString()
            val itemStr = "$newItemId::$text::${songTitle ?: "null"}::${songId?.toString() ?: "null"}::$newItemId"
            preferences[PreferencesKeys.MY_STATUS_ITEMS] = current + itemStr
        }
    }

    suspend fun deleteStatusItem(id: String) {
        context.dataStore.edit { preferences ->
            val current = preferences[PreferencesKeys.MY_STATUS_ITEMS] ?: emptySet()
            val updated = current.filter { !it.startsWith("$id::") }.toSet()
            preferences[PreferencesKeys.MY_STATUS_ITEMS] = updated
        }
    }

    val hasCompletedOnboarding: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.HAS_COMPLETED_ONBOARDING] ?: false
    }

    suspend fun setHasCompletedOnboarding(completed: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.HAS_COMPLETED_ONBOARDING] = completed
        }
    }

    val videoIsGridView: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.VIDEO_IS_GRID_VIEW] ?: true
    }

    val musicIsGridView: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.MUSIC_IS_GRID_VIEW] ?: false
    }

    suspend fun setVideoIsGridView(isGrid: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.VIDEO_IS_GRID_VIEW] = isGrid
        }
    }

    suspend fun setMusicIsGridView(isGrid: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.MUSIC_IS_GRID_VIEW] = isGrid
        }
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

    // Audio Preference Flows
    val audioEnhancementEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.AUDIO_ENHANCEMENT_ENABLED] ?: true
    }

    val enhancementStrength: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.ENHANCEMENT_STRENGTH] ?: "MEDIUM"
    }

    val equalizerPreset: Flow<String> = context.dataStore.data.map { preferences ->
        val raw = preferences[PreferencesKeys.EQUALIZER_PRESET] ?: "STUDIO_PUNCH"
        if (raw == "TIKTOK_PUNCH") "STUDIO_PUNCH" else raw
    }

    val bassBoostEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.BASS_BOOST_ENABLED] ?: true
    }

    val vocalClarityEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.VOCAL_CLARITY_ENABLED] ?: true
    }

    val loudnessEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.LOUDNESS_ENABLED] ?: true
    }

    val stereoBalance: Flow<Float> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.STEREO_BALANCE] ?: 0f
    }

    val monoEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.MONO_ENABLED] ?: false
    }

    val preampGain: Flow<Float> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.PREAMP_GAIN] ?: 0f
    }

    val eqBands: Flow<List<Float>> = context.dataStore.data.map { preferences ->
        listOf(
            preferences[PreferencesKeys.EQ_BAND_60] ?: 0f,
            preferences[PreferencesKeys.EQ_BAND_120] ?: 0f,
            preferences[PreferencesKeys.EQ_BAND_250] ?: 0f,
            preferences[PreferencesKeys.EQ_BAND_500] ?: 0f,
            preferences[PreferencesKeys.EQ_BAND_1K] ?: 0f,
            preferences[PreferencesKeys.EQ_BAND_2K] ?: 0f,
            preferences[PreferencesKeys.EQ_BAND_4K] ?: 0f,
            preferences[PreferencesKeys.EQ_BAND_8K] ?: 0f,
            preferences[PreferencesKeys.EQ_BAND_16K] ?: 0f
        )
    }

    suspend fun setAudioEnhancementEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.AUDIO_ENHANCEMENT_ENABLED] = enabled
        }
    }

    suspend fun setEnhancementStrength(strength: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ENHANCEMENT_STRENGTH] = strength
        }
    }

    suspend fun setEqualizerPreset(preset: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.EQUALIZER_PRESET] = preset
        }
    }

    suspend fun setBassBoostEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.BASS_BOOST_ENABLED] = enabled
        }
    }

    suspend fun setVocalClarityEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.VOCAL_CLARITY_ENABLED] = enabled
        }
    }

    suspend fun setLoudnessEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.LOUDNESS_ENABLED] = enabled
        }
    }

    suspend fun setStereoBalance(balance: Float) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.STEREO_BALANCE] = balance
        }
    }

    suspend fun setMonoEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.MONO_ENABLED] = enabled
        }
    }

    suspend fun setPreampGain(gain: Float) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.PREAMP_GAIN] = gain
        }
    }

    suspend fun setEqBands(bands: List<Float>) {
        if (bands.size < 9) return
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.EQ_BAND_60] = bands[0]
            preferences[PreferencesKeys.EQ_BAND_120] = bands[1]
            preferences[PreferencesKeys.EQ_BAND_250] = bands[2]
            preferences[PreferencesKeys.EQ_BAND_500] = bands[3]
            preferences[PreferencesKeys.EQ_BAND_1K] = bands[4]
            preferences[PreferencesKeys.EQ_BAND_2K] = bands[5]
            preferences[PreferencesKeys.EQ_BAND_4K] = bands[6]
            preferences[PreferencesKeys.EQ_BAND_8K] = bands[7]
            preferences[PreferencesKeys.EQ_BAND_16K] = bands[8]
        }
    }

    suspend fun resetAudioSettings() {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.AUDIO_ENHANCEMENT_ENABLED] = true
            preferences[PreferencesKeys.ENHANCEMENT_STRENGTH] = "MEDIUM"
            preferences[PreferencesKeys.EQUALIZER_PRESET] = "STUDIO_PUNCH"
            preferences[PreferencesKeys.BASS_BOOST_ENABLED] = true
            preferences[PreferencesKeys.VOCAL_CLARITY_ENABLED] = true
            preferences[PreferencesKeys.LOUDNESS_ENABLED] = true
            preferences[PreferencesKeys.STEREO_BALANCE] = 0f
            preferences[PreferencesKeys.MONO_ENABLED] = false
            preferences[PreferencesKeys.PREAMP_GAIN] = 0f
            preferences[PreferencesKeys.EQ_BAND_60] = 0f
            preferences[PreferencesKeys.EQ_BAND_120] = 0f
            preferences[PreferencesKeys.EQ_BAND_250] = 0f
            preferences[PreferencesKeys.EQ_BAND_500] = 0f
            preferences[PreferencesKeys.EQ_BAND_1K] = 0f
            preferences[PreferencesKeys.EQ_BAND_2K] = 0f
            preferences[PreferencesKeys.EQ_BAND_4K] = 0f
            preferences[PreferencesKeys.EQ_BAND_8K] = 0f
            preferences[PreferencesKeys.EQ_BAND_16K] = 0f
        }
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
