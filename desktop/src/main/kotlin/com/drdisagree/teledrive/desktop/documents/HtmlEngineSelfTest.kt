package com.drdisagree.teledrive.desktop.documents

import java.awt.BorderLayout
import java.awt.Rectangle
import java.awt.Robot
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import javax.swing.JFrame
import javax.swing.SwingUtilities

/**
 * Packaged-runtime proof for the HTML engine, run by the
 * `verifyHtmlEngineRuntime` Gradle task in CI with the app image's
 * own java binary and jars — never by the app itself.
 *
 * The engine is the system Chromium (WebView2 on Windows) through
 * ca.weblite:webview. This main walks the exact path the viewer
 * walks — the one-controller host in a real window, scripted styled
 * page — and asserts the rendered result plus the 2.1.16 controller
 * contract: open-leave-return 20x with creations == 1 and 0 errors,
 * A-B-A identity (B is >2 MB with a relative image), return to the
 * loaded document under 300 ms, and a screenshot of the real window
 * (HTML_PROOF_DIR). Each stage prints its name first, so a CI
 * failure says which piece is missing instead of just "engine
 * broken".
 *
 * Exit 0 and `HTML_ENGINE_OK ...` only when every stage passed; any
 * failure prints the stage and the throwable and exits 1. Needs a
 * display and the system engine: Windows runner (WebView2 ships
 * with the image), macOS (WKWebView), Linux under xvfb with
 * WebKitGTK installed.
 */
object HtmlEngineSelfTest {

    @JvmStatic
    fun main(args: Array<String>) {
        try {
            run()
        } catch (failure: Throwable) {
            println(
                "HTML_ENGINE_FAILED ${failure.javaClass.name}: " +
                    failure.message
            )
            failure.printStackTrace()
            System.out.flush()
            // halt, not exitProcess: the native peer's teardown
            // access-violates on Windows JVM shutdown (after the
            // proof already printed), which would mask the verdict.
            Runtime.getRuntime().halt(1)
        }
    }

    private var token = 0L
    private val externalUrls = ConcurrentLinkedQueue<String>()
    private var startFailure: Throwable? = null

    private fun callbacks(shown: CountDownLatch) =
        HtmlControllerHost.Callbacks(
            onOpenUrl = { url -> externalUrls.add(url) },
            onLoadStageChange = { stage ->
                println("HTML_ENGINE_STAGE load-$stage")
                if (stage == HtmlLoadStage.SHOWN_STILL_LOADING ||
                    stage == HtmlLoadStage.DONE
                ) {
                    shown.countDown()
                }
            },
            onZoomChange = {},
            onEscape = {},
            onFindRequest = {},
            onSwitchFile = {},
            onFullscreenRequest = {},
            onFullscreenToggle = {},
            onError = { failure ->
                startFailure = failure
                shown.countDown()
            }
        )

