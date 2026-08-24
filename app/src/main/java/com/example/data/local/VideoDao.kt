package com.example.data.local

import androidx.room.*
import com.example.data.local.entities.*
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    // Cached Videos
    @Query("SELECT * FROM cached_videos ORDER BY dateAdded DESC")
    fun getAllVideosFlow(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM cached_videos ORDER BY dateAdded DESC")
    suspend fun getAllVideos(): List<VideoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideos(videos: List<VideoEntity>)

    @Query("DELETE FROM cached_videos WHERE id = :videoId")
    suspend fun deleteVideo(videoId: Long)

    @Query("DELETE FROM cached_videos WHERE id IN (:videoIds)")
    suspend fun deleteVideos(videoIds: List<Long>)

    @Query("DELETE FROM cached_videos")
    suspend fun clearVideos()

    // Resume Progress
    @Query("SELECT * FROM video_resume ORDER BY lastUpdated DESC")
    fun getAllVideoResumeProgress(): Flow<List<VideoResumeEntity>>

    @Query("SELECT * FROM video_resume WHERE videoId = :videoId")
    suspend fun getVideoResume(videoId: Long): VideoResumeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveVideoResume(resume: VideoResumeEntity)

    @Query("DELETE FROM video_resume WHERE videoId = :videoId")
    suspend fun deleteVideoResume(videoId: Long)

    // History
    @Query("SELECT videoId FROM video_history")
    fun getAllPlayedVideoIds(): Flow<List<Long>>

    @Query("SELECT * FROM video_history ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun getRecentlyPlayedVideos(limit: Int = 30): Flow<List<VideoHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun recordVideoPlayed(history: VideoHistoryEntity)

    @Query("SELECT * FROM video_history WHERE videoId = :videoId")
    suspend fun getVideoHistory(videoId: Long): VideoHistoryEntity?

    @Query("DELETE FROM video_history")
    suspend fun clearVideoHistory()

    // Favorites
    @Query("SELECT videoId FROM video_favorites")
    fun getAllFavoriteVideoIds(): Flow<List<Long>>

    @Query("SELECT EXISTS(SELECT 1 FROM video_favorites WHERE videoId = :videoId)")
    suspend fun isVideoFavorite(videoId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addVideoFavorite(favorite: VideoFavoriteEntity)

    @Query("DELETE FROM video_favorites WHERE videoId = :videoId")
    suspend fun removeVideoFavorite(videoId: Long)

    // Playlists
    @Query("SELECT * FROM video_playlists ORDER BY createdAt DESC")
    fun getAllVideoPlaylists(): Flow<List<VideoPlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideoPlaylist(playlist: VideoPlaylistEntity): Long

    @Query("UPDATE video_playlists SET name = :name WHERE id = :playlistId")
    suspend fun renameVideoPlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM video_playlists WHERE id = :playlistId")
    suspend fun deleteVideoPlaylist(playlistId: Long)

    @Query("DELETE FROM video_playlist_videos WHERE playlistId = :playlistId")
    suspend fun deleteVideoPlaylistVideos(playlistId: Long)

    @Query("SELECT videoId FROM video_playlist_videos WHERE playlistId = :playlistId ORDER BY videoOrder ASC")
    fun getVideoPlaylistVideoIds(playlistId: Long): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addVideoToPlaylist(videoPlaylistVideo: VideoPlaylistVideoEntity)

    @Query("DELETE FROM video_playlist_videos WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun removeVideoFromPlaylist(playlistId: Long, videoId: Long)

    @Query("DELETE FROM video_playlist_videos WHERE videoId = :videoId")
    suspend fun removeVideoFromAllPlaylists(videoId: Long)
}
