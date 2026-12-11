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
}
