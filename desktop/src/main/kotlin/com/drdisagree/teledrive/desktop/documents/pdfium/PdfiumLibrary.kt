package com.drdisagree.teledrive.desktop.documents.pdfium

import com.drdisagree.teledrive.core.common.SafeLog
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Availability of the PDFium engine (Phase 7, spec Part 8), shaped like
 * [com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback]: lazy load,
 * bundled natives preferred, [available] never throws.
 *
 * The bundled library lives in the compose app-resources subdir "pdfium"
 * (packaged by the preparePdfiumNatives tasks in desktop/build.gradle.kts
 * from the pinned bblanchon/pdfium-binaries chromium/8193 release — the same
 * build family the P6 probe proved). `FPDF_InitLibrary` runs exactly once,
 * on the first successful load.
 */
object PdfiumLibrary {

    private val initialized = AtomicBoolean(false)

    private val lib: LibPdfium? by lazy {
        runCatching { createLib() }
            .onFailure { SafeLog.w(TAG, "PDFium unavailable: ${it.message}") }
            .getOrNull()
    }

    val available: Boolean get() = lib != null

    internal fun library(): LibPdfium? = lib

    private fun createLib(): LibPdfium? {
        bundledDir()?.let { dir ->
            NativeLibrary.addSearchPath("pdfium", dir.absolutePath)
        }
        val loaded = Native.load("pdfium", LibPdfium::class.java)
        if (initialized.compareAndSet(false, true)) {
            runCatching { loaded.FPDF_InitLibrary() }
                .onFailure {
                    initialized.set(false)
                    throw it
                }
        }
        return loaded
    }

    /** The bundled "pdfium" resources dir, when it holds this OS's library. */
    private fun bundledDir(): File? {
        val root = System.getProperty("compose.application.resources.dir")
            ?.let { File(it, "pdfium") }
            ?: return null
        val file = File(root, nativeFileName())
        return root.takeIf { file.exists() }
    }

    internal fun nativeFileName(): String {
        val os = System.getProperty("os.name").lowercase()
        return when {
            os.contains("win") -> "pdfium.dll"
            os.contains("mac") || os.contains("darwin") -> "libpdfium.dylib"
            else -> "libpdfium.so"
        }
    }

    private const val TAG = "PdfiumLibrary"
}
