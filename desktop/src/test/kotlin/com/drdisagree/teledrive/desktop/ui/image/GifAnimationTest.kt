package com.drdisagree.teledrive.desktop.ui.image

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Field-test problem 13 (2026-12-11): an 18.9 MB GIF opened
 * static, small and off-centre. The fixture is a 4x3 GIF whose
 * second frame is a 2x1 green patch at (1,1) over a red first
 * frame — the sub-rectangle shape that made the still-image path
 * show a small patch instead of the picture. Every composited
 * frame must be the full 4x3 canvas.
 */
class GifAnimationTest {

    private val gifBytes: ByteArray = Base64.getDecoder().decode(
        "R0lGODlhBAADAIEAAP8AAAAAAAAAAAAAACH/C05FVFNDQVBFMi4wAwEAAAAh+QQEBQAAACwAAAAABAADAAAICAABCBxIUGBAACH5BAQMAAAALAEAAQACAAEAgQD/AP8AAAAAAAAAAAgFAAEACAgAIfkEBBQAAAAsAAAAAAQAAwCBAAD/AAAAAAAAAAAACAgAAQgcSFBgQAA7"
    )

    private fun rgb(frame: GifFrameSource.Frame, x: Int, y: Int): Triple<Int, Int, Int> {
        val pixel = frame.image.getRGB(x, y)
        return Triple((pixel shr 16) and 0xFF, (pixel shr 8) and 0xFF, pixel and 0xFF)
    }

    @Test
    fun `frames composite onto the full logical canvas with their delays`() {
        val source = GifFrameSource.forModel(gifBytes)
        assertNotNull(source)
        source!!

        val first = source.nextFrame()
        assertNotNull(first)
        assertEquals(4, source.canvasWidth)
        assertEquals(3, source.canvasHeight)
        assertEquals(4, first!!.image.width)
        assertEquals(3, first.image.height)
        assertEquals(50L, first.delayMs)
        assertEquals(Triple(255, 0, 0), rgb(first, 0, 0))

        // The patch frame: green where the patch is, red elsewhere —
        // not a 2x1 image floating in a corner.
        val second = source.nextFrame()
        assertNotNull(second)
        assertEquals(4, second!!.image.width)
        assertEquals(3, second.image.height)
        assertEquals(120L, second.delayMs)
        assertEquals(Triple(0, 255, 0), rgb(second, 1, 1))
        assertEquals(Triple(0, 255, 0), rgb(second, 2, 1))
        assertEquals(Triple(255, 0, 0), rgb(second, 0, 0))
        assertEquals(Triple(255, 0, 0), rgb(second, 3, 2))

        val third = source.nextFrame()
        assertNotNull(third)
        assertEquals(200L, third!!.delayMs)
        assertEquals(Triple(0, 0, 255), rgb(third, 2, 1))

        assertNull(source.nextFrame())

        // Loop: reset replays from the first frame.
        source.reset()
        val replayed = source.nextFrame()
        assertNotNull(replayed)
        assertEquals(Triple(255, 0, 0), rgb(replayed!!, 1, 1))
        source.close()
    }

    @Test
    fun `non-gif models are refused by magic, whatever the name says`() {
        val png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII="
        )
        assertNull(GifFrameSource.forModel(png))
        assertTrue(GifFrameSource.isGifMagic(gifBytes))
        assertTrue(GifFrameSource.looksLikeGif("image/gif", "photo.png", png))
        assertTrue(GifFrameSource.looksLikeGif("image/png", "anim.gif", png))
    }
}
