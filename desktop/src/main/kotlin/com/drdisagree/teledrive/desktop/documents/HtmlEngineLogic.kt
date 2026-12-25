package com.drdisagree.teledrive.desktop.documents

/**
 * Pure HTML-viewer logic: load stages, navigation decisions, the
 * page bridge script and message parsing, zoom/find scripts. No
 * engine or UI types, so every rule is unit-testable without a
 * display — the engine holder in HtmlViewer.kt only wires these to
 * the embedded system Chromium.
 */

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

/**
 * Truthful load stages. The old engine's label came from a load
 * worker that only finished when every subresource did, so one
 * hanging font or thumbnail pinned "Rendering page…" forever while
 * the page sat usable on screen. Now the page itself reports
 * DOM-ready (shown) and load-complete through the bridge, and a hard
 * timeout bounds every label: rendering becomes plain still-loading,
 * and the still-loading-parts note clears instead of pinning.
 */
internal enum class HtmlLoadStage {
    RENDERING, SHOWN_STILL_LOADING, STILL_LOADING, DONE
}

internal enum class HtmlLoadEvent {
    START, DOM_READY, LOAD_COMPLETE, TIMEOUT
}

internal fun htmlLoadStageAfter(
    stage: HtmlLoadStage,
    event: HtmlLoadEvent
): HtmlLoadStage = when (event) {
    HtmlLoadEvent.START -> HtmlLoadStage.RENDERING
    HtmlLoadEvent.DOM_READY -> when (stage) {
        HtmlLoadStage.RENDERING, HtmlLoadStage.STILL_LOADING ->
            HtmlLoadStage.SHOWN_STILL_LOADING
        else -> stage
    }
    HtmlLoadEvent.LOAD_COMPLETE -> HtmlLoadStage.DONE
    HtmlLoadEvent.TIMEOUT -> when (stage) {
        HtmlLoadStage.RENDERING -> HtmlLoadStage.STILL_LOADING
        HtmlLoadStage.SHOWN_STILL_LOADING -> HtmlLoadStage.DONE
        // 2.1.6: STILL_LOADING used to survive its own timeout and
        // re-arm forever — the label (and the blank page under it)
        // pinned for tens of seconds on switching. Every stage now
        // terminates: the holder retries the navigation once on
        // the first timeout (see htmlLoadTimeoutAction), and the
        // second timeout ends the label instead of pinning it.
        HtmlLoadStage.STILL_LOADING -> HtmlLoadStage.DONE
        else -> stage
    }
}

/** What the holder does when a load label's timeout fires. */
internal enum class HtmlLoadTimeoutAction {
    /** Navigation apparently never landed: issue it once more. */
    RETRY_NAVIGATION,
    /** Stop labelling; Reload in the toolbar is the way out. */
    GIVE_UP,
    /**
     * The retry also produced no DOM: fail honestly with the
     * Try again / Open in browser state instead of clearing the
     * label over a blank page (2.1.7 addendum: a 6 KB in-archive
     * file sat blank on "Rendering page…" for ~14 s).
     */
    FAIL,
    /** Page already shown; only the parts note clears. */
    CLEAR_NOTE
}

/**
 * First timeout while still RENDERING (no DOM-ready ever arrived —
 * the setUrl-into-the-attach-gap loss on switching) retries the
 * navigation exactly once; any later timeout gives up labelling
 * instead of pinning "Still loading page…" forever.
 */
internal fun htmlLoadTimeoutAction(
    stage: HtmlLoadStage,
    retriesUsed: Int
): HtmlLoadTimeoutAction = when {
    stage == HtmlLoadStage.RENDERING && retriesUsed == 0 ->
        HtmlLoadTimeoutAction.RETRY_NAVIGATION
    stage == HtmlLoadStage.SHOWN_STILL_LOADING ->
        HtmlLoadTimeoutAction.CLEAR_NOTE
    stage == HtmlLoadStage.STILL_LOADING ->
        HtmlLoadTimeoutAction.FAIL
    else -> HtmlLoadTimeoutAction.GIVE_UP
}

/**
 * How long one load attempt may take before the watchdog acts,
 * scaled by true file size: a 6 KB page gets seconds, not tens of
 * seconds; a 16 MB bookmarks file gets room to parse. Two attempts
 * (initial + one retry) bound the whole open.
 */
internal fun htmlLoadTimeoutMs(sizeBytes: Long): Int {
    val sizeMb = sizeBytes.coerceAtLeast(0) / (1024L * 1024L)
    // Viewer overhaul: his PC + a cold WebView2 controller
    // regularly exceeded the old 3 s floor, so a page that
    // would have painted was errored into Try again. Honest
    // "Still loading" for longer beats a false failure.
    return (5000 + sizeMb * 400).toInt().coerceIn(5000, 12000)
}

/** The label for a stage; null when there is nothing true to say. */
internal fun htmlLoadLabel(stage: HtmlLoadStage, sizeBytes: Long): String? =
    when (stage) {
        HtmlLoadStage.RENDERING ->
            "Rendering page… (${formatHtmlSize(sizeBytes)})"
        HtmlLoadStage.SHOWN_STILL_LOADING ->
            "Page shown — still loading parts of it"
        HtmlLoadStage.STILL_LOADING ->
            "Still loading page… (${formatHtmlSize(sizeBytes)})"
        HtmlLoadStage.DONE -> null
    }

/** How long a load label may live before the timeout rewords it. */
internal const val HTML_LOAD_TIMEOUT_MS = 10_000

internal enum class HtmlNavigationDecision {
    ALLOW, OPEN_EXTERNAL, REFUSE
}

/**
 * Where a page may go. The viewer is a file viewer: file links stay
 * inside, web links go to his real browser (the viewer stays on the
 * file — Reload always returns), and anything else a page tries
 * (javascript:, app protocols) is refused, never run.
 */
internal fun htmlNavigationDecision(
    url: String,
    applicationInitiated: Boolean
): HtmlNavigationDecision {
    if (applicationInitiated) return HtmlNavigationDecision.ALLOW
    val trimmed = url.trim()
    val target = trimmed.lowercase()
    return when {
        target.startsWith("file:") ||
            target.startsWith("$HTML_VIRTUAL_SCHEME:") ||
            target == "about:blank" ||
            target == "about:srcdoc" ||
            target.startsWith("data:") ||
            target.startsWith("blob:") -> HtmlNavigationDecision.ALLOW
        // 2.1.7: a web link only leaves the app when it is a real,
        // openable address. An empty/hostless/space-carrying target
        // (the blank external browser of the 2.1.6 test) is refused
        // in-page instead of being handed to the OS opener, which
        // failed silently or opened an empty tab.
        isOpenableWebUrl(trimmed) -> HtmlNavigationDecision.OPEN_EXTERNAL
        else -> HtmlNavigationDecision.REFUSE
    }
}

