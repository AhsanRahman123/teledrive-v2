package com.drdisagree.teledrive.desktop.media.player

import kotlin.math.hypot

/**
 * Pointer/keyboard activity clock for the video player's
 * show-on-move / hide-after-idle controls (2.1.19 flicker fix).
 *
 * The discipline is the 1.6.26 known-good one — movement shows
 * the controls, stillness for the configured delay hides them,
 * a manual hide (preference off) is never revived by movement —
 * but the clock is a plain holder, not snapshot state. The old
 * code incremented a `mutableIntStateOf` tick on every mouse
 * move event and keyed the hide effect on it, so moving the
 * mouse recomposed the whole player and restarted the idle
 * timer per event (the flicker Pranto recorded on 2.1.18,
 * together with the tray-width/subtitle-inset coupling added
 * 2026-12-24). Here a move only writes two plain fields; the
 * only state change is the visibility transition itself.
 *
 * Move distance accumulates from the last counted position:
 * the old threshold compared against the previous event, so a
 * slow mouse (a couple of px per event) never counted as
 * activity and the controls hid while the mouse was moving.
 */
internal class VideoControlsActivity(initialMs: Long) {

    /** Epoch millis of the last counted activity. */
    var lastActivityMs: Long = initialMs
        private set

    private var countedX: Float = Float.NaN
    private var countedY: Float = Float.NaN

    /** Keyboard, button, scroll, press: counts at once. */
    fun onActivity(nowMs: Long) {
        lastActivityMs = nowMs
    }

    /**
     * Pointer movement. Returns true when this move counts as
     * activity (it travelled more than [thresholdPx] from the
     * last counted position); the caller reveals an auto-hidden
     * control bar on a counted move.
     */
    fun onPointerMove(
        x: Float,
        y: Float,
        nowMs: Long,
        thresholdPx: Float = MOVE_THRESHOLD_PX
    ): Boolean {
        if (countedX.isNaN() || countedY.isNaN()) {
            countedX = x
            countedY = y
            lastActivityMs = nowMs
            return true
        }
        val distance = hypot(x - countedX, y - countedY)
        if (distance <= thresholdPx) return false
        countedX = x
        countedY = y
        lastActivityMs = nowMs
        return true
    }

    /** Millis until the idle hide is due; 0 when due now. */
    fun remainingMs(nowMs: Long, delayMs: Long): Long =
        (lastActivityMs + delayMs.coerceAtLeast(0L) - nowMs)
            .coerceAtLeast(0L)

    /** True when the pointer has been still for the whole delay. */
    fun shouldHide(nowMs: Long, delayMs: Long): Boolean =
        remainingMs(nowMs, delayMs) <= 0L

    companion object {
        const val MOVE_THRESHOLD_PX: Float = 4f
    }
}
