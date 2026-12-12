package com.drdisagree.teledrive.presentation.settings

import com.drdisagree.teledrive.domain.repository.StorageExplorerEntry
import com.drdisagree.teledrive.domain.repository.StorageExplorerRoot
import com.drdisagree.teledrive.domain.repository.ThumbnailFolderUsage
import com.drdisagree.teledrive.domain.repository.ThumbnailQueueItem

/**
 * Pure list rules for the managers (field test B4/B7). The chips and
 * sort menu used to touch only the rows below the fold while the
 * Locations / Folders list the user was looking at never changed —
 * "just for show". Every visible list now goes through here, so a
 * chip or sort visibly changes what is on screen, and the counts
 * beside them are the true matching counts.
 */

internal fun storageRootsVisible(
    roots: List<StorageExplorerRoot>,
    filter: String,
    sort: String,
    query: String
): List<StorageExplorerRoot> {
    val filtered = roots.filter { root ->
        (filter == "ALL" ||
            (filter == "CACHE" && root.category == "Cache") ||
            (filter == "DELETABLE" && root.canDeleteContents)) &&
            (query.isBlank() ||
                root.name.contains(query, ignoreCase = true) ||
                root.path.contains(query, ignoreCase = true))
    }
    return when (sort) {
        "SMALLEST" -> filtered.sortedBy { it.sizeBytes }
        "NEWEST" -> filtered.sortedByDescending { it.lastModifiedAt }
        "OLDEST" -> filtered.sortedBy { it.lastModifiedAt }
        "NAME_ASC" -> filtered.sortedBy { it.name.lowercase() }
        "NAME_DESC" -> filtered.sortedByDescending { it.name.lowercase() }
        else -> filtered.sortedByDescending { it.sizeBytes }
    }
}

/** Visible page plus the true total that matches (never a fake cap). */
internal fun storageEntriesVisible(
    entries: List<StorageExplorerEntry>,
    rootId: String?,
    currentPath: String?,
    filter: String,
    sort: String,
    query: String,
    limit: Int = 500
): Pair<List<StorageExplorerEntry>, Int> {
    val filtered = entries.filter { entry ->
        // Browsing inside a folder matches by path, not root:
        // entries are deduped to their most specific root, so a
        // child of App data may carry the App cache root id.
        (rootId == null || currentPath != null || entry.rootId == rootId) &&
            // Browsing a folder shows its direct children; searching
            // still looks everywhere under the chosen location.
            (currentPath == null || query.isNotBlank() ||
                entry.parentPath == currentPath) &&
            (filter == "ALL" ||
                (filter == "CACHE" && entry.category == "Cache") ||
                (filter == "DELETABLE" && entry.canDelete)) &&
            (query.isBlank() ||
                entry.name.contains(query, ignoreCase = true) ||
                entry.path.contains(query, ignoreCase = true))
    }
    val sorted = when (sort) {
        "SMALLEST" -> filtered.sortedBy { it.sizeBytes }
        "NEWEST" -> filtered.sortedByDescending { it.lastModifiedAt }
        "OLDEST" -> filtered.sortedBy { it.lastModifiedAt }
        "NAME_ASC" -> filtered.sortedBy { it.name.lowercase() }
        "NAME_DESC" -> filtered.sortedByDescending { it.name.lowercase() }
        else -> filtered.sortedByDescending { it.sizeBytes }
    }
    return sorted.take(limit) to sorted.size
}

internal fun thumbnailFoldersVisible(
    folders: List<ThumbnailFolderUsage>,
    filter: String,
    folderSort: String
): List<ThumbnailFolderUsage> {
    val filtered = folders.filter { folder ->
        when (filter) {
            "GENERATED" -> folder.generatedFiles > 0
            "MISSING" -> folder.missingFiles > 0
            else -> true
        }
    }
    return when (folderSort) {
        "MOST_GENERATED" -> filtered.sortedByDescending { it.generatedFiles }
        "CACHE_LARGEST" -> filtered.sortedByDescending { it.totalBytes }
        "CACHE_SMALLEST" -> filtered.sortedBy { it.totalBytes }
        "NAME_ASC" -> filtered.sortedBy { it.name.lowercase() }
        "NAME_DESC" -> filtered.sortedByDescending { it.name.lowercase() }
        else -> filtered.sortedByDescending { it.missingFiles }
    }
}

/** What one queue row is actually doing right now, in plain words. */
internal fun queueRowState(
    item: ThumbnailQueueItem,
    currentFileId: String?,
    now: Long
): String = when {
    item.fileId == currentFileId -> "Generating now"
    item.isPaused -> "Paused"
    item.attempts >= ThumbnailQueueItem.FAILED_ATTEMPTS ->
        "Failed after ${item.attempts} attempts — Retry to try again"
    item.attempts > 0 && item.queuedAt > now ->
        "Attempt ${item.attempts} failed — waiting to retry"
    item.attempts > 0 -> "Waiting — ${item.attempts} attempt(s) so far"
    else -> "Waiting"
}

/** Measured rate only; null until something has actually finished. */
internal fun thumbnailsPerMinute(done: Int, elapsedMs: Long): Double? =
    if (done <= 0 || elapsedMs <= 0) null else done * 60_000.0 / elapsedMs

/**
 * The managers' selection count, explained (2.1.2: "134 selected"
 * while the visible rows were unchecked, because checked folders
 * and locations count everything deletable inside them). Returns
 * null when the plain count already says it all.
 */
fun managerSelectionBreakdown(
    selectedTotal: Int,
    selectedVisibleRows: Int,
    selectedInsideFolders: Int
): String? {
    if (selectedTotal <= 0) return null
    if (selectedInsideFolders <= 0) return null
    val rowWord = if (selectedVisibleRows == 1) "row" else "rows"
    val insideWord = if (selectedInsideFolders == 1) "item" else "items"
    return "$selectedVisibleRows $rowWord you ticked here + " +
        "$selectedInsideFolders $insideWord inside the folders and " +
        "locations you ticked"
}

/** Queue row folder label: plain words, folder name kept as-is. */
fun queueFolderLabel(folderPath: String?): String? =
    folderPath?.takeIf { it.isNotBlank() }?.let { "in $it" }

/** Attempts are only worth a label once something was attempted. */
fun queueAttemptsLabel(attempts: Int): String? =
    if (attempts > 0) "Attempts: $attempts" else null
