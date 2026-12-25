package com.drdisagree.teledrive.desktop.documents

import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * 2.1.5 PDF selection — the pure decision layer under the viewer:
 * geometry-tagged tiles with an atomic page swap (no per-tile stale
 * bitmap can ever be drawn), render-generation dropping, the
 * universal mouse-dismiss decision, scroll-during-drag maths and the
 * small Copied pill spec. Kept free of Compose so every rule is
 * host-tested; [PdfViewer] only wires it to pointer events.
 */

/** Identity of one rendered page bitmap in [PdfRenderCache]. The
 * documentKey carries the display size, so a tile bitmap is tagged
 * with the exact geometry it was rendered for. */
data class PdfCacheKey(
    val documentKey: String,
    val pageIndex: Int,
    val pixelWidth: Int,
    val pixelHeight: Int,
    val startX: Int,
    val startY: Int,
    val rotationQuarter: Int,
    val annotations: Boolean
)

/** Identity of one page geometry: every drawn bitmap is tagged with
 * the geometry it was rendered for and drawn only on exact match. */
data class PdfTileGeometry(
    val documentKey: String,
    val pageIndex: Int,
    val displayWidth: Int,
    val displayHeight: Int,
    val rotationQuarter: Int,
    val annotations: Boolean
) {
    fun cacheKey(tile: PdfGeometry.PdfTile): PdfCacheKey = PdfCacheKey(
        documentKey = "$documentKey|${displayWidth}x$displayHeight",
        pageIndex = pageIndex,
        pixelWidth = tile.w,
        pixelHeight = tile.h,
        startX = -tile.x,
        startY = -tile.y,
        rotationQuarter = ((rotationQuarter % 4) + 4) % 4,
        annotations = annotations
    )
}

/**
 * Double-buffered page tiles. While a new geometry's visible tiles
 * render, the previous tile set is exposed as ONE underlay (drawn
 * uniformly scaled, FillBounds top-left, clipped to the page box)
 * and each exact tile shows progressively over it as it lands
 * (viewer overhaul); when the visible set is complete the underlay
 * retires. [drawnTiles] only ever returns tiles whose geometry
 * equals the current geometry — a stale tile arriving late is
 * rejected, which is the ghosting fix stated as a data rule.
 */
class PdfPageSwap<T> {

    enum class Offer { SHOWN, PENDING, SWAPPED, REJECTED_STALE }

    private var current: PdfTileGeometry? = null
    private var shownGeometry: PdfTileGeometry? = null
    private val shown = LinkedHashMap<PdfGeometry.PdfTile, T>()
    private var underlayGeo: PdfTileGeometry? = null
    private val underlay = LinkedHashMap<PdfGeometry.PdfTile, T>()
    private val pending = LinkedHashMap<PdfGeometry.PdfTile, T>()
    private val failed = LinkedHashSet<PdfGeometry.PdfTile>()

    fun currentGeometry(): PdfTileGeometry? = current

    /** Move to [geometry]. The currently shown exact tiles become the
     * scaled underlay; zooming back to the underlay geometry promotes
     * it straight back to exact. */
    fun setGeometry(geometry: PdfTileGeometry) {
        if (geometry == current) return
        // No underlay across documents/pages (viewer overhaul):
        // the swap slot is reused on entry/file switch, and the
        // previous document's page ghosted under the new one.
        val previous = shownGeometry ?: underlayGeo ?: current
        if (previous != null &&
            (previous.documentKey != geometry.documentKey ||
                previous.pageIndex != geometry.pageIndex)
        ) {
            shown.clear()
            shownGeometry = null
            underlay.clear()
            underlayGeo = null
            pending.clear()
            failed.clear()
            current = geometry
            return
        }
        if (shownGeometry == geometry) {
            // Already exact (e.g. geometry flip-flop before a swap).
            underlay.clear()
            underlayGeo = null
        } else if (underlayGeo == geometry && underlay.isNotEmpty()) {
            shown.clear()
            shown.putAll(underlay)
            shownGeometry = geometry
            underlay.clear()
            underlayGeo = null
        } else if (shownGeometry != null && shown.isNotEmpty()) {
            underlay.clear()
            underlay.putAll(shown)
            underlayGeo = shownGeometry
            shown.clear()
            shownGeometry = null
        } else {
            shown.clear()
            shownGeometry = null
        }
        current = geometry
        pending.clear()
        failed.clear()
    }

