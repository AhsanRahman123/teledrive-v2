package com.drdisagree.teledrive.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import com.drdisagree.teledrive.desktop.archive.ArchiveExtractionQueue
import com.drdisagree.teledrive.desktop.archive.ArchiveJob
import com.drdisagree.teledrive.desktop.archive.ArchiveJobState
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes
import com.drdisagree.teledrive.desktop.resources.archive_back_to_archive
import com.drdisagree.teledrive.desktop.resources.archive_cancel_button
import com.drdisagree.teledrive.desktop.resources.archive_cancel_job
import com.drdisagree.teledrive.desktop.resources.archive_entries_count
import com.drdisagree.teledrive.desktop.resources.archive_extract_all
import com.drdisagree.teledrive.desktop.resources.archive_extract_entry
import com.drdisagree.teledrive.desktop.resources.archive_extract_selected
import com.drdisagree.teledrive.desktop.resources.archive_extracting_entry
import com.drdisagree.teledrive.desktop.resources.archive_job_done
import com.drdisagree.teledrive.desktop.resources.archive_job_extracting
import com.drdisagree.teledrive.desktop.resources.archive_job_failed
import com.drdisagree.teledrive.desktop.resources.archive_job_failures
import com.drdisagree.teledrive.desktop.resources.archive_open_button
import com.drdisagree.teledrive.desktop.resources.archive_open_failed_title
import com.drdisagree.teledrive.desktop.resources.archive_open_with_default
import com.drdisagree.teledrive.desktop.resources.archive_packed_summary
import com.drdisagree.teledrive.desktop.resources.archive_packed_summary_saved
import com.drdisagree.teledrive.desktop.resources.archive_remote_browsing_note
import com.drdisagree.teledrive.desktop.resources.archive_password_label
import com.drdisagree.teledrive.desktop.resources.archive_password_message
import com.drdisagree.teledrive.desktop.resources.archive_password_title
import com.drdisagree.teledrive.desktop.resources.archive_password_wrong
import com.drdisagree.teledrive.desktop.resources.archive_pause
import com.drdisagree.teledrive.desktop.resources.archive_resume
import com.drdisagree.teledrive.desktop.resources.archive_download_selected
import com.drdisagree.teledrive.desktop.resources.archive_no_results
import com.drdisagree.teledrive.desktop.resources.archive_search_clear
import com.drdisagree.teledrive.desktop.resources.archive_search_hint
import com.drdisagree.teledrive.desktop.resources.archive_sort
import com.drdisagree.teledrive.desktop.resources.archive_sort_ascending
import com.drdisagree.teledrive.desktop.resources.archive_sort_date
import com.drdisagree.teledrive.desktop.resources.archive_sort_descending
import com.drdisagree.teledrive.desktop.resources.archive_sort_name
import com.drdisagree.teledrive.desktop.resources.archive_sort_size
import com.drdisagree.teledrive.desktop.resources.archive_sort_type
import com.drdisagree.teledrive.desktop.resources.archive_root
import com.drdisagree.teledrive.desktop.resources.archive_try_again
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.ErrorState
import com.drdisagree.teledrive.presentation.components.LoadingState
import com.drdisagree.teledrive.presentation.platform.LocalFolderPicker
import com.drdisagree.teledrive.presentation.platform.PickResult
import java.io.File
import java.text.DateFormat
import java.util.Date
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.BandSelectMode
import com.drdisagree.teledrive.presentation.components.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.rememberLocalBandSelection
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.resources.Res as UiRes
import com.drdisagree.teledrive.resources.common_deselect_all
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.files_invert_selection

/**
 * The archive as a virtual folder (spec §9.1): navigate inside it, open
 * entries into their viewers, extract through the job queue. Nothing is
 * unpacked just to look at the listing.
 */
