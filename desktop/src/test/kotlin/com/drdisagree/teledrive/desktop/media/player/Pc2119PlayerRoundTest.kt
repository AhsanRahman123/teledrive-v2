package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.media.player.audio.LyricWord
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsMatch
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsParser
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSearchHit
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSourceIds
import com.drdisagree.teledrive.desktop.media.player.audio.TrackMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.19 Limusic player round: failing checks written first. */
class Pc2119PlayerRoundTest {

    private fun hit(title: String, artist: String, durationMs: Long) =
        LyricsSearchHit(
            sourceId = LyricsSourceIds.LRCLIB, title = title,
            artist = artist, durationMs = durationMs
        )

    @Test
    fun `duration gap outranks identity tier`() {
        val meta = TrackMetadata("Song", "Artist", durationMs = 200_000)
        val exactWrongCut = hit("Song", "Artist", 209_000)
        val strongRightCut = hit("Song (Live Version)", "Artist", 200_000)
        val ranked = LyricsMatch.rankHits(meta, listOf(exactWrongCut, strongRightCut))
        assertEquals(strongRightCut, ranked.first())
    }

    @Test
    fun `unknown duration never beats known duration`() {
        val meta = TrackMetadata("Song", "Artist", durationMs = 200_000)
        val unknown = hit("Song", "Artist", 0)
        val known = hit("Song", "Artist", 201_000)
        assertEquals(known, LyricsMatch.rankHits(meta, listOf(unknown, known)).first())
    }

    @Test
    fun `synced gap over five seconds is never shown automatically`() {
        val meta = TrackMetadata("Song", "Artist", durationMs = 200_000)
        val doc = LyricsParser.parse(
            "[ti:Song]\n[ar:Artist]\n[length:03:26]\n[00:10.00]line",
            LyricsSourceIds.LRCLIB
        )
        assertFalse(LyricsMatch.validate(meta, doc).accepted)
        assertFalse(
            LyricsMatch.validate(meta, doc, strictDuration = false).accepted
        )
    }

    @Test
    fun `variant mismatch needs gap within two seconds`() {
        val meta = TrackMetadata(
            "Song Nightcore", "Artist", durationMs = 200_000
        )
        val doc = LyricsParser.parse(
            "[ti:Song]\n[ar:Artist]\n[length:03:24]\n[00:10.00]line",
            LyricsSourceIds.LRCLIB
        )
        assertFalse(
            LyricsMatch.validate(meta, doc, strictDuration = false).accepted
        )
    }

    @Test
    fun `audio page has no side corner arrows, other viewers keep theirs`() {
        assertFalse(previewSideArrowsVisible(isAudioPage = true))
        assertTrue(previewSideArrowsVisible(isAudioPage = false))
    }

    @Test
    fun `cover swipe changes song both ways, scroll and seek drags do not`() {
        assertEquals(1, audioSwipeDirection(dxPx = -120f, dyPx = 10f))
        assertEquals(-1, audioSwipeDirection(dxPx = 120f, dyPx = -10f))
        assertNull(audioSwipeDirection(dxPx = -30f, dyPx = 0f))
        // Lyrics scrolling is vertical-dominant: never a song change.
        assertNull(audioSwipeDirection(dxPx = -90f, dyPx = 140f))
    }

    @Test
    fun `two mini bar switches are independent in all four combos`() {
        fun vis(video: Boolean, audio: Boolean) = miniBarVisibility(
            videoBarShown = video, audioBarShown = audio,
            hasVideoSession = true, hasAudioSession = true,
            fullPlayerOpen = false
        )
        assertEquals(MiniBarVisibility(true, true, false, false), vis(true, true))
        assertEquals(MiniBarVisibility(true, false, false, true), vis(true, false))
        assertEquals(MiniBarVisibility(false, true, true, false), vis(false, true))
        assertEquals(MiniBarVisibility(false, false, true, true), vis(false, false))
        // Full player open: no mini bar, no return pill either.
        assertEquals(
            MiniBarVisibility(false, false, false, false),
            miniBarVisibility(
                videoBarShown = true, audioBarShown = true,
                hasVideoSession = true, hasAudioSession = true,
                fullPlayerOpen = true
            )
        )
    }

