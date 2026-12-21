package com.drdisagree.teledrive.desktop.media.player

/**
 * Volume discipline for the VLC video player (2.1.11).
 *
 * 2.1.10 shipped a per-media `:volume` option as the switch
 * persistence mechanism. On his PC the first readback was -1
 * on EVERY start (option unproven), so every above-100 start
 * fell into a stepped ramp on the audio executor — audible
 * delay at max, and the 2026-12-22 crash: switching ~0.9 s
 * after a 200% start, teardown stop()/release() raced the
 * still-running ramp's native gain changes inside libVLC.
 * 2.1.11 drops the unproven option and caps volume at
 * [MAX_PLAYER_VOLUME] (150). The start path is now:
 *
 * - Above 100% unmuted (IMMEDIATE): mute + setVolume(chosen)
 *   gated before play, play with no media option, then
 *   setVolume(chosen) + unmute synchronously the moment
 *   play() returns, on the start thread, before the start
 *   proof wait — the chosen gain is applied before the new
 *   media can be audible, so a switch at cap starts at cap
 *   immediately: no ramp, no snap, no lag. The post-STARTED
 *   runner only verifies: a matching or unknown (-1/null,
 *   his PC) readback finishes with one idempotent same-value
 *   apply and NO ramp; only a known readback below chosen
 *   (the immediate apply provably missed) ramps in bounded
 *   steps, and a known readback above chosen lowers direct.
 * - Exactly 100% unmuted: seamless. No mute, no ramp.
 * - Below 100%, zero, or muted chosen (HOLD): held muted
 *   before play (never open louder than chosen), unmuted
 *   once the readback verifies the chosen gain; an unknown
 *   readback that stays unknown through a few muted applies
 *   unmutes at the chosen gain directly (the apply sets
 *   volume before unmuting in the same gated call), instead
 *   of the old 1.5 s verify loop plus ramp-from-low.
 * - Live increase crossing/above 100%: stepped ramp, at most
 *   5 steps to the 150 cap. A step whose readback is unknown
 *   proceeds after the minimum interval — waiting the full
 *   bound for a dead readback channel was pure delay on his
 *   PC. A known lagging readback still paces to the bound.
 *   Lowering, muting and increases at or below 100% stay
 *   direct and instant.
 * - Disposal: [invalidate] sets a disposing flag every
 *   runner checks between every step; the session then
 *   drain-joins the audio executor before queueing retire,
 *   and teardown waits a quiet window after the last audio
 *   native call before stop() (PlayerTeardown).
 *
 * This class is the pure decision state; the runners below take
 * native operations as [VolumeNativeOps] so the ordering rules
 * are unit-testable without a native player. Native calls stay
 * gated by the caller (PlayerNativeGates), sleeps happen
 * outside the gate, and every apply re-checks generation/token
 * inside the gate so a stale runner can never unmute or raise a
 * newer media.
 */
internal class VolumeStartGuard {

    enum class Mode {
        /** No start in flight; live volume logic owns applies. */
        NONE,

        /** Chosen is exactly 100% unmuted: seamless, no mute. */
        SEAMLESS,

        /**
         * Chosen above 100% unmuted: chosen gain applied
         * synchronously at play time; the runner verifies
         * and ramps only on a known readback mismatch.
         */
        IMMEDIATE,

        /**
         * Chosen below 100%, zero, or muted: mute before play,
         * unmute only after the chosen gain verifies.
         */
        HOLD
    }

    data class Target(val volume: Int, val muted: Boolean)

    data class Snapshot(
        val generation: Long,
        val mode: Mode,
        val target: Target,
        /** Last gain applied to the engine; -1 when unknown. */
        val engineVolume: Int,
        val seamlessAudible: Boolean,
        /**
         * Highest gain a HOLD may unmute at in one step: 100,
         * or the gain the hold began at when that was above
         * 100 unmuted (appearance flip — the old player was
         * audible there until the flip, so unmuting there is
         * continuity, not a snap). A target above the ceiling
         * unmutes at the ceiling and ramps the rest.
         */
        val holdUnmuteCeiling: Int = 100,
        /** Viewer disposing: every runner aborts between steps. */
        val disposing: Boolean = false,
        /** A live ramp is climbing (mode NONE); park restores. */
        val hasActiveRamp: Boolean = false
    )

    private val lock = Any()
    private var generation: Long = -1L
    private var mode: Mode = Mode.NONE
    private var target: Target = Target(100, false)
    private var engineVolume: Int = -1
    private var seamlessAudible: Boolean = false

    @Volatile
    private var disposing: Boolean = false

    /**
     * In-viewer stop in progress (guardian F2): between the
     * cancel and the stop() landing, no runner/apply may make
     * an audio native call, so the quiet window before stop()
     * is real. Cleared when the stop completes; a later play
     * (or the next media's begin) applies normally again.
     */
    @Volatile
    private var stopQuiesced: Boolean = false
    private var holdUnmuteCeiling: Int = 100
    private var pendingReapply: Boolean = false
    private var rampToken: Long = 0L
    private var activeRampToken: Long = -1L
    private var rampCancelDirect: Boolean = false

