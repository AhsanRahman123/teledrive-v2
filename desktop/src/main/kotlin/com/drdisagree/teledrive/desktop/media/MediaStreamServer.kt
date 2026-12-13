package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.core.media.StreamProgress
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking

/**
 * Loopback HTTP front-end for streamed files: the player (libVLC /
 * libmpv) opens a URL, this serves byte ranges from Telegram.
 *
 * 2.1.2 video field test: the server used to hold exactly one stream,
 * so every next/previous switch shut the old stream down, opened a
 * new source, and sat in "Preparing" again — and a prefetched
 * neighbour was impossible because serving it would kill the playing
 * file. Now streams are keyed by file: serving a file that is already
 * served (prefetched neighbour, switching back) reuses its source and
 * chunk cache, up to [MAX_STREAMS] streams stay alive (current +
 * neighbours), and the least recently used is shut down beyond that.
 *
 * Leaving is still final: [shutdownStream] ends one file's data when
 * its viewer is switched away, and [shutdownActive] ends every
 * stream when the preview itself is left — no data flows after exit.
 */
class MediaStreamServer {

    private var server: HttpServer? = null

    // Access-ordered by key; token -> stream for URL routing. Both
    // guarded by this instance's monitor.
    private val streams = LinkedHashMap<String, ActiveStream>(8, 0.75f, true)
    private val tokens = HashMap<String, ActiveStream>()
    private val tokenByKey = HashMap<String, String>()

