package com.drdisagree.teledrive.desktop.files

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.presentation.platform.FileOpener
import com.drdisagree.teledrive.presentation.platform.FileRevealer
import com.sun.jna.Platform
import java.awt.Desktop
import java.io.File

/**
 * AWT's Desktop API is not guaranteed on every Linux session, so the reveal is guarded and fails in
 * a controlled way.
 */
class DesktopFileRevealer : FileRevealer {

    override fun reveal(path: String): Boolean {
        val target = File(path)
        if (!target.exists()) return false
        if (Platform.isWindows()) {
            return runCatching {
                ProcessBuilder("explorer.exe", "/select,", target.absolutePath).start()
            }.isSuccess
        }
        return runCatching {
            val desktop = Desktop.getDesktop()
            if (desktop.isSupported(Desktop.Action.BROWSE_FILE_DIR)) {
                desktop.browseFileDirectory(target)
            } else {
                desktop.open(target.parentFile)
            }
        }.onFailure { SafeLog.w(TAG, "Reveal failed for $path", it) }.isSuccess
    }

    private companion object {
        const val TAG = "DesktopFileRevealer"
    }
}

/**
 * "Open with" for a finished transfer's local copy: on Windows the
 * shell's OpenAs dialog is the system chooser; elsewhere the default
 * app opens it (no portable chooser exists). Open-default is the
 * plain shell association everywhere.
 */
class DesktopFileOpener : FileOpener {

    override fun openWith(path: String): Boolean {
        val target = File(path)
        if (!target.exists()) return false
        if (Platform.isWindows()) {
            val chooser = runCatching {
                ProcessBuilder(
                    "rundll32.exe", "shell32.dll,OpenAs_RunDLL", target.absolutePath
                ).start()
            }.isSuccess
            if (chooser) return true
        }
        return openDefault(path)
    }

    override fun openDefault(path: String): Boolean {
        val target = File(path)
        if (!target.exists()) return false
        return runCatching { Desktop.getDesktop().open(target) }
            .onFailure { SafeLog.w(TAG, "Open failed for $path", it) }
            .isSuccess
    }

    private companion object {
        const val TAG = "DesktopFileOpener"
    }
}
