package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.DriveFile
import java.awt.BorderLayout
import java.awt.Desktop
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javafx.application.Platform
import javafx.embed.swing.JFXPanel
import javafx.scene.Scene
import javafx.scene.web.WebView
import javax.swing.JPanel

/**
 * True only inside a real AWT window composition, where Compose
 * provides its (internal) interop container and [SwingPanel] can host
 * a Swing component. The app root provides it; every other host —
 * the offscreen `runDesktopComposeUiTest` scene, a preview, any
 * future window that forgets — leaves it false, and [HtmlViewer]
 * degrades to its named engine-unavailable state instead of crashing
 * the composition with "LocalInteropContainer not provided" (the
 * 2026-12-11 CI failure). There is no public API to ask Compose
 * whether the interop container exists, so the host declares it.
 */
internal val LocalSwingInteropHost = staticCompositionLocalOf { false }

/** Marks [content] as hosted in a real window with Swing interop. */
@Composable
internal fun ProvideSwingInteropHost(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSwingInteropHost provides true) { content() }
}

/**
 * HTML like a browser (Pranto's binding order, field-test #15): real
 * styling and real scripts — app_reinstall_tracker.html must render with
 * working counters, not raw text.
 *
 * Engine choice, by evidence: JavaFX WebView (WebKit). The win jar is
 * ~33 MB and ships inside the installer, so it works offline on his PC.
 * JCEF/Chromium would add a ~150 MB native download at first run —
 * exactly the kind of silent online dependency this app must not have.
 * WebView is a heavyweight AWT surface (like the video canvas), so it
 * fills the pane and the toolbar lives in its own row above it, never
 * floating over the page. Selection, copy (Ctrl+C), links and click
 * inside/outside are the engine's own browser behaviour; external
 * http(s) links open in his real browser instead of navigating away
 * from the file.
 */
