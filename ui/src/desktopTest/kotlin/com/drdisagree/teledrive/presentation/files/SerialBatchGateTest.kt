package com.drdisagree.teledrive.presentation.files

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guardian F3: concurrent imports queue behind the pending sheet
 * instead of overwriting it; no batch is lost silently.
 */
class SerialBatchGateTest {

    @Test
    fun `second batch queues with a message until first releases`() =
        runBlocking {
            val gate = SerialBatchGate()
            val first = gate.acquire()
            assertTrue(gate.isBusy)

            val entered = mutableListOf<String>()
            var queuedNamed = false
            val second = async {
                val permit = gate.acquire { queuedNamed = true }
                entered += "second"
                permit
            }
            delay(50)
            // Still parked behind the first batch's sheet: not
            // entered, and the queue was named, never silent.
            assertTrue(entered.isEmpty())
            assertTrue(queuedNamed)

            gate.release(first)
            val secondPermit = second.await()
            assertEquals(listOf("second"), entered)
            gate.release(secondPermit)
            assertFalse(gate.isBusy)
        }

    @Test
    fun `batches run in arrival order`() = runBlocking {
        val gate = SerialBatchGate()
        val first = gate.acquire()
        val order = mutableListOf<Int>()
        val jobs = (1..3).map { n ->
            async {
                val permit = gate.acquire()
                order += n
                delay(10)
                gate.release(permit)
            }
        }
        delay(50)
        gate.release(first)
        jobs.forEach { it.await() }
        assertEquals(listOf(1, 2, 3), order)
    }

    @Test
    fun `stale and double release never unlock the next batch`() =
        runBlocking {
            val gate = SerialBatchGate()
            val first = gate.acquire()
            gate.release(first)
            gate.release(first)
            gate.release(null)
            assertFalse(gate.isBusy)

            val second = gate.acquire()
            // The first batch's late release must not free the
            // second batch's permit.
            gate.release(first)
            assertTrue(gate.isBusy)
            var thirdEntered = false
            val third = async {
                val permit = gate.acquire()
                thirdEntered = true
                permit
            }
            delay(50)
            assertFalse(thirdEntered)
            gate.release(second)
            gate.release(third.await())
            assertTrue(thirdEntered)
            assertFalse(gate.isBusy)
        }
}
