package com.drdisagree.teledrive.presentation.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.drdisagree.teledrive.core.common.SafeLog

/**
 * Host window facts the transfer widget gate needs (2.1.5: the
 * widget never sits inside any player or fullscreen). The desktop
 * host provides live values; other hosts keep the defaults.
 */
val LocalMiniPlayerActive = compositionLocalOf { false }

val LocalWindowFullscreen = compositionLocalOf { false }

/**
 * Viewer suppression tokens (Q4, 2026-12-25): each viewer —
 * video, photo, PDF, HTML, TXT, archive — takes a token while
 * open; while any token is held the overlay host does not
 * compose the widgets at all. A state holder (not a plain
 * boolean local) because the viewer lives inside the
 * navigation host while the widget host sits above it; the
 * signal must flow upward. Viewers themselves are untouched:
 * the Preview route and DirectLook claim through this seam.
 *
 * A token releases exactly once: a double release (dispose
 * racing an error exit) can never eat a nested viewer's claim
 * and reopen the gate over it. Acquire/release are logged with
 * the owner so a leaked token names its viewer.
 */
class ViewerOpenState {
    var open by mutableStateOf(false)
        private set

    /** Live token count, for tests and logging. */
    var claims by mutableStateOf(0)
        private set

    inner class Token internal constructor(private val owner: String) {
        private var held = false

        /** Take the claim (idempotent; called from an effect). */
        fun acquire() {
            if (held) return
            held = true
            claims++
            open = true
            SafeLog.d(
                "WidgetSuppression",
                "acquire owner=$owner claims=$claims"
            )
        }

        fun release() {
            if (!held) return
            held = false
            claims = (claims - 1).coerceAtLeast(0)
            open = claims > 0
            SafeLog.d(
                "WidgetSuppression",
                "release owner=$owner claims=$claims"
            )
        }
    }

    fun token(owner: String): Token = Token(owner)

    fun claim(owner: String): Token = token(owner).also { it.acquire() }

    /** Legacy pair, kept for existing callers/tests. */
    fun enter() {
        claims++
        open = true
    }

    fun exit() {
        claims = (claims - 1).coerceAtLeast(0)
        open = claims > 0
    }
}

val LocalViewerOpenState = compositionLocalOf { ViewerOpenState() }

/**
 * Holds a suppression token for exactly the composed span
 * (guardian HOLD 2026-12-24): every viewer surface claims
 * through this one seam — the Preview route and the desktop
 * DirectLook overlay (Space preview / back-to-video expand),
 * which lives outside the navigation host and used to raise
 * nothing, leaving the widgets visible dimmed through its
 * translucent scrim. Nested tokens count, so closing an inner
 * viewer never reopens the gate while an outer one is still
 * on screen; disposal releases on every exit path, errors
 * included.
 */
@Composable
fun ClaimViewerOpen(state: ViewerOpenState, owner: String = "viewer") {
    val token = remember(state, owner) { state.token(owner) }
    DisposableEffect(token) {
        token.acquire()
        onDispose { token.release() }
    }
}
