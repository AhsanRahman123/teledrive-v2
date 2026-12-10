package com.drdisagree.teledrive.presentation.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.drdisagree.teledrive.domain.model.ResolvedTheme

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TeleDriveTheme(
    darkTheme: Boolean = systemDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    TeleDriveTheme(
        resolvedTheme = if (darkTheme) ResolvedTheme.DARK else ResolvedTheme.LIGHT,
        dynamicColor = dynamicColor,
        content = content
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TeleDriveTheme(
    resolvedTheme: ResolvedTheme,
    dynamicColor: Boolean,
    accentColorArgb: Int = 0,
    followSystemAccent: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = resolvedTheme != ResolvedTheme.LIGHT
    var colorScheme = platformColorScheme(darkTheme, dynamicColor) ?: when (resolvedTheme) {
        ResolvedTheme.LIGHT -> BlueLightColorScheme
        ResolvedTheme.DARK -> BlueDarkColorScheme
        ResolvedTheme.DARK_GRAY -> GrayDarkColorScheme
    }

    // Part 11.2 accent: an explicit custom colour wins; otherwise the
    // followed system accent (Windows) applies. Either re-derives the
    // scheme's primary family from the chosen colour.
    val systemAccent = if (followSystemAccent && accentColorArgb == 0) {
        remember { systemAccentColorArgb() }
    } else {
        null
    }
    val accentArgb = if (accentColorArgb != 0) accentColorArgb else systemAccent
    if (accentArgb != null && accentArgb != 0) {
        colorScheme = colorScheme.withAccent(Color(accentArgb), darkTheme)
    }

    PlatformThemeSideEffects(darkTheme)

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = TeleDriveTypography,
        shapes = TeleDriveShapes,
        content = content
    )
}
