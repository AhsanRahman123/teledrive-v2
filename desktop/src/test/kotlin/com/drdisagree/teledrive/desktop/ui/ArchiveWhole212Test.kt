package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.desktop.archive.ArchiveAbortedException
import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import com.drdisagree.teledrive.desktop.archive.ArchiveExtractionQueue
import com.drdisagree.teledrive.desktop.archive.ArchiveExtractionRequest
import com.drdisagree.teledrive.desktop.archive.ArchiveFormat
import com.drdisagree.teledrive.desktop.archive.ArchiveGuard
import com.drdisagree.teledrive.desktop.archive.ArchiveJobState
import com.drdisagree.teledrive.desktop.archive.ArchiveProgressThrottle
import com.drdisagree.teledrive.desktop.archive.RangedByteSource
import com.drdisagree.teledrive.desktop.archive.extractToDestSafely
import com.drdisagree.teledrive.desktop.archive.normalizeArchiveEntryPath
import java.io.File
import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 2.1.12 whole-archive round: open beats thumbnails even when the
 * holder's ranged fetch stalls, thumbnail/entry caches are one,
 * paths normalise, rows memoise, extraction never destroys a
 * pre-existing destination, and the password prompt comes before
 * the remote branch.
 */
class ArchiveWhole212Test {

    private fun entry(
        path: String,
        size: Long = 10L,
        packed: Long = 5L,
        encrypted: Boolean = false
    ) = ArchiveEntryInfo(path, size, packed, false, null, encrypted)

    @Test
    fun `entry paths normalise to one shape`() {
        assertEquals("a/b.txt", normalizeArchiveEntryPath("./a/b.txt"))
        assertEquals("a/b.txt", normalizeArchiveEntryPath("/a/b.txt"))
        assertEquals("a/b.txt", normalizeArchiveEntryPath("a\\b.txt"))
        assertEquals("a/b", normalizeArchiveEntryPath("a/b/"))
        assertEquals("a/b.txt", normalizeArchiveEntryPath("a//./b.txt"))
        assertEquals("a/b.txt", normalizeArchiveEntryPath(".\\a\\b.txt"))
        // Hostile segments stay recognisable for the zip-slip guard.
        assertEquals("../evil.txt", normalizeArchiveEntryPath("../evil.txt"))
        assertEquals("", normalizeArchiveEntryPath("./"))
    }

    @Test
    fun `packed summary is unknown when any packed size is`() {
        assertNull(
            archivePackedSummary(
                listOf(entry("a.txt", packed = -1L))
            )
        )
        // Solid block: non-first entries report packed 0.
        assertNull(
            archivePackedSummary(
                listOf(
                    entry("a.txt", size = 100L, packed = 40L),
                    entry("b.txt", size = 100L, packed = 0L)
                )
            )
        )
        assertNotNull(
            archivePackedSummary(
                listOf(entry("a.txt", size = 100L, packed = 40L))
            )
        )
    }

    @Test
    fun `auto thumbnails skip big remote and rescan formats`() {
        val small = entry("a.jpg", size = 100_000L)
        val big = entry("b.jpg", size = 5L * 1024 * 1024)
        assertTrue(
            archiveAutoThumbnailAllowed(
                small, isRemote = true, ArchiveFormat.ZIP, false
            )
        )
        assertFalse(
            archiveAutoThumbnailAllowed(
                big, isRemote = true, ArchiveFormat.ZIP, false
            )
        )
        assertTrue(
            archiveAutoThumbnailAllowed(
                big, isRemote = false, ArchiveFormat.ZIP, false
            )
        )
        assertFalse(
            archiveAutoThumbnailAllowed(
                small, isRemote = false, ArchiveFormat.TAR_GZ, false
            )
        )
        assertFalse(
            archiveAutoThumbnailAllowed(
                small, isRemote = true, ArchiveFormat.SEVEN_ZIP, true
            )
        )
        assertTrue(
            archiveAutoThumbnailAllowed(
                small, isRemote = true, ArchiveFormat.SEVEN_ZIP, false
            )
        )
        assertNotNull(
            archiveRescanCostNote(ArchiveFormat.TAR_GZ, false)
        )
        assertNotNull(
            archiveRescanCostNote(ArchiveFormat.SEVEN_ZIP, true)
        )
        assertNull(archiveRescanCostNote(ArchiveFormat.ZIP, false))
    }

    @Test
    fun `progress throttle reports movement and always the end`() {
        val throttle = ArchiveProgressThrottle(100L, 64L * 1024L)
        assertTrue(throttle.shouldReport(1_000L, 1_000_000L, 0L))
        assertFalse(throttle.shouldReport(2_000L, 1_000_000L, 10L))
        assertTrue(throttle.shouldReport(200_000L, 1_000_000L, 20L))
        assertFalse(throttle.shouldReport(201_000L, 1_000_000L, 30L))
        assertTrue(throttle.shouldReport(1_000_000L, 1_000_000L, 40L))
    }