    private fun openAndWaitPainted(key: String, file: File) {
        val shown = CountDownLatch(1)
        SwingUtilities.invokeAndWait {
            token = HtmlControllerHost.open(
                key = key,
                file = file,
                zoom = 1f,
                overlayOpen = false,
                callbacks = callbacks(shown)
            )
            HtmlControllerHost.publishRect(
                token,
                androidx.compose.ui.unit.IntRect(0, 0, 900, 650)
            )
        }
        val deadline = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < deadline) {
            startFailure?.let { throw it }
            if (HtmlControllerHost.isPaintedForTest() &&
                HtmlControllerHost.loadedKeyForTest() == key
            ) {
                return
            }
            Thread.sleep(50)
        }
        println(
            "HTML_ENGINE_DIAG bridgeFn=" + eval(
                "return typeof window.__prantoHtmlBridge;"
            ) + " ready=" + eval("return document.readyState;") +
                " href=" + eval("return location.href;")
        )
        check(false) { "page never painted key=$key" }
    }

    private fun run() {
        println("HTML_ENGINE_STAGE closure-classes")
        Class.forName(
            "ca.weblite.webview.EmbeddedWebView",
            false,
            HtmlEngineSelfTest::class.java.classLoader
        )
        println(
            "HTML_ENGINE_CLASS_OK ca.weblite.webview.EmbeddedWebView"
        )
        check(
            HtmlEngineSelfTest::class.java
                .getResource("/windows_64/webview.dll") != null
        ) { "windows_64/webview.dll missing from the webview jar" }
        println("HTML_ENGINE_CLASS_OK windows_64/webview.dll")

        val dir = File(
            System.getProperty("java.io.tmpdir"),
            "html-contract-proof"
        ).apply { mkdirs() }
        val fileA = File(dir, "a.html").apply {
            writeText(SELF_TEST_PAGE)
        }
        // B: >2 MB (past the NavigateToString cap the contract
        // forbids) with a relative image asset.
        File(dir, "dot.png").writeBytes(DOT_PNG)
        val fileB = File(dir, "b.html").apply {
            writeText(
                "<!DOCTYPE html><html><body>" +
                    "<div id=\"count\">B</div>" +
                    "<img id=\"dot\" src=\"dot.png\">" +
                    "<!--" + "x".repeat(2_600_000) + "-->" +
                    "</body></html>"
            )
        }
        var frame: JFrame? = null
        try {
            println("HTML_ENGINE_STAGE embedded-view")
            SwingUtilities.invokeAndWait {
                val window = JFrame("HTML engine self-test")
                frame = window
                window.contentPane.add(
                    HtmlControllerHost.panel(), BorderLayout.CENTER
                )
                window.setSize(900, 650)
                window.isVisible = true
            }
            openAndWaitPainted("selftest-a", fileA)

            println("HTML_ENGINE_STAGE script-result")
            val counter = eval(
                "return document.getElementById('count').textContent;"
            )
            val color = eval(
                "return getComputedStyle(" +
                    "document.getElementById('count')).color;"
            )
            check(counter == "3") {
                "page script did not run: count=$counter"
            }
            check(color == "rgb(255, 0, 0)") {
                "page style did not compute: $color"
            }

            println("HTML_ENGINE_STAGE zoom")
            HtmlControllerHost.setZoom(token, 1.61f)
            var zoom: String? = null
            var attempts = 0
            while (zoom != "1.61" && attempts < 50) {
                zoom = eval(
                    "return document.documentElement.style.zoom;"
                )
                if (zoom != "1.61") Thread.sleep(100)
                attempts++
            }
            check(zoom == "1.61") {
                "CSS zoom did not apply: zoom=$zoom"
            }
            HtmlControllerHost.setZoom(token, 1f)

            println("HTML_ENGINE_STAGE navigation")
            HtmlControllerHost.evalText(
                token,
                "location.href='https://example.com/'; return 'sent';"
            ) {}
            val deadline = System.currentTimeMillis() + 15_000
            while (externalUrls.isEmpty() &&
                System.currentTimeMillis() < deadline
            ) {
                Thread.sleep(100)
            }
            check(
                externalUrls.any {
                    it.startsWith("https://example.com")
                }
            ) {
                "web navigation was not handed to the external " +
                    "handler: $externalUrls"
            }
            check(
                eval(
                    "return document.getElementById('count')" +
                        ".textContent;"
                ) == "3"
            ) { "viewer left the file on web navigation" }

            // Contract: open-leave-return 20x, one controller,
            // zero errors, return under 300 ms (skip-reload).
            println("HTML_ENGINE_STAGE contract-return-20x")
            var maxReturnMs = 0L
            repeat(20) { cycle ->
                HtmlControllerHost.close(token)
                Thread.sleep(30)
                val startedAt = System.currentTimeMillis()
                openAndWaitPainted("selftest-a", fileA)
                val returnMs =
                    System.currentTimeMillis() - startedAt
                maxReturnMs = maxOf(maxReturnMs, returnMs)
                check(
                    eval(
                        "return document.getElementById('count')" +
                            ".textContent;"
                    ) == "3"
                ) { "return $cycle lost the document" }
            }
            check(HtmlControllerHost.creations == 1) {
                "creations=${HtmlControllerHost.creations}, want 1"
            }
            check(HtmlControllerHost.errorCount == 0) {
                "errors=${HtmlControllerHost.errorCount}, want 0"
            }
            check(maxReturnMs < 300) {
                "return ${maxReturnMs}ms, want <300ms"
            }
            println(
                "HTML_CONTRACT_RETURN cycles=20 " +
                    "maxReturnMs=$maxReturnMs " +
                    "creations=${HtmlControllerHost.creations} " +
                    "errors=${HtmlControllerHost.errorCount} " +
                    "removeNotify=" +
                    HtmlControllerHost.removeNotifyCount
            )

            // Contract: A-B-A identity, B >2 MB + relative image.
            println("HTML_ENGINE_STAGE contract-aba")
            repeat(3) { cycle ->
                HtmlControllerHost.close(token)
                openAndWaitPainted("selftest-b", fileB)
                check(
                    eval(
                        "return document.getElementById('count')" +
                            ".textContent;"
                    ) == "B"
                ) { "A-B-A $cycle: B identity wrong" }
                check(
                    eval(
                        "return String(document.getElementById('dot')" +
                            ".complete && document.getElementById" +
                            "('dot').naturalWidth > 0);"
                    ) == "true"
                ) { "A-B-A $cycle: relative image did not load" }
                HtmlControllerHost.close(token)
                openAndWaitPainted("selftest-a", fileA)
                check(
                    eval(
                        "return document.getElementById('count')" +
                            ".textContent;"
                    ) == "3"
                ) { "A-B-A $cycle: A identity wrong" }
            }
            check(HtmlControllerHost.creations == 1) {
                "creations after A-B-A=" +
                    "${HtmlControllerHost.creations}, want 1"
            }
            check(HtmlControllerHost.errorCount == 0) {
                "errors after A-B-A=" +
                    "${HtmlControllerHost.errorCount}, want 0"
            }

            // Screenshot of the real composed window.
            println("HTML_ENGINE_STAGE screenshot")
            SwingUtilities.invokeAndWait {
                frame?.isAlwaysOnTop = true
                frame?.toFront()
                frame?.requestFocus()
            }
            Thread.sleep(800)
            val proofDir = System.getenv("HTML_PROOF_DIR")
            if (!proofDir.isNullOrBlank() && frame != null) {
                val bounds = Rectangle(frame!!.bounds)
                val image = Robot().createScreenCapture(bounds)
                val out = File(proofDir, "html-contract-proof.png")
                out.parentFile?.mkdirs()
                ImageIO.write(image, "png", out)
                println("HTML_PROOF_SCREENSHOT ${out.absolutePath}")
            }

            println(
                "HTML_ENGINE_RESULT count=$counter color=$color " +
                    "zoom=$zoom external=${externalUrls.size}"
            )
            println(
                "HTML_ENGINE_OK count=$counter color=$color " +
                    "zoom=$zoom creations=" +
                    "${HtmlControllerHost.creations} " +
                    "maxReturnMs=$maxReturnMs"
            )
        } finally {
            runCatching { fileA.delete() }
            runCatching { fileB.delete() }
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

    private fun eval(script: String): String? {
        val latch = CountDownLatch(1)
        var result: String? = null
        HtmlControllerHost.evalText(token, script) { text ->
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
        <body><h1 style="font-size:64px">HTML contract proof</h1><div id="count" style="font-size:48px">0</div>
        <script>
          var items = ['a', 'b', 'c'];
          document.getElementById('count').textContent = items.length;
        </script></body></html>
    """.trimIndent()

    // 1x1 red PNG.
    private val DOT_PNG = java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8" +
            "z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    )
}
