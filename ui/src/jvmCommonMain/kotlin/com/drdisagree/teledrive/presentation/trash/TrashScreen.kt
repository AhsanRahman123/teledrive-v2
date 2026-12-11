package com.drdisagree.teledrive.presentation.trash

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.TrashItem
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.add
import com.drdisagree.teledrive.presentation.common.resolve
import com.drdisagree.teledrive.presentation.components.BlockingProgressDialog
import com.drdisagree.teledrive.presentation.components.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.FileThumbnail
import com.drdisagree.teledrive.presentation.components.SelectionCheckbox
import com.drdisagree.teledrive.presentation.components.SortMenu
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.onDesktopContextClick
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.liftedTopAppBarColors
import com.drdisagree.teledrive.presentation.components.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.rememberToolbarLift
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.trash_restore_here
import com.drdisagree.teledrive.resources.trash_restore_to
import com.drdisagree.teledrive.presentation.files.FolderPickerHost
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_content_description_available_offline
import com.drdisagree.teledrive.resources.common_collapse
import com.drdisagree.teledrive.resources.common_delete_forever
import com.drdisagree.teledrive.resources.common_deselect_all
import com.drdisagree.teledrive.resources.common_expand
import com.drdisagree.teledrive.resources.common_restore
import com.drdisagree.teledrive.resources.common_select
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.files_invert_selection
import com.drdisagree.teledrive.resources.files_sort
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.trash
import com.drdisagree.teledrive.resources.trash_auto_clear_after_days
import com.drdisagree.teledrive.resources.trash_delete_permanently
import com.drdisagree.teledrive.resources.trash_delete_selected_message
import com.drdisagree.teledrive.resources.trash_empty
import com.drdisagree.teledrive.resources.trash_empty_trash_action
import com.drdisagree.teledrive.resources.trash_empty_trash_title
import com.drdisagree.teledrive.resources.trash_items_permanently_deleted_device
import com.drdisagree.teledrive.resources.trash_from_folder
import com.drdisagree.teledrive.resources.trash_kept_until_removed
import com.drdisagree.teledrive.resources.trash_no_results
import com.drdisagree.teledrive.resources.trash_restore_all_action
import com.drdisagree.teledrive.resources.trash_restore_all_message
import com.drdisagree.teledrive.resources.trash_restore_all_title
import com.drdisagree.teledrive.resources.trash_restores_with_folder
import com.drdisagree.teledrive.resources.trash_search_hint
import com.drdisagree.teledrive.resources.trash_trashed_at
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TrashScreen(
    onBack: () -> Unit,
    viewModel: TrashViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmRestoreAll by remember { mutableStateOf(false) }
    var showRestoreToPicker by remember { mutableStateOf(false) }

    var confirmDeleteSelected by remember { mutableStateOf(false) }
    var showSelectionOverflow by remember { mutableStateOf(false) }

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    state.working?.let { message ->
        BlockingProgressDialog(message = message.resolve())
    }

    AppBackHandler(enabled = state.selectionMode) { viewModel.clearSelection() }

    val listState = rememberLazyListState()
    val lifted by rememberToolbarLift(listState)
    val allSelected = state.rows.any { it.selectable } &&
            state.selection.size == state.rows.count { it.selectable }
    val dragSelect = rememberDragSelect(
        listState = listState,
        onStart = viewModel::startRangeSelection,
        onRange = { range ->
            viewModel.extendRangeSelection(
                range.mapNotNull { index ->
                    state.rows.getOrNull(index)?.takeIf { it.selectable }?.item?.id
                }
            )
        },
        onEnd = viewModel::endRangeSelection,
        selectionMode = state.selectionMode,
        isItem = { index -> state.rows.getOrNull(index)?.selectable == true },
        onBandStart = viewModel::startBandSelection,
        onBandHits = { hits ->
            viewModel.extendRangeSelection(
                hits.mapNotNull { index ->
                    state.rows.getOrNull(index)?.takeIf { it.selectable }?.item?.id
                }
            )
        },
        onBandEnd = viewModel::endRangeSelection,
        onEmptyClick = viewModel::clearSelection
    )
    val keyboard = rememberKeyboardCollection(listState)
    val selectableIdAt: (Int) -> String? = { index ->
        state.rows.getOrNull(index)?.takeIf { it.selectable }?.item?.id
    }
    val shortcuts = CollectionShortcuts(
        onToggleSelect = { index -> selectableIdAt(index)?.let(viewModel::toggleSelection) },
        onSelectAll = viewModel::selectAll,
        onDelete = { index ->
            if (!state.selectionMode) selectableIdAt(index)?.let(viewModel::toggleSelection)
            if (state.selectionMode || selectableIdAt(index) != null) confirmDeleteSelected = true
        },
        onExpand = { index ->
            state.rows.getOrNull(index)?.takeIf { it.expandable && !it.expanded }
                ?.let { viewModel.toggleExpanded(it.item.id) }
        },
        onCollapse = { index ->
            state.rows.getOrNull(index)?.takeIf { it.expandable && it.expanded }
                ?.let { viewModel.toggleExpanded(it.item.id) }
        },
        onUndo = viewModel::undo,
        onRedo = viewModel::redo,
        onBack = onBack,
        onClear = if (state.selectionMode) viewModel::clearSelection else null,
        onExtendSelection = { range, reset ->
            if (reset) viewModel.startRangeSelection()
            viewModel.extendRangeSelection(range.mapNotNull(selectableIdAt))
        }
    )
    val selectionAnchor = rememberSelectionAnchor()
    val toggleAt: (Int) -> Unit = { index ->
        selectableIdAt(index)?.let(viewModel::toggleSelection)
    }
    val selectRange: (IntRange) -> Unit = { range ->
        viewModel.startRangeSelection()
        viewModel.extendRangeSelection(
            range.mapNotNull { index ->
                state.rows.getOrNull(index)?.takeIf { it.selectable }?.item?.id
            }
        )
        viewModel.endRangeSelection()
    }
    var showSortMenu by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (state.selectionMode) {
                TopAppBar(
                    colors = liftedTopAppBarColors(lifted),
                    title = {
                        Text(stringResource(Res.string.common_selection_count, state.selection.size))
                    },
                    navigationIcon = {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.common_clear_selection),
                            onClick = viewModel::clearSelection) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(Res.string.common_clear_selection)
                            )
                        }
                    },
                    actions = {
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
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.common_restore),
                            onClick = viewModel::restoreSelected) {
                            Icon(
                                Icons.Filled.RestoreFromTrash,
                                contentDescription = stringResource(Res.string.common_restore)
                            )
                        }
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.trash_restore_to),
                            onClick = { showRestoreToPicker = true }) {
                            Icon(
                                Icons.AutoMirrored.Filled.DriveFileMove,
                                contentDescription = stringResource(Res.string.trash_restore_to)
                            )
                        }
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.common_delete_forever),
                            onClick = { confirmDeleteSelected = true }) {
                            Icon(
                                Icons.Filled.DeleteForever,
                                contentDescription = stringResource(Res.string.common_delete_forever)
                            )
                        }
                        // Cosmetic parity (item 52): the same actions in
                        // an overflow menu, as the old app had them.
                        Box {
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.common_actions),
                                onClick = { showSelectionOverflow = true }) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = stringResource(Res.string.common_actions)
                                )
                            }
                            DropdownMenu(
                                expanded = showSelectionOverflow,
                                onDismissRequest = { showSelectionOverflow = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.common_restore)) },
                                    onClick = {
                                        showSelectionOverflow = false
                                        viewModel.restoreSelected()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.trash_restore_to)) },
                                    onClick = {
                                        showSelectionOverflow = false
                                        showRestoreToPicker = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(stringResource(Res.string.common_delete_forever))
                                    },
                                    onClick = {
                                        showSelectionOverflow = false
                                        confirmDeleteSelected = true
                                    }
                                )
                            }
                        }
                    }
                )
            } else {
                TopAppBar(
                    colors = liftedTopAppBarColors(lifted),
                    title = { Text(stringResource(Res.string.trash)) },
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
                        if (state.items.isNotEmpty()) {
                            Box {
                                TooltipIconButton(
                                    tooltip = stringResource( Res.string.files_sort ),
                                    onClick = { showSortMenu = true }) {
                                    Icon(
                                        Icons.Filled.Sort,
                                        contentDescription = stringResource(
                                            Res.string.files_sort
                                        )
                                    )
                                }
                                SortMenu(
                                    expanded = showSortMenu,
                                    current = state.sortField,
                                    direction = state.sortDirection,
                                    onDismiss = { showSortMenu = false },
                                    onSelect = { field, direction ->
                                        showSortMenu = false
                                        viewModel.setSort(field, direction)
                                    }
                                )
                            }
                        }
                        if (state.items.isNotEmpty()) {
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.trash_restore_all_action),
                                onClick = { confirmRestoreAll = true }) {
                                Icon(
                                    Icons.Filled.RestoreFromTrash,
                                    contentDescription = stringResource(Res.string.trash_restore_all_action)
                                )
                            }
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.trash_empty_trash_action),
                                onClick = { confirmEmpty = true }) {
                                Icon(
                                    Icons.Filled.DeleteForever,
                                    contentDescription = stringResource(Res.string.trash_empty_trash_action)
                                )
                            }
                        }
                    }
                )
            }
        }
    ) { padding ->
        if (state.items.isEmpty() && !state.loading) {
            EmptyState(
                icon = Icons.Outlined.Delete,
                title = stringResource(Res.string.trash_empty),
                description = if (state.autoClearDays > 0) {
                    stringResource(Res.string.trash_auto_clear_after_days, state.autoClearDays)
                } else {
                    stringResource(Res.string.trash_kept_until_removed)
                },
                modifier = Modifier.padding(padding)
            )
            return@Scaffold
        }
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = { Text(stringResource(Res.string.trash_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (state.query.isNotEmpty()) {
                    {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.common_clear_selection),
                            onClick = { viewModel.setQuery("") }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(Res.string.common_clear_selection)
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            )
            if (state.rows.isEmpty()) {
                Text(
                    text = stringResource(Res.string.trash_no_results),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp)
                )
            }
            DesktopVerticalScrollContainer(
                state = listState,
                modifier = Modifier.fillMaxSize()
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .keyboardCollection(keyboard, state.rows.size, shortcuts)
                    .then(dragSelect),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                itemsIndexed(
                    state.rows,
                    key = { _, row -> row.key }
                ) { index, row ->
                val item = row.item
                val selected = row.selectable && item.id in state.selection
                val expandLabel = stringResource(Res.string.common_expand)
                val collapseLabel = stringResource(Res.string.common_collapse)
                Row(
                    modifier = Modifier
                        .keyboardCollectionItem(keyboard, index)
                        .animateItem()
                        .selectionClick(
                            onToggle = { selectionAnchor.toggle(index, toggleAt) },
                            onRange = { selectionAnchor.range(index, toggleAt, selectRange) }
                        )
                        .onDesktopContextClick {
                            if (row.selectable) {
                                viewModel.selectForContext(item.id)
                                showSelectionOverflow = true
                            }
                        }
                        .fillMaxWidth()
                        .padding(start = (row.depth * 20).dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(
                            if (selected) MaterialTheme.colorScheme.secondaryContainer
                            else Color.Transparent
                        )
                        .semantics {
                            if (selected) this.selected = true
                            if (row.expandable) {
                                if (row.expanded) {
                                    collapse(collapseLabel) {
                                        viewModel.toggleExpanded(item.id)
                                        true
                                    }
                                } else {
                                    expand(expandLabel) {
                                        viewModel.toggleExpanded(item.id)
                                        true
                                    }
                                }
                            }
                        }
                        .combinedClickable(
                            onClick = {
                                when {
                                    row.expandable && !state.selectionMode ->
                                        viewModel.toggleExpanded(item.id)

                                    // A trashed file cannot open; clicking
                                    // (or Enter on) it selects it, the
                                    // same as in every other destination.
                                    row.selectable -> viewModel.toggleSelection(item.id)
                                }
                            },
                            onLongClickLabel = if (row.selectable) {
                                stringResource(Res.string.common_select)
                            } else {
                                null
                            },
                            onLongClick = {
                                if (row.selectable) viewModel.toggleSelection(item.id)
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (row.selectable && (state.selectionMode || selected)) {
                        SelectionCheckbox(
                            checked = selected,
                            onClick = { viewModel.toggleSelection(item.id) },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                    when (item) {
                        is TrashItem.File -> FileThumbnail(
                            file = item.file,
                            contentDescription = null,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )

                        is TrashItem.Folder -> Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            // The offline badge (spec Part 10.4) rides the
                            // trash rows too: a downloaded copy is known
                            // state wherever the item is listed.
                            if (item is TrashItem.File && item.file.isAvailableOffline) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Filled.OfflinePin,
                                    contentDescription = stringResource(
                                        Res.string.common_content_description_available_offline
                                    ),
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        Text(
                            text = if (row.depth == 0) {
                                val trashed = stringResource(
                                    Res.string.trash_trashed_at,
                                    Formatters.dateTime(item.trashedAt)
                                )
                                val origin = item.originalFolderName
                                if (origin != null) {
                                    trashed + " · " + stringResource(
                                        Res.string.trash_from_folder,
                                        origin
                                    )
                                } else {
                                    trashed
                                }
                            } else {
                                stringResource(Res.string.trash_restores_with_folder)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (row.expandable) {
                        TooltipIconButton(
                            tooltip = if (row.expanded) collapseLabel else expandLabel,
                            onClick = { viewModel.toggleExpanded(item.id) },
                            modifier = Modifier.focusProperties { canFocus = false }
                        ) {
                            Icon(
                                imageVector = if (row.expanded) {
                                    Icons.Filled.ExpandLess
                                } else {
                                    Icons.Filled.ExpandMore
                                },
                                contentDescription = if (row.expanded) collapseLabel else expandLabel
                            )
                        }
                    }
                }
                }
            }
            }
        }
    }

    if (confirmRestoreAll) {
        ConfirmDialog(
            title = stringResource(Res.string.trash_restore_all_title),
            message = stringResource(Res.string.trash_restore_all_message),
            confirmLabel = stringResource(Res.string.trash_restore_all_action),
            onConfirm = {
                confirmRestoreAll = false
                viewModel.restoreAll()
            },
            onDismiss = { confirmRestoreAll = false }
        )
    }
    if (showRestoreToPicker) {
        FolderPickerHost(
            title = stringResource(Res.string.trash_restore_to),
            confirmLabel = stringResource(Res.string.trash_restore_here),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            onConfirm = { target ->
                showRestoreToPicker = false
                viewModel.restoreSelectedTo(target)
            },
            onDismiss = { showRestoreToPicker = false }
        )
    }

    if (confirmEmpty) {
        ConfirmDialog(
            title = stringResource(Res.string.trash_empty_trash_title),
            message = stringResource(Res.string.trash_items_permanently_deleted_device),
            confirmLabel = stringResource(Res.string.trash_empty_trash_action),
            destructive = true,
            onConfirm = {
                confirmEmpty = false
                viewModel.emptyTrash()
            },
            onDismiss = { confirmEmpty = false }
        )
    }
    if (confirmDeleteSelected) {
        ConfirmDialog(
            title = stringResource(Res.string.trash_delete_permanently),
            message = stringResource(
                Res.string.trash_delete_selected_message,
                state.selection.size
            ),
            confirmLabel = stringResource(Res.string.common_delete_forever),
            destructive = true,
            onConfirm = {
                confirmDeleteSelected = false
                viewModel.deleteSelectedForever()
            },
            onDismiss = { confirmDeleteSelected = false }
        )
    }
}
