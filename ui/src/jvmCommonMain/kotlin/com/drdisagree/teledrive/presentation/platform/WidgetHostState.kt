package com.drdisagree.teledrive.presentation.platform

import androidx.compose.runtime.compositionLocalOf

/**
 * Host window facts the transfer widget gate needs (2.1.5: the
 * widget never sits inside any player or fullscreen). The desktop
 * host provides live values; other hosts keep the defaults.
 */
val LocalMiniPlayerActive = compositionLocalOf { false }

val LocalWindowFullscreen = compositionLocalOf { false }
