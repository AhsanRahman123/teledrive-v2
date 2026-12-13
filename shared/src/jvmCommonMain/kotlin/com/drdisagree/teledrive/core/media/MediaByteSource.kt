package com.drdisagree.teledrive.core.media

/**
 * Reads block until the range is buffered; an empty array marks the end of the stream.
 *
 * A read must only ever return bytes that are truly downloaded. Returning
 * whatever a partially downloaded local file happens to hold (holes read
 * back as zeroes) feeds the decoder corrupt data — on video that is the
 * green macroblock corruption Pranto recorded on small MP4s in 2.1.2.
 * Implementations therefore gate every read on the download actually
 * covering the requested range, and treat a short read inside the file
 * as "not ready yet", never as data.
 */
interface MediaByteSource : AutoCloseable {

    suspend fun size(): Long

    suspend fun read(position: Long, count: Int): ByteArray

    /**
     * A background read (read-ahead, neighbour warming) is strictly
     * subordinate to the live reader: it must never re-target the
     * file's one Telegram download window, only use coverage the
     * foreground window already provides, and give up promptly
     * (empty) when it cannot. 2.1.3's read-ahead competed as
     * independent re-targeting readers and helped collapse the
     * stream after every seek.
     */
    suspend fun read(position: Long, count: Int, background: Boolean): ByteArray =
        read(position, count)

    /**
     * Re-requests the live download window once, without moving it:
     * the recovery step when playback is starved after the first
     * frame and the download has died under the current window.
     * Never re-targets to a new position, so it cannot fight the
     * live reader. No-op for sources with no download window.
     */
    suspend fun recoverWindow() = Unit

    /**
     * True download progress for the Preparing/buffering readout, or null
     * when the source cannot know it. [StreamProgress.downloadedBytes] is
     * the contiguous downloaded prefix from [StreamProgress.windowOffset],
     * exactly what the download reports — never an invented percent.
     */
    suspend fun progress(): StreamProgress? = null
}

/** One honest snapshot of a streamed file's download. */
data class StreamProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val windowOffset: Long,
    val downloading: Boolean,
    val completed: Boolean
) {
    /** Percent of the whole file that is downloaded, 0..100. */
    val percentOfFile: Int
        get() = if (totalBytes <= 0L) {
            0
        } else {
            ((downloadedBytes.coerceIn(0L, totalBytes) * 100L) / totalBytes).toInt()
        }
}

/**
 * The bounded download window a streamed read should ask Telegram for:
 * the read itself plus read-ahead, so playback keeps flowing without
 * pulling the whole file (a 2.2 GB movie, or a prefetched neighbour
 * nobody has opened yet) in the background. Small files are fetched
 * whole — for a 637 KB clip one window is the file, and the Preparing
 * stall he recorded on it was the wait machinery, not the size.
 *
 * Returns (offset, limit); limit 0 means "to the end of the file",
 * which is only ever returned for a file that fits in one window.
 */
internal fun streamDownloadWindow(
    position: Long,
    count: Long,
    totalSize: Long
): Pair<Long, Long> {
    val remaining = (totalSize - position).coerceAtLeast(0L)
    if (totalSize <= SMALL_STREAM_BYTES) return position to 0L
    val wanted = maxOf(count + STREAM_READ_AHEAD_BYTES, STREAM_MIN_WINDOW_BYTES)
    return position to minOf(wanted, remaining)
}

/** Files at or below this size download in one whole-file window. */
internal const val SMALL_STREAM_BYTES: Long = 32L * 1024 * 1024

/** Read-ahead past each requested read, inside the download window. */
internal const val STREAM_READ_AHEAD_BYTES: Long = 24L * 1024 * 1024

/** Smallest download window for a large file. */
internal const val STREAM_MIN_WINDOW_BYTES: Long = 16L * 1024 * 1024
