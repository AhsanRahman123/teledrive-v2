package com.drdisagree.teledrive.desktop.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.drdisagree.teledrive.desktop.archive.ArchiveEngine
import com.drdisagree.teledrive.desktop.archive.ArchiveEntryFailure
import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import com.drdisagree.teledrive.desktop.archive.ArchiveExtractionQueue
import com.drdisagree.teledrive.desktop.archive.ArchiveExtractionRequest
import com.drdisagree.teledrive.desktop.archive.ArchiveFormat
import com.drdisagree.teledrive.desktop.archive.ArchiveGuard
import com.drdisagree.teledrive.desktop.archive.ArchiveReader
import com.drdisagree.teledrive.desktop.archive.CorruptArchiveException
import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.desktop.archive.PasswordRequiredException
import com.drdisagree.teledrive.desktop.archive.RemoteZipReader
import com.drdisagree.teledrive.desktop.archive.UnsupportedArchiveException
import com.drdisagree.teledrive.desktop.archive.WrongPasswordException
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where the browser is in its open lifecycle (spec §9.1 failure honesty). */
sealed interface ArchiveLoadState {
    data object Loading : ArchiveLoadState
    /** Streaming a remote non-ZIP archive to a temp copy: true counts,
     *  percent only when [totalBytes] is truly known (> 0). */
    data class Fetching(val transferredBytes: Long, val totalBytes: Long) : ArchiveLoadState
    data class Ready(val format: ArchiveFormat, val entries: List<ArchiveEntryInfo>) : ArchiveLoadState
    data class NeedsPassword(val wrongPassword: Boolean) : ArchiveLoadState
    data class Failed(val message: String, val unsupported: Boolean) : ArchiveLoadState
}

/** How archive entries are ordered inside a folder (and in search results). */
enum class ArchiveSort { NAME, SIZE, DATE, TYPE }

/**
 * Order [entries] by [sort]; name breaks every tie so the listing never
 * reshuffles between recompositions. Pure, pinned by tests.
 */
internal fun sortArchiveEntries(
    entries: List<ArchiveEntryInfo>,
    sort: ArchiveSort,
    ascending: Boolean
): List<ArchiveEntryInfo> {
    val comparator = when (sort) {
        ArchiveSort.NAME -> compareBy<ArchiveEntryInfo> { it.path.lowercase() }
        ArchiveSort.SIZE -> compareBy<ArchiveEntryInfo> { it.sizeBytes }
            .thenBy { it.path.lowercase() }
        ArchiveSort.DATE -> compareBy<ArchiveEntryInfo> { it.modifiedAtMillis ?: Long.MIN_VALUE }
            .thenBy { it.path.lowercase() }
        ArchiveSort.TYPE -> compareBy<ArchiveEntryInfo> {
            it.path.substringAfterLast('.', "").lowercase()
        }.thenBy { it.path.lowercase() }
    }
    val sorted = entries.sortedWith(comparator)
    return if (ascending) sorted else sorted.reversed()
}

/** Packed vs unpacked totals for the header summary (parity 187). */
internal data class ArchivePackedSummary(
    val packedBytes: Long,
    val unpackedBytes: Long,
    /** Percent smaller packed is than unpacked; null when it is not smaller. */
    val savedPercent: Int?
)

/**
 * Sums the readers' per-entry packed sizes. Null when no reader
 * reported a packed size (plain tar), so the header stays silent
 * instead of inventing a number.
 */
internal fun archivePackedSummary(entries: List<ArchiveEntryInfo>): ArchivePackedSummary? {
    val files = entries.filter { !it.isDirectory }
    val packed = files.sumOf { it.compressedBytes.coerceAtLeast(0L) }
    if (packed <= 0L) return null
    val unpacked = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    val saved = if (unpacked > packed) {
        ((unpacked - packed) * 100L / unpacked).toInt()
    } else {
        null
    }
    return ArchivePackedSummary(packed, unpacked, saved)
}

