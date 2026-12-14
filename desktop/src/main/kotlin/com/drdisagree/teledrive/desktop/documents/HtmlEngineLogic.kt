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
    else -> HtmlLoadTimeoutAction.GIVE_UP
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
    val target = url.trim().lowercase()
    return when {
        target.startsWith("file:") ||
            target == "about:blank" ||
            target == "about:srcdoc" ||
            target.startsWith("data:") ||
            target.startsWith("blob:") -> HtmlNavigationDecision.ALLOW
        target.startsWith("http://") ||
            target.startsWith("https://") ||
            target.startsWith("mailto:") ||
            target.startsWith("tel:") -> HtmlNavigationDecision.OPEN_EXTERNAL
        else -> HtmlNavigationDecision.REFUSE
    }
}

internal enum class HtmlBridgeKind {
    SWITCH, ESCAPE, FIND, ZOOM_IN, ZOOM_OUT, ZOOM_RESET,
    DOM_READY, LOAD_COMPLETE, FULLSCREEN, FULLSCREEN_TOGGLE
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
    val value: Int
)

/** The page may only say these exact things to Java, nothing else. */
internal fun parseHtmlBridgeMessage(raw: String): HtmlBridgeMessage? =
    when (raw) {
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
    tell(e.deltaY<0?'zoom-in':'zoom-out');
    e.preventDefault();
  }
},{capture:true,passive:false});
if(window===window.top){
  if(document.readyState==='loading'){
    document.addEventListener('DOMContentLoaded',function(){tell('dom');});
  }else{tell('dom');}
  if(document.readyState==='complete'){tell('load');}
  else{window.addEventListener('load',function(){tell('load');});}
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

/**
 * The find script, with the query escaped as a JS string literal —
 * a query containing a quote or backslash must search for itself,
 * never break (or inject into) the script. It returns the result:
 * evalAsync runs the snippet in an IIFE, so a bare expression would
 * resolve to null and find would always say "Not found".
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
    return "return window.find('$escaped', false, $backwards, true);"
}