    /**
     * A media start begins. Cancels any live ramp (a switch owns
     * the audio state now) and picks the start mode from the
     * chosen volume, clamped to [MAX_PLAYER_VOLUME] (a stored
     * 200 from before the cap migrates to the cap here too).
     */
    fun begin(generation: Long, volume: Int, muted: Boolean): Mode =
        synchronized(lock) {
            this.generation = generation
            target = normalize(volume, muted)
            disposing = false
            stopQuiesced = false
            mode = when {
                target.muted || target.volume < 100 -> Mode.HOLD
                target.volume == 100 -> Mode.SEAMLESS
                else -> Mode.IMMEDIATE
            }
            engineVolume = -1
            seamlessAudible = false
            holdUnmuteCeiling = if (target.muted) {
                100
            } else {
                maxOf(100, target.volume)
            }
            pendingReapply = false
            cancelRampLocked(direct = false)
            mode
        }

    /**
     * Begins a forced HOLD regardless of volume: an appearance
     * flip whose candidate gain could not be verified before
     * the flip stays muted until the runner verifies or ramps,
     * even above 100% — the candidate was already muted, so
     * there is no seamless path left to protect.
     */
    fun beginHold(generation: Long, volume: Int, muted: Boolean): Mode {
        begin(generation, volume, muted)
        synchronized(lock) { mode = Mode.HOLD }
        return Mode.HOLD
    }

    /**
     * True when the start sequence must mute + set the chosen
     * gain before play: every mode except seamless 100, so the
     * new media can never open at the ~100 default and then
     * jump (above 100) or open louder than chosen (below 100).
     * The mute lasts only across the play() call for IMMEDIATE;
     * the synchronous post-play apply unmutes at the chosen
     * gain before the media is audible.
     */
    fun needsPreMute(generation: Long): Boolean = synchronized(lock) {
        this.generation == generation &&
            (mode == Mode.HOLD || mode == Mode.IMMEDIATE)
    }

    /** True once the viewer is disposing; runners abort. */
    fun isDisposing(): Boolean = disposing

    /** True while an in-viewer stop is quiescing audio (F2). */
    fun isStopQuiesced(): Boolean = stopQuiesced

    /**
     * An in-viewer stop (media switch, stale cleanup, stop
     * button) is about to happen: cancel any live ramp and
     * quiesce audio applies until [endStopQuiesce], so no
     * setVolume/mute can land inside the quiet window before
     * stop() — the dispose path's discipline, without
     * disposing the viewer. The start mode is left alone: a
     * switch's begin() already owns the new generation, and
     * the stop button's next play re-begins.
     */
    fun beginStopQuiesce() {
        stopQuiesced = true
        synchronized(lock) { cancelRampLocked(direct = false) }
    }

    /** The stop() has landed; audio applies may resume. */
    fun endStopQuiesce() {
        stopQuiesced = false
    }

    /** Record a gain actually applied to the engine. */
    fun noteEngine(volume: Int) {
        synchronized(lock) {
            engineVolume = volume.coerceIn(0, MAX_PLAYER_VOLUME)
        }
    }

    /** Seamless 100% start is audible at the chosen gain. */
    fun noteSeamlessAudible(generation: Long) {
        synchronized(lock) {
            if (this.generation == generation) {
                seamlessAudible = true
                engineVolume = 100
            }
        }
    }

    /**
     * Viewer disposing: set the flag first so every runner
     * aborts between steps, and cancel any live ramp.
     */
    fun invalidate() {
        disposing = true
        synchronized(lock) {
            mode = Mode.NONE
            cancelRampLocked(direct = false)
        }
    }

    fun isCurrent(generation: Long): Boolean = synchronized(lock) {
        this.generation == generation && mode != Mode.NONE
    }

    fun snapshot(): Snapshot = synchronized(lock) { snapshotLocked() }

    fun snapshot(generation: Long): Snapshot? = synchronized(lock) {
        if (this.generation == generation && mode != Mode.NONE) {
            snapshotLocked()
        } else {
            null
        }
    }

    private fun snapshotLocked(): Snapshot = Snapshot(
        generation = generation,
        mode = mode,
        target = target,
        engineVolume = engineVolume,
        seamlessAudible = seamlessAudible,
        holdUnmuteCeiling = holdUnmuteCeiling,
        disposing = disposing,
        hasActiveRamp = activeRampToken >= 0L
    )

    /** True while a live ramp is climbing in mode NONE. */
    fun hasActiveRamp(): Boolean = synchronized(lock) {
        activeRampToken >= 0L
    }

