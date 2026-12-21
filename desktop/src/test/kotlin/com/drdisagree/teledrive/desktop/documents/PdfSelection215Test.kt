package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfCharCell
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfReadingOrientation
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfTextPage
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.5 PDF selection: one glued layer. Canonical page-fraction text
 * model (Android vc221 port), geometry-tagged tiles with atomic swap,
 * universal mouse dismiss, small Copied pill. Fixtures mirror the
 * audit's verification list (shuffled table stream, degenerate space,
 * overlapping rows, band accuracy at 100/146/177%).
 */
class PdfSelection215Test {

    /** Cells for [text] starting at fraction ([x], [y]); each glyph
     * 0.01 wide, 0.02 tall, no gaps — known glyph boxes. */
    private fun row(
        text: String,
        x: Float,
        y: Float,
        w: Float = 0.01f,
        h: Float = 0.02f
    ): List<PdfCharCell> = text.mapIndexed { i, ch ->
        PdfCharCell(ch, x + i * w, y, x + (i + 1) * w, y + h)
    }

    // ---- Audit 1: shuffled stream order (table, column by column) ----

    @Test
    fun shuffledTableStreamBecomesVisualRows() {
        // CV-style table streamed column-by-column: left column top to
        // bottom, then right column. Visual rows are (aa|11) (bb|22).
        val raw = row("aa", 0.10f, 0.10f) + row("bb", 0.10f, 0.14f) +
            row("11", 0.50f, 0.10f) + row("22", 0.50f, 0.14f)
        val page = PdfTextPage.build(0, raw)
        assertEquals("aa11bb22", page.text)
        // Selecting row 2 cell A -> B copies exactly that row.
        val a = page.hitCell(0.105f, 0.15f)!!
        val b = page.hitCell(0.515f, 0.15f)!!
        assertEquals("bb22", page.textFor(page.flowRange(a, b)!!))
        // One band per visual row, not per streamed cell.
        val rects = page.rectsFor(page.flowRange(a, b)!!)
        assertEquals(1, rects.size)
        assertEquals(0.10f, rects[0].left, 0.0001f)
        assertEquals(0.52f, rects[0].right, 0.0001f)
    }

    // ---- Audit 2: degenerate space at origin ----

    @Test
    fun degenerateSpaceNeverDragsBandToOrigin() {
        val raw = row("ab", 0.30f, 0.40f) +
            PdfCharCell(' ', 0f, 0f, 0f, 0f) +
            row("cd", 0.33f, 0.40f)
        val page = PdfTextPage.build(0, raw)
        assertEquals("ab cd", page.text)
        val rects = page.rectsFor(0..page.charCount - 1)
        assertEquals(1, rects.size)
        assertTrue("band left ${rects[0].left} must stay on the line", rects[0].left >= 0.30f)
        assertTrue(rects[0].top >= 0.40f)
        assertEquals("ab cd", page.textFor(0..page.charCount - 1))
    }

    @Test
    fun leadingDegenerateAndControlCharsAreDropped() {
        val raw = listOf(
            PdfCharCell(' ', 0f, 0f, 0f, 0f),
            PdfCharCell('\n', 0f, 0f, 0f, 0f),
            PdfCharCell('\u0000', 0f, 0f, 0f, 0f)
        ) + row("hi", 0.2f, 0.2f)
        val page = PdfTextPage.build(0, raw)
        assertEquals("hi", page.text)
    }

    // ---- Audit 3: overlapping spans / tall heading, margin null ----

    @Test
    fun hitCellPicksGlyphUnderPointNotFirstOverlappingLine() {
        // Tall heading glyph overlapping body rows vertically.
        val raw = listOf(PdfCharCell('H', 0.10f, 0.10f, 0.14f, 0.20f)) +
            row("one", 0.30f, 0.11f) +
            row("two", 0.30f, 0.15f)
        val page = PdfTextPage.build(0, raw)
        val two = page.hitCell(0.305f, 0.16f)!!
        assertEquals('t', page.cells[two].char)
        val one = page.hitCell(0.305f, 0.12f)!!
        assertEquals('o', page.cells[one].char)
    }

    @Test
    fun marginPressBeyondToleranceSelectsNothing() {
        val page = PdfTextPage.build(0, row("text", 0.40f, 0.40f))
        assertNull(page.hitCell(0.05f, 0.05f))
        assertNull(page.hitCell(0.90f, 0.90f))
        // Just beside the line (within 0.75 median line heights) hits.
        assertTrue(page.hitCell(0.395f, 0.41f) != null)
    }

    // ---- Audit 4+5: bands exact at 100 / 146 / 177% ----