@Composable
internal fun ArchiveBrowserPane(
    archiveName: String,
    state: ArchiveBrowserState,
    queue: ArchiveExtractionQueue,
    onOpenEntryFile: (entry: ArchiveEntryInfo, extracted: File) -> Unit,
    modifier: Modifier = Modifier
) {
    val folderPicker = LocalFolderPicker.current
    val jobs by queue.jobs.collectAsState()
    val archiveJobs = jobs.filter { it.request.archiveFile.absolutePath == state.archivePath }

    if (state.passwordPromptVisible) {
        ArchivePasswordDialog(
            wrongPassword = state.passwordWrong,
            onSubmit = { state.submitPromptPassword(it) },
            onDismiss = { state.dismissPrompt() }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        when (val load = state.loadState) {
            ArchiveLoadState.Loading -> LoadingState()

            is ArchiveLoadState.NeedsPassword -> ArchivePasswordPrompt(
                wrongPassword = load.wrongPassword,
                onSubmit = { state.submitInitialPassword(it) }
            )

            is ArchiveLoadState.Failed -> Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ErrorState(message = load.message)
                if (load.unsupported && !state.isRemote) {
                    Button(onClick = {
                        runCatching { java.awt.Desktop.getDesktop().open(File(state.archivePath)) }
                    }) {
                        Text(stringResource(DesktopRes.string.archive_open_with_default))
                    }
                }
                OutlinedButton(onClick = { state.retry() }) {
                    Text(stringResource(DesktopRes.string.archive_try_again))
                }
            }

            is ArchiveLoadState.Ready -> {
                ArchiveHeader(
                    archiveName = archiveName,
                    state = state,
                    entryCount = load.entries.count { !it.isDirectory },
                    packedSummary = archivePackedSummary(load.entries),
                    onExtractAll = {
                        folderPicker.pick { result ->
                            if (result is PickResult.Picked) {
                                state.extract(null, File(result.path), archiveName)
                            }
                        }
                    },
                    onExtractSelected = {
                        folderPicker.pick { result ->
                            if (result is PickResult.Picked) {
                                state.extract(state.selection.toList(), File(result.path), archiveName)
                            }
                        }
                    },
                    onDownloadSelected = {
                        // Straight to the Downloads folder, no picker —
                        // the old app's "Download selected" behaviour.
                        val downloads = File(System.getProperty("user.home"), "Downloads")
                        state.extract(state.selection.toList(), downloads, archiveName)
                    }
                )
                if (state.isRemote) {
                    Text(
                        text = stringResource(DesktopRes.string.archive_remote_browsing_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }
                state.openError?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
                state.openingEntry?.let { entryPath ->
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Text(
                            text = stringResource(
                                DesktopRes.string.archive_extracting_entry,
                                entryPath.substringAfterLast('/')
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
                if (state.query.isNotBlank() && state.rows().isEmpty()) {
                    Text(
                        text = stringResource(DesktopRes.string.archive_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
                val rows = state.rows()
                val listState = rememberLazyListState()
                val bandSelection = rememberLocalBandSelection(state.selection) {
                    state.setSelection(it)
                }
                val selectionAnchor = rememberSelectionAnchor()
                val pathAt: (Int) -> String? = { index ->
                    (rows.getOrNull(index) as? ArchiveRow.Entry)?.info?.path
                }
                val toggleAt: (Int) -> Unit = { index ->
                    pathAt(index)?.let(state::toggleSelection)
                }
                val keyboard = rememberKeyboardCollection(listState) { pathAt(it) != null }
                val dragSelect = rememberDragSelect(
                    listState = listState,
                    onStart = { bandSelection.start(BandSelectMode.ADD) },
                    onRange = { range ->
                        bandSelection.hits(range.mapNotNull(pathAt).toSet())
                    },
                    onEnd = bandSelection::end,
                    selectionMode = state.selection.isNotEmpty(),
                    isItem = { pathAt(it) != null },
                    onBandStart = bandSelection::start,
                    onBandHits = { hits ->
                        bandSelection.hits(hits.mapNotNull(pathAt).toSet())
                    },
                    onBandEnd = bandSelection::end,
                    onEmptyClick = state::clearSelection
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(
                            UiRes.string.common_selection_count, state.selection.size
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = state::selectAllVisible) {
                        Text(stringResource(UiRes.string.common_select_all))
                    }
                    TextButton(onClick = state::invertSelection) {
                        Text(stringResource(UiRes.string.files_invert_selection))
                    }
                    TextButton(
                        onClick = state::clearSelection,
                        enabled = state.selection.isNotEmpty()
                    ) {
                        Text(stringResource(UiRes.string.common_deselect_all))
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .keyboardCollection(
                            keyboard,
                            rows.size,
                            CollectionShortcuts(
                                onToggleSelect = toggleAt,
                                onSelectAll = state::selectAllVisible,
                                onClear = if (state.selection.isNotEmpty()) {
                                    state::clearSelection
                                } else {
                                    null
                                },
                                onExtendSelection = { range, reset ->
                                    bandSelection.extendRange(
                                        range.mapNotNull(pathAt).toSet(), reset
                                    )
                                }
                            )
                        )
                        .then(dragSelect),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
                ) {
                    items(rows.size, key = { index ->
                        when (val row = rows[index]) {
                            is ArchiveRow.Folder -> "folder:${row.path}"
                            is ArchiveRow.Entry -> "entry:${row.info.path}"
                        }
                    }) { index ->
                        when (val row = rows[index]) {
                            is ArchiveRow.Folder -> ArchiveFolderRow(
                                name = row.name,
                                onClick = { state.openFolder(row.path) }
                            )

                            is ArchiveRow.Entry -> ArchiveEntryRow(
                                entry = row.info,
                                showFullPath = state.query.isNotBlank(),
                                selected = row.info.path in state.selection,
                                onToggleSelection = { state.toggleSelection(row.info.path) },
                                modifier = Modifier
                                    .keyboardCollectionItem(keyboard, index)
                                    .selectionClick(
                                        onToggle = {
                                            selectionAnchor.toggle(index, toggleAt)
                                        },
                                        onRange = {
                                            selectionAnchor.range(index, toggleAt) { range ->
                                                bandSelection.extendRange(
                                                    range.mapNotNull(pathAt).toSet(),
                                                    reset = true
                                                )
                                                bandSelection.end()
                                            }
                                        }
                                    ),
                                onOpen = {
                                    state.openEntry(row.info) { file ->
                                        onOpenEntryFile(row.info, file)
                                    }
                                },
                                onExtract = {
                                    folderPicker.pick { result ->
                                        if (result is PickResult.Picked) {
                                            state.extract(
                                                listOf(row.info.path),
                                                File(result.path),
                                                archiveName
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
        if (archiveJobs.isNotEmpty()) {
            ArchiveJobsStrip(jobs = archiveJobs, queue = queue)
        }
    }
}

@Composable
private fun ArchiveHeader(
    archiveName: String,
    state: ArchiveBrowserState,
    entryCount: Int,
    packedSummary: ArchivePackedSummary?,
    onExtractAll: () -> Unit,
    onExtractSelected: () -> Unit,
    onDownloadSelected: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = archiveName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(DesktopRes.string.archive_entries_count, entryCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (packedSummary != null) {
                    Text(
                        text = if (packedSummary.savedPercent != null) {
                            stringResource(
                                DesktopRes.string.archive_packed_summary_saved,
                                Formatters.bytes(packedSummary.packedBytes),
                                Formatters.bytes(packedSummary.unpackedBytes),
                                packedSummary.savedPercent
                            )
                        } else {
                            stringResource(
                                DesktopRes.string.archive_packed_summary,
                                Formatters.bytes(packedSummary.packedBytes),
                                Formatters.bytes(packedSummary.unpackedBytes)
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (state.selection.isNotEmpty()) {
                OutlinedButton(onClick = onDownloadSelected) {
                    Text(
                        stringResource(
                            DesktopRes.string.archive_download_selected,
                            state.selection.size
                        )
                    )
                }
                Button(onClick = onExtractSelected) {
                    Text(
                        stringResource(
                            DesktopRes.string.archive_extract_selected,
                            state.selection.size
                        )
                    )
                }
            }
            OutlinedButton(onClick = onExtractAll) {
                Text(stringResource(DesktopRes.string.archive_extract_all))
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = { state.updateQuery(it) },
                placeholder = { Text(stringResource(DesktopRes.string.archive_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (state.query.isNotEmpty()) {
                    {
                        TooltipIconButton(
                            tooltip = stringResource( DesktopRes.string.archive_search_clear ),
                            onClick = { state.updateQuery("") }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(
                                    DesktopRes.string.archive_search_clear
                                )
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            ArchiveSortMenu(state)
        }
        // Breadcrumb: root + one chip per folder segment.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val crumbs = state.crumbs()
            TextButton(onClick = { state.navigateToCrumb(-1) }) {
                Text(stringResource(DesktopRes.string.archive_root))
            }
            crumbs.forEachIndexed { index, segment ->
                Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { state.navigateToCrumb(index) }) {
                    Text(segment)
                }
            }
        }
    }
}

@Composable
private fun ArchiveSortMenu(state: ArchiveBrowserState) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TooltipIconButton(
            tooltip = stringResource(DesktopRes.string.archive_sort),
            onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Sort,
                contentDescription = stringResource(DesktopRes.string.archive_sort)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ArchiveSort.entries.forEach { sort ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                when (sort) {
                                    ArchiveSort.NAME -> DesktopRes.string.archive_sort_name
                                    ArchiveSort.SIZE -> DesktopRes.string.archive_sort_size
                                    ArchiveSort.DATE -> DesktopRes.string.archive_sort_date
                                    ArchiveSort.TYPE -> DesktopRes.string.archive_sort_type
                                }
                            )
                        )
                    },
                    leadingIcon = if (state.sort == sort) {
                        { Text("✓") }
                    } else {
                        null
                    },
                    onClick = {
                        state.setSort(sort, state.sortAscending)
                        expanded = false
                    }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(DesktopRes.string.archive_sort_ascending)) },
                leadingIcon = if (state.sortAscending) {
                    { Text("✓") }
                } else {
                    null
                },
                onClick = {
                    state.setSort(state.sort, true)
                    expanded = false
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(DesktopRes.string.archive_sort_descending)) },
                leadingIcon = if (!state.sortAscending) {
                    { Text("✓") }
                } else {
                    null
                },
                onClick = {
                    state.setSort(state.sort, false)
                    expanded = false
                }
            )
        }
    }
}

@Composable
private fun ArchiveFolderRow(name: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Folder,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ArchiveEntryRow(
    entry: ArchiveEntryInfo,
    showFullPath: Boolean = false,
    selected: Boolean,
    onToggleSelection: () -> Unit,
    onOpen: () -> Unit,
    onExtract: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = selected, onCheckedChange = { onToggleSelection() })
        Icon(
            imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = if (showFullPath) entry.path else entry.path.substringAfterLast('/'),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val date = entry.modifiedAtMillis?.let {
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))
            }
            if (date != null) {
                Text(
                    text = date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (entry.encrypted) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = Formatters.bytes(entry.sizeBytes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        TooltipIconButton(
            tooltip = stringResource(DesktopRes.string.archive_extract_entry),
            onClick = onExtract) {
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = stringResource(DesktopRes.string.archive_extract_entry)
            )
        }
    }
}

@Composable
private fun ArchivePasswordPrompt(wrongPassword: Boolean, onSubmit: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            modifier = Modifier.size(36.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(DesktopRes.string.archive_password_title),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = stringResource(DesktopRes.string.archive_password_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (wrongPassword) {
            Text(
                text = stringResource(DesktopRes.string.archive_password_wrong),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(stringResource(DesktopRes.string.archive_password_label)) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = { if (password.isNotEmpty()) onSubmit(password) }
            ),
            modifier = Modifier.focusRequester(focusRequester)
        )
        Button(
            onClick = { onSubmit(password) },
            enabled = password.isNotEmpty()
        ) {
            Text(stringResource(DesktopRes.string.archive_open_button))
        }
    }
}

@Composable
private fun ArchivePasswordDialog(
    wrongPassword: Boolean,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(DesktopRes.string.archive_password_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(DesktopRes.string.archive_password_message))
                if (wrongPassword) {
                    Text(
                        text = stringResource(DesktopRes.string.archive_password_wrong),
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(DesktopRes.string.archive_password_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = { if (password.isNotEmpty()) onSubmit(password) }
                    ),
                    modifier = Modifier.focusRequester(focusRequester)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(password) },
                enabled = password.isNotEmpty()
            ) {
                Text(stringResource(DesktopRes.string.archive_open_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(DesktopRes.string.archive_cancel_button))
            }
        }
    )
}

@Composable
private fun ArchiveJobsStrip(jobs: List<ArchiveJob>, queue: ArchiveExtractionQueue) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        jobs.takeLast(3).forEach { job ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (job.state) {
                            ArchiveJobState.COMPLETED -> stringResource(
                                DesktopRes.string.archive_job_done, job.request.archiveLabel
                            )

                            ArchiveJobState.FAILED -> stringResource(
                                DesktopRes.string.archive_job_failed,
                                job.error ?: job.request.archiveLabel
                            )

                            else -> stringResource(
                                DesktopRes.string.archive_job_extracting,
                                job.currentEntry?.substringAfterLast('/')
                                    ?: job.request.archiveLabel
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (job.failures.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                DesktopRes.string.archive_job_failures, job.failures.size
                            ) + ": " + job.failures.joinToString { it.entryPath },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (job.state == ArchiveJobState.RUNNING || job.state == ArchiveJobState.PAUSED) {
                        val progress = if (job.totalBytes > 0) {
                            (job.doneBytes.toFloat() / job.totalBytes).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                when (job.state) {
                    ArchiveJobState.RUNNING -> {
                        TextButton(onClick = { queue.pause(job.id) }) {
                            Text(stringResource(DesktopRes.string.archive_pause))
                        }
                        TextButton(onClick = { queue.cancel(job.id) }) {
                            Text(stringResource(DesktopRes.string.archive_cancel_job))
                        }
                    }

                    ArchiveJobState.PAUSED -> {
                        TextButton(onClick = { queue.resume(job.id) }) {
                            Text(stringResource(DesktopRes.string.archive_resume))
                        }
                        TextButton(onClick = { queue.cancel(job.id) }) {
                            Text(stringResource(DesktopRes.string.archive_cancel_job))
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}

/** The floating back chip shown while viewing an entry from inside an archive. */
@Composable
internal fun ArchiveEntryBackChip(archiveName: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onBack, modifier = modifier) {
        Text(stringResource(DesktopRes.string.archive_back_to_archive, archiveName))
    }
}
