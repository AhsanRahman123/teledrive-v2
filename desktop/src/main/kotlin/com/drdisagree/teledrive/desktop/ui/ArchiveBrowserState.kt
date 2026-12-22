package com.drdisagree.teledrive.desktop.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.drdisagree.teledrive.desktop.archive.ArchiveEngine
import com.drdisagree.teledrive.desktop.archive.ArchiveIndexCache
import com.drdisagree.teledrive.desktop.archive.ArchiveIndexDiskCache
import com.drdisagree.teledrive.desktop.archive.ArchiveEntryFailure
import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import com.drdisagree.teledrive.desktop.archive.ArchiveExtractionQueue
import com.drdisagree.teledrive.desktop.archive.ArchiveExtractionRequest
import com.drdisagree.teledrive.desktop.archive.ArchiveAbortedException
import com.drdisagree.teledrive.desktop.archive.ArchiveFormat
import com.drdisagree.teledrive.desktop.archive.ArchiveGuard
import com.drdisagree.teledrive.desktop.archive.ArchiveReader
import com.drdisagree.teledrive.desktop.archive.CorruptArchiveException
import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.desktop.archive.PasswordRequiredException
import com.drdisagree.teledrive.desktop.archive.RemoteArchiveReader
import com.drdisagree.teledrive.desktop.archive.remoteListingStage
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import com.drdisagree.teledrive.desktop.archive.copyToDestSafely
import com.drdisagree.teledrive.desktop.archive.extractToDestSafely
import com.drdisagree.teledrive.desktop.archive.normalizeArchiveEntryPath
import com.drdisagree.teledrive.desktop.archive.UnsupportedArchiveException
import com.drdisagree.teledrive.desktop.archive.WrongPasswordException
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where the browser is in its open lifecycle (spec §9.1 failure honesty). */
sealed interface ArchiveLoadState {
    data object Loading : ArchiveLoadState
    /**
     * Listing a remote archive over ranged reads: [stage] says in plain
     * words what is being fetched, [transferredBytes] is the true count
     * fetched so far, and a percent is shown only against the archive's
     * own known size — never invented.
     */
    data class Fetching(
        val transferredBytes: Long,
        val totalBytes: Long,
        val stage: String = ""
    ) : ArchiveLoadState
    data class Ready(val format: ArchiveFormat, val entries: List<ArchiveEntryInfo>) : ArchiveLoadState
    data class NeedsPassword(val wrongPassword: Boolean) : ArchiveLoadState
    data class Failed(val message: String, val unsupported: Boolean) : ArchiveLoadState
}

/**
 * Honest fetched percent: only when the fetched count is within the
 * archive's own size. Re-reads can push the wire count past the
 * total; then there is no percent to show — the UI says how much
 * was fetched so far instead of the banned "12.0 MB fetched of
 * 4.3 MB · 100%" (2.1.1 field test).
 */
internal fun archiveFetchPercent(fetchedBytes: Long, totalBytes: Long): Int? =
    if (totalBytes <= 0L || fetchedBytes > totalBytes) null
    else (fetchedBytes.coerceAtLeast(0L) * 100L / totalBytes).toInt()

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
    val byName = Comparator<ArchiveEntryInfo> { a, b ->
        naturalCompare(a.path, b.path)
    }
    val comparator = when (sort) {
        ArchiveSort.NAME -> byName
        ArchiveSort.SIZE -> compareBy<ArchiveEntryInfo> { it.sizeBytes }
            .then(byName)
        ArchiveSort.DATE -> compareBy<ArchiveEntryInfo> { it.modifiedAtMillis ?: Long.MIN_VALUE }
            .then(byName)
        ArchiveSort.TYPE -> compareBy<ArchiveEntryInfo> {
            it.path.substringAfterLast('.', "").lowercase()
        }.then(byName)
    }
    val sorted = entries.sortedWith(comparator)
    return if (ascending) sorted else sorted.reversed()
}

/**
 * Natural name order: digit runs compare as numbers, so pages read
 * 1, 2, ... 10, 11 instead of 1, 10, 11, 2 (archives verdict).
 * Case-insensitive for letters.
 */
internal fun naturalCompare(a: String, b: String): Int {
    var i = 0
    var j = 0
    while (i < a.length && j < b.length) {
        val ca = a[i]
        val cb = b[j]
        if (ca.isDigit() && cb.isDigit()) {
            var endA = i
            while (endA < a.length && a[endA].isDigit()) endA++
            var endB = j
            while (endB < b.length && b[endB].isDigit()) endB++
            val numA = a.substring(i, endA).trimStart('0')
            val numB = b.substring(j, endB).trimStart('0')
            if (numA.length != numB.length) {
                return numA.length - numB.length
            }
            val byDigits = numA.compareTo(numB)
            if (byDigits != 0) return byDigits
            i = endA
            j = endB
        } else {
            val byChar = ca.lowercaseChar().compareTo(cb.lowercaseChar())
            if (byChar != 0) return byChar
            i++
            j++
        }
    }
    return (a.length - i) - (b.length - j)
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
    // Unknown packed size anywhere (tar / password-7z report -1,
    // solid blocks report 0 for non-first entries) makes the
    // total unknowable: stay silent instead of summing a
    // fabricated or partial number (2.1.12).
    if (files.any {
            it.compressedBytes < 0L ||
                (it.sizeBytes > 0L && it.compressedBytes == 0L)
        }
    ) {
        return null
    }
    val packed = files.sumOf { it.compressedBytes }
    if (packed <= 0L) return null
    val unpacked = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    val saved = if (unpacked > packed) {
        ((unpacked - packed) * 100L / unpacked).toInt()
    } else {
        null
    }
    return ArchivePackedSummary(packed, unpacked, saved)
}

/**
 * The header's counts as ONE line (slice 8, D18: header smaller,
 * content first — the counts used to stack two lines beside the
 * buttons and push the listing down).
 */
internal fun archiveHeaderSummaryText(
    entryCount: Int,
    packedSummary: ArchivePackedSummary?,
    bytes: (Long) -> String
): String {
    val counts = "$entryCount entries"
    if (packedSummary == null) return counts
    val packed = "${bytes(packedSummary.packedBytes)} packed from " +
        bytes(packedSummary.unpackedBytes)
    val saved = packedSummary.savedPercent?.let { " · $it% smaller" }
        .orEmpty()
    return "$counts · $packed$saved"
}

/**
 * Image entries still needing a thumbnail job started: cached and
 * already-in-flight work is not "missing" (the Generate button used
 * to count in-flight jobs as work still to start).
 */
internal fun archiveMissingThumbnails(
    entries: List<ArchiveEntryInfo>,
    cachedPaths: Set<String>,
    inFlightPaths: Set<String>
): Int = entries.count {
    isArchiveImageEntry(it) &&
        it.path !in cachedPaths && it.path !in inFlightPaths
}

/** Item count + unpacked bytes under a folder row (mobile parity). */
internal data class ArchiveFolderSummary(val itemCount: Int, val sizeBytes: Long)

