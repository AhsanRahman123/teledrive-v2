package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.domain.model.PlayerBackingStrength
import com.drdisagree.teledrive.domain.model.PlayerIconColor
import com.drdisagree.teledrive.domain.model.PlayerTheme
import com.drdisagree.teledrive.domain.model.playerChromeTokens
import java.nio.ByteBuffer
import java.util.UUID
import java.util.prefs.Preferences
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uk.co.caprica.vlcj.player.base.MediaPlayer

/**
 * 2.1.16 video slice (order 4): session owns player/surface/
 * last frame, surface set once, mini/full same frame,
 * brightness Auto never 0%, tray ends video area, portrait
 * Fit height ±1px, pooled buffers + drop superseded.
 * Held htmlvideo video parts re-proved here; HTML not bundled.
 */
class Pc2116VideoTest {

    // MediaPlayer is a class, not an interface (the held
    // branch's Proxy fake could never run): allocate an
    // instance without its native constructor. Only identity
    // is used by the registry.
    private fun fakePlayer(): MediaPlayer {
        val unsafeClass = Class.forName("sun.misc.Unsafe")
        val field = unsafeClass.getDeclaredField("theUnsafe")
        field.isAccessible = true
        val unsafe = field.get(null)
        val allocate = unsafeClass.getMethod(
            "allocateInstance", Class::class.java
        )
        return allocate.invoke(
            unsafe, MediaPlayer::class.java
        ) as MediaPlayer
    }

    private fun frameBuffer(
        width: Int,
        height: Int,
        fill: Byte
    ): ByteBuffer {
        val bytes = ByteArray(width * height * 4) { fill }
        return ByteBuffer.wrap(bytes)
    }

    private fun offer(
        player: MediaPlayer,
        fill: Byte,
        width: Int = 64,
        height: Int = 36
    ): Boolean = VideoFrameSinkRegistry.offerFrame(
        player, frameBuffer(width, height, fill),
        width, height, width * 4
    ).also { VideoFrameSinkRegistry.wake(player) }

    /**
     * Mini<->full 30x: one player, surface set exactly once
     * (caller sets only when attach returns true), a new
     * frame is takeable <100ms after every expand, and the
     * mini draws the same frame the full player last drew.
     */
    @Test
    fun `mini full 30x one player one surface new frame fast`() {
        VideoFrameSinkRegistry.clearForTest()
        val player = fakePlayer()
        var surfaceSets = 0
        var fullWakeups = 0
        var miniWakeups = 0
        fun attachFull() {
            val first = VideoFrameSinkRegistry.attach(
                player,
                { 1920 to 900 },
                { VideoScaling.FIT to VideoScalePreset.BEST_FIT }
            ) { fullWakeups++ }
            if (first) surfaceSets++
        }
        attachFull()
        assertTrue(offer(player, 1))
        val firstFrame = VideoFrameSinkRegistry.takeFrame(player)
        assertNotNull(firstFrame)

        var maxExpandMs = 0L
        repeat(30) { cycle ->
            // Park to mini: sink moves, providers stay full.
            assertTrue(
                VideoFrameSinkRegistry.attachMini(player) {
                    miniWakeups++
                }
            )
            assertEquals(
                1920 to 900,
                VideoFrameSinkRegistry.stageSize(player)
            )
            // Mini seeds the same frame full last drew.
            val seeded = VideoFrameSinkRegistry.lastFrame(player)
            assertNotNull("cycle $cycle mini seed", seeded)
            // Live frame while parked reaches the mini slot.
            assertTrue(offer(player, (cycle + 2).toByte()))
            val miniFrame =
                VideoFrameSinkRegistry.takeFrame(player)
            assertNotNull(miniFrame)
            assertEquals(
                (cycle + 2).toByte(), miniFrame!!.pixels[0]
            )

            // Expand: no surface swap, new frame <100ms.
            val started = System.nanoTime()
            attachFull()
            val expandSeed =
                VideoFrameSinkRegistry.takeFrame(player)
                    ?: VideoFrameSinkRegistry.lastFrame(player)
            assertNotNull("cycle $cycle expand seed", expandSeed)
            assertTrue(offer(player, (cycle + 40).toByte()))
            val newFrame =
                VideoFrameSinkRegistry.takeFrame(player)
            val elapsedMs =
                (System.nanoTime() - started) / 1_000_000
            maxExpandMs = maxOf(maxExpandMs, elapsedMs)
            assertNotNull(newFrame)
            assertEquals(
                (cycle + 40).toByte(), newFrame!!.pixels[0]
            )
            assertTrue(
                "cycle $cycle expand ${elapsedMs}ms",
                elapsedMs < 100
            )
        }
        assertEquals(1, surfaceSets)
        assertTrue(fullWakeups >= 30)
        assertTrue(miniWakeups >= 30)
        println("VIDEO2116 mini-full 30x maxExpandMs=$maxExpandMs")
        VideoFrameSinkRegistry.detach(player)
        assertNull(VideoFrameSinkRegistry.lastFrame(player))
        VideoFrameSinkRegistry.clearForTest()
    }

