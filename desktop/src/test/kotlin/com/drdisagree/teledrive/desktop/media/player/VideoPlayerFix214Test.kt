package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.core.media.StreamProgress
import com.drdisagree.teledrive.desktop.media.ActiveStream
import com.drdisagree.teledrive.desktop.media.MediaStreamServer
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.4 video gates from both 2.1.3 recordings, at the level
 * testable without his PC: command coalescing and transport
 * latency, toggle intent before engine events, hover isolation
 * and chip layout, post-first-frame buffering, volume
 * submit→applied latency, cold resume, chunk-fetch cancellation,
 * and neighbour prefetch not competing while playing.
 */
class VideoPlayerFix214Test {

    // -- Command queue: latest seek wins, commit/transport bounded. --

    @Test
    fun `scrub backlog coalesces and pause waits behind at most one seek`() {
        val queue = CoalescingCommandQueue("test-commands")
        try {
            val executed = Collections.synchronizedList(mutableListOf<String>())
            val firstSeekStarted = CountDownLatch(1)
            val releaseFirstSeek = CountDownLatch(1)
            // One seek in flight, blocking like a starved native setTime.
            queue.submitSeek(1_000L) {
                executed += "seek:$it"
                firstSeekStarted.countDown()
                releaseFirstSeek.await(5, TimeUnit.SECONDS)
            }
            assertTrue(firstSeekStarted.await(5, TimeUnit.SECONDS))
            // 20 scrub ticks, then the release commit, then pause.
            repeat(20) { tick ->
                queue.submitSeek(2_000L + tick * 1_000L) { executed += "seek:$it" }
            }
            queue.submitSeek(99_000L) { executed += "seek:$it" }
            val pauseRan = CountDownLatch(1)
            queue.submit {
                executed += "pause"
                pauseRan.countDown()
            }
            assertTrue(
                "pending work bounded (one seek + pause), was ${queue.pendingCount()}",
                queue.pendingCount() <= 2
            )
            releaseFirstSeek.countDown()
            assertTrue(pauseRan.await(5, TimeUnit.SECONDS))
            assertEquals(
                listOf("seek:1000", "seek:99000", "pause"),
                executed.toList()
            )
        } finally {
            queue.shutdownNow()
        }
    }

    // -- Toggle intent: every press toggles, even before events. --

    @Test
    fun `presses before engine event toggle intent each time`() {
        val intent = PlaybackIntent()
        // Engine playing; press pause, press again before the
        // paused event returns: must send play, not pause twice.
        assertFalse(intent.toggle(enginePlaying = true))
        assertTrue(intent.toggle(enginePlaying = true))
        assertFalse(intent.displayed(enginePlaying = true) == false)
        // Late paused event from the first press does not override.
        intent.onEngine(playing = false)
        assertTrue(intent.displayed(enginePlaying = false))
        // Matching event settles intent.
        intent.onEngine(playing = true)
        assertEquals(null, intent.intended)
        assertTrue(intent.displayed(enginePlaying = true))
    }

    // -- Hover isolation + chip layout. --

    @Test
    fun `hover never scrubs and chip sits on the bar`() {
        assertFalse(seekScrubAllowed(pointerPressed = false, focused = false))
        assertTrue(seekScrubAllowed(pointerPressed = true, focused = false))
        assertTrue(seekScrubAllowed(pointerPressed = false, focused = true))
        // Text-only chip (streamed) anchors just above the bar;
        // thumbnail chip anchors above its taller column. The old
        // fixed -84 floated the text chip ~50dp into the picture.
        assertEquals(-40, seekChipOffsetDp(hasPreview = false))
        assertEquals(-96, seekChipOffsetDp(hasPreview = true))
    }

    // -- Post-first-frame buffering state + one recovery. --

    @Test
    fun `starvation raises buffering once with one recovery`() {
        val detector = StarvationDetector(thresholdMs = 2_500L)
        fun sample(now: Long, time: Long, wants: Boolean = true) =
            detector.sample(now, time, wants, finished = false, durationMs = 3_600_000L)
        assertFalse(sample(0L, 50_000L))
        assertFalse(sample(1_000L, 50_000L))
        assertTrue("frozen position while wanting play = buffering", sample(3_000L, 50_000L))
        assertTrue(detector.consumeRecovery())
        assertFalse("recovery only once per episode", detector.consumeRecovery())
        // Position advances: episode ends, next stall can recover again.
        assertFalse(sample(3_500L, 51_000L))
        assertTrue(sample(6_500L, 51_000L))
        assertTrue(detector.consumeRecovery())
        // Paused on purpose is never buffering.
        assertFalse(sample(9_000L, 51_000L, wants = false))
        assertFalse(sample(12_000L, 51_000L, wants = false))
    }

