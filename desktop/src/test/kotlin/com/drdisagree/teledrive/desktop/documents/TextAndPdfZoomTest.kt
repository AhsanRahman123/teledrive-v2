package com.drdisagree.teledrive.desktop.documents

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfChar
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF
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
        // and pull the anchor to the first character.
        val chars = listOf(
            PdfChar(0, ' ', PdfRectF(0f, 0f, 0f, 0f), 0),
            PdfChar(1, 'a', PdfRectF(100f, 100f, 110f, 120f), 0),
            PdfChar(2, 'b', PdfRectF(112f, 100f, 122f, 120f), 0),
            PdfChar(3, 'c', PdfRectF(100f, 140f, 110f, 160f), 1)
        )
        val page = PdfTextPage(0, " abc", chars)
        assertEquals(2, page.charIndexAt(117f, 110f))
        assertEquals(3, page.charIndexAt(105f, 150f))
        // Dragging within line 0 never selects line 1 or the origin.
        assertEquals(1..2, page.flowRange(1, page.charIndexAt(117f, 110f)!!))
    }

    @Test
    fun `scaled text page keeps rects glued at the new zoom`() {
        val chars = listOf(
            PdfChar(0, 'a', PdfRectF(10f, 10f, 20f, 30f), 0)
        )
        val page = PdfTextPage(0, "a", chars).scaled(2f)
        val rect = page.rectsFor(0..0).single()
        assertEquals(20f, rect.left, 0.01f)
        assertEquals(60f, rect.bottom, 0.01f)
    }
}
