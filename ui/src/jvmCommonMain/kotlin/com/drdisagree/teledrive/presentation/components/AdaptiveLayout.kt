package com.drdisagree.teledrive.presentation.components

import androidx.compose.ui.graphics.Color
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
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
 *
 * HOLD fixes (2.1.17 round): compact exactness is unconditional
 * (the old min(zoomed, chosenTile-1) added a column near
 * 560-599dp and a 24dp floor dropped columns at phone widths);
 * 600-900dp blends in log space from the exact-count tile to
 * the density tile, so 599->600dp changes neither columns nor
 * tile size (the old regime switch collapsed 13 columns to 5,
 * or made one 532dp tile); and the wide tile band [96, 320]dp
 * is enforced on the rendered tile, not only the Adaptive
 * minimum — leftover distribution otherwise rendered 411dp
 * tiles at 900dp. The band also bounds columns at wide panes
 * to floor((available+spacing)/(96+spacing)); zoom steps past
 * a band edge hold the tile at that edge instead of making
 * giant or unreadable tiles (field test 2.1.0 #24).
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
    // Tile width that renders exactly [chosen] columns. -1dp:
    // at the exact boundary float rounding made Adaptive drop
    // a column (360dp pane rendered 2 of 3).
    val exactMinTile =
        ((paneWidthDp - paddingDp - (chosen - 1) * spacingDp).toFloat() /
            chosen - 1f).coerceAtLeast(0.5f)
    if (paneWidthDp < 600) {
        // Compact: chosen count wins exactly (phone choice),
        // at every width and zoom step.
        return exactMinTile
    }
    val densityMinTile =
        (adaptiveBaseMinTileDp(paneWidthDp) * reference.toFloat() / chosen)
            .coerceIn(MIN_TILE_DP, MAX_TILE_DP)
    // 600-900dp: smoothstep blend (log space) from exact-count
    // to density, so crossing 600dp is not a cliff and the
    // 96dp tile floor phases in instead of collapsing columns.
    val t = ((paneWidthDp - 600) / 300f).coerceIn(0f, 1f)
    val blend = t * t * (3f - 2f * t)
    val blended = exp(
        (1f - blend) * ln(exactMinTile) + blend * ln(densityMinTile)
    )
    // Enforce the 320dp cap on the rendered tile: Adaptive
    // distributes leftover width into cells, so a 320dp
    // minimum alone still rendered 411dp tiles. Require enough
    // columns that the distributed tile fits the cap.
    val available = paneWidthDp - paddingDp
    val minColumnsForCap = ceil(
        (available + spacingDp).toFloat() / (MAX_TILE_DP + spacingDp)
    ).toInt().coerceAtLeast(1)
    val capMinTile =
        (available - (minColumnsForCap - 1) * spacingDp).toFloat() /
            minColumnsForCap - 0.5f
    return min(blended, capMinTile).coerceAtLeast(0.5f)
}

/** Rendered tile band at wide panes (see header). */
const val MIN_TILE_DP = 96f
const val MAX_TILE_DP = 320f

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
