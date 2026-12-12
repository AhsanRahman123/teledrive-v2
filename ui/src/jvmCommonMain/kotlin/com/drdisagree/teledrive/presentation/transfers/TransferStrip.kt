package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.clickable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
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
    val stalledCount: Int = 0,
    val completedCount: Int = 0,
    val failedCount: Int = 0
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
    nowMs: Long = System.currentTimeMillis(),
    completedCount: Int = 0,
    failedCount: Int = 0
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
        },
        completedCount = completedCount,
        failedCount = failedCount
    )
}

// A speed older than this is not live information. 15 s let a
// frozen upload keep showing its last burst speed (2.1.2).
private const val STRIP_STALE_MS = 3_000L

@Composable
private fun rememberTransferSummary(
    transferRepository: TransferRepository
): TransferStripSummary {
    val summaryFlow: Flow<TransferStripSummary> = remember(transferRepository) {
        // The clock tick matters: without it the summary only
        // recomputes when the database changes, so a stalled
        // transfer kept its last speed on screen forever.
        val clock = kotlinx.coroutines.flow.flow {
            while (true) {
                emit(System.currentTimeMillis())
                kotlinx.coroutines.delay(1_000)
            }
        }
        combine(
            transferRepository.observeSection(TransferSection.ACTIVE, STRIP_TASK_LIMIT),
            transferRepository.observeSectionCount(TransferSection.ACTIVE),
            transferRepository.observeSectionCount(TransferSection.PAUSED),
            transferRepository.observeSectionCount(TransferSection.COMPLETED),
            transferRepository.observeSectionCount(TransferSection.FAILED),
            clock
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            transferStripSummary(
                activeTasks = values[0] as List<TransferTask>,
                activeCount = values[1] as Int,
                pausedCount = values[2] as Int,
                nowMs = values[5] as Long,
                completedCount = values[3] as Int,
                failedCount = values[4] as Int
            )
        }
    }
    val summary by summaryFlow.collectAsStateWithLifecycle(
        initialValue = TransferStripSummary(0, 0, 0, 0, 0, 0, 0)
    )
    return summary
}

/**
 * Widget colours: index 0 follows the appearance accent the user
 * set (2.1.2: "these widget colors should also be like the actual
 * appearance colors that I have set"), -1 is their custom colour,
 * the rest are fixed presets.
 */
@Composable
fun transferWidgetColor(
    colorIndex: Int,
    customColorArgb: Int = 0
): androidx.compose.ui.graphics.Color =
    when (colorIndex) {
        -1 -> if (customColorArgb != 0) {
            androidx.compose.ui.graphics.Color(customColorArgb)
        } else {
            MaterialTheme.colorScheme.primary
        }
        1 -> androidx.compose.ui.graphics.Color(0xFF2F6FDE)
        2 -> androidx.compose.ui.graphics.Color(0xFF1E7A46)
        3 -> androidx.compose.ui.graphics.Color(0xFFD97706)
        4 -> androidx.compose.ui.graphics.Color(0xFF7C3AED)
        5 -> androidx.compose.ui.graphics.Color(0xFFC62828)
        6 -> androidx.compose.ui.graphics.Color(0xFF00838F)
        else -> MaterialTheme.colorScheme.primary
    }

/** Pure colour choice, pinned by tests (accent / custom / preset). */
fun transferWidgetColorArgb(
    colorIndex: Int,
    customColorArgb: Int,
    accentArgb: Int
): Int = when (colorIndex) {
    -1 -> if (customColorArgb != 0) customColorArgb else accentArgb
    1 -> 0xFF2F6FDE.toInt()
    2 -> 0xFF1E7A46.toInt()
    3 -> 0xFFD97706.toInt()
    4 -> 0xFF7C3AED.toInt()
    5 -> 0xFFC62828.toInt()
    6 -> 0xFF00838F.toInt()
    else -> accentArgb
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
        MaterialTheme.colorScheme.onPrimary
    } else {
        androidx.compose.ui.graphics.Color.White
    }

