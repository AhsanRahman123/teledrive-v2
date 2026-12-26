package com.drdisagree.teledrive.desktop.media.player.audio

import com.drdisagree.teledrive.core.common.SafeLog
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * The lyrics source clients (spec §7.2). Every client speaks to a
 * documented public endpoint and returns the one [LyricsDocument]
 * shape; a source that answers nothing returns null — "not found" is
 * a normal answer, never an error state.
 *
 * Two of the spec's eight sources have no documented public API a
 * third-party app can call (Limusic Lyrics is filed by YouTube video
 * id, which Telegram files do not have; Lrc.Red publishes no API).
 * They are registered as [UnavailableLyricsClient] so the source
 * order, the settings and the picker all show them — marked
 * unavailable in this build, never silently dropped and never faked.
 * Lyrics.ovh is not here at all: Pranto dropped it by name.
 */

data class LyricsSearchHit(
    val sourceId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    /** Source-specific fetch reference (an id, or a composite key). */
    val ref: String = "",
    /** Lyrics carried by the search response itself, when it has them. */
    val payload: String? = null
)

interface LyricsClient {
    val sourceId: String
    val available: Boolean get() = true
    suspend fun fetch(meta: TrackMetadata): LyricsDocument?
    suspend fun search(query: String): List<LyricsSearchHit> = emptyList()
    suspend fun fetchHit(hit: LyricsSearchHit): LyricsDocument? =
        hit.payload?.let { LyricsParser.parse(it, sourceId) }

    /**
     * The search-source fetch path: hits are ranked by title, artist
     * and duration ([LyricsMatch.rankHits] drops implausible ones),
     * each candidate's lyrics are validated against the song, and
     * the first that truly matches wins. The hit's identity is
     * stamped onto the document so validation — and the cache —
     * remember whose lyrics these claim to be.
     */
    suspend fun fetchBestMatch(
        meta: TrackMetadata,
        hits: List<LyricsSearchHit>
    ): LyricsDocument? {
        // Exact cut first; a same-song cut a few seconds off is
        // remembered as a fallback and used only when no exact
        // cut exists anywhere in the hits — synced-ish lyrics
        // with a nudge beat no lyrics (Dreamer), but they never
        // outrank the right cut (All Falls Down).
        var looseFallback: LyricsDocument? = null
        for (hit in LyricsMatch.rankHits(meta, hits)) {
            currentCoroutineContext().ensureActive()
            val document = try {
                fetchHit(hit)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                null
            } ?: continue
            val stamped = document.copy(
                title = document.title.ifBlank { hit.title },
                artist = document.artist.ifBlank { hit.artist },
                album = document.album.ifBlank { hit.album },
                declaredLengthMs = if (document.declaredLengthMs > 0) {
                    document.declaredLengthMs
                } else {
                    hit.durationMs
                }
            )
            if (LyricsMatch.validate(meta, stamped).accepted) return stamped
            if (looseFallback == null &&
                LyricsMatch.validate(
                    meta, stamped, strictDuration = false
                ).accepted
            ) {
                looseFallback = stamped
            }
        }
        return looseFallback
    }

    /** Search every query shape until one returns hits. */
    suspend fun searchVariants(meta: TrackMetadata): List<LyricsSearchHit> {
        for (query in meta.queryVariants()) {
            currentCoroutineContext().ensureActive()
            val hits = try {
                search(query)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                emptyList()
            }
            if (hits.isNotEmpty()) return hits
        }
        return emptyList()
    }
}

class UnavailableLyricsClient(override val sourceId: String) : LyricsClient {
    override val available: Boolean = false
    override suspend fun fetch(meta: TrackMetadata): LyricsDocument? = null
}

internal object LyricsHttp {

    fun get(url: String, headers: Map<String, String> = emptyMap()): String? = runCatching {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 4_000
        connection.readTimeout = 6_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", USER_AGENT)
        headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
        if (connection.responseCode !in 200..299) return@runCatching null
        connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
    }.getOrNull()

    fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)

    const val USER_AGENT = "PrantoDriveV2/2.0 (TeleDrive v2; lyrics)"
}

internal val lyricsJson = Json { ignoreUnknownKeys = true }

internal fun JsonElement?.obj(): JsonObject? = this as? JsonObject
internal fun JsonElement?.arr(): JsonArray? = this as? JsonArray
internal fun JsonObject.str(key: String): String =
    this[key]?.jsonPrimitive?.contentOrNull.orEmpty()

internal fun JsonObject.long(key: String): Long =
    this[key]?.jsonPrimitive?.longOrNull ?: this[key]?.jsonPrimitive?.doubleOrNull?.toLong() ?: 0L

internal fun parseJson(text: String?): JsonElement? =
    text?.let { runCatching { lyricsJson.parseToJsonElement(it) }.getOrNull() }

/** Attaches translation / romanisation lines to a synced document by
 *  nearest start time (Netease and QQ supply them as separate LRC). */
internal fun attachCompanionLines(
    document: LyricsDocument,
    translation: LyricsDocument?,
    romanisation: LyricsDocument?
): LyricsDocument {
    if (translation == null && romanisation == null) return document
    fun nearest(doc: LyricsDocument?, atMs: Long): String? =
        doc?.lines?.minByOrNull { kotlin.math.abs(it.startMs - atMs) }
            ?.takeIf { kotlin.math.abs(it.startMs - atMs) <= 600 }
            ?.text
    return document.copy(
        lines = document.lines.map { line ->
            line.copy(
                translation = nearest(translation, line.startMs) ?: line.translation,
                romanisation = nearest(romanisation, line.startMs) ?: line.romanisation
            )
        }
    )
}

// ---------------------------------------------------------------- LRCLIB

class LrclibClient : LyricsClient {

    override val sourceId: String = LyricsSourceIds.LRCLIB

