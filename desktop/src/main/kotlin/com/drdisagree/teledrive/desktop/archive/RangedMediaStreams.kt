package com.drdisagree.teledrive.desktop.archive

import com.drdisagree.teledrive.core.media.MediaByteSource
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.ClosedChannelException
import java.nio.channels.SeekableByteChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import net.sf.sevenzipjbinding.IInStream
import net.sf.sevenzipjbinding.SevenZipException

/**
 * Blocking ranged access over a [MediaByteSource] — the seam that lets
 * the archive engines (SevenZipJBinding's seekable [IInStream], Commons
 * Compress' [SeekableByteChannel]) read a Telegram archive the way the
 * phone does: the header/index ranges first, an entry's own ranges when
 * it is opened, never the whole file just to list it.
 *
 * Every read is served from an aligned 64 KiB chunk LRU cache, so the
 * engines' many small header reads collapse into a handful of ranged
 * fetches and header/index ping-pong never refetches.
 * [onBytesFetched] reports the true count of bytes pulled over the
 * wire so far (cache hits do not count) — the honest progress number
 * the browser shows while listing.
 *
 * Not thread-safe: one archive operation at a time, on an IO thread.
 * The suspending source is bridged with [runBlocking]; the source's
 * own reads already block until their range is buffered.
 */
class RangedByteSource(
    private val source: MediaByteSource,
    private val onBytesFetched: (Long) -> Unit = {}
) : AutoCloseable {

    /**
     * Guard of the operation currently holding the reader (the
     * gate serialises, so one at a time). A chunk fetch polls it
     * while awaiting the wire: when a user open preempts a
     * thumbnail/prefetch holder, the holder stops within one poll
     * instead of waiting out a stalled ranged read to the end —
     * the guard checks on writes never fired while no bytes were
     * arriving at all (2.1.12).
     */
    @Volatile
    var activeGuard: ArchiveGuard? = null

    // Detached fetch scope: abandoning a stalled fetch must free
    // the holder thread even if the source's read ignores
    // cancellation; its late result is discarded, never cached.
    private val fetchScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** True bytes fetched from the remote file so far (cache hits excluded). */
    var bytesFetched: Long = 0L
        private set

    /**
     * Aligned-chunk LRU cache. The old single-chunk buffer made the
     * engines' header/index ping-pong refetch on every jump, so the
     * fetched counter ran past the archive's own size ("12.0 MB
     * fetched of 4.3 MB", 2.1.1 field test). With aligned chunks
     * kept, a range is fetched once while it stays cached and the
     * counter stays truthful. Capped: 192 chunks = 12 MiB.
     *
     * 64 KiB, not 256 KiB: an aligned 256 KiB fetch for a header
     * near the tail drags in up to 256 KiB of entry data before it,
     * so listing a plain tar fetched 340,480 of 602,624 bytes
     * instead of skipping the big entry by seeking (2.1.2 CI). At
     * 64 KiB the same listing fetches 78,336 bytes — the two header
     * chunks — and a scattered header never costs more than 64 KiB
     * of wire. Sequential entry reads pay more, smaller requests;
     * the source serves those from its already-downloaded prefix.
     */
    private val chunks = object : LinkedHashMap<Long, ByteArray>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<Long, ByteArray>?
        ): Boolean = size > MAX_CACHED_CHUNKS
    }

    private var cachedSize: Long = -1L

    fun size(): Long {
        if (cachedSize < 0L) {
            cachedSize = runBlocking { source.size() }
        }
        return cachedSize
    }

    private fun chunkAt(chunkIndex: Long): ByteArray {
        chunks[chunkIndex]?.let { return it }
        activeGuard?.check()
        val start = chunkIndex * CHUNK_BYTES
        val wanted = minOf(CHUNK_BYTES.toLong(), size() - start).toInt()
        if (wanted <= 0) return ByteArray(0)
        val fetched = try {
            fetchPolled(start, wanted)
        } catch (aborted: ArchiveAbortedException) {
            throw aborted
        } catch (failure: Exception) {
            throw IOException(
                "Could not fetch bytes at $start from the online archive",
                failure
            )
        }
        // Tripped while the last chunk was in flight: do not hand
        // bytes to a holder that has already been preempted.
        activeGuard?.check()
        if (fetched.isNotEmpty()) {
            bytesFetched += fetched.size
            onBytesFetched(bytesFetched)
            chunks[chunkIndex] = fetched
        }
        return fetched
    }

    /** One ranged fetch, polling [activeGuard] while it stalls. */
    private fun fetchPolled(start: Long, wanted: Int): ByteArray {
        val deferred = fetchScope.async { source.read(start, wanted) }
        try {
            while (true) {
                activeGuard?.check()
                val result = runBlocking {
                    withTimeoutOrNull(GUARD_POLL_MS) { deferred.await() }
                }
                if (result != null) return result
            }
        } catch (failure: Exception) {
            deferred.cancel()
            throw failure
        }
    }

    /**
     * Reads up to [length] bytes at [position] into [target] at
     * [offset]; returns the count read, 0 at end of file.
     */
    fun readAt(position: Long, target: ByteArray, offset: Int, length: Int): Int {
        if (length <= 0) return 0
        val total = size()
        if (position < 0L || position >= total) return 0
        val wanted = minOf(length.toLong(), total - position).toInt()
        var read = 0
        while (read < wanted) {
            activeGuard?.check()
            val at = position + read
            val chunk = chunkAt(at / CHUNK_BYTES)
            if (chunk.isEmpty()) break
            val within = (at % CHUNK_BYTES).toInt()
            if (within >= chunk.size) break
            val take = minOf(chunk.size - within, wanted - read)
            System.arraycopy(chunk, within, target, offset + read, take)
            read += take
        }
        return read
    }

    /** Drops the cache; closes the source unless [closeSource] is false. */
    fun close(closeSource: Boolean) {
        chunks.clear()
        fetchScope.cancel()
        if (closeSource) runCatching { source.close() }
    }

    override fun close() = close(closeSource = true)

    private companion object {
        const val CHUNK_BYTES = 64 * 1024
        const val MAX_CACHED_CHUNKS = 192
        const val GUARD_POLL_MS = 50L
    }
}

