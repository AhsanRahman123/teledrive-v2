package com.drdisagree.teledrive.desktop.ui

/**
 * Honest fetching progress (2.1.9): a measured speed and ETA
 * beside the true byte counts, never invented. A rate exists
 * only after at least a second of true byte movement; ETA
 * only against a known total with bytes still to come.
 */
internal data class PreviewFetchRate(
    val bytesPerSecond: Long,
    val etaSeconds: Long?
)

internal fun previewFetchRate(
    startMs: Long,
    startBytes: Long,
    nowMs: Long,
    nowBytes: Long,
    totalBytes: Long
): PreviewFetchRate? {
    val elapsedMs = nowMs - startMs
    val moved = nowBytes - startBytes
    if (elapsedMs < 1_000L || moved <= 0L) return null
    val rate = moved * 1_000L / elapsedMs
    if (rate <= 0L) return null
    val eta = if (totalBytes > nowBytes) {
        (totalBytes - nowBytes + rate - 1L) / rate
    } else {
        null
    }
    return PreviewFetchRate(rate, eta)
}

/** Plain-words ETA: seconds under a minute, then minutes,
 * then hours+minutes. Always "about" — it is a measurement
 * of the recent past, not a promise. */
internal fun previewEtaText(etaSeconds: Long): String = when {
    etaSeconds < 60L -> "about ${etaSeconds}s left"
    etaSeconds < 3_600L -> "about ${etaSeconds / 60L}m left"
    else -> "about ${etaSeconds / 3_600L}h " +
        "${(etaSeconds % 3_600L) / 60L}m left"
}

/**
 * Neighbour prefetch caps (2.1.9): documents (PDF/HTML/text)
 * prefetch up to 64 MB at background priority — the verdict's
 * 20.8/38.6 MB PDFs sat just over the old 20 MB cap and
 * started cold on open. Images keep 20 MB. This is not the
 * ranged-PDF-open fix; it only warms the neighbour cache.
 */
internal fun neighbourPrefetchMaxBytes(isDocument: Boolean): Long =
    if (isDocument) 64L * 1024 * 1024 else 20L * 1024 * 1024
