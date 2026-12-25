package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF
import com.drdisagree.teledrive.desktop.documents.pdfium.pdfFindRanges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.13 PDFGear round: pure logic for the new viewer controls. */
class PdfGear213Test {

    // ---- zoom presets + slider mapping ----

    @Test
    fun zoomPresetsMatchPdfGearList() {
        assertEquals(
            listOf(25, 50, 75, 100, 125, 150, 200, 300, 400, 600),
            PdfGear213.ZOOM_PRESETS
        )
    }

    @Test
    fun zoomSliderRoundTripsEveryPreset() {
        for (preset in PdfGear213.ZOOM_PRESETS) {
            val fraction = PdfGear213.zoomSliderFraction(preset)
            assertTrue(fraction in 0f..1f)
            assertEquals(preset, PdfGear213.zoomPercentForSlider(fraction))
        }
    }

    @Test
    fun zoomSliderIsLogAndClamped() {
        assertEquals(
            PdfGear213.ZOOM_SLIDER_MIN,
            PdfGear213.zoomPercentForSlider(-1f)
        )
        assertEquals(
            PdfGear213.ZOOM_SLIDER_MAX,
            PdfGear213.zoomPercentForSlider(2f)
        )
        // Log scale: the midpoint sits near 100%, not near 400%.
        val mid = PdfGear213.zoomPercentForSlider(0.5f)
        assertTrue("mid=$mid", mid in 80..130)
        var previous = 0
        for (step in 0..20) {
            val percent = PdfGear213.zoomPercentForSlider(step / 20f)
            assertTrue(percent >= previous)
            previous = percent
        }
    }

    // ---- auto scroll ----

    @Test
    fun autoScrollSpeedsStepAndStopAtEnd() {
        assertEquals(4, PdfAutoScrollSpeed.entries.size)
        val step = PdfGear213.autoScrollStepPx(
            PdfAutoScrollSpeed.NORMAL, frameMs = 16f
        )
        assertTrue(step > 0f)
        assertTrue(
            PdfGear213.autoScrollStepPx(PdfAutoScrollSpeed.FAST, 16f) >
                step
        )
        assertEquals(
            0f,
            PdfGear213.autoScrollStepPx(
                PdfAutoScrollSpeed.NORMAL, frameMs = 0f
            ),
            0.001f
        )
        // At (or past) the end there is nowhere to scroll.
        assertTrue(PdfGear213.autoScrollAtEnd(1000f, 1000f))
        assertTrue(PdfGear213.autoScrollAtEnd(1001f, 1000f))
        assertTrue(!PdfGear213.autoScrollAtEnd(900f, 1000f))
        assertTrue(PdfGear213.autoScrollAtEnd(0f, 0f))
    }

    // ---- screenshot crop ----

    @Test
    fun screenshotRectClampsToPageAndNormalises() {
        val clamped = PdfGear213.clampScreenshotRect(
            PdfRectF(left = 1.2f, top = -0.5f, right = 0.25f, bottom = 0.75f)
        )
        assertEquals(0.25f, clamped.left, 0.001f)
        assertEquals(0f, clamped.top, 0.001f)
        assertEquals(1f, clamped.right, 0.001f)
        assertEquals(0.75f, clamped.bottom, 0.001f)
        assertTrue(PdfGear213.isUsableScreenshotRect(clamped))
        assertTrue(
            !PdfGear213.isUsableScreenshotRect(
                PdfRectF(0.5f, 0.5f, 0.5001f, 0.9f)
            )
        )
    }

    @Test
    fun screenshotCropPixelsStayInsideRender() {
        val crop = PdfGear213.screenshotCropPx(
            PdfRectF(0.1f, 0.2f, 0.6f, 0.9f), pixelW = 1000, pixelH = 2000
        )
        assertEquals(100, crop.x)
        assertEquals(400, crop.y)
        assertEquals(500, crop.w)
        assertEquals(1400, crop.h)
        val edge = PdfGear213.screenshotCropPx(
            PdfRectF(0.99f, 0.99f, 1f, 1f), pixelW = 100, pixelH = 100
        )
        assertTrue(edge.x + edge.w <= 100)
        assertTrue(edge.y + edge.h <= 100)
        assertTrue(edge.w >= 1 && edge.h >= 1)
    }

