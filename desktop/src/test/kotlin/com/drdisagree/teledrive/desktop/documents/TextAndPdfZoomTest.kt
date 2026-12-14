package com.drdisagree.teledrive.desktop.documents

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfCharCell
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfTextPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.1 field test: TXT lines overlapped; PDF 725% shrank the page. */
class TextAndPdfZoomTest {

    @Test
    fun `txt line height scales with the font`() {
        val base = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
        val zoomed = scaledTextStyle(base, 2.5f)
        assertEquals(30f, zoomed.fontSize.value, 0.01f)
        // The bug: line height stayed 16sp under a 30sp font.
        // Declared 16sp scales to 40sp, but the 1.4x floor the
        // style guarantees is 30 * 1.4 = 42sp, so 42 wins.
        assertTrue(zoomed.lineHeight.value >= 40f)
        assertEquals(42f, zoomed.lineHeight.value, 0.01f)
        val small = scaledTextStyle(base, 0.6f)
        assertTrue(small.lineHeight.value >= small.fontSize.value * 1.4f)
    }

    @Test
    fun `txt zoom clamps and compounds`() {
        var scale = 1f
        repeat(20) { scale = zoomTextScale(scale, 1.1f) }
        assertEquals(TEXT_SCALE_MAX, scale, 0.001f)
        repeat(40) { scale = zoomTextScale(scale, 1f / 1.1f) }
        assertEquals(TEXT_SCALE_MIN, scale, 0.001f)
    }

    @Test
    fun `pdf percent and page size grow together`() {
        val dpiScale = 96f / 72f
        assertEquals(100, PdfGeometry.zoomPercent(dpiScale, dpiScale))
        val scale725 = PdfGeometry.scaleForPercent(725, dpiScale)
        assertEquals(725, PdfGeometry.zoomPercent(scale725, dpiScale))
        val (w100, h100) = PdfGeometry.displaySize(612f, 792f, dpiScale)
        val (w725, h725) = PdfGeometry.displaySize(612f, 792f, scale725)
        assertTrue(w725 > w100 * 7)
        assertTrue(h725 > h100 * 7)
        // And that size is exactly the tiled-render case, not a
        // single giant bitmap that fails to a blank placeholder.
        assertTrue(PdfGeometry.needsTiles(w725, h725))
        val tiles = PdfGeometry.tilesFor(w725, h725)
        assertEquals(w725, tiles.maxOf { it.x + it.w })
        assertEquals(h725, tiles.maxOf { it.y + it.h })
    }

    @Test
    fun `selection anchor ignores zero-size glyph boxes`() {
        // A space with a zero box at the origin used to win "nearest"
        // and pull the anchor to the first character; the canonical
        // model repairs it against its neighbour instead.
        val cells = listOf(
            PdfCharCell(' ', 0f, 0f, 0f, 0f),
            PdfCharCell('a', 0.10f, 0.10f, 0.11f, 0.12f),
            PdfCharCell('b', 0.112f, 0.10f, 0.122f, 0.12f),
            PdfCharCell('c', 0.10f, 0.14f, 0.11f, 0.16f)
        )
        val page = PdfTextPage.build(0, cells)
        assertEquals("abc", page.text)
        assertEquals(1, page.nearestCell(0.117f, 0.11f))
        assertEquals(2, page.nearestCell(0.105f, 0.15f))
        assertEquals(0..1, page.flowRange(0, page.nearestCell(0.117f, 0.11f)!!))
    }

    @Test
    fun `fraction rects stay glued at every zoom`() {
        // No per-zoom scaled copy exists any more: the same fraction
        // rect maps to each display size exactly.
        val page = PdfTextPage.build(
            0,
            listOf(PdfCharCell('a', 0.01f, 0.01f, 0.02f, 0.03f))
        )
        val band = page.rectsFor(0..0).single()
        val at100 = PdfViewerMath.fractionRectToPx(band, 816, 1056)
        val at200 = PdfViewerMath.fractionRectToPx(band, 1632, 2112)
        assertEquals(at100.left * 2f, at200.left, 0.01f)
        assertEquals(at100.bottom * 2f, at200.bottom, 0.01f)
    }
}
