package com.drdisagree.teledrive.desktop.documents.pdfium

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import com.sun.jna.Memory
import com.sun.jna.Pointer
import com.sun.jna.ptr.DoubleByReference
import com.sun.jna.ptr.IntByReference
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

/** What to render: a page displayed at [pixelWidth]x[pixelHeight] px. */
data class PdfRenderRequest(
    val pageIndex: Int,
    /** Bitmap size: the whole page, or one tile of it. */
    val pixelWidth: Int,
    val pixelHeight: Int,
    /** Page top-left inside the bitmap; negative for a tile offset. */
    val startX: Int = 0,
    val startY: Int = 0,
    /** Full displayed page size the bitmap is a window onto. */
    val displayWidth: Int = pixelWidth,
    val displayHeight: Int = pixelHeight,
    /** Clockwise quarter turns, 0..3. */
    val rotationQuarter: Int = 0,
    val renderAnnotations: Boolean = true
)

/** One rendered page: BGRA bytes, row-major, no stride padding. */
data class PdfRenderedPage(
    val width: Int,
    val height: Int,
    val bgra: ByteArray
) {
    /** The Skia conversion pattern from ComposeVideoSurface. */
    fun toImageBitmap(): ImageBitmap {
        val bitmap = Bitmap()
        val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
        bitmap.allocPixels(info)
        bitmap.installPixels(info, bgra, width * 4)
        return bitmap.asComposeImageBitmap()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PdfRenderedPage) return false
        return width == other.width && height == other.height && bgra.contentEquals(other.bgra)
    }

    override fun hashCode(): Int {
        var result = width
        result = 31 * result + height
        result = 31 * result + bgra.contentHashCode()
        return result
    }
}

/**
 * One open PDF document (Phase 7 engine core, spec Part 8.4).
 *
 * PDFium is not thread-safe per document, so every native call is serialised
 * on one internal single-thread executor. [open] returns null — never throws
 * — when PDFium is unavailable or the file cannot be loaded. A scanned /
 * no-text page is data, not an error: its [PdfTextPage] is simply empty.
 */
