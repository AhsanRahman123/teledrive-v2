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
import kotlinx.coroutines.withTimeoutOrNull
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
 * Supersession restored 2026-12-19 after CI proved the old
 * reader otherwise downloads in parallel; chunked encoding and
 * probe-priority stay removed. The keyed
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

    /**
     * The active stream's key, or null when nothing (or only an
     * unkeyed one-off) is served (2.1.12). Lets a resolver
     * refuse to serve over a foreign active stream — e.g. the
     * audio resolver must not tear down a playing video's
     * stream when a background queue advances.
     */
    @Synchronized
    fun activeKey(): String? =
        active?.takeIf { !it.closed }?.key?.takeIf { it.isNotEmpty() }

    /**
     * Identity token of [key]'s active stream (2.1.12): the
     * stream id minted for this serving, captured by the
     * viewer that served it and handed back to
     * [shutdownStream] on release. Null when [key] is not the
     * active stream. Serving the same key again after a
     * shutdown mints a new token, so a stale viewer's release
     * can never kill the replacement stream of the same file
     * (switch away and back, background-video handover).
     */
    @Synchronized
    fun streamTokenFor(key: String): String? =
        if (key.isNotEmpty() && isServing(key)) activeStreamId else null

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
     * Token-guarded [shutdownStream] (2.1.12): ends [key]'s
     * stream only when [token] is still that serving's token
     * (see [streamTokenFor]). A null token, a token from an
     * earlier serving of the same key, or a key that is no
     * longer active is a no-op — the replacement stream is
     * never killed by the viewer it replaced.
     */
    @Synchronized
    fun shutdownStream(key: String, token: String?) {
        if (token == null || token != activeStreamId) return
        shutdownStream(key)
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
            ?: lockedRead(stream, 0L) {
                stream.source.size().also { stream.cachedSize = it }
            } ?: return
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
        // Newest main reader wins: an open-ended or large GET is
        // playback/seek; taking a fresh epoch cuts the old main
        // connection off and stands its in-flight read down.
        // Small bounded probes keep epoch 0, never disturb playback.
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
            // HEAD carries the true length (2026-12-24): a
            // demuxer that probes size first (long MP3 with no
            // TLEN) otherwise has to read toward EOF to learn
            // it, thrashing the one download window against
            // the head prime. Header only — body semantics and
            // main-reader chunking are unchanged.
            exchange.responseHeaders.add(
                "Content-Length", length.toString()
            )
            exchange.sendResponseHeaders(if (range != null) 206 else 200, -1)
            return
        }
        // Probes keep exact Content-Length (they always complete
        // whole). A main reader may be superseded mid-body (seek)
        // or shut down (switch away): promising the full length
        // then stopping early leaves the old connection hanging
        // open for bytes that will never come (CI 2026-12-19,
        // read timeouts on every OS). Chunked ends the body
        // cleanly whenever the loop ends; Content-Range still
        // carries the true size for duration/seek math.
        // Audio is the exception (2026-12-24, LIFE recordings):
        // a long MP3 with no TLEN and no stored duration makes
        // the demuxer probe toward EOF for size/duration when
        // the main response is chunked with no length, and that
        // tail probe steals the one Telegram download window
        // from the head prime — position never advances. Exact
        // length on the audio main reader tells the demuxer the
        // true size up front, so no EOF probe is needed to
        // start. Video keeps chunked exactly as before.
        val exactLength = epoch == 0L ||
            stream.mimeType.startsWith("audio/")
        exchange.sendResponseHeaders(
            if (range != null) 206 else 200,
            if (exactLength) length else 0L
        )

        exchange.responseBody.use { output ->
            var position = start
            while (position <= end && !stream.closed &&
                stream.isCurrentMainReader(epoch)
            ) {
                val toRead = minOf(CHUNK.toLong(), end - position + 1).toInt()
                val data = lockedRead(stream, epoch) {
                    // Main readers claim the coordinator frontier
                    // (seek); bounded probes restore it after.
                    stream.source.read(
                        position, toRead,
                        mainReader = epoch != 0L &&
                            stream.mimeType.startsWith("audio/")
                    )
                } ?: break
                if (data.isEmpty()) {
                    // Empty mid-body is closed/EOF, never "no
                    // bytes yet" (that waits or throws in the
                    // source). The exact-length body truncates
                    // here — an honest failure, logged, not a
                    // clean chunked end the demuxer reads as EOF.
                    if (position <= end) {
                        SafeLog.d(
                            TAG,
                            "empty read at $position of $start-$end/$size " +
                                "epoch=$epoch mime=${stream.mimeType}"
                        )
                    }
                    break
                }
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
     * One serialized source read, as v1: connections take turns
     * behind the read lock, one chunk at a time. The one stand-
     * down: when this reader is superseded by a seek or the
     * stream shuts down, the in-flight read is cancelled at once
     * (null) instead of pulling the old position to the end
     * against the new one. No probe-priority cancellation — a
     * probe queues behind the current chunk, as v1.
     */
    private fun <T> lockedRead(
        stream: ActiveStream,
        epoch: Long,
        block: suspend () -> T
    ): T? = runBlocking {
        val slice = stream.scope.async {
            stream.readLock.withLock { block() }
        }
        while (true) {
            val awaited = withTimeoutOrNull(READ_STAND_DOWN_POLL_MS) {
                slice.await()
            }
            if (awaited != null || slice.isCompleted) {
                return@runBlocking slice.await()
            }
            if (stream.closed || !stream.isCurrentMainReader(epoch)) {
                slice.cancel()
                return@runBlocking null
            }
        }
        @Suppress("UNREACHABLE_CODE")
        null
    }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        const val CONTEXT = "/stream"
        const val CHUNK = 256 * 1024
        const val READ_STAND_DOWN_POLL_MS = 50L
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
 * A main (playback/seek) range vs a bounded probe: open-ended,
 * large, or reaching EOF with more than a probe's worth. Only
 * main readers supersede; a probe must never cut playback off.
 * The cover-art stream-head read is capped at exactly
 * [PROBE_MAX_BYTES] (see EmbeddedCoverArt), so it always lands
 * on the probe side of this table and never takes the epoch.
 */
internal fun isMainStreamRange(
    range: LongRange?,
    length: Long,
    size: Long
): Boolean = range == null || length > MAIN_RANGE_MIN_BYTES ||
    (range.last >= size - 1 && length > PROBE_MAX_BYTES)

private const val MAIN_RANGE_MIN_BYTES = 8L * 1024 * 1024
private const val PROBE_MAX_BYTES = 256L * 1024