    /**
     * The user's latest chosen volume/mute (slider, keys, mute
     * toggle). During a start the runner reads it each step, so
     * a change during the hold/ramp wins. During a live ramp it
     * retargets the ramp, or cancels it into a direct apply when
     * the new target is a lowering, a mute, at/below 100%, or a
     * small final step.
     */
    fun submitTarget(volume: Int, muted: Boolean) {
        synchronized(lock) {
            target = normalize(volume, muted)
            when (mode) {
                Mode.NONE -> {
                    if (activeRampToken >= 0L &&
                        !needsLiveRamp(engineVolume, target)
                    ) {
                        cancelRampLocked(direct = true)
                    }
                }
                Mode.SEAMLESS -> {
                    if (target.volume == 100 && !target.muted) {
                        // Still seamless.
                    } else if (seamlessAudible) {
                        // Already audible at 100: live logic owns
                        // the change (ramp up, direct down/mute).
                        mode = Mode.NONE
                        engineVolume = 100
                    } else {
                        // Not audible yet: hold so the media can
                        // never open louder than chosen, and a
                        // raise cannot snap.
                        mode = Mode.HOLD
                    }
                }
                Mode.IMMEDIATE, Mode.HOLD -> {
                    // The start runner picks the new target up.
                }
            }
        }
    }

    /**
     * The re-apply loop's submission (playing / track / audio
     * device change). Same target update, plus a flag asking the
     * apply task to read the engine back first: a device change
     * can reset the output to the default while our tracked
     * engine volume still says the cap, and re-applying it in one
     * step would snap. With the readback, it ramps instead.
     */
    fun submitReapply(volume: Int, muted: Boolean) {
        submitTarget(volume, muted)
        synchronized(lock) { pendingReapply = true }
    }

    fun takePendingReapply(): Boolean = synchronized(lock) {
        val pending = pendingReapply
        pendingReapply = false
        pending
    }

    fun hasPendingReapply(): Boolean = synchronized(lock) { pendingReapply }

    /** Start finished (verified, ramped, or restored). */
    fun finishStart(generation: Long): Target? = synchronized(lock) {
        if (this.generation != generation || mode == Mode.NONE) {
            null
        } else {
            mode = Mode.NONE
            target
        }
    }


    // -- Live ramp token. --

    fun isRampCurrent(token: Long): Boolean = synchronized(lock) {
        activeRampToken == token && mode == Mode.NONE
    }

    /**
     * Starts a live ramp when the tracked engine gain must climb
     * more than one small step to a target above 100%. Returns
     * the ramp token, or null when a direct apply is correct.
     */
    fun beginRampIfNeeded(): Long? = synchronized(lock) {
        if (mode != Mode.NONE || activeRampToken >= 0L) return null
        if (!needsLiveRamp(engineVolume, target)) return null
        rampToken++
        activeRampToken = rampToken
        rampCancelDirect = false
        activeRampToken
    }

    fun finishRamp(token: Long): Boolean = synchronized(lock) {
        if (activeRampToken != token) {
            false
        } else {
            activeRampToken = -1L
            true
        }
    }

    /**
     * True once when a ramp was cancelled by a user target that
     * needs a direct apply (lowering/mute/small step): the ramp
     * runner applies it immediately instead of leaving it queued
     * behind itself on the audio executor. A switch cancel
     * returns false — the new start owns the audio state and a
     * direct apply could unmute the new media.
     */
    fun consumeRampCancelDirect(): Boolean = synchronized(lock) {
        val direct = rampCancelDirect
        rampCancelDirect = false
        direct
    }

    private fun cancelRampLocked(direct: Boolean) {
        if (activeRampToken >= 0L) {
            activeRampToken = -1L
            rampCancelDirect = direct
        }
    }

    private fun normalize(volume: Int, muted: Boolean): Target {
        val clamped = volume.coerceIn(0, MAX_PLAYER_VOLUME)
        return Target(clamped, muted || clamped == 0)
    }

    companion object {
        /** Small live-ramp step above 100%. */
        const val LIVE_RAMP_STEP = 10

        /** Bounded fallback-ramp step from low after a hold. */
        const val HOLD_RAMP_STEP = 25

        const val VERIFY_ATTEMPTS = 30
        const val VERIFY_INTERVAL_MS = 50L
        const val HOLD_RAMP_INTERVAL_MS = 60L
        const val LIVE_RAMP_MIN_INTERVAL_MS = 40L
        const val LIVE_RAMP_POLL_MS = 25L
        const val LIVE_RAMP_STEP_BOUND_MS = 150L
        /**
         * First-readback retries (2.1.11): a -1/unknown or
         * lagging first readback is retried briefly before any
         * ramp decision, instead of ramping from an assumed
         * 100 the moment it reads -1 (his PC, every start).
         */
        const val READBACK_RETRY_ATTEMPTS = 4
        const val READBACK_RETRY_INTERVAL_MS = 25L

        /**
         * HOLD attempts with a persistently unknown readback
         * before unmuting at the chosen gain directly: the
         * muted applies already set it, and the unmute apply
         * sets volume before unmuting in one gated call.
         */
        const val HOLD_UNKNOWN_ATTEMPTS = 6

        /**
         * A live increase needs the stepped ramp only when it
         * climbs more than one small step to a target above
         * 100%. Lowering, muting, at/below-100% increases and
         * single small steps (one key press) stay direct.
         */
        fun needsLiveRamp(engineVolume: Int, target: Target): Boolean =
            !target.muted &&
                target.volume > 100 &&
                engineVolume >= 0 &&
                target.volume - engineVolume > LIVE_RAMP_STEP
    }
}

