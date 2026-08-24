package com.example.data.model

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class Lyrics(
    val id: Long = 0,
    val trackKey: String,
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String = "",
    val isrc: String? = null,
    val provider: String = "Musixmatch",
    val providerTrackId: String? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
    val language: String? = null,
    val isDownloaded: Boolean = false,
    val downloadedAt: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isSynced: Boolean
        get() = !syncedLyrics.isNullOrBlank()

    val hasLyrics: Boolean
        get() = !syncedLyrics.isNullOrBlank() || !plainLyrics.isNullOrBlank()
}

sealed interface LyricsState {
    data object Idle : LyricsState
    data class Loading(val message: String = "Fetching lyrics...") : LyricsState
    data class AvailableOnline(
        val lyrics: Lyrics,
        val lines: List<LyricLine>,
        val isSynced: Boolean
    ) : LyricsState
    data class Downloaded(
        val lyrics: Lyrics,
        val lines: List<LyricLine>,
        val isSynced: Boolean
    ) : LyricsState
    data class NotFound(val message: String = "Lyrics not found for this song.") : LyricsState
    data class OfflineNotDownloaded(val message: String = "Lyrics aren't available offline. Connect to the internet to find them.") : LyricsState
    data class Error(val userMessage: String = "Couldn't load lyrics. Check your internet connection.") : LyricsState
}
