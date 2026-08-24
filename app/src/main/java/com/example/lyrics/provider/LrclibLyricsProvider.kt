package com.example.lyrics.provider

import com.example.data.model.Lyrics
import com.example.lyrics.util.TrackIdentifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class LrclibLyricsProvider(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) : LyricsProvider {

    override val name: String = "LRCLIB"

    override suspend fun searchLyrics(query: LyricsQuery): LyricsFetchResult = withContext(Dispatchers.IO) {
        val cleanTitle = TrackIdentifier.cleanTitle(query.title)
        val cleanArtist = TrackIdentifier.cleanArtist(query.artist)
        val durationSec = if (query.durationSeconds > 0) query.durationSeconds else (query.song.duration / 1000)

        // 1. Try exact match endpoint: /api/get
        val exactResult = tryExactMatch(query, cleanTitle, cleanArtist, durationSec)
        if (exactResult is LyricsFetchResult.Success) {
            return@withContext exactResult
        }

        // 2. If exact match didn't find, try search query endpoint: /api/search
        val searchResult = trySearchMatch(query, cleanTitle, cleanArtist, durationSec)
        if (searchResult != null) {
            return@withContext searchResult
        }

        return@withContext exactResult
    }

    private fun tryExactMatch(
        query: LyricsQuery,
        cleanTitle: String,
        cleanArtist: String,
        durationSec: Long
    ): LyricsFetchResult {
        try {
            val urlBuilder = "https://lrclib.net/api/get".toHttpUrlOrNull()
                ?.newBuilder()
                ?.addQueryParameter("track_name", cleanTitle)
                ?.addQueryParameter("artist_name", cleanArtist)

            if (query.album.isNotBlank() && query.album != "Unknown Album") {
                urlBuilder?.addQueryParameter("album_name", query.album)
            }
            if (durationSec > 0) {
                urlBuilder?.addQueryParameter("duration", durationSec.toString())
            }

            val request = Request.Builder()
                .url(urlBuilder?.build() ?: return LyricsFetchResult.NotFound())
                .addHeader("User-Agent", "Audity/1.0 (Android; licensed-music-player)")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return LyricsFetchResult.NotFound()
                }
                if (!response.isSuccessful) {
                    return LyricsFetchResult.Error(
                        message = "HTTP ${response.code}",
                        isNetworkError = response.code >= 500
                    )
                }

                val bodyStr = response.body?.string() ?: return LyricsFetchResult.NotFound()
                val json = JSONObject(bodyStr)
                return parseLyricsJson(query, json, cleanTitle, cleanArtist, durationSec)
            }
        } catch (e: java.io.IOException) {
            return LyricsFetchResult.Error("Network connection failed", isNetworkError = true, cause = e)
        } catch (e: Exception) {
            return LyricsFetchResult.Error(e.localizedMessage ?: "Parsing error", cause = e)
        }
    }

    private fun trySearchMatch(
        query: LyricsQuery,
        cleanTitle: String,
        cleanArtist: String,
        durationSec: Long
    ): LyricsFetchResult? {
        try {
            val searchQuery = "$cleanArtist $cleanTitle".trim()
            val url = "https://lrclib.net/api/search".toHttpUrlOrNull()
                ?.newBuilder()
                ?.addQueryParameter("q", searchQuery)
                ?.build() ?: return null

            val request = Request.Builder()
                .url(url)
                .addHeader("User-Agent", "Audity/1.0 (Android; licensed-music-player)")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bodyStr = response.body?.string() ?: return null
                val jsonArray = JSONArray(bodyStr)
                if (jsonArray.length() == 0) return null

                var bestMatch: LyricsFetchResult.Success? = null
                var highestConfidence = 0.0

                for (i in 0 until minOf(jsonArray.length(), 5)) {
                    val item = jsonArray.optJSONObject(i) ?: continue
                    val res = parseLyricsJson(query, item, cleanTitle, cleanArtist, durationSec)
                    if (res is LyricsFetchResult.Success) {
                        if (res.confidence > highestConfidence && res.confidence >= 0.55) {
                            highestConfidence = res.confidence
                            bestMatch = res
                        }
                    }
                }

                return bestMatch
            }
        } catch (e: Exception) {
            return null
        }
    }

    private fun parseLyricsJson(
        query: LyricsQuery,
        json: JSONObject,
        cleanTitle: String,
        cleanArtist: String,
        durationSec: Long
    ): LyricsFetchResult {
        val id = json.optLong("id", 0L).toString()
        val trackName = json.optString("trackName", cleanTitle)
        val artistName = json.optString("artistName", cleanArtist)
        val plainLyrics = json.optString("plainLyrics", null)?.takeIf { it.isNotBlank() }
        val syncedLyrics = json.optString("syncedLyrics", null)?.takeIf { it.isNotBlank() }
        val isInstrumental = json.optBoolean("instrumental", false)

        if (isInstrumental) {
            val lyrics = Lyrics(
                trackKey = TrackIdentifier.generateTrackKey(query.song, query.isrc),
                songId = query.song.id,
                title = query.song.title,
                artist = query.song.artist,
                album = query.song.album,
                isrc = query.isrc,
                provider = name,
                providerTrackId = id,
                plainLyrics = "♪ Instrumental ♪",
                syncedLyrics = null,
                isDownloaded = false,
                downloadedAt = 0L,
                updatedAt = System.currentTimeMillis()
            )
            return LyricsFetchResult.Success(lyrics, 1.0)
        }

        if (plainLyrics == null && syncedLyrics == null) {
            return LyricsFetchResult.NotFound()
        }

        val candDuration = json.optDouble("duration", 0.0).toLong()
        val confidence = TrackIdentifier.calculateMatchConfidence(
            localSong = query.song,
            candidateTitle = trackName,
            candidateArtist = artistName,
            candidateDurationSeconds = if (candDuration > 0) candDuration else durationSec
        )

        val lyrics = Lyrics(
            trackKey = TrackIdentifier.generateTrackKey(query.song, query.isrc),
            songId = query.song.id,
            title = query.song.title,
            artist = query.song.artist,
            album = query.song.album,
            isrc = query.isrc,
            provider = name,
            providerTrackId = id,
            plainLyrics = plainLyrics,
            syncedLyrics = syncedLyrics,
            isDownloaded = false,
            downloadedAt = 0L,
            updatedAt = System.currentTimeMillis()
        )

        return LyricsFetchResult.Success(lyrics, confidence)
    }
}
