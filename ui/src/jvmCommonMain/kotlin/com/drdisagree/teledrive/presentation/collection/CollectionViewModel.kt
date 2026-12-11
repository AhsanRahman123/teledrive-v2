package com.drdisagree.teledrive.presentation.collection

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.FavouritePresentation
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.presentation.common.folderPathOrNull
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.files.CutItems
import com.drdisagree.teledrive.presentation.files.FileClipboard
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.core.telegram.TelegramMessageLink
import com.drdisagree.teledrive.resources.files_copied_to_clipboard
import com.drdisagree.teledrive.resources.files_link_copied
import com.drdisagree.teledrive.resources.files_link_unavailable
import com.drdisagree.teledrive.presentation.files.TrashUndoHistory
import com.drdisagree.teledrive.resources.files_copied_count
import com.drdisagree.teledrive.resources.files_cut_count
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CollectionViewModel(
    savedStateHandle: SavedStateHandle,
    private val fileRepository: FileRepository,
    private val trashRepository: TrashRepository,
    private val transferRepository: TransferRepository,
    private val makeAvailableOffline: MakeAvailableOfflineUseCase,
    private val clipboard: FileClipboard,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    val type: CollectionType = runCatching {
        CollectionType.valueOf(savedStateHandle.toRoute<Route.Collection>().type)
    }.getOrDefault(CollectionType.FAVORITES)

    private val _selection = MutableStateFlow<Set<String>>(emptySet())
    val selection: StateFlow<Set<String>> = _selection.asStateFlow()

    /** Select button: selection mode before anything is picked (parity 39). */
    private val _selectionModeEnabled = MutableStateFlow(false)
    val selectionModeEnabled: StateFlow<Boolean> = _selectionModeEnabled.asStateFlow()

    private val _folderSelection = MutableStateFlow<Set<String>>(emptySet())
    val folderSelection: StateFlow<Set<String>> = _folderSelection.asStateFlow()

    /** Favourite display aliases (Part 10.2), for the Favourites section's folder rows. */
    val favoriteAliases: StateFlow<Map<String, String>> =
        if (type == CollectionType.FAVORITES) {
            settingsRepository.preferences
                .map { FavouritePresentation.decode(it.favoritePresentation).aliases }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
        } else {
            MutableStateFlow(emptyMap())
        }

    val folders: StateFlow<List<DriveFolder>> = when (type) {
        // The Favourites section presents folders in the user's own
        // order (Part 10.2); the other collections keep catalogue order.
        CollectionType.FAVORITES -> combine(
            fileRepository.observeFavoriteFolders(),
            settingsRepository.preferences.map { it.favoritePresentation }
        ) { folders, encoded -> FavouritePresentation.ordered(encoded, folders) }

        CollectionType.AVAILABLE_OFFLINE -> fileRepository.observeAvailableOfflineFolders()
        CollectionType.ARCHIVED -> fileRepository.observeArchivedFolders()
        CollectionType.HIDDEN -> fileRepository.observeHiddenFolders()
        // Category collections gather files only; folders have no type.
        else -> flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _allSelected = MutableStateFlow(false)
    val allSelected: StateFlow<Boolean> = _allSelected.asStateFlow()

    private var rangeBase: Pair<Set<String>, Set<String>>? = null

    private val _sort = MutableStateFlow(
        FileSortField.DATE_ADDED to SortDirection.DESCENDING
    )
    val sort: StateFlow<Pair<FileSortField, SortDirection>> = _sort.asStateFlow()

    fun setSort(field: FileSortField, direction: SortDirection) {
        _sort.value = field to direction
    }

    private fun specFor(sort: Pair<FileSortField, SortDirection>) = FileQuerySpec(
        categories = listOfNotNull(type.category),
        favoritesOnly = type == CollectionType.FAVORITES,
        availableOfflineOnly = type == CollectionType.AVAILABLE_OFFLINE,
        hiddenOnly = type == CollectionType.HIDDEN,
        archivedOnly = type == CollectionType.ARCHIVED,
        showHidden = type == CollectionType.HIDDEN,
        showArchived = type == CollectionType.ARCHIVED,
        sortField = sort.first,
        sortDirection = sort.second
    )

    val previewSequence: StateFlow<PreviewSequence> = _sort.map { sort ->
        PreviewSequence(
            categories = listOfNotNull(type.category),
            favoritesOnly = type == CollectionType.FAVORITES,
            availableOfflineOnly = type == CollectionType.AVAILABLE_OFFLINE,
            hiddenOnly = type == CollectionType.HIDDEN,
            archivedOnly = type == CollectionType.ARCHIVED,
            sortField = sort.first,
            sortDirection = sort.second
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        PreviewSequence(
            categories = listOfNotNull(type.category),
            favoritesOnly = type == CollectionType.FAVORITES,
            availableOfflineOnly = type == CollectionType.AVAILABLE_OFFLINE,
            hiddenOnly = type == CollectionType.HIDDEN,
            archivedOnly = type == CollectionType.ARCHIVED,
            sortField = FileSortField.DATE_ADDED,
            sortDirection = SortDirection.DESCENDING
        )
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val files: Flow<PagingData<DriveFile>> = _sort
        .flatMapLatest { sort -> fileRepository.pagedFiles(specFor(sort)) }
        .cachedIn(viewModelScope)

    /** Files on their way down, keyed by id; a null progress means not started yet. */
    val downloads: StateFlow<Map<String, Float?>> =
        if (type == CollectionType.AVAILABLE_OFFLINE) {
            transferRepository.observeActiveDownloads().map { tasks ->
                tasks.associate { task ->
                    task.fileId.orEmpty() to task.progress.takeIf {
                        task.state == TransferState.RUNNING && it > 0f
                    }
                }
            }
        } else {
            flowOf(emptyMap())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val missingCount: StateFlow<Int> =
        if (type == CollectionType.AVAILABLE_OFFLINE) {
            combine(fileRepository.observeAvailableOfflineMissingIds(), downloads) { ids, active ->
                ids.count { it !in active }
            }
        } else {
            flowOf(0)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Folder path for a row's location line (parity item 40). */
    suspend fun folderPath(folderId: String): String? =
        fileRepository.folderPathOrNull(folderId)

    fun downloadMissing() {
        viewModelScope.launch { makeAvailableOffline.downloadMissing() }
    }

    fun startSelectionMode() {
        _selectionModeEnabled.update { true }
    }

    fun toggleSelection(id: String) {
        _allSelected.update { false }
        _selection.update { if (id in it) it - id else it + id }
    }

    fun toggleFolderSelection(id: String) {
        _allSelected.update { false }
        _folderSelection.update { if (id in it) it - id else it + id }
    }

    fun clearSelection() {
        _selectionModeEnabled.update { false }
        _allSelected.update { false }
        _selection.update { emptySet() }
        _folderSelection.update { emptySet() }
    }

    /** Selects every file in this collection, including pages not loaded yet. */
    fun selectAll() {
        viewModelScope.launch {
            _selection.update { fileRepository.fileIds(specFor(_sort.value)).toSet() }
            _folderSelection.update { folders.value.map { folder -> folder.id }.toSet() }
            _allSelected.update { true }
        }
    }

    private var bandMode =
        com.drdisagree.teledrive.presentation.components.BandSelectMode.ADD

    fun startRangeSelection() {
        startBandSelection(
            com.drdisagree.teledrive.presentation.components.BandSelectMode.ADD
        )
    }

    fun startBandSelection(
        mode: com.drdisagree.teledrive.presentation.components.BandSelectMode
    ) {
        rangeBase = _selection.value to _folderSelection.value
        bandMode = mode
    }

    fun extendRangeSelection(fileIds: List<String>, folderIds: List<String>) {
        val base = rangeBase ?: return
        _allSelected.update { false }
        _selection.update {
            com.drdisagree.teledrive.presentation.components.combineBandSelection(
                base.first, fileIds.toSet(), bandMode
            )
        }
        _folderSelection.update {
            com.drdisagree.teledrive.presentation.components.combineBandSelection(
                base.second, folderIds.toSet(), bandMode
            )
        }
    }

    fun invertSelection() {
        viewModelScope.launch {
            val allFileIds = fileRepository.fileIds(specFor(_sort.value)).toSet()
            val allFolderIds = folders.value.map { it.id }.toSet()
            _selection.update {
                com.drdisagree.teledrive.presentation.components.invertSelection(it, allFileIds)
            }
            _folderSelection.update {
                com.drdisagree.teledrive.presentation.components.invertSelection(it, allFolderIds)
            }
            _allSelected.update {
                _selection.value.size == allFileIds.size &&
                    _folderSelection.value.size == allFolderIds.size &&
                    (allFileIds.isNotEmpty() || allFolderIds.isNotEmpty())
            }
        }
    }

    fun endRangeSelection() {
        rangeBase = null
    }

    fun removeFromCollection() {
        val ids = _selection.value.toList()
        val folderIds = _folderSelection.value.toList()
        clearSelection()
        viewModelScope.launch {
            when (type) {
                CollectionType.FAVORITES -> {
                    if (ids.isNotEmpty()) fileRepository.setFilesFavorite(ids, false)
                    folderIds.forEach { fileRepository.setFolderFavorite(it, false) }
                }

                CollectionType.AVAILABLE_OFFLINE ->
                    makeAvailableOffline(ids, folderIds, available = false)

                CollectionType.ARCHIVED -> {
                    if (ids.isNotEmpty()) fileRepository.setFilesArchived(ids, false)
                    folderIds.forEach { fileRepository.setFolderArchived(it, false) }
                }

                CollectionType.HIDDEN -> {
                    if (ids.isNotEmpty()) fileRepository.setFilesHidden(ids, false)
                    folderIds.forEach { fileRepository.setFolderHidden(it, false) }
                }

                // A file's type is not a membership that can be removed;
                // the screen hides this action for category collections.
                else -> Unit
            }
        }
    }

    /** Selection overflow Download: queue every picked file (parity 39). */
    fun downloadSelected() {
        val fileIds = _selection.value.toList()
        val folderIds = _folderSelection.value.toList()
        clearSelection()
        viewModelScope.launch {
            val ids = (fileIds + folderIds.flatMap { fileRepository.fileIdsInTree(it) })
                .distinct()
            ids.forEach { transferRepository.enqueueDownload(it) }
        }
    }

    fun hasSelection(): Boolean =
        _selection.value.isNotEmpty() || _folderSelection.value.isNotEmpty()

    fun toggleSelectAll() {
        if (_allSelected.value) {
            clearSelection()
        } else {
            // Optimistic flip, as in Files: a rapid second Ctrl+A deselects.
            _allSelected.update { true }
            selectAll()
        }
    }

    /** Ctrl+C: pick the selection up as a copy for Ctrl+V in Files. */

    /** The t.me message link for the single selected file, or null when it has none. */
    suspend fun linkForSelection(): String? {
        val fileId = _selection.value.singleOrNull() ?: return null
        val file = fileRepository.getFile(fileId) ?: return null
        return TelegramMessageLink.of(file)
    }

    fun notifyLinkCopied(copied: Boolean) {
        _messages.tryEmit(
            UiText.Resource(
                if (copied) Res.string.files_link_copied
                else Res.string.files_link_unavailable
            )
        )
    }

    fun copyToClipboardSelected(): Boolean {
        val items = CutItems(
            _selection.value.toList(),
            _folderSelection.value.toList(),
            isCut = false
        )
        val total = items.fileIds.size + items.folderIds.size
        if (total == 0) return false
        clearSelection()
        clipboard.copy(items)
        _messages.tryEmit(UiText.Resource(Res.string.files_copied_to_clipboard, total))
        return true
    }

    /** Ctrl+X: pick the selection up as a move for Ctrl+V in Files. */
    fun cutSelected(): Boolean {
        val items = CutItems(_selection.value.toList(), _folderSelection.value.toList())
        val total = items.fileIds.size + items.folderIds.size
        if (total == 0) return false
        clearSelection()
        clipboard.cut(items)
        _messages.tryEmit(UiText.Resource(Res.string.files_cut_count, total))
        return true
    }

    fun trashSelected() {
        val ids = _selection.value.toList()
        val folderIds = _folderSelection.value.toList()
        clearSelection()
        trashHistory.recordTrashed(ids, folderIds)
        viewModelScope.launch {
            if (ids.isNotEmpty()) trashRepository.moveFilesToTrash(ids)
            folderIds.forEach { trashRepository.moveFolderToTrash(it) }
        }
    }

    // -- The behaviours every destination shares (wholeness gate) ------
    private val trashHistory = TrashUndoHistory(trashRepository)

    fun undo() {
        viewModelScope.launch { trashHistory.undo() }
    }

    fun redo() {
        viewModelScope.launch { trashHistory.redo() }
    }

    /** Right-click: select just this item for the context actions, unless it is already in the selection. */
    fun selectFileForContext(id: String) {
        if (id !in _selection.value) {
            _selection.value = setOf(id)
            _folderSelection.value = emptySet()
        }
    }

    fun selectFolderForContext(id: String) {
        if (id !in _folderSelection.value) {
            _folderSelection.value = setOf(id)
            _selection.value = emptySet()
        }
    }

    private val _renameTarget = MutableStateFlow<RenameTarget?>(null)
    val renameTarget: StateFlow<RenameTarget?> = _renameTarget.asStateFlow()

    data class RenameTarget(val id: String, val name: String, val isFolder: Boolean)

    fun requestRenameFile(file: DriveFile) {
        _renameTarget.value = RenameTarget(file.id, file.name, isFolder = false)
    }

    fun requestRenameFolder(folder: DriveFolder) {
        _renameTarget.value = RenameTarget(folder.id, folder.name, isFolder = true)
    }

    fun dismissRename() {
        _renameTarget.value = null
    }

    fun confirmRename(newName: String) {
        val target = _renameTarget.value ?: return
        _renameTarget.value = null
        clearSelection()
        viewModelScope.launch {
            if (target.isFolder) {
                fileRepository.renameFolder(target.id, newName)
            } else {
                fileRepository.renameFile(target.id, newName)
            }
        }
    }
}
