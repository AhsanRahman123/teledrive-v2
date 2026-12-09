package com.drdisagree.teledrive.desktop.documents.books

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookTextIndexTest {

    private val chapters = listOf(
        BookChapter(
            "One",
            listOf(
                BookBlock.Heading(1, "Start here"),
                BookBlock.Paragraph("The cat sat. The cat ran.")
            )
        ),
        BookChapter(
            "Two",
            listOf(BookBlock.Paragraph("A dog and a CAT appeared."))
        )
    )

    @Test
    fun hitsAcrossChaptersMapToBlocks() {
        val hits = BookTextIndex(chapters).findAll("cat")
        assertEquals(3, hits.size)
        assertEquals(0, hits[0].chapterIndex)
        assertEquals(1, hits[0].blockIndex)
        assertEquals(4, hits[0].range.first)
        assertEquals(1, hits[2].chapterIndex)
        assertEquals(0, hits[2].blockIndex)
    }

    @Test
    fun caseSensitiveSearch() {
        val hits = BookTextIndex(chapters).findAll("CAT", ignoreCase = false)
        assertEquals(1, hits.size)
        assertEquals(1, hits[0].chapterIndex)
    }

    @Test
    fun snippetHasBoundedContext() {
        val long = "x".repeat(100) + "needle" + "y".repeat(100)
        val index = BookTextIndex(listOf(BookChapter("C", listOf(BookBlock.Paragraph(long)))))
        val hit = index.findAll("needle").single()
        assertTrue(hit.snippet.contains("needle"))
        assertTrue(hit.snippet.length <= 40 + 6 + 40 + 2)
        assertEquals(100 until 106, hit.range)
    }

    @Test
    fun emptyQueryAndNoMatch() {
        val index = BookTextIndex(chapters)
        assertTrue(index.findAll("").isEmpty())
        assertTrue(index.findAll("zebra").isEmpty())
    }

    @Test
    fun chapterTextJoinsBlocksWithNewlines() {
        val index = BookTextIndex(chapters)
        assertEquals("Start here\nThe cat sat. The cat ran.", index.chapterText(0))
    }
}
