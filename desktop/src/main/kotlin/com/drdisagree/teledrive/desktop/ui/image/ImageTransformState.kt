package com.drdisagree.teledrive.desktop.ui.image

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.max
import kotlin.math.min
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/** How the image is based into the viewport before the user's own zoom multiplier applies. */
enum class ImageFitMode {
    /** ImageGlass Auto Zoom (the default): 100% if smaller than the
     *  window, fit if larger. Never upscales a small image into blur. */
    AUTO,

    /** Whole image visible, letterboxed. */
    FIT,

    /** Image width matches the viewport width. */
    WIDTH,

    /** Image height matches the viewport height. */
    HEIGHT,

    /** Image covers the whole viewport, edges cropped. */
    FILL,

    /** One image pixel per screen pixel. */
    ACTUAL
}

/**
 * The image viewer's view transform: zoom (about the cursor), pan, quarter-turn
 * rotation and mirroring, as pure math with no Compose dependency so the geometry
 * is unit-testable.
 *
 * Rendering model (see ImageViewer): the image is laid out at [fitScale] against
 * the *rotated* natural size, rotation and flips are applied to that laid-out
 * image about its own centre, and this state's scale/translation are applied by
 * an outer layer about the viewport centre. Offsets are the image centre's
 * displacement from the viewport centre, in pixels; cursor positions passed to
 * [zoomAt] are likewise relative to the viewport centre. With the translation
 * outermost, the zoom-to-cursor rule `offset' = c - (c - offset) * ratio` holds
 * unchanged under rotation and flips.
 */
class ImageTransformState {

    var mode: ImageFitMode by mutableStateOf(ImageFitMode.AUTO)
        private set

    /** Zoom multiplier over the fit rendering; the mode factor multiplies this. */
    var zoom: Float by mutableFloatStateOf(1f)
        private set

    var offsetX: Float by mutableFloatStateOf(0f)
        private set

    var offsetY: Float by mutableFloatStateOf(0f)
        private set

    /** Clockwise quarter turns, 0..3. */
    var rotationQuarter: Int by mutableIntStateOf(0)
        private set

    var flippedHorizontally: Boolean by mutableStateOf(false)
        private set

    var flippedVertically: Boolean by mutableStateOf(false)
        private set

    val rotationDegrees: Float get() = rotationQuarter * 90f

    val isIdentity: Boolean
        get() = mode == ImageFitMode.AUTO && zoom == 1f && offsetX == 0f && offsetY == 0f &&
                rotationQuarter == 0 && !flippedHorizontally && !flippedVertically

    fun reset() {
        mode = ImageFitMode.AUTO
        zoom = 1f
        offsetX = 0f
        offsetY = 0f
        rotationQuarter = 0
        flippedHorizontally = false
        flippedVertically = false
    }

    /**
     * The one initial framing everywhere (2.1.6 verdict): whole
     * image visible and centred in the safe area — FIT, not AUTO's
     * no-upscale rule that left small pictures tiny in a sea of
     * empty space. Zoom/pan/rotate all start from this base, and
     * every reset door returns to it.
     */
    fun resetToFit() {
        mode = ImageFitMode.FIT
        zoom = 1f
        offsetX = 0f
        offsetY = 0f
        rotationQuarter = 0
        flippedHorizontally = false
        flippedVertically = false
    }

    /** True at the fit base: FIT mode, no user zoom, centred, unrotated. */
    val isFitBase: Boolean
        get() = mode == ImageFitMode.FIT && zoom == 1f &&
            offsetX == 0f && offsetY == 0f && rotationQuarter == 0 &&
            !flippedHorizontally && !flippedVertically

    /** Natural size after the quarter turns: odd turns swap width and height. */
    fun rotatedDims(imageWidth: Int, imageHeight: Int): Pair<Float, Float> =
        if (rotationQuarter % 2 == 1) {
            imageHeight.toFloat() to imageWidth.toFloat()
        } else {
            imageWidth.toFloat() to imageHeight.toFloat()
        }

    /** Scale that fits the rotated image inside the viewport (the layout scale). */
    fun fitScale(
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ): Float {
        val (rw, rh) = rotatedDims(imageWidth, imageHeight)
        if (rw <= 0f || rh <= 0f || viewportWidth <= 0f || viewportHeight <= 0f) return 1f
        return min(viewportWidth / rw, viewportHeight / rh)
    }

