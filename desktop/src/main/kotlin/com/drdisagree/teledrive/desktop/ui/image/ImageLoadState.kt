package com.drdisagree.teledrive.desktop.ui.image

/**
 * The image viewer's loading lifecycle as one explicit state machine
 * (2.1.6 image/archives verdict: "Loading picture…" stuck forever on
 * pictures that loaded before, bare double spinners elsewhere).
 *
 * The rule the machine enforces: a load is always either shown,
 * honestly failed with a retry door, or still loading against a
 * bounded deadline — there is no transition that leaves it loading
 * forever. A sharpening decode over an already-shown bitmap is not a
 * loading state at all; the picture stays up.
 */
sealed interface ImageLoadState {

    /** Nothing shown yet; [deadlineMs] bounds how long this may last. */
    data class Loading(val startedMs: Long, val deadlineMs: Long) : ImageLoadState

    /** A bitmap (or vector/GIF frame) is on screen. Terminal until switch. */
    data object Shown : ImageLoadState

    /** The load ended without a picture; [reason] is plain words. */
    data class Failed(val reason: String) : ImageLoadState

    val isLoading: Boolean get() = this is Loading
    val canRetry: Boolean get() = this is Failed

    /** Decode/extraction succeeded. */
    fun onSuccess(): ImageLoadState = Shown

    /** Decode/extraction failed (or returned nothing usable). */
    fun onFailure(reason: String): ImageLoadState =
        if (this is Shown) this else Failed(reason)

    /**
     * Clock tick: a load past its deadline fails honestly instead of
     * spinning forever. Shown/Failed never move on a tick.
     */
    fun onTick(nowMs: Long): ImageLoadState = when (this) {
        is Loading ->
            if (nowMs - startedMs >= deadlineMs) {
                Failed("This picture did not finish loading")
            } else {
                this
            }
        else -> this
    }

    /** The retry door: only a failed load restarts, with a fresh deadline. */
    fun onRetry(nowMs: Long, deadlineMs: Long = DEFAULT_DEADLINE_MS): ImageLoadState =
        if (this is Failed) Loading(nowMs, deadlineMs) else this

    companion object {
        /** First decode bound: past this, name the failure (never infinite). */
        const val DEFAULT_DEADLINE_MS: Long = 15_000L

        fun start(nowMs: Long, deadlineMs: Long = DEFAULT_DEADLINE_MS): ImageLoadState =
            Loading(nowMs, deadlineMs)
    }
}

/**
 * The safe area an image fits into: the viewport minus the chrome
 * that overlays it (header on top, toolbar + filmstrip below). One
 * fit rule everywhere (Gallery and in-archive alike): the whole
 * image inside this area, centred in it, chrome never covering it.
 * Pure math, pinned by tests.
 */
data class ImageSafeArea(
    val width: Float,
    val height: Float,
    /** How far the safe area's centre sits below the viewport centre. */
    val centreShiftY: Float
) {
    companion object {
        fun of(
            viewportWidth: Float,
            viewportHeight: Float,
            topChromePx: Float,
            bottomChromePx: Float
        ): ImageSafeArea {
            val top = topChromePx.coerceAtLeast(0f)
            val bottom = bottomChromePx.coerceAtLeast(0f)
            // Never let chrome reserves eat the picture entirely on a
            // short window: at least 40% of the height stays picture.
            val height = (viewportHeight - top - bottom)
                .coerceAtLeast(viewportHeight * 0.4f)
                .coerceAtLeast(1f)
            val usedTop = top.coerceAtMost((viewportHeight - height).coerceAtLeast(0f))
            val centreY = usedTop + height / 2f
            return ImageSafeArea(
                width = viewportWidth.coerceAtLeast(1f),
                height = height,
                centreShiftY = centreY - viewportHeight / 2f
            )
        }
    }
}

/**
 * Displayed size of an image under [transform] inside [safe]: the
 * rotated natural size at fit scale times the mode/zoom factor.
 * At the fit base (FIT, zoom 1) this is always wholly inside [safe]
 * for portrait, landscape, tiny and huge images alike.
 */
fun ImageTransformState.displayedSize(
    safe: ImageSafeArea,
    imageWidth: Int,
    imageHeight: Int
): Pair<Float, Float> {
    val (rw, rh) = rotatedDims(imageWidth, imageHeight)
    val effective = fitScale(safe.width, safe.height, imageWidth, imageHeight) *
        totalScale(safe.width, safe.height, imageWidth, imageHeight)
    return rw * effective to rh * effective
}
