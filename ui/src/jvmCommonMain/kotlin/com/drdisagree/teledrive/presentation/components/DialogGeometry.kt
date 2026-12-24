package com.drdisagree.teledrive.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One dialog geometry system (empty-space audit R1–R3, 2026-12-24).
 *
 * The defect family: fixed-dp list caps (280/320/360/420dp) inside
 * dialogs that either hug (small scrolling box, empty space under the
 * last row) or inflate (fillMaxHeight scrollbar in a wrap-content
 * box). The rule now: a dialog list's cap is a fraction of the
 * window, the container hugs content below the cap, and the
 * scrollbar mirrors the list (matchParentSize) instead of deciding
 * the height.
 */

/** Current window height in dp; falls back to a desktop-ish 800dp. */
@Composable
fun windowHeightDp(): Dp {
    val size = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    if (size.height <= 0) return 800.dp
    return with(density) { size.height.toDp() }
}

/** Current window width in dp; falls back to a desktop-ish 1200dp. */
@Composable
fun windowWidthDp(): Dp {
    val size = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    if (size.width <= 0) return 1200.dp
    return with(density) { size.width.toDp() }
}

/**
 * Max height for a list inside a dialog (Q3): the dialog hugs
 * content, grows to 90% of the window height, then the list
 * scrolls with title/actions pinned outside it. The cap leaves
 * room for that pinned chrome (~140dp) inside the 90%.
 */
@Composable
fun dialogListMaxHeight(
    fraction: Float = 0.9f,
    min: Dp = 200.dp,
    max: Dp = 880.dp
): Dp = dialogListMaxHeightFor(windowHeightDp(), fraction)
    .coerceIn(min, max)

/**
 * Max height for scrolling dialog content (info sheets, confirms):
 * the dialog hugs below this, buttons stay pinned outside the scroll.
 */
@Composable
fun dialogContentMaxHeight(
    fraction: Float = 0.9f,
    min: Dp = 240.dp,
    max: Dp = 920.dp
): Dp = dialogListMaxHeightFor(windowHeightDp(), fraction)
    .coerceIn(min, max)

/** Pure form of [dialogListMaxHeight] for tests: hug to 90% of
 *  the window, minus pinned title/action chrome. */
fun dialogListMaxHeightFor(windowHeight: Dp, fraction: Float = 0.9f): Dp =
    minOf(windowHeight * fraction, windowHeight * 0.9f - 140.dp)
        .coerceIn(200.dp, 880.dp)

/** Total dialog height cap: 90% of the window (Q3). */
fun dialogMaxHeightFor(windowHeight: Dp): Dp = windowHeight * 0.9f