    // -- Resume: start-time, no jump abandonment, no overwrite. --

    @Test
    fun `cold resume rides start options and never overwrites stored`() {
        val options = videoStartOptions(
            "http://127.0.0.1:9/stream/x/a.mkv",
            softwareDecode = false,
            startTimeMs = 58L * 60_000L + 41_000L
        )
        assertTrue(options.contains(":start-time=3521.0"))
        // A >2s delivered-position jump is not abandonment.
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

    // -- Preparing numbers: honest window, plain unknown. --

    @Test
    fun `preparing text names the window after a far seek`() {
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
        assertTrue("window point named, not bare percent: $text", text.contains("point of"))
        assertFalse(text.contains("(0%)"))
        val unknown = preparingStatusText(null, null, 0L, elapsedMs = 500L)
        assertTrue(unknown.contains("checking the stream"))
    }

    // -- Volume: latest wins, measured, initial block cannot queue. --

    @Test
    fun `volume latest wins behind a blocked apply with measured latency`() {
        val applied = Collections.synchronizedList(mutableListOf<Int>())
        val latencies = Collections.synchronizedList(mutableListOf<Long>())
        val firstApplyStarted = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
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
            // Drag during the blocked apply: only the latest applies next.
            dispatcher.submit(58, muted = false)
            dispatcher.submit(72, muted = false)
            releaseFirst.countDown()
            val deadline = System.currentTimeMillis() + 5_000L
            while (applied.size < 2 && System.currentTimeMillis() < deadline) {
                Thread.sleep(10L)
            }
            assertEquals(listOf(65, 72), applied.toList())
            assertEquals(2, latencies.size)
            assertTrue(latencies.all { it >= 0L })
        } finally {
            executor.shutdownNow()
        }
    }

    // -- Chunk fetch cancellation + empty retry. --

    @Test
    fun `abandoned chunk fetch is cancelled when its waiter leaves`() = runBlocking {
        val fetchCancelled = AtomicBoolean(false)
        val source = object : MediaByteSource {
            override suspend fun size(): Long = 64L * 1024 * 1024
            override suspend fun read(position: Long, count: Int): ByteArray {
                try {
                    delay(60_000L)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    fetchCancelled.set(true)
                    throw cancelled
                }
                return ByteArray(count)
            }
            override fun close() = Unit
        }
        val stream = ActiveStream("v", source, "video/mp4")
        try {
            val waiter = async { stream.read(0L, 100_000) }
            delay(200L)
            waiter.cancel()
            withTimeout(5_000) {
                while (!fetchCancelled.get()) delay(10)
            }
            assertTrue(fetchCancelled.get())
        } finally {
            stream.shutdown()
        }
    }

    @Test
    fun `empty superseded chunk retries as foreground`() = runBlocking {
        val reads = AtomicInteger(0)
        val source = object : MediaByteSource {
            override suspend fun size(): Long = 4L * 1024 * 1024
            override suspend fun read(position: Long, count: Int): ByteArray {
                val toRead = minOf(count.toLong(), size() - position).toInt()
                if (toRead <= 0) return ByteArray(0)
                return ByteArray(toRead) { 0x2A }
            }
            override suspend fun read(
                position: Long,
                count: Int,
                background: Boolean
            ): ByteArray {
                // First fetch superseded (empty); retry must land.
                return if (reads.incrementAndGet() == 1) {
                    ByteArray(0)
                } else {
                    read(position, count)
                }
            }
            override fun close() = Unit
        }
        val stream = ActiveStream("v", source, "video/mp4")
        try {
            val data = withTimeout(5_000) { stream.read(0L, 100_000) }
            assertEquals(100_000, data.size)
        } finally {
            stream.shutdown()
        }
    }

    // -- Neighbour prefetch must not compete while playing. --

    @Test
    fun `neighbour prefetch registers without downloading`() {
        val server = MediaStreamServer()
        try {
            val reads = AtomicInteger(0)
            server.prefetch("next", "next.mkv", "video/x-matroska") {
                object : MediaByteSource {
                    override suspend fun size(): Long = 100L * 1024 * 1024
                    override suspend fun read(position: Long, count: Int): ByteArray {
                        reads.incrementAndGet()
                        return ByteArray(count)
                    }
                    override fun close() = Unit
                }
            }
            Thread.sleep(400L)
            assertTrue(server.isServing("next"))
            assertEquals(
                "no neighbour download while a video plays",
                0, reads.get()
            )
        } finally {
            server.stop()
        }
    }
}
