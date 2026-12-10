package com.drdisagree.teledrive.desktop.media.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerSettingsTest {

    @Test
    fun `remembered volume clamps to the slider range`() {
        assertEquals(0, clampVideoVolume(-10))
        assertEquals(85, clampVideoVolume(85))
        assertEquals(PlayerSettings.MAX_VIDEO_VOLUME, clampVideoVolume(999))
    }

    @Test
    fun `auto-hide seconds clamp, zero means never hide`() {
        assertEquals(0, clampAutoHideSeconds(0))
        assertEquals(0, clampAutoHideSeconds(-5))
        assertEquals(5, clampAutoHideSeconds(5))
        assertEquals(PlayerSettings.MAX_AUTO_HIDE_SECONDS, clampAutoHideSeconds(999))
    }
}
