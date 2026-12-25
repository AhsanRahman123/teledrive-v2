package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * The audio face's one colour-token set, ported from Android's
 * `PlayerTokens` (2.1.5): every control colour on the face
 * resolves through here and no composable picks its own
 * colour. Accent is cover-derived when the adapt-to-artwork
 * preference is on and the song has art (restored 2.1.19:
 * the flat theme-orange controls were the regression);
 * otherwise the chosen Player look / theme primary, exact.
 * Glass elements (the side arrows) use Android's alphas:
 * surface 0.58, disc +0.12, with an opposite edge so the shape
 * reads on any scene. The lyrics/queue panel and the stage
 * share the opaque `surfaceContainerLow` (Android
 * `sheetContainer` / `stageBackground`); text never sits on
 * artwork or alpha. Accent text and the glyph on the accent
 * disc pass Android's contrast guard (WCAG 4.5:1), so even a
 * hostile theme primary cannot produce unreadable controls —
 * the accent itself stays primary, only text/glyph duty is
 * walked to a readable colour. Pinned by AudioPlayerColourTest.
 */
internal data class AudioPlayerTokens(
    val darkTheme: Boolean,
    /** Neutral panel foreground: all text. */
    val content: Color,
    /** Exact chosen icon colour. */
    val icon: Color,
    /** Inactive glyphs: icon colour at reduced alpha. */
    val iconMuted: Color,
    /** Contrasting halo around glyphs. */
    val halo: Color,
    val secondary: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    /** Contrasting edge around accent fills (F3 same-pole). */
    val accentEdge: Color,
    val accentText: Color,
    val activeSurface: Color,
    val seekTrack: Color,
    val seekThumb: Color,
    val surface: Color,
    val discSurface: Color,
    val border: Color,
    val sheetContainer: Color,
    val stageBackground: Color,
    val divider: Color
) {
    companion object {
        fun from(
            scheme: ColorScheme,
            chrome: com.drdisagree.teledrive.domain.model
                .PlayerChromeTokens? = null,
            coverAverage: Color? = null,
            adaptToArtwork: Boolean = false
        ): AudioPlayerTokens {
            val dark = scheme.surface.luminance() < 0.5f
            // 2.1.11: the song face follows the same independent
            // Player look as video — theme decides the panel,
            // backing the alpha, icon colour is exact, text is
            // neutral, accent is the chosen tint (never fixed
            // app primary when a look is chosen). Without chrome
            // tokens (tests, previews) the app scheme drives the
            // face as before.
            val content = chrome?.let { Color(it.textArgb) }
                ?: scheme.onSurface
            val icon = chrome?.let { Color(it.tintArgb) }
                ?: scheme.onSurface
            val sheet0 = chrome?.let {
                composite(
                    Color(it.backingArgb).copy(alpha = it.backingAlpha),
                    scheme.surfaceContainerLow
                )
            } ?: scheme.surfaceContainerLow
            val sheet = sheet0
            // Cover accent (2.1.19 restore): the artwork's own
            // colour drives disc/seek/active states, walked to
            // a readable strength on the panel. Text/content
            // colours never change per song.
            val accent = if (adaptToArtwork && coverAverage != null) {
                guarded(coverAverage, sheet)
            } else {
                chrome?.let { Color(it.accentArgb) }
                    ?: scheme.primary
            }
            val coverAccent = adaptToArtwork && coverAverage != null
            val glassBase = chrome?.let { Color(it.backingArgb) }
                ?: if (dark) Color.Black else Color.White
            return AudioPlayerTokens(
                darkTheme = dark,
                content = content,
                icon = icon,
                iconMuted = icon.copy(alpha = 0.65f),
                halo = chrome?.let {
                    Color(it.haloArgb).copy(alpha = it.haloAlpha)
                } ?: Color.Transparent,
                secondary = content.copy(alpha = 0.85f),
                muted = if (chrome != null) {
                    content.copy(alpha = 0.65f)
                } else {
                    scheme.onSurfaceVariant
                },
                accent = accent,
                onAccent = if (coverAccent) {
                    // Pole with the higher contrast on the
                    // cover accent, then the guard.
                    val lum = accent.luminance()
                    guarded(
                        if ((lum + 0.05f) / 0.05f >
                            1.05f / (lum + 0.05f)
                        ) {
                            Color.Black
                        } else {
                            Color.White
                        },
                        accent
                    )
                } else {
                    chrome?.let { Color(it.onAccentArgb) }
                        ?: guarded(scheme.onPrimary, accent)
                },
                accentEdge = if (coverAccent) {
                    val lum = accent.luminance()
                    guarded(
                        if ((lum + 0.05f) / 0.05f >
                            1.05f / (lum + 0.05f)
                        ) {
                            Color.Black
                        } else {
                            Color.White
                        },
                        accent
                    )
                } else {
                    chrome?.let { Color(it.accentEdgeArgb) }
                        ?: guarded(scheme.onPrimary, accent)
                },
                accentText = guarded(accent, sheet),
                activeSurface = accent.copy(alpha = 0.92f),
                seekTrack = content.copy(alpha = 0.35f),
                seekThumb = accent,
                surface = glassBase.copy(alpha = 0.58f),
                discSurface = glassBase.copy(alpha = 0.70f),
                border = content.copy(alpha = 0.45f),
                sheetContainer = sheet,
                stageBackground = sheet,
                divider = if (chrome != null) {
                    content.copy(alpha = 0.25f)
                } else {
                    scheme.outlineVariant
                }
            )
        }

        /**
         * Android's `guardedGlyphColor`: [color] walked toward
         * black or white — whichever side [background] is not
         * on — until it keeps 4.5:1 on the background. Colours
         * that already pass return unchanged.
         */
        fun guarded(color: Color, background: Color): Color {
            if (CoverColour.contrastRatio(color, background) >= MIN_CONTRAST) {
                return color
            }
            val target = if (background.luminance() > 0.5f) {
                Color.Black
            } else {
                Color.White
            }
            // A glyph colour on the wrong side entirely (white on
            // a bright accent) walks the long way through grey;
            // starting from the better pole keeps it clean.
            val start = if (
                CoverColour.contrastRatio(target, background) >
                CoverColour.contrastRatio(color, background)
            ) {
                blend(color, target, 0.5f)
            } else {
                color
            }
            var fraction = 0f
            while (fraction <= 1f) {
                val adjusted = blend(start, target, fraction)
                if (CoverColour.contrastRatio(adjusted, background) >=
                    MIN_CONTRAST
                ) {
                    return adjusted
                }
                fraction += 0.05f
            }
            return target
        }

        /** [foreground] with its alpha composited over [background]. */
        fun composite(foreground: Color, background: Color): Color {
            val alpha = foreground.alpha
            return Color(
                red = foreground.red * alpha +
                    background.red * (1f - alpha),
                green = foreground.green * alpha +
                    background.green * (1f - alpha),
                blue = foreground.blue * alpha +
                    background.blue * (1f - alpha),
                alpha = 1f
            )
        }

        private fun blend(from: Color, to: Color, fraction: Float): Color =
            Color(
                red = from.red + (to.red - from.red) * fraction,
                green = from.green + (to.green - from.green) * fraction,
                blue = from.blue + (to.blue - from.blue) * fraction,
                alpha = 1f
            )

        private const val MIN_CONTRAST = 4.5f
    }
}
