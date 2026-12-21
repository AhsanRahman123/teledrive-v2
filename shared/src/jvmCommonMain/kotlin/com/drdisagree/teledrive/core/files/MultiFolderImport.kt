package com.drdisagree.teledrive.core.files

import java.io.File

/**
 * vc254 multi-folder upload planning (PC port).
 *
 * Pure, iterative (no recursion: deep trees cannot blow the stack) helpers
 * shared by the picker preview and the import pipeline:
 * - [minimalFolderRoots]: parent + child both selected keeps the parent
 *   only, so child files upload once. Windows separators and case are
 *   normalised for the comparison; the caller's spelling is kept.
 * - [countFolderSelection]: truthful files/bytes/folders/empty/unreadable
 *   preview over the deduped roots, cancellable, with progress callbacks.
 * - [planImportSources]: dedupes expanded sources and renames same-named
 *   top folders coming from different parents inside one batch ("Alpha",
 *   "Alpha (2)") so two different folders never merge silently.
 */

data class FolderSelectionCount(
    val folders: Int = 0,
    val files: Int = 0,
    val bytes: Long = 0L,
    val emptyFiles: Int = 0,
    val unreadable: Int = 0
)

private fun normalisedPath(path: String): String =
    path.replace('\\', '/').trimEnd('/')

fun minimalFolderRoots(paths: List<String>): List<String> {
    val kept = mutableListOf<String>()
    val keptNormalised = mutableListOf<String>()
    // Shortest first so a parent is always considered before its children.
    val ordered = paths
        .filter { normalisedPath(it).isNotEmpty() }
        .distinctBy { normalisedPath(it).lowercase() }
        .sortedBy { normalisedPath(it).length }
    for (path in ordered) {
        val normalised = normalisedPath(path)
        val covered = keptNormalised.any { parent ->
            normalised.equals(parent, ignoreCase = true) ||
                normalised.startsWith("$parent/", ignoreCase = true)
        }
        if (!covered) {
            kept += path
            keptNormalised += normalised
        }
    }
    // Keep the caller's order for display stability.
    val order = paths.map { normalisedPath(it).lowercase() }
    return kept.sortedBy { order.indexOf(normalisedPath(it).lowercase()) }
}

fun countFolderSelection(
    paths: List<String>,
    isCancelled: () -> Boolean,
    onProgress: (FolderSelectionCount) -> Unit = {}
): FolderSelectionCount? {
    var count = FolderSelectionCount()
    var sinceProgress = 0
    val visitedDirs = HashSet<String>()
    val stack = ArrayDeque<File>()
    for (root in minimalFolderRoots(paths)) {
        val dir = File(root)
        if (dir.isDirectory) stack.addLast(dir)
        else count = count.copy(unreadable = count.unreadable + 1)
    }
    while (stack.isNotEmpty()) {
        if (isCancelled()) return null
        val dir = stack.removeLast()
        val canonical = runCatching { dir.canonicalPath }.getOrNull() ?: dir.absolutePath
        if (!visitedDirs.add(canonical.lowercase())) continue
        count = count.copy(folders = count.folders + 1)
        val children = runCatching { dir.listFiles() }.getOrNull()
        if (children == null) {
            count = count.copy(unreadable = count.unreadable + 1)
            continue
        }
        for (child in children) {
            if (isCancelled()) return null
            when {
                child.isDirectory -> stack.addLast(child)
                child.isFile -> {
                    if (!child.canRead()) {
                        count = count.copy(unreadable = count.unreadable + 1)
                    } else {
                        val size = child.length()
                        count = if (size > 0L) {
                            count.copy(files = count.files + 1, bytes = count.bytes + size)
                        } else {
                            count.copy(emptyFiles = count.emptyFiles + 1)
                        }
                    }
                    if (++sinceProgress >= 200) {
                        sinceProgress = 0
                        onProgress(count)
                    }
                }
            }
        }
    }
    onProgress(count)
    return count
}

fun planImportSources(sources: List<ImportSource>): List<ImportSource> {
    if (sources.isEmpty()) return sources
    // Assign a unique top-folder name per picked root, in first-seen order.
    val topByRoot = LinkedHashMap<String, String>()
    val takenTops = HashSet<String>()
    for (source in sources) {
        val top = source.relativeFolder.substringBefore('/')
        if (top.isEmpty()) continue
        val rootKey = source.rootReference.ifEmpty { top }
        if (rootKey in topByRoot) continue
        var candidate = top
        var suffix = 2
        while (candidate.lowercase() in takenTops) {
            candidate = "$top (${suffix++})"
        }
        takenTops += candidate.lowercase()
        topByRoot[rootKey] = candidate
    }
    val renamed = sources.map { source ->
        val top = source.relativeFolder.substringBefore('/')
        if (top.isEmpty()) return@map source
        val replacement = topByRoot[source.rootReference.ifEmpty { top }] ?: top
        if (replacement == top) source
        else source.copy(
            relativeFolder = replacement + source.relativeFolder.removePrefix(top)
        )
    }
    val seenFiles = HashSet<String>()
    val seenFolders = HashSet<String>()
    return renamed.filter { source ->
        if (source.folderOnly) {
            seenFolders.add(source.relativeFolder.lowercase())
        } else {
            seenFiles.add(source.reference)
        }
    }
}