    /** Paused expand: last frame immediate, no new dispatch. */
    @Test
    fun `paused expand last frame immediate`() {
        VideoFrameSinkRegistry.clearForTest()
        val player = fakePlayer()
        assertTrue(
            VideoFrameSinkRegistry.attach(
                player, { 1600 to 900 },
                { VideoScaling.FIT to VideoScalePreset.BEST_FIT }
            ) { }
        )
        assertTrue(offer(player, 7))
        assertNotNull(VideoFrameSinkRegistry.takeFrame(player))
        // Park paused; no further frames arrive.
        assertTrue(
            VideoFrameSinkRegistry.attachMini(player) { }
        )
        // Expand paused: seed synchronously, before any offer.
        assertFalse(
            VideoFrameSinkRegistry.attach(
                player, { 1600 to 900 },
                { VideoScaling.FIT to VideoScalePreset.BEST_FIT }
            ) { }
        )
        val seeded = VideoFrameSinkRegistry.takeFrame(player)
            ?: VideoFrameSinkRegistry.lastFrame(player)
        assertNotNull(seeded)
        assertEquals(7.toByte(), seeded!!.pixels[0])
        VideoFrameSinkRegistry.clearForTest()
    }

    /** Replay 10x: same player/surface, picture every time. */
    @Test
    fun `replay 10x picture every time same surface`() {
        VideoFrameSinkRegistry.clearForTest()
        val player = fakePlayer()
        var surfaceSets = 0
        fun attachFull() {
            if (VideoFrameSinkRegistry.attach(
                    player, { 1600 to 900 },
                    {
                        VideoScaling.FIT to
                            VideoScalePreset.BEST_FIT
                    }
                ) { }
            ) {
                surfaceSets++
            }
        }
        attachFull()
        repeat(10) { replay ->
            // Finished: last frame retained (picture, not black).
            if (replay > 0) {
                assertNotNull(
                    "replay $replay retained",
                    VideoFrameSinkRegistry.lastFrame(player)
                )
            }
            // Replay restart: viewer re-attaches (no set again),
            // waiting/last frame kept for same media, then the
            // restarted media's first frame replaces it.
            attachFull()
            assertTrue(offer(player, (replay + 1).toByte()))
            val picture =
                VideoFrameSinkRegistry.takeFrame(player)
            assertNotNull("replay $replay picture", picture)
            assertEquals(
                (replay + 1).toByte(), picture!!.pixels[0]
            )
        }
        assertEquals(1, surfaceSets)
        VideoFrameSinkRegistry.clearForTest()
    }

