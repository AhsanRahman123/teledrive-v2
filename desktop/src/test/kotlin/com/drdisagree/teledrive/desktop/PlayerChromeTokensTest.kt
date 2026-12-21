package com.drdisagree.teledrive.desktop

import com.drdisagree.teledrive.domain.model.ARGB_BLACK
import com.drdisagree.teledrive.domain.model.ARGB_WHITE
import com.drdisagree.teledrive.domain.model.PlayerBackingStrength
import com.drdisagree.teledrive.domain.model.PlayerIconColor
import com.drdisagree.teledrive.domain.model.PlayerTheme
import com.drdisagree.teledrive.domain.model.argbContrastRatio
import com.drdisagree.teledrive.domain.model.compositeArgbOver
import com.drdisagree.teledrive.domain.model.playerChromeTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Player look matrix (2.1.11): 4 themes x 11 icon choices
 * (Theme/Black/White + 8 swatches) x 2 backings x bright/dark
 * scene. Controls are independent: theme decides the panel
 * pole only, backing the alpha only, icon colour is exact,
 * text is neutral, accent is the chosen tint. Changing the
 * icon colour must not change panel pole/alpha; changing
 * backing must not change tint; changing theme must not
 * change a chosen tint. (2.1.10 flipped the panel pole for
 * tint contrast — Light showed a black panel for most
 * colours and Transparent was unpredictable.)
 */
class PlayerChromeTokensTest {

    private val swatches = listOf(
        0xFFFFC107L, 0xFFFF5722L, 0xFFE91E63L, 0xFF9C27B0L,
        0xFF2196F3L, 0xFF00BCD4L, 0xFF4CAF50L, 0xFFFFEB3BL
    )

    /** The 11 icon choices as (iconColor, customArgb). */
    private val iconChoices: List<Pair<PlayerIconColor, Long?>> =
        listOf(
            PlayerIconColor.THEME_DEFAULT to null,
            PlayerIconColor.BLACK to null,
            PlayerIconColor.WHITE to null
        ) + swatches.map { PlayerIconColor.THEME_DEFAULT to it }

    private fun expectedPanel(
        theme: PlayerTheme, appDark: Boolean
    ): Long = when (theme) {
        PlayerTheme.DARK -> ARGB_BLACK
        PlayerTheme.LIGHT -> ARGB_WHITE
        PlayerTheme.AUTO, PlayerTheme.TRANSPARENT ->
            if (appDark) ARGB_BLACK else ARGB_WHITE
    }

    private fun expectedAlpha(
        theme: PlayerTheme, backing: PlayerBackingStrength
    ): Float = when (theme) {
        PlayerTheme.TRANSPARENT ->
            if (backing == PlayerBackingStrength.STRONG) 0.25f else 0.12f
        else ->
            if (backing == PlayerBackingStrength.STRONG) 0.92f else 0.85f
    }

    @Test
    fun `token table - every cell independent and exact`() {
        var cells = 0
        for (theme in PlayerTheme.entries) {
            for (appDark in listOf(true, false)) {
                for (backing in PlayerBackingStrength.entries) {
                    val panel = expectedPanel(theme, appDark)
                    val text =
                        if (panel == ARGB_BLACK) ARGB_WHITE else ARGB_BLACK
                    for ((icon, custom) in iconChoices) {
                        val tokens = playerChromeTokens(
                            theme, icon, custom, backing, appDark
                        )
                        val where = "$theme/$icon/$custom/$backing/$appDark"
                        // Theme = panel pole only, never flipped.
                        assertEquals(where, panel, tokens.backingArgb)
                        // Backing = fixed alpha only.
                        assertEquals(
                            where,
                            expectedAlpha(theme, backing),
                            tokens.backingAlpha, 0.0001f
                        )
                        assertFalse(where, tokens.backingAdjusted)
                        assertFalse(where, tokens.tintSubstituted)
                        // Icon colour exact.
                        val expectedTint = custom ?: when (icon) {
                            PlayerIconColor.BLACK -> ARGB_BLACK
                            PlayerIconColor.WHITE -> ARGB_WHITE
                            PlayerIconColor.THEME_DEFAULT -> text
                        }
                        assertEquals(where, expectedTint, tokens.tintArgb)
                        // Text neutral panel foreground.
                        assertEquals(where, text, tokens.textArgb)
                        // Accent = chosen tint, panel fg for Theme.
                        val themeDefault = custom == null &&
                            icon == PlayerIconColor.THEME_DEFAULT
                        assertEquals(
                            where,
                            if (themeDefault) text else expectedTint,
                            tokens.accentArgb
                        )
                        // On-accent readable.
                        assertTrue(
                            "$where onAccent",
                            argbContrastRatio(
                                tokens.onAccentArgb, tokens.accentArgb
                            ) >= 4.5
                        )
                        // Halo contrasts the tint.
                        assertTrue(
                            "$where halo",
                            tokens.haloArgb == ARGB_BLACK ||
                                tokens.haloArgb == ARGB_WHITE
                        )
                        assertEquals(
                            where,
                            if (backing == PlayerBackingStrength.STRONG) {
                                0.95f
                            } else {
                                0.9f
                            },
                            tokens.haloAlpha, 0.0001f
                        )
                        // Scrim only for Transparent.
                        if (theme == PlayerTheme.TRANSPARENT) {
                            assertEquals(where, panel, tokens.scrimArgb)
                            assertTrue(where, tokens.scrimAlpha > 0f)
                        } else {
                            assertEquals(where, 0f, tokens.scrimAlpha, 0f)
                        }
                        cells++
                    }
                }
            }
        }
        // 4 themes x 2 app themes x 2 backings x 11 choices.
        assertEquals(176, cells)
    }

