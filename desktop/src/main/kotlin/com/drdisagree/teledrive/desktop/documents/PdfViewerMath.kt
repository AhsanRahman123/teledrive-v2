package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF
import kotlin.math.max
import kotlin.math.min

/** Paged layouts of the PDF viewer (continuous scroll is separate). */
enum class PdfSpreadMode { SINGLE, FACING, BOOK }

/**
 * Pure layout / interaction math for [PdfViewer], kept free of Compose and
 * of the PDFium engine so it is unit-testable: spread grouping for the paged
 * layouts, find-hit cycling, and the pointer/selection coordinate
 * conversions between on-screen display pixels and unrotated page points.
 */
object PdfViewerMath {

    /**
     * Groups page indices into spreads for [mode]:
     *  - SINGLE: one page per spread.
     *  - FACING: pairs (0,1), (2,3), …
     *  - BOOK: the first page alone (the cover), then pairs (1,2), (3,4), …
     */
    fun spreads(pageCount: Int, mode: PdfSpreadMode): List<List<Int>> {
        if (pageCount <= 0) return emptyList()
        val result = mutableListOf<List<Int>>()
        when (mode) {
            PdfSpreadMode.SINGLE -> for (i in 0 until pageCount) result += listOf(i)
            PdfSpreadMode.FACING -> {
                var i = 0
                while (i < pageCount) {
                    result += if (i + 1 < pageCount) listOf(i, i + 1) else listOf(i)
                    i += 2
                }
            }

            PdfSpreadMode.BOOK -> {
                result += listOf(0)
                var i = 1
                while (i < pageCount) {
                    result += if (i + 1 < pageCount) listOf(i, i + 1) else listOf(i)
                    i += 2
                }
            }
        }
        return result
    }

    /** Index of the spread containing [page], or -1 when there is none. */
    fun spreadIndexForPage(spreads: List<List<Int>>, page: Int): Int =
        spreads.indexOfFirst { page in it }

    /** Next/previous index with wraparound; [current] is returned when [size] <= 0. */
    fun cycleIndex(current: Int, delta: Int, size: Int): Int {
        if (size <= 0) return current
        val moved = (current + delta) % size
        return if (moved < 0) moved + size else moved
    }

    /**
     * A pointer position in display pixels relative to the page's on-screen
     * top-left corner. The page composable is laid out at exactly the render
     * bitmap's pixel size, so the pointer offset inside the page box already
     * IS the display-pixel position — this helper is the one place that
     * states (and clamps) that conversion: positions outside the page box
     * clamp to the nearest edge so a drag that leaves the page still selects
     * up to the edge.
     */
    fun pointerToPageDisplayPx(
        pointerX: Float,
        pointerY: Float,
        pageDisplayWidth: Float,
        pageDisplayHeight: Float
    ): Pair<Float, Float> = Pair(
        pointerX.coerceIn(0f, max(0f, pageDisplayWidth)),
        pointerY.coerceIn(0f, max(0f, pageDisplayHeight))
    )

    /**
     * A page-fraction rect mapped into the page box's display pixels:
     * the ONE fraction->px mapping bands, find highlights and the
     * rect selection all draw through, so they stay glued to the
     * glyphs at every zoom by construction.
     */
    fun fractionRectToPx(
        rect: PdfRectF,
        displayWidth: Int,
        displayHeight: Int
    ): PdfRectF = PdfRectF(
        left = rect.left * displayWidth,
        top = rect.top * displayHeight,
        right = rect.right * displayWidth,
        bottom = rect.bottom * displayHeight
    )

    /**
     * A page-fraction rect (display orientation, [rotationQuarter]
     * applied) back to page points with a top-left origin on the
     * UNROTATED page — the annotation record space. Equivalent to
     * [displayRectToPagePoints] on the same rect in display pixels,
     * without depending on the current zoom.
     */
    fun fractionRectToPagePoints(
        rect: PdfRectF,
        rotationQuarter: Int,
        pageWidthPoints: Float,
        pageHeightPoints: Float
    ): PdfRectF {
        val q = ((rotationQuarter % 4) + 4) % 4
        fun point(fx: Float, fy: Float): Pair<Float, Float> = when (q) {
            0 -> (fx * pageWidthPoints) to (fy * pageHeightPoints)
            // Display is the page rotated 90° CW: fx = 1 - py/pageH,
            // fy = px/pageW.
            1 -> (fy * pageWidthPoints) to ((1f - fx) * pageHeightPoints)
            2 -> ((1f - fx) * pageWidthPoints) to ((1f - fy) * pageHeightPoints)
            // 270° CW: fx = py/pageH, fy = 1 - px/pageW.
            else -> ((1f - fy) * pageWidthPoints) to (fx * pageHeightPoints)
        }
        val (ax, ay) = point(rect.left, rect.top)
        val (bx, by) = point(rect.right, rect.bottom)
        return dragRect(ax, ay, bx, by)
    }

