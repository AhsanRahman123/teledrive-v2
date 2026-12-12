package com.drdisagree.teledrive.desktop.documents.pdfium

import kotlin.math.max
import kotlin.math.min

/** A page size in PDF points (1/72 inch). */
data class PdfSizeF(val width: Float, val height: Float)

/**
 * A rectangle in DISPLAY space: origin at the top-left, y growing downwards,
 * so [top] < [bottom] for a well-formed rect. (PDF user space is bottom-left
 * origin; conversion happens at the PDFium seam, never in these models.)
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

/** One extracted character: its index in the page text, value, display-space box and line. */
data class PdfChar(
    val index: Int,
    val ch: Char,
    val bounds: PdfRectF,
    val line: Int
)

/**
 * The text layer of one page. Invariant: [text] is exactly the characters of
 * [chars] in order (`text[i] == chars[i].ch`, `chars[i].index == i`), so a
 * range into [text] is also a range over [chars]. Line breaks are NOT stored
 * in [text]; they are re-derived from [PdfChar.line] by [textFor]/[reflow].
 */
data class PdfTextPage(
    val pageIndex: Int,
    val text: String,
    val chars: List<PdfChar>,
    /**
     * True when the page is displayed rotated a quarter turn, so text
     * lines run vertically (columns) and nearest-line maths must use
     * the x axis. Selection stays glued to glyphs at every rotation.
     */
    val verticalLines: Boolean = false
) {
    // Placed glyphs grouped by line, computed once: charIndexAt runs
    // on every drag-move event, and re-filtering/re-grouping the
    // whole page there was the drag-selection glitch (frame drops
    // while the highlight chased the pointer).
    private val placedLines: Map<Int, List<PdfChar>> by lazy {
        chars.filter { it.bounds.width > 0f && it.bounds.height > 0f }
            .groupBy { it.line }
    }

    /** All (possibly overlapping) occurrences of [query] in [text], in order. */
    fun findAll(query: String, ignoreCase: Boolean = true): List<IntRange> {
        if (query.isEmpty() || text.isEmpty()) return emptyList()
        val result = mutableListOf<IntRange>()
        var from = 0
        while (from <= text.length - query.length) {
            val hit = text.indexOf(query, from, ignoreCase)
            if (hit < 0) break
            result += hit until hit + query.length
            from = hit + 1 // advance by one so overlapping matches are found
        }
        return result
    }

    /**
     * Display-space highlight rects for [range]: consecutive characters on
     * the same line merge into one rect per line segment.
     */
    fun rectsFor(range: IntRange): List<PdfRectF> {
        if (chars.isEmpty() || range.isEmpty()) return emptyList()
        // chars[i].index == i (class invariant): slice, never scan
        // the whole page on every drag frame.
        val from = range.first.coerceIn(0, chars.lastIndex)
        val to = range.last.coerceIn(from, chars.lastIndex)
        val selected = chars.subList(from, to + 1)
        if (selected.isEmpty()) return emptyList()
        val result = mutableListOf<PdfRectF>()
        var segment: PdfRectF? = null
        var segmentLine = -1
        var previousIndex = -2
        for (char in selected) {
            val current = segment
            segment = if (current != null && char.line == segmentLine &&
                char.index == previousIndex + 1
            ) {
                current.union(char.bounds)
            } else {
                current?.let(result::add)
                segmentLine = char.line
                char.bounds
            }
            previousIndex = char.index
        }
        segment?.let(result::add)
        return result
    }

    /**
     * Index of the glyph nearest to display point ([x], [y]) — the
     * text-flow anchor. Line first (nearest line centre), then the
     * nearest glyph on that line, so dragging below the last line or
     * past a line end still lands on real text, glued to glyphs at
     * every zoom because bounds are already display-space.
     */
    fun charIndexAt(x: Float, y: Float): Int? {
        // Zero-size boxes (spaces and synthetic chars PDFium reports
        // at the origin) must never win "nearest": they used to pull
        // the anchor to the first character, so a small drag selected
        // everything above it.
        val lines = placedLines
        if (lines.isEmpty()) return null
        // Nearest line first (by y for horizontal text, by x for the
        // vertical columns of a quarter-turned page), then the
        // nearest glyph on that line along the reading axis.
        val nearestLine = lines.minByOrNull { (_, lineChars) ->
            if (verticalLines) {
                val left = lineChars.minOf { it.bounds.left }
                val right = lineChars.maxOf { it.bounds.right }
                when {
                    x < left -> left - x
                    x > right -> x - right
                    else -> 0f
                }
            } else {
                val top = lineChars.minOf { it.bounds.top }
                val bottom = lineChars.maxOf { it.bounds.bottom }
                when {
                    y < top -> top - y
                    y > bottom -> y - bottom
                    else -> 0f
                }
            }
        }?.value ?: return null
        return nearestLine.minByOrNull { char ->
            if (verticalLines) {
                when {
                    y < char.bounds.top -> char.bounds.top - y
                    y > char.bounds.bottom -> y - char.bounds.bottom
                    else -> 0f
                }
            } else {
                when {
                    x < char.bounds.left -> char.bounds.left - x
                    x > char.bounds.right -> x - char.bounds.right
                    else -> 0f
                }
            }
        }?.index
    }

    /**
     * Like [charIndexAt] but null when the point is farther than
     * [maxDistance] px from the nearest glyph box. A press in the
     * page margin must not anchor a selection (2.1.1: click selected
     * everything); the viewer pans instead, SumatraPDF-style.
     */
    fun charIndexAtNear(x: Float, y: Float, maxDistance: Float): Int? {
        val index = charIndexAt(x, y) ?: return null
        val bounds = chars.getOrNull(index)?.bounds ?: return null
        val dx = when {
            x < bounds.left -> bounds.left - x
            x > bounds.right -> x - bounds.right
            else -> 0f
        }
        val dy = when {
            y < bounds.top -> bounds.top - y
            y > bounds.bottom -> y - bounds.bottom
            else -> 0f
        }
        return if (kotlin.math.hypot(dx, dy) <= maxDistance) index else null
    }

    /** This page's chars with every bound scaled by [factor]. */
    fun scaled(factor: Float): PdfTextPage =
        if (factor == 1f) {
            this
        } else {
            copy(
                chars = chars.map { char ->
                    char.copy(
                        bounds = PdfRectF(
                            char.bounds.left * factor,
                            char.bounds.top * factor,
                            char.bounds.right * factor,
                            char.bounds.bottom * factor
                        )
                    )
                }
            )
        }

    /** Text-flow range between two glyph indices, either direction. */
    fun flowRange(anchor: Int, focus: Int): IntRange? {
        if (chars.isEmpty()) return null
        val a = anchor.coerceIn(0, chars.lastIndex)
        val b = focus.coerceIn(0, chars.lastIndex)
        return min(a, b)..max(a, b)
    }

    /** The whole word containing [index] (stops at space/punctuation). */
    fun wordRangeAt(index: Int): IntRange? {
        if (chars.isEmpty() || index !in chars.indices) return null
        if (!isWordChar(text[index])) return index..index
        var start = index
        while (start > 0 && isWordChar(text[start - 1]) &&
            chars[start - 1].line == chars[index].line
        ) start--
        var end = index
        while (end < text.lastIndex && isWordChar(text[end + 1]) &&
            chars[end + 1].line == chars[index].line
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

    /** The char range whose boxes' centres fall inside [rect], or null. */
    fun charsInRect(rect: PdfRectF): IntRange? {
        val inside = chars.filter { rect.containsPoint(it.bounds.centerX, it.bounds.centerY) }
        if (inside.isEmpty()) return null
        return inside.first().index..inside.last().index
    }

    /** The text of [range], with a newline inserted wherever the line changes. */
    fun textFor(range: IntRange): String {
        if (chars.isEmpty() || range.isEmpty()) return ""
        val selected = chars.filter { it.index in range }
        if (selected.isEmpty()) return ""
        val out = StringBuilder()
        var previousLine = selected.first().line
        for (char in selected) {
            if (char.line != previousLine) out.append('\n')
            out.append(char.ch)
            previousLine = char.line
        }
        return out.toString()
    }

    companion object {
        /**
         * Re-flow extracted text for copying: wrapped lines inside a
         * paragraph join with a single space; blank lines stay paragraph
         * breaks ("\n\n").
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
