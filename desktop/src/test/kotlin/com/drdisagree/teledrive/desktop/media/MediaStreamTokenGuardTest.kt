package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.media.MediaByteSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.12 stream token guard + cover-art probe table: a stale
 * viewer's release must never kill the replacement stream —
 * not even a replacement serving of the SAME file — and the
 * cover-art stream-head range must stay on the probe side of
 * the main-reader epoch table.
 */
class MediaStreamTokenGuardTest {

    private class FakeSource(private val size: Long) : MediaByteSource {
        @Volatile var closed = false
        override suspend fun size(): Long = size
        override suspend fun read(position: Long, count: Int): ByteArray {
            val n = minOf(count.toLong(), size - position).toInt()
            return if (n <= 0) ByteArray(0) else ByteArray(n)
        }
        override fun close() {
            closed = true
        }
    }

    @Test
    fun `token guard protects replacement serving of same key`() {
        val server = MediaStreamServer()
        try {
            val first = FakeSource(1_000_000)
            server.serve("movie", "movie.mp4", "video/mp4") { first }
            val firstToken = server.streamTokenFor("movie")
            assertNotNull(firstToken)
            assertEquals("movie", server.activeKey())

            // Re-serving the active key reuses stream + token.
            server.serve("movie", "movie.mp4", "video/mp4") {
                FakeSource(1_000_000)
            }
            assertEquals(firstToken, server.streamTokenFor("movie"))

            // Switch away and back: a new serving, a new token.
            val other = FakeSource(2_000_000)
            server.serve("song", "song.mp3", "audio/mpeg") { other }
            assertEquals("song", server.activeKey())
            assertNull(server.streamTokenFor("movie"))
            val second = FakeSource(1_000_000)
            server.serve("movie", "movie.mp4", "video/mp4") { second }
            val secondToken = server.streamTokenFor("movie")
            assertNotNull(secondToken)
            assertNotEquals(firstToken, secondToken)

            // The stale viewer's release is a no-op now.
            server.shutdownStream("movie", firstToken)
            assertTrue(server.isServing("movie"))
            assertFalse(second.closed)
            // Null token never shuts anything down.
            server.shutdownStream("movie", null)
            assertTrue(server.isServing("movie"))
            // Wrong key with the right token: no-op.
            server.shutdownStream("song", secondToken)
            assertTrue(server.isServing("movie"))

            // The owning viewer's release works.
            server.shutdownStream("movie", secondToken)
            assertFalse(server.isServing("movie"))
            assertNull(server.activeKey())
            assertNull(server.streamTokenFor("movie"))
        } finally {
            server.stop()
        }
    }

    @Test
    fun `active key null when nothing or unkeyed served`() {
        val server = MediaStreamServer()
        try {
            assertNull(server.activeKey())
            server.serve("oneoff.mp4", "video/mp4") { FakeSource(10) }
            assertNull(server.activeKey())
            assertNull(server.streamTokenFor(""))
        } finally {
            server.stop()
        }
    }

    @Test
    fun `cover head range is a probe never a main reader`() {
        assertEquals(256 * 1024, EmbeddedCoverArt.STREAM_HEAD_MAX_BYTES)
        val cap = EmbeddedCoverArt.STREAM_HEAD_MAX_BYTES.toLong()
        // The exact cover request against a large song.
        val size = 40L * 1024 * 1024
        val range = parseStreamRange("bytes=0-${cap - 1}", size)
        assertEquals(0L..(cap - 1), range)
        assertFalse(isMainStreamRange(range, cap, size))
        // Song exactly at the cap, and smaller than the cap:
        // range clamps to EOF, still a probe.
        assertFalse(isMainStreamRange(0L..(cap - 1), cap, cap))
        assertFalse(isMainStreamRange(0L..999L, 1_000L, 1_000L))
        // One byte past the cap reaching EOF crosses to main.
        assertTrue(
            isMainStreamRange(0L..cap, cap + 1, cap + 1)
        )
        // Playback shapes stay main: open-ended, no range, huge.
        assertTrue(isMainStreamRange(0L..(size - 1), size, size))
        assertTrue(isMainStreamRange(null, size, size))
        assertTrue(
            isMainStreamRange(
                0L..(9L * 1024 * 1024 - 1), 9L * 1024 * 1024, size
            )
        )
        // A bounded mid-file probe above the cap but below the
        // main floor does not supersede either.
        assertFalse(
            isMainStreamRange(0L..(cap + 4095), cap + 4096, size)
        )
    }
}
