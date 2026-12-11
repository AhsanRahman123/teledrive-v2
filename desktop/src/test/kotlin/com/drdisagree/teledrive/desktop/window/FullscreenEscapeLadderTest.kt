package com.drdisagree.teledrive.desktop.window

import com.drdisagree.teledrive.desktop.ui.FullscreenController
import com.drdisagree.teledrive.desktop.ui.escapeDecision
import com.drdisagree.teledrive.desktop.ui.EscapeOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Esc must always be able to leave fullscreen (2.1.0 trap: F11/Esc
 * died with the Compose focus chain). The ladder: the player's own
 * layers first (card, then sheet), then fullscreen exit, otherwise
 * the key passes through untouched for dialogs and back handling.
 */
class FullscreenEscapeLadderTest {

    @Test
    fun `player layer consumes escape before fullscreen exit`() {
        assertEquals(
            EscapeOutcome.CONSUMED_BY_PLAYER,
            escapeDecision(playerConsumed = true, isFullscreen = true)
        )
    }

    @Test
    fun `escape exits fullscreen when the player has no layer open`() {
        assertEquals(
            EscapeOutcome.EXIT_FULLSCREEN,
            escapeDecision(playerConsumed = false, isFullscreen = true)
        )
    }

    @Test
    fun `escape passes through when windowed and no layer open`() {
        assertEquals(
            EscapeOutcome.PASS_THROUGH,
            escapeDecision(playerConsumed = false, isFullscreen = false)
        )
    }

    @Test
    fun `controller handleEscape exits only in fullscreen`() {
        var fullscreen = true
        var toggles = 0
        val controller = FullscreenController(
            isFullscreen = { fullscreen },
            toggle = { toggles++; fullscreen = !fullscreen }
        )
        assertTrue(controller.handleEscape())
        assertEquals(1, toggles)
        assertFalse(fullscreen)
        // Windowed now: Esc is not ours to swallow.
        assertFalse(controller.handleEscape())
        assertEquals(1, toggles)
    }

    @Test
    fun `registered player handler wins and unregisters cleanly`() {
        var fullscreen = true
        var toggles = 0
        val controller = FullscreenController(
            isFullscreen = { fullscreen },
            toggle = { toggles++; fullscreen = !fullscreen }
        )
        val unregister = controller.registerEscapeHandler { true }
        assertTrue(controller.handleEscape())
        assertEquals(0, toggles)
        assertTrue(fullscreen)
        unregister()
        assertTrue(controller.handleEscape())
        assertEquals(1, toggles)
    }
}