    /**
     * Serves [key]'s file, reusing the live stream when this file is
     * already served. The factory only runs for a genuinely new
     * stream, so a switch back to a prefetched neighbour does not
     * reopen its Telegram download.
     */
    @Synchronized
    fun serve(
        key: String,
        fileName: String,
        fileMimeType: String,
        factory: () -> MediaByteSource
    ): String {
        val running = ensureServer()
        val existing = streams[key]?.takeIf { !it.closed }
        val stream = existing ?: ActiveStream(
            key = key,
            source = factory(),
            mimeType = fileMimeType.ifBlank { FALLBACK_MIME }
        ).also { created ->
            streams[key] = created
            val token = UUID.randomUUID().toString()
            tokens[token] = created
            tokenByKey[key] = token
            evictOverflow(keepKey = key)
        }
        val token = tokenByKey.getValue(key)
        val encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8)
            .replace("+", "%20")
        val url = "http://$LOOPBACK:${running.address.port}$CONTEXT/$token/$encodedName"
        SafeLog.d(TAG, "serving $fileName as $url (reused=${existing != null})")
        return url
    }

    /**
     * Unkeyed serve for one-off callers (external-player hand-off):
     * replaces whatever was served before, as it always did.
     */
    @Synchronized
    fun serve(fileName: String, fileMimeType: String, factory: () -> MediaByteSource): String {
        shutdownAllLocked()
        return serve("one-off:${UUID.randomUUID()}", fileName, fileMimeType, factory)
    }

    /**
     * Registers a neighbour's stream (or reuses the live one) so
     * switching to it reuses its source instead of reopening
     * Telegram. 2.1.4: it deliberately does NOT warm/download the
     * neighbour while a video is playing — neighbour warming at full
     * priority competed for the same network/TDLib throughput
     * exactly while the playing file was trying to hold its one
     * download window (both 2.1.3 recordings froze after seeks).
     * The playing file gets all the bandwidth; a switch pays the
     * short Preparing (~3 s) instead of freezing playback.
     */
    @Synchronized
    fun prefetch(
        key: String,
        fileName: String,
        fileMimeType: String,
        factory: () -> MediaByteSource
    ): String {
        return serve(key, fileName, fileMimeType, factory)
    }

    /** True when [key]'s stream is live and reusable. */
    @Synchronized
    fun isServing(key: String): Boolean = streams[key]?.closed == false

    /** Honest download progress for [key], for the Preparing readout. */
    suspend fun progressFor(key: String): StreamProgress? {
        val stream = synchronized(this) { streams[key] } ?: return null
        return stream.progress()
    }

    /**
     * Starvation recovery for [key]: re-request its live download
     * window once, in place, without moving it.
     */
    @Synchronized
    fun recover(key: String) {
        streams[key]?.recover()
    }

    /** Bytes already handed to the player for [key]. */
    @Synchronized
    fun bytesServedFor(key: String): Long = streams[key]?.bytesServed ?: 0L

    /**
     * Ends one file's stream: its viewer was switched away, so its
     * data stops now, while prefetched neighbours stay warm.
     */
    @Synchronized
    fun shutdownStream(key: String) {
        val stream = streams.remove(key) ?: return
        tokenByKey.remove(key)?.let { tokens.remove(it) }
        stream.shutdown()
    }

    /**
     * Ends every stream. Called when the preview is left entirely —
     * after exit, no file keeps pulling data (his 2.1.2 verdict:
     * "it is still using data, which it shouldn't").
     */
    @Synchronized
    fun shutdownActive() = shutdownAllLocked()

    @Synchronized
    fun stop() {
        shutdownAllLocked()
        server?.stop(0)
        server = null
    }

    private fun shutdownAllLocked() {
        val all = streams.values.toList()
        streams.clear()
        tokens.clear()
        tokenByKey.clear()
        all.forEach { it.shutdown() }
    }

    private fun evictOverflow(keepKey: String) {
        val iterator = streams.entries.iterator()
        while (streams.size > MAX_STREAMS && iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key == keepKey) continue
            iterator.remove()
            tokenByKey.remove(entry.key)?.let { tokens.remove(it) }
            entry.value.shutdown()
        }
    }

    private fun ensureServer(): HttpServer =
        server ?: HttpServer.create(InetSocketAddress(LOOPBACK, 0), 0).also {
            it.createContext(CONTEXT) { exchange -> handle(exchange) }
            it.executor = Executors.newCachedThreadPool { task ->
                Thread(task, "media-stream").apply { isDaemon = true }
            }
            it.start()
            server = it
        }

    private fun handle(exchange: HttpExchange) {
        val token = exchange.requestURI.path
            .removePrefix("$CONTEXT/")
            .substringBefore('/')
        val stream = synchronized(this) {
            // Touch the access order: the playing stream must never
            // be the LRU victim of a neighbour prefetch.
            tokens[token]?.also { streams[it.key] }
        }
        if (stream == null || stream.closed || !stream.beginRead()) {
            runCatching { exchange.sendResponseHeaders(404, -1) }
            exchange.close()
            return
        }
        try {
            runCatching { respond(exchange, stream) }
                .onFailure {
                    SafeLog.d(
                        TAG,
                        "stream connection ended: ${it::class.simpleName} ${it.message}"
                    )
                }
        } finally {
            stream.endRead()
            exchange.close()
        }
    }

    private fun respond(exchange: HttpExchange, stream: ActiveStream) {
        val size = runBlocking { stream.size() }
        if (size <= 0L) {
            exchange.sendResponseHeaders(404, -1)
            return
        }
        val rangeHeader = exchange.requestHeaders.getFirst("Range")
        val range = parseStreamRange(rangeHeader, size)
        if (rangeHeader != null && range == null) {
            // A range outside the file is answered honestly (416),
            // never with the whole file under a 200 — a player probing
            // past the end and receiving byte 0 corrupts its demuxer
            // state and glitches the picture.
            exchange.responseHeaders.add("Content-Range", "bytes */$size")
            exchange.sendResponseHeaders(416, -1)
            return
        }
        val start = range?.first ?: 0L
        val end = range?.last ?: (size - 1)
        val length = end - start + 1

        exchange.responseHeaders.add("Content-Type", stream.mimeType)
        exchange.responseHeaders.add("Accept-Ranges", "bytes")
        exchange.responseHeaders.add("Connection", "keep-alive")
        if (range != null) {
            exchange.responseHeaders.add("Content-Range", "bytes $start-$end/$size")
        }
        if (exchange.requestMethod.equals("HEAD", ignoreCase = true)) {
            exchange.sendResponseHeaders(if (range != null) 206 else 200, -1)
            return
        }
        exchange.sendResponseHeaders(if (range != null) 206 else 200, length)

        exchange.responseBody.use { output ->
            var position = start
            while (position <= end && !stream.closed) {
                val toRead = minOf(CHUNK.toLong(), end - position + 1).toInt()
                val data = runBlocking { stream.read(position, toRead) }
                // Shutdown during the read: discard the chunk and end
                // the response — the viewer has left, and its stream
                // must stop here, not after one more write.
                if (data.isEmpty() || stream.closed) break
                output.write(data)
                // Flush per chunk: buffered bytes sitting in the
                // server are indistinguishable from a stalled
                // stream to the player.
                output.flush()
                position += data.size
            }
            output.flush()
        }
    }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        const val CONTEXT = "/stream"
        const val CHUNK = 256 * 1024
        const val FALLBACK_MIME = "application/octet-stream"
        const val TAG = "MediaStreamServer"

        /** Current file + its two neighbours; beyond that, evict. */
        const val MAX_STREAMS = 3
    }
}

/**
 * Parses one HTTP byte range against [size]. Null means "no usable
 * range" — the caller distinguishes an absent header (serve whole)
 * from a present-but-unsatisfiable one (416).
 */
internal fun parseStreamRange(header: String?, size: Long): LongRange? {
    val value = header?.trim()?.takeIf { it.startsWith("bytes=") } ?: return null
    if (size <= 0L) return null
    val spec = value.removePrefix("bytes=").split(",").first().trim()
    val dash = spec.indexOf('-')
    if (dash < 0) return null
    val startText = spec.take(dash)
    val endText = spec.substring(dash + 1)
    return when {
        startText.isEmpty() -> {
            val suffix = endText.toLongOrNull()?.takeIf { it > 0L } ?: return null
            (size - suffix).coerceAtLeast(0L)..(size - 1)
        }

        else -> {
            val start = startText.toLongOrNull()?.takeIf { it >= 0L } ?: return null
            if (start >= size) return null
            val end = endText.toLongOrNull()?.coerceAtMost(size - 1) ?: (size - 1)
            if (start > end) null else start..end
        }
    }
}
