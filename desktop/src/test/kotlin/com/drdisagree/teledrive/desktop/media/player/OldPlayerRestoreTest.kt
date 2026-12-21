package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.core.media.StreamProgress
import com.drdisagree.teledrive.desktop.media.MediaStreamServer
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.5 old-player restore gates, reproducing Pranto's 2.1.4
 * sequence at the level testable without his PC: open (one stream,
 * Preparing numbers), pause/play truthful, seek click/drag lands
 * (range read at the seek position completes, readout can move),
 * volume latest-wins instant, resume applied and never overwritten
 * early. The stream server is the old single-stream serialized
 * mechanism: parallel probe/main connections take turns and every
 * response completes — no superseded reader truncates a response.
 */
class OldPlayerRestoreTest {

    // -- Transport: every press toggles intent, icon truthful. --

    @Test
    fun `presses before engine event toggle intent each time`() {
        val intent = PlaybackIntent()
        assertFalse(intent.toggle(enginePlaying = true))
        assertTrue(intent.toggle(enginePlaying = true))
        intent.onEngine(playing = false)
        assertTrue(intent.displayed(enginePlaying = false))
        intent.onEngine(playing = true)
        assertEquals(null, intent.intended)
        assertTrue(intent.displayed(enginePlaying = true))
    }

    @Test
    fun `hover chip sits on the bar`() {
        assertEquals(-40, seekChipOffsetDp(hasPreview = false))
        assertEquals(-96, seekChipOffsetDp(hasPreview = true))
    }

    // -- Resume: applied on open, never overwritten before settling. --

    @Test
    fun `resume confirms retries once and never overwrites stored early`() {
        assertEquals(
            ResumeDecision.WAIT,
            resumeDecision(
                timeMs = 5_000L, targetMs = 3_521_000L,
                wantsPlay = true, elapsedSinceStartMs = 1_000L,
                alreadyRetried = false
            )
        )
        assertEquals(
            ResumeDecision.CONFIRMED,
            resumeDecision(
                timeMs = 3_522_000L, targetMs = 3_521_000L,
                wantsPlay = true, elapsedSinceStartMs = 3_000L,
                alreadyRetried = false
            )
        )
        assertEquals(
            ResumeDecision.RETRY,
            resumeDecision(
                timeMs = 5_000L, targetMs = 3_521_000L,
                wantsPlay = true, elapsedSinceStartMs = 6_000L,
                alreadyRetried = false
            )
        )
        assertFalse(shouldSaveResumePosition(resumeSettled = false, timeMs = 5_000L))
        assertTrue(shouldSaveResumePosition(resumeSettled = true, timeMs = 5_000L))
        assertFalse(shouldSaveResumePosition(resumeSettled = true, timeMs = 0L))
    }

    // -- Preparing numbers: honest point after a far seek. --

    @Test
    fun `preparing text names the point after a far seek`() {
        val text = preparingStatusText(
            progress = StreamProgress(
                downloadedBytes = 10L * 1024 * 1024,
                totalBytes = 1_800L * 1024 * 1024,
                windowOffset = 900L * 1024 * 1024,
                downloading = true,
                completed = false
            ),
            bufferCachePercent = null,
            speedBytesPerSecond = 2L * 1024 * 1024,
            elapsedMs = 2_000L
        )
        assertTrue(text.contains("fetched"))
        assertTrue("point named, not bare percent: $text", text.contains("point of"))
        assertFalse(text.contains("(0%)"))
        val unknown = preparingStatusText(null, null, 0L, elapsedMs = 500L)
        assertTrue(unknown.contains("checking the stream"))
    }

    // -- Volume: latest wins behind a blocked apply, measured. --

    @Test
    fun `volume latest wins behind a blocked apply with measured latency`() {
        val applied = Collections.synchronizedList(mutableListOf<Int>())
        val latencies = Collections.synchronizedList(mutableListOf<Long>())
        val firstApplyStarted = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val executor = Executors.newSingleThreadExecutor()
        try {
            val dispatcher = LatestAudioStateDispatcher(
                enqueue = { task -> executor.execute { task() } },
                apply = { volume, _ ->
                    if (volume == 65) {
                        firstApplyStarted.countDown()
                        releaseFirst.await(5, TimeUnit.SECONDS)
                    }
                    applied += volume
                },
                onApplied = { _, _, latency -> latencies += latency }
            )
            dispatcher.submit(65, muted = false)
            assertTrue(firstApplyStarted.await(5, TimeUnit.SECONDS))
            dispatcher.submit(58, muted = false)
            dispatcher.submit(72, muted = false)
            dispatcher.submit(200, muted = false) // clamps to the 150 cap
            releaseFirst.countDown()
            val deadline = System.currentTimeMillis() + 5_000L
            while (applied.size < 2 && System.currentTimeMillis() < deadline) {
                Thread.sleep(10L)
            }
            assertEquals(listOf(65, MAX_PLAYER_VOLUME), applied.toList())
            assertEquals(2, latencies.size)
            assertTrue(latencies.all { it >= 0L })
        } finally {
            executor.shutdownNow()
        }
    }

    // -- Stream server: old single stream, serialized reads. --

