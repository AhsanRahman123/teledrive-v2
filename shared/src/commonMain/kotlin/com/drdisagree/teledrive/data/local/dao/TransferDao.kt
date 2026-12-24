package com.drdisagree.teledrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.domain.model.TransferStage
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(transfer: TransferEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(transfers: List<TransferEntity>)

    @Query(
        """SELECT fileId FROM transfers
           WHERE fileId IN (:fileIds) AND state IN ('QUEUED', 'RUNNING', 'PAUSED')"""
    )
    suspend fun unfinishedFileIds(fileIds: List<String>): List<String>

    @Query(
        """UPDATE transfers SET backupSessionId = :sessionId
           WHERE fileId IN (:fileIds) AND state IN ('QUEUED', 'RUNNING')"""
    )
    suspend fun adoptIntoSession(fileIds: List<String>, sessionId: String)

    @Update
    suspend fun update(transfer: TransferEntity)

    @Query("SELECT * FROM transfers WHERE id = :id")
    suspend fun byId(id: String): TransferEntity?

    @Query("SELECT * FROM transfers WHERE id = :id")
    fun observeById(id: String): Flow<TransferEntity?>

    @Query(
        """SELECT * FROM transfers WHERE state IN ('QUEUED', 'RUNNING')
           ORDER BY priority DESC, createdAt ASC LIMIT :limit"""
    )
    fun observeActive(limit: Int): Flow<List<TransferEntity>>

    @Query(
        """SELECT * FROM transfers WHERE state = 'PAUSED'
           ORDER BY createdAt ASC LIMIT :limit"""
    )
    fun observePaused(limit: Int): Flow<List<TransferEntity>>

    @Query(
        """SELECT * FROM transfers WHERE state = 'FAILED'
           ORDER BY updatedAt DESC LIMIT :limit"""
    )
    fun observeFailed(limit: Int): Flow<List<TransferEntity>>

    @Query(
        """SELECT * FROM transfers WHERE state = 'COMPLETED'
           ORDER BY COALESCE(completedAt, updatedAt) DESC LIMIT :limit"""
    )
    fun observeCompleted(limit: Int): Flow<List<TransferEntity>>

    @Query("SELECT COUNT(*) FROM transfers WHERE state = :state")
    fun observeCountByState(state: TransferState): Flow<Int>

    @Query(
        """SELECT * FROM transfers
           WHERE fileId = :fileId AND state IN ('QUEUED', 'RUNNING')
           ORDER BY createdAt ASC LIMIT 1"""
    )
    fun observeActiveForFile(fileId: String): Flow<TransferEntity?>

    @Query(
        """SELECT id FROM transfers
            WHERE fileId IN (:fileIds) AND state IN ('QUEUED', 'RUNNING', 'PAUSED')"""
    )
    suspend fun unfinishedIdsForFiles(fileIds: List<String>): List<String>

    @Query("SELECT * FROM transfers WHERE state = 'QUEUED' ORDER BY priority DESC, createdAt ASC LIMIT :limit")
    suspend fun nextQueued(limit: Int): List<TransferEntity>

    @Query(
        """SELECT * FROM transfers WHERE state = 'QUEUED' AND type != :type
           ORDER BY priority DESC, createdAt ASC LIMIT :limit"""
    )
    suspend fun nextQueuedExcept(type: TransferType, limit: Int): List<TransferEntity>

    @Query(
        """SELECT * FROM transfers WHERE state = 'QUEUED' AND type IN (:types)
           ORDER BY priority DESC, createdAt ASC LIMIT :limit"""
    )
    suspend fun nextQueuedOf(types: List<TransferType>, limit: Int): List<TransferEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM transfers WHERE state = 'QUEUED' AND type = :type)")
    suspend fun hasQueued(type: TransferType): Boolean

    @Query("SELECT COUNT(*) FROM transfers WHERE state IN ('QUEUED', 'RUNNING')")
    fun observeActiveCount(): Flow<Int>

    /** pc2116 storage: unfinished transfers deferring cache-limit enforcement. */
    @Query(
        "SELECT COUNT(*) FROM transfers " +
            "WHERE state IN ('QUEUED', 'RUNNING', 'PAUSED')"
    )
    suspend fun unfinishedTransferCount(): Int

    /** vc253 upload priority: uploads actually moving or next in line. */
    @Query(
        """SELECT COUNT(*) FROM transfers
            WHERE state IN ('QUEUED', 'RUNNING')
              AND type IN ('UPLOAD', 'BACKUP')"""
    )
    suspend fun activeUploadCount(): Int

    /**
     * Batch byte totals (2026-12-24): unfinished work, queue
     * included, PLUS this batch's completed rows — completed
     * since the oldest unfinished row was queued. The old
     * unfinished-only sums dropped every finished file from
     * both sides, so overall sat at 0% / 0 B for minutes while
     * tiny files completed, and could go backwards. All-time
     * completed history (queued before this batch) stays out.
     * Never summed from a capped list.
     */
    @Query(
        """SELECT
           COALESCE(SUM(CASE WHEN state = 'COMPLETED'
               THEN sizeBytes ELSE transferredBytes END), 0)
               AS transferredBytes,
           COALESCE(SUM(sizeBytes), 0) AS totalBytes,
           COALESCE(SUM(CASE WHEN type IN ('DOWNLOAD', 'RESTORE')
               THEN 0
               WHEN state = 'COMPLETED' THEN sizeBytes
               ELSE transferredBytes END), 0) AS uploadedBytes,
           COALESCE(SUM(CASE WHEN type IN ('DOWNLOAD', 'RESTORE')
               THEN CASE WHEN state = 'COMPLETED'
                   THEN sizeBytes ELSE transferredBytes END
               ELSE 0 END), 0) AS downloadedBytes
           FROM transfers
           WHERE state IN ('QUEUED', 'RUNNING', 'PAUSED')
              OR (state = 'COMPLETED' AND createdAt >= (
                  SELECT MIN(createdAt) FROM transfers
                  WHERE state IN ('QUEUED', 'RUNNING', 'PAUSED')
              ))"""
    )
    fun observeByteTotals(): Flow<TransferByteTotalsRow>

    /**
     * The one widget snapshot (Q4+Q5, 2026-12-25): every count,
     * batch byte total, fresh speed and the oldest staged stage
     * from a single aggregate read over the whole table, so all
     * widgets and the percent can never disagree and no count is
     * summed from a capped row list. preparingCount excludes
     * RETRYING and COMMITTING rows (they have their own counts;
     * counting them as preparing too double-counted them).
     * Speeds count only rows updated inside the stale window;
     * [TransferWidgetSnapshotRow.speedFreshUntilMs] tells the UI
     * when they stop being live.
     */
    @Query(
        """SELECT
           COALESCE(SUM(state IN ('QUEUED', 'RUNNING')), 0)
               AS activeCount,
           COALESCE(SUM(state = 'RUNNING'), 0) AS runningCount,
           COALESCE(SUM(state = 'QUEUED'), 0) AS queuedCount,
           COALESCE(SUM(state = 'PAUSED'), 0) AS pausedCount,
           COALESCE(SUM(state = 'COMPLETED'), 0) AS completedCount,
           COALESCE(SUM(state = 'FAILED'), 0) AS failedCount,
           COALESCE(SUM(state = 'CANCELLED'), 0) AS cancelledCount,
           COALESCE(SUM(state = 'RUNNING'
               AND type NOT IN ('DOWNLOAD', 'RESTORE')), 0)
               AS uploadingCount,
           COALESCE(SUM(state = 'RUNNING'
               AND type IN ('DOWNLOAD', 'RESTORE')), 0)
               AS downloadingCount,
           COALESCE(SUM(state = 'RUNNING' AND stage IS NOT NULL), 0)
               AS stagedCount,
           COALESCE(SUM(state = 'RUNNING' AND stage IS NOT NULL
               AND stage NOT IN ('RETRYING', 'COMMITTING')), 0)
               AS preparingCount,
           COALESCE(SUM(state = 'RUNNING'
               AND stage = 'COMMITTING'), 0) AS committingCount,
           COALESCE(SUM(state = 'RUNNING' AND stage = 'RETRYING'), 0)
               AS retryingCount,
           COALESCE(SUM(state = 'RUNNING' AND stage IS NULL
               AND updatedAt <=
                   CAST(strftime('%s', 'now') AS INTEGER) * 1000 - 3000), 0)
               AS stalledCount,
           COALESCE(SUM(CASE
               WHEN state IN ('QUEUED', 'RUNNING', 'PAUSED')
                   THEN transferredBytes
               WHEN state = 'COMPLETED' AND createdAt >= (
                   SELECT MIN(createdAt) FROM transfers
                   WHERE state IN ('QUEUED', 'RUNNING', 'PAUSED'))
                   THEN sizeBytes
               ELSE 0 END), 0) AS transferredBytes,
           COALESCE(SUM(CASE
               WHEN state IN ('QUEUED', 'RUNNING', 'PAUSED')
                   THEN sizeBytes
               WHEN state = 'COMPLETED' AND createdAt >= (
                   SELECT MIN(createdAt) FROM transfers
                   WHERE state IN ('QUEUED', 'RUNNING', 'PAUSED'))
                   THEN sizeBytes
               ELSE 0 END), 0) AS totalBytes,
           COALESCE(SUM(CASE
               WHEN type IN ('DOWNLOAD', 'RESTORE') THEN 0
               WHEN state IN ('QUEUED', 'RUNNING', 'PAUSED')
                   THEN transferredBytes
               WHEN state = 'COMPLETED' AND createdAt >= (
                   SELECT MIN(createdAt) FROM transfers
                   WHERE state IN ('QUEUED', 'RUNNING', 'PAUSED'))
                   THEN sizeBytes
               ELSE 0 END), 0) AS uploadedBytes,
           COALESCE(SUM(CASE
               WHEN type NOT IN ('DOWNLOAD', 'RESTORE') THEN 0
               WHEN state IN ('QUEUED', 'RUNNING', 'PAUSED')
                   THEN transferredBytes
               WHEN state = 'COMPLETED' AND createdAt >= (
                   SELECT MIN(createdAt) FROM transfers
                   WHERE state IN ('QUEUED', 'RUNNING', 'PAUSED'))
                   THEN sizeBytes
               ELSE 0 END), 0) AS downloadedBytes,
           COALESCE(SUM(CASE WHEN state = 'RUNNING'
               AND updatedAt >
                   CAST(strftime('%s', 'now') AS INTEGER) * 1000 - 3000
               THEN speedBytesPerSecond ELSE 0 END), 0)
               AS speedBytesPerSecond,
           COALESCE(SUM(CASE WHEN state = 'RUNNING'
               AND type NOT IN ('DOWNLOAD', 'RESTORE')
               AND updatedAt >
                   CAST(strftime('%s', 'now') AS INTEGER) * 1000 - 3000
               THEN speedBytesPerSecond ELSE 0 END), 0)
               AS uploadSpeedBytesPerSecond,
           COALESCE(SUM(CASE WHEN state = 'RUNNING'
               AND type IN ('DOWNLOAD', 'RESTORE')
               AND updatedAt >
                   CAST(strftime('%s', 'now') AS INTEGER) * 1000 - 3000
               THEN speedBytesPerSecond ELSE 0 END), 0)
               AS downloadSpeedBytesPerSecond,
           COALESCE(MAX(CASE WHEN state = 'RUNNING'
               AND speedBytesPerSecond > 0
               THEN updatedAt + 3000 ELSE 0 END), 0)
               AS speedFreshUntilMs,
           COALESCE(SUM(state = 'RUNNING' AND stage IS NULL
               AND type NOT IN ('DOWNLOAD', 'RESTORE')
               AND updatedAt >
                   CAST(strftime('%s', 'now') AS INTEGER) * 1000 - 3000), 0)
               AS movingUploadingCount,
           COALESCE(SUM(state = 'RUNNING' AND stage IS NULL
               AND type IN ('DOWNLOAD', 'RESTORE')
               AND updatedAt >
                   CAST(strftime('%s', 'now') AS INTEGER) * 1000 - 3000), 0)
               AS movingDownloadingCount,
           GROUP_CONCAT(CASE WHEN state = 'RUNNING'
               AND stage IS NULL
               AND type NOT IN ('DOWNLOAD', 'RESTORE')
               AND updatedAt >
                   CAST(strftime('%s', 'now') AS INTEGER) * 1000 - 3000
               THEN updatedAt + 3000 END)
               AS movingUploadFreshUntilMs,
           GROUP_CONCAT(CASE WHEN state = 'RUNNING'
               AND stage IS NULL
               AND type IN ('DOWNLOAD', 'RESTORE')
               AND updatedAt >
                   CAST(strftime('%s', 'now') AS INTEGER) * 1000 - 3000
               THEN updatedAt + 3000 END)
               AS movingDownloadFreshUntilMs,
           (SELECT stage FROM transfers
               WHERE state = 'RUNNING' AND stage IS NOT NULL
               ORDER BY createdAt ASC, id ASC LIMIT 1) AS stage
           FROM transfers"""
    )
    fun observeWidgetSnapshot(): Flow<TransferWidgetSnapshotRow>

    /**
     * Commit marker (Q5): the first write after Telegram confirms
     * a post, before the file mapping lands. A kill after this is
     * reconciled by message id, never resent blind.
     */
    @Query(
        """UPDATE transfers SET stage = 'COMMITTING', chatId = :chatId,
           messageId = :messageId, remoteFileId = :remoteFileId,
           speedBytesPerSecond = 0, updatedAt = :updatedAt
           WHERE id = :id AND state = 'RUNNING'"""
    )
    suspend fun setCommitting(
        id: String,
        chatId: Long?,
        messageId: Long?,
        remoteFileId: String?,
        updatedAt: Long
    ): Int

    /** The committed message is gone from Telegram: forget the
     *  marker so the upload runs again from the local copy. */
    @Query(
        """UPDATE transfers SET stage = NULL, messageId = NULL,
           remoteFileId = NULL, transferredBytes = 0,
           updatedAt = :updatedAt
           WHERE id = :id AND state = 'RUNNING'"""
    )
    suspend fun clearCommitMarker(id: String, updatedAt: Long): Int

    @Query(
        """SELECT * FROM transfers
           WHERE type = 'DOWNLOAD' AND fileId IS NOT NULL AND state IN ('QUEUED', 'RUNNING')"""
    )
    fun observeActiveDownloads(): Flow<List<TransferEntity>>

    @Query("UPDATE transfers SET priority = :priority, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPriority(id: String, priority: Int, updatedAt: Long)

    /** Incoming queue in claim order, for priority moves and drag reorder. */
    @Query(
        """SELECT * FROM transfers
           WHERE type IN ('DOWNLOAD', 'RESTORE') AND state IN ('QUEUED', 'RUNNING', 'PAUSED')
           ORDER BY priority DESC, createdAt ASC"""
    )
    suspend fun incomingQueueOrder(): List<TransferEntity>

    /** Outgoing queue in claim order, for priority moves and drag reorder. */
    @Query(
        """SELECT * FROM transfers
           WHERE type NOT IN ('DOWNLOAD', 'RESTORE') AND state IN ('QUEUED', 'RUNNING', 'PAUSED')
           ORDER BY priority DESC, createdAt ASC"""
    )
    suspend fun outgoingQueueOrder(): List<TransferEntity>

    @Query("UPDATE transfers SET localPath = :localPath WHERE id = :id")
    suspend fun setLocalPath(id: String, localPath: String?)

    /** Stage writes land only while the row is still running: a
     *  cancel/pause that already settled the row wins, always. */
    @Query(
        """UPDATE transfers SET stage = :stage, speedBytesPerSecond = 0,
           updatedAt = :updatedAt WHERE id = :id AND state = 'RUNNING'"""
    )
    suspend fun setStage(id: String, stage: TransferStage?, updatedAt: Long)

    /** Retry wait: reason + countdown on the row, only while still running. */
    @Query(
        """UPDATE transfers SET stage = 'RETRYING', errorMessage = :error,
           speedBytesPerSecond = 0, updatedAt = :updatedAt
           WHERE id = :id AND state = 'RUNNING'"""
    )
    suspend fun setRetryWait(id: String, error: String, updatedAt: Long): Int

    /** Progress lands only while running (see setStage). */
    @Query(
        """UPDATE transfers SET transferredBytes = :transferred, speedBytesPerSecond = :speed,
           stage = NULL, errorMessage = NULL,
           updatedAt = :updatedAt WHERE id = :id AND state = 'RUNNING'"""
    )
    suspend fun updateProgress(id: String, transferred: Long, speed: Long, updatedAt: Long)

    @Query("UPDATE transfers SET state = :state, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setState(id: String, state: TransferState, updatedAt: Long)

    /**
     * Compare-and-set state transition: moves the row to [to] only while it
     * is still in one of [from]; returns how many rows moved. Pause, resume,
     * claim and the drainer's outcome writes all go through this so a user
     * action landing mid-unwind (resume during pause, #13) can never be
     * overwritten by a stale writer.
     */
    @Query(
        """UPDATE transfers SET state = :to, updatedAt = :updatedAt
           WHERE id = :id AND state IN (:from)"""
    )
    suspend fun transitionState(
        id: String,
        from: List<TransferState>,
        to: TransferState,
        updatedAt: Long
    ): Int

    /** Terminal failure, only while the row is still the running one. */
    @Query(
        """UPDATE transfers SET state = :state, errorMessage = :error, stage = NULL,
           speedBytesPerSecond = 0, updatedAt = :updatedAt
           WHERE id = :id AND state = 'RUNNING'"""
    )
    suspend fun setFailedIfRunning(
        id: String,
        state: TransferState,
        error: String?,
        updatedAt: Long
    ): Int

    /** Retry reset, only from a settled failure/cancel. */
    @Query(
        """UPDATE transfers SET state = 'QUEUED', transferredBytes = 0,
           errorMessage = NULL, updatedAt = :updatedAt
           WHERE id = :id AND state IN ('FAILED', 'CANCELLED')"""
    )
    suspend fun requeueIfSettled(id: String, updatedAt: Long): Int

    @Query(
        """UPDATE transfers SET state = :state, errorMessage = :error, stage = NULL,
           speedBytesPerSecond = 0, updatedAt = :updatedAt
           WHERE id = :id"""
    )
    suspend fun setFailed(id: String, state: TransferState, error: String?, updatedAt: Long)

    /** Completion lands only from RUNNING: a cancel pressed at
     *  the finish line wins and the row stays cancelled. */
    @Query(
        """UPDATE transfers SET state = :completed, transferredBytes = sizeBytes,
           stage = NULL, errorMessage = NULL, speedBytesPerSecond = 0,
           completedAt = :completedAt, updatedAt = :completedAt
           WHERE id = :id AND state = 'RUNNING'"""
    )
    suspend fun setCompleted(
        id: String,
        completedAt: Long,
        completed: TransferState = TransferState.COMPLETED
    ): Int

    @Query("UPDATE transfers SET state = 'QUEUED', telegramFileId = NULL WHERE state = 'RUNNING'")
    suspend fun requeueRunning()

    @Query("DELETE FROM transfers WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM transfers WHERE state IN ('COMPLETED', 'CANCELLED')")
    suspend fun clearFinished()

    @Query(
        """UPDATE transfers SET state = 'PAUSED', updatedAt = :now
           WHERE state IN ('QUEUED', 'RUNNING')"""
    )
    suspend fun pauseAll(now: Long): Int

    @Query(
        """UPDATE transfers SET state = 'QUEUED', updatedAt = :now
           WHERE state = 'PAUSED'"""
    )
    suspend fun resumeAll(now: Long): Int

    @Query(
        """UPDATE transfers SET state = 'CANCELLED', updatedAt = :now
           WHERE state IN ('QUEUED', 'RUNNING', 'PAUSED', 'FAILED')"""
    )
    suspend fun cancelAll(now: Long): Int

    @Query("SELECT * FROM transfers WHERE backupSessionId = :sessionId")
    suspend fun bySession(sessionId: String): List<TransferEntity>
}

/** Room row for [TransferDao.observeWidgetSnapshot]. */
data class TransferWidgetSnapshotRow(
    val activeCount: Int,
    val runningCount: Int,
    val queuedCount: Int,
    val pausedCount: Int,
    val completedCount: Int,
    val failedCount: Int,
    val cancelledCount: Int,
    val uploadingCount: Int,
    val downloadingCount: Int,
    val stagedCount: Int,
    val preparingCount: Int,
    val committingCount: Int,
    val retryingCount: Int,
    val stalledCount: Int,
    val transferredBytes: Long,
    val totalBytes: Long,
    val uploadedBytes: Long,
    val downloadedBytes: Long,
    val speedBytesPerSecond: Long,
    val uploadSpeedBytesPerSecond: Long,
    val downloadSpeedBytesPerSecond: Long,
    val speedFreshUntilMs: Long,
    val stage: TransferStage?,
    val movingUploadingCount: Int,
    val movingDownloadingCount: Int,
    /** Comma-joined freshness expiries, one per moving row. */
    val movingUploadFreshUntilMs: String?,
    val movingDownloadFreshUntilMs: String?
)

/** Room row for [TransferDao.observeByteTotals]. */
data class TransferByteTotalsRow(
    val transferredBytes: Long,
    val totalBytes: Long,
    val uploadedBytes: Long,
    val downloadedBytes: Long
)
