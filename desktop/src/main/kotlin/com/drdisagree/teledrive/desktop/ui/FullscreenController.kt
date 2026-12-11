package com.drdisagree.teledrive.desktop.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Fullscreen for the main window, plus the Escape ladder.
 *
 * On Windows the toggle is borderless windowed fullscreen (see
 * WindowsBorderlessFullscreenController) — never
 * WindowPlacement.Fullscreen, which Skiko maps to exclusive
 * fullscreen and traps task switching (the 2.1.0 video bug: F11
 * would not exit and the whole desktop felt stuck).
 *
 * Escape is routed at the AWT level (WindowKeyShortcut), before the
 * Compose focus chain, so it cannot die with focus. The ladder:
 * a registered player handler gets first claim (close card, then
 * sheet); otherwise Escape exits fullscreen; windowed with nothing
 * open, the key passes through for dialogs and back handling.
 */
class FullscreenController(
    val isFullscreen: () -> Boolean,
    val toggle: () -> Unit
) {
    private var escapeHandler: (() -> Boolean)? = null

    /**
     * The video player registers its layered Escape while composed.
     * Returns the unregister function; a stale unregister never
     * clears a newer handler.
     */
    fun registerEscapeHandler(handler: () -> Boolean): () -> Unit {
        escapeHandler = handler
        return {
            if (escapeHandler === handler) escapeHandler = null
        }
    }

    /** True when Escape was consumed here (player layer or exit). */
    fun handleEscape(): Boolean {
        val playerConsumed = escapeHandler?.invoke() == true
        return when (escapeDecision(playerConsumed, isFullscreen())) {
            EscapeOutcome.CONSUMED_BY_PLAYER -> true
            EscapeOutcome.EXIT_FULLSCREEN -> {
                toggle()
                true
            }
            EscapeOutcome.PASS_THROUGH -> false
        }
    }
}

enum class EscapeOutcome {
    CONSUMED_BY_PLAYER,
    EXIT_FULLSCREEN,
    PASS_THROUGH
}

/** Pure Escape ladder, pinned by FullscreenEscapeLadderTest. */
fun escapeDecision(playerConsumed: Boolean, isFullscreen: Boolean): EscapeOutcome =
    when {
        playerConsumed -> EscapeOutcome.CONSUMED_BY_PLAYER
        isFullscreen -> EscapeOutcome.EXIT_FULLSCREEN
        else -> EscapeOutcome.PASS_THROUGH
    }

val LocalFullscreenController = staticCompositionLocalOf<FullscreenController?> { null }

