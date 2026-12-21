package com.drdisagree.teledrive.desktop.media.player

import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter

/**
 * Hard bound on proving one media start. A local file or loopback stream
 * that has not reported Playing/Paused (or Error) by then is treated as a
 * failed start: the caller surfaces the failure and the user can retry
 * with the Play control — instead of the session executor staying blocked
 * forever (see [startMediaBounded]).
 */
internal const val MEDIA_START_TIMEOUT_MS = 10_000L

/**
 * Bounded replacement for vlcj `MediaApi.start(mrl)` on the viewer's
 * switch path (PC 1.6.26 P4).
 *
 * `MediaApi.start()` plays the media and then waits — with NO timeout —
 * until the source reports playing or an error. The viewer's start
 * command runs on [PlayerSession]'s single-thread command executor, so
 * one start whose source never reports (a wedged input) blocks that
 * thread forever: every later command — the next switch's stop+start,
 * but also pause, seek and volume — queues behind it and never runs.
 * The ViewModel has already published the new preview by then, so the UI
 * moves while playback and the controls are dead: the field shape of
 * "in-zip video switching stops after 2 videos" (the ViewModel layer was
 * exonerated by the 4-video stepping test passing on the 1.6.25 baseline;
 * this serial executor is the only seam where one stuck native call
 * blocks all later switches).
 *
 * This helper plays the media and waits on [MediaStartLatch] for at most
 * [timeoutMs]. The wait is the only thing that changed: playback itself
 * starts with the same `play()` call, immediately — landing on a video
 * still ends in playback with no extra action (A5). On timeout the start
 * reports failure, the caller's existing failure branch surfaces it
 * (finished state, Play control retries), and the executor thread is
 * free for the next command.
 */
internal fun startMediaBounded(
    player: MediaPlayer,
    mrl: String,
    timeoutMs: Long = MEDIA_START_TIMEOUT_MS
): Boolean = startMediaBoundedOutcome(player, mrl, timeoutMs) !=
    MediaStartOutcome.FAILED

/**
 * As [startMediaBounded], but the caller also learns WHY: a very
 * short media that reports Finished before any Playing is a
 * completed playback, not a start to keep waiting on. The viewer's
 * event gate drops that pre-Playing finished (its closeEvents()
 * guard only passes once playing opened the gate), so without this
 * outcome the finished state and auto-next never fire for it
 * (2026-12-19 slice 1; v1 treated it as started and had the same
 * drop). Error and timeout are both [MediaStartOutcome.FAILED]:
 * the caller surfaces the failure within the bound, never black
 * forever.
 */
internal fun startMediaBoundedOutcome(
    player: MediaPlayer,
    mrl: String,
    timeoutMs: Long = MEDIA_START_TIMEOUT_MS,
    mediaOptions: List<String> = emptyList(),
    onPlayIssued: (() -> Unit)? = null
): MediaStartOutcome {
    // Native calls inside the player's gate (2.1.9); the latch
    // wait outside it, so transport/audio contend only for the
    // play call itself, never for the whole start proof.
    // mediaOptions ride on this item only (2.1.10: the
    // per-media :volume gain, so the new audio output is born
    // at the chosen volume like a VLC playlist switch).
    // onPlayIssued fires after play() returns, outside the
    // gate, so the caller can probe the gain readback while
    // the start proof is still waiting.
    val gate = PlayerNativeGates.gateFor(player)
    val latch = MediaStartLatch()
    val playCalled = gate.withNative {
        runCatching { player.events().addMediaPlayerEventListener(latch) }
        runCatching {
            player.media().play(mrl, *mediaOptions.toTypedArray())
        }.getOrDefault(false)
    } ?: false
    if (playCalled) runCatching { onPlayIssued?.invoke() }
    return try {
        if (!playCalled) MediaStartOutcome.FAILED else latch.awaitOutcome(timeoutMs)
    } finally {
        gate.withNative {
            runCatching { player.events().removeMediaPlayerEventListener(latch) }
        }
    }
}

/** How one bounded media start ended. */
internal enum class MediaStartOutcome {
    /** Playing or Paused reported: playback started. */
    STARTED,

    /** Finished reported before Playing: a very short media completed. */
    FINISHED,

    /** Error reported, play() refused, or the bound expired. */
    FAILED
}

/**
 * One-shot proof that a started media actually started: completes STARTED
 * on the first Playing/Paused report (a start that reaches Paused did
 * start), FINISHED on Finished (a very short media that finishes
 * immediately did start and complete), FAILED on Error.
 *
 * `stopped` is deliberately NOT terminal: this latch is registered right
 * after the outgoing media's `stop()` on the same player, and that stop's
 * asynchronous Stopped report can land inside this start's window — it
 * says nothing about the incoming media. A start that truly dies reports
 * Error; one that wedges hits the [await] timeout. Same semantics as the
 * appearance-swap StartLatch in PlayerSession, minus the stopped case
 * that is only safe there because a swap candidate has no outgoing media.
 */
internal class MediaStartLatch : MediaPlayerEventAdapter() {
    private val result = CompletableFuture<MediaStartOutcome>()

    override fun playing(mediaPlayer: MediaPlayer) = onPlaying()

    override fun paused(mediaPlayer: MediaPlayer) = onPaused()

    override fun finished(mediaPlayer: MediaPlayer) = onFinished()

    override fun error(mediaPlayer: MediaPlayer) = onError()

    override fun stopped(mediaPlayer: MediaPlayer) = onStopped()

    // The decision core, separated from the vlcj callbacks so it is
    // unit-testable without a native player (MediaPlayer is a class, not
    // an interface, so it cannot be faked with a proxy).
    internal fun onPlaying() {
        result.complete(MediaStartOutcome.STARTED)
    }

    internal fun onPaused() {
        result.complete(MediaStartOutcome.STARTED)
    }

    internal fun onFinished() {
        result.complete(MediaStartOutcome.FINISHED)
    }

    internal fun onError() {
        result.complete(MediaStartOutcome.FAILED)
    }

    internal fun onStopped() {
        // Deliberately not terminal — see the class doc.
    }

    fun await(timeoutMs: Long): Boolean =
        awaitOutcome(timeoutMs) != MediaStartOutcome.FAILED

    fun awaitOutcome(timeoutMs: Long): MediaStartOutcome =
        runCatching { result.get(timeoutMs, TimeUnit.MILLISECONDS) }
            .getOrDefault(MediaStartOutcome.FAILED)
}