/**
 * True when [url] is an http(s)/mailto/tel address the OS opener can
 * actually open: a real host for http(s), a non-empty address for
 * mailto/tel, and no raw spaces or control characters (those made
 * `URI(url)` throw inside a runCatching — the click looked dead or
 * landed on a blank browser page).
 */
internal fun isOpenableWebUrl(url: String): Boolean {
    val target = url.trim()
    if (target.isEmpty() || target.any { it <= ' ' || it == '\u007F' }) {
        return false
    }
    val lower = target.lowercase()
    return when {
        lower.startsWith("http://") || lower.startsWith("https://") -> {
            val authority = target.substringAfter("://")
                .substringBefore('/').substringBefore('?')
                .substringBefore('#').substringAfterLast('@')
            val host = authority.substringBefore(':')
            host.isNotEmpty() && host.contains('.') ||
                host == "localhost"
        }
        lower.startsWith("mailto:") ->
            target.substring(7).substringBefore('?').contains('@')
        lower.startsWith("tel:") ->
            target.substring(4).any { it.isDigit() }
        else -> false
    }
}

/**
 * Where a `window.open` / target=_blank request goes (2.1.7): a file
 * link opens in THIS viewer (it used to be refused silently, so the
 * click did nothing), a real web link asks first, and an empty or
 * about:blank popup — the blank external browser — never leaves.
 */
internal enum class HtmlPopupDecision {
    OPEN_IN_VIEWER, ASK_EXTERNAL, REFUSE
}

internal fun htmlPopupDecision(url: String): HtmlPopupDecision {
    val target = url.trim().lowercase()
    return when {
        target.startsWith("file:") ||
            target.startsWith("$HTML_VIRTUAL_SCHEME:") ->
            HtmlPopupDecision.OPEN_IN_VIEWER
        isOpenableWebUrl(url) -> HtmlPopupDecision.ASK_EXTERNAL
        else -> HtmlPopupDecision.REFUSE
    }
}

internal enum class HtmlBridgeKind {
    SWITCH, ESCAPE, FIND, ZOOM_IN, ZOOM_OUT, ZOOM_RESET, ZOOM_WHEEL,
    DOM_READY, LOAD_COMPLETE, FULLSCREEN, FULLSCREEN_TOGGLE
}

/** Zoom bounds shared by toolbar, keys and Ctrl+wheel. */
internal const val HTML_ZOOM_MIN = 0.5f
internal const val HTML_ZOOM_MAX = 3f

/**
 * One toolbar/key zoom step (2.1.7): five percentage points, snapped
 * to the 5% grid. The old ×1.1 steps overshot (100→110→121→133…)
 * and every correction overshot back; a 5-point step lands where
 * the readout says and reverses exactly.
 */
internal fun htmlZoomStep(current: Float, direction: Int): Float {
    val percent = kotlin.math.round(current * 100f).toInt()
    val snapped = (percent / 5) * 5
    val next = when {
        direction > 0 -> if (snapped < percent) snapped + 5 else snapped + 5
        direction < 0 -> if (snapped < percent) snapped else snapped - 5
        else -> percent
    }
    return (next / 100f).coerceIn(HTML_ZOOM_MIN, HTML_ZOOM_MAX)
}

/**
 * Ctrl+wheel zoom (2.1.7): smooth and proportional to the wheel
 * delta the page reported, instead of one coarse ×1.1 jump per
 * notch whatever the delta. A standard 100-unit notch is ~14%.
 */
internal fun htmlWheelZoom(current: Float, deltaY: Int): Float {
    val clampedDelta = deltaY.coerceIn(-600, 600)
    val factor = kotlin.math.exp(-clampedDelta * 0.0013f)
    return (current * factor).coerceIn(HTML_ZOOM_MIN, HTML_ZOOM_MAX)
}

/**
 * Per-file HTML zoom (2.1.7). The viewer used to seed from the one
 * global text scale and persist back into it, so 169% on one file
 * opened the next file at 169% (and DirectLook seeded from its
 * image zoom). Now: a file never zoomed starts at exactly 100%,
 * and a file zoomed before remembers ITS OWN zoom for the session.
 * Bounded LRU; nothing is written to the global text scale.
 */
internal object HtmlZoomStore {
    private const val MAX_ENTRIES = 32
    private val byPath = LinkedHashMap<String, Float>(16, 0.75f, true)

    @Synchronized
    fun zoomFor(path: String): Float = byPath[path] ?: 1f

    @Synchronized
    fun remember(path: String, zoom: Float) {
        byPath[path] = zoom.coerceIn(HTML_ZOOM_MIN, HTML_ZOOM_MAX)
        while (byPath.size > MAX_ENTRIES) {
            byPath.remove(byPath.keys.first())
        }
    }

    @Synchronized
    internal fun clearForTest() = byPath.clear()
}

/**
 * Which HTML toolbar groups sit in the row at [widthDp] and which
 * move into the More menu (2.1.7). The zoom cluster and Find never
 * move; nothing is ever clipped — a group is either in the row or
 * in the menu, and the union is always every group.
 */
internal enum class HtmlToolbarGroup {
    ZOOM, FIND, SELECT_COPY, RELOAD, FULLSCREEN, LINK_NOTE
}

internal data class HtmlToolbarPlan(
    val inRow: Set<HtmlToolbarGroup>,
    val inOverflow: Set<HtmlToolbarGroup>
)

