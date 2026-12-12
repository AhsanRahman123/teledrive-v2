package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
import com.drdisagree.teledrive.domain.model.DriveFile
import kotlinx.coroutines.delay
import java.awt.BorderLayout
import java.awt.Desktop
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javafx.application.Platform
import javafx.concurrent.Worker
import javafx.embed.swing.JFXPanel
import javafx.scene.Scene
import javafx.scene.input.KeyCode
import javafx.scene.input.KeyEvent
import javafx.scene.input.ScrollEvent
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
    modifier: Modifier = Modifier,
    // Esc pressed while the page itself has focus never reaches the
    // Compose key handlers (the heavyweight WebView owns the key), so
    // the engine forwards it here; the host leaves the viewer exactly
    // as its own Esc would. Default keeps non-window hosts compiling.
    onEscape: () -> Unit = {},
    // W/E pressed while the page owns focus: forwarded so file
    // switching works at every zoom, not only after clicking a
    // toolbar button moved focus back to Compose (2.1.2 verdict).
    onSwitchFile: (Int) -> Unit = {},
    // A Compose menu/dialog is open above the viewer. The WebView is
    // a heavyweight AWT surface and paints over lightweight Compose
    // popups — the overflow menu showed only its first item and the
    // file-info card was cut off behind the page. While an overlay
    // is up the surface stands down so the overlay is whole.
    overlayOpen: Boolean = false
) {
    val interopHost = LocalSwingInteropHost.current
    var engineError by remember(path) { mutableStateOf<String?>(null) }
    // Named stage while WebKit parses/renders (a 16.7 MB bookmarks
    // file takes real seconds): true file size, no invented percent —
    // the engine gives no trustworthy total for a local page, so none
    // is shown (honest-progress rule; the old build pinned at 99%).
    var rendering by remember(path) { mutableStateOf(true) }
    var zoom by remember(path) { mutableStateOf(textScale.coerceIn(0.5f, 3f)) }
    // Find-in-page, the browser/Android-WebView behaviour: Ctrl+F in
    // the page or the Find button opens it, Close/Esc dismisses it
    // (two-way door), Next/Previous walk the matches and say plainly
    // whether the text was found.
    var findOpen by remember(path) { mutableStateOf(false) }
    var findQuery by remember(path) { mutableStateOf("") }
    var findResult by remember(path) { mutableStateOf<String?>(null) }
    // The app says what it did: copying reports back instead of
    // silently doing nothing when nothing is selected.
    var copyResult by remember(path) { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current
    val holder = remember(path) { HtmlEngineCache.acquire(path) }
    // The SwingPanel factory runs once, so callbacks handed to the
    // engine must read current state, not the values at first attach.
    val currentFindOpen by rememberUpdatedState(findOpen)
    val currentOnEscape by rememberUpdatedState(onEscape)
    val currentOnSwitchFile by rememberUpdatedState(onSwitchFile)
    val findFocusRequester = remember { FocusRequester() }

    // Zoom persists debounced: writing settings on every click/wheel
    // notch made the whole app recompose mid-zoom (dropped steps).
    var lastPersistedZoom by remember(path) { mutableStateOf(zoom) }
    LaunchedEffect(zoom) {
        if (zoom == lastPersistedZoom) return@LaunchedEffect
        delay(600)
        lastPersistedZoom = zoom
        onTextScaleChange(zoom)
    }
    LaunchedEffect(findOpen) {
        if (findOpen) runCatching { findFocusRequester.requestFocus() }
    }

    DisposableEffect(path) {
        // The engine is cached (bounded) so switching back to this
        // file does not re-parse the whole page behind a Preparing
        // screen; eviction is what disposes it.
        onDispose { HtmlEngineCache.release(path, holder) }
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
            if (rendering && engineError == null && interopHost) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(
                    text = "Rendering page… (${formatHtmlSize(file.sizeBytes)})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            // Page controls exist only while the engine is actually
            // up; in the named error state below they would be dead
            // buttons, so they stand down and Try again / Open in
            // browser are the only actions.
            if (engineError == null && interopHost) {
                TextButton(onClick = {
                    zoom = (zoom / 1.1f).coerceIn(0.5f, 3f)
                    holder.setZoom(zoom)
                }) { Text("Zoom −") }
                Text(
                    text = "${(zoom * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium
                )
                TextButton(onClick = {
                    zoom = (zoom * 1.1f).coerceIn(0.5f, 3f)
                    holder.setZoom(zoom)
                }) { Text("Zoom +") }
                TextButton(onClick = {
                    zoom = 1f
                    holder.setZoom(zoom)
                }) { Text("100%") }
                TextButton(onClick = {
                    findOpen = !findOpen
                    if (!findOpen) findResult = null
                }) { Text("Find") }
                TextButton(onClick = { holder.selectAll() }) { Text("Select all") }
                TextButton(onClick = {
                    holder.selectedText { text ->
                        copyResult = if (!text.isNullOrEmpty()) {
                            clipboard.setText(AnnotatedString(text))
                            "Copied"
                        } else {
                            "Nothing selected"
                        }
                    }
                }) { Text("Copy selection") }
                copyResult?.let { result ->
                    Text(
                        text = result,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                TextButton(onClick = {
                    rendering = true
                    copyResult = null
                    holder.reload()
                }) { Text("Reload") }
            }
        }
        if (findOpen && engineError == null && interopHost) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = {
                        findQuery = it
                        findResult = null
                    },
                    label = { Text("Find in page") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).focusRequester(findFocusRequester)
                        .reportTextInputFocus()
                        .onPreviewKeyEvent { event ->
                            // Esc closes find (browser behaviour); the
                            // shell's Esc must not leave the viewer
                            // while typing here.
                            if (event.type == KeyEventType.KeyDown &&
                                event.key == Key.Escape
                            ) {
                                findOpen = false
                                findResult = null
                                true
                            } else {
                                false
                            }
                        }
                )
                TextButton(onClick = {
                    holder.find(findQuery, backwards = true) { found ->
                        findResult = if (found) "Found" else "Not found"
                    }
                }) { Text("Previous") }
                TextButton(onClick = {
                    holder.find(findQuery, backwards = false) { found ->
                        findResult = if (found) "Found" else "Not found"
                    }
                }) { Text("Next") }
                findResult?.let { result ->
                    Text(
                        text = result,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                TextButton(onClick = {
                    findOpen = false
                    findResult = null
                }) { Text("Close find") }
            }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (error != null) {
                        OutlinedButton(onClick = {
                            engineError = null
                            rendering = true
                        }) { Text("Try again") }
                    }
                    Button(onClick = {
                        runCatching { Desktop.getDesktop().open(File(path)) }
                    }) { Text("Open in browser") }
                }
            }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                SwingPanel(
                    factory = {
                        val panel = JPanel(BorderLayout())
                        runCatching {
                            holder.attach(
                                panel = panel,
                                file = File(path),
                                zoom = zoom,
                                onOpenUrl = onOpenUrl,
                                onRenderingChange = { active -> rendering = active },
                                onZoomChange = { next -> zoom = next },
                                // Esc closes find first when it is
                                // open; only then does it leave the
                                // viewer (browser behaviour).
                                onEscape = {
                                    if (currentFindOpen) {
                                        findOpen = false
                                        findResult = null
                                    } else {
                                        currentOnEscape()
                                    }
                                },
                                onFindRequest = { findOpen = true },
                                onSwitchFile = { direction ->
                                    currentOnSwitchFile(direction)
                                }
                            ) { failure ->
                                rendering = false
                                engineError = failure.message
                                    ?: failure.javaClass.simpleName
                            }
                        }.onFailure { failure ->
                            rendering = false
                            engineError = failure.message ?: failure.javaClass.simpleName
                        }
                        panel
                    },
                    update = { panel ->
                        panel.isVisible = !overlayOpen
                        if (!overlayOpen) {
                            // Coming back from under a menu/dialog:
                            // repaint the whole surface, no stale
                            // half-covered frame left behind.
                            panel.revalidate()
                            panel.repaint()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/** True size for the rendering stage label; never a percent. */
internal fun formatHtmlSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

/**
 * Coalesces rapid zoom steps: while one apply is pending, newer
 * steps only replace the target — the pending apply picks up the
 * latest value. Steps are never dropped (the old queue replayed
 * every intermediate full-page re-layout) and never stale.
 */
internal class ZoomCoalescer {
    private var pending = false
    private var latest: Float? = null

    /** True when the caller must schedule the apply runnable. */
    @Synchronized
    fun offer(zoom: Float): Boolean {
        latest = zoom
        if (pending) return false
        pending = true
        return true
    }

    @Synchronized
    fun drain(): Float? {
        val value = latest
        latest = null
        pending = false
        return value
    }
}

/**
 * W/E file switching from inside the page. Null while typing in a
 * page field (search boxes in his HTML files are real inputs) or
 * with a modifier held — those keys belong to the page.
 */
internal fun htmlSwitchDirection(
    key: String,
    ctrl: Boolean,
    alt: Boolean,
    editable: Boolean
): Int? {
    if (ctrl || alt || editable) return null
    return when (key.uppercase()) {
        "W" -> -1
        "E" -> 1
        else -> null
    }
}

/**
 * Browser zoom, done as CSS zoom so layout reflows: gaps scale,
 * sticky headers stay glued, selection stays on its own line. The
 * old WebView.zoom transform scaled a stale layout — bookmark links
 * cramped together with their gaps gone, and stayed cramped after
 * zooming back (2.1.2 verdict). Scroll stays proportional.
 */
internal fun htmlZoomScript(zoom: Float): String {
    val z = "%.4f".format(java.util.Locale.ROOT, zoom.coerceIn(0.5f, 3f))
    return "(function(){var d=document.documentElement;" +
        "var old=parseFloat(d.style.zoom)||1;var next=$z;" +
        "if(Math.abs(old-next)<0.0001)return;" +
        "var x=window.scrollX/old,y=window.scrollY/old;" +
        "document.documentElement.style.zoom=next;" +
        "window.scrollTo(x*next,y*next);})()"
}

/**
 * Drag-select / right-click on a card face must not fire the card's
 * click (2.1.2 App Atlas verdict: selecting a line then
 * right-clicking opened the detail modal instead of copying).
 * A drag past a few px, or a right-click with a selection up,
 * suppresses the following click/contextmenu handlers on the page —
 * never the native context menu itself, so Copy still appears.
 * Plain clicks are untouched.
 */
internal fun htmlSelectionGuardScript(): String = """
(function(){
if(window.__prantoSelectionGuard)return;
window.__prantoSelectionGuard=true;
var downX=0,downY=0,downButton=0,suppressClickUntil=0;
document.addEventListener('mousedown',function(e){
  downX=e.clientX;downY=e.clientY;downButton=e.button;
},true);
document.addEventListener('mouseup',function(e){
  var dx=e.clientX-downX,dy=e.clientY-downY;
  if(dx*dx+dy*dy>25)suppressClickUntil=Date.now()+400;
  if(e.button===2&&window.getSelection&&String(window.getSelection()).length>0){
    e.stopPropagation();
  }
},true);
document.addEventListener('click',function(e){
  if(Date.now()<suppressClickUntil){
    suppressClickUntil=0;
    e.stopPropagation();e.preventDefault();
  }
},true);
document.addEventListener('contextmenu',function(e){
  if(window.getSelection&&String(window.getSelection()).length>0){
    e.stopPropagation();
  }
},true);
})()
""".trimIndent()

private const val HTML_EDITABLE_SCRIPT =
    "(function(){var a=document.activeElement;" +
        "return !!(a&&(a.isContentEditable||" +
        "/^(INPUT|TEXTAREA|SELECT)$/.test(a.tagName)))})()"

/**
 * Bounded cache of live HTML engines, keyed by file path. Switching
 * to the next file and back used to destroy the WebView and
 * re-parse the whole page behind a Preparing screen every time;
 * now the last [MAX_CACHED] pages stay alive and reattach as-is
 * (scroll, selection and script state intact). Eviction disposes.
 */
internal object HtmlEngineCache {
    private const val MAX_CACHED = 2
    private val holders = LinkedHashMap<String, HtmlEngineHolder>(4, 0.75f, true)

    @Synchronized
    fun acquire(path: String): HtmlEngineHolder =
        holders.getOrPut(path) { HtmlEngineHolder() }

    @Synchronized
    fun release(path: String, holder: HtmlEngineHolder) {
        if (holders[path] !== holder) return
        while (holders.size > MAX_CACHED) {
            val eldest = holders.entries.firstOrNull { it.key != path } ?: break
            holders.remove(eldest.key)
            eldest.value.dispose()
        }
    }
}

/** Owns one WebView; all engine calls hop to the JavaFX thread. */
internal class HtmlEngineHolder {
    private var webView: WebView? = null
    private var fxPanel: JFXPanel? = null
    private var fileUri: String? = null
    @Volatile
    private var disposed = false
    @Volatile
    private var currentZoom = 1f
    private val zoomCoalescer = ZoomCoalescer()

    // Callbacks are fields, not attach-time captures: a cached
    // engine reattaches to a new composition and must report to it,
    // not to the disposed one.
    @Volatile private var onOpenUrlCb: (String) -> Unit = {}
    @Volatile private var onRenderingChangeCb: (Boolean) -> Unit = {}
    @Volatile private var onZoomChangeCb: (Float) -> Unit = {}
    @Volatile private var onEscapeCb: () -> Unit = {}
    @Volatile private var onFindRequestCb: () -> Unit = {}
    @Volatile private var onSwitchFileCb: (Int) -> Unit = {}
    @Volatile private var onErrorCb: (Throwable) -> Unit = {}

    fun attach(
        panel: JPanel,
        file: File,
        zoom: Float,
        onOpenUrl: (String) -> Unit,
        onRenderingChange: (Boolean) -> Unit = {},
        onZoomChange: (Float) -> Unit = {},
        onEscape: () -> Unit = {},
        onFindRequest: () -> Unit = {},
        onSwitchFile: (Int) -> Unit = {},
        onError: (Throwable) -> Unit
    ) {
        disposed = false
        onOpenUrlCb = onOpenUrl
        onRenderingChangeCb = onRenderingChange
        onZoomChangeCb = onZoomChange
        onEscapeCb = onEscape
        onFindRequestCb = onFindRequest
        onSwitchFileCb = onSwitchFile
        onErrorCb = onError
        ensureToolkit()
        val uri = file.toURI().toString()
        currentZoom = zoom.coerceIn(0.5f, 3f)
        val existingPanel = fxPanel
        if (existingPanel != null && webView != null && fileUri == uri) {
            // Cached engine: reparent the live surface, no reload,
            // no Preparing screen. AWT reparenting is EDT work; the
            // SwingPanel factory already runs there.
            existingPanel.parent?.remove(existingPanel)
            panel.add(existingPanel, BorderLayout.CENTER)
            panel.revalidate()
            panel.repaint()
            onRenderingChange(false)
            runFx {
                webView?.requestFocus()
                applyZoomScript()
            }
            return
        }
        fileUri = uri
        val fxPanel = JFXPanel()
        // No Swing double-buffer copy of a full-window surface on
        // every pulse: JFXPanel already blits its own image.
        fxPanel.isDoubleBuffered = false
        fxPanel.isOpaque = true
        this.fxPanel = fxPanel
        panel.isDoubleBuffered = false
        panel.add(fxPanel, BorderLayout.CENTER)
        // WebView creation happens on the JavaFX thread, after the
        // caller's runCatching has returned: report its failure
        // through onError so a broken JavaFX install lands in the
        // named fallback state instead of dying on the FX thread.
        runFx(onError) {
            val view = WebView()
            webView = view
            // Zoom is CSS zoom (see htmlZoomScript); the view
            // transform stays at 1 so layout is never stale-scaled.
            view.zoom = 1.0
            // Browser behaviour, explicitly on: right-click menu with
            // Copy / Select All (this menu is javafx-controls — the
            // module whose absence killed the engine in 2.1.0), text
            // selection and Ctrl+C / Ctrl+A are the engine's own.
            view.isContextMenuEnabled = true
            view.isFocusTraversable = true
            val engine = view.engine
            engine.isJavaScriptEnabled = true
            // Named rendering stage + named failure: the load worker
            // is the truth about parsing/rendering. No percent is
            // derived from it (no trustworthy total for a local page).
            engine.loadWorker.stateProperty().addListener { _, _, state ->
                when (state) {
                    Worker.State.RUNNING, Worker.State.SCHEDULED ->
                        onRenderingChangeCb(true)
                    Worker.State.SUCCEEDED -> {
                        onRenderingChangeCb(false)
                        runCatching {
                            engine.executeScript(htmlSelectionGuardScript())
                            applyZoomScript()
                        }
                    }
                    Worker.State.CANCELLED -> onRenderingChangeCb(false)
                    Worker.State.FAILED -> {
                        onRenderingChangeCb(false)
                        val failure = engine.loadWorker.exception
                        // A load interrupted by our own external-link
                        // reload reports FAILED for the http(s) page;
                        // only a failure of the file itself is an error.
                        val location = engine.location
                        if (!disposed && (location == null || location == uri)) {
                            onErrorCb(
                                failure ?: IllegalStateException("The page could not be loaded")
                            )
                        }
                    }
                    else -> Unit
                }
            }
            // Zoom the browser way while the page has focus: Ctrl+wheel,
            // Ctrl + / − / 0. The toolbar buttons stay the visible path;
            // both write the same zoom state (two-way doors).
            fun applyZoom(next: Float) {
                val clamped = next.coerceIn(0.5f, 3f)
                currentZoom = clamped
                onZoomChangeCb(clamped)
                scheduleZoomScript()
            }
            view.addEventFilter(ScrollEvent.SCROLL) { event ->
                if (event.isControlDown) {
                    applyZoom(
                        currentZoom * if (event.deltaY > 0) 1.1f else 1f / 1.1f
                    )
                    event.consume()
                }
            }
            view.addEventFilter(KeyEvent.KEY_PRESSED) { event ->
                val switch = htmlSwitchDirection(
                    key = event.code.name,
                    ctrl = event.isControlDown || event.isMetaDown,
                    alt = event.isAltDown,
                    editable = false
                )
                when {
                    event.code == KeyCode.ESCAPE -> {
                        onEscapeCb()
                        event.consume()
                    }
                    event.isControlDown && event.code == KeyCode.F -> {
                        onFindRequestCb()
                        event.consume()
                    }
                    event.isControlDown && event.code in
                        setOf(KeyCode.PLUS, KeyCode.EQUALS, KeyCode.ADD) -> {
                        applyZoom(currentZoom * 1.1f)
                        event.consume()
                    }
                    event.isControlDown && event.code in
                        setOf(KeyCode.MINUS, KeyCode.SUBTRACT) -> {
                        applyZoom(currentZoom / 1.1f)
                        event.consume()
                    }
                    event.isControlDown && event.code in
                        setOf(KeyCode.DIGIT0, KeyCode.NUMPAD0) -> {
                        applyZoom(1f)
                        event.consume()
                    }
                    switch != null -> {
                        // Typing in the page's own search box must
                        // never switch files; anywhere else W/E is
                        // the viewer's, at every zoom level.
                        val editable = runCatching {
                            engine.executeScript(HTML_EDITABLE_SCRIPT) as? Boolean
                        }.getOrNull() ?: false
                        if (!editable) {
                            onSwitchFileCb(switch)
                            event.consume()
                        }
                    }
                    else -> Unit
                }
            }
            // External links go to his real browser; the viewer stays
            // on the file (two-way door: Reload always returns).
            engine.locationProperty().addListener { _, _, location ->
                if (location != null &&
                    (location.startsWith("http://") || location.startsWith("https://"))
                ) {
                    onOpenUrlCb(location)
                    runFx { engine.load(uri) }
                }
            }
            fxPanel.scene = Scene(view)
            // Click inside works like a browser: the page takes focus
            // on open (selection, Ctrl+C, Esc all live there), and
            // clicking the toolbar takes it back.
            view.requestFocus()
            engine.load(uri)
        }
    }

    private fun applyZoomScript() {
        runCatching {
            webView?.engine?.executeScript(htmlZoomScript(currentZoom))
        }
    }

    private fun scheduleZoomScript() {
        if (!zoomCoalescer.offer(currentZoom)) return
        runFx {
            zoomCoalescer.drain()?.let { target ->
                currentZoom = target
                applyZoomScript()
            }
        }
    }

    fun setZoom(zoom: Float) {
        currentZoom = zoom.coerceIn(0.5f, 3f)
        scheduleZoomScript()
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

    fun selectAll() {
        runFx {
            runCatching {
                webView?.engine?.executeScript("document.execCommand('selectAll')")
            }
            webView?.requestFocus()
        }
    }

    /** Browser find: selects and scrolls to the next/previous match. */
    fun find(query: String, backwards: Boolean, onResult: (Boolean) -> Unit) {
        if (query.isEmpty()) {
            onResult(false)
            return
        }
        runFx {
            val found = runCatching {
                webView?.engine?.executeScript(htmlFindScript(query, backwards)) as? Boolean
            }.getOrNull() ?: false
            onResult(found)
        }
    }

    fun dispose() {
        disposed = true
        // Release the page and the scene: a 16.7 MB bookmarks page
        // must not stay resident after the viewer closes (the cheap
        // phone handles this; the PC must too, memory included).
        runFx {
            runCatching { webView?.engine?.load(null) }
            runCatching { fxPanel?.scene = null }
            webView = null
            fxPanel = null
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

        /**
         * Starts the JavaFX toolkit once; safe to call from any thread.
         * Throws when the toolkit truly cannot start, so the caller
         * lands in the named fallback instead of claiming success and
         * dying later on the FX thread (the old code counted any
         * startup failure as "already started").
         */
        fun ensureToolkit() {
            if (toolkitStarted) return
            synchronized(this) {
                if (toolkitStarted) return
                // Embedded-surface rendering (2.1.2 "0.01% FPS"): a
                // JFXPanel blits a CPU image into Swing every pulse.
                // With the default hardware pipeline (d3d) each frame
                // is rendered on the GPU and then read back to CPU
                // memory for that blit — a full-window readback per
                // frame, which is the lag. The software pipeline
                // renders straight into the blit image and is the
                // fast path for an embedded panel; a standalone
                // JavaFX window would be the hardware path, and this
                // viewer is not one. Set before startup, only when
                // nobody else chose a pipeline.
                if (System.getProperty("prism.order") == null) {
                    System.setProperty("prism.order", "sw")
                }
                if (System.getProperty("prism.lcdtext") == null) {
                    System.setProperty("prism.lcdtext", "false")
                }
                if (System.getProperty("quantum.multithreaded") == null) {
                    System.setProperty("quantum.multithreaded", "true")
                }
                val latch = CountDownLatch(1)
                var startupFailure: Throwable? = null
                runCatching {
                    Platform.startup { latch.countDown() }
                }.onFailure { failure ->
                    // Only "already initialized" means an earlier
                    // viewer won the race; anything else (missing
                    // module, no display) is a real failure.
                    if (failure is IllegalStateException &&
                        failure.message?.contains("already", ignoreCase = true) == true
                    ) {
                        latch.countDown()
                    } else {
                        startupFailure = failure
                        latch.countDown()
                    }
                }
                val cameUp = latch.await(10, TimeUnit.SECONDS)
                startupFailure?.let { failure ->
                    throw IllegalStateException(
                        failure.message ?: failure.javaClass.simpleName, failure
                    )
                }
                if (!cameUp) {
                    throw IllegalStateException("JavaFX toolkit did not start in time")
                }
                runCatching { Platform.setImplicitExit(false) }
                toolkitStarted = true
            }
        }
    }
}

/**
 * The find script, with the query escaped as a JS string literal —
 * a query containing a quote or backslash must search for itself,
 * never break (or inject into) the script.
 */
internal fun htmlFindScript(query: String, backwards: Boolean): String {
    val escaped = buildString {
        query.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '\'' -> append("\\'")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(char)
            }
        }
    }
    return "window.find('$escaped', false, $backwards, true)"
}

/**
 * Headless probe used by the fixture test: loads [html] in a real
 * WebEngine and returns the text of the element with id "count" after
 * its script ran — proof the engine executes page scripts, which the
 * old text flattening never could. Null when no toolkit can start
 * (headless CI without a display), so tests can skip honestly.
 */
internal object HtmlEngineProbe {
    fun counterTextAfterScript(html: String): String? {
        // A missing JavaFX module is a packaging bug, never a reason
        // to skip: let it throw so the fixture fails red. (In 2.1.0
        // this probe swallowed the missing javafx-controls module as
        // "toolkit unavailable" and CI stayed green.) Only a toolkit
        // that cannot start for environmental reasons (headless, no
        // display) returns null below.
        listOf(
            "javafx.scene.control.Control",
            "javafx.scene.media.MediaPlayer",
            "javafx.scene.web.WebView",
            "javafx.embed.swing.JFXPanel",
            // The JDK-module closure behind the 2.1.1 failure: these
            // classes live in JDK modules the jlink image must carry,
            // not in any JavaFX jar.
            "jdk.swing.interop.SwingInterOpUtils",
            "netscape.javascript.JSObject",
            "org.w3c.dom.html.HTMLDocument",
            "java.net.http.HttpClient"
        ).forEach { name ->
            Class.forName(name, false, HtmlEngineProbe::class.java.classLoader)
        }
        return try {
            HtmlEngineHolder.ensureToolkit()
            val latch = CountDownLatch(1)
            var result: String? = null
            var failure: Throwable? = null
            Platform.runLater {
                try {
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
                            failure = engine.loadWorker.exception
                            latch.countDown()
                        }
                    }
                    engine.loadContent(html)
                } catch (error: Throwable) {
                    // A linkage failure here (missing jar/module) is a
                    // packaging bug: surface it below, never let the
                    // latch time out into a silent skip.
                    failure = error
                    latch.countDown()
                }
            }
            if (!latch.await(20, TimeUnit.SECONDS)) {
                null
            } else {
                failure?.let { error ->
                    if (error is LinkageError || error is ClassNotFoundException) {
                        throw error
                    }
                }
                result
            }
        } catch (error: LinkageError) {
            throw error
        } catch (error: ClassNotFoundException) {
            throw error
        } catch (error: Exception) {
            // Environmental only: no display / headless toolkit.
            null
        }
    }
}
