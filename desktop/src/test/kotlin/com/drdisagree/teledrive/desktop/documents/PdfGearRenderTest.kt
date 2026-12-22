package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfiumLibrary
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/**
 * 2.1.13 PDFGear round render proof: the real PdfViewer over a
 * real (minimal) PDF, wide + narrow, light + dark. Every new
 * control is asserted displayed inside the window bounds —
 * nothing clipped off the row end (the alignment rule).
 */
@OptIn(ExperimentalTestApi::class)
class PdfGearRenderTest {

    @After
    fun tearDown() {
        stopKoin()
    }

    private fun pdfFile(root: File): Pair<DriveFile, File> {
        val pdf = (
            "%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n" +
                "2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n" +
                "3 0 obj<</Type/Page/Parent 2 0 R" +
                "/MediaBox[0 0 612 792]>>endobj\n" +
                "trailer<</Root 1 0 R>>\n%%EOF"
            ).toByteArray()
        val local = File(root, "book.pdf").apply { writeBytes(pdf) }
        val drive = DriveFile(
            id = "pdf-1",
            folderId = "folder-1",
            name = "book.pdf",
            sizeBytes = pdf.size.toLong(),
            mimeType = "application/pdf",
            category = FileCategory.DOCUMENT,
            localPath = local.absolutePath,
            contentHash = null,
            chatId = 1L,
            messageId = 1L,
            remoteFileId = "remote-1",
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

    private fun renderViewer(
        widthDp: Int,
        dark: Boolean,
        assertions: androidx.compose.ui.test.ComposeUiTest.() -> Unit
    ) {
        assumeTrue(
            "PDFium native unavailable on this host",
            PdfiumLibrary.available
        )
        val root = Files.createTempDirectory("pdfgear-render")
            .toFile()
        val (drive, local) = pdfFile(root)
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
        runDesktopComposeUiTest(
            width = widthDp,
            height = 900
        ) {
            setContent {
                MaterialTheme(
                    colorScheme = if (dark) {
                        darkColorScheme()
                    } else {
                        lightColorScheme()
                    }
                ) {
                    Box(Modifier.size(widthDp.dp, 900.dp)) {
                        PdfViewer(
                            file = drive,
                            path = local.absolutePath
                        )
                    }
                }
            }
            waitForIdle()
            // Document opens on a native thread; the bottom
            // bar appears once it lands.
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithContentDescription("First page")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            assertions()
        }
    }

    @Test
    fun wideLightShowsPdfGearControls() {
        renderViewer(widthDp = 1600, dark = false) {
            onNodeWithText("Single").assertIsDisplayed()
            onNodeWithText("Double").assertIsDisplayed()
            onNodeWithText("Continuous").assertIsDisplayed()
            onNodeWithContentDescription("Select tool")
                .assertIsDisplayed()
            onNodeWithContentDescription("Hand tool")
                .assertIsDisplayed()
            onNodeWithContentDescription("Screenshot")
                .assertIsDisplayed()
            onNodeWithContentDescription("Auto Scroll")
                .assertIsDisplayed()
            onNodeWithContentDescription("Slide Show")
                .assertIsDisplayed()
            onNodeWithContentDescription("First page")
                .assertIsDisplayed()
            onNodeWithContentDescription("Last page")
                .assertIsDisplayed()
            // Zoom % control present (top + bottom).
            assert(
                onAllNodesWithText("%", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            )
        }
    }

    @Test
    fun wideDarkShowsPdfGearControls() {
        renderViewer(widthDp = 1600, dark = true) {
            onNodeWithText("Single").assertIsDisplayed()
            onNodeWithContentDescription("Select tool")
                .assertIsDisplayed()
            onNodeWithContentDescription("Screenshot")
                .assertIsDisplayed()
        }
    }

    @Test
    fun narrowKeepsCoreAndOverflowsToMore() {
        renderViewer(widthDp = 600, dark = false) {
            // Select/Hand is core: always in the row.
            onNodeWithContentDescription("Select tool")
                .assertIsDisplayed()
            onNodeWithContentDescription("Hand tool")
                .assertIsDisplayed()
            // Layout segments overflow to More, never clip.
            assert(
                onAllNodesWithText("Single")
                    .fetchSemanticsNodes().isEmpty()
            )
            onNodeWithContentDescription("More tools")
                .assertIsDisplayed()
            // Bottom bar: first/last stay, slider to More.
            onNodeWithContentDescription("First page")
                .assertIsDisplayed()
            onNodeWithContentDescription("More zoom tools")
                .assertIsDisplayed()
            assert(
                onAllNodesWithContentDescription("Screenshot")
                    .fetchSemanticsNodes().isEmpty()
            )
        }
    }
}
