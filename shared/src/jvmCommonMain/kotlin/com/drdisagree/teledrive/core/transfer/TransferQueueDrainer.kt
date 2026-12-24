package com.drdisagree.teledrive.core.transfer

import com.drdisagree.teledrive.core.network.NetworkMonitor
import com.drdisagree.teledrive.core.network.NetworkStatus
import com.drdisagree.teledrive.core.power.PowerMonitor
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.TransferDao
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Transient failures retry with exponential backoff; rate limits wait the server-given delay. */
class TransferQueueDrainer(
    private val transferDao: TransferDao,
    private val fileDao: FileDao,
    private val transferExecutor: TransferRunner,
    private val backupSessionTracker: BackupSessionTracker,
    private val settingsRepository: SettingsRepository,
    private val networkMonitor: NetworkMonitor,
    private val powerMonitor: PowerMonitor,
    private val backupResumeScheduler: BackupResumeScheduler,
    private val messages: TransferErrorMessages? = null
) {

    /**
     * pc2116 storage: cache-limit enforcement on drain, set by the
     * platform entry point to a fire-and-forget launcher so uploads
     * are never blocked or stalled by enforcement.
     */
    @Volatile
    var onQueueDrained: (() -> Unit)? = null

    private val claimLock = Mutex()
    private val executing = mutableMapOf<String, TransferType>()

    suspend fun drain(
        isStopped: () -> Boolean,
        onTerminalFailure: suspend (TransferEntity) -> Unit,
        onCompleted: suspend (TransferEntity) -> Unit = {}
    ): TransferDrainResult {
        var interrupted = false
        var backupsHeld = false

        coroutineScope {
            // One slot per possible simultaneous transfer across both
            // directions; each slot claims only work its direction's
            // limit still allows (see claimNextQueued).
            List(MAX_CONCURRENCY * 2) { slot ->
                launch {
                    while (true) {
                        if (isStopped()) {
                            interrupted = true
                            return@launch
                        }
                        val prefs = settingsRepository.preferences.first()
                        if (slot >= concurrencyOf(prefs)) {
                            if (!awaitSlot(slot)) return@launch
                            continue
                        }
                        val status = networkMonitor.currentStatus()
                        val blocked = status == NetworkStatus.UNAVAILABLE ||
                                (status == NetworkStatus.METERED && !prefs.allowMeteredTransfers)
                        if (blocked) {
                            interrupted = true
                            return@launch
                        }
                        val hold = BackupGate.hold(prefs, status, powerMonitor.isCharging())
                        val next = claimNextQueued(includeBackups = hold == null, prefs = prefs)
                        if (next == null) {
                            if (hold != null && transferDao.hasQueued(TransferType.BACKUP)) {
                                backupsHeld = true
                            }
                            if (othersBusy()) {
                                delay(IDLE_POLL_MS.milliseconds)
                                continue
                            }
                            return@launch
                        }
                        try {
                            runTransfer(next, prefs.transferRetryCount, onTerminalFailure, onCompleted)
                        } finally {
                            withContext(NonCancellable) {
                                claimLock.withLock { executing.remove(next) }
                            }
                        }
                    }
                }
            }.joinAll()
        }
        if (backupsHeld) scheduleResume()
        if (interrupted) {
            withContext(NonCancellable) { transferDao.requeueRunning() }
            return TransferDrainResult.INTERRUPTED
        }
        runCatching { onQueueDrained?.invoke() }
        return TransferDrainResult.COMPLETED
    }

    suspend fun hasRunnableWork(): Boolean {
        val prefs = settingsRepository.preferences.first()
        val hold = currentHold(prefs)
        if (nextClaimable(includeBackups = hold == null) != null) return true
        if (hold != null && transferDao.hasQueued(TransferType.BACKUP)) scheduleResume()
        return false
    }

    private fun currentHold(prefs: UserPreferences) =
        BackupGate.hold(prefs, networkMonitor.currentStatus(), powerMonitor.isCharging())

    private suspend fun scheduleResume() {
        val prefs = settingsRepository.preferences.first()
        backupResumeScheduler.resumeWhen(prefs.backupChargingOnly, prefs.backupWifiOnly)
    }

    /** Total slots in play: the upload and download limits side by side. */
    private fun concurrencyOf(prefs: UserPreferences): Int =
        uploadLimitOf(prefs) + downloadLimitOf(prefs)

    private fun uploadLimitOf(prefs: UserPreferences): Int =
        prefs.uploadConcurrency.coerceIn(1, MAX_CONCURRENCY)

    private fun downloadLimitOf(prefs: UserPreferences): Int =
        prefs.downloadConcurrency.coerceIn(1, MAX_CONCURRENCY)

    /**
     * Raising the setting wakes a parked slot at once; returns false once the queue drains so the
     * slot can finish.
     */
    private suspend fun awaitSlot(slot: Int): Boolean {
        val widened = withTimeoutOrNull(SLOT_WAIT_MS.milliseconds) {
            settingsRepository.preferences.first { slot < concurrencyOf(it) }
        }
        if (widened != null) return true
        val hold = currentHold(settingsRepository.preferences.first())
        return nextClaimable(includeBackups = hold == null) != null
    }

    private suspend fun nextClaimable(
        includeBackups: Boolean,
        skip: Set<String> = emptySet(),
        includeUploads: Boolean = true,
        includeDownloads: Boolean = true
    ): TransferEntity? {
        val types = TransferType.entries.filter { type ->
            (includeBackups || type != TransferType.BACKUP) &&
                    (if (type.isIncoming) includeDownloads else includeUploads)
        }
        if (types.isEmpty()) return null
        return transferDao.nextQueuedOf(types, skip.size + 1).firstOrNull { it.id !in skip }
    }

    private suspend fun claimNextQueued(
        includeBackups: Boolean,
        prefs: UserPreferences
    ): String? = claimLock.withLock {
        // The claim itself is a compare-and-set: a pause pressed between
        // reading the queue and claiming must win, not be overwritten back
        // to RUNNING. A lost claim simply looks for the next row.
        val lost = mutableSetOf<String>()
        var result: String? = null
        var searching = true
        while (searching) {
            val runningUploads = executing.values.count { !it.isIncoming }
            val runningDownloads = executing.values.count { it.isIncoming }
            val next = nextClaimable(
                includeBackups = includeBackups,
                skip = executing.keys + lost,
                includeUploads = runningUploads < uploadLimitOf(prefs),
                includeDownloads = runningDownloads < downloadLimitOf(prefs)
            ) ?: break
            val claimed = transferDao.transitionState(
                next.id,
                listOf(TransferState.QUEUED),
                TransferState.RUNNING,
                System.currentTimeMillis()
            )
            if (claimed == 1) {
                executing[next.id] = next.type
                result = next.id
                searching = false
            } else {
                lost += next.id
            }
        }
        result
    }

    private suspend fun othersBusy(): Boolean = claimLock.withLock { executing.isNotEmpty() }

    private suspend fun runTransfer(
        transferId: String,
        maxRetries: Int,
        onTerminalFailure: suspend (TransferEntity) -> Unit,
        onCompleted: suspend (TransferEntity) -> Unit
    ) {
        var attempt = 0
        while (true) {
            val current = transferDao.byId(transferId) ?: return
            if (current.state != TransferState.RUNNING) return

            // An operation that blows up instead of reporting a failure must fail
            // like any other failure — one poisoned transfer may never take the
            // whole queue down with it (Phase 2 poison-pill corpus).
            val outcome = try {
                transferExecutor.execute(current)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TransferOutcome.Failed(e.message ?: e.javaClass.simpleName)
            }

            when (outcome) {
                is TransferOutcome.Completed -> {
                    refreshSession(current.backupSessionId)
                    onCompleted(current)
                    return
                }

                is TransferOutcome.Paused -> {
                    // Only settle PAUSED if the row is still paused. If the
                    // user already resumed during the unwind the row is
                    // QUEUED again; writing PAUSED here was field-test #13
                    // (resume silently dead). Leaving it QUEUED lets this
                    // drain's slot loop claim it again — the re-kick is
                    // guaranteed, not dependent on a later scheduler pass.
                    markStateIfStill(transferId, TransferState.PAUSED)
                    return
                }

                is TransferOutcome.Canceled -> {
                    markStateIfStill(transferId, TransferState.CANCELLED)
                    refreshSession(current.backupSessionId)
                    return
                }

                is TransferOutcome.Failed -> {
                    // A server-given wait (flood wait, disk guard)
                    // is Waiting, not a failed attempt (Q5):
                    // obeying retry_after must never eat the
                    // user's retry count and end FAILED.
                    if (outcome.retryAfterSeconds == null) attempt++
                    if (attempt > maxRetries) {
                        withContext(NonCancellable) {
                            // A pause/resume landing during the failure
                            // unwind wins over the failure write.
                            val settled = transferDao.setFailedIfRunning(
                                transferId,
                                TransferState.FAILED,
                                outcome.message,
                                System.currentTimeMillis()
                            )
                            if (settled == 1) {
                                current.fileId?.let { fileId ->
                                    fileDao.setBackupStateIfLocalOnly(
                                        fileId,
                                        BackupState.FAILED
                                    )
                                }
                                onTerminalFailure(current)
                            }
                        }
                        refreshSession(current.backupSessionId)
                        return
                    }
                    val backoffSeconds = outcome.retryAfterSeconds
                        ?: (BASE_BACKOFF_SECONDS shl (attempt - 1)).coerceAtMost(MAX_BACKOFF_SECONDS)
                    // Say why it stopped and when it retries on its
                    // own, counting down on the row (field test B2:
                    // "No recent progress" with no reason, minutes
                    // of silence). One bad upload waits here in its
                    // own slot; other slots keep moving.
                    var remaining = backoffSeconds.toLong()
                    while (remaining > 0) {
                        val reason = messages?.retrying(
                            outcome.message, attempt, maxRetries, remaining
                        ) ?: "${outcome.message} — retry $attempt of " +
                            "$maxRetries in $remaining s"
                        val stillRunning = withContext(NonCancellable) {
                            transferDao.setRetryWait(
                                transferId, reason, System.currentTimeMillis()
                            )
                        }
                        if (stillRunning == 0) return
                        delay(1_000.milliseconds)
                        remaining--
                    }
                }
            }
        }
    }

    private suspend fun refreshSession(sessionId: String?) {
        withContext(NonCancellable) { backupSessionTracker.refresh(sessionId) }
    }

    /** Touch the row only while it is still in [state] (see Paused above). */
    private suspend fun markStateIfStill(transferId: String, state: TransferState) {
        withContext(NonCancellable) {
            transferDao.transitionState(
                transferId,
                listOf(state),
                state,
                System.currentTimeMillis()
            )
        }
    }

    private companion object {
        const val MAX_CONCURRENCY = 6
        const val SLOT_WAIT_MS = 5_000L
        const val IDLE_POLL_MS = 1_000L
        const val BASE_BACKOFF_SECONDS = 2
        const val MAX_BACKOFF_SECONDS = 300
    }
}
