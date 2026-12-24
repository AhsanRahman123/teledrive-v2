package com.drdisagree.teledrive.desktop.documents

import java.util.concurrent.atomic.AtomicLong

/**
 * Slice 7 (D17) — the pure viewport layer under the PDF viewer,
 * copying the SumatraPDF/Chrome shell on the existing PDFium
 * engine: ONE viewport owns scroll offsets, zoom anchoring,
 * selection and pan. Continuous mode no longer nests a LazyColumn
 * inside a horizontalScroll container with a third Initial-pass
 * handler arbitrating every drag (the dead drag-select seam);
 * page geometry is arithmetic from the scroll offsets, so
 * hit-testing can never read a stale bounds registry.
 *
 * Kept free of Compose so every rule is host-tested
 * (PdfViewportTest); [PdfViewer] only wires it to state and
 * pointer events. Paged/spread mode keeps its pan model but
 * shares the press-time decision below, so drag-select works
 * continuous, paged and zoomed through one gesture owner.
 */

/** One page's displayed pixel size at the current zoom/fit. */
data class PdfPageDisplaySize(val widthPx: Int, val heightPx: Int)

/** A page point kept under the cursor across a zoom change. */
data class PdfViewportAnchor(
    val page: Int,
    val fractionX: Float,
    val fractionY: Float
)

/**
 * Continuous-mode layout: pages stacked vertically, centred
 * horizontally in the content width, [gapPx] between pages,
 * [paddingPx] at both ends. All positions are content-space
 * pixels; the viewport shows the window at (scrollX, scrollY).
 */