    /** Offer a finished tile render. [visible] is the tile set the
     * swap must wait for (the tiles intersecting the window). */
    fun offer(
        geometry: PdfTileGeometry,
        tile: PdfGeometry.PdfTile,
        value: T,
        visible: Set<PdfGeometry.PdfTile>
    ): Offer {
        if (geometry != current) return Offer.REJECTED_STALE
        failed.remove(tile)
        // Progressive exact tiles (viewer overhaul, Sumatra
        // discipline): an exact tile shows as it lands, opaque
        // over the scaled underlay beneath it. Waiting for the
        // WHOLE visible set left the whole page as double-glyph
        // ghost while one slow tile queued behind the PDFium
        // gate. The underlay remains only where no exact tile
        // has landed yet, and clears when the visible set is
        // complete.
        if (shownGeometry != current) {
            shown.clear()
            shown.putAll(pending)
            pending.clear()
            shownGeometry = current
        }
        shown[tile] = value
        if (!completeVisible(visible)) return Offer.SHOWN
        // SWAPPED means this offer completed the visible set and
        // retired the underlay. A scroll tile merging into an
        // already-exact set (no underlay left) is SHOWN, as
        // before the overhaul — not a fresh swap on every
        // completing tile.
        val hadUnderlay = underlay.isNotEmpty()
        underlay.clear()
        underlayGeo = null
        return if (hadUnderlay) Offer.SWAPPED else Offer.SHOWN
    }

    /** A tile that failed to render must not block the swap forever;
     * it swaps in as a placeholder with Retry. */
    fun markFailed(
        geometry: PdfTileGeometry,
        tile: PdfGeometry.PdfTile,
        visible: Set<PdfGeometry.PdfTile>
    ): Offer {
        if (geometry != current) return Offer.REJECTED_STALE
        pending.remove(tile)
        failed += tile
        if (shownGeometry != current) {
            shown.clear()
            shown.putAll(pending)
            pending.clear()
            shownGeometry = current
        }
        if (!completeVisible(visible)) return Offer.SHOWN
        // Same contract as offer(): SWAPPED only when completing
        // the visible set retires an underlay.
        val hadUnderlay = underlay.isNotEmpty()
        underlay.clear()
        underlayGeo = null
        return if (hadUnderlay) Offer.SWAPPED else Offer.SHOWN
    }

    /** Swap now if every visible tile is ready or failed (the visible
     * set can shrink on scroll/resize while renders are in flight). */
    private fun completeVisible(
        visible: Set<PdfGeometry.PdfTile>
    ): Boolean = visible.isNotEmpty() &&
        visible.all { it in shown || it in pending || it in failed }

    fun trySwap(visible: Set<PdfGeometry.PdfTile>): Boolean {
        if (visible.isEmpty()) return false
        if (!completeVisible(visible)) return false
        if (shownGeometry != current) {
            shown.clear()
            shown.putAll(pending)
            shownGeometry = current
            pending.clear()
        }
        val hadUnderlay = underlayGeo != null
        underlay.clear()
        underlayGeo = null
        return hadUnderlay
    }

    /** Exact-geometry tiles safe to draw at their tile offsets. */
    fun drawnTiles(): Map<PdfGeometry.PdfTile, T> =
        if (shownGeometry == current) shown.toMap() else emptyMap()

    /** The previous geometry's tiles, to draw as one scaled layer
     * under the bands while the swap is pending. Null once swapped. */
    fun underlayGeometry(): PdfTileGeometry? =
        if (underlay.isEmpty()) null else underlayGeo

