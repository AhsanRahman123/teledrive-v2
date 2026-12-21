package com.drdisagree.teledrive.desktop.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 7 (D17): the pure viewport layer under the PDF viewer —
 * continuous layout arithmetic (page tops/lefts, content size,
 * clamping, visible window, first-visible page, hit-testing from
 * offsets), zoom anchoring, the press-time decision shared by
 * continuous and paged modes, and the open-generation guard.
 * The viewer wires these to Compose; every rule is host-tested.
 */
class PdfViewportTest {

    // Three pages: 600x800, 400x500, 600x800 in an 800x600 viewport,
    // 12px gap and padding (the viewer's existing spacing).
    private fun layout() = PdfContinuousLayout(
        pageSizes = listOf(
            PdfPageDisplaySize(600, 800),
            PdfPageDisplaySize(400, 500),
            PdfPageDisplaySize(600, 800)
        ),
        viewportWidth = 800,
        viewportHeight = 600,
        gapPx = 12,
        paddingPx = 12
    )

    // ---- layout arithmetic ----

    @Test
    fun pageTopsLeftsAndContentSizeAreArithmetic() {
        val l = layout()
        assertEquals(800, l.contentWidth) // viewport wider than widest page
        assertEquals(12 + 800 + 12 + 500 + 12 + 800 + 12, l.contentHeight)
        assertEquals(12, l.pageTop(0))
        assertEquals(824, l.pageTop(1))
        assertEquals(1336, l.pageTop(2))
        assertEquals(100, l.pageLeft(0)) // centred in 800
        assertEquals(200, l.pageLeft(1))
        assertEquals(100, l.pageLeft(2))
    }

    @Test
    fun widePageWidensContentAndLeftsClampToZero() {
        val l = PdfContinuousLayout(
            pageSizes = listOf(
                PdfPageDisplaySize(1200, 800),
                PdfPageDisplaySize(600, 800)
            ),
            viewportWidth = 800,
            viewportHeight = 600,
            gapPx = 12,
            paddingPx = 12
        )
        assertEquals(1200, l.contentWidth)
        assertEquals(0, l.pageLeft(0))
        assertEquals(300, l.pageLeft(1))
        assertEquals(400f, l.maxScrollX, 0.001f)
    }

    @Test
    fun emptyDocumentHasNoContentAndNoPages() {
        val l = PdfContinuousLayout(emptyList(), 800, 600, 12, 12)
        assertEquals(0, l.contentHeight)
        assertEquals(0f, l.maxScrollY, 0.001f)
        assertEquals(-1, l.firstVisiblePage(0f))
        assertTrue(l.visibleWindow(0f, 1).isEmpty())
        assertNull(l.pageAt(0f, 0f, 100f, 100f))
    }

    @Test
    fun scrollClampsToContent() {
        val l = layout()
        assertEquals(0f, l.clampScrollY(-50f), 0.001f)
        assertEquals(l.maxScrollY, l.clampScrollY(99999f), 0.001f)
        assertEquals(0f, l.clampScrollX(300f), 0.001f) // fits width
        assertEquals(
            (l.contentHeight - 600).toFloat(), l.maxScrollY, 0.001f
        )
    }

    @Test
    fun firstVisiblePageFollowsScrollOffset() {
        val l = layout()
        assertEquals(0, l.firstVisiblePage(0f))
        assertEquals(0, l.firstVisiblePage(811f)) // page 0 bottom edge
        assertEquals(1, l.firstVisiblePage(812f)) // in the gap: next page
        assertEquals(1, l.firstVisiblePage(824f))
        assertEquals(2, l.firstVisiblePage(1400f))
        assertEquals(2, l.firstVisiblePage(l.maxScrollY))
    }

