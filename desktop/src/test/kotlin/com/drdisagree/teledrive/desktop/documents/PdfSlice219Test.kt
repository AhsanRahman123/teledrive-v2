package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfCharCell
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfTextPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 2.1.9 slice 2: paged spread arithmetic, pan/zoom anchoring,
 * hand/space drag-pan, right-click menu everywhere, cross-page
 * selection segments, line-indexed nearestCell equivalence. */
class PdfSlice219Test {

    @Test
    fun pagedSpreadIsCentredByArithmeticNotRowCoercion() {
        // Two 600x800 pages, 16px gap, in an 800x600 viewport:
        // spread 1216x800, centred left = (800-1216)/2 = -208.
        val layout = PdfPagedSpreadLayout(
            pageSizes = listOf(
                PdfPageDisplaySize(600, 800),
                PdfPageDisplaySize(600, 800)
            ),
            viewportWidth = 800,
            viewportHeight = 600,
            gapPx = 16
        )
        assertEquals(1216, layout.spreadWidth)
        assertEquals(800, layout.spreadHeight)
        assertEquals(208f, layout.maxPanX, 0.001f)
        assertEquals(100f, layout.maxPanY, 0.001f)
        assertEquals(-208f, layout.pageLeft(0, panX = 0f), 0.001f)
        assertEquals(408f, layout.pageLeft(1, panX = 0f), 0.001f)
        assertEquals(-100f, layout.pageTop(0, panY = 0f), 0.001f)
        // Pan extremes reach both edges exactly, never past.
        assertEquals(0f, layout.pageLeft(0, panX = layout.maxPanX), 0.001f)
        assertEquals(
            800f,
            layout.pageLeft(1, panX = -layout.maxPanX) + 600f,
            0.001f
        )
        assertEquals(0f, layout.pageTop(0, panY = layout.maxPanY), 0.001f)
        assertEquals(
            600f,
            layout.pageTop(0, panY = -layout.maxPanY) + 800f,
            0.001f
        )
        assertEquals(layout.maxPanX, layout.clampPanX(9999f), 0.001f)
        assertEquals(-layout.maxPanY, layout.clampPanY(-9999f), 0.001f)
    }

    @Test
    fun pagedSpreadSmallerThanViewportCentresAndCannotPan() {
        val layout = PdfPagedSpreadLayout(
            listOf(PdfPageDisplaySize(400, 500)), 800, 600, gapPx = 16
        )
        assertEquals(0f, layout.maxPanX, 0.001f)
        assertEquals(0f, layout.maxPanY, 0.001f)
        assertEquals(200f, layout.pageLeft(0, 0f), 0.001f)
        assertEquals(50f, layout.pageTop(0, 0f), 0.001f)
        assertEquals(0, layout.pageAt(0f, 0f, 400f, 300f))
        assertNull(layout.pageAt(0f, 0f, 50f, 300f))
        val (fx, fy) = layout.fractionAt(0, 0f, 0f, 400f, 300f)
        assertEquals(0.5f, fx, 0.001f)
        assertEquals(0.5f, fy, 0.001f)
    }

    @Test
    fun toolbarZoomInPagedScalesPanAroundCentre() {
        // Centre-anchored: the point at viewport centre stays, so
        // pan scales by the zoom ratio (never reset, never corner).
        assertEquals(100f, pdfCentreZoomPan(pan = 50f, ratio = 2f), 0.001f)
        assertEquals(-25f, pdfCentreZoomPan(pan = -50f, ratio = 0.5f), 0.001f)
        assertEquals(0f, pdfCentreZoomPan(pan = 0f, ratio = 3f), 0.001f)
        // Cursor-anchored keeps the cursor's page point.
        assertEquals(
            -100f,
            pdfCursorZoomPan(cursorFromCentre = 100f, pan = 0f, ratio = 2f),
            0.001f
        )
    }

    private fun press(
        handPan: Boolean = false,
        spaceHeld: Boolean = false,
        ctrl: Boolean = false,
        secondary: Boolean = false
    ) = pdfPressDecision(
        PdfPressInput(
            primary = !secondary,
            secondary = secondary,
            tertiary = false,
            ctrl = ctrl,
            onPage = true,
            modelLoaded = true,
            modelEmpty = false,
            inScrollbarStrip = false,
            handPan = handPan,
            spaceHeld = spaceHeld
        )
    )

    @Test
    fun handAndSpaceDragPanButFitZoomStaysSelectionFirst() {
        assertEquals(PdfPressDecision.SELECT, press())
        assertEquals(PdfPressDecision.PAN, press(handPan = true))
        assertEquals(PdfPressDecision.PAN, press(spaceHeld = true))
        // Ctrl+drag rect grammar is not stolen by hand/space.
        assertEquals(
            PdfPressDecision.RECT, press(handPan = true, ctrl = true)
        )
        // Right-drag pan / menu decision unchanged.
        assertEquals(
            PdfPressDecision.MENU_OR_DISMISS, press(secondary = true)
        )
    }