/** SevenZipJBinding seekable stream over [RangedByteSource]. */
class RangedMediaInStream(private val ranged: RangedByteSource) : IInStream {

    private var position: Long = 0L

    override fun seek(offset: Long, seekOrigin: Int): Long {
        val target = when (seekOrigin) {
            IInStream.SEEK_SET -> offset
            IInStream.SEEK_CUR -> position + offset
            IInStream.SEEK_END -> ranged.size() + offset
            else -> throw SevenZipException("Bad seek origin: $seekOrigin")
        }
        position = target.coerceIn(0L, ranged.size())
        return position
    }

    override fun read(data: ByteArray): Int {
        val read = try {
            ranged.readAt(position, data, 0, data.size)
        } catch (failure: IOException) {
            throw SevenZipException(failure)
        }
        position += read
        return read
    }

    // The ranged source outlives one engine handle (listing, then
    // entry opens); its owner closes it, not the stream.
    override fun close() = Unit
}

/** Commons Compress seekable channel over [RangedByteSource]. */
class RangedMediaByteChannel(
    private val ranged: RangedByteSource
) : SeekableByteChannel {

    private var position: Long = 0L
    private var open = true

    override fun read(dst: ByteBuffer): Int {
        if (!open) throw ClosedChannelException()
        if (!dst.hasRemaining()) return 0
        if (position >= ranged.size()) return -1
        val scratch = ByteArray(dst.remaining())
        val read = ranged.readAt(position, scratch, 0, scratch.size)
        if (read <= 0) return -1
        dst.put(scratch, 0, read)
        position += read
        return read
    }

    override fun write(src: ByteBuffer): Int =
        throw IOException("The online archive is read-only")

    override fun position(): Long = position

    override fun position(newPosition: Long): SeekableByteChannel {
        if (!open) throw ClosedChannelException()
        require(newPosition >= 0L) { "Negative position" }
        position = newPosition
        return this
    }

    override fun size(): Long = ranged.size()

    override fun truncate(size: Long): SeekableByteChannel =
        throw IOException("The online archive is read-only")

    override fun isOpen(): Boolean = open

    override fun close() {
        // See RangedMediaInStream.close: the owner closes the source.
        open = false
    }
}

/**
 * Sequential stream over [RangedByteSource] for the stream formats
 * (tar.gz/.xz/.bz2/.zst): reads walk forward, and [skip] is a seek, so
 * skipping an entry's data in a plain tar never fetches it. A
 * compressed tar still has to be decompressed from the start — that
 * is the format's honest cost, reported through the fetched counter.
 */