/** Entry paths a row stands for: itself, or every entry under a folder row. */
internal fun archiveRowPaths(
    row: ArchiveRow,
    entries: List<ArchiveEntryInfo>
): List<String> = when (row) {
    is ArchiveRow.Entry -> listOf(row.info.path)
    is ArchiveRow.Folder -> entries
        .filter { !it.isDirectory && it.path.startsWith(row.path + "/") }
        .map { it.path }
}

/** Paths covered by a drag/Shift range over [rows], folders expanded. */
internal fun archiveRangePaths(
    rows: List<ArchiveRow>,
    range: IntRange,
    entries: List<ArchiveEntryInfo>
): Set<String> = range
    .mapNotNull { rows.getOrNull(it) }
    .flatMap { archiveRowPaths(it, entries) }
    .toSet()

/** One row of the archive's virtual folder: a folder to walk into, or an entry. */
sealed interface ArchiveRow {
    data class Folder(val name: String, val path: String) : ArchiveRow
    data class Entry(val info: ArchiveEntryInfo) : ArchiveRow
}

/**
 * State for one open archive in the preview pane. The listing is parsed
 * once at open; folders are a view over the flat entry paths (archives
 * that omit explicit folder entries still navigate). A switched password
 * re-opens the archive; entry opens extract exactly one entry into the
 * capped cache area, never the whole archive.
 */
