package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import ca.weblite.webview.AttachState
import ca.weblite.webview.EmbeddedWebView
import ca.weblite.webview.JavascriptFunction
import ca.weblite.webview.WebViewAttachListener
import ca.weblite.webview.WebViewPopupCallback
import ca.weblite.webview.WebViewSchemeHandler
import ca.weblite.webview.WebViewSchemeRequest
import ca.weblite.webview.WebViewSchemeResponse
import ca.weblite.webview.WebViewSchemeResponder
import ca.weblite.webview.WebViewSchemes
import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.desktop.files.DesktopStoragePaths
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.WString
import java.awt.Canvas
import java.awt.Color
import java.awt.Font
import java.awt.Graphics
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.io.File
import javax.swing.JPanel
import javax.swing.SwingUtilities
import javax.swing.Timer

/**
 * The WebView2 controller contract (2.1.16 HTML slice, methods §2):
 * ONE controller per app window, owned here, on ONE host Canvas that
 * stays attached in the window hierarchy for the window's whole life
 * ([HtmlControllerHostSurface] at the window root). Leaving the
 * viewer or opening an overlay hides the controller with
 * setVisible(false) only — never removal, reparenting or Close, the
 * three moves that destroyed the AWT peer under the old cached
 * holders and left return-to-HTML blank behind probe/watchdog
 * machinery. That machinery is deleted; load truth is the navigation
 * + bridge events matched by generation (see HtmlEngineLogic).
 *
 * removeNotify on the host Canvas is handle loss: the controller is
 * disposed and dropped, and the next open creates a new one. A closed
 * controller is never cached or reused.
 */
internal object HtmlControllerHost {

    class Callbacks(
        val onOpenUrl: (String) -> Unit,
        val onLoadStageChange: (HtmlLoadStage) -> Unit,
        val onZoomChange: (Float) -> Unit,
        val onEscape: () -> Unit,
        val onFindRequest: () -> Unit,
        val onSwitchFile: (Int) -> Unit,
        val onFullscreenRequest: () -> Unit,
        val onFullscreenToggle: () -> Unit,
        val onError: (Throwable) -> Unit
    )

    // Compose-facing placement: the viewer publishes its rect (window
    // px); the root surface follows it. Inactive = 1px at the corner,
    // still attached, controller invisible.
    var surfaceRect by mutableStateOf<IntRect?>(null)
        private set
    var sessionActive by mutableStateOf(false)
        private set
    // Compose-facing overlay truth (2.1.18): the root surface
    // shrinks to its 1px corner while a dialog/menu is open so
    // no heavyweight canvas can paint over the sheet. Written
    // on the EDT alongside the plain field below.
    var overlayOpenState by mutableStateOf(false)
        private set

    // Proof counters (CI gate + logs): creations must stay 1 across
    // open-leave-return; errors must stay 0.
    @Volatile var creations = 0
        private set
    @Volatile var removeNotifyCount = 0
        private set
    @Volatile var errorCount = 0
        private set
    @Volatile var lastReturnMs = -1L
        private set

    private var hostPanel: JPanel? = null
    private var hostCanvas: HostCanvas? = null
    private var stageCanvas: HtmlStageCanvas? = null
    private var controller: EmbeddedWebView? = null
    private var schemeReady: Boolean? = null

    @Volatile private var sessionToken = 0L
    private var callbacks: Callbacks? = null
    private var currentKey: String? = null
    private var currentFile: File? = null
    @Volatile private var docFolder: File? = null
    private var overlayOpen = false
    private var currentZoom = 1f

    private var generation = 0L
    private var loadedKey: String? = null
    private var loadedPainted = false
    private var currentNavUrl: String? = null
    private var loadStage = HtmlLoadStage.DONE
    private var loadTimer: Timer? = null
    private var navStartedAtMs = 0L
    private var pendingNavigate = false
    private val zoomCoalescer = ZoomCoalescer()

    private class HostCanvas : Canvas() {
        override fun addNotify() {
            super.addNotify()
            log("addNotify displayable=$isDisplayable showing=$isShowing")
            onEdt { ensureController() }
        }

        override fun removeNotify() {
            // Handle loss: the HWND the controller is bound to is
            // going away. Close first, drop every ref, create anew
            // on the next open — never reuse past this point.
            removeNotifyCount++
            log("removeNotify HANDLE LOSS count=$removeNotifyCount")
            dropController("removeNotify")
            super.removeNotify()
        }
    }

