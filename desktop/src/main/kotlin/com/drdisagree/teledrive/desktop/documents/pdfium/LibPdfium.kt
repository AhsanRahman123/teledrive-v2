package com.drdisagree.teledrive.desktop.documents.pdfium

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.NativeLong
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.ptr.DoubleByReference
import com.sun.jna.ptr.IntByReference

/**
 * JNA binding for PDFium (bblanchon/pdfium-binaries, chromium/8193), modelled
 * on the proven P6 probe harness (PdfiumProbe.kt).
 *
 * Every signature was verified against the real headers shipped in the
 * chromium/8193 release archives (include/fpdfview.h, fpdf_progressive.h,
 * fpdf_text.h, fpdf_doc.h, fpdf_annot.h, fpdf_edit.h, fpdf_save.h). Where the
 * headers disagreed with earlier assumptions, the headers won:
 *  - the progressive-render continue call is `FPDF_RenderPage_Continue`,
 *    not `FPDF_RenderPageBitmap_Continue`;
 *  - the char-box call is `FPDFText_GetCharBox` (capital B);
 *  - there is no `FPDFBookmark_GetDestIndex` — a bookmark's page comes from
 *    `FPDFBookmark_GetDest` + `FPDFDest_GetDestPageIndex`;
 *  - the attachment-points append call is `FPDFAnnot_AppendAttachmentPoints`
 *    (plural), and `FPDFAnnot_SetAttachmentPoints` takes a quad index;
 *  - annotation subtypes: HIGHLIGHT = 9, UNDERLINE = 10 (11 is SQUIGGLY);
 *  - IFSDK_PAUSE has a third field (`user`) after the callback.
 */
// Plain Library (cdecl), never StdCallLibrary: stdcall is a
// Windows-only calling convention and JNA refuses it on
// Linux/macOS ("Unrecognized calling convention: 63"), which
// made PDFium unavailable on every non-Windows host while the
// Windows render proof stayed green (CI 2026-12-24). PDFium's
// FPDF_* exports are cdecl, and Win64 has a single calling
// convention, so this is also correct for pdfium.dll. The
// callbacks below are plain Callback (cdecl) to match.
interface LibPdfium : Library {

    fun FPDF_InitLibrary()
    fun FPDF_DestroyLibrary()

    fun FPDF_LoadDocument(filePath: String, password: String?): Pointer?

    /**
     * fpdfview.h: load through [FpdfFileAccess] block reads.
     * The open path uses this, never FPDF_LoadDocument: that
     * call takes a UTF-8 path, but JNA marshals a String with
     * the JVM default charset (windows-1252 on the Java 17
     * Windows runtime), so a Bengali file name reached PDFium
     * as '????' and most of Pranto's PDFs failed to open
     * (2.1.18 field test, 19/19 Bengali-named books). Block
     * reads keep the path in Java entirely — name encoding,
     * long names and MAX_PATH cannot break the open, and the
     * file is streamed, not loaded whole.
     */
    fun FPDF_LoadCustomDocument(
        fileAccess: FpdfFileAccess,
        password: String?
    ): Pointer?

    /** fpdfview.h: last load error (2 file, 3 format,
     * 4 password, 5 security, 6 page). Read immediately after a
     * failed load on the same thread. C unsigned long, so
     * NativeLong: a JNA Long read 64 bits of a 32-bit Windows
     * return value. */
    fun FPDF_GetLastError(): NativeLong
    fun FPDF_CloseDocument(document: Pointer)
    fun FPDF_GetPageCount(document: Pointer): Int
    fun FPDF_LoadPage(document: Pointer, pageIndex: Int): Pointer?
    fun FPDF_ClosePage(page: Pointer)
    fun FPDF_GetPageWidthF(page: Pointer): Float
    fun FPDF_GetPageHeightF(page: Pointer): Float

    fun FPDFBitmap_Create(width: Int, height: Int, alpha: Int): Pointer?
    fun FPDFBitmap_FillRect(
        bitmap: Pointer, left: Int, top: Int, width: Int, height: Int, color: Long
    ): Int
    fun FPDFBitmap_GetBuffer(bitmap: Pointer): Pointer?
    fun FPDFBitmap_GetStride(bitmap: Pointer): Int
    fun FPDFBitmap_Destroy(bitmap: Pointer)

