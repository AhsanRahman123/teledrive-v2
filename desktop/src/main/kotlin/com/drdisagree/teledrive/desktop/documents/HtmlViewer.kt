package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
import com.drdisagree.teledrive.domain.model.DriveFile
import ca.weblite.webview.JavascriptFunction
import ca.weblite.webview.WebViewPopupEvent
import ca.weblite.webview.WebViewPopupHandler
import ca.weblite.webview.swing.WebViewComponent
import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.desktop.files.DesktopStoragePaths
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.WString
import java.awt.BorderLayout
import java.awt.Canvas
import java.awt.Font
import java.awt.Graphics
import java.awt.Desktop
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.GraphicsEnvironment
import java.awt.event.HierarchyEvent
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
    // DirectLook hosts its own switching (its overlay suspends
    // the preview route); there the bridge calls onSwitchFile
    // directly. In the full preview the bridge goes through
    // the one PreviewSwitchKeys dispatch, so typing/overlay
    // guards and outcome logging apply to page-focus W/E
    // exactly as to AWT/Compose presses (viewer overhaul).
    switchKeysLocal: Boolean = false,
    // Any overlay is open above the viewer: overflow menu,
    // snackbar, file info, rename, trash, copy/move, entry info.
    // The WebView is a heavyweight AWT surface and paints over
    // lightweight Compose popups; dialog windows were assumed to
    // sit above it as separate top-level windows, but his
    // recording showed the info card BEHIND the page (the
    // stand-down flipping as the menu closed re-raised the
    // WebView2 child window over the dialog). Slice 4: stand
    // down for every overlay; the stage shows a dimmed named
    // placeholder, never blank white, never the live page
    // fighting the dialog.
    overlayOpen: Boolean = false
) {
    val interopHost = LocalSwingInteropHost.current
    // Holder/zoom identity is the file id (2.1.12): the same file
    // at a new cache path keeps its engine/zoom; a different file
    // reusing a path inherits neither. Path remains in the
    // SwingPanel key below so a path change re-attaches.
    val viewerKey = htmlViewerKey(file.id, path)
    var engineError by remember(path) { mutableStateOf<String?>(null) }
    // Bumped when Reload finds no component / Try again: a new
    // SwingPanel node whose factory attaches a fresh controller.
    var engineRetryTick by remember(viewerKey) {
        androidx.compose.runtime.mutableIntStateOf(0)
    }
    // Named load stage (a 16.7 MB bookmarks file takes real time):
    // true file size, no invented percent, and the stage is driven
    // by the page's own DOM-ready/load signals with a hard timeout —
    // never the old load-worker state that hung at "Rendering page…"
    // forever behind one slow subresource (honest-progress rule).
    var loadStage by remember(path) { mutableStateOf(HtmlLoadStage.RENDERING) }
    // Per-file zoom (2.1.7): a new file starts at exactly 100% and
    // a file zoomed before remembers its own zoom. The old seed
    // was the one global text scale (DirectLook: its image zoom),
    // so zoom leaked from file to file. textScale /
    // onTextScaleChange stay in the signature for the hosts but
    // are deliberately not read or written here.
    var zoom by remember(viewerKey) {
        mutableStateOf(HtmlZoomStore.zoomFor(viewerKey))
    }
    // A web link never leaves silently (2.1.7): it asks first,
    // showing the real address, with copy as the other door.
    var pendingExternalUrl by remember(path) { mutableStateOf<String?>(null) }
    var moreMenuOpen by remember(path) { mutableStateOf(false) }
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
    val holder = remember(viewerKey) {
        HtmlEngineCache.acquire(viewerKey)
    }
    // The exact panel this composition attached, so a stale
    // dispose (holder already reused for the next file) can never
    // detach the live surface (slice 4).
    val attachedPanel = remember(viewerKey) {
        arrayOfNulls<JPanel>(1)
    }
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

    // Zoom is remembered only when the user actually changes it
    // (toolbar, keys, wheel): never written back on open, which
    // used to mint a stored 100% for every file merely viewed.
    fun rememberZoom(next: Float) {
        zoom = next
        HtmlZoomStore.remember(viewerKey, next)
    }
    LaunchedEffect(findOpen) {
        if (findOpen) {
            runCatching { findFocusRequester.requestFocus() }
        } else {
            // No stale yellow left on the page (slice 4).
            holder.clearFind()
        }
    }

    DisposableEffect(viewerKey) {
        // The engine is cached (bounded) so switching back to this
        // file does not re-parse the whole page behind a Preparing
        // screen; eviction is what disposes it.
        onDispose {
            holder.detach(attachedPanel[0])
            HtmlEngineCache.release(viewerKey, holder)
        }
    }

    // One retry door (Try again + Reload-with-no-component):
    // dispose the old surface whole and force a fresh SwingPanel
    // node so the factory builds a new controller and navigates
    // once showing: never a spinning chip over nothing.
    fun retryEngine() {
        holder.resetForRetry()
        engineError = null
        loadStage = HtmlLoadStage.RENDERING
        engineRetryTick++
    }

    fun reloadEngine() {
        copyResult = null
        when (holder.reload()) {
            HtmlReloadResult.NO_COMPONENT,
            HtmlReloadResult.NOT_ATTACHED -> retryEngine()
            HtmlReloadResult.RELOADED,
            HtmlReloadResult.RENAVIGATED ->
                loadStage = HtmlLoadStage.RENDERING
        }
    }

    // Every overlay stands the heavyweight surface down: host
    // overlays (see overlayOpen), our More menu, our link dialog.
    val effectiveOverlay = overlayOpen || moreMenuOpen ||
        pendingExternalUrl != null
    val currentOverlay by rememberUpdatedState(effectiveOverlay)
    Column(modifier = modifier.fillMaxSize()) {
        // Toolbar (2.1.7): the filename lives once, in the host
        // header — not repeated here. Grouped real buttons with a
        // neutral border (not a row of orange text links), one
        // unambiguous zoom readout with a labelled reset, the load
        // stage as a chip with true size, and groups that do not
        // fit move into More instead of clipping.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val plan = htmlToolbarPlan(
                maxWidth.value.toInt(), hasFullscreen = fullscreen != null
            )
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val loadLabel = htmlLoadLabel(loadStage, file.sizeBytes)
                if (loadLabel != null && engineError == null && interopHost) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        // Flexible + bounded: the chip ellipsizes
                        // at narrow widths, the controls (Reload
                        // always in row, slice 4) never clip.
                        modifier = Modifier.weight(1f, fill = false)
                            .widthIn(max = 300.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = 10.dp, vertical = 5.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = loadLabel,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else if (HtmlToolbarGroup.LINK_NOTE in plan.inRow &&
                    engineError == null && interopHost
                ) {
                    Text(
                        text = "Web links ask before opening your browser",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (engineError == null && interopHost) {
                    // Zoom cluster: one readout, labelled reset.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HtmlToolbarButton(
                            text = "−",
                            enabled = zoom > HTML_ZOOM_MIN
                        ) {
                            rememberZoom(htmlZoomStep(zoom, -1))
                            holder.setZoom(zoom)
                        }
                        Text(
                            text = "${kotlin.math.round(zoom * 100)}%",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.width(52.dp),
                            textAlign = androidx.compose.ui.text.style
                                .TextAlign.Center,
                            maxLines = 1
                        )
                        HtmlToolbarButton(
                            text = "+",
                            enabled = zoom < HTML_ZOOM_MAX
                        ) {
                            rememberZoom(htmlZoomStep(zoom, 1))
                            holder.setZoom(zoom)
                        }
                        HtmlToolbarButton(
                            text = "Reset 100%",
                            enabled = zoom != 1f
                        ) {
                            rememberZoom(1f)
                            holder.setZoom(zoom)
                        }
                    }
                    HtmlToolbarButton(
                        text = "Find",
                        selected = findOpen
                    ) {
                        findOpen = !findOpen
                        if (!findOpen) findResult = null
                    }
                    if (HtmlToolbarGroup.SELECT_COPY in plan.inRow) {
                        HtmlToolbarButton(text = "Select all") {
                            holder.selectAll()
                        }
                        HtmlToolbarButton(text = "Copy selection") {
                            holder.selectedText { text ->
                                copyResult = if (!text.isNullOrEmpty()) {
                                    clipboard.setText(AnnotatedString(text))
                                    "Copied"
                                } else {
                                    "Nothing selected"
                                }
                            }
                        }
                    }
                    copyResult?.let { result ->
                        // Bounded: an unplanned-width status text
                        // must never push the row into clipping.
                        Text(
                            text = result,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 110.dp)
                        )
                    }
                    if (HtmlToolbarGroup.RELOAD in plan.inRow) {
                        HtmlToolbarButton(text = "Reload") {
                            reloadEngine()
                        }
                    }
                    if (HtmlToolbarGroup.FULLSCREEN in plan.inRow &&
                        fullscreen != null
                    ) {
                        HtmlToolbarButton(
                            text = if (fullscreen.isFullscreen()) {
                                "Exit fullscreen"
                            } else {
                                "Fullscreen"
                            }
                        ) {
                            fullscreen.toggle(
                                com.drdisagree.teledrive.desktop.ui
                                    .FullscreenSource.BUTTON
                            )
                        }
                    }
                    if (plan.inOverflow.isNotEmpty()) {
                        Box {
                            HtmlToolbarButton(text = "More") {
                                moreMenuOpen = true
                            }
                            DropdownMenu(
                                expanded = moreMenuOpen,
                                onDismissRequest = { moreMenuOpen = false }
                            ) {
                                if (HtmlToolbarGroup.SELECT_COPY in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Select all") },
                                        onClick = {
                                            moreMenuOpen = false
                                            holder.selectAll()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Copy selection") },
                                        onClick = {
                                            moreMenuOpen = false
                                            holder.selectedText { text ->
                                                copyResult =
                                                    if (!text.isNullOrEmpty()) {
                                                        clipboard.setText(
                                                            AnnotatedString(text)
                                                        )
                                                        "Copied"
                                                    } else {
                                                        "Nothing selected"
                                                    }
                                            }
                                        }
                                    )
                                }
                                if (HtmlToolbarGroup.RELOAD in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Reload") },
                                        onClick = {
                                            moreMenuOpen = false
                                            reloadEngine()
                                        }
                                    )
                                }
                                if (HtmlToolbarGroup.FULLSCREEN in
                                    plan.inOverflow && fullscreen != null
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (fullscreen
                                                        .isFullscreen()
                                                ) {
                                                    "Exit fullscreen"
                                                } else {
                                                    "Fullscreen"
                                                }
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            fullscreen.toggle(
                                                com.drdisagree.teledrive
                                                    .desktop.ui
                                                    .FullscreenSource.BUTTON
                                            )
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "Web links ask before " +
                                                "opening your browser"
                                        )
                                    },
                                    onClick = { moreMenuOpen = false },
                                    enabled = false
                                )
                            }
                        }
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
                        holder.clearFind()
                    },
                    label = { Text("Find in page") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                        .widthIn(max = 900.dp)
                        .focusRequester(findFocusRequester)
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
                    holder.find(findQuery, backwards = true) { count ->
                        findResult = htmlFindResultLabel(count)
                    }
                }) { Text("Previous") }
                TextButton(onClick = {
                    holder.find(findQuery, backwards = false) { count ->
                        findResult = htmlFindResultLabel(count)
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
                        "This page could not be opened here: $error"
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
                            // Truly reload (slice 4, D39): dispose
                            // the old surface whole so the retry
                            // builds a fresh controller and
                            // navigates once showing — never the
                            // same holder into the same gap.
                            retryEngine()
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
                // Keyed by path (live-test F1): SwingPanel's
                // factory runs once per node identity, so an
                // unkeyed node kept the OLD file's engine/panel
                // on rapid E/W and the new holder never
                // attached — blank page, stuck Rendering,
                // Try again into the same gap. A new path is a
                // new node: factory attaches the new holder.
                key(viewerKey, path, engineRetryTick) {
                SwingPanel(
                    factory = {
                        // White stage, never the black/default-grey
                        // panel the switch transition used to show
                        // split against the white page (2.1.5).
                        val panel = JPanel(BorderLayout()).apply {
                            background = java.awt.Color.WHITE
                        }
                        attachedPanel[0] = panel
                        runCatching {
                            holder.attach(
                                panel = panel,
                                file = File(path),
                                zoom = zoom,
                                // Attach takes the CURRENT overlay
                                // state (2.1.12): a page attaching
                                // under an open dialog/snackbar
                                // starts stood down, never raised
                                // over it for one frame.
                                overlayOpen = currentOverlay,
                                overlayOpenProvider = {
                                    currentOverlay
                                },
                                onOpenUrl = { url -> pendingExternalUrl = url },
                                onLoadStageChange = { stage -> loadStage = stage },
                                onZoomChange = { next -> rememberZoom(next) },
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
                                    if (switchKeysLocal) {
                                        currentOnSwitchFile(direction)
                                    } else {
                                        val outcome =
                                            com.drdisagree.teledrive.desktop.window.PreviewSwitchKeys
                                                .dispatch(direction, "html-bridge")
                                        if (outcome ==
                                            com.drdisagree.teledrive.desktop.window.SwitchKeyOutcome.NO_HANDLER
                                        ) {
                                            currentOnSwitchFile(direction)
                                        }
                                    }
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
                                    pendingExternalUrl =
                                        File(path).toURI().toString()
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
                        holder.setSurfaceVisible(!effectiveOverlay)
                        if (!effectiveOverlay) {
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
    // External-link door (2.1.7): the real address, shown before
    // anything leaves the app. Open hands that exact address to
    // the browser; Copy keeps it here; Stay changes nothing.
    pendingExternalUrl?.let { url ->
        val isFile = url.startsWith("file:", ignoreCase = true)
        AlertDialog(
            onDismissRequest = { pendingExternalUrl = null },
            title = {
                Text(
                    if (isFile) {
                        "Open this file in your browser?"
                    } else {
                        "Open this link in your browser?"
                    }
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isFile) {
                            "Fullscreen for this page works in your " +
                                "browser. The file stays open here too."
                        } else {
                            "This link leaves Pranto Drive. " +
                                "The page stays open here."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    SelectionContainer {
                        Text(
                            text = url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    pendingExternalUrl = null
                    onOpenUrl(url)
                }) { Text("Open in browser") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(url))
                        copyResult = "Link copied"
                        pendingExternalUrl = null
                    }) { Text("Copy link") }
                    TextButton(onClick = { pendingExternalUrl = null }) {
                        Text("Stay here")
                    }
                }
            }
        )
    }
}

/**
 * One grouped toolbar button (2.1.7): a real outlined button in
 * neutral colours, compact height — not an orange text link.
 */
@Composable
private fun HtmlToolbarButton(
    text: String,
    enabled: Boolean = true,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        modifier = Modifier.height(36.dp)
    ) {
        Text(text = text, maxLines = 1)
    }
}

/**
 * Heavyweight stage surface (2.1.12): paints the named opening /
 * stand-down stage ABOVE the heavyweight WebView2 peer, which a
 * lightweight JLabel never could. The page component stays
 * visible underneath so navigation/paint proceed; this canvas
 * only covers it until first paint, then hides. Fallback: if the
 * canvas cannot show, the component itself is already visible,
 * so the page still appears (stage text is the only loss).
 */
private class HtmlStageCanvas : Canvas() {
    @Volatile var stageText: String = ""
    @Volatile var stageBackground: java.awt.Color =
        java.awt.Color.WHITE
    @Volatile var stageForeground: java.awt.Color =
        java.awt.Color(0x44, 0x44, 0x44)

    init {
        background = java.awt.Color.WHITE
        font = Font(Font.SANS_SERIF, Font.PLAIN, 14)
    }

    override fun paint(g: Graphics) {
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return
        g.color = stageBackground
        g.fillRect(0, 0, w, h)
        val text = stageText
        if (text.isEmpty()) return
        g.font = font
        g.color = stageForeground
        val metrics = g.fontMetrics
        var shown = text
        val maxWidth = (w - 48).coerceAtLeast(40)
        while (shown.length > 1 &&
            metrics.stringWidth(shown) > maxWidth
        ) {
            shown = shown.dropLast(2) + "\u2026"
        }
        val x = (w - metrics.stringWidth(shown)) / 2
        val y = (h - metrics.height) / 2 + metrics.ascent
        g.drawString(shown, x.coerceAtLeast(8), y)
    }

    override fun update(g: Graphics) {
        // No clear-then-paint: paint fills the whole canvas.
        paint(g)
    }
}

/**
 * Bounded cache of live HTML engines, keyed by file id (2.1.12; path before).
 * The last [MAX_CACHED] pages stay alive and reattach as-is
 * (scroll, selection and script state intact), so arrowing back
 * and forward through recent files is instant. A file beyond the
 * cache REUSES the eldest detached engine — navigating its live
 * WebView2 controller to the new file — instead of disposing it
 * and paying full controller creation on every switch, which was
 * the 2–6 s black/blank stage on tiny files. All cached views
 * share one WebView2 browser process (same user-data folder), so
 * each extra page costs a renderer, not a whole browser.
 */
internal object HtmlEngineCache {
    private const val MAX_CACHED = 4
    private val holders = LinkedHashMap<String, HtmlEngineHolder>(8, 0.75f, true)

    @Synchronized
    fun acquire(path: String): HtmlEngineHolder {
        val eldestDetached = holders.entries.firstOrNull {
            !it.value.isAttached
        }
        return when (htmlCacheAcquireDecision(
            hit = holders.containsKey(path),
            cachedCount = holders.size,
            maxCached = MAX_CACHED,
            hasDetached = eldestDetached != null
        )) {
            HtmlCacheAcquire.HIT -> holders.getValue(path)
            HtmlCacheAcquire.REUSE_DETACHED -> {
                // Reuse, never dispose-then-create: the eldest
                // detached holder keeps its controller and
                // navigates on attach. An attached holder is
                // never taken (mid-switch both panes live
                // briefly; stealing the outgoing page blanked
                // the file being switched TO, 2.1.6).
                val eldest = checkNotNull(eldestDetached)
                holders.remove(eldest.key)
                holders[path] = eldest.value
                eldest.value
            }
            HtmlCacheAcquire.CREATE_CACHED -> {
                val holder = HtmlEngineHolder()
                holders[path] = holder
                holder
            }
            HtmlCacheAcquire.CREATE_TRANSIENT -> {
                // Hard cap (2.1.9): all cached holders attached
                // in a switch burst. The cache never grows past
                // MAX_CACHED; this holder lives outside it and
                // is disposed on release instead of becoming a
                // 5th+ native surface to tear down under
                // pressure.
                SafeLog.w(
                    "HtmlViewer",
                    "engine cache full, transient holder"
                )
                HtmlEngineHolder()
            }
        }
    }

    @Synchronized
    fun release(path: String, holder: HtmlEngineHolder) {
        if (holders[path] !== holder) {
            // Transient holder (never cached): its pane is gone,
            // so dispose it through the quiesce path. A holder
            // reused under another path is live, never disposed
            // by a stale release.
            if (holders.values.none { it === holder }) {
                holder.dispose()
            }
            return
        }
        while (holders.size > MAX_CACHED) {
            val eldest = holders.entries.firstOrNull {
                it.key != path && !it.value.isAttached
            } ?: break
            holders.remove(eldest.key)
            eldest.value.dispose()
        }
    }

    /** Test isolation: drop every holder without disposing panes. */
    @Synchronized
    internal fun clearForTest() {
        holders.clear()
    }
}

/**
 * Owns one embedded system-Chromium view (WebView2 on Windows).
 * Swing-side work runs on the EDT; bridge and navigation callbacks
 * arrive on native threads and are marshalled there.
 */
internal class HtmlEngineHolder {
    private var component: WebViewComponent? = null
    // Written by native navigation callbacks, read on the EDT.
    @Volatile
    private var fileUri: String? = null
    @Volatile
    private var currentFile: File? = null
    /** Any bridge message this navigation: keys/find liveness. */
    @Volatile
    private var bridgeMessageSeen = false
    private var watchdogExtensions = 0
    /** Zoom eval waiting for the peer to show (reparent gap). */
    @Volatile
    private var pendingZoomEval = false
    /** Stand-up probe: page may need re-navigation after re-add. */
    @Volatile
    private var pendingStandUpProbe = false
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
    // Stage truth (2.1.7): the surface is shown only once a page
    // has painted, or while a previous page is still on it during
    // navigation. Before first paint the white panel carries a
    // named stage label — never the native black/blank flash.
    @Volatile
    private var pagePainted = false
    @Volatile
    private var previousPageVisible = false
    /**
     * The surface was detached/reparented/stood down since the
     * page painted: pagePainted is then a claim, not proof,
     * until a probe verifies the native peer (2026-12-24).
     */
    @Volatile
    private var detachedSincePaint = false
    private var reattachAttempts = 0
    private var panelRef: JPanel? = null
    // Heavyweight stage (2.1.12): a lightweight JLabel can never
    // paint over the heavyweight WebView2 peer, so the named
    // stage was hidden behind the black/blank first-paint flash
    // it existed to cover. A Canvas is heavyweight like the
    // surface and honours AWT z-order against it.
    private var stageLabel: HtmlStageCanvas? = null
    /** Queued-navigation watchdog re-arms used (bounded, 2.1.12). */
    private var queuedRearms = 0
    /** When the surface stood down; 0 = standing up. */
    @Volatile
    private var standDownSinceMs = 0L
    private var standDownTimer: Timer? = null
    /** Live overlay truth for the stand-down watchdog. */
    @Volatile
    private var overlayOpenProvider: () -> Boolean = { false }
    /**
     * Stamp of the current navigation start. Bridge DOM/load
     * reports stamped (at native arrival) before it belong to the
     * previous document and are dropped, so a queued stale
     * DOM-ready cannot mark a reload painted (2.1.12).
     */
    @Volatile
    private var navStartStampNs = 0L
    private var openingLabelText = ""
    // Slice 4 (Flaw A): navigation waits for the peer to show.
    private val pendingNavigation = HtmlPendingNavigation()
    @Volatile
    private var navStartedAtMs = 0L
    @Volatile
    private var currentFileSizeBytes = 0L
    @Volatile
    private var currentFileName = ""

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
        overlayOpen: Boolean = false,
        overlayOpenProvider: () -> Boolean = { false },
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
        // Attach takes the current overlay state (2.1.12) instead
        // of inheriting whatever a previous attachment left.
        surfaceVisible = !overlayOpen
        this.overlayOpenProvider = overlayOpenProvider
        if (overlayOpen) {
            standDownSinceMs = System.currentTimeMillis()
            armStandDownTimer()
        } else {
            standDownSinceMs = 0L
            standDownTimer?.stop()
        }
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
        currentFile = file
        bridgeMessageSeen = false
        watchdogExtensions = 0
        currentZoom = zoom.coerceIn(HTML_ZOOM_MIN, HTML_ZOOM_MAX)
        currentFileSizeBytes = file.length()
        currentFileName = file.name
        panelRef = panel
        if (!file.isFile) {
            // Named failure with Try again / Open in browser,
            // never an endless "Rendering page…" over blank.
            loadStage = HtmlLoadStage.DONE
            onLoadStageChangeCb(loadStage)
            onErrorCb(
                IllegalStateException(
                    "the page file is not on this PC yet"
                )
            )
            return
        }
        val existing = component
        if (existing != null && !failed) {
            // Live controller, two cases (2.1.7):
            //  - same file: reparent the painted page as-is, no
            //    reload, no Preparing screen (cache hit);
            //  - different file (cache reuse): navigate the SAME
            //    controller. The previous page stays on screen
            //    until the new one paints, and no controller is
            //    created or destroyed on the switch.
            existing.parent?.remove(existing)
            // Respect the current overlay state (2.1.9): attach
            // used to force surfaceVisible=true, so opening the
            // info card during/just after a switch re-raised the
            // page over the dialog.
            addToPanel(panel, existing, file)
            SafeLog.d(
                "HtmlViewer",
                "attach reuse file=${file.name} " +
                    "size=${file.length()} showing=${existing.isShowing} " +
                    "sameFile=${fileUri == uri} painted=$pagePainted"
            )
            if (fileUri == uri) {
                if (pagePainted) {
                    onLoadStageChangeCb(loadStage)
                    // Verified reattach: reparenting recreates
                    // the native peer, which may come back
                    // blank while pagePainted still says true
                    // (Bookmarks blank on return). Probe once
                    // showing; stage stays until proven.
                    detachedSincePaint = true
                    reattachAttempts = 0
                    pendingStandUpProbe = true
                    if (existing.isShowing && surfaceVisible) {
                        pendingStandUpProbe = false
                        probeAfterStandUp()
                    }
                    applyZoomScript()
                    // Bridge may have died with a stand-down /
                    // reparent while the page survived: re-inject
                    // (idempotent) so W/E/find are alive on the
                    // reused page without a reload.
                    nativeOnEdt { view ->
                        runCatching { view.eval(htmlBridgeScript()) }
                    }
                } else {
                    // Cached but never painted: navigate again,
                    // but only once the peer is showing — the
                    // old immediate setUrl here, inside the
                    // SwingPanel factory before interop placed
                    // the panel, is the lost navigation that
                    // stranded switches blank (slice 4).
                    onLoadEvent(HtmlLoadEvent.START)
                    navigate(uri)
                }
            } else {
                // Stage stays named until the NEW page paints:
                // after reparent the previous page may not be
                // on the surface at all, and hiding the stage
                // on that assumption was silent blank white.
                previousPageVisible = false
                detachedSincePaint = true
                pagePainted = false
                fileUri = uri
                onLoadEvent(HtmlLoadEvent.START)
                navigate(uri)
            }
            if (!pagePainted &&
                loadStage != HtmlLoadStage.DONE
            ) {
                armLoadTimerRemaining()
            }
            applyStageVisibility()
            panel.revalidate()
            panel.repaint()
            // No focus steal while an overlay stands the surface
            // down: raising the main window over the dialog was
            // part of the info-card-behind-HTML fault.
            if (surfaceVisible) existing.requestFocusInWindow()
            return
        }
        // First engine, or Try again after a failed start: the old
        // surface goes away whole, never half-alive.
        disposeComponent()
        failed = false
        fileUri = uri
        pagePainted = false
        previousPageVisible = false
        try {
            ensureUserDataFolder()
            val view = WebViewComponent.create()
            view.background = java.awt.Color.WHITE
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
            // External links ask first (the viewer shows the real
            // address); the viewer stays on the file. Refusal
            // leaves the page exactly as it was.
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
                            previousPageVisible = pagePainted
                            pagePainted = false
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
            // window.open / target=_blank (2.1.7): a file link opens
            // in this viewer, a real web link asks first, and an
            // empty/about:blank popup never leaves the app.
            view.setPopupHandler(object : WebViewPopupHandler {
                override fun popupRequested(event: WebViewPopupEvent): Boolean {
                    val target = event.targetUrl()
                    when (htmlPopupDecision(target)) {
                        HtmlPopupDecision.OPEN_IN_VIEWER -> onEdt {
                            fileUri = target
                            previousPageVisible = pagePainted
                            pagePainted = false
                            onLoadEvent(HtmlLoadEvent.START)
                            navigate(target)
                            applyStageVisibility()
                        }
                        HtmlPopupDecision.ASK_EXTERNAL ->
                            onEdt { onOpenUrlCb(target) }
                        HtmlPopupDecision.REFUSE -> Unit
                    }
                    return false
                }
            })
            // Navigate only once the peer is showing (slice 4):
            // removing/re-adding a heavyweight component destroys
            // and recreates its native peer, and a setUrl issued
            // into that gap can land on the dying controller or
            // be lost. The hierarchy listener delivers the queued
            // navigation the moment the surface shows — including
            // coming back from an overlay stand-down.
            view.addHierarchyListener { event ->
                if (event.changeFlags and
                    HierarchyEvent.SHOWING_CHANGED.toLong() != 0L &&
                    component?.isShowing == true
                ) {
                    if (disposed || failed) {
                        pendingNavigation.clear()
                        pendingZoomEval = false
                        pendingStandUpProbe = false
                    } else {
                        // Everything that must not eval/navigate
                        // into a reparenting peer lands here, the
                        // moment the peer shows (2.1.9).
                        pendingNavigation.onShowing()?.let { queued ->
                            issueNavigation(queued)
                        }
                        if (pendingZoomEval) {
                            pendingZoomEval = false
                            applyZoomScript()
                        }
                        if (pendingStandUpProbe) {
                            pendingStandUpProbe = false
                            probeAfterStandUp()
                        }
                    }
                }
            }
            onLoadEvent(HtmlLoadEvent.START)
            addToPanel(panel, view, file)
            SafeLog.d(
                "HtmlViewer",
                "attach fresh file=${file.name} " +
                    "size=${file.length()} showing=${view.isShowing}"
            )
            navigate(uri)
            applyStageVisibility()
            panel.revalidate()
            panel.repaint()
            if (surfaceVisible) view.requestFocusInWindow()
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

    /**
     * Put [view] and the stage label into [panel] as overlapping
     * layers: the label (named stage with true size) is what shows
     * before first paint; the surface replaces it the moment the
     * page paints. EDT only.
     */
    private fun addToPanel(panel: JPanel, view: WebViewComponent, file: File) {
        panel.layout = GridBagLayout()
        panel.background = java.awt.Color.WHITE
        val label = stageLabel ?: HtmlStageCanvas().also {
            stageLabel = it
        }
        openingLabelText =
            "Opening ${file.name} \u00b7 ${formatHtmlSize(file.length())}\u2026"
        label.stageText = openingLabelText
        label.stageBackground = java.awt.Color.WHITE
        label.stageForeground = java.awt.Color(0x44, 0x44, 0x44)
        label.parent?.remove(label)
        val constraints = GridBagConstraints().apply {
            gridx = 0
            gridy = 0
            weightx = 1.0
            weighty = 1.0
            fill = GridBagConstraints.BOTH
        }
        panel.add(view, constraints)
        panel.add(label, constraints)
        panel.setComponentZOrder(label, 0)
        panel.setComponentZOrder(view, 1)
    }

    /**
     * The one visibility rule for surface, stage label and panel
     * (2.1.7), EDT only: an in-window popup dims the stage; before
     * first paint the named label shows on white; during reuse
     * navigation the previous page stays; after paint, the page.
     * There is no state that shows black or blank white.
     */
    private fun applyStageVisibility() {
        val panel = panelRef
        val view = component
        // Reconcile with reality, never with the field alone
        // (2.1.12): a component parented to a stale panel, or
        // removed by interop while surfaceVisible said true,
        // is put back where this attachment lives.
        if (surfaceVisible && view != null && panel != null &&
            isAttached && view.parent !== panel
        ) {
            runCatching { view.parent?.remove(view) }
            currentFile?.let { file -> addToPanel(panel, view, file) }
        }
        if (!surfaceVisible) {
            // Dimmed NAMED stage under the dialog/menu (slice 4):
            // intentional-looking, never blank white and never
            // the live page fighting the overlay for z-order.
            // The component leaves the panel entirely (2.1.9):
            // isVisible=false on the wrapper did not hide the
            // native WebView2 child window, so the info card
            // painted behind the page. The controller stays
            // alive in the holder; stand-up re-adds it.
            if (view != null && view.parent != null) {
                runCatching { view.parent.remove(view) }
                pendingStandUpProbe = true
                detachedSincePaint = true
                reattachAttempts = 0
            }
            view?.isVisible = false
            panel?.background = java.awt.Color(0x8A, 0x8A, 0x8A)
            stageLabel?.let { label ->
                label.stageText = HTML_STAND_DOWN_LABEL
                label.stageBackground =
                    java.awt.Color(0x8A, 0x8A, 0x8A)
                label.stageForeground = java.awt.Color.WHITE
                label.isVisible = true
                label.repaint()
            }
        } else {
            // Stand-up: put the component back if stand-down
            // removed it. The hierarchy listener probes once it
            // shows and re-navigates only if the page is gone.
            if (view != null && view.parent == null &&
                panel != null && isAttached
            ) {
                currentFile?.let { file -> addToPanel(panel, view, file) }
            }
            panel?.background = java.awt.Color.WHITE
            stageLabel?.let { label ->
                label.stageText = openingLabelText
                label.stageBackground = java.awt.Color.WHITE
                label.stageForeground =
                    java.awt.Color(0x44, 0x44, 0x44)
                label.repaint()
            }
            val showPage = !htmlStageVisible(
                pagePainted = pagePainted,
                previousPageVisible = previousPageVisible,
                surfaceDetachedSincePaint = detachedSincePaint
            )
            // Surface always visible under the opaque stage label
            // (see addToPanel); the label is the stage, the page
            // replaces it at first paint.
            view?.isVisible = true
            stageLabel?.isVisible = !showPage
            if (showPage) {
                view?.revalidate()
                view?.repaint()
            }
        }
        panel?.revalidate()
        panel?.repaint()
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

    /**
     * Request a navigation (EDT only): issued now when the peer
     * is showing, queued until it shows otherwise (slice 4).
     * Switch timing starts here, so the DOM-ready log line is
     * the true switch-to-painted time on his PC.
     */
    private fun navigate(uri: String) {
        navStartedAtMs = System.currentTimeMillis()
        val showing = component?.isShowing == true
        val now = pendingNavigation.request(uri, showing)
        SafeLog.d(
            "HtmlViewer",
            "navigate file=$currentFileName showing=$showing " +
                if (now != null) "issued" else "queued until showing"
        )
        if (now != null) issueNavigation(now)
    }

    private fun issueNavigation(uri: String) {
        if (disposed) return
        val view = component ?: return
        runCatching { view.setUrl(uri) }.onFailure { failure ->
            SafeLog.w(
                "HtmlViewer",
                "setUrl failed file=$currentFileName",
                failure
            )
        }
    }

    private fun handleBridge(arg: String) {
        val message = parseHtmlBridgeMessage(arg) ?: return
        bridgeMessageSeen = true
        val gen = generation
        val arrivedNs = System.nanoTime()
        onEdt {
            // A DOM/load report that arrived before the current
            // navigation started is the previous document's,
            // however late the EDT runs it (reload race, 2.1.12).
            if ((message.kind == HtmlBridgeKind.DOM_READY ||
                    message.kind == HtmlBridgeKind.LOAD_COMPLETE) &&
                arrivedNs < navStartStampNs
            ) {
                SafeLog.w(
                    "HtmlViewer",
                    "stale pre-navigation dom/load dropped " +
                        "file=$currentFileName"
                )
                return@onEdt
            }
            // Generation-checked at execution (2.1.9): a late
            // message from the previous page/holder life must
            // not switch files or clear this navigation's
            // watchdog.
            if (disposed || generation != gen) return@onEdt
            when (message.kind) {
                HtmlBridgeKind.SWITCH -> onSwitchFileCb(message.value)
                HtmlBridgeKind.ESCAPE -> onEscapeCb()
                HtmlBridgeKind.FIND -> onFindRequestCb()
                HtmlBridgeKind.ZOOM_IN ->
                    applyZoom(htmlZoomStep(currentZoom, 1))
                HtmlBridgeKind.ZOOM_OUT ->
                    applyZoom(htmlZoomStep(currentZoom, -1))
                HtmlBridgeKind.ZOOM_WHEEL ->
                    applyZoom(htmlWheelZoom(currentZoom, message.value))
                HtmlBridgeKind.ZOOM_RESET -> applyZoom(1f)
                HtmlBridgeKind.DOM_READY -> {
                    // Identity first (slice 4, Flaw B): a late
                    // DOM-ready from the previous page must not
                    // mark this navigation painted or clear its
                    // watchdog over a blank page.
                    if (!htmlBridgeHrefMatches(message.href, fileUri)) {
                        SafeLog.w(
                            "HtmlViewer",
                            "stale dom ignored file=$currentFileName " +
                                "href=${message.href} uri=$fileUri"
                        )
                        return@onEdt
                    }
                    SafeLog.d(
                        "HtmlViewer",
                        "dom file=$currentFileName switchMs=" +
                            (System.currentTimeMillis() - navStartedAtMs)
                    )
                    // First paint: the surface replaces the stage
                    // label / previous page in one step.
                    pagePainted = true
                    previousPageVisible = false
                    detachedSincePaint = false
                    onLoadEvent(HtmlLoadEvent.DOM_READY)
                    applyStageVisibility()
                    // A fresh document starts at CSS zoom 1; put the
                    // viewer's zoom back before it is read.
                    applyZoomScript()
                }
                HtmlBridgeKind.LOAD_COMPLETE -> {
                    if (!htmlBridgeHrefMatches(message.href, fileUri)) {
                        SafeLog.w(
                            "HtmlViewer",
                            "stale load ignored file=$currentFileName"
                        )
                        return@onEdt
                    }
                    onLoadEvent(HtmlLoadEvent.LOAD_COMPLETE)
                }
                HtmlBridgeKind.FULLSCREEN -> onFullscreenRequestCb()
                HtmlBridgeKind.FULLSCREEN_TOGGLE -> onFullscreenToggleCb()
            }
        }
    }

    /** EDT only. Every stage change re-arms or stops the timeout. */
    private fun onLoadEvent(event: HtmlLoadEvent) {
        if (event == HtmlLoadEvent.START) {
            loadRetries = 0
            watchdogExtensions = 0
            queuedRearms = 0
            bridgeMessageSeen = false
            navStartStampNs = System.nanoTime()
        }
        loadStage = htmlLoadStageAfter(loadStage, event)
        onLoadStageChangeCb(loadStage)
        loadTimer?.stop()
        if (loadStage != HtmlLoadStage.DONE) {
            val timer = Timer(htmlLoadTimeoutMs(currentFileSizeBytes)) {
                onLoadTimeout()
            }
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
        // The watchdog belongs to the attachment (2.1.9): a
        // timer that outlived detach used to re-navigate a
        // detached/reused holder or error into a dead
        // composition.
        if (!isAttached || disposed) return
        if (pendingNavigation.pendingUri() != null) {
            // Navigation is queued until the peer shows (overlay
            // stand-down, panel not placed yet): it has not had
            // its chance, so re-arm instead of retrying into the
            // gap. Bounded (2.1.12): three re-arms, then FAIL
            // with Try again / Open in browser instead of a
            // label spinning forever over a peer that never shows.
            when (htmlQueuedWatchdogAction(queuedRearms)) {
                HtmlQueuedWatchdogAction.REARM -> {
                    queuedRearms++
                    SafeLog.w(
                        "HtmlViewer",
                        "watchdog queued re-arm $queuedRearms/" +
                            "$HTML_QUEUED_WATCHDOG_MAX_REARMS " +
                            "file=$currentFileName " +
                            "surfaceVisible=$surfaceVisible"
                    )
                    armLoadTimer()
                }
                HtmlQueuedWatchdogAction.FAIL -> {
                    SafeLog.w(
                        "HtmlViewer",
                        "watchdog queued navigation never showed " +
                            "file=$currentFileName"
                    )
                    pendingNavigation.clear()
                    failWatchdog()
                }
            }
            return
        }
        // Probe before failing (2.1.9): the page may be rendered
        // with only its bridge lost. A rendered page is accepted,
        // never errored over; a blank page retries once, then
        // fails honestly; an inconclusive probe extends the
        // window a bounded number of times.
        val gen = generation
        var probeAnswered = false
        val probeTimeout = Timer(PROBE_TIMEOUT_MS) {
            if (!probeAnswered) {
                probeAnswered = true
                onWatchdogProbe(gen, HtmlProbeOutcome.UNKNOWN)
            }
        }
        probeTimeout.isRepeats = false
        probeTimeout.start()
        evalText(
            "return document.readyState+'|'+location.href;"
        ) { result ->
            if (!probeAnswered) {
                probeAnswered = true
                probeTimeout.stop()
                onWatchdogProbe(
                    gen, htmlProbeOutcome(result, fileUri)
                )
            }
        }
    }

    /** Re-arm with whatever watchdog window remains. */
    private fun armLoadTimerRemaining() {
        loadTimer?.stop()
        val remaining = htmlWatchdogRemainingMs(
            navStartedAtMs = navStartedAtMs,
            nowMs = System.currentTimeMillis(),
            timeoutMs = htmlLoadTimeoutMs(currentFileSizeBytes)
        )
        val timer = Timer(remaining) { onLoadTimeout() }
        timer.isRepeats = false
        loadTimer = timer
        timer.start()
    }

    private fun armLoadTimer() {
        loadTimer?.stop()
        val timer = Timer(htmlLoadTimeoutMs(currentFileSizeBytes)) {
            onLoadTimeout()
        }
        timer.isRepeats = false
        loadTimer = timer
        timer.start()
    }

    /** EDT only; [gen] is the generation the timeout belonged to. */
    private fun onWatchdogProbe(gen: Long, probe: HtmlProbeOutcome) {
        when (htmlWatchdogDecision(
            isAttached = isAttached,
            disposed = disposed,
            generationCurrent = generation == gen,
            probe = probe,
            retriesUsed = loadRetries,
            extensionsUsed = watchdogExtensions
        )) {
            HtmlWatchdogDecision.NO_OP -> Unit
            HtmlWatchdogDecision.ACCEPT_PAINTED ->
                acceptPainted(probe)
            HtmlWatchdogDecision.EXTEND -> {
                watchdogExtensions++
                armLoadTimer()
            }
            HtmlWatchdogDecision.RETRY_NAVIGATION -> {
                loadRetries++
                loadStage = HtmlLoadStage.STILL_LOADING
                onLoadStageChangeCb(loadStage)
                armLoadTimer()
                SafeLog.w(
                    "HtmlViewer",
                    "watchdog retry file=$currentFileName " +
                        "afterMs=" +
                        (System.currentTimeMillis() - navStartedAtMs)
                )
                fileUri?.let { navigate(it) }
            }
            HtmlWatchdogDecision.FAIL -> failWatchdog()
        }
    }

    /** EDT only: a probe proved the page rendered; accept it. */
    private fun acceptPainted(probe: HtmlProbeOutcome) {
        SafeLog.d(
            "HtmlViewer",
            "watchdog probe painted file=$currentFileName " +
                "bridgeSeen=$bridgeMessageSeen"
        )
        pagePainted = true
        previousPageVisible = false
        detachedSincePaint = false
        // First accept acts as DOM-ready; a later probe (stage
        // already shown-still-loading) ends the label instead of
        // re-arming the watchdog over a painted page forever.
        if (loadStage == HtmlLoadStage.SHOWN_STILL_LOADING) {
            onLoadEvent(HtmlLoadEvent.TIMEOUT)
        } else {
            onLoadEvent(HtmlLoadEvent.DOM_READY)
        }
        applyStageVisibility()
        applyZoomScript()
        if (htmlShouldReinjectBridge(probe, bridgeMessageSeen)) {
            // Rendered but key-dead: put the bridge back into
            // the live page (idempotent script).
            nativeOnEdt { view ->
                runCatching { view.eval(htmlBridgeScript()) }
            }
        }
    }

    /** EDT only: the named FAIL state, Try again / Open browser. */
    private fun failWatchdog() {
        loadTimer?.stop()
        loadTimer = null
        loadStage = HtmlLoadStage.DONE
        onLoadStageChangeCb(loadStage)
        SafeLog.w(
            "HtmlViewer",
            "watchdog fail file=$currentFileName afterMs=" +
                (System.currentTimeMillis() - navStartedAtMs)
        )
        onErrorCb(
            IllegalStateException(
                "\"$currentFileName\" did not finish " +
                    "opening (${formatHtmlSize(currentFileSizeBytes)}). " +
                    "Try again, or open it in your browser."
            )
        )
    }

    /**
     * Probe shortly after a reload (2.1.12): a reload whose
     * DOM-ready bridge message is lost would otherwise sit on
     * the stage label until the full watchdog window, over a
     * page that already painted. A proven-painted page is
     * accepted; anything else leaves the watchdog in charge.
     */
    private fun probeAfterReload(gen: Long, navStampNs: Long) {
        val timer = Timer(RELOAD_PROBE_MS) {
            if (disposed || generation != gen || !isAttached ||
                navStartStampNs != navStampNs || pagePainted
            ) {
                return@Timer
            }
            evalText(
                "return document.readyState+'|'+location.href;"
            ) { result ->
                if (disposed || generation != gen ||
                    navStartStampNs != navStampNs || pagePainted
                ) {
                    return@evalText
                }
                val probe = htmlProbeOutcome(result, fileUri)
                if (probe == HtmlProbeOutcome.PAINTED) {
                    acceptPainted(probe)
                }
            }
        }
        timer.isRepeats = false
        timer.start()
    }

    /**
     * After stand-down removal and re-add, the native peer may
     * have been recreated blank. Probe once showing; only a
     * proven-blank page re-navigates, so a surviving controller
     * keeps its scroll/selection exactly.
     */
    private fun probeAfterStandUp() {
        if (disposed || !isAttached || !pagePainted) return
        val gen = generation
        var answered = false
        // Probe timeout = UNKNOWN, never silence: eval into a
        // just-recreated peer may never answer, and the old
        // no-answer path left blank white forever.
        val timeout = Timer(PROBE_TIMEOUT_MS) {
            if (!answered) {
                answered = true
                onReattachProbe(gen, HtmlProbeOutcome.UNKNOWN)
            }
        }
        timeout.isRepeats = false
        timeout.start()
        evalText(
            "return document.readyState+'|'+location.href;"
        ) { result ->
            if (!answered) {
                answered = true
                timeout.stop()
                onReattachProbe(
                    gen, htmlProbeOutcome(result, fileUri)
                )
            }
        }
    }

    /** EDT only: verdict of a verified-reattach probe. */
    private fun onReattachProbe(
        gen: Long,
        probe: HtmlProbeOutcome
    ) {
        if (disposed || generation != gen || !isAttached) return
        when (htmlReattachAction(probe, reattachAttempts)) {
            HtmlReattachAction.KEEP_PAINTED -> {
                detachedSincePaint = false
                reattachAttempts = 0
                applyStageVisibility()
                applyZoomScript()
            }
            HtmlReattachAction.RENAVIGATE -> {
                reattachAttempts++
                SafeLog.w(
                    "HtmlViewer",
                    "reattach probe $probe, re-navigating " +
                        "$reattachAttempts/" +
                        "$HTML_REATTACH_MAX_RENAVIGATIONS " +
                        "file=$currentFileName"
                )
                previousPageVisible = false
                pagePainted = false
                detachedSincePaint = true
                onLoadEvent(HtmlLoadEvent.START)
                fileUri?.let { navigate(it) }
                applyStageVisibility()
            }
            HtmlReattachAction.FAIL -> {
                previousPageVisible = false
                pagePainted = false
                failWatchdog()
                applyStageVisibility()
            }
        }
    }

    /**
     * Pane left composition; the cached surface stays alive.
     * The component is removed from its panel explicitly
     * (slice 4) instead of staying parented to a dying interop
     * panel until the next attach steals it. Identity-checked
     * by panel: a stale dispose arriving after this holder was
     * reused for the next file must not detach the live surface.
     */
    fun detach(panel: JPanel?) {
        if (panel != null && panelRef !== panel) {
            SafeLog.d(
                "HtmlViewer",
                "stale detach ignored file=$currentFileName"
            )
            return
        }
        isAttached = false
        detachedSincePaint = true
        // The watchdog timer stops with the attachment (it must
        // never act on a detached holder), but its CLOCK does
        // not reset: navStartedAtMs survives, and reattach
        // re-arms with the remaining window, so rapid
        // switching cannot keep a file pre-watchdog forever.
        loadTimer?.stop()
        loadTimer = null
        standDownTimer?.stop()
        standDownTimer = null
        standDownSinceMs = 0L
        onEdt {
            if (panel != null && panelRef !== panel) {
                return@onEdt
            }
            pendingNavigation.clear()
            pendingZoomEval = false
            pendingStandUpProbe = false
            runCatching { component?.parent?.remove(component) }
            runCatching { stageLabel?.parent?.remove(stageLabel) }
            panelRef = null
        }
    }

    /**
     * Try again truly reloads (slice 4, D39): the old surface is
     * disposed whole so the next attach builds a fresh
     * controller and navigates once showing, instead of
     * reattaching the same holder into the same gap that failed.
     */
    fun resetForRetry() {
        onEdt {
            pendingNavigation.clear()
            disposeComponent()
            failed = false
            pagePainted = false
            previousPageVisible = false
        }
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
        // No field-equality early return (2.1.12): the field can
        // say visible while interop removed/reparented the peer,
        // and the early return left the stage dimmed or the page
        // missing until the next overlay flip. Every call
        // reconciles the component against panel/isShowing.
        val wasVisible = surfaceVisible
        surfaceVisible = visible
        if (!visible && wasVisible) {
            standDownSinceMs = System.currentTimeMillis()
        }
        if (visible) {
            standDownSinceMs = 0L
            standDownTimer?.stop()
            standDownTimer = null
        }
        // Reconcile only when reality disagrees: this is called
        // on every recomposition, and repainting the panel each
        // time would flicker. Reality = parentage, not the field.
        val view = component
        val needsReconcile = wasVisible != visible ||
            view == null ||
            (visible && panelRef != null &&
                view.parent !== panelRef) ||
            (!visible && view.parent != null)
        if (!needsReconcile) {
            if (!visible && standDownTimer == null) {
                onEdt { armStandDownTimer() }
            }
            return
        }
        onEdt {
            applyStageVisibility()
            if (!visible) armStandDownTimer()
        }
    }

    /**
     * Stand-down watchdog (2.1.12), EDT only: if the surface has
     * been stood down past [HTML_STAND_DOWN_MAX_MS] and no overlay
     * is actually open, stand it back up and log instead of
     * leaving the dimmed stage up forever. A genuinely open
     * overlay re-arms the check.
     */
    private fun armStandDownTimer() {
        standDownTimer?.stop()
        if (surfaceVisible || !isAttached || disposed) return
        val timer = Timer(HTML_STAND_DOWN_MAX_MS.toInt()) {
            val since = standDownSinceMs
            val elapsed = if (since == 0L) {
                0L
            } else {
                System.currentTimeMillis() - since
            }
            when (htmlStandDownAction(
                stoodDownForMs = elapsed,
                overlayOpen = runCatching {
                    overlayOpenProvider()
                }.getOrDefault(false),
                isAttached = isAttached,
                disposed = disposed
            )) {
                HtmlStandDownAction.STAND_UP -> {
                    SafeLog.w(
                        "HtmlViewer",
                        "stand-down watchdog: stood down " +
                            "${elapsed}ms with no overlay, " +
                            "standing up file=$currentFileName"
                    )
                    surfaceVisible = true
                    standDownSinceMs = 0L
                    applyStageVisibility()
                    pendingStandUpProbe = true
                    if (component?.isShowing == true) {
                        pendingStandUpProbe = false
                        probeAfterStandUp()
                    }
                }
                HtmlStandDownAction.REARM -> armStandDownTimer()
                HtmlStandDownAction.NO_OP -> Unit
            }
        }
        timer.isRepeats = false
        standDownTimer = timer
        timer.start()
    }

    private fun applyZoom(next: Float) {
        val clamped = next.coerceIn(HTML_ZOOM_MIN, HTML_ZOOM_MAX)
        currentZoom = clamped
        onZoomChangeCb(clamped)
        scheduleZoomScript()
    }

    /**
     * Every native call goes through here (2.1.9): EDT only,
     * component re-read at execution time, generation checked
     * at execution time — never a view captured before queueing
     * that may since have been disposed or reused. [onDropped]
     * runs (on the EDT) when the call is gated out, so result
     * callbacks still answer.
     */
    private fun nativeOnEdt(
        onDropped: () -> Unit = {},
        block: (WebViewComponent) -> Unit
    ) {
        val gen = generation
        onEdt {
            val view = component
            if (disposed || generation != gen || view == null) {
                onDropped()
            } else {
                block(view)
            }
        }
    }

    private fun applyZoomScript() {
        val view = component ?: return
        if (!view.isShowing) {
            // No eval into a reparenting peer (2.1.9): the
            // cache-hit zoom eval used to fire into the gap
            // while remove/re-add destroyed the native peer.
            // Deferred until showing, like navigation.
            pendingZoomEval = true
            return
        }
        nativeOnEdt { current ->
            runCatching { current.eval(htmlZoomScript(currentZoom)) }
        }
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
        currentZoom = zoom.coerceIn(HTML_ZOOM_MIN, HTML_ZOOM_MAX)
        scheduleZoomScript()
    }

    /**
     * Reload, answering what it did (2.1.12). No component is a
     * named result the caller turns into the Try-again path;
     * it never leaves a spinning chip over nothing. A painted,
     * showing page reloads in place; anything else navigates
     * for real (queued until showing), because location.reload
     * on about:blank or into a hidden peer reloads nothing.
     * Either way a probe follows, and DOM/load reports stamped
     * before this reload are dropped as the old document's.
     */
    fun reload(): HtmlReloadResult {
        val decision = htmlReloadDecision(
            componentPresent = component != null,
            isAttached = isAttached,
            disposed = disposed,
            showing = component?.isShowing == true,
            pagePainted = pagePainted
        )
        if (decision == HtmlReloadResult.NO_COMPONENT ||
            decision == HtmlReloadResult.NOT_ATTACHED
        ) {
            SafeLog.w(
                "HtmlViewer",
                "reload $decision file=$currentFileName"
            )
            return decision
        }
        val gen = generation
        onEdt {
            if (disposed || generation != gen) return@onEdt
            val view = component ?: return@onEdt
            val wasPainted = pagePainted
            previousPageVisible = wasPainted
            pagePainted = false
            onLoadEvent(HtmlLoadEvent.START)
            applyStageVisibility()
            val uri = fileUri
            if (decision == HtmlReloadResult.RELOADED) {
                runCatching { view.eval("location.reload()") }
                    .onFailure { uri?.let { navigate(it) } }
            } else if (uri != null) {
                navigate(uri)
            }
            probeAfterReload(gen, navStartStampNs)
        }
        return decision
    }

    /**
     * Runs [script] (which must `return` its value) in the page and
     * reports the string result, or null. evalAsync resolves with the
     * JSON.stringify'd value, hence the unquoting.
     */
    internal fun evalText(script: String, onResult: (String?) -> Unit) {
        // EDT + generation-checked at execution (2.1.9): this
        // used to evalAsync directly on the caller's thread,
        // racing EDT setUrl/dispose.
        nativeOnEdt(onDropped = { onResult(null) }) { view ->
            view.evalAsync(script).whenComplete { json, _ ->
                onEdt { onResult(parseJsonStringOrNull(json)) }
            }
        }
    }

    fun selectedText(onResult: (String?) -> Unit) {
        evalText("return window.getSelection().toString();", onResult)
    }

    fun selectAll() {
        nativeOnEdt { view ->
            runCatching { view.eval("document.execCommand('selectAll')") }
            if (surfaceVisible) view.requestFocusInWindow()
        }
    }

    /**
     * Find in page: yellow highlights, current match scrolled
     * into view, true match count reported (slice 4).
     */
    fun find(query: String, backwards: Boolean, onResult: (Int) -> Unit) {
        if (query.isEmpty()) {
            onResult(0)
            return
        }
        nativeOnEdt(onDropped = { onResult(0) }) { view ->
            view.evalAsync(htmlFindScript(query, backwards))
                .whenComplete { json, _ ->
                    onEdt {
                        onResult(json?.trim()?.toIntOrNull() ?: 0)
                    }
                }
        }
    }

    /** Remove find highlights (find closed / query changed). */
    fun clearFind() {
        nativeOnEdt { view ->
            runCatching { view.eval(htmlFindClearScript()) }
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

    /**
     * Quiesce-before-dispose, leak-don't-free (2.1.9, crashes
     * C2/C3): dispose used to free the component on the EDT
     * while native callbacks/navigation/evalAsync could still
     * be in flight inside webview.dll. Now: stop the watchdog,
     * navigate to about:blank while still showing, remove from
     * the panel, park in the bounded graveyard, and only free
     * after a settle. If freeing throws, the component stays
     * parked (leaked) rather than being freed under live calls.
     * EDT only.
     */
    private fun disposeComponent() {
        pendingNavigation.clear()
        pendingZoomEval = false
        pendingStandUpProbe = false
        pagePainted = false
        previousPageVisible = false
        loadTimer?.stop()
        loadTimer = null
        loadStage = HtmlLoadStage.DONE
        val view = component ?: return
        component = null
        if (view.isShowing) {
            runCatching { view.setUrl("about:blank") }
        }
        runCatching { view.parent?.remove(view) }
        SafeLog.d(
            "HtmlViewer",
            "dispose quiesce file=$currentFileName"
        )
        graveyard.park(view)?.let { evicted ->
            // Longest-settled: free it to keep the bound.
            runCatching { evicted.dispose() }
        }
        val settle = Timer(DISPOSE_SETTLE_MS) {
            if (graveyard.remove(view)) {
                runCatching { view.dispose() }.onFailure { failure ->
                    SafeLog.w(
                        "HtmlViewer",
                        "dispose failed, leaking component",
                        failure
                    )
                    graveyard.park(view)
                }
            }
        }
        settle.isRepeats = false
        settle.start()
    }

    private fun onEdt(block: () -> Unit) {
        if (SwingUtilities.isEventDispatchThread()) {
            block()
        } else {
            SwingUtilities.invokeLater(block)
        }
    }

    companion object {
        private const val PROBE_TIMEOUT_MS = 1_500
        private const val RELOAD_PROBE_MS = 1_500
        private const val DISPOSE_SETTLE_MS = 350

        /** Quiescing components, bounded; see disposeComponent. */
        private val graveyard = HtmlGraveyard<WebViewComponent>(4)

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
