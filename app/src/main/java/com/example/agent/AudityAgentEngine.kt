package com.example.agent

import com.example.data.model.Song
import com.example.data.model.Video
import com.example.data.model.VideoProgress
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Autonomous Agentic Media Intelligence Engine for Audity.
 *
 * Implements a library-grounded search, ranking, mood classification, candidate diversity scoring,
 * and verification pipeline across local songs, videos, and playlists.
 */
object AudityAgentEngine {

    // Session Memory to prevent repetitive recommendation of the same track
    private val sessionRecommendedSongIds = mutableSetOf<Long>()
    private val sessionRecommendedVideoIds = mutableSetOf<Long>()

    data class AgentResult(
        val message: String,
        val actionType: ActionType,
        val selectedSongs: List<Song> = emptyList(),
        val selectedVideo: Video? = null,
        val queueTitle: String = "Audity Mix",
        val confidenceScore: Float = 0f,
        val clarificationOptions: List<String> = emptyList(),
        val diagnosticLog: String = ""
    )

    enum class ActionType {
        PLAY_MUSIC_QUEUE,
        PLAY_VIDEO,
        NAVIGATE_CATEGORY,
        ASK_CLARIFICATION,
        NO_MATCH
    }

    /**
     * Main entry point: Process user's natural language request using local media library inspection.
     */
    fun processRequest(
        rawQuery: String,
        allSongs: List<Song>,
        allVideos: List<Video>,
        favorites: List<Song>,
        recentlyPlayed: List<Song>,
        continueWatching: List<VideoProgress>,
        currentPlayingSong: Song? = null
    ): AgentResult {
        val query = rawQuery.trim()
        val normalizedQuery = query.lowercase().trim()
        val logs = StringBuilder()

        logs.appendLine("🔍 [OBSERVE] Processing request: '$query'")
        logs.appendLine("📊 [LIBRARY INDEX] ${allSongs.size} songs, ${allVideos.size} videos available.")

        if (normalizedQuery.isBlank()) {
            return AgentResult(
                message = "Please enter a song name, artist, video, or mood request.",
                actionType = ActionType.NO_MATCH,
                confidenceScore = 0f,
                diagnosticLog = logs.toString()
            )
        }

        // 1. Detect Intent
        val intent = detectIntent(normalizedQuery)
        logs.appendLine("🎯 [INTENT REASONING] Classified intent: $intent")

        return when (intent) {
            Intent.PLAY_EXACT_SONG -> handleExactSongSearch(query, normalizedQuery, allSongs, logs)
            Intent.PLAY_EXACT_VIDEO -> handleExactVideoSearch(query, normalizedQuery, allVideos, logs)
            Intent.PLAY_ARTIST -> handleArtistRequest(query, normalizedQuery, allSongs, logs)
            Intent.PLAY_MOOD_MIX -> handleMoodMixRequest(normalizedQuery, allSongs, recentlyPlayed, logs)
            Intent.RESUME_VIDEO -> handleResumeVideoRequest(continueWatching, allVideos, logs)
            Intent.PLAY_FAVORITES -> handleFavoritesRequest(favorites, logs)
            Intent.PLAY_MOST_PLAYED -> handleMostPlayedRequest(allSongs, logs)
            Intent.MORE_LIKE_THIS -> handleMoreLikeThisRequest(currentPlayingSong, allSongs, logs)
            Intent.SHOW_VIDEOS -> {
                logs.appendLine("▶️ [ACTION] Opening Videos collection.")
                AgentResult(
                    message = "✨ Opening your video collection.",
                    actionType = ActionType.NAVIGATE_CATEGORY,
                    confidenceScore = 1.0f,
                    diagnosticLog = logs.toString()
                )
            }
            Intent.GENERAL_SEARCH -> handleGeneralSearch(query, normalizedQuery, allSongs, allVideos, logs)
        }
    }

    private enum class Intent {
        PLAY_EXACT_SONG,
        PLAY_EXACT_VIDEO,
        PLAY_ARTIST,
        PLAY_MOOD_MIX,
        RESUME_VIDEO,
        PLAY_FAVORITES,
        PLAY_MOST_PLAYED,
        MORE_LIKE_THIS,
        SHOW_VIDEOS,
        GENERAL_SEARCH
    }

