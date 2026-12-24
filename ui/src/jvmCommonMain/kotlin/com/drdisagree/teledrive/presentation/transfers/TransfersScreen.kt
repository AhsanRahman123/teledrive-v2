package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.TransferStage
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.add
import com.drdisagree.teledrive.presentation.components.dialogContentMaxHeight
import com.drdisagree.teledrive.presentation.components.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.onDesktopContextClick
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.liftedTopAppBarColors
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.invertSelection
import com.drdisagree.teledrive.presentation.components.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.rememberLocalBandSelection
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.rememberToolbarLift
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.presentation.platform.LocalFileOpener
import com.drdisagree.teledrive.presentation.platform.LocalFileRevealer
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_clear
import com.drdisagree.teledrive.resources.common_close
import com.drdisagree.teledrive.resources.common_dismiss
import com.drdisagree.teledrive.resources.common_pause
import com.drdisagree.teledrive.resources.common_resume
import com.drdisagree.teledrive.resources.common_retry
import com.drdisagree.teledrive.resources.transfer_stage_joining
import com.drdisagree.teledrive.resources.transfer_stage_retrying
import com.drdisagree.teledrive.resources.transfer_stage_committing
import com.drdisagree.teledrive.resources.transfer_stage_preparing
import com.drdisagree.teledrive.resources.transfer_stage_checking
import com.drdisagree.teledrive.resources.transfer_stage_thumbnail
import com.drdisagree.teledrive.resources.transfer_stage_waiting_telegram
import com.drdisagree.teledrive.resources.transfer_stage_waiting_disk
import com.drdisagree.teledrive.resources.transfer_stage_sealing
import com.drdisagree.teledrive.resources.transfer_stage_verifying
import com.drdisagree.teledrive.resources.transfer_type_backup
import com.drdisagree.teledrive.resources.transfer_type_download
import com.drdisagree.teledrive.resources.transfer_type_restore
import com.drdisagree.teledrive.resources.transfer_type_upload
import com.drdisagree.teledrive.resources.transfers
import com.drdisagree.teledrive.resources.transfers_actions
import com.drdisagree.teledrive.resources.transfers_cancel
import com.drdisagree.teledrive.resources.transfers_cancel_transfers
import com.drdisagree.teledrive.resources.transfers_clear_finished
import com.drdisagree.teledrive.resources.transfers_clear_finished_transfers
import com.drdisagree.teledrive.resources.transfers_completed_canceled_entries_removed
import com.drdisagree.teledrive.resources.transfers_deselect_visible
import com.drdisagree.teledrive.resources.transfers_detail_added
import com.drdisagree.teledrive.resources.transfers_detail_completed
import com.drdisagree.teledrive.resources.transfers_detail_general
import com.drdisagree.teledrive.resources.transfers_detail_last_error
import com.drdisagree.teledrive.resources.transfers_detail_local_path
import com.drdisagree.teledrive.resources.transfers_detail_local_path_none
import com.drdisagree.teledrive.resources.transfers_detail_not_available
import com.drdisagree.teledrive.resources.transfers_detail_priority
import com.drdisagree.teledrive.resources.transfers_detail_progress
import com.drdisagree.teledrive.resources.transfers_detail_size
import com.drdisagree.teledrive.resources.transfers_detail_speed
import com.drdisagree.teledrive.resources.transfers_detail_stage
import com.drdisagree.teledrive.resources.transfers_detail_status
import com.drdisagree.teledrive.resources.transfers_detail_time_remaining
import com.drdisagree.teledrive.resources.transfers_detail_transferred
import com.drdisagree.teledrive.resources.transfers_detail_type
import com.drdisagree.teledrive.resources.transfers_details
import com.drdisagree.teledrive.resources.transfers_drag_reorder
import com.drdisagree.teledrive.resources.transfers_failed
import com.drdisagree.teledrive.resources.transfers_failed_downloads
import com.drdisagree.teledrive.resources.transfers_failed_transfers
import com.drdisagree.teledrive.resources.transfers_failed_uploads
import com.drdisagree.teledrive.resources.transfers_filter_all
import com.drdisagree.teledrive.resources.transfers_filter_completed
import com.drdisagree.teledrive.resources.transfers_filter_downloads
import com.drdisagree.teledrive.resources.transfers_filter_uploads
import com.drdisagree.teledrive.resources.transfers_finishing
import com.drdisagree.teledrive.resources.transfers_increase_priority
import com.drdisagree.teledrive.resources.transfers_lower_priority
import com.drdisagree.teledrive.resources.transfers_more_queued
import com.drdisagree.teledrive.resources.transfers_move_to_top
import com.drdisagree.teledrive.resources.transfers_no_match
import com.drdisagree.teledrive.resources.transfers_no_recent_progress
import com.drdisagree.teledrive.resources.transfers_no_transfers
import com.drdisagree.teledrive.resources.transfers_open_default
import com.drdisagree.teledrive.resources.transfers_open_in_app
import com.drdisagree.teledrive.resources.transfers_open_with
import com.drdisagree.teledrive.resources.transfers_queue_position
import com.drdisagree.teledrive.resources.transfers_transferred_of
import com.drdisagree.teledrive.resources.transfers_pause
import com.drdisagree.teledrive.resources.transfers_publish_now
import com.drdisagree.teledrive.resources.transfers_publish_waiting
import com.drdisagree.teledrive.resources.transfers_queued_running_paused_failed
import com.drdisagree.teledrive.resources.transfers_remote_missing
import com.drdisagree.teledrive.resources.transfers_resume
import com.drdisagree.teledrive.resources.transfers_retry_failed
import com.drdisagree.teledrive.resources.transfers_search_hint
import com.drdisagree.teledrive.resources.transfers_section_active
import com.drdisagree.teledrive.resources.transfers_section_finished
import com.drdisagree.teledrive.resources.transfers_section_paused
import com.drdisagree.teledrive.resources.transfers_summary_failed
import com.drdisagree.teledrive.resources.transfers_summary_paused
import com.drdisagree.teledrive.resources.transfers_summary_remaining
import com.drdisagree.teledrive.resources.transfers_summary_running
import com.drdisagree.teledrive.resources.transfers_summary_waiting
import com.drdisagree.teledrive.resources.transfers_select_visible
import com.drdisagree.teledrive.resources.transfers_show_in_folder
import com.drdisagree.teledrive.resources.transfers_shown_selected
import com.drdisagree.teledrive.resources.files_invert_selection
import com.drdisagree.teledrive.resources.picker_sort
import com.drdisagree.teledrive.resources.transfers_sort_largest
import com.drdisagree.teledrive.resources.transfers_sort_name
import com.drdisagree.teledrive.resources.transfers_sort_newest
import com.drdisagree.teledrive.resources.transfers_sort_oldest
import com.drdisagree.teledrive.resources.transfers_sort_priority
import com.drdisagree.teledrive.resources.transfers_sort_smallest
import com.drdisagree.teledrive.resources.transfers_sort_status
import com.drdisagree.teledrive.resources.transfers_state_canceled
import com.drdisagree.teledrive.resources.transfers_state_completed
import com.drdisagree.teledrive.resources.transfers_state_paused
import com.drdisagree.teledrive.resources.transfers_state_queued
import com.drdisagree.teledrive.resources.transfers_state_running
import com.drdisagree.teledrive.resources.transfers_uploads_downloads_appear_here
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.abs
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer

internal enum class TransferFilter { ALL, DOWNLOADS, UPLOADS, FAILED, COMPLETED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransfersScreen(
    onBack: () -> Unit,
    onOpenFile: (String) -> Unit = {},
    viewModel: TransfersViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val fileRevealer = LocalFileRevealer.current
    val fileOpener = LocalFileOpener.current
    var confirmClearFinished by remember { mutableStateOf(false) }
    var confirmCancelAll by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf(TransferFilter.ALL) }
    var selectedTransferIds by remember { mutableStateOf(emptySet<String>()) }
    var detailsTransferId by remember { mutableStateOf<String?>(null) }
    var speedClock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var draggedTransferId by remember { mutableStateOf<String?>(null) }
    var draggedOffsetY by remember { mutableStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            speedClock = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    if (confirmClearFinished) {
        ConfirmDialog(
            title = stringResource(Res.string.transfers_clear_finished_transfers),
            message = stringResource(Res.string.transfers_completed_canceled_entries_removed),
            confirmLabel = stringResource(Res.string.common_clear),
            onConfirm = {
                confirmClearFinished = false
                viewModel.clearFinished()
            },
            onDismiss = { confirmClearFinished = false }
        )
    }

    if (confirmCancelAll) {
        ConfirmDialog(
            title = stringResource(Res.string.transfers_cancel_transfers),
            message = stringResource(Res.string.transfers_queued_running_paused_failed),
            confirmLabel = stringResource(Res.string.transfers_cancel),
            destructive = true,
            onConfirm = {
                confirmCancelAll = false
                viewModel.cancelAll()
            },
            onDismiss = { confirmCancelAll = false }
        )
    }

    // Resolved from live state so the dialog's progress keeps moving.
    val detailsTransfer = detailsTransferId?.let { id ->
        (state.active + state.paused + state.failed + state.completed)
            .firstOrNull { it.id == id }
    }
    if (detailsTransfer != null) {
        TransferDetailsDialog(
            transfer = detailsTransfer,
            onDismiss = { detailsTransferId = null }
        )
    }

    val listState = rememberLazyListState()
    val lifted by rememberToolbarLift(listState)

    Scaffold(
        topBar = {
            TopAppBar(
                colors = liftedTopAppBarColors(lifted),
                title = { Text(stringResource(Res.string.transfers)) },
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
                actions = {
                    if (state.active.isNotEmpty()) {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.transfers_pause),
                            onClick = viewModel::pauseAll
                        ) {
                            Icon(
                                Icons.Filled.Pause,
                                contentDescription = stringResource(Res.string.transfers_pause)
                            )
                        }
                    } else if (state.paused.isNotEmpty()) {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.transfers_resume),
                            onClick = viewModel::resumeAll
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = stringResource(Res.string.transfers_resume)
                            )
                        }
                    }
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.common_actions),
                        onClick = { showMenu = true }
                    ) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = stringResource(Res.string.common_actions)
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.transfers_cancel)) },
                            enabled = state.active.isNotEmpty() ||
                                    state.paused.isNotEmpty() ||
                                    state.failed.isNotEmpty(),
                            onClick = {
                                showMenu = false
                                confirmCancelAll = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.transfers_clear_finished)) },
                            enabled = state.completed.isNotEmpty(),
                            onClick = {
                                showMenu = false
                                confirmClearFinished = true
                            }
                        )
                    }
                }
            )
        }
    ) { padding ->
        val isEmpty = state.active.isEmpty() && state.paused.isEmpty() &&
                state.failed.isEmpty() && state.completed.isEmpty()
        val syncNeedsSurface = state.pendingPublishCount > 0 || state.remoteMissingCount > 0
        if (isEmpty && !state.loading && !syncNeedsSurface) {
            EmptyState(
                icon = Icons.Outlined.SwapVert,
                title = stringResource(Res.string.transfers_no_transfers),
                description = stringResource(Res.string.transfers_uploads_downloads_appear_here),
                modifier = Modifier.padding(padding)
            )
            return@Scaffold
        }

        val visibleActive = filterAndSortTransfers(state.active, typeFilter, searchQuery, sortOrder).map { transfer ->
            // A job can sit in RUNNING while waiting for a native download
            // resource; never keep showing the last rate once progress stops.
            if (
                transfer.state == TransferState.RUNNING &&
                transfer.speedBytesPerSecond > 0L &&
                speedClock - transfer.updatedAt > SPEED_STALE_AFTER_MS
            ) {
                transfer.copy(speedBytesPerSecond = 0L)
            } else {
                transfer
            }
        }
        val visiblePaused = filterAndSortTransfers(state.paused, typeFilter, searchQuery, sortOrder)
        val visibleFailed = filterAndSortTransfers(state.failed, typeFilter, searchQuery, sortOrder)
        val visibleCompleted = filterAndSortTransfers(state.completed, typeFilter, searchQuery, sortOrder)
        val visibleTransfers = visibleActive + visiblePaused + visibleFailed + visibleCompleted
        val visibleIds = visibleTransfers.map { it.id }.toSet()
        val selectedTransfers = visibleTransfers.filter { it.id in selectedTransferIds }
        val allVisibleSelected =
            visibleIds.isNotEmpty() && visibleIds.all { it in selectedTransferIds }
        val unfiltered = typeFilter == TransferFilter.ALL && searchQuery.isBlank()
        val activeTotal = if (unfiltered) state.activeTotal else visibleActive.size
        val pausedTotal = if (unfiltered) state.pausedTotal else visiblePaused.size
        val failedTotal = if (unfiltered) state.failedTotal else visibleFailed.size
        val completedTotal = if (unfiltered) state.completedTotal else visibleCompleted.size
        val activeTitle = stringResource(Res.string.transfers_section_active)
        val pausedTitle = stringResource(Res.string.transfers_section_paused)
        val finishedTitle = stringResource(Res.string.transfers_section_finished)
        val failedTitle = failedSectionTitle(visibleFailed)
        val rows = buildList {
            // The sync strip, when shown, is lazy item 0; keep rows
            // index-aligned with the lazy list for keyboard navigation.
            if (syncNeedsSurface) add(null)
            listOf(
                visibleActive to activeTotal,
                visiblePaused to pausedTotal,
                visibleFailed to failedTotal,
                visibleCompleted to completedTotal
            ).forEach { (transfers, total) ->
                if (transfers.isEmpty()) return@forEach
                add(null)
                addAll(transfers)
                if (total > transfers.size) add(null)
            }
        }
        val keyboard = rememberKeyboardCollection(listState) { rows.getOrNull(it) != null }
        // Rubber band + modifier clicks, same rules as Files. Lazy
        // indices sit one past rows indices (the toolbar item).
        val bandSelection = rememberLocalBandSelection(selectedTransferIds) {
            selectedTransferIds = it
        }
        val selectionAnchor = rememberSelectionAnchor()
        // Reorder handles keep their drag: their bounds (in list
        // coordinates) are yield zones for a plain band press.
        var listRoot by remember { mutableStateOf(Offset.Zero) }
        val handleRects = remember { mutableStateMapOf<String, Rect>() }
        val toggleTransferAt: (Int) -> Unit = { rowIndex ->
            rows.getOrNull(rowIndex)?.let { transfer ->
                selectedTransferIds = if (transfer.id in selectedTransferIds) {
                    selectedTransferIds - transfer.id
                } else {
                    selectedTransferIds + transfer.id
                }
            }
        }
        val dragSelect = rememberDragSelect(
            listState = listState,
            onStart = { bandSelection.start(
                com.drdisagree.teledrive.presentation.components.BandSelectMode.ADD
            ) },
            onRange = { range ->
                bandSelection.hits(
                    range.mapNotNull { rows.getOrNull(it - 1)?.id }.toSet()
                )
            },
            onEnd = bandSelection::end,
            selectionMode = selectedTransferIds.isNotEmpty(),
            isItem = { index -> rows.getOrNull(index - 1) != null },
            onBandStart = bandSelection::start,
            onBandHits = { hits ->
                bandSelection.hits(
                    hits.mapNotNull { rows.getOrNull(it - 1)?.id }.toSet()
                )
            },
            onBandEnd = bandSelection::end,
            onEmptyClick = { selectedTransferIds = emptySet() },
            yieldZones = {
                val liveIds = rows.mapNotNull { it?.id }.toSet()
                handleRects.filterKeys { it in liveIds }.values.toList()
            }
        )
        val toggleSelectVisible: () -> Unit = {
            selectedTransferIds = if (allVisibleSelected) {
                selectedTransferIds - visibleIds
            } else {
                selectedTransferIds + visibleIds
            }
        }
        val shortcuts = CollectionShortcuts(
            onToggleSelect = toggleTransferAt,
            onSelectAll = toggleSelectVisible,
            onDelete = { index ->
                rows.getOrNull(index)
                    ?.takeIf { it !in state.completed }
                    ?.let { viewModel.cancel(it.id) }
            },
            onBack = onBack,
            onClear = if (selectedTransferIds.isNotEmpty()) {
                { selectedTransferIds = emptySet() }
            } else {
                null
            },
            onExtendSelection = { range, reset ->
                bandSelection.extendRange(
                    range.mapNotNull { rows.getOrNull(it)?.id }.toSet(),
                    reset
                )
            }
        )
        val itemModifier: @Composable (TransferTask) -> Modifier = { transfer ->
            val rowIndex = rows.indexOf(transfer)
            Modifier
                .keyboardCollectionItem(keyboard, rowIndex)
                .selectionClick(
                    onToggle = { selectionAnchor.toggle(rowIndex, toggleTransferAt) },
                    onRange = {
                        selectionAnchor.range(rowIndex, toggleTransferAt) { range ->
                            bandSelection.extendRange(
                                range.mapNotNull { rows.getOrNull(it)?.id }.toSet(),
                                reset = true
                            )
                            bandSelection.end()
                        }
                    }
                )
        }
        // Queue position (parity 207): claim order is priority then
        // age, per direction; only waiting rows carry a position.
        val queuePositions: Map<String, Int> = buildMap {
            listOf(true, false).forEach { incoming ->
                (state.active + state.paused)
                    .filter {
                        it.type.isIncoming == incoming &&
                            (it.state == TransferState.QUEUED ||
                                it.state == TransferState.PAUSED)
                    }
                    .sortedWith(
                        compareByDescending<TransferTask> { it.priority }
                            .thenBy { it.createdAt }
                    )
                    .forEachIndexed { index, transfer -> put(transfer.id, index + 1) }
            }
        }
        // Mouse drag on the handle (parity 210), uploads and downloads
        // alike; the row itself keeps its click. Reorder stays inside
        // the dragged transfer's own direction queue.
        val dragHandleModifier: (TransferTask, String, List<TransferTask>) -> Modifier =
            { transfer, sectionKey, pool ->
            val canDrag = transfer.state == TransferState.RUNNING ||
                transfer.state == TransferState.QUEUED ||
                transfer.state == TransferState.PAUSED
            if (canDrag) {
                val directionIds = pool
                    .filter { it.type.isIncoming == transfer.type.isIncoming }
                    .map { it.id }
                Modifier
                    .onGloballyPositioned { coordinates ->
                        handleRects[transfer.id] = Rect(
                            coordinates.positionInRoot() - listRoot,
                            coordinates.size.toSize()
                        )
                    }
                    .pointerInput(transfer.id, directionIds) {
                    detectDragGestures(
                        onDragStart = {
                            draggedTransferId = transfer.id
                            draggedOffsetY = 0f
                        },
                        onDragEnd = {
                            val items = listState.layoutInfo.visibleItemsInfo
                            val draggedInfo = items.firstOrNull {
                                it.key == "$sectionKey-${transfer.id}"
                            }
                            val draggedCenter = draggedInfo?.let {
                                it.offset + it.size / 2 + draggedOffsetY
                            }
                            val targetId = if (draggedCenter != null) {
                                items.asSequence()
                                    .filter { info ->
                                        val key = info.key.toString()
                                        key.startsWith("$sectionKey-") &&
                                            key.removePrefix("$sectionKey-") in directionIds
                                    }
                                    .minByOrNull { info ->
                                        abs(draggedCenter - (info.offset + info.size / 2))
                                    }
                                    ?.key
                                    ?.toString()
                                    ?.removePrefix("$sectionKey-")
                            } else {
                                null
                            }
                            val reordered = directionIds.toMutableList()
                            val fromIndex = reordered.indexOf(transfer.id)
                            val toIndex = targetId?.let(reordered::indexOf) ?: -1
                            if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
                                val moved = reordered.removeAt(fromIndex)
                                reordered.add(toIndex, moved)
                                // Manual order becomes the active sort after a drop.
                                viewModel.setSortOrder("PRIORITY")
                                viewModel.reorderTransfers(
                                    reordered,
                                    incoming = transfer.type.isIncoming
                                )
                            }
                            draggedTransferId = null
                            draggedOffsetY = 0f
                        },
                        onDragCancel = {
                            draggedTransferId = null
                            draggedOffsetY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (draggedTransferId == transfer.id) {
                                draggedOffsetY += dragAmount.y
                            }
                        }
                    )
                }
            } else {
                Modifier
            }
        }
        val dragRowModifier: (TransferTask) -> Modifier = { transfer ->
            Modifier.graphicsLayer {
                translationY = if (draggedTransferId == transfer.id) draggedOffsetY else 0f
            }
        }
        val actionsFocusable: (TransferTask) -> Boolean = { transfer ->
            keyboard.current == rows.indexOf(transfer)
        }
        val onSelect: (TransferTask) -> (Boolean) -> Unit = { transfer ->
            { checked ->
                selectedTransferIds = if (checked) {
                    selectedTransferIds + transfer.id
                } else {
                    selectedTransferIds - transfer.id
                }
            }
        }
        DesktopVerticalScrollContainer(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            edgeControlsTopPadding = padding.calculateTopPadding() + 8.dp
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { listRoot = it.positionInRoot() }
                .keyboardCollection(keyboard, rows.size, shortcuts)
                .middleMouseAutoscroll(listState)
                .then(dragSelect),
            contentPadding = padding.add(horizontal = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "transfer-toolbar") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // What the app is doing right now, in words and true
                    // counts: running/waiting/paused/failed and the bytes
                    // still left across the unfinished queue.
                    val runningTasks = state.active.filter {
                        it.state == TransferState.RUNNING
                    }
                    val runningCount = runningTasks.size
                    // Honest concurrency: "2 running" while one
                    // file moves and one sits in Preparing read
                    // as a lie. Moving and in-stage counts are
                    // said separately, by stage.
                    val movingCount = transferMovingCount(runningTasks)
                    val stageCounts = runningTasks
                        .mapNotNull { it.stage }
                        .groupingBy { it }.eachCount()
                    val waitingCount = state.active.count {
                        it.state == TransferState.QUEUED
                    }
                    val remainingBytes = (state.active + state.paused).sumOf {
                        (it.sizeBytes - it.transferredBytes).coerceAtLeast(0L)
                    }
                    val summaryParts = buildList {
                        if (movingCount > 0) {
                            add("$movingCount moving")
                        }
                        stageCounts.forEach { (stage, count) ->
                            add(
                                "$count " + when (stage) {
                                    TransferStage.PREPARING -> "preparing"
                                    TransferStage.CHECKING -> "checking file"
                                    TransferStage.THUMBNAIL -> "making thumbnail"
                                    TransferStage.WAITING_TELEGRAM ->
                                        "waiting for Telegram"
                                    TransferStage.WAITING_DISK ->
                                        "waiting for disk space"
                                    TransferStage.SEALING -> "sealing"
                                    TransferStage.JOINING -> "joining parts"
                                    TransferStage.VERIFYING -> "verifying"
                                    TransferStage.RETRYING -> "retrying"
                                    TransferStage.COMMITTING -> "finishing"
                                }
                            )
                        }
                        if (runningCount > 0 && movingCount == 0 &&
                            stageCounts.isEmpty()
                        ) {
                            add(stringResource(
                                Res.string.transfers_summary_running, runningCount
                            ))
                        }
                        if (waitingCount > 0) {
                            add(stringResource(
                                Res.string.transfers_summary_waiting, waitingCount
                            ))
                        }
                        if (state.paused.isNotEmpty()) {
                            add(stringResource(
                                Res.string.transfers_summary_paused, state.paused.size
                            ))
                        }
                        if (state.failed.isNotEmpty()) {
                            add(stringResource(
                                Res.string.transfers_summary_failed, state.failed.size
                            ))
                        }
                        if (remainingBytes > 0) {
                            add(stringResource(
                                Res.string.transfers_summary_remaining,
                                Formatters.bytes(remainingBytes)
                            ))
                        }
                    }
                    if (summaryParts.isNotEmpty()) {
                        Text(
                            text = summaryParts.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.drdisagree.teledrive.presentation
                            .components.AppSearchField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.weight(1f),
                            placeholder = stringResource(
                                Res.string.transfers_search_hint
                            )
                        )
                        Box {
                            // Labelled sort control (problem 22: the
                            // bare current-value text was not
                            // recognisable as sorting).
                            TextButton(onClick = { showSortMenu = true }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = null
                                )
                                Text(
                                    stringResource(Res.string.picker_sort) +
                                        ": " + sortLabel(sortOrder)
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                SORT_OPTIONS.forEach { (value, labelRes) ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(labelRes)) },
                                        onClick = {
                                            viewModel.setSortOrder(value)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = typeFilter == TransferFilter.ALL,
                            onClick = { typeFilter = TransferFilter.ALL },
                            label = { Text(stringResource(Res.string.transfers_filter_all)) }
                        )
                        FilterChip(
                            selected = typeFilter == TransferFilter.DOWNLOADS,
                            onClick = { typeFilter = TransferFilter.DOWNLOADS },
                            label = {
                                Text(stringResource(Res.string.transfers_filter_downloads))
                            }
                        )
                        FilterChip(
                            selected = typeFilter == TransferFilter.UPLOADS,
                            onClick = { typeFilter = TransferFilter.UPLOADS },
                            label = { Text(stringResource(Res.string.transfers_filter_uploads)) }
                        )
                        FilterChip(
                            selected = typeFilter == TransferFilter.FAILED,
                            onClick = { typeFilter = TransferFilter.FAILED },
                            label = { Text(stringResource(Res.string.transfers_failed)) }
                        )
                        FilterChip(
                            selected = typeFilter == TransferFilter.COMPLETED,
                            onClick = { typeFilter = TransferFilter.COMPLETED },
                            label = {
                                Text(stringResource(Res.string.transfers_filter_completed))
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = allVisibleSelected,
                            onCheckedChange = { checked ->
                                selectedTransferIds = if (checked) {
                                    selectedTransferIds + visibleIds
                                } else {
                                    selectedTransferIds - visibleIds
                                }
                            },
                            enabled = visibleIds.isNotEmpty()
                        )
                        Text(
                            text = stringResource(
                                Res.string.transfers_shown_selected,
                                visibleIds.size,
                                selectedTransferIds.intersect(visibleIds).size
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = toggleSelectVisible,
                            enabled = visibleIds.isNotEmpty()
                        ) {
                            Text(
                                stringResource(
                                    if (allVisibleSelected) {
                                        Res.string.transfers_deselect_visible
                                    } else {
                                        Res.string.transfers_select_visible
                                    }
                                )
                            )
                        }
                    }
                    if (selectedTransfers.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (selectedTransfers.any {
                                    it.state == TransferState.QUEUED ||
                                            it.state == TransferState.RUNNING
                                }
                            ) {
                                TextButton(
                                    onClick = {
                                        viewModel.pauseSelected(selectedTransfers.map { it.id })
                                    }
                                ) {
                                    Text(stringResource(Res.string.common_pause))
                                }
                            }
                            if (selectedTransfers.any { it.state == TransferState.PAUSED }) {
                                TextButton(
                                    onClick = {
                                        viewModel.resumeSelected(selectedTransfers.map { it.id })
                                    }
                                ) {
                                    Text(stringResource(Res.string.common_resume))
                                }
                            }
                            if (selectedTransfers.any { it.state == TransferState.FAILED }) {
                                TextButton(
                                    onClick = {
                                        viewModel.retrySelected(
                                            selectedTransfers
                                                .filter { it.state == TransferState.FAILED }
                                                .map { it.id }
                                        )
                                    }
                                ) {
                                    Text(stringResource(Res.string.transfers_retry_failed))
                                }
                            }
                            TextButton(
                                onClick = {
                                    viewModel.cancelSelected(
                                        selectedTransfers
                                            .filter { !it.state.isTerminal }
                                            .map { it.id }
                                    )
                                    selectedTransferIds = selectedTransferIds - visibleIds
                                },
                                enabled = selectedTransfers.any { !it.state.isTerminal }
                            ) {
                                Text(stringResource(Res.string.common_cancel))
                            }
                            TextButton(onClick = {
                                selectedTransferIds = invertSelection(
                                    selectedTransferIds.intersect(visibleIds),
                                    visibleIds
                                )
                            }) {
                                Text(stringResource(Res.string.files_invert_selection))
                            }
                            TextButton(onClick = { selectedTransferIds = emptySet() }) {
                                Text(stringResource(Res.string.common_clear))
                            }
                        }
                    }
                }
            }
            if (syncNeedsSurface) {
                item(key = "sync-strip") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (state.pendingPublishCount > 0) {
                                    Text(
                                        text = stringResource(
                                            Res.string.transfers_publish_waiting,
                                            state.pendingPublishCount
                                        ),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                if (state.remoteMissingCount > 0) {
                                    Text(
                                        text = stringResource(
                                            Res.string.transfers_remote_missing,
                                            state.remoteMissingCount
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            if (state.pendingPublishCount > 0) {
                                TextButton(onClick = viewModel::publishNow) {
                                    Text(stringResource(Res.string.transfers_publish_now))
                                }
                            }
                        }
                    }
                }
            }
            if (visibleTransfers.isEmpty() && !isEmpty) {
                item(key = "transfer-empty-filter") {
                    Text(
                        text = stringResource(Res.string.transfers_no_match),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            section("active", activeTitle, visibleActive, activeTotal) { transfer ->
                TransferRow(
                    transfer = transfer,
                    speedClock = speedClock,
                    primaryIcon = Icons.Filled.Pause,
                    primaryLabel = stringResource(Res.string.common_pause),
                    onPrimary = { viewModel.pause(transfer.id) },
                    onCancel = { viewModel.cancel(transfer.id) },
                    onPriorityChange = { viewModel.setPriority(transfer.id, it) },
                    onMoveToTop = { viewModel.moveTransferToTop(transfer.id) },
                    dragEnabled = true,
                    dragHandleModifier = dragHandleModifier(transfer, "active", visibleActive),
                    queuePosition = queuePositions[transfer.id],
                    onOpenInApp = transfer.fileId?.let { id -> { onOpenFile(id) } },
                    onShowInFolder = transfer.localPath
                        ?.takeIf { fileRevealer != null }
                        ?.let { path -> { fileRevealer?.reveal(path) } },
                    onOpenWith = transfer.localPath
                        ?.takeIf { fileOpener != null }
                        ?.let { path -> { fileOpener?.openWith(path) } },
                    onOpenDefault = transfer.localPath
                        ?.takeIf { fileOpener != null }
                        ?.let { path -> { fileOpener?.openDefault(path) } },
                    selected = transfer.id in selectedTransferIds,
                    onSelect = onSelect(transfer),
                    onDetails = { detailsTransferId = transfer.id },
                    actionsFocusable = actionsFocusable(transfer),
                    modifier = itemModifier(transfer).then(dragRowModifier(transfer))
                )
            }
            section("paused", pausedTitle, visiblePaused, pausedTotal) { transfer ->
                TransferRow(
                    transfer = transfer,
                    speedClock = speedClock,
                    primaryIcon = Icons.Filled.PlayArrow,
                    primaryLabel = stringResource(Res.string.common_resume),
                    onPrimary = { viewModel.resume(transfer.id) },
                    onCancel = { viewModel.cancel(transfer.id) },
                    onPriorityChange = { viewModel.setPriority(transfer.id, it) },
                    onMoveToTop = { viewModel.moveTransferToTop(transfer.id) },
                    dragEnabled = true,
                    dragHandleModifier = dragHandleModifier(
                        transfer, "paused", visiblePaused
                    ),
                    queuePosition = queuePositions[transfer.id],
                    onOpenInApp = transfer.fileId?.let { id -> { onOpenFile(id) } },
                    onShowInFolder = transfer.localPath
                        ?.takeIf { fileRevealer != null }
                        ?.let { path -> { fileRevealer?.reveal(path) } },
                    onOpenWith = transfer.localPath
                        ?.takeIf { fileOpener != null }
                        ?.let { path -> { fileOpener?.openWith(path) } },
                    onOpenDefault = transfer.localPath
                        ?.takeIf { fileOpener != null }
                        ?.let { path -> { fileOpener?.openDefault(path) } },
                    selected = transfer.id in selectedTransferIds,
                    onSelect = onSelect(transfer),
                    onDetails = { detailsTransferId = transfer.id },
                    actionsFocusable = actionsFocusable(transfer),
                    modifier = itemModifier(transfer).then(dragRowModifier(transfer))
                )
            }
            section("failed", failedTitle, visibleFailed, failedTotal) { transfer ->
                TransferRow(
                    transfer = transfer,
                    speedClock = speedClock,
                    primaryIcon = Icons.Filled.Refresh,
                    primaryLabel = stringResource(Res.string.common_retry),
                    onPrimary = { viewModel.retry(transfer.id) },
                    onCancel = { viewModel.cancel(transfer.id) },
                    onPriorityChange = { viewModel.setPriority(transfer.id, it) },
                    onOpenInApp = transfer.fileId?.let { id -> { onOpenFile(id) } },
                    onShowInFolder = transfer.localPath
                        ?.takeIf { fileRevealer != null }
                        ?.let { path -> { fileRevealer?.reveal(path) } },
                    onOpenWith = transfer.localPath
                        ?.takeIf { fileOpener != null }
                        ?.let { path -> { fileOpener?.openWith(path) } },
                    selected = transfer.id in selectedTransferIds,
                    onSelect = onSelect(transfer),
                    onDetails = { detailsTransferId = transfer.id },
                    actionsFocusable = actionsFocusable(transfer),
                    modifier = itemModifier(transfer)
                )
            }
            section("finished", finishedTitle, visibleCompleted, completedTotal) { transfer ->
                TransferRow(
                    transfer = transfer,
                    speedClock = speedClock,
                    onOpenInApp = transfer.fileId?.let { id -> { onOpenFile(id) } },
                    onShowInFolder = transfer.localPath
                        ?.takeIf { fileRevealer != null }
                        ?.let { path -> { fileRevealer?.reveal(path) } },
                    onOpenWith = transfer.localPath
                        ?.takeIf { fileOpener != null }
                        ?.let { path -> { fileOpener?.openWith(path) } },
                    onOpenDefault = transfer.localPath
                        ?.takeIf { fileOpener != null }
                        ?.let { path -> { fileOpener?.openDefault(path) } },
                    selected = transfer.id in selectedTransferIds,
                    onSelect = onSelect(transfer),
                    onDetails = { detailsTransferId = transfer.id },
                    actionsFocusable = actionsFocusable(transfer),
                    modifier = itemModifier(transfer)
                )
            }
        }
        }
    }
}

internal fun filterAndSortTransfers(
    items: List<TransferTask>,
    typeFilter: TransferFilter,
    searchQuery: String,
    sortOrder: String
): List<TransferTask> =
    items.asSequence()
        .filter { transfer ->
            val typeMatches = when (typeFilter) {
                TransferFilter.DOWNLOADS -> transfer.type.isIncoming
                TransferFilter.UPLOADS -> !transfer.type.isIncoming
                TransferFilter.FAILED -> transfer.state == TransferState.FAILED
                TransferFilter.COMPLETED -> transfer.state == TransferState.COMPLETED
                TransferFilter.ALL -> true
            }
            typeMatches && (searchQuery.isBlank() ||
                    transfer.displayName.contains(searchQuery.trim(), ignoreCase = true))
        }
        .let { sequence ->
            when (sortOrder) {
                "PRIORITY" -> sequence.sortedWith(
                    compareByDescending<TransferTask> { it.priority }
                        .thenBy { it.createdAt }
                )
                "LARGEST" -> sequence.sortedByDescending { it.sizeBytes }
                "SMALLEST" -> sequence.sortedBy { it.sizeBytes }
                "NEWEST" -> sequence.sortedByDescending { it.createdAt }
                "OLDEST" -> sequence.sortedBy { it.createdAt }
                "NAME" -> sequence.sortedBy { it.displayName.lowercase() }
                else -> sequence.sortedWith(
                    compareByDescending<TransferTask> { it.progress }
                        .thenBy { it.createdAt }
                )
            }
        }.toList()


private val SORT_OPTIONS = listOf(
    "STATUS" to Res.string.transfers_sort_status,
    "PRIORITY" to Res.string.transfers_sort_priority,
    "LARGEST" to Res.string.transfers_sort_largest,
    "SMALLEST" to Res.string.transfers_sort_smallest,
    "NEWEST" to Res.string.transfers_sort_newest,
    "OLDEST" to Res.string.transfers_sort_oldest,
    "NAME" to Res.string.transfers_sort_name
)

@Composable
private fun sortLabel(sortOrder: String): String =
    stringResource(
        SORT_OPTIONS.firstOrNull { it.first == sortOrder }?.second
            ?: Res.string.transfers_sort_status
    )

@Composable
private fun TransferDetailsDialog(
    transfer: TransferTask,
    onDismiss: () -> Unit
) {
    var showProgress by remember(transfer.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(transfer.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            // Bounded + scrolling (A14): long path/error must not
            // grow the dialog past the window.
            Column(
                modifier = Modifier
                    .heightIn(max = dialogContentMaxHeight())
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showProgress,
                        onClick = { showProgress = false },
                        label = { Text(stringResource(Res.string.transfers_detail_general)) }
                    )
                    FilterChip(
                        selected = showProgress,
                        onClick = { showProgress = true },
                        label = { Text(stringResource(Res.string.transfers_detail_progress)) }
                    )
                }
                if (!showProgress) {
                    TransferDetailLine(
                        stringResource(Res.string.transfers_detail_type),
                        transferTypeLabel(transfer.type)
                    )
                    TransferDetailLine(
                        stringResource(Res.string.transfers_detail_status),
                        transferStateLabel(transfer, System.currentTimeMillis())
                    )
                    TransferDetailLine(
                        stringResource(Res.string.transfers_detail_size),
                        Formatters.bytes(transfer.sizeBytes)
                    )
                    TransferDetailLine(
                        stringResource(Res.string.transfers_detail_local_path),
                        transfer.localPath
                            ?: stringResource(Res.string.transfers_detail_local_path_none)
                    )
                    TransferDetailLine(
                        stringResource(Res.string.transfers_detail_added),
                        Formatters.dateTime(transfer.createdAt)
                    )
                    TransferDetailLine(
                        stringResource(Res.string.transfers_detail_priority),
                        transfer.priority.toString()
                    )
                } else {
                    TransferDetailLine(
                        stringResource(Res.string.transfers_detail_transferred),
                        "${Formatters.bytes(transfer.transferredBytes)} / " +
                                Formatters.bytes(transfer.sizeBytes)
                    )
                    TransferDetailLine(
                        stringResource(Res.string.transfers_detail_progress),
                        Formatters.percent(transfer.progress)
                    )
                    TransferDetailLine(
                        stringResource(Res.string.transfers_detail_speed),
                        if (transfer.speedBytesPerSecond > 0) {
                            Formatters.speed(transfer.speedBytesPerSecond)
                        } else {
                            stringResource(Res.string.transfers_detail_not_available)
                        }
                    )
                    TransferDetailLine(
                        stringResource(Res.string.transfers_detail_time_remaining),
                        transfer.etaSeconds?.let { Formatters.eta(it) }
                            ?: stringResource(Res.string.transfers_detail_not_available)
                    )
                    TransferDetailLine(
                        stringResource(Res.string.transfers_detail_stage),
                        transfer.stage?.let { stageLabel(it) } ?: "—"
                    )
                    transfer.errorMessage?.let {
                        TransferDetailLine(
                            stringResource(Res.string.transfers_detail_last_error),
                            it
                        )
                    }
                    transfer.completedAt?.let {
                        TransferDetailLine(
                            stringResource(Res.string.transfers_detail_completed),
                            Formatters.dateTime(it)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_close)) }
        }
    )
}

@Composable
private fun TransferDetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun LazyListScope.section(
    sectionKey: String,
    title: String,
    transfers: List<TransferTask>,
    total: Int,
    content: @Composable (TransferTask) -> Unit
) {
    if (transfers.isEmpty()) return
    item(key = "header-$sectionKey") {
        Text(
            text = "$title · $total",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier
                .padding(top = 8.dp, bottom = 2.dp)
                .semantics { heading() }
        )
    }
    items(transfers, key = { "$sectionKey-${it.id}" }) { transfer ->
        content(transfer)
    }
    val hidden = total - transfers.size
    if (hidden > 0) {
        item(key = "more-$sectionKey") {
            Text(
                text = pluralStringResource(Res.plurals.transfers_more_queued, hidden, hidden),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun failedSectionTitle(failed: List<TransferTask>): String {
    val uploads = failed.count {
        it.type == TransferType.UPLOAD || it.type == TransferType.BACKUP
    }
    return when {
        failed.isEmpty() -> stringResource(Res.string.transfers_failed)
        uploads == failed.size -> stringResource(Res.string.transfers_failed_uploads)
        uploads == 0 -> stringResource(Res.string.transfers_failed_downloads)
        else -> stringResource(Res.string.transfers_failed_transfers)
    }
}

private const val SPEED_STALE_AFTER_MS = 5_000L

@Composable
private fun stageLabel(stage: TransferStage): String = stringResource(
    when (stage) {
        TransferStage.PREPARING -> Res.string.transfer_stage_preparing
        TransferStage.CHECKING -> Res.string.transfer_stage_checking
        TransferStage.THUMBNAIL -> Res.string.transfer_stage_thumbnail
        TransferStage.WAITING_TELEGRAM -> Res.string.transfer_stage_waiting_telegram
        TransferStage.WAITING_DISK -> Res.string.transfer_stage_waiting_disk
        TransferStage.RETRYING -> Res.string.transfer_stage_retrying
        TransferStage.COMMITTING -> Res.string.transfer_stage_committing
        TransferStage.SEALING -> Res.string.transfer_stage_sealing
        TransferStage.JOINING -> Res.string.transfer_stage_joining
        TransferStage.VERIFYING -> Res.string.transfer_stage_verifying
    }
)

@Composable
private fun transferTypeLabel(type: TransferType): String = stringResource(
    when (type) {
        TransferType.UPLOAD -> Res.string.transfer_type_upload
        TransferType.DOWNLOAD -> Res.string.transfer_type_download
        TransferType.BACKUP -> Res.string.transfer_type_backup
        TransferType.RESTORE -> Res.string.transfer_type_restore
    }
)

@Composable
private fun transferStateLabel(transfer: TransferTask, speedClock: Long): String =
    stringResource(
        when {
            transfer.state == TransferState.QUEUED -> Res.string.transfers_state_queued
            transfer.state == TransferState.RUNNING &&
                    transfer.stage == TransferStage.RETRYING ->
                Res.string.transfer_stage_retrying
            transfer.state == TransferState.RUNNING &&
                    transfer.stage == TransferStage.PREPARING ->
                Res.string.transfer_stage_preparing
            transfer.state == TransferState.RUNNING &&
                    transfer.stage == TransferStage.CHECKING ->
                Res.string.transfer_stage_checking
            transfer.state == TransferState.RUNNING &&
                    transfer.stage == TransferStage.THUMBNAIL ->
                Res.string.transfer_stage_thumbnail
            transfer.state == TransferState.RUNNING &&
                    transfer.stage == TransferStage.WAITING_TELEGRAM ->
                Res.string.transfer_stage_waiting_telegram
            transfer.state == TransferState.RUNNING &&
                    transfer.stage == TransferStage.WAITING_DISK ->
                Res.string.transfer_stage_waiting_disk
            transfer.state == TransferState.RUNNING &&
                    transfer.stage == null &&
                    speedClock - transfer.updatedAt > SPEED_STALE_AFTER_MS ->
                Res.string.transfers_no_recent_progress
            transfer.state == TransferState.RUNNING -> Res.string.transfers_state_running
            transfer.state == TransferState.PAUSED -> Res.string.transfers_state_paused
            transfer.state == TransferState.FAILED -> Res.string.transfers_failed
            transfer.state == TransferState.COMPLETED -> Res.string.transfers_state_completed
            else -> Res.string.transfers_state_canceled
        }
    )

@Composable
private fun transferRate(transfer: TransferTask): String {
    val stage = transfer.stage
    if (stage != null) return stageLabel(stage)
    if (transfer.state != TransferState.RUNNING || transfer.speedBytesPerSecond <= 0) return ""
    // A stale speed next to "No recent progress" is a lie (honest progress).
    if (System.currentTimeMillis() - transfer.updatedAt > SPEED_STALE_AFTER_MS) return ""
    val speed = Formatters.speed(transfer.speedBytesPerSecond)
    val eta = transfer.etaSeconds?.let { Formatters.eta(it) } ?: return speed
    return "$speed · $eta"
}

@Composable
private fun TransferRow(
    transfer: TransferTask,
    speedClock: Long,
    primaryIcon: ImageVector? = null,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    onPriorityChange: ((Int) -> Unit)? = null,
    onMoveToTop: (() -> Unit)? = null,
    dragEnabled: Boolean = false,
    dragHandleModifier: Modifier = Modifier,
    queuePosition: Int? = null,
    onOpenInApp: (() -> Unit)? = null,
    onShowInFolder: (() -> Unit)? = null,
    onOpenWith: (() -> Unit)? = null,
    onOpenDefault: (() -> Unit)? = null,
    selected: Boolean = false,
    onSelect: ((Boolean) -> Unit)? = null,
    onDetails: (() -> Unit)? = null,
    actionsFocusable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val actions = Modifier.focusProperties { canFocus = actionsFocusable }
    var showRowMenu by remember { mutableStateOf(false) }
    val hasRowMenu = onPriorityChange != null || onMoveToTop != null ||
        onOpenInApp != null || onShowInFolder != null || onOpenWith != null ||
        onOpenDefault != null || onDetails != null
    Card(
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .then(
                if (hasRowMenu) {
                    Modifier.onDesktopContextClick { showRowMenu = true }
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {}
            .clip(MaterialTheme.shapes.large)
            .indication(interactionSource, ripple())
            .then(
                if (onPrimary != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onPrimary
                    )
                } else {
                    Modifier.focusable(interactionSource = interactionSource)
                }
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onSelect != null) {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = onSelect,
                        modifier = actions
                    )
                }
                if (dragEnabled) {
                    Box(
                        modifier = dragHandleModifier.size(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.DragHandle,
                            contentDescription = stringResource(Res.string.transfers_drag_reorder),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                TransferThumbnail(transfer = transfer)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transfer.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val queuePositionText = queuePosition?.let {
                        stringResource(Res.string.transfers_queue_position, it)
                    }
                    val transferredText = if (transfer.state == TransferState.RUNNING ||
                        transfer.state == TransferState.PAUSED ||
                        transfer.state == TransferState.QUEUED
                    ) {
                        stringResource(
                            Res.string.transfers_transferred_of,
                            Formatters.bytes(transfer.transferredBytes),
                            Formatters.bytes(transfer.sizeBytes)
                        )
                    } else {
                        null
                    }
                    Text(
                        text = buildString {
                            append(transferTypeLabel(transfer.type))
                            append(" · ")
                            append(Formatters.bytes(transfer.sizeBytes))
                            append(" · ")
                            append(transferStateLabel(transfer, speedClock))
                            queuePositionText?.let {
                                append(" · ")
                                append(it)
                            }
                            transferredText?.let {
                                append(" · ")
                                append(it)
                            }
                            transfer.errorMessage?.let {
                                append(" · ")
                                append(it)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (transfer.state == TransferState.FAILED) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (primaryIcon != null && onPrimary != null) {
                    TooltipIconButton(
                        tooltip = primaryLabel.orEmpty(),
                        onClick = onPrimary,
                        modifier = actions
                    ) {
                        Icon(primaryIcon, contentDescription = primaryLabel)
                    }
                }
                if (onCancel != null) {
                    val cancelLabel = if (transfer.state.isTerminal) {
                        stringResource(Res.string.common_dismiss)
                    } else {
                        stringResource(Res.string.common_cancel)
                    }
                    TooltipIconButton(
                        tooltip = cancelLabel,
                        onClick = onCancel,
                        modifier = actions
                    ) {
                        Icon(Icons.Filled.Cancel, contentDescription = cancelLabel)
                    }
                }
                if (hasRowMenu) {
                    Box {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.transfers_actions),
                            onClick = { showRowMenu = true },
                            modifier = actions
                        ) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = stringResource(Res.string.transfers_actions)
                            )
                        }
                        DropdownMenu(
                            expanded = showRowMenu,
                            onDismissRequest = { showRowMenu = false }
                        ) {
                            onOpenInApp?.let { open ->
                                DropdownMenuItem(
                                    text = {
                                        Text(stringResource(Res.string.transfers_open_in_app))
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.OpenInNew, contentDescription = null)
                                    },
                                    onClick = {
                                        showRowMenu = false
                                        open()
                                    }
                                )
                            }
                            onShowInFolder?.let { reveal ->
                                DropdownMenuItem(
                                    text = {
                                        Text(stringResource(Res.string.transfers_show_in_folder))
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.FolderOpen, contentDescription = null)
                                    },
                                    onClick = {
                                        showRowMenu = false
                                        reveal()
                                    }
                                )
                            }
                            onOpenWith?.let { openWith ->
                                DropdownMenuItem(
                                    text = {
                                        Text(stringResource(Res.string.transfers_open_with))
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.OpenInNew, contentDescription = null)
                                    },
                                    onClick = {
                                        showRowMenu = false
                                        openWith()
                                    }
                                )
                            }
                            onOpenDefault?.let { openDefault ->
                                DropdownMenuItem(
                                    text = {
                                        Text(stringResource(Res.string.transfers_open_default))
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.OpenInNew, contentDescription = null)
                                    },
                                    onClick = {
                                        showRowMenu = false
                                        openDefault()
                                    }
                                )
                            }
                            onDetails?.let { details ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.transfers_details)) },
                                    onClick = {
                                        showRowMenu = false
                                        details()
                                    }
                                )
                            }
                            onMoveToTop?.let { move ->
                                DropdownMenuItem(
                                    text = {
                                        Text(stringResource(Res.string.transfers_move_to_top))
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.ArrowUpward, contentDescription = null)
                                    },
                                    onClick = {
                                        showRowMenu = false
                                        move()
                                    }
                                )
                            }
                            if (onPriorityChange != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                Res.string.transfers_increase_priority
                                            )
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.ArrowUpward, contentDescription = null)
                                    },
                                    enabled = transfer.priority < Int.MAX_VALUE,
                                    onClick = {
                                        showRowMenu = false
                                        onPriorityChange(transfer.priority + 1)
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(Res.string.transfers_lower_priority)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.ArrowDownward,
                                            contentDescription = null
                                        )
                                    },
                                    enabled = transfer.priority > Int.MIN_VALUE,
                                    onClick = {
                                        showRowMenu = false
                                        onPriorityChange(transfer.priority - 1)
                                    }
                                )
                            }
                        }
                    }
                }
            }
            if (transfer.state == TransferState.RUNNING ||
                transfer.state == TransferState.PAUSED
            ) {
                Spacer(Modifier.height(10.dp))
                // One progress language everywhere: the straight
                // bar the widget and the rest of the app use, no
                // wavy variant here, and no stop dot sitting at
                // the track end while progress is 0%.
                LinearProgressIndicator(
                    progress = { transfer.progress },
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = (if (transfer.state == TransferState.RUNNING &&
                            transfer.sizeBytes > 0 &&
                            transfer.transferredBytes >= transfer.sizeBytes
                        ) {
                            // Bytes are in but the transfer is not done:
                            // say so instead of pinning at 100%.
                            stringResource(Res.string.transfers_finishing)
                        } else {
                            Formatters.percent(transfer.progress)
                        }) + " · " +
                            stringResource(
                                Res.string.transfers_transferred_of,
                                Formatters.bytes(transfer.transferredBytes),
                                Formatters.bytes(transfer.sizeBytes)
                            ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = transferRate(transfer),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
