package com.drdisagree.teledrive.presentation.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure shell-chrome logic: pane-bar overflow (field test #4/#16 —
 * actions collapse into overflow instead of squeezing the title),
 * middle-mouse autoscroll velocity (#22), and drag copy-vs-move
 * modifier semantics for split panes (#21).
 */
class ShellChromeLogicTest {

    @Test
    fun `wide pane shows every action, narrow pane collapses into overflow`() {
        assertEquals(13, paneBarVisibleActions(availableWidthDp = 1200, actionCount = 13))
        val narrow = paneBarVisibleActions(availableWidthDp = 360, actionCount = 13)
        assertTrue("expected collapse, got $narrow", narrow < 13)
        assertTrue("at least the overflow button's room is reserved", narrow >= 1)
    }

    @Test
    fun `pane bar never shows more actions than exist and never negative`() {
        assertEquals(2, paneBarVisibleActions(availableWidthDp = 2000, actionCount = 2))
        assertEquals(0, paneBarVisibleActions(availableWidthDp = 120, actionCount = 0))
        assertTrue(paneBarVisibleActions(availableWidthDp = 0, actionCount = 5) >= 0)
    }

    @Test
    fun `gallery columns never make giant tiles on a wide window`() {
        // Saved 2-per-row on a wide pane floors to sane tiles (#24).
        // One tile band (R5, 2026-12-24): tiles cap at ~260dp, so
        // 1600dp floors to 7 columns and 900dp to 4.
        assertEquals(7, galleryColumns(gridSize = 2, widthDp = 1600))
        assertEquals(4, galleryColumns(gridSize = 2, widthDp = 900))
        // Phone width: the chosen count wins.
        assertEquals(3, galleryColumns(gridSize = 3, widthDp = 400))
        assertEquals(6, galleryColumns(gridSize = 6, widthDp = 400))
        // Zooming out past the floor still works.
        assertEquals(10, galleryColumns(gridSize = 10, widthDp = 1600))
    }

    @Test
    fun `autoscroll is still inside the dead zone and grows with distance`() {
        assertEquals(0f, autoscrollVelocityPxPerSec(offsetFromAnchorPx = 4f), 0.001f)
        assertEquals(0f, autoscrollVelocityPxPerSec(offsetFromAnchorPx = -4f), 0.001f)
        val near = autoscrollVelocityPxPerSec(offsetFromAnchorPx = 60f)
        val far = autoscrollVelocityPxPerSec(offsetFromAnchorPx = 240f)
        assertTrue(near > 0f)
        assertTrue(far > near)
        assertTrue(autoscrollVelocityPxPerSec(offsetFromAnchorPx = -240f) < 0f)
    }

    @Test
    fun `ctrl drag copies, plain drag moves, shift drag moves`() {
        assertEquals(DragOperation.COPY, dragOperationFor(ctrlPressed = true, shiftPressed = false))
        assertEquals(DragOperation.MOVE, dragOperationFor(ctrlPressed = false, shiftPressed = false))
        assertEquals(DragOperation.MOVE, dragOperationFor(ctrlPressed = false, shiftPressed = true))
        // Ctrl wins when both are held (Explorer semantics).
        assertEquals(DragOperation.COPY, dragOperationFor(ctrlPressed = true, shiftPressed = true))
    }

    @Test
    fun `drop delivers the operation held at release`() {
        val state = ItemDragState()
        val delivered = mutableListOf<Pair<String?, DragOperation>>()
        state.register(
            ItemDropTarget("pane", Rect(0f, 0f, 200f, 200f)) { payload ->
                payload.onDropFolder("folder-1", state.operation)
            }
        )
        val payload = DragPayload(
            label = "a.txt",
            count = 1,
            onDropFolder = { target, operation -> delivered += target to operation },
            onDropTrash = {}
        )
        state.begin(payload, Offset(50f, 50f))
        state.updateOperation(DragOperation.COPY)
        state.drop()
        assertEquals(listOf("folder-1" to DragOperation.COPY), delivered)
        // The next drag starts back at the default.
        state.begin(payload, Offset(50f, 50f))
        assertEquals(DragOperation.MOVE, state.operation)
        state.clear()
    }
}
