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
    fun `source order keeps stored order and inserts new sources at default place`() {
        val store = store()
        store.setSourceOrder(listOf(LyricsSourceIds.LRCLIB, LyricsSourceIds.UNISON))
        val order = store.sourceOrder()
        // 2.1.25: Better Lyrics inserts at its default head
        // position; stored relative order is preserved.
        assertEquals(LyricsSourceIds.BETTER_LYRICS, order.first())
        assertTrue(
            order.indexOf(LyricsSourceIds.LRCLIB) <
                order.indexOf(LyricsSourceIds.UNISON)
        )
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
    fun `jobs fail honestly when the song is not downloaded on this PC`() {
        val dir = Files.createTempDirectory("vocal-jobs-test").toFile()
        val service = VocalRemovalService(
            cache = VocalCache(File(dir, "cache"), capBytes = 1_000_000),
            modelsDir = File(dir, "models")
        )
        service.prepare(listOf("a" to "Song A", "b" to "Song B", "c" to "Song C"), 0, VocalTier.BALANCED)
        assertEquals(VocalJobState.FAILED, service.jobFor("a")?.state)
        assertEquals(VocalJobState.FAILED, service.jobFor("c")?.state)
        assertTrue(service.jobFor("a")!!.message.contains("Not downloaded on this PC"))
        assertNull(service.jobFor("missing"))
    }

    private fun sha256Hex(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun awaitState(
        service: VocalRemovalService, fileId: String,
        state: VocalJobState, timeoutMs: Long = 20_000
    ): VocalJob {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val job = service.jobFor(fileId)
            if (job?.state == state) return job
            Thread.sleep(25)
        }
        return service.jobFor(fileId) ?: error("no job for $fileId")
    }

    /** A service whose model store trusts a dummy model file and
     *  whose separator is a tiny-config identity model — the whole
     *  job flow without the 64 MB download or the real runtime. */
    private fun flowService(
        dir: File,
        factory: (File, VocalTier) -> MdxSeparator?
    ): Pair<VocalRemovalService, File> {
        val modelsDir = File(dir, "models")
        val dummy = File(modelsDir, VocalTier.BALANCED.modelFileName).apply {
            parentFile.mkdirs()
            writeBytes(ByteArray(2048) { 3 })
        }
        val store = VocalModelStore(modelsDir, expectedSha256 = { sha256Hex(dummy) })
        val song = File(dir, "song.wav")
        val frames = 44100
        WavAudio.write(
            song,
            StereoPcm(
                44100,
                FloatArray(frames) { kotlin.math.sin(it * 0.05).toFloat() * 0.4f },
                FloatArray(frames) { kotlin.math.sin(it * 0.05).toFloat() * 0.3f }
            )
        )
        val service = VocalRemovalService(
            cache = VocalCache(File(dir, "cache"), capBytes = 100_000_000),
            modelsDir = modelsDir,
            modelStore = store,
            separatorFactory = factory
        )
        service.localFileResolver = { id -> if (id == "a") song else null }
        return service to song
    }

    @Test
    fun `prepare separates a downloaded song end to end`() {
        val dir = Files.createTempDirectory("vocal-flow-test").toFile()
        val (service, _) = flowService(dir) { _, tier ->
            val tiny = tier.config.copy(nFft = 256, dimF = 100, dimT = 8, hop = 64)
            MdxSeparator(tiny) { it.copyOf() }
        }
        service.prepare(listOf("a" to "Song A", "b" to "Song B"), 0, VocalTier.BALANCED)
        val job = awaitState(service, "a", VocalJobState.DONE)
        assertEquals(VocalJobState.DONE, job.state)
        assertTrue(File(job.vocalsPath!!).isFile)
        assertTrue(File(job.instrumentalPath!!).isFile)
        // The prepared stems are real WAV the player can open.
        assertTrue(WavAudio.read(File(job.vocalsPath!!))!!.frames > 0)
        // Song B was never downloaded on this PC: honest failure, no job run.
        assertEquals(VocalJobState.FAILED, service.jobFor("b")?.state)
    }

    @Test
    fun `cached stems complete a later prepare instantly`() {
        val dir = Files.createTempDirectory("vocal-cached-test").toFile()
        val (service, _) = flowService(dir) { _, tier ->
            val tiny = tier.config.copy(nFft = 256, dimF = 100, dimT = 8, hop = 64)
            MdxSeparator(tiny) { it.copyOf() }
        }
        val queue = listOf("a" to "Song A")
        service.prepare(queue, 0, VocalTier.BALANCED)
        awaitState(service, "a", VocalJobState.DONE)
        // A fresh service over the same cache sees the stems and is DONE synchronously.
        val (again, _) = flowService(dir) { _, _ -> null }
        again.prepare(queue, 0, VocalTier.BALANCED)
        assertEquals(VocalJobState.DONE, again.jobFor("a")?.state)
    }

    @Test
    fun `an engine that cannot start reports unavailable`() {
        val dir = Files.createTempDirectory("vocal-engine-test").toFile()
        val (service, _) = flowService(dir) { _, _ -> null }
        service.prepare(listOf("a" to "Song A"), 0, VocalTier.BALANCED)
        val job = awaitState(service, "a", VocalJobState.UNAVAILABLE)
        assertEquals(VocalJobState.UNAVAILABLE, job.state)
    }

    @Test
    fun `a model that fails its integrity check fails the job`() {
        val dir = Files.createTempDirectory("vocal-integrity-test").toFile()
        val modelsDir = File(dir, "models")
        val store = VocalModelStore(
            modelsDir,
            download = { _, dest, _ -> dest.parentFile.mkdirs(); dest.writeBytes(byteArrayOf(1, 2, 3)); true },
            expectedSha256 = { "00".repeat(32) }
        )
        val song = File(dir, "song.wav")
        WavAudio.write(song, StereoPcm(44100, FloatArray(1000) { 0.1f }, FloatArray(1000) { 0.1f }))
        val service = VocalRemovalService(
            cache = VocalCache(File(dir, "cache"), capBytes = 100_000_000),
            modelsDir = modelsDir,
            modelStore = store,
            separatorFactory = { _, _ -> error("factory must not be reached") }
        )
        service.localFileResolver = { song }
        service.prepare(listOf("a" to "Song A"), 0, VocalTier.BALANCED)
        val job = awaitState(service, "a", VocalJobState.FAILED)
        assertTrue(job.message.contains("integrity check"))
    }
}
