package com.drdisagree.teledrive.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.core.telegram.TelegramConnectionState
import com.drdisagree.teledrive.domain.model.BackupHold
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.BackupSessionStatus
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.StorageSlice
import com.drdisagree.teledrive.presentation.collection.CollectionType
import com.drdisagree.teledrive.presentation.common.AgeBucket
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.add
import com.drdisagree.teledrive.presentation.components.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.ConnectionDot
import com.drdisagree.teledrive.presentation.components.ConnectionIndicator
import com.drdisagree.teledrive.presentation.components.DriveAvatarSwitcher
import com.drdisagree.teledrive.presentation.components.FileThumbnail
import com.drdisagree.teledrive.presentation.components.GroupedList
import com.drdisagree.teledrive.presentation.components.PermissionWarningCard
import com.drdisagree.teledrive.presentation.components.chartColor
import com.drdisagree.teledrive.presentation.components.SelectionCheckbox
import com.drdisagree.teledrive.presentation.components.columnRubberBand
import com.drdisagree.teledrive.presentation.components.invertSelection
import com.drdisagree.teledrive.presentation.components.rememberListSelection
import com.drdisagree.teledrive.presentation.components.rememberLocalBandSelection
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.onDesktopContextClick
import com.drdisagree.teledrive.presentation.platform.FileDropArea
import com.drdisagree.teledrive.presentation.preview.rememberDirectLookPreview
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.label
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.LocalPermissionRequester
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.app_backed_up
import com.drdisagree.teledrive.resources.app_name
import com.drdisagree.teledrive.resources.backup_age_days
import com.drdisagree.teledrive.resources.backup_age_hours
import com.drdisagree.teledrive.resources.backup_age_minutes
import com.drdisagree.teledrive.resources.collection_offline_on_device
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_content_description_available_offline
import com.drdisagree.teledrive.resources.common_pause
import com.drdisagree.teledrive.resources.common_resume
import com.drdisagree.teledrive.resources.file_count
import com.drdisagree.teledrive.resources.home_active_transfers
import com.drdisagree.teledrive.resources.home_back_up_pending
import com.drdisagree.teledrive.resources.home_backing_up
import com.drdisagree.teledrive.resources.home_backup_all_in_telegram
import com.drdisagree.teledrive.resources.home_backup_at
import com.drdisagree.teledrive.resources.home_backup_auto_off
import com.drdisagree.teledrive.resources.home_backup_just_now
import com.drdisagree.teledrive.resources.home_backup_never
import com.drdisagree.teledrive.resources.home_backup_nothing_to_back_up
import com.drdisagree.teledrive.resources.home_backup_paused
import com.drdisagree.teledrive.resources.home_backup_waiting_charger
import com.drdisagree.teledrive.resources.home_backup_waiting_wifi
import com.drdisagree.teledrive.resources.home_cancel_backup_action
import com.drdisagree.teledrive.resources.home_cancel_backup_title
import com.drdisagree.teledrive.resources.home_choose_folders
import com.drdisagree.teledrive.resources.home_deleted_files_kept_removal
import com.drdisagree.teledrive.resources.home_failed_count
import com.drdisagree.teledrive.resources.home_lock_app
import com.drdisagree.teledrive.resources.home_not_backed_up_count
import com.drdisagree.teledrive.resources.home_open_drives
import com.drdisagree.teledrive.resources.home_queued_uploads_discarded_files
import com.drdisagree.teledrive.resources.home_saving_changes
import com.drdisagree.teledrive.resources.home_saving_changes_left
import com.drdisagree.teledrive.resources.home_saving_folder_changes
import com.drdisagree.teledrive.resources.home_scan_now
import com.drdisagree.teledrive.resources.home_scanning
import com.drdisagree.teledrive.resources.home_section_categories
import com.drdisagree.teledrive.resources.home_section_favorites
import com.drdisagree.teledrive.resources.common_open
import com.drdisagree.teledrive.resources.common_save
import com.drdisagree.teledrive.resources.files_undo_action
import com.drdisagree.teledrive.resources.home_favorite_drag
import com.drdisagree.teledrive.resources.home_favorite_move_down
import com.drdisagree.teledrive.resources.home_favorite_move_up
import com.drdisagree.teledrive.resources.home_favorite_remove
import com.drdisagree.teledrive.resources.home_favorite_removed
import com.drdisagree.teledrive.resources.home_favorite_rename
import com.drdisagree.teledrive.resources.home_favorite_rename_message
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.files_invert_selection
import com.drdisagree.teledrive.resources.home_section_recent
import com.drdisagree.teledrive.resources.home_section_storage
import com.drdisagree.teledrive.resources.home_session_progress
import com.drdisagree.teledrive.resources.home_status_connected
import com.drdisagree.teledrive.resources.home_status_connecting
import com.drdisagree.teledrive.resources.home_status_offline
import com.drdisagree.teledrive.resources.home_status_syncing
import com.drdisagree.teledrive.resources.home_counting_files
import com.drdisagree.teledrive.resources.home_status_rebuilding
import com.drdisagree.teledrive.resources.home_storage_percent
import com.drdisagree.teledrive.resources.home_storage_percent_min
import com.drdisagree.teledrive.core.publish.PublishRunState
import com.drdisagree.teledrive.resources.home_sync_cancel
import com.drdisagree.teledrive.resources.home_sync_failed
import com.drdisagree.teledrive.resources.home_sync_failed_count
import com.drdisagree.teledrive.resources.home_sync_now
import com.drdisagree.teledrive.resources.home_sync_progress
import com.drdisagree.teledrive.resources.home_sync_retrying
import com.drdisagree.teledrive.resources.home_sync_stopped
import com.drdisagree.teledrive.resources.home_sync_waiting_telegram
import com.drdisagree.teledrive.resources.sync_all_done
import com.drdisagree.teledrive.resources.sync_last_run_time
import com.drdisagree.teledrive.resources.home_transfer_history
import com.drdisagree.teledrive.resources.home_transfer_history_subtitle
import com.drdisagree.teledrive.resources.home_waiting_count
import com.drdisagree.teledrive.resources.trash
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenChannels: () -> Unit,
    onOpenCollection: (CollectionType) -> Unit,
    onOpenBackupSettings: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onOpenRecent: () -> Unit = {},
    onOpenStorageByKind: () -> Unit = {},
    viewModel: HomeViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var lastConnectionStatus by remember { mutableStateOf<ConnectionStatus?>(null) }
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val syncCardState by viewModel.syncCardState.collectAsStateWithLifecycle()
    val pendingSync = syncCardState.pending
    var shownSync by remember { mutableStateOf(pendingSync) }
    if (pendingSync.visible) shownSync = pendingSync
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionRequester = LocalPermissionRequester.current
    val capabilities = LocalPlatformCapabilities.current

    val lockedFiles by viewModel.lockedFilesPrompt.collectAsStateWithLifecycle()
    if (lockedFiles > 0) {
        EncryptedFilesDialog(
            count = lockedFiles,
            onOpenSettings = {
                viewModel.dismissLockedFilesPrompt()
                onOpenSecuritySettings()
            },
            onDismiss = viewModel::dismissLockedFilesPrompt
        )
    }

    var confirmCancelBackup by remember { mutableStateOf<String?>(null) }
    confirmCancelBackup?.let { sessionId ->
        ConfirmDialog(
            title = stringResource(Res.string.home_cancel_backup_title),
            message = stringResource(Res.string.home_queued_uploads_discarded_files),
            confirmLabel = stringResource(Res.string.home_cancel_backup_action),
            destructive = true,
            onConfirm = {
                confirmCancelBackup = null
                viewModel.cancelBackup(sessionId)
            },
            onDismiss = { confirmCancelBackup = null }
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val status = rememberConnectionStatus(
        offline = state.offline,
        connection = state.connection,
        known = state.connectionKnown,
        claimFirstConnect = viewModel::claimFirstConnect
    )
    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    val homeListState = rememberLazyListState()
    var selectedRecentIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedFavoriteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    FileDropArea(onDropped = { references -> viewModel.importDropped(references) }) {
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { BottomBarSnackbarHost(snackbarHostState) },
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(Res.string.app_name)) },
                subtitle = {
                    AnimatedVisibility(
                        visible = status != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        val shown = status ?: lastConnectionStatus
                        if (shown != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ConnectionDot(status = shown.indicator)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(shown.labelRes))
                            }
                        }
                    }
                    lastConnectionStatus = status ?: lastConnectionStatus
                },
                actions = {
                    if (state.appLockEnabled) {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.home_lock_app),
                            onClick = viewModel::lockNow) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = stringResource(Res.string.home_lock_app)
                            )
                        }
                    }
                    state.activeChannel?.let { channel ->
                        val driveCount by viewModel.driveCount.collectAsStateWithLifecycle()
                        TooltipIconButton(
                            tooltip = stringResource( Res.string.home_open_drives ),
                            onClick = onOpenChannels,
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            DriveAvatarSwitcher(
                                channel = channel,
                                canCycle = driveCount > 1,
                                onCycle = viewModel::cycleDrive,
                                size = AVATAR_SIZE,
                                contentDescription = stringResource(
                                    Res.string.home_open_drives
                                )
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { padding ->
        DesktopVerticalScrollContainer(
            state = homeListState,
            modifier = Modifier.fillMaxSize(),
            edgeControlsTopPadding = padding.calculateTopPadding() + 8.dp
        ) {
        // Centred max-width column (B08/R4): cards/tiles stretched
        // the full 1920dp with a dead middle. Phone width unchanged.
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Cap scales with pane size class (order 8): a fixed
        // 1100dp left 410dp empty on each side at 1920dp.
        val homeCap = com.drdisagree.teledrive.presentation
            .components.LayoutMaxWidth.homeDp(maxWidth.value.toInt())
        val homeSidePadding = maxOf(
            16.dp, (maxWidth - homeCap.dp) / 2
        )
        LazyColumn(
            state = homeListState,
            modifier = Modifier.fillMaxSize()
                .middleMouseAutoscroll(homeListState),
            contentPadding = padding.add(
                horizontal = homeSidePadding,
                top = 8.dp,
                bottom = 24.dp + LocalBottomBarInset.current
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (state.missingPermissions.isNotEmpty()) {
                item(key = "permissions") {
                    Column(Modifier) {
                        PermissionWarningCard(
                            missing = state.missingPermissions,
                            onGrant = {
                                permissionRequester.request(state.missingPermissions) {
                                    viewModel.refreshPermissions()
                                }
                            }
                        )
                    }
                }
            }
            if (capabilities.supportsAutoBackup) {
                item(key = "backup") {
                    Column(Modifier) {
                        BackupCard(
                            state = state,
                            scanning = scanning,
                            onChooseFolders = onOpenBackupSettings,
                            onScanNow = viewModel::scanNow,
                            onBackUpPending = viewModel::backUpPending,
                            onPause = viewModel::pauseBackup,
                            onResume = viewModel::resumeBackup,
                            onCancel = { confirmCancelBackup = it }
                        )
                    }
                }
            }
            if (syncCardState.visible) {
                item(key = "pending-sync") {
                    Column(Modifier) {
                        when (val display = syncCardState.display) {
                            SyncCardDisplay.Active -> PendingSyncCard(
                                pending = shownSync,
                                runState = syncCardState.runState,
                                onSyncNow = viewModel::syncNow,
                                onCancelSync = viewModel::cancelSync
                            )
                            else -> SyncStatusCard(
                                display = display,
                                lastFinishedAtMs = syncCardState.lastFinishedAtMs,
                                onSyncNow = viewModel::syncNow
                            )
                        }
                    }
                }
            }
            item(key = "categories") {
                Column(Modifier) {
                    SectionHeader(stringResource(Res.string.home_section_categories))
                    Spacer(Modifier.height(8.dp))
                    CategoryTiles(
                        slices = state.storage,
                        countsKnown = state.storageKnown,
                        onOpenCollection = onOpenCollection
                    )
                }
            }
            if (state.favoriteFolders.isNotEmpty()) {
                item(key = "favorites") {
                    Column(Modifier) {
                        SectionHeader(stringResource(Res.string.home_section_favorites))
                        Spacer(Modifier.height(8.dp))
                        // Part 10.2 mechanics on the Home tiles: the user's
                        // own order (drag the handle, or Move up/down),
                        // rename-without-renaming, and removal with Undo.
                        val shownFavorites = state.favoriteFolders.take(5)
                        var renameTarget by remember { mutableStateOf<DriveFolder?>(null) }
                        val homeScope = rememberCoroutineScope()
                        val removedMessage = stringResource(Res.string.home_favorite_removed)
                        val undoLabel = stringResource(Res.string.files_undo_action)
                        val favoriteAnchor = rememberSelectionAnchor()
                        val favoriteBand = rememberLocalBandSelection(
                            selectedFavoriteIds
                        ) { selectedFavoriteIds = it }
                        val favoriteRects = remember {
                            mutableStateMapOf<Int, Rect>()
                        }
                        val favoriteDensity = LocalDensity.current
                        val toggleFavoriteAt: (Int) -> Unit = { at ->
                            shownFavorites.getOrNull(at)?.let { folder ->
                                selectedFavoriteIds = if (folder.id in selectedFavoriteIds) {
                                    selectedFavoriteIds - folder.id
                                } else {
                                    selectedFavoriteIds + folder.id
                                }
                            }
                        }
                        if (selectedFavoriteIds.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        Res.string.common_selection_count,
                                        selectedFavoriteIds.size
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    val removed = selectedFavoriteIds.toList()
                                    removed.forEach(viewModel::removeFavorite)
                                    selectedFavoriteIds = emptySet()
                                    homeScope.launch {
                                        val result = snackbarHostState.showSnackbar(
                                            message = removedMessage,
                                            actionLabel = undoLabel,
                                            duration = SnackbarDuration.Long
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            removed.forEach(viewModel::restoreFavorite)
                                        }
                                    }
                                }) {
                                    Text(stringResource(Res.string.home_favorite_remove))
                                }
                                TextButton(onClick = {
                                    selectedFavoriteIds =
                                        shownFavorites.map { it.id }.toSet()
                                }) {
                                    Text(stringResource(Res.string.common_select_all))
                                }
                                TextButton(onClick = {
                                    val all = shownFavorites.map { it.id }.toSet()
                                    selectedFavoriteIds = invertSelection(
                                        selectedFavoriteIds.intersect(all), all
                                    )
                                }) {
                                    Text(stringResource(Res.string.files_invert_selection))
                                }
                                TextButton(onClick = { selectedFavoriteIds = emptySet() }) {
                                    Text(stringResource(Res.string.common_clear_selection))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .focusable()
                                .onPreviewKeyEvent { event ->
                                    if (event.type != KeyEventType.KeyDown) {
                                        return@onPreviewKeyEvent false
                                    }
                                    when {
                                        event.key == Key.Escape &&
                                            selectedFavoriteIds.isNotEmpty() -> {
                                            selectedFavoriteIds = emptySet()
                                            true
                                        }
                                        event.key == Key.A &&
                                            (event.isCtrlPressed || event.isMetaPressed) -> {
                                            val all = shownFavorites.map { it.id }.toSet()
                                            selectedFavoriteIds =
                                                if (selectedFavoriteIds.containsAll(all) &&
                                                    all.isNotEmpty()
                                                ) {
                                                    emptySet()
                                                } else {
                                                    all
                                                }
                                            true
                                        }
                                        else -> false
                                    }
                                }
                                .columnRubberBand(
                                itemRects = { favoriteRects.toMap() },
                                selectionMode = selectedFavoriteIds.isNotEmpty(),
                                onBandStart = favoriteBand::start,
                                onBandHits = { hits ->
                                    favoriteBand.hits(
                                        hits.mapNotNull {
                                            shownFavorites.getOrNull(it)?.id
                                        }.toSet()
                                    )
                                },
                                onBandEnd = favoriteBand::end,
                                onEmptyClick = { selectedFavoriteIds = emptySet() },
                                // The reorder-handle strip keeps its drag.
                                yieldStartX = with(favoriteDensity) { 34.dp.toPx() }
                            )
                        ) {
                            shownFavorites.forEachIndexed { index, folder ->
                                FavoriteFolderRow(
                                    folder = folder,
                                    displayName = state.favoriteAliases[folder.id] ?: folder.name,
                                    index = index,
                                    count = shownFavorites.size,
                                    selected = folder.id in selectedFavoriteIds,
                                    selectionModifier = Modifier
                                        .onGloballyPositioned { coordinates ->
                                            favoriteRects[index] = Rect(
                                                coordinates.positionInParent(),
                                                coordinates.size.toSize()
                                            )
                                        }
                                        .selectionClick(
                                        onToggle = {
                                            favoriteAnchor.toggle(index, toggleFavoriteAt)
                                        },
                                        onRange = {
                                            favoriteAnchor.range(
                                                index, toggleFavoriteAt
                                            ) { range ->
                                                favoriteBand.extendRange(
                                                    range.mapNotNull {
                                                        shownFavorites.getOrNull(it)?.id
                                                    }.toSet(),
                                                    reset = true
                                                )
                                                favoriteBand.end()
                                            }
                                        }
                                    ),
                                    onOpen = {
                                        if (selectedFavoriteIds.isNotEmpty()) {
                                            toggleFavoriteAt(index)
                                        } else {
                                            onOpenFolder(folder.id)
                                        }
                                    },
                                    onMove = { target ->
                                        viewModel.moveFavorite(folder.id, target)
                                    },
                                    onRename = { renameTarget = folder },
                                    onRemove = {
                                        viewModel.removeFavorite(folder.id)
                                        homeScope.launch {
                                            val result = snackbarHostState.showSnackbar(
                                                message = removedMessage,
                                                actionLabel = undoLabel,
                                                duration = SnackbarDuration.Long
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                viewModel.restoreFavorite(folder.id)
                                            }
                                        }
                                    }
                                )
                            }
                        }
                        renameTarget?.let { folder ->
                            FavoriteRenameDialog(
                                folder = folder,
                                currentAlias = state.favoriteAliases[folder.id],
                                onConfirm = { alias ->
                                    viewModel.setFavoriteAlias(folder.id, alias)
                                    renameTarget = null
                                },
                                onDismiss = { renameTarget = null }
                            )
                        }
                    }
                }
            }
            if (state.showRecentSection && state.recentFiles.isNotEmpty()) {
                item(key = "recent") {
                    Column(Modifier) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SectionHeader(stringResource(Res.string.home_section_recent))
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = onOpenRecent) { Text("See all") }
                        }
                        Spacer(Modifier.height(8.dp))
                        val recentState = rememberLazyListState()
                        val recentKeyboard = rememberKeyboardCollection(recentState, horizontal = true)
                        val recentSelection = rememberListSelection(
                            listState = recentState,
                            selected = selectedRecentIds,
                            onChange = { selectedRecentIds = it },
                            idAt = { index -> state.recentFiles.getOrNull(index)?.id },
                            allIds = { state.recentFiles.map { it.id }.toSet() },
                            horizontal = true
                        )
                        val recentPreview = rememberDirectLookPreview(
                            fileAt = { index -> state.recentFiles.getOrNull(index) },
                            sortField = FileSortField.DATE_ADDED,
                            sortDirection = SortDirection.DESCENDING,
                            onOpenFull = { file ->
                                onOpenFile(
                                    file.id,
                                    PreviewSequence(
                                        fileIds = state.recentFiles.map { it.id }
                                    )
                                )
                            },
                            onClosed = { recentKeyboard.refocusCurrent() },
                            toggleAt = { index ->
                                state.recentFiles.getOrNull(index)?.let { file ->
                                    selectedRecentIds = if (file.id in selectedRecentIds) {
                                        selectedRecentIds - file.id
                                    } else {
                                        selectedRecentIds + file.id
                                    }
                                }
                            },
                            sequence = {
                                PreviewSequence(
                                    fileIds = state.recentFiles.map { it.id }
                                )
                            }
                        )
                        if (selectedRecentIds.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        Res.string.common_selection_count,
                                        selectedRecentIds.size
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    viewModel.downloadFiles(selectedRecentIds.toList())
                                    selectedRecentIds = emptySet()
                                }) {
                                    Text(stringResource(Res.string.common_download))
                                }
                                TextButton(onClick = {
                                    selectedRecentIds =
                                        state.recentFiles.map { it.id }.toSet()
                                }) {
                                    Text(stringResource(Res.string.common_select_all))
                                }
                                TextButton(onClick = { recentSelection.invert() }) {
                                    Text(stringResource(Res.string.files_invert_selection))
                                }
                                TextButton(onClick = { selectedRecentIds = emptySet() }) {
                                    Text(stringResource(Res.string.common_clear_selection))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        LazyRow(
                            state = recentState,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .keyboardCollection(
                                    recentKeyboard,
                                    state.recentFiles.size,
                                    recentSelection.shortcuts(onPreview = recentPreview),
                                    label = stringResource(Res.string.home_section_recent)
                                )
                                .then(recentSelection.bandModifier)
                        ) {
                            itemsIndexed(state.recentFiles, key = { _, it -> it.id }) { index, file ->
                                val recentSelected = file.id in selectedRecentIds
                                Column(
                                    modifier = Modifier
                                        .keyboardCollectionItem(recentKeyboard, index)
                                        .then(recentSelection.rowModifier(index))
                                        .width(112.dp)
                                        .clip(MaterialTheme.shapes.large)
                                        .background(
                                            if (recentSelected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerLow
                                            }
                                        )
                                        .clickable(role = Role.Button) {
                                            if (selectedRecentIds.isNotEmpty()) {
                                                selectedRecentIds = if (recentSelected) {
                                                    selectedRecentIds - file.id
                                                } else {
                                                    selectedRecentIds + file.id
                                                }
                                                return@clickable
                                            }
                                            onOpenFile(
                                                file.id,
                                                PreviewSequence(
                                                    fileIds = state.recentFiles.map { it.id }
                                                )
                                            )
                                        }
                                        .padding(6.dp)
                                ) {
                                    Box {
                                        FileThumbnail(
                                            file = file,
                                            pillNumber = index + 1,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(100.dp)
                                                .clip(MaterialTheme.shapes.medium)
                                        )
                                        if (selectedRecentIds.isNotEmpty()) {
                                            SelectionCheckbox(
                                                checked = recentSelected,
                                                onClick = {
                                                    selectedRecentIds = if (recentSelected) {
                                                        selectedRecentIds - file.id
                                                    } else {
                                                        selectedRecentIds + file.id
                                                    }
                                                },
                                                modifier = Modifier.align(Alignment.TopEnd)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (state.storage.isNotEmpty()) {
                item(key = "storage") {
                    Column(Modifier) {
                        SectionHeader(stringResource(Res.string.home_section_storage))
                        Spacer(Modifier.height(8.dp))
                        StorageCard(
                            slices = state.storage,
                            modifier = Modifier.clickable { onOpenStorageByKind() }
                        )
                    }
                }
            }
            item(key = "collections") {
                Column(Modifier) {
                    CollectionLinks(
                        showArchived = state.showArchivedSection,
                        showHidden = state.showHiddenSection,
                        activeTransferCount = state.activeTransferCount,
                        offlineBytes = state.offlineBytes,
                        onOpenCollection = onOpenCollection,
                        onOpenTransfers = onOpenTransfers,
                        onOpenTrash = onOpenTrash
                    )
                }
            }
        }
        }
        }
    }
    }
}

@Composable
private fun CollectionLinks(
    showArchived: Boolean,
    showHidden: Boolean,
    activeTransferCount: Int,
    offlineBytes: Long,
    onOpenCollection: (CollectionType) -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenTrash: () -> Unit
) {
    GroupedList(horizontalPadding = 0.dp) {
        // Category types live in the tiles above, not in this list.
        CollectionType.entries.filter { it.category == null }.forEach { collection ->
            val visible = when (collection) {
                CollectionType.ARCHIVED -> showArchived
                CollectionType.HIDDEN -> showHidden
                else -> true
            }
            add(visible = visible) {
                CollectionRow(
                    icon = collection.icon,
                    title = stringResource(collection.titleRes),
                    subtitle = if (
                        collection == CollectionType.AVAILABLE_OFFLINE && offlineBytes > 0
                    ) {
                        stringResource(
                            Res.string.collection_offline_on_device,
                            Formatters.bytes(offlineBytes)
                        )
                    } else {
                        stringResource(collection.subtitleRes)
                    },
                    onClick = { onOpenCollection(collection) }
                )
            }
        }
        add {
            CollectionRow(
                icon = Icons.Filled.SwapVert,
                title = stringResource(Res.string.home_transfer_history),
                subtitle = if (activeTransferCount > 0) {
                    stringResource(Res.string.home_active_transfers, activeTransferCount)
                } else {
                    stringResource(Res.string.home_transfer_history_subtitle)
                },
                onClick = onOpenTransfers
            )
        }
        add {
            CollectionRow(
                icon = Icons.Filled.Delete,
                title = stringResource(Res.string.trash),
                subtitle = stringResource(Res.string.home_deleted_files_kept_removal),
                onClick = onOpenTrash
            )
        }
    }
}

@Composable
private fun PendingSyncCard(
    pending: PendingSync,
    runState: PublishRunState,
    onSyncNow: () -> Unit,
    onCancelSync: () -> Unit
) {
    // PC-32: the banner renders the publish run's real state. Before,
    // a stalled, retrying or cancelled sync was indistinguishable from
    // a working one — the count just froze. Cancel appears only while
    // a run is actually active (or waiting to retry); the count text
    // always shows the true remaining backlog, including after a stop.
    val runActive = runState is PublishRunState.Running ||
        runState is PublishRunState.WaitingRetry
    GroupedList(horizontalPadding = 0.dp) {
        add {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudSync,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(
                            when (runState) {
                                is PublishRunState.Stopped ->
                                    Res.string.home_sync_stopped
                                is PublishRunState.Failed ->
                                    Res.string.home_sync_failed
                                else -> Res.string.home_saving_changes
                            }
                        ),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = when (runState) {
                            is PublishRunState.Running -> {
                                // PC-35: a drain parked in a Telegram
                                // rate-limit wait says so, with the
                                // countdown — the pre-PC-35 banner
                                // repeated the frozen progress count for
                                // the whole wait.
                                val waitingSeconds = runState.waitingSecondsLeft
                                when {
                                    waitingSeconds != null ->
                                        stringResource(
                                            Res.string.home_sync_waiting_telegram,
                                            waitingSeconds
                                        )
                                    runState.total > 0 ->
                                        stringResource(
                                            Res.string.home_sync_progress,
                                            runState.published,
                                            runState.total
                                        )
                                    else -> pendingCountText(pending)
                                }
                            }
                            is PublishRunState.WaitingRetry ->
                                stringResource(Res.string.home_sync_retrying)
                            is PublishRunState.Failed ->
                                stringResource(
                                    Res.string.home_sync_failed_count,
                                    runState.failedFiles
                                )
                            else -> pendingCountText(pending)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    // PC-37: a failed run's reason rides under the
                    // count — for remote-missing files it names them,
                    // so the card never reports a bare unexplained
                    // number for a loss the user must know about.
                    val failedReason = (runState as? PublishRunState.Failed)?.reason
                    if (!failedReason.isNullOrBlank()) {
                        Text(
                            text = failedReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (runActive) {
                    TextButton(onClick = onCancelSync, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.home_sync_cancel))
                    }
                }
                TextButton(onClick = onSyncNow, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.home_sync_now))
                }
            }
        }
    }
}

/**
 * The sync card's resting and sticky states (PC-33), rendered when
 * the backlog is zero so Home always carries an honest sync status:
 * "All synced" after a completed drain, and a failed or stopped run
 * that stays visible until a later drain completes. The Sync now
 * button is retained in every state — the surface never disappears.
 */
@Composable
private fun SyncStatusCard(
    display: SyncCardDisplay,
    lastFinishedAtMs: Long?,
    onSyncNow: () -> Unit
) {
    val lastRunText = lastFinishedAtMs?.let {
        stringResource(Res.string.sync_last_run_time, formatSyncLastRun(it))
    }
    GroupedList(horizontalPadding = 0.dp) {
        add {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudSync,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(
                            when (display) {
                                is SyncCardDisplay.StickyFailed ->
                                    Res.string.home_sync_failed
                                SyncCardDisplay.StickyStopped ->
                                    Res.string.home_sync_stopped
                                else -> Res.string.sync_all_done
                            }
                        ),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    val subtitle = when (display) {
                        is SyncCardDisplay.StickyFailed -> stringResource(
                            Res.string.home_sync_failed_count,
                            display.failedFiles
                        )
                        else -> lastRunText
                    }
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // PC-37: the sticky failed card carries the run's
                    // reason too — remote-missing files stay named
                    // until a later drain completes and replaces the
                    // outcome.
                    val stickyReason = (display as? SyncCardDisplay.StickyFailed)?.reason
                    if (!stickyReason.isNullOrBlank()) {
                        Text(
                            text = stickyReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(onClick = onSyncNow, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.home_sync_now))
                }
            }
        }
    }
}

@Composable
private fun pendingCountText(pending: PendingSync): String =
    if (pending.files > 0) {
        pluralStringResource(
            Res.plurals.home_saving_changes_left,
            pending.files,
            pending.files
        )
    } else {
        stringResource(Res.string.home_saving_folder_changes)
    }

@Composable
private fun CollectionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BackupCard(
    state: HomeUiState,
    scanning: Boolean,
    onChooseFolders: () -> Unit,
    onScanNow: () -> Unit,
    onBackUpPending: () -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = MaterialTheme.shapes.extraLarge
    ) {
        val statusIcon = when {
            state.rebuilding -> Icons.Filled.CloudSync
            state.failedCount > 0 -> Icons.Outlined.ErrorOutline
            state.activeBackup?.status == BackupSessionStatus.PAUSED -> Icons.Filled.CloudSync
            state.pendingCount > 0 -> Icons.Filled.CloudUpload
            state.offline -> Icons.Filled.CloudOff
            else -> Icons.Filled.CloudDone
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.secondaryContainer
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)
                        )
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        text = when {
                            state.activeBackup?.status == BackupSessionStatus.RUNNING ->
                                stringResource(
                                    when (state.backupHold) {
                                        BackupHold.CHARGER -> Res.string.home_backup_waiting_charger
                                        BackupHold.WIFI -> Res.string.home_backup_waiting_wifi
                                        null -> Res.string.home_backing_up
                                    }
                                )

                            state.activeBackup?.status == BackupSessionStatus.PAUSED ->
                                stringResource(Res.string.home_backup_paused)

                            state.rebuilding -> stringResource(Res.string.home_status_rebuilding)
                            !state.countsKnown ->
                                stringResource(Res.string.home_counting_files)

                            state.totalFiles == 0 ->
                                stringResource(Res.string.home_backup_nothing_to_back_up)

                            state.failedCount > 0 ->
                                stringResource(Res.string.home_failed_count, state.failedCount)

                            state.pendingCount > 0 ->
                                stringResource(Res.string.home_waiting_count, state.pendingCount)

                            state.backedUpCount < state.totalFiles -> stringResource(
                                Res.string.home_not_backed_up_count,
                                state.totalFiles - state.backedUpCount
                            )

                            else -> stringResource(Res.string.app_backed_up)
                        },
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = backupFreshnessLabel(
                            countsKnown = state.countsKnown,
                            autoBackupEnabled = state.autoBackupEnabled,
                            lastBackupAt = state.lastBackupAt,
                            totalFiles = state.totalFiles,
                            backedUpCount = state.backedUpCount
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
            var lastSession by remember { mutableStateOf(state.activeBackup) }
            state.activeBackup?.let { lastSession = it }
            AnimatedVisibility(
                visible = state.activeBackup != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                lastSession?.let { session ->
                    Column {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val sessionButtonColors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                contentColor = MaterialTheme.colorScheme.primaryContainer
                            )
                            if (session.status == BackupSessionStatus.PAUSED) {
                                Button(
                                    onClick = { onResume(session.id) },
                                    shapes = ButtonDefaults.shapes(),
                                    colors = sessionButtonColors
                                ) { Text(stringResource(Res.string.common_resume)) }
                            } else {
                                Button(
                                    onClick = { onPause(session.id) },
                                    shapes = ButtonDefaults.shapes(),
                                    colors = sessionButtonColors
                                ) { Text(stringResource(Res.string.common_pause)) }
                            }
                            OutlinedButton(
                                onClick = { onCancel(session.id) },
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                        .copy(alpha = 0.5f)
                                )
                            ) { Text(stringResource(Res.string.common_cancel)) }
                        }
                        Spacer(Modifier.height(12.dp))
                        LinearWavyProgressIndicator(
                            progress = { session.progress },
                            amplitude = {
                                if (session.status == BackupSessionStatus.RUNNING) 1f else 0f
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                Res.string.home_session_progress,
                                session.completedFiles,
                                session.totalFiles
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = state.rebuilding && state.activeBackup == null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            AnimatedVisibility(
                visible = state.activeBackup == null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(Modifier.height(16.dp))
                    val foldersSelected = state.backupFoldersSelected
                    val pending = state.localOnlyCount
                    Button(
                        onClick = when {
                            pending > 0 -> onBackUpPending
                            foldersSelected -> onScanNow
                            else -> onChooseFolders
                        },
                        shapes = ButtonDefaults.shapes(),
                        enabled = !scanning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            contentColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Text(
                            when {
                                scanning -> stringResource(Res.string.home_scanning)
                                pending > 0 -> pluralStringResource(
                                    Res.plurals.home_back_up_pending,
                                    pending,
                                    pending
                                )

                                foldersSelected -> stringResource(Res.string.home_scan_now)
                                else -> stringResource(Res.string.home_choose_folders)
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Only shown when connectivity needs attention; a recovery shows briefly, then the row goes. */
@Composable
internal fun rememberConnectionStatus(
    offline: Boolean,
    connection: TelegramConnectionState,
    known: Boolean,
    claimFirstConnect: () -> Boolean
): ConnectionStatus? {
    val problem = when {
        !known -> null
        offline -> ConnectionStatus(
            ConnectionIndicator.OFFLINE,
            Res.string.home_status_offline
        )

        connection == TelegramConnectionState.READY -> null

        connection == TelegramConnectionState.UPDATING -> ConnectionStatus(
            ConnectionIndicator.WORKING,
            Res.string.home_status_syncing
        )

        else -> ConnectionStatus(
            ConnectionIndicator.WORKING,
            Res.string.home_status_connecting
        )
    }
    var shown by remember { mutableStateOf<ConnectionStatus?>(null) }
    var showRecovered by remember { mutableStateOf(false) }

    LaunchedEffect(problem, known) {
        if (problem != null) {
            showRecovered = false
            shown = problem
        } else if (shown != null || (known && claimFirstConnect())) {
            shown = null
            showRecovered = true
            delay(RECOVERED_VISIBLE_MS.milliseconds)
            showRecovered = false
        }
    }

    return shown ?: if (showRecovered) {
        ConnectionStatus(ConnectionIndicator.CONNECTED, Res.string.home_status_connected)
    } else {
        null
    }
}

@Composable
private fun StorageCard(slices: List<StorageSlice>, modifier: Modifier = Modifier) {
    val totalBytes = remember(slices) { slices.sumOf { it.totalBytes } }
    val totalFiles = remember(slices) { slices.sumOf { it.fileCount } }
    if (totalBytes <= 0L) return

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(
                    text = Formatters.bytes(totalBytes),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = pluralStringResource(Res.plurals.file_count, totalFiles, totalFiles),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(16.dp))
            StorageBar(slices = slices, totalBytes = totalBytes)
            Spacer(Modifier.height(16.dp))
            StorageLegend(slices = slices, totalBytes = totalBytes)
        }
    }
}

/** Every slice keeps a sliver, so nothing vanishes entirely. */
@Composable
private fun StorageBar(slices: List<StorageSlice>, totalBytes: Long) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT),
        horizontalArrangement = Arrangement.spacedBy(BAR_GAP)
    ) {
        slices.forEach { slice ->
            val fraction = (slice.totalBytes.toFloat() / totalBytes).coerceAtLeast(MIN_SLICE)
            Box(
                modifier = Modifier
                    .weight(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(slice.category.chartColor())
            )
        }
    }
}

private val LegendTextStyle: TextStyle
    @Composable get() = MaterialTheme.typography.bodyLarge

@Composable
private fun StorageLegend(slices: List<StorageSlice>, totalBytes: Long) {
    val percents = slices.map { slice ->
        val percent = slice.totalBytes * 100f / totalBytes
        if (percent < 1f) {
            stringResource(Res.string.home_storage_percent_min)
        } else {
            stringResource(Res.string.home_storage_percent, percent.roundToInt())
        }
    }
    val sizes = slices.map { Formatters.bytes(it.totalBytes) }
    val style = LegendTextStyle
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val percentWidth = with(density) {
        percents.maxOf { measurer.measure(it, style).size.width }.toDp()
    }
    val sizeWidth = with(density) {
        sizes.maxOf { measurer.measure(it, style).size.width }.toDp()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        slices.forEachIndexed { index, slice ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .padding(vertical = LEGEND_ROW_GAP),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(LEGEND_DOT)
                        .clip(CircleShape)
                        .background(slice.category.chartColor())
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = slice.category.label(),
                    style = style,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = percents[index],
                    style = style,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(percentWidth)
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = sizes[index],
                    style = style,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(sizeWidth)
                )
            }
        }
    }
}

@Composable
private fun backupFreshnessLabel(
    countsKnown: Boolean,
    autoBackupEnabled: Boolean,
    lastBackupAt: Long?,
    totalFiles: Int,
    backedUpCount: Int
): String = when {
    !countsKnown -> stringResource(Res.string.home_counting_files)
    !autoBackupEnabled -> stringResource(Res.string.home_backup_auto_off)
    /* Files indexed from an existing channel are already safe even though this
       device never ran a session, so claiming "no backup yet" would be wrong. */
    lastBackupAt == null && totalFiles > 0 && backedUpCount >= totalFiles ->
        stringResource(Res.string.home_backup_all_in_telegram)

    lastBackupAt == null -> stringResource(Res.string.home_backup_never)
    else -> when (val age = Formatters.relativeAge(lastBackupAt)) {
        AgeBucket.JustNow -> stringResource(Res.string.home_backup_just_now)
        is AgeBucket.Minutes -> stringResource(
            Res.string.home_backup_at,
            pluralStringResource(Res.plurals.backup_age_minutes, age.value, age.value)
        )

        is AgeBucket.Hours -> stringResource(
            Res.string.home_backup_at,
            pluralStringResource(Res.plurals.backup_age_hours, age.value, age.value)
        )

        is AgeBucket.Days -> stringResource(
            Res.string.home_backup_at,
            pluralStringResource(Res.plurals.backup_age_days, age.value, age.value)
        )

        is AgeBucket.Longer -> stringResource(
            Res.string.home_backup_at,
            Formatters.date(age.epochMillis)
        )
    }
}

private val AVATAR_SIZE = 32.dp
private const val RECOVERED_VISIBLE_MS = 2_000L
private val BAR_HEIGHT = 14.dp
private val BAR_GAP = 3.dp
private val LEGEND_DOT = 12.dp
private const val MIN_SLICE = 0.02f
private val LEGEND_ROW_GAP = 6.dp

/**
 * One favourite-folder tile on Home (spec Part 10.2): opens on click,
 * reorders by dragging the handle (Move up/down in the menu says the
 * same thing for keyboard and precision), renames the favourite without
 * renaming the folder, and removes it — the caller offers the Undo.
 */
@Composable
private fun FavoriteFolderRow(
    folder: DriveFolder,
    displayName: String,
    index: Int,
    count: Int,
    onOpen: () -> Unit,
    onMove: (Int) -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
    selected: Boolean = false,
    selectionModifier: Modifier = Modifier
) {
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var menuOpen by remember { mutableStateOf(false) }
    val rowHeightPx = with(LocalDensity.current) { 48.dp.toPx() }
    val dragging = dragOffsetPx != 0f
    Row(
        modifier = selectionModifier
            .fillMaxWidth()
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer { translationY = dragOffsetPx }
            .clip(MaterialTheme.shapes.medium)
            .background(
                when {
                    dragging -> MaterialTheme.colorScheme.surfaceContainerHigh
                    selected -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0f)
                }
            )
            .onDesktopContextClick { menuOpen = true }
            .clickable(role = Role.Button) { onOpen() }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.DragHandle,
            contentDescription = stringResource(Res.string.home_favorite_drag),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(20.dp)
                .pointerInput(folder.id, index, count) {
                    detectDragGestures(
                        onDragEnd = {
                            val steps = (dragOffsetPx / rowHeightPx).roundToInt()
                            dragOffsetPx = 0f
                            if (steps != 0) onMove(index + steps)
                        },
                        onDragCancel = { dragOffsetPx = 0f },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetPx = (dragOffsetPx + dragAmount.y).coerceIn(
                                -index * rowHeightPx,
                                (count - 1 - index) * rowHeightPx
                            )
                        }
                    )
                }
        )
        Spacer(Modifier.width(8.dp))
        Box {
            Icon(
                Icons.Filled.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            // The offline badge (Part 10.4) rides the folder icon on
            // Home's favourite tiles too.
            if (folder.isAvailableOffline) {
                Icon(
                    Icons.Filled.OfflinePin,
                    contentDescription = stringResource(
                        Res.string.common_content_description_available_offline
                    ),
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .size(13.dp)
                        .align(Alignment.BottomEnd)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                displayName,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (displayName != folder.name) {
                Text(
                    folder.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box {
            TooltipIconButton(
                tooltip = stringResource(Res.string.common_actions),
                onClick = { menuOpen = true }
            ) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = stringResource(Res.string.common_actions)
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.common_open)) },
                    onClick = {
                        menuOpen = false
                        onOpen()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.home_favorite_rename)) },
                    onClick = {
                        menuOpen = false
                        onRename()
                    }
                )
                if (index > 0) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.home_favorite_move_up)) },
                        onClick = {
                            menuOpen = false
                            onMove(index - 1)
                        }
                    )
                }
                if (index < count - 1) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.home_favorite_move_down)) },
                        onClick = {
                            menuOpen = false
                            onMove(index + 1)
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.home_favorite_remove)) },
                    onClick = {
                        menuOpen = false
                        onRemove()
                    }
                )
            }
        }
    }
}

@Composable
private fun FavoriteRenameDialog(
    folder: DriveFolder,
    currentAlias: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(folder.id) { mutableStateOf(currentAlias ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.home_favorite_rename)) },
        text = {
            Column {
                Text(
                    stringResource(Res.string.home_favorite_rename_message, folder.name),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) {
                Text(stringResource(Res.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.common_cancel))
            }
        }
    )
}