    /** A normalised rect (left <= right, top <= bottom) from two drag corners. */
    fun dragRect(x1: Float, y1: Float, x2: Float, y2: Float): PdfRectF = PdfRectF(
        left = min(x1, x2),
        top = min(y1, y2),
        right = max(x1, x2),
        bottom = max(y1, y2)
    )

    /**
     * Converts a rect from display pixels (the rotated, scaled bitmap space
     * that [com.drdisagree.teledrive.desktop.documents.pdfium.PdfTextPage]
     * char boxes live in) back to page points with a top-left origin on the
     * UNROTATED page — the space [PdfAnnotationRecord][com.drdisagree.teledrive.desktop.documents.pdfium.PdfAnnotationRecord]
     * rects are stored in. [rotationQuarter] is clockwise quarter turns.
     */
    fun displayRectToPagePoints(
        rect: PdfRectF,
        scale: Float,
        rotationQuarter: Int,
        pageWidthPoints: Float,
        pageHeightPoints: Float
    ): PdfRectF {
        if (scale <= 0f) return rect
        val q = ((rotationQuarter % 4) + 4) % 4
        fun point(x: Float, y: Float): Pair<Float, Float> {
            val dx = x / scale
            val dy = y / scale
            return when (q) {
                0 -> dx to dy
                // Display is the page rotated 90° clockwise:
                // display = ((pageH - py), px)  =>  px = dy, py = pageH - dx
                1 -> dy to (pageHeightPoints - dx)
                // 180°: display = (pageW - px, pageH - py)
                2 -> (pageWidthPoints - dx) to (pageHeightPoints - dy)
                // 270° clockwise: display = (py, pageW - px)
                else -> (pageWidthPoints - dy) to dx
            }
        }
        val (ax, ay) = point(rect.left, rect.top)
        val (bx, by) = point(rect.right, rect.bottom)
        return dragRect(ax, ay, bx, by)
    }

    /**
     * Fit scale for one page of a spread: [pagesAcross] pages share
     * the viewport width (minus the inter-page gaps), so facing/book
     * view shows the whole spread instead of each page at full
     * viewport width running off both edges (2.1.1 field test).
     * HEIGHT/ACTUAL/CUSTOM are per-page and ignore the sharing.
     */
    fun spreadFitScale(
        fitMode: PdfFitMode,
        pageW: Float,
        pageH: Float,
        viewW: Float,
        viewH: Float,
        dpiScale: Float,
        pagesAcross: Int,
        gapPx: Float = 16f
    ): Float {
        val across = pagesAcross.coerceAtLeast(1)
        val sharedW = if (across > 1) {
            ((viewW - gapPx * (across - 1)) / across).coerceAtLeast(1f)
        } else {
            viewW
        }
        return PdfGeometry.fitScale(fitMode, pageW, pageH, sharedW, viewH, dpiScale)
    }

    /** One rotate step: clockwise = right, counter-clockwise = left. */
    fun rotateQuarter(current: Int, clockwise: Boolean): Int =
        ((current + if (clockwise) 1 else 3) % 4 + 4) % 4

    /**
     * Pan <-> slider mapping for the paged-mode pan sliders. Pan is
     * the content offset (positive = pushed right, viewing the left
     * edge); the slider reads like a scrollbar thumb position
     * (0 = left/top edge in view, 1 = right/bottom edge).
     */
    fun panToSliderFraction(pan: Float, maxPan: Float): Float =
        if (maxPan <= 0f) 0.5f
        else ((maxPan - pan.coerceIn(-maxPan, maxPan)) / (2f * maxPan))

    fun sliderFractionToPan(fraction: Float, maxPan: Float): Float =
        if (maxPan <= 0f) 0f
        else maxPan - fraction.coerceIn(0f, 1f) * 2f * maxPan

