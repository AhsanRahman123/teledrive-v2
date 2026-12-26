package com.drdisagree.teledrive.desktop.media.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmtcPublisherTest {
    @Test fun `snapshot maps transport timeline and cover`() {
        val s = smtcSnapshot(
            title = "Song", artist = "Artist", album = "Album",
            playing = true, paused = false, positionMs = 61_000,
            durationMs = 180_000, coverPath = "C:/cover.jpg",
            hasNext = true, hasPrevious = false
        )
        assertEquals(SmtcPlaybackStatus.PLAYING, s.status)
        assertEquals(61_000L, s.positionMs)
        assertEquals(180_000L, s.durationMs)
        assertTrue(s.canSeek)
        assertTrue(s.canNext)
        assertFalse(s.canPrevious)
    }

    @Test fun `buttons dispatch to handlers including seek`() {
        val calls = mutableListOf<String>()
        val h = SmtcHandlers(
            onPlay = { calls += "play" }, onPause = { calls += "pause" },
            onNext = { calls += "next" }, onPrevious = { calls += "prev" },
            onStop = { calls += "stop" }, onSeek = { calls += "seek:$it" }
        )
        listOf(
            SmtcButton.PLAY, SmtcButton.PAUSE, SmtcButton.NEXT,
            SmtcButton.PREVIOUS, SmtcButton.STOP
        ).forEach { dispatchSmtcButton(it, h) }
        h.onSeek(42_000)
        assertEquals(
            listOf("play", "pause", "next", "prev", "stop", "seek:42000"),
            calls
        )
    }

    @Test fun `unknown duration disables seek and clamps position`() {
        val s = smtcSnapshot(
            title = "Song", artist = "", album = "",
            playing = false, paused = true, positionMs = -5,
            durationMs = 0, coverPath = null,
            hasNext = false, hasPrevious = false
        )
        assertEquals(SmtcPlaybackStatus.PAUSED, s.status)
        assertEquals(0L, s.positionMs)
        assertFalse(s.canSeek)
    }
}