    @Test
    fun bandEdgesWithinTwoPxOfGlyphBoxesAtEveryZoom() {
        // Known glyph boxes in page points on a 612x792 page, line at
        // x 72..172pt, y 100..112pt (top-left origin points).
        val pageW = 612f
        val pageH = 792f
        val raw = (0 until 10).map { i ->
            PdfCharCell(
                'a' + i,
                (72f + i * 10f) / pageW, 100f / pageH,
                (82f + i * 10f) / pageW, 112f / pageH
            )
        }
        val page = PdfTextPage.build(0, raw)
        val band = page.rectsFor(0..9).single()
        val dpiScale = 96f / 72f
        for (percent in listOf(100, 146, 177)) {
            val scale = PdfGeometry.scaleForPercent(percent, dpiScale)
            val displayW = (pageW * scale).toInt()
            val displayH = (pageH * scale).toInt()
            val px = PdfViewerMath.fractionRectToPx(band, displayW, displayH)
            assertTrue("$percent% left", abs(px.left - 72f * scale) <= 2f)
            assertTrue("$percent% right", abs(px.right - 172f * scale) <= 2f)
            assertTrue("$percent% top", abs(px.top - 100f * scale) <= 2f)
            assertTrue("$percent% bottom", abs(px.bottom - 112f * scale) <= 2f)
        }
        // Zoom-independent: same fraction rect whatever the display.
        assertEquals(band, page.rectsFor(0..9).single())
    }

    @Test
    fun findAndWordAndCopyShareCanonicalIndices() {
        val raw = row("hello world", 0.10f, 0.10f) + row("hello again", 0.10f, 0.14f)
        val page = PdfTextPage.build(0, raw)
        assertEquals(listOf(0..4, 11..15), page.findAll("hello"))
        assertEquals(0..4, page.wordRangeAt(2))
        assertEquals("hello world\nhello again", page.textFor(0..21))
        assertEquals(0..15, page.wordFlowRange(0..4, 12))
    }

    @Test
    fun rotatedQuarterTurnReadsColumnsInOrder() {
        // 90 CW: original first line is the RIGHT column, glyphs run
        // top-to-bottom; second line is the left column.
        val colRight = "ab".mapIndexed { i, ch ->
            PdfCharCell(ch, 0.60f, 0.10f + i * 0.02f, 0.62f, 0.12f + i * 0.02f)
        }
        val colLeft = "cd".mapIndexed { i, ch ->
            PdfCharCell(ch, 0.20f, 0.10f + i * 0.02f, 0.22f, 0.12f + i * 0.02f)
        }
        val page = PdfTextPage.build(
            0, colLeft + colRight, PdfReadingOrientation.ROTATED_CW
        )
        assertEquals("abcd", page.text)
        assertEquals("ab\ncd", page.textFor(0..3))
    }

    @Test
    fun annotationRectFromFractionsMatchesDisplayPath() {
        val fraction = PdfRectF(0.1f, 0.1f, 0.3f, 0.2f)
        for (q in 0..3) {
            val viaFraction = PdfViewerMath.fractionRectToPagePoints(
                fraction, q, 612f, 792f
            )
            // Equivalent display-px rect at scale 2 on the rotated page.
            val swapped = q % 2 != 0
            val dispW = (if (swapped) 792f else 612f) * 2f
            val dispH = (if (swapped) 612f else 792f) * 2f
            val viaDisplay = PdfViewerMath.displayRectToPagePoints(
                PdfRectF(
                    fraction.left * dispW, fraction.top * dispH,
                    fraction.right * dispW, fraction.bottom * dispH
                ),
                scale = 2f, rotationQuarter = q,
                pageWidthPoints = 612f, pageHeightPoints = 792f
            )
            assertEquals("q$q left", viaDisplay.left, viaFraction.left, 0.01f)
            assertEquals("q$q top", viaDisplay.top, viaFraction.top, 0.01f)
            assertEquals("q$q right", viaDisplay.right, viaFraction.right, 0.01f)
            assertEquals("q$q bottom", viaDisplay.bottom, viaFraction.bottom, 0.01f)
        }
    }

    // ---- Audit 6: geometry-tagged tiles, atomic swap, no stale draw ----

    private fun geo(w: Int, h: Int) = PdfTileGeometry(
        documentKey = "doc", pageIndex = 0, displayWidth = w,
        displayHeight = h, rotationQuarter = 0, annotations = true
    )

