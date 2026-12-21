package com.drdisagree.teledrive.presentation

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.PendingShare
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
import com.drdisagree.teledrive.core.telegram.TelegramClient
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
 * Regression test for the first delivered v2 build, in which every
 * base screen rendered blank over a healthy catalogue: a rail
 * section's divider (fillMaxWidth by default, since removed with
 * colour tagging) inside the rail's wrap-content column expanded the
 * NavigationRail to the full window width, pushing the content
 * column entirely off-screen. The rail rendered; destinations
 * composed off-screen; only non-rail screens ever showed.
 *
 * This composes the REAL RailShell — rail, tab strip and
 * navigation host — over a populated fake catalogue, and asserts the
 * Files destination's items and its right-edge search action are
 * actually on screen. It fails on the shipped structure and must
 * never be weakened: screens blank over healthy data must not ship.
 */
@OptIn(ExperimentalTestApi::class)
class RailShellRenderTest {

    @After
    fun tearDownMain() {
        // See ShellLayoutRenderTest: a leaked GlobalContext makes
        // the next test class reuse this test's fakes.
        stopKoin()
        Dispatchers.resetMain()
    }

    @Test
    fun railShellShowsFilesDestination() = runDesktopComposeUiTest(width = 1280, height = 800) {
        // collectAsStateWithLifecycle reads Dispatchers.Main.immediate;
        // give Main an eager dispatcher in the Skiko test environment.
        Dispatchers.setMain(Dispatchers.Unconfined)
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
                sizeBytes = 2048L, mimeType = "application/pdf", category = FileCategory.DOCUMENT,
                localPath = null, contentHash = null, chatId = -1001L, messageId = 11L,
                remoteFileId = "rf1", remoteUniqueId = "ru1", backupState = BackupState.BACKED_UP,
                isHidden = false, isArchived = false, isFavorite = false, isEncrypted = false,
                width = null, height = null, durationMs = null, trashedAt = null,
                createdAt = 1L, modifiedAt = 1L, addedAt = 1L
            )
        )
        val testModule = module {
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
            // Storage audit (parity item 37) is injected by FilesScreen; the
            // render never opens it, so a throwing Telegram stub is enough.
            single<TelegramClient> {
                java.lang.reflect.Proxy.newProxyInstance(
                    TelegramClient::class.java.classLoader,
                    arrayOf(TelegramClient::class.java)
                ) { _, _, _ -> throw UnsupportedOperationException("not used in render test") }
                    as TelegramClient
            }
            single { StorageAuditLoader(get(), get(), get(), get()) }
            single { MakeAvailableOfflineUseCase(get(), get()) }
            viewModelOf(::FilesViewModel)
        }
        setContent {
            KoinApplication(application = { modules(testModule) }) {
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
                            splitOpen = false,
                            onActivateTab = {},
                            onCloseTab = {},
                            onNewTab = {},
                            onToggleSplit = {}
                        )
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithText("Music Player Apks").assertIsDisplayed()
        onNodeWithText("annual-report.pdf").assertIsDisplayed()
        // Right-edge witness: the Files top bar's search action sits at
        // the far right of the content area, so it also catches the
        // content column being shifted/clipped past the window edge.
        onNodeWithContentDescription("Search").assertIsDisplayed()
    }
}
