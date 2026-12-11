package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.desktop.ui.ViewerControlsState.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Field-test problem 12 (2026-12-11): image/GIF controls hid and
 * revived against each other — auto-hide off still hid, a click
 * brought them back and a mouse move hid them again, H did not
 * hold. These tests pin the one coherent discipline both the
 * image viewer and the audio face now share.
 */
class ViewerControlsStateTest {

    private fun shown(autoHide: Boolean = true, at: Long = 0L) =
        ViewerControlsState(autoHide = autoHide, lastInteractionMs = at)

    @Test
    fun `auto-hide off means controls stay, however long the pointer is still`() {
        var state = shown(autoHide = false)
        assertNull(state.nextHideDeadlineMs(nowMs = 0L))
        state = state.onIdleCheck(nowMs = 60_000L)
        assertEquals(Mode.SHOWN, state.mode)
        assertTrue(state.visible)
    }

    @Test
    fun `auto-hide on hides after the stillness delay and only then`() {
        var state = shown(at = 1_000L)
        assertEquals(4_000L, state.nextHideDeadlineMs(nowMs = 1_000L))
        state = state.onIdleCheck(nowMs = 3_999L)
        assertEquals(Mode.SHOWN, state.mode)
        state = state.onIdleCheck(nowMs = 4_000L)
        assertEquals(Mode.AUTO_HIDDEN, state.mode)
        assertFalse(state.visible)
        // An auto-hide is not a preference: it must not be persisted
        // as "user hid the controls".
        assertTrue(state.showControlsPreference)
    }

    @Test
    fun `mouse move revives an auto-hide and restarts the clock`() {
        var state = shown(at = 0L).onIdleCheck(nowMs = 3_000L)
        assertEquals(Mode.AUTO_HIDDEN, state.mode)
        state = state.onPointerMove(nowMs = 5_000L)
        assertEquals(Mode.SHOWN, state.mode)
        assertEquals(8_000L, state.nextHideDeadlineMs(nowMs = 5_000L))
    }

    @Test
    fun `H hides and stays hidden through mouse moves until H again`() {
        var state = shown(at = 0L).onToggleManual(nowMs = 100L)
        assertEquals(Mode.MANUALLY_HIDDEN, state.mode)
        assertFalse(state.showControlsPreference)
        // The field-test failure: moving the mouse revived them.
        state = state.onPointerMove(nowMs = 200L)
        state = state.onPointerMove(nowMs = 10_000L)
        state = state.onIdleCheck(nowMs = 20_000L)
        assertEquals(Mode.MANUALLY_HIDDEN, state.mode)
        assertNull(state.nextHideDeadlineMs(nowMs = 20_000L))
        state = state.onToggleManual(nowMs = 21_000L)
        assertEquals(Mode.SHOWN, state.mode)
    }

    @Test
    fun `manual hide holds with auto-hide off too, click shows again`() {
        var state = shown(autoHide = false).onToggleManual(nowMs = 0L)
        state = state.onPointerMove(nowMs = 1_000L)
        assertEquals(Mode.MANUALLY_HIDDEN, state.mode)
        state = state.onToggleManual(nowMs = 2_000L)
        assertEquals(Mode.SHOWN, state.mode)
        // And with auto-hide off they now stay up.
        state = state.onIdleCheck(nowMs = 90_000L)
        assertEquals(Mode.SHOWN, state.mode)
    }

    @Test
    fun `click from auto-hidden shows and the timer measures from the click`() {
        var state = shown(at = 0L).onIdleCheck(nowMs = 3_000L)
        state = state.onToggleManual(nowMs = 10_000L)
        assertEquals(Mode.SHOWN, state.mode)
        // A stale timer firing right after must not re-hide them:
        // this was "click brings back, mouse move re-hides".
        state = state.onIdleCheck(nowMs = 10_100L)
        assertEquals(Mode.SHOWN, state.mode)
        state = state.onPointerMove(nowMs = 10_200L)
        state = state.onIdleCheck(nowMs = 13_199L)
        assertEquals(Mode.SHOWN, state.mode)
        state = state.onIdleCheck(nowMs = 13_200L)
        assertEquals(Mode.AUTO_HIDDEN, state.mode)
    }

    @Test
    fun `turning auto-hide off while auto-hidden brings controls back`() {
        var state = shown(at = 0L).onIdleCheck(nowMs = 3_000L)
        state = state.onSetAutoHide(enabled = false, nowMs = 4_000L)
        assertEquals(Mode.SHOWN, state.mode)
        assertFalse(state.autoHide)
        state = state.onIdleCheck(nowMs = 90_000L)
        assertEquals(Mode.SHOWN, state.mode)
    }

    @Test
    fun `toggling auto-hide never overrides a manual hide`() {
        var state = shown(at = 0L).onToggleManual(nowMs = 0L)
        state = state.onSetAutoHide(enabled = false, nowMs = 1_000L)
        assertEquals(Mode.MANUALLY_HIDDEN, state.mode)
        state = state.onSetAutoHide(enabled = true, nowMs = 2_000L)
        assertEquals(Mode.MANUALLY_HIDDEN, state.mode)
        assertTrue(state.autoHide)
    }

    @Test
    fun `turning auto-hide on while shown gives a full delay first`() {
        var state = shown(autoHide = false, at = 0L)
        state = state.onSetAutoHide(enabled = true, nowMs = 50_000L)
        assertEquals(Mode.SHOWN, state.mode)
        assertEquals(53_000L, state.nextHideDeadlineMs(nowMs = 50_000L))
        state = state.onIdleCheck(nowMs = 52_999L)
        assertEquals(Mode.SHOWN, state.mode)
    }

    @Test
    fun `restored manual hide starts hidden and mouse move does not revive it`() {
        var state = ViewerControlsState.restored(
            autoHide = true, showControlsPreference = false, nowMs = 0L
        )
        assertEquals(Mode.MANUALLY_HIDDEN, state.mode)
        state = state.onPointerMove(nowMs = 1_000L)
        assertEquals(Mode.MANUALLY_HIDDEN, state.mode)
        state = state.onToggleManual(nowMs = 2_000L)
        assertEquals(Mode.SHOWN, state.mode)
    }

    @Test
    fun `explicit show and hide from settings are two-way`() {
        var state = shown(at = 0L).onHideManual(nowMs = 0L)
        assertEquals(Mode.MANUALLY_HIDDEN, state.mode)
        state = state.onPointerMove(nowMs = 500L)
        assertEquals(Mode.MANUALLY_HIDDEN, state.mode)
        state = state.onShow(nowMs = 1_000L)
        assertEquals(Mode.SHOWN, state.mode)
        assertTrue(state.showControlsPreference)
    }
}
