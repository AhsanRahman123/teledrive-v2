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
        assertTrue(DiskSpaceGuard.hasRoom(freeBytes = 0, neededBytes = 500, marginBytes = 100))
        assertTrue(DiskSpaceGuard.hasRoom(freeBytes = -1, neededBytes = 500, marginBytes = 100))
    }

    @Test
    fun `bounded wait succeeds when space frees and expires truthfully`(): Unit =
        runBlocking {
            var free = 100L
            var waitingNamed = false
            val freed = DiskSpaceGuard.awaitRoom(
                directory = File("/tmp"),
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
                directory = File("/tmp"),
                neededBytes = 500,
                marginBytes = 100,
                waitMs = 30,
                pollMs = 10,
                freeBytes = { 100L },
                checkControl = { polls++ }
            )
            assertFalse(expired)
            assertTrue(polls >= 3)
            assertEquals(120, DiskSpaceGuard.RETRY_AFTER_SECONDS)
        }
}
