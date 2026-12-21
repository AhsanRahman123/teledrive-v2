package com.drdisagree.teledrive.desktop.media.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PC 2.1.11 volume: cap 150 (was 200), per-media :volume
 * option dropped (first readback -1 on every start on his
 * PC), chosen gain applied synchronously at play time so a
 * switch at cap starts at cap immediately — no ramp delay,
 * no snap. The runner verifies: unknown readback finishes
 * with one idempotent apply and no ramp; only a known
 * mismatch ramps (bounded steps) or lowers direct. Below
 * 100% never opens louder than chosen; exactly 100% is
 * seamless; live raises ramp in at most 5 steps; disposal
 * aborts every runner between steps.
 */
class VolumeStartGuardTest {

    private class FakeOps(
        private val guard: VolumeStartGuard,
        var readback: Int? = null
    ) : VolumeNativeOps {
        val events = mutableListOf<String>()
        val appliedReadouts = mutableListOf<Int>()
        var onReadback: (() -> Unit)? = null

        /** Engine state as the native applies left it. */
        var engineVolume: Int = -1
        var engineMuted: Boolean = false

        override fun applyStart(
            generation: Long,
            volume: Int,
            muted: Boolean
        ): Boolean {
            if (!guard.isCurrent(generation)) {
                events += "stale-start-apply:$volume:$muted"
                return false
            }
            events += "start-apply:$volume:$muted"
            engineVolume = volume
            engineMuted = muted
            return true
        }

        override fun readbackStart(generation: Long): Int? {
            events += "start-readback"
            onReadback?.invoke()
            return if (guard.isCurrent(generation)) readback else null
        }

        override fun applyLive(volume: Int, muted: Boolean): Boolean {
            val snapshot = guard.snapshot()
            if (snapshot.mode != VolumeStartGuard.Mode.NONE ||
                snapshot.target.volume != volume && !muted
            ) {
                events += "stale-live-apply:$volume:$muted"
                return false
            }
            events += "live-apply:$volume:$muted"
            engineVolume = volume
            engineMuted = muted
            return true
        }

        override fun applyRamp(
            token: Long,
            volume: Int,
            muted: Boolean
        ): Boolean {
            if (!guard.isRampCurrent(token)) {
                events += "stale-ramp-apply:$volume:$muted"
                return false
            }
            events += "ramp-apply:$volume:$muted"
            engineVolume = volume
            engineMuted = muted
            return true
        }

        override fun readbackLive(): Int? {
            events += "live-readback"
            onReadback?.invoke()
            return readback
        }

        override fun onApplied(volume: Int) {
            appliedReadouts += volume
        }

        override fun logStartReadback(
            generation: Long,
            chosenVolume: Int,
            readbackVolume: Int?,
            mode: VolumeStartGuard.Mode
        ) {
            events += "log:$mode:$chosenVolume:$readbackVolume"
        }

        fun unmutedApplies(): List<Int> = events
            .filter { it.contains("-apply:") && it.endsWith(":false") }
            .map { it.substringAfter("-apply:").substringBefore(":").toInt() }

        fun muteApplies(): List<String> =
            events.filter { it.contains("-apply:") && it.endsWith(":true") }
    }

    private fun noSleep(): (Long) -> Unit = { }

    // -- Cap (2.1.11 his order: below 200, no delay at max). --

    @Test
    fun `cap is 150 and every entry point clamps to it`() {
        assertEquals(150, MAX_PLAYER_VOLUME)
        val guard = VolumeStartGuard()
        // Stored 200 from before the cap migrates to the cap.
        guard.begin(generation = 1L, volume = 200, muted = false)
        assertEquals(150, guard.snapshot().target.volume)
        guard.submitTarget(volume = 999, muted = false)
        assertEquals(150, guard.snapshot().target.volume)
        guard.submitTarget(volume = -5, muted = false)
        assertEquals(0, guard.snapshot().target.volume)
        assertEquals(150, clampVideoVolume(200))
    }

