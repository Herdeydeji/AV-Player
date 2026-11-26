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
import com.example.data.local.MusicDao
import com.example.data.local.entities.FavoriteEntity
import com.example.data.local.entities.PlaybackHistoryEntity
import com.example.data.local.entities.PlaylistEntity
import com.example.data.local.entities.PlaylistSongEntity
import com.example.data.local.entities.SongEntity
import com.example.data.mediastore.MediaStoreScanner
import com.example.data.model.*
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File

class MusicRepository(
    private val context: Context,
    private val scanner: MediaStoreScanner,
    private val dao: MusicDao,
    val preferences: UserPreferencesRepository
) {
    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val _rawSongs = MutableStateFlow<List<Song>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    val favoriteIds: Flow<List<Long>> = dao.getAllFavoriteIds()
    val playedSongIds: Flow<List<Long>> = dao.getAllPlayedSongIds()

    val sortOrder: Flow<SortOrder> = preferences.sortOrder

    val allSongs: Flow<List<Song>> = combine(_rawSongs, favoriteIds, playedSongIds, sortOrder) { rawList, favIds, playedIds, sort ->
        val favSet = favIds.toSet()
        val playedSet = playedIds.toSet()
        val mappedList = rawList.map { song ->
            song.copy(
                isFavorite = favSet.contains(song.id),
                playCount = if (playedSet.contains(song.id)) 1 else 0
            )
        }
        when (sort) {
            SortOrder.TITLE -> mappedList.sortedBy { it.title.lowercase() }
            SortOrder.ARTIST -> mappedList.sortedBy { it.artist.lowercase() }
            SortOrder.ALBUM -> mappedList.sortedBy { it.album.lowercase() }
            SortOrder.RECENTLY_ADDED -> mappedList.sortedByDescending { it.dateAdded }
            SortOrder.DURATION -> mappedList.sortedByDescending { it.duration }
        }
    }

    val songs: Flow<List<Song>> = combine(allSongs, preferences.vaultSongIds) { songList, vaultIds ->
        val vaultSet = vaultIds.toSet()
        songList.filter { !vaultSet.contains(it.id.toString()) }
    }

    val favorites: Flow<List<Song>> = combine(songs, favoriteIds) { songList, favIds ->
        val favSet = favIds.toSet()
        songList.filter { favSet.contains(it.id) }
    }

    val albums: Flow<List<Album>> = songs.map { songList ->
        songList.groupBy { it.album }.map { (albumName, songs) ->
            val first = songs.first()
            Album(
                id = first.id,
                name = albumName,
                artist = first.albumArtist.ifEmpty { first.artist },
                artworkUri = first.artworkUri,
                songCount = songs.size,
                songs = songs
            )
        }.sortedBy { it.name.lowercase() }
    }

    val artists: Flow<List<Artist>> = songs.map { songList ->
        songList.groupBy { it.artist }.map { (artistName, songs) ->
            Artist(
                id = songs.first().id,
                name = artistName,
                songCount = songs.size,
                albumsCount = songs.map { it.album }.distinct().size,
                songs = songs
            )
        }.sortedBy { it.name.lowercase() }
    }

    val folders: Flow<List<Folder>> = songs.map { songList ->
        songList.groupBy { it.folderPath }.map { (path, songs) ->
            val folderName = if (path.isNotEmpty()) File(path).name else "Music Folder"
            Folder(
                path = path,
                name = folderName,
                songCount = songs.size,
                songs = songs
            )
        }.sortedBy { it.name.lowercase() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val playlists: Flow<List<Playlist>> = dao.getAllPlaylists().flatMapLatest { entities ->
        if (entities.isEmpty()) {
            flowOf(emptyList())
        } else {
            val flows = entities.map { entity ->
                dao.getPlaylistSongIds(entity.id).combine(_rawSongs) { songIds, allSongs ->
                    val idMap = allSongs.associateBy { it.id }
                    val playlistSongs = songIds.mapNotNull { idMap[it] }
                    Playlist(
                        id = entity.id,
                        name = entity.name,
                        createdAt = entity.createdAt,
                        songCount = playlistSongs.size,
                        songs = playlistSongs
                    )
                }
            }
            combine(flows) { array -> array.toList() }
        }
    }

    val recentlyPlayed: Flow<List<Song>> = dao.getRecentlyPlayed(30).combine(songs) { historyList, allSongs ->
        val songMap = allSongs.associateBy { it.id }
        historyList.mapNotNull { history -> songMap[history.songId] }
    }

    val mostPlayed: Flow<List<Song>> = dao.getMostPlayed(30).combine(songs) { historyList, allSongs ->
        val songMap = allSongs.associateBy { it.id }
        historyList.mapNotNull { history -> songMap[history.songId] }
    }

    init {
        // 1. Immediately load cached songs from local Room database without blocking UI
        repositoryScope.launch {
            dao.getAllSongsFlow().collect { cachedList ->
                if (cachedList.isNotEmpty() || _rawSongs.value.isEmpty()) {
                    _rawSongs.value = cachedList.map { it.toSong() }
                }
            }
        }

        // 2. Register ContentObserver on MediaStore to auto-sync when music files are added/deleted
        try {
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                private var lastScanTime = 0L
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    val now = System.currentTimeMillis()
                    if (now - lastScanTime > 1500) {
                        lastScanTime = now
                        repositoryScope.launch {
                            scanMusic()
                        }
                    }
                }
            }
            val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
            context.contentResolver.registerContentObserver(collectionUri, true, observer)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun scanMusic() = withContext(Dispatchers.IO) {
        _isScanning.value = true
        try {
            val scannedEntities = scanner.scanAudioFiles()
            val existingCached = dao.getAllSongs().associateBy { it.id }

            // Determine new or updated songs
            val toUpsert = mutableListOf<SongEntity>()
            for (scanned in scannedEntities) {
                val existing = existingCached[scanned.id]
                if (existing == null || existing.dateModified != scanned.dateModified || existing.duration != scanned.duration) {
                    toUpsert.add(scanned)
                }
            }

            // Determine removed songs
            val scannedIds = scannedEntities.map { it.id }.toSet()
            val toDeleteIds = existingCached.keys.filter { !scannedIds.contains(it) }

            if (toUpsert.isNotEmpty()) {
                dao.insertSongs(toUpsert)
            }
            if (toDeleteIds.isNotEmpty()) {
                dao.deleteSongs(toDeleteIds)
            }

            if (scannedEntities.isEmpty() && existingCached.isNotEmpty()) {
                dao.clearSongs()
            }

            _rawSongs.value = scannedEntities.map { it.toSong() }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun toggleFavorite(songId: Long) = withContext(Dispatchers.IO) {
        if (dao.isFavorite(songId)) {
            dao.removeFavorite(songId)
        } else {
            dao.addFavorite(FavoriteEntity(songId = songId))
        }
    }

    suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
        dao.insertPlaylist(PlaylistEntity(name = name))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) = withContext(Dispatchers.IO) {
        dao.renamePlaylist(playlistId, name)
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        dao.deletePlaylistSongs(playlistId)
        dao.deletePlaylist(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) = withContext(Dispatchers.IO) {
        dao.addSongToPlaylist(PlaylistSongEntity(playlistId = playlistId, songId = songId))
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) = withContext(Dispatchers.IO) {
        dao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun deleteSong(song: Song): PendingIntent? = withContext(Dispatchers.IO) {
        val uri = song.contentUri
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
            val fullPath = if (song.folderPath.isNotEmpty() && song.fileName.isNotEmpty()) {
                "${song.folderPath}/${song.fileName}"
            } else if (song.folderPath.isNotEmpty()) {
                song.folderPath
            } else ""
            if (fullPath.isNotEmpty()) {
                val file = java.io.File(fullPath)
                if (file.exists()) {
                    file.delete()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (pendingIntent == null) {
            dao.deleteSong(song.id)
            dao.removeFavorite(song.id)
            dao.removeSongFromAllPlaylists(song.id)
            _rawSongs.value = _rawSongs.value.filterNot { it.id == song.id }
        }

        return@withContext pendingIntent
    }

    suspend fun confirmDeleteSong(song: Song) = withContext(Dispatchers.IO) {
        dao.deleteSong(song.id)
        dao.removeFavorite(song.id)
        dao.removeSongFromAllPlaylists(song.id)
        _rawSongs.value = _rawSongs.value.filterNot { it.id == song.id }
    }

    suspend fun recordSongPlayed(songId: Long) = withContext(Dispatchers.IO) {
        val existing = dao.getHistoryForSong(songId)
        val newCount = (existing?.playCount ?: 0) + 1
        val lastPos = existing?.lastPositionMs ?: 0L
        dao.insertOrUpdateHistory(
            PlaybackHistoryEntity(
                songId = songId,
                lastPlayedAt = System.currentTimeMillis(),
                playCount = newCount,
                lastPositionMs = lastPos
            )
        )
    }

    suspend fun saveSongPosition(songId: Long, positionMs: Long) = withContext(Dispatchers.IO) {
        val existing = dao.getHistoryForSong(songId)
        if (existing != null) {
            dao.updatePlaybackPosition(songId, positionMs)
        } else {
            dao.insertOrUpdateHistory(
                PlaybackHistoryEntity(
                    songId = songId,
                    lastPlayedAt = System.currentTimeMillis(),
                    playCount = 1,
                    lastPositionMs = positionMs
                )
            )
        }
        preferences.saveLastSession(songId, positionMs)
    }

    suspend fun getSavedPosition(songId: Long): Long = withContext(Dispatchers.IO) {
        dao.getSavedPosition(songId) ?: 0L
    }

    fun searchSongs(query: String): List<Song> {
        if (query.isBlank()) return emptyList()
        val q = query.trim().lowercase()
        return _rawSongs.value.filter { song ->
            song.title.lowercase().contains(q) ||
                    song.artist.lowercase().contains(q) ||
                    song.album.lowercase().contains(q) ||
                    song.fileName.lowercase().contains(q) ||
                    song.genre.lowercase().contains(q)
        }
    }
}
