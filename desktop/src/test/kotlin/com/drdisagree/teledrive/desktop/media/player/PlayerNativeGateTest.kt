package com.drdisagree.teledrive.desktop.media.player

import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.9 crash C1: one native-call gate per player. Release
 * never overlaps a gated call, detach precedes release, calls
 * queued after teardown never reach native, a busy gate leaks
 * instead of freeing, and a new session waits bounded for the
 * prior teardown.
 */
class PlayerNativeGateTest {

    @Test
    fun `native calls never overlap and release runs last`() {
        val gate = PlayerNativeGate()
        val order = Collections.synchronizedList(mutableListOf<String>())
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)
        val pool = Executors.newFixedThreadPool(4)
        val calls = (0 until 30).map { index ->
            pool.submit {
                gate.withNative {
                    val now = inFlight.incrementAndGet()
                    maxInFlight.updateAndGet { maxOf(it, now) }
                    Thread.sleep(2)
                    order += "call$index"
                    inFlight.decrementAndGet()
                }
            }
        }
        calls.forEach { it.get(10, TimeUnit.SECONDS) }
        val freed = gate.teardown(1_000) {
            order += "detach"
            order += "stop"
            order += "release"
        }
        pool.shutdown()
        assertTrue(freed)
        assertEquals(1, maxInFlight.get())
        assertEquals(
            listOf("detach", "stop", "release"),
            order.takeLast(3)
        )
    }

    @Test
    fun `calls after teardown never reach native`() {
        val gate = PlayerNativeGate()
        assertTrue(gate.teardown(1_000) {})
        var ran = false
        assertNull(gate.withNative { ran = true })
        assertFalse(ran)
        assertNull(gate.tryWithNative(10) { ran = true })
        assertFalse(ran)
        // Double teardown is a no-op, not a double free.
        var secondRan = false
        assertFalse(gate.teardown(1_000) { secondRan = true })
        assertFalse(secondRan)
    }

    @Test
    fun `busy gate leaks instead of freeing under a live call`() {
        val gate = PlayerNativeGate()
        val callStarted = CountDownLatch(1)
        val releaseCall = CountDownLatch(1)
        val pool = Executors.newSingleThreadExecutor()
        val call = pool.submit {
            gate.withNative {
                callStarted.countDown()
                releaseCall.await(5, TimeUnit.SECONDS)
            }
        }
        assertTrue(callStarted.await(5, TimeUnit.SECONDS))
        var freed = false
        val tornDown = gate.teardown(150) { freed = true }
        assertFalse(tornDown)
        assertFalse(freed)
        // Released is marked even on the leak path: no new
        // native call may start on this player.
        assertTrue(gate.released)
        releaseCall.countDown()
        call.get(5, TimeUnit.SECONDS)
        pool.shutdown()
        var ran = false
        assertNull(gate.withNative { ran = true })
        assertFalse(ran)
    }

    @Test
    fun `event read skips a busy gate instead of stalling`() {
        val gate = PlayerNativeGate()
        val callStarted = CountDownLatch(1)
        val releaseCall = CountDownLatch(1)
        val pool = Executors.newSingleThreadExecutor()
        val call = pool.submit {
            gate.withNative {
                callStarted.countDown()
                releaseCall.await(5, TimeUnit.SECONDS)
            }
        }
        assertTrue(callStarted.await(5, TimeUnit.SECONDS))
        val startedAt = System.currentTimeMillis()
        assertNull(gate.tryWithNative(100) { 42L })
        assertTrue(System.currentTimeMillis() - startedAt < 2_000)
        releaseCall.countDown()
        call.get(5, TimeUnit.SECONDS)
        pool.shutdown()
        assertEquals(42L, gate.tryWithNative(100) { 42L })
    }

    @Test
    fun `new session waits bounded for prior teardown`() {
        assertTrue(PlayerTeardownTracker.awaitPrior(100))
        val tracked = PlayerTeardownTracker.register()
        val pool = Executors.newSingleThreadExecutor()
        val waiter = pool.submit<Boolean> {
            PlayerTeardownTracker.awaitPrior(5_000)
        }
        Thread.sleep(150)
        assertFalse(waiter.isDone)
        tracked.complete(true)
        assertTrue(waiter.get(5, TimeUnit.SECONDS))
        pool.shutdown()
        // Past the bound it proceeds instead of hanging.
        val stuck = PlayerTeardownTracker.register()
        val startedAt = System.currentTimeMillis()
        assertFalse(PlayerTeardownTracker.awaitPrior(200))
        assertTrue(System.currentTimeMillis() - startedAt < 2_000)
        stuck.complete(false)
    }
}