internal fun htmlToolbarPlan(
    widthDp: Int,
    hasFullscreen: Boolean
): HtmlToolbarPlan {
    val all = HtmlToolbarGroup.entries.filter {
        it != HtmlToolbarGroup.FULLSCREEN || hasFullscreen
    }.toSet()
    // Reload is always in the row (slice 4, D39): it is the way
    // out of a stuck page, so it never hides in More at any
    // width. Zoom + Find + Reload fit the narrowest pane.
    val inRow = mutableSetOf(
        HtmlToolbarGroup.ZOOM, HtmlToolbarGroup.FIND,
        HtmlToolbarGroup.RELOAD
    )
    // Widest first: each group joins the row only when the whole
    // row still fits, so alignment holds at every common width.
    if (widthDp >= 760) inRow += HtmlToolbarGroup.SELECT_COPY
    if (widthDp >= 1010 && hasFullscreen) {
        inRow += HtmlToolbarGroup.FULLSCREEN
    }
    if (widthDp >= 1180) inRow += HtmlToolbarGroup.LINK_NOTE
    return HtmlToolbarPlan(inRow, all - inRow)
}

/**
 * F toggles window fullscreen from inside the page — same rule
 * as W/E: never while typing in a page field, never with a
 * modifier (Ctrl+F is find).
 */
internal fun htmlFullscreenKey(
    key: String,
    ctrl: Boolean,
    alt: Boolean,
    editable: Boolean
): Boolean = !ctrl && !alt && !editable && key.equals("F", ignoreCase = true)

internal data class HtmlBridgeMessage(
    val kind: HtmlBridgeKind,
    val value: Int,
    /** Page href for DOM_READY / LOAD_COMPLETE identity (slice 4). */
    val href: String? = null
)

/**
 * Navigation issued only once the heavyweight peer is showing
 * (slice 4, Flaw A). Removing a heavyweight AWT component destroys
 * its native peer; a setUrl issued inside the SwingPanel factory —
 * before interop places the panel, mid peer-swap — can be applied
 * to the dying controller or lost entirely, stranding the switch
 * blank/black. So a navigation requested while not showing is
 * queued, the latest request wins (rapid Prev/Next), and showing
 * delivers it exactly once.
 */
internal class HtmlPendingNavigation {
    private var pending: String? = null

    /**
     * Returns the uri to navigate to NOW, or null when queued
     * until [onShowing]. A newer request replaces a queued one.
     */
    @Synchronized
    fun request(uri: String, showing: Boolean): String? =
        if (showing) {
            pending = null
            uri
        } else {
            pending = uri
            null
        }

    /** The queued navigation, delivered once when the peer shows. */
    @Synchronized
    fun onShowing(): String? {
        val uri = pending
        pending = null
        return uri
    }

    @Synchronized
    fun clear() {
        pending = null
    }

    @Synchronized
    fun pendingUri(): String? = pending
}

/**
 * One navigation identity for comparison: fragment stripped,
 * scheme/host lowercased, file://localhost and file:/ folded to
 * file:///, percent-escapes decoded as UTF-8 (File.toURI and
 * Chromium encode the same path differently). Query stays: it is
 * part of where the viewer actually is.
 */
internal fun normalizeHtmlNavUri(uri: String): String {
    var text = uri.trim().substringBefore('#')
    val schemeEnd = text.indexOf(':')
    if (schemeEnd > 0) {
        val scheme = text.substring(0, schemeEnd).lowercase()
        var rest = text.substring(schemeEnd + 1)
        if (scheme == "file") {
            rest = rest.removePrefix("//localhost")
            if (!rest.startsWith("///")) {
                rest = "///" + rest.trimStart('/')
            }
        } else if (rest.startsWith("//")) {
            val authority = rest.substring(2).substringBefore('/')
            rest = "//" + authority.lowercase() +
                rest.substring(2 + authority.length)
        }
        text = "$scheme:$rest"
    }
    return percentDecodeUtf8(text)
}

private fun percentDecodeUtf8(text: String): String {
    if (!text.contains('%')) return text
    val bytes = java.io.ByteArrayOutputStream(text.length)
    var i = 0
    while (i < text.length) {
        val char = text[i]
        if (char == '%' && i + 2 < text.length) {
            val hex = text.substring(i + 1, i + 3).toIntOrNull(16)
            if (hex != null) {
                bytes.write(hex)
                i += 3
                continue
            }
        }
        bytes.write(char.toString().toByteArray(Charsets.UTF_8))
        i++
    }
    return String(bytes.toByteArray(), Charsets.UTF_8)
}

/**
 * True only when a bridge DOM/load report belongs to the current
 * navigation (slice 4, Flaw B). A late report from the previous
 * page used to set pagePainted and clear the watchdog over a
 * blank page; identity-less reports prove nothing and never match.
 */
internal fun htmlBridgeHrefMatches(
    messageHref: String?,
    currentUri: String?
): Boolean {
    if (messageHref.isNullOrBlank() || currentUri.isNullOrBlank()) {
        return false
    }
    return normalizeHtmlNavUri(messageHref) ==
        normalizeHtmlNavUri(currentUri)
}

/**
 * Overlay stand-down presentation (2.1.18, his HTML info-sheet
 * screenshot): while a dialog/menu is open the heavyweight
 * page surface leaves its rect entirely (the same 1px corner
 * as an inactive session) and no stage canvas paints. The old
 * grey "Page paused" stage was a heavyweight canvas in the
 * page rect: it painted OVER the lower half of the File info
 * sheet, clipping it, and blanked the page grey. With the
 * surface out of the rect, the dialog's own scrim dims the
 * page area exactly like the PDF info sheet reference, and
 * the sheet shows full, scrollable, Close pinned. The engine
 * itself is untouched: controller hidden, never closed or
 * reparented, same return path as leaving the viewer.
 */
internal fun htmlSurfaceShowsPage(
    sessionActive: Boolean,
    overlayOpen: Boolean,
    hasRect: Boolean
): Boolean = sessionActive && !overlayOpen && hasRect

/** What the heavyweight stage canvas may paint, if anything. */
internal enum class HtmlStageKind { HIDDEN, OPENING }

internal fun htmlStageKind(
    sessionActive: Boolean,
    overlayOpen: Boolean,
    loadedPainted: Boolean
): HtmlStageKind = when {
    // A dialog/menu owns the screen: no grey paused stage.
    overlayOpen -> HtmlStageKind.HIDDEN
    sessionActive && !loadedPainted -> HtmlStageKind.OPENING
    else -> HtmlStageKind.HIDDEN
}

