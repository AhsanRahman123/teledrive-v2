package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_MAX_LOAD_RETRIES
import com.drdisagree.teledrive.desktop.media.player.audio.AUDIO_STALL_TIMEOUT_MS
import com.drdisagree.teledrive.desktop.media.player.audio.AudioLoadFailureKind
import com.drdisagree.teledrive.desktop.media.player.audio.AudioLoadRecoveryAction
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.media.player.audio.AudioSwitchOutcome
import com.drdisagree.teledrive.desktop.media.player.audio.audioLoadErrorMessage
import com.drdisagree.teledrive.desktop.media.player.audio.audioLoadRecoveryDecision
import com.drdisagree.teledrive.desktop.media.player.audio.audioStallAttempt
import com.drdisagree.teledrive.desktop.media.player.audio.audioStallDecision
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Song stuck on "Loading… 0:00" with lyrics loaded (2.1.10):
 * the watchdog was armed only after the load was issued, so a
 * hanging resolve — and a cache-starved stall after
 * confirmation — wedged forever. Recovery is a bounded state
 * machine: fresh-resolve retries of the same song, then a
 * plain error with Retry / Skip. Pinned pure, plus the
 * service error state end to end (engine absent here, which
 * is itself one named failure kind).
 */
class Slice2110LoadRecoveryTest {

    // -- The recovery state machine. --

    @Test
    fun `resolve failure retries fresh then shows the error`() {
        var attempt = 1
        val actions = mutableListOf<AudioLoadRecoveryAction>()
        while (true) {
            val action = audioLoadRecoveryDecision(
                attempt, AudioLoadFailureKind.RESOLVE_FAILED
            )
            actions += action
            if (action == AudioLoadRecoveryAction.SHOW_ERROR) break
            attempt++
        }
        // First try + bounded fresh retries, then the card.
        assertEquals(AUDIO_MAX_LOAD_RETRIES + 1, attempt)
        assertEquals(
            listOf(
                AudioLoadRecoveryAction.RETRY_FRESH,
                AudioLoadRecoveryAction.RETRY_FRESH,
                AudioLoadRecoveryAction.SHOW_ERROR
            ),
            actions
        )
    }

    @Test
    fun `load timeout and stall retry the same bounded way`() {
        for (kind in listOf(
            AudioLoadFailureKind.LOAD_TIMEOUT,
            AudioLoadFailureKind.STALLED
        )) {
            assertEquals(
                AudioLoadRecoveryAction.RETRY_FRESH,
                audioLoadRecoveryDecision(1, kind)
            )
            assertEquals(
                AudioLoadRecoveryAction.RETRY_FRESH,
                audioLoadRecoveryDecision(AUDIO_MAX_LOAD_RETRIES, kind)
            )
            assertEquals(
                AudioLoadRecoveryAction.SHOW_ERROR,
                audioLoadRecoveryDecision(
                    AUDIO_MAX_LOAD_RETRIES + 1, kind
                )
            )
        }
    }

    @Test
    fun `retry success ends the machine with no error`() {
        // Attempt 1 fails, the fresh attempt 2 lands: the
        // machine never reaches SHOW_ERROR and no error state
        // is published for a song that recovered.
        val outcomes = listOf(false, true)
        var attempt = 1
        var shownError = false
        for (landed in outcomes) {
            if (landed) break
            if (audioLoadRecoveryDecision(
                    attempt, AudioLoadFailureKind.RESOLVE_FAILED
                ) == AudioLoadRecoveryAction.SHOW_ERROR
            ) {
                shownError = true
                break
            }
            attempt++
        }
        assertEquals(2, attempt)
        assertFalse(shownError)
    }

    @Test
    fun `missing engine or resolver shows the error at once`() {
        for (kind in listOf(
            AudioLoadFailureKind.ENGINE_UNAVAILABLE,
            AudioLoadFailureKind.NO_RESOLVER
        )) {
            assertEquals(
                AudioLoadRecoveryAction.SHOW_ERROR,
                audioLoadRecoveryDecision(1, kind)
            )
        }
    }

    @Test
    fun `error words are plain and name the song`() {
        val message = audioLoadErrorMessage(
            "LIFE 2025-06-29 03.26.42.mp3",
            AudioLoadFailureKind.RESOLVE_FAILED
        )
        assertTrue(message.contains("LIFE 2025-06-29"))
        assertTrue(message.contains("could not be loaded"))
        assertTrue(message.contains("try again"))
        assertTrue(message.contains("skip"))
    }

    // -- Stall detection after confirmation. --

