package com.drdisagree.teledrive.desktop.documents.books

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class EpubParserTest {

    private fun buildEpub(): File {
        val dir = Files.createTempDirectory("epub-test").toFile()
        val file = File(dir, "book.epub")
        ZipOutputStream(file.outputStream()).use { zip ->
            fun entry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            entry(
                "META-INF/container.xml",
                """<?xml version="1.0"?>
                <container><rootfiles>
                <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                </rootfiles></container>"""
            )
            entry(
                "OEBPS/content.opf",
                """<?xml version="1.0"?>
                <package><metadata>
                <dc:title>My Test Book</dc:title><dc:creator>Jane Writer</dc:creator>
                </metadata><manifest>
                <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                <item id="c1" href="ch1.xhtml" media-type="application/xhtml+xml"/>
                <item id="c2" href="ch2.xhtml" media-type="application/xhtml+xml"/>
                </manifest><spine><itemref idref="c1"/><itemref idref="c2"/></spine></package>"""
            )
            entry(
                "OEBPS/toc.ncx",
                """<?xml version="1.0"?><ncx><navMap>
                <navPoint id="n1"><navLabel><text>Beginning</text></navLabel><content src="ch1.xhtml"/></navPoint>
                <navPoint id="n2"><navLabel><text>The End</text></navLabel><content src="ch2.xhtml"/></navPoint>
                </navMap></ncx>"""
            )
            entry(
                "OEBPS/ch1.xhtml",
                "<html><body><h1>Start</h1><p>Hello world.</p></body></html>"
            )
            entry(
                "OEBPS/ch2.xhtml",
                "<html><body><p>Final chapter text.</p></body></html>"
            )
        }
        return file
    }

    @Test
    fun parsesTitleAuthorChaptersAndBlocks() {
        val book = EpubParser.parse(buildEpub())
        assertNotNull(book)
        assertEquals("My Test Book", book!!.title)
        assertEquals("Jane Writer", book.author)
        assertEquals(2, book.chapters.size)
        assertEquals("Beginning", book.chapters[0].title)
        assertEquals("The End", book.chapters[1].title)
        assertEquals(BookBlock.Heading(1, "Start"), book.chapters[0].blocks[0])
        assertEquals(BookBlock.Paragraph("Hello world."), book.chapters[0].blocks[1])
        assertEquals(
            listOf(BookBlock.Paragraph("Final chapter text.")),
            book.chapters[1].blocks
        )
    }

    @Test
    fun nonEpubReturnsNull() {
        val dir = Files.createTempDirectory("epub-bad").toFile()
        val file = File(dir, "not.epub")
        file.writeText("this is not a zip")
        assertNull(EpubParser.parse(file))
        assertNull(EpubParser.parse(File(dir, "missing.epub")))
    }
}
