package com.drdisagree.teledrive.data.repository

import java.io.File

/**
 * pc2116 storage accounting rules (diagnosis 2026-12-24), pure so the
 * fixture checks can plant every pile and prove the class closed:
 * one reconciling headline, measured = clearable scope, bounded
 * piles, Windows has no per-app platform accounting to cross-check
 * against, so that absence is named on the page instead.
 */

/** pc2116 byte caps for previously uncapped piles. */
const val LOCAL_ARCHIVE_THUMB_CAP_BYTES: Long = 64L * 1024 * 1024
const val EDITED_PREVIEW_CAP_BYTES: Long = 64L * 1024 * 1024
const val OTHER_CACHE_CAP_BYTES: Long = 32L * 1024 * 1024
const val RECENT_USE_PROTECT_MS: Long = 3600_000L

/** A cache-root file older than this is nobody's live working file. */
const val CACHE_ROOT_TEMP_AGE_MS: Long = 3600_000L

/** Local copies older than this with no live transfer are listed. */
const val STRANDED_LOCAL_COPY_AGE_MS: Long = 7L * 24 * 3600 * 1000

/** Temp prefixes writers drop loose in the cache root (full-size). */
val CACHE_ROOT_TEMP_PREFIXES: List<String> =
    listOf("zip-entry-", "local-entry-", "td-duplicate-")

/**
 * pc2116 measured = clearable for loose cache-root files: known temp
 * prefixes clear at any age when no transfer could own them; any
 * root file older than 1 h clears regardless of name; while
 * transfers are live only aged files clear (a fresh temp may be a
 * live job's working file). The OTHER_CACHE row measures exactly
 * this scope plus the other-cache subdirs and external cache.
 */
fun isClearableCacheRootTemp(
    file: File,
    nowMs: Long,
    transfersActive: Boolean
): Boolean {
    if (!file.isFile) return false
    val aged = file.lastModified() < nowMs - CACHE_ROOT_TEMP_AGE_MS
    if (aged) return true
    if (transfersActive) return false
    return CACHE_ROOT_TEMP_PREFIXES.any { file.name.startsWith(it) }
}

/**
 * pc2116 startup sweep: local-entry- and td-duplicate- orphans are
 * swept age-gated (a duplicate/archive job may resume after process
 * death; an hour-old temp is nobody's). zip-entry- keeps its
 * existing immediate sweep — no preview is open at app start.
 */
fun isStartupSweepTemp(file: File, nowMs: Long): Boolean {
    if (!file.isFile) return false
    if (file.name.startsWith("zip-entry-")) return true
    val known = file.name.startsWith("local-entry-") ||
        file.name.startsWith("td-duplicate-")
    return known && file.lastModified() < nowMs - CACHE_ROOT_TEMP_AGE_MS
}

/** One local upload copy considered by the stranded-copy sweep. */
data class LocalCopyCandidate(
    val path: String,
    val bytes: Long,
    val lastModified: Long,
    /** Upload confirmed in the index (BACKED_UP with remote ids). */
    val confirmedUpload: Boolean,
    /** A live/unfinished transfer still owns this copy. */
    val liveTransfer: Boolean
)

/**
 * pc2116: copies whose upload is confirmed, or older than 7 days
 * with no live transfer, are LISTED for clear on Free up space.
 * Listing is all this does — user originals are never silent-
 * deleted, and the Copies section consent flow stays the delete
 * route with its full gate set.
 */
fun planStrandedLocalCopies(
    candidates: List<LocalCopyCandidate>,
    nowMs: Long
): List<LocalCopyCandidate> = candidates.filter { candidate ->
    !candidate.liveTransfer &&
        (candidate.confirmedUpload ||
            candidate.lastModified < nowMs - STRANDED_LOCAL_COPY_AGE_MS)
}

/**
 * pc2116 ruler honesty at the TDLib boundary: the OptimizeStorage
 * bound is computed in TDLib's own accounting (GetStorageStatistics
 * size, logical) when available — allocated excess handed to a
 * logical ruler misses sparse partials. Allocated bound is the
 * fallback; callers log both.
 */
fun telegramBoundBytes(
    tdlibStatsBytes: Long?,
    allocatedBytes: Long,
    excessBytes: Long
): Long {
    // Bug hunt vc263: a zero/tiny stats reading must never become a
    // bound of 0 (= clear every downloaded copy). Trust stats only
    // when it is in the same world as the measured allocated size.
    val ruler = tdlibStatsBytes?.takeIf {
        it > 0L && it >= allocatedBytes / 2
    } ?: allocatedBytes
    if (ruler <= 0L) return allocatedBytes.coerceAtLeast(0L)
    return (ruler - excessBytes.coerceIn(0L, ruler)).coerceAtLeast(0L)
}
