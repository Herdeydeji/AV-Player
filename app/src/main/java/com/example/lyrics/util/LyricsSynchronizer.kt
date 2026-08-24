package com.example.lyrics.util

import com.example.data.model.LyricLine

class LyricsSynchronizer {

    /**
     * Calculates the index of the active lyric line for the given audio position.
     */
    fun getActiveIndex(lines: List<LyricLine>, currentPositionMs: Long): Int {
        return LyricsParser.findActiveLineIndex(lines, currentPositionMs)
    }

    /**
     * Computes the progress of the active line (0.0 to 1.0) before the next line starts.
     */
    fun getActiveLineProgress(lines: List<LyricLine>, activeIndex: Int, currentPositionMs: Long): Float {
        if (activeIndex < 0 || activeIndex >= lines.size) return 0f
        val currentLine = lines[activeIndex]
        if (currentLine.timeMs < 0) return 0f

        val nextLineTimeMs = if (activeIndex + 1 < lines.size) {
            lines[activeIndex + 1].timeMs
        } else {
            currentLine.timeMs + 5000L // 5 seconds default duration for last line
        }

        val duration = (nextLineTimeMs - currentLine.timeMs).coerceAtLeast(1L)
        val elapsed = (currentPositionMs - currentLine.timeMs).coerceAtLeast(0L)
        return (elapsed.toFloat() / duration).coerceIn(0f, 1f)
    }
}
