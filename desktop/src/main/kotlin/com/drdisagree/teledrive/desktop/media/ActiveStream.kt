package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.media.MediaByteSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.sync.Mutex

/**
 * One served stream. Shutdown is ordered: no new reads start, the
 * read scope is cancelled, and the byte source is closed exactly
 * once — after the last in-flight read has ended, never under it.
 * Closing under a live read let the read reopen its Telegram
 * download after the viewer had left (data flowing for a movie
 * nobody was watching); closing only when the count reaches zero
 * makes leaving the video the end of its data.
 */
internal class ActiveStream(
    val source: MediaByteSource,
    val mimeType: String
) {
    val readLock = Mutex()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var closed = false
        private set

    private val lock = Any()
    private var inFlightReads = 0
    private var sourceClosed = false

    /** Admits one read; false once shutdown has begun. */
    fun beginRead(): Boolean = synchronized(lock) {
        if (closed) {
            false
        } else {
            inFlightReads++
            true
        }
    }

    /** Ends one admitted read; the last one out closes the source. */
    fun endRead() {
        val shouldClose = synchronized(lock) {
            inFlightReads = (inFlightReads - 1).coerceAtLeast(0)
            closed && inFlightReads == 0 && !sourceClosed
        }
        if (shouldClose) closeSourceOnce()
    }

    fun shutdown() {
        val shouldClose = synchronized(lock) {
            if (closed) return
            closed = true
            inFlightReads == 0 && !sourceClosed
        }
        scope.cancel()
        if (shouldClose) closeSourceOnce()
    }

    private fun closeSourceOnce() {
        val first = synchronized(lock) {
            if (sourceClosed) {
                false
            } else {
                sourceClosed = true
                true
            }
        }
        if (first) runCatching { source.close() }
    }
}
