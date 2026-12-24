package com.drdisagree.teledrive.presentation.files

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.invertSelection
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.rememberListSelection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

private data class EmptyItemEntry(
    val id: String,
    val name: String,
    val path: String,
    val isFolder: Boolean
) {
    val key: String get() = (if (isFolder) "folder:" else "file:") + id
}

private data class PendingEmptyScanFolder(
    val id: String?,
    val path: String,
    val folder: DriveFolder?
)

/**
 * Parity restore (item 32): zero-byte files and empty folders in this folder
 * (optionally the whole subtree), with move / copy / trash for the selection.
 * In 1622b this was an overlay inside FilesScreen and borrowed its selection
 * machinery; in v2 it is its own route, so the actions run here against the
 * repositories directly.
 */
@Composable
fun EmptyItemsScreen(
    folderId: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val repository = koinInject<FileRepository>()
    val trashRepository = koinInject<TrashRepository>()
    val scope = rememberCoroutineScope()
    var showMovePicker by remember { mutableStateOf(false) }
    var showCopyPicker by remember { mutableStateOf(false) }
    var confirmTrash by remember { mutableStateOf(false) }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    var acting by remember { mutableStateOf(false) }
    var includeSubfolders by remember(folderId) { mutableStateOf(true) }
    var refreshToken by remember(folderId) { mutableIntStateOf(0) }
    var results by remember(folderId) { mutableStateOf(emptyList<EmptyItemEntry>()) }
    var selectedKeys by remember(folderId) { mutableStateOf(emptySet<String>()) }
    var search by remember(folderId) { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    var scannedFolders by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var scopeName by remember(folderId) { mutableStateOf("Files") }

    LaunchedEffect(folderId, includeSubfolders, refreshToken) {
        scanning = true
        scannedFolders = 0
        error = null
        selectedKeys = emptySet()
        try {
            scopeName = folderId?.let { repository.getFolder(it)?.name } ?: "Files"
            results = scanEmptyItems(
                repository = repository,
                rootFolderId = folderId,
                includeSubfolders = includeSubfolders,
                onProgress = { scannedFolders = it }
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = failure.message?.takeIf(String::isNotBlank)
                ?: "The empty-item scan could not be completed."
            results = emptyList()
        } finally {
            scanning = false
        }
    }

    val matchingResults = remember(results, search) {
        val needle = search.trim().lowercase()
        if (needle.isBlank()) results
        else results.filter {
            it.name.lowercase().contains(needle) || it.path.lowercase().contains(needle)
        }
    }
    val selectedItems = remember(results, selectedKeys) {
        results.filter { it.key in selectedKeys }
    }
    val selectedFileIds = selectedItems.filterNot { it.isFolder }.map { it.id }
    val selectedFolderIds = selectedItems.filter { it.isFolder }.map { it.id }
    val emptyFileCount = results.count { !it.isFolder }
    val emptyFolderCount = results.count { it.isFolder }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TooltipIconButton(
                tooltip = "Back",
                onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Empty items", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Searching in " + scopeName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TooltipIconButton(
                tooltip = "Scan again",
                onClick = { refreshToken++ }, enabled = !scanning) {
                Icon(Icons.Filled.Refresh, contentDescription = "Scan again")
            }
        }

        // Slim header (#6): counts, scope toggle and search share
        // rows; actions swap in place. The old stacked explainer
        // card + five rows squeezed the list.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                when {
                    scanning -> "Scanning folders… " + scannedFolders + " checked"
                    error != null -> error.orEmpty()
                    else -> emptyFileCount.toString() + " empty files · " +
                        emptyFolderCount + " empty folders · " +
                        selectedItems.size + " selected"
                },
                style = MaterialTheme.typography.titleSmall,
                color = if (error != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Checkbox(
                checked = includeSubfolders,
                onCheckedChange = { includeSubfolders = it },
                enabled = !scanning
            )
            Text("Include subfolders", style = MaterialTheme.typography.bodySmall)
        }
        if (scanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        actionMessage?.let { message ->
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("Search empty items") }
            )
            TextButton(
                enabled = matchingResults.isNotEmpty() && !scanning,
                onClick = { selectedKeys = matchingResults.map { it.key }.toSet() }
            ) {
                Icon(Icons.Filled.SelectAll, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Select all")
            }
            TextButton(
                enabled = matchingResults.isNotEmpty(),
                onClick = {
                    val all = matchingResults.map { it.key }.toSet()
                    selectedKeys = invertSelection(selectedKeys.intersect(all), all)
                }
            ) { Text("Invert") }
            TextButton(
                enabled = selectedKeys.isNotEmpty(),
                onClick = { selectedKeys = emptySet() }
            ) { Text("Clear") }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                enabled = selectedItems.isNotEmpty(),
                onClick = { showMovePicker = true }
            ) { Text("Move") }
            OutlinedButton(
                enabled = selectedItems.isNotEmpty(),
                onClick = { showCopyPicker = true }
            ) { Text("Copy") }
            Button(
                enabled = selectedItems.isNotEmpty(),
                onClick = { confirmTrash = true }
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Move to Trash")
            }
        }

        when {
            scanning && results.isEmpty() -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            !scanning && matchingResults.isEmpty() -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        when {
                            error != null -> "Scan failed."
                            results.isEmpty() -> "No empty files or folders were found."
                            else -> "No empty items match this search."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                val listState = rememberLazyListState()
                val listSelection = rememberListSelection(
                    listState = listState,
                    selected = selectedKeys,
                    onChange = { selectedKeys = it },
                    idAt = { index -> matchingResults.getOrNull(index)?.key },
                    allIds = { matchingResults.map { it.key }.toSet() }
                )
                val keyboard = rememberKeyboardCollection(listState)
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .keyboardCollection(
                            keyboard,
                            matchingResults.size,
                            listSelection.shortcuts()
                        )
                        .then(listSelection.bandModifier),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(matchingResults, key = { _, it -> it.key }) { index, item ->
                        val selected = item.key in selectedKeys
                        Row(
                            modifier = Modifier
                                .keyboardCollectionItem(keyboard, index)
                                .then(listSelection.rowModifier(index))
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                                .clickable {
                                    selectedKeys = if (selected) selectedKeys - item.key
                                    else selectedKeys + item.key
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected,
                                onCheckedChange = { checked ->
                                    selectedKeys = if (checked) selectedKeys + item.key
                                    else selectedKeys - item.key
                                }
                            )
                            if (item.isFolder) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = com.drdisagree.teledrive
                                        .presentation.components
                                        .FolderIconColor,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp)
                                        .size(24.dp)
                                )
                            } else {
                                val mime = com.drdisagree.teledrive
                                    .core.files.MimeTypes
                                    .fromFileName(item.name)
                                com.drdisagree.teledrive.presentation
                                    .components.FileTypeIcon(
                                        name = item.name,
                                        mimeType = mime,
                                        category = com.drdisagree
                                            .teledrive.domain.model
                                            .FileCategory
                                            .fromMimeType(mime),
                                        tileDp = 44f,
                                        modifier = Modifier
                                            .padding(horizontal = 2.dp)
                                    )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    (if (item.isFolder) "Empty folder" else "Zero-byte file") +
                                        " · " + item.path,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (showMovePicker || showCopyPicker) {
        val moving = showMovePicker
        FolderPickerHost(
            title = if (moving) "Move empty items" else "Copy empty items",
            confirmLabel = if (moving) "Move here" else "Copy here",
            loadChildren = { parentId ->
                repository.observeFolders(parentId, showHidden = true, showArchived = true).first()
            },
            createFolder = { parentId, name ->
                (repository.createFolder(parentId, name)
                    as? AppResult.Success)?.value
            },
            excludedFolderIds = selectedFolderIds.toSet(),
            onConfirm = { target ->
                showMovePicker = false
                showCopyPicker = false
                if (!acting) {
                    acting = true
                    scope.launch {
                        actionMessage = try {
                            if (moving) {
                                if (selectedFileIds.isNotEmpty()) {
                                    repository.moveFiles(selectedFileIds, target)
                                }
                                selectedFolderIds.forEach { id ->
                                    repository.moveFolder(id, target)
                                }
                                "Moved ${selectedItems.size} empty items."
                            } else {
                                if (selectedFileIds.isNotEmpty()) {
                                    repository.copyFiles(selectedFileIds, target)
                                }
                                // v2 has no folder-copy; an empty folder copies
                                // as a fresh folder with the same name.
                                selectedItems.filter { it.isFolder }.forEach { item ->
                                    repository.createFolder(target, item.name)
                                }
                                "Copied ${selectedItems.size} empty items."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            failure.message ?: "That could not be done."
                        } finally {
                            acting = false
                        }
                        refreshToken++
                    }
                }
            },
            onDismiss = {
                showMovePicker = false
                showCopyPicker = false
            }
        )
    }

    if (confirmTrash) {
        ConfirmDialog(
            title = "Move ${selectedItems.size} empty items to Trash?",
            message = "They stay in Trash until you empty it, so this can be undone there.",
            confirmLabel = "Move to Trash",
            destructive = true,
            onConfirm = {
                confirmTrash = false
                if (!acting) {
                    acting = true
                    scope.launch {
                        actionMessage = try {
                            if (selectedFileIds.isNotEmpty()) {
                                trashRepository.moveFilesToTrash(selectedFileIds)
                            }
                            selectedFolderIds.forEach { id ->
                                trashRepository.moveFolderToTrash(id)
                            }
                            "Moved ${selectedItems.size} empty items to Trash."
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            failure.message ?: "That could not be done."
                        } finally {
                            acting = false
                        }
                        refreshToken++
                    }
                }
            },
            onDismiss = { confirmTrash = false }
        )
    }
}

private suspend fun scanEmptyItems(
    repository: FileRepository,
    rootFolderId: String?,
    includeSubfolders: Boolean,
    onProgress: (Int) -> Unit
): List<EmptyItemEntry> {
    suspend fun filesIn(folderId: String?): List<DriveFile> =
        repository.observeFiles(
            FileQuerySpec(
                folderId = folderId,
                filterByFolder = true,
                showHidden = true,
                showArchived = true
            )
        ).first()

    suspend fun foldersIn(folderId: String?): List<DriveFolder> =
        repository.observeFolders(
            parentId = folderId,
            showHidden = true,
            showArchived = true
        ).first()

    val rootName = rootFolderId?.let { repository.getFolder(it)?.name } ?: "Files"
    val results = mutableListOf<EmptyItemEntry>()

    if (includeSubfolders) {
        val pending = mutableListOf(
            PendingEmptyScanFolder(id = rootFolderId, path = rootName, folder = null)
        )
        val visited = mutableSetOf<String>()
        var cursor = 0
        var scanned = 0

        while (cursor < pending.size) {
            val current = pending[cursor++]
            if (current.id != null && !visited.add(current.id)) continue

            val files = filesIn(current.id)
            val childFolders = foldersIn(current.id)

            files.asSequence().filter { it.sizeBytes == 0L }.forEach { file ->
                results += EmptyItemEntry(
                    id = file.id,
                    name = file.name,
                    path = current.path,
                    isFolder = false
                )
            }

            val currentFolder = current.folder
            if (currentFolder != null && files.isEmpty() && childFolders.isEmpty()) {
                results += EmptyItemEntry(
                    id = currentFolder.id,
                    name = currentFolder.name,
                    path = current.path,
                    isFolder = true
                )
            }

            scanned++
            onProgress(scanned)
            childFolders.forEach { child ->
                pending += PendingEmptyScanFolder(
                    id = child.id,
                    path = current.path + " / " + child.name,
                    folder = child
                )
            }
        }
    } else {
        val files = filesIn(rootFolderId)
        files.filter { it.sizeBytes == 0L }.forEach { file ->
            results += EmptyItemEntry(
                id = file.id,
                name = file.name,
                path = rootName,
                isFolder = false
            )
        }

        val childFolders = foldersIn(rootFolderId)
        childFolders.forEach { child ->
            val childFiles = filesIn(child.id)
            val nestedFolders = foldersIn(child.id)
            if (childFiles.isEmpty() && nestedFolders.isEmpty()) {
                results += EmptyItemEntry(
                    id = child.id,
                    name = child.name,
                    path = rootName + " / " + child.name,
                    isFolder = true
                )
            }
        }
        onProgress(1 + childFolders.size)
    }

    return results.sortedWith(
        compareBy<EmptyItemEntry>(
            { if (it.isFolder) 0 else 1 },
            { it.path.lowercase() },
            { it.name.lowercase() }
        )
    )
}