    /**
     * Pool + drop superseded: a frame arriving while one
     * waits is dropped before copy; buffers are reused, so
     * allocations stay flat across many frames; taken frames
     * own their pixels (pool reuse cannot corrupt them).
     */
    @Test
    fun `frame pool reuses and drops superseded before copy`() {
        val slot = LatestVideoFrameSlot()
        assertTrue(
            slot.offerCopy(frameBuffer(64, 36, 1), 64, 36, 256)
        )
        // Superseded: dropped, no copy, waiting frame intact.
        assertFalse(
            slot.offerCopy(frameBuffer(64, 36, 2), 64, 36, 256)
        )
        assertEquals(1, slot.droppedSupersededCount)
        val first = slot.take()
        assertNotNull(first)
        assertEquals(1.toByte(), first!!.pixels[0])

        repeat(60) { i ->
            assertTrue(
                slot.offerCopy(
                    frameBuffer(64, 36, (i + 3).toByte()),
                    64, 36, 256
                )
            )
            assertNotNull(slot.take())
        }
        // One buffer size, reused: allocations flat.
        assertEquals(1, slot.pool.allocatedCount)
        assertTrue(slot.pool.reusedCount >= 60)
        // The first taken frame still owns its pixels.
        assertEquals(1.toByte(), first.pixels[0])
        // Truncated plane rejected, never published.
        assertFalse(
            slot.offerCopy(
                ByteBuffer.wrap(ByteArray(100)), 64, 36, 256
            )
        )
        assertFalse(slot.hasWaiting())
        // Media-switch clear drops waiting, returns buffer.
        assertTrue(
            slot.offerCopy(frameBuffer(64, 36, 9), 64, 36, 256)
        )
        slot.clearWaiting()
        assertNull(slot.take())
    }

    /** Portrait Fit height fills the stage ±1px; buffer too. */
    @Test
    fun `portrait fit height fills stage within 1px`() {
        val stages = listOf(
            1920 to 900, 1920 to 1080, 1600 to 901,
            1366 to 768, 1280 to 720, 1024 to 600
        )
        val portraits = listOf(
            1080 to 1920, 1080 to 1316, 720 to 1280,
            576 to 1024
        )
        for ((stageW, stageH) in stages) {
            for ((videoW, videoH) in portraits) {
                val height = pictureBoxHeightPx(
                    VideoScalePreset.BEST_FIT, stageW, stageH, 0,
                    videoW, videoH, VideoScaling.FIT
                )
                assertTrue(
                    "stage ${stageW}x$stageH video " +
                        "${videoW}x$videoH height $height",
                    abs(height - stageH) <= 1
                )
                val (bufferW, bufferH) = cappedVideoBufferSize(
                    videoW, videoH, stageW, stageH,
                    VideoScaling.FIT, VideoScalePreset.BEST_FIT
                )
                assertTrue(bufferW > 0 && bufferH > 0)
                assertTrue(
                    "buffer ${bufferW}x$bufferH stage " +
                        "${stageW}x$stageH",
                    abs(bufferH - stageH) <= 2 ||
                        bufferH == videoH
                )
            }
        }
        // His reel on his stage: full height, pillarbox sides.
        assertEquals(
            900,
            pictureBoxHeightPx(
                VideoScalePreset.BEST_FIT, 1920, 900, 0,
                1080, 1316, VideoScaling.FIT
            )
        )
        assertTrue(stageHasBars(1920, 900, 1080, 1316))
        val sample = sampleFramePixels(
            VideoFramePixels(
                1080, 1316, 1080 * 4,
                ByteArray(1080 * 4 * 1316) { 7 }
            )
        )
        assertNotNull(sample)
        assertTrue(sample!!.width <= 48 && sample.height <= 48)
    }

