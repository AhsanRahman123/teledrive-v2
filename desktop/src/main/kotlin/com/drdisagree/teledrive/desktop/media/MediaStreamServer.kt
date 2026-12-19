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
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock

/**
 * Loopback HTTP front-end for streamed files: the player (libVLC /
 * libmpv) opens a URL, this serves byte ranges from Telegram.
 *
 * The old (1.6.26) mechanism, restored in 2.1.5: exactly one active
 * stream; serving a new file shuts the previous one down; reads are
 * serialized behind the stream's read lock; every response carries
 * its exact Content-Length. 2.1.6/2.1.7 layered main-reader epoch
 * supersession (a second main connection truncated the first),
 * chunked encoding for main readers (no length for VLC to seek or
 * buffer against) and probe-priority read cancellation on top —
 * none of it was in v1, and the player never reached Playing.
 * Removed 2026-12-19 (slice 1, faithful v1 restore); the keyed
 * serve/reuse, progress readout and immediate shutdown on switch
 * stay, as they do not change the wire behaviour.
 */
class MediaStreamServer {

    private var server: HttpServer? = null
    private var executor: java.util.concurrent.ExecutorService? = null
    private var active: ActiveStream? = null
    private var activeStreamId: String? = null

    /**
     * Serves [key]'s file as the one active stream, shutting down
     * whatever was served before (the old behaviour). Serving the
     * file that is already active reuses its stream and URL token,
     * so a recomposition or a switch back to the playing file never
     * restarts its download mid-play.
     */
    @Synchronized
    fun serve(
        key: String,
        fileName: String,
        fileMimeType: String,
        factory: () -> MediaByteSource
    ): String {
        val running = ensureServer()
        val existing = active?.takeIf { it.key == key && key.isNotEmpty() && !it.closed }
        val streamId: String
        if (existing != null) {
            streamId = activeStreamId.orEmpty()
        } else {
            // The stream ID is part of the URL. VLC can still have
            // late range/HEAD requests for the outgoing MRL while
            // the incoming MRL is being attached; those requests
            // must never be allowed to read from the replacement file.
            streamId = UUID.randomUUID().toString().replace("-", "")
            val nextStream = ActiveStream(
                key = key,
                source = factory(),
                mimeType = fileMimeType.ifBlank { FALLBACK_MIME }
            )
            val previous = active
            active = nextStream
            activeStreamId = streamId
            previous?.shutdown()
            // Prime immediately (2.1.7): resolving the file and
            // starting its download from byte 0 used to wait for the
            // player's first HTTP request, serialising engine start
            // -> probe -> resolve -> download. Serving now kicks the
            // resolve/prime off in parallel with the engine start,
            // and caches the size so HEAD/probe answers never queue
            // behind a main-reader chunk for it.
            nextStream.scope.launch {
                runCatching { nextStream.source.size() }
                    .onSuccess { size -> nextStream.cachedSize = size }
            }
        }
        val encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8)
            .replace("+", "%20")
        val url = "http://$LOOPBACK:${running.address.port}$CONTEXT/$streamId/$encodedName"
        SafeLog.d(TAG, "serving $fileName as $url (reused=${existing != null})")
        return url
    }

    /** Unkeyed serve for one-off callers (external-player hand-off). */
    @Synchronized
    fun serve(fileName: String, fileMimeType: String, factory: () -> MediaByteSource): String =
        serve("", fileName, fileMimeType, factory)

    /**
     * Neighbour prefetch is deliberately a no-op (2.1.5 restore):
     * the old player had one stream and no neighbours, and warming
     * neighbours competed with the playing file. A switch pays the
     * short open instead of freezing playback. Returns empty; the
     * caller ignores it.
     */
    @Synchronized
    fun prefetch(
        key: String,
        fileName: String,
        fileMimeType: String,
        factory: () -> MediaByteSource
    ): String = ""

    /** True when [key] is the one active stream. */
    @Synchronized
    fun isServing(key: String): Boolean =
        active?.let { it.key == key && !it.closed } == true

    /** Honest download progress for [key], for the Preparing readout. */
    suspend fun progressFor(key: String): StreamProgress? {
        val stream = synchronized(this) {
            active?.takeIf { it.key == key }
        } ?: return null
        return stream.progress()
    }

    /** Bytes already handed to the player for [key]. */
    @Synchronized
    fun bytesServedFor(key: String): Long =
        active?.takeIf { it.key == key }?.bytesServed ?: 0L

    /**
     * Ends [key]'s stream when its viewer is switched away. A stale
     * key never kills the stream that replaced it.
     */
    @Synchronized
    fun shutdownStream(key: String) {
        val stream = active?.takeIf { it.key == key } ?: return
        active = null
        activeStreamId = null
        stream.shutdown()
    }

    /**
     * Ends the active stream (closing its byte source, which cancels
     * the TDLib ranged download behind it). Called when the preview
     * is left entirely — after exit, no file keeps pulling data.
     */
    @Synchronized
    fun shutdownActive() {
        active?.shutdown()
        active = null
        activeStreamId = null
    }

    /** [shutdownActive] plus stopping the HTTP server itself. */
    @Synchronized
    fun stop() {
        shutdownActive()
        server?.stop(0)
        server = null
        executor?.shutdownNow()
        executor = null
    }

    private fun ensureServer(): HttpServer =
        server ?: HttpServer.create(InetSocketAddress(LOOPBACK, 0), 0).also {
            it.createContext(CONTEXT) { exchange -> handle(exchange) }
            val pool = Executors.newCachedThreadPool { task ->
                Thread(task, "media-stream").apply { isDaemon = true }
            }
            it.executor = pool
            executor = pool
            it.start()
            server = it
        }

    private fun handle(exchange: HttpExchange) {
        val requestedStreamId = exchange.requestURI.rawPath
            .orEmpty()
            .removePrefix(CONTEXT)
            .trimStart('/')
            .substringBefore('/')
            .takeIf { it.isNotEmpty() }
        val stream = synchronized(this) {
            if (requestedStreamId != null && requestedStreamId == activeStreamId) active else null
        }
        if (stream == null || stream.closed || !stream.beginRead()) {
            runCatching { exchange.sendResponseHeaders(404, -1) }
            exchange.close()
            return
        }
        try {
            runCatching { respond(exchange, stream) }
                .onFailure {
                    SafeLog.d(TAG, "stream connection ended: ${it::class.simpleName} ${it.message}")
                }
        } finally {
            stream.endRead()
            exchange.close()
        }
    }

    private fun respond(exchange: HttpExchange, stream: ActiveStream) {
        val size = stream.cachedSize.takeIf { it > 0L }
            ?: lockedRead(stream) {
                stream.source.size().also { stream.cachedSize = it }
            }
        if (size <= 0L) {
            exchange.sendResponseHeaders(404, -1)
            return
        }
        val rangeHeader = exchange.requestHeaders.getFirst("Range")
        val range = parseStreamRange(rangeHeader, size)
        if (rangeHeader != null && range == null) {
            // A range outside the file is answered honestly (416),
            // never with the whole file under a 200.
            exchange.responseHeaders.add("Content-Range", "bytes */$size")
            exchange.sendResponseHeaders(416, -1)
            return
        }
        val start = range?.first ?: 0L
        val end = range?.last ?: (size - 1)
        val length = end - start + 1

        val isHead = exchange.requestMethod.equals("HEAD", ignoreCase = true)

        exchange.responseHeaders.add("Content-Type", stream.mimeType)
        exchange.responseHeaders.add("Accept-Ranges", "bytes")
        if (range != null) {
            exchange.responseHeaders.add("Content-Range", "bytes $start-$end/$size")
        }
        if (isHead) {
            exchange.sendResponseHeaders(if (range != null) 206 else 200, -1)
            return
        }
        // Exact length, as v1 sent it: VLC's HTTP access seeks and
        // buffers against Content-Length/Content-Range. Chunked
        // main responses (2.1.6) gave it neither a length nor a
        // clean truncation signal.
        exchange.sendResponseHeaders(if (range != null) 206 else 200, length)

        exchange.responseBody.use { output ->
            var position = start
            while (position <= end && !stream.closed) {
                val toRead = minOf(CHUNK.toLong(), end - position + 1).toInt()
                val data = lockedRead(stream) {
                    stream.source.read(position, toRead)
                }
                if (data.isEmpty()) break
                output.write(data)
                output.flush()
                if (stream.firstByteAtMs == 0L) {
                    SafeLog.d(
                        TAG,
                        "first byte for ${stream.key} after " +
                            "${System.currentTimeMillis() - stream.servedAtMs}ms " +
                            "(range start $start)"
                    )
                }
                stream.noteServed(data.size)
                position += data.size
            }
            output.flush()
        }
    }

    /**
     * One serialized source read, exactly as v1: connections take
     * turns behind the read lock, one chunk at a time. No slicing,
     * no cancellation of an in-flight read — cancelling and
     * re-reading churned the file's one Telegram download window
     * (each re-read re-requested its position).
     */
    private fun <T> lockedRead(
        stream: ActiveStream,
        block: suspend () -> T
    ): T = runBlocking {
        stream.scope.async {
            stream.readLock.withLock { block() }
        }.await()
    }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        const val CONTEXT = "/stream"
        const val CHUNK = 256 * 1024
        const val FALLBACK_MIME = "application/octet-stream"
        const val TAG = "MediaStreamServer"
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
