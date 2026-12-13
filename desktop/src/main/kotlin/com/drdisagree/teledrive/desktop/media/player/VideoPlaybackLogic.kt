package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.media.StreamProgress
import com.drdisagree.teledrive.presentation.common.Formatters

/**
 * Pure decisions kept beside the restored old player: what the
 * Preparing state says, how download speed is derived honestly,
 * and which files transport next/previous walk to. The media start
 * itself takes no options — `media().start(mrl)`, as the old app
 * did (2.1.5 restore).
 */

/** What the Preparing/buffering state tells him — never spinner-only. */
internal fun preparingStatusText(
    progress: StreamProgress?,
    bufferCachePercent: Float?,
    speedBytesPerSecond: Long,
    elapsedMs: Long
): String {
    val parts = mutableListOf<String>()
    when {
        progress != null && progress.completed ->
            parts += "Downloaded — starting playback"
        progress != null && progress.totalBytes > 0L -> {
            // Honest percent: downloadedBytes is the prefix of the
            // current download. After a far seek that download
            // starts deep into the file, so a bare percent-of-file
            // would lie. Name the point instead; percent only when
            // the download starts at 0.
            parts += if (progress.windowOffset > 0L) {
                "Buffering — fetched " +
                    "${Formatters.bytes(progress.downloadedBytes)} " +
                    "at the ${Formatters.bytes(progress.windowOffset)} " +
                    "point of ${Formatters.bytes(progress.totalBytes)}"
            } else {
                "Buffering — fetched " +
                    "${Formatters.bytes(progress.downloadedBytes)} of " +
                    "${Formatters.bytes(progress.totalBytes)} " +
                    "(${progress.percentOfFile}%)"
            }
            if (speedBytesPerSecond > 0L) {
                parts += "${Formatters.bytes(speedBytesPerSecond)}/s"
            } else if (!progress.downloading && elapsedMs > 4_000L) {
                parts += "waiting for data — retrying"
            }
        }
        bufferCachePercent != null ->
            parts += "Buffering — cache ${bufferCachePercent.toInt()}% full"
        elapsedMs > 4_000L ->
            parts += "Still preparing — waiting for the stream"
        // Numbers not knowable yet (source unresolved): say so
        // plainly instead of silently omitting them.
        else -> parts += "Buffering — checking the stream…"
    }
    if (elapsedMs >= 10_000L) {
        parts += "${elapsedMs / 1_000L}s so far"
    }
    return parts.joinToString(" · ")
}

/**
 * Download speed from two progress samples; 0 when it cannot be
 * known honestly (no samples, clock went backwards, counter reset
 * by a window re-target).
 */
internal fun streamSpeedBytesPerSecond(
    previousBytes: Long,
    previousAtMs: Long,
    currentBytes: Long,
    currentAtMs: Long
): Long {
    val elapsed = currentAtMs - previousAtMs
    val moved = currentBytes - previousBytes
    if (elapsed <= 0L || moved <= 0L) return 0L
    return moved * 1_000L / elapsed
}

/**
 * Transport next/previous walk the folder's videos in order —
 * streamed and local alike. In 2.1.2 the transport only knew the
 * local-file playlist, so for every streamed video (his whole
 * Videos category) the buttons were blank and inactive while the
 * side arrows worked. [files] is (fileId, isVideo) in folder order.
 */
internal fun neighbourVideoIds(
    files: List<Pair<String, Boolean>>,
    currentId: String
): Pair<String?, String?> {
    val videos = files.filter { it.second }.map { it.first }
    val at = videos.indexOf(currentId)
    if (at < 0) return null to null
    return videos.getOrNull(at - 1) to videos.getOrNull(at + 1)
}
