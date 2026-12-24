package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Q5: widget counts and percent come from one snapshot, never
 * from the display list capped at 50 rows, and percent is never
 * 100 while anything is still active/committing.
 */
class TransferWidgetSnapshotSummaryTest {

    @Test
    fun `counts come from the snapshot not the capped list`() {
        val snapshot = TransferWidgetSnapshot(
            activeCount = 500,
            queuedCount = 494,
            runningCount = 6,
            pausedCount = 2,
            completedCount = 120,
            failedCount = 3,
            retryingCount = 1,
            stagedCount = 3,
            preparingCount = 2,
            movingUploadingCount = 4,
            speedFreshUntilMs = Long.MAX_VALUE,
            uploadingCount = 6,
            downloadingCount = 0,
            transferredBytes = 500_000,
            totalBytes = 1_000_000,
            uploadedBytes = 500_000,
            downloadedBytes = 0
        )
        val summary = transferStripSummary(snapshot = snapshot)
        assertEquals(500, summary.activeCount)
        assertEquals(6, summary.runningCount)
        assertEquals(494, summary.queuedCount)
        assertEquals(2, summary.pausedCount)
        assertEquals(120, summary.completedCount)
        assertEquals(3, summary.failedCount)
        assertEquals(1, summary.retryingCount)
        assertEquals(4, summary.movingCount)
        assertEquals(2, summary.preparingCount)
        assertEquals(50, summary.percent)
        assertEquals(
            "6 running · 494 waiting", transferHeadline(summary)
        )
    }

    @Test
    fun `percent caps at 99 while a commit is still landing`() {
        val snapshot = TransferWidgetSnapshot(
            activeCount = 1,
            queuedCount = 0,
            runningCount = 1,
            stagedCount = 1,
            committingCount = 1,
            uploadingCount = 1,
            transferredBytes = 1_000_000,
            totalBytes = 1_000_000,
            uploadedBytes = 1_000_000
        )
        val summary = transferStripSummary(snapshot = snapshot)
        assertEquals(99, summary.percent)
        // Even a stale session floor of 100 cannot break the cap.
        assertEquals(99, summary.copy(percentFloor = 100).percent)
    }
}
