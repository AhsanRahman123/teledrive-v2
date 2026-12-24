package com.drdisagree.teledrive.desktop.transfer

import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.transfer.TransferDrainResult
import com.drdisagree.teledrive.core.transfer.TransferQueueDrainer
import com.drdisagree.teledrive.core.transfer.TransferScheduler
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.desktop.notifications.DesktopNotifications
import com.drdisagree.teledrive.desktop.resources.Res
import com.drdisagree.teledrive.desktop.resources.notification_download_complete
import com.drdisagree.teledrive.desktop.resources.notification_download_failed
import com.drdisagree.teledrive.desktop.resources.notification_transfers_complete
import com.drdisagree.teledrive.desktop.resources.notification_transfers_summary
import com.drdisagree.teledrive.desktop.resources.notification_upload_complete
import com.drdisagree.teledrive.desktop.resources.notification_upload_failed
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString

class DesktopTransferScheduler(
    private val drainer: TransferQueueDrainer,
    dispatchers: DispatcherProvider,
    private val settingsRepository: SettingsRepository,
    private val notifications: DesktopNotifications
) : TransferScheduler {

    private val scopeJob: Job = SupervisorJob()
    private val scope = CoroutineScope(scopeJob + dispatchers.io)
    private val drainActive = AtomicBoolean(false)
    private val requested = AtomicBoolean(false)
    private val stopped = AtomicBoolean(false)

    private val _draining = MutableStateFlow(false)
    override val draining: StateFlow<Boolean> = _draining.asStateFlow()

    override fun kick(allowMetered: Boolean) {
        if (stopped.get()) return
        requested.set(true)
        if (!drainActive.compareAndSet(false, true)) return
        if (stopped.get()) {
            // Kick raced stopAndAwait: the cancelled scope would
            // never run the launch, leaving draining stuck true.
            drainActive.set(false)
            return
        }
        _draining.value = true
        scope.launch {
            try {
                while (requested.getAndSet(false)) {
                    val downloaded = AtomicInteger(0)
                    val uploaded = AtomicInteger(0)
                    var lastCompleted: TransferEntity? = null
                    while (drainer.drain(
                            isStopped = { false },
                            onTerminalFailure = { transfer -> notifyFailure(transfer) },
                            onCompleted = { transfer ->
                                // Backup files report through the backup
                                // session's own completion balloon; counting
                                // them here would double-notify every file.
                                when (transfer.type) {
                                    TransferType.DOWNLOAD, TransferType.RESTORE -> {
                                        downloaded.incrementAndGet()
                                        lastCompleted = transfer
                                    }

                                    TransferType.UPLOAD -> {
                                        uploaded.incrementAndGet()
                                        lastCompleted = transfer
                                    }

                                    TransferType.BACKUP -> Unit
                                }
                            }
                        ) == TransferDrainResult.INTERRUPTED
                    ) {
                        delay(RETRY_DELAY_SECONDS.seconds)
                    }
                    // One balloon for the whole batch, never one per file.
                    notifyBatchFinished(
                        downloaded = downloaded.get(),
                        uploaded = uploaded.get(),
                        lastCompleted = lastCompleted
                    )
                }
            } finally {
                drainActive.set(false)
                _draining.value = false
            }
            if (requested.get() && !stopped.get()) kick(allowMetered)
        }
    }

    override fun rekick(allowMetered: Boolean) {
        kick(allowMetered)
    }

    /**
     * Shutdown (WAL policy): refuse new kicks, cancel the drain
     * scope, and await its children up to [timeoutMs]. Transfer rows
     * left RUNNING are recovered on next start
     * (recoverOrphanedTransfers), same as a process kill.
     */
    override suspend fun stopAndAwait(timeoutMs: Long): Boolean {
        stopped.set(true)
        requested.set(false)
        scopeJob.cancel()
        return withTimeoutOrNull(timeoutMs) { scopeJob.join() } != null &&
            !_draining.value
    }

    /** Mirrors Android: a terminal failure notifies if failure notifications are on. */
    private suspend fun notifyFailure(transfer: TransferEntity) {
        if (!settingsRepository.preferences.first().failureNotifications) return
        notifications.notifyFailure(
            title = getString(
                when (transfer.type) {
                    TransferType.UPLOAD, TransferType.BACKUP ->
                        Res.string.notification_upload_failed

                    TransferType.DOWNLOAD, TransferType.RESTORE ->
                        Res.string.notification_download_failed
                }
            ),
            message = transfer.displayName
        )
    }

    private suspend fun notifyBatchFinished(
        downloaded: Int,
        uploaded: Int,
        lastCompleted: TransferEntity?
    ) {
        val total = downloaded + uploaded
        if (total == 0) return
        if (!settingsRepository.preferences.first().transferNotifications) return
        if (total == 1 && lastCompleted != null) {
            notifications.notifyTransferResult(
                title = getString(
                    if (downloaded == 1) {
                        Res.string.notification_download_complete
                    } else {
                        Res.string.notification_upload_complete
                    }
                ),
                message = lastCompleted.displayName
            )
        } else {
            notifications.notifyTransferResult(
                title = getString(Res.string.notification_transfers_complete),
                message = getString(
                    Res.string.notification_transfers_summary,
                    downloaded,
                    uploaded
                )
            )
        }
    }

    private companion object {
        const val RETRY_DELAY_SECONDS = 15
    }
}
