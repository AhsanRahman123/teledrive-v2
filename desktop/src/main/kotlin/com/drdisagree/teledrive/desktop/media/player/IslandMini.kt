package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.presentation.transfers.IslandTransferCard
import com.drdisagree.teledrive.presentation.transfers.IslandTransfersReturn
import com.drdisagree.teledrive.presentation.transfers.islandTransferIndicator
import com.drdisagree.teledrive.presentation.transfers.rememberIslandTransferSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Dynamic island mini players (2.1.24, study
 * dynamic-island-study-2026-12-26): one top-centre island
 * replaces the bottom mini bars for audio and video, every
 * style (PC has the one mini face; style changes tint, not
 * island logic). Collapsed pill = glance; tap = expanded
 * card with controls/seek/(x); morph is one spring on
 * size+radius in a single composable — no window swap, so
 * no flicker/ghost class. Backup of the pre-island minis:
 * tag pc2124-miniplayer-backup-20261226.
 */
const val ISLAND_MAX_WIDTH_DP = 560
const val ISLAND_AUTO_COLLAPSE_MS = 6_000L
const val ISLAND_SPRING_DAMPING = 0.68f
const val ISLAND_SPRING_STIFFNESS = 380f

enum class IslandTab { MEDIA, TRANSFERS }

/**
 * One top island, two tabs when both are live: Media and
 * Downloads/Transfers. Collapsed, both indicators show (the
 * media pill plus the transfer percent/tick chip); the tab
 * choice is remembered; media controls are never blocked by
 * transfer state. With no media, the floating transfer
 * widget owns transfers exactly as before (hide/show
 * preserved); with media, the widget is suppressed and this
 * tab is its home.
 */
@Composable
fun IslandHost(
    modifier: Modifier = Modifier,
    mediaActive: Boolean = false,
    content: @Composable () -> Unit
) {
    val summary = rememberIslandTransferSummary()
    val settingsRepository = koinInject<SettingsRepository>()
    val prefs by settingsRepository.preferences
        .collectAsState(initial = null)
    var tab by rememberSaveable {
        mutableStateOf(IslandTab.MEDIA)
    }
    val transferActive = summary != null &&
        (summary.visible ||
            islandTransferIndicator(summary).isNotEmpty())
    val showTabs = mediaActive && transferActive &&
        summary != null
    // 2.1.25: no media = no island strip at all. The summary
    // observer above stays composed (its session baseline
    // must track from app start), but the empty padded box
    // no longer pushes the app header down when idle.
    if (!mediaActive && !showTabs) return
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = ISLAND_MAX_WIDTH_DP.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = ISLAND_SPRING_DAMPING,
                        stiffness = ISLAND_SPRING_STIFFNESS
                    )
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showTabs && summary != null) {
                Row(
                    horizontalArrangement =
                        Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IslandTabChip(
                        label = "Media",
                        selected = tab == IslandTab.MEDIA,
                        modifier = Modifier.weight(1f)
                    ) { tab = IslandTab.MEDIA }
                    IslandTabChip(
                        label = "Transfers · " +
                            islandTransferIndicator(summary),
                        selected = tab == IslandTab.TRANSFERS,
                        modifier = Modifier.weight(1f)
                    ) { tab = IslandTab.TRANSFERS }
                }
                if (tab == IslandTab.TRANSFERS) {
                    IslandTransferCard(
                        summary = summary,
                        hidden = prefs?.transferWidgetHidden
                            ?: false,
                        onHiddenChange = { hidden ->
                            CoroutineScope(Dispatchers.IO).launch {
                                settingsRepository.update {
                                    it.copy(
                                        transferWidgetHidden = hidden
                                    )
                                }
                            }
                        },
                        onOpenTransfers = {
                            IslandTransfersReturn.handler.value
                                ?.invoke()
                        }
                    )
                } else {
                    content()
                }
            } else {
                content()
            }
        }
    }
}

@Composable
private fun IslandTabChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    // 2.1.25: a real tab — selected state and click action
    // on the same semantics node as the label, 40dp target.
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            )
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Animated equalizer for the collapsed audio pill. Composed
 * only while playing and visible — paused/hidden stops the
 * animation entirely (no background motion cost).
 */
@Composable
fun IslandEqBars(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "island-eq")
    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (index in 0 until 3) {
            val fraction by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 420 + index * 140,
                        easing = LinearEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "island-eq-$index"
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((16 * fraction).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}
