package com.drdisagree.teledrive.desktop.ui

/**
 * Pure selection logic for the built-in upload pickers (folder
 * and file), at parity with the other selection surfaces
 * (Files/Gallery/Search/Collections/Trash/archive entries):
 * Ctrl+click toggles, Shift+click ranges from the anchor, and
 * drag paints — with the paint mode decided by the first cell,
 * so the same drag action selects and deselects. Selection is
 * keyed by absolute path, so same-named folders in different
 * parents are distinct, and parent+child picks reach the
 * import exactly as ticked (minimal-root handling downstream
 * is unchanged). Two-way doors everywhere: every select action
 * reverses by the same action, and retreating a drag restores
 * the press-time selection exactly.
 */

/** What one drag paints, decided at press. */
internal enum class PickerDragMode {
    /** Paint selection over the dragged range. */
    SELECT,

    /** Paint deselection over the dragged range. */
    DESELECT,

    /** Ctrl+drag: toggle the range against the press snapshot. */
    TOGGLE
}

/**
 * Drag paint mode from the press: Ctrl toggles and Shift adds
 * (the other surfaces' band rules); a plain drag paints
 * selection from an unselected first cell and deselection from
 * a selected one.
 */
internal fun pickerDragMode(
    ctrl: Boolean,
    shift: Boolean,
    firstSelected: Boolean
): PickerDragMode = when {
    ctrl -> PickerDragMode.TOGGLE
    shift -> PickerDragMode.SELECT
    firstSelected -> PickerDragMode.DESELECT
    else -> PickerDragMode.SELECT
}

/**
 * The drag's effect: a pure function of the selection snapshot
 * at press and the currently dragged range, so shrinking the
 * drag restores whatever falls out, in every mode.
 */
internal fun pickerDragSelection(
    base: Set<String>,
    rangePaths: Set<String>,
    mode: PickerDragMode
): Set<String> = when (mode) {
    PickerDragMode.SELECT -> base + rangePaths
    PickerDragMode.DESELECT -> base - rangePaths
    PickerDragMode.TOGGLE -> (base - rangePaths) + (rangePaths - base)
}

/** Ctrl+click / checkbox toggle, keyed by absolute path. */
internal fun pickerToggleSelection(
    selected: Set<String>,
    path: String,
    multiSelect: Boolean
): Set<String> = when {
    path in selected -> selected - path
    multiSelect -> selected + path
    else -> setOf(path)
}

/**
 * Shift+click range: adds every selectable entry between the
 * anchor and the clicked index (either direction) to the
 * existing selection. Unselectable entries carry a null path
 * and are skipped.
 */
internal fun pickerRangeSelection(
    selected: Set<String>,
    selectablePathsInOrder: List<String?>,
    anchorIndex: Int,
    currentIndex: Int
): Set<String> {
    val range = minOf(anchorIndex, currentIndex)..
        maxOf(anchorIndex, currentIndex)
    return selected + range.mapNotNull {
        selectablePathsInOrder.getOrNull(it)
    }
}

/**
 * Which entries tick in each picker mode. Folder multi ticks
 * folders only (files are shown for orientation); folder
 * single ticks nothing (the open folder is chosen); files
 * multi ticks files and folders together; files single ticks
 * files while folders navigate.
 */
internal fun pickerSelectable(
    isDirectory: Boolean,
    folderMode: Boolean,
    multiSelect: Boolean
): Boolean = if (folderMode) {
    multiSelect && isDirectory
} else {
    !isDirectory || multiSelect
}
