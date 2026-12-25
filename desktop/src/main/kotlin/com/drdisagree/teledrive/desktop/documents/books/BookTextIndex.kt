package com.drdisagree.teledrive.desktop.documents.books

/** One find hit: [range] is inside the text of the block at [blockIndex] in chapter [chapterIndex]. */
data class BookHit(
    val chapterIndex: Int,
    val blockIndex: Int,
    val range: IntRange,
    val snippet: String
)

/**
 * Pure find index over a parsed book: per-chapter full text (blocks joined
 * with '\n') and per-block character offsets are precomputed once, then
 * [findAll] maps every match back to its chapter, block and in-block range.
 */
class BookTextIndex(chapters: List<BookChapter>) {

    private data class BlockSpan(val chapterIndex: Int, val blockIndex: Int, val start: Int, val text: String)

    private val chapterTexts: List<String>
    private val spans: List<BlockSpan>

    init {
        val texts = mutableListOf<String>()
        val allSpans = mutableListOf<BlockSpan>()
        chapters.forEachIndexed { chapterIndex, chapter ->
            val builder = StringBuilder()
            chapter.blocks.forEachIndexed { blockIndex, block ->
                val text = blockText(block)
                if (blockIndex > 0) builder.append('\n')
                allSpans += BlockSpan(chapterIndex, blockIndex, builder.length, text)
                builder.append(text)
            }
            texts += builder.toString()
        }
        chapterTexts = texts
        spans = allSpans
    }

    /** The precomputed full text of one chapter (blocks joined with '\n'). */
    fun chapterText(chapterIndex: Int): String = chapterTexts.getOrElse(chapterIndex) { "" }

    fun findAll(query: String, ignoreCase: Boolean = true): List<BookHit> {
        if (query.isEmpty()) return emptyList()
        val hits = mutableListOf<BookHit>()
        for (span in spans) {
            // Bengali-safe normalised matching (2.1.19).
            val ranges = com.drdisagree.teledrive.desktop
                .documents.normalizedFindRanges(
                    span.text, query,
                    caseSensitive = !ignoreCase
                )
            for (range in ranges) {
                hits += BookHit(
                    chapterIndex = span.chapterIndex,
                    blockIndex = span.blockIndex,
                    range = range,
                    snippet = snippet(
                        span.text, range.first, range.last + 1
                    )
                )
            }
        }
        return hits
    }

    private fun snippet(text: String, start: Int, end: Int): String {
        val from = (start - CONTEXT_CHARS).coerceAtLeast(0)
        val to = (end + CONTEXT_CHARS).coerceAtMost(text.length)
        val prefix = if (from > 0) "…" else ""
        val suffix = if (to < text.length) "…" else ""
        return prefix + text.substring(from, to) + suffix
    }

    companion object {
        private const val CONTEXT_CHARS = 40

        fun blockText(block: BookBlock): String = when (block) {
            is BookBlock.Heading -> block.text
            is BookBlock.Paragraph -> block.text
            is BookBlock.ListItem -> block.text
            is BookBlock.ImageRef -> ""
        }
    }
}
