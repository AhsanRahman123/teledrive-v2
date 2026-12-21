package com.drdisagree.teledrive.desktop.media.player

import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.11 crash stress, simulated/unit level (his-PC proof rows
 * are named in report-2.1.11.md; these do not claim the native
 * crash is proven gone). His exact 2026-12-22 sequence was:
 * raise to max, switch videos rapidly, teardown stop/release
 * raced a still-running volume ramp. Simulated here:
 *
 * - raise-to-cap then switch, rapid, x50;
 * - 82% HOLD switch x50 (his pre-crash sequence);
 * - switch during a live ramp at 0.3 / 0.6 / 1.0 s;
 * - quiesce drain-join completes before retire begins;
 * - quiet window after the last audio native call before stop.
 *
 * Invariants every cycle: no apply after disposing, no step
 * above the 150 cap, no single jump above 10 points in a
 * ramp, retire strictly after the runner exited.
 */
class VolumeCrashStressTest {

    private class FakeOps(
        private val guard: VolumeStartGuard,
        var readback: Int? = -1
    ) : VolumeNativeOps {
        val events = Collections.synchronizedList(mutableListOf<String>())
        @Volatile var engineVolume: Int = -1
        @Volatile var engineMuted: Boolean = false
        @Volatile var appliedAfterDisposing: Boolean = false

        private fun record(kind: String, volume: Int, muted: Boolean) {
            if (guard.isDisposing()) appliedAfterDisposing = true
            events += "$kind:$volume:$muted"
            engineVolume = volume
            engineMuted = muted
        }

        override fun applyStart(
            generation: Long, volume: Int, muted: Boolean
        ): Boolean {
            if (!guard.isCurrent(generation)) return false
            record("start", volume, muted)
            return true
        }

        override fun readbackStart(generation: Long): Int? =
            if (guard.isCurrent(generation)) readback else null

        override fun applyLive(volume: Int, muted: Boolean): Boolean {
            if (guard.snapshot().mode != VolumeStartGuard.Mode.NONE) {
                return false
            }
            record("live", volume, muted)
            return true
        }

        override fun applyRamp(
            token: Long, volume: Int, muted: Boolean
        ): Boolean {
            if (!guard.isRampCurrent(token)) return false
            record("ramp", volume, muted)
            return true
        }

        override fun readbackLive(): Int? = readback
        override fun onApplied(volume: Int) {}
        override fun logStartReadback(
            generation: Long,
            chosenVolume: Int,
            readbackVolume: Int?,
            mode: VolumeStartGuard.Mode
        ) {}

        fun unmutedApplies(): List<Int> = synchronized(events) {
            events.filter { it.endsWith(":false") }
                .map { it.split(":")[1].toInt() }
        }
    }

