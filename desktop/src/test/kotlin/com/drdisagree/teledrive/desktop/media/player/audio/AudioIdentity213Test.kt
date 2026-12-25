package com.drdisagree.teledrive.desktop.media.player.audio

import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 2.1.3 audio slice: the art/title/lyrics mismatch chaos.
 * One song identity (queue + current index + generation) is the
 * source of truth; stale async work for an older generation is
 * discarded; a surface remount or a folder refresh never resets
 * the playing song; lyrics stop at the first synced hit and a
 * cached document is authoritative.
 */
class AudioIdentity213Test {

    private fun item(id: String) = AudioQueueItem(id, "$id.mp3", 180_000L)

    // -- Reconcile: what a (re)mounted player surface may do. --

    @Test
    fun `remount with same opened song keeps the song next moved to`() {
        // Opened A, pressed next to B, surface remounts (or the
        // Lyrics tab recomposes) still carrying opened=A: keep B.
        val decision = AudioQueueReconcile.decide(
            sessionQueueIds = listOf("a", "b", "c"),
            sessionCurrentId = "b",
            lastOpenedId = "a",
            incomingQueueIds = listOf("a", "b", "c"),
            openedId = "a",
            startIndex = 0
        )
        assertEquals(AudioQueueReconcile.Decision.KeepCurrent, decision)
    }

    @Test
    fun `folder refresh under the playing song keeps it and remaps`() {
        val decision = AudioQueueReconcile.decide(
            sessionQueueIds = listOf("a", "b", "c"),
            sessionCurrentId = "b",
            lastOpenedId = "a",
            incomingQueueIds = listOf("x", "a", "b", "c"),
            openedId = "a",
            startIndex = 1
        )
        assertEquals(
            AudioQueueReconcile.Decision.KeepCurrentWithQueue(2),
            decision
        )
    }

    @Test
    fun `clicking a different song starts that song`() {
        val decision = AudioQueueReconcile.decide(
            sessionQueueIds = listOf("a", "b", "c"),
            sessionCurrentId = "b",
            lastOpenedId = "a",
            incomingQueueIds = listOf("a", "b", "c"),
            openedId = "c",
            startIndex = 2
        )
        assertEquals(AudioQueueReconcile.Decision.StartAt(2), decision)
    }

    @Test
    fun `expanding the mini player on the playing song keeps it`() {
        val decision = AudioQueueReconcile.decide(
            sessionQueueIds = listOf("a", "b"),
            sessionCurrentId = "b",
            lastOpenedId = "a",
            incomingQueueIds = listOf("a", "b"),
            openedId = "b",
            startIndex = 1
        )
        assertEquals(AudioQueueReconcile.Decision.KeepCurrent, decision)
    }

    @Test
    fun `no session starts at the opened song`() {
        val decision = AudioQueueReconcile.decide(
            sessionQueueIds = emptyList(),
            sessionCurrentId = null,
            lastOpenedId = null,
            incomingQueueIds = listOf("a", "b"),
            openedId = "b",
            startIndex = 1
        )
        assertEquals(AudioQueueReconcile.Decision.StartAt(1), decision)
    }

    // -- Generation token: stale async results are discarded. --

    @Test
    fun `token from an older generation or another song is stale`() {
        assertTrue(SongToken(3, "b").isCurrent(3, "b"))
        assertFalse(SongToken(2, "b").isCurrent(3, "b"))
        assertFalse(SongToken(3, "a").isCurrent(3, "b"))
        assertFalse(SongToken(3, "b").isCurrent(3, null))
    }