/**
 * Readback verification, allowing one point of aout-scale
 * quantization. Unknown readbacks (-1/null, his PC) never
 * match and are handled as unknown, not as a mismatch.
 */
internal fun volumeReadbackMatches(readback: Int?, chosenPercent: Int): Boolean =
    readback != null && readback >= 0 &&
        readback in (chosenPercent - 1)..(chosenPercent + 1)

/** True when the readback channel gave no usable gain. */
internal fun volumeReadbackUnknown(readback: Int?): Boolean =
    readback == null || readback < 0

/** Bounded monotonic steps from [from] up to [to], capped at [to]. */
internal fun volumeRampSteps(from: Int, to: Int, maxStep: Int): List<Int> {
    if (to <= from) return emptyList()
    val steps = mutableListOf<Int>()
    var current = from
    while (current < to) {
        current = minOf(current + maxStep, to)
        steps += current
    }
    return steps
}

/**
 * Native operations for the runners. Implementations gate every
 * call (PlayerNativeGates) and re-check generation/token inside
 * the gate; false means stale/released and the runner aborts
 * without applying anything further.
 */
internal interface VolumeNativeOps {
    fun applyStart(generation: Long, volume: Int, muted: Boolean): Boolean
    fun readbackStart(generation: Long): Int?
    fun applyLive(volume: Int, muted: Boolean): Boolean
    fun applyRamp(token: Long, volume: Int, muted: Boolean): Boolean
    fun readbackLive(): Int?

    /** Honest applied-volume readout, per applied step. */
    fun onApplied(volume: Int)

    /** First readback vs chosen, so his-PC proof is in the log. */
    fun logStartReadback(
        generation: Long,
        chosenVolume: Int,
        readbackVolume: Int?,
        mode: VolumeStartGuard.Mode
    )
}

/**
 * Parking for background playback must restore the chosen
 * volume/mute whenever the guard still owns the gain: a start
 * mode in flight, or a live ramp still climbing in mode NONE
 * (parking mid-ramp otherwise leaves background playback at
 * the partial ramp gain once invalidate cancels the ramp).
 */
internal fun shouldRestoreOnPark(
    snapshot: VolumeStartGuard.Snapshot
): Boolean =
    snapshot.mode != VolumeStartGuard.Mode.NONE ||
        snapshot.hasActiveRamp

internal enum class VolumeStartOutcome {
    SEAMLESS_VERIFIED,
    SEAMLESS_UNVERIFIED,
    IMMEDIATE_VERIFIED,
    IMMEDIATE_UNVERIFIED,
    IMMEDIATE_RAMPED,
    IMMEDIATE_LOWERED,
    IMMEDIATE_MUTED,
    HOLD_VERIFIED,
    HOLD_UNVERIFIED,
    HOLD_MUTED,
    HOLD_RAMPED,
    USER_DIRECT,
    STALE
}

/**
 * Runs one media start's volume discipline on the audio
 * executor, after the bounded start reported STARTED. Sleeps
 * are injected and always happen outside the native gate.
 */
internal fun runVolumeStart(
    guard: VolumeStartGuard,
    generation: Long,
    ops: VolumeNativeOps,
    sleep: (Long) -> Unit
): VolumeStartOutcome {
    val initial = guard.snapshot(generation)
        ?: return VolumeStartOutcome.STALE
    return when (initial.mode) {
        VolumeStartGuard.Mode.SEAMLESS ->
            runSeamlessStart(guard, generation, ops, sleep)
        VolumeStartGuard.Mode.IMMEDIATE ->
            runImmediateStart(guard, generation, ops, sleep)
        VolumeStartGuard.Mode.HOLD ->
            runHoldStart(guard, generation, ops, sleep)
        VolumeStartGuard.Mode.NONE -> VolumeStartOutcome.STALE
    }
}

