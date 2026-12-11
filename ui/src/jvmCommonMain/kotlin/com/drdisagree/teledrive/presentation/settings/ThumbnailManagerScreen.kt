package com.drdisagree.teledrive.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.ThumbnailPolicy
import com.drdisagree.teledrive.domain.repository.CacheRepository
import com.drdisagree.teledrive.domain.repository.ThumbnailFileUsage
import com.drdisagree.teledrive.domain.repository.ThumbnailFolderUsage
import com.drdisagree.teledrive.domain.repository.ThumbnailManagerSummary
import com.drdisagree.teledrive.domain.repository.ThumbnailQueueItem
import com.drdisagree.teledrive.domain.repository.ThumbnailTargetType
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.invertSelection
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.rememberListSelection
import com.drdisagree.teledrive.presentation.components.selectionClick
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_clear
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.files_invert_selection
import com.drdisagree.teledrive.resources.common_drive_root
import com.drdisagree.teledrive.resources.common_pause
import com.drdisagree.teledrive.resources.common_refresh
import com.drdisagree.teledrive.resources.common_resume
import com.drdisagree.teledrive.resources.common_retry
import com.drdisagree.teledrive.resources.settings_tools_entry_count
import com.drdisagree.teledrive.resources.settings_tools_folders
import com.drdisagree.teledrive.resources.settings_tools_load_more
import com.drdisagree.teledrive.resources.settings_tools_queue_attempts
import com.drdisagree.teledrive.resources.settings_tools_queue_cancel_all
import com.drdisagree.teledrive.resources.settings_tools_queue_cancel_all_message
import com.drdisagree.teledrive.resources.settings_tools_queue_cancel_all_title
import com.drdisagree.teledrive.resources.settings_tools_queue_cancel_selected
import com.drdisagree.teledrive.resources.settings_tools_queue_empty
import com.drdisagree.teledrive.resources.settings_tools_queue_forced
import com.drdisagree.teledrive.resources.settings_tools_queue_pause_all
import com.drdisagree.teledrive.resources.settings_tools_queue_pause_selected
import com.drdisagree.teledrive.resources.settings_tools_queue_paused_all
import com.drdisagree.teledrive.resources.settings_tools_queue_paused_item
import com.drdisagree.teledrive.resources.settings_tools_queue_resume_all
import com.drdisagree.teledrive.resources.settings_tools_queue_resume_selected
import com.drdisagree.teledrive.resources.settings_tools_queue_retry_failed
import com.drdisagree.teledrive.resources.settings_tools_queue_title
import com.drdisagree.teledrive.resources.settings_tools_search_thumbnails
import com.drdisagree.teledrive.resources.settings_tools_select_matching
import com.drdisagree.teledrive.resources.settings_tools_select_visible
import com.drdisagree.teledrive.resources.settings_tools_selected_count
import com.drdisagree.teledrive.resources.settings_tools_sort_failed_first
import com.drdisagree.teledrive.resources.settings_tools_sort_largest
import com.drdisagree.teledrive.resources.settings_tools_sort_most_generated
import com.drdisagree.teledrive.resources.settings_tools_sort_most_missing
import com.drdisagree.teledrive.resources.settings_tools_sort_name_asc
import com.drdisagree.teledrive.resources.settings_tools_sort_name_desc
import com.drdisagree.teledrive.resources.settings_tools_sort_newest
import com.drdisagree.teledrive.resources.settings_tools_sort_newest_first
import com.drdisagree.teledrive.resources.settings_tools_sort_oldest
import com.drdisagree.teledrive.resources.settings_tools_sort_oldest_first
import com.drdisagree.teledrive.resources.settings_tools_sort_smallest
import com.drdisagree.teledrive.resources.settings_tools_thumb_back_manager
import com.drdisagree.teledrive.resources.settings_tools_thumb_cached
import com.drdisagree.teledrive.resources.settings_tools_thumb_clear_folder
import com.drdisagree.teledrive.resources.settings_tools_thumb_clear_folder_title
import com.drdisagree.teledrive.resources.settings_tools_thumb_delete_all
import com.drdisagree.teledrive.resources.settings_tools_thumb_delete_all_title
import com.drdisagree.teledrive.resources.settings_tools_thumb_delete_selected
import com.drdisagree.teledrive.resources.settings_tools_thumb_empty
import com.drdisagree.teledrive.resources.settings_tools_thumb_filter_all
import com.drdisagree.teledrive.resources.settings_tools_thumb_filter_generated
import com.drdisagree.teledrive.resources.settings_tools_thumb_filter_missing
import com.drdisagree.teledrive.resources.settings_tools_thumb_folder_policy
import com.drdisagree.teledrive.resources.settings_tools_thumb_generate
import com.drdisagree.teledrive.resources.settings_tools_thumb_generate_all
import com.drdisagree.teledrive.resources.settings_tools_thumb_generate_folder
import com.drdisagree.teledrive.resources.settings_tools_thumb_generated_missing
import com.drdisagree.teledrive.resources.settings_tools_thumb_missing
import com.drdisagree.teledrive.resources.settings_tools_thumb_policy
import com.drdisagree.teledrive.resources.settings_tools_thumb_policy_automatic
import com.drdisagree.teledrive.resources.settings_tools_thumb_policy_inherit
import com.drdisagree.teledrive.resources.settings_tools_thumb_policy_manual
import com.drdisagree.teledrive.resources.settings_tools_thumb_queued_result
import com.drdisagree.teledrive.resources.settings_tools_thumb_remove_selected_message
import com.drdisagree.teledrive.resources.settings_tools_thumb_remove_selected_title
import com.drdisagree.teledrive.resources.settings_tools_thumb_remove_unlinked
import com.drdisagree.teledrive.resources.settings_tools_thumb_remove_unlinked_title
import com.drdisagree.teledrive.resources.settings_tools_thumb_set_policy
import com.drdisagree.teledrive.resources.settings_tools_thumb_summary
import com.drdisagree.teledrive.resources.settings_tools_thumb_unfiled
import com.drdisagree.teledrive.resources.settings_tools_thumb_unlinked
import com.drdisagree.teledrive.resources.settings_tools_thumb_view_queue
import com.drdisagree.teledrive.resources.settings_tools_up
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

