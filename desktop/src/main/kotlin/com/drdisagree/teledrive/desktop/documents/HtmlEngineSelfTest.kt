package com.drdisagree.teledrive.desktop.documents

import java.awt.BorderLayout
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.swing.JFrame
import javax.swing.JPanel
import javax.swing.SwingUtilities

/**
 * Packaged-runtime proof for the HTML engine, run by the
 * `verifyHtmlEngineRuntime` Gradle task in CI with the app image's
 * own java binary and jars — never by the app itself.
 *
 * The engine is the system Chromium (WebView2 on Windows) through
 * ca.weblite:webview. This main walks the exact path the viewer
 * walks — holder, embedded component in a real window, scripted
 * styled page — and asserts the rendered result: the script mutated
 * the counter, the CSS computed, the bridge reported the page shown,
 * CSS zoom applied, and a web navigation was refused out of the
 * viewer to the external handler instead of taking the page away.
 * Each stage prints its name first, so a CI failure says which piece
 * is missing instead of just "engine broken".
 *
 * Exit 0 and `HTML_ENGINE_OK ... count=3` only when every stage
 * passed; any failure prints the stage and the throwable and exits 1
 * (2 on timeout). Needs a display and the system engine: Windows
 * runner (WebView2 ships with the image), macOS (WKWebView), Linux
 * under xvfb with WebKitGTK installed.
 */
object HtmlEngineSelfTest {

    @JvmStatic
    fun main(args: Array<String>) {
        try {
            run()
        } catch (failure: Throwable) {
            println("HTML_ENGINE_FAILED ${failure.javaClass.name}: ${failure.message}")
            failure.printStackTrace()
            System.out.flush()
            // halt, not exitProcess: the native peer's teardown
            // access-violates on Windows JVM shutdown (after the
            // proof already printed), which would mask the verdict.
            Runtime.getRuntime().halt(1)
        }
    }