    fun FPDF_RenderPageBitmap(
        bitmap: Pointer, page: Pointer,
        startX: Int, startY: Int, sizeX: Int, sizeY: Int,
        rotate: Int, flags: Int
    )

    fun FPDF_RenderPageBitmap_Start(
        bitmap: Pointer, page: Pointer,
        startX: Int, startY: Int, sizeX: Int, sizeY: Int,
        rotate: Int, flags: Int, pause: Pointer?
    ): Int

    /** Real export name in fpdf_progressive.h (see class doc). */
    fun FPDF_RenderPage_Continue(page: Pointer, pause: Pointer?): Int
    fun FPDF_RenderPage_Close(page: Pointer)

    fun FPDF_PageToDevice(
        page: Pointer,
        startX: Int, startY: Int, sizeX: Int, sizeY: Int,
        rotate: Int, pageX: Double, pageY: Double,
        deviceX: IntByReference, deviceY: IntByReference
    ): Int

    fun FPDF_DeviceToPage(
        page: Pointer,
        startX: Int, startY: Int, sizeX: Int, sizeY: Int,
        rotate: Int, deviceX: Int, deviceY: Int,
        pageX: DoubleByReference, pageY: DoubleByReference
    ): Int

    // ---- Text (fpdf_text.h) ----

    fun FPDFText_LoadPage(page: Pointer): Pointer?
    fun FPDFText_ClosePage(textPage: Pointer)
    fun FPDFText_CountChars(textPage: Pointer): Int

    /** Writes UTF-16LE code units into [result] (a [com.sun.jna.Memory]). */
    fun FPDFText_GetText(textPage: Pointer, startIndex: Int, count: Int, result: Pointer): Int
    fun FPDFText_GetUnicode(textPage: Pointer, index: Int): Int

    fun FPDFText_GetCharBox(
        textPage: Pointer, index: Int,
        left: DoubleByReference, right: DoubleByReference,
        bottom: DoubleByReference, top: DoubleByReference
    ): Int

    fun FPDFText_CountRects(textPage: Pointer, startIndex: Int, count: Int): Int

    fun FPDFText_GetRect(
        textPage: Pointer, rectIndex: Int,
        left: DoubleByReference, top: DoubleByReference,
        right: DoubleByReference, bottom: DoubleByReference
    ): Int

    // ---- Bookmarks / outline (fpdf_doc.h) ----

    fun FPDFBookmark_GetFirstChild(document: Pointer, bookmark: Pointer?): Pointer?
    fun FPDFBookmark_GetNextSibling(document: Pointer, bookmark: Pointer): Pointer?

    /** Returns the title size in bytes including the UTF-16LE NUL terminator. */
    fun FPDFBookmark_GetTitle(bookmark: Pointer, buffer: Pointer?, bufferLength: Long): Long
    fun FPDFBookmark_GetDest(document: Pointer, bookmark: Pointer): Pointer?
    fun FPDFDest_GetDestPageIndex(document: Pointer, dest: Pointer): Int

    // ---- Annotations (fpdf_annot.h, fpdf_edit.h) ----

    fun FPDFPage_CreateAnnot(page: Pointer, subtype: Int): Pointer?
    fun FPDFPage_CloseAnnot(annot: Pointer)
    fun FPDFAnnot_SetRect(annot: Pointer, rect: FsRectF): Int
    fun FPDFAnnot_SetColor(
        annot: Pointer, colorType: Int, r: Int, g: Int, b: Int, a: Int
    ): Int
    fun FPDFAnnot_SetAttachmentPoints(annot: Pointer, quadIndex: Long, quadPoints: FsQuadPointsF): Int
    fun FPDFAnnot_AppendAttachmentPoints(annot: Pointer, quadPoints: FsQuadPointsF): Int
    fun FPDFPage_GenerateContent(page: Pointer): Int
    fun FPDFPage_GetAnnotCount(page: Pointer): Int
    fun FPDFPage_GetAnnot(page: Pointer, index: Int): Pointer?
    fun FPDFPage_RemoveAnnot(page: Pointer, index: Int): Int
    fun FPDFAnnot_GetSubtype(annot: Pointer): Int
    fun FPDFAnnot_GetRect(annot: Pointer, rect: FsRectF): Int

