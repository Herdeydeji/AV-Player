package com.example.data.mediastore

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.data.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class VideoMediaStoreScanner(private val context: Context) {

    suspend fun scanVideoFiles(): List<Video> = withContext(Dispatchers.IO) {
        val videos = mutableListOf<Video>()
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
                val dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                val bucketNameColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val displayName = cursor.getString(displayNameColumn) ?: ""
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
                    val size = cursor.getLong(sizeColumn)
                    val dateAdded = cursor.getLong(dateAddedColumn)
                    val dateModified = cursor.getLong(dateModifiedColumn)
                    val filePath = cursor.getString(dataColumn) ?: ""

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

                    val thumbFile = File(context.cacheDir, "video_thumbs/video_$id.jpg")
                    if (thumbFile.parentFile?.exists() != true) thumbFile.parentFile?.mkdirs()

                    var thumbUriStr: String? = null
                    if (thumbFile.exists() && thumbFile.length() > 0L) {
                        thumbUriStr = Uri.fromFile(thumbFile).toString()
                    } else {
                        var bmp: android.graphics.Bitmap? = null
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                bmp = context.contentResolver.loadThumbnail(contentUri, android.util.Size(480, 360), null)
                            } else {
                                bmp = MediaStore.Video.Thumbnails.getThumbnail(
                                    context.contentResolver,
                                    id,
                                    MediaStore.Video.Thumbnails.MINI_KIND,
                                    null
                                )
                            }
                        } catch (e: Exception) {
                            // MediaStore thumbnail fail, fallback to retriever
                        }

                        if (bmp == null) {
                            val retriever = android.media.MediaMetadataRetriever()
                            try {
                                retriever.setDataSource(context, contentUri)
                                bmp = retriever.getFrameAtTime(1_000_000L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                                    ?: retriever.frameAtTime
                            } catch (e: Exception) {
                                if (filePath.isNotEmpty()) {
                                    try {
                                        retriever.setDataSource(filePath)
                                        bmp = retriever.getFrameAtTime(1_000_000L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                                            ?: retriever.frameAtTime
                                    } catch (ex: Exception) {
                                        // Ignore
                                    }
                                }
                            } finally {
                                try { retriever.release() } catch (e: Exception) {}
                            }
                        }

                        if (bmp != null) {
                            try {
                                thumbFile.outputStream().use { out ->
                                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
                                }
                                thumbUriStr = Uri.fromFile(thumbFile).toString()
                            } catch (e: Exception) {
                                e.printStackTrace()
                            } finally {
                                bmp.recycle()
                            }
                        }
                    }

                    videos.add(
                        Video(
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
                            thumbnailUri = thumbUriStr
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        videos
    }
}
