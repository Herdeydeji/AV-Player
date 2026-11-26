package com.example.media

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ExtractorsFactory
import com.example.data.model.Song
import com.example.data.model.Video
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlin.math.absoluteValue

sealed interface OpenedMedia {
    data class VideoItem(val video: Video) : OpenedMedia
    data class AudioItem(val song: Song) : OpenedMedia
}

object AudityMediaEngine {

    val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "m4v",
        "3gp", "3g2", "ts", "mts", "m2ts", "vob", "mpg", "mpeg",
        "divx", "xvid", "rm", "rmvb", "ogv", "asf", "f4v", "mxf", "m2v"
    )

    val AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "m4b", "flac", "opus", "ogg", "oga", "wav",
        "aac", "adts", "wma", "alac", "aiff", "aif", "ape", "wv",
        "dsf", "dff", "amr", "ac3", "eac3", "dts", "mka", "caf"
    )

    @OptIn(UnstableApi::class)
    fun createVideoRenderersFactory(
        context: Context,
        preferSoftware: Boolean = false,
        audioProcessor: AudioProcessor? = null
    ): RenderersFactory {
        val mode = if (preferSoftware) {
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        } else {
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        }
        return object : NextRenderersFactory(context) {
            override fun buildAudioSink(
                ctx: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                val builder = DefaultAudioSink.Builder(ctx)
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(true)
                if (audioProcessor != null) {
                    builder.setAudioProcessors(arrayOf(audioProcessor))
                }
                return builder.build()
            }
        }.apply {
            setExtensionRendererMode(mode)
            setEnableDecoderFallback(true)
            forceEnableMediaCodecAsynchronousQueueing()
        }
    }

    @OptIn(UnstableApi::class)
    fun createExtractorsFactory(): ExtractorsFactory {
        return DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
    }

    fun resolveOpenedMedia(
        context: Context,
        uri: Uri,
        explicitMimeType: String? = null
    ): OpenedMedia? {
        var displayName: String? = null
        var fileSize = 0L

        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                }
            }
        } catch (_: Exception) {
        }

        val resolvedName = displayName?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Audity Media"
        val cleanTitle = resolvedName.substringBeforeLast('.').ifBlank { resolvedName }
        val ext = resolvedName.substringAfterLast('.', "").lowercase()

        val resolvedMime = (explicitMimeType ?: runCatching {
            context.contentResolver.getType(uri)
        }.getOrNull())?.lowercase().orEmpty()

        val isAudio = when {
            resolvedMime.startsWith("audio/") -> true
            resolvedMime.startsWith("video/") -> false
            ext in AUDIO_EXTENSIONS -> true
            ext in VIDEO_EXTENSIONS -> false
            resolvedMime == "application/ogg" -> true
            else -> !probeHasVideoTrack(context, uri)
        }

        val syntheticId = -((uri.toString().hashCode().toLong()).absoluteValue.coerceAtLeast(1L))
        var durationMs = 0L
        var width = 0
        var height = 0

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        return if (isAudio) {
            OpenedMedia.AudioItem(
                Song(
                    id = syntheticId,
                    title = cleanTitle,
                    artist = "Local File",
                    album = "Opened Media",
                    duration = durationMs,
                    contentUri = uri,
                    fileName = resolvedName,
                    folderPath = "External",
                    dateAdded = System.currentTimeMillis() / 1000L,
                    fileSize = fileSize
                )
            )
        } else {
            OpenedMedia.VideoItem(
                Video(
                    id = syntheticId,
                    uriString = uri.toString(),
                    title = cleanTitle,
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    mimeType = resolvedMime.ifBlank { "video/*" },
                    sizeBytes = fileSize,
                    dateAdded = System.currentTimeMillis() / 1000L,
                    dateModified = System.currentTimeMillis() / 1000L,
                    folderName = "Opened Files",
                    folderPath = "External",
                    thumbnailUri = uri.toString()
                )
            )
        }
    }

    private fun probeHasVideoTrack(context: Context, uri: Uri): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            hasVideo.equals("yes", ignoreCase = true) || hasVideo == "1"
        } catch (_: Exception) {
            // If MediaMetadataRetriever fails (e.g., MKV/AVI/TS/FLV), assume video for unknown containers
            true
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun openInExternalPlayer(context: Context, uri: Uri, mimeType: String?) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType?.takeIf { it.isNotBlank() } ?: "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            val chooser = Intent.createChooser(intent, "Open with External Player").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