    // ---- Save (fpdf_save.h) ----

    fun FPDF_SaveAsCopy(document: Pointer, fileWrite: FpdfFileWrite, flags: Long): Int

    companion object {
        const val RENDER_TOBECONTINUED = 1
        const val RENDER_DONE = 2
        const val RENDER_FAILED = 3

        /** fpdfview.h render flag: render annotations. */
        const val FLAG_ANNOT = 0x01

        const val ANNOT_HIGHLIGHT = 9
        const val ANNOT_UNDERLINE = 10

        /** FPDFANNOT_COLORTYPE_Color. */
        const val ANNOT_COLOR_TYPE_COLOR = 0
    }
}

/** FS_RECTF (fpdfview.h): left/top/right/bottom floats. */
class FsRectF : Structure() {
    @JvmField var left: Float = 0f
    @JvmField var top: Float = 0f
    @JvmField var right: Float = 0f
    @JvmField var bottom: Float = 0f

    override fun getFieldOrder() = listOf("left", "top", "right", "bottom")
}

/** FS_QUADPOINTSF (fpdfview.h): four (x, y) float points. */
class FsQuadPointsF : Structure() {
    @JvmField var x1: Float = 0f
    @JvmField var y1: Float = 0f
    @JvmField var x2: Float = 0f
    @JvmField var y2: Float = 0f
    @JvmField var x3: Float = 0f
    @JvmField var y3: Float = 0f
    @JvmField var x4: Float = 0f
    @JvmField var y4: Float = 0f

    override fun getFieldOrder() =
        listOf("x1", "y1", "x2", "y2", "x3", "y3", "x4", "y4")
}

/**
 * IFSDK_PAUSE (fpdf_progressive.h), exactly as the P6 probe proved it, plus
 * the header's trailing `user` pointer field.
 */
/** The NeedToPauseNow callback of [IfsdkPause] (top-level: a nested type
 *  named like the field is a conflicting declaration in Kotlin). */
interface IfsdkPauseCallback : Callback {
    /** Non-zero = pause now. */
    fun invoke(pause: Pointer?): Int
}

class IfsdkPause : Structure() {
    @JvmField var version: Int = 1
    @JvmField var NeedToPauseNow: IfsdkPauseCallback? = null
    @JvmField var user: Pointer? = null

    override fun getFieldOrder() = listOf("version", "NeedToPauseNow", "user")
}

/**
 * The m_GetBlock callback of [FpdfFileAccess] (fpdfview.h):
 * fill [buffer] with [size] bytes starting at [position];
 * non-zero on success. Position/size are C unsigned long.
 */
interface FpdfGetBlockCallback : Callback {
    fun invoke(
        param: Pointer?,
        position: NativeLong,
        buffer: Pointer?,
        size: NativeLong
    ): Int
}

/**
 * FPDF_FILEACCESS (fpdfview.h): file length, block reader,
 * opaque param. Must stay alive, with its callback, for the
 * whole life of the document PDFium opened through it.
 */
class FpdfFileAccess : Structure() {
    @JvmField var fileLen: NativeLong = NativeLong(0)
    @JvmField var getBlock: FpdfGetBlockCallback? = null
    @JvmField var param: Pointer? = null

    override fun getFieldOrder() =
        listOf("fileLen", "getBlock", "param")
}

/** The WriteBlock callback of [FpdfFileWrite]. */
interface FpdfWriteBlockCallback : Callback {
    /** Non-zero on success, zero on error. */
    fun invoke(self: Pointer?, data: Pointer?, size: Long): Int
}

/** FPDF_FILEWRITE (fpdf_save.h): version + WriteBlock callback. */
class FpdfFileWrite : Structure() {
    @JvmField var version: Int = 1
    @JvmField var WriteBlock: FpdfWriteBlockCallback? = null

    override fun getFieldOrder() = listOf("version", "WriteBlock")
}
