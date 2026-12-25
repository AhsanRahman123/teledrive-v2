package com.drdisagree.teledrive.presentation.collection

import com.drdisagree.teledrive.core.common.runGuarded
import com.drdisagree.teledrive.presentation.components.zoomedIn
import com.drdisagree.teledrive.presentation.components.zoomedOut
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
import com.drdisagree.teledrive.presentation.platform.FileShareResult
import com.drdisagree.teledrive.presentation.files.CutItems
import com.drdisagree.teledrive.presentation.files.FileClipboard
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.core.telegram.TelegramMessageLink
import com.drdisagree.teledrive.resources.files_copied_to_clipboard
import com.drdisagree.teledrive.resources.files_queued_for_download
import com.drdisagree.teledrive.resources.files_share_empty_folder
import com.drdisagree.teledrive.resources.files_share_needs_local
import com.drdisagree.teledrive.resources.files_copy_files_none
import com.drdisagree.teledrive.resources.files_copy_files_partial
import com.drdisagree.teledrive.resources.files_share_partial
import com.drdisagree.teledrive.resources.files_share_links_copied
import com.drdisagree.teledrive.resources.files_share_copied_count
import com.drdisagree.teledrive.resources.shelf_removed
import com.drdisagree.teledrive.resources.files_shelf_added
import com.drdisagree.teledrive.resources.files_favorite_removed
import com.drdisagree.teledrive.resources.files_favorite_added
import com.drdisagree.teledrive.presentation.files.LinkPlan
import com.drdisagree.teledrive.presentation.files.planLinks
import com.drdisagree.teledrive.presentation.files.planCopyFiles
import com.drdisagree.teledrive.presentation.files.planShare
import com.drdisagree.teledrive.presentation.files.ShareRequest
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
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
    private val settingsRepository: SettingsRepository,
    private val shelfRepository: com.drdisagree.teledrive.domain.repository.ShelfRepository,
    private val storagePaths: com.drdisagree.teledrive.core.files.AppStoragePaths,
    private val dropImporter: com.drdisagree.teledrive.presentation.files.DropImporter
) : ViewModel() {

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private val _shareRequests = MutableSharedFlow<ShareRequest>(extraBufferCapacity = 2)
    val shareRequests = _shareRequests.asSharedFlow()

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

    /** True selection totals, folder contents included (slice 9, D23). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val selectionTotals: StateFlow<com.drdisagree.teledrive.domain.model.SelectionTotals> =
        combine(_selection, _folderSelection) { ids, folderIds -> ids to folderIds }
            .flatMapLatest { (ids, folderIds) ->
                fileRepository.observeSelectionTotals(ids.toList(), folderIds.toList())
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                com.drdisagree.teledrive.domain.model.SelectionTotals()
            )


    private val _propertiesOpen = MutableStateFlow(false)
    val propertiesOpen: StateFlow<Boolean> = _propertiesOpen.asStateFlow()

    private val _selectionProperties =
        MutableStateFlow<com.drdisagree.teledrive.domain.model.SelectionProperties?>(null)
    val selectionProperties:
        StateFlow<com.drdisagree.teledrive.domain.model.SelectionProperties?> =
        _selectionProperties.asStateFlow()

    fun showSelectionProperties() {
        val fileIds = _selection.value.toList()
        val folderIds = _folderSelection.value.toList()
        if (fileIds.isEmpty() && folderIds.isEmpty()) return
        _propertiesOpen.value = true
        _selectionProperties.value = null
        viewModelScope.launch {
            _selectionProperties.value = runCatching {
                fileRepository.selectionProperties(fileIds, folderIds)
            }.getOrElse {
                com.drdisagree.teledrive.domain.model.SelectionProperties()
            }
        }
        clearSelection()
    }

    fun dismissProperties() {
        _propertiesOpen.value = false
        _selectionProperties.value = null
    }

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

    // One layout mechanism (field test #5): this section's own
    // remembered view/sort, else the global default from Settings.
    private val memoryKey =
        com.drdisagree.teledrive.domain.model.FolderViewMemory.collectionKey(type.name)

    val viewState: StateFlow<com.drdisagree.teledrive.domain.model.FolderViewState> =
        settingsRepository.preferences
            .map { prefs ->
                com.drdisagree.teledrive.domain.model.FolderViewMemory
                    .resolveKey(prefs.folderViewMemory, memoryKey, prefs)
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                com.drdisagree.teledrive.domain.model.FolderViewState(
                    viewMode = com.drdisagree.teledrive.domain.model.ViewMode.GRID,
                    gridSize = 3,
                    sortField = FileSortField.DATE_ADDED,
                    sortDirection = SortDirection.DESCENDING
                )
            )

    fun setViewMode(mode: com.drdisagree.teledrive.domain.model.ViewMode) {
        viewModelScope.launch {
            settingsRepository.update { prefs ->
                val current = com.drdisagree.teledrive.domain.model.FolderViewMemory
                    .resolveKey(prefs.folderViewMemory, memoryKey, prefs)
                prefs.copy(
                    folderViewMemory = com.drdisagree.teledrive.domain.model.FolderViewMemory
                        .withEntryKey(
                            prefs.folderViewMemory,
                            memoryKey,
                            current.copy(viewMode = mode)
                        )
                )
            }
        }
    }

    /**
     * Ctrl+scroll layout zoom. Per-layout isolation like Files
     * (his spec): Grid zooms by columns, List/Details scale rows,
     * zooming never switches layout or touches another layout.
     */
    fun zoomIn() = applyZoom(zoomIn = true)

    fun zoomOut() = applyZoom(zoomIn = false)

    private fun applyZoom(zoomIn: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { prefs ->
                val current = com.drdisagree.teledrive.domain.model.FolderViewMemory
                    .resolveKey(prefs.folderViewMemory, memoryKey, prefs)
                prefs.copy(
                    folderViewMemory = com.drdisagree.teledrive.domain.model.FolderViewMemory
                        .withEntryKey(
                            prefs.folderViewMemory,
                            memoryKey,
                            current.withLayoutZoom(zoomIn)
                        )
                )
            }
        }
    }

    private val _sort = MutableStateFlow(
        FileSortField.DATE_ADDED to SortDirection.DESCENDING
    )
    val sort: StateFlow<Pair<FileSortField, SortDirection>> = _sort.asStateFlow()

    // False until the remembered sort is seeded. Paging/count wait for
    // it: seeding after the first emission used to run the whole
    // page+count query pair twice per entry whenever the remembered
    // sort differed from the default (2026-12-24 section CPU §4).
    private val _sortSeeded = MutableStateFlow(false)

    init {
        // Seed sort from this section's memory / the global default.
        viewModelScope.launch {
            val prefs = settingsRepository.preferences.first()
            val remembered = com.drdisagree.teledrive.domain.model.FolderViewMemory
                .entryKey(prefs.folderViewMemory, memoryKey)
            if (remembered != null) {
                _sort.value = remembered.sortField to remembered.sortDirection
            }
            _sortSeeded.value = true
        }
    }

    fun setSort(field: FileSortField, direction: SortDirection) {
        _sort.value = field to direction
        viewModelScope.launch {
            settingsRepository.update { prefs ->
                val current = com.drdisagree.teledrive.domain.model.FolderViewMemory
                    .resolveKey(prefs.folderViewMemory, memoryKey, prefs)
                prefs.copy(
                    folderViewMemory = com.drdisagree.teledrive.domain.model.FolderViewMemory
                        .withEntryKey(
                            prefs.folderViewMemory,
                            memoryKey,
                            current.copy(sortField = field, sortDirection = direction)
                        )
                )
            }
        }
    }

    /** Subtype filter inside a category section (field test #20); null = all. */
    private val _subtype = MutableStateFlow<
        com.drdisagree.teledrive.domain.model.SubtypeFilter?
    >(null)
    val subtype: StateFlow<com.drdisagree.teledrive.domain.model.SubtypeFilter?> =
        _subtype.asStateFlow()

    fun setSubtype(filter: com.drdisagree.teledrive.domain.model.SubtypeFilter?) {
        _subtype.value = if (_subtype.value?.id == filter?.id) null else filter
    }

    private fun specFor(
        sort: Pair<FileSortField, SortDirection>,
        subtype: com.drdisagree.teledrive.domain.model.SubtypeFilter? = _subtype.value
    ) = FileQuerySpec(
        categories = listOfNotNull(type.category),
        extensions = subtype?.extensions.orEmpty(),
        favoritesOnly = type == CollectionType.FAVORITES,
        availableOfflineOnly = type == CollectionType.AVAILABLE_OFFLINE,
        hiddenOnly = type == CollectionType.HIDDEN,
        archivedOnly = type == CollectionType.ARCHIVED,
        showHidden = type == CollectionType.HIDDEN,
        showArchived = type == CollectionType.ARCHIVED,
        sortField = sort.first,
        sortDirection = sort.second
    )

    // The preview sequence mirrors specFor exactly, subtype included:
    // opening a GIF/WebP from its subtype section must page inside that
    // section, never out into every picture (field-test problem 6).
    val previewSequence: StateFlow<PreviewSequence> = combine(_sort, _subtype) { sort, subtype ->
        PreviewSequence(
            categories = listOfNotNull(type.category),
            extensions = subtype?.extensions.orEmpty(),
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
    val files: Flow<PagingData<DriveFile>> = combine(_sort, _subtype, _sortSeeded) {
            sort, subtype, seeded -> Triple(sort, subtype, seeded)
    }
        .filter { it.third }
        .distinctUntilChanged()
        .flatMapLatest { (sort, subtype, _) ->
            fileRepository.pagedFiles(specFor(sort, subtype))
        }
        .cachedIn(viewModelScope)

    /**
     * True total in this collection (same scope as [files]), for the
     * status footer. The loaded paging count is not a total: Home
     * said 483 videos while this screen said 180 loaded (2.1.7).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    // The count does not depend on sort order: keying it on _sort
    // re-ran the COUNT scan on every sort change for the same number.
    val totalCount: StateFlow<Int> = _subtype
        .flatMapLatest { subtype ->
            fileRepository.observeCount(
                specFor(FileSortField.DATE_ADDED to SortDirection.DESCENDING, subtype)
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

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
        // Cancel must also drop the band base, or a later range
        // extension resurrects the cancelled selection (item 4).
        rangeBase = null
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
                    _messages.tryEmit(
                        UiText.Resource(
                            Res.string.files_favorite_removed, ids.size + folderIds.size
                        )
                    )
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
            var queued = 0
            ids.forEach {
                if (transferRepository.enqueueDownload(it)
                    is com.drdisagree.teledrive.core.common.AppResult.Success
                ) queued++
            }
            if (queued > 0) {
                _messages.tryEmit(
                    UiText.Resource(Res.string.files_queued_for_download, queued)
                )
            }
        }
    }


    /** Compress to zip, same shared path as Files (wholeness). */
    fun compressSelectedToZip() {
        val ids = _selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val target = com.drdisagree.teledrive.presentation.common
                .compressFilesToZip(
                    ids = ids,
                    fileRepository = fileRepository,
                    transferRepository = transferRepository,
                    cacheDir = storagePaths.cacheDir,
                    emit = { _messages.tryEmit(it) }
                )
            if (target != null) {
                dropImporter.import(listOf(target.absolutePath))
                    ?.let { _messages.tryEmit(it) }
            }
        }
    }

    /**
     * Share ALWAYS copies the link (his rule, slice 3): every file
     * that has one, local copy or not; left-outs are only files
     * with no link yet. Copying local files is [copyFilesSelected].
     */
    fun shareSelected() {
        val fileIds = _selection.value.toList()
        val folderIds = _folderSelection.value.toList()
        if (fileIds.isEmpty() && folderIds.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val ids = expandedSelectionIds(fileIds, folderIds)
            if (ids.isEmpty()) {
                _messages.tryEmit(
                    UiText.Resource(Res.string.files_share_empty_folder)
                )
                return@launch
            }
            val plan = planShare(fileRepository.getFiles(ids))
            if (plan.isEmpty) {
                _messages.tryEmit(UiText.Resource(Res.string.files_share_needs_local))
            } else {
                // Toast from the hand-off result, never
                // optimistically before the clipboard write.
                _shareRequests.tryEmit(
                    ShareRequest(
                        paths = emptyList(),
                        mimeType = "text/plain",
                        text = plan.text,
                        onResult = { result ->
                            if (result is FileShareResult.Copied) {
                                _messages.tryEmit(
                                    UiText.Resource(
                                        Res.string.files_share_links_copied,
                                        plan.links.size
                                    )
                                )
                                if (plan.leftOutNames.isNotEmpty()) {
                                    _messages.tryEmit(
                                        UiText.Resource(
                                            Res.string.files_share_partial,
                                            plan.leftOutNames.size
                                        )
                                    )
                                }
                            } else {
                                _messages.tryEmit(
                                    UiText.Plain(
                                        "Couldn't copy links — clipboard unavailable"
                                    )
                                )
                            }
                        }
                    )
                )
            }
        }
    }

    /** The separate "Copy files" action: local copies as a file list. */
    fun copyFilesSelected() {
        val fileIds = _selection.value.toList()
        val folderIds = _folderSelection.value.toList()
        if (fileIds.isEmpty() && folderIds.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val ids = expandedSelectionIds(fileIds, folderIds)
            if (ids.isEmpty()) {
                _messages.tryEmit(
                    UiText.Resource(Res.string.files_share_empty_folder)
                )
                return@launch
            }
            val plan = planCopyFiles(fileRepository.getFiles(ids))
            if (plan.isEmpty) {
                _messages.tryEmit(
                    UiText.Resource(Res.string.files_copy_files_none)
                )
            } else {
                _shareRequests.tryEmit(
                    ShareRequest(
                        plan.localPaths, plan.mimeType,
                        onResult = { result ->
                            when (result) {
                                is FileShareResult.Copied -> {
                                    _messages.tryEmit(
                                        UiText.Resource(
                                            Res.string.files_share_copied_count,
                                            result.count
                                        )
                                    )
                                    if (plan.leftOutNames.isNotEmpty()) {
                                        _messages.tryEmit(
                                            UiText.Resource(
                                                Res.string.files_copy_files_partial,
                                                plan.leftOutNames.size
                                            )
                                        )
                                    }
                                }
                                FileShareResult.Empty -> _messages.tryEmit(
                                    UiText.Resource(
                                        Res.string.files_copy_files_none
                                    )
                                )
                                FileShareResult.Failed -> _messages.tryEmit(
                                    UiText.Plain(
                                        "Couldn't copy files — clipboard unavailable"
                                    )
                                )
                            }
                        }
                    )
                )
            }
        }
    }

    // Folders expand to every file in their tree; mixed selections
    // dedupe (2.1.2 folder sharing).
    private suspend fun expandedSelectionIds(
        fileIds: List<String>,
        folderIds: List<String>
    ): List<String> = (fileIds +
        folderIds.flatMap { fileRepository.fileIdsInTree(it) }).distinct()

    /** Favorite toggle with feedback, same as Files (A18). */
    fun favoriteSelected(favorite: Boolean) {
        val ids = _selection.value.toList()
        val folderIds = _folderSelection.value.toList()
        val total = ids.size + folderIds.size
        if (total == 0) return
        clearSelection()
        viewModelScope.launch {
            if (ids.isNotEmpty()) fileRepository.setFilesFavorite(ids, favorite)
            folderIds.forEach { fileRepository.setFolderFavorite(it, favorite) }
            _messages.tryEmit(
                UiText.Resource(
                    if (favorite) Res.string.files_favorite_added
                    else Res.string.files_favorite_removed,
                    total
                )
            )
        }
    }

    /** Shelf toggle, same two-way door as Files. */
    fun shelfSelected() {
        val ids = _selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val onShelf = shelfRepository.fileIds().toSet()
            if (ids.all { it in onShelf }) {
                shelfRepository.remove(ids)
                _messages.tryEmit(UiText.Resource(Res.string.shelf_removed))
            } else {
                shelfRepository.add(ids)
                _messages.tryEmit(UiText.Resource(Res.string.files_shelf_added, ids.size))
            }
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

    /** Item 1: Copy links for the whole selection, deduped, left-outs counted. */
    suspend fun linksForSelection(): LinkPlan {
        val ids = (_selection.value.toList() +
            _folderSelection.value.flatMap { fileRepository.fileIdsInTree(it) }).distinct()
        if (ids.isEmpty()) return LinkPlan(emptyList(), emptyList())
        return planLinks(fileRepository.getFiles(ids))
    }

    fun notifyLinksCopied(plan: LinkPlan) {
        _messages.tryEmit(
            UiText.Plain(
                when {
                    plan.isEmpty -> "No link yet for the selected files"
                    plan.leftOutNames.isEmpty() ->
                        if (plan.links.size == 1) "Link copied"
                        else "${plan.links.size} links copied"
                    else -> "${plan.links.size} links copied, " +
                        "${plan.leftOutNames.size} left out (no link yet)"
                }
            )
        )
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

    /** Drag drop onto a pane/tab/folder: move or copy these items there. */
    fun dropItems(
        fileIds: List<String>,
        folderIds: List<String>,
        targetFolderId: String?,
        copy: Boolean
    ) {
        if (fileIds.isEmpty() && folderIds.isEmpty()) return
        if (targetFolderId != null && targetFolderId in folderIds) return
        clearSelection()
        viewModelScope.launch {
            if (copy) {
                if (fileIds.isNotEmpty()) fileRepository.copyFiles(fileIds, targetFolderId)
                folderIds.forEach { copyFolderTree(it, targetFolderId) }
            } else {
                if (fileIds.isNotEmpty()) fileRepository.moveFiles(fileIds, targetFolderId)
                folderIds.forEach { fileRepository.moveFolder(it, targetFolderId) }
            }
        }
    }

    fun trashItems(fileIds: List<String>, folderIds: List<String>) {
        clearSelection()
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
                if (fileIds.isNotEmpty()) trashRepository.moveFilesToTrash(fileIds)
                folderIds.forEach { trashRepository.moveFolderToTrash(it) }
                true
            } ?: false
            if (trashed) trashHistory.recordTrashed(fileIds, folderIds)
        }
    }

    private suspend fun copyFolderTree(sourceId: String, targetParentId: String?) {
        val source = fileRepository.getFolder(sourceId) ?: return
        if (targetParentId == sourceId) return
        val created = when (
            val result = fileRepository.createFolder(targetParentId, source.name)
        ) {
            is com.drdisagree.teledrive.core.common.AppResult.Success -> result.value
            is com.drdisagree.teledrive.core.common.AppResult.Failure -> return
        }
        val childFileIds = fileRepository.fileIds(
            FileQuerySpec(folderId = sourceId, filterByFolder = true, showHidden = true, showArchived = true)
        )
        if (childFileIds.isNotEmpty()) fileRepository.copyFiles(childFileIds, created.id)
        val children = fileRepository.observeFolders(
            parentId = sourceId, showHidden = true, showArchived = true
        ).first()
        children.forEach { copyFolderTree(it.id, created.id) }
    }

    fun trashSelected() {
        val ids = _selection.value.toList()
        val folderIds = _folderSelection.value.toList()
        clearSelection()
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
                if (ids.isNotEmpty()) trashRepository.moveFilesToTrash(ids)
                folderIds.forEach { trashRepository.moveFolderToTrash(it) }
                true
            } ?: false
            if (trashed) trashHistory.recordTrashed(ids, folderIds)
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
