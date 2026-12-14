package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfCharCell
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfReadingOrientation
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfTextPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Canonical page-fraction text model (2.1.5): two lines of 11 chars,
 * each glyph a 0.01x0.01 fraction box, lines at y 0 and y 0.02.
 */
class PdfTextPageTest {

    private fun page(): PdfTextPage {
        val lines = listOf("Hello world", "hello again")
        val cells = mutableListOf<PdfCharCell>()
        lines.forEachIndexed { line, lineText ->
            lineText.forEachIndexed { col, ch ->
                cells += PdfCharCell(
                    char = ch,
                    left = col * 0.01f,
                    top = line * 0.02f,
                    right = col * 0.01f + 0.01f,
                    bottom = line * 0.02f + 0.01f
                )
            }
        }
        return PdfTextPage.build(pageIndex = 0, rawCells = cells)
    }

    @Test
    fun findAllIsCaseInsensitiveByDefault() {
        assertEquals(listOf(0..4, 11..15), page().findAll("hello"))
    }

    @Test
    fun findAllRespectsCaseWhenAsked() {
        assertEquals(listOf(11..15), page().findAll("hello", ignoreCase = false))
    }

    @Test
    fun findAllFindsOverlappingMatches() {
        val cells = "aaaa".mapIndexed { i, ch ->
            PdfCharCell(ch, i * 0.01f, 0f, i * 0.01f + 0.01f, 0.01f)
        }
        val page = PdfTextPage.build(0, cells)
        assertEquals(listOf(0..1, 1..2, 2..3), page.findAll("aa"))
    }

    @Test
    fun findAllEmptyQueryFindsNothing() {
        assertEquals(emptyList<IntRange>(), page().findAll(""))
        assertEquals(emptyList<IntRange>(), page().findAll("not present"))
    }

    @Test
    fun rectsForMergesConsecutiveCharsOnOneLine() {
        val rects = page().rectsFor(0..4) // "Hello"
        assertEquals(1, rects.size)
        assertEquals(0f, rects[0].left, 0.0001f)
        assertEquals(0.05f, rects[0].right, 0.0001f)
        assertEquals(0.01f, rects[0].bottom, 0.0001f)
    }

    @Test
    fun rectsForSplitsAcrossLines() {
        val rects = page().rectsFor(0..21)
        assertEquals(2, rects.size)
        assertEquals(0.11f, rects[0].right, 0.0001f)
        assertEquals(0.02f, rects[1].top, 0.0001f)
        assertEquals(0.03f, rects[1].bottom, 0.0001f)
    }

    @Test
    fun charsInRectSelectsTheLineInside() {
        val range = page().charsInRect(PdfRectF(-0.05f, -0.05f, 0.2f, 0.015f))
        assertEquals(0..10, range)
    }

    @Test
    fun charsInRectEmptyRegionIsNull() {
        assertNull(page().charsInRect(PdfRectF(0.5f, 0.5f, 0.6f, 0.6f)))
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
        assertEquals(
            "line one line two\n\nsecond para continues here",
            PdfTextPage.reflow(raw)
        )
    }

    @Test
    fun reflowCollapsesRepeatedBlankLines() {
        assertEquals("a\n\nb", PdfTextPage.reflow("a\n\n\n\nb"))
        assertEquals("", PdfTextPage.reflow(""))
        assertEquals("one line", PdfTextPage.reflow("one line"))
    }

    @Test
    fun nearestCellGluesToNearestGlyph() {
        val page = page()
        assertEquals(0, page.nearestCell(0.005f, 0.005f))
        assertEquals(10, page.nearestCell(0.5f, 0.005f)) // past line end
        assertEquals(11, page.nearestCell(0.005f, 0.025f))
        assertEquals(21, page.nearestCell(0.5f, 0.5f)) // below all
    }

    @Test
    fun flowRangeIsTextFlowEitherDirection() {
        val page = page()
        assertEquals(2..14, page.flowRange(2, 14))
        assertEquals(2..14, page.flowRange(14, 2))
        assertEquals("llo world\nhell", page.textFor(page.flowRange(2, 14)!!))
    }

    @Test
    fun wordRangeAndWordFlow() {
        val page = page()
        assertEquals(0..4, page.wordRangeAt(2))
        assertEquals(6..10, page.wordRangeAt(8))
        assertEquals(5..5, page.wordRangeAt(5)) // space selects itself
        assertEquals(0..10, page.wordFlowRange(0..4, 7))
        assertEquals(0..15, page.wordFlowRange(0..4, 12))
        assertEquals(0..10, page.wordFlowRange(6..10, 1))
    }

    @Test
    fun hitCellRejectsFarMarginClicks() {
        val page = page()
        assertEquals(0, page.hitCell(0.005f, 0.005f))
        // A click far below the text must not anchor a selection that
        // then selects everything above it on a small drag.
        assertNull(page.hitCell(0.005f, 0.5f))
        assertNull(page.hitCell(0.5f, 0.005f))
    }

    @Test
    fun rotatedQuarterTurnSelectsByColumn() {
        // Rotated 90 CW: line 0 ("abc") is the right column, line 1
        // ("def") the left; glyphs run down each column.
        val cells = mutableListOf<PdfCharCell>()
        for (row in 0..2) {
            cells += PdfCharCell(
                'a' + row, 0.20f, row * 0.01f, 0.21f, row * 0.01f + 0.01f
            )
            cells += PdfCharCell(
                'd' + row, 0.02f, row * 0.01f, 0.03f, row * 0.01f + 0.01f
            )
        }
        val rotated = PdfTextPage.build(
            0, cells, PdfReadingOrientation.ROTATED_CW
        )
        assertEquals("abcdef", rotated.text)
        assertEquals(1, rotated.nearestCell(0.205f, 0.015f))
        assertEquals(4, rotated.nearestCell(0.025f, 0.015f))
        assertEquals("abc\ndef", rotated.textFor(0..5))
    }
}
