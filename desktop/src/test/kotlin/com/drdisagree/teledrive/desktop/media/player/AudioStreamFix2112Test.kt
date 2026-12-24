package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_LOAD_DEADLINE_MS
import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_LOAD_IDLE_GRACE_MS
import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_LOAD_NO_PROGRESS_MS
import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_LOAD_TOTAL_CAP_MS
import com.drdisagree.teledrive.desktop.media.player.audio.AudioEndedAdvanceAction
import com.drdisagree.teledrive.desktop.media.player.audio.AudioLoadFailureKind
import com.drdisagree.teledrive.desktop.media.player.audio.AudioLoadRecoveryAction
import com.drdisagree.teledrive.desktop.media.player.audio.AudioLoadWatchdogAction
import com.drdisagree.teledrive.desktop.media.player.audio.audioEndedAdvanceDecision
import com.drdisagree.teledrive.desktop.media.player.audio.audioEngineInitFailed
import com.drdisagree.teledrive.desktop.media.player.audio.audioFilterChainNeedsWrite
import com.drdisagree.teledrive.desktop.media.player.audio.audioLoadRecoveryDecision
import com.drdisagree.teledrive.desktop.media.player.audio.audioLoadWatchdogDecision
import com.drdisagree.teledrive.desktop.media.player.audio.audioLocalMrlUsable
import com.drdisagree.teledrive.desktop.media.player.audio.audioStallDecision
import com.drdisagree.teledrive.desktop.media.player.audio.audioSustainedConfirmation
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.12 audio/stream hunter fixes, pinned pure: progress-based
 * load watchdog, same-address first retry, sustained-playing
 * identity confirmation, auto-advance wedge, engine-init and
 * af-chain guards, local-copy validation.
 */
class AudioStreamFix2112Test {

    // -- Progress watchdog. --

    @Test
    fun `idle priming with bytes flowing never fails on elapsed`() {
        // Way past idle grace and the old deadline, progress
        // 1 s ago: a healthy prime, left alone.
        assertEquals(
            AudioLoadWatchdogAction.WAIT,
            audioLoadWatchdogDecision(
                confirmed = false, idle = true,
                intendedPaused = false,
                resolveElapsedMs = 60_000,
                issuedElapsedMs = AUDIO_LOAD_DEADLINE_MS * 3,
                msSinceProgressMs = 1_000
            )
        )
    }

