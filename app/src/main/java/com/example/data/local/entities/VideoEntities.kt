package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "video_history")
data class VideoHistoryEntity(
    @PrimaryKey val videoId: Long,
    val lastPlayedAt: Long = System.currentTimeMillis(),
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playCount: Int = 1
)

@Entity(tableName = "video_resume")
data class VideoResumeEntity(
    @PrimaryKey val videoId: Long,
    val positionMs: Long,
    val durationMs: Long,
    val lastUpdated: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_favorites")
data class VideoFavoriteEntity(
    @PrimaryKey val videoId: Long,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_playlists")
data class VideoPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_playlist_videos", primaryKeys = ["playlistId", "videoId"])
data class VideoPlaylistVideoEntity(
    val playlistId: Long,
    val videoId: Long,
    val videoOrder: Int = 0
)