    @Test
    fun rightClickOpensMenuAnywhereWithHonestItems() {
        assertEquals(
            PdfReleaseAction.OPEN_MENU,
            pdfSecondaryReleaseAction(dragged = false, insideSelection = true)
        )
        assertEquals(
            PdfReleaseAction.OPEN_MENU,
            pdfSecondaryReleaseAction(dragged = false, insideSelection = false)
        )
        assertEquals(
            PdfReleaseAction.KEEP_SELECTION,
            pdfSecondaryReleaseAction(dragged = true, insideSelection = false)
        )
        val none = pdfMenuItems(hasSelection = false, hasRect = false)
        assertFalse(none.copy)
        assertTrue(none.selectAll)
        assertFalse(none.highlight)
        assertFalse(none.underline)
        assertFalse(none.clear)
        val some = pdfMenuItems(hasSelection = true, hasRect = false)
        assertTrue(some.copy && some.selectAll && some.highlight &&
            some.underline && some.clear)
        assertEquals(0..9, pdfSelectAllRange(10))
        assertNull(pdfSelectAllRange(0))
    }

    @Test
    fun crossPageSegmentsCoverAnchorMiddleAndFocus() {
        val counts = mapOf(0 to 100, 1 to 80, 2 to 60)
        val forward = pdfCrossPageSegments(0, 90, 2, 10) { counts[it] }
        assertEquals(
            mapOf(0 to 90..99, 1 to 0..79, 2 to 0..10), forward
        )
        // Dragging backwards gives the same reading-order segments.
        val backward = pdfCrossPageSegments(2, 10, 0, 90) { counts[it] }
        assertEquals(forward, backward)
        // Same page is the plain flow range.
        assertEquals(
            mapOf(1 to 5..20),
            pdfCrossPageSegments(1, 20, 1, 5) { counts[it] }
        )
        // A middle page whose model has not landed is omitted for
        // now (the drag tick re-asks), never invented.
        val partial = pdfCrossPageSegments(0, 90, 2, 10) {
            if (it == 1) null else counts[it]
        }
        assertEquals(mapOf(0 to 90..99, 2 to 0..10), partial)
    }

    @Test
    fun continuousNearestPageCrossesGapToNextPage() {
        val layout = PdfContinuousLayout(
            listOf(
                PdfPageDisplaySize(600, 800),
                PdfPageDisplaySize(600, 800)
            ),
            viewportWidth = 800, viewportHeight = 600,
            gapPx = 12, paddingPx = 12
        )
        // Page 0: 12..812, gap, page 1: 824..1624.
        assertEquals(0, layout.pageNearestY(0f, 400f))
        assertEquals(0, layout.pageNearestY(0f, 815f))
        assertEquals(1, layout.pageNearestY(0f, 821f))
        assertEquals(1, layout.pageNearestY(0f, 5000f))
        assertEquals(0, layout.pageNearestY(0f, -100f))
    }

    @Test
    fun nearestCellLineIndexMatchesBruteForce() {
        // Dense page: 60 lines x 80 cells, plus a few overlapping
        // large glyphs; random probes must match the old O(cells)
        // scan exactly, including containing-cell and tie rules.
        val cells = mutableListOf<PdfCharCell>()
        for (line in 0 until 60) {
            for (col in 0 until 80) {
                val left = 0.05f + col * 0.011f
                val top = 0.02f + line * 0.015f
                cells += PdfCharCell(
                    'x', left, top, left + 0.009f, top + 0.011f
                )
            }
        }
        cells += PdfCharCell('W', 0.2f, 0.2f, 0.5f, 0.35f)
        cells += PdfCharCell('W', 0.6f, 0.7f, 0.62f, 0.9f)
        val page = PdfTextPage.build(0, cells)
        fun brute(x: Float, y: Float): Int? {
            var containing = -1
            var containingArea = Float.POSITIVE_INFINITY
            var nearest = -1
            var nearestDistance = Float.POSITIVE_INFINITY
            for (i in page.cells.indices) {
                val c = page.cells[i]
                if (c.contains(x, y)) {
                    val area = maxOf(c.width, 0f) * maxOf(c.height, 0f)
                    if (area < containingArea) {
                        containingArea = area
                        containing = i
                    }
                } else if (containing < 0) {
                    val d = c.distanceTo(x, y)
                    if (d < nearestDistance) {
                        nearestDistance = d
                        nearest = i
                    }
                }
            }
            return if (containing >= 0) containing else nearest
        }
        val random = Random(219)
        repeat(400) {
            val x = random.nextFloat() * 1.2f - 0.1f
            val y = random.nextFloat() * 1.2f - 0.1f
            assertEquals(
                "probe $x,$y", brute(x, y), page.nearestCell(x, y)
            )
        }
    }
}
