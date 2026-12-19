package com.drdisagree.teledrive.desktop.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The HTML engine packaging pin, 2.1.5 shape. HTML failed three
 * rounds on JavaFX packaging (empty stub jars in 2.1.0, missing JDK
 * modules in the jlink image in 2.1.1) and the engine itself was the
 * lag (CPU-painted WebKit). The engine is now the system Chromium —
 * WebView2 on Windows — through ca.weblite:webview: one jar carrying
 * its native library per OS, no JDK-module closure, no JavaFX.
 *
 * This test loads the component class from the runtime classpath the
 * installer copies and checks the Windows native is inside the jar;
 * the verifyHtmlEnginePackaging Gradle task is the packaging-side
 * gate and verifyHtmlEngineRuntime renders a scripted page from the
 * packaged runtime in CI.
 */
class HtmlEnginePackagingTest {

    @Test
    fun webViewComponentLoadsFromTheRuntimeClasspath() {
        val name = "ca.weblite.webview.swing.WebViewComponent"
        val loaded = Class.forName(name, false, javaClass.classLoader)
        assertNotNull(name, loaded)
        val source = loaded.protectionDomain?.codeSource?.location?.path.orEmpty()
        assertTrue(
            "$name should load from the webview jar, was: $source",
            source.contains("webview") && source.endsWith(".jar")
        )
        // The Windows native the WebView2 host lives in ships inside
        // the jar; without it the engine cannot start on his PC.
        assertNotNull(
            "windows_64/webview.dll in webview jar",
            javaClass.getResource("/windows_64/webview.dll")
        )
    }

    @Test
    fun javaFxIsGoneFromTheRuntimeClasspath() {
        // The whole point of the swap: no JavaFX jars, no module
        // closure. If a transitive dependency drags it back, fail.
        try {
            Class.forName(
                "javafx.scene.web.WebView", false, javaClass.classLoader
            )
            fail("JavaFX is back on the runtime classpath")
        } catch (expected: ClassNotFoundException) {
            // Expected: the engine is WebView2 now.
        }
    }

    @Test
    fun findScriptEscapesTheQuery() {
        // Slice 4: yellow CSS-highlight find (window.find only as
        // fallback). evalAsync runs the snippet in an IIFE: the
        // count must be returned, a bare expression resolves to
        // null. The query is escaped, never injected raw.
        val plain = htmlFindScript("plain", backwards = false)
        assertTrue(plain.startsWith("return (function(){"))
        assertTrue(plain.contains("var q='plain';"))
        assertTrue(plain.contains("CSS.highlights"))
        val hostile = htmlFindScript("it's \\ here", backwards = true)
        assertTrue(hostile.contains("var q='it\\'s \\\\ here';"))
        val newline = htmlFindScript("a\nb", backwards = false)
        assertTrue(newline.contains("var q='a\\nb';"))
    }
}
