package com.drdisagree.teledrive.desktop.media.player.audio

import com.drdisagree.teledrive.core.common.SafeLog
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.16 never-repeat gate row (lyrics sync regression, PC parity
 * with Android vc263): duration closeness beats identity/quality
 * bonuses inside an identity tier, unknown duration ranks last,
 * the fetch walk never truncates away the duration-correct hit,
 * the user's own local lyrics win over online, a selection-rule
 * change orphans the fetched cache once, and the active-line
 * clock switches exactly on the line timestamps at offset 0.
 */
class LyricsSync2116Test {

    private val meta = TrackMetadata(
        title = "Song", artist = "Artist", durationMs = 269_000L
    )

    private fun hit(ref: String, durationMs: Long, artist: String = "Artist") =
        LyricsSearchHit("lrclib", "Song", artist, durationMs = durationMs, ref = ref)

    @Test
    fun `known duration gap beats clean unknown duration in hit ranking`() {
        val unknown = hit("unknown", 0L)
        val wrongCut = hit("wrong-cut", 278_000L)
        val correct = hit("correct", 269_000L)
        val ranked = LyricsMatch.rankHits(meta, listOf(unknown, wrongCut, correct))
        assertEquals(listOf("correct", "wrong-cut", "unknown"), ranked.map { it.ref })
    }

    @Test
    fun `fetch walk returns exact cut not unknown duration first hit`() = runBlocking {
        val client = object : LyricsClient {
            override val sourceId: String = LyricsSourceIds.LRCLIB
            override suspend fun fetch(meta: TrackMetadata): LyricsDocument? = null
            override suspend fun fetchHit(hit: LyricsSearchHit): LyricsDocument =
                LyricsParser.parse(
                    "[00:10.00]First line\n[00:14.00]Second line",
                    sourceId
                )
        }
        val document = client.fetchBestMatch(
            meta,
            listOf(hit("unknown", 0L), hit("correct", 269_000L))
        )
        assertNotNull(document)
        assertEquals(269_000L, document!!.declaredLengthMs)
    }

    @Test
    fun `fetch walk considers duration correct hit ranked fourth by identity`() =
        runBlocking {
            val hits = listOf(
                hit("wrong1", 278_000L),
                hit("wrong2", 278_000L),
                hit("wrong3", 278_000L),
                hit("correct", 269_000L, artist = "")
            )
            assertEquals(4, LyricsMatch.rankHits(meta, hits).size)
            val client = object : LyricsClient {
                override val sourceId: String = LyricsSourceIds.LRCLIB
                override suspend fun fetch(meta: TrackMetadata): LyricsDocument? = null
                override suspend fun fetchHit(hit: LyricsSearchHit): LyricsDocument =
                    LyricsParser.parse(
                        "[00:10.00]First line\n[00:14.00]Second line",
                        sourceId
                    )
            }
            val document = client.fetchBestMatch(meta, hits)
            assertEquals(269_000L, document!!.declaredLengthMs)
        }

    @Test
    fun `selector puts known gap before unknown duration`() {
        val unknownWord = LyricsParser.parse(
            "[00:10.00]<00:10.00>word", LyricsSourceIds.UNISON
        )
        val knownGapLine = LyricsParser.parse(
            "[00:16.00]line", LyricsSourceIds.LRCLIB
        ).copy(declaredLengthMs = 278_000L)
        assertEquals(
            knownGapLine,
            LyricsSelector.choose(
                listOf(unknownWord, knownGapLine),
                preferWord = true, meta = meta
            )
        )
        val exactPlain = LyricsParser.parse(
            "plain line one\nplain line two", LyricsSourceIds.LRCLIB
        ).copy(declaredLengthMs = 269_000L)
        // 2.1.25 synced-first: exact-duration plain no longer
        // beats a validated word-synced cut (always-plain
        // root cause); gap ranks synced cuts only.
        assertEquals(
            unknownWord,
            LyricsSelector.choose(
                listOf(unknownWord, exactPlain),
                preferWord = true, meta = meta
            )
        )
    }

