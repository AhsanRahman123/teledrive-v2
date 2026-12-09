package com.drdisagree.teledrive.desktop.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfGeometryTest {

    private val pageW = 612f // US Letter, points
    private val pageH = 792f

    @Test
    fun fitPageUsesTheSmallerScale() {
        val scale = PdfGeometry.fitScale(PdfFitMode.PAGE, pageW, pageH, 1224f, 792f)
        assertEquals(1.0f, scale, 0.001f) // height limits: 792/792
    }

    @Test
    fun fitWidthIgnoresHeight() {
        val scale = PdfGeometry.fitScale(PdfFitMode.WIDTH, pageW, pageH, 306f, 100f)
        assertEquals(0.5f, scale, 0.001f)
    }

    @Test
    fun fitHeightIgnoresWidth() {
        val scale = PdfGeometry.fitScale(PdfFitMode.HEIGHT, pageW, pageH, 100f, 396f)
        assertEquals(0.5f, scale, 0.001f)
    }

    @Test
    fun fitContentIsFitWidth() {
        val content = PdfGeometry.fitScale(PdfFitMode.CONTENT, pageW, pageH, 306f, 100f)
        val width = PdfGeometry.fitScale(PdfFitMode.WIDTH, pageW, pageH, 306f, 100f)
        assertEquals(width, content, 0.001f)
    }

    @Test
    fun fitActualIsTheDpiScale() {
        val scale = PdfGeometry.fitScale(
            PdfFitMode.ACTUAL, pageW, pageH, 10f, 10f, dpiScale = 96f / 72f
        )
        assertEquals(96f / 72f, scale, 0.001f)
    }

    @Test
    fun fitDegenerateSizesFallBackToDpiScale() {
        assertEquals(1f, PdfGeometry.fitScale(PdfFitMode.PAGE, 0f, pageH, 100f, 100f), 0.001f)
        assertEquals(1f, PdfGeometry.fitScale(PdfFitMode.WIDTH, pageW, pageH, 0f, 100f), 0.001f)
    }

    @Test
    fun zoomClampsToTheDocumentedRange() {
        assertEquals(PdfGeometry.MIN_ZOOM, PdfGeometry.clampZoom(0.01f), 0.001f)
        assertEquals(PdfGeometry.MAX_ZOOM, PdfGeometry.clampZoom(100f), 0.001f)
        assertEquals(2f, PdfGeometry.clampZoom(2f), 0.001f)
    }

    @Test
    fun pageTopsAccumulateHeightsAndSpacing() {
        val tops = PdfGeometry.pageTops(listOf(100f, 200f, 50f), spacingPx = 10f)
        assertEquals(listOf(0f, 110f, 320f), tops)
    }

    @Test
    fun totalHeightExcludesTrailingSpacing() {
        assertEquals(370f, PdfGeometry.totalHeight(listOf(100f, 200f, 50f), 10f), 0.001f)
        assertEquals(0f, PdfGeometry.totalHeight(emptyList(), 10f), 0.001f)
    }

    @Test
    fun pageAtOffsetFindsTheVisiblePage() {
        val heights = listOf(100f, 200f, 50f)
        val tops = PdfGeometry.pageTops(heights, 10f)
        assertEquals(0, PdfGeometry.pageAtOffset(tops, heights, 0f))
        assertEquals(0, PdfGeometry.pageAtOffset(tops, heights, 99f))
        assertEquals(1, PdfGeometry.pageAtOffset(tops, heights, 110f))
        assertEquals(1, PdfGeometry.pageAtOffset(tops, heights, 309f))
        assertEquals(2, PdfGeometry.pageAtOffset(tops, heights, 320f))
        assertEquals(2, PdfGeometry.pageAtOffset(tops, heights, 10_000f))
        assertEquals(0, PdfGeometry.pageAtOffset(emptyList(), emptyList(), 50f))
    }

    @Test
    fun tilesCoverTheBitmapExactly() {
        val tiles = PdfGeometry.tilesFor(2500, 1200, tileSize = 1024)
        assertEquals(6, tiles.size) // 3 cols x 2 rows
        var covered = 0L
        for (tile in tiles) {
            assertTrue(tile.w > 0 && tile.h > 0)
            assertTrue(tile.x + tile.w <= 2500)
            assertTrue(tile.y + tile.h <= 1200)
            covered += tile.w.toLong() * tile.h.toLong()
        }
        assertEquals(2500L * 1200L, covered)
        // The right-edge and bottom-edge tiles are clipped, not padded.
        assertEquals(452, tiles.first { it.x == 2048 && it.y == 0 }.w)
        assertEquals(176, tiles.first { it.x == 0 && it.y == 1024 }.h)
    }

    @Test
    fun tilesOfExact multiplesHaveNoClipping() {
        val tiles = PdfGeometry.tilesFor(2048, 1024, tileSize = 1024)
        assertEquals(2, tiles.size)
        assertTrue(tiles.all { it.w == 1024 && it.h == 1024 })
        assertTrue(PdfGeometry.tilesFor(0, 100).isEmpty())
    }

    @Test
    fun needsTilesThresholds() {
        assertFalse(PdfGeometry.needsTiles(1000, 1000))
        assertFalse(PdfGeometry.needsTiles(4096, 2048)) // exactly at both caps: 4096*2048 = maxPixels
        assertTrue(PdfGeometry.needsTiles(4097, 10)) // dimension cap
        assertTrue(PdfGeometry.needsTiles(10, 4097))
        assertTrue(PdfGeometry.needsTiles(3000, 3000)) // pixel cap: 9,000,000 > 8,388,608
        assertFalse(PdfGeometry.needsTiles(0, 5000))
    }
}