    @Test
    fun `word sweep fills partially inside the current word`() {
        val word = LyricWord("Dracula", startMs = 1_000, endMs = 2_000)
        assertEquals(0f, wordSweepFraction(word, 1_000, 0), 0.001f)
        assertEquals(0.5f, wordSweepFraction(word, 1_500, 0), 0.001f)
        assertEquals(1f, wordSweepFraction(word, 2_500, 0), 0.001f)
        // Per-song offset, same sign as shipped on PC (nudge towards
        // earlier is stored negative, added to every stamp),
        // so the word is half sung 500 ms sooner on the clock.
        assertEquals(0.5f, wordSweepFraction(word, 1_000, -500), 0.001f)
    }

    @Test
    fun `lyrics text size steps live between 70 and 150 percent`() {
        assertEquals(1.15f, nextLyricsTextScale(1.0f, up = true), 0.001f)
        assertEquals(0.85f, nextLyricsTextScale(1.0f, up = false), 0.001f)
        assertEquals(1.5f, nextLyricsTextScale(1.5f, up = true), 0.001f)
        assertEquals(0.7f, nextLyricsTextScale(0.7f, up = false), 0.001f)
    }

    @Test
    fun `lyrics clock never runs backwards on poll jitter`() {
        assertEquals(1_500L, neverBackwardsPosition(1_400L, 1_500L))
        assertEquals(1_500L, neverBackwardsPosition(1_500L, 1_420L))
        // A real seek snaps.
        assertEquals(500L, neverBackwardsPosition(1_500L, 500L))
    }

    @Test
    fun `autoplay off stops at song end, repeat one still loops`() {
        assertTrue(audioEndedShouldAdvance(autoplay = true, repeatOne = false))
        assertFalse(audioEndedShouldAdvance(autoplay = false, repeatOne = false))
        assertTrue(audioEndedShouldAdvance(autoplay = false, repeatOne = true))
    }

    // Bug-hunt MEDs (PC): offset sign, variant substring, sleep
    // disarm, picker gap rounding. Failing checks first.

    @Test
    fun `offset display is positive when lyrics move earlier`() {
        // Stored nudge towards earlier is negative (added to stamps);
        // the number shown must match Android/spec: positive=earlier.
        assertEquals(250L, lyricsOffsetDisplayMs(storedNudgeMs = -250L))
        assertEquals(-250L, lyricsOffsetDisplayMs(storedNudgeMs = 250L))
        assertEquals(0L, lyricsOffsetDisplayMs(storedNudgeMs = 0L))
    }

    @Test
    fun `variant token needs word boundary not substring`() {
        // "live" inside "Alive"/"Oliver" is not a live cut.
        assertTrue(LyricsMatch.variantMismatch("Alive", "Alive (Live)"))
        assertFalse(LyricsMatch.variantMismatch("Oliver", "Oliver"))
        assertFalse(LyricsMatch.variantMismatch("Alive", "Alive"))
        assertFalse(LyricsMatch.variantMismatch("Song (Live)", "Song Live"))
        assertTrue(LyricsMatch.variantMismatch("Song", "Song (Sped Up)"))
        assertFalse(
            LyricsMatch.variantMismatch("Song Sped Up", "Song (Sped Up)")
        )
    }

    @Test
    fun `autoplay off end disarms end of track sleep timer`() {
        assertEquals(
            SleepTimer.Off,
            sleepTimerAfterAutoplayOffEnd(SleepTimer.EndOfTrack)
        )
        // A minutes timer is time-based; it keeps its deadline.
        assertEquals(
            SleepTimer.Minutes(30),
            sleepTimerAfterAutoplayOffEnd(SleepTimer.Minutes(30))
        )
        assertEquals(
            SleepTimer.Off,
            sleepTimerAfterAutoplayOffEnd(SleepTimer.Off)
        )
    }

    @Test
    fun `picker gap warns past five seconds without understating`() {
        // 5.9 s gap: warns and says 5.9, never "5s" with no warning.
        assertEquals(
            "may drift (5.9s length gap)",
            lyricsLengthGapText(200_000L, 205_900L, synced = true)
        )
        // Just past the 5 s gate still warns, rounded up not down.
        assertEquals(
            "may drift (5.1s length gap)",
            lyricsLengthGapText(200_000L, 205_001L, synced = true)
        )
        // At the gate: no drift warning, exact gap shown.
        assertEquals(
            "5s length gap",
            lyricsLengthGapText(200_000L, 205_000L, synced = true)
        )
        // Plain lyrics never warn about drift.
        assertEquals(
            "9s length gap",
            lyricsLengthGapText(200_000L, 209_000L, synced = false)
        )
        assertNull(lyricsLengthGapText(200_000L, 200_000L, synced = true))
        assertNull(lyricsLengthGapText(0L, 200_000L, synced = true))
    }
}
