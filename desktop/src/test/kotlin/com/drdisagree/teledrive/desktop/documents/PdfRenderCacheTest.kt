package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRenderedPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PdfRenderCacheTest {

    private fun key(page: Int) = PdfCacheKey(
        documentKey = "doc",
        pageIndex = page,
        pixelWidth = 10,
        pixelHeight = 10,
        startX = 0,
        startY = 0,
        rotationQuarter = 0,
        annotations = true
    )

    private fun page(bytes: Int) = PdfRenderedPage(1, 1, ByteArray(bytes))

    @Test
    fun lruEvictsTheLeastRecentlyUsedEntry() {
        val cache = PdfRenderCache(maxEntries = 3, maxBytes = 1_000_000)
        cache.put(key(0), page(4))
        cache.put(key(1), page(4))
        cache.put(key(2), page(4))
        assertNotNull(cache.get(key(0))) // touch 0; LRU order is now 1, 2, 0
        cache.put(key(3), page(4))
        assertNull(cache.get(key(1)))
        assertNotNull(cache.get(key(0)))
        assertNotNull(cache.get(key(2)))
        assertNotNull(cache.get(key(3)))
        assertEquals(3, cache.size)
    }

    @Test
    fun byteCapEvictsUntilUnderBudget() {
        val cache = PdfRenderCache(maxEntries = 128, maxBytes = 100)
        cache.put(key(0), page(40))
        cache.put(key(1), page(40))
        cache.put(key(2), page(40)) // 120 > 100: page 0 must go
        assertEquals(2, cache.size)
        assertEquals(80L, cache.currentBytes)
        assertNull(cache.get(key(0)))
    }

    @Test
    fun oversizedSingleEntryIsRefused() {
        val cache = PdfRenderCache(maxEntries = 128, maxBytes = 100)
        cache.put(key(0), page(101))
        assertEquals(0, cache.size)
        assertEquals(0L, cache.currentBytes)
        assertNull(cache.get(key(0)))
    }

    @Test
    fun replacingAKeyDoesNotDoubleCountBytes() {
        val cache = PdfRenderCache(maxEntries = 128, maxBytes = 100)
        cache.put(key(0), page(40))
        cache.put(key(0), page(30))
        assertEquals(1, cache.size)
        assertEquals(30L, cache.currentBytes)
    }

    @Test
    fun clearEmptiesEverything() {
        val cache = PdfRenderCache(maxEntries = 128, maxBytes = 100)
        cache.put(key(0), page(40))
        cache.put(key(1), page(40))
        cache.clear()
        assertEquals(0, cache.size)
        assertEquals(0L, cache.currentBytes)
        assertNull(cache.get(key(0)))
    }
}
