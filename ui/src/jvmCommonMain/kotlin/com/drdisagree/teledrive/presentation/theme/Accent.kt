package com.drdisagree.teledrive.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.max
import kotlin.math.min
import com.drdisagree.teledrive.domain.model.AccentLevel
import kotlin.math.pow

/**
 * Accent colour support (spec Part 11.2): the user's chosen colour (a
 * preset, a custom pick, or the Windows accent) drives the scheme's
 * primary family; everything else in the scheme stays as designed.
 */
fun ColorScheme.withAccent(seed: Color, dark: Boolean): ColorScheme {
    val onSeed = if (seed.relativeLuminance() > 0.35f) Color.Black else Color.White
    val container = if (dark) lerp(seed, Color.Black, 0.55f) else lerp(seed, Color.White, 0.78f)
    val onContainer = if (dark) lerp(seed, Color.White, 0.72f) else lerp(seed, Color.Black, 0.7f)
    val secondarySeed = lerp(seed, Color(0xFF808080), 0.45f)
    return copy(
        primary = seed,
        onPrimary = onSeed,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        inversePrimary = if (dark) lerp(seed, Color.Black, 0.3f) else lerp(seed, Color.White, 0.6f),
        secondary = secondarySeed,
        onSecondary = if (secondarySeed.relativeLuminance() > 0.35f) Color.Black else Color.White,
        secondaryContainer = if (dark) {
            lerp(secondarySeed, Color.Black, 0.5f)
        } else {
            lerp(secondarySeed, Color.White, 0.75f)
        },
        onSecondaryContainer = if (dark) {
            lerp(secondarySeed, Color.White, 0.7f)
        } else {
            lerp(secondarySeed, Color.Black, 0.68f)
        },
        tertiary = seed.rotateHue(40f),
        onTertiary = if (seed.rotateHue(40f).relativeLuminance() > 0.35f) {
            Color.Black
        } else {
            Color.White
        }
    )
}

/** WCAG-style relative luminance of an sRGB colour, 0 (black) to 1 (white). */
fun Color.relativeLuminance(): Float {
    fun channel(c: Float): Float =
        if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    return 0.2126f * channel(red) + 0.7152f * channel(green) + 0.0722f * channel(blue)
}

/** Rotates a colour's hue by [degrees] in HSL space, keeping saturation and lightness. */
fun Color.rotateHue(degrees: Float): Color {
    val r = red
    val g = green
    val b = blue
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val lightness = (maxC + minC) / 2f
    if (maxC == minC) return this
    val delta = maxC - minC
    val saturation = if (lightness > 0.5f) delta / (2f - maxC - minC) else delta / (maxC + minC)
    var hue = when (maxC) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    if (hue < 0f) hue += 360f
    hue = (hue + degrees) % 360f
    if (hue < 0f) hue += 360f

    val c = (1f - kotlin.math.abs(2f * lightness - 1f)) * saturation
    val x = c * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
    val m = lightness - c / 2f
    val (nr, ng, nb) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (nr + m).coerceIn(0f, 1f),
        green = (ng + m).coerceIn(0f, 1f),
        blue = (nb + m).coerceIn(0f, 1f),
        alpha = alpha
    )
}

/**
 * The operating system's accent colour as ARGB, when the platform has
 * one the app may read (Windows). Null elsewhere — the follow-system
 * accent option then simply has no effect.
 */
expect fun systemAccentColorArgb(): Int?

/** Accent intensity: LIGHT softens toward the surface, DEEP deepens. */
fun Color.atAccentLevel(level: AccentLevel, dark: Boolean): Color = when (level) {
    AccentLevel.MEDIUM -> this
    AccentLevel.LIGHT -> lerp(this, if (dark) Color.White else Color.White, 0.28f)
    AccentLevel.DEEP -> lerp(this, Color.Black, if (dark) 0.12f else 0.22f)
}
