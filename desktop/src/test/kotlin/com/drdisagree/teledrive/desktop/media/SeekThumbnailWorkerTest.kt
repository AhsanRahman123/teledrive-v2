package com.drdisagree.teledrive.desktop.media

import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeekThumbnailCacheTest {

    private fun image(width: Int, height: Int): BufferedImage =
        BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)

    private fun tempFile(): File {
        val file = Files.createTempFile("seek-cache-test", ".bin").toFile()
        file.writeBytes(byteArrayOf(1, 2, 3, 4))
        return file
    }

    @Test
    fun `cache evicts least recently used frames at the byte cap`() {
        val file = tempFile()
        val cache = SeekThumbnailCache(capBytes = 1_000)
        cache.put(file, 0, image(10, 10)) // 400 bytes
        cache.put(file, 250, image(10, 10)) // 400 bytes
        assertNotNull(cache.get(file, 0)) // bucket 0 is now most recently used
        cache.put(file, 500, image(10, 10)) // forces one eviction

        assertTrue(cache.contains(file, 0))
        assertFalse(cache.contains(file, 250))
        assertTrue(cache.contains(file, 500))
        assertEquals(800, cache.sizeBytes())
        assertEquals(2, cache.size())
    }

    @Test
    fun `a frame larger than the whole cap is not cached`() {
        val file = tempFile()
        val cache = SeekThumbnailCache(capBytes = 100)
        cache.put(file, 0, image(10, 10))
        assertEquals(0, cache.size())
        assertEquals(0, cache.sizeBytes())
        assertNull(cache.get(file, 0))
    }

    @Test
    fun `position buckets floor to 250 ms and never go negative`() {
        assertEquals(0, SeekThumbnailWorker.bucketOf(0))
        assertEquals(0, SeekThumbnailWorker.bucketOf(249))
        assertEquals(250, SeekThumbnailWorker.bucketOf(250))
        assertEquals(1_000, SeekThumbnailWorker.bucketOf(1_100))
        assertEquals(0, SeekThumbnailWorker.bucketOf(-500))
    }
}

class SeekThumbnailWorkerTest {

    private fun image(width: Int, height: Int): BufferedImage =
        BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)

    private fun tempFile(): File {
        val file = Files.createTempFile("seek-worker-test", ".bin").toFile()
        file.writeBytes(byteArrayOf(5, 6, 7, 8))
        return file
    }

    private fun awaitCondition(timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(10)
        }
        assertTrue("condition not met within ${timeoutMs}ms", condition())
    }

    /** The first grab blocks until released; later grabs answer at once. */
    private class BlockingFirstGrabber : SeekFrameGrabber {
        val calls = CopyOnWriteArrayList<Pair<Long, Boolean>>()
        val firstStarted = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        private val callCount = AtomicInteger(0)

        override fun grab(file: File, positionMs: Long, exact: Boolean): BufferedImage {
            calls += positionMs to exact
            if (callCount.incrementAndGet() == 1) {
                firstStarted.countDown()
                releaseFirst.await(5, TimeUnit.SECONDS)
            }
            return BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB)
        }
    }

    @Test
    fun `rapid requests coalesce to the newest pending position`() {
        val file = tempFile()
        val grabber = BlockingFirstGrabber()
        val delivered = CopyOnWriteArrayList<Long>()
        val worker = SeekThumbnailWorker(grabber = grabber, refineDelayMs = 20)
        try {
            worker.request(file, 1_000) { position, _ -> delivered += position }
            assertTrue(grabber.firstStarted.await(5, TimeUnit.SECONDS))
            worker.request(file, 2_000) { position, _ -> delivered += position }
            worker.request(file, 3_000) { position, _ -> delivered += position }
            grabber.releaseFirst.countDown()

            awaitCondition { delivered.count { it == 3_000L } >= 2 }
            // The first (stale) grab ran, the middle request was
            // coalesced away, and the newest got keyframe + exact.
            assertEquals(listOf(1_000L, 3_000L, 3_000L), grabber.calls.map { it.first })
            assertEquals(listOf(false, false, true), grabber.calls.map { it.second })
            assertTrue(delivered.all { it == 3_000L })
        } finally {
            worker.close()
        }
    }

    @Test
    fun `cancel drops an in-flight result and skips refinement`() {
        val file = tempFile()
        val grabber = BlockingFirstGrabber()
        val delivered = CopyOnWriteArrayList<Long>()
        val worker = SeekThumbnailWorker(grabber = grabber, refineDelayMs = 20)
        try {
            worker.request(file, 4_000) { position, _ -> delivered += position }
            assertTrue(grabber.firstStarted.await(5, TimeUnit.SECONDS))
            worker.cancel()
            grabber.releaseFirst.countDown()
            Thread.sleep(300)
            assertTrue(delivered.isEmpty())
            assertEquals(listOf(4_000L to false), grabber.calls.toList())
        } finally {
            worker.close()
        }
    }

    @Test
    fun `exact refinement is cached and the same bucket is served from cache`() {
        val file = tempFile()
        val calls = CopyOnWriteArrayList<Pair<Long, Boolean>>()
        val grabber = SeekFrameGrabber { _, positionMs, exact ->
            calls += positionMs to exact
            if (exact) image(6, 6) else image(4, 4)
        }
        val delivered = CopyOnWriteArrayList<Int>()
        val worker = SeekThumbnailWorker(grabber = grabber, refineDelayMs = 10)
        try {
            worker.request(file, 1_000) { _, image -> delivered += image.width }
            awaitCondition { delivered.size >= 2 }
            assertEquals(listOf(4, 6), delivered.toList())
            assertEquals(listOf(1_000L to false, 1_000L to true), calls.toList())
            assertEquals(6, worker.cachedFrame(file, 1_100)?.width)

            delivered.clear()
            worker.request(file, 1_100) { _, image -> delivered += image.width }
            // Same 250 ms bucket: synchronous cache delivery, no new grab.
            assertEquals(listOf(6), delivered.toList())
            assertEquals(2, calls.size)
        } finally {
            worker.close()
        }
    }

    @Test
    fun `prewarm fills the exact cache in the background`() {
        val file = tempFile()
        val calls = CopyOnWriteArrayList<Pair<Long, Boolean>>()
        val grabber = SeekFrameGrabber { _, positionMs, exact ->
            calls += positionMs to exact
            image(5, 5)
        }
        val worker = SeekThumbnailWorker(grabber = grabber, refineDelayMs = 10)
        try {
            worker.prewarm(file, listOf(5_000, 5_100, 7_500))
            awaitCondition {
                worker.cachedFrame(file, 5_000) != null && worker.cachedFrame(file, 7_500) != null
            }
            // 5_000 and 5_100 share a bucket: one grab covers both.
            assertEquals(listOf(5_000L to true, 7_500L to true), calls.toList())
        } finally {
            worker.close()
        }
    }
}
