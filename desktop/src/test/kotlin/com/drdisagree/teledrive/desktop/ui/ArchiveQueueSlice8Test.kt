package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import com.drdisagree.teledrive.desktop.archive.ArchiveGuard
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 8 (D19/D45): a jumped-to entry must not queue behind
 * thumbnail work, and while it waits/extracts the stage is named
 * with true queue and byte counts — never a bare "Loading".
 */
class ArchiveQueueSlice8Test {

    @Test
    fun `entry open jumps ahead of queued thumbnails and prefetch`(): Unit = runBlocking {
        val gate = ArchiveReaderGate()
        val holderStarted = CountDownLatch(1)
        val releaseHolder = CountDownLatch(1)
        val order = java.util.Collections.synchronizedList(mutableListOf<String>())
        val scope = CoroutineScope(Dispatchers.IO + Job())
        // A thumbnail holds the reader.
        val holder = scope.async {
            gate.withReader(ArchiveReaderWork.THUMBNAIL, "thumb-a.png") {
                holderStarted.countDown()
                releaseHolder.await(5, TimeUnit.SECONDS)
                order += "thumb-a"
            }
        }
        assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
        // More thumbnails and a prefetch queue behind it, then the
        // user jumps to a far picture.
        val queued = listOf(
            ArchiveReaderWork.THUMBNAIL to "thumb-b.png",
            ArchiveReaderWork.PREFETCH to "near.png",
            ArchiveReaderWork.THUMBNAIL to "thumb-c.png"
        ).map { (work, label) ->
            scope.async {
                gate.withReader(work, label) { order += label }
            }
        }
        delay(150)
        val open = scope.async {
            gate.withReader(ArchiveReaderWork.USER_OPEN, "far.png") {
                order += "far.png"
            }
        }
        delay(150)
        // The open is next after the holder, ahead of every queued
        // thumbnail/prefetch, and the snapshot says so honestly.
        val snapshot = gate.snapshot()
        assertEquals("thumb-a.png", snapshot.holder?.label)
        val openWaiter = snapshot.waiting.first { it.label == "far.png" }
        assertEquals(1, archiveQueueAhead(snapshot, openWaiter.token))
        releaseHolder.countDown()
        withTimeout(5_000) {
            holder.await(); open.await(); queued.forEach { it.await() }
        }
        assertEquals("far.png", order[1])
        // Prefetch still outranks thumbnails after the open.
        assertEquals("near.png", order[2])
    }

    @Test
    fun `entry open aborts a thumbnail extraction holding the reader`(): Unit = runBlocking {
        val gate = ArchiveReaderGate()
        val thumbGuard = ArchiveGuard()
        val holderStarted = CountDownLatch(1)
        val scope = CoroutineScope(Dispatchers.IO + Job())
        val holder = scope.async {
            runCatching {
                gate.withReader(
                    ArchiveReaderWork.THUMBNAIL, "slow.png", thumbGuard
                ) {
                    holderStarted.countDown()
                    // A long remote thumbnail fetch: writes check the
                    // guard, so the abort lands at the next write.
                    repeat(200) {
                        thumbGuard.check()
                        Thread.sleep(25)
                    }
                }
            }
        }
        assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
        val startedAt = System.currentTimeMillis()
        withTimeout(5_000) {
            gate.withReader(ArchiveReaderWork.USER_OPEN, "far.png") { }
        }
        val waitedMs = System.currentTimeMillis() - startedAt
        assertTrue("open waited ${waitedMs}ms behind thumbnail", waitedMs < 2_000)
        assertTrue(thumbGuard.cancelled)
        holder.await()
    }

