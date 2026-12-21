package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.desktop.archive.ArchiveAbortedException
import com.drdisagree.teledrive.desktop.archive.ArchiveGuard
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Viewer overhaul 2026-12-21: an entry open never queues behind
 * thumbnail/prefetch work. Queued background is dropped, a
 * background holder is aborted through its guard even when it
 * is extracting the very entry being opened (the old same-label
 * exception + prefetch wait was the stall), and latest open
 * wins over a superseded open.
 */
class ViewerOverhaulGateTest {

    @Test
    fun `open drops queued thumbnails and preempts holder`() = runBlocking {
        val gate = ArchiveReaderGate()
        val order = Collections.synchronizedList(mutableListOf<String>())
        val holderStarted = CountDownLatch(1)
        val scope = CoroutineScope(Dispatchers.IO + Job())
        val thumbGuard = ArchiveGuard()
        val holder = scope.async {
            try {
                gate.withReader(
                    ArchiveReaderWork.THUMBNAIL, "a.png", thumbGuard
                ) {
                    holderStarted.countDown()
                    // Guard-checked work, like a real extract.
                    while (true) {
                        thumbGuard.check()
                        Thread.sleep(5)
                    }
                }
                "thumb-ran"
            } catch (aborted: ArchiveAbortedException) {
                "thumb-aborted"
            }
        }
        assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
        val queued = (1..5).map { i ->
            scope.async {
                try {
                    gate.withReader(ArchiveReaderWork.THUMBNAIL, "t$i.png") {
                        order += "thumb$i"
                    }
                    "ran"
                } catch (aborted: ArchiveAbortedException) {
                    "aborted"
                }
            }
        }
        delay(150)
        assertEquals(5, gate.cancelQueuedBackground())
        val opened = scope.async {
            gate.withReader(ArchiveReaderWork.USER_OPEN, "a.png") {
                order += "open"
                "opened"
            }
        }
        assertEquals("opened", opened.await())
        assertEquals("thumb-aborted", holder.await())
        queued.forEach { assertEquals("aborted", it.await()) }
        assertEquals(listOf("open"), order.toList())
        Unit
    }

    @Test
    fun `latest open wins over superseded open`() = runBlocking {
        val gate = ArchiveReaderGate()
        val order = Collections.synchronizedList(mutableListOf<String>())
        val firstStarted = CountDownLatch(1)
        val scope = CoroutineScope(Dispatchers.IO + Job())
        val firstGuard = ArchiveGuard()
        val first = scope.async {
            try {
                gate.withReader(
                    ArchiveReaderWork.USER_OPEN, "first.pdf", firstGuard
                ) {
                    firstStarted.countDown()
                    while (true) {
                        firstGuard.check()
                        Thread.sleep(5)
                    }
                }
                "first-ran"
            } catch (aborted: ArchiveAbortedException) {
                "first-aborted"
            }
        }
        assertTrue(firstStarted.await(5, TimeUnit.SECONDS))
        // Supersede: cancel the first open's guard (openEntry
        // does exactly this), then the second open must grant
        // without waiting for the first to finish naturally.
        firstGuard.cancelled = true
        val second = scope.async {
            gate.withReader(ArchiveReaderWork.USER_OPEN, "second.pdf") {
                order += "second"
                "second-opened"
            }
        }
        assertEquals("second-opened", second.await())
        assertEquals("first-aborted", first.await())
        assertEquals(listOf("second"), order.toList())
        Unit
    }
}