private fun runSeamlessStart(
    guard: VolumeStartGuard,
    generation: Long,
    ops: VolumeNativeOps,
    sleep: (Long) -> Unit
): VolumeStartOutcome {
    var logged = false
    var unknownStreak = 0
    repeat(VolumeStartGuard.VERIFY_ATTEMPTS) { attempt ->
        if (guard.isDisposing()) return VolumeStartOutcome.STALE
        val snapshot = guard.snapshot(generation)
            ?: return VolumeStartOutcome.STALE
        if (snapshot.mode != VolumeStartGuard.Mode.SEAMLESS) {
            // Escalated by a user change before audible: the
            // hold discipline takes over from here.
            return runHoldStart(guard, generation, ops, sleep)
        }
        if (!ops.applyStart(generation, 100, false)) {
            return VolumeStartOutcome.STALE
        }
        guard.noteSeamlessAudible(generation)
        val readback = ops.readbackStart(generation)
        if (!logged) {
            logged = true
            ops.logStartReadback(
                generation, 100, readback,
                VolumeStartGuard.Mode.SEAMLESS
            )
        }
        if (volumeReadbackMatches(readback, 100)) {
            guard.noteEngine(100)
            guard.finishStart(generation)
            ops.onApplied(100)
            return VolumeStartOutcome.SEAMLESS_VERIFIED
        }
        if (volumeReadbackUnknown(readback)) {
            unknownStreak++
            if (unknownStreak >=
                VolumeStartGuard.READBACK_RETRY_ATTEMPTS
            ) {
                // 100 was applied and the default is 100: a
                // dead readback channel must not keep this
                // runner (and the audio executor) busy.
                guard.noteEngine(100)
                guard.finishStart(generation)
                ops.onApplied(100)
                return VolumeStartOutcome.SEAMLESS_UNVERIFIED
            }
        } else {
            unknownStreak = 0
        }
        if (attempt < VolumeStartGuard.VERIFY_ATTEMPTS - 1) {
            sleep(VolumeStartGuard.VERIFY_INTERVAL_MS)
        }
    }
    // Exactly 100 was applied repeatedly and the default is
    // 100: finish without mute or ramp whatever readback says.
    guard.noteEngine(100)
    guard.finishStart(generation)
    ops.onApplied(100)
    return VolumeStartOutcome.SEAMLESS_UNVERIFIED
}

/**
 * Above-100 start verification. The chosen gain was already
 * applied synchronously at play time (mute + setVolume before
 * play, setVolume + unmute the moment play() returned), so
 * this runner never creates the gain — it only checks it.
 * A matching or persistently unknown readback finishes with
 * one idempotent same-value apply and no ramp (switch at cap
 * is immediate, no delay). Only a known readback below
 * chosen — the immediate apply provably missed — ramps in
 * bounded steps; a known readback above chosen lowers direct.
 */
private fun runImmediateStart(
    guard: VolumeStartGuard,
    generation: Long,
    ops: VolumeNativeOps,
    sleep: (Long) -> Unit
): VolumeStartOutcome {
    val snapshot = guard.snapshot(generation)
        ?: return VolumeStartOutcome.STALE
    // First readback, retried briefly while it is unknown or
    // does not yet match: on his PC it reads -1 on every
    // start, and ramping from an assumed 100 on that -1 was
    // the 2.1.10 delay (and crash fuel). The first value is
    // logged as the his-PC proof either way.
    var readback: Int? = null
    var logged = false
    for (attempt in 0 until
        VolumeStartGuard.READBACK_RETRY_ATTEMPTS) {
        if (guard.isDisposing()) return VolumeStartOutcome.STALE
        if (guard.snapshot(generation) == null) {
            return VolumeStartOutcome.STALE
        }
        readback = ops.readbackStart(generation)
        if (!logged) {
            logged = true
            ops.logStartReadback(
                generation, snapshot.target.volume, readback,
                VolumeStartGuard.Mode.IMMEDIATE
            )
        }
        val current = guard.snapshot(generation)
            ?: return VolumeStartOutcome.STALE
        if (volumeReadbackMatches(readback, current.target.volume)) {
            break
        }
        if (attempt <
            VolumeStartGuard.READBACK_RETRY_ATTEMPTS - 1
        ) {
            sleep(VolumeStartGuard.READBACK_RETRY_INTERVAL_MS)
        }
    }
    if (guard.isDisposing()) return VolumeStartOutcome.STALE
    // Re-read the latest target after the readbacks: a mute or
    // volume change chosen during the start (whose dispatcher
    // task deferred to this runner) must win here, never be
    // lost to the target captured at begin.
    val latest = guard.snapshot(generation)
        ?: return VolumeStartOutcome.STALE
    val chosen = latest.target.volume
    if (latest.target.muted) {
        if (!ops.applyStart(generation, chosen, true)) {
            return VolumeStartOutcome.STALE
        }
        guard.noteEngine(chosen)
        guard.finishStart(generation)
        ops.onApplied(chosen)
        return VolumeStartOutcome.IMMEDIATE_MUTED
    }
    if (volumeReadbackMatches(readback, chosen) ||
        volumeReadbackUnknown(readback)
    ) {
        // Verified, or the readback channel is dead (his PC):
        // the synchronous play-time apply already set the
        // chosen gain. One idempotent same-value apply covers
        // an audio output created after that apply; no ramp,
        // no delay, no snap.
        if (!ops.applyStart(generation, chosen, false)) {
            return VolumeStartOutcome.STALE
        }
        guard.noteEngine(chosen)
        guard.finishStart(generation)
        ops.onApplied(chosen)
        return if (volumeReadbackUnknown(readback)) {
            VolumeStartOutcome.IMMEDIATE_UNVERIFIED
        } else {
            VolumeStartOutcome.IMMEDIATE_VERIFIED
        }
    }
    val known = readback!!
    if (known > chosen) {
        // Louder than chosen (a previous gain persisted, or
        // the user lowered during the start): lowering is
        // direct and instant.
        if (!ops.applyStart(generation, chosen, false)) {
            return VolumeStartOutcome.STALE
        }
        guard.noteEngine(chosen)
        guard.finishStart(generation)
        ops.onApplied(chosen)
        return VolumeStartOutcome.IMMEDIATE_LOWERED
    }
    // Known readback below chosen after retries: the
    // play-time apply provably missed the audio output.
    // Ramp gradually from the audible level — bounded steps,
    // never one sudden jump, never above chosen.
    val from = known.coerceIn(0, chosen)
    guard.noteEngine(from)
    return rampStartGain(guard, generation, ops, sleep, from)
        .let { outcome ->
            if (outcome == VolumeStartOutcome.HOLD_RAMPED) {
                VolumeStartOutcome.IMMEDIATE_RAMPED
            } else {
                outcome
            }
        }
}

