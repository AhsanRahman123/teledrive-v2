package com.drdisagree.teledrive.presentation.components

import androidx.compose.ui.graphics.Color
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Adaptive layout tokens and geometry (layout slice, order 8;
 * claude-answers-remaining Q3 + methods section 6).
 *
 * One truth for every grid: breakpoints are taken from the PANE
 * width (BoxWithConstraints around the grid), never the window —
 * in split view the window includes the sidebar and the other
 * pane, which made Files compute 8 columns for a 600dp pane
 * (63dp tiles). Grids render with GridCells.Adaptive(minTile);
 * the keyboard column count is the same arithmetic Adaptive
 * performs, so visual and keyboard columns cannot drift apart
 * (Gallery keyboard previously used the saved count while the
 * grid used the floored count).
 *
 * Zoom: the saved gridSize is a zoom step around the surface's
 * default density, not a fixed column count. Zooming in raises
 * the minimum tile, zooming out lowers it. The old width floor
 * overrode the choice, so at 1920dp gridSize 2..8 all rendered
 * 8 columns — zoom-in was dead. On a compact pane (<600dp) the
 * chosen count wins exactly, so phone layouts do not move.
 */

enum class PaneSizeClass { COMPACT, MEDIUM, EXPANDED, LARGE, EXTRA_LARGE }

fun paneSizeClass(paneWidthDp: Int): PaneSizeClass = when {
    paneWidthDp < 600 -> PaneSizeClass.COMPACT
    paneWidthDp < 840 -> PaneSizeClass.MEDIUM
    paneWidthDp < 1200 -> PaneSizeClass.EXPANDED
    paneWidthDp < 1600 -> PaneSizeClass.LARGE
    else -> PaneSizeClass.EXTRA_LARGE
}

/** GridCells.Adaptive minimum cell by pane size class (Q3). */
fun adaptiveBaseMinTileDp(paneWidthDp: Int): Int = when (paneSizeClass(paneWidthDp)) {
    PaneSizeClass.COMPACT -> 120
    PaneSizeClass.MEDIUM, PaneSizeClass.EXPANDED -> 160
    PaneSizeClass.LARGE, PaneSizeClass.EXTRA_LARGE -> 200
}

/**
 * Minimum tile for GridCells.Adaptive on a pane of [paneWidthDp].
 * [gridSize] is the user's zoom step, [defaultGridSize] the
 * surface default it is relative to (Files/Collection 3,
 * Gallery media 6, Albums 5). Unknown width (first frame before
 * measure) returns the medium base so no giant-tile frame paints.
 */
fun adaptiveGridMinTileDp(
    paneWidthDp: Int,
    gridSize: Int,
    defaultGridSize: Int = 3,
    spacingDp: Int = 10,
    paddingDp: Int = 24
): Float {
    if (paneWidthDp <= 0) return 160f
    val chosen = gridSize.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)
    val reference = defaultGridSize.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)
    val zoomed = adaptiveBaseMinTileDp(paneWidthDp) * reference.toFloat() / chosen
    if (paneWidthDp < 600) {
        // Compact: chosen count wins exactly (phone choice).
        val chosenTile =
            (paneWidthDp - paddingDp - (chosen - 1) * spacingDp).toFloat() / chosen
        // -1dp: at the exact boundary float rounding made
        // Adaptive drop a column (360dp pane rendered 2 of 3).
        return min(zoomed, chosenTile - 1f).coerceAtLeast(24f)
    }
    return zoomed.coerceIn(96f, 320f)
}

/**
 * Column count GridCells.Adaptive produces for [minTileDp] —
 * the keyboard/one-truth twin of the rendered grid. Leftover
 * width is distributed into the cells by Adaptive, so it is
 * always smaller than one cell (no empty right band).
 */
fun adaptiveGridColumns(
    paneWidthDp: Int,
    minTileDp: Float,
    spacingDp: Int = 10,
    paddingDp: Int = 24
): Int {
    if (paneWidthDp <= 0) return 1
    val available = paneWidthDp - paddingDp
    return max(1, floor((available + spacingDp) / (minTileDp + spacingDp)).toInt())
}

/** Max content widths (Q3): forms/settings, reading, dialogs. */
object LayoutMaxWidth {
    const val FORM_DP = 640
    const val SETTINGS_DP = 640
    const val READING_DP = 720
    const val DIALOG_MIN_DP = 280
    const val DIALOG_MAX_DP = 560

    /** Home column cap scales with the pane instead of a fixed
     *  1100dp leaving 410dp empty on each side at 1920dp. */
    fun homeDp(paneWidthDp: Int): Int = when (paneSizeClass(paneWidthDp)) {
        PaneSizeClass.EXTRA_LARGE -> 1400
        PaneSizeClass.LARGE -> 1200
        else -> 1100
    }
}

/** Spacing scale (Q3). Screens pick from these, no literals. */
object LayoutSpacing {
    const val XS = 4
    const val S = 8
    const val M = 12
    const val L = 16
    const val XL = 24
    const val XXL = 32
}

/** Pointer/touch targets (Q3, WCAG 2.5.8): never below 24dp. */
object LayoutTargets {
    const val TOUCH_DP = 48
    const val DESKTOP_POINTER_DP = 40
    const val MINIMUM_DP = 24
}

/** Contrast floors (Q3, WCAG 1.4.3 / 1.4.11). */
object LayoutContrast {
    const val TEXT = 4.5
    const val LARGE_TEXT_AND_BOUNDARIES = 3.0
}

/** WCAG contrast ratio between two colours, 1.0..21.0. */
fun contrastRatio(foreground: Color, background: Color): Double {
    fun luminance(c: Color): Double {
        fun channel(v: Float): Double {
            val s = v.toDouble()
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(c.red) + 0.7152 * channel(c.green) +
            0.0722 * channel(c.blue)
    }
    val a = luminance(foreground)
    val b = luminance(background)
    return (max(a, b) + 0.05) / (min(a, b) + 0.05)
}
