package com.drdisagree.teledrive.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.presentation.collection.CollectionScreen
import com.drdisagree.teledrive.presentation.collection.CollectionViewModel
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer
import com.drdisagree.teledrive.presentation.components.SCROLLBAR_LANE_DP
import com.drdisagree.teledrive.presentation.files.DropImporter
import com.drdisagree.teledrive.presentation.files.FileClipboard
import com.drdisagree.teledrive.presentation.gallery.GalleryScreen
import com.drdisagree.teledrive.presentation.gallery.GalleryViewModel
import com.drdisagree.teledrive.presentation.platform.DeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.FileSharer
import com.drdisagree.teledrive.presentation.platform.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.PlatformCapabilities
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PC 2.1.18 slice B tap proof (items 4, 8, 9): the selection
 * cancel X actually clears on Gallery and Collection, the
 * scrollbar keeps its own lane clear of the chevron pill at
 * 1920dp, and a real-shape Gallery screenshot is captured for
 * eyeball QA (build/pc2118-gallery-1920.png).
 */
@OptIn(ExperimentalTestApi::class)
class Pc2118UiRevertTest {

    @After
    fun tearDownMain() {
        Dispatchers.resetMain()
    }

    private fun storagePaths() = object :
        com.drdisagree.teledrive.core.files.AppStoragePaths {
        override val filesDir = File(System.getProperty("java.io.tmpdir"))
        override val cacheDir = filesDir
        override val externalCacheDir: File? = null
        override val externalStorageRoot: File? = null
    }

    private fun photo(id: String) = DriveFile(
        id = id, folderId = null, name = "$id.jpg",
        sizeBytes = 4096L, mimeType = "image/jpeg",
        category = FileCategory.IMAGE,
        localPath = null, contentHash = null, chatId = -1001L,
        messageId = 11L, remoteFileId = "rf-$id",
        remoteUniqueId = "ru-$id", backupState = BackupState.BACKED_UP,
        isHidden = false, isArchived = false, isFavorite = false,
        isEncrypted = false, width = 800, height = 600,
        durationMs = null, trashedAt = null,
        createdAt = 1L, modifiedAt = 1L, addedAt = 1L
    )

    private fun galleryViewModel(files: FakeFileRepository): GalleryViewModel {
        val transfers = FakeTransferRepository()
        return GalleryViewModel(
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
            storagePaths = storagePaths()
        )
    }

    @Test
    fun gallerySelectionCancelTapClears() =
        runDesktopComposeUiTest(width = 1920, height = 1080) {
            Dispatchers.setMain(Dispatchers.Unconfined)
            val files = FakeFileRepository(
                emptyList(), (1..41).map { photo("photo-$it") }
            )
            val viewModel = galleryViewModel(files)
            viewModel.startSelectionMode()
            (1..41).forEach { viewModel.toggleSelection("photo-$it") }
            setContent {
                MaterialTheme {
                    CompositionLocalProvider(
                        LocalDeleteConsentLauncher provides
                            DeleteConsentLauncher { _, _ -> },
                        LocalFileSharer provides FileSharer { _, _, _ ->
                            com.drdisagree.teledrive.presentation.platform
                                .FileShareResult.Copied(0)
                        },
                        LocalPlatformCapabilities provides
                            object : PlatformCapabilities {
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
            // Real-shape screenshot for eyeball QA before the tap.
            val bitmap = onRoot().captureToImage().asSkiaBitmap()
            val data = Image.makeFromBitmap(bitmap)
                .encodeToData(EncodedImageFormat.PNG)
            val out = File("build/pc2118-gallery-1920.png")
            out.parentFile.mkdirs()
            out.writeBytes(data!!.bytes)

            onNodeWithContentDescription("Clear selection")
                .assertIsDisplayed()
                .performClick()
            waitForIdle()
            assertFalse(viewModel.selectionModeEnabled.value)
            assertTrue(
                onAllNodesWithContentDescription("Clear selection")
                    .fetchSemanticsNodes().isEmpty()
            )
        }

    @Test
    fun collectionSelectionCancelTapClears() =
        runDesktopComposeUiTest(width = 1920, height = 1080) {
            Dispatchers.setMain(Dispatchers.Unconfined)
            val files = FakeFileRepository(
                emptyList(), (1..41).map { photo("doc-$it") }
            )
            val transfers = FakeTransferRepository()
            val viewModel = CollectionViewModel(
                savedStateHandle = SavedStateHandle(),
                fileRepository = files,
                trashRepository = FakeTrashRepository(),
                transferRepository = transfers,
                makeAvailableOffline = MakeAvailableOfflineUseCase(files, transfers),
                clipboard = FileClipboard(),
                settingsRepository = FakeSettingsRepository(),
                shelfRepository = FakeShelfRepository(),
                storagePaths = storagePaths(),
                dropImporter = DropImporter(FakeFileImporter(), files, transfers)
            )
            (1..41).forEach { viewModel.toggleSelection("doc-$it") }
            setContent {
                MaterialTheme {
                    CompositionLocalProvider(
                        LocalDeleteConsentLauncher provides
                            DeleteConsentLauncher { _, _ -> },
                        LocalFileSharer provides FileSharer { _, _, _ ->
                            com.drdisagree.teledrive.presentation.platform
                                .FileShareResult.Copied(0)
                        },
                        LocalPlatformCapabilities provides
                            object : PlatformCapabilities {
                                override val supportsAutoBackup = false
                                override val requiresPermissions = false
                                override val supportsPullToRefresh = false
                                override val supportsAppLock = false
                                override val supportsScreenCaptureBlocking = false
                                override val supportsDynamicColor = false
                            }
                    ) {
                        CollectionScreen(
                            onBack = {},
                            onOpenFile = { _, _ -> },
                            onOpenFolder = {},
                            viewModel = viewModel
                        )
                    }
                }
            }
            waitForIdle()
            onNodeWithContentDescription("Clear selection")
                .assertIsDisplayed()
                .performClick()
            waitForIdle()
            assertEquals(emptySet<String>(), viewModel.selection.value)
            assertFalse(viewModel.selectionModeEnabled.value)
        }

    @Test
    fun scrollbarLaneClearOfChevronPill() =
        runDesktopComposeUiTest(width = 1920, height = 1080) {
            setContent {
                MaterialTheme {
                    val gridState = rememberLazyGridState()
                    DesktopVerticalScrollContainer(
                        state = gridState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(6),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items((1..300).toList()) { index ->
                                Box(Modifier.height(120.dp)) {
                                    Text("item $index")
                                }
                            }
                        }
                    }
                }
            }
            waitForIdle()
            val pill = onNodeWithContentDescription("Go to first item")
                .fetchSemanticsNode().boundsInRoot
            // Pill right edge stays inside the scrollbar lane's
            // inner edge: the 12dp scrollbar at the window edge
            // is never covered (item 8).
            assertTrue(
                "pill right=${pill.right} lane start=${1920 - SCROLLBAR_LANE_DP}",
                pill.right <= 1920 - SCROLLBAR_LANE_DP + 1f
            )
        }
}
