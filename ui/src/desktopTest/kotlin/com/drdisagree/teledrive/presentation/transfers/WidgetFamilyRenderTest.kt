package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.model.TransferByteTotals
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.model.TransferWidgetKind
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.model.WidgetPlacement
import com.drdisagree.teledrive.domain.model.encodeEnabledWidgets
import com.drdisagree.teledrive.domain.model.encodeWidgetPlacements
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.theme.TeleDriveTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * 2.1.16 widget family render proof: the REAL family composable
 * over a fake repository, at phone width (360dp, the vc262
 * recording size) and desktop width, idle/active/paused/failed/
 * hidden/all-three, light and dark. Screenshots land in
 * WIDGET_SHOT_DIR or build/widget-screenshots for the gate.
 */
@OptIn(ExperimentalTestApi::class)
class WidgetFamilyRenderTest {

    @get:Rule
    val rule = createComposeRule()

    // No @Before/@After Main: resetting Main leaked into the next
    // test class (CategoryTiles UncaughtExceptionsBeforeTest).
    // The tap test sets eager Main inside its compose test.

    private fun task(
        id: String,
        state: TransferState,
        transferred: Long = 42_000_000,
        size: Long = 100_000_000
    ) = TransferTask(
        id = id,
        type = TransferType.UPLOAD,
        fileId = "file-$id",
        displayName = "Holiday video $id.mp4",
        sizeBytes = size,
        transferredBytes = transferred,
        state = state,
        priority = 0,
        errorMessage = null,
        speedBytesPerSecond = 2_400_000,
        createdAt = 0L,
        updatedAt = 0L,
        completedAt = null
    )

