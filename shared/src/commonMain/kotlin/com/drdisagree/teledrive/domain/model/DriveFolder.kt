package com.drdisagree.teledrive.domain.model

data class DriveFolder(
    val id: String,
    val parentId: String?,
    val name: String,
    val isHidden: Boolean,
    val isArchived: Boolean,
    val isFavorite: Boolean,
    val isAvailableOffline: Boolean = false,
    val trashedAt: Long?,
    val createdAt: Long,
    val modifiedAt: Long,
    val fileCount: Int = 0,
    val folderCount: Int = 0,
    /**
     * Recursive size of everything inside (restored parity, 2026-12-10).
     * [UNKNOWN_TOTAL_SIZE] until the async totals decoration lands
     * (2.1.15 folder-open fix): unknown is never shown as a false zero;
     * rows paint first and the size appears when known.
     */
    val totalSizeBytes: Long = UNKNOWN_TOTAL_SIZE
) {
    val isTrashed: Boolean get() = trashedAt != null

    companion object {
        const val UNKNOWN_TOTAL_SIZE: Long = -1L
    }
}
