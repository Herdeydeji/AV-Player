package com.example.data.local.entities

import androidx.room.Entity

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"]
)
data class PlaylistSongEntity(
    val playlistId: Long,
    val songId: Long,
    val songOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)