    private fun modeFactor(
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ): Float {
        val fit = fitScale(viewportWidth, viewportHeight, imageWidth, imageHeight)
        if (fit <= 0f) return 1f
        return when (mode) {
            // Auto: fit factor, but never above 100% (1/fit when fit>1).
            ImageFitMode.AUTO -> if (fit >= 1f) 1f / fit else 1f
            ImageFitMode.FIT -> 1f
            ImageFitMode.WIDTH -> {
                val (rw, _) = rotatedDims(imageWidth, imageHeight)
                if (rw <= 0f) 1f else (viewportWidth / rw) / fit
            }
            ImageFitMode.HEIGHT -> {
                val (_, rh) = rotatedDims(imageWidth, imageHeight)
                if (rh <= 0f) 1f else (viewportHeight / rh) / fit
            }
            ImageFitMode.FILL -> {
                val (rw, rh) = rotatedDims(imageWidth, imageHeight)
                if (rw <= 0f || rh <= 0f) {
                    1f
                } else {
                    max(viewportWidth / rw, viewportHeight / rh) / fit
                }
            }

            ImageFitMode.ACTUAL -> 1f / fit
        }
    }

    /** Total scale the outer layer applies over the fit-laid-out image. */
    fun totalScale(
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ): Float = modeFactor(viewportWidth, viewportHeight, imageWidth, imageHeight) * zoom

    /** Effective scale against natural pixels, as a percentage (100 = actual size). */
    fun zoomPercent(
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ): Int = (fitScale(viewportWidth, viewportHeight, imageWidth, imageHeight) *
            totalScale(viewportWidth, viewportHeight, imageWidth, imageHeight) * 100)
        .roundToInt()

    /**
     * Zoom by [factor], keeping the image point under the cursor still. Cursor
     * coordinates are relative to the viewport centre.
     */
    fun zoomAt(
        cursorX: Float,
        cursorY: Float,
        factor: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ) {
        if (factor <= 0f || factor == 1f) return
        val oldZoom = zoom
        val newZoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (newZoom == oldZoom) {
            clampOffsets(viewportWidth, viewportHeight, imageWidth, imageHeight)
            return
        }
        val ratio = newZoom / oldZoom
        offsetX = cursorX - (cursorX - offsetX) * ratio
        offsetY = cursorY - (cursorY - offsetY) * ratio
        zoom = newZoom
        clampOffsets(viewportWidth, viewportHeight, imageWidth, imageHeight)
    }

    /** Wheel zoom: [steps] is the scroll amount (sign = direction, may be fractional). */
    fun zoomByWheelSteps(
        steps: Float,
        cursorX: Float,
        cursorY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ) {
        val clamped = steps.coerceIn(-MAX_WHEEL_STEPS, MAX_WHEEL_STEPS)
        if (clamped == 0f) return
        zoomAt(
            cursorX, cursorY,
            WHEEL_BASE.pow(clamped),
            viewportWidth, viewportHeight, imageWidth, imageHeight
        )
    }

    fun zoomInCentre(
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ) = zoomAt(0f, 0f, BUTTON_STEP, viewportWidth, viewportHeight, imageWidth, imageHeight)

    fun zoomOutCentre(
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ) = zoomAt(0f, 0f, 1f / BUTTON_STEP, viewportWidth, viewportHeight, imageWidth, imageHeight)

    fun panBy(
        dx: Float,
        dy: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ) {
        offsetX += dx
        offsetY += dy
        clampOffsets(viewportWidth, viewportHeight, imageWidth, imageHeight)
    }


    /**
     * Zoom without knowing the image size yet (field-test problem 5):
     * the cursor rule needs no dimensions, only offset clamping does —
     * and that runs the moment dimensions land. Controls must never be
     * dead just because a header has not been read.
     */
    fun zoomAtOnly(cursorX: Float, cursorY: Float, factor: Float) {
        if (factor <= 0f || factor == 1f) return
        val oldZoom = zoom
        val newZoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (newZoom == oldZoom) return
        val ratio = newZoom / oldZoom
        offsetX = cursorX - (cursorX - offsetX) * ratio
        offsetY = cursorY - (cursorY - offsetY) * ratio
        zoom = newZoom
    }

    fun zoomStepCentre(factor: Float) = zoomAtOnly(0f, 0f, factor)

    /** Item 13 zoom bar: jump straight to [target] about the centre. */
    fun setZoomCentre(target: Float) {
        if (target <= 0f || zoom <= 0f) return
        zoomAtOnly(0f, 0f, target / zoom)
    }

    fun zoomWheelStepsOnly(steps: Float, cursorX: Float, cursorY: Float) {
        val clamped = steps.coerceIn(-MAX_WHEEL_STEPS, MAX_WHEEL_STEPS)
        if (clamped == 0f) return
        zoomAtOnly(cursorX, cursorY, WHEEL_BASE.pow(clamped))
    }

