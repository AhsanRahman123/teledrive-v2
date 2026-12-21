package com.drdisagree.teledrive.core.transfer

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiskSpaceGuardTest {

    @Test
    fun `room check honours margin and unknown free space`() {
        assertTrue(DiskSpaceGuard.hasRoom(freeBytes = 1_000, neededBytes = 500, marginBytes = 100))
        assertFalse(DiskSpaceGuard.hasRoom(freeBytes = 550, neededBytes = 500, marginBytes = 100))
        // Guardian F5: 0 free on an existing directory is a full
        // disk, not "unknown" — it must wait like any low reading.
        assertFalse(DiskSpaceGuard.hasRoom(freeBytes = 0, neededBytes = 500, marginBytes = 100))
        assertFalse(
            DiskSpaceGuard.hasRoom(
                freeBytes = 0, neededBytes = 500, marginBytes = 100,
                directoryExists = true
            )
        )
        // Unknown only when the probe cannot run (no directory) or
        // reports negative.
        assertTrue(
            DiskSpaceGuard.hasRoom(
                freeBytes = 0, neededBytes = 500, marginBytes = 100,
                directoryExists = false
            )
        )
        assertTrue(DiskSpaceGuard.hasRoom(freeBytes = -1, neededBytes = 500, marginBytes = 100))
    }

    @Test
    fun `bounded wait succeeds when space frees and expires truthfully`(): Unit =
        runBlocking {
            var free = 100L
            var waitingNamed = false
            val freed = DiskSpaceGuard.awaitRoom(
                directory = File(System.getProperty("java.io.tmpdir")),
                neededBytes = 500,
                marginBytes = 100,
                waitMs = 1_000,
                pollMs = 10,
                freeBytes = { free.also { free += 200 } },
                onWaiting = { waitingNamed = true }
            )
            assertTrue(freed)
            assertTrue(waitingNamed)

            var polls = 0
            val expired = DiskSpaceGuard.awaitRoom(
                directory = File(System.getProperty("java.io.tmpdir")),
                neededBytes = 500,
                marginBytes = 100,
                waitMs = 30,
                pollMs = 10,
                freeBytes = { 100L },
                checkControl = { polls++ }
            )
            assertFalse(expired)
            assertTrue(polls >= 3)

            // F5 through awaitRoom: an existing directory reporting
            // 0 free waits and expires; it never waves through.
            var zeroWaitingNamed = false
            val zeroExpired = DiskSpaceGuard.awaitRoom(
                directory = File(System.getProperty("java.io.tmpdir")),
                neededBytes = 500,
                marginBytes = 100,
                waitMs = 30,
                pollMs = 10,
                freeBytes = { 0L },
                onWaiting = { zeroWaitingNamed = true }
            )
            assertFalse(zeroExpired)
            assertTrue(zeroWaitingNamed)

            // A directory that does not exist cannot be probed:
            // 0 there stays "unknown" and never blocks.
            val unknownDir = DiskSpaceGuard.awaitRoom(
                directory = File(System.getProperty("java.io.tmpdir"), "teledrive-no-such-dir-219"),
                neededBytes = 500,
                marginBytes = 100,
                waitMs = 30,
                pollMs = 10,
                freeBytes = { 0L }
            )
            assertTrue(unknownDir)
            assertEquals(120, DiskSpaceGuard.RETRY_AFTER_SECONDS)
        }
}
