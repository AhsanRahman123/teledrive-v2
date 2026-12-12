package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A seek fetches only the part holding the position, and the next part
 * starts buffering before the current one ends.
 *
 * Same stream rules as [TelegramMediaByteSource] (2.1.2 video field
 * test): a read only returns bytes the download provably covers —
 * never holes from a partial download, which decode as green
 * corruption — windows are bounded instead of whole-part pulls, the
 * wait for bytes re-requests a stalled download instead of timing
 * out and truncating the HTTP response, and [close] cancels every
 * download this source started, including the preloaded next part
 * (which used to keep pulling data after the viewer left).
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
    private var open: OpenPart? = null
    private var preloaded: Int = -1
    private var preloadedFileId: Int = 0
    private var frameIndex: Int = -1
    private var frame: ByteArray? = null

    // The open-part/frame state is single-reader state; parallel
    // player connections serialize here rather than in the stream
    // server, so other files' streams are never blocked by this one.
    private val readLock = Mutex()

    private val totalSize: Long = parts.sumOf { it.plainSize }

    override suspend fun size(): Long = totalSize

    override suspend fun progress(): StreamProgress? {
        val active = open ?: return null
        val info = runCatching { telegramClient.getFileInfo(active.fileId) }
            .getOrNull() ?: return null
        return StreamProgress(
            downloadedBytes = if (info.isDownloadingCompleted) {
                totalSize
            } else {
                active.part.plainOffset + info.downloadedPrefixSize
            },
            totalBytes = totalSize,
            windowOffset = active.part.plainOffset + info.downloadOffset,
            downloading = info.isDownloadingActive,
            completed = info.isDownloadingCompleted
        )
    }

    override suspend fun read(position: Long, count: Int): ByteArray =
        readLock.withLock { readLocked(position, count) }

    private suspend fun readLocked(position: Long, count: Int): ByteArray {
        if (closed || count <= 0) return ByteArray(0)
        val part = parts.firstOrNull {
            position < it.plainOffset + it.plainSize && position >= it.plainOffset
        } ?: return ByteArray(0)
        val within = position - part.plainOffset
        val available = part.plainSize - within
        val toRead = minOf(count.toLong(), available).toInt()
        if (toRead <= 0) return ByteArray(0)

        val active = openPart(part)
        if (closed) return ByteArray(0)
        preloadNext(part, within)
        return if (encrypted) {
            readEncrypted(active, within, toRead)
        } else {
            readCovered(active.fileId, active.storedSize, within, toRead.toLong())
        }
    }

    /**
     * Reads [count] bytes at [position] of one part file, waiting
     * until the download covers the whole range. A short read inside
     * the part means not-ready, never data.
     */
    private suspend fun readCovered(
        fileId: Int,
        storedSize: Long,
        position: Long,
        count: Long
    ): ByteArray {
        var lastProgressBytes = -1L
        var lastProgressAt = System.currentTimeMillis()
        while (!closed) {
            currentCoroutineContext().ensureActive()
            val info = telegramClient.getFileInfo(fileId)
            if (covers(info, position, count)) {
                val data = runCatching {
                    telegramClient.readFilePart(fileId, position, count)
                }.getOrNull()
                if (data != null && data.size.toLong() == count) return data
                if (data != null && data.isNotEmpty() &&
                    position + data.size >= storedSize
                ) {
                    return data
                }
            }
            val now = System.currentTimeMillis()
            if (info.downloadedPrefixSize != lastProgressBytes) {
                lastProgressBytes = info.downloadedPrefixSize
                lastProgressAt = now
            }
            val stalled = now - lastProgressAt >= STALL_RECHECK_MS
            if (!info.isDownloadingCompleted &&
                (stalled || !info.isDownloadingActive ||
                    position < info.downloadOffset ||
                    position + count > info.downloadOffset + info.downloadedPrefixSize &&
                    position >= info.downloadOffset + info.downloadedPrefixSize)
            ) {
                val (offset, limit) = streamDownloadWindow(position, count, storedSize)
                runCatching { telegramClient.requestFileRange(fileId, offset, limit) }
                if (stalled) lastProgressAt = now
            }
            withTimeoutOrNull(RECHECK_INTERVAL_MS.milliseconds) {
                telegramClient.fileUpdates(fileId)
                    .first { covers(it, position, count) }
            }
        }
        return ByteArray(0)
    }

    private suspend fun readEncrypted(active: OpenPart, within: Long, count: Int): ByteArray {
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
            val sealed = readCovered(active.fileId, active.storedSize, start, span)
            if (sealed.isEmpty()) return ByteArray(0)
            frame = streamCrypto.decryptFrame(key, salt, wanted, sealed)
            frameIndex = wanted
        }

        val plain = frame ?: return ByteArray(0)
        val insideFrame = (within % StreamCrypto.CHUNK_SIZE).toInt()
        if (insideFrame >= plain.size) return ByteArray(0)
        val take = minOf(count, plain.size - insideFrame)
        return plain.copyOfRange(insideFrame, insideFrame + take)
    }

    private suspend fun openPart(part: MediaPart): OpenPart {
        val index = parts.indexOf(part)
        open?.takeIf { it.index == index }?.let { return it }

        val info = telegramClient.resolveFile(part.remoteFileId)
        val salt = if (encrypted) {
            val headerSize = streamCrypto.headerSize().toLong()
            val header = readCovered(info.fileId, info.sizeBytes, 0L, headerSize)
            if (header.isEmpty()) throw IOException("Encrypted part header unavailable")
            streamCrypto.saltOf(header)
        } else {
            null
        }

        open?.let { previous ->
            if (previous.fileId != preloadedFileId) {
                runCatching { telegramClient.cancelFileDownload(previous.fileId) }
            }
        }
        if (preloaded == index) {
            // The preloaded part is now the open part; its download
            // is owned by [open] from here, not by the preload slot.
            preloaded = -1
            preloadedFileId = 0
        }
        frameIndex = -1
        frame = null
        return OpenPart(part, index, info.fileId, info.sizeBytes, salt).also { open = it }
    }

    private suspend fun preloadNext(part: MediaPart, within: Long) {
        if (closed) return
        val nextIndex = parts.indexOf(part) + 1
        val next = parts.getOrNull(nextIndex) ?: return
        if (preloaded == nextIndex) return
        if (part.plainSize - within > PRELOAD_MARGIN) return

        runCatching {
            val info = telegramClient.resolveFile(next.remoteFileId)
            if (!info.isDownloadingCompleted) {
                // Bounded head of the next part only — enough for the
                // switch to start at once, not the whole part pulled
                // in the background.
                val (_, limit) = streamDownloadWindow(0L, PRELOAD_BYTES, info.sizeBytes)
                telegramClient.requestFileRange(info.fileId, 0L, limit)
            }
            preloaded = nextIndex
            preloadedFileId = info.fileId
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
        const val RECHECK_INTERVAL_MS = 500L
        const val STALL_RECHECK_MS = 4_000L
        const val PRELOAD_MARGIN = 8L * 1024 * 1024
        const val PRELOAD_BYTES = 4L * 1024 * 1024
    }
}
