package com.drdisagree.teledrive.desktop.documents.pdfium

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A page size in PDF points (1/72 inch). */
data class PdfSizeF(val width: Float, val height: Float)

/**
 * A rectangle. In the selection layer every rect is in PAGE FRACTIONS
 * (0..1 across the displayed page, origin top-left, y down) unless a
 * name says otherwise (annotation records are page points). Fractions
 * are the one glued geometry: glyphs, bands, find highlights and the
 * rect selection all derive from them, so zoom can never move a band
 * off its glyphs (2.1.5, ported from Android vc221/vc229).
 */
data class PdfRectF(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun union(other: PdfRectF): PdfRectF = PdfRectF(
        left = min(left, other.left),
        top = min(top, other.top),
        right = max(right, other.right),
        bottom = max(bottom, other.bottom)
    )

    fun containsPoint(x: Float, y: Float): Boolean =
        x >= left && x <= right && y >= top && y <= bottom
}

/**
 * One extracted character with its OWN page-fraction glyph box (from
 * FPDFText char boxes). Raw cells arrive in PDF content-stream order,
 * which is not visual reading order in table/CV PDFs; [PdfTextPage.build]
 * canonicalises them geometrically.
 */
data class PdfCharCell(
    val char: Char,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun contains(x: Float, y: Float): Boolean =
        x >= left && x <= right && y >= top && y <= bottom

    /** Distance from a point to this rect (0 when inside). */
    fun distanceTo(x: Float, y: Float): Float {
        val dx = when {
            x < left -> left - x
            x > right -> x - right
            else -> 0f
        }
        val dy = when {
            y < top -> top - y
            y > bottom -> y - bottom
            else -> 0f
        }
        return sqrt(dx * dx + dy * dy)
    }
}

/**
 * How the displayed page is turned relative to reading order. Cell
 * boxes are extracted in DISPLAY fractions (the rotation already
 * applied), so line grouping must know which way lines run:
 *  - NORMAL: lines are rows, top-to-bottom, cells left-to-right.
 *  - ROTATED_CW (90°): lines are columns; the first line is the
 *    RIGHT column, cells run top-to-bottom.
 *  - UPSIDE_DOWN (180°): rows bottom-to-top, cells right-to-left.
 *  - ROTATED_CCW (270° CW): columns left-to-right, cells
 *    bottom-to-top.
 */
enum class PdfReadingOrientation {
    NORMAL, ROTATED_CW, UPSIDE_DOWN, ROTATED_CCW;

    companion object {
        fun fromRotationQuarter(rotationQuarter: Int): PdfReadingOrientation =
            when (((rotationQuarter % 4) + 4) % 4) {
                1 -> ROTATED_CW
                2 -> UPSIDE_DOWN
                3 -> ROTATED_CCW
                else -> NORMAL
            }
    }
}

/**
 * A page's text as canonical cells in page fractions, extracted ONCE
 * per (page, rotation) — zoom never re-extracts and never rescales a
 * copy. Indices into [cells] are the selection currency: a selection
 * is an IntRange over canonical indices, and the bands, the copied
 * text, find highlights and annotation rects all derive from the same
 * cells, so they cannot disagree.
 */