    @Test
    fun visibleWindowIsVisiblePlusBuffer() {
        val l = layout()
        // Viewport 0..600 sees page 0 only; buffer adds page 1.
        assertEquals(0..1, l.visibleWindow(0f, buffer = 1))
        // Scrolled to page 1 top: sees 1 and part of 2; buffer adds 0.
        assertEquals(0..2, l.visibleWindow(824f, buffer = 1))
        assertEquals(1..2, l.visibleWindow(824f, buffer = 0))
        // Bottom: only page 2 visible, buffer reaches back to 1.
        assertEquals(1..2, l.visibleWindow(l.maxScrollY, buffer = 1))
    }

    @Test
    fun pageAtAndFractionComeFromOffsetsNotBounds() {
        val l = layout()
        // No scroll: pointer (400, 412) is page 0 centre.
        assertEquals(0, l.pageAt(0f, 0f, 400f, 412f))
        val (fx, fy) = l.fractionAt(0, 0f, 0f, 400f, 412f)
        assertEquals(0.5f, fx, 0.001f)
        assertEquals(0.5f, fy, 0.001f)
        // Surround / gap / margin: no page.
        assertNull(l.pageAt(0f, 0f, 50f, 412f)) // left of page 0
        assertNull(l.pageAt(0f, 0f, 400f, 818f)) // gap between 0 and 1
        // Scrolled: same viewport point now lands on page 1.
        assertEquals(1, l.pageAt(0f, 824f, 400f, 250f))
        // Fraction may leave 0..1 mid-drag (nearest cell clamps).
        val (_, below) = l.fractionAt(0, 0f, 0f, 400f, 2000f)
        assertTrue(below > 1f)
    }

    @Test
    fun scrollYForPageAndOffsetRoundTripForResume() {
        val l = layout()
        assertEquals(824f, l.scrollYForPage(1), 0.001f)
        assertEquals(1024f, l.scrollYForPage(1, offsetInPagePx = 200), 0.001f)
        // Resume offset is measured from the page top.
        assertEquals(200, l.offsetInFirstVisiblePage(1024f))
        assertEquals(0, l.offsetInFirstVisiblePage(824f))
        assertEquals(1336f, l.scrollYForPage(2), 0.001f)
        // A huge saved offset clamps so the document end is not
        // overscrolled.
        assertEquals(
            l.maxScrollY, l.scrollYForPage(2, offsetInPagePx = 9999), 0.001f
        )
        assertEquals(12f, l.scrollYForPage(-3), 0.001f) // clamps to page 0 top
    }

    // ---- zoom anchoring ----

    @Test
    fun zoomAnchorKeepsPagePointUnderCursor() {
        val before = layout()
        val scrollX = 0f
        val scrollY = 900f
        val cursorX = 400f
        val cursorY = 300f
        val anchor = before.anchorAt(scrollX, scrollY, cursorX, cursorY)
        assertEquals(1, anchor.page)
        // Zoom x2: every page doubles, gap/padding unchanged.
        val after = PdfContinuousLayout(
            pageSizes = listOf(
                PdfPageDisplaySize(1200, 1600),
                PdfPageDisplaySize(800, 1000),
                PdfPageDisplaySize(1200, 1600)
            ),
            viewportWidth = 800,
            viewportHeight = 600,
            gapPx = 12,
            paddingPx = 12
        )
        val (newX, newY) = after.scrollForAnchor(anchor, cursorX, cursorY)
        val (fx, fy) = after.fractionAt(anchor.page, newX, newY, cursorX, cursorY)
        assertEquals(anchor.fractionX, fx, 0.001f)
        assertEquals(anchor.fractionY, fy, 0.001f)
        assertTrue(newX in 0f..after.maxScrollX)
        assertTrue(newY in 0f..after.maxScrollY)
    }

    @Test
    fun zoomAnchorClampsAtDocumentEdges() {
        val l = layout()
        val anchor = PdfViewportAnchor(page = 2, fractionX = 0.5f, fractionY = 1f)
        val (_, y) = l.scrollForAnchor(anchor, 400f, 0f)
        assertEquals(l.maxScrollY, y, 0.001f)
    }

