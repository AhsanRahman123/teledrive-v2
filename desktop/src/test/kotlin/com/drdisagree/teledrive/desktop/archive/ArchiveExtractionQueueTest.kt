package com.drdisagree.teledrive.desktop.archive

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The extraction queue's §9.2/§3.3 discipline: jobs finish with named
 * per-entry failures, the rest of the job still goes, a broken archive
 * fails its job (not the queue), and a hostile entry path goes nowhere.
 */
class ArchiveExtractionQueueTest {

    private fun fixture(name: String): File {
        val dir = Files.createTempDirectory("queue-corpus").toFile()
        val stream = javaClass.getResourceAsStream("/archive-corpus/$name")
            ?: error("missing test fixture $name")
        val file = File(dir, name)
        stream.use { input -> file.outputStream().use { input.copyTo(it) } }
        return file
    }

    private fun newQueue(): Pair<ArchiveExtractionQueue, CoroutineScope> {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return ArchiveExtractionQueue(scope) to scope
    }

    @Test
    fun `extract all lands every entry in the chosen folder`() = runBlocking {
        val (queue, scope) = newQueue()
        try {
            val dest = Files.createTempDirectory("queue-dest").toFile()
            val id = queue.enqueue(
                ArchiveExtractionRequest(
                    archiveFile = fixture("plain.zip"),
                    archiveLabel = "plain.zip",
                    entryPaths = null,
                    destinationDir = dest
                )
            )
            queue.awaitIdle()
            val job = queue.jobs.value.first { it.id == id }
            assertEquals(ArchiveJobState.COMPLETED, job.state)
            assertTrue(job.failures.isEmpty())
            assertEquals(40560L, File(dest, "payload/payload").length())
            assertTrue(File(dest, "payload/note.txt").readText().contains("corpus"))
            assertEquals(10, job.completedEntries)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `one corrupt entry fails by name and the rest still extract`() = runBlocking {
        val (queue, scope) = newQueue()
        try {
            val dest = Files.createTempDirectory("queue-dest").toFile()
            val id = queue.enqueue(
                ArchiveExtractionRequest(
                    archiveFile = fixture("corrupt.zip"),
                    archiveLabel = "corrupt.zip",
                    entryPaths = null,
                    destinationDir = dest
                )
            )
            queue.awaitIdle()
            val job = queue.jobs.value.first { it.id == id }
            assertEquals(ArchiveJobState.COMPLETED, job.state)
            assertTrue(
                "failures name the damaged entry: ${job.failures}",
                job.failures.any { it.entryPath == "payload/payload" }
            )
            assertTrue(job.completedEntries > 0)
            assertTrue(File(dest, "payload/note.txt").exists())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a password archive without a password fails its job, not the queue`() = runBlocking {
        val (queue, scope) = newQueue()
        try {
            val dest = Files.createTempDirectory("queue-dest").toFile()
            val badId = queue.enqueue(
                ArchiveExtractionRequest(
                    archiveFile = fixture("password.7z"),
                    archiveLabel = "password.7z",
                    entryPaths = null,
                    destinationDir = dest
                )
            )
            val goodId = queue.enqueue(
                ArchiveExtractionRequest(
                    archiveFile = fixture("plain.zip"),
                    archiveLabel = "plain.zip",
                    entryPaths = null,
                    destinationDir = dest
                )
            )
            queue.awaitIdle()
            val bad = queue.jobs.value.first { it.id == badId }
            val good = queue.jobs.value.first { it.id == goodId }
            assertEquals(ArchiveJobState.FAILED, bad.state)
            assertTrue(bad.error != null)
            assertEquals(ArchiveJobState.COMPLETED, good.state)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `an entry path escaping the destination is refused by name`() = runBlocking {
        val (queue, scope) = newQueue()
        try {
            val hostile = File.createTempFile("hostile", ".zip")
            ZipOutputStream(hostile.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("../evil.txt"))
                zip.write("evil".toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("good.txt"))
                zip.write("good".toByteArray())
                zip.closeEntry()
            }
            val dest = Files.createTempDirectory("queue-dest").toFile()
            val id = queue.enqueue(
                ArchiveExtractionRequest(
                    archiveFile = hostile,
                    archiveLabel = "hostile.zip",
                    entryPaths = null,
                    destinationDir = dest
                )
            )
            queue.awaitIdle()
            val job = queue.jobs.value.first { it.id == id }
            assertEquals(ArchiveJobState.COMPLETED, job.state)
            assertTrue(job.failures.any { it.entryPath == "../evil.txt" })
            assertTrue(File(dest, "good.txt").exists())
            assertFalse(File(dest.parentFile, "evil.txt").exists())
        } finally {
            scope.cancel()
        }
    }
}
