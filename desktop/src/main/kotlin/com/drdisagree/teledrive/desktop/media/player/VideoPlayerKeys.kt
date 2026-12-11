package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.ui.input.key.Key

/**
 * The video player's keyboard map as a pure decision: key + modifiers in,
 * action out. This is the old app's VLC key map restored whole (the v2
 * remapping of H/K/L/R and +/− is undone), plus the few CloudStream-face
 * additions that do not collide with it (Esc layers, Shift+R rotate —
 * plain R is repeat-all again, and mirror lives in the aspect card now
 * that H hides/shows the controls).
 *
 * Every action here is also reachable from a visible control; keys are
 * shortcuts, never the only path.
 */
internal enum class PlayerKeyAction {
    TOGGLE_PLAY,
    PLAY,
    PAUSE,
    STOP,
    DELETE,
    TOGGLE_CONTROLS,
    PIN_CONTROLS,
    TOGGLE_FULLSCREEN,
    EXIT_FULLSCREEN_OR_CLOSE,
    NEXT,
    PREVIOUS,
    VOLUME_UP,
    VOLUME_DOWN,
    TOGGLE_MUTE,
    SPEED_UP_COARSE,
    SPEED_DOWN_COARSE,
    SPEED_UP_FINE,
    SPEED_DOWN_FINE,
    SPEED_RESET,
    SEEK_SHORT_BACK,
    SEEK_SHORT_FORWARD,
    SEEK_INTERVAL_BACK,
    SEEK_INTERVAL_FORWARD,
    SEEK_3S_BACK,
    SEEK_3S_FORWARD,
    SEEK_10S_BACK,
    SEEK_10S_FORWARD,
    SEEK_60S_BACK,
    SEEK_60S_FORWARD,
    SEEK_300S_BACK,
    SEEK_300S_FORWARD,
    REPEAT_ALL_TOGGLE,
    REPEAT_ONE_TOGGLE,
    SHUFFLE_TOGGLE,
    CYCLE_AUDIO_TRACK,
    CYCLE_SUBTITLE_TRACK,
    CYCLE_SUBTITLE_TRACK_REVERSE,
    TOGGLE_SUBTITLES,
    AUDIO_DELAY_DOWN,
    AUDIO_DELAY_UP,
    SUBTITLE_DELAY_DOWN,
    SUBTITLE_DELAY_UP,
    SNAPSHOT,
    SUBTITLE_SETTINGS,
    ASPECT_ZOOM,
    ASPECT_FIT,
    ASPECT_CYCLE,
    ASPECT_FIT_FILL_TOGGLE,
    ROTATE
}

