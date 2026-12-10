package com.drdisagree.teledrive.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_loading
import com.drdisagree.teledrive.resources.picker_choose_files
import com.drdisagree.teledrive.resources.picker_deselect_all
import com.drdisagree.teledrive.resources.picker_files_mode_title
import com.drdisagree.teledrive.resources.picker_filter_all
import com.drdisagree.teledrive.resources.picker_filter_archives
import com.drdisagree.teledrive.resources.picker_filter_audio
import com.drdisagree.teledrive.resources.picker_filter_documents
import com.drdisagree.teledrive.resources.picker_filter_files
import com.drdisagree.teledrive.resources.picker_filter_folders
import com.drdisagree.teledrive.resources.picker_filter_images
import com.drdisagree.teledrive.resources.picker_filter_other
import com.drdisagree.teledrive.resources.picker_filter_videos
import com.drdisagree.teledrive.resources.picker_folder_mode_title
import com.drdisagree.teledrive.resources.picker_grid_view
import com.drdisagree.teledrive.resources.picker_list_view
import com.drdisagree.teledrive.resources.picker_no_items
import com.drdisagree.teledrive.resources.picker_search_files
import com.drdisagree.teledrive.resources.picker_select_all
import com.drdisagree.teledrive.resources.picker_select_current_folder
import com.drdisagree.teledrive.resources.picker_selected_count
import com.drdisagree.teledrive.resources.picker_show_hidden
import com.drdisagree.teledrive.resources.picker_sort
import com.drdisagree.teledrive.resources.picker_sort_ascending
import com.drdisagree.teledrive.resources.picker_sort_descending
import com.drdisagree.teledrive.resources.picker_sort_modified
import com.drdisagree.teledrive.resources.picker_sort_name
import com.drdisagree.teledrive.resources.picker_sort_size
import com.drdisagree.teledrive.resources.picker_sort_type
import com.drdisagree.teledrive.resources.picker_up
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

/** What the built-in desktop picker is choosing (parity item 30). */
internal enum class DesktopPickerMode { FILES, FOLDER }

internal enum class DesktopPickerSort { NAME, SIZE, MODIFIED, TYPE }

internal enum class DesktopPickerFilter {
    ALL, FILES, FOLDERS, IMAGES, VIDEOS, AUDIO, DOCUMENTS, ARCHIVES, OTHER
}

private val IMAGE_EXTENSIONS = setOf(
    "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif", "svg", "tiff"
)
private val VIDEO_EXTENSIONS = setOf(
    "mp4", "mkv", "avi", "mov", "webm", "wmv", "flv", "m4v", "3gp", "ts"
)
private val AUDIO_EXTENSIONS = setOf(
    "mp3", "wav", "flac", "ogg", "m4a", "aac", "opus", "wma"
)
private val DOCUMENT_EXTENSIONS = setOf(
    "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "rtf",
    "odt", "ods", "odp", "epub", "csv", "html", "htm"
)
private val ARCHIVE_EXTENSIONS = setOf(
    "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso", "apk"
)

internal fun pickerFilterOf(file: File): DesktopPickerFilter {
    if (file.isDirectory) return DesktopPickerFilter.FOLDERS
    return when (file.extension.lowercase()) {
        in IMAGE_EXTENSIONS -> DesktopPickerFilter.IMAGES
        in VIDEO_EXTENSIONS -> DesktopPickerFilter.VIDEOS
        in AUDIO_EXTENSIONS -> DesktopPickerFilter.AUDIO
        in DOCUMENT_EXTENSIONS -> DesktopPickerFilter.DOCUMENTS
        in ARCHIVE_EXTENSIONS -> DesktopPickerFilter.ARCHIVES
        else -> DesktopPickerFilter.OTHER
    }
}

private fun pickerEntryIcon(file: File): ImageVector = when (pickerFilterOf(file)) {
    DesktopPickerFilter.FOLDERS -> Icons.Filled.Folder
    DesktopPickerFilter.IMAGES -> Icons.Outlined.Image
    DesktopPickerFilter.VIDEOS -> Icons.Filled.Movie
    DesktopPickerFilter.AUDIO -> Icons.Filled.Audiotrack
    DesktopPickerFilter.DOCUMENTS -> Icons.Outlined.Description
    DesktopPickerFilter.ARCHIVES -> Icons.Filled.Archive
    else -> Icons.AutoMirrored.Filled.InsertDriveFile
}