internal fun archiveFolderSummary(
    folderPath: String,
    entries: List<ArchiveEntryInfo>
): ArchiveFolderSummary {
    val under = entries.filter {
        !it.isDirectory && it.path.startsWith(folderPath + "/")
    }
    return ArchiveFolderSummary(under.size, under.sumOf { it.sizeBytes.coerceAtLeast(0L) })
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
    private val remoteSizeBytes: Long = 0L,
    /**
     * Identity for the parked-reader cache (file id + size): leaving
     * and re-opening the same archive reuses the opened reader and
     * its index instead of re-fetching the listing. Null disables
     * parking. Password-opened archives are never parked.
     */
    private val cacheKey: String? = null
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

    /**
     * Scroll state lives HERE, not in the pane composition
     * (2.1.12): opening an entry uncomposes the browser, and a
     * remember-ed Lazy state died with it — Back landed at the
     * top of the listing instead of where the user left it. The
     * state object is cached by the preview pane, so scroll (and
     * selection, already here) survive entry open/back and
     * layout switches.
     */
    val gridScrollState = LazyGridState()
    val listScrollState = LazyListState()

    /** One-line browser note (thumbnail cost, copy result). */
    var browserNote by mutableStateOf<String?>(null)

    // Named update*, not set*: a setLayout/setSelection function has
    // the same JVM signature as the layout/selection property setter.
    fun updateLayout(value: ViewMode) {
        layout = value
    }

    fun updateQuery(value: String) {
        if (value == query) return
        // Searching away cancels a queued open (2.1.9): it must
        // never land late and auto-push over the new results.
        cancelOpeningEntry()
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
        get() = if (!isRemote) null else when (remoteFormat) {
            ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_XZ,
            ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_ZST ->
                "Browsing online: this ${remoteFormat.label} archive has no " +
                    "index, so listing it reads through it once over ranged " +
                    "reads. Nothing is saved to Downloads."
            ArchiveFormat.SPLIT ->
                "This is one part of a split archive; the other parts are " +
                    "separate files."
            else ->
                "Browsing online: only the listing and the entries you open " +
                    "are fetched, not the whole archive."
        }

    var openingEntry by mutableStateOf<String?>(null)
        private set

    var openError by mutableStateOf<String?>(null)

    /** Set when an action needs the password mid-browse (encrypted ZIP entries). */
    var passwordPromptVisible by mutableStateOf(false)
    var passwordWrong by mutableStateOf(false)

    private var password: String? = null
    private var reader: ArchiveReader? = null
    private var remoteReader: RemoteArchiveReader? = null
    private var afterPassword: (() -> Unit)? = null
    private var started = false

    /**
     * The in-flight listing fetch and its byte source. Leaving the
     * archive cancels both — a cancelled opening must stop using
     * data at once, not keep fetching in the background and starve
     * the next page (archives verdict problem 3).
     */
    private var loadJob: Job? = null
    private var activeRemoteSource: MediaByteSource? = null
    private var maxFetchedBytes: Long = 0L

    /** True while the listing on screen came from the disk index
     *  cache and the reader is still opening behind it. */
    var listingFromCache by mutableStateOf(false)
        private set

    /**
     * Ctrl+scroll zoom inside the archive, remembered per layout:
     * zooming Details must not blow up List/Grid, and Details is
     * capped lower — at the old shared 2.5x its fixed columns pushed
     * Modified off-screen and one row filled the screen (2.1.7).
     * The legacy shared key seeds each layout once.
     */
    private var gridZoom by mutableStateOf(
        sortPrefs.getFloat("archive_zoom_grid", legacyZoom()).coerceIn(0.6f, 2.5f)
    )
    private var listZoom by mutableStateOf(
        sortPrefs.getFloat("archive_zoom_list", legacyZoom()).coerceIn(0.6f, 2f)
    )
    private var detailsZoom by mutableStateOf(
        sortPrefs.getFloat("archive_zoom_details", 1f).coerceIn(0.6f, DETAILS_ZOOM_MAX)
    )

    private fun legacyZoom(): Float =
        sortPrefs.getFloat("archive_layout_zoom", 1f)

    /** Zoom of the layout on screen only. */
    val layoutZoom: Float
        get() = when (layout) {
            ViewMode.GRID -> gridZoom
            ViewMode.LIST -> listZoom
            ViewMode.DETAILS -> detailsZoom
        }

    fun zoomLayout(factor: Float) {
        when (layout) {
            ViewMode.GRID -> {
                gridZoom = (gridZoom * factor).coerceIn(0.6f, 2.5f)
                sortPrefs.putFloat("archive_zoom_grid", gridZoom)
            }
            ViewMode.LIST -> {
                listZoom = (listZoom * factor).coerceIn(0.6f, 2f)
                sortPrefs.putFloat("archive_zoom_list", listZoom)
            }
            ViewMode.DETAILS -> {
                detailsZoom = (detailsZoom * factor).coerceIn(0.6f, DETAILS_ZOOM_MAX)
                sortPrefs.putFloat("archive_zoom_details", detailsZoom)
            }
        }
    }

    /**
     * Archive readers are not thread-safe (one operation at a time):
     * entry opens, remote extraction, prefetch and thumbnail
     * generation all serialise here instead of corrupting each
     * other — in grant order, not launch order (slice 8, D19/D45):
     * the entry the user just opened jumps queued thumbnail work,
     * and a thumbnail/prefetch holding the reader is aborted
     * through its guard instead of making the open wait out a
     * whole remote fetch behind a bare "Loading".
     */
    // The gate belongs to the reader, not this browser state
    // (2.1.9): it parks with the reader in the index cache and
    // is adopted back on reopen, so a disposed browser's
    // in-flight thumbnail/prefetch and the reopened browser's
    // work serialize on ONE gate instead of racing native
    // extract calls on the same SevenZip archive.
    private var readerGate = ArchiveReaderGate()

    /** Thumbnail/prefetch jobs + guards, cancelled on dispose. */
    private val backgroundJobs =
        java.util.Collections.synchronizedSet(mutableSetOf<Job>())
    private val backgroundGuards =
        java.util.Collections.synchronizedSet(mutableSetOf<ArchiveGuard>())

    private fun trackBackground(job: Job, guard: ArchiveGuard) {
        backgroundJobs += job
        backgroundGuards += guard
        job.invokeOnCompletion {
            backgroundJobs -= job
            backgroundGuards -= guard
        }
    }

    private fun adoptGate(gate: ArchiveReaderGate) {
        if (readerGate === gate) return
        readerGate.onSnapshot = null
        readerGate = gate
        bindGateSnapshot()
    }

    /** Named queue/bytes progress of the in-flight entry open. */
    var openProgress by mutableStateOf<ArchiveOpenProgress?>(null)
        private set

    private var openWaiterToken: Long? = null
    private var activeOpenGuard: ArchiveGuard? = null
    private var openJob: Job? = null
    private var activeExtractGuard: ArchiveGuard? = null
    private var extractJob: Job? = null
    private var lastProgressBytesAtMs = 0L

    init {
        bindGateSnapshot()
    }

    private fun bindGateSnapshot() {
        readerGate.onSnapshot = { snapshot ->
            val token = openWaiterToken
            val current = openProgress
            if (token != null && current != null &&
                current.stage != ArchiveOpenStage.WAITING_ARCHIVE
            ) {
                val ahead = archiveQueueAhead(snapshot, token)
                when {
                    ahead > 0 -> openProgress = current.copy(
                        stage = ArchiveOpenStage.QUEUED,
                        ahead = ahead,
                        holderWork = snapshot.holder?.work,
                        holderLabel = snapshot.holder?.label
                    )
                    ahead == 0 &&
                        current.stage == ArchiveOpenStage.QUEUED ->
                        openProgress = current.copy(
                            stage = ArchiveOpenStage.EXTRACTING,
                            ahead = 0,
                            holderWork = null,
                            holderLabel = null
                        )
                }
            }
        }
    }

    /**
     * Reverse path for an in-flight open (Cancel button, Esc, Back):
     * abort the extraction through its guard and drop the waiter, so
     * the entry never lands after the user already backed out.
     * Also stops a remote extraction batch showing as opening.
     */
    fun cancelOpeningEntry() {
        // Unconditional (2.1.9): during the password-prompt
        // re-open path neither openingEntry nor openProgress
        // is set, and Cancel/Esc must still stop the open
        // from resurrecting. Generation always advances.
        openGeneration++
        afterPassword = null
        passwordPromptVisible = false
        activeOpenGuard?.cancelled = true
        activeOpenGuard = null
        openJob?.cancel()
        openJob = null
        activeExtractGuard?.cancelled = true
        activeExtractGuard = null
        extractJob?.cancel()
        extractJob = null
        openWaiterToken = null
        openingEntry = null
        openProgress = null
        // Thumbnails stood down for the open; let cells re-ask.
        thumbnailEpoch++
    }

    fun start() {
        if (started && loadState !is ArchiveLoadState.Failed) return
        started = true
        load()
    }

    fun retry() {
        started = true
        load()
    }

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
        if (isRemote) {
            loadRemote(after)
            return
        }
        if (password == null && cacheKey != null) {
            parkedLocalReaders.take(cacheKey)?.let { parked ->
                reader = parked.reader
                adoptGate(parked.gate)
                loadState = ArchiveLoadState.Ready(
                    parked.reader.format, parked.reader.entries
                )
                after?.invoke()
                return
            }
        }
        if (password == null) {
            ArchiveIndexDiskCache.read(
                tempRoot, File(archivePath).length()
            )?.let { cached ->
                listingFromCache = true
                loadState = ArchiveLoadState.Ready(cached.format, cached.entries)
            }
        }
        if (loadState !is ArchiveLoadState.Ready) {
            loadState = ArchiveLoadState.Loading
        }
        val pw = password
        loadJob = scope.launch {
            val opened = withContext(Dispatchers.IO) {
                runCatching {
                    val previous = reader
                    reader = null
                    // Close only once the gate is idle (2.1.9):
                    // never concurrently with an in-flight
                    // extract on the previous reader.
                    if (previous != null) {
                        readerGate.runWhenIdle {
                            runCatching { previous.close() }
                        }
                    }
                    ArchiveEngine.open(File(archivePath), pw, ArchiveGuard.withDefaultDeadline())
                }
            }
            opened.fold(
                onSuccess = { newReader ->
                    reader = newReader
                    listingFromCache = false
                    loadState = ArchiveLoadState.Ready(newReader.format, newReader.entries)
                    if (pw == null) {
                        scope.launch(Dispatchers.IO) {
                            ArchiveIndexDiskCache.write(
                                tempRoot, newReader.format,
                                File(archivePath).length(), newReader.entries
                            )
                        }
                    }
                    after?.invoke()
                },
                onFailure = { failure ->
                    if (loadState is ArchiveLoadState.Ready) {
                        openError = failure.message
                            ?: "This archive could not be opened"
                    } else {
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
                }
            )
        }
    }

    private fun loadRemote(after: (() -> Unit)? = null) {
        val factory = remoteSourceFactory ?: return
        val format = remoteFormat ?: ArchiveFormat.ZIP
        val pw = password
        if (pw == null && cacheKey != null) {
            parkedRemoteReaders.take(cacheKey)?.let { parked ->
                remoteReader = parked.reader
                adoptGate(parked.gate)
                loadState = ArchiveLoadState.Ready(
                    parked.reader.format, parked.reader.entries
                )
                after?.invoke()
                return
            }
        }
        // Permanent index cache: a listing fetched once shows
        // instantly on every later open/back/Esc; the reader still
        // opens behind it for entry bytes, and only clearing the
        // app cache in Settings retires the cached index.
        if (pw == null) {
            ArchiveIndexDiskCache.read(tempRoot, remoteSizeBytes)?.let { cached ->
                listingFromCache = true
                loadState = ArchiveLoadState.Ready(cached.format, cached.entries)
            }
        }
        // Every format lists over ranged reads now (2.1.1): ZIP from
        // its central directory, 7z/RAR/TAR from their headers through
        // a seekable ranged stream, compressed tar by one honest scan.
        // The whole archive is never downloaded just to look inside.
        if (loadState !is ArchiveLoadState.Ready) {
            maxFetchedBytes = 0L
            loadState = ArchiveLoadState.Fetching(0L, remoteSizeBytes, remoteListingStage(format))
        }
        loadJob = scope.launch {
            val opened = withContext(Dispatchers.IO) {
                runCatching {
                    val previous = remoteReader
                    remoteReader = null
                    if (previous != null) {
                        readerGate.runWhenIdle {
                            runCatching { previous.close() }
                        }
                    }
                    val source = factory()
                    activeRemoteSource = source
                    RemoteArchiveReader.open(
                        source = source,
                        format = format,
                        password = pw,
                        guard = ArchiveGuard.withDefaultDeadline(),
                        onBytesFetched = { fetched ->
                            // Monotonic, always: a restart or a
                            // sniff-retry inside one opening must
                            // never show the counter dropping.
                            if (fetched > maxFetchedBytes) {
                                maxFetchedBytes = fetched
                            }
                            if (loadState !is ArchiveLoadState.Ready) {
                                loadState = ArchiveLoadState.Fetching(
                                    maxFetchedBytes, remoteSizeBytes,
                                    remoteListingStage(format)
                                )
                            }
                        }
                    )
                }
            }
            opened.fold(
                onSuccess = { newReader ->
                    remoteReader = newReader
                    activeRemoteSource = null
                    listingFromCache = false
                    loadState = ArchiveLoadState.Ready(newReader.format, newReader.entries)
                    if (pw == null) {
                        scope.launch(Dispatchers.IO) {
                            ArchiveIndexDiskCache.write(
                                tempRoot, newReader.format,
                                remoteSizeBytes, newReader.entries
                            )
                        }
                    }
                    after?.invoke()
                },
                onFailure = { failure ->
                    activeRemoteSource = null
                    if (loadState is ArchiveLoadState.Ready &&
                        failure !is PasswordRequiredException &&
                        failure !is WrongPasswordException
                    ) {
                        // Cached listing stays up; entry opens will
                        // name the failure instead of the whole
                        // archive vanishing.
                        openError = failure.message
                            ?: "This archive could not be opened online"
                    } else {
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
                }
            )
        }
    }

    // ---- virtual-folder navigation --------------------------------------

    // ---- listing index + rows memoisation (2.1.12) -------------------
    // rows() used to rebuild + re-sort the whole listing on every
    // recomposition (header, body, visible-window reporter,
    // selection checks each called it), and every folder row
    // re-scanned all entries for its summary/selection. The index
    // below is built once per listing identity; rows() is memoised
    // on (listing, folder, query, sort) and returns the same list
    // instance until one of those actually changes.
    private var listingIndexFor: List<ArchiveEntryInfo>? = null
    private var folderSummaries: Map<String, ArchiveFolderSummary> =
        emptyMap()
    private var folderEntryPaths: Map<String, List<String>> = emptyMap()
    private var imageEntryPaths: List<String> = emptyList()
    private var fileEntryCount: Int = 0
    private var listingEncrypted: Boolean = false
    private var packedSummaryFor: List<ArchiveEntryInfo>? = null
    private var packedSummaryCache: ArchivePackedSummary? = null

    private var rowsCache: List<ArchiveRow>? = null
    private var rowsCacheEntries: List<ArchiveEntryInfo>? = null
    private var rowsCacheFolder: String? = null
    private var rowsCacheQuery: String? = null
    private var rowsCacheSort: ArchiveSort? = null
    private var rowsCacheAscending: Boolean? = null

    /** Test-visible proof rows() memoises: real computes only. */
    internal var rowsComputeCount: Int = 0
        private set

    private fun ensureListingIndex(entries: List<ArchiveEntryInfo>) {
        if (listingIndexFor === entries) return
        listingIndexFor = entries
        val summaries = mutableMapOf<String, ArchiveFolderSummary>()
        val paths = mutableMapOf<String, MutableList<String>>()
        val images = mutableListOf<String>()
        var files = 0
        for (entry in entries) {
            if (entry.isDirectory) continue
            files++
            if (isArchiveImageEntry(entry)) images += entry.path
            var slash = entry.path.indexOf('/')
            while (slash >= 0) {
                val folder = entry.path.substring(0, slash)
                val prior = summaries[folder]
                summaries[folder] = ArchiveFolderSummary(
                    (prior?.itemCount ?: 0) + 1,
                    (prior?.sizeBytes ?: 0L) +
                        entry.sizeBytes.coerceAtLeast(0L)
                )
                paths.getOrPut(folder) { mutableListOf() } += entry.path
                slash = entry.path.indexOf('/', slash + 1)
            }
        }
        folderSummaries = summaries
        folderEntryPaths = paths
        imageEntryPaths = images
        fileEntryCount = files
        listingEncrypted = entries.any { it.encrypted }
    }

    /** Precomputed folder summary; no per-row entry scan. */
    fun folderSummary(folderPath: String): ArchiveFolderSummary? {
        val ready = loadState as? ArchiveLoadState.Ready ?: return null
        ensureListingIndex(ready.entries)
        return folderSummaries[folderPath]
    }

    /** Memoised header packed summary for the current listing. */
    fun packedSummary(): ArchivePackedSummary? {
        val ready = loadState as? ArchiveLoadState.Ready ?: return null
        if (packedSummaryFor !== ready.entries) {
            packedSummaryFor = ready.entries
            packedSummaryCache = archivePackedSummary(ready.entries)
        }
        return packedSummaryCache
    }

    /** File-entry count of the current listing (header). */
    fun fileEntryCount(): Int {
        val ready = loadState as? ArchiveLoadState.Ready ?: return 0
        ensureListingIndex(ready.entries)
        return fileEntryCount
    }

    /** Entry paths a row stands for, from the precomputed index. */
    private fun indexedRowPaths(row: ArchiveRow): List<String> =
        when (row) {
            is ArchiveRow.Entry -> listOf(row.info.path)
            is ArchiveRow.Folder -> {
                val ready = loadState as? ArchiveLoadState.Ready
                if (ready == null) {
                    emptyList()
                } else {
                    ensureListingIndex(ready.entries)
                    folderEntryPaths[row.path].orEmpty()
                }
            }
        }

    /** Entry paths a row stands for (context-menu extract/download). */
    fun rowEntryPaths(row: ArchiveRow): List<String> =
        indexedRowPaths(row)

    private fun indexedRangePaths(
        rows: List<ArchiveRow>,
        range: IntRange
    ): Set<String> = range
        .mapNotNull { rows.getOrNull(it) }
        .flatMap { indexedRowPaths(it) }
        .toSet()

    fun rows(): List<ArchiveRow> {
        val ready = loadState as? ArchiveLoadState.Ready
            ?: return emptyList()
        val cached = rowsCache
        if (cached != null &&
            rowsCacheEntries === ready.entries &&
            rowsCacheFolder == currentFolder &&
            rowsCacheQuery == query &&
            rowsCacheSort == sort &&
            rowsCacheAscending == sortAscending
        ) {
            return cached
        }
        rowsComputeCount++
        val computed = computeRows(ready)
        rowsCache = computed
        rowsCacheEntries = ready.entries
        rowsCacheFolder = currentFolder
        rowsCacheQuery = query
        rowsCacheSort = sort
        rowsCacheAscending = sortAscending
        return computed
    }

    private fun computeRows(
        ready: ArchiveLoadState.Ready
    ): List<ArchiveRow> {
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
        val target = normalizeArchiveEntryPath(path)
        if (target == currentFolder) return
        // Navigating away cancels a queued open (2.1.9).
        cancelOpeningEntry()
        currentFolder = target
    }

    fun navigateToCrumb(index: Int) {
        val target = if (index < 0) {
            ""
        } else {
            currentFolder.split('/').take(index + 1).joinToString("/")
        }
        if (target == currentFolder) return
        cancelOpeningEntry()
        currentFolder = target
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
        val paths = indexedRowPaths(row).toSet()
        if (paths.isEmpty()) return
        selection = if (paths.all { it in selection }) {
            selection - paths
        } else {
            selection + paths
        }
    }

    /** Shift+click / drag range over the visible rows, added to the base. */
    fun selectRowRange(rows: List<ArchiveRow>, range: IntRange, base: Set<String>) {
        selection = base + indexedRangePaths(rows, range)
    }

    fun selectAllVisible(rows: List<ArchiveRow>) {
        selection = selection + indexedRangePaths(rows, rows.indices)
    }

    fun invertVisible(rows: List<ArchiveRow>) {
        val visible = indexedRangePaths(rows, rows.indices)
        selection = (selection - visible) + (visible - selection)
    }

    /** Paths covered by arbitrary visible row indices, folders expanded. */
    fun pathsForRowIndices(rows: List<ArchiveRow>, indices: Collection<Int>): Set<String> =
        indices.flatMap { index ->
            rows.getOrNull(index)?.let { indexedRowPaths(it) }.orEmpty()
        }.toSet()

    /** A row reads selected when everything it stands for is selected. */
    fun isRowSelected(row: ArchiveRow): Boolean {
        val paths = indexedRowPaths(row)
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
        // Password check FIRST, before the remote branch (2.1.12):
        // remote extraction used to bypass the prompt entirely and
        // fail entry by entry on an encrypted archive. Selection
        // also survives a dismissed prompt: nothing is cleared
        // until extraction actually starts.
        val needsPassword = paths?.any { path ->
            ready.entries.firstOrNull { it.path == path }?.encrypted == true
        } ?: ready.entries.any { it.encrypted }
        if (needsPassword && password == null) {
            afterPassword = { extract(paths, destination, archiveLabel) }
            passwordWrong = false
            passwordPromptVisible = true
            return
        }
        if (isRemote && reader == null) {
            extractRemote(paths, destination, ready)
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

    /**
     * Remote extraction fetches each chosen entry's bytes only; it
     * runs here instead of the local job queue, which needs a file.
     */
    private fun extractRemote(
        paths: List<String>?,
        destination: File,
        ready: ArchiveLoadState.Ready
    ) {
        val wanted = ready.entries.filter {
            !it.isDirectory && (paths == null || it.path in paths)
        }
        clearSelection()
        val guard = ArchiveGuard()
        activeExtractGuard = guard
        // Serial batches (2.1.12): a second extract queues behind
        // the running batch instead of overwriting its guard/job
        // and interleaving entries + progress with it.
        val previousBatch = extractJob
        extractJob = scope.launch {
            previousBatch?.join()
            // Listing may be up from cache while the reader is
            // still opening: wait for it (bounded) instead of
            // silently dropping the extraction.
            var waitedMs = 0L
            while (remoteReader == null &&
                loadJob?.isActive == true && waitedMs < 120_000L
            ) {
                delay(100)
                waitedMs += 100
            }
            val active = remoteReader
            if (active == null) {
                if (activeExtractGuard === guard) {
                    activeExtractGuard = null
                }
                openError =
                    "This archive is still opening — try extracting again"
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val root = destination.canonicalFile
                    for (entry in wanted) {
                        guard.check()
                        val dest = File(destination, entry.path)
                        require(dest.canonicalFile.path.startsWith(root.path + File.separator)) {
                            "Entry path escapes the destination"
                        }
                        openingEntry = entry.path
                        openProgress = ArchiveOpenProgress(
                            entryPath = entry.path,
                            stage = ArchiveOpenStage.EXTRACTING,
                            ahead = 0,
                            holderWork = null,
                            holderLabel = null,
                            writtenBytes = 0,
                            totalBytes = entry.sizeBytes,
                            costNote = archiveRescanCostNote(
                                ready.format, entry.encrypted
                            )
                        )
                        // One gate grant per entry, not one for the
                        // whole batch: an entry the user opens
                        // mid-batch lands between entries instead of
                        // behind the entire extraction (D45).
                        // .part + verify + rename; an abort or
                        // failure deletes only the part, never a
                        // pre-existing file at dest (2.1.12).
                        readerGate.withReader(
                            ArchiveReaderWork.USER_EXTRACT,
                            entry.path,
                            guard
                        ) {
                            extractToDestSafely(dest, entry.sizeBytes) {
                                part ->
                                active.extract(entry.path, part, guard) {
                                    written, _ ->
                                    reportOpenBytes(entry, written)
                                }
                            }
                        }
                    }
                }
            }
            // Only clear the progress line if it is still this
            // batch's — a cancelled batch must not wipe the line of
            // an entry opened right after the cancel.
            if (activeExtractGuard === guard) {
                activeExtractGuard = null
                openingEntry = null
                openProgress = null
            }
            result.onFailure { failure ->
                if (failure !is ArchiveAbortedException &&
                    failure !is kotlinx.coroutines.CancellationException
                ) {
                    openError = failure.message
                        ?: "The entries could not be extracted"
                }
            }
        }
    }

    /** Throttled true-byte progress for the opening entry. */
    private fun reportOpenBytes(entry: ArchiveEntryInfo, written: Long) {
        val current = openProgress ?: return
        if (current.entryPath != entry.path) return
        val now = System.currentTimeMillis()
        if (written < entry.sizeBytes &&
            written - current.writtenBytes < 128 * 1024 &&
            now - lastProgressBytesAtMs < 150
        ) {
            return
        }
        lastProgressBytesAtMs = now
        openProgress = current.copy(
            stage = ArchiveOpenStage.EXTRACTING,
            ahead = 0,
            holderWork = null,
            holderLabel = null,
            writtenBytes = written,
            totalBytes = entry.sizeBytes
        )
    }

    // ---- opening one entry into its viewer --------------------------------

    /**
     * Extract the single [entry] into the capped temp area and hand the
     * file to [onReady]. The whole archive is never unpacked for this.
     */
    /** Sibling entries of the last opened entry, in visible row order. */
    var openedSiblings by mutableStateOf<List<ArchiveEntryInfo>>(emptyList())
        private set

    /** The entry currently open in its viewer, if any. */
    var openedEntryPath by mutableStateOf<String?>(null)
        private set

    // Latest open wins: rapid next/previous used to queue a full
    // extraction per press behind the reader and deliver
    // stale entries in order — "Loading picture…" that never
    // landed (2.1.5 archives verdict). The generation is re-checked
    // INSIDE the gate, so a superseded open never extracts at all,
    // and every path out of an open settles openingEntry — a cached
    // open landing while an earlier extraction was still in flight
    // used to leave openingEntry set forever, poisoning sibling
    // navigation and starving every thumbnail (2.1.6 verdict).
    private var openGeneration = 0

    /** The last entry an open was asked for; the retry door. */
    var lastOpenEntry by mutableStateOf<ArchiveEntryInfo?>(null)
        private set

    private val prefetchInFlight = mutableSetOf<String>()

    /** Size-verified extracted copy of [entry], or null. */
    fun cachedEntryFile(entry: ArchiveEntryInfo): File? {
        val dest = File(tempRoot, archiveEntryCacheName(entry.path))
        return dest.takeIf {
            entry.sizeBytes >= 0L && it.isFile &&
                it.length() == entry.sizeBytes &&
                it.canonicalFile.path.startsWith(
                    tempRoot.canonicalFile.path + File.separator
                )
        }
    }

    fun retryLastOpen(onReady: (File) -> Unit) {
        lastOpenEntry?.let { openEntry(it, onReady) }
    }

    fun openEntry(entry: ArchiveEntryInfo, onReady: (File) -> Unit) {
        val generation = ++openGeneration
        lastOpenEntry = entry
        // Latest open wins, truly: the superseded open is aborted
        // through its guard and its waiter dropped, instead of
        // extracting to completion behind the reader while the new
        // entry queues behind it (D19 jumped-to pictures).
        activeOpenGuard?.cancelled = true
        activeOpenGuard = null
        openJob?.cancel()
        openJob = null
        openWaiterToken = null
        // Next/previous inside an archive walk these siblings — the
        // entries of the folder/search the entry was opened from —
        // never the archive files outside.
        val visible = rows().filterIsInstance<ArchiveRow.Entry>().map { it.info }
        if (visible.any { it.path == entry.path }) {
            openedSiblings = visible
        } else if (openedSiblings.none { it.path == entry.path }) {
            openedSiblings = readyEntries().filter { !it.isDirectory }
        }
        if (entry.encrypted && password == null) {
            openingEntry = null
            openProgress = null
            afterPassword = { openEntry(entry, onReady) }
            passwordWrong = false
            passwordPromptVisible = true
            return
        }
        // Entry cache: a size-verified copy already extracted (this
        // session or an earlier one — the temp root is keyed by the
        // archive) opens instantly instead of re-fetching its ranges
        // on every switch back to it.
        cachedEntryFile(entry)?.let { cached ->
            openingEntry = null
            openProgress = null
            openError = null
            openedEntryPath = entry.path
            onReady(cached)
            warmThumbnailFromEntryCache(entry)
            thumbnailEpoch++
            prefetchImageNeighbours(entry)
            return
        }
        preemptBackgroundForOpen()
        openingEntry = entry.path
        openError = null
        // The guard deadline is the honest bound: readers check it
        // on every write, so a timed-out open actually stops
        // holding the reader instead of finishing as a zombie
        // behind the next entry (the old 180 s withTimeoutOrNull
        // could not interrupt the blocking extract).
        val guard = ArchiveGuard(OPEN_TIMEOUT_MS)
        activeOpenGuard = guard
        openProgress = ArchiveOpenProgress(
            entryPath = entry.path,
            stage = ArchiveOpenStage.EXTRACTING,
            ahead = 0,
            holderWork = null,
            holderLabel = null,
            writtenBytes = 0,
            totalBytes = entry.sizeBytes,
            costNote = archiveRescanCostNote(
                (loadState as? ArchiveLoadState.Ready)?.format
                    ?: remoteFormat,
                entry.encrypted
            )
        )
        openJob = scope.launch {
            // No prefetch wait (viewer overhaul): waiting here
            // meant the USER_OPEN never reached the gate, so a
            // thumbnail holding the reader was never aborted.
            // Background work was preempted above; the gate
            // grants this open next, and a landed prefetch is
            // taken as a cache hit inside the gate.
            if (generation != openGeneration) return@launch
            // Wait for the reader behind a cached listing (bounded:
            // a reader that never arrives names the failure).
            var waitedMs = 0L
            while (reader == null && remoteReader == null &&
                loadJob?.isActive == true && waitedMs < 120_000L
            ) {
                openProgress = openProgress?.copy(
                    stage = ArchiveOpenStage.WAITING_ARCHIVE,
                    ahead = 0,
                    holderWork = null,
                    holderLabel = null
                )
                delay(100)
                waitedMs += 100
            }
            if (generation != openGeneration) return@launch
            val activeReader = reader
            val activeRemote = remoteReader
            if (activeReader == null && activeRemote == null) {
                openingEntry = null
                openProgress = null
                openError = "This archive is still opening — try the entry again"
                return@launch
            }
            // No withTimeoutOrNull around blocking IO: it cannot
            // interrupt the extract, so the timed-out open kept
            // holding the reader as a zombie behind the next
            // entry. The guard deadline (checked on every write)
            // is the bound that actually stops the work.
            val result = run {
                withContext(Dispatchers.IO) {
                    runCatching {
                        readerGate.withReader(
                            ArchiveReaderWork.USER_OPEN,
                            entry.path,
                            guard,
                            onQueued = { token ->
                                openWaiterToken = token
                                // Publish the true queue position at
                                // once; later changes arrive through
                                // the gate snapshot listener.
                                val snapshot = readerGate.snapshot()
                                val ahead = archiveQueueAhead(snapshot, token)
                                if (ahead > 0) {
                                    openProgress = openProgress?.copy(
                                        stage = ArchiveOpenStage.QUEUED,
                                        ahead = ahead,
                                        holderWork = snapshot.holder?.work,
                                        holderLabel = snapshot.holder?.label
                                    )
                                }
                            }
                        ) {
                            // Superseded while queued: never extract.
                            if (generation != openGeneration) {
                                throw StaleEntryOpen()
                            }
                            openProgress = openProgress?.copy(
                                stage = ArchiveOpenStage.EXTRACTING,
                                ahead = 0,
                                holderWork = null,
                                holderLabel = null
                            )
                            // A prefetch may have landed it meanwhile.
                            cachedEntryFile(entry)
                                ?: extractEntryLocked(
                                    entry, activeReader, activeRemote,
                                    guard
                                ) { written ->
                                    reportOpenBytes(entry, written)
                                }
                        }
                    }
                }
            }
            if (generation != openGeneration) return@launch
            openingEntry = null
            openProgress = null
            openWaiterToken = null
            if (activeOpenGuard === guard) activeOpenGuard = null
            // Open settled: visible cells re-ask for thumbnails
            // that stood down while the open held the reader.
            thumbnailEpoch++
            result.fold(
                onSuccess = { file ->
                    openedEntryPath = entry.path
                    onReady(file)
                    warmThumbnailFromEntryCache(entry)
                    prefetchImageNeighbours(entry)
                },
                onFailure = { failure ->
                    when (failure) {
                        is StaleEntryOpen -> Unit
                        is ArchiveAbortedException,
                        is kotlinx.coroutines.CancellationException ->
                            openError = "Opening " +
                                entry.path.substringAfterLast('/') +
                                " took too long — try again"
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
                        else -> openError = failure.message
                            ?: "The entry could not be opened"
                    }
                }
            )
        }
    }

    /** Extract [entry] to its cache file. Caller holds the reader gate. */
    private fun extractEntryLocked(
        entry: ArchiveEntryInfo,
        activeReader: ArchiveReader?,
        activeRemote: RemoteArchiveReader?,
        guard: ArchiveGuard = ArchiveGuard(),
        onWritten: (Long) -> Unit = {}
    ): File {
        val dest = File(tempRoot, archiveEntryCacheName(entry.path))
        val root = tempRoot.canonicalFile
        require(dest.canonicalFile.path.startsWith(root.path + File.separator)) {
            "Entry path escapes the preview area"
        }
        // .part sibling, size-verified, renamed only when complete:
        // a partial or stale copy is never handed to a viewer, and
        // a failed re-extract keeps the copy already cached.
        return extractToDestSafely(dest, entry.sizeBytes) { part ->
            if (activeRemote != null) {
                activeRemote.extract(entry.path, part, guard) { written, _ ->
                    onWritten(written)
                }
            } else {
                activeReader!!.extract(entry.path, part, guard) { written, _ ->
                    onWritten(written)
                }
            }
        }
    }

    /**
     * Neighbour prefetch inside archives, like Gallery (2.1.6
     * verdict): the image entries either side of the open one are
     * extracted into the entry cache in the background, so next /
     * previous lands instantly instead of starting a fetch. Only
     * sane-size images, never ahead of an open the user asked for:
     * each job re-checks inside the reader mutex and steps aside.
     */
    private fun prefetchImageNeighbours(entry: ArchiveEntryInfo) {
        if (!isArchiveImageEntry(entry)) return
        // Never start while an open is in flight, and never for a
        // rescan format: each neighbour would re-read the whole
        // archive from the start behind the user's back (2.1.12).
        if (openingEntry != null) return
        val format = (loadState as? ArchiveLoadState.Ready)?.format
            ?: remoteFormat
        if (archiveIsRescanFormat(format, entry.encrypted)) return
        val index = openedSiblings.indexOfFirst { it.path == entry.path }
        if (index < 0) return
        val generation = openGeneration
        val neighbours = listOfNotNull(
            openedSiblings.getOrNull(index - 1),
            openedSiblings.getOrNull(index + 1)
        ).filter {
            isArchiveImageEntry(it) && cachedEntryFile(it) == null &&
                // Remote prefetch is speculative wire traffic: cap
                // it well below the thumbnail cap so it can never
                // starve the open the user actually asked for.
                (!isRemote || it.sizeBytes <= MAX_REMOTE_PREFETCH_BYTES)
        }
        if (neighbours.isEmpty()) return
        val prefetchGuard = ArchiveGuard(PREFETCH_TIMEOUT_MS)
        // ONE sequential job for both neighbours, after a short
        // settle delay: two parallel jobs queued two gate waiters
        // a fast switch then had to preempt, and an immediate
        // start raced the open that had just landed.
        val job = scope.launch {
            try {
                delay(PREFETCH_SETTLE_MS)
                for (neighbour in neighbours) {
                    if (generation != openGeneration ||
                        openingEntry != null
                    ) {
                        break
                    }
                    if (!prefetchInFlight.add(neighbour.path)) continue
                    try {
                        val activeReader = reader
                        val activeRemote = remoteReader
                        if (activeReader == null && activeRemote == null) {
                            break
                        }
                        withContext(Dispatchers.IO) {
                            runCatching {
                                readerGate.withReader(
                                    ArchiveReaderWork.PREFETCH,
                                    neighbour.path,
                                    prefetchGuard
                                ) {
                                    if (generation != openGeneration &&
                                        openingEntry != neighbour.path
                                    ) {
                                        throw ArchiveThumbnailYield()
                                    }
                                    if (cachedEntryFile(neighbour) == null) {
                                        extractEntryLocked(
                                            neighbour, activeReader,
                                            activeRemote,
                                            prefetchGuard
                                        ) { written ->
                                            if (openingEntry ==
                                                neighbour.path
                                            ) {
                                                reportOpenBytes(
                                                    neighbour, written
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } finally {
                        prefetchInFlight.remove(neighbour.path)
                    }
                }
            } finally {
                neighbours.forEach { prefetchInFlight.remove(it.path) }
            }
        }
        trackBackground(job, prefetchGuard)
    }


    // ---- one-level back + entry-to-entry navigation ---------------------

    /** Walks up one virtual folder; false when already at the root. */
    fun goUpFolder(): Boolean {
        if (currentFolder.isEmpty()) return false
        cancelOpeningEntry()
        currentFolder = currentFolder.substringBeforeLast('/', "")
        return true
    }

    /**
     * The listing's visible row window (2.1.9): a queued open
     * whose row the user has scrolled far away from cancels
     * instead of auto-pushing when it lands.
     */
    fun reportVisibleRows(firstVisible: Int, lastVisible: Int) {
        val opening = openingEntry ?: return
        val openingIndex = rows().indexOfFirst { row ->
            row is ArchiveRow.Entry && row.info.path == opening
        }
        if (archiveOpenStaleOnScroll(
                openingIndex, firstVisible, lastVisible
            )
        ) {
            cancelOpeningEntry()
        }
    }

    /** Index of the open entry among its siblings, or -1. */
    fun openedSiblingIndex(): Int =
        openedSiblings.indexOfFirst {
            it.path == (openingEntry ?: openedEntryPath)
        }

    /**
     * The sibling [delta] steps from the open entry (clamped, no
     * wraparound — first/last are their own controls), or null at the
     * edge. Pure index math lives in [archiveSiblingAt].
     */
    fun siblingEntry(delta: Int): ArchiveEntryInfo? =
        archiveSiblingAt(openedSiblings, openedSiblingIndex(), delta)

    fun firstSiblingEntry(): ArchiveEntryInfo? = openedSiblings.firstOrNull()

    fun lastSiblingEntry(): ArchiveEntryInfo? = openedSiblings.lastOrNull()

    // ---- entry thumbnails ------------------------------------------------

    private val thumbnailCache = mutableStateMapOf<String, ImageBitmap?>()
    private val thumbnailsInFlight = mutableSetOf<String>()

    /** Thumbnail jobs queued/running, for the header's honest label. */
    var thumbnailsInFlightCount by mutableStateOf(0)
        private set

    // A failed thumbnail is not failed forever: retry after a pause
    // (the reader may simply not have been open yet).
    private val thumbnailFailedAtMs = mutableMapOf<String, Long>()

    // Visible-window priority (2.1.9): the listing reports its
    // visible entry paths in order; thumbnail rank is distance
    // into that window, and the queue cap is ~2x visible.
    // Off-screen queued jobs are cancelled to make room for
    // visible ones instead of FIFO-blocking them.
    private var visibleThumbnailPaths: List<String> = emptyList()

    /** Bumped when background work is preempted by an open, so
     * visible cells re-ask for thumbnails afterwards instead of
     * staying blank until the next scroll. */
    var thumbnailEpoch by mutableIntStateOf(0)
        private set

    /**
     * An entry open preempts ALL background reader work
     * (viewer overhaul): queued thumbnails/prefetch are dropped
     * at the gate and their jobs/guards cancelled, so the open
     * waits for at most the holder's next guard check — never
     * behind a queue launched before the click, and fast
     * switching never accumulates stale opens/background.
     * Thumbnails re-ask via [thumbnailEpoch] once visible.
     */
    private fun preemptBackgroundForOpen() {
        readerGate.cancelQueuedBackground()
        synchronized(backgroundGuards) {
            backgroundGuards.forEach { it.cancelled = true }
        }
        synchronized(backgroundJobs) {
            backgroundJobs.forEach { it.cancel() }
        }
        thumbnailJobs.clear()
        thumbnailsInFlight.clear()
        thumbnailsInFlightCount = 0
        prefetchInFlight.clear()
        generateThumbnailsJob?.cancel()
        generateThumbnailsJob = null
        thumbnailEpoch++
    }
    private val thumbnailJobs =
        mutableMapOf<String, Pair<Job, ArchiveGuard>>()
    private var generateThumbnailsJob: Job? = null

    fun reportVisibleThumbnails(paths: List<String>) {
        visibleThumbnailPaths = paths
    }

    private fun thumbnailRank(path: String): Int {
        val index = visibleThumbnailPaths.indexOf(path)
        return if (index >= 0) index else Int.MAX_VALUE / 2
    }

    /**
     * Generate thumbnails for every image entry that lacks one —
     * the option inside archives he asked for. A background
     * sweep (2.1.9), not an unbounded queue dump: it yields
     * while an entry is opening and while the visible queue
     * is full, and visible thumbnails always outrank it.
     */
    fun generateThumbnails() {
        val ready = loadState as? ArchiveLoadState.Ready ?: return
        generateThumbnailsJob?.cancel()
        // The explicit door (2.1.12): auto-thumbnails skip remote
        // entries over the cap and rescan formats entirely, but a
        // user pressing Generate asked for them — with the cost
        // named, and opens still preempting every job.
        browserNote = when {
            archiveIsRescanFormat(
                ready.format,
                run {
                    ensureListingIndex(ready.entries)
                    listingEncrypted
                }
            ) ->
                "Making thumbnails for this ${ready.format.label} " +
                    "re-reads it from the start for each picture. " +
                    "Opening a picture still goes first."
            isRemote ->
                "Making thumbnails fetches each picture online. " +
                    "Opening a picture still goes first."
            else -> null
        }
        val entries = ready.entries.filter { isArchiveImageEntry(it) }
        generateThumbnailsJob = scope.launch {
            for (entry in entries) {
                while (openingEntry != null ||
                    thumbnailsInFlight.size >=
                    archiveThumbnailQueueCap(visibleThumbnailPaths.size)
                ) {
                    delay(120)
                }
                requestThumbnail(
                    entry, backgroundSweep = true, explicit = true
                )
            }
        }
    }

    /** True when an auto (visible-cell) thumbnail may queue. */
    fun thumbnailAutoWanted(entry: ArchiveEntryInfo): Boolean {
        val ready = loadState as? ArchiveLoadState.Ready ?: return false
        ensureListingIndex(ready.entries)
        return archiveAutoThumbnailAllowed(
            entry = entry,
            isRemote = isRemote,
            format = ready.format,
            archiveEncrypted = listingEncrypted
        )
    }

    /** Image entries still without a thumbnail job, for the label. */
    fun missingThumbnailCount(): Int {
        val ready = loadState as? ArchiveLoadState.Ready ?: return 0
        ensureListingIndex(ready.entries)
        return imageEntryPaths.count { path ->
            thumbnailCache[path] == null && path !in thumbnailsInFlight
        }
    }

    /**
     * The decoded thumbnail if it has landed, else null.
     * Composition-safe read only (2.1.9): queueing work is
     * [requestThumbnail], called from LaunchedEffect — never
     * during composition, where every recompose re-queued.
     */
    fun thumbnailFor(entry: ArchiveEntryInfo): ImageBitmap? {
        if (!isArchiveImageEntry(entry)) return null
        return thumbnailCache[entry.path]
    }

    /**
     * Queue one thumbnail at visible priority. Beyond the
     * ~2x-visible cap, an off-screen request waits (its cell
     * re-asks when visible; the sweep retries), and a visible
     * request cancels the farthest off-screen queued job.
     */
    fun requestThumbnail(
        entry: ArchiveEntryInfo,
        backgroundSweep: Boolean = false,
        explicit: Boolean = false
    ) {
        if (!isArchiveImageEntry(entry)) return
        if (!explicit) {
            // Open beats thumbnails (2.1.12): no auto queueing
            // while an open is in flight (cells re-ask on the
            // epoch bump when it settles), no auto fetch of big
            // remote entries, no auto rescan of stream formats.
            if (openingEntry != null) return
            if (!thumbnailAutoWanted(entry)) return
        }
        if (thumbnailCache.containsKey(entry.path)) {
            val held = thumbnailCache[entry.path]
            if (held != null) return
            val failedAt = thumbnailFailedAtMs[entry.path] ?: 0L
            if (System.currentTimeMillis() - failedAt < 30_000L) return
            thumbnailCache.remove(entry.path)
        }
        if (entry.path in thumbnailsInFlight) return
        val cap = archiveThumbnailQueueCap(visibleThumbnailPaths.size)
        if (thumbnailsInFlight.size >= cap) {
            val rank = thumbnailRank(entry.path)
            if (backgroundSweep || rank >= Int.MAX_VALUE / 2) return
            // Make room: cancel the farthest off-screen job.
            val farthest = thumbnailJobs.entries
                .filter { thumbnailRank(it.key) >= Int.MAX_VALUE / 2 }
                .maxByOrNull { thumbnailRank(it.key) }
                ?: return
            farthest.value.second.cancelled = true
            farthest.value.first.cancel()
            thumbnailsInFlight.remove(farthest.key)
            thumbnailJobs.remove(farthest.key)
            thumbnailsInFlightCount = thumbnailsInFlight.size
        }
        if (!thumbnailsInFlight.add(entry.path)) return
        thumbnailsInFlightCount = thumbnailsInFlight.size
        val guard = ArchiveGuard(THUMBNAIL_TIMEOUT_MS)
        val rank = thumbnailRank(entry.path) +
            if (backgroundSweep) 1_000_000 else 0
        val job = scope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        // Unified cache (2.1.12): a landed entry
                        // (opened/prefetched) thumbnails by decode
                        // alone — no reader, no re-fetch — and a
                        // landed thumbnail IS the entry cache file,
                        // so opening it afterwards is a cache hit.
                        val landed = cachedEntryFile(entry)
                        val extracted = landed ?: readerGate.withReader(
                            ArchiveReaderWork.THUMBNAIL,
                            entry.path,
                            guard,
                            rank = rank
                        ) {
                            // Re-check inside the gate: an open or
                            // prefetch may have landed it meanwhile.
                            cachedEntryFile(entry)
                                ?: extractThumbnailFile(entry, guard)
                        }
                        extracted?.let { decodeThumbnail(it) }
                    }
                }
                val failure = outcome.exceptionOrNull()
                if (failure is ArchiveAbortedException ||
                    failure is kotlinx.coroutines.CancellationException
                ) {
                    // Aborted for an open / made room for a
                    // visible thumbnail: not a failure, not
                    // cached as one — re-asked when visible.
                    return@launch
                }
                val bitmap = outcome.getOrNull()
                // Capped: a 111-image archive must not keep every
                // decoded thumbnail in memory for the life of the
                // browser.
                if (thumbnailCache.size >= MAX_THUMBNAIL_CACHE) {
                    thumbnailCache.keys.firstOrNull()
                        ?.let { thumbnailCache.remove(it) }
                }
                thumbnailCache[entry.path] = bitmap
                if (bitmap == null) {
                    thumbnailFailedAtMs[entry.path] =
                        System.currentTimeMillis()
                } else {
                    thumbnailFailedAtMs.remove(entry.path)
                }
            } finally {
                thumbnailsInFlight.remove(entry.path)
                thumbnailJobs.remove(entry.path)
                thumbnailsInFlightCount = thumbnailsInFlight.size
            }
        }
        thumbnailJobs[entry.path] = job to guard
        trackBackground(job, guard)
    }

    /**
     * Extract the entry's bytes to its thumbnail cache file.
     * Caller holds the reader gate. A .part sibling renamed only
     * when complete: an aborted thumbnail never leaves a partial
     * file that later decodes as a failure.
     */
    private fun extractThumbnailFile(
        entry: ArchiveEntryInfo,
        guard: ArchiveGuard
    ): File? {
        // The thumbnail file IS the entry cache file (hashed name,
        // 2.1.12): landing a thumbnail makes the open a cache hit
        // and vice versa. The old thumbs/ folder keyed by 32-bit
        // hashCode + raw name could collide and never shared.
        val activeRemote = remoteReader
        val activeReader = reader
        if (activeRemote == null && activeReader == null) return null
        return extractEntryLocked(entry, activeReader, activeRemote, guard)
    }

    /**
     * A landed open/prefetch is a thumbnail hit: decode from the
     * entry cache in the background, never holding the reader.
     */
    private fun warmThumbnailFromEntryCache(entry: ArchiveEntryInfo) {
        if (!isArchiveImageEntry(entry)) return
        if (thumbnailCache[entry.path] != null) return
        val cached = cachedEntryFile(entry) ?: return
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching { decodeThumbnail(cached) }.getOrNull()
            } ?: return@launch
            if (thumbnailCache.size >= MAX_THUMBNAIL_CACHE) {
                thumbnailCache.keys.firstOrNull()
                    ?.let { thumbnailCache.remove(it) }
            }
            thumbnailCache[entry.path] = bitmap
            thumbnailFailedAtMs.remove(entry.path)
        }
    }

    /**
     * Extract one entry to its cache file WITHOUT opening its
     * viewer — the copy/share/download-entry door. Cache hit
     * first; otherwise one USER_EXTRACT gate grant, so it queues
     * like user work and preempts background thumbnails.
     */
    fun extractEntryFile(
        entry: ArchiveEntryInfo,
        onReady: (File) -> Unit
    ) {
        if (entry.encrypted && password == null) {
            afterPassword = { extractEntryFile(entry, onReady) }
            passwordWrong = false
            passwordPromptVisible = true
            return
        }
        cachedEntryFile(entry)?.let {
            onReady(it)
            return
        }
        val guard = ArchiveGuard(OPEN_TIMEOUT_MS)
        scope.launch {
            var waitedMs = 0L
            while (reader == null && remoteReader == null &&
                loadJob?.isActive == true && waitedMs < 120_000L
            ) {
                delay(100)
                waitedMs += 100
            }
            val activeReader = reader
            val activeRemote = remoteReader
            if (activeReader == null && activeRemote == null) {
                openError =
                    "This archive is still opening — try the entry again"
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    readerGate.withReader(
                        ArchiveReaderWork.USER_EXTRACT,
                        entry.path,
                        guard
                    ) {
                        cachedEntryFile(entry) ?: extractEntryLocked(
                            entry, activeReader, activeRemote, guard
                        )
                    }
                }
            }
            result.fold(
                onSuccess = { onReady(it) },
                onFailure = { failure ->
                    when (failure) {
                        is PasswordRequiredException -> {
                            afterPassword = {
                                extractEntryFile(entry, onReady)
                            }
                            passwordWrong = false
                            passwordPromptVisible = true
                        }
                        is WrongPasswordException -> {
                            password = null
                            afterPassword = {
                                extractEntryFile(entry, onReady)
                            }
                            passwordWrong = true
                            passwordPromptVisible = true
                        }
                        else -> openError = failure.message
                            ?: "The entry could not be extracted"
                    }
                }
            )
        }
    }

    /**
     * Like [extractEntryFile], but the file handed over carries
     * the entry's real name (the cache name is a hash): copying or
     * sharing it pastes as the picture/document it is.
     */
    fun entryFileForSharing(
        entry: ArchiveEntryInfo,
        onReady: (File) -> Unit
    ) {
        extractEntryFile(entry) { cached ->
            scope.launch {
                val shared = withContext(Dispatchers.IO) {
                    runCatching {
                        val name = entry.path.substringAfterLast('/')
                            .ifBlank { cached.name }
                        val dir = File(tempRoot, "share")
                        copyToDestSafely(cached, File(dir, name))
                    }.getOrNull()
                }
                if (shared != null) {
                    onReady(shared)
                } else {
                    openError = "The entry could not be prepared"
                }
            }
        }
    }

    /** Decode an extracted thumbnail file. Runs off the reader gate. */
    private fun decodeThumbnail(cached: File): ImageBitmap? {
        // Skia decode, not ImageIO: ImageIO has no WebP reader, so
        // WebP entries silently never thumbnailed. Skia covers
        // JPEG/PNG/GIF/WebP/BMP the way the image viewer does.
        // Sampled (2.1.9): the codec decodes straight to
        // thumbnail size where the format supports it (JPEG
        // DCT scaling), instead of a full-size decode of a
        // multi-megapixel entry just to shrink it. Any codec
        // refusal falls back to the full decode below.
        val encoded = cached.readBytes()
        val maxSide = 320
        runCatching {
            val codec = org.jetbrains.skia.Codec.makeFromData(
                org.jetbrains.skia.Data.makeFromBytes(encoded)
            ) ?: return@runCatching null
            val scale = minOf(
                1f,
                maxSide.toFloat() /
                    maxOf(codec.width, codec.height).coerceAtLeast(1)
            )
            val bitmap = org.jetbrains.skia.Bitmap()
            bitmap.allocPixels(
                org.jetbrains.skia.ImageInfo(
                    (codec.width * scale).toInt().coerceAtLeast(1),
                    (codec.height * scale).toInt().coerceAtLeast(1),
                    org.jetbrains.skia.ColorType.BGRA_8888,
                    org.jetbrains.skia.ColorAlphaType.PREMUL
                )
            )
            codec.readPixels(bitmap)
            bitmap.asComposeImageBitmap()
        }.getOrNull()?.let { return it }
        val image = org.jetbrains.skia.Image.makeFromEncoded(encoded)
            ?: return null
        val scale = minOf(
            1f,
            maxSide.toFloat() / maxOf(image.width, image.height).coerceAtLeast(1)
        )
        val width = (image.width * scale).toInt().coerceAtLeast(1)
        val height = (image.height * scale).toInt().coerceAtLeast(1)
        val bitmap = org.jetbrains.skia.Bitmap()
        bitmap.allocPixels(
            org.jetbrains.skia.ImageInfo(
                width, height,
                org.jetbrains.skia.ColorType.BGRA_8888,
                org.jetbrains.skia.ColorAlphaType.PREMUL
            )
        )
        val canvas = org.jetbrains.skia.Canvas(bitmap)
        canvas.drawImageRect(
            image,
            org.jetbrains.skia.Rect.makeWH(
                image.width.toFloat(), image.height.toFloat()
            ),
            org.jetbrains.skia.Rect.makeWH(width.toFloat(), height.toFloat())
        )
        return bitmap.asComposeImageBitmap()
    }

    fun dispose() {
        openGeneration++
        activeOpenGuard?.cancelled = true
        activeOpenGuard = null
        openJob?.cancel()
        openJob = null
        activeExtractGuard?.cancelled = true
        activeExtractGuard = null
        extractJob?.cancel()
        extractJob = null
        openWaiterToken = null
        openProgress = null
        openingEntry = null
        prefetchInFlight.clear()
        // Dispose cancels thumbnail/prefetch explicitly (2.1.9):
        // their jobs used to outlive the browser and extract on
        // a parked reader under a new browser's gate.
        synchronized(backgroundGuards) {
            backgroundGuards.forEach { it.cancelled = true }
        }
        generateThumbnailsJob?.cancel()
        generateThumbnailsJob = null
        synchronized(backgroundJobs) {
            backgroundJobs.forEach { it.cancel() }
        }
        // Leaving stops the fetch: cancel the listing job and close
        // its byte source so no data keeps flowing in the
        // background. A parked (fully opened) reader is untouched.
        val wasLoading = loadJob?.isActive == true &&
            loadState !is ArchiveLoadState.Ready
        loadJob?.cancel()
        loadJob = null
        if (wasLoading) {
            runCatching { activeRemoteSource?.close() }
        }
        activeRemoteSource = null
        val held = reader
        reader = null
        val heldRemote = remoteReader
        remoteReader = null
        // Park the opened reader for an instant re-open of the same
        // archive instead of closing it and re-fetching the index.
        // Never park a password-opened reader.
        val parkKey = cacheKey?.takeIf {
            password == null && loadState is ArchiveLoadState.Ready
        }
        if (parkKey != null) {
            // The gate parks with the reader (2.1.9 ownership).
            held?.let {
                parkedLocalReaders.put(parkKey, ParkedReader(it, readerGate))
            }
            heldRemote?.let {
                parkedRemoteReaders.put(parkKey, ParkedReader(it, readerGate))
            }
        }
        // Re-entry must reload: a disposed browser that keeps its
        // Ready listing with a closed reader is the stuck-archive
        // trap (Esc out, back in, nothing opens).
        started = false
        if (loadState !is ArchiveLoadState.Failed) {
            loadState = ArchiveLoadState.Loading
        }
        thumbnailCache.clear()
        if (parkKey == null && (held != null || heldRemote != null)) {
            // Retire + close only when the gate is idle (2.1.9):
            // queued work cancelled, holder aborted, native
            // close never concurrent with an in-flight extract.
            readerGate.retireAndCloseWhenIdle {
                scope.launch(Dispatchers.IO) {
                    runCatching { held?.close() }
                    runCatching { heldRemote?.close() }
                }
            }
        }
    }

    /** A parked reader with the gate that owns its native calls. */
    private data class ParkedReader<T>(
        val reader: T,
        val gate: ArchiveReaderGate
    )

    companion object {
        /** Details rows carry fixed columns; beyond this they clip. */
        const val DETAILS_ZOOM_MAX = 1.6f

        // Eviction close waits for gate idle (2.1.9), on a
        // daemon thread so the cache caller's thread (possibly
        // composition) never blocks on a native close.
        private fun <T> evictParked(parked: ParkedReader<T>, close: (T) -> Unit) {
            parked.gate.retireAndCloseWhenIdle {
                Thread {
                    runCatching { close(parked.reader) }
                }.apply { isDaemon = true }.start()
            }
        }

        private val parkedLocalReaders =
            ArchiveIndexCache<ParkedReader<ArchiveReader>> { parked ->
                evictParked(parked) { it.close() }
            }
        private val parkedRemoteReaders =
            ArchiveIndexCache<ParkedReader<RemoteArchiveReader>> { parked ->
                evictParked(parked) { it.close() }
            }
    }
}


/** What one Esc / back press does inside an archive, innermost first. */
enum class ArchiveEscapeAction {
    CANCEL_OPENING, CLOSE_ENTRY, CLEAR_SEARCH, UP_FOLDER, EXIT_ARCHIVE
}

/**
 * Esc backs exactly ONE level (2.1.1): an open entry returns to the
 * archive list, a search clears, a folder walks up, and only at the
 * archive root does Esc leave the archive. Pure, pinned by tests.
 */
internal fun archiveEscapeAction(
    entryOpen: Boolean,
    query: String,
    currentFolder: String,
    openingEntry: Boolean = false
): ArchiveEscapeAction = when {
    // An opening in flight is the innermost thing: Esc cancels it
    // and stays where the user is, instead of closing the entry
    // and letting the finished open resurrect it (slice 8).
    openingEntry -> ArchiveEscapeAction.CANCEL_OPENING
    entryOpen -> ArchiveEscapeAction.CLOSE_ENTRY
    query.isNotBlank() -> ArchiveEscapeAction.CLEAR_SEARCH
    currentFolder.isNotEmpty() -> ArchiveEscapeAction.UP_FOLDER
    else -> ArchiveEscapeAction.EXIT_ARCHIVE
}

/** Sibling [delta] steps from [index] in [siblings], clamped; null at edges. */
internal fun <T> archiveSiblingAt(siblings: List<T>, index: Int, delta: Int): T? {
    if (siblings.isEmpty() || index !in siblings.indices) return null
    val target = index + delta
    return if (target in siblings.indices) siblings[target] else null
}

private val ARCHIVE_IMAGE_EXTENSIONS = setOf(
    "jpg", "jpeg", "png", "gif", "webp", "bmp",
    "avif", "jfif", "pjpeg", "pjp", "tif", "tiff", "heic", "heif", "jxl",
    "cur", "ico"
)

/** Image entries small enough to thumbnail without a huge fetch. */
internal fun isArchiveImageEntry(entry: ArchiveEntryInfo): Boolean =
    !entry.isDirectory && !entry.encrypted &&
        entry.path.substringAfterLast('.', "").lowercase() in ARCHIVE_IMAGE_EXTENSIONS &&
        entry.sizeBytes in 1..MAX_THUMBNAIL_ENTRY_BYTES

private const val MAX_THUMBNAIL_ENTRY_BYTES = 32L * 1024 * 1024
private const val MAX_THUMBNAIL_CACHE = 48

/** Auto-thumbnail wire cap for remote archives (2.1.12): a
 *  visible cell never fetches more than this on its own; bigger
 *  pictures thumbnail only through the explicit Generate door. */
internal const val MAX_REMOTE_AUTO_THUMBNAIL_BYTES = 2L * 1024 * 1024

/** Speculative neighbour prefetch wire cap, remote only. */
private const val MAX_REMOTE_PREFETCH_BYTES = 8L * 1024 * 1024

private const val PREFETCH_SETTLE_MS = 250L

/**
 * Rescan formats have no index: every entry extract re-reads
 * from the start (tar.gz family) or re-walks the solid/encrypted
 * block (password 7z). Auto-thumbnails and neighbour prefetch
 * are off for them; explicit Generate/open still work, with the
 * cost named.
 */
internal fun archiveIsRescanFormat(
    format: ArchiveFormat?,
    archiveEncrypted: Boolean
): Boolean = when (format) {
    ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_XZ,
    ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_ZST -> true
    ArchiveFormat.SEVEN_ZIP -> archiveEncrypted
    else -> false
}

/** Plain-words cost of opening one entry, or null when indexed. */
internal fun archiveRescanCostNote(
    format: ArchiveFormat?,
    entryEncrypted: Boolean
): String? = when {
    format == ArchiveFormat.TAR_GZ || format == ArchiveFormat.TAR_XZ ||
        format == ArchiveFormat.TAR_BZ2 ||
        format == ArchiveFormat.TAR_ZST ->
        "this ${format.label} has no index, so it is read from the start"
    format == ArchiveFormat.SEVEN_ZIP && entryEncrypted ->
        "encrypted 7z entries are read from the start of their block"
    else -> null
}

/**
 * May a visible cell queue this thumbnail on its own? Local
 * indexed archives: yes. Remote: only small entries. Rescan
 * formats: never — each thumbnail would re-read the archive.
 */
internal fun archiveAutoThumbnailAllowed(
    entry: ArchiveEntryInfo,
    isRemote: Boolean,
    format: ArchiveFormat?,
    archiveEncrypted: Boolean
): Boolean {
    if (!isArchiveImageEntry(entry)) return false
    if (archiveIsRescanFormat(format, archiveEncrypted)) return false
    if (isRemote && entry.sizeBytes > MAX_REMOTE_AUTO_THUMBNAIL_BYTES) {
        return false
    }
    return true
}

/** Failures of a finished extraction job, flattened for display. */
fun ArchiveExtractionQueue.failuresOf(jobId: Long): List<ArchiveEntryFailure> =
    jobs.value.firstOrNull { it.id == jobId }?.failures.orEmpty()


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

/** Internal control flow: a thumbnail job stepping aside for an entry open. */
private class ArchiveThumbnailYield : Exception()

/** Internal control flow: an entry open superseded by a newer one. */
private class StaleEntryOpen : Exception()

/** One entry open may take at most this long before failing honestly. */
private const val OPEN_TIMEOUT_MS = 180_000L

/** Background work bounds: a stuck prefetch/thumbnail frees the reader. */
private const val PREFETCH_TIMEOUT_MS = 120_000L
private const val THUMBNAIL_TIMEOUT_MS = 25_000L

/**
 * Extracted entries live under a short ASCII cache name, never
 * their nested archive path (2.1.5 archives verdict: PDFs
 * inside the huge zip "could not be opened" and "Open with the
 * system app" did not register). Deep temp roots plus nested
 * entry paths overflow Windows' path limits and non-ASCII entry
 * names break PDFium's path API; a hashed name with the real
 * extension opens everywhere. The entry's own name still drives
 * titles and type detection.
 */
internal fun archiveEntryCacheName(entryPath: String): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(entryPath.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
        .take(24)
    val extension = entryPath.substringAfterLast('/', entryPath)
        .substringAfterLast('.', "")
        .lowercase()
        .filter { it.isLetterOrDigit() }
        .take(10)
    return if (extension.isEmpty()) {
        "entry-$digest"
    } else {
        "entry-$digest.$extension"
    }
}