class PdfContinuousLayout(
    private val pageSizes: List<PdfPageDisplaySize>,
    private val viewportWidth: Int,
    private val viewportHeight: Int,
    private val gapPx: Int = 12,
    private val paddingPx: Int = 12,
    /** Pages per row: 1 = Continuous, 2 = Double + Continuous
     * (PDFGear, 2.1.13). Rows pair (0,1), (2,3), …; a lone last
     * page centres. columns=1 is byte-for-byte the old layout. */
    private val columns: Int = 1
) {
    val pageCount: Int get() = pageSizes.size

    private val cols: Int = columns.coerceIn(1, 2)

    private fun rowOf(page: Int): Int = page / cols

    private fun rowPages(row: Int): IntRange {
        val from = row * cols
        val to = minOf(from + cols - 1, pageSizes.lastIndex)
        return from..to
    }

    private fun rowWidth(row: Int): Int {
        if (pageSizes.isEmpty()) return 0
        val pages = rowPages(row)
        return pages.sumOf { pageSizes[it].widthPx } +
            gapPx * (pages.count() - 1).coerceAtLeast(0)
    }

    private fun rowHeight(row: Int): Int {
        if (pageSizes.isEmpty()) return 0
        return rowPages(row).maxOf { pageSizes[it].heightPx }
    }

    private val rowCount: Int =
        if (pageSizes.isEmpty()) 0 else (pageSizes.size + cols - 1) / cols

    val contentWidth: Int = maxOf(
        viewportWidth,
        (0 until rowCount).maxOfOrNull { rowWidth(it) } ?: 0
    )

    val contentHeight: Int = if (pageSizes.isEmpty()) {
        0
    } else {
        paddingPx * 2 +
            (0 until rowCount).sumOf { rowHeight(it) } +
            gapPx * (rowCount - 1)
    }

    val maxScrollX: Float =
        (contentWidth - viewportWidth).coerceAtLeast(0).toFloat()
    val maxScrollY: Float =
        (contentHeight - viewportHeight).coerceAtLeast(0).toFloat()

    private val tops: IntArray = IntArray(pageSizes.size).also { result ->
        var top = paddingPx
        for (row in 0 until rowCount) {
            for (page in rowPages(row)) result[page] = top
            top += rowHeight(row) + gapPx
        }
    }

    fun pageTop(page: Int): Int =
        tops.getOrElse(page) { paddingPx }

    fun pageLeft(page: Int): Int {
        val size = pageSizes.getOrNull(page) ?: return 0
        if (cols == 1) {
            return ((contentWidth - size.widthPx) / 2).coerceAtLeast(0)
        }
        val row = rowOf(page)
        val pages = rowPages(row)
        if (pages.count() == 1) {
            return ((contentWidth - size.widthPx) / 2).coerceAtLeast(0)
        }
        var left = ((contentWidth - rowWidth(row)) / 2).coerceAtLeast(0)
        for (mate in pages) {
            if (mate == page) return left
            left += pageSizes[mate].widthPx + gapPx
        }
        return left
    }

    fun clampScrollX(scrollX: Float): Float =
        scrollX.coerceIn(0f, maxScrollX)

    fun clampScrollY(scrollY: Float): Float =
        scrollY.coerceIn(0f, maxScrollY)

    /**
     * The page the reader is "on": the first whose bottom edge is
     * below the scroll offset (a scroll resting in a gap belongs
     * to the next page). -1 for an empty document.
     */
    /**
     * Page indicator page (live-test F3): the page occupying
     * the viewport centre, so the indicator moves as the
     * reader scrolls into the next page instead of waiting
     * for the previous page's last sliver to leave the top.
     */
    fun currentPageAt(scrollY: Float): Int =
        firstVisiblePage(scrollY + viewportHeight / 2f)

    fun firstVisiblePage(scrollY: Float): Int {
        if (pageSizes.isEmpty()) return -1
        for (row in 0 until rowCount) {
            val top = tops[row * cols]
            if (top + rowHeight(row) > scrollY) return row * cols
        }
        return (rowCount - 1) * cols
    }

    /**
     * Pages to compose: those intersecting the viewport, widened
     * by [buffer] pages each side so a scroll step never shows a
     * blank slot. Empty for an empty document.
     */
    fun visibleWindow(scrollY: Float, buffer: Int): IntRange {
        if (pageSizes.isEmpty()) return IntRange.EMPTY
        val first = firstVisiblePage(scrollY)
        var last = first
        val viewportBottom = scrollY + viewportHeight
        while (last + 1 < pageSizes.size &&
            tops[last + 1] < viewportBottom
        ) {
            last++
        }
        val from = ((first - buffer).coerceAtLeast(0) / cols) * cols
        val to = minOf(
            ((last + buffer).coerceAtMost(pageSizes.lastIndex) / cols) *
                cols + cols - 1,
            pageSizes.lastIndex
        )
        return from..to
    }

    /** The page under a viewport-local pointer, or null (surround,
     * margin, gap). Pure offset arithmetic — no bounds registry. */
    fun pageAt(
        scrollX: Float,
        scrollY: Float,
        pointerX: Float,
        pointerY: Float
    ): Int? {
        val x = scrollX + pointerX
        val y = scrollY + pointerY
        for (page in pageSizes.indices) {
            val top = tops[page]
            if (y < top) return null // gap above this row
            val size = pageSizes[page]
            if (y > top + size.heightPx) continue
            val left = pageLeft(page)
            if (x >= left && x <= left + size.widthPx) return page
            // Same row, other column may still hold the pointer.
            if (cols == 1) return null
        }
        return null
    }

    /**
     * Pointer as page fractions from the scroll offsets.
     * Fractions may leave 0..1 mid-drag; the nearest-cell focus
     * clamps by geometry, and a drag clamps to its anchor page
     * (cross-page selection extension is held back, named in the
     * slice report — edge autoscroll still extends within it).
     */
    fun fractionAt(
        page: Int,
        scrollX: Float,
        scrollY: Float,
        pointerX: Float,
        pointerY: Float
    ): Pair<Float, Float> {
        val size = pageSizes.getOrNull(page) ?: return 0f to 0f
        if (size.widthPx <= 0 || size.heightPx <= 0) return 0f to 0f
        return ((scrollX + pointerX - pageLeft(page)) / size.widthPx) to
            ((scrollY + pointerY - tops[page]) / size.heightPx)
    }

    /** Land-on-page offset: page top with padding visible
     * below toolbar. [scrollYForPage] = exact resume. */
    fun scrollYForPageTop(page: Int): Float {
        if (pageSizes.isEmpty()) return 0f
        val target = page.coerceIn(0, pageSizes.lastIndex)
        return clampScrollY((tops[target] - paddingPx).toFloat())
    }

    /** Scroll offset landing [page] at the viewport top, plus a
     * saved in-page offset for resume. Clamped to the content. */
    fun scrollYForPage(page: Int, offsetInPagePx: Int = 0): Float {
        if (pageSizes.isEmpty()) return 0f
        val target = page.coerceIn(0, pageSizes.lastIndex)
        return clampScrollY(
            (tops[target] + offsetInPagePx.coerceAtLeast(0)).toFloat()
        )
    }

    /** How far into the first visible page the scroll rests —
     * the resume offset saved beside the page number. */
    fun offsetInFirstVisiblePage(scrollY: Float): Int {
        val page = firstVisiblePage(scrollY)
        if (page < 0) return 0
        return (scrollY - tops[page]).toInt().coerceAtLeast(0)
    }

    /**
     * Resume snapshot (2.1.12): the FIRST visible page (top of
     * the viewport) plus how far into it the scroll rests as a
     * fraction of its height. The old save stored the centre
     * page as both page and firstVisiblePage with a pixel
     * offset, so reopening at another zoom/window landed pages
     * away from where reading stopped. Fraction survives zoom.
     */
    fun resumeSnapshot(scrollY: Float): PdfResumeSnapshot {
        val page = firstVisiblePage(scrollY)
        if (page < 0) return PdfResumeSnapshot(0, 0f)
        val height = pageSizes[page].heightPx.coerceAtLeast(1)
        val fraction = ((scrollY - tops[page]) / height)
            .coerceIn(0f, 1f)
        return PdfResumeSnapshot(page, fraction)
    }

    /**
     * Scroll offset restoring a [resumeSnapshot] in this layout.
     * A snapshot resting at a page top (fraction 0 — including
     * the framed top, whose scroll sits paddingPx above the
     * page and snapshots back to fraction 0) resumes through
     * [scrollYForPageTop], so the white page top keeps its
     * padding below the toolbar instead of landing flush
     * under it (guardian HOLD, 2.1.16). Mid-page fractions
     * restore exactly.
     */
    fun scrollYForResume(snapshot: PdfResumeSnapshot): Float {
        if (pageSizes.isEmpty()) return 0f
        val page = snapshot.firstVisiblePage
            .coerceIn(0, pageSizes.lastIndex)
        if (snapshot.offsetFraction <= 0f) {
            return scrollYForPageTop(page)
        }
        val height = pageSizes[page].heightPx
        return clampScrollY(
            tops[page] +
                snapshot.offsetFraction.coerceIn(0f, 1f) * height
        )
    }

    /**
     * The page nearest a viewport-local Y (2.1.9 cross-page
     * selection): inside a page is that page, a gap belongs to
     * whichever page edge is closer, past either end clamps to
     * the first/last page. -1 for an empty document.
     */
    /**
     * Column-aware nearest page (2026-12-24): row by Y, column
     * by X. The Y-only version always returned the left page in
     * Double + Continuous, so dragging into the right page
     * selected on the wrong page with fractionX > 1.
     */
    fun pageNearest(
        scrollX: Float,
        scrollY: Float,
        pointerX: Float,
        pointerY: Float
    ): Int {
        if (pageSizes.isEmpty()) return -1
        val rowPage = pageNearestY(scrollY, pointerY)
        if (rowPage < 0 || cols == 1) return rowPage
        val pages = rowPages(rowOf(rowPage))
        if (pages.count() == 1) return pages.first
        val x = scrollX + pointerX
        // Nearest by horizontal distance to each page's span.
        return pages.minByOrNull { page ->
            val left = pageLeft(page).toFloat()
            val right = left + pageSizes[page].widthPx
            when {
                x < left -> left - x
                x > right -> x - right
                else -> 0f
            }
        } ?: rowPage
    }

    /** Centre page with column + hysteresis: the indicator
     * cannot flip-flop when the viewport centre rests within
     * [marginPx] of a row boundary. */
    fun currentPageAt(
        scrollX: Float,
        scrollY: Float,
        currentPage: Int,
        marginPx: Float = 48f
    ): Int {
        if (pageSizes.isEmpty()) return -1
        val centreX = viewportWidth / 2f
        val centreY = viewportHeight / 2f
        val candidate = pageNearest(
            scrollX, scrollY, centreX, centreY
        )
        if (candidate < 0 || currentPage !in pageSizes.indices ||
            candidate == currentPage
        ) {
            return candidate
        }
        if (rowOf(candidate) == rowOf(currentPage)) {
            return candidate
        }
        val y = scrollY + centreY
        val boundary = if (candidate > currentPage) {
            tops[candidate].toFloat()
        } else {
            tops[currentPage].toFloat()
        }
        return if (kotlin.math.abs(y - boundary) < marginPx) {
            currentPage
        } else {
            candidate
        }
    }

    fun pageNearestY(scrollY: Float, pointerY: Float): Int {
        if (pageSizes.isEmpty()) return -1
        val y = scrollY + pointerY
        for (row in 0 until rowCount) {
            val top = tops[row * cols]
            val bottom = top + rowHeight(row)
            if (y <= bottom) {
                if (row == 0 || y >= top) return row * cols
                val previousBottom =
                    tops[(row - 1) * cols] + rowHeight(row - 1)
                return if (y - previousBottom <= top - y) {
                    (row - 1) * cols
                } else {
                    row * cols
                }
            }
        }
        return (rowCount - 1) * cols
    }

    /** The page point under the cursor, for zoom anchoring. When
     * the cursor is over surround/gap, the first visible page's
     * nearest fraction anchors instead, so zoom never jumps. */
    fun anchorAt(
        scrollX: Float,
        scrollY: Float,
        cursorX: Float,
        cursorY: Float
    ): PdfViewportAnchor {
        val page = pageAt(scrollX, scrollY, cursorX, cursorY)
            ?: firstVisiblePage(scrollY).coerceAtLeast(0)
        val (fx, fy) = fractionAt(page, scrollX, scrollY, cursorX, cursorY)
        return PdfViewportAnchor(
            page = page,
            fractionX = fx.coerceIn(0f, 1f),
            fractionY = fy.coerceIn(0f, 1f)
        )
    }

    /** Scroll offsets putting [anchor] back under the cursor in
     * this (post-zoom) layout, clamped to the content. */
    fun scrollForAnchor(
        anchor: PdfViewportAnchor,
        cursorX: Float,
        cursorY: Float
    ): Pair<Float, Float> {
        val size = pageSizes.getOrNull(anchor.page)
            ?: return 0f to 0f
        val x = pageLeft(anchor.page) +
            anchor.fractionX * size.widthPx - cursorX
        val y = tops[anchor.page] +
            anchor.fractionY * size.heightPx - cursorY
        return clampScrollX(x) to clampScrollY(y)
    }
}

