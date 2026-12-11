package com.drdisagree.teledrive.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities

/**
 * Adds a mouse secondary-click handler without changing touch long-press selection.
 * The callback fires once per secondary-button press and the event is consumed so the
 * platform context menu does not race the app's own selection actions.
 */
@Composable
fun Modifier.onDesktopContextClick(onContextClick: () -> Unit): Modifier {
    if (LocalPlatformCapabilities.current.supportsTouchSelectionActionBar) return this
    val currentOnContextClick by rememberUpdatedState(onContextClick)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                var event = awaitPointerEvent(PointerEventPass.Initial)
                if (
                    event.type == PointerEventType.Press &&
                    event.buttons.isSecondaryPressed
                ) {
                    currentOnContextClick()
                    event.changes.forEach { it.consume() }
                    do {
                        event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.buttons.isSecondaryPressed)
                }
            }
        }
    }
}


/**
 * Handles a secondary click only when no child item consumed it. Attach this to a browsing
 * container: row/folder context handlers consume their own press in the Initial pass, so the
 * parent only opens its blank-space action when the click lands on unused content.
 */
@Composable
fun Modifier.onDesktopEmptySpaceContextClick(
    onContextClick: () -> Unit,
    onEmptySpaceClick: () -> Unit = {}
): Modifier {
    // Android has no desktop empty-space context menu; avoid an extra pointer-input
    // coroutine on the collection while touch scrolling.
    if (LocalPlatformCapabilities.current.supportsTouchSelectionActionBar) return this
    val currentOnContextClick by rememberUpdatedState(onContextClick)
    val currentOnEmptySpaceClick by rememberUpdatedState(onEmptySpaceClick)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                var event = awaitPointerEvent(PointerEventPass.Main)
                if (event.type == PointerEventType.Press) {
                    when {
                        event.buttons.isSecondaryPressed &&
                                event.changes.none { it.isConsumed } -> {
                            currentOnContextClick()
                            event.changes.forEach { it.consume() }
                            do {
                                event = awaitPointerEvent(PointerEventPass.Main)
                            } while (event.buttons.isSecondaryPressed)
                        }
                        // A child can consume a normal click before it reaches this parent.
                        // Still dismiss the Add menu so the next left-click closes it reliably.
                        event.buttons.isPrimaryPressed -> currentOnEmptySpaceClick()
                    }
                }
            }
        }
    }
}

/**
 * Secondary click reporting where the pointer is, in window
 * coordinates, so the context menu can open at the cursor (Arke /
 * Explorer behaviour) instead of at a top-bar button. Pair with
 * [CursorAnchoredActionMenu] in the screen's root container.
 */
@Composable
fun Modifier.onDesktopContextClickAt(
    onContextClick: (Offset) -> Unit
): Modifier {
    if (LocalPlatformCapabilities.current.supportsTouchSelectionActionBar) return this
    val currentOnContextClick by rememberUpdatedState(onContextClick)
    var windowTopLeft by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { coordinates ->
            windowTopLeft = coordinates.boundsInWindow().topLeft
        }
        .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                var event = awaitPointerEvent(PointerEventPass.Initial)
                if (
                    event.type == PointerEventType.Press &&
                    event.buttons.isSecondaryPressed
                ) {
                    event.changes.firstOrNull()?.let {
                        currentOnContextClick(windowTopLeft + it.position)
                    }
                    event.changes.forEach { it.consume() }
                    do {
                        event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.buttons.isSecondaryPressed)
                }
            }
        }
    }
}
