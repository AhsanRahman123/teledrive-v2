package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.ui.input.key.Key
import java.awt.Point
import java.util.prefs.Preferences
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The restored old-app behaviours as pure logic: control visibility,
 * the VLC key map, the 11 aspect presets, control preferences with
 * old-app carry-over, and the overlay window's sync rules.
 */
class VideoPlayerLogicTest {

    // -- Control visibility --

    private fun state(
        showPref: Boolean = true,
        autoHide: Boolean = true,
        pinned: Boolean = false,
        panelOpen: Boolean = false,
        playing: Boolean = true,
        manuallyHidden: Boolean = false,
        lastInteractionMs: Long = 0L,
        seekFeedbackUntilMs: Long = 0L
    ) = ControlsVisibilityState(
        showControlsPref = showPref,
        autoHide = autoHide,
        hideDelayMs = 3_000L,
        pinned = pinned,
        panelOpen = panelOpen,
        playing = playing,
        manuallyHidden = manuallyHidden,
        lastInteractionMs = lastInteractionMs,
        seekFeedbackUntilMs = seekFeedbackUntilMs
    )

    @Test
    fun `controls visible from first frame and hide after stillness while playing`() {
        val s = state(lastInteractionMs = 1_000L)
        assertTrue(s.visibleAt(1_000L))
        assertTrue(s.visibleAt(3_999L))
        assertFalse(s.visibleAt(4_000L))
        assertEquals(4_000L, s.nextHideDeadlineMs(1_000L))
    }

    @Test
    fun `never auto-hide while paused or panel open or pinned or auto-hide off`() {
        assertTrue(state(playing = false).visibleAt(999_999L))
        assertNull(state(playing = false).nextHideDeadlineMs(0L))
        assertTrue(state(panelOpen = true).visibleAt(999_999L))
        assertTrue(state(pinned = true).visibleAt(999_999L))
        assertTrue(state(autoHide = false).visibleAt(999_999L))
    }

    @Test
    fun `show-controls preference off keeps controls hidden except seek feedback`() {
        val s = state(showPref = false, playing = false)
        assertFalse(s.visibleAt(0L))
        val flashing = state(showPref = false, seekFeedbackUntilMs = 1_500L)
        assertTrue(flashing.visibleAt(1_000L))
        assertFalse(flashing.visibleAt(1_500L))
        assertEquals(1_500L, flashing.nextHideDeadlineMs(0L))
    }

    @Test
    fun `seek feedback extends visibility past the stillness deadline`() {
        val s = state(lastInteractionMs = 0L, seekFeedbackUntilMs = 5_000L)
        assertTrue(s.visibleAt(4_500L))
        assertEquals(5_000L, s.nextHideDeadlineMs(0L))
    }

    @Test
    fun `manually hidden stays hidden until interaction clears it`() {
        assertFalse(state(manuallyHidden = true, playing = false).visibleAt(0L))
        assertTrue(state(manuallyHidden = true, panelOpen = true).visibleAt(0L))
    }

    // -- Key map (old VLC map restored) --

    private fun action(
        key: Key,
        ctrl: Boolean = false,
        alt: Boolean = false,
        shift: Boolean = false
    ) = playerKeyAction(key, ctrl, alt, shift)

    @Test
    fun `H toggles controls and Ctrl+H is subtitle delay`() {
        assertEquals(PlayerKeyAction.TOGGLE_CONTROLS, action(Key.H))
        assertEquals(PlayerKeyAction.SUBTITLE_DELAY_UP, action(Key.H, ctrl = true))
        assertEquals(PlayerKeyAction.PIN_CONTROLS, action(Key.C))
    }

    @Test
    fun `plus minus are speed and brackets fine speed and equals resets`() {
        assertEquals(PlayerKeyAction.SPEED_UP_COARSE, action(Key.Plus))
        assertEquals(PlayerKeyAction.SPEED_UP_COARSE, action(Key.Equals, shift = true))
        assertEquals(PlayerKeyAction.SPEED_DOWN_COARSE, action(Key.Minus))
        assertEquals(PlayerKeyAction.SPEED_UP_FINE, action(Key.RightBracket))
        assertEquals(PlayerKeyAction.SPEED_DOWN_FINE, action(Key.LeftBracket))
        assertEquals(PlayerKeyAction.SPEED_RESET, action(Key.Equals))
    }

