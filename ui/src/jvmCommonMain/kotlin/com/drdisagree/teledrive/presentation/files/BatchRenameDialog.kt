package com.drdisagree.teledrive.presentation.files

import androidx.compose.foundation.layout.Arrangement
import com.drdisagree.teledrive.presentation.components.dialogContentMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.files_batch_rename
import org.jetbrains.compose.resources.stringResource

/**
 * Batch rename (spec §3.4): one field per item, in selection order.
 * Tab moves between the fields (the fields' natural focus order is
 * the list order); only names that actually changed are applied.
 */
@Composable
fun BatchRenameDialog(
    targets: List<RenameTarget>,
    onConfirm: (Map<String, String>) -> Unit,
    onDismiss: () -> Unit
) {
    var names by remember(targets) {
        mutableStateOf(targets.associate { it.id to it.name })
    }
    val anyChanged = targets.any { target ->
        val edited = names[target.id]?.trim().orEmpty()
        edited.isNotEmpty() && edited != target.name
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.files_batch_rename)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogContentMaxHeight(fraction = 0.6f, max = 640.dp))
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                targets.forEach { target ->
                    OutlinedTextField(
                        value = names[target.id].orEmpty(),
                        onValueChange = { value ->
                            names = names + (target.id to value)
                        },
                        singleLine = true,
                        label = { Text(target.name) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(names) },
                shapes = ButtonDefaults.shapes(),
                enabled = anyChanged
            ) { Text(stringResource(Res.string.common_rename)) }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes()
            ) { Text(stringResource(Res.string.common_cancel)) }
        }
    )
}
