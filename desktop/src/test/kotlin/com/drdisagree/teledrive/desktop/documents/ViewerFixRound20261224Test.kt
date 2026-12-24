package com.drdisagree.teledrive.desktop.documents

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2026-12-24 fix round (slice B): the exact sequences from
 * Pranto's 2.1.13 recordings, as executable logic tests —
 * zoom stepping on reopen, layout-switch percent jump,
 * Single+Continuous both lit, screenshot arm stealing the
 * Hand drag, Double+Continuous right-page selection,
 * indicator flip-flop, stale tile set blank/ghost, toolbar
 * group lost when the window widens, HTML blank-on-return /
 * stuck Page-paused / watchdog reset under rapid switching.
 */
class ViewerFixRound20261224Test {

    // ---- PDF zoom single truth ----

    @Test
    fun savedFitTimesStaleZoomNormalisesToFitAlone() {
        // Saved pair fit=PAGE zoom=1.73 restored as fit x zoom
        // was a percent nobody chose.
        assertEquals(
            1f, PdfGear213.normalizedZoom(PdfFitMode.PAGE, 1.73f)
        )
        assertEquals(
            1f, PdfGear213.normalizedZoom(PdfFitMode.WIDTH, 0.57f)
        )
        assertEquals(
            1.73f,
            PdfGear213.normalizedZoom(PdfFitMode.CUSTOM, 1.73f)
        )
        assertEquals(
            1f, PdfGear213.normalizedZoom(PdfFitMode.ACTUAL, 2f)
        )
    }

    @Test
    fun percentHiddenUntilViewportAndPageSizeKnown() {
        // Zero-viewport first frame showed zoom*100, then the
        // measured viewport, then census sizes: 57->152->190.
        assertNull(
            PdfGear213.displayPercent(
                PdfFitMode.WIDTH, 1f, scale = 2f, dpiScale = 1.33f,
                viewportKnown = false, pageSizeKnown = true
            )
        )
        assertNull(
            PdfGear213.displayPercent(
                PdfFitMode.PAGE, 1f, scale = 2f, dpiScale = 1.33f,
                viewportKnown = true, pageSizeKnown = false
            )
        )
        assertEquals(
            150,
            PdfGear213.displayPercent(
                PdfFitMode.WIDTH, 1f, scale = 2f, dpiScale = 1.33f,
                viewportKnown = true, pageSizeKnown = true
            )
        )
        // CUSTOM / ACTUAL percents are knowable immediately and
        // never step while the viewport settles.
        assertEquals(
            173,
            PdfGear213.displayPercent(
                PdfFitMode.CUSTOM, 1.73f, scale = 9f,
                dpiScale = 1.33f,
                viewportKnown = false, pageSizeKnown = false
            )
        )
        assertEquals(
            100,
            PdfGear213.displayPercent(
                PdfFitMode.ACTUAL, 1f, scale = 9f,
                dpiScale = 1.33f,
                viewportKnown = false, pageSizeKnown = false
            )
        )
    }

    @Test
    fun exactlyOneLayoutSegmentLitForEveryChoice() {
        for (current in PdfLayoutChoice.entries) {
            val lit = PdfLayoutChoice.entries.filter { segment ->
                PdfGear213.layoutSegmentSelected(current, segment)
            }
            assertEquals(
                "exactly one lit for $current", listOf(current), lit
            )
            // Round-trip: the lit segment is the state the
            // viewer is actually in (menu and segments agree).
            val (continuous, spread, double) =
                PdfGear213.layoutStateFor(current)
            assertEquals(
                current,
                PdfGear213.layoutChoice(continuous, spread, double)
            )
        }
    }

    // ---- PDF press routing ----

    private fun press(
        handPan: Boolean = false,
        spaceHeld: Boolean = false,
        screenshotArmed: Boolean = false,
        ctrl: Boolean = false,
        onPage: Boolean = true
    ) = pdfPressDecision(
        PdfPressInput(
            primary = true, secondary = false, tertiary = false,
            ctrl = ctrl, onPage = onPage,
            modelLoaded = true, modelEmpty = false,
            inScrollbarStrip = false,
            handPan = handPan, spaceHeld = spaceHeld,
            screenshotArmed = screenshotArmed
        )
    )

