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
