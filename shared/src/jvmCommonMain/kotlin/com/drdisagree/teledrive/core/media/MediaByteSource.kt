package com.drdisagree.teledrive.core.media

/**
 * Reads block until the range is buffered; an empty array marks the
 * end of the stream. This is the old (1.6.26) player's contract,
 * restored in 2.1.5: one reader at a time (the stream server
 * serializes), no background reads, no window arbitration.
 */
interface MediaByteSource : AutoCloseable {

    suspend fun size(): Long

    suspend fun read(position: Long, count: Int): ByteArray

    /**
     * Read as the main reader of [epoch] (2.1.6). A seek opens a new
     * main reader while the old connection is still streaming its old
     * position; both then fight over the file's ONE Telegram download,
     * re-targeting it back and forth so neither position ever buffers
     * — Pranto's far-seek freeze (data flowing, picture frozen ~38 s,
     * seek-back never recovering). The newest epoch wins: once
     * [onReaderEpoch] announces a newer epoch, reads carrying an older
     * one return empty promptly instead of waiting or re-targeting.
     * Epoch 0 is a probe (demuxer header/tail): never superseded and
     * never superseding.
     */
    suspend fun read(position: Long, count: Int, epoch: Long): ByteArray =
        read(position, count)

    /** Announces the newest main-reader [epoch]; older reads stand down. */
    fun onReaderEpoch(epoch: Long) {}

    /**
     * True download progress for the Preparing/buffering readout, or
     * null when the source cannot know it. [StreamProgress.downloadedBytes]
     * is the contiguous downloaded prefix from
     * [StreamProgress.windowOffset], exactly what the download
     * reports — never an invented percent.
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
