package com.drdisagree.teledrive.presentation.gallery

import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Link
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VisibilityOff
import com.drdisagree.teledrive.presentation.components.MenuAction
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.resources.files_compress_zip
import com.drdisagree.teledrive.resources.common_make_available_offline
import com.drdisagree.teledrive.resources.common_organize
import com.drdisagree.teledrive.resources.common_remove_from_offline
import com.drdisagree.teledrive.resources.common_storage_actions
import com.drdisagree.teledrive.resources.files_archive
import com.drdisagree.teledrive.resources.files_hide
import com.drdisagree.teledrive.resources.preview_remove_favorites
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.Alignment
import androidx.compose.material3.SnackbarHostState
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.components.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.components.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.FileInfoSheet
import com.drdisagree.teledrive.presentation.components.SelectionPropertiesSheet
import com.drdisagree.teledrive.presentation.components.LocalAndroidLayout
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.RegisterWindowSelectAll
import com.drdisagree.teledrive.presentation.components.TextInputFocusTracker
import com.drdisagree.teledrive.presentation.components.collectionCommandShortcuts
import com.drdisagree.teledrive.presentation.components.rememberCollectionCommandFocusRequester
import com.drdisagree.teledrive.presentation.components.trackTextInputFocus
import com.drdisagree.teledrive.resources.common_create
import com.drdisagree.teledrive.resources.gallery_new_album
import com.drdisagree.teledrive.presentation.files.FolderPickerHost
import com.drdisagree.teledrive.presentation.platform.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.resources.collection_favorites_title
import com.drdisagree.teledrive.resources.collection_offline_title
import com.drdisagree.teledrive.resources.common_free_space
import com.drdisagree.teledrive.resources.common_select
import com.drdisagree.teledrive.resources.common_share
import com.drdisagree.teledrive.resources.files_add_to_shelf
import androidx.compose.material.icons.filled.BookmarkAdd
import com.drdisagree.teledrive.resources.files_copy
import com.drdisagree.teledrive.resources.files_sort
import com.drdisagree.teledrive.resources.files_copy_files
import com.drdisagree.teledrive.resources.files_copy_link
import com.drdisagree.teledrive.resources.files_copy_here
import com.drdisagree.teledrive.resources.files_copy_to
import com.drdisagree.teledrive.resources.files_delete_local
import com.drdisagree.teledrive.resources.files_delete_local_copies
import com.drdisagree.teledrive.resources.files_move_to
import com.drdisagree.teledrive.resources.files_only_files_verified_telegram
import com.drdisagree.teledrive.resources.info_details
import com.drdisagree.teledrive.resources.properties_title
import com.drdisagree.teledrive.resources.preview_share_chooser_title
import com.drdisagree.teledrive.resources.files_move_here
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.rememberFolderLocation
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed as listItemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_add_favorites
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_confirm_trash_count_title
import com.drdisagree.teledrive.resources.common_deselect_all
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.common_rename_file
import com.drdisagree.teledrive.resources.common_restore_trash_emptied
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.files_invert_selection
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.common_upload
import com.drdisagree.teledrive.resources.date_days_ago
import com.drdisagree.teledrive.resources.date_today
import com.drdisagree.teledrive.resources.date_yesterday
import com.drdisagree.teledrive.resources.gallery_albums_appear_organise_media
import com.drdisagree.teledrive.resources.gallery_no_albums
import com.drdisagree.teledrive.resources.gallery_no_media
import com.drdisagree.teledrive.resources.gallery_photos_videos_appear_here
import com.drdisagree.teledrive.resources.app_no_results
import com.drdisagree.teledrive.resources.gallery_clear_filters
import com.drdisagree.teledrive.resources.gallery_clear_search
import com.drdisagree.teledrive.resources.gallery_filter_backed_up
import com.drdisagree.teledrive.resources.gallery_filter_no_thumbnail
import com.drdisagree.teledrive.resources.gallery_filter_not_backed_up
import com.drdisagree.teledrive.resources.gallery_filter_with_thumbnail
import com.drdisagree.teledrive.resources.gallery_search_hint
import com.drdisagree.teledrive.resources.gallery_search_hint_albums
import com.drdisagree.teledrive.resources.gallery_search_hint_photos
import com.drdisagree.teledrive.resources.gallery_search_hint_songs
import com.drdisagree.teledrive.resources.gallery_search_hint_songs_folders
import com.drdisagree.teledrive.resources.gallery_search_hint_videos
import com.drdisagree.teledrive.resources.gallery_audio_mode_all
import com.drdisagree.teledrive.resources.gallery_audio_mode_folders
import com.drdisagree.teledrive.resources.gallery_audio_no_folder_match
import com.drdisagree.teledrive.resources.gallery_audio_no_folders
import com.drdisagree.teledrive.resources.gallery_audio_no_folders_hint
import com.drdisagree.teledrive.resources.gallery_audio_play_all
import com.drdisagree.teledrive.resources.gallery_audio_play_all_subfolders
import com.drdisagree.teledrive.resources.gallery_audio_shuffle
import com.drdisagree.teledrive.resources.gallery_audio_shuffle_all
import com.drdisagree.teledrive.resources.gallery_audio_shuffle_subfolders
import com.drdisagree.teledrive.resources.gallery_audio_songs_here
import com.drdisagree.teledrive.resources.gallery_audio_subfolders
import com.drdisagree.teledrive.resources.gallery_no_audio
import com.drdisagree.teledrive.resources.gallery_audio_appear_here
import com.drdisagree.teledrive.domain.model.AlbumSortField
import com.drdisagree.teledrive.domain.model.AudioGalleryMode
import com.drdisagree.teledrive.domain.model.SortDirection
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import com.drdisagree.teledrive.resources.gallery_title
import com.drdisagree.teledrive.resources.nav_gallery
import com.drdisagree.teledrive.domain.model.MediaAlbum
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.presentation.common.DayBucket
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.isInitialLoad
import com.drdisagree.teledrive.presentation.common.observedItemCount
import com.drdisagree.teledrive.presentation.components.RefreshableContent
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.FileGridItem
import com.drdisagree.teledrive.presentation.components.FileListItem
import com.drdisagree.teledrive.presentation.components.RenameDialog
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.onDesktopContextClickAt
import com.drdisagree.teledrive.presentation.components.CursorAnchoredActionMenu
import com.drdisagree.teledrive.presentation.components.rememberContextMenuAnchor
import com.drdisagree.teledrive.presentation.components.PaneAction
import com.drdisagree.teledrive.presentation.components.PaneBar
import com.drdisagree.teledrive.presentation.components.sortPaneAction
import com.drdisagree.teledrive.presentation.components.PublishShellStatus
import com.drdisagree.teledrive.presentation.components.ShellStatus
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TableRows
import com.drdisagree.teledrive.resources.common_refresh
import com.drdisagree.teledrive.resources.files_view_details
import com.drdisagree.teledrive.resources.files_view_grid
import com.drdisagree.teledrive.resources.files_view_list
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.pinchZoom
import com.drdisagree.teledrive.presentation.components.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.adaptiveGridMinTileDp
import com.drdisagree.teledrive.presentation.components.galleryColumns
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.rememberToolbarLift
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.FileDropArea
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.presentation.preview.rememberDirectLookPreview
import com.drdisagree.teledrive.presentation.common.rememberPosition
import com.drdisagree.teledrive.presentation.components.skeleton.CollectionSkeleton
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer

