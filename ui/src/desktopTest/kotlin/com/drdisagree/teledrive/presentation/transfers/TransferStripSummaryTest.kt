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
    fun `overall byte totals include the queue, counts stay true`() {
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
        // Overall includes the queued backup (mobile rule): the
        // percent must not jump as queued tasks start.
        assertEquals(75L, summary.transferredBytes)
        assertEquals(10_200L, summary.totalBytes)
        assertEquals(0, summary.percent)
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
        // Direction truth: only the fresh download moves; the
        // stale + retrying uploads never headline Uploading.
        assertEquals(1, summary.movingCount)
        assertEquals(0, summary.movingUploadingCount)
        assertEquals(1, summary.movingDownloadingCount)
        // Preparing excludes retrying (own count, never double).
        assertEquals(0, summary.preparingCount)
        assertEquals(
            WidgetMoment.DOWNLOADING, widgetMoment(summary)
        )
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
    fun `speed older than three seconds is not live`() {
        val now = 1_000_000L
        val summary = transferStripSummary(
            activeTasks = listOf(
                task(
                    TransferType.UPLOAD, TransferState.RUNNING, 27, 100,
                    speed = 11_000_000, updatedAt = now - 4_000
                )
            ),
            activeCount = 1,
            pausedCount = 0,
            nowMs = now
        )
        assertEquals(0L, summary.speedBytesPerSecond)
        assertEquals(1, summary.stalledCount)
        assertEquals(0, summary.movingCount)
        assertEquals(WidgetMoment.STALLED, widgetMoment(summary))
    }

    @Test
    fun `idle line says what mobile says`() {
        val summary = transferStripSummary(
            emptyList(), activeCount = 0, pausedCount = 1,
            completedCount = 36, failedCount = 2
        )
        assertEquals("36 completed · 2 failed · 1 paused", idleSummaryLine(summary))
        assertEquals(
            "No active transfers",
            idleSummaryLine(transferStripSummary(emptyList(), 0, 0))
        )
    }

    @Test
    fun `widget colour follows accent, custom wins when picked`() {
        val accent = 0xFF008080.toInt()
        val custom = 0xFF123456.toInt()
        assertEquals(accent, transferWidgetColorArgb(0, custom, accent))
        assertEquals(custom, transferWidgetColorArgb(-1, custom, accent))
        assertEquals(accent, transferWidgetColorArgb(-1, 0, accent))
        assertEquals(0xFF2F6FDE.toInt(), transferWidgetColorArgb(1, custom, accent))
    }

    @Test
    fun `bubble offset never clips past the window edge`() {
        val margin = androidx.compose.ui.unit.Dp(12f)
        val max = androidx.compose.ui.unit.Dp(500f)
        assertEquals(margin, clampBubbleOffset(androidx.compose.ui.unit.Dp(-40f), margin, max))
        assertEquals(max, clampBubbleOffset(androidx.compose.ui.unit.Dp(900f), margin, max))
        assertEquals(
            androidx.compose.ui.unit.Dp(200f),
            clampBubbleOffset(androidx.compose.ui.unit.Dp(200f), margin, max)
        )
    }

    @Test
    fun `paused only still shows, for the resume control`() {
        val summary = transferStripSummary(emptyList(), activeCount = 0, pausedCount = 3)
        assertTrue(summary.visible)
        assertEquals(0, summary.queuedCount)
    }
}
