package com.drdisagree.teledrive.desktop.ui.image

import kotlin.math.hypot

/**
 * Click vs double-click for the image viewer, decided without making
 * the user wait (2.1.2 verdict: control show/hide "sometimes works,
 * sometimes doesn't" when zoomed, needing 2-3 clicks).
 *
 * The old detector was Compose's detectTapGestures with a double-tap
 * handler, which holds every single tap for the whole double-tap
 * window before firing. A click that visibly does nothing for
 * ~300 ms invites a second click — and that second click lands
 * inside the window, so it is read as a double-tap zoom, not the
 * show/hide the user asked for. Zoomed in, where the zoom change is
 * the subtle part and the controls are the point, that reads as
 * "the click didn't work".
 *
 * This machine toggles on the FIRST click, immediately. If a second
 * click arrives inside the window near the first, it reports
 * [Action.DOUBLE_TAP] and the caller toggles back (undoing the
 * first) and zooms — the same end state as the old behaviour, with
 * no dead wait in between. A pan in between clears the pending
 * double-tap, so click-pan-click is two toggles, never a zoom.
 *
 * Pure logic, pinned by unit tests; the composable owns the clock
 * and the pointer.
 */
class ImageClickToggle {

    enum class Action { TOGGLE, DOUBLE_TAP }

    private var pendingMs: Long = Long.MIN_VALUE
    private var pendingX: Float = 0f
    private var pendingY: Float = 0f

    fun onClick(nowMs: Long, x: Float, y: Float): Action {
        val isDouble = pendingMs != Long.MIN_VALUE &&
            nowMs - pendingMs in 0..DOUBLE_TAP_WINDOW_MS &&
            hypot(x - pendingX, y - pendingY) <= DOUBLE_TAP_SLOP_PX
        return if (isDouble) {
            pendingMs = Long.MIN_VALUE
            Action.DOUBLE_TAP
        } else {
            pendingMs = nowMs
            pendingX = x
            pendingY = y
            Action.TOGGLE
        }
    }

    /** A real pan happened: the next click starts fresh. */
    fun onPan() {
        pendingMs = Long.MIN_VALUE
    }

    companion object {
        const val DOUBLE_TAP_WINDOW_MS: Long = 350L
        const val DOUBLE_TAP_SLOP_PX: Float = 64f

        /**
         * Whether a press-release pair counts as a click. The
         * displacement allowance is generous on purpose: a hand on
         * a mouse jitters while pressing, especially zoomed in with
         * a pan in mind, and the old tap detector cancelled on that
         * jitter (the competing drag detector claimed the gesture).
         * Past the allowance it was a pan and must not toggle.
         */
        fun isClick(displacementPx: Float, durationMs: Long): Boolean =
            displacementPx <= CLICK_SLOP_PX && durationMs <= CLICK_MAX_MS

        const val CLICK_SLOP_PX: Float = 24f
        const val CLICK_MAX_MS: Long = 600L
    }
}
