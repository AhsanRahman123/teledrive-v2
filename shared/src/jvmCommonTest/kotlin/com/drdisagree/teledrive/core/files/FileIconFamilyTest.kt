package com.drdisagree.teledrive.core.files

import com.drdisagree.teledrive.domain.model.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.10 icon slice: every file type its own distinct icon
 * family + label everywhere; generic only for truly unknown.
 * Long labels fit small tiles whole, never clipped.
 */
class FileIconFamilyTest {

    private fun family(name: String, mime: String = ""): FileIconFamily =
        fileIconFamily(name, mime, FileCategory.OTHER)

    @Test
    fun `each extension family maps to its own icon`() {
        assertEquals(FileIconFamily.VIDEO, family("movie.mkv"))
        assertEquals(FileIconFamily.VIDEO, family("clip.MP4"))
        assertEquals(FileIconFamily.AUDIO, family("song.flac"))
        assertEquals(FileIconFamily.AUDIO, family("voice.opus"))
        assertEquals(FileIconFamily.IMAGE, family("photo.heic"))
        assertEquals(FileIconFamily.PDF, family("book.pdf"))
        assertEquals(FileIconFamily.ARCHIVE, family("pack.7z"))
        assertEquals(FileIconFamily.ARCHIVE, family("disk.iso"))
        assertEquals(FileIconFamily.HTML, family("page.html"))
        assertEquals(FileIconFamily.TEXT, family("notes.txt"))
        assertEquals(FileIconFamily.TEXT, family("readme.md"))
        assertEquals(FileIconFamily.DOCUMENT, family("letter.docx"))
        assertEquals(FileIconFamily.SPREADSHEET, family("budget.xlsx"))
        assertEquals(FileIconFamily.SPREADSHEET, family("data.csv"))
        assertEquals(FileIconFamily.PRESENTATION, family("slides.pptx"))
        assertEquals(FileIconFamily.CODE, family("Main.kt"))
        assertEquals(FileIconFamily.CODE, family("config.json"))
        assertEquals(FileIconFamily.SUBTITLE, family("movie.srt"))
        assertEquals(FileIconFamily.SUBTITLE, family("song.lrc"))
        assertEquals(FileIconFamily.FONT, family("font.ttf"))
        assertEquals(FileIconFamily.APK, family("app.apk"))
        assertEquals(FileIconFamily.APK, family("app.xapk"))
        assertEquals(FileIconFamily.PROGRAM, family("setup.exe"))
        assertEquals(FileIconFamily.PROGRAM, family("tool.msi"))
    }

    @Test
    fun `unknown only for truly unknown types`() {
        assertEquals(FileIconFamily.UNKNOWN, family("blob.zzqq"))
        assertEquals(FileIconFamily.UNKNOWN, family("README"))
        assertEquals(FileIconFamily.UNKNOWN, family(".hidden"))
    }

    @Test
    fun `mime and category fallbacks for extensionless files`() {
        assertEquals(
            FileIconFamily.PDF, family("book", "application/pdf")
        )
        assertEquals(
            FileIconFamily.HTML, family("page", "text/html")
        )
        assertEquals(
            FileIconFamily.VIDEO,
            fileIconFamily("clip", "", FileCategory.VIDEO)
        )
        assertEquals(
            FileIconFamily.DOCUMENT,
            fileIconFamily("letter", "", FileCategory.DOCUMENT)
        )
        assertEquals(
            FileIconFamily.SPREADSHEET,
            family(
                "sheet",
                "application/vnd.openxmlformats-officedocument" +
                    ".spreadsheetml.sheet"
            )
        )
    }

    @Test
    fun `long labels fit small tiles whole`() {
        for (tile in listOf(28f, 36f, 44f, 56f, 96f)) {
            for (label in listOf("HTML", "DOCX", "XAPK", "TORRENT", "ABCDEFGH")) {
                val font = fileTypeLabelFontSizeSp(label, tile)
                val width = fileTypeLabelWidthDp(label, font)
                assertTrue(
                    "$label at ${tile}dp: width $width font $font",
                    width <= tile
                )
            }
        }
    }

    @Test
    fun `short labels keep the readable base size`() {
        assertEquals(11f, fileTypeLabelFontSizeSp("PDF", 96f), 0.01f)
        assertTrue(fileTypeLabelFontSizeSp("7Z", 44f) >= 7f)
    }

    @Test
    fun `ts is TypeScript code and books are documents`() {
        assertEquals(FileIconFamily.CODE, family("app.ts"))
        assertEquals(FileIconFamily.VIDEO, family("stream.m2ts"))
        assertEquals(FileIconFamily.DOCUMENT, family("book.epub"))
        assertEquals(FileIconFamily.DOCUMENT, family("comic.cbz"))
        assertEquals(FileIconFamily.DOCUMENT, family("comic.cbr"))
    }
}