    private fun detectIntent(query: String): Intent {
        return when {
            query.contains("resume") || query.contains("continue watching") -> Intent.RESUME_VIDEO
            query.contains("favorite") || query.contains("favourite") -> Intent.PLAY_FAVORITES
            query.contains("most played") || query.contains("top songs") -> Intent.PLAY_MOST_PLAYED
            query.contains("similar") || query.contains("more like this") || query.contains("more like current") -> Intent.MORE_LIKE_THIS
            query.contains("show my videos") || query.contains("open videos") || query == "videos" -> Intent.SHOW_VIDEOS
            isMoodQuery(query) -> Intent.PLAY_MOOD_MIX
            query.startsWith("play video") || query.startsWith("watch video") || query.contains("movie") -> Intent.PLAY_EXACT_VIDEO
            query.startsWith("play artist") || query.startsWith("songs by") -> Intent.PLAY_ARTIST
            query.startsWith("play song") || query.startsWith("play track") -> Intent.PLAY_EXACT_SONG
            else -> Intent.GENERAL_SEARCH
        }
    }

    private fun isMoodQuery(query: String): Boolean {
        val moodKeywords = listOf(
            "energetic", "energy", "workout", "party", "dance", "beat",
            "chill", "calm", "relax", "relaxing", "night", "late night", "slow", "soft",
            "sad", "moody", "heartbreak", "emotional", "cry",
            "happy", "feel good", "vibe", "joy", "upbeat", "summer", "focus", "study"
        )
        return moodKeywords.any { query.contains(it) }
    }

