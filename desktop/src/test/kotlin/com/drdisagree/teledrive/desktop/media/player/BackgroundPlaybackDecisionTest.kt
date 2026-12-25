package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    @Test
    fun `non-media viewer never claims over a parked video`() {
        // Bug-hunt HIGH-1 (2.1.22, Android H6 mirror): the PC
        // preview claimed ANY target, so opening a photo/PDF/text
        // over a parked video hid the mini bar AND its return
        // pill while playback continued. Only audio/video claim.
        val parked = "parked-video"
        val nonMedia = listOf(
            Triple(FileCategory.IMAGE, "image/jpeg", "photo.jpg"),
            Triple(FileCategory.DOCUMENT, "application/pdf", "doc.pdf"),
            Triple(FileCategory.DOCUMENT, "text/plain", "notes.txt"),
            Triple(FileCategory.DOCUMENT, "text/html", "page.html"),
            Triple(FileCategory.ARCHIVE, "application/zip", "pack.zip"),
            Triple(FileCategory.OTHER, "application/octet-stream", "blob.bin")
        )
        for ((category, mime, name) in nonMedia) {
            assertFalse(
                name,
                viewerClaimAllowed(category, mime, isParkedOwnFile = false)
            )
            val claim = viewerClaimTargetId(
                targetId = "target-$name",
                category = category,
                mimeType = mime,
                parkedMediaId = parked
            )
            assertNull(name, claim)
            // No claim stands, so the parked bar / return pill
            // stays composed over the non-media viewer.
            assertTrue(miniVideoVisible(hasParkedVideo = true, claimFileId = claim))
        }
        // A generic-MIME movie with category OTHER reaches no
        // player surface (unsupported / download-first), so its
        // name alone must not claim over the parked video.
        assertNull(
            viewerClaimTargetId(
                "generic-movie", FileCategory.OTHER,
                "application/octet-stream", parkedMediaId = parked
            )
        )
        // Still resolving (category unknown, not the parked file):
        // no claim yet.
        assertFalse(viewerClaimAllowed(null, null, isParkedOwnFile = false))
        assertNull(
            viewerClaimTargetId("resolving", null, null, parkedMediaId = parked)
        )
    }

    @Test
    fun `audio and video targets still claim and hide the mini`() {
        val parked = "parked-video"
        val media = listOf(
            Triple(FileCategory.AUDIO, "audio/mpeg", "song.mp3"),
            Triple(FileCategory.VIDEO, "video/mp4", "clip.mp4"),
            // Streamed media routes by category even when the
            // stored MIME is generic; local media routes by MIME
            // even when the category is stale. Both must claim.
            Triple(FileCategory.VIDEO, "application/octet-stream", "movie.mkv"),
            Triple(FileCategory.OTHER, "audio/flac", "song.flac")
        )
        for ((category, mime, name) in media) {
            assertTrue(
                name,
                viewerClaimAllowed(category, mime, isParkedOwnFile = false)
            )
            val claim = viewerClaimTargetId(
                targetId = "target-$name",
                category = category,
                mimeType = mime,
                parkedMediaId = parked
            )
            assertEquals(name, "target-$name", claim)
            assertFalse(miniVideoVisible(hasParkedVideo = true, claimFileId = claim))
        }
        // Expanding the parked playback itself claims at once,
        // even before its category loads.
        assertTrue(viewerClaimAllowed(null, null, isParkedOwnFile = true))
        assertEquals(
            parked,
            viewerClaimTargetId(parked, null, null, parkedMediaId = parked)
        )
        // Video switch stays fullscreen: B claimed, A may not
        // park, mini hidden; deliberate leave from B parks.
        val switchClaim = viewerClaimTargetId(
            "file-b", FileCategory.VIDEO, "video/mp4",
            parkedMediaId = null
        )
        assertEquals("file-b", switchClaim)
        assertFalse(viewerClaimAllowsPark(switchClaim, mediaId = "file-a"))
        assertTrue(viewerClaimAllowsPark(switchClaim, mediaId = "file-b"))
        assertFalse(miniVideoVisible(hasParkedVideo = true, claimFileId = switchClaim))
    }

    @Test
    fun `archive entries claim only when audio or video`() {
        // In-zip twin of HIGH-1: the pane claims the effective
        // entry; image/PDF/text entries keep the parked surface.
        val parked = "parked-video"
        assertEquals(
            "archive-entry:zip1:clip.mp4",
            viewerClaimTargetId(
                "archive-entry:zip1:clip.mp4", FileCategory.VIDEO,
                "video/mp4", parkedMediaId = parked
            )
        )
        assertEquals(
            "archive-entry:zip1:song.mp3",
            viewerClaimTargetId(
                "archive-entry:zip1:song.mp3", FileCategory.AUDIO,
                "audio/mpeg", parkedMediaId = parked
            )
        )
        for ((category, mime, name) in listOf(
            Triple(FileCategory.IMAGE, "image/png", "pic.png"),
            Triple(FileCategory.DOCUMENT, "application/pdf", "doc.pdf"),
            Triple(FileCategory.DOCUMENT, "text/plain", "readme.txt")
        )) {
            assertNull(
                name,
                viewerClaimTargetId(
                    "archive-entry:zip1:$name", category, mime,
                    parkedMediaId = parked
                )
            )
        }
    }

    @Test
    fun `archive claim ownership is exact prefix not substring`() {
        // M10: the dispose clear used claim.contains(mine), so a
        // claim whose entry path merely contained this file's id
        // (or a longer owner id sharing a prefix) could be
        // cleared by the wrong viewer.
        assertTrue(viewerClaimBelongsTo("file-a", "file-a"))
        assertTrue(
            viewerClaimBelongsTo("archive-entry:zip1:clip.mp4", "zip1")
        )
        // Nested archive: still owned by the outer archive.
        assertTrue(
            viewerClaimBelongsTo(
                "archive-entry:archive-entry:zip1:inner.zip:clip.mp4", "zip1"
            )
        )
        assertFalse(
            viewerClaimBelongsTo("archive-entry:zip12:clip.mp4", "zip1")
        )
        assertFalse(
            viewerClaimBelongsTo("archive-entry:other:zip1.mp4", "zip1")
        )
        // Nested under a different outer archive: not owned,
        // even though the owner's id appears as a later segment.
        assertFalse(
            viewerClaimBelongsTo(
                "archive-entry:archive-entry:other:inner.zip:zip1.mp4",
                "zip1"
            )
        )
        assertFalse(viewerClaimBelongsTo("file-b", "file-a"))
        assertFalse(viewerClaimBelongsTo(null, "file-a"))
        assertFalse(viewerClaimBelongsTo("file-a", null))
    }

    @Test
    fun `preview claim sites are gated in source`() {
        // Wiring pin: both claim sites in DesktopPreviewScreen
        // (screen target and archive-entry pane) must go through
        // the gate; neither may claim unconditionally again.
        val roots = listOf(
            File("src/main/kotlin"),
            File("desktop/src/main/kotlin")
        )
        val dir = roots.firstOrNull { it.isDirectory }
            ?: error("sources not found from ${File(".").absolutePath}")
        val screen = File(
            dir,
            "com/drdisagree/teledrive/desktop/ui/DesktopPreviewScreen.kt"
        ).readText()
        assertTrue(screen.split("viewerClaimTargetId(").size - 1 >= 2)
        assertFalse(screen.contains("claimViewer(claimTargetId)"))
        assertFalse(screen.contains("claimViewer(effectiveFile.id)"))
        assertFalse(screen.contains("claim.contains("))
    }
}