class PdfiumDocument private constructor(
    private val lib: LibPdfium,
    private val document: Pointer,
    val pageCount: Int
) : AutoCloseable {

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "pdfium-document").apply { isDaemon = true }
    }
    private val closed = AtomicBoolean(false)

    private data class TextKey(val index: Int, val rotationQuarter: Int, val scaleBits: Int)

    // Capped LRU (memory rule): a find scan over a 496-page book must
    // not keep every page's text layer for the life of the viewer.
    private val textCache = object : LinkedHashMap<TextKey, PdfTextPage>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<TextKey, PdfTextPage>?
        ): Boolean = size > MAX_TEXT_CACHE_ENTRIES
    }

    private fun <T> onNative(block: () -> T): T? {
        if (closed.get()) return null
        return runCatching {
            executor.submit(Callable { block() }).get()
        }.getOrNull()
    }

    // ---- Pages ----

    /** Unrotated page size in points (the viewer's own rotation not applied). */
    fun pageSizePoints(index: Int): PdfSizeF =
        onNative {
            val page = lib.FPDF_LoadPage(document, index) ?: return@onNative PdfSizeF(0f, 0f)
            try {
                PdfSizeF(lib.FPDF_GetPageWidthF(page), lib.FPDF_GetPageHeightF(page))
            } finally {
                lib.FPDF_ClosePage(page)
            }
        } ?: PdfSizeF(0f, 0f)

    // ---- Rendering ----

    /**
     * Progressive render with the IFSDK_PAUSE callback, exactly as the P6
     * probe proved: when [isCancelled] reports true the render is abandoned
     * via FPDF_RenderPage_Close and null is returned.
     */
    fun render(request: PdfRenderRequest, isCancelled: () -> Boolean = { false }): PdfRenderedPage? =
        onNative {
            if (request.pixelWidth <= 0 || request.pixelHeight <= 0) return@onNative null
            val page = lib.FPDF_LoadPage(document, request.pageIndex) ?: return@onNative null
            var bitmap: Pointer? = null
            try {
                bitmap = lib.FPDFBitmap_Create(request.pixelWidth, request.pixelHeight, 1)
                    ?: return@onNative null
                lib.FPDFBitmap_FillRect(
                    bitmap, 0, 0, request.pixelWidth, request.pixelHeight, WHITE
                )
                val pause = IfsdkPause()
                pause.NeedToPauseNow = object : IfsdkPauseCallback {
                    override fun invoke(p: Pointer?): Int = if (isCancelled()) 1 else 0
                }
                pause.write()
                val flags = if (request.renderAnnotations) LibPdfium.FLAG_ANNOT else 0
                val rotate = ((request.rotationQuarter % 4) + 4) % 4
                var status = lib.FPDF_RenderPageBitmap_Start(
                    bitmap, page,
                    request.startX, request.startY,
                    request.displayWidth, request.displayHeight,
                    rotate, flags, pause.pointer
                )
                var abandoned = false
                while (status == LibPdfium.RENDER_TOBECONTINUED) {
                    if (isCancelled()) {
                        abandoned = true
                        break
                    }
                    status = lib.FPDF_RenderPage_Continue(page, pause.pointer)
                }
                // Close releases the render resources in every outcome —
                // finished, failed, or abandoned mid-render (the probe case).
                lib.FPDF_RenderPage_Close(page)
                if (abandoned || status != LibPdfium.RENDER_DONE) return@onNative null

                val buffer = lib.FPDFBitmap_GetBuffer(bitmap) ?: return@onNative null
                val stride = lib.FPDFBitmap_GetStride(bitmap)
                val rowBytes = request.pixelWidth * 4
                val bgra = ByteArray(rowBytes * request.pixelHeight)
                if (stride == rowBytes) {
                    buffer.read(0, bgra, 0, bgra.size)
                } else {
                    for (row in 0 until request.pixelHeight) {
                        buffer.read(row.toLong() * stride, bgra, row * rowBytes, rowBytes)
                    }
                }
                PdfRenderedPage(request.pixelWidth, request.pixelHeight, bgra)
            } finally {
                bitmap?.let { lib.FPDFBitmap_Destroy(it) }
                lib.FPDF_ClosePage(page)
            }
        }

    // ---- Text ----

    fun hasText(index: Int): Boolean =
        onNative {
            val page = lib.FPDF_LoadPage(document, index) ?: return@onNative false
            try {
                val textPage = lib.FPDFText_LoadPage(page) ?: return@onNative false
                try {
                    lib.FPDFText_CountChars(textPage) > 0
                } finally {
                    lib.FPDFText_ClosePage(textPage)
                }
            } finally {
                lib.FPDF_ClosePage(page)
            }
        } ?: false

    /**
     * The page's text layer in display space: a bitmap of
     * pagePoints * [scale] px under [rotationQuarter], converted with
     * FPDF_PageToDevice. Cached per (index, rotation, scale) until close.
     */
    fun textPage(index: Int, rotationQuarter: Int, scale: Float): PdfTextPage? {
        val key = TextKey(index, ((rotationQuarter % 4) + 4) % 4, scale.toBits())
        synchronized(textCache) { textCache[key]?.let { return it } }
        val result = onNative { extractTextPage(index, key.rotationQuarter, scale) }
        if (result != null) synchronized(textCache) { textCache[key] = result }
        return result
    }

    private fun extractTextPage(index: Int, rotationQuarter: Int, scale: Float): PdfTextPage? {
        val page = lib.FPDF_LoadPage(document, index) ?: return null
        try {
            val pageW = lib.FPDF_GetPageWidthF(page)
            val pageH = lib.FPDF_GetPageHeightF(page)
            val swapped = rotationQuarter % 2 != 0
            val displayW = ((if (swapped) pageH else pageW) * scale).toInt().coerceAtLeast(1)
            val displayH = ((if (swapped) pageW else pageH) * scale).toInt().coerceAtLeast(1)
            val textPage = lib.FPDFText_LoadPage(page) ?: return PdfTextPage(index, "", emptyList())
            try {
                val count = lib.FPDFText_CountChars(textPage)
                if (count <= 0) return PdfTextPage(index, "", emptyList())

                // Full text via FPDFText_GetText (UTF-16LE). PDFium inserts
                // synthetic line-break code units that CountChars does not
                // count; stripping CR/LF realigns it with the char indices.
                // If the realigned length still disagrees, FPDFText_GetUnicode
                // per char is the authoritative fallback.
                val nativeText = readFullText(textPage, count)
                val aligned = nativeText?.filter { it != '\r' && it != '\n' }
                val useNative = aligned != null && aligned.length == count

                val rawChars = ArrayList<PdfChar>(count)
                for (i in 0 until count) {
                    val ch = if (useNative) aligned[i]
                        else lib.FPDFText_GetUnicode(textPage, i).toChar()
                    val left = DoubleByReference()
                    val right = DoubleByReference()
                    val bottom = DoubleByReference()
                    val top = DoubleByReference()
                    val ok = lib.FPDFText_GetCharBox(textPage, i, left, right, bottom, top)
                    val bounds = if (ok != 0) {
                        pageBoxToDisplay(
                            page, displayW, displayH, rotationQuarter,
                            left.value, right.value, bottom.value, top.value
                        )
                    } else {
                        PdfRectF(0f, 0f, 0f, 0f)
                    }
                    rawChars += PdfChar(index = i, ch = ch, bounds = bounds, line = 0)
                }
                val withLines = assignLines(rawChars, vertical = swapped)
                return PdfTextPage(
                    pageIndex = index,
                    text = buildString(count) { withLines.forEach { append(it.ch) } },
                    chars = withLines,
                    verticalLines = swapped
                )
            } finally {
                lib.FPDFText_ClosePage(textPage)
            }
        } finally {
            lib.FPDF_ClosePage(page)
        }
    }

    private fun readFullText(textPage: Pointer, count: Int): String? {
        // Generous buffer: count chars + synthetic line breaks + terminator.
        val capacity = (count + count / 2 + 16).coerceAtLeast(64)
        val buffer = Memory(capacity.toLong() * 2)
        val written = lib.FPDFText_GetText(textPage, 0, count, buffer)
        if (written <= 0) return null
        val bytes = ByteArray((written - 1).coerceAtLeast(0) * 2) // minus the NUL terminator
        if (bytes.isEmpty()) return ""
        buffer.read(0, bytes, 0, bytes.size)
        return String(bytes, StandardCharsets.UTF_16LE)
    }

    /** Converts a PDF user-space char box (bottom-left origin) to display space. */
    private fun pageBoxToDisplay(
        page: Pointer,
        displayW: Int,
        displayH: Int,
        rotationQuarter: Int,
        left: Double,
        right: Double,
        bottom: Double,
        top: Double
    ): PdfRectF {
        val x1 = IntByReference()
        val y1 = IntByReference()
        val x2 = IntByReference()
        val y2 = IntByReference()
        lib.FPDF_PageToDevice(page, 0, 0, displayW, displayH, rotationQuarter, left, top, x1, y1)
        lib.FPDF_PageToDevice(page, 0, 0, displayW, displayH, rotationQuarter, right, bottom, x2, y2)
        return PdfRectF(
            left = min(x1.value, x2.value).toFloat(),
            top = min(y1.value, y2.value).toFloat(),
            right = max(x1.value, x2.value).toFloat(),
            bottom = max(y1.value, y2.value).toFloat()
        )
    }

    /**
     * Line numbers by grouping: a char starts a new line when its vertical
     * centre sits clearly below the previous char's (display space, y down).
     */
    private fun assignLines(chars: List<PdfChar>, vertical: Boolean = false): List<PdfChar> {
        if (chars.isEmpty()) return chars
        val result = ArrayList<PdfChar>(chars.size)
        var line = 0
        var previous: PdfChar? = null
        for (char in chars) {
            // Zero-size boxes sit at the origin; letting one set the
            // line (or become "previous") exploded the line numbering
            // and broke drag selection. They inherit the current line.
            if (char.bounds.width <= 0f || char.bounds.height <= 0f) {
                result += char.copy(line = line)
                continue
            }
            val prev = previous
            if (prev != null) {
                // Quarter-turned page: lines are columns, so a new
                // line starts when the x centre jumps, not y.
                val tolerance = if (vertical) {
                    max(2f, 0.6f * max(char.bounds.width, prev.bounds.width))
                } else {
                    max(2f, 0.6f * max(char.bounds.height, prev.bounds.height))
                }
                val jump = if (vertical) {
                    abs(char.bounds.centerX - prev.bounds.centerX)
                } else {
                    abs(char.bounds.centerY - prev.bounds.centerY)
                }
                if (jump > tolerance) line++
            }
            result += char.copy(line = line)
            previous = char
        }
        return result
    }

    // ---- Outline ----

    fun outline(): List<PdfOutlineEntry> =
        onNative {
            walkBookmarks(parent = null, level = 0, visited = HashSet())
        } ?: emptyList()

    private fun walkBookmarks(
        parent: Pointer?,
        level: Int,
        visited: MutableSet<Pointer>
    ): List<PdfOutlineEntry> {
        val result = mutableListOf<PdfOutlineEntry>()
        var bookmark = lib.FPDFBookmark_GetFirstChild(document, parent)
        while (bookmark != null && visited.add(bookmark)) {
            val title = readBookmarkTitle(bookmark)
            val dest = lib.FPDFBookmark_GetDest(document, bookmark)
            val pageIndex = if (dest != null) lib.FPDFDest_GetDestPageIndex(document, dest) else -1
            val children = walkBookmarks(bookmark, level + 1, visited)
            result += PdfOutlineEntry(title, pageIndex, level, children)
            bookmark = lib.FPDFBookmark_GetNextSibling(document, bookmark)
        }
        return result
    }

    private fun readBookmarkTitle(bookmark: Pointer): String {
        val needed = lib.FPDFBookmark_GetTitle(bookmark, null, 0)
        if (needed <= 2) return ""
        val buffer = Memory(needed)
        lib.FPDFBookmark_GetTitle(bookmark, buffer, needed)
        val bytes = ByteArray((needed - 2).toInt()) // minus the UTF-16 NUL terminator
        buffer.read(0, bytes, 0, bytes.size)
        return String(bytes, StandardCharsets.UTF_16LE)
    }

    // ---- Annotations ----

    /**
     * Creates a highlight (or underline, when [PdfAnnotationRecord.underline])
     * annotation on the record's page and regenerates the page content.
     * Record rects are page points with a top-left origin; PDF annotation
     * space is bottom-left origin, so y is flipped against the page height.
     */
    fun addAnnotation(record: PdfAnnotationRecord): Boolean =
        onNative {
            if (record.rects.isEmpty()) return@onNative false
            val page = lib.FPDF_LoadPage(document, record.pageIndex) ?: return@onNative false
            try {
                val pageHeight = lib.FPDF_GetPageHeightF(page)
                val subtype =
                    if (record.underline) LibPdfium.ANNOT_UNDERLINE else LibPdfium.ANNOT_HIGHLIGHT
                val annot = lib.FPDFPage_CreateAnnot(page, subtype) ?: return@onNative false
                try {
                    var ok = true
                    val unionLeft = record.rects.minOf { it.left }
                    val unionRight = record.rects.maxOf { it.right }
                    val unionTopPdf = pageHeight - record.rects.minOf { it.top }
                    val unionBottomPdf = pageHeight - record.rects.maxOf { it.bottom }
                    val rect = FsRectF()
                    rect.left = unionLeft
                    rect.top = unionTopPdf
                    rect.right = unionRight
                    rect.bottom = unionBottomPdf
                    rect.write()
                    if (lib.FPDFAnnot_SetRect(annot, rect) == 0) ok = false

                    val argb = record.colorArgb
                    if (lib.FPDFAnnot_SetColor(
                            annot, LibPdfium.ANNOT_COLOR_TYPE_COLOR,
                            (argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF,
                            (argb ushr 24) and 0xFF
                        ) == 0
                    ) ok = false

                    for (r in record.rects) {
                        val quad = FsQuadPointsF()
                        val yTop = pageHeight - r.top
                        val yBottom = pageHeight - r.bottom
                        quad.x1 = r.left; quad.y1 = yTop
                        quad.x2 = r.right; quad.y2 = yTop
                        quad.x3 = r.left; quad.y3 = yBottom
                        quad.x4 = r.right; quad.y4 = yBottom
                        quad.write()
                        // Append, not Set: a fresh annotation has no quad
                        // sets yet, so there is no index 0 to replace.
                        if (lib.FPDFAnnot_AppendAttachmentPoints(annot, quad) == 0) ok = false
                    }
                    // No FPDFPage_GenerateContent: that regenerates
                    // page *content* and can bake the annotation's
                    // appearance into it, after which Hide
                    // annotations (render flag off) could not hide
                    // it (2.1.2 verdict). The annotation stands on
                    // its own; the flag decides whether it renders.
                    ok
                } finally {
                    lib.FPDFPage_CloseAnnot(annot)
                }
            } finally {
                lib.FPDF_ClosePage(page)
            }
        } ?: false

    /**
     * Removes the annotation matching [record] (same page, subtype
     * and rect within a point) — the re-click/undo half of
     * highlight/underline. False when nothing matched.
     */
    fun removeAnnotation(record: PdfAnnotationRecord): Boolean =
        onNative {
            if (record.rects.isEmpty()) return@onNative false
            val page = lib.FPDF_LoadPage(document, record.pageIndex) ?: return@onNative false
            try {
                val pageHeight = lib.FPDF_GetPageHeightF(page)
                val subtype =
                    if (record.underline) LibPdfium.ANNOT_UNDERLINE else LibPdfium.ANNOT_HIGHLIGHT
                val wantLeft = record.rects.minOf { it.left }
                val wantRight = record.rects.maxOf { it.right }
                val wantTop = pageHeight - record.rects.minOf { it.top }
                val wantBottom = pageHeight - record.rects.maxOf { it.bottom }
                var matchIndex = -1
                val count = lib.FPDFPage_GetAnnotCount(page)
                for (index in count - 1 downTo 0) {
                    val annot = lib.FPDFPage_GetAnnot(page, index) ?: continue
                    try {
                        if (lib.FPDFAnnot_GetSubtype(annot) != subtype) continue
                        val rect = FsRectF()
                        if (lib.FPDFAnnot_GetRect(annot, rect) == 0) continue
                        val matches =
                            kotlin.math.abs(rect.left - wantLeft) <= 1.5f &&
                                kotlin.math.abs(rect.right - wantRight) <= 1.5f &&
                                kotlin.math.abs(rect.top - wantTop) <= 1.5f &&
                                kotlin.math.abs(rect.bottom - wantBottom) <= 1.5f
                        if (matches) {
                            matchIndex = index
                            break
                        }
                    } finally {
                        lib.FPDFPage_CloseAnnot(annot)
                    }
                }
                // Remove only after the annot handle is closed:
                // removal destroys the annotation object.
                matchIndex >= 0 && lib.FPDFPage_RemoveAnnot(page, matchIndex) != 0
            } finally {
                lib.FPDF_ClosePage(page)
            }
        } ?: false

    // ---- Save ----

    /** Writes a copy of the document (annotations included) to [target]. */
    fun saveCopyTo(target: File): Boolean =
        onNative {
            val stream = runCatching { FileOutputStream(target) }.getOrNull()
                ?: return@onNative false
            var ioFailed = false
            val fileWrite = FpdfFileWrite()
            fileWrite.WriteBlock = object : FpdfWriteBlockCallback {
                override fun invoke(self: Pointer?, data: Pointer?, size: Long): Int {
                    if (data == null || size <= 0) return 1
                    return runCatching {
                        val bytes = ByteArray(size.toInt())
                        data.read(0, bytes, 0, bytes.size)
                        stream.write(bytes)
                        1
                    }.getOrElse {
                        ioFailed = true
                        0
                    }
                }
            }
            fileWrite.write()
            try {
                val saved = lib.FPDF_SaveAsCopy(document, fileWrite, 0)
                stream.flush()
                saved != 0 && !ioFailed
            } catch (t: Throwable) {
                false
            } finally {
                runCatching { stream.close() }
            }
        } ?: false

    // ---- Lifecycle ----

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        synchronized(textCache) { textCache.clear() }
        runCatching {
            executor.submit { runCatching { lib.FPDF_CloseDocument(document) } }.get()
        }
        executor.shutdown()
    }

    companion object {
        private const val WHITE: Long = 0xFFFFFFFFL
        private const val MAX_TEXT_CACHE_ENTRIES = 32

        /** Null when PDFium is unavailable or the file cannot be loaded. Never throws. */
        fun open(path: String): PdfiumDocument? {
            val lib = PdfiumLibrary.library() ?: return null
            return runCatching {
                val document = lib.FPDF_LoadDocument(path, null) ?: return null
                val count = lib.FPDF_GetPageCount(document)
                if (count <= 0) {
                    lib.FPDF_CloseDocument(document)
                    return null
                }
                PdfiumDocument(lib, document, count)
            }.getOrNull()
        }
    }
}