class PdfTextPage private constructor(
    val pageIndex: Int,
    val cells: List<PdfCharCell>,
    /** Canonical index of the first cell of each line. */
    val lineStarts: List<Int>,
    private val cellLine: IntArray,
    /** Median line height in page fractions (hit-test tolerance). */
    val medianLineHeight: Float,
    /**
     * The page HAS extractable text but not one glyph carried a
     * usable box (2.1.7): selection cannot anchor, but this is not
     * a scanned page and must not be labelled as one.
     */
    val hasTextWithoutGeometry: Boolean = false
) {
    /** The page's text in canonical order (line breaks NOT stored;
     * [textFor] re-derives them, so find ranges index [cells]). */
    val text: String = buildString(cells.size) { cells.forEach { append(it.char) } }

    /**
     * Per-line union boxes, the nearestCell line index (2.1.9):
     * distance to a line's union box is a lower bound on the
     * distance to every cell in it, so lines can be visited
     * nearest-first and pruned exactly — same answer as the
     * old O(cells) scan, without scanning a dense page on
     * every drag-move event.
     */
    private val lineBboxes: List<PdfRectF> = run {
        if (cells.isEmpty() || lineStarts.isEmpty()) {
            emptyList()
        } else {
            lineStarts.mapIndexed { line, start ->
                val end = if (line + 1 < lineStarts.size) {
                    lineStarts[line + 1] - 1
                } else {
                    cells.lastIndex
                }
                var l = Float.POSITIVE_INFINITY
                var t = Float.POSITIVE_INFINITY
                var r = Float.NEGATIVE_INFINITY
                var b = Float.NEGATIVE_INFINITY
                for (i in start..end) {
                    val c = cells[i]
                    l = min(l, c.left); t = min(t, c.top)
                    r = max(r, c.right); b = max(b, c.bottom)
                }
                PdfRectF(l, t, r, b)
            }
        }
    }

    val charCount: Int get() = cells.size
    val isEmpty: Boolean get() = cells.isEmpty()

    fun lineOf(cellIndex: Int): Int = cellLine[cellIndex]

    /** All (possibly overlapping) occurrences of [query] in [text], in order. */
    fun findAll(query: String, ignoreCase: Boolean = true): List<IntRange> =
        pdfFindRanges(text, query, caseSensitive = !ignoreCase, wholeWord = false)

    /** Find with the PDFGear toggles (2.1.13): case + whole word. */
    fun findAll(
        query: String,
        caseSensitive: Boolean,
        wholeWord: Boolean
    ): List<IntRange> = pdfFindRanges(text, query, caseSensitive, wholeWord)

    /**
     * The cell a press at page-fraction ([x], [y]) means: the smallest
     * cell containing the point; otherwise the nearest cell, accepted
     * only within [NEAREST_CELL_MAX_LINE_HEIGHTS] median line heights
     * (a press in open margin selects nothing rather than grabbing a
     * far-away row). Ties break toward the earlier canonical cell.
     */
    fun hitCell(x: Float, y: Float): Int? {
        val nearest = nearestCell(x, y) ?: return null
        val cell = cells[nearest]
        if (cell.contains(x, y)) return nearest
        val limit = NEAREST_CELL_MAX_LINE_HEIGHTS *
            max(medianLineHeight, MIN_LINE_HEIGHT_FRACTION)
        return if (cell.distanceTo(x, y) <= limit) nearest else null
    }

    /**
     * The cell nearest to ([x], [y]) with no distance limit — the
     * drag focus, so dragging past a line end or below the last line
     * still lands on real text. Smallest containing cell wins, so
     * overlapping row spans cannot hand the point to the wrong row.
     */
    fun nearestCell(x: Float, y: Float): Int? {
        if (cells.isEmpty()) return null
        if (lineBboxes.isEmpty()) return null
        // Visit lines nearest-first by union-box distance (a
        // lower bound for their cells) and prune exactly:
        //  - a containing cell can only live in a line whose box
        //    contains the point (distance 0), scanned first;
        //  - once no containing cell exists, lines whose lower
        //    bound exceeds the best distance cannot win or tie.
        // Ties keep the earlier canonical cell, as before.
        val lineOrder = lineBboxes.indices.sortedBy { line ->
            val box = lineBboxes[line]
            val dx = when {
                x < box.left -> box.left - x
                x > box.right -> x - box.right
                else -> 0f
            }
            val dy = when {
                y < box.top -> box.top - y
                y > box.bottom -> y - box.bottom
                else -> 0f
            }
            dx * dx + dy * dy
        }
        var containing = -1
        var containingArea = Float.POSITIVE_INFINITY
        var nearest = -1
        var nearestDistance = Float.POSITIVE_INFINITY
        for (line in lineOrder) {
            val box = lineBboxes[line]
            val dx = when {
                x < box.left -> box.left - x
                x > box.right -> x - box.right
                else -> 0f
            }
            val dy = when {
                y < box.top -> box.top - y
                y > box.bottom -> y - box.bottom
                else -> 0f
            }
            val lowerBound = sqrt(dx * dx + dy * dy)
            if (containing >= 0 && lowerBound > 0f) break
            if (containing < 0 && lowerBound > nearestDistance) break
            val start = lineStarts[line]
            val end = if (line + 1 < lineStarts.size) {
                lineStarts[line + 1] - 1
            } else {
                cells.lastIndex
            }
            for (i in start..end) {
                val c = cells[i]
                if (c.contains(x, y)) {
                    val area = max(c.width, 0f) * max(c.height, 0f)
                    if (area < containingArea ||
                        (area == containingArea && i < containing)
                    ) {
                        containingArea = area
                        containing = i
                    }
                } else if (containing < 0) {
                    val d = c.distanceTo(x, y)
                    if (d < nearestDistance ||
                        (d == nearestDistance && i < nearest)
                    ) {
                        nearestDistance = d
                        nearest = i
                    }
                }
            }
        }
        return if (containing >= 0) containing else nearest
    }

    /** One union rect per canonical line the range touches, in page
     * fractions — the selection band / find highlight. */
    fun rectsFor(range: IntRange): List<PdfRectF> {
        if (cells.isEmpty() || range.first > range.last) return emptyList()
        val from = range.first.coerceIn(0, cells.lastIndex)
        val to = range.last.coerceIn(from, cells.lastIndex)
        val rects = ArrayList<PdfRectF>()
        var lineStart = from
        for (i in from..to) {
            if (i > from && cellLine[i] != cellLine[lineStart]) {
                rects += unionRect(lineStart, i - 1)
                lineStart = i
            }
        }
        rects += unionRect(lineStart, to)
        return rects
    }

    private fun unionRect(from: Int, to: Int): PdfRectF {
        var l = Float.POSITIVE_INFINITY
        var t = Float.POSITIVE_INFINITY
        var r = Float.NEGATIVE_INFINITY
        var b = Float.NEGATIVE_INFINITY
        for (i in from..to) {
            val c = cells[i]
            l = min(l, c.left); t = min(t, c.top)
            r = max(r, c.right); b = max(b, c.bottom)
        }
        return PdfRectF(l, t, r, b)
    }

    /** Text-flow range between two cell indices, either direction. */
    fun flowRange(anchor: Int, focus: Int): IntRange? {
        if (cells.isEmpty()) return null
        val a = anchor.coerceIn(0, cells.lastIndex)
        val b = focus.coerceIn(0, cells.lastIndex)
        return min(a, b)..max(a, b)
    }

    /** The whole word containing [index] (stops at space/punctuation). */
    fun wordRangeAt(index: Int): IntRange? {
        if (cells.isEmpty() || index !in cells.indices) return null
        if (!isWordChar(text[index])) return index..index
        var start = index
        while (start > 0 && isWordChar(text[start - 1]) &&
            cellLine[start - 1] == cellLine[index]
        ) start--
        var end = index
        while (end < text.lastIndex && isWordChar(text[end + 1]) &&
            cellLine[end + 1] == cellLine[index]
        ) end++
        return start..end
    }

    /**
     * Double-click-drag: from the anchor word to the word under
     * [focus], extending one whole word at a time.
     */
    fun wordFlowRange(anchorWord: IntRange, focus: Int): IntRange? {
        val focusWord = wordRangeAt(focus) ?: return anchorWord
        return min(anchorWord.first, focusWord.first)..
            max(anchorWord.last, focusWord.last)
    }

    private fun isWordChar(ch: Char): Boolean =
        ch.isLetterOrDigit() || ch == '_' || ch == '\'' || ch == '-'

    /** The cell range whose centres fall inside fraction [rect], or null. */
    fun charsInRect(rect: PdfRectF): IntRange? {
        var first = -1
        var last = -1
        for (i in cells.indices) {
            if (rect.containsPoint(cells[i].centerX, cells[i].centerY)) {
                if (first < 0) first = i
                last = i
            }
        }
        return if (first < 0) null else first..last
    }

    /** The text of [range], with a newline wherever the line changes. */
    fun textFor(range: IntRange): String {
        if (cells.isEmpty() || range.first > range.last) return ""
        val from = range.first.coerceIn(0, cells.lastIndex)
        val to = range.last.coerceIn(from, cells.lastIndex)
        val out = StringBuilder()
        var previousLine = -1
        for (i in from..to) {
            val line = cellLine[i]
            if (previousLine >= 0 && line != previousLine) out.append('\n')
            out.append(cells[i].char)
            previousLine = line
        }
        return out.toString()
    }

    companion object {
        /** A press farther than this (in median line heights) from
         * every cell means "no text here", not "nearest text". */
        const val NEAREST_CELL_MAX_LINE_HEIGHTS = 0.75f

        /** Floor for the tolerance when a page's lines are hairline. */
        const val MIN_LINE_HEIGHT_FRACTION = 0.004f

        fun empty(pageIndex: Int): PdfTextPage =
            PdfTextPage(pageIndex, emptyList(), emptyList(), IntArray(0), 0f)

        /**
         * Build the canonical model from raw extracted cells (any
         * order — the PDFium stream order included). Stream control
         * characters carry no geometry and are dropped; a degenerate
         * rect (some space glyphs report a zero box at the origin)
         * inherits a zero-width box at the previous raw cell's right
         * edge on that cell's span, so it can never drag a band to
         * the page origin. Lines are grouped GEOMETRICALLY and
         * ordered for reading under [orientation].
         */
        fun build(
            pageIndex: Int,
            rawCells: List<PdfCharCell>,
            orientation: PdfReadingOrientation = PdfReadingOrientation.NORMAL
        ): PdfTextPage {
            // Pass 1: drop control chars, repair degenerate rects in
            // raw (stream-local) order. A degenerate cell BEFORE the
            // first usable box used to be dropped outright (2.1.7):
            // on a page whose leading glyphs report zero boxes that
            // silently ate text, and when every glyph was degenerate
            // the page was misread as scanned. Leading degenerate
            // cells now anchor to the first usable box, and a page
            // with text but no usable box at all says exactly that.
            val usable = rawCells.filter {
                it.char != '\n' && it.char != '\r' && it.char != '\u0000'
            }
            val firstUsable = usable.firstOrNull {
                it.right > it.left && it.bottom > it.top
            }
            if (firstUsable == null) {
                // Degenerate whitespace alone is not text: that
                // page is scanned/empty, not no-geometry.
                return if (usable.none { !it.char.isWhitespace() }) {
                    empty(pageIndex)
                } else {
                    PdfTextPage(
                        pageIndex, emptyList(), emptyList(),
                        IntArray(0), 0f, hasTextWithoutGeometry = true
                    )
                }
            }
            val repaired = ArrayList<PdfCharCell>(usable.size)
            var prev: PdfCharCell? = null
            for (cell in usable) {
                // Leading degenerate WHITESPACE still drops: it is
                // not text, and keeping it put a phantom space at
                // the head of every selection/copy. Leading
                // degenerate letters anchor and survive.
                if (prev == null && cell.char.isWhitespace() &&
                    (cell.right <= cell.left || cell.bottom <= cell.top)
                ) {
                    continue
                }
                val fixed = if (cell.right <= cell.left || cell.bottom <= cell.top) {
                    val p = prev
                    when {
                        p == null -> PdfCharCell(
                            cell.char,
                            firstUsable.left, firstUsable.top,
                            firstUsable.left, firstUsable.bottom
                        )
                        orientation == PdfReadingOrientation.ROTATED_CW ||
                            orientation == PdfReadingOrientation.ROTATED_CCW ->
                            PdfCharCell(cell.char, p.left, p.bottom, p.right, p.bottom)
                        else ->
                            PdfCharCell(cell.char, p.right, p.top, p.right, p.bottom)
                    }
                } else {
                    cell
                }
                repaired += fixed
                prev = fixed
            }

            // Pass 2: group into lines geometrically. A cell joins the
            // open line when its centre on the cross axis is within
            // half the taller extent of the line's running centre.
            val vertical = orientation == PdfReadingOrientation.ROTATED_CW ||
                orientation == PdfReadingOrientation.ROTATED_CCW
            fun cross(cell: PdfCharCell): Float =
                if (vertical) cell.centerX else cell.centerY
            fun extent(cell: PdfCharCell): Float =
                if (vertical) cell.width else cell.height
            val byCross = repaired.sortedWith(
                compareBy({ cross(it) }, { if (vertical) it.top else it.left })
            )
            val lines = ArrayList<MutableList<PdfCharCell>>()
            var openLine: MutableList<PdfCharCell>? = null
            var openCrossSum = 0.0
            var openExtent = 0f
            for (cell in byCross) {
                val line = openLine
                if (line != null &&
                    abs(cross(cell) - (openCrossSum / line.size).toFloat()) <
                    max(openExtent, extent(cell)) / 2f
                ) {
                    line += cell
                    openCrossSum += cross(cell)
                    openExtent = max(openExtent, extent(cell))
                } else {
                    val fresh = mutableListOf(cell)
                    lines += fresh
                    openLine = fresh
                    openCrossSum = cross(cell).toDouble()
                    openExtent = extent(cell)
                }
            }

            // Pass 3: order lines and cells for reading.
            val orderedLines = when (orientation) {
                PdfReadingOrientation.NORMAL ->
                    lines.sortedBy { line -> line.minOf { it.top } }
                PdfReadingOrientation.UPSIDE_DOWN ->
                    lines.sortedByDescending { line -> line.maxOf { it.bottom } }
                PdfReadingOrientation.ROTATED_CW ->
                    lines.sortedByDescending { line -> line.maxOf { it.right } }
                PdfReadingOrientation.ROTATED_CCW ->
                    lines.sortedBy { line -> line.minOf { it.left } }
            }
            val cells = ArrayList<PdfCharCell>(repaired.size)
            val lineStarts = ArrayList<Int>(orderedLines.size)
            val cellLine = IntArray(repaired.size)
            orderedLines.forEachIndexed { lineIndex, line ->
                lineStarts += cells.size
                val orderedCells = when (orientation) {
                    PdfReadingOrientation.NORMAL ->
                        line.sortedBy { it.left }
                    PdfReadingOrientation.UPSIDE_DOWN ->
                        line.sortedByDescending { it.right }
                    PdfReadingOrientation.ROTATED_CW ->
                        line.sortedBy { it.top }
                    PdfReadingOrientation.ROTATED_CCW ->
                        line.sortedByDescending { it.bottom }
                }
                for (cell in orderedCells) {
                    cellLine[cells.size] = lineIndex
                    cells += cell
                }
            }
            val heights = cells.map { if (vertical) it.width else it.height }.sorted()
            val median = if (heights.isEmpty()) 0f else heights[heights.size / 2]
            return PdfTextPage(pageIndex, cells, lineStarts, cellLine, median)
        }

        /**
         * Re-flow extracted text for copying: wrapped lines inside a
         * paragraph join with a single space; blank lines stay
         * paragraph breaks ("\n\n").
         */
        fun reflow(text: String): String {
            if (text.isEmpty()) return text
            val paragraphs = mutableListOf<List<String>>()
            var current = mutableListOf<String>()
            for (rawLine in text.split('\n')) {
                val line = rawLine.trim()
                if (line.isEmpty()) {
                    if (current.isNotEmpty()) {
                        paragraphs += current
                        current = mutableListOf()
                    }
                } else {
                    current += line
                }
            }
            if (current.isNotEmpty()) paragraphs += current
            return paragraphs.joinToString("\n\n") { it.joinToString(" ") }
        }
    }
}

