package com.drdisagree.teledrive.desktop.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.5 HTML engine swap (study v215-html-engine-study): JavaFX
 * WebView (CPU-painted WebKit, "Rendering page…" forever) is replaced
 * by the system Chromium — WebView2 on Windows via ca.weblite:webview.
 * These tests pin the behaviour that must survive the swap and the
 * load-label truthfulness the old engine could not give.
 */
class HtmlWebView2EngineTest {

    @Test
    fun renderingLabelClearsOnDomReadyNotWholeLoad() {
        var stage = htmlLoadStageAfter(HtmlLoadStage.DONE, HtmlLoadEvent.START)
        assertEquals(HtmlLoadStage.RENDERING, stage)
        assertEquals(
            "Rendering page… (16.7 MB)",
            htmlLoadLabel(stage, 17_500_000L)
        )
        // DOM ready: the page is on screen even if a font/thumbnail
        // subresource hangs forever — the old load-worker label stayed
        // "Rendering page…" in exactly this case.
        stage = htmlLoadStageAfter(stage, HtmlLoadEvent.DOM_READY)
        assertEquals(HtmlLoadStage.SHOWN_STILL_LOADING, stage)
        assertEquals(
            "Page shown — still loading parts of it",
            htmlLoadLabel(stage, 17_500_000L)
        )
        stage = htmlLoadStageAfter(stage, HtmlLoadEvent.LOAD_COMPLETE)
        assertEquals(HtmlLoadStage.DONE, stage)
        assertNull(htmlLoadLabel(stage, 17_500_000L))
    }

    @Test
    fun renderingLabelNeverPinsForever() {
        // No DOM within the timeout: the label stops claiming
        // "Rendering" and says plainly it is still loading.
        var stage = htmlLoadStageAfter(
            HtmlLoadStage.RENDERING, HtmlLoadEvent.TIMEOUT
        )
        assertEquals(HtmlLoadStage.STILL_LOADING, stage)
        assertEquals(
            "Still loading page… (16.7 MB)",
            htmlLoadLabel(stage, 17_500_000L)
        )
        // A late DOM still clears it the normal way.
        stage = htmlLoadStageAfter(stage, HtmlLoadEvent.DOM_READY)
        assertEquals(HtmlLoadStage.SHOWN_STILL_LOADING, stage)
        // The still-loading-parts label is bounded too: a hanging
        // subresource cannot pin it past the timeout.
        stage = htmlLoadStageAfter(stage, HtmlLoadEvent.TIMEOUT)
        assertEquals(HtmlLoadStage.DONE, stage)
        assertNull(htmlLoadLabel(stage, 17_500_000L))
        // Reload from any stage restarts truthfully.
        assertEquals(
            HtmlLoadStage.RENDERING,
            htmlLoadStageAfter(HtmlLoadStage.DONE, HtmlLoadEvent.START)
        )
        assertEquals(
            HtmlLoadStage.RENDERING,
            htmlLoadStageAfter(
                HtmlLoadStage.SHOWN_STILL_LOADING, HtmlLoadEvent.START
            )
        )
    }

    @Test
    fun navigationKeepsFileInViewerAndSendsWebOut() {
        // Our own setUrl/reload always goes through.
        assertEquals(
            HtmlNavigationDecision.ALLOW,
            htmlNavigationDecision("file:///C:/x/tracker.html", true)
        )
        // Relative file links navigate inside the viewer.
        assertEquals(
            HtmlNavigationDecision.ALLOW,
            htmlNavigationDecision("file:///C:/x/other.html", false)
        )
        assertEquals(
            HtmlNavigationDecision.ALLOW,
            htmlNavigationDecision("about:blank", false)
        )
        assertEquals(
            HtmlNavigationDecision.ALLOW,
            htmlNavigationDecision("about:srcdoc", false)
        )
        // Web links go to his real browser; the viewer stays put.
        assertEquals(
            HtmlNavigationDecision.OPEN_EXTERNAL,
            htmlNavigationDecision("https://example.com/a", false)
        )
        assertEquals(
            HtmlNavigationDecision.OPEN_EXTERNAL,
            htmlNavigationDecision("HTTP://example.com/a", false)
        )
        assertEquals(
            HtmlNavigationDecision.OPEN_EXTERNAL,
            htmlNavigationDecision("mailto:a@b.c", false)
        )
        // Anything else a page tries is refused by name, never run.
        assertEquals(
            HtmlNavigationDecision.REFUSE,
            htmlNavigationDecision("javascript:alert(1)", false)
        )
        assertEquals(
            HtmlNavigationDecision.REFUSE,
            htmlNavigationDecision("ms-calculator://", false)
        )
    }

