package com.drdisagree.teledrive.desktop.media.player.audio

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.max

/**
 * Match validation for lyrics (field-test problems #3/#18).
 *
 * The old behaviour took the first search hit from a source and cached
 * it forever — that is how Halsey's "Gasoline" ended up showing
 * Chinese credit lines. A result is now accepted only when the
 * evidence agrees with the playing song:
 *
 *  - the declared title must actually resemble the song's title,
 *  - the declared artist must resemble the song's artist when both
 *    are known,
 *  - the declared duration must be close to the track's length when
 *    both are known (wrong cut = seconds of drift),
 *  - the body must look like lyrics, not a credit roll: a document
 *    whose lines are mostly 作词/作曲/编曲-style credits, or whose
 *    script plainly contradicts a Latin-script title+artist while
 *    the artist also disagrees, is a wrong match.
 *
 * Validation is pure and pinned by tests, including the Halsey
 * fixture. A rejected document is never cached; a cached document
 * that fails validation is evicted and re-matched (see
 * [LyricsService.resolve]).
 */
object LyricsMatch {

    data class Verdict(val accepted: Boolean, val reason: String = "")

    private val ACCEPT = Verdict(true)

    fun validate(
        meta: TrackMetadata,
        document: LyricsDocument,
        strictDuration: Boolean = true
    ): Verdict {
        if (document.lines.isEmpty() && !document.instrumental) {
            return Verdict(false, "empty")
        }
        // Credits-only bodies are the Halsey failure shape, whatever
        // the declared title says.
        if (isCreditRoll(document)) return Verdict(false, "credits-only")
        // Recording-stamp titles ("LIFE 2025-02-13 02.52.54") are
        // voice recordings, not songs: containment similarity
        // ("Life" inside the stamp) accepted Tobu's "Life" and
        // cached it as the recording's lyrics (2026-12-24).
        // Only an exact normalized title may match a stamp;
        // anything else is junk, and a cached junk document
        // fails here and is evicted by the resolver. The
        // player's "Wrong song? Search by title" path stays
        // available for a manual search.
        if (isRecordingStampTitle(meta.title) &&
            normalize(document.title) != normalize(meta.title)
        ) {
            return Verdict(false, "recording stamp title")
        }
        if (document.title.isNotBlank() && meta.title.isNotBlank()) {
            if (similarity(meta.title, document.title) < TITLE_FLOOR) {
                return Verdict(false, "title mismatch")
            }
        }
        val artistKnown = meta.artist.isNotBlank() && document.artist.isNotBlank()
        if (artistKnown && similarity(meta.artist, document.artist) < ARTIST_FLOOR) {
            return Verdict(false, "artist mismatch")
        }
        // Synced lyrics are a timing claim about THIS recording
        // (Q1): strict acceptance needs title, artist AND
        // duration all present and agreeing — an unknown artist
        // or duration is not agreement. The loose path
        // (strictDuration = false, show-but-never-cache) keeps
        // identity-less sources working without letting them
        // become the cached truth.
        if (strictDuration && document.isSynced) {
            if (meta.title.isBlank() || document.title.isBlank()) {
                return Verdict(false, "synced without title")
            }
            if (!artistKnown) {
                return Verdict(false, "synced without artist")
            }
            if (meta.durationMs <= 0 || document.declaredLengthMs <= 0) {
                return Verdict(false, "synced without duration")
            }
            if (abs(meta.durationMs - document.declaredLengthMs) >
                SYNCED_DURATION_TOLERANCE_MS
            ) {
                return Verdict(false, "synced duration mismatch")
            }
        }
        // 2.1.19 automatic gate: synced timestamps more than 5 s
        // from this file's length are a different cut and are
        // never shown automatically, loose path included — plain
        // text or nothing, never drifting synced lines. A manual
        // pick in the source picker remains the user's own call.
        if (document.isSynced && meta.durationMs > 0 &&
            document.declaredLengthMs > 0 &&
            abs(meta.durationMs - document.declaredLengthMs) >
            SYNCED_SHOW_TOLERANCE_MS
        ) {
            return Verdict(false, "synced gap over 5s")
        }
        // Variant cuts (nightcore/sped/slowed/live/remix...) are
        // identity: a variant mismatch needs a near-exact length
        // (<=2 s) before its timestamps may dress this file.
        if (document.isSynced && variantMismatch(meta.title, document.title) &&
            (meta.durationMs <= 0 || document.declaredLengthMs <= 0 ||
                abs(meta.durationMs - document.declaredLengthMs) > 2_000L)
        ) {
            return Verdict(false, "variant mismatch")
        }
        val durationOk = if (strictDuration) {
            durationAgrees(meta.durationMs, document.declaredLengthMs)
        } else {
            looseDurationAgrees(meta.durationMs, document.declaredLengthMs)
        }
        if (!durationOk) {
            return Verdict(false, "duration mismatch")
        }
        // Body timing bounds: a document with no declared length
        // (LyricsPlus shape) must still fit inside the track. Lines
        // singing on well past the end are a longer cut whose
        // timestamps drift against this file (All Falls Down).
        if (meta.durationMs > 0 && document.isSynced) {
            val lastStart = document.lines.maxOfOrNull { it.startMs } ?: -1L
            if (lastStart > meta.durationMs + BODY_OVERRUN_MS) {
                return Verdict(false, "lyrics run past track end")
            }
        }
        // Script contradiction with no artist evidence to save it:
        // a Latin title+artist whose "lyrics" are overwhelmingly CJK
        // and carry credit markers is the wrong song. A genuinely
        // CJK song has CJK in its own title/artist and passes.
        if (!artistKnown && scriptContradicts(meta, document)) {
            return Verdict(false, "script mismatch")
        }
        return ACCEPT
    }