    override suspend fun fetch(meta: TrackMetadata): LyricsDocument? {
        val params = buildList {
            add("track_name=${LyricsHttp.encode(meta.title)}")
            add("artist_name=${LyricsHttp.encode(meta.artist)}")
            if (meta.album.isNotBlank()) add("album_name=${LyricsHttp.encode(meta.album)}")
            if (meta.durationMs > 0) add("duration=${meta.durationMs / 1000}")
        }.joinToString("&")
        val root = parseJson(LyricsHttp.get("https://lrclib.net/api/get?$params")).obj()
        val direct = root?.let { documentFromRecord(it) }
        // A direct hit for the wrong cut must not end the search:
        // validate it, and fall through to ranked search when it
        // does not agree with the playing track.
        if (direct != null &&
            LyricsMatch.validate(meta, direct, strictDuration = false).accepted
        ) {
            return direct
        }
        // The exact get misses when album/duration disagree with
        // the catalogue entry; the search endpoint with validated
        // ranking is the fallback that finds the same song (the
        // synced romaji match that worked came through search
        // ranking, not the exact get).
        return fetchBestMatch(meta, searchVariants(meta))
    }

    override suspend fun search(query: String): List<LyricsSearchHit> {
        val root = parseJson(
            LyricsHttp.get("https://lrclib.net/api/search?q=${LyricsHttp.encode(query)}")
        ).arr() ?: return emptyList()
        return root.mapNotNull { element ->
            val record = element.obj() ?: return@mapNotNull null
            LyricsSearchHit(
                sourceId = sourceId,
                title = record.str("trackName").ifBlank { record.str("name") },
                artist = record.str("artistName"),
                album = record.str("albumName"),
                durationMs = (record.long("duration") * 1000),
                payload = record.str("syncedLyrics").ifBlank { record.str("plainLyrics") }
                    .takeIf { it.isNotBlank() }
            )
        }
    }

    private fun documentFromRecord(record: JsonObject): LyricsDocument? {
        if (record["instrumental"]?.jsonPrimitive?.contentOrNull == "true") {
            return LyricsDocument(
                sourceId = sourceId, kind = LyricsKind.PLAIN,
                lines = emptyList(), instrumental = true
            )
        }
        val synced = record.str("syncedLyrics")
        val plain = record.str("plainLyrics")
        val raw = synced.ifBlank { plain }
        if (raw.isBlank()) return null
        val parsed = LyricsParser.parse(raw, sourceId)
        return parsed.copy(
            declaredLengthMs = record.long("duration") * 1000,
            title = record.str("trackName").ifBlank { parsed.title },
            artist = record.str("artistName").ifBlank { parsed.artist }
        )
    }
}


// ---------------------------------------------------------------- Better Lyrics

/**
 * Better Lyrics unified API (2.1.25, ytm-rs chain head):
 * GET api.betterlyrics.org/getLyrics?s&a&al&d returns TTML
 * with syllable timing in the `ttml` field; its providers
 * include BinLyrics/binimum. Always send album+duration —
 * the cache key includes both and a request without them
 * often misses and returns 401 without a key (docs).
 */
class BetterLyricsClient : LyricsClient {

    override val sourceId: String = LyricsSourceIds.BETTER_LYRICS

    override suspend fun fetch(meta: TrackMetadata): LyricsDocument? {
        val params = buildList {
            add("s=${LyricsHttp.encode(meta.title)}")
            add("a=${LyricsHttp.encode(meta.artist)}")
            add("al=${LyricsHttp.encode(meta.album)}")
            add("d=${(meta.durationMs / 1000).coerceAtLeast(0)}")
        }.joinToString("&")
        val root = parseJson(
            LyricsHttp.get("https://api.betterlyrics.org/getLyrics?$params")
        ).obj() ?: return null
        return betterLyricsDocument(root, meta)
    }
}

internal fun betterLyricsDocument(
    root: JsonObject,
    meta: TrackMetadata
): LyricsDocument? {
        val ttml = root.str("ttml")
        val raw = ttml.ifBlank { root.str("lyrics") }
        if (raw.isBlank()) return null
        val parsed = LyricsParser.parse(
            raw, LyricsSourceIds.BETTER_LYRICS
        )
        if (parsed.lines.isEmpty()) return null
        // Stamp the queried identity: the TTML body rarely
        // declares title/artist/length, and an identity-less
        // synced cut can never pass strict validation or be
        // cached as this song's truth.
        return parsed.copy(
            title = parsed.title.ifBlank { meta.title },
            artist = parsed.artist.ifBlank { meta.artist },
            album = parsed.album.ifBlank { meta.album },
            declaredLengthMs = if (parsed.declaredLengthMs > 0) {
                parsed.declaredLengthMs
            } else {
                meta.durationMs
            }
        ).takeIf {
            LyricsMatch.validate(meta, it, strictDuration = false)
                .accepted
        }
}

// ---------------------------------------------------------------- Unison

class UnisonClient : LyricsClient {

    override val sourceId: String = LyricsSourceIds.UNISON

    override suspend fun fetch(meta: TrackMetadata): LyricsDocument? {
        val params = buildList {
            add("song=${LyricsHttp.encode(meta.title)}")
            add("artist=${LyricsHttp.encode(meta.artist)}")
            if (meta.album.isNotBlank()) add("album=${LyricsHttp.encode(meta.album)}")
            if (meta.durationMs > 0) add("duration=${meta.durationMs / 1000}")
        }.joinToString("&")
        val root = parseJson(LyricsHttp.get("https://unison.betterlyrics.org/lyrics?$params")).obj()
        val direct = root?.let { documentFromData(it["data"].obj()) }
        if (direct != null &&
            LyricsMatch.validate(meta, direct, strictDuration = false).accepted
        ) {
            return direct
        }
        return fetchBestMatch(meta, searchVariants(meta))
    }

