package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.info_contents
import com.drdisagree.teledrive.resources.info_count_files
import com.drdisagree.teledrive.resources.info_count_folders
import com.drdisagree.teledrive.resources.info_created
import com.drdisagree.teledrive.resources.info_favorite
import com.drdisagree.teledrive.resources.info_modified
import com.drdisagree.teledrive.resources.info_no
import com.drdisagree.teledrive.resources.info_space_breakdown
import com.drdisagree.teledrive.resources.info_total_size
import com.drdisagree.teledrive.resources.info_yes
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FolderSpaceBreakdown
import com.drdisagree.teledrive.presentation.common.Formatters

/**
 * Folder Properties (spec §3.5): the facts, plus where the folder's
 * space goes — totals and per-category shares from catalogue metadata.
 * A bottom sheet on Android, a dialog window on desktop.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderInfoSheet(
    folder: DriveFolder,
    breakdown: FolderSpaceBreakdown? = null,
    onDismiss: () -> Unit
) {
    if (LocalAndroidLayout.current) {
        ModalBottomSheet(onDismissRequest = onDismiss) {
            FolderInfoContent(folder, breakdown)
        }
    } else {
        Dialog(onDismissRequest = onDismiss) {
            Surface(
                shape = MaterialTheme.shapes.large,
                tonalElevation = 6.dp
            ) {
                FolderInfoContent(folder, breakdown)
            }
        }
    }
}

@Composable
private fun FolderInfoContent(folder: DriveFolder, breakdown: FolderSpaceBreakdown?) {
    Column(
        modifier = Modifier
            .widthIn(min = 320.dp, max = 560.dp)
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(text = folder.name, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))

        FolderInfoRow(
            label = stringResource(Res.string.info_contents),
            value = folder.contentsLabel()
        )

        HorizontalDivider(Modifier.padding(vertical = 12.dp))

        FolderInfoRow(
            label = stringResource(Res.string.info_created),
            value = Formatters.dateTime(folder.createdAt)
        )
        FolderInfoRow(
            label = stringResource(Res.string.info_modified),
            value = Formatters.dateTime(folder.modifiedAt)
        )
        FolderInfoRow(
            label = stringResource(Res.string.info_favorite),
            value = stringResource(
                if (folder.isFavorite) Res.string.info_yes else Res.string.info_no
            )
        )

        if (breakdown != null) {
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            Text(
                text = stringResource(Res.string.info_space_breakdown),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            FolderInfoRow(
                label = stringResource(Res.string.info_total_size),
                value = Formatters.bytes(breakdown.totalBytes)
            )
            FolderInfoRow(
                label = stringResource(Res.string.info_count_files),
                value = breakdown.fileCount.toString()
            )
            FolderInfoRow(
                label = stringResource(Res.string.info_count_folders),
                value = breakdown.folderCount.toString()
            )
            breakdown.byCategory.forEach { share ->
                val fraction = if (breakdown.totalBytes > 0) {
                    share.totalBytes.toDouble() / breakdown.totalBytes
                } else {
                    0.0
                }
                FolderInfoRow(
                    label = share.category.label(),
                    value = "${Formatters.bytes(share.totalBytes)} · " +
                            "${(fraction * 100).toInt()}%"
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FolderInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(end = 16.dp)
                .weight(0.35f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(0.65f)
        )
    }
}
