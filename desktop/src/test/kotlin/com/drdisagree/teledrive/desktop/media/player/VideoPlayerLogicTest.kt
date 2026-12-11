package com.drdisagree.teledrive.desktop.media.player

import java.util.prefs.Preferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Control preferences with old-app carry-over and the subtitle
 * font library — the parts of the 2.1.1 logic suite that belong to
 * the restored old player. Deck-era visibility/key/preset logic is
 * covered by the restored old tests (VideoScaleTest and friends).
 */
class VideoPlayerLogicTest {
    // -- Control preferences --

    @Test
    fun `preferences round trip and clamp`() {
        val node = Preferences.userRoot()
            .node("com/drdisagree/teledrive/test-video-controls")
        try {
            val value = PlayerControlPreferences(
                autoHideVolumeSlider = true,
                autoHideBrightnessSlider = true,
                autoHidePlayerControls = false,
                showPlayerControls = false,
                hideDelayMillis = 5_000L,
                rememberVolume = false,
                volume = 180
            )
            PlayerControlPreferencesStore.save(node, value)
            assertEquals(value, PlayerControlPreferencesStore.load(node, null))
            val clamped = PlayerControlPreferences(
                hideDelayMillis = 99_000L, volume = 500
            ).normalized()
            assertEquals(10_000L, clamped.hideDelayMillis)
            assertEquals(MAX_PLAYER_VOLUME, clamped.volume)
        } finally {
            node.removeNode()
        }
    }

    @Test
    fun `old app values carry over when v2 has none`() {
        val v2 = Preferences.userRoot()
            .node("com/drdisagree/teledrive/test-video-controls-v2")
        val legacy = Preferences.userRoot()
            .node("com/drdisagree/teledrive/test-video-controls-legacy")
        try {
            PlayerControlPreferencesStore.save(
                legacy,
                PlayerControlPreferences(
                    showPlayerControls = false,
                    hideDelayMillis = 2_000L,
                    volume = 140
                )
            )
            val loaded = PlayerControlPreferencesStore.load(v2, legacy)
            assertFalse(loaded.showPlayerControls)
            assertEquals(2_000L, loaded.hideDelayMillis)
            assertEquals(140, loaded.volume)
        } finally {
            v2.removeNode()
            legacy.removeNode()
        }
    }

    // -- Subtitle fonts --

    @Test
    fun `font library offers extended only when installed`() {
        val resolved = resolveSubtitleFontLibrary(
            installedFamilyNames = listOf("roboto", "Noto Sans Bengali", "Comic Sans MS"),
            currentSelection = "My Custom Font"
        )
        assertTrue(resolved.containsAll(SUBTITLE_FONT_CORE))
        assertTrue(resolved.contains("roboto"))
        assertTrue(resolved.contains("Noto Sans Bengali"))
        assertFalse(resolved.contains("Lato"))
        assertEquals("My Custom Font", resolved.last())
    }
}
