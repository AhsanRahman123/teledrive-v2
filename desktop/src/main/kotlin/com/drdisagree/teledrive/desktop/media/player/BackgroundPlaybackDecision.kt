package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.domain.model.FileCategory

/**
 * One shared, persisted background-playback setting for the
 * video and song players (UserPreferences.backgroundPlayback,
 * default off): the toggle in either player's options panel
 * writes the same preference, so both players always agree
 * and the choice survives restart.
 *
 * Leaving a player (back, close, switch away):
 * - on: playback keeps going — video parks into the mini
 *   player, the song keeps playing in the mini player.
 * - off: leaving stops playback — video is released, the
 *   song service stops and its mini player goes away.
 *
 * A switch that already opened a new full player surface
 * supersedes the old surface's leave: the new surface owns
 * playback and the old one must not stop it.
 */
internal enum class BackgroundLeaveAction {
    /** Keep playing in the background / mini player. */
    KEEP_PLAYING,

    /** Stop playback on leave. */
    STOP,

    /** Nothing to do (finished, or superseded by a new surface). */
    NONE
}

internal fun backgroundLeaveAction(
    backgroundPlaybackEnabled: Boolean,
    hasSession: Boolean,
    finished: Boolean,
    supersededByNewSurface: Boolean = false
): BackgroundLeaveAction = when {
    supersededByNewSurface -> BackgroundLeaveAction.NONE
    !hasSession -> BackgroundLeaveAction.NONE
    // Off stops/clears even a finished session (G6): leaving
    // a finished song with background-play off left the mini
    // player standing.
    !backgroundPlaybackEnabled -> BackgroundLeaveAction.STOP
    finished -> BackgroundLeaveAction.NONE
    else -> BackgroundLeaveAction.KEEP_PLAYING
}

/**
 * 2.1.19 video-switch fix (parity with Android vc265): the
 * preview claims the file it is showing — route target on entry,
 * switch target the moment the index moves — before the old
 * player's composable disposes. A disposing player may park only
 * when the claim still names it (deliberate leave from that
 * video) or no claim stands (preview already gone). A claim
 * naming another file means a switch superseded this player:
 * it releases, never parks into the mini bar over the resolving
 * target's Opening page. An unidentified session never parks
 * under a claim.
 */
internal fun viewerClaimAllowsPark(claimFileId: String?, mediaId: String): Boolean =
    claimFileId == null || (mediaId.isNotBlank() && claimFileId == mediaId)

/**
 * The mini video bar shows only for a parked video with no
 * viewer claiming a file: while the full viewer is open (switch
 * target resolving, or re-expanding the parked video) the mini
 * must not overlay the Opening/black frame.
 */
internal fun miniVideoVisible(hasParkedVideo: Boolean, claimFileId: String?): Boolean =
    hasParkedVideo && claimFileId == null

/**
 * Bug-hunt HIGH-1 (2.1.22, mirror of Android H6
 * viewerClaimAllowed): the viewer claims the full-player
 * surface (hiding the mini bar and its return pill) ONLY for
 * audio/video targets. Claiming over a photo/PDF/text/HTML/
 * archive page hid the only visible control surface while a
 * parked video kept playing behind the viewer, with no return
 * pill. Expanding the parked playback itself claims at once
 * even before its category loads — it is media by definition,
 * and the mini must hide over the Opening frame. Unknown
 * category (still resolving, not the parked file): no claim
 * yet; the claim lands when the target proves media.
 *
 * The gate covers exactly the surfaces that can play:
 * streamed media routes by category, local media by MIME
 * (PreviewContentResolver). A generic-MIME movie with
 * category OTHER reaches neither player (unsupported /
 * download-first), so its name alone must not claim and
 * hide the parked surface over a page that cannot play.
 */
internal fun viewerClaimAllowed(
    category: FileCategory?,
    mimeType: String?,
    isParkedOwnFile: Boolean
): Boolean = isParkedOwnFile ||
    category == FileCategory.AUDIO ||
    category == FileCategory.VIDEO ||
    mimeType?.let { MimeTypes.isAudio(it) || MimeTypes.isVideo(it) } == true

/** The claim this target may stand, or null when it may not claim. */
internal fun viewerClaimTargetId(
    targetId: String,
    category: FileCategory?,
    mimeType: String?,
    parkedMediaId: String?
): String? = if (
    viewerClaimAllowed(
        category = category,
        mimeType = mimeType,
        isParkedOwnFile = parkedMediaId != null && parkedMediaId == targetId
    )
) {
    targetId
} else {
    null
}

/**
 * Whether [claimFileId] is owned by the viewer showing
 * [ownerFileId]: the file itself, or an archive entry under
 * it (`archive-entry:<owner>:<path>`). A nested entry stacks
 * the prefix (`archive-entry:archive-entry:<owner>:<inner
 * archive>:<path>`, because the inner archive's own entry id
 * becomes the owner key), so consecutive prefixes strip
 * before the owner is judged. Exact segment, never substring
 * (M10): an entry path merely containing the owner's id, or
 * a longer owner id sharing a prefix, is not this viewer's
 * claim to clear.
 */
internal fun viewerClaimBelongsTo(
    claimFileId: String?,
    ownerFileId: String?
): Boolean {
    if (claimFileId == null || ownerFileId == null) return false
    if (claimFileId == ownerFileId) return true
    var rest: String = claimFileId
    while (rest.startsWith("archive-entry:")) {
        rest = rest.removePrefix("archive-entry:")
        if (rest == ownerFileId || rest.startsWith("$ownerFileId:")) {
            return true
        }
    }
    return false
}

/**
 * A video session exists while media is loaded — playing,
 * paused, or buffering (G6). Gating park on `playing` alone
 * released a paused/buffering video with background-play on.
 */
internal fun videoHasSession(
    playing: Boolean,
    durationMs: Long,
    buffering: Boolean
): Boolean = playing || durationMs > 0L || buffering

/**
 * Synchronous read-your-write for the background toggle
 * (guardian F5): the persisted write is async (IO launch ->
 * prefs flow -> recompose), so toggle-ON-then-close-immediately
 * used to read the stale OFF and stop the song/video. The
 * toggle lands in local state FIRST, synchronously; every
 * leave decision reads [effective]; persistence catches up
 * behind it and clears the override once it agrees. An
 * external persisted change never masks a toggle still in
 * flight, and a failed write leaves the user's choice standing
 * for the session.
 */
internal class BackgroundToggleState(persistedInitial: Boolean) {
    private var persisted by mutableStateOf(persistedInitial)
    private var localOverride by mutableStateOf<Boolean?>(null)

    /** What every leave decision and toggle UI must read. */
    val effective: Boolean
        get() = localOverride ?: persisted

    /** The user flipped the toggle: effective at once. */
    fun onToggle(enabled: Boolean) {
        localOverride = enabled
    }

    /** The persisted value emitted; agreement clears override. */
    fun onPersisted(enabled: Boolean) {
        persisted = enabled
        if (localOverride == enabled) localOverride = null
    }
}

@Composable
internal fun rememberBackgroundToggleState(
    persisted: Boolean
): BackgroundToggleState {
    val state = remember { BackgroundToggleState(persisted) }
    LaunchedEffect(persisted) { state.onPersisted(persisted) }
    return state
}