    /**
     * One zoom-button step in percent (2.1.7): ten points on the
     * 10% grid. The old ×1.25 steps jumped 100→125→156 and the
     * reset door was hidden inside the percent readout.
     */
    fun zoomStepPercent(currentPercent: Int, direction: Int): Int {
        val snapped = (currentPercent / 10) * 10
        val next = when {
            direction > 0 -> snapped + 10
            direction < 0 ->
                if (snapped < currentPercent) snapped else snapped - 10
            else -> currentPercent
        }
        return next.coerceIn(10, 800)
    }

    /**
     * Ctrl+wheel factor proportional to the reported delta (a
     * standard notch is ~12%), instead of one fixed jump per event
     * whatever the wheel actually did.
     */
    fun wheelZoomFactor(scrollDeltaY: Float): Float {
        val clamped = scrollDeltaY.coerceIn(-6f, 6f)
        return kotlin.math.exp(-clamped * 0.12f)
    }
}

/** PDF toolbar groups (2.1.7 overflow plan). */
enum class PdfToolbarGroup {
    PANELS, TOOLS, PAGE_NAV, LAYOUT, FIT, ZOOM, ROTATE, INVERT,
    ANNOTATIONS, UNDO, FIND, AUTOSCROLL, SLIDESHOW, SCREENSHOT,
    HIDE, FULLSCREEN, SAVE
}

data class PdfToolbarPlan(
    val inRow: Set<PdfToolbarGroup>,
    val inOverflow: Set<PdfToolbarGroup>
)

/**
 * Which PDF toolbar groups sit in the row at [widthDp] and which
 * move into the More menu. The old row was one horizontal-scroll
 * strip wider than the window: the right end ("Save annotated…")
 * was simply cut off with no sign it existed. Now page navigation,
 * the zoom cluster with its 100% reset, Find and the More button
 * are always in the row; every other group is either in the row or
 * in the menu — never clipped, never lost.
 */
/**
 * Real group widths in dp, from the fixed control sizes the
 * row is built from (icon button 40, segment text + 20 padding,
 * page box 56, zoom cluster with fixed-width percent, gaps 4).
 * The plan is cumulative over these widths in priority order —
 * a group joins the row only once every higher-priority group
 * plus itself fits — instead of the hand-raised per-group
 * thresholds that withheld groups while empty space sat beside
 * the row (2026-12-24). Runtime-measured widths
 * (onSizeChanged in the viewer) override these defaults
 * through [pdfToolbarPlan] measuredWidths, so a font/locale
 * change re-plans from the true row, not an estimate.
 */
val pdfToolbarGroupWidthsDp: Map<PdfToolbarGroup, Int> = mapOf(
    PdfToolbarGroup.PANELS to 232,
    PdfToolbarGroup.PAGE_NAV to 176,
    PdfToolbarGroup.LAYOUT to 452,
    PdfToolbarGroup.FIT to 84,
    PdfToolbarGroup.ZOOM to 244,
    PdfToolbarGroup.TOOLS to 92,
    PdfToolbarGroup.SCREENSHOT to 44,
    PdfToolbarGroup.AUTOSCROLL to 44,
    PdfToolbarGroup.SLIDESHOW to 44,
    PdfToolbarGroup.ROTATE to 88,
    PdfToolbarGroup.UNDO to 44,
    PdfToolbarGroup.INVERT to 44,
    PdfToolbarGroup.ANNOTATIONS to 44,
    PdfToolbarGroup.FIND to 44,
    PdfToolbarGroup.SAVE to 44,
    PdfToolbarGroup.HIDE to 44,
    PdfToolbarGroup.FULLSCREEN to 44
)

/**
 * Priority order groups claim row space in. Screenshot sits
 * ahead of the wide layout segments on purpose: it is the one
 * small group that fits the reservation gap before Layout, so
 * Layout still joins by 1100dp and Screenshot is never the
 * group a wider window takes away.
 */
private val pdfToolbarPriority = listOf(
    PdfToolbarGroup.PAGE_NAV,
    PdfToolbarGroup.ZOOM,
    PdfToolbarGroup.TOOLS,
    PdfToolbarGroup.SCREENSHOT,
    PdfToolbarGroup.LAYOUT,
    PdfToolbarGroup.PANELS,
    PdfToolbarGroup.FIT,
    PdfToolbarGroup.FIND,
    PdfToolbarGroup.AUTOSCROLL,
    PdfToolbarGroup.SLIDESHOW,
    PdfToolbarGroup.ROTATE,
    PdfToolbarGroup.SAVE,
    PdfToolbarGroup.UNDO,
    PdfToolbarGroup.INVERT,
    PdfToolbarGroup.ANNOTATIONS,
    PdfToolbarGroup.HIDE,
    PdfToolbarGroup.FULLSCREEN
)

