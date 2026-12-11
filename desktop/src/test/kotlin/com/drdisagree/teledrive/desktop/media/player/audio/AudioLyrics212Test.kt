package com.drdisagree.teledrive.desktop.media.player.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.2 audio/lyrics slice (field-test problems 9-11): All Falls
 * Down showed LRCLIB lyrics out of sync while Limusic was synced,
 * and Dreamer found neither lyrics nor art. The matching rules
 * pinned here: duration is a near-exact key, not a 15-second
 * shrug; the selector prefers the cut that matches the track;
 * the cache round-trip keeps the declared length and offset so a
 * wrong cut can be evicted later; estimated word timings do not
 * crawl across an instrumental gap; and the search tries more
 * than one query shape before giving up.
 */
class AudioLyrics212Test {

    private val allFallsDown = TrackMetadata(
        title = "All Falls Down", artist = "Alan Walker", durationMs = 199_000L
    )

    @Test
    fun `a cut eight seconds off is a different cut`() {
        val doc = LyricsParser.parse(
            "[ti:All Falls Down]\n[ar:Alan Walker]\n[00:10.00]What's the trick?",
            LyricsSourceIds.LRCLIB
        ).copy(declaredLengthMs = 207_000L)
        assertFalse(LyricsMatch.validate(allFallsDown, doc).accepted)
        // Encoder padding / integer-second catalogue lengths pass.
        assertTrue(
            LyricsMatch.validate(
                allFallsDown, doc.copy(declaredLengthMs = 200_000L)
            ).accepted
        )
        assertFalse(LyricsMatch.durationAgrees(199_000L, 207_000L))
        assertTrue(LyricsMatch.durationAgrees(199_000L, 201_000L))
    }

    @Test
    fun `lyrics running far past the end of the track are the wrong cut`() {
        // No declared length (LyricsPlus shape): the body itself
        // must still fit inside the track.
        val doc = LyricsParser.parse(
            "[00:10.00]What's the trick?\n[04:30.00]Still singing",
            LyricsSourceIds.LYRICS_PLUS
        )
        assertFalse(LyricsMatch.validate(allFallsDown, doc).accepted)
    }

    @Test
    fun `selector prefers the exact cut over a word timed wrong cut`() {
        val wrongCutWord = LyricsParser.parse(
            "[00:01.00]<00:01.00>word", LyricsSourceIds.UNISON
        ).copy(declaredLengthMs = 215_000L)
        val exactLine = LyricsParser.parse(
            "[00:01.00]synced", LyricsSourceIds.LRCLIB
        ).copy(declaredLengthMs = 199_000L)
        assertEquals(
            exactLine,
            LyricsSelector.choose(
                listOf(wrongCutWord, exactLine),
                preferWord = true, meta = allFallsDown
            )
        )
        // Same cut: word-by-word still wins when preferred.
        val exactWord = wrongCutWord.copy(declaredLengthMs = 199_500L)
        assertEquals(
            exactWord,
            LyricsSelector.choose(
                listOf(exactLine, exactWord),
                preferWord = true, meta = allFallsDown
            )
        )
    }

    @Test
    fun `cache round trip keeps declared length and offset`() {
        val doc = LyricsParser.parse(
            "[ti:All Falls Down]\n[ar:Alan Walker]\n[length:03:19]\n" +
                "[offset:+500]\n[00:10.00]What's the trick?",
            LyricsSourceIds.LRCLIB
        )
        // LRC offset: positive shifts the lyrics earlier.
        assertEquals(9_500L, doc.lines.single().effectiveStartMs(doc.fileOffsetMs))
        val again = LyricsParser.parse(
            LyricsParser.toLrc(doc), LyricsSourceIds.LRCLIB
        )
        assertEquals(199_000L, again.declaredLengthMs)
        assertEquals(doc.fileOffsetMs, again.fileOffsetMs)
        assertEquals("Alan Walker", again.artist)
    }

    @Test
    fun `estimated words do not crawl across an instrumental gap`() {
        val doc = LyricsParser.parse(
            "[00:10.00]One two three four five\n[00:45.00]Next line here",
            LyricsSourceIds.LRCLIB
        )
        val words = estimateWordTimings(doc).lines[0].words
        assertTrue(
            "last word ends at ${words.last().endMs}, gap ends 45000",
            words.last().endMs <= 20_000L
        )
    }

    @Test
    fun `lyrics search tries more than one query shape`() {
        val meta = TrackMetadata(
            title = "Dreamer (Official Audio)", artist = "Alan Walker",
            album = "Different World"
        )
        val variants = meta.queryVariants()
        assertEquals("Alan Walker Dreamer (Official Audio)", variants.first())
        assertTrue(variants.contains("Dreamer (Official Audio)"))
        assertTrue(variants.any { it.contains("dreamer") && !it.contains("Official") })
        assertEquals(variants.distinct(), variants)
    }

    @Test
    fun `musicbrainz candidate must validate and carries cover art url`() {
        val body = """
            {"recordings":[
              {"title":"Dreamer","length":173000,
               "artist-credit":[{"name":"Alan Walker"}],
               "releases":[{"id":"rel-right","title":"Different World"}]},
              {"title":"Dreamer","length":173000,
               "artist-credit":[{"name":"Someone Else"}],
               "releases":[{"id":"rel-wrong","title":"Other"}]}
            ]}
        """.trimIndent()
        val meta = TrackMetadata(
            title = "Dreamer", artist = "Alan Walker", durationMs = 173_000L
        )
        val candidate = CoverArtLookup.bestMusicBrainzCandidate(meta, body)
        assertEquals(
            "https://coverartarchive.org/release/rel-right/front-500",
            candidate?.artworkUrl
        )
    }
}
