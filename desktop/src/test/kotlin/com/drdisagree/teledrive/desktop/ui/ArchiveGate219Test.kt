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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 2.1.9 archive ownership: the gate travels with the reader,
 * park/close/evict wait for idle or defer, queued work is
 * cancelled on retire, and close never runs concurrently with
 * an in-flight extract.
 */
class ArchiveGate219Test {

    @Test
    fun `retire cancels queued work and closes only when idle`(): Unit =
        runBlocking {
            val gate = ArchiveReaderGate()
            val order = Collections.synchronizedList(mutableListOf<String>())
            val holderStarted = CountDownLatch(1)
            val releaseHolder = CountDownLatch(1)
            val scope = CoroutineScope(Dispatchers.IO + Job())
            val holder = scope.async {
                gate.withReader(ArchiveReaderWork.THUMBNAIL, "thumb.png") {
                    holderStarted.countDown()
                    releaseHolder.await(5, TimeUnit.SECONDS)
                    order += "extract-done"
                }
            }
            assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
            val queued = scope.async {
                try {
                    gate.withReader(ArchiveReaderWork.PREFETCH, "near.png") {
                        order += "prefetch-ran"
                    }
                    "ran"
                } catch (aborted: ArchiveAbortedException) {
                    "aborted"
                }
            }
            delay(150)
            gate.retireAndCloseWhenIdle { order += "closed" }
            // Close deferred: holder still extracting.
            assertFalse(order.contains("closed"))
            assertEquals("aborted", queued.await())
            releaseHolder.countDown()
            holder.await()
            // Close ran after the extract, never during it.
            assertEquals(listOf("extract-done", "closed"), order.toList())
            assertTrue(gate.isRetired())
            assertTrue(gate.isIdle())
        }

    @Test
    fun `retire aborts the holder through its guard`(): Unit = runBlocking {
        val gate = ArchiveReaderGate()
        val guard = ArchiveGuard()
        val holderStarted = CountDownLatch(1)
        val scope = CoroutineScope(Dispatchers.IO + Job())
        val holder = scope.async {
            try {
                gate.withReader(
                    ArchiveReaderWork.THUMBNAIL, "thumb.png", guard
                ) {
                    holderStarted.countDown()
                    // Reader write loop shape: guard checked per chunk.
                    repeat(200) {
                        guard.check()
                        Thread.sleep(10)
                    }
                    "finished"
                }
            } catch (aborted: ArchiveAbortedException) {
                "aborted"
            }
        }
        assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
        var closed = false
        gate.retireAndCloseWhenIdle { closed = true }
        assertEquals("aborted", holder.await())
        assertTrue(closed)
    }

    @Test
    fun `new work after retire is refused, retire is idempotent`(): Unit =
        runBlocking {
            val gate = ArchiveReaderGate()
            var closes = 0
            gate.retireAndCloseWhenIdle { closes++ }
            gate.retireAndCloseWhenIdle { closes++ }
            assertEquals(1, closes)
            try {
                gate.withReader(ArchiveReaderWork.USER_OPEN, "a.png") { }
                fail("retired gate must refuse new work")
            } catch (expected: ArchiveAbortedException) {
                // expected
            }
        }

    @Test
    fun `runWhenIdle defers load-replace close behind in-flight work`(): Unit =
        runBlocking {
            val gate = ArchiveReaderGate()
            val order = Collections.synchronizedList(mutableListOf<String>())
            val holderStarted = CountDownLatch(1)
            val releaseHolder = CountDownLatch(1)
            val scope = CoroutineScope(Dispatchers.IO + Job())
            val holder = scope.async {
                gate.withReader(ArchiveReaderWork.USER_OPEN, "a.png") {
                    holderStarted.countDown()
                    releaseHolder.await(5, TimeUnit.SECONDS)
                    order += "extract-done"
                }
            }
            assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
            gate.runWhenIdle { order += "previous-closed" }
            assertFalse(order.contains("previous-closed"))
            releaseHolder.countDown()
            holder.await()
            assertEquals(
                listOf("extract-done", "previous-closed"),
                order.toList()
            )
            // Gate lives on for the next reader.
            assertFalse(gate.isRetired())
            val next = scope.async {
                gate.withReader(ArchiveReaderWork.USER_OPEN, "b.png") { 7 }
            }
            assertEquals(7, next.await())
        }
}
