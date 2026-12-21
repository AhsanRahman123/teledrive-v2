package com.drdisagree.teledrive.presentation.search

import kotlinx.coroutines.launch
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.presentation.common.rememberFolderLocation
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.components.ActionMenu
import com.drdisagree.teledrive.presentation.components.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.FileListItem
import com.drdisagree.teledrive.presentation.components.FolderRow
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.RenameDialog
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.onDesktopContextClickAt
import com.drdisagree.teledrive.presentation.components.CursorAnchoredActionMenu
import com.drdisagree.teledrive.presentation.components.rememberContextMenuAnchor
import com.drdisagree.teledrive.presentation.components.PaneAction
import com.drdisagree.teledrive.presentation.components.PaneBar
import com.drdisagree.teledrive.presentation.components.PublishShellStatus
import com.drdisagree.teledrive.presentation.components.ShellStatus
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll
import androidx.compose.runtime.SideEffect
import com.drdisagree.teledrive.presentation.components.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.MenuAction
import com.drdisagree.teledrive.presentation.components.SelectionPropertiesSheet
import com.drdisagree.teledrive.presentation.components.label
import com.drdisagree.teledrive.presentation.components.liftedTopAppBarColors
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.rememberToolbarLift
import com.drdisagree.teledrive.presentation.components.skeleton.CollectionSkeleton
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.presentation.preview.rememberDirectLookPreview
import com.drdisagree.teledrive.resources.files_compress_zip
import com.drdisagree.teledrive.resources.files_copy_files
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.app_backed_up
import com.drdisagree.teledrive.resources.app_no_results
import com.drdisagree.teledrive.resources.app_not_backed_up
import com.drdisagree.teledrive.resources.app_nothing_matches_search
import com.drdisagree.teledrive.resources.app_search_drive
import com.drdisagree.teledrive.resources.app_search_files
import com.drdisagree.teledrive.resources.app_search_name_filter_type
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.common_add_favorites
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_clear
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.properties_title
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.preview_share_chooser_title
import com.drdisagree.teledrive.resources.preview_remove_favorites
import com.drdisagree.teledrive.resources.files_add_to_shelf
import com.drdisagree.teledrive.resources.common_share
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Share
import com.drdisagree.teledrive.resources.common_make_available_offline
import com.drdisagree.teledrive.resources.common_confirm_trash_count_title
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.common_rename_file
import com.drdisagree.teledrive.resources.common_restore_trash_emptied
import com.drdisagree.teledrive.resources.common_remove_from_offline
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.files_invert_selection
import com.drdisagree.teledrive.resources.files_sort_ascending
import com.drdisagree.teledrive.resources.files_sort_name
import com.drdisagree.teledrive.resources.files_sort_date_modified
import com.drdisagree.teledrive.resources.files_sort_descending
import com.drdisagree.teledrive.resources.files_sort_size
import com.drdisagree.teledrive.resources.search_clear_frequent
import com.drdisagree.teledrive.resources.search_sort
import com.drdisagree.teledrive.resources.search_content_local_note
import com.drdisagree.teledrive.resources.search_open_folder
import com.drdisagree.teledrive.resources.search_rank_frequent_first
import com.drdisagree.teledrive.resources.search_scope_everywhere
import com.drdisagree.teledrive.resources.search_scope_folder_tree
import com.drdisagree.teledrive.resources.search_scope_this_folder
import com.drdisagree.teledrive.resources.search_section_files
import com.drdisagree.teledrive.resources.search_section_folders
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenFolder: (String, String?) -> Unit,
    viewModel: SearchViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val lifted by rememberToolbarLift(listState)
    val contextMenuAnchor = rememberContextMenuAnchor()
    var selectionMenuActions by remember {
        mutableStateOf<List<com.drdisagree.teledrive.presentation.components.MenuAction>>(
            emptyList()
        )
    }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSearchMenu by remember { mutableStateOf(false) }
    var confirmTrash by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val renameTarget by viewModel.renameTarget.collectAsStateWithLifecycle()
    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    val clipboardManager = LocalClipboardManager.current
    val fileSharer = LocalFileSharer.current
    val shareChooserTitle = stringResource(Res.string.preview_share_chooser_title)
    LaunchedEffect(Unit) {
        viewModel.shareRequests.collect { request ->
            val result = if (request.text != null) {
                clipboardManager.setText(AnnotatedString(request.text))
                com.drdisagree.teledrive.presentation.platform
                    .FileShareResult.Copied(1)
            } else {
                fileSharer.share(request.paths, request.mimeType, shareChooserTitle)
            }
            request.onResult?.invoke(result)
        }
    }

    if (confirmTrash) {
        ConfirmDialog(
            title = stringResource(
                Res.string.common_confirm_trash_count_title,
                state.selection.size
            ),
            message = stringResource(Res.string.common_restore_trash_emptied),
            confirmLabel = stringResource(Res.string.common_move_trash),
            destructive = true,
            onConfirm = {
                confirmTrash = false
                viewModel.trashSelected()
            },
            onDismiss = { confirmTrash = false }
        )
    }
    renameTarget?.let { file ->
        RenameDialog(
            title = stringResource(Res.string.common_rename_file),
            initialValue = file.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = viewModel::confirmRename,
            onDismiss = viewModel::dismissRename
        )
    }

    val propertiesOpen by viewModel.propertiesOpen.collectAsStateWithLifecycle()
    val selectionProperties by viewModel.selectionProperties.collectAsStateWithLifecycle()
    if (propertiesOpen) {
        SelectionPropertiesSheet(
            properties = selectionProperties,
            onDismiss = viewModel::dismissProperties
        )
    }

    AppBackHandler(enabled = state.selectionMode) { viewModel.clearSelection() }

    val folderStart = if (state.folders.isNotEmpty()) 1 else 0
    val fileStart = if (state.folders.isNotEmpty()) {
        folderStart + state.folders.size + if (state.results.isNotEmpty()) 1 else 0
    } else {
        0
    }
    val fileIdAt: (Int) -> String? = { index -> state.results.getOrNull(index - fileStart)?.id }
    val keyboard = rememberKeyboardCollection(listState) { index ->
        index >= fileStart || index in folderStart until folderStart + state.folders.size
    }
    val toggleAt: (Int) -> Unit = { index ->
        fileIdAt(index)?.let(viewModel::toggleSelection)
    }
    val selectionAnchor = rememberSelectionAnchor()
    val selectRange: (IntRange) -> Unit = { range ->
        viewModel.startRangeSelection()
        viewModel.extendRangeSelection(range.mapNotNull(fileIdAt))
        viewModel.endRangeSelection()
    }
    val dragSelect = rememberDragSelect(
        listState = listState,
        onStart = viewModel::startRangeSelection,
        onRange = { range -> viewModel.extendRangeSelection(range.mapNotNull(fileIdAt)) },
        onEnd = viewModel::endRangeSelection,
        selectionMode = state.selectionMode,
        isItem = { index -> fileIdAt(index) != null },
        onBandStart = viewModel::startBandSelection,
        onBandHits = { hits -> viewModel.extendRangeSelection(hits.mapNotNull(fileIdAt)) },
        onBandEnd = viewModel::endRangeSelection,
        onEmptyClick = viewModel::clearSelection
    )
    val previewAt = rememberDirectLookPreview(
        fileAt = { index -> state.results.getOrNull(index - fileStart) },
        sortField = state.filters.sortField,
        sortDirection = state.filters.sortDirection,
        onOpenFull = { file ->
            onOpenFile(
                file.id,
                PreviewSequence(fileIds = state.results.map { it.id })
            )
        },
        onClosed = { keyboard.refocusCurrent() },
        toggleAt = toggleAt,
        sequence = { PreviewSequence(fileIds = state.results.map { it.id }) }
    )
    val shortcuts = CollectionShortcuts(
        onToggleSelect = toggleAt,
        onPreview = previewAt,
        onSelectAll = viewModel::selectAll,
        onDelete = { index ->
            if (!state.selectionMode) toggleAt(index)
            if (state.selectionMode || fileIdAt(index) != null) confirmTrash = true
        },
        onRename = { index -> fileIdAt(index)?.let(viewModel::requestRename) },
        onCut = { index ->
            if (!state.selectionMode) toggleAt(index)
            viewModel.cutSelected()
        },
        onCopy = { index ->
            if (!state.selectionMode) toggleAt(index)
            viewModel.copySelected()
        },
        onUndo = viewModel::undo,
        onRedo = viewModel::redo,
        onBack = onBack,
        onClear = if (state.selectionMode) viewModel::clearSelection else null,
        onExtendSelection = { range, reset ->
            if (reset) viewModel.startRangeSelection()
            viewModel.extendRangeSelection(range.mapNotNull(fileIdAt))
        }
    )

    Scaffold(
        snackbarHost = { com.drdisagree.teledrive.presentation.components.BottomBarSnackbarHost(snackbarHostState) },
        topBar = {
            if (state.selectionMode) {
                SearchSelectionBar(
                    state = state,
                    viewModel = viewModel,
                    onOpenFolder = onOpenFolder,
                    onTrash = { confirmTrash = true },
                    onActions = { selectionMenuActions = it }
                )
            } else {
                TopAppBar(
                    colors = liftedTopAppBarColors(lifted),
                    title = {
                        com.drdisagree.teledrive.presentation
                            .components.AppSearchField(
                            value = state.query,
                            onValueChange = viewModel::setQuery,
                            placeholder = stringResource(
                                Res.string.app_search_files
                            ),
                            modifier = Modifier.fillMaxWidth()
                                .padding(end = 64.dp),
                            trailingIcon = {
                                if (state.query.isNotEmpty()) {
                                    TooltipIconButton(
                                        tooltip = stringResource(Res.string.common_clear),
                                        onClick = { viewModel.setQuery("") }) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = stringResource(Res.string.common_clear)
                                        )
                                    }
                                }
                            }
                        )
                    },
                    navigationIcon = {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.common_back),
                            onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.common_back)
                            )
                        }
                    },
                    actions = {
                        Box {
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.search_sort),
                                onClick = { showSortMenu = true }) {
                                Icon(
                                    Icons.Filled.Sort,
                                    contentDescription = stringResource(Res.string.search_sort)
                                )
                            }
                            ActionMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                actions = listOf(
                                    MenuAction(
                                        label = stringResource(Res.string.files_sort_name),
                                        icon = Icons.Filled.Sort
                                    ) {
                                        viewModel.setSort(
                                            FileSortField.NAME,
                                            state.filters.sortDirection
                                        )
                                    },
                                    MenuAction(
                                        label = stringResource(Res.string.files_sort_date_modified),
                                        icon = Icons.Filled.Sort
                                    ) {
                                        viewModel.setSort(
                                            FileSortField.DATE_MODIFIED,
                                            state.filters.sortDirection
                                        )
                                    },
                                    MenuAction(
                                        label = stringResource(Res.string.files_sort_size),
                                        icon = Icons.Filled.Sort
                                    ) {
                                        viewModel.setSort(
                                            FileSortField.SIZE,
                                            state.filters.sortDirection
                                        )
                                    },
                                    MenuAction(
                                        label = stringResource(
                                            if (state.filters.sortDirection ==
                                                SortDirection.DESCENDING
                                            ) {
                                                Res.string.files_sort_ascending
                                            } else {
                                                Res.string.files_sort_descending
                                            }
                                        ),
                                        icon = Icons.Filled.Sort
                                    ) {
                                        viewModel.setSort(
                                            state.filters.sortField,
                                            if (state.filters.sortDirection ==
                                                SortDirection.DESCENDING
                                            ) {
                                                SortDirection.ASCENDING
                                            } else {
                                                SortDirection.DESCENDING
                                            }
                                        )
                                    }
                                )
                            )
                        }
                        Box {
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.common_actions),
                                onClick = { showSearchMenu = true }) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = stringResource(Res.string.common_actions)
                                )
                            }
                            ActionMenu(
                                expanded = showSearchMenu,
                                onDismissRequest = { showSearchMenu = false },
                                actions = listOf(
                                    MenuAction(
                                        label = stringResource(Res.string.search_rank_frequent_first) +
                                                if (state.rankFrequentFirst) " ✓" else "",
                                        icon = Icons.Filled.History
                                    ) { viewModel.setRankFrequentFirst(!state.rankFrequentFirst) },
                                    MenuAction(
                                        label = stringResource(Res.string.search_clear_frequent),
                                        icon = Icons.Filled.DeleteOutline
                                    ) { viewModel.clearOpenHistory() }
                                )
                            )
                        }
                    }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.filters.backedUpOnly,
                    onClick = { viewModel.setBackedUpOnly(!state.filters.backedUpOnly) },
                    label = { Text(stringResource(Res.string.app_backed_up)) }
                )
                FilterChip(
                    selected = state.filters.notBackedUpOnly,
                    onClick = { viewModel.setNotBackedUpOnly(!state.filters.notBackedUpOnly) },
                    label = { Text(stringResource(Res.string.app_not_backed_up)) }
                )
                FileCategory.entries.filter { it != FileCategory.OTHER }.forEach { category ->
                    FilterChip(
                        selected = state.filters.category == category,
                        onClick = {
                            viewModel.setCategory(
                                if (state.filters.category == category) null else category
                            )
                        },
                        label = { Text(category.label()) }
                    )
                }
            }

            if (state.scopeFolderId != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.scope == SearchScope.EVERYWHERE,
                        onClick = { viewModel.setScope(SearchScope.EVERYWHERE) },
                        label = { Text(stringResource(Res.string.search_scope_everywhere)) }
                    )
                    FilterChip(
                        selected = state.scope == SearchScope.FOLDER,
                        onClick = { viewModel.setScope(SearchScope.FOLDER) },
                        label = {
                            Text(
                                state.scopeFolderName?.let {
                                    "${stringResource(Res.string.search_scope_this_folder)}: $it"
                                } ?: stringResource(Res.string.search_scope_this_folder)
                            )
                        }
                    )
                    FilterChip(
                        selected = state.scope == SearchScope.FOLDER_TREE,
                        onClick = { viewModel.setScope(SearchScope.FOLDER_TREE) },
                        label = { Text(stringResource(Res.string.search_scope_folder_tree)) }
                    )
                }
            }

            if (state.tokens.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.tokens.forEach { token ->
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.removeToken(token.raw) },
                            label = { Text(token.label) },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(Res.string.common_clear)
                                )
                            }
                        )
                    }
                }
            }

            if (state.contentSearchActive) {
                Text(
                    text = stringResource(Res.string.search_content_local_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }

            when {
                state.searching -> CollectionSkeleton(
                    columns = 1,
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 12.dp,
                        bottom = 12.dp + padding.calculateBottomPadding()
                    )
                )
                !state.searched -> EmptyState(
                    icon = Icons.Outlined.Search,
                    title = stringResource(Res.string.app_search_drive),
                    description = stringResource(Res.string.app_search_name_filter_type)
                )

                state.results.isEmpty() && state.folders.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.Search,
                    title = stringResource(Res.string.app_no_results),
                    description = stringResource(Res.string.app_nothing_matches_search)
                )

                else -> DesktopVerticalScrollContainer(
                    state = listState,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .keyboardCollection(
                            keyboard,
                            fileStart + state.results.size,
                            shortcuts
                        )
                        .middleMouseAutoscroll(listState)
                        .then(dragSelect),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 12.dp,
                        bottom = 12.dp + padding.calculateBottomPadding()
                    )
                ) {
                    if (state.folders.isNotEmpty()) {
                        item(key = "folders_header") {
                            SearchSectionHeader(
                                title = stringResource(Res.string.search_section_folders),
                                modifier = Modifier
                            )
                        }
                        itemsIndexed(state.folders, key = { _, it -> "folder_${it.id}" }) { index, folder ->
                            FolderRow(
                                folder = folder,
                                pillNumber = index + 1,
                                onClick = { onOpenFolder(folder.id, null) },
                                modifier = Modifier
                                    .keyboardCollectionItem(keyboard, folderStart + index, index)

                            )
                        }
                        if (state.results.isNotEmpty()) {
                            item(key = "files_header") {
                                SearchSectionHeader(
                                    title = stringResource(Res.string.search_section_files),
                                    modifier = Modifier
                                )
                            }
                        }
                    }
                    itemsIndexed(state.results, key = { _, it -> it.id }) { index, file ->
                        FileListItem(
                            file = file,
                            pillNumber = state.folders.size + index + 1,
                            selected = file.id in state.selection,
                            selectionMode = state.selectionMode,
                            location = rememberFolderLocation(file.folderId, viewModel::folderPath),
                            onClick = {
                                if (state.selectionMode) {
                                    viewModel.toggleSelection(file.id)
                                } else {
                                    onOpenFile(
                                        file.id,
                                        PreviewSequence(fileIds = state.results.map { it.id })
                                    )
                                }
                            },
                            onLongClick = { viewModel.toggleSelection(file.id) },
                            onToggleSelection = { viewModel.toggleSelection(file.id) },
                            modifier = Modifier
                                .keyboardCollectionItem(
                                    keyboard,
                                    fileStart + index,
                                    state.folders.size + index
                                )

                                .selectionClick(
                                    onToggle = {
                                        selectionAnchor.toggle(fileStart + index, toggleAt)
                                    },
                                    onRange = {
                                        selectionAnchor.range(
                                            fileStart + index, toggleAt, selectRange
                                        )
                                    }
                                )
                                .onDesktopContextClickAt { offset ->
                                    viewModel.selectForContext(file.id)
                                    contextMenuAnchor.openAt(offset)
                                }
                        )
                    }
                }
                }
            }
            CursorAnchoredActionMenu(
                anchor = contextMenuAnchor,
                actions = selectionMenuActions
            )
            PublishShellStatus(
                owner = "search",
                status = {
                    ShellStatus(
                        itemCount = state.folders.size + state.results.size,
                        selectedCount = state.selection.size,
                        selectedBytes = state.capabilities.selectedBytes
                    )
                }
            )
        }
    }
}