/** One outline (bookmark) entry; [pageIndex] is -1 when it has no destination. */
data class PdfOutlineEntry(
    val title: String,
    val pageIndex: Int,
    val level: Int,
    val children: List<PdfOutlineEntry> = emptyList()
)

/**
 * A highlight/underline to write into a document copy. [rects] are in PAGE
 * POINTS with a top-left origin (display orientation, unrotated page).
 */
data class PdfAnnotationRecord(
    val pageIndex: Int,
    val rects: List<PdfRectF>,
    val underline: Boolean,
    val colorArgb: Int
)

/**
 * All (possibly overlapping) occurrences of [query] in [text], in
 * order, with the PDFGear find toggles (2.1.13): [caseSensitive]
 * and [wholeWord]. A whole word is bounded by non-letter/digit
 * characters (or the text edges), so Bengali words bound the
 * same way Latin ones do; combining marks count as word
 * characters so a conjunct is never split by the boundary test.
 */
fun pdfFindRanges(
    text: String,
    query: String,
    caseSensitive: Boolean,
    wholeWord: Boolean
): List<IntRange> {
    if (query.isEmpty() || text.isEmpty()) return emptyList()
    fun isWordChar(ch: Char): Boolean =
        ch.isLetterOrDigit() ||
            Character.getType(ch) == Character.NON_SPACING_MARK.toInt() ||
            Character.getType(ch) == Character.COMBINING_SPACING_MARK.toInt()
    val result = mutableListOf<IntRange>()
    var from = 0
    while (from <= text.length - query.length) {
        val hit = text.indexOf(query, from, ignoreCase = !caseSensitive)
        if (hit < 0) break
        val end = hit + query.length
        val bounded = !wholeWord ||
            ((hit == 0 || !isWordChar(text[hit - 1])) &&
                (end >= text.length || !isWordChar(text[end])))
        if (bounded) result += hit until end
        from = hit + 1 // advance by one so overlapping matches are found
    }
    return result
}
