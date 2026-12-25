package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Lane geometry (2.1.17 item 8): the scrollbar owns the last
 * [SCROLLBAR_LANE_DP] at the end edge (12dp thumb + breathing
 * room). The first/last chevron pill sits INSIDE that lane's
 * inner edge, never over the scrollbar; content ends before the
 * pill. Direct pill usages already offset 14dp; the containers
 * used 2dp and covered the scrollbar top.
 */
const val SCROLLBAR_LANE_DP = 16
const val SCROLL_EDGE_PILL_DP = 40
const val SCROLL_GUTTER_WITH_PILL_DP = SCROLLBAR_LANE_DP + SCROLL_EDGE_PILL_DP + 4

/**
 * Desktop mouse scrollbar. Android supplies a no-op actual; desktop renders a draggable bar.
 *
 * Geometry contract (empty-space audit A26/R2, 2026-12-24): the
 * content decides the container size and the scrollbar is measured
 * to mirror it exactly. A fillMaxHeight scrollbar inside a
 * wrap-content parent inflates it to the window height — that was
 * the Move-to picker's tall-dialog/empty-below defect (A1), and
 * matchParentSize would stretch the bar's width across the content.
 * These containers are therefore safe in dialogs whose list is
 * capped by heightIn(max = …): the list decides the height, the
 * scrollbar follows it, few items hug and many items fill.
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

/**
 * Measures [content] first, then the vertical [scrollbar] at exactly
 * the content height (its own intrinsic width), placed at the end
 * edge. Optional [edgeControls] sit at the top end.
 */
@Composable
fun VerticalScrollbarMirror(
    modifier: Modifier = Modifier,
    scrollbar: @Composable () -> Unit,
    edgeControls: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Layout(
        modifier = modifier,
        content = {
            Box { content() }
            scrollbar()
            if (edgeControls != null) edgeControls()
        }
    ) { measurables, constraints ->
        val contentPlaceable = measurables[0].measure(constraints)
        val scrollbarPlaceable = measurables[1].measure(
            Constraints(
                minWidth = 0,
                maxWidth = constraints.maxWidth,
                minHeight = contentPlaceable.height,
                maxHeight = contentPlaceable.height
            )
        )
        val edgePlaceable = measurables.getOrNull(2)?.measure(
            Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight)
        )
        layout(contentPlaceable.width, contentPlaceable.height) {
            contentPlaceable.placeRelative(0, 0)
            scrollbarPlaceable.placeRelative(
                contentPlaceable.width - scrollbarPlaceable.width, 0
            )
            edgePlaceable?.placeRelative(
                contentPlaceable.width - edgePlaceable.width, 0
            )
        }
    }
}

/** Horizontal twin of [VerticalScrollbarMirror]. */
@Composable
fun HorizontalScrollbarMirror(
    modifier: Modifier = Modifier,
    scrollbar: @Composable () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    Layout(
        modifier = modifier,
        content = {
            Box { content() }
            scrollbar()
        }
    ) { measurables, constraints ->
        val contentPlaceable = measurables[0].measure(constraints)
        val scrollbarPlaceable = measurables[1].measure(
            Constraints(
                minWidth = contentPlaceable.width,
                maxWidth = contentPlaceable.width,
                minHeight = 0,
                maxHeight = constraints.maxHeight
            )
        )
        layout(contentPlaceable.width, contentPlaceable.height) {
            contentPlaceable.placeRelative(0, 0)
            scrollbarPlaceable.placeRelative(
                0, contentPlaceable.height - scrollbarPlaceable.height
            )
        }
    }
}

/** Wrap any vertical scrollable so the desktop mouse scrollbar is always available. */
@Composable
fun DesktopVerticalScrollContainer(
    state: ScrollableState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    VerticalScrollbarMirror(
        modifier = modifier,
        scrollbar = { DesktopVerticalScrollbar(state = state) },
        content = content
    )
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
    VerticalScrollbarMirror(
        modifier = modifier,
        scrollbar = { DesktopVerticalScrollbar(state = state) },
        edgeControls = if (showEdgeControls) {
            {
                DesktopScrollEdgeControls(
                    state = state,
                    vertical = true,
                    modifier = Modifier.padding(end = SCROLLBAR_LANE_DP.dp, top = edgeControlsTopPadding)
                )
            }
        } else {
            null
        }
    ) {
        // Reserved gutter (live F10): content ends before the
        // chevron pill/scrollbar, never under them.
        Box(
            modifier = Modifier.fillMaxWidth()
                .padding(end = if (showEdgeControls) SCROLL_GUTTER_WITH_PILL_DP.dp else SCROLLBAR_LANE_DP.dp)
        ) { content() }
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
    VerticalScrollbarMirror(
        modifier = modifier,
        scrollbar = { DesktopVerticalScrollbar(state = state) },
        edgeControls = if (showEdgeControls) {
            {
                DesktopScrollEdgeControls(
                    state = state,
                    vertical = true,
                    modifier = Modifier.padding(end = SCROLLBAR_LANE_DP.dp, top = edgeControlsTopPadding)
                )
            }
        } else {
            null
        }
    ) {
        Box(
            modifier = Modifier.fillMaxWidth()
                .padding(end = if (showEdgeControls) SCROLL_GUTTER_WITH_PILL_DP.dp else SCROLLBAR_LANE_DP.dp)
        ) { content() }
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
    VerticalScrollbarMirror(
        modifier = modifier,
        scrollbar = { DesktopVerticalScrollbar(state = state) },
        edgeControls = {
            DesktopScrollEdgeControls(
                state = state,
                vertical = true,
                modifier = Modifier.padding(end = SCROLLBAR_LANE_DP.dp, top = edgeControlsTopPadding)
            )
        }
    ) {
        Box(
            modifier = Modifier.fillMaxWidth()
                .padding(end = SCROLL_GUTTER_WITH_PILL_DP.dp)
        ) { content() }
    }
}

/** Wrap any horizontal scrollable so the desktop mouse scrollbar is always available. */
@Composable
fun DesktopHorizontalScrollContainer(
    state: ScrollableState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    HorizontalScrollbarMirror(
        modifier = modifier,
        scrollbar = { DesktopHorizontalScrollbar(state = state) },
        content = content
    )
}
