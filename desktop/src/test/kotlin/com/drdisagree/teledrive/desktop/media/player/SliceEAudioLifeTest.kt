package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_CONFIRMED_NO_PLAY_CAP_MS
import com.drdisagree.teledrive.desktop.media.player.audio.AudioProgressMarks
import com.drdisagree.teledrive.desktop.media.player.audio.AudioWatchdogClock
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.media.player.audio.audioStallDecision
import com.drdisagree.teledrive.desktop.media.player.audio.audioSustainedConfirmation
import com.drdisagree.teledrive.desktop.media.player.audio.dedupeAudioQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice E 2026-12-24: LIFE recordings (valid mono MP3, no TLEN,
 * no manifest duration) sat on Loading 0:00/0:00 with no bound.
 * Duration alone must not confirm, wiggling progress must not
 * re-arm the cannot-play clock, and a confirmed-but-never-
 * played attempt must fail inside a total cap.
 */
class SliceEAudioLifeTest {

    @Test
    fun `duration alone never confirms a load`() {
        assertFalse(
            audioSustainedConfirmation(
                issuedElapsedMs = 30_000, idle = false,
                playing = false, durationMs = 368_640L,
                sustainMs = 3_000
            )
        )
        assertTrue(
            audioSustainedConfirmation(
                issuedElapsedMs = 30_000, idle = false,
                playing = true, durationMs = 0L,
                sustainMs = 3_000
            )
        )
    }

    @Test
    fun `wiggle back to a seen value is not progress`() {
        var marks = AudioProgressMarks(
            positionMs = 0, bufferedMs = 10_000,
            cacheSeconds = 10.0, durationMs = 368_640,
            downloadedBytes = 5_000_000
        )
        // Regress (window re-targeted to the tail)…
        val regressed = AudioProgressMarks(
            positionMs = 0, bufferedMs = 0,
            cacheSeconds = 0.0, durationMs = 368_640,
            downloadedBytes = 1_000_000
        )
        assertFalse(marks.advancedTo(regressed))
        marks = marks.raisedTo(regressed)
        // …then recover to exactly the old values: still no
        // new progress, so the clock keeps running.
        val recovered = AudioProgressMarks(
            positionMs = 0, bufferedMs = 10_000,
            cacheSeconds = 10.0, durationMs = 368_640,
            downloadedBytes = 5_000_000
        )
        assertFalse(marks.advancedTo(recovered))
        // A genuine new high-water mark is progress.
        assertTrue(
            marks.advancedTo(recovered.copy(downloadedBytes = 5_000_001))
        )
        assertTrue(marks.advancedTo(recovered.copy(positionMs = 250)))
    }

    @Test
    fun `confirmed but never played fails at the total cap`() {
        // Cache kept wiggling (any-progress 1 s ago) but the
        // position never advanced since confirmation.
        assertTrue(
            audioStallDecision(
                msSinceProgress = 60_000,
                intendedPaused = false, finished = false,
                positionMs = 0L, durationMs = 368_640L,
                msSinceAnyProgress = 1_000,
                msSinceConfirm = AUDIO_CONFIRMED_NO_PLAY_CAP_MS,
                positionAdvanceSinceConfirmMs = 0L
            )
        )
        // Before the cap, a filling cache is left alone.
        assertFalse(
            audioStallDecision(
                msSinceProgress = 20_000,
                intendedPaused = false, finished = false,
                positionMs = 0L, durationMs = 368_640L,
                msSinceAnyProgress = 1_000,
                msSinceConfirm = AUDIO_CONFIRMED_NO_PLAY_CAP_MS - 1,
                positionAdvanceSinceConfirmMs = 0L
            )
        )
        // A song that actually played is not capped by this.
        assertFalse(
            audioStallDecision(
                msSinceProgress = 60_000,
                intendedPaused = false, finished = false,
                positionMs = 120_000L, durationMs = 368_640L,
                msSinceAnyProgress = 1_000,
                msSinceConfirm = AUDIO_CONFIRMED_NO_PLAY_CAP_MS * 4,
                positionAdvanceSinceConfirmMs = 120_000L
            )
        )
        // The user's pause is never failed away.
        assertFalse(
            audioStallDecision(
                msSinceProgress = 60_000,
                intendedPaused = true, finished = false,
                positionMs = 0L, durationMs = 368_640L,
                msSinceAnyProgress = 60_000,
                msSinceConfirm = AUDIO_CONFIRMED_NO_PLAY_CAP_MS * 4,
                positionAdvanceSinceConfirmMs = 0L
            )
        )
    }

