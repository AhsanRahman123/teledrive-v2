package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.performTextInput
import com.drdisagree.teledrive.desktop.ui.previewHeaderReserveDp
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfiumLibrary
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.presentation.components.FileInfoSheet
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/**
 * 2.1.18 viewer chrome (his 2.1.17 screenshots, items 1-2):
 *
 * PDF: one compact top bar, sibling tabs collapsed until the
 * Documents toggle asks, duplicated bottom page/zoom bar gone,
 * reading area measured >= 85% of a 1920x1080 window (preview
 * header included in the arithmetic).
 *
 * HTML info sheet: the same FileInfoSheet the PDF reference
 * shows — full height, scrollable, Close pinned and displayed
 * inside the window. The heavyweight page surface standing
 * down out of its rect is pinned by the pure-decision test in
 * HtmlRecoverySlice4Test; here the sheet geometry itself is
 * rendered and measured at 1920x1080 over a dimmed page area.
 *
 * Screenshots land in -Dchrome2118.proofDir when set, for
 * looking at, not just asserting.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalMaterial3Api::class)
class Chrome2118RenderTest {

    @After
    fun tearDown() {
        stopKoin()
    }

    private fun driveFile(
        id: String,
        name: String,
        local: File?,
        mime: String = "application/pdf"
    ) = DriveFile(
        id = id,
        folderId = "folder-1",
        name = name,
        sizeBytes = local?.length() ?: 17_200_000L,
        mimeType = mime,
        category = FileCategory.DOCUMENT,
        localPath = local?.absolutePath,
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
        createdAt = 1_700_000_000_000L,
        modifiedAt = 1_700_000_000_000L,
        addedAt = 1_700_000_100_000L
    )

    private fun pdfOnDisk(root: File, name: String): File {
        fun content(text: String): String {
            val stream = "BT /F1 24 Tf 72 720 Td ($text) Tj ET"
            return "<< /Length ${stream.length} >>\n" +
                "stream\n$stream\nendstream"
        }
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R 5 0 R 7 0 R] " +
                "/Count 3 >>",
            "<< /Type /Page /Parent 2 0 R " +
                "/MediaBox [0 0 612 792] " +
                "/Contents 4 0 R /Resources " +
                "<< /Font << /F1 9 0 R >> >> >>",
            content("First page heading"),
            "<< /Type /Page /Parent 2 0 R " +
                "/MediaBox [0 0 612 792] " +
                "/Contents 6 0 R /Resources " +
                "<< /Font << /F1 9 0 R >> >> >>",
            content("Second page heading"),
            "<< /Type /Page /Parent 2 0 R " +
                "/MediaBox [0 0 612 792] " +
                "/Contents 8 0 R /Resources " +
                "<< /Font << /F1 9 0 R >> >> >>",
            content("Third page heading"),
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
        return File(root, name).apply { writeBytes(pdf) }
    }

    private fun saveProof(image: ImageBitmap, name: String) {
        val dir = System.getProperty("chrome2118.proofDir")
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

    @Test
    fun pdfChromeAt1920ReadingOwnsHeightTabsCollapsible() {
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
        val root = Files.createTempDirectory("chrome2118")
            .toFile()
        val main = pdfOnDisk(root, "main.pdf")
        val siblings = listOf(
            driveFile("pdf-1", "main.pdf", main),
            driveFile("pdf-2", "sibling-two.pdf", main),
            driveFile("pdf-3", "sibling-three.pdf", main)
        )
        startKoin {
            modules(
                module {
                    single {
                        DocumentStateStore(
                            File(root, "document-state.json")
                        )
                    }
                }
            )
        }
        runDesktopComposeUiTest(width = 1920, height = 1080) {
            setContent {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    // The preview header's reserved height sits
                    // above the viewer, as in the real shell.
                    Box(
                        Modifier.size(1920.dp, 1080.dp)
                            .background(
                                MaterialTheme.colorScheme.surface
                            )
                            .padding(
                                top = PdfGear213
                                    .PREVIEW_HEADER_HEIGHT_DP.dp
                            )
                    ) {
                        PdfViewer(
                            file = siblings[0],
                            path = main.absolutePath,
                            folderDocuments = siblings
                        )
                    }
                }
            }
            waitForIdle()
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithText("of 3")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            waitForIdle()

            // Tabs collapsed by default: no sibling pills, the
            // counted Documents toggle is the one door.
            onNodeWithText("Documents (3)").assertIsDisplayed()
            assertTrue(
                "sibling tabs collapsed by default",
                onAllNodesWithText("sibling-two.pdf")
                    .fetchSemanticsNodes().isEmpty()
            )
            // Bottom duplicate gone: no "1 / 3" indicator and
            // exactly one zoom percent readout in the top row.
            assertTrue(
                "no bottom page indicator",
                onAllNodesWithText("1 / 3")
                    .fetchSemanticsNodes().isEmpty()
            )
            // "Reset 100%" also carries a %; the readout itself
            // is the bare "NN%" node, exactly one of it.
            val percents = onAllNodesWithText("%", substring = true)
                .fetchSemanticsNodes()
                .count { node ->
                    node.config
                        .getOrElse(
                            androidx.compose.ui.semantics
                                .SemanticsProperties.Text
                        ) { emptyList() }
                        .any {
                            it.text.matches(Regex("[0-9]+%"))
                        }
                }
            assertTrue(
                "one zoom readout, was $percents",
                percents == 1
            )

            // Measured reading height: from the toolbar row's
            // bottom edge to the window bottom, at 1920x1080.
            val toggle = onNodeWithText("Documents (3)")
                .fetchSemanticsNode()
            val toolbarBottom = toggle.boundsInRoot.bottom + 2f
            val reading = 1080f - toolbarBottom
            val fraction = reading / 1080f
            assertTrue(
                "reading fraction $fraction " +
                    "(toolbarBottom=$toolbarBottom) >= 0.85",
                fraction >= 0.85f
            )
            saveProof(
                onRoot().captureToImage(),
                "01-pdf-1920-compact-chrome.png"
            )

            // Two-way door: toggle opens the tabs row, toggle
            // closes it again and reading height returns.
            onNodeWithText("Documents (3)").performClick()
            waitForIdle()
            onNodeWithText("sibling-two.pdf").assertIsDisplayed()
            saveProof(
                onRoot().captureToImage(),
                "02-pdf-1920-tabs-open.png"
            )
            onNodeWithText("Documents (3)").performClick()
            waitForIdle()
            assertTrue(
                "tabs collapse again",
                onAllNodesWithText("sibling-two.pdf")
                    .fetchSemanticsNodes().isEmpty()
            )

            // First/last page and the zoom slider survived the
            // bottom-bar removal, inside More.
            onNodeWithContentDescription("More tools")
                .performClick()
            waitForIdle()
            onNodeWithText("First page").assertIsDisplayed()
            onNodeWithText("Last page").assertIsDisplayed()
            val menuRoots = onAllNodes(
                androidx.compose.ui.test.isRoot()
            ).fetchSemanticsNodes()
            saveProof(
                onAllNodes(androidx.compose.ui.test.isRoot())[
                    menuRoots.lastIndex
                ].captureToImage(),
                "03-pdf-1920-more-menu.png"
            )
            onNodeWithText("Last page").performClick()
            waitForIdle()
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithText("of 3")
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    @Test
    fun htmlInfoSheetFullHeightPinnedCloseAt1920() {
        val file = driveFile(
            "html-1", "bookmarks_10_31_26.html", null,
            mime = "text/html"
        )
        runDesktopComposeUiTest(width = 1920, height = 1080) {
            setContent {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    // Dimmed page area behind the sheet, as the
                    // dialog scrim leaves it once the heavyweight
                    // surface stands down out of its rect.
                    Box(
                        Modifier.fillMaxSize()
                            .background(Color(0xFF6B6B6B))
                    ) {
                        FileInfoSheet(
                            file = file,
                            folderPath = "11598_5",
                            onDismiss = {}
                        )
                    }
                }
            }
            waitForIdle()
            onNodeWithText("bookmarks_10_31_26.html")
                .assertIsDisplayed()
            onNodeWithText("11598_5").assertIsDisplayed()
            // Close pinned at the bottom of the sheet, inside
            // the window — never clipped by a grey stage.
            val close = onNodeWithText("Close")
            close.assertIsDisplayed()
            val bounds = close.fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Close inside 1920x1080: $bounds",
                bounds.bottom <= 1080f && bounds.top > 0f &&
                    bounds.right <= 1920f
            )
            // The Dialog is its own root; capture that root
            // (the sheet over its scrim), not the page root.
            val roots = onAllNodes(
                androidx.compose.ui.test.isRoot()
            ).fetchSemanticsNodes()
            saveProof(
                onAllNodes(androidx.compose.ui.test.isRoot())[
                    roots.lastIndex
                ].captureToImage(),
                "04-html-info-sheet-1920.png"
            )
        }
    }

    /**
     * 2.1.19 header band: before = guessed 64dp reserve,
     * after = measured title-row height; the PDF toolbar
     * sits directly under the share/info/3-dot row and the
     * page keeps the reclaimed height. TXT find is a
     * labelled button with a truthful count.
     */
    @Test
    fun pdfToolbarDirectlyUnderTitleRowBeforeAfter() {
        if (System.getenv("TELEDRIVE_PDFIUM_REQUIRED") == "1") {
            assertTrue(PdfiumLibrary.available)
        } else {
            assumeTrue(PdfiumLibrary.available)
        }
        val root = Files.createTempDirectory("chrome2119")
            .toFile()
        val main = pdfOnDisk(root, "main.pdf")
        val siblings = listOf(
            driveFile("pdf-1", "main.pdf", main),
            driveFile("pdf-2", "sibling-two.pdf", main)
        )
        startKoin {
            modules(
                module {
                    single {
                        DocumentStateStore(
                            File(root, "document-state.json")
                        )
                    }
                }
            )
        }
        val useMeasured = mutableStateOf(false)
        var measuredDp = 0f
        runDesktopComposeUiTest(width = 1920, height = 1080) {
            setContent {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    var measured by remember {
                        mutableStateOf<Float?>(null)
                    }
                    val density = LocalDensity.current
                    val reserve = if (useMeasured.value) {
                        previewHeaderReserveDp(false, measured)
                    } else {
                        64f
                    }
                    Box(
                        Modifier.size(1920.dp, 1080.dp)
                            .background(
                                MaterialTheme.colorScheme.surface
                            )
                    ) {
                        Box(
                            Modifier.fillMaxSize()
                                .padding(top = reserve.dp)
                        ) {
                            PdfViewer(
                                file = siblings[0],
                                path = main.absolutePath,
                                folderDocuments = siblings
                            )
                        }
                        TopAppBar(
                            title = { Text("main.pdf") },
                            actions = {
                                IconButton(onClick = {}) {
                                    Icon(
                                        Icons.Filled.Share,
                                        contentDescription = "Share"
                                    )
                                }
                                IconButton(onClick = {}) {
                                    Icon(
                                        Icons.Filled.Info,
                                        contentDescription = "Info"
                                    )
                                }
                                IconButton(onClick = {}) {
                                    Icon(
                                        Icons.Filled.MoreVert,
                                        contentDescription = "More"
                                    )
                                }
                            },
                            modifier = Modifier.onSizeChanged {
                                size ->
                                val h = with(density) {
                                    size.height.toDp().value
                                }
                                if (h > 0f) {
                                    measured = h
                                    measuredDp = h
                                }
                            }
                        )
                    }
                }
            }
            waitForIdle()
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithText("of 3")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            waitForIdle()
            val beforeTop = onNodeWithText("Documents (2)")
                .fetchSemanticsNode().boundsInRoot.top
            saveProof(
                onRoot().captureToImage(),
                "05-pdf-header-before-64dp-reserve.png"
            )
            useMeasured.value = true
            waitForIdle()
            val afterTop = onNodeWithText("Documents (2)")
                .fetchSemanticsNode().boundsInRoot.top
            saveProof(
                onRoot().captureToImage(),
                "06-pdf-header-after-measured.png"
            )
            assertTrue(
                "measured title row ${measuredDp}dp",
                measuredDp > 0f
            )
            assertTrue(
                "toolbar directly under title row: " +
                    "top=$afterTop measured=$measuredDp",
                afterTop - measuredDp <= 6f
            )
            assertTrue(
                "page reclaimed height: before=$beforeTop " +
                    "after=$afterTop",
                afterTop <= beforeTop
            )
            // Labelled Find in the PDF toolbar.
            onNodeWithText("Find").assertIsDisplayed()
        }
    }

    @Test
    fun txtFindLabelledWithTruthfulCount() {
        runDesktopComposeUiTest(width = 1200, height = 300) {
            var query = ""
            var open = false
            setContent {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    var findOpen by remember {
                        mutableStateOf(false)
                    }
                    var findQuery by remember {
                        mutableStateOf("")
                    }
                    var current by remember {
                        mutableStateOf(-1)
                    }
                    val text = "সমাজ-কর্ম ".repeat(14)
                    val matches = textFindMatches(
                        text, findQuery
                    )
                    DocumentZoomFindBar(
                        zoom = 1f,
                        onZoomChange = {},
                        findOpen = findOpen,
                        onFindOpenChange = { findOpen = it },
                        findQuery = findQuery,
                        onFindQueryChange = {
                            findQuery = it
                            current = -1
                        },
                        matchCount = matches.size,
                        currentMatch = current,
                        onFindStep = { direction ->
                            current = textFindStep(
                                current, matches.size, direction
                            )
                        }
                    )
                }
            }
            waitForIdle()
            onNodeWithText("Find").assertIsDisplayed()
                .performClick()
            waitForIdle()
            onAllNodes(androidx.compose.ui.test.hasSetTextAction())[0]
                .performTextInput("সমাজ কর্ম")
            waitForIdle()
            // Never "0 of 14": total until stepped, then 1-based.
            onNodeWithText("14 matches").assertIsDisplayed()
            onNodeWithContentDescription("Next match")
                .performClick()
            waitForIdle()
            onNodeWithText("1 of 14").assertIsDisplayed()
            saveProof(
                onRoot().captureToImage(),
                "07-txt-find-labelled-count.png"
            )
        }
    }
}
