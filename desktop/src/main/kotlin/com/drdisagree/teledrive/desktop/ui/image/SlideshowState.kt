package com.drdisagree.teledrive.desktop.ui.image

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.random.Random

/**
 * The image viewer's slideshow, as a pure state machine: play/pause, the
 * interval, loop and shuffle, and which index comes next. The composable owns
 * the timer; this owns the decisions, so the behaviour is unit-testable —
 * including the rule that any user interaction pauses the show.
 */
class SlideshowState(
    private val randomIndex: (boundExclusive: Int) -> Int = { bound -> Random.nextInt(bound) }
) {

    var playing: Boolean by mutableStateOf(false)
        private set

    var intervalMs: Long by mutableLongStateOf(DEFAULT_INTERVAL_MS)
        private set

    var loop: Boolean by mutableStateOf(true)

    var shuffle: Boolean by mutableStateOf(false)

    fun setInterval(valueMs: Long) {
        intervalMs = valueMs.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS)
    }

    fun play() {
        playing = true
    }

    fun pause() {
        playing = false
    }

    fun toggle() {
        playing = !playing
    }

    /** Any manual navigation, zoom, click or key press stops the show. */
    fun onUserInteraction() {
        if (playing) playing = false
    }

    /**
     * The index to advance to from [current] in a scope of [count] images, or
     * null when the show is over (last image, no loop) — the caller then stops
     * the timer and leaves the last image on screen.
     */
    fun nextIndex(current: Int, count: Int): Int? {
        if (count <= 0) return null
        if (count == 1) return if (loop) current else null
        if (shuffle) {
            var next = randomIndex(count)
            var guard = 0
            while (next == current && guard++ < MAX_SHUFFLE_TRIES) {
                next = randomIndex(count)
            }
            return if (next == current) (current + 1) % count else next
        }
        val next = current + 1
        return when {
            next < count -> next
            loop -> 0
            else -> null
        }
    }

    companion object {
        const val DEFAULT_INTERVAL_MS = 3_000L
        const val MIN_INTERVAL_MS = 500L
        const val MAX_INTERVAL_MS = 60_000L

        /** The intervals the viewer's menu offers, in milliseconds. */
        val INTERVAL_CHOICES_MS = listOf(1_000L, 2_000L, 3_000L, 5_000L, 10_000L)

        private const val MAX_SHUFFLE_TRIES = 8
    }
}