    @Test
    fun handAndSpaceWinOverLeftoverScreenshotArm() {
        assertEquals(
            PdfPressDecision.PAN,
            press(handPan = true, screenshotArmed = true)
        )
        assertEquals(
            PdfPressDecision.PAN,
            press(spaceHeld = true, screenshotArmed = true)
        )
        assertEquals(
            PdfPressDecision.RECT,
            press(screenshotArmed = true)
        )
        assertEquals(PdfPressDecision.RECT, press(ctrl = true))
        assertEquals(PdfPressDecision.SELECT, press())
        assertEquals(
            PdfPressDecision.PAN, press(onPage = false)
        )
    }

    // ---- Double + Continuous column-aware hit test ----

    private fun doubleLayout(): PdfContinuousLayout =
        PdfContinuousLayout(
            pageSizes = List(4) { PdfPageDisplaySize(400, 600) },
            viewportWidth = 1000, viewportHeight = 700,
            columns = 2
        )

    @Test
    fun dragIntoRightPageSelectsRightPage() {
        val layout = doubleLayout()
        val rightLeft = layout.pageLeft(1)
        val page = layout.pageNearest(
            scrollX = 0f, scrollY = 0f,
            pointerX = rightLeft + 200f, pointerY = 300f
        )
        assertEquals(1, page)
        val (fx, _) = layout.fractionAt(
            page, 0f, 0f, rightLeft + 200f, 300f
        )
        assertTrue("fraction inside right page: $fx", fx in 0f..1f)
        // Second row, right column.
        assertEquals(
            3,
            layout.pageNearest(
                0f, 0f, rightLeft + 200f, 700f
            )
        )
        // Left column still left.
        assertEquals(
            0,
            layout.pageNearest(
                0f, 0f, layout.pageLeft(0) + 100f, 300f
            )
        )
    }

    @Test
    fun indicatorDoesNotFlipFlopAtRowBoundary() {
        val layout = PdfContinuousLayout(
            pageSizes = List(3) { PdfPageDisplaySize(500, 600) },
            viewportWidth = 800, viewportHeight = 700,
            columns = 1
        )
        // Centre just past page 2's top (within margin):
        // indicator stays on page 1 instead of flipping.
        val top2 = layout.pageTop(1).toFloat()
        val scrollJustPast = top2 - 350f + 10f
        assertEquals(
            0, layout.currentPageAt(0f, scrollJustPast, 0)
        )
        // Well past the boundary it moves.
        assertEquals(
            1, layout.currentPageAt(0f, top2 - 350f + 200f, 0)
        )
    }

    // ---- Tiles: derived viewport set ----

    @Test
    fun viewportTilesAreDerivedWithPrefetchRing() {
        val tiles = PdfGeometry.tilesFor(3072, 3072)
        // Viewport shows the top-left tile area only.
        val visible = PdfGear213.viewportTiles(
            tiles, 0f, 0f, 900f, 900f
        )
        assertTrue(PdfGeometry.PdfTile(0, 0, 1024, 1024) in visible)
        // Ring: neighbours prefetched, far corner not.
        assertTrue(
            PdfGeometry.PdfTile(1024, 0, 1024, 1024) in visible
        )
        assertTrue(
            PdfGeometry.PdfTile(0, 1024, 1024, 1024) in visible
        )
        assertFalse(
            PdfGeometry.PdfTile(2048, 2048, 1024, 1024) in visible
        )
        // Off-centre viewport (zoomed, panned to bottom-right):
        // completeness is judged there, not page centre.
        val corner = PdfGear213.viewportTiles(
            tiles, 2200f, 2200f, 3072f, 3072f, ring = false
        )
        assertEquals(
            setOf(PdfGeometry.PdfTile(2048, 2048, 1024, 1024)),
            corner
        )
        // Centre-first sorts around the viewport centre.
        val ordered = PdfGear213.tilesCentreFirst(
            tiles, centreX = 2600f, centreY = 2600f
        )
        assertEquals(
            PdfGeometry.PdfTile(2048, 2048, 1024, 1024),
            ordered.first()
        )
    }

