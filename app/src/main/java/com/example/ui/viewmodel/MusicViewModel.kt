package com.example.ui.viewmodel

import android.app.Application
import android.app.PendingIntent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MusicDatabase
import com.example.data.mediastore.MediaStoreScanner
import com.example.data.model.*
import com.example.data.repository.MusicRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.lyrics.repository.LyricsRepository
import com.example.service.PlaybackConnection
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val db = MusicDatabase.getDatabase(application)
    private val scanner = MediaStoreScanner(application)
    val preferencesRepository = UserPreferencesRepository(application)
    val musicRepository = MusicRepository(application, scanner, db.musicDao(), preferencesRepository)
    val lyricsRepository = LyricsRepository(application, db.lyricsDao())
    val playbackConnection = PlaybackConnection(application)
    private val lyricsSynchronizer = com.example.lyrics.util.LyricsSynchronizer()

    // Lyrics State
    private val _lyricsState = MutableStateFlow<LyricsState>(LyricsState.Idle)
    val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

    val activeLyricLineIndex: StateFlow<Int> = combine(_lyricsState, playbackConnection.playbackPosition) { state, pos ->
        when (state) {
            is LyricsState.AvailableOnline -> lyricsSynchronizer.getActiveIndex(state.lines, pos)
            is LyricsState.Downloaded -> lyricsSynchronizer.getActiveIndex(state.lines, pos)
            else -> -1
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = -1
    )

    val songs: StateFlow<List<Song>> = musicRepository.songs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val albums: StateFlow<List<Album>> = musicRepository.albums.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val artists: StateFlow<List<Artist>> = musicRepository.artists.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val folders: StateFlow<List<Folder>> = musicRepository.folders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val playlists: StateFlow<List<Playlist>> = musicRepository.playlists.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favorites: StateFlow<List<Song>> = musicRepository.favorites.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val downloadedLyrics: StateFlow<List<Lyrics>> = lyricsRepository.getAllDownloadedLyrics().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentlyPlayed: StateFlow<List<Song>> = musicRepository.recentlyPlayed.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val mostPlayed: StateFlow<List<Song>> = musicRepository.mostPlayed.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val isScanning: StateFlow<Boolean> = musicRepository.isScanning

    val vaultPin: StateFlow<String> = preferencesRepository.vaultPin.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "1234"
    )

    val vaultSongIds: StateFlow<Set<String>> = preferencesRepository.vaultSongIds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val vaultVideoIds: StateFlow<Set<String>> = preferencesRepository.vaultVideoIds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val myStatusText: StateFlow<String> = preferencesRepository.myStatusText.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "Vibing with Audity 🎧"
    )

    val allSongs: StateFlow<List<Song>> = musicRepository.allSongs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val statusItems: StateFlow<List<StatusItem>> = preferencesRepository.statusItems.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val sortOrder: StateFlow<SortOrder> = musicRepository.sortOrder.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SortOrder.TITLE
    )

    val themeMode: StateFlow<ThemeMode> = preferencesRepository.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeMode.DARK
    )

    val hasCompletedOnboarding: StateFlow<Boolean> = preferencesRepository.hasCompletedOnboarding.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    fun setHasCompletedOnboarding(completed: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHasCompletedOnboarding(completed)
        }
    }

    // Player States
    val currentSong: StateFlow<Song?> = combine(playbackConnection.currentSong, musicRepository.favoriteIds) { activeSong, favIds ->
        val favSet = favIds.toSet()
        activeSong?.copy(isFavorite = favSet.contains(activeSong.id))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )
    val isPlaying: StateFlow<Boolean> = playbackConnection.isPlaying
    val playbackPosition: StateFlow<Long> = playbackConnection.playbackPosition
    val duration: StateFlow<Long> = playbackConnection.duration
    val queue: StateFlow<List<Song>> = combine(playbackConnection.queue, musicRepository.favoriteIds) { activeQueue, favIds ->
        val favSet = favIds.toSet()
        activeQueue.map { song -> song.copy(isFavorite = favSet.contains(song.id)) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )
    val repeatMode: StateFlow<RepeatMode> = playbackConnection.repeatMode
    val shuffleModeEnabled: StateFlow<Boolean> = playbackConnection.shuffleModeEnabled
    val playerError: StateFlow<String?> = playbackConnection.playerError

    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchResults: StateFlow<List<Song>> = _searchQuery.map { query ->
        musicRepository.searchSongs(query)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Permission State
    private val _hasStoragePermission = MutableStateFlow(false)
    val hasStoragePermission: StateFlow<Boolean> = _hasStoragePermission.asStateFlow()

    init {
        // Record song playback history when track changes
        viewModelScope.launch {
            currentSong.collect { song ->
                song?.let {
                    musicRepository.recordSongPlayed(it.id)
                }
            }
        }

        // Periodically save playback position
        viewModelScope.launch {
            combine(currentSong, playbackPosition) { song, pos ->
                Pair(song, pos)
            }.collect { (song, pos) ->
                if (song != null && pos >= 0) {
                    val dur = duration.value.takeIf { it > 0 } ?: song.duration
                    if (dur > 0 && pos >= (dur * 0.95).toLong()) {
                        musicRepository.saveSongPosition(song.id, 0L)
                    } else {
                        musicRepository.saveSongPosition(song.id, pos)
                    }
                }
            }
        }

        // Restore last session on app launch
        viewModelScope.launch {
            combine(songs, preferencesRepository.lastSongId, preferencesRepository.lastPosition) { songList, lastId, lastPos ->
                Triple(songList, lastId, lastPos)
            }.firstOrNull { (songList, lastId, _) ->
                songList.isNotEmpty() && lastId != -1L
            }?.let { (songList, lastId, lastPos) ->
                if (currentSong.value == null) {
                    val index = songList.indexOfFirst { it.id == lastId }
                    if (index != -1) {
                        val song = songList[index]
                        val validPos = if (song.duration > 0 && lastPos >= (song.duration * 0.95).toLong()) 0L else lastPos
                        playbackConnection.playSongList(songList, index, startPositionMs = validPos, autoPlay = false)
                    }
                }
            }
        }

        // Auto fetch lyrics when current song changes
        viewModelScope.launch {
            currentSong.collect { song ->
                if (song != null) {
                    fetchLyrics(song, force = false)
                } else {
                    _lyricsState.value = LyricsState.Idle
                }
            }
        }
    }

    fun fetchLyrics(song: Song? = currentSong.value, force: Boolean = false) {
        val targetSong = song ?: return
        viewModelScope.launch {
            _lyricsState.value = LyricsState.Loading("Fetching lyrics...")
            val resultState = lyricsRepository.getLyrics(targetSong, forceRefresh = force)
            if (currentSong.value?.id == targetSong.id) {
                _lyricsState.value = resultState
            }
        }
    }

    fun searchLyricsManually(song: Song? = currentSong.value, queryTitle: String, queryArtist: String) {
        val targetSong = song ?: return
        viewModelScope.launch {
            _lyricsState.value = LyricsState.Loading("Searching online lyrics...")
            val resultState = lyricsRepository.searchLyricsCustom(targetSong, queryTitle, queryArtist)
            if (currentSong.value?.id == targetSong.id) {
                _lyricsState.value = resultState
            }
        }
    }

    fun downloadLyrics(lyrics: Lyrics) {
        viewModelScope.launch {
            val updatedState = lyricsRepository.downloadLyrics(lyrics)
            _lyricsState.value = updatedState
        }
    }

    fun removeDownloadedLyrics(lyrics: Lyrics) {
        viewModelScope.launch {
            val updatedState = lyricsRepository.removeDownloadedLyrics(lyrics)
            _lyricsState.value = updatedState
        }
    }

    fun retryLyrics() {
        currentSong.value?.let { fetchLyrics(it, force = true) }
    }

    fun setPermissionGranted(granted: Boolean) {
        _hasStoragePermission.value = granted
        if (granted) {
            rescanMusic()
        }
    }

    fun rescanMusic() {
        viewModelScope.launch {
            musicRepository.scanMusic()
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun playSong(song: Song, songList: List<Song> = songs.value) {
        if (currentSong.value?.id == song.id) {
            togglePlayPause()
            return
        }
        viewModelScope.launch {
            val savedPos = musicRepository.getSavedPosition(song.id)
            val validPos = if (song.duration > 0 && savedPos >= (song.duration * 0.95).toLong()) 0L else savedPos
            val index = songList.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
            playbackConnection.playSongList(songList, index, startPositionMs = validPos, autoPlay = true)
        }
    }

    fun playAll(songList: List<Song>, startIndex: Int = 0) {
        playbackConnection.playSongList(songList, startIndex)
    }

    fun shuffleAll(songList: List<Song>) {
        if (songList.isEmpty()) return
        val shuffled = songList.shuffled()
        playbackConnection.playSongList(shuffled, 0)
        if (!shuffleModeEnabled.value) {
            playbackConnection.toggleShuffle()
        }
    }

    fun togglePlayPause() {
        playbackConnection.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        playbackConnection.seekTo(positionMs)
    }

    fun skipToNext() {
        playbackConnection.skipToNext()
    }

    fun skipToPrevious() {
        playbackConnection.skipToPrevious()
    }

    fun toggleShuffle() {
        playbackConnection.toggleShuffle()
    }

    fun toggleRepeat() {
        playbackConnection.toggleRepeat()
    }

    fun addToQueue(song: Song) {
        playbackConnection.addToQueue(song)
    }

    fun removeFromQueue(index: Int) {
        playbackConnection.removeFromQueue(index)
    }

    fun clearQueue() {
        playbackConnection.clearQueue()
    }

    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            musicRepository.toggleFavorite(song.id)
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            musicRepository.createPlaylist(name)
        }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        viewModelScope.launch {
            musicRepository.renamePlaylist(playlistId, name)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            musicRepository.deletePlaylist(playlistId)
        }
    }

    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            musicRepository.addSongToPlaylist(playlistId, songId)
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            musicRepository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    val pendingSongToDelete = MutableStateFlow<Song?>(null)
    private val _deleteSongIntent = MutableSharedFlow<PendingIntent>()
    val deleteSongIntent = _deleteSongIntent.asSharedFlow()

    fun deleteSong(song: Song) {
        viewModelScope.launch {
            playbackConnection.removeSongFromPlayer(song.id)
            val intent = musicRepository.deleteSong(song)
            if (intent != null) {
                pendingSongToDelete.value = song
                _deleteSongIntent.emit(intent)
            }
        }
    }

    fun confirmDeleteSong() {
        val song = pendingSongToDelete.value ?: return
        viewModelScope.launch {
            lyricsRepository.deleteLyricsForSong(song.id)
            musicRepository.confirmDeleteSong(song)
            pendingSongToDelete.value = null
        }
    }

    fun clearPendingSongToDelete() {
        pendingSongToDelete.value = null
    }

    fun setSortOrder(order: SortOrder) {
        viewModelScope.launch {
            preferencesRepository.setSortOrder(order)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun clearPlayerError() {
        playbackConnection.clearError()
    }

    // Audio Enhancement Flows & Setters
    val audioEnhancementEnabled: StateFlow<Boolean> = preferencesRepository.audioEnhancementEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val enhancementStrength: StateFlow<String> = preferencesRepository.enhancementStrength.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "MEDIUM"
    )

    val equalizerPreset: StateFlow<String> = preferencesRepository.equalizerPreset.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "AV_ENHANCED"
    )

    val bassBoostEnabled: StateFlow<Boolean> = preferencesRepository.bassBoostEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val vocalClarityEnabled: StateFlow<Boolean> = preferencesRepository.vocalClarityEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val loudnessEnabled: StateFlow<Boolean> = preferencesRepository.loudnessEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val stereoBalance: StateFlow<Float> = preferencesRepository.stereoBalance.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0f
    )

    val monoEnabled: StateFlow<Boolean> = preferencesRepository.monoEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val preampGain: StateFlow<Float> = preferencesRepository.preampGain.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0f
    )

    val eqBands: StateFlow<List<Float>> = preferencesRepository.eqBands.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    )

    fun setAudioEnhancementEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAudioEnhancementEnabled(enabled)
        }
    }

    fun setEnhancementStrength(strength: String) {
        viewModelScope.launch {
            preferencesRepository.setEnhancementStrength(strength)
        }
    }

    fun setEqualizerPreset(preset: String) {
        viewModelScope.launch {
            preferencesRepository.setEqualizerPreset(preset)
        }
    }

    fun setBassBoostEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBassBoostEnabled(enabled)
        }
    }

    fun setVocalClarityEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVocalClarityEnabled(enabled)
        }
    }

    fun setLoudnessEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setLoudnessEnabled(enabled)
        }
    }

    fun setStereoBalance(balance: Float) {
        viewModelScope.launch {
            preferencesRepository.setStereoBalance(balance)
        }
    }

    fun setMonoEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setMonoEnabled(enabled)
        }
    }

    fun setPreampGain(gain: Float) {
        viewModelScope.launch {
            preferencesRepository.setPreampGain(gain)
        }
    }

    fun setEqBands(bands: List<Float>) {
        viewModelScope.launch {
            preferencesRepository.setEqBands(bands)
        }
    }

    fun resetAudioSettings() {
        viewModelScope.launch {
            preferencesRepository.resetAudioSettings()
        }
    }

    fun toggleSongVault(songId: Long) {
        viewModelScope.launch {
            preferencesRepository.toggleSongVault(songId)
        }
    }

    fun toggleVideoVault(videoId: Long) {
        viewModelScope.launch {
            preferencesRepository.toggleVideoVault(videoId)
        }
    }

    fun setVaultPin(newPin: String) {
        viewModelScope.launch {
            preferencesRepository.setVaultPin(newPin)
        }
    }

    fun setMyStatusText(status: String) {
        viewModelScope.launch {
            preferencesRepository.setMyStatusText(status)
        }
    }

    fun addStatusItem(text: String, songTitle: String?, songId: Long?) {
        viewModelScope.launch {
            preferencesRepository.addStatusItem(text, songTitle, songId)
        }
    }

    fun deleteStatusItem(id: String) {
        viewModelScope.launch {
            preferencesRepository.deleteStatusItem(id)
        }
    }

    override fun onCleared() {
        playbackConnection.release()
        super.onCleared()
    }
}