    private fun patternSource(
        size: Long,
        closed: AtomicBoolean = AtomicBoolean(false),
        reads: AtomicInteger = AtomicInteger(0)
    ) = object : MediaByteSource {
        override suspend fun size(): Long = size
        override suspend fun read(position: Long, count: Int): ByteArray {
            reads.incrementAndGet()
            val toRead = minOf(count.toLong(), size - position).toInt()
            if (toRead <= 0) return ByteArray(0)
            return ByteArray(toRead) { ((position + it) % 251).toByte() }
        }
        override fun close() {
            closed.set(true)
        }
    }

    private fun get(url: String, range: String? = null): Pair<Int, ByteArray> {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 5_000
        connection.readTimeout = 10_000
        if (range != null) connection.setRequestProperty("Range", range)
        val code = connection.responseCode
        val body = if (code in 200..299) {
            connection.inputStream.use { it.readBytes() }
        } else {
            ByteArray(0)
        }
        connection.disconnect()
        return code to body
    }

    @Test
    fun `seek range read lands complete and parallel probes all complete`() {
        val server = MediaStreamServer()
        try {
            val size = 8L * 1024 * 1024
            val url = server.serve("movie", "movie.mkv", "video/x-matroska") {
                patternSource(size)
            }
            // Seek click far into the file: the range response must
            // complete with the right bytes (2.1.4: readout jumped,
            // picture froze, response truncated by supersession).
            val seekAt = 6L * 1024 * 1024
            val (code, body) = get(url, "bytes=$seekAt-${seekAt + 512 * 1024 - 1}")
            assertEquals(206, code)
            assertEquals(512 * 1024, body.size)
            assertEquals((seekAt % 251).toByte(), body[0])

            // Parallel connections (head probe, tail probe, main
            // stream) serialize and every one completes whole.
            val pool = Executors.newFixedThreadPool(4)
            try {
                val futures = listOf(0L, size - 100_000L, 1024L * 1024, 3L * 1024 * 1024)
                    .map { at ->
                        pool.submit<Pair<Int, ByteArray>> {
                            get(url, "bytes=$at-${at + 99_999}")
                        }
                    }
                futures.forEach { future ->
                    val (probeCode, probeBody) = future.get(15, TimeUnit.SECONDS)
                    assertEquals(206, probeCode)
                    assertEquals(100_000, probeBody.size)
                }
            } finally {
                pool.shutdownNow()
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun `serving a second file shuts the first down and stale key cannot kill current`() {
        val server = MediaStreamServer()
        try {
            val firstClosed = AtomicBoolean(false)
            val secondClosed = AtomicBoolean(false)
            val firstUrl = server.serve("first", "first.mkv", "video/x-matroska") {
                patternSource(1024L * 1024, firstClosed)
            }
            val secondUrl = server.serve("second", "second.mkv", "video/x-matroska") {
                patternSource(1024L * 1024, secondClosed)
            }
            val firstDeadline = System.currentTimeMillis() + 5_000
            while (!firstClosed.get() &&
                System.currentTimeMillis() < firstDeadline
            ) {
                Thread.sleep(10)
            }
            assertTrue("previous stream shut down on switch", firstClosed.get())
            assertFalse(secondClosed.get())
            assertTrue(server.isServing("second"))
            assertFalse(server.isServing("first"))
            // Late requests for the outgoing MRL never read the new file.
            assertEquals(404, get(firstUrl, "bytes=0-99").first)
            assertEquals(206, get(secondUrl, "bytes=0-99").first)
            // A stale shutdown for the old key leaves the current alone.
            server.shutdownStream("first")
            assertFalse(secondClosed.get())
            assertEquals(206, get(secondUrl, "bytes=0-99").first)
            // Serving the current file again reuses it, no restart.
            val again = server.serve("second", "second.mkv", "video/x-matroska") {
                throw AssertionError("factory must not run for the active stream")
            }
            assertEquals(secondUrl, again)
            // Leaving ends its data. The source closes when the
            // last in-flight connection handler exits (never under
            // a live read), so wait for that condition instead of
            // assuming the handler thread already ran.
            server.shutdownStream("second")
            val deadline = System.currentTimeMillis() + 5_000
            while (!secondClosed.get() &&
                System.currentTimeMillis() < deadline
            ) {
                Thread.sleep(10)
            }
            assertTrue(secondClosed.get())
        } finally {
            server.stop()
        }
    }

    @Test
    fun `neighbour prefetch does not download or replace the playing stream`() {
        val server = MediaStreamServer()
        try {
            val playingClosed = AtomicBoolean(false)
            val url = server.serve("playing", "playing.mkv", "video/x-matroska") {
                patternSource(1024L * 1024, playingClosed)
            }
            val neighbourReads = AtomicInteger(0)
            server.prefetch("next", "next.mkv", "video/x-matroska") {
                patternSource(1024L * 1024, reads = neighbourReads)
            }
            Thread.sleep(300L)
            assertFalse(playingClosed.get())
            assertTrue(server.isServing("playing"))
            assertFalse(server.isServing("next"))
            assertEquals(0, neighbourReads.get())
            assertEquals(206, get(url, "bytes=0-99").first)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `http range beyond end answers 416 not the whole file`() {
        val server = MediaStreamServer()
        try {
            val url = server.serve("movie", "movie.mkv", "video/x-matroska") {
                patternSource(1024L * 1024)
            }
            assertEquals(416, get(url, "bytes=${2L * 1024 * 1024}-").first)
        } finally {
            server.stop()
        }
    }
}
