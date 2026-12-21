package com.drdisagree.teledrive.desktop.media.player.mpv

import kotlin.random.Random

/** The player's repeat state; Repeat one and Repeat all are distinct,
 *  visibly different states (spec Part 6.2), never one blurred "loop". */
internal enum class RepeatMode { OFF, ALL, ONE }

/**
 * Decides what plays when a track ends, for the player's queue: the six
 * TeleDrive features include Shuffle and Repeat all/one,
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
            // History belongs to the old mode/cycle (G8): W
            // after a shuffle re-toggle must not return to a
            // track from before the toggle.
            history.clear()
        }

    /** Upcoming shuffled indices, in the order they will play. */
    private val shuffleQueue = ArrayDeque<Int>()

    /** The index the current permutation was built around. */
    private var shuffleAnchor = -1

    /**
     * Tracks actually played before the current one, most recent
     * last (2.1.10): shuffle "previous" must walk back through
     * what really played — sequential index-1 after a shuffled
     * next landed on a song that never played before it, so
     * E-then-W did not return. Recorded by [commitAdvance] (the
     * one consuming step every real advance passes through) and
     * unwound by [commitPrevious]. A manual jump / queue rebuild
     * clears it: indices no longer mean the same songs.
     */
    private val history = ArrayDeque<Int>()

    private fun recordHistory(index: Int) {
        if (index !in 0 until size) return
        if (history.lastOrNull() == index) return
        history.addLast(index)
        while (history.size > MAX_HISTORY) history.removeFirst()
    }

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

    /**
     * What would play when [currentIndex] ends, WITHOUT consuming it
     * (2.1.9): preload/refresh paths call this repeatedly and must be
     * idempotent — consuming here silently removed tracks from the
     * shuffle cycle that then never played (streamed songs preload
     * to null, so the consumed head was simply lost). The one real
     * advance commits via [commitAdvance] (or [onEnded]/[onNext],
     * which peek+commit together). At an exhausted repeat-all
     * boundary the peek returns a deterministic candidate and does
     * NOT reshuffle; the reshuffle happens on commit, around that
     * candidate, so the peeked track is the one that plays.
     */
    fun peekEnded(currentIndex: Int): Int? {
        if (size <= 0) return null
        if (repeatMode == RepeatMode.ONE) return currentIndex
        return peekNextInternal(currentIndex)
    }

    /** What manual next would play, without consuming it. Repeat-one
     *  does not trap a manual next. */
    fun onNextPeek(currentIndex: Int): Int? {
        if (size <= 0) return null
        return peekNextInternal(currentIndex)
    }

    private fun peekNextInternal(currentIndex: Int): Int? {
        if (shuffle) {
            if (size == 1) {
                return if (repeatMode == RepeatMode.ALL) currentIndex else null
            }
            ensureShuffleQueue(currentIndex)
            if (shuffleQueue.isNotEmpty()) return shuffleQueue.first()
            if (repeatMode != RepeatMode.ALL) return null
            // Exhausted + repeat-all: deterministic candidate, no
            // reshuffle on peek.
            return (0 until size).firstOrNull { it != currentIndex }
        }
        val next = currentIndex + 1
        return when {
            next < size -> next
            repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }

    /**
     * The one consuming step: the advance to [targetIndex] from
     * [currentIndex] is really happening (gapless advance, manual
     * next into the preloaded entry, end-of-track load, failed-load
     * skip). Removes the target from the permutation exactly once;
     * at a repeat-all boundary it first builds the new cycle around
     * the finishing track, then removes the peeked candidate from
     * it, so the rest of the new cycle stays a full permutation.
     * Sequential/repeat-one advances have nothing to consume.
     */
    fun commitAdvance(currentIndex: Int, targetIndex: Int) {
        if (targetIndex == currentIndex) return
        recordHistory(currentIndex)
        if (!shuffle || size <= 1) return
        ensureShuffleQueue(currentIndex)
        if (shuffleQueue.remove(targetIndex)) return
        if (shuffleQueue.isEmpty() && repeatMode == RepeatMode.ALL) {
            shuffleAnchor = -1
            ensureShuffleQueue(currentIndex)
            shuffleQueue.remove(targetIndex)
        }
    }

    fun onEnded(currentIndex: Int): Int? {
        val target = peekEnded(currentIndex) ?: return null
        commitAdvance(currentIndex, target)
        return target
    }

    /** Manual next (user pressed next): repeat-one does not trap it, and
     *  shuffle follows the same permutation the panel shows. */
    fun onNext(currentIndex: Int): Int? {
        val target = onNextPeek(currentIndex) ?: return null
        commitAdvance(currentIndex, target)
        return target
    }

    /**
     * What "previous" would play, without consuming anything
     * (callers peek for has-previous). In shuffle it is the
     * track that actually played before this one; with no
     * history yet (shuffle just toggled on, or a manual jump)
     * it falls back to the sequential neighbour. Sequential
     * mode is unchanged: index-1, wrapping only under
     * repeat-all, null at the first track otherwise.
     */
    fun onPrevious(currentIndex: Int): Int? {
        if (size <= 0) return null
        if (shuffle) {
            val played = history.lastOrNull { it != currentIndex }
            if (played != null) return played
        }
        val previous = currentIndex - 1
        return when {
            previous >= 0 -> previous
            repeatMode == RepeatMode.ALL -> size - 1
            else -> null
        }
    }

    /**
     * The consuming half of "previous": the move from
     * [currentIndex] back to [targetIndex] is really happening.
     * Unwinds the history entry it came from and, in shuffle,
     * puts [currentIndex] back at the head of the permutation
     * so the next "next" returns to it — W and E are exact
     * reverses of each other. Sequential mode needs neither:
     * next from index-1 is the current track already.
     */
    fun commitPrevious(currentIndex: Int, targetIndex: Int) {
        if (history.lastOrNull() == targetIndex) history.removeLast()
        if (!shuffle || size <= 1 || targetIndex == currentIndex) return
        // No cycle built yet (previous was the sequential
        // fallback): build the full permutation around the
        // target first, or the queue would hold only the track
        // being returned to and lose the rest of the cycle.
        if (shuffleAnchor == -1) ensureShuffleQueue(targetIndex)
        // The target is current now: at a repeat-cycle boundary
        // it can still sit in the new cycle's queue and would
        // play twice in one cycle (G8).
        shuffleQueue.remove(targetIndex)
        shuffleQueue.remove(currentIndex)
        shuffleQueue.addFirst(currentIndex)
    }

    /** The user jumped straight to [index] (queue panel): it leaves the
     *  upcoming permutation so it cannot play twice in one cycle. */
    fun onManualJump(index: Int) {
        shuffleQueue.remove(index)
        // A jump starts a new context (G8): W after a queue
        // jump falls back to the sequential neighbour, never
        // to a track from before the jump.
        history.clear()
    }

    fun resetShuffleHistory() {
        shuffleQueue.clear()
        shuffleAnchor = -1
        history.clear()
    }

    private companion object {
        const val MAX_HISTORY = 1024
    }
}
