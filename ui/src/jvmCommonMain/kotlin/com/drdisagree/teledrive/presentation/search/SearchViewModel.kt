package com.drdisagree.teledrive.presentation.search

import com.drdisagree.teledrive.core.common.runGuarded
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.drdisagree.teledrive.core.search.LocalContentSearch
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.domain.search.FuzzyMatcher
import com.drdisagree.teledrive.domain.search.ParsedSearchQuery
import com.drdisagree.teledrive.domain.search.SearchQueryParser
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.presentation.common.folderPathOrNull
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.platform.FileShareResult
import com.drdisagree.teledrive.presentation.files.CutItems
import com.drdisagree.teledrive.presentation.files.FileClipboard
import com.drdisagree.teledrive.presentation.files.TrashUndoHistory
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.files_copied_count
import kotlinx.coroutines.flow.asSharedFlow
import com.drdisagree.teledrive.resources.files_queued_for_download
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
import com.drdisagree.teledrive.presentation.files.planCopyFiles
import com.drdisagree.teledrive.presentation.files.planShare
import com.drdisagree.teledrive.presentation.files.ShareRequest
import com.drdisagree.teledrive.resources.files_cut_count
import com.drdisagree.teledrive.presentation.navigation.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

/** Where a search looks (spec §3.2): the whole catalogue, one folder, or a folder tree. */
enum class SearchScope { EVERYWHERE, FOLDER, FOLDER_TREE }

