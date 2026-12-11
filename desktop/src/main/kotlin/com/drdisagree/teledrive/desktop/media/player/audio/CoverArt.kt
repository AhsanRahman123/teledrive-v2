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
 * Order of attempts in the player: Telegram/local thumbnail, then
 * embedded art read from the stream head, then this online lookup by
 * title+artist. The lookup uses Apple's public iTunes Search API
 * (no key, documented) and only accepts a result whose title and
 * artist pass the same [LyricsMatch] validation as lyrics — a wrong
 * cover is worse than the placeholder. Results (and "none found",
 * for a week) are cached per song in [CoverArtStore].
 */
object CoverArtLookup {

    data class Candidate(val title: String, val artist: String, val artworkUrl: String)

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
                    .replace("60x60bb", "600x600bb")
            )
        }
        return candidates
            .map { candidate ->
                candidate to LyricsMatch.hitScore(
                    meta,
                    LyricsSearchHit(
                        sourceId = "cover",
                        title = candidate.title,
                        artist = candidate.artist
                    )
                )
            }
            .filter { it.second >= 0 }
            .maxByOrNull { it.second }
            ?.first
    }

    /** Fetches cover bytes for [meta], or null when none validates. */
    fun fetch(meta: TrackMetadata): ByteArray? {
        if (meta.title.isBlank()) return null
        val term = URLEncoder.encode(meta.searchQuery, StandardCharsets.UTF_8)
        val body = LyricsHttp.get(
            "https://itunes.apple.com/search?term=$term&entity=song&limit=8"
        ) ?: return null
        val candidate = bestCandidate(meta, body) ?: return null
        return download(candidate.artworkUrl)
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

    /** True when a recent lookup already found nothing for this song. */
    fun recentlyMissed(fileId: String): Boolean {
        val marker = File(dir, "${safe(fileId)}.none")
        return marker.isFile &&
            System.currentTimeMillis() - marker.lastModified() < MISS_TTL_MS
    }

    fun markMissed(fileId: String) {
        runCatching { File(dir, "${safe(fileId)}.none").writeText("") }
    }

    private companion object {
        const val MISS_TTL_MS = 7L * 24 * 60 * 60 * 1000
    }
}
