package com.example.data.model

import android.net.Uri

data class Video(
    val id: Long,
    val uriString: String,
    val title: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val sizeBytes: Long,
    val dateAdded: Long,
    val dateModified: Long,
    val folderName: String,
    val folderPath: String,
    val thumbnailUri: String? = null,
    val isPlayed: Boolean = false
) {
    val contentUri: Uri
        get() = Uri.parse(uriString)

    val resolutionString: String
        get() = if (width > 0 && height > 0) "${width}x${height}" else "SD"

    val displayQuality: String
        get() = when {
            height >= 2160 -> "4K"
            height >= 1440 -> "2K"
            height >= 1080 -> "1080p"
            height >= 720 -> "720p"
            height >= 480 -> "480p"
            else -> if (height > 0) "${height}p" else "Video"
        }
}

data class VideoFolder(
    val name: String,
    val path: String,
    val videoCount: Int,
    val thumbnailUri: String? = null
)

data class VideoProgress(
    val video: Video,
    val positionMs: Long,
    val durationMs: Long,
    val lastUpdated: Long
) {
    val progressPercentage: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class VideoPlaylist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val videoCount: Int = 0
)