/** The page may only say these exact things to Java, nothing else. */
internal fun parseHtmlBridgeMessage(raw: String): HtmlBridgeMessage? {
    // Ctrl+wheel carries its delta (bounded): "zoom-wheel:-100".
    if (raw.startsWith("zoom-wheel:")) {
        val delta = raw.substring(11).toIntOrNull() ?: return null
        if (delta == 0 || delta < -600 || delta > 600) return null
        return HtmlBridgeMessage(HtmlBridgeKind.ZOOM_WHEEL, delta)
    }
    // DOM/load carry the page's own href as navigation identity:
    // "dom:file:///C:/docs/a.html" (slice 4, Flaw B).
    if (raw.startsWith("dom:")) {
        return HtmlBridgeMessage(
            HtmlBridgeKind.DOM_READY, 0, raw.substring(4)
        )
    }
    if (raw.startsWith("load:")) {
        return HtmlBridgeMessage(
            HtmlBridgeKind.LOAD_COMPLETE, 0, raw.substring(5)
        )
    }
    return when (raw) {
        "switch:-1" -> HtmlBridgeMessage(HtmlBridgeKind.SWITCH, -1)
        "switch:1" -> HtmlBridgeMessage(HtmlBridgeKind.SWITCH, 1)
        "escape" -> HtmlBridgeMessage(HtmlBridgeKind.ESCAPE, 0)
        "find" -> HtmlBridgeMessage(HtmlBridgeKind.FIND, 0)
        "zoom-in" -> HtmlBridgeMessage(HtmlBridgeKind.ZOOM_IN, 0)
        "zoom-out" -> HtmlBridgeMessage(HtmlBridgeKind.ZOOM_OUT, 0)
        "zoom-reset" -> HtmlBridgeMessage(HtmlBridgeKind.ZOOM_RESET, 0)
        "dom" -> HtmlBridgeMessage(HtmlBridgeKind.DOM_READY, 0)
        "load" -> HtmlBridgeMessage(HtmlBridgeKind.LOAD_COMPLETE, 0)
        "fullscreen" -> HtmlBridgeMessage(HtmlBridgeKind.FULLSCREEN, 0)
        "fullscreen-toggle" ->
            HtmlBridgeMessage(HtmlBridgeKind.FULLSCREEN_TOGGLE, 0)
        else -> null
    }
}

/**
 * Injected before every page load (addOnBeforeLoad), so it is in
 * place before the page's own scripts and survives navigation.
 *
 * Keys live in the page, capture-phase: W/E file switching, Esc and
 * Ctrl+F work at every zoom and after any click, because they no
 * longer depend on which toolkit owns Swing focus (the intermittent
 * W/E death of the old engine). Typing in the page's own search box
 * never switches files — the editable check is the same rule as
 * [htmlSwitchDirection]. Ctrl+wheel and Ctrl +/−/0 report zoom steps
 * to Java, which drives the same CSS-zoom script as the toolbar, so
 * the readout stays truthful. DOM-ready/load report the true load
 * stage. Fullscreen has no host API in the embedding library, so the
 * request is refused here and handed to Java (open in browser)
 * instead of leaving a stuck black pane. The card-face selection
 * guard rides the same injection.
 */
internal fun htmlBridgeScript(): String = """
(function(){
if(window.__prantoBridge)return;
window.__prantoBridge=true;
function tell(m){try{window.__prantoHtmlBridge(m);}catch(e){}}
function editable(){
  var a=document.activeElement;
  return !!(a&&(a.isContentEditable||
    /^(INPUT|TEXTAREA|SELECT)$/.test(a.tagName)));
}
document.addEventListener('keydown',function(e){
  if(e.key==='Escape'){tell('escape');e.preventDefault();return;}
  if((e.ctrlKey||e.metaKey)&&!e.altKey){
    var k=(e.key||'').toLowerCase();
    if(k==='f'){tell('find');e.preventDefault();return;}
    if(k==='+'||k==='='){tell('zoom-in');e.preventDefault();return;}
    if(k==='-'||k==='_'){tell('zoom-out');e.preventDefault();return;}
    if(k==='0'){tell('zoom-reset');e.preventDefault();return;}
    return;
  }
  if(e.altKey||e.metaKey)return;
  if(editable())return;
  if(e.key==='w'||e.key==='W'){tell('switch:-1');e.preventDefault();}
  else if(e.key==='e'||e.key==='E'){tell('switch:1');e.preventDefault();}
  else if(e.key==='f'||e.key==='F'){tell('fullscreen-toggle');e.preventDefault();}
},true);
document.addEventListener('wheel',function(e){
  if(e.ctrlKey){
    var d=Math.round(e.deltaY*(e.deltaMode===1?33:1));
    if(d!==0)tell('zoom-wheel:'+Math.max(-600,Math.min(600,d)));
    e.preventDefault();
  }
},{capture:true,passive:false});
if(window===window.top){
  // DOM/load carry location.href: the holder only accepts a
  // report that belongs to the current navigation, so a late
  // report from the previous page cannot clear the watchdog
  // over a blank switch (slice 4).
  if(document.readyState==='loading'){
    document.addEventListener('DOMContentLoaded',function(){tell('dom:'+location.href);});
  }else{tell('dom:'+location.href);}
  if(document.readyState==='complete'){tell('load:'+location.href);}
  else{window.addEventListener('load',function(){tell('load:'+location.href);});}
}
try{
  var refuse=function(){
    tell('fullscreen');
    return Promise.reject(new Error('Fullscreen opens in your browser'));
  };
  Element.prototype.requestFullscreen=refuse;
  if(Element.prototype.webkitRequestFullscreen){
    Element.prototype.webkitRequestFullscreen=refuse;
  }
}catch(e){}
})()
""".trimIndent() + "\n" + htmlSelectionGuardScript()


/**
 * evalAsync resolves with JSON.stringify(result): a string arrives
 * quoted and escaped, undefined arrives as "null". Unquote exactly,
 * so copied selection text is the page's text, byte for byte.
 */
internal fun parseJsonStringOrNull(json: String?): String? {
    val text = json?.trim() ?: return null
    if (text == "null" || text.length < 2 ||
        text.first() != '"' || text.last() != '"'
    ) {
        return null
    }
    val out = StringBuilder(text.length)
    var i = 1
    while (i < text.length - 1) {
        val char = text[i]
        if (char != '\\') {
            out.append(char)
            i++
            continue
        }
        if (i + 1 >= text.length - 1) return null
        when (val escaped = text[i + 1]) {
            '"' -> out.append('"')
            '\\' -> out.append('\\')
            '/' -> out.append('/')
            'b' -> out.append('\b')
            'f' -> out.append('\u000C')
            'n' -> out.append('\n')
            'r' -> out.append('\r')
            't' -> out.append('\t')
            'u' -> {
                if (i + 5 >= text.length) return null
                val code = text.substring(i + 2, i + 6)
                    .toIntOrNull(16) ?: return null
                out.append(code.toChar())
                i += 4
            }
            else -> return null
        }
        i += 2
    }
    return out.toString()
}

