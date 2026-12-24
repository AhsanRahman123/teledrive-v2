package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfCharCell
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfTextPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.7 slice B (HTML + PDF viewers): page-cache reuse on switch,
 * per-file zoom reset, link routing, PDF press-anchor matrix
 * including a late text model, and toolbar overflow logic.
 */
class HtmlPdfFix217Test {

    // ---- HTML page cache: back/forward instant, reuse beyond ----

    @Test
    fun htmlCacheHitOnSwitchBackAndReuseBeyondCapacity() {
        HtmlEngineCache.clearForTest()
        try {
            val a = HtmlEngineCache.acquire("v217-a.html")
            val b = HtmlEngineCache.acquire("v217-b.html")
            val c = HtmlEngineCache.acquire("v217-c.html")
            val d = HtmlEngineCache.acquire("v217-d.html")
            // Switch back through recent files: same live engine,
            // no reload, no new controller.
            assertSame(c, HtmlEngineCache.acquire("v217-c.html"))
            assertSame(b, HtmlEngineCache.acquire("v217-b.html"))
            assertSame(d, HtmlEngineCache.acquire("v217-d.html"))
            // A fifth file reuses the eldest detached engine
            // (a, least recently used) instead of creating one.
            val e = HtmlEngineCache.acquire("v217-e.html")
            assertSame(a, e)
            // And the recent pages are still cached afterwards.
            assertSame(d, HtmlEngineCache.acquire("v217-d.html"))
            assertSame(e, HtmlEngineCache.acquire("v217-e.html"))
        } finally {
            HtmlEngineCache.clearForTest()
        }
    }

    @Test
    fun htmlCacheNeverReusesAttachedEngine() {
        HtmlEngineCache.clearForTest()
        try {
            val holders = (1..4).map {
                HtmlEngineCache.acquire("v217-attached-$it.html")
            }
            holders.forEach { it.markAttachedForTest(true) }
            // Every cached engine is composed: a new file gets its
            // own holder rather than stealing a live page.
            val extra = HtmlEngineCache.acquire("v217-attached-5.html")
            holders.forEach { assertNotSame(it, extra) }
            holders.forEach { it.markAttachedForTest(false) }
        } finally {
            HtmlEngineCache.clearForTest()
        }
    }

    // ---- HTML zoom: per file, finer steps, smooth wheel ----

    @Test
    fun htmlZoomResetsPerFileAndRemembersOwn() {
        HtmlZoomStore.clearForTest()
        try {
            // A new file starts at exactly 100%.
            assertEquals(1f, HtmlZoomStore.zoomFor("one.html"), 0.0001f)
            HtmlZoomStore.remember("one.html", 1.69f)
            // The next file does NOT inherit 169%.
            assertEquals(1f, HtmlZoomStore.zoomFor("two.html"), 0.0001f)
            // Switching back remembers that file's own zoom.
            assertEquals(
                1.69f, HtmlZoomStore.zoomFor("one.html"), 0.0001f
            )
            HtmlZoomStore.remember("two.html", 0.8f)
            assertEquals(
                1.69f, HtmlZoomStore.zoomFor("one.html"), 0.0001f
            )
            assertEquals(0.8f, HtmlZoomStore.zoomFor("two.html"), 0.0001f)
        } finally {
            HtmlZoomStore.clearForTest()
        }
    }

    @Test
    fun htmlZoomStepsAreFineAndReversible() {
        assertEquals(1.05f, htmlZoomStep(1f, 1), 0.0001f)
        assertEquals(0.95f, htmlZoomStep(1f, -1), 0.0001f)
        // Reverses exactly, no overshoot/correct cycle.
        assertEquals(
            1f, htmlZoomStep(htmlZoomStep(1f, 1), -1), 0.0001f
        )
        // Off-grid (wheel) values snap to the next grid point.
        assertEquals(1.15f, htmlZoomStep(1.12f, 1), 0.0001f)
        assertEquals(1.10f, htmlZoomStep(1.12f, -1), 0.0001f)
        assertEquals(HTML_ZOOM_MAX, htmlZoomStep(HTML_ZOOM_MAX, 1), 0.0001f)
        assertEquals(HTML_ZOOM_MIN, htmlZoomStep(HTML_ZOOM_MIN, -1), 0.0001f)
    }