    @Test
    fun screenshotRenderScaleIsSharpButBounded() {
        // At fit zoom the crop still renders at >= 200% equivalent.
        val fit = PdfGear213.screenshotRenderScale(
            currentScale = 1.0f, dpiScale = 1.333f,
            pageWidthPoints = 612f, pageHeightPoints = 792f
        )
        assertTrue(fit >= 1.333f * 2f - 0.001f)
        // At 600% the current scale wins (never blurrier).
        val zoomed = PdfGear213.screenshotRenderScale(
            currentScale = 8f, dpiScale = 1.333f,
            pageWidthPoints = 612f, pageHeightPoints = 792f
        )
        assertEquals(8f, zoomed, 0.001f)
        // A huge page is capped so the render cannot explode.
        val huge = PdfGear213.screenshotRenderScale(
            currentScale = 8f, dpiScale = 1.333f,
            pageWidthPoints = 5000f, pageHeightPoints = 5000f
        )
        assertTrue(5000f * huge <= PdfGear213.SCREENSHOT_MAX_DIMENSION + 1f)
    }

    // ---- find options ----

    @Test
    fun findCaseAndWholeWord() {
        val text = "Cat cat scatter CAT. cat,cat"
        assertEquals(
            6, pdfFindRanges(text, "cat", false, false).size
        )
        assertEquals(
            listOf(4..6, 9..11, 21..23, 25..27),
            pdfFindRanges(text, "cat", true, false)
        )
        assertEquals(
            listOf(0..2, 4..6, 16..18, 21..23, 25..27),
            pdfFindRanges(text, "cat", false, true)
        )
        assertEquals(
            listOf(4..6, 21..23, 25..27),
            pdfFindRanges(text, "cat", true, true)
        )
        assertTrue(pdfFindRanges(text, "", false, false).isEmpty())
        // Bengali text: word chars are letters, boundaries hold.
        val bn = "বই বইয়ের বই"
        assertEquals(2, pdfFindRanges(bn, "বই", false, true).size)
    }

    // ---- layout choices ----

    @Test
    fun layoutChoicesMapAndKeepPage() {
        assertEquals(
            PdfLayoutChoice.SINGLE,
            PdfGear213.layoutChoice(false, PdfSpreadMode.SINGLE, false)
        )
        assertEquals(
            PdfLayoutChoice.DOUBLE,
            PdfGear213.layoutChoice(false, PdfSpreadMode.FACING, false)
        )
        assertEquals(
            PdfLayoutChoice.BOOK,
            PdfGear213.layoutChoice(false, PdfSpreadMode.BOOK, false)
        )
        assertEquals(
            PdfLayoutChoice.CONTINUOUS,
            PdfGear213.layoutChoice(true, PdfSpreadMode.SINGLE, false)
        )
        assertEquals(
            PdfLayoutChoice.DOUBLE_CONTINUOUS,
            PdfGear213.layoutChoice(true, PdfSpreadMode.FACING, true)
        )
        for (choice in PdfLayoutChoice.entries) {
            val (continuous, spread, double) =
                PdfGear213.layoutStateFor(choice)
            assertEquals(
                choice,
                PdfGear213.layoutChoice(continuous, spread, double)
            )
        }
        // Switching layout never moves the reader's page: the
        // spread/row containing it is where the view lands.
        for (mode in PdfSpreadMode.entries) {
            val spreads = PdfViewerMath.spreads(7, mode)
            val index = PdfViewerMath.spreadIndexForPage(spreads, 5)
            assertTrue(5 in spreads[index])
        }
    }

    // ---- double + continuous layout ----

    @Test
    fun doubleContinuousRowsPairPages() {
        val sizes = List(5) { PdfPageDisplaySize(400, 600) }
        val layout = PdfContinuousLayout(
            pageSizes = sizes, viewportWidth = 900,
            viewportHeight = 700, columns = 2
        )
        // Rows: (0,1) (2,3) (4). Same top inside a row.
        assertEquals(layout.pageTop(0), layout.pageTop(1))
        assertEquals(layout.pageTop(2), layout.pageTop(3))
        assertTrue(layout.pageTop(2) > layout.pageTop(0))
        assertTrue(layout.pageTop(4) > layout.pageTop(2))
        // Left page left of right page, no overlap.
        assertTrue(layout.pageLeft(0) + 400 <= layout.pageLeft(1))
        // Last single page is centred.
        assertEquals((layout.contentWidth - 400) / 2, layout.pageLeft(4))
        // Hit-testing finds the right page of the pair.
        val hit = layout.pageAt(
            scrollX = 0f, scrollY = 0f,
            pointerX = (layout.pageLeft(1) + 10).toFloat(),
            pointerY = (layout.pageTop(1) + 10).toFloat()
        )
        assertEquals(1, hit)
        // Scrolling to a page lands its row at the top.
        assertEquals(
            layout.pageTop(3).toFloat(),
            layout.scrollYForPage(3),
            0.001f
        )
        // Visible window covers whole rows.
        val window = layout.visibleWindow(0f, buffer = 0)
        assertTrue(0 in window && 1 in window)
    }