private fun runHoldStart(
    guard: VolumeStartGuard,
    generation: Long,
    ops: VolumeNativeOps,
    sleep: (Long) -> Unit
): VolumeStartOutcome {
    var logged = false
    var unknownStreak = 0
    repeat(VolumeStartGuard.VERIFY_ATTEMPTS) { attempt ->
        if (guard.isDisposing()) return VolumeStartOutcome.STALE
        val snapshot = guard.snapshot(generation)
            ?: return VolumeStartOutcome.STALE
        val target = snapshot.target
        val readback = ops.readbackStart(generation)
        if (!logged) {
            logged = true
            ops.logStartReadback(
                generation, target.volume, readback,
                VolumeStartGuard.Mode.HOLD
            )
        }
        if (!target.muted &&
            target.volume > snapshot.holdUnmuteCeiling
        ) {
            // Raised above the ceiling during a hold that began
            // at/below it: unmuting at the full target would be
            // the snap from silence this guard exists to kill.
            // Unmute at the ceiling, then ramp the rest in
            // bounded steps. Mute-apply the ceiling first when
            // not already audible, so a persisted louder gain
            // can never open above the ceiling.
            val ceiling = snapshot.holdUnmuteCeiling
            if (!ops.applyStart(generation, ceiling, true)) {
                return VolumeStartOutcome.STALE
            }
            if (!ops.applyStart(generation, ceiling, false)) {
                return VolumeStartOutcome.STALE
            }
            guard.noteEngine(ceiling)
            ops.onApplied(ceiling)
            return rampStartGain(guard, generation, ops, sleep, ceiling)
        }
        if (volumeReadbackMatches(readback, target.volume)) {
            if (target.muted) {
                guard.noteEngine(target.volume)
                guard.finishStart(generation)
                ops.onApplied(target.volume)
                return VolumeStartOutcome.HOLD_MUTED
            }
            // Verified: apply the unmute at the latest chosen
            // gain. The gated apply sets volume before
            // unmuting, so this can never open louder than
            // chosen.
            if (!ops.applyStart(generation, target.volume, false)) {
                return VolumeStartOutcome.STALE
            }
            guard.noteEngine(target.volume)
            guard.finishStart(generation)
            ops.onApplied(target.volume)
            return VolumeStartOutcome.HOLD_VERIFIED
        }
        // Not verified yet: apply the chosen gain while muted
        // and read back again. Mute first in the native apply.
        if (!ops.applyStart(generation, target.volume, true)) {
            return VolumeStartOutcome.STALE
        }
        if (volumeReadbackUnknown(readback)) {
            unknownStreak++
            if (unknownStreak >=
                VolumeStartGuard.HOLD_UNKNOWN_ATTEMPTS
            ) {
                // The readback channel is dead (his PC reads
                // -1 on every start): the muted applies above
                // already set the chosen gain repeatedly, and
                // the unmute apply sets volume before
                // unmuting in one gated call, so unmute at
                // the chosen gain directly instead of holding
                // silence for the full verify loop and then
                // ramping from low.
                if (target.muted) {
                    guard.noteEngine(target.volume)
                    guard.finishStart(generation)
                    ops.onApplied(target.volume)
                    return VolumeStartOutcome.HOLD_MUTED
                }
                if (!ops.applyStart(
                        generation, target.volume, false
                    )
                ) {
                    return VolumeStartOutcome.STALE
                }
                guard.noteEngine(target.volume)
                guard.finishStart(generation)
                ops.onApplied(target.volume)
                return VolumeStartOutcome.HOLD_UNVERIFIED
            }
        } else {
            unknownStreak = 0
        }
        if (attempt < VolumeStartGuard.VERIFY_ATTEMPTS - 1) {
            sleep(VolumeStartGuard.VERIFY_INTERVAL_MS)
        }
    }
    val snapshot = guard.snapshot(generation)
        ?: return VolumeStartOutcome.STALE
    if (snapshot.target.muted || snapshot.target.volume == 0) {
        guard.noteEngine(snapshot.target.volume)
        guard.finishStart(generation)
        ops.onApplied(snapshot.target.volume)
        return VolumeStartOutcome.HOLD_MUTED
    }
    // Verification never landed: unmute at zero and ramp from
    // low in bounded steps, never above chosen.
    if (!ops.applyStart(generation, 0, false)) {
        return VolumeStartOutcome.STALE
    }
    guard.noteEngine(0)
    ops.onApplied(0)
    return rampStartGain(
        guard, generation, ops, sleep, from = 0,
        maxStep = VolumeStartGuard.HOLD_RAMP_STEP,
        intervalMs = VolumeStartGuard.HOLD_RAMP_INTERVAL_MS
    )
}

