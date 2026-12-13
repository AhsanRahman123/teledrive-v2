package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.core.media.StreamProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * One served stream: a byte source plus a bounded chunk cache with
 * read-ahead.
 *
 * Why the cache (2.1.2 video field test): players probe with parallel
 * connections — head, tail (MP4 moov), resume point — then stream
 * sequentially, and next/previous switches revisit the same ranges.
 * Without a cache every probe and every revisit went back to Telegram
 * and re-targeted its one download, which is what collapsed the
 * network during "Preparing" and made Preparing repeat on every
 * switch. Cached chunks answer probes and revisits instantly, and
 * single-flight means parallel connections asking for the same chunk
 * share one fetch.
 *
 * 2.1.4 ownership rules (both 2.1.3 recordings froze after seeks):
 * read-ahead is background — it never re-targets Telegram's one
 * download window, only uses coverage the live window provides. A
 * foreground read far from the previous one (a seek) cancels chunk
 * fetches outside its neighbourhood, so abandoned connections and
 * stale read-ahead stop competing at once instead of becoming
 * zombies. A chunk fetch is cancelled when its last waiter leaves;
 * cancelling an await no longer leaves the fetch running detached.
 *
 * Shutdown is ordered: no new reads start, the read scope is
 * cancelled, and the byte source is closed exactly once — after the
 * last in-flight read has ended, never under it. Closing under a live
 * read let the read reopen its Telegram download after the viewer
 * had left (data flowing for a movie nobody was watching); closing
 * only when the count reaches zero makes leaving the video the end
 * of its data.
 */
