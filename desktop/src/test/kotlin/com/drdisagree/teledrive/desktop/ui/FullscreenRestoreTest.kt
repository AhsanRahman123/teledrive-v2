package com.drdisagree.teledrive.desktop.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Image fullscreen exit (F11 / Esc / button) was untested in the
 * 2026-12-11 field test. The window itself is the host's; the
 * exact-restore bookkeeping is pinned here: exit must hand back
 * the precise placement/size/position from before entering —
 * a maximised window stays maximised, a floating window returns
 * to its own rectangle — however many times enter is asked.
 */
class FullscreenRestoreTest {

    private data class WindowState(
        val placement: String,
        val width: Int,
        val height: Int,
        val x: Int,
        val y: Int
    )

    private val floating = WindowState("Floating", 1200, 800, 40, 30)
    private val maximised = WindowState("Maximized", 1920, 1040, 0, 0)
    private val fullscreen = WindowState("Fullscreen", 1920, 1080, 0, 0)

    @Test
    fun `exit restores the exact floating state`() {
        val restore = FullscreenRestore<WindowState>()
        assertFalse(restore.isFullscreen)
        assertTrue(restore.enter(floating))
        assertTrue(restore.isFullscreen)
        assertEquals(floating, restore.exit())
        assertFalse(restore.isFullscreen)
    }

    @Test
    fun `exit restores a maximised window as maximised`() {
        val restore = FullscreenRestore<WindowState>()
        restore.enter(maximised)
        assertEquals(maximised, restore.exit())
    }

    @Test
    fun `entering twice never overwrites the saved state with fullscreen`() {
        val restore = FullscreenRestore<WindowState>()
        assertTrue(restore.enter(floating))
        // F11 and the button both asking, or a key repeat: the
        // second enter must not save the fullscreen rectangle as
        // the thing to "restore" to.
        assertFalse(restore.enter(fullscreen))
        assertEquals(floating, restore.exit())
    }

    @Test
    fun `exit while not fullscreen is a no-op`() {
        val restore = FullscreenRestore<WindowState>()
        assertNull(restore.exit())
        restore.enter(floating)
        restore.exit()
        assertNull(restore.exit())
    }

    @Test
    fun `toggle enters and exits with exact restore each round`() {
        val restore = FullscreenRestore<WindowState>()
        assertEquals(fullscreen, restore.toggle(floating, fullscreen))
        assertEquals(floating, restore.toggle(fullscreen, fullscreen))
        // The user moved the window between rounds: the next
        // enter remembers the new rectangle, not the old one.
        val moved = WindowState("Floating", 1000, 700, 200, 120)
        assertEquals(fullscreen, restore.toggle(moved, fullscreen))
        assertEquals(moved, restore.toggle(fullscreen, fullscreen))
    }
}
