package com.drdisagree.teledrive.desktop.ui.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Slideshow decisions (spec Part 5): order, loop, shuffle, interval bounds, pause-on-interaction. */
class SlideshowStateTest {

    @Test
    fun sequentialAdvanceAndLoopWrap() {
        val show = SlideshowState()
        assertEquals(1, show.nextIndex(0, 3))
        assertEquals(2, show.nextIndex(1, 3))
        assertEquals(0, show.nextIndex(2, 3))
    }

    @Test
    fun withoutLoopTheShowEndsAtTheLastImage() {
        val show = SlideshowState().apply { loop = false }
        assertEquals(2, show.nextIndex(1, 3))
        assertNull(show.nextIndex(2, 3))
    }

    @Test
    fun emptyAndSingleScopesAreSafe() {
        val show = SlideshowState()
        assertNull(show.nextIndex(0, 0))
        assertEquals(0, show.nextIndex(0, 1))
        show.loop = false
        assertNull(show.nextIndex(0, 1))
    }

    @Test
    fun shuffleNeverRepeatsTheCurrentImage() {
        // A rigged random that always answers the current index must still move on.
        val show = SlideshowState(randomIndex = { 2 }).apply { shuffle = true }
        val next = show.nextIndex(2, 5)
        assertEquals(3, next)
        val other = SlideshowState(randomIndex = { 4 }).apply { shuffle = true }
        assertEquals(4, other.nextIndex(1, 5))
    }

    @Test
    fun anyInteractionPausesTheShow() {
        val show = SlideshowState()
        show.play()
        assertTrue(show.playing)
        show.onUserInteraction()
        assertFalse(show.playing)
        show.toggle()
        assertTrue(show.playing)
        show.toggle()
        assertFalse(show.playing)
    }

    @Test
    fun intervalIsClampedToSaneBounds() {
        val show = SlideshowState()
        assertEquals(SlideshowState.DEFAULT_INTERVAL_MS, show.intervalMs)
        show.setIntervalMs(50)
        assertEquals(SlideshowState.MIN_INTERVAL_MS, show.intervalMs)
        show.setIntervalMs(10 * 60_000)
        assertEquals(SlideshowState.MAX_INTERVAL_MS, show.intervalMs)
        show.setIntervalMs(5_000)
        assertEquals(5_000L, show.intervalMs)
    }
}
