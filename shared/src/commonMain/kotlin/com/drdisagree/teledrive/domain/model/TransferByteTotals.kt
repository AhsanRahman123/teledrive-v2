package com.drdisagree.teledrive.domain.model

/**
 * Repository-level byte totals over all unfinished work (queued,
 * running and paused), for the transfer widget's overall percent.
 * Summing a capped task list would lie when a backup queues
 * thousands, so these come from one aggregate query. Uploaded /
 * downloaded are the transferred bytes by direction (the mobile
 * panel's queue totals line).
 */
data class TransferByteTotals(
    val transferredBytes: Long = 0,
    val totalBytes: Long = 0,
    val uploadedBytes: Long = 0,
    val downloadedBytes: Long = 0
)
