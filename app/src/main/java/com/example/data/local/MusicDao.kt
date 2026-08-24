package com.example.data.local

import androidx.room.*
import com.example.data.local.entities.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    // Cached Songs
    @Query("SELECT * FROM cached_songs ORDER BY title ASC")
    fun getAllSongsFlow(): Flow<List<SongEntity>>

    @Query("SELECT * FROM cached_songs ORDER BY title ASC")
    suspend fun getAllSongs(): List<SongEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSongs(songs: List<SongEntity>)

    @Query("DELETE FROM cached_songs WHERE id = :songId")
    suspend fun deleteSong(songId: Long)

    @Query("DELETE FROM cached_songs WHERE id IN (:songIds)")
    suspend fun deleteSongs(songIds: List<Long>)

    @Query("DELETE FROM cached_songs")
    suspend fun clearSongs()

    // Favorites
    @Query("SELECT songId FROM favorites")
    fun getAllFavoriteIds(): Flow<List<Long>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE songId = :songId)")
    suspend fun isFavorite(songId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE songId = :songId")
    suspend fun removeFavorite(songId: Long)

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun getAllPlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun deletePlaylistSongs(playlistId: Long)

    // Playlist Songs
    @Query("SELECT songId FROM playlist_songs WHERE playlistId = :playlistId ORDER BY songOrder ASC")
    fun getPlaylistSongIds(playlistId: Long): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSongToPlaylist(playlistSong: PlaylistSongEntity)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)

    @Query("DELETE FROM playlist_songs WHERE songId = :songId")
    suspend fun removeSongFromAllPlaylists(songId: Long)

    // Playback History
    @Query("SELECT songId FROM playback_history")
    fun getAllPlayedSongIds(): Flow<List<Long>>

    @Query("SELECT * FROM playback_history ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun getRecentlyPlayed(limit: Int = 30): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history ORDER BY playCount DESC LIMIT :limit")
    fun getMostPlayed(limit: Int = 30): Flow<List<PlaybackHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateHistory(history: PlaybackHistoryEntity)

    @Query("UPDATE playback_history SET lastPositionMs = :positionMs WHERE songId = :songId")
    suspend fun updatePlaybackPosition(songId: Long, positionMs: Long)

    @Query("SELECT lastPositionMs FROM playback_history WHERE songId = :songId")
    suspend fun getSavedPosition(songId: Long): Long?

    @Query("SELECT * FROM playback_history WHERE songId = :songId")
    suspend fun getHistoryForSong(songId: Long): PlaybackHistoryEntity?
}
