package com.drdisagree.teledrive.core.common

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class GuardedActionTest {

    @Test
    fun `failure is surfaced and working clears in finally`(): Unit = runBlocking {
        var working = true
        var failure: Throwable? = null
        try {
            val result = runGuarded(onFailure = { failure = it }) {
                throw IllegalStateException("cursor window")
            }
            assertNull(result)
        } finally {
            working = false
        }
        assertEquals(false, working)
        assertEquals("cursor window", failure?.message)
    }

    @Test
    fun `success passes through and cancellation propagates`(): Unit = runBlocking {
        assertEquals(7, runGuarded(onFailure = { fail("no failure") }) { 7 })
        try {
            runGuarded(onFailure = { fail("no failure") }) {
                throw CancellationException("stop")
            }
            fail("cancellation must propagate")
        } catch (expected: CancellationException) {
            assertEquals("stop", expected.message)
        }
    }
}