/**
 * What a press means, decided AT PRESS TIME by the one viewport
 * gesture owner (shared by continuous and paged modes) — never
 * after touch slop, which is how the old scroll containers stole
 * the drag. SELECT/RECT/AUTOSCROLL consume the press so nothing
 * else can claim it; PAN and MENU_OR_DISMISS leave the press
 * unconsumed (a tap still dismisses on release, a right-click
 * outside still dismisses with no menu); SCROLLBAR strips are
 * chrome and keep their own drag.
 */
enum class PdfPressDecision {
    SELECT, RECT, PAN, MENU_OR_DISMISS, AUTOSCROLL, SCROLLBAR, IGNORE
}

data class PdfPressInput(
    val primary: Boolean,
    val secondary: Boolean,
    val tertiary: Boolean,
    val ctrl: Boolean,
    val onPage: Boolean,
    val modelLoaded: Boolean,
    val modelEmpty: Boolean,
    val inScrollbarStrip: Boolean,
    /** Hand-tool toggle on: left-drag pans (2.1.9). */
    val handPan: Boolean = false,
    /** Space held: left-drag pans (2.1.9). */
    val spaceHeld: Boolean = false,
    /** Screenshot armed (2.1.13): left-drag draws the rectangle. */
    val screenshotArmed: Boolean = false
)

