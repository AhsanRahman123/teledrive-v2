package com.drdisagree.teledrive.domain.repository

import com.drdisagree.teledrive.core.common.AppResult
import kotlinx.coroutines.flow.Flow

interface SyncRepository {

    val syncing: Flow<Boolean>

    /**
     * True while any sync writer is running, quiet catch-up and
     * live-change batches included ([syncing] only covers the
     * visible runs). The WAL idle tick gates its TRUNCATE on this
     * so it never queues on the writer connection mid-sync.
     */
    val writersActive: Flow<Boolean>
        get() = syncing

    /**
     * Shutdown: refuse new sync writers, cancel the in-flight
     * ones, and await them up to [timeoutMs]. True when no writer
     * remains. Implementations without in-process writers keep
     * this default.
     */
    suspend fun stopWritersAndAwait(timeoutMs: Long): Boolean = true

    val indexedSoFar: Flow<Int>

    val lockedFileCounts: Flow<Map<Long, Int>>

    /**
     * Safe after a local wipe: rows whose message vanished become local-only, missing documents are
     * inserted.
     */
    suspend fun fullResync(): AppResult<SyncStats>

    suspend fun incrementalSync(): AppResult<SyncStats>

    /** Runs on every start, so a drive that failed to index during setup does not stay empty. */
    suspend fun syncOnStart(): AppResult<SyncStats>

    /**
     * Renames and moves edit existing messages, which [incrementalSync] never reads.
     * Reports no progress, and returns null when skipped.
     */
    suspend fun catchUpWithRemote(): AppResult<SyncStats>?

    /** Runs until canceled, while the app is in the foreground. */
    suspend fun followRemoteChanges()
}
