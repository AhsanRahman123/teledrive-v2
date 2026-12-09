package com.drdisagree.teledrive.presentation.tags

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.presentation.components.FileListItem
import com.drdisagree.teledrive.presentation.components.FolderRow
import com.drdisagree.teledrive.presentation.components.TagDot
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_save
import com.drdisagree.teledrive.resources.tags_empty
import com.drdisagree.teledrive.resources.tags_rename
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The gather screen behind a sidebar colour click (spec §3.6): every
 * folder and file wearing the colour, wherever it lives. Opening a file
 * goes to its folder with the file focused; opening a folder opens it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaggedItemsScreen(
    onBack: () -> Unit,
    onOpenFile: (fileId: String, folderId: String?) -> Unit,
    onOpenFolder: (folderId: String) -> Unit,
    viewModel: TaggedItemsViewModel = koinViewModel()
) {
    val colourName by viewModel.colourName.collectAsStateWithLifecycle()
    val files by viewModel.files.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val colour = viewModel.colour
    var showRename by remember { mutableStateOf(false) }

    if (showRename && colour != null) {
        var draft by remember(colour) { mutableStateOf(colourName) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text(stringResource(Res.string.tags_rename)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameColour(draft)
                        showRename = false
                    }
                ) { Text(stringResource(Res.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) {
                    Text(stringResource(Res.string.common_cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box {
                        Text(colourName)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (colour != null) {
                        IconButton(onClick = { showRename = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = null)
                        }
                        Box(
                            modifier = Modifier.padding(end = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TagDot(Color(colour.argb))
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (files.isEmpty() && folders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(Res.string.tags_empty))
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                items(folders, key = { "folder-${it.id}" }) { folder ->
                    FolderRow(
                        folder = folder,
                        onClick = { onOpenFolder(folder.id) },
                        showSelectionCheckbox = false,
                        tagColor = colour?.let { Color(it.argb) }
                    )
                }
                items(files, key = { "file-${it.id}" }) { file ->
                    FileListItem(
                        file = file,
                        selected = false,
                        selectionMode = false,
                        onClick = { onOpenFile(file.id, file.folderId) },
                        onLongClick = {},
                        showSelectionCheckbox = false,
                        tagColor = colour?.let { Color(it.argb) }
                    )
                }
            }
        }
    }
}