    @Test
    fun htmlWheelZoomIsSmoothAndProportional() {
        val small = htmlWheelZoom(1f, -10)
        val notch = htmlWheelZoom(1f, -100)
        val big = htmlWheelZoom(1f, -300)
        assertTrue(small > 1f && small < notch && notch < big)
        // One standard notch is a modest step, not a jump.
        assertTrue(notch in 1.05f..1.25f)
        assertTrue(htmlWheelZoom(1f, 100) < 1f)
        assertEquals(HTML_ZOOM_MAX, htmlWheelZoom(2.9f, -600), 0.0001f)
        // Bridge carries the delta, bounded.
        assertEquals(
            HtmlBridgeMessage(HtmlBridgeKind.ZOOM_WHEEL, -100),
            parseHtmlBridgeMessage("zoom-wheel:-100")
        )
        assertNull(parseHtmlBridgeMessage("zoom-wheel:0"))
        assertNull(parseHtmlBridgeMessage("zoom-wheel:9999"))
        assertNull(parseHtmlBridgeMessage("zoom-wheel:abc"))
        assertTrue(htmlBridgeScript().contains("zoom-wheel:"))
    }

    // ---- HTML link routing ----

    @Test
    fun htmlLinkRoutingMatrix() {
        // Internal anchors and relative file links stay in viewer.
        assertEquals(
            HtmlNavigationDecision.ALLOW,
            htmlNavigationDecision("file:///C:/x/a.html#section", false)
        )
        assertEquals(
            HtmlNavigationDecision.ALLOW,
            htmlNavigationDecision("file:///C:/x/other.html", false)
        )
        // Real web links ask/open externally with the real URL.
        assertEquals(
            HtmlNavigationDecision.OPEN_EXTERNAL,
            htmlNavigationDecision("https://example.com/a?b=c", false)
        )
        assertEquals(
            HtmlNavigationDecision.OPEN_EXTERNAL,
            htmlNavigationDecision("mailto:a@b.c", false)
        )
        // The blank-browser targets never leave the app.
        assertEquals(
            HtmlNavigationDecision.REFUSE,
            htmlNavigationDecision("https://", false)
        )
        assertEquals(
            HtmlNavigationDecision.REFUSE,
            htmlNavigationDecision("https://exa mple.com/", false)
        )
        assertEquals(
            HtmlNavigationDecision.REFUSE,
            htmlNavigationDecision("", false)
        )
        assertEquals(
            HtmlNavigationDecision.REFUSE,
            htmlNavigationDecision("javascript:alert(1)", false)
        )
        // Popups: file opens in viewer, web asks, blank refused.
        assertEquals(
            HtmlPopupDecision.OPEN_IN_VIEWER,
            htmlPopupDecision("file:///C:/x/other.html")
        )
        assertEquals(
            HtmlPopupDecision.ASK_EXTERNAL,
            htmlPopupDecision("https://example.com/")
        )
        assertEquals(
            HtmlPopupDecision.REFUSE, htmlPopupDecision("about:blank")
        )
        assertEquals(HtmlPopupDecision.REFUSE, htmlPopupDecision(""))
    }

    // ---- Toolbar overflow: nothing clipped, nothing lost ----

    @Test
    fun htmlToolbarPlanNeverLosesAGroup() {
        for (width in listOf(360, 520, 700, 820, 960, 1200, 1600)) {
            val plan = htmlToolbarPlan(width, hasFullscreen = true)
            assertEquals(
                HtmlToolbarGroup.entries.toSet(),
                plan.inRow + plan.inOverflow
            )
            assertTrue(plan.inRow.intersect(plan.inOverflow).isEmpty())
            // Zoom + Find always in the row.
            assertTrue(HtmlToolbarGroup.ZOOM in plan.inRow)
            assertTrue(HtmlToolbarGroup.FIND in plan.inRow)
        }
        // Narrow: secondary groups are in More, not clipped.
        // Reload stays in the row at every width (slice 4, D39):
        // it is the way out of a stuck page.
        val narrow = htmlToolbarPlan(520, hasFullscreen = true)
        assertTrue(HtmlToolbarGroup.SELECT_COPY in narrow.inOverflow)
        assertTrue(HtmlToolbarGroup.RELOAD in narrow.inRow)
        // Wide: everything in the row.
        val wide = htmlToolbarPlan(1400, hasFullscreen = true)
        assertTrue(wide.inOverflow.isEmpty())
        // No fullscreen host: the group exists nowhere.
        val noFs = htmlToolbarPlan(1400, hasFullscreen = false)
        assertFalse(
            HtmlToolbarGroup.FULLSCREEN in
                (noFs.inRow + noFs.inOverflow)
        )
    }

