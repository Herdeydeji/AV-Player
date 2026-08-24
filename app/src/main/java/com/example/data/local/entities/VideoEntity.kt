package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Video

@Entity(tableName = "cached_videos")
data class VideoEntity(
    @PrimaryKey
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
    val thumbnailUri: String?
) {
    fun toVideo(isPlayed: Boolean = false): Video {
        return Video(
            id = id,
            uriString = uriString,
            title = title,
            durationMs = durationMs,
            width = width,
            height = height,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            dateAdded = dateAdded,
            dateModified = dateModified,
            folderName = folderName,
            folderPath = folderPath,
            thumbnailUri = thumbnailUri,
            isPlayed = isPlayed
        )
    }

    companion object {
        fun fromVideo(video: Video): VideoEntity {
            return VideoEntity(
                id = video.id,
                uriString = video.uriString,
                title = video.title,
                durationMs = video.durationMs,
                width = video.width,
                height = video.height,
                mimeType = video.mimeType,
                sizeBytes = video.sizeBytes,
                dateAdded = video.dateAdded,
                dateModified = video.dateModified,
                folderName = video.folderName,
                folderPath = video.folderPath,
                thumbnailUri = video.thumbnailUri
            )
        }
    }
}