/**
 * Minimum total width kept for the two distribution spacers
 * either side of the centre groups, so a group joining the row
 * never squeezes the centre flush against its neighbours.
 */
private const val PDF_TOOLBAR_SPACER_MIN_DP = 12

fun pdfToolbarPlan(
    widthDp: Int,
    hasFullscreen: Boolean,
    hasSave: Boolean,
    measuredWidthsDp: Map<PdfToolbarGroup, Int> = emptyMap(),
    // Fixed chrome that is always in the row but is not a
    // toolbar group (2.1.18: the Documents tabs toggle). It is
    // reserved up front so groups overflow to More instead of
    // clipping past the row end.
    reservedWidthDp: Int = 0
): PdfToolbarPlan {
    val all = PdfToolbarGroup.entries.filter {
        (it != PdfToolbarGroup.FULLSCREEN || hasFullscreen) &&
            (it != PdfToolbarGroup.SAVE || hasSave)
    }.toSet()
    // Monotonic prefix plan (2026-12-24): groups join in
    // priority order and the first group that does not fit
    // stops the row — later groups never jump the queue into
    // the leftover. The greedy fill this replaced was not
    // monotonic: at 440dp Screenshot fit the leftover, at
    // 480dp Fit claimed the space first and Screenshot fell
    // back into More, so widening the window lost a group.
    // Reserving each group's space for the groups ahead of it
    // makes widening only ever add groups. The price is
    // bounded empty space while the next priority group is
    // still too wide (worst case just below Layout's entry);
    // that trade is deliberate — a group vanishing on widen
    // is the worse defect.
    //
    // Accounting uses full group widths (measured where the
    // viewer has reported them), never the narrow-core trims:
    // "/ N" returning at 560dp and Reset 100% at 760dp must
    // not displace a group that joined while they were hidden.
    // Core (page nav + zoom + More) is always in the row; at
    // the 480dp minimum those trims are what make the actual
    // core fit there (372dp of the 480). Select/Hand joins at
    // 560dp and its width is reserved below that too, so its
    // arrival displaces nothing either.
    var used = 16 + 44 + reservedWidthDp // padding + More + fixed chrome
    val inRow = mutableSetOf<PdfToolbarGroup>()
    for (group in pdfToolbarPriority) {
        if (group !in all) continue
        val fullWidth = pdfToolbarGroupWidthsDp[group] ?: 44
        // Core groups with narrow trims (zoom Reset hides
        // below 760dp, page "/ N" below 560dp) report their
        // TRIMMED measured width at narrow widths. Planning
        // from that let Screenshot join at 600dp, then fall
        // back into More when widening restored Reset — the
        // exact widening-loses-a-group defect this plan
        // exists to prevent (render test, CI 2026-12-24).
        // Their reservation is therefore the full width;
        // a measured width only ever raises it (font/locale).
        // Fixed-width groups keep the measured override.
        val measured = measuredWidthsDp[group]
        val plannedWidth = when (group) {
            PdfToolbarGroup.PAGE_NAV, PdfToolbarGroup.ZOOM ->
                maxOf(measured ?: fullWidth, fullWidth)
            else -> measured ?: fullWidth
        }
        val w = plannedWidth + 4
        when (group) {
            PdfToolbarGroup.PAGE_NAV, PdfToolbarGroup.ZOOM -> {
                inRow += group
                used += w
            }
            PdfToolbarGroup.TOOLS -> {
                if (widthDp >= 560) inRow += group
                used += w
            }
            else -> {
                if (used + w + PDF_TOOLBAR_SPACER_MIN_DP >
                    widthDp
                ) {
                    break
                }
                inRow += group
                used += w
            }
        }
    }
    return PdfToolbarPlan(inRow, all - inRow)
}

/**
 * First-open framing (2.1.12): a PDF never opened before fits the
 * page (paged) or the width (continuous) instead of Actual size,
 * whose first page arrived cut off at the right/bottom on his
 * window. A saved per-file choice always wins, including a saved
 * Actual.
 */