    fun underlayTiles(): Map<PdfGeometry.PdfTile, T> =
        if (underlayGeometry() == null) emptyMap() else underlay.toMap()

    fun failedTiles(): Set<PdfGeometry.PdfTile> = failed.toSet()

    /** Retry: a failed tile becomes missing work again. */
    fun clearFailed(tile: PdfGeometry.PdfTile) {
        failed.remove(tile)
    }

    /** Tiles of the current geometry still missing (not shown, not
     * pending, not failed) among [tiles] — the render work list. */
    fun missingTiles(
        tiles: Collection<PdfGeometry.PdfTile>
    ): List<PdfGeometry.PdfTile> = tiles.filter {
        it !in shown && it !in pending && it !in failed
    }
}

/**
 * Generation token for render work: every geometry change advances
 * it, and a queued render whose generation is superseded is skipped
 * BEFORE native work starts instead of running FIFO to completion
 * ahead of the current zoom.
 */
class PdfRenderGeneration {
    private val generation = AtomicLong(0)
    fun current(): Long = generation.get()
    fun advance(): Long = generation.incrementAndGet()
    fun isCurrent(token: Long): Boolean = generation.get() == token
}

/** Where a primary tap landed. The dismiss rule is universal, so the
 * location is carried for the test matrix and deliberately unused by
 * the decision: a tap anywhere in the viewport dismisses. */
enum class PdfTapLocation {
    TEXT, MARGIN, OTHER_PAGE, SURROUND, GAP, SCANNED_PAGE
}

enum class PdfReleaseAction {
    CLEAR_SELECTION, KEEP_SELECTION, KEEP_RECT, OPEN_MENU
}

/** A press+release within touch slop is a tap, jitter included. */
fun pdfIsTap(distancePx: Float, slopPx: Float): Boolean =
    distancePx <= slopPx

/**
 * Primary-button release decision (Android vc227 pattern): a tap with
 * no claim clears text + rect selection wherever it landed; a drag
 * keeps what it selected; a double-click word keeps the word; a
 * Ctrl+drag keeps the rect, a Ctrl+click that never formed one
 * clears (the text selection already went on press).
 */
fun pdfPrimaryReleaseAction(
    location: PdfTapLocation,
    dragged: Boolean,
    wordMode: Boolean,
    ctrl: Boolean
): PdfReleaseAction = when {
    ctrl && dragged -> PdfReleaseAction.KEEP_RECT
    ctrl -> PdfReleaseAction.CLEAR_SELECTION
    wordMode -> PdfReleaseAction.KEEP_SELECTION
    dragged -> PdfReleaseAction.KEEP_SELECTION
    else -> PdfReleaseAction.CLEAR_SELECTION
}

/**
 * Secondary-button release (2.1.9): right-click ANYWHERE opens
 * the menu — on a page, on the surround, inside or outside a
 * selection. The old rule (menu only inside a selection,
 * otherwise clear and open nothing) is exactly why Copy /
 * Select all looked missing. Right-drag is still a pan and
 * keeps the selection. [insideSelection] is carried for the
 * test matrix; the decision no longer depends on it.
 */
fun pdfSecondaryReleaseAction(
    dragged: Boolean,
    insideSelection: Boolean
): PdfReleaseAction = when {
    dragged -> PdfReleaseAction.KEEP_SELECTION
    else -> PdfReleaseAction.OPEN_MENU
}

/** Which right-click menu items are enabled (2.1.9): Copy,
 * Highlight and Underline only with a text selection, Select
 * all always (current page), Clear only when something is
 * selected. Items render disabled rather than vanishing, so
 * the menu shape never changes under the pointer. */
data class PdfMenuItems(
    val copy: Boolean,
    val selectAll: Boolean,
    val highlight: Boolean,
    val underline: Boolean,
    val clear: Boolean
)

fun pdfMenuItems(hasSelection: Boolean, hasRect: Boolean): PdfMenuItems =
    PdfMenuItems(
        copy = hasSelection,
        selectAll = true,
        highlight = hasSelection,
        underline = hasSelection,
        clear = hasSelection || hasRect
    )