class RangedMediaInputStream(
    private val ranged: RangedByteSource
) : InputStream() {

    private var position: Long = 0L

    override fun read(): Int {
        val one = ByteArray(1)
        val read = read(one, 0, 1)
        return if (read <= 0) -1 else one[0].toInt() and 0xFF
    }

    override fun read(target: ByteArray, offset: Int, length: Int): Int {
        if (length <= 0) return 0
        val read = ranged.readAt(position, target, offset, length)
        if (read <= 0) return -1
        position += read
        return read
    }

    override fun skip(count: Long): Long {
        if (count <= 0L) return 0L
        val skipped = minOf(count, (ranged.size() - position).coerceAtLeast(0L))
        position += skipped
        return skipped
    }

    override fun available(): Int =
        minOf((ranged.size() - position).coerceAtLeast(0L), Int.MAX_VALUE.toLong()).toInt()

    override fun close() = Unit
}

/**
 * Chunk-caching [MediaByteSource] for the ZIP path, which reads
 * through the suspending source directly instead of [RangedByteSource].
 *
 * Before this, the ZIP listing counted every read through a plain
 * counting wrapper: central-directory ping-pong re-read the same
 * ranges, so the fetched counter ran past the archive's own size
 * ("fetched > total") and entry switching re-fetched ranges already
 * pulled. Aligned 64 KiB chunks in a capped LRU (192 chunks =
 * 12 MiB, same budget as [RangedByteSource]) make a range fetch
 * once while cached, and [onBytesFetched] reports unique wire
 * bytes, so the progress words stay honest.
 */
class CachedMediaByteSource(
    private val source: MediaByteSource,
    private val onBytesFetched: (Long) -> Unit = {}
) : MediaByteSource {

    /** See [RangedByteSource.activeGuard]: polled while a chunk
     *  fetch stalls, so a preempted holder frees the reader. */
    @Volatile
    var activeGuard: ArchiveGuard? = null

    private val fetchScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val chunks = object : LinkedHashMap<Long, ByteArray>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<Long, ByteArray>?
        ): Boolean = size > MAX_CACHED_CHUNKS
    }

    private var cachedSize: Long = -1L

    /** Unique bytes pulled over the wire so far. */
    var bytesFetched: Long = 0L
        private set

    override suspend fun size(): Long {
        if (cachedSize < 0L) cachedSize = source.size()
        return cachedSize
    }

    override suspend fun read(position: Long, count: Int): ByteArray {
        if (count <= 0 || position < 0L) return ByteArray(0)
        val total = size()
        if (position >= total) return ByteArray(0)
        val wanted = minOf(count.toLong(), total - position).toInt()
        val out = ByteArray(wanted)
        var read = 0
        while (read < wanted) {
            activeGuard?.check()
            val at = position + read
            val chunk = chunkAt(at / CHUNK_BYTES)
            if (chunk.isEmpty()) break
            val within = (at % CHUNK_BYTES).toInt()
            if (within >= chunk.size) break
            val take = minOf(chunk.size - within, wanted - read)
            System.arraycopy(chunk, within, out, read, take)
            read += take
        }
        return if (read == wanted) out else out.copyOf(read)
    }

    private suspend fun chunkAt(chunkIndex: Long): ByteArray {
        chunks[chunkIndex]?.let { return it }
        activeGuard?.check()
        val start = chunkIndex * CHUNK_BYTES
        val wanted = minOf(CHUNK_BYTES.toLong(), size() - start).toInt()
        if (wanted <= 0) return ByteArray(0)
        val deferred = fetchScope.async { source.read(start, wanted) }
        val fetched = try {
            var result: ByteArray? = null
            while (result == null) {
                activeGuard?.check()
                result = withTimeoutOrNull(GUARD_POLL_MS) {
                    deferred.await()
                }
            }
            result!!
        } catch (failure: Exception) {
            deferred.cancel()
            throw failure
        }
        activeGuard?.check()
        if (fetched.isNotEmpty()) {
            bytesFetched += fetched.size
            onBytesFetched(bytesFetched)
            chunks[chunkIndex] = fetched
        }
        return fetched
    }

    override fun close() {
        chunks.clear()
        fetchScope.cancel()
        runCatching { source.close() }
    }

    companion object {
        const val CHUNK_BYTES: Int = 64 * 1024
        private const val MAX_CACHED_CHUNKS: Int = 192
        private const val GUARD_POLL_MS: Long = 50L
    }
}
