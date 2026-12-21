package com.drdisagree.teledrive.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities

/**
 * The inclusive range between a selection anchor and the item a
 * Shift+click landed on, in list order whichever way the user clicked.
 */
fun rangeBetween(anchor: Int, current: Int): IntRange =
    minOf(anchor, current)..maxOf(anchor, current)

/**
 * Makes Ctrl + primary mouse click a selection toggle and Shift +
 * primary click a range selection for desktop file/folder rows — the
 * two modifier clicks every file manager has, in every destination.
 *
 * The press is consumed in the Initial pass so the row's ordinary click
 * action (open file or enter folder) cannot also run for the same
 * gesture. Normal clicks and touch gestures continue through the
 * existing combinedClickable handler. Shift wins over Ctrl when both
 * are held, matching Explorer/Finder.
 */
@Composable
fun Modifier.selectionClick(onToggle: () -> Unit, onRange: () -> Unit): Modifier {
    if (LocalPlatformCapabilities.current.supportsTouchSelectionActionBar) return this
    return pointerInput(onToggle, onRange) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (
                    event.type == PointerEventType.Press &&
                    event.buttons.isPrimaryPressed &&
                    (event.keyboardModifiers.isCtrlPressed ||
                        event.keyboardModifiers.isShiftPressed)
                ) {
                    val mouseChange = event.changes.firstOrNull { it.type == PointerType.Mouse }
                    if (mouseChange != null) {
                        mouseChange.consume()
                        if (event.keyboardModifiers.isShiftPressed) onRange() else onToggle()
                    }
                }
            }
        }
    }
}

/** Ctrl+click only, for rows with no range to extend. */
@Composable
fun Modifier.ctrlClickSelect(onSelect: () -> Unit): Modifier =
    selectionClick(onToggle = onSelect, onRange = onSelect)

/**
 * The anchor a Shift+click ranges from: the last item Ctrl+clicked (or
 * Shift+clicked with no anchor yet, which just toggles it). One per
 * destination list; [toggleAt] and [selectRange] are the destination's
 * own selection operations, so every screen ranges the same way.
 */
class SelectionAnchor {
    private var index by mutableIntStateOf(-1)

    /**
     * Forget the anchor: the next Shift+click toggles instead
     * of ranging. Callers whose list contents or order change
     * under the anchor (folder navigation, search/filter/sort)
     * must reset, or a range would select from a stale index
     * into the new list.
     */
    fun reset() {
        index = -1
    }

    fun toggle(at: Int, toggleAt: (Int) -> Unit) {
        index = at
        toggleAt(at)
    }

    fun range(at: Int, toggleAt: (Int) -> Unit, selectRange: (IntRange) -> Unit) {
        val from = index
        if (from < 0) {
            toggle(at, toggleAt)
        } else {
            selectRange(rangeBetween(from, at))
        }
    }
}

@Composable
fun rememberSelectionAnchor(): SelectionAnchor = remember { SelectionAnchor() }
