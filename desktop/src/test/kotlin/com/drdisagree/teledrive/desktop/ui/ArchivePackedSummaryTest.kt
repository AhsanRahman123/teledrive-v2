package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArchivePackedSummaryTest {

    private fun entry(path: String, size: Long, packed: Long, directory: Boolean = false) =
        ArchiveEntryInfo(
            path = path,
            sizeBytes = size,
            compressedBytes = packed,
            isDirectory = directory,
            modifiedAtMillis = null,
            encrypted = false
        )

    @Test
    fun `packed summary sums entries and computes savings`() {
        val summary = archivePackedSummary(
            listOf(
                entry("a.txt", 1_000, 250),
                entry("b.txt", 3_000, 750),
                entry("folder/", 0, 0, directory = true)
            )
        )
        assertEquals(1_000L, summary?.packedBytes)
        assertEquals(4_000L, summary?.unpackedBytes)
        assertEquals(75, summary?.savedPercent)
    }

    @Test
    fun `no packed sizes reported means no summary`() {
        assertNull(archivePackedSummary(listOf(entry("a.tar-entry", 500, 0))))
    }

    @Test
    fun `packed larger than unpacked shows no savings`() {
        val summary = archivePackedSummary(listOf(entry("a.txt", 100, 140)))
        assertEquals(140L, summary?.packedBytes)
        assertNull(summary?.savedPercent)
    }
}
