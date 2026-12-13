package com.drdisagree.teledrive.desktop.window

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** F11 latch + belongs check (2.1.5 audit §4.3). */
class F11LatchTest {

    @Test
    fun `press press without release toggles once and reports the swallow`() {
        var swallowed = 0
        val latch = F11Latch(onSwallowed = { swallowed++ })
        assertTrue(latch.press())
        assertFalse(latch.press())
        assertFalse(latch.press())
        assertTrue(swallowed == 2)
    }

    @Test
    fun `press release press toggles twice`() {
        val latch = F11Latch()
        assertTrue(latch.press())
        latch.release()
        assertTrue(latch.press())
    }

    @Test
    fun `focus sync with key down arms and never clears on a key-up reading`() {
        val latch = F11Latch()
        latch.focusSync(physicallyDown = true)
        assertFalse(latch.press())
        // A key-up reading while focus moves is not trustworthy
        // (GetAsyncKeyState returns 0 without foreground focus).
        latch.focusSync(physicallyDown = false)
        assertFalse(latch.press())
    }

    @Test
    fun `poller clears only after two key-up polls with the window active`() {
        val latch = F11Latch()
        assertTrue(latch.press())
        assertFalse(latch.poll(physicallyDown = false, windowActive = false))
        assertFalse(latch.poll(physicallyDown = false, windowActive = true))
        assertFalse(latch.press())
        assertTrue(latch.poll(physicallyDown = false, windowActive = true))
        assertTrue(latch.press())
    }

    @Test
    fun `null source is accepted in fullscreen, rejected windowed and inactive`() {
        assertTrue(
            keyBelongsToWindow(null, windowFocused = false,
                windowActive = false, fullscreen = true)
        )
        assertFalse(
            keyBelongsToWindow(null, windowFocused = false,
                windowActive = false, fullscreen = false)
        )
        assertTrue(
            keyBelongsToWindow(null, windowFocused = true,
                windowActive = false, fullscreen = false)
        )
        assertFalse(
            keyBelongsToWindow(false, windowFocused = true,
                windowActive = true, fullscreen = true)
        )
        assertTrue(
            keyBelongsToWindow(true, windowFocused = false,
                windowActive = false, fullscreen = false)
        )
    }
}
