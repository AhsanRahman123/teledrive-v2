package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRenderRequest
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfiumDocument
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfiumLibrary
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 2.1.18 PDF-open slice: most of Pranto's PDFs failed with
 * "PDFium error 0" on Windows while a small ASCII-named PDF
 * opened. The failing set is Bengali-named books. Root cause:
 * FPDF_LoadDocument takes a UTF-8 path (fpdfview.h), but JNA
 * marshals a Kotlin String with the JVM default charset —
 * windows-1252 on his Java 17 Windows runtime — so every
 * Bengali character became '?' and PDFium was handed a path
 * that does not exist. The fix opens through
 * FPDF_LoadCustomDocument block reads from a Java
 * RandomAccessFile, so no path ever crosses into native code:
 * Bengali names, long names and MAX_PATH all stop mattering,
 * and a 60 MB book is still streamed, never loaded whole.
 */
class PdfOpen2118Test {

    private fun requirePdfium() {
        if (System.getenv("TELEDRIVE_PDFIUM_REQUIRED") == "1") {
            assertTrue(
                "PDFium native unavailable but required",
                PdfiumLibrary.available
            )
        } else {
            assumeTrue(
                "PDFium native unavailable on this host",
                PdfiumLibrary.available
            )
        }
    }

    private fun minimalPdfBytes(): ByteArray {
        val stream = "BT /F1 24 Tf 72 720 Td (First page) Tj ET"
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R " +
                "/MediaBox [0 0 612 792] /Contents 4 0 R " +
                "/Resources << /Font << /F1 5 0 R >> >> >>",
            "<< /Length ${stream.length} >>\n" +
                "stream\n$stream\nendstream",
            "<< /Type /Font /Subtype /Type1 " +
                "/BaseFont /Helvetica >>"
        )
        val out = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objects.forEachIndexed { index, body ->
            offsets += out.length
            out.append("${index + 1} 0 obj\n$body\nendobj\n")
        }
        val xrefAt = out.length
        out.append("xref\n0 ${objects.size + 1}\n")
        out.append("0000000000 65535 f \n")
        offsets.forEach {
            out.append(it.toString().padStart(10, '0'))
            out.append(" 00000 n \n")
        }
        out.append(
            "trailer\n<< /Size ${objects.size + 1} " +
                "/Root 1 0 R >>\nstartxref\n$xrefAt\n%%EOF\n"
        )
        return out.toString().toByteArray(Charsets.US_ASCII)
    }

    private fun openAndRenderFirstPage(file: File) {
        val outcome = PdfiumDocument.openDetailed(file.absolutePath)
        assertNull(
            "open error for ${file.name}: " +
                outcome.error?.message,
            outcome.error
        )
        val document = outcome.document
        assertNotNull("document for ${file.name}", document)
        document!!
        try {
            assertTrue(
                "page count for ${file.name}",
                document.pageCount > 0
            )
            val size = document.pageSizePoints(0, background = false)
            assertTrue(
                "page size for ${file.name}: $size",
                size.width > 0f && size.height > 0f
            )
            val rendered = document.render(
                PdfRenderRequest(
                    pageIndex = 0,
                    pixelWidth = 306,
                    pixelHeight = 396
                )
            )
            assertNotNull(
                "first page render for ${file.name}",
                rendered
            )
            assertEquals(306 * 396 * 4, rendered!!.bgra.size)
            // A real page is not a uniform blank: the seeded
            // text (or a scanned cover) leaves non-white pixels.
            assertTrue(
                "first page of ${file.name} rendered blank",
                rendered.bgra.any { it != 0xFF.toByte() }
            )
        } finally {
            document.close()
            assertTrue(
                "native close completed for ${file.name}",
                document.awaitClosed(10_000)
            )
        }
    }

    @Test
    fun bengaliNamedPdfOpensAndRendersFirstPage() {
        requirePdfium()
        val root = Files.createTempDirectory("pdf2118")
            .toFile()
        // The exact field shape: preview cache name is
        // "<fileId>-<original Bengali name>.pdf".
        val bengali = File(
            root,
            "9f3c-একান্ত নির্জনে (সম্পূর্ণ বই).pdf"
        )
        bengali.writeBytes(minimalPdfBytes())
        openAndRenderFirstPage(bengali)
        // Close must release the file handle: on Windows a
        // leaked RandomAccessFile would block delete/rename
        // of the preview cache copy forever.
        assertTrue(
            "closed PDF file deletable",
            bengali.delete()
        )
    }

    @Test
    fun asciiNamedPdfStillOpensAndRendersFirstPage() {
        requirePdfium()
        val root = Files.createTempDirectory("pdf2118")
            .toFile()
        val ascii = File(root, "9f3c-Small Manual.pdf")
        ascii.writeBytes(minimalPdfBytes())
        openAndRenderFirstPage(ascii)
    }

    @Test
    fun truncatedPdfFailsWithNamedErrorNotErrorZero() {
        requirePdfium()
        val root = Files.createTempDirectory("pdf2118")
            .toFile()
        val truncated = File(root, "9f3c-কাটা বই.pdf")
        truncated.writeBytes(
            minimalPdfBytes().copyOf(120)
        )
        val outcome =
            PdfiumDocument.openDetailed(truncated.absolutePath)
        assertNull(outcome.document)
        assertNotNull(outcome.error)
        assertTrue(
            "error names the fault: ${outcome.error?.message}",
            outcome.error?.message
                ?.contains("error 0") == false
        )
    }

    /**
     * Field-corpus proof (2.1.18 pass mark): when
     * TELEDRIVE_PDF_CORPUS_DIR points at a folder of real
     * PDFs, every one must open and render its first page.
     * Skipped in normal runs; the corpus itself is Pranto's
     * private library and is never committed.
     */
    @Test
    fun fieldCorpusEveryPdfOpensAndRendersFirstPage() {
        val corpusDir =
            System.getenv("TELEDRIVE_PDF_CORPUS_DIR")
        assumeTrue(
            "no field corpus configured",
            !corpusDir.isNullOrBlank()
        )
        requirePdfium()
        val pdfs = File(corpusDir!!)
            .listFiles { file ->
                file.isFile &&
                    file.name.endsWith(".pdf", ignoreCase = true)
            }
            ?.sortedBy { it.name }
            .orEmpty()
        assertTrue("corpus is not empty", pdfs.isNotEmpty())
        val failures = mutableListOf<String>()
        pdfs.forEach { pdf ->
            runCatching { openAndRenderFirstPage(pdf) }
                .onFailure { failure ->
                    failures += "${pdf.name}: " +
                        (failure.message
                            ?: failure.javaClass.simpleName)
                }
        }
        println(
            "PDF corpus: ${pdfs.size - failures.size}/" +
                "${pdfs.size} opened + first page rendered"
        )
        assertTrue(
            "corpus failures:\n" +
                failures.joinToString("\n"),
            failures.isEmpty()
        )
    }
}