/**
 * Thumbnail manager + queue (parity item 33), inside the v2 settings
 * section shell. Folder policies are Automatic / Manual only /
 * Inherit; generation records explicit jobs in the durable queue and
 * previews also materialise on demand while browsing, as in v2.
 */

@Composable
fun ThumbnailManagerSection() {
    var showQueue by remember { mutableStateOf(false) }
    if (showQueue) {
        ThumbnailQueueSection(onBack = { showQueue = false })
    } else {
        ThumbnailManagerContent(onViewQueue = { showQueue = true })
    }
}

@Composable
private fun policyLabel(policy: ThumbnailPolicy): String = when (policy) {
    ThumbnailPolicy.INHERIT ->
        stringResource(Res.string.settings_tools_thumb_policy_inherit)
    ThumbnailPolicy.AUTOMATIC ->
        stringResource(Res.string.settings_tools_thumb_policy_automatic)
    ThumbnailPolicy.MANUAL_ONLY ->
        stringResource(Res.string.settings_tools_thumb_policy_manual)
}

@Composable
private fun PolicyButton(
    current: ThumbnailPolicy,
    onSelect: (ThumbnailPolicy) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(
                stringResource(Res.string.settings_tools_thumb_set_policy) +
                    ": " + policyLabel(current)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ThumbnailPolicy.entries.forEach { policy ->
                DropdownMenuItem(
                    text = { Text(policyLabel(policy)) },
                    onClick = {
                        expanded = false
                        onSelect(policy)
                    }
                )
            }
        }
    }
}