/**
 * Stepped gain climb inside a start (IMMEDIATE mismatch or HOLD
 * fallback). Reads the latest target each step: a user lowering,
 * mute, or drop to/below the current step applies directly and
 * ends the ramp; a raise retargets it. Steps are readback-paced
 * with a short bound so a lying/stuck readback cannot stall it.
 */
private fun rampStartGain(
    guard: VolumeStartGuard,
    generation: Long,
    ops: VolumeNativeOps,
    sleep: (Long) -> Unit,
    from: Int,
    maxStep: Int = VolumeStartGuard.LIVE_RAMP_STEP,
    intervalMs: Long = VolumeStartGuard.LIVE_RAMP_MIN_INTERVAL_MS
): VolumeStartOutcome {
    var current = from
    while (true) {
        if (guard.isDisposing()) return VolumeStartOutcome.STALE
        val snapshot = guard.snapshot(generation)
            ?: return VolumeStartOutcome.STALE
        val target = snapshot.target
        if (target.muted || target.volume <= current) {
            val applyVolume = if (target.muted) {
                minOf(current, target.volume)
            } else {
                target.volume
            }
            if (!ops.applyStart(generation, applyVolume, target.muted)) {
                return VolumeStartOutcome.STALE
            }
            guard.noteEngine(applyVolume)
            guard.finishStart(generation)
            ops.onApplied(applyVolume)
            return VolumeStartOutcome.USER_DIRECT
        }
        if (current >= target.volume) {
            guard.noteEngine(target.volume)
            guard.finishStart(generation)
            ops.onApplied(target.volume)
            return VolumeStartOutcome.HOLD_RAMPED
        }
        val step = minOf(current + maxStep, target.volume)
        if (!ops.applyStart(generation, step, false)) {
            return VolumeStartOutcome.STALE
        }
        current = step
        guard.noteEngine(step)
        ops.onApplied(step)
        if (step >= target.volume &&
            guard.snapshot(generation)?.target == target
        ) {
            guard.finishStart(generation)
            return VolumeStartOutcome.HOLD_RAMPED
        }
        paceStep(sleep, step, intervalMs) {
            ops.readbackStart(generation)
        }
        if (guard.isDisposing() ||
            guard.snapshot(generation) == null
        ) {
            return VolumeStartOutcome.STALE
        }
    }
}

/**
 * One audio-apply task (dispatcher drain on the audio executor).
 * Decides from the guard's latest state at execution time, so a
 * coalesced burst or a queued stale task can never apply an old
 * value: direct apply, live ramp, muted hold apply, or defer to
 * the start runner.
 */