fun pdfFirstOpenFitMode(
    hasSavedState: Boolean,
    savedFitMode: PdfFitMode,
    continuous: Boolean
): PdfFitMode = when {
    hasSavedState -> savedFitMode
    continuous -> PdfFitMode.WIDTH
    else -> PdfFitMode.PAGE
}

/** Why a PDF could not open, named for the error state. */
enum class PdfOpenErrorKind {
    MISSING_FILE, EMPTY_FILE, INCOMPLETE_FETCH,
    PASSWORD, CORRUPT, ENGINE_UNAVAILABLE, UNKNOWN
}

data class PdfOpenError(
    val kind: PdfOpenErrorKind,
    val message: String
)

/**
 * FPDF_GetLastError codes (fpdfview.h): 1 unknown, 2 file,
 * 3 format, 4 password, 5 security, 6 page. Mapped to named
 * errors so a password PDF no longer reads as generic failure
 * and a corrupt/truncated one says so.
 */
fun pdfOpenErrorFor(
    lastErrorCode: Int,
    fileExists: Boolean,
    fileSizeBytes: Long
): PdfOpenError = when {
    !fileExists -> PdfOpenError(
        PdfOpenErrorKind.MISSING_FILE,
        "The PDF file is not on this PC yet. Download it, " +
            "then open it again."
    )
    fileSizeBytes <= 0L -> PdfOpenError(
        PdfOpenErrorKind.EMPTY_FILE,
        "The PDF file is empty (0 bytes), so there is nothing " +
            "to open. Download it again."
    )
    lastErrorCode == 4 || lastErrorCode == 5 -> PdfOpenError(
        PdfOpenErrorKind.PASSWORD,
        "This PDF is password-protected. Open it in your PDF " +
            "reader to enter the password."
    )
    lastErrorCode == 2 -> PdfOpenError(
        PdfOpenErrorKind.MISSING_FILE,
        "The PDF file could not be read from disk. It may " +
            "still be downloading."
    )
    lastErrorCode == 3 || lastErrorCode == 6 -> PdfOpenError(
        PdfOpenErrorKind.CORRUPT,
        "This PDF is damaged or incomplete, so its pages " +
            "cannot be read. Download it again."
    )
    else -> PdfOpenError(
        PdfOpenErrorKind.UNKNOWN,
        "This PDF could not be opened here (PDFium error " +
            "$lastErrorCode)."
    )
}

/** Fetched-copy size verdict (2.1.12). */
enum class PdfFetchedSizeVerdict {
    OK, UNKNOWN_EXPECTED, INCOMPLETE, LARGER_THAN_EXPECTED
}

/**
 * A fetched preview copy shorter than the file's true size is a
 * truncated download: opening it spun ~18 s then failed generic
 * (38.6 MB file, 2.1.11). Named up front instead. Only applied
 * by the caller to fetched copies, never to the user's own
 * local file whose recorded size may simply be stale.
 */
fun pdfFetchedSizeVerdict(
    expectedBytes: Long,
    actualBytes: Long
): PdfFetchedSizeVerdict = when {
    expectedBytes <= 0L -> PdfFetchedSizeVerdict.UNKNOWN_EXPECTED
    actualBytes < expectedBytes ->
        PdfFetchedSizeVerdict.INCOMPLETE
    actualBytes > expectedBytes ->
        PdfFetchedSizeVerdict.LARGER_THAN_EXPECTED
    else -> PdfFetchedSizeVerdict.OK
}

fun pdfIncompleteFetchMessage(
    expectedBytes: Long,
    actualBytes: Long
): String {
    fun mb(bytes: Long): String =
        "%.1f MB".format(bytes / (1024.0 * 1024.0))
    return "This PDF did not finish downloading " +
        "(${mb(actualBytes)} of ${mb(expectedBytes)}). " +
        "Download it again, then open it."
}

/** Opening stage text by elapsed wait (2.1.12): honest stages,
 * never a bare spinner pinned with no word for tens of seconds. */
fun pdfOpeningStageText(
    fileName: String,
    elapsedMs: Long,
    sizeBytes: Long
): String = when {
    elapsedMs < 4_000L -> "Opening $fileName\u2026"
    elapsedMs < 12_000L ->
        "Opening $fileName\u2026 still working" +
            if (sizeBytes > 0) {
                " (${"%.1f".format(sizeBytes / (1024.0 * 1024.0))} MB)"
            } else {
                ""
            }
    else ->
        "Opening $fileName\u2026 the PDF engine is taking " +
            "longer than usual. It has not given up."
}
