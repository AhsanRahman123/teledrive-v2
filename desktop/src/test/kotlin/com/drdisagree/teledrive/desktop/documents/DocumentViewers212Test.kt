package com.drdisagree.teledrive.desktop.documents

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.12 document-viewer round: pure rules behind the HTML
 * watchdog bounds, PDF resume/first-open/open-error decisions,
 * underlay retirement, and the TXT/MD keyboard + Markdown
 * offset mapping. Windows proof still owns the native surfaces.
 */
class DocumentViewers212Test {

    // ---- HTML ----

    @Test
    fun `queued navigation watchdog rearms three times then fails`() {
        assertEquals(
            HtmlQueuedWatchdogAction.REARM,
            htmlQueuedWatchdogAction(0)
        )
        assertEquals(
            HtmlQueuedWatchdogAction.REARM,
            htmlQueuedWatchdogAction(2)
        )
        assertEquals(
            HtmlQueuedWatchdogAction.FAIL,
            htmlQueuedWatchdogAction(3)
        )
        assertEquals(
            HtmlQueuedWatchdogAction.FAIL,
            htmlQueuedWatchdogAction(10)
        )
    }

    @Test
    fun `stand-down watchdog stands up only with no overlay`() {
        assertEquals(
            HtmlStandDownAction.STAND_UP,
            htmlStandDownAction(15_000L, false, true, false)
        )
        assertEquals(
            HtmlStandDownAction.REARM,
            htmlStandDownAction(60_000L, true, true, false)
        )
        assertEquals(
            HtmlStandDownAction.REARM,
            htmlStandDownAction(5_000L, false, true, false)
        )
        assertEquals(
            HtmlStandDownAction.NO_OP,
            htmlStandDownAction(60_000L, false, false, false)
        )
        assertEquals(
            HtmlStandDownAction.NO_OP,
            htmlStandDownAction(60_000L, false, true, true)
        )
    }

    @Test
    fun `reload decision names the no-component path`() {
        assertEquals(
            HtmlReloadResult.NO_COMPONENT,
            htmlReloadDecision(false, true, false, false, false)
        )
        assertEquals(
            HtmlReloadResult.NOT_ATTACHED,
            htmlReloadDecision(true, false, false, true, true)
        )
        assertEquals(
            HtmlReloadResult.RELOADED,
            htmlReloadDecision(true, true, false, true, true)
        )
        // Painted but stood down: renavigate, never reload into
        // the hidden peer.
        assertEquals(
            HtmlReloadResult.RENAVIGATED,
            htmlReloadDecision(true, true, false, false, true)
        )
        assertEquals(
            HtmlReloadResult.RENAVIGATED,
            htmlReloadDecision(true, true, false, true, false)
        )
    }

    @Test
    fun `viewer key prefers file id over path`() {
        assertEquals("id:abc", htmlViewerKey("abc", "C:/x/a.html"))
        assertEquals(
            "path:C:/x/a.html", htmlViewerKey(null, "C:/x/a.html")
        )
        assertEquals(
            "path:C:/x/a.html", htmlViewerKey(" ", "C:/x/a.html")
        )
        // Same file, new cache path: same key, same zoom.
        HtmlZoomStore.clearForTest()
        HtmlZoomStore.remember(htmlViewerKey("abc", "C:/old.html"), 1.5f)
        assertEquals(
            1.5f,
            HtmlZoomStore.zoomFor(htmlViewerKey("abc", "D:/new.html")),
            0.001f
        )
        HtmlZoomStore.clearForTest()
    }

    // ---- PDF ----

    @Test
    fun `first open fits, saved choice wins`() {
        assertEquals(
            PdfFitMode.WIDTH,
            pdfFirstOpenFitMode(false, PdfFitMode.ACTUAL, true)
        )
        assertEquals(
            PdfFitMode.PAGE,
            pdfFirstOpenFitMode(false, PdfFitMode.ACTUAL, false)
        )
        assertEquals(
            PdfFitMode.ACTUAL,
            pdfFirstOpenFitMode(true, PdfFitMode.ACTUAL, true)
        )
        assertEquals(
            PdfFitMode.CUSTOM,
            pdfFirstOpenFitMode(true, PdfFitMode.CUSTOM, false)
        )
    }

