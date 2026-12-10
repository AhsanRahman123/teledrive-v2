package com.drdisagree.teledrive.desktop.media.player

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Where a saved video snapshot lands: `Pictures/TeleDrive/` under the
 * user's home (Downloads when there is no Pictures folder), named from
 * the video title and the moment, never overwriting an earlier shot.
 */
internal object SnapshotPath {

    fun next(
        title: String,
        homeDir: File = File(System.getProperty("user.home").orEmpty()),
        now: Date = Date()
    ): File {
        val pictures = File(homeDir, "Pictures")
        val base = if (pictures.isDirectory) pictures else File(homeDir, "Downloads")
        val dir = File(base, "TeleDrive").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.US).format(now)
        val stem = sanitize(title.substringBeforeLast('.')).ifBlank { "snapshot" }
        var candidate = File(dir, "$stem $stamp.png")
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(dir, "$stem $stamp ($suffix).png")
            suffix++
        }
        return candidate
    }

    private fun sanitize(name: String): String =
        name.map { char ->
            if (char.isLetterOrDigit() || char == ' ' || char == '-' || char == '_') {
                char
            } else {
                '_'
            }
        }.joinToString("").trim().take(80).trim()
}
