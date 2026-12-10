package com.drdisagree.teledrive.presentation.platform

import androidx.compose.runtime.staticCompositionLocalOf

/** Absent on platforms without a browsable file system, which hides the action. */
fun interface FileRevealer {
    fun reveal(path: String): Boolean
}

val LocalFileRevealer = staticCompositionLocalOf<FileRevealer?> { null }

/**
 * Opens a local copy outside the app (parity 209): [openWith] shows
 * the system app chooser where the platform has one, [openDefault]
 * uses the default app. Absent where there is no local file system.
 */
interface FileOpener {
    fun openWith(path: String): Boolean
    fun openDefault(path: String): Boolean
}

val LocalFileOpener = staticCompositionLocalOf<FileOpener?> { null }
