package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.bubble_active_count
import com.drdisagree.teledrive.resources.bubble_cancel_all
import com.drdisagree.teledrive.resources.bubble_hide
import com.drdisagree.teledrive.resources.bubble_pause_all
import com.drdisagree.teledrive.resources.bubble_queue_waiting
import com.drdisagree.teledrive.resources.bubble_resume_all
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
    val totalBytes: Long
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
    pausedCount: Int
): TransferStripSummary {
    val running = activeTasks.filter { it.state == TransferState.RUNNING }
    return TransferStripSummary(
        activeCount = activeCount,
        pausedCount = pausedCount,
        runningCount = running.size,
        uploadingCount = running.count { !it.type.isIncoming },
        downloadingCount = running.count { it.type.isIncoming },
        transferredBytes = running.sumOf { it.transferredBytes },
        totalBytes = running.sumOf { it.sizeBytes }
    )
}

/**
 * The floating transfer strip over the desktop shell (parity item
 * 22, minimal form): live count and running progress, queue waiting,
 * pause/resume/cancel-all, hide for the session, click through to
 * Transfers. The old app's draggable bubble and colour presets are
 * not reproduced; the strip follows the app theme and accent.
 */
@Composable
fun TransferStrip(
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier,
    transferRepository: TransferRepository = koinInject()
) {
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
    var hiddenForSession by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AnimatedVisibility(
        visible = summary.visible && !hiddenForSession,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                                    tint = MaterialTheme.colorScheme.primary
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
                                    tint = MaterialTheme.colorScheme.primary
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (summary.queuedCount > 0 && summary.runningCount > 0) {
                            Text(
                                text = stringResource(
                                    Res.string.bubble_queue_waiting,
                                    summary.queuedCount
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

private const val STRIP_TASK_LIMIT = 200
