package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.background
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
import ca.weblite.webview.JavascriptFunction
import ca.weblite.webview.WebViewPopupEvent
import ca.weblite.webview.WebViewPopupHandler
import ca.weblite.webview.swing.WebViewComponent
import com.drdisagree.teledrive.desktop.files.DesktopStoragePaths
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.WString
import kotlinx.coroutines.delay
import java.awt.BorderLayout
import java.awt.Desktop
import java.awt.GraphicsEnvironment
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.swing.JFrame
import javax.swing.JPanel
import javax.swing.SwingUtilities
import javax.swing.Timer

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
 * Engine choice, by evidence (2.1.5 study): the system Chromium —
 * Microsoft Edge WebView2 on Windows, already installed with Windows
 * 11 and drawn by the GPU — embedded through ca.weblite:webview
 * (swingwebview, MIT, one ~2 MB jar). The previous engine, JavaFX
 * WebView, was an old WebKit painted on the CPU through JFXPanel:
 * seconds to open simple pages, scroll/zoom as full-page CPU
 * repaints, and a "Rendering page…" label driven by a load worker
 * that a single hanging subresource pinned forever. JCEF would give
 * the same Chromium for +100–150 MB of bundled natives we would own
 * updates for; WebView2 is already on his PC, so nothing downloads
 * and the installer gets smaller. The surface is a heavyweight AWT
 * surface (like the video canvas), so it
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
    // Named load stage (a 16.7 MB bookmarks file takes real time):
    // true file size, no invented percent, and the stage is driven
    // by the page's own DOM-ready/load signals with a hard timeout —
    // never the old load-worker state that hung at "Rendering page…"
    // forever behind one slow subresource (honest-progress rule).
    var loadStage by remember(path) { mutableStateOf(HtmlLoadStage.RENDERING) }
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
    val fullscreen = com.drdisagree.teledrive.desktop.ui
        .LocalFullscreenController.current
    val currentFullscreen by rememberUpdatedState(fullscreen)
    // Escape ladder layer: find closes before fullscreen exits,
    // whether Esc arrives from Compose or the page bridge.
    DisposableEffect(fullscreen) {
        val unregister = fullscreen?.registerEscapeHandler {
            if (currentFindOpen) {
                findOpen = false
                findResult = null
                true
            } else {
                false
            }
        }
        onDispose { unregister?.invoke() }
    }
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
        onDispose {
            holder.detach()
            HtmlEngineCache.release(path, holder)
        }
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
            val loadLabel = htmlLoadLabel(loadStage, file.sizeBytes)
            if (loadLabel != null && engineError == null && interopHost) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(
                    text = loadLabel,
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
                    loadStage = HtmlLoadStage.RENDERING
                    copyResult = null
                    holder.reload()
                }) { Text("Reload") }
                if (fullscreen != null) {
                    TextButton(onClick = {
                        fullscreen.toggle(
                            com.drdisagree.teledrive.desktop.ui
                                .FullscreenSource.BUTTON
                        )
                    }) {
                        Text(
                            if (fullscreen.isFullscreen()) {
                                "Exit fullscreen"
                            } else {
                                "Fullscreen"
                            }
                        )
                    }
                }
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
            // the system web engine failed to start on this PC.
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
                            loadStage = HtmlLoadStage.RENDERING
                        }) { Text("Try again") }
                    }
                    Button(onClick = {
                        runCatching { Desktop.getDesktop().open(File(path)) }
                    }) { Text("Open in browser") }
                }
            }
        } else {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Color.White)
            ) {
                SwingPanel(
                    factory = {
                        // White stage, never the black/default-grey
                        // panel the switch transition used to show
                        // split against the white page (2.1.5).
                        val panel = JPanel(BorderLayout()).apply {
                            background = java.awt.Color.WHITE
                        }
                        runCatching {
                            holder.attach(
                                panel = panel,
                                file = File(path),
                                zoom = zoom,
                                onOpenUrl = onOpenUrl,
                                onLoadStageChange = { stage -> loadStage = stage },
                                onZoomChange = { next -> zoom = next },
                                // Esc closes find first when it is
                                // open; only then does it leave the
                                // viewer (browser behaviour).
                                onEscape = {
                                    // One ladder: find layer, then
                                    // fullscreen exit, only then
                                    // leave the viewer. Esc in
                                    // fullscreen must never leave
                                    // the viewer still borderless.
                                    val consumed = currentFullscreen
                                        ?.handleEscape() == true
                                    if (!consumed) {
                                        if (currentFindOpen) {
                                            findOpen = false
                                            findResult = null
                                        } else {
                                            currentOnEscape()
                                        }
                                    }
                                },
                                onFullscreenToggle = {
                                    currentFullscreen?.toggle(
                                        com.drdisagree.teledrive.desktop
                                            .ui.FullscreenSource.F_KEY
                                    )
                                },
                                onFindRequest = { findOpen = true },
                                onSwitchFile = { direction ->
                                    currentOnSwitchFile(direction)
                                },
                                // No fullscreen host API in the
                                // embedding library: the page's
                                // request is refused in-page and
                                // the file opens in his browser,
                                // where fullscreen works — never a
                                // stuck black pane.
                                onFullscreenRequest = {
                                    copyResult =
                                        "Fullscreen opens in your browser"
                                    onOpenUrl(File(path).toURI().toString())
                                }
                            ) { failure ->
                                loadStage = HtmlLoadStage.DONE
                                engineError = failure.message
                                    ?: failure.javaClass.simpleName
                            }
                        }.onFailure { failure ->
                            loadStage = HtmlLoadStage.DONE
                            engineError = failure.message ?: failure.javaClass.simpleName
                        }
                        panel
                    },
                    update = { panel ->
                        // Stand the HEAVYWEIGHT surface down, not
                        // the panel: Compose's interop placement
                        // owns panel visibility and re-shows it, so
                        // hiding the panel never hid the page —
                        // file info, the overflow menu and the
                        // Share toast all painted BEHIND the
                        // WebView2 surface (2.1.5). The child
                        // component's visibility is ours alone.
                        panel.isVisible = true
                        holder.setSurfaceVisible(!overlayOpen)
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

/**
 * Bounded cache of live HTML engines, keyed by file path. Switching
 * to the next file and back used to destroy the view and re-parse
 * the whole page behind a Preparing screen every time; now the last
 * [MAX_CACHED] pages stay alive and reattach as-is (scroll, selection
 * and script state intact). Eviction disposes. Both cached views
 * share one WebView2 browser process (same user-data folder), so the
 * second page costs a renderer, not a whole browser.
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
            // Never evict a holder whose pane is still composed
            // (mid-switch both panes live briefly): disposing it
            // blanked the page the user was switching TO and its
            // load label pinned with no surface under it (2.1.6).
            val eldest = holders.entries.firstOrNull {
                it.key != path && !it.value.isAttached
            } ?: break
            holders.remove(eldest.key)
            eldest.value.dispose()
        }
    }
}

/**
 * Owns one embedded system-Chromium view (WebView2 on Windows).
 * Swing-side work runs on the EDT; bridge and navigation callbacks
 * arrive on native threads and are marshalled there.
 */
internal class HtmlEngineHolder {
    private var component: WebViewComponent? = null
    private var fileUri: String? = null
    @Volatile
    private var disposed = false
    @Volatile
    private var failed = false
    @Volatile
    private var currentZoom = 1f
    private val zoomCoalescer = ZoomCoalescer()
    private var loadStage = HtmlLoadStage.DONE
    private var loadTimer: Timer? = null
    private var loadRetries = 0
    /** True while a composed pane owns this holder. */
    @Volatile
    var isAttached = false
        private set
    // Dispose is queued on the EDT; attach bumps the generation so
    // a queued dispose can never kill a surface that was reattached
    // (switch back) before the EDT ran it — that race blanked the
    // page and pinned its load label (2.1.6).
    @Volatile
    private var generation = 0L
    @Volatile
    private var surfaceVisible = true

    // Callbacks are fields, not attach-time captures: a cached
    // engine reattaches to a new composition and must report to it,
    // not to the disposed one.
    @Volatile private var onOpenUrlCb: (String) -> Unit = {}
    @Volatile private var onLoadStageChangeCb: (HtmlLoadStage) -> Unit = {}
    @Volatile private var onZoomChangeCb: (Float) -> Unit = {}
    @Volatile private var onEscapeCb: () -> Unit = {}
    @Volatile private var onFindRequestCb: () -> Unit = {}
    @Volatile private var onSwitchFileCb: (Int) -> Unit = {}
    @Volatile private var onFullscreenRequestCb: () -> Unit = {}
    @Volatile private var onFullscreenToggleCb: () -> Unit = {}
    @Volatile private var onErrorCb: (Throwable) -> Unit = {}

    fun attach(
        panel: JPanel,
        file: File,
        zoom: Float,
        onOpenUrl: (String) -> Unit,
        onLoadStageChange: (HtmlLoadStage) -> Unit = {},
        onZoomChange: (Float) -> Unit = {},
        onEscape: () -> Unit = {},
        onFindRequest: () -> Unit = {},
        onSwitchFile: (Int) -> Unit = {},
        onFullscreenRequest: () -> Unit = {},
        onFullscreenToggle: () -> Unit = {},
        onError: (Throwable) -> Unit
    ) {
        disposed = false
        isAttached = true
        generation++
        onOpenUrlCb = onOpenUrl
        onLoadStageChangeCb = onLoadStageChange
        onZoomChangeCb = onZoomChange
        onEscapeCb = onEscape
        onFindRequestCb = onFindRequest
        onSwitchFileCb = onSwitchFile
        onFullscreenRequestCb = onFullscreenRequest
        onFullscreenToggleCb = onFullscreenToggle
        onErrorCb = onError
        val uri = file.toURI().toString()
        currentZoom = zoom.coerceIn(0.5f, 3f)
        val existing = component
        if (existing != null && !failed && fileUri == uri) {
            // Cached engine: reparent the live surface, no reload,
            // no Preparing screen. AWT reparenting is EDT work; the
            // SwingPanel factory already runs there.
            existing.parent?.remove(existing)
            existing.isVisible = true
            surfaceVisible = true
            panel.add(existing, BorderLayout.CENTER)
            panel.revalidate()
            panel.repaint()
            onLoadStageChangeCb(loadStage)
            applyZoomScript()
            existing.requestFocusInWindow()
            return
        }
        // A different file, or Try again after a failed start: the
        // old surface goes away whole, never half-alive.
        disposeComponent()
        failed = false
        fileUri = uri
        try {
            ensureUserDataFolder()
            val view = WebViewComponent.create()
            view.background = java.awt.Color.WHITE
            // Born standing down if an overlay is already up.
            view.isVisible = surfaceVisible
            component = view
            // Browser behaviour, explicitly on: the engine's own
            // right-click menu (Copy / Select All), text selection
            // and Ctrl+C / Ctrl+A are Chromium's own.
            view.setDefaultContextMenuEnabled(true)
            // addJavascriptFunction, not the fire-and-forget
            // callback: on Windows CI the callback binding never
            // delivered (page rendered, eval answered, DOM-ready
            // message lost), while the function binding is the
            // maintained path. The page ignores the returned
            // promise; messages stay one-way.
            view.addJavascriptFunction(
                "__prantoHtmlBridge",
                object : JavascriptFunction {
                    override fun run(arg: String): String {
                        handleBridge(arg)
                        return ""
                    }
                }
            )
            view.addOnBeforeLoad(htmlBridgeScript())
            // External links go to his real browser; the viewer stays
            // on the file. Refusal leaves the page exactly as it was.
            view.setNavigationHandler { event ->
                when (htmlNavigationDecision(
                    event.url(), event.applicationInitiated()
                )) {
                    HtmlNavigationDecision.ALLOW -> {
                        val target = event.url()
                        if (!event.applicationInitiated() &&
                            target.startsWith("file:") &&
                            target.substringBefore('#') !=
                            fileUri?.substringBefore('#')
                        ) {
                            // A relative file link: the viewer moved;
                            // Reload and the load label follow it.
                            fileUri = target
                            onEdt { onLoadEvent(HtmlLoadEvent.START) }
                        }
                        true
                    }
                    HtmlNavigationDecision.OPEN_EXTERNAL -> {
                        val target = event.url()
                        onEdt { onOpenUrlCb(target) }
                        false
                    }
                    HtmlNavigationDecision.REFUSE -> false
                }
            }
            // window.open / target=_blank: same rule as links, never
            // an engine-owned window wandering off on its own.
            view.setPopupHandler(object : WebViewPopupHandler {
                override fun popupRequested(event: WebViewPopupEvent): Boolean {
                    val target = event.targetUrl()
                    if (htmlNavigationDecision(target, false) ==
                        HtmlNavigationDecision.OPEN_EXTERNAL
                    ) {
                        onEdt { onOpenUrlCb(target) }
                    }
                    return false
                }
            })
            onLoadEvent(HtmlLoadEvent.START)
            // URL before the surface joins the window: the native
            // peer attaches asynchronously on addNotify, and a
            // setUrl issued into that gap can be lost (the Windows
            // CI fixture sat on a blank page for exactly this).
            // Queued first, it is the peer's first navigation.
            view.setUrl(uri)
            panel.add(view, BorderLayout.CENTER)
            panel.revalidate()
            panel.repaint()
            view.requestFocusInWindow()
        } catch (failure: Throwable) {
            // No WebView2 runtime (stripped Windows), no WebKitGTK,
            // native load failure: the named fallback state with
            // Open in browser, never a crash and never a silent
            // download of a runtime.
            failed = true
            onLoadEvent(HtmlLoadEvent.LOAD_COMPLETE)
            onErrorCb(engineStartFailure(failure))
        }
    }

    private fun engineStartFailure(failure: Throwable): Throwable {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val detail = failure.message ?: failure.javaClass.simpleName
        return if (os.contains("win")) {
            IllegalStateException(
                "Microsoft Edge WebView2 could not start ($detail). " +
                    "It is part of Windows 11; if it was removed, " +
                    "installing Microsoft Edge brings it back.",
                failure
            )
        } else {
            failure
        }
    }

    private fun handleBridge(arg: String) {
        val message = parseHtmlBridgeMessage(arg) ?: return
        onEdt {
            if (disposed) return@onEdt
            when (message.kind) {
                HtmlBridgeKind.SWITCH -> onSwitchFileCb(message.value)
                HtmlBridgeKind.ESCAPE -> onEscapeCb()
                HtmlBridgeKind.FIND -> onFindRequestCb()
                HtmlBridgeKind.ZOOM_IN -> applyZoom(currentZoom * 1.1f)
                HtmlBridgeKind.ZOOM_OUT -> applyZoom(currentZoom / 1.1f)
                HtmlBridgeKind.ZOOM_RESET -> applyZoom(1f)
                HtmlBridgeKind.DOM_READY -> {
                    onLoadEvent(HtmlLoadEvent.DOM_READY)
                    // A fresh document starts at CSS zoom 1; put the
                    // viewer's zoom back before it is read.
                    applyZoomScript()
                }
                HtmlBridgeKind.LOAD_COMPLETE ->
                    onLoadEvent(HtmlLoadEvent.LOAD_COMPLETE)
                HtmlBridgeKind.FULLSCREEN -> onFullscreenRequestCb()
                HtmlBridgeKind.FULLSCREEN_TOGGLE -> onFullscreenToggleCb()
            }
        }
    }

    /** EDT only. Every stage change re-arms or stops the timeout. */
    private fun onLoadEvent(event: HtmlLoadEvent) {
        if (event == HtmlLoadEvent.START) loadRetries = 0
        loadStage = htmlLoadStageAfter(loadStage, event)
        onLoadStageChangeCb(loadStage)
        loadTimer?.stop()
        if (loadStage != HtmlLoadStage.DONE) {
            val timer = Timer(HTML_LOAD_TIMEOUT_MS) { onLoadTimeout() }
            timer.isRepeats = false
            loadTimer = timer
            timer.start()
        }
    }

    /**
     * EDT only. A first timeout with no DOM-ready means the
     * navigation was lost in the attach gap (blank page, label
     * pinned on switching): issue it once more. A second timeout
     * ends the label — Reload stays as the plain way out — instead
     * of "Still loading page…" forever.
     */
    private fun onLoadTimeout() {
        when (htmlLoadTimeoutAction(loadStage, loadRetries)) {
            HtmlLoadTimeoutAction.RETRY_NAVIGATION -> {
                loadRetries++
                loadStage = HtmlLoadStage.STILL_LOADING
                onLoadStageChangeCb(loadStage)
                loadTimer?.stop()
                val timer = Timer(HTML_LOAD_TIMEOUT_MS) { onLoadTimeout() }
                timer.isRepeats = false
                loadTimer = timer
                timer.start()
                val uri = fileUri
                val view = component
                if (uri != null && view != null) {
                    runCatching { view.setUrl(uri) }
                }
            }
            else -> onLoadEvent(HtmlLoadEvent.TIMEOUT)
        }
    }

    /** Pane left composition; the cached surface stays alive. */
    fun detach() {
        isAttached = false
    }

    /** Test seam for the cache eviction guard. */
    internal fun markAttachedForTest(attached: Boolean) {
        isAttached = attached
    }

    /**
     * Show/hide the heavyweight surface itself so Compose menus,
     * dialogs and toasts paint on top (see the SwingPanel update).
     */
    fun setSurfaceVisible(visible: Boolean) {
        if (surfaceVisible == visible && component != null) return
        surfaceVisible = visible
        onEdt {
            val view = component ?: return@onEdt
            if (view.isVisible != visible) {
                view.isVisible = visible
                if (visible) {
                    view.revalidate()
                    view.repaint()
                }
            }
        }
    }

    private fun applyZoom(next: Float) {
        val clamped = next.coerceIn(0.5f, 3f)
        currentZoom = clamped
        onZoomChangeCb(clamped)
        scheduleZoomScript()
    }

    private fun applyZoomScript() {
        runCatching { component?.eval(htmlZoomScript(currentZoom)) }
    }

    private fun scheduleZoomScript() {
        if (!zoomCoalescer.offer(currentZoom)) return
        onEdt {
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
        val view = component ?: return
        onEdt {
            onLoadEvent(HtmlLoadEvent.START)
            // location.reload keeps the page the viewer is actually
            // on (a relative file link may have moved it).
            runCatching { view.eval("location.reload()") }
                .onFailure { fileUri?.let { view.setUrl(it) } }
        }
    }

    /**
     * Runs [script] (which must `return` its value) in the page and
     * reports the string result, or null. evalAsync resolves with the
     * JSON.stringify'd value, hence the unquoting.
     */
    internal fun evalText(script: String, onResult: (String?) -> Unit) {
        val view = component
        if (view == null) {
            onResult(null)
            return
        }
        view.evalAsync(script).whenComplete { json, _ ->
            onEdt { onResult(parseJsonStringOrNull(json)) }
        }
    }

    fun selectedText(onResult: (String?) -> Unit) {
        evalText("return window.getSelection().toString();", onResult)
    }

    fun selectAll() {
        val view = component ?: return
        onEdt {
            runCatching { view.eval("document.execCommand('selectAll')") }
            view.requestFocusInWindow()
        }
    }

    /** Browser find: selects and scrolls to the next/previous match. */
    fun find(query: String, backwards: Boolean, onResult: (Boolean) -> Unit) {
        if (query.isEmpty()) {
            onResult(false)
            return
        }
        val view = component
        if (view == null) {
            onResult(false)
            return
        }
        view.evalAsync(htmlFindScript(query, backwards))
            .whenComplete { json, _ ->
                onEdt { onResult(json?.trim() == "true") }
            }
    }

    fun dispose() {
        disposed = true
        val gen = generation
        onEdt {
            // Reattached since this dispose was queued: the live
            // surface is not this dispose's to kill.
            if (generation == gen && !isAttached) disposeComponent()
        }
    }

    private fun disposeComponent() {
        loadTimer?.stop()
        loadTimer = null
        loadStage = HtmlLoadStage.DONE
        val view = component ?: return
        component = null
        // Release the page whole: a 16.7 MB bookmarks page must not
        // stay resident after the viewer closes (the cheap phone
        // handles this; the PC must too, memory included).
        runCatching { view.parent?.remove(view) }
        runCatching { view.dispose() }
    }

    private fun onEdt(block: () -> Unit) {
        if (SwingUtilities.isEventDispatchThread()) {
            block()
        } else {
            SwingUtilities.invokeLater(block)
        }
    }

    companion object {
        @Volatile
        private var userDataFolderSet = false

        /**
         * WebView2 keeps cookies/localStorage (the tracker's saved
         * state) in its user-data folder. Point it at the app's own
         * data directory so storage lives and dies with the app,
         * instead of the library default under %LOCALAPPDATA%.
         * The library reads WEBVIEW2_USER_DATA_FOLDER when the first
         * view is created, so set it in-process before that; if this
         * fails the default folder still persists storage.
         */
        fun ensureUserDataFolder() {
            if (userDataFolderSet) return
            synchronized(this) {
                if (userDataFolderSet) return
                userDataFolderSet = true
                val os = System.getProperty("os.name").orEmpty().lowercase()
                if (!os.contains("win")) return
                if (!System.getenv("WEBVIEW2_USER_DATA_FOLDER")
                        .isNullOrBlank()
                ) {
                    return
                }
                runCatching {
                    val dir = File(
                        DesktopStoragePaths().filesDir.parentFile,
                        "webview2"
                    ).apply { mkdirs() }
                    Kernel32Env.INSTANCE.SetEnvironmentVariableW(
                        WString("WEBVIEW2_USER_DATA_FOLDER"),
                        WString(dir.absolutePath)
                    )
                }
            }
        }
    }
}

/** The one kernel32 call the WebView2 user-data folder needs. */
private interface Kernel32Env : Library {
    fun SetEnvironmentVariableW(name: WString, value: WString): Boolean

    companion object {
        val INSTANCE: Kernel32Env by lazy {
            Native.load("kernel32", Kernel32Env::class.java)
        }
    }
}

/**
 * Probe used by the fixture test: loads [html] in the real system
 * engine, through the same holder the viewer uses, and returns the
 * text of the element with id "count" after its script ran — proof
 * the engine executes page scripts, which the old text flattening
 * never could. Null when no engine can start here (headless, no
 * WebView2/WebKitGTK), so tests can skip honestly; a missing jar is
 * a packaging bug and throws, never a skip.
 */
internal object HtmlEngineProbe {
    fun counterTextAfterScript(html: String): String? {
        Class.forName(
            "ca.weblite.webview.swing.WebViewComponent",
            false,
            HtmlEngineProbe::class.java.classLoader
        )
        if (GraphicsEnvironment.isHeadless()) return null
        val file = File.createTempFile("html-engine-probe", ".html")
        val holder = HtmlEngineHolder()
        var frame: JFrame? = null
        return try {
            file.writeText(html)
            val shown = CountDownLatch(1)
            var startFailure: Throwable? = null
            SwingUtilities.invokeAndWait {
                val panel = JPanel(BorderLayout())
                val window = JFrame("HTML engine probe")
                frame = window
                window.contentPane.add(panel, BorderLayout.CENTER)
                window.setSize(800, 600)
                window.isVisible = true
                holder.attach(
                    panel = panel,
                    file = file,
                    zoom = 1f,
                    onOpenUrl = {},
                    onLoadStageChange = { stage ->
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
            val bridgeShown = shown.await(20, TimeUnit.SECONDS)
            startFailure?.let { failure ->
                System.err.println(
                    "HtmlEngineProbe start failure: $failure"
                )
                if (failure is LinkageError ||
                    failure is ClassNotFoundException
                ) {
                    throw failure
                }
                return null
            }
            // Poll the counter itself: the bridge report and the
            // rendered page are separate proofs, and a failure must
            // say which one never arrived.
            val deadline = System.currentTimeMillis() + 20_000
            var result: String? = null
            while (result == null &&
                System.currentTimeMillis() < deadline
            ) {
                val resultLatch = CountDownLatch(1)
                holder.evalText(
                    "return document.getElementById('count')" +
                        "?.textContent;"
                ) { text ->
                    result = text
                    resultLatch.countDown()
                }
                resultLatch.await(5, TimeUnit.SECONDS)
                if (result == null) Thread.sleep(250)
            }
            System.err.println(
                "HtmlEngineProbe bridgeShown=$bridgeShown result=$result"
            )
            result
        } catch (error: LinkageError) {
            throw error
        } catch (error: ClassNotFoundException) {
            throw error
        } catch (error: Exception) {
            // Environmental only: no display / no system engine.
            null
        } finally {
            runCatching { holder.dispose() }
            runCatching {
                SwingUtilities.invokeLater { frame?.dispose() }
            }
            runCatching { file.delete() }
        }
    }
}
