package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot
import com.drdisagree.teledrive.domain.model.TransferWidgetStyle
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.theme.TeleDriveTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.setMain
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fake repository: one snapshot flow the test drives. */
internal class FakeWidgetRepository(
    initial: TransferWidgetSnapshot
) : TransferRepository {
    val snapshot = MutableStateFlow(initial)
    var pauseAllCalls = 0
    var resumeAllCalls = 0
    var cancelAllCalls = 0

    override fun observeSection(
        section: TransferSection,
        limit: Int
    ): Flow<List<TransferTask>> = flowOf(emptyList())

    override fun observeSectionCount(
        section: TransferSection
    ): Flow<Int> = flowOf(0)

    override fun observeActiveCount(): Flow<Int> = flowOf(0)

    override fun observeWidgetSnapshot():
        Flow<TransferWidgetSnapshot> = snapshot

    override fun observeActiveForFile(
        fileId: String
    ): Flow<TransferTask?> = flowOf(null)

    override fun observeActiveDownloads():
        Flow<List<TransferTask>> = flowOf(emptyList())

    override suspend fun enqueueUpload(
        fileId: String,
        priority: Int
    ): AppResult<String> = AppResult.Success(fileId)

    override suspend fun enqueuePendingUploads(): AppResult<Int> =
        AppResult.Success(0)

    override suspend fun enqueueBackupBatch(
        fileIds: List<String>,
        sessionId: String
    ): AppResult<Int> = AppResult.Success(0)

    override suspend fun enqueueDownload(
        fileId: String,
        priority: Int
    ): AppResult<String> = AppResult.Success(fileId)

    override suspend fun pause(id: String) = Unit
    override suspend fun resume(id: String) = Unit
    override suspend fun cancel(id: String) = Unit
    override suspend fun cancelForFiles(fileIds: List<String>) = Unit
    override suspend fun retry(id: String) = Unit
    override suspend fun pauseAll() { pauseAllCalls++ }
    override suspend fun resumeAll() { resumeAllCalls++ }
    override suspend fun cancelAll() { cancelAllCalls++ }
    override suspend fun clearFinished() = Unit
    override suspend fun recoverOrphanedTransfers() = Unit
}

internal fun uploadingSnapshot() = TransferWidgetSnapshot(
    activeCount = 3, runningCount = 2, queuedCount = 1,
    uploadingCount = 2, movingUploadingCount = 2,
    transferredBytes = 420_000_000, totalBytes = 1_000_000_000,
    uploadedBytes = 420_000_000,
    speedBytesPerSecond = 12_000_000,
    uploadSpeedBytesPerSecond = 12_000_000,
    speedFreshUntilMs = Long.MAX_VALUE
)

internal fun downloadingSnapshot() = TransferWidgetSnapshot(
    activeCount = 2, runningCount = 2, queuedCount = 0,
    downloadingCount = 2, movingDownloadingCount = 2,
    transferredBytes = 250_000_000, totalBytes = 1_000_000_000,
    downloadedBytes = 250_000_000,
    speedBytesPerSecond = 8_000_000,
    downloadSpeedBytesPerSecond = 8_000_000,
    speedFreshUntilMs = Long.MAX_VALUE
)

/**
 * 2.1.20 phone-faces screenshot matrix: phone bubble + strip
 * in idle/uploading/downloading/done-tick/failed/paused,
 * hidden+Show, light+dark, viewer-suppressed and returned,
 * small/maximised windows, drag-anchor corners. PNGs land in
 * WIDGET_SHOT_DIR or build/widget-revert-screenshots and are
 * looked at before delivery (no user test list).
 */
class WidgetCountsScreenshotTest {

    private fun shotDir(): File = File(
        System.getenv("WIDGET_SHOT_DIR")
            ?: System.getenv("UPLOAD_SHOT_DIR")
            ?: "build/widget-revert-screenshots"
    ).apply { mkdirs() }

