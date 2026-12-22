package com.drdisagree.teledrive.presentation.transfers

import org.junit.Assert.assertEquals
import org.junit.Test

/** One widget, one centre anchor, snap to nearest edge (2.1.12). */
class WidgetAnchorSnapTest {

    @Test
    fun `snap picks nearest edge and clamps other axis`() {
        // Near left edge.
        assertEquals(
            12f to 300f,
            snapWidgetOffsetToNearestEdge(
                40f, 300f, 200f, 60f, 1000f, 700f, 12f
            )
        )
        // Near bottom edge.
        assertEquals(
            400f to 628f,
            snapWidgetOffsetToNearestEdge(
                400f, 600f, 200f, 60f, 1000f, 700f, 12f
            )
        )
        // Near right edge.
        assertEquals(
            788f to 200f,
            snapWidgetOffsetToNearestEdge(
                760f, 200f, 200f, 60f, 1000f, 700f, 12f
            )
        )
        // Dragged past the top: top edge wins, x clamped inside.
        assertEquals(
            760f to 12f,
            snapWidgetOffsetToNearestEdge(
                760f, -50f, 200f, 60f, 1000f, 700f, 12f
            )
        )
        // Mid-screen parks nowhere: some edge always wins.
        val snapped = snapWidgetOffsetToNearestEdge(
            400f, 320f, 200f, 60f, 1000f, 700f, 12f
        )
        assertEquals(true, snapped.first == 12f ||
            snapped.first == 788f || snapped.second == 12f ||
            snapped.second == 628f)
    }

    @Test
    fun `faces centre on same anchor regardless of size`() {
        val anchor = 0.5f to 0.5f
        // Wide strip and small Show pill share the centre.
        val stripX = widgetOffsetForCentre(anchor.first, 1000f, 400f, 12f)
        val showX = widgetOffsetForCentre(anchor.first, 1000f, 92f, 12f)
        assertEquals(
            widgetCentreFraction(stripX, 400f, 1000f),
            widgetCentreFraction(showX, 92f, 1000f), 0.02f
        )
    }

    @Test
    fun `legacy migration priority and echo guard`() {
        assertEquals(
            0.2f to 0.3f,
            migrateWidgetAnchor("", "0.2,0.3", "0.8,0.5", "", 1f)
        )
        assertEquals(
            0.8f to 0.5f,
            migrateWidgetAnchor("", "", "0.8,0.5", "", 1f)
        )
        assertEquals(
            0.25f to 1f,
            migrateWidgetAnchor("", "", "", "", 0.25f)
        )
        // Own persist echo never moves the widget.
        assertEquals(
            0.1f to 0.9f,
            widgetAnchorOnPersistedEmission(
                0.1f to 0.9f, "0.1,0.9", "0.1,0.9",
                userMoved = true
            )
        )
        // Late emission after a drag is ignored.
        assertEquals(
            0.1f to 0.9f,
            widgetAnchorOnPersistedEmission(
                0.1f to 0.9f, "0.5,0.5", "0.5,0.5",
                userMoved = true
            )
        )
        // Before any drag, the loaded value is adopted.
        assertEquals(
            0.5f to 0.5f,
            widgetAnchorOnPersistedEmission(
                1f to 1f, null, "0.5,0.5", userMoved = false
            )
        )
    }
}