/** Select-all range for a page, or null when it has no text. */
fun pdfSelectAllRange(charCount: Int): IntRange? =
    if (charCount > 0) 0 until charCount else null

/**
 * Pointer position as page fractions given the page's current
 * viewport-space bounds. Recomputed on scroll while dragging, so a
 * wheel-scroll under a still mouse extends the selection to the line
 * now under the pointer. Fractions may leave 0..1 mid-drag; the
 * nearest-cell focus clamps by geometry, not by fiat.
 */
fun pdfPointerFraction(
    pointerX: Float,
    pointerY: Float,
    pageLeft: Float,
    pageTop: Float,
    pageWidth: Float,
    pageHeight: Float
): Pair<Float, Float> {
    if (pageWidth <= 0f || pageHeight <= 0f) return 0f to 0f
    return ((pointerX - pageLeft) / pageWidth) to
        ((pointerY - pageTop) / pageHeight)
}

/**
 * Edge-autoscroll step while drag-selecting: 0 away from the edges,
 * ramping to [maxStep] at the very edge. Positive scrolls down
 * (pointer near the bottom), negative up.
 */
fun pdfEdgeAutoscrollStep(
    pointer: Float,
    viewportSize: Float,
    edgePx: Float,
    maxStep: Float
): Float {
    if (viewportSize <= 0f || edgePx <= 0f) return 0f
    return when {
        pointer < edgePx -> {
            val depth = ((edgePx - pointer) / edgePx).coerceIn(0f, 1f)
            -maxStep * depth
        }
        pointer > viewportSize - edgePx -> {
            val depth = ((pointer - (viewportSize - edgePx)) / edgePx)
                .coerceIn(0f, 1f)
            maxStep * depth
        }
        else -> 0f
    }
}

/** One model per (page, rotation) — zoom is not part of the key, so
 * zoom-stepping mints no text-layer copies. */
data class PdfTextModelKey(val page: Int, val rotationQuarter: Int) {
    companion object {
        fun of(page: Int, rotationQuarter: Int): PdfTextModelKey =
            PdfTextModelKey(page, ((rotationQuarter % 4) + 4) % 4)
    }
}

/** The Copied confirmation: a one-word pill, never a full-width bar,
 * gone in about a second, never queued. */
object PdfToastSpec {
    const val MAX_WIDTH_DP = 280
    const val DURATION_MS = 1200L

    /** The scanned-page notice is a full sentence; it gets
     * long enough to read once, then it is gone (2.1.19). */
    const val SCANNED_NOTICE_MS = 2600L
}

/**
 * Once-per-document gate for the scanned-page notice
 * (2.1.19): the first drag/select-all on a page with no text
 * layer explains itself with one brief popup; every later
 * attempt in the same document stays silent, and no banner
 * ever sits on the page. A new document may speak once.
 */
class PdfScannedNoticeGate {
    private var shownForDocument: String? = null

    fun tryShow(documentId: String): Boolean {
        if (shownForDocument == documentId) return false
        shownForDocument = documentId
        return true
    }
}

/** True when [distance] counts as the same press spot for
 * double-click purposes (kept beside the tap rule it pairs with). */
fun pdfSameSpot(dx: Float, dy: Float, slopPx: Float): Boolean =
    abs(dx) <= slopPx && abs(dy) <= slopPx

/**
 * 2.1.6: what a primary press on a page anchors. The 2.1.5 handler
 * anchored only when the text model had ALREADY loaded and the press
 * landed within 0.75 line-heights of a glyph; every other press
 * became a pan, so a drag that started in the margin beside a line,
 * or before extraction landed, could never become a selection — on
 * his PC no drag ever started, in either layout, at any zoom.
 * Now: a press anywhere on a page with text anchors the nearest
 * cell (a tap with no drag still dismisses on release, so margin
 * taps keep their meaning), and a press before the model arrives
 * anchors PENDING — the stored press fraction resolves to a cell
 * the moment extraction lands, mid-drag if need be. Only a page
 * KNOWN to have no text (scanned) pans.
 */
