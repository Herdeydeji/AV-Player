package com.example.data.local

import androidx.room.*
import com.example.data.local.entities.LyricsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LyricsDao {

    @Query("SELECT * FROM saved_lyrics WHERE trackKey = :trackKey LIMIT 1")
    fun getLyricsByTrackKeyFlow(trackKey: String): Flow<LyricsEntity?>

    @Query("SELECT * FROM saved_lyrics WHERE trackKey = :trackKey LIMIT 1")
    suspend fun getLyricsByTrackKey(trackKey: String): LyricsEntity?

    @Query("SELECT * FROM saved_lyrics WHERE songId = :songId LIMIT 1")
    suspend fun getLyricsBySongId(songId: Long): LyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLyrics(entity: LyricsEntity): Long

    @Query("UPDATE saved_lyrics SET isDownloaded = :isDownloaded, downloadedAt = :downloadedAt, updatedAt = :updatedAt WHERE trackKey = :trackKey")
    suspend fun updateDownloadStatus(trackKey: String, isDownloaded: Boolean, downloadedAt: Long, updatedAt: Long)

    @Query("DELETE FROM saved_lyrics WHERE trackKey = :trackKey")
    suspend fun deleteLyricsByTrackKey(trackKey: String)

    @Query("DELETE FROM saved_lyrics WHERE songId = :songId")
    suspend fun deleteLyricsBySongId(songId: Long)

    @Query("SELECT * FROM saved_lyrics WHERE isDownloaded = 1 ORDER BY updatedAt DESC")
    fun getAllDownloadedLyrics(): Flow<List<LyricsEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_lyrics WHERE trackKey = :trackKey AND isDownloaded = 1)")
    suspend fun isLyricsDownloaded(trackKey: String): Boolean
}