/** Query escaped as a JS string literal: searches for itself. */
private fun htmlJsStringLiteral(text: String): String = buildString {
    text.forEach { char ->
        when (char) {
            '\\' -> append("\\\\")
            '\'' -> append("\\'")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(char)
        }
    }
}

/**
 * Bengali-safe find key (2.1.19): the same visible word
 * typed two ways must match. NFC on both sides (decomposed
 * কো / য় / ড় find their composed forms), zero-width
 * joiner/non-joiner and ZWSP/BOM dropped from the matching
 * copy only (originals never rewritten), hyphen/dash
 * variants and any whitespace run read as one space, and
 * Bengali digits read as ASCII. The JS in [htmlFindScript]
 * applies the identical rules to page text with an index
 * map back to the original nodes; this Kotlin mirror pins
 * the rules in tests.
 */
internal fun htmlFindNormalizeKey(text: String): String {
    val nfc = java.text.Normalizer.normalize(
        text, java.text.Normalizer.Form.NFC
    )
    val out = StringBuilder(nfc.length)
    var lastWasSpace = true
    for (char in nfc) {
        when {
            char == '\u200B' || char == '\uFEFF' ||
                char == '\u200C' || char == '\u200D' -> Unit
            char in '\u09E6'..'\u09EF' -> {
                out.append('0' + (char - '\u09E6'))
                lastWasSpace = false
            }
            char.isWhitespace() || char == '\u00A0' ||
                char == '-' || char == '\u2010' ||
                char == '\u2011' || char == '\u2012' ||
                char == '\u2013' || char == '\u2014' ||
                char == '\u2212' -> {
                if (!lastWasSpace) {
                    out.append(' ')
                    lastWasSpace = true
                }
            }
            else -> {
                out.append(char.lowercaseChar())
                lastWasSpace = false
            }
        }
    }
    return out.toString().trim()
}

/**
 * Find in page with yellow highlights (slice 4, D09/D40 — he asked
 * for yellow; window.find painted the browser selection colour).
 * CSS Custom Highlight API: ranges over text nodes, all matches
 * yellow, the current match amber, scrolled into view — the page
 * DOM is never mutated (no <mark> wrapping, his scripts keep
 * working). Same query steps next/previous with wrap; a new query
 * rebuilds. Feature-detected: without CSS.highlights it falls
 * back to window.find. Returns the match count (fallback: 1/0);
 * evalAsync needs the explicit return or find always says
 * "Not found".
 *
 * 2.1.19 Bengali find: matching runs on a normalised key of
 * the whole page text (see [htmlFindNormalizeKey]) with a
 * per-character map back to (node, offset), so decomposed/
 * composed forms, ZWJ conjuncts, hyphen-vs-space headings,
 * Bengali digits, and a heading split across inline elements
 * all match, highlight the original text, and count truly.
 * A separator between block elements stops false matches
 * across paragraphs.
 */
internal fun htmlFindScript(query: String, backwards: Boolean): String {
    val escaped = htmlJsStringLiteral(query)
    return """
return (function(){
var q='$escaped';
if(!q)return '0/0';
function keyOf(text){
  var nfc=text.normalize('NFC');
  var out='';
  var lastSpace=true;
  for(var i=0;i<nfc.length;i++){
    var c=nfc[i], code=nfc.charCodeAt(i);
    if(code===0x200B||code===0xFEFF||code===0x200C||code===0x200D)continue;
    if(code>=0x09E6&&code<=0x09EF){out+=String(code-0x09E6);lastSpace=false;continue;}
    if(/\s/.test(c)||code===0x00A0||c==='-'||code===0x2010||code===0x2011||
       code===0x2012||code===0x2013||code===0x2014||code===0x2212){
      if(!lastSpace){out+=' ';lastSpace=true;}
      continue;
    }
    out+=c.toLowerCase();lastSpace=false;
  }
  return out.trim();
}
var needle=keyOf(q);
if(!needle)return '0/0';
if(!(window.CSS&&CSS.highlights&&window.Highlight)){
  return window.find(q.normalize('NFC'),false,$backwards,true)?'1/1':'0/0';
}
if(!document.getElementById('pranto-find-style')){
  var st=document.createElement('style');
  st.id='pranto-find-style';
  st.textContent='::highlight(pranto-find){background-color:#ffe600;color:#000;}'+
    '::highlight(pranto-find-current){background-color:#ff9800;color:#000;}';
  (document.head||document.documentElement).appendChild(st);
}
var state=window.__prantoFind;
if(!state||state.query!==q){
  var nodes=[];
  var walker=document.createTreeWalker(
    document.body||document.documentElement,NodeFilter.SHOW_TEXT,{
      acceptNode:function(node){
        var p=node.parentElement;
        if(!p)return NodeFilter.FILTER_REJECT;
        var tag=p.tagName;
        if(tag==='SCRIPT'||tag==='STYLE'||tag==='NOSCRIPT'||
           tag==='TEXTAREA')return NodeFilter.FILTER_REJECT;
        return NodeFilter.FILTER_ACCEPT;
      }
    });
  var node;
  while((node=walker.nextNode()))nodes.push(node);
  function blockOf(n){
    var el=n.parentElement;
    while(el&&!/^(P|DIV|H1|H2|H3|H4|H5|H6|LI|TD|TH|TR|SECTION|ARTICLE|HEADER|FOOTER|BLOCKQUOTE|PRE|FIGCAPTION)$/.test(el.tagName)){
      el=el.parentElement;
    }
    return el;
  }
  // Normalised page key + map: map[i]={node,start,end} in
  // original offsets; separators map to null.
  var hay='',map=[],lastSpace=true,lastBlock=null;
  nodes.forEach(function(n){
    var block=blockOf(n);
    if(lastBlock!==null&&block!==lastBlock&&!lastSpace){
      hay+=' ';map.push(null);lastSpace=true;
    }
    lastBlock=block;
    var raw=n.nodeValue;
    // Cluster = base + combining marks, so NFC length
    // changes stay inside one mapped span.
    var i=0;
    while(i<raw.length){
      var j=i+1;
      while(j<raw.length&&/\p{M}/u.test(raw[j]))j++;
      var cluster=raw.slice(i,j).normalize('NFC');
      for(var k=0;k<cluster.length;k++){
        var c=cluster[k],code=cluster.charCodeAt(k);
        if(code===0x200B||code===0xFEFF||code===0x200C||code===0x200D)continue;
        if(code>=0x09E6&&code<=0x09EF){
          hay+=String(code-0x09E6);
          map.push({node:n,start:i,end:j});lastSpace=false;continue;
        }
        if(/\s/.test(c)||code===0x00A0||c==='-'||code===0x2010||code===0x2011||
           code===0x2012||code===0x2013||code===0x2014||code===0x2212){
          if(!lastSpace){hay+=' ';map.push({node:n,start:i,end:j});lastSpace=true;}
          continue;
        }
        var lower=c.toLowerCase();
        for(var m=0;m<lower.length;m++){
          hay+=lower[m];map.push({node:n,start:i,end:j});
        }
        lastSpace=false;
      }
      i=j;
    }
  });
  var ranges=[];
  var at=hay.indexOf(needle);
  while(at>=0&&ranges.length<5000){
    var first=map[at],last=map[at+needle.length-1];
    if(first&&last){
      var range=document.createRange();
      range.setStart(first.node,first.start);
      range.setEnd(last.node,last.end);
      ranges.push(range);
    }
    at=hay.indexOf(needle,at+Math.max(1,needle.length));
  }
  state={query:q,ranges:ranges,index:-1};
  window.__prantoFind=state;
  if(ranges.length){
    CSS.highlights.set('pranto-find',new Highlight(...ranges));
  }else{
    CSS.highlights.delete('pranto-find');
    CSS.highlights.delete('pranto-find-current');
  }
}
var n=state.ranges.length;
if(!n)return '0/0';
state.index=$backwards
  ?(state.index-1+n)%n
  :(state.index+1)%n;
var current=state.ranges[state.index];
CSS.highlights.set('pranto-find-current',new Highlight(current));
var el=current.startContainer.parentElement;
if(el)el.scrollIntoView({block:'center'});
return (state.index+1)+'/'+n;
})()
""".trimIndent()
}