    @Test
    fun zoomSwapIsAtomicAndStaleTilesAreNeverDrawn() {
        val swap = PdfPageSwap<String>()
        val tileA = PdfGeometry.PdfTile(0, 0, 1024, 1024)
        val tileB = PdfGeometry.PdfTile(1024, 0, 500, 1024)
        val g177 = geo(1524, 1024)
        val g100 = geo(816, 1056)
        val whole100 = PdfGeometry.PdfTile(0, 0, 816, 1056)

        swap.setGeometry(g177)
        assertEquals(
            PdfPageSwap.Offer.SHOWN,
            swap.offer(g177, tileA, "a177", setOf(tileA, tileB))
        )
        swap.offer(g177, tileB, "b177", setOf(tileA, tileB))
        assertEquals(setOf(tileA, tileB), swap.drawnTiles().keys)

        // Zoom to 100: old tiles become ONE scaled underlay; nothing
        // exact-tagged is drawn until the new visible set is complete.
        swap.setGeometry(g100)
        assertTrue(swap.drawnTiles().isEmpty())
        assertEquals(g177, swap.underlayGeometry())
        assertEquals(setOf(tileA, tileB), swap.underlayTiles().keys)

        // A late 177 tile arriving now is rejected, never drawn.
        assertEquals(
            PdfPageSwap.Offer.REJECTED_STALE,
            swap.offer(g177, tileA, "late177", setOf(whole100))
        )
        assertTrue(swap.drawnTiles().isEmpty())

        // New tile lands: single-frame swap, underlay gone.
        assertEquals(
            PdfPageSwap.Offer.SWAPPED,
            swap.offer(g100, whole100, "whole100", setOf(whole100))
        )
        assertEquals(mapOf(whole100 to "whole100"), swap.drawnTiles())
        assertNull(swap.underlayGeometry())
    }

    @Test
    fun partialVisibleSetWaitsForSwapThenScrollMergesSameGeometry() {
        val swap = PdfPageSwap<String>()
        val g1 = geo(2048, 1024)
        val g2 = geo(1024, 512)
        val t1 = PdfGeometry.PdfTile(0, 0, 1024, 1024)
        val t2 = PdfGeometry.PdfTile(1024, 0, 1024, 1024)
        swap.setGeometry(g1)
        swap.offer(g1, t1, "old", setOf(t1))
        swap.setGeometry(g2)
        val u1 = PdfGeometry.PdfTile(0, 0, 512, 512)
        val u2 = PdfGeometry.PdfTile(512, 0, 512, 512)
        // Progressive (viewer overhaul): the exact tile shows as
        // it lands over the underlay; no whole-page ghost while
        // the second tile renders.
        assertEquals(
            PdfPageSwap.Offer.SHOWN,
            swap.offer(g2, u1, "u1", setOf(u1, u2))
        )
        assertEquals(setOf(u1), swap.drawnTiles().keys)
        assertEquals(g1, swap.underlayGeometry())
        assertEquals(
            PdfPageSwap.Offer.SWAPPED,
            swap.offer(g2, u2, "u2", setOf(u1, u2))
        )
        // Scroll reveals another tile at the SAME geometry: merges in
        // over the page, no underlay, no wrong-geometry frame.
        val u3 = PdfGeometry.PdfTile(0, 512, 512, 512)
        assertEquals(
            PdfPageSwap.Offer.SHOWN,
            swap.offer(g2, u3, "u3", setOf(u1, u2, u3))
        )
        assertEquals(3, swap.drawnTiles().size)
        assertNull(swap.underlayGeometry())
    }

    @Test
    fun failedTileDoesNotBlockSwapForever() {
        val swap = PdfPageSwap<String>()
        val g1 = geo(816, 1056)
        val g2 = geo(1192, 1543)
        val whole = PdfGeometry.PdfTile(0, 0, 816, 1056)
        val t1 = PdfGeometry.PdfTile(0, 0, 1024, 1024)
        val t2 = PdfGeometry.PdfTile(1024, 0, 168, 1024)
        swap.setGeometry(g1)
        swap.offer(g1, whole, "old", setOf(whole))
        swap.setGeometry(g2)
        swap.offer(g2, t1, "new", setOf(t1, t2))
        assertEquals(
            PdfPageSwap.Offer.SWAPPED,
            swap.markFailed(g2, t2, setOf(t1, t2))
        )
        assertEquals(setOf(t1), swap.drawnTiles().keys)
        assertEquals(setOf(t2), swap.failedTiles())
    }

    @Test
    fun supersededRenderGenerationIsDroppedBeforeNativeWork() {
        val gen = PdfRenderGeneration()
        val first = gen.current()
        assertTrue(gen.isCurrent(first))
        gen.advance()
        assertFalse(gen.isCurrent(first))
        assertTrue(gen.isCurrent(gen.current()))
    }

    // ---- Audit 9: universal dismiss matrix (pure decision) ----

    @Test
    fun primaryTapAnywhereDismisses() {
        for (location in PdfTapLocation.entries) {
            assertEquals(
                "tap at $location",
                PdfReleaseAction.CLEAR_SELECTION,
                pdfPrimaryReleaseAction(
                    location = location, dragged = false,
                    wordMode = false, ctrl = false
                )
            )
        }
        // 10px jitter within touch slop is still a tap.
        assertTrue(pdfIsTap(distancePx = 10f, slopPx = 18f))
        assertFalse(pdfIsTap(distancePx = 30f, slopPx = 18f))
    }

