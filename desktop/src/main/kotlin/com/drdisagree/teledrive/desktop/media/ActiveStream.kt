package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.core.media.StreamProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.sync.Mutex

/**
 * One served stream, the old (1.6.26) way, restored in 2.1.5:
 * players probe with parallel connections, so one source is shared
 * and reads are serialized behind [readLock] — connections take
 * turns, one chunk at a time, instead of competing for Telegram's
 * single ranged download. No chunk cache, no read-ahead.
 */
internal class ActiveStream(
    val key: String,
    val source: MediaByteSource,
    val mimeType: String
) {
    constructor(source: MediaByteSource, mimeType: String) : this("", source, mimeType)

    val readLock = Mutex()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Main-reader epoch (2.1.6): a seek's new open-ended connection
     * supersedes the previous main reader, whose loop then ends and
     * whose in-flight source read stands down, instead of the two
     * positions fighting over the one Telegram download (far-seek
     * freeze). Small bounded probes never take an epoch.
     */
    private val mainEpoch = java.util.concurrent.atomic.AtomicLong(0L)

    fun newMainReader(): Long {
        val epoch = mainEpoch.incrementAndGet()
        runCatching { source.onReaderEpoch(epoch) }
        return epoch
    }

    fun isCurrentMainReader(epoch: Long): Boolean =
        epoch == 0L || epoch == mainEpoch.get()

    @Volatile
    var closed = false
        private set

    /** Bytes handed to players; the honest "received" counter. */
    @Volatile
    var bytesServed: Long = 0L
        private set

    fun noteServed(count: Int) {
        bytesServed += count
    }

    private val lock = Any()
    private var inFlightReads = 0
    private var sourceClosed = false

    /** Admits one connection; false once shutdown has begun. */
    fun beginRead(): Boolean = synchronized(lock) {
        if (closed) {
            false
        } else {
            inFlightReads++
            true
        }
    }

    /** Ends one admitted connection; the last one out closes the source. */
    fun endRead() {
        val shouldClose = synchronized(lock) {
            inFlightReads = (inFlightReads - 1).coerceAtLeast(0)
            closed && inFlightReads == 0 && !sourceClosed
        }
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

    suspend fun progress(): StreamProgress? =
        if (closed) null else runCatching { source.progress() }.getOrNull()

    fun shutdown() {
        val shouldClose = synchronized(lock) {
            if (closed) return
            closed = true
            inFlightReads == 0 && !sourceClosed
        }
        scope.cancel()
        // The source closes after the last in-flight read ends,
        // never under it: closing under a live read let the read
        // reopen its Telegram download after the viewer had left.
        if (shouldClose) closeSourceOnce()
    }
}