/** Honest find result: the true count, or plainly not found. */
internal fun htmlFindResultLabel(
    current: Int,
    count: Int
): String = when {
    count <= 0 -> "Not found"
    current in 1..count -> "$current of $count"
    count == 1 -> "1 match"
    else -> "$count matches"
}

/** Parse the find script's "current/total" answer. */
internal fun htmlFindParseResult(
    result: String?
): Pair<Int, Int> {
    val parts = result?.trim()?.split('/') ?: return 0 to 0
    if (parts.size != 2) return 0 to 0
    val current = parts[0].toIntOrNull() ?: return 0 to 0
    val count = parts[1].toIntOrNull() ?: return 0 to 0
    return current to count
}

/** Find closed / query changed: no stale yellow left on the page. */
internal fun htmlFindClearScript(): String = """
(function(){
window.__prantoFind=null;
if(window.CSS&&CSS.highlights){
  CSS.highlights.delete('pranto-find');
  CSS.highlights.delete('pranto-find-current');
}
})()
""".trimIndent()


/**
 * 2.1.9 crash/error round: the watchdog must prove failure
 * before it errors over a page. DOM-ready only arrives through
 * the injected bridge; when that injection is lost in the
 * attach gap the page can be visibly rendered while no bridge
 * message ever lands — the error-on-open / Reload-renders-then-
 * error loop. Before retrying or failing, the holder probes
 * `document.readyState|location.href` and this decides.
 */
internal enum class HtmlProbeOutcome {
    /** Page is rendered at the expected address: accept it. */
    PAINTED,

    /** Blank, still loading, or a different address. */
    NOT_PAINTED,

    /** Probe itself produced nothing usable. */
    UNKNOWN
}

internal fun htmlProbeOutcome(
    probeResult: String?,
    expectedUri: String?
): HtmlProbeOutcome {
    val text = probeResult?.trim().orEmpty()
    if (text.isEmpty()) return HtmlProbeOutcome.UNKNOWN
    val separator = text.indexOf('|')
    if (separator <= 0) return HtmlProbeOutcome.UNKNOWN
    val readyState = text.substring(0, separator).trim().lowercase()
    val href = text.substring(separator + 1).trim()
    if (href.isEmpty() || href == "about:blank") {
        return HtmlProbeOutcome.NOT_PAINTED
    }
    if (readyState != "interactive" && readyState != "complete") {
        return HtmlProbeOutcome.NOT_PAINTED
    }
    return if (htmlBridgeHrefMatches(href, expectedUri)) {
        HtmlProbeOutcome.PAINTED
    } else {
        HtmlProbeOutcome.NOT_PAINTED
    }
}

/** What a watchdog timeout does after probing the page. */
internal enum class HtmlWatchdogDecision {
    /** Rendered page: clear the watchdog, never error over it. */
    ACCEPT_PAINTED,

    /** Blank page, first timeout: navigate once more. */
    RETRY_NAVIGATION,

    /** Blank page after the retry: the named error state. */
    FAIL,

    /**
     * Probe inconclusive: give the page one more window instead
     * of failing a page that may be rendered (bounded by the
     * caller's extension count).
     */
    EXTEND,

    /** Detached/disposed/stale generation: do nothing at all. */
    NO_OP
}

internal fun htmlWatchdogDecision(
    isAttached: Boolean,
    disposed: Boolean,
    generationCurrent: Boolean,
    probe: HtmlProbeOutcome,
    retriesUsed: Int,
    extensionsUsed: Int
): HtmlWatchdogDecision = when {
    !isAttached || disposed || !generationCurrent ->
        HtmlWatchdogDecision.NO_OP
    probe == HtmlProbeOutcome.PAINTED ->
        HtmlWatchdogDecision.ACCEPT_PAINTED
    probe == HtmlProbeOutcome.UNKNOWN && extensionsUsed < 4 ->
        HtmlWatchdogDecision.EXTEND
    // Two internal re-navigations before any Try-again
    // error reaches him (viewer overhaul).
    retriesUsed < 2 -> HtmlWatchdogDecision.RETRY_NAVIGATION
    else -> HtmlWatchdogDecision.FAIL
}

