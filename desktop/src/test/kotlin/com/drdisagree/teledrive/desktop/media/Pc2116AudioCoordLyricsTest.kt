package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.desktop.media.player.audio.LyricsMatch
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsParser
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSourceIds
import com.drdisagree.teledrive.desktop.media.player.audio.TrackMetadata
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Audio coordinator slice (order 3, 2026-12-24), Q1 lyrics:
 * strict (cacheable) synced lyrics need title, artist AND
 * duration all present and agreeing within ±2 s. Unknown is
 * not agreement. The loose show-but-never-cache path stays.
 */
class Pc2116AudioCoordLyricsTest {

    private val meta = TrackMetadata(
        title = "Gasoline", artist = "Halsey", durationMs = 197_000L
    )

    private fun doc(header: String) = LyricsParser.parse(
        "$header\n[00:12.00]Are you insane like me?",
        LyricsSourceIds.LRCLIB
    )

    @Test
    fun `synced with all three agreeing is accepted`() {
        val doc = doc("[ti:Gasoline]\n[ar:Halsey]\n[length:03:17]")
        assertTrue(LyricsMatch.validate(meta, doc).accepted)
    }

    @Test
    fun `synced without artist is not strict-accepted`() {
        val doc = doc("[ti:Gasoline]\n[length:03:17]")
        assertFalse(LyricsMatch.validate(meta, doc).accepted)
        // Loose path may still show it, never cache it.
        assertTrue(
            LyricsMatch.validate(meta, doc, strictDuration = false)
                .accepted
        )
    }

    @Test
    fun `synced without duration is not strict-accepted`() {
        val doc = doc("[ti:Gasoline]\n[ar:Halsey]")
        assertFalse(LyricsMatch.validate(meta, doc).accepted)
        assertTrue(
            LyricsMatch.validate(meta, doc, strictDuration = false)
                .accepted
        )
    }

    @Test
    fun `synced duration tolerance is two seconds`() {
        val within = doc("[ti:Gasoline]\n[ar:Halsey]\n[length:03:19]")
        assertTrue(LyricsMatch.validate(meta, within).accepted)
        val beyond = doc("[ti:Gasoline]\n[ar:Halsey]\n[length:03:20]")
        assertFalse(LyricsMatch.validate(meta, beyond).accepted)
    }

    @Test
    fun `unknown track artist cannot strict-match synced`() {
        val titleOnly = TrackMetadata(
            title = "Gasoline", artist = "", durationMs = 197_000L
        )
        val doc = doc("[ti:Gasoline]\n[ar:Halsey]\n[length:03:17]")
        assertFalse(LyricsMatch.validate(titleOnly, doc).accepted)
    }
}