enum class PdfPressAnchor { TEXT, TEXT_PENDING, RECT, PAN }

fun pdfPressAnchor(
    ctrl: Boolean,
    modelLoaded: Boolean,
    modelEmpty: Boolean
): PdfPressAnchor = when {
    ctrl -> PdfPressAnchor.RECT
    !modelLoaded -> PdfPressAnchor.TEXT_PENDING
    modelEmpty -> PdfPressAnchor.PAN
    else -> PdfPressAnchor.TEXT
}

/** Page bounds in window coordinates (plain floats: host-testable). */
data class PdfPageBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    fun contains(x: Float, y: Float): Boolean =
        x >= left && x <= right && y >= top && y <= bottom
}

/**
 * Page bounds written from layout, read only from pointer events.
 * Removal is guarded by identity of value: when a page leaves and
 * re-enters composition (layout switch, LazyColumn recycling), the
 * OLD instance's dispose can run after the NEW instance registered
 * its bounds — an unguarded remove then erases the live bounds and
 * every later press hit-tests to no page at all, which is a dead
 * gesture with no visible cause. A stale dispose removes nothing.
 */
class PdfPageBoundsRegistry {
    private val pages = HashMap<Int, PdfPageBounds>()
    var viewport: PdfPageBounds = PdfPageBounds(0f, 0f, 0f, 0f)

    fun put(page: Int, bounds: PdfPageBounds) {
        pages[page] = bounds
    }

    /** Remove [page] only if [bounds] is still the registered rect. */
    fun removeIfMatches(page: Int, bounds: PdfPageBounds?) {
        if (bounds != null && pages[page] == bounds) pages.remove(page)
    }

    fun boundsOf(page: Int): PdfPageBounds? = pages[page]

    /**
     * The page under a viewport-local pointer, or null (surround).
     * When rects overlap (a recycled page's stale bounds over the
     * live one), the SMALLEST containing rect wins — hash order
     * used to decide, which could anchor a press to a page that is
     * not the one under the pointer (2.1.7).
     */
    fun pageAt(pointerX: Float, pointerY: Float): Int? {
        val wx = pointerX + viewport.left
        val wy = pointerY + viewport.top
        return pages.entries
            .filter { (_, rect) -> rect.contains(wx, wy) }
            .minByOrNull { (_, rect) -> rect.width * rect.height }
            ?.key
    }

    /** Pointer as page fractions, from the page's CURRENT bounds. */
    fun fractionAt(
        page: Int,
        pointerX: Float,
        pointerY: Float
    ): Pair<Float, Float>? {
        val bounds = pages[page] ?: return null
        return pdfPointerFraction(
            pointerX, pointerY,
            bounds.left - viewport.left, bounds.top - viewport.top,
            bounds.width, bounds.height
        )
    }
}

/**
 * One in-flight text extraction per (page, rotation) (2.1.7).
 * ensureTextPage used to launch a fresh extraction on EVERY call —
 * page composition, every press, every drag move while the model
 * was missing — and each duplicate queued on PDFium's single native
 * thread and re-extracted the page, starving renders (the zoom
 * delay) and delaying the very model selection was waiting for.
 * [tryStart] admits exactly one; the rest are told it is coming.
 */
class PdfTextExtractionGate {
    private val inFlight = HashSet<PdfTextModelKey>()

    @Synchronized
    fun tryStart(key: PdfTextModelKey): Boolean = inFlight.add(key)

    @Synchronized
    fun finish(key: PdfTextModelKey) {
        inFlight.remove(key)
    }

    @Synchronized
    fun isInFlight(key: PdfTextModelKey): Boolean = key in inFlight
}

/**
 * Resolve a drag that finished before its text model landed
 * (2.1.7): the press and release fractions were stored, and when
 * extraction completes the selection is exactly what the same drag
 * would have made with the model present. Null for a scanned page
 * (no cells) — the caller says so instead of selecting nothing
 * silently.
 */
