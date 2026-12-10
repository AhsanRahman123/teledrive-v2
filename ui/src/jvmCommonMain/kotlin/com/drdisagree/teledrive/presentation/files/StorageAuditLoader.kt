package com.drdisagree.teledrive.presentation.files

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.DeleteConsentRequest
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.toUiText
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Parity restore (item 37): builds the storage-audit snapshot for the Files
 * selection — app roots, database/TDLib paths, and per-file local-copy
 * ownership — and removes Pranto Drive-managed copies on request.
 *
 * In 1622b this lived inside FilesViewModel. It is a separate holder here so
 * FilesViewModel's constructor (and the render tests that build it) stay
 * untouched; FilesScreen injects this and feeds it the selected ids.
 */
class StorageAuditLoader(
    private val fileRepository: FileRepository,
    private val settingsRepository: SettingsRepository,
    private val storagePaths: AppStoragePaths,
    private val telegramClient: TelegramClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _snapshot = MutableStateFlow<StorageAuditSnapshot?>(null)
    val snapshot: StateFlow<StorageAuditSnapshot?> = _snapshot.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private val _deleteConsentRequests =
        MutableSharedFlow<DeleteConsentRequest>(extraBufferCapacity = 1)
    val deleteConsentRequests = _deleteConsentRequests.asSharedFlow()

    private var auditedFileIds: List<String> = emptyList()
    private var pendingLocalCopyIds: List<String> = emptyList()

    fun inspect(fileIds: List<String>, folderIds: List<String>) {
        scope.launch {
            // A folder audit expands to all library files beneath that folder so the user
            // can inspect each managed copy and TDLib path before choosing what to keep.
            auditedFileIds = (fileIds + folderIds.flatMap { folderId ->
                fileRepository.fileIdsInTree(folderId)
            }).distinct()
            load(auditedFileIds)
        }
    }

    fun refresh() {
        if (auditedFileIds.isNotEmpty()) load(auditedFileIds)
    }

    fun dismiss() {
        _snapshot.value = null
        auditedFileIds = emptyList()
    }

    fun deleteManagedCopies() {
        val ids = auditedFileIds
        if (ids.isEmpty()) return
        removeLocalCopies(ids)
    }

    fun retryLocalCopyRemoval() {
        removeLocalCopies(pendingLocalCopyIds)
    }

    private fun removeLocalCopies(ids: List<String>) {
        if (ids.isEmpty()) return
        scope.launch {
            when (val result = fileRepository.deleteLocalCopy(ids)) {
                is AppResult.Success -> {
                    val consent = result.value.consentRequest
                    if (consent != null) {
                        pendingLocalCopyIds = ids
                        _deleteConsentRequests.tryEmit(consent)
                    } else {
                        pendingLocalCopyIds = emptyList()
                        val cleanup = result.value
                        val summary = buildString {
                            append("Removed ")
                            append(cleanup.deletedCount)
                            append(" Pranto Drive-managed local copies.")
                            if (cleanup.keptOffline > 0) {
                                append(" Kept ")
                                append(cleanup.keptOffline)
                                append(" Available Offline files.")
                            }
                        }
                        _messages.tryEmit(UiText.Plain(summary))
                        load(ids)
                    }
                }

                is AppResult.Failure -> {
                    _messages.tryEmit(result.error.toUiText())
                    load(ids)
                }
            }
        }
    }

    private fun load(ids: List<String>) {
        if (ids.isEmpty()) return
        _snapshot.update { current -> current?.copy(loading = true) }
        scope.launch {
            val files = try {
                fileRepository.getFiles(ids)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _snapshot.value = StorageAuditSnapshot(
                    loading = false,
                    instanceRoot = storagePaths.filesDir.parentFile?.absolutePath.orEmpty(),
                    roots = emptyList(),
                    files = emptyList(),
                    lastCheckedAt = System.currentTimeMillis(),
                    error = error.message ?: "Could not load file records"
                )
                return@launch
            }

            val preferences = settingsRepository.preferences.first()
            val configuredDownloads = preferences.downloadDirectory
                ?.takeIf { it.isNotBlank() }
                ?.let(::File)
            val downloadsBase = configuredDownloads
                ?: storagePaths.externalStorageRoot?.let { root -> File(root, "Download") }
                ?: File(System.getProperty("user.home").orEmpty(), "Downloads")
            val downloadsRoot = File(downloadsBase, "TeleDrive")
            val appDataRoot = storagePaths.filesDir.parentFile ?: storagePaths.filesDir
            val appDataEnvironmentProfile = System.getenv("APPDATA")
                ?.takeIf { it.isNotBlank() }
                ?.let { File(it, "TeleDrive") }
            val typicalWindowsProfile = System.getProperty("os.name").orEmpty()
                .contains("win", ignoreCase = true)
                .takeIf { it }
                ?.let {
                    File(System.getProperty("user.home").orEmpty(), "AppData/Roaming/TeleDrive")
                }
            val tdlibRoot = File(storagePaths.filesDir, "tdlib")
            val tdlibFiles = File(tdlibRoot, "files")
            val roots = buildList {
                add(StorageAuditRoot("This app instance / profile", appDataRoot.absolutePath, appDataRoot.exists(), true))
                add(StorageAuditRoot("Build working directory", System.getProperty("user.dir").orEmpty(), File(System.getProperty("user.dir").orEmpty()).isDirectory, true))
                appDataEnvironmentProfile?.let {
                    add(
                        StorageAuditRoot(
                            "Current process APPDATA profile",
                            it.absolutePath,
                            it.exists(),
                            true
                        )
                    )
                }
                typicalWindowsProfile?.let {
                    add(
                        StorageAuditRoot(
                            "Typical Windows installed-app profile",
                            it.absolutePath,
                            it.exists(),
                            true
                        )
                    )
                }
                add(StorageAuditRoot("App files and database", storagePaths.filesDir.absolutePath, storagePaths.filesDir.exists(), true))
                add(StorageAuditRoot("Room database", File(storagePaths.filesDir, "teledrive.db").absolutePath, File(storagePaths.filesDir, "teledrive.db").isFile, false, File(storagePaths.filesDir, "teledrive.db").length()))
                add(StorageAuditRoot("Settings file", File(File(storagePaths.filesDir, "datastore"), "settings.preferences_pb").absolutePath, File(File(storagePaths.filesDir, "datastore"), "settings.preferences_pb").isFile, false, File(File(storagePaths.filesDir, "datastore"), "settings.preferences_pb").length()))
                add(StorageAuditRoot("TDLib database", File(tdlibRoot, "db").absolutePath, File(tdlibRoot, "db").isDirectory, true))
                add(StorageAuditRoot("TDLib local file cache", tdlibFiles.absolutePath, tdlibFiles.isDirectory, true))
                add(StorageAuditRoot("Pranto Drive-owned upload copies", File(storagePaths.filesDir, "local-copies").absolutePath, File(storagePaths.filesDir, "local-copies").isDirectory, true))
                add(StorageAuditRoot("App cache", storagePaths.cacheDir.absolutePath, storagePaths.cacheDir.isDirectory, true))
                add(StorageAuditRoot("Download destination", downloadsRoot.absolutePath, downloadsRoot.isDirectory, true))
            }
            val managedRoots = roots
                .filter { it.label in setOf(
                    "TDLib local file cache",
                    "Pranto Drive-owned upload copies",
                    "Download destination"
                ) }
                .map { File(it.path) } +
                listOf(File(storagePaths.filesDir, "imports"), File(storagePaths.filesDir, "notes"))

            val entries = files.map { driveFile ->
                val localFile = driveFile.localPath?.let(::File)
                val remoteInfoResult = driveFile.remoteFileId?.let { remoteId ->
                    try {
                        Result.success(telegramClient.resolveFile(remoteId))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Result.failure(error)
                    }
                }
                val remoteInfo = remoteInfoResult?.getOrNull()
                val tdlibPath = remoteInfo?.localPath
                val nativeFile = tdlibPath?.let(::File)
                val localManaged = driveFile.localPath?.let { path ->
                    isWithinManagedRoots(path, managedRoots)
                } ?: false
                StorageAuditFile(
                    id = driveFile.id,
                    name = driveFile.name,
                    expectedSizeBytes = driveFile.sizeBytes,
                    localPath = driveFile.localPath,
                    localExists = localFile?.isFile == true,
                    localSizeBytes = localFile?.takeIf { it.isFile }?.length(),
                    localIsTeleDriveManaged = localManaged,
                    telegramChatId = driveFile.chatId,
                    telegramMessageId = driveFile.messageId,
                    telegramRemoteFileId = driveFile.remoteFileId,
                    tdlibFileId = remoteInfo?.fileId,
                    tdlibPath = tdlibPath,
                    tdlibPathExists = nativeFile?.isFile == true,
                    tdlibPathIsTeleDriveManaged = remoteInfo != null &&
                            (tdlibPath == null ||
                                    isWithinManagedRoots(tdlibPath, managedRoots)),
                    tdlibSizeBytes = nativeFile?.takeIf { it.isFile }?.length(),
                    tdlibDownloadComplete = remoteInfo?.isDownloadingCompleted,
                    // v2's TelegramFileInfo does not report canBeDeleted.
                    tdlibCanBeDeleted = null,
                    tdlibError = remoteInfoResult?.exceptionOrNull()?.message
                )
            }

            _snapshot.value = StorageAuditSnapshot(
                loading = false,
                instanceRoot = appDataRoot.absolutePath,
                roots = roots,
                files = entries,
                lastCheckedAt = System.currentTimeMillis()
            )
        }
    }

    private fun isWithinManagedRoots(path: String, roots: List<File>): Boolean {
        val candidate = runCatching { File(path).canonicalFile.toPath() }.getOrNull()
            ?: return false
        return roots.any { root ->
            val normalizedRoot = runCatching { root.canonicalFile.toPath() }.getOrNull()
                ?: return@any false
            candidate.startsWith(normalizedRoot)
        }
    }
}
