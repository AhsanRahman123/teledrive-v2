package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * Desktop mouse scrollbar. Android supplies a no-op actual; desktop renders a draggable bar.
 */
@Composable
expect fun DesktopVerticalScrollbar(
    state: ScrollableState,
    modifier: Modifier = Modifier
)

@Composable
expect fun DesktopHorizontalScrollbar(
    state: ScrollableState,
    modifier: Modifier = Modifier
)


/** Wrap any vertical scrollable so the desktop mouse scrollbar is always available. */
@Composable
fun DesktopVerticalScrollContainer(
    state: ScrollableState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        content()
        DesktopVerticalScrollbar(
            state = state,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
        )
    }
}

/**
 * Scrollbar plus first/last jump controls for a lazy list, following the
 * Duplicate Manager pattern. Wrap the list in this container.
 */
@Composable
fun DesktopVerticalScrollContainer(
    state: LazyListState,
    modifier: Modifier = Modifier,
    /** False where the screen carries its own Top/Bottom row:
     *  the floating chevron pill covered row controls (2.1.7). */
    showEdgeControls: Boolean = true,
    /**
     * Anchor below the top bar (2.1.9): screens whose container
     * box starts at the window top (list contentPadding carries
     * the Scaffold top inset) must pass
     * `padding.calculateTopPadding() + 8.dp`, or the pill renders
     * UNDER the top app bar — invisible and unclickable (All
     * videos). Screens already below the bar keep the default.
     */
    edgeControlsTopPadding: Dp = 8.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        // Reserved gutter (live F10): content ends before the
        // chevron pill/scrollbar, never under them.
        Box(
            modifier = Modifier.fillMaxWidth()
                .fillMaxHeight()
                .padding(end = if (showEdgeControls) 44.dp else 14.dp)
        ) { content() }
        DesktopVerticalScrollbar(
            state = state,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
        )
        if (showEdgeControls) DesktopScrollEdgeControls(
            state = state,
            vertical = true,
            modifier = Modifier.align(Alignment.TopEnd)
                .padding(end = 2.dp, top = edgeControlsTopPadding)
        )
    }
}

/** Scrollbar plus first/last jump controls for a lazy grid. */
@Composable
fun DesktopVerticalScrollContainer(
    state: LazyGridState,
    modifier: Modifier = Modifier,
    showEdgeControls: Boolean = true,
    edgeControlsTopPadding: Dp = 8.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        // Reserved gutter (live F10): content ends before the
        // chevron pill/scrollbar, never under them.
        Box(
            modifier = Modifier.fillMaxWidth()
                .fillMaxHeight()
                .padding(end = if (showEdgeControls) 44.dp else 14.dp)
        ) { content() }
        DesktopVerticalScrollbar(
            state = state,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
        )
        if (showEdgeControls) DesktopScrollEdgeControls(
            state = state,
            vertical = true,
            modifier = Modifier.align(Alignment.TopEnd)
                .padding(end = 2.dp, top = edgeControlsTopPadding)
        )
    }
}

/** Scrollbar plus first/last jump controls for a plain scrolling column. */
@Composable
fun DesktopVerticalScrollContainer(
    state: ScrollState,
    modifier: Modifier = Modifier,
    edgeControlsTopPadding: Dp = 8.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier.fillMaxWidth()
                .fillMaxHeight()
                .padding(end = 44.dp)
        ) { content() }
        DesktopVerticalScrollbar(
            state = state,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
        )
        DesktopScrollEdgeControls(
            state = state,
            vertical = true,
            modifier = Modifier.align(Alignment.TopEnd)
                .padding(end = 2.dp, top = edgeControlsTopPadding)
        )
    }
}

/** Wrap any horizontal scrollable so the desktop mouse scrollbar is always available. */
@Composable
fun DesktopHorizontalScrollContainer(
    state: ScrollableState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        content()
        DesktopHorizontalScrollbar(
            state = state,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        )
    }
}