    override suspend fun search(query: String): List<LyricsSearchHit> {
        val root = parseJson(
            LyricsHttp.get("https://unison.betterlyrics.org/lyrics/search?q=${LyricsHttp.encode(query)}")
        ).obj() ?: return emptyList()
        val data = root["data"].arr() ?: return emptyList()
        return data.mapNotNull { element ->
            val item = element.obj() ?: return@mapNotNull null
            LyricsSearchHit(
                sourceId = sourceId,
                title = item.str("song"),
                artist = item.str("artist"),
                album = item.str("album"),
                durationMs = item.long("duration") * 1000,
                ref = item.str("id").ifBlank { item.long("id").toString() }
            )
        }
    }

    override suspend fun fetchHit(hit: LyricsSearchHit): LyricsDocument? {
        if (hit.ref.isBlank()) return super.fetchHit(hit)
        val root = parseJson(LyricsHttp.get("https://unison.betterlyrics.org/lyrics/${hit.ref}")).obj()
            ?: return null
        return documentFromData(root["data"].obj())
    }

    private fun documentFromData(data: JsonObject?): LyricsDocument? {
        if (data == null) return null
        val raw = data.str("lyrics")
        if (raw.isBlank()) return null
        // Unison stores TTML / LRC / plain; the parser auto-detects.
        // Stamp declared identity/duration (2.1.25): without it
        // a word-synced Unison cut ranked as unknown-duration
        // and lost to exact-duration plain text.
        val parsed = LyricsParser.parse(raw, sourceId)
        return parsed.copy(
            title = parsed.title.ifBlank { data.str("song") },
            artist = parsed.artist.ifBlank { data.str("artist") },
            album = parsed.album.ifBlank { data.str("album") },
            declaredLengthMs = if (parsed.declaredLengthMs > 0) {
                parsed.declaredLengthMs
            } else {
                data.long("duration") * 1000
            }
        )
    }
}

// ---------------------------------------------------------------- LyricsPlus

class LyricsPlusClient : LyricsClient {

    override val sourceId: String = LyricsSourceIds.LYRICS_PLUS

    override suspend fun fetch(meta: TrackMetadata): LyricsDocument? {
        val params = buildList {
            add("title=${LyricsHttp.encode(meta.title)}")
            add("artist=${LyricsHttp.encode(meta.artist)}")
            if (meta.album.isNotBlank()) add("album=${LyricsHttp.encode(meta.album)}")
            if (meta.durationMs > 0) add("duration=${meta.durationMs / 1000}")
        }.joinToString("&")
        val root = parseJson(
            LyricsHttp.get("https://lyricsplus.prjktla.my.id/v2/lyrics/get?$params")
        ) ?: return null
        // A raw LRC/TTML string anywhere in the payload wins; otherwise
        // the structured line list is converted.
        val document = findStringLyrics(root)
            ?.let { LyricsParser.parse(it, sourceId) }
            ?: findLinesArray(root)?.let { documentFromLines(it) }
            ?: return null
        // No declared identity to check; the body must at least
        // fit inside the track, or it is another cut's timings.
        return document.takeIf {
            LyricsMatch.validate(meta, it, strictDuration = false).accepted
        }
    }

    private fun findStringLyrics(element: JsonElement, depth: Int = 0): String? {
        if (depth > 4) return null
        return when (element) {
            is JsonObject -> {
                val direct = element["lyrics"]?.jsonPrimitive?.contentOrNull
                if (!direct.isNullOrBlank() && (direct.contains('[') || direct.contains('<'))) {
                    direct
                } else {
                    element.values.firstNotNullOfOrNull { findStringLyrics(it, depth + 1) }
                }
            }
            is JsonArray -> element.firstNotNullOfOrNull { findStringLyrics(it, depth + 1) }
            else -> null
        }
    }

    private fun findLinesArray(element: JsonElement, depth: Int = 0): JsonArray? {
        if (depth > 4) return null
        return when (element) {
            is JsonObject -> {
                (element["lyrics"] as? JsonArray) ?: (element["lines"] as? JsonArray)
                ?: element.values.firstNotNullOfOrNull { findLinesArray(it, depth + 1) }
            }
            is JsonArray -> element.firstNotNullOfOrNull { findLinesArray(it, depth + 1) }
            else -> null
        }
    }

    private fun documentFromLines(array: JsonArray): LyricsDocument? {
        val lines = array.mapNotNull { element ->
            val line = element.obj() ?: return@mapNotNull null
            val start = timeMs(line, "startTimeMs", "startMs", "startTime", "start")
            val text = line.str("text").ifBlank { line.str("lyric") }
            val wordArray = (line["syllabus"] as? JsonArray) ?: (line["words"] as? JsonArray)
            val words = wordArray?.mapNotNull { wordElement ->
                val word = wordElement.obj() ?: return@mapNotNull null
                val wordText = word.str("text").ifBlank { word.str("word") }
                if (wordText.isBlank()) return@mapNotNull null
                LyricWord(
                    text = wordText,
                    startMs = timeMs(word, "startTimeMs", "startMs", "startTime", "start"),
                    endMs = timeMs(word, "endTimeMs", "endMs", "endTime", "end")
                )
            }.orEmpty()
            if (text.isBlank() && words.isEmpty()) return@mapNotNull null
            LyricLine(
                startMs = start,
                endMs = timeMs(line, "endTimeMs", "endMs", "endTime", "end"),
                text = if (text.isNotBlank()) text else words.joinToString(" ") { it.text },
                words = words
            )
        }
        if (lines.isEmpty()) return null
        val kind = if (lines.any { it.words.isNotEmpty() }) LyricsKind.WORD else LyricsKind.LINE
        return LyricsDocument(sourceId = sourceId, kind = kind, lines = lines.sortedBy { it.startMs })
    }

    /** Times arrive as milliseconds under *Ms keys; plain start/end may
     *  be seconds — a value below 10_000 with a fraction is seconds. */
    private fun timeMs(obj: JsonObject, vararg keys: String): Long {
        for (key in keys) {
            val primitive = obj[key]?.jsonPrimitive ?: continue
            val value = primitive.doubleOrNull ?: continue
            return when {
                key.endsWith("Ms") -> value.toLong()
                value < 10_000 && value % 1 != 0.0 -> (value * 1000).toLong()
                value >= 100_000 -> value.toLong()
                else -> (value * 1000).toLong()
            }
        }
        return -1L
    }
}