    @Test
    fun `resume snapshot round trips across zoom`() {
        val layout = PdfContinuousLayout(
            pageSizes = listOf(
                PdfPageDisplaySize(600, 800),
                PdfPageDisplaySize(600, 800),
                PdfPageDisplaySize(600, 800)
            ),
            viewportWidth = 800,
            viewportHeight = 600,
            gapPx = 12,
            paddingPx = 12
        )
        // Resting halfway into page 1 (index 1).
        val scrollY = layout.pageTop(1) + 400f
        val snapshot = layout.resumeSnapshot(scrollY)
        assertEquals(1, snapshot.firstVisiblePage)
        assertEquals(0.5f, snapshot.offsetFraction, 0.001f)
        assertEquals(
            scrollY, layout.scrollYForResume(snapshot), 0.5f
        )
        // Same snapshot at double zoom lands at the same place
        // in the page, not the same pixel offset.
        val zoomed = PdfContinuousLayout(
            pageSizes = listOf(
                PdfPageDisplaySize(1200, 1600),
                PdfPageDisplaySize(1200, 1600),
                PdfPageDisplaySize(1200, 1600)
            ),
            viewportWidth = 800,
            viewportHeight = 600,
            gapPx = 12,
            paddingPx = 12
        )
        val zoomedY = zoomed.scrollYForResume(snapshot)
        assertEquals(
            zoomed.pageTop(1) + 800f, zoomedY, 0.5f
        )
        assertEquals(
            snapshot, zoomed.resumeSnapshot(zoomedY)
        )
    }

    @Test
    fun `open errors are named by last error code`() {
        assertEquals(
            PdfOpenErrorKind.PASSWORD,
            pdfOpenErrorFor(4, true, 1000).kind
        )
        assertEquals(
            PdfOpenErrorKind.PASSWORD,
            pdfOpenErrorFor(5, true, 1000).kind
        )
        assertEquals(
            PdfOpenErrorKind.CORRUPT,
            pdfOpenErrorFor(3, true, 1000).kind
        )
        assertEquals(
            PdfOpenErrorKind.MISSING_FILE,
            pdfOpenErrorFor(2, true, 1000).kind
        )
        assertEquals(
            PdfOpenErrorKind.MISSING_FILE,
            pdfOpenErrorFor(0, false, 0).kind
        )
        assertEquals(
            PdfOpenErrorKind.EMPTY_FILE,
            pdfOpenErrorFor(0, true, 0).kind
        )
        assertTrue(
            pdfOpenErrorFor(4, true, 1000).message
                .contains("password", ignoreCase = true)
        )
    }

    @Test
    fun `fetched size verdict catches truncation`() {
        assertEquals(
            PdfFetchedSizeVerdict.OK,
            pdfFetchedSizeVerdict(1000, 1000)
        )
        assertEquals(
            PdfFetchedSizeVerdict.INCOMPLETE,
            pdfFetchedSizeVerdict(38_600_000, 12_000_000)
        )
        assertEquals(
            PdfFetchedSizeVerdict.UNKNOWN_EXPECTED,
            pdfFetchedSizeVerdict(0, 1000)
        )
        assertEquals(
            PdfFetchedSizeVerdict.LARGER_THAN_EXPECTED,
            pdfFetchedSizeVerdict(1000, 2000)
        )
    }

    @Test
    fun `opening stage text grows honest with wait`() {
        assertTrue(
            pdfOpeningStageText("a.pdf", 100L, 0L)
                .startsWith("Opening a.pdf")
        )
        assertTrue(
            pdfOpeningStageText("a.pdf", 20_000L, 0L)
                .contains("longer than usual")
        )
    }

    @Test
    fun `underlay tile rect preserves page fractions`() {
        val tile = PdfGeometry.PdfTile(512, 256, 512, 512)
        val rect = pdfUnderlayTileRect(tile, 1024, 1024, 2048, 2048)
        assertEquals(PdfIntRect(1024, 512, 2048, 1536), rect)
        // Zoom out: same fractions, smaller box.
        val small = pdfUnderlayTileRect(tile, 1024, 1024, 512, 512)
        assertEquals(PdfIntRect(256, 128, 512, 384), small)
    }

    @Test
    fun `underlay retires per tile as exact tiles land`() {
        val geometry = PdfTileGeometry(
            documentKey = "doc",
            pageIndex = 0,
            displayWidth = 1024,
            displayHeight = 1024,
            rotationQuarter = 0,
            annotations = true
        )
        val left = PdfGeometry.PdfTile(0, 0, 512, 1024)
        val right = PdfGeometry.PdfTile(512, 0, 512, 1024)
        val underlay = mapOf(left to "L", right to "R")
        // Exact left half landed at the same size: left retires.
        val needed = pdfUnderlayTilesStillNeeded(
            underlay, geometry, 1024, 1024,
            listOf(PdfGeometry.PdfTile(0, 0, 512, 1024))
        )
        assertEquals(mapOf(right to "R"), needed)
        // Nothing landed: everything stays.
        assertEquals(
            underlay,
            pdfUnderlayTilesStillNeeded(
                underlay, geometry, 1024, 1024, emptyList()
            )
        )
        // Partial cover does not retire.
        assertEquals(
            underlay,
            pdfUnderlayTilesStillNeeded(
                underlay, geometry, 1024, 1024,
                listOf(PdfGeometry.PdfTile(0, 0, 256, 1024))
            )
        )
    }

