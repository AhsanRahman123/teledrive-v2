package com.drdisagree.teledrive.desktop.documents

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** How a page is fitted into the viewport (spec Part 8.2 zoom suite). */
enum class PdfFitMode { PAGE, WIDTH, HEIGHT, CONTENT, ACTUAL, CUSTOM }

/**
 * Pure layout math for the document viewer (spec Part 8.4: tile rendering and
 * continuous layout keep high-zoom cost proportional to the screen).
 */
object PdfGeometry {

    /** Zoom limits, relative to the fit scale. */
    const val MIN_ZOOM = 0.25f
    const val MAX_ZOOM = 8f

    fun clampZoom(zoom: Float): Float = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)

    /**
     * The percent the toolbar shows for [scale] (device px per point):
     * 100% is actual size ([dpiScale]), and a higher percent always
     * means a bigger page — scale and percent move together, never
     * against each other (2.1.1 field test: 725% must be huge).
     */
    fun zoomPercent(scale: Float, dpiScale: Float): Int =
        // Round, never truncate (2.1.16 field test): a scale
        // minted for exactly 120% read back as 119% in Float,
        // so the readout lied and the next zoom-in step
        // computed 120 again and applied nothing.
        if (dpiScale <= 0f) {
            100
        } else {
            kotlin.math.round(scale / dpiScale * 100f)
                .toInt().coerceAtLeast(1)
        }

    /** The scale for a toolbar [percent]; inverse of [zoomPercent]. */
    fun scaleForPercent(percent: Int, dpiScale: Float): Float =
        dpiScale * percent.coerceAtLeast(1) / 100f

    /** Displayed page size in px at [scale]: strictly grows with scale. */
    fun displaySize(pageW: Float, pageH: Float, scale: Float): Pair<Int, Int> =
        Pair(
            (pageW * scale).toInt().coerceAtLeast(1),
            (pageH * scale).toInt().coerceAtLeast(1)
        )

    /**
     * Scale (device px per point) fitting a page of [pageW]x[pageH] points
     * into a viewport of [viewW]x[viewH] px.
     *
     *  - PAGE: whole page visible — min(vw/pw, vh/ph)
     *  - WIDTH: vw/pw
     *  - HEIGHT: vh/ph
     *  - CONTENT: treated as WIDTH. There is no content-box API in the bound
     *    PDFium surface (no bound call returns a page's text/image bounding
     *    box), so the viewer cannot fit to content honestly; WIDTH is the
     *    closest non-lying approximation and is what the UI labels it as.
     *  - ACTUAL: 1 point = [dpiScale] device px (caller passes e.g. 96/72
     *    for a 96 dpi screen at 100% UI scale).
     *  - CUSTOM: the caller's own zoom applies on top of a 1:1 base, so the
     *    fit scale itself is [dpiScale].
     */
    fun fitScale(
        mode: PdfFitMode,
        pageW: Float,
        pageH: Float,
        viewW: Float,
        viewH: Float,
        dpiScale: Float = 1f
    ): Float {
        if (pageW <= 0f || pageH <= 0f || viewW <= 0f || viewH <= 0f) return dpiScale
        return when (mode) {
            PdfFitMode.PAGE -> min(viewW / pageW, viewH / pageH)
            PdfFitMode.WIDTH, PdfFitMode.CONTENT -> viewW / pageW
            PdfFitMode.HEIGHT -> viewH / pageH
            PdfFitMode.ACTUAL, PdfFitMode.CUSTOM -> dpiScale
        }
    }

    /** Top offset (px) of each page in a continuous vertical layout. */
    fun pageTops(heightsPx: List<Float>, spacingPx: Float): List<Float> {
        val tops = ArrayList<Float>(heightsPx.size)
        var y = 0f
        for (height in heightsPx) {
            tops += y
            y += height + spacingPx
        }
        return tops
    }

    /** Total height (px) of a continuous layout, without trailing spacing. */
    fun totalHeight(heightsPx: List<Float>, spacingPx: Float): Float {
        if (heightsPx.isEmpty()) return 0f
        val tops = pageTops(heightsPx, spacingPx)
        return tops.last() + heightsPx.last()
    }

    /** The page visible at [offset] px in a continuous layout. */
    fun pageAtOffset(tops: List<Float>, heightsPx: List<Float>, offset: Float): Int {
        if (tops.isEmpty()) return 0
        if (offset <= 0f) return 0
        for (i in tops.indices) {
            if (offset < tops[i] + heightsPx[i]) return i
        }
        return tops.lastIndex
    }

    /** One tile of a tiled page render, in page-bitmap pixels. */
    data class PdfTile(val x: Int, val y: Int, val w: Int, val h: Int)

    /** The full tile grid covering a [pixelW]x[pixelH] page bitmap. */
    fun tilesFor(pixelW: Int, pixelH: Int, tileSize: Int = 1024): List<PdfTile> {
        if (pixelW <= 0 || pixelH <= 0 || tileSize <= 0) return emptyList()
        val cols = ceil(pixelW.toDouble() / tileSize).toInt()
        val rows = ceil(pixelH.toDouble() / tileSize).toInt()
        val tiles = ArrayList<PdfTile>(cols * rows)
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val x = col * tileSize
                val y = row * tileSize
                tiles += PdfTile(
                    x = x,
                    y = y,
                    w = min(tileSize, pixelW - x),
                    h = min(tileSize, pixelH - y)
                )
            }
        }
        return tiles
    }

    /** True when a single bitmap would exceed the safe single-render caps. */
    fun needsTiles(
        pixelW: Int,
        pixelH: Int,
        maxDimension: Int = 4096,
        maxPixels: Int = 8_388_608
    ): Boolean {
        if (pixelW <= 0 || pixelH <= 0) return false
        if (pixelW > maxDimension || pixelH > maxDimension) return true
        return pixelW.toLong() * pixelH.toLong() > maxPixels.toLong()
    }
}
