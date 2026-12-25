package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.media.player.audio.LyricWord
import kotlin.math.abs

/**
 * 2.1.19 Limusic player round, pure decisions (clean-room behaviour):
 * corner arrows, cover swipe, the two mini-bar switches, word sweep,
 * lyrics text size, queue autoplay. UI reads these; tests pin them.
 */

/**
 * The large circular left/right corner arrows are gone from the audio
 * player (Pranto 2026-12-25: they covered the lyrics card edges and
 * caused accidental song changes; transport prev/next, W/E keys and
 * cover swipe remain). Every other viewer keeps its side arrows —
 * video side controls are untouched.
 */
internal fun previewSideArrowsVisible(isAudioPage: Boolean): Boolean =
    !isAudioPage

/**
 * Cover swipe: a clearly horizontal drag changes song (left = next,
 * right = previous, matching swipe-to-change-file). Vertical-dominant
 * drags (lyrics/queue scrolling) and short drags (taps, seek-thumb
 * nudges, which live on the seek bar, never the cover) do nothing.
 */
internal fun audioSwipeDirection(dxPx: Float, dyPx: Float): Int? {
    if (abs(dxPx) < 72f) return null
    if (abs(dyPx) * 2f > abs(dxPx)) return null
    return if (dxPx < 0) 1 else -1
}

/** What the shell shows for the two independent mini-bar switches. */
internal data class MiniBarVisibility(
    val videoBar: Boolean,
    val audioBar: Boolean,
    /** Hidden-but-playing video: small return pill, never a dead end. */
    val videoReturnPill: Boolean,
    /** Hidden-but-playing audio: small return pill, never a dead end. */
    val audioReturnPill: Boolean
)

/**
 * Two independent Playback settings switches — "Video floating bar"
 * and "Audio mini bar". Off hides only that bar; playback keeps
 * going and a small return pill stays so the player is always one
 * click away. Flipping a switch back on restores its bar at once,
 * mid-song. A full player surface on screen stands both bars and
 * both pills down (one control set at a time).
 */
internal fun miniBarVisibility(
    videoBarShown: Boolean,
    audioBarShown: Boolean,
    hasVideoSession: Boolean,
    hasAudioSession: Boolean,
    fullPlayerOpen: Boolean
): MiniBarVisibility = MiniBarVisibility(
    videoBar = hasVideoSession && videoBarShown && !fullPlayerOpen,
    audioBar = hasAudioSession && audioBarShown && !fullPlayerOpen,
    videoReturnPill = hasVideoSession && !videoBarShown && !fullPlayerOpen,
    audioReturnPill = hasAudioSession && !audioBarShown && !fullPlayerOpen
)

/**
 * Partial-word fill for the word-by-word sweep: how much of [word]
 * is sung at [positionMs]. [offsetMs] keeps the shipped sign
 * convention (the value added to every stamp; a per-song nudge
 * towards earlier is stored negative, exactly as before).
 */
internal fun wordSweepFraction(
    word: LyricWord,
    positionMs: Long,
    offsetMs: Long
): Float {
    val start = word.startMs + offsetMs
    val end = word.endMs + offsetMs
    if (end <= start) return if (positionMs >= start) 1f else 0f
    return ((positionMs - start).toFloat() / (end - start).toFloat())
        .coerceIn(0f, 1f)
}

/** Aa text size steps: 70% .. 150% in 15% steps, live. */
internal fun nextLyricsTextScale(current: Float, up: Boolean): Float {
    val steps = listOf(0.7f, 0.85f, 1.0f, 1.15f, 1.3f, 1.5f)
    val index = steps.indices.minByOrNull { abs(steps[it] - current) } ?: 2
    val next = if (up) index + 1 else index - 1
    return steps[next.coerceIn(0, steps.lastIndex)]
}

/**
 * Queue Autoplay: on = the queue rolls into the next song at the
 * end (the shipped behaviour); off = playback stops at this song's
 * end. Repeat-one is the user's explicit loop and still loops.
 */
internal fun audioEndedShouldAdvance(
    autoplay: Boolean,
    repeatOne: Boolean
): Boolean = autoplay || repeatOne

/**
 * ytm-rs speed rule (clean-room): the lyrics clock never runs
 * backwards. Small backward jitter from engine polls is held;
 * a real seek (error past 250 ms) snaps to truth at once.
 */
internal fun neverBackwardsPosition(
    previousMs: Long,
    candidateMs: Long
): Long = when {
    candidateMs >= previousMs -> candidateMs
    previousMs - candidateMs > 250L -> candidateMs
    else -> previousMs
}

/**
 * Offset sign shown to the user (spec + Android parity):
 * positive = lyrics earlier. The stored per-song nudge keeps its
 * shipped internal sign (added to every stamp, so earlier is
 * stored negative — existing saved nudges stay correct); only
 * the displayed number flips, so pressing Earlier shows +0.25 s
 * on PC exactly as on Android.
 */
internal fun lyricsOffsetDisplayMs(storedNudgeMs: Long): Long =
    -storedNudgeMs

/**
 * Autoplay-off song end disarms an EndOfTrack sleep timer: the
 * song it was armed for has ended, so it must not stop the next
 * song the user starts by hand. A minutes timer is time-based
 * and keeps its deadline.
 */
internal fun sleepTimerAfterAutoplayOffEnd(timer: SleepTimer): SleepTimer =
    if (timer == SleepTimer.EndOfTrack) SleepTimer.Off else timer
