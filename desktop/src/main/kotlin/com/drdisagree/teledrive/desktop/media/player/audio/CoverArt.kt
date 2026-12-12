package com.drdisagree.teledrive.desktop.media.player.audio

import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Album art for songs that carry none locally (field-test #19):
 * streamed songs showed a plain music-note placeholder everywhere.
 *
 * Order of attempts in the player: cached art, Telegram/local
 * thumbnail, embedded art (local file, then stream head), then
 * this online lookup. The lookup tries several query shapes
 * against Apple's public iTunes Search API and then Deezer's
 * public search (both no-key), and only accepts a result whose
 * title, artist and duration pass the same [LyricsMatch]
 * validation as lyrics — a wrong cover is worse than the
 * placeholder. One query shape missing (the field test's
 * "Grenade: no album art found") must not end the search.
 * Results (and "none found", for a week, keyed to the identity
 * that was searched) are cached per song in [CoverArtStore];
 * the player offers a retry that clears the miss.
 */
enum class CoverSearchStage { ITUNES, DEEZER, MUSICBRAINZ }

object CoverArtLookup {

    data class Candidate(
        val title: String,
        val artist: String,
        val artworkUrl: String,
        val durationMs: Long = 0L
    )

    /** Best validated candidate from an iTunes Search response body. */
    fun bestCandidate(meta: TrackMetadata, responseJson: String?): Candidate? {
        val root = parseJson(responseJson).obj() ?: return null
        val results = root["results"].arr() ?: return null
        val candidates = results.mapNotNull { element ->
            val item = element.obj() ?: return@mapNotNull null
            val url = item.str("artworkUrl100").ifBlank { item.str("artworkUrl60") }
            if (url.isBlank()) return@mapNotNull null
            Candidate(
                title = item.str("trackName"),
                artist = item.str("artistName"),
                // The API serves sized art by URL token; ask for 600px.
                artworkUrl = url.replace("100x100bb", "600x600bb")
                    .replace("60x60bb", "600x600bb"),
                durationMs = item.long("trackTimeMillis")
            )
        }
        return candidates
            .map { candidate ->
                candidate to LyricsMatch.hitScore(
                    meta,
                    LyricsSearchHit(
                        sourceId = "cover",
                        title = candidate.title,
                        artist = candidate.artist,
                        durationMs = candidate.durationMs
                    ),
                    strictDuration = false
                )
            }
            .filter { it.second >= 0 }
            .maxByOrNull { it.second }
            ?.first
    }

    /**
     * Query shapes worth trying, best first: the full identity,
     * the title alone (validation still rejects a wrong artist),
     * and artist+album when the album is known. A featuring/
     * qualifier-laden title is also tried cleaned, since stores
     * index the plain title.
     */
    fun queryVariants(meta: TrackMetadata): List<String> {
        val cleanedTitle = LyricsMatch.normalize(meta.title)
        return listOf(
            meta.searchQuery,
            listOf(meta.artist, cleanedTitle)
                .filter { it.isNotBlank() }.joinToString(" "),
            meta.title,
            listOf(meta.artist, meta.album)
                .filter { it.isNotBlank() }.joinToString(" ")
        ).map { it.trim() }.filter { it.isNotBlank() }.distinct()
    }

    /** Best validated candidate from a Deezer search response body. */
    fun bestDeezerCandidate(meta: TrackMetadata, responseJson: String?): Candidate? {
        val root = parseJson(responseJson).obj() ?: return null
        val data = root["data"].arr() ?: return null
        val candidates = data.mapNotNull { element ->
            val item = element.obj() ?: return@mapNotNull null
            val album = item["album"].obj()
            val url = album?.str("cover_xl").orEmpty()
                .ifBlank { album?.str("cover_big").orEmpty() }
            if (url.isBlank()) return@mapNotNull null
            Candidate(
                title = item.str("title"),
                artist = item["artist"].obj()?.str("name").orEmpty(),
                artworkUrl = url,
                durationMs = item.long("duration") * 1000
            )
        }
        return candidates
            .map { candidate ->
                candidate to LyricsMatch.hitScore(
                    meta,
                    LyricsSearchHit(
                        sourceId = "cover",
                        title = candidate.title,
                        artist = candidate.artist,
                        durationMs = candidate.durationMs
                    ),
                    strictDuration = false
                )
            }
            .filter { it.second >= 0 }
            .maxByOrNull { it.second }
            ?.first
    }

    /**
     * Best validated candidate from a MusicBrainz recording search
     * body; the artwork URL is the Cover Art Archive front cover
     * of the recording's first release. Third stage of the chain
     * (Dreamer): iTunes and Deezer missing must not end the hunt.
     */
    fun bestMusicBrainzCandidate(
        meta: TrackMetadata,
        responseJson: String?
    ): Candidate? {
        val root = parseJson(responseJson).obj() ?: return null
        val recordings = root["recordings"].arr() ?: return null
        val candidates = recordings.mapNotNull { element ->
            val item = element.obj() ?: return@mapNotNull null
            val releaseId = item["releases"].arr()
                ?.firstNotNullOfOrNull { it.obj()?.str("id")?.takeIf(String::isNotBlank) }
                ?: return@mapNotNull null
            val artist = item["artist-credit"].arr()
                ?.mapNotNull { it.obj()?.str("name") }
                ?.joinToString(", ").orEmpty()
            Candidate(
                title = item.str("title"),
                artist = artist,
                artworkUrl =
                    "https://coverartarchive.org/release/$releaseId/front-500",
                durationMs = item.long("length")
            )
        }
        return candidates
            .map { candidate ->
                candidate to LyricsMatch.hitScore(
                    meta,
                    LyricsSearchHit(
                        sourceId = "cover",
                        title = candidate.title,
                        artist = candidate.artist,
                        durationMs = candidate.durationMs
                    ),
                    strictDuration = false
                )
            }
            .filter { it.second >= 0 }
            .maxByOrNull { it.second }
            ?.first
    }

    /**
     * Fetches cover bytes for [meta], or null when none validates.
     * [onProgress] narrates each stage in plain words so the face
     * can say what it is doing instead of spinning silently.
     */
    fun fetch(
        meta: TrackMetadata,
        onProgress: (CoverSearchStage) -> Unit = {}
    ): ByteArray? {
        if (meta.title.isBlank()) return null
        for (query in queryVariants(meta)) {
            onProgress(CoverSearchStage.ITUNES)
            val term = URLEncoder.encode(query, StandardCharsets.UTF_8)
            val body = LyricsHttp.get(
                "https://itunes.apple.com/search?term=$term&entity=song&limit=25"
            )
            val candidate = bestCandidate(meta, body) ?: continue
            download(candidate.artworkUrl)?.let { return it }
        }
        onProgress(CoverSearchStage.DEEZER)
        val deezerQueries = buildList {
            if (meta.artist.isNotBlank()) {
                add("artist:\"${meta.artist}\" track:\"${meta.title}\"")
            }
            addAll(queryVariants(meta))
        }.distinct()
        for (query in deezerQueries) {
            val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8)
            val body = LyricsHttp.get(
                "https://api.deezer.com/search?q=$encoded&limit=25"
            )
            val candidate = bestDeezerCandidate(meta, body) ?: continue
            download(candidate.artworkUrl)?.let { return it }
        }
        onProgress(CoverSearchStage.MUSICBRAINZ)
        val mbQuery = buildString {
            append("recording:\"").append(meta.title).append('"')
            if (meta.artist.isNotBlank()) {
                append(" AND artist:\"").append(meta.artist).append('"')
            }
        }
        val mbBody = LyricsHttp.get(
            "https://musicbrainz.org/ws/2/recording/?query=" +
                URLEncoder.encode(mbQuery, StandardCharsets.UTF_8) +
                "&fmt=json&limit=10"
        )
        val mbCandidate = bestMusicBrainzCandidate(meta, mbBody) ?: return null
        return download(mbCandidate.artworkUrl)
    }

    private fun download(url: String): ByteArray? = runCatching {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 15_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", LyricsHttp.USER_AGENT)
        if (connection.responseCode !in 200..299) return@runCatching null
        val bytes = connection.inputStream.use { it.readNBytes(MAX_ART_BYTES) }
        bytes.takeIf { it.isNotEmpty() && looksLikeImage(it) }
    }.getOrNull()

    internal fun looksLikeImage(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val jpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
        val png = bytes.copyOfRange(0, 8).contentEquals(
            byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
        )
        val webp = String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
        return jpeg || png || webp
    }

    private const val MAX_ART_BYTES = 8 * 1024 * 1024
}

