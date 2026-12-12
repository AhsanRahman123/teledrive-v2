package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.core.media.StreamProgress
import com.drdisagree.teledrive.desktop.media.ActiveStream
import com.drdisagree.teledrive.desktop.media.MediaStreamServer
import com.drdisagree.teledrive.desktop.media.parseStreamRange
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.prefs.Preferences
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.3 video slice: the 2.1.2 field-test verdicts — long Preparing
 * with collapsing network, Preparing on every switch, dead
 * next/previous and transport, green corruption on small MP4s,
 * non-instant volume, slider hover creep with no readout, low
 * resolution after glitch recovery, black overlay as an option,
 * custom seek interval, and data flowing after exit.
 */
class VideoPlayerFix213Test {

    // -- Preparing says its reason, bytes and speed; never spinner-only. --

    @Test
    fun `preparing status names fetched bytes percent and speed`() {
        val text = preparingStatusText(
            progress = StreamProgress(
                downloadedBytes = 2L * 1024 * 1024,
                totalBytes = 8L * 1024 * 1024,
                windowOffset = 0L,
                downloading = true,
                completed = false
            ),
            bufferCachePercent = null,
            speedBytesPerSecond = 1024L * 1024,
            elapsedMs = 3_000L
        )
        assertTrue(text.contains("Buffering"))
        assertTrue(text.contains("25%"))
        assertTrue(text.contains("/s"))
    }

    @Test
    fun `preparing status admits waiting and elapsed time`() {
        val text = preparingStatusText(
            progress = StreamProgress(0L, 637L * 1024, 0L, downloading = false, completed = false),
            bufferCachePercent = null,
            speedBytesPerSecond = 0L,
            elapsedMs = 12_000L
        )
        assertTrue(text.contains("waiting for data"))
        assertTrue(text.contains("12s so far"))
    }

    @Test
    fun `stream speed is honest about unknown samples`() {
        assertEquals(1_000L, streamSpeedBytesPerSecond(0L, 0L, 2_000L, 2_000L))
        assertEquals(0L, streamSpeedBytesPerSecond(5_000L, 0L, 2_000L, 2_000L))
        assertEquals(0L, streamSpeedBytesPerSecond(0L, 2_000L, 2_000L, 2_000L))
    }

    // -- Stuck start restarts once with software decode. --

    @Test
    fun `watchdog restarts a stuck start once and only once`() {
        assertEquals(
            PreparingWatchdogAction.RESTART_SOFTWARE_DECODE,
            preparingWatchdogAction(9_000L, hasFrame = false, playing = false, finished = false, alreadyRestarted = false)
        )
        assertEquals(
            PreparingWatchdogAction.NONE,
            preparingWatchdogAction(9_000L, hasFrame = false, playing = false, finished = false, alreadyRestarted = true)
        )
        assertEquals(
            PreparingWatchdogAction.NONE,
            preparingWatchdogAction(9_000L, hasFrame = true, playing = false, finished = false, alreadyRestarted = false)
        )
        assertEquals(
            PreparingWatchdogAction.NONE,
            preparingWatchdogAction(2_000L, hasFrame = false, playing = false, finished = false, alreadyRestarted = false)
        )
    }

    @Test
    fun `start options cache streamed media and fall back to software decode`() {
        val streamed = videoStartOptions("http://127.0.0.1:9/stream/x/a.mp4", false, 0L)
        assertTrue(streamed.contains(":network-caching=3000"))
        assertTrue(streamed.contains(":http-reconnect=true"))
        assertFalse(streamed.contains(":avcodec-hw=none"))

        val fallback = videoStartOptions("http://127.0.0.1:9/stream/x/a.mp4", true, 61_500L)
        assertTrue(fallback.contains(":avcodec-hw=none"))
        assertTrue(fallback.contains(":start-time=61.5"))

        val local = videoStartOptions("C:/videos/a.mkv", false, 0L)
        assertTrue(local.contains(":file-caching=1000"))
    }

    // -- Transport next/previous walk folder videos, streamed included. --

    @Test
    fun `neighbours walk videos in folder order and stop at the ends`() {
        val files = listOf(
            "img1" to false, "vid1" to true, "vid2" to true,
            "doc" to false, "vid3" to true
        )
        assertEquals(null to "vid2", neighbourVideoIds(files, "vid1"))
        assertEquals("vid1" to "vid3", neighbourVideoIds(files, "vid2"))
        assertEquals("vid2" to null, neighbourVideoIds(files, "vid3"))
        assertEquals(null to null, neighbourVideoIds(files, "img1"))
    }

