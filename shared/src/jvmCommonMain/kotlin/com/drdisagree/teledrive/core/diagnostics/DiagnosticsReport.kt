package com.drdisagree.teledrive.core.diagnostics

import com.drdisagree.teledrive.domain.diagnostics.DiagnosticsSnapshot

/**
 * Builds the "Report a problem" text (spec §3.7). Redaction is by
 * construction: the report contains only what is passed in — app and
 * OS versions, the frame-budget summary, storage sizes, a settings
 * summary the caller assembles from non-sensitive fields only, and
 * the tail of the app's sanitised debug log (SafeLog strips names,
 * paths and ids before anything is written). No file names, folder
 * names, chat ids or account details can appear here because none are
 * ever inputs. The exact text is shown to the user before it is
 * copied anywhere.
 */
object DiagnosticsReport {

    fun build(
        appVersion: String,
        platform: String,
        snapshot: DiagnosticsSnapshot,
        settingsSummary: List<Pair<String, String>>
    ): String = buildString {
        appendLine("Pranto Drive v2 — problem report")
        appendLine("App version: $appVersion")
        appendLine("Platform: $platform")
        appendLine()
        appendLine("Frame budget:")
        appendLine(snapshot.frameSummary ?: "  (not available on this platform)")
        appendLine()
        appendLine("Storage:")
        if (snapshot.storage.isEmpty()) {
            appendLine("  (unavailable)")
        } else {
            snapshot.storage.forEach { use ->
                appendLine("  ${use.label}: ${formatBytes(use.bytes)}")
            }
        }
        appendLine()
        appendLine("Settings:")
        settingsSummary.forEach { (key, value) -> appendLine("  $key: $value") }
        appendLine()
        appendLine("Recent log (sanitised):")
        if (snapshot.recentLogLines.isEmpty()) {
            appendLine("  (no log lines)")
        } else {
            snapshot.recentLogLines.forEach { appendLine("  $it") }
        }
    }.trimEnd()

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = -1
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return String.format("%.1f %s", value, units[unit])
    }
}