internal class ActiveStream(
    val key: String,
    val source: MediaByteSource,
    val mimeType: String
) {
    constructor(source: MediaByteSource, mimeType: String) : this("", source, mimeType)

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var closed = false
        private set

    @Volatile
    var lastUsedAt: Long = System.currentTimeMillis()
        private set

    /** Bytes handed to players; the honest "received" counter. */
    @Volatile
    var bytesServed: Long = 0L
        private set

    private val lock = Any()
    private var inFlightReads = 0
    private var sourceClosed = false
    private var knownSize: Long = -1L
    private var lastForegroundChunk: Long = -1L

    // Access-ordered chunk cache, trimmed to a fixed byte budget so a
    // long movie cannot grow it without bound on an 8 GB machine.
    private val chunks = LinkedHashMap<Long, ByteArray>(16, 0.75f, true)
    private var cachedBytes: Long = 0L

    /** One shared chunk fetch and how many readers still wait on it. */
    private class Fetch(val deferred: Deferred<ByteArray>) {
        var waiters: Int = 0
    }

    private val fetching = HashMap<Long, Fetch>()

    /** Admits one read; false once shutdown has begun. */
    fun beginRead(): Boolean = synchronized(lock) {
        if (closed) {
            false
        } else {
            inFlightReads++
            lastUsedAt = System.currentTimeMillis()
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
        val pending: List<Fetch>
        val shouldClose = synchronized(lock) {
            if (closed) return
            closed = true
            chunks.clear()
            cachedBytes = 0L
            pending = fetching.values.toList()
            fetching.clear()
            inFlightReads == 0 && !sourceClosed
        }
        // Abandoned fetches die with the stream; their buffers are
        // freed instead of lingering as zombie readers.
        pending.forEach { it.deferred.cancel() }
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

    suspend fun size(): Long {
        val known = synchronized(lock) { knownSize }
        if (known >= 0L) return known
        val resolved = source.size()
        synchronized(lock) { knownSize = resolved }
        return resolved
    }

    suspend fun progress(): StreamProgress? =
        if (closed) null else runCatching { source.progress() }.getOrNull()

    /** Starvation recovery: re-request the live window once, in place. */
    fun recover() {
        if (closed) return
        scope.launch { runCatching { source.recoverWindow() } }
    }

    /**
     * Reads [count] bytes at [position] through the chunk cache.
     * Returns fewer bytes only at end of file or after shutdown.
     * A far foreground jump is a seek: fetches outside the new
     * neighbourhood are cancelled so the abandoned position stops
     * competing for the one download window immediately.
     */
    suspend fun read(position: Long, count: Int): ByteArray =
        read(position, count, background = false)

    suspend fun read(
        position: Long,
        count: Int,
        background: Boolean
    ): ByteArray {
        if (closed || count <= 0 || position < 0L) return ByteArray(0)
        val size = size()
        if (position >= size) return ByteArray(0)
        if (!background) cancelFarFetches(position / CHUNK_BYTES)
        val wanted = minOf(count.toLong(), size - position).toInt()
        val out = ByteArray(wanted)
        var filled = 0
        while (filled < wanted && !closed) {
            val at = position + filled
            val chunkIndex = at / CHUNK_BYTES
            val chunk = chunk(chunkIndex, background) ?: break
            if (chunk.isEmpty()) break
            val from = (at - chunkIndex * CHUNK_BYTES).toInt()
            if (from >= chunk.size) break
            val take = minOf(wanted - filled, chunk.size - from)
            System.arraycopy(chunk, from, out, filled, take)
            filled += take
            if (!background) prefetchAhead(chunkIndex, size)
        }
        val result = if (filled == wanted) out else out.copyOf(filled)
        synchronized(lock) { bytesServed += result.size }
        return result
    }

    /**
     * Warms the head (and tail, where MP4 keeps its index) with
     * background reads only: warming must never re-target a download
     * window or compete with a playing file. Neighbour warming while
     * a video plays is disabled at the server (2.1.4); this remains
     * for callers that warm when nothing is playing.
     */
    fun warm(headBytes: Long, tailBytes: Long) {
        if (closed) return
        scope.launch {
            runCatching {
                val size = size()
                if (size <= 0L || closed) return@runCatching
                read(0L, minOf(headBytes, size).toInt(), background = true)
                if (tailBytes > 0L && size > headBytes + tailBytes) {
                    read(size - tailBytes, tailBytes.toInt(), background = true)
                }
            }
        }
    }

    private fun cancelFarFetches(chunkIndex: Long) {
        val previous = synchronized(lock) {
            val prev = lastForegroundChunk
            lastForegroundChunk = chunkIndex
            prev
        }
        if (previous < 0L) return
        if (kotlin.math.abs(chunkIndex - previous) <= READ_AHEAD_CHUNKS + 1) return
        val stale = synchronized(lock) {
            val doomed = fetching.entries
                .filter { (index, _) ->
                    index < chunkIndex - 1 || index > chunkIndex + READ_AHEAD_CHUNKS
                }
                .map { it.value }
            fetching.entries.removeAll { (index, _) ->
                index < chunkIndex - 1 || index > chunkIndex + READ_AHEAD_CHUNKS
            }
            doomed
        }
        stale.forEach { it.deferred.cancel() }
    }

    private fun prefetchAhead(chunkIndex: Long, size: Long) {
        if (closed) return
        for (ahead in 1..READ_AHEAD_CHUNKS) {
            val next = chunkIndex + ahead
            if (next * CHUNK_BYTES >= size) return
            val already = synchronized(lock) {
                chunks.containsKey(next) || fetching.containsKey(next)
            }
            if (!already) {
                // Background: read-ahead may use the live window's
                // coverage but never move it (2.1.4).
                scope.launch { runCatching { chunk(next, background = true) } }
            }
        }
    }

    /**
     * One chunk, from cache or a single shared fetch. The fetch is
     * cancelled when its last waiter leaves. An empty foreground
     * result (superseded fetch, cancelled stale fetch) is retried
     * once as a fresh foreground fetch instead of truncating the
     * player's response.
     */
    private suspend fun chunk(index: Long, background: Boolean): ByteArray? {
        var attempt = 0
        while (true) {
            synchronized(lock) { chunks[index]?.let { return it } }
            val fetch = synchronized(lock) {
                if (closed) return null
                fetching.getOrPut(index) {
                    Fetch(
                        scope.async {
                            val start = index * CHUNK_BYTES
                            val size = size()
                            val count = minOf(CHUNK_BYTES, size - start).toInt()
                            if (count <= 0) {
                                ByteArray(0)
                            } else {
                                source.read(start, count, background)
                            }
                        }
                    )
                }.also { it.waiters++ }
            }
            val data = try {
                fetch.deferred.await()
            } catch (cancelled: CancellationException) {
                if (!currentCoroutineContext().isActive) throw cancelled
                // The fetch was cancelled under us (seek/shutdown):
                // this reader is the abandoned one, or shutdown.
                null
            } finally {
                val cancelFetch = synchronized(lock) {
                    fetch.waiters = (fetch.waiters - 1).coerceAtLeast(0)
                    if (fetching[index] === fetch &&
                        (fetch.deferred.isCompleted || fetch.waiters == 0)
                    ) {
                        fetching.remove(index)
                    }
                    fetch.waiters == 0 && !fetch.deferred.isCompleted
                }
                if (cancelFetch) fetch.deferred.cancel()
            }
            if (data != null && data.isNotEmpty()) {
                if (!closed) {
                    synchronized(lock) {
                        val replaced = chunks.put(index, data)
                        cachedBytes += data.size - (replaced?.size ?: 0)
                        trimCacheLocked(keep = index)
                    }
                }
                return data
            }
            // Empty: superseded/cancelled fetch or shutdown. A live
            // foreground reader retries once with a fresh fetch; a
            // background reader simply gives up.
            attempt++
            if (background || closed || attempt > 1) return data
        }
    }

    private fun trimCacheLocked(keep: Long) {
        val iterator = chunks.entries.iterator()
        while (cachedBytes > MAX_CACHED_BYTES && iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key == keep) continue
            cachedBytes -= entry.value.size
            iterator.remove()
        }
    }

    internal companion object {
        const val CHUNK_BYTES: Long = 512L * 1024
        const val MAX_CACHED_BYTES: Long = 16L * 1024 * 1024
        const val READ_AHEAD_CHUNKS = 2
    }
}
