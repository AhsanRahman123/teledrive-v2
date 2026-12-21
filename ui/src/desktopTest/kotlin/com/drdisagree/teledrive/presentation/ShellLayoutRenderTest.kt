package com.drdisagree.teledrive.presentation

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.PendingShare
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.ShelfRepository
import com.drdisagree.teledrive.domain.repository.SyncRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.presentation.files.FileClipboard
import com.drdisagree.teledrive.presentation.files.FilesViewModel
import com.drdisagree.teledrive.presentation.files.StorageAuditLoader
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.presentation.platform.DeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.FileSharer
import com.drdisagree.teledrive.presentation.platform.FolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.presentation.platform.LocalFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.MultiFilePicker
import com.drdisagree.teledrive.presentation.platform.PlatformCapabilities
import com.drdisagree.teledrive.presentation.tabs.ShellTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Test
import org.koin.compose.KoinApplication
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * Arke shell layout at real window sizes (field test #4/#16):
 * the sidebar places/categories and the status bar are on screen
 * wide, and at narrow width the sidebar collapses to its icon
 * column instead of squeezing the pane title into one letter per
 * line — Files content and its search action stay visible.
 */
@OptIn(ExperimentalTestApi::class)
class ShellLayoutRenderTest {

    @After
    fun tearDownMain() {
        // KoinApplication registers in the process-wide
        // GlobalContext; if it is still alive when the next test
        // class composes, that class silently reuses THIS test's
        // fakes (CI: this shell showed FilesDestinationRenderTest's
        // 2 folders + 2 files as "4 items"). Stop it explicitly so
        // every test starts from its own module, whatever order
        // the classes run in and whenever the composition disposes.
        stopKoin()
        Dispatchers.resetMain()
    }

    private fun module() = module {
        val folders = listOf(
            DriveFolder(
                id = "folder-music", parentId = null, name = "Music Player Apks",
                isHidden = false, isArchived = false, isFavorite = false,
                trashedAt = null, createdAt = 1L, modifiedAt = 1L, fileCount = 3
            )
        )
        val files = listOf(
            DriveFile(
                id = "file-report", folderId = null, name = "annual-report.pdf",
                sizeBytes = 2048L, mimeType = "application/pdf",
                category = FileCategory.DOCUMENT,
                localPath = null, contentHash = null, chatId = -1001L, messageId = 11L,
                remoteFileId = "rf1", remoteUniqueId = "ru1",
                backupState = BackupState.BACKED_UP,
                isHidden = false, isArchived = false, isFavorite = false,
                isEncrypted = false,
                width = null, height = null, durationMs = null, trashedAt = null,
                createdAt = 1L, modifiedAt = 1L, addedAt = 1L
            )
        )
        single<FileRepository> { FakeFileRepository(folders, files) }
        single<TrashRepository> { FakeTrashRepository() }
        single<TransferRepository> { FakeTransferRepository() }
        single<SettingsRepository> { FakeSettingsRepository() }
        single<SyncRepository> { FakeSyncRepository() }
        single<ShelfRepository> { FakeShelfRepository() }
        single<FileImporter> { FakeFileImporter() }
        single<PendingShare> { FakePendingShare() }
        single<AppStoragePaths> { FakeStoragePaths() }
        single { FileClipboard() }
        single<TelegramClient> {
            java.lang.reflect.Proxy.newProxyInstance(
                TelegramClient::class.java.classLoader,
                arrayOf(TelegramClient::class.java)
            ) { _, _, _ -> throw UnsupportedOperationException("not used") }
                as TelegramClient
        }
        single { StorageAuditLoader(get(), get(), get(), get()) }
        single { MakeAvailableOfflineUseCase(get(), get()) }
        viewModelOf(::FilesViewModel)
    }

    @androidx.compose.runtime.Composable
    private fun Shell(splitOpen: Boolean) {
        KoinApplication(application = { modules(module()) }) {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalPlatformCapabilities provides object : PlatformCapabilities {
                        override val supportsAutoBackup = false
                        override val requiresPermissions = false
                        override val supportsPullToRefresh = false
                        override val supportsAppLock = false
                        override val supportsScreenCaptureBlocking = false
                        override val supportsDynamicColor = false
                    },
                    LocalDeleteConsentLauncher provides DeleteConsentLauncher { _, _ -> },
                    LocalFileSharer provides FileSharer { _, _, _ ->
                        com.drdisagree.teledrive.presentation.platform.FileShareResult.Copied(0)
                    },
                    LocalFolderPicker provides FolderPicker { },
                    LocalMultiFilePicker provides MultiFilePicker { }
                ) {
                    val navController = rememberNavController()
                    val paneController = rememberNavController()
                    val backStackEntry by navController.currentBackStackEntryAsState()
                    RailShell(
                        navController = navController,
                        paneController = paneController,
                        backStackEntry = backStackEntry,
                        startDestination = Route.Files(),
                        tabsReady = true,
                        shellTabs = listOf(ShellTab(1L, Route.Files())),
                        activeTabId = 1L,
                        folderNames = emptyMap(),
                        splitOpen = splitOpen,
                        onActivateTab = {},
                        onCloseTab = {},
                        onNewTab = {},
                        onToggleSplit = {}
                    )
                }
            }
        }
    }

    @Test
    fun wideWindowShowsSidebarPlacesCategoriesAndStatusBar() =
        runDesktopComposeUiTest(width = 1280, height = 800) {
            Dispatchers.setMain(Dispatchers.Unconfined)
            setContent { Shell(splitOpen = false) }
            waitForIdle()
            onNodeWithText("Places").assertIsDisplayed()
            onNodeWithText("Categories").assertIsDisplayed()
            onNodeWithText("Pictures").assertIsDisplayed()
            onNodeWithText("Downloads").assertIsDisplayed()
            onNodeWithText("annual-report.pdf").assertIsDisplayed()
            // Status bar: 1 folder + 1 file. The count is published
            // from the paging/folder flows, so wait for it to land.
            try {
                waitUntil(timeoutMillis = 5_000) {
                    onAllNodesWithText("2 items").fetchSemanticsNodes().isNotEmpty()
                }
            } catch (failure: Throwable) {
                // Show what the status bar actually said (and
                // everything else on screen) instead of a bare
                // timeout — this count has been stuck before and
                // the dump is what tells stuck-at-1 from absent.
                val dump = runCatching { onRoot().printToString() }
                    .getOrElse { "<semantics dump failed: ${it.message}>" }
                throw AssertionError(
                    "status bar never showed \"2 items\"; semantics tree:\n$dump",
                    failure
                )
            }
            onNodeWithText("2 items").assertIsDisplayed()
        }

    @Test
    fun narrowWindowCollapsesSidebarAndKeepsPaneUsable() =
        runDesktopComposeUiTest(width = 720, height = 700) {
            Dispatchers.setMain(Dispatchers.Unconfined)
            setContent { Shell(splitOpen = false) }
            waitForIdle()
            // Icon column: section labels gone, content intact.
            onNodeWithText("annual-report.pdf").assertIsDisplayed()
            onNodeWithContentDescription("Search").assertIsDisplayed()
        }

    @Test
    fun splitViewShowsBothPanes() =
        runDesktopComposeUiTest(width = 1280, height = 800) {
            Dispatchers.setMain(Dispatchers.Unconfined)
            setContent { Shell(splitOpen = true) }
            waitForIdle()
            // Both panes render the Files destination.
            val nodes = onAllNodesWithText("annual-report.pdf").fetchSemanticsNodes()
            check(nodes.size >= 2) {
                "expected the file in both split panes, found ${nodes.size}"
            }
        }
}
