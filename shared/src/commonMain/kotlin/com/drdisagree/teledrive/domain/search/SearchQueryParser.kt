package com.drdisagree.teledrive.domain.search

import com.drdisagree.teledrive.domain.model.FileCategory

/** One recognised filter token in a search query, as shown in the token row. */
data class SearchToken(
    /** The raw piece of the query string this token came from (used to remove it). */
    val raw: String,
    /** Short human label for the chip, e.g. "type: video" or "size: > 10 MB". */
    val label: String
)

/**
 * A search query with its filter syntax (spec §3.2) parsed out:
 * the free [text] plus one slot per recognised filter. Anything the
 * parser does not recognise stays in [text] — a malformed token never
 * silently swallows the user's words.
 */
data class ParsedSearchQuery(
    val text: String = "",
    val category: FileCategory? = null,
    val extension: String? = null,
    val minSizeBytes: Long? = null,
    val maxSizeBytes: Long? = null,
    val modifiedAfter: Long? = null,
    val modifiedBefore: Long? = null,
    /** `file:` — an extra name constraint applied to file results. */
    val fileName: String? = null,
    /** `folder:` — a name constraint applied to folder results. */
    val folderName: String? = null,
    /** `content:` terms — a file matches when every term appears in its text. */
    val contentTerms: List<String> = emptyList(),
    val tokens: List<SearchToken> = emptyList()
) {
    val hasFilters: Boolean get() = tokens.isNotEmpty()
    val isBlank: Boolean get() = text.isBlank() && !hasFilters
}

/**
 * The §3.2 filter syntax:
 *
 * - `type:` — image / video / audio / document (doc) / archive / other
 * - `ext:` — a file extension, dot optional (`ext:pdf`)
 * - `size:` — `size:>10MB`, `size:<2GB`, `size:500KB`; a bare value means
 *   "at least"; a number without a unit means megabytes
 * - `dm:` — modified date: `dm:2026`, `dm:2026-03`, `dm:2026-03-14` (that
 *   year / month / day), with `>` / `<` for after / before the period
 * - `file:` / `folder:` — name constraints for the file / folder results
 * - `content:` — a term the file's text must contain (repeatable)
 *
 * Values may be double-quoted to contain spaces: `file:"quarterly report"`.
 */
object SearchQueryParser {

    fun parse(raw: String): ParsedSearchQuery {
        var text = StringBuilder()
        var category: FileCategory? = null
        var extension: String? = null
        var minSize: Long? = null
        var maxSize: Long? = null
        var modifiedAfter: Long? = null
        var modifiedBefore: Long? = null
        var fileName: String? = null
        var folderName: String? = null
        val contentTerms = mutableListOf<String>()
        val tokens = mutableListOf<SearchToken>()

        for (piece in tokenise(raw)) {
            val colon = piece.indexOf(':')
            val key = if (colon > 0) piece.substring(0, colon).lowercase() else null
            val value = if (colon > 0) unquote(piece.substring(colon + 1)) else ""
            val applied = when (key) {
                "type" -> parseCategory(value)?.let {
                    category = it
                    tokens += SearchToken(piece, "type: ${value.lowercase()}")
                    true
                } ?: false

                "ext" -> if (value.isNotBlank()) {
                    extension = value.removePrefix(".").lowercase()
                    tokens += SearchToken(piece, "ext: $extension")
                    true
                } else false

                "size" -> parseSize(value)?.let { (min, max) ->
                    if (min != null) minSize = min
                    if (max != null) maxSize = max
                    tokens += SearchToken(piece, "size: $value")
                    true
                } ?: false

                "dm" -> parseDateModifier(value)?.let { (after, before) ->
                    if (after != null) modifiedAfter = after
                    if (before != null) modifiedBefore = before
                    tokens += SearchToken(piece, "dm: $value")
                    true
                } ?: false

                "file" -> if (value.isNotBlank()) {
                    fileName = value
                    tokens += SearchToken(piece, "file: $value")
                    true
                } else false

                "folder" -> if (value.isNotBlank()) {
                    folderName = value
                    tokens += SearchToken(piece, "folder: $value")
                    true
                } else false

                "content" -> if (value.isNotBlank()) {
                    contentTerms += value
                    tokens += SearchToken(piece, "content: $value")
                    true
                } else false

                else -> false
            }
            if (!applied) {
                if (text.isNotEmpty()) text.append(' ')
                text.append(unquote(piece))
            }
        }

        return ParsedSearchQuery(
            text = text.toString().trim(),
            category = category,
            extension = extension,
            minSizeBytes = minSize,
            maxSizeBytes = maxSize,
            modifiedAfter = modifiedAfter,
            modifiedBefore = modifiedBefore,
            fileName = fileName,
            folderName = folderName,
            contentTerms = contentTerms,
            tokens = tokens
        )
    }