    /**
     * Score for ranking search hits; -1 when the hit must be dropped.
     * [strictDuration] is the lyrics rule (near-exact length or it is
     * a different cut); cover art passes false — a cover from a cut a
     * few seconds off is still this song's cover, and rejecting it
     * leaves the placeholder (Dreamer). Ranking penalises duration
     * distance either way, so the exact cut wins when it exists.
     */
    fun hitScore(
        meta: TrackMetadata,
        hit: LyricsSearchHit,
        strictDuration: Boolean = true
    ): Double {
        // Recording stamps never auto-match a catalogue song
        // (see validate): "LIFE 2025-02-13 …" is not Tobu.
        if (isRecordingStampTitle(meta.title) &&
            normalize(hit.title) != normalize(meta.title)
        ) return -1.0
        if (hit.title.isNotBlank() && meta.title.isNotBlank() &&
            similarity(meta.title, hit.title) < TITLE_FLOOR
        ) return -1.0
        val artistScore = when {
            meta.artist.isBlank() || hit.artist.isBlank() -> 0.5
            else -> similarity(meta.artist, hit.artist)
        }
        if (meta.artist.isNotBlank() && hit.artist.isNotBlank() &&
            artistScore < ARTIST_FLOOR
        ) return -1.0
        // Variant cuts are identity (2.1.19): a variant-mismatched
        // hit further than 2 s from this file is another cut.
        if (variantMismatch(meta.title, hit.title) &&
            meta.durationMs > 0 && hit.durationMs > 0 &&
            abs(meta.durationMs - hit.durationMs) > 2_000L
        ) return -1.0
        val durationOk = if (strictDuration) {
            durationAgrees(meta.durationMs, hit.durationMs)
        } else {
            looseDurationAgrees(meta.durationMs, hit.durationMs)
        }
        if (!durationOk) return -1.0
        val titleScore = if (hit.title.isBlank() || meta.title.isBlank()) 0.5
        else similarity(meta.title, hit.title)
        // Duration distance in seconds, not as a fraction of the
        // track: 8 s off a 3:19 song is a different intro, and a
        // fraction-based score called that 96% similar.
        val durationScore = when {
            meta.durationMs <= 0 || hit.durationMs <= 0 -> 0.5
            else -> {
                val diffSec = abs(meta.durationMs - hit.durationMs) / 1000.0
                1.0 / (1.0 + diffSec / 2.0)
            }
        }
        return titleScore * 0.45 + artistScore * 0.25 + durationScore * 0.3
    }