    private class FakeRepository(
        private val active: List<TransferTask> = emptyList(),
        private val paused: List<TransferTask> = emptyList(),
        private val failed: List<TransferTask> = emptyList(),
        private val completed: Int = 0
    ) : TransferRepository {
        override fun observeSection(
            section: TransferSection,
            limit: Int
        ): Flow<List<TransferTask>> = flowOf(
            when (section) {
                TransferSection.ACTIVE -> active
                TransferSection.PAUSED -> paused
                TransferSection.FAILED -> failed
                else -> emptyList()
            }
        )

        override fun observeSectionCount(
            section: TransferSection
        ): Flow<Int> = flowOf(
            when (section) {
                TransferSection.ACTIVE -> active.size
                TransferSection.PAUSED -> paused.size
                TransferSection.FAILED -> failed.size
                TransferSection.COMPLETED -> completed
                else -> 0
            }
        )

        override fun observeActiveCount(): Flow<Int> = flowOf(active.size)
        override fun observeByteTotals(): Flow<TransferByteTotals> =
            flowOf(
                TransferByteTotals(
                    transferredBytes = (active + paused)
                        .sumOf { it.transferredBytes },
                    totalBytes = (active + paused).sumOf { it.sizeBytes }
                )
            )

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

    private fun prefs(
        kinds: Set<TransferWidgetKind>,
        hidden: Set<TransferWidgetKind> = emptySet()
    ): UserPreferences = UserPreferences(
        showTransferWidget = true,
        transferWidgetsEnabled = encodeEnabledWidgets(kinds),
        transferWidgetPlacements = encodeWidgetPlacements(
            TransferWidgetKind.entries.associateWith { kind ->
                when (kind) {
                    TransferWidgetKind.ISLAND ->
                        WidgetPlacement(0.5f, 0.05f, kind in hidden)
                    TransferWidgetKind.CAPSULE ->
                        WidgetPlacement(0.95f, 0.55f, kind in hidden)
                    TransferWidgetKind.CLEAN_CARD ->
                        WidgetPlacement(0.5f, 0.95f, kind in hidden)
                }
            }
        )
    )

    @Composable
    private fun Scene(
        preferences: UserPreferences,
        repository: TransferRepository,
        dark: Boolean
    ) {
        TeleDriveTheme(darkTheme = dark, dynamicColor = false) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Text(
                            "Files",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        repeat(8) { index ->
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(vertical = 4.dp)
                                    .background(
                                        MaterialTheme.colorScheme
                                            .surfaceContainer
                                    )
                            ) {
                                Text(
                                    "Folder or file ${index + 1}",
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                    TransferWidgetFamily(
                        prefs = preferences,
                        onPrefsChange = {},
                        onOpenTransfers = {},
                        modifier = Modifier.fillMaxSize(),
                        transferRepository = repository
                    )
                }
            }
        }
    }

    private fun render(
        name: String,
        widthDp: Int,
        heightDp: Int,
        preferences: UserPreferences,
        repository: TransferRepository,
        dark: Boolean = false
    ) {
        val scene = ImageComposeScene(
            width = widthDp * 2,
            height = heightDp * 2,
            density = Density(2f)
        ) {
            Scene(preferences, repository, dark)
        }
        try {
            // Advance frames so repository flows collect and
            // faces measure/place before the captured frame.
            var nano = 0L
            repeat(6) {
                scene.render(nano)
                Thread.sleep(60)
                nano += 100_000_000L
            }
            val data = scene.render(nano).encodeToData(EncodedImageFormat.PNG)
            assertTrue("render produced no PNG for $name", data != null)
            val dir = File(
                System.getenv("WIDGET_SHOT_DIR")
                    ?: "build/widget-screenshots"
            ).apply { mkdirs() }
            File(dir, "$name.png").writeBytes(data!!.bytes)
        } finally {
            scene.close()
        }
    }

    @Test
    fun renderMatrix() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val all = TransferWidgetKind.entries.toSet()
        val activeRepo = FakeRepository(
            active = listOf(
                task("1", TransferState.RUNNING),
                task("2", TransferState.RUNNING, 10_000_000),
                task("3", TransferState.QUEUED, 0)
            ),
            completed = 4
        )
        render(
            "widget-all-idle-360-light", 360, 800,
            prefs(all), FakeRepository()
        )
        render(
            "widget-all-idle-360-dark", 360, 800,
            prefs(all), FakeRepository(), dark = true
        )
        render(
            "widget-all-active-360-light", 360, 800,
            prefs(all), activeRepo
        )
        render(
            "widget-all-active-360-dark", 360, 800,
            prefs(all), activeRepo, dark = true
        )
        render(
            "widget-all-paused-360-light", 360, 800,
            prefs(all),
            FakeRepository(
                paused = listOf(
                    task("1", TransferState.PAUSED),
                    task("2", TransferState.PAUSED, 5_000_000)
                )
            )
        )
        render(
            "widget-all-failed-360-light", 360, 800,
            prefs(all),
            FakeRepository(
                failed = listOf(
                    task("1", TransferState.FAILED),
                    task("2", TransferState.FAILED)
                )
            )
        )
        render(
            "widget-all-hidden-360-light", 360, 800,
            prefs(all, hidden = all), activeRepo
        )
        render(
            "widget-all-active-1280-light", 1280, 800,
            prefs(all), activeRepo
        )
        render(
            "widget-all-idle-800x360-light", 800, 360,
            prefs(all), FakeRepository()
        )
        // 2.1.18: 1920x1080 proof + default-off paints nothing.
        render(
            "widget2118-all-idle-1920-light", 1920, 1080,
            prefs(all), FakeRepository()
        )
        render(
            "widget2118-all-active-1920-light", 1920, 1080,
            prefs(all), activeRepo
        )
        render(
            "widget2118-all-hidden-corner-1920-light", 1920, 1080,
            prefs(all, hidden = all), activeRepo
        )
        render(
            "widget2118-default-off-1920-light", 1920, 1080,
            UserPreferences(), activeRepo
        )
        for (kind in TransferWidgetKind.entries) {
            render(
                "widget-${kind.name.lowercase()}-active-360-light",
                360, 800, prefs(setOf(kind)), activeRepo
            )
            render(
                "widget-${kind.name.lowercase()}-idle-360-light",
                360, 800, prefs(setOf(kind)), FakeRepository()
            )
        }
    }

    @Test
    fun tapFaceOpensOnePanelWithWords() =
        runDesktopComposeUiTest(width = 360, height = 800) {
            // RailShellRenderTest pattern: eager Main inside the
            // Skiko compose test (createComposeRule leaked Main).
            Dispatchers.setMain(Dispatchers.Unconfined)
            val repository = FakeRepository(
                active = listOf(task("1", TransferState.RUNNING))
            )
            setContent {
                Scene(
                    prefs(TransferWidgetKind.entries.toSet()),
                    repository,
                    dark = false
                )
            }
            onNodeWithContentDescription(
                "Capsule", substring = true
            ).assertIsDisplayed().performClick()
            waitForIdle()
            onNodeWithContentDescription(
                "Capsule panel open", substring = true
            ).assertIsDisplayed()
        }
}