/**
 * Queries only the local index; nothing remote happens while typing.
 * The query text carries the §3.2 filter syntax (`type:`, `ext:`,
 * `size:`, `dm:`, `file:`, `folder:`, `content:`), parsed by
 * [SearchQueryParser]; the chips under the field are the same filters
 * in tappable form.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(
    savedStateHandle: SavedStateHandle,
    private val fileRepository: FileRepository,
    private val settingsRepository: SettingsRepository,
    private val trashRepository: TrashRepository,
    private val transferRepository: TransferRepository,
    private val makeAvailableOffline: MakeAvailableOfflineUseCase,
    private val clipboard: FileClipboard,
    private val shelfRepository: com.drdisagree.teledrive.domain.repository.ShelfRepository,
    private val storagePaths: com.drdisagree.teledrive.core.files.AppStoragePaths,
    private val dropImporter: com.drdisagree.teledrive.presentation.files.DropImporter
) : ViewModel() {

    private val route: Route.Search = savedStateHandle.toRoute()

    private val selection = MutableStateFlow<Set<String>>(emptySet())

    private val _propertiesOpen = MutableStateFlow(false)
    val propertiesOpen: StateFlow<Boolean> = _propertiesOpen.asStateFlow()

    private val _selectionProperties =
        MutableStateFlow<com.drdisagree.teledrive.domain.model.SelectionProperties?>(null)
    val selectionProperties:
        StateFlow<com.drdisagree.teledrive.domain.model.SelectionProperties?> =
        _selectionProperties.asStateFlow()

    fun showSelectionProperties() {
        val fileIds = selection.value.toList()
        val folderIds = emptyList<String>()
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

    private val query = MutableStateFlow("")

    init {
        // Item 20: the last search comes back (query; position rides
        // the list state). Only the everywhere search remembers —
        // a folder-scoped search starts clean for that folder.
        if (route.folderId == null) {
            viewModelScope.launch {
                val remembered = com.drdisagree.teledrive.domain.model.SearchMemory
                    .decode(settingsRepository.preferences.first().searchMemory)
                if (query.value.isEmpty() && remembered.query.isNotEmpty()) {
                    query.value = remembered.query
                }
            }
        }
    }
    private val filters = MutableStateFlow(SearchFilters())
    private val scope = MutableStateFlow(
        if (route.folderId != null) SearchScope.FOLDER else SearchScope.EVERYWHERE
    )
    private val searching = MutableStateFlow(false)
    private val scopeFolderName = MutableStateFlow<String?>(null)

    private data class Inputs(
        val parsed: ParsedSearchQuery,
        val filterValues: SearchFilters,
        val scope: SearchScope,
        val rankFrequentFirst: Boolean
    )

    private val inputs: Flow<Inputs> = combine(
        query.debounce(250.milliseconds).distinctUntilChanged(),
        filters,
        scope,
        settingsRepository.preferences.map { it.searchRankFrequentFirst }.distinctUntilChanged()
    ) { text, filterValues, currentScope, rankFrequent ->
        Inputs(
            parsed = SearchQueryParser.parse(text),
            filterValues = filterValues,
            scope = currentScope,
            rankFrequentFirst = rankFrequent
        )
    }

    private val results = inputs.flatMapLatest { input ->
        val chipsActive = input.filterValues.category != null ||
                input.filterValues.backedUpOnly || input.filterValues.notBackedUpOnly ||
                input.filterValues.minSizeMb != null
        if (input.parsed.isBlank && !chipsActive && input.scope == SearchScope.EVERYWHERE) {
            flowOf(emptyList())
        } else {
            searching.update { true }
            fileRepository.observeFiles(specFor(input)).map { list ->
                val processed = postProcess(list, input)
                searching.update { false }
                processed
            }
        }
    }

    // Async decoration (2.1.15): folder rows (recursive totals behind
    // them) must never gate the search state or the file results.
    // Empty start paints immediately; folders land when ready.
    private val folderResults = inputs.flatMapLatest { input ->
        val nameQuery = input.parsed.folderName ?: input.parsed.text.ifBlank { null }
        val fileOnlyFilterActive = input.filterValues.category != null ||
                input.filterValues.backedUpOnly || input.filterValues.notBackedUpOnly ||
                input.filterValues.minSizeMb != null || input.parsed.category != null ||
                input.parsed.extension != null || input.parsed.contentTerms.isNotEmpty()
        if (input.scope != SearchScope.EVERYWHERE || nameQuery == null || fileOnlyFilterActive) {
            flowOf(emptyList())
        } else {
            fileRepository.searchFolders(nameQuery, showArchived = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val base: Flow<SearchUiState> = combine(
        query,
        filters,
        results,
        searching,
        folderResults,
        scope,
        scopeFolderName,
        settingsRepository.preferences.map { it.searchRankFrequentFirst }.distinctUntilChanged()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        SearchUiState(
            query = values[0] as String,
            tokens = SearchQueryParser.parse(values[0] as String).tokens,
            filters = values[1] as SearchFilters,
            results = values[2] as List<DriveFile>,
            searching = values[3] as Boolean,
            folders = values[4] as List<DriveFolder>,
            scope = values[5] as SearchScope,
            scopeFolderId = route.folderId,
            scopeFolderName = values[6] as String?,
            contentSearchActive = SearchQueryParser.parse(values[0] as String)
                .contentTerms.isNotEmpty(),
            rankFrequentFirst = values[7] as Boolean
        ).let { state ->
            state.copy(
                searched = state.query.isNotBlank() || state.filters != SearchFilters() ||
                        state.tokens.isNotEmpty()
            )
        }
    }

    val uiState: StateFlow<SearchUiState> = combine(base, selection) { state, selected ->
        // Results change as the query does, so a selection cannot outlive them.
        state.copy(selection = selected.intersect(state.results.map { it.id }.toSet()))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    init {
        viewModelScope.launch {
            scopeFolderName.value = route.folderId?.let { fileRepository.getFolder(it)?.name }
        }
    }

    private fun specFor(input: Inputs): FileQuerySpec {
        val parsed = input.parsed
        val chipFilters = input.filterValues
        return FileQuerySpec(
            folderId = if (input.scope == SearchScope.EVERYWHERE) null else route.folderId,
            filterByFolder = input.scope != SearchScope.EVERYWHERE,
            includeSubfolders = input.scope == SearchScope.FOLDER_TREE,
            // The this-folder scope fuzzy-matches names in memory instead.
            nameQuery = if (input.scope == SearchScope.FOLDER) null
            else parsed.text.ifBlank { null },
            categories = parsed.category?.let { listOf(it) }
                ?: chipFilters.category?.let { listOf(it) }
                ?: emptyList(),
            extension = parsed.extension,
            minSizeBytes = parsed.minSizeBytes
                ?: chipFilters.minSizeMb?.let { it.toLong() * 1024 * 1024 },
            maxSizeBytes = parsed.maxSizeBytes,
            modifiedAfter = parsed.modifiedAfter,
            modifiedBefore = parsed.modifiedBefore,
            backedUpOnly = chipFilters.backedUpOnly,
            notBackedUpOnly = chipFilters.notBackedUpOnly,
            showArchived = true,
            sortField = chipFilters.sortField,
            sortDirection = chipFilters.sortDirection
        )
    }

    private suspend fun postProcess(
        files: List<DriveFile>,
        input: Inputs
    ): List<DriveFile> {
        var result = files
        val parsed = input.parsed
        if (input.scope == SearchScope.FOLDER && parsed.text.isNotBlank()) {
            result = result
                .map { file -> file to FuzzyMatcher.score(parsed.text, file.name) }
                .filter { (_, score) -> score > 0 }
                .sortedByDescending { (_, score) -> score }
                .map { (file, _) -> file }
        }
        parsed.fileName?.let { wanted ->
            result = result.filter { it.name.contains(wanted, ignoreCase = true) }
        }
        if (parsed.contentTerms.isNotEmpty()) {
            result = withContext(Dispatchers.IO) {
                result.filter { LocalContentSearch.matches(it, parsed.contentTerms) }
            }
        }
        if (input.rankFrequentFirst && input.scope != SearchScope.FOLDER &&
            parsed.text.isNotBlank()
        ) {
            // Stable sort: equally-opened files keep the catalogue's own order.
            // Only for typed searches: category browsing (Videos
            // 648, Archives) must keep catalogue order, or
            // opening a file bumps its openCount and the list
            // reorders under the returning user (live-test F8).
            result = result.sortedByDescending { it.openCount }
        }
        // No 500 cap (live-test F4): Videos count said 648 while
        // the list stopped at 500 and 148 were unreachable. The
        // lazy list renders the full result set.
        return result
    }

    fun toggleSelection(id: String) = selection.update { current ->
        if (id in current) current - id else current + id
    }

    fun clearSelection() {
        rangeBase = null
        selection.update { emptySet() }
    }

    fun selectAll() {
        selection.value = uiState.value.results.map { it.id }.toSet()
    }

    /** Folder path for a result row's location line (parity item 40). */
    suspend fun folderPath(folderId: String): String? =
        fileRepository.folderPathOrNull(folderId)

    fun downloadSelected() {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch {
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
        val ids = selection.value.toList()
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

    fun favoriteSelected(favorite: Boolean = true) {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            fileRepository.setFilesFavorite(ids, favorite)
            _messages.tryEmit(
                UiText.Resource(
                    if (favorite) Res.string.files_favorite_added
                    else Res.string.files_favorite_removed,
                    ids.size
                )
            )
        }
    }

    private val _shareRequests = MutableSharedFlow<ShareRequest>(extraBufferCapacity = 2)
    val shareRequests = _shareRequests.asSharedFlow()

    suspend fun linksForSelection():
        com.drdisagree.teledrive.presentation.files.LinkPlan {
        val ids = selection.value.toList()
        if (ids.isEmpty()) {
            return com.drdisagree.teledrive.presentation.files.LinkPlan(
                emptyList(), emptyList()
            )
        }
        return com.drdisagree.teledrive.presentation.files.planLinks(
            fileRepository.getFiles(ids)
        )
    }

    fun notifyLinksCopied(
        plan: com.drdisagree.teledrive.presentation.files.LinkPlan
    ) {
        _messages.tryEmit(
            UiText.Plain(
                when {
                    plan.isEmpty -> "No link yet for the selected files"
                    plan.leftOutNames.isEmpty() ->
                        if (plan.links.size == 1) "Link copied"
                        else plan.links.size.toString() + " links copied"
                    else -> plan.links.size.toString() + " links copied, " +
                        plan.leftOutNames.size + " left out (no link yet)"
                }
            )
        )
    }

    /**
     * Share ALWAYS copies the link (his rule, slice 3): every file
     * that has one, local copy or not; left-outs are only files
     * with no link yet. Copying local files is [copyFilesSelected].
     */
    fun shareSelected() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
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
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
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

    fun shelfSelected() {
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

    fun setSelectedAvailableOffline(available: Boolean) {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch { makeAvailableOffline(ids, available = available) }
    }

    fun trashSelected() {
        val ids = selection.value.toList()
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
                withContext(NonCancellable) { trashRepository.moveFilesToTrash(ids) }
                true
            } ?: false
            if (trashed) trashHistory.recordTrashed(ids)
        }
    }

    // -- The behaviours every destination shares (wholeness gate) ------
    private val trashHistory = TrashUndoHistory(trashRepository)
    private var rangeBase: Set<String>? = null

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages = _messages

    fun undo() {
        viewModelScope.launch { trashHistory.undo() }
    }

    fun redo() {
        viewModelScope.launch { trashHistory.redo() }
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
        rangeBase = selection.value
        bandMode = mode
    }

    fun extendRangeSelection(ids: List<String>) {
        val base = rangeBase ?: return
        selection.update {
            com.drdisagree.teledrive.presentation.components.combineBandSelection(
                base, ids.toSet(), bandMode
            )
        }
    }

    fun invertSelection() {
        val all = uiState.value.results.map { it.id }.toSet()
        selection.update {
            com.drdisagree.teledrive.presentation.components.invertSelection(it, all)
        }
    }

    fun endRangeSelection() {
        rangeBase = null
    }

    fun cutSelected() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        clipboard.cut(CutItems(ids, emptyList()))
        _messages.tryEmit(UiText.Resource(Res.string.files_cut_count, ids.size))
    }

    fun copySelected() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clipboard.copy(CutItems(ids, emptyList()))
        _messages.tryEmit(UiText.Resource(Res.string.files_copied_count, ids.size))
    }

    /** Right-click: select just this item for the context actions, unless already selected. */
    fun selectForContext(id: String) {
        if (id !in selection.value) selection.value = setOf(id)
    }

    private val _renameTarget = MutableStateFlow<DriveFile?>(null)
    val renameTarget: StateFlow<DriveFile?> = _renameTarget.asStateFlow()

    fun requestRename(id: String) {
        viewModelScope.launch { _renameTarget.value = fileRepository.getFile(id) }
    }

    fun dismissRename() {
        _renameTarget.value = null
    }

    fun confirmRename(newName: String) {
        val target = _renameTarget.value ?: return
        _renameTarget.value = null
        clearSelection()
        viewModelScope.launch { fileRepository.renameFile(target.id, newName) }
    }

    fun setQuery(value: String) {
        query.update { value }
        if (route.folderId == null) {
            viewModelScope.launch {
                settingsRepository.update {
                    it.copy(
                        searchMemory = com.drdisagree.teledrive.domain.model
                            .SearchMemory(value, 0).encode()
                    )
                }
            }
        }
    }

    /** Removes one parsed filter token from the query text (the token chip's close action). */
    fun removeToken(raw: String) {
        val current = query.value
        val index = current.indexOf(raw)
        if (index < 0) return
        query.update {
            current.removeRange(index, index + raw.length)
                .replace(WHITESPACE_RUN, " ")
                .trim()
        }
    }

    fun setScope(value: SearchScope) = scope.update { value }

    fun setRankFrequentFirst(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(searchRankFrequentFirst = enabled) }
        }
    }

    fun clearOpenHistory() {
        viewModelScope.launch { fileRepository.resetOpenHistory() }
    }

    fun setCategory(category: FileCategory?) = filters.update { it.copy(category = category) }

    fun setBackedUpOnly(value: Boolean) = filters.update {
        it.copy(backedUpOnly = value, notBackedUpOnly = if (value) false else it.notBackedUpOnly)
    }

    fun setNotBackedUpOnly(value: Boolean) = filters.update {
        it.copy(notBackedUpOnly = value, backedUpOnly = if (value) false else it.backedUpOnly)
    }

    fun setSort(field: FileSortField, direction: SortDirection) = filters.update {
        it.copy(sortField = field, sortDirection = direction)
    }

    private companion object {
        val WHITESPACE_RUN = Regex("\\s+")
    }
}