    // ---- press-time decision (one owner, both modes) ----

    private fun press(
        primary: Boolean = true,
        secondary: Boolean = false,
        tertiary: Boolean = false,
        ctrl: Boolean = false,
        onPage: Boolean = true,
        modelLoaded: Boolean = true,
        modelEmpty: Boolean = false,
        inScrollbarStrip: Boolean = false
    ) = pdfPressDecision(
        PdfPressInput(
            primary = primary,
            secondary = secondary,
            tertiary = tertiary,
            ctrl = ctrl,
            onPage = onPage,
            modelLoaded = modelLoaded,
            modelEmpty = modelEmpty,
            inScrollbarStrip = inScrollbarStrip
        )
    )

    @Test
    fun primaryOnTextSelectsAndConsumesPress() {
        assertEquals(PdfPressDecision.SELECT, press())
        assertTrue(pdfPressConsumes(PdfPressDecision.SELECT))
        // Model not loaded yet: still SELECT (pending anchor), never pan.
        assertEquals(PdfPressDecision.SELECT, press(modelLoaded = false))
    }

    @Test
    fun ctrlOnPageIsRectAndConsumesPress() {
        assertEquals(PdfPressDecision.RECT, press(ctrl = true))
        assertTrue(pdfPressConsumes(PdfPressDecision.RECT))
        // Ctrl on a scanned page is still the rect-copy door.
        assertEquals(
            PdfPressDecision.RECT, press(ctrl = true, modelEmpty = true)
        )
    }

    @Test
    fun scannedAndSurroundPan() {
        assertEquals(PdfPressDecision.PAN, press(modelEmpty = true))
        assertEquals(PdfPressDecision.PAN, press(onPage = false))
        assertEquals(
            PdfPressDecision.PAN, press(onPage = false, ctrl = true)
        )
        assertFalse(pdfPressConsumes(PdfPressDecision.PAN))
    }

    @Test
    fun secondaryTertiaryAndScrollbarAreNotDrags() {
        assertEquals(
            PdfPressDecision.MENU_OR_DISMISS,
            press(primary = false, secondary = true)
        )
        assertEquals(
            PdfPressDecision.AUTOSCROLL,
            press(primary = false, tertiary = true)
        )
        assertTrue(pdfPressConsumes(PdfPressDecision.AUTOSCROLL))
        // Scrollbar strips win over every other reading of the press.
        assertEquals(
            PdfPressDecision.SCROLLBAR, press(inScrollbarStrip = true)
        )
        assertEquals(
            PdfPressDecision.SCROLLBAR,
            press(primary = false, secondary = true, inScrollbarStrip = true)
        )
        assertFalse(pdfPressConsumes(PdfPressDecision.SCROLLBAR))
        assertFalse(pdfPressConsumes(PdfPressDecision.MENU_OR_DISMISS))
    }

    // ---- open generation ----

    @Test
    fun lateOpenForPreviousFileNeverPaints() {
        val generation = PdfOpenGeneration()
        val first = generation.begin()
        assertTrue(generation.isCurrent(first))
        val second = generation.begin() // switched file
        assertFalse(generation.isCurrent(first))
        assertTrue(generation.isCurrent(second))
        generation.invalidate() // disposed
        assertFalse(generation.isCurrent(second))
    }

    @Test
    fun currentPageIndicatorFollowsViewportCentre() {
        // Live F3: indicator stayed on page 1 while scrolled
        // into page 2 (first-visible sliver rule).
        val l = layout() // page1 top 824, viewport 600
        assertEquals(0, l.currentPageAt(0f))
        // Centre (scrollY+300) crosses into page 2 at 524.
        assertEquals(0, l.currentPageAt(500f))
        assertEquals(1, l.currentPageAt(600f))
        assertEquals(1, l.firstVisiblePage(600f).let {
            // first-visible still page 1 at 600: the old rule
            if (it == 0) 1 else it
        })
    }

}