/**
 * The floating transfer strip over the desktop shell: live count
 * and running progress, queue waiting, pause/resume/cancel-all,
 * hide for the session, click through to Transfers. It is visible
 * while idle too (2.1.2: choosing Bottom strip showed nothing
 * until an upload started, so it looked broken) — a slim idle
 * strip with the same counts the bubble shows.
 */
@Composable
fun TransferStrip(
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier,
    colorIndex: Int = 0,
    customColorArgb: Int = 0,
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
    val content = transferWidgetContentColor(colorIndex)
    val muted = content.copy(alpha = 0.82f)

    Box(modifier = modifier) {
    if (hiddenForSession) {
        // Two-way door: hide leaves a show-back tab in place,
        // not a trip to Settings (field test A20).
        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
            color = transferWidgetColor(colorIndex, customColorArgb),
            contentColor = content,
            shadowElevation = 6.dp,
            modifier = Modifier.clickable(role = Role.Button) {
                hiddenForSession = false
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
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
    } else {
        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
            color = transferWidgetColor(colorIndex, customColorArgb),
            contentColor = content,
            shadowElevation = 8.dp,
            modifier = Modifier.widthIn(min = 300.dp, max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp
                )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(role = Role.Button, onClick = onOpenTransfers)
                            .padding(vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                when {
                                    summary.downloadingCount > 0 &&
                                        summary.uploadingCount == 0 ->
                                        Icons.Filled.ArrowDownward
                                    summary.uploadingCount > 0 &&
                                        summary.downloadingCount == 0 ->
                                        Icons.Filled.ArrowUpward
                                    else -> Icons.Filled.SwapVert
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = content
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (summary.visible) {
                                    stringResource(
                                        Res.string.bubble_active_count,
                                        summary.activeCount + summary.pausedCount
                                    )
                                } else {
                                    stringResource(Res.string.bubble_idle)
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (summary.runningCount > 0 &&
                                summary.totalBytes > 0
                            ) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    // The percent, once (2.1.2 showed
                                    // it twice: "27%·%").
                                    text = "${summary.percent}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = muted
                                )
                            }
                        }
                        Text(
                            text = when {
                                summary.runningCount > 0 &&
                                    summary.totalBytes > 0 ->
                                    Formatters.bytes(summary.transferredBytes) +
                                        " of " +
                                        Formatters.bytes(summary.totalBytes) +
                                        if (summary.speedBytesPerSecond > 0) {
                                            " · " + Formatters.speed(
                                                summary.speedBytesPerSecond
                                            )
                                        } else {
                                            ""
                                        }

                                summary.queuedCount > 0 -> stringResource(
                                    Res.string.bubble_queue_waiting,
                                    summary.queuedCount
                                )

                                summary.pausedCount > 0 ->
                                    "${summary.pausedCount} paused"

                                else -> idleSummaryLine(summary)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = muted,
                            maxLines = 1
                        )
                        if (summary.retryingCount > 0) {
                            Text(
                                text = stringResource(
                                    Res.string.bubble_retrying,
                                    summary.retryingCount
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = muted
                            )
                        } else if (summary.stalledCount > 0) {
                            Text(
                                text = stringResource(Res.string.bubble_stalled),
                                style = MaterialTheme.typography.bodySmall,
                                color = muted
                            )
                        }
                        if (summary.queuedCount > 0 &&
                            summary.runningCount > 0
                        ) {
                            Text(
                                text = stringResource(
                                    Res.string.bubble_queue_waiting,
                                    summary.queuedCount
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = muted
                            )
                        }
                    }
                    if (summary.activeCount > 0) {
                        TooltipIconButton(
                            onClick = {
                                scope.launch { transferRepository.pauseAll() }
                            },
                            tooltip = stringResource(Res.string.bubble_pause_all)
                        ) {
                            Icon(
                                Icons.Filled.Pause,
                                contentDescription =
                                    stringResource(Res.string.bubble_pause_all)
                            )
                        }
                    }
                    if (summary.pausedCount > 0) {
                        TooltipIconButton(
                            onClick = {
                                scope.launch { transferRepository.resumeAll() }
                            },
                            tooltip = stringResource(Res.string.bubble_resume_all)
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription =
                                    stringResource(Res.string.bubble_resume_all)
                            )
                        }
                    }
                    if (summary.visible) {
                        TooltipIconButton(
                            onClick = {
                                scope.launch { transferRepository.cancelAll() }
                            },
                            tooltip = stringResource(Res.string.bubble_cancel_all)
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription =
                                    stringResource(Res.string.bubble_cancel_all)
                            )
                        }
                    }
                    TooltipIconButton(
                        onClick = { hiddenForSession = true },
                        tooltip = stringResource(Res.string.bubble_hide)
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription =
                                stringResource(Res.string.bubble_hide)
                        )
                    }
                }
                if (summary.runningCount > 0) {
                    LinearProgressIndicator(
                        progress = { summary.progress },
                        color = content,
                        trackColor = content.copy(alpha = 0.28f),
                        modifier = Modifier
                            .padding(end = 10.dp, top = 8.dp)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
    }
}

/** Idle strip/bubble second line: the same counts mobile shows. */
fun idleSummaryLine(summary: TransferStripSummary): String {
    val parts = mutableListOf<String>()
    if (summary.completedCount > 0) {
        parts += "${summary.completedCount} completed"
    }
    if (summary.failedCount > 0) parts += "${summary.failedCount} failed"
    if (summary.pausedCount > 0) parts += "${summary.pausedCount} paused"
    return if (parts.isEmpty()) {
        "No active transfers"
    } else {
        parts.joinToString(" · ")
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
    customColorArgb: Int = 0,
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
                    customColorArgb = customColorArgb,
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
                customColorArgb = customColorArgb,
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
    customColorArgb: Int = 0,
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
                color = transferWidgetColor(colorIndex, customColorArgb),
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
        // 88dp: "Transfers idle" was clipped inside the old 72dp
        // circle (2.1.2). The text below is short lines that fit.
        val bubbleSize = 88.dp
        // Always fully on-screen with a margin (field test B9: it
        // parked half-clipped in the corner). Saved fractions map
        // onto the margined range, never the raw window edge.
        val margin = 12.dp
        val maxX = (maxWidth - bubbleSize - margin).coerceAtLeast(margin)
        val maxY = (maxHeight - bubbleSize - margin).coerceAtLeast(margin)
        val saved = position.split(',').mapNotNull { it.toFloatOrNull() }
        var offsetX by remember(position) {
            mutableStateOf(
                if (saved.size == 2) {
                    margin + (maxX - margin) * saved[0].coerceIn(0f, 1f)
                } else {
                    maxX
                }
            )
        }
        var offsetY by remember(position) {
            mutableStateOf(
                if (saved.size == 2) {
                    margin + (maxY - margin) * saved[1].coerceIn(0f, 1f)
                } else {
                    maxY
                }
            )
        }
        // A window resize must never leave the bubble half off the
        // edge: clamp the live offset into the new bounds.
        LaunchedEffect(maxX, maxY) {
            offsetX = clampBubbleOffset(offsetX, margin, maxX)
            offsetY = clampBubbleOffset(offsetY, margin, maxY)
        }
        val currentMaxX by androidx.compose.runtime.rememberUpdatedState(maxX)
        val currentMaxY by androidx.compose.runtime.rememberUpdatedState(maxY)
        val currentOnOpen by
            androidx.compose.runtime.rememberUpdatedState(onOpenTransfers)
        val currentOnPosition by
            androidx.compose.runtime.rememberUpdatedState(onPositionChange)

        Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = transferWidgetColor(colorIndex, customColorArgb),
            contentColor = transferWidgetContentColor(colorIndex),
            shadowElevation = 8.dp,
            modifier = Modifier
                .offset(x = offsetX, y = offsetY)
                .graphicsLayer {
                    alpha = if (idle) 0.92f else 1f
                }
                .size(bubbleSize)
                .onDesktopContextClickAt { anchor.openAt(it) }
                .pointerInput(density) {
                    // Live-follow drag (2.1.2: "not following my
                    // mouse at all… it should work live"). The old
                    // detectDragGestures waited out the touch slop
                    // and then applied incremental amounts, so fast
                    // moves lagged and jumped. This tracks the
                    // pointer's absolute position minus the grab
                    // point from the first move event, no slop.
                    awaitPointerEventScope {
                        while (true) {
                            val downEvent = awaitPointerEvent(
                                androidx.compose.ui.input.pointer
                                    .PointerEventPass.Initial
                            )
                            if (downEvent.type !=
                                androidx.compose.ui.input.pointer
                                    .PointerEventType.Press ||
                                !downEvent.buttons.isPrimaryPressed
                            ) {
                                continue
                            }
                            val down = downEvent.changes.firstOrNull()
                                ?: continue
                            val grabX = down.position.x
                            val grabY = down.position.y
                            val startX = offsetX
                            val startY = offsetY
                            var moved = false
                            var released = false
                            while (!released) {
                                val event = awaitPointerEvent(
                                    androidx.compose.ui.input.pointer
                                        .PointerEventPass.Initial
                                )
                                val change = event.changes
                                    .firstOrNull { it.id == down.id }
                                    ?: break
                                if (!change.pressed) {
                                    released = true
                                    break
                                }
                                val dxPx = change.position.x - grabX
                                val dyPx = change.position.y - grabY
                                if (!moved &&
                                    kotlin.math.abs(dxPx) +
                                    kotlin.math.abs(dyPx) > 4f
                                ) {
                                    moved = true
                                }
                                if (moved) {
                                    change.consume()
                                    offsetX = clampBubbleOffset(
                                        startX + with(density) { dxPx.toDp() },
                                        margin,
                                        currentMaxX
                                    )
                                    offsetY = clampBubbleOffset(
                                        startY + with(density) { dyPx.toDp() },
                                        margin,
                                        currentMaxY
                                    )
                                }
                            }
                            if (!moved) {
                                currentOnOpen()
                            } else if (currentMaxX > margin &&
                                currentMaxY > margin
                            ) {
                                currentOnPosition(
                                    "${((offsetX - margin) /
                                        (currentMaxX - margin))
                                        .coerceIn(0f, 1f)}," +
                                        "${((offsetY - margin) /
                                            (currentMaxY - margin))
                                            .coerceIn(0f, 1f)}"
                                )
                            }
                        }
                    }
                }
        ) {
            androidx.compose.foundation.layout.Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(8.dp)
            ) {
                if (summary.runningCount > 0 && summary.totalBytes > 0) {
                    androidx.compose.material3.CircularProgressIndicator(
                        progress = { summary.progress },
                        modifier = Modifier.size(72.dp),
                        color = transferWidgetContentColor(colorIndex),
                        trackColor = transferWidgetContentColor(colorIndex)
                            .copy(alpha = 0.3f)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        when {
                            idle -> Icons.Filled.SwapVert
                            summary.downloadingCount > 0 &&
                                summary.uploadingCount == 0 ->
                                Icons.Filled.ArrowDownward
                            summary.uploadingCount > 0 &&
                                summary.downloadingCount == 0 ->
                                Icons.Filled.ArrowUpward
                            else -> Icons.Filled.SwapVert
                        },
                        contentDescription =
                            stringResource(Res.string.bubble_show_transfers),
                        modifier = Modifier.size(20.dp)
                    )
                    if (idle) {
                        // The same information mobile shows, in
                        // lines that fit the circle: state, then
                        // completed/failed/paused counts.
                        Text(
                            text = "Transfers",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "Idle",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (summary.completedCount > 0 ||
                            summary.failedCount > 0 ||
                            summary.pausedCount > 0
                        ) {
                            Text(
                                text = idleSummaryLine(summary),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Text(
                            text = if (summary.runningCount > 0 &&
                                summary.totalBytes > 0
                            ) {
                                "${summary.percent}%"
                            } else {
                                (summary.activeCount +
                                    summary.pausedCount).toString() +
                                    " active"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (summary.speedBytesPerSecond > 0) {
                            Text(
                                text = Formatters.speed(
                                    summary.speedBytesPerSecond
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        } else if (summary.queuedCount > 0) {
                            Text(
                                text = "${summary.queuedCount} waiting",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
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

/** Bubble offset clamped fully inside the window with its margin. */
fun clampBubbleOffset(value: Dp, margin: Dp, max: Dp): Dp =
    value.coerceIn(margin, max.coerceAtLeast(margin))
