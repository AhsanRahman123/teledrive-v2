package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.core.media.StreamProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.util.concurrent.Executors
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
     * Bounded demuxer probes (moov/header/tail) waiting for [readLock].
     * A main-reader chunk read can block for as long as its bytes take
     * to download; without priority the probe that lets playback start
     * at all queues behind it chunk after chunk (2.1.7 open-path fix:
     * the server yields the lock to a waiting probe between slices).
     */
    val probeWaiters = java.util.concurrent.atomic.AtomicInteger(0)

    /** File size once known; HEAD/probe answers never queue for it again. */
    @Volatile
    var cachedSize: Long = -1L

    /** When serving began / first byte reached the player (open timing). */
    val servedAtMs: Long = System.currentTimeMillis()
    @Volatile
    var firstByteAtMs: Long = 0L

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
        if (firstByteAtMs == 0L && count > 0) {
            firstByteAtMs = System.currentTimeMillis()
        }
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

    private companion object {
        val CLOSE_EXECUTOR: java.util.concurrent.ExecutorService =
            Executors.newCachedThreadPool { task ->
                Thread(task, "stream-close").apply { isDaemon = true }
            }
    }

    fun shutdown() {
        synchronized(lock) {
            if (closed) return
            closed = true
        }
        scope.cancel()
        // Close the source NOW (2.1.7), not after the last read ends:
        // a starved read can sit in its byte wait (or in a native call
        // that ignores cancellation) while its Telegram download keeps
        // pulling against the video that replaced it — the switch
        // paid for two downloads at once. Closing cancels that
        // download immediately and every byte source checks its
        // closed flag before re-requesting, so a late read cannot
        // reopen it after the viewer left. On a side thread: closing
        // crosses into TDLib (runBlocking in the byte sources) and
        // shutdown is called from serve() on the UI thread — the
        // switch must not wait on it.
        CLOSE_EXECUTOR.execute { closeSourceOnce() }
    }
}
