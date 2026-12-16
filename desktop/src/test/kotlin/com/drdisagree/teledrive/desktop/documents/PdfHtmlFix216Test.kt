package com.drdisagree.teledrive.desktop.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.6 slice 2 (PDF + HTML): the press-anchor matrix that replaces
 * the model-loaded + glyph-hit gate (no drag ever selected on his
 * PC), the bounds-registry stale-dispose guard, and the HTML load
 * watchdog that retries a lost navigation once and then stops
 * labelling instead of pinning "Still loading page…" forever.
 */
class PdfHtmlFix216Test {

    // ---- PDF press anchoring ----

    @Test
    fun pressOnTextPageAlwaysAnchors() {
        // Model loaded with text: anchor (nearest cell, margin too).
        assertEquals(
            PdfPressAnchor.TEXT,
            pdfPressAnchor(ctrl = false, modelLoaded = true, modelEmpty = false)
        )
        // Model not yet extracted: pending, resolves mid-drag.
        assertEquals(
            PdfPressAnchor.TEXT_PENDING,
            pdfPressAnchor(ctrl = false, modelLoaded = false, modelEmpty = false)
        )
        // Known scanned page: pan (Ctrl+drag rect still available).
        assertEquals(
            PdfPressAnchor.PAN,
            pdfPressAnchor(ctrl = false, modelLoaded = true, modelEmpty = true)
        )
        // Ctrl always means rect, whatever the text state.
        assertEquals(
            PdfPressAnchor.RECT,
            pdfPressAnchor(ctrl = true, modelLoaded = false, modelEmpty = false)
        )
        assertEquals(
            PdfPressAnchor.RECT,
            pdfPressAnchor(ctrl = true, modelLoaded = true, modelEmpty = true)
        )
    }

    // ---- PDF bounds registry ----

    @Test
    fun staleDisposeDoesNotEraseLiveBounds() {
        val registry = PdfPageBoundsRegistry()
        registry.viewport = PdfPageBounds(0f, 100f, 800f, 900f)
        val oldRect = PdfPageBounds(100f, 200f, 700f, 800f)
        val newRect = PdfPageBounds(100f, 150f, 700f, 750f)
        registry.put(0, oldRect)
        // Page re-enters composition and registers new bounds; the
        // OLD instance's dispose then runs with its stale rect.
        registry.put(0, newRect)
        registry.removeIfMatches(0, oldRect)
        assertEquals(newRect, registry.boundsOf(0))
        // Press inside the live page hit-tests to the page, and the
        // fraction maps against the live bounds.
        assertEquals(0, registry.pageAt(400f, 350f))
        val fraction = registry.fractionAt(0, 400f, 350f)!!
        assertEquals(0.5f, fraction.first, 0.001f)
        assertEquals(0.5f, fraction.second, 0.001f)
        // The live instance's own dispose does remove it.
        registry.removeIfMatches(0, newRect)
        assertNull(registry.boundsOf(0))
        assertNull(registry.pageAt(400f, 350f))
    }

    @Test
    fun pressInSurroundHitTestsToNoPage() {
        val registry = PdfPageBoundsRegistry()
        registry.viewport = PdfPageBounds(0f, 0f, 800f, 900f)
        registry.put(2, PdfPageBounds(200f, 100f, 600f, 700f))
        assertNull(registry.pageAt(50f, 400f))
        assertEquals(2, registry.pageAt(400f, 400f))
    }

    // ---- HTML load watchdog ----

    @Test
    fun stillLoadingTimeoutTerminates() {
        // The pinned label: STILL_LOADING survived its timeout.
        assertEquals(
            HtmlLoadStage.DONE,
            htmlLoadStageAfter(
                HtmlLoadStage.STILL_LOADING, HtmlLoadEvent.TIMEOUT
            )
        )
        assertEquals(
            HtmlLoadStage.STILL_LOADING,
            htmlLoadStageAfter(
                HtmlLoadStage.RENDERING, HtmlLoadEvent.TIMEOUT
            )
        )
        assertEquals(
            HtmlLoadStage.DONE,
            htmlLoadStageAfter(
                HtmlLoadStage.SHOWN_STILL_LOADING, HtmlLoadEvent.TIMEOUT
            )
        )
    }

    @Test
    fun lostNavigationRetriesExactlyOnce() {
        assertEquals(
            HtmlLoadTimeoutAction.RETRY_NAVIGATION,
            htmlLoadTimeoutAction(HtmlLoadStage.RENDERING, retriesUsed = 0)
        )
        assertEquals(
            HtmlLoadTimeoutAction.GIVE_UP,
            htmlLoadTimeoutAction(HtmlLoadStage.RENDERING, retriesUsed = 1)
        )
        // 2.1.7: the retry also produced no DOM — fail honestly
        // with Try again / Open in browser, never a blank page
        // with the label quietly cleared.
        assertEquals(
            HtmlLoadTimeoutAction.FAIL,
            htmlLoadTimeoutAction(HtmlLoadStage.STILL_LOADING, retriesUsed = 1)
        )
        assertEquals(
            HtmlLoadTimeoutAction.CLEAR_NOTE,
            htmlLoadTimeoutAction(
                HtmlLoadStage.SHOWN_STILL_LOADING, retriesUsed = 0
            )
        )
    }

    @Test
    fun cacheNeverEvictsAttachedHolder() {
        val a = HtmlEngineCache.acquire("slice2-a.html")
        val b = HtmlEngineCache.acquire("slice2-b.html")
        val c = HtmlEngineCache.acquire("slice2-c.html")
        try {
            // a and b are composed panes; releasing c must not
            // dispose either of them to satisfy the bound.
            a.markAttachedForTest(true)
            b.markAttachedForTest(true)
            HtmlEngineCache.release("slice2-c.html", c)
            assertTrue(HtmlEngineCache.acquire("slice2-a.html") === a)
            assertTrue(HtmlEngineCache.acquire("slice2-b.html") === b)
            // Once detached, eviction can proceed again.
            a.markAttachedForTest(false)
            b.markAttachedForTest(false)
            HtmlEngineCache.release("slice2-c.html", c)
        } finally {
            a.markAttachedForTest(false)
            b.markAttachedForTest(false)
            c.markAttachedForTest(false)
            HtmlEngineCache.release("slice2-a.html", a)
            HtmlEngineCache.release("slice2-b.html", b)
            HtmlEngineCache.release("slice2-c.html", c)
        }
    }
}
