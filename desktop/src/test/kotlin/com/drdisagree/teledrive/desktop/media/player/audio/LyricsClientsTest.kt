package com.drdisagree.teledrive.desktop.media.player.audio

import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsClientsTest {

    @Test
    fun `netease YRC parses word timings`() {
        val doc = NeteaseClient().parseYrc(
            "[10000,2000](10000,500,0)Hello (10500,700,0)world\n" +
                    "[13000,1000](13000,400,0)Next"
        )
        assertEquals(LyricsKind.WORD, doc.kind)
        assertEquals(2, doc.lines.size)
        assertEquals(listOf("Hello ", "world"), doc.lines[0].words.map { it.text })
        assertEquals(10_500L, doc.lines[0].words[1].startMs)
        assertEquals(11_200L, doc.lines[0].words[1].endMs)
    }

    @Test
    fun `qq entity decoding handles named and numeric entities`() {
        val qq = QqClient()
        assertEquals("[00:01.00]a & b", qq.decodeEntities("[00&#58;01.00]a &amp; b"))
        assertEquals("it's", qq.decodeEntities("it&apos;s"))
    }

    private class FakeClient(
        override val sourceId: String,
        private val raw: String?
    ) : LyricsClient {
        override suspend fun fetch(meta: TrackMetadata): LyricsDocument? =
            raw?.let { LyricsParser.parse(it, sourceId) }
    }

    @Test
    fun `service caches, applies the selector, and honours the override`() = runBlocking {
        val store = LyricsStore(Files.createTempDirectory("lyrics-service-test").toFile())
        val service = LyricsService(
            store = store,
            clients = mapOf(
                LyricsSourceIds.LRCLIB to FakeClient(LyricsSourceIds.LRCLIB, "plain only"),
                LyricsSourceIds.NETEASE to FakeClient(LyricsSourceIds.NETEASE, "[00:01.00]synced line")
            )
        )
        val meta = TrackMetadata(title = "Song", artist = "Artist")
        val resolution = service.resolve("file1", meta)
        // Synced from the lower-ranked source beats plain from the higher.
        assertEquals(LyricsSourceIds.NETEASE, resolution.document?.sourceId)
        assertEquals(
            LyricsSourceStatus.FOUND,
            resolution.statuses[LyricsSourceIds.NETEASE]
        )
        // The unavailable sources are reported, not hidden.
        assertEquals(
            LyricsSourceStatus.UNAVAILABLE,
            resolution.statuses[LyricsSourceIds.LIMUSIC]
        )

        store.setSourceOverride("file1", LyricsSourceIds.LRCLIB)
        val overridden = service.resolve("file1", meta)
        assertEquals(LyricsSourceIds.LRCLIB, overridden.document?.sourceId)

        // The user's own lyrics beat everything.
        store.saveLocal("file1", LyricsParser.parse("[00:03.00]mine", LyricsSourceIds.LOCAL))
        val local = service.resolve("file1", meta)
        assertEquals(LyricsSourceIds.LOCAL, local.document?.sourceId)
        assertNull(service.fetchHit(LyricsSearchHit(sourceId = "nope", title = "", artist = "")))
        assertTrue(true)
    }

    private class CountingClient(
        override val sourceId: String,
        private val raw: String?
    ) : LyricsClient {
        var fetches = 0
        override suspend fun fetch(meta: TrackMetadata): LyricsDocument? {
            fetches++
            return raw?.let { LyricsParser.parse(it, sourceId) }
        }
    }

    @Test
    fun `a miss is negative-cached per identity and force retry searches again`() =
        runBlocking {
            val store = LyricsStore(
                Files.createTempDirectory("lyrics-miss-test").toFile()
            )
            val client = CountingClient(LyricsSourceIds.LRCLIB, null)
            val service = LyricsService(
                store = store,
                clients = mapOf(LyricsSourceIds.LRCLIB to client)
            )
            val meta = TrackMetadata(title = "Dreamer", artist = "")
            val progress = mutableListOf<String>()
            val first = service.resolve("file9", meta) { progress += it }
            assertNull(first.document)
            assertEquals(1, client.fetches)
            assertEquals(listOf(LyricsSourceIds.LRCLIB), progress)

            // Same identity: answered from the negative cache,
            // no second network search on replay.
            service.resolve("file9", meta)
            assertEquals(1, client.fetches)

            // Embedded tags arrive: a better identity is a new
            // search, not a remembered miss.
            service.resolve(
                "file9", TrackMetadata(title = "Dreamer", artist = "Someone")
            )
            assertEquals(2, client.fetches)

            // The player's "Search again" forces a fresh search.
            service.resolve("file9", meta, forceRetry = true)
            assertEquals(3, client.fetches)
        }
}
