package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.domain.model.TransferWidgetStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Free widget position (2.1.10): bubble and Show tab rest
 * exactly where dropped — corners or centre, no snap — clamped
 * fully on screen, persisted as fractions, resize-rescaled.
 * Style switch while hidden un-hides immediately.
 */
class WidgetFreePositionTest {

    private val margin = 12f
    private val maxX = 900f
    private val maxY = 600f

    @Test
    fun `corners and centre rest exactly, no snap`() {
        assertEquals(margin, freeWidgetOffset(0f, margin, maxX), 0.001f)
        assertEquals(maxX, freeWidgetOffset(1f, margin, maxX), 0.001f)
        assertEquals(
            (margin + maxX) / 2f,
            freeWidgetOffset(0.5f, margin, maxX), 0.001f
        )
        // A centre drop encodes centre, not a side.
        val encoded = encodeFreeWidgetPosition(
            (margin + maxX) / 2f, (margin + maxY) / 2f,
            margin, maxX, maxY
        )
        val decoded = decodeFreeWidgetPosition(encoded)!!
        assertEquals(0.5f, decoded.first, 0.001f)
        assertEquals(0.5f, decoded.second, 0.001f)
    }

    @Test
    fun `fraction round trip at arbitrary spot`() {
        for (x in listOf(12f, 200f, 456f, 899f, 900f)) {
            val fraction = freeWidgetFraction(x, margin, maxX)
            assertEquals(x, freeWidgetOffset(fraction, margin, maxX), 0.01f)
        }
    }

    @Test
    fun `clamp keeps fully on screen`() {
        assertEquals(margin, clampFreeWidgetOffset(-500f, margin, maxX), 0f)
        assertEquals(maxX, clampFreeWidgetOffset(5000f, margin, maxX), 0f)
        // Degenerate window narrower than the widget: margin wins.
        assertEquals(margin, clampFreeWidgetOffset(100f, margin, margin), 0f)
        assertEquals(0f, freeWidgetFraction(100f, margin, margin), 0f)
    }

    @Test
    fun `resize rescale keeps fraction and clamps`() {
        // Centre stays centre in a smaller window.
        assertEquals(
            (margin + 400f) / 2f,
            rescaleFreeWidgetOffset(
                (margin + maxX) / 2f, margin, maxX, 400f
            ),
            0.01f
        )
        // Right edge stays right edge; never past the new max.
        assertEquals(
            400f, rescaleFreeWidgetOffset(maxX, margin, maxX, 400f), 0.01f
        )
        // Growing back restores the exact spot (fraction kept).
        val shrunk = rescaleFreeWidgetOffset(456f, margin, maxX, 400f)
        assertEquals(
            456f, rescaleFreeWidgetOffset(shrunk, margin, 400f, maxX), 0.01f
        )
    }

    @Test
    fun `decode rejects absent and malformed`() {
        assertNull(decodeFreeWidgetPosition(""))
        assertNull(decodeFreeWidgetPosition("0.5"))
        assertNull(decodeFreeWidgetPosition("x,y"))
        assertEquals(
            1f to 0f, decodeFreeWidgetPosition("2,-1")
        )
    }

    @Test
    fun `style switch while hidden unhides immediately`() {
        assertTrue(
            widgetStyleSwitchUnhides(
                TransferWidgetStyle.STRIP, TransferWidgetStyle.BUBBLE,
                hidden = true
            )
        )
        assertTrue(
            widgetStyleSwitchUnhides(
                TransferWidgetStyle.BUBBLE, TransferWidgetStyle.STRIP,
                hidden = true
            )
        )
        // Visible: face switches in place, nothing to un-hide.
        assertFalse(
            widgetStyleSwitchUnhides(
                TransferWidgetStyle.STRIP, TransferWidgetStyle.BUBBLE,
                hidden = false
            )
        )
        // Same style / first composition never un-hides.
        assertFalse(
            widgetStyleSwitchUnhides(
                TransferWidgetStyle.BUBBLE, TransferWidgetStyle.BUBBLE,
                hidden = true
            )
        )
        assertFalse(
            widgetStyleSwitchUnhides(
                null, TransferWidgetStyle.BUBBLE, hidden = true
            )
        )
    }
}
