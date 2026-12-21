package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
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
    tint: Color,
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
