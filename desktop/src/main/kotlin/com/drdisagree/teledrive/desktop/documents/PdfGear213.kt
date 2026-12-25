package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Auto-scroll speeds (PDFGear-style menu, 2.1.13). */
enum class PdfAutoScrollSpeed(val label: String, val pxPerSecond: Float) {
    SLOW("Slow", 45f),
    NORMAL("Normal", 95f),
    FAST("Fast", 190f),
    VERY_FAST("Very fast", 380f)
}

/** Layout choices as the reader sees them (PDFGear wording). */
enum class PdfLayoutChoice(val label: String) {
    SINGLE("Single"),
    DOUBLE("Double"),
    CONTINUOUS("Continuous"),
    DOUBLE_CONTINUOUS("Double + Continuous"),
    BOOK("Book")
}

data class PdfCropPx(val x: Int, val y: Int, val w: Int, val h: Int)

/**
 * Pure logic for the 2.1.13 PDFGear-style viewer round: zoom
 * presets/slider, auto-scroll, screenshot crop, layout mapping,
 * tile priority and the compact-chrome geometry. Kept free of
 * Compose and PDFium so every rule is host-tested
 * (PdfGear213Test); PdfViewer only wires it to state.
 */
object PdfGear213 {

    val ZOOM_PRESETS = listOf(25, 50, 75, 100, 125, 150, 200, 300, 400, 600)
    const val ZOOM_SLIDER_MIN = 10
    const val ZOOM_SLIDER_MAX = 800
    const val SCREENSHOT_MAX_DIMENSION = 8192
    const val SCREENSHOT_MAX_PIXELS = 33_554_432L

    /** Log-scale slider position for a zoom [percent]. */
    fun zoomSliderFraction(percent: Int): Float {
        val clamped = percent.coerceIn(ZOOM_SLIDER_MIN, ZOOM_SLIDER_MAX)
        val span = ln(ZOOM_SLIDER_MAX.toDouble()) -
            ln(ZOOM_SLIDER_MIN.toDouble())
        return ((ln(clamped.toDouble()) -
            ln(ZOOM_SLIDER_MIN.toDouble())) / span).toFloat()
            .coerceIn(0f, 1f)
    }

    /** Zoom percent for a log-scale slider [fraction] (0..1). */
    fun zoomPercentForSlider(fraction: Float): Int {
        val span = ln(ZOOM_SLIDER_MAX.toDouble()) -
            ln(ZOOM_SLIDER_MIN.toDouble())
        val value = exp(
            ln(ZOOM_SLIDER_MIN.toDouble()) +
                fraction.coerceIn(0f, 1f) * span
        )
        return value.roundToInt()
            .coerceIn(ZOOM_SLIDER_MIN, ZOOM_SLIDER_MAX)
    }

    fun autoScrollStepPx(
        speed: PdfAutoScrollSpeed,
        frameMs: Float
    ): Float = if (frameMs <= 0f) {
        0f
    } else {
        speed.pxPerSecond * frameMs / 1000f
    }

    fun autoScrollAtEnd(scrollY: Float, maxScrollY: Float): Boolean =
        maxScrollY <= 0f || scrollY >= maxScrollY - 0.5f

    /** Normalised, page-clamped screenshot rect (fractions). */
    fun clampScreenshotRect(rect: PdfRectF): PdfRectF = PdfRectF(
        left = min(rect.left, rect.right).coerceIn(0f, 1f),
        top = min(rect.top, rect.bottom).coerceIn(0f, 1f),
        right = max(rect.left, rect.right).coerceIn(0f, 1f),
        bottom = max(rect.top, rect.bottom).coerceIn(0f, 1f)
    )

    /** A click-sized rect is not a screenshot. */
    fun isUsableScreenshotRect(rect: PdfRectF): Boolean {
        val clamped = clampScreenshotRect(rect)
        return clamped.width >= 0.005f && clamped.height >= 0.005f
    }

    /** Crop pixels for [rect] inside a [pixelW]x[pixelH] render. */
    fun screenshotCropPx(
        rect: PdfRectF,
        pixelW: Int,
        pixelH: Int
    ): PdfCropPx {
        val clamped = clampScreenshotRect(rect)
        val x = (clamped.left * pixelW).toInt()
            .coerceIn(0, (pixelW - 1).coerceAtLeast(0))
        val y = (clamped.top * pixelH).toInt()
            .coerceIn(0, (pixelH - 1).coerceAtLeast(0))
        val w = (clamped.width * pixelW).roundToInt()
            .coerceIn(1, (pixelW - x).coerceAtLeast(1))
        val h = (clamped.height * pixelH).roundToInt()
            .coerceIn(1, (pixelH - y).coerceAtLeast(1))
        return PdfCropPx(x, y, w, h)
    }

