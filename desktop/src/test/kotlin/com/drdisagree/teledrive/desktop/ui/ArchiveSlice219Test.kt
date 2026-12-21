package com.drdisagree.teledrive.desktop.ui

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.9 slice 2: archive thumbnail visible priority + queue cap,
 * stale-open scroll rule, last-entry bottom alignment, document
 * neighbour prefetch cap, honest fetching speed/ETA. */
class ArchiveSlice219Test {

    @Test
    fun thumbnailQueueCapIsTwiceVisible() {
        assertEquals(24, archiveThumbnailQueueCap(visibleCount = 0))
        assertEquals(16, archiveThumbnailQueueCap(visibleCount = 8))
        assertEquals(60, archiveThumbnailQueueCap(visibleCount = 30))
        // A tiny window still gets a workable floor.
        assertEquals(8, archiveThumbnailQueueCap(visibleCount = 1))
    }

    @Test
    fun visibleThumbnailsGrantNearestFirst() = runBlocking {
        val gate = ArchiveReaderGate()
        val holderStarted = CountDownLatch(1)
        val releaseHolder = CountDownLatch(1)
        val order = java.util.Collections.synchronizedList(
            mutableListOf<String>()
        )
        val scope = CoroutineScope(Dispatchers.IO + Job())
        val holder = scope.async {
            gate.withReader(ArchiveReaderWork.USER_OPEN, "open.png") {
                holderStarted.countDown()
                releaseHolder.await(5, TimeUnit.SECONDS)
            }
        }
        assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
        // Queued far-to-near by launch order; rank is distance from
        // the viewport, so nearest must grant first regardless.
        val queued = listOf(9, 2, 5).map { rank ->
            scope.async {
                gate.withReader(
                    ArchiveReaderWork.THUMBNAIL, "thumb-$rank.png",
                    rank = rank
                ) { order += "thumb-$rank" }
            }
        }
        delay(200)
        val snapshot = gate.snapshot()
        val nearest = snapshot.waiting.first { it.label == "thumb-2.png" }
        assertEquals(1, archiveQueueAhead(snapshot, nearest.token))
        releaseHolder.countDown()
        withTimeout(5_000) {
            holder.await(); queued.forEach { it.await() }
        }
        assertEquals(
            listOf("thumb-2", "thumb-5", "thumb-9"), order.toList()
        )
    }

    @Test
    fun staleOpenCancelsOnlyWhenScrolledFarAway() {
        // Opening row 50, viewport shows 40..60: still wanted.
        assertFalse(archiveOpenStaleOnScroll(50, 40, 60))
        // Scrolled a little past: within one viewport margin.
        assertFalse(archiveOpenStaleOnScroll(50, 65, 85))
        // Scrolled far away: the late open must not auto-push.
        assertTrue(archiveOpenStaleOnScroll(50, 200, 220))
        assertTrue(archiveOpenStaleOnScroll(50, 0, 20))
        // Unknown opening row / empty viewport: never stale.
        assertFalse(archiveOpenStaleOnScroll(-1, 0, 20))
        assertFalse(archiveOpenStaleOnScroll(50, -1, -1))
    }

    @Test
    fun bottomAlignsLastEntryBottomToViewportBottom() {
        // 600px viewport, 80px last row, 48px bottom padding:
        // offset puts the row's bottom 48px above viewport bottom.
        assertEquals(
            -(600 - 80 - 48),
            archiveBottomScrollOffset(
                viewportHeightPx = 600,
                itemHeightPx = 80,
                bottomPaddingPx = 48
            )
        )
        // Row taller than the viewport: top-align, still scrollable.
        assertEquals(
            0,
            archiveBottomScrollOffset(600, itemHeightPx = 900, 48)
        )
        // Unknown item height: ask for the maximum clamp.
        assertEquals(
            -600,
            archiveBottomScrollOffset(600, itemHeightPx = 0, 48)
        )
    }

    @Test
    fun documentNeighboursPrefetchTo64MbImagesStay20Mb() {
        assertEquals(
            64L * 1024 * 1024,
            neighbourPrefetchMaxBytes(isDocument = true)
        )
        assertEquals(
            20L * 1024 * 1024,
            neighbourPrefetchMaxBytes(isDocument = false)
        )
        // The 38.6 MB PDF from the verdict now prefetches; a
        // 70 MB document still does not.
        assertTrue(
            38_600_000L in 1..neighbourPrefetchMaxBytes(isDocument = true)
        )
        assertFalse(
            70L * 1024 * 1024 in
                1..neighbourPrefetchMaxBytes(isDocument = true)
        )
    }

    @Test
    fun fetchingSpeedAndEtaAreMeasuredNotInvented() {
        // 10 MB in 2 s = 5 MB/s; 30 MB left = 6 s.
        val rate = previewFetchRate(
            startMs = 1_000, startBytes = 0,
            nowMs = 3_000, nowBytes = 10_000_000,
            totalBytes = 40_000_000
        )
        assertEquals(5_000_000L, rate?.bytesPerSecond)
        assertEquals(6L, rate?.etaSeconds)
        // Too early / no movement / unknown total: no invented rate.
        assertNull(
            previewFetchRate(1_000, 0, 1_200, 500_000, 40_000_000)
        )
        assertNull(
            previewFetchRate(1_000, 5_000_000, 4_000, 5_000_000, 40_000_000)
        )
        val noTotal = previewFetchRate(0, 0, 2_000, 4_000_000, 0)
        assertEquals(2_000_000L, noTotal?.bytesPerSecond)
        assertNull(noTotal?.etaSeconds)
        assertEquals("about 6s left", previewEtaText(6))
        assertEquals("about 2m left", previewEtaText(125))
        assertEquals("about 1h 5m left", previewEtaText(3_900))
    }
}
