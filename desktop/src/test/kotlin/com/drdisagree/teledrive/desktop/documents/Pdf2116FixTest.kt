package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfiumLibrary
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/**
 * 2.1.16 PDF field-test round (shots 43-48): PDF opened at a
 * saved 127% with the page top / first line cut under the
 * toolbar, Single kept the cut, drag-select produced no
 * selection, and a sibling tab switch reopened at 140%
 * cropped. Pure geometry rules first, then the real
 * PdfViewer over seeded portrait PDFs carrying exactly
 * that saved state, with composed screenshots saved as
 * proof when -Dpdf2116.proofDir is set.
 */
class Pdf2116FixTest {

    @After
    fun tearDown() {
        stopKoin()
    }


    @OptIn(ExperimentalTestApi::class)
    @Test
    fun oversizedPageBoxStaysAtItsOffset() {
        // Planted-defect regression (shots 43-48): without
        // wrapContentSize TopStart unbounded, requiredSize
        // centres a page taller than the viewport and this
        // lands at y=-294 instead of y=12.
        var pos: Offset? = null
        runDesktopComposeUiTest(width = 1600, height = 900) {
            setContent {
                Box(Modifier.size(1600.dp, 728.dp)) {
                    Box(
                        modifier = Modifier.offset {
                            androidx.compose.ui.unit.IntOffset(282, 12)
                        },
                        contentAlignment =
                            androidx.compose.ui.Alignment.TopStart
                    ) {
                        Box(
                            Modifier
                                .align(androidx.compose.ui.Alignment.TopStart)
                                .wrapContentSize(androidx.compose.ui.Alignment.TopStart, unbounded = true)
                                .requiredSize(1036.dp, 1341.dp)
                                .onGloballyPositioned {
                                    pos = it.localToWindow(
                                        Offset.Zero
                                    )
                                }
                        )
                    }
                }
            }
            waitForIdle()
            assertEquals(Offset(282f, 12f), pos)
        }
    }

    // ---- pure geometry ----

    @Test
    fun framedPageTopKeepsPaddingBelowToolbar() {
        val layout = PdfContinuousLayout(
            pageSizes = listOf(
                PdfPageDisplaySize(1000, 1400),
                PdfPageDisplaySize(1000, 1400)
            ),
            viewportWidth = 1600,
            viewportHeight = 600,
            gapPx = 12,
            paddingPx = 12
        )
        // Page 1 framed: its top sits paddingPx below the
        // viewport top, never flush/cut.
        val scroll = layout.scrollYForPageTop(1)
        assertEquals(12, layout.pageTop(1) - scroll.toInt())
        assertEquals(0f, layout.scrollYForPageTop(0), 0.001f)
        assertEquals(12, layout.pageTop(0))
    }

    @Test
    fun pagedFramingKeepsPaddingAtTopAndLeft() {
        val layout = PdfPagedSpreadLayout(
            pageSizes = listOf(PdfPageDisplaySize(1400, 1900)),
            viewportWidth = 1600,
            viewportHeight = 600,
            gapPx = 16,
            paddingPx = 12
        )
        // Wider-than-viewport is false here (1400 < 1600):
        // centred horizontally, no pan.
        assertEquals(0f, layout.maxPanX, 0.001f)
        assertEquals(100f, layout.pageLeft(0, layout.maxPanX), 0.001f)
        // Taller than viewport: framed top is padding inside.
        assertEquals(12f, layout.pageTop(0, layout.maxPanY), 0.001f)
        // Far edge keeps the same surround at the bottom.
        assertEquals(
            600f - 12f - 1900f,
            layout.pageTop(0, -layout.maxPanY),
            0.001f
        )
        // A spread that fits stays centred, pan-free.
        val fits = PdfPagedSpreadLayout(
            pageSizes = listOf(PdfPageDisplaySize(400, 500)),
            viewportWidth = 1600,
            viewportHeight = 600,
            gapPx = 16,
            paddingPx = 12
        )
        assertEquals(0f, fits.maxPanY, 0.001f)
        assertEquals(50f, fits.pageTop(0, 0f), 0.001f)
    }

