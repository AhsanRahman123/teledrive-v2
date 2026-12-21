package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.common.SafeLog
import java.util.IdentityHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer

/**
 * Per-player gate + detach registry and the one tracked
 * teardown path (2.1.9 crash C1), shared by [PlayerSession]
 * and [BackgroundPlayback] so a parked player's release obeys
 * exactly the same rules as a viewer's.
 *
 * Entries are tombstones: they stay after teardown with
 * released=true, so a late event-callback status read finds
 * the released gate and skips, instead of minting a fresh
 * unreleased gate for a freed player. One small entry per
 * native player ever created.
 */
internal object PlayerNativeGates {
    private class Entry(
        val gate: PlayerNativeGate,
        val detach: (EmbeddedMediaPlayer) -> Unit
    )

    private val entries = IdentityHashMap<MediaPlayer, Entry>()

    @Synchronized
    fun register(
        player: EmbeddedMediaPlayer,
        detach: (EmbeddedMediaPlayer) -> Unit
    ): PlayerNativeGate {
        val existing = entries[player]
        if (existing != null) return existing.gate
        val gate = PlayerNativeGate()
        entries[player] = Entry(gate, detach)
        return gate
    }

    @Synchronized
    fun gateFor(player: MediaPlayer): PlayerNativeGate =
        entries.getOrPut(player) {
            Entry(PlayerNativeGate()) {}
        }.gate

    @Synchronized
    internal fun detachFor(
        player: MediaPlayer
    ): ((EmbeddedMediaPlayer) -> Unit)? = entries[player]?.detach

    /** Bounded status read for event callbacks; null when busy/released. */
    fun <T> tryRead(player: MediaPlayer, block: () -> T): T? =
        gateFor(player).tryWithNative(EVENT_READ_TIMEOUT_MS, block)

    private const val EVENT_READ_TIMEOUT_MS = 100L
}

/**
 * Serialized, tracked native teardown on one dedicated thread:
 * detach listener + video surface first, then stop, then
 * release — all inside the player's gate, so release never
 * overlaps a gated native call and no callback can enter a
 * released player through the listener/surface. Completion is
 * registered with [PlayerTeardownTracker] before the work is
 * queued, so a new session's bounded wait sees it. If the gate
 * stays busy past the bound the player (and its dedicated
 * factory, via [VlcFactoryLifecycle] never hearing about it)
 * is leaked, never freed under live calls.
 */
internal object PlayerTeardown {
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "PlayerTeardown").apply { isDaemon = true }
    }

    private const val GATE_TIMEOUT_MS = 5_000L

    /**
     * Quiet window after the last setVolume/mute before stop()
     * (2.1.11): the 2.1.10 crash teardown stopped/released a
     * player whose audio output had been re-gained <1 s
     * earlier with a ramp still active.
     */
    internal const val AUDIO_QUIET_WINDOW_MS = 200L
    internal const val AUDIO_QUIET_MAX_WAIT_MS = 1_000L

    /** Bounded join for the audio executor before retire. */
    internal const val AUDIO_QUIESCE_BOUND_MS = 2_000L
    private const val TAG = "PlayerTeardown"

    fun retire(player: MediaPlayer, dedicatedFactory: MediaPlayerFactory?) {
        retire(player, dedicatedFactory, quiesce = null)
    }

    /**
     * Retire after quiescing the session's audio executor
     * (2.1.11 fix 1): [quiesce] runs FIRST on the teardown
     * thread — it drain-joins any in-flight volume runner —
     * and only then are detach/stop/release queued behind it
     * in this same task. Retire is therefore never queued
     * ahead of a live ramp, and the audio executor is never
     * shutdownNow mid-native-call without a bounded join.
     * Completion is tracked from registration, so a new
     * session's prior-teardown wait covers the quiesce too.
     */
    fun retire(
        player: MediaPlayer,
        dedicatedFactory: MediaPlayerFactory?,
        quiesce: (() -> Unit)?
    ) {
        val gate = PlayerNativeGates.gateFor(player)
        val detach = PlayerNativeGates.detachFor(player)
        val tracked = PlayerTeardownTracker.register()
        SafeLog.d(TAG, "retire queued quiesce=${quiesce != null}")
        runCatching {
            executor.execute {
                val freed = runRetireSequence(
                    quiesce = {
                        if (quiesce != null) {
                            runCatching { quiesce() }
                            SafeLog.d(TAG, "audio quiesced before retire")
                        }
                    },
                    teardown = {
                        gate.teardown(GATE_TIMEOUT_MS) {
                            val embedded =
                                player as? EmbeddedMediaPlayer
                            if (embedded != null && detach != null) {
                                runCatching { detach(embedded) }
                                SafeLog.d(
                                    TAG, "listener+surface detached"
                                )
                            }
                            // Quiet window: no stop() while the
                            // audio output is still settling from
                            // the last gain change.
                            val quiet = gate.awaitAudioQuietWindow(
                                AUDIO_QUIET_WINDOW_MS,
                                AUDIO_QUIET_MAX_WAIT_MS
                            )
                            if (!quiet) {
                                SafeLog.w(
                                    TAG,
                                    "audio quiet window not reached; " +
                                        "stopping anyway after bound"
                                )
                            }
                            runCatching { player.controls().stop() }
                            runCatching { player.release() }
                            SafeLog.d(TAG, "player released")
                        }
                    }
                )
                if (freed) {
                    if (dedicatedFactory != null) {
                        VlcFactoryLifecycle.onPlayerReleased(
                            dedicatedFactory, player
                        )
                    }
                } else {
                    // Leak-not-free only here: the gate stayed
                    // busy past its bound, so freeing could
                    // overlap a live native call.
                    SafeLog.w(
                        TAG,
                        "teardown gate busy past bound; " +
                            "leaking player instead of freeing it"
                    )
                }
                tracked.complete(freed)
            }
        }.onFailure {
            gate.markReleased()
            tracked.complete(false)
        }
        if (dedicatedFactory != null) {
            VlcFactoryLifecycle.retire(dedicatedFactory)
        }
    }

    /**
     * Quiesce-only for a disposing session with no player to
     * retire (parked/null): still drain-joins the audio
     * executor on the teardown thread instead of
     * shutdownNow from the UI thread.
     */
    fun quiesceOnly(quiesce: () -> Unit) {
        runCatching {
            executor.execute { runCatching { quiesce() } }
        }
    }
}

