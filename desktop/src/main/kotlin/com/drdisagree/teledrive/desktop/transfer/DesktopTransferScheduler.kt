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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

class DesktopTransferScheduler(
    private val drainer: TransferQueueDrainer,
    dispatchers: DispatcherProvider,
    private val settingsRepository: SettingsRepository,
    private val notifications: DesktopNotifications
) : TransferScheduler {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val draining = AtomicBoolean(false)
    private val requested = AtomicBoolean(false)

    override fun kick(allowMetered: Boolean) {
        requested.set(true)
        if (!draining.compareAndSet(false, true)) return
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
                draining.set(false)
            }
            if (requested.get()) kick(allowMetered)
        }
    }

    override fun rekick(allowMetered: Boolean) {
        kick(allowMetered)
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
