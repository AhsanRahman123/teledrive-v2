package com.drdisagree.teledrive.core.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Archive entries are routed to a viewer from their name alone, so
 * every common entry type must resolve to a routable mime.
 */
class MimeTypesArchiveEntryTest {

    @Test
    fun `media entries route to media viewers`() {
        assertTrue(MimeTypes.isVideo(MimeTypes.fromFileName("movie.MKV")))
        assertTrue(MimeTypes.isVideo(MimeTypes.fromFileName("clip.ts")))
        assertTrue(MimeTypes.isVideo(MimeTypes.fromFileName("clip.m4v")))
        assertTrue(MimeTypes.isAudio(MimeTypes.fromFileName("song.m4a")))
        assertTrue(MimeTypes.isAudio(MimeTypes.fromFileName("song.flac")))
        assertTrue(MimeTypes.isImage(MimeTypes.fromFileName("photo.webp")))
        assertTrue(MimeTypes.isImage(MimeTypes.fromFileName("photo.avif")))
    }

    @Test
    fun `document and text entries route to document viewers`() {
        assertTrue(MimeTypes.isPdf(MimeTypes.fromFileName("book.pdf")))
        assertTrue(MimeTypes.isText(MimeTypes.fromFileName("page.html")))
        assertTrue(MimeTypes.isText(MimeTypes.fromFileName("subs.srt")))
        assertTrue(MimeTypes.isText(MimeTypes.fromFileName("notes.log")))
        assertEquals(
            DocumentKind.EPUB,
            MimeTypes.documentKindOf(MimeTypes.fromFileName("book.epub"), "book.epub")
        )
        assertEquals(
            DocumentKind.CBR,
            MimeTypes.documentKindOf(MimeTypes.fromFileName("comic.cbr"), "comic.cbr")
        )
        assertEquals(
            DocumentKind.CB7,
            MimeTypes.documentKindOf(MimeTypes.fromFileName("comic.cb7"), "comic.cb7")
        )
    }

    @Test
    fun `nested archive entries route to the archive browser`() {
        for (name in listOf(
            "inner.zip", "inner.rar", "inner.7z", "inner.tar",
            "inner.tar.gz", "inner.tgz", "inner.tar.xz", "inner.tar.zst"
        )) {
            assertTrue(name, MimeTypes.isArchive(MimeTypes.fromFileName(name)))
        }
    }
}