    @Test
    fun `open preempts a prefetch extracting the same entry`(): Unit = runBlocking {
        // Viewer overhaul: the same-label exception is gone. An
        // open that waited for a same-entry prefetch never reached
        // the gate, so the background holder was never aborted and
        // the open stalled behind the whole queue. The open now
        // preempts even its own entry's prefetch; if that prefetch
        // already landed, the cache hit is taken inside the open.
        val gate = ArchiveReaderGate()
        val prefetchGuard = ArchiveGuard()
        val holderStarted = CountDownLatch(1)
        val scope = CoroutineScope(Dispatchers.IO + Job())
        val holder = scope.async {
            runCatching {
                gate.withReader(
                    ArchiveReaderWork.PREFETCH, "wanted.png", prefetchGuard
                ) {
                    holderStarted.countDown()
                    // A long remote prefetch fetch: writes check
                    // the guard, so the abort lands at the next
                    // write, exactly as in extraction.
                    repeat(200) {
                        prefetchGuard.check()
                        Thread.sleep(25)
                    }
                }
            }
        }
        assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
        val startedAt = System.currentTimeMillis()
        withTimeout(5_000) {
            gate.withReader(ArchiveReaderWork.USER_OPEN, "wanted.png") { }
        }
        val waitedMs = System.currentTimeMillis() - startedAt
        assertTrue(
            "open waited ${waitedMs}ms behind same-entry prefetch",
            waitedMs < 2_000
        )
        assertTrue(prefetchGuard.cancelled)
        holder.await()
    }

    @Test
    fun `cancelled waiter leaves the queue and never runs`(): Unit = runBlocking {
        val gate = ArchiveReaderGate()
        val holderStarted = CountDownLatch(1)
        val releaseHolder = CountDownLatch(1)
        val scope = CoroutineScope(Dispatchers.IO + Job())
        val holder = scope.async {
            gate.withReader(ArchiveReaderWork.USER_EXTRACT, "batch") {
                holderStarted.countDown()
                releaseHolder.await(5, TimeUnit.SECONDS)
            }
        }
        assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
        var ran = false
        val waiter = scope.launch {
            gate.withReader(ArchiveReaderWork.THUMBNAIL, "thumb.png") {
                ran = true
            }
        }
        delay(150)
        waiter.cancel()
        delay(150)
        assertTrue(gate.snapshot().waiting.isEmpty())
        releaseHolder.countDown()
        withTimeout(5_000) { holder.await(); waiter.join() }
        assertTrue(!ran)
    }

    @Test
    fun `guard deadline bounds the work not the queue wait`(): Unit = runBlocking {
        val gate = ArchiveReaderGate()
        val holderStarted = CountDownLatch(1)
        val releaseHolder = CountDownLatch(1)
        val scope = CoroutineScope(Dispatchers.IO + Job())
        val holder = scope.async {
            gate.withReader(ArchiveReaderWork.USER_EXTRACT, "batch") {
                holderStarted.countDown()
                releaseHolder.await(5, TimeUnit.SECONDS)
            }
        }
        assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
        // A thumbnail queued longer than its own deadline must not
        // abort the moment it is granted (generate-all tail).
        val thumbGuard = ArchiveGuard(300)
        val thumb = scope.async {
            gate.withReader(
                ArchiveReaderWork.THUMBNAIL, "thumb.png", thumbGuard
            ) {
                thumbGuard.check()
                "done"
            }
        }
        delay(600)
        releaseHolder.countDown()
        assertEquals("done", withTimeout(5_000) { thumb.await() })
        holder.await()
    }