    // -- Green corruption and shrunken frames are detected, scenes are not. --

    @Test
    fun `green corruption frame is detected and a normal frame is not`() {
        val width = 128
        val height = 72
        val rowBytes = width * 4
        val green = ByteArray(rowBytes * height)
        for (i in green.indices step 4) {
            green[i] = 0 // blue
            green[i + 1] = 180.toByte() // green
            green[i + 2] = 0 // red
            green[i + 3] = 255.toByte()
        }
        assertTrue(isGreenCorruptionFrame(green, width, height, rowBytes))

        val scene = ByteArray(rowBytes * height) { index ->
            ((index * 37) % 256).toByte()
        }
        assertFalse(isGreenCorruptionFrame(scene, width, height, rowBytes))
    }

    @Test
    fun `shrunken frame needs both dimensions smaller`() {
        assertTrue(isShrunkenFrame(1920, 1080, 640, 360))
        assertFalse(isShrunkenFrame(1920, 1080, 1920, 1080))
        // Rotation swap trades width for height; not shrinkage.
        assertFalse(isShrunkenFrame(1920, 1080, 1080, 1920))
    }

    // -- Slider: hover alone never changes the value. --

    @Test
    fun `slider value changes only from press drag or focus`() {
        assertFalse(sliderChangeAllowed(pointerPressed = false, dragging = false, focused = false))
        assertTrue(sliderChangeAllowed(pointerPressed = true, dragging = false, focused = false))
        assertTrue(sliderChangeAllowed(pointerPressed = false, dragging = true, focused = false))
        assertTrue(sliderChangeAllowed(pointerPressed = false, dragging = false, focused = true))
    }

    // -- Custom seek interval. --

    @Test
    fun `custom seek interval parses seconds and minutes-seconds`() {
        assertEquals(7, parseCustomSeekIntervalSeconds("7"))
        assertEquals(90, parseCustomSeekIntervalSeconds("1:30"))
        assertEquals(600, parseCustomSeekIntervalSeconds("10:00"))
        assertNull(parseCustomSeekIntervalSeconds("0"))
        assertNull(parseCustomSeekIntervalSeconds("601"))
        assertNull(parseCustomSeekIntervalSeconds("1:75"))
        assertNull(parseCustomSeekIntervalSeconds("abc"))
        assertNull(parseCustomSeekIntervalSeconds(""))
    }

    // -- Black overlay is a two-way settings option, on by default. --

    @Test
    fun `black overlay defaults on and round-trips off and back on`() {
        val node = Preferences.userRoot()
            .node("com/drdisagree/teledrive/test-${UUID.randomUUID()}")
        try {
            assertTrue(PlayerControlPreferencesStore.load(node, null).showBlackOverlay)
            PlayerControlPreferencesStore.save(
                node, PlayerControlPreferences(showBlackOverlay = false)
            )
            assertFalse(PlayerControlPreferencesStore.load(node, null).showBlackOverlay)
            PlayerControlPreferencesStore.save(
                node, PlayerControlPreferences(showBlackOverlay = true)
            )
            assertTrue(PlayerControlPreferencesStore.load(node, null).showBlackOverlay)
        } finally {
            runCatching { node.removeNode() }
        }
    }

    // -- HTTP ranges: unsatisfiable is honest, never whole-file. --

    @Test
    fun `stream ranges parse and reject beyond-end probes`() {
        assertEquals(0L..99L, parseStreamRange("bytes=0-99", 1_000L))
        assertEquals(500L..999L, parseStreamRange("bytes=500-", 1_000L))
        assertEquals(900L..999L, parseStreamRange("bytes=-100", 1_000L))
        assertNull(parseStreamRange("bytes=1000-", 1_000L))
        assertNull(parseStreamRange("bytes=-0", 1_000L))
        assertNull(parseStreamRange(null, 1_000L))
    }

    // -- Keyed streams: reuse, prefetch, per-file and full shutdown. --

    @Test
    fun `serving a prefetched neighbour reuses its stream`() {
        val server = MediaStreamServer()
        try {
            val factories = AtomicInteger(0)
            val source = { countingSource(2L * 1024 * 1024, AtomicInteger(0)) }
            server.prefetch("next", "next.mp4", "video/mp4") {
                factories.incrementAndGet()
                source()
            }
            val url = server.serve("next", "next.mp4", "video/mp4") {
                factories.incrementAndGet()
                source()
            }
            assertEquals("factory must run once for a reused stream", 1, factories.get())
            assertTrue(server.isServing("next"))
            assertTrue(url.contains("/stream/"))
        } finally {
            server.stop()
        }
    }

