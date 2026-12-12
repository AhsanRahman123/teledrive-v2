package com.drdisagree.teledrive.desktop.ui.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.2 image verdict problem 3: control show/hide intermittent when
 * zoomed — a click sometimes needed 2-3 tries. Root cause: tap
 * detection waited out the double-tap window before toggling, so the
 * impatient second click became a double-tap zoom instead of the
 * toggle the user was asking for, and small mouse jitter while
 * pressing cancelled the tap against the competing drag detector.
 */
class ImageClickToggleTest {

    @Test
    fun firstClickTogglesImmediately() {
        val machine = ImageClickToggle()
        assertEquals(
            ImageClickToggle.Action.TOGGLE,
            machine.onClick(nowMs = 1_000, x = 100f, y = 100f)
        )
    }

    @Test
    fun secondClickInsideWindowIsDoubleTapNotAnotherToggle() {
        val machine = ImageClickToggle()
        machine.onClick(nowMs = 1_000, x = 100f, y = 100f)
        // The caller already toggled on the first click; a double tap
        // must restore that toggle and zoom, ending where the old
        // delayed-tap behaviour ended — but without the dead wait.
        assertEquals(
            ImageClickToggle.Action.DOUBLE_TAP,
            machine.onClick(nowMs = 1_200, x = 104f, y = 98f)
        )
    }

    @Test
    fun clickAfterWindowTogglesAgain() {
        val machine = ImageClickToggle()
        machine.onClick(nowMs = 1_000, x = 100f, y = 100f)
        assertEquals(
            ImageClickToggle.Action.TOGGLE,
            machine.onClick(nowMs = 2_000, x = 100f, y = 100f)
        )
    }

    @Test
    fun distantSecondClickTogglesInsteadOfZooming() {
        val machine = ImageClickToggle()
        machine.onClick(nowMs = 1_000, x = 100f, y = 100f)
        assertEquals(
            ImageClickToggle.Action.TOGGLE,
            machine.onClick(nowMs = 1_150, x = 600f, y = 400f)
        )
    }

    @Test
    fun thirdClickAfterDoubleTapToggles() {
        val machine = ImageClickToggle()
        machine.onClick(nowMs = 1_000, x = 100f, y = 100f)
        machine.onClick(nowMs = 1_150, x = 100f, y = 100f)
        assertEquals(
            ImageClickToggle.Action.TOGGLE,
            machine.onClick(nowMs = 1_300, x = 100f, y = 100f)
        )
    }

    @Test
    fun panClearsPendingDoubleTap() {
        val machine = ImageClickToggle()
        machine.onClick(nowMs = 1_000, x = 100f, y = 100f)
        machine.onPan()
        assertEquals(
            ImageClickToggle.Action.TOGGLE,
            machine.onClick(nowMs = 1_150, x = 100f, y = 100f)
        )
    }

    @Test
    fun clickGestureToleratesMouseJitterButNotAPan() {
        // Jitter while pressing (common zoomed in) is still a click.
        assertTrue(ImageClickToggle.isClick(displacementPx = 14f, durationMs = 120))
        assertTrue(ImageClickToggle.isClick(displacementPx = 0f, durationMs = 400))
        // A real drag is a pan, never a toggle on release.
        assertFalse(ImageClickToggle.isClick(displacementPx = 80f, durationMs = 120))
        // A long press is not a click either.
        assertFalse(ImageClickToggle.isClick(displacementPx = 2f, durationMs = 2_000))
    }
}