    @Test
    fun `changing one control never rewrites another`() {
        for (theme in PlayerTheme.entries) {
            for (appDark in listOf(true, false)) {
                // Icon colour change: panel pole/alpha fixed.
                val panels = iconChoices.map { (icon, custom) ->
                    val t = playerChromeTokens(
                        theme, icon, custom,
                        PlayerBackingStrength.SOFT, appDark
                    )
                    t.backingArgb to t.backingAlpha
                }.toSet()
                assertEquals("$theme/$appDark panel", 1, panels.size)
                // Backing change: tint fixed.
                for ((icon, custom) in iconChoices) {
                    val soft = playerChromeTokens(
                        theme, icon, custom,
                        PlayerBackingStrength.SOFT, appDark
                    )
                    val strong = playerChromeTokens(
                        theme, icon, custom,
                        PlayerBackingStrength.STRONG, appDark
                    )
                    assertEquals(soft.tintArgb, strong.tintArgb)
                    assertTrue(strong.backingAlpha > soft.backingAlpha)
                }
            }
        }
        // Theme change: a chosen tint is fixed.
        for ((icon, custom) in iconChoices.drop(1)) {
            val tints = PlayerTheme.entries.map { theme ->
                playerChromeTokens(
                    theme, icon, custom,
                    PlayerBackingStrength.SOFT, appDark = true
                ).tintArgb
            }.toSet()
            assertEquals("$icon/$custom tint", 1, tints.size)
        }
    }

    @Test
    fun `every cell readable on bright and dark scenes`() {
        for (theme in PlayerTheme.entries) {
            for (appDark in listOf(true, false)) {
                for (backing in PlayerBackingStrength.entries) {
                    for ((icon, custom) in iconChoices) {
                        val tokens = playerChromeTokens(
                            theme, icon, custom, backing, appDark
                        )
                        val where = "$theme/$icon/$custom/$backing/$appDark"
                        for (scene in listOf(ARGB_WHITE, ARGB_BLACK)) {
                            // Panel (+ scrim) composited on scene.
                            val panelSurface =
                                ((tokens.backingAlpha * 255).toLong()
                                    shl 24) or
                                    (tokens.backingArgb and 0xFFFFFFL)
                            var behind =
                                compositeArgbOver(panelSurface, scene)
                            if (tokens.scrimAlpha > 0f) {
                                val scrimSurface =
                                    ((tokens.scrimAlpha * 255).toLong()
                                        shl 24) or
                                        (tokens.scrimArgb and 0xFFFFFFL)
                                behind =
                                    compositeArgbOver(scrimSurface, behind)
                            }
                            // Neutral text reads on the panel.
                            val textRatio = argbContrastRatio(
                                tokens.textArgb, behind
                            )
                            assertTrue(
                                "$where text scene=$scene ratio=$textRatio",
                                textRatio >= 3.0
                            )
                            // Glyph reads via tint or its halo edge.
                            val haloEdge = compositeArgbOver(
                                ((tokens.haloAlpha * 255).toLong()
                                    shl 24) or
                                    (tokens.haloArgb and 0xFFFFFFL),
                                behind
                            )
                            val glyphRatio = maxOf(
                                argbContrastRatio(tokens.tintArgb, behind),
                                argbContrastRatio(haloEdge, behind)
                            )
                            assertTrue(
                                "$where glyph scene=$scene ratio=$glyphRatio",
                                glyphRatio >= 3.0
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `light white and dark black stay chosen with halo`() {
        val lightWhite = playerChromeTokens(
            PlayerTheme.LIGHT, PlayerIconColor.WHITE, null,
            PlayerBackingStrength.SOFT, appDark = true
        )
        assertEquals(ARGB_WHITE, lightWhite.backingArgb)
        assertEquals(ARGB_WHITE, lightWhite.tintArgb)
        assertEquals(ARGB_BLACK, lightWhite.textArgb)
        assertEquals(ARGB_BLACK, lightWhite.haloArgb)

        val darkBlack = playerChromeTokens(
            PlayerTheme.DARK, PlayerIconColor.BLACK, null,
            PlayerBackingStrength.STRONG, appDark = false
        )
        assertEquals(ARGB_BLACK, darkBlack.backingArgb)
        assertEquals(ARGB_BLACK, darkBlack.tintArgb)
        assertEquals(ARGB_WHITE, darkBlack.textArgb)
        assertEquals(ARGB_WHITE, darkBlack.haloArgb)

        val transparentAmber = playerChromeTokens(
            PlayerTheme.TRANSPARENT, PlayerIconColor.THEME_DEFAULT,
            0xFFFFC107L, PlayerBackingStrength.SOFT, appDark = false
        )
        // Transparent stays transparent: white pole at 0.12,
        // amber icons exact, black neutral text.
        assertEquals(ARGB_WHITE, transparentAmber.backingArgb)
        assertEquals(0.12f, transparentAmber.backingAlpha, 0.0001f)
        assertEquals(0xFFFFC107L, transparentAmber.tintArgb)
        assertEquals(0xFFFFC107L, transparentAmber.accentArgb)
        assertEquals(ARGB_BLACK, transparentAmber.textArgb)
    }
}
