package com.drdisagree.teledrive.desktop.window

import com.drdisagree.teledrive.desktop.ui.FullscreenController
import com.drdisagree.teledrive.desktop.ui.FullscreenExecutor
import com.drdisagree.teledrive.desktop.ui.FullscreenSource
import com.drdisagree.teledrive.desktop.ui.FullscreenStateHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Esc must always be able to leave fullscreen (2.1.0 trap: F11/Esc
 * died with the Compose focus chain). The ladder, owned by the
 * one state holder: viewer layers first, then fullscreen exit,
 * otherwise the key passes through untouched for dialogs and
 * back handling. Full sequence coverage lives in
 * FullscreenStateTest.
 */
class FullscreenEscapeLadderTest {

    private class FakeExecutor : FullscreenExecutor {
        override var isFullscreen: Boolean = false
            private set

        override fun enter() {
            isFullscreen = true
        }

        override fun exit() {
            isFullscreen = false
        }
    }

    private fun controller(): FullscreenController {
        val holder = FullscreenStateHolder()
        holder.attach("window", FakeExecutor())
        return FullscreenController(holder)
    }

    @Test
    fun `handleEscape exits only in fullscreen`() {
        val controller = controller()
        controller.toggle(FullscreenSource.BUTTON)
        assertTrue(controller.isFullscreen())
        assertTrue(controller.handleEscape())
        assertFalse(controller.isFullscreen())
        // Windowed now: Esc is not ours to swallow.
        assertFalse(controller.handleEscape())
    }

    @Test
    fun `registered viewer layer wins and unregisters cleanly`() {
        val controller = controller()
        controller.toggle(FullscreenSource.BUTTON)
        var layerCalls = 0
        val unregister = controller.registerEscapeHandler {
            layerCalls++
            layerCalls == 1
        }
        assertTrue(controller.handleEscape())
        assertTrue(controller.isFullscreen())
        unregister()
        assertTrue(controller.handleEscape())
        assertFalse(controller.isFullscreen())
        assertEquals(1, layerCalls)
    }
}