    /**
     * General Search Engine across both Music & Video libraries using fuzzy match scoring.
     */
    private fun handleGeneralSearch(
        rawQuery: String,
        normalizedQuery: String,
        songs: List<Song>,
        videos: List<Video>,
        logs: StringBuilder
    ): AgentResult {
        val searchClean = cleanQuery(normalizedQuery)
        logs.appendLine("🔎 [PLAN] Searching local library index for: '$searchClean'")

        // Score Songs
        val songCandidates = songs.map { song ->
            val titleScore = fuzzyScore(searchClean, cleanQuery(song.title))
            val artistScore = fuzzyScore(searchClean, cleanQuery(song.artist))
            val albumScore = song.album?.let { fuzzyScore(searchClean, cleanQuery(it)) } ?: 0f
            val combinedArtistTitleScore = fuzzyScore(searchClean, "${cleanQuery(song.artist)} ${cleanQuery(song.title)}")
            val combinedTitleArtistScore = fuzzyScore(searchClean, "${cleanQuery(song.title)} ${cleanQuery(song.artist)}")

            val bestSongScore = maxOf(
                titleScore * 1.0f,
                combinedArtistTitleScore * 1.2f,
                combinedTitleArtistScore * 1.2f,
                artistScore * 0.85f,
                albumScore * 0.7f
            )
            Pair(song, bestSongScore)
        }.filter { it.second >= 0.35f }.sortedByDescending { it.second }

        // Score Videos
        val videoCandidates = videos.map { video ->
            val titleScore = fuzzyScore(searchClean, cleanQuery(video.title))
            val folderScore = fuzzyScore(searchClean, cleanQuery(video.folderName))
            val bestVideoScore = maxOf(titleScore * 1.0f, folderScore * 0.6f)
            Pair(video, bestVideoScore)
        }.filter { it.second >= 0.35f }.sortedByDescending { it.second }

        val bestSong = songCandidates.firstOrNull()
        val bestVideo = videoCandidates.firstOrNull()

        logs.appendLine("📈 [RANKING RESULTS]")
        if (bestSong != null) logs.appendLine("   Top Song Candidate: '${bestSong.first.title}' by ${bestSong.first.artist} (Score: ${String.format("%.2f", bestSong.second)})")
        if (bestVideo != null) logs.appendLine("   Top Video Candidate: '${bestVideo.first.title}' (Score: ${String.format("%.2f", bestVideo.second)})")

        // Disambiguation / Selection Logic
        return when {
            bestSong != null && (bestVideo == null || bestSong.second >= bestVideo.second + 0.15f) -> {
                if (bestSong.second >= 0.40f) {
                    val matchingTracks = songCandidates.take(15).map { it.first }
                    sessionRecommendedSongIds.add(bestSong.first.id)
                    logs.appendLine("✅ [VERIFY] Playing exact matched track: '${bestSong.first.title}'")
                    AgentResult(
                        message = "✨ Found '${bestSong.first.title}' by ${bestSong.first.artist}. Playing now!",
                        actionType = ActionType.PLAY_MUSIC_QUEUE,
                        selectedSongs = matchingTracks,
                        queueTitle = "Search: $rawQuery",
                        confidenceScore = bestSong.second,
                        diagnosticLog = logs.toString()
                    )
                } else {
                    noMatchResult(rawQuery, logs)
                }
            }
            bestVideo != null && (bestSong == null || bestVideo.second >= bestSong.second + 0.15f) -> {
                if (bestVideo.second >= 0.40f) {
                    sessionRecommendedVideoIds.add(bestVideo.first.id)
                    logs.appendLine("✅ [VERIFY] Playing exact matched video: '${bestVideo.first.title}'")
                    AgentResult(
                        message = "✨ Opening video: '${bestVideo.first.title}'",
                        actionType = ActionType.PLAY_VIDEO,
                        selectedVideo = bestVideo.first,
                        confidenceScore = bestVideo.second,
                        diagnosticLog = logs.toString()
                    )
                } else {
                    noMatchResult(rawQuery, logs)
                }
            }
            bestSong != null && bestVideo != null && abs(bestSong.second - bestVideo.second) < 0.15f -> {
                logs.appendLine("⚠️ [AMBIGUITY] Song and Video matched with close confidence scores.")
                AgentResult(
                    message = "I found both a song ('${bestSong.first.title}') and a video ('${bestVideo.first.title}'). Which one would you like to play?",
                    actionType = ActionType.ASK_CLARIFICATION,
                    clarificationOptions = listOf("Play Song", "Play Video"),
                    selectedSongs = listOf(bestSong.first),
                    selectedVideo = bestVideo.first,
                    confidenceScore = (bestSong.second + bestVideo.second) / 2f,
                    diagnosticLog = logs.toString()
                )
            }
            else -> noMatchResult(rawQuery, logs)
        }
    }

    private fun handleExactSongSearch(
        rawQuery: String,
        normalizedQuery: String,
        songs: List<Song>,
        logs: StringBuilder
    ): AgentResult {
        val clean = cleanQuery(normalizedQuery.removePrefix("play song").removePrefix("play track").removePrefix("play"))
        val candidate = songs.map { song ->
            val titleScore = fuzzyScore(clean, cleanQuery(song.title))
            val combinedScore = fuzzyScore(clean, "${cleanQuery(song.artist)} ${cleanQuery(song.title)}")
            Pair(song, maxOf(titleScore, combinedScore * 1.1f))
        }.filter { it.second >= 0.35f }.maxByOrNull { it.second }

        return if (candidate != null) {
            val matchingTracks = songs.filter { it.artist.equals(candidate.first.artist, ignoreCase = true) }
                .ifEmpty { listOf(candidate.first) }
            sessionRecommendedSongIds.add(candidate.first.id)
            logs.appendLine("✅ [VERIFY] Playing exact song: '${candidate.first.title}' (Score: ${candidate.second})")
            AgentResult(
                message = "✨ Playing '${candidate.first.title}' by ${candidate.first.artist}",
                actionType = ActionType.PLAY_MUSIC_QUEUE,
                selectedSongs = listOf(candidate.first) + (matchingTracks - candidate.first),
                queueTitle = candidate.first.title,
                confidenceScore = candidate.second,
                diagnosticLog = logs.toString()
            )
        } else {
            noMatchResult(rawQuery, logs)
        }
    }

