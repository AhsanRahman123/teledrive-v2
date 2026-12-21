package com.drdisagree.teledrive.core.files

import org.junit.Assert.assertEquals
import org.junit.Test

/** 2.1.9: the type word on every placeholder icon. */
class FileTypeLabelTest {

    @Test
    fun `extension uppercase for the asked types`() {
        assertEquals("HTML", fileTypeLabel("page.html", "text/html"))
        assertEquals("PDF", fileTypeLabel("book.pdf", "application/pdf"))
        assertEquals("TXT", fileTypeLabel("notes.txt", "text/plain"))
        assertEquals(
            "DOCX",
            fileTypeLabel(
                "letter.docx",
                "application/vnd.openxmlformats-officedocument" +
                    ".wordprocessingml.document"
            )
        )
        assertEquals("DOC", fileTypeLabel("old.doc", "application/msword"))
    }

    @Test
    fun `uppercase name and path names`() {
        assertEquals("PDF", fileTypeLabel("BOOK.PDF", ""))
        assertEquals("HTML", fileTypeLabel("folder/page.html", ""))
        assertEquals("7Z", fileTypeLabel("a.7z", ""))
    }

    @Test
    fun `extensionless falls back to mime`() {
        assertEquals("PDF", fileTypeLabel("book", "application/pdf"))
        assertEquals("HTML", fileTypeLabel("page", "text/html"))
        assertEquals("TXT", fileTypeLabel("notes", "text/plain"))
        assertEquals(
            "APK",
            fileTypeLabel(
                "app", "application/vnd.android.package-archive"
            )
        )
        assertEquals(
            "DOCX",
            fileTypeLabel(
                "letter",
                "application/vnd.openxmlformats-officedocument" +
                    ".wordprocessingml.document"
            )
        )
    }

    @Test
    fun `dotfile and no extension no mime is FILE`() {
        assertEquals("FILE", fileTypeLabel(".hidden", ""))
        assertEquals("FILE", fileTypeLabel("README", ""))
        assertEquals(
            "FILE", fileTypeLabel("README", MimeTypes.GENERIC)
        )
        assertEquals("FILE", fileTypeLabel("name.", ""))
    }

    @Test
    fun `long extension capped at eight`() {
        assertEquals(
            "VERYLONG",
            fileTypeLabel("file.verylongextension", "")
        )
    }
}