    @Test
    fun singleContinuousLayoutUnchanged() {
        val sizes = List(3) { PdfPageDisplaySize(400, 600) }
        val layout = PdfContinuousLayout(
            pageSizes = sizes, viewportWidth = 900, viewportHeight = 700
        )
        assertEquals(12, layout.pageTop(0))
        assertEquals(12 + 600 + 12, layout.pageTop(1))
        assertEquals((900 - 400) / 2, layout.pageLeft(0))
        assertEquals(900, layout.contentWidth)
    }

    // ---- tile priority + render delay ----

    @Test
    fun tilesRenderCentreFirstAndFirstPaintHasNoDelay() {
        val tiles = PdfGeometry.tilesFor(3072, 3072)
        val ordered = PdfGear213.tilesCentreFirst(tiles, 3072, 3072)
        assertEquals(tiles.toSet(), ordered.toSet())
        // The centre tile (1024,1024) leads.
        assertEquals(1024, ordered.first().x)
        assertEquals(1024, ordered.first().y)
        assertEquals(0L, PdfGear213.tileRenderDelayMs(hasUnderlay = false))
        assertTrue(PdfGear213.tileRenderDelayMs(hasUnderlay = true) > 0L)
    }

    @Test
    fun visibleFallbackNeverLaunchesWholeGrid() {
        val tiles = PdfGeometry.tilesFor(5120, 7168)
        assertTrue(tiles.size > 20)
        val fallback = PdfGear213.visibleFallbackTiles(
            tiles, 5120, 7168
        )
        assertEquals(9, fallback.size)
        assertTrue(fallback.all { it in tiles })
    }

    // ---- compact chrome geometry (2.1.18) ----

    @Test
    fun compactChromeKeepsReadingAtLeast85Percent() {
        // 1920x1080 at 100% and the same screen at 150%
        // scaling (720dp logical height): header + one
        // toolbar row, tabs collapsed, no bottom duplicate.
        assertTrue(PdfGear213.pdfReadingFraction(1080, false) >= 0.85f)
        assertTrue(PdfGear213.pdfReadingFraction(720, false) >= 0.85f)
        // Opening the tabs costs exactly their row, nothing else.
        val open = PdfGear213.pdfReadingFraction(1080, true)
        val closed = PdfGear213.pdfReadingFraction(1080, false)
        assertEquals(
            PdfGear213.SIBLING_TABS_HEIGHT_DP / 1080f,
            closed - open, 0.0001f
        )
    }

    // ---- toolbar plan with new groups ----

    @Test
    fun toolbarPlanCoversNewGroupsWithoutOverlap() {
        for (width in listOf(420, 700, 1000, 1300, 1700)) {
            val plan = pdfToolbarPlan(
                width, hasFullscreen = true, hasSave = true
            )
            assertTrue(
                plan.inRow.intersect(plan.inOverflow).isEmpty()
            )
            assertEquals(
                PdfToolbarGroup.entries.toSet(),
                plan.inRow + plan.inOverflow
            )
        }
        // Select/Hand overflows to More below 560dp so the
        // core row fits the 480dp minimum window (HOLD-2);
        // page nav + zoom always stay.
        assertTrue(
            PdfToolbarGroup.TOOLS in
                pdfToolbarPlan(480, true, true).inOverflow
        )
        assertTrue(
            PdfToolbarGroup.TOOLS in
                pdfToolbarPlan(560, true, true).inRow
        )
        assertTrue(
            PdfToolbarGroup.PAGE_NAV in
                pdfToolbarPlan(480, true, true).inRow
        )
        assertTrue(
            PdfToolbarGroup.ZOOM in
                pdfToolbarPlan(480, true, true).inRow
        )
    }
}
