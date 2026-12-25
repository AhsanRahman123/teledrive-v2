package com.drdisagree.teledrive.desktop.documents.pdfium

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import com.sun.jna.Memory
import com.sun.jna.NativeLong
import com.sun.jna.Pointer
import com.sun.jna.ptr.DoubleByReference
import com.sun.jna.ptr.IntByReference
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.desktop.documents.PdfNativePriority
import com.drdisagree.teledrive.desktop.documents.PdfOpenError
import com.drdisagree.teledrive.desktop.documents.PdfOpenErrorKind
import com.drdisagree.teledrive.desktop.documents.pdfOpenErrorFor
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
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
    // Converted once and kept with the cached render (2.1.7): the
    // conversion copies the whole bitmap, and re-doing it on the UI
    // thread for every tile instance at high zoom was part of the
    // zoom-in stall.
    @Volatile
    private var cachedBitmap: ImageBitmap? = null

    /** The Skia conversion pattern from ComposeVideoSurface. */
    fun toImageBitmap(): ImageBitmap {
        cachedBitmap?.let { return it }
        val bitmap = Bitmap()
        val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
        bitmap.allocPixels(info)
        bitmap.installPixels(info, bgra, width * 4)
        return bitmap.asComposeImageBitmap().also { cachedBitmap = it }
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
 * PDFium is not thread-safe at all — not per document, globally —
 * so every native call from every document is serialised on the
 * one process-wide [PdfiumNativeGate] thread (2.1.9 crash C4:
 * per-document executors plus open/close on IO threads ran native
 * calls concurrently across a switch). [open] returns null —
 * never throws — when PDFium is unavailable or the file cannot
 * be loaded. A scanned / no-text page is data, not an error: its
 * [PdfTextPage] is simply empty.
 */
class PdfiumDocument private constructor(
    private val lib: LibPdfium,
    private val document: Pointer,
    val pageCount: Int,
    /** Block-read source PDFium reads through; released only
     * after the native close, never before (2.1.18). */
    private val source: PdfiumFileSource? = null
) : AutoCloseable {

    private val closed = AtomicBoolean(false)

    /** The tracked async close, once [close] has been called. */
    @Volatile
    private var closeFuture: Future<*>? = null

    private data class TextKey(val index: Int, val rotationQuarter: Int)

    // Capped LRU (memory rule): a find scan over a 496-page book must
    // not keep every page's text layer for the life of the viewer.
    private val textCache = object : LinkedHashMap<TextKey, PdfTextPage>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<TextKey, PdfTextPage>?
        ): Boolean = size > MAX_TEXT_CACHE_ENTRIES
    }

    private fun <T> onNative(
        priority: PdfNativePriority = PdfNativePriority.USER,
        kind: PdfiumTaskKind = PdfiumTaskKind.USER_WORK,
        block: () -> T
    ): T? {
        if (closed.get()) return null
        return runCatching {
            val task = PdfiumNativeGate.gate.submit(this, priority.rank, kind) {
                // Checked again inside the gate: a task queued
                // before close must never touch the document
                // after the close task has run ahead of it.
                if (closed.get()) null else block()
            }
            task.get()
        }.getOrNull()
    }

    // ---- Pages ----

    /** Unrotated page size in points (the viewer's own rotation not applied). */
    fun pageSizePoints(
        index: Int,
        background: Boolean = true
    ): PdfSizeF =
        onNative(
            if (background) {
                PdfNativePriority.BACKGROUND
            } else {
                PdfNativePriority.USER
            },
            if (background) {
                PdfiumTaskKind.BACKGROUND_WORK
            } else {
                PdfiumTaskKind.USER_WORK
            }
        ) {
            val page = lib.FPDF_LoadPage(document, index) ?: return@onNative PdfSizeF(0f, 0f)
            try {
                PdfSizeF(lib.FPDF_GetPageWidthF(page), lib.FPDF_GetPageHeightF(page))
            } finally {
                lib.FPDF_ClosePage(page)
            }
        } ?: PdfSizeF(0f, 0f)

    /**
     * Every page's size in chunked background native tasks (2.1.7).
     * The viewer used to queue one task per page — hundreds of
     * them — ahead of the first render and text extraction on the
     * single native thread. One giant task would fix the queue
     * but could not be pre-empted: a user render arriving mid-
     * census would wait for the whole book. Chunks of 24 let
     * user work interleave between them.
     */
    fun pageSizesPoints(): List<PdfSizeF> {
        val sizes = ArrayList<PdfSizeF>(pageCount)
        var start = 0
        while (start < pageCount) {
            val end = minOf(start + 24, pageCount)
            val chunk = onNative(PdfNativePriority.BACKGROUND, PdfiumTaskKind.BACKGROUND_WORK) {
                (start until end).map { index ->
                    val page = lib.FPDF_LoadPage(document, index)
                    if (page == null) {
                        PdfSizeF(0f, 0f)
                    } else {
                        try {
                            PdfSizeF(
                                lib.FPDF_GetPageWidthF(page),
                                lib.FPDF_GetPageHeightF(page)
                            )
                        } finally {
                            lib.FPDF_ClosePage(page)
                        }
                    }
                }
            } ?: return emptyList()
            sizes += chunk
            start = end
        }
        return sizes
    }

    // ---- Rendering ----

    /**
     * Progressive render with the IFSDK_PAUSE callback, exactly as the P6
     * probe proved: when [isCancelled] reports true the render is abandoned
     * via FPDF_RenderPage_Close and null is returned.
     */
    fun render(
        request: PdfRenderRequest,
        background: Boolean = false,
        isCancelled: () -> Boolean = { false }
    ): PdfRenderedPage? =
        onNative(
            if (background) {
                PdfNativePriority.BACKGROUND
            } else {
                PdfNativePriority.USER
            },
            PdfiumTaskKind.RENDER
        ) {
            // A superseded zoom step queued behind other work is
            // dropped here, before any native call, instead of
            // running FIFO to completion ahead of the current zoom.
            if (isCancelled() || closed.get()) return@onNative null
            if (!pdfiumBitmapAllowed(request.pixelWidth, request.pixelHeight)) {
                SafeLog.w(
                    "Pdfium",
                    "render rejected oversize bitmap " +
                        "${request.pixelWidth}x${request.pixelHeight} " +
                        "page=${request.pageIndex}"
                )
                return@onNative null
            }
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
                    override fun invoke(p: Pointer?): Int =
                        if (isCancelled() || closed.get()) 1 else 0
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
                    if (isCancelled() || closed.get()) {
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
                // Long math: the cap above bounds this, but the
                // multiplication itself must never overflow Int
                // on the way to the check.
                val bgra = ByteArray(
                    (rowBytes.toLong() * request.pixelHeight.toLong()).toInt()
                )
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
        onNative(PdfNativePriority.BACKGROUND, PdfiumTaskKind.BACKGROUND_WORK) {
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
     * The page's canonical text model in page fractions, extracted
     * ONCE per (page, rotation) — zoom never re-extracts and never
     * rescales a copy (2.1.5 one glued layer). Char boxes are read
     * through FPDF_PageToDevice at a fixed 16x device size so the
     * fractions carry sub-point precision and match the renderer's
     * rotation exactly, inherent page rotation included.
     */
    /**
     * [background] extraction (neighbour pages, find scan)
     * queues behind user work — renders and the text model of
     * the page being read/selected (2.1.9 priority).
     */
    fun textPage(
        index: Int,
        rotationQuarter: Int,
        background: Boolean = false
    ): PdfTextPage? {
        val key = TextKey(index, ((rotationQuarter % 4) + 4) % 4)
        synchronized(textCache) { textCache[key]?.let { return it } }
        return onNative(
            if (background) {
                PdfNativePriority.BACKGROUND
            } else {
                PdfNativePriority.USER
            },
            if (background) {
                PdfiumTaskKind.BACKGROUND_WORK
            } else {
                PdfiumTaskKind.USER_WORK
            }
        ) {
            // Double-checked AND cached inside the native task:
            // duplicates that queued while the first extraction ran
            // return its result instead of extracting the page
            // again. Caching on the caller thread after get()
            // raced the next queued duplicate, which could start
            // before the cache write landed.
            synchronized(textCache) { textCache[key] } ?: run {
                val extracted = extractTextPage(index, key.rotationQuarter)
                if (extracted != null) {
                    synchronized(textCache) { textCache[key] = extracted }
                }
                extracted
            }
        }
    }

    private fun extractTextPage(index: Int, rotationQuarter: Int): PdfTextPage? {
        val page = lib.FPDF_LoadPage(document, index) ?: return null
        try {
            val pageW = lib.FPDF_GetPageWidthF(page)
            val pageH = lib.FPDF_GetPageHeightF(page)
            val swapped = rotationQuarter % 2 != 0
            val deviceW = ((if (swapped) pageH else pageW) * TEXT_DEVICE_SCALE)
                .toInt().coerceAtLeast(1)
            val deviceH = ((if (swapped) pageW else pageH) * TEXT_DEVICE_SCALE)
                .toInt().coerceAtLeast(1)
            val textPage = lib.FPDFText_LoadPage(page)
                ?: return PdfTextPage.empty(index)
            try {
                val count = lib.FPDFText_CountChars(textPage)
                if (count <= 0) return PdfTextPage.empty(index)

                // Full text via FPDFText_GetText (UTF-16LE). PDFium inserts
                // synthetic line-break code units that CountChars does not
                // count; stripping CR/LF realigns it with the char indices.
                // If the realigned length still disagrees, FPDFText_GetUnicode
                // per char is the authoritative fallback.
                val nativeText = readFullText(textPage, count)
                val aligned = nativeText?.filter { it != '\r' && it != '\n' }
                val useNative = aligned != null && aligned.length == count

                val rawCells = ArrayList<PdfCharCell>(count)
                for (i in 0 until count) {
                    val ch = if (useNative) aligned[i]
                        else lib.FPDFText_GetUnicode(textPage, i).toChar()
                    val left = DoubleByReference()
                    val right = DoubleByReference()
                    val bottom = DoubleByReference()
                    val top = DoubleByReference()
                    val ok = lib.FPDFText_GetCharBox(textPage, i, left, right, bottom, top)
                    val cell = if (ok != 0) {
                        pageBoxToFraction(
                            page, deviceW, deviceH, rotationQuarter,
                            left.value, right.value, bottom.value, top.value
                        ).let { box ->
                            PdfCharCell(ch, box.left, box.top, box.right, box.bottom)
                        }
                    } else {
                        // Degenerate: the canonical builder repairs it
                        // against the previous cell, never the origin.
                        PdfCharCell(ch, 0f, 0f, 0f, 0f)
                    }
                    rawCells += cell
                }
                return PdfTextPage.build(
                    pageIndex = index,
                    rawCells = rawCells,
                    orientation = PdfReadingOrientation
                        .fromRotationQuarter(rotationQuarter)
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

    /** Converts a PDF user-space char box (bottom-left origin) to
     * display page fractions via the fixed-size device mapping. */
    private fun pageBoxToFraction(
        page: Pointer,
        deviceW: Int,
        deviceH: Int,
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
        lib.FPDF_PageToDevice(page, 0, 0, deviceW, deviceH, rotationQuarter, left, top, x1, y1)
        lib.FPDF_PageToDevice(page, 0, 0, deviceW, deviceH, rotationQuarter, right, bottom, x2, y2)
        return PdfRectF(
            left = min(x1.value, x2.value).toFloat() / deviceW,
            top = min(y1.value, y2.value).toFloat() / deviceH,
            right = max(x1.value, x2.value).toFloat() / deviceW,
            bottom = max(y1.value, y2.value).toFloat() / deviceH
        )
    }

    // ---- Outline ----

    fun outline(): List<PdfOutlineEntry> =
        onNative(PdfNativePriority.BACKGROUND, PdfiumTaskKind.BACKGROUND_WORK) {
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

    /**
     * Async tracked close (2.1.9): marks closed, cancels this
     * document's queued work, and queues the native close on the
     * global gate ahead of queued renders — then returns at
     * once. The old close blocked the composition thread for the
     * full in-flight render (which did not even know about the
     * close), widening the cross-document race window. The
     * running render now abandons through its pause callback,
     * which checks [closed]. Completion is tracked in
     * [closeFuture]/[awaitClosed]; because the gate is one
     * thread, a later open submitted after this close can never
     * run native code concurrently with it.
     */
    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        synchronized(textCache) { textCache.clear() }
        PdfiumNativeGate.gate.cancelQueued(this)
        SafeLog.d("Pdfium", "close queued pages=$pageCount")
        closeFuture = PdfiumNativeGate.gate.submit(
            this, CLOSE_RANK, PdfiumTaskKind.CLOSE
        ) {
            runCatching { lib.FPDF_CloseDocument(document) }
            // Only now may the block-read source go: PDFium
            // reads through it until the document is closed.
            runCatching { source?.close() }
            SafeLog.d("Pdfium", "close done pages=$pageCount")
        }
    }

    /** True when the native close has completed within [timeoutMs]. */
    fun awaitClosed(timeoutMs: Long): Boolean {
        val future = closeFuture ?: return closed.get()
        return runCatching {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val WHITE: Long = 0xFFFFFFFFL
        private const val MAX_TEXT_CACHE_ENTRIES = 32

        /** Device px per point for text extraction fractions. */
        private const val TEXT_DEVICE_SCALE = 16f

        /** Close grants ahead of every queued lane. */
        private const val CLOSE_RANK = -1

        /**
         * Null when PDFium is unavailable or the file cannot be
         * loaded. Never throws. The load itself runs on the
         * global gate thread (2.1.9): opening the next PDF while
         * the previous one still renders was the C4 race. The
         * caller (IO) blocks on the result, as before.
         */
        fun open(path: String): PdfiumDocument? =
            openDetailed(path).document

        /**
         * Open with a named error (2.1.12): FPDF_GetLastError
         * distinguishes password / corrupt / missing instead of
         * one generic failure, and the log carries the true file
         * size plus how long the open waited for the native gate
         * (a wedged queue vs a slow parse are different faults).
         */
        fun openDetailed(path: String): PdfOpenOutcome {
            val file = File(path)
            val sizeBytes = if (file.isFile) file.length() else -1L
            if (!file.isFile || sizeBytes <= 0L) {
                val error = pdfOpenErrorFor(
                    lastErrorCode = 0,
                    fileExists = file.isFile,
                    fileSizeBytes = sizeBytes.coerceAtLeast(0L)
                )
                SafeLog.w(
                    "Pdfium",
                    "open refused kind=${error.kind} " +
                        "size=$sizeBytes name=${file.name}"
                )
                return PdfOpenOutcome(null, error)
            }
            val lib = PdfiumLibrary.library()
                ?: return PdfOpenOutcome(
                    null,
                    PdfOpenError(
                        PdfOpenErrorKind.ENGINE_UNAVAILABLE,
                        "The PDF engine is not available on " +
                            "this PC. Open the file in your PDF " +
                            "reader instead."
                    )
                )
            val submittedAtMs = System.currentTimeMillis()
            val outcome = runCatching {
                PdfiumNativeGate.gate.submit(
                    null, PdfNativePriority.USER.rank,
                    PdfiumTaskKind.OPEN
                ) {
                    val gateWaitMs =
                        System.currentTimeMillis() - submittedAtMs
                    val loadStartedMs = System.currentTimeMillis()
                    // Block reads from Java, never the path into
                    // native code (2.1.18): FPDF_LoadDocument
                    // wants a UTF-8 path, JNA sent the JVM
                    // default charset, and every Bengali-named
                    // book arrived as '????' and failed. The
                    // source stays alive inside the document
                    // until its native close.
                    val source = PdfiumFileSource.open(file)
                    val document = source?.let {
                        lib.FPDF_LoadCustomDocument(
                            it.fileAccess, null
                        )
                    }
                    if (document == null) {
                        runCatching { source?.close() }
                        // No source = the file itself could not
                        // be read; GetLastError would be stale
                        // from an earlier load, so name it file.
                        val rawCode = if (source == null) {
                            2
                        } else {
                            runCatching {
                                lib.FPDF_GetLastError().toInt()
                            }.getOrDefault(1)
                        }
                        // 0 is FPDF_ERR_SUCCESS: a failed load
                        // reporting it is an unknown fault, and
                        // the user must never read "error 0".
                        val code = if (rawCode == 0) 1 else rawCode
                        val error = pdfOpenErrorFor(
                            code, fileExists = true,
                            fileSizeBytes = sizeBytes
                        )
                        SafeLog.w(
                            "Pdfium",
                            "open failed kind=${error.kind} " +
                                "lastError=$code size=$sizeBytes " +
                                "gateWaitMs=$gateWaitMs " +
                                "loadMs=" +
                                (System.currentTimeMillis() -
                                    loadStartedMs) +
                                " name=${file.name}"
                        )
                        return@submit PdfOpenOutcome(null, error)
                    }
                    val count = lib.FPDF_GetPageCount(document)
                    if (count <= 0) {
                        val code = runCatching {
                            lib.FPDF_GetLastError().toInt()
                        }.getOrDefault(6)
                        lib.FPDF_CloseDocument(document)
                        runCatching { source.close() }
                        val error = pdfOpenErrorFor(
                            if (code == 0) 6 else code,
                            fileExists = true,
                            fileSizeBytes = sizeBytes
                        )
                        SafeLog.w(
                            "Pdfium",
                            "open no pages kind=${error.kind} " +
                                "lastError=$code size=$sizeBytes " +
                                "gateWaitMs=$gateWaitMs " +
                                "name=${file.name}"
                        )
                        return@submit PdfOpenOutcome(null, error)
                    }
                    SafeLog.d(
                        "Pdfium",
                        "open done pages=$count size=$sizeBytes " +
                            "gateWaitMs=$gateWaitMs loadMs=" +
                            (System.currentTimeMillis() -
                                loadStartedMs) +
                            " name=${file.name}"
                    )
                    PdfOpenOutcome(
                        PdfiumDocument(
                            lib, document, count, source
                        ),
                        null
                    )
                }.get()
            }.getOrElse { failure ->
                SafeLog.w(
                    "Pdfium",
                    "open threw size=$sizeBytes name=${file.name}",
                    failure
                )
                PdfOpenOutcome(
                    null,
                    PdfOpenError(
                        PdfOpenErrorKind.UNKNOWN,
                        "This PDF could not be opened here: " +
                            (failure.message
                                ?: failure.javaClass.simpleName)
                    )
                )
            }
            return outcome
        }
    }
}

/** Result of [PdfiumDocument.openDetailed]: document or named error. */
data class PdfOpenOutcome(
    val document: PdfiumDocument?,
    val error: PdfOpenError?
)

/**
 * The Java side of FPDF_LoadCustomDocument (2.1.18): PDFium
 * asks for byte blocks, this reads them from the real file,
 * whose name never crosses into native code. One instance
 * per open document; [close] runs only after
 * FPDF_CloseDocument. Reads are synchronised even though
 * every native call already serialises on the gate thread —
 * the callback must never observe a half-moved file pointer
 * if a future caller leaves the gate.
 */
internal class PdfiumFileSource private constructor(
    private val file: RandomAccessFile,
    private val lengthBytes: Long
) : AutoCloseable {

    // Kept as fields, not locals: JNA callbacks and structures
    // handed to native code must stay reachable for as long
    // as PDFium can call them.
    private val getBlock = object : FpdfGetBlockCallback {
        override fun invoke(
            param: Pointer?,
            position: NativeLong,
            buffer: Pointer?,
            size: NativeLong
        ): Int {
            val offset = position.toLong()
            val count = size.toLong()
            if (buffer == null || offset < 0L || count < 0L ||
                offset > lengthBytes - count
            ) {
                return 0
            }
            if (count == 0L) return 1
            // PDFium asks for bounded blocks (its own read
            // sizes); refuse anything that cannot be one
            // honest byte array instead of truncating.
            if (count > Int.MAX_VALUE) return 0
            return synchronized(this@PdfiumFileSource) {
                runCatching {
                    val bytes = ByteArray(count.toInt())
                    file.seek(offset)
                    file.readFully(bytes)
                    buffer.write(0, bytes, 0, bytes.size)
                    1
                }.getOrDefault(0)
            }
        }
    }

    val fileAccess: FpdfFileAccess = FpdfFileAccess().apply {
        fileLen = NativeLong(lengthBytes)
        getBlock = this@PdfiumFileSource.getBlock
        param = null
        write()
    }

    override fun close() {
        runCatching { file.close() }
    }

    companion object {
        /**
         * Null when the file cannot be opened for reading, or
         * is larger than the platform's unsigned long can
         * name (4 GB on Windows — the FPDF_FILEACCESS limit
         * itself, named in the log instead of truncating).
         */
        fun open(file: File): PdfiumFileSource? {
            val length = file.length()
            val maxNamed = if (NativeLong.SIZE == 4) {
                0xFFFF_FFFFL
            } else {
                Long.MAX_VALUE
            }
            if (length <= 0L || length > maxNamed) {
                SafeLog.w(
                    "Pdfium",
                    "open source refused size=$length " +
                        "name=${file.name}"
                )
                return null
            }
            val raf = runCatching {
                RandomAccessFile(file, "r")
            }.getOrNull() ?: return null
            return PdfiumFileSource(raf, length)
        }
    }
}
