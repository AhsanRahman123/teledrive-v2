package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.common.SafeLog
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer

/**
 * The stable player facade the media viewer binds to (PC-19, report 20).
 *
 * Subtitle appearance is LibVLC **instance** configuration: the freetype
 * renderer reads it when the instance's modules are created, libVLC's
 * public API offers no way to set the underlying variables on a running
 * player (the public subtitle API is track selection + delay only — see
 * report 20's research), and the per-media-option route was proven inert
 * on the user's PC in 1.6.3. The one channel that demonstrably reaches
 * the renderer is an instance built with the appearance's factory
 * arguments (proven in 1.6.1). But recreating the player in the open —
 * the 1.6.1/1.6.2 design — wedged the transport controls, because every
 * control, listener and surface was bound to the destroyed instance.
 *
 * This session combines the two proven halves:
 *
 * - **The facade never changes.** The viewer creates ONE session; every
 *   control lambda, the event listener, the render surface and the state
 *   channels are bound to the session for the viewer's whole life.
 *   Commands submitted to the session are resolved against the CURRENT
 *   native player at execution time.
 * - **Appearance swaps are atomic and rollback-safe.** An Apply builds a
 *   candidate instance + player on the swap executor, starts the SAME
 *   media on it (position inside the start, muted until proven), and
 *   flips the facade only after the candidate reports Playing/Paused —
 *   the [AppearanceSwapMachine] decides. On any failure (factory
 *   creation, start error, hard timeout) the candidate is discarded and
 *   the live player keeps the session: it was never stopped, paused or
 *   reconfigured. All events and frames are generation/identity-gated
 *   through the viewer's [PlayerEventGate], which is attached to the
 *   candidate only at the flip — so a retired or not-yet-live player's
 *   events can never touch the viewer's state.
 *
 * The initial player is built directly on the saved appearance's
 * instance when one is saved, so the first playback is already styled;
 * a plain-default appearance uses the shared singleton instance.
 */
