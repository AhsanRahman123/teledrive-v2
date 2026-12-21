package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
 * Player glyph with its contrasting halo (2.1.11 theming):
 * the exact chosen icon colour on top, offset copies in the
 * halo pole behind it. Readability on bright and dark scenes
 * comes from this edge, never from flipping the panel pole —
 * white icons on a Light panel and black icons on a Dark
 * panel stay exactly as chosen and still read. Layout size
 * is the glyph's own; the halo draws inside it.
 */
@Composable
internal fun ChromeIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color = Color.Unspecified,
    halo: Color = LocalChromeHalo.current,
    modifier: Modifier = Modifier
) {
    Box {
        for ((dx, dy) in HALO_OFFSETS) {
            Icon(
                imageVector = imageVector,
                contentDescription = null,
                tint = halo,
                modifier = modifier.offset(x = dx.dp, y = dy.dp)
            )
        }
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier
        )
    }
}

private val HALO_OFFSETS = listOf(
    -1 to 0, 1 to 0, 0 to -1, 0 to 1,
    -1 to -1, 1 to -1, -1 to 1, 1 to 1
)

/** Halo colour for the player chrome subtree (2.1.11). */
internal val LocalChromeHalo = compositionLocalOf { Color.Transparent }

/**
 * Slider thumb with its accent edge (guardian F3): a same-pole
 * accent (white thumb on a Light panel, black on Dark) reads
 * by the contrasting ring, exactly like a glyph reads by its
 * halo. Used by every player slider: video/audio seek, volume,
 * mini, effects.
 */
@Composable
internal fun ChromeSliderThumb(accent: Color, edge: Color) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .background(accent, CircleShape)
            .border(2.dp, edge, CircleShape)
    )
}

/**
 * Slider track: exact fill fraction, accent fill with the
 * same contrasting edge so the filled part reads on a
 * same-pole panel; the unfilled part is neutral foreground.
 */
@Composable
internal fun ChromeSliderTrack(
    fraction: Float,
    accent: Color,
    edge: Color,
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
                    .border(1.dp, edge, RoundedCornerShape(2.dp))
            )
        }
    }
}
