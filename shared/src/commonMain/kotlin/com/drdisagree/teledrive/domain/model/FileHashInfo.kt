package com.drdisagree.teledrive.domain.model

/**
 * What the catalogue honestly knows about a file's SHA-256 hashes
 * (spec §3.5). Three different situations exist and the Properties
 * surface keeps them distinct instead of blurring them into one line:
 *
 * - a recorded whole-file hash ([wholeFileHash]) — computed over the
 *   complete file and verified against Telegram's copy;
 * - per-part hashes only — a multipart file whose parts were each
 *   hashed ([hashedParts] of [totalParts]) but which has no recorded
 *   whole-file hash;
 * - nothing recorded at all — both are absent/zero, and the surface
 *   says so plainly rather than inventing a hash.
 */
data class FileHashInfo(
    val wholeFileHash: String?,
    val totalParts: Int,
    val hashedParts: Int
) {
    val isMultipart: Boolean get() = totalParts > 1
    val hasPerPartHashes: Boolean get() = hashedParts > 0
}

/** One slice of a folder-space breakdown (spec §3.5): a category's share. */
data class CategoryShare(
    val category: FileCategory,
    val fileCount: Int,
    val totalBytes: Long
)

/**
 * Where a folder's space goes, from catalogue metadata alone (spec
 * §3.5): totals over the folder's whole subtree, split by category.
 */
data class FolderSpaceBreakdown(
    val folderId: String,
    val fileCount: Int,
    val folderCount: Int,
    val totalBytes: Long,
    val byCategory: List<CategoryShare>
)