    @Test
    fun `shutdown of one file keeps neighbours and full shutdown ends all`() {
        val server = MediaStreamServer()
        val closedA = AtomicBoolean(false)
        val closedB = AtomicBoolean(false)
        try {
            server.serve("a", "a.mp4", "video/mp4") { closingSource(closedA) }
            server.serve("b", "b.mp4", "video/mp4") { closingSource(closedB) }
            server.shutdownStream("a")
            assertTrue(closedA.get())
            assertFalse("neighbour stays warm on switch", closedB.get())
            assertTrue(server.isServing("b"))
            server.shutdownActive()
            assertTrue("exit ends every stream", closedB.get())
            assertFalse(server.isServing("b"))
        } finally {
            server.stop()
        }
    }

    @Test
    fun `stream registry evicts beyond current plus neighbours`() {
        val server = MediaStreamServer()
        try {
            for (id in listOf("1", "2", "3", "4")) {
                server.serve(id, "$id.mp4", "video/mp4") {
                    countingSource(1024L, AtomicInteger(0))
                }
            }
            assertFalse(server.isServing("1"))
            assertTrue(server.isServing("4"))
        } finally {
            server.stop()
        }
    }

    @Test
    fun `http range beyond end answers 416 not the whole file`() {
        val server = MediaStreamServer()
        try {
            val url = server.serve("v", "v.mp4", "video/mp4") {
                countingSource(100_000L, AtomicInteger(0))
            }
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("Range", "bytes=200000-")
            assertEquals(416, connection.responseCode)
            connection.disconnect()

            val ok = URL(url).openConnection() as HttpURLConnection
            ok.setRequestProperty("Range", "bytes=0-99")
            assertEquals(206, ok.responseCode)
            assertEquals(100, ok.inputStream.readBytes().size)
            ok.disconnect()
        } finally {
            server.stop()
        }
    }

    // -- Chunk cache: revisits are free, read-ahead keeps flowing. --

    @Test
    fun `chunk cache serves revisits without re-reading the source`() = runBlocking {
        val reads = AtomicInteger(0)
        val positions = java.util.Collections.synchronizedList(mutableListOf<Long>())
        val source = object : MediaByteSource {
            override suspend fun size(): Long = 4L * 1024 * 1024
            override suspend fun read(position: Long, count: Int): ByteArray {
                reads.incrementAndGet()
                positions += position
                val toRead = minOf(count.toLong(), size() - position).toInt()
                if (toRead <= 0) return ByteArray(0)
                return ByteArray(toRead) { ((position + it) % 251).toByte() }
            }
            override fun close() = Unit
        }
        val stream = ActiveStream("v", source, "video/mp4")
        try {
            val first = stream.read(0L, 100_000)
            assertEquals(100_000, first.size)
            val afterFirst = reads.get()
            val again = stream.read(0L, 100_000)
            assertTrue(first.contentEquals(again))
            assertEquals(
                "cached chunk must not re-read its own range",
                1, positions.count { it == 0L }
            )
            // Read-ahead: the next chunk is fetched without being asked.
            val deadline = System.currentTimeMillis() + 3_000L
            while (reads.get() <= afterFirst && System.currentTimeMillis() < deadline) {
                Thread.sleep(25L)
            }
            assertTrue("read-ahead should fetch the next chunk", reads.get() > afterFirst)
        } finally {
            stream.shutdown()
        }
    }

    private fun countingSource(size: Long, reads: AtomicInteger) =
        object : MediaByteSource {
            override suspend fun size(): Long = size
            override suspend fun read(position: Long, count: Int): ByteArray {
                reads.incrementAndGet()
                val toRead = minOf(count.toLong(), size - position).toInt()
                if (toRead <= 0) return ByteArray(0)
                return ByteArray(toRead) { ((position + it) % 251).toByte() }
            }
            override fun close() = Unit
        }

    private fun closingSource(closed: AtomicBoolean) = object : MediaByteSource {
        override suspend fun size(): Long = 1024L
        override suspend fun read(position: Long, count: Int): ByteArray =
            ByteArray(minOf(count, 1024))
        override fun close() {
            closed.set(true)
        }
    }
}