// ---------------------------------------------------------------- Netease

class NeteaseClient : LyricsClient {

    override val sourceId: String = LyricsSourceIds.NETEASE

    private val headers = mapOf("Referer" to "https://music.163.com")

    override suspend fun fetch(meta: TrackMetadata): LyricsDocument? {
        for (query in meta.queryVariants()) {
            val hits = searchSongs(query, meta.durationMs)
            if (hits.isNotEmpty()) return fetchBestMatch(meta, hits)
        }
        return null
    }

    override suspend fun search(query: String): List<LyricsSearchHit> = searchSongs(query, 0L)

    private fun searchSongs(query: String, durationMs: Long): List<LyricsSearchHit> {
        val url = "https://music.163.com/api/search/get/web?csrf_token=&type=1" +
                "&s=${LyricsHttp.encode(query)}&limit=8&offset=0"
        val root = parseJson(LyricsHttp.get(url, headers)).obj() ?: return emptyList()
        val songs = root["result"].obj()?.get("songs").arr() ?: return emptyList()
        val hits = songs.mapNotNull { element ->
            val song = element.obj() ?: return@mapNotNull null
            val artists = song["artists"].arr()?.mapNotNull { it.obj()?.str("name") }
                ?.joinToString(", ").orEmpty()
            LyricsSearchHit(
                sourceId = sourceId,
                title = song.str("name"),
                artist = artists,
                album = song["album"].obj()?.str("name").orEmpty(),
                durationMs = song.long("duration"),
                ref = song.long("id").toString()
            )
        }
        // Exact-length matching first (spec §7.2), then the rest.
        return if (durationMs > 0) {
            hits.sortedBy { kotlin.math.abs(it.durationMs - durationMs) }
        } else {
            hits
        }
    }

    override suspend fun fetchHit(hit: LyricsSearchHit): LyricsDocument? {
        if (hit.ref.isBlank()) return null
        val url = "https://music.163.com/api/song/lyric?id=${hit.ref}&lv=1&kv=1&tv=1&rv=1"
        val root = parseJson(LyricsHttp.get(url, headers)).obj() ?: return null
        // yrc carries per-word timings; lrc is the line fallback.
        val yrc = root["yrc"].obj()?.str("lyric").orEmpty()
        val lrc = root["lrc"].obj()?.str("lyric").orEmpty()
        val translation = root["tlyric"].obj()?.str("lyric").takeIf { !it.isNullOrBlank() }
            ?.let { LyricsParser.parse(it, sourceId) }
        val romanisation = root["romalrc"].obj()?.str("lyric").takeIf { !it.isNullOrBlank() }
            ?.let { LyricsParser.parse(it, sourceId) }
        val document = when {
            yrc.isNotBlank() -> parseYrc(yrc)
            lrc.isNotBlank() -> LyricsParser.parse(lrc, sourceId)
            else -> null
        } ?: return null
        return attachCompanionLines(document, translation, romanisation)
    }

    /** Netease YRC: `[startMs,durMs](absMs,durMs,0)word(absMs,...)word`. */
    internal fun parseYrc(raw: String): LyricsDocument {
        val linePattern = Regex("""^\[(\d+),(\d+)](.*)$""")
        val wordPattern = Regex("""\((\d+),(\d+),\d+\)([^(]*)""")
        val lines = raw.lineSequence().mapNotNull { rawLine ->
            val match = linePattern.matchEntire(rawLine.trim()) ?: return@mapNotNull null
            val start = match.groupValues[1].toLong()
            val duration = match.groupValues[2].toLong()
            val rest = match.groupValues[3]
            val words = wordPattern.findAll(rest).map { wordMatch ->
                val wordStart = wordMatch.groupValues[1].toLong()
                val wordDuration = wordMatch.groupValues[2].toLong()
                LyricWord(
                    text = wordMatch.groupValues[3],
                    startMs = wordStart,
                    endMs = wordStart + wordDuration
                )
            }.filter { it.text.isNotEmpty() }.toList()
            if (words.isEmpty()) return@mapNotNull null
            LyricLine(
                startMs = start,
                endMs = start + duration,
                text = words.joinToString("") { it.text },
                words = words
            )
        }.toList()
        return LyricsDocument(
            sourceId = sourceId,
            kind = if (lines.any { it.words.isNotEmpty() }) LyricsKind.WORD else LyricsKind.LINE,
            lines = lines.sortedBy { it.startMs }
        )
    }
}

// ---------------------------------------------------------------- QQ Music

class QqClient : LyricsClient {

    override val sourceId: String = LyricsSourceIds.QQ

    private val headers = mapOf("Referer" to "https://y.qq.com")

    override suspend fun fetch(meta: TrackMetadata): LyricsDocument? {
        for (query in meta.queryVariants()) {
            val hits = searchSongs(query)
            if (hits.isNotEmpty()) return fetchBestMatch(meta, hits)
        }
        return null
    }

    override suspend fun search(query: String): List<LyricsSearchHit> = searchSongs(query)

    private fun searchSongs(query: String): List<LyricsSearchHit> {
        val url = "https://c.y.qq.com/soso/fcgi-bin/client_search_cp?format=json&p=1&n=8" +
                "&w=${LyricsHttp.encode(query)}"
        val root = parseJson(LyricsHttp.get(url, headers)).obj() ?: return emptyList()
        val list = root["data"].obj()?.get("song").obj()?.get("list").arr() ?: return emptyList()
        return list.mapNotNull { element ->
            val song = element.obj() ?: return@mapNotNull null
            val singers = song["singer"].arr()?.mapNotNull { it.obj()?.str("name") }
                ?.joinToString(", ").orEmpty()
            LyricsSearchHit(
                sourceId = sourceId,
                title = song.str("songname"),
                artist = singers,
                album = song.str("albumname"),
                durationMs = song.long("interval") * 1000,
                ref = song.str("songmid")
            )
        }
    }

