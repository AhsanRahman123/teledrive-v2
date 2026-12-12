package com.drdisagree.teledrive.core.transfer

/**
 * Averages each one-second interval and eases into the last reading, so speed and time left stop
 * jumping.
 *
 * The first progress event after [start] is only a baseline: a resumed
 * transfer reports the bytes already on disk, and counting those as
 * one second of movement would show a huge false speed spike
 * (field test problem 22 — app speed vs Windows speed mismatch).
 */
class ProgressTicker(
    private val intervalMs: Long = INTERVAL_MS,
    private val smoothing: Double = SMOOTHING
) {

    private var lastBytes = 0L
    private var lastTick = 0L
    private var speed = 0L
    private var primed = false
    private var idleIntervals = 0

    /** Last measured speed; 0 once movement has truly stopped. */
    val currentSpeed: Long get() = speed

    fun start(bytes: Long, now: Long) {
        lastBytes = bytes
        lastTick = now
        speed = 0
        primed = false
        idleIntervals = 0
    }

    fun tick(bytes: Long, now: Long): Long? {
        if (!primed) {
            primed = true
            lastBytes = bytes
            lastTick = now
            return null
        }
        val elapsed = now - lastTick
        if (elapsed < intervalMs) return null

        val moved = bytes - lastBytes
        val measured = if (moved > 0) moved * 1000 / elapsed else 0
        // No movement for two whole intervals means the speed is
        // zero, not a smoothed ghost of the last burst (2.1.2 field
        // test: 11 MB/s shown over a frozen byte count).
        idleIntervals = if (moved > 0) 0 else idleIntervals + 1
        speed = when {
            idleIntervals >= 2 -> 0
            speed <= 0 -> measured
            else -> (measured * smoothing + speed * (1 - smoothing)).toLong()
        }
        lastBytes = bytes
        lastTick = now
        return speed
    }

    private companion object {
        const val INTERVAL_MS = 1_000L
        const val SMOOTHING = 0.35
    }
}