    @Test
    fun `pause a loading song, resume minutes later, no instant fail`() {
        // Guardian HOLD 2026-12-24: the confirmed-no-play clock
        // read wall time and only suppressed its decision while
        // paused, so resuming over 45 s later failed instantly.
        val clock = AudioWatchdogClock()
        // Confirmed at wall 0; 10 s of loading, still no play.
        val confirmedAt = clock.effectiveNowMs(0L, intendedPaused = false)
        assertFalse(
            audioStallDecision(
                msSinceProgress = 10_000,
                intendedPaused = false, finished = false,
                positionMs = 0L, durationMs = 368_640L,
                msSinceAnyProgress = 1_000,
                msSinceConfirm =
                    clock.effectiveNowMs(10_000L, false) - confirmedAt,
                positionAdvanceSinceConfirmMs = 0L
            )
        )
        // User pauses the loading song at 10 s, holds it ten
        // minutes, resumes: only the 10 s before the pause (plus
        // the resumed instant) may count against the cap.
        clock.effectiveNowMs(10_000L, intendedPaused = true)
        clock.effectiveNowMs(300_000L, intendedPaused = true)
        val resumedAt = clock.effectiveNowMs(610_000L, intendedPaused = false)
        assertFalse(
            "resume after a long pause must not instant-fail",
            audioStallDecision(
                msSinceProgress = resumedAt - confirmedAt,
                intendedPaused = false, finished = false,
                positionMs = 0L, durationMs = 368_640L,
                msSinceAnyProgress = 1_000,
                msSinceConfirm = resumedAt - confirmedAt,
                positionAdvanceSinceConfirmMs = 0L
            )
        )
        // The pre-pause loading time still counts: 35 s more of
        // resumed no-play reaches the 45 s cap and fails.
        val cappedAt = clock.effectiveNowMs(645_000L, intendedPaused = false)
        assertTrue(
            audioStallDecision(
                msSinceProgress = cappedAt - confirmedAt,
                intendedPaused = false, finished = false,
                positionMs = 0L, durationMs = 368_640L,
                msSinceAnyProgress = 1_000,
                msSinceConfirm = cappedAt - confirmedAt,
                positionAdvanceSinceConfirmMs = 0L
            )
        )
        // A second pause shifts again; pauses accumulate.
        clock.effectiveNowMs(645_000L, intendedPaused = true)
        val resumedAgain =
            clock.effectiveNowMs(900_000L, intendedPaused = false)
        assertEquals(cappedAt, resumedAgain)
        // Paused from the very start: nothing counts until play.
        val held = AudioWatchdogClock()
        val heldStart = held.effectiveNowMs(0L, intendedPaused = true)
        assertEquals(
            heldStart,
            held.effectiveNowMs(600_000L, intendedPaused = false)
        )
    }

    @Test
    fun `same file twice in queue dedupes, distinct copies stay`() {
        val items = listOf(
            AudioQueueItem("a", "LIFE.mp3"),
            AudioQueueItem("b", "LIFE.mp3"),
            AudioQueueItem("a", "LIFE.mp3"),
            AudioQueueItem("c", "Other.mp3")
        )
        val (deduped, start) = dedupeAudioQueue(items, startIndex = 2)
        assertEquals(listOf("a", "b", "c"), deduped.map { it.fileId })
        assertEquals(0, start)
        val (same, sameStart) = dedupeAudioQueue(items.take(2), 1)
        assertEquals(2, same.size)
        assertEquals(1, sameStart)
    }
}