    /** Splits on whitespace, keeping a double-quoted span inside one piece. */
    private fun tokenise(raw: String): List<String> {
        val pieces = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        for (ch in raw) {
            when {
                ch == '"' -> {
                    quoted = !quoted
                    current.append(ch)
                }

                ch.isWhitespace() && !quoted -> {
                    if (current.isNotEmpty()) {
                        pieces += current.toString()
                        current.clear()
                    }
                }

                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) pieces += current.toString()
        return pieces
    }

    private fun unquote(value: String): String =
        value.trim().removeSurrounding("\"")

    private fun parseCategory(value: String): FileCategory? = when (value.lowercase()) {
        "image", "images", "photo", "photos", "picture", "pictures" -> FileCategory.IMAGE
        "video", "videos", "movie", "movies" -> FileCategory.VIDEO
        "audio", "music", "song", "songs" -> FileCategory.AUDIO
        "document", "documents", "doc", "docs" -> FileCategory.DOCUMENT
        "archive", "archives", "zip" -> FileCategory.ARCHIVE
        "other" -> FileCategory.OTHER
        else -> null
    }

    /** Returns (minBytes, maxBytes); either side may be null. */
    private fun parseSize(value: String): Pair<Long?, Long?>? {
        var rest = value.trim()
        if (rest.isEmpty()) return null
        var comparator = ""
        for (prefix in listOf(">=", "<=", ">", "<")) {
            if (rest.startsWith(prefix)) {
                comparator = prefix
                rest = rest.removePrefix(prefix).trim()
                break
            }
        }
        val numberPart = rest.takeWhile { it.isDigit() || it == '.' }
        val amount = numberPart.toDoubleOrNull() ?: return null
        val unit = rest.substring(numberPart.length).trim().uppercase()
        val multiplier = when (unit) {
            "", "MB" -> 1024L * 1024
            "B" -> 1L
            "KB" -> 1024L
            "GB" -> 1024L * 1024 * 1024
            "TB" -> 1024L * 1024 * 1024 * 1024
            else -> return null
        }
        val bytes = (amount * multiplier).toLong()
        return when (comparator) {
            "<" -> null to bytes
            "<=" -> null to bytes
            else -> bytes to null // ">" and bare both mean "at least"
        }
    }

    /**
     * Returns (modifiedAfter, modifiedBefore) in epoch millis for a
     * `dm:` value: a bare period bounds the search to that period;
     * `>` starts at the period's end, `<` ends at the period's start.
     */
    private fun parseDateModifier(value: String): Pair<Long?, Long?>? {
        var rest = value.trim()
        var comparator = ""
        for (prefix in listOf(">=", "<=", ">", "<")) {
            if (rest.startsWith(prefix)) {
                comparator = prefix
                rest = rest.removePrefix(prefix).trim()
                break
            }
        }
        val parts = rest.split('-')
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return null
        if (year !in 1970..9999) return null
        val month = if (parts.size > 1) parts[1].toIntOrNull() ?: return null else null
        val day = if (parts.size > 2) parts[2].toIntOrNull() ?: return null else null
        if (month != null && month !in 1..12) return null
        if (day != null && day !in 1..31) return null

        val startDays = daysFromCivil(year, month ?: 1, day ?: 1)
        val endDays = when {
            day != null -> startDays + 1
            month != null -> daysFromCivil(
                if (month == 12) year + 1 else year,
                if (month == 12) 1 else month + 1,
                1
            )

            else -> daysFromCivil(year + 1, 1, 1)
        }
        val startMs = startDays * MILLIS_PER_DAY
        val endMs = endDays * MILLIS_PER_DAY
        return when (comparator) {
            ">" -> endMs to null
            ">=" -> startMs to null
            "<" -> null to startMs
            "<=" -> null to endMs
            else -> startMs to endMs
        }
    }

    /** Howard Hinnant's days-from-civil: days since 1970-01-01, no calendar library needed. */
    private fun daysFromCivil(y: Int, m: Int, d: Int): Long {
        val yy = if (m <= 2) y - 1 else y
        val era = Math.floorDiv(yy, 400)
        val yoe = yy - era * 400 // [0, 399]
        val mp = (m + 9) % 12 // [0, 11]
        val doy = (153 * mp + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468L
    }

    private const val MILLIS_PER_DAY = 86_400_000L
}