    /**
     * Plausible hits only, best first. Duration is scored loose
     * here so a same-song cut survives to [LyricsClient]'s
     * fallback.
     *
     * 2.1.16 (lyrics sync regression, Android vc263 parity):
     * ranking is (identity tier, known duration-gap bucket with
     * unknown last, weighted score) — not the weighted score
     * alone, under which a clean unknown-duration hit (duration
     * scored a neutral 0.5) outranked every known-gap hit and
     * the fetch walk returned it before ever fetching the exact
     * cut. Quality/identity score only breaks near-equal gaps
     * (same ~2 s bucket), never a >2 s gap difference.
     */
    fun rankHits(meta: TrackMetadata, hits: List<LyricsSearchHit>): List<LyricsSearchHit> =
        hits.map { it to hitScore(meta, it, strictDuration = false) }
            .filter { it.second >= 0 }
            .sortedWith(
                // 2.1.19: duration outranks identity tier — an
                // exact-title wrong cut 9 s off loses to a strong
                // match on the exact cut (the drift Pranto heard).
                compareBy<Pair<LyricsSearchHit, Double>> {
                    gapBucket(meta.durationMs, it.first.durationMs)
                }.thenByDescending { identityTier(meta, it.first) }
                    .thenByDescending { it.second }
                    .thenBy {
                        gapMs(meta.durationMs, it.first.durationMs)
                            ?: Long.MAX_VALUE
                    }
            )
            .map { it.first }

    /** Coarse identity tier: 2 exact, 1 strong, 0 weak/blank. */
    internal fun identityTier(meta: TrackMetadata, hit: LyricsSearchHit): Int {
        val titleSimilarity = if (hit.title.isBlank() || meta.title.isBlank()) {
            0.5
        } else {
            similarity(meta.title, hit.title)
        }
        val artistSimilarity = if (hit.artist.isBlank() || meta.artist.isBlank()) {
            null
        } else {
            similarity(meta.artist, hit.artist)
        }
        return when {
            titleSimilarity >= 0.95 &&
                (artistSimilarity == null || artistSimilarity >= 0.95) -> 2
            titleSimilarity >= 0.65 &&
                (artistSimilarity == null || artistSimilarity >= 0.5) -> 1
            else -> 0
        }
    }

    /** Known duration gap, or null when either length is unknown. */
    internal fun gapMs(trackMs: Long, candidateMs: Long): Long? =
        if (trackMs <= 0 || candidateMs <= 0) {
            null
        } else {
            abs(trackMs - candidateMs)
        }

    /** ~2 s gap bucket; unknown duration ranks last. */
    internal fun gapBucket(trackMs: Long, candidateMs: Long): Int =
        gapMs(trackMs, candidateMs)?.let { (it / 2_000L).toInt() }
            ?: Int.MAX_VALUE

    /**
     * Near-exact length matching (Limusic keys on exact length):
     * catalogue lengths are integer seconds and files carry a
     * little encoder padding, so ~2.5 s of slack — not the old
     * max(15 s, 10%), which happily accepted a different cut
     * whose intro offset put every line out of sync.
     */
    fun durationAgrees(trackMs: Long, declaredMs: Long): Boolean {
        if (trackMs <= 0 || declaredMs <= 0) return true
        val diff = abs(trackMs - declaredMs)
        return diff <= max(DURATION_TOLERANCE_MS, trackMs / 100)
    }

    /** Cover-art length check: same song, possibly another cut. */
    fun looseDurationAgrees(trackMs: Long, declaredMs: Long): Boolean {
        if (trackMs <= 0 || declaredMs <= 0) return true
        return abs(trackMs - declaredMs) <= max(20_000L, trackMs / 8)
    }

    // -- Body shape ----------------------------------------------------

    private val CREDIT_MARKERS = listOf(
        "作词", "作曲", "编曲", "制作人", "制作", "混音", "录音", "监制",
        "出品", "发行", "词曲", "演唱", "和声", "吉他", "贝斯", "鼓",
        "lyrics by", "music by", "composed by", "produced by",
        "arranged by", "written by", "mixing", "mastering"
    )

    private fun isCreditLine(text: String): Boolean {
        val lower = text.lowercase()
        return CREDIT_MARKERS.any { lower.startsWith(it) || lower.contains("$it:") ||
            lower.contains("$it：") }
    }

