package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class ArchiveSortTest {

    private fun entry(path: String, size: Long, modified: Long?) = ArchiveEntryInfo(
        path = path,
        sizeBytes = size,
        compressedBytes = size,
        isDirectory = false,
        modifiedAtMillis = modified,
        encrypted = false
    )

    private val entries = listOf(
        entry("b/movie.mkv", 300, 30),
        entry("a/notes.txt", 100, 10),
        entry("c/photo.jpg", 200, null)
    )

    @Test
    fun `name sort is case-insensitive path order, reversible`() {
        assertEquals(
            listOf("a/notes.txt", "b/movie.mkv", "c/photo.jpg"),
            sortArchiveEntries(entries, ArchiveSort.NAME, true).map { it.path }
        )
        assertEquals(
            listOf("c/photo.jpg", "b/movie.mkv", "a/notes.txt"),
            sortArchiveEntries(entries, ArchiveSort.NAME, false).map { it.path }
        )
    }

    @Test
    fun `size and date sorts order by value with name tie-break`() {
        assertEquals(
            listOf(100L, 200L, 300L),
            sortArchiveEntries(entries, ArchiveSort.SIZE, true).map { it.sizeBytes }
        )
        // Unknown dates sort first ascending, never crash.
        assertEquals(
            listOf("c/photo.jpg", "a/notes.txt", "b/movie.mkv"),
            sortArchiveEntries(entries, ArchiveSort.DATE, true).map { it.path }
        )
    }

    @Test
    fun `type sort groups by extension`() {
        assertEquals(
            listOf("c/photo.jpg", "b/movie.mkv", "a/notes.txt"),
            sortArchiveEntries(entries, ArchiveSort.TYPE, true).map { it.path }
        )
    }

    @Test
    fun `name sort is natural for numbered pages`() {
        val pages = listOf("10.png", "2.png", "1.png", "11.png")
            .map { entry(it, 1, null) }
        assertEquals(
            listOf("1.png", "2.png", "10.png", "11.png"),
            sortArchiveEntries(pages, ArchiveSort.NAME, true).map { it.path }
        )
    }
}
