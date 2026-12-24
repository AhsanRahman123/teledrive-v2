package com.drdisagree.teledrive.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.StorageSlice
import com.drdisagree.teledrive.presentation.collection.CollectionType
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.chartColor
import com.drdisagree.teledrive.presentation.components.label
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.file_count
import com.drdisagree.teledrive.resources.home_category_tile_summary
import com.drdisagree.teledrive.resources.home_counting_files
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The phone Home category tiles, in the drives shape: the active
 * Telegram channel is the drive, and these gather one file type from
 * every folder in it. Counts and sizes come from the same storage
 * slices the Storage card below renders, so tile, legend and the
 * collection it opens always agree. Every category shows, even at
 * zero — the set is the phone's fixed set, not whatever happens to
 * be non-empty.
 */
@Composable
internal fun CategoryTiles(
    slices: List<StorageSlice>,
    countsKnown: Boolean = true,
    onOpenCollection: (CollectionType) -> Unit,
    modifier: Modifier = Modifier
) {
    val byCategory = slices.associateBy { it.category }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    // Adaptive tile band (B09/R5): phone keeps 3 per row exactly;
    // wide windows add columns so tiles stay ~220-300dp instead of
    // stretching to ~600dp with a dead middle.
    val tilesPerRow = if (maxWidth < 700.dp) {
        TILES_PER_ROW
    } else {
        (maxWidth / 260.dp).toInt().coerceIn(TILES_PER_ROW, 6)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FileCategory.entries.chunked(tilesPerRow).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { category ->
                    CategoryTile(
                        category = category,
                        slice = byCategory[category],
                        countsKnown = countsKnown,
                        onClick = { onOpenCollection(CollectionType.forCategory(category)) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(tilesPerRow - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    }
}

@Composable
private fun CategoryTile(
    category: FileCategory,
    slice: StorageSlice?,
    countsKnown: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val type = CollectionType.forCategory(category)
    val count = slice?.fileCount ?: 0
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(category.chartColor().copy(alpha = 0.16f))
        ) {
            Icon(
                imageVector = type.icon,
                contentDescription = null,
                tint = category.chartColor(),
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = category.label(),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            // Unknown is not zero (D16): until the first storage pass
            // lands the tile says it is counting, never "0 files".
            text = if (!countsKnown) {
                stringResource(Res.string.home_counting_files)
            } else {
                stringResource(
                    Res.string.home_category_tile_summary,
                    pluralStringResource(Res.plurals.file_count, count, count),
                    Formatters.bytes(slice?.totalBytes ?: 0)
                )
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private const val TILES_PER_ROW = 3
