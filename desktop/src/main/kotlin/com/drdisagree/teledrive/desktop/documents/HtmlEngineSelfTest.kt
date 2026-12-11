package com.drdisagree.teledrive.desktop.documents

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javafx.application.Platform
import javafx.concurrent.Worker
import javafx.embed.swing.JFXPanel
import javafx.scene.Scene
import javafx.scene.web.WebView
import javax.swing.JPanel
import kotlin.system.exitProcess

/**
 * Packaged-runtime proof for the HTML engine, run by the
 * `verifyHtmlEngineRuntime` Gradle task in CI with the app image's
 * own java binary and jars — never by the app itself.
 *
 * HTML failed three rounds because every check ran on a full JDK
 * while Pranto's PC runs the jlink image: first the JavaFX jars were
 * empty stubs, then the runtime lacked the JDK modules JavaFX
 * requires (`jdk.unsupported.desktop` and friends) and
 * `JFXPanel.setScene` died on `jdk/swing/interop/SwingInterOpUtils`.
 * This main walks the exact path the viewer walks — JFXPanel, Scene,
 * WebView, scripted styled page — and asserts the rendered result:
 * the script mutated the counter, the CSS computed, and the
 * JSObject/DOM bridges (jdk.jsobject / jdk.xml.dom) answer. Each
 * stage prints its name first, so a CI failure says which piece of
 * the closure is missing instead of just "engine broken".
 *
 * Exit 0 and `HTML_ENGINE_OK ... count=3` only when every stage
 * passed; any failure prints the stage and the throwable and exits 1
 * (2 on timeout). Needs a display: Windows/macOS CI desktop session,
 * Linux CI under xvfb-run.
 */
object HtmlEngineSelfTest {

    @JvmStatic
    fun main(args: Array<String>) {
        try {
            run()
        } catch (failure: Throwable) {
            println("HTML_ENGINE_FAILED ${failure.javaClass.name}: ${failure.message}")
            failure.printStackTrace()
            exitProcess(1)
        }
    }

    private fun run() {
        // Stage 1: the closure classes, named. A missing JDK module
        // fails here with the class name, before any toolkit noise.
        println("HTML_ENGINE_STAGE closure-classes")
        listOf(
            "javafx.scene.control.Control", // javafx-controls jar
            "javafx.scene.media.MediaPlayer", // javafx-media jar
            "javafx.scene.web.WebView", // javafx-web jar
            "javafx.embed.swing.JFXPanel", // javafx-swing jar
            "jdk.swing.interop.SwingInterOpUtils", // jdk.unsupported.desktop
            "netscape.javascript.JSObject", // jdk.jsobject
            "org.w3c.dom.html.HTMLDocument", // jdk.xml.dom
            "java.net.http.HttpClient" // java.net.http
        ).forEach { name ->
            Class.forName(name, false, HtmlEngineSelfTest::class.java.classLoader)
            println("HTML_ENGINE_CLASS_OK $name")
        }

        // Stage 2: the exact Swing-interop surface the viewer hosts.
        // Constructing the panel starts the JavaFX toolkit;
        // setScene below is where 2.1.1 died.
        println("HTML_ENGINE_STAGE jfxpanel")
        val panel = JPanel()
        val fxPanel = JFXPanel()
        panel.add(fxPanel)
        Platform.setImplicitExit(false)

        val latch = CountDownLatch(1)
        var result: String? = null
        var failure: Throwable? = null
        Platform.runLater {
            try {
                println("HTML_ENGINE_STAGE webview")
                val view = WebView()
                view.isContextMenuEnabled = true
                val engine = view.engine
                engine.isJavaScriptEnabled = true
                engine.loadWorker.stateProperty().addListener { _, _, state ->
                    when (state) {
                        Worker.State.SUCCEEDED -> {
                            try {
                                println("HTML_ENGINE_STAGE script-result")
                                val counter = engine.executeScript(
                                    "document.getElementById('count').textContent"
                                ) as? String
                                val color = engine.executeScript(
                                    "getComputedStyle(document.getElementById('count')).color"
                                ) as? String
                                // JSObject bridge (jdk.jsobject) and
                                // DOM bridge (jdk.xml.dom): both are
                                // separate JDK modules that were also
                                // absent from the 2.1.1 runtime.
                                val window = engine.executeScript("window")
                                val domText = engine.document
                                    ?.getElementById("count")?.textContent
                                result = "count=$counter color=$color " +
                                    "jsobject=${window?.javaClass?.name} dom=$domText"
                            } catch (error: Throwable) {
                                failure = error
                            } finally {
                                latch.countDown()
                            }
                        }
                        Worker.State.FAILED -> {
                            failure = engine.loadWorker.exception
                                ?: IllegalStateException("page load failed")
                            latch.countDown()
                        }
                        else -> Unit
                    }
                }
                fxPanel.scene = Scene(view)
                engine.loadContent(SELF_TEST_PAGE)
            } catch (error: Throwable) {
                failure = error
                latch.countDown()
            }
        }
        if (!latch.await(60, TimeUnit.SECONDS)) {
            println("HTML_ENGINE_FAILED timeout waiting for the page to render")
            exitProcess(2)
        }
        failure?.let { throw it }
        val rendered = result ?: error("engine produced no result")
        println("HTML_ENGINE_RESULT $rendered")
        check("count=3" in rendered) {
            "page script did not run to completion: $rendered"
        }
        check("rgb(255, 0, 0)" in rendered) {
            "page style did not compute: $rendered"
        }
        check("dom=3" in rendered) {
            "DOM bridge did not answer: $rendered"
        }
        println("HTML_ENGINE_OK $rendered")
        exitProcess(0)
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
