package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.Lyrics

@Entity(
    tableName = "saved_lyrics",
    indices = [
        Index(value = ["trackKey"], unique = true),
        Index(value = ["songId"])
    ]
)
data class LyricsEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val trackKey: String,
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val isrc: String?,
    val provider: String,
    val providerTrackId: String?,
    val plainLyrics: String?,
    val syncedLyrics: String?,
    val language: String?,
    val isDownloaded: Boolean,
    val downloadedAt: Long,
    val updatedAt: Long
) {
    fun toLyrics(): Lyrics {
        return Lyrics(
            id = id,
            trackKey = trackKey,
            songId = songId,
            title = title,
            artist = artist,
            album = album,
            isrc = isrc,
            provider = provider,
            providerTrackId = providerTrackId,
            plainLyrics = plainLyrics,
            syncedLyrics = syncedLyrics,
            language = language,
            isDownloaded = isDownloaded,
            downloadedAt = downloadedAt,
            updatedAt = updatedAt
        )
    }

    companion object {
        fun fromLyrics(lyrics: Lyrics): LyricsEntity {
            return LyricsEntity(
                id = lyrics.id,
                trackKey = lyrics.trackKey,
                songId = lyrics.songId,
                title = lyrics.title,
                artist = lyrics.artist,
                album = lyrics.album,
                isrc = lyrics.isrc,
                provider = lyrics.provider,
                providerTrackId = lyrics.providerTrackId,
                plainLyrics = lyrics.plainLyrics,
                syncedLyrics = lyrics.syncedLyrics,
                language = lyrics.language,
                isDownloaded = lyrics.isDownloaded,
                downloadedAt = lyrics.downloadedAt,
                updatedAt = lyrics.updatedAt
            )
        }
    }
}