    @Test
    fun viewportResizeKeepsFramedEdge() {
        // Viewport shrink (bottom bar appears): pan grows by
        // half the shrink so the framed edge does not move.
        assertEquals(
            730f,
            pdfPanForViewportResize(700f, 660, 600),
            0.001f
        )
        assertEquals(
            700f,
            pdfPanForViewportResize(700f, 0, 600),
            0.001f
        )
    }

    @Test
    fun zoomPercentRoundsAndStepsNeverStick() {
        val dpi = 4f / 3f
        // The 119% readout: a scale minted for 120% must read
        // 120, and zoom-in from there must move to 130.
        val scale120 = PdfGeometry.scaleForPercent(120, dpi)
        assertEquals(120, PdfGeometry.zoomPercent(scale120, dpi))
        assertEquals(
            120,
            PdfGear213.displayPercent(
                PdfFitMode.CUSTOM, 1.2f, scale120, dpi,
                viewportKnown = true, pageSizeKnown = true
            )
        )
        assertEquals(130, PdfViewerMath.zoomStepPercent(120, 1))
        assertEquals(110, PdfViewerMath.zoomStepPercent(120, -1))
        assertEquals(120, PdfViewerMath.zoomStepPercent(128, -1))
        assertEquals(128, PdfGeometry.zoomPercent(
            PdfGeometry.scaleForPercent(128, dpi), dpi
        ))
    }

    @Test
    fun fitScaleWithPaddingInsetLeavesSurround() {
        // Viewer fit geometry: viewport minus 2x padding.
        val scale = PdfGeometry.fitScale(
            PdfFitMode.WIDTH, 612f, 792f,
            viewW = 1920f - 30f, viewH = 550f - 30f,
            dpiScale = 4f / 3f
        )
        val (w, _) = PdfGeometry.displaySize(612f, 792f, scale)
        assertTrue("fit width leaves padding: $w", w <= 1890)
        val pageScale = PdfGeometry.fitScale(
            PdfFitMode.PAGE, 612f, 792f,
            viewW = 1920f - 30f, viewH = 550f - 30f,
            dpiScale = 4f / 3f
        )
        val (_, h) = PdfGeometry.displaySize(612f, 792f, pageScale)
        assertTrue("fit page leaves padding: $h", h <= 520)
    }

    // ---- real viewer over seeded PDFs ----

