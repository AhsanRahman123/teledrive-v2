package com.drdisagree.teledrive.core.media

import android.media.MediaDataSource
import java.io.IOException
import kotlinx.coroutines.runBlocking

class ByteSourceMediaDataSource(
    private val source: MediaByteSource,
    /** Audio only: empty mid-file throws; video/thumbnail
     *  keeps pre-slice -1 (locked path). */
    private val isAudio: Boolean = false
) : MediaDataSource() {

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (size <= 0) return 0
        val bytes = runBlocking { source.read(position, size) }
        if (bytes.isEmpty()) {
            // -1 is EOF: only at/past the real end. Empty
            // mid-file is a closed source, not end of file.
            if (!isAudio || position >= getSize()) return -1
            throw IOException("Stream closed at $position")
        }
        val count = minOf(bytes.size, size)
        bytes.copyInto(buffer, offset, 0, count)
        return count
    }

    override fun getSize(): Long = runBlocking { source.size() }

    override fun close() = Unit
}