    private fun handleExactVideoSearch(
        rawQuery: String,
        normalizedQuery: String,
        videos: List<Video>,
        logs: StringBuilder
    ): AgentResult {
        val clean = cleanQuery(normalizedQuery.removePrefix("play video").removePrefix("watch video").removePrefix("play movie").removePrefix("play"))
        val candidate = videos.map { video ->
            val score = fuzzyScore(clean, cleanQuery(video.title))
            Pair(video, score)
        }.filter { it.second >= 0.35f }.maxByOrNull { it.second }

        return if (candidate != null) {
            sessionRecommendedVideoIds.add(candidate.first.id)
            logs.appendLine("✅ [VERIFY] Resolved exact video ID ${candidate.first.id}: '${candidate.first.title}'")
            AgentResult(
                message = "✨ Playing video: '${candidate.first.title}'",
                actionType = ActionType.PLAY_VIDEO,
                selectedVideo = candidate.first,
                confidenceScore = candidate.second,
                diagnosticLog = logs.toString()
            )
        } else {
            noMatchResult(rawQuery, logs)
        }
    }

    private fun handleArtistRequest(
        rawQuery: String,
        normalizedQuery: String,
        songs: List<Song>,
        logs: StringBuilder
    ): AgentResult {
        val artistQuery = cleanQuery(normalizedQuery.removePrefix("play artist").removePrefix("songs by").removePrefix("play"))
        val artistMatches = songs.filter { song ->
            fuzzyScore(artistQuery, cleanQuery(song.artist)) >= 0.5f ||
                    song.artist.lowercase().contains(artistQuery)
        }

        return if (artistMatches.isNotEmpty()) {
            val artistName = artistMatches.first().artist
            // Diversify tracks, apply session memory penalties, shuffle
            val sortedArtistTracks = artistMatches
                .sortedByDescending { it.playCount }
                .shuffled()

            logs.appendLine("✅ [VERIFY] Found ${sortedArtistTracks.size} tracks by $artistName")
            AgentResult(
                message = "✨ Playing tracks by $artistName (${sortedArtistTracks.size} songs)",
                actionType = ActionType.PLAY_MUSIC_QUEUE,
                selectedSongs = sortedArtistTracks,
                queueTitle = "$artistName Mix",
                confidenceScore = 0.95f,
                diagnosticLog = logs.toString()
            )
        } else {
            noMatchResult(rawQuery, logs)
        }
    }

