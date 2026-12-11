package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.1: Esc backs one level; next/previous walk entries, not archives. */
class ArchiveNavigationTest {

    @Test
    fun `escape backs exactly one level at a time`() {
        // Entry open inside a folder with a search: entry first.
        assertEquals(
            ArchiveEscapeAction.CLOSE_ENTRY,
            archiveEscapeAction(entryOpen = true, query = "x", currentFolder = "a/b")
        )
        // Back at the list: clear the search before leaving the folder.
        assertEquals(
            ArchiveEscapeAction.CLEAR_SEARCH,
            archiveEscapeAction(entryOpen = false, query = "x", currentFolder = "a/b")
        )
        // Then up one folder at a time.
        assertEquals(
            ArchiveEscapeAction.UP_FOLDER,
            archiveEscapeAction(entryOpen = false, query = "", currentFolder = "a/b")
        )
        // Only the archive root exits.
        assertEquals(
            ArchiveEscapeAction.EXIT_ARCHIVE,
            archiveEscapeAction(entryOpen = false, query = "", currentFolder = "")
        )
    }

    @Test
    fun `sibling stepping clamps at first and last`() {
        val siblings = listOf("a.png", "b.png", "c.png")
        assertEquals("b.png", archiveSiblingAt(siblings, 0, 1))
        assertEquals("a.png", archiveSiblingAt(siblings, 1, -1))
        assertNull(archiveSiblingAt(siblings, 0, -1))
        assertNull(archiveSiblingAt(siblings, 2, 1))
        assertNull(archiveSiblingAt(siblings, -1, 1))
        assertNull(archiveSiblingAt(emptyList<String>(), 0, 1))
    }

    @Test
    fun `only sane image entries thumbnail`() {
        fun entry(path: String, size: Long = 1000, encrypted: Boolean = false) =
            ArchiveEntryInfo(path, size, size, false, null, encrypted)
        assertTrue(isArchiveImageEntry(entry("photos/a.JPG")))
        assertTrue(isArchiveImageEntry(entry("a.webp")))
        assertFalse(isArchiveImageEntry(entry("a.txt")))
        assertFalse(isArchiveImageEntry(entry("a.png", encrypted = true)))
        assertFalse(isArchiveImageEntry(entry("a.png", size = 100_000_000)))
        assertFalse(isArchiveImageEntry(entry("a.png", size = 0)))
    }
}