    /** EDT only. The one host panel, created once, never reparented. */
    internal fun panel(): JPanel {
        hostPanel?.let { return it }
        val canvas = HostCanvas().apply { background = Color.WHITE }
        val stage = HtmlStageCanvas()
        val panel = JPanel(GridBagLayout()).apply {
            background = Color.WHITE
        }
        val constraints = GridBagConstraints().apply {
            gridx = 0
            gridy = 0
            weightx = 1.0
            weighty = 1.0
            fill = GridBagConstraints.BOTH
        }
        panel.add(canvas, constraints)
        panel.add(stage, constraints)
        panel.setComponentZOrder(stage, 0)
        panel.setComponentZOrder(canvas, 1)
        canvas.addComponentListener(object : ComponentAdapter() {
            override fun componentResized(event: ComponentEvent) {
                syncBounds()
            }
        })
        hostCanvas = canvas
        stageCanvas = stage
        hostPanel = panel
        return panel
    }

    fun publishRect(token: Long, rect: IntRect) {
        if (token != sessionToken) return
        if (surfaceRect != rect) surfaceRect = rect
    }

    /**
     * Open [file] in the one controller. Returns the session token;
     * only the current token may publish rects or receive callbacks.
     * Already-loaded document: straight to Ready, visible, no reload.
     */
    fun open(
        key: String,
        file: File,
        zoom: Float,
        overlayOpen: Boolean,
        callbacks: Callbacks
    ): Long {
        val token = ++sessionToken
        onEdt {
            if (token != sessionToken) return@onEdt
            val startedAt = System.currentTimeMillis()
            this.callbacks = callbacks
            currentKey = key
            currentFile = file
            docFolder = file.parentFile
            this.overlayOpen = overlayOpen
            overlayOpenState = overlayOpen
            currentZoom = zoom.coerceIn(HTML_ZOOM_MIN, HTML_ZOOM_MAX)
            sessionActive = true
            if (!file.isFile) {
                fail(IllegalStateException(
                    "the page file is not on this PC yet"
                ))
                return@onEdt
            }
            if (htmlSkipReload(loadedKey, loadedPainted, key) &&
                controller != null
            ) {
                // Skip reload already loaded: no navigation, no
                // waiting for an event that will not come.
                loadStage = HtmlLoadStage.DONE
                callbacks.onLoadStageChange(loadStage)
                applyVisibility()
                lastReturnMs = System.currentTimeMillis() - startedAt
                log(
                    "open SKIP-RELOAD key=$key generation=$generation " +
                        "returnMs=$lastReturnMs creations=$creations"
                )
                return@onEdt
            }
            log("open key=$key file=${file.name} size=${file.length()}")
            navigateCurrent()
        }
        return token
    }

    /** Leave: hide only. The document stays loaded for return. */
    fun close(token: Long) {
        onEdt {
            if (token != sessionToken) return@onEdt
            sessionToken++
            sessionActive = false
            overlayOpen = false
            overlayOpenState = false
            surfaceRect = null
            callbacks = null
            loadTimer?.stop()
            controller?.let { runCatching { it.setVisible(false) } }
            log(
                "close hide-only generation=$generation " +
                    "creations=$creations"
            )
        }
    }

    fun setOverlay(token: Long, open: Boolean) {
        onEdt {
            if (token != sessionToken || overlayOpen == open) {
                return@onEdt
            }
            overlayOpen = open
            overlayOpenState = open
            applyVisibility()
            log("overlay open=$open visible=${controllerVisible()}")
        }
    }

    /** Try again: Close the controller whole, create anew, navigate. */
    fun retry(token: Long) {
        onEdt {
            if (token != sessionToken) return@onEdt
            dropController("retry")
            navigateCurrent()
        }
    }

    /** Reload the current document with a fresh generation. */
    fun reload(token: Long): Boolean {
        if (token != sessionToken || currentFile == null) return false
        onEdt {
            if (token != sessionToken) return@onEdt
            loadedPainted = false
            navigateCurrent()
        }
        return true
    }

    fun setZoom(token: Long, zoom: Float) {
        onEdt {
            if (token != sessionToken) return@onEdt
            currentZoom = zoom.coerceIn(HTML_ZOOM_MIN, HTML_ZOOM_MAX)
            scheduleZoomScript()
        }
    }

    fun selectAll(token: Long) = eval(token, "document.execCommand('selectAll')")

    fun clearFind(token: Long) = eval(token, htmlFindClearScript())

    fun selectedText(token: Long, onResult: (String?) -> Unit) =
        evalText(token, "return window.getSelection().toString();", onResult)

