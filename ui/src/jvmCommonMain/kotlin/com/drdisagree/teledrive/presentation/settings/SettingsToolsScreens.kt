package com.drdisagree.teledrive.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.repository.CacheEntryUsage
import com.drdisagree.teledrive.domain.repository.CacheFolderUsage
import com.drdisagree.teledrive.domain.repository.CacheManagerSummary
import com.drdisagree.teledrive.domain.repository.CacheRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.StorageExplorerRepository
import com.drdisagree.teledrive.domain.repository.StorageExplorerSnapshot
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
import com.drdisagree.teledrive.presentation.platform.LocalFileOpener
import com.drdisagree.teledrive.presentation.platform.LocalFileRevealer
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_clear
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_drive_root
import com.drdisagree.teledrive.resources.common_free_space
import com.drdisagree.teledrive.resources.common_open
import com.drdisagree.teledrive.resources.common_refresh
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.settings_tools_cache_all
import com.drdisagree.teledrive.resources.settings_tools_cache_breakdown
import com.drdisagree.teledrive.resources.settings_tools_cache_empty
import com.drdisagree.teledrive.resources.settings_tools_cache_entries
import com.drdisagree.teledrive.resources.settings_tools_cache_preview
import com.drdisagree.teledrive.resources.settings_tools_cache_stream
import com.drdisagree.teledrive.resources.settings_tools_cache_temp
import com.drdisagree.teledrive.resources.settings_tools_cache_thumbnail
import com.drdisagree.teledrive.resources.settings_tools_cache_total
import com.drdisagree.teledrive.resources.settings_tools_cache_untracked
import com.drdisagree.teledrive.resources.settings_tools_clear_all_cache
import com.drdisagree.teledrive.resources.settings_tools_clear_all_cache_message
import com.drdisagree.teledrive.resources.settings_tools_clear_all_cache_title
import com.drdisagree.teledrive.resources.settings_tools_clear_other_cache
import com.drdisagree.teledrive.resources.settings_tools_clear_other_cache_message
import com.drdisagree.teledrive.resources.settings_tools_clear_other_cache_title
import com.drdisagree.teledrive.resources.settings_tools_clear_telegram_cache
import com.drdisagree.teledrive.resources.settings_tools_clear_telegram_cache_message
import com.drdisagree.teledrive.resources.settings_tools_clear_telegram_cache_title
import com.drdisagree.teledrive.resources.settings_tools_clear_thumbnails
import com.drdisagree.teledrive.resources.settings_tools_copy_path
import com.drdisagree.teledrive.resources.settings_tools_delete_selected
import com.drdisagree.teledrive.resources.settings_tools_delete_selected_message
import com.drdisagree.teledrive.resources.settings_tools_delete_selected_title
import com.drdisagree.teledrive.resources.settings_tools_entry_count
import com.drdisagree.teledrive.resources.settings_tools_folders
import com.drdisagree.teledrive.resources.settings_tools_free_selected
import com.drdisagree.teledrive.resources.settings_tools_free_selected_message
import com.drdisagree.teledrive.resources.settings_tools_free_selected_title
import com.drdisagree.teledrive.resources.settings_tools_load_more
import com.drdisagree.teledrive.resources.settings_tools_local_empty
import com.drdisagree.teledrive.resources.settings_tools_local_missing
import com.drdisagree.teledrive.resources.settings_tools_local_on_disk
import com.drdisagree.teledrive.resources.settings_tools_local_total
import com.drdisagree.teledrive.resources.settings_tools_modified
import com.drdisagree.teledrive.resources.settings_tools_remove_selected
import com.drdisagree.teledrive.resources.settings_tools_remove_selected_cache_message
import com.drdisagree.teledrive.resources.settings_tools_remove_selected_cache_title
import com.drdisagree.teledrive.resources.settings_tools_reveal_copy
import com.drdisagree.teledrive.resources.settings_tools_search_cache
import com.drdisagree.teledrive.resources.settings_tools_search_local
import com.drdisagree.teledrive.resources.settings_tools_search_storage
import com.drdisagree.teledrive.resources.settings_tools_select_matching
import com.drdisagree.teledrive.resources.settings_tools_select_visible
import com.drdisagree.teledrive.resources.settings_tools_selected_count
import com.drdisagree.teledrive.resources.files_invert_selection
import com.drdisagree.teledrive.resources.settings_tools_sort
import com.drdisagree.teledrive.resources.settings_tools_sort_largest
import com.drdisagree.teledrive.resources.settings_tools_sort_name_asc
import com.drdisagree.teledrive.resources.settings_tools_sort_name_desc
import com.drdisagree.teledrive.resources.settings_tools_sort_newest
import com.drdisagree.teledrive.resources.settings_tools_sort_oldest
import com.drdisagree.teledrive.resources.settings_tools_sort_smallest
import com.drdisagree.teledrive.resources.settings_tools_storage_empty
import com.drdisagree.teledrive.resources.settings_tools_storage_filter_all
import com.drdisagree.teledrive.resources.settings_tools_storage_filter_cache
import com.drdisagree.teledrive.resources.settings_tools_storage_filter_deletable
import com.drdisagree.teledrive.resources.settings_tools_storage_items
import com.drdisagree.teledrive.resources.settings_tools_storage_locations
import com.drdisagree.teledrive.resources.settings_tools_storage_total
import com.drdisagree.teledrive.resources.settings_tools_storage_explainer
import com.drdisagree.teledrive.resources.settings_tools_local_explainer
import com.drdisagree.teledrive.resources.settings_tools_all_files
import com.drdisagree.teledrive.resources.settings_tools_protected
import com.drdisagree.teledrive.resources.settings_tools_contains_below
import com.drdisagree.teledrive.resources.settings_tools_showing_of
import com.drdisagree.teledrive.resources.settings_tools_up
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