    @Test
    fun `engine tags only belong when the engine loaded this song`() {
        assertTrue(EngineIdentity.tagsBelong("b", "b"))
        assertFalse(EngineIdentity.tagsBelong("a", "b"))
        assertFalse(EngineIdentity.tagsBelong(null, "b"))
        // Duration/position of the previous song must not dress
        // the new song: fall back to the queue item's duration.
        assertEquals(
            180_000L,
            EngineIdentity.displayDurationMs(
                engineFileId = "a", currentFileId = "b",
                engineDurationMs = 240_000L, queueDurationMs = 180_000L
            )
        )
        assertEquals(
            240_000L,
            EngineIdentity.displayDurationMs(
                engineFileId = "b", currentFileId = "b",
                engineDurationMs = 240_000L, queueDurationMs = 180_000L
            )
        )
    }

    // -- Service identity transitions (no engine: state only). --

    @Test
    fun `next previous and jump move identity and generation together`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(listOf(item("a"), item("b"), item("c")), 0)
        val g0 = service.session.value.generation
        assertEquals("a", service.session.value.currentItem?.fileId)

        service.next()
        assertEquals("b", service.session.value.currentItem?.fileId)
        assertEquals(1, service.session.value.currentIndex)
        assertTrue(service.session.value.generation > g0)

        service.previous()
        assertEquals("a", service.session.value.currentItem?.fileId)

