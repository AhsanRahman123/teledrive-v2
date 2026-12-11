package com.drdisagree.teledrive.desktop.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfViewerMathTest {

    // ---- Spread grouping, 1..7 pages in all three modes ----

    @Test
    fun singleSpreadsAreOnePageEach() {
        for (count in 1..7) {
            val spreads = PdfViewerMath.spreads(count, PdfSpreadMode.SINGLE)
            assertEquals((0 until count).map { listOf(it) }, spreads)
        }
    }

    @Test
    fun facingSpreadsPairFromTheFirstPage() {
        val expected = mapOf(
            1 to listOf(listOf(0)),
            2 to listOf(listOf(0, 1)),
            3 to listOf(listOf(0, 1), listOf(2)),
            4 to listOf(listOf(0, 1), listOf(2, 3)),
            5 to listOf(listOf(0, 1), listOf(2, 3), listOf(4)),
            6 to listOf(listOf(0, 1), listOf(2, 3), listOf(4, 5)),
            7 to listOf(listOf(0, 1), listOf(2, 3), listOf(4, 5), listOf(6))
        )
        for ((count, spreads) in expected) {
            assertEquals(spreads, PdfViewerMath.spreads(count, PdfSpreadMode.FACING))
        }
    }

    @Test
    fun bookSpreadsLeaveTheCoverAloneThenPair() {
        val expected = mapOf(
            1 to listOf(listOf(0)),
            2 to listOf(listOf(0), listOf(1)),
            3 to listOf(listOf(0), listOf(1, 2)),
            4 to listOf(listOf(0), listOf(1, 2), listOf(3)),
            5 to listOf(listOf(0), listOf(1, 2), listOf(3, 4)),
            6 to listOf(listOf(0), listOf(1, 2), listOf(3, 4), listOf(5)),
            7 to listOf(listOf(0), listOf(1, 2), listOf(3, 4), listOf(5, 6))
        )
        for ((count, spreads) in expected) {
            assertEquals(spreads, PdfViewerMath.spreads(count, PdfSpreadMode.BOOK))
        }
    }

    @Test
    fun spreadsCoverEveryPageExactlyOnce() {
        for (count in 1..7) {
            for (mode in PdfSpreadMode.entries) {
                val flat = PdfViewerMath.spreads(count, mode).flatten()
                assertEquals((0 until count).toList(), flat)
            }
        }
    }

    @Test
    fun emptyDocumentHasNoSpreads() {
        for (mode in PdfSpreadMode.entries) {
            assertTrue(PdfViewerMath.spreads(0, mode).isEmpty())
        }
    }

    @Test
    fun spreadIndexForPageFindsTheContainingSpread() {
        val book = PdfViewerMath.spreads(7, PdfSpreadMode.BOOK)
        assertEquals(0, PdfViewerMath.spreadIndexForPage(book, 0))
        assertEquals(1, PdfViewerMath.spreadIndexForPage(book, 2))
        assertEquals(3, PdfViewerMath.spreadIndexForPage(book, 6))
        assertEquals(-1, PdfViewerMath.spreadIndexForPage(book, 9))
        assertEquals(-1, PdfViewerMath.spreadIndexForPage(emptyList(), 0))
    }

    // ---- Hit cycling ----

    @Test
    fun cycleWrapsForwardAndBackward() {
        assertEquals(1, PdfViewerMath.cycleIndex(0, 1, 3))
        assertEquals(0, PdfViewerMath.cycleIndex(2, 1, 3))
        assertEquals(2, PdfViewerMath.cycleIndex(0, -1, 3))
        assertEquals(0, PdfViewerMath.cycleIndex(0, 3, 3))
        assertEquals(2, PdfViewerMath.cycleIndex(1, 6, 5))
        assertEquals(4, PdfViewerMath.cycleIndex(1, -7, 5))
    }

    @Test
    fun cycleWithNoHitsStaysPut() {
        assertEquals(-1, PdfViewerMath.cycleIndex(-1, 1, 0))
        assertEquals(2, PdfViewerMath.cycleIndex(2, -1, 0))
        assertEquals(0, PdfViewerMath.cycleIndex(0, 1, 1))
    }

    // ---- Pointer -> page display pixels ----

    @Test
    fun pointerInsideThePagePassesThrough() {
        val (x, y) = PdfViewerMath.pointerToPageDisplayPx(120f, 40f, 612f, 792f)
        assertEquals(120f, x, 0.001f)
        assertEquals(40f, y, 0.001f)
    }

    @Test
    fun pointerOutsideThePageClampsToTheEdge() {
        val (x, y) = PdfViewerMath.pointerToPageDisplayPx(-15f, 900f, 612f, 792f)
        assertEquals(0f, x, 0.001f)
        assertEquals(792f, y, 0.001f)
        val (x2, y2) = PdfViewerMath.pointerToPageDisplayPx(700f, -1f, 612f, 792f)
        assertEquals(612f, x2, 0.001f)
        assertEquals(0f, y2, 0.001f)
    }

    @Test
    fun dragRectNormalisesCorners() {
        val rect = PdfViewerMath.dragRect(50f, 80f, 10f, 20f)
        assertEquals(10f, rect.left, 0.001f)
        assertEquals(20f, rect.top, 0.001f)
        assertEquals(50f, rect.right, 0.001f)
        assertEquals(80f, rect.bottom, 0.001f)
    }

    // ---- Display px -> page points (annotation space) ----

    private val pageW = 612f
    private val pageH = 792f

    @Test
    fun unrotatedDisplayRectJustDividesByScale() {
        val out = PdfViewerMath.displayRectToPagePoints(
            com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF(20f, 40f, 120f, 80f),
            scale = 2f, rotationQuarter = 0, pageWidthPoints = pageW, pageHeightPoints = pageH
        )
        assertEquals(10f, out.left, 0.001f)
        assertEquals(20f, out.top, 0.001f)
        assertEquals(60f, out.right, 0.001f)
        assertEquals(40f, out.bottom, 0.001f)
    }

    @Test
    fun quarterTurnDisplayRectMapsBackToThePage() {
        // A rect over the page's top-left corner, displayed rotated 90° CW at
        // scale 1, lands at the display's top-right: display x in
        // [pageH-20, pageH], y in [0, 10].
        val out = PdfViewerMath.displayRectToPagePoints(
            com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF(772f, 0f, 792f, 10f),
            scale = 1f, rotationQuarter = 1, pageWidthPoints = pageW, pageHeightPoints = pageH
        )
        assertEquals(0f, out.left, 0.001f)
        assertEquals(0f, out.top, 0.001f)
        assertEquals(10f, out.right, 0.001f)
        assertEquals(20f, out.bottom, 0.001f)
    }

    @Test
    fun halfTurnDisplayRectFlipsBothAxes() {
        val out = PdfViewerMath.displayRectToPagePoints(
            com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF(0f, 0f, 10f, 20f),
            scale = 1f, rotationQuarter = 2, pageWidthPoints = pageW, pageHeightPoints = pageH
        )
        assertEquals(pageW - 10f, out.left, 0.001f)
        assertEquals(pageH - 20f, out.top, 0.001f)
        assertEquals(pageW, out.right, 0.001f)
        assertEquals(pageH, out.bottom, 0.001f)
    }

    @Test
    fun threeQuarterTurnDisplayRectMapsBackToThePage() {
        // Page top-left corner displayed at 270° CW sits at display
        // bottom-left: x in [0, 20], y in [pageW-10, pageW].
        val out = PdfViewerMath.displayRectToPagePoints(
            com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF(0f, 602f, 20f, 612f),
            scale = 1f, rotationQuarter = 3, pageWidthPoints = pageW, pageHeightPoints = pageH
        )
        assertEquals(0f, out.left, 0.001f)
        assertEquals(0f, out.top, 0.001f)
        assertEquals(10f, out.right, 0.001f)
        assertEquals(20f, out.bottom, 0.001f)
    }

    @Test
    fun rotationNormalisesNegativeAndOverflowQuarters() {
        val rect = com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF(20f, 40f, 120f, 80f)
        val base = PdfViewerMath.displayRectToPagePoints(rect, 2f, 1, pageW, pageH)
        assertEquals(base, PdfViewerMath.displayRectToPagePoints(rect, 2f, 5, pageW, pageH))
        assertEquals(base, PdfViewerMath.displayRectToPagePoints(rect, 2f, -3, pageW, pageH))
    }

    // ---- 2.1.2: spread fit, rotation, pan sliders ----

    @Test
    fun facingFitSharesTheViewportWidthBetweenBothPages() {
        // Two 612pt pages in a 1224px viewport: each page gets half,
        // so the spread fits instead of running off both edges.
        val scale = PdfViewerMath.spreadFitScale(
            PdfFitMode.WIDTH, pageW, pageH, viewW = 1224f, viewH = 900f,
            dpiScale = 1f, pagesAcross = 2, gapPx = 16f
        )
        assertEquals((1224f - 16f) / 2f / pageW, scale, 0.001f)
        val single = PdfViewerMath.spreadFitScale(
            PdfFitMode.WIDTH, pageW, pageH, 1224f, 900f, 1f, pagesAcross = 1
        )
        assertEquals(1224f / pageW, single, 0.001f)
    }

    @Test
    fun spreadPageFitRespectsHeightToo() {
        val scale = PdfViewerMath.spreadFitScale(
            PdfFitMode.PAGE, pageW, pageH, viewW = 4000f, viewH = 792f,
            dpiScale = 1f, pagesAcross = 2, gapPx = 16f
        )
        assertEquals(1f, scale, 0.001f)
    }

    @Test
    fun rotateLeftAndRightAreExactInverses() {
        assertEquals(1, PdfViewerMath.rotateQuarter(0, clockwise = true))
        assertEquals(3, PdfViewerMath.rotateQuarter(0, clockwise = false))
        for (q in 0..3) {
            assertEquals(q, PdfViewerMath.rotateQuarter(
                PdfViewerMath.rotateQuarter(q, true), false))
            assertEquals((q + 2) % 4, PdfViewerMath.rotateQuarter(
                PdfViewerMath.rotateQuarter(q, true), true))
        }
    }

    @Test
    fun panSliderFractionRoundTripsAndClamps() {
        // pan +max = content pushed right = slider at 0 (viewing left edge).
        assertEquals(0f, PdfViewerMath.panToSliderFraction(100f, 100f), 0.001f)
        assertEquals(1f, PdfViewerMath.panToSliderFraction(-100f, 100f), 0.001f)
        assertEquals(0.5f, PdfViewerMath.panToSliderFraction(0f, 100f), 0.001f)
        assertEquals(50f, PdfViewerMath.sliderFractionToPan(0.25f, 100f), 0.001f)
        assertEquals(-100f, PdfViewerMath.sliderFractionToPan(2f, 100f), 0.001f)
        assertEquals(0f, PdfViewerMath.sliderFractionToPan(0.5f, 0f), 0.001f)
    }
}