    /** Most lines are credits (or there are only credits) — not lyrics. */
    fun isCreditRoll(document: LyricsDocument): Boolean {
        val lines = document.lines.map { it.text.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return false
        val credits = lines.count { isCreditLine(it) }
        return credits >= 3 && credits * 2 >= lines.size
    }

    private fun scriptContradicts(meta: TrackMetadata, document: LyricsDocument): Boolean {
        val metaText = meta.title + meta.artist
        if (metaText.any { it.isCjk() }) return false
        if (!metaText.any { it.isLetter() }) return false
        val body = document.lines.joinToString("") { it.text }
        val letters = body.filter { it.isLetter() }
        if (letters.length < 20) return false
        val cjk = letters.count { it.isCjk() }
        if (cjk.toDouble() / letters.length < 0.6) return false
        // Only condemn when credit markers are present too, so a
        // Latin-titled song genuinely sung in Chinese survives.
        return document.lines.any { isCreditLine(it.text) }
    }

    private fun Char.isCjk(): Boolean =
        this in '\u4E00'..'\u9FFF' || this in '\u3400'..'\u4DBF' ||
            this in '\u3040'..'\u30FF' || this in '\uAC00'..'\uD7AF'

    // -- Name similarity -----------------------------------------------

    private val QUALIFIERS = Regex(
        """(?i)[\(\[][^)\]]*(official|audio|video|lyrics?|remaster(ed)?|hd|hq|4k|mv|visualizer|explicit|clean|radio edit|single version|album version)[^)\]]*[\)\]]"""
    )
    private val FEATURING = Regex("""(?i)\s+(feat\.?|ft\.?|featuring)\b.*$""")

    /** Lowercase, accent-folded, qualifier-free, punctuation-free form. */
    fun normalize(value: String): String {
        var text = value.lowercase()
        text = QUALIFIERS.replace(text, " ")
        text = FEATURING.replace(text, " ")
        text = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        text = text.replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim()
        return text.replace(Regex("\\s+"), " ")
    }

    /**
     * 0..1 resemblance: exact/containment first, then token overlap,
     * then edit distance for short names ("Halsey" vs "Halsey " etc).
     */
    fun similarity(first: String, second: String): Double {
        val a = normalize(first)
        val b = normalize(second)
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        if (a.contains(b) || b.contains(a)) {
            // Containment counts, scaled by how much is extra — but a
            // short name inside a long one ("Gas" in "Gasoline") is weak.
            val shorter = minOf(a.length, b.length).toDouble()
            val longer = max(a.length, b.length).toDouble()
            if (shorter >= 4) return 0.7 + 0.3 * (shorter / longer)
        }
        val tokensA = a.split(' ').toSet()
        val tokensB = b.split(' ').toSet()
        val union = (tokensA union tokensB).size
        val jaccard = if (union == 0) 0.0
        else (tokensA intersect tokensB).size.toDouble() / union
        val edit = 1.0 - levenshtein(a, b).toDouble() / max(a.length, b.length)
        return max(jaccard, edit)
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(
                    previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost
                )
            }
            previous = current
        }
        return previous[b.length]
    }

    /** A title carrying a calendar date (and usually a clock
     *  time) is a recorder's stamp, not a song title. */
    internal fun isRecordingStampTitle(title: String): Boolean =
        RECORDING_STAMP.containsMatchIn(title)

    private val RECORDING_STAMP = Regex(
        """\b\d{4}[-_.]\d{1,2}[-_.]\d{1,2}\b|\b\d{1,2}[-_.]\d{1,2}[-_.]\d{4}\b"""
    )

    private val VARIANT_TOKENS = listOf(
        "nightcore", "sped up", "slowed", "reverb", "live", "remix",
        "acoustic", "instrumental version", "karaoke", "8d audio"
    )

    /**
     * True when exactly one side names a variant cut. Word-boundary
     * match on the normalized (space-separated) title, Android
     * parity: raw substring read "live" inside "Alive"/"Oliver",
     * so Alive vs Alive (Live) showed no mismatch and the variant
     * gate never applied.
     */
    internal fun variantMismatch(first: String, second: String): Boolean {
        val a = " " + normalize(first) + " "
        val b = " " + normalize(second) + " "
        return VARIANT_TOKENS.any { token ->
            (" $token " in a) != (" $token " in b)
        }
    }

    private const val TITLE_FLOOR = 0.5
    private const val ARTIST_FLOOR = 0.34
    private const val DURATION_TOLERANCE_MS = 2_500L
    /** Q1: synced match duration agreement, ±2 s (cacheable). */
    private const val SYNCED_DURATION_TOLERANCE_MS = 2_000L
    /** 2.1.19: automatic synced display gate, 5 s. */
    private const val SYNCED_SHOW_TOLERANCE_MS = 5_000L
    private const val BODY_OVERRUN_MS = 10_000L
}
