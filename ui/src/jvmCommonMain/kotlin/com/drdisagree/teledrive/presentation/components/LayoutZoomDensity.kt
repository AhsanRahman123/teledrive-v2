package com.drdisagree.teledrive.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Per-layout zoom for List/Details rows: scales density inside
 * the scroll container only, so toolbars and menus keep their
 * size. Grid passes 1f (it zooms by column count instead).
 */
@Composable
fun LayoutZoomDensity(zoom: Float, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = base.density * zoom,
            fontScale = base.fontScale
        ),
        content = content
    )
}
