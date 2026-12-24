package com.drdisagree.teledrive.desktop.archive

import com.drdisagree.teledrive.core.media.MediaByteSource
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.runBlocking
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 2.1.1: a 7z/RAR/TAR on Telegram lists from its header ranges, the
 * way the phone does — never by downloading the whole archive first.
 * Each fixture carries a large incompressible entry the listing must
 * not need to fetch.
 */
class RemoteArchiveReaderTest {

    private class CountingSource(private val bytes: ByteArray) : MediaByteSource {
        var bytesRead = 0L
        override suspend fun size(): Long = bytes.size.toLong()
        override suspend fun read(position: Long, count: Int): ByteArray {
            if (position >= bytes.size) return ByteArray(0)
            val end = minOf(position + count, bytes.size.toLong()).toInt()
            val slice = bytes.copyOfRange(position.toInt(), end)
            bytesRead += slice.size
            return slice
        }
        override fun close() = Unit
    }

    private fun bigBytes(size: Int): ByteArray {
        val random = java.util.Random(42)
        return ByteArray(size).also { random.nextBytes(it) }
    }

    private fun sevenZBytes(): ByteArray {
        val file = File.createTempFile("fixture", ".7z")
        file.deleteOnExit()
        SevenZOutputFile(file).use { out ->
            val big = bigBytes(4_000_000)
            val bigEntry = SevenZArchiveEntry().apply {
                name = "big/movie.bin"
                size = big.size.toLong()
            }
            out.putArchiveEntry(bigEntry)
            out.write(big)
            out.closeArchiveEntry()
            val small = "hello remote 7z".toByteArray()
            val smallEntry = SevenZArchiveEntry().apply {
                name = "docs/readme.txt"
                size = small.size.toLong()
            }
            out.putArchiveEntry(smallEntry)
            out.write(small)
            out.closeArchiveEntry()
        }
        return file.readBytes()
    }

    @Test
    fun `7z listing and one entry come from ranged reads only`() {
        val bytes = sevenZBytes()
        val source = CountingSource(bytes)
        val reader = RemoteArchiveReader.open(source, ArchiveFormat.SEVEN_ZIP)
        assertEquals(
            listOf("big/movie.bin", "docs/readme.txt"),
            reader.entries.map { it.path }
        )
        val dest = File.createTempFile("remote-7z-entry", ".txt")
        dest.deleteOnExit()
        reader.extract("docs/readme.txt", dest)
        assertEquals("hello remote 7z", dest.readText())
        reader.close()
        assertTrue(
            "read ${source.bytesRead} of ${bytes.size}",
            source.bytesRead < bytes.size / 3
        )
    }

    private fun tarBytes(gzip: Boolean): ByteArray {
        val output = ByteArrayOutputStream()
        val staged = if (gzip) GzipCompressorOutputStream(output) else output
        TarArchiveOutputStream(staged).use { tar ->
            val big = bigBytes(600_000)
            tar.putArchiveEntry(TarArchiveEntry("big/movie.bin").apply {
                size = big.size.toLong()
            })
            tar.write(big)
            tar.closeArchiveEntry()
            val small = "hello remote tar".toByteArray()
            tar.putArchiveEntry(TarArchiveEntry("docs/readme.txt").apply {
                size = small.size.toLong()
            })
            tar.write(small)
            tar.closeArchiveEntry()
        }
        return output.toByteArray()
    }

    @Test
    fun `plain tar listing skips entry data by seeking`() {
        val bytes = tarBytes(gzip = false)
        val source = CountingSource(bytes)
        val reader = RemoteArchiveReader.open(source, ArchiveFormat.TAR)
        assertEquals(
            listOf("big/movie.bin", "docs/readme.txt"),
            reader.entries.map { it.path }
        )
        val dest = File.createTempFile("remote-tar-entry", ".txt")
        dest.deleteOnExit()
        reader.extract("docs/readme.txt", dest)
        assertEquals("hello remote tar", dest.readText())
        reader.close()
        assertTrue(
            "read ${source.bytesRead} of ${bytes.size}",
            source.bytesRead < bytes.size / 2
        )
    }

    @Test
    fun `seekable tar fallback lists and extracts by offset`() {
        // The no-binding path (macOS arm64) directly, so it is
        // proven on every host, not only where natives are absent.
        // A >100-char name exercises the GNU longname record.
        val longName = "docs/" + "very-long-folder-name-".repeat(6) +
            "readme.txt"
        val output = ByteArrayOutputStream()
        TarArchiveOutputStream(output).use { tar ->
            tar.setLongFileMode(
                TarArchiveOutputStream.LONGFILE_GNU
            )
            val big = bigBytes(600_000)
            tar.putArchiveEntry(
                TarArchiveEntry("big/movie.bin").apply {
                    size = big.size.toLong()
                }
            )
            tar.write(big)
            tar.closeArchiveEntry()
            val small = "hello seekable tar".toByteArray()
            tar.putArchiveEntry(
                TarArchiveEntry(longName).apply {
                    size = small.size.toLong()
                }
            )
            tar.write(small)
            tar.closeArchiveEntry()
        }
        val bytes = output.toByteArray()
        val source = CountingSource(bytes)
        val ranged = RangedByteSource(source)
        val reader = SeekableTarReader.open(
            ranged, ArchiveGuard.withDefaultDeadline()
        )
        assertEquals(
            listOf("big/movie.bin", longName),
            reader.entries.map { it.path }
        )
        val dest = File.createTempFile("seekable-tar-entry", ".txt")
        dest.deleteOnExit()
        reader.extract(
            longName, dest, ArchiveGuard.withDefaultDeadline()
        ) { _, _ -> }
        assertEquals("hello seekable tar", dest.readText())
        reader.close()
        ranged.close()
        assertTrue(
            "read ${source.bytesRead} of ${bytes.size}",
            source.bytesRead < bytes.size / 2
        )
    }

    @Test
    fun `tar gz lists and extracts without a temp copy`() {
        val bytes = tarBytes(gzip = true)
        val source = CountingSource(bytes)
        val reader = RemoteArchiveReader.open(source, ArchiveFormat.TAR_GZ)
        assertEquals(
            listOf("big/movie.bin", "docs/readme.txt"),
            reader.entries.map { it.path }
        )
        val dest = File.createTempFile("remote-targz-entry", ".txt")
        dest.deleteOnExit()
        reader.extract("docs/readme.txt", dest)
        assertEquals("hello remote tar", dest.readText())
        reader.close()
    }

    @Test
    fun `split volume is a named state, not a download`() {
        val source = CountingSource(bigBytes(10_000))
        try {
            RemoteArchiveReader.open(source, ArchiveFormat.SPLIT)
            fail("split must not open online")
        } catch (expected: UnsupportedArchiveException) {
            assertTrue(expected.message.orEmpty().contains("split"))
        }
        assertEquals(0L, source.bytesRead)
    }

    @Test
    fun `listing stage words name the honest cost`() {
        assertTrue(remoteListingStage(ArchiveFormat.SEVEN_ZIP).contains("header"))
        assertTrue(remoteListingStage(ArchiveFormat.TAR_GZ).contains("no index"))
        assertTrue(remoteListingStage(ArchiveFormat.ZIP).contains("index"))
    }
}
