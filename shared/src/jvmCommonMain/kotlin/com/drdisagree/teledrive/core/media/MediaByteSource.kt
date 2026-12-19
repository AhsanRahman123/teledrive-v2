package com.drdisagree.teledrive.core.media

/**
 * Reads block until the WHOLE range is buffered and return exactly
 * the requested bytes (clamped at EOF), or throw; an empty array
 * marks the end of the stream or a closed source. This is the old
 * (1.6.26) player's contract: ReadFilePart is all-or-nothing, so a
 * read that returns on partial coverage throws inside the HTTP
 * body. One reader at a time (the stream server serializes), no
 * background reads, no window arbitration, no reader epochs.
 */
interface MediaByteSource : AutoCloseable {

    suspend fun size(): Long

    suspend fun read(position: Long, count: Int): ByteArray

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
