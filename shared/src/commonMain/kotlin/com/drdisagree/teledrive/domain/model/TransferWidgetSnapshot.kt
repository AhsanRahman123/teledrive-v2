package com.drdisagree.teledrive.domain.model

/**
 * One transfer snapshot for every widget (Q4, 2026-12-25): all
 * counts, byte totals, fresh speeds and the stage word come from
 * ONE aggregate database read, so the strip, bubble and Show pill
 * can never disagree and no count is summed from a capped row
 * list (the old running count came from the first 50 active
 * rows, so queued rows ahead of running ones hid them).
 *
 * [speedFreshUntilMs] is when the summed speeds stop being live
 * information (newest running update + the stale window); the UI
 * clock zeroes speeds after it without another database read.
 * [stage] is the oldest staged running row's stage; it only
 * becomes the headline while no bytes move.
 *
 * Active truth (guardian HOLD 2026-12-25): [movingUploadingCount]
 * / [movingDownloadingCount] count only running rows with fresh
 * progress and no stage — staged and stale rows never count as
 * active and never name the headline direction. Each moving row
 * also carries its freshness expiry ([movingUploadFreshUntilMs] /
 * [movingDownloadFreshUntilMs], one entry per row from the same
 * aggregate read) so the UI clock can age a row out of active
 * into stalled exactly when its progress goes stale, without
 * another database read.
 */
data class TransferWidgetSnapshot(
    val activeCount: Int = 0,
    val runningCount: Int = 0,
    val queuedCount: Int = 0,
    val pausedCount: Int = 0,
    val completedCount: Int = 0,
    val failedCount: Int = 0,
    val cancelledCount: Int = 0,
    val uploadingCount: Int = 0,
    val downloadingCount: Int = 0,
    /** Running rows still in a stage (no bytes moving). */
    val stagedCount: Int = 0,
    /** Staged rows that are neither retrying nor committing:
     *  preparing never double-counts those two (Q5 HOLD). */
    val preparingCount: Int = 0,
    /** Running rows whose Telegram post landed, commit landing. */
    val committingCount: Int = 0,
    val retryingCount: Int = 0,
    val stalledCount: Int = 0,
    val transferredBytes: Long = 0,
    val totalBytes: Long = 0,
    val uploadedBytes: Long = 0,
    val downloadedBytes: Long = 0,
    val speedBytesPerSecond: Long = 0,
    val uploadSpeedBytesPerSecond: Long = 0,
    val downloadSpeedBytesPerSecond: Long = 0,
    val speedFreshUntilMs: Long = 0,
    val stage: TransferStage? = null,
    /** Fresh, unstaged running uploads at read time. */
    val movingUploadingCount: Int = 0,
    /** Fresh, unstaged running downloads at read time. */
    val movingDownloadingCount: Int = 0,
    /** Freshness expiry (updatedAt + stale window) of each
     *  moving upload row, for exact aging on the UI clock. */
    val movingUploadFreshUntilMs: List<Long> = emptyList(),
    val movingDownloadFreshUntilMs: List<Long> = emptyList()
) {
    /** Running rows whose bytes are actually moving at read
     *  time: fresh and unstaged, never staged or stale. */
    val movingCount: Int
        get() = movingUploadingCount + movingDownloadingCount

    /** Percent of confirmed batch bytes; see [batchPercent]. */
    val percent: Int
        get() = batchPercent(transferredBytes, totalBytes, activeCount)
}

/**
 * Batch percent from confirmed bytes (Q5). Never 100 while
 * anything is still active: a file whose bytes all landed but
 * whose commit has not is not done, and the bar must not claim
 * it is. The monotonic session floor lives in the widget; this
 * is the raw truth it floors.
 */
fun batchPercent(transferredBytes: Long, totalBytes: Long, activeCount: Int): Int {
    if (totalBytes <= 0L) return 0
    val raw = (transferredBytes.coerceIn(0L, totalBytes) * 100L / totalBytes).toInt()
    return if (activeCount > 0) raw.coerceAtMost(99) else raw
}
