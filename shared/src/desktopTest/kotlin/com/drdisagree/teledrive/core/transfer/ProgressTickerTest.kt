package com.drdisagree.teledrive.core.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Honest speed (field test problem 22): a resumed download reports
 * progress starting from the bytes already on disk. The first tick
 * must become the baseline, not a one-second speed spike of the
 * whole resumed amount.
 */
class ProgressTickerTest {

    @Test
    fun `first tick after resume is a baseline, not a spike`() {
        val ticker = ProgressTicker()
        ticker.start(0, 0)
        // Resumed at 500 MB already transferred.
        assertNull(ticker.tick(500_000_000, 1_500))
        val speed = ticker.tick(503_000_000, 2_500)
        assertEquals(3_000_000L, speed)
    }

    @Test
    fun `steady progress measures bytes per second`() {
        val ticker = ProgressTicker()
        ticker.start(0, 0)
        assertNull(ticker.tick(0, 100))
        val speed = ticker.tick(2_000_000, 1_100)
        assertTrue(speed != null && speed in 1_900_000..2_100_000)
    }

    @Test
    fun `stalled progress decays toward zero, never negative`() {
        val ticker = ProgressTicker()
        ticker.start(0, 0)
        ticker.tick(0, 100)
        ticker.tick(4_000_000, 1_100)
        var speed = Long.MAX_VALUE
        var now = 2_100L
        repeat(12) {
            speed = ticker.tick(4_000_000, now) ?: speed
            now += 1_000
        }
        assertTrue(speed in 0..50_000)
    }

    @Test
    fun `speed hard-zeros after two idle intervals, never a ghost`() {
        // 2.1.2 upload: bytes froze for minutes while 11 MB/s
        // stayed on screen.
        val ticker = ProgressTicker()
        ticker.start(0, 0)
        ticker.tick(0, 100)
        val live = ticker.tick(12_000_000, 1_100)
        assertTrue(live != null && live > 0)
        ticker.tick(12_000_000, 2_100)
        val stopped = ticker.tick(12_000_000, 3_100)
        assertEquals(0L, stopped)
        assertEquals(0L, ticker.currentSpeed)
        // Movement again measures from the frozen point.
        val resumed = ticker.tick(15_000_000, 4_100)
        assertTrue(resumed != null && resumed > 0)
    }

    @Test
    fun `progress writes are throttled, first lands at once`() {
        // A database write per TDLib progress event invalidated
        // the shell's queries many times a second and flickered
        // the Appearance page during uploads (2.1.6).
        val gate = ProgressWriteGate(intervalMs = 250)
        assertTrue(gate.shouldWrite(0))
        assertFalse(gate.shouldWrite(10))
        assertFalse(gate.shouldWrite(249))
        assertTrue(gate.shouldWrite(250))
        assertFalse(gate.shouldWrite(300))
        assertTrue(gate.shouldWrite(1_000))
    }
}