    @Test
    fun `silent load fails on the no-progress window`() {
        assertEquals(
            AudioLoadWatchdogAction.WAIT,
            audioLoadWatchdogDecision(
                confirmed = false, idle = true,
                intendedPaused = false,
                resolveElapsedMs = 0,
                issuedElapsedMs = AUDIO_LOAD_IDLE_GRACE_MS,
                msSinceProgressMs = AUDIO_LOAD_NO_PROGRESS_MS - 1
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
    fun `bounded total cap fails even a progressing trickle`() {
        assertEquals(
            AudioLoadWatchdogAction.WAIT,
            audioLoadWatchdogDecision(
                confirmed = false, idle = false,
                intendedPaused = false,
                resolveElapsedMs = 0,
                issuedElapsedMs = AUDIO_LOAD_TOTAL_CAP_MS - 1,
                msSinceProgressMs = 0
            )
        )
        assertEquals(
            AudioLoadWatchdogAction.FAILED,
            audioLoadWatchdogDecision(
                confirmed = false, idle = false,
                intendedPaused = false,
                resolveElapsedMs = 0,
                issuedElapsedMs = AUDIO_LOAD_TOTAL_CAP_MS,
                msSinceProgressMs = 0
            )
        )
    }

    @Test
    fun `stall waits while cache still filling`() {
        // Position frozen 60 s but cache moved 1 s ago: healthy.
        assertFalse(
            audioStallDecision(
                msSinceProgress = 60_000,
                intendedPaused = false, finished = false,
                positionMs = 0L, durationMs = 180_000L,
                msSinceAnyProgress = 1_000
            )
        )
        assertTrue(
            audioStallDecision(
                msSinceProgress = 60_000,
                intendedPaused = false, finished = false,
                positionMs = 0L, durationMs = 180_000L,
                msSinceAnyProgress = 60_000
            )
        )
    }

    // -- Same-address first retry. --

    @Test
    fun `first silent failure retries same address then fresh`() {
        assertEquals(
            AudioLoadRecoveryAction.RETRY_SAME,
            audioLoadRecoveryDecision(
                1, AudioLoadFailureKind.LOAD_TIMEOUT,
                streamErrored = false, canRetrySame = true
            )
        )
        assertEquals(
            AudioLoadRecoveryAction.RETRY_FRESH,
            audioLoadRecoveryDecision(
                2, AudioLoadFailureKind.LOAD_TIMEOUT,
                streamErrored = false, canRetrySame = true
            )
        )
        assertEquals(
            AudioLoadRecoveryAction.SHOW_ERROR,
            audioLoadRecoveryDecision(
                3, AudioLoadFailureKind.LOAD_TIMEOUT,
                streamErrored = false, canRetrySame = true
            )
        )
    }

    @Test
    fun `stream errored goes straight to fresh`() {
        for (kind in listOf(
            AudioLoadFailureKind.RESOLVE_FAILED,
            AudioLoadFailureKind.LOAD_TIMEOUT,
            AudioLoadFailureKind.STALLED
        )) {
            assertEquals(
                AudioLoadRecoveryAction.RETRY_FRESH,
                audioLoadRecoveryDecision(
                    1, kind,
                    streamErrored = true, canRetrySame = true
                )
            )
        }
        // No held address: fresh is the only retry.
        assertEquals(
            AudioLoadRecoveryAction.RETRY_FRESH,
            audioLoadRecoveryDecision(
                1, AudioLoadFailureKind.STALLED,
                streamErrored = false, canRetrySame = false
            )
        )
    }

    // -- Identity confirmation. --

    @Test
    fun `sustained playing confirms identity`() {
        assertTrue(
            audioSustainedConfirmation(
                issuedElapsedMs = 3_000, idle = false,
                playing = true, durationMs = 0L, sustainMs = 3_000
            )
        )
        // 2026-12-24: duration alone no longer confirms — a
        // header that landed while position sits at 0:00 is
        // the LIFE wedge and stays in the bounded branch.
        assertFalse(
            audioSustainedConfirmation(
                issuedElapsedMs = 5_000, idle = false,
                playing = false, durationMs = 180_000L,
                sustainMs = 3_000
            )
        )
        // Too early, idle (failed loadfile), or not issued: no.
        assertFalse(
            audioSustainedConfirmation(
                issuedElapsedMs = 2_999, idle = false,
                playing = true, durationMs = 180_000L,
                sustainMs = 3_000
            )
        )
        assertFalse(
            audioSustainedConfirmation(
                issuedElapsedMs = 9_000, idle = true,
                playing = true, durationMs = 180_000L,
                sustainMs = 3_000
            )
        )
        assertFalse(
            audioSustainedConfirmation(
                issuedElapsedMs = null, idle = false,
                playing = true, durationMs = 180_000L,
                sustainMs = 3_000
            )
        )
        assertFalse(
            audioSustainedConfirmation(
                issuedElapsedMs = 9_000, idle = false,
                playing = false, durationMs = 0L, sustainMs = 3_000
            )
        )
    }

    // -- Auto-advance wedge. --

    @Test
    fun `pending preload behind ended engine advances after grace`() {
        // Handover in flight: not ended/idle, gapless owns it.
        assertEquals(
            AudioEndedAdvanceAction.WAIT_FOR_GAPLESS,
            audioEndedAdvanceDecision(
                hasPendingNext = true, playlistCount = 2,
                ended = false, idle = false,
                graceElapsed = true, sleepEndOfTrack = false
            )
        )
        // Ended with entry still counted: one grace first.
        assertEquals(
            AudioEndedAdvanceAction.WAIT_FOR_GAPLESS,
            audioEndedAdvanceDecision(
                hasPendingNext = true, playlistCount = 2,
                ended = true, idle = false,
                graceElapsed = false, sleepEndOfTrack = false
            )
        )
        // Still pending after grace: the wedge — advance+load.
        assertEquals(
            AudioEndedAdvanceAction.ADVANCE_PENDING,
            audioEndedAdvanceDecision(
                hasPendingNext = true, playlistCount = 2,
                ended = true, idle = false,
                graceElapsed = true, sleepEndOfTrack = false
            )
        )
        assertEquals(
            AudioEndedAdvanceAction.ADVANCE_PENDING,
            audioEndedAdvanceDecision(
                hasPendingNext = true, playlistCount = 2,
                ended = false, idle = true,
                graceElapsed = true, sleepEndOfTrack = false
            )
        )
        // Dropped preload (count 1): advance at once, no grace.
        assertEquals(
            AudioEndedAdvanceAction.ADVANCE_PENDING,
            audioEndedAdvanceDecision(
                hasPendingNext = true, playlistCount = 1,
                ended = true, idle = true,
                graceElapsed = false, sleepEndOfTrack = false
            )
        )
    }

    @Test
    fun `ended without preload advances and sleep stops`() {
        assertEquals(
            AudioEndedAdvanceAction.ADVANCE_NEXT,
            audioEndedAdvanceDecision(
                hasPendingNext = false, playlistCount = 1,
                ended = true, idle = false,
                graceElapsed = false, sleepEndOfTrack = false
            )
        )
        assertEquals(
            AudioEndedAdvanceAction.FINISH_SLEEP,
            audioEndedAdvanceDecision(
                hasPendingNext = true, playlistCount = 2,
                ended = true, idle = false,
                graceElapsed = true, sleepEndOfTrack = true
            )
        )
        // Spurious end signal while still playing: no action.
        assertEquals(
            AudioEndedAdvanceAction.WAIT_FOR_GAPLESS,
            audioEndedAdvanceDecision(
                hasPendingNext = false, playlistCount = 1,
                ended = false, idle = false,
                graceElapsed = true, sleepEndOfTrack = true
            )
        )
    }

    // -- Engine init / af chain / local copy. --

    @Test
    fun `engine init failure is named at once`() {
        assertTrue(audioEngineInitFailed(ready = false, failed = true))
        assertFalse(audioEngineInitFailed(ready = true, failed = false))
        assertFalse(audioEngineInitFailed(ready = false, failed = false))
    }

    @Test
    fun `af chain not rewritten when unchanged or never written empty`() {
        assertFalse(audioFilterChainNeedsWrite("", null))
        assertFalse(audioFilterChainNeedsWrite("", ""))
        assertFalse(audioFilterChainNeedsWrite("karaoke", "karaoke"))
        assertTrue(audioFilterChainNeedsWrite("karaoke", null))
        assertTrue(audioFilterChainNeedsWrite("", "karaoke"))
        assertTrue(audioFilterChainNeedsWrite("bass", "karaoke"))
    }

    @Test
    fun `local copy validation`() {
        val file = Files.createTempFile("audio-local", ".mp3").toFile()
        try {
            file.writeBytes(ByteArray(1024))
            assertTrue(audioLocalMrlUsable(file.absolutePath))
            assertTrue(audioLocalMrlUsable(file.absolutePath, 1024L))
            // Truncated against the known size: unusable.
            assertFalse(audioLocalMrlUsable(file.absolutePath, 4096L))
            assertFalse(
                audioLocalMrlUsable(
                    File(file.parent, "gone-2112.mp3").absolutePath
                )
            )
            file.writeBytes(ByteArray(0))
            assertFalse(audioLocalMrlUsable(file.absolutePath))
            // Streamed addresses are not judged here.
            assertTrue(
                audioLocalMrlUsable("http://127.0.0.1:9/stream/x/a.mp3")
            )
        } finally {
            file.delete()
        }
    }
}
