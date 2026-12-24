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
    /** Direct child counts; [UNKNOWN_COUNT] until decoration lands (Q2:
     *  unknown shows "…", never a false 0 / "Empty"). */
    val fileCount: Int = UNKNOWN_COUNT,
    val folderCount: Int = UNKNOWN_COUNT,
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
        const val UNKNOWN_COUNT: Int = -1
    }
}
