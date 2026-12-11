package com.drdisagree.teledrive.desktop.ui

/**
 * The window-state bookkeeping behind fullscreen enter/exit, as
 * pure logic (image fullscreen exit was untested in the
 * 2026-12-11 field test; the video player's fullscreen trap is
 * the cautionary tale for this whole mechanism).
 *
 * Rules, pinned by tests:
 *  - entering remembers the exact prior state (placement, size,
 *    position — whatever [T] the host bundles);
 *  - exiting hands that exact state back, once;
 *  - entering again while already fullscreen never overwrites
 *    the remembered state with the fullscreen state itself —
 *    that is how "exit" ends up restoring fullscreen;
 *  - exiting while not fullscreen is a no-op, so Esc, F11 and
 *    the button can all ask without coordinating;
 *  - after an exit, the next enter remembers the then-current
 *    state afresh (the user may have moved the window since).
 *
 * The host owns applying states to the real window; this only
 * decides what to apply.
 */
class FullscreenRestore<T> {

    private var savedBeforeFullscreen: T? = null

    val isFullscreen: Boolean get() = savedBeforeFullscreen != null

    /**
     * Enter fullscreen from [currentState]. Returns true when
     * the host should switch the window to fullscreen; false
     * when already fullscreen (the saved state is untouched).
     */
    fun enter(currentState: T): Boolean {
        if (isFullscreen) return false
        savedBeforeFullscreen = currentState
        return true
    }

    /**
     * Exit fullscreen. Returns the exact state to restore, or
     * null when not fullscreen (nothing to do).
     */
    fun exit(): T? {
        val saved = savedBeforeFullscreen
        savedBeforeFullscreen = null
        return saved
    }

    /**
     * One toggle for F11 / Esc / button: given the window's
     * current state, returns the state the host should apply —
     * [fullscreenState] when entering, the saved state when
     * exiting.
     */
    fun toggle(currentState: T, fullscreenState: T): T =
        if (isFullscreen) {
            exit() ?: currentState
        } else {
            enter(currentState)
            fullscreenState
        }
}
