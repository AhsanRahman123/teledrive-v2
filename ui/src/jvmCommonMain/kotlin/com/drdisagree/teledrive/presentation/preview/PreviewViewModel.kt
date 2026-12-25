package com.drdisagree.teledrive.presentation.preview

import com.drdisagree.teledrive.core.common.runGuarded
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.message_download_queued
import com.drdisagree.teledrive.resources.message_moved_to_trash
import com.drdisagree.teledrive.resources.files_copied_all
import com.drdisagree.teledrive.resources.message_renamed
import com.drdisagree.teledrive.resources.message_upload_queued
import com.drdisagree.teledrive.resources.preview_added_favorites
import com.drdisagree.teledrive.resources.preview_archived
import com.drdisagree.teledrive.resources.preview_hidden
import com.drdisagree.teledrive.resources.preview_local_copy_removed
import com.drdisagree.teledrive.resources.preview_nothing_to_remove
import com.drdisagree.teledrive.resources.preview_removed_favorites
import com.drdisagree.teledrive.resources.preview_unarchived
import com.drdisagree.teledrive.resources.preview_unhidden
import com.drdisagree.teledrive.core.files.DeleteConsentRequest
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.LinkMetadata
import com.drdisagree.teledrive.domain.model.PdfEngine
import com.drdisagree.teledrive.domain.model.PreviewBackgroundMode
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.folderPathOrNull
import com.drdisagree.teledrive.presentation.common.toUiText
import com.drdisagree.teledrive.presentation.navigation.Route
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class PreviewViewModel(
    savedStateHandle: SavedStateHandle,
    private val fileRepository: FileRepository,
    private val trashRepository: TrashRepository,
    private val transferRepository: TransferRepository,
    private val settingsRepository: SettingsRepository,
    private val contentResolver: PreviewContentResolver
) : ViewModel() {

    private val route: Route.Preview = savedStateHandle.toRoute()

    /**
     * 2.1.19: the file this viewer was opened on, known before the
     * queue loads. The desktop viewer claims it as the full-player
     * surface on entry so re-expanding the mini video hides it at
     * once instead of overlaying the Opening frame.
     */
    val routeFileId: String get() = route.fileId

    private val _targetCategory = MutableStateFlow<FileCategory?>(null)

    /** Category of the opened file, published as soon as it loads
     * (before the queue is ready) so a video open can show its
     * dark stage instead of a white Opening screen. */
    val targetCategory: StateFlow<FileCategory?> = _targetCategory.asStateFlow()

    private val _uiState = MutableStateFlow(PreviewUiState())
    val uiState: StateFlow<PreviewUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _infoTarget = MutableStateFlow<DriveFile?>(null)
    val infoTarget: StateFlow<DriveFile?> = _infoTarget.asStateFlow()

    private val contentCache = mutableMapOf<String, StateFlow<PreviewContent>>()

    init {
        viewModelScope.launch {
            val target = fileRepository.getFile(route.fileId)
            if (target == null) {
                _uiState.update { it.copy(closed = true) }
                return@launch
            }
            _targetCategory.value = target.category
            // Every open funnels through here, so this is where the
            // search ranking's open history is recorded (§3.2).
            fileRepository.recordFileOpened(target.id)
            val explicitIds = route.fileIds
                ?.split(CATEGORY_SEPARATOR)
                ?.filter { it.isNotBlank() }
                .orEmpty()
            if (explicitIds.isNotEmpty()) {
                val byId = fileRepository.observeFilesByIds(explicitIds).first()
                    .associateBy { it.id }
                val files = explicitIds.mapNotNull { byId[it] }
                // Header count context: an explicit sequence
                // opened from a folder (audio-folder shuffle)
                // keeps that folder's name; a bare selection /
                // search sequence has no folder name to show.
                val explicitContextName = if (route.filterByFolder) {
                    route.folderId?.let {
                        fileRepository.getFolder(it)?.name
                    }
                } else {
                    null
                }
                _uiState.update {
                    it.copy(
                        files = files,
                        initialIndex = files.indexOfFirst { file -> file.id == target.id }
                            .coerceAtLeast(0),
                        ready = true,
                        contextFolderName = explicitContextName
                    )
                }
                return@launch
            }
            val prefs = settingsRepository.preferences.first()
            val categories = route.categories
                ?.split(CATEGORY_SEPARATOR)
                ?.mapNotNull { name -> runCatching { FileCategory.valueOf(name) }.getOrNull() }
                .orEmpty()
            val sortField = route.sortField
                ?.let { name -> runCatching { FileSortField.valueOf(name) }.getOrNull() }
            val spec = when {
                sortField != null -> FileQuerySpec(
                    folderId = route.folderId,
                    filterByFolder = route.filterByFolder,
                    includeSubfolders = route.includeSubfolders,
                    excludeExtensions = route.excludeExtensions
                        ?.split(CATEGORY_SEPARATOR)?.filter { it.isNotBlank() }.orEmpty(),
                    categories = categories,
                    nameQuery = route.nameQuery,
                    favoritesOnly = route.favoritesOnly,
                    availableOfflineOnly = route.availableOfflineOnly,
                    hiddenOnly = route.hiddenOnly,
                    archivedOnly = route.archivedOnly,
                    backedUpOnly = route.backedUpOnly,
                    notBackedUpOnly = route.notBackedUpOnly,
                    missingThumbnailOnly = route.missingThumbnailOnly,
                    withThumbnailOnly = route.withThumbnailOnly,
                    extension = route.extension,
                    extensions = route.extensions?.split(CATEGORY_SEPARATOR)?.filter { it.isNotBlank() }.orEmpty(),
                    minSizeBytes = route.minSizeBytes,
                    maxSizeBytes = route.maxSizeBytes,
                    modifiedAfter = route.modifiedAfter,
                    modifiedBefore = route.modifiedBefore,
                    showHidden = route.showHidden || route.hiddenOnly || target.isHidden,
                    showArchived = route.showArchived || route.archivedOnly || target.isArchived,
                    sortField = sortField,
                    sortDirection = if (route.sortDescending) {
                        SortDirection.DESCENDING
                    } else {
                        SortDirection.ASCENDING
                    }
                )

                route.mediaOnly -> FileQuerySpec(
                    categories = listOf(FileCategory.IMAGE, FileCategory.VIDEO),
                    showHidden = target.isHidden,
                    showArchived = target.isArchived,
                    sortField = prefs.sortField,
                    sortDirection = prefs.sortDirection
                )

                else -> FileQuerySpec(
                    folderId = target.folderId,
                    filterByFolder = true,
                    showHidden = target.isHidden,
                    showArchived = target.isArchived,
                    sortField = prefs.sortField,
                    sortDirection = prefs.sortDirection
                )
            }
            val siblings = fileRepository.observeFiles(spec).first()
            // Item 12: enforce the queue scope at switch time, so
            // next/prev/shuffle/auto-advance can never leave the kind.
            val scopeKinds = route.kindScope
                ?.split(CATEGORY_SEPARATOR)
                ?.mapNotNull { com.drdisagree.teledrive.core.files.FileKind.fromName(it) }
                ?.toSet()
            val scoped = if (scopeKinds.isNullOrEmpty()) siblings else {
                com.drdisagree.teledrive.domain.model.QueueScope(scopeKinds).filter(siblings)
            }
            val files = if (scoped.any { it.id == target.id }) scoped else listOf(target)
            // Header count context: album/files/audio folder
            // when folder-scoped; the target's own folder for
            // the bare-preview sibling fallback; none for
            // global media or cross-folder queries.
            val contextFolderId = when {
                route.filterByFolder -> route.folderId
                sortField == null && !route.mediaOnly -> target.folderId
                else -> null
            }
            val contextName = contextFolderId?.let {
                fileRepository.getFolder(it)?.name
            }
            _uiState.update {
                it.copy(
                    files = files,
                    initialIndex = files.indexOfFirst { file -> file.id == target.id }
                        .coerceAtLeast(0),
                    ready = true,
                    contextFolderName = contextName
                )
            }
        }
    }

    /** Image/video preview background (parity item 45). */
    val previewBackgroundMode: StateFlow<PreviewBackgroundMode> =
        settingsRepository.preferences
            .map { it.previewBackgroundMode }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                PreviewBackgroundMode.THEME
            )

    // Synchronous read-your-write (guardian F5): the toggle
    // lands in the override at once, so toggle-then-close
    // immediately reads the new value; the persisted write
    // catches up behind it and clears the override on agreement.
    private val backgroundPlaybackOverride =
        MutableStateFlow<Boolean?>(null)
    val backgroundPlayback: StateFlow<Boolean> = combine(
        settingsRepository.preferences.map { it.backgroundPlayback },
        backgroundPlaybackOverride
    ) { persisted, override ->
        if (override != null && override == persisted) {
            // Agreement: persisted owns it again (cleared in
            // the collector below; value is the same either way).
            persisted
        } else {
            override ?: persisted
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val preferredAudioLanguage: StateFlow<String> = settingsRepository.preferences
        .map { it.preferredAudioLanguage }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val preferredSubtitleLanguage: StateFlow<String> = settingsRepository.preferences
        .map { it.preferredSubtitleLanguage }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    /** The PDF engine choice (Part 11.2); the desktop preview honours SYSTEM. */
    val pdfEngine: StateFlow<PdfEngine> = settingsRepository.preferences
        .map { it.pdfEngine }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PdfEngine.BUILT_IN)

    fun setBackgroundPlayback(enabled: Boolean) {
        // Synchronous first (F5), persist behind it.
        backgroundPlaybackOverride.value = enabled
        viewModelScope.launch {
            settingsRepository.update { it.copy(backgroundPlayback = enabled) }
            // Clear only once the persisted flow agrees, so
            // the value never flickers back to the stale one.
            settingsRepository.preferences
                .map { it.backgroundPlayback }
                .first { it == enabled }
            if (backgroundPlaybackOverride.value == enabled) {
                backgroundPlaybackOverride.value = null
            }
        }
    }

    fun setPreferredAudioLanguage(language: String) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(preferredAudioLanguage = language) }
        }
    }

    fun setPreferredSubtitleLanguage(language: String) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(preferredSubtitleLanguage = language) }
        }
    }

    /**
     * Follows the row and transfer queue, so a started download shows progress and the viewer
     * switches when it lands.
     */
    /** Forget a file's resolved content so the next ask fetches afresh (retry after a stall). */
    fun invalidateContent(fileId: String) {
        contentCache.keys.removeAll { it.startsWith("$fileId|") }
    }

    fun contentFor(file: DriveFile): StateFlow<PreviewContent> =
        contentFor(file, PreviewFetchPolicy.DEFAULT)

    fun contentFor(file: DriveFile, policy: PreviewFetchPolicy): StateFlow<PreviewContent> =
        contentCache.getOrPut(file.id + "|" + policy.hashCode()) {
            combine(
                fileRepository.observeFile(file.id),
                transferRepository.observeActiveForFile(file.id)
            ) { latest, transfer ->
                val incoming = transfer?.takeIf { it.type.isIncoming }
                (latest ?: file) to incoming
            }
                .distinctUntilChanged()
                .flatMapLatest { (latest, incoming) ->
                    if (incoming != null) {
                        flowOf(
                            PreviewContent.DownloadProgress(
                                transferred = incoming.transferredBytes,
                                total = incoming.sizeBytes,
                                finishing = incoming.sizeBytes > 0 &&
                                    incoming.transferredBytes >= incoming.sizeBytes
                            )
                        )
                    } else {
                        contentResolver.resolve(latest, policy)
                    }
                }
                .stateIn(
                    viewModelScope,
                    SharingStarted.Lazily,
                    PreviewContent.Loading
                )
        }

    fun observeFile(fileId: String): Flow<DriveFile?> = fileRepository.observeFile(fileId)

    fun download(file: DriveFile) {
        viewModelScope.launch {
            when (val result = transferRepository.enqueueDownload(file.id)) {
                is AppResult.Success -> _messages.tryEmit(UiText.Resource(Res.string.message_download_queued))
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun upload(file: DriveFile) {
        viewModelScope.launch {
            when (val result = transferRepository.enqueueUpload(file.id)) {
                is AppResult.Success -> _messages.tryEmit(UiText.Resource(Res.string.message_upload_queued))
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    private val _deleteConsentRequests =
        MutableSharedFlow<DeleteConsentRequest>(extraBufferCapacity = 1)
    val deleteConsentRequests = _deleteConsentRequests.asSharedFlow()
    private var pendingLocalCopyId: String? = null

    fun freeUpSpace(file: DriveFile) {
        removeLocalCopy(file.id)
    }

    fun retryLocalCopyRemoval() {
        pendingLocalCopyId?.let(::removeLocalCopy)
    }

    private suspend fun refreshFile(fileId: String) {
        val updated = fileRepository.getFiles(listOf(fileId)).firstOrNull() ?: return
        _uiState.update { state ->
            state.copy(files = state.files.map { if (it.id == fileId) updated else it })
        }
    }

    private fun removeLocalCopy(fileId: String) {
        viewModelScope.launch {
            when (val result = fileRepository.deleteLocalCopy(listOf(fileId))) {
                is AppResult.Success -> {
                    val consent = result.value.consentRequest
                    if (consent != null) {
                        pendingLocalCopyId = fileId
                        _deleteConsentRequests.tryEmit(consent)
                    } else {
                        pendingLocalCopyId = null
                        _messages.tryEmit(
                            if (result.value.deletedCount > 0) {
                                UiText.Resource(Res.string.preview_local_copy_removed)
                            } else {
                                UiText.Resource(Res.string.preview_nothing_to_remove)
                            }
                        )
                    }
                    refreshFile(fileId)
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun setFavorite(file: DriveFile, favorite: Boolean) {
        viewModelScope.launch {
            fileRepository.setFilesFavorite(listOf(file.id), favorite)
            refreshFile(file.id)
            _messages.tryEmit(
                if (favorite) UiText.Resource(Res.string.preview_added_favorites) else UiText.Resource(
                    Res.string.preview_removed_favorites
                )
            )
        }
    }

    fun setHidden(file: DriveFile, hidden: Boolean) {
        viewModelScope.launch {
            fileRepository.setFilesHidden(listOf(file.id), hidden)
            refreshFile(file.id)
            _messages.tryEmit(
                if (hidden) UiText.Resource(Res.string.preview_hidden) else UiText.Resource(
                    Res.string.preview_unhidden
                )
            )
        }
    }

    fun setArchived(file: DriveFile, archived: Boolean) {
        viewModelScope.launch {
            fileRepository.setFilesArchived(listOf(file.id), archived)
            refreshFile(file.id)
            _messages.tryEmit(
                if (archived) UiText.Resource(Res.string.preview_archived) else UiText.Resource(
                    Res.string.preview_unarchived
                )
            )
        }
    }

    fun rename(file: DriveFile, newName: String) {
        viewModelScope.launch {
            when (val result = fileRepository.renameFile(file.id, newName)) {
                is AppResult.Success -> {
                    refreshFile(file.id)
                    _messages.tryEmit(UiText.Resource(Res.string.message_renamed))
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    /** Destination picker data for Copy to / Move to (parity item 41). */
    suspend fun childFolders(parentId: String?): List<DriveFolder> =
        fileRepository.observeFolders(
            parentId = parentId,
            showHidden = true,
            showArchived = true
        ).first()

    suspend fun createFolderIn(parentId: String?, name: String): DriveFolder? =
        (fileRepository.createFolder(parentId, name)
            as? AppResult.Success)?.value

    fun copyTo(file: DriveFile, targetFolderId: String?) {
        viewModelScope.launch {
            when (val result = fileRepository.copyFiles(listOf(file.id), targetFolderId)) {
                is AppResult.Success ->
                    _messages.tryEmit(UiText.Resource(Res.string.files_copied_all, result.value))
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun moveTo(file: DriveFile, targetFolderId: String?) {
        if (file.folderId == targetFolderId) return
        viewModelScope.launch {
            when (val result = fileRepository.moveFiles(listOf(file.id), targetFolderId)) {
                is AppResult.Success -> {
                    // The file left this folder's sequence, like trash:
                    // drop it from the pager, close if it was the last one.
                    val remaining = _uiState.value.files.filterNot { it.id == file.id }
                    if (remaining.isEmpty()) {
                        _uiState.update { it.copy(closed = true) }
                    } else {
                        _uiState.update { it.copy(files = remaining) }
                    }
                }
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun moveToTrash(file: DriveFile) {
        viewModelScope.launch {
            val trashed = runGuarded(
                onFailure = { failure ->
                    _messages.tryEmit(
                        UiText.Plain(
                            "Could not move to Trash: " +
                                (failure.message ?: "unknown error")
                        )
                    )
                }
            ) {
                trashRepository.moveFilesToTrash(listOf(file.id))
                true
            } ?: false
            if (!trashed) return@launch
            _messages.tryEmit(UiText.Resource(Res.string.message_moved_to_trash))
            val remaining = _uiState.value.files.filterNot { it.id == file.id }
            if (remaining.isEmpty()) {
                _uiState.update { it.copy(closed = true) }
            } else {
                _uiState.update { it.copy(files = remaining) }
            }
        }
    }

    val textScale: StateFlow<Float> = settingsRepository.preferences
        .map { it.textPreviewScale }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1f)

    fun setTextScale(scale: Float) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(textPreviewScale = scale) }
        }
    }

    private val linkCache = mutableMapOf<String, LinkMetadata?>()

    suspend fun linkPreview(url: String): LinkMetadata? =
        linkCache.getOrPut(url) { fileRepository.linkPreview(url) }

    fun showInfo(file: DriveFile) {
        viewModelScope.launch {
            _infoTarget.update { fileRepository.getFile(file.id) ?: file }
        }
    }

    fun dismissInfo() = _infoTarget.update { null }

    /** Full Drive folder path for the info sheet's location line. */
    suspend fun folderPath(folderId: String): String? =
        fileRepository.folderPathOrNull(folderId)
}
