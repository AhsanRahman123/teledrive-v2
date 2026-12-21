package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Android colour laws on PC (2.1.5 audio face): the cover
 * does exactly one job — a quiet average-colour stage gradient
 * at 0.16 light / 0.32 dark — and every control colour comes
 * from the one token set with accent = theme primary, so the
 * play button never changes colour with the song again.
 */
class AudioPlayerColourTest {

    private fun png(fill: (Int, Int) -> Int): ByteArray {
        val image = BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until 64) for (y in 0 until 64) image.setRGB(x, y, fill(x, y))
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }
            .toByteArray()
    }

    @Test
    fun `average colour is the plain mean, not the vivid area`() {
        // Half red, half white: Android's average is pink, where
        // the old saturation-weighted dominant read pure red.
        val bytes = png { x, _ -> if (x < 32) 0xFF0000 else 0xFFFFFF }
        val average = CoverColour.average(bytes)
        assertNotNull(average)
        assertTrue("red ${average!!.red}", average.red > 0.95f)
        assertTrue("green ${average.green}", average.green in 0.4f..0.6f)
        assertTrue("blue ${average.blue}", average.blue in 0.4f..0.6f)
        assertNull(CoverColour.average(null))
        assertNull(CoverColour.average(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun `stage tint alpha is exactly the Android whisper`() {
        assertEquals(0.16f, CoverColour.tintAlpha(darkTheme = false), 0.0001f)
        assertEquals(0.32f, CoverColour.tintAlpha(darkTheme = true), 0.0001f)
        val cover = Color(0xC8, 0x1E, 0x1E)
        assertEquals(
            0.16f,
            CoverColour.stageTint(cover, darkTheme = false).alpha,
            0.005f
        )
        assertEquals(
            0.32f,
            CoverColour.stageTint(cover, darkTheme = true).alpha,
            0.005f
        )
    }

    @Test
    fun `accent is theme primary whatever the cover`() {
        val scheme = lightColorScheme()
        val tokens = AudioPlayerTokens.from(scheme)
        // Two opposite covers through the old pipeline produced a
        // black disc and a blue-grey disc; the token accent is the
        // theme primary for both, by construction.
        val redCover = CoverColour.average(png { _, _ -> 0xC81E1E })
        val blueCover = CoverColour.average(png { _, _ -> 0x1E3AC8 })
        assertNotNull(redCover)
        assertNotNull(blueCover)
        assertEquals(scheme.primary, tokens.accent)
        assertEquals(scheme.primary, AudioPlayerTokens.from(scheme).accent)
        assertEquals(tokens.accent, tokens.seekThumb)
        assertEquals(scheme.surfaceContainerLow, tokens.sheetContainer)
        assertEquals(scheme.surfaceContainerLow, tokens.stageBackground)
        // Opaque panel: text never sits on artwork or alpha.
        assertEquals(1f, tokens.sheetContainer.alpha, 0.0001f)
        assertEquals(1f, tokens.stageBackground.alpha, 0.0001f)
    }

    @Test
    fun `token text and glyph pairs pass 4_5 to 1 in both themes`() {
        for (scheme in listOf(lightColorScheme(), darkColorScheme())) {
            val tokens = AudioPlayerTokens.from(scheme)
            fun check(label: String, fg: Color, bg: Color) {
                val ratio = CoverColour.contrastRatio(
                    AudioPlayerTokens.composite(fg, bg),
                    bg
                )
                assertTrue("$label ratio $ratio", ratio >= 4.5f)
            }
            check("content/sheet", tokens.content, tokens.sheetContainer)
            check("secondary/sheet", tokens.secondary, tokens.sheetContainer)
            check("muted/sheet", tokens.muted, tokens.sheetContainer)
            check("content/stage", tokens.content, tokens.stageBackground)
            check("accentText/sheet", tokens.accentText, tokens.sheetContainer)
            check("onAccent/accent", tokens.onAccent, tokens.accent)
            // Glass arrow disc over the brightest and darkest scene.
            for (scene in listOf(Color.White, Color.Black)) {
                val disc = AudioPlayerTokens.composite(
                    tokens.discSurface, scene
                )
                val ratio = CoverColour.contrastRatio(tokens.content, disc)
                assertTrue("arrow glyph over $scene ratio $ratio", ratio >= 4.5f)
            }
            // Stage text over the strongest possible cover tint.
            for (cover in listOf(Color.White, Color.Black, Color.Red)) {
                val tinted = AudioPlayerTokens.composite(
                    CoverColour.stageTint(cover, tokens.darkTheme),
                    tokens.stageBackground
                )
                val ratio = CoverColour.contrastRatio(tokens.content, tinted)
                assertTrue("stage text over $cover ratio $ratio", ratio >= 4.5f)
            }
        }
    }

    @Test
    fun `queue muted reads on opposite-pole panel both ways`() {
        // Guardian R1: song-queue row number/detail/glyphs and
        // playlist count use tokens.muted on the themed sheet.
        // Light panel inside a dark app and Dark panel inside a
        // light app must both read; the app onSurfaceVariant
        // they replaced was light-grey on white / dark-grey on
        // black in exactly these cells.
        val cells = listOf(
            Triple(
                darkColorScheme(),
                com.drdisagree.teledrive.domain.model
                    .PlayerTheme.LIGHT, true
            ),
            Triple(
                lightColorScheme(),
                com.drdisagree.teledrive.domain.model
                    .PlayerTheme.DARK, false
            )
        )
        for ((scheme, theme, appDark) in cells) {
            for (backing in com.drdisagree.teledrive.domain.model
                .PlayerBackingStrength.entries) {
                val chrome = com.drdisagree.teledrive.domain.model
                    .playerChromeTokens(
                        theme = theme,
                        iconColor = com.drdisagree.teledrive
                            .domain.model.PlayerIconColor
                            .THEME_DEFAULT,
                        customIconArgb = null,
                        backing = backing,
                        appDark = appDark
                    )
                val tokens = AudioPlayerTokens.from(scheme, chrome)
                fun check(label: String, fg: Color) {
                    val ratio = CoverColour.contrastRatio(
                        AudioPlayerTokens.composite(
                            fg, tokens.sheetContainer
                        ),
                        tokens.sheetContainer
                    )
                    assertTrue(
                        "$theme/$backing $label ratio $ratio",
                        ratio >= 4.5f
                    )
                }
                check("muted/sheet", tokens.muted)
                check("content/sheet", tokens.content)
                check("iconMuted/sheet", tokens.iconMuted)
                // The replaced app colour really was unreadable
                // here, so this test cannot pass by accident.
                val appRatio = CoverColour.contrastRatio(
                    scheme.onSurfaceVariant, tokens.sheetContainer
                )
                assertTrue(
                    "$theme app onSurfaceVariant ratio $appRatio",
                    appRatio < 4.5f
                )
            }
        }
    }

    @Test
    fun `a hostile primary is guarded for text and glyph duty`() {
        // Bright yellow primary: accent stays primary (the disc),
        // but accent text and the glyph on the disc are walked to
        // readable colours instead of yellow-on-white.
        val scheme = lightColorScheme(
            primary = Color(0xFF, 0xEB, 0x3B),
            onPrimary = Color.White
        )
        val tokens = AudioPlayerTokens.from(scheme)
        assertEquals(scheme.primary, tokens.accent)
        assertTrue(
            CoverColour.contrastRatio(tokens.accentText, tokens.sheetContainer) >= 4.5f
        )
        assertTrue(
            CoverColour.contrastRatio(tokens.onAccent, tokens.accent) >= 4.5f
        )
    }

    @Test
    fun `header identity follows the playing song on audio pages`() {
        // The DAN DA DAN screenshots: opened file A, playing B —
        // the header must say B.
        assertEquals(
            "Song B.mp3",
            AudioFaceIdentity.headerTitle(
                entryName = null,
                openedName = "Song A.mp3",
                isAudioPage = true,
                currentItemTitle = "Song B.mp3"
            )
        )
        // Before the session exists, the opened file is the truth.
        assertEquals(
            "Song A.mp3",
            AudioFaceIdentity.headerTitle(
                entryName = null,
                openedName = "Song A.mp3",
                isAudioPage = true,
                currentItemTitle = null
            )
        )
        // Non-audio pages never borrow the audio session's title.
        assertEquals(
            "Photo.jpg",
            AudioFaceIdentity.headerTitle(
                entryName = null,
                openedName = "Photo.jpg",
                isAudioPage = false,
                currentItemTitle = "Song B.mp3"
            )
        )
        // Inside an archive the entry name wins.
        assertEquals(
            "Entry Song.mp3",
            AudioFaceIdentity.headerTitle(
                entryName = "Entry Song.mp3",
                openedName = "Archive.zip",
                isAudioPage = true,
                currentItemTitle = "Song B.mp3"
            )
        )
    }
}