    fun panByOnly(dx: Float, dy: Float) {
        offsetX += dx
        offsetY += dy
    }

    /** Mode switch before dimensions arrive; framing applies when they do. */
    fun setModeOnly(newMode: ImageFitMode) {
        mode = newMode
        zoom = 1f
        offsetX = 0f
        offsetY = 0f
    }

    /** The image may never be dragged so far that an edge passes the viewport centre line. */
    fun clampOffsets(
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ) {
        val (rw, rh) = rotatedDims(imageWidth, imageHeight)
        val effective = fitScale(viewportWidth, viewportHeight, imageWidth, imageHeight) *
                totalScale(viewportWidth, viewportHeight, imageWidth, imageHeight)
        val maxX = max(0f, (rw * effective - viewportWidth) / 2f)
        val maxY = max(0f, (rh * effective - viewportHeight) / 2f)
        offsetX = offsetX.coerceIn(-maxX, maxX)
        offsetY = offsetY.coerceIn(-maxY, maxY)
    }

    /** Switching the base mode recentres: the mode alone defines the framing. */
    fun setMode(
        newMode: ImageFitMode,
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ) {
        mode = newMode
        zoom = 1f
        offsetX = 0f
        offsetY = 0f
        clampOffsets(viewportWidth, viewportHeight, imageWidth, imageHeight)
    }

    /** Rotation recentres (the framing axes change) but keeps the zoom level. */
    fun rotate(clockwise: Boolean) {
        rotationQuarter = (rotationQuarter + if (clockwise) 1 else 3) and 3
        offsetX = 0f
        offsetY = 0f
    }

    fun flipHorizontal() {
        flippedHorizontally = !flippedHorizontally
    }

    fun flipVertical() {
        flippedVertically = !flippedVertically
    }

    companion object {
        const val MIN_ZOOM = 0.1f
        const val MAX_ZOOM = 50f

        /**
         * Zoom-bar range (2.1.23 restore): the slider is a framing
         * control, 0.25x..8x about fit, logarithmic so fit sits
         * near the middle. Full-right must not jump to the 50x
         * extreme crop; deep zoom stays on wheel/buttons/keys
         * exactly as the known-good viewer had it.
         */
        const val ZOOM_BAR_MIN = 0.25f
        const val ZOOM_BAR_MAX = 8f

        /** Zoom-bar position 0..1 for [zoom]. */
        fun zoomBarFraction(zoom: Float): Float {
            val clamped = zoom.coerceIn(ZOOM_BAR_MIN, ZOOM_BAR_MAX)
            return ((ln(clamped) - ln(ZOOM_BAR_MIN)) /
                (ln(ZOOM_BAR_MAX) - ln(ZOOM_BAR_MIN))).toFloat()
                .coerceIn(0f, 1f)
        }

        /** Inverse of [zoomBarFraction]. */
        fun zoomForBarFraction(fraction: Float): Float {
            val f = fraction.coerceIn(0f, 1f)
            return kotlin.math.exp(
                ln(ZOOM_BAR_MIN) + f * (ln(ZOOM_BAR_MAX) - ln(ZOOM_BAR_MIN))
            ).coerceIn(ZOOM_BAR_MIN, ZOOM_BAR_MAX)
        }
        private const val BUTTON_STEP = 1.25f
        private const val WHEEL_BASE = 1.15f
        private const val MAX_WHEEL_STEPS = 6f
    }
}

/**
 * Neighbour prefetch plan, capped for an 8 GB PC: at most the two
 * adjacent images, thumbnails always, full decode only for a local
 * copy that is not huge, and decode bounded well below the old
 * full-size warm. Pure, pinned by tests.
 */
internal data class NeighbourPrefetch(val index: Int, val fullDecode: Boolean)

internal fun neighbourPrefetchPlan(
    currentIndex: Int,
    scopeSize: Int,
    localSizeBytes: (Int) -> Long?
): List<NeighbourPrefetch> {
    if (currentIndex < 0 || scopeSize <= 1) return emptyList()
    return listOf(currentIndex - 1, currentIndex + 1)
        .filter { it in 0 until scopeSize }
        .map { index ->
            val size = localSizeBytes(index)
            NeighbourPrefetch(
                index = index,
                fullDecode = size != null && size in 1..MAX_PREFETCH_BYTES
            )
        }
}

internal const val MAX_PREFETCH_BYTES: Long = 32L * 1024 * 1024
internal const val PREFETCH_DECODE_BOUND: Int = 1600