fun pdfPressDecision(input: PdfPressInput): PdfPressDecision = when {
    input.inScrollbarStrip -> PdfPressDecision.SCROLLBAR
    input.tertiary -> PdfPressDecision.AUTOSCROLL
    input.secondary -> PdfPressDecision.MENU_OR_DISMISS
    !input.primary -> PdfPressDecision.IGNORE
    !input.onPage -> PdfPressDecision.PAN
    input.ctrl -> PdfPressDecision.RECT
    // Hand tool / space+drag pans even on a text page at zoom,
    // where the page fills the viewport and there is no surround
    // to grab. Hand/Space also win over a leftover screenshot
    // arm (2026-12-24: arm -> Hand -> drag made a rectangle).
    input.handPan || input.spaceHeld -> PdfPressDecision.PAN
    input.screenshotArmed -> PdfPressDecision.RECT
    // Known scanned/no-geometry page: the drag pans (and the
    // release says why). A model still loading is SELECT with a
    // pending anchor, exactly as 2.1.6/2.1.7 settled.
    input.modelLoaded && input.modelEmpty -> PdfPressDecision.PAN
    else -> PdfPressDecision.SELECT
}

/** Whether the press itself is consumed for this decision, so no
 * other handler can claim the drag that follows. */
fun pdfPressConsumes(decision: PdfPressDecision): Boolean =
    decision == PdfPressDecision.SELECT ||
        decision == PdfPressDecision.RECT ||
        decision == PdfPressDecision.AUTOSCROLL

