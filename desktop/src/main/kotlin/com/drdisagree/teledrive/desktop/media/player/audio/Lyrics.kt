package com.drdisagree.teledrive.desktop.media.player.audio

/**
 * The lyrics model and parsers (Phase 5 workstream B, spec §7.2).
 *
 * One document shape for every source: lines carry an optional singer
 * (duets/background vocals), an optional translation and romanisation
 * line, and optional per-word timings. Word timings are either real
 * (the source had them — [LyricsKind.WORD]) or estimated from the line
 * timings by [estimateWordTimings] — estimated words are marked, never
 * passed off as source timings.
 *
 * Parsers are pure and pinned by tests: LRC (simple + enhanced
 * `<mm:ss.xx>` word tags), TTML (Apple-style `<p>`/`<span>` with
 * `ttm:agent` singers), and plain text.
 */

enum class LyricsKind { WORD, LINE, PLAIN }

/** Display label keys for a lyrics document's kind; the UI maps them to resources. */
enum class LyricsKindKey { NOT_FOUND, INSTRUMENTAL, WORD_BY_WORD, SYNCED, PLAIN_TEXT }

data class LyricWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val estimated: Boolean = false,
    val background: Boolean = false
)

data class LyricLine(
    val startMs: Long,
    val endMs: Long = -1L,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val singer: String? = null,
    val translation: String? = null,
    val romanisation: String? = null,
    val background: Boolean = false
) {
    /** The line's start with the document/nudge offset applied. */
    fun effectiveStartMs(offsetMs: Long): Long = if (startMs < 0) -1L else startMs + offsetMs
}

data class LyricsDocument(
    val sourceId: String,
    val kind: LyricsKind,
    val lines: List<LyricLine>,
    val instrumental: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    /**
     * Offset declared inside the file itself, already converted to
     * "add to every stamp" form: LRC's [offset:+500] means the
     * lyrics shift 500 ms earlier, so it is stored as -500.
     */
    val fileOffsetMs: Long = 0L,
    /** Track length declared by the source, when it declares one —
     *  matching is keyed on exact length (spec §7.2). */
    val declaredLengthMs: Long = 0L
) {
    val isSynced: Boolean get() = kind != LyricsKind.PLAIN

    /** Index of the line being sung at [positionMs] (after offsets), or
     *  -1 before the first line / for plain lyrics. */
    fun activeLineIndex(positionMs: Long, offsetMs: Long = 0L): Int {
        if (kind == LyricsKind.PLAIN || lines.isEmpty()) return -1
        var result = -1
        for ((index, line) in lines.withIndex()) {
            if (line.effectiveStartMs(offsetMs) <= positionMs) result = index else break
        }
        return result
    }

    /** Index of the word being sung inside [line] at [positionMs]. */
    fun activeWordIndex(line: LyricLine, positionMs: Long, offsetMs: Long = 0L): Int {
        if (line.words.isEmpty()) return -1
        var result = -1
        for ((index, word) in line.words.withIndex()) {
            if (word.startMs + offsetMs <= positionMs) result = index else break
        }
        return result
    }
}

object LyricsParser {

    private val LRC_TAG = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val LRC_META = Regex("""\[([a-zA-Z#]+):\s*([^]]*)]""")
    private val WORD_TAG = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")

