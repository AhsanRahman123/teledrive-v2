package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
                .clickable { onHiddenChange(false) }
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .semantics {
                    contentDescription = "Show transfers"
                },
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
                maxLines = 1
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
            .clickable { onOpenTransfers() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics {
                contentDescription = "Open transfers"
            }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (bubbleShowsTick(summary)) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "Transfers done",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            } else {
                Icon(
                    Icons.Filled.SwapVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transferHeadline(summary),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val counts = stripCountLines(summary)
                    .joinToString(" · ")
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
                    contentDescription = "Hide transfers"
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