@Composable
private fun DayHeaderRow(dayStartMillis: Long, modifier: Modifier = Modifier) {
    Text(
        text = when (val bucket = Formatters.dayBucket(dayStartMillis)) {
            DayBucket.Today -> stringResource(Res.string.date_today)
            DayBucket.Yesterday -> stringResource(Res.string.date_yesterday)
            is DayBucket.DaysAgo -> stringResource(Res.string.date_days_ago, bucket.days)
            is DayBucket.Absolute -> bucket.text
        },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .semantics { heading() }
            .padding(start = 4.dp, top = 12.dp, bottom = 4.dp)
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GalleryTabSelector(
    selected: GalleryTab,
    onSelect: (GalleryTab) -> Unit,
    itemCount: Int? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        GalleryTab.entries.forEachIndexed { index, tab ->
            ToggleButton(
                checked = tab == selected,
                onCheckedChange = { onSelect(tab) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    GalleryTab.entries.lastIndex ->
                        ButtonGroupDefaults.connectedTrailingButtonShapes()

                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = stringResource(tab.labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        // The count stays visible even when the header is compact
        // (#24: clicked counts were hidden by the small header).
        if (itemCount != null) {
            Text(
                // A16: a bare "187" said nothing — label what it counts.
                text = itemCount.toString() + " items",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

@Composable
private fun AudioFolderSortMenu(
    expanded: Boolean,
    current: AlbumSortField,
    direction: SortDirection,
    onDismiss: () -> Unit,
    onSelect: (AlbumSortField, SortDirection) -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        AlbumSortField.entries.forEach { field ->
            DropdownMenuItem(
                text = {
                    Text(
                        when (field) {
                            AlbumSortField.NAME -> "Name"
                            AlbumSortField.SIZE -> "Size"
                            AlbumSortField.DATE_MODIFIED -> "Date modified"
                            AlbumSortField.DATE_ADDED -> "Date added"
                            AlbumSortField.ITEM_COUNT -> "Item count"
                        } + if (field == current) "  ✓" else ""
                    )
                },
                onClick = { onSelect(field, direction) }
            )
        }
        DropdownMenuItem(
            text = {
                Text(
                    "Ascending" +
                        if (direction == SortDirection.ASCENDING) "  ✓" else ""
                )
            },
            onClick = { onSelect(current, SortDirection.ASCENDING) }
        )
        DropdownMenuItem(
            text = {
                Text(
                    "Descending" +
                        if (direction == SortDirection.DESCENDING) "  ✓" else ""
                )
            },
            onClick = { onSelect(current, SortDirection.DESCENDING) }
        )
    }
}

/**
 * Subfolders inside an audio folder (2.1.19): a 2-column vertical
 * grid riding the same scroll as the songs below it — never the
 * sideways row. Audio cards carry no "N Album" badge.
 */
@Composable
private fun AudioSubfolderGrid(
    children: List<AudioFolderNode>,
    selectionMode: Boolean,
    selectedIds: Set<String>,
    onToggle: (String) -> Unit,
    onOpen: (AudioFolderNode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        children.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { child ->
                    AlbumCard(
                        album = child.toCardAlbum(),
                        pillNumber = null,
                        onClick = {
                            val id = child.folderId
                            if (selectionMode && id != null) {
                                onToggle(id)
                            } else {
                                onOpen(child)
                            }
                        },
                        selectionMode = selectionMode,
                        selected = child.folderId
                            ?.let(selectedIds::contains) == true,
                        onSelectionChange = child.folderId?.let { id ->
                            { checked: Boolean ->
                                if (checked != (id in selectedIds)) {
                                    onToggle(id)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AlbumGrid(
    albums: List<MediaAlbum>,
    columns: Int,
    viewMode: ViewMode,
    bottomPadding: Dp,
    onOpenAlbum: (MediaAlbum) -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    selectionMode: Boolean = false,
    selectedIds: Set<String> = emptySet(),
    onToggleAlbum: (String) -> Unit = {},
    emptyTitle: String? = null,
    emptyDescription: String? = null,
    audioCards: Boolean = false
) {
    if (albums.isEmpty()) {
        EmptyState(
            icon = Icons.Outlined.PhotoLibrary,
            title = emptyTitle ?: stringResource(Res.string.gallery_no_albums),
            description = emptyDescription
                ?: stringResource(Res.string.gallery_albums_appear_organise_media)
        )
        return
    }
    if (viewMode == ViewMode.LIST) {
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        val listKeyboard = rememberKeyboardCollection(listState)
        DesktopVerticalScrollContainer(
            state = listState,
            modifier = Modifier.fillMaxSize()
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .keyboardCollection(listKeyboard, albums.size),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 12.dp,
                bottom = 12.dp + bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listItemsIndexed(
                albums,
                key = { _, album -> album.folderId ?: UNFILED_ALBUM_KEY }
            ) { index, album ->
                AlbumListItem(
                    album = album,
                    pillNumber = if (audioCards) null else index + 1,
                    onClick = {
                        val id = album.folderId
                        if (selectionMode && id != null) onToggleAlbum(id)
                        else onOpenAlbum(album)
                    },
                    selectionMode = selectionMode,
                    selected = album.folderId?.let(selectedIds::contains) == true,
                    onSelectionChange = album.folderId?.let { id ->
                        { checked: Boolean ->
                            if (checked != (id in selectedIds)) onToggleAlbum(id)
                        }
                    },
                    modifier = Modifier
                        .keyboardCollectionItem(listKeyboard, index)

                )
            }
        }
        }
        return
    }
    val gridState = rememberLazyGridState()
    val keyboard = rememberKeyboardCollection(gridState, columns)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Pane width, Adaptive min tile (albums default 5); the
        // 44dp scrollbar/chevron gutter is inside the pane.
        val paneDp = maxWidth.value.toInt()
        keyboard.columns = galleryColumns(
            columns, paneDp, defaultGridSize = 5, paddingDp = 68
        )
        val minTile = adaptiveGridMinTileDp(
            paneDp, columns, defaultGridSize = 5, paddingDp = 68
        )
    DesktopVerticalScrollContainer(
        state = gridState,
        modifier = Modifier.fillMaxSize()
    ) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minTile.dp),
        modifier = Modifier
            .fillMaxSize()
            .keyboardCollection(keyboard, albums.size)
            .pinchZoom(onZoomIn = onZoomIn, onZoomOut = onZoomOut),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 12.dp,
            bottom = 12.dp + bottomPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(
            albums,
            key = { _, album -> album.folderId ?: UNFILED_ALBUM_KEY }
        ) { index, album ->
            AlbumCard(
                album = album,
                pillNumber = if (audioCards) null else index + 1,
                onClick = {
                    val id = album.folderId
                    if (selectionMode && id != null) onToggleAlbum(id)
                    else onOpenAlbum(album)
                },
                selectionMode = selectionMode,
                selected = album.folderId?.let(selectedIds::contains) == true,
                onSelectionChange = album.folderId?.let { id ->
                    { checked: Boolean ->
                        if (checked != (id in selectedIds)) onToggleAlbum(id)
                    }
                },
                modifier = Modifier
                    .keyboardCollectionItem(keyboard, index)

            )
        }
    }
    }
    }
}

private const val UNFILED_ALBUM_KEY = "__unfiled__"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenAlbum: (MediaAlbum) -> Unit = {},
    onOpenAudioFolder: (AudioFolderNode) -> Unit = {},
    onBack: (() -> Unit)? = null,
    viewModel: GalleryViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selectionModeEnabled by viewModel.selectionModeEnabled.collectAsStateWithLifecycle()
    val selectionMode = state.selectionMode || selectionModeEnabled
    val touchSelection =
        LocalPlatformCapabilities.current.supportsTouchSelectionActionBar
    val media = viewModel.pagedMedia.collectAsLazyPagingItems()
    // Item 15 live numbering: media only, day headers do not count.
    val mediaNumbers = remember(media.itemSnapshotList) {
        var count = 0
        media.itemSnapshotList.items.map { item ->
            if (item is GalleryListItem.Media) ++count else 0
        }
    }
    val audioFoldersRoot = state.tab == GalleryTab.AUDIO &&
        !state.isAlbumView && !state.isAudioFolderView &&
        state.audioMode == AudioGalleryMode.FOLDERS
    var showFolderSortMenu by remember { mutableStateOf(false) }
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    var confirmTrash by remember { mutableStateOf(false) }
    var showCreateAlbum by remember { mutableStateOf(false) }
    val contextMenuAnchor = rememberContextMenuAnchor()
    var selectionMenuActions by remember { mutableStateOf<List<MenuAction>>(emptyList()) }
    var showMovePicker by remember { mutableStateOf(false) }
    var showCopyPicker by remember { mutableStateOf(false) }
    var confirmDeleteLocal by remember { mutableStateOf(false) }
    var advancedFiltersExpanded by remember { mutableStateOf(false) }
    val galleryFiltersScrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val renameTarget by viewModel.renameTarget.collectAsStateWithLifecycle()
    val infoTarget by viewModel.infoTarget.collectAsStateWithLifecycle()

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

    val deleteConsentLauncher = LocalDeleteConsentLauncher.current
    LaunchedEffect(Unit) {
        viewModel.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(request) { granted ->
                if (granted) viewModel.retryLocalCopyRemoval()
            }
        }
    }

    // Window-level Ctrl+A (see WindowSelectAllRegistry); the search
    // field keeps its own select-all-text meaning through the tracker.
    val searchFocus = remember { TextInputFocusTracker() }
    val selectAllRegistration = RegisterWindowSelectAll(
        isTextInputFocused = { searchFocus.anyFocused },
        onToggleSelectAll = { viewModel.toggleSelectAll(); true }
    )
    val commandFocusRequester = rememberCollectionCommandFocusRequester()

    if (showCreateAlbum) {
        RenameDialog(
            title = stringResource(Res.string.gallery_new_album),
            initialValue = "",
            confirmLabel = stringResource(Res.string.common_create),
            onConfirm = {
                showCreateAlbum = false
                viewModel.createAlbum(it)
            },
            onDismiss = { showCreateAlbum = false }
        )
    }

    if (showMovePicker) {
        FolderPickerHost(
            title = stringResource(Res.string.files_move_to),
            confirmLabel = stringResource(Res.string.files_move_here),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            onConfirm = { target ->
                showMovePicker = false
                viewModel.moveSelected(target)
            },
            onDismiss = { showMovePicker = false }
        )
    }

    if (showCopyPicker) {
        FolderPickerHost(
            title = stringResource(Res.string.files_copy_to),
            confirmLabel = stringResource(Res.string.files_copy_here),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            onConfirm = { target ->
                showCopyPicker = false
                viewModel.copySelected(target)
            },
            onDismiss = { showCopyPicker = false }
        )
    }

    if (showCreateAlbum) {
        RenameDialog(
            title = stringResource(Res.string.gallery_new_album),
            initialValue = "",
            confirmLabel = stringResource(Res.string.common_create),
            onConfirm = { name ->
                showCreateAlbum = false
                viewModel.createAlbum(name)
            },
            onDismiss = { showCreateAlbum = false }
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

    infoTarget?.let { file ->
        FileInfoSheet(
            file = file,
            folderPath = rememberFolderLocation(file.folderId, viewModel::folderPath),
            onDismiss = viewModel::dismissInfo
        )
    }

    if (confirmDeleteLocal) {
        ConfirmDialog(
            title = stringResource(Res.string.files_delete_local_copies),
            message = stringResource(Res.string.files_only_files_verified_telegram),
            confirmLabel = stringResource(Res.string.files_delete_local),
            destructive = true,
            onConfirm = {
                confirmDeleteLocal = false
                viewModel.deleteLocalCopies()
            },
            onDismiss = { confirmDeleteLocal = false }
        )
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

    AppBackHandler(enabled = selectionMode) { viewModel.clearSelection() }

    val mediaListState = rememberSaveable(state.tab, saver = LazyListState.Saver) {
        LazyListState()
    }
    val allSelected by viewModel.allSelected.collectAsStateWithLifecycle()
    val previewSequence by viewModel.previewSequence.collectAsStateWithLifecycle()
    val mediaGridState = rememberSaveable(state.tab, saver = LazyGridState.Saver) {
        LazyGridState()
    }
    val scrolled = if (state.viewMode == ViewMode.LIST) mediaListState else mediaGridState
    if (state.viewMode == ViewMode.LIST) {
        mediaListState.rememberPosition(viewModel.listPosition, media.itemCount)
    } else {
        mediaGridState.rememberPosition(viewModel.listPosition, media.itemCount)
    }
    val lifted by rememberToolbarLift(scrolled)

    FileDropArea(onDropped = { references -> viewModel.importDropped(references) }) {
    Scaffold(
        snackbarHost = {
            BottomBarSnackbarHost(
                hostState = snackbarHostState,
                applyInset = !selectionMode
            )
        },
        topBar = {
            if (selectionMode) {
                val storage = buildList {
                    if (state.capabilities.canDownload) {
                        add(
                            MenuAction(
                                label = stringResource(Res.string.common_download),
                                icon = Icons.Filled.Download
                            ) { viewModel.downloadSelected() }
                        )
                    }
                    if (state.capabilities.canUpload) {
                        add(
                            MenuAction(
                                label = stringResource(Res.string.common_upload),
                                icon = Icons.Filled.Upload
                            ) { viewModel.uploadSelected() }
                        )
                    }
                    if (state.capabilities.canFreeUpSpace) {
                        add(
                            MenuAction(
                                label = stringResource(Res.string.common_free_space),
                                icon = Icons.Filled.CleaningServices
                            ) { confirmDeleteLocal = true }
                        )
                    }
                }
                val organize = buildList {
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
                            label = stringResource(Res.string.files_hide),
                            icon = Icons.Filled.VisibilityOff
                        ) { viewModel.hideSelected(true) }
                    )
                    add(
                        MenuAction(
                            label = stringResource(Res.string.files_archive),
                            icon = Icons.Filled.Archive
                        ) { viewModel.archiveSelected(true) }
                    )
                }
                val actions = buildList {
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
                            label = stringResource(Res.string.files_add_to_shelf),
                            icon = Icons.Filled.BookmarkAdd
                        ) { viewModel.shelfSelected() }
                    )
                    add(
                        MenuAction(
                            label = stringResource(Res.string.files_compress_zip),
                            icon = Icons.Filled.Archive
                        ) { viewModel.compressSelectedToZip() }
                    )
                    add(
                        MenuAction(
                            label = stringResource(Res.string.files_copy),
                            icon = Icons.Filled.ContentCopy
                        ) { showCopyPicker = true }
                    )
                    add(
                        MenuAction(
                            label = if (state.selection.size == 1) {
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
                    if (state.selection.size > 1) {
                        add(
                            MenuAction(
                                label = stringResource(Res.string.properties_title),
                                icon = Icons.Outlined.Info
                            ) { viewModel.showInfoForSelection() }
                        )
                    }
                    if (state.selection.size == 1) {
                        add(
                            MenuAction(
                                label = stringResource(Res.string.info_details),
                                icon = Icons.Outlined.Info
                            ) { viewModel.showInfoForSelection() }
                        )
                        add(
                            MenuAction(
                                label = stringResource(Res.string.common_rename),
                                icon = Icons.Filled.DriveFileRenameOutline
                            ) { viewModel.requestRenameSelected() }
                        )
                    }
                    add(
                        MenuAction(
                            label = stringResource(Res.string.files_move_to),
                            icon = Icons.AutoMirrored.Filled.DriveFileMove
                        ) { showMovePicker = true }
                    )
                    if (storage.isNotEmpty()) {
                        add(
                            MenuAction(
                                label = stringResource(Res.string.common_storage_actions),
                                icon = Icons.Filled.Storage,
                                children = storage
                            )
                        )
                    }
                    add(
                        MenuAction(
                            label = stringResource(Res.string.common_organize),
                            icon = Icons.Filled.Tune,
                            children = organize
                        )
                    )
                    add(
                        MenuAction(
                            label = stringResource(Res.string.common_move_trash),
                            icon = Icons.Filled.DeleteOutline
                        ) { confirmTrash = true }
                    )
                }
                SideEffect { selectionMenuActions = actions }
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
                    actions = buildList {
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
                        if (state.selection.isNotEmpty()) {
                            add(
                                PaneAction(
                                    label = "Generate thumbnails",
                                    icon = Icons.Outlined.PhotoLibrary,
                                    onClick = viewModel::generateThumbnails
                                )
                            )
                            add(
                                PaneAction(
                                    label = stringResource(Res.string.common_move_trash),
                                    icon = Icons.Filled.DeleteOutline
                                ) { confirmTrash = true }
                            )
                        }
                    },
                    extraOverflow = listOf(
                        MenuAction(
                            label = stringResource(Res.string.files_invert_selection),
                            icon = Icons.Filled.SwapHoriz,
                            onClick = viewModel::invertSelection
                        )
                    ) + actions
                )
            } else {
                PaneBar(
                    title = state.albumTitle ?: stringResource(Res.string.gallery_title),
                    navigationIcon = onBack?.let { back ->
                        {
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.common_back),
                                onClick = back
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(Res.string.common_back)
                                )
                            }
                        }
                    },
                    actions = buildList {
                        if (state.tab == GalleryTab.ALBUMS && !state.isAlbumView) {
                            add(
                                PaneAction(
                                    label = stringResource(Res.string.gallery_new_album),
                                    icon = Icons.Filled.CreateNewFolder
                                ) { showCreateAlbum = true }
                            )
                        } else {
                            add(
                                PaneAction(
                                    label = stringResource(Res.string.common_select),
                                    icon = Icons.Filled.CheckBoxOutlineBlank,
                                    onClick = viewModel::startSelectionMode
                                )
                            )
                        }
                        add(
                            PaneAction(
                                label = stringResource(Res.string.files_view_grid),
                                icon = Icons.Filled.GridView,
                                selected = state.viewMode == ViewMode.GRID
                            ) { viewModel.setViewMode(ViewMode.GRID) }
                        )
                        add(
                            PaneAction(
                                label = stringResource(Res.string.files_view_list),
                                icon = Icons.Filled.ViewList,
                                selected = state.viewMode == ViewMode.LIST
                            ) { viewModel.setViewMode(ViewMode.LIST) }
                        )
                        add(
                            PaneAction(
                                label = stringResource(Res.string.files_view_details),
                                icon = Icons.Filled.TableRows,
                                selected = state.viewMode == ViewMode.DETAILS
                            ) { viewModel.setViewMode(ViewMode.DETAILS) }
                        )
                        if (state.viewMode == ViewMode.GRID && !LocalAndroidLayout.current) {
                            add(
                                PaneAction(
                                    label = "Increase gallery thumbnail size",
                                    icon = Icons.Filled.ZoomIn
                                ) {
                                    if (state.tab == GalleryTab.ALBUMS &&
                                        !state.isAlbumView
                                    ) {
                                        viewModel.zoomAlbumsIn()
                                    } else {
                                        viewModel.zoomIn()
                                    }
                                }
                            )
                            add(
                                PaneAction(
                                    label = "Decrease gallery thumbnail size",
                                    icon = Icons.Filled.ZoomOut
                                ) {
                                    if (state.tab == GalleryTab.ALBUMS &&
                                        !state.isAlbumView
                                    ) {
                                        viewModel.zoomAlbumsOut()
                                    } else {
                                        viewModel.zoomOut()
                                    }
                                }
                            )
                        }
                        add(
                            sortPaneAction(
                                current = state.sortField,
                                direction = state.sortDirection,
                                onSelect = viewModel::setSort
                            )
                        )
                        add(
                            PaneAction(
                                label = "Generate thumbnails",
                                icon = Icons.Outlined.PhotoLibrary,
                                onClick = viewModel::generateThumbnails
                            )
                        )
                        add(
                            PaneAction(
                                label = stringResource(Res.string.common_refresh),
                                icon = Icons.Filled.Refresh,
                                onClick = viewModel::refresh
                            )
                        )
                    }
                )
            }
        }
    ) { padding ->
        var tabsVisible by remember { mutableStateOf(true) }
        val mediaScrolls by remember(scrolled) {
            derivedStateOf { scrolled.canScrollForward || scrolled.canScrollBackward }
        }
        LaunchedEffect(state.tab) { tabsVisible = true }
        LaunchedEffect(mediaScrolls) { if (!mediaScrolls) tabsVisible = true }
        val tabScrollConnection = remember {
            object : NestedScrollConnection {
                @Suppress("SameReturnValue")
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (!mediaScrolls) return Offset.Zero
                    when {
                        available.y < -TAB_SCROLL_THRESHOLD -> tabsVisible = false
                        available.y > TAB_SCROLL_THRESHOLD -> tabsVisible = true
                    }
                    return Offset.Zero
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .nestedScroll(tabScrollConnection)
                .collectionCommandShortcuts(
                    focusRequester = commandFocusRequester,
                    onSelectAll = {
                        if (searchFocus.anyFocused) false
                        else { viewModel.toggleSelectAll(); true }
                    },
                    onCopy = {
                        if (searchFocus.anyFocused) false
                        else viewModel.copyToClipboardSelected()
                    },
                    onCut = {
                        if (searchFocus.anyFocused) false
                        else viewModel.cutSelected()
                    },
                    onPaste = { if (searchFocus.anyFocused) false else viewModel.paste() },
                    onNewFolder = {
                        if (searchFocus.anyFocused) false
                        else { showCreateAlbum = true; true }
                    },
                    onDelete = {
                        if (!searchFocus.anyFocused && viewModel.hasSelection()) {
                            confirmTrash = true
                            true
                        } else {
                            false
                        }
                    },
                    onSurfaceActivated = { selectAllRegistration.activate() },
                    requestFocusOnPress = false
                )
        ) {
            if (!selectionMode && !state.headerCollapsed) {
                com.drdisagree.teledrive.presentation.components
                    .AppSearchField(
                    value = state.filters.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    placeholder = stringResource(
                        when {
                            state.isAudioFolderView || audioFoldersRoot ->
                                Res.string.gallery_search_hint_songs_folders
                            state.tab == GalleryTab.AUDIO ->
                                Res.string.gallery_search_hint_songs
                            state.tab == GalleryTab.ALBUMS && !state.isAlbumView ->
                                Res.string.gallery_search_hint_albums
                            state.tab == GalleryTab.PHOTOS ->
                                Res.string.gallery_search_hint_photos
                            state.tab == GalleryTab.VIDEOS ->
                                Res.string.gallery_search_hint_videos
                            else -> Res.string.gallery_search_hint
                        }
                    ),
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = stringResource(
                                Res.string.gallery_search_hint
                            )
                        )
                    },
                    trailingIcon = if (state.filters.searchQuery.isNotEmpty()) {
                        {
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.gallery_clear_search),
                                onClick = { viewModel.setSearchQuery("") }
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(Res.string.gallery_clear_search)
                                )
                            }
                        }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .trackTextInputFocus(searchFocus)
                )
            }

            if (!selectionMode && !state.headerCollapsed &&
                state.tab != GalleryTab.ALBUMS && !audioFoldersRoot &&
                !state.isAudioFolderView
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(galleryFiltersScrollState)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.tab == GalleryTab.AUDIO && !state.isAlbumView) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                scope.launch {
                                    viewModel.audioShuffleAllTarget()
                                        ?.let { (id, sequence) ->
                                            onOpenFile(id, sequence)
                                        }
                                }
                            },
                            label = {
                                Text(
                                    stringResource(
                                        Res.string.gallery_audio_shuffle_all
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Shuffle, contentDescription = null)
                            }
                        )
                    }
                    FilterChip(
                        selected = state.filters.favoritesOnly,
                        onClick = { viewModel.setFavoritesFilter(!state.filters.favoritesOnly) },
                        label = { Text(stringResource(Res.string.collection_favorites_title)) }
                    )
                    FilterChip(
                        selected = state.filters.availableOfflineOnly,
                        onClick = { viewModel.setOfflineFilter(!state.filters.availableOfflineOnly) },
                        label = { Text(stringResource(Res.string.collection_offline_title)) }
                    )
                    FilterChip(
                        selected = state.filters.backedUpOnly,
                        onClick = { viewModel.setBackedUpFilter(!state.filters.backedUpOnly) },
                        label = { Text(stringResource(Res.string.gallery_filter_backed_up)) }
                    )
                    FilterChip(
                        selected = state.filters.notBackedUpOnly,
                        onClick = { viewModel.setNotBackedUpFilter(!state.filters.notBackedUpOnly) },
                        label = { Text(stringResource(Res.string.gallery_filter_not_backed_up)) }
                    )
                    FilterChip(
                        selected = state.filters.missingThumbnailOnly,
                        onClick = {
                            viewModel.setMissingThumbnailFilter(!state.filters.missingThumbnailOnly)
                        },
                        label = { Text(stringResource(Res.string.gallery_filter_no_thumbnail)) }
                    )
                    FilterChip(
                        selected = state.filters.withThumbnailOnly,
                        onClick = {
                            viewModel.setWithThumbnailFilter(!state.filters.withThumbnailOnly)
                        },
                        label = { Text(stringResource(Res.string.gallery_filter_with_thumbnail)) }
                    )
                    FilterChip(
                        selected = advancedFiltersExpanded,
                        onClick = { advancedFiltersExpanded = !advancedFiltersExpanded },
                        label = { Text("Advanced filters") }
                    )
                    if (state.hasActiveFilters) {
                        TextButton(onClick = viewModel::clearFilters) {
                            Text(stringResource(Res.string.gallery_clear_filters))
                        }
                    }
                }
            }

            if (!selectionMode && state.filters.missingThumbnailOnly &&
                state.tab != GalleryTab.ALBUMS
            ) {
                // A16: these tiles are placeholders, not thumbnails —
                // say so, and put generation right here.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "These have no thumbnail yet — the grey tiles " +
                            "are placeholders, not pictures.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = viewModel::generateThumbnails) {
                        Text("Generate thumbnails")
                    }
                }
            }

            if (!selectionMode && !state.headerCollapsed && advancedFiltersExpanded &&
                state.tab != GalleryTab.ALBUMS && !audioFoldersRoot &&
                !state.isAudioFolderView
            ) {
                // One slim row (field test #29: this was ~140dp of
                // chrome). Small fields, no helper paragraph; the
                // placeholders say the format.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = state.filters.extensionQuery,
                        onValueChange = { viewModel.setAdvancedFilters(extension = it) },
                        modifier = Modifier.width(110.dp).height(56.dp),
                        singleLine = true,
                        label = { Text("Extension") },
                        placeholder = { Text("jpg") },
                        textStyle = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = state.filters.minSizeMb,
                        onValueChange = { viewModel.setAdvancedFilters(minSizeMb = it) },
                        modifier = Modifier.width(110.dp).height(56.dp),
                        singleLine = true,
                        label = { Text("Min MB") },
                        textStyle = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = state.filters.maxSizeMb,
                        onValueChange = { viewModel.setAdvancedFilters(maxSizeMb = it) },
                        modifier = Modifier.width(110.dp).height(56.dp),
                        singleLine = true,
                        label = { Text("Max MB") },
                        textStyle = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = state.filters.modifiedAfterDate,
                        onValueChange = {
                            viewModel.setAdvancedFilters(modifiedAfterDate = it)
                        },
                        modifier = Modifier.width(150.dp).height(56.dp),
                        singleLine = true,
                        label = { Text("From") },
                        placeholder = { Text("YYYY-MM-DD") },
                        textStyle = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = state.filters.modifiedBeforeDate,
                        onValueChange = {
                            viewModel.setAdvancedFilters(modifiedBeforeDate = it)
                        },
                        modifier = Modifier.width(150.dp).height(56.dp),
                        singleLine = true,
                        label = { Text("To") },
                        placeholder = { Text("YYYY-MM-DD") },
                        textStyle = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (!state.isAlbumView && !state.isAudioFolderView) {
                AnimatedVisibility(
                    visible = !state.headerCollapsed,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    GalleryTabSelector(
                        selected = state.tab,
                        onSelect = viewModel::setTab,
                        itemCount = media.observedItemCount
                    )
                }
            }

            if (state.tab == GalleryTab.AUDIO && !state.isAlbumView &&
                !state.isAudioFolderView && !selectionMode
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.audioMode == AudioGalleryMode.ALL,
                        onClick = { viewModel.setAudioMode(AudioGalleryMode.ALL) },
                        label = {
                            Text(stringResource(Res.string.gallery_audio_mode_all))
                        }
                    )
                    FilterChip(
                        selected = state.audioMode == AudioGalleryMode.FOLDERS,
                        onClick = {
                            viewModel.setAudioMode(AudioGalleryMode.FOLDERS)
                        },
                        label = {
                            Text(
                                stringResource(
                                    Res.string.gallery_audio_mode_folders
                                )
                            )
                        }
                    )
                    if (audioFoldersRoot) {
                        Box {
                            TextButton(onClick = { showFolderSortMenu = true }) {
                                Text(stringResource(Res.string.files_sort))
                            }
                            AudioFolderSortMenu(
                                expanded = showFolderSortMenu,
                                current = state.audioFolderSortField,
                                direction = state.audioFolderSortDirection,
                                onDismiss = { showFolderSortMenu = false },
                                onSelect = { field, direction ->
                                    showFolderSortMenu = false
                                    viewModel.setAudioFolderSort(field, direction)
                                }
                            )
                        }
                    }
                }
            }

            // vc233: the manual Hide/Show filters strip. It stays
            // where he left it; scrolling never changes it.
            if (!selectionMode) {
                TextButton(
                    onClick = viewModel::toggleHeaderCollapsed,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (state.headerCollapsed) "Show filters" else "Hide filters",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (state.tab == GalleryTab.ALBUMS && !state.isAlbumView) {
                if (!state.loaded || !state.albumsLoaded) {
                    CollectionSkeleton(
                        columns = state.albumGridSize,
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 12.dp,
                            bottom = 12.dp + padding.calculateBottomPadding() +
                                    LocalBottomBarInset.current
                        ),
                        horizontalSpacing = 10.dp,
                        verticalSpacing = 10.dp,
                        item = { brush -> AlbumCardSkeleton(brush) }
                    )
                    return@Column
                }
                AlbumGrid(
                    albums = state.albums,
                    columns = state.albumGridSize,
                    viewMode = state.viewMode,
                    bottomPadding = padding.calculateBottomPadding() + LocalBottomBarInset.current,
                    onOpenAlbum = onOpenAlbum,
                    onZoomIn = viewModel::zoomAlbumsIn,
                    onZoomOut = viewModel::zoomAlbumsOut
                )
                return@Column
            }


            if (audioFoldersRoot) {
                if (!state.audioFoldersLoaded) {
                    Box(modifier = Modifier.fillMaxSize())
                    return@Column
                }
                val tree = state.audioTree
                val query = state.filters.searchQuery
                val searchingFolders = query.isNotBlank()
                val nodes = when {
                    tree == null -> emptyList()
                    searchingFolders -> tree.search(query)
                    else -> sortAudioFolderNodes(
                        tree.roots,
                        state.audioFolderSortField,
                        state.audioFolderSortDirection
                    )
                }
                if (searchingFolders) {
                    // Search works like Files search (2.1.19):
                    // matching folders first, then the matching
                    // songs themselves in the media list below —
                    // never a folder-only dead end.
                    if (nodes.isNotEmpty()) {
                        Text(
                            stringResource(
                                Res.string.gallery_audio_subfolders
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(
                                horizontal = 16.dp, vertical = 4.dp
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp)
                        ) {
                            nodes.forEach { node ->
                                OutlinedButton(
                                    onClick = { onOpenAudioFolder(node) }
                                ) {
                                    Text(
                                        node.name + " (" +
                                            node.subtreeCount + ")",
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        "Songs",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(
                            horizontal = 16.dp, vertical = 4.dp
                        )
                    )
                } else {
                val nodeByCardId = nodes.associateBy { it.folderId }
                AlbumGrid(
                    albums = nodes.map {
                        it.toCardAlbum(searchResult = searchingFolders)
                    },
                    columns = state.albumGridSize,
                    viewMode = state.viewMode,
                    bottomPadding = padding.calculateBottomPadding() +
                        LocalBottomBarInset.current,
                    onOpenAlbum = { album ->
                        nodeByCardId[album.folderId]?.let(onOpenAudioFolder)
                    },
                    onZoomIn = viewModel::zoomAlbumsIn,
                    onZoomOut = viewModel::zoomAlbumsOut,
                    selectionMode = selectionMode,
                    selectedIds = state.albumSelection,
                    onToggleAlbum = viewModel::toggleAlbumSelection,
                    emptyTitle = stringResource(
                        Res.string.gallery_audio_no_folders
                    ),
                    emptyDescription = stringResource(
                        Res.string.gallery_audio_no_folders_hint
                    ),
                    audioCards = true
                )
                return@Column
                }
            }

            val audioChildren = if (state.isAudioFolderView) {
                sortAudioFolderNodes(
                    state.audioTree?.childrenOf(state.audioFolderId)
                        .orEmpty()
                        .filter {
                            state.filters.searchQuery.isBlank() ||
                                it.name.contains(
                                    state.filters.searchQuery,
                                    ignoreCase = true
                                )
                        },
                    state.audioFolderSortField,
                    state.audioFolderSortDirection
                )
            } else {
                emptyList()
            }
            if (state.isAudioFolderView) {
                val tree = state.audioTree
                val node = tree?.node(state.audioFolderId)
                val query = state.filters.searchQuery
                val children = audioChildren
                val directCount = node?.directCount ?: 0
                val subtreeOnly = directCount == 0 && children.isNotEmpty()
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    val crumbs = tree?.breadcrumb(state.audioFolderId).orEmpty()
                    if (crumbs.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            crumbs.forEachIndexed { index, crumb ->
                                if (index > 0) {
                                    Text(
                                        " / ",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        if (index < crumbs.lastIndex) {
                                            onOpenAudioFolder(crumb)
                                        }
                                    }
                                ) {
                                    Text(
                                        crumb.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    if (node != null && !node.isDriveRoot) {
                        Text(
                            stringResource(
                                Res.string.gallery_audio_songs_here,
                                node.directCount,
                                (node.subtreeCount - node.directCount)
                                    .coerceAtLeast(0)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    viewModel.audioFolderPlayTarget(
                                        shuffle = false, subtree = subtreeOnly
                                    )?.let { (id, sequence) ->
                                        onOpenFile(id, sequence)
                                    }
                                }
                            },
                            enabled = directCount > 0 || subtreeOnly
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Text(
                                stringResource(
                                    if (subtreeOnly) {
                                        Res.string
                                            .gallery_audio_play_all_subfolders
                                    } else {
                                        Res.string.gallery_audio_play_all
                                    }
                                )
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    viewModel.audioFolderPlayTarget(
                                        shuffle = true, subtree = subtreeOnly
                                    )?.let { (id, sequence) ->
                                        onOpenFile(id, sequence)
                                    }
                                }
                            },
                            enabled = directCount > 0 || subtreeOnly
                        ) {
                            Icon(Icons.Filled.Shuffle, contentDescription = null)
                            Text(
                                stringResource(
                                    if (subtreeOnly) {
                                        Res.string
                                            .gallery_audio_shuffle_subfolders
                                    } else {
                                        Res.string.gallery_audio_shuffle
                                    }
                                )
                            )
                        }
                    }
                    if (children.isNotEmpty() &&
                        state.filters.searchQuery.isBlank()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                stringResource(
                                    Res.string.gallery_audio_subfolders
                                ),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Box {
                                TextButton(
                                    onClick = { showFolderSortMenu = true }
                                ) {
                                    Text(stringResource(Res.string.files_sort))
                                }
                                AudioFolderSortMenu(
                                    expanded = showFolderSortMenu,
                                    current = state.audioFolderSortField,
                                    direction = state.audioFolderSortDirection,
                                    onDismiss = { showFolderSortMenu = false },
                                    onSelect = { field, direction ->
                                        showFolderSortMenu = false
                                        viewModel.setAudioFolderSort(
                                            field, direction
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            val mediaIdAt: (Int) -> String? = { index ->
                (media.peek(index) as? GalleryListItem.Media)?.file?.id
            }
            val listDragSelect = rememberDragSelect(
                listState = mediaListState,
                onStart = viewModel::startRangeSelection,
                onRange = { range ->
                    viewModel.extendRangeSelection(range.mapNotNull(mediaIdAt))
                },
                onEnd = viewModel::endRangeSelection,
                selectionMode = selectionMode,
                isItem = { index ->
                    index < media.itemCount && media.peek(index) is GalleryListItem.Media
                },
                onBandStart = viewModel::startBandSelection,
                onBandHits = { hits ->
                    viewModel.extendRangeSelection(hits.mapNotNull(mediaIdAt))
                },
                onBandEnd = viewModel::endRangeSelection,
                onEmptyClick = viewModel::clearSelection
            )
            val gridDragSelect = rememberDragSelect(
                gridState = mediaGridState,
                onStart = viewModel::startRangeSelection,
                onRange = { range ->
                    viewModel.extendRangeSelection(range.mapNotNull(mediaIdAt))
                },
                onEnd = viewModel::endRangeSelection,
                selectionMode = selectionMode,
                isItem = { index ->
                    index < media.itemCount && media.peek(index) is GalleryListItem.Media
                },
                onBandStart = viewModel::startBandSelection,
                onBandHits = { hits ->
                    viewModel.extendRangeSelection(hits.mapNotNull(mediaIdAt))
                },
                onBandEnd = viewModel::endRangeSelection,
                onEmptyClick = viewModel::clearSelection
            )
            val isMedia: (Int) -> Boolean = { index ->
                index < media.itemCount && media.peek(index) is GalleryListItem.Media
            }
            val listKeyboard = rememberKeyboardCollection(mediaListState, isItem = isMedia)
            val gridKeyboard = rememberKeyboardCollection(mediaGridState, state.gridSize, isMedia)
            val selectIfNone: (Int) -> Unit = { index ->
                if (!selectionMode) mediaIdAt(index)?.let(viewModel::toggleSelection)
            }
            val toggleAt: (Int) -> Unit = { index ->
                mediaIdAt(index)?.let(viewModel::toggleSelection)
            }
            val selectionAnchor = rememberSelectionAnchor()
            val selectRange: (IntRange) -> Unit = { range ->
                viewModel.startRangeSelection()
                viewModel.extendRangeSelection(range.mapNotNull(mediaIdAt))
                viewModel.endRangeSelection()
            }
            val previewAt = rememberDirectLookPreview(
                fileAt = { index -> (media.peek(index) as? GalleryListItem.Media)?.file },
                sortField = state.sortField,
                sortDirection = state.sortDirection,
                onOpenFull = { file -> onOpenFile(file.id, previewSequence) },
                onClosed = {
                    if (state.viewMode == ViewMode.LIST) {
                        listKeyboard.refocusCurrent()
                    } else {
                        gridKeyboard.refocusCurrent()
                    }
                },
                toggleAt = toggleAt,
                sequence = { previewSequence }
            )
            val shortcuts = CollectionShortcuts(
                onToggleSelect = toggleAt,
                onSelectAll = viewModel::toggleSelectAll,
                onPreview = previewAt,
                onDelete = { index ->
                    selectIfNone(index)
                    if (viewModel.hasSelection()) confirmTrash = true
                },
                onRename = { index -> mediaIdAt(index)?.let(viewModel::requestRename) },
                onCopy = { index ->
                    selectIfNone(index)
                    viewModel.copyToClipboardSelected()
                },
                onCut = { index ->
                    selectIfNone(index)
                    viewModel.cutSelected()
                },
                onPaste = { viewModel.paste() },
                onNewFolder = { showCreateAlbum = true },
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onBack = onBack,
                onClear = if (selectionMode) viewModel::clearSelection else null,
                onExtendSelection = { range, reset ->
                    if (reset) viewModel.startRangeSelection()
                    viewModel.extendRangeSelection(range.mapNotNull(mediaIdAt))
                }
            )
            RefreshableContent(
                isRefreshing = refreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    media.isInitialLoad || !state.loaded -> {
                        val list = state.viewMode == ViewMode.LIST
                        val edge = if (list) 8.dp else 12.dp
                        GallerySkeleton(
                            columns = state.gridSize,
                            list = list,
                            contentPadding = PaddingValues(
                                start = edge,
                                end = edge,
                                top = edge,
                                bottom = edge + padding.calculateBottomPadding() +
                                        LocalBottomBarInset.current
                            )
                        )
                    }

                    state.isAudioFolderView && media.itemCount == 0 &&
                        audioChildren.isNotEmpty() ->
                        Column(
                            modifier = Modifier.fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp)
                        ) {
                            AudioSubfolderGrid(
                                children = audioChildren,
                                selectionMode = selectionMode,
                                selectedIds = state.albumSelection,
                                onToggle = viewModel::toggleAlbumSelection,
                                onOpen = onOpenAudioFolder
                            )
                        }

                    media.itemCount == 0 -> if (state.hasActiveFilters &&
                        !state.isAudioFolderView
                    ) {
                        EmptyState(
                            icon = Icons.Outlined.Photo,
                            title = stringResource(Res.string.app_no_results),
                            actionLabel = stringResource(
                                Res.string.gallery_clear_filters
                            ),
                            onAction = viewModel::clearFilters
                        )
                    } else if (state.tab == GalleryTab.AUDIO) {
                        EmptyState(
                            icon = Icons.Outlined.Photo,
                            title = stringResource(Res.string.gallery_no_audio),
                            description = stringResource(
                                Res.string.gallery_audio_appear_here
                            )
                        )
                    } else {
                        EmptyState(
                            icon = Icons.Outlined.Photo,
                            title = stringResource(Res.string.gallery_no_media),
                            description = stringResource(
                                Res.string.gallery_photos_videos_appear_here
                            )
                        )
                    }

                    state.viewMode != ViewMode.GRID ->
                        com.drdisagree.teledrive.presentation.components.LayoutZoomDensity(
                            state.layoutZoom
                        ) {
                        DesktopVerticalScrollContainer(
                        state = mediaListState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                        state = mediaListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .keyboardCollection(
                                listKeyboard,
                                media.itemCount,
                                shortcuts,
                                label = stringResource(Res.string.nav_gallery)
                            )
                            .pinchZoom(
                                onZoomIn = viewModel::zoomIn,
                                onZoomOut = viewModel::zoomOut
                            )
                            .middleMouseAutoscroll(mediaListState)
                            .then(listDragSelect),
                        contentPadding = PaddingValues(
                            start = 8.dp,
                            end = 8.dp,
                            top = 8.dp,
                            bottom = 8.dp + padding.calculateBottomPadding() + LocalBottomBarInset.current
                        )
                    ) {
                        if (state.isAudioFolderView &&
                            audioChildren.isNotEmpty() &&
                            state.filters.searchQuery.isBlank()
                        ) {
                            item(key = "audio-subfolders") {
                                AudioSubfolderGrid(
                                    children = audioChildren,
                                    selectionMode = selectionMode,
                                    selectedIds = state.albumSelection,
                                    onToggle =
                                        viewModel::toggleAlbumSelection,
                                    onOpen = onOpenAudioFolder
                                )
                            }
                        }
                        items(
                            count = media.itemCount,
                            key = media.itemKey { it.key }
                        ) { index ->
                            when (val item = media[index]) {
                                is GalleryListItem.DayHeader -> DayHeaderRow(
                                    dayStartMillis = item.dayStartMillis,
                                    modifier = Modifier
                                )

                                is GalleryListItem.Media -> {
                                    val file = item.file
                                    if (state.viewMode == ViewMode.DETAILS) {
                                        com.drdisagree.teledrive.presentation.components
                                            .FileDetailsItem(
                                                file = file,
                                                pillNumber = mediaNumbers.getOrNull(index),
                                                generateThumbnail =
                                                    !state.filters.missingThumbnailOnly,
                                                selected = file.id in state.selection,
                                                selectionMode = selectionMode,
                                                onClick = {
                                                    if (selectionMode) {
                                                        viewModel.toggleSelection(file.id)
                                                    } else {
                                                        onOpenFile(file.id, previewSequence)
                                                    }
                                                },
                                                // Mouse long-press must not
                                                // select (2.1.6): selection
                                                // starts by Ctrl/Shift, band
                                                // drag or the Select door.
                                                onLongClick = {
                                                    if (touchSelection) {
                                                        viewModel.toggleSelection(file.id)
                                                    }
                                                },
                                                onToggleSelection = {
                                                    viewModel.toggleSelection(file.id)
                                                },
                                                modifier = Modifier
                                                    .keyboardCollectionItem(
                                                        listKeyboard, index
                                                    )

                                                    .selectionClick(
                                                        onToggle = {
                                                            selectionAnchor.toggle(
                                                                index, toggleAt
                                                            )
                                                        },
                                                        onRange = {
                                                            selectionAnchor.range(
                                                                index, toggleAt, selectRange
                                                            )
                                                        }
                                                    )
                                                    .onDesktopContextClickAt { offset ->
                                                        viewModel.selectForContext(file.id)
                                                        contextMenuAnchor.openAt(offset)
                                                    }
                                            )
                                        return@items
                                    }
                                    FileListItem(
                                        file = file,
                                        pillNumber = mediaNumbers.getOrNull(index),
                                        generateThumbnail =
                                            !state.filters.missingThumbnailOnly,
                                        selected = file.id in state.selection,
                                        selectionMode = selectionMode,
                                        location = rememberFolderLocation(
                                            file.folderId,
                                            viewModel::folderPath
                                        ),
                                        onClick = {
                                            if (selectionMode) {
                                                viewModel.toggleSelection(file.id)
                                            } else {
                                                onOpenFile(file.id, previewSequence)
                                            }
                                        },
                                        onLongClick = {
                                            if (touchSelection) {
                                                viewModel.toggleSelection(file.id)
                                            }
                                        },
                                        onToggleSelection = {
                                            viewModel.toggleSelection(file.id)
                                        },
                                        modifier = Modifier
                                            .keyboardCollectionItem(listKeyboard, index)

                                            .selectionClick(
                                                onToggle = {
                                                    selectionAnchor.toggle(index, toggleAt)
                                                },
                                                onRange = {
                                                    selectionAnchor.range(
                                                        index, toggleAt, selectRange
                                                    )
                                                }
                                            )
                                            .onDesktopContextClickAt { offset ->
                                                viewModel.selectForContext(file.id)
                                                contextMenuAnchor.openAt(offset)
                                            }
                                    )
                                }

                                null -> Box(
                                    modifier = Modifier.fillMaxWidth()
                                        .height(64.dp)
                                )
                            }
                        }
                    }
                    }

                        }
                    else -> BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        // Pane width (not window), Adaptive min
                        // tile (media default 6, 6dp spacing, 44dp
                        // gutter); keyboard columns are the same
                        // arithmetic, one truth.
                        val paneDp = maxWidth.value.toInt()
                        gridKeyboard.columns = galleryColumns(
                            state.gridSize, paneDp,
                            defaultGridSize = 6, spacingDp = 6,
                            paddingDp = 68
                        )
                        val minTile = adaptiveGridMinTileDp(
                            paneDp, state.gridSize,
                            defaultGridSize = 6, spacingDp = 6,
                            paddingDp = 68
                        )
                        DesktopVerticalScrollContainer(
                        state = mediaGridState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyVerticalGrid(
                        state = mediaGridState,
                        columns = GridCells.Adaptive(minTile.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .keyboardCollection(
                                gridKeyboard,
                                media.itemCount,
                                shortcuts,
                                label = stringResource(Res.string.nav_gallery)
                            )
                            .pinchZoom(
                                onZoomIn = viewModel::zoomIn,
                                onZoomOut = viewModel::zoomOut
                            )
                            .middleMouseAutoscroll(mediaGridState)
                            .then(gridDragSelect),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 12.dp,
                            bottom = 12.dp + padding.calculateBottomPadding() + LocalBottomBarInset.current
                        ),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (state.isAudioFolderView &&
                            audioChildren.isNotEmpty() &&
                            state.filters.searchQuery.isBlank()
                        ) {
                            item(
                                key = "audio-subfolders",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                AudioSubfolderGrid(
                                    children = audioChildren,
                                    selectionMode = selectionMode,
                                    selectedIds = state.albumSelection,
                                    onToggle =
                                        viewModel::toggleAlbumSelection,
                                    onOpen = onOpenAudioFolder
                                )
                            }
                        }
                        items(
                            count = media.itemCount,
                            key = media.itemKey { it.key },
                            span = { index ->
                                if (media.peek(index) is GalleryListItem.DayHeader) {
                                    GridItemSpan(maxLineSpan)
                                } else {
                                    GridItemSpan(1)
                                }
                            }
                        ) { index ->
                            when (val item = media[index]) {
                                is GalleryListItem.DayHeader -> DayHeaderRow(
                                    dayStartMillis = item.dayStartMillis,
                                    modifier = Modifier
                                )

                                is GalleryListItem.Media -> {
                                    val file = item.file
                                    FileGridItem(
                                        file = file,
                                        pillNumber = mediaNumbers.getOrNull(index),
                                        generateThumbnail =
                                            !state.filters.missingThumbnailOnly,
                                        selected = file.id in state.selection,
                                        selectionMode = state.selectionMode,
                                        compact = true,
                                        location = rememberFolderLocation(
                                            file.folderId,
                                            viewModel::folderPath
                                        ),
                                        onClick = {
                                            if (selectionMode) {
                                                viewModel.toggleSelection(file.id)
                                            } else {
                                                onOpenFile(file.id, previewSequence)
                                            }
                                        },
                                        onLongClick = {
                                            if (touchSelection) {
                                                viewModel.toggleSelection(file.id)
                                            }
                                        },
                                        onToggleSelection = {
                                            viewModel.toggleSelection(file.id)
                                        },
                                        modifier = Modifier
                                            .keyboardCollectionItem(gridKeyboard, index)

                                            .selectionClick(
                                                onToggle = {
                                                    selectionAnchor.toggle(index, toggleAt)
                                                },
                                                onRange = {
                                                    selectionAnchor.range(
                                                        index, toggleAt, selectRange
                                                    )
                                                }
                                            )
                                            .onDesktopContextClickAt { offset ->
                                                viewModel.selectForContext(file.id)
                                                contextMenuAnchor.openAt(offset)
                                            }
                                    )
                                }

                                null -> Box(
                                    modifier = Modifier.fillMaxWidth()
                                        .aspectRatio(1f)
                                        .background(
                                            MaterialTheme.colorScheme
                                                .surfaceContainerLow
                                        )
                                )
                            }
                        }
                    }
                    }
                    }
                }
            }
            CursorAnchoredActionMenu(
                anchor = contextMenuAnchor,
                actions = selectionMenuActions
            )
            PublishShellStatus(
                owner = "gallery",
                status = {
                    ShellStatus(
                        itemCount = media.observedItemCount,
                        selectedCount = state.selection.size,
                        selectedBytes = state.capabilities.selectedBytes,
                        note = if (state.filters.missingThumbnailOnly) {
                            "No thumbnail"
                        } else {
                            null
                        }
                    )
                }
            )
        }
    }
    }
}

private const val TAB_SCROLL_THRESHOLD = 6f
