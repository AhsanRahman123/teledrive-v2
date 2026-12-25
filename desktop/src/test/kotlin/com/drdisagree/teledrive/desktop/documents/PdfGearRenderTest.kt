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
import androidx.compose.ui.test.performClick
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
        // Real 3-page text PDF (2026-12-24): the old fixture
        // was one blank page, so blank renders, cropped tops
        // and dead selection all passed it.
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
        if (System.getenv("TELEDRIVE_PDFIUM_REQUIRED") == "1") {
            // CI: fail, never skip (2026-12-24 — this test
            // skipped by construction for two releases while
            // cited as render proof).
            org.junit.Assert.assertTrue(
                "PDFium native unavailable but required",
                PdfiumLibrary.available
            )
        } else {
            assumeTrue(
                "PDFium native unavailable on this host",
                PdfiumLibrary.available
            )
        }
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
            // Document opens on a native thread; the page
            // count in the one top row appears once it lands
            // (2.1.18: no duplicated bottom bar).
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithText("of 3")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            assertions()
        }
    }

    @Test
    fun wideLightShowsPdfGearControls() {
        // 1700dp, not 1600: Slide Show's entry is 1568dp by
        // the default group widths, but the plan re-plans from
        // measured widths and font metrics differ per OS —
        // on Linux the measured layout/tools/zoom groups run
        // ~34dp wider in total, pushing Slide Show to a
        // 1602dp entry and correctly into More at 1600
        // (CI 2026-12-24, once PDFium loaded there at all).
        // Overflow-at-width is pinned by the narrow test and
        // the plan unit tests; this test proves every control
        // displays when the row truly fits it.
        renderViewer(widthDp = 1700, dark = false) {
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
            // First/last page moved into More (2.1.18); the
            // bottom duplicate is gone, so exactly one zoom
            // readout and no "1 / 3" bottom indicator.
            org.junit.Assert.assertTrue(
                "no bottom page indicator",
                onAllNodesWithText("1 / 3")
                    .fetchSemanticsNodes().isEmpty()
            )
            // Zoom % control present (top row only).
            org.junit.Assert.assertTrue(
                "zoom percent control present",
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
            org.junit.Assert.assertTrue(
                "layout segments overflow to More at 600dp",
                onAllNodesWithText("Single")
                    .fetchSemanticsNodes().isEmpty()
            )
            onNodeWithContentDescription("More tools")
                .assertIsDisplayed()
            // No bottom bar (2.1.18): first/last and the zoom
            // slider live in the always-present More menu.
            onNodeWithContentDescription("More tools")
                .assertIsDisplayed()
            org.junit.Assert.assertTrue(
                "Screenshot waits in More below its 644dp entry",
                onAllNodesWithContentDescription("Screenshot")
                    .fetchSemanticsNodes().isEmpty()
            )
        }
    }

    @Test
    fun layoutSwitchKeepsPercentAndOneSegmentLit() {
        renderViewer(widthDp = 1600, dark = false) {
            // Percent readout(s) before the switch.
            fun percents(): List<String> =
                onAllNodesWithText("%", substring = true)
                    .fetchSemanticsNodes()
                    .mapNotNull { node ->
                        node.config
                            .getOrElse(
                                androidx.compose.ui.semantics
                                    .SemanticsProperties.Text
                            ) { emptyList() }
                            .firstOrNull()?.text
                    }
                    .filter { it.endsWith("%") }
            val before = percents().toSet()
            org.junit.Assert.assertTrue(
                "percent shown: $before", before.isNotEmpty()
            )
            // Switch Single -> Double -> Continuous: the
            // displayed percent must not jump (pinned), and
            // every layout segment stays reachable.
            onNodeWithText("Double")
                .performClick()
            waitForIdle()
            onNodeWithText("Continuous")
                .performClick()
            waitForIdle()
            val after = percents().toSet()
            org.junit.Assert.assertEquals(
                "percent pinned across layout switches",
                before, after
            )
            onNodeWithText("Book").assertIsDisplayed()
            onNodeWithText("Double+Cont.")
                .assertIsDisplayed()
            // 2.1.18: the duplicated bottom indicator is
            // gone; the top field is the one page truth.
            org.junit.Assert.assertEquals(
                0,
                onAllNodesWithText("1 / 3")
                    .fetchSemanticsNodes().size
            )
        }
    }
}
