package com.drdisagree.teledrive.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.navigation.compose.rememberNavController
import androidx.paging.PagingData
import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.ImportSource
import com.drdisagree.teledrive.core.files.ImportedFile
import com.drdisagree.teledrive.core.files.LocalCleanup
import com.drdisagree.teledrive.core.files.PendingShare
import com.drdisagree.teledrive.core.telegram.TelegramCredentials
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.ConflictChoice
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileHashInfo
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.FolderSpaceBreakdown
import com.drdisagree.teledrive.domain.model.LinkMetadata
import com.drdisagree.teledrive.domain.model.MediaAlbum
import com.drdisagree.teledrive.domain.model.SettledCopy
import com.drdisagree.teledrive.domain.model.SettledMove
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.StorageSlice
import com.drdisagree.teledrive.domain.model.TagColour
import com.drdisagree.teledrive.domain.model.TagItemKind
import com.drdisagree.teledrive.domain.model.TagItemRef
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TrashItem
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.ShelfRepository
import com.drdisagree.teledrive.domain.repository.SyncRepository
import com.drdisagree.teledrive.domain.repository.SyncStats
import com.drdisagree.teledrive.domain.repository.TagRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.presentation.files.FileClipboard
import com.drdisagree.teledrive.presentation.files.FilesViewModel
import com.drdisagree.teledrive.presentation.navigation.AppNavHost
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
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Test
import org.koin.compose.KoinApplication
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * Regression test for the delivered-build failure in which every base
 * screen rendered blank over a healthy catalogue: the REAL AppNavHost
 * and the REAL Files destination, composed in the rail shell structure,
 * backed by a populated fake catalogue. The folder and file names must
 * be visible. (Bisect round 4: structure, branch switching and typed
 * routes/transitions already render in isolation, so this exercises
 * the real destinations and their ViewModels.)
 */
@OptIn(ExperimentalTestApi::class)
class FilesDestinationRenderTest {

    @org.junit.After
    fun tearDownMain() {
        Dispatchers.resetMain()
    }

    private val rootFolders = listOf(
        DriveFolder(
            id = "folder-music", parentId = null, name = "Music Player Apks",
            isHidden = false, isArchived = false, isFavorite = false,
            trashedAt = null, createdAt = 1L, modifiedAt = 1L, fileCount = 3
        ),
        DriveFolder(
            id = "folder-goddess", parentId = null, name = "Goddess Hunter",
            isHidden = false, isArchived = false, isFavorite = false,
            trashedAt = null, createdAt = 1L, modifiedAt = 1L, fileCount = 5
        )
    )

    private val rootFiles = listOf(
        DriveFile(
            id = "file-report", folderId = null, name = "annual-report.pdf",
            sizeBytes = 2048L, mimeType = "application/pdf", category = FileCategory.DOCUMENT,
            localPath = null, contentHash = null, chatId = -1001L, messageId = 11L,
            remoteFileId = "rf1", remoteUniqueId = "ru1", backupState = BackupState.BACKED_UP,
            isHidden = false, isArchived = false, isFavorite = false, isEncrypted = false,
            width = null, height = null, durationMs = null, trashedAt = null,
            createdAt = 1L, modifiedAt = 1L, addedAt = 1L
        ),
        DriveFile(
            id = "file-photo", folderId = null, name = "holiday-photo.jpg",
            sizeBytes = 4096L, mimeType = "image/jpeg", category = FileCategory.IMAGE,
            localPath = null, contentHash = null, chatId = -1001L, messageId = 12L,
            remoteFileId = "rf2", remoteUniqueId = "ru2", backupState = BackupState.BACKED_UP,
            isHidden = false, isArchived = false, isFavorite = false, isEncrypted = false,
            width = 800, height = 600, durationMs = null, trashedAt = null,
            createdAt = 1L, modifiedAt = 1L, addedAt = 1L
        )
    )

