package com.drdisagree.teledrive.desktop.ui.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Field test 2.1.1 problems 5-8: controls dead when dimensions never
 * arrive (WebP has no ImageIO reader), zoomed PNG/WebP blurry because
 * decode was capped at 2048 regardless of zoom.
 */
class ImageViewerFix212Test {

    // ---- WebP dimensions from the header (no ImageIO reader exists) ----

    private fun riffWebP(chunk: String, payload: ByteArray): ByteArray {
        val out = ByteArray(12 + 8 + payload.size)
        "RIFF".toByteArray().copyInto(out, 0)
        val riffSize = 4 + 8 + payload.size
        for (i in 0..3) out[4 + i] = (riffSize shr (8 * i)).toByte()
        "WEBP".toByteArray().copyInto(out, 8)
        chunk.toByteArray().copyInto(out, 12)
        for (i in 0..3) out[16 + i] = (payload.size shr (8 * i)).toByte()
        payload.copyInto(out, 20)
        return out
    }

    @Test
    fun webpExtendedHeaderDimensionsAreRead() {
        // VP8X: flags+reserved (4), width-1 (3 LE), height-1 (3 LE).
        val payload = byteArrayOf(
            0, 0, 0, 0,
            (4031 and 0xFF).toByte(), ((4031 shr 8) and 0xFF).toByte(), 0,
            (3023 and 0xFF).toByte(), ((3023 shr 8) and 0xFF).toByte(), 0
        )
        assertEquals(4032 to 3024, ImageSizeReader.read(riffWebP("VP8X", payload)))
    }

    @Test
    fun webpLosslessHeaderDimensionsAreRead() {
        // VP8L: signature 0x2F, then width-1 and height-1, 14 bits each.
        val w = 1919
        val h = 1079
        val bits = w or (h shl 14)
        val payload = byteArrayOf(
            0x2F,
            (bits and 0xFF).toByte(),
            ((bits shr 8) and 0xFF).toByte(),
            ((bits shr 16) and 0xFF).toByte(),
            ((bits shr 24) and 0xFF).toByte()
        )
        assertEquals(1920 to 1080, ImageSizeReader.read(riffWebP("VP8L", payload)))
    }

    @Test
    fun webpLossyHeaderDimensionsAreRead() {
        // VP8 : frame tag (3), start code 9D 01 2A, scale+width (2 LE,
        // low 14 bits), scale+height (2 LE, low 14 bits).
        val payload = byteArrayOf(
            0, 0, 0,
            0x9D.toByte(), 0x01, 0x2A,
            (2560 and 0xFF).toByte(), ((2560 shr 8) and 0x3F).toByte(),
            (1440 and 0xFF).toByte(), ((1440 shr 8) and 0x3F).toByte()
        )
        assertEquals(2560 to 1440, ImageSizeReader.read(riffWebP("VP8 ", payload)))
    }

    // ---- Controls work before/without dimensions ----

    @Test
    fun zoomAndModeWorkWithoutDimensions() {
        val transform = ImageTransformState()
        transform.zoomStepCentre(1.25f)
        assertEquals(1.25f, transform.zoom, 0.001f)
        transform.zoomWheelStepsOnly(2f, cursorX = 100f, cursorY = 0f)
        assertTrue(transform.zoom > 1.25f)
        transform.setModeOnly(ImageFitMode.ACTUAL)
        assertEquals(ImageFitMode.ACTUAL, transform.mode)
        assertEquals(1f, transform.zoom, 0.001f)
        transform.panByOnly(40f, -10f)
        assertEquals(40f, transform.offsetX, 0.001f)
        assertEquals(-10f, transform.offsetY, 0.001f)
    }

    // ---- Full-resolution decode when zoomed, capped for 8 GB ----

    @Test
    fun decodeBoundReachesNaturalSizeAtActualSizeZoom() {
        // 6000x4000 photo on a 1920 screen: fit needs ~screen size,
        // 100% zoom needs the full 6000 long edge, not 2048.
        val fit = ImageDecodePlan.boundFor(
            viewportLongEdge = 1920, zoomPercent = 32,
            naturalWidth = 6000, naturalHeight = 4000
        )
        assertTrue("fit bound $fit should be near screen size", fit in 1920..2560)
        val actual = ImageDecodePlan.boundFor(
            viewportLongEdge = 1920, zoomPercent = 100,
            naturalWidth = 6000, naturalHeight = 4000
        )
        assertEquals(6000, actual)
        val beyond = ImageDecodePlan.boundFor(
            viewportLongEdge = 1920, zoomPercent = 400,
            naturalWidth = 6000, naturalHeight = 4000
        )
        assertEquals(6000, beyond)
    }

    @Test
    fun decodeBoundNeverExceedsPixelCap() {
        // 20000x10000 = 200 MP: full decode would be ~800 MB. The cap
        // keeps decoded pixels within the documented budget.
        val bound = ImageDecodePlan.boundFor(
            viewportLongEdge = 1920, zoomPercent = 100,
            naturalWidth = 20000, naturalHeight = 10000
        )
        val decodedPixels = bound.toLong() * (bound / 2)
        assertTrue(
            "bound $bound decodes $decodedPixels px over cap",
            decodedPixels <= ImageDecodePlan.MAX_DECODE_PIXELS
        )
        assertTrue(bound <= ImageDecodePlan.MAX_DECODE_EDGE)
    }

    @Test
    fun smallImageDecodesAtNaturalSize() {
        val bound = ImageDecodePlan.boundFor(
            viewportLongEdge = 1920, zoomPercent = 100,
            naturalWidth = 800, naturalHeight = 600
        )
        assertEquals(800, bound)
    }
}
