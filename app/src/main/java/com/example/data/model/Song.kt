package com.example.data.model

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String = "",
    val duration: Long, // in milliseconds
    val contentUri: Uri,
    val artworkUri: Uri? = null,
    val trackNumber: Int = 0,
    val year: Int = 0,
    val genre: String = "Unknown",
    val fileName: String = "",
    val folderPath: String = "",
    val dateAdded: Long = 0,
    val fileSize: Long = 0,
    val isFavorite: Boolean = false,
    val playCount: Int = 0
)

data class Album(
    val id: Long,
    val name: String,
    val artist: String,
    val artworkUri: Uri? = null,
    val songCount: Int = 0,
    val songs: List<Song> = emptyList()
)

data class Artist(
    val id: Long,
    val name: String,
    val songCount: Int = 0,
    val albumsCount: Int = 0,
    val songs: List<Song> = emptyList()
)

data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val songCount: Int = 0,
    val songs: List<Song> = emptyList()
)

data class Folder(
    val path: String,
    val name: String,
    val songCount: Int = 0,
    val songs: List<Song> = emptyList()
)

enum class RepeatMode {
    OFF, ONE, ALL
}

enum class SortOrder(val displayName: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    RECENTLY_ADDED("Recently Added"),
    DURATION("Duration")
}

enum class ThemeMode(val displayName: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}
