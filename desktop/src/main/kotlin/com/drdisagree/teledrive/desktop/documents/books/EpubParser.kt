package com.drdisagree.teledrive.desktop.documents.books

import java.io.File
import java.util.zip.ZipFile

/**
 * A tolerant EPUB reader over [ZipFile]: container.xml names the OPF, the
 * OPF is read with string/regex extraction (no DOM), the spine gives the
 * chapter order, NCX labels name the chapters when present, and each spine
 * XHTML document becomes [BookBlock]s through [HtmlTextParser]. Any failure
 * returns null — this parser never throws.
 */
object EpubParser {

    fun parse(file: File): ParsedBook? = runCatching {
        ZipFile(file).use { zip ->
            val entries = zip.entries().asSequence().map { it.name }.toSet()

            fun readEntry(name: String): String? {
                val entry = zip.getEntry(name) ?: return null
                return zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
            }

            val container = readEntry("META-INF/container.xml")
            val opfPath = container
                ?.let { Regex("""full-path\s*=\s*"([^"]+)"""").find(it)?.groupValues?.get(1) }
                ?: entries.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
                ?: return null
            val opf = readEntry(opfPath) ?: return null
            val opfDir = opfPath.substringBeforeLast('/', "")

            val title = elementText(opf, "dc:title")
            val author = elementText(opf, "dc:creator")

            // Manifest: id -> (href, media-type).
            val manifest = mutableMapOf<String, Pair<String, String>>()
            Regex("""<item\b[^>]*>""").findAll(opf).forEach { match ->
                val tag = match.value
                val id = attribute(tag, "id") ?: return@forEach
                val href = attribute(tag, "href") ?: return@forEach
                manifest[id] = href to (attribute(tag, "media-type") ?: "")
            }

            // Spine: ordered idrefs.
            val spineIds = Regex("""<itemref\b[^>]*>""").findAll(opf).mapNotNull { match ->
                attribute(match.value, "idref")
            }.toList()
            if (spineIds.isEmpty()) return null

            // NCX chapter labels, keyed by the chapter file name (no fragment).
            val ncxLabels = mutableMapOf<String, String>()
            val ncxHref = manifest.values.firstOrNull { (_, media) ->
                media == "application/x-dtbncx+xml"
            }?.first
            val ncxPath = when {
                ncxHref != null -> resolvePath(opfDir, ncxHref)
                entries.any { it.endsWith("toc.ncx", ignoreCase = true) } ->
                    entries.first { it.endsWith("toc.ncx", ignoreCase = true) }

                else -> null
            }
            if (ncxPath != null) {
                readEntry(ncxPath)?.let { ncx ->
                    val pattern = Regex(
                        """<navPoint\b[^>]*>.*?<text>(.*?)</text>.*?<content\b[^>]*\bsrc\s*=\s*"([^"]+)"""",
                        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
                    )
                    pattern.findAll(ncx).forEach { match ->
                        val label = stripTags(match.groupValues[1])
                        val srcFile = match.groupValues[2].substringBefore('#')
                        val resolved = resolvePath(opfDir, srcFile).substringAfterLast('/')
                        if (label.isNotEmpty()) ncxLabels[resolved] = label
                    }
                }
            }

            val chapters = mutableListOf<BookChapter>()
            for (idref in spineIds) {
                val (href, mediaType) = manifest[idref] ?: continue
                val isHtml = mediaType.contains("xhtml") || mediaType.contains("html") ||
                        href.endsWith(".xhtml", true) || href.endsWith(".html", true) ||
                        href.endsWith(".htm", true)
                if (!isHtml) continue
                val entryPath = resolvePath(opfDir, href)
                val xhtml = readEntry(entryPath) ?: continue
                val chapterDir = entryPath.substringBeforeLast('/', "")
                val blocks = HtmlTextParser.parse(xhtml).map { block ->
                    if (block is BookBlock.ImageRef) {
                        BookBlock.ImageRef(resolvePath(chapterDir, block.source.substringBefore('#')))
                    } else {
                        block
                    }
                }
                if (blocks.isEmpty()) continue
                val chapterTitle = ncxLabels[entryPath.substringAfterLast('/')]
                    ?: blocks.filterIsInstance<BookBlock.Heading>().firstOrNull()?.text
                    ?: "Chapter ${chapters.size + 1}"
                chapters += BookChapter(chapterTitle, blocks)
            }
            if (chapters.isEmpty()) return null
            ParsedBook(title = title, author = author, chapters = chapters)
        }
    }.getOrNull()

    private fun elementText(xml: String, element: String): String? {
        val match = Regex(
            """<$element[^>]*>(.*?)</$element>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        ).find(xml) ?: return null
        return stripTags(match.groupValues[1]).ifEmpty { null }
    }

    private fun stripTags(fragment: String): String =
        collapseWhitespace(decodeHtmlEntities(fragment.replace(Regex("<[^>]+>"), " ")))

    private fun attribute(tag: String, name: String): String? {
        val match = Regex("""\b$name\s*=\s*"([^"]*)"""").find(tag)
            ?: Regex("""\b$name\s*=\s*'([^']*)'""").find(tag)
            ?: return null
        return decodeHtmlEntities(match.groupValues[1])
    }

    /** Resolves [href] against [baseDir] inside the archive, normalising . and .. segments. */
    internal fun resolvePath(baseDir: String, href: String): String {
        val decoded = percentDecode(href)
        val combined = if (decoded.startsWith("/")) {
            decoded.removePrefix("/")
        } else if (baseDir.isEmpty()) {
            decoded
        } else {
            "$baseDir/$decoded"
        }
        val parts = mutableListOf<String>()
        for (segment in combined.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts += segment
            }
        }
        return parts.joinToString("/")
    }

    private fun percentDecode(value: String): String {
        if (!value.contains('%')) return value
        val out = StringBuilder()
        var index = 0
        while (index < value.length) {
            val c = value[index]
            if (c == '%' && index + 2 < value.length + 0 && index + 2 <= value.lastIndex) {
                val hex = value.substring(index + 1, index + 3)
                val code = hex.toIntOrNull(16)
                if (code != null) {
                    out.append(code.toChar())
                    index += 3
                    continue
                }
            }
            out.append(c)
            index++
        }
        return out.toString()
    }
}
