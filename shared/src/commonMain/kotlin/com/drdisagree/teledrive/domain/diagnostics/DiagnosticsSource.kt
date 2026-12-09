package com.drdisagree.teledrive.domain.diagnostics

/** One storage area's size, for the storage-use view (spec §3.7). */
data class StorageUse(
    val label: String,
    val bytes: Long
)

/**
 * Everything the diagnostics surface shows, gathered per platform:
 * the frame-budget summary (desktop only — null where the monitor
 * does not exist), storage use, and the tail of the app's own
 * sanitised debug log.
 */
data class DiagnosticsSnapshot(
    val frameSummary: String? = null,
    val storage: List<StorageUse> = emptyList(),
    val recentLogLines: List<String> = emptyList()
)

interface DiagnosticsSource {

    suspend fun snapshot(): DiagnosticsSnapshot
}
