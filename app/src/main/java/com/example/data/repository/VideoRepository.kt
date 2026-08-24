package com.example.data.repository

import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.example.data.local.VideoDao
import com.example.data.local.entities.*
import com.example.data.mediastore.VideoMediaStoreScanner
import com.example.data.model.Video
import com.example.data.model.VideoFolder
import com.example.data.model.VideoPlaylist
import com.example.data.model.VideoProgress
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File

class VideoRepository(
    private val context: Context,
    private val videoDao: VideoDao,
    private val preferences: UserPreferencesRepository = UserPreferencesRepository(context)
) {
    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val scanner = VideoMediaStoreScanner(context)

    private val _rawVideos = MutableStateFlow<List<Video>>(emptyList())

    val playedVideoIds: Flow<List<Long>> = videoDao.getAllPlayedVideoIds()

    val allVideos: Flow<List<Video>> = combine(_rawVideos, playedVideoIds) { rawList, playedIds ->
        val playedSet = playedIds.toSet()
        rawList.map { video ->
            video.copy(isPlayed = playedSet.contains(video.id))
        }
    }

    val videos: Flow<List<Video>> = combine(allVideos, preferences.vaultVideoIds) { videosList, vaultIds ->
        val vaultSet = vaultIds.toSet()
        videosList.filter { !vaultSet.contains(it.id.toString()) }
    }

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    // Favorite video IDs
    val favoriteVideoIds: Flow<List<Long>> = videoDao.getAllFavoriteVideoIds()

    // Favorite videos
    val favoriteVideos: Flow<List<Video>> = combine(videos, favoriteVideoIds) { videosList, favIds ->
        videosList.filter { favIds.contains(it.id) }
    }

    // Video resume progress list
    val resumeProgressEntities: Flow<List<VideoResumeEntity>> = videoDao.getAllVideoResumeProgress()

    // Continue Watching list (videos partially watched: >5s and <95%)
    val continueWatching: Flow<List<VideoProgress>> = combine(videos, resumeProgressEntities) { videosList, progressList ->
        val videoMap = videosList.associateBy { it.id }
        progressList.mapNotNull { entity ->
            val video = videoMap[entity.videoId]
            if (video != null) {
                val dur = if (entity.durationMs > 0) entity.durationMs else video.durationMs
                val pos = entity.positionMs
                // Keep if between 5s and 95% of duration
                if (dur > 0 && pos in 5000 until (dur * 0.95).toLong()) {
                    VideoProgress(
                        video = video,
                        positionMs = pos,
                        durationMs = dur,
                        lastUpdated = entity.lastUpdated
                    )
                } else null
            } else null
        }
    }

    // Recently played history
    val videoHistoryEntities: Flow<List<VideoHistoryEntity>> = videoDao.getRecentlyPlayedVideos(30)
    val recentlyPlayedVideos: Flow<List<Video>> = combine(videos, videoHistoryEntities) { videosList, historyList ->
        val videoMap = videosList.associateBy { it.id }
        historyList.mapNotNull { videoMap[it.videoId] }
    }

    // Video folders
    val videoFolders: Flow<List<VideoFolder>> = videos.map { videosList ->
        videosList.groupBy { it.folderPath }
            .map { (path, folderVideos) ->
                val firstVideo = folderVideos.firstOrNull()
                VideoFolder(
                    name = firstVideo?.folderName ?: "Folder",
                    path = path,
                    videoCount = folderVideos.size,
                    thumbnailUri = firstVideo?.thumbnailUri
                )
            }.sortedBy { it.name.lowercase() }
    }

    // Video playlists
    val videoPlaylistsEntities: Flow<List<VideoPlaylistEntity>> = videoDao.getAllVideoPlaylists()
    val videoPlaylists: Flow<List<VideoPlaylist>> = videoPlaylistsEntities.map { list ->
        list.map { VideoPlaylist(id = it.id, name = it.name, createdAt = it.createdAt) }
    }

    init {
        // 1. Immediately load cached videos from local Room database
        repositoryScope.launch {
            videoDao.getAllVideosFlow().collect { cachedList ->
                if (cachedList.isNotEmpty() || _rawVideos.value.isEmpty()) {
                    _rawVideos.value = cachedList.map { it.toVideo() }
                }
            }
        }

        // 2. Register MediaStore ContentObserver for real-time video library sync
        try {
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                private var lastScanTime = 0L
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    val now = System.currentTimeMillis()
                    if (now - lastScanTime > 1500) {
                        lastScanTime = now
                        repositoryScope.launch {
                            scanVideos()
                        }
                    }
                }
            }
            val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            context.contentResolver.registerContentObserver(collectionUri, true, observer)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun scanVideos() = withContext(Dispatchers.IO) {
        _isScanning.value = true
        try {
            val scannedEntities = scanner.scanVideoFiles()
            val existingCached = videoDao.getAllVideos().associateBy { it.id }

            val toUpsert = mutableListOf<VideoEntity>()
            for (scanned in scannedEntities) {
                val existing = existingCached[scanned.id]
                if (existing == null || existing.dateModified != scanned.dateModified || existing.durationMs != scanned.durationMs) {
                    toUpsert.add(scanned)
                }
            }

            val scannedIds = scannedEntities.map { it.id }.toSet()
            val toDeleteIds = existingCached.keys.filter { !scannedIds.contains(it) }

            if (toUpsert.isNotEmpty()) {
                videoDao.insertVideos(toUpsert)
            }
            if (toDeleteIds.isNotEmpty()) {
                videoDao.deleteVideos(toDeleteIds)
            }

            if (scannedEntities.isEmpty() && existingCached.isNotEmpty()) {
                videoDao.clearVideos()
            }

            _rawVideos.value = scannedEntities.map { it.toVideo() }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun saveResumePosition(videoId: Long, positionMs: Long, durationMs: Long) = withContext(Dispatchers.IO) {
        if (positionMs <= 0) return@withContext
        if (durationMs > 0 && positionMs >= (durationMs * 0.95)) {
            videoDao.deleteVideoResume(videoId)
        } else {
            videoDao.saveVideoResume(
                VideoResumeEntity(
                    videoId = videoId,
                    positionMs = positionMs,
                    durationMs = durationMs
                )
            )
        }
    }

    suspend fun getSavedResumePosition(videoId: Long): Long = withContext(Dispatchers.IO) {
        videoDao.getVideoResume(videoId)?.positionMs ?: 0L
    }

    suspend fun clearResumePosition(videoId: Long) = withContext(Dispatchers.IO) {
        videoDao.deleteVideoResume(videoId)
    }

    suspend fun recordVideoPlayed(videoId: Long, positionMs: Long, durationMs: Long) = withContext(Dispatchers.IO) {
        val existing = videoDao.getVideoHistory(videoId)
        val newCount = (existing?.playCount ?: 0) + 1
        videoDao.recordVideoPlayed(
            VideoHistoryEntity(
                videoId = videoId,
                lastPlayedAt = System.currentTimeMillis(),
                lastPositionMs = positionMs,
                durationMs = durationMs,
                playCount = newCount
            )
        )
    }

    suspend fun toggleFavorite(videoId: Long) = withContext(Dispatchers.IO) {
        if (videoDao.isVideoFavorite(videoId)) {
            videoDao.removeVideoFavorite(videoId)
        } else {
            videoDao.addVideoFavorite(VideoFavoriteEntity(videoId = videoId))
        }
    }

    suspend fun isFavorite(videoId: Long): Boolean = withContext(Dispatchers.IO) {
        videoDao.isVideoFavorite(videoId)
    }

    suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
        videoDao.insertVideoPlaylist(VideoPlaylistEntity(name = name))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) = withContext(Dispatchers.IO) {
        videoDao.renameVideoPlaylist(playlistId, name)
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        videoDao.deleteVideoPlaylist(playlistId)
        videoDao.deleteVideoPlaylistVideos(playlistId)
    }

    fun getPlaylistVideos(playlistId: Long): Flow<List<Video>> {
        return combine(_rawVideos, videoDao.getVideoPlaylistVideoIds(playlistId)) { videosList, videoIds ->
            val videoMap = videosList.associateBy { it.id }
            videoIds.mapNotNull { videoMap[it] }
        }
    }

    suspend fun addVideoToPlaylist(playlistId: Long, videoId: Long) = withContext(Dispatchers.IO) {
        videoDao.addVideoToPlaylist(VideoPlaylistVideoEntity(playlistId = playlistId, videoId = videoId))
    }

    suspend fun removeVideoFromPlaylist(playlistId: Long, videoId: Long) = withContext(Dispatchers.IO) {
        videoDao.removeVideoFromPlaylist(playlistId, videoId)
    }

    suspend fun deleteVideo(video: Video): PendingIntent? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(video.uriString)
        var pendingIntent: PendingIntent? = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                context.contentResolver.delete(uri, null, null)
            } catch (securityException: SecurityException) {
                val recoverableSecurityException = securityException as? RecoverableSecurityException
                if (recoverableSecurityException != null) {
                    pendingIntent = recoverableSecurityException.userAction.actionIntent
                } else {
                    securityException.printStackTrace()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else {
            try {
                context.contentResolver.delete(uri, null, null)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        try {
            if (video.folderPath.isNotEmpty() && video.title.isNotEmpty()) {
                val file = File(video.folderPath, video.title)
                if (file.exists()) file.delete()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (pendingIntent == null) {
            videoDao.deleteVideo(video.id)
            videoDao.removeVideoFavorite(video.id)
            videoDao.deleteVideoResume(video.id)
            videoDao.removeVideoFromAllPlaylists(video.id)
            _rawVideos.value = _rawVideos.value.filterNot { it.id == video.id }
        }

        return@withContext pendingIntent
    }

    suspend fun confirmDeleteVideo(video: Video) = withContext(Dispatchers.IO) {
        videoDao.deleteVideo(video.id)
        videoDao.removeVideoFavorite(video.id)
        videoDao.deleteVideoResume(video.id)
        videoDao.removeVideoFromAllPlaylists(video.id)
        _rawVideos.value = _rawVideos.value.filterNot { it.id == video.id }
    }
}
