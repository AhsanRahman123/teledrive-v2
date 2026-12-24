package com.drdisagree.teledrive.presentation.collection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.rememberFolderLocation
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.components.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.components.pinchZoom
import com.drdisagree.teledrive.resources.app_no_results
import com.drdisagree.teledrive.resources.gallery_clear_filters
import com.drdisagree.teledrive.presentation.components.RegisterWindowSelectAll
import com.drdisagree.teledrive.presentation.components.collectionCommandShortcuts
import com.drdisagree.teledrive.presentation.components.rememberCollectionCommandFocusRequester
import com.drdisagree.teledrive.presentation.common.isInitialLoad
import com.drdisagree.teledrive.presentation.common.observedItemCount
import com.drdisagree.teledrive.presentation.components.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollbar
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.FileGridItem
import com.drdisagree.teledrive.presentation.components.FileListItem
import com.drdisagree.teledrive.presentation.components.FolderGridItem
import com.drdisagree.teledrive.presentation.components.FolderRow
import com.drdisagree.teledrive.presentation.components.RenameDialog
import com.drdisagree.teledrive.presentation.components.SelectionPropertiesSheet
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
import com.drdisagree.teledrive.presentation.components.FileDetailsItem
import com.drdisagree.teledrive.presentation.components.LocalItemDragState
import com.drdisagree.teledrive.presentation.components.DragPayload
import com.drdisagree.teledrive.presentation.components.DragOperation
import com.drdisagree.teledrive.presentation.components.itemDragSource
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.filled.TableRows
import com.drdisagree.teledrive.resources.files_compress_zip
import com.drdisagree.teledrive.resources.collection_subtype_all
import com.drdisagree.teledrive.resources.files_view_details
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.isRowMoveZone
import com.drdisagree.teledrive.presentation.components.isTileMoveZone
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
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.preview_share_chooser_title
import com.drdisagree.teledrive.resources.files_add_to_shelf
import com.drdisagree.teledrive.resources.common_add_favorites
import com.drdisagree.teledrive.resources.common_share
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Share
import com.drdisagree.teledrive.resources.files_copy_files
import com.drdisagree.teledrive.resources.files_copy_link
import kotlinx.coroutines.launch
import com.drdisagree.teledrive.resources.common_select
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_confirm_trash_count_title
import com.drdisagree.teledrive.resources.common_deselect_all
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.properties_title
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.common_rename_file
import com.drdisagree.teledrive.resources.files_rename_folder
import com.drdisagree.teledrive.resources.common_restore_trash_emptied
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.files_invert_selection
import com.drdisagree.teledrive.resources.common_selection_count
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
    val selectionTotals by viewModel.selectionTotals.collectAsStateWithLifecycle()
    val allSelected by viewModel.allSelected.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val missingCount by viewModel.missingCount.collectAsStateWithLifecycle()
    val totalCount by viewModel.totalCount.collectAsStateWithLifecycle()
    val offline = viewModel.type == CollectionType.AVAILABLE_OFFLINE
    var confirmTrash by remember { mutableStateOf(false) }
    val contextMenuAnchor = rememberContextMenuAnchor()
    var selectionMenuActions by remember { mutableStateOf<List<MenuAction>>(emptyList()) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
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

    val propertiesOpen by viewModel.propertiesOpen.collectAsStateWithLifecycle()
    val selectionProperties by viewModel.selectionProperties.collectAsStateWithLifecycle()
    if (propertiesOpen) {
        SelectionPropertiesSheet(
            properties = selectionProperties,
            onDismiss = viewModel::dismissProperties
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

    // Per-section scroll restore: leaving a category and coming
    // back lands where you were, per layout (Gallery's per-tab
    // discipline, applied here).
    val listState = rememberSaveable(viewModel.type, saver = LazyListState.Saver) {
        LazyListState()
    }
    val gridState = rememberSaveable(viewModel.type, saver = LazyGridState.Saver) {
        LazyGridState()
    }
    var gridWidthPx by remember { mutableIntStateOf(0) }
    val viewState by viewModel.viewState.collectAsStateWithLifecycle()
    val gridView = viewState.viewMode ==
        com.drdisagree.teledrive.domain.model.ViewMode.GRID
    val detailsView = viewState.viewMode ==
        com.drdisagree.teledrive.domain.model.ViewMode.DETAILS
    val subtype by viewModel.subtype.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val previewSequence by viewModel.previewSequence.collectAsStateWithLifecycle()
    val lifted by rememberToolbarLift(listState)

    Scaffold(
        snackbarHost = { BottomBarSnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                val selectionActions = buildList {
                    if (selection.isNotEmpty() || folderSelection.isNotEmpty()) {
                        add(
                            MenuAction(
                                label = if (selection.size == 1 && folderSelection.isEmpty()) {
                                    stringResource(Res.string.files_copy_link)
                                } else {
                                    "Copy links"
                                },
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
                    }
                    if (selection.isNotEmpty() || folderSelection.isNotEmpty()) {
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
                    }
                    add(
                        MenuAction(
                            label = stringResource(Res.string.common_download),
                            icon = Icons.Filled.Download
                        ) { viewModel.downloadSelected() }
                    )
                    if (selection.isNotEmpty()) {
                        add(
                            MenuAction(
                                label = stringResource(Res.string.files_compress_zip),
                                icon = Icons.Filled.Archive
                            ) { viewModel.compressSelectedToZip() }
                        )
                    }
                    if (viewModel.type != CollectionType.FAVORITES) {
                        add(
                            MenuAction(
                                label = stringResource(Res.string.common_add_favorites),
                                icon = Icons.Filled.Star
                            ) { viewModel.favoriteSelected(true) }
                        )
                    }
                    if (selection.isNotEmpty()) {
                        add(
                            MenuAction(
                                label = stringResource(Res.string.files_add_to_shelf),
                                icon = Icons.Filled.BookmarkAdd
                            ) { viewModel.shelfSelected() }
                        )
                    }
                    if (viewModel.type.category == null) {
                        add(
                            MenuAction(
                                label = stringResource(
                                    Res.string.collection_remove_from,
                                    stringResource(viewModel.type.titleRes)
                                ),
                                icon = Icons.Filled.RemoveCircleOutline
                            ) { viewModel.removeFromCollection() }
                        )
                    }
                    add(
                        MenuAction(
                            label = stringResource(Res.string.properties_title),
                            icon = Icons.Outlined.Info
                        ) { viewModel.showSelectionProperties() }
                    )
                    add(
                        MenuAction(
                            label = stringResource(Res.string.common_move_trash),
                            icon = Icons.Filled.Delete
                        ) { confirmTrash = true }
                    )
                }
                SideEffect { selectionMenuActions = selectionActions }
                PaneBar(
                    title = if (selectionMode) {
                        com.drdisagree.teledrive.presentation.components
                            .selectionHeaderText(
                                com.drdisagree.teledrive.presentation.components
                                    .selectionHeaderParts(
                                        folderCount = folderSelection.size,
                                        totals = selectionTotals
                                    ),
                                selectedItems = selectionCount
                            )
                    } else {
                        stringResource(viewModel.type.titleRes)
                    },
                    navigationIcon = {
                        TooltipIconButton(
                            tooltip = if (selectionMode) {
                                stringResource(Res.string.common_clear_selection)
                            } else {
                                stringResource(Res.string.common_back)
                            },
                            onClick = {
                                if (selectionMode) viewModel.clearSelection() else onBack()
                            }
                        ) {
                            Icon(
                                imageVector = if (selectionMode) {
                                    Icons.Filled.Close
                                } else {
                                    Icons.AutoMirrored.Filled.ArrowBack
                                },
                                contentDescription = if (selectionMode) {
                                    stringResource(Res.string.common_clear_selection)
                                } else {
                                    stringResource(Res.string.common_back)
                                }
                            )
                        }
                    },
                    actions = buildList {
                        if (!selectionMode) {
                            add(
                                PaneAction(
                                    label = stringResource(Res.string.app_search_files),
                                    icon = Icons.Filled.Search,
                                    onClick = onOpenSearch
                                )
                            )
                            add(
                                sortPaneAction(
                                    current = sort.first,
                                    direction = sort.second,
                                    onSelect = viewModel::setSort
                                )
                            )
                            add(
                                PaneAction(
                                    label = stringResource(Res.string.files_view_grid),
                                    icon = Icons.Filled.GridView,
                                    selected = gridView
                                ) {
                                    viewModel.setViewMode(
                                        com.drdisagree.teledrive.domain.model.ViewMode.GRID
                                    )
                                }
                            )
                            add(
                                PaneAction(
                                    label = stringResource(Res.string.files_view_list),
                                    icon = Icons.Filled.ViewList,
                                    selected = !gridView && !detailsView
                                ) {
                                    viewModel.setViewMode(
                                        com.drdisagree.teledrive.domain.model.ViewMode.LIST
                                    )
                                }
                            )
                            add(
                                PaneAction(
                                    label = stringResource(Res.string.files_view_details),
                                    icon = Icons.Filled.TableRows,
                                    selected = detailsView
                                ) {
                                    viewModel.setViewMode(
                                        com.drdisagree.teledrive.domain.model.ViewMode.DETAILS
                                    )
                                }
                            )
                            if (missingCount > 0) {
                                add(
                                    PaneAction(
                                        label = stringResource(
                                            Res.string.collection_offline_download_missing
                                        ),
                                        icon = Icons.Filled.CloudDownload,
                                        onClick = viewModel::downloadMissing
                                    )
                                )
                            }
                            add(
                                PaneAction(
                                    label = stringResource(Res.string.common_select),
                                    icon = Icons.Filled.CheckBoxOutlineBlank,
                                    onClick = viewModel::startSelectionMode
                                )
                            )
                        } else {
                            add(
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
                                }
                            )
                            if (selectionCount > 0 &&
                                viewModel.type.category == null
                            ) {
                                add(
                                    PaneAction(
                                        label = stringResource(
                                            Res.string.collection_remove_from,
                                            stringResource(viewModel.type.titleRes)
                                        ),
                                        icon = Icons.Filled.RemoveCircleOutline,
                                        onClick = viewModel::removeFromCollection
                                    )
                                )
                            }
                            if (selectionCount > 0) {
                                add(
                                    PaneAction(
                                        label = stringResource(Res.string.common_move_trash),
                                        icon = Icons.Filled.Delete
                                    ) { confirmTrash = true }
                                )
                            }
                        }
                    },
                    extraOverflow = if (selectionMode) {
                        listOf(
                            MenuAction(
                                label = stringResource(Res.string.files_invert_selection),
                                icon = Icons.Filled.SwapHoriz,
                                onClick = viewModel::invertSelection
                            )
                        ) + if (selectionCount > 0) selectionActions else emptyList()
                    } else {
                        emptyList()
                    }
                )
                // Subtype filters inside category sections (#20):
                // PDF/HTML in Documents, APK in Other files, ZIP in
                // Archives. One slim chip row, tap again to clear.
                val subtypeFilters = viewModel.type.category?.let { category ->
                    com.drdisagree.teledrive.domain.model.SubtypeFilters.forCategory(category)
                }.orEmpty()
                if (subtypeFilters.isNotEmpty() && !selectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = subtype == null,
                            onClick = { viewModel.setSubtype(null) },
                            label = { Text(stringResource(Res.string.collection_subtype_all)) }
                        )
                        subtypeFilters.forEach { filter ->
                            FilterChip(
                                selected = subtype?.id == filter.id,
                                onClick = { viewModel.setSubtype(filter) },
                                label = { Text(filter.label) }
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (files.isInitialLoad) {
            CollectionSkeleton(
                columns = if (gridView) viewState.gridSize else 1,
                contentPadding = PaddingValues(
                    start = if (gridView) 12.dp else 8.dp,
                    end = if (gridView) 12.dp else 8.dp,
                    top = (if (gridView) 12.dp else 8.dp) +
                        padding.calculateTopPadding(),
                    bottom = (if (gridView) 12.dp else 8.dp) +
                        padding.calculateBottomPadding()
                ),
                horizontalSpacing = if (gridView) 10.dp else 0.dp,
                verticalSpacing = if (gridView) 10.dp else 0.dp
            )
            return@Scaffold
        }
        if (files.itemCount == 0 && folders.isEmpty()) {
            if (subtype != null) {
                EmptyState(
                    icon = Icons.Filled.Search,
                    title = stringResource(Res.string.app_no_results),
                    description = subtype?.label,
                    actionLabel = stringResource(
                        Res.string.gallery_clear_filters
                    ),
                    onAction = { viewModel.setSubtype(null) },
                    modifier = Modifier.padding(padding)
                )
            } else {
                EmptyState(
                    icon = viewModel.type.icon,
                    title = stringResource(
                        Res.string.collection_empty_title,
                        stringResource(viewModel.type.titleRes).lowercase()
                    ),
                    description = stringResource(viewModel.type.emptyMessageRes),
                    modifier = Modifier.padding(padding)
                )
            }
            return@Scaffold
        }
        // A subtype filter narrows to files of that kind; folders
        // would only be noise while it is on.
        val visibleFolders = if (subtype == null) folders else emptyList()
        val idsAt: (Collection<Int>) -> Pair<List<String>, List<String>> = { indices ->
            val folderIds = mutableListOf<String>()
            val fileIds = mutableListOf<String>()
            for (index in indices) {
                if (index < visibleFolders.size) {
                    folderIds += visibleFolders[index].id
                } else {
                    val fileIndex = index - visibleFolders.size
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
            itemDragEnabled = LocalItemDragState.current != null,
            onBandStart = viewModel::startBandSelection,
            onBandHits = { hits ->
                val (fileIds, folderIds) = idsAt(hits)
                viewModel.extendRangeSelection(fileIds, folderIds)
            },
            onBandEnd = viewModel::endRangeSelection,
            onEmptyClick = viewModel::clearSelection,
            moveZone = { _, local, size -> isRowMoveZone(local, size) }
        )
        val keyboard = rememberKeyboardCollection(listState)
        // Tile cap: a saved 3-column choice on a wide window made
        // giant tiles (the Archives category's huge pink squares).
        // Same cap Gallery already applies; the chosen count wins
        // whenever it keeps tiles sane.
        val gridColumns = com.drdisagree.teledrive.presentation.components
            .galleryColumns(
                viewState.gridSize,
                (gridWidthPx / androidx.compose.ui.platform.LocalDensity
                    .current.density).toInt(),
            )
        val gridKeyboard = rememberKeyboardCollection(gridState, gridColumns)
        val gridDragSelect = rememberDragSelect(
            gridState = gridState,
            onStart = viewModel::startRangeSelection,
            onRange = { range ->
                val (fileIds, folderIds) = idsAt(range.toList())
                viewModel.extendRangeSelection(fileIds, folderIds)
            },
            onEnd = viewModel::endRangeSelection,
            selectionMode = selectionMode,
            itemDragEnabled = LocalItemDragState.current != null,
            onBandStart = viewModel::startBandSelection,
            onBandHits = { hits ->
                val (fileIds, folderIds) = idsAt(hits)
                viewModel.extendRangeSelection(fileIds, folderIds)
            },
            onBandEnd = viewModel::endRangeSelection,
            onEmptyClick = viewModel::clearSelection,
            moveZone = { _, local, size -> isTileMoveZone(local, size) }
        )
        val toggleAt: (Int) -> Unit = { index ->
            if (index < visibleFolders.size) {
                viewModel.toggleFolderSelection(visibleFolders[index].id)
            } else {
                files.peek(index - visibleFolders.size)?.let { viewModel.toggleSelection(it.id) }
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
                if (index < visibleFolders.size) null
                else files.peek(index - visibleFolders.size)
            },
            sortField = sort.first,
            sortDirection = sort.second,
            onOpenFull = { file -> onOpenFile(file.id, previewSequence) },
            onClosed = {
                if (gridView) gridKeyboard.refocusCurrent() else keyboard.refocusCurrent()
            },
            toggleAt = toggleAt,
            sequence = { previewSequence }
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
                if (index < visibleFolders.size) {
                    viewModel.requestRenameFolder(visibleFolders[index])
                } else {
                    files.peek(index - visibleFolders.size)?.let(viewModel::requestRenameFile)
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
        val itemDragState = LocalItemDragState.current
        fun Modifier.dragFromCollection(
            fileId: String?,
            folderId: String?,
            name: String
        ): Modifier {
            val state = itemDragState ?: return this
            val fileIds = if (fileId != null && fileId in selection) {
                selection.toList()
            } else {
                listOfNotNull(fileId)
            }
            val folderIds = if (folderId != null && folderId in folderSelection) {
                folderSelection.toList()
            } else {
                listOfNotNull(folderId)
            }
            return itemDragSource(
                state,
                moveZone = { local, size ->
                    if (gridView) isTileMoveZone(local, size)
                    else isRowMoveZone(local, size)
                }
            ) {
                DragPayload(
                    label = name,
                    count = fileIds.size + folderIds.size,
                    onDropFolder = { target, operation ->
                        viewModel.dropItems(
                            fileIds, folderIds, target,
                            copy = operation == DragOperation.COPY
                        )
                    },
                    onDropTrash = { viewModel.trashItems(fileIds, folderIds) }
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    gridWidthPx = size.width
                }
                .pinchZoom(
                    onZoomIn = viewModel::zoomIn,
                    onZoomOut = viewModel::zoomOut
                )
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
                modifier = Modifier.fillMaxSize(),
                edgeControlsTopPadding =
                    padding.calculateTopPadding() + 8.dp
            ) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(gridColumns),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    .keyboardCollection(
                        gridKeyboard,
                        visibleFolders.size + files.itemCount,
                        shortcuts
                    )
                    .middleMouseAutoscroll(gridState)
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
                    count = visibleFolders.size,
                    key = { "folder-${folders[it].id}" }
                ) { index ->
                    val folder = visibleFolders[index]
                    FolderGridItem(
                        folder = folder,
                        pillNumber = index + 1,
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
                            .selectionClick(
                                onToggle = { selectionAnchor.toggle(index, toggleAt) },
                                onRange = {
                                    selectionAnchor.range(index, toggleAt, selectRange)
                                }
                            )
                            .onDesktopContextClickAt { offset ->
                                viewModel.selectFolderForContext(folder.id)
                                contextMenuAnchor.openAt(offset)
                            }
                            .dragFromCollection(null, folder.id, folder.name)
                    )
                }
                items(
                    count = files.itemCount,
                    key = files.itemKey { it.id }
                ) { index ->
                    val file = files[index]
                    if (file == null) {
                        // Paging placeholder keeps tile geometry (R6):
                        // composing nothing collapsed the cell.
                        Column {
                            Box(
                                modifier = Modifier.fillMaxWidth()
                                    .aspectRatio(1f)
                                    .background(
                                        MaterialTheme.colorScheme
                                            .surfaceContainerLow
                                    )
                            )
                            Spacer(Modifier.height(36.dp))
                        }
                        return@items
                    }
                    FileGridItem(
                        file = file,
                        pillNumber = visibleFolders.size + index + 1,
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
                            .keyboardCollectionItem(gridKeyboard, visibleFolders.size + index)
                            .selectionClick(
                                onToggle = {
                                    selectionAnchor.toggle(visibleFolders.size + index, toggleAt)
                                },
                                onRange = {
                                    selectionAnchor.range(
                                        visibleFolders.size + index, toggleAt, selectRange
                                    )
                                }
                            )
                            .onDesktopContextClickAt { offset ->
                                viewModel.selectFileForContext(file.id)
                                contextMenuAnchor.openAt(offset)
                            }
                            .dragFromCollection(file.id, null, file.name)
                    )
                }
            }
            }
            CursorAnchoredActionMenu(
                anchor = contextMenuAnchor,
                actions = selectionMenuActions
            )
            PublishShellStatus(
                owner = "collection-${viewModel.type.name}",
                status = {
                    ShellStatus(
                        itemCount = visibleFolders.size + maxOf(totalCount, files.observedItemCount),
                        selectedCount = selectionCount,
                        selectedBytes = selectionTotals.totalBytes,
                        note = subtype?.label
                    )
                }
            )
            return@Scaffold
        }
        com.drdisagree.teledrive.presentation.components.LayoutZoomDensity(
            viewState.layoutZoom
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .keyboardCollection(keyboard, visibleFolders.size + files.itemCount, shortcuts)
                .middleMouseAutoscroll(listState)
                .then(dragSelect),
            contentPadding = PaddingValues(
                start = 8.dp,
                end = 8.dp,
                top = 8.dp,
                bottom = 8.dp + padding.calculateBottomPadding()
            )
        ) {
            itemsIndexed(visibleFolders, key = { _, it -> "folder-${it.id}" }) { index, folder ->
                FolderRow(
                    folder = folder,
                    pillNumber = index + 1,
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
                        .selectionClick(
                            onToggle = { selectionAnchor.toggle(index, toggleAt) },
                            onRange = { selectionAnchor.range(index, toggleAt, selectRange) }
                        )
                        .onDesktopContextClickAt { offset -> viewModel.selectFolderForContext(folder.id); contextMenuAnchor.openAt(offset) }
                        .dragFromCollection(null, folder.id, folder.name)
                )
            }
            items(
                count = files.itemCount,
                key = files.itemKey { it.id }
            ) { index ->
                val file = files[index]
                if (file == null) {
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .height(if (detailsView) 84.dp else 64.dp)
                    )
                    return@items
                }
                if (detailsView) {
                    FileDetailsItem(
                        file = file,
                        pillNumber = visibleFolders.size + index + 1,
                        selected = file.id in selection,
                        selectionMode = selectionMode,
                        onClick = {
                            if (selectionMode) viewModel.toggleSelection(file.id)
                            else onOpenFile(file.id, previewSequence)
                        },
                        onLongClick = { viewModel.toggleSelection(file.id) },
                        onToggleSelection = { viewModel.toggleSelection(file.id) },
                        modifier = Modifier
                            .keyboardCollectionItem(keyboard, visibleFolders.size + index)
                            .selectionClick(
                                onToggle = {
                                    selectionAnchor.toggle(visibleFolders.size + index, toggleAt)
                                },
                                onRange = {
                                    selectionAnchor.range(
                                        visibleFolders.size + index, toggleAt, selectRange
                                    )
                                }
                            )
                            .onDesktopContextClickAt { offset ->
                                viewModel.selectFileForContext(file.id)
                                contextMenuAnchor.openAt(offset)
                            }
                            .dragFromCollection(file.id, null, file.name)
                    )
                    return@items
                }
                FileListItem(
                    file = file,
                    pillNumber = visibleFolders.size + index + 1,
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
                        .keyboardCollectionItem(keyboard, visibleFolders.size + index)
                        .selectionClick(
                            onToggle = {
                                selectionAnchor.toggle(visibleFolders.size + index, toggleAt)
                            },
                            onRange = {
                                selectionAnchor.range(
                                    visibleFolders.size + index, toggleAt, selectRange
                                )
                            }
                        )
                        .onDesktopContextClickAt { offset -> viewModel.selectFileForContext(file.id); contextMenuAnchor.openAt(offset) }
                        .dragFromCollection(file.id, null, file.name)
                )
            }
        }
        DesktopVerticalScrollbar(
            state = listState,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
        )
        DesktopScrollEdgeControls(
            state = listState,
            modifier = Modifier.align(Alignment.TopEnd).padding(
                end = 14.dp,
                top = padding.calculateTopPadding() + 8.dp
            )
        )
        }
        CursorAnchoredActionMenu(
            anchor = contextMenuAnchor,
            actions = selectionMenuActions
        )
        PublishShellStatus(
            owner = "collection-${viewModel.type.name}",
            status = {
                ShellStatus(
                    itemCount = visibleFolders.size + maxOf(totalCount, files.observedItemCount),
                    selectedCount = selectionCount,
                    selectedBytes = selectionTotals.totalBytes,
                    note = subtype?.label
                )
            }
        )
        }
    }
}