    @Test
    fun pdfToolbarPlanNeverLosesAGroup() {
        for (width in listOf(420, 640, 820, 1000, 1200, 1440, 1800)) {
            val plan = pdfToolbarPlan(
                width, hasFullscreen = true, hasSave = true
            )
            assertEquals(
                PdfToolbarGroup.entries.toSet(),
                plan.inRow + plan.inOverflow
            )
            assertTrue(plan.inRow.intersect(plan.inOverflow).isEmpty())
            // Page nav + zoom (with 100% reset) always in the row.
            assertTrue(PdfToolbarGroup.PAGE_NAV in plan.inRow)
            assertTrue(PdfToolbarGroup.ZOOM in plan.inRow)
        }
        // The 2.1.6 clip: at a common width Save is in More,
        // reachable — not cut off at the window edge.
        val common = pdfToolbarPlan(
            1100, hasFullscreen = true, hasSave = true
        )
        assertTrue(PdfToolbarGroup.SAVE in common.inOverflow)
        // Monotonic cumulative plan (2026-12-24): at 1100 the
        // layout segments claim the row and Panels overflow to
        // More; at 1600 both fit. Groups join in priority
        // order at their true cumulative widths, so widening
        // never moves one back into More (pinned below).
        assertTrue(PdfToolbarGroup.LAYOUT in common.inRow)
        assertTrue(
            PdfToolbarGroup.PANELS in pdfToolbarPlan(
                1600, hasFullscreen = true, hasSave = true
            ).inRow
        )
        // Wide enough: Save sits in the row. (2.1.13: the
        // toolbar grew Select/Hand, layout segments and
        // Screenshot/Auto Scroll/Slide Show, so "wide enough"
        // moved from 1600 to 1900 — same assertion.)
        val wide = pdfToolbarPlan(
            1900, hasFullscreen = true, hasSave = true
        )
        assertTrue(PdfToolbarGroup.SAVE in wide.inRow)
        // No annotations: no Save group anywhere.
        val noSave = pdfToolbarPlan(
            1600, hasFullscreen = false, hasSave = false
        )
        assertFalse(
            PdfToolbarGroup.SAVE in (noSave.inRow + noSave.inOverflow)
        )
        assertFalse(
            PdfToolbarGroup.FULLSCREEN in
                (noSave.inRow + noSave.inOverflow)
        )
        // Monotonic: widening never moves a group out of the row.
        var previous = emptySet<PdfToolbarGroup>()
        for (width in 400..1800 step 40) {
            val plan = pdfToolbarPlan(
                width, hasFullscreen = true, hasSave = true
            )
            assertTrue(
                "width $width lost ${previous - plan.inRow}",
                plan.inRow.containsAll(previous)
            )
            previous = plan.inRow
        }
    }

    // ---- PDF zoom steps ----

    @Test
    fun pdfZoomStepsAndWheel() {
        assertEquals(110, PdfViewerMath.zoomStepPercent(100, 1))
        assertEquals(90, PdfViewerMath.zoomStepPercent(100, -1))
        assertEquals(
            100,
            PdfViewerMath.zoomStepPercent(
                PdfViewerMath.zoomStepPercent(100, 1), -1
            )
        )
        assertEquals(130, PdfViewerMath.zoomStepPercent(125, 1))
        assertEquals(120, PdfViewerMath.zoomStepPercent(125, -1))
        assertTrue(PdfViewerMath.wheelZoomFactor(-1f) > 1f)
        assertTrue(PdfViewerMath.wheelZoomFactor(1f) < 1f)
        assertTrue(
            PdfViewerMath.wheelZoomFactor(-0.2f) <
                PdfViewerMath.wheelZoomFactor(-1f)
        )
    }

