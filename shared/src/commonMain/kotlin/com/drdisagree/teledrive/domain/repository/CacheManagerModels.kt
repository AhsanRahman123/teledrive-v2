package com.drdisagree.teledrive.domain.repository

/** A cache inventory row. One file may own several entries (preview, stream, or temporary). */
data class CacheEntryUsage(
    val path: String,
    val fileId: String?,
    val type: String,
    val sizeBytes: Long,
    val encrypted: Boolean,
    val createdAt: Long,
    val lastAccessAt: Long,
    val name: String,
    val mimeType: String,
    val category: String,
    val folderId: String?,
    val folderPath: String
)

/** A folder row with cache usage aggregated across its complete descendant tree. */
data class CacheFolderUsage(
    val id: String,
    val name: String,
    val parentId: String?,
    val totalBytes: Long,
    val entryCount: Int,
    /** Newest cache entry in the subtree, for NEWEST/OLDEST folder sort. */
    val newestAt: Long = 0L
)

data class CacheManagerSummary(
    val totalBytes: Long = 0L,
    val entryCount: Int = 0,
    val previewBytes: Long = 0L,
    val streamBytes: Long = 0L,
    val tempBytes: Long = 0L,
    val thumbnailBytes: Long = 0L,
    val thumbnailEntries: Int = 0,
    val untrackedBytes: Long = 0L,
    /**
     * pc2116 storage parity: measured on disk, every clearable pile
     * inside the headline. [totalBytes] is the piles;
     * [clearableCacheBytes] adds other cache; [totalOnComputerBytes]
     * adds local copies and the rest of the app data folder.
     * Windows has no per-app StorageStatsManager equivalent, so
     * there is no platform cross-check number — the page says so.
     */
    val otherCacheBytes: Long = 0L,
    val localCopiesBytes: Long = 0L,
    val totalOnComputerBytes: Long = 0L,
    val downloadedAllocatedBytes: Long = 0L,
    val downloadedLogicalBytes: Long = 0L,
    val measuredAt: Long = 0L,
    val partial: Boolean = false,
    val unfinishedTransfers: Int = 0,
    val strandedLocalCopyBytes: Long = 0L,
    val strandedLocalCopyCount: Int = 0
) {
    val clearableCacheBytes: Long get() = totalBytes + otherCacheBytes
}

data class CacheRemovalResult(
    val removedEntries: Int = 0,
    val removedBytes: Long = 0L,
    /** Plain reason when nothing was cleared (e.g. transfers running). */
    val skippedReason: String? = null,
    /** Plain note naming any measured remainder that survived. */
    val note: String? = null
)
