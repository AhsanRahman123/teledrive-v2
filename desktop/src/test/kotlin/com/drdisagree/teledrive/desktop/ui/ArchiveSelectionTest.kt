package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** Ctrl/Shift/drag selection inside an archive (#11): folders expand. */
class ArchiveSelectionTest {

    private fun entry(path: String) = ArchiveEntryInfo(
        path = path,
        sizeBytes = 10,
        compressedBytes = 5,
        isDirectory = false,
        modifiedAtMillis = null,
        encrypted = false
    )

    private val entries = listOf(
        entry("docs/a.txt"),
        entry("docs/deep/b.txt"),
        entry("photo.jpg"),
        entry("movie.mkv")
    )

    private val rows = listOf(
        ArchiveRow.Folder("docs", "docs"),
        ArchiveRow.Entry(entries[2]),
        ArchiveRow.Entry(entries[3])
    )

    @Test
    fun `folder row stands for every entry under it`() {
        assertEquals(
            listOf("docs/a.txt", "docs/deep/b.txt"),
            archiveRowPaths(rows[0], entries)
        )
    }

    @Test
    fun `range over folder and file selects the expanded set`() {
        assertEquals(
            setOf("docs/a.txt", "docs/deep/b.txt", "photo.jpg"),
            archiveRangePaths(rows, 0..1, entries)
        )
    }

    @Test
    fun `empty range selects nothing`() {
        assertEquals(emptySet<String>(), archiveRangePaths(rows, 0..-1, entries))
    }
}