    @Test
    fun `local repeated chorus lyrics win over online`() = runBlocking {
        val root = Files.createTempDirectory("lyrics-sync-2116").toFile()
        val store = LyricsStore(root)
        val chorus = (0 until 16).joinToString("\n") { index ->
            "[00:%02d.00]%s".format(10 + index * 2, if (index % 2 == 0) "Chorus A" else "Chorus B")
        }
        store.saveLocalRaw("song1", chorus)
        var fetches = 0
        val client = object : LyricsClient {
            override val sourceId: String = LyricsSourceIds.LRCLIB
            override suspend fun fetch(meta: TrackMetadata): LyricsDocument {
                fetches++
                return LyricsParser.parse("[00:16.00]Online line", sourceId)
            }
        }
        val resolution = LyricsService(
            store, mapOf(LyricsSourceIds.LRCLIB to client)
        ).resolve("song1", meta)
        assertEquals(0, fetches)
        assertEquals(LyricsSourceIds.LOCAL, resolution.document!!.sourceId)
    }

    @Test
    fun `selection change orphans fetched cache once and keeps local lyrics`() {
        val root = Files.createTempDirectory("lyrics-sync-2116-cache").toFile()
        val first = LyricsStore(root)
        val fetched = LyricsParser.parse(
            "[ti:Song]\n[ar:Artist]\n[length:04:38]\n[00:16.00]Wrong cut line",
            LyricsSourceIds.LRCLIB
        )
        first.saveCached("song1", fetched)
        first.saveLocalRaw("song1", "[00:10.00]My own line")
        first.setSourceOverride("song1", LyricsSourceIds.LRCLIB)
        first.setSettledVerdict(
            "song1",
            LyricsSettledVerdict(
                LyricsSettledVerdict.Kind.SYNCED, "song|artist|269", false
            )
        )
        // Simulate the pre-2.1.16 store: no selection-version marker.
        File(root, "lyrics/cache/.selection-v3").delete()
        val upgraded = LyricsStore(root)
        assertNull(
            "fetched wrong-cut cache must refetch once",
            upgraded.loadCached("song1", LyricsSourceIds.LRCLIB)
        )
        assertNull(upgraded.settledVerdict("song1"))
        assertNotNull("user's own lyrics are kept", upgraded.loadLocal("song1"))
        assertEquals(LyricsSourceIds.LRCLIB, upgraded.sourceOverride("song1"))
        // Second open: the reset is one-time, new cache survives.
        upgraded.saveCached("song1", fetched)
        assertNotNull(LyricsStore(root).loadCached("song1", LyricsSourceIds.LRCLIB))
    }

    @Test
    fun `found log carries source identity durations gap and first line`() =
        runBlocking {
            val root = Files.createTempDirectory("lyrics-sync-2116-log").toFile()
            val store = LyricsStore(root)
            val client = object : LyricsClient {
                override val sourceId: String = LyricsSourceIds.LRCLIB
                override suspend fun fetch(meta: TrackMetadata): LyricsDocument =
                    LyricsParser.parse(
                        "[ti:Song]\n[ar:Artist]\n[length:04:29]\n" +
                            "[00:10.00]First line\n[00:14.00]Second line",
                        sourceId
                    )
            }
            val messages = mutableListOf<String>()
            SafeLog.sink = { _, _, message, _ -> messages += message }
            try {
                val resolution = LyricsService(
                    store, mapOf(LyricsSourceIds.LRCLIB to client)
                ).resolve("song1", meta)
                assertNotNull(resolution.document)
            } finally {
                SafeLog.sink = null
            }
            assertTrue(
                "Found log line missing: $messages",
                messages.any { message ->
                    message.contains("outcome=Found") &&
                        message.contains("source=lrclib") &&
                        message.contains("matched='Song'") &&
                        message.contains("candidateDurationMs=269000") &&
                        message.contains("queryDurationMs=269000") &&
                        message.contains("gapMs=0") &&
                        message.contains("firstLineMs=10000")
                }
            )
        }

    @Test
    fun `active line switches exactly on timestamps at offset zero`() {
        val document = LyricsParser.parse(
            "[00:10.00]First\n[00:14.00]Second\n[00:18.00]Third",
            LyricsSourceIds.LRCLIB
        )
        var positionMs = 0L
        while (positionMs <= 20_000L) {
            val expected = when {
                positionMs < 10_000L -> -1
                positionMs < 14_000L -> 0
                positionMs < 18_000L -> 1
                else -> 2
            }
            assertEquals(
                "position ${positionMs}ms",
                expected,
                document.activeLineIndex(positionMs, offsetMs = 0L)
            )
            positionMs += 250L
        }
    }
}