    fun find(
        token: Long,
        query: String,
        backwards: Boolean,
        onResult: (Pair<Int, Int>) -> Unit
    ) {
        if (query.isEmpty()) {
            onResult(0 to 0)
            return
        }
        evalText(token, htmlFindScript(query, backwards)) { result ->
            onResult(htmlFindParseResult(result))
        }
    }

    internal fun evalText(
        token: Long,
        script: String,
        onResult: (String?) -> Unit
    ) {
        onEdt {
            val view = controller
            if (token != sessionToken || view == null) {
                onResult(null)
                return@onEdt
            }
            runCatching { view.evalAsync(script) }
                .onSuccess { future ->
                    future.whenComplete { json, _ ->
                        onEdt { onResult(parseJsonStringOrNull(json)) }
                    }
                }
                .onFailure { onResult(null) }
        }
    }

    /** Test seam: identity of the loaded document, via the page. */
    internal fun evalLoadedText(onResult: (String?) -> Unit) =
        evalText(
            sessionToken,
            "return document.body ? document.body.innerText : '';",
            onResult
        )

    internal fun loadedKeyForTest(): String? = loadedKey
    internal fun isPaintedForTest(): Boolean = loadedPainted

    private fun eval(token: Long, script: String) {
        onEdt {
            if (token != sessionToken) return@onEdt
            runCatching { controller?.eval(script) }
        }
    }

    // ---- controller lifecycle (EDT only below) ----

    private fun ensureController(): EmbeddedWebView? {
        controller?.let { return it }
        val canvas = hostCanvas ?: return null
        if (!canvas.isDisplayable) return null
        return try {
            ensureUserDataFolder()
            registerSchemeOnce()
            val view = EmbeddedWebView.attach(canvas, true)
            creations++
            controller = view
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
            view.setNavigationCallback { url, _, _ ->
                onNavigationRequested(url)
            }
            view.setPopupCallback(object : WebViewPopupCallback {
                override fun onPopupRequested(
                    url: String, currentUrl: String, userGesture: Boolean,
                    width: Int, height: Int, features: String
                ): Boolean {
                    onPopup(url)
                    return false
                }

                override fun onPopupOpened(
                    popupId: Long, url: String, currentUrl: String,
                    userGesture: Boolean, width: Int, height: Int,
                    features: String
                ) = Unit

                override fun onPopupClosed(
                    popupId: Long, url: String, currentUrl: String
                ) = Unit
            })
            view.addOnAttachComplete(object : WebViewAttachListener {
                override fun onAttached(view: EmbeddedWebView) {
                    onEdt {
                        log(
                            "attached creations=$creations " +
                                "state=${view.attachState}"
                        )
                        syncBounds()
                        applyVisibility()
                        if (pendingNavigate) {
                            pendingNavigate = false
                            navigateCurrent()
                        }
                    }
                }

                override fun onAttachFailed(
                    view: EmbeddedWebView,
                    failure: Throwable
                ) {
                    onEdt {
                        dropController("attach-failed")
                        fail(engineStartFailure(failure))
                    }
                }
            })
            log(
                "controller created creations=$creations " +
                    "state=${view.attachState} scheme=$schemeReady"
            )
            view
        } catch (failure: Throwable) {
            controller = null
            fail(engineStartFailure(failure))
            null
        }
    }

    private fun dropController(reason: String) {
        val view = controller ?: return
        controller = null
        loadedKey = null
        loadedPainted = false
        pendingNavigate = false
        loadTimer?.stop()
        runCatching { view.setVisible(false) }
        runCatching { view.dispose() }
            .onFailure { log("dispose failed reason=$reason: $it") }
        log("controller closed reason=$reason creations=$creations")
    }

    private fun navigateCurrent() {
        val file = currentFile ?: return
        val view = ensureController()
        if (view == null) {
            // Canvas not displayable yet: addNotify re-enters here.
            pendingNavigate = true
            setStage(HtmlLoadStage.RENDERING)
            return
        }
        if (view.attachState == AttachState.PENDING) {
            pendingNavigate = true
            setStage(HtmlLoadStage.RENDERING)
            return
        }
        if (view.attachState == AttachState.FAILED) {
            dropController("attach-state-failed")
            fail(IllegalStateException("the HTML engine failed to start"))
            return
        }
        generation++
        val url = documentUrl(file, generation)
        currentNavUrl = url
        loadedPainted = false
        navStartedAtMs = System.currentTimeMillis()
        setStage(HtmlLoadStage.RENDERING)
        armLoadTimer(file.length())
        syncBounds()
        applyVisibility()
        log(
            "navigate generation=$generation url=$url " +
                "visible=${controllerVisible()} bounds=${boundsText()}"
        )
        runCatching { view.navigate(url) }.onFailure { failure ->
            fail(failure)
        }
    }