internal fun runAudioApply(
    guard: VolumeStartGuard,
    ops: VolumeNativeOps,
    sleep: (Long) -> Unit
) {
    // Disposing or stop-quiescing (F2): no audio native call
    // may land while teardown/stop is unwinding the output.
    if (guard.isDisposing() || guard.isStopQuiesced()) return
    repeat(3) {
        val snapshot = guard.snapshot()
        when (snapshot.mode) {
            VolumeStartGuard.Mode.HOLD -> {
                // Apply the latest chosen gain while muted; the
                // start runner verifies (or, on a dead readback
                // channel, unmutes at the chosen gain) — a
                // dispatcher apply must never unmute a hold.
                val target = snapshot.target
                if (ops.applyStart(
                        snapshot.generation, target.volume, true
                    )
                ) {
                    guard.noteEngine(target.volume)
                }
                return
            }
            VolumeStartGuard.Mode.IMMEDIATE -> {
                // The chosen gain was applied synchronously at
                // play time and the start runner verifies /
                // ramps on a known mismatch; a direct apply
                // here could snap, so defer.
                return
            }
            VolumeStartGuard.Mode.SEAMLESS -> {
                if (ops.applyStart(snapshot.generation, 100, false)) {
                    guard.noteSeamlessAudible(snapshot.generation)
                    ops.onApplied(100)
                }
                return
            }
            VolumeStartGuard.Mode.NONE -> {
                if (guard.hasPendingReapply()) {
                    guard.takePendingReapply()
                    val actual = ops.readbackLive()
                    if (actual != null && actual in 0..MAX_PLAYER_VOLUME) {
                        guard.noteEngine(actual)
                    }
                }
                val token = guard.beginRampIfNeeded()
                if (token != null) {
                    runLiveRamp(guard, token, ops, sleep)
                    return
                }
                if (directApplyLatest(guard, ops)) return
                // State changed under the gated apply; re-decide.
            }
        }
    }
}

/**
 * Direct apply of the latest target: lowering, mute, at/below
 * 100%, or a single small step above 100%. A mute keeps the
 * engine gain where it is (capped at the chosen volume) so a
 * later unmute resumes the ramp instead of jumping.
 */
private fun directApplyLatest(
    guard: VolumeStartGuard,
    ops: VolumeNativeOps
): Boolean {
    if (guard.isDisposing() || guard.isStopQuiesced()) return true
    val snapshot = guard.snapshot()
    if (snapshot.mode != VolumeStartGuard.Mode.NONE) return false
    val target = snapshot.target
    // Already at the chosen gain (keys pressed past the cap
    // clamp back to it): no redundant native apply.
    if (!target.muted && snapshot.engineVolume == target.volume) {
        return true
    }
    val applyVolume = when {
        target.volume == 0 -> 0
        target.muted && snapshot.engineVolume >= 0 ->
            minOf(snapshot.engineVolume, target.volume)
        else -> target.volume
    }
    if (!ops.applyLive(applyVolume, target.muted)) return false
    guard.noteEngine(applyVolume)
    ops.onApplied(applyVolume)
    return true
}

/**
 * Live stepped ramp above 100%: small steps, next step only
 * after the readback confirms the previous one or a short bound
 * passes, latest target wins, never above target. Gradual with
 * no sudden jump; not claimed instant.
 */
internal fun runLiveRamp(
    guard: VolumeStartGuard,
    token: Long,
    ops: VolumeNativeOps,
    sleep: (Long) -> Unit
) {
    while (true) {
        if (guard.isDisposing()) return
        if (!guard.isRampCurrent(token)) {
            if (guard.consumeRampCancelDirect()) {
                directApplyLatest(guard, ops)
            }
            return
        }
        val snapshot = guard.snapshot()
        val target = snapshot.target
        val engine = snapshot.engineVolume
        if (engine < 0 || target.muted || target.volume <= engine) {
            guard.finishRamp(token)
            directApplyLatest(guard, ops)
            return
        }
        val step = minOf(
            engine + VolumeStartGuard.LIVE_RAMP_STEP,
            target.volume
        )
        if (!ops.applyRamp(token, step, false)) {
            if (guard.consumeRampCancelDirect()) {
                directApplyLatest(guard, ops)
            }
            return
        }
        guard.noteEngine(step)
        ops.onApplied(step)
        if (step >= target.volume &&
            guard.snapshot().target == target
        ) {
            guard.finishRamp(token)
            return
        }
        paceStep(
            sleep, step,
            VolumeStartGuard.LIVE_RAMP_MIN_INTERVAL_MS
        ) { ops.readbackLive() }
    }
}

/**
 * Waits between ramp steps: at least [minIntervalMs], until the
 * readback confirms [step], at most the step bound. An unknown
 * readback (-1/null — his PC's dead readback channel) proceeds
 * after the minimum interval: waiting the full bound for a
 * channel that never answers was pure delay at max volume. A
 * known lagging readback still paces to the bound, and a
 * lying/stuck known readback cannot stall the ramp past it.
 */
private fun paceStep(
    sleep: (Long) -> Unit,
    step: Int,
    minIntervalMs: Long,
    readback: () -> Int?
) {
    var waited = 0L
    while (waited < VolumeStartGuard.LIVE_RAMP_STEP_BOUND_MS) {
        sleep(VolumeStartGuard.LIVE_RAMP_POLL_MS)
        waited += VolumeStartGuard.LIVE_RAMP_POLL_MS
        if (waited >= minIntervalMs) {
            val actual = readback()
            if (volumeReadbackUnknown(actual) ||
                volumeReadbackMatches(actual, step)
            ) {
                return
            }
        }
    }
}

