package com.drdisagree.teledrive.desktop.documents.books

import java.io.File

/**
 * A tolerant FictionBook (FB2) reader over the raw XML text: title-info
 * gives the book title/author, `<section>` boundaries split chapters,
 * a section's `<title>` names it, `<p>` becomes a paragraph, `<subtitle>`
 * a level-3 heading and `<empty-line/>` a paragraph break. All other tags
 * are stripped, keeping their text. Any failure returns null.
 */
object Fb2Parser {

    fun parse(file: File): ParsedBook? = runCatching {
        parseText(file.readText(Charsets.UTF_8))
    }.getOrNull()

    internal fun parseText(xml: String): ParsedBook? {
        val title = elementText(xml, "book-title")
        val author = authorName(xml)

        val chapters = mutableListOf<BookChapter>()
        var blocks = mutableListOf<BookBlock>()
        var chapterTitle: String? = null
        var seenSection = false

        fun finishChapter() {
            if (blocks.isNotEmpty() || chapterTitle != null) {
                chapters += BookChapter(
                    title = chapterTitle ?: "Chapter ${chapters.size + 1}",
                    blocks = blocks.toList()
                )
            }
            blocks = mutableListOf()
            chapterTitle = null
        }

        var capture: Capture? = null
        val buffer = StringBuilder()
        var inSectionTitle = false

        fun endCapture() {
            val text = collapseWhitespace(buffer.toString())
            buffer.setLength(0)
            when (capture) {
                Capture.PARAGRAPH -> if (text.isNotEmpty() && !inSectionTitle) {
                    blocks += BookBlock.Paragraph(text)
                } else if (text.isNotEmpty() && inSectionTitle && chapterTitle == null) {
                    chapterTitle = text
                }

                Capture.SUBTITLE -> if (text.isNotEmpty()) blocks += BookBlock.Heading(3, text)
                Capture.TITLE -> Unit
                null -> Unit
            }
            capture = null
        }

        var index = 0
        while (index < xml.length) {
            val open = xml.indexOf('<', index)
            if (open < 0) {
                if (capture != null) buffer.append(decodeHtmlEntities(xml.substring(index)))
                break
            }
            if (open > index && capture != null) {
                buffer.append(decodeHtmlEntities(xml.substring(index, open)))
            }
            if (xml.startsWith("<!--", open)) {
                val end = xml.indexOf("-->", open + 4)
                index = if (end < 0) xml.length else end + 3
                continue
            }
            val close = xml.indexOf('>', open)
            if (close < 0) break
            val rawTag = xml.substring(open + 1, close).trim()
            index = close + 1
            if (rawTag.isEmpty() || rawTag.startsWith("!") || rawTag.startsWith("?")) continue
            val closing = rawTag.startsWith("/")
            val selfClosing = rawTag.endsWith("/")
            val name = rawTag.removePrefix("/").removeSuffix("/")
                .trim().takeWhile { !it.isWhitespace() }.lowercase()

            when (name) {
                "section" -> {
                    if (!closing) {
                        if (seenSection || blocks.isNotEmpty() || chapterTitle != null) finishChapter()
                        seenSection = true
                    }
                }

                "title" -> {
                    if (!closing) {
                        inSectionTitle = true
                        capture = Capture.TITLE
                    } else {
                        if (capture == Capture.PARAGRAPH) endCapture()
                        inSectionTitle = false
                        if (capture == Capture.TITLE) capture = null
                    }
                }

                "p" -> {
                    if (!closing) {
                        if (capture != null) endCapture()
                        capture = Capture.PARAGRAPH
                    } else if (capture == Capture.PARAGRAPH) {
                        endCapture()
                    }
                    if (selfClosing && capture == Capture.PARAGRAPH) endCapture()
                }

                "subtitle" -> {
                    if (!closing) {
                        if (capture != null) endCapture()
                        capture = Capture.SUBTITLE
                    } else if (capture == Capture.SUBTITLE) {
                        endCapture()
                    }
                }

                "empty-line" -> Unit // Paragraphs are already separate blocks.

                else -> Unit // Every other tag is stripped; its text is captured by <p>/<subtitle>.
            }
        }
        if (capture != null) endCapture()
        finishChapter()
        if (chapters.isEmpty()) return null
        return ParsedBook(title = title, author = author, chapters = chapters)
    }

    private enum class Capture { PARAGRAPH, SUBTITLE, TITLE }

    private fun elementText(xml: String, element: String): String? {
        val match = Regex(
            """<$element[^>]*>(.*?)</$element>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        ).find(xml) ?: return null
        return collapseWhitespace(
            decodeHtmlEntities(match.groupValues[1].replace(Regex("<[^>]+>"), " "))
        ).ifEmpty { null }
    }

    private fun authorName(xml: String): String? {
        val authorBlock = Regex(
            """<author[^>]*>(.*?)</author>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        ).find(xml)?.groupValues?.get(1) ?: return null
        val parts = listOfNotNull(
            elementText(authorBlock, "first-name"),
            elementText(authorBlock, "middle-name"),
            elementText(authorBlock, "last-name")
        )
        return parts.joinToString(" ").ifEmpty { null }
    }
}
