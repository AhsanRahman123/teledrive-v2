package com.drdisagree.teledrive.desktop.media.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Field-test problem 20 (2026-12-11): the audio bottom bar
 * overlapped and cut controls. The Limusic face rules are
 * arithmetic before they are pixels: a 72 dp bar, one 36 dp
 * play circle, 18 dp glyphs in 32 dp targets, three fixed
 * zones, and a set overflow order — checked here at his
 * 1920-wide window, at the 480 px minimum window, and at the
 * 320 dp effective width a 480 px window becomes at 150%
 * interface scale. The centre transport must never be squeezed
 * below its full width at any of them.
 */
class AudioBarLayoutTest {

    @Test
    fun `his full-size window shows every zone piece`() {
        val layout = AudioBarLayout.forWidth(1920f)
        assertTrue(layout.showCoverThumb)
        assertTrue(layout.showLeftTitle)
        assertTrue(layout.showShuffleRepeat)
        assertTrue(layout.showVolumeSlider)
        assertTrue(layout.showEffects)
        assertTrue(layout.showPanelChevron)
        assertTrue(layout.showSeekTotalTime)
        assertEquals(280, layout.leftZoneWidthDp)
        assertTrue(layout.centreWidthDp >= AudioBarLayout.TRANSPORT_WIDTH_DP)
    }

    @Test
    fun `centre transport is never squeezed at any supported width`() {
        // 320 dp = minimum window at 150% interface scale.
        for (width in 320..1920 step 20) {
            val layout = AudioBarLayout.forWidth(width.toFloat())
            assertTrue(
                "width $width centre ${layout.centreWidthDp}",
                layout.centreWidthDp >= AudioBarLayout.TRANSPORT_WIDTH_DP
            )
        }
    }

    @Test
    fun `overflow order drops effects then volume slider then shuffle-repeat`() {
        assertFalse(AudioBarLayout.forWidth(1099f).showEffects)
        assertTrue(AudioBarLayout.forWidth(1099f).showVolumeSlider)
        assertFalse(AudioBarLayout.forWidth(949f).showVolumeSlider)
        assertTrue(AudioBarLayout.forWidth(949f).showShuffleRepeat)
        assertFalse(AudioBarLayout.forWidth(699f).showShuffleRepeat)
    }

    @Test
    fun `narrow widths keep transport, lyrics and queue, drop the rest`() {
        val layout = AudioBarLayout.forWidth(480f)
        assertFalse(layout.showEffects)
        assertFalse(layout.showVolumeSlider)
        assertFalse(layout.showShuffleRepeat)
        assertFalse(layout.showLeftTitle)
        assertFalse(layout.showPanelChevron)
        assertFalse(layout.showSeekTotalTime)
        assertTrue(layout.showCoverThumb)
        assertTrue(layout.centreWidthDp >= AudioBarLayout.TRANSPORT_WIDTH_DP)

        val scaled = AudioBarLayout.forWidth(320f)
        assertFalse(scaled.showCoverThumb)
        assertEquals(AudioBarLayout.ICON_TARGET_DP, scaled.leftZoneWidthDp)
        assertTrue(scaled.centreWidthDp >= AudioBarLayout.TRANSPORT_WIDTH_DP)
    }

    @Test
    fun `bar dimensions are the Limusic face rules`() {
        assertEquals(72, AudioBarLayout.BAR_HEIGHT_DP)
        assertEquals(36, AudioBarLayout.PLAY_BUTTON_DP)
        assertEquals(18, AudioBarLayout.ICON_GLYPH_DP)
        assertEquals(32, AudioBarLayout.ICON_TARGET_DP)
    }
}
