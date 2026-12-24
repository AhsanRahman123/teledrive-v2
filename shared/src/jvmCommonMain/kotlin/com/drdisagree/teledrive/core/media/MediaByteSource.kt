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
     * [read] with the reader's role (audio coordinator slice,
     * 2026-12-24): a main (playback/seek) reader claims the
     * download frontier at once, so a seek's first chunk is
     * never mistaken for a demuxer probe and restored away; a
     * bounded probe reader (cover art, EOF/ID3v1 check) hands
     * the window back to playback after serving. Sources with
     * no shared window ignore the hint. An empty result means
     * real EOF or a closed source — never "no bytes yet";
     * callers must not read it as EOF mid-file.
     */
    suspend fun read(
        position: Long,
        count: Int,
        mainReader: Boolean
    ): ByteArray = read(position, count)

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
