package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.model.TransferByteTotals
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.TransferRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Q4 widget proof (2026-12-25): idle overlap measured over a
 * Settings-like surface, suppression cycles screenshot-proven.
 * Screenshots land in build/widget-q4-proof for the delivery gate.
 */
@OptIn(ExperimentalTestApi::class)
class WidgetQ4ProofTest {

    // No setMain/resetMain: resetting Main leaked uncaught
    // exceptions into the next test class (round rule).

    private class FakeRepo : TransferRepository {
        val active = MutableStateFlow<List<TransferTask>>(emptyList())
        val paused = MutableStateFlow<List<TransferTask>>(emptyList())
        val failed = MutableStateFlow<List<TransferTask>>(emptyList())
        val counts = MutableStateFlow(mapOf<TransferSection, Int>())
        val totals = MutableStateFlow(TransferByteTotals())

        override fun observeSection(
            section: TransferSection,
            limit: Int
        ): Flow<List<TransferTask>> = when (section) {
            TransferSection.ACTIVE -> active
            TransferSection.PAUSED -> paused
            TransferSection.FAILED -> failed
            TransferSection.COMPLETED -> flowOf(emptyList())
        }

        override fun observeSectionCount(section: TransferSection): Flow<Int> =
            MutableStateFlow(counts.value[section] ?: 0)

        override fun observeActiveCount(): Flow<Int> =
            MutableStateFlow(counts.value[TransferSection.ACTIVE] ?: 0)

        override fun observeByteTotals(): Flow<TransferByteTotals> = totals

        val snapshot = MutableStateFlow(
            com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot()
        )

        override fun observeWidgetSnapshot():
            Flow<com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot> =
            snapshot
        override fun observeActiveForFile(fileId: String): Flow<TransferTask?> =
            flowOf(null)

        override fun observeActiveDownloads(): Flow<List<TransferTask>> =
            flowOf(emptyList())

        override suspend fun enqueueUpload(fileId: String, priority: Int) =
            AppResult.Success(fileId)

        override suspend fun enqueuePendingUploads() = AppResult.Success(0)
        override suspend fun enqueueBackupBatch(
            fileIds: List<String>,
            sessionId: String
        ) = AppResult.Success(0)

        override suspend fun enqueueDownload(fileId: String, priority: Int) =
            AppResult.Success(fileId)

        override suspend fun pause(id: String) = Unit
        override suspend fun resume(id: String) = Unit
        override suspend fun cancel(id: String) = Unit
        override suspend fun cancelForFiles(fileIds: List<String>) = Unit
        override suspend fun retry(id: String) = Unit
        override suspend fun pauseAll() = Unit
        override suspend fun resumeAll() = Unit
        override suspend fun cancelAll() = Unit
        override suspend fun clearFinished() = Unit
        override suspend fun recoverOrphanedTransfers() = Unit
    }

    private fun proofDir(): File =
        File("build/widget-q4-proof").apply { mkdirs() }

