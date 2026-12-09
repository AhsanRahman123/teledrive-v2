package com.drdisagree.teledrive.desktop.viewer

/**
 * Frame-budget instrumentation for the desktop shell (spec Part 1: measurement discipline —
 * later phases measure instead of guessing; the capability audit found no frame-budget
 * instrumentation anywhere in the base).
 *
 * The monitor is a plain recorder: the shell's frame loop feeds it every frame's duration
 * via [recordFrame], and it keeps totals, long-frame counts and a bounded ring of the most
 * recent long frames. [snapshot] is the diagnostics surface — a future settings/diagnostics
 * screen reads it from here; very long frames are also reported through [onVeryLongFrame]
 * as they happen (wired to the app log in `Main`).
 */
class FrameBudgetMonitor(
    private val longFrameThresholdNanos: Long = DEFAULT_LONG_FRAME_NANOS,
    private val veryLongFrameThresholdNanos: Long = DEFAULT_VERY_LONG_FRAME_NANOS,
    private val ringCapacity: Int = DEFAULT_RING_CAPACITY,
    private val onVeryLongFrame: (Long) -> Unit = {}
) {

    data class Snapshot(
        val totalFrames: Long,
        val longFrames: Long,
        val veryLongFrames: Long,
        val worstFrameNanos: Long,
        /** Durations of the most recent long frames, oldest first, capped at the ring size. */
        val recentLongFrameNanos: List<Long>
    ) {
        val longFrameRatio: Double
            get() = if (totalFrames == 0L) 0.0 else longFrames.toDouble() / totalFrames
    }

    private val lock = Any()
    private var totalFrames = 0L
    private var longFrames = 0L
    private var veryLongFrames = 0L
    private var worstFrameNanos = 0L
    private val ring = ArrayDeque<Long>()

    fun recordFrame(durationNanos: Long) {
        if (durationNanos < 0) return
        var veryLong = false
        synchronized(lock) {
            totalFrames++
            if (durationNanos > worstFrameNanos) worstFrameNanos = durationNanos
            if (durationNanos > longFrameThresholdNanos) {
                longFrames++
                ring.addLast(durationNanos)
                while (ring.size > ringCapacity) ring.removeFirst()
                if (durationNanos > veryLongFrameThresholdNanos) {
                    veryLongFrames++
                    veryLong = true
                }
            }
        }
        if (veryLong) onVeryLongFrame(durationNanos)
    }

    fun snapshot(): Snapshot = synchronized(lock) {
        Snapshot(
            totalFrames = totalFrames,
            longFrames = longFrames,
            veryLongFrames = veryLongFrames,
            worstFrameNanos = worstFrameNanos,
            recentLongFrameNanos = ring.toList()
        )
    }

    fun reset() {
        synchronized(lock) {
            totalFrames = 0
            longFrames = 0
            veryLongFrames = 0
            worstFrameNanos = 0
            ring.clear()
        }
    }

    companion object {
        /** ~2 missed frames at 60 Hz: beyond this a frame is visible judder. */
        const val DEFAULT_LONG_FRAME_NANOS: Long = 33_400_000L

        /** ~6 missed frames: a hitch a user feels as a freeze. */
        const val DEFAULT_VERY_LONG_FRAME_NANOS: Long = 100_000_000L

        const val DEFAULT_RING_CAPACITY: Int = 120
    }
}
