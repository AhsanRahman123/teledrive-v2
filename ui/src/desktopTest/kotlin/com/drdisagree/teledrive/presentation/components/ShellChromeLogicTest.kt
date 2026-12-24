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
        // Order 8 Adaptive: zoom-in (gridSize 2 vs default 3)
        // raises the min tile, so 1600dp -> 5 cols of ~306dp by
        // the user's own zoom, and 900dp -> 3 cols. At the
        // default zoom tiles stay ~200dp at any wide pane.
        assertEquals(5, galleryColumns(gridSize = 2, widthDp = 1600))
        assertEquals(3, galleryColumns(gridSize = 2, widthDp = 900))
        assertEquals(9, galleryColumns(gridSize = 3, widthDp = 1920))
        assertEquals(18, galleryColumns(gridSize = 3, widthDp = 3840))
        // Phone width: the chosen count wins.
        assertEquals(3, galleryColumns(gridSize = 3, widthDp = 400))
        assertEquals(6, galleryColumns(gridSize = 6, widthDp = 400))
        // Zooming out still works.
        assertEquals(14, galleryColumns(gridSize = 10, widthDp = 1600))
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
