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
    val chars: List<PdfChar>
) {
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
        val selected = chars.filter { it.index in range }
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
