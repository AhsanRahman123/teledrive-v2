package com.drdisagree.teledrive.desktop.media.player

/**
 * The video player's control-visibility rules as pure logic, restored
 * from the old app's system (H / left-click toggle, C pin, seek-feedback
 * reveal, persisted Show-player-controls) and combined with the
 * CloudStream-face rules (mouse move reveals instantly, never auto-hide
 * while paused or while a panel is open).
 *
 * The composable owns the clock and the timers; this file only answers
 * two questions for a given state and instant: are the controls visible,
 * and when (if ever) will they next hide by themselves.
 */
internal data class ControlsVisibilityState(
    /** Persisted "Show player controls" preference (old app). When off,
     *  the controls stay hidden until H / click / the show button turns
     *  the preference back on; a seek still flashes them briefly. */
    val showControlsPref: Boolean = true,
    /** Persisted auto-hide toggle (old app "Auto-hide player buttons"). */
    val autoHide: Boolean = true,
    /** Stillness delay before auto-hide, in milliseconds. */
    val hideDelayMs: Long = 3_000L,
    /** C key: auto-hide suspended while pinned. */
    val pinned: Boolean = false,
    /** A sheet/card is open: controls never hide under it. */
    val panelOpen: Boolean = false,
    val playing: Boolean = false,
    /** Hidden by an explicit H / click / hide-button press in this
     *  sitting. Any mouse move or interaction clears it (mouse move
     *  reveals instantly), so it only holds while the pointer is still. */
    val manuallyHidden: Boolean = false,
    /** Epoch millis of the last pointer/keyboard interaction. */
    val lastInteractionMs: Long = 0L,
    /** Seek-feedback reveal (old app): seeking shows the controls
     *  briefly even when they were hidden, until this instant. */
    val seekFeedbackUntilMs: Long = 0L
) {
    fun visibleAt(nowMs: Long): Boolean {
        if (panelOpen) return true
        if (nowMs < seekFeedbackUntilMs) return true
        if (!showControlsPref) return false
        if (manuallyHidden) return false
        if (!playing) return true
        if (pinned || !autoHide) return true
        return nowMs - lastInteractionMs < hideDelayMs.coerceAtLeast(0L)
    }

    /**
     * The next instant at which [visibleAt] flips from true to false on
     * its own, or null when the controls will stay as they are until the
     * user does something. The composable sleeps until this deadline and
     * then recomposes; it never polls.
     */
    fun nextHideDeadlineMs(nowMs: Long): Long? {
        if (!visibleAt(nowMs)) return null
        if (panelOpen) return null
        val feedbackDeadline = seekFeedbackUntilMs.takeIf { it > nowMs }
        if (!showControlsPref || manuallyHidden) {
            // Only the seek-feedback flash can be showing; it ends then.
            return feedbackDeadline
        }
        if (!playing || pinned || !autoHide) return null
        val stillnessDeadline = lastInteractionMs + hideDelayMs.coerceAtLeast(0L)
        // Whichever keeps them up longer wins: a seek flash during the
        // stillness window extends visibility to its own end.
        return maxOf(stillnessDeadline, feedbackDeadline ?: Long.MIN_VALUE)
            .takeIf { it > nowMs }
    }
}

/** How long a keyboard seek flashes the controls (old app value). */
internal const val SEEK_FEEDBACK_MS = 1_500L

/** Pointer travel (px) that counts as a mouse move for revealing. */
internal const val CONTROLS_MOVE_THRESHOLD_PX = 4f