/**
 * Open-generation guard for document switching: every open (and
 * every dispose) advances the generation, and a late open result
 * for a previous file is dropped — closed, never painted — even
 * if its native open finished after the switch. Paired with
 * key(file.id) around the viewer body, switching disposes the
 * old document, cache, selection and offsets atomically.
 */
class PdfOpenGeneration {
    private val generation = AtomicLong(0)

    fun begin(): Long = generation.incrementAndGet()

    fun isCurrent(token: Long): Boolean = generation.get() == token

    fun invalidate() {
        generation.incrementAndGet()
    }
}

/**
 * Paged/spread layout by explicit offset arithmetic (2.1.9):
 * the spread is centred in the viewport and pan shifts it,
 * exactly like continuous mode positions pages. The old
 * Row-inside-Box layout coerced the row width to the viewport
 * while children kept requiredSize, so pages laid out from
 * x=0 instead of centred — horizontal pan range was shifted,
 * zoom anchored to a corner, and one side was unreachable.
 * [pageSizes] are the spread's pages in order; indices here
 * are spread positions, not document page numbers.
 */
class PdfPagedSpreadLayout(
    private val pageSizes: List<PdfPageDisplaySize>,
    private val viewportWidth: Int,
    private val viewportHeight: Int,
    private val gapPx: Int = 16,
    /** Surround padding at framed edge (2.1.16); a spread
     * that fits stays centred with no pan. */
    private val paddingPx: Int = 0
) {
    val spreadWidth: Int = if (pageSizes.isEmpty()) {
        0
    } else {
        pageSizes.sumOf { it.widthPx } +
            gapPx * (pageSizes.size - 1)
    }
    val spreadHeight: Int =
        pageSizes.maxOfOrNull { it.heightPx } ?: 0

    val maxPanX: Float =
        if (spreadWidth > viewportWidth) {
            (spreadWidth - viewportWidth) / 2f + paddingPx
        } else {
            0f
        }
    val maxPanY: Float =
        if (spreadHeight > viewportHeight) {
            (spreadHeight - viewportHeight) / 2f + paddingPx
        } else {
            0f
        }

    fun clampPanX(panX: Float): Float =
        panX.coerceIn(-maxPanX, maxPanX)

    fun clampPanY(panY: Float): Float =
        panY.coerceIn(-maxPanY, maxPanY)

    /** Left edge of spread page [index] in viewport pixels. */
    fun pageLeft(index: Int, panX: Float): Float {
        var left = (viewportWidth - spreadWidth) / 2f + clampPanX(panX)
        for (i in 0 until index.coerceIn(0, pageSizes.size)) {
            left += pageSizes[i].widthPx + gapPx
        }
        return left
    }

    /** Top edge of spread page [index]: each page centres
     * vertically in the spread, the spread centres + pan. */
    fun pageTop(index: Int, panY: Float): Float {
        val height = pageSizes.getOrNull(index)?.heightPx ?: 0
        return (viewportHeight - spreadHeight) / 2f +
            (spreadHeight - height) / 2f + clampPanY(panY)
    }

    /** Spread index under a viewport pointer, or null. */
    fun pageAt(
        panX: Float,
        panY: Float,
        pointerX: Float,
        pointerY: Float
    ): Int? {
        for (index in pageSizes.indices) {
            val left = pageLeft(index, panX)
            val top = pageTop(index, panY)
            val size = pageSizes[index]
            if (pointerX >= left && pointerX <= left + size.widthPx &&
                pointerY >= top && pointerY <= top + size.heightPx
            ) {
                return index
            }
        }
        return null
    }

    /** Pointer as page fractions for spread page [index];
     * may leave 0..1 mid-drag, like continuous mode. */
    fun fractionAt(
        index: Int,
        panX: Float,
        panY: Float,
        pointerX: Float,
        pointerY: Float
    ): Pair<Float, Float> {
        val size = pageSizes.getOrNull(index) ?: return 0f to 0f
        if (size.widthPx <= 0 || size.heightPx <= 0) return 0f to 0f
        return ((pointerX - pageLeft(index, panX)) / size.widthPx) to
            ((pointerY - pageTop(index, panY)) / size.heightPx)
    }
}

