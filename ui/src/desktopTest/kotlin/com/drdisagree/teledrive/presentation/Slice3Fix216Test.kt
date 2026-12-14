package com.drdisagree.teledrive.presentation

import com.drdisagree.teledrive.presentation.common.restoredScrollOffset
import com.drdisagree.teledrive.presentation.components.dragSourceAccepts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.6 slice 3 pure rules: first-row clip, accidental-move guard. */
class Slice3Fix216Test {

    @Test
    fun `restored position at first item snaps to the top`() {
        assertEquals(0, restoredScrollOffset(0, 120))
        assertEquals(0, restoredScrollOffset(0, 0))
        assertEquals(120, restoredScrollOffset(5, 120))
        assertEquals(0, restoredScrollOffset(5, -10))
    }

    @Test
    fun `only plain primary mouse press starts an item drag`() {
        assertTrue(
            dragSourceAccepts(
                isMouse = true, isPrimaryPressed = true, modified = false
            )
        )
        // Right/middle press: the accidental move during sharing.
        assertFalse(
            dragSourceAccepts(
                isMouse = true, isPrimaryPressed = false, modified = false
            )
        )
        // Ctrl/Shift+drag stays rubber-band selection.
        assertFalse(
            dragSourceAccepts(
                isMouse = true, isPrimaryPressed = true, modified = true
            )
        )
        assertFalse(
            dragSourceAccepts(
                isMouse = false, isPrimaryPressed = true, modified = false
            )
        )
    }
}