    @Test
    fun `failed extract never deletes a pre-existing destination`() {
        val dir = Files.createTempDirectory("extract-safe").toFile()
        try {
            val dest = File(dir, "keep.txt")
            dest.writeText("original")
            try {
                extractToDestSafely(dest, 10L) { part ->
                    part.writeText("partial")
                    throw ArchiveAbortedException("cancelled")
                }
                fail("abort must propagate")
            } catch (expected: ArchiveAbortedException) {
                // expected
            }
            assertEquals("original", dest.readText())
            assertFalse(File(dir, "keep.txt.part").exists())

            // Wrong size: same protection.
            try {
                extractToDestSafely(dest, 99L) { part ->
                    part.writeText("short")
                }
                fail("size mismatch must fail")
            } catch (expected: IllegalStateException) {
                // expected
            }
            assertEquals("original", dest.readText())

            // Complete + verified replaces.
            extractToDestSafely(dest, 3L) { part -> part.writeText("new") }
            assertEquals("new", dest.readText())
            assertFalse(File(dir, "keep.txt.part").exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    /** A source whose read stalls until released (blocking). */
    private class StallingSource : MediaByteSource {
        val readStarted = CountDownLatch(1)
        val release = CountDownLatch(1)
        override suspend fun size(): Long = 1_000_000L
        override suspend fun read(position: Long, count: Int): ByteArray {
            readStarted.countDown()
            // Blocking stall: cancellation cannot interrupt this;
            // only the guard poll abandoning the fetch frees the
            // holder.
            release.await(10, TimeUnit.SECONDS)
            return ByteArray(count)
        }
        override fun close() = Unit
    }

    @Test
    fun `user open preempts a thumbnail holder stalled on the wire`() =
        runBlocking {
            val gate = ArchiveReaderGate()
            val source = StallingSource()
            val ranged = RangedByteSource(source)
            val thumbGuard = ArchiveGuard()
            ranged.activeGuard = thumbGuard
            val order = Collections.synchronizedList(mutableListOf<String>())
            val scope = CoroutineScope(Dispatchers.IO + Job())
            val thumbnail = scope.async {
                try {
                    gate.withReader(
                        ArchiveReaderWork.THUMBNAIL, "thumb.jpg", thumbGuard
                    ) {
                        val buffer = ByteArray(1024)
                        ranged.readAt(0L, buffer, 0, buffer.size)
                        order += "thumbnail-finished"
                    }
                    "finished"
                } catch (aborted: ArchiveAbortedException) {
                    order += "thumbnail-aborted"
                    "aborted"
                }
            }
            assertTrue(source.readStarted.await(5, TimeUnit.SECONDS))
            val startedAt = System.currentTimeMillis()
            val open = scope.async {
                gate.withReader(ArchiveReaderWork.USER_OPEN, "photo.jpg") {
                    order += "open-ran"
                    "opened"
                }
            }
            assertEquals("opened", open.await())
            assertEquals("aborted", thumbnail.await())
            val elapsed = System.currentTimeMillis() - startedAt
            assertTrue(
                "open waited ${elapsed}ms behind a stalled thumbnail",
                elapsed < 3_000L
            )
            assertEquals(
                listOf("thumbnail-aborted", "open-ran"), order.toList()
            )
            source.release.countDown()
            ranged.close()
            scope.cancel()
        }

    private fun zipWithEntries(
        dir: File,
        entries: Map<String, ByteArray>
    ): File {
        val file = File(dir, "fixture.zip")
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return file
    }

    private fun pngBytes(): ByteArray {
        val image = java.awt.image.BufferedImage(
            8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB
        )
        val out = java.io.ByteArrayOutputStream()
        javax.imageio.ImageIO.write(image, "png", out)
        return out.toByteArray()
    }

    private fun awaitReady(state: ArchiveBrowserState) {
        val deadline = System.currentTimeMillis() + 10_000L
        while (state.loadState !is ArchiveLoadState.Ready &&
            System.currentTimeMillis() < deadline
        ) {
            Thread.sleep(25)
        }
        assertTrue(
            "archive never became Ready: ${state.loadState}",
            state.loadState is ArchiveLoadState.Ready
        )
    }

    @Test
    fun `rows memoise and folder index answers without rescans`() {
        val dir = Files.createTempDirectory("rows-memo").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val archive = zipWithEntries(
                dir,
                mapOf(
                    "docs/a.txt" to "hello".toByteArray(),
                    "docs/deep/b.txt" to "world!".toByteArray(),
                    "photo.png" to pngBytes()
                )
            )
            val state = ArchiveBrowserState(
                archivePath = archive.absolutePath,
                tempRoot = File(dir, "cache"),
                queue = ArchiveExtractionQueue(scope),
                scope = scope
            )
            state.start()
            awaitReady(state)
            val first = state.rows()
            val computes = state.rowsComputeCount
            assertSame(first, state.rows())
            assertSame(first, state.rows())
            assertEquals(computes, state.rowsComputeCount)
            assertEquals(3, state.fileEntryCount())
            val summary = state.folderSummary("docs")
            assertNotNull(summary)
            assertEquals(2, summary!!.itemCount)
            assertEquals(11L, summary.sizeBytes)
            val folderRow = first.filterIsInstance<ArchiveRow.Folder>()
                .first { it.path == "docs" }
            assertEquals(
                setOf("docs/a.txt", "docs/deep/b.txt"),
                state.rowEntryPaths(folderRow).toSet()
            )
            assertFalse(state.isRowSelected(folderRow))
            state.toggleRowSelection(folderRow)
            assertTrue(state.isRowSelected(folderRow))
            // Folder change is a real recompute, exactly once.
            state.openFolder("docs")
            state.rows()
            assertEquals(computes + 1, state.rowsComputeCount)
            state.dispose()
        } finally {
            scope.cancel()
            dir.deleteRecursively()
        }
    }

    @Test
    fun `landed thumbnail is the entry cache and opens as a hit`() {
        val dir = Files.createTempDirectory("thumb-cache").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val png = pngBytes()
            val archive = zipWithEntries(dir, mapOf("photo.png" to png))
            val state = ArchiveBrowserState(
                archivePath = archive.absolutePath,
                tempRoot = File(dir, "cache"),
                queue = ArchiveExtractionQueue(scope),
                scope = scope
            )
            state.start()
            awaitReady(state)
            val ready = state.loadState as ArchiveLoadState.Ready
            val image = ready.entries.first { it.path == "photo.png" }
            assertNull(state.cachedEntryFile(image))
            state.requestThumbnail(image)
            val deadline = System.currentTimeMillis() + 10_000L
            while (state.thumbnailFor(image) == null &&
                System.currentTimeMillis() < deadline
            ) {
                Thread.sleep(25)
            }
            assertNotNull("thumbnail never landed", state.thumbnailFor(image))
            // The thumbnail extract landed in the ENTRY cache.
            val cached = state.cachedEntryFile(image)
            assertNotNull("thumbnail did not land in entry cache", cached)
            assertEquals(png.size.toLong(), cached!!.length())
            var delivered: File? = null
            state.openEntry(image) { delivered = it }
            assertEquals(cached.absolutePath, delivered?.absolutePath)
            assertNull(state.openingEntry)
            state.dispose()
        } finally {
            scope.cancel()
            dir.deleteRecursively()
        }
    }

    @Test
    fun `password prompt comes before remote extraction`() {
        val dir = Files.createTempDirectory("remote-password").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val bytes = javaClass
                .getResourceAsStream("/archive-corpus/password.zip")!!
                .use { it.readBytes() }
            val source = object : MediaByteSource {
                override suspend fun size(): Long = bytes.size.toLong()
                override suspend fun read(
                    position: Long,
                    count: Int
                ): ByteArray {
                    val from = position.toInt().coerceIn(0, bytes.size)
                    val to = (from + count).coerceAtMost(bytes.size)
                    return bytes.copyOfRange(from, to)
                }
                override fun close() = Unit
            }
            val state = ArchiveBrowserState(
                archivePath = "password.zip",
                tempRoot = File(dir, "cache"),
                queue = ArchiveExtractionQueue(scope),
                scope = scope,
                remoteSourceFactory = { source },
                remoteFormat = ArchiveFormat.ZIP,
                remoteSizeBytes = bytes.size.toLong()
            )
            state.start()
            awaitReady(state)
            val ready = state.loadState as ArchiveLoadState.Ready
            val encrypted = ready.entries.firstOrNull { it.encrypted }
            assertNotNull("fixture must list an encrypted entry", encrypted)
            state.updateSelection(setOf(encrypted!!.path))
            state.extract(
                listOf(encrypted.path), File(dir, "out"), "password.zip"
            )
            assertTrue(
                "remote extract must prompt for the password first",
                state.passwordPromptVisible
            )
            assertEquals(
                "selection survives the prompt",
                setOf(encrypted.path), state.selection
            )
            state.dispose()
        } finally {
            scope.cancel()
            dir.deleteRecursively()
        }
    }

