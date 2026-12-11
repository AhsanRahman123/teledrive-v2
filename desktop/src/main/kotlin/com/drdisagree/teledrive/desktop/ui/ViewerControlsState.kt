package com.drdisagree.teledrive.desktop.ui

/**
 * The one hide/show discipline for viewer controls (image/GIF viewer
 * and the audio player face; field-test problem 12, 2026-12-11).
 *
 * The old code had three independent writers fighting over one
 * boolean: the auto-hide timer, H/click, and "any mouse move shows
 * the controls". So H could not hold the controls hidden (the next
 * mouse move revived them), turning auto-hide off did not reliably
 * keep them up, and a click that brought them back was undone by
 * the timer measuring from a stale interaction.
 *
 * This state machine makes the three ways of being hidden distinct:
 *
 *  - [Mode.SHOWN] — controls are up. They leave on their own only
 *    when auto-hide is on and the pointer has been still for the
 *    whole delay.
 *  - [Mode.AUTO_HIDDEN] — the timer hid them. A mouse move brings
 *    them back (that is what auto-hide means), and so does H/click.
 *  - [Mode.MANUALLY_HIDDEN] — the user hid them with H, a click, or
 *    the hide button. Nothing but H/click (or an explicit show)
 *    brings them back: mouse moves never revive a manual hide,
 *    however auto-hide is set. "If I am hiding it, then it should
 *    stay hidden."
 *
 * Turning auto-hide off while shown keeps the controls up for good;
 * turning it off while auto-hidden brings them back; turning it
 * either way never overrides a manual hide. Turning it on while
 * shown restarts the stillness clock, so the controls get a full
 * delay before they first hide.
 *
 * Pure logic: the composable owns the clock and calls
 * [onIdleCheck] at [nextHideDeadlineMs]; every transition is
 * pinned by unit tests.
 */
data class ViewerControlsState(
    val autoHide: Boolean = true,
    val mode: Mode = Mode.SHOWN,
    /** Epoch millis of the last interaction that counts as activity. */
    val lastInteractionMs: Long = 0L,
    val hideDelayMs: Long = DEFAULT_HIDE_DELAY_MS
) {
    enum class Mode { SHOWN, AUTO_HIDDEN, MANUALLY_HIDDEN }

    val visible: Boolean get() = mode == Mode.SHOWN

    /** What a persisted "show controls" preference should remember:
     *  only a manual hide is a preference; an auto-hide is not. */
    val showControlsPreference: Boolean get() = mode != Mode.MANUALLY_HIDDEN

    /** H key, left-click on the picture/artwork, hide/show button. */
    fun onToggleManual(nowMs: Long): ViewerControlsState = when (mode) {
        Mode.SHOWN -> copy(mode = Mode.MANUALLY_HIDDEN, lastInteractionMs = nowMs)
        Mode.AUTO_HIDDEN, Mode.MANUALLY_HIDDEN ->
            copy(mode = Mode.SHOWN, lastInteractionMs = nowMs)
    }

    /** Explicit show (settings toggle on, panel opened, seek flash). */
    fun onShow(nowMs: Long): ViewerControlsState =
        copy(mode = Mode.SHOWN, lastInteractionMs = nowMs)

    /** Explicit manual hide (settings toggle off). */
    fun onHideManual(nowMs: Long): ViewerControlsState =
        copy(mode = Mode.MANUALLY_HIDDEN, lastInteractionMs = nowMs)

    /**
     * Pointer movement. Revives an auto-hide and counts as activity
     * while shown; a manual hide ignores it completely.
     */
    fun onPointerMove(nowMs: Long): ViewerControlsState = when (mode) {
        Mode.MANUALLY_HIDDEN -> this
        Mode.AUTO_HIDDEN -> copy(mode = Mode.SHOWN, lastInteractionMs = nowMs)
        Mode.SHOWN -> copy(lastInteractionMs = nowMs)
    }

    /** Keyboard/other activity that is not a hide/show toggle. */
    fun onActivity(nowMs: Long): ViewerControlsState =
        if (mode == Mode.SHOWN) copy(lastInteractionMs = nowMs) else this

    /** The auto-hide toggle itself, from the toolbar or settings. */
    fun onSetAutoHide(enabled: Boolean, nowMs: Long): ViewerControlsState = when {
        enabled == autoHide -> this
        !enabled && mode == Mode.AUTO_HIDDEN ->
            copy(autoHide = false, mode = Mode.SHOWN, lastInteractionMs = nowMs)
        // Off while shown: stay shown, no timer will run.
        // Either way while manually hidden: stay hidden.
        // On while shown: restart the stillness clock.
        else -> copy(autoHide = enabled, lastInteractionMs = nowMs)
    }

    /**
     * The stillness timer fired. Hides only a shown state whose
     * pointer really has been still for the whole delay — a timer
     * scheduled before the last mouse move must not hide controls
     * the user is actively using.
     */
    fun onIdleCheck(nowMs: Long): ViewerControlsState =
        if (mode == Mode.SHOWN && autoHide &&
            nowMs - lastInteractionMs >= hideDelayMs.coerceAtLeast(0L)
        ) {
            copy(mode = Mode.AUTO_HIDDEN)
        } else {
            this
        }

    /**
     * When [onIdleCheck] should next run, or null when the controls
     * will stay as they are until the user does something. The
     * composable sleeps until this instant; it never polls.
     */
    fun nextHideDeadlineMs(nowMs: Long): Long? {
        if (mode != Mode.SHOWN || !autoHide) return null
        return (lastInteractionMs + hideDelayMs.coerceAtLeast(0L))
            .takeIf { it > nowMs } ?: nowMs
    }

    companion object {
        const val DEFAULT_HIDE_DELAY_MS: Long = 3_000L

        /** Restore from the persisted toggles: a remembered manual
         *  hide starts hidden and stays hidden until H/click. */
        fun restored(
            autoHide: Boolean,
            showControlsPreference: Boolean,
            nowMs: Long,
            hideDelayMs: Long = DEFAULT_HIDE_DELAY_MS
        ): ViewerControlsState = ViewerControlsState(
            autoHide = autoHide,
            mode = if (showControlsPreference) Mode.SHOWN else Mode.MANUALLY_HIDDEN,
            lastInteractionMs = nowMs,
            hideDelayMs = hideDelayMs
        )
    }
}
