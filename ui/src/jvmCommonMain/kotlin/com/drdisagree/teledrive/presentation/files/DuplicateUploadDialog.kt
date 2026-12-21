package com.drdisagree.teledrive.presentation.files

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.files.ImportSource
import com.drdisagree.teledrive.domain.model.DuplicateChoice
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.files_duplicate_existing_at
import com.drdisagree.teledrive.resources.files_duplicate_in_batch
import com.drdisagree.teledrive.resources.files_duplicate_message
import com.drdisagree.teledrive.resources.files_duplicate_skip
import com.drdisagree.teledrive.resources.files_duplicate_title
import com.drdisagree.teledrive.resources.files_duplicate_upload_anyway
import org.jetbrains.compose.resources.stringResource

/** One duplicate found by the pre-scan, with where the existing copy is. */
data class DuplicateUploadItem(
    val sourceIndex: Int,
    val name: String,
    val relativeFolder: String,
    val sizeBytes: Long,
    val existingLocation: String,
    val batchRepeatOf: String? = null
)

/** A whole batch waiting on the user's one duplicate choice (vc255). */
data class PendingDuplicateUpload(
    val items: List<DuplicateUploadItem>,
    val sources: List<ImportSource>,
    val target: String?
)

@Composable
fun DuplicateUploadDialog(
    pending: PendingDuplicateUpload,
    onChoice: (DuplicateChoice) -> Unit
) {
    AlertDialog(
        onDismissRequest = { onChoice(DuplicateChoice.CANCEL) },
        title = {
            Text(stringResource(Res.string.files_duplicate_title, pending.items.size))
        },
        text = {
            Column {
                Text(stringResource(Res.string.files_duplicate_message))
                Spacer(Modifier.height(12.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(pending.items) { item ->
                        Column {
                            Text(
                                text = if (item.relativeFolder.isEmpty()) {
                                    item.name
                                } else {
                                    item.relativeFolder + "/" + item.name
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Formatters.bytes(item.sizeBytes) + " · " +
                                    if (item.batchRepeatOf != null) {
                                        stringResource(
                                            Res.string.files_duplicate_in_batch,
                                            item.batchRepeatOf
                                        )
                                    } else {
                                        stringResource(
                                            Res.string.files_duplicate_existing_at,
                                            item.existingLocation
                                        )
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onChoice(DuplicateChoice.UPLOAD_ANYWAY) },
                shapes = ButtonDefaults.shapes()
            ) { Text(stringResource(Res.string.files_duplicate_upload_anyway)) }
        },
        dismissButton = {
            androidx.compose.foundation.layout.Row {
                TextButton(
                    onClick = { onChoice(DuplicateChoice.CANCEL) },
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(Res.string.common_cancel)) }
                TextButton(
                    onClick = { onChoice(DuplicateChoice.SKIP_DUPLICATES) },
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(Res.string.files_duplicate_skip)) }
            }
        }
    )
}
