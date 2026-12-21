package com.drdisagree.teledrive.desktop.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Routes one pick through the chosen picker (Ours / Windows
 * / RustyFiles / Arke) for callers outside the platform
 * picker shapes — lyrics open/export today. Returns the
 * picked absolute paths; empty means cancelled. Provided by
 * [ProvideDesktopPlatformActions]; null outside it, where
 * callers fall back to the Windows dialog directly.
 */
internal fun interface DesktopPickerRouter {
    suspend fun pick(request: PickerRequest): List<String>
}

internal val LocalDesktopPickerRouter =
    staticCompositionLocalOf<DesktopPickerRouter?> { null }