    /**
     * Render scale for a screenshot: at least 200% equivalent so
     * a fit-zoom crop is sharp, never below the current zoom,
     * capped so a huge page cannot mint an unbounded bitmap.
     */
    fun screenshotRenderScale(
        currentScale: Float,
        dpiScale: Float,
        pageWidthPoints: Float,
        pageHeightPoints: Float
    ): Float {
        var scale = max(currentScale, dpiScale * 2f)
        if (pageWidthPoints > 0f && pageHeightPoints > 0f) {
            val byDimension = min(
                SCREENSHOT_MAX_DIMENSION / pageWidthPoints,
                SCREENSHOT_MAX_DIMENSION / pageHeightPoints
            )
            val byPixels = kotlin.math.sqrt(
                SCREENSHOT_MAX_PIXELS.toDouble() /
                    (pageWidthPoints.toDouble() * pageHeightPoints)
            ).toFloat()
            scale = min(scale, min(byDimension, byPixels))
        }
        return scale.coerceAtLeast(0.05f)
    }

    /**
     * Single zoom truth (2026-12-24): a fit mode OR an absolute
     * custom zoom, never their product. Any saved/restored pair
     * with fit != CUSTOM normalises zoom to 1, so reopening can
     * never show a percent nobody chose (fit x stale zoom).
     */
    fun normalizedZoom(fitMode: PdfFitMode, zoom: Float): Float =
        if (fitMode == PdfFitMode.CUSTOM) {
            zoom.coerceIn(0.05f, PdfGeometry.MAX_ZOOM)
        } else {
            1f
        }

    /**
     * Percent to display, or null while it is not yet knowable
     * (viewport unmeasured / page size unknown): showing the
     * zero-viewport derivation was the 57 -> 152 -> 190 stepping
     * on reopen. CUSTOM percent is knowable without a viewport.
     */
    fun displayPercent(
        fitMode: PdfFitMode,
        zoom: Float,
        scale: Float,
        dpiScale: Float,
        viewportKnown: Boolean,
        pageSizeKnown: Boolean
    ): Int? = when {
        fitMode == PdfFitMode.CUSTOM ->
            // Round like PdfGeometry.zoomPercent: 1.2f * 100
            // truncates to 119 in Float (2.1.16 field test).
            (normalizedZoom(fitMode, zoom) * 100f)
                .roundToInt().coerceAtLeast(1)
        fitMode == PdfFitMode.ACTUAL -> 100
        viewportKnown && pageSizeKnown ->
            PdfGeometry.zoomPercent(scale, dpiScale)
        else -> null
    }

    /** Exactly one layout segment is lit: the enum itself. */
    fun layoutSegmentSelected(
        current: PdfLayoutChoice,
        segment: PdfLayoutChoice
    ): Boolean = current == segment

    fun layoutChoice(
        continuous: Boolean,
        spreadMode: PdfSpreadMode,
        continuousDouble: Boolean
    ): PdfLayoutChoice = when {
        continuous && continuousDouble ->
            PdfLayoutChoice.DOUBLE_CONTINUOUS
        continuous -> PdfLayoutChoice.CONTINUOUS
        spreadMode == PdfSpreadMode.FACING -> PdfLayoutChoice.DOUBLE
        spreadMode == PdfSpreadMode.BOOK -> PdfLayoutChoice.BOOK
        else -> PdfLayoutChoice.SINGLE
    }

    /** (continuous, spreadMode, continuousDouble) for [choice]. */
    fun layoutStateFor(
        choice: PdfLayoutChoice
    ): Triple<Boolean, PdfSpreadMode, Boolean> = when (choice) {
        PdfLayoutChoice.SINGLE ->
            Triple(false, PdfSpreadMode.SINGLE, false)
        PdfLayoutChoice.DOUBLE ->
            Triple(false, PdfSpreadMode.FACING, false)
        PdfLayoutChoice.CONTINUOUS ->
            Triple(true, PdfSpreadMode.SINGLE, false)
        PdfLayoutChoice.DOUBLE_CONTINUOUS ->
            Triple(true, PdfSpreadMode.FACING, true)
        PdfLayoutChoice.BOOK ->
            Triple(false, PdfSpreadMode.BOOK, false)
    }

