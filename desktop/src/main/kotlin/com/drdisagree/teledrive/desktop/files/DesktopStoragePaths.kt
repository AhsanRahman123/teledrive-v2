package com.drdisagree.teledrive.desktop.files

import com.drdisagree.teledrive.core.files.AppStoragePaths
import java.io.File

class DesktopStoragePaths : AppStoragePaths {

    /**
     * PRANTO_DRIVE_V2_DATA_DIR is an explicit per-instance profile root.
     * Otherwise v2 keeps ALL of its state (database, TDLib session, settings)
     * under its own "Pranto Drive v2" directory — Pranto's separate-install
     * rule (2026-12-09): never the "TeleDrive" directory that upstream
     * TeleDrive and his current Pranto Drive app share, so the two apps can
     * never read, migrate or corrupt each other's state.
     */
    private val root: File = run {
        val explicit = System.getenv("PRANTO_DRIVE_V2_DATA_DIR")?.takeIf { it.isNotBlank() }
        if (explicit != null) {
            File(explicit).absoluteFile
        } else {
            val os = System.getProperty("os.name").orEmpty().lowercase()
            val home = System.getProperty("user.home").orEmpty()
            val base = when {
                os.contains("win") -> System.getenv("APPDATA")?.let(::File)
                    ?: File(home, "AppData/Roaming")

                os.contains("mac") -> File(home, "Library/Application Support")
                else -> System.getenv("XDG_DATA_HOME")?.let(::File)
                    ?: File(home, ".local/share")
            }
            File(base, "Pranto Drive v2")
        }.apply { mkdirs() }
    }

    override val filesDir: File
        get() = File(root, "files").apply { mkdirs() }

    override val cacheDir: File
        get() = File(root, "cache").apply { mkdirs() }

    override val externalCacheDir: File? = null

    override val externalStorageRoot: File? = null
}
