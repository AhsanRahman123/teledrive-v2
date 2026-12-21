package com.drdisagree.teledrive.desktop.media.player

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