    @Test
    fun `queue and track letters match the old map`() {
        assertEquals(PlayerKeyAction.REPEAT_ALL_TOGGLE, action(Key.R))
        assertEquals(PlayerKeyAction.ROTATE, action(Key.R, shift = true))
        assertEquals(PlayerKeyAction.REPEAT_ONE_TOGGLE, action(Key.L))
        assertEquals(PlayerKeyAction.SHUFFLE_TOGGLE, action(Key.U))
        assertEquals(PlayerKeyAction.CYCLE_AUDIO_TRACK, action(Key.B))
        assertEquals(PlayerKeyAction.CYCLE_SUBTITLE_TRACK, action(Key.V))
        assertEquals(
            PlayerKeyAction.CYCLE_SUBTITLE_TRACK_REVERSE,
            action(Key.V, alt = true)
        )
        assertEquals(PlayerKeyAction.TOGGLE_SUBTITLES, action(Key.V, shift = true))
        assertEquals(PlayerKeyAction.AUDIO_DELAY_DOWN, action(Key.J))
        assertEquals(PlayerKeyAction.AUDIO_DELAY_UP, action(Key.K))
        assertEquals(PlayerKeyAction.SUBTITLE_DELAY_DOWN, action(Key.G))
    }

    @Test
    fun `stop snapshot subtitle settings and delete`() {
        assertEquals(PlayerKeyAction.STOP, action(Key.S))
        assertEquals(PlayerKeyAction.SNAPSHOT, action(Key.S, shift = true))
        assertEquals(
            PlayerKeyAction.SUBTITLE_SETTINGS,
            action(Key.S, ctrl = true, shift = true)
        )
        assertEquals(PlayerKeyAction.DELETE, action(Key.Delete))
    }

    @Test
    fun `seek keys - short interval and modifier jumps`() {
        assertEquals(PlayerKeyAction.SEEK_SHORT_BACK, action(Key.P))
        assertEquals(PlayerKeyAction.SEEK_SHORT_FORWARD, action(Key.N))
        assertEquals(PlayerKeyAction.SEEK_INTERVAL_BACK, action(Key.DirectionLeft))
        assertEquals(
            PlayerKeyAction.SEEK_3S_FORWARD,
            action(Key.DirectionRight, shift = true)
        )
        assertEquals(
            PlayerKeyAction.SEEK_10S_BACK,
            action(Key.DirectionLeft, alt = true)
        )
        assertEquals(
            PlayerKeyAction.SEEK_60S_FORWARD,
            action(Key.DirectionRight, ctrl = true)
        )
        assertEquals(
            PlayerKeyAction.SEEK_300S_BACK,
            action(Key.DirectionLeft, ctrl = true, alt = true)
        )
        assertEquals(PlayerKeyAction.VOLUME_UP, action(Key.DirectionUp))
        assertEquals(PlayerKeyAction.VOLUME_DOWN, action(Key.DirectionDown))
    }

    @Test
    fun `aspect letters and media keys`() {
        assertEquals(PlayerKeyAction.ASPECT_ZOOM, action(Key.Z))
        assertEquals(PlayerKeyAction.ASPECT_FIT, action(Key.Z, shift = true))
        assertEquals(PlayerKeyAction.ASPECT_CYCLE, action(Key.A))
        assertEquals(PlayerKeyAction.ASPECT_FIT_FILL_TOGGLE, action(Key.O))
        assertEquals(PlayerKeyAction.PLAY, action(Key.MediaPlay))
        assertEquals(PlayerKeyAction.PAUSE, action(Key.MediaPause))
        assertEquals(PlayerKeyAction.TOGGLE_PLAY, action(Key.MediaPlayPause))
        assertEquals(PlayerKeyAction.TOGGLE_PLAY, action(Key.Spacebar))
        assertEquals(
            PlayerKeyAction.EXIT_FULLSCREEN_OR_CLOSE,
            action(Key.Escape)
        )
        assertNull(action(Key.Q))
        assertNull(action(Key.Spacebar, ctrl = true))
    }

    // -- Aspect presets --

    @Test
    fun `eleven presets plus center in old order`() {
        assertEquals(
            listOf(
                "Best fit", "Fit screen", "Fill", "16:9", "4:3", "16:10",
                "2:1", "2.21:1", "2.35:1", "2.39:1", "5:4", "Center"
            ),
            VideoScalePreset.entries.map { it.label }
        )
    }