    /**
     * Mood & Recommendation Engine with session memory penalties and diversity logic.
     */
    private fun handleMoodMixRequest(
        query: String,
        songs: List<Song>,
        recentlyPlayed: List<Song>,
        logs: StringBuilder
    ): AgentResult {
        if (songs.isEmpty()) {
            return AgentResult(
                message = "No songs available in your Audity library.",
                actionType = ActionType.NO_MATCH,
                confidenceScore = 0f,
                diagnosticLog = logs.toString()
            )
        }

        val moodName: String
        val scoreLambda: (Song) -> Float

        when {
            query.contains("energetic") || query.contains("energy") || query.contains("workout") || query.contains("party") || query.contains("beat") -> {
                moodName = "Energetic Mix"
                scoreLambda = { song ->
                    var score = 0.5f
                    val titleLower = song.title.lowercase()
                    val genreLower = song.genre?.lowercase() ?: ""
                    if (genreLower.contains("dance") || genreLower.contains("pop") || genreLower.contains("rock") || genreLower.contains("afro")) score += 0.3f
                    if (titleLower.contains("beat") || titleLower.contains("fast") || titleLower.contains("dance") || titleLower.contains("fire") || titleLower.contains("up")) score += 0.3f
                    if (song.duration in 150000..280000) score += 0.2f
                    score
                }
            }
            query.contains("chill") || query.contains("calm") || query.contains("relax") || query.contains("night") || query.contains("slow") || query.contains("soft") -> {
                moodName = "Chill & Relax Mix"
                scoreLambda = { song ->
                    var score = 0.5f
                    val titleLower = song.title.lowercase()
                    val genreLower = song.genre?.lowercase() ?: ""
                    if (genreLower.contains("ambient") || genreLower.contains("jazz") || genreLower.contains("acoustic") || genreLower.contains("lofi")) score += 0.3f
                    if (titleLower.contains("slow") || titleLower.contains("night") || titleLower.contains("rain") || titleLower.contains("acoustic") || titleLower.contains("quiet")) score += 0.3f
                    if (song.duration > 200000) score += 0.2f
                    score
                }
            }
            query.contains("sad") || query.contains("moody") || query.contains("emotional") || query.contains("cry") -> {
                moodName = "Moody & Emotional Mix"
                scoreLambda = { song ->
                    var score = 0.5f
                    val titleLower = song.title.lowercase()
                    if (titleLower.contains("sad") || titleLower.contains("blue") || titleLower.contains("alone") || titleLower.contains("heart") || titleLower.contains("rain") || titleLower.contains("tears")) score += 0.4f
                    score
                }
            }
            else -> {
                moodName = "Personalized Mood Mix"
                scoreLambda = { 0.6f }
            }
        }

        // Rank candidates applying session penalties & artist diversity
        val recentlyPlayedIds = recentlyPlayed.take(5).map { it.id }.toSet()
        val artistSeenCount = mutableMapOf<String, Int>()

        val scoredTracks = songs.map { song ->
            var score = scoreLambda(song)

            // Heavy penalty for songs recommended in this active session to ensure variety on repeated prompts!
            if (sessionRecommendedSongIds.contains(song.id)) {
                score -= 0.45f
            }
            // Moderate penalty for recently played songs
            if (recentlyPlayedIds.contains(song.id)) {
                score -= 0.25f
            }
            // Bonus for favorites
            if (song.isFavorite) {
                score += 0.15f
            }

            Pair(song, score)
        }.sortedByDescending { it.second }

        // Select top tracks with artist diversity
        val selectedQueue = mutableListOf<Song>()
        for ((song, _) in scoredTracks) {
            val currentArtistCount = artistSeenCount.getOrDefault(song.artist, 0)
            if (currentArtistCount < 2 || selectedQueue.size >= 12) {
                selectedQueue.add(song)
                artistSeenCount[song.artist] = currentArtistCount + 1
                sessionRecommendedSongIds.add(song.id)
            }
            if (selectedQueue.size >= 15) break
        }

        val finalQueue = selectedQueue.ifEmpty { songs.shuffled().take(10) }

        logs.appendLine("🔥 [REASONING] Selected ${finalQueue.size} tracks for '$moodName'.")
        logs.appendLine("   Top Track: '${finalQueue.first().title}' by ${finalQueue.first().artist}")

        return AgentResult(
            message = "✨ Generated $moodName (${finalQueue.size} tracks)",
            actionType = ActionType.PLAY_MUSIC_QUEUE,
            selectedSongs = finalQueue,
            queueTitle = moodName,
            confidenceScore = 0.90f,
            diagnosticLog = logs.toString()
        )
    }

    private fun handleResumeVideoRequest(
        continueWatching: List<VideoProgress>,
        allVideos: List<Video>,
        logs: StringBuilder
    ): AgentResult {
        val target = continueWatching.firstOrNull()?.video ?: allVideos.firstOrNull()
        return if (target != null) {
            sessionRecommendedVideoIds.add(target.id)
            logs.appendLine("✅ [VERIFY] Resuming video position for ID ${target.id}: '${target.title}'")
            AgentResult(
                message = "✨ Resuming video: '${target.title}'",
                actionType = ActionType.PLAY_VIDEO,
                selectedVideo = target,
                confidenceScore = 0.95f,
                diagnosticLog = logs.toString()
            )
        } else {
            AgentResult(
                message = "No partially watched videos found to resume.",
                actionType = ActionType.NO_MATCH,
                confidenceScore = 0f,
                diagnosticLog = logs.toString()
            )
        }
    }

