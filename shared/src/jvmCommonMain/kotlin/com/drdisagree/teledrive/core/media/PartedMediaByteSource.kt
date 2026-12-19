package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import com.drdisagree.teledrive.core.telegram.TelegramException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A seek fetches only the part holding the position, and the next
 * part starts buffering before the current one ends.
 *
 * The old (1.6.26) player's mechanism, faithfully restored
 * 2026-12-19 (slice 1): opening a part primes its unlimited
 * download from byte 0, and a read returns exactly the requested
 * bytes once the whole range is downloaded — ReadFilePart is
 * all-or-nothing, so returning on partial coverage (2.1.6) threw
 * inside the HTTP body and killed playback before it started.
 * Reads are serialized by the caller (the stream server's lock).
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

    override suspend fun read(position: Long, count: Int): ByteArray {
        if (closed) return ByteArray(0)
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
            readPlain(active, within, toRead)
        }
    }

    private suspend fun readPlain(
        active: OpenPart,
        within: Long,
        count: Int
    ): ByteArray {
        var attempt = 0
        while (true) {
            attempt++
            val part = runCatching {
                telegramClient.readFilePart(active.fileId, within, count.toLong())
            }.getOrNull()
            if (part != null && part.size == count) return part
            if (closed) return ByteArray(0)
            if (attempt >= MAX_READ_ATTEMPTS) {
                throw TelegramException(
                    INCOMPLETE_READ_CODE,
                    "Telegram returned incomplete data at offset $within " +
                        "($count bytes requested)"
                )
            }
            if (!awaitAvailable(
                    active.fileId, within, count.toLong(),
                    forceRequest = attempt > 1
                )
            ) {
                return ByteArray(0)
            }
        }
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
        count: Int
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
            val sealed = readDownloaded(active.fileId, start, span)
                ?.takeIf { it.size.toLong() == span }
                ?: run {
                    if (!awaitAvailable(active.fileId, start, span)) {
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

    private suspend fun openPart(part: MediaPart): OpenPart {
        val index = parts.indexOf(part)
        open?.takeIf { it.index == index }?.let { return it }

        val info = telegramClient.resolveFile(part.remoteFileId)
        if (!info.isDownloadingCompleted) {
            telegramClient.requestFileRange(info.fileId, 0, 0)
        }
        val salt = if (encrypted) {
            val headerSize = streamCrypto.headerSize().toLong()
            if (awaitAvailable(info.fileId, 0, headerSize)) {
                streamCrypto.saltOf(
                    telegramClient.readFilePart(info.fileId, 0, headerSize)
                )
            } else {
                null
            }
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
     * Same contract as TelegramMediaByteSource.awaitAvailable:
     * wait for FULL coverage (ReadFilePart is all-or-nothing),
     * re-request only when the current window cannot reach the
     * range, bounded at 30 s with a typed failure. False only
     * when the source closed.
     */
    private suspend fun awaitAvailable(
        fileId: Int,
        readPosition: Long,
        count: Long,
        forceRequest: Boolean = false
    ): Boolean {
        var forced = forceRequest
        val covered = withTimeoutOrNull(BUFFER_TIMEOUT_MS.milliseconds) {
            while (true) {
                if (closed) return@withTimeoutOrNull false
                val info = telegramClient.getFileInfo(fileId)
                if (covers(info, readPosition, count)) {
                    return@withTimeoutOrNull true
                }
                // A seek far beyond the downloaded prefix must
                // re-target the one download to the seek position
                // (switching/seek minor fix); a sequential read
                // just past the prefix waits for the window that
                // is already growing toward it — re-targeting
                // there resets the prefix and churns (2.1.6).
                val prefixEnd = info.downloadOffset + info.downloadedPrefixSize
                val windowCannotReach =
                    !info.isDownloadingActive && !info.isDownloadingCompleted ||
                        readPosition < info.downloadOffset ||
                        readPosition > prefixEnd + count
                if (forced || windowCannotReach) {
                    if (closed) return@withTimeoutOrNull false
                    telegramClient.requestFileRange(fileId, readPosition, 0)
                    forced = false
                }
                try {
                    withTimeoutOrNull(RECHECK_INTERVAL_MS.milliseconds) {
                        telegramClient.fileUpdates(fileId).first {
                            covers(it, readPosition, count)
                        }
                    }
                } catch (ignored: NoSuchElementException) {
                    delay(RECHECK_INTERVAL_MS.milliseconds)
                }
            }
            @Suppress("UNREACHABLE_CODE")
            false
        }
        if (covered == null) {
            throw TelegramException(
                BUFFER_TIMEOUT_CODE,
                "Telegram did not deliver the requested data in time " +
                    "(offset $readPosition)"
            )
        }
        return covered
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
        const val BUFFER_TIMEOUT_MS = 30_000L
        const val RECHECK_INTERVAL_MS = 500L
        const val MAX_READ_ATTEMPTS = 3
        const val BUFFER_TIMEOUT_CODE = 408
        const val INCOMPLETE_READ_CODE = 400
        const val PRELOAD_MARGIN = 8L * 1024 * 1024
    }
}