/**
 * Built-in upload picker (parity item 30): browse any drive, search the
 * open folder, filter by kind, sort, toggle hidden files and grid/list,
 * tick files (or take the open folder), and confirm. It remembers the
 * last folder across sessions, answers the keyboard (arrows move,
 * Enter opens/ticks, Backspace goes up, typing jumps by name), and a
 * mouse drag paints a multi-selection. It feeds the same pick
 * callbacks as the Windows native picker, so every upload entry point
 * works unchanged.
 */
@Composable
internal fun DesktopUploadPickerDialog(
    mode: DesktopPickerMode,
    multiSelect: Boolean,
    initialDirectory: File,
    onPicked: (List<File>) -> Unit,
    onCancel: () -> Unit
) {
    var currentDir by remember {
        mutableStateOf(PickerMemory.lastDirectory() ?: initialDirectory)
    }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DesktopPickerFilter.ALL) }
    var sort by remember { mutableStateOf(DesktopPickerSort.NAME) }
    var sortAscending by remember { mutableStateOf(true) }
    var sortExpanded by remember { mutableStateOf(false) }
    var showHidden by remember { mutableStateOf(false) }
    var gridView by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<File>?>(null) }
    var focusedIndex by remember { mutableStateOf(0) }
    var searchFocused by remember { mutableStateOf(false) }
    var typeAhead by remember { mutableStateOf("") }
    var typeAheadAt by remember { mutableStateOf(0L) }
    var containerWidthPx by remember { mutableStateOf(0) }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val listFocusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { listFocusRequester.requestFocus() }

    LaunchedEffect(currentDir, showHidden) {
        entries = null
        entries = withContext(Dispatchers.IO) {
            currentDir.listFiles()
                ?.filter { showHidden || (!it.isHidden && !it.name.startsWith(".")) }
                ?.filter { mode == DesktopPickerMode.FILES || it.isDirectory }
                .orEmpty()
        }
    }

    val visible = remember(entries, search, filter, sort, sortAscending) {
        val base = entries.orEmpty().filter { file ->
            (search.isBlank() || file.name.contains(search, ignoreCase = true)) &&
                when (filter) {
                    DesktopPickerFilter.ALL -> true
                    DesktopPickerFilter.FILES -> file.isFile
                    else -> file.isDirectory || pickerFilterOf(file) == filter
                }
        }
        val comparator = when (sort) {
            DesktopPickerSort.NAME -> compareBy<File> { it.name.lowercase() }
            DesktopPickerSort.SIZE -> compareBy<File> { if (it.isDirectory) -1L else it.length() }
            DesktopPickerSort.MODIFIED -> compareBy<File> { it.lastModified() }
            DesktopPickerSort.TYPE -> compareBy<File> {
                if (it.isDirectory) "" else it.extension.lowercase()
            }.thenBy { it.name.lowercase() }
        }
        val sorted = base.sortedWith(
            compareByDescending<File> { it.isDirectory }.then(
                if (sortAscending) comparator else comparator.reversed()
            )
        )
        sorted
    }
    val visibleFiles = visible.filter { it.isFile }
    val allVisibleSelected = visibleFiles.isNotEmpty() &&
        visibleFiles.all { it.absolutePath in selected }

    fun toggle(file: File) {
        selected = if (file.absolutePath in selected) {
            selected - file.absolutePath
        } else if (multiSelect) {
            selected + file.absolutePath
        } else {
            setOf(file.absolutePath)
        }
    }

    fun openDir(dir: File) {
        currentDir = dir
        search = ""
        focusedIndex = 0
        typeAhead = ""
        PickerMemory.remember(dir)
    }

    fun moveFocus(delta: Int) {
        if (visible.isEmpty()) return
        focusedIndex = (focusedIndex + delta).coerceIn(0, visible.lastIndex)
        scope.launch {
            if (gridView) {
                gridState.scrollToItem(focusedIndex)
            } else {
                listState.scrollToItem(focusedIndex)
            }
        }
    }

    fun activateFocused() {
        val file = visible.getOrNull(focusedIndex) ?: return
        if (file.isDirectory) openDir(file) else toggle(file)
    }

    fun typeAheadJump(char: Char) {
        val now = System.currentTimeMillis()
        typeAhead = if (now - typeAheadAt > TYPE_AHEAD_RESET_MS) {
            char.toString()
        } else {
            typeAhead + char
        }
        typeAheadAt = now
        val match = visible.indexOfFirst {
            it.name.startsWith(typeAhead, ignoreCase = true)
        }
        if (match >= 0) {
            focusedIndex = match
            scope.launch {
                if (gridView) gridState.scrollToItem(match) else listState.scrollToItem(match)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.width(760.dp).heightIn(max = 720.dp),
        title = {
            Text(
                stringResource(
                    if (mode == DesktopPickerMode.FOLDER) {
                        Res.string.picker_folder_mode_title
                    } else {
                        Res.string.picker_files_mode_title
                    }
                )
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Drive row: every filesystem root stays reachable.
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    File.listRoots().forEach { root ->
                        FilterChip(
                            selected = currentDir.absolutePath.startsWith(root.absolutePath),
                            onClick = { openDir(root) },
                            label = { Text(root.absolutePath) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.picker_up),
                        onClick = { currentDir.parentFile?.let { openDir(it) } },
                        enabled = currentDir.parentFile != null
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.picker_up)
                        )
                    }
                    Text(
                        text = currentDir.absolutePath,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (mode == DesktopPickerMode.FILES && multiSelect) {
                        TooltipIconButton(
                            tooltip = stringResource( if (allVisibleSelected) { Res.string.picker_deselect_all } else { Res.string.picker_select_all } ),
                            onClick = {
                                selected = if (allVisibleSelected) {
                                    selected - visibleFiles.map { it.absolutePath }.toSet()
                                } else {
                                    selected + visibleFiles.map { it.absolutePath }
                                }
                            }
                        ) {
                            Icon(
                                if (allVisibleSelected) {
                                    Icons.Filled.Deselect
                                } else {
                                    Icons.Filled.SelectAll
                                },
                                contentDescription = stringResource(
                                    if (allVisibleSelected) {
                                        Res.string.picker_deselect_all
                                    } else {
                                        Res.string.picker_select_all
                                    }
                                )
                            )
                        }
                    }
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.picker_show_hidden),
                        onClick = { showHidden = !showHidden }) {
                        Icon(
                            if (showHidden) {
                                Icons.Filled.Visibility
                            } else {
                                Icons.Filled.VisibilityOff
                            },
                            contentDescription = stringResource(Res.string.picker_show_hidden)
                        )
                    }
                    TooltipIconButton(
                        tooltip = stringResource( if (gridView) { Res.string.picker_list_view } else { Res.string.picker_grid_view } ),
                        onClick = { gridView = !gridView }) {
                        Icon(
                            if (gridView) Icons.Filled.ViewList else Icons.Filled.GridView,
                            contentDescription = stringResource(
                                if (gridView) {
                                    Res.string.picker_list_view
                                } else {
                                    Res.string.picker_grid_view
                                }
                            )
                        )
                    }
                    Box {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.picker_sort),
                            onClick = { sortExpanded = true }) {
                            Icon(
                                Icons.AutoMirrored.Filled.Sort,
                                contentDescription = stringResource(Res.string.picker_sort)
                            )
                        }
                        DropdownMenu(
                            expanded = sortExpanded,
                            onDismissRequest = { sortExpanded = false }
                        ) {
                            listOf(
                                DesktopPickerSort.NAME to Res.string.picker_sort_name,
                                DesktopPickerSort.SIZE to Res.string.picker_sort_size,
                                DesktopPickerSort.MODIFIED to Res.string.picker_sort_modified,
                                DesktopPickerSort.TYPE to Res.string.picker_sort_type
                            ).forEach { (value, label) ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(label)) },
                                    onClick = {
                                        sort = value
                                        sortExpanded = false
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (sortAscending) {
                                                Res.string.picker_sort_ascending
                                            } else {
                                                Res.string.picker_sort_descending
                                            }
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (sortAscending) {
                                            Icons.Filled.ArrowUpward
                                        } else {
                                            Icons.Filled.ArrowDownward
                                        },
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    sortAscending = !sortAscending
                                    sortExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(stringResource(Res.string.picker_search_files)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                        .onFocusChanged { searchFocused = it.isFocused }
                )
                if (mode == DesktopPickerMode.FILES) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            DesktopPickerFilter.ALL to Res.string.picker_filter_all,
                            DesktopPickerFilter.FILES to Res.string.picker_filter_files,
                            DesktopPickerFilter.FOLDERS to Res.string.picker_filter_folders,
                            DesktopPickerFilter.IMAGES to Res.string.picker_filter_images,
                            DesktopPickerFilter.VIDEOS to Res.string.picker_filter_videos,
                            DesktopPickerFilter.AUDIO to Res.string.picker_filter_audio,
                            DesktopPickerFilter.DOCUMENTS to Res.string.picker_filter_documents,
                            DesktopPickerFilter.ARCHIVES to Res.string.picker_filter_archives,
                            DesktopPickerFilter.OTHER to Res.string.picker_filter_other
                        ).forEach { (value, label) ->
                            FilterChip(
                                selected = filter == value,
                                onClick = { filter = value },
                                label = { Text(stringResource(label)) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(360.dp)
                        .onSizeChanged { containerWidthPx = it.width }
                        .focusRequester(listFocusRequester)
                        .focusable()
                        .onPreviewKeyEvent { event ->
                            if (searchFocused || event.type != KeyEventType.KeyDown) {
                                return@onPreviewKeyEvent false
                            }
                            val columns = if (gridView) {
                                (containerWidthPx / GRID_CELL_PX).coerceAtLeast(1)
                            } else {
                                1
                            }
                            when (event.key) {
                                Key.DirectionDown -> { moveFocus(columns); true }
                                Key.DirectionUp -> { moveFocus(-columns); true }
                                Key.DirectionRight -> { moveFocus(1); true }
                                Key.DirectionLeft -> { moveFocus(-1); true }
                                Key.PageDown -> { moveFocus(columns * PAGE_ROWS); true }
                                Key.PageUp -> { moveFocus(-columns * PAGE_ROWS); true }
                                Key.MoveHome -> { moveFocus(-visible.size); true }
                                Key.MoveEnd -> { moveFocus(visible.size); true }
                                Key.Enter, Key.NumPadEnter -> { activateFocused(); true }
                                Key.Spacebar -> {
                                    visible.getOrNull(focusedIndex)
                                        ?.takeIf { it.isFile }
                                        ?.let { toggle(it) }
                                    true
                                }

                                Key.Backspace -> {
                                    currentDir.parentFile?.let { openDir(it) }
                                    true
                                }

                                else -> {
                                    val char = pickerTypeAheadChar(event.key)
                                    if (char != null &&
                                        !event.isCtrlPressed && !event.isMetaPressed &&
                                        !event.isAltPressed
                                    ) {
                                        typeAheadJump(char)
                                        true
                                    } else {
                                        false
                                    }
                                }
                            }
                        }
                        .pointerInput(visible, gridView, multiSelect, mode) {
                            if (!multiSelect || mode != DesktopPickerMode.FILES) {
                                return@pointerInput
                            }
                            fun indexAt(position: Offset): Int? =
                                if (gridView) {
                                    gridState.layoutInfo.visibleItemsInfo
                                        .firstOrNull { item ->
                                            position.x >= item.offset.x &&
                                                position.x <= item.offset.x + item.size.width &&
                                                position.y >= item.offset.y &&
                                                position.y <= item.offset.y + item.size.height
                                        }?.index
                                } else {
                                    listState.layoutInfo.visibleItemsInfo
                                        .firstOrNull { item ->
                                            position.y >= item.offset &&
                                                position.y <= item.offset + item.size
                                        }?.index
                                }
                            awaitEachGesture {
                                val down = awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                val anchor = indexAt(down.position)
                                    ?: return@awaitEachGesture
                                // A plain click must stay a click: only a
                                // real drag past the touch slop paints.
                                var dragging = false
                                var total = Offset.Zero
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes
                                        .firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    total += change.positionChange()
                                    if (!dragging &&
                                        (abs(total.x) > viewConfiguration.touchSlop ||
                                            abs(total.y) > viewConfiguration.touchSlop)
                                    ) {
                                        dragging = true
                                    }
                                    if (dragging) {
                                        change.consume()
                                        val current = indexAt(change.position) ?: anchor
                                        focusedIndex = current
                                        val range = if (anchor <= current) {
                                            anchor..current
                                        } else {
                                            current..anchor
                                        }
                                        val painted = range.mapNotNull {
                                            visible.getOrNull(it)
                                        }.filter { it.isFile }
                                            .map { it.absolutePath }
                                        selected = selected + painted
                                    }
                                }
                            }
                        }
                ) {
                    when {
                        entries == null -> Text(
                            stringResource(Res.string.common_loading),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        visible.isEmpty() -> Text(
                            stringResource(Res.string.picker_no_items),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        gridView -> LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 120.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            gridItemsIndexed(
                                visible,
                                key = { _, file -> file.absolutePath }
                            ) { index, file ->
                                Column(
                                    modifier = Modifier
                                        .background(
                                            if (index == focusedIndex) {
                                                MaterialTheme.colorScheme
                                                    .secondaryContainer.copy(alpha = 0.55f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                                    .copy(alpha = 0f)
                                            }
                                        )
                                        .clickable {
                                            focusedIndex = index
                                            if (file.isDirectory) openDir(file) else toggle(file)
                                        }
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        pickerEntryIcon(file),
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (file.isFile && mode == DesktopPickerMode.FILES) {
                                        Checkbox(
                                            checked = file.absolutePath in selected,
                                            onCheckedChange = { toggle(file) }
                                        )
                                    }
                                }
                            }
                        }

                        else -> LazyColumn(state = listState) {
                            itemsIndexed(
                                visible,
                                key = { _, file -> file.absolutePath }
                            ) { index, file ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (index == focusedIndex) {
                                                MaterialTheme.colorScheme
                                                    .secondaryContainer.copy(alpha = 0.55f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                                    .copy(alpha = 0f)
                                            }
                                        )
                                        .clickable {
                                            focusedIndex = index
                                            if (file.isDirectory) openDir(file) else toggle(file)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (file.isFile && mode == DesktopPickerMode.FILES) {
                                        Checkbox(
                                            checked = file.absolutePath in selected,
                                            onCheckedChange = { toggle(file) }
                                        )
                                    }
                                    Icon(
                                        pickerEntryIcon(file),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (file.isFile) {
                                            Text(
                                                text = Formatters.bytes(file.length()) +
                                                    " · " + Formatters.date(file.lastModified()),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (mode == DesktopPickerMode.FILES && selected.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(Res.string.picker_selected_count, selected.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = mode == DesktopPickerMode.FOLDER || selected.isNotEmpty(),
                onClick = {
                    PickerMemory.remember(currentDir)
                    if (mode == DesktopPickerMode.FOLDER) {
                        onPicked(listOf(currentDir))
                    } else {
                        onPicked(selected.map { File(it) })
                    }
                }
            ) {
                Text(
                    stringResource(
                        if (mode == DesktopPickerMode.FOLDER) {
                            Res.string.picker_select_current_folder
                        } else {
                            Res.string.picker_choose_files
                        }
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(Res.string.common_cancel))
            }
        }
    )
}

private const val TYPE_AHEAD_RESET_MS = 900L
private const val PAGE_ROWS = 8

/** Rough grid column width in px, for arrow-key row jumps. */
private const val GRID_CELL_PX = 140

/** The character a key types for type-ahead, or null for non-printing keys. */
internal fun pickerTypeAheadChar(key: Key): Char? = when (key) {
    Key.A -> 'a'; Key.B -> 'b'; Key.C -> 'c'; Key.D -> 'd'; Key.E -> 'e'
    Key.F -> 'f'; Key.G -> 'g'; Key.H -> 'h'; Key.I -> 'i'; Key.J -> 'j'
    Key.K -> 'k'; Key.L -> 'l'; Key.M -> 'm'; Key.N -> 'n'; Key.O -> 'o'
    Key.P -> 'p'; Key.Q -> 'q'; Key.R -> 'r'; Key.S -> 's'; Key.T -> 't'
    Key.U -> 'u'; Key.V -> 'v'; Key.W -> 'w'; Key.X -> 'x'; Key.Y -> 'y'
    Key.Z -> 'z'
    Key.Zero -> '0'; Key.One -> '1'; Key.Two -> '2'; Key.Three -> '3'
    Key.Four -> '4'; Key.Five -> '5'; Key.Six -> '6'; Key.Seven -> '7'
    Key.Eight -> '8'; Key.Nine -> '9'
    Key.Period -> '.'; Key.Minus -> '-'
    else -> null
}