/**
 * Bridge liveness: a rendered page that never sent any bridge
 * message has no W/E keys, no find, no zoom keys — the bridge
 * script is re-injected into the live page (it is idempotent)
 * instead of leaving the keys stuck until Try again.
 */
internal fun htmlShouldReinjectBridge(
    probe: HtmlProbeOutcome,
    bridgeMessageSeen: Boolean
): Boolean = probe == HtmlProbeOutcome.PAINTED && !bridgeMessageSeen

/** How an engine-cache acquire is served under the hard cap. */
internal enum class HtmlCacheAcquire {
    HIT,
    REUSE_DETACHED,
    CREATE_CACHED,

    /**
     * Cache full and every holder attached (switch burst): a
     * transient holder outside the cache, disposed on release.
     * The cache itself never exceeds the cap, and an attached
     * holder is never stolen (that blanked the switch target).
     */
    CREATE_TRANSIENT
}

internal fun htmlCacheAcquireDecision(
    hit: Boolean,
    cachedCount: Int,
    maxCached: Int,
    hasDetached: Boolean
): HtmlCacheAcquire = when {
    hit -> HtmlCacheAcquire.HIT
    cachedCount < maxCached -> HtmlCacheAcquire.CREATE_CACHED
    hasDetached -> HtmlCacheAcquire.REUSE_DETACHED
    else -> HtmlCacheAcquire.CREATE_TRANSIENT
}

/**
 * Bounded graveyard for quiescing web components (2.1.9): a
 * component being disposed is parked here while it settles
 * (about:blank issued, removed from its panel) and only freed
 * after the settle, or when the bound pushes the longest-settled
 * one out. Leak-don't-free: one leaked renderer beats freeing a
 * component under an in-flight native callback.
 */
internal class HtmlGraveyard<T>(private val capacity: Int = 4) {
    private val parked = ArrayDeque<T>()

    /** Parks [item]; returns the evicted eldest to free, if any. */
    @Synchronized
    fun park(item: T): T? {
        parked.remove(item)
        parked.addLast(item)
        return if (parked.size > capacity.coerceAtLeast(1)) {
            parked.removeFirst()
        } else {
            null
        }
    }

    @Synchronized
    fun remove(item: T): Boolean = parked.remove(item)

    @Synchronized
    fun size(): Int = parked.size
}

/**
 * 2.1.12: a navigation queued until the peer shows used to re-arm
 * the watchdog forever — if the peer never showed (interop panel
 * never placed, stand-down never lifted) the label spun for
 * minutes with no error and no way out but leaving. Bounded:
 * three re-arms, then the named FAIL state (Try again / Open in
 * browser) exactly like a probe-proven blank page.
 */
internal const val HTML_QUEUED_WATCHDOG_MAX_REARMS = 3

internal enum class HtmlQueuedWatchdogAction { REARM, FAIL }

internal fun htmlQueuedWatchdogAction(
    rearmsUsed: Int
): HtmlQueuedWatchdogAction =
    if (rearmsUsed < HTML_QUEUED_WATCHDOG_MAX_REARMS) {
        HtmlQueuedWatchdogAction.REARM
    } else {
        HtmlQueuedWatchdogAction.FAIL
    }

/**
 * 2.1.12 stand-down watchdog: the heavyweight surface stands down
 * for overlays, but a lost overlay-close (menu dismissed by a
 * native click Compose never saw) left the page stood down
 * forever. After [HTML_STAND_DOWN_MAX_MS] with no overlay
 * actually open, the surface stands back up and logs; while an
 * overlay is genuinely open the check simply re-arms.
 */
internal const val HTML_STAND_DOWN_MAX_MS = 15_000L

internal enum class HtmlStandDownAction {
    /** Overlay really open (or not stood down): check again later. */
    REARM,

    /** Stood down, nothing above it: stand back up. */
    STAND_UP,

    /** Detached/disposed: the attachment is gone, do nothing. */
    NO_OP
}

internal fun htmlStandDownAction(
    stoodDownForMs: Long,
    overlayOpen: Boolean,
    isAttached: Boolean,
    disposed: Boolean
): HtmlStandDownAction = when {
    !isAttached || disposed -> HtmlStandDownAction.NO_OP
    overlayOpen -> HtmlStandDownAction.REARM
    stoodDownForMs >= HTML_STAND_DOWN_MAX_MS ->
        HtmlStandDownAction.STAND_UP
    else -> HtmlStandDownAction.REARM
}

/** What one Reload press actually did (2.1.12). */
internal enum class HtmlReloadResult {
    /** location.reload() issued on a showing, painted page. */
    RELOADED,

    /** Never painted / not showing: a real navigation was queued
     * or issued instead of reloading about:blank into the gap. */
    RENAVIGATED,

    /** No engine component exists: the caller must take the
     * Try-again path (fresh controller), never spin the chip. */
    NO_COMPONENT,

    /** Detached or disposed: nothing was touched. */
    NOT_ATTACHED
}

internal fun htmlReloadDecision(
    componentPresent: Boolean,
    isAttached: Boolean,
    disposed: Boolean,
    showing: Boolean,
    pagePainted: Boolean
): HtmlReloadResult = when {
    !componentPresent -> HtmlReloadResult.NO_COMPONENT
    !isAttached || disposed -> HtmlReloadResult.NOT_ATTACHED
    pagePainted && showing -> HtmlReloadResult.RELOADED
    else -> HtmlReloadResult.RENAVIGATED
}

/**
 * Holder/zoom identity (2.1.12): the file's own id when the host
 * has one, so the same file fetched to a new cache path keeps its
 * engine and zoom, and two different files that happen to share a
 * path over time never inherit each other's. Path is the fallback
 * for hosts without an identity.
 */
internal fun htmlViewerKey(fileId: String?, path: String): String =
    if (fileId.isNullOrBlank()) "path:$path" else "id:$fileId"

/**
 * Verified reattach (2026-12-24): a cache-hit return or an
 * overlay stand-up must PROBE the native surface instead of
 * trusting pagePainted. PAINTED keeps scroll/selection;
 * NOT_PAINTED re-navigates; UNKNOWN re-navigates too, bounded
 * by [attemptsUsed] so a peer that never answers ends in the
 * named FAIL state instead of blank white forever. The old
 * UNKNOWN = no-op was the File-info-close blank page.
 */
