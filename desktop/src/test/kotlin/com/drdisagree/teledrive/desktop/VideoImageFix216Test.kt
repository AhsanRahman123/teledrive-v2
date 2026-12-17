package com.drdisagree.teledrive.desktop

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.desktop.media.MediaStreamServer
import com.drdisagree.teledrive.desktop.viewer.ViewerKind
import com.drdisagree.teledrive.desktop.viewer.ViewerSessionManager
import java.net.Socket
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.6 slice 1 (video + image), reproducing Pranto's 2.1.5 verdicts:
 *
 * - VID-3/4 far seek froze ~38 s while data flowed, seek-back never
 *   recovered: the old range connection kept reading its old position
 *   and fought the new seek position for the file's one download.
 *   The newest main reader must supersede the old one.
 * - VID-1/IMG-3 first open / photo switch stuck on "Closing the
 *   previous viewer…": a hung release step must never hold the next
 *   viewer hostage.
 */
class VideoImageFix216Test {

    /** Slow pattern source: every chunk takes real time, like Telegram. */
    private class SlowSource(private val size: Long) : MediaByteSource {
        @Volatile var closed = false
        override suspend fun size(): Long = size
        override suspend fun read(position: Long, count: Int): ByteArray {
            delay(30)
            val n = minOf(count.toLong(), size - position).toInt()
            if (n <= 0) return ByteArray(0)
            return ByteArray(n) { ((position + it) % 251).toByte() }
        }
        override fun close() { closed = true }
    }

    /** Raw socket GET: no proxy selector can reroute loopback. */
    private fun openRange(url: String, range: String): java.io.InputStream {
        val parsed = URL(url)
        val socket = Socket(parsed.host, parsed.port)
        socket.soTimeout = 20_000
        socket.getOutputStream().write(
            ("GET ${parsed.path} HTTP/1.1\r\nHost: ${parsed.host}:${parsed.port}\r\n" +
                "Range: $range\r\nConnection: close\r\n\r\n")
                .toByteArray(Charsets.US_ASCII)
        )
        socket.getOutputStream().flush()
        val input = socket.getInputStream().buffered()
        // Skip status line + headers.
        val header = StringBuilder()
        var matched = 0
        while (matched < 4) {
            val byte = input.read()
            check(byte >= 0) { "stream closed before headers" }
            header.append(byte.toChar())
            matched = when {
                matched == 0 && byte == '\r'.code -> 1
                matched == 1 && byte == '\n'.code -> 2
                matched == 2 && byte == '\r'.code -> 3
                matched == 3 && byte == '\n'.code -> 4
                byte == '\r'.code -> 1
                else -> 0
            }
        }
        check(header.contains("206")) { "expected 206, got: $header" }
        // Main readers are chunked (a superseded reader ends its
        // body cleanly instead of hanging on a promised length);
        // decode the chunk framing so counts are payload bytes.
        return if (header.contains("chunked", ignoreCase = true)) {
            ChunkedInputStream(input)
        } else {
            input
        }
    }

    /** Minimal HTTP chunked-transfer decoder for the raw socket. */
    private class ChunkedInputStream(
        private val raw: java.io.InputStream
    ) : java.io.InputStream() {
        private var remainingInChunk = 0
        private var finished = false

        override fun read(): Int {
            val one = ByteArray(1)
            val n = read(one, 0, 1)
            return if (n < 0) -1 else one[0].toInt() and 0xFF
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (finished) return -1
            if (remainingInChunk == 0) {
                val sizeLine = readLine() ?: run {
                    finished = true
                    return -1
                }
                remainingInChunk = sizeLine.trim()
                    .substringBefore(';').toIntOrNull(16) ?: 0
                if (remainingInChunk == 0) {
                    // Terminal chunk; swallow trailers to blank line.
                    while (true) {
                        val trailer = readLine()
                        if (trailer.isNullOrEmpty()) break
                    }
                    finished = true
                    return -1
                }
            }
            val toRead = minOf(length, remainingInChunk)
            val n = raw.read(buffer, offset, toRead)
            if (n < 0) {
                finished = true
                return -1
            }
            remainingInChunk -= n
            if (remainingInChunk == 0) {
                // Chunk-trailing CRLF.
                readLine()
            }
            return n
        }

        private fun readLine(): String? {
            val line = StringBuilder()
            while (true) {
                val byte = raw.read()
                if (byte < 0) return if (line.isEmpty()) null else line.toString()
                if (byte == '\n'.code) {
                    return line.toString().trimEnd('\r')
                }
                line.append(byte.toChar())
            }
        }

        override fun close() = raw.close()
    }

    @Test
    fun `new main range reader supersedes the old seek position`() {
        val server = MediaStreamServer()
        // 16 MiB since 2.1.7 quadrupled the server chunk to
        // 256 KiB: at 4 MiB the old reader legitimately delivers
        // half the file in the 250 ms before the seek arrives,
        // which is throughput, not a supersede failure.
        val size = 16L * 1024 * 1024
        val url = server.serve("movie", "movie.mkv", "video/x-matroska") {
            SlowSource(size)
        }
        val pool = Executors.newFixedThreadPool(2)
        try {
            // Playback connection from the start, open-ended.
            val first = openRange(url, "bytes=0-")
            val firstBytes = pool.submit<Long> {
                first.use { input ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        total += read
                    }
                    total
                }
            }
            Thread.sleep(250) // let the first reader get going
            // Far seek: a new open-ended reader near the end.
            val seekAt = 12L * 1024 * 1024
            val second = openRange(url, "bytes=$seekAt-")
            val secondBytes = pool.submit<Long> {
                second.use { input ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        total += read
                    }
                    total
                }
            }
            val seekDelivered = secondBytes.get(20, TimeUnit.SECONDS)
            val oldDelivered = firstBytes.get(20, TimeUnit.SECONDS)
            assertEquals(
                "seek reader receives its whole range",
                size - seekAt, seekDelivered
            )
            assertTrue(
                "old reader is cut off promptly, not served the whole " +
                    "file in parallel (delivered $oldDelivered of $size)",
                oldDelivered < size / 2
            )
        } finally {
            pool.shutdownNow()
            server.stop()
        }
    }

    @Test
    fun `small probe range does not supersede the main reader`() {
        val server = MediaStreamServer()
        val size = 2L * 1024 * 1024
        val url = server.serve("clip", "clip.mp4", "video/mp4") {
            SlowSource(size)
        }
        val pool = Executors.newFixedThreadPool(2)
        try {
            val main = openRange(url, "bytes=0-")
            val mainBytes = pool.submit<Long> {
                main.use { input ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        total += read
                    }
                    total
                }
            }
            Thread.sleep(150)
            // Demuxer probe of the tail (moov), small bounded range.
            val probe = openRange(url, "bytes=${size - 4096}-")
            val probeBytes = probe.use { it.readBytes().size }
            assertEquals(4096, probeBytes)
            assertEquals(
                "main reader still receives the whole file",
                size, mainBytes.get(30, TimeUnit.SECONDS)
            )
        } finally {
            pool.shutdownNow()
            server.stop()
        }
    }

    @Test
    fun `hung release step does not hold the next viewer hostage`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val manager = ViewerSessionManager(scope)
            val first = manager.acquire(ViewerKind.VIDEO, "movie")
            first.onRelease { delay(60_000) } // native teardown wedged
            val second = withTimeout(6_000) {
                manager.acquire(ViewerKind.IMAGE, "photo")
            }
            assertSame(second, manager.active.value)
            assertTrue(first.isReleased)
        } finally {
            scope.cancel()
        }
    }
}
