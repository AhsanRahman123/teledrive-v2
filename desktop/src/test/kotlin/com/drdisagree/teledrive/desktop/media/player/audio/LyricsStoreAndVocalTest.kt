package com.drdisagree.teledrive.desktop.media.player.audio

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsStoreTest {

    private fun store(): LyricsStore =
        LyricsStore(Files.createTempDirectory("lyrics-store-test").toFile())

    @Test
    fun `per-song nudge and source override are remembered`() {
        val store = store()
        assertEquals(0L, store.timingOffsetMs("file1"))
        store.setTimingOffsetMs("file1", -350)
        assertEquals(-350L, store.timingOffsetMs("file1"))
        assertEquals(0L, store.timingOffsetMs("file2"))

        assertNull(store.sourceOverride("file1"))
        store.setSourceOverride("file1", LyricsSourceIds.NETEASE)
        assertEquals(LyricsSourceIds.NETEASE, store.sourceOverride("file1"))
        store.setSourceOverride("file1", null)
        assertNull(store.sourceOverride("file1"))
    }

    @Test
    fun `local lyrics win and cache is per source`() {
        val store = store()
        val local = LyricsParser.parse("[00:01.00]Mine", LyricsSourceIds.LOCAL)
        store.saveLocal("file1", local)
        assertEquals("Mine", store.loadLocal("file1")?.lines?.single()?.text)

        val fetched = LyricsParser.parse("[00:02.00]Theirs", LyricsSourceIds.LRCLIB)
        store.saveCached("file1", fetched)
        assertEquals("Theirs", store.loadCached("file1", LyricsSourceIds.LRCLIB)?.lines?.single()?.text)
        assertNull(store.loadCached("file1", LyricsSourceIds.QQ))
        assertNull(store.loadLocal("missing"))
    }

    @Test
    fun `source order keeps stored order and appends new sources`() {
        val store = store()
        store.setSourceOrder(listOf(LyricsSourceIds.LRCLIB, LyricsSourceIds.UNISON))
        val order = store.sourceOrder()
        assertEquals(LyricsSourceIds.LRCLIB, order.first())
        assertEquals(LyricsSourceIds.UNISON, order[1])
        assertTrue(order.containsAll(LyricsSourceIds.DEFAULT_ORDER))
        store.setSourceEnabled(LyricsSourceIds.QQ, false)
        assertTrue(LyricsSourceIds.QQ in store.disabledSources())
        store.setSourceEnabled(LyricsSourceIds.QQ, true)
        assertTrue(LyricsSourceIds.QQ !in store.disabledSources())
    }
}

class VocalRemovalTest {

    @Test
    fun `planner prepares current plus next two only`() {
        val ids = listOf("a", "b", "c", "d", "e")
        assertEquals(listOf("b", "c", "d"), VocalPreparationPlanner.plan(ids, 1))
        assertEquals(listOf("d", "e"), VocalPreparationPlanner.plan(ids, 3))
        assertEquals(emptyList<String>(), VocalPreparationPlanner.plan(ids, 9))
        assertEquals(emptyList<String>(), VocalPreparationPlanner.plan(emptyList(), 0))
    }

    @Test
    fun `cache evicts least recently used first and respects the cap`() {
        val dir = Files.createTempDirectory("vocal-cache-test").toFile()
        val cache = VocalCache(dir, capBytes = 250)
        val old = cache.fileFor("old.bin").apply { writeBytes(ByteArray(120)); setLastModified(1_000) }
        val mid = cache.fileFor("mid.bin").apply { writeBytes(ByteArray(120)); setLastModified(2_000) }
        cache.fileFor("new.bin").apply { writeBytes(ByteArray(120)); setLastModified(3_000) }
        val removed = cache.evictIfNeeded()
        assertEquals(listOf(old), removed)
        assertTrue(cache.totalBytes() <= 250)
        assertTrue(mid.exists())
    }

    @Test
    fun `downloader copies a file url with progress`() {
        val dir = Files.createTempDirectory("model-dl-test").toFile()
        val source = File(dir, "model.onnx").apply { writeBytes(ByteArray(10_000) { 7 }) }
        val dest = File(dir, "out/model.onnx")
        var lastProgress = -1L
        val ok = ModelDownloader.download(source.toURI().toString(), dest) { downloaded, _ ->
            lastProgress = downloaded
        }
        assertTrue(ok)
        assertEquals(10_000L, dest.length())
        assertEquals(10_000L, lastProgress)
    }

    @Test
    fun `jobs end unavailable when no model package is published`() {
        val dir = Files.createTempDirectory("vocal-jobs-test").toFile()
        val service = VocalRemovalService(
            cache = VocalCache(File(dir, "cache"), capBytes = 1_000_000),
            modelsDir = File(dir, "models")
        )
        service.prepare(listOf("a" to "Song A", "b" to "Song B", "c" to "Song C"), 0, VocalTier.BALANCED)
        assertEquals(VocalJobState.UNAVAILABLE, service.jobFor("a")?.state)
        assertEquals(VocalJobState.UNAVAILABLE, service.jobFor("c")?.state)
        assertNull(service.jobFor("missing"))
    }
}