    // ---- Toolbar measured plan ----

    @Test
    fun toolbarPlanIsMonotonicWithBoundedSlack() {
        // Monotonic prefix plan (integration decision
        // 2026-12-24): widening never loses a group. The
        // greedy fill that maximised row use broke that —
        // Screenshot fit at 440dp, then Fit claimed the space
        // at 480dp and Screenshot fell into More. Strict
        // no-empty-space and monotonicity cannot both hold
        // while Layout joins by 1100dp: just below its entry
        // the row must hold only what can stay beside Layout,
        // so the slack there is bounded by Layout's own width,
        // not by the smallest group. What this pins instead:
        // monotonic at every step, the row always fits, and
        // slack is always less than the next priority group
        // waiting to join (plus the spacer minimum) — empty
        // space only ever waits for that one group, never
        // for a hand-raised threshold beyond its true width.
        val priority = listOf(
            PdfToolbarGroup.PAGE_NAV, PdfToolbarGroup.ZOOM,
            PdfToolbarGroup.TOOLS, PdfToolbarGroup.SCREENSHOT,
            PdfToolbarGroup.LAYOUT, PdfToolbarGroup.PANELS,
            PdfToolbarGroup.FIT, PdfToolbarGroup.FIND,
            PdfToolbarGroup.AUTOSCROLL,
            PdfToolbarGroup.SLIDESHOW, PdfToolbarGroup.ROTATE,
            PdfToolbarGroup.SAVE, PdfToolbarGroup.UNDO,
            PdfToolbarGroup.INVERT,
            PdfToolbarGroup.ANNOTATIONS, PdfToolbarGroup.HIDE,
            PdfToolbarGroup.FULLSCREEN
        )
        var previous = emptySet<PdfToolbarGroup>()
        for (width in 400..2000 step 20) {
            val plan = pdfToolbarPlan(
                width, hasFullscreen = true, hasSave = true
            )
            assertTrue(
                "width $width lost ${previous - plan.inRow}",
                plan.inRow.containsAll(previous)
            )
            previous = plan.inRow
            // Prefix: no overflow group outranks an in-row
            // group (Select/Hand below 560dp excepted).
            val firstOverflow = priority.firstOrNull {
                it in plan.inOverflow &&
                    !(it == PdfToolbarGroup.TOOLS && width < 560)
            }
            if (firstOverflow != null) {
                val laterInRow = priority.drop(
                    priority.indexOf(firstOverflow) + 1
                ).filter { it in plan.inRow }
                assertTrue(
                    "width=$width $laterInRow jumped ahead of " +
                        "$firstOverflow",
                    laterInRow.isEmpty()
                )
                // Bounded slack: the reserved row (full widths,
                // Select/Hand reserved below 560dp) plus the
                // waiting group and spacer minimum exceeds the
                // width — it joins the moment it truly fits.
                val reserved = 16 + 44 + priority
                    .take(priority.indexOf(firstOverflow))
                    .sumOf {
                        (pdfToolbarGroupWidthsDp[it] ?: 44) + 4
                    }
                val waiting =
                    (pdfToolbarGroupWidthsDp[firstOverflow]
                        ?: 44) + 4
                assertTrue(
                    "width=$width reserved=$reserved " +
                        "waiting=$firstOverflow/$waiting",
                    reserved + waiting + 12 > width
                )
            }
        }
        // Entry widths are the cumulative true widths, not
        // thresholds: Screenshot 644, Layout 1100, Panels
        // 1336, Save 1708, Fullscreen 1948.
        for ((group, entry) in listOf(
            PdfToolbarGroup.SCREENSHOT to 644,
            PdfToolbarGroup.LAYOUT to 1100,
            PdfToolbarGroup.PANELS to 1336,
            PdfToolbarGroup.SAVE to 1708,
            PdfToolbarGroup.FULLSCREEN to 1948
        )) {
            assertTrue(
                "$group in row at $entry",
                group in pdfToolbarPlan(entry, true, true).inRow
            )
            assertTrue(
                "$group in More at ${entry - 1}",
                group in pdfToolbarPlan(
                    entry - 1, true, true
                ).inOverflow
            )
        }
        // The original loss, pinned: whatever the row holds
        // at 440dp it still holds at 480dp, and the core row
        // fits the 480dp minimum (Select/Hand in More).
        val at440 = pdfToolbarPlan(440, true, true)
        val at480 = pdfToolbarPlan(480, true, true)
        assertTrue(at480.inRow.containsAll(at440.inRow))
        assertTrue(PdfToolbarGroup.PAGE_NAV in at480.inRow)
        assertTrue(PdfToolbarGroup.ZOOM in at480.inRow)
        assertTrue(PdfToolbarGroup.TOOLS in at480.inOverflow)
        // His pane (~1600dp): layout, panels, tools, screenshot,
        // autoscroll, slideshow all in the row.
        val his = pdfToolbarPlan(1600, true, true)
        for (group in listOf(
            PdfToolbarGroup.LAYOUT, PdfToolbarGroup.PANELS,
            PdfToolbarGroup.TOOLS, PdfToolbarGroup.SCREENSHOT,
            PdfToolbarGroup.AUTOSCROLL, PdfToolbarGroup.SLIDESHOW,
            PdfToolbarGroup.FIT
        )) {
            assertTrue("$group in row at 1600", group in his.inRow)
        }
        // Measured widths override defaults: a wider measured
        // layout group re-plans instead of clipping.
        val measured = pdfToolbarPlan(
            1600, true, true,
            measuredWidthsDp = mapOf(
                PdfToolbarGroup.LAYOUT to 900
            )
        )
        assertTrue(
            PdfToolbarGroup.PANELS in measured.inOverflow ||
                PdfToolbarGroup.SLIDESHOW in measured.inOverflow
        )
        // Narrow-trim measured widths never shrink the core
        // reservation: at 600dp the zoom cluster reports its
        // Reset-less width, but Screenshot still waits for
        // its true 644dp entry, and widening past 760dp
        // (Reset returns, measured zoom grows) loses nothing.
        val trimmedZoom = mapOf(PdfToolbarGroup.ZOOM to 140)
        assertTrue(
            PdfToolbarGroup.SCREENSHOT in pdfToolbarPlan(
                600, true, true,
                measuredWidthsDp = trimmedZoom
            ).inOverflow
        )
        assertTrue(
            PdfToolbarGroup.SCREENSHOT in pdfToolbarPlan(
                644, true, true,
                measuredWidthsDp = trimmedZoom
            ).inRow
        )
        val beforeReset = pdfToolbarPlan(
            759, true, true, measuredWidthsDp = trimmedZoom
        )
        val afterReset = pdfToolbarPlan(760, true, true)
        assertTrue(
            afterReset.inRow.containsAll(beforeReset.inRow)
        )
    }

