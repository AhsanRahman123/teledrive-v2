package com.drdisagree.teledrive.desktop.documents.books

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class Fb2ParserTest {

    private val sample = """
        <?xml version="1.0" encoding="utf-8"?>
        <FictionBook>
        <description><title-info>
        <author><first-name>John</first-name><last-name>Author</last-name></author>
        <book-title>Sample Tales</book-title>
        </title-info></description>
        <body>
        <section>
        <title><p>First Story</p></title>
        <p>Once upon a time.</p>
        <subtitle>A small note</subtitle>
        <p>Second para with <emphasis>emphasis</emphasis> kept.</p>
        <empty-line/>
        <p>After the break.</p>
        </section>
        <section>
        <title><p>Second Story</p></title>
        <p>Another beginning.</p>
        </section>
        </body>
        </FictionBook>
    """.trimIndent()

    @Test
    fun parsesTitleAuthorAndSections() {
        val dir = Files.createTempDirectory("fb2-test").toFile()
        val file = File(dir, "book.fb2")
        file.writeText(sample)
        val book = Fb2Parser.parse(file)
        assertNotNull(book)
        assertEquals("Sample Tales", book!!.title)
        assertEquals("John Author", book.author)
        assertEquals(2, book.chapters.size)
        assertEquals("First Story", book.chapters[0].title)
        assertEquals(BookBlock.Paragraph("Once upon a time."), book.chapters[0].blocks[0])
        assertEquals(BookBlock.Heading(3, "A small note"), book.chapters[0].blocks[1])
        assertEquals(
            BookBlock.Paragraph("Second para with emphasis kept."),
            book.chapters[0].blocks[2]
        )
        assertEquals(BookBlock.Paragraph("After the break."), book.chapters[0].blocks[3])
        assertEquals("Second Story", book.chapters[1].title)
        assertEquals(
            listOf(BookBlock.Paragraph("Another beginning.")),
            book.chapters[1].blocks
        )
    }

    @Test
    fun garbageReturnsNull() {
        val dir = Files.createTempDirectory("fb2-bad").toFile()
        val file = File(dir, "bad.fb2")
        file.writeText("no sections here")
        assertNull(Fb2Parser.parse(file))
    }
}
