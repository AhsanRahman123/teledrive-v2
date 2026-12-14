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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock

/**
 * Loopback HTTP front-end for streamed files: the player (libVLC /
 * libmpv) opens a URL, this serves byte ranges from Telegram.
 *
 * The old (1.6.26) mechanism, restored in 2.1.5: exactly one active
 * stream; serving a new file shuts the previous one down; reads are
 * serialized behind the stream's read lock. 2.1.3/2.1.4's keyed
 * multi-stream registry, chunk cache, read-ahead and neighbour
 * warming are gone — on his PC they froze seeks and collapsed the
 * network while the old single stream played and seeked.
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
        val size = lockedRead(stream) { stream.source.size() }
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

        // Newest main reader wins (2.1.6): an open-ended or large
        // GET is playback/seek; taking a fresh epoch cuts the old
        // main connection off at its next chunk and stands its
        // in-flight read down. Small bounded probes (moov/header)
        // keep epoch 0 and never disturb playback.
        val isHead = exchange.requestMethod.equals("HEAD", ignoreCase = true)
        val epoch = if (!isHead && isMainStreamRange(range, length, size)) {
            stream.newMainReader()
        } else {
            0L
        }

        exchange.responseHeaders.add("Content-Type", stream.mimeType)
        exchange.responseHeaders.add("Accept-Ranges", "bytes")
        if (range != null) {
            exchange.responseHeaders.add("Content-Range", "bytes $start-$end/$size")
        }
        if (isHead) {
            exchange.sendResponseHeaders(if (range != null) 206 else 200, -1)
            return
        }
        // A main reader may be superseded mid-body (seek) or shut
        // down (switch away): promising the full Content-Length
        // then stopping early leaves the old connection hanging
        // open waiting for bytes that will never come. Chunked
        // encoding ends the body cleanly whenever the loop ends;
        // Content-Range still carries the true size for the
        // player's duration/seek math. Probes always complete, so
        // they keep their exact length.
        exchange.sendResponseHeaders(
            if (range != null) 206 else 200,
            if (epoch != 0L) 0L else length
        )

        exchange.responseBody.use { output ->
            var position = start
            while (position <= end && !stream.closed &&
                stream.isCurrentMainReader(epoch)
            ) {
                val toRead = minOf(CHUNK.toLong(), end - position + 1).toInt()
                val data = lockedRead(stream) {
                    stream.source.read(position, toRead, epoch)
                }
                if (data.isEmpty()) break
                output.write(data)
                output.flush()
                stream.noteServed(data.size)
                position += data.size
            }
            output.flush()
        }
    }

    private fun <T> lockedRead(stream: ActiveStream, block: suspend () -> T): T =
        runBlocking {
            stream.scope.async {
                stream.readLock.withLock { block() }
            }.await()
        }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        const val CONTEXT = "/stream"
        const val CHUNK = 64 * 1024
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

/**
 * Playback/seek connections are open-ended or large; demuxer probes
 * are small bounded ranges. Only the former supersede the previous
 * main reader (2.1.6 far-seek fix) — a tail probe must never cut
 * playback off, and a seek must never fight the position it left.
 */
internal fun isMainStreamRange(
    range: LongRange?,
    length: Long,
    size: Long
): Boolean = range == null || length > MAIN_RANGE_MIN_BYTES ||
    (range.last >= size - 1 && length > PROBE_MAX_BYTES)

private const val MAIN_RANGE_MIN_BYTES = 8L * 1024 * 1024
private const val PROBE_MAX_BYTES = 256L * 1024
