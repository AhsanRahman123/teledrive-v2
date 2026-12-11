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
        // __MACOSX resource forks are not pages, even with an image name.
        assertEquals(listOf("page1.jpg", "page2.webp"), sorted)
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

    @Test
    fun nestedVariedExtensionsAndCasingArePages() {
        val sorted = ComicPages.sortedEntries(
            listOf(
                "Chapter 000/010.AVIF", "Chapter 000/002.jfif",
                "Chapter 000\\001.JPG", "Chapter 000/003.tiff",
                "Chapter 000/004.heic", "Chapter 000/005.jxl",
                "Chapter 000/006.png ", "Chapter 000/007.webp.",
                "Chapter 000/ComicInfo.xml", "__MACOSX/._001.jpg",
                "Chapter 000/.DS_Store"
            )
        )
        assertEquals(
            listOf(
                "Chapter 000\\001.JPG", "Chapter 000/002.jfif",
                "Chapter 000/003.tiff", "Chapter 000/004.heic",
                "Chapter 000/005.jxl", "Chapter 000/006.png ",
                "Chapter 000/007.webp.", "Chapter 000/010.AVIF"
            ),
            sorted
        )
    }

    @Test
    fun extensionlessPagesAreSniffCandidatesNotKnownNonImages() {
        assertTrue(ComicPages.isSniffCandidate("pages/001"))
        assertTrue(ComicPages.isSniffCandidate("pages/002.bin"))
        assertFalse(ComicPages.isSniffCandidate("ComicInfo.xml"))
        assertFalse(ComicPages.isSniffCandidate("notes.txt"))
        assertFalse(ComicPages.isSniffCandidate("__MACOSX/._001"))
        assertFalse(ComicPages.isSniffCandidate("pages/"))
    }

    @Test
    fun imageMagicIsRecognised() {
        assertTrue(ComicPages.hasImageMagic(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0)))
        assertTrue(ComicPages.hasImageMagic(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)))
        assertTrue(ComicPages.hasImageMagic("GIF89a".toByteArray()))
        assertTrue(ComicPages.hasImageMagic("RIFFxxxxWEBP".toByteArray()))
        assertTrue(ComicPages.hasImageMagic(byteArrayOf(0, 0, 0, 24) + "ftypavif".toByteArray()))
        assertFalse(ComicPages.hasImageMagic("<?xml version".toByteArray()))
        assertFalse(ComicPages.hasImageMagic(ByteArray(0)))
    }
}