        service.jumpTo(2)
        assertEquals("c", service.session.value.currentItem?.fileId)
        assertEquals(2, service.session.value.currentIndex)
    }

    @Test
    fun `ensureQueue after next does not reset to the opened song`() {
        val service = AudioPlaybackService(engineFactory = { null })
        val queue = listOf(item("a"), item("b"), item("c"))
        service.ensureQueue(queue, startIndex = 0, openedFileId = "a")
        service.next()
        assertEquals("b", service.session.value.currentItem?.fileId)
        val generation = service.session.value.generation
        // Lyrics-tab click / remount / recomposition with the
        // originally opened song: the playing song must not move.
        service.ensureQueue(queue, startIndex = 0, openedFileId = "a")
        assertEquals("b", service.session.value.currentItem?.fileId)
        assertEquals(generation, service.session.value.generation)
        // Folder gained a song at the front: still b, index remapped.
        service.ensureQueue(
            listOf(item("x")) + queue, startIndex = 1, openedFileId = "a"
        )
        assertEquals("b", service.session.value.currentItem?.fileId)
        assertEquals(2, service.session.value.currentIndex)
        // Clicking song c in the list is an explicit open: it plays.
        service.ensureQueue(queue, startIndex = 2, openedFileId = "c")
        assertEquals("c", service.session.value.currentItem?.fileId)
    }

    // -- Lyrics: bounded search, cache authoritative, never lost. --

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
    fun `synced hit wins the race and cache answers the replay`() =
        runBlocking {
            val store = LyricsStore(
                Files.createTempDirectory("lyrics-213-stop").toFile()
            )
            val first = CountingClient(
                LyricsSourceIds.LRCLIB,
                "[ti:Song]\n[ar:Artist]\n[length:03:00]\n[00:01.00]synced line"
            )
            val later = CountingClient(
                LyricsSourceIds.QQ, "[00:02.00]also synced"
            )
            val service = LyricsService(
                store,
                mapOf(
                    LyricsSourceIds.LRCLIB to first,
                    LyricsSourceIds.QQ to later
                )
            )
            val meta = TrackMetadata(
                title = "Song", artist = "Artist", durationMs = 180_000L
            )
            val resolution = service.resolve("file1", meta)
            assertEquals(LyricsSourceIds.LRCLIB, resolution.document?.sourceId)
            // 2.1.24 point 7: sources race in parallel, so a
            // later source may already have been asked; the
            // first synced cut still wins.
            assertTrue(later.fetches <= 1)
            val laterAfterRace = later.fetches

            // Replay: cache is authoritative, zero network.
            val replay = service.resolve("file1", meta)
            assertEquals(LyricsSourceIds.LRCLIB, replay.document?.sourceId)
            assertEquals(1, first.fetches)
            assertEquals(laterAfterRace, later.fetches)
        }

    @Test
    fun `cached synced lyrics are never evicted by a stale search`() =
        runBlocking {
            val store = LyricsStore(
                Files.createTempDirectory("lyrics-213-cache").toFile()
            )
            store.saveCached(
                "file1",
                LyricsParser.parse(
                    "[ti:Song]\n[ar:Artist]\n[00:01.00]synced line",
                    LyricsSourceIds.LRCLIB
                )
            )
            val client = CountingClient(LyricsSourceIds.LRCLIB, null)
            val service = LyricsService(
                store, mapOf(LyricsSourceIds.LRCLIB to client)
            )
            val resolution = service.resolve(
                "file1", TrackMetadata(title = "Song", artist = "Artist")
            )
            assertEquals(LyricsSourceIds.LRCLIB, resolution.document?.sourceId)
            assertEquals("cache hit means no fetch", 0, client.fetches)
        }

    @Test
    fun `a cancelled resolve does not keep searching or mark misses`() =
        runBlocking {
            val store = LyricsStore(
                Files.createTempDirectory("lyrics-213-cancel").toFile()
            )
            var secondFetches = 0
            val slow = object : LyricsClient {
                override val sourceId: String = LyricsSourceIds.LRCLIB
                override suspend fun fetch(
                    meta: TrackMetadata
                ): LyricsDocument? {
                    delay(5_000)
                    return null
                }
            }
            val second = object : LyricsClient {
                override val sourceId: String = LyricsSourceIds.QQ
                override suspend fun fetch(
                    meta: TrackMetadata
                ): LyricsDocument? {
                    secondFetches++
                    return null
                }
            }
            val service = LyricsService(
                store,
                mapOf(
                    LyricsSourceIds.LRCLIB to slow,
                    LyricsSourceIds.QQ to second
                )
            )
            val meta = TrackMetadata(title = "Song", artist = "Artist")
            val job = async { service.resolve("file1", meta) }
            delay(100)
            job.cancel()
            try {
                job.await()
                fail("cancelled resolve must throw CancellationException")
            } catch (expected: CancellationException) {
                // expected
            }
            // 2.1.24 race: the second source starts in
            // parallel; cancellation still stops the resolve
            // and marks no misses.
            assertTrue(secondFetches <= 1)
            assertFalse(
                "cancelled search must not negative-cache",
                store.recentlyMissed(
                    "file1", LyricsSourceIds.LRCLIB, "song|artist|0"
                )
            )
        }

    @Test
    fun `found lyrics are never replaced by nothing or by plain`() {
        val synced = LyricsParser.parse(
            "[00:01.00]synced", LyricsSourceIds.LRCLIB
        )
        val plain = LyricsParser.parse("plain only", LyricsSourceIds.QQ)
        assertEquals(synced, LyricsDocumentMerge.keepBest(synced, null))
        assertEquals(synced, LyricsDocumentMerge.keepBest(synced, plain))
        assertEquals(synced, LyricsDocumentMerge.keepBest(plain, synced))
        assertEquals(plain, LyricsDocumentMerge.keepBest(null, plain))
        assertNull(LyricsDocumentMerge.keepBest(null, null))
        // Once synced lyrics are showing, no re-search on a
        // metadata refinement; plain may be upgraded once per
        // new identity; Search again always searches.
        assertFalse(
            LyricsDocumentMerge.shouldSearch(
                existing = synced, searchedIdentities = setOf("a"),
                identity = "b", forceRetry = false
            )
        )
        assertTrue(
            LyricsDocumentMerge.shouldSearch(
                existing = plain, searchedIdentities = setOf("a"),
                identity = "b", forceRetry = false
            )
        )
        assertFalse(
            LyricsDocumentMerge.shouldSearch(
                existing = plain, searchedIdentities = setOf("a", "b"),
                identity = "b", forceRetry = false
            )
        )
        assertTrue(
            LyricsDocumentMerge.shouldSearch(
                existing = synced, searchedIdentities = setOf("a"),
                identity = "a", forceRetry = true
            )
        )
    }
}
