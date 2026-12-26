package com.drdisagree.teledrive.desktop.media.player.audio

import java.io.File
import java.util.Properties

/**
 * Local lyrics persistence (spec §7.2): fetched lyrics are cached
 * locally so replaying a track is instant; the per-song timing nudge
 * and the per-song source override are remembered per song; lyrics
 * the user syncs or edits in the built-in editor are kept as that
 * song's local lyrics and win over every network source.
 *
 * Plain files under the app's own data directory — no schema change,
 * nothing shared with Android. All reads are failure-tolerant: a
 * corrupt entry reads as "not stored", never as a crash.
 */
class LyricsStore(root: File) {

    private val dir = File(root, "lyrics").apply { mkdirs() }
    private val cacheDir = File(dir, "cache").apply { mkdirs() }
    private val propsFile = File(dir, "lyrics.properties")

    init {
        // One-time reset (2.1.3): before the identity fix, lyrics
        // fetched for one song could be cached under another
        // song's id, and a document with blank title/artist
        // passes validation for any song. Drop the pre-fix
        // fetched cache once; the user's own synced lyrics and
        // per-song settings are kept.
        val marker = File(cacheDir, ".identity-v2")
        if (!marker.isFile) {
            runCatching {
                cacheDir.listFiles()?.forEach { file ->
                    if (file.name.endsWith(".lrc") ||
                        file.name.endsWith(".none")
                    ) {
                        file.delete()
                    }
                }
                marker.writeText("2")
            }
        }
        // One-time reset (2.1.16, Android vc263 cache v4 parity):
        // selection now ranks by duration-gap bucket inside an
        // identity tier, unknown duration last. A wrong cut
        // fetched and cached under the old weighted ranking — and
        // the settled verdict that keeps revisits cache-only —
        // would otherwise be served forever. Drop the fetched
        // cache, negative markers and settled verdicts once so
        // each song refetches under the new rules; the user's own
        // local lyrics, source overrides, timing offsets and
        // source order are kept.
        // 2.1.19: duration outranks tier + 5 s synced gate. Cached
        // wrong cuts from before must revalidate, not serve.
        val selectionMarker = File(cacheDir, ".selection-v4")
        val legacyMarker = File(cacheDir, ".selection-v3")
        if (!selectionMarker.isFile || !legacyMarker.isFile) {
            runCatching {
                cacheDir.listFiles()?.forEach { file ->
                    if (file.name.endsWith(".lrc") ||
                        file.name.endsWith(".none")
                    ) {
                        file.delete()
                    }
                }
                mutateProps { properties ->
                    properties.stringPropertyNames()
                        .filter { it.startsWith("settled.") }
                        .forEach { properties.remove(it) }
                }
                selectionMarker.writeText("4")
                legacyMarker.writeText("3")
            }
        }
    }

    private fun safe(id: String): String = id.replace(Regex("[^A-Za-z0-9._-]"), "_")

    // -- The user's own synced/edited lyrics for a song. --

    fun loadLocal(fileId: String): LyricsDocument? =
        read(File(dir, "${safe(fileId)}.lrc"))?.let { LyricsParser.parse(it, LyricsSourceIds.LOCAL) }

    fun saveLocal(fileId: String, document: LyricsDocument) {
        write(File(dir, "${safe(fileId)}.lrc"), LyricsParser.toLrc(document))
    }

    fun saveLocalRaw(fileId: String, rawText: String) {
        write(File(dir, "${safe(fileId)}.lrc"), rawText)
    }

    fun localRaw(fileId: String): String? = read(File(dir, "${safe(fileId)}.lrc"))

    // -- Fetched-lyrics cache, per song per source. --

    fun loadCached(fileId: String, sourceId: String): LyricsDocument? =
        read(File(cacheDir, "${safe(fileId)}__${safe(sourceId)}.lrc"))
            ?.let { LyricsParser.parse(it, sourceId) }

    /** Drops a cached document — a wrong match must not stay cached. */
    fun evictCached(fileId: String, sourceId: String) {
        runCatching { File(cacheDir, "${safe(fileId)}__${safe(sourceId)}.lrc").delete() }
    }

