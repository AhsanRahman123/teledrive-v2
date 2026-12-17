package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.desktop.media.ActiveStream
import com.drdisagree.teledrive.desktop.media.player.mpv.LibMpv
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvEngine
import com.drdisagree.teledrive.desktop.media.player.mpv.PlaybackOrder
import com.drdisagree.teledrive.desktop.media.player.mpv.RepeatMode
import com.sun.jna.Pointer
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.2 video slice: the old player restored, its named issues
 * fixed. Field-test problems 1-4 were the white-blank freeze on
 * open, aspect shrink when panels opened, non-instant sliders, and
 * the unrounded speed readout; data flowing after exit was the
 * stream's. Each test pins the behaviour Pranto asked for.
 */
class VideoPlayerFix212Test {

    // -- Problem 4: speed readout rounding (old mechanism kept). --

    @Test
    fun `speed readout is rounded and rates snap to twentieths`() {
        assertEquals("2.55", formatPlaybackRate(2.56451f))
        assertEquals("1.25", formatPlaybackRate(1.25f))
        assertEquals("1", formatPlaybackRate(1f))
        assertEquals("0.5", formatPlaybackRate(0.5f))
        assertEquals(2.55f, normalizePlaybackRate(2.56451f), 0.0001f)
        assertEquals(4f, normalizePlaybackRate(99f), 0.0001f)
        assertEquals(0.25f, normalizePlaybackRate(0.01f), 0.0001f)
    }

    // -- Problem 2: picture geometry never depends on the controls.
    //    The restored player overlays its bar and menus; the
    //    transform is computed with a permanently zero inset, so
    //    opening any panel leaves the picture exactly where it was.

    @Test
    fun `picture transform preserves aspect and ignores control inset`() {
        val transform = videoPictureTransform(
            preset = VideoScalePreset.BEST_FIT,
            stageWidth = 1920,
            stageHeight = 1080,
            bottomInsetPx = 0,
            videoWidth = 1280,
            videoHeight = 720,
            resizeMode = VideoScaling.FIT
        )
        assertEquals(transform.scaleX, transform.scaleY, 0.0001f)
        assertEquals(0f, transform.translationYPx, 0.0001f)
    }

    // -- Problem 1: leaving stops the stream, even mid-read. --

    @Test
    fun `stream shutdown closes the source at once, even mid-read`() {
        // 2.1.7 reversed the 2.1.2 rule: waiting for the last read
        // let a starved download keep pulling against the video
        // that replaced it. Shutdown closes the source now (on a
        // side thread); byte sources refuse to reopen after close.
        val sourceClosed = AtomicBoolean(false)
        val stream = ActiveStream(fakeSource(sourceClosed), "video/x-matroska")
        assertTrue(stream.beginRead())
        stream.shutdown()
        assertTrue(stream.closed)
        assertFalse("no new reads after shutdown", stream.beginRead())
        val deadline = System.currentTimeMillis() + 2_000
        while (!sourceClosed.get() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
        }
        assertTrue(
            "source closes at once, not after the in-flight read",
            sourceClosed.get()
        )
        stream.endRead()
        stream.shutdown() // idempotent
    }

    @Test
    fun `stream shutdown with no reads closes the source at once`() {
        val sourceClosed = AtomicBoolean(false)
        val stream = ActiveStream(fakeSource(sourceClosed), "video/x-matroska")
        stream.shutdown()
        // 2.1.7: close is dispatched at once on a side thread (it
        // crosses into TDLib and shutdown runs on the UI thread),
        // so completion lands just after shutdown() returns.
        val deadline = System.currentTimeMillis() + 2_000
        while (!sourceClosed.get() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
        }
        assertTrue(sourceClosed.get())
    }

    private fun fakeSource(closed: AtomicBoolean) = object : MediaByteSource {
        override suspend fun size(): Long = 1_000L
        override suspend fun read(position: Long, count: Int): ByteArray =
            ByteArray(count)
        override fun close() {
            closed.set(true)
        }
    }

    // -- Queue behaviour the wrapper supplies the restored player:
    //    shuffle, repeat-all and auto-next end-of-track decisions.