    @Test
    fun `preset mapping to mpv settings`() {
        val fit = mpvScaleSettings(VideoScalePreset.BEST_FIT, 1920, 1080, 1280, 720)
        assertEquals("-1", fit.aspectOverride)
        assertEquals(0.0, fit.panscan, 0.001)
        val screen = mpvScaleSettings(VideoScalePreset.FIT_SCREEN, 1920, 1080, 1280, 720)
        assertEquals(1.0, screen.panscan, 0.001)
        val fill = mpvScaleSettings(VideoScalePreset.FILL, 1920, 1080, 640, 480)
        assertEquals(1920.0 / 1080.0, fill.aspectOverride.toDouble(), 0.001)
        val ratio = mpvScaleSettings(VideoScalePreset.RATIO_2_39, 1920, 1080, 1280, 720)
        assertEquals("2.39:1", ratio.aspectOverride)
        // Center: 640x480 video fitted into 1920x1080 scales by 2.25;
        // native size is that divided back out (negative zoom).
        val center = mpvScaleSettings(VideoScalePreset.CENTER, 1920, 1080, 640, 480)
        assertTrue(abs(center.zoomLog2 - (-1.17)) < 0.01)
        // User zoom composes on top.
        val zoomed = mpvScaleSettings(
            VideoScalePreset.BEST_FIT, 1920, 1080, 1280, 720, userZoom = 2.0
        )
        assertEquals(1.0, zoomed.zoomLog2, 0.001)
    }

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

    // -- Overlay sync rules --

    @Test
    fun `overlay bounds follow canvas and hide with owner`() {
        val bounds = overlayBounds(
            canvasShowing = true,
            canvasLocationOnScreen = Point(100, 50),
            canvasWidth = 1280,
            canvasHeight = 720,
            ownerVisible = true,
            ownerIconified = false
        )
        assertEquals(100, bounds?.x)
        assertEquals(1280, bounds?.width)
        assertNull(
            overlayBounds(true, Point(0, 0), 1280, 720, ownerVisible = false, false)
        )
        assertNull(
            overlayBounds(true, Point(0, 0), 1280, 720, ownerVisible = true, true)
        )
        assertNull(
            overlayBounds(false, Point(0, 0), 1280, 720, ownerVisible = true, false)
        )
        assertNull(
            overlayBounds(true, null, 1280, 720, ownerVisible = true, false)
        )
        assertNull(
            overlayBounds(true, Point(0, 0), 0, 720, ownerVisible = true, false)
        )
    }

    @Test
    fun `shape zones cover top bottom and side buttons only`() {
        val zones = overlayShapeZones(1280, 720)
        // Centre of the video is in no zone: it stays uncovered even
        // if alpha compositing fails entirely.
        assertTrue(zones.none { it.contains(640, 360) })
        // Top pills live in the corners; the empty top-centre spacer
        // is not window area either.
        assertTrue(zones.any { it.contains(20, 20) })
        assertTrue(zones.any { it.contains(1260, 20) })
        assertTrue(zones.none { it.contains(640, 20) })
        assertTrue(zones.none { it.contains(640, 80) })
        // Bottom seek/transport and the side buttons are covered.
        assertTrue(zones.any { it.contains(640, 700) })
        assertTrue(zones.any { it.contains(20, 360) })
        assertTrue(zones.any { it.contains(1260, 360) })
        assertTrue(overlayShapeZones(0, 720).isEmpty())
        // The render test's geometry: 640 wide, button bottom-centre,
        // sampled video point top-centre outside every zone.
        val small = overlayShapeZones(640, 441)
        assertTrue(small.none { it.contains(320, 80) })
        assertTrue(small.any { it.contains(320, 441 - 60) })
        // Density scales the zones with the face.
        val scaled = overlayShapeZones(1280, 720, density = 1.25f)
        assertTrue(scaled.any { it.contains(20, 130) })
        assertTrue(scaled.none { it.contains(640, 360) })
        // Expanded zones join only while cards / centre messages show.
        val cards = overlayShapeZones(1280, 720, expandedCards = true)
        assertTrue(cards.any { it.contains(1100, 360) })
        assertTrue(cards.none { it.contains(640, 360) })
        val centre = overlayShapeZones(1280, 720, expandedCentre = true)
        assertTrue(centre.any { it.contains(640, 360) })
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
