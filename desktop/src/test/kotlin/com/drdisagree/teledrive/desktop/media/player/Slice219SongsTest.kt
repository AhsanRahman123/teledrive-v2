package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_LOAD_DEADLINE_MS
import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_LOAD_IDLE_GRACE_MS
import com.drdisagree.teledrive.desktop.media.player.audio.AudioLoadWatchdogAction
import com.drdisagree.teledrive.desktop.media.player.audio.AudioToggleAction
import com.drdisagree.teledrive.desktop.media.player.audio.audioGlyphPlaying
import com.drdisagree.teledrive.desktop.media.player.audio.audioLoadWatchdogDecision
import com.drdisagree.teledrive.desktop.media.player.audio.audioToggleDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.9 songs: load watchdog + toggle-from-real-pause decisions,
 * pinned pure (the engine is absent in tests). Shuffle peek/commit
 * is pinned in PlaybackOrderTest.
 */
class Slice219SongsTest {

    // -- Toggle: real pause + intent, reload when idle. --

    @Test
    fun `toggle pauses from real pause property while buffering`() {
        // Buffering: derived playing=false, mpv pause=no. The old
        // toggle un-paused (no visible change, felt stuck).
        assertEquals(
            AudioToggleAction.PAUSE,
            audioToggleDecision(
                finished = false, idle = false, failed = false,
                paused = false, intendedPaused = null,
                loadInFlight = false
            )
        )
    }

    @Test
    fun `toggle resumes when really paused`() {
        assertEquals(
            AudioToggleAction.RESUME,
            audioToggleDecision(
                finished = false, idle = false, failed = false,
                paused = true, intendedPaused = null,
                loadInFlight = false
            )
        )
    }

    @Test
    fun `double press inside one poll alternates from intent`() {
        // First press paused (intent=true) before the poll caught
        // up (paused still false): second press must resume.
        assertEquals(
            AudioToggleAction.RESUME,
            audioToggleDecision(
                finished = false, idle = false, failed = false,
                paused = false, intendedPaused = true,
                loadInFlight = false
            )
        )
        assertEquals(
            AudioToggleAction.PAUSE,
            audioToggleDecision(
                finished = false, idle = false, failed = false,
                paused = true, intendedPaused = false,
                loadInFlight = false
            )
        )
    }

    @Test
    fun `toggle on idle failed or finished engine reloads`() {
        for ((finished, idle, failed) in listOf(
            Triple(false, true, false),
            Triple(false, false, true),
            Triple(true, false, false)
        )) {
            assertEquals(
                AudioToggleAction.RELOAD,
                audioToggleDecision(
                    finished = finished, idle = idle, failed = failed,
                    paused = false, intendedPaused = null,
                    loadInFlight = false
                )
            )
        }
    }

    @Test
    fun `toggle while load still starting flips intent not reload`() {
        assertEquals(
            AudioToggleAction.PAUSE,
            audioToggleDecision(
                finished = false, idle = true, failed = false,
                paused = false, intendedPaused = false,
                loadInFlight = true
            )
        )
    }

    @Test
    fun `glyph follows intent and real pause never derived playing`() {
        assertTrue(
            audioGlyphPlaying(
                paused = false, idle = false,
                intendedPaused = null, finished = false
            )
        )
        assertFalse(
            audioGlyphPlaying(
                paused = true, idle = false,
                intendedPaused = null, finished = false
            )
        )
        // Intent wins over a stale poll.
        assertFalse(
            audioGlyphPlaying(
                paused = false, idle = false,
                intendedPaused = true, finished = false
            )
        )
        // Idle/finished always show play.
        assertFalse(
            audioGlyphPlaying(
                paused = false, idle = true,
                intendedPaused = false, finished = false
            )
        )
        assertFalse(
            audioGlyphPlaying(
                paused = false, idle = false,
                intendedPaused = false, finished = true
            )
        )
    }

    // -- Load watchdog: idle detection, bounded auto-skip. --

    @Test
    fun `confirmed load stands watchdog down`() {
        assertEquals(
            AudioLoadWatchdogAction.CONFIRMED,
            audioLoadWatchdogDecision(
                elapsedMs = AUDIO_LOAD_DEADLINE_MS + 1,
                confirmed = true, idle = false,
                intendedPaused = false, consecutiveFailures = 2
            )
        )
    }

    @Test
    fun `idle after grace skips, idle before grace waits`() {
        assertEquals(
            AudioLoadWatchdogAction.WAIT,
            audioLoadWatchdogDecision(
                elapsedMs = AUDIO_LOAD_IDLE_GRACE_MS - 1,
                confirmed = false, idle = true,
                intendedPaused = false, consecutiveFailures = 0
            )
        )
        assertEquals(
            AudioLoadWatchdogAction.SKIP,
            audioLoadWatchdogDecision(
                elapsedMs = AUDIO_LOAD_IDLE_GRACE_MS,
                confirmed = false, idle = true,
                intendedPaused = false, consecutiveFailures = 0
            )
        )
    }

    @Test
    fun `unconfirmed by deadline skips even when not idle`() {
        assertEquals(
            AudioLoadWatchdogAction.WAIT,
            audioLoadWatchdogDecision(
                elapsedMs = AUDIO_LOAD_DEADLINE_MS - 1,
                confirmed = false, idle = false,
                intendedPaused = false, consecutiveFailures = 0
            )
        )
        assertEquals(
            AudioLoadWatchdogAction.SKIP,
            audioLoadWatchdogDecision(
                elapsedMs = AUDIO_LOAD_DEADLINE_MS,
                confirmed = false, idle = false,
                intendedPaused = false, consecutiveFailures = 1
            )
        )
    }

    @Test
    fun `third consecutive failure stops instead of skipping`() {
        assertEquals(
            AudioLoadWatchdogAction.STOP,
            audioLoadWatchdogDecision(
                elapsedMs = AUDIO_LOAD_IDLE_GRACE_MS,
                confirmed = false, idle = true,
                intendedPaused = false, consecutiveFailures = 2
            )
        )
        assertEquals(
            AudioLoadWatchdogAction.SKIP,
            audioLoadWatchdogDecision(
                elapsedMs = AUDIO_LOAD_IDLE_GRACE_MS,
                confirmed = false, idle = true,
                intendedPaused = false, consecutiveFailures = 1
            )
        )
    }

    @Test
    fun `user holding a paused load is never skipped away`() {
        assertEquals(
            AudioLoadWatchdogAction.WAIT,
            audioLoadWatchdogDecision(
                elapsedMs = AUDIO_LOAD_DEADLINE_MS * 4,
                confirmed = false, idle = true,
                intendedPaused = true, consecutiveFailures = 0
            )
        )
    }
}
