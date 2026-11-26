package com.example.lyrics.provider

import com.example.data.model.Lyrics
import com.example.lyrics.util.TrackIdentifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class MusixmatchLyricsProvider(
    private val apiKeyProvider: () -> String?,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) : LyricsProvider {

    override val name: String = "Musixmatch"

    override suspend fun searchLyrics(query: LyricsQuery): LyricsFetchResult = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider()?.takeIf { it.isNotBlank() }
        if (apiKey == null) {
            // Musixmatch requires an official API key
            return@withContext LyricsFetchResult.Error(
                message = "Musixmatch API key not configured.",
                isNetworkError = false
            )
        }

        try {
            val cleanTitle = TrackIdentifier.cleanTitle(query.title)
            val cleanArtist = TrackIdentifier.cleanArtist(query.artist)

            // Endpoint: matcher.lyrics.get
            val urlBuilder = "https://api.musixmatch.com/ws/1.1/matcher.lyrics.get".toHttpUrlOrNull()
                ?.newBuilder()
                ?.addQueryParameter("apikey", apiKey)
                ?.addQueryParameter("q_track", cleanTitle)
                ?.addQueryParameter("q_artist", cleanArtist)

            if (urlBuilder == null) {
                return@withContext LyricsFetchResult.Error("Malformed URL request")
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .addHeader("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext LyricsFetchResult.Error(
                        message = "HTTP error ${response.code}",
                        isNetworkError = response.code >= 500
                    )
                }

                val bodyString = response.body?.string() ?: return@withContext LyricsFetchResult.NotFound()
                val json = JSONObject(bodyString)
                val messageObj = json.optJSONObject("message") ?: return@withContext LyricsFetchResult.NotFound()
                val header = messageObj.optJSONObject("header")
                val statusCode = header?.optInt("status_code", 404) ?: 404

                if (statusCode == 200) {
                    val body = messageObj.optJSONObject("body")
                    val lyricsObj = body?.optJSONObject("lyrics") ?: return@withContext LyricsFetchResult.NotFound()
                    val lyricsBody = lyricsObj.optString("lyrics_body", "")
                    val lyricsId = lyricsObj.optLong("lyrics_id", 0L).toString()
                    val language = lyricsObj.optString("lyrics_language", "").takeIf { it.isNotBlank() }

                    if (lyricsBody.isBlank()) {
                        return@withContext LyricsFetchResult.NotFound()
                    }

                    val confidence = TrackIdentifier.calculateMatchConfidence(
                        localSong = query.song,
                        candidateTitle = cleanTitle,
                        candidateArtist = cleanArtist,
                        candidateDurationSeconds = query.durationSeconds
                    )

                    val lyrics = Lyrics(
                        trackKey = TrackIdentifier.generateTrackKey(query.song, query.isrc),
                        songId = query.song.id,
                        title = query.song.title,
                        artist = query.song.artist,
                        album = query.song.album,
                        isrc = query.isrc,
                        provider = name,
                        providerTrackId = lyricsId,
                        plainLyrics = lyricsBody,
                        syncedLyrics = null,
                        language = language,
                        isDownloaded = false,
                        downloadedAt = 0L,
                        updatedAt = System.currentTimeMillis()
                    )

                    return@withContext LyricsFetchResult.Success(lyrics, confidence)
                } else if (statusCode == 404) {
                    return@withContext LyricsFetchResult.NotFound()
                } else if (statusCode == 401 || statusCode == 402) {
                    return@withContext LyricsFetchResult.Error(
                        message = "Musixmatch authorization error ($statusCode). Check API plan/credentials."
                    )
                } else {
                    return@withContext LyricsFetchResult.Error(
                        message = "Musixmatch returned status $statusCode"
                    )
                }
            }
        } catch (e: java.io.IOException) {
            return@withContext LyricsFetchResult.Error(
                message = "Network connection failed",
                isNetworkError = true,
                cause = e
            )
        } catch (e: Exception) {
            return@withContext LyricsFetchResult.Error(
                message = e.localizedMessage ?: "Unexpected error",
                cause = e
            )
        }
    }
}
