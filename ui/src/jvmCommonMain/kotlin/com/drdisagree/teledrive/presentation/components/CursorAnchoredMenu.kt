package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Holds where a context menu should open: the cursor's window
 * position at right-click time. Screens keep one, set it from
 * [onDesktopContextClickAt], and render [CursorAnchoredActionMenu]
 * inside their root container.
 */
class ContextMenuAnchor {
    var windowOffset by mutableStateOf<Offset?>(null)
        private set

    val expanded: Boolean get() = windowOffset != null

    fun openAt(offset: Offset) {
        windowOffset = offset
    }

    fun dismiss() {
        windowOffset = null
    }
}

@Composable
fun rememberContextMenuAnchor(): ContextMenuAnchor = remember { ContextMenuAnchor() }

/**
 * An [ActionMenu] opening at the cursor. Place inside the screen's
 * root Box; the anchor box tracks the container's window position
 * so split panes and the sidebar offset are accounted for.
 */
@Composable
fun CursorAnchoredActionMenu(
    anchor: ContextMenuAnchor,
    actions: List<MenuAction>,
    modifier: Modifier = Modifier
) {
    var containerTopLeft by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    Box(
        modifier = modifier
            .size(1.dp)
            .onGloballyPositioned { containerTopLeft = it.boundsInWindow().topLeft }
            .offset {
                val target = anchor.windowOffset ?: Offset.Zero
                val local = target - containerTopLeft
                IntOffset(local.x.roundToInt(), local.y.roundToInt())
            }
    ) {
        // Density is read so the anchor recomposes on scale changes.
        @Suppress("UNUSED_EXPRESSION")
        density
        ActionMenu(
            expanded = anchor.expanded,
            onDismissRequest = anchor::dismiss,
            actions = actions
        )
    }
}