    @Test
    fun bridgeScriptForwardsKeysButNeverFromTextFields() {
        val script = htmlBridgeScript()
        // Capture-phase keydown in the page: works at every zoom and
        // after any click, because it does not depend on Swing focus.
        assertTrue(script.contains("addEventListener('keydown'"))
        assertTrue(script.contains("},true);"))
        // Typing in the page's own search box must never switch files.
        assertTrue(script.contains("isContentEditable"))
        assertTrue(script.contains("INPUT|TEXTAREA|SELECT"))
        assertTrue(script.contains("tell('switch:-1')"))
        assertTrue(script.contains("tell('switch:1')"))
        assertTrue(script.contains("tell('escape')"))
        assertTrue(script.contains("tell('find')"))
        assertTrue(script.contains("tell('zoom-in')"))
        assertTrue(script.contains("tell('zoom-out')"))
        assertTrue(script.contains("tell('zoom-reset')"))
        // Load truth comes from the page itself, carrying its
        // href as navigation identity (slice 4).
        assertTrue(script.contains("DOMContentLoaded"))
        assertTrue(script.contains("tell('dom:'+location.href)"))
        assertTrue(script.contains("tell('load:'+location.href)"))
        // Fullscreen has no host API in swingwebview: the request is
        // refused in-page and handed to Java (open in browser), never
        // a stuck black pane.
        assertTrue(script.contains("requestFullscreen"))
        assertTrue(script.contains("tell('fullscreen')"))
        // The card-face selection guard rides the same injection.
        assertTrue(script.contains("__prantoSelectionGuard"))
    }

    @Test
    fun bridgeMessagesParseExactly() {
        assertEquals(
            HtmlBridgeMessage(HtmlBridgeKind.SWITCH, -1),
            parseHtmlBridgeMessage("switch:-1")
        )
        assertEquals(
            HtmlBridgeMessage(HtmlBridgeKind.SWITCH, 1),
            parseHtmlBridgeMessage("switch:1")
        )
        assertEquals(
            HtmlBridgeMessage(HtmlBridgeKind.ESCAPE, 0),
            parseHtmlBridgeMessage("escape")
        )
        assertEquals(
            HtmlBridgeMessage(HtmlBridgeKind.DOM_READY, 0),
            parseHtmlBridgeMessage("dom")
        )
        assertEquals(
            HtmlBridgeMessage(HtmlBridgeKind.FULLSCREEN, 0),
            parseHtmlBridgeMessage("fullscreen")
        )
        assertEquals(
            HtmlBridgeMessage(HtmlBridgeKind.FULLSCREEN_TOGGLE, 0),
            parseHtmlBridgeMessage("fullscreen-toggle")
        )
        // evalAsync results arrive JSON-quoted; copied selection
        // text must come back byte for byte.
        assertEquals("plain", parseJsonStringOrNull("\"plain\""))
        assertEquals(
            "a\"b\\c\nd",
            parseJsonStringOrNull("\"a\\\"b\\\\c\\nd\"")
        )
        assertEquals("é", parseJsonStringOrNull("\"\\u00e9\""))
        assertNull(parseJsonStringOrNull("null"))
        assertNull(parseJsonStringOrNull(null))
        // A page cannot invent bridge verbs.
        assertNull(parseHtmlBridgeMessage("switch:99"))
        assertNull(parseHtmlBridgeMessage("eval:alert(1)"))
        assertNull(parseHtmlBridgeMessage(""))
    }
}
