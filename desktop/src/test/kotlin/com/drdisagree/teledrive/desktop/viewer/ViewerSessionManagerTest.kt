package com.drdisagree.teledrive.desktop.viewer

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The seam-level half of the spec §0.7 switching gate: acquire/release ordering, one
 * session alive at a time, release completing before the next acquire returns, and
 * pending work dying with its session. The on-PC half lives in the goal workspace
 * (phase2-switching-sequence-checklist.md) — there is no UI test harness in this repo.
 */
class ViewerSessionManagerTest {

    private fun managerScope() = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Test
    fun `acquire installs the session as the active one`() = runBlocking {
        val scope = managerScope()
        try {
            val manager = ViewerSessionManager(scope)
            val session = manager.acquire(ViewerKind.VIDEO, "file-1")
            assertSame(session, manager.active.value)
            assertTrue(session.isCurrent())
            assertFalse(session.isReleased)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `release of the previous session completes before the next acquire returns`() = runBlocking {
        val scope = managerScope()
        try {
            val manager = ViewerSessionManager(scope)
            val events = CopyOnWriteArrayList<String>()
            val first = manager.acquire(ViewerKind.VIDEO, "file-1")
            first.onRelease { events.add("release-1") }
            first.onRelease { events.add("release-2") }

            val second = manager.acquire(ViewerKind.AUDIO, "file-2")
            events.add("acquired-second")

            // Release steps run in reverse registration order, all before acquire returned.
            assertEquals(listOf("release-2", "release-1", "acquired-second"), events)
            assertTrue(first.isReleased)
            assertSame(second, manager.active.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `at most one session is alive across a switch sequence`() = runBlocking {
        val scope = managerScope()
        try {
            val manager = ViewerSessionManager(scope)
            val sessions = listOf(
                manager.acquire(ViewerKind.VIDEO, "v"),
                manager.acquire(ViewerKind.AUDIO, "a"),
                manager.acquire(ViewerKind.IMAGE, "i"),
                manager.acquire(ViewerKind.DOCUMENT, "d"),
                manager.acquire(ViewerKind.TEXT, "t"),
                manager.acquire(ViewerKind.ARCHIVE, "z")
            )
            val alive = sessions.filter { !it.isReleased }
            assertEquals(1, alive.size)
            assertSame(sessions.last(), alive.single())
            assertSame(sessions.last(), manager.active.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `pending work in the session scope is cancelled on switch`() = runBlocking {
        val scope = managerScope()
        try {
            val manager = ViewerSessionManager(scope)
            val first = manager.acquire(ViewerKind.VIDEO, "file-1")
            val cancelled = AtomicBoolean(false)
            val job: Job = first.scope.launch {
                try {
                    delay(60_000)
                } finally {
                    cancelled.set(true)
                }
            }
            manager.acquire(ViewerKind.IMAGE, "file-2")
            assertTrue(job.isCancelled)
            val deadline = System.nanoTime() + 5_000_000_000L
            while (!cancelled.get() && System.nanoTime() < deadline) delay(10)
            assertTrue(cancelled.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `re-acquiring the same kind and key returns the live session untouched`() = runBlocking {
        val scope = managerScope()
        try {
            val manager = ViewerSessionManager(scope)
            val first = manager.acquire(ViewerKind.VIDEO, "file-1")
            val again = manager.acquire(ViewerKind.VIDEO, "file-1")
            assertSame(first, again)
            assertFalse(first.isReleased)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `releaseCurrent waits for the release and clears active`() = runBlocking {
        val scope = managerScope()
        try {
            val manager = ViewerSessionManager(scope)
            val released = AtomicBoolean(false)
            val session = manager.acquire(ViewerKind.VIDEO, "file-1")
            session.onRelease { released.set(true) }
            manager.releaseCurrent()
            assertTrue(released.get())
            assertTrue(session.isReleased)
            assertNull(manager.active.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `releaseCurrent with no session is a no-op`() = runBlocking {
        val scope = managerScope()
        try {
            val manager = ViewerSessionManager(scope)
            manager.releaseCurrent()
            assertNull(manager.active.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `close releases the session asynchronously and clears active`() = runBlocking {
        val scope = managerScope()
        try {
            val manager = ViewerSessionManager(scope)
            val session = manager.acquire(ViewerKind.VIDEO, "file-1")
            session.close()
            val deadline = System.nanoTime() + 5_000_000_000L
            while (!session.isReleased && System.nanoTime() < deadline) delay(10)
            session.awaitReleased()
            assertNull(manager.active.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a failing release step does not block the handover`() = runBlocking {
        val scope = managerScope()
        try {
            val manager = ViewerSessionManager(scope)
            val first = manager.acquire(ViewerKind.VIDEO, "file-1")
            first.onRelease { throw IllegalStateException("boom") }
            val second = manager.acquire(ViewerKind.TEXT, "file-2")
            assertTrue(first.isReleased)
            assertSame(second, manager.active.value)
        } finally {
            scope.cancel()
        }
    }
}