    override suspend fun fetchHit(hit: LyricsSearchHit): LyricsDocument? {
        if (hit.ref.isBlank()) return null
        val url = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg" +
                "?songmid=${hit.ref}&format=json&nobase64=1&g_tk=5381"
        val root = parseJson(
            LyricsHttp.get(url, headers + ("Referer" to "https://y.qq.com/portal/player.html"))
        ).obj() ?: return null
        val lyric = decodeEntities(root.str("lyric"))
        if (lyric.isBlank()) return null
        val document = LyricsParser.parse(lyric, sourceId)
        val translation = decodeEntities(root.str("trans")).takeIf { it.isNotBlank() }
            ?.let { LyricsParser.parse(it, sourceId) }
        val romanisation = decodeEntities(root.str("roma")).takeIf { it.isNotBlank() }
            ?.let { LyricsParser.parse(it, sourceId) }
        return attachCompanionLines(document, translation, romanisation)
    }

    internal fun decodeEntities(text: String): String {
        var result = text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
        result = Regex("""&#(\d+);""").replace(result) { match ->
            match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: match.value
        }
        result = Regex("""&#x([0-9a-fA-F]+);""").replace(result) { match ->
            match.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: match.value
        }
        return result
    }
}

// ---------------------------------------------------------------- Kugou

class KugouClient : LyricsClient {

    override val sourceId: String = LyricsSourceIds.KUGOU

    override suspend fun fetch(meta: TrackMetadata): LyricsDocument? {
        for (query in meta.queryVariants()) {
            val hits = searchCandidates(query, meta.durationMs)
            if (hits.isNotEmpty()) return fetchBestMatch(meta, hits)
        }
        return null
    }

    override suspend fun search(query: String): List<LyricsSearchHit> = searchCandidates(query, 0L)

    private fun searchCandidates(query: String, durationMs: Long): List<LyricsSearchHit> {
        val url = "http://lyrics.kugou.com/search?ver=1&man=yes&client=pc" +
                "&keyword=${LyricsHttp.encode(query)}"
        val root = parseJson(LyricsHttp.get(url)).obj() ?: return emptyList()
        val candidates = root["candidates"].arr() ?: return emptyList()
        val hits = candidates.mapNotNull { element ->
            val candidate = element.obj() ?: return@mapNotNull null
            val id = candidate.str("id")
            val accessKey = candidate.str("accesskey")
            if (id.isBlank() || accessKey.isBlank()) return@mapNotNull null
            LyricsSearchHit(
                sourceId = sourceId,
                title = candidate.str("song"),
                artist = candidate.str("singer"),
                durationMs = candidate.long("duration"),
                ref = "$id|$accessKey"
            )
        }
        return if (durationMs > 0) {
            hits.sortedBy { kotlin.math.abs(it.durationMs - durationMs) }
        } else {
            hits
        }
    }

    override suspend fun fetchHit(hit: LyricsSearchHit): LyricsDocument? {
        val (id, accessKey) = hit.ref.split('|', limit = 2).let {
            if (it.size == 2) it[0] to it[1] else return null
        }
        val url = "http://lyrics.kugou.com/download?ver=1&client=pc" +
                "&id=$id&accesskey=$accessKey&fmt=lrc&charset=utf8"
        val root = parseJson(LyricsHttp.get(url)).obj() ?: return null
        val content = root.str("content")
        if (content.isBlank()) return null
        val lrc = runCatching {
            String(Base64.getDecoder().decode(content), StandardCharsets.UTF_8)
        }.getOrNull() ?: return null
        return LyricsParser.parse(lrc, sourceId)
    }
}

// ---------------------------------------------------------------- Service

enum class LyricsSourceStatus { FOUND, NOT_FOUND, UNAVAILABLE, DISABLED, REJECTED }

data class LyricsResolution(
    val document: LyricsDocument?,
    val perSource: Map<String, LyricsDocument?>,
    val statuses: Map<String, LyricsSourceStatus>
)

/**
 * Asks the sources in the user's order and applies the selection rule.
 * The user's own synced lyrics and a per-song source override both win
 * over the automatic choice. Every fetched document is cached through
 * the [LyricsStore], so a replay costs no network.
 */
