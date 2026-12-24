package com.drdisagree.teledrive.domain.repository

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferByteTotals
import com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot
import com.drdisagree.teledrive.domain.model.TransferSection
import kotlinx.coroutines.flow.Flow

interface TransferRepository {

    /** Bounded, because a backup can queue tens of thousands of transfers. */
    fun observeSection(section: TransferSection, limit: Int): Flow<List<TransferTask>>

    fun observeSectionCount(section: TransferSection): Flow<Int>

    fun observeActiveCount(): Flow<Int>

    /** Overall byte totals incl. queue; see [TransferByteTotals]. */
    fun observeByteTotals(): Flow<TransferByteTotals> =
        kotlinx.coroutines.flow.flowOf(TransferByteTotals())

    /**
     * The one transfer snapshot (Q4+Q5): every count, total,
     * speed and percent from a single aggregate read. Widgets
     * render this and keep no counts of their own.
     */
    fun observeWidgetSnapshot(): Flow<TransferWidgetSnapshot> =
        kotlinx.coroutines.flow.flowOf(TransferWidgetSnapshot())

    fun observeActiveForFile(fileId: String): Flow<TransferTask?>

    fun observeActiveDownloads(): Flow<List<TransferTask>>

    suspend fun enqueueUpload(fileId: String, priority: Int = 0): AppResult<String>

    suspend fun enqueuePendingUploads(): AppResult<Int>

    /**
     * Checks are answered once per run and rows written in batches, so a large scan avoids a round
     * trip per file.
     */
    suspend fun enqueueBackupBatch(fileIds: List<String>, sessionId: String): AppResult<Int>

    suspend fun enqueueDownload(fileId: String, priority: Int = 0): AppResult<String>

    suspend fun pause(id: String)

    suspend fun resume(id: String)

    suspend fun cancel(id: String)

    suspend fun cancelForFiles(fileIds: List<String>)

    suspend fun retry(id: String)

    suspend fun pauseAll()

    suspend fun resumeAll()

    suspend fun cancelAll()

    suspend fun clearFinished()

    /** Row-menu priority step; incoming transfers move within the saved queue order. */
    suspend fun setPriority(id: String, priority: Int) = Unit

    /** Persist a drag-reordered incoming queue (ids in the new claim order). */
    suspend fun reorderDownloads(orderedIds: List<String>) = Unit

    suspend fun moveDownloadToTop(id: String) = Unit

    /** Persist a drag-reordered queue (ids in the new claim order), either direction. */
    suspend fun reorderTransfers(orderedIds: List<String>, incoming: Boolean) = Unit

    /** Move one queued/running transfer to the front of its direction's queue. */
    suspend fun moveTransferToTop(id: String) = Unit

    suspend fun recoverOrphanedTransfers()
}
