package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.min

/**
 * The cover's one job on the audio face (Android `AudioStage`,
 * 2.1.5): a soft vertical gradient of the artwork's average
 * colour at low alpha — 0.16 in light theme, 0.32 in dark —
 * fading into the theme's stage surface. Nothing else derives
 * from the cover: the play disc, sliders, pills, icons and
 * lyric sweep are theme-coloured through [AudioPlayerTokens]
 * and do not change per song. The old dominant-colour pipeline
 * (65% blend, blurred full-bleed cover, cover-derived accent)
 * is deleted — four colour systems on one screen was the
 * "none of the colors match" verdict.
 */
internal object CoverColour {

    /**
     * The artwork's plain average colour, sampled on a grid of
     * at most 32x32 like Android's `averageColor`, or null when
     * the bytes are not an image. Average, not dominant: a red
     * cover with a white border tints pink-grey, quietly, which
     * is the point — the tint is a whisper over the theme
     * surface and text colours never change per song.
     */
    fun average(bytes: ByteArray?): Color? {
        if (bytes == null) return null
        val image = runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }
            .getOrNull() ?: return null
        val stepX = (image.width / 32).coerceAtLeast(1)
        val stepY = (image.height / 32).coerceAtLeast(1)
        var red = 0L
        var green = 0L
        var blue = 0L
        var count = 0L
        var x = 0
        while (x < image.width) {
            var y = 0
            while (y < image.height) {
                val rgb = image.getRGB(x, y)
                val alpha = (rgb ushr 24) and 0xFF
                if (alpha >= 128) {
                    red += (rgb shr 16) and 0xFF
                    green += (rgb shr 8) and 0xFF
                    blue += rgb and 0xFF
                    count++
                }
                y += stepY
            }
            x += stepX
        }
        if (count == 0L) return null
        return Color(
            (red / count).toInt().coerceIn(0, 255),
            (green / count).toInt().coerceIn(0, 255),
            (blue / count).toInt().coerceIn(0, 255)
        )
    }

    /** Android's stage tint alphas, exactly. */
    fun tintAlpha(darkTheme: Boolean): Float = if (darkTheme) 0.32f else 0.16f

    /** [average] at the stage tint alpha for the theme. */
    fun stageTint(average: Color, darkTheme: Boolean): Color =
        average.copy(alpha = tintAlpha(darkTheme))

    internal fun contrastRatio(first: Color, second: Color): Float {
        val lighter = max(first.luminance(), second.luminance())
        val darker = min(first.luminance(), second.luminance())
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}
