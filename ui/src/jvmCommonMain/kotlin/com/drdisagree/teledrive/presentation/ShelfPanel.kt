package com.drdisagree.teledrive.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.ShelfRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollbar
import com.drdisagree.teledrive.presentation.components.VerticalScrollbarMirror
import com.drdisagree.teledrive.presentation.components.dialogListMaxHeight
import com.drdisagree.teledrive.presentation.files.FolderPickerHost
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_close
import com.drdisagree.teledrive.resources.files_copy
import com.drdisagree.teledrive.resources.files_copy_here
import com.drdisagree.teledrive.resources.files_copy_to
import com.drdisagree.teledrive.resources.files_move
import com.drdisagree.teledrive.resources.files_move_here
import com.drdisagree.teledrive.resources.files_move_to
import com.drdisagree.teledrive.resources.files_shelf_clear
import com.drdisagree.teledrive.resources.shelf_cleared
import com.drdisagree.teledrive.resources.shelf_copied
import com.drdisagree.teledrive.resources.shelf_copy_failed
import com.drdisagree.teledrive.resources.shelf_download_all
import com.drdisagree.teledrive.resources.shelf_empty
import com.drdisagree.teledrive.resources.shelf_move_failed
import com.drdisagree.teledrive.resources.shelf_moved
import com.drdisagree.teledrive.resources.shelf_queued_download
import com.drdisagree.teledrive.resources.shelf_remove
import com.drdisagree.teledrive.resources.shelf_removed
import com.drdisagree.teledrive.resources.shelf_title
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The Shelf as a real place (field test A17: "Added to shelf" but
 * the shelf was nowhere to be seen). Opened from the sidebar from
 * anywhere; lists what is collected, removes items one by one or
 * all, and moves/copies/downloads them together. Empty state names
 * how to fill it. Every action reports its result in the panel.
 */
@Composable
internal fun ShelfPanel(onDismiss: () -> Unit) {
    val shelfRepository = koinInject<ShelfRepository>()
    val fileRepository = koinInject<FileRepository>()
    val transferRepository = koinInject<TransferRepository>()
    val files by shelfRepository.observeShelf()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var pickerMoving by remember { mutableStateOf<Boolean?>(null) }

    val movedText = stringResource(Res.string.shelf_moved, files.size)
    val copiedText = stringResource(Res.string.shelf_copied, files.size)
    val moveFailedText = stringResource(Res.string.shelf_move_failed)
    val copyFailedText = stringResource(Res.string.shelf_copy_failed)
    val removedText = stringResource(Res.string.shelf_removed)
    val clearedText = stringResource(Res.string.shelf_cleared)
    val queuedText = stringResource(Res.string.shelf_queued_download, files.size)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.BookmarkAdd, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.shelf_title))
                if (files.isNotEmpty()) {
                    Text(
                        text = " · ${files.size}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (files.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = stringResource(Res.string.shelf_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    // Window-fraction cap + scrollbar (A5/R1/R2).
                    val shelfListState = rememberLazyListState()
                    VerticalScrollbarMirror(
                        scrollbar = { DesktopVerticalScrollbar(state = shelfListState) }
                    ) {
                    LazyColumn(
                        state = shelfListState,
                        modifier = Modifier.heightIn(max = dialogListMaxHeight())
                    ) {
                        items(files, key = { it.id }) { file ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = Formatters.bytes(file.sizeBytes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            shelfRepository.remove(listOf(file.id))
                                            status = removedText
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(
                                            Res.string.shelf_remove
                                        )
                                    )
                                }
                            }
                        }
                    }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(onClick = { pickerMoving = true }) {
                            Text(stringResource(Res.string.files_move))
                        }
                        TextButton(onClick = { pickerMoving = false }) {
                            Text(stringResource(Res.string.files_copy))
                        }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    var queued = 0
                                    for (file in files) {
                                        if (transferRepository.enqueueDownload(file.id)
                                            is AppResult.Success
                                        ) queued++
                                    }
                                    status = queuedText
                                }
                            }
                        ) { Text(stringResource(Res.string.shelf_download_all)) }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = {
                                scope.launch {
                                    shelfRepository.clear()
                                    status = clearedText
                                }
                            }
                        ) { Text(stringResource(Res.string.files_shelf_clear)) }
                    }
                }
                status?.let { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.common_close))
            }
        }
    )

    pickerMoving?.let { moving ->
        FolderPickerHost(
            title = stringResource(
                if (moving) Res.string.files_move_to else Res.string.files_copy_to
            ),
            confirmLabel = stringResource(
                if (moving) Res.string.files_move_here else Res.string.files_copy_here
            ),
            loadChildren = { parentId ->
                fileRepository.observeFolders(
                    parentId, showHidden = true, showArchived = true
                ).first()
            },
            createFolder = { parentId, name ->
                (fileRepository.createFolder(parentId, name)
                    as? AppResult.Success)?.value
            },
            onConfirm = { target ->
                pickerMoving = null
                val ids = files.map { it.id }
                scope.launch {
                    if (moving) {
                        when (fileRepository.moveFiles(ids, target)) {
                            is AppResult.Success -> {
                                shelfRepository.remove(ids)
                                status = movedText
                            }
                            is AppResult.Failure -> status = moveFailedText
                        }
                    } else {
                        when (fileRepository.copyFiles(ids, target)) {
                            is AppResult.Success -> status = copiedText
                            is AppResult.Failure -> status = copyFailedText
                        }
                    }
                }
            },
            onDismiss = { pickerMoving = null }
        )
    }
}
