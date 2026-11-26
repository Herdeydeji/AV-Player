package com.example.data.mediastore

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.data.local.entities.VideoEntity
import com.example.media.AudityMediaEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class VideoMediaStoreScanner(private val context: Context) {

    suspend fun scanVideoFiles(): List<VideoEntity> = withContext(Dispatchers.IO) {
        val videoEntities = mutableListOf<VideoEntity>()
        val seenIds = HashSet<Long>()
        val seenPaths = HashSet<String>()

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.DATA
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val displayNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val mimeTypeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val dateModifiedColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val dataColumn = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val bucketNameColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val displayName = cursor.getString(displayNameColumn) ?: ""
                    if (displayName.startsWith(".trashed-")) continue
                    val size = cursor.getLong(sizeColumn)
                    if (size <= 0L) continue

                    val titleRaw = cursor.getString(titleColumn) ?: ""
                    val displayNameClean = if (displayName.isNotEmpty()) displayName.substringBeforeLast(".") else ""
                    val title = if (displayNameClean.isNotBlank()) {
                        displayNameClean
                    } else if (titleRaw.isNotBlank() && !titleRaw.equals("stereo", ignoreCase = true) && !titleRaw.equals("sterio", ignoreCase = true)) {
                        titleRaw
                    } else {
                        "Video $id"
                    }
                    val duration = cursor.getLong(durationColumn)
                    val width = cursor.getInt(widthColumn)
                    val height = cursor.getInt(heightColumn)
                    val mimeType = cursor.getString(mimeTypeColumn) ?: "video/*"
                    val dateAdded = cursor.getLong(dateAddedColumn)
                    val dateModified = cursor.getLong(dateModifiedColumn)
                    val filePath = if (dataColumn >= 0) cursor.getString(dataColumn) ?: "" else ""

                    val contentUri: Uri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    val folderName = if (bucketNameColumn >= 0 && !cursor.getString(bucketNameColumn).isNullOrEmpty()) {
                        cursor.getString(bucketNameColumn)
                    } else if (filePath.isNotEmpty()) {
                        File(filePath).parentFile?.name ?: "Videos"
                    } else "Videos"

                    val folderPath = if (filePath.isNotEmpty()) {
                        File(filePath).parent ?: "Root"
                    } else "Videos"

                    seenIds.add(id)
                    if (filePath.isNotEmpty()) seenPaths.add(filePath)

                    videoEntities.add(
                        VideoEntity(
                            id = id,
                            uriString = contentUri.toString(),
                            title = title,
                            durationMs = duration,
                            width = width,
                            height = height,
                            mimeType = mimeType,
                            sizeBytes = size,
                            dateAdded = dateAdded,
                            dateModified = dateModified,
                            folderName = folderName,
                            folderPath = folderPath,
                            thumbnailUri = contentUri.toString()
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Secondary pass: discover MKV, AVI, FLV, TS, VOB, WMV, RMVB, etc. indexed under MediaStore.Files
        scanUnindexedVideosInFiles(videoEntities, seenIds, seenPaths)

        videoEntities
    }

    private fun scanUnindexedVideosInFiles(
        target: MutableList<VideoEntity>,
        seenIds: HashSet<Long>,
        seenPaths: HashSet<String>
    ) {
        val filesUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }

        val projection = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.TITLE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.DATA
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.DURATION)
                add(MediaStore.MediaColumns.WIDTH)
                add(MediaStore.MediaColumns.HEIGHT)
                add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            }
        }.toTypedArray()

        try {
            context.contentResolver.query(
                filesUri,
                projection,
                "${MediaStore.Files.FileColumns.SIZE} > 0",
                null,
                "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.TITLE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val addedCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_ADDED)
                val modCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val durationCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.DURATION)
                } else -1
                val widthCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
                } else -1
                val heightCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
                } else -1
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    if (seenIds.contains(id)) continue

                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    if (filePath.isNotEmpty() && seenPaths.contains(filePath)) continue

                    val displayName = (if (nameCol >= 0) cursor.getString(nameCol) else null)
                        ?: if (filePath.isNotEmpty()) File(filePath).name else ""
                    if (displayName.isBlank() || displayName.startsWith(".trashed-")) continue

                    val ext = displayName.substringAfterLast('.', "").lowercase()
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty().lowercase() else ""

                    val isVideoFile = ext in AudityMediaEngine.VIDEO_EXTENSIONS ||
                        (mime.startsWith("video/") && ext !in AudityMediaEngine.AUDIO_EXTENSIONS)
                    if (!isVideoFile) continue

                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    if (size <= 0L) continue

                    val titleRaw = if (titleCol >= 0) cursor.getString(titleCol) ?: "" else ""
                    val title = displayName.substringBeforeLast('.').ifBlank {
                        titleRaw.ifBlank { "Video $id" }
                    }
                    val duration = if (durationCol >= 0 && !cursor.isNull(durationCol)) cursor.getLong(durationCol) else 0L
                    val width = if (widthCol >= 0 && !cursor.isNull(widthCol)) cursor.getInt(widthCol) else 0
                    val height = if (heightCol >= 0 && !cursor.isNull(heightCol)) cursor.getInt(heightCol) else 0
                    val dateAdded = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                    val dateModified = if (modCol >= 0) cursor.getLong(modCol) else dateAdded

                    val folderName = if (bucketCol >= 0 && !cursor.getString(bucketCol).isNullOrEmpty()) {
                        cursor.getString(bucketCol)
                    } else if (filePath.isNotEmpty()) {
                        File(filePath).parentFile?.name ?: "Videos"
                    } else "Videos"
                    val folderPath = if (filePath.isNotEmpty()) {
                        File(filePath).parent ?: "Files"
                    } else "Files"

                    val contentUri = ContentUris.withAppendedId(filesUri, id)

                    seenIds.add(id)
                    if (filePath.isNotEmpty()) seenPaths.add(filePath)

                    target.add(
                        VideoEntity(
                            id = id,
                            uriString = contentUri.toString(),
                            title = title,
                            durationMs = duration,
                            width = width,
                            height = height,
                            mimeType = mime.ifBlank { "video/*" },
                            sizeBytes = size,
                            dateAdded = dateAdded,
                            dateModified = dateModified,
                            folderName = folderName,
                            folderPath = folderPath,
                            thumbnailUri = contentUri.toString()
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
