package com.drdisagree.teledrive.desktop.publish

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.publish.PublishOutboxDrainer
import com.drdisagree.teledrive.core.publish.PublishRunOutcome
import com.drdisagree.teledrive.core.publish.PublishRunState
import com.drdisagree.teledrive.core.publish.PublishScheduler
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The desktop publish loop, with its state on show for the Home sync
 * card. The retry bounds are v2's own (ten attempts, thirty seconds
 * apart); what parity adds is visibility and control around them:
 * progress, rate-limit waits and rejected files are reported as they
 * happen, a kick during a run owes one more pass instead of being
 * dropped, a kick during the retry wait retries at once, and cancel
 * stops the drain cooperatively between batches.
 */
class DesktopPublishScheduler(
    private val drainer: PublishOutboxDrainer,
    dispatchers: DispatcherProvider
) : PublishScheduler {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val draining = AtomicBoolean(false)
    private val rerunRequested = AtomicBoolean(false)
    private val stopped = AtomicBoolean(false)

    private val _runState = MutableStateFlow<PublishRunState>(PublishRunState.Idle)
    override val runState: StateFlow<PublishRunState> = _runState.asStateFlow()

    private val _lastOutcome = MutableStateFlow<PublishRunOutcome?>(null)
    override val lastOutcome: StateFlow<PublishRunOutcome?> = _lastOutcome.asStateFlow()

    private val _lastFinishedAtMs = MutableStateFlow<Long?>(null)
    override val lastFinishedAtMs: StateFlow<Long?> = _lastFinishedAtMs.asStateFlow()

    override fun kick() {
        if (!draining.compareAndSet(false, true)) {
            // A run is alive: this kick is owed work, not a no-op. It
            // also cuts a retry wait short (see the wait below).
            rerunRequested.set(true)
            return
        }
        scope.launch {
            try {
                do {
                    rerunRequested.set(false)
                    runOnce()
                } while (rerunRequested.get() && !stopped.get())
            } finally {
                draining.set(false)
            }
            // A kick that landed between the last check and the flag
            // clearing still counts.
            if (rerunRequested.get() && !stopped.get()) kick()
        }
    }

    override fun cancel() {
        if (draining.get()) stopped.set(true)
    }

    private suspend fun runOnce() {
        stopped.set(false)
        val failures = Collections.synchronizedList(mutableListOf<AppError>())
        var attempts = 0
        while (true) {
            _runState.value = PublishRunState.Running(published = 0, total = 0)
            val settled = drainer.drain(
                isStopped = { stopped.get() },
                onProgress = { published, total ->
                    _runState.value = PublishRunState.Running(published, total)
                },
                onWaiting = { secondsLeft ->
                    val current = _runState.value as? PublishRunState.Running
                    _runState.value = PublishRunState.Running(
                        published = current?.published ?: 0,
                        total = current?.total ?: 0,
                        waitingSecondsLeft = secondsLeft.takeIf { it > 0 }
                    )
                },
                onFailure = { _, error -> failures += error }
            )
            when {
                stopped.get() -> {
                    _runState.value = PublishRunState.Stopped
                    recordOutcome(PublishRunOutcome.Stopped)
                    return
                }

                settled && failures.isEmpty() -> {
                    _runState.value = PublishRunState.Idle
                    recordOutcome(PublishRunOutcome.Completed)
                    return
                }

                settled -> {
                    val failed = PublishRunState.Failed(
                        failedFiles = failures.size,
                        reason = failureReason(failures)
                    )
                    _runState.value = failed
                    recordOutcome(
                        PublishRunOutcome.Failed(failed.failedFiles, failed.reason)
                    )
                    return
                }

                attempts++ >= MAX_ATTEMPTS -> {
                    // The retry budget is spent. With named rejections
                    // the card says so; without them the run is simply
                    // still owed, and Sync now starts it again.
                    if (failures.isNotEmpty()) {
                        val failed = PublishRunState.Failed(
                            failedFiles = failures.size,
                            reason = failureReason(failures)
                        )
                        _runState.value = failed
                        recordOutcome(
                            PublishRunOutcome.Failed(failed.failedFiles, failed.reason)
                        )
                    } else {
                        _runState.value =
                            PublishRunState.WaitingRetry(reason = null)
                    }
                    return
                }

                else -> {
                    _runState.value =
                        PublishRunState.WaitingRetry(reason = failureReason(failures))
                    if (!waitForRetry()) {
                        _runState.value = PublishRunState.Stopped
                        recordOutcome(PublishRunOutcome.Stopped)
                        return
                    }
                    // A kick during the wait asked for a retry now;
                    // that request is spent on this attempt.
                    rerunRequested.set(false)
                }
            }
        }
    }

    /** The retry wait, cut short by a kick; false when cancelled. */
    private suspend fun waitForRetry(): Boolean {
        var waitedMs = 0L
        while (waitedMs < RETRY_DELAY_SECONDS * 1000L) {
            if (stopped.get()) return false
            if (rerunRequested.get()) return true
            delay(WAIT_TICK_MS.milliseconds)
            waitedMs += WAIT_TICK_MS
        }
        return !stopped.get()
    }

    private fun recordOutcome(outcome: PublishRunOutcome) {
        _lastOutcome.value = outcome
        _lastFinishedAtMs.value = System.currentTimeMillis()
    }

    /**
     * The one-line reason a failed run shows: remote-missing files are
     * named (up to three) so the loss is never a bare count, and any
     * other rejection's message rides along.
     */
    private fun failureReason(failures: List<AppError>): String? {
        val missing = failures.filterIsInstance<AppError.RemoteMissing>()
            .map { it.fileName }
            .distinct()
        val other = failures.firstNotNullOfOrNull { error ->
            when (error) {
                is AppError.TelegramError -> error.message
                is AppError.Unknown -> error.message
                is AppError.TransferFailed -> error.reason
                else -> null
            }
        }
        val missingText = when {
            missing.isEmpty() -> null
            missing.size <= 3 -> "No longer on Telegram: ${missing.joinToString(", ")}"
            else -> "No longer on Telegram: ${missing.take(3).joinToString(", ")} " +
                "and ${missing.size - 3} more"
        }
        return listOfNotNull(missingText, other).joinToString(" · ").ifBlank { null }
    }

    private companion object {
        const val RETRY_DELAY_SECONDS = 30
        const val MAX_ATTEMPTS = 10
        const val WAIT_TICK_MS = 250L
    }
}
