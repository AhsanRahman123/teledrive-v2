package com.drdisagree.teledrive.presentation.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drdisagree.teledrive.resources.trash_emptying
import com.drdisagree.teledrive.resources.trash_delete_partial
import com.drdisagree.teledrive.resources.trash_deleted_permanently
import com.drdisagree.teledrive.resources.trash_deleting_items
import com.drdisagree.teledrive.resources.trash_restored_partial
import com.drdisagree.teledrive.resources.trash_restored
import com.drdisagree.teledrive.resources.trash_restored_all
import com.drdisagree.teledrive.resources.trash_restoring_items_all
import com.drdisagree.teledrive.resources.trash_restoring_items
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.files_copy_files_none
import com.drdisagree.teledrive.resources.files_copy_files_partial
import com.drdisagree.teledrive.resources.files_share_copied_count
import com.drdisagree.teledrive.resources.message_trash_emptied
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.TrashItem
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.toUiText
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TrashViewModel(
    private val trashRepository: TrashRepository,
    private val settingsRepository: SettingsRepository,
    private val fileRepository: FileRepository
) : ViewModel() {

    private val selection = MutableStateFlow<Set<String>>(emptySet())
    private val working = MutableStateFlow<UiText?>(null)
    private val expanded = MutableStateFlow<Set<String>>(emptySet())
    private val cache = MutableStateFlow(TrashTreeCache())
    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(
        FileSortField.DATE_MODIFIED to SortDirection.DESCENDING
    )
    private var rangeBase: Set<String>? = null

    fun setSort(field: FileSortField, direction: SortDirection) {
        sort.value = field to direction
    }

    fun setQuery(value: String) {
        query.value = value
    }

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    // One shared subscription (2026-12-24 section CPU report §4): this
    // cold flow was collected three times per entry (uiState + both
    // selection flows), running both DAO queries and the child-count
    // lookup three times. shareIn + mapLatest: one run, stale runs
    // cancelled instead of queueing behind a newer emission.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val trashTree = trashRepository.observeTrash().mapLatest { items ->
        val folderIds = items.filterIsInstance<TrashItem.Folder>().map { it.folder.id }
        items to trashRepository.trashedChildCounts(folderIds)
    }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    val uiState: StateFlow<TrashUiState> = combine(
        trashTree,
        combine(selection, working) { selected, busy -> selected to busy },
        settingsRepository.preferences,
        expanded,
        cache,
        combine(query, sort) { text, order -> text to order }
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val tree = values[0] as Pair<List<TrashItem>, Map<String, Int>>
        @Suppress("UNCHECKED_CAST")
        val selectionAndWork = values[1] as Pair<Set<String>, UiText?>
        val prefs = values[2] as UserPreferences
        @Suppress("UNCHECKED_CAST")
        val expandedIds = values[3] as Set<String>
        val loaded = values[4] as TrashTreeCache
        @Suppress("UNCHECKED_CAST")
        val queryAndSort = values[5] as Pair<String, Pair<FileSortField, SortDirection>>
        val searchText = queryAndSort.first
        val (sortField, sortDirection) = queryAndSort.second
        val (selected, busy) = selectionAndWork
        val (items, rootCounts) = tree
        val childMap = loaded.children
        val childCounts = rootCounts + loaded.counts
        // The trash's own search (spec Part 10.1) filters top-level items
        // by their name or by the folder they were deleted from; expanded
        // children ride along with a matching parent.
        val visible = if (searchText.isBlank()) {
            items
        } else {
            items.filter { item ->
                item.name.contains(searchText, ignoreCase = true) ||
                        item.originalFolderName?.contains(searchText, ignoreCase = true) == true
            }
        }
        val sorted = visible.sortedWith(trashComparator(sortField, sortDirection))
        TrashUiState(
            items = items,
            rows = flatten(sorted, expandedIds, childMap, childCounts, depth = 0),
            sortField = sortField,
            sortDirection = sortDirection,
            selection = selected,
            working = busy,
            autoClearDays = prefs.trashAutoClearDays,
            loading = false,
            query = searchText
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrashUiState())

    /**
     * Live trash selection totals (guardian F2): distinct trashed
     * files covered, trashed folder trees included, for the
     * selection bar's total size — same behaviour as Files,
     * Gallery, Search and Collection. The mixed selection set is
     * partitioned against every known trash item (top level plus
     * expanded children), so nested selections count too.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val selectionPartition = combine(
        selection, trashTree, cache
    ) { selected, tree, loaded ->
        partitionTrashSelection(
            selected,
            tree.first + loaded.children.values.flatten()
        )
    }.distinctUntilChanged()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectionTotals:
        StateFlow<com.drdisagree.teledrive.domain.model.SelectionTotals> =
        selectionPartition.flatMapLatest { (fileIds, folderIds) ->
            fileRepository.observeTrashedSelectionTotals(fileIds, folderIds)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            com.drdisagree.teledrive.domain.model.SelectionTotals()
        )

    val selectedFolderCount: StateFlow<Int> =
        selectionPartition.map { it.second.size }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), 0
        )

    private val _propertiesOpen = MutableStateFlow(false)
    val propertiesOpen: StateFlow<Boolean> = _propertiesOpen.asStateFlow()

    private val _selectionProperties =
        MutableStateFlow<com.drdisagree.teledrive.domain.model.SelectionProperties?>(null)
    val selectionProperties:
        StateFlow<com.drdisagree.teledrive.domain.model.SelectionProperties?> =
        _selectionProperties.asStateFlow()

    /** Universal Properties for the trash selection (guardian F2). */
    fun showSelectionProperties() {
        val (fileIds, folderIds) = partitionTrashSelection(
            selection.value,
            uiState.value.items + cache.value.children.values.flatten()
        )
        if (fileIds.isEmpty() && folderIds.isEmpty()) return
        _propertiesOpen.value = true
        _selectionProperties.value = null
        viewModelScope.launch {
            _selectionProperties.value = runCatching {
                fileRepository.trashedSelectionProperties(fileIds, folderIds)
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

    fun toggleExpanded(folderId: String) {
        val opening = folderId !in expanded.value
        if (opening) {
            expanded.update { it + folderId }
            if (folderId !in cache.value.children) {
                viewModelScope.launch {
                    val loaded = trashRepository.trashedChildren(folderId)
                    val nestedFolderIds = loaded
                        .filterIsInstance<TrashItem.Folder>()
                        .map { it.folder.id }
                    val nestedCounts = trashRepository.trashedChildCounts(nestedFolderIds)
                    cache.update { current ->
                        current.copy(
                            children = current.children + (folderId to loaded),
                            counts = current.counts + nestedCounts
                        )
                    }
                }
            }
        } else {
            val closing = descendantFolderIds(folderId) + folderId
            expanded.update { it - closing }
        }
    }

    private fun descendantFolderIds(folderId: String): Set<String> {
        val result = mutableSetOf<String>()
        var frontier = listOf(folderId)
        var guard = 0
        while (frontier.isNotEmpty() && guard++ < MAX_TREE_DEPTH) {
            frontier = frontier.flatMap { parent ->
                cache.value.children[parent]
                    .orEmpty()
                    .filterIsInstance<TrashItem.Folder>()
                    .map { it.folder.id }
            }
            result += frontier
        }
        return result
    }

    private fun flatten(
        items: List<TrashItem>,
        expandedIds: Set<String>,
        childMap: Map<String, List<TrashItem>>,
        childCounts: Map<String, Int>,
        depth: Int
    ): List<TrashRow> = items.flatMap { item ->
        val loaded = childMap[item.id]
        val hasChildren = when {
            loaded != null -> loaded.isNotEmpty()
            item is TrashItem.Folder -> (childCounts[item.id] ?: 0) > 0
            else -> false
        }
        val isOpen = hasChildren && item.id in expandedIds
        val row = TrashRow(
            item = item,
            depth = depth,
            expandable = hasChildren,
            expanded = isOpen
        )
        if (isOpen) {
            listOf(row) + flatten(
                loaded.orEmpty(),
                expandedIds,
                childMap,
                childCounts,
                depth + 1
            )
        } else {
            listOf(row)
        }
    }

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

    /**
     * Share in Trash copies the link, same as every other surface
     * (slice 3 decision); restore/delete reverse paths unchanged.
     */
    suspend fun sharePlanForSelection():
        com.drdisagree.teledrive.presentation.files.LinkPlan {
        val ids = selection.value.toList()
        if (ids.isEmpty()) {
            return com.drdisagree.teledrive.presentation.files.LinkPlan(
                emptyList(), emptyList()
            )
        }
        return com.drdisagree.teledrive.presentation.files.planShare(
            fileRepository.getFiles(ids)
        )
    }

    /** The separate "Copy files" action: local copies as a file list. */
    suspend fun copyFilesPlanForSelection():
        com.drdisagree.teledrive.presentation.files.CopyFilesPlan {
        val ids = selection.value.toList()
        if (ids.isEmpty()) {
            return com.drdisagree.teledrive.presentation.files.CopyFilesPlan(
                emptyList(), emptyList(), "*/*"
            )
        }
        return com.drdisagree.teledrive.presentation.files.planCopyFiles(
            fileRepository.getFiles(ids)
        )
    }

    fun notifyCopyFiles(
        plan: com.drdisagree.teledrive.presentation.files.CopyFilesPlan,
        result: com.drdisagree.teledrive.presentation.platform
            .FileShareResult =
            com.drdisagree.teledrive.presentation.platform
                .FileShareResult.Empty
    ) {
        if (result is com.drdisagree.teledrive.presentation.platform
                .FileShareResult.Failed
        ) {
            _messages.tryEmit(
                com.drdisagree.teledrive.presentation.common.UiText.Plain(
                    "Couldn't copy files — clipboard unavailable"
                )
            )
            return
        }
        if (plan.isEmpty || result is
            com.drdisagree.teledrive.presentation.platform
                .FileShareResult.Empty
        ) {
            _messages.tryEmit(
                com.drdisagree.teledrive.presentation.common.UiText.Resource(
                    Res.string.files_copy_files_none
                )
            )
            return
        }
        _messages.tryEmit(
            com.drdisagree.teledrive.presentation.common.UiText.Resource(
                Res.string.files_share_copied_count,
                (result as com.drdisagree.teledrive.presentation.platform
                    .FileShareResult.Copied).count
            )
        )
        if (plan.leftOutNames.isNotEmpty()) {
            _messages.tryEmit(
                com.drdisagree.teledrive.presentation.common.UiText.Resource(
                    Res.string.files_copy_files_partial, plan.leftOutNames.size
                )
            )
        }
    }

    fun notifyLinksCopied(
        plan: com.drdisagree.teledrive.presentation.files.LinkPlan
    ) {
        _messages.tryEmit(
            com.drdisagree.teledrive.presentation.common.UiText.Plain(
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

    fun toggleSelection(id: String) = selection.update {
        if (id in it) it - id else it + id
    }

    fun clearSelection() {
        rangeBase = null
        selection.update { emptySet() }
    }

    fun selectAll() = selection.update {
        uiState.value.rows.filter { row -> row.selectable }.map { row -> row.item.id }.toSet()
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
        val all = uiState.value.rows.filter { it.selectable }.map { it.item.id }.toSet()
        selection.update {
            com.drdisagree.teledrive.presentation.components.invertSelection(it, all)
        }
    }

    fun endRangeSelection() {
        rangeBase = null
    }

    private val trashHistory =
        com.drdisagree.teledrive.presentation.files.TrashUndoHistory(trashRepository)

    fun undo() {
        viewModelScope.launch { trashHistory.undo() }
    }

    fun redo() {
        viewModelScope.launch { trashHistory.redo() }
    }

    /** Right-click: select just this item for the context actions, unless already selected. */
    fun selectForContext(id: String) {
        if (id !in selection.value) selection.value = setOf(id)
    }

    fun restoreSelected() {
        val (fileIds, folderIds) = partitionSelection()
        val total = fileIds.size + folderIds.size
        clearSelection()
        trashHistory.recordRestored(fileIds, folderIds)
        viewModelScope.launch {
            working.value = UiText.PluralResource(Res.plurals.trash_restoring_items, total, total)
            var failed = 0
            withContext(NonCancellable) {
                if (fileIds.isNotEmpty() &&
                    trashRepository.restoreFiles(fileIds) is AppResult.Failure
                ) {
                    failed += fileIds.size
                }
                folderIds.forEach { folderId ->
                    if (trashRepository.restoreFolder(folderId) is AppResult.Failure) failed++
                }
            }
            working.value = null
            _messages.tryEmit(
                if (failed == 0) {
                    UiText.Resource(Res.string.trash_restored, total)
                } else {
                    UiText.Resource(Res.string.trash_restored_partial, total - failed, failed)
                }
            )
        }
    }

    /** Live folders for the restore-to picker (the catalogue, not the trash). */
    suspend fun childFolders(parentId: String?): List<DriveFolder> =
        fileRepository.observeFolders(parentId, showHidden = true, showArchived = true)
            .first()

    suspend fun createFolderIn(parentId: String?, name: String): DriveFolder? =
        (fileRepository.createFolder(parentId, name)
            as? AppResult.Success)?.value

    /** Restore the selection into a chosen folder (spec Part 10.1). */
    fun restoreSelectedTo(targetFolderId: String?) {
        val (fileIds, folderIds) = partitionSelection()
        val total = fileIds.size + folderIds.size
        if (total == 0) return
        clearSelection()
        viewModelScope.launch {
            working.value = UiText.PluralResource(Res.plurals.trash_restoring_items, total, total)
            var failed = 0
            withContext(NonCancellable) {
                if (fileIds.isNotEmpty() &&
                    trashRepository.restoreFilesTo(fileIds, targetFolderId) is AppResult.Failure
                ) {
                    failed += fileIds.size
                }
                folderIds.forEach { folderId ->
                    if (trashRepository.restoreFolderTo(folderId, targetFolderId)
                        is AppResult.Failure
                    ) {
                        failed++
                    }
                }
            }
            working.value = null
            _messages.tryEmit(
                if (failed == 0) {
                    UiText.Resource(Res.string.trash_restored, total)
                } else {
                    UiText.Resource(Res.string.trash_restored_partial, total - failed, total)
                }
            )
        }
    }

    fun deleteSelectedForever() {
        val (fileIds, folderIds) = partitionSelection()
        val total = fileIds.size + folderIds.size
        clearSelection()
        viewModelScope.launch {
            working.value = UiText.PluralResource(Res.plurals.trash_deleting_items, total, total)
            var failed = 0
            var lastError: UiText? = null
            withContext(NonCancellable) {
                if (fileIds.isNotEmpty()) {
                    val result = trashRepository.deleteFilesPermanently(fileIds)
                    if (result is AppResult.Failure) {
                        failed += fileIds.size
                        lastError = result.error.toUiText()
                    }
                }
                folderIds.forEach { folderId ->
                    val result = trashRepository.deleteFolderPermanently(folderId)
                    if (result is AppResult.Failure) {
                        failed++
                        lastError = result.error.toUiText()
                    }
                }
            }
            working.value = null
            _messages.tryEmit(
                when {
                    failed == 0 -> UiText.Resource(Res.string.trash_deleted_permanently, total)
                    else -> lastError
                        ?: UiText.Resource(Res.string.trash_delete_partial, failed, total)
                }
            )
        }
    }

    fun restoreAll() {
        clearSelection()
        viewModelScope.launch {
            working.value = UiText.Resource(Res.string.trash_restoring_items_all)
            val result = withContext(NonCancellable) { trashRepository.restoreAll() }
            working.value = null
            _messages.tryEmit(
                when (result) {
                    is AppResult.Success ->
                        UiText.Resource(Res.string.trash_restored_all)

                    is AppResult.Failure -> result.error.toUiText()
                }
            )
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            working.value = UiText.Resource(Res.string.trash_emptying)
            val result = withContext(NonCancellable) { trashRepository.emptyTrash() }
            working.value = null
            when (result) {
                is AppResult.Success -> _messages.tryEmit(UiText.Resource(Res.string.message_trash_emptied))
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    private fun partitionSelection(): Pair<List<String>, List<String>> {
        val selected = selection.value
        val items = uiState.value.items
        val fileIds = items.filterIsInstance<TrashItem.File>()
            .map { it.file.id }
            .filter { it in selected }
        val folderIds = items.filterIsInstance<TrashItem.Folder>()
            .map { it.folder.id }
            .filter { it in selected }
        return fileIds to folderIds
    }

    private companion object {
        const val MAX_TREE_DEPTH = 64
    }
}

/** Top-level trash order; expanded children keep their catalogue order. */
internal fun trashComparator(
    field: FileSortField,
    direction: SortDirection
): Comparator<TrashItem> {
    val base: Comparator<TrashItem> = when (field) {
        FileSortField.NAME -> compareBy { it.name.lowercase() }
        FileSortField.SIZE -> compareBy {
            (it as? TrashItem.File)?.file?.sizeBytes ?: -1L
        }
        FileSortField.TYPE -> compareBy {
            (it as? TrashItem.File)?.file?.mimeType ?: ""
        }
        // Date fields all mean "when it was trashed" here — that is the
        // date a person scanning the trash is looking for.
        else -> compareBy { it.trashedAt }
    }
    return if (direction == SortDirection.DESCENDING) base.reversed() else base
}

/**
 * Split the trash's mixed selection set into file and folder ids
 * against every known item (top level plus expanded children).
 * An id no known item claims is treated as a file id: the trashed
 * queries match it only if a trashed file row carries it, so an
 * unknown id can never invent counts.
 */
internal fun partitionTrashSelection(
    selected: Set<String>,
    knownItems: List<TrashItem>
): Pair<List<String>, List<String>> {
    val knownFolderIds = knownItems.filterIsInstance<TrashItem.Folder>()
        .mapTo(mutableSetOf()) { it.folder.id }
    val folderIds = selected.filter { it in knownFolderIds }
    val fileIds = selected.filter { it !in knownFolderIds }
    return fileIds to folderIds
}