/**
 * Retire ordering, extracted for unit tests: quiesce (audio
 * drain-join) completes before teardown (detach/stop/release)
 * begins. Returns teardown's freed verdict.
 */
internal fun runRetireSequence(
    quiesce: () -> Unit,
    teardown: () -> Boolean
): Boolean {
    quiesce()
    return teardown()
}

/**
 * In-viewer stop ordering (guardian F2), extracted for unit
 * tests: cancel the ramp + quiesce applies FIRST, join the
 * audio runner (bounded; a survivor's applies are already
 * generation/token/quiesce-invalid), wait the quiet window
 * after the last audio native call, re-check validity, and
 * only then stop(). [endQuiesce] always runs, even when the
 * stop is skipped as superseded. True when stop() ran.
 */
internal fun runStopSequence(
    beginQuiesce: () -> Unit,
    joinRunner: () -> Boolean,
    awaitQuiet: () -> Boolean,
    stillValid: () -> Boolean,
    stop: () -> Unit,
    endQuiesce: () -> Unit,
    log: (String) -> Unit = { SafeLog.w("PlayerTeardown", it) }
): Boolean {
    beginQuiesce()
    try {
        if (!joinRunner()) {
            log(
                "audio runner did not join before in-viewer " +
                    "stop; its applies are quiesce-invalid"
            )
        }
        if (!awaitQuiet()) {
            log(
                "audio quiet window not reached before " +
                    "in-viewer stop; stopping anyway after bound"
            )
        }
        if (!stillValid()) return false
        stop()
        return true
    } finally {
        endQuiesce()
    }
}

/**
 * Drain-joins a session audio executor (2.1.11 fix 1): queued
 * tasks are dropped (they would only abort as stale), the
 * in-flight volume runner is joined for up to [boundMs] —
 * runners check the disposing flag between steps, so they
 * exit at the next step boundary — and only past the bound
 * is shutdownNow used, followed by a second bounded join.
 * Never shutdownNow mid-native-call without a join first.
 * True when the executor terminated.
 */
internal fun quiesceAudioExecutor(
    audioExecutor: ExecutorService,
    boundMs: Long = PlayerTeardown.AUDIO_QUIESCE_BOUND_MS,
    log: (String) -> Unit = { SafeLog.w("PlayerTeardown", it) }
): Boolean {
    // Drop queued tasks without interrupting the in-flight
    // runner. Executors.newSingleThreadExecutor wraps the pool
    // in a delegated executor, so unwrap it reflectively; a
    // plain shutdown() would let queued volume tasks run
    // during the drain, into the teardown.
    val pool = audioExecutor as? ThreadPoolExecutor
        ?: runCatching {
            var cls: Class<*>? = audioExecutor.javaClass
            var found: ThreadPoolExecutor? = null
            while (cls != null && found == null) {
                found = runCatching {
                    val field = cls!!.getDeclaredField("e")
                    field.isAccessible = true
                    field.get(audioExecutor) as? ThreadPoolExecutor
                }.getOrNull()
                cls = cls.superclass
            }
            found
        }.getOrNull()
    pool?.queue?.clear()
    audioExecutor.shutdown()
    val drained = runCatching {
        audioExecutor.awaitTermination(boundMs, TimeUnit.MILLISECONDS)
    }.getOrDefault(false)
    if (drained) return true
    log(
        "audio executor did not drain within ${boundMs}ms; " +
            "interrupting and joining again"
    )
    audioExecutor.shutdownNow()
    return runCatching {
        audioExecutor.awaitTermination(boundMs, TimeUnit.MILLISECONDS)
    }.getOrDefault(false).also { terminated ->
        if (!terminated) {
            log("audio executor still alive after interrupt join")
        }
    }
}