internal fun playerKeyAction(
    key: Key,
    ctrl: Boolean,
    alt: Boolean,
    shift: Boolean
): PlayerKeyAction? {
    val plain = !ctrl && !alt && !shift
    return when {
        // Transport.
        key == Key.Spacebar && plain -> PlayerKeyAction.TOGGLE_PLAY
        key == Key.MediaPlayPause -> PlayerKeyAction.TOGGLE_PLAY
        key == Key.MediaPlay -> PlayerKeyAction.PLAY
        key == Key.MediaPause -> PlayerKeyAction.PAUSE
        key == Key.MediaStop -> PlayerKeyAction.STOP
        key == Key.S && plain -> PlayerKeyAction.STOP
        key == Key.MediaNext -> PlayerKeyAction.NEXT
        key == Key.MediaPrevious -> PlayerKeyAction.PREVIOUS
        key == Key.Delete && plain -> PlayerKeyAction.DELETE

        // Control visibility (old app): H toggles, C pins.
        key == Key.H && plain -> PlayerKeyAction.TOGGLE_CONTROLS
        key == Key.C && plain -> PlayerKeyAction.PIN_CONTROLS

        // Fullscreen.
        key == Key.F && plain -> PlayerKeyAction.TOGGLE_FULLSCREEN
        key == Key.Escape && plain -> PlayerKeyAction.EXIT_FULLSCREEN_OR_CLOSE

        // Volume and mute. +/− are speed again (old map), not volume.
        key == Key.DirectionUp && !alt && !shift -> PlayerKeyAction.VOLUME_UP
        key == Key.DirectionDown && !alt && !shift -> PlayerKeyAction.VOLUME_DOWN
        key == Key.M && plain -> PlayerKeyAction.TOGGLE_MUTE

        // Speed: +/− coarse (×/÷1.5), [ ] fine, = reset.
        (key == Key.Plus && !ctrl && !alt) ||
            (key == Key.Equals && shift && !ctrl && !alt) ||
            (key == Key.NumPadAdd && !ctrl && !alt) ->
            PlayerKeyAction.SPEED_UP_COARSE
        key == Key.Minus && plain -> PlayerKeyAction.SPEED_DOWN_COARSE
        key == Key.NumPadSubtract && plain -> PlayerKeyAction.SPEED_DOWN_COARSE
        key == Key.RightBracket && plain -> PlayerKeyAction.SPEED_UP_FINE
        key == Key.LeftBracket && plain -> PlayerKeyAction.SPEED_DOWN_FINE
        key == Key.Equals && plain -> PlayerKeyAction.SPEED_RESET

        // Seeks: P/N short, plain arrows the chosen interval,
        // modifier arrows the old fixed jumps.
        key == Key.P && plain -> PlayerKeyAction.SEEK_SHORT_BACK
        key == Key.N && plain -> PlayerKeyAction.SEEK_SHORT_FORWARD
        key == Key.DirectionLeft && plain -> PlayerKeyAction.SEEK_INTERVAL_BACK
        key == Key.DirectionRight && plain -> PlayerKeyAction.SEEK_INTERVAL_FORWARD
        key == Key.DirectionLeft && shift && !ctrl && !alt ->
            PlayerKeyAction.SEEK_3S_BACK
        key == Key.DirectionRight && shift && !ctrl && !alt ->
            PlayerKeyAction.SEEK_3S_FORWARD
        key == Key.DirectionLeft && alt && !ctrl && !shift ->
            PlayerKeyAction.SEEK_10S_BACK
        key == Key.DirectionRight && alt && !ctrl && !shift ->
            PlayerKeyAction.SEEK_10S_FORWARD
        key == Key.DirectionLeft && ctrl && !alt && !shift ->
            PlayerKeyAction.SEEK_60S_BACK
        key == Key.DirectionRight && ctrl && !alt && !shift ->
            PlayerKeyAction.SEEK_60S_FORWARD
        key == Key.DirectionLeft && ctrl && alt && !shift ->
            PlayerKeyAction.SEEK_300S_BACK
        key == Key.DirectionRight && ctrl && alt && !shift ->
            PlayerKeyAction.SEEK_300S_FORWARD

        // Queue modes.
        key == Key.R && plain -> PlayerKeyAction.REPEAT_ALL_TOGGLE
        key == Key.R && shift && !ctrl && !alt -> PlayerKeyAction.ROTATE
        key == Key.L && plain -> PlayerKeyAction.REPEAT_ONE_TOGGLE
        key == Key.U && plain -> PlayerKeyAction.SHUFFLE_TOGGLE

        // Tracks and sync.
        key == Key.B && plain -> PlayerKeyAction.CYCLE_AUDIO_TRACK
        key == Key.V && plain -> PlayerKeyAction.CYCLE_SUBTITLE_TRACK
        key == Key.V && alt && !ctrl && !shift ->
            PlayerKeyAction.CYCLE_SUBTITLE_TRACK_REVERSE
        key == Key.V && shift && !ctrl && !alt -> PlayerKeyAction.TOGGLE_SUBTITLES
        key == Key.J && plain -> PlayerKeyAction.AUDIO_DELAY_DOWN
        key == Key.K && plain -> PlayerKeyAction.AUDIO_DELAY_UP
        key == Key.G && plain -> PlayerKeyAction.SUBTITLE_DELAY_DOWN
        key == Key.H && ctrl && !alt && !shift ->
            PlayerKeyAction.SUBTITLE_DELAY_UP

        // Snapshot and subtitle settings.
        key == Key.S && shift && !ctrl && !alt -> PlayerKeyAction.SNAPSHOT
        key == Key.S && ctrl && shift && !alt -> PlayerKeyAction.SUBTITLE_SETTINGS

        // Aspect (VLC letters): Z zoom, Shift+Z fit, A cycle, O fit/fill.
        key == Key.Z && plain -> PlayerKeyAction.ASPECT_ZOOM
        key == Key.Z && shift && !ctrl && !alt -> PlayerKeyAction.ASPECT_FIT
        key == Key.A && plain -> PlayerKeyAction.ASPECT_CYCLE
        key == Key.O && plain -> PlayerKeyAction.ASPECT_FIT_FILL_TOGGLE

        else -> null
    }
}

/** Old app seek/speed/sync step sizes, restored exactly. */
internal object PlayerKeySteps {
    const val SHORT_SEEK_MS = 5_000L
    const val VOLUME_STEP = 5
    const val FINE_RATE_STEP = 0.05f
    const val COARSE_RATE_FACTOR = 1.5f
    const val SYNC_STEP_SECONDS = 0.05
    const val MIN_RATE = 0.25f
    const val MAX_RATE = 3.0f
}