class ArchiveBrowserState(
    val archivePath: String,
    private val tempRoot: File,
    private val queue: ArchiveExtractionQueue,
    private val scope: CoroutineScope,
    /**
     * Remote ZIP browsing (parity 188): when set, the listing and
     * entry bytes come from this ranged source instead of a local
     * file — the whole archive is never downloaded to look inside.
     * The factory is called once, on first load.
     */
    private val remoteSourceFactory: (() -> MediaByteSource)? = null,
    /** Format of a remote archive; ZIP lists ranged, others stream. */
    private val remoteFormat: ArchiveFormat? = null,
    private val remoteSizeBytes: Long = 0L
) {
    val isRemote: Boolean get() = remoteSourceFactory != null
    var loadState by mutableStateOf<ArchiveLoadState>(ArchiveLoadState.Loading)
        private set

    /** "" is the root; otherwise "a/b" with no trailing slash. */
    var currentFolder by mutableStateOf("")
        private set

    var selection by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Search inside the whole archive; blank = normal folder browsing. */
    var query by mutableStateOf("")
        private set

    // Archive sort remembered across opens (old app pref).
    private val sortPrefs = java.util.prefs.Preferences
        .userNodeForPackage(ArchiveBrowserState::class.java)
    var sort by mutableStateOf(
        runCatching {
            ArchiveSort.valueOf(sortPrefs.get("archive_sort_field", ArchiveSort.NAME.name))
        }.getOrDefault(ArchiveSort.NAME)
    )
        private set

    var sortAscending by mutableStateOf(
        sortPrefs.getBoolean("archive_sort_ascending", true)
    )
        private set

    /** Grid / list / details, like every other file surface. */
    var layout by mutableStateOf(ViewMode.LIST)
        private set

    // Named update*, not set*: a setLayout/setSelection function has
    // the same JVM signature as the layout/selection property setter.
    fun updateLayout(value: ViewMode) {
        layout = value
    }

    fun updateQuery(value: String) {
        query = value
    }

    fun setSort(value: ArchiveSort, ascending: Boolean) {
        sort = value
        sortAscending = ascending
        sortPrefs.put("archive_sort_field", value.name)
        sortPrefs.putBoolean("archive_sort_ascending", ascending)
    }

    /** Plain-words explanation of how this archive is being read. */
    val remoteExplanation: String?
        get() = if (!isRemote) null else if (
            remoteFormat == ArchiveFormat.ZIP || remoteFormat == null
        ) {
            "Browsing online: only the listing and the entries you open " +
                "are fetched, not the whole archive."
        } else {
            "Browsing online: this ${remoteFormat.label} archive is streamed " +
                "to a temporary copy first (its reader needs the whole file), " +
                "then entries open from there. Nothing is saved to Downloads."
        }

    var openingEntry by mutableStateOf<String?>(null)
        private set

    var openError by mutableStateOf<String?>(null)

    /** Set when an action needs the password mid-browse (encrypted ZIP entries). */
    var passwordPromptVisible by mutableStateOf(false)
    var passwordWrong by mutableStateOf(false)

    private var password: String? = null
    private var reader: ArchiveReader? = null
    private var remoteReader: RemoteZipReader? = null
    private var remoteSource: MediaByteSource? = null
    private var materialized: File? = null
    private var afterPassword: (() -> Unit)? = null
    private var started = false

    fun start() {
        if (started) return
        started = true
        load()
    }

    fun retry() = load()

    fun submitInitialPassword(candidate: String) {
        password = candidate
        load()
    }

    fun submitPromptPassword(candidate: String) {
        password = candidate
        passwordWrong = false
        passwordPromptVisible = false
        val action = afterPassword
        afterPassword = null
        // Re-open so the reader itself carries the password (ZIP readers
        // list fine without one but extract through it).
        load(after = action)
    }

    fun dismissPrompt() {
        passwordPromptVisible = false
        afterPassword = null
    }

    private fun load(after: (() -> Unit)? = null) {
        loadState = ArchiveLoadState.Loading
        if (isRemote) {
            loadRemote(after)
            return
        }
        val pw = password
        scope.launch {
            val opened = withContext(Dispatchers.IO) {
                runCatching {
                    val previous = reader
                    reader = null
                    runCatching { previous?.close() }
                    ArchiveEngine.open(File(archivePath), pw, ArchiveGuard.withDefaultDeadline())
                }
            }
            opened.fold(
                onSuccess = { newReader ->
                    reader = newReader
                    loadState = ArchiveLoadState.Ready(newReader.format, newReader.entries)
                    after?.invoke()
                },
                onFailure = { failure ->
                    loadState = when (failure) {
                        is PasswordRequiredException -> ArchiveLoadState.NeedsPassword(false)
                        is WrongPasswordException -> ArchiveLoadState.NeedsPassword(true)
                        is UnsupportedArchiveException ->
                            ArchiveLoadState.Failed(failure.message.orEmpty(), unsupported = true)

                        is CorruptArchiveException ->
                            ArchiveLoadState.Failed(failure.message.orEmpty(), unsupported = false)

                        else -> ArchiveLoadState.Failed(
                            failure.message ?: "This archive could not be opened",
                            unsupported = false
                        )
                    }
                }
            )
        }
    }

    private fun loadRemote(after: (() -> Unit)? = null) {
        val factory = remoteSourceFactory ?: return
        // ZIP: ranged central-directory listing, never whole-file.
        // 7z/RAR/tar.*: their readers need a seekable local file, so
        // stream the archive to a temp copy with honest progress and
        // open it with the same local engines — never a silent wall.
        if (remoteFormat != null && remoteFormat != ArchiveFormat.ZIP) {
            loadRemoteStreamed(factory, after)
            return
        }
        scope.launch {
            val listed = runCatching {
                val active = remoteReader ?: RemoteZipReader(factory()).also {
                    remoteReader = it
                }
                withContext(Dispatchers.IO) { active.list() }
            }
            listed.fold(
                onSuccess = { entries ->
                    loadState = ArchiveLoadState.Ready(ArchiveFormat.ZIP, entries)
                    after?.invoke()
                },
                onFailure = { failure ->
                    loadState = when (failure) {
                        is UnsupportedArchiveException ->
                            ArchiveLoadState.Failed(failure.message.orEmpty(), unsupported = true)
                        else -> ArchiveLoadState.Failed(
                            failure.message ?: "This archive could not be opened online",
                            unsupported = false
                        )
                    }
                }
            )
        }
    }

    private fun loadRemoteStreamed(factory: () -> MediaByteSource, after: (() -> Unit)?) {
        val pw = password
        scope.launch {
            val opened = runCatching {
                withContext(Dispatchers.IO) {
                    val target = materialized?.takeIf { it.isFile && it.length() > 0 }
                        ?: run {
                            val source = remoteSource ?: factory().also { remoteSource = it }
                            val total = runCatching { source.size() }
                                .getOrDefault(remoteSizeBytes)
                                .takeIf { it > 0 } ?: remoteSizeBytes
                            tempRoot.mkdirs()
                            val dest = File(tempRoot, File(archivePath).name)
                            var position = 0L
                            dest.outputStream().buffered().use { out ->
                                while (true) {
                                    val chunk = source.read(position, STREAM_CHUNK)
                                    if (chunk.isEmpty()) break
                                    out.write(chunk)
                                    position += chunk.size
                                    loadState = ArchiveLoadState.Fetching(position, total)
                                    if (total > 0 && position >= total) break
                                }
                            }
                            check(position > 0) { "This archive arrived empty" }
                            materialized = dest
                            dest
                        }
                    val previous = reader
                    reader = null
                    runCatching { previous?.close() }
                    ArchiveEngine.open(target, pw, ArchiveGuard.withDefaultDeadline())
                }
            }
            opened.fold(
                onSuccess = { newReader ->
                    reader = newReader
                    loadState = ArchiveLoadState.Ready(newReader.format, newReader.entries)
                    after?.invoke()
                },
                onFailure = { failure ->
                    loadState = when (failure) {
                        is PasswordRequiredException -> ArchiveLoadState.NeedsPassword(false)
                        is WrongPasswordException -> ArchiveLoadState.NeedsPassword(true)
                        is UnsupportedArchiveException ->
                            ArchiveLoadState.Failed(failure.message.orEmpty(), unsupported = true)
                        is CorruptArchiveException ->
                            ArchiveLoadState.Failed(failure.message.orEmpty(), unsupported = false)
                        else -> ArchiveLoadState.Failed(
                            failure.message ?: "This archive could not be opened online",
                            unsupported = false
                        )
                    }
                }
            )
        }
    }

    // ---- virtual-folder navigation --------------------------------------

    fun rows(): List<ArchiveRow> {
        val ready = loadState as? ArchiveLoadState.Ready ?: return emptyList()
        val needle = query.trim().lowercase()
        if (needle.isNotEmpty()) {
            // Search spans the whole archive, not just the open folder;
            // rows show their full path so matches stay identifiable.
            return sortArchiveEntries(
                ready.entries.filter {
                    !it.isDirectory && it.path.lowercase().contains(needle)
                }.distinctBy { it.path },
                sort,
                sortAscending
            ).map { ArchiveRow.Entry(it) }
        }
        val prefix = if (currentFolder.isEmpty()) "" else "$currentFolder/"
        val folders = sortedSetOf<String>()
        val files = mutableListOf<ArchiveEntryInfo>()
        for (entry in ready.entries) {
            if (!entry.path.startsWith(prefix)) continue
            val rest = entry.path.removePrefix(prefix).trim('/')
            if (rest.isEmpty()) continue
            when {
                // Anything deeper than this folder makes its first
                // segment a child folder, whether or not the archive
                // bothered with an explicit folder entry for it.
                rest.contains('/') -> folders += rest.substringBefore('/')
                entry.isDirectory -> folders += rest
                else -> files += entry
            }
        }
        val folderNames = if (sortAscending) folders.toList() else folders.reversed()
        val folderRows = folderNames.map { name ->
            ArchiveRow.Folder(name, if (prefix.isEmpty()) name else "$currentFolder/$name")
        }
        val fileRows = sortArchiveEntries(
            files.distinctBy { it.path },
            sort,
            sortAscending
        ).map { ArchiveRow.Entry(it) }
        return folderRows + fileRows
    }

    fun openFolder(path: String) {
        currentFolder = path
    }

    fun navigateToCrumb(index: Int) {
        if (index < 0) {
            currentFolder = ""
        } else {
            currentFolder = currentFolder.split('/').take(index + 1).joinToString("/")
        }
    }

    fun crumbs(): List<String> =
        if (currentFolder.isEmpty()) emptyList() else currentFolder.split('/')

    // ---- selection & extraction ------------------------------------------

    fun toggleSelection(path: String) {
        selection = if (path in selection) selection - path else selection + path
    }

    fun clearSelection() {
        selection = emptySet()
    }

    /** Rubber-band / range selection writes the whole set at once. */
    fun updateSelection(paths: Set<String>) {
        selection = paths
    }

    /** Entry paths in the current folder/search view, in row order. */
    fun visibleEntryPaths(): List<String> =
        rows().filterIsInstance<ArchiveRow.Entry>().map { it.info.path }

    fun selectAllVisible() {
        selection = visibleEntryPaths().toSet()
    }

    fun invertSelection() {
        val visible = visibleEntryPaths().toSet()
        selection = com.drdisagree.teledrive.presentation.components.invertSelection(
            selection.intersect(visible), visible
        )
    }

    private fun readyEntries(): List<ArchiveEntryInfo> =
        (loadState as? ArchiveLoadState.Ready)?.entries.orEmpty()

    /** Ctrl+click on a row: toggle everything the row stands for. */
    fun toggleRowSelection(row: ArchiveRow) {
        val paths = archiveRowPaths(row, readyEntries()).toSet()
        if (paths.isEmpty()) return
        selection = if (paths.all { it in selection }) {
            selection - paths
        } else {
            selection + paths
        }
    }

    /** Shift+click / drag range over the visible rows, added to the base. */
    fun selectRowRange(rows: List<ArchiveRow>, range: IntRange, base: Set<String>) {
        selection = base + archiveRangePaths(rows, range, readyEntries())
    }

    fun selectAllVisible(rows: List<ArchiveRow>) {
        selection = selection + archiveRangePaths(rows, rows.indices, readyEntries())
    }

    fun invertVisible(rows: List<ArchiveRow>) {
        val visible = archiveRangePaths(rows, rows.indices, readyEntries())
        selection = (selection - visible) + (visible - selection)
    }

    /** Paths covered by arbitrary visible row indices, folders expanded. */
    fun pathsForRowIndices(rows: List<ArchiveRow>, indices: Collection<Int>): Set<String> =
        indices.flatMap { index ->
            rows.getOrNull(index)?.let { archiveRowPaths(it, readyEntries()) }.orEmpty()
        }.toSet()

    /** A row reads selected when everything it stands for is selected. */
    fun isRowSelected(row: ArchiveRow): Boolean {
        val paths = archiveRowPaths(row, readyEntries())
        return paths.isNotEmpty() && paths.all { it in selection }
    }

    // Drag-select base, mirroring CollectionViewModel: the selection as it
    // was when the drag started, so shrinking the drag unselects again.
    private var rangeBase: Set<String>? = null

    fun startRangeSelection() {
        rangeBase = selection
    }

    fun extendRangeSelection(rows: List<ArchiveRow>, range: IntRange) {
        val base = rangeBase ?: return
        selectRowRange(rows, range, base)
    }

    fun endRangeSelection() {
        rangeBase = null
    }

    /** Extract [paths] (null = every file entry) into [destination] as a queued job. */
    fun extract(paths: List<String>?, destination: File, archiveLabel: String) {
        val ready = loadState as? ArchiveLoadState.Ready ?: return
        if (isRemote && reader == null) {
            extractRemote(paths, destination, ready)
            return
        }
        val needsPassword = paths?.any { path ->
            ready.entries.firstOrNull { it.path == path }?.encrypted == true
        } ?: ready.entries.any { it.encrypted }
        if (needsPassword && password == null) {
            afterPassword = { extract(paths, destination, archiveLabel) }
            passwordWrong = false
            passwordPromptVisible = true
            return
        }
        queue.enqueue(
            ArchiveExtractionRequest(
                archiveFile = materialized ?: File(archivePath),
                archiveLabel = archiveLabel,
                entryPaths = paths,
                destinationDir = destination,
                password = password
            )
        )
        clearSelection()
    }

    /**
     * Remote extraction fetches each chosen entry's bytes only; it
     * runs here instead of the local job queue, which needs a file.
     */
    private fun extractRemote(
        paths: List<String>?,
        destination: File,
        ready: ArchiveLoadState.Ready
    ) {
        val active = remoteReader ?: return
        val wanted = ready.entries.filter {
            !it.isDirectory && (paths == null || it.path in paths)
        }
        clearSelection()
        openingEntry = wanted.firstOrNull()?.path
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val root = destination.canonicalFile
                    for (entry in wanted) {
                        val dest = File(destination, entry.path)
                        require(dest.canonicalFile.path.startsWith(root.path + File.separator)) {
                            "Entry path escapes the destination"
                        }
                        active.extract(entry.path, dest)
                    }
                }
            }
            openingEntry = null
            result.onFailure { failure ->
                openError = failure.message ?: "The entries could not be extracted"
            }
        }
    }

    // ---- opening one entry into its viewer --------------------------------

    /**
     * Extract the single [entry] into the capped temp area and hand the
     * file to [onReady]. The whole archive is never unpacked for this.
     */
    fun openEntry(entry: ArchiveEntryInfo, onReady: (File) -> Unit) {
        if (entry.encrypted && password == null) {
            afterPassword = { openEntry(entry, onReady) }
            passwordWrong = false
            passwordPromptVisible = true
            return
        }
        val activeReader = reader
        val activeRemote = remoteReader
        if (activeReader == null && activeRemote == null) return
        openingEntry = entry.path
        openError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val dest = File(tempRoot, entry.path)
                    val root = tempRoot.canonicalFile
                    require(dest.canonicalFile.path.startsWith(root.path + File.separator)) {
                        "Entry path escapes the preview area"
                    }
                    if (activeRemote != null) {
                        activeRemote.extract(entry.path, dest)
                    } else {
                        activeReader!!.extract(entry.path, dest)
                    }
                    dest
                }
            }
            openingEntry = null
            result.fold(
                onSuccess = { file -> onReady(file) },
                onFailure = { failure ->
                    when (failure) {
                        is PasswordRequiredException -> {
                            afterPassword = { openEntry(entry, onReady) }
                            passwordWrong = false
                            passwordPromptVisible = true
                        }

                        is WrongPasswordException -> {
                            password = null
                            afterPassword = { openEntry(entry, onReady) }
                            passwordWrong = true
                            passwordPromptVisible = true
                        }

                        else -> openError = failure.message ?: "The entry could not be opened"
                    }
                }
            )
        }
    }

    fun dispose() {
        val held = reader
        reader = null
        val heldRemote = remoteReader
        remoteReader = null
        val heldSource = remoteSource
        remoteSource = null
        scope.launch(Dispatchers.IO) {
            runCatching { held?.close() }
            runCatching { heldRemote?.close() }
            runCatching { heldSource?.close() }
        }
    }
}

