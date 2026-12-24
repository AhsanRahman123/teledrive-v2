package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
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
import com.drdisagree.teledrive.resources.common_close
import com.drdisagree.teledrive.resources.common_create
import com.drdisagree.teledrive.resources.common_folder_name
import com.drdisagree.teledrive.resources.common_loading
import com.drdisagree.teledrive.resources.common_refresh
import com.drdisagree.teledrive.resources.files_new_folder
import com.drdisagree.teledrive.resources.picker_folder_create_failed
import com.drdisagree.teledrive.resources.picker_go_bottom
import com.drdisagree.teledrive.resources.picker_go_top
import com.drdisagree.teledrive.resources.picker_counts_scope
import com.drdisagree.teledrive.resources.picker_no_matching_files
import com.drdisagree.teledrive.resources.picker_scroll_chips_left
import com.drdisagree.teledrive.resources.picker_scroll_chips_right
import com.drdisagree.teledrive.resources.picker_choose_files
import com.drdisagree.teledrive.resources.picker_tick_folders_hint
import com.drdisagree.teledrive.resources.picker_counting_stopped
import com.drdisagree.teledrive.resources.picker_stop_counting
import com.drdisagree.teledrive.resources.picker_preview_unreadable
import com.drdisagree.teledrive.resources.picker_preview_empty
import com.drdisagree.teledrive.resources.picker_preview
import com.drdisagree.teledrive.resources.picker_counting
import com.drdisagree.teledrive.resources.picker_upload_folders
import com.drdisagree.teledrive.resources.picker_clear_selection
import com.drdisagree.teledrive.resources.picker_folders_mode_title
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import com.drdisagree.teledrive.core.files.FolderSelectionCount
import com.drdisagree.teledrive.core.files.countFolderSelection
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.dialogListMaxHeight
import com.drdisagree.teledrive.presentation.components.windowHeightDp
import com.drdisagree.teledrive.presentation.components.windowWidthDp
import com.drdisagree.teledrive.presentation.components.rememberSelectionAnchor
import com.drdisagree.teledrive.presentation.components.selectionClick
import androidx.compose.ui.input.pointer.isCtrlPressed as pointerCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed as pointerMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed as pointerShiftPressed
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll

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

private fun pickerEntryIcon(file: File): ImageVector =
    if (file.isDirectory) {
        Icons.Filled.Folder
    } else {
        com.drdisagree.teledrive.presentation.components.iconForFamily(
            com.drdisagree.teledrive.core.files.fileIconFamily(
                file.name,
                com.drdisagree.teledrive.core.files.MimeTypes
                    .fromFileName(file.name),
                com.drdisagree.teledrive.domain.model.FileCategory
                    .fromMimeType(
                        com.drdisagree.teledrive.core.files.MimeTypes
                            .fromFileName(file.name)
                    )
            )
        )
    }

/**
 * Colour per type family: the same distinct palette every
 * surface uses, so a type reads the same everywhere.
 */
internal fun pickerEntryColor(file: File): androidx.compose.ui.graphics.Color =
    if (file.isDirectory) {
        com.drdisagree.teledrive.presentation.components.FolderIconColor
    } else {
        com.drdisagree.teledrive.presentation.components.colorForFamily(
            com.drdisagree.teledrive.core.files.fileIconFamily(
                file.name,
                com.drdisagree.teledrive.core.files.MimeTypes
                    .fromFileName(file.name),
                com.drdisagree.teledrive.domain.model.FileCategory
                    .fromMimeType(
                        com.drdisagree.teledrive.core.files.MimeTypes
                            .fromFileName(file.name)
                    )
            )
        )
    }

/**
 * What the picker list shows for one folder. A type chip
 * (Images/Videos/...) puts matching FILES first and keeps folders
 * below for navigation — folders-first sorting buried the matching
 * files under every subfolder, so the chips looked like they only
 * showed folders (field test problem 10).
 */