    @Test
    fun `progress text names queue holder and true bytes`() {
        val bytes = { value: Long -> "$value B" }
        // Queued behind one thumbnail: named, and the open is next.
        assertEquals(
            "Waiting for a thumbnail to finish — far.png is next",
            archiveOpenProgressText(
                ArchiveOpenProgress(
                    entryPath = "photos/far.png",
                    stage = ArchiveOpenStage.QUEUED,
                    ahead = 1,
                    holderWork = ArchiveReaderWork.THUMBNAIL,
                    holderLabel = "photos/slow.png",
                    writtenBytes = 0,
                    totalBytes = 500
                ),
                bytes
            )
        )
        // Queued behind more than the holder: true count.
        assertEquals(
            "Queued behind 3 archive jobs — opening far.png",
            archiveOpenProgressText(
                ArchiveOpenProgress(
                    entryPath = "far.png",
                    stage = ArchiveOpenStage.QUEUED,
                    ahead = 3,
                    holderWork = ArchiveReaderWork.USER_EXTRACT,
                    holderLabel = "batch",
                    writtenBytes = 0,
                    totalBytes = 500
                ),
                bytes
            )
        )
        // Extracting: true bytes and a percent only against the
        // entry's own size.
        assertEquals(
            "Opening far.png — 250 B of 500 B (50%)",
            archiveOpenProgressText(
                ArchiveOpenProgress(
                    entryPath = "far.png",
                    stage = ArchiveOpenStage.EXTRACTING,
                    ahead = 0,
                    holderWork = null,
                    holderLabel = null,
                    writtenBytes = 250,
                    totalBytes = 500
                ),
                bytes
            )
        )
        assertEquals(
            "Opening far.png (500 B)…",
            archiveOpenProgressText(
                ArchiveOpenProgress(
                    entryPath = "far.png",
                    stage = ArchiveOpenStage.EXTRACTING,
                    ahead = 0,
                    holderWork = null,
                    holderLabel = null,
                    writtenBytes = 0,
                    totalBytes = 500
                ),
                bytes
            )
        )
        // No invented percent when written passes the listed size
        // or the size is unknown.
        assertNull(archiveOpenPercent(600, 500))
        assertNull(archiveOpenPercent(10, 0))
        assertEquals(50, archiveOpenPercent(250, 500))
        // Reader still opening behind a cached listing.
        assertEquals(
            "Opening the archive first, then far.png…",
            archiveOpenProgressText(
                ArchiveOpenProgress(
                    entryPath = "far.png",
                    stage = ArchiveOpenStage.WAITING_ARCHIVE,
                    ahead = 0,
                    holderWork = null,
                    holderLabel = null,
                    writtenBytes = 0,
                    totalBytes = 500
                ),
                bytes
            )
        )
    }

    @Test
    fun `escape cancels an in-flight opening before leaving the entry`() {
        // Opening the next picture: Esc cancels that opening and
        // stays on the current entry — it must not close the entry
        // and then let the finished open resurrect it.
        assertEquals(
            ArchiveEscapeAction.CANCEL_OPENING,
            archiveEscapeAction(
                entryOpen = true, query = "", currentFolder = "",
                openingEntry = true
            )
        )
        // Opening from the list: Esc cancels, stays in the archive.
        assertEquals(
            ArchiveEscapeAction.CANCEL_OPENING,
            archiveEscapeAction(
                entryOpen = false, query = "x", currentFolder = "a",
                openingEntry = true
            )
        )
        // No opening in flight: the settled one-level ladder.
        assertEquals(
            ArchiveEscapeAction.CLOSE_ENTRY,
            archiveEscapeAction(
                entryOpen = true, query = "", currentFolder = "",
                openingEntry = false
            )
        )
        assertEquals(
            ArchiveEscapeAction.EXIT_ARCHIVE,
            archiveEscapeAction(
                entryOpen = false, query = "", currentFolder = "",
                openingEntry = false
            )
        )
    }

    @Test
    fun `missing thumbnail count excludes work already in flight`() {
        fun entry(path: String) =
            ArchiveEntryInfo(path, 1000, 1000, false, null, false)
        val entries = listOf(
            entry("a.png"), entry("b.png"), entry("c.png"),
            entry("notes.txt")
        )
        assertEquals(
            1,
            archiveMissingThumbnails(
                entries,
                cachedPaths = setOf("a.png"),
                inFlightPaths = setOf("b.png")
            )
        )
    }

    @Test
    fun `header summary is one line`() {
        val bytes = { value: Long -> "$value B" }
        assertEquals(
            "12 entries · 40 B packed from 100 B · 60% smaller",
            archiveHeaderSummaryText(
                12,
                ArchivePackedSummary(40, 100, 60),
                bytes
            )
        )
        assertEquals(
            "12 entries",
            archiveHeaderSummaryText(12, null, bytes)
        )
    }
}
