package com.drdisagree.teledrive.presentation.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ItemDragStateTest {

    private fun payload(dropped: MutableList<String?>): DragPayload = DragPayload(
        label = "file.txt",
        count = 1,
        onDropFolder = { target, _ -> dropped += target },
        onDropTrash = { dropped += "trash" }
    )

    @Test
    fun `drop on a tab delivers the payload to that folder`() {
        val state = ItemDragState()
        val dropped = mutableListOf<String?>()
        state.register(
            ItemDropTarget("tab-1", Rect(0f, 0f, 100f, 40f)) {
                it.onDropFolder("folder-9", DragOperation.MOVE)
            }
        )
        state.begin(payload(dropped), Offset(50f, 20f))
        assertEquals("tab-1", state.hoverTargetId)
        state.drop()
        assertEquals(listOf("folder-9"), dropped)
        assertNull(state.payload)
    }

    @Test
    fun `drop outside every target moves nothing`() {
        val state = ItemDragState()
        val dropped = mutableListOf<String?>()
        state.register(
            ItemDropTarget("tab-1", Rect(0f, 0f, 100f, 40f)) {
                it.onDropFolder("folder-9", DragOperation.MOVE)
            }
        )
        state.begin(payload(dropped), Offset(500f, 500f))
        assertNull(state.hoverTargetId)
        state.drop()
        assertEquals(emptyList<String?>(), dropped)
    }

    @Test
    fun `hover follows the pointer between targets`() {
        val state = ItemDragState()
        val dropped = mutableListOf<String?>()
        state.register(
            ItemDropTarget("rail-files", Rect(0f, 0f, 80f, 80f)) {
                it.onDropFolder(null, DragOperation.MOVE)
            }
        )
        state.register(
            ItemDropTarget("rail-trash", Rect(0f, 80f, 80f, 160f)) {
                it.onDropTrash()
            }
        )
        state.begin(payload(dropped), Offset(40f, 40f))
        assertEquals("rail-files", state.hoverTargetId)
        state.move(Offset(40f, 120f))
        assertEquals("rail-trash", state.hoverTargetId)
        state.drop()
        assertEquals(listOf("trash"), dropped)
    }
}