    @Test
    fun `int rect intersection is strict`() {
        val a = PdfIntRect(0, 0, 100, 100)
        assertTrue(a.intersects(PdfIntRect(50, 50, 150, 150)))
        assertEquals(
            false, a.intersects(PdfIntRect(100, 0, 200, 100))
        )
    }

    // ---- TXT / MD ----

    @Test
    fun `typing in find keeps every key except escape`() {
        for (key in listOf("W", "E", "A", "C", "Home")) {
            assertNull(
                textViewerKeyAction(
                    key, ctrl = key == "A" || key == "C",
                    findOpen = true,
                    textInputFocused = true,
                    selectAllActive = true
                )
            )
        }
        assertEquals(
            TextViewerKeyAction.CLOSE_FIND,
            textViewerKeyAction(
                "Escape", false, true, true, false
            )
        )
    }

    @Test
    fun `viewer keys select copy zoom and scroll`() {
        fun action(
            key: String,
            ctrl: Boolean = false,
            findOpen: Boolean = false,
            selectAll: Boolean = false
        ) = textViewerKeyAction(
            key, ctrl, findOpen, false, selectAll
        )
        assertEquals(
            TextViewerKeyAction.SELECT_ALL, action("A", true)
        )
        assertEquals(
            TextViewerKeyAction.COPY_ALL,
            action("C", true, selectAll = true)
        )
        // Native drag selection owns Ctrl+C otherwise.
        assertNull(action("C", true))
        assertEquals(
            TextViewerKeyAction.OPEN_FIND, action("F", true)
        )
        assertEquals(
            TextViewerKeyAction.ZOOM_IN, action("Plus", true)
        )
        assertEquals(
            TextViewerKeyAction.ZOOM_OUT, action("Minus", true)
        )
        assertEquals(
            TextViewerKeyAction.ZOOM_RESET, action("Zero", true)
        )
        assertEquals(
            TextViewerKeyAction.SCROLL_TOP, action("Home")
        )
        assertEquals(
            TextViewerKeyAction.SCROLL_BOTTOM, action("End")
        )
        assertEquals(
            TextViewerKeyAction.PAGE_DOWN, action("PageDown")
        )
        assertEquals(
            TextViewerKeyAction.LINE_UP, action("DirectionUp")
        )
        // W/E are never ours: the shell switch route owns them.
        assertNull(action("W"))
        assertNull(action("E"))
        // Esc ladder: find first, then select-all, then shell.
        assertEquals(
            TextViewerKeyAction.CLOSE_FIND,
            action("Escape", findOpen = true, selectAll = true)
        )
        assertEquals(
            TextViewerKeyAction.CLEAR_SELECT_ALL,
            action("Escape", selectAll = true)
        )
        assertNull(action("Escape"))
    }

    @Test
    fun `markdown renders one text with find mapping`() {
        val source = "# Title here\n" +
            "Some **bold** and [a link](https://example.com) text\n" +
            "- bullet item\n" +
            "> quoted words"
        val rendered = buildMarkdownDocument(
            text = source,
            linkColor = Color.Blue,
            quoteColor = Color.Gray,
            headingSizes = listOf(24.sp, 20.sp, 16.sp),
            onOpenUrl = {}
        )
        val plain = rendered.annotated.text
        assertTrue(plain.contains("Title here"))
        assertTrue(!plain.contains("# Title"))
        assertTrue(plain.contains("bold"))
        assertTrue(!plain.contains("**"))
        assertTrue(plain.contains("a link"))
        assertTrue(!plain.contains("example.com"))
        assertTrue(plain.contains("bullet item"))
        assertTrue(plain.contains("quoted words"))
        // Find on the source highlights the rendered match.
        val match = textFindMatches(source, "quoted").single()
        val range = renderedRangeForRaw(
            rendered.rawToRendered, match
        )!!
        assertEquals("quoted", plain.substring(range))
        val boldMatch = textFindMatches(source, "bold").single()
        val boldRange = renderedRangeForRaw(
            rendered.rawToRendered, boldMatch
        )!!
        assertEquals("bold", plain.substring(boldRange))
        // A match inside stripped markers maps to nothing.
        val marker = textFindMatches(source, "##").firstOrNull()
        if (marker != null) {
            assertNull(
                renderedRangeForRaw(rendered.rawToRendered, marker)
            )
        }
    }

    @Test
    fun `rendered range identity for plain text`() {
        assertEquals(3..5, renderedRangeForRaw(null, 3..5))
    }
}