    @Test
    fun `pre-mute covers hold and immediate but not seamless`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 150, muted = false)
        assertTrue(guard.needsPreMute(1L))
        guard.begin(generation = 2L, volume = 82, muted = false)
        assertTrue(guard.needsPreMute(2L))
        guard.begin(generation = 3L, volume = 100, muted = false)
        assertFalse(guard.needsPreMute(3L))
    }

    // -- Start modes. --

    @Test
    fun `exactly 100 unmuted is seamless with no mute and no ramp`() {
        val guard = VolumeStartGuard()
        val mode = guard.begin(generation = 1L, volume = 100, muted = false)
        assertEquals(VolumeStartGuard.Mode.SEAMLESS, mode)
        assertFalse(guard.needsPreMute(1L))

        val ops = FakeOps(guard, readback = 100)
        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.SEAMLESS_VERIFIED, outcome)
        assertTrue(ops.muteApplies().isEmpty())
        assertTrue(ops.unmutedApplies().all { it == 100 })
    }

    @Test
    fun `switch at cap with dead readback is immediate no ramp`() {
        // His PC: first readback -1 on every start. The gain
        // was applied synchronously at play time; the runner
        // retries the readback briefly, then finishes with ONE
        // idempotent apply at cap — no ramp steps, no delay.
        val guard = VolumeStartGuard()
        val mode = guard.begin(generation = 1L, volume = 150, muted = false)
        assertEquals(VolumeStartGuard.Mode.IMMEDIATE, mode)

        val ops = FakeOps(guard, readback = -1)
        var sleptMs = 0L
        val outcome = runVolumeStart(guard, 1L, ops) { sleptMs += it }

        assertEquals(VolumeStartOutcome.IMMEDIATE_UNVERIFIED, outcome)
        assertEquals(listOf(150), ops.unmutedApplies())
        assertTrue(ops.muteApplies().isEmpty())
        assertTrue(ops.events.contains("log:IMMEDIATE:150:-1"))
        assertEquals(150, guard.snapshot().engineVolume)
        // Only the brief readback retries: 3 x 25 ms.
        assertEquals(75L, sleptMs)
    }

    @Test
    fun `switch at cap with matching readback verifies no ramp`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 150, muted = false)
        val ops = FakeOps(guard, readback = 150)

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.IMMEDIATE_VERIFIED, outcome)
        assertEquals(listOf(150), ops.unmutedApplies())
        assertEquals(150, guard.snapshot().engineVolume)
    }

    @Test
    fun `first readback minus one retries before any ramp decision`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 150, muted = false)
        val ops = FakeOps(guard, readback = -1)
        var readbacks = 0
        ops.onReadback = {
            readbacks++
            if (readbacks >= 2) ops.readback = 150
        }

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.IMMEDIATE_VERIFIED, outcome)
        assertEquals(listOf(150), ops.unmutedApplies())
    }

    @Test
    fun `known mismatch below cap ramps in bounded steps`() {
        // Only a KNOWN readback below chosen (immediate apply
        // provably missed) ramps: 5 bounded steps to cap.
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 150, muted = false)
        val ops = FakeOps(guard, readback = 100)

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.IMMEDIATE_RAMPED, outcome)
        assertEquals(listOf(110, 120, 130, 140, 150), ops.unmutedApplies())
        assertTrue(ops.muteApplies().isEmpty())
    }

    @Test
    fun `below 100 holds muted until verified and never opens louder`() {
        val guard = VolumeStartGuard()
        val mode = guard.begin(generation = 1L, volume = 50, muted = false)
        assertEquals(VolumeStartGuard.Mode.HOLD, mode)
        assertTrue(guard.needsPreMute(1L))

        val ops = FakeOps(guard, readback = 100)
        var readbacks = 0
        ops.onReadback = {
            readbacks++
            if (readbacks >= 2) ops.readback = 50
        }
        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.HOLD_VERIFIED, outcome)
        assertTrue(ops.unmutedApplies().all { it <= 50 })
        assertEquals(50, ops.unmutedApplies().last())
        val mutedApply = ops.events.indexOf("start-apply:50:true")
        val unmute = ops.events.indexOf("start-apply:50:false")
        assertTrue(mutedApply in 0 until unmute)
    }

    @Test
    fun `hold with dead readback unmutes at chosen without long delay`() {
        // 82% HOLD on his PC read -1 first: after a few muted
        // applies, unmute at the chosen gain directly instead
        // of 1.5 s of verify loop plus a ramp from low.
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 82, muted = false)
        val ops = FakeOps(guard, readback = -1)
        var sleptMs = 0L

        val outcome = runVolumeStart(guard, 1L, ops) { sleptMs += it }

        assertEquals(VolumeStartOutcome.HOLD_UNVERIFIED, outcome)
        assertEquals(listOf(82), ops.unmutedApplies())
        assertFalse(ops.engineMuted)
        assertEquals(82, ops.engineVolume)
        assertTrue(sleptMs <= 300L)
    }

    @Test
    fun `zero volume and muted chosen stay muted`() {
        val zeroGuard = VolumeStartGuard()
        zeroGuard.begin(generation = 1L, volume = 0, muted = false)
        val zeroOps = FakeOps(zeroGuard, readback = 0)
        assertEquals(
            VolumeStartOutcome.HOLD_MUTED,
            runVolumeStart(zeroGuard, 1L, zeroOps, noSleep())
        )
        assertTrue(zeroOps.unmutedApplies().isEmpty())

        val mutedGuard = VolumeStartGuard()
        mutedGuard.begin(generation = 1L, volume = 200, muted = true)
        assertTrue(mutedGuard.needsPreMute(1L))
        assertEquals(150, mutedGuard.snapshot().target.volume)
        val mutedOps = FakeOps(mutedGuard, readback = 150)
        assertEquals(
            VolumeStartOutcome.HOLD_MUTED,
            runVolumeStart(mutedGuard, 1L, mutedOps, noSleep())
        )
        assertTrue(mutedOps.unmutedApplies().isEmpty())
    }

    @Test
    fun `known stuck readback hold ramps from low never above chosen`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 50, muted = false)
        val ops = FakeOps(guard, readback = 100)

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.HOLD_RAMPED, outcome)
        val audible = ops.unmutedApplies()
        assertEquals(listOf(0, 25, 50), audible)
        assertTrue(audible.all { it <= 50 })
    }

    @Test
    fun `stale generation aborts the hold without unmuting`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 50, muted = false)
        val ops = FakeOps(guard, readback = 100)
        var slept = false
        val outcome = runVolumeStart(guard, 1L, ops) {
            if (!slept) {
                slept = true
                guard.begin(generation = 2L, volume = 150, muted = false)
            }
        }

        assertEquals(VolumeStartOutcome.STALE, outcome)
        assertTrue(ops.unmutedApplies().isEmpty())
    }

    @Test
    fun `user change during hold wins`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 50, muted = false)
        val ops = FakeOps(guard, readback = 100)
        var changed = false
        ops.onReadback = {
            if (!changed) {
                changed = true
                guard.submitTarget(volume = 30, muted = false)
                ops.readback = 30
            }
        }

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.HOLD_VERIFIED, outcome)
        assertEquals(30, ops.unmutedApplies().last())
        assertTrue(ops.unmutedApplies().all { it <= 30 })
    }

    @Test
    fun `user mute during immediate ramp wins and stops the ramp`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 150, muted = false)
        val ops = FakeOps(guard, readback = 100)
        var sleeps = 0
        val outcome = runVolumeStart(guard, 1L, ops) {
            sleeps++
            // Readback retries sleep first; mute lands mid-ramp.
            if (sleeps == 6) guard.submitTarget(volume = 150, muted = true)
        }

        assertEquals(VolumeStartOutcome.USER_DIRECT, outcome)
        assertTrue(ops.unmutedApplies().all { it <= 130 })
        assertTrue(ops.muteApplies().isNotEmpty())
    }

    // -- Disposal (2.1.11 crash fix 3). --

    @Test
    fun `disposing aborts a start ramp between steps`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 150, muted = false)
        val ops = FakeOps(guard, readback = 100)
        var sleeps = 0
        val outcome = runVolumeStart(guard, 1L, ops) {
            sleeps++
            if (sleeps == 5) guard.invalidate()
        }

        assertEquals(VolumeStartOutcome.STALE, outcome)
        assertTrue(guard.isDisposing())
        assertTrue(ops.unmutedApplies().all { it <= 120 })
    }

    @Test
    fun `disposing aborts a live ramp with no direct apply`() {
        val guard = playingGuard(engine = 100)
        guard.submitTarget(volume = 150, muted = false)
        val ops = FakeOps(guard, readback = null)
        var sleeps = 0

        runAudioApply(guard, ops) {
            sleeps++
            if (sleeps == 2) guard.invalidate()
        }

        assertTrue(ops.unmutedApplies().all { it <= 110 })
        assertTrue(ops.muteApplies().isEmpty())
    }

    // -- Live increases above 100. --

    private fun playingGuard(engine: Int): VolumeStartGuard {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = engine, muted = false)
        guard.finishStart(1L)
        guard.noteEngine(engine)
        return guard
    }

    @Test
    fun `drag 100 to cap ramps five bounded steps instant feeling`() {
        val guard = playingGuard(engine = 100)
        guard.submitTarget(volume = 150, muted = false)
        // Dead readback channel (his PC): steps proceed after
        // the minimum interval, not the full bound.
        val ops = FakeOps(guard, readback = -1)
        var sleptMs = 0L

        runAudioApply(guard, ops) { sleptMs += it }

        assertEquals(
            listOf(110, 120, 130, 140, 150), ops.unmutedApplies()
        )
        assertEquals(150, guard.snapshot().engineVolume)
        assertEquals(150, ops.appliedReadouts.last())
        // 4 paces x 50 ms: raise to cap lands in ~200 ms of
        // pacing, not the 1.5 s the 200 cap took on his PC.
        assertEquals(200L, sleptMs)
    }

    @Test
    fun `keys stepping to cap apply each small step directly`() {
        val guard = playingGuard(engine = 100)
        val ops = FakeOps(guard, readback = null)
        var volume = 100
        while (volume < 150) {
            volume += 5
            guard.submitTarget(volume = volume, muted = false)
            runAudioApply(guard, ops, noSleep())
        }
        // Keys cannot exceed the cap.
        guard.submitTarget(volume = 155, muted = false)
        runAudioApply(guard, ops, noSleep())

        assertEquals((105..150 step 5).toList(), ops.unmutedApplies())
        assertEquals(150, guard.snapshot().engineVolume)
    }

    @Test
    fun `rapid keys coalesced to cap ramp instead of one jump`() {
        val guard = playingGuard(engine = 100)
        guard.submitTarget(volume = 150, muted = false)
        val ops = FakeOps(guard, readback = null)

        runAudioApply(guard, ops, noSleep())

        assertTrue(ops.unmutedApplies().size > 1)
        assertTrue(ops.unmutedApplies().first() <= 110)
    }

    @Test
    fun `lowering cap to 80 is direct and instant`() {
        val guard = playingGuard(engine = 150)
        guard.submitTarget(volume = 80, muted = false)
        val ops = FakeOps(guard, readback = null)

        runAudioApply(guard, ops, noSleep())

        assertEquals(listOf(80), ops.unmutedApplies())
    }

    @Test
    fun `increase at or below 100 is direct as today`() {
        val guard = playingGuard(engine = 50)
        guard.submitTarget(volume = 100, muted = false)
        val ops = FakeOps(guard, readback = null)

        runAudioApply(guard, ops, noSleep())

        assertEquals(listOf(100), ops.unmutedApplies())
    }

    @Test
    fun `target change mid ramp retargets and never exceeds new target`() {
        val guard = playingGuard(engine = 100)
        guard.submitTarget(volume = 150, muted = false)
        val ops = FakeOps(guard, readback = null)
        var sleeps = 0

        runAudioApply(guard, ops) {
            sleeps++
            if (sleeps == 2) guard.submitTarget(volume = 140, muted = false)
        }

        val steps = ops.unmutedApplies()
        assertEquals(140, steps.last())
        assertTrue(steps.all { it <= 140 })
        assertTrue(steps.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun `mute mid ramp cancels and unmute resumes the ramp`() {
        val guard = playingGuard(engine = 100)
        guard.submitTarget(volume = 150, muted = false)
        val ops = FakeOps(guard, readback = null)
        var sleeps = 0

        runAudioApply(guard, ops) {
            sleeps++
            if (sleeps == 2) guard.submitTarget(volume = 150, muted = true)
        }

        val rampedBeforeMute = ops.unmutedApplies()
        assertTrue(rampedBeforeMute.all { it <= 120 })
        assertTrue(ops.muteApplies().isNotEmpty())
        val engineAtMute = guard.snapshot().engineVolume
        assertTrue(engineAtMute in 100..120)

        ops.events.clear()
        guard.submitTarget(volume = 150, muted = false)
        runAudioApply(guard, ops, noSleep())
        val resumed = ops.unmutedApplies()
        assertTrue(resumed.first() <= engineAtMute + 10)
        assertEquals(150, resumed.last())
    }

    @Test
    fun `switch cancels a live ramp without applying to the new media`() {
        val guard = playingGuard(engine = 100)
        guard.submitTarget(volume = 150, muted = false)
        val ops = FakeOps(guard, readback = null)
        var sleeps = 0

        runAudioApply(guard, ops) {
            sleeps++
            if (sleeps == 2) {
                guard.begin(generation = 2L, volume = 150, muted = false)
            }
        }

        assertTrue(ops.unmutedApplies().all { it <= 120 })
        assertEquals(VolumeStartGuard.Mode.IMMEDIATE, guard.snapshot().mode)
    }

    @Test
    fun `reapply after device reset ramps from the actual readback`() {
        val guard = playingGuard(engine = 150)
        guard.submitReapply(volume = 150, muted = false)
        val ops = FakeOps(guard, readback = 100)

        runAudioApply(guard, ops, noSleep())

        assertEquals(
            listOf(110, 120, 130, 140, 150), ops.unmutedApplies()
        )
    }

    @Test
    fun `ramp step plans are bounded monotonic and capped at target`() {
        assertEquals(
            listOf(25, 50, 75, 100, 125, 150),
            volumeRampSteps(from = 0, to = 150, maxStep = 25)
        )
        assertEquals(
            listOf(110, 120, 130, 140, 150),
            volumeRampSteps(from = 100, to = 150, maxStep = 10)
        )
        assertEquals(emptyList<Int>(), volumeRampSteps(100, 100, 10))
        assertEquals(listOf(150), volumeRampSteps(145, 150, 10))
    }

    // -- Guardian regressions carried from 2.1.10. --

    @Test
    fun `dispatcher during a hold never unmutes`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 50, muted = false)
        val ops = FakeOps(guard, readback = 50)

        guard.submitTarget(volume = 60, muted = false)
        runAudioApply(guard, ops, noSleep())
        assertTrue(ops.unmutedApplies().isEmpty())

        ops.readback = 60
        val outcome = runVolumeStart(guard, 1L, ops, noSleep())
        assertEquals(VolumeStartOutcome.HOLD_VERIFIED, outcome)
        assertFalse(ops.engineMuted)
        assertEquals(60, ops.engineVolume)
    }

    @Test
    fun `mute chosen during an immediate start is not lost`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 150, muted = false)
        guard.submitTarget(volume = 150, muted = true)
        val ops = FakeOps(guard, readback = 150)
        runAudioApply(guard, ops, noSleep())

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.IMMEDIATE_MUTED, outcome)
        assertTrue(ops.engineMuted)
        assertEquals(listOf("start-apply:150:true"), ops.muteApplies())
    }

    @Test
    fun `lowering during an immediate start applies the latest target`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 150, muted = false)
        guard.submitTarget(volume = 130, muted = false)
        val ops = FakeOps(guard, readback = 150)

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.IMMEDIATE_LOWERED, outcome)
        assertEquals(listOf(130), ops.unmutedApplies())
        assertFalse(ops.engineMuted)
    }

    @Test
    fun `park during a live ramp restores the chosen volume`() {
        val guard = playingGuard(engine = 100)
        guard.submitTarget(volume = 150, muted = false)
        val token = guard.beginRampIfNeeded()
        assertTrue(token != null)

        val snapshot = guard.snapshot()
        assertEquals(VolumeStartGuard.Mode.NONE, snapshot.mode)
        assertTrue(snapshot.hasActiveRamp)
        assertTrue(guard.hasActiveRamp())
        assertTrue(shouldRestoreOnPark(snapshot))
        assertEquals(150, snapshot.target.volume)

        guard.finishRamp(token!!)
        assertFalse(shouldRestoreOnPark(guard.snapshot()))
    }

    @Test
    fun `raise above 100 during a hold unmutes at 100 and ramps`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 50, muted = false)
        guard.submitTarget(volume = 150, muted = false)
        val ops = FakeOps(guard, readback = 50)

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.HOLD_RAMPED, outcome)
        assertEquals((100..150 step 10).toList(), ops.unmutedApplies())
        val mutedCeiling = ops.events.indexOf("start-apply:100:true")
        val unmuteCeiling = ops.events.indexOf("start-apply:100:false")
        assertTrue(mutedCeiling in 0 until unmuteCeiling)
        assertFalse(ops.engineMuted)
        assertEquals(150, ops.engineVolume)
    }

    @Test
    fun `dispatcher during hold raised above ceiling does not jump`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 50, muted = false)
        guard.submitTarget(volume = 150, muted = false)
        val ops = FakeOps(guard, readback = 150)

        runAudioApply(guard, ops, noSleep())
        assertTrue(ops.unmutedApplies().isEmpty())

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())
        assertEquals(VolumeStartOutcome.HOLD_RAMPED, outcome)
        assertEquals((100..150 step 10).toList(), ops.unmutedApplies())
    }

    @Test
    fun `appearance flip hold at cap unmutes at its gain`() {
        val guard = VolumeStartGuard()
        guard.beginHold(generation = 1L, volume = 150, muted = false)
        val ops = FakeOps(guard, readback = 150)

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.HOLD_VERIFIED, outcome)
        assertEquals(listOf(150), ops.unmutedApplies())
        assertFalse(ops.engineMuted)
    }
}
