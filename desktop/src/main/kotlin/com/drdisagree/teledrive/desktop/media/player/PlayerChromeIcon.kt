package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * Player glyph, flat (2.1.12, his order): exactly one icon in
 * the exact chosen tint, no halo/edge copies behind it. The
 * [halo] parameter is kept so call sites compile unchanged and
 * is deliberately ignored. A same-pole tint (white on Light,
 * black on Dark) may therefore be invisible — that is his
 * chosen flat look; the tint is never clamped or flipped.
 */
@Composable
internal fun ChromeIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") halo: Color = LocalChromeHalo.current,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
    )
}

/** Kept for callers; flat chrome draws no halo (2.1.12). */
internal val LocalChromeHalo = compositionLocalOf { Color.Transparent }

/** Slider thumb: plain accent disc, no edge ring (2.1.12). */
@Composable
internal fun ChromeSliderThumb(
    accent: Color,
    @Suppress("UNUSED_PARAMETER") edge: Color
) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .background(accent, CircleShape)
    )
}

/** Slider track: plain accent fill, no edge border (2.1.12). */
@Composable
internal fun ChromeSliderTrack(
    fraction: Float,
    accent: Color,
    @Suppress("UNUSED_PARAMETER") edge: Color,
    trackColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .background(trackColor, RoundedCornerShape(2.dp))
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(4.dp)
                    .background(accent, RoundedCornerShape(2.dp))
            )
        }
    }
}