    @Test
    fun dragsAndWordAndCtrlKeepTheirSelection() {
        assertEquals(
            PdfReleaseAction.KEEP_SELECTION,
            pdfPrimaryReleaseAction(PdfTapLocation.TEXT, dragged = true, wordMode = false, ctrl = false)
        )
        assertEquals(
            PdfReleaseAction.KEEP_SELECTION,
            pdfPrimaryReleaseAction(PdfTapLocation.TEXT, dragged = false, wordMode = true, ctrl = false)
        )
        assertEquals(
            PdfReleaseAction.KEEP_RECT,
            pdfPrimaryReleaseAction(PdfTapLocation.TEXT, dragged = true, wordMode = false, ctrl = true)
        )
        // Ctrl+click without drag: rect never formed, text already gone.
        assertEquals(
            PdfReleaseAction.CLEAR_SELECTION,
            pdfPrimaryReleaseAction(PdfTapLocation.TEXT, dragged = false, wordMode = false, ctrl = true)
        )
    }

    @Test
    fun rightClickOpensMenuAnywhere() {
        assertEquals(
            PdfReleaseAction.OPEN_MENU,
            pdfSecondaryReleaseAction(dragged = false, insideSelection = true)
        )
        // 2.1.9: outside a selection the menu still opens
        // (Select all lives there); it no longer clears silently.
        assertEquals(
            PdfReleaseAction.OPEN_MENU,
            pdfSecondaryReleaseAction(dragged = false, insideSelection = false)
        )
        // Right-drag is a pan; selection survives it.
        assertEquals(
            PdfReleaseAction.KEEP_SELECTION,
            pdfSecondaryReleaseAction(dragged = true, insideSelection = false)
        )
    }

    // ---- Scroll during drag: focus recompute + edge autoscroll ----

    @Test
    fun pointerFractionRecomputesFocusAfterScroll() {
        // Pointer still at viewport (200, 300); page top moved from
        // 100 to -500 after wheel scroll: fraction follows the page.
        val before = pdfPointerFraction(200f, 300f, 100f, 100f, 800f, 1000f)
        val after = pdfPointerFraction(200f, 300f, 100f, -500f, 800f, 1000f)
        assertEquals(0.125f, before.first, 0.0001f)
        assertEquals(0.2f, before.second, 0.0001f)
        assertEquals(0.8f, after.second, 0.0001f)
    }

    @Test
    fun edgeAutoscrollOnlyNearViewportEdges() {
        assertEquals(0f, pdfEdgeAutoscrollStep(400f, 800f, 48f, 24f), 0.001f)
        assertTrue(pdfEdgeAutoscrollStep(790f, 800f, 48f, 24f) > 0f)
        assertTrue(pdfEdgeAutoscrollStep(10f, 800f, 48f, 24f) < 0f)
        // At the very edge the step is the capped maximum.
        assertEquals(24f, pdfEdgeAutoscrollStep(800f, 800f, 48f, 24f), 0.001f)
        assertEquals(-24f, pdfEdgeAutoscrollStep(0f, 800f, 48f, 24f), 0.001f)
    }

    // ---- Audit 10: small Copied pill ----

    @Test
    fun copiedToastIsSmallPillNotFullWidthBar() {
        assertTrue(PdfToastSpec.MAX_WIDTH_DP <= 280)
        assertTrue(PdfToastSpec.DURATION_MS in 800..2000)
    }

    // ---- Audit 12: caches stay bounded ----

    @Test
    fun textModelCacheKeyIgnoresZoom() {
        // One model per (page, rotation): zoom steps mint no copies.
        assertEquals(
            PdfTextModelKey(page = 3, rotationQuarter = 1),
            PdfTextModelKey(page = 3, rotationQuarter = 1)
        )
        assertFalse(
            PdfTextModelKey(3, 1) == PdfTextModelKey(3, 2)
        )
    }

    @Test
    fun noUnderlayAcrossDocumentsOrPages() {
        val swap = PdfPageSwap<String>()
        val tile = PdfGeometry.PdfTile(0, 0, 816, 1056)
        val docA = geo(816, 1056)
        swap.setGeometry(docA)
        swap.offer(docA, tile, "a", setOf(tile))
        val docB = docA.copy(documentKey = "other")
        swap.setGeometry(docB)
        assertTrue(swap.drawnTiles().isEmpty())
        assertNull(swap.underlayGeometry())
        assertTrue(swap.underlayTiles().isEmpty())
        swap.offer(docB, tile, "b", setOf(tile))
        val page2 = docB.copy(pageIndex = 1)
        swap.setGeometry(page2)
        assertTrue(swap.drawnTiles().isEmpty())
        assertNull(swap.underlayGeometry())
    }
}