    private fun documentUrl(file: File, generation: Long): String =
        if (schemeReady == true) {
            htmlVirtualUrl(file.name, generation)
        } else {
            htmlUrlWithGeneration(file.toURI().toString(), generation)
        }

    private fun onNavigationRequested(url: String): Boolean {
        val g = htmlGenerationOf(url)
        if (g != null && g == generation) return true
        return when (htmlNavigationDecision(url, false)) {
            HtmlNavigationDecision.ALLOW -> {
                // Page-initiated move inside the document folder
                // (relative link): adopt it as the current document;
                // bridge reports match by URL, stale ones do not.
                onEdt {
                    currentNavUrl = url
                    loadedKey = null
                    loadedPainted = false
                    navStartedAtMs = System.currentTimeMillis()
                    setStage(HtmlLoadStage.RENDERING)
                    currentFile?.let { armLoadTimer(it.length()) }
                    applyVisibility()
                    log("navigate page-initiated url=$url")
                }
                true
            }
            HtmlNavigationDecision.OPEN_EXTERNAL -> {
                onEdt { callbacks?.onOpenUrl?.invoke(url) }
                false
            }
            HtmlNavigationDecision.REFUSE -> {
                log("navigate refused url=$url")
                false
            }
        }
    }

    private fun onPopup(url: String) {
        when (htmlPopupDecision(url)) {
            HtmlPopupDecision.OPEN_IN_VIEWER -> onEdt {
                val view = controller ?: return@onEdt
                generation++
                val target = htmlUrlWithGeneration(url, generation)
                currentNavUrl = target
                loadedKey = null
                loadedPainted = false
                navStartedAtMs = System.currentTimeMillis()
                setStage(HtmlLoadStage.RENDERING)
                currentFile?.let { armLoadTimer(it.length()) }
                applyVisibility()
                runCatching { view.navigate(target) }
            }
            HtmlPopupDecision.ASK_EXTERNAL ->
                onEdt { callbacks?.onOpenUrl?.invoke(url) }
            HtmlPopupDecision.REFUSE -> log("popup refused url=$url")
        }
    }

    private fun handleBridge(arg: String) {
        val message = parseHtmlBridgeMessage(arg) ?: return
        onEdt {
            val cb = callbacks ?: return@onEdt
            when (message.kind) {
                HtmlBridgeKind.SWITCH -> cb.onSwitchFile(message.value)
                HtmlBridgeKind.ESCAPE -> cb.onEscape()
                HtmlBridgeKind.FIND -> cb.onFindRequest()
                HtmlBridgeKind.ZOOM_IN -> applyZoom(
                    htmlZoomStep(currentZoom, 1)
                )
                HtmlBridgeKind.ZOOM_OUT -> applyZoom(
                    htmlZoomStep(currentZoom, -1)
                )
                HtmlBridgeKind.ZOOM_WHEEL -> applyZoom(
                    htmlWheelZoom(currentZoom, message.value)
                )
                HtmlBridgeKind.ZOOM_RESET -> applyZoom(1f)
                HtmlBridgeKind.DOM_READY -> {
                    if (!bridgeMatchesCurrent(message.href)) {
                        log(
                            "stale dom ignored href=${message.href} " +
                                "generation=$generation"
                        )
                        return@onEdt
                    }
                    loadedKey = currentKey
                    loadedPainted = true
                    log(
                        "dom generation=$generation paintedMs=" +
                            (System.currentTimeMillis() - navStartedAtMs)
                    )
                    setStage(HtmlLoadStage.SHOWN_STILL_LOADING)
                    applyVisibility()
                    applyZoomScript()
                }
                HtmlBridgeKind.LOAD_COMPLETE -> {
                    if (!bridgeMatchesCurrent(message.href)) {
                        log("stale load ignored href=${message.href}")
                        return@onEdt
                    }
                    setStage(HtmlLoadStage.DONE)
                }
                HtmlBridgeKind.FULLSCREEN -> cb.onFullscreenRequest()
                HtmlBridgeKind.FULLSCREEN_TOGGLE ->
                    cb.onFullscreenToggle()
            }
        }
    }

