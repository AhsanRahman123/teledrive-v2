package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.media.StreamProgress
import com.drdisagree.teledrive.presentation.common.Formatters

/**
 * Pure decisions behind the 2.1.3 video fixes, kept out of the
 * composable so each one is testable: how a media start is optioned,
 * what the Preparing state says, when the watchdog restarts a stuck
 * start, and which files transport next/previous walk to.
 */

/**
 * libVLC options for one media start.
 *
 * Streamed media gets a real network cache and reconnect: with the
 * defaults a slow first window starved the demuxer, which is part of
 * why small MP4s glitched and would not start until poked. Software
 * decoding is the fallback restart after green/shrunken frames —
 * never the default, because his Vega 11 hardware-decodes VP9/HEVC
 * and 4K needs it.
 */
internal fun videoStartOptions(
    mrl: String,
    softwareDecode: Boolean,
    startTimeMs: Long
): List<String> = buildList {
    if (mrl.startsWith("http://") || mrl.startsWith("https://")) {
        add(":network-caching=3000")
        add(":http-reconnect=true")
    } else {
        add(":file-caching=1000")
    }
    if (softwareDecode) add(":avcodec-hw=none")
    if (startTimeMs > 1_000L) add(":start-time=${startTimeMs / 1000.0}")
}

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
            // Honest percent (2.1.4): downloadedBytes is the prefix
            // of the current download window. After a far seek or a
            // resume that window starts deep into the file, so a
            // bare percent-of-file would lie. Name the window point
            // instead; percent only when the window starts at 0.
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

internal enum class PreparingWatchdogAction { NONE, RESTART_SOFTWARE_DECODE }

/**
 * A start that has produced no frame and is not playing after
 * [PREPARING_RESTART_AFTER_MS] is restarted once with software
 * decoding at the same position — the "won't start until poked"
 * small-MP4 verdict. One restart only: a second failure stays in
 * the named Preparing state with its reason and Cancel, and the
 * transport stays live because commands never queue behind a start.
 */
internal fun preparingWatchdogAction(
    elapsedMs: Long,
    hasFrame: Boolean,
    playing: Boolean,
    finished: Boolean,
    alreadyRestarted: Boolean
): PreparingWatchdogAction =
    if (!hasFrame && !playing && !finished && !alreadyRestarted &&
        elapsedMs >= PREPARING_RESTART_AFTER_MS
    ) {
        PreparingWatchdogAction.RESTART_SOFTWARE_DECODE
    } else {
        PreparingWatchdogAction.NONE
    }

internal const val PREPARING_RESTART_AFTER_MS: Long = 8_000L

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
