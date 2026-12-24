package com.drdisagree.teledrive.domain.repository

data class CacheStats(
    val thumbnailBytes: Long,
    val previewBytes: Long,
    val streamBytes: Long,
    val tempBytes: Long,
    val tdlibBytes: Long,
    /** pc2116 storage: false until first measured snapshot lands. */
    val measured: Boolean = false,
    val measuredAt: Long = 0L,
    /** Part of a measured root was unreadable; figures are a floor. */
    val partial: Boolean = false,
    /** Clearable cache outside the piles (other-cache subdirs + root temps). */
    val otherCacheBytes: Long = 0L,
    /** Piles + other cache + local copies + app data on this computer. */
    val totalOnComputerBytes: Long = 0L
) {
    val totalBytes: Long
        get() = thumbnailBytes + previewBytes + streamBytes + tempBytes + tdlibBytes

    /** Everything clearable as cache: piles + other cache. */
    val clearableCacheBytes: Long
        get() = totalBytes + otherCacheBytes
}
