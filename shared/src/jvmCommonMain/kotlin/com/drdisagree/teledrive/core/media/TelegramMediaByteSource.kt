package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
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

    override suspend fun read(position: Long, count: Int): ByteArray {
        if (closed) return ByteArray(0)
        resolve()
        val toRead = minOf(count.toLong(), totalSize - position)
        if (toRead <= 0) return ByteArray(0)
        readDownloaded(fileId, position, toRead)?.let { return it }
        awaitAvailable(position, toRead)
        if (closed) return ByteArray(0)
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

    private suspend fun awaitAvailable(readPosition: Long, count: Long) {
        val info = telegramClient.getFileInfo(fileId)
        if (covers(info, readPosition, count)) return

        val downloading = info.isDownloadingCompleted || info.isDownloadingActive
        if (!downloading ||
            readPosition < info.downloadOffset ||
            readPosition > info.downloadOffset + info.downloadedPrefixSize
        ) {
            telegramClient.requestFileRange(fileId, readPosition, 0)
        }
        withTimeout(BUFFER_TIMEOUT_MS.milliseconds) {
            while (!covers(telegramClient.getFileInfo(fileId), readPosition, count)) {
                withTimeoutOrNull(RECHECK_INTERVAL_MS.milliseconds) {
                    telegramClient.fileUpdates(fileId).first { covers(it, readPosition, count) }
                }
            }
        }
    }

    private fun covers(info: TelegramFileInfo, readPosition: Long, count: Long): Boolean {
        if (info.isDownloadingCompleted) return true
        val start = info.downloadOffset
        val end = start + info.downloadedPrefixSize
        return readPosition >= start && readPosition + count <= end
    }

    override fun close() {
        closed = true
        if (fileId != 0) {
            runCatching { runBlocking { telegramClient.cancelFileDownload(fileId) } }
        }
    }

    private companion object {
        const val BUFFER_TIMEOUT_MS = 30_000L
        const val RECHECK_INTERVAL_MS = 500L
    }
}
