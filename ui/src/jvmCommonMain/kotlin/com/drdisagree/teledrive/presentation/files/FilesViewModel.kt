package com.drdisagree.teledrive.presentation.files

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.common.runGuarded
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.core.files.DeleteConsentRequest
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.ImportSource
import com.drdisagree.teledrive.core.files.minimalFolderRoots
import com.drdisagree.teledrive.core.files.planImportSources
import com.drdisagree.teledrive.core.files.FileKind
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.telegram.TelegramMessageLink
import com.drdisagree.teledrive.core.files.PendingShare
import com.drdisagree.teledrive.core.files.ZipCompressor
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileHashInfo
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FolderSpaceBreakdown
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.core.files.FileNameUtils
import com.drdisagree.teledrive.domain.model.ConflictChoice
import com.drdisagree.teledrive.domain.model.DuplicateChoice
import com.drdisagree.teledrive.domain.model.ConflictingItem
import com.drdisagree.teledrive.domain.model.FolderViewMemory
import com.drdisagree.teledrive.domain.model.FolderViewState
import com.drdisagree.teledrive.domain.model.KeyChord
import com.drdisagree.teledrive.domain.model.NameConflicts
import com.drdisagree.teledrive.domain.model.CustomCommands
import com.drdisagree.teledrive.domain.model.ShortcutCatalog
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.ShelfRepository
import com.drdisagree.teledrive.domain.repository.SyncRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.presentation.common.ListPosition
import com.drdisagree.teledrive.presentation.common.folderPathOrNull
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.platform.FileShareResult
import com.drdisagree.teledrive.presentation.common.load
import com.drdisagree.teledrive.presentation.common.toUiText
import com.drdisagree.teledrive.presentation.components.BandSelectMode
import com.drdisagree.teledrive.presentation.components.SelectionCapabilities
import com.drdisagree.teledrive.presentation.components.combineBandSelection
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.files_action_redone
import com.drdisagree.teledrive.resources.files_action_undone
import com.drdisagree.teledrive.resources.files_copied_all
import com.drdisagree.teledrive.resources.files_copied_partial
import com.drdisagree.teledrive.resources.files_compress_left_out
import com.drdisagree.teledrive.resources.files_compress_none_local
import com.drdisagree.teledrive.resources.files_copied_to_clipboard
import com.drdisagree.teledrive.resources.files_copy_into_itself
import com.drdisagree.teledrive.resources.files_link_copied
import com.drdisagree.teledrive.resources.files_link_unavailable
import com.drdisagree.teledrive.resources.files_cut_count
import com.drdisagree.teledrive.resources.files_import_failed
import com.drdisagree.teledrive.resources.files_import_preparing
import com.drdisagree.teledrive.resources.files_duplicate_cancelled
import com.drdisagree.teledrive.resources.files_paste_nothing
import com.drdisagree.teledrive.resources.files_shelf_added
import com.drdisagree.teledrive.resources.shelf_cleared
import com.drdisagree.teledrive.resources.shelf_removed
import com.drdisagree.teledrive.resources.files_copy_files_none
import com.drdisagree.teledrive.resources.files_copy_files_partial
import com.drdisagree.teledrive.resources.files_share_partial
import com.drdisagree.teledrive.resources.files_share_links_copied
import com.drdisagree.teledrive.resources.files_share_copied_count
import com.drdisagree.teledrive.resources.files_compress_failed
import com.drdisagree.teledrive.resources.files_compress_done
import com.drdisagree.teledrive.resources.files_compress_working
import com.drdisagree.teledrive.resources.files_compress_fetch_progress
import com.drdisagree.teledrive.resources.files_compress_fetching
import com.drdisagree.teledrive.resources.files_archived_done
import com.drdisagree.teledrive.resources.files_hidden_done
import com.drdisagree.teledrive.resources.files_favorite_removed
import com.drdisagree.teledrive.resources.files_favorite_added
import com.drdisagree.teledrive.resources.files_import_restored
import com.drdisagree.teledrive.resources.files_import_uploading
import com.drdisagree.teledrive.resources.files_import_uploading_failed
import com.drdisagree.teledrive.resources.files_import_summary_with_failures
import com.drdisagree.teledrive.resources.files_import_summary_with_more_failures
import com.drdisagree.teledrive.resources.files_import_uploading_restored
import com.drdisagree.teledrive.resources.files_moving_to_trash
import com.drdisagree.teledrive.resources.files_queued_for_download
import com.drdisagree.teledrive.resources.files_queued_for_upload
import com.drdisagree.teledrive.resources.files_queued_partial
import com.drdisagree.teledrive.resources.files_kept_offline_copies
import com.drdisagree.teledrive.resources.files_removed_local_copies
import com.drdisagree.teledrive.resources.files_root_name
import com.drdisagree.teledrive.resources.files_share_empty_folder
import com.drdisagree.teledrive.resources.files_share_needs_local
import com.drdisagree.teledrive.resources.files_share_link_copied
import com.drdisagree.teledrive.resources.files_sync_result
import com.drdisagree.teledrive.resources.message_moved_count
import com.drdisagree.teledrive.resources.message_moved_to_trash_count
import com.drdisagree.teledrive.resources.message_nothing_to_download
import com.drdisagree.teledrive.resources.note_not_editable
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
internal data class FilesSelectionSnapshot(
    val fileIds: Set<String> = emptySet(),
    val folderIds: Set<String> = emptySet(),
    val selectionModeEnabled: Boolean = false,
    val allSelected: Boolean = false
) {
    val count: Int get() = fileIds.size + folderIds.size
}

/** A copy/move waiting on the user's per-item name-conflict decisions (§3.3). */
internal data class PendingNameConflicts(
    val conflicts: List<ConflictingItem>
)
internal fun keepFilesSelectionMode(
    rangeSelectionActive: Boolean,
    selectedFileCount: Int,
    selectedFolderCount: Int
): Boolean = rangeSelectionActive || selectedFileCount > 0 || selectedFolderCount > 0

class FilesViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val fileRepository: FileRepository,
    private val trashRepository: TrashRepository,
    private val transferRepository: TransferRepository,
    private val settingsRepository: SettingsRepository,
    private val syncRepository: SyncRepository,
    private val fileImporter: FileImporter,
    private val pendingShare: PendingShare,
    private val makeAvailableOffline: MakeAvailableOfflineUseCase,
    private val clipboard: FileClipboard,
    private val shelfRepository: ShelfRepository,
    private val storagePaths: AppStoragePaths
) : ViewModel() {

    private val folderId: String? = savedStateHandle.toRoute<Route.Files>().folderId

    val listPosition = ListPosition(savedStateHandle)

    init {
        // Seed the scroll position from the per-folder memory when saved
        // state has none (a fresh relaunch), and persist later movements.
        listPosition.onChange = { index, offset -> onScrollChanged(index, offset) }
        if (listPosition.index == 0 && listPosition.offset == 0) {
            listPosition.restoreReady = false
        }
        viewModelScope.launch {
            try {
                val prefs = settingsRepository.preferences.first()
                val remembered = FolderViewMemory.entry(prefs.folderViewMemory, folderId)
                if (remembered != null && listPosition.index == 0 &&
                    listPosition.offset == 0 &&
                    (remembered.scrollIndex != 0 || remembered.scrollOffset != 0)
                ) {
                    listPosition.remember(remembered.scrollIndex, remembered.scrollOffset)
                }
            } finally {
                listPosition.restoreReady = true
            }
        }
    }

    // Selection rides saved state so leaving Files and returning
    // (or the entry being recreated) keeps it until the user
    // deselects — it must never vanish unexplained (#4).
    private val selection = MutableStateFlow<Set<String>>(
        savedStateHandle.get<ArrayList<String>>(KEY_SELECTION)?.toSet() ?: emptySet()
    )
    private val folderSelection = MutableStateFlow<Set<String>>(
        savedStateHandle.get<ArrayList<String>>(KEY_FOLDER_SELECTION)?.toSet()
            ?: emptySet()
    )

    // Phase 1 item 5 (from the modified line): selection mode is a state of
    // its own, not just "selection is non-empty" — a right-click, the
    // toolbar's Select action or a range gesture turns it on even before
    // anything is selected, and it stays on for the whole range gesture.
    private val _selectionModeEnabled = MutableStateFlow(
        selection.value.isNotEmpty() || folderSelection.value.isNotEmpty()
    )
    val selectionModeEnabled: StateFlow<Boolean> = _selectionModeEnabled.asStateFlow()

    private var rangeSelectionActive = false

    private val _selectionSnapshot = MutableStateFlow(
        FilesSelectionSnapshot(
            fileIds = selection.value,
            folderIds = folderSelection.value,
            selectionModeEnabled = _selectionModeEnabled.value
        )
    )
    internal val selectionSnapshot: StateFlow<FilesSelectionSnapshot> = _selectionSnapshot.asStateFlow()

    private fun publishSelectionSnapshot() {
        savedStateHandle[KEY_SELECTION] = ArrayList(selection.value)
        savedStateHandle[KEY_FOLDER_SELECTION] = ArrayList(folderSelection.value)
        _selectionSnapshot.value = FilesSelectionSnapshot(
            fileIds = selection.value,
            folderIds = folderSelection.value,
            selectionModeEnabled = _selectionModeEnabled.value,
            allSelected = _allSelected.value
        )
    }

    private fun refreshSelectionMode() {
        _selectionModeEnabled.value = keepFilesSelectionMode(
            rangeSelectionActive,
            selection.value.size,
            folderSelection.value.size
        )
        publishSelectionSnapshot()
    }

    private val _working = MutableStateFlow<UiText?>(null)
    val working: StateFlow<UiText?> = _working.asStateFlow()

    private var rangeBase: Pair<Set<String>, Set<String>>? = null
    private val _allSelected = MutableStateFlow(false)
    val allSelected: StateFlow<Boolean> = _allSelected.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _folderInfoTarget = MutableStateFlow<DriveFolder?>(null)
    val folderInfoTarget: StateFlow<DriveFolder?> = _folderInfoTarget.asStateFlow()

    private val _editRequests = MutableSharedFlow<EditNoteRequest>(extraBufferCapacity = 2)
    val editRequests = _editRequests.asSharedFlow()

    private val _shareRequests = MutableSharedFlow<ShareRequest>(extraBufferCapacity = 2)
    val shareRequests = _shareRequests.asSharedFlow()

    private val _infoTarget = MutableStateFlow<DriveFile?>(null)
    val infoTarget: StateFlow<DriveFile?> = _infoTarget.asStateFlow()

    private val _copying = MutableStateFlow(false)
    val copying: StateFlow<Boolean> = _copying.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    fun refresh() {
        if (_refreshing.value) return
        _refreshing.update { true }
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            when (val result = syncRepository.fullResync()) {
                is AppResult.Success -> {
                    val stats = result.value
                    if (stats.inserted > 0 || stats.updated > 0) {
                        _messages.tryEmit(
                            UiText.Resource(
                                Res.string.files_sync_result,
                                stats.inserted,
                                stats.updated
                            )
                        )
                    }
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
            val elapsed = System.currentTimeMillis() - startedAt
            if (elapsed < MIN_REFRESH_VISIBLE_MS) delay((MIN_REFRESH_VISIBLE_MS - elapsed).milliseconds)
            _refreshing.update { false }
        }
    }

    private val currentFolder: Flow<DriveFolder?> = folderFlow()

    /** This folder's remembered view state, falling back to the global default. */
    private fun effectiveView(prefs: UserPreferences): FolderViewState =
        FolderViewMemory.resolve(prefs.folderViewMemory, folderId, prefs)

    private fun specFor(prefs: UserPreferences, folder: DriveFolder?, withKind: Boolean): FileQuerySpec {
        val view = effectiveView(prefs)
        val kind = if (withKind) FileKind.fromName(view.kindFilter) else null
        return FileQuerySpec(
            folderId = folderId,
            filterByFolder = true,
            // Kind chips gather the subtree by default; All keeps the
            // plain folder listing exactly as before.
            includeSubfolders = kind != null && view.kindIncludeSubfolders,
            categories = kind?.categories.orEmpty(),
            extensions = kind?.extensions.orEmpty(),
            excludeExtensions = kind?.excludeExtensions.orEmpty(),
            showHidden = folder?.isHidden == true,
            showArchived = folder?.isArchived == true,
            sortField = view.sortField,
            sortDirection = view.sortDirection
        )
    }

    private val querySpec: Flow<FileQuerySpec> =
        combine(settingsRepository.preferences, currentFolder) { prefs, folder ->
            specFor(prefs, folder, withKind = true)
        }.distinctUntilChanged()

    /** Chip counts + folder paths follow the chips' scope (subtree toggle included). */
    private val kindCounts: Flow<Pair<List<Pair<FileKind, Int>>, Map<String, String>>> =
        combine(settingsRepository.preferences, currentFolder) { prefs, folder ->
            val view = effectiveView(prefs)
            specFor(prefs, folder, withKind = false).copy(
                includeSubfolders = view.kindIncludeSubfolders
            )
        }.distinctUntilChanged()
            .flatMapLatest { spec ->
                fileRepository.observeFiles(spec).mapLatest { files ->
                    val counts = com.drdisagree.teledrive.core.files.fileKindCounts(files)
                    val paths = mutableMapOf<String, String>()
                    files.mapNotNull { it.folderId }.distinct()
                        .filter { it != folderId }
                        .forEach { paths[it] = cataloguePath(it, "").trimEnd('/') }
                    counts to paths
                }
            }

    val pagedFiles: Flow<PagingData<DriveFile>> = querySpec
        .flatMapLatest { fileRepository.pagedFiles(it) }
        .cachedIn(viewModelScope)

    /**
     * True total in the displayed scope, for the status footer.
     * Footer and kind chips disagreed during upload because the
     * footer counted only loaded paging rows (2.1.7 counts defect).
     */
    val totalCount: StateFlow<Int> = querySpec
        .flatMapLatest { fileRepository.observeCount(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /**
     * Follows the selected rows, so an action taken from the menu updates the menu that is still
     * open.
     */
    private val selectionCapabilities: Flow<Pair<Set<String>, SelectionCapabilities>> =
        combine(selection, folderSelection) { ids, folderIds -> ids to folderIds }
            .flatMapLatest { (ids, folderIds) ->
                val capabilities = if (ids.isEmpty()) {
                    flowOf(SelectionCapabilities.of(emptyList()))
                } else {
                    flow {
                        fileRepository.reconcileLocalCopies(ids.toList())
                        emitAll(
                            fileRepository.observeFilesByIds(ids.toList())
                                .map { files -> SelectionCapabilities.of(files) }
                        )
                    }
                }
                // Header/status size is the true selection total:
                // folder contents included, each file once (D23).
                combine(
                    capabilities,
                    fileRepository.observeSelectionTotals(
                        ids.toList(), folderIds.toList()
                    )
                ) { caps, totals ->
                    ids to caps.copy(
                        selectedBytes = totals.totalBytes,
                        selectedFileCount = totals.fileCount
                    )
                }
            }

    val uiState: StateFlow<FilesUiState> = combine(kindCounts, combine(
        settingsRepository.preferences,
        selectionCapabilities,
        folderSelection,
        currentFolder,
        combine(settingsRepository.preferences, currentFolder) { prefs, folder ->
            prefs to folder
        }.flatMapLatest { (prefs, folder) ->
            val view = effectiveView(prefs)
            fileRepository.observeFolders(
                parentId = folderId,
                showHidden = folder?.isHidden == true,
                showArchived = folder?.isArchived == true,
                sortField = view.sortField,
                sortDirection = view.sortDirection
            )
        }
    ) { prefs: UserPreferences, selectionState, selectedFolders, folder, folders ->
        val (selected, capabilities) = selectionState
        val view = effectiveView(prefs)
        FilesUiState(
            folderId = folderId,
            folderName = folder?.name?.let(UiText::Plain)
                ?: UiText.Resource(Res.string.files_root_name),
            breadcrumbs = breadcrumbsFor(folder),
            folders = folders,
            selection = selected,
            folderSelection = selectedFolders,
            viewMode = view.viewMode,
            gridSize = view.gridSize,
            layoutZoom = view.layoutZoom,
            sortField = view.sortField,
            sortDirection = view.sortDirection,
            showHidden = prefs.showHiddenFiles,
            loaded = true,
            capabilities = capabilities,
            contextMenuConfig = prefs.contextMenuConfig,
            kindFilter = FileKind.fromName(view.kindFilter),
            kindIncludeSubfolders = view.kindIncludeSubfolders
        )
    }) { (counts, paths), state -> state.copy(kindCounts = counts, folderPaths = paths) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FilesUiState())

    private fun folderFlow(): Flow<DriveFolder?> =
        folderId?.let { fileRepository.observeFolder(it) }
            ?: MutableStateFlow<DriveFolder?>(null)

    private suspend fun breadcrumbsFor(folder: DriveFolder?): List<FolderCrumb> {
        val trail = ArrayDeque<FolderCrumb>()
        var current = folder
        var guard = 0
        while (current != null && guard++ < MAX_BREADCRUMB_DEPTH) {
            trail.addFirst(FolderCrumb(current.id, UiText.Plain(current.name)))
            current = current.parentId?.let { fileRepository.getFolder(it) }
        }
        trail.addFirst(FolderCrumb(null, UiText.Resource(Res.string.files_root_name)))
        return trail.toList()
    }

    fun toggleSelection(fileId: String) {
        _allSelected.update { false }
        selection.update { current ->
            if (fileId in current) current - fileId else current + fileId
        }
        refreshSelectionMode()
    }

    fun toggleFolderSelection(folderId: String) {
        _allSelected.update { false }
        folderSelection.update { current ->
            if (folderId in current) current - folderId else current + folderId
        }
        refreshSelectionMode()
    }

    fun clearSelection() {
        rangeBase = null
        rangeSelectionActive = false
        _selectionModeEnabled.update { false }
        _allSelected.update { false }
        selection.update { emptySet() }
        folderSelection.update { emptySet() }
        publishSelectionSnapshot()
    }

    fun selectAll() {
        viewModelScope.launch {
            val ids = fileRepository.fileIds(querySpec.first())
            folderSelection.update { uiState.value.folders.map { folder -> folder.id }.toSet() }
            selection.update { ids.toSet() }
            _allSelected.update { true }
            refreshSelectionMode()
        }
    }

    fun toggleSelectAll() {
        if (_allSelected.value) {
            clearSelection()
        } else {
            // Flip the flag before the async select lands, so a rapid
            // second Ctrl+A reads "all selected" and deselects instead
            // of queueing a second select-all.
            _allSelected.update { true }
            selectAll()
        }
    }

    fun invertSelection() {
        viewModelScope.launch {
            val allFileIds = fileRepository.fileIds(querySpec.first()).toSet()
            val allFolderIds = uiState.value.folders.map { it.id }.toSet()
            val nextFileIds = allFileIds - selection.value
            val nextFolderIds = allFolderIds - folderSelection.value

            selection.value = nextFileIds
            folderSelection.value = nextFolderIds
            _allSelected.value =
                (allFileIds.isNotEmpty() || allFolderIds.isNotEmpty()) &&
                        nextFileIds.size == allFileIds.size &&
                        nextFolderIds.size == allFolderIds.size
            refreshSelectionMode()
        }
    }

    /** Phase 1 item 5: turn selection mode on without selecting anything yet. */
    fun startSelectionMode() {
        _selectionModeEnabled.update { true }
        publishSelectionSnapshot()
    }

    /**
     * Phase 1 item 5 (from the modified line): a right-click selects the
     * clicked item for the context menu — if it is not already part of the
     * selection, it becomes the whole selection; an existing multi-selection
     * that contains it is left untouched.
     */
    fun selectFileForContext(fileId: String) {
        _selectionModeEnabled.update { true }
        _allSelected.update { false }
        if (fileId !in selection.value) {
            selection.update { setOf(fileId) }
            folderSelection.update { emptySet() }
        }
        publishSelectionSnapshot()
    }

    fun selectFolderForContext(folderId: String) {
        _selectionModeEnabled.update { true }
        _allSelected.update { false }
        if (folderId !in folderSelection.value) {
            selection.update { emptySet() }
            folderSelection.update { setOf(folderId) }
        }
        publishSelectionSnapshot()
    }

    fun selectFileForMultiTouch(fileId: String) {
        _allSelected.value = false
        selection.update { it + fileId }
        _selectionModeEnabled.value = true
        publishSelectionSnapshot()
    }

    fun selectFolderForMultiTouch(folderId: String) {
        _allSelected.value = false
        folderSelection.update { it + folderId }
        _selectionModeEnabled.value = true
        publishSelectionSnapshot()
    }

    private var bandMode = BandSelectMode.ADD

    fun startRangeSelection() {
        startBandSelection(BandSelectMode.ADD)
        rangeSelectionActive = true
        _selectionModeEnabled.value = true
        publishSelectionSnapshot()
    }

    /**
     * Rubber-band press: snapshot only. Selection mode turns on at
     * the first band move, so a plain click that never drags cannot
     * flip the selection bar on under the click.
     */
    fun startBandSelection(mode: BandSelectMode) {
        rangeBase = selection.value to folderSelection.value
        bandMode = mode
    }

    fun extendRangeSelection(fileIds: List<String>, folderIds: List<String>) {
        val base = rangeBase ?: return
        _allSelected.update { false }
        rangeSelectionActive = true
        selection.update { combineBandSelection(base.first, fileIds.toSet(), bandMode) }
        folderSelection.update { combineBandSelection(base.second, folderIds.toSet(), bandMode) }
        refreshSelectionMode()
    }

    fun endRangeSelection() {
        rangeBase = null
        rangeSelectionActive = false
        refreshSelectionMode()
    }

    /** Change-view buttons (Grid/List/Details), remembered per folder. */
    fun setViewMode(mode: ViewMode) = updatePrefs { prefs ->
        val current = effectiveView(prefs)
        prefs.copy(
            folderViewMemory = FolderViewMemory.withEntry(
                prefs.folderViewMemory,
                folderId,
                current.copy(viewMode = mode)
            )
        )
    }

    fun zoomIn() = applyZoom(zoomIn = true)

    fun zoomOut() = applyZoom(zoomIn = false)

    private fun applyZoom(zoomIn: Boolean) = updatePrefs { prefs ->
        // Per-layout zoom isolation (his spec): Details/List/Grid
        // each keep their own zoom inside their own section, like
        // the archive list; zooming one never changes another and
        // never switches layout. Persisted per folder + layout.
        val current = effectiveView(prefs)
        prefs.copy(
            folderViewMemory = FolderViewMemory.withEntry(
                prefs.folderViewMemory,
                folderId,
                current.withLayoutZoom(zoomIn)
            )
        )
    }

    fun setSort(field: FileSortField, direction: SortDirection) =
        updatePrefs { prefs ->
            val current = effectiveView(prefs)
            prefs.copy(
                folderViewMemory = FolderViewMemory.withEntry(
                    prefs.folderViewMemory,
                    folderId,
                    current.copy(sortField = field, sortDirection = direction)
                )
            )
        }

    /** Item 17: kind chip for this place, remembered per folder. */
    fun setKindFilter(kind: FileKind?) = updatePrefs { prefs ->
        val current = effectiveView(prefs)
        prefs.copy(
            folderViewMemory = FolderViewMemory.withEntry(
                prefs.folderViewMemory, folderId,
                current.copy(kindFilter = kind?.name.orEmpty())
            )
        )
    }

    fun setKindIncludeSubfolders(include: Boolean) = updatePrefs { prefs ->
        val current = effectiveView(prefs)
        prefs.copy(
            folderViewMemory = FolderViewMemory.withEntry(
                prefs.folderViewMemory, folderId,
                current.copy(kindIncludeSubfolders = include)
            )
        )
    }

    // Scroll memory (Part 2 session restore): the list position is seeded
    // from this folder's remembered state, and later movements are written
    // back debounced, so a folder reopens where it was left — including
    // after a full relaunch, which saved state alone does not survive.
    private var scrollPersistJob: Job? = null

    private fun onScrollChanged(index: Int, offset: Int) {
        scrollPersistJob?.cancel()
        scrollPersistJob = viewModelScope.launch {
            delay(SCROLL_PERSIST_DEBOUNCE_MS)
            updatePrefs { prefs ->
                prefs.copy(
                    folderViewMemory = FolderViewMemory.withScroll(
                        prefs.folderViewMemory, folderId, index, offset, prefs
                    )
                )
            }
        }
    }

    suspend fun createFolderIn(parentId: String?, name: String): Boolean =
        when (val result = fileRepository.createFolder(parentId, name)) {
            is AppResult.Success -> true
            is AppResult.Failure -> {
                _messages.tryEmit(result.error.toUiText())
                false
            }
        }

    fun createFolder(name: String) {
        viewModelScope.launch {
            when (val result = fileRepository.createFolder(folderId, name)) {
                is AppResult.Success -> Unit
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    private val _renameTarget = MutableStateFlow<RenameTarget?>(null)
    val renameTarget: StateFlow<RenameTarget?> = _renameTarget.asStateFlow()

    fun requestRenameSelected() =
        requestRename(selection.value.singleOrNull(), folderSelection.value.singleOrNull())

    fun requestRename(fileId: String?, folderId: String?) {
        viewModelScope.launch {
            _renameTarget.value = when {
                fileId != null && folderId == null ->
                    fileRepository.getFile(fileId)?.let {
                        RenameTarget(it.id, it.name, isFolder = false)
                    }

                folderId != null && fileId == null ->
                    fileRepository.getFolder(folderId)?.let {
                        RenameTarget(it.id, it.name, isFolder = true)
                    }

                else -> null
            }
        }
    }

    fun dismissRename() {
        _renameTarget.value = null
    }

    fun confirmRename(newName: String) {
        val target = _renameTarget.value ?: return
        _renameTarget.value = null
        clearSelection()
        if (target.isFolder) renameFolder(target.id, newName) else renameFile(target.id, newName)
    }

    fun renameFile(fileId: String, newName: String) {
        viewModelScope.launch {
            fileRepository.renameFile(fileId, newName).let {
                if (it is AppResult.Failure) _messages.tryEmit(it.error.toUiText())
            }
        }
    }

    fun renameFolder(id: String, newName: String) {
        viewModelScope.launch {
            fileRepository.renameFolder(id, newName).let {
                if (it is AppResult.Failure) _messages.tryEmit(it.error.toUiText())
            }
        }
    }

    // Batch rename (spec §3.4): one field per selected item, applied
    // through the same rename calls as a single rename, so a failure
    // names its file the same way.
    private val _batchRenameTargets = MutableStateFlow<List<RenameTarget>>(emptyList())
    val batchRenameTargets: StateFlow<List<RenameTarget>> = _batchRenameTargets.asStateFlow()

    fun requestBatchRename() {
        val fileIds = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        if (fileIds.size + folderIds.size < 2) return
        viewModelScope.launch {
            val files = fileRepository.getFiles(fileIds)
                .map { RenameTarget(it.id, it.name, isFolder = false) }
            val folders = folderIds.mapNotNull { id ->
                fileRepository.getFolder(id)?.let { RenameTarget(it.id, it.name, isFolder = true) }
            }
            _batchRenameTargets.value = files + folders
        }
    }

    fun dismissBatchRename() {
        _batchRenameTargets.value = emptyList()
    }

    fun confirmBatchRename(names: Map<String, String>) {
        val targets = _batchRenameTargets.value
        _batchRenameTargets.value = emptyList()
        clearSelection()
        targets.forEach { target ->
            val newName = names[target.id]?.trim().orEmpty()
            if (newName.isNotEmpty() && newName != target.name) {
                if (target.isFolder) renameFolder(target.id, newName)
                else renameFile(target.id, newName)
            }
        }
    }

    /**
     * Compress to zip (field test A19): files without a local copy
     * are fetched first through the ordinary download queue — the
     * old behaviour refused outright ("Download them first") and
     * Download was buried in a submenu. Every stage says what it is
     * doing: fetching (with ready counts), compressing, done/failed.
     * The archive uploads through the ordinary import path.
     */
    fun compressSelectedToZip() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        importScope.launch {
            val target = com.drdisagree.teledrive.presentation.common
                .compressFilesToZip(
                    ids = ids,
                    fileRepository = fileRepository,
                    transferRepository = transferRepository,
                    cacheDir = storagePaths.cacheDir,
                    emit = { _messages.tryEmit(it) }
                )
            if (target != null) importAndUpload(listOf(target.absolutePath))
        }
    }

    /** The t.me message link for the single selected file, or null when it has none. */
    suspend fun linkForSelection(): String? {
        val fileId = selection.value.singleOrNull() ?: return null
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

    /**
     * Item 1: Copy links for any selection — folders expand to their
     * tree, deduped, left-outs counted. Null only when nothing has a link.
     */
    suspend fun linksForSelection(): LinkPlan {
        val ids = (selection.value.toList() +
            folderSelection.value.flatMap { fileRepository.fileIdsInTree(it) }).distinct()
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

    /** The path Copy-path puts on the clipboard: the local copy when there is one, else the catalogue path. */
    suspend fun pathForSelection(): String? {
        val fileId = selection.value.singleOrNull()
        val folderId = folderSelection.value.singleOrNull()
        return when {
            fileId != null && folderId == null -> {
                val file = fileRepository.getFile(fileId) ?: return null
                file.localPath ?: cataloguePath(file.folderId, file.name)
            }

            folderId != null && fileId == null -> {
                val folder = fileRepository.getFolder(folderId) ?: return null
                cataloguePath(folder.parentId, folder.name)
            }

            else -> null
        }
    }

    private suspend fun cataloguePath(folderId: String?, leafName: String): String {
        val parts = mutableListOf<String>()
        var current = folderId
        var guard = 0
        while (current != null && guard++ < MAX_BREADCRUMB_DEPTH) {
            val folder = fileRepository.getFolder(current) ?: break
            parts += folder.name
            current = folder.parentId
        }
        return (parts.asReversed() + leafName).joinToString("/")
    }

    /** Opens the selected files as one playlist (§3.4): the preview pages them in selection order. */
    fun openSelectionAsPlaylist(onOpen: (String, PreviewSequence) -> Unit) {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val files = fileRepository.getFiles(ids)
            if (files.isEmpty()) return@launch
            onOpen(
                files.first().id,
                PreviewSequence(fileIds = files.map { it.id })
            )
        }
    }

    // The Shelf (§3.4): files collected from different folders, then
    // moved or copied together.
    val shelfFiles: StateFlow<List<DriveFile>> = shelfRepository.observeShelf()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Two-way door: adding files already all on the shelf removes them. */
    fun addSelectedToShelf() {
        val ids = selection.value.toList()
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

    fun removeFromShelf(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            shelfRepository.remove(ids)
            _messages.tryEmit(UiText.Resource(Res.string.shelf_removed))
        }
    }

    fun clearShelf() {
        viewModelScope.launch {
            shelfRepository.clear()
            _messages.tryEmit(UiText.Resource(Res.string.shelf_cleared))
        }
    }

    fun moveShelfTo(targetFolderId: String?) {
        viewModelScope.launch {
            val ids = shelfRepository.fileIds()
            if (ids.isEmpty()) return@launch
            beginTransfer(ids, emptyList(), targetFolderId, moving = true) { choices ->
                val moved = executeMove(ids, emptyList(), targetFolderId, choices)
                if (moved.isNotEmpty()) shelfRepository.remove(moved)
            }
        }
    }

    fun copyShelfTo(targetFolderId: String?) {
        viewModelScope.launch {
            val ids = shelfRepository.fileIds()
            if (ids.isEmpty()) return@launch
            beginTransfer(ids, emptyList(), targetFolderId, moving = false) { choices ->
                executeCopy(ids, emptyList(), targetFolderId, choices)
            }
        }
    }

    /** Paste text from the clipboard as a new file (§3.4), uploaded through the import path. */
    fun pasteTextAsFile(text: String) {
        if (text.isBlank()) return
        importScope.launch {
            val dir = File(storagePaths.cacheDir, "paste").apply { mkdirs() }
            val file = dir.resolve("pasted-${System.currentTimeMillis()}.txt")
            file.writeText(text)
            importAndUpload(listOf(file.absolutePath))
        }
    }

    /** Paste an image file prepared by the platform clipboard reader (§3.4). */
    fun pasteImageFile(path: String) {
        importAndUpload(listOf(path))
    }

    /** Where the platform clipboard reader may stage a pasted image. */
    val pasteCacheDir: File get() = storagePaths.cacheDir

    fun notifyClipboardEmpty() {
        _messages.tryEmit(UiText.Resource(Res.string.files_paste_nothing))
    }

    fun trashSelected() {
        trashItems(selection.value.toList(), folderSelection.value.toList())
    }

    /** Trash these items (the drag-onto-Trash drop lands here). */
    fun trashItems(ids: List<String>, folderIds: List<String>) {
        val total = ids.size + folderIds.size
        if (total == 0) return
        clearSelection()
        _working.value = UiText.Resource(Res.string.files_moving_to_trash, total)
        viewModelScope.launch {
            // vc253 guarded trash: failure surfaces, working always
            // clears in finally, history only for a trash that happened.
            val trashed = try {
                runGuarded(
                    onFailure = { failure ->
                        _messages.tryEmit(
                            UiText.Plain(
                                "Could not move to Trash: " +
                                    (failure.message ?: "unknown error")
                            )
                        )
                    }
                ) {
                    withContext(NonCancellable) {
                        if (ids.isNotEmpty()) trashRepository.moveFilesToTrash(ids)
                        folderIds.forEach { trashRepository.moveFolderToTrash(it) }
                    }
                    true
                } ?: false
            } finally {
                _working.value = null
            }
            if (!trashed) return@launch
            recordHistory(
                HistoryEntry(
                    label = UiText.Resource(Res.string.message_moved_to_trash_count, total),
                    undo = {
                        if (ids.isNotEmpty()) trashRepository.restoreFiles(ids)
                        folderIds.forEach { trashRepository.restoreFolder(it) }
                    },
                    redo = {
                        if (ids.isNotEmpty()) trashRepository.moveFilesToTrash(ids)
                        folderIds.forEach { trashRepository.moveFolderToTrash(it) }
                    }
                )
            )
        }
    }

    fun uploadSelected() {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch {
            var failures = 0
            ids.forEach { id ->
                if (transferRepository.enqueueUpload(id) is AppResult.Failure) failures++
            }
            _messages.tryEmit(
                if (failures == 0) {
                    UiText.Resource(Res.string.files_queued_for_upload, ids.size)
                } else {
                    UiText.Resource(Res.string.files_queued_partial, ids.size - failures, failures)
                }
            )
        }
    }

    fun downloadSelected() {
        val fileIds = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        clearSelection()
        viewModelScope.launch {
            val ids = (
                    fileIds + folderIds.flatMap { fileRepository.fileIdsInTree(it) }
                    ).distinct()
            if (ids.isEmpty()) {
                _messages.tryEmit(UiText.Resource(Res.string.message_nothing_to_download))
                return@launch
            }
            var failures = 0
            ids.forEach { id ->
                if (transferRepository.enqueueDownload(id) is AppResult.Failure) failures++
            }
            _messages.tryEmit(
                if (failures == 0) {
                    UiText.Resource(Res.string.files_queued_for_download, ids.size)
                } else {
                    UiText.Resource(Res.string.files_queued_partial, ids.size - failures, failures)
                }
            )
        }
    }

    fun setSelectedAvailableOffline(available: Boolean) {
        val ids = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        clearSelection()
        viewModelScope.launch {
            val queued = makeAvailableOffline(ids, folderIds, available)
            if (queued > 0) {
                _messages.tryEmit(UiText.Resource(Res.string.files_queued_for_download, queued))
            }
        }
    }

    fun favoriteSelected(favorite: Boolean) {
        val ids = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        val total = ids.size + folderIds.size
        if (total == 0) return
        clearSelection()
        viewModelScope.launch {
            if (ids.isNotEmpty()) fileRepository.setFilesFavorite(ids, favorite)
            folderIds.forEach { fileRepository.setFolderFavorite(it, favorite) }
            // Every action says what it did (field test A18: adding
            // a favorite showed nothing at all).
            _messages.tryEmit(
                UiText.Resource(
                    if (favorite) Res.string.files_favorite_added
                    else Res.string.files_favorite_removed,
                    total
                )
            )
        }
    }

    fun hideSelected(hidden: Boolean) {
        val ids = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        val total = ids.size + folderIds.size
        if (total == 0) return
        clearSelection()
        viewModelScope.launch {
            if (ids.isNotEmpty()) fileRepository.setFilesHidden(ids, hidden)
            folderIds.forEach { fileRepository.setFolderHidden(it, hidden) }
            _messages.tryEmit(UiText.Resource(Res.string.files_hidden_done, total))
        }
    }

    fun archiveSelected(archived: Boolean) {
        val ids = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        val total = ids.size + folderIds.size
        if (total == 0) return
        clearSelection()
        viewModelScope.launch {
            if (ids.isNotEmpty()) fileRepository.setFilesArchived(ids, archived)
            folderIds.forEach { fileRepository.setFolderArchived(it, archived) }
            _messages.tryEmit(UiText.Resource(Res.string.files_archived_done, total))
        }
    }

    // -- Name conflicts and undo/redo (§3.3) --------------------------------
    //
    // Copy/move first check the target for name collisions. Collisions
    // are decided per item in a dialog (Keep both / Replace / Skip,
    // apply-to-all) instead of copy's old silent renaming or move's old
    // silent duplication. Completed moves, copies and trash actions are
    // recorded with their inverses; permanent deletes and local-copy
    // removal are never recorded — they cannot be undone truthfully.

    private val _nameConflicts = MutableStateFlow<PendingNameConflicts?>(null)
    internal val nameConflicts: StateFlow<PendingNameConflicts?> = _nameConflicts.asStateFlow()
    private var pendingTransfer: (suspend (Map<String, ConflictChoice>) -> Unit)? = null

    // Guardian F3: the parked batch's gate release, invoked only on
    // cancel — on resolve the pending lambda itself releases after
    // it runs. [pendingTransferIsImport] names an import cancel so
    // no batch is dropped without a message.
    private var pendingTransferRelease: (() -> Unit)? = null
    private var pendingTransferIsImport = false

    fun resolveNameConflicts(choices: Map<String, ConflictChoice>) {
        val pending = pendingTransfer ?: return
        pendingTransfer = null
        pendingTransferRelease = null
        pendingTransferIsImport = false
        _nameConflicts.value = null
        viewModelScope.launch { pending(choices) }
    }

    fun cancelNameConflicts() {
        val wasImport = pendingTransferIsImport
        pendingTransfer = null
        pendingTransferRelease?.invoke()
        pendingTransferRelease = null
        pendingTransferIsImport = false
        _nameConflicts.value = null
        if (wasImport) {
            _messages.tryEmit(
                UiText.Plain("Upload cancelled — nothing was uploaded")
            )
        }
    }

    private fun beginTransfer(
        fileIds: List<String>,
        folderIds: List<String>,
        targetFolderId: String?,
        moving: Boolean,
        execute: suspend (Map<String, ConflictChoice>) -> Unit
    ) {
        viewModelScope.launch {
            // Guardian F3: copy/move shares the name-conflict sheet
            // with imports, so it queues behind a parked import
            // batch instead of overwriting its pending sheet (and
            // the reverse). Queued is named, never silent.
            val permit = importGate.acquire {
                _messages.tryEmit(
                    UiText.Plain(
                        "Waiting for the current upload decision — " +
                            "this will run after it"
                    )
                )
            }
            var parked = false
            try {
                val files = if (fileIds.isEmpty()) {
                    emptyList()
                } else {
                    fileRepository.getFiles(fileIds)
                }.filter { !moving || it.folderId != targetFolderId }
                val folders = folderIds.mapNotNull { fileRepository.getFolder(it) }
                    .filter { !moving || it.parentId != targetFolderId }
                val conflicts = NameConflicts.find(
                    files.map { Triple(it.id, it.name, false) },
                    fileRepository.fileNamesIn(targetFolderId)
                ) + NameConflicts.find(
                    folders.map { Triple(it.id, it.name, true) },
                    fileRepository.folderNamesIn(targetFolderId)
                )
                if (conflicts.isEmpty()) {
                    execute(emptyMap())
                } else {
                    pendingTransfer = { choices ->
                        try {
                            execute(choices)
                        } finally {
                            importGate.release(permit)
                        }
                    }
                    pendingTransferRelease = { importGate.release(permit) }
                    pendingTransferIsImport = false
                    _nameConflicts.value = PendingNameConflicts(conflicts)
                    parked = true
                }
            } finally {
                if (!parked) importGate.release(permit)
            }
        }
    }

    private class HistoryEntry(
        val label: UiText,
        val undo: suspend () -> Unit,
        val redo: suspend () -> Unit
    )

    private val undoStack = ArrayDeque<HistoryEntry>()
    private val redoStack = ArrayDeque<HistoryEntry>()

    private val _undoPrompt = MutableStateFlow<UiText?>(null)
    val undoPrompt: StateFlow<UiText?> = _undoPrompt.asStateFlow()

    private fun recordHistory(entry: HistoryEntry) {
        undoStack.addLast(entry)
        redoStack.clear()
        _undoPrompt.value = entry.label
    }

    fun dismissUndoPrompt() {
        _undoPrompt.value = null
    }

    fun undo() {
        val entry = undoStack.removeLastOrNull() ?: return
        _undoPrompt.value = null
        viewModelScope.launch {
            entry.undo()
            redoStack.addLast(entry)
            _messages.tryEmit(UiText.Resource(Res.string.files_action_undone))
        }
    }

    fun redo() {
        val entry = redoStack.removeLastOrNull() ?: return
        _undoPrompt.value = null
        viewModelScope.launch {
            entry.redo()
            undoStack.addLast(entry)
            _messages.tryEmit(UiText.Resource(Res.string.files_action_redone))
        }
    }

    /** The shortcut registry in force, for the Files key dispatch (Part 2). */
    val shortcutBindings: StateFlow<Map<String, List<KeyChord>>> =
        settingsRepository.preferences
            .map {
                ShortcutCatalog.effective(
                    it.shortcutOverrides,
                    CustomCommands.decode(it.customCommands)
                )
            }
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                ShortcutCatalog.effective("")
            )

    private suspend fun executeMove(
        ids: List<String>,
        folderIds: List<String>,
        targetFolderId: String?,
        choices: Map<String, ConflictChoice>
    ): List<String> {
        var movedIds: List<String> = emptyList()
        var origins: Map<String, String?> = emptyMap()
        if (ids.isNotEmpty()) {
            origins = fileRepository.getFiles(ids).associate { it.id to it.folderId }
            when (val result = fileRepository.moveFilesWithConflicts(ids, targetFolderId, choices)) {
                is AppResult.Success -> movedIds = result.value.movedIds
                is AppResult.Failure -> {
                    _messages.tryEmit(result.error.toUiText())
                    return emptyList()
                }
            }
        }
        val targetFolderNames = fileRepository.folderNamesIn(targetFolderId)
        val movedFolders = mutableListOf<Pair<String, String?>>()
        for (id in folderIds) {
            val folder = fileRepository.getFolder(id) ?: continue
            if (folder.parentId == targetFolderId) continue
            val choice = NameConflicts.effectiveChoice(
                ConflictingItem(id, folder.name, isFolder = true),
                choices[id] ?: ConflictChoice.KEEP_BOTH
            )
            if (choice == ConflictChoice.SKIP) continue
            if (choice == ConflictChoice.KEEP_BOTH &&
                targetFolderNames.any { it.equals(folder.name, ignoreCase = true) }
            ) {
                val unique = FileNameUtils.uniqueName(folder.name) { candidate ->
                    targetFolderNames.any { it.equals(candidate, ignoreCase = true) }
                }
                if (fileRepository.renameFolder(id, unique) is AppResult.Failure) continue
            }
            when (val result = fileRepository.moveFolder(id, targetFolderId)) {
                is AppResult.Success -> movedFolders += id to folder.parentId
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
        val totalMoved = movedIds.size + movedFolders.size
        if (totalMoved > 0) {
            recordHistory(
                HistoryEntry(
                    label = UiText.Resource(Res.string.message_moved_count, totalMoved),
                    undo = {
                        movedIds.groupBy { origins[it] }.forEach { (origin, group) ->
                            fileRepository.moveFiles(group, origin)
                        }
                        movedFolders.forEach { (id, parent) ->
                            fileRepository.moveFolder(id, parent)
                        }
                    },
                    redo = {
                        if (movedIds.isNotEmpty()) {
                            fileRepository.moveFiles(movedIds, targetFolderId)
                        }
                        movedFolders.forEach { (id, _) ->
                            fileRepository.moveFolder(id, targetFolderId)
                        }
                    }
                )
            )
        }
        return movedIds
    }

    private suspend fun executeCopy(
        ids: List<String>,
        folderIds: List<String>,
        targetFolderId: String?,
        choices: Map<String, ConflictChoice>
    ) {
        _copying.update { true }
        try {
            var currentCopied: List<String> = emptyList()
            var currentFolders: List<String> = emptyList()
            suspend fun performCopy(): Boolean {
                val copiedFiles = mutableListOf<String>()
                val createdTopFolders = mutableListOf<String>()
                if (ids.isNotEmpty()) {
                    when (val result =
                        fileRepository.copyFilesWithConflicts(ids, targetFolderId, choices)) {
                        is AppResult.Success -> copiedFiles += result.value.copiedIds
                        is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
                    }
                }
                for (folderId in folderIds) {
                    copyFolderTree(
                        sourceId = folderId,
                        targetParentId = targetFolderId,
                        choices = choices,
                        copiedFiles = copiedFiles,
                        createdTopFolders = createdTopFolders,
                        topLevel = true
                    )
                }
                currentCopied = copiedFiles
                currentFolders = createdTopFolders
                return copiedFiles.isNotEmpty() || createdTopFolders.isNotEmpty()
            }
            if (performCopy()) {
                recordHistory(
                    HistoryEntry(
                        label = UiText.Resource(
                            Res.string.files_copied_all,
                            currentCopied.size + currentFolders.size
                        ),
                        undo = {
                            if (currentCopied.isNotEmpty()) {
                                trashRepository.moveFilesToTrash(currentCopied)
                            }
                            currentFolders.forEach { trashRepository.moveFolderToTrash(it) }
                        },
                        redo = { performCopy() }
                    )
                )
            }
        } finally {
            _copying.update { false }
        }
    }

    /**
     * Deep-copies one folder tree (Ctrl+C paste and Copy to…): a new
     * folder beside the target, its files copied server-side, then
     * every subfolder the same way. Hidden and archived items ride
     * along — a copy that silently dropped them would not be a copy.
     * A folder is never copied into itself or its own subtree: the
     * traversal would chase the folders it creates forever.
     */
    private suspend fun copyFolderTree(
        sourceId: String,
        targetParentId: String?,
        choices: Map<String, ConflictChoice>,
        copiedFiles: MutableList<String>,
        createdTopFolders: MutableList<String>,
        topLevel: Boolean
    ) {
        val folder = fileRepository.getFolder(sourceId) ?: return
        if (topLevel && isInSubtree(targetParentId, sourceId)) {
            _messages.tryEmit(UiText.Resource(Res.string.files_copy_into_itself, folder.name))
            return
        }
        var name = folder.name
        if (topLevel) {
            val choice = NameConflicts.effectiveChoice(
                ConflictingItem(sourceId, folder.name, isFolder = true),
                choices[sourceId] ?: ConflictChoice.KEEP_BOTH
            )
            if (choice == ConflictChoice.SKIP) return
            val targetNames = fileRepository.folderNamesIn(targetParentId)
            if (targetNames.any { it.equals(name, ignoreCase = true) }) {
                name = FileNameUtils.uniqueName(name) { candidate ->
                    targetNames.any { it.equals(candidate, ignoreCase = true) }
                }
            }
        }
        val created = when (val result = fileRepository.createFolder(targetParentId, name)) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> {
                _messages.tryEmit(result.error.toUiText())
                return
            }
        }
        if (topLevel) createdTopFolders += created.id
        val fileIds = fileRepository.fileIds(
            FileQuerySpec(
                folderId = sourceId,
                filterByFolder = true,
                showHidden = true,
                showArchived = true
            )
        )
        if (fileIds.isNotEmpty()) {
            when (val result =
                fileRepository.copyFilesWithConflicts(fileIds, created.id, emptyMap())) {
                is AppResult.Success -> copiedFiles += result.value.copiedIds
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
        val children = fileRepository.observeFolders(
            sourceId,
            showHidden = true,
            showArchived = true
        ).first()
        for (child in children) {
            copyFolderTree(child.id, created.id, choices, copiedFiles, createdTopFolders, false)
        }
    }

    /** True when [folderId] is [ancestorId] itself or sits inside its subtree. */
    private suspend fun isInSubtree(folderId: String?, ancestorId: String): Boolean {
        var current = folderId
        while (current != null) {
            if (current == ancestorId) return true
            current = fileRepository.getFolder(current)?.parentId
        }
        return false
    }

    fun moveSelected(targetFolderId: String?) {
        moveItems(selection.value.toList(), folderSelection.value.toList(), targetFolderId)
    }

    /** Move these items (the drag-onto-a-tab drop lands here). */
    fun moveItems(ids: List<String>, folderIds: List<String>, targetFolderId: String?) {
        if (ids.isEmpty() && folderIds.isEmpty()) return
        // Dropping a folder onto itself or into its own subtree is a
        // no-op, not an error the user has to dismiss.
        if (targetFolderId != null && targetFolderId in folderIds) return
        // Dropping back onto the folder these items already live in
        // (e.g. releasing a drag over the same pane) changes
        // nothing — and must not clear the selection.
        if (targetFolderId == folderId) return
        clearSelection()
        move(ids, folderIds, targetFolderId)
    }

    fun cutSelected(): Boolean {
        val items = CutItems(selection.value.toList(), folderSelection.value.toList())
        val total = items.fileIds.size + items.folderIds.size
        if (total == 0) return false
        clearSelection()
        clipboard.cut(items)
        _messages.tryEmit(UiText.Resource(Res.string.files_cut_count, total))
        return true
    }

    /** Ctrl+C: pick the selection up as a copy; Ctrl+V pastes it, repeatedly. */
    fun copyToClipboardSelected(): Boolean {
        val items = CutItems(
            selection.value.toList(),
            folderSelection.value.toList(),
            isCut = false
        )
        val total = items.fileIds.size + items.folderIds.size
        if (total == 0) return false
        clearSelection()
        clipboard.copy(items)
        _messages.tryEmit(UiText.Resource(Res.string.files_copied_to_clipboard, total))
        return true
    }

    fun hasClipboardItems(): Boolean = clipboard.peek() != null

    fun paste() {
        val items = clipboard.peek() ?: return
        if (items.isCut) {
            // The cut payload is cleared only once the move has run, so a
            // conflict dialog or a failure never loses the picked-up items.
            beginTransfer(items.fileIds, items.folderIds, folderId, moving = true) { choices ->
                executeMove(items.fileIds, items.folderIds, folderId, choices)
                clipboard.clearIfMatches(items)
            }
        } else {
            beginTransfer(items.fileIds, items.folderIds, folderId, moving = false) { choices ->
                executeCopy(items.fileIds, items.folderIds, folderId, choices)
            }
        }
    }

    private fun move(ids: List<String>, folderIds: List<String>, targetFolderId: String?) {
        beginTransfer(ids, folderIds, targetFolderId, moving = true) { choices ->
            executeMove(ids, folderIds, targetFolderId, choices)
        }
    }

    fun copySelected(targetFolderId: String?) {
        copyItems(selection.value.toList(), folderSelection.value.toList(), targetFolderId)
    }

    /** Copy these items (the Ctrl+drag drop lands here). */
    fun copyItems(ids: List<String>, folderIds: List<String>, targetFolderId: String?) {
        if (ids.isEmpty() && folderIds.isEmpty()) return
        if (targetFolderId != null && targetFolderId in folderIds) return
        clearSelection()
        beginTransfer(ids, folderIds, targetFolderId, moving = false) { choices ->
            executeCopy(ids, folderIds, targetFolderId, choices)
        }
    }

    /** Full Drive folder path for the info sheet's location line. */
    suspend fun folderPath(folderId: String): String? =
        fileRepository.folderPathOrNull(folderId)

    suspend fun childFolders(parentId: String?): List<DriveFolder> =
        fileRepository.observeFolders(parentId, showHidden = true, showArchived = true).first()

    suspend fun folderName(id: String): String =
        fileRepository.getFolder(id)?.name.orEmpty()

    suspend fun parentFolderId(id: String): String? = fileRepository.getFolder(id)?.parentId

    private val _deleteConsentRequests =
        MutableSharedFlow<DeleteConsentRequest>(extraBufferCapacity = 1)
    val deleteConsentRequests = _deleteConsentRequests.asSharedFlow()
    private var pendingLocalCopyIds: List<String> = emptyList()

    fun deleteLocalCopies() {
        val ids = selection.value.toList()
        clearSelection()
        removeLocalCopies(ids)
    }

    fun retryLocalCopyRemoval() {
        removeLocalCopies(pendingLocalCopyIds)
    }

    private fun removeLocalCopies(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            when (val result = fileRepository.deleteLocalCopy(ids)) {
                is AppResult.Success -> {
                    val consent = result.value.consentRequest
                    if (consent != null) {
                        pendingLocalCopyIds = ids
                        _deleteConsentRequests.tryEmit(consent)
                    } else {
                        pendingLocalCopyIds = emptyList()
                        val kept = result.value.keptOffline
                        _messages.tryEmit(
                            if (kept > 0 && result.value.deletedCount == 0) {
                                UiText.Resource(Res.string.files_kept_offline_copies, kept)
                            } else {
                                UiText.Resource(
                                    Res.string.files_removed_local_copies,
                                    result.value.deletedCount
                                )
                            }
                        )
                    }
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    val sharedUris: StateFlow<List<String>> = pendingShare.uris

    fun acceptShare(uris: List<String>, target: String?) {
        pendingShare.clear()
        importAndUpload(uris, target)
    }

    fun dismissShare() = pendingShare.clear()

    /**
     * Imports run outside viewModelScope: preparing a large pick can take
     * minutes, and leaving this screen must not silently cancel it.
     */
    private val importScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Guardian F3: one import/transfer batch at a time, permit held
     * across duplicate / folder-conflict / name-conflict sheet
     * waits, so a second batch queues (named) instead of silently
     * overwriting the pending sheet and losing the first batch.
     */
    private val importGate = SerialBatchGate()

    /** Permit of the batch parked on the duplicate/folder sheet. */
    private var parkedImportPermit: SerialBatchGate.Permit? = null

    private val _folderConflict = MutableStateFlow<FolderConflict?>(null)
    val folderConflict: StateFlow<FolderConflict?> = _folderConflict.asStateFlow()

    private val _duplicateUpload = MutableStateFlow<PendingDuplicateUpload?>(null)
    val duplicateUpload: StateFlow<PendingDuplicateUpload?> =
        _duplicateUpload.asStateFlow()

    /** vc255: one choice for every duplicate in the batch. */
    fun resolveDuplicateUpload(choice: DuplicateChoice) {
        val pending = _duplicateUpload.getAndUpdate { null } ?: return
        val permit = parkedImportPermit
        parkedImportPermit = null
        when (choice) {
            DuplicateChoice.CANCEL -> {
                importGate.release(permit)
                _messages.tryEmit(
                    UiText.Resource(Res.string.files_duplicate_cancelled)
                )
            }
            DuplicateChoice.UPLOAD_ANYWAY -> importScope.launch {
                continueImport(permit) {
                    beginImportAfterDuplicates(
                        pending.sources, pending.target,
                        duplicateIndices = pending.items.map { it.sourceIndex }.toSet(),
                        uploadAnyway = true,
                        permit = permit
                    )
                }
            }
            DuplicateChoice.SKIP_DUPLICATES -> importScope.launch {
                continueImport(permit) {
                        beginImportAfterDuplicates(
                            pending.sources, pending.target,
                            duplicateIndices = pending.items.map { it.sourceIndex }.toSet(),
                            uploadAnyway = false,
                            permit = permit
                        )
                    }
                }
            }
        }

        /**
         * Run one gated import stage: [stage] returns true when the
         * batch parks on a sheet (permit stays held for its
         * continuation), false at a terminal state. Failure is named
         * and always releases — a batch is never lost silently and the
         * gate never wedges (guardian F3).
         */
        private suspend fun continueImport(
            permit: SerialBatchGate.Permit?,
            stage: suspend () -> Boolean
        ) {
            var parked = false
            try {
                parked = stage()
            } catch (e: kotlinx.coroutines.CancellationException) {
                importGate.release(permit)
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(UiText.Resource(Res.string.files_import_failed))
            } finally {
                if (!parked) importGate.release(permit)
            }
        }

        fun importAndUpload(uris: List<String>, target: String? = folderId) {
            if (uris.isEmpty()) return
            importScope.launch {
                // Guardian F3: serialize batches. A second pick/drop
                // while the first is pre-scanning or parked on its
                // sheet queues here, named, instead of overwriting the
                // pending sheet and silently losing the first batch.
                val permit = importGate.acquire {
                    _messages.tryEmit(
                        UiText.Plain(
                            "Another upload is being prepared first — " +
                                "this batch is queued and will start after it"
                        )
                    )
                }
                continueImport(permit) {
                // vc254: parent + child ticked together uploads once
                // (minimal roots); same-named batch folders are planned
                // apart (Alpha, Alpha (2)) before any clash check.
                val directoryUris = uris.filter { File(it).isDirectory }
                val minimal = minimalFolderRoots(directoryUris).toSet()
                val effectiveUris = uris.filter { uri ->
                    !File(uri).isDirectory || uri in minimal
                }
                val sources = planImportSources(
                    effectiveUris.flatMap { uri -> fileImporter.expand(uri) }
                )
                val existing = fileRepository.folderNamesIn(target)
                val clashes = sources
                    .mapNotNull { it.relativeFolder.substringBefore('/').takeIf(String::isNotEmpty) }
                    .distinct()
                    .filter { name -> existing.any { it.equals(name, ignoreCase = true) } }
                if (clashes.isEmpty()) {
                    return@continueImport beginImport(sources, target, permit)
                }
                // Keep-both seeding includes this batch's own planned top
                // names, so Alpha + Alpha (2) in one batch with an existing
                // Alpha renames to Alpha (3), never merging into Alpha (2).
                val batchTops = sources
                    .mapNotNull {
                        it.relativeFolder.substringBefore('/').takeIf(String::isNotEmpty)
                    }
                val taken = (existing + batchTops)
                    .mapTo(mutableSetOf()) { it.lowercase() }
                val renamed = clashes.associateWith { name ->
                    generateSequence(2) { it + 1 }
                        .map { "$name ($it)" }
                        .first { it.lowercase() !in taken }
                        .also { taken += it.lowercase() }
                }
                parkedImportPermit = permit
                _folderConflict.value = FolderConflict(clashes, renamed, sources, target)
                true
            }
        }
    }

    fun mergeIntoExistingFolders() {
        val conflict = _folderConflict.getAndUpdate { null } ?: return
        val permit = parkedImportPermit
        parkedImportPermit = null
        importScope.launch {
            continueImport(permit) {
                beginImport(conflict.sources, conflict.target, permit)
            }
        }
    }

    fun keepBothFolders() {
        val conflict = _folderConflict.getAndUpdate { null } ?: return
        val permit = parkedImportPermit
        parkedImportPermit = null
        val sources = conflict.sources.map { source ->
            val top = source.relativeFolder.substringBefore('/')
            val replacement = conflict.renamed[top] ?: return@map source
            source.copy(relativeFolder = replacement + source.relativeFolder.removePrefix(top))
        }
        importScope.launch {
            continueImport(permit) {
                beginImport(sources, conflict.target, permit)
            }
        }
    }

    fun cancelFolderImport() {
        if (_folderConflict.getAndUpdate { null } == null) return
        importGate.release(parkedImportPermit)
        parkedImportPermit = null
        _messages.tryEmit(
            UiText.Plain("Folder upload cancelled — nothing was uploaded")
        )
    }

    /**
     * File name conflicts on import get the same Keep both / Replace /
     * Skip dialog as copy/move (§3.3): a picked file whose name already
     * exists in its destination folder is decided by the user, never
     * silently duplicated or overwritten. Sources landing in a folder
     * that does not exist yet cannot conflict.
     */
    /**
     * vc255 duplicate pre-scan, before anything is imported: exact
     * size+SHA-256 matches in this drive (live or trashed) and repeats
     * inside the batch are shown once, with where the existing copy is.
     * Uploads never silently refuse a file already somewhere in the
     * drive — securing data by uploading must always be possible.
     */
    /** True when the batch parks on the duplicate sheet (gate held). */
    private suspend fun beginImport(
        sources: List<ImportSource>,
        target: String?,
        permit: SerialBatchGate.Permit?
    ): Boolean {
        _messages.tryEmit(UiText.Resource(Res.string.files_import_preparing))
        val duplicates = mutableListOf<DuplicateUploadItem>()
        // Batch repeats: hash only when sizes collide inside the batch.
        val bySize = sources.withIndex()
            .filter { !it.value.folderOnly && !it.value.emptyFile }
            .mapNotNull { indexed ->
                val file = File(indexed.value.reference)
                if (file.isFile && file.length() > 0) {
                    indexed.index to file
                } else {
                    null
                }
            }
            .groupBy { it.second.length() }
        val batchFirstByHash = mutableMapOf<String, String>()
        val batchRepeatOf = mutableMapOf<Int, String>()
        for ((_, group) in bySize) {
            if (group.size < 2) continue
            for ((index, file) in group) {
                val hash = Hashing.sha256(file) ?: continue
                val first = batchFirstByHash[hash]
                if (first == null) {
                    batchFirstByHash[hash] = sources[index].relativeFolder
                        .let { if (it.isEmpty()) file.name else "$it/${file.name}" }
                } else {
                    batchRepeatOf[index] = first
                }
            }
        }
        sources.forEachIndexed { index, source ->
            if (source.folderOnly || source.emptyFile) return@forEachIndexed
            val file = File(source.reference)
            if (!file.isFile || file.length() == 0L) return@forEachIndexed
            val match = fileRepository.duplicateMatch(file.absolutePath)
            val repeatOf = batchRepeatOf[index]
            if (match != null || repeatOf != null) {
                duplicates += DuplicateUploadItem(
                    sourceIndex = index,
                    name = file.name,
                    relativeFolder = source.relativeFolder,
                    sizeBytes = file.length(),
                    existingLocation = match?.locationPath ?: "",
                    batchRepeatOf = if (match == null) repeatOf else null
                )
            }
        }
        return if (duplicates.isEmpty()) {
            beginImportAfterDuplicates(
                sources, target, emptySet(),
                uploadAnyway = false, permit = permit
            )
        } else {
            parkedImportPermit = permit
            _duplicateUpload.value = PendingDuplicateUpload(duplicates, sources, target)
            true
        }
    }

    /** True when the batch parks on the name-conflict sheet (gate held). */
    private suspend fun beginImportAfterDuplicates(
        sources: List<ImportSource>,
        target: String?,
        duplicateIndices: Set<Int>,
        uploadAnyway: Boolean,
        permit: SerialBatchGate.Permit?
    ): Boolean {
        val conflicts = mutableListOf<ConflictingItem>()
        val namesByDestination = mutableMapOf<String?, List<String>>()
        sources.forEachIndexed { index, source ->
            if (source.folderOnly || source.emptyFile) return@forEachIndexed
            if (index in duplicateIndices) return@forEachIndexed
            val destination = existingImportDestination(source.relativeFolder, target)
                ?: return@forEachIndexed
            val names = namesByDestination.getOrPut(destination.folderId) {
                fileRepository.fileNamesIn(destination.folderId)
            }
            val name = importSourceName(source)
            if (names.any { it.equals(name, ignoreCase = true) }) {
                conflicts += ConflictingItem(importConflictId(index), name, isFolder = false)
            }
        }
        return if (conflicts.isEmpty()) {
            runImport(sources, target, emptyMap(), duplicateIndices, uploadAnyway)
            false
        } else {
            pendingTransfer = { choices ->
                importScope.launch {
                    try {
                        runImport(
                            sources, target, choices,
                            duplicateIndices, uploadAnyway
                        )
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _messages.tryEmit(
                            UiText.Resource(Res.string.files_import_failed)
                        )
                    } finally {
                        importGate.release(permit)
                    }
                }
            }
            pendingTransferRelease = { importGate.release(permit) }
            pendingTransferIsImport = true
            _nameConflicts.value = PendingNameConflicts(conflicts)
            true
        }
    }

    private fun importConflictId(index: Int): String = "import:$index"

    /** Display name of an import source: the file name at the end of its path. */
    private fun importSourceName(source: ImportSource): String =
        source.reference.substringAfterLast('/').substringAfterLast('\\')
            .substringBefore('?')
            .ifEmpty { source.reference }

    /**
     * The folder an import source would land in if it already exists,
     * walking [relativeFolder] segment by segment without creating
     * anything. Returns a [DestinationLookup] so "the root" (null id,
     * exists) is distinct from "does not exist yet".
     */
    private suspend fun existingImportDestination(
        relativeFolder: String,
        target: String?
    ): DestinationLookup? {
        var current = target
        if (relativeFolder.isNotEmpty()) {
            for (segment in relativeFolder.split('/').filter(String::isNotEmpty)) {
                val children = fileRepository.observeFolders(
                    current,
                    showHidden = true,
                    showArchived = true
                ).first()
                current = children.firstOrNull {
                    it.name.equals(segment, ignoreCase = true)
                }?.id ?: return null
            }
        }
        return DestinationLookup(current)
    }

    private data class DestinationLookup(val folderId: String?)

    private suspend fun runImport(
        sources: List<ImportSource>,
        target: String?,
        choices: Map<String, ConflictChoice>,
        duplicateIndices: Set<Int> = emptySet(),
        uploadAnyway: Boolean = false
    ) {
        _messages.tryEmit(UiText.Resource(Res.string.files_import_preparing))
        var imported = 0
        var restored = 0
        var skippedDuplicates = 0
        var copied = 0
        var emptySkipped = 0
        var foldersCreated = 0
        val failedNames = mutableListOf<String>()
        // Names taken per destination, including this batch's own
        // arrivals, so Keep both renames against everything present.
        val takenByDestination = mutableMapOf<String?, MutableSet<String>>()
        suspend fun takenNames(destination: String?): MutableSet<String> =
            takenByDestination.getOrPut(destination) {
                fileRepository.fileNamesIn(destination)
                    .mapTo(mutableSetOf()) { it.lowercase() }
            }

        sources.forEachIndexed { index, source ->
            val choice = choices[importConflictId(index)]
            if (choice == ConflictChoice.SKIP) return@forEachIndexed
            if (source.emptyFile) {
                emptySkipped++
                return@forEachIndexed
            }
            if (index in duplicateIndices && !uploadAnyway) {
                skippedDuplicates++
                return@forEachIndexed
            }
            if (source.folderOnly) {
                // vc254: empty folders are created, structure mirrored.
                fileRepository.resolveImportFolder(source.relativeFolder, target)
                foldersCreated++
                return@forEachIndexed
            }
            val destination = fileRepository.resolveImportFolder(
                source.relativeFolder,
                target
            )
            val file = fileImporter.import(source.reference)
            if (file != null && file.sizeBytes == 0L) {
                emptySkipped++
                fileImporter.discard(file)
                return@forEachIndexed
            }
            if (file == null) {
                failedNames += importSourceName(source)
                return@forEachIndexed
            }
            // vc255: duplicates were decided in the pre-scan sheet.
            // Upload anyway imports a brand-new row below; there is no
            // silent skip, silent server-copy, or silent trash revive.
            val taken = takenNames(destination)
            var displayName = file.name
            when {
                index in duplicateIndices && uploadAnyway -> {
                    // Keep both under the same name as a separate file.
                }

                choice == ConflictChoice.REPLACE &&
                    displayName.lowercase() in taken -> {
                    // Replace: the existing same-name file goes to Trash
                    // and the import takes its name.
                    val replacedIds = fileRepository.fileIds(
                        FileQuerySpec(
                            folderId = destination,
                            filterByFolder = true,
                            showHidden = true,
                            showArchived = true
                        )
                    ).let { ids -> fileRepository.getFiles(ids) }
                        .filter { it.name.equals(displayName, ignoreCase = true) }
                        .map { it.id }
                    if (replacedIds.isNotEmpty()) {
                        trashRepository.moveFilesToTrash(replacedIds)
                    }
                }

                displayName.lowercase() in taken -> {
                    // Keep both (the dialog default, and same-name files
                    // inside one batch): rename the arrival.
                    displayName = FileNameUtils.uniqueName(displayName) { candidate ->
                        candidate.lowercase() in taken
                    }
                }
            }
            val importResult = if (index in duplicateIndices && uploadAnyway) {
                fileRepository.importLocalFileAsNew(file.path, destination, displayName)
            } else {
                fileRepository.importLocalFile(file.path, destination, displayName)
            }
            when (val result = importResult) {
                is AppResult.Success -> {
                    taken += displayName.lowercase()
                    val drive = result.value
                    if (drive.hasRemoteCopy) {
                        restored++
                    } else {
                        transferRepository.enqueueUpload(drive.id)
                        imported++
                    }
                }

                is AppResult.Failure -> {
                    fileImporter.discard(file)
                    failedNames += file.name
                }
            }
        }
        _messages.tryEmit(
            importSummary(
                imported, restored, skippedDuplicates, copied, failedNames,
                emptySkipped, foldersCreated
            )
        )
    }

    /**
     * The result line, naming the files that failed (first three, then
     * "and N more") instead of only counting them.
     */
    private suspend fun importSummary(
        imported: Int,
        restored: Int,
        duplicates: Int,
        copied: Int,
        failedNames: List<String>,
        emptySkipped: Int = 0,
        foldersCreated: Int = 0
    ): UiText {
        val failed = failedNames.size
        // vc255 truthful finish: duplicates are only ever "skipped
        // because you chose to skip them", never a bare refusal.
        val base = when {
            imported == 0 && restored == 0 && duplicates > 0 && failed == 0 ->
                UiText.Plain(
                    "Skipped $duplicates duplicate" +
                        (if (duplicates == 1) "" else "s") + " you chose to skip"
                )

            imported > 0 && duplicates > 0 ->
                UiText.Plain(
                    "Uploading $imported, skipped $duplicates duplicate" +
                        (if (duplicates == 1) "" else "s") + " you chose to skip"
                )

            imported == 0 && restored > 0 && failed == 0 ->
                UiText.Resource(Res.string.files_import_restored, restored)

            imported == 0 && restored == 0 && foldersCreated > 0 && failed == 0 ->
                UiText.Plain(
                    "Created $foldersCreated folder" +
                        if (foldersCreated == 1) "" else "s"
                )

            imported == 0 && restored == 0 ->
                UiText.Resource(Res.string.files_import_failed)

            restored > 0 && failed == 0 ->
                UiText.Resource(Res.string.files_import_uploading_restored, imported, restored)

            failed == 0 -> UiText.Resource(Res.string.files_import_uploading, imported)
            else -> UiText.Resource(Res.string.files_import_uploading_failed, imported, failed)
        }
        val withCounts = when {
            emptySkipped > 0 && imported == 0 && restored == 0 &&
                duplicates == 0 && copied == 0 && failedNames.isEmpty() ->
                UiText.Plain(
                    "Skipped $emptySkipped empty file" +
                        if (emptySkipped == 1) "" else "s"
                )
            emptySkipped > 0 -> UiText.Plain(
                base.load() + ". Skipped $emptySkipped empty file" +
                    if (emptySkipped == 1) "" else "s"
            )
            else -> base
        }
        if (failedNames.isEmpty()) return withCounts
        val shown = failedNames.take(MAX_NAMED_IMPORT_FAILURES).joinToString(", ")
        val remaining = failedNames.size - MAX_NAMED_IMPORT_FAILURES
        return if (remaining > 0) {
            UiText.Resource(
                Res.string.files_import_summary_with_more_failures,
                withCounts.load(),
                shown,
                remaining
            )
        } else {
            UiText.Resource(
                Res.string.files_import_summary_with_failures,
                withCounts.load(),
                shown
            )
        }
    }

    fun editSelectedNote() {
        val fileId = selection.value.singleOrNull() ?: return
        clearSelection()
        viewModelScope.launch {
            val file = fileRepository.getFiles(listOf(fileId)).firstOrNull() ?: return@launch
            if (!MimeTypes.isText(file.mimeType)) {
                _messages.tryEmit(UiText.Resource(Res.string.note_not_editable))
                return@launch
            }
            _editRequests.tryEmit(
                EditNoteRequest(fileId = file.id, title = file.name.substringBeforeLast('.'))
            )
        }
    }

    /**
     * Share ALWAYS copies the link (his rule, slice 3): every file
     * that has one, local copy or not; left-outs are only files
     * with no link yet. Copying local files is [copyFilesSelected].
     */
    fun shareSelected() {
        val fileIds = selection.value.toList()
        val folderIds = folderSelection.value.toList()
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
        val fileIds = selection.value.toList()
        val folderIds = folderSelection.value.toList()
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

    // Properties data (spec §3.5): the recorded-hash picture for the
    // info target, a locally computed hash on demand, and the folder
    // space breakdown — all fetched when the surface opens.
    private val _fileHashInfo = MutableStateFlow<FileHashInfo?>(null)
    val fileHashInfo: StateFlow<FileHashInfo?> = _fileHashInfo.asStateFlow()

    private val _computedHash = MutableStateFlow<String?>(null)
    val computedHash: StateFlow<String?> = _computedHash.asStateFlow()

    private val _folderBreakdown = MutableStateFlow<FolderSpaceBreakdown?>(null)
    val folderBreakdown: StateFlow<FolderSpaceBreakdown?> = _folderBreakdown.asStateFlow()

    private val _propertiesOpen = MutableStateFlow(false)
    val propertiesOpen: StateFlow<Boolean> = _propertiesOpen.asStateFlow()

    private val _selectionProperties =
        MutableStateFlow<com.drdisagree.teledrive.domain.model.SelectionProperties?>(null)
    val selectionProperties:
        StateFlow<com.drdisagree.teledrive.domain.model.SelectionProperties?> =
        _selectionProperties.asStateFlow()

    fun showInfo(file: DriveFile) {
        _infoTarget.update { file }
        _computedHash.value = null
        viewModelScope.launch { _fileHashInfo.value = fileRepository.hashInfo(file.id) }
    }

    fun showInfoForSelection() {
        val fileIds = selection.value
        val folderIds = folderSelection.value
        if (fileIds.size + folderIds.size > 1) {
            // Universal Properties for a multi-selection, counted
            // from the index; single items keep their info sheet.
            _propertiesOpen.value = true
            _selectionProperties.value = null
            viewModelScope.launch {
                _selectionProperties.value = runCatching {
                    fileRepository.selectionProperties(
                        fileIds.toList(), folderIds.toList()
                    )
                }.getOrElse {
                    com.drdisagree.teledrive.domain.model.SelectionProperties()
                }
            }
            clearSelection()
            return
        }
        val fileId = fileIds.singleOrNull()
        val folderId = folderIds.singleOrNull()
        viewModelScope.launch {
            when {
                fileId != null ->
                    fileRepository.getFiles(listOf(fileId)).firstOrNull()?.let { file ->
                        showInfo(file)
                    }

                folderId != null ->
                    uiState.value.folders.firstOrNull { it.id == folderId }?.let { folder ->
                        _folderInfoTarget.update { folder }
                        _folderBreakdown.value = null
                        _folderBreakdown.value = fileRepository.folderSpaceBreakdown(folder.id)
                    }
            }
            clearSelection()
        }
    }

    /** SHA-256 on demand (§3.5): computed on the local copy, never invented. */
    fun computeHashForInfo() {
        val file = _infoTarget.value ?: return
        val path = file.localPath ?: return
        viewModelScope.launch {
            _computedHash.value = withContext(Dispatchers.IO) {
                Hashing.sha256(File(path))
            }
        }
    }

    fun dismissProperties() {
        _propertiesOpen.value = false
        _selectionProperties.value = null
    }

    fun dismissFolderInfo() {
        _folderInfoTarget.update { null }
        _folderBreakdown.value = null
    }

    fun dismissInfo() {
        _infoTarget.update { null }
        _fileHashInfo.value = null
        _computedHash.value = null
    }

    private fun updatePrefs(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    companion object {
        private const val KEY_SELECTION = "files-selection"
        private const val KEY_FOLDER_SELECTION = "files-folder-selection"
        private const val MIN_REFRESH_VISIBLE_MS = 700L
        private const val MAX_BREADCRUMB_DEPTH = 64
        private const val SCROLL_PERSIST_DEBOUNCE_MS = 600L
        private const val MAX_NAMED_IMPORT_FAILURES = 3
        private const val COMPRESS_FETCH_TIMEOUT_MS = 30 * 60_000L
    }
}