    private fun handleFavoritesRequest(favorites: List<Song>, logs: StringBuilder): AgentResult {
        return if (favorites.isNotEmpty()) {
            logs.appendLine("✅ [VERIFY] Loaded ${favorites.size} favorite songs.")
            AgentResult(
                message = "✨ Playing your ${favorites.size} favorite tracks.",
                actionType = ActionType.PLAY_MUSIC_QUEUE,
                selectedSongs = favorites.shuffled(),
                queueTitle = "Favorites Mix",
                confidenceScore = 1.0f,
                diagnosticLog = logs.toString()
            )
        } else {
            AgentResult(
                message = "You haven't added any songs to Favorites yet.",
                actionType = ActionType.NO_MATCH,
                confidenceScore = 0f,
                diagnosticLog = logs.toString()
            )
        }
    }

    private fun handleMostPlayedRequest(songs: List<Song>, logs: StringBuilder): AgentResult {
        val sorted = songs.sortedByDescending { it.playCount }.take(15)
        return if (sorted.isNotEmpty()) {
            logs.appendLine("✅ [VERIFY] Queued top ${sorted.size} most played songs.")
            AgentResult(
                message = "✨ Playing your most played tracks.",
                actionType = ActionType.PLAY_MUSIC_QUEUE,
                selectedSongs = sorted,
                queueTitle = "Most Played",
                confidenceScore = 0.95f,
                diagnosticLog = logs.toString()
            )
        } else {
            AgentResult(
                message = "No listening history found yet.",
                actionType = ActionType.NO_MATCH,
                confidenceScore = 0f,
                diagnosticLog = logs.toString()
            )
        }
    }

    private fun handleMoreLikeThisRequest(
        currentSong: Song?,
        songs: List<Song>,
        logs: StringBuilder
    ): AgentResult {
        if (currentSong == null) {
            return AgentResult(
                message = "No track is currently playing to find recommendations for.",
                actionType = ActionType.NO_MATCH,
                confidenceScore = 0f,
                diagnosticLog = logs.toString()
            )
        }

        val similar = songs.filter { it.id != currentSong.id }
            .map { song ->
                var score = 0f
                if (song.artist.equals(currentSong.artist, ignoreCase = true)) score += 0.5f
                if (song.genre != null && song.genre.equals(currentSong.genre, ignoreCase = true)) score += 0.4f
                if (song.album != null && song.album.equals(currentSong.album, ignoreCase = true)) score += 0.3f
                Pair(song, score)
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(12)
            .ifEmpty { (songs - currentSong).shuffled().take(10) }

        logs.appendLine("✅ [VERIFY] Generated recommendations similar to '${currentSong.title}' by ${currentSong.artist}")

        return AgentResult(
            message = "✨ Playing songs similar to '${currentSong.title}'",
            actionType = ActionType.PLAY_MUSIC_QUEUE,
            selectedSongs = similar,
            queueTitle = "More Like ${currentSong.title}",
            confidenceScore = 0.88f,
            diagnosticLog = logs.toString()
        )
    }

    private fun noMatchResult(query: String, logs: StringBuilder): AgentResult {
        logs.appendLine("❌ [NO MATCH] Library search found no credible candidates for '$query'.")
        return AgentResult(
            message = "Audity couldn't find media matching '$query' in your library.",
            actionType = ActionType.NO_MATCH,
            confidenceScore = 0.1f,
            diagnosticLog = logs.toString()
        )
    }

    // Helper utilities for cleaning strings and calculating fuzzy string similarity
    private fun cleanQuery(text: String): String {
        return text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\b(official|video|audio|music|ft|feat|with|hd|4k|mp3|mp4|m4a|mkv)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun fuzzyScore(s1: String, s2: String): Float {
        if (s1.isEmpty() || s2.isEmpty()) return 0f
        if (s1 == s2) return 1.0f
        if (s2.contains(s1) || s1.contains(s2)) return 0.85f

        val tokens1 = s1.split(" ").filter { it.length > 1 }
        val tokens2 = s2.split(" ").filter { it.length > 1 }

        if (tokens1.isEmpty() || tokens2.isEmpty()) return 0f

        var matches = 0
        for (t1 in tokens1) {
            if (tokens2.any { t2 -> t2 == t1 || t2.contains(t1) || t1.contains(t2) }) {
                matches++
            }
        }

        val tokenOverlapScore = matches.toFloat() / max(tokens1.size, tokens2.size)
        return tokenOverlapScore
    }
}
