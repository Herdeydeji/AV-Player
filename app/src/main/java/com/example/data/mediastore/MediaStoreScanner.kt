package com.example.data.mediastore

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.data.local.entities.SongEntity
import com.example.media.AudityMediaEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaStoreScanner(private val context: Context) {

    suspend fun scanAudioFiles(): List<SongEntity> = withContext(Dispatchers.IO) {
        val songEntities = mutableListOf<SongEntity>()
        val seenIds = HashSet<Long>()
        val seenPaths = HashSet<String>()

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
            }
        }.toTypedArray()

        // Include music plus long-form / transferred non-music audio while filtering out tiny system alerts
        val selection = "(${MediaStore.Audio.Media.IS_MUSIC} != 0 OR (${MediaStore.Audio.Media.DURATION} >= 3000 AND ${MediaStore.Audio.Media.IS_RINGTONE} == 0 AND ${MediaStore.Audio.Media.IS_NOTIFICATION} == 0 AND ${MediaStore.Audio.Media.IS_ALARM} == 0))"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val trackColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val dateModifiedColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dataColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val mimeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val albumArtistColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val filePath = if (dataColumn >= 0) cursor.getString(dataColumn) ?: "" else ""
                    val fileName = if (filePath.isNotEmpty()) File(filePath).name else ""
                    if (fileName.startsWith(".trashed-")) continue

                    val fileSize = cursor.getLong(sizeColumn)
                    if (fileSize <= 0L) continue

                    val title = cursor.getString(titleColumn)?.takeIf { it.isNotBlank() }
                        ?: fileName.substringBeforeLast('.').ifBlank { "Track $id" }
                    val artist = cursor.getString(artistColumn).let {
                        if (it == null || it == "<unknown>") "Unknown Artist" else it
                    }
                    val album = cursor.getString(albumColumn).let {
                        if (it == null || it == "<unknown>") "Unknown Album" else it
                    }
                    val albumArtist = if (albumArtistColumn >= 0) {
                        cursor.getString(albumArtistColumn) ?: artist
                    } else artist
                    val duration = cursor.getLong(durationColumn)
                    val albumId = cursor.getLong(albumIdColumn)
                    val track = cursor.getInt(trackColumn)
                    val year = cursor.getInt(yearColumn)
                    val dateAdded = cursor.getLong(dateAddedColumn)
                    val dateModified = if (dateModifiedColumn >= 0) cursor.getLong(dateModifiedColumn) else dateAdded
                    val mimeType = if (mimeColumn >= 0) cursor.getString(mimeColumn) ?: "audio/*" else "audio/*"

                    val contentUri: Uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    val artworkUri = if (albumId > 0) {
                        ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId
                        )
                    } else null

                    val folderPath = if (filePath.isNotEmpty()) {
                        File(filePath).parent ?: "Root"
                    } else "Unknown Folder"

                    val resolvedFileName = fileName.ifEmpty { "$title.mp3" }

                    seenIds.add(id)
                    if (filePath.isNotEmpty()) seenPaths.add(filePath)

                    songEntities.add(
                        SongEntity(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            albumArtist = albumArtist,
                            duration = duration,
                            contentUriString = contentUri.toString(),
                            artworkUriString = artworkUri?.toString(),
                            trackNumber = track,
                            year = year,
                            fileName = resolvedFileName,
                            folderPath = folderPath,
                            dateAdded = dateAdded,
                            dateModified = dateModified,
                            fileSize = fileSize,
                            mimeType = mimeType
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Secondary pass: MediaStore.Files for less-common containers (.opus, .flac, .alac, .ape, .wma, .dsf, etc.)
        scanUnindexedAudioInFiles(songEntities, seenIds, seenPaths)

        songEntities
    }

    private fun scanUnindexedAudioInFiles(
        target: MutableList<SongEntity>,
        seenIds: HashSet<Long>,
        seenPaths: HashSet<String>
    ) {
        val filesUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }

        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.TITLE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.DATA
        )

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

                    val isAudioFile = ext in AudityMediaEngine.AUDIO_EXTENSIONS ||
                        (mime.startsWith("audio/") && ext !in AudityMediaEngine.VIDEO_EXTENSIONS)
                    if (!isAudioFile) continue

                    val fileSize = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    if (fileSize <= 0L) continue

                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) else null
                    val cleanTitle = displayName.substringBeforeLast('.').ifBlank {
                        rawTitle ?: "Audio $id"
                    }
                    val dateAdded = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                    val dateModified = if (modCol >= 0) cursor.getLong(modCol) else dateAdded
                    val folderPath = if (filePath.isNotEmpty()) {
                        File(filePath).parent ?: "Files"
                    } else "Files"

                    val contentUri = ContentUris.withAppendedId(filesUri, id)

                    seenIds.add(id)
                    if (filePath.isNotEmpty()) seenPaths.add(filePath)

                    target.add(
                        SongEntity(
                            id = id,
                            title = cleanTitle,
                            artist = "Unknown Artist",
                            album = File(folderPath).name.ifBlank { "Local Files" },
                            albumArtist = "Unknown Artist",
                            duration = 0L,
                            contentUriString = contentUri.toString(),
                            artworkUriString = null,
                            trackNumber = 0,
                            year = 0,
                            fileName = displayName,
                            folderPath = folderPath,
                            dateAdded = dateAdded,
                            dateModified = dateModified,
                            fileSize = fileSize,
                            mimeType = mime.ifBlank { "audio/*" }
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
