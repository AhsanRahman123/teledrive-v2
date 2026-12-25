package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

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
