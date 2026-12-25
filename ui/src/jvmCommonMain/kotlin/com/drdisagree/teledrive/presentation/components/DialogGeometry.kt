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
 * Max height for a list inside a dialog: [fraction] of the window,
 * clamped to [[min], [max]] so short windows keep a usable list and
 * tall windows do not grow a dialog past readability. Below the cap
 * the list hugs its items — no empty band under the last row.
 */
@Composable
fun dialogListMaxHeight(
    fraction: Float = 0.62f,
    min: Dp = 220.dp,
    max: Dp = 720.dp
): Dp = (windowHeightDp() * fraction).coerceIn(min, max)

/**
 * Max height for scrolling dialog content (info sheets, confirms):
 * the dialog hugs below this, buttons stay pinned outside the scroll.
 */
@Composable
fun dialogContentMaxHeight(
    fraction: Float = 0.72f,
    min: Dp = 280.dp,
    max: Dp = 760.dp
): Dp = (windowHeightDp() * fraction).coerceIn(min, max)

/** Pure form of [dialogListMaxHeight] for tests. */
fun dialogListMaxHeightFor(windowHeight: Dp, fraction: Float = 0.62f): Dp =
    (windowHeight * fraction).coerceIn(220.dp, 720.dp)
