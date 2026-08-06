package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MusicDatabase
import com.example.data.mediastore.MediaStoreScanner
import com.example.data.model.*
import com.example.data.repository.MusicRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.service.PlaybackConnection
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val db = MusicDatabase.getDatabase(application)
    private val scanner = MediaStoreScanner(application)
    val preferencesRepository = UserPreferencesRepository(application)
    val musicRepository = MusicRepository(application, scanner, db.musicDao(), preferencesRepository)
    val playbackConnection = PlaybackConnection(application)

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

    // Player States
    val currentSong: StateFlow<Song?> = playbackConnection.currentSong
    val isPlaying: StateFlow<Boolean> = playbackConnection.isPlaying
    val playbackPosition: StateFlow<Long> = playbackConnection.playbackPosition
    val duration: StateFlow<Long> = playbackConnection.duration
    val queue: StateFlow<List<Song>> = playbackConnection.queue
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

    fun deleteSong(song: Song) {
        viewModelScope.launch {
            playbackConnection.removeSongFromPlayer(song.id)
            musicRepository.deleteSong(song)
        }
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

    override fun onCleared() {
        playbackConnection.release()
        super.onCleared()
    }
}