    // -- Negative cache: "searched, found nothing", per song per
    //    source, keyed to the identity that was searched. A
    //    better identity (embedded tags arriving after a
    //    filename-only pass) is a new search; the retry path
    //    clears every marker for the song. --

    fun recentlyMissed(fileId: String, sourceId: String, identity: String): Boolean {
        val marker = File(cacheDir, "${safe(fileId)}__${safe(sourceId)}.none")
        if (!marker.isFile) return false
        if (System.currentTimeMillis() - marker.lastModified() >= MISS_TTL_MS) {
            return false
        }
        val recorded = read(marker).orEmpty()
        return recorded.isBlank() || recorded == identity
    }

    fun markMissed(fileId: String, sourceId: String, identity: String) {
        write(File(cacheDir, "${safe(fileId)}__${safe(sourceId)}.none"), identity)
    }

    fun clearMissed(fileId: String) {
        runCatching {
            cacheDir.listFiles()
                ?.filter {
                    it.name.startsWith("${safe(fileId)}__") &&
                        it.name.endsWith(".none")
                }
                ?.forEach { it.delete() }
        }
    }

    fun saveCached(fileId: String, document: LyricsDocument) {
        runCatching {
            File(
                cacheDir,
                "${safe(fileId)}__${safe(document.sourceId)}.none"
            ).delete()
        }
        write(
            File(cacheDir, "${safe(fileId)}__${safe(document.sourceId)}.lrc"),
            LyricsParser.toLrc(document)
        )
    }

    // -- Per-song memory: timing nudge + chosen source. --

    fun timingOffsetMs(fileId: String): Long =
        props().getProperty("offset.${safe(fileId)}")?.toLongOrNull() ?: 0L

    fun setTimingOffsetMs(fileId: String, offsetMs: Long) {
        mutateProps { it.setProperty("offset.${safe(fileId)}", offsetMs.toString()) }
    }

    /**
     * Versioned per-song source choice (2.1.19): a pick stored by
     * an older build carries no version and is demoted to a fresh
     * automatic search once, instead of silently serving a cut
     * the new duration gate would refuse. Re-picking in the
     * source picker stores the current version and sticks.
     */
    fun sourceOverride(fileId: String): String? {
        val properties = props()
        if (properties.getProperty("sourceVersion.${safe(fileId)}") !=
            CHOICE_VERSION
        ) {
            return null
        }
        return properties.getProperty("source.${safe(fileId)}")
            ?.takeIf { it.isNotBlank() }
    }

    fun setSourceOverride(fileId: String, sourceId: String?) {
        mutateProps {
            if (sourceId.isNullOrBlank()) {
                it.remove("source.${safe(fileId)}")
                it.remove("sourceVersion.${safe(fileId)}")
            } else {
                it.setProperty("source.${safe(fileId)}", sourceId)
                it.setProperty("sourceVersion.${safe(fileId)}", CHOICE_VERSION)
            }
        }
    }

    // -- Settled verdict per song (slice 5, D12/D43): what the
    //    search concluded, so a revisit answers from cache
    //    instead of re-searching. Manual retry clears it. --

    fun settledVerdict(fileId: String): LyricsSettledVerdict? {
        val raw = props().getProperty("settled.${safe(fileId)}")
            ?.takeIf { it.isNotBlank() } ?: return null
        val parts = raw.split(';', limit = 3)
        if (parts.size < 3) return null
        val kind = runCatching {
            LyricsSettledVerdict.Kind.valueOf(parts[0])
        }.getOrNull() ?: return null
        return LyricsSettledVerdict(
            kind = kind,
            identity = parts[2],
            upgradeUsed = parts[1] == "1"
        )
    }

    fun setSettledVerdict(fileId: String, verdict: LyricsSettledVerdict) {
        mutateProps {
            it.setProperty(
                "settled.${safe(fileId)}",
                "${verdict.kind.name};" +
                    (if (verdict.upgradeUsed) "1" else "0") +
                    ";${verdict.identity}"
            )
        }
    }

    fun clearSettledVerdict(fileId: String) {
        mutateProps { it.remove("settled.${safe(fileId)}") }
    }

    fun isInstrumental(fileId: String): Boolean =
        props().getProperty("instrumental.${safe(fileId)}") == "true"