internal enum class HtmlReattachAction {
    KEEP_PAINTED, RENAVIGATE, FAIL
}

internal const val HTML_REATTACH_MAX_RENAVIGATIONS = 2

internal fun htmlReattachAction(
    probe: HtmlProbeOutcome,
    attemptsUsed: Int
): HtmlReattachAction = when {
    probe == HtmlProbeOutcome.PAINTED ->
        HtmlReattachAction.KEEP_PAINTED
    attemptsUsed < HTML_REATTACH_MAX_RENAVIGATIONS ->
        HtmlReattachAction.RENAVIGATE
    else -> HtmlReattachAction.FAIL
}

/**
 * Stage truth during navigation (2026-12-24): the named stage
 * stays until the NEW page is proven painted. The previous
 * page may show only while it is still the same document on a
 * surface that was never detached/reparented — after a reuse
 * navigation the peer may be blank, and hiding the stage on
 * that assumption was the silent blank-white tiny file.
 */
internal fun htmlStageVisible(
    pagePainted: Boolean,
    previousPageVisible: Boolean,
    surfaceDetachedSincePaint: Boolean
): Boolean = surfaceDetachedSincePaint ||
    !(pagePainted || previousPageVisible)

/**
 * Watchdog maturity across switches (2026-12-24): detach must
 * not reset the recovery clock, or rapid switching keeps a
 * file in the pre-watchdog blank window forever. The deadline
 * is anchored at navigation start; on reattach the remaining
 * window is whatever is left, floored so the probe can run.
 */
internal fun htmlWatchdogRemainingMs(
    navStartedAtMs: Long,
    nowMs: Long,
    timeoutMs: Int
): Int {
    if (navStartedAtMs <= 0L) return timeoutMs
    val elapsed = (nowMs - navStartedAtMs).coerceAtLeast(0L)
    return (timeoutMs - elapsed).coerceIn(250L, timeoutMs.toLong())
        .toInt()
}

/**
 * Stand-down scope (2026-12-24): only a real dialog/menu over
 * the page stands the surface down. A snackbar never does —
 * it greyed the page with "while a dialog is open" and no
 * dialog anywhere, and followed him across files.
 */
internal fun htmlStandDownFor(
    dialogOrMenuOpen: Boolean,
    snackbarOpen: Boolean
): Boolean = dialogOrMenuOpen

/**
 * Controller contract (2.1.16 HTML slice): one controller, host stays
 * attached, hide is visibility only. Every load carries a generation
 * in its URL; only reports matching the current generation may change
 * UI state — the wrapper exposes no NavigationId, so the generation
 * token is the matching key.
 */
internal const val HTML_VIRTUAL_SCHEME = "prantohtml"
internal const val HTML_GENERATION_PARAM = "__pdg"

internal fun htmlUrlWithGeneration(url: String, generation: Long): String {
    val base = url.substringBefore('#')
    val fragment = url.substringAfter('#', "")
    val separator = if ('?' in base) '&' else '?'
    val withGeneration = "$base$separator$HTML_GENERATION_PARAM=$generation"
    return if (fragment.isEmpty()) withGeneration
    else "$withGeneration#$fragment"
}

internal fun htmlGenerationOf(url: String?): Long? {
    if (url.isNullOrEmpty()) return null
    val query = url.substringBefore('#').substringAfter('?', "")
    if (query.isEmpty()) return null
    for (part in query.split('&')) {
        val eq = part.indexOf('=')
        if (eq > 0 && part.substring(0, eq) == HTML_GENERATION_PARAM) {
            return part.substring(eq + 1).toLongOrNull()
        }
    }
    return null
}

/** Virtual-host URL for [fileName] inside the mapped document folder. */
internal fun htmlVirtualUrl(fileName: String, generation: Long): String =
    htmlUrlWithGeneration(
        "$HTML_VIRTUAL_SCHEME://doc/${htmlPercentEncodePathSegment(fileName)}",
        generation
    )

internal fun htmlPercentEncodePathSegment(segment: String): String =
    buildString {
        for (byte in segment.toByteArray(Charsets.UTF_8)) {
            val c = byte.toInt().toChar()
            if (c.isLetterOrDigit() || c in "-._~") append(c)
            else append('%').append(
                "%02X".format(byte.toInt() and 0xFF)
            )
        }
    }

/**
 * Resolve a virtual-host request path inside [rootPath]; null when the
 * path escapes the mapped folder (the mapping serves ONE document
 * folder, never the disk). Pure string logic, unit-tested.
 */
internal fun htmlVirtualPathResolve(
    rootPath: String,
    requestUrl: String
): String? {
    val afterScheme = requestUrl.substringAfter("://", "")
    if (afterScheme.isEmpty()) return null
    val pathPart = afterScheme.substringAfter('/', "")
        .substringBefore('?').substringBefore('#')
    if (pathPart.isEmpty()) return null
    val decoded = percentDecodeUtf8(pathPart)
    val segments = mutableListOf<String>()
    for (segment in decoded.split('/')) {
        when (segment) {
            "", "." -> Unit
            ".." -> {
                if (segments.isEmpty()) return null
                segments.removeAt(segments.lastIndex)
            }
            else -> {
                if (segment.contains('\\') ||
                    segment.contains(':')
                ) return null
                segments += segment
            }
        }
    }
    if (segments.isEmpty()) return null
    val root = rootPath.trimEnd('/', '\\')
    return root + "/" + segments.joinToString("/")
}

internal fun htmlMimeFor(fileName: String): String =
    when (fileName.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "text/html; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "js", "mjs" -> "text/javascript; charset=utf-8"
        "json" -> "application/json; charset=utf-8"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "svg" -> "image/svg+xml"
        "webp" -> "image/webp"
        "ico" -> "image/x-icon"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        "otf" -> "font/otf"
        "mp4" -> "video/mp4"
        "webm" -> "video/webm"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "txt" -> "text/plain; charset=utf-8"
        "xml" -> "application/xml; charset=utf-8"
        else -> "application/octet-stream"
    }

/** Skip-reload truth: the loaded document is already the asked one. */
internal fun htmlSkipReload(
    loadedKey: String?,
    loadedPainted: Boolean,
    askedKey: String
): Boolean = loadedPainted && loadedKey == askedKey
