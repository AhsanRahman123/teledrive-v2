package com.drdisagree.teledrive.desktop.ui.image

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * How large a bitmap the viewer decodes for the current zoom — the PC
 * answer to the phone's tiled zoom (Telephoto decodes tiles at the
 * current zoom, so a photo stays sharp without holding it whole).
 *
 * Before this, the shown image was always decoded bounded to 2048 px on
 * the long edge, so zooming a 6000 px PNG/WebP past fit stretched a
 * 2048 px bitmap and edges went soft (field-test problem 7, "not
 * showing me the full resolution"). Now the bound follows the zoom: at
 * fit it is about screen size, at 100% it is the natural size, and past
 * 100% it stays at natural size — full resolution, never an upscale
 * decode. Two hard caps keep an 8 GB machine safe: no edge over
 * [MAX_DECODE_EDGE] and no bitmap over [MAX_DECODE_PIXELS] pixels
 * (32 MP ≈ 128 MB transient worst case, held by the one shown image
 * only, outside the capped Coil memory cache, released on switch/exit).
 *
 * Bounds are bucketed so a wheel zoom re-decodes a handful of times,
 * not per notch, and the viewer only ever raises the bound within one
 * image (zooming back out keeps the sharp bitmap, no re-decode flash).
 */
object ImageDecodePlan {

    const val MAX_DECODE_EDGE: Int = 8192
    const val MAX_DECODE_PIXELS: Long = 32L * 1024 * 1024

    private val BUCKETS = intArrayOf(
        1024, 1600, 2048, 2560, 3072, 4096, 5120, 6144, 8192
    )

    /**
     * Long-edge decode bound for [zoomPercent] (100 = one image pixel
     * per screen pixel) on a viewport whose long edge is
     * [viewportLongEdge] px. Natural size may be unknown (header not
     * read yet); then the bound grows with zoom from the viewport size.
     */
    fun boundFor(
        viewportLongEdge: Int,
        zoomPercent: Int,
        naturalWidth: Int?,
        naturalHeight: Int?
    ): Int {
        val viewport = max(viewportLongEdge, 1)
        val zoom = max(zoomPercent, 1)
        if (naturalWidth == null || naturalHeight == null ||
            naturalWidth <= 0 || naturalHeight <= 0
        ) {
            val needed = ceil(viewport * max(1f, zoom / 100f)).toInt()
            return bucketUp(needed).coerceAtMost(MAX_DECODE_EDGE)
        }
        val naturalLong = max(naturalWidth, naturalHeight)
        val naturalShort = min(naturalWidth, naturalHeight)
        // Displayed long edge at this zoom; decoding past the natural
        // size adds nothing, decoding below the displayed size blurs.
        val displayedLong = naturalLong.toLong() * zoom / 100L
        var needed = max(viewport.toLong(), displayedLong)
            .coerceAtMost(naturalLong.toLong())
        // Pixel cap: scale the bound down so width*height stays inside
        // the budget at the image's own aspect ratio.
        val pixelsAtNeeded = needed * needed * naturalShort / naturalLong
        if (pixelsAtNeeded > MAX_DECODE_PIXELS) {
            val scale = sqrt(
                MAX_DECODE_PIXELS.toDouble() * naturalLong /
                    (needed.toDouble() * needed * naturalShort)
            )
            needed = (needed * scale).toLong()
        }
        needed = needed.coerceAtMost(MAX_DECODE_EDGE.toLong())
        // At/above 100% the promise is full resolution: return the exact
        // capped natural bound, not a bucket below it.
        if (zoom >= 100) return needed.toInt().coerceAtLeast(1)
        return bucketUp(needed.toInt())
            .coerceAtMost(max(naturalLong, 1))
            .coerceAtMost(MAX_DECODE_EDGE)
    }

    private fun bucketUp(needed: Int): Int =
        BUCKETS.firstOrNull { it >= needed } ?: MAX_DECODE_EDGE
}