@Composable
private fun ThumbnailManagerContent(onViewQueue: () -> Unit) {
    val repository = koinInject<CacheRepository>()
    val scope = rememberCoroutineScope()
    var summary by remember { mutableStateOf<ThumbnailManagerSummary?>(null) }
    var folders by remember { mutableStateOf<List<ThumbnailFolderUsage>>(emptyList()) }
    var files by remember { mutableStateOf<List<ThumbnailFileUsage>>(emptyList()) }
    var stack by remember { mutableStateOf<List<Pair<String?, String>>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var cacheFilter by remember { mutableStateOf("ALL") }
    var sort by remember { mutableStateOf("THUMBNAIL_LARGEST") }
    var folderSort by remember { mutableStateOf("MOST_MISSING") }
    var pageLimit by remember { mutableStateOf(TOOL_PAGE_SIZE) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedFolders by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var queuedResult by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var currentFolderPolicy by remember { mutableStateOf(ThumbnailPolicy.INHERIT) }
    var confirmRemoveSelected by remember { mutableStateOf(false) }
    var confirmClearFolder by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var confirmUnlinked by remember { mutableStateOf(false) }
    val folderId = stack.lastOrNull()?.first
    val rootLabel = stringResource(Res.string.common_drive_root)

    var reloadJob by remember { mutableStateOf<Job?>(null) }
    fun reload() {
        val requestFolderId = folderId
        val requestQuery = query
        val requestFilter = cacheFilter
        val requestSort = sort
        val requestFolderSort = folderSort
        val requestLimit = pageLimit
        reloadJob?.cancel()
        reloadJob = scope.launch {
            loading = true
            summary = repository.thumbnailManagerSummary()
            currentFolderPolicy = requestFolderId?.let {
                repository.thumbnailPolicy(ThumbnailTargetType.FOLDER, it)
            } ?: ThumbnailPolicy.INHERIT
            folders = if (requestQuery.isBlank()) {
                // The chip filters folder rows too (#26), not just files:
                // Generated hides folders with nothing generated, Missing
                // hides folders with nothing missing.
                repository.thumbnailFolders(requestFolderId, requestFolderSort).filter { folder ->
                    when (requestFilter) {
                        "GENERATED" -> folder.generatedFiles > 0
                        "MISSING" -> folder.missingFiles > 0
                        else -> true
                    }
                }
            } else {
                emptyList()
            }
            files = repository.thumbnailFiles(
                folderId = requestFolderId,
                offset = 0,
                limit = requestLimit,
                cacheFilter = requestFilter,
                policyFilter = "ALL",
                effectivePolicyFilter = "ALL",
                searchQuery = requestQuery,
                sortOrder = requestSort
            )
            loading = false
        }
    }

    LaunchedEffect(folderId, query, cacheFilter, sort, folderSort, pageLimit) { reload() }

    fun reportQueued(newly: Int, already: Int) {
        queuedResult = newly to already
    }

    if (confirmRemoveSelected) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_thumb_remove_selected_title),
            message = stringResource(Res.string.settings_tools_thumb_remove_selected_message),
            confirmLabel = stringResource(Res.string.settings_tools_thumb_delete_selected),
            destructive = true,
            onConfirm = {
                confirmRemoveSelected = false
                scope.launch {
                    repository.removeThumbnails(selected.toList())
                    selected = emptySet()
                    reload()
                }
            },
            onDismiss = { confirmRemoveSelected = false }
        )
    }
    if (confirmClearFolder && folderId != null) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_thumb_clear_folder_title),
            message = stringResource(Res.string.settings_tools_thumb_remove_selected_message),
            confirmLabel = stringResource(Res.string.common_clear),
            destructive = true,
            onConfirm = {
                confirmClearFolder = false
                scope.launch {
                    repository.removeFolderThumbnails(folderId)
                    reload()
                }
            },
            onDismiss = { confirmClearFolder = false }
        )
    }
    if (confirmDeleteAll) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_thumb_delete_all_title),
            message = stringResource(Res.string.settings_tools_thumb_remove_selected_message),
            confirmLabel = stringResource(Res.string.common_clear),
            destructive = true,
            onConfirm = {
                confirmDeleteAll = false
                scope.launch {
                    repository.clearThumbnails()
                    selected = emptySet()
                    reload()
                }
            },
            onDismiss = { confirmDeleteAll = false }
        )
    }
    if (confirmUnlinked) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_thumb_remove_unlinked_title),
            message = stringResource(Res.string.settings_tools_thumb_remove_selected_message),
            confirmLabel = stringResource(Res.string.common_clear),
            destructive = true,
            onConfirm = {
                confirmUnlinked = false
                scope.launch {
                    repository.clearOrphanedThumbnails()
                    reload()
                }
            },
            onDismiss = { confirmUnlinked = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Slim header (#6): one summary line, search, chips+sorts,
        // one actions row that swaps to selection actions in place.
        summary?.let { current ->
            ToolSummaryLine(
                listOfNotNull(
                    stringResource(
                        Res.string.settings_tools_thumb_summary,
                        current.cachedFiles,
                        Formatters.bytes(current.totalBytes),
                        current.pendingJobs
                    ),
                    if (current.unfiledCachedFiles > 0) {
                        stringResource(
                            Res.string.settings_tools_thumb_unfiled,
                            current.unfiledCachedFiles,
                            Formatters.bytes(current.unfiledBytes)
                        )
                    } else {
                        null
                    },
                    if (current.orphanedCachedFiles > 0) {
                        stringResource(
                            Res.string.settings_tools_thumb_unlinked,
                            current.orphanedCachedFiles,
                            Formatters.bytes(current.orphanedBytes)
                        )
                    } else {
                        null
                    },
                    queuedResult?.let { (newly, already) ->
                        stringResource(
                            Res.string.settings_tools_thumb_queued_result, newly, already
                        )
                    },
                    folders.size.toString() + " folders · " + files.size + " files shown"
                ).joinToString(" · ")
            )
        }
        ToolSearchField(
            query,
            { query = it },
            stringResource(Res.string.settings_tools_search_thumbnails)
        )
        ToolActionRow {
            listOf(
                "ALL" to stringResource(Res.string.settings_tools_thumb_filter_all),
                "GENERATED" to stringResource(Res.string.settings_tools_thumb_filter_generated),
                "MISSING" to stringResource(Res.string.settings_tools_thumb_filter_missing)
            ).forEach { (value, label) ->
                FilterChip(
                    selected = cacheFilter == value,
                    onClick = { cacheFilter = value },
                    label = { Text(label) }
                )
            }
            ToolSortButton(
                options = listOf(
                    "THUMBNAIL_LARGEST" to
                        stringResource(Res.string.settings_tools_sort_largest),
                    "THUMBNAIL_SMALLEST" to
                        stringResource(Res.string.settings_tools_sort_smallest),
                    "GENERATED_NEWEST" to
                        stringResource(Res.string.settings_tools_sort_newest),
                    "LAST_VIEWED_OLDEST" to
                        stringResource(Res.string.settings_tools_sort_oldest),
                    "NAME_ASC" to stringResource(Res.string.settings_tools_sort_name_asc),
                    "NAME_DESC" to stringResource(Res.string.settings_tools_sort_name_desc)
                ),
                selected = sort,
                onSelect = { sort = it }
            )
            ToolSortButton(
                options = listOf(
                    "MOST_MISSING" to
                        stringResource(Res.string.settings_tools_sort_most_missing),
                    "MOST_GENERATED" to
                        stringResource(Res.string.settings_tools_sort_most_generated),
                    "CACHE_LARGEST" to
                        stringResource(Res.string.settings_tools_sort_largest),
                    "CACHE_SMALLEST" to
                        stringResource(Res.string.settings_tools_sort_smallest),
                    "NAME_ASC" to stringResource(Res.string.settings_tools_sort_name_asc),
                    "NAME_DESC" to stringResource(Res.string.settings_tools_sort_name_desc)
                ),
                selected = folderSort,
                onSelect = { folderSort = it }
            )
            TooltipIconButton(
                tooltip = stringResource(Res.string.common_refresh),
                onClick = { reload() }) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(Res.string.common_refresh)
                )
            }
        }
        ToolActionRow {
            if (stack.isNotEmpty()) {
                OutlinedButton(onClick = { stack = stack.dropLast(1) }) {
                    Text(stringResource(Res.string.settings_tools_up))
                }
            }
            Text(
                text = stack.joinToString(" / ") { it.second }.ifBlank { rootLabel },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = onViewQueue) {
                Text(stringResource(Res.string.settings_tools_thumb_view_queue))
            }
            OutlinedButton(onClick = {
                scope.launch {
                    val result = repository.generateAllThumbnails()
                    reportQueued(result.newlyQueued, result.alreadyQueued)
                    reload()
                }
            }) { Text(stringResource(Res.string.settings_tools_thumb_generate_all)) }
            OutlinedButton(onClick = {
                scope.launch {
                    val result = repository.generateFolderThumbnails(folderId)
                    reportQueued(result.newlyQueued, result.alreadyQueued)
                    reload()
                }
            }) { Text(stringResource(Res.string.settings_tools_thumb_generate_folder)) }
            if (folderId != null) {
                OutlinedButton(onClick = { confirmClearFolder = true }) {
                    Text(stringResource(Res.string.settings_tools_thumb_clear_folder))
                }
                PolicyButton(current = currentFolderPolicy) { policy ->
                    scope.launch {
                        repository.setThumbnailPolicy(
                            ThumbnailTargetType.FOLDER, folderId, policy
                        )
                        reload()
                    }
                }
            }
            OutlinedButton(onClick = { confirmUnlinked = true }) {
                Text(stringResource(Res.string.settings_tools_thumb_remove_unlinked))
            }
            OutlinedButton(onClick = { confirmDeleteAll = true }) {
                Text(stringResource(Res.string.settings_tools_thumb_delete_all))
            }
        }
        ToolActionRow {
            if (selected.isNotEmpty()) {
                Text(
                    stringResource(Res.string.settings_tools_selected_count, selected.size),
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(onClick = {
                    scope.launch {
                        val result = repository.generateThumbnails(selected.toList())
                        reportQueued(result.newlyQueued, result.alreadyQueued)
                        reload()
                    }
                }) { Text(stringResource(Res.string.settings_tools_thumb_generate)) }
                PolicyButton(current = ThumbnailPolicy.INHERIT) { policy ->
                    scope.launch {
                        repository.setThumbnailPolicies(selected.toList(), policy)
                        reload()
                    }
                }
                OutlinedButton(onClick = { confirmRemoveSelected = true }) {
                    Text(stringResource(Res.string.settings_tools_thumb_delete_selected))
                }
                TextButton(onClick = {
                    val all = files.map { it.fileId }.toSet()
                    selected = invertSelection(selected.intersect(all), all)
                }) {
                    Text(stringResource(Res.string.files_invert_selection))
                }
                TextButton(onClick = {
                    selected = emptySet()
                    selectedFolders = emptySet()
                }) {
                    Text(stringResource(Res.string.common_clear_selection))
                }
            } else {
            OutlinedButton(onClick = {
                selected = selected + files.map { it.fileId }
            }) { Text(stringResource(Res.string.settings_tools_select_visible)) }
            OutlinedButton(onClick = {
                scope.launch {
                    selected = selected + repository.thumbnailFileIdsMatching(
                        folderId, cacheFilter, "ALL", "ALL", query
                    )
                }
            }) { Text(stringResource(Res.string.settings_tools_select_matching)) }
            }
        }
        if (loading && files.isEmpty() && folders.isEmpty()) {
            ToolLoading()
        } else {
            val fileStart = (if (folders.isNotEmpty()) 1 + folders.size else 0) +
                if (files.isEmpty()) 1 else 0
            val listState = rememberLazyListState()
            val listSelection = rememberListSelection(
                listState = listState,
                selected = selected,
                onChange = { selected = it },
                idAt = { index -> files.getOrNull(index - fileStart)?.fileId },
                allIds = { files.map { it.fileId }.toSet() },
                bandItemAt = { index ->
                    folders.isNotEmpty() && index in 1..folders.size
                }
            )
            val keyboard = rememberKeyboardCollection(listState) {
                files.getOrNull(it - fileStart) != null
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
                    .keyboardCollection(
                        keyboard,
                        fileStart + files.size + 2,
                        listSelection.shortcuts()
                    )
                    .then(listSelection.bandModifier)
            ) {
                if (folders.isNotEmpty()) {
                    item {
                        SettingsSectionTitle(stringResource(Res.string.settings_tools_folders))
                    }
                    items(folders, key = { "folder-" + it.id }) { folder ->
                        fun toggleFolderTree() {
                            val checked = folder.id !in selectedFolders
                            scope.launch {
                                val ids = repository.thumbnailFileIdsInFolderTree(
                                    folder.id, cacheFilter, query
                                )
                                if (checked) {
                                    selectedFolders = selectedFolders + folder.id
                                    selected = selected + ids
                                } else {
                                    selectedFolders = selectedFolders - folder.id
                                    selected = selected - ids.toSet()
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .selectionClick(
                                    onToggle = { toggleFolderTree() },
                                    onRange = { toggleFolderTree() }
                                )
                                .fillMaxWidth()
                                .clickable { stack = stack + (folder.id to folder.name) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Folder rows are selectable (#26): checking one
                            // selects every matching file in its tree.
                            Checkbox(
                                checked = folder.id in selectedFolders,
                                onCheckedChange = { toggleFolderTree() }
                            )
                            Icon(
                                Icons.Filled.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    folder.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    stringResource(
                                        Res.string.settings_tools_thumb_generated_missing,
                                        folder.generatedFiles,
                                        folder.missingFiles
                                    ) + " · " + stringResource(
                                        Res.string.settings_tools_thumb_folder_policy,
                                        policyLabel(folder.policy),
                                        policyLabel(folder.effectivePolicy)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                Formatters.bytes(folder.totalBytes),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
                if (files.isEmpty()) {
                    item { ToolEmpty(stringResource(Res.string.settings_tools_thumb_empty)) }
                }
                itemsIndexed(files, key = { _, file -> file.fileId }) { index, file ->
                    Row(
                        modifier = Modifier
                            .keyboardCollectionItem(keyboard, fileStart + index)
                            .then(listSelection.rowModifier(fileStart + index))
                            .fillMaxWidth()
                            .clickable {
                                selected = if (file.fileId in selected) {
                                    selected - file.fileId
                                } else {
                                    selected + file.fileId
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = file.fileId in selected,
                            onCheckedChange = { checked ->
                                selected = if (checked) {
                                    selected + file.fileId
                                } else {
                                    selected - file.fileId
                                }
                            }
                        )
                        Icon(
                            Icons.Filled.Photo,
                            contentDescription = null,
                            tint = if (file.isCached) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                file.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                (if (file.isCached) {
                                    stringResource(
                                        Res.string.settings_tools_thumb_cached,
                                        Formatters.bytes(file.thumbnailSizeBytes ?: 0L)
                                    )
                                } else {
                                    stringResource(Res.string.settings_tools_thumb_missing)
                                }) + " · " + stringResource(
                                    Res.string.settings_tools_thumb_policy
                                ) + ": " + policyLabel(file.policy) +
                                    " (" + policyLabel(file.effectivePolicy) + ")",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!file.isCached) {
                            TextButton(onClick = {
                                scope.launch {
                                    val result = repository.generateThumbnails(
                                        listOf(file.fileId)
                                    )
                                    reportQueued(result.newlyQueued, result.alreadyQueued)
                                    reload()
                                }
                            }) {
                                Text(stringResource(Res.string.settings_tools_thumb_generate))
                            }
                        }
                        Text(
                            Formatters.bytes(file.fileSizeBytes),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
                if (files.size >= pageLimit) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(onClick = { pageLimit += TOOL_PAGE_SIZE }) {
                                Text(stringResource(Res.string.settings_tools_load_more))
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

// ---------------------------------------------------------------------
// Thumbnail queue (item 33)
// ---------------------------------------------------------------------

@Composable
private fun ThumbnailQueueSection(onBack: () -> Unit) {
    val repository = koinInject<CacheRepository>()
    val scope = rememberCoroutineScope()
    var queueItems by remember { mutableStateOf<List<ThumbnailQueueItem>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var pausedAll by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf("OLDEST_FIRST") }
    var pageLimit by remember { mutableStateOf(TOOL_PAGE_SIZE) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var confirmCancelAll by remember { mutableStateOf(false) }

    var reloadJob by remember { mutableStateOf<Job?>(null) }
    fun reload() {
        val requestSort = sort
        val requestLimit = pageLimit
        reloadJob?.cancel()
        reloadJob = scope.launch {
            loading = true
            total = repository.thumbnailQueueCount()
            pausedAll = repository.thumbnailQueuePaused()
            queueItems = repository.thumbnailQueue(0, requestLimit, requestSort)
            loading = false
        }
    }

    LaunchedEffect(sort, pageLimit) { reload() }

    if (confirmCancelAll) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_queue_cancel_all_title),
            message = stringResource(Res.string.settings_tools_queue_cancel_all_message),
            confirmLabel = stringResource(Res.string.settings_tools_queue_cancel_all),
            destructive = true,
            onConfirm = {
                confirmCancelAll = false
                scope.launch {
                    repository.cancelAllThumbnailJobs()
                    selected = emptySet()
                    reload()
                }
            },
            onDismiss = { confirmCancelAll = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSectionTitle(stringResource(Res.string.settings_tools_queue_title))
        ToolSummaryLine(
            stringResource(Res.string.settings_tools_entry_count, total) +
                if (pausedAll) {
                    " · " + stringResource(Res.string.settings_tools_queue_paused_all)
                } else {
                    ""
                }
        )
        if (total > 0) {
            LinearProgressIndicator(
                progress = (queueItems.size.toFloat() / total).coerceIn(0f, 1f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        ToolActionRow {
            OutlinedButton(onClick = onBack) {
                Text(stringResource(Res.string.settings_tools_thumb_back_manager))
            }
            ToolSortButton(
                options = listOf(
                    "OLDEST_FIRST" to
                        stringResource(Res.string.settings_tools_sort_oldest_first),
                    "NEWEST_FIRST" to
                        stringResource(Res.string.settings_tools_sort_newest_first),
                    "NAME_ASC" to stringResource(Res.string.settings_tools_sort_name_asc),
                    "NAME_DESC" to stringResource(Res.string.settings_tools_sort_name_desc),
                    "SOURCE_LARGEST" to
                        stringResource(Res.string.settings_tools_sort_largest),
                    "SOURCE_SMALLEST" to
                        stringResource(Res.string.settings_tools_sort_smallest),
                    "FAILED_FIRST" to
                        stringResource(Res.string.settings_tools_sort_failed_first)
                ),
                selected = sort,
                onSelect = { sort = it }
            )
            TooltipIconButton(
                tooltip = stringResource(Res.string.common_refresh),
                onClick = { reload() }) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(Res.string.common_refresh)
                )
            }
            if (pausedAll) {
                OutlinedButton(onClick = {
                    scope.launch {
                        repository.resumeAllThumbnailJobs()
                        reload()
                    }
                }) { Text(stringResource(Res.string.settings_tools_queue_resume_all)) }
            } else {
                OutlinedButton(onClick = {
                    scope.launch {
                        repository.pauseAllThumbnailJobs()
                        reload()
                    }
                }) { Text(stringResource(Res.string.settings_tools_queue_pause_all)) }
            }
            OutlinedButton(onClick = {
                scope.launch {
                    val failed = repository.thumbnailQueueFailedFileIds()
                    if (failed.isNotEmpty()) repository.retryThumbnailJobs(failed)
                    reload()
                }
            }) { Text(stringResource(Res.string.settings_tools_queue_retry_failed)) }
            OutlinedButton(onClick = { confirmCancelAll = true }) {
                Text(stringResource(Res.string.settings_tools_queue_cancel_all))
            }
        }
        // One row that swaps in place: the list never jumps when a
        // selection appears.
        ToolActionRow {
            if (selected.isNotEmpty()) {
                Text(
                    stringResource(Res.string.settings_tools_selected_count, selected.size),
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(onClick = {
                    scope.launch {
                        repository.pauseThumbnailJobs(selected.toList())
                        reload()
                    }
                }) { Text(stringResource(Res.string.settings_tools_queue_pause_selected)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        repository.resumeThumbnailJobs(selected.toList())
                        reload()
                    }
                }) { Text(stringResource(Res.string.settings_tools_queue_resume_selected)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        repository.retryThumbnailJobs(selected.toList())
                        reload()
                    }
                }) { Text(stringResource(Res.string.common_retry)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        repository.cancelThumbnailJobs(selected.toList())
                        selected = emptySet()
                        reload()
                    }
                }) { Text(stringResource(Res.string.settings_tools_queue_cancel_selected)) }
                TextButton(onClick = {
                    val all = queueItems.map { it.fileId }.toSet()
                    selected = invertSelection(selected.intersect(all), all)
                }) {
                    Text(stringResource(Res.string.files_invert_selection))
                }
                TextButton(onClick = { selected = emptySet() }) {
                    Text(stringResource(Res.string.common_clear_selection))
                }
            } else {
                OutlinedButton(onClick = {
                    selected = selected + queueItems.map { it.fileId }
                }) { Text(stringResource(Res.string.settings_tools_select_visible)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        selected = selected + repository.thumbnailQueueAllFileIds()
                    }
                }) { Text(stringResource(Res.string.settings_tools_select_matching)) }
            }
        }
        if (loading && queueItems.isEmpty()) {
            ToolLoading()
        } else if (queueItems.isEmpty()) {
            ToolEmpty(stringResource(Res.string.settings_tools_queue_empty))
        } else {
            val listState = rememberLazyListState()
            val listSelection = rememberListSelection(
                listState = listState,
                selected = selected,
                onChange = { selected = it },
                idAt = { index -> queueItems.getOrNull(index)?.fileId },
                allIds = { queueItems.map { it.fileId }.toSet() }
            )
            val keyboard = rememberKeyboardCollection(listState)
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
                    .keyboardCollection(
                        keyboard,
                        queueItems.size + 2,
                        listSelection.shortcuts()
                    )
                    .then(listSelection.bandModifier)
            ) {
                itemsIndexed(queueItems, key = { _, item -> item.fileId }) { index, item ->
                    Row(
                        modifier = Modifier
                            .keyboardCollectionItem(keyboard, index)
                            .then(listSelection.rowModifier(index))
                            .fillMaxWidth()
                            .clickable {
                                selected = if (item.fileId in selected) {
                                    selected - item.fileId
                                } else {
                                    selected + item.fileId
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.fileId in selected,
                            onCheckedChange = { checked ->
                                selected = if (checked) {
                                    selected + item.fileId
                                } else {
                                    selected - item.fileId
                                }
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                listOf(
                                    item.folderPath,
                                    stringResource(
                                        Res.string.settings_tools_queue_attempts,
                                        item.attempts
                                    ),
                                    if (item.isForced) {
                                        stringResource(
                                            Res.string.settings_tools_queue_forced
                                        )
                                    } else {
                                        ""
                                    },
                                    if (item.isPaused) {
                                        stringResource(
                                            Res.string.settings_tools_queue_paused_item
                                        )
                                    } else {
                                        ""
                                    }
                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (item.isPaused) {
                            TextButton(onClick = {
                                scope.launch {
                                    repository.resumeThumbnailJobs(listOf(item.fileId))
                                    reload()
                                }
                            }) { Text(stringResource(Res.string.common_resume)) }
                        } else {
                            TextButton(onClick = {
                                scope.launch {
                                    repository.pauseThumbnailJobs(listOf(item.fileId))
                                    reload()
                                }
                            }) { Text(stringResource(Res.string.common_pause)) }
                        }
                        Text(
                            Formatters.bytes(item.fileSizeBytes),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
                if (queueItems.size >= pageLimit) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(onClick = { pageLimit += TOOL_PAGE_SIZE }) {
                                Text(stringResource(Res.string.settings_tools_load_more))
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}