@Composable
private fun SearchSelectionBar(
    state: SearchUiState,
    viewModel: SearchViewModel,
    onOpenFolder: (String, String?) -> Unit,
    onTrash: () -> Unit,
    onActions: (List<MenuAction>) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val selectedFile = state.selectedFiles.singleOrNull()
    val folderId = selectedFile?.folderId
    val actions = buildList {
        if (folderId != null && selectedFile?.isArchived != true) {
            add(
                MenuAction(
                    label = stringResource(Res.string.search_open_folder),
                    icon = Icons.Filled.FolderOpen
                ) {
                    viewModel.clearSelection()
                    onOpenFolder(folderId, selectedFile?.id)
                }
            )
        }
        add(
            MenuAction(
                label = if (state.selection.size == 1) "Copy link" else "Copy links",
                icon = Icons.Filled.Link
            ) {
                scope.launch {
                    val plan = viewModel.linksForSelection()
                    if (!plan.isEmpty) {
                        clipboardManager.setText(AnnotatedString(plan.text))
                    }
                    viewModel.notifyLinksCopied(plan)
                }
            }
        )
        add(
            MenuAction(
                label = stringResource(Res.string.common_share),
                icon = Icons.Filled.Share
            ) { viewModel.shareSelected() }
        )
        // Copy files: local copies, separate from Share.
        add(
            MenuAction(
                label = stringResource(Res.string.files_copy_files),
                icon = Icons.Filled.ContentCopy
            ) { viewModel.copyFilesSelected() }
        )
        add(
            MenuAction(
                label = stringResource(Res.string.common_download),
                icon = Icons.Filled.Download
            ) { viewModel.downloadSelected() }
        )
        add(
            MenuAction(
                label = stringResource(Res.string.files_compress_zip),
                icon = Icons.Filled.Archive
            ) { viewModel.compressSelectedToZip() }
        )
        add(
            MenuAction(
                label = stringResource(
                    if (state.allSelectedFavorite) {
                        Res.string.preview_remove_favorites
                    } else {
                        Res.string.common_add_favorites
                    }
                ),
                icon = if (state.allSelectedFavorite) {
                    Icons.Filled.Star
                } else {
                    Icons.Filled.StarOutline
                }
            ) { viewModel.favoriteSelected(!state.allSelectedFavorite) }
        )
        add(
            MenuAction(
                label = stringResource(Res.string.files_add_to_shelf),
                icon = Icons.Filled.BookmarkAdd
            ) { viewModel.shelfSelected() }
        )
        add(
            MenuAction(
                label = stringResource(
                    if (state.allSelectedAvailableOffline) {
                        Res.string.common_remove_from_offline
                    } else {
                        Res.string.common_make_available_offline
                    }
                ),
                icon = Icons.Filled.OfflinePin
            ) { viewModel.setSelectedAvailableOffline(!state.allSelectedAvailableOffline) }
        )
        add(
            MenuAction(
                label = stringResource(Res.string.properties_title),
                icon = Icons.Outlined.Info
            ) { viewModel.showSelectionProperties() }
        )
        add(
            MenuAction(
                label = stringResource(Res.string.common_move_trash),
                icon = Icons.Filled.DeleteOutline
            ) { onTrash() }
        )
    }
    SideEffect { onActions(actions) }
    PaneBar(
        title = com.drdisagree.teledrive.presentation.components
            .selectionHeaderText(
                com.drdisagree.teledrive.presentation.components
                    .selectionHeaderParts(
                        folderCount = 0,
                        totals = com.drdisagree.teledrive.domain.model
                            .SelectionTotals(
                                fileCount = state.selection.size,
                                totalBytes = state.capabilities.selectedBytes
                            )
                    ),
                selectedItems = state.selection.size
            ),
        navigationIcon = {
            TooltipIconButton(
                tooltip = stringResource(Res.string.common_clear),
                onClick = viewModel::clearSelection
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(Res.string.common_clear)
                )
            }
        },
        actions = listOf(
            PaneAction(
                label = stringResource(Res.string.common_select_all),
                icon = Icons.Filled.SelectAll,
                onClick = viewModel::selectAll
            )
        ),
        extraOverflow = listOf(
            MenuAction(
                label = stringResource(Res.string.files_invert_selection),
                icon = Icons.Filled.SwapHoriz,
                onClick = viewModel::invertSelection
            )
        ) + actions
    )
}

@Composable
private fun SearchSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .padding(start = 4.dp, top = 8.dp, bottom = 6.dp)
            .semantics { heading() }
    )
}
