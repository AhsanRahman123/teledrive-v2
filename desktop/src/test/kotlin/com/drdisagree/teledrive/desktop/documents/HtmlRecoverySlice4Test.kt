package com.drdisagree.teledrive.desktop.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 4 (HTML switching, D07/D08/D09/D20/D34/D39/D40): navigation
 * is never issued into the reparent gap, bridge DOM/load reports
 * carry the navigation identity so a stale page cannot clear the
 * watchdog, Find highlights yellow, and Reload is always in the
 * toolbar row.
 */
class HtmlRecoverySlice4Test {

    // ---- Flaw A: pending navigation, issued only when showing ----

    @Test
    fun navigationRequestedBeforeShowingIsQueuedNotIssued() {
        val pending = HtmlPendingNavigation()
        // The reparent gap: panel not placed yet. Issuing setUrl
        // here is the lost navigation that blanked switches.
        assertNull(pending.request("file:///a.html", showing = false))
        assertEquals("file:///a.html", pending.pendingUri())
        // Peer showing: exactly that navigation is issued, once.
        assertEquals("file:///a.html", pending.onShowing())
        assertNull(pending.onShowing())
        assertNull(pending.pendingUri())
    }

    @Test
    fun navigationRequestedWhileShowingIssuesImmediately() {
        val pending = HtmlPendingNavigation()
        assertEquals(
            "file:///a.html",
            pending.request("file:///a.html", showing = true)
        )
        assertNull(pending.pendingUri())
        assertNull(pending.onShowing())
    }

    @Test
    fun rapidSwitchesQueueOnlyTheLatestFile() {
        val pending = HtmlPendingNavigation()
        assertNull(pending.request("file:///a.html", showing = false))
        assertNull(pending.request("file:///b.html", showing = false))
        assertNull(pending.request("file:///c.html", showing = false))
        assertEquals("file:///c.html", pending.onShowing())
        assertNull(pending.onShowing())
    }

    @Test
    fun clearedPendingNavigationNeverFires() {
        val pending = HtmlPendingNavigation()
        assertNull(pending.request("file:///a.html", showing = false))
        pending.clear()
        assertNull(pending.onShowing())
        // A retry after failure queues afresh, same uri included.
        assertNull(pending.request("file:///a.html", showing = false))
        assertEquals("file:///a.html", pending.onShowing())
    }

    // ---- Flaw B: bridge reports carry navigation identity ----

    @Test
    fun bridgeDomAndLoadCarryThePageHref() {
        val dom = parseHtmlBridgeMessage("dom:file:///C:/docs/a.html")
        assertEquals(HtmlBridgeKind.DOM_READY, dom?.kind)
        assertEquals("file:///C:/docs/a.html", dom?.href)
        val load = parseHtmlBridgeMessage("load:file:///C:/docs/a.html#x")
        assertEquals(HtmlBridgeKind.LOAD_COMPLETE, load?.kind)
        assertEquals("file:///C:/docs/a.html#x", load?.href)
        // The injected script reports its own href, not a bare verb.
        val script = htmlBridgeScript()
        assertTrue(script.contains("tell('dom:'+location.href)"))
        assertTrue(script.contains("tell('load:'+location.href)"))
    }

    @Test
    fun staleDomFromPreviousPageIsIgnored() {
        val current = "file:///C:/docs/new.html"
        // Late DOM-ready from the page switched away from: this is
        // what cleared the watchdog over a blank page.
        assertFalse(
            htmlBridgeHrefMatches("file:///C:/docs/old.html", current)
        )
        assertTrue(htmlBridgeHrefMatches(current, current))
        // Identity-less reports prove nothing about this navigation.
        assertFalse(htmlBridgeHrefMatches(null, current))
        assertFalse(htmlBridgeHrefMatches("", current))
        assertFalse(htmlBridgeHrefMatches(current, null))
    }

    @Test
    fun hrefMatchingSurvivesEncodingAndFragmentDifferences() {
        // File.toURI percent-encodes; Chromium reports its own
        // encoding of the same path. Same file must still match.
        assertTrue(
            htmlBridgeHrefMatches(
                "file:///C:/My%20Docs/a%20b.html#section",
                "file:///C:/My Docs/a b.html"
            )
        )
        assertTrue(
            htmlBridgeHrefMatches(
                "file:/C:/docs/a.html",
                "file:///C:/docs/a.html"
            )
        )
        assertTrue(
            htmlBridgeHrefMatches(
                "file:///C:/docs/%E0%A6%AC.html",
                "file:///C:/docs/\u09AC.html"
            )
        )
        // A different file that only looks close still fails.
        assertFalse(
            htmlBridgeHrefMatches(
                "file:///C:/docs/a.html.bak",
                "file:///C:/docs/a.html"
            )
        )
    }

