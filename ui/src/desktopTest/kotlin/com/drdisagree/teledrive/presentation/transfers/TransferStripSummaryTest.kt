package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.domain.model.TransferStage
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
        size: Long,
        speed: Long = 0,
        updatedAt: Long = 0,
        stage: TransferStage? = null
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
        speedBytesPerSecond = speed,
        createdAt = 0,
        updatedAt = updatedAt,
        stage = stage,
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
    fun `stale speed is not shown as live, retrying and stalled are counted`() {
        val now = 1_000_000L
        val summary = transferStripSummary(
            activeTasks = listOf(
                // Fresh: its speed is live.
                task(
                    TransferType.DOWNLOAD, TransferState.RUNNING, 50, 100,
                    speed = 2_000, updatedAt = now - 1_000
                ),
                // Stalled: no update for a minute, no stage explaining it.
                task(
                    TransferType.UPLOAD, TransferState.RUNNING, 27, 100,
                    speed = 9_999, updatedAt = now - 60_000
                ),
                // Retrying: waiting out backoff, named as such.
                task(
                    TransferType.UPLOAD, TransferState.RUNNING, 10, 100,
                    speed = 0, updatedAt = now - 60_000,
                    stage = TransferStage.RETRYING
                )
            ),
            activeCount = 3,
            pausedCount = 0,
            nowMs = now
        )
        assertEquals(2_000L, summary.speedBytesPerSecond)
        assertEquals(1, summary.stalledCount)
        assertEquals(1, summary.retryingCount)
    }

    @Test
    fun `queued download alone makes the strip visible`() {
        val summary = transferStripSummary(
            activeTasks = listOf(
                task(TransferType.DOWNLOAD, TransferState.QUEUED, 0, 100)
            ),
            activeCount = 1,
            pausedCount = 0
        )
        assertTrue(summary.visible)
        assertEquals(1, summary.queuedCount)
    }

    @Test
    fun `paused only still shows, for the resume control`() {
        val summary = transferStripSummary(emptyList(), activeCount = 0, pausedCount = 3)
        assertTrue(summary.visible)
        assertEquals(0, summary.queuedCount)
    }
}
