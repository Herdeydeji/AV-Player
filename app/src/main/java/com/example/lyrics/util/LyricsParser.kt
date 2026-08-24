package com.example.lyrics.util

import com.example.data.model.LyricLine
import java.util.regex.Pattern

object LyricsParser {

    private val LRC_PATTERN: Pattern = Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?\\](.*)")

    /**
     * Parses synchronized LRC formatted lyrics string or fallback plain lyrics into a list of LyricLines.
     */
    fun parse(rawLyrics: String?): List<LyricLine> {
        if (rawLyrics.isNullOrBlank()) return emptyList()

        val parsedLines = mutableListOf<LyricLine>()
        val rawLines = rawLyrics.lines()
        var hasTimestamps = false

        for (line in rawLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            val matcher = LRC_PATTERN.matcher(trimmed)
            if (matcher.matches()) {
                hasTimestamps = true
                val minutes = matcher.group(1)?.toLongOrNull() ?: 0L
                val seconds = matcher.group(2)?.toLongOrNull() ?: 0L
                val fractionStr = matcher.group(3)
                val millis = when {
                    fractionStr == null -> 0L
                    fractionStr.length == 1 -> (fractionStr.toLongOrNull() ?: 0L) * 100
                    fractionStr.length == 2 -> (fractionStr.toLongOrNull() ?: 0L) * 10
                    else -> fractionStr.take(3).toLongOrNull() ?: 0L
                }

                val timeMs = (minutes * 60 * 1000) + (seconds * 1000) + millis
                val text = matcher.group(4)?.trim() ?: ""

                parsedLines.add(LyricLine(timeMs = timeMs, text = text))
            } else if (!hasTimestamps) {
                // Keep collecting plain text lines in case no timestamps exist in the document
                parsedLines.add(LyricLine(timeMs = -1L, text = trimmed))
            }
        }

        return if (hasTimestamps) {
            parsedLines.filter { it.timeMs >= 0 }.sortedBy { it.timeMs }
        } else {
            parsedLines
        }
    }

    /**
     * Finds the index of the currently active lyric line for a given audio playback position in milliseconds.
     */
    fun findActiveLineIndex(lines: List<LyricLine>, currentPositionMs: Long): Int {
        if (lines.isEmpty()) return -1
        if (lines.none { it.timeMs >= 0 }) return -1 // Plain text, no sync timestamps

        var activeIndex = -1
        for (i in lines.indices) {
            val line = lines[i]
            if (line.timeMs <= currentPositionMs) {
                activeIndex = i
            } else {
                break
            }
        }
        return activeIndex
    }
}
