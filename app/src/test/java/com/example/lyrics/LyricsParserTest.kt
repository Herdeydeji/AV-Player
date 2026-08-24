package com.example.lyrics

import com.example.lyrics.util.LyricsParser
import com.example.lyrics.util.TrackIdentifier
import org.junit.Assert.*
import org.junit.Test

class LyricsParserTest {

    @Test
    fun testParseLrcLyrics() {
        val lrc = """
            [00:04.50] Hello darkness, my old friend
            [00:09.12] I've come to talk with you again
            [01:15.00] Because a vision softly creeping
        """.trimIndent()

        val lines = LyricsParser.parse(lrc)
        assertEquals(3, lines.size)
        assertEquals(4500L, lines[0].timeMs)
        assertEquals("Hello darkness, my old friend", lines[0].text)
        assertEquals(9120L, lines[1].timeMs)
        assertEquals(75000L, lines[2].timeMs)
    }

    @Test
    fun testParsePlainLyrics() {
        val plain = """
            Line 1 of plain lyrics
            Line 2 of plain lyrics
        """.trimIndent()

        val lines = LyricsParser.parse(plain)
        assertEquals(2, lines.size)
        assertEquals(-1L, lines[0].timeMs)
        assertEquals("Line 1 of plain lyrics", lines[0].text)
    }

    @Test
    fun testFindActiveLineIndex() {
        val lrc = """
            [00:10.00] First line
            [00:20.00] Second line
            [00:30.00] Third line
        """.trimIndent()

        val lines = LyricsParser.parse(lrc)

        // Before first line
        assertEquals(-1, LyricsParser.findActiveLineIndex(lines, 5000L))
        // Exactly at first line
        assertEquals(0, LyricsParser.findActiveLineIndex(lines, 10000L))
        // Between first and second
        assertEquals(0, LyricsParser.findActiveLineIndex(lines, 15000L))
        // At second line
        assertEquals(1, LyricsParser.findActiveLineIndex(lines, 20000L))
        // Past last line
        assertEquals(2, LyricsParser.findActiveLineIndex(lines, 50000L))
    }

    @Test
    fun testCleanTitleAndArtist() {
        val rawTitle = "Bohemian Rhapsody (Official Video) [Remastered].mp3"
        val cleanedTitle = TrackIdentifier.cleanTitle(rawTitle)
        assertEquals("Bohemian Rhapsody", cleanedTitle)

        val rawArtist = "Queen feat. David Bowie"
        val cleanedArtist = TrackIdentifier.cleanArtist(rawArtist)
        assertEquals("Queen", cleanedArtist)
    }

    @Test
    fun testSimilarityCalculation() {
        val sim1 = TrackIdentifier.calculateStringSimilarity("Shape of You", "Shape of You")
        assertEquals(1.0, sim1, 0.001)

        val sim2 = TrackIdentifier.calculateStringSimilarity("Shape of You", "Shape of You (Radio Edit)")
        assertTrue("Similarity should be high for substring", sim2 > 0.7)
    }
}
