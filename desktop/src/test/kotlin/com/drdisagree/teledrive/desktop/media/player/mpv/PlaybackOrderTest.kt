package com.drdisagree.teledrive.desktop.media.player.mpv

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackOrderTest {

    @Test
    fun `sequential play stops at the end with repeat off`() {
        val order = PlaybackOrder(size = 3, random = Random(1))
        assertEquals(1, order.onEnded(0))
        assertEquals(2, order.onEnded(1))
        assertNull(order.onEnded(2))
    }

    @Test
    fun `repeat all wraps to the first track`() {
        val order = PlaybackOrder(size = 3, random = Random(1))
        order.repeatMode = RepeatMode.ALL
        assertEquals(0, order.onEnded(2))
    }

    @Test
    fun `repeat one replays the current track but manual next still moves`() {
        val order = PlaybackOrder(size = 3, random = Random(1))
        order.repeatMode = RepeatMode.ONE
        assertEquals(1, order.onEnded(1))
        assertEquals(2, order.onNext(1))
    }

    @Test
    fun `shuffle never repeats the current track and exhausts the queue first`() {
        val order = PlaybackOrder(size = 4, random = Random(42))
        order.shuffle = true
        val seen = mutableSetOf(0)
        var current = 0
        repeat(3) {
            val next = order.onEnded(current)
            assertTrue(next != null)
            assertTrue(next != current)
            assertTrue(seen.add(next!!))
            current = next
        }
        // Queue exhausted with repeat off: playback stops.
        assertNull(order.onEnded(current))
    }

    @Test
    fun `shuffle with repeat all reshuffles instead of stopping`() {
        val order = PlaybackOrder(size = 2, random = Random(7))
        order.shuffle = true
        order.repeatMode = RepeatMode.ALL
        val first = order.onEnded(0)
        assertEquals(1, first)
        val second = order.onEnded(1)
        assertEquals(0, second)
    }

    @Test
    fun `previous wraps only under repeat all`() {
        val order = PlaybackOrder(size = 3, random = Random(1))
        assertNull(order.onPrevious(0))
        assertEquals(1, order.onPrevious(2))
        order.repeatMode = RepeatMode.ALL
        assertEquals(2, order.onPrevious(0))
    }

    @Test
    fun `upcoming order shows the shuffle permutation truthfully`() {
        val order = PlaybackOrder(size = 5, random = Random(3))
        order.shuffle = true
        val upcoming = order.upcomingOrder(0)
        assertEquals(0, upcoming.first())
        assertEquals((0 until 5).toSet(), upcoming.toSet())
        // What the panel showed is what actually plays next.
        assertEquals(upcoming[1], order.onNext(0))
        assertEquals(upcoming[2], order.onEnded(upcoming[1]))
    }

    @Test
    fun `manual jump leaves the shuffle permutation`() {
        val order = PlaybackOrder(size = 4, random = Random(5))
        order.shuffle = true
        val upcoming = order.upcomingOrder(0)
        order.onManualJump(upcoming[2])
        val after = order.upcomingOrder(0)
        assertTrue(upcoming[2] !in after.drop(1))
    }

    @Test
    fun `next peek does not consume the shuffle queue`() {
        val order = PlaybackOrder(size = 4, random = Random(9))
        order.shuffle = true
        val peeked = order.onNextPeek(0)
        assertEquals(peeked, order.onNextPeek(0))
        assertEquals(peeked, order.onNext(0))
    }

    @Test
    fun `single item queue replays under repeat all and stops otherwise`() {
        val order = PlaybackOrder(size = 1, random = Random(1))
        assertNull(order.onEnded(0))
        order.repeatMode = RepeatMode.ALL
        assertEquals(0, order.onEnded(0))
    }

    @Test
    fun `ended peek does not consume - preload then advance plays peeked`() {
        // 2.1.9 streamed shape: preload peeks A, resolver answers
        // null, track ends and advances: A must play, not B.
        val order = PlaybackOrder(size = 5, random = Random(11))
        order.shuffle = true
        val peeked = order.peekEnded(0)
        assertEquals(peeked, order.peekEnded(0))
        assertEquals(peeked, order.peekEnded(0))
        assertEquals(peeked, order.onEnded(0))
    }

    @Test
    fun `repeated peeks from refresh paths burn no permutation entries`() {
        val order = PlaybackOrder(size = 6, random = Random(13))
        order.shuffle = true
        val seen = mutableSetOf(0)
        var current = 0
        repeat(5) {
            // Queue edit / shuffle toggle / repeat change refreshes.
            repeat(3) { order.peekEnded(current) }
            val next = order.onNext(current)
            assertTrue(next != null && seen.add(next))
            current = next!!
        }
        assertEquals((0 until 6).toSet(), seen)
        assertNull(order.onEnded(current))
    }

    @Test
    fun `commit advance consumes exactly the peeked track once`() {
        val order = PlaybackOrder(size = 5, random = Random(17))
        order.shuffle = true
        val peeked = order.peekEnded(0)!!
        order.commitAdvance(0, peeked)
        // Next peek is a different, still-unplayed track.
        val after = order.peekEnded(peeked)
        assertTrue(after != null && after != peeked && after != 0)
        assertEquals(after, order.onEnded(peeked))
    }

    @Test
    fun `repeat all boundary peek is deterministic and commit plays it`() {
        val order = PlaybackOrder(size = 4, random = Random(19))
        order.shuffle = true
        order.repeatMode = RepeatMode.ALL
        var current = 0
        val cycle = mutableSetOf(0)
        repeat(3) {
            val next = order.onEnded(current)!!
            assertTrue(cycle.add(next))
            current = next
        }
        // Exhausted: peek twice, same candidate, no reshuffle yet;
        // committing plays exactly that candidate, then the rest
        // of the new cycle is still a full permutation.
        val candidate = order.peekEnded(current)!!
        assertEquals(candidate, order.peekEnded(current))
        assertTrue(candidate != current)
        order.commitAdvance(current, candidate)
        val rest = mutableSetOf(candidate)
        var at = candidate
        repeat(2) {
            val next = order.onEnded(at)!!
            assertTrue(rest.add(next))
            assertTrue(next != current || rest.size == 3)
            at = next
        }
        assertEquals(3, rest.size)
    }

    @Test
    fun `peek ended honours repeat one and sequential order`() {
        val order = PlaybackOrder(size = 3, random = Random(1))
        assertEquals(1, order.peekEnded(0))
        assertEquals(1, order.peekEnded(0))
        order.repeatMode = RepeatMode.ONE
        assertEquals(1, order.peekEnded(1))
        assertEquals(2, order.onNextPeek(1))
    }

    // -- W/E in shuffle (2.1.10): previous walks what played. --

    @Test
    fun `shuffle next then previous returns to the song that played`() {
        val order = PlaybackOrder(size = 6, random = Random(7))
        order.shuffle = true
        val first = 2
        val second = order.onNext(first)!!
        // Sequential index-1 would land elsewhere; previous is
        // the track that actually played before.
        assertEquals(first, order.onPrevious(second))
        order.commitPrevious(second, first)
        // And E after W returns to the song W came from.
        assertEquals(second, order.onNextPeek(first))
        assertEquals(second, order.onNext(first))
        assertEquals(first, order.onPrevious(second))
    }

    @Test
    fun `shuffle previous walks the played history in reverse`() {
        val order = PlaybackOrder(size = 8, random = Random(11))
        order.shuffle = true
        val played = mutableListOf(0)
        repeat(4) { played += order.onNext(played.last())!! }
        var at = played.last()
        for (expected in played.dropLast(1).reversed()) {
            val target = order.onPrevious(at)
            assertEquals(expected, target)
            order.commitPrevious(at, target!!)
            at = target
        }
        // Forward again retraces the same path.
        for (expected in played.drop(1)) {
            val target = order.onNext(at)
            assertEquals(expected, target)
            at = target!!
        }
    }

    @Test
    fun `shuffle previous without history falls back sequentially`() {
        val order = PlaybackOrder(size = 5, random = Random(3))
        order.shuffle = true
        assertEquals(2, order.onPrevious(3))
        assertNull(order.onPrevious(0))
        order.repeatMode = RepeatMode.ALL
        assertEquals(4, order.onPrevious(0))
    }

    @Test
    fun `previous peek consumes nothing`() {
        val order = PlaybackOrder(size = 6, random = Random(5))
        order.shuffle = true
        val second = order.onNext(0)!!
        assertEquals(0, order.onPrevious(second))
        assertEquals(0, order.onPrevious(second))
        // The upcoming permutation is untouched by peeking.
        val upcoming = order.upcomingOrder(second)
        assertEquals(second, upcoming.first())
        assertEquals((0 until 6).toSet(), upcoming.toSet() + 0)
    }

    @Test
    fun `manual jump clears played history`() {
        val order = PlaybackOrder(size = 6, random = Random(9))
        order.shuffle = true
        val second = order.onNext(0)!!
        order.resetShuffleHistory()
        // Back to the sequential fallback, not the stale past.
        val expected = if (second > 0) second - 1 else null
        assertEquals(expected, order.onPrevious(second))
    }

    @Test
    fun `sequential previous and next are exact reverses at the ends`() {
        val order = PlaybackOrder(size = 3, random = Random(1))
        assertNull(order.onPrevious(0))
        assertEquals(1, order.onNext(0))
        assertEquals(0, order.onPrevious(1))
        order.commitPrevious(1, 0)
        assertEquals(1, order.onNext(0))
        assertEquals(2, order.onNext(1))
        assertNull(order.onNext(2))
        assertEquals(1, order.onPrevious(2))
    }

    @Test
    fun `manual jump clears history so previous falls back`() {
        val order = PlaybackOrder(size = 6, random = Random(11))
        order.shuffle = true
        val next = order.onNext(0)!!
        assertEquals(0, order.onPrevious(next))
        order.onManualJump(4)
        // Not the pre-jump track: sequential neighbour of 4.
        assertEquals(3, order.onPrevious(4))
    }

    @Test
    fun `shuffle re-toggle clears history`() {
        val order = PlaybackOrder(size = 6, random = Random(12))
        order.shuffle = true
        val next = order.onNext(0)!!
        assertEquals(0, order.onPrevious(next))
        order.shuffle = false
        order.shuffle = true
        assertEquals(next - 1, order.onPrevious(next))
    }

    @Test
    fun `previous at cycle boundary does not duplicate upcoming`() {
        val order = PlaybackOrder(size = 3, random = Random(13))
        order.shuffle = true
        order.repeatMode = RepeatMode.ALL
        var current = 0
        repeat(3) { current = order.onEnded(current)!! }
        val previous = order.onPrevious(current)!!
        order.commitPrevious(current, previous)
        val upcoming = order.upcomingOrder(previous)
        assertEquals(upcoming.size, upcoming.toSet().size)
        assertEquals(current, order.onNextPeek(previous))
    }
}
