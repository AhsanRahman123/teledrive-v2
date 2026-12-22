package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_LOAD_DEADLINE_MS
import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_LOAD_IDLE_GRACE_MS
import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_LOAD_NO_PROGRESS_MS
import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_RESOLVE_DEADLINE_MS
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

    // -- Load watchdog: resolve + load phases, bounded failure. --

    @Test
    fun `confirmed load stands watchdog down`() {
        assertEquals(
            AudioLoadWatchdogAction.CONFIRMED,
            audioLoadWatchdogDecision(
                confirmed = true, idle = false,
                intendedPaused = false,
                resolveElapsedMs = AUDIO_RESOLVE_DEADLINE_MS + 1,
                issuedElapsedMs = AUDIO_LOAD_DEADLINE_MS + 1
            )
        )
    }

    @Test
    fun `hanging resolve fails at the resolve deadline`() {
        // The 2.1.10 wedge: watchdog armed only after load was
        // issued, so a resolve that never returned sat on
        // Loading forever. Now the resolve phase is watched.
        assertEquals(
            AudioLoadWatchdogAction.WAIT,
            audioLoadWatchdogDecision(
                confirmed = false, idle = true,
                intendedPaused = false,
                resolveElapsedMs = AUDIO_RESOLVE_DEADLINE_MS - 1,
                issuedElapsedMs = null
            )
        )
        assertEquals(
            AudioLoadWatchdogAction.FAILED,
            audioLoadWatchdogDecision(
                confirmed = false, idle = true,
                intendedPaused = false,
                resolveElapsedMs = AUDIO_RESOLVE_DEADLINE_MS,
                issuedElapsedMs = null
            )
        )
    }

    @Test
    fun `idle after grace fails only with no progress behind it`() {
        // 2.1.12: idle alone is a priming stream, not death.
        // Idle past the grace with progress still flowing
        // waits; idle with a full no-progress window fails.
        assertEquals(
            AudioLoadWatchdogAction.WAIT,
            audioLoadWatchdogDecision(
                confirmed = false, idle = true,
                intendedPaused = false,
                resolveElapsedMs = 0,
                issuedElapsedMs = AUDIO_LOAD_IDLE_GRACE_MS,
                msSinceProgressMs = 0
            )
        )
        assertEquals(
            AudioLoadWatchdogAction.FAILED,
            audioLoadWatchdogDecision(
                confirmed = false, idle = true,
                intendedPaused = false,
                resolveElapsedMs = 0,
                issuedElapsedMs = AUDIO_LOAD_NO_PROGRESS_MS,
                msSinceProgressMs = AUDIO_LOAD_NO_PROGRESS_MS
            )
        )
    }

    @Test
    fun `unconfirmed past deadline fails only when silent`() {
        // 2.1.12 progress-based: past the old deadline a load
        // whose bytes/cache keep moving is left alone; a
        // silent one fails.
        assertEquals(
            AudioLoadWatchdogAction.WAIT,
            audioLoadWatchdogDecision(
                confirmed = false, idle = false,
                intendedPaused = false,
                resolveElapsedMs = 0,
                issuedElapsedMs = AUDIO_LOAD_DEADLINE_MS,
                msSinceProgressMs = 0
            )
        )
        assertEquals(
            AudioLoadWatchdogAction.FAILED,
            audioLoadWatchdogDecision(
                confirmed = false, idle = false,
                intendedPaused = false,
                resolveElapsedMs = 0,
                issuedElapsedMs = AUDIO_LOAD_NO_PROGRESS_MS,
                msSinceProgressMs = AUDIO_LOAD_NO_PROGRESS_MS
            )
        )
    }

    @Test
    fun `user holding a paused load is never failed away`() {
        assertEquals(
            AudioLoadWatchdogAction.WAIT,
            audioLoadWatchdogDecision(
                confirmed = false, idle = true,
                intendedPaused = true,
                resolveElapsedMs = AUDIO_RESOLVE_DEADLINE_MS * 4,
                issuedElapsedMs = AUDIO_LOAD_DEADLINE_MS * 4
            )
        )
    }
}