    @Test
    fun `queue order - auto-next, repeat-all wrap, shuffle permutation`() {
        val order = PlaybackOrder(3)
        assertEquals(1, order.onEnded(0))
        assertNull(order.onEnded(2))
        order.repeatMode = RepeatMode.ALL
        assertEquals(0, order.onEnded(2))
        assertEquals(2, order.onPrevious(0))

        val shuffled = PlaybackOrder(4, kotlin.random.Random(7))
        shuffled.shuffle = true
        val played = mutableListOf(0)
        var current = 0
        repeat(3) {
            current = shuffled.onEnded(current)!!
            played += current
        }
        assertEquals(
            "shuffle plays every other track once before repeating",
            setOf(0, 1, 2, 3), played.toSet()
        )
        assertNull(shuffled.onEnded(current))
    }

    // -- Seek-interval setting (the sixth feature) choices. --

    @Test
    fun `seek interval choices cover the setting range`() {
        assertTrue(PlayerSettings.SEEK_INTERVAL_CHOICES.contains(10))
        assertTrue(
            PlayerSettings.SEEK_INTERVAL_CHOICES.all {
                it in PlayerSettings.MIN_SEEK_INTERVAL_SECONDS..
                    PlayerSettings.MAX_SEEK_INTERVAL_SECONDS
            }
        )
    }

    // -- Engine hardening for the remaining libmpv uses (audio,
    //    seek previews): slider floods coalesce to the latest
    //    value, and destroy never queues behind a wedged load.

    @Test
    fun `engine coalesces a brightness drag flood to the latest value`() {
        val lib = FakeLibMpv()
        val engine = MpvEngine(lib)
        try {
            engine.startHeadless()
            awaitTrue("engine ready") { engine.state.value.ready }
            repeat(50) { engine.setBrightness(it) }
            awaitTrue("final brightness applied") {
                lib.properties.lastOrNull { it.first == "brightness" }?.second == "49"
            }
            val writes = lib.properties.count { it.first == "brightness" }
            assertTrue("drag flood coalesced, was $writes writes", writes < 50)
        } finally {
            engine.destroy()
        }
    }

    @Test
    fun `destroy terminates mpv without waiting for a wedged load`() {
        val lib = FakeLibMpv(blockCommands = true)
        val engine = MpvEngine(lib)
        engine.startHeadless()
        awaitTrue("engine ready") { engine.state.value.ready }
        engine.load("http://127.0.0.1/stream/movie.mkv")
        assertTrue(
            "load command entered",
            lib.commandEntered.await(5, TimeUnit.SECONDS)
        )
        engine.destroy()
        assertTrue(
            "terminate must not queue behind the wedged load",
            lib.terminated.await(5, TimeUnit.SECONDS)
        )
        lib.releaseCommands.countDown()
    }

    private fun awaitTrue(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000L
        while (!condition()) {
            assertTrue(
                "timed out waiting for $what",
                System.currentTimeMillis() < deadline
            )
            Thread.sleep(10L)
        }
    }

    private class FakeLibMpv(
        private val blockCommands: Boolean = false
    ) : LibMpv {
        val properties = CopyOnWriteArrayList<Pair<String, String>>()
        val commandEntered = CountDownLatch(1)
        val releaseCommands = CountDownLatch(1)
        val terminated = CountDownLatch(1)

        override fun mpv_create(): Pointer = Pointer(1L)
        override fun mpv_initialize(ctx: Pointer): Int = 0
        override fun mpv_set_option_string(ctx: Pointer, name: String, data: String): Int = 0
        override fun mpv_set_property_string(ctx: Pointer, name: String, data: String): Int {
            properties += name to data
            return 0
        }
        override fun mpv_get_property_string(ctx: Pointer, name: String): Pointer? = null
        override fun mpv_command(ctx: Pointer, args: Pointer): Int {
            commandEntered.countDown()
            if (blockCommands) {
                releaseCommands.await(10, TimeUnit.SECONDS)
            }
            return 0
        }
        override fun mpv_free(data: Pointer) = Unit
        override fun mpv_terminate_destroy(ctx: Pointer) {
            terminated.countDown()
        }
    }
}
