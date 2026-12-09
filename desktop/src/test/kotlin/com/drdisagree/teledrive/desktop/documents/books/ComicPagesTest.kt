package com.drdisagree.teledrive.desktop.documents.books

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComicPagesTest {

    @Test
    fun naturalSortOrdersNumbersNumerically() {
        val sorted = ComicPages.sortedEntries(
            listOf("page10.jpg", "page2.jpg", "page1.jpg", "page20.png", "page3.jpg")
        )
        assertEquals(
            listOf("page1.jpg", "page2.jpg", "page3.jpg", "page10.jpg", "page20.png"),
            sorted
        )
    }

    @Test
    fun onlyImageEntriesAreKept() {
        val sorted = ComicPages.sortedEntries(
            listOf("page1.jpg", "notes.txt", "ComicInfo.xml", "folder/", "page2.webp", "__MACOSX/page9.jpg")
        )
        // __MACOSX entries are still image entries by name; filtering is by extension only.
        assertEquals(listOf("__MACOSX/page9.jpg", "page1.jpg", "page2.webp"), sorted)
        assertTrue(ComicPages.isImageEntry("a/b.JPEG"))
        assertFalse(ComicPages.isImageEntry("a/b.txt"))
        assertFalse(ComicPages.isImageEntry("a/"))
    }

    @Test
    fun naturalSortKeyComparesDigitRunsNumerically() {
        assertTrue(
            ComicPages.naturalSortKey("p2") < ComicPages.naturalSortKey("p10")
        )
        assertEquals(
            ComicPages.naturalSortKey("Page01.jpg"),
            ComicPages.naturalSortKey("page1.jpg")
        )
    }
}
