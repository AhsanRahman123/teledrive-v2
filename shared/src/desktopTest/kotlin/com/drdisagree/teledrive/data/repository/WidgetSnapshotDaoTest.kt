package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.domain.model.TransferStage
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Q4 one-snapshot proof: every widget number from one aggregate
 * read — running count beyond the old 50-row cap, batch totals
 * excluding old history, fresh speeds only, oldest stage.
 */
class WidgetSnapshotDaoTest {

    private val harness = SyncHarness()
    private val transfers = harness.database.transferDao()

    @After
    fun tearDown() = harness.close()

    private fun row(
        id: String,
        state: TransferState,
        type: TransferType = TransferType.UPLOAD,
        size: Long = 100,
        transferred: Long = 0,
        speed: Long = 0,
        stage: TransferStage? = null,
        createdAt: Long,
        updatedAt: Long
    ) = TransferEntity(
        id = id,
        type = type,
        fileId = null,
        displayName = id,
        localPath = null,
        chatId = TEST_CHAT,
        messageId = null,
        remoteFileId = null,
        sizeBytes = size,
        transferredBytes = transferred,
        state = state,
        speedBytesPerSecond = speed,
        stage = stage,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    @Test
    fun `snapshot counts totals speeds and stage in one read`() =
        runBlocking {
            val now = System.currentTimeMillis()
            val batchStart = now - 60_000
            // Old completed history: counted, never in batch totals.
            transfers.upsert(
                row(
                    "old-done", TransferState.COMPLETED, size = 999_999,
                    transferred = 999_999,
                    createdAt = batchStart - 10_000, updatedAt = batchStart
                )
            )
            // This batch's completed row: in totals at full size.
            transfers.upsert(
                row(
                    "batch-done", TransferState.COMPLETED, size = 200,
                    transferred = 200,
                    createdAt = batchStart + 65, updatedAt = now
                )
            )
            // 60 queued ahead of the running rows (old cap hid them).
            repeat(60) { i ->
                transfers.upsert(
                    row(
                        "queued-$i", TransferState.QUEUED,
                        createdAt = batchStart + 2 + i, updatedAt = now
                    )
                )
            }
            // 4 moving uploads, 1 staged download, 1 stale upload.
            repeat(4) { i ->
                transfers.upsert(
                    row(
                        "run-up-$i", TransferState.RUNNING, size = 100,
                        transferred = 50, speed = 1_000,
                        createdAt = batchStart + 100 + i, updatedAt = now
                    )
                )
            }
            transfers.upsert(
                row(
                    "run-down-staged", TransferState.RUNNING,
                    type = TransferType.DOWNLOAD, size = 300,
                    stage = TransferStage.SEALING,
                    createdAt = batchStart + 50, updatedAt = now
                )
            )
            transfers.upsert(
                row(
                    "run-stale", TransferState.RUNNING, size = 100,
                    transferred = 10, speed = 9_999,
                    createdAt = batchStart + 60,
                    updatedAt = now - 60_000
                )
            )
            transfers.upsert(
                row(
                    "paused-1", TransferState.PAUSED, size = 100,
                    transferred = 25,
                    createdAt = batchStart + 70, updatedAt = now
                )
            )
            transfers.upsert(
                row(
                    "failed-1", TransferState.FAILED,
                    createdAt = batchStart + 80, updatedAt = now
                )
            )

            val snap = transfers.observeWidgetSnapshot().first()

            assertEquals(66, snap.activeCount)
            assertEquals(6, snap.runningCount)
            assertEquals(60, snap.queuedCount)
            assertEquals(1, snap.pausedCount)
            assertEquals(2, snap.completedCount)
            assertEquals(1, snap.failedCount)
            assertEquals(5, snap.uploadingCount)
            assertEquals(1, snap.downloadingCount)
            assertEquals(1, snap.stagedCount)
            assertEquals(1, snap.stalledCount)
            // Active truth: only the 4 fresh unstaged uploads
            // move. The staged download and stale upload are
            // running, never active, never direction truth.
            assertEquals(4, snap.movingUploadingCount)
            assertEquals(0, snap.movingDownloadingCount)
            val expiries = snap.movingUploadFreshUntilMs
                ?.split(',')?.mapNotNull { it.toLongOrNull() }
                ?: emptyList()
            assertEquals(4, expiries.size)
            assertTrue(expiries.all { it > now })
            assertTrue(
                snap.movingDownloadFreshUntilMs.isNullOrEmpty()
            )
            assertEquals(TransferStage.SEALING, snap.stage)
            // Fresh speed only: 4 x 1000, stale 9999 excluded.
            assertEquals(4_000L, snap.speedBytesPerSecond)
            assertEquals(4_000L, snap.uploadSpeedBytesPerSecond)
            assertEquals(0L, snap.downloadSpeedBytesPerSecond)
            assertTrue(snap.speedFreshUntilMs > now)
            // Batch totals: queued 6000 + running 800 + paused 100
            // + batch-done 200; old history excluded.
            assertEquals(7_100L, snap.totalBytes)
            // Transferred: batch-done 200 + moving 200 + stale 10
            // + paused 25.
            assertEquals(435L, snap.transferredBytes)
            assertEquals(435L, snap.uploadedBytes)
            assertEquals(0L, snap.downloadedBytes)
        }

    @Test
    fun `empty table snapshot is all zero`() = runBlocking {
        val snap = transfers.observeWidgetSnapshot().first()
        assertEquals(0, snap.activeCount)
        assertEquals(0L, snap.totalBytes)
        assertEquals(null, snap.stage)
    }
}
