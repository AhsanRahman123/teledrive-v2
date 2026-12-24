package com.drdisagree.teledrive.domain.model

/**
 * One-snapshot transfer counts + byte totals (Q5, 2026-12-25):
 * every number the widget shows comes from a single SQL statement,
 * so "6 uploading · 22 waiting" and the percent can never disagree
 * with each other mid-batch. The old widget combined ten flows and
 * derived running from a list capped at 50 rows.
 *
 * Byte totals keep the batch rule: unfinished work plus this
 * batch's completed rows (completed since the oldest unfinished
 * row was queued), so finished files stay in both sums.
 */
data class TransferSnapshot(
    val queuedCount: Int = 0,
    val runningCount: Int = 0,
    val pausedCount: Int = 0,
    val completedCount: Int = 0,
    val failedCount: Int = 0,
    val cancelledCount: Int = 0,
    /** Running rows waiting out a retry/flood backoff. */
    val retryingCount: Int = 0,
    /** Running rows in a named stage (preparing, committing…). */
    val preparingCount: Int = 0,
    /** Running rows whose bytes are actually moving. */
    val movingCount: Int = 0,
    val uploadingCount: Int = 0,
    val downloadingCount: Int = 0,
    val transferredBytes: Long = 0,
    val totalBytes: Long = 0,
    val uploadedBytes: Long = 0,
    val downloadedBytes: Long = 0
) {
    val activeCount: Int get() = queuedCount + runningCount

    /** Percent of confirmed batch bytes; see [batchPercent]. */
    val percent: Int
        get() = batchPercent(transferredBytes, totalBytes, activeCount)
}

/**
 * Batch percent from confirmed bytes. Never 100 while anything is
 * still active: a file whose bytes all landed but whose commit has
 * not is not done, and the bar must not claim it is (Q5). The
 * monotonic session floor lives in the widget; this is the raw
 * truth it floors.
 */
fun batchPercent(transferredBytes: Long, totalBytes: Long, activeCount: Int): Int {
    if (totalBytes <= 0L) return 0
    val raw = (transferredBytes.coerceIn(0L, totalBytes) * 100L / totalBytes).toInt()
    return if (activeCount > 0) raw.coerceAtMost(99) else raw
}
