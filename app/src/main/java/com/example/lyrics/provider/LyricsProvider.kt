package com.example.lyrics.provider

import com.example.data.model.Lyrics
import com.example.data.model.Song

data class LyricsQuery(
    val song: Song,
    val isrc: String? = null,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationSeconds: Long = 0L
)

sealed interface LyricsFetchResult {
    data class Success(
        val lyrics: Lyrics,
        val confidence: Double
    ) : LyricsFetchResult

    data class NotFound(val reason: String = "Lyrics not found for this track") : LyricsFetchResult

    data class Error(
        val message: String,
        val isNetworkError: Boolean = false,
        val cause: Throwable? = null
    ) : LyricsFetchResult
}

interface LyricsProvider {
    val name: String
    suspend fun searchLyrics(query: LyricsQuery): LyricsFetchResult
}
