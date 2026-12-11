package com.drdisagree.teledrive.core.media

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Live truth about thumbnail generation, published by the queue
 * worker and read by the queue screen (field test B8: the queue
 * showed no current file, no done count, no speed — "just for
 * showcase"). One process-wide holder: the worker is a singleton
 * and the screen must see the same session the worker is running.
 *
 * A "session" starts at the first job after idle and keeps its
 * done/failed counts until the queue drains, so the screen can say
 * "184 done this session · 343 left" instead of leaving the user
 * to wonder why 527 added became 343 in the queue.
 */
object ThumbnailQueueProgress {

    data class Snapshot(
        val currentFileId: String? = null,
        val sessionDone: Int = 0,
        val sessionFailed: Int = 0,
        val sessionStartedAt: Long = 0L,
        val lastFinishedAt: Long = 0L,
        val running: Boolean = false
    ) {
        /** Measured rate for this session; null until one finishes. */
        fun perMinute(now: Long): Double? {
            val finished = sessionDone + sessionFailed
            val elapsed = (if (running) now else lastFinishedAt) - sessionStartedAt
            return if (finished <= 0 || elapsed <= 0) {
                null
            } else {
                finished * 60_000.0 / elapsed
            }
        }
    }

    private val _state = MutableStateFlow(Snapshot())
    val state: StateFlow<Snapshot> = _state.asStateFlow()

    fun begin(fileId: String, now: Long) {
        _state.update { current ->
            if (current.running) {
                current.copy(currentFileId = fileId)
            } else {
                Snapshot(
                    currentFileId = fileId,
                    sessionStartedAt = now,
                    running = true
                )
            }
        }
    }

    fun succeeded(now: Long) {
        _state.update {
            it.copy(
                currentFileId = null,
                sessionDone = it.sessionDone + 1,
                lastFinishedAt = now
            )
        }
    }

    fun failed(now: Long) {
        _state.update {
            it.copy(
                currentFileId = null,
                sessionFailed = it.sessionFailed + 1,
                lastFinishedAt = now
            )
        }
    }

    /** Queue drained or paused: keep the session counts on screen. */
    fun idle() {
        _state.update { it.copy(currentFileId = null, running = false) }
    }

    fun resetForTest() {
        _state.value = Snapshot()
    }
}