    @Test
    fun `extraction queue runs jobs serially to the same folder`() =
        runBlocking {
            val dir = Files.createTempDirectory("queue-serial").toFile()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val payload = ByteArray(300_000) { (it % 251).toByte() }
                val archive = zipWithEntries(
                    dir, mapOf("big.bin" to payload, "note.txt" to
                        "hi".toByteArray())
                )
                val dest = File(dir, "out")
                val queue = ArchiveExtractionQueue(scope)
                val first = queue.enqueue(
                    ArchiveExtractionRequest(
                        archive, "fixture.zip", null, dest
                    )
                )
                val second = queue.enqueue(
                    ArchiveExtractionRequest(
                        archive, "fixture.zip", null, dest
                    )
                )
                queue.awaitIdle()
                for (id in listOf(first, second)) {
                    val job = queue.jobs.value.first { it.id == id }
                    assertEquals(ArchiveJobState.COMPLETED, job.state)
                    assertTrue(
                        "serial jobs must not race the .part file: " +
                            job.failures,
                        job.failures.isEmpty()
                    )
                }
                assertEquals(
                    payload.size.toLong(), File(dest, "big.bin").length()
                )
                assertFalse(File(dest, "big.bin.part").exists())
                delay(1)
            } finally {
                scope.cancel()
                dir.deleteRecursively()
            }
        }
}
