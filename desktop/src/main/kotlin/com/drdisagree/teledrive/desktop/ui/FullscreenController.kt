package com.drdisagree.teledrive.desktop.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Fullscreen for the main window, as viewers see it: a thin facade
 * over the one [FullscreenStateHolder] (see FullscreenState.kt for
 * why — five competing state sources desynced the first cycle in
 * 2.1.4: button enter, F11 would not exit, button exit, then F11
 * worked).
 *
 * On Windows the executor is borderless windowed fullscreen (see
 * WindowsBorderlessFullscreenController) — never
 * WindowPlacement.Fullscreen, which Skiko maps to exclusive
 * fullscreen and traps task switching (the 2.1.0 video bug: F11
 * would not exit and the whole desktop felt stuck).
 *
 * Escape is routed at the AWT level (WindowKeyShortcut), before the
 * Compose focus chain, so it cannot die with focus. The ladder,
 * owned by the holder: registered viewer layers first (info
 * panel, find bar, menus), then exit fullscreen, otherwise the
 * key passes through for dialogs and back handling.
 *
 * If the button shows "Exit fullscreen", F11 and Esc exit; if it
 * shows "Fullscreen", F11 enters. That is the acceptance test.
 */
class FullscreenController(
    private val holder: FullscreenStateHolder
) {
    val phase: FullscreenPhase get() = holder.phase

    fun isFullscreen(): Boolean = holder.isFullscreen

    fun toggle(source: FullscreenSource = FullscreenSource.BUTTON) {
        holder.toggle(source)
    }

    fun requestFullscreen(want: Boolean, source: FullscreenSource) {
        holder.requestFullscreen(want, source)
    }

    /**
     * A viewer registers its Escape layer while composed. Returns
     * the unregister function; a stale unregister never clears a
     * newer layer.
     */
    fun registerEscapeHandler(handler: () -> Boolean): () -> Unit =
        holder.registerEscapeHandler(handler)

    /** True when Escape was consumed here (viewer layer or exit). */
    fun handleEscape(): Boolean = holder.handleEscape()
}

val LocalFullscreenController = staticCompositionLocalOf<FullscreenController?> { null }
