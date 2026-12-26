package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.common.Formatters
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Combined island (2.1.24): the transfer side of the one top
 * island. While media plays, the floating widget is
 * suppressed and transfers live as the island's second tab —
 * percent, counts, tick and badge from the same session
 * summary the widget renders, so both surfaces always agree
 * and neither flickers. Click opens Transfers; hide/show is
 * the widget's own persisted switch, preserved.
 */
object IslandTransfersReturn {
    val handler = MutableStateFlow<(() -> Unit)?>(null)
}

@Composable
fun rememberIslandTransferSummary(): TransferStripSummary? {
    val session = remember { TransferWidgetSessionState() }
    TransferWidgetSessionObserver(session, suppressed = false)
    return session.data?.summary
}

/** Collapsed-island transfer indicator label: percent while
 *  work runs, tick word when the batch finished clean. */
fun islandTransferIndicator(summary: TransferStripSummary): String =
    when {
        bubbleShowsTick(summary) -> "Done"
        summary.visible -> "${summary.percent}%"
        else -> ""
    }

/**
 * Island transfer detail (2.1.25): done/total, left and live
 * speed, each said once. The card headline already carries
 * running/waiting; repeating it here (the old strip count
 * lines) read as garbled duplication. Speed only while
 * bytes actually move; a stalled/preparing batch says its
 * stage instead of a frozen number.
 */
fun islandTransferDetail(summary: TransferStripSummary): String {
    val parts = mutableListOf<String>()
    phoneDoneTotal(summary)?.let { (done, total) ->
        parts += "$done of $total done"
    }
    val left = summary.activeCount + summary.enqueueingCount
    if (left > 0) parts += "$left left"
    when {
        bubbleShowsTick(summary) -> parts += "All done"
        summary.failedCount > 0 && summary.activeCount == 0 ->
            parts += "${summary.failedCount} failed"
        summary.speedBytesPerSecond > 0 ->
            parts += Formatters.speed(summary.speedBytesPerSecond)
        summary.stageLabel != null -> parts += summary.stageLabel
        summary.retryingCount > 0 ->
            parts += "${summary.retryingCount} retrying"
        summary.stalledCount > 0 -> parts += "Stalled"
    }
    return parts.joinToString(" · ")
}

@Composable
fun IslandTransferCard(
    summary: TransferStripSummary,
    hidden: Boolean,
    onHiddenChange: (Boolean) -> Unit,
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (hidden) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHigh
                )
                .heightIn(min = 44.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Show transfers"
                }
                .clickable(role = Role.Button) {
                    onHiddenChange(false)
                }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Visibility,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Show transfers" +
                    islandTransferIndicator(summary)
                        .takeIf { it.isNotEmpty() }
                        ?.let { " · $it" }.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "Open transfers"
            }
            .clickable(role = Role.Button) { onOpenTransfers() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Live ring (2.1.25): determinate progress with
            // the tick inside when the batch finished clean;
            // percent text stays beside it, never inside a
            // squeezed chord.
            Box(
                modifier = Modifier.size(44.dp)
                    .semantics {
                        contentDescription =
                            "Transfer progress " +
                                islandTransferIndicator(summary)
                    },
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = {
                        if (bubbleShowsTick(summary)) 1f
                        else summary.progress
                    },
                    modifier = Modifier.size(44.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme
                        .surfaceContainerHighest,
                    strokeWidth = 4.dp
                )
                if (bubbleShowsTick(summary)) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "Transfers done",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Icon(
                        Icons.Filled.SwapVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    // Done batch says done, not idle
                    // (2.1.25 screenshot check).
                    text = if (bubbleShowsTick(summary)) {
                        "All transfers done"
                    } else {
                        transferHeadline(summary)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val counts = islandTransferDetail(summary)
                if (counts.isNotBlank()) {
                    Text(
                        text = counts,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            val badge = phoneBadgeCount(summary)
            if (badge > 0) {
                Text(
                    text = badge.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme
                        .onPrimaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            MaterialTheme.colorScheme.primaryContainer
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = islandTransferIndicator(summary),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = { onHiddenChange(true) }) {
                Icon(
                    Icons.Filled.VisibilityOff,
                    contentDescription = "Hide transfers",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (summary.visible) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { summary.progress },
                modifier = Modifier.fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
        }
    }
}
