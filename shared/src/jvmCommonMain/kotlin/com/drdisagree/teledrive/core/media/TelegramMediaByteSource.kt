package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One streamed Telegram file, read by range — the old (1.6.26)
 * player's mechanism, restored in 2.1.5 at Pranto's order.
 *
 * Exactly as the old app did it: resolving primes an unlimited
 * download from byte 0; a read first returns whatever is already
 * downloaded, immediately; only a read with nothing downloaded
 * waits, re-targeting the file's one download to the read position
 * (unlimited) until the prefix covers the range. Reads are
 * serialized by the caller (the stream server's read lock), so
 * this source never has competing readers to arbitrate.
 *
 * 2.1.3/2.1.4 replaced this with bounded windows, cover-gated
 * reads and generation arbitration; on his PC that froze seeks,
 * collapsed the network to ~19 KB/s and stretched Preparing to
 * ~25 s. The old mechanism played and seeked on the same file.
 */
class TelegramMediaByteSource(
    private val telegramClient: TelegramClient,
    private val remoteFileId: String,
    /**
     * When true (the media-streaming default), resolving an
     * undownloaded file primes a download from byte 0. Range-only
     * consumers (the zip archive reader) pass false: their first
     * ranged [read] reaches `awaitAvailable()`, which requests
     * exactly the window it needs, so no whole-file download from
     * offset 0 is ever started on their behalf.
     */
    private val primeFromStart: Boolean = true
) : MediaByteSource {

    @Volatile
    private var closed = false

    @Volatile
    private var fileId: Int = 0

    @Volatile
    private var totalSize: Long = -1

    private val resolveLock = Mutex()

    /** Newest main-reader epoch; older epoch reads stand down (2.1.6). */
    @Volatile
    private var latestEpoch = 0L

    override fun onReaderEpoch(epoch: Long) {
        if (epoch > latestEpoch) latestEpoch = epoch
    }

    private fun superseded(epoch: Long): Boolean =
        epoch != 0L && epoch < latestEpoch

    override suspend fun size(): Long {
        resolve()
        return totalSize
    }

    override suspend fun progress(): StreamProgress? {
        if (totalSize <= 0L) return null
        if (fileId == 0) {
            return StreamProgress(0L, totalSize, 0L, downloading = false, completed = false)
        }
        val info = runCatching { telegramClient.getFileInfo(fileId) }.getOrNull()
            ?: return StreamProgress(0L, totalSize, 0L, downloading = false, completed = false)
        return StreamProgress(
            downloadedBytes = if (info.isDownloadingCompleted) {
                info.sizeBytes
            } else {
                info.downloadedPrefixSize
            },
            totalBytes = info.sizeBytes,
            windowOffset = info.downloadOffset,
            downloading = info.isDownloadingActive,
            completed = info.isDownloadingCompleted
        )
    }

    override suspend fun read(position: Long, count: Int): ByteArray =
        read(position, count, epoch = 0L)

    override suspend fun read(
        position: Long,
        count: Int,
        epoch: Long
    ): ByteArray {
        if (closed || superseded(epoch)) return ByteArray(0)
        resolve()
        val toRead = minOf(count.toLong(), totalSize - position)
        if (toRead <= 0) return ByteArray(0)
        readDownloaded(fileId, position, toRead)?.let { return it }
        if (!awaitAvailable(position, toRead, epoch)) return ByteArray(0)
        if (closed || superseded(epoch)) return ByteArray(0)
        return telegramClient.readFilePart(fileId, position, toRead)
    }

    private suspend fun readDownloaded(
        fileId: Int,
        position: Long,
        count: Long
    ): ByteArray? = runCatching {
        telegramClient.readFilePart(fileId, position, count).takeIf { it.isNotEmpty() }
    }.getOrNull()

    private suspend fun resolve() {
        if (totalSize >= 0) return
        resolveLock.withLock {
            if (totalSize >= 0) return
            val info = telegramClient.resolveFile(remoteFileId)
            fileId = info.fileId
            totalSize = info.sizeBytes
            if (primeFromStart && !info.isDownloadingCompleted) {
                telegramClient.requestFileRange(fileId, 0, 0)
            }
        }
    }

    /**
     * Waits until [count] bytes at [readPosition] are downloaded, or
     * any bytes at all are there (a partial read unblocks the player
     * sooner than a full chunk). Returns false when this reader was
     * superseded by a newer seek or the source closed — promptly, so
     * the stream server's read lock frees for the seek that replaced
     * it instead of the two positions fighting over the one download.
     *
     * No hard timeout death (2.1.6): the old 30 s cap threw, killed
     * the HTTP connection, and left VLC on a frozen frame forever
     * (far seek, tiny MP4 stall, 93 MB recording that loaded and
     * never played). A download that stops moving is re-requested at
     * the read position; the wait ends when data lands, the reader
     * is superseded, or the viewer leaves (close).
     */
    private suspend fun awaitAvailable(
        readPosition: Long,
        count: Long,
        epoch: Long
    ): Boolean {
        var lastPrefixEnd = -1L
        var lastProgressAtMs = System.currentTimeMillis()
        var requested = false
        while (!closed && !superseded(epoch)) {
            val info = telegramClient.getFileInfo(fileId)
            if (covers(info, readPosition, count) ||
                anyAt(info, readPosition)
            ) {
                return true
            }
            val prefixEnd = info.downloadOffset + info.downloadedPrefixSize
            val now = System.currentTimeMillis()
            if (prefixEnd != lastPrefixEnd) {
                lastPrefixEnd = prefixEnd
                lastProgressAtMs = now
            }
            val outsideWindow = readPosition < info.downloadOffset ||
                readPosition > prefixEnd
            val stalled = now - lastProgressAtMs >= STALL_REREQUEST_MS
            if (!requested || outsideWindow || stalled ||
                (!info.isDownloadingActive && !info.isDownloadingCompleted)
            ) {
                // Never reopen a download after close (2.1.7: the
                // stream server now closes the source the moment its
                // viewer leaves, possibly under this wait).
                if (closed || superseded(epoch)) return false
                telegramClient.requestFileRange(fileId, readPosition, 0)
                requested = true
                lastProgressAtMs = now
                lastPrefixEnd = -1L
            }
            withTimeoutOrNull(RECHECK_INTERVAL_MS.milliseconds) {
                telegramClient.fileUpdates(fileId).first {
                    covers(it, readPosition, count) || anyAt(it, readPosition)
                }
            }
        }
        return false
    }

    private fun covers(info: TelegramFileInfo, readPosition: Long, count: Long): Boolean {
        if (info.isDownloadingCompleted) return true
        val start = info.downloadOffset
        val end = start + info.downloadedPrefixSize
        return readPosition >= start && readPosition + count <= end
    }

    /** Some bytes at [readPosition] are downloaded already. */
    private fun anyAt(info: TelegramFileInfo, readPosition: Long): Boolean {
        if (info.isDownloadingCompleted) return true
        val start = info.downloadOffset
        val end = start + info.downloadedPrefixSize
        return readPosition in start until end
    }

    override fun close() {
        closed = true
        if (fileId != 0) {
            runCatching { runBlocking { telegramClient.cancelFileDownload(fileId) } }
        }
    }

    private companion object {
        const val RECHECK_INTERVAL_MS = 250L
        const val STALL_REREQUEST_MS = 4_000L
    }
}