    @Test
    fun filesDestinationShowsPopulatedCatalogue() = runDesktopComposeUiTest(width = 1280, height = 800) {
        // collectAsStateWithLifecycle (used by every real screen) reads
        // Dispatchers.Main.immediate from repeatOnLifecycle; with
        // kotlinx-coroutines-test on the classpath that resolves to the
        // unset TestMainDispatcher in the Skiko test environment, so
        // give Main an eager dispatcher before composing.
        Dispatchers.setMain(Dispatchers.Unconfined)
        val fakeFiles = FakeFileRepository(rootFolders, rootFiles)
        val testModule = module {
            single<FileRepository> { fakeFiles }
            single<TrashRepository> { FakeTrashRepository() }
            single<TransferRepository> { FakeTransferRepository() }
            single<SettingsRepository> { FakeSettingsRepository() }
            single<SyncRepository> { FakeSyncRepository() }
            single<TagRepository> { FakeTagRepository() }
            single<ShelfRepository> { FakeShelfRepository() }
            single<FileImporter> { FakeFileImporter() }
            single<PendingShare> { FakePendingShare() }
            single<AppStoragePaths> { FakeStoragePaths() }
            single { FileClipboard() }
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
                        LocalFileSharer provides FileSharer { _, _, _ -> },
                        LocalFolderPicker provides FolderPicker { },
                        LocalMultiFilePicker provides MultiFilePicker { }
                    ) {
                        val controller = rememberNavController()
                        Row(modifier = Modifier.fillMaxSize()) {
                            NavigationRail {
                                NavigationRailItem(
                                    selected = true,
                                    onClick = {},
                                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                                    label = { Text("Files") }
                                )
                            }
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    AppNavHost(
                                        navController = controller,
                                        startDestination = Route.Files(),
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        verticalTabMotion = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithText("Music Player Apks").assertIsDisplayed()
        onNodeWithText("annual-report.pdf").assertIsDisplayed()
    }

    /**
     * Bisect round 5: the real startup sequence — the non-rail branch
     * composes first (entry unresolved), then the shell switches to the
     * rail branch around the same controller, then a peer navigation
     * (Files root -> Files folder, vertical tab motion) happens. The
     * real graph and destination must stay visible through all of it.
     */
    @Test
    fun filesSurvivesBranchSwitchAndPeerNavigation() = runDesktopComposeUiTest(width = 1280, height = 800) {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val insideFile = DriveFile(
            id = "file-inside", folderId = "folder-music", name = "inside-folder.mp3",
            sizeBytes = 8192L, mimeType = "audio/mpeg", category = FileCategory.AUDIO,
            localPath = null, contentHash = null, chatId = -1001L, messageId = 13L,
            remoteFileId = "rf3", remoteUniqueId = "ru3", backupState = BackupState.BACKED_UP,
            isHidden = false, isArchived = false, isFavorite = false, isEncrypted = false,
            width = null, height = null, durationMs = 180000L, trashedAt = null,
            createdAt = 1L, modifiedAt = 1L, addedAt = 1L
        )
        val fakeFiles = FakeFileRepository(rootFolders, rootFiles + insideFile)
        val testModule = module {
            single<FileRepository> { fakeFiles }
            single<TrashRepository> { FakeTrashRepository() }
            single<TransferRepository> { FakeTransferRepository() }
            single<SettingsRepository> { FakeSettingsRepository() }
            single<SyncRepository> { FakeSyncRepository() }
            single<TagRepository> { FakeTagRepository() }
            single<ShelfRepository> { FakeShelfRepository() }
            single<FileImporter> { FakeFileImporter() }
            single<PendingShare> { FakePendingShare() }
            single<AppStoragePaths> { FakeStoragePaths() }
            single { FileClipboard() }
            single { MakeAvailableOfflineUseCase(get(), get()) }
            viewModelOf(::FilesViewModel)
        }
        lateinit var controller: androidx.navigation.NavHostController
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
                        LocalFileSharer provides FileSharer { _, _, _ -> },
                        LocalFolderPicker provides FolderPicker { },
                        LocalMultiFilePicker provides MultiFilePicker { }
                    ) {
                        controller = rememberNavController()
                        var rail by androidx.compose.runtime.remember {
                            androidx.compose.runtime.mutableStateOf(false)
                        }
                        if (rail) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                NavigationRail {
                                    NavigationRailItem(
                                        selected = true,
                                        onClick = {},
                                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                                        label = { Text("Files") }
                                    )
                                }
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        AppNavHost(
                                            navController = controller,
                                            startDestination = Route.Files(),
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            verticalTabMotion = true
                                        )
                                    }
                                }
                            }
                        } else {
                            androidx.compose.foundation.layout.Box(
                                modifier = Modifier.fillMaxSize()
                            ) {
                                AppNavHost(
                                    navController = controller,
                                    startDestination = Route.Files(),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        androidx.compose.runtime.LaunchedEffect(Unit) { rail = true }
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithText("Music Player Apks").assertIsDisplayed()
        runOnIdle { controller.navigate(Route.Files(folderId = "folder-music")) }
        waitForIdle()
        onNodeWithText("inside-folder.mp3").assertIsDisplayed()
        runOnIdle { controller.navigate(Route.Files()) }
        waitForIdle()
        onNodeWithText("Music Player Apks").assertIsDisplayed()
    }
}

internal class FakeFileRepository(
    private val folders: List<DriveFolder>,
    private val files: List<DriveFile>
) : FileRepository {

    override fun pagedFiles(spec: FileQuerySpec): Flow<PagingData<DriveFile>> =
        flowOf(PagingData.from(files.filter { it.folderId == spec.folderId }))

    override fun observeFiles(spec: FileQuerySpec): Flow<List<DriveFile>> =
        flowOf(files.filter { it.folderId == spec.folderId })

    override suspend fun fileIdsInTree(folderId: String): List<String> =
        files.filter { it.folderId == folderId }.map { it.id }

    override suspend fun fileIds(spec: FileQuerySpec): List<String> =
        files.filter { it.folderId == spec.folderId }.map { it.id }

    override fun observeFile(id: String): Flow<DriveFile?> = flowOf(files.firstOrNull { it.id == id })

    override suspend fun getFile(id: String): DriveFile? = files.firstOrNull { it.id == id }

    override suspend fun getFiles(ids: List<String>): List<DriveFile> = files.filter { it.id in ids }

    override suspend fun recordFileOpened(id: String) = Unit

    override suspend fun resetOpenHistory() = Unit

    override suspend fun hashInfo(fileId: String): FileHashInfo = FileHashInfo(null, 1, 0)

    override suspend fun folderSpaceBreakdown(folderId: String): FolderSpaceBreakdown =
        FolderSpaceBreakdown(folderId, 0, 0, 0L, emptyList())

    override fun observeRecent(limit: Int): Flow<List<DriveFile>> = flowOf(files.take(limit))

    override fun observeAlbums(showHidden: Boolean, showArchived: Boolean): Flow<List<MediaAlbum>> =
        flowOf(emptyList())

    override fun observeFolders(
        parentId: String?,
        showHidden: Boolean,
        showArchived: Boolean,
        sortField: FileSortField,
        sortDirection: SortDirection
    ): Flow<List<DriveFolder>> = flowOf(folders.filter { it.parentId == parentId })

    override fun searchFolders(
        nameQuery: String,
        showHidden: Boolean,
        showArchived: Boolean
    ): Flow<List<DriveFolder>> = flowOf(folders.filter { it.name.contains(nameQuery, ignoreCase = true) })

    override fun observeStorageByCategory(): Flow<List<StorageSlice>> = flowOf(emptyList())

    override fun observeFolder(id: String): Flow<DriveFolder?> = flowOf(folders.firstOrNull { it.id == id })

    override suspend fun getFolder(id: String): DriveFolder? = folders.firstOrNull { it.id == id }

    override fun observeFavoriteFolders(): Flow<List<DriveFolder>> = flowOf(folders.filter { it.isFavorite })

    override fun observeAvailableOfflineFolders(): Flow<List<DriveFolder>> =
        flowOf(folders.filter { it.isAvailableOffline })

    override fun observeAvailableOfflineMissingIds(): Flow<List<String>> = flowOf(emptyList())

    override fun observeArchivedFolders(): Flow<List<DriveFolder>> = flowOf(folders.filter { it.isArchived })

    override fun observeHiddenFolders(): Flow<List<DriveFolder>> = flowOf(folders.filter { it.isHidden })

    override suspend fun createFolder(parentId: String?, name: String): AppResult<DriveFolder> =
        AppResult.Failure(AppError.NetworkUnavailable)

    override suspend fun folderNamesIn(parentId: String?): List<String> =
        folders.filter { it.parentId == parentId }.map { it.name }

    override suspend fun fileNamesIn(folderId: String?): List<String> =
        files.filter { it.folderId == folderId }.map { it.name }

    override suspend fun moveFilesWithConflicts(
        ids: List<String>,
        targetFolderId: String?,
        choices: Map<String, ConflictChoice>
    ): AppResult<SettledMove> = AppResult.Success(SettledMove(ids, emptyList()))

    override suspend fun copyFilesWithConflicts(
        ids: List<String>,
        targetFolderId: String?,
        choices: Map<String, ConflictChoice>
    ): AppResult<SettledCopy> = AppResult.Success(SettledCopy(ids, emptyList()))

    override suspend fun renameFile(id: String, newName: String): AppResult<Unit> = AppResult.Success(Unit)

    override suspend fun renameFolder(id: String, newName: String): AppResult<Unit> = AppResult.Success(Unit)

    override suspend fun moveFiles(ids: List<String>, targetFolderId: String?): AppResult<Unit> =
        AppResult.Success(Unit)

    override suspend fun copyFiles(ids: List<String>, targetFolderId: String?): AppResult<Int> =
        AppResult.Success(ids.size)

    override suspend fun moveFolder(id: String, targetParentId: String?): AppResult<Unit> = AppResult.Success(Unit)

    override suspend fun setFilesFavorite(ids: List<String>, favorite: Boolean) = Unit

    override suspend fun setFilesAvailableOffline(ids: List<String>, available: Boolean) = Unit

    override suspend fun setFilesHidden(ids: List<String>, hidden: Boolean) = Unit

    override suspend fun setFilesArchived(ids: List<String>, archived: Boolean) = Unit

    override suspend fun setFolderFavorite(id: String, favorite: Boolean) = Unit

    override suspend fun setFolderHidden(id: String, hidden: Boolean) = Unit

    override suspend fun setFolderArchived(id: String, archived: Boolean) = Unit

    override suspend fun setFolderAvailableOffline(id: String, available: Boolean) = Unit

    override suspend fun importLocalFile(
        localPath: String,
        folderId: String?,
        displayName: String?
    ): AppResult<DriveFile> = AppResult.Failure(AppError.NetworkUnavailable)

    override fun observeFilesByIds(ids: List<String>): Flow<List<DriveFile>> =
        flowOf(files.filter { it.id in ids })

    override suspend fun filesByIds(ids: List<String>): List<DriveFile> = files.filter { it.id in ids }

    override suspend fun reconcileLocalCopies(ids: List<String>) = Unit

    override suspend fun saveNote(
        fileId: String?,
        folderId: String?,
        title: String,
        body: String
    ): AppResult<String> = AppResult.Failure(AppError.NetworkUnavailable)

    override suspend fun readNote(fileId: String): AppResult<String> = AppResult.Failure(AppError.NetworkUnavailable)

    override suspend fun linkPreview(url: String): LinkMetadata? = null

    override suspend fun findDuplicate(localPath: String): DriveFile? = null

    override suspend fun sweepImportOrphans() = Unit

    override suspend fun resolveImportFolder(relativePath: String, parentId: String?): String? = null

    override suspend fun reviveTrashedCopy(localPath: String, folderId: suspend () -> String?): DriveFile? = null

    override suspend fun deleteLocalCopy(ids: List<String>): AppResult<LocalCleanup> =
        AppResult.Success(LocalCleanup(0))

    override fun observeReclaimableBytes(): Flow<Long> = flowOf(0L)

    override suspend fun freeUpSpace(): AppResult<LocalCleanup> = AppResult.Success(LocalCleanup(0))
}

internal class FakeTrashRepository : TrashRepository {
    override fun observeTrash(): Flow<List<TrashItem>> = flowOf(emptyList())
    override suspend fun repairTrashTree() = Unit
    override suspend fun trashedChildCounts(folderIds: List<String>): Map<String, Int> = emptyMap()
    override suspend fun trashedChildren(folderId: String): List<TrashItem> = emptyList()
    override suspend fun moveFilesToTrash(ids: List<String>): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun moveFolderToTrash(id: String): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun restoreFiles(ids: List<String>): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun restoreFolder(id: String): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun restoreFilesTo(ids: List<String>, targetFolderId: String?): AppResult<Unit> =
        AppResult.Success(Unit)
    override suspend fun restoreFolderTo(id: String, targetFolderId: String?): AppResult<Unit> =
        AppResult.Success(Unit)
    override suspend fun restoreAll(): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun deleteFilesPermanently(ids: List<String>): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun deleteFolderPermanently(id: String): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun emptyTrash(): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun clearExpired(days: Int): AppResult<Int> = AppResult.Success(0)
}

internal class FakeTransferRepository : TransferRepository {
    override fun observeSection(section: TransferSection, limit: Int): Flow<List<TransferTask>> =
        flowOf(emptyList())
    override fun observeSectionCount(section: TransferSection): Flow<Int> = flowOf(0)
    override fun observeActiveCount(): Flow<Int> = flowOf(0)
    override fun observeActiveForFile(fileId: String): Flow<TransferTask?> = flowOf(null)
    override fun observeActiveDownloads(): Flow<List<TransferTask>> = flowOf(emptyList())
    override suspend fun enqueueUpload(fileId: String, priority: Int): AppResult<String> =
        AppResult.Success(fileId)
    override suspend fun enqueuePendingUploads(): AppResult<Int> = AppResult.Success(0)
    override suspend fun enqueueBackupBatch(fileIds: List<String>, sessionId: String): AppResult<Int> =
        AppResult.Success(0)
    override suspend fun enqueueDownload(fileId: String, priority: Int): AppResult<String> =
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

internal class FakeSettingsRepository : SettingsRepository {
    private val state = MutableStateFlow(UserPreferences())
    override val preferences: Flow<UserPreferences> = state
    override suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        state.value = transform(state.value)
    }
    override suspend fun getTelegramCredentials(): TelegramCredentials? = null
    override suspend fun setTelegramCredentials(credentials: TelegramCredentials) = Unit
    override suspend fun hasStoredTelegramCredentials(): Boolean = false
    override suspend fun exportSettingsBackup(): String = "{}"
    override suspend fun importSettingsBackup(json: String): Boolean = false
    override suspend fun clearTelegramCredentials() = Unit
}

internal class FakeSyncRepository : SyncRepository {
    override val syncing: Flow<Boolean> = flowOf(false)
    override val indexedSoFar: Flow<Int> = flowOf(0)
    override val lockedFileCounts: Flow<Map<Long, Int>> = flowOf(emptyMap())
    override suspend fun fullResync(): AppResult<SyncStats> = AppResult.Success(SyncStats(0, 0, 0))
    override suspend fun incrementalSync(): AppResult<SyncStats> = AppResult.Success(SyncStats(0, 0, 0))
    override suspend fun syncOnStart(): AppResult<SyncStats> = AppResult.Success(SyncStats(0, 0, 0))
    override suspend fun catchUpWithRemote(): AppResult<SyncStats>? = AppResult.Success(SyncStats(0, 0, 0))
    override suspend fun followRemoteChanges() = Unit
}

internal class FakeTagRepository : TagRepository {
    override fun observeTags(): Flow<Map<TagItemRef, TagColour>> = flowOf(emptyMap())
    override fun observeColourNames(): Flow<Map<TagColour, String>> = flowOf(emptyMap())
    override fun observeColourCounts(): Flow<Map<TagColour, Int>> = flowOf(emptyMap())
    override fun observeFilesWithColour(colour: TagColour): Flow<List<DriveFile>> = flowOf(emptyList())
    override fun observeFoldersWithColour(colour: TagColour): Flow<List<DriveFolder>> = flowOf(emptyList())
    override suspend fun setTag(kind: TagItemKind, itemId: String, colour: TagColour?) = Unit
    override suspend fun renameColour(colour: TagColour, name: String) = Unit
}

internal class FakeShelfRepository : ShelfRepository {
    override fun observeShelf(): Flow<List<DriveFile>> = flowOf(emptyList())
    override suspend fun add(fileIds: List<String>) = Unit
    override suspend fun remove(fileIds: List<String>) = Unit
    override suspend fun clear() = Unit
    override suspend fun fileIds(): List<String> = emptyList()
}

internal class FakeFileImporter : FileImporter {
    override fun import(reference: String): ImportedFile? = null
    override fun expand(reference: String): List<ImportSource> = emptyList()
    override fun discard(imported: ImportedFile) = Unit
    override fun isStaged(path: String): Boolean = false
    override fun sweepOrphans(referencedPaths: Set<String>) = Unit
}

internal class FakePendingShare : PendingShare {
    override val uris: StateFlow<List<String>> = MutableStateFlow(emptyList())
    override val text: StateFlow<String?> = MutableStateFlow(null)
    override fun offer(incoming: List<String>) = Unit
    override fun clear() = Unit
    override fun offerText(incoming: String?) = Unit
    override fun clearText() = Unit
}

internal class FakeStoragePaths : AppStoragePaths {
    override val filesDir: File = File(System.getProperty("java.io.tmpdir"))
    override val cacheDir: File = File(System.getProperty("java.io.tmpdir"))
    override val externalCacheDir: File? = null
    override val externalStorageRoot: File? = null
}