    // ---- Pan persistence round-trip ----

    @Test
    fun panFractionsSurviveSaveAndReload() {
        val root = Files.createTempDirectory("pdf-pan").toFile()
        val file = File(root, "document-state.json")
        DocumentStateStore(file).save(
            "file-1",
            DocumentViewState(
                page = 2, zoom = 1.73f,
                fitMode = PdfFitMode.CUSTOM.name,
                continuous = false,
                panXFraction = 0.5f, panYFraction = 1f,
                scrollXFraction = 0.25f
            )
        )
        val loaded = DocumentStateStore(file).stateFor("file-1")
        assertEquals(0.5f, loaded.panXFraction)
        assertEquals(1f, loaded.panYFraction)
        assertEquals(0.25f, loaded.scrollXFraction)
        // Legacy save (no pan fields) loads as null = frame top.
        file.writeText(
            """{"documents":{"old":{"page":1,"zoom":1.73,""" +
                """"fitMode":"CUSTOM","continuous":false}},"books":{}}"""
        )
        val legacy = DocumentStateStore(file).stateFor("old")
        assertNull(legacy.panXFraction)
        assertNull(legacy.panYFraction)
    }

    // ---- HTML verified reattach ----

    @Test
    fun reattachProbeVerdicts() {
        assertEquals(
            HtmlReattachAction.KEEP_PAINTED,
            htmlReattachAction(HtmlProbeOutcome.PAINTED, 0)
        )
        // UNKNOWN re-navigates (was: no-op blank white forever),
        // bounded, then named FAIL.
        assertEquals(
            HtmlReattachAction.RENAVIGATE,
            htmlReattachAction(HtmlProbeOutcome.UNKNOWN, 0)
        )
        assertEquals(
            HtmlReattachAction.RENAVIGATE,
            htmlReattachAction(HtmlProbeOutcome.NOT_PAINTED, 1)
        )
        assertEquals(
            HtmlReattachAction.FAIL,
            htmlReattachAction(
                HtmlProbeOutcome.UNKNOWN,
                HTML_REATTACH_MAX_RENAVIGATIONS
            )
        )
    }

