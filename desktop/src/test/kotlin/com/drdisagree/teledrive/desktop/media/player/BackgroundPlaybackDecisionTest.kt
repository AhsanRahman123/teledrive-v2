package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Background-play toggle on the song screen too (2.1.10):
 * one shared persisted setting for video and audio. On =
 * leaving keeps playing (mini player); off = leaving stops.
 * Gate rows: both states x both players (the decision is
 * shared), persistence across restart (preference seam),
 * leaving via back/close/switch (superseded surface).
 */
class BackgroundPlaybackDecisionTest {

    @Test
    fun `on keeps playing when leaving either player`() {
        assertEquals(
            BackgroundLeaveAction.KEEP_PLAYING,
            backgroundLeaveAction(
                backgroundPlaybackEnabled = true,
                hasSession = true,
                finished = false
            )
        )
    }

    @Test
    fun `off stops when leaving either player`() {
        assertEquals(
            BackgroundLeaveAction.STOP,
            backgroundLeaveAction(
                backgroundPlaybackEnabled = false,
                hasSession = true,
                finished = false
            )
        )
    }

    @Test
    fun `finished with background on does nothing, off stops and clears`() {
        assertEquals(
            BackgroundLeaveAction.NONE,
            backgroundLeaveAction(true, hasSession = true, finished = true)
        )
        assertEquals(
            BackgroundLeaveAction.STOP,
            backgroundLeaveAction(false, hasSession = true, finished = true)
        )
        for (enabled in listOf(true, false)) {
            assertEquals(
                BackgroundLeaveAction.NONE,
                backgroundLeaveAction(enabled, hasSession = false, finished = false)
            )
        }
    }

    @Test
    fun `switch to a new surface supersedes the old leave`() {
        // Leaving via switch: the new full player owns
        // playback; the old surface must not stop it even
        // with background playback off.
        for (enabled in listOf(true, false)) {
            assertEquals(
                BackgroundLeaveAction.NONE,
                backgroundLeaveAction(
                    backgroundPlaybackEnabled = enabled,
                    hasSession = true,
                    finished = false,
                    supersededByNewSurface = true
                )
            )
        }
    }

    @Test
    fun `shared preference defaults off and toggles as one value`() {
        // Persistence seam: one field both players read/write;
        // SettingsRepository stores it under BACKGROUND_PLAYBACK
        // and restores it on restart (existing video behaviour).
        val defaults = UserPreferences()
        assertFalse(defaults.backgroundPlayback)
        val on = defaults.copy(backgroundPlayback = true)
        assertTrue(on.backgroundPlayback)
        val offAgain = on.copy(backgroundPlayback = false)
        assertFalse(offAgain.backgroundPlayback)
    }

    @Test
    fun `four combinations close player versus close bar`() {
        // 2.1.11 field correction: toggle ON, closing the
        // player stopped the song while the bottom bar stood.
        // Rule: ON + close player = keeps playing in the
        // bottom pill/bar (mini controls keep working);
        // OFF + close player = stops; closing the bar itself
        // always stops (service.stop from the bar's own close,
        // independent of the toggle).
        assertEquals(
            BackgroundLeaveAction.KEEP_PLAYING,
            backgroundLeaveAction(
                backgroundPlaybackEnabled = true,
                hasSession = true, finished = false
            )
        )
        assertEquals(
            BackgroundLeaveAction.STOP,
            backgroundLeaveAction(
                backgroundPlaybackEnabled = false,
                hasSession = true, finished = false
            )
        )
        // Expanded-from-mini face must receive the same toggle
        // value (the bug was its default OFF): the decision
        // with the real pref ON never stops on close.
        val prefs = UserPreferences(backgroundPlayback = true)
        assertEquals(
            BackgroundLeaveAction.KEEP_PLAYING,
            backgroundLeaveAction(
                backgroundPlaybackEnabled = prefs.backgroundPlayback,
                hasSession = true, finished = false
            )
        )
    }

    @Test
    fun `paused or buffering video still has a session to park`() {
        assertTrue(videoHasSession(playing = false, durationMs = 60_000, buffering = false))
        assertTrue(videoHasSession(playing = false, durationMs = 0, buffering = true))
        assertTrue(videoHasSession(playing = true, durationMs = 0, buffering = false))
        assertFalse(videoHasSession(playing = false, durationMs = 0, buffering = false))
        // Paused + background on parks instead of releasing.
        assertEquals(
            BackgroundLeaveAction.KEEP_PLAYING,
            backgroundLeaveAction(
                backgroundPlaybackEnabled = true,
                hasSession = videoHasSession(false, 60_000, false),
                finished = false
            )
        )
    }

    @Test
    fun `toggle then close immediately reads the new value`() {
        // Guardian F5: persisted write is async; the leave
        // decision must read the synchronous local toggle.
        val state = BackgroundToggleState(persistedInitial = false)
        assertFalse(state.effective)
        state.onToggle(true)
        // Close immediately, before any persisted emission:
        assertTrue(state.effective)
        assertEquals(
            BackgroundLeaveAction.KEEP_PLAYING,
            backgroundLeaveAction(
                backgroundPlaybackEnabled = state.effective,
                hasSession = true, finished = false
            )
        )
        // Stale persisted echo does not mask the toggle.
        state.onPersisted(false)
        assertTrue(state.effective)
        // Agreement clears the override; persisted owns it.
        state.onPersisted(true)
        assertTrue(state.effective)
        // Toggle OFF then close immediately stops.
        state.onToggle(false)
        assertFalse(state.effective)
        assertEquals(
            BackgroundLeaveAction.STOP,
            backgroundLeaveAction(
                backgroundPlaybackEnabled = state.effective,
                hasSession = true, finished = false
            )
        )
        state.onPersisted(true)
        assertFalse(state.effective)
        state.onPersisted(false)
        assertFalse(state.effective)
    }

    @Test
    fun `video switch claim supersedes park and hides mini`() {
        // 2.1.19 video-switch regression (parity with Android
        // vc265): switching A -> B inside the full player disposed
        // A's player composable while B was still resolving, and
        // the dispose-time park put A in the mini bar over B's
        // Opening page. The preview now claims the switch target
        // before the old player disposes: A may not park, the mini
        // stays hidden while the viewer claims any file, and only
        // a deliberate leave (claim still on the playing file, or
        // already cleared by the preview leaving) parks.
        assertFalse(viewerClaimAllowsPark(claimFileId = "file-b", mediaId = "file-a"))
        assertFalse(viewerClaimAllowsPark(claimFileId = "file-c", mediaId = "file-b"))
        assertTrue(viewerClaimAllowsPark(claimFileId = "file-b", mediaId = "file-b"))
        assertTrue(viewerClaimAllowsPark(claimFileId = null, mediaId = "file-b"))
        // An unidentified session never parks under a claim.
        assertFalse(viewerClaimAllowsPark(claimFileId = "file-b", mediaId = ""))

        assertFalse(miniVideoVisible(hasParkedVideo = true, claimFileId = "file-b"))
        assertFalse(miniVideoVisible(hasParkedVideo = true, claimFileId = "file-a"))
        assertTrue(miniVideoVisible(hasParkedVideo = true, claimFileId = null))
        assertFalse(miniVideoVisible(hasParkedVideo = false, claimFileId = null))
    }
}