    @Test
    fun `raise to cap then rapid switch x50 never applies after dispose`() {
        repeat(50) { cycle ->
            val guard = VolumeStartGuard()
            // Playing at 100, raise to cap (live ramp), then
            // switch almost immediately: dispose mid-ramp.
            guard.begin(1L, 100, false)
            guard.finishStart(1L)
            guard.noteEngine(100)
            guard.submitTarget(MAX_PLAYER_VOLUME, false)
            val ops = FakeOps(guard, readback = -1)
            val audio = ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, LinkedBlockingQueue())
            val runnerDone = AtomicBoolean(false)
            audio.execute {
                runAudioApply(guard, ops) { Thread.sleep(1) }
                runnerDone.set(true)
            }
            // Switch: disposing first, then quiesce drain-join,
            // then retire — the production ordering.
            guard.invalidate()
            val order = Collections.synchronizedList(mutableListOf<String>())
            val freed = runRetireSequence(
                quiesce = {
                    assertTrue(quiesceAudioExecutor(audio, 2_000) {})
                    order += "quiesced"
                },
                teardown = {
                    order += "retire"
                    true
                }
            )
            assertTrue("cycle $cycle", freed)
            assertTrue("cycle $cycle runner joined", runnerDone.get())
            assertEquals(listOf("quiesced", "retire"), order.toList())
            assertFalse("cycle $cycle", ops.appliedAfterDisposing)
            assertTrue(
                "cycle $cycle above cap",
                ops.unmutedApplies().all { it <= MAX_PLAYER_VOLUME }
            )
            assertTrue(
                "cycle $cycle jump",
                ops.unmutedApplies().zipWithNext()
                    .all { (a, b) -> b - a in 1..10 }
            )
        }
    }

    @Test
    fun `switch at cap start x50 immediate single apply no ramp`() {
        repeat(50) { cycle ->
            val guard = VolumeStartGuard()
            guard.begin(1L, MAX_PLAYER_VOLUME, false)
            // Dead readback channel, as on his PC.
            val ops = FakeOps(guard, readback = -1)
            var sleptMs = 0L
            val outcome = runVolumeStart(guard, 1L, ops) { sleptMs += it }
            assertEquals(
                "cycle $cycle",
                VolumeStartOutcome.IMMEDIATE_UNVERIFIED, outcome
            )
            assertEquals("cycle $cycle", listOf(150), ops.unmutedApplies())
            assertTrue("cycle $cycle delay", sleptMs <= 75L)
            guard.invalidate()
            assertFalse(ops.appliedAfterDisposing)
        }
    }

    @Test
    fun `82 percent hold switch x50 never opens louder`() {
        repeat(50) { cycle ->
            val guard = VolumeStartGuard()
            guard.begin(1L, 82, false)
            val ops = FakeOps(guard, readback = -1)
            val outcome = runVolumeStart(guard, 1L, ops) {}
            assertEquals(
                "cycle $cycle",
                VolumeStartOutcome.HOLD_UNVERIFIED, outcome
            )
            assertEquals("cycle $cycle", listOf(82), ops.unmutedApplies())
            assertTrue(
                "cycle $cycle louder",
                ops.unmutedApplies().all { it <= 82 }
            )
            guard.invalidate()
            assertFalse(ops.appliedAfterDisposing)
        }
    }

    @Test
    fun `switch during ramp at 0_3 0_6 and 1_0 seconds aborts cleanly`() {
        for (switchAtMs in listOf(300L, 600L, 1_000L)) {
            val guard = VolumeStartGuard()
            guard.begin(1L, 100, false)
            guard.finishStart(1L)
            guard.noteEngine(100)
            guard.submitTarget(MAX_PLAYER_VOLUME, false)
            // Known lagging readback: each pace waits the full
            // 150 ms bound, so the ramp is still climbing at
            // every switch point.
            val ops = FakeOps(guard, readback = 100)
            val fakeNowMs = AtomicLong(0L)
            runAudioApply(guard, ops) { ms ->
                val now = fakeNowMs.addAndGet(ms)
                if (now >= switchAtMs && !guard.isDisposing()) {
                    guard.invalidate()
                }
            }
            assertFalse("switch at $switchAtMs", ops.appliedAfterDisposing)
            assertTrue(
                "switch at $switchAtMs above cap",
                ops.unmutedApplies().all { it <= MAX_PLAYER_VOLUME }
            )
            assertTrue(
                "switch at $switchAtMs jump",
                ops.unmutedApplies().zipWithNext()
                    .all { (a, b) -> b - a in 1..10 }
            )
        }
    }

    @Test
    fun `quiet window waits after last audio call before stop`() {
        var nowMs = 10_000L
        val gate = PlayerNativeGate(
            clockMs = { nowMs },
            sleeper = { nowMs += it }
        )
        gate.withNative { gate.markAudioNativeCall() }
        // 50 ms later teardown begins: it must wait the rest
        // of the 200 ms quiet window before stop.
        nowMs += 50L
        var stopAtMs = -1L
        val freed = gate.teardown(1_000) {
            val quiet = gate.awaitAudioQuietWindow(
                PlayerTeardown.AUDIO_QUIET_WINDOW_MS, 1_000L
            )
            assertTrue(quiet)
            stopAtMs = nowMs
        }
        assertTrue(freed)
        assertEquals(10_200L, stopAtMs)
    }

    @Test
    fun `quiet window already satisfied does not wait`() {
        var nowMs = 10_000L
        val gate = PlayerNativeGate(
            clockMs = { nowMs },
            sleeper = { nowMs += it }
        )
        gate.withNative { gate.markAudioNativeCall() }
        nowMs += 500L
        assertTrue(
            gate.awaitAudioQuietWindow(
                PlayerTeardown.AUDIO_QUIET_WINDOW_MS, 1_000L
            )
        )
        assertEquals(10_500L, nowMs)
    }

    @Test
    fun `quiesce joins in-flight runner and drops queued tasks`() {
        val audio = ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, LinkedBlockingQueue())
        val order = Collections.synchronizedList(mutableListOf<String>())
        audio.execute {
            Thread.sleep(50)
            order += "runner-exit"
        }
        audio.execute { order += "queued-should-not-run" }
        val terminated = quiesceAudioExecutor(audio, 2_000) {}
        assertTrue(terminated)
        assertEquals(listOf("runner-exit"), order.toList())
        assertTrue(audio.isTerminated)
    }

    @Test
    fun `quiesce past bound interrupts then joins`() {
        val audio = ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, LinkedBlockingQueue())
        val interrupted = AtomicBoolean(false)
        audio.execute {
            try {
                Thread.sleep(30_000)
            } catch (e: InterruptedException) {
                interrupted.set(true)
            }
        }
        val started = System.currentTimeMillis()
        val terminated = quiesceAudioExecutor(audio, 200) {}
        val elapsed = System.currentTimeMillis() - started
        assertTrue(terminated)
        assertTrue(interrupted.get())
        assertTrue("elapsed $elapsed", elapsed < 5_000L)
        audio.awaitTermination(5, TimeUnit.SECONDS)
    }
}
