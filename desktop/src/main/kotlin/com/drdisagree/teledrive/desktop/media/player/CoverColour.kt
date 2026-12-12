package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.min

/**
 * Cover-adaptive player colours (audit item 166): the dominant colour
 * of the cover art, made safe to sit behind the player's text.
 *
 * Dominant, not average: pixels vote in coarse colour buckets weighted
 * by saturation, so a red cover with a white border reads red instead
 * of muddy pink-grey. The winning bucket's own average is the colour.
 */
internal object CoverColour {

    /** The cover's dominant colour, or null when the bytes are not an image. */
    fun dominant(bytes: ByteArray?): Color? {
        if (bytes == null) return null
        val image = runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }
            .getOrNull() ?: return null
        // bucket -> [weight, rSum, gSum, bSum, count]
        val buckets = HashMap<Int, DoubleArray>()
        val stepX = (image.width / 32).coerceAtLeast(1)
        val stepY = (image.height / 32).coerceAtLeast(1)
        var x = 0
        while (x < image.width) {
            var y = 0
            while (y < image.height) {
                val rgb = image.getRGB(x, y)
                val alpha = (rgb ushr 24) and 0xFF
                if (alpha >= 128) {
                    val r = (rgb shr 16) and 0xFF
                    val g = (rgb shr 8) and 0xFF
                    val b = rgb and 0xFF
                    val saturation = saturation(r, g, b)
                    // Grey/white/black pixels still vote, but a vivid
                    // colour outvotes a larger dull area.
                    val weight = 0.25 + saturation * 1.75
                    val key = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
                    val bucket = buckets.getOrPut(key) { DoubleArray(5) }
                    bucket[0] += weight
                    bucket[1] += r.toDouble()
                    bucket[2] += g.toDouble()
                    bucket[3] += b.toDouble()
                    bucket[4] += 1.0
                }
                y += stepY
            }
            x += stepX
        }
        val winner = buckets.values.maxByOrNull { it[0] } ?: return null
        val count = winner[4]
        return Color(
            (winner[1] / count).toInt().coerceIn(0, 255),
            (winner[2] / count).toInt().coerceIn(0, 255),
            (winner[3] / count).toInt().coerceIn(0, 255)
        )
    }

    /**
     * [cover] blended toward [surface] until text in [onSurface] keeps
     * readable contrast on it. The tint stays recognisably the cover's
     * colour; it just never gets to fight the words.
     */
    fun backgroundTint(cover: Color, surface: Color, onSurface: Color): Color {
        var fraction = 0.65f // album colour first; the contrast loop below only pulls it back as far as readable text requires (2.1.3 glassy direction)
        while (fraction > 0.05f) {
            val blended = blend(surface, cover, fraction)
            if (contrastRatio(blended, onSurface) >= MIN_CONTRAST) return blended
            fraction -= 0.05f
        }
        return surface
    }

    /** [cover] adjusted so it can carry text/accent duty on [surface]. */
    fun accent(cover: Color, surface: Color): Color {
        // Walk the cover colour toward black or white — whichever side
        // the surface is not on — until it reads clearly on the surface.
        val target = if (surface.luminance() > 0.5f) Color.Black else Color.White
        var fraction = 0f
        while (fraction <= 0.8f) {
            val adjusted = blend(cover, target, fraction)
            if (contrastRatio(adjusted, surface) >= MIN_CONTRAST) return adjusted
            fraction += 0.1f
        }
        return blend(cover, target, 0.8f)
    }

    internal fun contrastRatio(first: Color, second: Color): Float {
        val lighter = max(first.luminance(), second.luminance())
        val darker = min(first.luminance(), second.luminance())
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    private fun blend(from: Color, to: Color, fraction: Float): Color = Color(
        red = from.red + (to.red - from.red) * fraction,
        green = from.green + (to.green - from.green) * fraction,
        blue = from.blue + (to.blue - from.blue) * fraction,
        alpha = 1f
    )

    private fun saturation(r: Int, g: Int, b: Int): Double {
        val maxChannel = maxOf(r, g, b).toDouble()
        val minChannel = minOf(r, g, b).toDouble()
        return if (maxChannel == 0.0) 0.0 else (maxChannel - minChannel) / maxChannel
    }

    /** WCAG AA for large text / UI accents; body text sits on the surface end. */
    private const val MIN_CONTRAST = 3.0f
}