/**
 * Per-song cover cache under the app's files dir. A `.none` marker
 * remembers "looked, found nothing" for a week so replaying a song
 * with no art does not re-query the network every time; the marker
 * expires, so art that appears later is still picked up.
 */
class CoverArtStore(root: File) {

    private val dir = File(root, "cover-art").apply { mkdirs() }

    init {
        // One-time reset (2.1.3): before the identity fix, art
        // fetched for one song could be cached under another
        // song's id, and a cached image carries no identity to
        // validate against. Drop the pre-fix cache once; each
        // song re-checks a single time and then settles.
        val marker = File(dir, ".identity-v2")
        if (!marker.isFile) {
            runCatching {
                dir.listFiles()?.forEach { file ->
                    if (file.name.endsWith(".img") ||
                        file.name.endsWith(".none")
                    ) {
                        file.delete()
                    }
                }
                marker.writeText("2")
            }
        }
    }

    private fun safe(id: String): String = id.replace(Regex("[^A-Za-z0-9._-]"), "_")

    fun load(fileId: String): ByteArray? = runCatching {
        File(dir, "${safe(fileId)}.img").takeIf { it.isFile && it.length() > 0 }
            ?.readBytes()
    }.getOrNull()

    fun save(fileId: String, bytes: ByteArray) {
        runCatching {
            val target = File(dir, "${safe(fileId)}.img")
            val tmp = File(dir, target.name + ".tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(target)) {
                target.writeBytes(bytes)
                tmp.delete()
            }
            File(dir, "${safe(fileId)}.none").delete()
        }
    }

    /**
     * True when a recent lookup for this same [identity] already
     * found nothing. A different identity (embedded tags arrived
     * after a filename-only search) is a new search, not a miss.
     */
    fun recentlyMissed(fileId: String, identity: String = ""): Boolean {
        val marker = File(dir, "${safe(fileId)}.none")
        if (!marker.isFile) return false
        if (System.currentTimeMillis() - marker.lastModified() >= MISS_TTL_MS) {
            return false
        }
        val recorded = runCatching { marker.readText() }.getOrDefault("")
        return recorded.isBlank() || recorded == identity
    }

    fun markMissed(fileId: String, identity: String = "") {
        runCatching { File(dir, "${safe(fileId)}.none").writeText(identity) }
    }

    /** The retry path: forget the miss so the next open searches. */
    fun clearMiss(fileId: String) {
        runCatching { File(dir, "${safe(fileId)}.none").delete() }
    }

    private companion object {
        const val MISS_TTL_MS = 7L * 24 * 60 * 60 * 1000
    }
}
