package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRenderedPage

/** Identity of one rendered page bitmap in [PdfRenderCache]. */
data class PdfCacheKey(
    val documentKey: String,
    val pageIndex: Int,
    val pixelWidth: Int,
    val pixelHeight: Int,
    val startX: Int,
    val startY: Int,
    val rotationQuarter: Int,
    val annotations: Boolean
)

/**
 * Thread-safe bounded LRU bitmap cache (spec Part 8.4: a hard entry cap —
 * SumatraPDF's 128 — and a hard byte ceiling at the same time). An entry
 * larger than the whole byte budget is never stored.
 */
class PdfRenderCache(
    private val maxEntries: Int = 128,
    private val maxBytes: Long = 96L * 1024 * 1024
) {
    private val entries = LinkedHashMap<PdfCacheKey, PdfRenderedPage>(16, 0.75f, true)
    private var bytes: Long = 0L

    val size: Int
        @Synchronized get() = entries.size

    val currentBytes: Long
        @Synchronized get() = bytes

    @Synchronized
    fun get(key: PdfCacheKey): PdfRenderedPage? = entries[key]

    @Synchronized
    fun put(key: PdfCacheKey, page: PdfRenderedPage) {
        val entryBytes = page.bgra.size.toLong()
        if (entryBytes > maxBytes) return // a single oversized entry is not stored
        entries.remove(key)?.let { bytes -= it.bgra.size.toLong() }
        entries[key] = page
        bytes += entryBytes
        val iterator = entries.entries.iterator()
        while ((entries.size > maxEntries || bytes > maxBytes) && iterator.hasNext()) {
            val eldest = iterator.next()
            bytes -= eldest.value.bgra.size.toLong()
            iterator.remove()
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
        bytes = 0L
    }
}
