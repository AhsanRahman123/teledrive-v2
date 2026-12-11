package com.drdisagree.teledrive.desktop.media.player

import kotlin.math.log2
import kotlin.math.min

/**
 * The old app's picture-size presets, restored whole and in its order:
 * Best fit, Fit screen, Fill, the fixed aspect ratios, and Center.
 * Each preset is a pure function of (stage size, video size, user zoom)
 * mapped onto libmpv's aspect-override / panscan / video-zoom trio, so
 * the same entry produces the same picture for every video.
 */
internal enum class VideoScalePreset(
    val label: String,
    /** Picture-box aspect (width / height) for the fixed-ratio entries. */
    val aspectRatio: Double? = null
) {
    BEST_FIT("Best fit"),
    FIT_SCREEN("Fit screen"),
    FILL("Fill"),
    RATIO_16_9("16:9", 16.0 / 9.0),
    RATIO_4_3("4:3", 4.0 / 3.0),
    RATIO_16_10("16:10", 16.0 / 10.0),
    RATIO_2_1("2:1", 2.0),
    RATIO_2_21("2.21:1", 2.21),
    RATIO_2_35("2.35:1", 2.35),
    RATIO_2_39("2.39:1", 2.39),
    RATIO_5_4("5:4", 5.0 / 4.0),

    /** The picture at the video's native size, centred. */
    CENTER("Center");

    fun next(): VideoScalePreset = entries[(ordinal + 1) % entries.size]
}

/** The three libmpv properties a preset resolves to. */
internal data class MpvScaleSettings(
    /** video-aspect-override: "-1" for the source's own aspect. */
    val aspectOverride: String,
    /** video-zoom: log2 scale, 0 = fitted size. */
    val zoomLog2: Double,
    /** panscan: 0 = letterbox, 1 = crop to fill. */
    val panscan: Double
)

internal fun mpvScaleSettings(
    preset: VideoScalePreset,
    stageWidth: Int,
    stageHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
    userZoom: Double = 1.0
): MpvScaleSettings {
    val userZoomLog2 = log2(userZoom.coerceIn(0.25, 4.0))
    return when (preset) {
        VideoScalePreset.BEST_FIT ->
            MpvScaleSettings("-1", userZoomLog2, 0.0)
        VideoScalePreset.FIT_SCREEN ->
            MpvScaleSettings("-1", userZoomLog2, 1.0)
        VideoScalePreset.FILL -> {
            val stageAspect = if (stageWidth > 0 && stageHeight > 0) {
                stageWidth.toDouble() / stageHeight.toDouble()
            } else {
                -1.0
            }
            MpvScaleSettings(stageAspect.toString(), userZoomLog2, 0.0)
        }
        VideoScalePreset.CENTER -> {
            // mpv fits the picture by fitScale; native size is that
            // fit divided back out. Unknown sizes stay at fit.
            val fitScale = if (stageWidth > 0 && stageHeight > 0 &&
                videoWidth > 0 && videoHeight > 0
            ) {
                min(
                    stageWidth.toDouble() / videoWidth.toDouble(),
                    stageHeight.toDouble() / videoHeight.toDouble()
                )
            } else {
                1.0
            }
            val centerZoomLog2 = if (fitScale > 0.0) log2(1.0 / fitScale) else 0.0
            MpvScaleSettings("-1", centerZoomLog2 + userZoomLog2, 0.0)
        }
        else -> MpvScaleSettings(
            preset.label,
            userZoomLog2,
            0.0
        )
    }
}
