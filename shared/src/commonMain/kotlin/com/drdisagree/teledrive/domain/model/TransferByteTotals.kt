package com.drdisagree.teledrive.domain.model

/**
 * Repository-level BATCH byte totals (2026-12-24): unfinished
 * work (queued, running, paused) plus this batch's completed
 * rows, for the transfer widget's overall percent. Finished
 * files stay in both sums, so the percent climbs truthfully
 * instead of sitting at 0% while files complete. Summing a
 * capped task list would lie when a backup queues thousands,
 * so these come from one aggregate query. Uploaded /
 * downloaded are the transferred bytes by direction (the mobile
 * panel's queue totals line).
 */
data class TransferByteTotals(
    val transferredBytes: Long = 0,
    val totalBytes: Long = 0,
    val uploadedBytes: Long = 0,
    val downloadedBytes: Long = 0
)
