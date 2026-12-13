package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.ui.archiveExplanation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * The HTML fixture (field-test #15): a scripted page like
 * app_reinstall_tracker.html must run its script and update its
 * counter in the real engine — the old text flattening left it at 0.
 * Skips honestly where no system web engine can start (headless CI),
 * except where CI declares a display exists
 * (TELEDRIVE_HTML_ENGINE_REQUIRED=1, set on the Windows job): there
 * an engine that cannot start is a failure, never a skip. A missing
 * jar/module throws out of the probe in every environment.
 */
class HtmlViewerFixtureTest {

    @Test
    fun scriptedPageCounterRunsInEngine() {
        val html = """
            <!DOCTYPE html><html><head><style>#count{color:red}</style></head>
            <body><div id="count">0</div>
            <script>
              var items = ['a','b','c'];
              document.getElementById('count').textContent =
                'Showing apps' + items.length + ' visible';
            </script></body></html>
        """.trimIndent()
        val result = HtmlEngineProbe.counterTextAfterScript(html)
        if (System.getenv("TELEDRIVE_HTML_ENGINE_REQUIRED") == "1") {
            assertTrue(
                "HTML engine must start where CI declares a display",
                result != null
            )
        } else {
            assumeTrue("system web engine unavailable headless", result != null)
        }
        assertEquals("Showing apps3 visible", result)
    }

    @Test
    fun renderingStageShowsTrueSizeNeverPercent() {
        // bookmarks.html from the field test: 16.7 MB, named stage,
        // no invented percent while the engine renders it.
        assertEquals("16.7 MB", formatHtmlSize(17_500_000L))
        assertEquals("512 B", formatHtmlSize(512L))
    }

    @Test
    fun archiveExplanationsNameTheCause() {
        assertTrue(archiveExplanation("password required").contains("encrypted"))
        assertTrue(archiveExplanation("corrupt archive").contains("damaged"))
        assertTrue(archiveExplanation("split volume missing").contains(".001"))
        assertTrue(archiveExplanation("unsupported method").contains("no reader"))
    }
}