    fun parse(raw: String, sourceId: String): LyricsDocument {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("<") && trimmed.contains("<tt") -> parseTtml(trimmed, sourceId)
            else -> parseLrcOrPlain(trimmed, sourceId)
        }
    }

    private fun parseLrcOrPlain(raw: String, sourceId: String): LyricsDocument {
        var title = ""
        var artist = ""
        var album = ""
        var offsetMs = 0L
        var declaredLengthMs = 0L
        var instrumental = false
        val timed = mutableListOf<LyricLine>()
        val plain = mutableListOf<LyricLine>()

        for (lineRaw in raw.lineSequence()) {
            val line = lineRaw.trim()
            if (line.isEmpty()) continue
            // Metadata tags (only when the line is not a timed lyric line).
            if (!LRC_TAG.containsMatchIn(line)) {
                val meta = LRC_META.matchEntire(line)
                if (meta != null) {
                    val value = meta.groupValues[2].trim()
                    when (meta.groupValues[1].lowercase()) {
                        "ti" -> title = value
                        "ar" -> artist = value
                        "al" -> album = value
                        "offset" -> offsetMs = -(value.toLongOrNull() ?: 0L)
                        "length" -> declaredLengthMs = parseClock(value) ?: 0L
                    }
                    continue
                }
                plain += LyricLine(startMs = -1L, text = line)
                continue
            }
            val stamps = LRC_TAG.findAll(line).map { stampMs(it) }.toList()
            val textPart = line.replace(LRC_TAG, "").trim()
            if (textPart.equals("[instrumental]", ignoreCase = true) ||
                textPart.equals("instrumental", ignoreCase = true)
            ) {
                instrumental = true
                continue
            }
            val words = parseEnhancedWords(textPart)
            val cleanText = textPart.replace(WORD_TAG, "").trim()
            for (stamp in stamps) {
                timed += LyricLine(
                    startMs = stamp,
                    text = cleanText,
                    words = words.map { it.copy(startMs = it.startMs, endMs = it.endMs) }
                )
            }
        }

        if (timed.isEmpty()) {
            return LyricsDocument(
                sourceId = sourceId,
                kind = LyricsKind.PLAIN,
                lines = plain,
                instrumental = instrumental && plain.isEmpty(),
                title = title, artist = artist, album = album,
                fileOffsetMs = offsetMs,
                declaredLengthMs = declaredLengthMs
            )
        }
        val sorted = timed.sortedBy { it.startMs }
        val withEnds = sorted.mapIndexed { index, line ->
            val end = sorted.getOrNull(index + 1)?.startMs ?: -1L
            line.copy(
                endMs = end,
                words = if (line.words.isEmpty()) line.words
                else line.words.mapIndexed { wi, word ->
                    word.copy(endMs = if (word.endMs > 0) word.endMs
                    else line.words.getOrNull(wi + 1)?.startMs ?: end)
                }
            )
        }
        val kind = if (withEnds.any { it.words.isNotEmpty() }) LyricsKind.WORD else LyricsKind.LINE
        return LyricsDocument(
            sourceId = sourceId,
            kind = kind,
            lines = withEnds,
            instrumental = instrumental,
            title = title, artist = artist, album = album,
            fileOffsetMs = offsetMs,
            declaredLengthMs = declaredLengthMs
        )
    }

    /** Enhanced-LRC word tags: `<mm:ss.xx>word <mm:ss.xx>word`. */
    private fun parseEnhancedWords(textPart: String): List<LyricWord> {
        val matches = WORD_TAG.findAll(textPart).toList()
        if (matches.isEmpty()) return emptyList()
        return matches.mapIndexed { index, match ->
            val wordText = textPart.substring(
                match.range.last + 1,
                matches.getOrNull(index + 1)?.range?.first ?: textPart.length
            ).trim()
            LyricWord(text = wordText, startMs = stampMs(match), endMs = -1L)
        }.filter { it.text.isNotEmpty() }
    }

    private fun stampMs(match: MatchResult): Long {
        val minutes = match.groupValues[1].toLong()
        val seconds = match.groupValues[2].toLong()
        val frac = match.groupValues.getOrNull(3).orEmpty()
        val fracMs = when (frac.length) {
            0 -> 0L
            1 -> frac.toLong() * 100
            2 -> frac.toLong() * 10
            else -> frac.take(3).toLong()
        }
        return (minutes * 60 + seconds) * 1000 + fracMs
    }

    // -- TTML (Apple Music form): <p begin end ttm:agent> with <span>
    //    word timings; translation/romanisation spans are recognised by
    //    their ttm:role / xml:lang markers where present. --

    private val TTML_P = Regex(
        """<p([^>]*)>(.*?)</p>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    private val TTML_SPAN = Regex(
        """<span([^>]*)>(.*?)</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    private val ATTR = Regex("""([\w:.-]+)\s*=\s*"([^"]*)"""")

    private fun parseTtml(raw: String, sourceId: String): LyricsDocument {
        val lines = mutableListOf<LyricLine>()
        for (p in TTML_P.findAll(raw)) {
            val attrs = attrs(p.groupValues[1])
            val begin = parseClock(attrs["begin"]) ?: continue
            val end = parseClock(attrs["end"]) ?: -1L
            val singer = attrs["ttm:agent"]
            val inner = p.groupValues[2]
            val words = mutableListOf<LyricWord>()
            val textBuilder = StringBuilder()
            var translation: String? = null
            var romanisation: String? = null
            val spans = TTML_SPAN.findAll(inner).toList()
            if (spans.isEmpty()) {
                textBuilder.append(stripTags(inner))
            } else {
                for (span in spans) {
                    val spanAttrs = attrs(span.groupValues[1])
                    val spanText = unescape(stripTags(span.groupValues[2])).trim()
                    when {
                        spanAttrs["ttm:role"] == "x-translation" -> translation = spanText
                        spanAttrs["ttm:role"] == "x-roman" -> romanisation = spanText
                        spanAttrs.containsKey("begin") -> {
                            val wordStart = parseClock(spanAttrs["begin"]) ?: begin
                            val wordEnd = parseClock(spanAttrs["end"]) ?: -1L
                            if (spanText.isNotEmpty()) {
                                words += LyricWord(
                                    text = spanText,
                                    startMs = wordStart,
                                    endMs = wordEnd,
                                    background = spanAttrs["ttm:role"] == "x-bg"
                                )
                                if (textBuilder.isNotEmpty()) textBuilder.append(' ')
                                textBuilder.append(spanText)
                            }
                        }
                        else -> {
                            if (spanText.isNotEmpty()) {
                                if (textBuilder.isNotEmpty()) textBuilder.append(' ')
                                textBuilder.append(spanText)
                            }
                        }
                    }
                }
            }
            val text = unescape(textBuilder.toString()).trim()
            if (text.isEmpty() && words.isEmpty()) continue
            lines += LyricLine(
                startMs = begin,
                endMs = end,
                text = if (text.isNotEmpty()) text else words.joinToString(" ") { it.text },
                words = words,
                singer = singer,
                translation = translation,
                romanisation = romanisation,
                background = singer?.contains("bg", ignoreCase = true) == true
            )
        }
        val sorted = lines.sortedBy { it.startMs }
        val kind = when {
            sorted.any { it.words.isNotEmpty() } -> LyricsKind.WORD
            sorted.isNotEmpty() -> LyricsKind.LINE
            else -> LyricsKind.PLAIN
        }
        return LyricsDocument(sourceId = sourceId, kind = kind, lines = sorted)
    }

    private fun attrs(block: String): Map<String, String> =
        ATTR.findAll(block).associate { it.groupValues[1] to it.groupValues[2] }

    /** TTML clock: `hh:mm:ss.mmm`, `mm:ss.mmm`, or offset time `12.34s`. */
    internal fun parseClock(value: String?): Long? {
        val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (text.endsWith("s") && !text.contains(":")) {
            return (text.dropLast(1).toDoubleOrNull()?.times(1000))?.toLong()
        }
        val parts = text.split(":")
        if (parts.size !in 2..3) return null
        val secondsPart = parts.last().toDoubleOrNull() ?: return null
        val minutes = parts[parts.size - 2].toLongOrNull() ?: return null
        val hours = if (parts.size == 3) parts[0].toLongOrNull() ?: return null else 0L
        return ((hours * 60 + minutes) * 60 * 1000) + (secondsPart * 1000).toLong()
    }

    private fun stripTags(text: String): String = text.replace(Regex("<[^>]+>"), "")

    private fun unescape(text: String): String = text
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")

    /** Serialises back to enhanced LRC — the editor's save format
     *  (spec §7.2: save as word-by-word LRC). */
    fun toLrc(document: LyricsDocument): String {
        val out = StringBuilder()
        if (document.title.isNotEmpty()) out.appendLine("[ti:${document.title}]")
        if (document.artist.isNotEmpty()) out.appendLine("[ar:${document.artist}]")
        if (document.album.isNotEmpty()) out.appendLine("[al:${document.album}]")
        if (document.declaredLengthMs > 0) {
            out.appendLine("[length:${formatStamp(document.declaredLengthMs)}]")
        }
        if (document.fileOffsetMs != 0L) {
            // Back to LRC form: positive shifts earlier.
            out.appendLine("[offset:${-document.fileOffsetMs}]")
        }
        if (document.instrumental) out.appendLine("[instrumental]")
        for (line in document.lines) {
            if (line.startMs < 0) {
                out.appendLine(line.text)
                continue
            }
            val stamp = formatStamp(line.startMs)
            if (line.words.isNotEmpty()) {
                val words = line.words.joinToString(" ") { word ->
                    "<${formatStamp(word.startMs)}>${word.text}"
                }
                out.appendLine("[$stamp]$words")
            } else {
                val singerPrefix = line.singer?.let { "[$it] " }.orEmpty()
                out.appendLine("[$stamp]$singerPrefix${line.text}")
            }
        }
        return out.toString()
    }

    fun formatStamp(ms: Long): String {
        val totalSeconds = ms / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        val centis = (ms % 1000) / 10
        return "%02d:%02d.%02d".format(minutes, seconds, centis)
    }
}

/**
 * Estimated word timings for line-timed lyrics (spec §7.2): the line's
 * duration is shared across its words in proportion to word length.
 * The words are marked [LyricWord.estimated] — the UI can show them
 * with the plain line highlight instead of the word glow.
 */
fun estimateWordTimings(document: LyricsDocument, trackDurationMs: Long = 0L): LyricsDocument {
    if (document.kind != LyricsKind.LINE) return document
    val lines = document.lines.mapIndexed { index, line ->
        val end = when {
            line.endMs > line.startMs -> line.endMs
            index + 1 < document.lines.size -> document.lines[index + 1].startMs
            trackDurationMs > line.startMs -> trackDurationMs
            else -> line.startMs + DEFAULT_LINE_MS
        }
        val parts = line.text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return@mapIndexed line
        // A line followed by a long instrumental gap is not sung
        // across the whole gap: cap the sung span so the word
        // sweep finishes with the singing instead of crawling.
        val sungMs = minOf(
            end - line.startMs,
            maxOf(MIN_SUNG_MS, line.text.length * MS_PER_CHAR)
        )
        val totalWeight = parts.sumOf { it.length + 1 }.toDouble()
        var cursor = line.startMs.toDouble()
        val words = parts.map { part ->
            val share = sungMs * ((part.length + 1) / totalWeight)
            val word = LyricWord(
                text = part,
                startMs = cursor.toLong(),
                endMs = (cursor + share).toLong(),
                estimated = true,
                background = line.background
            )
            cursor += share
            word
        }
        line.copy(words = words)
    }
    return document.copy(kind = LyricsKind.WORD, lines = lines)
}

private const val DEFAULT_LINE_MS = 4_000L
private const val MIN_SUNG_MS = 4_000L
private const val MS_PER_CHAR = 180L

/**
 * The source-selection rule (spec §7.2): sources are asked in the
 * user's order; a synced result from any source beats plain text from
 * a higher-ranked one. With [preferWord], word-by-word beats
 * line-synced the same way.
 */
object LyricsSelector {

    fun choose(
        resultsInOrder: List<LyricsDocument?>,
        preferWord: Boolean,
        meta: TrackMetadata? = null
    ): LyricsDocument? {
        val found = resultsInOrder.filterNotNull()
            .filter { it.lines.isNotEmpty() || it.instrumental }
        if (found.isEmpty()) return null
        // Rank, do not just take the first synced: a word-timed
        // document for the wrong cut drifts against the singing,
        // while a line-timed document for the exact cut is in
        // sync.
        //
        // 2.1.16 (Android vc263 parity): duration-gap bucket
        // first (known gap ascending in ~2 s buckets, unknown
        // last), then kind, then source order. The old summed
        // score let an unknown-duration word-timed document
        // (2+0) beat a known-gap line document (4+1) and even an
        // exact-duration plain one (0+4); unknown duration is
        // unproven and now ranks below every known gap. With no
        // track duration known, every bucket is unknown and kind
        // decides exactly as before.
        fun kindScore(document: LyricsDocument): Int = when {
            document.instrumental -> 0
            document.kind == LyricsKind.WORD -> if (preferWord) 0 else 1
            document.kind == LyricsKind.LINE -> 1
            else -> 4
        }
        fun gapBucket(document: LyricsDocument): Int =
            if (meta == null) {
                Int.MAX_VALUE
            } else {
                LyricsMatch.gapBucket(meta.durationMs, document.declaredLengthMs)
            }
        // 2.1.25 synced-first (always-plain root cause): the
        // old gap-first ranking let an exact-duration PLAIN
        // document beat every synced cut whose declared
        // length was unknown (Unison/LyricsPlus shape) or a
        // few seconds off — plain won by construction. A
        // validated synced cut (5 s display gate already
        // applied) now always outranks plain; duration gap
        // only ranks synced cuts against each other, so the
        // exact cut still beats a word-timed wrong cut.
        fun syncedTier(document: LyricsDocument): Int =
            if (document.instrumental || document.isSynced) 0 else 1
        return found.withIndex()
            .minWithOrNull(
                compareBy(
                    { syncedTier(it.value) },
                    { gapBucket(it.value) },
                    { kindScore(it.value) },
                    { it.index }
                )
            )?.value
    }

    /** Rank for display in the per-song source picker, as a localisation key. */
    fun kindKey(document: LyricsDocument?): LyricsKindKey = when {
        document == null -> LyricsKindKey.NOT_FOUND
        document.instrumental -> LyricsKindKey.INSTRUMENTAL
        document.kind == LyricsKind.WORD -> LyricsKindKey.WORD_BY_WORD
        document.kind == LyricsKind.LINE -> LyricsKindKey.SYNCED
        else -> LyricsKindKey.PLAIN_TEXT
    }
}
