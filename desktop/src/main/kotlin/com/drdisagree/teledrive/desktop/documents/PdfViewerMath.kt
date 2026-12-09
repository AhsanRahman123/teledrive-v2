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
}
