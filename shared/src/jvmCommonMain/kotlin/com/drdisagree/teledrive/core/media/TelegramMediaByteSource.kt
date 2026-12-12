package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One streamed Telegram file, read by range.
 *
 * 2.1.2 field test root causes fixed here:
 *
 * - Resolving used to start a whole-file download from byte 0, even
 *   when playback resumed 44 minutes in; the first real read then
 *   re-targeted the download to the resume point, and every probe
 *   outside the downloaded prefix (head, tail/moov, seek) re-targeted
 *   it again. TDLib runs one download per file, so each re-target
 *   restarted the prefix — the network collapsing to ~20 KB/s while
 *   "Preparing" spun for ~28 s. Now resolving downloads nothing, and
 *   each read asks for one bounded window (read + read-ahead) at its
 *   own position; a read already inside the live window never
 *   re-targets it.
 * - A read used to trust any non-empty answer from the local file,
 *   even for ranges not yet downloaded. Holes in a partial download
 *   read back as zeroes, and zeroed video data decodes as the green
 *   macroblock corruption he recorded. Now a read only returns when
 *   the download provably covers the whole range, and a short read
 *   inside the file is treated as not-ready, never as data.
 * - Waiting used to time out after 30 s, which killed the HTTP
 *   response mid-stream (a truncated body under a promised
 *   Content-Length) and wedged the player. Now the wait has no hard
 *   deadline: it re-checks, and if the download stalls or dies it
 *   re-requests the window (keep-alive) until the bytes land, the
 *   viewer leaves ([close]), or the read is cancelled.
 *
 * Reads are concurrent-safe: players probe with parallel connections,
 * and serializing every connection behind one waiting read starved
 * the others. Only resolving and window bookkeeping take a lock, and
 * never while waiting for bytes.
 */
class TelegramMediaByteSource(
    private val telegramClient: TelegramClient,
    private val remoteFileId: String
) : MediaByteSource {

    @Volatile
    private var closed = false

    @Volatile
    private var fileId: Int = 0

    @Volatile
    private var totalSize: Long = -1

    private val resolveLock = Mutex()
    private val windowLock = Any()

    /** The window last requested from Telegram: [windowOffset, windowEnd). */
    private var windowOffset: Long = -1L
    private var windowEnd: Long = -1L

    override suspend fun size(): Long {
        resolve()
        return totalSize
    }

    override suspend fun progress(): StreamProgress? {
        if (fileId == 0) return null
        val info = runCatching { telegramClient.getFileInfo(fileId) }.getOrNull()
            ?: return null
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
        if (closed || count <= 0) return ByteArray(0)
        resolve()
        if (closed || position < 0L || position >= totalSize) return ByteArray(0)
        val toRead = minOf(count.toLong(), totalSize - position)

        var lastProgressBytes = -1L
        var lastProgressAt = System.currentTimeMillis()
        while (!closed) {
            currentCoroutineContext().ensureActive()
            val info = telegramClient.getFileInfo(fileId)
            if (covers(info, position, toRead)) {
                val data = runCatching {
                    telegramClient.readFilePart(fileId, position, toRead)
                }.getOrNull()
                if (data != null && data.size.toLong() == toRead) return data
                if (data != null && data.isNotEmpty() &&
                    position + data.size >= totalSize
                ) {
                    return data
                }
                // Short/failed read inside the file: the range is not
                // truly on disk yet. Wait for more instead of handing
                // the decoder a truncated or zero-filled chunk.
            }

            val now = System.currentTimeMillis()
            val progressBytes = info.downloadedPrefixSize
            if (progressBytes != lastProgressBytes) {
                lastProgressBytes = progressBytes
                lastProgressAt = now
            }
            val stalled = now - lastProgressAt >= STALL_RECHECK_MS
            ensureDownload(info, position, toRead, force = stalled)
            if (stalled) lastProgressAt = now

            // Wake on the next file update that covers the read, or
            // after a short interval to re-check stall/closed state.
            withTimeoutOrNull(RECHECK_INTERVAL_MS.milliseconds) {
                telegramClient.fileUpdates(fileId)
                    .firstOrNull { covers(it, position, toRead) }
            }
        }
        return ByteArray(0)
    }

    /**
     * Asks Telegram for the window this read needs, unless the live
     * download already covers it. A read inside the requested window
     * while the download is active never re-targets it — that
     * re-targeting was the Preparing/network-collapse loop. [force]
     * re-requests the same window when progress has stalled, which is
     * the keep-alive that revives a dead download instead of waiting
     * on it forever.
     */
    private suspend fun ensureDownload(
        info: TelegramFileInfo,
        position: Long,
        count: Long,
        force: Boolean
    ) {
        if (closed || info.isDownloadingCompleted) return
        val (offset, limit) = streamDownloadWindow(position, count, totalSize)
        val wantedEnd = if (limit == 0L) totalSize else offset + limit
        val alreadyRequested = synchronized(windowLock) {
            windowOffset >= 0L && position >= windowOffset &&
                position + count <= windowEnd
        }
        if (!force && alreadyRequested && info.isDownloadingActive) return
        if (!force && alreadyRequested && covers(info, position, count)) return
        synchronized(windowLock) {
            windowOffset = offset
            windowEnd = wantedEnd
        }
        runCatching { telegramClient.requestFileRange(fileId, offset, limit) }
    }

    private suspend fun resolve() {
        if (totalSize >= 0L) return
        resolveLock.withLock {
            if (totalSize >= 0L) return
            val info = telegramClient.resolveFile(remoteFileId)
            fileId = info.fileId
            totalSize = info.sizeBytes
            // Deliberately no download here: a HEAD/size probe must
            // not pull a whole movie, and the first read knows the
            // position playback actually starts at (resume point
            // included) — that read opens the window there.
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
        val id = fileId
        if (id != 0) {
            // Leaving the video is the end of its data: cancel the
            // download itself, not just our reading of it.
            runCatching { runBlocking { telegramClient.cancelFileDownload(id) } }
        }
    }

    private companion object {
        const val RECHECK_INTERVAL_MS = 500L

        /** No prefix growth for this long = stalled; re-request. */
        const val STALL_RECHECK_MS = 4_000L
    }
}
