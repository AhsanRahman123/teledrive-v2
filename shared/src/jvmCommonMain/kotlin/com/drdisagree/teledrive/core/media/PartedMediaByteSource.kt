package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.firstOrNull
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
 * corruption — windows are bounded instead of whole-part pulls, and
 * [close] cancels every download this source started, including the
 * preloaded next part (which used to keep pulling data after the
 * viewer left).
 *
 * 2.1.4: the open-part/frame state still serializes behind one
 * mutex, but a far seek can no longer queue behind a dead read.
 * Every read claims the [StreamWindowArbiter] (in whole-file
 * coordinates) before taking the mutex; a newer foreground claim
 * supersedes the reader waiting inside, which returns empty and
 * releases the mutex promptly. Background read-ahead never claims
 * or re-targets, and every wait is bounded.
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
    // Supersession (below) is what keeps this from becoming the
    // 2.1.3 trap: a dead read holding the mutex forever.
    private val readLock = Mutex()
    private val arbiter = StreamWindowArbiter()

    // Last local window requested, for in-place recovery.
    @Volatile
    private var lastRequestFileId: Int = 0
    @Volatile
    private var lastRequestOffset: Long = 0L
    @Volatile
    private var lastRequestLimit: Long = 0L

    private val totalSize: Long = parts.sumOf { it.plainSize }

    override suspend fun size(): Long = totalSize

    override suspend fun progress(): StreamProgress? {
        // Total size is known from the part list before any part
        // opens, so the Preparing readout gets true numbers from
        // the first poll instead of stage text only (2.1.3 #8).
        val active = open ?: return StreamProgress(
            downloadedBytes = 0L,
            totalBytes = totalSize,
            windowOffset = arbiter.currentWindow()?.first ?: 0L,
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
        read(position, count, background = false)

    override suspend fun read(
        position: Long,
        count: Int,
        background: Boolean
    ): ByteArray {
        if (closed || count <= 0 || position < 0L || position >= totalSize) {
            return ByteArray(0)
        }
        // Claim BEFORE the mutex: this is the seek taking ownership.
        // The reader currently inside sees itself superseded and
        // leaves, so this read never queues behind a dead one.
        val toRead = minOf(count.toLong(), totalSize - position)
        val claim = arbiter.claim(position, toRead, totalSize, background)
        // Background outside the window observes the current
        // generation: a newer foreground claim supersedes it too,
        // so it can never hold the mutex against a seek.
        val generation = claim?.generation ?: arbiter.currentGeneration()
        val waitMs = if (background) BACKGROUND_WAIT_MS else OWNER_WAIT_MS
        val result = withTimeoutOrNull(waitMs.milliseconds) {
            readLock.withLock {
                readLocked(position, count, generation, background)
            }
        }
        return result ?: ByteArray(0)
    }

    private suspend fun readLocked(
        position: Long,
        count: Int,
        generation: Long,
        background: Boolean
    ): ByteArray {
        if (closed || count <= 0) return ByteArray(0)
        if (!arbiter.isCurrent(generation)) {
            return ByteArray(0)
        }
        val part = parts.firstOrNull {
            position < it.plainOffset + it.plainSize && position >= it.plainOffset
        } ?: return ByteArray(0)
        val within = position - part.plainOffset
        val available = part.plainSize - within
        val toRead = minOf(count.toLong(), available).toInt()
        if (toRead <= 0) return ByteArray(0)

        val active = openPart(part, generation)
        if (closed || active == null) return ByteArray(0)
        if (!background) preloadNext(part, within)
        return if (encrypted) {
            readEncrypted(active, within, toRead, generation, background)
        } else {
            readCovered(
                active.fileId, active.storedSize, within, toRead.toLong(),
                generation, background
            )
        }
    }

    /**
     * Reads [count] bytes at [position] of one part file, waiting
     * until the download covers the whole range. A short read inside
     * the part means not-ready, never data. A superseded reader
     * (newer seek claimed the window) leaves promptly; only the
     * current owner may request or re-request the local window, and
     * background readers never request at all.
     */
    private suspend fun readCovered(
        fileId: Int,
        storedSize: Long,
        position: Long,
        count: Long,
        generation: Long,
        background: Boolean
    ): ByteArray {
        val deadline = System.currentTimeMillis() +
            if (background) BACKGROUND_WAIT_MS else OWNER_WAIT_MS
        var lastProgressBytes = -1L
        var lastProgressAt = System.currentTimeMillis()
        var requested = false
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
            if (!arbiter.isCurrent(generation)) {
                return ByteArray(0)
            }
            val now = System.currentTimeMillis()
            if (now >= deadline) return ByteArray(0)
            if (!background &&
                !info.isDownloadingCompleted &&
                arbiter.isCurrent(generation)
            ) {
                if (info.downloadedPrefixSize != lastProgressBytes) {
                    lastProgressBytes = info.downloadedPrefixSize
                    lastProgressAt = now
                }
                val stalled = now - lastProgressAt >= STALL_RECHECK_MS
                if (!requested || stalled || !info.isDownloadingActive) {
                    val (offset, limit) =
                        streamDownloadWindow(position, count, storedSize)
                    requestLocal(fileId, offset, limit)
                    requested = true
                    if (stalled) lastProgressAt = now
                }
            }
            withTimeoutOrNull(RECHECK_INTERVAL_MS.milliseconds) {
                telegramClient.fileUpdates(fileId)
                    .firstOrNull { covers(it, position, count) }
            }
            // If the update flow ever completes instantly, this
            // keeps the wait a wait instead of a busy spin.
            delay(25L)
        }
        return ByteArray(0)
    }

    private suspend fun readEncrypted(
        active: OpenPart,
        within: Long,
        count: Int,
        generation: Long,
        background: Boolean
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
            val sealed = readCovered(
                active.fileId, active.storedSize, start, span,
                generation, background
            )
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

    private suspend fun openPart(part: MediaPart, generation: Long): OpenPart? {
        val index = parts.indexOf(part)
        open?.takeIf { it.index == index }?.let { return it }

        val info = telegramClient.resolveFile(part.remoteFileId)
        val salt = if (encrypted) {
            val headerSize = streamCrypto.headerSize().toLong()
            val header = readCovered(
                info.fileId, info.sizeBytes, 0L, headerSize,
                generation, background = false
            )
            if (header.isEmpty()) {
                // Superseded or unavailable: empty read, not a crash
                // wedging the connection that asked.
                if (!arbiter.isCurrent(generation)) {
                    return null
                }
                throw IOException("Encrypted part header unavailable")
            }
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
                // in the background. This is the sequential next
                // part, never a competing position in this file.
                val (_, limit) = streamDownloadWindow(0L, PRELOAD_BYTES, info.sizeBytes)
                telegramClient.requestFileRange(info.fileId, 0L, limit)
            }
            preloaded = nextIndex
            preloadedFileId = info.fileId
        }
    }

    /** Re-requests the last local window once, in place. */
    override suspend fun recoverWindow() {
        if (closed || lastRequestFileId == 0) return
        val info = runCatching {
            telegramClient.getFileInfo(lastRequestFileId)
        }.getOrNull()
        if (info?.isDownloadingCompleted == true) return
        requestLocal(lastRequestFileId, lastRequestOffset, lastRequestLimit)
    }

    private suspend fun requestLocal(fileId: Int, offset: Long, limit: Long) {
        lastRequestFileId = fileId
        lastRequestOffset = offset
        lastRequestLimit = limit
        runCatching { telegramClient.requestFileRange(fileId, offset, limit) }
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
        const val STALL_RECHECK_MS = 4_000L
        const val OWNER_WAIT_MS = 30_000L
        const val BACKGROUND_WAIT_MS = 8_000L
        const val PRELOAD_MARGIN = 8L * 1024 * 1024
        const val PRELOAD_BYTES = 4L * 1024 * 1024
    }
}