fun pdfResolvePendingSelection(
    anchorFraction: Pair<Float, Float>,
    focusFraction: Pair<Float, Float>,
    nearestCell: (Float, Float) -> Int?,
    flowRange: (Int, Int) -> IntRange?
): IntRange? {
    val anchor = nearestCell(anchorFraction.first, anchorFraction.second)
        ?: return null
    val focus = nearestCell(focusFraction.first, focusFraction.second)
        ?: return null
    return flowRange(anchor, focus)
}

/**
 * Native-work priority on PDFium's single thread (2.1.7): what the
 * user is looking at (page render, text extraction for selection)
 * runs before background work (thumbnails, page-size census,
 * outline). One FIFO queue for everything meant a zoom render
 * waited behind hundreds of page-size calls and thumbnail renders
 * — the "huge delay at some zoom levels". Lower runs first; ties
 * keep submission order.
 */
enum class PdfNativePriority(val rank: Int) {
    USER(0), BACKGROUND(1)
}

fun pdfNativeTaskOrder(
    aPriority: PdfNativePriority,
    aSequence: Long,
    bPriority: PdfNativePriority,
    bSequence: Long
): Int = if (aPriority.rank != bPriority.rank) {
    aPriority.rank - bPriority.rank
} else {
    aSequence.compareTo(bSequence)
}

/** Axis-aligned pixel rect for tile/underlay geometry. */
data class PdfIntRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)

    fun intersects(other: PdfIntRect): Boolean =
        left < other.right && right > other.left &&
            top < other.bottom && bottom > other.top
}

/**
 * Where one underlay tile draws in the current page box
 * (2.1.12): the tile's page fractions mapped onto the new box,
 * so the glyph under the zoom anchor stays under the anchor.
 * The page box itself is positioned by the anchored scroll/pan,
 * and this mapping preserves fractions inside it: scaling is
 * around the anchor by construction, never a top-left drift.
 */
fun pdfUnderlayTileRect(
    tile: PdfGeometry.PdfTile,
    underlayDisplayWidth: Int,
    underlayDisplayHeight: Int,
    currentDisplayWidth: Int,
    currentDisplayHeight: Int
): PdfIntRect {
    val scaleX = currentDisplayWidth.toFloat() /
        underlayDisplayWidth.coerceAtLeast(1)
    val scaleY = currentDisplayHeight.toFloat() /
        underlayDisplayHeight.coerceAtLeast(1)
    val left = (tile.x * scaleX).toInt()
    val top = (tile.y * scaleY).toInt()
    return PdfIntRect(
        left = left,
        top = top,
        right = left + (tile.w * scaleX).toInt().coerceAtLeast(1),
        bottom = top + (tile.h * scaleY).toInt().coerceAtLeast(1)
    )
}

/**
 * Underlay tiles still needed (2.1.12): one whose scaled rect is
 * fully covered by landed exact tiles retires immediately,
 * per-tile, instead of the whole underlay ghosting under exact
 * tiles until the visible set completes. Partially covered
 * tiles stay; the viewer clips them out from under exact tiles.
 */
fun <T> pdfUnderlayTilesStillNeeded(
    underlay: Map<PdfGeometry.PdfTile, T>,
    underlayGeometry: PdfTileGeometry,
    currentDisplayWidth: Int,
    currentDisplayHeight: Int,
    exactTiles: Collection<PdfGeometry.PdfTile>
): Map<PdfGeometry.PdfTile, T> {
    if (exactTiles.isEmpty()) return underlay
    return underlay.filterKeys { tile ->
        val rect = pdfUnderlayTileRect(
            tile,
            underlayGeometry.displayWidth,
            underlayGeometry.displayHeight,
            currentDisplayWidth,
            currentDisplayHeight
        )
        exactTiles.none { exact ->
            exact.x <= rect.left && exact.y <= rect.top &&
                exact.x + exact.w >= rect.right &&
                exact.y + exact.h >= rect.bottom
        }
    }
}
