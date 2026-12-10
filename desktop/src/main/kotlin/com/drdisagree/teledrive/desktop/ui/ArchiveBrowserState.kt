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
import com.drdisagree.teledrive.desktop.archive.PasswordRequiredException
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
    private val scope: CoroutineScope
) {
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

    var sort by mutableStateOf(ArchiveSort.NAME)
        private set

    var sortAscending by mutableStateOf(true)
        private set

    fun updateQuery(value: String) {
        query = value
    }

    fun setSort(value: ArchiveSort, ascending: Boolean) {
        sort = value
        sortAscending = ascending
    }

    var openingEntry by mutableStateOf<String?>(null)
        private set

    var openError by mutableStateOf<String?>(null)

    /** Set when an action needs the password mid-browse (encrypted ZIP entries). */
    var passwordPromptVisible by mutableStateOf(false)
    var passwordWrong by mutableStateOf(false)

    private var password: String? = null
    private var reader: ArchiveReader? = null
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

    /** Extract [paths] (null = every file entry) into [destination] as a queued job. */
    fun extract(paths: List<String>?, destination: File, archiveLabel: String) {
        val ready = loadState as? ArchiveLoadState.Ready ?: return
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
                archiveFile = File(archivePath),
                archiveLabel = archiveLabel,
                entryPaths = paths,
                destinationDir = destination,
                password = password
            )
        )
        clearSelection()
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
        val activeReader = reader ?: return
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
                    activeReader.extract(entry.path, dest)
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
        scope.launch(Dispatchers.IO) { runCatching { held?.close() } }
    }
}

/** Failures of a finished extraction job, flattened for display. */
fun ArchiveExtractionQueue.failuresOf(jobId: Long): List<ArchiveEntryFailure> =
    jobs.value.firstOrNull { it.id == jobId }?.failures.orEmpty()
