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
 * Player look matrix (2.1.10): Dark/Light/Auto/Transparent x
 * Theme/Black/White/custom — the exact chosen icon colour is
 * always the tint (Light+White used to stay black, Transparent
 * +Black stayed white), and it reads >= 3:1 over a bright
 * scene and a dark scene because the backing adapts.
 */
class PlayerChromeTokensTest {

    private val swatches = listOf(
        0xFFFFC107L, 0xFFFF5722L, 0xFFE91E63L, 0xFF9C27B0L,
        0xFF2196F3L, 0xFF00BCD4L, 0xFF4CAF50L, 0xFFFFEB3BL,
        0xFFE5484DL, 0xFF4F86F7L, 0xFF808080L
    )

    @Test
    fun `exact chosen tint in every mode and choice`() {
        for (theme in PlayerTheme.entries) {
            for (appDark in listOf(true, false)) {
                for (backing in PlayerBackingStrength.entries) {
                    val black = playerChromeTokens(
                        theme, PlayerIconColor.BLACK, null, backing, appDark
                    )
                    assertEquals("$theme black", ARGB_BLACK, black.tintArgb)
                    val white = playerChromeTokens(
                        theme, PlayerIconColor.WHITE, null, backing, appDark
                    )
                    assertEquals("$theme white", ARGB_WHITE, white.tintArgb)
                    for (custom in swatches) {
                        val tokens = playerChromeTokens(
                            theme, PlayerIconColor.THEME_DEFAULT,
                            custom, backing, appDark
                        )
                        assertEquals(
                            "$theme custom $custom", custom, tokens.tintArgb
                        )
                        assertFalse(tokens.tintSubstituted)
                    }
                }
            }
        }
    }

    @Test
    fun `every combination reads on bright and dark scenes`() {
        val customs = listOf<Long?>(null) + swatches
        for (theme in PlayerTheme.entries) {
            for (icon in PlayerIconColor.entries) {
                for (backing in PlayerBackingStrength.entries) {
                    for (appDark in listOf(true, false)) {
                        for (custom in customs) {
                            val tokens = playerChromeTokens(
                                theme, icon, custom, backing, appDark
                            )
                            val surface =
                                ((tokens.backingAlpha * 255).toLong() shl 24) or
                                    (tokens.backingArgb and 0xFFFFFFL)
                            for (scene in listOf(ARGB_WHITE, ARGB_BLACK)) {
                                val ratio = argbContrastRatio(
                                    tokens.tintArgb,
                                    compositeArgbOver(surface, scene)
                                )
                                assertTrue(
                                    "$theme/$icon/$backing/appDark=$appDark" +
                                        "/custom=$custom scene=$scene " +
                                        "ratio=$ratio",
                                    ratio >= 3.0
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `light white and transparent black change the icons`() {
        val lightWhite = playerChromeTokens(
            PlayerTheme.LIGHT, PlayerIconColor.WHITE, null,
            PlayerBackingStrength.SOFT, appDark = true
        )
        assertEquals(ARGB_WHITE, lightWhite.tintArgb)
        assertTrue("backing adapts", lightWhite.backingAdjusted)

        val transparentBlack = playerChromeTokens(
            PlayerTheme.TRANSPARENT, PlayerIconColor.BLACK, null,
            PlayerBackingStrength.SOFT, appDark = true
        )
        assertEquals(ARGB_BLACK, transparentBlack.tintArgb)
        assertTrue(transparentBlack.backingAdjusted)

        // Theme default still follows the mode.
        val lightTheme = playerChromeTokens(
            PlayerTheme.LIGHT, PlayerIconColor.THEME_DEFAULT, null,
            PlayerBackingStrength.SOFT, appDark = true
        )
        assertEquals(ARGB_BLACK, lightTheme.tintArgb)
        assertFalse(lightTheme.backingAdjusted)
        val darkTheme = playerChromeTokens(
            PlayerTheme.DARK, PlayerIconColor.THEME_DEFAULT, null,
            PlayerBackingStrength.SOFT, appDark = false
        )
        assertEquals(ARGB_WHITE, darkTheme.tintArgb)
        assertFalse(darkTheme.backingAdjusted)
    }
}
