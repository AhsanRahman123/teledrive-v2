package com.drdisagree.teledrive.desktop.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PC 2.1.10 picker parity: the upload folder picker and file
 * picker had checkboxes but missing Ctrl+click select,
 * drag-to-select and deselect by the same actions — behaviours
 * every other selection surface (Files/Gallery/Search/
 * Collections/Trash/archive) already has. Two-way doors:
 * every select action reverses by the same action.
 */
class DesktopPickerSelectionTest {

    @Test
    fun `ctrl click toggle selects and deselects the same item`() {
        var selected = emptySet<String>()
        selected = pickerToggleSelection(selected, "C:/a", multiSelect = true)
        assertEquals(setOf("C:/a"), selected)
        selected = pickerToggleSelection(selected, "C:/b", multiSelect = true)
        assertEquals(setOf("C:/a", "C:/b"), selected)
        selected = pickerToggleSelection(selected, "C:/a", multiSelect = true)
        assertEquals(setOf("C:/b"), selected)
    }

    @Test
    fun `single select toggle replaces and clears`() {
        var selected = pickerToggleSelection(emptySet(), "C:/a", multiSelect = false)
        selected = pickerToggleSelection(selected, "C:/b", multiSelect = false)
        assertEquals(setOf("C:/b"), selected)
        selected = pickerToggleSelection(selected, "C:/b", multiSelect = false)
        assertEquals(emptySet<String>(), selected)
    }

    @Test
    fun `same named folders in different parents are distinct`() {
        var selected = emptySet<String>()
        selected = pickerToggleSelection(
            selected, "C:/one/photos", multiSelect = true
        )
        selected = pickerToggleSelection(
            selected, "C:/two/photos", multiSelect = true
        )
        assertEquals(setOf("C:/one/photos", "C:/two/photos"), selected)
        selected = pickerToggleSelection(
            selected, "C:/one/photos", multiSelect = true
        )
        assertEquals(setOf("C:/two/photos"), selected)
    }

    @Test
    fun `drag paint mode is decided by the first cell`() {
        // Plain drag from an unselected cell paints selection;
        // from a selected cell it paints deselection — the same
        // action both ways.
        assertEquals(
            PickerDragMode.SELECT,
            pickerDragMode(ctrl = false, shift = false, firstSelected = false)
        )
        assertEquals(
            PickerDragMode.DESELECT,
            pickerDragMode(ctrl = false, shift = false, firstSelected = true)
        )
        // Ctrl+drag toggles against the press snapshot, Shift+drag
        // adds, matching the other surfaces' band rules.
        assertEquals(
            PickerDragMode.TOGGLE,
            pickerDragMode(ctrl = true, shift = false, firstSelected = false)
        )
        assertEquals(
            PickerDragMode.TOGGLE,
            pickerDragMode(ctrl = true, shift = false, firstSelected = true)
        )
        assertEquals(
            PickerDragMode.SELECT,
            pickerDragMode(ctrl = false, shift = true, firstSelected = true)
        )
    }

    @Test
    fun `drag select paints the range and retreat restores the base`() {
        val base = setOf("C:/keep")
        val painted = pickerDragSelection(
            base, setOf("C:/a", "C:/b", "C:/c"), PickerDragMode.SELECT
        )
        assertEquals(setOf("C:/keep", "C:/a", "C:/b", "C:/c"), painted)
        // Dragging back shrinks the range against the same base:
        // what falls out is restored exactly.
        val retreated = pickerDragSelection(
            base, setOf("C:/a"), PickerDragMode.SELECT
        )
        assertEquals(setOf("C:/keep", "C:/a"), retreated)
        val empty = pickerDragSelection(
            base, emptySet(), PickerDragMode.SELECT
        )
        assertEquals(base, empty)
    }

    @Test
    fun `drag deselect paints removal and retreat restores the base`() {
        val base = setOf("C:/a", "C:/b", "C:/c", "C:/keep")
        val painted = pickerDragSelection(
            base, setOf("C:/a", "C:/b", "C:/c"), PickerDragMode.DESELECT
        )
        assertEquals(setOf("C:/keep"), painted)
        val retreated = pickerDragSelection(
            base, setOf("C:/a"), PickerDragMode.DESELECT
        )
        assertEquals(setOf("C:/b", "C:/c", "C:/keep"), retreated)
    }

    @Test
    fun `ctrl drag toggles the band against the press snapshot`() {
        val base = setOf("C:/a", "C:/keep")
        val painted = pickerDragSelection(
            base, setOf("C:/a", "C:/b"), PickerDragMode.TOGGLE
        )
        assertEquals(setOf("C:/keep", "C:/b"), painted)
        // Retreat restores the snapshot exactly.
        assertEquals(
            base,
            pickerDragSelection(base, emptySet(), PickerDragMode.TOGGLE)
        )
    }

    @Test
    fun `shift click range adds from the anchor in either direction`() {
        val paths = listOf("C:/a", "C:/b", "C:/c", "C:/d", "C:/e")
        assertEquals(
            setOf("C:/b", "C:/c", "C:/d"),
            pickerRangeSelection(emptySet(), paths, anchorIndex = 1, currentIndex = 3)
        )
        assertEquals(
            setOf("C:/b", "C:/c", "C:/d"),
            pickerRangeSelection(emptySet(), paths, anchorIndex = 3, currentIndex = 1)
        )
        // Existing picks outside the range survive.
        assertEquals(
            setOf("C:/keep", "C:/b", "C:/c"),
            pickerRangeSelection(
                setOf("C:/keep"), paths, anchorIndex = 1, currentIndex = 2
            )
        )
    }

    @Test
    fun `range skips unselectable entries`() {
        // Folder mode: files are shown for orientation, not
        // pickable; a range over them selects only folders.
        val paths = listOf("C:/a", null, "C:/c", null, "C:/e")
        assertEquals(
            setOf("C:/a", "C:/c", "C:/e"),
            pickerRangeSelection(emptySet(), paths, anchorIndex = 0, currentIndex = 4)
        )
    }

    @Test
    fun `selectable rules per picker mode`() {
        // Folder multi: folders tick, files do not.
        assertTrue(pickerSelectable(isDirectory = true, folderMode = true, multiSelect = true))
        assertFalse(pickerSelectable(isDirectory = false, folderMode = true, multiSelect = true))
        // Folder single: nothing ticks, current folder is chosen.
        assertFalse(pickerSelectable(isDirectory = true, folderMode = true, multiSelect = false))
        // Files multi: files and folders tick together.
        assertTrue(pickerSelectable(isDirectory = false, folderMode = false, multiSelect = true))
        assertTrue(pickerSelectable(isDirectory = true, folderMode = false, multiSelect = true))
        // Files single: files tick, folders navigate.
        assertTrue(pickerSelectable(isDirectory = false, folderMode = false, multiSelect = false))
        assertFalse(pickerSelectable(isDirectory = true, folderMode = false, multiSelect = false))
    }
}
