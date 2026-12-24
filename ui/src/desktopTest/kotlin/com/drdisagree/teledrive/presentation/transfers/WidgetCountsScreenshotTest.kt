package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.theme.TeleDriveTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Q5 screenshot proof: the real widget family over a fake
 * repository whose ONE snapshot says 6 running / 494 waiting
 * (500-file batch), while the display list is capped at 50.
 * PNG lands in UPLOAD_SHOT_DIR or build/upload-screenshots.
 */
class WidgetCountsScreenshotTest {

    private fun task(id: Int) = TransferTask(
        id = "t-$id",
        type = TransferType.UPLOAD,
        fileId = "file-$id",
        displayName = "video-$id.mp4",
        sizeBytes = 100_000_000,
        transferredBytes = 42_000_000,
        state = if (id < 6) TransferState.RUNNING else TransferState.QUEUED,
        priority = 0,
        errorMessage = null,
        speedBytesPerSecond = 2_400_000,
        createdAt = id.toLong(),
        updatedAt = System.currentTimeMillis(),
        completedAt = null
    )

    private class FakeRepository(
        private val active: List<TransferTask>,
        private val snapshot: TransferWidgetSnapshot
    ) : TransferRepository {
        override fun observeSection(
            section: TransferSection,
            limit: Int
        ): Flow<List<TransferTask>> = flowOf(
            if (section == TransferSection.ACTIVE) active else emptyList()
        )

        override fun observeSectionCount(
            section: TransferSection
        ): Flow<Int> = flowOf(0)

        override fun observeActiveCount(): Flow<Int> =
            flowOf(snapshot.activeCount)

        override fun observeWidgetSnapshot(): Flow<TransferWidgetSnapshot> =
            flowOf(snapshot)

        override fun observeActiveForFile(
            fileId: String
        ): Flow<TransferTask?> = flowOf(null)

        override fun observeActiveDownloads(): Flow<List<TransferTask>> =
            flowOf(emptyList())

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
        override suspend fun pauseAll() = Unit
        override suspend fun resumeAll() = Unit
        override suspend fun cancelAll() = Unit
        override suspend fun clearFinished() = Unit
        override suspend fun recoverOrphanedTransfers() = Unit
    }

    @Test
    fun `widget counts screenshot 6 running 494 waiting`() {
        // Family effects access Main; earlier classes reset it.
        Dispatchers.setMain(Dispatchers.Unconfined)
        val snapshot = TransferWidgetSnapshot(
            activeCount = 500,
            queuedCount = 494,
            runningCount = 6,
            completedCount = 0,
            retryingCount = 1,
            stagedCount = 3,
            preparingCount = 2,
            movingUploadingCount = 4,
            speedFreshUntilMs = Long.MAX_VALUE,
            uploadingCount = 6,
            transferredBytes = 25_000_000_000,
            totalBytes = 50_000_000_000,
            uploadedBytes = 25_000_000_000
        )
        val repository = FakeRepository(
            active = (0 until 50).map(::task),
            snapshot = snapshot
        )
        val scene = ImageComposeScene(
            width = 800, height = 1200, density = Density(2f)
        ) {
            TeleDriveTheme(darkTheme = false, dynamicColor = false) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(Modifier.fillMaxSize()) {
                        TransferWidgetFamily(
                            prefs = UserPreferences(
                                showTransferWidget = true
                            ),
                            onPrefsChange = {},
                            onOpenTransfers = {},
                            modifier = Modifier.fillMaxSize(),
                            transferRepository = repository
                        )
                    }
                }
            }
        }
        try {
            var nano = 0L
            repeat(6) {
                scene.render(nano)
                Thread.sleep(60)
                nano += 100_000_000L
            }
            val data = scene.render(nano)
                .encodeToData(EncodedImageFormat.PNG)
            assertTrue("render produced no PNG", data != null)
            val dir = File(
                System.getenv("UPLOAD_SHOT_DIR")
                    ?: "build/upload-screenshots"
            ).apply { mkdirs() }
            File(dir, "widget-counts-6-running-494-waiting.png")
                .writeBytes(data!!.bytes)
        } finally {
            scene.close()
        }
    }
}