class LyricsService(
    private val store: LyricsStore,
    private val clients: Map<String, LyricsClient> = defaultClients(),
    /** Hard per-source budget inside the race (2.1.24). */
    private val sourceTimeoutMs: Long = SOURCE_TIMEOUT_MS,
    /** Hard whole-search budget: loading always ends. */
    private val totalTimeoutMs: Long = TOTAL_TIMEOUT_MS
) {

    /**
     * Parsed-document memory cache (2.1.24): prefetched and
     * replayed songs answer without re-reading/re-parsing the
     * disk cache. Validation still runs on every resolve.
     */
    private val memoryCache =
        ConcurrentHashMap<String, LyricsDocument>()

    private fun loadCached(
        fileId: String, sourceId: String
    ): LyricsDocument? =
        memoryCache["$fileId|$sourceId"]
            ?: store.loadCached(fileId, sourceId)?.also {
                memoryCache["$fileId|$sourceId"] = it
            }

    private fun saveCached(fileId: String, document: LyricsDocument) {
        memoryCache["$fileId|${document.sourceId}"] = document
        store.saveCached(fileId, document)
    }

    private fun evictCached(fileId: String, sourceId: String) {
        memoryCache.remove("$fileId|$sourceId")
        store.evictCached(fileId, sourceId)
    }

    /**
     * [forceRetry] ignores the negative cache (the player's
     * "search again"); [onProgress] narrates each source in
     * plain words while the search runs, so the face never sits
     * on a silent spinner through eight sequential sources.
     */
    suspend fun resolve(
        fileId: String,
        meta: TrackMetadata,
        forceRetry: Boolean = false,
        /**
         * Plain lyrics the moment one lands (2.1.24): shown
         * instantly while the race continues for a synced cut,
         * which then upgrades in place. Never called when the
         * user picked a source — their pick is not pre-empted.
         */
        onPlainFound: (LyricsDocument) -> Unit = {},
        // Last so existing trailing-lambda progress callers bind.
        onProgress: (String) -> Unit = {} // source id being searched
    ): LyricsResolution {
        store.loadLocal(fileId)?.let { local ->
            logFound(local, meta, "local", fileId)
            return LyricsResolution(
                document = local,
                perSource = mapOf(LyricsSourceIds.LOCAL to local),
                statuses = mapOf(LyricsSourceIds.LOCAL to LyricsSourceStatus.FOUND)
            )
        }
        if (forceRetry) {
            store.clearMissed(fileId)
            store.clearSettledVerdict(fileId)
        }
        // Duration is part of the searched identity: a verdict
        // reached before the engine reported the track length
        // must not block the duration-aware search.
        val identity = listOf(
            LyricsMatch.normalize(meta.title),
            LyricsMatch.normalize(meta.artist),
            (meta.durationMs / 1000).toString()
        ).joinToString("|")
        // Settled verdict (slice 5, D12/D43): once a search has
        // concluded for this file, revisits answer from cache —
        // the network door reopens only for the one unspent
        // refinement upgrade (tags after filename) or a manual
        // retry. This holds for every caller, face and next-song
        // warm-up alike, so warm-up work is never re-searched on
        // arrival.
        val settled = if (forceRetry) null else store.settledVerdict(fileId)
        val networkAllowed = forceRetry || settled == null ||
            settled.kind == LyricsSettledVerdict.Kind.PLAIN ||
            settled.canUpgradeTo(identity)
        // This search spends the upgrade when a settled verdict
        // already stood; a first/manual search leaves it unspent.
        val upgradeUsedAfter = settled != null
        val isUpgradeSearch = settled != null && networkAllowed
        var networkTimedOut = false
        fun finish(resolution: LyricsResolution): LyricsResolution {
            resolution.document?.let { logFound(it, meta, if (store.sourceOverride(fileId) == it.sourceId) "remembered" else "automatic", fileId) }
            // A none verdict reached while a source timed out is
            // not settled: that source was never truly searched.
            // (Unavailable-by-design sources do not count.)
            val verdict = LyricsSettledVerdict.of(
                resolution.document, identity, upgradeUsedAfter
            )
            // 2.1.25 synced-first: plain is a fallback, never
            // a settled final answer. Settling PLAIN locked
            // songs into plain forever when the synced sources
            // had merely timed out or not yet been tried with
            // a refined identity; the per-source missed cache
            // (7 d) still stops true misses being re-fetched
            // on every play, and timed-out sources retry on
            // the next play.
            if (verdict.kind == LyricsSettledVerdict.Kind.SYNCED ||
                verdict.kind ==
                LyricsSettledVerdict.Kind.INSTRUMENTAL ||
                (verdict.kind == LyricsSettledVerdict.Kind.NONE &&
                    !networkTimedOut)
            ) {
                store.setSettledVerdict(fileId, verdict)
            }
            return resolution
        }
        val order = store.sourceOrder()
        val disabled = store.disabledSources()
        val override = store.sourceOverride(fileId)
        val perSource = linkedMapOf<String, LyricsDocument?>()
        val statuses = linkedMapOf<String, LyricsSourceStatus>()

        // Cache first, cache authoritative (2.1.3: searching ran
        // through every source on every replay, and a stale
        // search could evict the lyrics already showing). Every
        // cached document is read before any network call; a
        // synced cached document — or the user's own source pick
        // — answers the whole resolve with zero fetches.
        val cached = linkedMapOf<String, LyricsDocument>()
        for (sourceId in order) {
            currentCoroutineContext().ensureActive()
            if (sourceId in disabled) {
                statuses[sourceId] = LyricsSourceStatus.DISABLED
                continue
            }
            val client = clients[sourceId]
            if (client == null || !client.available) {
                statuses[sourceId] = LyricsSourceStatus.UNAVAILABLE
                continue
            }
            val document = loadCached(fileId, sourceId) ?: continue
            // Even a remembered pick revalidates (2.1.19): a
            // cached synced cut beyond the 5 s gate is demoted
            // to a re-search, never served silently.
            if (LyricsMatch.validate(meta, document).accepted ||
                LyricsMatch.validate(
                    meta, document, strictDuration = false
                ).accepted
            ) {
                cached[sourceId] = document
                perSource[sourceId] = document
                statuses[sourceId] = LyricsSourceStatus.FOUND
            } else {
                // A cached document that fails validation against
                // this song's own identity is a wrong match from
                // an older build: evict it and re-match instead of
                // serving it forever (#18). Cancellation is checked
                // first: a search the user already left must not
                // evict anything. A settled, cache-only resolve
                // never evicts either: with the network door shut
                // there is nothing to replace shown lyrics with.
                currentCoroutineContext().ensureActive()
                if (networkAllowed) {
                    store.evictCached(fileId, sourceId)
                } else {
                    cached[sourceId] = document
                    perSource[sourceId] = document
                }
                statuses[sourceId] = LyricsSourceStatus.REJECTED
            }
        }
        if (!forceRetry && cached.isNotEmpty()) {
            val chosen = when {
                override != null && cached[override] != null ->
                    cached[override]
                else -> LyricsSelector.choose(
                    order.map { cached[it] },
                    preferWord = store.preferWordByWord(),
                    meta = meta
                )
            }
            // Cached plain lyrics do not answer an owed upgrade
            // search: the refined identity gets its one chance at
            // a synced cut, with the plain text kept as fallback.
            val upgradeOwed = networkAllowed &&
                chosen != null && !chosen.isSynced &&
                !chosen.instrumental && override == null
            if (chosen != null && !upgradeOwed) {
                return finish(
                    LyricsResolution(
                        document = chosen,
                        perSource = perSource,
                        statuses = statuses
                    )
                )
            }
        }
        if (!networkAllowed) {
            // Settled and no upgrade owed: cache (or its honest
            // absence) is the whole answer, zero network.
            return LyricsResolution(
                document = null,
                perSource = perSource,
                statuses = statuses
            )
        }

        // Network race (2.1.24, point 7): every candidate
        // source is asked in parallel, not one after another —
        // serial 25 s budgets made finding lyrics take minutes.
        // First validated synced cut wins after a short grace
        // for a better (word-by-word) cut already in flight;
        // plain text is shown the moment it lands and upgraded
        // when synced arrives; the user's remembered pick is
        // never pre-empted and answers from cache with zero
        // fetches when present. Hard budgets end loading
        // honestly: per source and for the whole search, after
        // which the panel shows plain/no-lyrics with retry and
        // the source picker reachable — never infinite loading.
        // A timed-out source is unavailable, not a miss: it was
        // never truly searched, so it is not negative-cached.
        var plainFallback: LyricsDocument? = cached.values.firstOrNull {
            !it.isSynced && !it.instrumental
        }
        if (plainFallback != null && override == null) {
            onPlainFound(plainFallback)
        }
        val candidates = mutableListOf<Pair<String, LyricsClient>>()
        for (sourceId in order) {
            if (sourceId in disabled) continue
            val client = clients[sourceId]
            if (client == null || !client.available) continue
            // Cached synced answers without network; cached
            // PLAIN from this source still owes a synced
            // re-fetch (2.1.25 — skipping it locked plain in).
            val cachedDoc = cached[sourceId]
            if (!forceRetry && cachedDoc != null &&
                (cachedDoc.isSynced || cachedDoc.instrumental)
            ) {
                continue
            }
            val userPicked = override == sourceId
            if (!forceRetry && !userPicked &&
                store.recentlyMissed(fileId, sourceId, identity)
            ) {
                perSource[sourceId] = null
                statuses[sourceId] = LyricsSourceStatus.NOT_FOUND
                continue
            }
            candidates += sourceId to client
        }
        if (candidates.isNotEmpty()) {
            data class RaceResult(
                val sourceId: String,
                val fetched: LyricsDocument?,
                val timedOut: Boolean
            )
            val results = Channel<RaceResult>(Channel.UNLIMITED)
            // Detached supervisor: an early synced win must not
            // wait on a straggler stuck in a blocking socket
            // read (cancellation cannot interrupt it; the HTTP
            // timeouts bound its linger). Parent cancellation
            // still cancels the race.
            val raceJob = SupervisorJob(
                currentCoroutineContext()[
                    kotlinx.coroutines.Job
                ]
            )
            val raceScope = CoroutineScope(
                currentCoroutineContext() + raceJob
            )
            for ((sourceId, client) in candidates) {
                onProgress(sourceId)
                raceScope.launch {
                    var timedOut = false
                    val fetched = try {
                        val box = withTimeoutOrNull(
                            sourceTimeoutMs
                        ) {
                            listOf(client.fetch(meta))
                        }
                        if (box == null) timedOut = true
                        box?.firstOrNull()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        null
                    }
                    results.trySend(
                        RaceResult(sourceId, fetched, timedOut)
                    )
                }
            }
            val pending = candidates.map { it.first }
                .toMutableSet()
            var plainShown = plainFallback != null
            var syncedArrived = false
            val deadlineMs = System.currentTimeMillis() +
                totalTimeoutMs
            var graceDeadlineMs = Long.MAX_VALUE
            try {
                while (pending.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    val waitMs = minOf(deadlineMs, graceDeadlineMs) - now
                    if (waitMs <= 0) {
                        if (syncedArrived &&
                            graceDeadlineMs <= deadlineMs &&
                            override !in pending
                        ) {
                            // The remembered pick, while still
                            // pending, is never pre-empted by
                            // a faster synced cut.
                            break
                        }
                        if (syncedArrived &&
                            graceDeadlineMs < deadlineMs &&
                            override in pending
                        ) {
                            graceDeadlineMs = Long.MAX_VALUE
                            continue
                        }
                        networkTimedOut = true
                        for (sourceId in pending) {
                            perSource[sourceId] = null
                            statuses[sourceId] =
                                LyricsSourceStatus.UNAVAILABLE
                        }
                        pending.clear()
                        break
                    }
                    val result = withTimeoutOrNull(waitMs) {
                        results.receive()
                    } ?: continue
                    if (!pending.remove(result.sourceId)) continue
                    currentCoroutineContext().ensureActive()
                    if (result.timedOut) networkTimedOut = true
                    var rejected = false
                    val fetched = result.fetched
                    val document = when {
                        fetched == null -> null
                        LyricsMatch.validate(meta, fetched)
                            .accepted ->
                            fetched.also { saveCached(fileId, it) }
                        LyricsMatch.validate(
                            meta, fetched, strictDuration = false
                        ).accepted -> fetched
                        else -> {
                            rejected = true
                            null
                        }
                    }
                    if (document == null) {
                        if (result.timedOut) {
                            statuses[result.sourceId] =
                                LyricsSourceStatus.UNAVAILABLE
                        } else {
                            store.markMissed(
                                fileId, result.sourceId, identity
                            )
                            statuses[result.sourceId] =
                                if (rejected) {
                                    LyricsSourceStatus.REJECTED
                                } else {
                                    LyricsSourceStatus.NOT_FOUND
                                }
                        }
                        perSource[result.sourceId] = null
                        continue
                    }
                    perSource[result.sourceId] = document
                    statuses[result.sourceId] =
                        LyricsSourceStatus.FOUND
                    if (override == result.sourceId) {
                        return finish(
                            LyricsResolution(
                                document = document,
                                perSource = perSource,
                                statuses = statuses
                            )
                        )
                    }
                    if (document.isSynced ||
                        document.instrumental
                    ) {
                        if (!syncedArrived) {
                            syncedArrived = true
                            // Short grace for a word-by-word
                            // cut already in flight; the
                            // selector then picks the best of
                            // what arrived.
                            graceDeadlineMs =
                                System.currentTimeMillis() +
                                    if (document.kind ==
                                        LyricsKind.LINE &&
                                        store.preferWordByWord()
                                    ) {
                                        WORD_GRACE_MS
                                    } else {
                                        SYNCED_GRACE_MS
                                    }
                        }
                    } else {
                        if (plainFallback == null) {
                            plainFallback = document
                        }
                        if (!plainShown && override == null) {
                            plainShown = true
                            onPlainFound(document)
                        }
                    }
                }
            } finally {
                raceJob.cancel()
                results.close()
            }
        }
        val chosen = when {
            override != null && perSource[override] != null ->
                perSource[override]
            else -> LyricsSelector.choose(
                order.map { perSource[it] ?: cached[it] },
                preferWord = store.preferWordByWord(),
                meta = meta
            ) ?: plainFallback
        }
        return finish(
            LyricsResolution(
                document = chosen,
                perSource = perSource,
                statuses = statuses
            )
        )
    }

    /**
     * 2.1.16: one Found line with the numbers that prove sync
     * direction in a log — source, matched title/artist,
     * candidate duration, query duration, gap, first line time.
     * A wrong-cut pick shows up as a multi-second gap and a
     * first line shifted against the recording.
     */
    private fun logFound(document: LyricsDocument, meta: TrackMetadata, path: String, fileId: String) {
        val candidateDurationMs = document.declaredLengthMs.takeIf { it > 0 }
        val queryDurationMs = meta.durationMs.takeIf { it > 0 }
        val gapMs = if (candidateDurationMs != null && queryDurationMs != null) {
            kotlin.math.abs(candidateDurationMs - queryDurationMs)
        } else {
            null
        }
        val firstLineMs = document.lines
            .firstOrNull { it.startMs >= 0 }
            ?.effectiveStartMs(document.fileOffsetMs)
        SafeLog.w(
            TAG,
            "lookup outcome=Found path=$path source=${document.sourceId} " +
                "offsetMs=${store.timingOffsetMs(fileId)} " +
                "matched='${document.title.ifBlank { "unknown" }}' " +
                "by '${document.artist.ifBlank { "unknown" }}' " +
                "candidateDurationMs=${candidateDurationMs ?: "unknown"} " +
                "queryDurationMs=${queryDurationMs ?: "unknown"} " +
                "gapMs=${gapMs ?: "unknown"} " +
                "firstLineMs=${firstLineMs ?: "none"} " +
                "synced=${document.isSynced}"
        )
    }

    /** Wrong-song re-match: search by a typed title across the sources
     *  that support search. */
    suspend fun search(query: String): List<LyricsSearchHit> {
        val disabled = store.disabledSources()
        val candidates = store.sourceOrder().filter { sourceId ->
            sourceId !in disabled &&
                clients[sourceId]?.available == true
        }
        if (candidates.isEmpty()) return emptyList()
        // Parallel race (2.1.24): the rematch picker no longer
        // waits source by source; hits keep source order, and
        // the whole search has a hard budget.
        val results = Channel<Pair<String, List<LyricsSearchHit>>>(
            Channel.UNLIMITED
        )
        val raceJob = SupervisorJob(
            currentCoroutineContext()[kotlinx.coroutines.Job]
        )
        val raceScope = CoroutineScope(
            currentCoroutineContext() + raceJob
        )
        for (sourceId in candidates) {
            val client = clients.getValue(sourceId)
            raceScope.launch {
                val hits = try {
                    withTimeoutOrNull(sourceTimeoutMs) {
                        client.search(query)
                    } ?: emptyList()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    emptyList()
                }
                results.trySend(sourceId to hits)
            }
        }
        val bySource = mutableMapOf<String, List<LyricsSearchHit>>()
        try {
            val deadlineMs = System.currentTimeMillis() +
                totalTimeoutMs
            while (bySource.size < candidates.size) {
                val waitMs = deadlineMs - System.currentTimeMillis()
                if (waitMs <= 0) break
                val result = withTimeoutOrNull(waitMs) {
                    results.receive()
                } ?: break
                bySource[result.first] = result.second
            }
        } finally {
            raceJob.cancel()
            results.close()
        }
        return candidates.flatMap { bySource[it].orEmpty() }
    }

    suspend fun fetchHit(hit: LyricsSearchHit): LyricsDocument? {
        val client = clients[hit.sourceId] ?: return null
        return try {
            client.fetchHit(hit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            null
        }
    }

    companion object {
        const val TAG = "LyricsService"

        /** Hard budget per source inside the parallel race. */
        const val SOURCE_TIMEOUT_MS = 8_000L

        /** Hard whole-search budget: loading always ends in
         *  plain/no-lyrics with retry reachable. */
        const val TOTAL_TIMEOUT_MS = 12_000L

        /** Grace after the first synced cut for a better cut
         *  already in flight. */
        const val SYNCED_GRACE_MS = 250L

        /** Longer grace when a line-synced cut lands first
         *  and a word-timed cut may still be in flight
         *  (ytm-rs word-first); plain already shows. */
        const val WORD_GRACE_MS = 1_500L

        fun defaultClients(): Map<String, LyricsClient> = mapOf(
            LyricsSourceIds.BETTER_LYRICS to BetterLyricsClient(),
            LyricsSourceIds.LIMUSIC to UnavailableLyricsClient(LyricsSourceIds.LIMUSIC),
            LyricsSourceIds.UNISON to UnisonClient(),
            LyricsSourceIds.LYRICS_PLUS to LyricsPlusClient(),
            LyricsSourceIds.LRC_RED to UnavailableLyricsClient(LyricsSourceIds.LRC_RED),
            LyricsSourceIds.LRCLIB to LrclibClient(),
            LyricsSourceIds.NETEASE to NeteaseClient(),
            LyricsSourceIds.QQ to QqClient(),
            LyricsSourceIds.KUGOU to KugouClient()
        )
    }
}
