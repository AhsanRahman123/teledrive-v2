package com.drdisagree.teledrive.desktop.media.player.mpv

import kotlin.random.Random

/** The player's repeat state; Repeat one and Repeat all are distinct,
 *  visibly different states (spec Part 6.2), never one blurred "loop". */
internal enum class RepeatMode { OFF, ALL, ONE }

/**
 * Decides what plays when a track ends, for the player's queue: the six
 * TeleDrive features CloudStream lacks include Shuffle and Repeat all/one,
 * and their end-of-track behaviour is pure logic, pinned by tests.
 *
 * [onEnded] returns the index to load next, or null to stop. Shuffle is
 * a precomputed permutation, not a fresh draw at each track end: the
 * queue panel can show the upcoming order truthfully, and toggling
 * shuffle reshuffles only what is upcoming — the current track is never
 * disturbed. The permutation plays every other track once before any
 * repeat; with repeat-all it reshuffles and continues.
 */
internal class PlaybackOrder(
    val size: Int,
    private val random: Random = Random.Default
) {

    var repeatMode: RepeatMode = RepeatMode.OFF

    var shuffle: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            shuffleQueue.clear()
            shuffleAnchor = -1
        }

    /** Upcoming shuffled indices, in the order they will play. */
    private val shuffleQueue = ArrayDeque<Int>()

    /** The index the current permutation was built around. */
    private var shuffleAnchor = -1

    private fun ensureShuffleQueue(currentIndex: Int) {
        // Built once per cycle: an empty queue with an anchor is an
        // exhausted cycle, not a missing one.
        if (shuffleAnchor != -1) return
        shuffleAnchor = currentIndex
        shuffleQueue.clear()
        shuffleQueue.addAll(
            (0 until size).filter { it != currentIndex }.shuffled(random)
        )
    }

    /**
     * The order the queue panel should show: current first, then what
     * will actually play next. Sequential mode is the natural order
     * from the current track; shuffle mode is the live permutation.
     */
    fun upcomingOrder(currentIndex: Int): List<Int> {
        if (size <= 0) return emptyList()
        if (!shuffle) {
            return (currentIndex until size).toList() +
                (0 until currentIndex).toList()
        }
        ensureShuffleQueue(currentIndex)
        return listOf(currentIndex) + shuffleQueue.toList()
    }

    fun onEnded(currentIndex: Int): Int? {
        if (size <= 0) return null
        if (repeatMode == RepeatMode.ONE) return currentIndex
        if (shuffle) {
            if (size == 1) {
                return if (repeatMode == RepeatMode.ALL) currentIndex else null
            }
            ensureShuffleQueue(currentIndex)
            if (shuffleQueue.isNotEmpty()) return shuffleQueue.removeFirst()
            if (repeatMode != RepeatMode.ALL) return null
            // Exhausted under repeat-all: reshuffle around the track
            // that just finished, so it cannot immediately repeat.
            shuffleAnchor = -1
            ensureShuffleQueue(currentIndex)
            return shuffleQueue.removeFirstOrNull()
        }
        val next = currentIndex + 1
        return when {
            next < size -> next
            repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }

    /** Manual next (user pressed next): repeat-one does not trap it, and
     *  shuffle follows the same permutation the panel shows. */
    fun onNext(currentIndex: Int): Int? {
        if (size <= 0) return null
        if (shuffle && size > 1) {
            ensureShuffleQueue(currentIndex)
            if (shuffleQueue.isNotEmpty()) return shuffleQueue.removeFirst()
            if (repeatMode != RepeatMode.ALL) return null
            shuffleAnchor = -1
            ensureShuffleQueue(currentIndex)
            return shuffleQueue.removeFirstOrNull()
        }
        val next = currentIndex + 1
        return when {
            next < size -> next
            repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }

    /** What [onNext] would return, without consuming it — for button
     *  enabled states. */
    fun onNextPeek(currentIndex: Int): Int? {
        if (size <= 0) return null
        if (shuffle && size > 1) {
            ensureShuffleQueue(currentIndex)
            if (shuffleQueue.isNotEmpty()) return shuffleQueue.first()
            return if (repeatMode == RepeatMode.ALL) {
                (0 until size).firstOrNull { it != currentIndex }
            } else {
                null
            }
        }
        val next = currentIndex + 1
        return when {
            next < size -> next
            repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }

    fun onPrevious(currentIndex: Int): Int? {
        if (size <= 0) return null
        val previous = currentIndex - 1
        return when {
            previous >= 0 -> previous
            repeatMode == RepeatMode.ALL -> size - 1
            else -> null
        }
    }

    /** The user jumped straight to [index] (queue panel): it leaves the
     *  upcoming permutation so it cannot play twice in one cycle. */
    fun onManualJump(index: Int) {
        shuffleQueue.remove(index)
    }

    fun resetShuffleHistory() {
        shuffleQueue.clear()
        shuffleAnchor = -1
    }
}