    // ---- Prev/Next x10 by construction: no strand point ----

    @Test
    fun tenSwitchesEachNavigateAndOnlyCurrentDomCounts() {
        val pending = HtmlPendingNavigation()
        var previous: String? = null
        repeat(10) { step ->
            val uri = "file:///docs/page-$step.html"
            // Switch: holder reparented, not yet showing.
            assertNull(pending.request(uri, showing = false))
            // A stale DOM-ready from the previous page lands
            // mid-switch: ignored, watchdog stays armed.
            previous?.let {
                assertFalse(htmlBridgeHrefMatches(it, uri))
            }
            // Peer showing: this file's navigation issues, once.
            assertEquals(uri, pending.onShowing())
            // This page's own DOM-ready is the one that counts.
            assertTrue(htmlBridgeHrefMatches(uri, uri))
            previous = uri
        }
    }

    // ---- Find: yellow highlights, no DOM mutation ----

    @Test
    fun findScriptHighlightsYellowWithoutMutatingThePage() {
        val script = htmlFindScript("needle", backwards = false)
        assertTrue(script.contains("CSS.highlights"))
        assertTrue(script.contains("::highlight(pranto-find)"))
        assertTrue(
            script.contains("background-color:#ffe600") ||
                script.contains("background:yellow") ||
                script.contains("background-color:yellow")
        )
        assertTrue(script.contains("pranto-find-current"))
        // Feature-detected fallback keeps find working everywhere.
        assertTrue(script.contains("window.find"))
        // No <mark> wrapping: his page DOM/scripts stay untouched.
        assertFalse(script.contains("createElement('mark')"))
        assertFalse(script.contains("createElement(\"mark\")"))
        // The query is escaped, never injected raw.
        val hostile = htmlFindScript("it's \\ here", backwards = true)
        assertTrue(hostile.contains("it\\'s \\\\ here"))
        // Clearing removes both highlights.
        val clear = htmlFindClearScript()
        assertTrue(clear.contains("CSS.highlights.delete('pranto-find')"))
        assertTrue(
            clear.contains("CSS.highlights.delete('pranto-find-current')")
        )
    }

    // ---- Reload always reachable (D39) ----

    @Test
    fun reloadIsAlwaysInTheToolbarRow() {
        for (width in listOf(360, 420, 520, 700, 820, 960, 1200, 1600)) {
            val plan = htmlToolbarPlan(width, hasFullscreen = true)
            assertTrue(
                "Reload must be in row at ${width}dp",
                HtmlToolbarGroup.RELOAD in plan.inRow
            )
            assertTrue(HtmlToolbarGroup.ZOOM in plan.inRow)
            assertTrue(HtmlToolbarGroup.FIND in plan.inRow)
        }
    }

    // ---- Overlay presentation (2.1.18): no grey paused stage ----

    @Test
    fun overlayHidesSurfaceAndStageSoSheetShowsFull() {
        // Dialog/menu open: page surface leaves its rect and
        // no stage canvas paints over the sheet.
        assertTrue(!htmlSurfaceShowsPage(true, true, true))
        assertEquals(
            HtmlStageKind.HIDDEN,
            htmlStageKind(true, true, loadedPainted = true)
        )
        assertEquals(
            HtmlStageKind.HIDDEN,
            htmlStageKind(true, true, loadedPainted = false)
        )
        // No overlay: page shows; opening stage only pre-paint.
        assertTrue(htmlSurfaceShowsPage(true, false, true))
        assertEquals(
            HtmlStageKind.OPENING,
            htmlStageKind(true, false, loadedPainted = false)
        )
        assertEquals(
            HtmlStageKind.HIDDEN,
            htmlStageKind(true, false, loadedPainted = true)
        )
        // Inactive session never shows, overlay or not.
        assertTrue(!htmlSurfaceShowsPage(false, false, true))
        assertTrue(!htmlSurfaceShowsPage(true, false, false))
    }
}