    @Test
    fun `cache starved stall at zero fails after the timeout`() {
        assertFalse(
            audioStallDecision(
                msSinceProgress = AUDIO_STALL_TIMEOUT_MS - 1,
                intendedPaused = false, finished = false,
                positionMs = 0L, durationMs = 180_000L
            )
        )
        assertTrue(
            audioStallDecision(
                msSinceProgress = AUDIO_STALL_TIMEOUT_MS,
                intendedPaused = false, finished = false,
                positionMs = 0L, durationMs = 180_000L
            )
        )
    }

    @Test
    fun `user pause finished and track end never stall-fail`() {
        assertFalse(
            audioStallDecision(
                msSinceProgress = AUDIO_STALL_TIMEOUT_MS * 4,
                intendedPaused = true, finished = false,
                positionMs = 0L, durationMs = 180_000L
            )
        )
        assertFalse(
            audioStallDecision(
                msSinceProgress = AUDIO_STALL_TIMEOUT_MS * 4,
                intendedPaused = false, finished = true,
                positionMs = 0L, durationMs = 180_000L
            )
        )
        // Near the end the ended handler owns the transition.
        assertFalse(
            audioStallDecision(
                msSinceProgress = AUDIO_STALL_TIMEOUT_MS * 4,
                intendedPaused = false, finished = false,
                positionMs = 179_500L, durationMs = 180_000L
            )
        )
    }

    // -- Service error state: error card doors. --

    private fun item(id: String) =
        AudioQueueItem(id, "Artist - $id.mp3", 180_000L)

    private fun awaitError(
        service: AudioPlaybackService
    ) = runBlocking {
        val deadline = System.currentTimeMillis() + 5_000L
        while (service.session.value.loadError == null &&
            System.currentTimeMillis() < deadline
        ) {
            delay(25)
        }
        service.session.value.loadError
    }

    @Test
    fun `unloadable song lands on the error state not loading`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(listOf("a", "b").map(::item), 0)
        val error = awaitError(service)
        assertNotNull("failure must surface, never wedge", error)
        assertEquals("a", error!!.fileId)
        assertTrue(error.hasNext)
        assertTrue(service.session.value.finished)
        // No false "Couldn't play — skipping" word: retries are
        // silent and only the error card speaks (2.1.10 video:
        // that notice fired on tracks that then played).
        assertEquals(null, service.notice.value)
    }

    @Test
    fun `rapid next previous twenty tracks no stale failure`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(
            (1..24).map { item("s$it") }, 0
        )
        repeat(20) { service.next() }
        repeat(20) { service.previous() }
        val error = awaitError(service)
        // Whatever error stands belongs to the song now current;
        // a stale generation's failure never lands on it.
        assertTrue(
            error == null ||
                error.fileId ==
                service.session.value.currentItem?.fileId
        )
        assertNotNull(service.session.value.currentItem)
    }

    @Test
    fun `retry clears the error and tries the same song again`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(listOf("a", "b").map(::item), 0)
        assertNotNull(awaitError(service))
        val generationBefore = service.session.value.generation
        assertTrue(service.retryFailedTrack())
        // Same song, new identity, error cleared for the attempt
        // (it returns here only because the engine is absent).
        assertEquals("a", service.session.value.currentItem?.fileId)
        assertTrue(
            service.session.value.generation > generationBefore
        )
        assertNotNull(awaitError(service))
        assertEquals(
            "a", service.session.value.loadError?.fileId
        )
    }

    @Test
    fun `skip leaves the bad track and shuffle does not wedge`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(
            listOf("a", "b", "c", "d").map(::item), 0
        )
        service.setShuffle(true)
        assertNotNull(awaitError(service))
        assertEquals(
            AudioSwitchOutcome.SWITCHED, service.skipFailedTrack()
        )
        val landed = service.session.value.currentItem?.fileId
        assertTrue(landed != null && landed != "a")
        // The next track gets its own bounded attempts / error;
        // the queue is never wedged on the bad one.
        val nextError = awaitError(service)
        assertEquals(landed, nextError?.fileId)
    }

    @Test
    fun `last song error offers retry without a next`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(listOf("a").map(::item), 0)
        val error = awaitError(service)
        assertNotNull(error)
        assertFalse(error!!.hasNext)
        assertEquals(
            AudioSwitchOutcome.QUEUE_END, service.skipFailedTrack()
        )
        // Still on the error card, Retry still available.
        assertNotNull(service.session.value.loadError)
        assertTrue(service.retryFailedTrack())
    }

    @Test
    fun `stall after sustained progress resets attempts`() {
        // Played 3 minutes, then stalled: fresh bounded attempts,
        // not the original load attempt toward the error card.
        assertEquals(1, audioStallAttempt(3, 180_000L))
        assertEquals(1, audioStallAttempt(2, 30_000L))
        assertEquals(3, audioStallAttempt(3, 29_999L))
        assertEquals(2, audioStallAttempt(2, 0L))
    }
}
