package com.example.ui.viewmodel

import android.app.Application
import android.app.PendingIntent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MusicDatabase
import com.example.data.model.Video
import com.example.data.model.VideoFolder
import com.example.data.model.VideoPlaylist
import com.example.data.model.VideoProgress
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class VideoSortOrder {
    DATE_ADDED_DESC,
    DATE_ADDED_ASC,
    NAME_ASC,
    NAME_DESC,
    DURATION_DESC,
    DURATION_ASC,
    SIZE_DESC,
    SIZE_ASC
}

class VideoViewModel(application: Application) : AndroidViewModel(application) {

    private val videoDao = MusicDatabase.getDatabase(application).videoDao()
    val videoRepository = VideoRepository(application, videoDao)
    val preferencesRepository = com.example.data.preferences.UserPreferencesRepository(application)
    val brightnessController = com.example.ui.video.VideoBrightnessController()

    val isScanning: StateFlow<Boolean> = videoRepository.isScanning

    private val _sortOrder = MutableStateFlow(VideoSortOrder.DATE_ADDED_DESC)
    val sortOrder: StateFlow<VideoSortOrder> = _sortOrder.asStateFlow()

    val isGridView: StateFlow<Boolean> = preferencesRepository.videoIsGridView.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFolder = MutableStateFlow<VideoFolder?>(null)
    val selectedFolder: StateFlow<VideoFolder?> = _selectedFolder.asStateFlow()

    private val _selectedPlaylist = MutableStateFlow<VideoPlaylist?>(null)
    val selectedPlaylist: StateFlow<VideoPlaylist?> = _selectedPlaylist.asStateFlow()

    val rawVideos: StateFlow<List<Video>> = videoRepository.videos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allVideos: StateFlow<List<Video>> = videoRepository.allVideos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )
    val videoFolders: StateFlow<List<VideoFolder>> = videoRepository.videoFolders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favoriteVideoIds: StateFlow<List<Long>> = videoRepository.favoriteVideoIds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favoriteVideos: StateFlow<List<Video>> = videoRepository.favoriteVideos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val continueWatching: StateFlow<List<VideoProgress>> = videoRepository.continueWatching.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentlyPlayedVideos: StateFlow<List<Video>> = videoRepository.recentlyPlayedVideos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val videoPlaylists: StateFlow<List<VideoPlaylist>> = videoRepository.videoPlaylists.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Sorted and filtered list of videos based on selected folder, sort order, etc.
    val sortedVideos: StateFlow<List<Video>> = combine(
        rawVideos,
        _sortOrder,
        _selectedFolder
    ) { list, sort, folder ->
        var result = if (folder != null) {
            list.filter { it.folderPath == folder.path }
        } else {
            list
        }

        result = when (sort) {
            VideoSortOrder.DATE_ADDED_DESC -> result.sortedByDescending { it.dateAdded }
            VideoSortOrder.DATE_ADDED_ASC -> result.sortedBy { it.dateAdded }
            VideoSortOrder.NAME_ASC -> result.sortedBy { it.title.lowercase() }
            VideoSortOrder.NAME_DESC -> result.sortedByDescending { it.title.lowercase() }
            VideoSortOrder.DURATION_DESC -> result.sortedByDescending { it.durationMs }
            VideoSortOrder.DURATION_ASC -> result.sortedBy { it.durationMs }
            VideoSortOrder.SIZE_DESC -> result.sortedByDescending { it.sizeBytes }
            VideoSortOrder.SIZE_ASC -> result.sortedBy { it.sizeBytes }
        }

        result
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val searchResults: StateFlow<List<Video>> = combine(
        rawVideos,
        _searchQuery
    ) { list, query ->
        if (query.isBlank()) {
            emptyList()
        } else {
            val q = query.trim().lowercase()
            list.filter {
                it.title.lowercase().contains(q) ||
                it.folderName.lowercase().contains(q) ||
                it.displayQuality.lowercase().contains(q)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _permissionGranted = MutableStateFlow(false)

    fun setPermissionGranted(granted: Boolean) {
        _permissionGranted.value = granted
        if (granted) {
            scanVideos()
        }
    }

    fun scanVideos() {
        viewModelScope.launch {
            videoRepository.scanVideos()
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOrder(order: VideoSortOrder) {
        _sortOrder.value = order
    }

    fun toggleGridView() {
        viewModelScope.launch {
            preferencesRepository.setVideoIsGridView(!isGridView.value)
        }
    }

    fun selectFolder(folder: VideoFolder?) {
        _selectedFolder.value = folder
    }

    fun selectPlaylist(playlist: VideoPlaylist?) {
        _selectedPlaylist.value = playlist
    }

    fun toggleFavorite(videoId: Long) {
        viewModelScope.launch {
            videoRepository.toggleFavorite(videoId)
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            videoRepository.createPlaylist(name)
        }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        viewModelScope.launch {
            videoRepository.renamePlaylist(playlistId, name)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            videoRepository.deletePlaylist(playlistId)
        }
    }

    fun addVideoToPlaylist(playlistId: Long, videoId: Long) {
        viewModelScope.launch {
            videoRepository.addVideoToPlaylist(playlistId, videoId)
        }
    }

    fun removeVideoFromPlaylist(playlistId: Long, videoId: Long) {
        viewModelScope.launch {
            videoRepository.removeVideoFromPlaylist(playlistId, videoId)
        }
    }

    val pendingVideoToDelete = MutableStateFlow<Video?>(null)
    private val _deleteVideoIntent = MutableSharedFlow<PendingIntent>()
    val deleteVideoIntent = _deleteVideoIntent.asSharedFlow()

    fun deleteVideo(video: Video) {
        viewModelScope.launch {
            val intent = videoRepository.deleteVideo(video)
            if (intent != null) {
                pendingVideoToDelete.value = video
                _deleteVideoIntent.emit(intent)
            }
        }
    }

    fun confirmDeleteVideo() {
        val video = pendingVideoToDelete.value ?: return
        viewModelScope.launch {
            videoRepository.confirmDeleteVideo(video)
            pendingVideoToDelete.value = null
        }
    }

    fun clearPendingVideoToDelete() {
        pendingVideoToDelete.value = null
    }

    fun getPlaylistVideos(playlistId: Long): Flow<List<Video>> {
        return videoRepository.getPlaylistVideos(playlistId)
    }

    suspend fun getSavedResumePosition(videoId: Long): Long {
        return videoRepository.getSavedResumePosition(videoId)
    }

    fun saveResumePosition(videoId: Long, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            videoRepository.saveResumePosition(videoId, positionMs, durationMs)
        }
    }

    fun recordVideoPlayed(videoId: Long, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            videoRepository.recordVideoPlayed(videoId, positionMs, durationMs)
        }
    }
}
