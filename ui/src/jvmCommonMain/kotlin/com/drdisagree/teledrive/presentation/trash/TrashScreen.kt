package com.drdisagree.teledrive.presentation.trash

import kotlinx.coroutines.launch
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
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
import com.drdisagree.teledrive.presentation.components.SelectionPropertiesSheet
import com.drdisagree.teledrive.presentation.components.selectionHeaderParts
import com.drdisagree.teledrive.presentation.components.selectionHeaderText
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.onDesktopContextClickAt
import com.drdisagree.teledrive.presentation.components.CursorAnchoredActionMenu
import com.drdisagree.teledrive.presentation.components.rememberContextMenuAnchor
import com.drdisagree.teledrive.presentation.components.MenuAction
import com.drdisagree.teledrive.presentation.components.PaneAction
import com.drdisagree.teledrive.presentation.components.PaneBar
import com.drdisagree.teledrive.presentation.components.sortPaneAction
import com.drdisagree.teledrive.presentation.components.PublishShellStatus
import com.drdisagree.teledrive.presentation.components.ShellStatus
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll
import androidx.compose.runtime.SideEffect
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.rememberToolbarLift
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.trash_restore_here
import com.drdisagree.teledrive.resources.trash_restore_to
import com.drdisagree.teledrive.presentation.files.FolderPickerHost
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_content_description_available_offline
import com.drdisagree.teledrive.resources.common_collapse
import com.drdisagree.teledrive.resources.common_delete_forever
import com.drdisagree.teledrive.resources.common_deselect_all
import com.drdisagree.teledrive.resources.common_expand
import com.drdisagree.teledrive.resources.common_restore
import com.drdisagree.teledrive.resources.common_share
import com.drdisagree.teledrive.resources.files_copy_files
import com.drdisagree.teledrive.resources.preview_share_chooser_title
import com.drdisagree.teledrive.resources.common_select
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.files_invert_selection
import com.drdisagree.teledrive.resources.properties_title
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
    val selectionTotals by viewModel.selectionTotals
        .collectAsStateWithLifecycle()
    val selectedFolderCount by viewModel.selectedFolderCount
        .collectAsStateWithLifecycle()
    val propertiesOpen by viewModel.propertiesOpen
        .collectAsStateWithLifecycle()
    val selectionProperties by viewModel.selectionProperties
        .collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmRestoreAll by remember { mutableStateOf(false) }
    var showRestoreToPicker by remember { mutableStateOf(false) }

    var confirmDeleteSelected by remember { mutableStateOf(false) }
    val contextMenuAnchor = rememberContextMenuAnchor()
    var selectionMenuActions by remember { mutableStateOf<List<MenuAction>>(emptyList()) }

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

    Scaffold(
        snackbarHost = { com.drdisagree.teledrive.presentation.components.BottomBarSnackbarHost(snackbarHostState) },
        topBar = {
            val clipboardManager =
                androidx.compose.ui.platform.LocalClipboardManager.current
            val copyScope = rememberCoroutineScope()
            val fileSharer = LocalFileSharer.current
            val shareChooserTitle =
                stringResource(Res.string.preview_share_chooser_title)
            val selectionActions = listOf(
                // Share copies the link here too (slice 3); the
                // local files themselves are "Copy files" below.
                MenuAction(
                    label = stringResource(Res.string.common_share),
                    icon = Icons.Filled.Share
                ) {
                    copyScope.launch {
                        val plan = viewModel.sharePlanForSelection()
                        if (!plan.isEmpty) {
                            clipboardManager.setText(
                                androidx.compose.ui.text.AnnotatedString(plan.text)
                            )
                        }
                        viewModel.notifyLinksCopied(plan)
                    }
                },
                MenuAction(
                    label = stringResource(Res.string.files_copy_files),
                    icon = Icons.Filled.ContentCopy
                ) {
                    copyScope.launch {
                        val plan = viewModel.copyFilesPlanForSelection()
                        val result = if (!plan.isEmpty) {
                            fileSharer.share(
                                plan.localPaths, plan.mimeType, shareChooserTitle
                            )
                        } else {
                            com.drdisagree.teledrive.presentation.platform
                                .FileShareResult.Empty
                        }
                        viewModel.notifyCopyFiles(plan, result)
                    }
                },
                MenuAction(
                    label = if (state.selection.size == 1) {
                        "Copy link"
                    } else {
                        "Copy links"
                    },
                    icon = Icons.Filled.Link
                ) {
                    copyScope.launch {
                        val plan = viewModel.linksForSelection()
                        if (!plan.isEmpty) {
                            clipboardManager.setText(
                                androidx.compose.ui.text.AnnotatedString(plan.text)
                            )
                        }
                        viewModel.notifyLinksCopied(plan)
                    }
                },
                MenuAction(
                    label = stringResource(Res.string.common_restore),
                    icon = Icons.Filled.RestoreFromTrash,
                    onClick = viewModel::restoreSelected
                ),
                MenuAction(
                    label = stringResource(Res.string.trash_restore_to),
                    icon = Icons.AutoMirrored.Filled.DriveFileMove
                ) { showRestoreToPicker = true },
                MenuAction(
                    label = stringResource(Res.string.common_delete_forever),
                    icon = Icons.Filled.DeleteForever
                ) { confirmDeleteSelected = true },
                // Universal Properties (guardian F2): Trash was the
                // one selection surface without it.
                MenuAction(
                    label = stringResource(Res.string.properties_title),
                    icon = Icons.Outlined.Info,
                    onClick = viewModel::showSelectionProperties
                )
            )
            SideEffect { selectionMenuActions = selectionActions }
            if (state.selectionMode) {
                PaneBar(
                    // Live total size in the bar (guardian F2), the
                    // same selection header every other surface shows:
                    // distinct trashed files covered + true bytes.
                    title = selectionHeaderText(
                        selectionHeaderParts(
                            folderCount = selectedFolderCount,
                            totals = selectionTotals
                        ),
                        selectedItems = state.selection.size
                    ),
                    navigationIcon = {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.common_clear_selection),
                            onClick = viewModel::clearSelection
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(
                                    Res.string.common_clear_selection
                                )
                            )
                        }
                    },
                    actions = listOf(
                        PaneAction(
                            label = stringResource(
                                if (allSelected) {
                                    Res.string.common_deselect_all
                                } else {
                                    Res.string.common_select_all
                                }
                            ),
                            icon = if (allSelected) {
                                Icons.Filled.Deselect
                            } else {
                                Icons.Filled.SelectAll
                            }
                        ) {
                            if (allSelected) {
                                viewModel.clearSelection()
                            } else {
                                viewModel.selectAll()
                            }
                        },
                        PaneAction(
                            label = stringResource(Res.string.common_restore),
                            icon = Icons.Filled.RestoreFromTrash,
                            onClick = viewModel::restoreSelected
                        ),
                        PaneAction(
                            label = stringResource(Res.string.trash_restore_to),
                            icon = Icons.AutoMirrored.Filled.DriveFileMove
                        ) { showRestoreToPicker = true },
                        PaneAction(
                            label = stringResource(Res.string.common_delete_forever),
                            icon = Icons.Filled.DeleteForever
                        ) { confirmDeleteSelected = true }
                    ),
                    extraOverflow = listOf(
                        MenuAction(
                            label = stringResource(Res.string.files_invert_selection),
                            icon = Icons.Filled.SwapHoriz,
                            onClick = viewModel::invertSelection
                        )
                    ) + selectionActions
                )
            } else {
                PaneBar(
                    title = stringResource(Res.string.trash),
                    navigationIcon = {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.common_back),
                            onClick = onBack
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.common_back)
                            )
                        }
                    },
                    actions = buildList {
                        if (state.items.isNotEmpty()) {
                            add(
                                sortPaneAction(
                                    current = state.sortField,
                                    direction = state.sortDirection,
                                    onSelect = viewModel::setSort
                                )
                            )
                            add(
                                PaneAction(
                                    label = stringResource(
                                        Res.string.trash_restore_all_action
                                    ),
                                    icon = Icons.Filled.RestoreFromTrash
                                ) { confirmRestoreAll = true }
                            )
                            add(
                                PaneAction(
                                    label = stringResource(
                                        Res.string.trash_empty_trash_action
                                    ),
                                    icon = Icons.Filled.DeleteForever
                                ) { confirmEmpty = true }
                            )
                        }
                    }
                )
            }
        }
    ) { padding ->
        // Filtered-zero keeps the search field + no-results text;
        // only a truly empty trash gets the empty state (B29/R6).
        if (state.items.isEmpty() && !state.loading && state.query.isBlank()) {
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
            com.drdisagree.teledrive.presentation.components
                .AppSearchField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = stringResource(Res.string.trash_search_hint),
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
                    .middleMouseAutoscroll(listState)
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

                        .selectionClick(
                            onToggle = { selectionAnchor.toggle(index, toggleAt) },
                            onRange = { selectionAnchor.range(index, toggleAt, selectRange) }
                        )
                        .onDesktopContextClickAt { offset ->
                            if (row.selectable) {
                                viewModel.selectForContext(item.id)
                                contextMenuAnchor.openAt(offset)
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
                            pillNumber = index + 1,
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

    CursorAnchoredActionMenu(
        anchor = contextMenuAnchor,
        actions = selectionMenuActions
    )
    PublishShellStatus(
        owner = "trash",
        status = {
            ShellStatus(
                itemCount = state.items.size,
                selectedCount = state.selection.size
            )
        }
    )
    if (propertiesOpen) {
        SelectionPropertiesSheet(
            properties = selectionProperties,
            onDismiss = viewModel::dismissProperties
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
