package com.drdisagree.teledrive.presentation.tags

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.components.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.FileGridItem
import com.drdisagree.teledrive.presentation.components.FileListItem
import com.drdisagree.teledrive.presentation.components.FolderGridItem
import com.drdisagree.teledrive.presentation.components.FolderRow
import com.drdisagree.teledrive.presentation.components.RenameDialog
import com.drdisagree.teledrive.presentation.components.SortMenu
import com.drdisagree.teledrive.presentation.components.TagDot
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.onDesktopContextClick
import com.drdisagree.teledrive.presentation.components.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.presentation.preview.rememberDirectLookPreview
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_confirm_trash_count_title
import com.drdisagree.teledrive.resources.common_deselect_all
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.common_rename_file
import com.drdisagree.teledrive.resources.common_restore_trash_emptied
import com.drdisagree.teledrive.resources.common_save
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.files_remove_tag
import com.drdisagree.teledrive.resources.files_rename_folder
import com.drdisagree.teledrive.resources.files_sort
import com.drdisagree.teledrive.resources.files_view_grid
import com.drdisagree.teledrive.resources.files_view_list
import com.drdisagree.teledrive.resources.tags_empty
import com.drdisagree.teledrive.resources.tags_rename
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The gather screen behind a sidebar colour click (spec §3.6): every
 * folder and file wearing the colour, wherever it lives. Opening a file
 * goes to its folder with the file focused; opening a folder opens it.
 * It carries the same selection behaviours as every other destination:
 * Ctrl/Shift+click, drag selection, checkboxes, right-click, the full
 * keyboard set, sort and grid/list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaggedItemsScreen(
    onBack: () -> Unit,
    onOpenFile: (fileId: String, folderId: String?) -> Unit,
    onOpenFolder: (folderId: String) -> Unit,
    viewModel: TaggedItemsViewModel = koinViewModel()
) {
    val colourName by viewModel.colourName.collectAsStateWithLifecycle()
    val files by viewModel.files.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val folderSelection by viewModel.folderSelection.collectAsStateWithLifecycle()
    val renameTarget by viewModel.renameTarget.collectAsStateWithLifecycle()
    val colour = viewModel.colour
    val selectionMode = selection.isNotEmpty() || folderSelection.isNotEmpty()
    val selectionCount = selection.size + folderSelection.size
    val allSelected = (files.isNotEmpty() || folders.isNotEmpty()) &&
        selection.size == files.size && folderSelection.size == folders.size

    var showRename by remember { mutableStateOf(false) }
    var confirmTrash by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var gridView by rememberSaveable { mutableStateOf(false) }
    var sortField by remember { mutableStateOf(FileSortField.NAME) }
    var sortDirection by remember { mutableStateOf(SortDirection.ASCENDING) }
    val snackbarHostState = remember { SnackbarHostState() }
    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    AppBackHandler(enabled = selectionMode) { viewModel.clearSelection() }

    val sortedFolders = remember(folders, sortField, sortDirection) {
        val base = when (sortField) {
            FileSortField.DATE_MODIFIED, FileSortField.DATE_ADDED ->
                folders.sortedBy { it.modifiedAt }
            else -> folders.sortedBy { it.name.lowercase() }
        }
        if (sortDirection == SortDirection.DESCENDING) base.reversed() else base
    }
    val sortedFiles = remember(files, sortField, sortDirection) {
        val base = when (sortField) {
            FileSortField.SIZE -> files.sortedBy { it.sizeBytes }
            FileSortField.DATE_MODIFIED -> files.sortedBy { it.modifiedAt }
            FileSortField.DATE_ADDED -> files.sortedBy { it.addedAt }
            FileSortField.TYPE -> files.sortedBy { it.mimeType }
            else -> files.sortedBy { it.name.lowercase() }
        }
        if (sortDirection == SortDirection.DESCENDING) base.reversed() else base
    }

    if (showRename && colour != null) {
        var draft by remember(colour) { mutableStateOf(colourName) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text(stringResource(Res.string.tags_rename)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameColour(draft)
                        showRename = false
                    }
                ) { Text(stringResource(Res.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) {
                    Text(stringResource(Res.string.common_cancel))
                }
            }
        )
    }
    if (confirmTrash) {
        ConfirmDialog(
            title = stringResource(
                Res.string.common_confirm_trash_count_title,
                selectionCount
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

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val keyboard = rememberKeyboardCollection(listState)
    val gridKeyboard = rememberKeyboardCollection(gridState, GRID_COLUMNS)
    val toggleAt: (Int) -> Unit = { index ->
        if (index < sortedFolders.size) {
            viewModel.toggleFolderSelection(sortedFolders[index].id)
        } else {
            sortedFiles.getOrNull(index - sortedFolders.size)
                ?.let { viewModel.toggleSelection(it.id) }
        }
    }
    val selectionAnchor = rememberSelectionAnchor()
    val rangeIds: (IntRange) -> Pair<List<String>, List<String>> = { range ->
        val folderIds = mutableListOf<String>()
        val fileIds = mutableListOf<String>()
        for (index in range) {
            if (index < sortedFolders.size) {
                folderIds += sortedFolders[index].id
            } else {
                sortedFiles.getOrNull(index - sortedFolders.size)?.let { fileIds += it.id }
            }
        }
        fileIds to folderIds
    }
    val selectRange: (IntRange) -> Unit = { range ->
        viewModel.startRangeSelection()
        val (fileIds, folderIds) = rangeIds(range)
        viewModel.extendRangeSelection(fileIds, folderIds)
        viewModel.endRangeSelection()
    }
    val dragSelect = rememberDragSelect(
        listState = listState,
        onStart = viewModel::startRangeSelection,
        onRange = { range ->
            val (fileIds, folderIds) = rangeIds(range)
            viewModel.extendRangeSelection(fileIds, folderIds)
        },
        onEnd = viewModel::endRangeSelection
    )
    val gridDragSelect = rememberDragSelect(
        gridState = gridState,
        onStart = viewModel::startRangeSelection,
        onRange = { range ->
            val (fileIds, folderIds) = rangeIds(range)
            viewModel.extendRangeSelection(fileIds, folderIds)
        },
        onEnd = viewModel::endRangeSelection
    )
    val previewAt = rememberDirectLookPreview(
        fileAt = { index -> sortedFiles.getOrNull(index - sortedFolders.size) },
        sortField = sortField,
        sortDirection = sortDirection,
        onOpenFull = { file -> onOpenFile(file.id, file.folderId) },
        onClosed = {
            if (gridView) gridKeyboard.refocusCurrent() else keyboard.refocusCurrent()
        },
        toggleAt = toggleAt
    )
    val shortcuts = CollectionShortcuts(
        onToggleSelect = toggleAt,
        onPreview = previewAt,
        onSelectAll = viewModel::selectAll,
        onDelete = { index ->
            if (!selectionMode) toggleAt(index)
            confirmTrash = true
        },
        onRename = { index ->
            if (index < sortedFolders.size) {
                viewModel.requestRenameFolder(sortedFolders[index])
            } else {
                sortedFiles.getOrNull(index - sortedFolders.size)
                    ?.let(viewModel::requestRenameFile)
            }
        },
        onCut = { index ->
            if (!selectionMode) toggleAt(index)
            viewModel.cutSelected()
        },
        onCopy = { index ->
            if (!selectionMode) toggleAt(index)
            viewModel.copySelected()
        },
        onUndo = viewModel::undo,
        onRedo = viewModel::redo,
        onBack = onBack,
        onClear = if (selectionMode) viewModel::clearSelection else null
    )
    val tagColor = colour?.let { Color(it.argb) }
    val itemCount = sortedFolders.size + sortedFiles.size

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (selectionMode) {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(Res.string.common_selection_count, selectionCount),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = viewModel::clearSelection) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(
                                    Res.string.common_clear_selection
                                )
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (allSelected) viewModel.clearSelection()
                                else viewModel.selectAll()
                            }
                        ) {
                            Icon(
                                imageVector = if (allSelected) {
                                    Icons.Filled.Deselect
                                } else {
                                    Icons.Filled.SelectAll
                                },
                                contentDescription = stringResource(
                                    if (allSelected) Res.string.common_deselect_all
                                    else Res.string.common_select_all
                                )
                            )
                        }
                        IconButton(onClick = viewModel::removeTagFromSelected) {
                            Icon(
                                Icons.Filled.RemoveCircleOutline,
                                contentDescription = stringResource(Res.string.files_remove_tag)
                            )
                        }
                        IconButton(onClick = { confirmTrash = true }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(Res.string.common_move_trash)
                            )
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            colourName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.common_back)
                            )
                        }
                    },
                    actions = {
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(
                                    Icons.Filled.Sort,
                                    contentDescription = stringResource(Res.string.files_sort)
                                )
                            }
                            SortMenu(
                                expanded = showSortMenu,
                                current = sortField,
                                direction = sortDirection,
                                onDismiss = { showSortMenu = false },
                                onSelect = { field, direction ->
                                    showSortMenu = false
                                    sortField = field
                                    sortDirection = direction
                                }
                            )
                        }
                        IconButton(onClick = { gridView = !gridView }) {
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
                        if (colour != null) {
                            IconButton(onClick = { showRename = true }) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = stringResource(Res.string.tags_rename)
                                )
                            }
                            Box(
                                modifier = Modifier.padding(end = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TagDot(Color(colour.argb))
                            }
                        }
                    }
                )
            }
        }
    ) { padding ->
        if (sortedFiles.isEmpty() && sortedFolders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(Res.string.tags_empty))
            }
        } else if (gridView) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(GRID_COLUMNS),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    .keyboardCollection(gridKeyboard, itemCount, shortcuts)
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
                    count = sortedFolders.size,
                    key = { "folder-${sortedFolders[it].id}" }
                ) { index ->
                    val folder = sortedFolders[index]
                    FolderGridItem(
                        folder = folder,
                        selected = folder.id in folderSelection,
                        selectionMode = selectionMode,
                        tagColor = tagColor,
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
                            }
                    )
                }
                items(
                    count = sortedFiles.size,
                    key = { "file-${sortedFiles[it].id}" }
                ) { index ->
                    val file = sortedFiles[index]
                    val at = sortedFolders.size + index
                    FileGridItem(
                        file = file,
                        selected = file.id in selection,
                        selectionMode = selectionMode,
                        tagColor = tagColor,
                        onToggleSelection = { viewModel.toggleSelection(file.id) },
                        onClick = {
                            if (selectionMode) viewModel.toggleSelection(file.id)
                            else onOpenFile(file.id, file.folderId)
                        },
                        onLongClick = { viewModel.toggleSelection(file.id) },
                        modifier = Modifier
                            .keyboardCollectionItem(gridKeyboard, at)
                            .animateItem()
                            .selectionClick(
                                onToggle = { selectionAnchor.toggle(at, toggleAt) },
                                onRange = { selectionAnchor.range(at, toggleAt, selectRange) }
                            )
                            .onDesktopContextClick {
                                viewModel.selectFileForContext(file.id)
                            }
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    .keyboardCollection(keyboard, itemCount, shortcuts)
                    .then(dragSelect),
                contentPadding = PaddingValues(
                    start = 8.dp,
                    end = 8.dp,
                    top = 8.dp,
                    bottom = 8.dp + padding.calculateBottomPadding()
                )
            ) {
                items(
                    count = sortedFolders.size,
                    key = { "folder-${sortedFolders[it].id}" }
                ) { index ->
                    val folder = sortedFolders[index]
                    FolderRow(
                        folder = folder,
                        selected = folder.id in folderSelection,
                        selectionMode = selectionMode,
                        onToggleSelection = { viewModel.toggleFolderSelection(folder.id) },
                        onClick = {
                            if (selectionMode) viewModel.toggleFolderSelection(folder.id)
                            else onOpenFolder(folder.id)
                        },
                        onLongClick = { viewModel.toggleFolderSelection(folder.id) },
                        tagColor = tagColor,
                        modifier = Modifier
                            .keyboardCollectionItem(keyboard, index)
                            .animateItem()
                            .selectionClick(
                                onToggle = { selectionAnchor.toggle(index, toggleAt) },
                                onRange = {
                                    selectionAnchor.range(index, toggleAt, selectRange)
                                }
                            )
                            .onDesktopContextClick {
                                viewModel.selectFolderForContext(folder.id)
                            }
                    )
                }
                items(
                    count = sortedFiles.size,
                    key = { "file-${sortedFiles[it].id}" }
                ) { index ->
                    val file = sortedFiles[index]
                    val at = sortedFolders.size + index
                    FileListItem(
                        file = file,
                        selected = file.id in selection,
                        selectionMode = selectionMode,
                        onClick = {
                            if (selectionMode) viewModel.toggleSelection(file.id)
                            else onOpenFile(file.id, file.folderId)
                        },
                        onLongClick = { viewModel.toggleSelection(file.id) },
                        onToggleSelection = { viewModel.toggleSelection(file.id) },
                        tagColor = tagColor,
                        modifier = Modifier
                            .keyboardCollectionItem(keyboard, at)
                            .animateItem()
                            .selectionClick(
                                onToggle = { selectionAnchor.toggle(at, toggleAt) },
                                onRange = { selectionAnchor.range(at, toggleAt, selectRange) }
                            )
                            .onDesktopContextClick {
                                viewModel.selectFileForContext(file.id)
                            }
                    )
                }
            }
        }
    }
}

private const val GRID_COLUMNS = 3
