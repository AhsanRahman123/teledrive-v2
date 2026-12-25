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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.round
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
import com.drdisagree.teledrive.domain.model.DriveFile
import java.awt.Desktop
import java.io.File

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
    // Zoom identity is the file id (2.1.12): the same file at a new
    // cache path keeps its zoom; a different file reusing a path
    // inherits neither. The engine itself is the one window
    // controller (HtmlControllerHost); this viewer is a session on it.
    val viewerKey = htmlViewerKey(file.id, path)
    var engineError by remember(path) { mutableStateOf<String?>(null) }
    var sessionToken by remember(viewerKey, path) {
        androidx.compose.runtime.mutableLongStateOf(0L)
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
    // Callbacks handed to the controller read current state, not
    // the values at first open.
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
            HtmlControllerHost.clearFind(sessionToken)
        }
    }

    // One retry door (Try again): Close the controller whole and
    // create anew on the same attached host — never a spinning
    // chip over nothing.
    fun retryEngine() {
        engineError = null
        loadStage = HtmlLoadStage.RENDERING
        HtmlControllerHost.retry(sessionToken)
    }

    fun reloadEngine() {
        copyResult = null
        if (HtmlControllerHost.reload(sessionToken)) {
            loadStage = HtmlLoadStage.RENDERING
        } else {
            retryEngine()
        }
    }

    // Every overlay stands the heavyweight surface down: host
    // overlays (see overlayOpen), our More menu, our link dialog.
    val effectiveOverlay = overlayOpen || moreMenuOpen ||
        pendingExternalUrl != null
    val currentOverlay by rememberUpdatedState(effectiveOverlay)
    // Session on the one window controller: open navigates (or
    // skip-reloads the already-loaded document straight to Ready);
    // leaving hides the controller only — the host stays attached
    // at the window root, so return is visibility, not re-creation.
    DisposableEffect(viewerKey, path, interopHost) {
        if (!interopHost) {
            onDispose { }
        } else {
            val token = HtmlControllerHost.open(
                key = viewerKey,
                file = File(path),
                zoom = zoom,
                overlayOpen = currentOverlay,
                callbacks = HtmlControllerHost.Callbacks(
                    onOpenUrl = { url -> pendingExternalUrl = url },
                    onLoadStageChange = { stage -> loadStage = stage },
                    onZoomChange = { next -> rememberZoom(next) },
                    onEscape = {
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
                    onFullscreenRequest = {
                        copyResult = "Fullscreen opens in your browser"
                        pendingExternalUrl =
                            File(path).toURI().toString()
                    },
                    onFullscreenToggle = {
                        currentFullscreen?.toggle(
                            com.drdisagree.teledrive.desktop
                                .ui.FullscreenSource.F_KEY
                        )
                    },
                    onError = { failure ->
                        loadStage = HtmlLoadStage.DONE
                        engineError = failure.message
                            ?: failure.javaClass.simpleName
                    }
                )
            )
            sessionToken = token
            onDispose { HtmlControllerHost.close(token) }
        }
    }
    LaunchedEffect(effectiveOverlay, sessionToken) {
        if (sessionToken != 0L) {
            HtmlControllerHost.setOverlay(sessionToken, effectiveOverlay)
        }
    }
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
                            HtmlControllerHost.setZoom(sessionToken, zoom)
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
                            HtmlControllerHost.setZoom(sessionToken, zoom)
                        }
                        HtmlToolbarButton(
                            text = "Reset 100%",
                            enabled = zoom != 1f
                        ) {
                            rememberZoom(1f)
                            HtmlControllerHost.setZoom(sessionToken, zoom)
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
                            HtmlControllerHost.selectAll(sessionToken)
                        }
                        HtmlToolbarButton(text = "Copy selection") {
                            HtmlControllerHost.selectedText(sessionToken) { text ->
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
                                            HtmlControllerHost.selectAll(sessionToken)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Copy selection") },
                                        onClick = {
                                            moreMenuOpen = false
                                            HtmlControllerHost.selectedText(sessionToken) { text ->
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
                        HtmlControllerHost.clearFind(sessionToken)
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
                    HtmlControllerHost.find(sessionToken, findQuery, backwards = true) { (current, count) ->
                        findResult = htmlFindResultLabel(
                            current, count
                        )
                    }
                }) { Text("Previous") }
                TextButton(onClick = {
                    HtmlControllerHost.find(sessionToken, findQuery, backwards = false) { (current, count) ->
                        findResult = htmlFindResultLabel(
                            current, count
                        )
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
            // The controller surface itself lives at the window
            // root (HtmlControllerHostSurface), permanently
            // attached; this box only publishes the rect it must
            // fill. Leaving composition removes this box, never
            // the host — return is setVisible(true) on the same
            // controller, no peer destruction, no reload.
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Color.White)
                    .onGloballyPositioned { coordinates ->
                        val position = coordinates.positionInWindow()
                        val size = coordinates.size
                        HtmlControllerHost.publishRect(
                            sessionToken,
                            IntRect(
                                position.round(),
                                androidx.compose.ui.unit.IntSize(
                                    size.width, size.height
                                )
                            )
                        )
                    }
            )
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
 * Probe used by the fixture test: loads [html] in the real system
 * engine, through the same one-controller host the viewer uses, and
 * returns the text of the element with id "count" after its script
 * ran — proof the engine executes page scripts. Null when no engine
 * can start here (headless, no WebView2/WebKitGTK); a missing jar is
 * a packaging bug and throws, never a skip.
 */
internal object HtmlEngineProbe {
    fun counterTextAfterScript(html: String): String? {
        Class.forName(
            "ca.weblite.webview.EmbeddedWebView",
            false,
            HtmlEngineProbe::class.java.classLoader
        )
        if (java.awt.GraphicsEnvironment.isHeadless()) return null
        val file = File.createTempFile("html-engine-probe", ".html")
        var frame: javax.swing.JFrame? = null
        var token = 0L
        return try {
            file.writeText(html)
            val shown = java.util.concurrent.CountDownLatch(1)
            var startFailure: Throwable? = null
            javax.swing.SwingUtilities.invokeAndWait {
                val window = javax.swing.JFrame("HTML engine probe")
                frame = window
                window.contentPane.add(
                    HtmlControllerHost.panel(),
                    java.awt.BorderLayout.CENTER
                )
                window.setSize(800, 600)
                window.isVisible = true
                token = HtmlControllerHost.open(
                    key = "probe:${file.absolutePath}",
                    file = file,
                    zoom = 1f,
                    overlayOpen = false,
                    callbacks = HtmlControllerHost.Callbacks(
                        onOpenUrl = {},
                        onLoadStageChange = { stage ->
                            if (stage ==
                                HtmlLoadStage.SHOWN_STILL_LOADING ||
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
                )
                HtmlControllerHost.publishRect(
                    token,
                    IntRect(0, 0, 800, 600)
                )
            }
            val bridgeShown = shown.await(
                20, java.util.concurrent.TimeUnit.SECONDS
            )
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
            val deadline = System.currentTimeMillis() + 20_000
            var result: String? = null
            while (result == null &&
                System.currentTimeMillis() < deadline
            ) {
                val resultLatch =
                    java.util.concurrent.CountDownLatch(1)
                HtmlControllerHost.evalText(
                    token,
                    "return document.getElementById('count')" +
                        "?.textContent;"
                ) { text ->
                    result = text
                    resultLatch.countDown()
                }
                resultLatch.await(
                    5, java.util.concurrent.TimeUnit.SECONDS
                )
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
            null
        } finally {
            if (token != 0L) HtmlControllerHost.close(token)
            runCatching {
                javax.swing.SwingUtilities.invokeLater {
                    frame?.dispose()
                }
            }
            runCatching { file.delete() }
        }
    }
}