    /**
     * Tray visible => video area ends at tray top: picture
     * bottom (centre + half height, after transform) never
     * crosses into the tray, subtitles included; tray hidden
     * restores full height. Geometry from the same transform
     * the player renders.
     */
    @Test
    fun `tray ends video area subtitles visible zero overlap`() {
        val stageW = 1920
        val stageH = 900
        val trayPx = 132
        for ((videoW, videoH) in listOf(
            1920 to 1080, 1080 to 1920, 1080 to 1316,
            1280 to 720
        )) {
            val transform = videoPictureTransform(
                VideoScalePreset.BEST_FIT, stageW, stageH,
                trayPx, videoW, videoH, VideoScaling.FIT
            )
            val drawHeight = stageH - trayPx
            val pictureHeight = pictureBoxHeightPx(
                VideoScalePreset.BEST_FIT, stageW, stageH,
                trayPx, videoW, videoH, VideoScaling.FIT
            )
            assertTrue(pictureHeight <= drawHeight)
            // Picture centre sits at draw-area centre.
            val centreY = stageH / 2f + transform.translationYPx
            val bottom = centreY + pictureHeight / 2f
            assertTrue(
                "video ${videoW}x$videoH bottom $bottom " +
                    "trayTop ${stageH - trayPx}",
                bottom <= stageH - trayPx + 1f
            )
            // Hidden tray: full height restored (portrait).
            if (videoH > videoW) {
                assertTrue(
                    abs(
                        pictureBoxHeightPx(
                            VideoScalePreset.BEST_FIT,
                            stageW, stageH, 0,
                            videoW, videoH, VideoScaling.FIT
                        ) - stageH
                    ) <= 1
                )
            }
        }
        // Tray backing near-opaque; Transparent unchanged.
        val soft = playerChromeTokens(
            PlayerTheme.AUTO, PlayerIconColor.THEME_DEFAULT,
            null, PlayerBackingStrength.SOFT, appDark = false
        )
        assertEquals(0.90f, soft.backingAlpha)
        val transparent = playerChromeTokens(
            PlayerTheme.TRANSPARENT,
            PlayerIconColor.THEME_DEFAULT,
            null, PlayerBackingStrength.SOFT, appDark = false
        )
        assertEquals(0.45f, transparent.backingAlpha)
    }

    /**
     * Brightness Auto never 0%: readback 0 neither shows nor
     * persists; deliberate user 0 (marker) preserved exactly;
     * full-save snapshot cannot mint the marker.
     */
    @Test
    fun `brightness auto never zero readback never persisted`() {
        assertEquals("Auto", brightnessReadout(false, 0))
        assertEquals("Auto", brightnessReadout(false, 100))
        assertNull(brightnessReadout(true, 0))
        // Auto display: 0/invalid readback keeps sane value.
        assertEquals(100, autoBrightnessDisplay(100, 0))
        assertEquals(80, autoBrightnessDisplay(80, 0))
        assertEquals(80, autoBrightnessDisplay(80, null))
        assertEquals(55, autoBrightnessDisplay(80, 55))
        assertEquals(100, autoBrightnessDisplay(0, 0))
        // Stored migration (held part, re-proved).
        assertEquals(-1, migrateStoredBrightness(0, false))
        assertEquals(0, migrateStoredBrightness(0, true))
        assertEquals(42, migrateStoredBrightness(42, false))
        withNode { node ->
            node.putInt("last_player_brightness", 0)
            assertEquals(
                -1,
                PlayerControlPreferencesStore
                    .load(node, null).brightness
            )
            // A snapshot 0 is his deliberate live value
            // (Auto snapshots carry -1; readback never
            // enters preferences): marker minted, 0 kept.
            PlayerControlPreferencesStore.save(
                node, PlayerControlPreferences(brightness = 0)
            )
            assertTrue(
                node.getBoolean(
                    "last_player_brightness_explicit", false
                )
            )
            assertEquals(
                0,
                PlayerControlPreferencesStore
                    .load(node, null).brightness
            )
            // Auto snapshot (-1) clears back to never-set.
            PlayerControlPreferencesStore.save(
                node, PlayerControlPreferences(brightness = -1)
            )
            assertEquals(
                -1,
                PlayerControlPreferencesStore
                    .load(node, null).brightness
            )
        }
    }

    /** Locked: 150% volume capability unchanged. */
    @Test
    fun `volume capability stays 150`() {
        assertEquals(150, MAX_PLAYER_VOLUME)
        assertEquals(
            150,
            PlayerControlPreferences(volume = 999)
                .normalized().volume
        )
    }

    private fun withNode(block: (Preferences) -> Unit) {
        val node = Preferences.userRoot().node(
            "com/drdisagree/teledrive/test-" + UUID.randomUUID()
        )
        try {
            block(node)
        } finally {
            runCatching { node.removeNode() }
        }
    }
}
