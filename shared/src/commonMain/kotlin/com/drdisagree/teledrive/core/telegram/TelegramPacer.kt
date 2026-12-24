package com.drdisagree.teledrive.core.telegram

import com.drdisagree.teledrive.core.common.SafeLog
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.milliseconds

/**
 * A flood wait applies to the whole account, so every message-creating call waits here,
 * not just the one that hit it. The pacer gates only message sends;
 * byte upload runs after the send call returns and is never paced.
 *
 * Tokens are reserved in arrival order (Q5): a waiter takes its
 * place in line under the mutex and sleeps its own computed wait,
 * instead of every waiter waking together and racing for one token
 * (starvation for the unlucky, idle gaps for everyone). A 429 is
 * recorded the moment it lands — before any retry delay — so other
 * sends hold for the full server-given wait.
 */
class TelegramPacer {

    private val mutex = Mutex()
    private var tokens = BURST.toDouble()
    private var lastRefillAt = System.currentTimeMillis()

    // Test seams only; not constructor params (Koin singleOf would
    // try to resolve them from the graph and fail instantiation).
    internal var tokensPerMs: Double = TOKENS_PER_MS
    internal var burstTokens: Double = BURST.toDouble()
        set(value) {
            field = value
            if (tokens > value) tokens = value
        }

    @Volatile
    private var floodUntil = 0L

    val floodWaitSeconds: Int
        get() = ((floodUntil - System.currentTimeMillis()) / 1000L)
            .coerceAtLeast(0L)
            .toInt()

    suspend fun <T> paced(block: suspend () -> T): T {
        awaitClearance()
        return try {
            block()
        } catch (e: TelegramException) {
            if (e.isRateLimit) {
                recordFloodWait(e.retryAfterSeconds ?: FALLBACK_SECONDS)
            }
            throw e
        }
    }

    /**
     * Paced send with flood-wait retry: each attempt re-enters the
     * pacer, so the 429 is recorded account-wide before the wait
     * and the retry itself is paced like any other send. The wait
     * is the server-given retry_after, obeyed exactly (+1s guard).
     */
    suspend fun <T> pacedWithFloodRetry(
        maxRetries: Int,
        fallbackSeconds: Int = FALLBACK_SECONDS,
        block: suspend () -> T
    ): T {
        var attempt = 0
        while (true) {
            try {
                return paced(block)
            } catch (e: TelegramException) {
                if (!e.isRateLimit || attempt++ >= maxRetries) throw e
                delay(
                    (((e.retryAfterSeconds ?: fallbackSeconds) + 1) * 1000L)
                        .milliseconds
                )
            }
        }
    }

    private suspend fun awaitClearance() {
        while (true) {
            val remaining = floodUntil - System.currentTimeMillis()
            if (remaining > 0) {
                delay(remaining.milliseconds)
                continue
            }
            val wait = mutex.withLock { reserveToken() }
            if (wait > 0) delay(wait.milliseconds)
            // A flood wait may have landed while this send queued
            // for its token; obey it before sending. The reserved
            // token is spent either way, so re-queue behind it.
            if (floodUntil <= System.currentTimeMillis()) return
        }
    }

    /** Takes the next token, possibly from the future; returns the
     *  wait until that token's slot. Negative balance = the line. */
    private fun reserveToken(): Long {
        val now = System.currentTimeMillis()
        val elapsed = (now - lastRefillAt).coerceAtLeast(0)
        lastRefillAt = now
        tokens = (tokens + elapsed * tokensPerMs).coerceAtMost(burstTokens)
        tokens -= 1.0
        if (tokens >= 0.0) return 0
        return (-tokens / tokensPerMs).toLong().coerceAtLeast(MIN_WAIT_MS)
    }

    private fun recordFloodWait(seconds: Int) {
        val until = System.currentTimeMillis() + (seconds + 1) * 1000L
        if (until > floodUntil) {
            floodUntil = until
            SafeLog.w(TAG, "Flood wait for ${seconds}s, holding every request")
        }
    }

    private companion object {
        const val TAG = "TelegramPacer"
        const val PER_MINUTE = 20
        const val BURST = 5
        const val TOKENS_PER_MS = PER_MINUTE / 60_000.0
        const val MIN_WAIT_MS = 50L
        const val FALLBACK_SECONDS = 5
    }
}