    @Test
    fun stageStaysUntilNewPageProvenPainted() {
        // Reuse navigation after detach: previous page claim
        // does not hide the stage.
        assertTrue(
            htmlStageVisible(
                pagePainted = false,
                previousPageVisible = true,
                surfaceDetachedSincePaint = true
            )
        )
        // Same-surface reload: previous page may show.
        assertFalse(
            htmlStageVisible(
                pagePainted = false,
                previousPageVisible = true,
                surfaceDetachedSincePaint = false
            )
        )
        // Painted and verified: no stage.
        assertFalse(
            htmlStageVisible(
                pagePainted = true,
                previousPageVisible = false,
                surfaceDetachedSincePaint = false
            )
        )
        // Cache-hit return before probe verdict: stage up.
        assertTrue(
            htmlStageVisible(
                pagePainted = true,
                previousPageVisible = false,
                surfaceDetachedSincePaint = true
            )
        )
    }

    @Test
    fun watchdogClockSurvivesDetach() {
        // Navigated at t=1000, detached, reattached at t=6000
        // with a 5000ms window: remaining floors at 250ms so
        // the probe runs now — not a fresh 5000ms blank window
        // on every switch.
        assertEquals(
            250,
            htmlWatchdogRemainingMs(1_000L, 6_000L, 5_000)
        )
        assertEquals(
            4_000,
            htmlWatchdogRemainingMs(1_000L, 2_000L, 5_000)
        )
        assertEquals(
            5_000,
            htmlWatchdogRemainingMs(0L, 2_000L, 5_000)
        )
    }

    @Test
    fun snackbarNeverStandsPageDown() {
        assertFalse(
            htmlStandDownFor(
                dialogOrMenuOpen = false, snackbarOpen = true
            )
        )
        assertTrue(
            htmlStandDownFor(
                dialogOrMenuOpen = true, snackbarOpen = false
            )
        )
        assertFalse(
            htmlStandDownFor(
                dialogOrMenuOpen = false, snackbarOpen = false
            )
        )
    }

    @Test
    fun tinyFileSwitchingLoopRendersEveryTime() {
        // Simulate the recording loop at the decision level:
        // A -> B -> A -> B, each return probes; a blank peer
        // (NOT_PAINTED/UNKNOWN) re-navigates and then paints.
        // No state ends blank-with-stage-hidden.
        val probes = ArrayDeque(
            listOf(
                HtmlProbeOutcome.NOT_PAINTED,
                HtmlProbeOutcome.UNKNOWN,
                HtmlProbeOutcome.PAINTED,
                HtmlProbeOutcome.PAINTED
            )
        )
        repeat(4) { visit ->
            var attempts = 0
            var painted = false
            var guard = 0
            while (!painted && guard++ < 5) {
                when (htmlReattachAction(
                    probes.removeFirst(), attempts
                )) {
                    HtmlReattachAction.KEEP_PAINTED ->
                        painted = true
                    HtmlReattachAction.RENAVIGATE -> {
                        attempts++
                        // Re-navigation paints (DOM-ready).
                        painted = true
                    }
                    HtmlReattachAction.FAIL ->
                        throw AssertionError(
                            "visit $visit failed instead of " +
                                "rendering"
                        )
                }
            }
            assertTrue("visit $visit rendered", painted)
            assertFalse(
                htmlStageVisible(
                    pagePainted = true,
                    previousPageVisible = false,
                    surfaceDetachedSincePaint = false
                )
            )
        }
    }
}
