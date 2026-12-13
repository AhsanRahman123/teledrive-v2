package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.media.StreamProgress
import com.drdisagree.teledrive.desktop.media.parseStreamRange
import java.util.UUID
import java.util.prefs.Preferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kept decisions from the 2.1.3 video slice that survive the 2.1.5
 * old-player restore: honest Preparing numbers, transport
 * next/previous walking folder videos, frame-corruption detection
 * helpers, slider hover isolation, custom seek interval, black
 * overlay option, and honest HTTP range parsing.
 */
class VideoPlayerFix213Test {

    // -- Preparing says its reason, bytes and speed; never spinner-only. --

    @Test
    fun `preparing status names fetched bytes percent and speed`() {
        val text = preparingStatusText(
            progress = StreamProgress(
                downloadedBytes = 2L * 1024 * 1024,
                totalBytes = 8L * 1024 * 1024,
                windowOffset = 0L,
                downloading = true,
                completed = false
            ),
            bufferCachePercent = null,
            speedBytesPerSecond = 1024L * 1024,
            elapsedMs = 3_000L
        )
        assertTrue(text.contains("Buffering"))
        assertTrue(text.contains("25%"))
        assertTrue(text.contains("/s"))
    }

    @Test
    fun `preparing status admits waiting and elapsed time`() {
        val text = preparingStatusText(
            progress = StreamProgress(0L, 637L * 1024, 0L, downloading = false, completed = false),
            bufferCachePercent = null,
            speedBytesPerSecond = 0L,
            elapsedMs = 12_000L
        )
        assertTrue(text.contains("waiting for data"))
        assertTrue(text.contains("12s so far"))
    }

    @Test
    fun `stream speed is honest about unknown samples`() {
        assertEquals(1_000L, streamSpeedBytesPerSecond(0L, 0L, 2_000L, 2_000L))
        assertEquals(0L, streamSpeedBytesPerSecond(5_000L, 0L, 2_000L, 2_000L))
        assertEquals(0L, streamSpeedBytesPerSecond(0L, 2_000L, 2_000L, 2_000L))
    }

    // -- Transport next/previous walk folder videos, streamed included. --

    @Test
    fun `neighbours walk videos in folder order and stop at the ends`() {
        val files = listOf(
            "img1" to false, "vid1" to true, "vid2" to true,
            "doc" to false, "vid3" to true
        )
        assertEquals(null to "vid2", neighbourVideoIds(files, "vid1"))
        assertEquals("vid1" to "vid3", neighbourVideoIds(files, "vid2"))
        assertEquals("vid2" to null, neighbourVideoIds(files, "vid3"))
        assertEquals(null to null, neighbourVideoIds(files, "img1"))
    }

    // -- Green corruption and shrunken frames are detected, scenes are not. --

    @Test
    fun `green corruption frame is detected and a normal frame is not`() {
        val width = 128
        val height = 72
        val rowBytes = width * 4
        val green = ByteArray(rowBytes * height)
        for (i in green.indices step 4) {
            green[i] = 0 // blue
            green[i + 1] = 180.toByte() // green
            green[i + 2] = 0 // red
            green[i + 3] = 255.toByte()
        }
        assertTrue(isGreenCorruptionFrame(green, width, height, rowBytes))

        val scene = ByteArray(rowBytes * height) { index ->
            ((index * 37) % 256).toByte()
        }
        assertFalse(isGreenCorruptionFrame(scene, width, height, rowBytes))
    }

    @Test
    fun `shrunken frame needs both dimensions smaller`() {
        assertTrue(isShrunkenFrame(1920, 1080, 640, 360))
        assertFalse(isShrunkenFrame(1920, 1080, 1920, 1080))
        // Rotation swap trades width for height; not shrinkage.
        assertFalse(isShrunkenFrame(1920, 1080, 1080, 1920))
    }

    // -- Slider: hover alone never changes the value. --

    @Test
    fun `slider value changes only from press drag or focus`() {
        assertFalse(sliderChangeAllowed(pointerPressed = false, dragging = false, focused = false))
        assertTrue(sliderChangeAllowed(pointerPressed = true, dragging = false, focused = false))
        assertTrue(sliderChangeAllowed(pointerPressed = false, dragging = true, focused = false))
        assertTrue(sliderChangeAllowed(pointerPressed = false, dragging = false, focused = true))
    }

    // -- Custom seek interval. --

    @Test
    fun `custom seek interval parses seconds and minutes-seconds`() {
        assertEquals(7, parseCustomSeekIntervalSeconds("7"))
        assertEquals(90, parseCustomSeekIntervalSeconds("1:30"))
        assertEquals(600, parseCustomSeekIntervalSeconds("10:00"))
        assertNull(parseCustomSeekIntervalSeconds("0"))
        assertNull(parseCustomSeekIntervalSeconds("601"))
        assertNull(parseCustomSeekIntervalSeconds("1:75"))
        assertNull(parseCustomSeekIntervalSeconds("abc"))
        assertNull(parseCustomSeekIntervalSeconds(""))
    }

    // -- Black overlay is a two-way settings option, on by default. --

    @Test
    fun `black overlay defaults on and round-trips off and back on`() {
        val node = Preferences.userRoot()
            .node("com/drdisagree/teledrive/test-${UUID.randomUUID()}")
        try {
            assertTrue(PlayerControlPreferencesStore.load(node, null).showBlackOverlay)
            PlayerControlPreferencesStore.save(
                node, PlayerControlPreferences(showBlackOverlay = false)
            )
            assertFalse(PlayerControlPreferencesStore.load(node, null).showBlackOverlay)
            PlayerControlPreferencesStore.save(
                node, PlayerControlPreferences(showBlackOverlay = true)
            )
            assertTrue(PlayerControlPreferencesStore.load(node, null).showBlackOverlay)
        } finally {
            runCatching { node.removeNode() }
        }
    }

    // -- HTTP ranges: unsatisfiable is honest, never whole-file. --

    @Test
    fun `stream ranges parse and reject beyond-end probes`() {
        assertEquals(0L..99L, parseStreamRange("bytes=0-99", 1_000L))
        assertEquals(500L..999L, parseStreamRange("bytes=500-", 1_000L))
        assertEquals(900L..999L, parseStreamRange("bytes=-100", 1_000L))
        assertNull(parseStreamRange("bytes=1000-", 1_000L))
        assertNull(parseStreamRange("bytes=-0", 1_000L))
        assertNull(parseStreamRange(null, 1_000L))
    }

}
