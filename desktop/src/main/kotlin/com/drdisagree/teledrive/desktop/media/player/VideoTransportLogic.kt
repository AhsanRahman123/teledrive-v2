package com.drdisagree.teledrive.desktop.media.player

import kotlin.math.abs

/**
 * Pure transport decisions behind the 2.1.4 video fixes, kept out of
 * the composable so each one is testable against his exact sequence:
 * repeated play presses before the engine answers, hover over the
 * seek bar, a starved seek after the first frame, and a resume that
 * must never be overwritten by an early position.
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
 * Hover over the seek bar shows the chip/thumbnail only. A seek
 * scrub may only come from an actual press/drag or keyboard focus —
 * never from hover, even if a drag state sticks (2.1.3: the picture
 * followed his cursor and pressing did not commit).
 */
internal fun seekScrubAllowed(
    pointerPressed: Boolean,
    focused: Boolean
): Boolean = pointerPressed || focused

/**
 * Hover chip offset above the seek bar, in dp. The chip column is
 * ~95 dp with a thumbnail and ~32 dp text-only (streamed files have
 * no thumbnail); 2.1.3 used a fixed -84 dp for both, so the
 * text-only chip floated ~50 dp up into the picture. The offset now
 * matches the content, and the chip lives in a zero-height overlay
 * so hovering never moves the bar layout.
 */
internal fun seekChipOffsetDp(hasPreview: Boolean): Int =
    if (hasPreview) -96 else -40

/**
 * Post-first-frame starvation: playback is wanted, a frame exists,
 * but the position has not advanced for [thresholdMs]. 2.1.3 had no
 * buffering state after the first frame, so a starved seek showed a
 * frozen frame with a Pause icon and no numbers or recovery.
 */
internal class StarvationDetector(
    private val thresholdMs: Long = STARVATION_THRESHOLD_MS
) {
    private var lastTimeMs: Long = -1L
    private var lastAdvanceAtMs: Long = 0L
    private var recoverySpent: Boolean = false

    /**
     * Samples the position; returns true while starved. The first
     * starved sample of an episode also arms [consumeRecovery].
     */
    fun sample(
        nowMs: Long,
        timeMs: Long,
        wantsPlay: Boolean,
        finished: Boolean,
        durationMs: Long
    ): Boolean {
        if (!wantsPlay || finished) {
            reset(nowMs, timeMs)
            return false
        }
        if (durationMs > 0L && timeMs >= durationMs - END_MARGIN_MS) {
            reset(nowMs, timeMs)
            return false
        }
        if (lastTimeMs < 0L || timeMs != lastTimeMs) {
            lastTimeMs = timeMs
            lastAdvanceAtMs = nowMs
            recoverySpent = false
            return false
        }
        return nowMs - lastAdvanceAtMs >= thresholdMs
    }

    /**
     * True exactly once per starvation episode: the moment to
     * re-request the live download window (in place, never a
     * re-target fighting the live reader).
     */
    fun consumeRecovery(): Boolean {
        if (recoverySpent) return false
        recoverySpent = true
        return true
    }

    fun reset(nowMs: Long = 0L, timeMs: Long = -1L) {
        lastTimeMs = timeMs
        lastAdvanceAtMs = nowMs
        recoverySpent = false
    }

    companion object {
        const val STARVATION_THRESHOLD_MS: Long = 2_500L
        const val END_MARGIN_MS: Long = 1_000L
    }
}

internal enum class ResumeDecision {
    /** Position is at (or just past) the resume target: settled. */
    CONFIRMED,

    /** Still well below the target after the grace period: seek once. */
    RETRY,

    /** Not enough evidence yet; keep waiting, never overwrite. */
    WAIT
}

/**
 * Resume confirmation without the 2.1.3 misclassification: a >2 s
 * jump between delivered positions (normal when events are delayed
 * or conflated) was read as a manual seek, restoration was
 * abandoned, and the early position overwrote the stored one. A
 * manual seek now clears the target explicitly at the seek site;
 * this decision only confirms, retries once after a grace period
 * (the start-time may still be buffering), or waits.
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
