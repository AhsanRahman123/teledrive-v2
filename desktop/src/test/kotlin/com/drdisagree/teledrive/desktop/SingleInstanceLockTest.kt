package com.drdisagree.teledrive.desktop

import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SingleInstanceLockTest {

    @Test
    fun `second launch cannot acquire and its focus request reaches the owner`() {
        val dir = Files.createTempDirectory("single-instance").toFile()
        try {
            val owner = SingleInstanceLock(dir)
            assertTrue(owner.acquire())

            val second = SingleInstanceLock(dir)
            assertFalse(second.acquire())

            val focused = CountDownLatch(1)
            val stop = owner.watchFocusRequests { focused.countDown() }
            try {
                second.requestFocusOfRunningInstance()
                assertTrue(
                    "owner should be asked to surface its window",
                    focused.await(5, TimeUnit.SECONDS)
                )
            } finally {
                stop()
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `focus requests from before the watcher starts are not replayed`() {
        val dir = Files.createTempDirectory("single-instance-stale").toFile()
        try {
            File(dir, "app.focus-request").writeText("12345")
            val owner = SingleInstanceLock(dir)
            assertTrue(owner.acquire())
            val focused = CountDownLatch(1)
            val stop = owner.watchFocusRequests { focused.countDown() }
            try {
                assertFalse(focused.await(1200, TimeUnit.MILLISECONDS))
            } finally {
                stop()
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
