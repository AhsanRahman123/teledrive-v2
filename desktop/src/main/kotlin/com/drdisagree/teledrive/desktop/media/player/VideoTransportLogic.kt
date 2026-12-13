package com.drdisagree.teledrive.desktop.media.player

import kotlin.math.abs

/**
 * Pure transport decisions kept beside the restored old player:
 * truthful play/pause intent, the seek hover chip position, and a
 * resume that must never be overwritten by an early position.
 */

/**
 * What the user asked for, independent of what the engine last
 * reported. 2.1.3 branched the toggle on the engine-event state:
 * pressing again before the event returned re-sent the same
 * command, so two presses were one press and the icon disagreed
 * with the picture. Now every press toggles the intent, the icon
 * shows the intent, and engine events reconcile it: an event that
 * matches the intent settles it; a late event from before the press
 * does not override what the user just asked.
 */
internal class PlaybackIntent {
    var intended: Boolean? = null
        private set

    /** Toggles and returns the new intended state to send. */
    fun toggle(enginePlaying: Boolean): Boolean {
        val next = !(intended ?: enginePlaying)
        intended = next
        return next
    }

    /** Records an explicit intent (sleep timer pause, replay). */
    fun set(playing: Boolean) {
        intended = playing
    }

    /** An engine report settles the intent only when it agrees. */
    fun onEngine(playing: Boolean) {
        if (intended == playing) intended = null
    }

    /** What the icon shows: the user's intent until settled. */
    fun displayed(enginePlaying: Boolean): Boolean =
        intended ?: enginePlaying

    fun reset() {
        intended = null
    }
}

/**
 * Hover chip offset above the seek bar, in dp. The chip column is
 * ~95 dp with a thumbnail and ~32 dp text-only (streamed files have
 * no thumbnail), so the offset matches the content and the chip
 * sits on the bar instead of floating up into the picture.
 */
internal fun seekChipOffsetDp(hasPreview: Boolean): Int =
    if (hasPreview) -96 else -40

internal enum class ResumeDecision {
    /** Position is at (or just past) the resume target: settled. */
    CONFIRMED,

    /** Still well below the target after the grace period: seek once. */
    RETRY,

    /** Not enough evidence yet; keep waiting, never overwrite. */
    WAIT
}

/**
 * Resume confirmation: a manual seek clears the target explicitly
 * at the seek site; this decision only confirms, retries once
 * after a grace period if playback runs well below the target
 * (the resume seek did not land), or waits.
 */
internal fun resumeDecision(
    timeMs: Long,
    targetMs: Long,
    wantsPlay: Boolean,
    elapsedSinceStartMs: Long,
    alreadyRetried: Boolean
): ResumeDecision = when {
    abs(timeMs - targetMs) < RESUME_CONFIRM_WINDOW_MS -> ResumeDecision.CONFIRMED
    timeMs in targetMs..(targetMs + RESUME_PLAYED_PAST_MS) ->
        ResumeDecision.CONFIRMED
    timeMs > targetMs + RESUME_PLAYED_PAST_MS -> ResumeDecision.CONFIRMED
    timeMs in 1 until (targetMs - RESUME_CONFIRM_WINDOW_MS) &&
        wantsPlay &&
        elapsedSinceStartMs >= RESUME_RETRY_GRACE_MS &&
        !alreadyRetried -> ResumeDecision.RETRY
    else -> ResumeDecision.WAIT
}

/**
 * A stored resume position may only be overwritten once restoration
 * has settled (confirmed, manually seeked away, or no resume
 * existed). An early/abandoned position never replaces it.
 */
internal fun shouldSaveResumePosition(
    resumeSettled: Boolean,
    timeMs: Long
): Boolean = resumeSettled && timeMs > 0L

internal const val RESUME_CONFIRM_WINDOW_MS: Long = 2_500L
internal const val RESUME_PLAYED_PAST_MS: Long = 15_000L
internal const val RESUME_RETRY_GRACE_MS: Long = 4_000L
