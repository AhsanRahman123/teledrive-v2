package com.drdisagree.teledrive.presentation.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Host window facts the transfer widget gate needs (2.1.5: the
 * widget never sits inside any player or fullscreen). The desktop
 * host provides live values; other hosts keep the defaults.
 */
val LocalMiniPlayerActive = compositionLocalOf { false }

val LocalWindowFullscreen = compositionLocalOf { false }

/**
 * Viewer-open signal (2026-12-24 rule): any viewer — video,
 * photo, PDF, HTML, TXT, archive — raises this while it is on
 * screen, and the transfer widgets stay away until it closes.
 * A state holder (not a plain boolean local) because the
 * viewer lives inside the navigation host while the widget
 * host sits above it; the signal must flow upward. Viewers
 * themselves are untouched: the Preview route raises it.
 */
class ViewerOpenState {
    var open by mutableStateOf(false)
        private set

    private var count = 0

    fun enter() {
        count++
        open = true
    }

    fun exit() {
        count = (count - 1).coerceAtLeast(0)
        open = count > 0
    }
}

val LocalViewerOpenState = compositionLocalOf { ViewerOpenState() }

/**
 * Raises [state] for exactly the composed span (guardian HOLD
 * 2026-12-24): every viewer surface claims through this one
 * seam — the Preview route and the desktop DirectLook overlay
 * (Space preview / back-to-video expand), which lives outside
 * the navigation host and used to raise nothing, leaving the
 * widgets visible dimmed through its translucent scrim.
 * Nested claims count, so closing an inner viewer never
 * reopens the gate while an outer one is still on screen.
 */
@Composable
fun ClaimViewerOpen(state: ViewerOpenState) {
    DisposableEffect(state) {
        state.enter()
        onDispose { state.exit() }
    }
}
