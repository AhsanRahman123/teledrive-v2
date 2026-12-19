package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.media.MediaByteSource
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * v1 wire behaviour: exact Content-Length, never chunked, and a
 * second main-range connection never truncates the first
 * (2.1.6 epoch supersession + chunked removed 2026-12-19).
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
        assertNull("never chunked", c.getHeaderField("Transfer-Encoding"))
        val body = c.inputStream.use { it.readBytes().size }
        c.disconnect()
        return Triple(code, length, body)
    }

    @Test fun `main range answers exact length and overlapping mains both complete whole`() {
        val server = MediaStreamServer()
        val size = 4L * 1024 * 1024
        try {
            val url = server.serve("movie", "movie.mp4", "video/mp4") { source(size) }
            val pool = Executors.newFixedThreadPool(2)
            try {
                val a = pool.submit<Triple<Int, Long, Int>> { get(url, "bytes=0-") }
                val b = pool.submit<Triple<Int, Long, Int>> { get(url, "bytes=${1024 * 1024}-") }
                assertEquals(Triple(206, size, size.toInt()), a.get(20, TimeUnit.SECONDS))
                assertEquals(
                    Triple(206, size - 1024 * 1024, (size - 1024 * 1024).toInt()),
                    b.get(20, TimeUnit.SECONDS)
                )
            } finally { pool.shutdownNow() }
            // No-range GET (VLC's first open) also carries its length.
            assertEquals(Triple(200, size, size.toInt()), get(url, null))
        } finally { server.stop() }
    }
}
