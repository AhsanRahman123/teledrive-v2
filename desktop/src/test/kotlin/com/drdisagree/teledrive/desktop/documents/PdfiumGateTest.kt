package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfiumGate
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfiumTaskKind
import com.drdisagree.teledrive.desktop.documents.pdfium.pdfiumBitmapAllowed
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.9 crash C4: one global PDFium gate. Two documents' native
 * work never overlaps, close/open jump a render flood, the queue
 * is bounded by cancelling scrolled-away work, and bitmap sizes
 * are capped with Long math before any native allocation.
 */
class PdfiumGateTest {

    @Test
    fun `native work from two documents never overlaps`() {
        val gate = PdfiumGate()
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)
        val docA = Any()
        val docB = Any()
        val futures = (0 until 40).map { index ->
            gate.submit(
                if (index % 2 == 0) docA else docB,
                if (index % 3 == 0) 1 else 0,
                PdfiumTaskKind.RENDER
            ) {
                val now = inFlight.incrementAndGet()
                maxInFlight.updateAndGet { maxOf(it, now) }
                Thread.sleep(2)
                inFlight.decrementAndGet()
                index
            }
        }
        futures.forEach { it.get(10, TimeUnit.SECONDS) }
        assertEquals(1, maxInFlight.get())
    }

    @Test
    fun `close and open jump queued renders, user work jumps renders`() {
        val gate = PdfiumGate()
        val order = Collections.synchronizedList(mutableListOf<String>())
        val holderStarted = CountDownLatch(1)
        val releaseHolder = CountDownLatch(1)
        val holder = gate.submit(Any(), 0, PdfiumTaskKind.RENDER) {
            holderStarted.countDown()
            releaseHolder.await(5, TimeUnit.SECONDS)
            order += "holder"
        }
        assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
        val queued = listOf(
            gate.submit(Any(), 0, PdfiumTaskKind.RENDER) { order += "render" },
            gate.submit(Any(), 1, PdfiumTaskKind.BACKGROUND_WORK) {
                order += "background"
            },
            gate.submit(Any(), 0, PdfiumTaskKind.USER_WORK) { order += "text" },
            gate.submit(null, 0, PdfiumTaskKind.OPEN) { order += "open" },
            gate.submit(Any(), -1, PdfiumTaskKind.CLOSE) { order += "close" }
        )
        releaseHolder.countDown()
        holder.get(5, TimeUnit.SECONDS)
        queued.forEach { it.get(5, TimeUnit.SECONDS) }
        assertEquals(
            listOf("holder", "close", "open", "text", "render", "background"),
            order.toList()
        )
    }

    @Test
    fun `queue bound cancels oldest background then renders, never close`() {
        val gate = PdfiumGate(maxQueued = 4)
        val holderStarted = CountDownLatch(1)
        val releaseHolder = CountDownLatch(1)
        val holder = gate.submit(Any(), 0, PdfiumTaskKind.RENDER) {
            holderStarted.countDown()
            releaseHolder.await(5, TimeUnit.SECONDS)
        }
        assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
        val background = (0 until 2).map {
            gate.submit(Any(), 1, PdfiumTaskKind.BACKGROUND_WORK) { it }
        }
        val renders = (0 until 2).map {
            gate.submit(Any(), 0, PdfiumTaskKind.RENDER) { it }
        }
        assertEquals(4, gate.queuedCount())
        // One more render: the oldest background task is evicted.
        val extraRender = gate.submit(Any(), 0, PdfiumTaskKind.RENDER) { 99 }
        assertTrue(background[0].isCancelled)
        assertFalse(background[1].isCancelled)
        // Close is never dropped, even at the bound.
        val close = gate.submit(Any(), -1, PdfiumTaskKind.CLOSE) { 7 }
        assertFalse(close.isCancelled)
        assertTrue(background[1].isCancelled)
        // A new background task that cannot fit is itself cancelled
        // once only renders/close remain queued... renders are
        // evicted first, so it fits by evicting the oldest render.
        val extraBackground =
            gate.submit(Any(), 1, PdfiumTaskKind.BACKGROUND_WORK) { 5 }
        assertTrue(renders[0].isCancelled)
        assertFalse(extraBackground.isCancelled)
        releaseHolder.countDown()
        holder.get(5, TimeUnit.SECONDS)
        assertEquals(99, extraRender.get(5, TimeUnit.SECONDS))
        assertEquals(7, close.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun `cancelQueued drops only the closing document's queued work`() {
        val gate = PdfiumGate()
        val holderStarted = CountDownLatch(1)
        val releaseHolder = CountDownLatch(1)
        val docA = Any()
        val docB = Any()
        val holder = gate.submit(docA, 0, PdfiumTaskKind.RENDER) {
            holderStarted.countDown()
            releaseHolder.await(5, TimeUnit.SECONDS)
        }
        assertTrue(holderStarted.await(5, TimeUnit.SECONDS))
        val queuedA = gate.submit(docA, 0, PdfiumTaskKind.RENDER) { 1 }
        val queuedB = gate.submit(docB, 0, PdfiumTaskKind.RENDER) { 2 }
        gate.cancelQueued(docA)
        assertTrue(queuedA.isCancelled)
        assertFalse(queuedB.isCancelled)
        releaseHolder.countDown()
        holder.get(5, TimeUnit.SECONDS)
        assertEquals(2, queuedB.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun `bitmap cap uses Long math and rejects overflow sizes`() {
        assertTrue(pdfiumBitmapAllowed(1024, 1024))
        assertTrue(pdfiumBitmapAllowed(4096, 4096))
        assertFalse(pdfiumBitmapAllowed(4097, 4096))
        assertFalse(pdfiumBitmapAllowed(0, 100))
        assertFalse(pdfiumBitmapAllowed(100, -1))
        // Int multiplication would overflow negative here.
        assertFalse(pdfiumBitmapAllowed(100_000, 100_000))
        assertFalse(pdfiumBitmapAllowed(Int.MAX_VALUE, Int.MAX_VALUE))
        assertFalse(pdfiumBitmapAllowed(16_385, 16))
    }
}
