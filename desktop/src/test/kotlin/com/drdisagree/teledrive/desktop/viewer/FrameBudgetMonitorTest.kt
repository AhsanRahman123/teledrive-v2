package com.drdisagree.teledrive.desktop.viewer

import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameBudgetMonitorTest {

    private val ms = 1_000_000L

    @Test
    fun `frames under the threshold count only as frames`() {
        val monitor = FrameBudgetMonitor()
        repeat(100) { monitor.recordFrame(8 * ms) }
        val snapshot = monitor.snapshot()
        assertEquals(100, snapshot.totalFrames)
        assertEquals(0, snapshot.longFrames)
        assertEquals(0, snapshot.veryLongFrames)
        assertEquals(8 * ms, snapshot.worstFrameNanos)
        assertTrue(snapshot.recentLongFrameNanos.isEmpty())
    }

    @Test
    fun `long and very long frames are counted and the worst is kept`() {
        val veryLongCalls = AtomicInteger(0)
        val monitor = FrameBudgetMonitor(onVeryLongFrame = { veryLongCalls.incrementAndGet() })
        monitor.recordFrame(50 * ms)
        monitor.recordFrame(150 * ms)
        monitor.recordFrame(90 * ms)
        val snapshot = monitor.snapshot()
        assertEquals(3, snapshot.totalFrames)
        assertEquals(3, snapshot.longFrames)
        assertEquals(1, snapshot.veryLongFrames)
        assertEquals(150 * ms, snapshot.worstFrameNanos)
        assertEquals(listOf(50 * ms, 150 * ms, 90 * ms), snapshot.recentLongFrameNanos)
        assertEquals(1, veryLongCalls.get())
    }

    @Test
    fun `the long-frame ring is bounded at its capacity`() {
        val monitor = FrameBudgetMonitor(ringCapacity = 4)
        repeat(10) { monitor.recordFrame(50 * ms) }
        val snapshot = monitor.snapshot()
        assertEquals(10, snapshot.longFrames)
        assertEquals(4, snapshot.recentLongFrameNanos.size)
    }

    @Test
    fun `negative durations are ignored and reset clears everything`() {
        val monitor = FrameBudgetMonitor()
        monitor.recordFrame(-5)
        monitor.recordFrame(50 * ms)
        monitor.reset()
        val snapshot = monitor.snapshot()
        assertEquals(0, snapshot.totalFrames)
        assertEquals(0, snapshot.longFrames)
        assertEquals(0, snapshot.worstFrameNanos)
    }
}
