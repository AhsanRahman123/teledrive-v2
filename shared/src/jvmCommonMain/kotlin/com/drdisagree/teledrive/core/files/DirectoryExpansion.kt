package com.drdisagree.teledrive.core.files

import java.io.File

/**
 * Paths stay relative to the directory's parent, so the picked folder is the
 * first segment; null when unreadable. vc254: every directory (the root and
 * empty nested folders included) yields a folderOnly source so the drive
 * mirrors the structure exactly; zero-byte files yield emptyFile sources so
 * they are skipped with a truthful count. Iterative walk with a visited set:
 * deep trees and symlink cycles cannot blow the stack or loop forever.
 */
fun expandDirectory(reference: String): List<ImportSource>? {
    val root = runCatching { File(reference) }.getOrNull() ?: return null
    if (!root.isDirectory) return null
    val base = root.parentFile ?: return null
    if (!root.canRead()) return null
    val sources = mutableListOf<ImportSource>()
    val visited = HashSet<String>()
    val stack = ArrayDeque<File>()
    stack.addLast(root)
    while (stack.isNotEmpty()) {
        val dir = stack.removeLast()
        val canonical = runCatching { dir.canonicalPath }.getOrNull() ?: dir.absolutePath
        if (!visited.add(canonical.lowercase())) continue
        val relative = dir.relativeToOrNull(base)?.invariantSeparatorsPath.orEmpty()
        sources += ImportSource(
            reference = dir.absolutePath,
            relativeFolder = relative,
            folderOnly = true,
            rootReference = reference
        )
        val children = runCatching { dir.listFiles() }.getOrNull().orEmpty()
            .sortedBy { it.name.lowercase() }
        for (child in children.asReversed()) {
            if (child.isDirectory) stack.addLast(child)
        }
        for (child in children) {
            if (child.isFile) {
                sources += ImportSource(
                    reference = child.absolutePath,
                    relativeFolder = relative,
                    emptyFile = child.length() == 0L,
                    rootReference = reference
                )
            }
        }
    }
    return sources
}
