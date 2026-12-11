package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.files_sort
import com.drdisagree.teledrive.resources.files_sort_backup_status
import com.drdisagree.teledrive.resources.files_sort_date_added
import com.drdisagree.teledrive.resources.files_sort_date_modified
import com.drdisagree.teledrive.resources.files_sort_name
import com.drdisagree.teledrive.resources.files_sort_size
import com.drdisagree.teledrive.resources.files_sort_type
import org.jetbrains.compose.resources.stringResource

/**
 * One pane-bar action. With [children] it opens a submenu (sort,
 * view mode) instead of running [onClick]; collapsed into overflow
 * it becomes a menu row with the same children, so no action is
 * ever lost when the pane narrows.
 */
data class PaneAction(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val children: List<MenuAction> = emptyList(),
    val onClick: () -> Unit = {}
) {
    fun toMenuAction(): MenuAction =
        MenuAction(label = label, icon = icon, children = children, onClick = onClick)
}

private const val ACTION_WIDTH_DP = 48
private const val TITLE_MIN_WIDTH_DP = 140
private const val NAV_WIDTH_DP = 48

/**
 * How many of [actionCount] actions fit beside a readable title in
 * [availableWidthDp]. The title keeps a minimum width and one slot
 * is reserved for the overflow button whenever anything collapses —
 * the old fixed top bar squeezed "Files" into one letter per line
 * in split view (field test #4/#16); this never does.
 */
fun paneBarVisibleActions(availableWidthDp: Int, actionCount: Int): Int {
    if (actionCount <= 0) return 0
    val slots = (availableWidthDp - TITLE_MIN_WIDTH_DP - NAV_WIDTH_DP) / ACTION_WIDTH_DP
    if (slots >= actionCount) return actionCount
    return (slots - 1).coerceIn(0, actionCount)
}

/**
 * The Arke-style pane bar: navigation, a one-line ellipsised title,
 * and actions that collapse into an overflow menu as the pane
 * narrows (split view, small window). Every icon button carries a
 * tooltip. [extraOverflow] rows always live in the overflow menu.
 */
@Composable
fun PaneBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: List<PaneAction> = emptyList(),
    extraOverflow: List<MenuAction> = emptyList()
) {
    Surface(color = MaterialTheme.colorScheme.surface, modifier = modifier) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val visibleCount = paneBarVisibleActions(maxWidth.value.toInt(), actions.size)
            val visible = actions.take(visibleCount)
            val collapsed = actions.drop(visibleCount).map { it.toMenuAction() } + extraOverflow
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navigationIcon?.invoke()
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
                visible.forEach { action ->
                    if (action.children.isEmpty()) {
                        TooltipIconButton(
                            tooltip = action.label,
                            onClick = action.onClick,
                            enabled = action.enabled
                        ) {
                            Icon(
                                action.icon,
                                contentDescription = action.label,
                                tint = if (action.selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    } else {
                        var expanded by remember(action.label) { mutableStateOf(false) }
                        Box {
                            TooltipIconButton(
                                tooltip = action.label,
                                onClick = { expanded = true },
                                enabled = action.enabled
                            ) {
                                Icon(
                                    action.icon,
                                    contentDescription = action.label,
                                    tint = if (action.selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            ActionMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false },
                                actions = action.children
                            )
                        }
                    }
                }
                if (collapsed.isNotEmpty()) {
                    var overflowExpanded by remember { mutableStateOf(false) }
                    Box {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.common_actions),
                            onClick = { overflowExpanded = true }
                        ) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = stringResource(Res.string.common_actions)
                            )
                        }
                        ActionMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false },
                            actions = collapsed
                        )
                    }
                } else {
                    Spacer(Modifier.width(4.dp))
                }
            }
        }
    }
}

/** Sort as a pane-bar action with a submenu; tapping the current field flips direction. */
@Composable
fun sortPaneAction(
    current: FileSortField,
    direction: SortDirection,
    onSelect: (FileSortField, SortDirection) -> Unit
): PaneAction {
    val children = FileSortField.entries.map { field ->
        val selected = field == current
        val ascending = direction == SortDirection.ASCENDING
        MenuAction(
            label = stringResource(
                when (field) {
                    FileSortField.NAME -> Res.string.files_sort_name
                    FileSortField.SIZE -> Res.string.files_sort_size
                    FileSortField.DATE_MODIFIED -> Res.string.files_sort_date_modified
                    FileSortField.DATE_ADDED -> Res.string.files_sort_date_added
                    FileSortField.TYPE -> Res.string.files_sort_type
                    FileSortField.BACKUP_STATUS -> Res.string.files_sort_backup_status
                }
            ),
            icon = if (selected) {
                if (ascending) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward
            } else {
                null
            }
        ) {
            onSelect(
                field,
                if (selected && ascending) {
                    SortDirection.DESCENDING
                } else {
                    SortDirection.ASCENDING
                }
            )
        }
    }
    return PaneAction(
        label = stringResource(Res.string.files_sort),
        icon = Icons.AutoMirrored.Filled.Sort,
        children = children
    )
}
