package com.drdisagree.teledrive.desktop.window

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.WindowState
import com.drdisagree.teledrive.presentation.shellMaterialAlphas
import com.drdisagree.teledrive.domain.model.WindowMaterial
import java.awt.Cursor
import java.awt.Frame

/**
 * The app's own title bar for Mica/Acrylic mode. The window is
 * transparent + undecorated then (that is what lets the DWM
 * backdrop show through the whole window), so dragging,
 * double-click maximise and min/max/close live here. Windows snap
 * layouts need the native frame and are unavailable in this mode;
 * Settings says so plainly.
 */
@Composable
internal fun WindowScope.MaterialTitleBar(
    title: String,
    material: WindowMaterial,
    windowState: WindowState,
    onClose: () -> Unit
) {
    val maximized = windowState.placement == WindowPlacement.Maximized
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(
                MaterialTheme.colorScheme.surfaceContainer.copy(
                    alpha = shellMaterialAlphas(material).chrome
                )
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(maximized) {
                        if (!maximized) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val pos = windowState.position
                                if (pos is WindowPosition.Absolute) {
                                    windowState.position = WindowPosition.Absolute(
                                        x = pos.x + dragAmount.x.toDp(),
                                        y = pos.y + dragAmount.y.toDp()
                                    )
                                }
                            }
                        }
                    }
                    .pointerInput(maximized) {
                        detectTapGestures(
                            onDoubleTap = {
                                windowState.placement = if (maximized) {
                                    WindowPlacement.Floating
                                } else {
                                    WindowPlacement.Maximized
                                }
                            }
                        )
                    }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        IconButton(onClick = {
            (window as Frame).extendedState = (window as Frame).extendedState or Frame.ICONIFIED
        }) {
            Icon(Icons.Filled.Remove, contentDescription = "Minimize")
        }
        IconButton(onClick = {
            windowState.placement = if (maximized) {
                WindowPlacement.Floating
            } else {
                WindowPlacement.Maximized
            }
        }) {
            Icon(
                if (maximized) Icons.Filled.FilterNone else Icons.Filled.CropSquare,
                contentDescription = if (maximized) "Restore" else "Maximize",
                modifier = Modifier.size(16.dp)
            )
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = "Close")
        }
    }
}

/**
 * Resize handles around an undecorated window: 6dp edges, 12dp
 * corners, with the matching resize cursors. Inert while
 * maximised/fullscreen (the caller hides them then).
 */
@Composable
internal fun WindowResizeEdges(
    windowState: WindowState,
    minWidthDp: Float,
    minHeightDp: Float
) {
    val density = LocalDensity.current
    val currentState by rememberUpdatedState(windowState)
    Box(modifier = Modifier.fillMaxSize()) {
        val edges = listOf(
            WindowResizeEdge.LEFT to Alignment.CenterStart,
            WindowResizeEdge.RIGHT to Alignment.CenterEnd,
            WindowResizeEdge.TOP to Alignment.TopCenter,
            WindowResizeEdge.BOTTOM to Alignment.BottomCenter,
            WindowResizeEdge.TOP_LEFT to Alignment.TopStart,
            WindowResizeEdge.TOP_RIGHT to Alignment.TopEnd,
            WindowResizeEdge.BOTTOM_LEFT to Alignment.BottomStart,
            WindowResizeEdge.BOTTOM_RIGHT to Alignment.BottomEnd
        )
        for ((edge, alignment) in edges) {
            val corner = edge.name.contains('_')
            val cursorType = when (edge) {
                WindowResizeEdge.LEFT, WindowResizeEdge.RIGHT ->
                    Cursor.E_RESIZE_CURSOR

                WindowResizeEdge.TOP, WindowResizeEdge.BOTTOM ->
                    Cursor.N_RESIZE_CURSOR

                WindowResizeEdge.TOP_LEFT, WindowResizeEdge.BOTTOM_RIGHT ->
                    Cursor.NW_RESIZE_CURSOR

                WindowResizeEdge.TOP_RIGHT, WindowResizeEdge.BOTTOM_LEFT ->
                    Cursor.NE_RESIZE_CURSOR
            }
            Box(
                modifier = Modifier
                    .align(alignment)
                    .then(
                        when {
                            corner -> Modifier.size(12.dp)
                            edge == WindowResizeEdge.LEFT ||
                                edge == WindowResizeEdge.RIGHT ->
                                Modifier.width(6.dp).fillMaxHeight()

                            else -> Modifier.height(6.dp).fillMaxWidth()
                        }
                    )
                    .pointerHoverIcon(
                        PointerIcon(Cursor.getPredefinedCursor(cursorType))
                    )
                    .pointerInput(edge) {
                        var start: WindowRectDp? = null
                        var total = Offset.Zero
                        detectDragGestures(
                            onDragStart = {
                                val pos = currentState.position
                                val size = currentState.size
                                start = WindowRectDp(
                                    x = if (pos is WindowPosition.Absolute) {
                                        pos.x.value
                                    } else {
                                        0f
                                    },
                                    y = if (pos is WindowPosition.Absolute) {
                                        pos.y.value
                                    } else {
                                        0f
                                    },
                                    width = size.width.value,
                                    height = size.height.value
                                )
                                total = Offset.Zero
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val from = start ?: return@detectDragGestures
                                total += dragAmount
                                val rect = resizedWindowRect(
                                    start = from,
                                    edge = edge,
                                    dxDp = with(density) { total.x.toDp().value },
                                    dyDp = with(density) { total.y.toDp().value },
                                    minWidthDp = minWidthDp,
                                    minHeightDp = minHeightDp
                                )
                                currentState.position = WindowPosition(
                                    rect.x.dp, rect.y.dp
                                )
                                currentState.size = DpSize(
                                    rect.width.dp, rect.height.dp
                                )
                            }
                        )
                    }
            )
        }
    }
}
