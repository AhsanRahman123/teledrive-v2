package com.drdisagree.teledrive.desktop.archive

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.desktop.documents.books.ComicPages
import com.drdisagree.teledrive.desktop.ui.archiveFetchPercent
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.2 PDF/archive slice: CBZ pages, honest fetched numbers, ranged cache. */
class PdfDocsFix212Test {

    private fun writeZip(file: File, entries: Map<String, ByteArray>) {
        ZipOutputStream(file.outputStream().buffered()).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()) +
        ByteArray(64)
    private val png = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    ) + ByteArray(64)

    @Test
    fun syntheticCbzNestedPagesListAndExtract() {
        val dir = Files.createTempDirectory("cbz212").toFile()
        try {
            val cbz = File(dir, "Chapter 000.cbz")
            writeZip(
                cbz,
                linkedMapOf(
                    "Chapter 000/ComicInfo.xml" to "<x/>".toByteArray(),
                    "Chapter 000/010.AVIF" to jpeg,
                    "Chapter 000/002.jfif" to jpeg,
                    "Chapter 000/001.JPG" to jpeg,
                    "Chapter 000/003" to png,
                    "__MACOSX/._001.jpg" to ByteArray(32)
                )
            )
            ArchiveEngine.open(cbz, null).use { reader ->
                val names = reader.entries.filter { !it.isDirectory }.map { it.path }
                val pages = ComicPages.sortedEntries(names)
                assertEquals(
                    listOf(
                        "Chapter 000/001.JPG",
                        "Chapter 000/002.jfif",
                        "Chapter 000/010.AVIF"
                    ),
                    pages
                )
                // The extensionless page is a sniff candidate and its
                // bytes really are an image.
                val candidates = names.filter { ComicPages.isSniffCandidate(it) }
                assertEquals(listOf("Chapter 000/003"), candidates)
                val out = File(dir, "page003")
                reader.extract("Chapter 000/003", out)
                assertTrue(ComicPages.hasImageMagic(out.readBytes().copyOf(16)))
                val first = File(dir, "page001")
                reader.extract(pages.first(), first)
                assertTrue(first.length() > 0)
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun mislabelledComicContainerOpensByContent() {
        val dir = Files.createTempDirectory("cbz212-mislabel").toFile()
        try {
            // A zip wearing a .cbr name (and the reverse happens in the
            // wild): the engine must fall back to the sniffed format.
            val cbr = File(dir, "Chapter 001.cbr")
            writeZip(cbr, mapOf("001.jpg" to jpeg, "002.jpg" to jpeg))
            ArchiveEngine.open(cbr, null).use { reader ->
                assertEquals(2, reader.entries.count { !it.isDirectory })
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun fetchedPercentNeverExceedsTheArchive() {
        assertEquals(50, archiveFetchPercent(50, 100))
        assertEquals(100, archiveFetchPercent(100, 100))
        // The banned line: "12.0 MB fetched of 4.3 MB · 100%".
        assertNull(archiveFetchPercent(12_000_000, 4_300_000))
        assertNull(archiveFetchPercent(10, 0))
    }

    @Test
    fun rangedCachePingPongDoesNotRefetch() {
        val bytes = ByteArray(1024 * 1024) { (it % 251).toByte() }
        var wireBytes = 0L
        val source = object : MediaByteSource {
            override suspend fun size(): Long = bytes.size.toLong()
            override suspend fun read(position: Long, count: Int): ByteArray {
                val end = minOf(position + count, bytes.size.toLong()).toInt()
                if (position >= end) return ByteArray(0)
                val chunk = bytes.copyOfRange(position.toInt(), end)
                wireBytes += chunk.size
                return chunk
            }
            override fun close() = Unit
        }
        var reported = 0L
        RangedByteSource(source) { reported = it }.use { ranged ->
            val scratch = ByteArray(64)
            // Engines ping-pong between header (start) and index (tail).
            repeat(20) {
                assertEquals(64, ranged.readAt(0, scratch, 0, 64))
                assertEquals(
                    64,
                    ranged.readAt(bytes.size - 64L, scratch, 0, 64)
                )
                assertEquals(64, ranged.readAt(500_000, scratch, 0, 64))
            }
            assertTrue(
                "fetched $wireBytes must stay within the file",
                wireBytes <= bytes.size
            )
            assertEquals(wireBytes, reported)
            assertEquals(wireBytes, ranged.bytesFetched)
        }
    }

    @Test
    fun sniffBytesRecognisesContainers() {
        assertEquals(
            ArchiveFormat.ZIP,
            ArchiveFormats.sniffBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0, 0))
        )
        assertEquals(
            ArchiveFormat.RAR,
            ArchiveFormats.sniffBytes(
                byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01, 0)
            )
        )
        assertNull(ArchiveFormats.sniffBytes("hello world".toByteArray()))
    }
}
