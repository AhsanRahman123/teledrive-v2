package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.onDesktopContextClickAt
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.bubble_active_count
import com.drdisagree.teledrive.resources.bubble_cancel_all
import com.drdisagree.teledrive.resources.bubble_hide
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import com.drdisagree.teledrive.resources.bubble_stalled
import com.drdisagree.teledrive.resources.bubble_retrying
import com.drdisagree.teledrive.resources.bubble_idle
import com.drdisagree.teledrive.resources.bubble_pause_all
import com.drdisagree.teledrive.resources.bubble_queue_waiting
import com.drdisagree.teledrive.resources.bubble_resume_all
import com.drdisagree.teledrive.resources.bubble_show
import com.drdisagree.teledrive.resources.bubble_show_transfers
import com.drdisagree.teledrive.resources.bubble_transferred_of
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** What the strip renders, derived purely so it can be pinned by tests. */
data class TransferStripSummary(
    val activeCount: Int,
    val pausedCount: Int,
    val runningCount: Int,
    val uploadingCount: Int,
    val downloadingCount: Int,
    val transferredBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSecond: Long = 0,
    val retryingCount: Int = 0,
    val stalledCount: Int = 0
) {
    val visible: Boolean get() = activeCount > 0 || pausedCount > 0
    val queuedCount: Int get() = (activeCount - runningCount).coerceAtLeast(0)
    val progress: Float
        get() = if (totalBytes > 0) {
            (transferredBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
        } else {
            0f
        }
    val percent: Int get() = (progress * 100).toInt()
}

/**
 * Counts come from the repository's true section counts; byte totals
 * cover the running tasks only (concurrency keeps those few, and a
 * backup queue of thousands must not be summed from a sampled list
 * and presented as the whole).
 */
fun transferStripSummary(
    activeTasks: List<TransferTask>,
    activeCount: Int,
    pausedCount: Int,
    nowMs: Long = System.currentTimeMillis()
): TransferStripSummary {
    val running = activeTasks.filter { it.state == TransferState.RUNNING }
    val fresh = running.filter { nowMs - it.updatedAt <= STRIP_STALE_MS }
    return TransferStripSummary(
        activeCount = activeCount,
        pausedCount = pausedCount,
        runningCount = running.size,
        uploadingCount = running.count { !it.type.isIncoming },
        downloadingCount = running.count { it.type.isIncoming },
        transferredBytes = running.sumOf { it.transferredBytes },
        totalBytes = running.sumOf { it.sizeBytes },
        // Only fresh speeds count; a stalled task's last speed is
        // not live information.
        speedBytesPerSecond = fresh.sumOf { it.speedBytesPerSecond },
        retryingCount = running.count {
            it.stage == com.drdisagree.teledrive.domain.model.TransferStage.RETRYING
        },
        stalledCount = running.count {
            it.stage == null && nowMs - it.updatedAt > STRIP_STALE_MS
        }
    )
}

private const val STRIP_STALE_MS = 15_000L

@Composable
private fun rememberTransferSummary(
    transferRepository: TransferRepository
): TransferStripSummary {
    val summaryFlow: Flow<TransferStripSummary> = remember(transferRepository) {
        combine(
            transferRepository.observeSection(TransferSection.ACTIVE, STRIP_TASK_LIMIT),
            transferRepository.observeSectionCount(TransferSection.ACTIVE),
            transferRepository.observeSectionCount(TransferSection.PAUSED)
        ) { tasks, active, paused -> transferStripSummary(tasks, active, paused) }
    }
    val summary by summaryFlow.collectAsStateWithLifecycle(
        initialValue = TransferStripSummary(0, 0, 0, 0, 0, 0, 0)
    )
    return summary
}

/**
 * Widget colour presets (old-app carry-over): index 0 follows the
 * app theme, the rest are fixed colours the user picks in Settings.
 */
@Composable
fun transferWidgetColor(colorIndex: Int): androidx.compose.ui.graphics.Color =
    when (colorIndex) {
        1 -> androidx.compose.ui.graphics.Color(0xFF2F6FDE)
        2 -> androidx.compose.ui.graphics.Color(0xFF1E7A46)
        3 -> androidx.compose.ui.graphics.Color(0xFFD97706)
        4 -> androidx.compose.ui.graphics.Color(0xFF7C3AED)
        5 -> androidx.compose.ui.graphics.Color(0xFFC62828)
        6 -> androidx.compose.ui.graphics.Color(0xFF00838F)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

const val TRANSFER_WIDGET_COLOR_COUNT = 7

/**
 * Readable content on the widget: white on the fixed colour
 * presets, theme content on the theme-following preset. Without
 * this the count/icon stayed dark-on-blue when a colour was picked.
 */
@Composable
fun transferWidgetContentColor(colorIndex: Int): androidx.compose.ui.graphics.Color =
    if (colorIndex == 0) {
        MaterialTheme.colorScheme.onSurface
    } else {
        androidx.compose.ui.graphics.Color.White
    }

/**
 * The floating transfer strip over the desktop shell: live count
 * and running progress, queue waiting, pause/resume/cancel-all,
 * hide for the session, click through to Transfers.
 */
@Composable
fun TransferStrip(
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier,
    colorIndex: Int = 0,
    transferRepository: TransferRepository = koinInject()
) {
    val summary = rememberTransferSummary(transferRepository)
    var hiddenForSession by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // New work un-hides the strip: hiding it for one download must
    // not swallow the next queued download into a toast only
    // (field test B10). The show-back tab below covers the rest.
    var lastActiveTotal by remember { mutableStateOf(0) }
    LaunchedEffect(summary.activeCount, summary.pausedCount) {
        val total = summary.activeCount + summary.pausedCount
        if (total > lastActiveTotal) hiddenForSession = false
        lastActiveTotal = total
    }

    Box(modifier = modifier) {
    if (summary.visible && hiddenForSession) {
        // Two-way door: hide leaves a show-back tab in place,
        // not a trip to Settings (field test A20).
        Surface(
            shape = MaterialTheme.shapes.large,
            color = transferWidgetColor(colorIndex),
            contentColor = transferWidgetContentColor(colorIndex),
            shadowElevation = 6.dp,
            modifier = Modifier.clickable(role = Role.Button) {
                hiddenForSession = false
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.SwapVert,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.bubble_show),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
    AnimatedVisibility(
        visible = summary.visible && !hiddenForSession,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut()
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = transferWidgetColor(colorIndex),
            contentColor = transferWidgetContentColor(colorIndex),
            shadowElevation = 6.dp,
            modifier = Modifier.widthIn(min = 280.dp, max = 420.dp)
        ) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(role = Role.Button, onClick = onOpenTransfers)
                            .padding(vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (summary.downloadingCount > 0) {
                                Icon(
                                    Icons.Filled.ArrowDownward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = transferWidgetContentColor(colorIndex)
                                )
                                Text(
                                    text = summary.downloadingCount.toString(),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            if (summary.uploadingCount > 0) {
                                Icon(
                                    Icons.Filled.ArrowUpward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = transferWidgetContentColor(colorIndex)
                                )
                                Text(
                                    text = summary.uploadingCount.toString(),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = stringResource(
                                    Res.string.bubble_active_count,
                                    summary.activeCount + summary.pausedCount
                                ),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Text(
                            text = when {
                                summary.runningCount > 0 && summary.totalBytes > 0 ->
                                    stringResource(
                                        Res.string.bubble_transferred_of,
                                        Formatters.bytes(summary.transferredBytes),
                                        Formatters.bytes(summary.totalBytes),
                                        summary.percent
                                    )

                                summary.queuedCount > 0 -> stringResource(
                                    Res.string.bubble_queue_waiting,
                                    summary.queuedCount
                                )

                                else -> stringResource(Res.string.bubble_show_transfers)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = transferWidgetContentColor(colorIndex).copy(alpha = 0.8f)
                        )
                        if (summary.speedBytesPerSecond > 0) {
                            Text(
                                text = Formatters.speed(summary.speedBytesPerSecond),
                                style = MaterialTheme.typography.bodySmall,
                                color = transferWidgetContentColor(colorIndex)
                                    .copy(alpha = 0.8f)
                            )
                        }
                        if (summary.retryingCount > 0) {
                            Text(
                                text = stringResource(
                                    Res.string.bubble_retrying, summary.retryingCount
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = transferWidgetContentColor(colorIndex)
                                    .copy(alpha = 0.8f)
                            )
                        } else if (summary.stalledCount > 0) {
                            Text(
                                text = stringResource(Res.string.bubble_stalled),
                                style = MaterialTheme.typography.bodySmall,
                                color = transferWidgetContentColor(colorIndex)
                                    .copy(alpha = 0.8f)
                            )
                        }
                        if (summary.queuedCount > 0 && summary.runningCount > 0) {
                            Text(
                                text = stringResource(
                                    Res.string.bubble_queue_waiting,
                                    summary.queuedCount
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = transferWidgetContentColor(colorIndex)
                                    .copy(alpha = 0.8f)
                            )
                        }
                    }
                    if (summary.activeCount > 0) {
                        TooltipIconButton(
                            onClick = { scope.launch { transferRepository.pauseAll() } },
                            tooltip = stringResource(Res.string.bubble_pause_all)
                        ) {
                            Icon(
                                Icons.Filled.Pause,
                                contentDescription = stringResource(Res.string.bubble_pause_all)
                            )
                        }
                    }
                    if (summary.pausedCount > 0) {
                        TooltipIconButton(
                            onClick = { scope.launch { transferRepository.resumeAll() } },
                            tooltip = stringResource(Res.string.bubble_resume_all)
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = stringResource(Res.string.bubble_resume_all)
                            )
                        }
                    }
                    TooltipIconButton(
                        onClick = { scope.launch { transferRepository.cancelAll() } },
                        tooltip = stringResource(Res.string.bubble_cancel_all)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(Res.string.bubble_cancel_all)
                        )
                    }
                    TooltipIconButton(
                        onClick = { hiddenForSession = true },
                        tooltip = stringResource(Res.string.bubble_hide)
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(Res.string.bubble_hide)
                        )
                    }
                }
                if (summary.runningCount > 0) {
                    LinearProgressIndicator(
                        progress = { summary.progress },
                        modifier = Modifier.padding(end = 12.dp, top = 4.dp)
                    )
                }
            }
        }
    }
    }
}

private const val STRIP_TASK_LIMIT = 200

/**
 * The floating transfer widget in the user's chosen shape: bottom
 * strip, or the old app's draggable bubble (restored — it was
 * skipped by a code comment, not by Pranto). The bubble remembers
 * where it was dragged, as fractions of the window so it survives
 * resizes; click opens Transfers, right-click offers
 * pause/resume/cancel/hide.
 */
@Composable
fun TransferWidget(
    style: com.drdisagree.teledrive.domain.model.TransferWidgetStyle,
    colorIndex: Int,
    position: String,
    onPositionChange: (String) -> Unit,
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier,
    transferRepository: TransferRepository = koinInject()
) {
    when (style) {
        com.drdisagree.teledrive.domain.model.TransferWidgetStyle.STRIP -> {
            androidx.compose.foundation.layout.Box(modifier = modifier) {
                TransferStrip(
                    onOpenTransfers = onOpenTransfers,
                    colorIndex = colorIndex,
                    transferRepository = transferRepository,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 16.dp)
                )
            }
        }

        com.drdisagree.teledrive.domain.model.TransferWidgetStyle.BUBBLE -> {
            TransferBubble(
                colorIndex = colorIndex,
                position = position,
                onPositionChange = onPositionChange,
                onOpenTransfers = onOpenTransfers,
                modifier = modifier,
                transferRepository = transferRepository
            )
        }
    }
}

@Composable
private fun TransferBubble(
    colorIndex: Int,
    position: String,
    onPositionChange: (String) -> Unit,
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier,
    transferRepository: TransferRepository = koinInject()
) {
    val summary = rememberTransferSummary(transferRepository)
    var hiddenForSession by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val anchor = com.drdisagree.teledrive.presentation.components.rememberContextMenuAnchor()

    androidx.compose.foundation.layout.BoxWithConstraints(modifier = modifier) {
        // Visible whenever the bubble style is selected, idle
        // included: it used to render only while a transfer was
        // active, so selecting it in Settings showed nothing and
        // looked broken (field test problem 9). Hide-for-session
        // from its own menu still hides it.
        // Hide leaves a show-back tab (two-way), and new work
        // un-hides on its own.
        var lastActiveTotal by remember { mutableStateOf(0) }
        LaunchedEffect(summary.activeCount, summary.pausedCount) {
            val total = summary.activeCount + summary.pausedCount
            if (total > lastActiveTotal) hiddenForSession = false
            lastActiveTotal = total
        }
        if (hiddenForSession) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = transferWidgetColor(colorIndex),
                contentColor = transferWidgetContentColor(colorIndex),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .clickable(role = Role.Button) { hiddenForSession = false }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.SwapVert,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(Res.string.bubble_show),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
            return@BoxWithConstraints
        }
        val idle = !summary.visible
        val density = androidx.compose.ui.platform.LocalDensity.current
        val bubbleSize = 72.dp
        // Always fully on-screen with a margin (field test B9: it
        // parked half-clipped in the corner). Saved fractions map
        // onto the margined range, never the raw window edge.
        val margin = 12.dp
        val maxX = (maxWidth - bubbleSize - margin).coerceAtLeast(margin)
        val maxY = (maxHeight - bubbleSize - margin).coerceAtLeast(margin)
        val saved = position.split(',').mapNotNull { it.toFloatOrNull() }
        var offsetX by remember(position, maxWidth) {
            mutableStateOf(
                if (saved.size == 2) {
                    margin + (maxX - margin) * saved[0].coerceIn(0f, 1f)
                } else {
                    maxX
                }
            )
        }
        var offsetY by remember(position, maxHeight) {
            mutableStateOf(
                if (saved.size == 2) {
                    margin + (maxY - margin) * saved[1].coerceIn(0f, 1f)
                } else {
                    maxY
                }
            )
        }
        var dragged by remember { mutableStateOf(false) }

        Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = transferWidgetColor(colorIndex),
            contentColor = transferWidgetContentColor(colorIndex),
            shadowElevation = 8.dp,
            modifier = Modifier
                .offset(x = offsetX, y = offsetY)
                .graphicsLayer {
                    alpha = if (idle) 0.82f else 1f
                }
                .size(bubbleSize)
                .onDesktopContextClickAt { anchor.openAt(it) }
                .pointerInput(Unit) {
                    detectDragGestures(
                    onDragStart = { dragged = false },
                    onDragEnd = {
                        if (!dragged) {
                            // A tap, handled here so the drag
                            // detector and a clickable never fight.
                            onOpenTransfers()
                        } else if (maxX > margin && maxY > margin) {
                            onPositionChange(
                                "${((offsetX - margin) / (maxX - margin))
                                    .coerceIn(0f, 1f)}," +
                                    "${((offsetY - margin) / (maxY - margin))
                                        .coerceIn(0f, 1f)}"
                            )
                        }
                        dragged = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (kotlin.math.abs(dragAmount.x) + kotlin.math.abs(dragAmount.y) > 2f) {
                            dragged = true
                        }
                        offsetX = (offsetX + with(density) { dragAmount.x.toDp() })
                            .coerceIn(margin, maxX)
                        offsetY = (offsetY + with(density) { dragAmount.y.toDp() })
                            .coerceIn(margin, maxY)
                    }
                    )
                }
        ) {
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                if (summary.runningCount > 0 && summary.totalBytes > 0) {
                    androidx.compose.material3.CircularProgressIndicator(
                        progress = { summary.progress },
                        modifier = Modifier.size(56.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        when {
                            idle -> Icons.Filled.SwapVert
                            summary.downloadingCount > 0 -> Icons.Filled.ArrowDownward
                            else -> Icons.Filled.ArrowUpward
                        },
                        contentDescription = stringResource(Res.string.bubble_show_transfers),
                        modifier = Modifier.size(20.dp)
                    )
                    if (idle) {
                        Text(
                            text = stringResource(Res.string.bubble_idle),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    } else {
                        Text(
                            text = if (summary.runningCount > 0 &&
                                summary.totalBytes > 0
                            ) {
                                "${summary.percent}%"
                            } else {
                                (summary.activeCount + summary.pausedCount).toString()
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
        com.drdisagree.teledrive.presentation.components.CursorAnchoredActionMenu(
            anchor = anchor,
            actions = buildList {
                if (summary.activeCount > 0) {
                    add(
                        com.drdisagree.teledrive.presentation.components.MenuAction(
                            label = stringResource(Res.string.bubble_pause_all),
                            icon = Icons.Filled.Pause
                        ) { scope.launch { transferRepository.pauseAll() } }
                    )
                }
                if (summary.pausedCount > 0) {
                    add(
                        com.drdisagree.teledrive.presentation.components.MenuAction(
                            label = stringResource(Res.string.bubble_resume_all),
                            icon = Icons.Filled.PlayArrow
                        ) { scope.launch { transferRepository.resumeAll() } }
                    )
                }
                add(
                    com.drdisagree.teledrive.presentation.components.MenuAction(
                        label = stringResource(Res.string.bubble_cancel_all),
                        icon = Icons.Filled.Close
                    ) { scope.launch { transferRepository.cancelAll() } }
                )
                add(
                    com.drdisagree.teledrive.presentation.components.MenuAction(
                        label = stringResource(Res.string.bubble_hide),
                        icon = Icons.Filled.KeyboardArrowDown
                    ) { hiddenForSession = true }
                )
            }
        )
    }
}