    private fun seededPdf(
        root: File,
        id: String,
        name: String,
        heading: String
    ): Pair<DriveFile, File> {
        val lines = listOf(
            heading,
            "A software utility to rename files and folders",
            "Copyright seeded fixture 2008-2025",
            "Version: 4.1.1",
            "First body line for drag selection proof.",
            "Second body line for drag selection proof.",
            "Third body line for drag selection proof."
        )
        val stream = buildString {
            append("BT /F1 28 Tf 72 720 Td ")
            lines.forEachIndexed { index, line ->
                if (index > 0) append("0 -44 Td ")
                append("(${line.replace("(", "\\(")
                    .replace(")", "\\)")}) Tj ")
            }
            append("ET")
        }
        fun content(): String =
            "<< /Length ${stream.length} >>\n" +
                "stream\n$stream\nendstream"
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R 5 0 R] /Count 2 >>",
            "<< /Type /Page /Parent 2 0 R " +
                "/MediaBox [0 0 612 792] " +
                "/Contents 4 0 R /Resources " +
                "<< /Font << /F1 7 0 R >> >> >>",
            content(),
            "<< /Type /Page /Parent 2 0 R " +
                "/MediaBox [0 0 612 792] " +
                "/Contents 6 0 R /Resources " +
                "<< /Font << /F1 7 0 R >> >> >>",
            content(),
            "<< /Type /Font /Subtype /Type1 " +
                "/BaseFont /Helvetica >>"
        )
        val pdf = buildString {
            append("%PDF-1.4\n")
            objects.forEachIndexed { index, body ->
                append("${index + 1} 0 obj\n$body\nendobj\n")
            }
            append("trailer << /Root 1 0 R >>\n%%EOF")
        }.toByteArray()
        val local = File(root, name).apply { writeBytes(pdf) }
        val drive = DriveFile(
            id = id,
            folderId = "folder-1",
            name = name,
            sizeBytes = pdf.size.toLong(),
            mimeType = "application/pdf",
            category = FileCategory.DOCUMENT,
            localPath = local.absolutePath,
            contentHash = null,
            chatId = 1L,
            messageId = 1L,
            remoteFileId = "remote-$id",
            remoteUniqueId = null,
            backupState = BackupState.BACKED_UP,
            isHidden = false,
            isArchived = false,
            isFavorite = false,
            isEncrypted = false,
            width = null,
            height = null,
            durationMs = null,
            trashedAt = null,
            createdAt = 0,
            modifiedAt = 0,
            addedAt = 0
        )
        return drive to local
    }

    private fun saveProof(image: ImageBitmap, name: String) {
        val dir = System.getProperty("pdf2116.proofDir")
            ?: return
        val pixels = image.toPixelMap()
        val buffered = BufferedImage(
            image.width, image.height,
            BufferedImage.TYPE_INT_RGB
        )
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                val c = pixels[x, y]
                buffered.setRGB(
                    x, y,
                    ((c.red * 255).toInt() shl 16) or
                        ((c.green * 255).toInt() shl 8) or
                        (c.blue * 255).toInt()
                )
            }
        }
        val out = File(dir, name)
        out.parentFile?.mkdirs()
        ImageIO.write(buffered, "png", out)
    }

    /** Dark glyph pixels in a region: [count, minY, minX, maxX]. */
    private fun darkPixels(
        image: ImageBitmap,
        yFrom: Int,
        yTo: Int
    ): IntArray {
        val pixels = image.toPixelMap()
        var count = 0
        var minY = Int.MAX_VALUE
        var minX = Int.MAX_VALUE
        var maxX = -1
        for (y in yFrom until minOf(yTo, image.height)) {
            for (x in 0 until image.width) {
                val c = pixels[x, y]
                if (c.red < 0.25f && c.green < 0.25f &&
                    c.blue < 0.25f
                ) {
                    count++
                    if (y < minY) minY = y
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                }
            }
        }
        return intArrayOf(count, minY, minX, maxX)
    }

    /** Selection-band pixels (primary at 35% over white). */
    private fun selectionPixels(image: ImageBitmap): Int {
        val pixels = image.toPixelMap()
        var count = 0
        for (y in 180 until image.height) {
            for (x in 0 until image.width) {
                val c = pixels[x, y]
                // Light-scheme primary (purple) at 35%
                // over the white page.
                if (c.red in 0.65f..0.92f &&
                    c.blue > c.red + 0.03f &&
                    c.green < c.red - 0.02f
                ) {
                    count++
                }
            }
        }
        return count
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun openSingleTabSwitchAndDragSelectKeepPageTopVisible() {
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
        val root = Files.createTempDirectory("pdf2116")
            .toFile()
        val first = seededPdf(
            root, "pdf-a", "BRU_Manual.pdf", "Seeded Manual"
        )
        val second = seededPdf(
            root, "pdf-b", "BRUChangelog.pdf", "Seeded Changelog"
        )
        // Field-test shape: custom zoom, continuous, first
        // page at offset 0 — page taller than viewport.
        val store = DocumentStateStore(
            File(root, "document-state.json")
        )
        store.save(
            first.first.id,
            DocumentViewState(
                page = 0,
                firstVisiblePage = 0,
                scrollOffsetFraction = 0f,
                zoom = 1.27f,
                continuous = true,
                fitMode = PdfFitMode.CUSTOM.name,
                scrollXFraction = 0f
            )
        )
        store.save(
            second.first.id,
            DocumentViewState(
                page = 0,
                firstVisiblePage = 0,
                scrollOffsetFraction = 0f,
                zoom = 1.40f,
                continuous = true,
                fitMode = PdfFitMode.CUSTOM.name,
                scrollXFraction = 0f
            )
        )
        startKoin {
            modules(module { single { store } })
        }
        runDesktopComposeUiTest(width = 1600, height = 900) {
            setContent {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    var current by remember {
                        mutableStateOf(first)
                    }
                    Box(Modifier.size(1600.dp, 900.dp)) {
                        PdfViewer(
                            file = current.first,
                            path = current.second.absolutePath,
                            folderDocuments = listOf(
                                first.first, second.first
                            ),
                            onOpenDocument = { opened ->
                                current =
                                    if (opened.id == first.first.id) {
                                        first
                                    } else {
                                        second
                                    }
                            }
                        )
                    }
                }
            }
            waitForIdle()
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithContentDescription("First page")
                    .fetchSemanticsNodes().isNotEmpty() &&
                    onAllNodesWithText("127%")
                        .fetchSemanticsNodes().isNotEmpty()
            }
            // Heading glyphs land below the toolbar, whole:
            // dark pixels exist in the page region and the
            // first glyph row is not at the viewport edge.
            waitUntil(timeoutMillis = 15_000) {
                darkPixels(
                    onRoot().captureToImage(), 150, 500
                )[0] > 500
            }
            var image = onRoot().captureToImage()
            saveProof(image, "01-open-127-page-top.png")
            val open = darkPixels(image, 150, 500)
            assertTrue(
                "heading visible on open, dark=${open[0]}",
                open[0] > 500
            )

            // Drag across the heading line: selection bands
            // must appear (pending-model resolution included).
            fun dragSelectAndAssert(label: String) {
                val shot = onRoot().captureToImage()
                val dark = darkPixels(shot, 150, 520)
                assertTrue(
                    "$label heading found for drag",
                    dark[0] > 300 && dark[3] > dark[2] + 80
                )
                val y = (dark[1] + 10).toFloat()
                onRoot().performMouseInput {
                    moveTo(Offset(dark[2].toFloat() + 4f, y))
                    press()
                    moveBy(
                        Offset(
                            (dark[3] - dark[2]).toFloat() * 0.8f,
                            6f
                        ),
                        delayMillis = 120
                    )
                    release()
                }
                waitUntil(timeoutMillis = 15_000) {
                    selectionPixels(
                        onRoot().captureToImage()
                    ) > 400
                }
                val after = onRoot().captureToImage()
                assertTrue(
                    "$label selection bands visible: " +
                        selectionPixels(after),
                    selectionPixels(after) > 400
                )
            }
            dragSelectAndAssert("continuous")
            saveProof(
                onRoot().captureToImage(),
                "02-drag-select-continuous.png"
            )

            // Single: page top stays framed with padding,
            // exactly the layout segment the field test used.
            onNodeWithText("Single").performClick()
            waitForIdle()
            waitUntil(timeoutMillis = 15_000) {
                darkPixels(
                    onRoot().captureToImage(), 150, 500
                )[0] > 500
            }
            image = onRoot().captureToImage()
            saveProof(image, "03-single-page-top.png")
            assertTrue(
                "heading visible in Single",
                darkPixels(image, 150, 500)[0] > 500
            )
            dragSelectAndAssert("single")
            saveProof(
                onRoot().captureToImage(),
                "04-drag-select-single.png"
            )

            // Sibling tab switch: 140% saved state frames its
            // page top, and drag-select works on the new tab
            // (the stale gesture-owner failure).
            onNodeWithText("BRUChangelog.pdf").performClick()
            waitForIdle()
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithText("140%")
                    .fetchSemanticsNodes().isNotEmpty() &&
                    darkPixels(
                        onRoot().captureToImage(), 150, 520
                    )[0] > 500
            }
            image = onRoot().captureToImage()
            saveProof(image, "05-tabswitch-140-page-top.png")
            assertTrue(
                "heading visible after tab switch",
                darkPixels(image, 150, 520)[0] > 500
            )
            dragSelectAndAssert("tabswitch")
            saveProof(
                onRoot().captureToImage(),
                "06-drag-select-tabswitch.png"
            )
        }
    }
}