/**
 * Settings tools restored for parity (items 34-36): cache manager,
 * Storage Explorer and the local-copy inventory. They render inside
 * the v2 settings section shell, full height, because their lists
 * cannot live in the section screen's scrolling column.
 */

internal const val TOOL_PAGE_SIZE = 100

@Composable
internal fun ToolSummaryLine(text: String) {
    // One slim line, never a stack of summary rows eating the list
    // (field test 2.1.0 #6: manager headers took too much space and
    // squeezed the folders). Callers join their facts with " · ".
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp)
    )
}

@Composable
internal fun ToolSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String
) {
    // B3: height(48) with the padding inside it left 44dp for a
    // field whose own content padding needs 56 — placeholder and
    // typed text were vertically clipped in every manager. Padding
    // goes outside; the field itself keeps its full height.
    com.drdisagree.teledrive.presentation.components.AppSearchField(
        value = value,
        onValueChange = onValueChange,
        placeholder = label,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    )
}

/**
 * A manager row's size, kept off the screen edge (B6/B7: sizes sat
 * pinned to the far corner, partly clipped by the scrollbar).
 */
@Composable
internal fun ToolSizeText(bytes: Long, label: String? = null) {
    Text(
        if (label == null) Formatters.bytes(bytes)
        else label + " " + Formatters.bytes(bytes),
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp)
    )
}

@Composable
internal fun ToolActionRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

@Composable
internal fun ToolSortButton(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                stringResource(
                    Res.string.settings_tools_sort,
                    options.firstOrNull { it.first == selected }?.second ?: selected
                )
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}

@Composable
internal fun ToolLoading() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}

@Composable
internal fun ToolEmpty(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
    )
}

/**
 * Loads the next page as the list nears its end (2.1.2: banding
 * deep into a manager hit the 100-row page wall and selected
 * nothing past it; only a Load more button existed). The button
 * stays as a fallback.
 */
@Composable
internal fun AutoLoadMore(
    listState: androidx.compose.foundation.lazy.LazyListState,
    enabled: Boolean,
    onLoadMore: () -> Unit
) {
    LaunchedEffect(listState, enabled) {
        if (!enabled) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= info.totalItemsCount - 12
        }.collect { nearEnd -> if (nearEnd) onLoadMore() }
    }
}

/** Up, as an arrow icon with its word (2.1.2: "make it an icon"). */
@Composable
internal fun ToolUpButton(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick) {
        Icon(
            Icons.Filled.KeyboardArrowUp,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(stringResource(Res.string.settings_tools_up))
    }
}

// ---------------------------------------------------------------------
// Cache manager (item 34)
// ---------------------------------------------------------------------

