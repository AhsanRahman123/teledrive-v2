package com.drdisagree.teledrive.presentation.gallery

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.SavedStateHandle
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.presentation.FakeFileRepository
import com.drdisagree.teledrive.presentation.FakeShelfRepository
import com.drdisagree.teledrive.presentation.FakeSettingsRepository
import com.drdisagree.teledrive.presentation.FakeSyncRepository
import com.drdisagree.teledrive.presentation.FakeTransferRepository
import com.drdisagree.teledrive.presentation.FakeTrashRepository
import com.drdisagree.teledrive.presentation.FakeFileImporter
import com.drdisagree.teledrive.presentation.files.DropImporter
import com.drdisagree.teledrive.presentation.files.FileClipboard
import com.drdisagree.teledrive.presentation.platform.DeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.FileSharer
import com.drdisagree.teledrive.presentation.platform.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.PlatformCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Test

/**
 * Parity guard: the restored Gallery top-bar controls (Select, grid/list
 * toggle, zoom in/out, sort) and the filter chips must render, and the
 * Albums tab must offer New album.
 */
@OptIn(ExperimentalTestApi::class)
class GalleryTopBarRenderTest {

    @After
    fun tearDownMain() {
        Dispatchers.resetMain()
    }

    @Test
    fun galleryShowsRestoredControls() = runDesktopComposeUiTest(width = 1280, height = 800) {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val files = FakeFileRepository(emptyList(), emptyList())
        val transfers = FakeTransferRepository()
        val viewModel = GalleryViewModel(
            savedStateHandle = SavedStateHandle(),
            fileRepository = files,
            trashRepository = FakeTrashRepository(),
            transferRepository = transfers,
            settingsRepository = FakeSettingsRepository(),
            syncRepository = FakeSyncRepository(),
            makeAvailableOffline = MakeAvailableOfflineUseCase(files, transfers),
            clipboard = FileClipboard(),
            dropImporter = DropImporter(FakeFileImporter(), files, transfers),
            shelfRepository = FakeShelfRepository(),
            storagePaths = object :
                com.drdisagree.teledrive.core.files.AppStoragePaths {
                override val filesDir = java.io.File(
                    System.getProperty("java.io.tmpdir")
                )
                override val cacheDir = filesDir
                override val externalCacheDir: java.io.File? = null
                override val externalStorageRoot: java.io.File? = null
            }
        )
        setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalDeleteConsentLauncher provides DeleteConsentLauncher { _, _ -> },
                    LocalFileSharer provides FileSharer { _, _, _ ->
                        com.drdisagree.teledrive.presentation.platform.FileShareResult.Copied(0)
                    },
                    LocalPlatformCapabilities provides object : PlatformCapabilities {
                        override val supportsAutoBackup = false
                        override val requiresPermissions = false
                        override val supportsPullToRefresh = false
                        override val supportsAppLock = false
                        override val supportsScreenCaptureBlocking = false
                        override val supportsDynamicColor = false
                    }
                ) {
                    GalleryScreen(onOpenFile = { _, _ -> }, viewModel = viewModel)
                }
            }
        }
        waitForIdle()
        onNodeWithContentDescription("Select").assertIsDisplayed()
        // View-mode trio uses the shared Grid/List/Details labels.
        onNodeWithContentDescription("Grid").assertIsDisplayed()
        onNodeWithContentDescription("List").assertIsDisplayed()
        onNodeWithContentDescription("Details").assertIsDisplayed()
        onNodeWithContentDescription("Increase gallery thumbnail size").assertIsDisplayed()
        onNodeWithContentDescription("Decrease gallery thumbnail size").assertIsDisplayed()
        onNodeWithContentDescription("Sort").assertIsDisplayed()
        onNodeWithText("Search photos and videos").assertIsDisplayed()
        onNodeWithText("Favorites").assertIsDisplayed()
        onNodeWithText("Offline files").assertIsDisplayed()
        onNodeWithText("Backed up").assertIsDisplayed()
        onNodeWithText("Not backed up").assertIsDisplayed()
        onNodeWithText("No thumbnail").assertIsDisplayed()
        onNodeWithText("With thumbnail").assertIsDisplayed()
        onNodeWithText("Advanced filters").assertIsDisplayed()

        onNodeWithText("Albums").performClick()
        // The albums flow is debounced, so the tab switch lands a beat later.
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithContentDescription("New album").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithContentDescription("New album").assertIsDisplayed()
    }
}