    fun setInstrumental(fileId: String, instrumental: Boolean) {
        mutateProps { it.setProperty("instrumental.${safe(fileId)}", instrumental.toString()) }
    }

    // -- Global lyrics settings: source order, disabled sources,
    //    word-by-word preference. --

    fun sourceOrder(): List<String> {
        val stored = props().getProperty("order")
            ?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
            .orEmpty()
        val known = LyricsSourceIds.DEFAULT_ORDER
        // Stored order first (known ids only); a source the
        // stored order predates is inserted at its default
        // position, not appended last (2.1.25: Better Lyrics
        // must not land behind every old source for existing
        // installs).
        val merged = stored.filter { it in known }.toMutableList()
        for ((index, sourceId) in known.withIndex()) {
            if (sourceId !in merged) {
                merged.add(index.coerceAtMost(merged.size), sourceId)
            }
        }
        return merged.distinct()
    }

    fun setSourceOrder(order: List<String>) {
        mutateProps { it.setProperty("order", order.joinToString(",")) }
    }

    fun disabledSources(): Set<String> =
        props().getProperty("disabled")?.split(',')?.map { it.trim() }
            ?.filter { it.isNotEmpty() }?.toSet().orEmpty()

    fun setSourceEnabled(sourceId: String, enabled: Boolean) {
        val current = disabledSources().toMutableSet()
        if (enabled) current.remove(sourceId) else current.add(sourceId)
        mutateProps { it.setProperty("disabled", current.joinToString(",")) }
    }

    fun preferWordByWord(): Boolean = props().getProperty("preferWord") != "false"

    fun setPreferWordByWord(prefer: Boolean) {
        mutateProps { it.setProperty("preferWord", prefer.toString()) }
    }

    // -- Plumbing. --

    private fun read(file: File): String? =
        runCatching { if (file.exists()) file.readText(Charsets.UTF_8) else null }.getOrNull()
            ?.takeIf { it.isNotBlank() }

    private fun write(file: File, text: String) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(text, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(text, Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    private companion object {
        const val CHOICE_VERSION = "2"
        const val MISS_TTL_MS = 7L * 24 * 60 * 60 * 1000
    }

    @Synchronized
    private fun props(): Properties {
        val properties = Properties()
        if (propsFile.exists()) {
            runCatching { propsFile.inputStream().use { properties.load(it) } }
        }
        return properties
    }

    @Synchronized
    private fun mutateProps(block: (Properties) -> Unit) {
        val properties = props()
        block(properties)
        runCatching {
            propsFile.outputStream().use { properties.store(it, "teledrive lyrics") }
        }
    }
}

/** The source registry (spec §7.2's eight transferable sources plus the
 *  local file). YouTube Music's own source is excluded by the spec. */
object LyricsSourceIds {
    const val LOCAL = "local"
    const val BETTER_LYRICS = "betterlyrics"
    const val LIMUSIC = "limusic"
    const val UNISON = "unison"
    const val LYRICS_PLUS = "lyricsplus"
    const val LRC_RED = "lrcred"
    const val LRCLIB = "lrclib"
    const val NETEASE = "netease"
    const val QQ = "qq"
    const val KUGOU = "kugou"

    // ytm-rs chain (2.1.25): Better Lyrics (its unified API
    // fronts BinLyrics/binimum + QQ/Kugou providers), Unison,
    // LyricsPlus, QQ, LRCLIB, then Netease/Kugou. YouTube
    // Music's own source needs a video id Telegram files do
    // not have — named limit, never faked.
    val DEFAULT_ORDER: List<String> = listOf(
        BETTER_LYRICS, UNISON, LYRICS_PLUS, QQ, LRCLIB,
        NETEASE, KUGOU, LIMUSIC, LRC_RED
    )

    val LABELS: Map<String, String> = mapOf(
        LOCAL to "Your synced lyrics",
        BETTER_LYRICS to "Better Lyrics",
        LIMUSIC to "Limusic Lyrics",
        UNISON to "Unison",
        LYRICS_PLUS to "LyricsPlus",
        LRC_RED to "Lrc.Red",
        LRCLIB to "LRCLIB",
        NETEASE to "Netease",
        QQ to "QQ Music",
        KUGOU to "Kugou"
    )

    fun label(sourceId: String): String = LABELS[sourceId] ?: sourceId
}
