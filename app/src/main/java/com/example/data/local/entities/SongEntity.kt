package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Song
import android.net.Uri

@Entity(tableName = "cached_songs")
data class SongEntity(
    @PrimaryKey
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val duration: Long,
    val contentUriString: String,
    val artworkUriString: String?,
    val trackNumber: Int,
    val year: Int,
    val fileName: String,
    val folderPath: String,
    val dateAdded: Long,
    val dateModified: Long,
    val fileSize: Long,
    val mimeType: String = "audio/*"
) {
    fun toSong(isFavorite: Boolean = false, playCount: Int = 0): Song {
        return Song(
            id = id,
            title = title,
            artist = artist,
            album = album,
            albumArtist = albumArtist,
            duration = duration,
            contentUri = Uri.parse(contentUriString),
            artworkUri = artworkUriString?.let { Uri.parse(it) },
            trackNumber = trackNumber,
            year = year,
            fileName = fileName,
            folderPath = folderPath,
            dateAdded = dateAdded,
            fileSize = fileSize,
            isFavorite = isFavorite,
            playCount = playCount
        )
    }

    companion object {
        fun fromSong(song: Song, dateModified: Long = System.currentTimeMillis()): SongEntity {
            return SongEntity(
                id = song.id,
                title = song.title,
                artist = song.artist,
                album = song.album,
                albumArtist = song.albumArtist,
                duration = song.duration,
                contentUriString = song.contentUri.toString(),
                artworkUriString = song.artworkUri?.toString(),
                trackNumber = song.trackNumber,
                year = song.year,
                fileName = song.fileName,
                folderPath = song.folderPath,
                dateAdded = song.dateAdded,
                dateModified = dateModified,
                fileSize = song.fileSize
            )
        }
    }
}