@Composable
fun HtmlViewer(
    file: DriveFile,
    path: String,
    textScale: Float,
    onTextScaleChange: (Float) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val interopHost = LocalSwingInteropHost.current
    var engineError by remember(path) { mutableStateOf<String?>(null) }
    var zoom by remember(path) { mutableStateOf(textScale.coerceIn(0.5f, 3f)) }
    val clipboard = LocalClipboardManager.current
    val holder = remember(path) { HtmlEngineHolder() }

    DisposableEffect(path) {
        onDispose { holder.dispose() }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = file.name,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            TextButton(onClick = {
                zoom = (zoom / 1.1f).coerceIn(0.5f, 3f)
                holder.setZoom(zoom)
                onTextScaleChange(zoom)
            }) { Text("Zoom −") }
            Text(
                text = "${(zoom * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(onClick = {
                zoom = (zoom * 1.1f).coerceIn(0.5f, 3f)
                holder.setZoom(zoom)
                onTextScaleChange(zoom)
            }) { Text("Zoom +") }
            TextButton(onClick = {
                zoom = 1f
                holder.setZoom(zoom)
                onTextScaleChange(zoom)
            }) { Text("100%") }
            TextButton(onClick = {
                holder.selectedText { text ->
                    if (!text.isNullOrEmpty()) {
                        clipboard.setText(AnnotatedString(text))
                    }
                }
            }) { Text("Copy selection") }
            TextButton(onClick = { holder.reload() }) { Text("Reload") }
        }
        val error = engineError
        if (error != null || !interopHost) {
            // Named degradation, never a crash: no interop host (test
            // scene / preview / a window that did not declare one) or
            // JavaFX itself failed to start on this PC.
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (error != null) {
                        "The HTML engine could not start on this PC: $error"
                    } else {
                        "The HTML engine is not available in this window."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "The file itself is fine. Open it in your browser to see it " +
                        "with its styling and scripts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = {
                    runCatching { Desktop.getDesktop().open(File(path)) }
                }) { Text("Open in browser") }
            }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                SwingPanel(
                    factory = {
                        val panel = JPanel(BorderLayout())
                        runCatching {
                            holder.attach(panel, File(path), zoom, onOpenUrl) { failure ->
                                engineError = failure.message
                                    ?: failure.javaClass.simpleName
                            }
                        }.onFailure { failure ->
                            engineError = failure.message ?: failure.javaClass.simpleName
                        }
                        panel
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/** Owns one WebView; all engine calls hop to the JavaFX thread. */
internal class HtmlEngineHolder {
    private var webView: WebView? = null
    private var fileUri: String? = null

    fun attach(
        panel: JPanel,
        file: File,
        zoom: Float,
        onOpenUrl: (String) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        ensureToolkit()
        val fxPanel = JFXPanel()
        panel.add(fxPanel, BorderLayout.CENTER)
        val uri = file.toURI().toString()
        fileUri = uri
        // WebView creation happens on the JavaFX thread, after the
        // caller's runCatching has returned: report its failure
        // through onError so a broken JavaFX install lands in the
        // named fallback state instead of dying on the FX thread.
        runFx(onError) {
            val view = WebView()
            webView = view
            view.zoom = zoom.toDouble()
            val engine = view.engine
            engine.isJavaScriptEnabled = true
            // External links go to his real browser; the viewer stays
            // on the file (two-way door: Reload always returns).
            engine.locationProperty().addListener { _, _, location ->
                if (location != null &&
                    (location.startsWith("http://") || location.startsWith("https://"))
                ) {
                    onOpenUrl(location)
                    runFx { engine.load(uri) }
                }
            }
            fxPanel.scene = Scene(view)
            engine.load(uri)
        }
    }

    fun setZoom(zoom: Float) {
        runFx { webView?.zoom = zoom.toDouble() }
    }

    fun reload() {
        val uri = fileUri ?: return
        runFx { webView?.engine?.load(uri) }
    }

    fun selectedText(onResult: (String?) -> Unit) {
        runFx {
            val text = runCatching {
                webView?.engine?.executeScript("window.getSelection().toString()") as? String
            }.getOrNull()
            onResult(text)
        }
    }

    fun dispose() {
        runFx {
            runCatching { webView?.engine?.load(null) }
            webView = null
        }
    }

    /**
     * Runs [block] on the JavaFX thread, or not at all when the
     * toolkit never started ([Platform.runLater] itself throws then,
     * which would crash toolbar clicks in the fallback state).
     */
    private fun runFx(onError: ((Throwable) -> Unit)? = null, block: () -> Unit) {
        if (!toolkitStarted) {
            onError?.invoke(IllegalStateException("JavaFX toolkit did not start"))
            return
        }
        runCatching {
            Platform.runLater {
                runCatching(block).onFailure { failure -> onError?.invoke(failure) }
            }
        }.onFailure { failure -> onError?.invoke(failure) }
    }

    companion object {
        @Volatile
        private var toolkitStarted = false

        /** Starts the JavaFX toolkit once; safe to call from any thread. */
        fun ensureToolkit() {
            if (toolkitStarted) return
            synchronized(this) {
                if (toolkitStarted) return
                val latch = CountDownLatch(1)
                runCatching {
                    Platform.startup { latch.countDown() }
                }.onFailure {
                    // Already started by an earlier viewer.
                    latch.countDown()
                }
                // Only claim success when the toolkit actually came
                // up; a timed-out start must reach the fallback
                // state, not a WebView that never appears.
                if (latch.await(10, TimeUnit.SECONDS)) {
                    runCatching { Platform.setImplicitExit(false) }
                    toolkitStarted = true
                }
            }
        }
    }
}

/**
 * Headless probe used by the fixture test: loads [html] in a real
 * WebEngine and returns the text of the element with id "count" after
 * its script ran — proof the engine executes page scripts, which the
 * old text flattening never could. Null when no toolkit can start
 * (headless CI without a display), so tests can skip honestly.
 */
internal object HtmlEngineProbe {
    fun counterTextAfterScript(html: String): String? = runCatching {
        HtmlEngineHolder.ensureToolkit()
        val latch = CountDownLatch(1)
        var result: String? = null
        Platform.runLater {
            val view = WebView()
            val engine = view.engine
            engine.isJavaScriptEnabled = true
            engine.loadWorker.stateProperty().addListener { _, _, state ->
                if (state == javafx.concurrent.Worker.State.SUCCEEDED) {
                    result = runCatching {
                        engine.executeScript(
                            "document.getElementById('count').textContent"
                        ) as? String
                    }.getOrNull()
                    latch.countDown()
                } else if (state == javafx.concurrent.Worker.State.FAILED) {
                    latch.countDown()
                }
            }
            engine.loadContent(html)
        }
        if (latch.await(20, TimeUnit.SECONDS)) result else null
    }.getOrNull()
}
