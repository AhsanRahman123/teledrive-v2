package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.ui.graphics.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverColourTest {

    private fun png(fill: (Int, Int) -> Int): ByteArray {
        val image = BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until 64) for (y in 0 until 64) image.setRGB(x, y, fill(x, y))
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

    @Test
    fun `dominant colour follows the vivid area not the border`() {
        // White border, red middle: an average would be pink-grey.
        val bytes = png { x, y ->
            if (x in 16..47 && y in 16..47) 0xC81E1E else 0xFFFFFF
        }
        val colour = CoverColour.dominant(bytes)
        assertNotNull(colour)
        assertTrue(colour!!.red > 0.6f)
        assertTrue(colour.green < 0.3f)
    }

    @Test
    fun `tint and accent keep readable contrast in both themes`() {
        val cover = Color(0xFF, 0xEB, 0x3B) // bright yellow
        val lightTint = CoverColour.backgroundTint(cover, Color.White, Color.Black)
        assertTrue(CoverColour.contrastRatio(lightTint, Color.Black) >= 3.0f)
        val darkTint = CoverColour.backgroundTint(cover, Color.Black, Color.White)
        assertTrue(CoverColour.contrastRatio(darkTint, Color.White) >= 3.0f)

        val lightAccent = CoverColour.accent(cover, Color.White)
        assertTrue(CoverColour.contrastRatio(lightAccent, Color.White) >= 3.0f)
        val darkAccent = CoverColour.accent(Color(0x10, 0x10, 0x40), Color.Black)
        assertTrue(CoverColour.contrastRatio(darkAccent, Color.Black) >= 3.0f)
    }

    @Test
    fun `non image bytes answer null`() {
        assertNull(CoverColour.dominant(null))
        assertNull(CoverColour.dominant(byteArrayOf(1, 2, 3)))
    }
}