internal class PlayerSession(
    private val eventGate: PlayerEventGate<MediaPlayer>,
    private val configurePlayer: (EmbeddedMediaPlayer) -> Unit,
    private val onSwapSettled: () -> Unit,
    /**
     * The viewer's volume guard: an appearance flip is a media
     * start on a new native player, so it follows the same
     * gain discipline — candidate muted at the chosen gain,
     * readback verified before unmute, hold+ramp fallback
     * through the guard runner when verification fails. (The
     * per-media :volume option was dropped in 2.1.11: its
     * first readback was -1 on every start on his PC.)
     */
    private val volumeGuard: VolumeStartGuard = VolumeStartGuard(),
    private val volumeOps: VolumeNativeOps? = null,
    /** Latest chosen volume/mute; a change during a swap wins
     *  over the Apply-time capture. */
    private val latestAudioState: (() -> Pair<Int, Boolean>)? = null,
    /**
     * Removes the viewer's event listener + video surface from
     * a player being torn down, inside its native gate and
     * before release (2.1.9 C1: they were never detached, so a
     * native callback could enter a released player).
     */
    private val detachPlayer: (EmbeddedMediaPlayer) -> Unit = {}
) {

    /** What an Apply captured from the viewer at the moment it was pressed. */
    data class Capture(
        val mrl: String,
        val positionMs: Long,
        val wasPlaying: Boolean,
        val wasFinished: Boolean,
        val rate: Float,
        val volume: Int,
        val muted: Boolean,
        val repeatOne: Boolean
    )

    // Facade commands serialize here, exactly as they serialized on
    // the single player's vlcj executor in the old app (restored
    // 2.1.5): a command that blocks (a media start waiting for the
    // playing report) blocks later commands the same way it always
    // did, and commands never run concurrently against the native
    // player. Transport, seek and volume all share this one FIFO.
    private val commands = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "PlayerSession-commands").apply { isDaemon = true }
    }
    private val swapExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "PlayerSession-swap").apply { isDaemon = true }
    }
    // Volume/mute on their OWN thread (2.1.6), the brightness model:
    // brightness is instant because it never queues behind transport;
    // volume queued on the one FIFO behind a blocking media start /
    // stop / seek, so the readout moved and the sound followed
    // seconds later — four builds of the same complaint. libVLC
    // audio volume is safe to set from this dedicated thread while
    // transport runs on the command thread.
    // A real ThreadPoolExecutor (not the delegated wrapper):
    // teardown quiesce must drop queued volume tasks without
    // interrupting the in-flight native call (2.1.11).
    private val audioExecutor = ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS,
        LinkedBlockingQueue()
    ) { runnable ->
        Thread(runnable, "PlayerSession-audio").apply { isDaemon = true }
    }
    // Play/pause on their OWN thread (2.1.7), the volume lesson applied
    // to transport: they queued on the one FIFO behind a blocking
    // stop()/setTime() against a starved stream, so pause landed and
    // resume sat behind the block — "paused it, it's not resuming
    // anymore". One dedicated FIFO keeps press order (pause then play
    // can never invert) while never waiting on start/seek/stop.
    private val transportExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "PlayerSession-transport").apply { isDaemon = true }
    }
    private val machine = AppearanceSwapMachine()

    @Volatile
    private var current: MediaPlayer? = null

    /** The dedicated appearance instance owning [current], or null when
     *  the current player lives on the shared singleton instance. */
    @Volatile
    private var currentDedicatedFactory: MediaPlayerFactory? = null

    @Volatile
    private var released = false

    private var parkedPlayer: MediaPlayer? = null
    private var candidate: MediaPlayer? = null
    private var candidateDedicatedFactory: MediaPlayerFactory? = null

    /**
     * Builds the first player, on the saved appearance's own instance
     * when the appearance is non-default. If that instance cannot be
     * created, the player falls back to the shared instance (default
     * rendering, working player) and the machine's settled key stays the
     * default — so a later Apply retries the swap.
     */
    fun start(initialAppearance: SubtitleAppearance) {
        // A new preview replaces any background-playback session parked by
        // a previous preview (see BackgroundPlayback).
        BackgroundPlayback.stopParked()
        // Tracked teardown (2.1.9 C1, bound lengthened 2.1.11):
        // never start a new player on the shared factory while
        // the previous one's teardown (audio quiesce + quiet
        // window + stop/release) is still unwinding. The bound
        // covers the worst legitimate teardown (2 s quiesce +
        // 5 s gate + quiet window); only past it does this
        // session proceed, loudly — leak-not-free is reserved
        // for the gate-busy case inside teardown itself, not
        // for a wedged stop/release.
        val priorDone = PlayerTeardownTracker.awaitPrior(
            PRIOR_TEARDOWN_WAIT_MS
        )
        if (priorDone) {
            SafeLog.d(TAG, "start priorTeardownDone=true pending=0")
        } else {
            SafeLog.w(
                TAG,
                "PRIOR TEARDOWN STILL WEDGED after " +
                    "${PRIOR_TEARDOWN_WAIT_MS}ms " +
                    "pending=${PlayerTeardownTracker.pendingCount()}; " +
                    "starting on shared factory anyway"
            )
        }
        val targetArgs = initialAppearance.toVlcFactoryArguments()
        var dedicated: MediaPlayerFactory? = null
        var settledArgs = emptyList<String>()
        if (targetArgs.isNotEmpty()) {
            dedicated = VlcPlayback.createAppearanceFactory(targetArgs)
            if (dedicated != null) settledArgs = targetArgs
        }
        val factory = dedicated ?: VlcPlayback.factory
        if (factory == null) {
            SafeLog.w(TAG, "No LibVLC instance available for this viewer")
            return
        }
        val player = createPlayer(factory, dedicated)
        current = player
        currentDedicatedFactory = dedicated
        machine.seed(settledArgs)
        eventGate.attach(player)
    }

    /**
     * Adopts the background-parked player (2.1.12 return door):
     * the SAME native player/factory keeps playing at its
     * position — no media start, no resume seek, no reload.
     * The viewer's surface/listener are re-attached through
     * [configurePlayer] (the old viewer's listener stays
     * registered but identity-gated inert; the video surface
     * itself is NOT replaced — 2.1.16, libVLC never
     * renegotiates it mid-playback, which was the black
     * expanded player — only the frame sink is repointed),
     * the event gate opens on a fresh generation so
     * time/length/frame reports flow immediately (a playing
     * player emits no new playing() event), and the volume
     * guard settles at the chosen gain the parked player
     * already carries. [appearance] seeds the swap machine:
     * the parked factory is assumed built with it (it was, at
     * park time, unless appearance changed while parked — then
     * the next Apply may no-op once; playback is unaffected).
     * False when this session cannot adopt (released, already
     * has a player, or the parked player is not embedded);
     * the caller then re-parks or starts normally.
     */
    fun adoptParked(
        parked: ParkedVideo,
        appearance: SubtitleAppearance
    ): Boolean {
        if (released || current != null) return false
        val embedded = parked.player as? EmbeddedMediaPlayer
            ?: return false
        // Same bounded prior-teardown wait as start(): never
        // attach a surface while another player's teardown is
        // still unwinding on the shared factory.
        PlayerTeardownTracker.awaitPrior(PRIOR_TEARDOWN_WAIT_MS)
        if (released || current != null) return false
        current = embedded
        currentDedicatedFactory = parked.factory
        machine.seed(
            if (parked.factory != null) {
                appearance.toVlcFactoryArguments()
            } else {
                emptyList()
            }
        )
        // Existing gate entry is kept (its detach removes the
        // old viewer's listener and clears the surface, which
        // by then is this viewer's; this viewer's listener is
        // identity-gated inert after disposeViewer's detach).
        PlayerNativeGates.register(embedded, detachPlayer)
        configurePlayer(embedded)
        eventGate.attach(embedded)
        val mediaGeneration = eventGate.beginMedia()
        eventGate.expectGeneration(mediaGeneration)
        eventGate.setAcceptsFrames(true)
        eventGate.openEvents()
        val (volume, muted) = latestAudioState?.invoke()
            ?: (100 to false)
        volumeGuard.begin(mediaGeneration, volume, muted)
        volumeGuard.finishStart(mediaGeneration)
        volumeGuard.noteEngine(volume)
        SafeLog.d(
            TAG,
            "adopted parked player mediaId=${parked.mediaId} " +
                "positionMs=${parked.positionMs} " +
                "playing=${parked.playing}"
        )
        return true
    }

    // -- Facade surface: everything the viewer calls on "the player". --

    /**
     * Runs [task] inside the current player's native gate
     * (2.1.9): released is checked inside the gate, and the
     * player identity is re-checked there too — if an
     * appearance swap flipped the facade while the task queued,
     * it re-dispatches against the new current player's gate
     * instead of acting on it under the old player's gate.
     */
    private fun runGated(task: Runnable) {
        if (released) return
        var attempts = 0
        while (attempts < 3) {
            attempts++
            val player = current ?: return
            var ran = false
            PlayerNativeGates.gateFor(player).withNative {
                if (current === player && !released) {
                    runCatching { task.run() }
                    ran = true
                }
            }
            if (ran) return
            if (current === player) return // released inside gate
        }
    }

    /** Serializes [task] with this session's other commands. */
    fun submit(task: Runnable) {
        if (released) return
        runCatching {
            commands.execute { runGated(task) }
        }
    }

    /**
     * The media-start command: it blocks on the bounded-start
     * latch, so it must NOT hold the native gate while waiting
     * (transport/audio would stall behind it — the exact
     * responsiveness regression the separate queues exist to
     * prevent). Its native calls gate individually through
     * [withNativeCurrent] and the bounded-start helper.
     */
    fun submitStart(task: Runnable) {
        if (released) return
        runCatching {
            commands.execute {
                if (!released) runCatching { task.run() }
            }
        }
    }

    /** One native call on the current player, inside its gate. */
    fun <T> withNativeCurrent(block: (MediaPlayer) -> T): T? {
        if (released) return null
        val player = current ?: return null
        return PlayerNativeGates.gateFor(player).withNative {
            if (current === player && !released) block(player) else null
        }
    }

    /** Play/pause only: never queued behind start/stop/seek. */
    fun submitTransport(task: Runnable) {
        if (released) return
        runCatching {
            transportExecutor.execute { runGated(task) }
        }
    }

    /** Volume/mute only: never queued behind start/stop/seek. */
    fun submitAudio(task: Runnable) {
        if (released) return
        runCatching {
            audioExecutor.execute { runGated(task) }
        }
    }

    /**
     * Volume-guard tasks (2.1.10): verify/ramp runners sleep
     * between steps, so they must NOT hold the native gate for
     * the whole task — transport would stall behind a ramp.
     * Each native call inside gates individually through
     * [VolumeNativeOps]; this only serializes on the audio
     * executor, exactly like [submitStart] for media starts.
     */
    fun submitAudioTask(task: Runnable) {
        if (released) return
        runCatching {
            audioExecutor.execute {
                if (!released) runCatching { task.run() }
            }
        }
    }

    /**
     * Bounded join of the audio executor's in-flight runner
     * (guardian F2): a barrier task behind everything queued
     * so far — when it runs, every prior volume runner/apply
     * has finished. The executor itself stays alive for the
     * next media (unlike dispose quiesce). True when joined.
     * Never call from the audio thread itself.
     */
    fun awaitAudioRunnerIdle(
        boundMs: Long = PlayerTeardown.AUDIO_QUIESCE_BOUND_MS
    ): Boolean {
        if (released) return true
        val latch = java.util.concurrent.CountDownLatch(1)
        val queued = runCatching {
            audioExecutor.execute { latch.countDown() }
        }.isSuccess
        if (!queued) return false
        return runCatching {
            latch.await(boundMs, TimeUnit.MILLISECONDS)
        }.getOrDefault(false)
    }

    /**
     * In-viewer stop with the dispose path's discipline
     * (guardian F2): cancel ramp + quiesce applies, join the
     * audio runner, wait the 200 ms quiet window after the
     * last setVolume/mute, re-check [stillValid] (generation /
     * identity), then stop() inside the native gate. Used by
     * media switch, stale-start cleanup and the stop button —
     * a bare controls().stop() could land <200 ms after a
     * ramp step re-gained the audio output. Runs on the
     * caller's thread (commands FIFO); the join/quiet waits
     * happen outside the gate so gated calls are never held.
     */
    fun stopCurrentQuietly(
        stillValid: () -> Boolean = { true }
    ): Boolean {
        val player = current ?: return false
        val gate = PlayerNativeGates.gateFor(player)
        return runStopSequence(
            beginQuiesce = { volumeGuard.beginStopQuiesce() },
            joinRunner = { awaitAudioRunnerIdle() },
            awaitQuiet = {
                gate.awaitAudioQuietWindow(
                    PlayerTeardown.AUDIO_QUIET_WINDOW_MS,
                    PlayerTeardown.AUDIO_QUIET_MAX_WAIT_MS
                )
            },
            stillValid = { current === player && stillValid() },
            stop = {
                withNativeCurrent {
                    runCatching { it.controls().stop() }
                }
            },
            endQuiesce = { volumeGuard.endStopQuiesce() }
        )
    }

    fun controls() = live().controls()

    fun audio() = live().audio()

    fun subpictures() = live().subpictures()

    fun media() = live().media()

    fun status() = live().status()

    fun snapshots() = live().snapshots()

    fun audioTracks(fallbackPrefix: String): List<VlcTrack> =
        current?.audioTracks(fallbackPrefix) ?: emptyList()

    fun textTracks(fallbackPrefix: String): List<VlcTrack> =
        current?.textTracks(fallbackPrefix) ?: emptyList()

    /** The native player commands should target right now, if any. */
    fun currentPlayerOrNull(): MediaPlayer? = current

    private fun live(): MediaPlayer =
        checkNotNull(current) { "This player session has no live player" }

    // -- Appearance swaps. --

    /**
     * Applies [appearance] by swapping the native instance behind the
     * facade. Runs entirely on the swap executor; the viewer hears about
     * the outcome only through [onSwapSettled]. An appearance whose
     * factory arguments equal the live instance's is a no-op (settled
     * immediately), as is one equal to a swap already in flight.
     */
    fun requestAppearance(appearance: SubtitleAppearance, capture: Capture) {
        if (released) return
        val targetArgs = appearance.toVlcFactoryArguments()
        runCatching { swapExecutor.execute { runSwap(targetArgs, capture) } }
    }

    private fun runSwap(targetArgs: List<String>, capture: Capture) {
        if (released) return
        val pending = machine.pendingKey()
        if (pending != null) {
            if (pending == targetArgs) return // this exact swap is already in flight
            // else fall through: begin() supersedes the in-flight swap.
        } else if (targetArgs == machine.settledKey()) {
            onSwapSettled()
            return
        }
        val generation = machine.begin(targetArgs)
        val old = current ?: run {
            machine.settle(generation, candidateReady = false)
            return
        }

        // Snapshot the live player's state (native reads on this swap
        // thread, never on the UI thread). The old player keeps playing
        // untouched until the flip.
        val oldGate = PlayerNativeGates.gateFor(old)
        val positionMs = oldGate.withNative {
            runCatching { old.status().time() }.getOrNull()
        }?.takeIf { it >= 0L } ?: capture.positionMs
        val spuTrack = oldGate.withNative {
            runCatching { old.subpictures().track() }.getOrNull()
        }
        val audioTrack = oldGate.withNative {
            runCatching { old.audio().track() }.getOrNull()
        }

        // Build the candidate instance. Nothing about the live player has
        // been touched yet, so a failure here is a free rollback.
        val dedicated = if (targetArgs.isEmpty()) {
            null
        } else {
            VlcPlayback.createAppearanceFactory(targetArgs)
        }
        if (targetArgs.isNotEmpty() && dedicated == null) {
            machine.settle(generation, candidateReady = false)
            onSwapSettled()
            return
        }
        val candidateFactory = dedicated ?: VlcPlayback.factory ?: run {
            machine.settle(generation, candidateReady = false)
            onSwapSettled()
            return
        }
        val candidatePlayer = runCatching {
            createPlayer(candidateFactory, dedicated)
        }.getOrNull() ?: run {
            machine.settle(generation, candidateReady = false)
            onSwapSettled()
            return
        }
        candidate = candidatePlayer
        candidateDedicatedFactory = dedicated

        // The candidate stays silent until it owns the session.
        val candidateGate = PlayerNativeGates.gateFor(candidatePlayer)
        candidateGate.withNative {
            candidateGate.markAudioNativeCall()
            runCatching { candidatePlayer.audio().isMute = true }
            runCatching { candidatePlayer.audio().setVolume(0) }
        }

        val ready = if (capture.wasFinished) {
            // Nothing to restart: the new instance simply owns the next
            // play. (Starting a finished media at its end position would
            // just finish again.)
            true
        } else {
            val latch = StartLatch()
            // No per-media :volume option (dropped 2.1.11,
            // unproven on his PC): the candidate is muted and
            // the flip verifies the readback before unmuting.
            val options = swapStartOptions(positionMs, capture.wasPlaying)
            // Native calls inside the candidate's gate; the
            // latch wait outside it, so transport/audio on the
            // live player never stall behind a swap proof.
            val playCalled = candidateGate.withNative {
                runCatching {
                    candidatePlayer.events()
                        .addMediaPlayerEventListener(latch)
                }
                runCatching {
                    candidatePlayer.media()
                        .play(capture.mrl, *options.toTypedArray())
                }.getOrDefault(false)
            } ?: false
            val proven = playCalled && latch.await(CANDIDATE_START_TIMEOUT_MS)
            candidateGate.withNative {
                runCatching {
                    candidatePlayer.events()
                        .removeMediaPlayerEventListener(latch)
                }
            }
            proven
        }

        when (machine.settle(generation, candidateReady = ready)) {
            AppearanceSwapMachine.Decision.FLIP ->
                flip(candidatePlayer, dedicated, capture, spuTrack, audioTrack)

            AppearanceSwapMachine.Decision.ROLLBACK -> {
                releaseCandidate()
                onSwapSettled()
            }

            // A newer Apply superseded this one; the newer swap owns the
            // session and will settle it.
            AppearanceSwapMachine.Decision.DISCARD -> releaseCandidate()
        }
    }

    /**
     * The candidate has proven itself live: restore the session state on
     * it, move the facade and the event gate to it, and only then retire
     * the old player. From the flip on, the old player's events and
     * frames are rejected by identity — it can be torn down whenever its
     * executor gets to it.
     */
    private fun flip(
        candidatePlayer: MediaPlayer,
        dedicated: MediaPlayerFactory?,
        capture: Capture,
        spuTrack: Int?,
        audioTrack: Int?
    ) {
        val candidateGate = PlayerNativeGates.gateFor(candidatePlayer)
        if (!capture.wasFinished) {
            candidateGate.withNative {
                runCatching { candidatePlayer.controls().setRate(capture.rate) }
                runCatching { candidatePlayer.controls().repeat = capture.repeatOne }
            }
            // Restore the exact track selections captured from the old
            // player (including "subtitles off", id -1) — the candidate
            // would otherwise auto-select. The viewer's preferred-language
            // re-apply remains as a backstop for ids that do not carry
            // over.
            if (spuTrack != null) {
                candidateGate.withNative {
                    runCatching { candidatePlayer.subpictures().setTrack(spuTrack) }
                }
            }
            if (audioTrack != null) {
                candidateGate.withNative {
                    runCatching { candidatePlayer.audio().setTrack(audioTrack) }
                }
            }
        }
        // Gain verification before unmute: the candidate is
        // still muted and the old player still audible, so
        // bounded retries here cost no silence. Each native
        // call gates individually; the sleep between attempts
        // holds no gate. The latest chosen state wins over the
        // Apply-time capture. First readback is logged, same
        // as a normal start.
        fun latestTarget(): Pair<Int, Boolean> =
            latestAudioState?.invoke()
                ?: (capture.volume to capture.muted)
        var gainVerified = capture.wasFinished
        if (!capture.wasFinished) {
            var logged = false
            for (attempt in 0 until FLIP_VERIFY_ATTEMPTS) {
                val (targetVolume, _) = latestTarget()
                val readback = candidateGate.withNative {
                    candidateGate.markAudioNativeCall()
                    runCatching {
                        candidatePlayer.audio().volume()
                    }.getOrNull()
                }
                if (!logged) {
                    logged = true
                    volumeOps?.logStartReadback(
                        -1L,
                        targetVolume,
                        readback,
                        VolumeStartGuard.Mode.HOLD
                    )
                }
                if (volumeReadbackMatches(readback, targetVolume)) {
                    gainVerified = true
                    break
                }
                candidateGate.withNative {
                    candidateGate.markAudioNativeCall()
                    runCatching {
                        candidatePlayer.audio().isMute = true
                        candidatePlayer.audio().setVolume(targetVolume)
                    }
                }
                if (attempt < FLIP_VERIFY_ATTEMPTS - 1) {
                    runCatching {
                        Thread.sleep(FLIP_VERIFY_INTERVAL_MS)
                    }
                }
            }
        }
        val (flipVolume, flipMuted) = latestTarget()
        if (gainVerified) {
            candidateGate.withNative {
                candidateGate.markAudioNativeCall()
                runCatching {
                    candidatePlayer.audio().setVolume(flipVolume)
                    candidatePlayer.audio().isMute = flipMuted
                }
            }
        } else {
            // Unverified: flip still muted at zero; the guard
            // hold runner below verifies or ramps from low.
            candidateGate.withNative {
                candidateGate.markAudioNativeCall()
                runCatching {
                    candidatePlayer.audio().isMute = true
                    candidatePlayer.audio().setVolume(0)
                }
            }
        }

        val oldPlayer = current
        val oldDedicatedFactory = currentDedicatedFactory
        current = candidatePlayer
        currentDedicatedFactory = dedicated
        candidate = null
        candidateDedicatedFactory = null

        // The latch already proved this player reached Playing/Paused, so
        // its events may flow immediately: open the gate here instead of
        // waiting for a playing() callback that already fired (that wait
        // was the PC-11 dead-controls trap).
        eventGate.attach(candidatePlayer)
        val mediaGeneration = eventGate.beginMedia()
        eventGate.expectGeneration(mediaGeneration)
        eventGate.setAcceptsFrames(true)
        eventGate.openEvents()

        // The guard generation moves with the flip: any runner
        // for the old player aborts as stale, and the candidate
        // either starts settled at the verified gain or enters
        // a forced hold the runner completes on the audio
        // executor (dispatcher/re-apply submits during the hold
        // only refresh the target, they cannot unmute).
        if (gainVerified) {
            volumeGuard.begin(mediaGeneration, flipVolume, flipMuted)
            volumeGuard.finishStart(mediaGeneration)
            volumeGuard.noteEngine(flipVolume)
            volumeOps?.onApplied(flipVolume)
        } else {
            volumeGuard.beginHold(
                mediaGeneration, flipVolume, flipMuted
            )
            val ops = volumeOps
            if (ops != null) {
                submitAudioTask {
                    runVolumeStart(
                        volumeGuard,
                        mediaGeneration,
                        ops
                    ) { Thread.sleep(it) }
                }
            }
        }

        if (oldPlayer != null && oldPlayer !== candidatePlayer) {
            // detach() clears the gates only if the old player is still
            // current; it no longer is, so this is a no-op safeguard.
            eventGate.detach(oldPlayer)
            retirePlayer(oldPlayer, oldDedicatedFactory)
        }
        onSwapSettled()
    }

    private fun releaseCandidate() {
        val player = candidate
        val dedicated = candidateDedicatedFactory
        candidate = null
        candidateDedicatedFactory = null
        if (player != null) retirePlayer(player, dedicated)
    }

    // -- Lifecycle: parking and disposal. --

    /**
     * Hands the current native player to [BackgroundPlayback] (the viewer
     * is leaving with background playback on). The session is empty
     * afterwards; [disposeViewer] will not release the parked player.
     */
    fun parkCurrent(title: String = "", mediaId: String = "") {
        val player = current ?: return
        // A start hold/ramp may still own the gain when the
        // viewer leaves for background playback: restore the
        // chosen volume/mute before parking so the parked
        // player is never left held muted or at a live ramp's
        // partial gain, and invalidate the guard so no runner
        // applies to it afterwards.
        val snapshot = volumeGuard.snapshot()
        // Invalidate FIRST (guardian F2): a runner step landing
        // between restore and invalidate would park the player
        // at partial ramp gain. After invalidate every runner
        // aborts, so the restore below is the last gain change.
        volumeGuard.invalidate()
        if (shouldRestoreOnPark(snapshot)) {
            PlayerNativeGates.gateFor(player).withNative {
                PlayerNativeGates.gateFor(player).markAudioNativeCall()
                runCatching {
                    player.audio().setVolume(snapshot.target.volume)
                    player.audio().isMute = snapshot.target.muted
                }
            }
        }
        val dedicated = currentDedicatedFactory
        current = null
        currentDedicatedFactory = null
        parkedPlayer = player
        BackgroundPlayback.park(player, dedicated, title, mediaId)
    }

    /**
     * The viewer is gone. Releases the current player (unless parked),
     * any in-flight candidate, and the dedicated instances behind them —
     * each factory through [VlcFactoryLifecycle], so an instance is only
     * released after its last player's release has completed.
     */
    fun disposeViewer() {
        released = true
        // Disposing flag first: any volume runner aborts at its
        // next step check (2.1.11 crash fix).
        volumeGuard.invalidate()
        releaseCandidate()
        parkedPlayer?.let { parked ->
            // BackgroundPlayback owns the parked player's release; just
            // shut this viewer's gates against its late callbacks.
            eventGate.detach(parked)
            parkedPlayer = null
        }
        val player = current
        val dedicated = currentDedicatedFactory
        current = null
        currentDedicatedFactory = null
        // Quiesce before retire (2.1.11 fix 1): the audio
        // executor is drain-joined on the teardown thread
        // BEFORE detach/stop/release, never shutdownNow from
        // here while a volume runner may be mid-native-call,
        // and retire is never queued ahead of a live ramp.
        val quiesceAudio: () -> Unit =
            { quiesceAudioExecutor(audioExecutor) }
        if (player != null) {
            eventGate.detach(player)
            PlayerTeardown.retire(player, dedicated, quiesceAudio)
        } else {
            PlayerTeardown.quiesceOnly(quiesceAudio)
        }
        runCatching { swapExecutor.shutdownNow() }
        runCatching { transportExecutor.shutdownNow() }
        // shutdownNow, not shutdown: a command blocked in a media
        // start must not keep the session (and its stream) alive
        // after the viewer has left.
        runCatching { commands.shutdownNow() }
    }

    private fun createPlayer(
        factory: MediaPlayerFactory,
        dedicatedFactory: MediaPlayerFactory?
    ): EmbeddedMediaPlayer {
        val player = factory.mediaPlayers().newEmbeddedMediaPlayer()
        if (dedicatedFactory != null) {
            VlcFactoryLifecycle.register(dedicatedFactory, player)
        }
        PlayerNativeGates.register(player, detachPlayer)
        configurePlayer(player)
        return player
    }

    /**
     * Tracked gated teardown (2.1.9): detach listener+surface,
     * stop, release inside the player's gate; completion
     * tracked so the next session waits bounded for it.
     */
    private fun retirePlayer(player: MediaPlayer, dedicatedFactory: MediaPlayerFactory?) {
        PlayerTeardown.retire(player, dedicatedFactory)
    }

    /**
     * One-shot proof that a swap candidate actually started: completes
     * true on the first Playing/Paused report (a `:start-paused` start
     * may only ever report Paused), false on Error/Stopped. A candidate
     * that finishes immediately did start, so Finished counts as proof.
     */
    private class StartLatch : MediaPlayerEventAdapter() {
        private val result = CompletableFuture<Boolean>()

        override fun playing(mediaPlayer: MediaPlayer) {
            result.complete(true)
        }

        override fun paused(mediaPlayer: MediaPlayer) {
            result.complete(true)
        }

        override fun finished(mediaPlayer: MediaPlayer) {
            result.complete(true)
        }

        override fun error(mediaPlayer: MediaPlayer) {
            result.complete(false)
        }

        override fun stopped(mediaPlayer: MediaPlayer) {
            result.complete(false)
        }

        fun await(timeoutMs: Long): Boolean =
            runCatching { result.get(timeoutMs, TimeUnit.MILLISECONDS) }
                .getOrDefault(false)
    }

    private companion object {
        /**
         * Hard bound on proving a swap candidate live. A local or streamed
         * start that has not reported Playing/Paused by then is treated
         * as failed and rolled back — the live player was never touched,
         * so the user simply keeps watching with the old appearance.
         */
        const val CANDIDATE_START_TIMEOUT_MS = 6_000L

        /**
         * Bounded gain verification before a flip unmutes:
         * the old player is still audible during it, so the
         * bound costs no silence; past it the guard hold
         * runner owns verification/ramp after the flip.
         */
        const val FLIP_VERIFY_ATTEMPTS = 10
        const val FLIP_VERIFY_INTERVAL_MS = 50L

        /**
         * Bounded wait for the previous player's teardown:
         * covers audio quiesce (2 s) + gate bound (5 s) +
         * quiet window, with margin (2.1.11 fix 5).
         */
        const val PRIOR_TEARDOWN_WAIT_MS = 12_000L
        const val TAG = "PlayerSession"
    }
}