    private fun run() {
        // Stage 1: the engine jar and its Windows native, named. A
        // missing piece fails here, before any window noise.
        println("HTML_ENGINE_STAGE closure-classes")
        Class.forName(
            "ca.weblite.webview.swing.WebViewComponent",
            false,
            HtmlEngineSelfTest::class.java.classLoader
        )
        println("HTML_ENGINE_CLASS_OK ca.weblite.webview.swing.WebViewComponent")
        check(
            HtmlEngineSelfTest::class.java
                .getResource("/windows_64/webview.dll") != null
        ) { "windows_64/webview.dll missing from the webview jar" }
        println("HTML_ENGINE_CLASS_OK windows_64/webview.dll")

        val file = File.createTempFile("html-engine-selftest", ".html")
        file.writeText(SELF_TEST_PAGE)
        val holder = HtmlEngineHolder()
        val externalUrls = ConcurrentLinkedQueue<String>()
        val shown = CountDownLatch(1)
        var startFailure: Throwable? = null
        var frame: JFrame? = null
        try {
            // Stage 2: the exact embedded surface the viewer hosts,
            // in a real showing window (the native peer needs one).
            println("HTML_ENGINE_STAGE embedded-view")
            SwingUtilities.invokeAndWait {
                val panel = JPanel(BorderLayout())
                val window = JFrame("HTML engine self-test")
                frame = window
                window.contentPane.add(panel, BorderLayout.CENTER)
                window.setSize(900, 650)
                window.isVisible = true
                holder.attach(
                    panel = panel,
                    file = file,
                    zoom = 1f,
                    onOpenUrl = { url -> externalUrls.add(url) },
                    onLoadStageChange = { stage ->
                        println("HTML_ENGINE_STAGE load-$stage")
                        if (stage == HtmlLoadStage.SHOWN_STILL_LOADING ||
                            stage == HtmlLoadStage.DONE
                        ) {
                            shown.countDown()
                        }
                    }
                ) { failure ->
                    startFailure = failure
                    shown.countDown()
                }
            }
            val bridgeShown = shown.await(30, TimeUnit.SECONDS)
            startFailure?.let { throw it }
            if (!bridgeShown) {
                // Name which piece is missing: injection, binding,
                // or the page itself.
                println(
                    "HTML_ENGINE_DIAG bridgeFn=" + eval(
                        holder,
                        "return typeof window.__prantoHtmlBridge;"
                    ) + " injected=" + eval(
                        holder, "return String(!!window.__prantoBridge);"
                    ) + " ready=" + eval(
                        holder, "return document.readyState;"
                    ) + " href=" + eval(
                        holder, "return location.href;"
                    )
                )
            }
            check(bridgeShown) {
                "bridge never reported the page shown " +
                    "(DOM-ready message lost)"
            }

            // Stage 3: script + style really ran in the engine.
            println("HTML_ENGINE_STAGE script-result")
            val counter = eval(
                holder,
                "return document.getElementById('count').textContent;"
            )
            val color = eval(
                holder,
                "return getComputedStyle(document.getElementById('count')).color;"
            )
            check(counter == "3") { "page script did not run: count=$counter" }
            check(color == "rgb(255, 0, 0)") {
                "page style did not compute: $color"
            }

            // Stage 4: CSS zoom applies and reads back truthfully.
            println("HTML_ENGINE_STAGE zoom")
            holder.setZoom(1.61f)
            var zoom: String? = null
            var attempts = 0
            while (zoom != "1.61" && attempts < 50) {
                zoom = eval(
                    holder,
                    "return document.documentElement.style.zoom;"
                )
                if (zoom != "1.61") Thread.sleep(100)
                attempts++
            }
            check(zoom == "1.61") { "CSS zoom did not apply: zoom=$zoom" }

            // Stage 5: a web navigation is handed out, the viewer
            // stays on the file.
            println("HTML_ENGINE_STAGE navigation")
            holder.evalText(
                "location.href='https://example.com/'; return 'sent';"
            ) {}
            val deadline = System.currentTimeMillis() + 15_000
            while (externalUrls.isEmpty() &&
                System.currentTimeMillis() < deadline
            ) {
                Thread.sleep(100)
            }
            check(externalUrls.any { it.startsWith("https://example.com") }) {
                "web navigation was not handed to the external " +
                    "handler: $externalUrls"
            }
            val stillThere = eval(
                holder,
                "return document.getElementById('count').textContent;"
            )
            check(stillThere == "3") {
                "viewer left the file on web navigation: count=$stillThere"
            }

            println(
                "HTML_ENGINE_RESULT count=$counter color=$color " +
                    "zoom=$zoom external=${externalUrls.size}"
            )
            println("HTML_ENGINE_OK count=$counter color=$color zoom=$zoom")
        } finally {
            runCatching { file.delete() }
        }
        System.out.flush()
        // No dispose, no exitProcess: disposing the native peer (or
        // JVM shutdown hooks reaching it) access-violates on
        // Windows after HTML_ENGINE_OK printed — proven twice on CI
        // (exit 0xC0000005, sync and async teardown alike). The
        // proof is complete at this point; halt lets the OS reclaim
        // the peer. The app itself never exits this way.
        Runtime.getRuntime().halt(0)
    }

    private fun eval(holder: HtmlEngineHolder, script: String): String? {
        val latch = CountDownLatch(1)
        var result: String? = null
        holder.evalText(script) { text ->
            result = text
            latch.countDown()
        }
        check(latch.await(20, TimeUnit.SECONDS)) {
            "eval did not answer: $script"
        }
        return result
    }

    // A tracker-shaped page: the counter starts at 0 and only the
    // script moves it, the colour only exists if CSS is applied.
    private val SELF_TEST_PAGE = """
        <!DOCTYPE html>
        <html><head><style>#count { color: rgb(255, 0, 0); }</style></head>
        <body><div id="count">0</div>
        <script>
          var items = ['a', 'b', 'c'];
          document.getElementById('count').textContent = items.length;
        </script></body></html>
    """.trimIndent()
}
