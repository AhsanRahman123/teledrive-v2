package com.drdisagree.teledrive.desktop.documents

import java.text.Normalizer

/**
 * Bengali-safe find matching for the document viewers
 * (2.1.19, same class as the HTML find bug): the same
 * visible word typed two ways must match. Matching runs on
 * a normalised copy — NFC both sides (decomposed কো / য় /
 * ড় find composed forms), ZWJ/ZWNJ/ZWSP/BOM dropped from
 * the copy only, hyphen/dash variants and whitespace runs
 * read as one space, Bengali digits read as ASCII — with a
 * per-character map back to original offsets, so highlight
 * ranges cover the original text exactly and counts are
 * true. Originals are never rewritten.
 */
internal fun normalizedFindRanges(
    text: String,
    query: String,
    caseSensitive: Boolean = false,
    wholeWord: Boolean = false,
    cap: Int = Int.MAX_VALUE
): List<IntRange> {
    val needle = findKey(query, caseSensitive)
    if (needle.isEmpty() || text.isEmpty()) return emptyList()
    val (hay, starts, ends) = findKeyWithMap(text, caseSensitive)
    fun isWordChar(ch: Char): Boolean =
        ch.isLetterOrDigit() ||
            Character.getType(ch) ==
                Character.NON_SPACING_MARK.toInt() ||
            Character.getType(ch) ==
                Character.COMBINING_SPACING_MARK.toInt()
    val result = mutableListOf<IntRange>()
    var from = 0
    while (result.size < cap) {
        val at = hay.indexOf(needle, from)
        if (at < 0) break
        val start = starts[at]
        val end = ends[at + needle.length - 1]
        val bounded = !wholeWord ||
            ((start == 0 || !isWordChar(text[start - 1])) &&
                (end >= text.length || !isWordChar(text[end])))
        if (bounded) result += start until end
        from = at + 1
    }
    return result
}

internal fun findKey(text: String, caseSensitive: Boolean): String =
    findKeyWithMap(text, caseSensitive).first.trim()

private fun findKeyWithMap(
    text: String,
    caseSensitive: Boolean
): Triple<String, IntArray, IntArray> {
    val out = StringBuilder(text.length)
    val starts = mutableListOf<Int>()
    val ends = mutableListOf<Int>()
    var lastWasSpace = true
    var i = 0
    while (i < text.length) {
        // Cluster = base + combining marks: NFC length
        // changes stay inside one mapped span, conjuncts
        // are never split.
        var j = i + 1
        while (j < text.length &&
            (Character.getType(text[j]) ==
                Character.NON_SPACING_MARK.toInt() ||
                Character.getType(text[j]) ==
                    Character.COMBINING_SPACING_MARK.toInt())
        ) {
            j++
        }
        val cluster = Normalizer.normalize(
            text.substring(i, j), Normalizer.Form.NFC
        )
        for (char in cluster) {
            when {
                char == '\u200B' || char == '\uFEFF' ||
                    char == '\u200C' || char == '\u200D' -> Unit
                char in '০'..'৯' -> {
                    out.append('0' + (char - '০'))
                    starts += i; ends += j
                    lastWasSpace = false
                }
                char.isWhitespace() || char == '\u00A0' ||
                    char == '-' || char == '\u2010' ||
                    char == '\u2011' || char == '\u2012' ||
                    char == '\u2013' || char == '\u2014' ||
                    char == '\u2212' -> {
                    if (!lastWasSpace) {
                        out.append(' ')
                        starts += i; ends += j
                        lastWasSpace = true
                    }
                }
                else -> {
                    out.append(
                        if (caseSensitive) char
                        else char.lowercaseChar()
                    )
                    starts += i; ends += j
                    lastWasSpace = false
                }
            }
        }
        i = j
    }
    // Trim leading/trailing space from key and map together.
    var lo = 0
    var hi = out.length
    while (lo < hi && out[lo] == ' ') lo++
    while (hi > lo && out[hi - 1] == ' ') hi--
    return Triple(
        out.substring(lo, hi),
        starts.subList(lo, hi).toIntArray(),
        ends.subList(lo, hi).toIntArray()
    )
}

private fun List<Int>.toIntArray(): IntArray =
    IntArray(size) { this[it] }
