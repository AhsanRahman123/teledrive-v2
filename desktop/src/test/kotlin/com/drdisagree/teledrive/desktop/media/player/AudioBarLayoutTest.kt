package com.drdisagree.teledrive.desktop.media.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Field-test problem 20 (2026-12-11): the audio bottom bar
 * overlapped and cut controls. 2.1.3: controls were compact
 * and misaligned and the volume control squeezed past its
 * 200% readout — properly aligned, good space, no compacting.
 * The rules are arithmetic before they are pixels: an 88 dp
 * bar, one 44 dp play circle, 20 dp glyphs in 40 dp targets,
 * a 120 dp volume slider with a 48 dp readout, three fixed
 * zones, and a set overflow order — checked here at his
 * 1920-wide window, at the 480 px minimum window, and at the
 * 320 dp effective width a 480 px window becomes at 150%
 * interface scale. The centre transport must never be squeezed
 * below the width of the buttons it actually shows.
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
        assertEquals(300, layout.leftZoneWidthDp)
        assertTrue(layout.centreWidthDp >= AudioBarLayout.TRANSPORT_WIDTH_DP)
    }

    @Test
    fun `centre transport is never squeezed at any supported width`() {
        // 320 dp = minimum window at 150% interface scale.
        for (width in 320..1920 step 20) {
            val layout = AudioBarLayout.forWidth(width.toFloat())
            assertTrue(
                "width $width centre ${layout.centreWidthDp}",
                layout.centreWidthDp >= layout.transportWidthDp
            )
        }
    }

    @Test
    fun `overflow order drops effects then volume slider then shuffle-repeat`() {
        assertFalse(AudioBarLayout.forWidth(1249f).showEffects)
        assertTrue(AudioBarLayout.forWidth(1249f).showVolumeSlider)
        assertFalse(AudioBarLayout.forWidth(1079f).showVolumeSlider)
        assertTrue(AudioBarLayout.forWidth(1079f).showShuffleRepeat)
        assertFalse(AudioBarLayout.forWidth(759f).showShuffleRepeat)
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
        assertFalse(layout.showCoverThumb)
        assertTrue(layout.centreWidthDp >= layout.transportWidthDp)

        val scaled = AudioBarLayout.forWidth(320f)
        assertFalse(scaled.showCoverThumb)
        assertFalse(scaled.showQueueButton)
        assertFalse(scaled.showVolumeIcon)
        assertEquals(AudioBarLayout.ICON_TARGET_DP, scaled.leftZoneWidthDp)
        assertTrue(scaled.centreWidthDp >= scaled.transportWidthDp)
    }

    @Test
    fun `bar dimensions give controls room and the 200 percent readout fits`() {
        // 88 + the 10 dp transport/seek gap (2.1.5 audio verdict).
        assertEquals(98, AudioBarLayout.BAR_HEIGHT_DP)
        assertEquals(10, AudioBarLayout.TRANSPORT_SEEK_GAP_DP)
        assertEquals(44, AudioBarLayout.PLAY_BUTTON_DP)
        assertEquals(20, AudioBarLayout.ICON_GLYPH_DP)
        assertEquals(40, AudioBarLayout.ICON_TARGET_DP)
        assertEquals(120, AudioBarLayout.VOLUME_SLIDER_DP)
        assertEquals(48, AudioBarLayout.VOLUME_READOUT_DP)
    }
}
