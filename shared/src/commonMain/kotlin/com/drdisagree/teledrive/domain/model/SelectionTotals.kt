package com.drdisagree.teledrive.domain.model

/**
 * The true size of a selection: every distinct file it covers —
 * loose selected files plus everything inside selected folders,
 * counted once even when a file is both — and their total bytes.
 * The selection header used to count files + folders as items but
 * sum only loose files' bytes, so three big folders read as a
 * fraction of their real size (slice 9, D23).
 */
data class SelectionTotals(
    val fileCount: Int = 0,
    val totalBytes: Long = 0L
)

/** Totals over an already-distinct file set (duplicates by id count once). */
fun selectionTotalsOf(files: List<DriveFile>): SelectionTotals {
    val distinct = files.distinctBy { it.id }
    return SelectionTotals(
        fileCount = distinct.size,
        totalBytes = distinct.sumOf { it.sizeBytes }
    )
}
