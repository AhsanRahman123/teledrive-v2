package com.drdisagree.teledrive.desktop.media.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1 1.6.26 bounded start proof, restored 2026-12-19 (slice 1). */
class BoundedMediaStartTest {
    @Test fun `playing and paused prove start`() {
        assertEquals(MediaStartOutcome.STARTED, MediaStartLatch().apply { onPlaying() }.awaitOutcome(1_000))
        assertEquals(MediaStartOutcome.STARTED, MediaStartLatch().apply { onPaused() }.awaitOutcome(1_000))
    }
    @Test fun `finished before playing is its own outcome, not dropped`() {
        assertEquals(MediaStartOutcome.FINISHED, MediaStartLatch().apply { onFinished() }.awaitOutcome(1_000))
    }
    @Test fun `error before playing fails fast`() {
        val t0 = System.currentTimeMillis()
        assertEquals(MediaStartOutcome.FAILED, MediaStartLatch().apply { onError() }.awaitOutcome(10_000))
        assertTrue(System.currentTimeMillis() - t0 < 1_000)
    }
    @Test fun `stopped is not terminal and silence times out bounded`() {
        val latch = MediaStartLatch(); latch.onStopped()
        val t0 = System.currentTimeMillis()
        assertEquals(MediaStartOutcome.FAILED, latch.awaitOutcome(300))
        val elapsed = System.currentTimeMillis() - t0
        assertTrue("bounded, was ${elapsed}ms", elapsed in 250..2_000)
        assertEquals(10_000L, MEDIA_START_TIMEOUT_MS)
    }
    @Test fun `first terminal report wins`() {
        val latch = MediaStartLatch(); latch.onError(); latch.onPlaying()
        assertFalse(latch.await(1_000))
    }
}
