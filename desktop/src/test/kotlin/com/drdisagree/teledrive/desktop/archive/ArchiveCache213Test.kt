package com.drdisagree.teledrive.desktop.archive

import com.drdisagree.teledrive.core.media.MediaByteSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Archive remainders from the 2.1.2 verdicts: re-opening an archive
 * re-read its index over a long fetch, fetched counts ran past the
 * archive size on re-reads, and switching entries re-fetched bytes
 * already on disk.
 */
class ArchiveCache213Test {

    private class CountingSource(private val data: ByteArray) : MediaByteSource {
        var reads = 0
        var bytesRead = 0L
        var closed = false
        override suspend fun size(): Long = data.size.toLong()
        override suspend fun read(position: Long, count: Int): ByteArray {
            reads++
            val from = position.toInt().coerceIn(0, data.size)
            val to = (from + count).coerceAtMost(data.size)
            val chunk = data.copyOfRange(from, to)
            bytesRead += chunk.size
            return chunk
        }
        override fun close() {
            closed = true
        }
    }

    @Test
    fun cachedSourceFetchesEachRangeOnceAndCountsUniqueBytes() = runBlocking {
        val data = ByteArray(200_000) { (it % 251).toByte() }
        val inner = CountingSource(data)
        var reported = 0L
        val cached = CachedMediaByteSource(inner) { reported = it }

        val first = cached.read(150_000, 1_000)
        assertArrayEquals(data.copyOfRange(150_000, 151_000), first)
        val readsAfterFirst = inner.reads
        // Re-reading the same range (index ping-pong) costs no wire
        // and the fetched counter cannot run past the archive size.
        val again = cached.read(150_500, 500)
        assertArrayEquals(data.copyOfRange(150_500, 151_000), again)
        assertEquals(readsAfterFirst, inner.reads)
        assertEquals(inner.bytesRead, reported)
        assertTrue(reported <= data.size)
        cached.close()
        assertTrue(inner.closed)
    }

    @Test
    fun cachedSourceServesAcrossChunkBoundary() = runBlocking {
        val data = ByteArray(300_000) { (it % 253).toByte() }
        val inner = CountingSource(data)
        val cached = CachedMediaByteSource(inner)
        val start = CachedMediaByteSource.CHUNK_BYTES - 10
        val chunk = cached.read(start.toLong(), 20)
        assertArrayEquals(data.copyOfRange(start, start + 20), chunk)
        assertEquals(300_000L, cached.size())
    }

    @Test
    fun indexCacheKeepsMostRecentAndClosesEvicted() {
        val closed = mutableListOf<String>()
        val cache = ArchiveIndexCache<String>(capacity = 2) { closed += it }
        cache.put("a", "A")
        cache.put("b", "B")
        assertEquals("A", cache.take("a"))
        // Taken entries are owned by the caller again, not closed.
        assertTrue(closed.isEmpty())
        cache.put("a", "A")
        cache.put("c", "C")
        // Capacity 2: the eldest (b) is evicted and closed.
        assertEquals(listOf("B"), closed)
        assertNull(cache.take("b"))
        assertSame("C", cache.take("c"))
    }

    @Test
    fun indexCacheReplaceClosesPrevious() {
        val closed = mutableListOf<String>()
        val cache = ArchiveIndexCache<String>(capacity = 2) { closed += it }
        cache.put("a", "A1")
        cache.put("a", "A2")
        assertEquals(listOf("A1"), closed)
        assertEquals("A2", cache.take("a"))
    }

    @Test
    fun diskIndexCacheRoundTripsAndRejectsSizeMismatch() {
        val dir = Files.createTempDirectory("index-cache").toFile()
        try {
            val entries = listOf(
                ArchiveEntryInfo("folder/a b\tc.png", 123, 100, false, 456L, false),
                ArchiveEntryInfo("folder/", 0, 0, true, null, false),
                ArchiveEntryInfo("secret.zip", 9, 9, false, null, true)
            )
            ArchiveIndexDiskCache.write(dir, ArchiveFormat.ZIP, 4_300_000, entries)
            val read = ArchiveIndexDiskCache.read(dir, 4_300_000)
            assertEquals(ArchiveFormat.ZIP, read?.format)
            assertEquals(entries, read?.entries)
            // A different archive size is a miss, never a wrong listing.
            assertNull(ArchiveIndexDiskCache.read(dir, 9_999))
        } finally {
            dir.deleteRecursively()
        }
    }
}