internal fun pickerVisibleEntries(
    entries: List<File>,
    search: String,
    filter: DesktopPickerFilter,
    sort: DesktopPickerSort,
    sortAscending: Boolean
): List<File> {
    val base = entries.filter { file ->
        (search.isBlank() || file.name.contains(search, ignoreCase = true)) &&
            when (filter) {
                DesktopPickerFilter.ALL -> true
                DesktopPickerFilter.FILES -> file.isFile
                DesktopPickerFilter.FOLDERS -> file.isDirectory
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
    val ordered = if (sortAscending) comparator else comparator.reversed()
    val typeChipActive = filter !in setOf(
        DesktopPickerFilter.ALL,
        DesktopPickerFilter.FILES,
        DesktopPickerFilter.FOLDERS
    )
    return base.sortedWith(
        if (typeChipActive) {
            // Matching files first, folders after for navigation.
            compareBy<File> { it.isDirectory }.then(ordered)
        } else {
            compareByDescending<File> { it.isDirectory }.then(ordered)
        }
    )
}

/** Honest per-chip counts for the open folder (files of that kind). */
internal fun pickerFilterCounts(entries: List<File>): Map<DesktopPickerFilter, Int> {
    val counts = mutableMapOf<DesktopPickerFilter, Int>()
    counts[DesktopPickerFilter.ALL] = entries.size
    counts[DesktopPickerFilter.FILES] = entries.count { it.isFile }
    counts[DesktopPickerFilter.FOLDERS] = entries.count { it.isDirectory }
    for (filter in listOf(
        DesktopPickerFilter.IMAGES,
        DesktopPickerFilter.VIDEOS,
        DesktopPickerFilter.AUDIO,
        DesktopPickerFilter.DOCUMENTS,
        DesktopPickerFilter.ARCHIVES,
        DesktopPickerFilter.OTHER
    )) {
        counts[filter] = entries.count { it.isFile && pickerFilterOf(it) == filter }
    }
    return counts
}

/** A valid new-folder name, trimmed, or null when it cannot be used. */
internal fun pickerNewFolderName(raw: String): String? {
    val name = raw.trim()
    if (name.isEmpty() || name == "." || name == "..") return null
    if (name.any { it in "\\/:*?\"<>|" }) return null
    if (name.endsWith(".") || name.endsWith(" ")) return null
    return name
}

/**
 * Built-in upload picker (parity item 30): browse any drive, search the
 * open folder, filter by kind, sort, toggle hidden files and grid/list,
 * tick files (or take the open folder), and confirm. It remembers the
 * last folder across sessions, answers the keyboard (arrows move,
 * Enter opens/ticks, Backspace goes up, typing jumps by name,
 * Ctrl+A selects all in view, Shift+arrow extends, Esc clears a
 * selection before closing), and selection matches the other
 * surfaces in both pickers: Ctrl+click toggles, Shift+click ranges
 * from the anchor, and a mouse drag paints select or deselect by
 * its first cell. It feeds the same pick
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
    // vc254 preview: counting runs off the UI thread over the ticked
    // folders, token-guarded so a changed selection never shows a stale
    // count; Stop cancels the count, not the selection.
    var previewCount by remember { mutableStateOf<FolderSelectionCount?>(null) }
    var countingPreview by remember { mutableStateOf(false) }
    var countingStopped by remember { mutableStateOf(false) }
    var countJob by remember { mutableStateOf<Job?>(null) }
    val folderModeMulti = mode == DesktopPickerMode.FOLDER && multiSelect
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
    var namingNewFolder by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableStateOf(0) }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val listFocusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(selected, folderModeMulti) {
        countJob?.cancel()
        countingStopped = false
        if (!folderModeMulti || selected.isEmpty()) {
            previewCount = null
            countingPreview = false
            return@LaunchedEffect
        }
        countingPreview = true
        val snapshot = selected.toList()
        val job = scope.launch {
            val result = withContext(Dispatchers.IO) {
                countFolderSelection(
                    snapshot,
                    isCancelled = { !isActive },
                    onProgress = { progress ->
                        scope.launch { if (selected.toList() == snapshot) previewCount = progress }
                    }
                )
            }
            if (selected.toList() == snapshot) {
                if (result != null) previewCount = result
                countingPreview = false
            }
        }
        countJob = job
    }
    LaunchedEffect(Unit) { listFocusRequester.requestFocus() }

    suspend fun loadEntries(dir: File): List<File> = withContext(Dispatchers.IO) {
        dir.listFiles()
            ?.filter { showHidden || (!it.isHidden && !it.name.startsWith(".")) }
            // Files stay visible in folder mode too (dimmed, not
            // pickable): a folder picker that hides every file
            // gives no sense of where you are (Arke/RustDesk show
            // both). Upload mode ticks files AND folders together.
            .orEmpty()
    }

    var loadedDir by remember { mutableStateOf<File?>(null) }
    LaunchedEffect(currentDir, showHidden, refreshTick) {
        if (loadedDir != currentDir) entries = null
        entries = loadEntries(currentDir)
        loadedDir = currentDir
    }

    // Auto-refresh (field test problem 7): a folder created in
    // Explorer/Arke while this picker is open appears on its own —
    // the open folder is re-listed on a short poll and the list
    // updates only when something actually changed.
    LaunchedEffect(currentDir, showHidden) {
        while (true) {
            kotlinx.coroutines.delay(PICKER_REFRESH_POLL_MS)
            val fresh = loadEntries(currentDir)
            val signature = { list: List<File> ->
                list.map { it.absolutePath to (it.length() to it.lastModified()) }.toSet()
            }
            if (entries == null || signature(fresh) != signature(entries.orEmpty())) {
                entries = fresh
            }
        }
    }

    val visible = remember(entries, search, filter, sort, sortAscending) {
        pickerVisibleEntries(entries.orEmpty(), search, filter, sort, sortAscending)
    }
    val filterCounts = remember(entries) { pickerFilterCounts(entries.orEmpty()) }
    val visibleSelectable = visible.filter {
        pickerSelectable(
            it.isDirectory,
            mode == DesktopPickerMode.FOLDER,
            multiSelect
        )
    }
    val allVisibleSelected = visibleSelectable.isNotEmpty() &&
        visibleSelectable.all { it.absolutePath in selected }
    // Window Ctrl+A ownership (live F6): the picker never
    // registered, so Ctrl+A in its search fell through the
    // AWT dispatcher to Files behind (70 selected). Modal
    // registration wins; search focus keeps text meaning.
    com.drdisagree.teledrive.presentation.components
        .RegisterWindowSelectAll(
            modal = true,
            isTextInputFocused = { searchFocused || namingNewFolder }
        ) {
            if (!multiSelect) {
                false
            } else {
                val paths = visibleSelectable
                    .map { it.absolutePath }.toSet()
                selected = if (paths.isNotEmpty() &&
                    selected.containsAll(paths)
                ) {
                    selected - paths
                } else {
                    selected + paths
                }
                true
            }
        }
    // Drag-paint click suppression (live F7): release after a
    // paint drag navigated into the start folder. The drag
    // stamps this; row/checkbox clicks inside the window are
    // the drag's tail, not a click.
    var suppressClickUntilMs by remember { mutableStateOf(0L) }
    fun clickSuppressed(): Boolean =
        System.currentTimeMillis() < suppressClickUntilMs
    val currentSelected by rememberUpdatedState(selected)
    val visibleFolders = visible.filter { it.isDirectory }
    val allVisibleFoldersSelected = visibleFolders.isNotEmpty() &&
        visibleFolders.all { it.absolutePath in selected }

    // Selection parity (2.1.10): Ctrl+click toggles, Shift+click
    // ranges from the anchor, drag paints select/deselect by
    // first cell — the behaviours Files/Gallery/Search/
    // Collections/Trash/archive already have, in BOTH the
    // folder picker and the file picker. Pure rules live in
    // DesktopPickerSelection.kt.
    val selectionAnchor = rememberSelectionAnchor()
    var shiftAnchorIndex by remember { mutableStateOf<Int?>(null) }

    // Anchor indices refer to the current visible list: any
    // change that swaps or reorders it (folder navigation,
    // search, filter, sort, hidden toggle) must forget both
    // anchors, or the next Shift+click / Shift+arrow ranges
    // from a stale index into the new list and silently
    // selects the wrong upload set.
    fun resetSelectionAnchors() {
        selectionAnchor.reset()
        shiftAnchorIndex = null
    }

    fun selectable(file: File): Boolean = pickerSelectable(
        isDirectory = file.isDirectory,
        folderMode = mode == DesktopPickerMode.FOLDER,
        multiSelect = multiSelect
    )

    fun toggle(file: File) {
        selected = pickerToggleSelection(
            selected, file.absolutePath, multiSelect
        )
    }

    fun toggleAt(index: Int) {
        visible.getOrNull(index)
            ?.takeIf { selectable(it) }
            ?.let { toggle(it) }
    }

    fun rangeAt(index: Int) {
        if (!multiSelect) {
            toggleAt(index)
            return
        }
        selectionAnchor.range(index, ::toggleAt) { range ->
            selected = pickerRangeSelection(
                selected,
                visible.map { file ->
                    file.absolutePath.takeIf { selectable(file) }
                },
                anchorIndex = range.first,
                currentIndex = range.last
            )
        }
    }

    // Ctrl+click toggles without opening, Shift+click ranges
    // from the anchor — attached to every selectable row/cell.
    // Unselectable entries keep their plain click (navigate /
    // orientation) untouched.
    @Composable
    fun Modifier.pickerSelectionClick(index: Int, file: File): Modifier =
        if (!selectable(file)) {
            this
        } else {
            selectionClick(
                onToggle = {
                    focusedIndex = index
                    selectionAnchor.toggle(index, ::toggleAt)
                },
                onRange = {
                    focusedIndex = index
                    rangeAt(index)
                }
            )
        }

    fun openDir(dir: File) {
        currentDir = dir
        search = ""
        focusedIndex = 0
        resetSelectionAnchors()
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

    // Window-fraction geometry (A2/R1/R3): the fixed 760x720 dialog
    // with a 360dp list clipped narrow windows and left empty space
    // under few files on tall ones.
    val pickerWidth = minOf(960.dp, windowWidthDp() - 32.dp)
        .coerceAtLeast(minOf(560.dp, windowWidthDp() - 32.dp))
    AlertDialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.width(pickerWidth)
            .heightIn(max = windowHeightDp() * 0.88f)
            .onPreviewKeyEvent { event ->
                // Esc closes and Ctrl+N creates a folder wherever
                // focus sits inside the picker (field test 7/10:
                // Ctrl+N was dead, no visible escape).
                when {
                    // Esc clears a selection first, closes when
                    // there is none — the other surfaces' order.
                    event.type == KeyEventType.KeyDown &&
                        event.key == Key.Escape && !namingNewFolder &&
                        selected.isNotEmpty() -> {
                        selected = emptySet()
                        true
                    }

                    event.type == KeyEventType.KeyDown &&
                        event.key == Key.Escape && !namingNewFolder -> {
                        onCancel()
                        true
                    }

                    event.type == KeyEventType.KeyDown &&
                        (event.isCtrlPressed || event.isMetaPressed) &&
                        event.key == Key.N -> {
                        namingNewFolder = true
                        true
                    }

                    else -> false
                }
            },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        if (folderModeMulti) {
                            Res.string.picker_folders_mode_title
                        } else if (mode == DesktopPickerMode.FOLDER) {
                            Res.string.picker_folder_mode_title
                        } else {
                            Res.string.picker_files_mode_title
                        }
                    ),
                    modifier = Modifier.weight(1f)
                )
                TooltipIconButton(
                    tooltip = stringResource(Res.string.files_new_folder),
                    onClick = { namingNewFolder = true }
                ) {
                    Icon(
                        Icons.Filled.CreateNewFolder,
                        contentDescription = stringResource(Res.string.files_new_folder)
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(Res.string.common_refresh),
                    onClick = { refreshTick++ }
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = stringResource(Res.string.common_refresh)
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(Res.string.common_close),
                    onClick = onCancel
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(Res.string.common_close)
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Drive row: every filesystem root stays reachable.
                val driveScrollState = rememberScrollState()
                Row(
                    modifier = Modifier.horizontalScroll(driveScrollState)
                        .wheelHorizontalScroll(driveScrollState, scope)
                        .padding(horizontal = 2.dp),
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
                                    selected - visibleSelectable.map { it.absolutePath }.toSet()
                                } else {
                                    selected + visibleSelectable.map { it.absolutePath }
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
                    if (mode == DesktopPickerMode.FILES &&
                        multiSelect && selected.isNotEmpty()
                    ) {
                        TextButton(onClick = { selected = emptySet() }) {
                            Text(
                                stringResource(
                                    Res.string.picker_clear_selection
                                )
                            )
                        }
                    }
                    if (folderModeMulti) {
                        TooltipIconButton(
                            tooltip = stringResource(
                                if (allVisibleFoldersSelected) {
                                    Res.string.picker_deselect_all
                                } else {
                                    Res.string.picker_select_all
                                }
                            ),
                            onClick = {
                                selected = if (allVisibleFoldersSelected) {
                                    selected - visibleFolders.map { it.absolutePath }.toSet()
                                } else {
                                    selected + visibleFolders.map { it.absolutePath }
                                }
                            }
                        ) {
                            Icon(
                                if (allVisibleFoldersSelected) {
                                    Icons.Filled.Deselect
                                } else {
                                    Icons.Filled.SelectAll
                                },
                                contentDescription = stringResource(
                                    if (allVisibleFoldersSelected) {
                                        Res.string.picker_deselect_all
                                    } else {
                                        Res.string.picker_select_all
                                    }
                                )
                            )
                        }
                        if (selected.isNotEmpty()) {
                            TextButton(onClick = { selected = emptySet() }) {
                                Text(stringResource(Res.string.picker_clear_selection))
                            }
                        }
                    }
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.picker_show_hidden),
                        onClick = {
                            showHidden = !showHidden
                            resetSelectionAnchors()
                        }) {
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
                                        resetSelectionAnchors()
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
                                    resetSelectionAnchors()
                                }
                            )
                        }
                    }
                }
                com.drdisagree.teledrive.presentation.components
                    .AppSearchField(
                    value = search,
                    onValueChange = {
                        search = it
                        resetSelectionAnchors()
                    },
                    placeholder = stringResource(Res.string.picker_search_files),
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth()
                        .reportTextInputFocus()
                        .onFocusChanged { searchFocused = it.isFocused }
                )
                if (mode == DesktopPickerMode.FILES) {
                    Spacer(Modifier.height(6.dp))
                    // Chips with honest counts, side arrows, and
                    // mouse-wheel horizontal scrolling; the row is
                    // padded inside so chips are not clipped at the
                    // dialog edges (field test problem 10).
                    val chipsScrollState = rememberScrollState()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.picker_scroll_chips_left),
                            onClick = {
                                scope.launch {
                                    chipsScrollState.animateScrollTo(
                                        (chipsScrollState.value - CHIP_SCROLL_STEP_PX)
                                            .coerceAtLeast(0)
                                    )
                                }
                            },
                            enabled = chipsScrollState.canScrollBackward
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(
                                    Res.string.picker_scroll_chips_left
                                )
                            )
                        }
                        Row(
                            modifier = Modifier.weight(1f)
                                .horizontalScroll(chipsScrollState)
                                .wheelHorizontalScroll(chipsScrollState, scope)
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                DesktopPickerFilter.ALL to Res.string.picker_filter_all,
                                DesktopPickerFilter.FILES to Res.string.picker_filter_files,
                                DesktopPickerFilter.FOLDERS to Res.string.picker_filter_folders,
                                DesktopPickerFilter.IMAGES to Res.string.picker_filter_images,
                                DesktopPickerFilter.VIDEOS to Res.string.picker_filter_videos,
                                DesktopPickerFilter.AUDIO to Res.string.picker_filter_audio,
                                DesktopPickerFilter.DOCUMENTS to
                                    Res.string.picker_filter_documents,
                                DesktopPickerFilter.ARCHIVES to
                                    Res.string.picker_filter_archives,
                                DesktopPickerFilter.OTHER to Res.string.picker_filter_other
                            ).forEach { (value, label) ->
                                FilterChip(
                                    selected = filter == value,
                                    onClick = {
                                        filter = value
                                        resetSelectionAnchors()
                                    },
                                    label = {
                                        Text(
                                            stringResource(label) +
                                                " (${filterCounts[value] ?: 0})"
                                        )
                                    }
                                )
                            }
                        }
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.picker_scroll_chips_right),
                            onClick = {
                                scope.launch {
                                    chipsScrollState.animateScrollTo(
                                        (chipsScrollState.value + CHIP_SCROLL_STEP_PX)
                                            .coerceAtMost(chipsScrollState.maxValue)
                                    )
                                }
                            },
                            enabled = chipsScrollState.canScrollForward
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(
                                    Res.string.picker_scroll_chips_right
                                )
                            )
                        }
                    }
                    // The counts' scope, said plainly (2.1.5:
                    // "Videos (0)" on D:\\ while videos sat in
                    // subfolders read as a lie until he worked
                    // out the chips count this folder only).
                    Text(
                        stringResource(Res.string.picker_counts_scope),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    val typeChipActive = filter !in setOf(
                        DesktopPickerFilter.ALL,
                        DesktopPickerFilter.FILES,
                        DesktopPickerFilter.FOLDERS
                    )
                    if (typeChipActive && visible.none { it.isFile }) {
                        Text(
                            stringResource(Res.string.picker_no_matching_files),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(
                            min = 180.dp,
                            max = dialogListMaxHeight(fraction = 0.52f, max = 640.dp)
                        )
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
                            when {
                                // Ctrl+A selects every selectable
                                // entry in view; again deselects
                                // them (two-way, like Select all).
                                (event.isCtrlPressed ||
                                    event.isMetaPressed) &&
                                    event.key == Key.A && multiSelect -> {
                                    val selectablePaths = visible
                                        .filter { selectable(it) }
                                        .map { it.absolutePath }
                                        .toSet()
                                    selected = if (
                                        selectablePaths.isNotEmpty() &&
                                        selected.containsAll(selectablePaths)
                                    ) {
                                        selected - selectablePaths
                                    } else {
                                        selected + selectablePaths
                                    }
                                    true
                                }

                                // Shift+arrow extends the selection
                                // from the anchor focus, like the
                                // other surfaces.
                                event.isShiftPressed &&
                                    (event.key == Key.DirectionDown ||
                                        event.key == Key.DirectionUp) &&
                                    multiSelect -> {
                                    if (shiftAnchorIndex == null) {
                                        shiftAnchorIndex = focusedIndex
                                    }
                                    moveFocus(
                                        if (event.key ==
                                            Key.DirectionDown
                                        ) {
                                            columns
                                        } else {
                                            -columns
                                        }
                                    )
                                    selected = pickerRangeSelection(
                                        selected,
                                        visible.map { file ->
                                            file.absolutePath.takeIf {
                                                selectable(file)
                                            }
                                        },
                                        anchorIndex = shiftAnchorIndex
                                            ?: focusedIndex,
                                        currentIndex = focusedIndex
                                    )
                                    true
                                }

                                else -> when (event.key) {
                                Key.DirectionDown -> {
                                    shiftAnchorIndex = null
                                    moveFocus(columns); true
                                }
                                Key.DirectionUp -> {
                                    shiftAnchorIndex = null
                                    moveFocus(-columns); true
                                }
                                Key.DirectionRight -> { moveFocus(1); true }
                                Key.DirectionLeft -> { moveFocus(-1); true }
                                Key.PageDown -> { moveFocus(columns * PAGE_ROWS); true }
                                Key.PageUp -> { moveFocus(-columns * PAGE_ROWS); true }
                                Key.MoveHome -> { moveFocus(-visible.size); true }
                                Key.MoveEnd -> { moveFocus(visible.size); true }
                                Key.Enter, Key.NumPadEnter -> { activateFocused(); true }
                                Key.Spacebar -> {
                                    if (mode == DesktopPickerMode.FILES ||
                                        folderModeMulti
                                    ) {
                                        visible.getOrNull(focusedIndex)
                                            ?.takeIf { it.isFile || folderModeMulti }
                                            ?.let { toggle(it) }
                                    }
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
                        }
                        .pointerInput(visible, gridView, multiSelect, mode) {
                            // Drag paint in BOTH multi pickers
                            // (2.1.10; folder mode had none, file
                            // mode only ever painted selection).
                            // Paint mode is decided by the first
                            // cell: plain drag from unselected
                            // selects, from selected deselects —
                            // the same action both ways. Ctrl+drag
                            // toggles against the press snapshot,
                            // Shift+drag adds, retreating restores
                            // the press selection exactly.
                            if (!multiSelect) return@pointerInput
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
                                // Capture the press with its
                                // modifiers, like DragSelect.
                                var down: androidx.compose.ui.input.pointer
                                    .PointerInputChange? = null
                                var ctrl = false
                                var shift = false
                                var primary = false
                                while (down == null) {
                                    val event = awaitPointerEvent(
                                        PointerEventPass.Initial
                                    )
                                    if (event.type !=
                                        PointerEventType.Press
                                    ) {
                                        continue
                                    }
                                    val change = event.changes
                                        .firstOrNull { it.pressed }
                                        ?: continue
                                    down = change
                                    ctrl = event.keyboardModifiers
                                        .pointerCtrlPressed ||
                                        event.keyboardModifiers
                                            .pointerMetaPressed
                                    shift = event.keyboardModifiers
                                        .pointerShiftPressed
                                    primary = event.buttons
                                        .isPrimaryPressed
                                }
                                val press = down
                                    ?: return@awaitEachGesture
                                if (!primary) return@awaitEachGesture
                                val anchor = indexAt(press.position)
                                    ?: return@awaitEachGesture
                                val anchorFile = visible
                                    .getOrNull(anchor)
                                    ?: return@awaitEachGesture
                                if (!selectable(anchorFile)) {
                                    return@awaitEachGesture
                                }
                                val base = currentSelected
                                val paintMode = pickerDragMode(
                                    ctrl = ctrl,
                                    shift = shift,
                                    firstSelected =
                                        anchorFile.absolutePath in base
                                )
                                // A plain click must stay a click:
                                // only a real drag past the touch
                                // slop paints (modified presses are
                                // deliberate selection, shorter slop
                                // like the other surfaces).
                                val slop = if (ctrl || shift) {
                                    viewConfiguration.touchSlop / 3f
                                } else {
                                    viewConfiguration.touchSlop
                                }
                                var dragging = false
                                var total = Offset.Zero
                                while (true) {
                                    val event = awaitPointerEvent(
                                        PointerEventPass.Initial
                                    )
                                    val change = event.changes
                                        .firstOrNull { it.id == press.id }
                                        ?: break
                                    if (!change.pressed) {
                                        // A paint drag must not end
                                        // as a row/checkbox click
                                        // toggling/navigating the
                                        // start cell (live F7).
                                        if (dragging) {
                                            change.consume()
                                            suppressClickUntilMs =
                                                System.currentTimeMillis() + 350L
                                        }
                                        break
                                    }
                                    total += change.positionChange()
                                    if (!dragging &&
                                        (abs(total.x) > slop ||
                                            abs(total.y) > slop)
                                    ) {
                                        dragging = true
                                    }
                                    if (dragging) {
                                        change.consume()
                                        val current = indexAt(
                                            change.position
                                        ) ?: anchor
                                        focusedIndex = current
                                        val range = if (anchor <= current) {
                                            anchor..current
                                        } else {
                                            current..anchor
                                        }
                                        val painted = range.mapNotNull {
                                            visible.getOrNull(it)
                                                ?.takeIf { file ->
                                                    selectable(file)
                                                }
                                                ?.absolutePath
                                        }.toSet()
                                        selected = pickerDragSelection(
                                            base, painted, paintMode
                                        )
                                    }
                                }
                            }
                        }
                ) {
                    when {
                        entries == null -> Text(
                            stringResource(Res.string.common_loading),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center)
                        )

                        visible.isEmpty() -> Text(
                            stringResource(Res.string.picker_no_items),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center)
                        )

                        gridView -> LazyVerticalGrid(
                            state = gridState,
                            modifier = Modifier.middleMouseAutoscroll(gridState),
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
                                        .pickerSelectionClick(index, file)
                                        .clickable {
                                            if (clickSuppressed()) {
                                                return@clickable
                                            }
                                            focusedIndex = index
                                            when {
                                                // Plain click navigates
                                                // folders in every mode;
                                                // ticking is checkbox /
                                                // Ctrl+click / Shift+click
                                                // / drag, like Files.
                                                file.isDirectory ->
                                                    openDir(file)
                                                selectable(file) ->
                                                    selectionAnchor.toggle(
                                                        index, ::toggleAt
                                                    )
                                                else -> Unit
                                            }
                                        }
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        pickerEntryIcon(file),
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp),
                                        tint = pickerEntryColor(file)
                                    )
                                    if (file.isFile) {
                                        com.drdisagree.teledrive
                                            .presentation.components
                                            .FileTypeLabelBadge(
                                                label = com.drdisagree
                                                    .teledrive.core.files
                                                    .fileTypeLabel(
                                                        file.name,
                                                        com.drdisagree
                                                            .teledrive
                                                            .core.files
                                                            .MimeTypes
                                                            .fromFileName(
                                                                file.name
                                                            )
                                                    ),
                                                tileDp = 56f
                                            )
                                    }
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if ((mode == DesktopPickerMode.FILES &&
                                            (file.isFile || multiSelect)) ||
                                        (folderModeMulti && file.isDirectory)
                                    ) {
                                        Checkbox(
                                            checked = file.absolutePath in selected,
                                            onCheckedChange = {
                                                if (!clickSuppressed()) {
                                                focusedIndex = index
                                                selectionAnchor.toggle(
                                                    index, ::toggleAt
                                                )
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        else -> LazyColumn(
                            state = listState,
                            modifier = Modifier.middleMouseAutoscroll(listState)
                        ) {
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
                                        .pickerSelectionClick(index, file)
                                        .clickable {
                                            if (clickSuppressed()) {
                                                return@clickable
                                            }
                                            focusedIndex = index
                                            when {
                                                // Plain click navigates
                                                // folders in every mode;
                                                // ticking is checkbox /
                                                // Ctrl+click / Shift+click
                                                // / drag, like Files.
                                                file.isDirectory ->
                                                    openDir(file)
                                                selectable(file) ->
                                                    selectionAnchor.toggle(
                                                        index, ::toggleAt
                                                    )
                                                // Folder mode: files are
                                                // shown for orientation,
                                                // not pickable.
                                                else -> Unit
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if ((mode == DesktopPickerMode.FILES &&
                                            (file.isFile || multiSelect)) ||
                                        (folderModeMulti && file.isDirectory)
                                    ) {
                                        Checkbox(
                                            checked = file.absolutePath in selected,
                                            onCheckedChange = {
                                                if (!clickSuppressed()) {
                                                focusedIndex = index
                                                selectionAnchor.toggle(
                                                    index, ::toggleAt
                                                )
                                                }
                                            }
                                        )
                                    }
                                    Column(
                                        horizontalAlignment =
                                            Alignment.CenterHorizontally,
                                        modifier = Modifier.width(48.dp)
                                    ) {
                                        Icon(
                                            pickerEntryIcon(file),
                                            contentDescription = null,
                                            tint = pickerEntryColor(file)
                                        )
                                        if (file.isFile) {
                                            com.drdisagree.teledrive
                                                .presentation.components
                                                .FileTypeLabelBadge(
                                                    label = com.drdisagree
                                                        .teledrive
                                                        .core.files
                                                        .fileTypeLabel(
                                                            file.name,
                                                            com.drdisagree
                                                                .teledrive
                                                                .core.files
                                                                .MimeTypes
                                                                .fromFileName(
                                                                    file.name
                                                                )
                                                        ),
                                                    tileDp = 48f
                                                )
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (mode == DesktopPickerMode.FOLDER &&
                                                file.isFile
                                            ) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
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
                // Go-to-top / go-to-bottom arrows at the side of the
                // list (field test problem 10).
                if (visible.size > 1) {
                    Column(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.picker_go_top),
                            onClick = {
                                focusedIndex = 0
                                scope.launch {
                                    if (gridView) {
                                        gridState.animateScrollToItem(0)
                                    } else {
                                        listState.animateScrollToItem(0)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowUp,
                                contentDescription = stringResource(Res.string.picker_go_top)
                            )
                        }
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.picker_go_bottom),
                            onClick = {
                                focusedIndex = visible.lastIndex
                                scope.launch {
                                    if (gridView) {
                                        gridState.animateScrollToItem(visible.lastIndex)
                                    } else {
                                        listState.animateScrollToItem(visible.lastIndex)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = stringResource(
                                    Res.string.picker_go_bottom
                                )
                            )
                        }
                    }
                }
                }
                if (folderModeMulti) {
                    Spacer(Modifier.height(6.dp))
                    if (selected.isEmpty()) {
                        Text(
                            stringResource(Res.string.picker_tick_folders_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(
                                        Res.string.picker_selected_count, selected.size
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                previewCount?.let { count ->
                                    Text(
                                        stringResource(
                                            if (countingPreview) {
                                                Res.string.picker_counting
                                            } else {
                                                Res.string.picker_preview
                                            },
                                            count.files,
                                            Formatters.bytes(count.bytes),
                                            count.folders
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (count.emptyFiles > 0) {
                                        Text(
                                            stringResource(
                                                Res.string.picker_preview_empty,
                                                count.emptyFiles
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (count.unreadable > 0) {
                                        Text(
                                            stringResource(
                                                Res.string.picker_preview_unreadable,
                                                count.unreadable
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (countingStopped) {
                                    Text(
                                        stringResource(Res.string.picker_counting_stopped),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (countingPreview) {
                                TextButton(onClick = {
                                    countJob?.cancel()
                                    countingPreview = false
                                    countingStopped = true
                                }) {
                                    Text(stringResource(Res.string.picker_stop_counting))
                                }
                            }
                        }
                    }
                } else if (mode == DesktopPickerMode.FILES && selected.isNotEmpty()) {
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
                    if (folderModeMulti && selected.isNotEmpty()) {
                        onPicked(selected.map { File(it) })
                    } else if (mode == DesktopPickerMode.FOLDER) {
                        onPicked(listOf(currentDir))
                    } else {
                        onPicked(selected.map { File(it) })
                    }
                }
            ) {
                Text(
                    stringResource(
                        if (folderModeMulti && selected.isNotEmpty()) {
                            Res.string.picker_upload_folders
                        } else if (mode == DesktopPickerMode.FOLDER) {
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

    if (namingNewFolder) {
        var newFolderName by remember { mutableStateOf("") }
        var createError by remember { mutableStateOf(false) }
        val validName = pickerNewFolderName(newFolderName)
        AlertDialog(
            onDismissRequest = { namingNewFolder = false },
            title = { Text(stringResource(Res.string.files_new_folder)) },
            text = {
                Column {
                    Text(
                        text = currentDir.absolutePath,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    com.drdisagree.teledrive.presentation
                        .components.AppSearchField(
                        value = newFolderName,
                        onValueChange = {
                            newFolderName = it
                            createError = false
                        },
                        placeholder = stringResource(Res.string.common_folder_name),
                        label = stringResource(Res.string.common_folder_name),
                        isError = createError,
                        supportingText = if (createError) {
                            { Text(stringResource(Res.string.picker_folder_create_failed)) }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                            .reportTextInputFocus()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = validName != null,
                    onClick = {
                        val name = validName ?: return@TextButton
                        scope.launch {
                            val created = withContext(Dispatchers.IO) {
                                val target = File(currentDir, name)
                                if (target.exists()) {
                                    null
                                } else if (target.mkdirs()) {
                                    target
                                } else {
                                    null
                                }
                            }
                            if (created != null) {
                                namingNewFolder = false
                                refreshTick++
                                // Land inside the new folder in folder
                                // mode (that is what it was made for);
                                // in files mode stay and show it.
                                if (mode == DesktopPickerMode.FOLDER) {
                                    openDir(created)
                                }
                            } else {
                                createError = true
                            }
                        }
                    }
                ) { Text(stringResource(Res.string.common_create)) }
            },
            dismissButton = {
                TextButton(onClick = { namingNewFolder = false }) {
                    Text(stringResource(Res.string.common_cancel))
                }
            }
        )
    }
}

/**
 * Mouse-wheel over a horizontal row scrolls it sideways (field
 * test problem 10: the wheel did nothing on the chips row).
 */
private fun Modifier.wheelHorizontalScroll(
    state: ScrollState,
    scope: kotlinx.coroutines.CoroutineScope
): Modifier = pointerInput(state) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Scroll) {
                val delta = event.changes.firstOrNull()?.scrollDelta ?: continue
                val amount = (delta.y + delta.x) * WHEEL_SCROLL_PX
                if (amount != 0f) {
                    event.changes.forEach { it.consume() }
                    scope.launch { state.scrollBy(amount) }
                }
            }
        }
    }
}

private const val TYPE_AHEAD_RESET_MS = 900L
private const val PICKER_REFRESH_POLL_MS = 1_500L
private const val CHIP_SCROLL_STEP_PX = 240
private const val WHEEL_SCROLL_PX = 64f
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