    private fun bridgeMatchesCurrent(href: String?): Boolean {
        val g = htmlGenerationOf(href)
        if (g != null) return g == generation
        val nav = currentNavUrl ?: return false
        return href != null &&
            href.substringBefore('#').substringBefore('?') ==
            nav.substringBefore('#').substringBefore('?')
    }

    private fun setStage(stage: HtmlLoadStage) {
        loadStage = stage
        if (stage == HtmlLoadStage.DONE) loadTimer?.stop()
        callbacks?.onLoadStageChange?.invoke(stage)
    }

    private fun armLoadTimer(sizeBytes: Long) {
        loadTimer?.stop()
        val gen = generation
        val timer = Timer(htmlLoadTimeoutMs(sizeBytes)) {
            if (gen != generation) return@Timer
            when (loadStage) {
                HtmlLoadStage.RENDERING -> {
                    // Stalled navigation: named failure with the
                    // last event, never an endless Rendering label.
                    log(
                        "stalled generation=$gen afterMs=" +
                            (System.currentTimeMillis() - navStartedAtMs)
                    )
                    fail(IllegalStateException(
                        "the page did not finish opening"
                    ))
                }
                HtmlLoadStage.SHOWN_STILL_LOADING ->
                    setStage(HtmlLoadStage.DONE)
                else -> Unit
            }
        }
        timer.isRepeats = false
        loadTimer = timer
        timer.start()
    }

    private fun fail(failure: Throwable) {
        errorCount++
        loadTimer?.stop()
        setStage(HtmlLoadStage.DONE)
        log("error count=$errorCount: ${failure.message}")
        callbacks?.onError?.invoke(failure)
    }

    private fun controllerVisible(): Boolean =
        sessionActive && !overlayOpen &&
            (surfaceRect?.let { it.width > 0 && it.height > 0 } ?: false)

    private fun applyVisibility() {
        val view = controller
        val visible = controllerVisible()
        // Bounds first, then visibility (contract order on show).
        if (visible) syncBounds()
        view?.let { runCatching { it.setVisible(visible) } }
        val stage = stageCanvas ?: return
        when (htmlStageKind(sessionActive, overlayOpen, loadedPainted)) {
            // Overlay open (2.1.18): no grey "paused" stage.
            // The surface leaves the rect (root composable) and
            // the dialog scrim dims the page area, matching the
            // PDF info sheet.
            HtmlStageKind.HIDDEN -> stage.isVisible = false
            HtmlStageKind.OPENING -> {
                val file = currentFile
                stage.stageText = if (file != null) {
                    "Opening ${file.name} · " +
                        "${formatHtmlSize(file.length())}…"
                } else {
                    ""
                }
                stage.stageBackground = Color.WHITE
                stage.stageForeground = Color(0x44, 0x44, 0x44)
                stage.isVisible = true
            }
        }
        stage.repaint()
        if (visible && loadedPainted) {
            runCatching { controller?.requestFocus() }
        }
    }

    private fun syncBounds() {
        val canvas = hostCanvas ?: return
        val view = controller ?: return
        if (canvas.width > 0 && canvas.height > 0) {
            runCatching {
                view.setBounds(0, 0, canvas.width, canvas.height)
            }
        }
    }

    private fun boundsText(): String {
        val canvas = hostCanvas ?: return "none"
        return "${canvas.width}x${canvas.height}"
    }

    private fun applyZoom(next: Float) {
        currentZoom = next.coerceIn(HTML_ZOOM_MIN, HTML_ZOOM_MAX)
        callbacks?.onZoomChange?.invoke(currentZoom)
        scheduleZoomScript()
    }

    private fun scheduleZoomScript() {
        if (!zoomCoalescer.offer(currentZoom)) return
        onEdt {
            zoomCoalescer.drain()?.let { applyZoomScript() }
        }
    }

    private fun applyZoomScript() {
        runCatching { controller?.eval(htmlZoomScript(currentZoom)) }
    }

    private fun registerSchemeOnce() {
        if (schemeReady != null) return
        schemeReady = try {
            if (!WebViewSchemes.isSupported()) {
                false
            } else {
                WebViewSchemes.register(
                    HTML_VIRTUAL_SCHEME,
                    object : WebViewSchemeHandler {
                        override fun handle(
                            request: WebViewSchemeRequest,
                            responder: WebViewSchemeResponder
                        ) {
                            responder.respond(serveVirtual(request.url()))
                        }
                    }
                )
                true
            }
        } catch (failure: Throwable) {
            log("virtual host unavailable, file urls: $failure")
            false
        }
    }