    @Test
    fun `measure idle overlap over settings-like surface`() {
        val repo = FakeRepo()
        // All three widgets enabled, default anchors, nothing moving.
        val prefs = UserPreferences(
            transferWidgetsEnabled = "CLEAN_CARD,CAPSULE,ISLAND"
        )
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent {
                MaterialTheme {
                    Box(Modifier.fillMaxSize().background(Color(0xFFF4F6F9))) {
                        Column(Modifier.fillMaxSize().padding(24.dp)) {
                            Text("Settings")
                            repeat(14) { row ->
                                Box(
                                    Modifier.fillMaxWidth().height(48.dp)
                                        .padding(vertical = 4.dp)
                                        .background(Color.White)
                                ) {
                                    Text(
                                        "Settings row ${row + 1}",
                                        Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                        TransferWidgetFamily(
                            prefs = prefs,
                            onPrefsChange = {},
                            onOpenTransfers = {},
                            modifier = Modifier.fillMaxSize(),
                            transferRepository = repo
                        )
                    }
                }
            }
            waitForIdle()
            val clickNodes = onAllNodes(hasClickAction())
                .fetchSemanticsNodes()
            var coveredPx = 0.0
            for (node in clickNodes) {
                val b = node.boundsInRoot
                println(
                    "Q4-IDLE node bounds=${b.left},${b.top}.." +
                        "${b.right},${b.bottom} " +
                        "size=${b.width}x${b.height}"
                )
                coveredPx += b.width.toDouble() * b.height.toDouble()
            }
            val idleWords = onAllNodesWithText("Nothing moving right now")
                .fetchSemanticsNodes().size
            println(
                "Q4-IDLE clickNodes=${clickNodes.size} " +
                    "coveredPx=$coveredPx of ${1280 * 800} " +
                    "(${"%.2f".format(coveredPx * 100.0 / (1280 * 800))}%) " +
                    "idleFaces=$idleWords"
            )
            val image = onRoot().captureToImage()
            File(proofDir(), "idle-over-settings.png").writeBytes(
                image.toPngBytes()
            )
            // Round coordinator base: idle is a quiet minimal
            // form (vc263 parity), never the big idle card.
            // It must stay small over Settings (<3% covered)
            // and never show the old idle headline.
            assertTrue(
                "idle widgets must stay minimal over Settings: " +
                    "coveredPx=$coveredPx idleFaces=$idleWords",
                coveredPx <= 1280.0 * 800.0 * 0.03 && idleWords == 0
            )
        }
    }

    @Test
    fun `split pane route suppresses widgets screenshot proof`() {
        val repo = FakeRepo()
        repo.snapshot.value =
            com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot(
                activeCount = 2, runningCount = 2,
                uploadingCount = 2, movingUploadingCount = 2,
                transferredBytes = 400_000, totalBytes = 1_000_000,
                speedBytesPerSecond = 2_000_000,
                uploadSpeedBytesPerSecond = 2_000_000,
                speedFreshUntilMs = Long.MAX_VALUE
            )
        val prefs = UserPreferences(
            transferWidgetsEnabled = "CLEAN_CARD,CAPSULE,ISLAND"
        )
        var paneRoute by mutableStateOf<
            com.drdisagree.teledrive.presentation.navigation.Route
            >(
            com.drdisagree.teledrive.presentation.navigation
                .Route.Transfers
        )
        val report = StringBuilder()
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent {
                MaterialTheme {
                    Box(Modifier.fillMaxSize().background(Color(0xFFF4F6F9))) {
                        Row(Modifier.fillMaxSize()) {
                            Box(
                                Modifier.weight(1f).fillMaxSize()
                                    .padding(24.dp)
                            ) { Text("Main pane: Files") }
                            Box(
                                Modifier.weight(1f).fillMaxSize()
                                    .background(Color(0xFFE8EDF3))
                                    .padding(24.dp)
                            ) {
                                Text("Split pane: ${paneRoute::class.simpleName}")
                            }
                        }
                        WidgetOverlayHost(
                            suppressions = widgetSuppressions(
                                route = com.drdisagree.teledrive
                                    .presentation.navigation.Route.Files(),
                                enabled = true,
                                miniPlayerActive = false,
                                fullscreen = false,
                                preferencesLoaded = true,
                                viewerOpen = false,
                                splitOpen = true,
                                paneRoute = paneRoute
                            ),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            TransferWidgetFamily(
                                prefs = prefs,
                                onPrefsChange = {},
                                onOpenTransfers = {},
                                modifier = Modifier.fillMaxSize(),
                                transferRepository = repo
                            )
                        }
                    }
                }
            }
            waitForIdle()
            val suppressed = onAllNodesWithContentDescription("moving", substring = true)
                .fetchSemanticsNodes().size
            report.appendLine(
                "pane=Transfers uploadingNodes=$suppressed"
            )
            assertTrue(
                "widgets painted over split Transfers pane",
                suppressed == 0
            )
            File(proofDir(), "split-pane-transfers-suppressed.png")
                .writeBytes(onRoot().captureToImage().toPngBytes())

            paneRoute = com.drdisagree.teledrive.presentation
                .navigation.Route.Preview("video-1")
            waitForIdle()
            val previewSuppressed = onAllNodesWithContentDescription("moving", substring = true)
                .fetchSemanticsNodes().size
            report.appendLine(
                "pane=Preview uploadingNodes=$previewSuppressed"
            )
            assertTrue(previewSuppressed == 0)
            File(proofDir(), "split-pane-preview-suppressed.png")
                .writeBytes(onRoot().captureToImage().toPngBytes())

            paneRoute = com.drdisagree.teledrive.presentation
                .navigation.Route.Files()
            waitForIdle()
            val open = onAllNodesWithContentDescription("moving", substring = true)
                .fetchSemanticsNodes().size
            report.appendLine("pane=Files uploadingNodes=$open")
            assertTrue("widgets did not return for Files pane", open >= 1)
            File(proofDir(), "split-pane-files-open.png")
                .writeBytes(onRoot().captureToImage().toPngBytes())
        }
        File(proofDir(), "split-pane-suppression.txt")
            .writeText(report.toString())
        println(report.toString())
    }

    @Test
    fun `session survives suppression screenshot proof`() {
        val repo = FakeRepo()
        repo.snapshot.value =
            com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot(
                activeCount = 2, runningCount = 2,
                uploadingCount = 2, movingUploadingCount = 2,
                completedCount = 7_005,
                transferredBytes = 400_000, totalBytes = 1_000_000,
                speedBytesPerSecond = 2_000_000,
                uploadSpeedBytesPerSecond = 2_000_000,
                speedFreshUntilMs = Long.MAX_VALUE
            )
        val prefs = UserPreferences(
            transferWidgetsEnabled = "CLEAN_CARD"
        )
        // Session holder created above the host, exactly as
        // TeleDriveApp owns it; observer stays composed while
        // the faces are suppressed.
        val session = TransferWidgetSessionState()
        var suppressed by mutableStateOf(false)
        val report = StringBuilder()
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent {
                MaterialTheme {
                    Box(Modifier.fillMaxSize().background(Color(0xFFF4F6F9))) {
                        Column(Modifier.fillMaxSize().padding(24.dp)) {
                            Text("Files")
                            repeat(8) { row ->
                                Text(
                                    "file-${row + 1}.mkv",
                                    Modifier.fillMaxWidth().height(44.dp)
                                        .padding(10.dp)
                                )
                            }
                        }
                        if (suppressed) {
                            Box(
                                Modifier.fillMaxSize()
                                    .background(Color(0xFF101418))
                            ) {
                                Text(
                                    "Viewer",
                                    color = Color.White,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                        TransferWidgetSessionObserver(
                            session = session,
                            suppressed = suppressed,
                            transferRepository = repo
                        )
                        WidgetOverlayHost(
                            suppressions = if (suppressed) {
                                setOf(WidgetSuppression.VIEWER_OPEN)
                            } else {
                                emptySet()
                            },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            TransferWidgetFamily(
                                prefs = prefs,
                                onPrefsChange = {},
                                onOpenTransfers = {},
                                modifier = Modifier.fillMaxSize(),
                                transferRepository = repo,
                                session = session
                            )
                        }
                    }
                }
            }
            waitForIdle()
            assertTrue(
                onAllNodesWithContentDescription("2 moving", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            )
            // Open the panel by tapping the card.
            onNodeWithContentDescription("2 moving", substring = true).performClick()
            waitForIdle()
            val panelOpen = onAllNodesWithContentDescription("panel open", substring = true)
                .fetchSemanticsNodes().size
            report.appendLine("panel open nodes=$panelOpen")
            assertTrue("panel did not open", panelOpen >= 1)
            File(proofDir(), "session-panel-open.png")
                .writeBytes(onRoot().captureToImage().toPngBytes())

            // Viewer opens; the batch finishes inside it.
            suppressed = true
            waitForIdle()
            repo.snapshot.value =
                com.drdisagree.teledrive.domain.model
                    .TransferWidgetSnapshot(
                        activeCount = 0, runningCount = 0,
                        completedCount = 7_007,
                        transferredBytes = 1_000_000,
                        totalBytes = 1_000_000
                    )
            waitForIdle()
            val hidden = onAllNodesWithContentDescription("all done", substring = true)
                .fetchSemanticsNodes().size +
                onAllNodesWithContentDescription("panel open", substring = true)
                    .fetchSemanticsNodes().size
            report.appendLine("suppressed widget nodes=$hidden")
            assertTrue("widgets composed in viewer", hidden == 0)
            File(proofDir(), "session-suppressed-finished.png")
                .writeBytes(onRoot().captureToImage().toPngBytes())

            // Return: panel still open, All done flashes, and
            // the done chip is this session's 2 — never 7007.
            suppressed = false
            waitForIdle()
            val allDone = onAllNodesWithContentDescription("all done", substring = true)
                .fetchSemanticsNodes().size
            val panelBack = onAllNodesWithContentDescription("panel open", substring = true)
                .fetchSemanticsNodes().size
            val doneChip = onAllNodesWithContentDescription("2 done", substring = true)
                .fetchSemanticsNodes().size
            val allTimeChip = onAllNodesWithContentDescription("7007 done", substring = true)
                .fetchSemanticsNodes().size
            report.appendLine(
                "returned allDone=$allDone panel=$panelBack " +
                    "doneChip=$doneChip allTimeChip=$allTimeChip"
            )
            assertTrue(
                "All done/panel did not return",
                allDone >= 1 || panelBack >= 1
            )
            assertTrue("panel did not survive suppression", panelBack >= 1)
            assertTrue("session done chip missing", doneChip >= 1)
            assertTrue("all-time done count leaked", allTimeChip == 0)
            File(proofDir(), "session-returned-all-done.png")
                .writeBytes(onRoot().captureToImage().toPngBytes())
        }
        File(proofDir(), "session-survival.txt")
            .writeText(report.toString())
        println(report.toString())
    }

    @Test
    fun `20 suppression cycles widgets never composed in viewer`() {
        val repo = FakeRepo()
        repo.snapshot.value =
            com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot(
                activeCount = 28, runningCount = 6, queuedCount = 22,
                uploadingCount = 6, movingUploadingCount = 6,
                transferredBytes = 680_000_000, totalBytes = 1_000_000_000,
                speedBytesPerSecond = 5_200_000,
                uploadSpeedBytesPerSecond = 5_200_000,
                speedFreshUntilMs = Long.MAX_VALUE
            )
        val prefs = UserPreferences(
            transferWidgetsEnabled = "CLEAN_CARD,CAPSULE,ISLAND"
        )
        val viewerState =
            com.drdisagree.teledrive.presentation.platform.ViewerOpenState()
        var viewerOpen by mutableStateOf(false)
        var familyEnters = 0
        var familyExits = 0
        val report = StringBuilder()
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent {
                MaterialTheme {
                    Box(Modifier.fillMaxSize().background(Color(0xFFF4F6F9))) {
                        Column(Modifier.fillMaxSize().padding(24.dp)) {
                            Text("Files")
                            repeat(10) { row ->
                                Text(
                                    "file-${row + 1}.mkv",
                                    Modifier.fillMaxWidth().height(44.dp)
                                        .padding(10.dp)
                                )
                            }
                        }
                        if (viewerOpen) {
                            com.drdisagree.teledrive.presentation.platform
                                .ClaimViewerOpen(
                                    viewerState, owner = "proof-viewer"
                                )
                            Box(
                                Modifier.fillMaxSize()
                                    .background(Color(0xFF101418))
                            ) {
                                Text(
                                    "Viewer",
                                    color = Color.White,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                        WidgetOverlayHost(
                            suppressions = widgetSuppressions(
                                route = com.drdisagree.teledrive
                                    .presentation.navigation.Route.Files(),
                                enabled = true,
                                miniPlayerActive = false,
                                fullscreen = false,
                                preferencesLoaded = true,
                                viewerOpen = viewerState.open
                            ),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            androidx.compose.runtime.DisposableEffect(Unit) {
                                familyEnters++
                                onDispose { familyExits++ }
                            }
                            TransferWidgetFamily(
                                prefs = prefs,
                                onPrefsChange = {},
                                onOpenTransfers = {},
                                modifier = Modifier.fillMaxSize(),
                                transferRepository = repo
                            )
                        }
                    }
                }
            }
            waitForIdle()
            // Identical numbers on every face, from one snapshot.
            val chips = onAllNodesWithContentDescription("6 moving", substring = true)
                .fetchSemanticsNodes().size
            val waiting = onAllNodesWithContentDescription("22 waiting", substring = true)
                .fetchSemanticsNodes().size
            report.appendLine(
                "open faces: 6-active chips=$chips 22-waiting chips=$waiting"
            )
            assertTrue("card chips from snapshot", chips >= 1)
            assertTrue("waiting chip from snapshot", waiting >= 1)
            File(proofDir(), "active-all-widgets.png").writeBytes(
                onRoot().captureToImage().toPngBytes()
            )
            for (cycle in 1..20) {
                viewerOpen = true
                waitForIdle()
                val suppressedWords = onAllNodesWithContentDescription("moving", substring = true)
                    .fetchSemanticsNodes().size
                val suppressedChips = onAllNodesWithContentDescription("6 moving", substring = true)
                    .fetchSemanticsNodes().size
                val suppressedBytes = onRoot().captureToImage()
                    .toPngBytes()
                File(
                    proofDir(),
                    "cycle-%02d-suppressed.png".format(cycle)
                ).writeBytes(suppressedBytes)
                report.appendLine(
                    "cycle $cycle suppressed: uploadingNodes=" +
                        "$suppressedWords chipNodes=$suppressedChips " +
                        "claims=${viewerState.claims} " +
                        "enters=$familyEnters exits=$familyExits"
                )
                assertTrue(
                    "cycle $cycle: widgets composed in viewer",
                    suppressedWords == 0 && suppressedChips == 0
                )
                assertTrue(viewerState.open && viewerState.claims == 1)

                viewerOpen = false
                waitForIdle()
                val openWords = onAllNodesWithContentDescription("moving", substring = true)
                    .fetchSemanticsNodes().size
                val openBytes = onRoot().captureToImage().toPngBytes()
                File(
                    proofDir(), "cycle-%02d-open.png".format(cycle)
                ).writeBytes(openBytes)
                report.appendLine(
                    "cycle $cycle open: uploadingNodes=$openWords " +
                        "claims=${viewerState.claims} " +
                        "enters=$familyEnters exits=$familyExits"
                )
                assertTrue(
                    "cycle $cycle: widgets did not return",
                    openWords >= 1
                )
                assertTrue(!viewerState.open && viewerState.claims == 0)
                assertTrue(
                    "cycle $cycle screenshots must differ",
                    !suppressedBytes.contentEquals(openBytes)
                )
            }
            report.appendLine(
                "family enters=$familyEnters exits=$familyExits"
            )
            // One initial composition + one per reopen; every
            // suppression disposed it. Never composed in viewer.
            assertTrue(
                "enters=$familyEnters exits=$familyExits",
                familyEnters == 21 && familyExits == 20
            )
        }
        File(proofDir(), "suppression-cycles.txt")
            .writeText(report.toString())
        println(report.toString())
    }
}

private fun androidx.compose.ui.graphics.ImageBitmap.toPngBytes(): ByteArray {
    val pixels = IntArray(width * height)
    readPixels(pixels)
    val image = java.awt.image.BufferedImage(
        width, height, java.awt.image.BufferedImage.TYPE_INT_ARGB
    )
    image.setRGB(0, 0, width, height, pixels, 0, width)
    val out = java.io.ByteArrayOutputStream()
    check(javax.imageio.ImageIO.write(image, "png", out)) {
        "PNG encode failed"
    }
    return out.toByteArray()
}
