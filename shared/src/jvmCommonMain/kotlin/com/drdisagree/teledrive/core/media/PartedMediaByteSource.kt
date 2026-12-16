package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A seek fetches only the part holding the position, and the next
 * part starts buffering before the current one ends.
 *
 * The old (1.6.26) player's mechanism, restored in 2.1.5: opening a
 * part primes its unlimited download from byte 0, a read returns
 * whatever is already downloaded immediately, and only a read with
 * nothing downloaded waits — re-targeting that part's one download
 * to the read position, unlimited. Reads are serialized by the
 * caller (the stream server's read lock).
 */
class PartedMediaByteSource(
    private val telegramClient: TelegramClient,
    private val streamCrypto: StreamCrypto,
    private val parts: List<MediaPart>,
    private val encrypted: Boolean,
    private val contentKey: ByteArray?
) : MediaByteSource {

    @Volatile
    private var closed = false

    /** Newest main-reader epoch; older epoch reads stand down (2.1.6). */
    @Volatile
    private var latestEpoch = 0L

    override fun onReaderEpoch(epoch: Long) {
        if (epoch > latestEpoch) latestEpoch = epoch
    }

    private fun superseded(epoch: Long): Boolean =
        epoch != 0L && epoch < latestEpoch
    private var open: OpenPart? = null
    private var preloaded: Int = -1
    private var preloadedFileId: Int = 0
    private var frameIndex: Int = -1
    private var frame: ByteArray? = null

    private val totalSize: Long = parts.sumOf { it.plainSize }

    override suspend fun size(): Long = totalSize

    override suspend fun progress(): StreamProgress? {
        val active = open ?: return StreamProgress(
            downloadedBytes = 0L,
            totalBytes = totalSize,
            windowOffset = 0L,
            downloading = false,
            completed = false
        )
        val info = runCatching { telegramClient.getFileInfo(active.fileId) }
            .getOrNull() ?: return StreamProgress(
            downloadedBytes = 0L,
            totalBytes = totalSize,
            windowOffset = active.part.plainOffset,
            downloading = false,
            completed = false
        )
        return StreamProgress(
            downloadedBytes = if (info.isDownloadingCompleted) {
                totalSize
            } else {
                info.downloadedPrefixSize
            },
            totalBytes = totalSize,
            windowOffset = active.part.plainOffset + info.downloadOffset,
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
        val part = parts.firstOrNull {
            position < it.plainOffset + it.plainSize && position >= it.plainOffset
        } ?: return ByteArray(0)
        val within = position - part.plainOffset
        val available = part.plainSize - within
        val toRead = minOf(count.toLong(), available).toInt()
        if (toRead <= 0) return ByteArray(0)

        val active = openPart(part, epoch)
        if (superseded(epoch)) return ByteArray(0)
        preloadNext(part, within)
        return if (encrypted) {
            readEncrypted(active, within, toRead, epoch)
        } else {
            readPlain(active, within, toRead, epoch)
        }
    }

    private suspend fun readPlain(
        active: OpenPart,
        within: Long,
        count: Int,
        epoch: Long
    ): ByteArray {
        readDownloaded(active.fileId, within, count.toLong())?.let { return it }
        if (!awaitAvailable(active.fileId, within, count.toLong(), epoch)) {
            return ByteArray(0)
        }
        if (closed || superseded(epoch)) return ByteArray(0)
        return telegramClient.readFilePart(active.fileId, within, count.toLong())
    }

    private suspend fun readDownloaded(
        fileId: Int,
        position: Long,
        count: Long
    ): ByteArray? = runCatching {
        telegramClient.readFilePart(fileId, position, count).takeIf { it.isNotEmpty() }
    }.getOrNull()

    private suspend fun readEncrypted(
        active: OpenPart,
        within: Long,
        count: Int,
        epoch: Long
    ): ByteArray {
        val key = contentKey ?: throw IOException("Encryption key missing")
        val salt = active.salt ?: throw IOException("Encrypted part has no header")
        val wanted = streamCrypto.frameIndexOf(within)

        if (wanted != frameIndex) {
            val start = streamCrypto.frameStart(wanted)
            if (start >= active.storedSize) return ByteArray(0)
            val span = minOf(
                streamCrypto.frameStoredSize(StreamCrypto.CHUNK_SIZE).toLong(),
                active.storedSize - start
            )
            val sealed = readDownloaded(active.fileId, start, span) ?: run {
                if (!awaitAvailable(active.fileId, start, span, epoch, requireFull = true)) {
                    return ByteArray(0)
                }
                telegramClient.readFilePart(active.fileId, start, span)
            }
            frame = streamCrypto.decryptFrame(key, salt, wanted, sealed)
            frameIndex = wanted
        }

        val plain = frame ?: return ByteArray(0)
        val insideFrame = (within % StreamCrypto.CHUNK_SIZE).toInt()
        if (insideFrame >= plain.size) return ByteArray(0)
        val take = minOf(count, plain.size - insideFrame)
        return plain.copyOfRange(insideFrame, insideFrame + take)
    }

    private suspend fun openPart(part: MediaPart, epoch: Long): OpenPart {
        val index = parts.indexOf(part)
        open?.takeIf { it.index == index }?.let { return it }

        val info = telegramClient.resolveFile(part.remoteFileId)
        if (!info.isDownloadingCompleted) {
            telegramClient.requestFileRange(info.fileId, 0, 0)
        }
        val salt = if (encrypted) {
            val headerSize = streamCrypto.headerSize().toLong()
            awaitAvailable(info.fileId, 0, headerSize, epoch, requireFull = true)
            streamCrypto.saltOf(telegramClient.readFilePart(info.fileId, 0, headerSize))
        } else {
            null
        }

        open?.let { previous ->
            if (previous.fileId != preloadedFileId) {
                runCatching { telegramClient.cancelFileDownload(previous.fileId) }
            }
        }
        if (preloaded == index) {
            preloaded = -1
            preloadedFileId = 0
        }
        frameIndex = -1
        frame = null
        return OpenPart(part, index, info.fileId, info.sizeBytes, salt).also { open = it }
    }

    private suspend fun preloadNext(part: MediaPart, within: Long) {
        val nextIndex = parts.indexOf(part) + 1
        val next = parts.getOrNull(nextIndex) ?: return
        if (preloaded == nextIndex) return
        if (part.plainSize - within > PRELOAD_MARGIN) return

        runCatching {
            val info = telegramClient.resolveFile(next.remoteFileId)
            telegramClient.requestFileRange(info.fileId, 0, 0)
            preloaded = nextIndex
            preloadedFileId = info.fileId
        }
    }

    /**
     * Same contract as TelegramMediaByteSource.awaitAvailable (2.1.6):
     * wait for the range or any bytes at the position, re-request a
     * stalled download, never die on a hard timeout, and stand down
     * promptly when a newer seek supersedes this reader.
     */
    private suspend fun awaitAvailable(
        fileId: Int,
        readPosition: Long,
        count: Long,
        epoch: Long,
        requireFull: Boolean = false
    ): Boolean {
        var lastPrefixEnd = -1L
        var lastProgressAtMs = System.currentTimeMillis()
        var requested = false
        while (!closed && !superseded(epoch)) {
            val info = telegramClient.getFileInfo(fileId)
            if (covers(info, readPosition, count) ||
                (!requireFull && anyAt(info, readPosition))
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
                    covers(it, readPosition, count) ||
                        (!requireFull && anyAt(it, readPosition))
                }
            }
        }
        return false
    }

    private fun anyAt(info: TelegramFileInfo, readPosition: Long): Boolean {
        if (info.isDownloadingCompleted) return true
        val start = info.downloadOffset
        val end = start + info.downloadedPrefixSize
        return readPosition in start until end
    }

    private fun covers(info: TelegramFileInfo, readPosition: Long, count: Long): Boolean {
        if (info.isDownloadingCompleted) return true
        val start = info.downloadOffset
        val end = start + info.downloadedPrefixSize
        return readPosition >= start && readPosition + count <= end
    }

    override fun close() {
        closed = true
        val openId = open?.fileId ?: 0
        val preloadId = preloadedFileId
        open = null
        frame = null
        frameIndex = -1
        preloaded = -1
        preloadedFileId = 0
        // Every download this source started ends here — the open
        // part and the preloaded next part alike.
        for (id in listOf(openId, preloadId).filter { it != 0 }.distinct()) {
            runCatching { runBlocking { telegramClient.cancelFileDownload(id) } }
        }
    }

    private companion object {
        const val RECHECK_INTERVAL_MS = 250L
        const val STALL_REREQUEST_MS = 4_000L
        const val PRELOAD_MARGIN = 8L * 1024 * 1024
    }
}
