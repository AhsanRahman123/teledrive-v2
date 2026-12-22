package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.drdisagree.teledrive.presentation.components.onDesktopContextClick
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Flip
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.drdisagree.teledrive.presentation.components.CompactMenuItem
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll
import com.drdisagree.teledrive.presentation.components.pinchZoom
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import com.drdisagree.teledrive.desktop.resources.archive_back_one_level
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
import com.drdisagree.teledrive.desktop.resources.archive_layout_grid
import com.drdisagree.teledrive.desktop.resources.archive_layout_list
import com.drdisagree.teledrive.desktop.resources.archive_layout_details
import com.drdisagree.teledrive.desktop.resources.archive_details_name
import com.drdisagree.teledrive.desktop.resources.archive_details_size
import com.drdisagree.teledrive.desktop.resources.archive_details_packed
import com.drdisagree.teledrive.desktop.resources.archive_details_modified
import com.drdisagree.teledrive.desktop.resources.archive_details_type
import com.drdisagree.teledrive.desktop.resources.archive_root
import com.drdisagree.teledrive.desktop.resources.archive_try_again
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.ErrorState
import com.drdisagree.teledrive.presentation.components.LoadingState
import com.drdisagree.teledrive.presentation.platform.LocalFolderPicker
import com.drdisagree.teledrive.presentation.platform.PickResult
import java.io.File
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer
import com.drdisagree.teledrive.presentation.components.FileTypeIcon
import com.drdisagree.teledrive.presentation.components.LocalShowThumbnailPills
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.KeyboardCollectionState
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
    modifier: Modifier = Modifier,
    /** Leaves the archive entirely (the back button at the root). */
    onExitArchive: () -> Unit = {}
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

    val browserFocus = remember { FocusRequester() }
    // Scroll state lives in ArchiveBrowserState (2.1.12), not in
    // this composition: opening an entry uncomposes the browser
    // and a remember-ed state died with it, so Back landed at
    // the top. The cached state object carries scroll + selection
    // across entry open/back and layout switches.
    val gridState = state.gridScrollState
    val listState = state.listScrollState
    val archiveScope = rememberCoroutineScope()
    val paneDensity = LocalDensity.current
    LaunchedEffect(state.loadState is ArchiveLoadState.Ready) {
        if (state.loadState is ArchiveLoadState.Ready) {
            runCatching { browserFocus.requestFocus() }
        }
    }
    Column(
        modifier = modifier.fillMaxSize()
            .focusRequester(browserFocus)
            .focusable()
    ) {
        when (val load = state.loadState) {
            ArchiveLoadState.Loading -> LoadingState()

            is ArchiveLoadState.Fetching -> Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Opening $archiveName",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                if (load.stage.isNotBlank()) {
                    Text(
                        text = load.stage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
                val fetchPercent = archiveFetchPercent(
                    load.transferredBytes, load.totalBytes
                )
                if (fetchPercent != null) {
                    LinearProgressIndicator(
                        progress = { fetchPercent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${Formatters.bytes(load.transferredBytes)} fetched of " +
                            "${Formatters.bytes(load.totalBytes)} · $fetchPercent%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = if (load.totalBytes > 0) {
                            "${Formatters.bytes(load.transferredBytes)} fetched so far " +
                                "(archive is ${Formatters.bytes(load.totalBytes)}; " +
                                "some parts are read more than once)"
                        } else {
                            "${Formatters.bytes(load.transferredBytes)} fetched so far"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }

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
                Text(
                    text = archiveExplanation(load.message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                    onExitArchive = onExitArchive,
                    entryCount = state.fileEntryCount(),
                    packedSummary = state.packedSummary(),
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
                    },
                    missingThumbnails = state.missingThumbnailCount(),
                    thumbnailsInFlight = state.thumbnailsInFlightCount,
                    onGenerateThumbnails = { state.generateThumbnails() },
                    remoteNote = if (state.isRemote) {
                        state.remoteExplanation
                    } else {
                        null
                    },
                    onScrollTop = {
                        archiveScope.launch {
                            when (state.layout) {
                                ViewMode.GRID ->
                                    if (gridState.layoutInfo
                                            .totalItemsCount > 0
                                    ) {
                                        gridState.animateScrollToItem(0)
                                    }
                                ViewMode.LIST, ViewMode.DETAILS ->
                                    if (listState.layoutInfo
                                            .totalItemsCount > 0
                                    ) {
                                        listState.animateScrollToItem(0)
                                    }
                            }
                        }
                    },
                    onScrollBottom = {
                        archiveScope.launch {
                            // Bottom-align the last entry (2.1.9):
                            // the helper's negative scrollOffset
                            // lands its bottom (plus the listing's
                            // bottom reserve) at the viewport
                            // bottom, in every layout and at
                            // layout zoom (density carries it).
                            val bottomPaddingPx = (24f *
                                paneDensity.density *
                                state.layoutZoom).toInt()
                            when (state.layout) {
                                ViewMode.GRID -> {
                                    val info = gridState.layoutInfo
                                    val last = info.totalItemsCount - 1
                                    if (last >= 0) {
                                        val itemHeight = info
                                            .visibleItemsInfo
                                            .firstOrNull { it.index == last }
                                            ?.size?.height
                                            ?: info.visibleItemsInfo
                                                .firstOrNull()?.size?.height
                                            ?: 0
                                        gridState.animateScrollToItem(
                                            last,
                                            archiveBottomScrollOffset(
                                                info.viewportSize.height,
                                                itemHeight,
                                                bottomPaddingPx
                                            )
                                        )
                                    }
                                }
                                ViewMode.LIST, ViewMode.DETAILS -> {
                                    val info = listState.layoutInfo
                                    val last = info.totalItemsCount - 1
                                    if (last >= 0) {
                                        // List item size is its
                                        // main-axis height in px.
                                        val itemHeight = info
                                            .visibleItemsInfo
                                            .firstOrNull { it.index == last }
                                            ?.size
                                            ?: info.visibleItemsInfo
                                                .firstOrNull()?.size
                                            ?: 0
                                        listState.animateScrollToItem(
                                            last,
                                            archiveBottomScrollOffset(
                                                info.viewportSize.height,
                                                itemHeight,
                                                bottomPaddingPx
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
                state.openError?.let { message ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (state.lastOpenEntry != null) {
                            TextButton(onClick = {
                                val target = state.lastOpenEntry
                                state.retryLastOpen { file ->
                                    if (target != null) {
                                        onOpenEntryFile(target, file)
                                    }
                                }
                            }) {
                                Text(
                                    stringResource(
                                        DesktopRes.string.archive_try_again
                                    )
                                )
                            }
                        }
                    }
                }
                state.browserNote?.let { note ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(
                            horizontal = 16.dp, vertical = 2.dp
                        )
                    ) {
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme
                                .colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        TextButton(onClick = { state.browserNote = null }) {
                            Text("Dismiss")
                        }
                    }
                }
                state.openProgress?.let { progress ->
                    Column(
                        modifier = Modifier.padding(
                            horizontal = 16.dp, vertical = 2.dp
                        )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = archiveOpenProgressText(progress) {
                                    Formatters.bytes(it)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme
                                    .colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { state.cancelOpeningEntry() },
                                contentPadding = PaddingValues(
                                    horizontal = 8.dp, vertical = 0.dp
                                ),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text(
                                    stringResource(
                                        DesktopRes.string.archive_cancel_button
                                    )
                                )
                            }
                        }
                        val percent = archiveOpenPercent(
                            progress.writtenBytes, progress.totalBytes
                        )
                        if (progress.stage ==
                            ArchiveOpenStage.EXTRACTING && percent != null
                        ) {
                            LinearProgressIndicator(
                                progress = { percent / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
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
                ArchiveRowsBody(
                    state = state,
                    archiveName = archiveName,
                    onOpenEntryFile = onOpenEntryFile,
                    gridState = gridState,
                    listState = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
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
    onExitArchive: () -> Unit = {},
    entryCount: Int,
    packedSummary: ArchivePackedSummary?,
    onExtractAll: () -> Unit,
    onExtractSelected: () -> Unit,
    onDownloadSelected: () -> Unit,
    missingThumbnails: Int = 0,
    thumbnailsInFlight: Int = 0,
    onGenerateThumbnails: () -> Unit = {},
    remoteNote: String? = null,
    onScrollTop: () -> Unit = {},
    onScrollBottom: () -> Unit = {}
) {
    // Content first (D18): one 44dp search/action row and one slim
    // counts row. The old header stacked counts, packed summary,
    // buttons and a 56dp search field (~140dp with the selection
    // bar) before the first entry; the listing now starts ~40dp
    // higher. No title/back here either: the preview top bar
    // already carries the archive name and the back arrow.
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val narrow = maxWidth < 560.dp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                com.drdisagree.teledrive.presentation.components
                    .AppSearchField(
                    value = state.query,
                    onValueChange = { state.updateQuery(it) },
                    placeholder = stringResource(
                        DesktopRes.string.archive_search_hint
                    ),
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null)
                    },
                    trailingIcon = if (state.query.isNotEmpty()) {
                        {
                            TooltipIconButton(
                                tooltip = stringResource(
                                    DesktopRes.string.archive_search_clear
                                ),
                                onClick = { state.updateQuery("") }
                            ) {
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
                    // No forced 44dp height: it clipped the
                    // placeholder vertically (2.1.10). The
                    // shared field keeps its full 56dp.
                    modifier = Modifier.weight(1f)
                        .reportTextInputFocus()
                        .onPreviewKeyEvent { event ->
                            // Esc with search focus (live F8):
                            // the shell guard used to swallow it
                            // and Esc did nothing. One level:
                            // clear search, up a folder, exit.
                            if (event.type ==
                                androidx.compose.ui.input.key
                                    .KeyEventType.KeyDown &&
                                event.key ==
                                androidx.compose.ui.input.key.Key.Escape
                            ) {
                                when (archiveEscapeAction(
                                    entryOpen = false,
                                    query = state.query,
                                    currentFolder = state.currentFolder
                                )) {
                                    ArchiveEscapeAction.CLEAR_SEARCH ->
                                        state.updateQuery("")
                                    ArchiveEscapeAction.UP_FOLDER ->
                                        state.goUpFolder()
                                    else -> onExitArchive()
                                }
                                true
                            } else {
                                false
                            }
                        }
                )
                ArchiveSortMenu(state)
                ArchiveLayoutToggle(state)
                if (thumbnailsInFlight > 0) {
                    Text(
                        text = if (narrow) {
                            "Thumbs… $thumbnailsInFlight"
                        } else {
                            "Making thumbnails… $thumbnailsInFlight"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                } else if (missingThumbnails > 0) {
                    if (narrow) {
                        TooltipIconButton(
                            tooltip = "Generate thumbnails " +
                                "($missingThumbnails)",
                            onClick = onGenerateThumbnails
                        ) {
                            Icon(
                                Icons.Filled.Image,
                                contentDescription = "Generate thumbnails"
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onGenerateThumbnails,
                            contentPadding = PaddingValues(
                                horizontal = 10.dp, vertical = 0.dp
                            ),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Thumbnails ($missingThumbnails)")
                        }
                    }
                }
                if (narrow) {
                    TooltipIconButton(
                        tooltip = stringResource(
                            DesktopRes.string.archive_extract_all
                        ),
                        onClick = onExtractAll
                    ) {
                        Icon(
                            Icons.Filled.Download,
                            contentDescription = stringResource(
                                DesktopRes.string.archive_extract_all
                            )
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onExtractAll,
                        contentPadding = PaddingValues(
                            horizontal = 10.dp, vertical = 0.dp
                        ),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(
                            stringResource(
                                DesktopRes.string.archive_extract_all
                            )
                        )
                    }
                }
            }
        }
        // Row 2 of two (2.1.9): breadcrumb (in a folder) and
        // counts/remote summary share the left, ellipsising;
        // selection controls, download/extract-selected and
        // Top/Bottom ride the same row. Nothing the old three
        // rows + selection bar + Top/Bottom row carried is lost.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.heightIn(min = 32.dp)
        ) {
            val crumbs = state.crumbs()
            if (crumbs.isNotEmpty()) {
                TextButton(
                    onClick = { state.navigateToCrumb(-1) },
                    contentPadding = PaddingValues(
                        horizontal = 6.dp, vertical = 0.dp
                    ),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text(stringResource(DesktopRes.string.archive_root))
                }
                crumbs.forEachIndexed { index, segment ->
                    Text(
                        "/",
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                    TextButton(
                        onClick = { state.navigateToCrumb(index) },
                        contentPadding = PaddingValues(
                            horizontal = 6.dp, vertical = 0.dp
                        ),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            segment,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Text(
                text = archiveHeaderSummaryText(
                    entryCount, packedSummary
                ) { Formatters.bytes(it) } +
                    (remoteNote?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (state.selection.isNotEmpty()) {
                Text(
                    text = stringResource(
                        UiRes.string.common_selection_count,
                        state.selection.size
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme
                        .onSurfaceVariant,
                    maxLines = 1
                )
                TextButton(
                    onClick = onDownloadSelected,
                    contentPadding = PaddingValues(
                        horizontal = 6.dp, vertical = 0.dp
                    ),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text(
                        stringResource(
                            DesktopRes.string
                                .archive_download_selected,
                            state.selection.size
                        ),
                        maxLines = 1
                    )
                }
                TextButton(
                    onClick = onExtractSelected,
                    contentPadding = PaddingValues(
                        horizontal = 6.dp, vertical = 0.dp
                    ),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text(
                        stringResource(
                            DesktopRes.string
                                .archive_extract_selected,
                            state.selection.size
                        ),
                        maxLines = 1
                    )
                }
            }
            // Selection doors always visible (two-way doors):
            // icon form with tooltips so row 2 never clips.
            TooltipIconButton(
                tooltip = stringResource(
                    UiRes.string.common_select_all
                ),
                onClick = { state.selectAllVisible(state.rows()) }
            ) {
                Icon(
                    Icons.Filled.SelectAll,
                    contentDescription = stringResource(
                        UiRes.string.common_select_all
                    )
                )
            }
            TooltipIconButton(
                tooltip = stringResource(
                    UiRes.string.files_invert_selection
                ),
                onClick = { state.invertVisible(state.rows()) }
            ) {
                Icon(
                    Icons.Filled.Flip,
                    contentDescription = stringResource(
                        UiRes.string.files_invert_selection
                    )
                )
            }
            TooltipIconButton(
                tooltip = stringResource(
                    UiRes.string.common_deselect_all
                ),
                onClick = state::clearSelection,
                enabled = state.selection.isNotEmpty()
            ) {
                Icon(
                    Icons.Filled.Deselect,
                    contentDescription = stringResource(
                        UiRes.string.common_deselect_all
                    )
                )
            }
            TextButton(
                onClick = onScrollTop,
                contentPadding = PaddingValues(
                    horizontal = 6.dp, vertical = 0.dp
                ),
                modifier = Modifier.height(32.dp)
            ) { Text("Top", maxLines = 1) }
            TextButton(
                onClick = onScrollBottom,
                contentPadding = PaddingValues(
                    horizontal = 6.dp, vertical = 0.dp
                ),
                modifier = Modifier.height(32.dp)
            ) { Text("Bottom", maxLines = 1) }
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
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 220.dp, max = 320.dp)
                .heightIn(max = 480.dp)
        ) {
            ArchiveSort.entries.forEach { sort ->
                CompactMenuItem(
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
                    icon = if (state.sort == sort) Icons.Filled.Check else null,
                    onClick = {
                        state.setSort(sort, state.sortAscending)
                        expanded = false
                    }
                )
            }
            CompactMenuItem(
                text = { Text(stringResource(DesktopRes.string.archive_sort_ascending)) },
                icon = if (state.sortAscending) Icons.Filled.Check else null,
                onClick = {
                    state.setSort(state.sort, true)
                    expanded = false
                }
            )
            CompactMenuItem(
                text = { Text(stringResource(DesktopRes.string.archive_sort_descending)) },
                icon = if (!state.sortAscending) Icons.Filled.Check else null,
                onClick = {
                    state.setSort(state.sort, false)
                    expanded = false
                }
            )
        }
    }
}

@Composable
private fun ArchiveFolderRow(
    name: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    summary: ArchiveFolderSummary? = null,
    onMore: () -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth().height(56.dp)
            .clipToBounds()
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Folder,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (summary != null) {
                Text(
                    text = "${summary.itemCount} items · " +
                        Formatters.bytes(summary.sizeBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        TooltipIconButton(tooltip = "Folder actions", onClick = onMore) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Folder actions"
            )
        }
    }
}

/**
 * The Android thumbnail-pill pair inside archives: file number
 * first, kind word beside it, frosted and aligned, never
 * overlapping row actions (2.1.5 archives verdict).
 */
@Composable
private fun ArchivePills(
    number: Int,
    kind: String,
    modifier: Modifier = Modifier
) {
    // Type word always (2.1.9); the pills toggle governs only
    // the number, exactly like the file lists.
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (LocalShowThumbnailPills.current) {
            ArchivePill(number.toString())
        }
        ArchivePill(kind)
    }
}

@Composable
private fun ArchivePill(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = Modifier
            .background(
                MaterialTheme.colorScheme.surfaceContainerHighest
                    .copy(alpha = 0.88f),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
            )
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/** Distinct type icon + label for one archive entry (2.1.10). */
@Composable
private fun ArchiveEntryIcon(entryPath: String, tileDp: Float) {
    val name = entryPath.substringAfterLast('/')
    val mime = com.drdisagree.teledrive.core.files.MimeTypes
        .fromFileName(name)
    FileTypeIcon(
        name = name,
        mimeType = mime,
        category = com.drdisagree.teledrive.domain.model
            .FileCategory.fromMimeType(mime),
        tileDp = tileDp
    )
}

/** Kind word for the pill: the extension, or FILE when there is none. */
internal fun archiveKindWord(entryPath: String): String =
    com.drdisagree.teledrive.core.files.fileTypeLabel(
        entryPath.substringAfterLast('/'),
        com.drdisagree.teledrive.core.files.MimeTypes
            .fromFileName(entryPath.substringAfterLast('/'))
    )

@Composable
private fun ArchiveEntryRow(
    number: Int,
    entry: ArchiveEntryInfo,
    thumbnail: androidx.compose.ui.graphics.ImageBitmap? = null,
    showFullPath: Boolean = false,
    selected: Boolean,
    onToggleSelection: () -> Unit,
    onOpen: () -> Unit,
    onExtract: () -> Unit,
    modifier: Modifier = Modifier,
    onMore: () -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth().height(68.dp).clipToBounds()
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
            )
            .clickable(onClick = onOpen)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = selected, onCheckedChange = { onToggleSelection() })
        if (thumbnail != null) {
            val settingsRepository =
                org.koin.compose.koinInject<
                    com.drdisagree.teledrive.domain.repository.SettingsRepository>()
            val archivePrefs by settingsRepository.preferences
                .collectAsState(initial = null)
            val slotDp = archivePrefs?.archiveThumbnailSize?.slotDp ?: 40
            Image(
                bitmap = thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp)
            )
        } else {
            Box(
                modifier = Modifier.size(44.dp),
                contentAlignment = Alignment.Center
            ) {
                ArchiveEntryIcon(entry.path, tileDp = 44f)
            }
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            ArchivePills(
                number = number,
                kind = archiveKindWord(entry.path)
            )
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
        TooltipIconButton(tooltip = "Entry actions", onClick = onMore) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Entry actions"
            )
        }
    }
}


@Composable
private fun ArchiveLayoutToggle(state: ArchiveBrowserState) {
    listOf(
        ViewMode.GRID to (Icons.Filled.GridView to DesktopRes.string.archive_layout_grid),
        ViewMode.LIST to (Icons.AutoMirrored.Filled.List to DesktopRes.string.archive_layout_list),
        ViewMode.DETAILS to (Icons.Filled.TableRows to DesktopRes.string.archive_layout_details)
    ).forEach { (mode, iconAndLabel) ->
        val (icon, label) = iconAndLabel
        TooltipIconButton(
            tooltip = stringResource(label),
            onClick = { state.updateLayout(mode) }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(label),
                tint = if (state.layout == mode) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

/**
 * The entry list in the chosen layout (grid / list / details), with the
 * full selection grammar composed from both slices: mouse rubber band
 * (replace / Ctrl-toggle / Shift-add, empty click clears), long-press
 * paint, Ctrl+click toggle, Shift+click range, keyboard collection
 * (arrows, Space, Ctrl+A, Esc, Shift+arrow extension) — folder rows
 * stand for every entry under them in all of those — and
 * go-to-first/last edge controls riding the scroll container (#11/#23).
 */
@Composable
private fun ArchiveRowsBody(
    state: ArchiveBrowserState,
    archiveName: String,
    onOpenEntryFile: (entry: ArchiveEntryInfo, extracted: File) -> Unit,
    gridState: LazyGridState,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val folderPicker = LocalFolderPicker.current
    val rows = state.rows()
    // Visible-window reporting (2.1.9): thumbnail priority/cap
    // and stale-open cancellation both key off what is on
    // screen, reported from layout, never guessed.
    LaunchedEffect(gridState, listState, state.layout) {
        snapshotFlow {
            when (state.layout) {
                ViewMode.GRID -> gridState.layoutInfo
                    .visibleItemsInfo.map { it.index }
                ViewMode.LIST, ViewMode.DETAILS -> listState
                    .layoutInfo.visibleItemsInfo.map { it.index }
            }
        }.collect { indices ->
            val headerOffset =
                if (state.layout == ViewMode.DETAILS) 1 else 0
            val rowIndices = indices.map { it - headerOffset }
                .filter { it >= 0 }
            if (rowIndices.isNotEmpty()) {
                state.reportVisibleRows(
                    rowIndices.min(), rowIndices.max()
                )
                val currentRows = state.rows()
                state.reportVisibleThumbnails(
                    rowIndices.sorted().mapNotNull { index ->
                        (currentRows.getOrNull(index)
                            as? ArchiveRow.Entry)?.info?.path
                    }
                )
            }
        }
    }
    val anchor = rememberSelectionAnchor()
    val bandSelection = rememberLocalBandSelection(state.selection) {
        state.updateSelection(it)
    }

    fun rowPaths(indices: Collection<Int>): Set<String> =
        state.pathsForRowIndices(rows, indices)

    val toggleRowAt: (Int) -> Unit = { index ->
        rows.getOrNull(index)?.let(state::toggleRowSelection)
    }

    // [headerOffset] is 1 in DETAILS, where lazy item 0 is the column
    // header and every row sits one lazy index below its row index.
    fun shortcuts(headerOffset: Int): CollectionShortcuts = CollectionShortcuts(
        onToggleSelect = { toggleRowAt(it - headerOffset) },
        onSelectAll = { state.selectAllVisible(rows) },
        onClear = if (state.selection.isNotEmpty()) {
            state::clearSelection
        } else {
            null
        },
        onExtendSelection = { range, reset ->
            bandSelection.extendRange(
                rowPaths(range.map { it - headerOffset }), reset
            )
        }
    )

    // @Composable because selectionClick reads LocalPlatformCapabilities;
    // both call sites are lazy-item content, already composable.
    @Composable
    fun rowModifier(
        index: Int,
        keyboard: KeyboardCollectionState,
        lazyIndex: Int
    ): Modifier = Modifier
        .keyboardCollectionItem(keyboard, lazyIndex)
        .selectionClick(
            onToggle = { anchor.toggle(index, toggleRowAt) },
            onRange = {
                anchor.range(
                    at = index,
                    toggleAt = toggleRowAt,
                    selectRange = { range ->
                        state.selectRowRange(rows, range, state.selection)
                    }
                )
            }
        )

    fun openRow(row: ArchiveRow) {
        when (row) {
            is ArchiveRow.Folder -> state.openFolder(row.path)
            is ArchiveRow.Entry -> state.openEntry(row.info) { file ->
                onOpenEntryFile(row.info, file)
            }
        }
    }

    fun extractEntry(entry: ArchiveEntryInfo) {
        folderPicker.pick { result ->
            if (result is PickResult.Picked) {
                state.extract(listOf(entry.path), File(result.path), archiveName)
            }
        }
    }

    // Single-entry / single-folder doors in every layout
    // (2.1.12): extract, download, copy file/name/path were
    // list-row-only or missing; the context menu (right-click or
    // the row's More button) carries them everywhere.
    val clipboard = LocalClipboardManager.current
    val fileSharer = LocalFileSharer.current

    fun extractRow(row: ArchiveRow) {
        val paths = state.rowEntryPaths(row)
        if (paths.isEmpty()) return
        folderPicker.pick { result ->
            if (result is PickResult.Picked) {
                state.extract(paths, File(result.path), archiveName)
            }
        }
    }

    fun downloadRow(row: ArchiveRow) {
        val paths = state.rowEntryPaths(row)
        if (paths.isEmpty()) return
        val downloads = File(System.getProperty("user.home"), "Downloads")
        state.extract(paths, downloads, archiveName)
        if (state.passwordPromptVisible) return
        state.browserNote = "Downloading " + when (row) {
            is ArchiveRow.Folder -> row.name
            is ArchiveRow.Entry -> row.info.path.substringAfterLast('/')
        } + " to Downloads"
    }

    fun copyEntryFile(entry: ArchiveEntryInfo) {
        state.entryFileForSharing(entry) { file ->
            val result = fileSharer.share(
                listOf(file.absolutePath),
                com.drdisagree.teledrive.core.files.MimeTypes
                    .fromFileName(file.name),
                file.name
            )
            state.browserNote = when (result) {
                is com.drdisagree.teledrive.presentation.platform
                    .FileShareResult.Copied ->
                    "Copied " + file.name + " — paste it anywhere"
                com.drdisagree.teledrive.presentation.platform
                    .FileShareResult.Empty ->
                    "Nothing to copy for " + file.name
                com.drdisagree.teledrive.presentation.platform
                    .FileShareResult.Failed ->
                    "Couldn't copy " + file.name
            }
        }
    }

    @Composable
    fun rowContextMenu(
        row: ArchiveRow,
        expanded: Boolean,
        onDismiss: () -> Unit
    ) {
        ArchiveRowContextMenu(
            expanded = expanded,
            onDismiss = onDismiss,
            isFolder = row is ArchiveRow.Folder,
            selected = state.isRowSelected(row),
            onOpen = { openRow(row) },
            onExtract = { extractRow(row) },
            onDownload = { downloadRow(row) },
            onCopyFile = (row as? ArchiveRow.Entry)?.let { entryRow ->
                { copyEntryFile(entryRow.info) }
            },
            onCopyName = {
                clipboard.setText(
                    AnnotatedString(
                        when (row) {
                            is ArchiveRow.Folder -> row.name
                            is ArchiveRow.Entry ->
                                row.info.path.substringAfterLast('/')
                        }
                    )
                )
            },
            onCopyPath = {
                clipboard.setText(
                    AnnotatedString(
                        when (row) {
                            is ArchiveRow.Folder -> row.path
                            is ArchiveRow.Entry -> row.info.path
                        }
                    )
                )
            },
            onToggleSelect = { state.toggleRowSelection(row) }
        )
    }

    // Ctrl+scroll layout zoom, like Gallery/Files: the whole
    // listing scales (grid tiles, list rows, details columns).
    val baseDensity = LocalDensity.current
    Column(
        modifier = modifier.pinchZoom(
            onZoomIn = { state.zoomLayout(1.15f) },
            onZoomOut = { state.zoomLayout(1f / 1.15f) }
        )
    ) {
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = baseDensity.density * state.layoutZoom,
            fontScale = baseDensity.fontScale
        )
    ) {
    when (state.layout) {
        ViewMode.GRID -> {
            DesktopVerticalScrollContainer(
                state = gridState, modifier = Modifier.fillMaxSize(), showEdgeControls = false
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    // GridCells.Adaptive(150.dp) with 16.dp content
                    // padding and 8.dp spacing: derive the column count
                    // the keyboard steps by from the real width.
                    val columns = ((maxWidth - 24.dp) / 158.dp)
                        .toInt().coerceAtLeast(1)
                    val keyboard = rememberKeyboardCollection(gridState, columns) {
                        it in rows.indices
                    }
                    val dragSelect = rememberDragSelect(
                        gridState = gridState,
                        onStart = state::startRangeSelection,
                        onRange = { range -> state.extendRangeSelection(rows, range) },
                        onEnd = state::endRangeSelection,
                        selectionMode = state.selection.isNotEmpty(),
                        isItem = { it in rows.indices },
                        onBandStart = bandSelection::start,
                        onBandHits = { hits -> bandSelection.hits(rowPaths(hits)) },
                        onBandEnd = bandSelection::end,
                        onEmptyClick = state::clearSelection
                    )
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(150.dp),
                        modifier = Modifier.fillMaxSize()
                            .middleMouseAutoscroll(gridState)
                            .keyboardCollection(keyboard, rows.size, shortcuts(0))
                            .then(dragSelect),
                        // Bottom reserve clears the toast, so the
                        // last row is never cut at any zoom.
                        contentPadding = PaddingValues(
                            start = 16.dp, end = 16.dp,
                            top = 8.dp, bottom = 24.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        gridItemsIndexed(rows, key = { _, row ->
                            when (row) {
                                is ArchiveRow.Folder -> "folder:${row.path}"
                                is ArchiveRow.Entry -> "entry:${row.info.path}"
                            }
                        }) { index, row ->
                            var menuOpen by remember(row) {
                                mutableStateOf(false)
                            }
                            Box {
                                ArchiveGridCell(
                                    number = index + 1,
                                    row = row,
                                    state = state,
                                    selected = state.isRowSelected(row),
                                    onClick = { openRow(row) },
                                    onMore = { menuOpen = true },
                                    modifier = rowModifier(
                                        index, keyboard, index
                                    ).onDesktopContextClick {
                                        menuOpen = true
                                    }
                                )
                                rowContextMenu(row, menuOpen) {
                                    menuOpen = false
                                }
                            }
                        }
                    }
                }
            }
        }

        ViewMode.LIST, ViewMode.DETAILS -> {
            val headerOffset = if (state.layout == ViewMode.DETAILS) 1 else 0
            val keyboard = rememberKeyboardCollection(listState) {
                (it - headerOffset) in rows.indices
            }
            val dragSelect = rememberDragSelect(
                listState = listState,
                onStart = state::startRangeSelection,
                onRange = { range ->
                    state.extendRangeSelection(
                        rows,
                        (range.first - headerOffset)..(range.last - headerOffset)
                    )
                },
                onEnd = state::endRangeSelection,
                selectionMode = state.selection.isNotEmpty(),
                isItem = { (it - headerOffset) in rows.indices },
                onBandStart = bandSelection::start,
                onBandHits = { hits ->
                    bandSelection.hits(rowPaths(hits.map { it - headerOffset }))
                },
                onBandEnd = bandSelection::end,
                onEmptyClick = state::clearSelection
            )
            DesktopVerticalScrollContainer(
                state = listState, modifier = Modifier.fillMaxSize(), showEdgeControls = false
            ) {
              BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                // At zoom the effective dp width shrinks; drop the
                // widest optional columns instead of clipping
                // Modified off-screen (2.1.7 details zoom).
                val showPacked = maxWidth >= 760.dp
                val showModified = maxWidth >= 620.dp
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize()
                        .middleMouseAutoscroll(listState)
                        .keyboardCollection(
                            keyboard, rows.size + headerOffset, shortcuts(headerOffset)
                        )
                        .then(dragSelect),
                    // Bottom reserve clears the toast, so the
                        // last row is never cut at any zoom.
                        contentPadding = PaddingValues(
                            start = 16.dp, end = 16.dp,
                            top = 8.dp, bottom = 24.dp
                        )
                ) {
                    if (state.layout == ViewMode.DETAILS) {
                        item(key = "details-header") { ArchiveDetailsHeader(showPacked, showModified) }
                    }
                    itemsIndexed(rows, key = { _, row ->
                        when (row) {
                            is ArchiveRow.Folder -> "folder:${row.path}"
                            is ArchiveRow.Entry -> "entry:${row.info.path}"
                        }
                    }) { index, row ->
                        var menuOpen by remember(row) {
                            mutableStateOf(false)
                        }
                        val rowMod = rowModifier(
                            index, keyboard, index + headerOffset
                        ).onDesktopContextClick { menuOpen = true }
                        Box {
                        when (row) {
                            is ArchiveRow.Folder -> ArchiveFolderRow(
                                name = row.name,
                                onClick = { state.openFolder(row.path) },
                                selected = state.isRowSelected(row),
                                modifier = rowMod,
                                summary = state.folderSummary(row.path),
                                onMore = { menuOpen = true }
                            )

                            is ArchiveRow.Entry -> if (state.layout == ViewMode.DETAILS) {
                                LaunchedEffect(row.info.path, state.thumbnailEpoch) {
                                    while (state.thumbnailAutoWanted(
                                            row.info
                                        ) && state.thumbnailFor(
                                            row.info
                                        ) == null
                                    ) {
                                        state.requestThumbnail(row.info)
                                        delay(31_000)
                                    }
                                }
                                ArchiveDetailsRow(
                                    number = index + 1,
                                    entry = row.info,
                                    thumbnail = state.thumbnailFor(row.info),
                                    selected = row.info.path in state.selection,
                                    onToggleSelection = {
                                        state.toggleSelection(row.info.path)
                                    },
                                    onOpen = { openRow(row) },
                                    onExtract = { extractEntry(row.info) },
                                    onMore = { menuOpen = true },
                                    modifier = rowMod,
                                    showPacked = showPacked,
                                    showModified = showModified
                                )
                            } else {
                                LaunchedEffect(row.info.path, state.thumbnailEpoch) {
                                    while (state.thumbnailAutoWanted(
                                            row.info
                                        ) && state.thumbnailFor(
                                            row.info
                                        ) == null
                                    ) {
                                        state.requestThumbnail(row.info)
                                        delay(31_000)
                                    }
                                }
                                ArchiveEntryRow(
                                    number = index + 1,
                                    entry = row.info,
                                    thumbnail = state.thumbnailFor(row.info),
                                    showFullPath = state.query.isNotBlank(),
                                    selected = row.info.path in state.selection,
                                    onToggleSelection = {
                                        state.toggleSelection(row.info.path)
                                    },
                                    onOpen = { openRow(row) },
                                    onExtract = { extractEntry(row.info) },
                                    onMore = { menuOpen = true },
                                    modifier = rowMod
                                )
                            }
                        }
                        rowContextMenu(row, menuOpen) { menuOpen = false }
                        }
                    }
                }
              }
            }
        }
    }
    }
    }
    }
}

@Composable
private fun ArchiveGridCell(
    number: Int,
    row: ArchiveRow,
    state: ArchiveBrowserState,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMore: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                shape = MaterialTheme.shapes.medium
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Fixed 4:3 stage whether or not a thumbnail has landed:
        // cells changing height as thumbnails arrive (and on layout
        // switches) was the overlap/ghosting in the grid.
        // Cache read in composition; queueing from an effect
        // (2.1.9), re-asked after the failure-retry pause.
        val entryInfo = (row as? ArchiveRow.Entry)?.info
        if (entryInfo != null) {
            LaunchedEffect(entryInfo.path, state.thumbnailEpoch) {
                while (state.thumbnailAutoWanted(entryInfo) &&
                    state.thumbnailFor(entryInfo) == null
                ) {
                    state.requestThumbnail(entryInfo)
                    delay(31_000)
                }
            }
        }
        val thumbnail = entryInfo?.let { state.thumbnailFor(it) }
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (row is ArchiveRow.Entry) {
                ArchiveEntryIcon(row.info.path, tileDp = 72f)
            } else {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = com.drdisagree.teledrive.presentation
                        .components.FolderIconColor
                )
            }
            // Android thumbnail pills, inside archives too
            // (2.1.5: "they should be here too"): number first,
            // kind word beside it, top-left over the stage.
            ArchivePills(
                number = number,
                kind = when (row) {
                    is ArchiveRow.Folder -> "FOLDER"
                    is ArchiveRow.Entry -> archiveKindWord(row.info.path)
                },
                modifier = Modifier.align(Alignment.TopStart)
                    .padding(4.dp)
            )
            // Single-entry doors in grid too (2.1.12): the More
            // button sits opposite the pills, never over them.
            TooltipIconButton(
                tooltip = "Entry actions",
                onClick = onMore,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Entry actions"
                )
            }
        }
        Text(
            text = when (row) {
                is ArchiveRow.Folder -> row.name
                is ArchiveRow.Entry -> row.info.path.substringAfterLast('/')
            },
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (row is ArchiveRow.Entry) {
            Text(
                text = Formatters.bytes(row.info.sizeBytes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ArchiveDetailsHeader(showPacked: Boolean = true, showModified: Boolean = true) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Same fixed slots as ArchiveDetailsRow, so every column
        // head sits exactly over its column at any zoom.
        Spacer(Modifier.width(188.dp))
        Text(
            text = stringResource(DesktopRes.string.archive_details_name),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
        )
        Text(
            text = stringResource(DesktopRes.string.archive_details_type),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(70.dp)
        )
        Text(
            text = stringResource(DesktopRes.string.archive_details_size),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(90.dp)
        )
        if (showPacked) Text(
            text = stringResource(DesktopRes.string.archive_details_packed),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(90.dp)
        )
        if (showModified) Text(
            text = stringResource(DesktopRes.string.archive_details_modified),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.weight(0.8f)
        )
        // Reserve the extract + More buttons' width so the
        // Modified column stays over its values (2.1.12).
        Spacer(Modifier.width(96.dp))
    }
}

@Composable
private fun ArchiveDetailsRow(
    number: Int,
    entry: ArchiveEntryInfo,
    thumbnail: androidx.compose.ui.graphics.ImageBitmap? = null,
    selected: Boolean,
    onToggleSelection: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    showPacked: Boolean = true,
    showModified: Boolean = true,
    onExtract: () -> Unit = {},
    onMore: () -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth().height(52.dp).clipToBounds()
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
            )
            .clickable(onClick = onOpen)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = selected,
            onCheckedChange = { onToggleSelection() },
            modifier = Modifier.size(40.dp)
        )
        Box(
            modifier = Modifier.size(36.dp),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(36.dp)
                )
            } else {
                ArchiveEntryIcon(entry.path, tileDp = 36f)
            }
        }
        Box(modifier = Modifier.width(112.dp).padding(start = 8.dp)) {
            ArchivePills(
                number = number,
                kind = archiveKindWord(entry.path)
            )
        }
        Text(
            text = entry.path.substringAfterLast('/'),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
        )
        Text(
            text = entry.path.substringAfterLast('.', "").uppercase(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(70.dp)
        )
        Text(
            text = Formatters.bytes(entry.sizeBytes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(90.dp)
        )
        if (showPacked) Text(
            text = if (entry.compressedBytes > 0) {
                Formatters.bytes(entry.compressedBytes)
            } else {
                "—"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(90.dp)
        )
        if (showModified) Text(
            text = entry.modifiedAtMillis?.let {
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))
            } ?: "—",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.weight(0.8f)
        )
        // Single-entry extract + actions in Details too (2.1.12),
        // after the columns so nothing shifts.
        TooltipIconButton(
            tooltip = stringResource(
                DesktopRes.string.archive_extract_entry
            ),
            onClick = onExtract
        ) {
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = stringResource(
                    DesktopRes.string.archive_extract_entry
                )
            )
        }
        TooltipIconButton(tooltip = "Entry actions", onClick = onMore) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Entry actions"
            )
        }
    }
}

/** Right-click / More menu for one archive row, every layout. */
@Composable
private fun ArchiveRowContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isFolder: Boolean,
    selected: Boolean,
    onOpen: () -> Unit,
    onExtract: () -> Unit,
    onDownload: () -> Unit,
    onCopyFile: (() -> Unit)?,
    onCopyName: () -> Unit,
    onCopyPath: () -> Unit,
    onToggleSelect: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(min = 220.dp, max = 320.dp)
    ) {
        CompactMenuItem(
            text = { Text(if (isFolder) "Open folder" else "Open") },
            icon = if (isFolder) {
                Icons.Filled.Folder
            } else {
                Icons.AutoMirrored.Filled.InsertDriveFile
            },
            onClick = {
                onDismiss()
                onOpen()
            }
        )
        CompactMenuItem(
            text = {
                Text(
                    stringResource(
                        DesktopRes.string.archive_extract_entry
                    ) + "…"
                )
            },
            icon = Icons.Filled.Download,
            onClick = {
                onDismiss()
                onExtract()
            }
        )
        CompactMenuItem(
            text = { Text("Download to Downloads") },
            icon = Icons.Filled.Download,
            onClick = {
                onDismiss()
                onDownload()
            }
        )
        if (onCopyFile != null) {
            CompactMenuItem(
                text = { Text("Copy file") },
                icon = Icons.Filled.ContentCopy,
                onClick = {
                    onDismiss()
                    onCopyFile()
                }
            )
        }
        CompactMenuItem(
            text = { Text("Copy name") },
            icon = Icons.Filled.ContentCopy,
            onClick = {
                onDismiss()
                onCopyName()
            }
        )
        CompactMenuItem(
            text = { Text("Copy path in archive") },
            icon = Icons.Filled.ContentCopy,
            onClick = {
                onDismiss()
                onCopyPath()
            }
        )
        CompactMenuItem(
            text = { Text(if (selected) "Deselect" else "Select") },
            icon = if (selected) {
                Icons.Filled.Deselect
            } else {
                Icons.Filled.Check
            },
            onClick = {
                onDismiss()
                onToggleSelect()
            }
        )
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
                .reportTextInputFocus()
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
                .reportTextInputFocus()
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