/** Toolbar/key zoom in paged mode anchors the viewport centre:
 * the centre page point stays centred, so pan scales by the
 * zoom ratio instead of being left (off-centre) or reset. */
fun pdfCentreZoomPan(pan: Float, ratio: Float): Float = pan * ratio

/**
 * Pan shift for viewport resize: half the size change
 * keeps the framed page edge in place. Caller clamps.
 */
fun pdfPanForViewportResize(
    pan: Float,
    oldSizePx: Int,
    newSizePx: Int
): Float = if (oldSizePx <= 0 || newSizePx <= 0) {
    pan
} else {
    pan + (oldSizePx - newSizePx) / 2f
}

/** Ctrl+wheel zoom in paged mode anchors the cursor: the page
 * point under it stays under it. [cursorFromCentre] is the
 * cursor offset from the viewport centre on that axis. */
fun pdfCursorZoomPan(
    cursorFromCentre: Float,
    pan: Float,
    ratio: Float
): Float = cursorFromCentre - (cursorFromCentre - pan) * ratio

/**
 * Cross-page selection segments (2.1.9, continuous mode): the
 * anchor page from the anchor cell to its end, every middle
 * page whole, the focus page from its start to the focus
 * cell — in reading order whichever direction the drag went.
 * A page whose text model has not landed ([charCount] null or
 * 0) is omitted; the drag tick re-asks as models arrive, so
 * the selection fills in instead of inventing a range.
 */
fun pdfCrossPageSegments(
    anchorPage: Int,
    anchorCell: Int,
    focusPage: Int,
    focusCell: Int,
    charCount: (Int) -> Int?
): Map<Int, IntRange> {
    if (anchorPage == focusPage) {
        val from = minOf(anchorCell, focusCell)
        val to = maxOf(anchorCell, focusCell)
        return mapOf(anchorPage to from..to)
    }
    val forward = anchorPage < focusPage
    val firstPage = if (forward) anchorPage else focusPage
    val firstCell = if (forward) anchorCell else focusCell
    val lastPage = if (forward) focusPage else anchorPage
    val lastCell = if (forward) focusCell else anchorCell
    val segments = LinkedHashMap<Int, IntRange>()
    for (page in firstPage..lastPage) {
        val count = charCount(page)?.takeIf { it > 0 } ?: continue
        val range = when (page) {
            firstPage -> firstCell.coerceIn(0, count - 1) until count
            lastPage -> 0..lastCell.coerceIn(0, count - 1)
            else -> 0 until count
        }
        if (!range.isEmpty()) segments[page] = range
    }
    return segments
}

/** Saved reading position: first visible page + in-page fraction. */
data class PdfResumeSnapshot(
    val firstVisiblePage: Int,
    val offsetFraction: Float
)
