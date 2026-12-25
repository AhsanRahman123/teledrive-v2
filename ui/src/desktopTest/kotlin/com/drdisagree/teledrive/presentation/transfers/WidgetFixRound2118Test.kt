package com.drdisagree.teledrive.presentation.transfers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guardian + bug-hunt fix round on 2.1.18 (2026-12-25):
 * Reset place dead, NaN anchor poison, drag slop jump,
 * anchor state surviving suppression.
 */
class WidgetFixRound2118Test {

    @Test
    fun `blank persisted anchor is explicit reset to default`() {
        // Settings "Reset place" clears the anchor key to "".
        // Even after the user dragged (userMoved), blank must
        // move the widget to the default anchor immediately,
        // not keep the dragged spot.
        assertEquals(
            1f to 1f,
            widgetAnchorOnPersistedEmission(
                current = 0.2f to 0.3f,
                lastPersisted = "0.2,0.3",
                incoming = "",
                userMoved = true
            )
        )
        // Reset also wins when resting at a legacy spot.
        assertEquals(
            1f to 1f,
            widgetAnchorOnPersistedEmission(
                current = 0.2f to 0.5f,
                lastPersisted = null,
                incoming = "",
                userMoved = false
            )
        )
    }

    @Test
    fun `blank anchor with legacy place kept is not a reset`() {
        // Viewer return: anchor was seeded from a legacy
        // position and the anchor key was never written.
        // Blank incoming with legacy still present must keep
        // the seeded spot, not jump to default.
        assertEquals(
            0.2f to 0.5f,
            widgetAnchorOnPersistedEmission(
                current = 0.2f to 0.5f,
                lastPersisted = null,
                incoming = "",
                userMoved = false,
                legacyCleared = false
            )
        )
    }

    @Test
    fun `non-finite anchor values never poison placement`() {
        assertNull(decodeFreeWidgetPosition("NaN,0.5"))
        assertNull(decodeFreeWidgetPosition("0.5,NaN"))
        assertNull(decodeFreeWidgetPosition("Infinity,0.5"))
        assertNull(decodeFreeWidgetPosition("0.5,-Infinity"))
        // Encoding a poisoned centre writes the finite
        // default, never "NaN" back to prefs.
        val encoded = encodeWidgetAnchor(Float.NaN, Float.POSITIVE_INFINITY)
        val decoded = decodeFreeWidgetPosition(encoded)
        assertTrue(decoded != null)
        assertTrue(decoded!!.first.isFinite() && decoded.second.isFinite())
        // Migration with a NaN legacy fraction falls back finite.
        val migrated = migrateWidgetAnchor("", "", "", "", Float.NaN)
        assertTrue(migrated.first.isFinite() && migrated.second.isFinite())
    }

    @Test
    fun `drag does not jump by the slop at crossing`() {
        // Pointer crosses the 16px Manhattan slop at +17px:
        // the widget must move ~1px, not jump the full 17.
        val tracker = WidgetDragTracker(50f, 50f)
        assertTrue(tracker.move(67f, 50f))
        val compensation = tracker.slopCompensation(67f, 50f)
        val offset = dragOffsetFromLocal(
            start = 100f,
            grabLocal = 50f,
            currentLocal = 67f,
            currentTranslation = 100f,
            min = 0f,
            max = 900f,
            slopCompensation = compensation.first
        )
        assertEquals(101f, offset, 0.001f)
        // Further along, the widget trails by exactly the
        // slop and then tracks 1:1 (no growing lag).
        val later = tracker.slopCompensation(150f, 50f)
        assertEquals(16f, later.first, 0.001f)
        assertEquals(0f, later.second, 0.001f)
        // Diagonal crossing: compensation splits along the
        // drag direction, Manhattan magnitude = slop.
        val diagonal = WidgetDragTracker(0f, 0f)
        assertTrue(diagonal.move(9f, 9f))
        val diagComp = diagonal.slopCompensation(9f, 9f)
        assertEquals(8f, diagComp.first, 0.001f)
        assertEquals(8f, diagComp.second, 0.001f)
    }

    @Test
    fun `anchor state lives in session above suppression`() {
        val session = TransferWidgetSessionState()
        session.anchor = 0.25f to 0.75f
        session.lastPersistedAnchor = "0.25,0.75"
        session.userMovedAnchor = true
        // A fresh widget composition (viewer return) reads
        // the same holder: nothing reseeds or jumps.
        assertEquals(0.25f to 0.75f, session.anchor)
        assertEquals("0.25,0.75", session.lastPersistedAnchor)
        assertTrue(session.userMovedAnchor)
    }
}