    /**
     * Visible tiles render centre-first: the part of the page
     * the reader is looking at sharpens before the corners
     * (2.1.13 speed audit — tile order was grid order, so at
     * 400-600% the top-left corner landed first).
     */
    fun tilesCentreFirst(
        tiles: List<PdfGeometry.PdfTile>,
        pixelW: Int,
        pixelH: Int
    ): List<PdfGeometry.PdfTile> {
        val centreX = pixelW / 2f
        val centreY = pixelH / 2f
        return tiles.sortedBy { tile ->
            val dx = tile.x + tile.w / 2f - centreX
            val dy = tile.y + tile.h / 2f - centreY
            dx * dx + dy * dy
        }
    }

    /**
     * Tiles to render when the visible set is momentarily empty
     * after a zoom (bounds not yet re-reported): only the centre
     * tiles, never the whole grid. At 600% the old fallback
     * launched every tile of the page (35+ renders) ahead of
     * the part on screen (2.1.13 speed audit). Exact visible
     * tiles follow as soon as bounds report.
     */
    /** Centre-first around the VIEWPORT centre in page px. */
    fun tilesCentreFirst(
        tiles: List<PdfGeometry.PdfTile>,
        centreX: Float,
        centreY: Float
    ): List<PdfGeometry.PdfTile> = tiles.sortedBy { tile ->
        val dx = tile.x + tile.w / 2f - centreX
        val dy = tile.y + tile.h / 2f - centreY
        dx * dx + dy * dy
    }

    /**
     * Tiles intersecting the viewport rect in page px, plus a
     * one-tile prefetch ring around them. This derived set —
     * never a stale remembered HashSet — is what completeness /
     * underlay retire is judged against (2026-12-24 blank/ghost).
     * Rect may extend beyond the page (page partly offscreen).
     */
    fun viewportTiles(
        tiles: List<PdfGeometry.PdfTile>,
        viewLeft: Float,
        viewTop: Float,
        viewRight: Float,
        viewBottom: Float,
        ring: Boolean = true
    ): Set<PdfGeometry.PdfTile> {
        val hit = tiles.filter { tile ->
            tile.x + tile.w > viewLeft && tile.x < viewRight &&
                tile.y + tile.h > viewTop && tile.y < viewBottom
        }.toSet()
        if (!ring || hit.isEmpty()) return hit
        val expanded = hit.toMutableSet()
        for (tile in tiles) {
            if (tile in hit) continue
            val touches = hit.any { h ->
                tile.x <= h.x + h.w && h.x <= tile.x + tile.w &&
                    tile.y <= h.y + h.h && h.y <= tile.y + tile.h
            }
            if (touches) expanded += tile
        }
        return expanded
    }

    fun visibleFallbackTiles(
        tiles: List<PdfGeometry.PdfTile>,
        pixelW: Int,
        pixelH: Int,
        maxTiles: Int = 9
    ): List<PdfGeometry.PdfTile> =
        tilesCentreFirst(tiles, pixelW, pixelH).take(maxTiles)

    /**
     * First paint never waits: the 24 ms debounce exists to
     * drop superseded zoom steps, and it only applies when an
     * underlay is already on screen covering the wait. A page
     * with nothing drawn renders immediately (2.1.13).
     */
    fun tileRenderDelayMs(hasUnderlay: Boolean): Long =
        if (hasUnderlay) 24L else 0L

    // ---- compact chrome geometry (2.1.18) ----
    // His 2.1.17 screenshot: header + sibling tabs + toolbar +
    // a duplicated bottom page/zoom bar left the page about
    // half the window height. The chrome is now the preview
    // header plus ONE compact toolbar row; sibling tabs are
    // collapsed until asked for and the bottom duplicate is
    // gone (first/last page and the zoom slider live in the
    // toolbar More menu). These heights are the contract the
    // render test measures at 1920x1080.
    const val PREVIEW_HEADER_HEIGHT_DP = 64
    const val COMPACT_TOOLBAR_HEIGHT_DP = 44
    const val SIBLING_TABS_HEIGHT_DP = 48
    const val DOCUMENTS_TOGGLE_WIDTH_DP = 136

    /**
     * Fraction of the window height left for reading with the
     * compact chrome. At 1080dp (1920x1080 at 100%) and at
     * 720dp (the same screen at 150% scaling) the collapsed
     * chrome keeps reading at or above 85%.
     */
    fun pdfReadingFraction(
        windowHeightDp: Int,
        siblingTabsOpen: Boolean
    ): Float {
        if (windowHeightDp <= 0) return 0f
        val chrome = PREVIEW_HEADER_HEIGHT_DP +
            COMPACT_TOOLBAR_HEIGHT_DP +
            if (siblingTabsOpen) SIBLING_TABS_HEIGHT_DP else 0
        return (windowHeightDp - chrome).toFloat() /
            windowHeightDp
    }
}
