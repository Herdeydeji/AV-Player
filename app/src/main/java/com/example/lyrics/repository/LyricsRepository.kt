package com.example.lyrics.repository

import android.content.Context
import com.example.data.local.LyricsDao
import com.example.data.local.entities.LyricsEntity
import com.example.data.model.Lyrics
import com.example.data.model.LyricsState
import com.example.data.model.Song
import com.example.lyrics.provider.LrclibLyricsProvider
import com.example.lyrics.provider.LyricsFetchResult
import com.example.lyrics.provider.LyricsProvider
import com.example.lyrics.provider.LyricsQuery
import com.example.lyrics.provider.MusixmatchLyricsProvider
import com.example.lyrics.util.LyricsParser
import com.example.lyrics.util.NetworkHelper
import com.example.lyrics.util.TrackIdentifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class LyricsRepository(
    private val context: Context,
    private val lyricsDao: LyricsDao,
    private val musixmatchApiKeyProvider: () -> String? = { null },
    private val customProviders: List<LyricsProvider>? = null
) {
    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val inFlightRequests = ConcurrentHashMap<String, Mutex>()
    private val cachedMemoryState = ConcurrentHashMap<String, LyricsState>()

    private val providers: List<LyricsProvider> by lazy {
        customProviders ?: listOf(
            MusixmatchLyricsProvider(musixmatchApiKeyProvider),
            LrclibLyricsProvider()
        )
    }

    /**
     * Retrieves lyrics for a song, observing local Room offline cache first before attempting network.
     */
    suspend fun getLyrics(song: Song, isrc: String? = null, forceRefresh: Boolean = false): LyricsState = withContext(Dispatchers.IO) {
        val trackKey = TrackIdentifier.generateTrackKey(song, isrc)

        // 1. Check local Room storage unless force refresh
        if (!forceRefresh) {
            val localEntity = lyricsDao.getLyricsByTrackKey(trackKey) ?: lyricsDao.getLyricsBySongId(song.id)
            if (localEntity != null) {
                val lyrics = localEntity.toLyrics()
                val parsedLines = LyricsParser.parse(lyrics.syncedLyrics ?: lyrics.plainLyrics)
                val isSynced = !lyrics.syncedLyrics.isNullOrBlank()

                val state = if (lyrics.isDownloaded) {
                    LyricsState.Downloaded(lyrics, parsedLines, isSynced)
                } else {
                    LyricsState.AvailableOnline(lyrics, parsedLines, isSynced)
                }
                cachedMemoryState[trackKey] = state
                return@withContext state
            }
        }

        // 2. Check network connectivity
        val isOnline = NetworkHelper.isOnline(context)
        if (!isOnline) {
            val offlineState = LyricsState.OfflineNotDownloaded()
            cachedMemoryState[trackKey] = offlineState
            return@withContext offlineState
        }

        // 3. Deduplicate network requests using Mutex
        val mutex = inFlightRequests.computeIfAbsent(trackKey) { Mutex() }
        mutex.withLock {
            // Re-check DB in case another concurrent request just finished writing
            if (!forceRefresh) {
                val doubleCheck = lyricsDao.getLyricsByTrackKey(trackKey)
                if (doubleCheck != null) {
                    val lyrics = doubleCheck.toLyrics()
                    val parsedLines = LyricsParser.parse(lyrics.syncedLyrics ?: lyrics.plainLyrics)
                    val state = if (lyrics.isDownloaded) {
                        LyricsState.Downloaded(lyrics, parsedLines, lyrics.isSynced)
                    } else {
                        LyricsState.AvailableOnline(lyrics, parsedLines, lyrics.isSynced)
                    }
                    return@withContext state
                }
            }

            val query = LyricsQuery(
                song = song,
                isrc = isrc,
                title = song.title,
                artist = song.artist,
                album = song.album,
                durationSeconds = song.duration / 1000
            )

            var lastErrorMessage: String? = null
            var hasNetworkIssue = false

            for (provider in providers) {
                when (val result = provider.searchLyrics(query)) {
                    is LyricsFetchResult.Success -> {
                        val lyrics = result.lyrics.copy(
                            songId = song.id,
                            trackKey = trackKey
                        )

                        // Cache in Room DB
                        lyricsDao.insertLyrics(LyricsEntity.fromLyrics(lyrics))

                        val parsedLines = LyricsParser.parse(lyrics.syncedLyrics ?: lyrics.plainLyrics)
                        val state = LyricsState.AvailableOnline(
                            lyrics = lyrics,
                            lines = parsedLines,
                            isSynced = lyrics.isSynced
                        )
                        cachedMemoryState[trackKey] = state
                        return@withContext state
                    }
                    is LyricsFetchResult.NotFound -> {
                        // Continue to next provider in fallback chain
                    }
                    is LyricsFetchResult.Error -> {
                        lastErrorMessage = result.message
                        if (result.isNetworkError) hasNetworkIssue = true
                    }
                }
            }

            val finalState = when {
                hasNetworkIssue -> LyricsState.Error("Network error. Check your internet connection.")
                lastErrorMessage != null && lastErrorMessage.contains("authorization", ignoreCase = true) -> {
                    LyricsState.NotFound("Lyrics not found for this song.")
                }
                else -> LyricsState.NotFound("Lyrics not found for this song.")
            }

            cachedMemoryState[trackKey] = finalState
            return@withContext finalState
        }
    }

    /**
     * Performs a manual search for lyrics with custom title and artist query overrides.
     */
    suspend fun searchLyricsCustom(song: Song, customTitle: String, customArtist: String): LyricsState = withContext(Dispatchers.IO) {
        val trackKey = TrackIdentifier.generateTrackKey(song)
        val query = LyricsQuery(
            song = song,
            title = customTitle.ifBlank { song.title },
            artist = customArtist.ifBlank { song.artist },
            album = song.album,
            durationSeconds = song.duration / 1000
        )

        for (provider in providers) {
            when (val result = provider.searchLyrics(query)) {
                is LyricsFetchResult.Success -> {
                    val lyrics = result.lyrics.copy(
                        songId = song.id,
                        trackKey = trackKey,
                        title = customTitle.ifBlank { song.title },
                        artist = customArtist.ifBlank { song.artist }
                    )
                    lyricsDao.insertLyrics(LyricsEntity.fromLyrics(lyrics))
                    val parsedLines = LyricsParser.parse(lyrics.syncedLyrics ?: lyrics.plainLyrics)
                    val state = LyricsState.AvailableOnline(
                        lyrics = lyrics,
                        lines = parsedLines,
                        isSynced = lyrics.isSynced
                    )
                    cachedMemoryState[trackKey] = state
                    return@withContext state
                }
                else -> {}
            }
        }

        val notFoundState = LyricsState.NotFound("No lyrics found for \"${customTitle.ifBlank { song.title }}\" by ${customArtist.ifBlank { song.artist }}")
        cachedMemoryState[trackKey] = notFoundState
        notFoundState
    }

    /**
     * Marks lyrics as permanently downloaded for offline playback and stores to Room.
     */
    suspend fun downloadLyrics(lyrics: Lyrics): LyricsState = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val updated = lyrics.copy(isDownloaded = true, downloadedAt = now, updatedAt = now)
        lyricsDao.insertLyrics(LyricsEntity.fromLyrics(updated))

        val parsedLines = LyricsParser.parse(updated.syncedLyrics ?: updated.plainLyrics)
        val state = LyricsState.Downloaded(updated, parsedLines, updated.isSynced)
        cachedMemoryState[lyrics.trackKey] = state
        state
    }

    /**
     * Removes downloaded status from Room or clears local lyrics cache for the track.
     */
    suspend fun removeDownloadedLyrics(lyrics: Lyrics): LyricsState = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val updated = lyrics.copy(isDownloaded = false, downloadedAt = 0L, updatedAt = now)
        lyricsDao.updateDownloadStatus(lyrics.trackKey, isDownloaded = false, downloadedAt = 0L, updatedAt = now)

        val parsedLines = LyricsParser.parse(updated.syncedLyrics ?: updated.plainLyrics)
        val state = LyricsState.AvailableOnline(updated, parsedLines, updated.isSynced)
        cachedMemoryState[lyrics.trackKey] = state
        state
    }

    /**
     * Clears all lyrics for a deleted song from Room.
     */
    suspend fun deleteLyricsForSong(songId: Long) = withContext(Dispatchers.IO) {
        lyricsDao.deleteLyricsBySongId(songId)
    }

    /**
     * Observes all offline downloaded lyrics.
     */
    fun getAllDownloadedLyrics(): Flow<List<Lyrics>> {
        return lyricsDao.getAllDownloadedLyrics().map { list ->
            list.map { it.toLyrics() }
        }
    }
}
