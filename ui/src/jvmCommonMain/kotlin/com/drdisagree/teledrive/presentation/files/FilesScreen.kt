package com.drdisagree.teledrive.presentation.files

import androidx.compose.animation.AnimatedVisibility
import com.drdisagree.teledrive.presentation.components.dialogContentMaxHeight
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.DriveFolderUpload
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.FilterChip
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.drdisagree.teledrive.domain.model.ConflictChoice
import com.drdisagree.teledrive.domain.model.NameConflicts
import com.drdisagree.teledrive.domain.model.ShortcutCatalog
import com.drdisagree.teledrive.presentation.keyboard.FileOperationBus
import com.drdisagree.teledrive.presentation.keyboard.toChord
import com.drdisagree.teledrive.resources.files_conflict_apply_all
import com.drdisagree.teledrive.resources.files_conflict_file
import com.drdisagree.teledrive.resources.files_conflict_folder
import com.drdisagree.teledrive.resources.files_conflict_intro
import com.drdisagree.teledrive.resources.files_conflict_keep_both
import com.drdisagree.teledrive.resources.files_conflict_proceed
import com.drdisagree.teledrive.resources.files_conflict_replace
import com.drdisagree.teledrive.resources.files_conflict_skip
import com.drdisagree.teledrive.resources.files_conflict_title
import com.drdisagree.teledrive.resources.files_undo_action
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.ContextMenuConfig
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.add
import com.drdisagree.teledrive.presentation.common.isInitialLoad
import com.drdisagree.teledrive.presentation.common.observedItemCount
import com.drdisagree.teledrive.presentation.common.load
import com.drdisagree.teledrive.presentation.common.rememberFolderLocation
import com.drdisagree.teledrive.presentation.common.rememberPosition
import com.drdisagree.teledrive.presentation.common.resolve
import com.drdisagree.teledrive.presentation.components.BlockingProgressDialog
import com.drdisagree.teledrive.presentation.components.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.components.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.RegisterWindowSelectAll
import com.drdisagree.teledrive.presentation.components.collectionCommandShortcuts
import com.drdisagree.teledrive.presentation.components.rememberCollectionCommandFocusRequester
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.presentation.components.onDesktopContextClickAt
import com.drdisagree.teledrive.presentation.components.onDesktopEmptySpaceContextClick
import com.drdisagree.teledrive.presentation.components.CursorAnchoredActionMenu
import com.drdisagree.teledrive.presentation.components.rememberContextMenuAnchor
import com.drdisagree.teledrive.presentation.components.PaneAction
import com.drdisagree.teledrive.presentation.components.PaneBar
import com.drdisagree.teledrive.presentation.components.sortPaneAction
import com.drdisagree.teledrive.presentation.components.PublishShellStatus
import com.drdisagree.teledrive.presentation.components.ShellStatus
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll
import androidx.compose.runtime.SideEffect
import com.drdisagree.teledrive.presentation.components.FileGridItem
import com.drdisagree.teledrive.presentation.components.FileInfoSheet
import com.drdisagree.teledrive.presentation.components.FileDetailsItem
import com.drdisagree.teledrive.presentation.components.FileListItem
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.FolderGridItem
import com.drdisagree.teledrive.presentation.components.FolderInfoSheet
import com.drdisagree.teledrive.presentation.components.SelectionPropertiesSheet
import com.drdisagree.teledrive.presentation.components.FolderPickerDialog
import com.drdisagree.teledrive.presentation.components.FolderRow
import com.drdisagree.teledrive.presentation.components.MenuAction
import com.drdisagree.teledrive.presentation.components.RefreshableContent
import com.drdisagree.teledrive.presentation.components.RenameDialog
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.platform.readClipboardImageFile
import com.drdisagree.teledrive.presentation.components.pinchZoom
import com.drdisagree.teledrive.presentation.components.DragPayload
import com.drdisagree.teledrive.presentation.components.LocalItemDragState
import com.drdisagree.teledrive.presentation.components.itemDropTarget
import com.drdisagree.teledrive.presentation.components.itemDragSource
import com.drdisagree.teledrive.presentation.components.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.isRowMoveZone
import com.drdisagree.teledrive.presentation.components.isTileMoveZone
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.rememberToolbarLift
import com.drdisagree.teledrive.presentation.components.galleryColumns
import com.drdisagree.teledrive.presentation.components.skeleton.CollectionSkeleton
import com.drdisagree.teledrive.presentation.components.adaptiveGridMinTileDp
import com.drdisagree.teledrive.resources.app_no_results
import com.drdisagree.teledrive.resources.common_retry
import com.drdisagree.teledrive.resources.files_load_failed
import com.drdisagree.teledrive.resources.gallery_clear_filters
import com.drdisagree.teledrive.presentation.navigation.FabBottomBarInset
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.FileDropArea
import com.drdisagree.teledrive.presentation.platform.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.LocalFileRevealer
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.presentation.platform.LocalFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalInAppFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalInAppMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalNativeFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalMultiFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalInAppMultiFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalNativeMultiFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalNativeMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.LocalMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.PickResult
import com.drdisagree.teledrive.presentation.preview.DirectLookRequest
import com.drdisagree.teledrive.presentation.preview.LocalDirectLookOpener
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.files_add_picker_chosen_subtitle
import com.drdisagree.teledrive.resources.common_add
import com.drdisagree.teledrive.resources.common_add_favorites
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_confirm_trash_count_title
import com.drdisagree.teledrive.resources.common_create
import com.drdisagree.teledrive.resources.common_deselect_all
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.common_free_space
import com.drdisagree.teledrive.resources.common_make_available_offline
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.common_organize
import com.drdisagree.teledrive.resources.common_remove_from_offline
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.common_restore_trash_emptied
import com.drdisagree.teledrive.resources.common_select
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.common_selection_count_size
import com.drdisagree.teledrive.resources.common_share
import com.drdisagree.teledrive.resources.common_storage_actions
import com.drdisagree.teledrive.resources.common_upload
import com.drdisagree.teledrive.resources.files
import com.drdisagree.teledrive.resources.files_add_files
import com.drdisagree.teledrive.resources.files_add_files_windows
import com.drdisagree.teledrive.resources.files_add_folder
import com.drdisagree.teledrive.resources.files_add_folder_windows
import com.drdisagree.teledrive.resources.files_archive
import com.drdisagree.teledrive.resources.files_back_import_appear
import com.drdisagree.teledrive.resources.files_copy
import com.drdisagree.teledrive.resources.files_copy_here
import com.drdisagree.teledrive.resources.files_copy_to
import com.drdisagree.teledrive.resources.files_delete_local
import com.drdisagree.teledrive.resources.files_delete_local_copies
import com.drdisagree.teledrive.resources.files_find_duplicates
import com.drdisagree.teledrive.resources.files_find_duplicates_all
import com.drdisagree.teledrive.resources.files_find_empty_items
import com.drdisagree.teledrive.resources.files_storage_locations
import com.drdisagree.teledrive.resources.files_hide
import com.drdisagree.teledrive.resources.files_move
import com.drdisagree.teledrive.resources.files_move_here
import com.drdisagree.teledrive.resources.files_move_to
import com.drdisagree.teledrive.resources.files_new_folder
import com.drdisagree.teledrive.resources.files_nothing_here_yet
import com.drdisagree.teledrive.resources.files_only_files_verified_telegram
import com.drdisagree.teledrive.resources.files_rename_file
import com.drdisagree.teledrive.resources.files_rename_folder
import com.drdisagree.teledrive.resources.files_add_to_shelf
import com.drdisagree.teledrive.resources.files_batch_rename
import com.drdisagree.teledrive.resources.files_compress_zip
import com.drdisagree.teledrive.resources.files_copy_files
import com.drdisagree.teledrive.resources.files_copy_link
import com.drdisagree.teledrive.resources.files_copy_path
import com.drdisagree.teledrive.resources.files_open_as_playlist
import com.drdisagree.teledrive.resources.files_paste_clipboard
import com.drdisagree.teledrive.resources.files_shelf_clear
import com.drdisagree.teledrive.resources.files_shelf_count
import com.drdisagree.teledrive.resources.files_search
import com.drdisagree.teledrive.resources.files_search_in_folder
import com.drdisagree.teledrive.resources.files_share_destination_confirm
import com.drdisagree.teledrive.resources.files_share_destination_title
import com.drdisagree.teledrive.resources.files_show_in_file_manager
import com.drdisagree.teledrive.resources.files_invert_selection
import com.drdisagree.teledrive.resources.files_view_details
import com.drdisagree.teledrive.resources.files_view_grid
import com.drdisagree.teledrive.resources.files_view_list
import com.drdisagree.teledrive.resources.info_details
import com.drdisagree.teledrive.resources.properties_title
import com.drdisagree.teledrive.resources.note_edit_action
import com.drdisagree.teledrive.resources.nav_files
import com.drdisagree.teledrive.resources.note_new
import com.drdisagree.teledrive.resources.preview_remove_favorites
import com.drdisagree.teledrive.resources.preview_share_chooser_title
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.compose.koinInject
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    ExperimentalComposeUiApi::class
)
@Composable
fun FilesScreen(
    focusFileId: String? = null,
    onOpenFolder: (String) -> Unit,
    onOpenCrumb: (String?) -> Unit,
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSearchInFolder: (String) -> Unit = {},
    onNewNote: (String?) -> Unit,
    onEditNote: (String, String) -> Unit,
    onOpenDuplicates: (String?) -> Unit = {},
    onOpenEmptyItems: (String?) -> Unit = {},
    onBack: (() -> Unit)?,
    viewModel: FilesViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selectionModeEnabled by viewModel.selectionModeEnabled.collectAsStateWithLifecycle()
    // Select button enters selection mode before anything is selected.
    val inSelectionMode = state.selectionMode || selectionModeEnabled
    val renameTarget by viewModel.renameTarget.collectAsStateWithLifecycle()
    val batchRenameTargets by viewModel.batchRenameTargets.collectAsStateWithLifecycle()
    val shelfFiles by viewModel.shelfFiles.collectAsStateWithLifecycle()
    val files = viewModel.pagedFiles.collectAsLazyPagingItems()
    // Status bar counts, collected from the flows themselves at
    // the top of the screen: uiState emissions republish folders/
    // selection without depending on this scope (or the Scaffold
    // content scope the old call sat in) recomposing to refresh a
    // captured lambda, and the snapshotFlow republishes when a
    // paging page lands. The transform re-reads the paging count
    // fresh on either signal, so a page that landed before the
    // folders emission is still counted.
    PublishShellStatus(
        owner = "files",
        statusFlow = remember(viewModel, files) {
            combine(
                viewModel.uiState,
                viewModel.totalCount,
                snapshotFlow { files.observedItemCount }
            ) { ui, total, _ ->
                ShellStatus(
                    itemCount = ui.folders.size + maxOf(total, files.observedItemCount),
                    selectedCount = ui.selectionCount,
                    selectedBytes = ui.capabilities.selectedBytes
                )
            }
        }
    )
    val infoTarget by viewModel.infoTarget.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val allSelected by viewModel.allSelected.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateFolder by remember { mutableStateOf(false) }
    var confirmDeleteLocal by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    var showMovePicker by remember { mutableStateOf(false) }
    var showCopyPicker by remember { mutableStateOf(false) }
    var showShelfPicker by remember { mutableStateOf(false) }
    var shelfMoving by remember { mutableStateOf(true) }
    val contextMenuAnchor = rememberContextMenuAnchor()
    var selectionMenuActions by remember {
        mutableStateOf<List<MenuAction>>(emptyList())
    }
    var confirmTrash by remember { mutableStateOf(false) }
    val uploadPicker = LocalMultiFilePicker.current
    val onPickUploads = {
        uploadPicker.pick { references ->
            if (references.isNotEmpty()) viewModel.importAndUpload(references)
        }
    }
    val folderUploadPicker = LocalFolderPicker.current
    val multiFolderUploadPicker = LocalMultiFolderPicker.current
    val onPickUploadFolder = {
        val multi = multiFolderUploadPicker
        if (multi != null) {
            multi.pickMultiple { references ->
                if (references.isNotEmpty()) viewModel.importAndUpload(references)
            }
        } else {
            folderUploadPicker.pick { result ->
                if (result is PickResult.Picked) {
                    viewModel.importAndUpload(listOf(result.path))
                }
            }
        }
    }
    // Explicit picker variants (parity item 30): desktop offers the
    // built-in picker and the Windows native picker as separate actions.
    val inAppUploadPicker = LocalInAppMultiFilePicker.current
    val inAppFolderUploadPicker = LocalInAppFolderPicker.current
    val inAppMultiFolderUploadPicker = LocalInAppMultiFolderPicker.current
    val nativeUploadPicker = LocalNativeMultiFilePicker.current
    val nativeFolderUploadPicker = LocalNativeFolderPicker.current
    val nativeMultiFolderUploadPicker = LocalNativeMultiFolderPicker.current
    val showPickerChoice = LocalPlatformCapabilities.current.supportsExplicitPickerChoice &&
        inAppUploadPicker != null && inAppFolderUploadPicker != null &&
        nativeUploadPicker != null && nativeFolderUploadPicker != null
    // Plain upload entries use the chosen picker from Settings
    // (Ours/Windows/RustyFiles/Arke) through the classic
    // pickers; only the explicit (Windows) entries bypass it.
    val onPickUploadsInApp = onPickUploads
    val onPickUploadFolderInApp = onPickUploadFolder
    val onPickUploadsNative = {
        nativeUploadPicker?.pick { references ->
            if (references.isNotEmpty()) viewModel.importAndUpload(references)
        }
    }
    val onPickUploadFolderNative = {
        val multi = nativeMultiFolderUploadPicker
        if (multi != null) {
            multi.pickMultiple { references ->
                if (references.isNotEmpty()) viewModel.importAndUpload(references)
            }
        } else {
            nativeFolderUploadPicker?.pick { result ->
                if (result is PickResult.Picked) {
                    viewModel.importAndUpload(listOf(result.path))
                }
            }
        }
    }

    val deleteConsentLauncher = LocalDeleteConsentLauncher.current

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    // Undo prompt (§3.3): a completed move/copy/trash offers its inverse
    // as a snackbar action; the same actions are on Ctrl+Z / Ctrl+Shift+Z
    // through the shortcut registry (key dispatch on the root below).
    val undoPrompt by viewModel.undoPrompt.collectAsStateWithLifecycle()
    val undoActionLabel = stringResource(Res.string.files_undo_action)
    LaunchedEffect(undoPrompt) {
        val prompt = undoPrompt ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = prompt.load(),
            actionLabel = undoActionLabel,
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undo()
        viewModel.dismissUndoPrompt()
    }

    val nameConflicts by viewModel.nameConflicts.collectAsStateWithLifecycle()
    nameConflicts?.let { pending ->
        NameConflictDialog(
            pending = pending,
            onResolve = viewModel::resolveNameConflicts,
            onCancel = viewModel::cancelNameConflicts
        )
    }
    LaunchedEffect(Unit) {
        viewModel.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(request) { granted ->
                if (granted) viewModel.retryLocalCopyRemoval()
            }
        }
    }

    // Storage audit (parity item 37): snapshot + managed-copy removal.
    val storageAuditLoader = koinInject<StorageAuditLoader>()
    val storageAudit by storageAuditLoader.snapshot.collectAsStateWithLifecycle()
    CollectSnackbarMessages(storageAuditLoader.messages, snackbarHostState)
    LaunchedEffect(Unit) {
        storageAuditLoader.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(request) { granted ->
                if (granted) storageAuditLoader.retryLocalCopyRemoval()
            }
        }
    }

    val working by viewModel.working.collectAsStateWithLifecycle()
    working?.let { BlockingProgressDialog(message = it.resolve()) }

    AppBackHandler(enabled = state.selectionMode) { viewModel.clearSelection() }

    // Scroll state keyed by sort/view (2.1.12 ghost fix):
    // a sort or view change starts a fresh state instead of
    // reusing row positions from the old ordering/layout,
    // while per-folder restore still runs through
    // viewModel.listPosition below.
    val gridState = remember(
        state.sortField, state.sortDirection, state.viewMode,
        state.kindFilter
    ) { LazyGridState() }
    gridState.rememberPosition(viewModel.listPosition, state.folders.size + files.itemCount)
    var fabVisible by remember { mutableStateOf(true) }
    val listScrolls by remember {
        derivedStateOf { gridState.canScrollForward || gridState.canScrollBackward }
    }
    LaunchedEffect(listScrolls) { if (!listScrolls) fabVisible = true }
    val fabScrollConnection = remember {
        object : NestedScrollConnection {
            @Suppress("SameReturnValue")
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Scrolling dismisses the toast (2.1.5 share
                // verdict: "I should be able to scroll and make
                // them go away") instead of it sitting over the
                // bottom row until its timer ends.
                if (kotlin.math.abs(available.y) > FAB_SCROLL_THRESHOLD) {
                    snackbarHostState.currentSnackbarData?.dismiss()
                }
                if (!listScrolls) return Offset.Zero
                when {
                    available.y < -FAB_SCROLL_THRESHOLD -> fabVisible = false
                    available.y > FAB_SCROLL_THRESHOLD -> fabVisible = true
                }
                return Offset.Zero
            }
        }
    }
    val lifted by rememberToolbarLift(gridState)

    var highlightedFileId by remember(focusFileId) { mutableStateOf<String?>(null) }
    LaunchedEffect(focusFileId) {
        val target = focusFileId ?: return@LaunchedEffect
        // The effect starts before paging has anything, so wait for the first
        // page rather than giving up on an empty list.
        snapshotFlow { files.itemCount to files.loadState.refresh }
            .first { (count, refresh) -> count > 0 && refresh !is LoadState.Loading }

        var rounds = 0
        while (rounds++ < FOCUS_PAGE_LIMIT) {
            val index = (0 until files.itemCount)
                .firstOrNull { files.peek(it)?.id == target }
            if (index != null) {
                gridState.animateScrollToItem(state.folders.size + index)
                highlightedFileId = target
                delay(FOCUS_HIGHLIGHT_MS.milliseconds)
                highlightedFileId = null
                return@LaunchedEffect
            }
            if (files.loadState.append.endOfPaginationReached) return@LaunchedEffect

            val loaded = files.itemCount
            files[loaded - 1]
            val grew = withTimeoutOrNull(FOCUS_PAGE_WAIT_MS.milliseconds) {
                snapshotFlow { files.itemCount to files.loadState.append.endOfPaginationReached }
                    .first { (count, ended) -> count > loaded || ended }
            }
            if (grew == null) return@LaunchedEffect
        }
    }

    val density = LocalDensity.current
    var snackbarHeight by remember { mutableStateOf(0.dp) }
    val fabLift by animateDpAsState(targetValue = snackbarHeight, label = "fabLift")

    val shortcutBindings by viewModel.shortcutBindings.collectAsStateWithLifecycle()
    // Shell/custom commands reach this screen's undo/redo stacks.
    DisposableEffect(viewModel) {
        val unregister = FileOperationBus.register(
            viewModel,
            undo = { viewModel.undo() },
            redo = { viewModel.redo() }
        )
        onDispose { unregister() }
    }
    // Window-level Ctrl+A: the key must land even when focus sits on
    // toolbar chrome or nowhere (after an Alt-Tab round trip). Files
    // has no inline text field — its inputs live in dialogs, which the
    // dispatcher's dialog-window rule covers.
    val selectAllRegistration = RegisterWindowSelectAll(
        onToggleSelectAll = { viewModel.toggleSelectAll(); true }
    )
    val commandFocusRequester = rememberCollectionCommandFocusRequester()
    FileDropArea(onDropped = { references -> viewModel.importAndUpload(references) }) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // Blank-space right-click opens the Add menu; a
                // left-click anywhere closes it (old-app behaviour).
                .onDesktopEmptySpaceContextClick(
                    onContextClick = { showAddMenu = true },
                    onEmptySpaceClick = { showAddMenu = false }
                )
                .collectionCommandShortcuts(
                    focusRequester = commandFocusRequester,
                    onSelectAll = { viewModel.toggleSelectAll(); true },
                    onCopy = { viewModel.copyToClipboardSelected() },
                    onCut = { viewModel.cutSelected() },
                    onPaste = {
                        if (viewModel.hasClipboardItems()) {
                            viewModel.paste()
                            true
                        } else {
                            false
                        }
                    },
                    onNewFolder = { showCreateFolder = true; true },
                    onDelete = {
                        if (state.selectionCount > 0) {
                            confirmTrash = true
                            true
                        } else {
                            false
                        }
                    },
                    // No inline text editor in this workspace (edit
                    // dialogs are separate windows), so commands win
                    // over row/button children.
                    interceptBeforeChildren = true,
                    onSurfaceActivated = { selectAllRegistration.activate() }
                )
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val chord = event.toChord() ?: return@onPreviewKeyEvent false
                    when (ShortcutCatalog.commandForChord(shortcutBindings, chord)) {
                        ShortcutCatalog.UNDO_FILE_OPERATION -> {
                            viewModel.undo()
                            true
                        }

                        ShortcutCatalog.REDO_FILE_OPERATION -> {
                            viewModel.redo()
                            true
                        }

                        else -> false
                    }
                }
        ) {
            Scaffold(
                snackbarHost = {},
                topBar = {
                    if (inSelectionMode) {
                        val fileRevealer = LocalFileRevealer.current
                        val revealPath = state.capabilities.soleLocalPath
                            ?.takeIf { path -> remember(path) { File(path).exists() } }
                        val editableNote = state.capabilities.canEditNote &&
                                state.selectionCount == 1 &&
                                state.folderSelection.isEmpty()
                        val filesOnly = !state.folderInSelection

                        val organize = buildList {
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

                        val storage = buildList {
                            if (filesOnly && state.capabilities.canUpload) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_upload),
                                        icon = Icons.Filled.Upload
                                    ) { viewModel.uploadSelected() }
                                )
                            }
                            if (filesOnly && state.capabilities.canFreeUpSpace) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_free_space),
                                        icon = Icons.Filled.CleaningServices
                                    ) { confirmDeleteLocal = true }
                                )
                            }
                            add(
                                MenuAction(
                                    label = stringResource(
                                        Res.string.files_storage_locations
                                    ),
                                    icon = Icons.Filled.Storage
                                ) {
                                    storageAuditLoader.inspect(
                                        state.selection.toList(),
                                        state.folderSelection.toList()
                                    )
                                }
                            )
                            if (fileRevealer != null && revealPath != null) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.files_show_in_file_manager),
                                        icon = Icons.Filled.FolderOpen
                                    ) { fileRevealer.reveal(revealPath) }
                                )
                            }
                        }

                        val actions = buildList {
                            // Share works for folders too: the view
                            // model expands them to their files
                            // (2.1.2: "I cannot share folders").
                            run {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_share),
                                    id = ContextMenuConfig.SHARE,
                                        icon = Icons.Filled.Share
                                    ) { viewModel.shareSelected() }
                                )
                            }
                            // Download in the main menu, not buried in
                            // Storage (field test A19). Always present
                            // for a selection; the view model answers
                            // honestly when there is nothing to fetch.
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.common_download),
                                    id = ContextMenuConfig.DOWNLOAD,
                                    icon = Icons.Filled.Download
                                ) { viewModel.downloadSelected() }
                            )
                            // Favorite toggle in the main menu, always
                            // present, Remove shown when all selected
                            // are already favorites (A18).
                            add(
                                MenuAction(
                                    label = stringResource(
                                        if (state.allSelectedFavorite) {
                                            Res.string.preview_remove_favorites
                                        } else {
                                            Res.string.common_add_favorites
                                        }
                                    ),
                                    id = ContextMenuConfig.FAVORITE,
                                    icon = if (state.allSelectedFavorite) {
                                        Icons.Filled.Star
                                    } else {
                                        Icons.Filled.StarOutline
                                    }
                                ) { viewModel.favoriteSelected(!state.allSelectedFavorite) }
                            )
                            if (state.selectionCount == 1) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_rename),
                                    id = ContextMenuConfig.RENAME,
                                        icon = Icons.Filled.DriveFileRenameOutline
                                    ) { viewModel.requestRenameSelected() }
                                )
                            }
                            if (state.selectionCount > 1) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.files_batch_rename),
                                    id = ContextMenuConfig.BATCH_RENAME,
                                        icon = Icons.Filled.DriveFileRenameOutline
                                    ) { viewModel.requestBatchRename() }
                                )
                            }
                            if (filesOnly && state.selectionCount > 1) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.files_open_as_playlist),
                                    id = ContextMenuConfig.PLAYLIST,
                                        icon = Icons.Filled.PlaylistPlay
                                    ) { viewModel.openSelectionAsPlaylist(onOpenFile) }
                                )
                            }
                            if (filesOnly) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.files_compress_zip),
                                    id = ContextMenuConfig.COMPRESS,
                                        icon = Icons.Filled.Archive
                                    ) { viewModel.compressSelectedToZip() }
                                )
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.files_add_to_shelf),
                                    id = ContextMenuConfig.SHELF,
                                        icon = Icons.Filled.BookmarkAdd
                                    ) { viewModel.addSelectedToShelf() }
                                )
                            }
                            if (state.selectionCount == 1) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.files_copy_path),
                                    id = ContextMenuConfig.COPY_PATH,
                                        icon = Icons.Filled.ContentCopy
                                    ) {
                                        scope.launch {
                                            viewModel.pathForSelection()?.let { path ->
                                                clipboardManager.setText(
                                                    AnnotatedString(path)
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                            // Item 1: Copy links for any selection,
                            // folders included (expanded in the VM).
                            add(
                                MenuAction(
                                    label = if (state.selectionCount == 1) {
                                        stringResource(Res.string.files_copy_link)
                                    } else {
                                        "Copy links"
                                    },
                                    id = ContextMenuConfig.COPY_LINK,
                                    icon = Icons.Filled.Link
                                ) {
                                    scope.launch {
                                        val plan = viewModel.linksForSelection()
                                        if (!plan.isEmpty) {
                                            clipboardManager.setText(
                                                AnnotatedString(plan.text)
                                            )
                                        }
                                        viewModel.notifyLinksCopied(plan)
                                    }
                                }
                            )
                            // Copy files: the local copies themselves,
                            // separate from Share (which copies links).
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.files_copy_files),
                                    id = ContextMenuConfig.COPY_FILES,
                                    icon = Icons.Filled.ContentCopy
                                ) { viewModel.copyFilesSelected() }
                            )
                            if (filesOnly) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.files_copy),
                                    id = ContextMenuConfig.COPY,
                                        icon = Icons.Filled.ContentCopy
                                    ) { showCopyPicker = true }
                                )
                            }
                            if (storage.isNotEmpty()) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_storage_actions),
                                    id = ContextMenuConfig.STORAGE,
                                        icon = Icons.Filled.Storage,
                                        children = storage
                                    )
                                )
                            }
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.common_organize),
                                    id = ContextMenuConfig.ORGANIZE,
                                    icon = Icons.Filled.Tune,
                                    children = organize
                                )
                            )
                            if (editableNote) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.note_edit_action),
                                    id = ContextMenuConfig.EDIT_NOTE,
                                        icon = Icons.Filled.EditNote
                                    ) { viewModel.editSelectedNote() }
                                )
                            }
                            if (state.selectionCount >= 1) {
                                add(
                                    MenuAction(
                                        label = stringResource(
                                            if (state.selectionCount > 1) {
                                                Res.string.properties_title
                                            } else {
                                                Res.string.info_details
                                            }
                                        ),
                                    id = ContextMenuConfig.DETAILS,
                                        icon = Icons.Outlined.Info
                                    ) { viewModel.showInfoForSelection() }
                                )
                            }
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.common_move_trash),
                                    id = ContextMenuConfig.TRASH,
                                    icon = Icons.Filled.DeleteOutline
                                ) { confirmTrash = true }
                            )
                        }

                        val appliedActions = ContextMenuConfig.applied(
                            state.contextMenuConfig,
                            actions
                        ) { it.id }
                        SideEffect { selectionMenuActions = appliedActions }
                        PaneBar(
                            // Live true totals while banding: files
                            // covered (folder contents included),
                            // folders, bytes — one set of units.
                            title = com.drdisagree.teledrive.presentation
                                .components.selectionHeaderText(
                                    com.drdisagree.teledrive.presentation
                                        .components.selectionHeaderParts(
                                            folderCount =
                                                state.folderSelection.size,
                                            totals = com.drdisagree.teledrive
                                                .domain.model.SelectionTotals(
                                                    fileCount = state
                                                        .capabilities
                                                        .selectedFileCount,
                                                    totalBytes = state
                                                        .capabilities
                                                        .selectedBytes
                                                )
                                        ),
                                    selectedItems = state.selectionCount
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
                                // Share where he looks first, not only
                                // buried in the menu (2.1.5: "I
                                // don't see the share option").
                                PaneAction(
                                    label = stringResource(Res.string.common_share),
                                    icon = Icons.Filled.Share
                                ) { viewModel.shareSelected() },
                                PaneAction(
                                    label = stringResource(Res.string.files_move),
                                    icon = Icons.AutoMirrored.Filled.DriveFileMove
                                ) { showMovePicker = true }
                            ),
                            // Invert lives in the overflow, not as a
                            // prominent header icon (field test 13:36).
                            extraOverflow = listOf(
                                MenuAction(
                                    label = stringResource(Res.string.files_invert_selection),
                                    icon = Icons.Filled.SwapHoriz
                                ) { viewModel.invertSelection() }
                            ) + appliedActions
                        )
                    } else {
                        PaneBar(
                            title = stringResource(Res.string.files),
                            navigationIcon = onBack?.let { back ->
                                {
                                    TooltipIconButton(
                                        tooltip = stringResource(Res.string.common_back),
                                        onClick = back
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = stringResource(
                                                Res.string.common_back
                                            )
                                        )
                                    }
                                }
                            },
                            actions = buildList {
                                add(
                                    PaneAction(
                                        label = stringResource(Res.string.files_search),
                                        icon = Icons.Filled.Search,
                                        onClick = onOpenSearch
                                    )
                                )
                                state.folderId?.let { currentFolderId ->
                                    add(
                                        PaneAction(
                                            label = stringResource(
                                                Res.string.files_search_in_folder
                                            ),
                                            icon = Icons.Filled.ManageSearch
                                        ) { onOpenSearchInFolder(currentFolderId) }
                                    )
                                }
                                add(
                                    PaneAction(
                                        label = stringResource(Res.string.files_new_folder),
                                        icon = Icons.Filled.CreateNewFolder
                                    ) { showCreateFolder = true }
                                )
                                add(
                                    PaneAction(
                                        label = stringResource(Res.string.common_select),
                                        icon = Icons.Filled.CheckBoxOutlineBlank
                                    ) { viewModel.startSelectionMode() }
                                )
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
                                add(
                                    sortPaneAction(
                                        current = state.sortField,
                                        direction = state.sortDirection,
                                        onSelect = viewModel::setSort
                                    )
                                )
                                add(
                                    PaneAction(
                                        label = stringResource(Res.string.files_paste_clipboard),
                                        icon = Icons.Filled.ContentPaste
                                    ) {
                                        scope.launch {
                                            val text = clipboardManager.getText()?.text
                                            if (!text.isNullOrBlank()) {
                                                viewModel.pasteTextAsFile(text)
                                            } else {
                                                val image = readClipboardImageFile(
                                                    viewModel.pasteCacheDir
                                                )
                                                if (image != null) {
                                                    viewModel.pasteImageFile(image.absolutePath)
                                                } else {
                                                    viewModel.notifyClipboardEmpty()
                                                }
                                            }
                                        }
                                    }
                                )
                                add(
                                    PaneAction(
                                        label = stringResource(
                                            Res.string.files_find_empty_items
                                        ),
                                        icon = Icons.Outlined.FolderOff
                                    ) { onOpenEmptyItems(state.folderId) }
                                )
                                // Always reachable, root included:
                                // at the root it scans the whole
                                // drive (field test problem 11 — it
                                // used to exist only inside a folder).
                                add(
                                    PaneAction(
                                        label = stringResource(
                                            if (state.folderId == null) {
                                                Res.string.files_find_duplicates_all
                                            } else {
                                                Res.string.files_find_duplicates
                                            }
                                        ),
                                        icon = Icons.Filled.ContentCopy
                                    ) { onOpenDuplicates(state.folderId) }
                                )
                            }
                        )
                    }
                },
                floatingActionButton = {
                    AnimatedVisibility(
                        visible = fabVisible && !state.selectionMode,
                        enter = scaleIn() + fadeIn(),
                        exit = scaleOut() + fadeOut()
                    ) {
                        FloatingActionButtonMenu(
                            expanded = showAddMenu,
                            modifier = Modifier.padding(
                                bottom = fabLift + if (LocalBottomBarInset.current > 0.dp) {
                                    FabBottomBarInset
                                } else {
                                    0.dp
                                }
                            ),
                            button = {
                                ToggleFloatingActionButton(
                                    checked = showAddMenu,
                                    onCheckedChange = { showAddMenu = it }
                                ) {
                                    Icon(
                                        imageVector = if (showAddMenu) {
                                            Icons.Filled.Close
                                        } else {
                                            Icons.Filled.Add
                                        },
                                        contentDescription = stringResource(Res.string.common_add),
                                        tint = if (showAddMenu) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                    )
                                }
                            }
                        ) {
                            FloatingActionButtonMenuItem(
                                onClick = {
                                    showAddMenu = false
                                    if (showPickerChoice) {
                                        onPickUploadsInApp()
                                    } else {
                                        onPickUploads()
                                    }
                                },
                                icon = { Icon(Icons.Filled.Upload, contentDescription = null) },
                                text = {
                                    Column {
                                        Text(stringResource(Res.string.files_add_files))
                                        if (showPickerChoice) {
                                            Text(
                                                stringResource(Res.string.files_add_picker_chosen_subtitle),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            )
                            FloatingActionButtonMenuItem(
                                onClick = {
                                    showAddMenu = false
                                    if (showPickerChoice) {
                                        onPickUploadFolderInApp()
                                    } else {
                                        onPickUploadFolder()
                                    }
                                },
                                icon = {
                                    Icon(
                                        Icons.Filled.DriveFolderUpload,
                                        contentDescription = null
                                    )
                                },
                                text = {
                                    Column {
                                        Text(stringResource(Res.string.files_add_folder))
                                        if (showPickerChoice) {
                                            Text(
                                                stringResource(Res.string.files_add_picker_chosen_subtitle),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            )
                            if (showPickerChoice) {
                                FloatingActionButtonMenuItem(
                                    onClick = {
                                        showAddMenu = false
                                        onPickUploadsNative()
                                    },
                                    icon = {
                                        Icon(Icons.Filled.Upload, contentDescription = null)
                                    },
                                    text = {
                                        Column {
                                            Text(
                                                stringResource(
                                                    Res.string.files_add_files_windows
                                                )
                                            )
                                            Text(
                                                "Windows file picker",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                            )
                                        }
                                    }
                                )
                                FloatingActionButtonMenuItem(
                                    onClick = {
                                        showAddMenu = false
                                        onPickUploadFolderNative()
                                    },
                                    icon = {
                                        Icon(
                                            Icons.Filled.DriveFolderUpload,
                                            contentDescription = null
                                        )
                                    },
                                    text = {
                                        Column {
                                            Text(
                                                stringResource(
                                                    Res.string.files_add_folder_windows
                                                )
                                            )
                                            Text(
                                                "Windows folder picker",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                            )
                                        }
                                    }
                                )
                            }
                            FloatingActionButtonMenuItem(
                                onClick = {
                                    showAddMenu = false
                                    onNewNote(state.folderId)
                                },
                                icon = { Icon(Icons.Filled.EditNote, contentDescription = null) },
                                text = { Text(stringResource(Res.string.note_new)) }
                            )
                        }
                    }
                }
            ) { padding ->
                var everLoaded by remember(state.folderId) { mutableStateOf(false) }
                val loadingNow = !state.loaded || files.isInitialLoad
                LaunchedEffect(loadingNow) {
                    if (!loadingNow) everLoaded = true
                }
                val isLoading = loadingNow && !everLoaded
                // Q2: Loading / Content / Empty / Error are distinct —
                // a failed page load is Error with retry, never Empty.
                val loadError = files.loadState.refresh as? LoadState.Error
                val isEmpty = files.itemCount == 0 && state.folders.isEmpty() &&
                    !loadingNow && loadError == null
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = padding.calculateTopPadding())
                        .nestedScroll(fabScrollConnection)
                ) {
                    if (state.breadcrumbs.size > 1) {
                        Breadcrumbs(crumbs = state.breadcrumbs, onOpen = onOpenCrumb)
                    }
                    // Item 17: kind chips with counts, All first,
                    // subtree default + This-folder toggle.
                    if (state.kindCounts.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = state.kindFilter == null,
                                onClick = { viewModel.setKindFilter(null) },
                                // Counts include subfolders by
                                // default; say so on the chip so
                                // "All 42" beside 6 top-level
                                // items is not a mystery
                                // (2026-12-24).
                                label = {
                                    Text(
                                        if (state.kindIncludeSubfolders) {
                                            "All " + state.kindTotal +
                                                " incl. subfolders"
                                        } else {
                                            "All " + state.kindTotal
                                        }
                                    )
                                }
                            )
                            state.kindCounts.forEach { (kind, count) ->
                                FilterChip(
                                    selected = state.kindFilter == kind,
                                    onClick = {
                                        viewModel.setKindFilter(
                                            if (state.kindFilter == kind) null else kind
                                        )
                                    },
                                    label = { Text(kind.pluralLabel + " " + count) }
                                )
                            }
                            run {
                                FilterChip(
                                    selected = state.kindIncludeSubfolders,
                                    onClick = {
                                        viewModel.setKindIncludeSubfolders(
                                            !state.kindIncludeSubfolders
                                        )
                                    },
                                    label = {
                                        Text(
                                            if (state.kindIncludeSubfolders) {
                                                "Including subfolders"
                                            } else {
                                                "This folder only"
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }
                    if (shelfFiles.isNotEmpty()) {
                        ShelfBar(
                            count = shelfFiles.size,
                            onMove = { showShelfPicker = true; shelfMoving = true },
                            onCopy = { showShelfPicker = true; shelfMoving = false },
                            onClear = viewModel::clearShelf
                        )
                    }
                    RefreshableContent(
                        isRefreshing = refreshing,
                        onRefresh = viewModel::refresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (isLoading) {
                            CollectionSkeleton(
                                columns = if (state.viewMode == ViewMode.GRID) state.gridSize else 1,
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 12.dp,
                                    bottom = 100.dp + padding.calculateBottomPadding() +
                                            LocalBottomBarInset.current
                                ),
                                horizontalSpacing = 10.dp,
                                verticalSpacing = 10.dp
                            )
                        } else if (loadError != null && files.itemCount == 0 &&
                            state.folders.isEmpty()
                        ) {
                            EmptyState(
                                icon = Icons.Outlined.FolderOff,
                                title = stringResource(Res.string.files_load_failed),
                                description = loadError.error.message,
                                actionLabel = stringResource(Res.string.common_retry),
                                onAction = { files.retry() }
                            )
                        } else if (isEmpty && state.kindFilter != null) {
                            EmptyState(
                                icon = Icons.Outlined.FolderOff,
                                title = stringResource(Res.string.app_no_results),
                                description = state.kindFilter?.pluralLabel,
                                actionLabel = stringResource(
                                    Res.string.gallery_clear_filters
                                ),
                                onAction = { viewModel.setKindFilter(null) }
                            )
                        } else if (isEmpty) {
                            EmptyState(
                                icon = Icons.Outlined.FolderOff,
                                title = stringResource(Res.string.files_nothing_here_yet),
                                description = stringResource(Res.string.files_back_import_appear)
                            )
                        } else {
                            FilesContent(
                                highlightedFileId = highlightedFileId,
                                gridState = gridState,
                                state = state,
                                files = files,
                                padding = PaddingValues(
                                    bottom = padding.calculateBottomPadding() +
                                            LocalBottomBarInset.current
                                ),
                                onOpenFolder = onOpenFolder,
                                onOpenFile = onOpenFile,
                                onRequestTrash = { confirmTrash = true },
                                onNewFolder = { showCreateFolder = true },
                                onContextMenu = { offset -> contextMenuAnchor.openAt(offset) },
                                onBack = onBack,
                                viewModel = viewModel,
                                selectionMode = inSelectionMode
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                BottomBarSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.onSizeChanged { size ->
                        snackbarHeight = with(density) { size.height.toDp() }
                    }
                )
            }
            // Right-click menu at the cursor, same actions as the
            // pane bar overflow.
            CursorAnchoredActionMenu(
                anchor = contextMenuAnchor,
                actions = selectionMenuActions
            )
        }
    }

    if (showMovePicker || showCopyPicker) {
        val moving = showMovePicker
        FolderPickerHost(
            title = stringResource(
                if (moving) Res.string.files_move_to else Res.string.files_copy_to
            ),
            confirmLabel = stringResource(
                if (moving) Res.string.files_move_here else Res.string.files_copy_here
            ),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            excludedFolderIds = state.folderSelection,
            onConfirm = { target ->
                showMovePicker = false
                showCopyPicker = false
                if (moving) viewModel.moveSelected(target) else viewModel.copySelected(target)
            },
            onDismiss = {
                showMovePicker = false
                showCopyPicker = false
            }
        )
    }
    if (showShelfPicker) {
        FolderPickerHost(
            title = stringResource(
                if (shelfMoving) Res.string.files_move_to else Res.string.files_copy_to
            ),
            confirmLabel = stringResource(
                if (shelfMoving) Res.string.files_move_here else Res.string.files_copy_here
            ),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            onConfirm = { target ->
                showShelfPicker = false
                if (shelfMoving) viewModel.moveShelfTo(target) else viewModel.copyShelfTo(target)
            },
            onDismiss = { showShelfPicker = false }
        )
    }
    if (batchRenameTargets.isNotEmpty()) {
        BatchRenameDialog(
            targets = batchRenameTargets,
            onConfirm = viewModel::confirmBatchRename,
            onDismiss = viewModel::dismissBatchRename
        )
    }
    if (showCreateFolder) {
        RenameDialog(
            title = stringResource(Res.string.files_new_folder),
            initialValue = "",
            confirmLabel = stringResource(Res.string.common_create),
            onConfirm = {
                showCreateFolder = false
                // Enter the new folder at once (2026-12-24).
                viewModel.createFolder(it) { folder ->
                    onOpenFolder(folder.id)
                }
            },
            onDismiss = { showCreateFolder = false }
        )
    }
    renameTarget?.let { target ->
        RenameDialog(
            title = if (target.isFolder) stringResource(Res.string.files_rename_folder) else stringResource(
                Res.string.files_rename_file
            ),
            initialValue = target.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = viewModel::confirmRename,
            onDismiss = viewModel::dismissRename
        )
    }
    if (confirmTrash) {
        ConfirmDialog(
            title = stringResource(
                Res.string.common_confirm_trash_count_title,
                state.selectionCount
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
    storageAudit?.let { snapshot ->
        val fileRevealer = LocalFileRevealer.current
        StorageAuditDialog(
            snapshot = snapshot,
            onRefresh = storageAuditLoader::refresh,
            onDismiss = storageAuditLoader::dismiss,
            canReveal = fileRevealer != null,
            onReveal = { path -> fileRevealer?.reveal(path) ?: false },
            onDeleteManagedCopies = storageAuditLoader::deleteManagedCopies
        )
    }
    LaunchedEffect(Unit) {
        viewModel.editRequests.collect { request ->
            onEditNote(request.fileId, request.title)
        }
    }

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

    val sharedUris by viewModel.sharedUris.collectAsStateWithLifecycle()
    if (sharedUris.isNotEmpty()) {
        FolderPickerHost(
            title = stringResource(Res.string.files_share_destination_title),
            confirmLabel = stringResource(Res.string.files_share_destination_confirm),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            onConfirm = { target -> viewModel.acceptShare(sharedUris, target) },
            onDismiss = viewModel::dismissShare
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

    val folderInfoTarget by viewModel.folderInfoTarget.collectAsStateWithLifecycle()
    val folderBreakdown by viewModel.folderBreakdown.collectAsStateWithLifecycle()
    folderInfoTarget?.let { folder ->
        FolderInfoSheet(
            folder = folder,
            breakdown = folderBreakdown,
            onDismiss = viewModel::dismissFolderInfo
        )
    }

    val fileHashInfo by viewModel.fileHashInfo.collectAsStateWithLifecycle()
    val computedHash by viewModel.computedHash.collectAsStateWithLifecycle()
    infoTarget?.let { file ->
        FileInfoSheet(
            file = file,
            folderPath = rememberFolderLocation(file.folderId, viewModel::folderPath),
            hashInfo = fileHashInfo,
            computedHash = computedHash,
            onComputeHash = viewModel::computeHashForInfo,
            onDismiss = viewModel::dismissInfo
        )
    }
}

/** Deep trees keep only the last three folders inline, so the row never grows past one line. */
@Composable
private fun Breadcrumbs(
    crumbs: List<FolderCrumb>,
    onOpen: (String?) -> Unit
) {
    val itemDragState = LocalItemDragState.current
    var showCollapsed by remember { mutableStateOf(false) }
    val inlineCount = INLINE_CRUMBS.coerceAtMost(crumbs.size)
    val collapsed = crumbs.dropLast(inlineCount)
    val inline = crumbs.takeLast(inlineCount)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (collapsed.isNotEmpty()) {
            Box {
                CrumbLabel(
                    text = "…",
                    current = false,
                    onClick = { showCollapsed = true }
                )
                DropdownMenu(
                    expanded = showCollapsed,
                    onDismissRequest = { showCollapsed = false }
                ) {
                    collapsed.forEach { crumb ->
                        DropdownMenuItem(
                            text = { Text(crumb.name.resolve()) },
                            onClick = {
                                showCollapsed = false
                                onOpen(crumb.id)
                            }
                        )
                    }
                }
            }
            CrumbSeparator()
        }
        inline.forEachIndexed { index, crumb ->
            if (index > 0) CrumbSeparator()
            CrumbLabel(
                text = crumb.name.resolve(),
                current = index == inline.lastIndex,
                onClick = { onOpen(crumb.id) },
                modifier = Modifier
                    .weight(1f, fill = false)
                    .itemDropTarget(itemDragState, "crumb-${crumb.id ?: "root"}") { payload ->
                        payload.onDropFolder(
                            crumb.id,
                            itemDragState?.operation
                                ?: com.drdisagree.teledrive.presentation.components
                                    .DragOperation.MOVE
                        )
                    }
            )
        }
    }
}

@Composable
private fun CrumbSeparator() {
    Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        modifier = Modifier.size(16.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun CrumbLabel(
    text: String,
    current: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = if (current) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.primary
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .then(
                if (current) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
            )
            .padding(horizontal = 6.dp, vertical = 4.dp)
    )
}

private const val INLINE_CRUMBS = 3

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilesContent(
    highlightedFileId: String?,
    gridState: LazyGridState,
    state: FilesUiState,
    files: LazyPagingItems<DriveFile>,
    padding: PaddingValues,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (String, PreviewSequence) -> Unit,
    onRequestTrash: () -> Unit,
    onNewFolder: () -> Unit,
    onContextMenu: (Offset) -> Unit = {},
    onBack: (() -> Unit)?,
    viewModel: FilesViewModel,
    selectionMode: Boolean = state.selectionMode
) {
    // Adaptive grid (order 8): columns come from the PANE width
    // below, not the window — split view previously computed 8
    // columns from a 1920dp window for a 600dp pane (63dp tiles).
    // This is only the pre-measure keyboard seed.
    val columns = if (state.viewMode == ViewMode.GRID) state.gridSize else 1
    val keyboard = rememberKeyboardCollection(gridState, columns)
    val itemCount = state.folders.size + files.itemCount
    val toggleAt: (Int) -> Unit = { index ->
        if (index < state.folders.size) {
            viewModel.toggleFolderSelection(state.folders[index].id)
        } else {
            files.peek(index - state.folders.size)?.let { viewModel.toggleSelection(it.id) }
        }
    }
    val selectIfNone: (Int) -> Unit = { index -> if (!selectionMode) toggleAt(index) }
    val selectionAnchor = rememberSelectionAnchor()
    val idsAt: (Collection<Int>) -> Pair<List<String>, List<String>> = { indices ->
        val folderIds = mutableListOf<String>()
        val fileIds = mutableListOf<String>()
        for (index in indices) {
            if (index < state.folders.size) {
                folderIds += state.folders[index].id
            } else {
                val fileIndex = index - state.folders.size
                if (fileIndex < files.itemCount) {
                    files.peek(fileIndex)?.let { fileIds += it.id }
                }
            }
        }
        fileIds to folderIds
    }
    val selectRange: (IntRange) -> Unit = { range ->
        viewModel.startRangeSelection()
        val (fileIds, folderIds) = idsAt(range.toList())
        viewModel.extendRangeSelection(fileIds, folderIds)
        viewModel.endRangeSelection()
    }
    // DirectLook (spec Part 4): where the shell provides an opener
    // (desktop), Space on a file opens the instant preview over this
    // folder instead of toggling the selection. Folders are not
    // previewed; Space on a folder keeps its toggle-select meaning.
    val directLookOpener = LocalDirectLookOpener.current
    val previewAt: ((Int) -> Unit)? = directLookOpener?.let { opener ->
        { index: Int ->
            if (index >= state.folders.size) {
                files.peek(index - state.folders.size)?.let { file ->
                    opener(
                        DirectLookRequest(
                            file = file,
                            folderId = state.folderId,
                            sortField = state.sortField,
                            sortDirection = state.sortDirection,
                            onOpenFull = { target ->
                                onOpenFile(
                                    target.id,
                                    PreviewSequence(
                                        folderId = state.folderId,
                                        filterByFolder = true,
                                        sortField = state.sortField,
                                        sortDirection = state.sortDirection
                                    )
                                )
                            },
                            onClosed = { keyboard.refocusCurrent() }
                        )
                    )
                }
            } else {
                toggleAt(index)
            }
        }
    }
    val shortcuts = CollectionShortcuts(
        onToggleSelect = toggleAt,
        onPreview = previewAt,
        onSelectAll = viewModel::toggleSelectAll,
        onProperties = { index ->
            selectIfNone(index)
            viewModel.showInfoForSelection()
        },
        onDelete = { index ->
            selectIfNone(index)
            onRequestTrash()
        },
        onRename = { index ->
            if (state.selectionCount > 1) {
                // Multi-select F2 is the batch rename (spec §3.4).
                viewModel.requestBatchRename()
            } else if (index < state.folders.size) {
                viewModel.requestRename(null, state.folders[index].id)
            } else {
                files.peek(index - state.folders.size)?.let { viewModel.requestRename(it.id, null) }
            }
        },
        onCopy = { index ->
            selectIfNone(index)
            viewModel.copyToClipboardSelected()
        },
        onCut = { index ->
            selectIfNone(index)
            viewModel.cutSelected()
        },
        onPaste = viewModel::paste,
        onNewFolder = onNewFolder,
        onBack = onBack,
        onClear = if (selectionMode) viewModel::clearSelection else null,
        onExtendSelection = { range, reset ->
            if (reset) viewModel.startRangeSelection()
            val (fileIds, folderIds) = idsAt(range.toList())
            viewModel.extendRangeSelection(fileIds, folderIds)
        }
    )
    val dragSelect = rememberDragSelect(
        gridState = gridState,
        onStart = viewModel::startRangeSelection,
        onRange = { range ->
            val (fileIds, folderIds) = idsAt(range.toList())
            viewModel.extendRangeSelection(fileIds, folderIds)
        },
        onEnd = viewModel::endRangeSelection,
        selectionMode = selectionMode,
        // Plain drag on an item is drag-to-tab; Ctrl+drag bands.
        itemDragEnabled = LocalItemDragState.current != null,
        onBandStart = viewModel::startBandSelection,
        onBandHits = { hits ->
            val (fileIds, folderIds) = idsAt(hits)
            viewModel.extendRangeSelection(fileIds, folderIds)
        },
        onBandEnd = viewModel::endRangeSelection,
        onEmptyClick = viewModel::clearSelection,
        // Generous band start: only the icon/name zone moves an
        // item; the rest of the row/tile starts the band.
        moveZone = { _, local, size ->
            if (state.viewMode == ViewMode.GRID) isTileMoveZone(local, size)
            else isRowMoveZone(local, size)
        }
    )
    // Drag onto a tab / rail destination to move (audit item 54):
    // dragging a selected item carries the whole selection, dragging
    // an unselected one carries just it. Inert without a drag state
    // (Android, where there is no tab strip).
    val itemDragState = LocalItemDragState.current
    fun Modifier.dragToTab(fileId: String?, folderId: String?, name: String): Modifier =
        itemDragSource(
            itemDragState,
            moveZone = { local, size ->
                if (state.viewMode == ViewMode.GRID) isTileMoveZone(local, size)
                else isRowMoveZone(local, size)
            }
        ) {
            val inSelection = (fileId != null && fileId in state.selection) ||
                (folderId != null && folderId in state.folderSelection)
            val fileIds = if (inSelection) {
                state.selection.toList()
            } else {
                listOfNotNull(fileId)
            }
            val folderIds = if (inSelection) {
                state.folderSelection.toList()
            } else {
                listOfNotNull(folderId)
            }
            DragPayload(
                label = name,
                count = fileIds.size + folderIds.size,
                onDropFolder = { target, operation ->
                    if (operation ==
                        com.drdisagree.teledrive.presentation.components.DragOperation.COPY
                    ) {
                        viewModel.copyItems(fileIds, folderIds, target)
                    } else {
                        viewModel.moveItems(fileIds, folderIds, target)
                    }
                },
                onDropTrash = { viewModel.trashItems(fileIds, folderIds) }
            )
        }
    // Dropping on a folder row/grid item files the drag into that
    // folder (copy with Ctrl, move without).
    @Composable
    fun Modifier.dropOnFolder(folderId: String): Modifier =
        itemDropTarget(itemDragState, "folder-$folderId") { payload ->
            payload.onDropFolder(folderId, itemDragState?.operation
                ?: com.drdisagree.teledrive.presentation.components.DragOperation.MOVE)
        }

    // Per-layout zoom: List/Details rows scale by their own zoom
    // only; Grid zooms by column count. Zooming one layout never
    // changes another (his spec, matching the archive list).
    val baseDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = baseDensity.density * state.layoutZoom,
            fontScale = baseDensity.fontScale
        )
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val paneDp = maxWidth.value.toInt()
    // 44dp scrollbar/chevron gutter sits inside the pane.
    val minTile = adaptiveGridMinTileDp(
        paneDp, state.gridSize, paddingDp = 68
    )
    keyboard.columns = if (state.viewMode == ViewMode.GRID) {
        galleryColumns(state.gridSize, paneDp, paddingDp = 68)
    } else {
        1
    }
    DesktopVerticalScrollContainer(
        state = gridState,
        modifier = Modifier.fillMaxSize()
    ) {
    LazyVerticalGrid(
        state = gridState,
        columns = if (state.viewMode == ViewMode.GRID) {
            GridCells.Adaptive(minTile.dp)
        } else {
            GridCells.Fixed(1)
        },
        modifier = Modifier
            .fillMaxSize()
            .keyboardCollection(
                keyboard,
                itemCount,
                shortcuts,
                label = stringResource(Res.string.nav_files)
            )
            .pinchZoom(onZoomIn = viewModel::zoomIn, onZoomOut = viewModel::zoomOut)
            .middleMouseAutoscroll(gridState)
            .then(dragSelect),
        contentPadding = padding.add(horizontal = 12.dp, top = 12.dp, bottom = 100.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            count = state.folders.size,
            key = { "folder-${state.folders[it].id}" },
            contentType = { "folder-${state.viewMode}" },
            span = {
                if (state.viewMode == ViewMode.GRID) GridItemSpan(1)
                else GridItemSpan(maxLineSpan)
            }
        ) { index ->
            val folder = state.folders[index]
            val folderSelected = folder.id in state.folderSelection
            if (state.viewMode == ViewMode.GRID) {
                FolderGridItem(
                    folder = folder,
                    pillNumber = index + 1,
                    selected = folderSelected,
                    selectionMode = selectionMode,
                    onToggleSelection = { viewModel.toggleFolderSelection(folder.id) },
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
                        .onDesktopContextClickAt { offset ->
                            viewModel.selectFolderForContext(folder.id)
                            onContextMenu(offset)
                        }
                        .dragToTab(null, folder.id, folder.name)
                        .dropOnFolder(folder.id)
                )
            } else {
                FolderRow(
                    folder = folder,
                    pillNumber = index + 1,
                    selected = folderSelected,
                    selectionMode = selectionMode,
                    onToggleSelection = { viewModel.toggleFolderSelection(folder.id) },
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
                        .onDesktopContextClickAt { offset ->
                            viewModel.selectFolderForContext(folder.id)
                            onContextMenu(offset)
                        }
                        .dragToTab(null, folder.id, folder.name)
                        .dropOnFolder(folder.id)
                )
            }
        }

        items(
            count = files.itemCount,
            key = files.itemKey { "file-${it.id}" },
            // Per-kind contentType (2.1.12 ghost fix): rows are
            // never recycled across kinds/view modes, so a
            // scrolled row cannot paint another kind's content.
            contentType = { index ->
                val peeked = files.peek(index)
                if (peeked == null) {
                    "file-placeholder-${state.viewMode}"
                } else {
                    "file-${state.viewMode}-${peeked.category}"
                }
            }
        ) { index ->
            val file = files[index]
            if (file == null) {
                // Fixed-height placeholder (2.1.12): a paging
                // placeholder used to compose nothing, collapsing
                // the row and overlapping/ghosting neighbours.
                when (state.viewMode) {
                    ViewMode.GRID -> Column {
                        Box(
                            modifier = Modifier.fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(MaterialTheme.shapes.large)
                                .background(
                                    MaterialTheme.colorScheme
                                        .surfaceContainerLow
                                )
                        )
                        Spacer(Modifier.height(36.dp))
                    }
                    ViewMode.DETAILS -> Box(
                        modifier = Modifier.fillMaxWidth()
                            .height(84.dp)
                    )
                    else -> Box(
                        modifier = Modifier.fillMaxWidth()
                            .height(64.dp)
                    )
                }
                return@items
            }
            val selected = file.id in state.selection
            val highlighted = file.id == highlightedFileId
            if (state.viewMode == ViewMode.GRID) {
                FileGridItem(
                    file = file,
                    pillNumber = state.folders.size + index + 1,
                    location = if (state.kindFilter != null &&
                        state.kindIncludeSubfolders && file.folderId != state.folderId
                    ) {
                        file.folderId?.let { state.folderPaths[it] }
                    } else {
                        null
                    },
                    selected = selected,
                    selectionMode = selectionMode,
                    onToggleSelection = { viewModel.toggleSelection(file.id) },
                    onClick = {
                        if (selectionMode) viewModel.toggleSelection(file.id)
                        else onOpenFile(
                            file.id,
                            PreviewSequence(
                                folderId = state.folderId,
                                filterByFolder = true,
                                categories = state.kindFilter?.categories.orEmpty(),
                                extensions = state.kindFilter?.extensions.orEmpty(),
                                excludeExtensions =
                                    state.kindFilter?.excludeExtensions.orEmpty(),
                                includeSubfolders = state.kindFilter != null &&
                                    state.kindIncludeSubfolders,
                                queueScope = com.drdisagree.teledrive.domain.model
                                    .QueueScope.ofKind(state.kindFilter)
                                    .takeIf { state.kindFilter != null },
                                sortField = state.sortField,
                                sortDirection = state.sortDirection
                            )
                        )
                    },
                    onLongClick = { viewModel.toggleSelection(file.id) },
                    modifier = Modifier
                        .keyboardCollectionItem(keyboard, state.folders.size + index)

                        .focusHighlight(highlighted)
                        .selectionClick(
                            onToggle = {
                                selectionAnchor.toggle(state.folders.size + index, toggleAt)
                            },
                            onRange = {
                                selectionAnchor.range(
                                    state.folders.size + index, toggleAt, selectRange
                                )
                            }
                        )
                        .onDesktopContextClickAt { offset ->
                            viewModel.selectFileForContext(file.id)
                            onContextMenu(offset)
                        }
                        .dragToTab(file.id, null, file.name)
                )
            } else if (state.viewMode == ViewMode.DETAILS) {
                FileDetailsItem(
                    file = file,
                    pillNumber = state.folders.size + index + 1,
                    selected = selected,
                    selectionMode = selectionMode,
                    onToggleSelection = { viewModel.toggleSelection(file.id) },
                    onClick = {
                        if (selectionMode) viewModel.toggleSelection(file.id)
                        else onOpenFile(
                            file.id,
                            PreviewSequence(
                                folderId = state.folderId,
                                filterByFolder = true,
                                categories = state.kindFilter?.categories.orEmpty(),
                                extensions = state.kindFilter?.extensions.orEmpty(),
                                excludeExtensions =
                                    state.kindFilter?.excludeExtensions.orEmpty(),
                                includeSubfolders = state.kindFilter != null &&
                                    state.kindIncludeSubfolders,
                                queueScope = com.drdisagree.teledrive.domain.model
                                    .QueueScope.ofKind(state.kindFilter)
                                    .takeIf { state.kindFilter != null },
                                sortField = state.sortField,
                                sortDirection = state.sortDirection
                            )
                        )
                    },
                    onLongClick = { viewModel.toggleSelection(file.id) },
                    modifier = Modifier
                        .keyboardCollectionItem(keyboard, state.folders.size + index)

                        .focusHighlight(highlighted)
                        .selectionClick(
                            onToggle = {
                                selectionAnchor.toggle(state.folders.size + index, toggleAt)
                            },
                            onRange = {
                                selectionAnchor.range(
                                    state.folders.size + index, toggleAt, selectRange
                                )
                            }
                        )
                        .onDesktopContextClickAt { offset ->
                            viewModel.selectFileForContext(file.id)
                            onContextMenu(offset)
                        }
                        .dragToTab(file.id, null, file.name)
                )
            } else {
                FileListItem(
                    file = file,
                    pillNumber = state.folders.size + index + 1,
                    location = if (state.kindFilter != null &&
                        state.kindIncludeSubfolders && file.folderId != state.folderId
                    ) {
                        file.folderId?.let { state.folderPaths[it] }
                    } else {
                        null
                    },
                    selected = selected,
                    selectionMode = selectionMode,
                    onToggleSelection = { viewModel.toggleSelection(file.id) },
                    onClick = {
                        if (selectionMode) viewModel.toggleSelection(file.id)
                        else onOpenFile(
                            file.id,
                            PreviewSequence(
                                folderId = state.folderId,
                                filterByFolder = true,
                                categories = state.kindFilter?.categories.orEmpty(),
                                extensions = state.kindFilter?.extensions.orEmpty(),
                                excludeExtensions =
                                    state.kindFilter?.excludeExtensions.orEmpty(),
                                includeSubfolders = state.kindFilter != null &&
                                    state.kindIncludeSubfolders,
                                queueScope = com.drdisagree.teledrive.domain.model
                                    .QueueScope.ofKind(state.kindFilter)
                                    .takeIf { state.kindFilter != null },
                                sortField = state.sortField,
                                sortDirection = state.sortDirection
                            )
                        )
                    },
                    onLongClick = { viewModel.toggleSelection(file.id) },
                    modifier = Modifier
                        .keyboardCollectionItem(keyboard, state.folders.size + index)

                        .focusHighlight(highlighted)
                        .selectionClick(
                            onToggle = {
                                selectionAnchor.toggle(state.folders.size + index, toggleAt)
                            },
                            onRange = {
                                selectionAnchor.range(
                                    state.folders.size + index, toggleAt, selectRange
                                )
                            }
                        )
                        .onDesktopContextClickAt { offset ->
                            viewModel.selectFileForContext(file.id)
                            onContextMenu(offset)
                        }
                        .dragToTab(file.id, null, file.name)
                )
            }
        }
    }
    }
    }
    }
}

@Composable
fun FolderPickerHost(
    title: String,
    confirmLabel: String,
    loadChildren: suspend (String?) -> List<DriveFolder>,
    createFolder: suspend (String?, String) -> DriveFolder?,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit,
    excludedFolderIds: Set<String> = emptySet()
) {
    val childrenCache = remember { mutableStateMapOf<String, List<DriveFolder>>() }
    val namesCache = remember { mutableStateMapOf<String, String>() }
    val parentsCache = remember { mutableStateMapOf<String, String?>() }
    var requestedLevel by remember { mutableStateOf<String?>(ROOT_KEY) }
    var reloadToken by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(requestedLevel, reloadToken) {
        val level = requestedLevel ?: return@LaunchedEffect
        val parentId = level.takeIf { it != ROOT_KEY }
        val folders = loadChildren(parentId)
        childrenCache[level] = folders
        folders.forEach { folder ->
            namesCache[folder.id] = folder.name
            parentsCache[folder.id] = parentId
        }
    }

    FolderPickerDialog(
        title = title,
        confirmLabel = confirmLabel,
        childrenOf = { parentId ->
            val key = parentId ?: ROOT_KEY
            childrenCache[key] ?: run {
                requestedLevel = key
                emptyList()
            }
        },
        nameOf = { namesCache[it].orEmpty() },
        parentOf = { parentsCache[it] },
        excludedFolderIds = excludedFolderIds,
        onCreateFolder = { parentId, name, onCreated ->
            scope.launch {
                val created = createFolder(parentId, name)
                if (created != null) {
                    childrenCache.remove(parentId ?: ROOT_KEY)
                    namesCache[created.id] = created.name
                    parentsCache[created.id] = parentId
                    requestedLevel = created.id
                    reloadToken++
                    // Descend into the new folder at once.
                    onCreated(created)
                }
            }
        },
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

private const val ROOT_KEY = "__root__"

private const val FAB_SCROLL_THRESHOLD = 6f


/** Draws over the item, since both item shapes paint their own background. */
@Composable
private fun Modifier.focusHighlight(active: Boolean): Modifier {
    val alpha by animateFloatAsState(
        targetValue = if (active) FOCUS_TINT_ALPHA else 0f,
        label = "focusHighlight"
    )
    val tint = MaterialTheme.colorScheme.secondary
    return drawWithContent {
        drawContent()
        if (alpha <= 0f) return@drawWithContent
        val corners = CornerRadius(FOCUS_TINT_RADIUS.toPx())
        drawRoundRect(color = tint, alpha = alpha * FOCUS_FILL_SCALE, cornerRadius = corners)
        // A tint alone disappears against a bright thumbnail, so the outline
        // carries the signal and the fill only softens it.
        drawRoundRect(
            color = tint,
            alpha = alpha,
            cornerRadius = corners,
            style = Stroke(width = FOCUS_OUTLINE_WIDTH.toPx())
        )
    }
}

/** The Shelf strip (§3.4): what is collected, and the together-actions on it. */
@Composable
private fun ShelfBar(
    count: Int,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onClear: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            Icons.Filled.BookmarkAdd,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer
        )
        Text(
            text = stringResource(Res.string.files_shelf_count, count),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onMove) { Text(stringResource(Res.string.files_move)) }
        TextButton(onClick = onCopy) { Text(stringResource(Res.string.files_copy)) }
        TextButton(onClick = onClear) { Text(stringResource(Res.string.files_shelf_clear)) }
    }
    }
}

/**
 * The per-item name-conflict dialog (§3.3): each colliding item gets
 * Keep both / Replace / Skip (folders never offer Replace — replacing a
 * folder would destroy its subtree; see NameConflicts), plus an
 * apply-to-all choice for the items not decided individually.
 */
@Composable
internal fun NameConflictDialog(
    pending: PendingNameConflicts,
    onResolve: (Map<String, ConflictChoice>) -> Unit,
    onCancel: () -> Unit
) {
    val choices = remember(pending) { mutableStateMapOf<String, ConflictChoice>() }
    var applyToAll by remember(pending) { mutableStateOf<ConflictChoice?>(null) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(Res.string.files_conflict_title)) },
        text = {
            // Bounded and scrollable, like BatchRenameDialog: a paste of
            // many colliding items must never push the dialog's buttons
            // off the window.
            Column(
                modifier = Modifier
                    .heightIn(max = dialogContentMaxHeight(fraction = 0.6f, max = 640.dp))
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    stringResource(Res.string.files_conflict_intro, pending.conflicts.size)
                )
                Spacer(Modifier.height(12.dp))
                pending.conflicts.forEach { item ->
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = stringResource(
                            if (item.isFolder) {
                                Res.string.files_conflict_folder
                            } else {
                                Res.string.files_conflict_file
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row {
                        val current = choices[item.id] ?: applyToAll
                        FilterChip(
                            selected = current == ConflictChoice.KEEP_BOTH,
                            onClick = { choices[item.id] = ConflictChoice.KEEP_BOTH },
                            label = { Text(stringResource(Res.string.files_conflict_keep_both)) }
                        )
                        Spacer(Modifier.width(8.dp))
                        if (!item.isFolder) {
                            FilterChip(
                                selected = current == ConflictChoice.REPLACE,
                                onClick = { choices[item.id] = ConflictChoice.REPLACE },
                                label = {
                                    Text(stringResource(Res.string.files_conflict_replace))
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        FilterChip(
                            selected = current == ConflictChoice.SKIP,
                            onClick = { choices[item.id] = ConflictChoice.SKIP },
                            label = { Text(stringResource(Res.string.files_conflict_skip)) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.files_conflict_apply_all),
                    style = MaterialTheme.typography.labelLarge
                )
                Row {
                    FilterChip(
                        selected = applyToAll == ConflictChoice.KEEP_BOTH,
                        onClick = { applyToAll = ConflictChoice.KEEP_BOTH },
                        label = { Text(stringResource(Res.string.files_conflict_keep_both)) }
                    )
                    Spacer(Modifier.width(8.dp))
                    // Replace applies to files; folder conflicts keep both
                    // (effectiveChoice guards them), so the chip is safe.
                    if (pending.conflicts.any { !it.isFolder }) {
                        FilterChip(
                            selected = applyToAll == ConflictChoice.REPLACE,
                            onClick = { applyToAll = ConflictChoice.REPLACE },
                            label = {
                                Text(stringResource(Res.string.files_conflict_replace))
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    FilterChip(
                        selected = applyToAll == ConflictChoice.SKIP,
                        onClick = { applyToAll = ConflictChoice.SKIP },
                        label = { Text(stringResource(Res.string.files_conflict_skip)) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onResolve(
                        pending.conflicts.associate { item ->
                            item.id to NameConflicts.effectiveChoice(
                                item,
                                NameConflicts.choiceFor(item.id, choices, applyToAll)
                            )
                        }
                    )
                }
            ) { Text(stringResource(Res.string.files_conflict_proceed)) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(Res.string.common_cancel))
            }
        }
    )
}

private const val FOCUS_PAGE_LIMIT = 10
private const val FOCUS_PAGE_WAIT_MS = 5_000L
private const val FOCUS_HIGHLIGHT_MS = 1_800L
private const val FOCUS_TINT_ALPHA = 0.9f
private const val FOCUS_FILL_SCALE = 0.25f
private val FOCUS_OUTLINE_WIDTH = 3.dp
private val FOCUS_TINT_RADIUS = 18.dp
