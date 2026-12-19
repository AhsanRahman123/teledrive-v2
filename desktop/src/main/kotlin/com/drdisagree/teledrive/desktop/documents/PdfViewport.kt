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
    private val paddingPx: Int = 12
) {
    val pageCount: Int get() = pageSizes.size

    val contentWidth: Int = maxOf(
        viewportWidth,
        pageSizes.maxOfOrNull { it.widthPx } ?: 0
    )

    val contentHeight: Int = if (pageSizes.isEmpty()) {
        0
    } else {
        paddingPx * 2 +
            pageSizes.sumOf { it.heightPx } +
            gapPx * (pageSizes.size - 1)
    }

    val maxScrollX: Float =
        (contentWidth - viewportWidth).coerceAtLeast(0).toFloat()
    val maxScrollY: Float =
        (contentHeight - viewportHeight).coerceAtLeast(0).toFloat()

    private val tops: IntArray = IntArray(pageSizes.size).also { result ->
        var top = paddingPx
        pageSizes.forEachIndexed { page, size ->
            result[page] = top
            top += size.heightPx + gapPx
        }
    }

    fun pageTop(page: Int): Int =
        tops.getOrElse(page) { paddingPx }

    fun pageLeft(page: Int): Int {
        val width = pageSizes.getOrNull(page)?.widthPx ?: return 0
        return ((contentWidth - width) / 2).coerceAtLeast(0)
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
    fun firstVisiblePage(scrollY: Float): Int {
        if (pageSizes.isEmpty()) return -1
        for (page in pageSizes.indices) {
            if (tops[page] + pageSizes[page].heightPx > scrollY) {
                return page
            }
        }
        return pageSizes.lastIndex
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
        val from = (first - buffer).coerceAtLeast(0)
        val to = (last + buffer).coerceAtMost(pageSizes.lastIndex)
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
            if (y < top) return null // gap above this page
            val size = pageSizes[page]
            if (y > top + size.heightPx) continue
            val left = pageLeft(page)
            return if (x >= left && x <= left + size.widthPx) {
                page
            } else {
                null
            }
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
    val inScrollbarStrip: Boolean
)

fun pdfPressDecision(input: PdfPressInput): PdfPressDecision = when {
    input.inScrollbarStrip -> PdfPressDecision.SCROLLBAR
    input.tertiary -> PdfPressDecision.AUTOSCROLL
    input.secondary -> PdfPressDecision.MENU_OR_DISMISS
    !input.primary -> PdfPressDecision.IGNORE
    !input.onPage -> PdfPressDecision.PAN
    input.ctrl -> PdfPressDecision.RECT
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
