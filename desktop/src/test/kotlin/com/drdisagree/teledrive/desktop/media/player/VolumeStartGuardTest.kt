package com.drdisagree.teledrive.desktop.media.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PC 2.1.10 volume snap: switch at 200% opened at libVLC's
 * per-media default (~100%) and snapped to 200% seconds later;
 * raising to max during playback landed the same delayed jump.
 * The guard must make the chosen gain present from the first
 * audible frame (per-media :volume option), fall back to a
 * stepped ramp / mute-until-verified when the option is inert,
 * keep exactly-100% seamless, never open louder than chosen
 * below 100%, and ramp live increases above 100%.
 */
class VolumeStartGuardTest {

    private class FakeOps(
        private val guard: VolumeStartGuard,
        var readback: Int? = null
    ) : VolumeNativeOps {
        val events = mutableListOf<String>()
        val appliedReadouts = mutableListOf<Int>()
        var onReadback: (() -> Unit)? = null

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

    // -- Per-media :volume option scale (256 = 100%). --

    @Test
    fun `volume media option uses the aout scale`() {
        assertEquals(":volume=0", volumeMediaOption(0))
        assertEquals(":volume=128", volumeMediaOption(50))
        assertEquals(":volume=256", volumeMediaOption(100))
        assertEquals(":volume=384", volumeMediaOption(150))
        assertEquals(":volume=512", volumeMediaOption(200))
        assertEquals(":volume=512", volumeMediaOption(250))
        assertEquals(":volume=0", volumeMediaOption(-5))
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
    fun `switch at 200 with option honoured has no mute gap and no apply`() {
        val guard = VolumeStartGuard()
        val mode = guard.begin(generation = 1L, volume = 200, muted = false)
        assertEquals(VolumeStartGuard.Mode.OPTION, mode)
        assertFalse(guard.needsPreMute(1L))

        val ops = FakeOps(guard, readback = 200)
        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.OPTION_VERIFIED, outcome)
        assertTrue(ops.events.none { it.contains("-apply:") })
        assertTrue(ops.events.contains("log:OPTION:200:200"))
        assertEquals(200, guard.snapshot().engineVolume)
    }

    @Test
    fun `switch at 150 with option inert ramps from default never jumping`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 150, muted = false)
        val ops = FakeOps(guard, readback = 100)

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.OPTION_RAMPED, outcome)
        assertEquals(listOf(110, 120, 130, 140, 150), ops.unmutedApplies())
        assertTrue(ops.muteApplies().isEmpty())
    }

    @Test
    fun `switch at 200 with option inert ramps in bounded steps to max`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 200, muted = false)
        val ops = FakeOps(guard, readback = 100)

        runVolumeStart(guard, 1L, ops, noSleep())

        val steps = ops.unmutedApplies()
        assertEquals((110..200 step 10).toList(), steps)
        assertTrue(steps.zipWithNext().all { (a, b) -> b - a in 1..10 })
        assertEquals(200, ops.appliedReadouts.last())
    }

    @Test
    fun `below 100 holds muted until verified and never opens louder`() {
        val guard = VolumeStartGuard()
        val mode = guard.begin(generation = 1L, volume = 50, muted = false)
        assertEquals(VolumeStartGuard.Mode.HOLD, mode)
        assertTrue(guard.needsPreMute(1L))

        // Option inert: aout born at the 100 default, held muted.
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
        // Muted apply of the chosen volume precedes the unmute.
        val mutedApply = ops.events.indexOf("start-apply:50:true")
        val unmute = ops.events.indexOf("start-apply:50:false")
        assertTrue(mutedApply in 0 until unmute)
    }

    @Test
    fun `below 100 with option honoured unmutes on first readback`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 50, muted = false)
        val ops = FakeOps(guard, readback = 50)

        val outcome = runVolumeStart(guard, 1L, ops, noSleep())

        assertEquals(VolumeStartOutcome.HOLD_VERIFIED, outcome)
        assertEquals(listOf("start-apply:50:false"), ops.events.filter {
            it.contains("-apply:")
        })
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
        val mutedOps = FakeOps(mutedGuard, readback = 200)
        assertEquals(
            VolumeStartOutcome.HOLD_MUTED,
            runVolumeStart(mutedGuard, 1L, mutedOps, noSleep())
        )
        assertTrue(mutedOps.unmutedApplies().isEmpty())
    }

    @Test
    fun `unverified hold ramps from low in bounded steps never above chosen`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 50, muted = false)
        // Readback never confirms (stuck at the default).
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
                guard.begin(generation = 2L, volume = 200, muted = false)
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
    fun `user mute during option ramp wins and stops the ramp`() {
        val guard = VolumeStartGuard()
        guard.begin(generation = 1L, volume = 200, muted = false)
        val ops = FakeOps(guard, readback = 100)
        var sleeps = 0
        val outcome = runVolumeStart(guard, 1L, ops) {
            sleeps++
            if (sleeps == 2) guard.submitTarget(volume = 200, muted = true)
        }

        assertEquals(VolumeStartOutcome.USER_DIRECT, outcome)
        assertTrue(ops.unmutedApplies().all { it <= 120 })
        assertTrue(ops.muteApplies().isNotEmpty())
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
    fun `drag 100 to 200 ramps in bounded monotonic steps`() {
        val guard = playingGuard(engine = 100)
        guard.submitTarget(volume = 200, muted = false)
        val ops = FakeOps(guard, readback = null)

        runAudioApply(guard, ops, noSleep())

        val steps = ops.unmutedApplies()
        assertEquals((110..200 step 10).toList(), steps)
        assertTrue(steps.zipWithNext().all { (a, b) -> b - a in 1..10 })
        assertEquals(200, guard.snapshot().engineVolume)
        assertEquals(200, ops.appliedReadouts.last())
    }

    @Test
    fun `keys stepping to max apply each small step directly`() {
        val guard = playingGuard(engine = 100)
        val ops = FakeOps(guard, readback = null)
        var volume = 100
        while (volume < 200) {
            volume += 5
            guard.submitTarget(volume = volume, muted = false)
            runAudioApply(guard, ops, noSleep())
        }

        assertEquals((105..200 step 5).toList(), ops.unmutedApplies())
        assertEquals(200, guard.snapshot().engineVolume)
    }

    @Test
    fun `rapid keys coalesced to max ramp instead of one jump`() {
        val guard = playingGuard(engine = 100)
        // Dispatcher coalescing collapses the burst to the latest.
        guard.submitTarget(volume = 200, muted = false)
        val ops = FakeOps(guard, readback = null)

        runAudioApply(guard, ops, noSleep())

        assertTrue(ops.unmutedApplies().size > 1)
        assertTrue(ops.unmutedApplies().first() <= 110)
    }

    @Test
    fun `lowering 200 to 80 is direct and instant`() {
        val guard = playingGuard(engine = 200)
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
        guard.submitTarget(volume = 200, muted = false)
        val ops = FakeOps(guard, readback = null)
        var sleeps = 0

        runAudioApply(guard, ops) {
            sleeps++
            if (sleeps == 2) guard.submitTarget(volume = 160, muted = false)
        }

        val steps = ops.unmutedApplies()
        assertEquals(160, steps.last())
        assertTrue(steps.all { it <= 160 })
        assertTrue(steps.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun `mute mid ramp cancels and unmute resumes the ramp`() {
        val guard = playingGuard(engine = 100)
        guard.submitTarget(volume = 200, muted = false)
        val ops = FakeOps(guard, readback = null)
        var sleeps = 0

        runAudioApply(guard, ops) {
            sleeps++
            if (sleeps == 2) guard.submitTarget(volume = 200, muted = true)
        }

        val rampedBeforeMute = ops.unmutedApplies()
        assertTrue(rampedBeforeMute.all { it <= 120 })
        assertTrue(ops.muteApplies().isNotEmpty())
        val engineAtMute = guard.snapshot().engineVolume
        assertTrue(engineAtMute in 100..120)

        // Unmute: the remaining gain ramps, it does not jump.
        ops.events.clear()
        guard.submitTarget(volume = 200, muted = false)
        runAudioApply(guard, ops, noSleep())
        val resumed = ops.unmutedApplies()
        assertTrue(resumed.first() <= engineAtMute + 10)
        assertEquals(200, resumed.last())
    }

    @Test
    fun `switch cancels a live ramp without applying to the new media`() {
        val guard = playingGuard(engine = 100)
        guard.submitTarget(volume = 200, muted = false)
        val ops = FakeOps(guard, readback = null)
        var sleeps = 0

        runAudioApply(guard, ops) {
            sleeps++
            if (sleeps == 2) {
                guard.begin(generation = 2L, volume = 200, muted = false)
            }
        }

        assertTrue(ops.unmutedApplies().all { it <= 120 })
        assertEquals(VolumeStartGuard.Mode.OPTION, guard.snapshot().mode)
    }

    @Test
    fun `reapply after device reset ramps from the actual readback`() {
        val guard = playingGuard(engine = 200)
        // Device change reset the aout to the default; the
        // re-apply loop submits the same chosen 200.
        guard.submitReapply(volume = 200, muted = false)
        val ops = FakeOps(guard, readback = 100)

        runAudioApply(guard, ops, noSleep())

        assertEquals((110..200 step 10).toList(), ops.unmutedApplies())
    }

    @Test
    fun `ramp step plans are bounded monotonic and capped at target`() {
        assertEquals(
            listOf(25, 50, 75, 100, 125, 150, 175, 200),
            volumeRampSteps(from = 0, to = 200, maxStep = 25)
        )
        assertEquals(
            listOf(110, 120, 130, 140, 150),
            volumeRampSteps(from = 100, to = 150, maxStep = 10)
        )
        assertEquals(emptyList<Int>(), volumeRampSteps(100, 100, 10))
        assertEquals(listOf(200), volumeRampSteps(195, 200, 10))
    }
}
