package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.media.MediaByteSource
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wire behaviour after CI 2026-12-19: bounded probes answer exact
 * Content-Length, never chunked, and complete whole. Main
 * (playback/seek) readers are chunked so a superseded or shut-down
 * reader ends cleanly instead of hanging on a promised length;
 * Content-Range still carries the true size. A seek's new main
 * reader supersedes the old one — the old position must not keep
 * downloading in parallel.
 */
class MediaStreamFaithfulTest {
    private fun source(size: Long) = object : MediaByteSource {
        override suspend fun size(): Long = size
        override suspend fun read(position: Long, count: Int): ByteArray {
            Thread.sleep(30) // force overlap between connections
            val n = minOf(count.toLong(), size - position).toInt()
            return if (n <= 0) ByteArray(0) else ByteArray(n) { 0x2A }
        }
        override fun close() {}
    }

    private fun get(url: String, range: String?): Triple<Int, Long, Int> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 5_000; c.readTimeout = 15_000
        if (range != null) c.setRequestProperty("Range", range)
        val code = c.responseCode
        val length = c.contentLengthLong
        val body = c.inputStream.use { it.readBytes().size }
        c.disconnect()
        return Triple(code, length, body)
    }

    @Test fun `probe exact length, seek supersedes old main, main completes whole`() {
        val server = MediaStreamServer()
        val size = 16L * 1024 * 1024
        try {
            val url = server.serve("movie", "movie.mp4", "video/mp4") { source(size) }
            // Bounded probe: exact length, never chunked, whole.
            val probe = URL(url).openConnection() as HttpURLConnection
            probe.connectTimeout = 5_000; probe.readTimeout = 15_000
            probe.setRequestProperty("Range", "bytes=0-4095")
            assertEquals(206, probe.responseCode)
            assertEquals(4096L, probe.contentLengthLong)
            assertNull("probe never chunked", probe.getHeaderField("Transfer-Encoding"))
            assertEquals(4096, probe.inputStream.use { it.readBytes().size })
            probe.disconnect()

            val pool = Executors.newFixedThreadPool(2)
            try {
                val a = pool.submit<Triple<Int, Long, Int>> { get(url, "bytes=0-") }
                Thread.sleep(250) // let the first reader get going
                val seekAt = 12L * 1024 * 1024
                val b = pool.submit<Triple<Int, Long, Int>> {
                    get(url, "bytes=$seekAt-")
                }
                val seek = b.get(20, TimeUnit.SECONDS)
                assertEquals(206, seek.first)
                assertEquals((size - seekAt).toInt(), seek.third)
                val old = a.get(20, TimeUnit.SECONDS)
                assertTrue(
                    "old reader cut off, not served whole (got ${old.third})",
                    old.third < size / 2
                )
            } finally { pool.shutdownNow() }
            // No-range GET (the player's first open) completes whole.
            val whole = get(url, null)
            assertEquals(200, whole.first)
            assertEquals(size.toInt(), whole.third)
        } finally { server.stop() }
    }
}