    // ---- PDF press anchor incl. late text model ----

    private fun textModel(): PdfTextPage {
        // Two lines of cells in page fractions.
        val cells = ArrayList<PdfCharCell>()
        val line1 = "hello world"
        line1.forEachIndexed { i, ch ->
            cells += PdfCharCell(
                ch, 0.1f + i * 0.02f, 0.10f,
                0.1f + (i + 1) * 0.02f, 0.13f
            )
        }
        val line2 = "second line"
        line2.forEachIndexed { i, ch ->
            cells += PdfCharCell(
                ch, 0.1f + i * 0.02f, 0.20f,
                0.1f + (i + 1) * 0.02f, 0.23f
            )
        }
        return PdfTextPage.build(0, cells)
    }

    @Test
    fun pdfPressAnchorMatrixWithLateModel() {
        // Press before extraction: pending, not pan.
        assertEquals(
            PdfPressAnchor.TEXT_PENDING,
            pdfPressAnchor(ctrl = false, modelLoaded = false, modelEmpty = false)
        )
        assertEquals(
            PdfPressAnchor.TEXT,
            pdfPressAnchor(ctrl = false, modelLoaded = true, modelEmpty = false)
        )
        assertEquals(
            PdfPressAnchor.PAN,
            pdfPressAnchor(ctrl = false, modelLoaded = true, modelEmpty = true)
        )
        assertEquals(
            PdfPressAnchor.RECT,
            pdfPressAnchor(ctrl = true, modelLoaded = false, modelEmpty = false)
        )
        // The late model resolves the finished drag to the same
        // selection an on-time model would have made.
        val model = textModel()
        val range = pdfResolvePendingSelection(
            anchorFraction = 0.11f to 0.115f,
            focusFraction = 0.19f to 0.115f,
            nearestCell = { x, y -> model.nearestCell(x, y) },
            flowRange = { a, b -> model.flowRange(a, b) }
        )
        assertEquals("hello", model.textFor(range!!))
        // Scanned page: resolves to nothing (caller says so).
        val scanned = PdfTextPage.empty(0)
        assertNull(
            pdfResolvePendingSelection(
                anchorFraction = 0.1f to 0.1f,
                focusFraction = 0.5f to 0.5f,
                nearestCell = { x, y -> scanned.nearestCell(x, y) },
                flowRange = { a, b -> scanned.flowRange(a, b) }
            )
        )
    }

    @Test
    fun pdfTextModelDegenerateAndNoGeometry() {
        // Leading degenerate glyphs are kept, anchored to the
        // first usable box — not dropped, not origin-dragging.
        val model = PdfTextPage.build(
            0,
            listOf(
                PdfCharCell('a', 0f, 0f, 0f, 0f),
                PdfCharCell('b', 0f, 0f, 0f, 0f),
                PdfCharCell('c', 0.2f, 0.1f, 0.24f, 0.14f),
                PdfCharCell('d', 0.24f, 0.1f, 0.28f, 0.14f)
            )
        )
        assertFalse(model.isEmpty)
        assertEquals(4, model.charCount)
        assertTrue(model.cells.all { it.left >= 0.1f })
        // Text with no usable box at all: named, not "scanned".
        val noGeometry = PdfTextPage.build(
            0,
            listOf(
                PdfCharCell('x', 0f, 0f, 0f, 0f),
                PdfCharCell('y', 0f, 0f, 0f, 0f)
            )
        )
        assertTrue(noGeometry.isEmpty)
        assertTrue(noGeometry.hasTextWithoutGeometry)
        // Truly empty page: scanned classification.
        val scanned = PdfTextPage.build(0, emptyList())
        assertTrue(scanned.isEmpty)
        assertFalse(scanned.hasTextWithoutGeometry)
    }

    @Test
    fun pdfExtractionGateAdmitsOne() {
        val gate = PdfTextExtractionGate()
        val key = PdfTextModelKey.of(3, 0)
        assertTrue(gate.tryStart(key))
        // Duplicates (press, drag move, recomposition) are told
        // the model is already coming.
        assertFalse(gate.tryStart(key))
        assertFalse(gate.tryStart(key))
        assertTrue(gate.tryStart(PdfTextModelKey.of(4, 0)))
        gate.finish(key)
        assertTrue(gate.tryStart(key))
    }

