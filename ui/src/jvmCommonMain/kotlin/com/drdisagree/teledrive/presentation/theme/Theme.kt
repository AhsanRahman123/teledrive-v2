package com.drdisagree.teledrive.presentation.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import com.drdisagree.teledrive.domain.model.ResolvedTheme
import kotlinx.coroutines.delay

private const val SYSTEM_ACCENT_POLL_MS = 2_000L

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
    windowMaterial: com.drdisagree.teledrive.domain.model.WindowMaterial =
        com.drdisagree.teledrive.domain.model.WindowMaterial.NONE,
    content: @Composable () -> Unit
) {
    val darkTheme = resolvedTheme != ResolvedTheme.LIGHT
    var colorScheme = platformColorScheme(darkTheme, dynamicColor) ?: when (resolvedTheme) {
        ResolvedTheme.LIGHT -> BlueLightColorScheme
        ResolvedTheme.DARK -> BlueDarkColorScheme
        ResolvedTheme.DARK_GRAY -> GrayDarkColorScheme
    }

    // Part 11.2 accent: following the system accent (Windows) wins
    // while it is on; otherwise an explicit custom colour applies.
    // Either re-derives the scheme's primary family from the chosen
    // colour. The system accent is re-read while following, so
    // changing it in Windows Settings applies live (field test
    // problem 8: it was read once, and a previously picked preset
    // silently overrode the follow toggle forever).
    val systemAccentState = produceState<Int?>(
        initialValue = null,
        key1 = followSystemAccent
    ) {
        if (!followSystemAccent) {
            value = null
            return@produceState
        }
        while (true) {
            value = systemAccentColorArgb()
            delay(SYSTEM_ACCENT_POLL_MS)
        }
    }
    val systemAccent by systemAccentState
    val accentArgb = when {
        followSystemAccent && systemAccent != null -> systemAccent
        accentColorArgb != 0 -> accentColorArgb
        else -> systemAccent
    }
    if (accentArgb != null && accentArgb != 0) {
        colorScheme = colorScheme.withAccent(Color(accentArgb), darkTheme)
    }

    // Window material: the DWM backdrop can only show through
    // surfaces that are themselves translucent. Background and
    // containers carry alpha in Mica/Acrylic so every screen (each
    // paints the theme background) lets the backdrop through,
    // while text-bearing cards stay near-solid.
    val materialAlphas = com.drdisagree.teledrive.presentation
        .shellMaterialAlphas(windowMaterial)
    if (windowMaterial !=
        com.drdisagree.teledrive.domain.model.WindowMaterial.NONE
    ) {
        colorScheme = colorScheme.copy(
            background = colorScheme.background.copy(
                alpha = materialAlphas.content
            ),
            surface = colorScheme.surface.copy(
                alpha = materialAlphas.content
            ),
            surfaceContainerLowest = colorScheme.surfaceContainerLowest
                .copy(alpha = materialAlphas.container),
            surfaceContainerLow = colorScheme.surfaceContainerLow
                .copy(alpha = materialAlphas.container),
            surfaceContainer = colorScheme.surfaceContainer
                .copy(alpha = materialAlphas.container),
            surfaceContainerHigh = colorScheme.surfaceContainerHigh
                .copy(alpha = materialAlphas.container),
            surfaceContainerHighest = colorScheme.surfaceContainerHighest
                .copy(alpha = materialAlphas.container)
        )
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