    private fun render(
        name: String,
        width: Int = 1100,
        height: Int = 760,
        dark: Boolean = false,
        style: TransferWidgetStyle = TransferWidgetStyle.STRIP,
        hidden: Boolean = false,
        anchor: String = "1.0,1.0",
        steps: List<TransferWidgetSnapshot>,
        suppressedSteps: List<Boolean> = listOf(false)
    ) {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val repository = FakeWidgetRepository(steps.first())
        val session = TransferWidgetSessionState()
        var suppressed by mutableStateOf(suppressedSteps.first())
        val scene = ImageComposeScene(
            width = width, height = height, density = Density(1f)
        ) {
            TeleDriveTheme(darkTheme = dark, dynamicColor = false) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Text(
                            "Files",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(20.dp)
                        )
                        TransferWidgetSessionObserver(
                            session = session,
                            suppressed = suppressed,
                            transferRepository = repository
                        )
                        WidgetOverlayHost(
                            suppressions = if (suppressed) {
                                setOf(WidgetSuppression.VIEWER_OPEN)
                            } else {
                                emptySet()
                            },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            TransferWidget(
                                style = style,
                                colorIndex = 1,
                                hidden = hidden,
                                anchorPosition = anchor,
                                onOpenTransfers = {},
                                modifier = Modifier.fillMaxSize(),
                                transferRepository = repository,
                                session = session
                            )
                        }
                    }
                }
            }
        }
        try {
            var nano = 0L
            val rounds = maxOf(steps.size, suppressedSteps.size)
            for (round in 0 until rounds) {
                if (round < steps.size) {
                    repository.snapshot.value = steps[round]
                }
                if (round < suppressedSteps.size) {
                    suppressed = suppressedSteps[round]
                }
                repeat(4) {
                    scene.render(nano)
                    Thread.sleep(40)
                    nano += 100_000_000L
                }
            }
            val data = scene.render(nano)
                .encodeToData(EncodedImageFormat.PNG)
            assertTrue("render produced no PNG for $name", data != null)
            File(shotDir(), "$name.png").writeBytes(data!!.bytes)
        } finally {
            scene.close()
        }
    }

    @Test
    fun `widget revert screenshot matrix`() {
        val idle = TransferWidgetSnapshot()
        val done = TransferWidgetSnapshot(completedCount = 3)
        val failed = TransferWidgetSnapshot(
            completedCount = 2, failedCount = 1
        )
        val paused = TransferWidgetSnapshot(
            pausedCount = 2, transferredBytes = 100_000_000,
            totalBytes = 400_000_000
        )
        val counts = TransferWidgetSnapshot(
            activeCount = 500, queuedCount = 494, runningCount = 6,
            retryingCount = 1, stagedCount = 3, preparingCount = 2,
            movingUploadingCount = 4, uploadingCount = 6,
            transferredBytes = 25_000_000_000,
            totalBytes = 50_000_000_000,
            uploadedBytes = 25_000_000_000,
            speedBytesPerSecond = 20_000_000,
            uploadSpeedBytesPerSecond = 20_000_000,
            speedFreshUntilMs = Long.MAX_VALUE
        )
        for ((styleName, style) in listOf(
            "strip" to TransferWidgetStyle.STRIP,
            "bubble" to TransferWidgetStyle.BUBBLE
        )) {
            render("$styleName-idle", style = style, steps = listOf(idle))
            render(
                "$styleName-uploading", style = style,
                steps = listOf(uploadingSnapshot())
            )
            render(
                "$styleName-downloading", style = style,
                steps = listOf(downloadingSnapshot())
            )
            render(
                "$styleName-done-tick", style = style,
                steps = listOf(uploadingSnapshot(), done)
            )
            render(
                "$styleName-failed", style = style,
                steps = listOf(uploadingSnapshot(), failed)
            )
            render(
                "$styleName-paused", style = style,
                steps = listOf(paused)
            )
            render(
                "$styleName-hidden-show", style = style, hidden = true,
                steps = listOf(uploadingSnapshot())
            )
            render(
                "$styleName-uploading-dark", style = style, dark = true,
                steps = listOf(uploadingSnapshot())
            )
            render(
                "$styleName-done-dark", style = style, dark = true,
                steps = listOf(uploadingSnapshot(), done)
            )
        }
        render(
            "strip-counts-6-running-494-waiting",
            steps = listOf(counts)
        )
        render(
            "viewer-suppressed-absent",
            steps = listOf(uploadingSnapshot()),
            suppressedSteps = listOf(true)
        )
        render(
            "viewer-return-done",
            style = TransferWidgetStyle.BUBBLE,
            steps = listOf(uploadingSnapshot(), done),
            suppressedSteps = listOf(true, false)
        )
        render(
            "strip-small-window", width = 640, height = 480,
            steps = listOf(uploadingSnapshot())
        )
        render(
            "bubble-small-window", width = 640, height = 480,
            style = TransferWidgetStyle.BUBBLE,
            steps = listOf(uploadingSnapshot())
        )
        // Minimum window (480px) and the content width left
        // beside the sidebar rail: strip must stay inside.
        render(
            "strip-min-window-480", width = 480, height = 640,
            steps = listOf(counts)
        )
        render(
            "strip-min-window-sidebar-content", width = 360,
            height = 640, steps = listOf(counts)
        )
        render(
            "bubble-min-window-480", width = 480, height = 640,
            style = TransferWidgetStyle.BUBBLE,
            steps = listOf(uploadingSnapshot())
        )
        render(
            "strip-maximised", width = 1920, height = 1080,
            steps = listOf(uploadingSnapshot())
        )
        render(
            "bubble-maximised", width = 1920, height = 1080,
            style = TransferWidgetStyle.BUBBLE,
            steps = listOf(uploadingSnapshot())
        )
        // Phone-face extras: large badge, both directions,
        // stage label (speeds dropped), dark idle/show.
        render(
            "bubble-badge-500", style = TransferWidgetStyle.BUBBLE,
            steps = listOf(counts)
        )
        render(
            "bubble-both-ways", style = TransferWidgetStyle.BUBBLE,
            steps = listOf(
                TransferWidgetSnapshot(
                    activeCount = 5, runningCount = 4, queuedCount = 1,
                    uploadingCount = 2, downloadingCount = 2,
                    movingUploadingCount = 2,
                    movingDownloadingCount = 2,
                    transferredBytes = 500_000_000,
                    totalBytes = 1_000_000_000,
                    speedBytesPerSecond = 20_000_000,
                    uploadSpeedBytesPerSecond = 12_000_000,
                    downloadSpeedBytesPerSecond = 8_000_000,
                    speedFreshUntilMs = Long.MAX_VALUE
                )
            )
        )
        render(
            "strip-stage",
            steps = listOf(
                TransferWidgetSnapshot(
                    activeCount = 3, runningCount = 2, queuedCount = 1,
                    stagedCount = 2, preparingCount = 2,
                    stage = com.drdisagree.teledrive.domain.model
                        .TransferStage.PREPARING
                )
            )
        )
        render(
            "strip-idle-dark", dark = true, steps = listOf(idle)
        )
        render(
            "show-dark", dark = true, hidden = true,
            steps = listOf(uploadingSnapshot())
        )
        render(
            "bubble-tick-idle", style = TransferWidgetStyle.BUBBLE,
            steps = listOf(idle)
        )
        for ((posName, anchor) in listOf(
            "top-left" to "0.0,0.0",
            "top-right" to "1.0,0.0",
            "bottom-left" to "0.0,1.0",
            "centre" to "0.5,0.5"
        )) {
            render(
                "bubble-anchor-$posName",
                style = TransferWidgetStyle.BUBBLE, anchor = anchor,
                steps = listOf(uploadingSnapshot())
            )
            render(
                "strip-anchor-$posName", anchor = anchor,
                steps = listOf(uploadingSnapshot())
            )
            render(
                "show-anchor-$posName", hidden = true, anchor = anchor,
                steps = listOf(uploadingSnapshot())
            )
        }
    }
}
