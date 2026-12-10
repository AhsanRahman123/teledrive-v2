package com.drdisagree.teledrive.desktop.archive

import com.drdisagree.teledrive.core.media.MediaByteSource
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteZipReaderTest {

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

    private fun zipBytes(): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            // A large stored entry the listing must not need to fetch.
            val big = ByteArray(300_000) { (it * 31 % 251).toByte() }
            val stored = ZipEntry("big/movie.bin").apply {
                method = ZipEntry.STORED
                size = big.size.toLong()
                compressedSize = big.size.toLong()
                crc = CRC32().apply { update(big) }.value
            }
            zip.putNextEntry(stored)
            zip.write(big)
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("docs/readme.txt"))
            zip.write("hello remote zip".toByteArray())
            zip.closeEntry()
        }
        return output.toByteArray()
    }

    @Test
    fun `listing and one entry come from ranged reads only`() = runBlocking {
        val bytes = zipBytes()
        val source = CountingSource(bytes)
        val reader = RemoteZipReader(source)
        val entries = reader.list()
        assertEquals(
            listOf("big/movie.bin", "docs/readme.txt"),
            entries.map { it.path }
        )
        assertEquals(300_000L, entries[0].sizeBytes)
        assertEquals(300_000L, entries[0].compressedBytes)

        val dest = File.createTempFile("remote-entry", ".txt")
        dest.deleteOnExit()
        reader.extract("docs/readme.txt", dest)
        assertEquals("hello remote zip", dest.readText())
        // Tail + central directory + the small entry: far less than
        // the whole 300 KB archive.
        assertTrue(
            "read ${source.bytesRead} of ${bytes.size}",
            source.bytesRead < bytes.size / 3
        )
    }
}