/** Failures of a finished extraction job, flattened for display. */
fun ArchiveExtractionQueue.failuresOf(jobId: Long): List<ArchiveEntryFailure> =
    jobs.value.firstOrNull { it.id == jobId }?.failures.orEmpty()

private const val STREAM_CHUNK = 256 * 1024

/** Plain-words explanation for an archive failure, by its named cause. */
internal fun archiveExplanation(message: String): String {
    val lower = message.lowercase()
    return when {
        "password" in lower ->
            "This archive is encrypted. Enter its password to list and open entries."
        "corrupt" in lower || "too small" in lower || "central directory" in lower ->
            "The archive data looks damaged or incomplete, so its listing " +
                "cannot be trusted. Re-download it or check the original copy."
        "split" in lower || "volume" in lower || "multi" in lower ->
            "This looks like one part of a split archive. Keep all parts " +
                "(.001, .002, ...) together in the same folder and open the first part."
        "unsupported" in lower || "cannot be read" in lower ->
            "This archive format or compression method has no reader here. " +
                "Download it and open it with your archive app."
        "empty" in lower ->
            "The archive arrived empty — the transfer did not complete. Try again."
        else ->
            "The archive could not be opened. The file itself is untouched; " +
                "try again, or download it and open it with your archive app."
    }
}
