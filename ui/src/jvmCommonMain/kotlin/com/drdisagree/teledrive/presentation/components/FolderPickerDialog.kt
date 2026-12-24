package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.files.FileNameUtils
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_create
import com.drdisagree.teledrive.resources.common_drive_root
import com.drdisagree.teledrive.resources.common_folder_name
import com.drdisagree.teledrive.resources.common_no_subfolders
import com.drdisagree.teledrive.resources.common_one_level
import com.drdisagree.teledrive.resources.files_new_folder
import org.jetbrains.compose.resources.stringResource

/** Navigating into a folder does not select it; confirming targets the folder being shown. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderPickerDialog(
    title: String,
    confirmLabel: String,
    childrenOf: (String?) -> List<DriveFolder>,
    nameOf: (String) -> String,
    parentOf: (String) -> String?,
    excludedFolderIds: Set<String> = emptySet(),
    onCreateFolder: ((parentId: String?, name: String, onCreated: (DriveFolder) -> Unit) -> Unit)? = null,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var currentId by remember { mutableStateOf<String?>(null) }
    var naming by remember { mutableStateOf(false) }
    val children = childrenOf(currentId).filterNot { it.id in excludedFolderIds }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.backspaceUp(currentId?.let { id -> { currentId = parentOf(id) } }),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (currentId != null) {
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.common_one_level),
                        onClick = { currentId = parentOf(currentId!!) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.common_one_level)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Text(title, modifier = Modifier.weight(1f))
                if (onCreateFolder != null) {
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.files_new_folder),
                        onClick = { naming = true }) {
                        Icon(
                            Icons.Filled.CreateNewFolder,
                            contentDescription = stringResource(Res.string.files_new_folder)
                        )
                    }
                }
            }
        },
        text = {
            Column {
                Row(
                    modifier = Modifier.padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Home,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = currentId?.let(nameOf) ?: stringResource(Res.string.common_drive_root),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (children.isEmpty()) {
                    // Stable minimum so the dialog does not jump size
                    // between empty and non-empty folders (A1).
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 96.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = stringResource(Res.string.common_no_subfolders),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val listState = remember(currentId) { LazyListState() }
                    val keyboard = rememberKeyboardCollection(listState)
                    // List fills the dialog body up to a window-fraction
                    // cap and hugs below it; the scrollbar mirrors the
                    // list instead of inflating the dialog (A1/R1/R2 —
                    // the filmed Move-to empty-space defect, every host:
                    // Move/Copy/Restore/Share/Shelf/Empty-items).
                    VerticalScrollbarMirror(
                        modifier = Modifier.fillMaxWidth(),
                        scrollbar = { DesktopVerticalScrollbar(state = listState) }
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = dialogListMaxHeight())
                                .keyboardCollection(keyboard, children.size)
                        ) {
                            itemsIndexed(children, key = { _, it -> it.id }) { index, folder ->
                                Row(
                                    modifier = Modifier
                                        .keyboardCollectionItem(keyboard, index)
                                        .fillMaxWidth()
                                        .clickable(role = Role.Button) { currentId = folder.id }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(currentId) },
                shapes = ButtonDefaults.shapes()
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes()
            ) { Text(stringResource(Res.string.common_cancel)) }
        }
    )

    if (naming && onCreateFolder != null) {
        var name by remember { mutableStateOf("") }
        val nameFocusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { nameFocusRequester.requestFocus() } }
        val createFolder = {
            if (name.isNotBlank()) {
                // Enter the new folder at once (2026-12-24):
                // confirming then targets the folder just made.
                onCreateFolder(currentId, name.trim()) { created ->
                    currentId = created.id
                }
                naming = false
            }
        }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text(stringResource(Res.string.files_new_folder)) },
            text = {
              Column {
                AppSearchField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(Res.string.common_folder_name),
                    label = stringResource(Res.string.common_folder_name),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { createFolder() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(nameFocusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown &&
                                event.key == Key.Enter
                            ) {
                                createFolder()
                                true
                            } else {
                                false
                            }
                        }
                )
                FileNameUtils.sanitizedNameNotice(name)?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
              }
            },
            confirmButton = {
                Button(
                    onClick = { createFolder() },
                    enabled = name.isNotBlank(),
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(Res.string.common_create)) }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { naming = false },
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(Res.string.common_cancel)) }
            }
        )
    }
}