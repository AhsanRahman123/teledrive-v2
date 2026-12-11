package com.drdisagree.teledrive.presentation.collection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.rememberFolderLocation
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.components.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.components.RegisterWindowSelectAll
import com.drdisagree.teledrive.presentation.components.collectionCommandShortcuts
import com.drdisagree.teledrive.presentation.components.rememberCollectionCommandFocusRequester
import com.drdisagree.teledrive.presentation.common.isInitialLoad
import com.drdisagree.teledrive.presentation.components.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollbar
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.FileGridItem
import com.drdisagree.teledrive.presentation.components.FileListItem
import com.drdisagree.teledrive.presentation.components.FolderGridItem
import com.drdisagree.teledrive.presentation.components.FolderRow
import com.drdisagree.teledrive.presentation.components.SortMenu
import com.drdisagree.teledrive.presentation.components.RenameDialog
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.onDesktopContextClick
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.liftedTopAppBarColors
import com.drdisagree.teledrive.presentation.components.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.rememberToolbarLift
import com.drdisagree.teledrive.presentation.components.skeleton.CollectionSkeleton
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.presentation.preview.rememberDirectLookPreview
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.collection_empty_title
import com.drdisagree.teledrive.resources.collection_offline_download_missing
import com.drdisagree.teledrive.resources.app_search_files
import com.drdisagree.teledrive.resources.collection_remove_from
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.files_copy_link
import kotlinx.coroutines.launch
import com.drdisagree.teledrive.resources.common_select
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_confirm_trash_count_title
import com.drdisagree.teledrive.resources.common_deselect_all
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.common_rename_file
import com.drdisagree.teledrive.resources.files_rename_folder
import com.drdisagree.teledrive.resources.common_restore_trash_emptied
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.files_invert_selection
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.files_sort
import com.drdisagree.teledrive.resources.files_view_grid
import com.drdisagree.teledrive.resources.files_view_list
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer
import com.drdisagree.teledrive.presentation.components.DesktopScrollEdgeControls

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionScreen(
    onBack: () -> Unit,
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenSearch: () -> Unit = {},
    viewModel: CollectionViewModel = koinViewModel()
) {
    val files = viewModel.files.collectAsLazyPagingItems()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val favoriteAliases by viewModel.favoriteAliases.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val folderSelection by viewModel.folderSelection.collectAsStateWithLifecycle()
    val selectionModeEnabled by viewModel.selectionModeEnabled.collectAsStateWithLifecycle()
    val selectionMode = selection.isNotEmpty() || folderSelection.isNotEmpty() ||
        selectionModeEnabled
    val selectionCount = selection.size + folderSelection.size
    val allSelected by viewModel.allSelected.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val missingCount by viewModel.missingCount.collectAsStateWithLifecycle()
    val offline = viewModel.type == CollectionType.AVAILABLE_OFFLINE
    var confirmTrash by remember { mutableStateOf(false) }
    var showSelectionOverflow by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    // Window-level Ctrl+A (see WindowSelectAllRegistry); this surface
    // has no text field in its main window.
    val selectAllRegistration = RegisterWindowSelectAll(
        onToggleSelectAll = { viewModel.toggleSelectAll(); true }
    )
    val commandFocusRequester = rememberCollectionCommandFocusRequester()
    val renameTarget by viewModel.renameTarget.collectAsStateWithLifecycle()

    renameTarget?.let { target ->
        RenameDialog(
            title = stringResource(
                if (target.isFolder) Res.string.files_rename_folder
                else Res.string.common_rename_file
            ),
            initialValue = target.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = viewModel::confirmRename,
            onDismiss = viewModel::dismissRename
        )
    }

    AppBackHandler(enabled = selectionMode) { viewModel.clearSelection() }

    if (confirmTrash) {
        ConfirmDialog(
            title = stringResource(Res.string.common_confirm_trash_count_title, selectionCount),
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

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    var gridView by rememberSaveable { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val previewSequence by viewModel.previewSequence.collectAsStateWithLifecycle()
    val lifted by rememberToolbarLift(listState)

    Scaffold(
        snackbarHost = { BottomBarSnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = liftedTopAppBarColors(lifted),
                title = {
                    Text(
                        text = if (selectionMode) {
                            stringResource(Res.string.common_selection_count, selectionCount)
                        } else {
                            stringResource(viewModel.type.titleRes)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    TooltipIconButton(
                        tooltip = if (selectionMode) stringResource(Res.string.common_clear_selection) else stringResource( Res.string.common_back ),
                        onClick = { if (selectionMode) viewModel.clearSelection() else onBack() }
                    ) {
                        Icon(
                            imageVector = if (selectionMode) {
                                Icons.Filled.Close
                            } else {
                                Icons.AutoMirrored.Filled.ArrowBack
                            },
                            contentDescription = if (selectionMode) stringResource(Res.string.common_clear_selection) else stringResource(
                                Res.string.common_back
                            )
                        )
                    }
                },
                actions = {
                    if (!selectionMode) {
                        TooltipIconButton(
                            tooltip = stringResource( Res.string.app_search_files ),
                            onClick = onOpenSearch) {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = stringResource(
                                    Res.string.app_search_files
                                )
                            )
                        }
                        Box {
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.files_sort),
                                onClick = { showSortMenu = true }) {
                                Icon(
                                    Icons.Filled.Sort,
                                    contentDescription = stringResource(Res.string.files_sort)
                                )
                            }
                            SortMenu(
                                expanded = showSortMenu,
                                current = sort.first,
                                direction = sort.second,
                                onDismiss = { showSortMenu = false },
                                onSelect = { field, direction ->
                                    showSortMenu = false
                                    viewModel.setSort(field, direction)
                                }
                            )
                        }
                        TooltipIconButton(
                            tooltip = stringResource( if (gridView) Res.string.files_view_list else Res.string.files_view_grid ),
                            onClick = { gridView = !gridView }) {
                            Icon(
                                imageVector = if (gridView) {
                                    Icons.Filled.ViewList
                                } else {
                                    Icons.Filled.GridView
                                },
                                contentDescription = stringResource(
                                    if (gridView) Res.string.files_view_list
                                    else Res.string.files_view_grid
                                )
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = !selectionMode && missingCount > 0,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        TooltipIconButton(
                            tooltip = stringResource( Res.string.collection_offline_download_missing ),
                            onClick = viewModel::downloadMissing) {
                            Icon(
                                Icons.Filled.CloudDownload,
                                contentDescription = stringResource(
                                    Res.string.collection_offline_download_missing
                                )
                            )
                        }
                    }
                    if (!selectionMode) {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.common_select),
                            onClick = viewModel::startSelectionMode) {
                            Icon(
                                Icons.Filled.CheckBoxOutlineBlank,
                                contentDescription = stringResource(Res.string.common_select)
                            )
                        }
                    }
                    if (selectionMode) {
                        TooltipIconButton(
                            tooltip = if (allSelected) { stringResource(Res.string.common_deselect_all) } else { stringResource(Res.string.common_select_all) },
                            onClick = {
                                if (allSelected) viewModel.clearSelection() else viewModel.selectAll()
                            }
                        ) {
                            Icon(
                                imageVector = if (allSelected) {
                                    Icons.Filled.Deselect
                                } else {
                                    Icons.Filled.SelectAll
                                },
                                contentDescription = if (allSelected) {
                                    stringResource(Res.string.common_deselect_all)
                                } else {
                                    stringResource(Res.string.common_select_all)
                                }
                            )
                        }
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.files_invert_selection),
                            onClick = viewModel::invertSelection
                        ) {
                            Icon(
                                Icons.Filled.SwapHoriz,
                                contentDescription = stringResource(
                                    Res.string.files_invert_selection
                                )
                            )
                        }
                        if (selectionCount > 0) {
                            if (viewModel.type.category == null) TooltipIconButton(
                                                                     tooltip = stringResource( Res.string.collection_remove_from, stringResource(viewModel.type.titleRes) ),
                                onClick = viewModel::removeFromCollection
                            ) {
                                Icon(
                                    Icons.Filled.RemoveCircleOutline,
                                    contentDescription = stringResource(
                                        Res.string.collection_remove_from,
                                        stringResource(viewModel.type.titleRes)
                                    )
                                )
                            }
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.common_move_trash),
                                onClick = { confirmTrash = true }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = stringResource(Res.string.common_move_trash)
                                )
                            }
                        }
                        if (selectionCount > 0) {
                            Box {
                                TooltipIconButton(
                                    tooltip = stringResource( Res.string.common_actions ),
                                    onClick = { showSelectionOverflow = true }) {
                                    Icon(
                                        Icons.Filled.MoreVert,
                                        contentDescription = stringResource(
                                            Res.string.common_actions
                                        )
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSelectionOverflow,
                                    onDismissRequest = { showSelectionOverflow = false }
                                ) {
                                    if (selection.size == 1 && folderSelection.isEmpty()) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    stringResource(
                                                        Res.string.files_copy_link
                                                    )
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Filled.Link,
                                                    contentDescription = null
                                                )
                                            },
                                            onClick = {
                                                showSelectionOverflow = false
                                                scope.launch {
                                                    val link =
                                                        viewModel.linkForSelection()
                                                    if (link != null) {
                                                        clipboardManager.setText(
                                                            AnnotatedString(link)
                                                        )
                                                    }
                                                    viewModel.notifyLinkCopied(
                                                        link != null
                                                    )
                                                }
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(stringResource(Res.string.common_download))
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Download, contentDescription = null)
                                        },
                                        onClick = {
                                            showSelectionOverflow = false
                                            viewModel.downloadSelected()
                                        }
                                    )
                                    if (viewModel.type.category == null) DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    Res.string.collection_remove_from,
                                                    stringResource(viewModel.type.titleRes)
                                                )
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.RemoveCircleOutline,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showSelectionOverflow = false
                                            viewModel.removeFromCollection()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(stringResource(Res.string.common_move_trash))
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Delete, contentDescription = null)
                                        },
                                        onClick = {
                                            showSelectionOverflow = false
                                            confirmTrash = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (files.isInitialLoad) {
            CollectionSkeleton(
                columns = 1,
                contentPadding = PaddingValues(
                    start = 8.dp,
                    end = 8.dp,
                    top = 8.dp + padding.calculateTopPadding(),
                    bottom = 8.dp + padding.calculateBottomPadding()
                )
            )
            return@Scaffold
        }
        if (files.itemCount == 0 && folders.isEmpty()) {
            EmptyState(
                icon = viewModel.type.icon,
                title = stringResource(
                    Res.string.collection_empty_title,
                    stringResource(viewModel.type.titleRes).lowercase()
                ),
                description = stringResource(viewModel.type.emptyMessageRes),
                modifier = Modifier.padding(padding)
            )
            return@Scaffold
        }
        val idsAt: (Collection<Int>) -> Pair<List<String>, List<String>> = { indices ->
            val folderIds = mutableListOf<String>()
            val fileIds = mutableListOf<String>()
            for (index in indices) {
                if (index < folders.size) {
                    folderIds += folders[index].id
                } else {
                    val fileIndex = index - folders.size
                    if (fileIndex < files.itemCount) {
                        files.peek(fileIndex)?.let { fileIds += it.id }
                    }
                }
            }
            fileIds to folderIds
        }
        val dragSelect = rememberDragSelect(
            listState = listState,
            onStart = viewModel::startRangeSelection,
            onRange = { range ->
                val (fileIds, folderIds) = idsAt(range.toList())
                viewModel.extendRangeSelection(fileIds, folderIds)
            },
            onEnd = viewModel::endRangeSelection,
            selectionMode = selectionMode,
            onBandStart = viewModel::startBandSelection,
            onBandHits = { hits ->
                val (fileIds, folderIds) = idsAt(hits)
                viewModel.extendRangeSelection(fileIds, folderIds)
            },
            onBandEnd = viewModel::endRangeSelection,
            onEmptyClick = viewModel::clearSelection
        )
        val keyboard = rememberKeyboardCollection(listState)
        val gridKeyboard = rememberKeyboardCollection(gridState, GRID_COLUMNS)
        val gridDragSelect = rememberDragSelect(
            gridState = gridState,
            onStart = viewModel::startRangeSelection,
            onRange = { range ->
                val (fileIds, folderIds) = idsAt(range.toList())
                viewModel.extendRangeSelection(fileIds, folderIds)
            },
            onEnd = viewModel::endRangeSelection,
            selectionMode = selectionMode,
            onBandStart = viewModel::startBandSelection,
            onBandHits = { hits ->
                val (fileIds, folderIds) = idsAt(hits)
                viewModel.extendRangeSelection(fileIds, folderIds)
            },
            onBandEnd = viewModel::endRangeSelection,
            onEmptyClick = viewModel::clearSelection
        )
        val toggleAt: (Int) -> Unit = { index ->
            if (index < folders.size) {
                viewModel.toggleFolderSelection(folders[index].id)
            } else {
                files.peek(index - folders.size)?.let { viewModel.toggleSelection(it.id) }
            }
        }
        val selectionAnchor = rememberSelectionAnchor()
        val selectRange: (IntRange) -> Unit = { range ->
            viewModel.startRangeSelection()
            val (fileIds, folderIds) = idsAt(range.toList())
            viewModel.extendRangeSelection(fileIds, folderIds)
            viewModel.endRangeSelection()
        }
        val previewAt = rememberDirectLookPreview(
            fileAt = { index ->
                if (index < folders.size) null
                else files.peek(index - folders.size)
            },
            sortField = sort.first,
            sortDirection = sort.second,
            onOpenFull = { file -> onOpenFile(file.id, previewSequence) },
            onClosed = {
                if (gridView) gridKeyboard.refocusCurrent() else keyboard.refocusCurrent()
            },
            toggleAt = toggleAt
        )
        val shortcuts = CollectionShortcuts(
            onToggleSelect = toggleAt,
            onSelectAll = viewModel::toggleSelectAll,
            onPreview = previewAt,
            onDelete = { index ->
                if (!selectionMode) toggleAt(index)
                confirmTrash = true
            },
            onCopy = { index ->
                if (!selectionMode) toggleAt(index)
                viewModel.copyToClipboardSelected()
            },
            onRename = { index ->
                if (index < folders.size) {
                    viewModel.requestRenameFolder(folders[index])
                } else {
                    files.peek(index - folders.size)?.let(viewModel::requestRenameFile)
                }
            },
            onCut = { index ->
                if (!selectionMode) toggleAt(index)
                viewModel.cutSelected()
            },
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onBack = onBack,
            onClear = if (selectionMode) viewModel::clearSelection else null,
            onExtendSelection = { range, reset ->
                if (reset) viewModel.startRangeSelection()
                val (fileIds, folderIds) = idsAt(range.toList())
                viewModel.extendRangeSelection(fileIds, folderIds)
            }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .collectionCommandShortcuts(
                    focusRequester = commandFocusRequester,
                    onSelectAll = { viewModel.toggleSelectAll(); true },
                    onCopy = { viewModel.copyToClipboardSelected() },
                    onCut = { viewModel.cutSelected() },
                    onDelete = {
                        if (viewModel.hasSelection()) {
                            confirmTrash = true
                            true
                        } else {
                            false
                        }
                    },
                    onSurfaceActivated = { selectAllRegistration.activate() }
                )
        ) {
        if (gridView) {
            DesktopVerticalScrollContainer(
                state = gridState,
                modifier = Modifier.fillMaxSize()
            ) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(GRID_COLUMNS),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    .keyboardCollection(
                        gridKeyboard,
                        folders.size + files.itemCount,
                        shortcuts
                    )
                    .then(gridDragSelect),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 12.dp,
                    bottom = 12.dp + padding.calculateBottomPadding()
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    count = folders.size,
                    key = { "folder-${folders[it].id}" }
                ) { index ->
                    val folder = folders[index]
                    FolderGridItem(
                        folder = folder,
                        selected = folder.id in folderSelection,
                        selectionMode = selectionMode,
                        onToggleSelection = { viewModel.toggleFolderSelection(folder.id) },
                        onClick = {
                            if (selectionMode) viewModel.toggleFolderSelection(folder.id)
                            else onOpenFolder(folder.id)
                        },
                        onLongClick = { viewModel.toggleFolderSelection(folder.id) },
                        modifier = Modifier
                            .keyboardCollectionItem(gridKeyboard, index)
                            .animateItem()
                            .selectionClick(
                                onToggle = { selectionAnchor.toggle(index, toggleAt) },
                                onRange = {
                                    selectionAnchor.range(index, toggleAt, selectRange)
                                }
                            )
                            .onDesktopContextClick {
                                viewModel.selectFolderForContext(folder.id)
                                showSelectionOverflow = true
                            }
                    )
                }
                items(
                    count = files.itemCount,
                    key = files.itemKey { it.id }
                ) { index ->
                    val file = files[index] ?: return@items
                    FileGridItem(
                        file = file,
                        selected = file.id in selection,
                        selectionMode = selectionMode,
                        showFavorite = viewModel.type != CollectionType.FAVORITES,
                        onToggleSelection = { viewModel.toggleSelection(file.id) },
                        onClick = {
                            if (selectionMode) viewModel.toggleSelection(file.id)
                            else onOpenFile(file.id, previewSequence)
                        },
                        onLongClick = { viewModel.toggleSelection(file.id) },
                        modifier = Modifier
                            .keyboardCollectionItem(gridKeyboard, folders.size + index)
                            .animateItem()
                            .selectionClick(
                                onToggle = {
                                    selectionAnchor.toggle(folders.size + index, toggleAt)
                                },
                                onRange = {
                                    selectionAnchor.range(
                                        folders.size + index, toggleAt, selectRange
                                    )
                                }
                            )
                            .onDesktopContextClick {
                                viewModel.selectFileForContext(file.id)
                                showSelectionOverflow = true
                            }
                    )
                }
            }
            }
            return@Scaffold
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .keyboardCollection(keyboard, folders.size + files.itemCount, shortcuts)
                .then(dragSelect),
            contentPadding = PaddingValues(
                start = 8.dp,
                end = 8.dp,
                top = 8.dp,
                bottom = 8.dp + padding.calculateBottomPadding()
            )
        ) {
            itemsIndexed(folders, key = { _, it -> "folder-${it.id}" }) { index, folder ->
                FolderRow(
                    folder = folder,
                    displayName = if (viewModel.type == CollectionType.FAVORITES) {
                        favoriteAliases[folder.id]
                    } else {
                        null
                    },
                    selected = folder.id in folderSelection,
                    selectionMode = selectionMode,
                    onToggleSelection = { viewModel.toggleFolderSelection(folder.id) },
                    showFavorite = viewModel.type != CollectionType.FAVORITES,
                    showAvailableOffline = !offline,
                    onClick = {
                        if (selectionMode) viewModel.toggleFolderSelection(folder.id)
                        else onOpenFolder(folder.id)
                    },
                    onLongClick = { viewModel.toggleFolderSelection(folder.id) },
                    modifier = Modifier
                        .keyboardCollectionItem(keyboard, index)
                        .animateItem()
                        .selectionClick(
                            onToggle = { selectionAnchor.toggle(index, toggleAt) },
                            onRange = { selectionAnchor.range(index, toggleAt, selectRange) }
                        )
                        .onDesktopContextClick { viewModel.selectFolderForContext(folder.id); showSelectionOverflow = true }
                )
            }
            items(
                count = files.itemCount,
                key = files.itemKey { it.id }
            ) { index ->
                val file = files[index] ?: return@items
                FileListItem(
                    file = file,
                    selected = file.id in selection,
                    selectionMode = selectionMode,
                    location = rememberFolderLocation(file.folderId, viewModel::folderPath),
                    onClick = {
                        if (selectionMode) viewModel.toggleSelection(file.id)
                        else onOpenFile(file.id, previewSequence)
                    },
                    onLongClick = { viewModel.toggleSelection(file.id) },
                    onToggleSelection = { viewModel.toggleSelection(file.id) },
                    showFavorite = viewModel.type != CollectionType.FAVORITES,
                    showAvailableOffline = !offline,
                    status = if (offline) {
                        {
                            OfflineFileStatus(
                                onDevice = file.hasLocalCopy,
                                downloading = file.id in downloads,
                                progress = downloads[file.id]
                            )
                        }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .keyboardCollectionItem(keyboard, folders.size + index)
                        .animateItem()
                        .selectionClick(
                            onToggle = {
                                selectionAnchor.toggle(folders.size + index, toggleAt)
                            },
                            onRange = {
                                selectionAnchor.range(
                                    folders.size + index, toggleAt, selectRange
                                )
                            }
                        )
                        .onDesktopContextClick { viewModel.selectFileForContext(file.id); showSelectionOverflow = true }
                )
            }
        }
        DesktopVerticalScrollbar(
            state = listState,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
        )
        DesktopScrollEdgeControls(
            state = listState,
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 14.dp, top = 8.dp)
        )
        }
    }
}

private const val GRID_COLUMNS = 3
