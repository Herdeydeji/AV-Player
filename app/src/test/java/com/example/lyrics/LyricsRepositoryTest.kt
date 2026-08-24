package com.example.lyrics

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LyricsDao
import com.example.data.local.entities.LyricsEntity
import com.example.data.model.Lyrics
import com.example.data.model.LyricsState
import com.example.data.model.Song
import com.example.lyrics.provider.LyricsFetchResult
import com.example.lyrics.provider.LyricsProvider
import com.example.lyrics.provider.LyricsQuery
import com.example.lyrics.repository.LyricsRepository
import com.example.lyrics.util.TrackIdentifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LyricsRepositoryTest {

    private val sampleSong = Song(
        id = 101L,
        title = "Hotel California",
        artist = "Eagles",
        album = "Hotel California",
        duration = 390000L,
        contentUri = Uri.parse("content://media/external/audio/media/101")
    )

    private class FakeLyricsDao : LyricsDao {
        val storage = mutableMapOf<String, LyricsEntity>()

        override fun getLyricsByTrackKeyFlow(trackKey: String): Flow<LyricsEntity?> =
            flowOf(storage[trackKey])

        override suspend fun getLyricsByTrackKey(trackKey: String): LyricsEntity? =
            storage[trackKey]

        override suspend fun getLyricsBySongId(songId: Long): LyricsEntity? =
            storage.values.firstOrNull { it.songId == songId }

        override suspend fun insertLyrics(entity: LyricsEntity): Long {
            storage[entity.trackKey] = entity
            return entity.id
        }

        override suspend fun updateDownloadStatus(
            trackKey: String,
            isDownloaded: Boolean,
            downloadedAt: Long,
            updatedAt: Long
        ) {
            storage[trackKey]?.let {
                storage[trackKey] = it.copy(
                    isDownloaded = isDownloaded,
                    downloadedAt = downloadedAt,
                    updatedAt = updatedAt
                )
            }
        }

        override suspend fun deleteLyricsByTrackKey(trackKey: String) {
            storage.remove(trackKey)
        }

        override suspend fun deleteLyricsBySongId(songId: Long) {
            storage.entries.removeIf { it.value.songId == songId }
        }

        override fun getAllDownloadedLyrics(): Flow<List<LyricsEntity>> =
            flowOf(storage.values.filter { it.isDownloaded })

        override suspend fun isLyricsDownloaded(trackKey: String): Boolean =
            storage[trackKey]?.isDownloaded == true
    }

    private class FakeLyricsProvider(
        private val mockLyrics: Lyrics? = null
    ) : LyricsProvider {
        override val name: String = "TestProvider"

        override suspend fun searchLyrics(query: LyricsQuery): LyricsFetchResult {
            return if (mockLyrics != null) {
                LyricsFetchResult.Success(mockLyrics, 0.95)
            } else {
                LyricsFetchResult.NotFound()
            }
        }
    }

    @Test
    fun testOfflineDownloadedLyricsPriority() = runBlocking {
        val mockContext = ApplicationProvider.getApplicationContext<Context>()
        val dao = FakeLyricsDao()
        val trackKey = TrackIdentifier.generateTrackKey(sampleSong)

        // Seed downloaded lyrics in DAO
        val entity = LyricsEntity(
            id = 1L,
            trackKey = trackKey,
            songId = sampleSong.id,
            title = sampleSong.title,
            artist = sampleSong.artist,
            album = sampleSong.album,
            isrc = null,
            provider = "TestProvider",
            providerTrackId = "123",
            plainLyrics = "Welcome to the Hotel California",
            syncedLyrics = "[00:05.00] Welcome to the Hotel California",
            language = "en",
            isDownloaded = true,
            downloadedAt = 1000L,
            updatedAt = 1000L
        )
        dao.insertLyrics(entity)

        val repository = LyricsRepository(
            context = mockContext,
            lyricsDao = dao,
            customProviders = listOf(FakeLyricsProvider(null))
        )

        val state = repository.getLyrics(sampleSong, forceRefresh = false)
        assertTrue(state is LyricsState.Downloaded)
        val downloadedState = state as LyricsState.Downloaded
        assertEquals("Welcome to the Hotel California", downloadedState.lyrics.plainLyrics)
        assertTrue(downloadedState.isSynced)
    }

    @Test
    fun testDownloadAndRemoveLyricsFlow() = runBlocking {
        val mockContext = ApplicationProvider.getApplicationContext<Context>()
        val dao = FakeLyricsDao()
        val trackKey = TrackIdentifier.generateTrackKey(sampleSong)

        val lyrics = Lyrics(
            trackKey = trackKey,
            songId = sampleSong.id,
            title = sampleSong.title,
            artist = sampleSong.artist,
            plainLyrics = "Some lyrics",
            syncedLyrics = "[00:01.00] Some lyrics",
            isDownloaded = false
        )

        val repository = LyricsRepository(
            context = mockContext,
            lyricsDao = dao,
            customProviders = emptyList()
        )

        // Download
        val downloadedState = repository.downloadLyrics(lyrics)
        assertTrue(downloadedState is LyricsState.Downloaded)
        assertTrue(dao.isLyricsDownloaded(trackKey))

        // Remove
        val removedState = repository.removeDownloadedLyrics(lyrics)
        assertTrue(removedState is LyricsState.AvailableOnline)
        assertFalse(dao.isLyricsDownloaded(trackKey))
    }
}
