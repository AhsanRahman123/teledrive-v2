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
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll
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
import com.drdisagree.teledrive.resources.settings_tools_thumb_remove_selected_message
import com.drdisagree.teledrive.resources.settings_tools_thumb_remove_selected_title
import com.drdisagree.teledrive.resources.settings_tools_thumb_remove_unlinked
import com.drdisagree.teledrive.resources.settings_tools_thumb_remove_unlinked_title
import com.drdisagree.teledrive.resources.settings_tools_thumb_set_policy
import com.drdisagree.teledrive.resources.settings_tools_thumb_summary
import com.drdisagree.teledrive.resources.settings_tools_thumb_unfiled
import com.drdisagree.teledrive.resources.settings_tools_thumb_unlinked
import com.drdisagree.teledrive.resources.settings_tools_thumb_view_queue
import com.drdisagree.teledrive.resources.settings_tools_thumb_generate_all_count
import com.drdisagree.teledrive.resources.settings_tools_thumb_generate_folder_only
import com.drdisagree.teledrive.resources.settings_tools_thumb_generate_folder_row
import com.drdisagree.teledrive.resources.settings_tools_thumb_generate_selected_count
import com.drdisagree.teledrive.resources.settings_tools_thumb_generate_all_title
import com.drdisagree.teledrive.resources.settings_tools_thumb_generate_all_body
import com.drdisagree.teledrive.resources.settings_tools_up
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.core.media.ThumbnailQueueProgress
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    var queuedResult by remember { mutableStateOf<String?>(null) }
    var currentFolderPolicy by remember { mutableStateOf(ThumbnailPolicy.INHERIT) }
    var confirmRemoveSelected by remember { mutableStateOf(false) }
    var confirmClearFolder by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var confirmUnlinked by remember { mutableStateOf(false) }
    var confirmGenerateAll by remember { mutableStateOf(false) }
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

    // B7: folder rows obey the chips/sort on screen, not just in
    // the repository call — Generated hides folders with nothing
    // generated, Most generated really reorders them.
    val visibleFolders = remember(folders, cacheFilter, folderSort) {
        thumbnailFoldersVisible(folders, cacheFilter, folderSort)
    }
    // B5: band over a folder row selects its tree, like its checkbox.
    var folderTreeIds by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    LaunchedEffect(visibleFolders, cacheFilter, query) {
        folderTreeIds = visibleFolders.associate { folder ->
            folder.id to repository.thumbnailFileIdsInFolderTree(
                folder.id, cacheFilter, query
            ).toSet()
        }
    }

    // B8: the result says where the numbers went — added, already
    // queued, already had one, and how many the queue holds now.
    // Finished jobs leave the queue, so that last number dropping
    // below what was added means generation is working, not lost.
    suspend fun reportQueued(result: com.drdisagree.teledrive.domain.repository.ThumbnailEnqueueResult) {
        queuedResult = "Added " + result.newlyQueued + " to the queue · " +
            result.alreadyQueued + " already queued · " +
            result.alreadyGenerated + " already had a thumbnail" +
            if (result.duplicatesSkipped > 0) {
                " · " + result.duplicatesSkipped + " duplicates counted once"
            } else {
                ""
            } + ". Queue now holds " + repository.thumbnailQueueCount() +
            " — finished ones leave as they generate."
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

    if (confirmGenerateAll) {
        ConfirmDialog(
            title = stringResource(
                Res.string.settings_tools_thumb_generate_all_title
            ),
            message = stringResource(
                Res.string.settings_tools_thumb_generate_all_body,
                summary?.missingFiles ?: 0
            ),
            confirmLabel = stringResource(
                Res.string.settings_tools_thumb_generate_all_count,
                summary?.missingFiles ?: 0
            ),
            destructive = false,
            onConfirm = {
                confirmGenerateAll = false
                scope.launch {
                    val result = repository.generateAllThumbnails()
                    reportQueued(result)
                    reload()
                }
            },
            onDismiss = { confirmGenerateAll = false }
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
                    queuedResult,
                    visibleFolders.size.toString() + " of " + folders.size + " folders · " + files.size + " files shown"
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
                ToolUpButton { stack = stack.dropLast(1) }
            }
            Text(
                text = rootLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = if (stack.isEmpty()) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.primary
                },
                maxLines = 1,
                modifier = Modifier.clickable { stack = emptyList() }
            )
            stack.forEachIndexed { index, crumb ->
                Text(
                    text = "/ " + crumb.second,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (index == stack.lastIndex) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable {
                        stack = stack.take(index + 1)
                    }
                )
            }
            OutlinedButton(onClick = onViewQueue) {
                Text(stringResource(Res.string.settings_tools_thumb_view_queue))
            }
            // Scope is in the label, with the count (2.1.2: "I just
            // wanted to generate from that particular folder").
            OutlinedButton(onClick = { confirmGenerateAll = true }) {
                Text(
                    stringResource(
                        Res.string.settings_tools_thumb_generate_all_count,
                        summary?.missingFiles ?: 0
                    )
                )
            }
            OutlinedButton(onClick = {
                scope.launch {
                    val result = repository.generateFolderThumbnails(folderId)
                    reportQueued(result)
                    reload()
                }
            }) {
                Text(
                    stringResource(
                        Res.string.settings_tools_thumb_generate_folder_only
                    )
                )
            }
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
                managerSelectionBreakdown(
                    selectedTotal = selected.size,
                    selectedVisibleRows = files.count { it.fileId in selected },
                    selectedInsideFolders = selected.size -
                        files.count { it.fileId in selected }
                )?.let { breakdown ->
                    Text(
                        breakdown,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = {
                    scope.launch {
                        val result = repository.generateThumbnails(selected.toList())
                        reportQueued(result)
                        reload()
                    }
                }) {
                    Text(
                        stringResource(
                            Res.string.settings_tools_thumb_generate_selected_count,
                            selected.size
                        )
                    )
                }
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
                    val all = files.map { it.fileId }.toSet() +
                        folderTreeIds.values.flatten()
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
            val fileStart = (if (visibleFolders.isNotEmpty()) 1 + visibleFolders.size else 0) +
                (if (visibleFolders.isEmpty() && folders.isNotEmpty()) 1 else 0) +
                if (files.isEmpty()) 1 else 0
            val listState = rememberLazyListState()
            val listSelection = rememberListSelection(
                listState = listState,
                selected = selected,
                onChange = { next ->
                    selected = next
                    selectedFolders = folderTreeIds
                        .filterValues { it.isNotEmpty() && next.containsAll(it) }
                        .keys
                },
                idAt = { index -> files.getOrNull(index - fileStart)?.fileId },
                allIds = {
                    files.map { it.fileId }.toSet() + folderTreeIds.values.flatten()
                },
                bandItemAt = { index ->
                    visibleFolders.isNotEmpty() && index in 1..visibleFolders.size
                },
                idsAt = { index ->
                    visibleFolders.getOrNull(index - 1)
                        ?.let { folderTreeIds[it.id].orEmpty() }
                        ?: files.getOrNull(index - fileStart)
                            ?.let { setOf(it.fileId) }
                        ?: emptySet()
                }
            )
            val keyboard = rememberKeyboardCollection(listState) {
                files.getOrNull(it - fileStart) != null
            }
            AutoLoadMore(listState, files.size >= pageLimit) {
                pageLimit += TOOL_PAGE_SIZE
            }
            DesktopVerticalScrollContainer(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
                    .middleMouseAutoscroll(listState)
                    .keyboardCollection(
                        keyboard,
                        fileStart + files.size + 2,
                        listSelection.shortcuts()
                    )
                    .then(listSelection.bandModifier)
            ) {
                if (visibleFolders.isNotEmpty()) {
                    item {
                        SettingsSectionTitle(stringResource(Res.string.settings_tools_folders))
                    }
                    items(visibleFolders, key = { "folder-" + it.id }) { folder ->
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
                        Column {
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
                                checked = folder.id in selectedFolders ||
                                    folderTreeIds[folder.id]
                                        ?.takeIf { it.isNotEmpty() }
                                        ?.let { selected.containsAll(it) } == true,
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
                            if (folder.missingFiles > 0) {
                                TextButton(onClick = {
                                    scope.launch {
                                        val result = repository
                                            .generateFolderThumbnails(folder.id)
                                        reportQueued(result)
                                        reload()
                                    }
                                }) {
                                    Text(
                                        stringResource(
                                            Res.string
                                                .settings_tools_thumb_generate_folder_row,
                                            folder.missingFiles
                                        )
                                    )
                                }
                            }
                            ToolSizeText(folder.totalBytes, label = "Thumbnails")
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
                if (visibleFolders.isEmpty() && folders.isNotEmpty()) {
                    item {
                        ToolEmpty(
                            "No folders match this filter — " +
                                "pick All to see every folder."
                        )
                    }
                }
                if (files.isEmpty()) {
                    item { ToolEmpty(stringResource(Res.string.settings_tools_thumb_empty)) }
                }
                itemsIndexed(files, key = { _, file -> file.fileId }) { index, file ->
                    Column {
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
                                    reportQueued(result)
                                    reload()
                                }
                            }) {
                                Text(stringResource(Res.string.settings_tools_thumb_generate))
                            }
                        }
                        ToolSizeText(file.fileSizeBytes)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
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
    var trueFailedCount by remember { mutableStateOf(0) }
    var pausedAll by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf("OLDEST_FIRST") }
    var query by remember { mutableStateOf("") }
    var stateFilter by remember { mutableStateOf("ALL") }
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
            trueFailedCount = repository.thumbnailQueueFailedFileIds().size
            pausedAll = repository.thumbnailQueuePaused()
            queueItems = repository.thumbnailQueue(0, requestLimit, requestSort)
            loading = false
        }
    }

    LaunchedEffect(sort, pageLimit) { reload() }

    // B8: the queue screen used to load once and sit static while
    // generation ran behind it. It now re-reads every second, so
    // rows leave as they finish and the counts move.
    LaunchedEffect(sort, pageLimit) {
        while (true) {
            delay(1_000)
            reload()
        }
    }
    val progress by ThumbnailQueueProgress.state.collectAsStateWithLifecycle()
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            nowMs = System.currentTimeMillis()
        }
    }

    // Wholeness: the queue gets the same search + filter every
    // other manager has. They act on the loaded rows; the header
    // says how many are shown out of the true queue total.
    val visibleQueueItems = remember(queueItems, query, stateFilter, progress.currentFileId) {
        queueItems.filter { item ->
            (query.isBlank() ||
                item.name.contains(query, ignoreCase = true) ||
                item.folderPath.contains(query, ignoreCase = true)) &&
                when (stateFilter) {
                    "FAILED" -> item.isFailed
                    "PAUSED" -> item.isPaused
                    "WAITING" -> !item.isFailed && !item.isPaused &&
                        item.fileId != progress.currentFileId
                    else -> true
                }
        }
    }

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
        // Live truth (B8): what is generating now, how many finished
        // this session, how many are left, and the measured rate.
        // The old bar showed page-size/total and never moved.
        val currentItem = queueItems.firstOrNull { it.fileId == progress.currentFileId }
        val pausedCount = queueItems.count { it.isPaused }
        ToolSummaryLine(
            listOfNotNull(
                total.toString() + " left in queue",
                if (progress.sessionDone > 0 || progress.sessionFailed > 0) {
                    progress.sessionDone.toString() + " done this session" +
                        if (progress.sessionFailed > 0) {
                            " · " + progress.sessionFailed + " failed"
                        } else {
                            ""
                        }
                } else {
                    null
                },
                when {
                    pausedAll -> "Queue is paused — Resume to continue"
                    progress.currentFileId != null ->
                        "Generating now: " + (currentItem?.name ?: "one file")
                    total > 0 -> "Waiting to generate"
                    else -> "Nothing queued"
                },
                progress.perMinute(nowMs)?.let { rate ->
                    "about " + rate.toInt().coerceAtLeast(1) + " per minute"
                },
                if (trueFailedCount > 0) {
                    trueFailedCount.toString() + " failed in the whole queue"
                } else {
                    null
                },
                if (pausedCount > 0) pausedCount.toString() + " paused (shown)" else null,
                queueItems.size.toString() + " shown"
            ).joinToString(" · ")
        )
        val sessionTotal = progress.sessionDone + progress.sessionFailed + total
        if (sessionTotal > 0 && (progress.sessionDone > 0 || progress.running)) {
            LinearProgressIndicator(
                progress = {
                    ((progress.sessionDone + progress.sessionFailed).toFloat() /
                        sessionTotal).coerceIn(0f, 1f)
                },
                drawStopIndicator = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        ToolSearchField(query, { query = it }, "Search queue by name or folder")
        ToolActionRow {
            listOf(
                "ALL" to "All",
                "WAITING" to "Waiting",
                "FAILED" to "Failed",
                "PAUSED" to "Paused"
            ).forEach { (value, label) ->
                FilterChip(
                    selected = stateFilter == value,
                    onClick = { stateFilter = value },
                    label = { Text(label) }
                )
            }
            Text(
                visibleQueueItems.size.toString() + " of " + queueItems.size +
                    " loaded rows match",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
            // Two-way door for failed jobs: retry them, or clear
            // them out of the queue without cancelling everything.
            OutlinedButton(onClick = {
                scope.launch {
                    val failed = repository.thumbnailQueueFailedFileIds()
                    if (failed.isNotEmpty()) {
                        repository.cancelThumbnailJobs(failed)
                        selected = selected - failed.toSet()
                    }
                    reload()
                }
            }) { Text("Clear failed") }
            OutlinedButton(onClick = { confirmCancelAll = true }) {
                Text(stringResource(Res.string.settings_tools_queue_cancel_all))
            }
        }
        // One row that swaps in place: the list never jumps when a
        // selection appears.
        ToolActionRow {
            if (selected.isNotEmpty()) {
                Text(
                    stringResource(Res.string.settings_tools_selected_count, selected.size) +
                        " · " + Formatters.bytes(
                            queueItems.filter { it.fileId in selected }
                                .sumOf { it.fileSizeBytes }
                        ) + " of source files shown",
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
                    val all = visibleQueueItems.map { it.fileId }.toSet()
                    selected = invertSelection(selected.intersect(all), all)
                }) {
                    Text(stringResource(Res.string.files_invert_selection))
                }
                TextButton(onClick = { selected = emptySet() }) {
                    Text(stringResource(Res.string.common_clear_selection))
                }
            } else {
                OutlinedButton(onClick = {
                    selected = selected + visibleQueueItems.map { it.fileId }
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
        } else if (visibleQueueItems.isEmpty()) {
            ToolEmpty(
                if (queueItems.isEmpty()) {
                    stringResource(Res.string.settings_tools_queue_empty)
                } else {
                    "No queued rows match — clear the search or pick All."
                }
            )
        } else {
            val listState = rememberLazyListState()
            val listSelection = rememberListSelection(
                listState = listState,
                selected = selected,
                onChange = { selected = it },
                idAt = { index -> visibleQueueItems.getOrNull(index)?.fileId },
                allIds = { visibleQueueItems.map { it.fileId }.toSet() }
            )
            val keyboard = rememberKeyboardCollection(listState)
            AutoLoadMore(listState, queueItems.size >= pageLimit) {
                pageLimit += TOOL_PAGE_SIZE
            }
            DesktopVerticalScrollContainer(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
                    .middleMouseAutoscroll(listState)
                    .keyboardCollection(
                        keyboard,
                        visibleQueueItems.size + 2,
                        listSelection.shortcuts()
                    )
                    .then(listSelection.bandModifier)
            ) {
                itemsIndexed(visibleQueueItems, key = { _, item -> item.fileId }) { index, item ->
                    Column {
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
                                listOfNotNull(
                                    queueRowState(item, progress.currentFileId, nowMs),
                                    // The folder this file lives in,
                                    // named as-is (a folder really can
                                    // be called %NEW%).
                                    queueFolderLabel(item.folderPath),
                                    queueAttemptsLabel(item.attempts),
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
                        ToolSizeText(item.fileSizeBytes)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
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
}