@Composable
fun CacheManagerSection() {
    val repository = koinInject<CacheRepository>()
    val settingsRepository =
        koinInject<com.drdisagree.teledrive.domain.repository.SettingsRepository>()
    val scope = rememberCoroutineScope()
    var summary by remember { mutableStateOf<CacheManagerSummary?>(null) }
    var folders by remember { mutableStateOf<List<CacheFolderUsage>>(emptyList()) }
    var entries by remember { mutableStateOf<List<CacheEntryUsage>>(emptyList()) }
    var stack by remember { mutableStateOf<List<Pair<String?, String>>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("ALL") }
    var sort by remember { mutableStateOf("LARGEST") }
    var pageLimit by remember { mutableStateOf(TOOL_PAGE_SIZE) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedFolders by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var confirmClearOther by remember { mutableStateOf(false) }
    var confirmClearThumbnails by remember { mutableStateOf(false) }
    val folderId = stack.lastOrNull()?.first
    val rootLabel = stringResource(Res.string.common_drive_root)

    // Capture the request and cancel the previous one: chip/sort
    // changes fired overlapping reloads and a slow earlier result
    // could land after a newer one, showing the wrong filter/sort
    // ("none of these works", field test 2.1.0 #6).
    var reloadJob by remember { mutableStateOf<Job?>(null) }
    fun reload() {
        val requestFolderId = folderId
        val requestQuery = query
        val requestType = typeFilter
        val requestSort = sort
        val requestLimit = pageLimit
        reloadJob?.cancel()
        reloadJob = scope.launch {
            loading = true
            summary = repository.cacheManagerSummary()
            folders = if (requestQuery.isBlank()) {
                repository.cacheFolders(requestFolderId, requestSort, requestType)
            } else {
                emptyList()
            }
            entries = repository.cacheEntries(
                folderId = requestFolderId,
                offset = 0,
                limit = requestLimit,
                typeFilter = requestType,
                searchQuery = requestQuery,
                sortOrder = requestSort
            )
            loading = false
        }
    }

    // pc2116: opening the cache page runs maintenance + limit
    // enforcement (deferred honestly while transfers run).
    LaunchedEffect(Unit) {
        runCatching {
            val prefs = settingsRepository.preferences.first()
            repository.onFreeUpSpaceOpened(
                prefs.maxCacheSizeMb.toLong() * 1024 * 1024
            )
        }
        reload()
    }
    LaunchedEffect(folderId, query, typeFilter, sort, pageLimit) { reload() }

    // B5: a band over a folder row must select what its checkbox
    // selects. The tree paths are loaded ahead so the band can
    // resolve a folder row to its entries synchronously.
    var folderTreePaths by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    LaunchedEffect(folders, typeFilter, query) {
        folderTreePaths = folders.associate { folder ->
            folder.id to repository.cacheEntryPathsInFolderTree(
                folder.id, typeFilter, query
            ).toSet()
        }
    }

    if (confirmRemove) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_remove_selected_cache_title),
            message = stringResource(Res.string.settings_tools_remove_selected_cache_message),
            confirmLabel = stringResource(Res.string.settings_tools_remove_selected),
            destructive = true,
            onConfirm = {
                confirmRemove = false
                scope.launch {
                    repository.removeCacheEntries(selected.toList())
                    selected = emptySet()
                    selectedFolders = emptySet()
                    reload()
                }
            },
            onDismiss = { confirmRemove = false }
        )
    }
    if (confirmClearAll) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_clear_all_cache_title),
            message = stringResource(Res.string.settings_tools_clear_all_cache_message),
            confirmLabel = stringResource(Res.string.common_clear),
            destructive = true,
            onConfirm = {
                confirmClearAll = false
                scope.launch {
                    repository.clearAll()
                    selected = emptySet()
                    selectedFolders = emptySet()
                    reload()
                }
            },
            onDismiss = { confirmClearAll = false }
        )
    }
    if (confirmClearOther) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_clear_other_cache_title),
            message = stringResource(Res.string.settings_tools_clear_other_cache_message),
            confirmLabel = stringResource(Res.string.common_clear),
            destructive = true,
            onConfirm = {
                confirmClearOther = false
                scope.launch {
                    val result = repository.clearUntrackedCache()
                    result.skippedReason?.let { /* kept while transfers run */ }
                    reload()
                }
            },
            onDismiss = { confirmClearOther = false }
        )
    }
    if (confirmClearThumbnails) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_clear_thumbnails),
            message = stringResource(Res.string.settings_tools_remove_selected_cache_message),
            confirmLabel = stringResource(Res.string.common_clear),
            destructive = true,
            onConfirm = {
                confirmClearThumbnails = false
                scope.launch {
                    repository.clearThumbnails()
                    reload()
                }
            },
            onDismiss = { confirmClearThumbnails = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Slim header (#6): one summary line with the shown counts so
        // a chip's effect is visible, search, chips+sort, then one
        // actions row that swaps to selection actions in place —
        // the list never jumps when a selection appears mid-band.
        // pc2116 honest measuring: no summary yet = measuring,
        // never a zero/small number as fact.
        if (summary == null) {
            ToolSummaryLine("Measuring storage…")
        }
        summary?.let { current ->
            ToolSummaryLine(
                listOfNotNull(
                    "${Formatters.bytes(current.totalOnComputerBytes)} on this computer",
                    "${Formatters.bytes(current.clearableCacheBytes)} cache you can clear " +
                        "(${Formatters.bytes(current.totalBytes)} piles + " +
                        "${Formatters.bytes(current.otherCacheBytes)} other cache)",
                    stringResource(
                        Res.string.settings_tools_cache_breakdown,
                        Formatters.bytes(current.previewBytes),
                        Formatters.bytes(current.streamBytes),
                        Formatters.bytes(current.tempBytes),
                        Formatters.bytes(current.thumbnailBytes)
                    ),
                    "Downloaded ${Formatters.bytes(current.downloadedAllocatedBytes)} on disk " +
                        "(${Formatters.bytes(current.downloadedLogicalBytes)} counting " +
                        "unfinished downloads at full size)",
                    if (current.localCopiesBytes > 0) {
                        "Local copies ${Formatters.bytes(current.localCopiesBytes)}"
                    } else {
                        null
                    },
                    if (current.strandedLocalCopyCount > 0) {
                        "${current.strandedLocalCopyCount} local copies " +
                            "(${Formatters.bytes(current.strandedLocalCopyBytes)}) " +
                            "finished uploading or sat over a week — listed in " +
                            "Local copies; nothing is deleted on its own"
                    } else {
                        null
                    },
                    if (current.unfinishedTransfers > 0) {
                        "Limit enforcement is waiting for " +
                            "${current.unfinishedTransfers} unfinished transfer(s)"
                    } else {
                        null
                    },
                    if (current.partial) {
                        "Partial count — part could not be read"
                    } else {
                        null
                    },
                    "Windows has no per-app storage count to cross-check against",
                    folders.size.toString() + " folders · " +
                        entries.size + " entries shown"
                ).joinToString(" · ")
            )
        }
        ToolSearchField(query, { query = it }, stringResource(Res.string.settings_tools_search_cache))
        ToolActionRow {
            listOf(
                "ALL" to stringResource(Res.string.settings_tools_cache_all),
                "PREVIEW" to stringResource(Res.string.settings_tools_cache_preview),
                "STREAM" to stringResource(Res.string.settings_tools_cache_stream),
                "TEMP" to stringResource(Res.string.settings_tools_cache_temp),
                "THUMBNAIL" to stringResource(Res.string.settings_tools_cache_thumbnail)
            ).forEach { (value, label) ->
                FilterChip(
                    selected = typeFilter == value,
                    onClick = { typeFilter = value },
                    label = { Text(label) }
                )
            }
            ToolSortButton(
                options = listOf(
                    "LARGEST" to stringResource(Res.string.settings_tools_sort_largest),
                    "SMALLEST" to stringResource(Res.string.settings_tools_sort_smallest),
                    "NEWEST" to stringResource(Res.string.settings_tools_sort_newest),
                    "OLDEST" to stringResource(Res.string.settings_tools_sort_oldest),
                    "NAME_ASC" to stringResource(Res.string.settings_tools_sort_name_asc),
                    "NAME_DESC" to stringResource(Res.string.settings_tools_sort_name_desc)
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
        }
        ToolActionRow {
            if (stack.isNotEmpty()) {
                ToolUpButton { stack = stack.dropLast(1) }
            }
            // Breadcrumb crumbs jump straight to that level; Back
            // and Up go exactly one level.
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
            if (selected.isNotEmpty()) {
                Text(
                    stringResource(Res.string.settings_tools_selected_count, selected.size),
                    style = MaterialTheme.typography.bodyMedium
                )
                managerSelectionBreakdown(
                    selectedTotal = selected.size,
                    selectedVisibleRows = entries.count { it.path in selected },
                    selectedInsideFolders = selected.size -
                        entries.count { it.path in selected }
                )?.let { breakdown ->
                    Text(
                        breakdown,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = { confirmRemove = true }) {
                    Text(stringResource(Res.string.settings_tools_remove_selected))
                }
                TextButton(onClick = {
                    val all = entries.map { it.path }.toSet() +
                        folderTreePaths.values.flatten()
                    selected = invertSelection(selected.intersect(all), all)
                    selectedFolders = emptySet()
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
                    selected = selected + entries.map { it.path }
                }) { Text(stringResource(Res.string.settings_tools_select_visible)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        selected = selected + repository.cacheEntryPathsMatching(
                            folderId, typeFilter, query
                        )
                    }
                }) { Text(stringResource(Res.string.settings_tools_select_matching)) }
                OutlinedButton(onClick = { confirmClearThumbnails = true }) {
                    Text(stringResource(Res.string.settings_tools_clear_thumbnails))
                }
                OutlinedButton(onClick = { confirmClearOther = true }) {
                    Text(stringResource(Res.string.settings_tools_clear_other_cache))
                }
                OutlinedButton(onClick = { confirmClearAll = true }) {
                    Text(stringResource(Res.string.settings_tools_clear_all_cache))
                }
            }
        }
        if (loading && entries.isEmpty() && folders.isEmpty()) {
            ToolLoading()
        } else {
            val entryStart = (if (folders.isNotEmpty()) 1 + folders.size else 0) + 1 +
                if (entries.isEmpty()) 1 else 0
            val listState = rememberLazyListState()
            val listSelection = rememberListSelection(
                listState = listState,
                selected = selected,
                onChange = { next ->
                    selected = next
                    // Band and checkboxes must agree (2.1.2: 195
                    // selected, no folder ticked).
                    selectedFolders = folderTreePaths
                        .filterValues { it.isNotEmpty() && next.containsAll(it) }
                        .keys
                },
                idAt = { index -> entries.getOrNull(index - entryStart)?.path },
                allIds = {
                    entries.map { it.path }.toSet() +
                        folderTreePaths.values.flatten()
                },
                bandItemAt = { index ->
                    folders.isNotEmpty() && index in 1..folders.size
                },
                idsAt = { index ->
                    folders.getOrNull(index - 1)?.let { folderTreePaths[it.id] }
                        ?: entries.getOrNull(index - entryStart)
                            ?.let { setOf(it.path) }
                        ?: emptySet()
                }
            )
            val keyboard = rememberKeyboardCollection(listState) {
                entries.getOrNull(it - entryStart) != null
            }
            AutoLoadMore(listState, entries.size >= pageLimit) {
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
                        entryStart + entries.size + 2,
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
                                val paths = repository.cacheEntryPathsInFolderTree(
                                    folder.id, typeFilter, query
                                )
                                if (checked) {
                                    selectedFolders = selectedFolders + folder.id
                                    selected = selected + paths
                                } else {
                                    selectedFolders = selectedFolders - folder.id
                                    selected = selected - paths.toSet()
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
                            // Folder rows are selectable (#24): checking one
                            // selects every matching entry in its tree;
                            // unchecking removes exactly those again.
                            Checkbox(
                                checked = folder.id in selectedFolders ||
                                    folderTreePaths[folder.id]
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
                                        Res.string.settings_tools_entry_count,
                                        folder.entryCount
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ToolSizeText(folder.totalBytes)
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
                item {
                    SettingsSectionTitle(
                        stringResource(Res.string.settings_tools_cache_entries)
                    )
                }
                if (entries.isEmpty()) {
                    item {
                        ToolEmpty(stringResource(Res.string.settings_tools_cache_empty))
                    }
                }
                itemsIndexed(entries, key = { _, entry -> entry.path }) { index, entry ->
                    Column {
                    Row(
                        modifier = Modifier
                            .keyboardCollectionItem(keyboard, entryStart + index)
                            .then(listSelection.rowModifier(entryStart + index))
                            .fillMaxWidth()
                            .clickable {
                                selected = if (entry.path in selected) {
                                    selected - entry.path
                                } else {
                                    selected + entry.path
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = entry.path in selected,
                            onCheckedChange = { checked ->
                                selected = if (checked) {
                                    selected + entry.path
                                } else {
                                    selected - entry.path
                                }
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                entry.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                listOf(entry.type, entry.folderPath)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ToolSizeText(entry.sizeBytes)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
                if (entries.size >= pageLimit) {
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
// Storage Explorer (item 35)
// ---------------------------------------------------------------------

@Composable
fun StorageExplorerSection() {
    val repository = koinInject<StorageExplorerRepository>()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var snapshot by remember { mutableStateOf<StorageExplorerSnapshot?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var sort by remember { mutableStateOf("LARGEST") }
    var rootId by remember { mutableStateOf<String?>(null) }
    var storageLimit by remember { mutableStateOf(500) }
    // Real navigation (#24): a stack of directory paths inside the chosen
    // root; empty = the locations overview. Clicking a location or a
    // folder walks in, Up walks back out, files open.
    var pathStack by remember { mutableStateOf<List<String>>(emptyList()) }
    val opener = LocalFileOpener.current
    val revealer = LocalFileRevealer.current
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmTelegram by remember { mutableStateOf(false) }
    var infoPath by remember { mutableStateOf<String?>(null) }
    val progress by repository.scanProgress.collectAsStateWithLifecycle()

    var reloadJob by remember { mutableStateOf<Job?>(null) }
    fun reload() {
        reloadJob?.cancel()
        reloadJob = scope.launch {
            loading = true
            snapshot = repository.scan()
            loading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_delete_selected_title),
            message = stringResource(Res.string.settings_tools_delete_selected_message),
            confirmLabel = stringResource(Res.string.settings_tools_delete_selected),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    repository.delete(selected.toList())
                    selected = emptySet()
                    reload()
                }
            },
            onDismiss = { confirmDelete = false }
        )
    }
    if (confirmTelegram) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_clear_telegram_cache_title),
            message = stringResource(Res.string.settings_tools_clear_telegram_cache_message),
            confirmLabel = stringResource(Res.string.common_clear),
            destructive = true,
            onConfirm = {
                confirmTelegram = false
                scope.launch {
                    repository.clearTelegramDownloads()
                    reload()
                }
            },
            onDismiss = { confirmTelegram = false }
        )
    }
    infoPath?.let { path ->
        AlertDialog(
            onDismissRequest = { infoPath = null },
            title = { Text(File(path).name) },
            text = { Text(path) },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(path))
                    infoPath = null
                }) { Text(stringResource(Res.string.settings_tools_copy_path)) }
            },
            dismissButton = {
                TextButton(onClick = { infoPath = null }) {
                    Text(stringResource(Res.string.common_cancel))
                }
            }
        )
    }

    val current = snapshot
    val currentPath = pathStack.lastOrNull()
    // B4: Locations respond to the same chips/sort/search as Items.
    // Before, only the items below the fold changed and the list on
    // screen stayed identical — "just for show".
    val visibleRoots = remember(current, query, filter, sort) {
        storageRootsVisible(current?.roots.orEmpty(), filter, sort, query)
    }
    val visiblePage = remember(
        current, query, filter, sort, rootId, currentPath, storageLimit
    ) {
        storageEntriesVisible(
            current?.entries.orEmpty(), rootId, currentPath, filter, sort,
            query, storageLimit
        )
    }
    val visibleEntries = visiblePage.first
    val matchingEntries = visiblePage.second
    // What a band (or checkbox) over a location row selects: every
    // deletable item the scan found under that location.
    val rootDeletablePaths = remember(current) {
        current?.entries.orEmpty()
            .filter { it.canDelete }
            .groupBy { it.rootId }
            .mapValues { (_, rows) -> rows.map { it.path }.toSet() }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        current?.let {
            ToolSummaryLine(
                (listOf(
                    stringResource(
                        Res.string.settings_tools_storage_total,
                        Formatters.bytes(it.totalBytes)
                    ),
                    visibleRoots.size.toString() + " of " +
                        it.roots.size + " locations · " +
                        visibleEntries.size + " of " + matchingEntries +
                        " items shown",
                    // pc2116: stale scan labelled with its time
                    // while rescanning, never as current fact.
                    if (loading) {
                        "Showing the last scan (" +
                            Formatters.dateTime(it.scannedAt) +
                            ") — rescanning now…"
                    } else {
                        "Scanned " + Formatters.dateTime(it.scannedAt)
                    }
                ) + it.warnings + listOfNotNull(progress)).joinToString(" · ")
            )
        }
        Text(
            text = stringResource(Res.string.settings_tools_storage_explainer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
        )
        ToolSearchField(
            query,
            { query = it },
            stringResource(Res.string.settings_tools_search_storage)
        )
        ToolActionRow {
            listOf(
                "ALL" to stringResource(Res.string.settings_tools_all_files),
                "CACHE" to stringResource(Res.string.settings_tools_storage_filter_cache),
                "DELETABLE" to stringResource(Res.string.settings_tools_storage_filter_deletable)
            ).forEach { (value, label) ->
                FilterChip(
                    selected = filter == value,
                    onClick = { filter = value },
                    label = { Text(label) }
                )
            }
            ToolSortButton(
                options = listOf(
                    "LARGEST" to stringResource(Res.string.settings_tools_sort_largest),
                    "SMALLEST" to stringResource(Res.string.settings_tools_sort_smallest),
                    "NEWEST" to stringResource(Res.string.settings_tools_sort_newest),
                    "OLDEST" to stringResource(Res.string.settings_tools_sort_oldest),
                    "NAME_ASC" to stringResource(Res.string.settings_tools_sort_name_asc),
                    "NAME_DESC" to stringResource(Res.string.settings_tools_sort_name_desc)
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
        }
        ToolActionRow {
            if (selected.isNotEmpty()) {
                val selectedBytes = current?.entries.orEmpty()
                    .filter { !it.isDirectory && it.path in selected }
                    .distinctBy { it.path }
                    .sumOf { it.sizeBytes }
                Text(
                    stringResource(Res.string.settings_tools_selected_count, selected.size) +
                        " · " + Formatters.bytes(selectedBytes) + " in selected files",
                    style = MaterialTheme.typography.bodyMedium
                )
                managerSelectionBreakdown(
                    selectedTotal = selected.size,
                    selectedVisibleRows = visibleEntries.count {
                        it.canDelete && it.path in selected
                    },
                    selectedInsideFolders = selected.size - visibleEntries.count {
                        it.canDelete && it.path in selected
                    }
                )?.let { breakdown ->
                    Text(
                        breakdown,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(Res.string.settings_tools_delete_selected))
                }
                TextButton(onClick = {
                    val all = visibleEntries.filter { it.canDelete }.map { it.path }.toSet() +
                        visibleRoots.flatMap { rootDeletablePaths[it.id].orEmpty() }
                    selected = invertSelection(selected.intersect(all), all)
                }) {
                    Text(stringResource(Res.string.files_invert_selection))
                }
                TextButton(onClick = { selected = emptySet() }) {
                    Text(stringResource(Res.string.common_clear_selection))
                }
            } else {
            OutlinedButton(onClick = {
                selected = selected +
                    visibleEntries.filter { it.canDelete }.map { it.path } +
                    visibleRoots.flatMap { rootDeletablePaths[it.id].orEmpty() }
            }) { Text(stringResource(Res.string.settings_tools_select_visible)) }
            OutlinedButton(onClick = { confirmTelegram = true }) {
                Text(stringResource(Res.string.settings_tools_clear_telegram_cache))
            }
            }
        }
        if (currentPath != null) {
            ToolActionRow {
                ToolUpButton {
                    // One level up, computed before assigning:
                    // reading pathStack after the assignment saw
                    // the old stack and cleared the root wrongly.
                    val newStack = pathStack.dropLast(1)
                    pathStack = newStack
                    if (newStack.isEmpty()) rootId = null
                }
                pathStack.forEachIndexed { index, segment ->
                    Text(
                        text = (if (index == 0) "" else "/ ") +
                            File(segment).name.ifBlank { segment },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (index == pathStack.lastIndex) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            pathStack = pathStack.take(index + 1)
                        }
                    )
                }
            }
        }
        if (loading && current == null) {
            ToolLoading()
        } else {
            val entryStart = 1 + visibleRoots.size +
                (if (visibleRoots.isEmpty()) 1 else 0) + 1 +
                if (visibleEntries.isEmpty()) 1 else 0
            val listState = rememberLazyListState()
            val listSelection = rememberListSelection(
                listState = listState,
                selected = selected,
                onChange = { selected = it },
                idAt = { index ->
                    visibleEntries.getOrNull(index - entryStart)
                        ?.takeIf { it.canDelete }?.path
                },
                allIds = {
                    visibleEntries.filter { it.canDelete }.map { it.path }.toSet() +
                        visibleRoots.flatMap { rootDeletablePaths[it.id].orEmpty() }
                },
                bandItemAt = { index -> index in 1..visibleRoots.size },
                idsAt = { index ->
                    visibleRoots.getOrNull(index - 1)
                        ?.let { rootDeletablePaths[it.id].orEmpty() }
                        ?: visibleEntries.getOrNull(index - entryStart)
                            ?.takeIf { it.canDelete }
                            ?.let { setOf(it.path) }
                        ?: emptySet()
                }
            )
            val keyboard = rememberKeyboardCollection(listState) {
                visibleEntries.getOrNull(it - entryStart)?.canDelete == true
            }
            AutoLoadMore(listState, visibleEntries.size < matchingEntries) {
                storageLimit += 500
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
                        entryStart + visibleEntries.size + 1,
                        listSelection.shortcuts()
                    )
                    .then(listSelection.bandModifier)
            ) {
                item {
                    SettingsSectionTitle(
                        stringResource(Res.string.settings_tools_storage_locations)
                    )
                }
                if (visibleRoots.isEmpty()) {
                    item {
                        ToolEmpty(
                            "No locations match — clear the search or pick All files."
                        )
                    }
                }
                items(visibleRoots, key = { it.id }) { root ->
                    Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (root.isDirectory && root.exists) {
                                    rootId = root.id
                                    pathStack = listOf(root.path)
                                } else {
                                    rootId = if (rootId == root.id) null else root.id
                                    pathStack = emptyList()
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Checking a location selects its deletable
                        // items — the same set a band over it picks.
                        val deletableHere = rootDeletablePaths[root.id].orEmpty()
                        if (deletableHere.isEmpty()) {
                            // Nothing deletable directly here: a lock
                            // with the reason below, not a dead
                            // checkbox (2.1.2 managers test).
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = stringResource(
                                    Res.string.settings_tools_protected
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp).size(20.dp)
                            )
                        } else {
                            Checkbox(
                                checked = selected.containsAll(deletableHere),
                                onCheckedChange = { checked ->
                                    selected = if (checked) {
                                        selected + deletableHere
                                    } else {
                                        selected - deletableHere
                                    }
                                }
                            )
                        }
                        Icon(
                            Icons.Filled.Folder,
                            contentDescription = null,
                            tint = if (rootId == root.id) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(root.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                root.path,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (root.id == "APP_DATA") {
                                Text(
                                    stringResource(
                                        Res.string.settings_tools_contains_below
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            root.protectionReason?.let { reason ->
                                Text(
                                    reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        ToolSizeText(root.sizeBytes)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
                item {
                    SettingsSectionTitle(
                        stringResource(Res.string.settings_tools_storage_items)
                    )
                }
                if (visibleEntries.isEmpty()) {
                    item { ToolEmpty(stringResource(Res.string.settings_tools_storage_empty)) }
                }
                itemsIndexed(
                    visibleEntries,
                    key = { _, entry -> entry.rootId + "|" + entry.path }
                ) { index, entry ->
                    Column {
                    Row(
                        modifier = Modifier
                            .keyboardCollectionItem(keyboard, entryStart + index)
                            .then(listSelection.rowModifier(entryStart + index))
                            .fillMaxWidth()
                            .clickable {
                                when {
                                    entry.isDirectory -> {
                                        rootId = entry.rootId
                                        pathStack = if (pathStack.lastOrNull() == entry.parentPath) {
                                            pathStack + entry.path
                                        } else {
                                            listOf(entry.parentPath, entry.path)
                                        }
                                    }
                                    opener != null -> opener.openDefault(entry.path)
                                    else -> infoPath = entry.path
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!entry.canDelete) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = stringResource(
                                    Res.string.settings_tools_protected
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp).size(20.dp)
                            )
                        } else {
                            Checkbox(
                                checked = entry.path in selected,
                                onCheckedChange = { checked ->
                                    selected = if (checked) {
                                        selected + entry.path
                                    } else {
                                        selected - entry.path
                                    }
                                }
                            )
                        }
                        if (entry.isDirectory) {
                            Icon(
                                Icons.Filled.Folder,
                                contentDescription = null,
                                tint = com.drdisagree.teledrive
                                    .presentation.components
                                    .FolderIconColor,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            val mime = com.drdisagree.teledrive
                                .core.files.MimeTypes
                                .fromFileName(entry.name)
                            com.drdisagree.teledrive.presentation
                                .components.FileTypeIcon(
                                    name = entry.name,
                                    mimeType = mime,
                                    category = com.drdisagree.teledrive
                                        .domain.model.FileCategory
                                        .fromMimeType(mime),
                                    tileDp = 44f
                                )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                entry.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                entry.path,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                stringResource(
                                    Res.string.settings_tools_modified,
                                    Formatters.date(entry.lastModifiedAt)
                                ) + if (!entry.canDelete) {
                                    " · " + stringResource(
                                        Res.string.settings_tools_protected
                                    )
                                } else {
                                    ""
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!entry.canDelete) {
                                entry.protectionReason?.let { reason ->
                                    Text(
                                        reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(entry.path))
                        }) {
                            Text(stringResource(Res.string.settings_tools_copy_path))
                        }
                        if (!entry.isDirectory && opener != null) {
                            TextButton(onClick = { opener.openDefault(entry.path) }) {
                                Text(stringResource(Res.string.common_open))
                            }
                        }
                        if (revealer != null) {
                            TextButton(onClick = { revealer.reveal(entry.path) }) {
                                Text(stringResource(Res.string.settings_tools_reveal_copy))
                            }
                        }
                        ToolSizeText(entry.sizeBytes)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
            }
        }
    }
}

// ---------------------------------------------------------------------
// Local-copy inventory (item 36)
// ---------------------------------------------------------------------

/**
 * Local Copies scope (slice 9, D36): copies from EVERY drive, not
 * just the active one — other drives' copies used to be invisible,
 * reading as "no copies" while they took space on this PC. Only
 * copies with a Telegram original belong here; local-only files
 * are the user's only copy and never appear as removable.
 */
fun localCopiesInScope(
    files: List<com.drdisagree.teledrive.domain.model.DriveFile>
): List<com.drdisagree.teledrive.domain.model.DriveFile> =
    files.filter { it.hasLocalCopy && it.hasRemoteCopy && !it.isTrashed }

/** Which drive a copy belongs to, for the row label. */
fun localCopyDriveLabel(
    file: com.drdisagree.teledrive.domain.model.DriveFile,
    channels: List<com.drdisagree.teledrive.domain.model.DriveChannel>
): String =
    channels.firstOrNull { it.chatId == file.chatId }?.displayName
        ?: "Another drive"

/**
 * Whether removing this copy here can actually happen: the
 * Telegram copy must be confirmed backed up, and available-offline
 * files are kept by design. Rows that fail this say so instead of
 * letting the confirm dialog promise a removal that skips them.
 */
fun localCopyRemovable(
    file: com.drdisagree.teledrive.domain.model.DriveFile
): Boolean =
    file.hasLocalCopy && file.hasRemoteCopy && !file.isTrashed &&
        file.backupState ==
        com.drdisagree.teledrive.domain.model.BackupState.BACKED_UP &&
        !file.isAvailableOffline

@Composable
fun LocalCopiesSection() {
    val fileRepository = koinInject<FileRepository>()
    val scope = rememberCoroutineScope()
    val revealer = LocalFileRevealer.current
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("LARGEST") }
    var existenceFilter by remember { mutableStateOf("ALL") }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmFree by remember { mutableStateOf(false) }
    // All drives, labelled per row (slice 9, D36): the old
    // active-drive scope hid other drives' copies entirely.
    val channelRepository =
        koinInject<com.drdisagree.teledrive.domain.repository.ChannelRepository>()
    val channels by channelRepository.observeChannels()
        .collectAsStateWithLifecycle(emptyList())
    val files by fileRepository.observeLocalCopiesAllDrives()
        .collectAsStateWithLifecycle(emptyList())

    val localCopies = remember(files) { localCopiesInScope(files) }
    val visible = remember(localCopies, query, sort, existenceFilter) {
        val filtered = localCopies.filter { file ->
            (query.isBlank() ||
                file.name.contains(query, ignoreCase = true) ||
                (file.localPath?.contains(query, ignoreCase = true) == true)) &&
                when (existenceFilter) {
                    "EXISTS" -> file.localPath?.let { File(it).exists() } == true
                    "MISSING" -> file.localPath?.let { File(it).exists() } != true
                    else -> true
                }
        }
        when (sort) {
            "SMALLEST" -> filtered.sortedBy { it.sizeBytes }
            "NEWEST" -> filtered.sortedByDescending { it.modifiedAt }
            "OLDEST" -> filtered.sortedBy { it.modifiedAt }
            "NAME_ASC" -> filtered.sortedBy { it.name.lowercase() }
            "NAME_DESC" -> filtered.sortedByDescending { it.name.lowercase() }
            else -> filtered.sortedByDescending { it.sizeBytes }
        }
    }
    val existingBytes = remember(visible) {
        visible.sumOf { file ->
            file.localPath?.let { path ->
                val onDisk = File(path)
                if (onDisk.exists()) onDisk.length() else 0L
            } ?: 0L
        }
    }

    if (confirmFree) {
        val chosen = localCopies.filter { it.id in selected }
        // Only confirmed backed-up copies can be removed; the
        // dialog counts what will really happen, not the selection.
        val removable = chosen.filter { localCopyRemovable(it) }
        val kept = chosen.size - removable.size
        val onPc = removable.filter {
            it.localPath?.let { path -> File(path).exists() } == true
        }
        val gone = removable.size - onPc.size
        val onPcBytes = onPc.sumOf { file ->
            file.localPath?.let { File(it).length() } ?: 0L
        }
        ConfirmDialog(
            title = stringResource(Res.string.settings_tools_free_selected_title),
            message = stringResource(Res.string.settings_tools_free_selected_message) +
                "\n\n" + onPc.size + " cop" + (if (onPc.size == 1) "y" else "ies") +
                " on this PC (" + Formatters.bytes(onPcBytes) + ") will be removed." +
                if (gone > 0) {
                    " " + gone + " already gone — only the record is cleaned up."
                } else {
                    ""
                } +
                if (kept > 0) {
                    " " + kept + " will be kept: the Telegram copy is not " +
                        "confirmed yet, or the file is marked available offline."
                } else {
                    ""
                },
            confirmLabel = stringResource(Res.string.common_free_space),
            destructive = true,
            onConfirm = {
                confirmFree = false
                scope.launch {
                    fileRepository.deleteLocalCopy(selected.toList())
                    selected = emptySet()
                }
            },
            onDismiss = { confirmFree = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ToolSummaryLine(
            stringResource(
                Res.string.settings_tools_local_total,
                visible.size,
                Formatters.bytes(existingBytes)
            )
        )
        // B6: say plainly what this page is and what removing does,
        // before he has to guess and be scared of it.
        Text(
            text = stringResource(Res.string.settings_tools_local_explainer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
        )
        ToolSearchField(
            query,
            { query = it },
            stringResource(Res.string.settings_tools_search_local)
        )
        ToolActionRow {
            listOf(
                "ALL" to stringResource(Res.string.settings_tools_cache_all),
                "EXISTS" to stringResource(Res.string.settings_tools_local_on_disk),
                "MISSING" to stringResource(Res.string.settings_tools_local_missing)
            ).forEach { (value, label) ->
                FilterChip(
                    selected = existenceFilter == value,
                    onClick = { existenceFilter = value },
                    label = { Text(label) }
                )
            }
            ToolSortButton(
                options = listOf(
                    "LARGEST" to stringResource(Res.string.settings_tools_sort_largest),
                    "SMALLEST" to stringResource(Res.string.settings_tools_sort_smallest),
                    "NEWEST" to stringResource(Res.string.settings_tools_sort_newest),
                    "OLDEST" to stringResource(Res.string.settings_tools_sort_oldest),
                    "NAME_ASC" to stringResource(Res.string.settings_tools_sort_name_asc),
                    "NAME_DESC" to stringResource(Res.string.settings_tools_sort_name_desc)
                ),
                selected = sort,
                onSelect = { sort = it }
            )
            OutlinedButton(onClick = {
                selected = selected + visible.map { it.id }
            }) { Text(stringResource(Res.string.common_select_all)) }
            if (selected.isNotEmpty()) {
                val selectedBytes = localCopies
                    .filter { it.id in selected }
                    .sumOf { file ->
                        file.localPath?.let { path ->
                            val onDisk = File(path)
                            if (onDisk.exists()) onDisk.length() else 0L
                        } ?: 0L
                    }
                Text(
                    stringResource(Res.string.settings_tools_selected_count, selected.size) +
                        " · " + Formatters.bytes(selectedBytes) + " on this PC",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(onClick = { confirmFree = true }) {
                    Text(stringResource(Res.string.settings_tools_free_selected))
                }
                TextButton(onClick = {
                    val all = visible.map { it.id }.toSet()
                    selected = invertSelection(selected.intersect(all), all)
                }) {
                    Text(stringResource(Res.string.files_invert_selection))
                }
                TextButton(onClick = { selected = emptySet() }) {
                    Text(stringResource(Res.string.common_clear_selection))
                }
            }
        }
        if (visible.isEmpty()) {
            ToolEmpty(stringResource(Res.string.settings_tools_local_empty))
        } else {
            val listState = rememberLazyListState()
            val listSelection = rememberListSelection(
                listState = listState,
                selected = selected,
                onChange = { selected = it },
                idAt = { index -> visible.getOrNull(index)?.id },
                allIds = { visible.map { it.id }.toSet() }
            )
            val keyboard = rememberKeyboardCollection(listState)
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
                        visible.size + 1,
                        listSelection.shortcuts()
                    )
                    .then(listSelection.bandModifier)
            ) {
                itemsIndexed(visible, key = { _, file -> file.id }) { index, file ->
                    val path = file.localPath.orEmpty()
                    val exists = remember(path) { File(path).exists() }
                    Column {
                    Row(
                        modifier = Modifier
                            .keyboardCollectionItem(keyboard, index)
                            .then(listSelection.rowModifier(index))
                            .fillMaxWidth()
                            .clickable {
                                selected = if (file.id in selected) {
                                    selected - file.id
                                } else {
                                    selected + file.id
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = file.id in selected,
                            onCheckedChange = { checked ->
                                selected = if (checked) {
                                    selected + file.id
                                } else {
                                    selected - file.id
                                }
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                file.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                localCopyDriveLabel(file, channels) + " · " +
                                    when {
                                        !localCopyRemovable(file) ->
                                            "Kept: Telegram copy not confirmed " +
                                                "yet, or available offline · " + path
                                        exists ->
                                            "Copy on this PC · Telegram copy " +
                                                "is safe · " + path
                                        else ->
                                            "Copy already gone from this PC — " +
                                                "removing only cleans the " +
                                                "record · " + path
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (revealer != null && exists) {
                            TextButton(onClick = { revealer.reveal(path) }) {
                                Text(stringResource(Res.string.settings_tools_reveal_copy))
                            }
                        }
                        ToolSizeText(file.sizeBytes)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
            }
        }
    }
}