    /** Serve only the current document folder; nothing else on disk. */
    private fun serveVirtual(url: String): WebViewSchemeResponse {
        val root = docFolder ?: return WebViewSchemeResponse.text(
            404, "no document"
        )
        val resolved = htmlVirtualPathResolve(root.absolutePath, url)
            ?: return WebViewSchemeResponse.text(403, "outside folder")
        val file = File(resolved)
        val canonicalRoot = root.canonicalPath
        if (!file.canonicalPath.startsWith(
                canonicalRoot + File.separator
            ) && file.canonicalPath != canonicalRoot
        ) {
            return WebViewSchemeResponse.text(403, "outside folder")
        }
        if (!file.isFile) {
            return WebViewSchemeResponse.text(404, "not found")
        }
        return try {
            WebViewSchemeResponse.ok(
                htmlMimeFor(file.name), file.readBytes()
            )
        } catch (failure: Throwable) {
            WebViewSchemeResponse.text(500, "read failed")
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

    private var userDataFolderSet = false

    /** WebView2 storage lives with the app, set before first create. */
    private fun ensureUserDataFolder() {
        if (userDataFolderSet) return
        userDataFolderSet = true
        val os = System.getProperty("os.name").orEmpty().lowercase()
        if (!os.contains("win")) return
        if (!System.getenv("WEBVIEW2_USER_DATA_FOLDER")
                .isNullOrBlank()
        ) return
        runCatching {
            val dir = File(
                DesktopStoragePaths().filesDir.parentFile, "webview2"
            ).apply { mkdirs() }
            Kernel32Env.INSTANCE.SetEnvironmentVariableW(
                WString("WEBVIEW2_USER_DATA_FOLDER"),
                WString(dir.absolutePath)
            )
        }
    }

    private fun log(message: String) {
        SafeLog.d(
            "HtmlViewer",
            "t=${System.currentTimeMillis()} " +
                "thread=${Thread.currentThread().name} $message"
        )
    }

    private fun onEdt(block: () -> Unit) {
        if (SwingUtilities.isEventDispatchThread()) block()
        else SwingUtilities.invokeLater(block)
    }
}

/**
 * Heavyweight stage surface: paints the named opening / stand-down
 * stage above the controller surface until first paint, then hides.
 */
internal class HtmlStageCanvas : Canvas() {
    @Volatile var stageText: String = ""
    @Volatile var stageBackground: Color = Color.WHITE
    @Volatile var stageForeground: Color = Color(0x44, 0x44, 0x44)

    init {
        background = Color.WHITE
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
        while (shown.length > 1 && metrics.stringWidth(shown) > maxWidth) {
            shown = shown.dropLast(2) + "…"
        }
        val x = (w - metrics.stringWidth(shown)) / 2
        val y = (h - metrics.height) / 2 + metrics.ascent
        g.drawString(shown, x.coerceAtLeast(8), y)
    }

    override fun update(g: Graphics) {
        paint(g)
    }
}

/**
 * The permanent root surface: composed once in the app window, never
 * removed. It follows the rect the viewer publishes; when no viewer
 * is open it sits at 1px in the corner with the controller hidden.
 */
@Composable
internal fun HtmlControllerHostSurface() {
    val rect = HtmlControllerHost.surfaceRect
    // While a dialog/menu is open the surface sits in its 1px
    // corner (2.1.18): a heavyweight canvas in the page rect
    // painted over the File info sheet and clipped it. The
    // published rect is kept, so closing the dialog restores
    // the exact same placement.
    val active = htmlSurfaceShowsPage(
        sessionActive = HtmlControllerHost.sessionActive,
        overlayOpen = HtmlControllerHost.overlayOpenState,
        hasRect = rect != null
    )
    val density = LocalDensity.current
    val widthDp = if (active && rect != null) {
        with(density) { rect.width.toDp() }
    } else {
        1.dp
    }
    val heightDp = if (active && rect != null) {
        with(density) { rect.height.toDp() }
    } else {
        1.dp
    }
    val offset = if (active && rect != null) {
        IntOffset(rect.left, rect.top)
    } else {
        IntOffset(0, 0)
    }
    Box(
        modifier = Modifier
            .offset { offset }
            .size(widthDp, heightDp)
    ) {
        SwingPanel(
            factory = { HtmlControllerHost.panel() },
            update = { },
            modifier = Modifier.size(widthDp, heightDp)
        )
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