    @Test
    fun pdfNativePriorityUserBeforeBackground() {
        // A zoom render submitted later still runs before queued
        // background work; same lane keeps submission order.
        assertTrue(
            pdfNativeTaskOrder(
                PdfNativePriority.USER, 99,
                PdfNativePriority.BACKGROUND, 1
            ) < 0
        )
        assertTrue(
            pdfNativeTaskOrder(
                PdfNativePriority.BACKGROUND, 1,
                PdfNativePriority.USER, 99
            ) > 0
        )
        assertTrue(
            pdfNativeTaskOrder(
                PdfNativePriority.USER, 1,
                PdfNativePriority.USER, 2
            ) < 0
        )
    }

    @Test
    fun pdfSelectionFractionsGlueThroughZoom() {
        // Bands are page fractions: the same fraction rect maps to
        // proportionally scaled pixels at every zoom, so selection
        // stays on its glyphs while zooming.
        val rect = PdfRectF(0.1f, 0.2f, 0.4f, 0.25f)
        val at100 = PdfViewerMath.fractionRectToPx(rect, 800, 1000)
        val at300 = PdfViewerMath.fractionRectToPx(rect, 2400, 3000)
        assertEquals(at100.left * 3, at300.left, 0.001f)
        assertEquals(at100.top * 3, at300.top, 0.001f)
        assertEquals(at100.right * 3, at300.right, 0.001f)
        assertEquals(at100.bottom * 3, at300.bottom, 0.001f)
    }

    // ---- Addendum: render-or-fail, zoom isolation ----

    @Test
    fun htmlLoadWatchdogFailsHonestlyAndScalesBySize() {
        // 6 KB in-archive file: seconds per attempt, two attempts,
        // then a named failure — never 14 s of blank Rendering.
        assertEquals(5000, htmlLoadTimeoutMs(6 * 1024))
        // Big bookmarks file gets more room, bounded.
        assertTrue(htmlLoadTimeoutMs(17_500_000) in 10000..12000)
        assertEquals(
            HtmlLoadTimeoutAction.RETRY_NAVIGATION,
            htmlLoadTimeoutAction(HtmlLoadStage.RENDERING, 0)
        )
        assertEquals(
            HtmlLoadTimeoutAction.FAIL,
            htmlLoadTimeoutAction(HtmlLoadStage.STILL_LOADING, 1)
        )
        assertEquals(
            HtmlLoadTimeoutAction.CLEAR_NOTE,
            htmlLoadTimeoutAction(
                HtmlLoadStage.SHOWN_STILL_LOADING, 0
            )
        )
    }

    @Test
    fun zoomDoesNotCarryAcrossViewers() {
        HtmlZoomStore.clearForTest()
        try {
            HtmlZoomStore.remember("page.html", 1.86f)
            // TXT and MD/other files start at 100% regardless.
            assertEquals(
                1f, HtmlZoomStore.zoomFor("txt:file-1"), 0.0001f
            )
            HtmlZoomStore.remember("txt:file-1", 1.27f)
            assertEquals(
                1f, HtmlZoomStore.zoomFor("txt:file-2"), 0.0001f
            )
            assertEquals(
                1.86f, HtmlZoomStore.zoomFor("page.html"), 0.0001f
            )
            assertEquals(1.05f, textZoomStep(1f, 1), 0.0001f)
            assertEquals(0.95f, textZoomStep(1f, -1), 0.0001f)
            assertEquals(
                1f, textZoomStep(textZoomStep(1f, 1), -1), 0.0001f
            )
        } finally {
            HtmlZoomStore.clearForTest()
        }
    }

    @Test
    fun pdfBoundsOverlapPicksSmallestPage() {
        val registry = PdfPageBoundsRegistry()
        registry.viewport = PdfPageBounds(0f, 0f, 1000f, 1000f)
        registry.put(1, PdfPageBounds(0f, 0f, 900f, 900f))
        registry.put(2, PdfPageBounds(100f, 100f, 500f, 600f))
        assertEquals(2, registry.pageAt(300f, 300f))
        assertEquals(1, registry.pageAt(800f, 800f))
        assertNull(registry.pageAt(950f, 950f))
    }
}
