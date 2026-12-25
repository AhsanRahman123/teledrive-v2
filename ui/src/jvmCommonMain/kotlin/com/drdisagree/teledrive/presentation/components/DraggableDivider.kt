package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import java.awt.Cursor

/** Width after a drag, clamped to [minDp]..[maxDp]. */
fun draggedWidthDp(
    currentDp: Float,
    dragPx: Float,
    density: Float,
    minDp: Float,
    maxDp: Float
): Float = (currentDp + dragPx / density).coerceIn(minDp, maxDp)

/**
 * Draggable sidebar/panel divider (Pranto's idea, 2.1.19):
 * drag to resize, the content beside it reflows at every
 * width, double-click resets to the default. The divider
 * itself is a fixed 10dp grab strip — it never overlaps or
 * clips the panels it separates.
 */
@Composable
fun DraggableDivider(
    currentWidthDp: Float,
    minWidthDp: Float,
    maxWidthDp: Float,
    defaultWidthDp: Float,
    onWidthChange: (Float) -> Unit,
    onWidthCommit: (Float) -> Unit = onWidthChange,
    /** True when the panel sits right of the divider. */
    invertDrag: Boolean = false,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    // Latest width without restarting the drag detector
    // mid-drag (a keyed pointerInput would drop the gesture).
    val widthNow by rememberUpdatedState(currentWidthDp)
    Box(
        modifier = modifier
            .width(10.dp)
            .fillMaxHeight()
            .hoverable(interaction)
            .pointerHoverIcon(
                PointerIcon(
                    Cursor.getPredefinedCursor(
                        Cursor.E_RESIZE_CURSOR
                    )
                )
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        onWidthChange(defaultWidthDp)
                        onWidthCommit(defaultWidthDp)
                    }
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { onWidthCommit(widthNow) },
                    onDragCancel = { onWidthCommit(widthNow) }
                ) { change, dragAmount ->
                    change.consume()
                    onWidthChange(
                        draggedWidthDp(
                            widthNow,
                            if (invertDrag) -dragAmount
                            else dragAmount,
                            density,
                            minWidthDp, maxWidthDp
                        )
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        VerticalDivider(
            color = if (hovered) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
            thickness = if (hovered) 2.dp else 1.dp
        )
    }
}
