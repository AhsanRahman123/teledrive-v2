package com.drdisagree.teledrive.desktop.documents.books

/** One block of reflowable book text (spec Part 8.2 reading surface). */
sealed interface BookBlock {
    data class Heading(val level: Int, val text: String) : BookBlock
    data class Paragraph(val text: String) : BookBlock
    data class ListItem(val text: String) : BookBlock

    /** An image reference; [source] is the raw src (parsers may resolve it to an archive entry). */
    data class ImageRef(val source: String) : BookBlock
}

private val NAMED_ENTITIES = mapOf(
    "amp" to "&",
    "lt" to "<",
    "gt" to ">",
    "quot" to "\"",
    "apos" to "'",
    "nbsp" to " "
)

private val ENTITY_PATTERN = Regex("&(#x[0-9a-fA-F]+|#\\d+|[a-zA-Z][a-zA-Z0-9]*);")

/** Decodes the common named entities and numeric (decimal / hex) entities. */
internal fun decodeHtmlEntities(text: String): String =
    ENTITY_PATTERN.replace(text) { match ->
        val body = match.groupValues[1]
        when {
            body.startsWith("#x") || body.startsWith("#X") ->
                body.substring(2).toIntOrNull(16)?.let { code ->
                    runCatching { String(Character.toChars(code)) }.getOrNull()
                } ?: match.value

            body.startsWith("#") ->
                body.substring(1).toIntOrNull()?.let { code ->
                    runCatching { String(Character.toChars(code)) }.getOrNull()
                } ?: match.value

            else -> NAMED_ENTITIES[body.lowercase()] ?: match.value
        }
    }

internal fun collapseWhitespace(text: String): String =
    text.replace(' ', ' ').replace(Regex("\\s+"), " ").trim()

/**
 * A small hand-rolled HTML/XHTML tokenizer (no external libraries) that
 * flattens a chapter document into [BookBlock]s: script/style/head content
 * is dropped, headings keep their level, list items stay items, inline
 * tags contribute only their text, and images become [BookBlock.ImageRef].
 */
object HtmlTextParser {

    fun parse(html: String): List<BookBlock> {
        val blocks = mutableListOf<BookBlock>()
        val buffer = StringBuilder()
        var kind = Kind.PARAGRAPH
        var headingLevel = 0
        var skipDepth = 0

        fun flush() {
            val text = collapseWhitespace(buffer.toString())
            buffer.setLength(0)
            if (text.isNotEmpty()) {
                blocks += when (kind) {
                    Kind.HEADING -> BookBlock.Heading(headingLevel.coerceIn(1, 6), text)
                    Kind.LIST_ITEM -> BookBlock.ListItem(text)
                    Kind.PARAGRAPH -> BookBlock.Paragraph(text)
                }
            }
            kind = Kind.PARAGRAPH
            headingLevel = 0
        }

        var index = 0
        while (index < html.length) {
            val open = html.indexOf('<', index)
            if (open < 0) {
                if (skipDepth == 0) buffer.append(decodeHtmlEntities(html.substring(index)))
                break
            }
            if (open > index && skipDepth == 0) {
                buffer.append(decodeHtmlEntities(html.substring(index, open)))
            }
            // Comments and declarations carry no text.
            if (html.startsWith("<!--", open)) {
                val end = html.indexOf("-->", open + 4)
                index = if (end < 0) html.length else end + 3
                continue
            }
            val close = html.indexOf('>', open)
            if (close < 0) break
            val rawTag = html.substring(open + 1, close).trim()
            index = close + 1
            if (rawTag.isEmpty() || rawTag.startsWith("!") || rawTag.startsWith("?")) continue
            val closing = rawTag.startsWith("/")
            val selfClosing = rawTag.endsWith("/")
            val tagBody = rawTag.removePrefix("/").removeSuffix("/").trim()
            val name = tagBody.takeWhile { !it.isWhitespace() }.lowercase()

            if (name in SKIP_TAGS) {
                if (closing) {
                    if (skipDepth > 0) skipDepth--
                } else if (!selfClosing) {
                    skipDepth++
                }
                continue
            }
            if (skipDepth > 0) continue

            when (name) {
                "h1", "h2", "h3", "h4", "h5", "h6" -> {
                    flush()
                    if (!closing) {
                        kind = Kind.HEADING
                        headingLevel = name.substring(1).toIntOrNull() ?: 1
                    }
                }

                "p", "div", "section", "article", "blockquote", "pre" -> {
                    flush()
                    if (!closing) kind = Kind.PARAGRAPH
                }

                "li" -> {
                    flush()
                    if (!closing) kind = Kind.LIST_ITEM
                }

                "ul", "ol", "table", "tr" -> flush()

                "br" -> buffer.append(' ')

                "img", "image" -> {
                    val source = attribute(tagBody, "src") ?: attribute(tagBody, "xlink:href")
                    if (!source.isNullOrBlank()) {
                        flush()
                        blocks += BookBlock.ImageRef(decodeHtmlEntities(source.trim()))
                    }
                }

                else -> Unit // Inline tags (a/b/i/em/strong/span/code/…) contribute text only.
            }
            if (selfClosing && (name == "p" || name == "li")) flush()
        }
        flush()
        return blocks
    }

    private fun attribute(tagBody: String, attribute: String): String? {
        val pattern = Regex(
            "(?i)(?:^|\\s)" + Regex.escape(attribute) + "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"
        )
        val match = pattern.find(tagBody) ?: return null
        return match.groupValues.drop(1).firstOrNull { it.isNotEmpty() }
    }

    private enum class Kind { PARAGRAPH, HEADING, LIST_ITEM }

    private val SKIP_TAGS = setOf("script", "style", "head")
}
