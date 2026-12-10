package com.drdisagree.teledrive.presentation.platform

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Surfaces "an update is available" outside the window (the Windows tray
 * balloon on desktop). Android notifies from its background worker, so
 * its provider leaves the no-op default in place.
 */
fun interface UpdateNotifier {

    fun notifyUpdate(title: String, message: String)
}

val LocalUpdateNotifier = staticCompositionLocalOf<UpdateNotifier> {
    UpdateNotifier { _, _ -> }
}
