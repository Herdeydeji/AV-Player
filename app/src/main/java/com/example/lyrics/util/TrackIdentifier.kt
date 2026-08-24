package com.example.lyrics.util

import com.example.data.model.Song
import java.util.Locale
import kotlin.math.max

object TrackIdentifier {

    private val FEAT_REGEX = Regex("(?i)\\s*(?:\\(|\\/|\\[|-)?\\s*(?:feat\\.?|featuring|ft\\.?)\\s+([^)\\]\\/]+)[)\\]]?", RegexOption.IGNORE_CASE)
    private val DECORATION_REGEX = Regex("(?i)\\s*[\\[\\(](?:official|audio|video|lyrics|hd|4k|remastered|remaster|explicit|clean|live|deluxe|version)[^\\]\\)]*[\\]\\)]", RegexOption.IGNORE_CASE)
    private val EXTENSION_REGEX = Regex("(?i)\\.(?:mp3|flac|m4a|wav|ogg|aac|opus|wma|alac|aiff)$")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    /**
     * Cleans and normalizes song title for robust matching.
     */
    fun cleanTitle(rawTitle: String): String {
        var title = rawTitle.replace(EXTENSION_REGEX, "")
        title = title.replace(DECORATION_REGEX, "")
        title = title.replace(FEAT_REGEX, "")
        title = title.replace(MULTI_SPACE_REGEX, " ").trim()
        return if (title.isBlank()) rawTitle.trim() else title
    }

    /**
     * Cleans and extracts the primary artist name.
     */
    fun cleanArtist(rawArtist: String): String {
        var artist = rawArtist.replace(FEAT_REGEX, "")
        // If multiple artists separated by commas or '&' or '/', extract primary
        val primary = artist.split(Regex("[,&\\/]|\\b(?:feat\\.?|ft\\.?)\\b", RegexOption.IGNORE_CASE)).firstOrNull() ?: artist
        val cleaned = primary.replace(MULTI_SPACE_REGEX, " ").trim()
        return if (cleaned.isBlank() || cleaned.equals("<unknown>", ignoreCase = true)) "Unknown Artist" else cleaned
    }

    /**
     * Generates a stable normalized trackKey for local persistence and lookup.
     */
    fun generateTrackKey(song: Song, isrc: String? = null): String {
        if (!isrc.isNullOrBlank()) {
            return "isrc:${isrc.trim().uppercase(Locale.ROOT)}"
        }
        val cleanT = cleanTitle(song.title).lowercase(Locale.ROOT)
        val cleanA = cleanArtist(song.artist).lowercase(Locale.ROOT)
        return "track:${cleanA}_${cleanT}"
    }

    /**
     * Calculates match confidence between local song and returned metadata.
     * Returns a score between 0.0 (no match) and 1.0 (perfect match).
     */
    fun calculateMatchConfidence(
        localSong: Song,
        candidateTitle: String,
        candidateArtist: String,
        candidateDurationSeconds: Long? = null
    ): Double {
        val cleanLocalT = cleanTitle(localSong.title).lowercase(Locale.ROOT)
        val cleanLocalA = cleanArtist(localSong.artist).lowercase(Locale.ROOT)
        val cleanCandT = cleanTitle(candidateTitle).lowercase(Locale.ROOT)
        val cleanCandA = cleanArtist(candidateArtist).lowercase(Locale.ROOT)

        val titleSim = calculateStringSimilarity(cleanLocalT, cleanCandT)
        val artistSim = calculateStringSimilarity(cleanLocalA, cleanCandA)

        var score = (titleSim * 0.6) + (artistSim * 0.4)

        // Duration penalty / bonus if candidate duration is provided
        if (candidateDurationSeconds != null && candidateDurationSeconds > 0 && localSong.duration > 0) {
            val localDurationSec = localSong.duration / 1000
            val diff = Math.abs(localDurationSec - candidateDurationSeconds)
            if (diff <= 5) {
                score = (score + 0.1).coerceAtMost(1.0)
            } else if (diff > 30) {
                score = (score - 0.2).coerceAtLeast(0.0)
            }
        }

        return score
    }

    /**
     * Levenshtein-based similarity calculation returning 0.0 to 1.0.
     */
    fun calculateStringSimilarity(s1: String, s2: String): Double {
        val str1 = s1.trim()
        val str2 = s2.trim()
        if (str1 == str2) return 1.0
        if (str1.isEmpty() || str2.isEmpty()) return 0.0

        if (str1.contains(str2) || str2.contains(str1)) {
            val lenRatio = Math.min(str1.length, str2.length).toDouble() / Math.max(str1.length, str2.length)
            return (0.7 + (0.3 * lenRatio)).coerceIn(0.0, 1.0)
        }

        val distance = levenshteinDistance(str1, str2)
        val maxLen = max(str1.length, str2.length)
        return (1.0 - (distance.toDouble() / maxLen)).coerceIn(0.0, 1.0)
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j

        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[s1.length][s2.length]
    }
}
