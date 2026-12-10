package com.drdisagree.teledrive.desktop.ui

import java.io.File
import java.util.prefs.Preferences

/**
 * The upload picker's remembered last folder (audit: picker parity).
 * Stored in the same per-user preferences area as the player settings,
 * so it survives restarts without touching the app database.
 */
internal object PickerMemory {

    private val preferences: Preferences by lazy {
        Preferences.userRoot().node("com/drdisagree/teledrive/v2/picker")
    }

    /** The last folder the picker was in, when it still exists. */
    fun lastDirectory(): File? = runCatching {
        preferences.get(KEY_LAST_DIRECTORY, null)
            ?.let { File(it) }
            ?.takeIf { it.isDirectory }
    }.getOrNull()

    fun remember(directory: File) {
        runCatching {
            preferences.put(KEY_LAST_DIRECTORY, directory.absolutePath)
            preferences.flush()
        }
    }

    private const val KEY_LAST_DIRECTORY = "last_directory"
}
