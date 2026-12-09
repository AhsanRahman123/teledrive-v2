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
 * [onEnded] returns the index to load next, or null to stop. Shuffle draws
 * without repeating the current track until the queue has been exhausted,
 * then reshuffles — the standard modern-player behaviour.
 */
internal class PlaybackOrder(
    val size: Int,
    private val random: Random = Random.Default
) {

    var repeatMode: RepeatMode = RepeatMode.OFF
    var shuffle: Boolean = false

    private val playedInShuffle = mutableSetOf<Int>()

    fun onEnded(currentIndex: Int): Int? {
        if (size <= 0) return null
        if (repeatMode == RepeatMode.ONE) return currentIndex
        if (shuffle) {
            playedInShuffle += currentIndex
            val remaining = (0 until size).filter { it !in playedInShuffle }
            if (remaining.isNotEmpty()) return remaining.random(random)
            playedInShuffle.clear()
            if (repeatMode != RepeatMode.ALL && size > 1) return null
            if (size == 1) return currentIndex
            return (0 until size).filter { it != currentIndex }.random(random)
        }
        val next = currentIndex + 1
        return when {
            next < size -> next
            repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }

    /** Manual next (user pressed next): repeat-one does not trap it. */
    fun onNext(currentIndex: Int): Int? {
        if (size <= 0) return null
        if (shuffle && size > 1) {
            val others = (0 until size).filter { it != currentIndex }
            return others.random(random)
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

    fun resetShuffleHistory() {
        playedInShuffle.clear()
    }
}
