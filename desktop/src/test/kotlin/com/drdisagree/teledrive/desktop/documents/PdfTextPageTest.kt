package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfChar
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfTextPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PdfTextPageTest {

    /** Two lines of 11 chars each; each char is a 10x10 box, lines at y 0 and y 20. */
    private fun page(text: String = "Hello worldhello again"): PdfTextPage {
        val lines = listOf("Hello world", "hello again")
        val chars = mutableListOf<PdfChar>()
        var index = 0
        lines.forEachIndexed { line, lineText ->
            lineText.forEachIndexed { col, ch ->
                chars += PdfChar(
                    index = index++,
                    ch = ch,
                    bounds = PdfRectF(
                        left = col * 10f,
                        top = line * 20f,
                        right = col * 10f + 10f,
                        bottom = line * 20f + 10f
                    ),
                    line = line
                )
            }
        }
        return PdfTextPage(pageIndex = 0, text = text, chars = chars)
    }

    @Test
    fun findAllIsCaseInsensitiveByDefault() {
        val hits = page().findAll("hello")
        assertEquals(listOf(0..4, 11..15), hits)
    }

    @Test
    fun findAllRespectsCaseWhenAsked() {
        val hits = page().findAll("hello", ignoreCase = false)
        assertEquals(listOf(11..15), hits)
    }

    @Test
    fun findAllFindsOverlappingMatches() {
        val chars = "aaaa".mapIndexed { i, ch ->
            PdfChar(i, ch, PdfRectF(i * 10f, 0f, i * 10f + 10f, 10f), line = 0)
        }
        val hits = PdfTextPage(0, "aaaa", chars).findAll("aa")
        assertEquals(listOf(0..1, 1..2, 2..3), hits)
    }

    @Test
    fun findAllEmptyQueryFindsNothing() {
        assertEquals(emptyList<IntRange>(), page().findAll(""))
        assertEquals(emptyList<IntRange>(), page().findAll("not present"))
    }

    @Test
    fun rectsForMergesConsecutiveCharsOnOneLine() {
        val rects = page().rectsFor(0..4) // "Hello"
        assertEquals(listOf(PdfRectF(0f, 0f, 50f, 10f)), rects)
    }

    @Test
    fun rectsForSplitsAcrossLines() {
        val rects = page().rectsFor(0..21)
        assertEquals(
            listOf(
                PdfRectF(0f, 0f, 110f, 10f),
                PdfRectF(0f, 20f, 110f, 30f)
            ),
            rects
        )
    }

    @Test
    fun rectsForSplitsOnIndexGaps() {
        // A range built from two disjoint selections merges within each run.
        val first = page().rectsFor(0..2)
        val second = page().rectsFor(5..6)
        assertEquals(listOf(PdfRectF(0f, 0f, 30f, 10f)), first)
        assertEquals(listOf(PdfRectF(50f, 0f, 70f, 10f)), second)
    }

    @Test
    fun charsInRectSelectsTheLineInside() {
        val range = page().charsInRect(PdfRectF(-5f, -5f, 200f, 15f))
        assertEquals(0..10, range)
    }

    @Test
    fun charsInRectEmptyRegionIsNull() {
        assertNull(page().charsInRect(PdfRectF(500f, 500f, 600f, 600f)))
    }

    @Test
    fun textForJoinsLinesWithNewline() {
        assertEquals("Hello world\nhello again", page().textFor(0..21))
        assertEquals("Hello", page().textFor(0..4))
        assertEquals("world", page().textFor(6..10))
    }

    @Test
    fun reflowJoinsWrappedLinesAndKeepsParagraphs() {
        val raw = "line one\nline two\n\nsecond para\ncontinues here"
        assertEquals("line one line two\n\nsecond para continues here", PdfTextPage.reflow(raw))
    }

    @Test
    fun reflowCollapsesRepeatedBlankLines() {
        assertEquals("a\n\nb", PdfTextPage.reflow("a\n\n\n\nb"))
        assertEquals("", PdfTextPage.reflow(""))
        assertEquals("one line", PdfTextPage.reflow("one line"))
    }
}
