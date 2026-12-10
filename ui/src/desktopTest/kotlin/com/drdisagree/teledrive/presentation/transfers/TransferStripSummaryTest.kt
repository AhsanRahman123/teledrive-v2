package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferStripSummaryTest {

    private fun task(
        type: TransferType,
        state: TransferState,
        transferred: Long,
        size: Long
    ) = TransferTask(
        id = "$type-$state-$transferred",
        type = type,
        fileId = null,
        displayName = "file",
        sizeBytes = size,
        transferredBytes = transferred,
        state = state,
        priority = 0,
        errorMessage = null,
        speedBytesPerSecond = 0,
        createdAt = 0,
        updatedAt = 0,
        completedAt = null
    )

    @Test
    fun `byte totals cover running tasks only, counts stay true`() {
        val summary = transferStripSummary(
            activeTasks = listOf(
                task(TransferType.DOWNLOAD, TransferState.RUNNING, 50, 100),
                task(TransferType.UPLOAD, TransferState.RUNNING, 25, 100),
                task(TransferType.BACKUP, TransferState.QUEUED, 0, 10_000)
            ),
            activeCount = 5_000,
            pausedCount = 2
        )
        assertTrue(summary.visible)
        assertEquals(2, summary.runningCount)
        assertEquals(1, summary.downloadingCount)
        assertEquals(1, summary.uploadingCount)
        assertEquals(4_998, summary.queuedCount)
        assertEquals(75L, summary.transferredBytes)
        assertEquals(200L, summary.totalBytes)
        assertEquals(37, summary.percent)
    }

    @Test
    fun `hidden with nothing active or paused`() {
        val summary = transferStripSummary(emptyList(), activeCount = 0, pausedCount = 0)
        assertFalse(summary.visible)
        assertEquals(0, summary.percent)
    }

    @Test
    fun `paused only still shows, for the resume control`() {
        val summary = transferStripSummary(emptyList(), activeCount = 0, pausedCount = 3)
        assertTrue(summary.visible)
        assertEquals(0, summary.queuedCount)
    }
}
