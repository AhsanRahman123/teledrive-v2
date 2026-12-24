package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.StorageExplorerDeleteResult
import com.drdisagree.teledrive.domain.repository.StorageExplorerEntry
import com.drdisagree.teledrive.domain.repository.StorageExplorerRepository
import com.drdisagree.teledrive.domain.repository.StorageExplorerRoot
import com.drdisagree.teledrive.domain.repository.StorageExplorerSnapshot
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Storage Explorer backend (parity item 35), adapted from the modified
 * line to v2's paths. Deletion is allowlisted to cache roots only:
 * app data, the database, TDLib session files and the user's download
 * folder are inventory-only here, never deleted by path.
 */
class StorageExplorerRepositoryImpl(
    private val storagePaths: AppStoragePaths,
    private val telegramClient: TelegramClient,
    private val settingsRepository: SettingsRepository
) : StorageExplorerRepository {

    private val _scanProgress = MutableStateFlow<String?>(null)
    override val scanProgress: StateFlow<String?> = _scanProgress

    private data class RootSpec(
        val id: String,
        val name: String,
        val file: File,
        val category: String
    )

    override suspend fun scan(): StorageExplorerSnapshot = withContext(Dispatchers.IO) {
        _scanProgress.value = "Scanning app storage"
        try {
            val specs = rootSpecs()
            val roots = mutableListOf<StorageExplorerRoot>()
            val entries = mutableListOf<StorageExplorerEntry>()
            val warnings = mutableListOf<String>()
            for (spec in specs) {
                _scanProgress.value = "Scanning ${spec.name}"
                val root = spec.file.absoluteFile
                var size = 0L
                var files = 0
                var dirs = 0
                if (root.exists()) {
                    var unreadable = 0
                    val walk = if (root.isDirectory) {
                        // pc2116: unreadable nodes counted + warned,
                        // never silently undercounted or fatal.
                        root.walkTopDown()
                            .onFail { _, _ -> unreadable++ }
                            .asSequence()
                    } else {
                        sequenceOf(root)
                    }
                    val collected = mutableListOf<File>()
                    for (item in walk) {
                        if (item.isDirectory) {
                            dirs++
                        } else if (item.isFile) {
                            files++
                            size += item.length()
                        }
                        if (item != root && entries.size + collected.size < MAX_ENTRIES) {
                            collected += item
                        }
                    }
                    // Directory sizes come from the collected file rows
                    // (prefix sums), never a fresh walk per folder.
                    val fileRows = collected.filter { it.isFile }
                        .map { it.absolutePath to it.length() }
                    for (item in collected) {
                        entries += entryFor(spec, root, item, fileRows)
                    }
                    if (entries.size >= MAX_ENTRIES) {
                        warnings += "Only the first $MAX_ENTRIES items are listed; " +
                            "totals still cover everything."
                    }
                    if (unreadable > 0) {
                        warnings += "$unreadable unreadable path(s) under " +
                            "${root.path} were skipped — totals are a floor."
                    }
                }
                roots += StorageExplorerRoot(
                    id = spec.id,
                    name = spec.name,
                    path = root.path,
                    category = spec.category,
                    exists = root.exists(),
                    isDirectory = root.isDirectory,
                    sizeBytes = size,
                    fileCount = files,
                    directoryCount = dirs,
                    canDeleteContents = canDeleteContentsOf(root),
                    protectionReason = if (canDeleteContentsOf(root)) {
                        null
                    } else {
                        protectionReason(spec.category)
                    },
                    lastModifiedAt = root.lastModified()
                )
            }
            // The app-data root contains the others; totals come from it
            // alone so overlapping roots are never double-counted.
            val appData = roots.firstOrNull { it.id == APP_DATA_ID }
            StorageExplorerSnapshot(
                scannedAt = System.currentTimeMillis(),
                totalBytes = appData?.sizeBytes ?: roots.sumOf { it.sizeBytes },
                fileCount = appData?.fileCount ?: roots.sumOf { it.fileCount },
                directoryCount = appData?.directoryCount
                    ?: roots.sumOf { it.directoryCount },
                roots = roots,
                // Overlapping roots (App data contains App files,
                // App cache, Telegram files; App cache contains the
                // thumbnail cache) each walked the same paths, so
                // All files showed temp/documents rows repeated
                // once per root (2.1.2 managers test). One row per
                // path: the most specific root wins, deletable
                // beats protected.
                entries = dedupeStorageEntries(entries, roots),
                warnings = warnings.distinct()
            )
        } finally {
            _scanProgress.value = null
        }
    }

    override suspend fun delete(paths: List<String>): StorageExplorerDeleteResult =
        withContext(Dispatchers.IO) {
            var deletedFiles = 0
            var deletedBytes = 0L
            var skipped = 0
            val failed = mutableListOf<String>()
            // Deepest first so folders empty out before their own turn.
            for (path in paths.distinct().sortedByDescending { it.length }) {
                val file = File(path).absoluteFile
                if (!isDeletablePath(file)) {
                    skipped++
                    continue
                }
                if (!file.exists()) continue
                val size = if (file.isFile) {
                    file.length()
                } else {
                    file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                }
                val count = if (file.isFile) {
                    1
                } else {
                    file.walkTopDown().count { it.isFile }
                }
                if (file.deleteRecursively()) {
                    deletedFiles += count
                    deletedBytes += size
                } else {
                    failed += path
                }
            }
            StorageExplorerDeleteResult(deletedFiles, deletedBytes, skipped, failed)
        }

    override suspend fun clearTelegramDownloads(): Boolean = runCatching {
        telegramClient.clearDownloadedFiles()
        true
    }.onFailure {
        SafeLog.w(TAG, "Clearing Telegram's downloads failed", it)
    }.getOrDefault(false)

    private suspend fun rootSpecs(): List<RootSpec> {
        val dataDir = storagePaths.filesDir.parentFile ?: storagePaths.filesDir
        val specs = mutableListOf(
            RootSpec(APP_DATA_ID, "App data", dataDir, CATEGORY_APP_DATA),
            RootSpec("FILES", "App files", storagePaths.filesDir, CATEGORY_APP_DATA),
            RootSpec("CACHE", "App cache", storagePaths.cacheDir, CATEGORY_CACHE),
            RootSpec(
                "TDLIB_FILES",
                "Telegram downloaded files",
                File(File(storagePaths.filesDir, "tdlib"), "files"),
                CATEGORY_TELEGRAM
            ),
            RootSpec(
                "THUMBNAILS",
                "Thumbnail cache",
                File(storagePaths.cacheDir, "thumbnails"),
                CATEGORY_CACHE
            )
        )
        storagePaths.externalCacheDir?.let {
            specs += RootSpec("EXTERNAL_CACHE", "External cache", it, CATEGORY_CACHE)
        }
        val downloadDirectory = runCatching {
            settingsRepository.preferences.first().downloadDirectory
        }.getOrNull()
        if (!downloadDirectory.isNullOrBlank()) {
            specs += RootSpec(
                "DOWNLOADS",
                "Pranto Drive downloads",
                File(downloadDirectory),
                CATEGORY_DOWNLOADS
            )
        }
        return specs
    }

    private fun entryFor(
        spec: RootSpec,
        root: File,
        item: File,
        fileRows: List<Pair<String, Long>>
    ): StorageExplorerEntry {
        val category = categoryFor(item)
        val deletable = isDeletablePath(item)
        val prefix = item.absolutePath + File.separator
        val descendants = if (item.isDirectory) {
            fileRows.filter { it.first.startsWith(prefix) }
        } else {
            emptyList()
        }
        return StorageExplorerEntry(
            path = item.absolutePath,
            rootId = spec.id,
            parentPath = item.parentFile?.absolutePath ?: root.absolutePath,
            name = item.name,
            category = category,
            sizeBytes = if (item.isFile) {
                item.length()
            } else {
                descendants.sumOf { it.second }
            },
            lastModifiedAt = item.lastModified(),
            isDirectory = item.isDirectory,
            fileCount = descendants.size,
            canDelete = deletable,
            protectionReason = if (deletable) null else protectionReason(category)
        )
    }

    private fun categoryFor(item: File): String {
        val path = item.absolutePath
        val tdlib = File(storagePaths.filesDir, "tdlib").absolutePath
        return when {
            path.startsWith(tdlib) -> CATEGORY_TELEGRAM
            isInside(item, storagePaths.cacheDir) ||
                storagePaths.externalCacheDir?.let { isInside(item, it) } == true ->
                CATEGORY_CACHE
            else -> CATEGORY_APP_DATA
        }
    }

    private fun cacheRoots(): List<File> =
        listOfNotNull(storagePaths.cacheDir, storagePaths.externalCacheDir)
            .map { it.absoluteFile }

    private fun isDeletableRoot(root: File): Boolean =
        cacheRoots().any { it.absolutePath == root.absolutePath }

    /**
     * A location whose contents may be deleted: a cache root itself,
     * or a folder inside one (Thumbnail cache lives inside App
     * cache — its contents were deletable item by item while the
     * location claimed "Can delete" did not apply to it).
     */
    private fun canDeleteContentsOf(root: File): Boolean =
        isDeletableRoot(root) || isDeletablePath(root)

    /** Only strict descendants of a cache root may be deleted by path. */
    private fun isDeletablePath(file: File): Boolean =
        cacheRoots().any { root ->
            file.absolutePath != root.absolutePath && isInside(file, root)
        }

    private fun isInside(file: File, root: File): Boolean {
        val rootPath = root.absoluteFile.path
        val path = file.absoluteFile.path
        return path == rootPath || path.startsWith(rootPath + File.separator)
    }

    private fun protectionReason(category: String): String = when (category) {
        CATEGORY_TELEGRAM ->
            "Telegram session and downloaded files are managed by the app; " +
                "use Clear Telegram downloaded cache instead."
        CATEGORY_DOWNLOADS ->
            "Your download folder is yours; delete files there in your file manager."
        else -> "App data is managed by the app and cannot be deleted here."
    }

    private companion object {
        const val TAG = "StorageExplorer"
        const val APP_DATA_ID = "APP_DATA"
        const val MAX_ENTRIES = 5_000
        const val CATEGORY_APP_DATA = "App data"
        const val CATEGORY_CACHE = "Cache"
        const val CATEGORY_TELEGRAM = "Telegram"
        const val CATEGORY_DOWNLOADS = "Downloads"
    }
}


/**
 * One entry per path across overlapping roots. Preference: a
 * deletable row over a protected one, then the longest (most
 * specific) root path, then first seen. Pure; pinned by tests.
 */
internal fun dedupeStorageEntries(
    entries: List<StorageExplorerEntry>,
    roots: List<StorageExplorerRoot>
): List<StorageExplorerEntry> {
    val rootPathLength = roots.associate { it.id to it.path.length }
    val best = LinkedHashMap<String, StorageExplorerEntry>()
    for (entry in entries) {
        val existing = best[entry.path]
        if (existing == null || storageEntryRank(entry, rootPathLength) >
            storageEntryRank(existing, rootPathLength)
        ) {
            best[entry.path] = entry
        }
    }
    return best.values.toList()
}

private fun storageEntryRank(
    entry: StorageExplorerEntry,
    rootPathLength: Map<String, Int>
): Long =
    (if (entry.canDelete) 1L shl 40 else 0L) +
        (rootPathLength[entry.rootId] ?: 0)
