package com.example.ui.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaThumbnailFetcher(
    private val data: Uri,
    private val options: Options,
    private val context: Context
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val contentResolver = context.contentResolver

        // 1. On Android 10+ (API 29+), contentResolver.loadThumbnail works natively for both MediaStore Video and Audio Uris
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val size = Size(512, 512)
                val bitmap = contentResolver.loadThumbnail(data, size, null)
                return@withContext DrawableResult(
                    drawable = BitmapDrawable(context.resources, bitmap),
                    isSampled = false,
                    dataSource = DataSource.DISK
                )
            } catch (e: Throwable) {
                // proceed to fallback
            }
        }

        // 2. Try MediaMetadataRetriever (embedded artwork for audio files or frame for video files)
        try {
            val retriever = MediaMetadataRetriever()
            try {
                if (data.scheme == "file" || data.scheme == "content") {
                    retriever.setDataSource(context, data)
                } else {
                    retriever.setDataSource(data.toString())
                }

                // Check for embedded picture (audio ID3 / FLAC / MP4 cover art)
                val embedded = retriever.embeddedPicture
                if (embedded != null && embedded.isNotEmpty()) {
                    val bitmap = BitmapFactory.decodeByteArray(embedded, 0, embedded.size)
                    if (bitmap != null) {
                        return@withContext DrawableResult(
                            drawable = BitmapDrawable(context.resources, bitmap),
                            isSampled = false,
                            dataSource = DataSource.DISK
                        )
                    }
                }

                // If no embedded picture, check if it's a video and extract a frame
                val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
                if (hasVideo == "yes" || hasVideo != null) {
                    val frame = retriever.getFrameAtTime(1000000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                    if (frame != null) {
                        return@withContext DrawableResult(
                            drawable = BitmapDrawable(context.resources, frame),
                            isSampled = false,
                            dataSource = DataSource.DISK
                        )
                    }
                }
            } finally {
                try {
                    retriever.release()
                } catch (e: Throwable) {
                    // ignore
                }
            }
        } catch (e: Throwable) {
            // fallback
        }

        // 3. For legacy audio album art: content://media/external/audio/albumart/<id> or direct stream
        try {
            contentResolver.openInputStream(data)?.use { inputStream ->
                val bitmap = BitmapFactory.decodeStream(inputStream)
                if (bitmap != null) {
                    return@withContext DrawableResult(
                        drawable = BitmapDrawable(context.resources, bitmap),
                        isSampled = false,
                        dataSource = DataSource.DISK
                    )
                }
            }
        } catch (e: Throwable) {
            // ignore
        }

        null
    }

    class Factory(private val context: Context) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            val scheme = data.scheme
            val auth = data.authority ?: ""
            val path = data.path ?: ""
            if (scheme == "content" || scheme == "file" ||
                auth.contains("media") ||
                path.endsWith(".mp3", true) ||
                path.endsWith(".m4a", true) ||
                path.endsWith(".flac", true) ||
                path.endsWith(".wav", true) ||
                path.endsWith(".ogg", true) ||
                path.endsWith(".aac", true) ||
                path.endsWith(".mp4", true) ||
                path.endsWith(".mkv", true) ||
                path.endsWith(".webm", true) ||
                path.endsWith(".mov", true) ||
                path.endsWith(".3gp", true) ||
                path.endsWith(".avi", true)
            ) {
                return MediaThumbnailFetcher(data, options, context)
            }
            return null
        }
    }
}
