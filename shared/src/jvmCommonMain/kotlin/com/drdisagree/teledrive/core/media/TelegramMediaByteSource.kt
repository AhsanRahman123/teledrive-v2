package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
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
 *
 * 2.1.3 then removed the read serialization that had kept transport
 * working, and every concurrent reader (VLC connections, read-ahead,
 * abandoned seek connections) re-targeted the one window against
 * each other forever — frozen frames at ~19 KB/s, play/pause
 * starved. 2.1.4 restores single ownership through
 * [StreamWindowArbiter] without serializing: only the newest
 * foreground reader may move the window, superseded readers return
 * empty promptly instead of fighting, background read-ahead never
 * re-targets, and every wait is bounded so an abandoned connection
 * cannot become a zombie. The bounded window, hole gating and fast
 * Preparing from 2.1.3 stay.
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
    private val arbiter = StreamWindowArbiter()

    override suspend fun size(): Long {
        resolve()
        return totalSize
    }

    override suspend fun progress(): StreamProgress? {
        // Numbers whenever they are knowable: once the size is known
        // the readout gets a true snapshot from the first poll, even
        // before any byte has landed — never stage-text-only because
        // the first poll raced the first frame (2.1.3 problem 8).
        if (totalSize <= 0L) return null
        if (fileId == 0) {
            return StreamProgress(0L, totalSize, 0L, downloading = false, completed = false)
        }
        val info = runCatching { telegramClient.getFileInfo(fileId) }.getOrNull()
            ?: return StreamProgress(
                0L, totalSize, arbiter.currentWindow()?.first ?: 0L,
                downloading = false, completed = false
            )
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
        read(position, count, background = false)

    override suspend fun read(
        position: Long,
        count: Int,
        background: Boolean
    ): ByteArray {
        if (closed || count <= 0) return ByteArray(0)
        resolve()
        if (closed || position < 0L || position >= totalSize) return ByteArray(0)
        val toRead = minOf(count.toLong(), totalSize - position)

        // Claim before waiting: a foreground claim outside the live
        // window is the seek taking ownership; every older reader
        // sees itself superseded on its next check and leaves.
        val claim = arbiter.claim(position, toRead, totalSize, background)
        val observedGeneration = claim?.generation ?: arbiter.currentGeneration()
        if (claim != null && claim.mustRequest) {
            requestWindow(claim.windowOffset, claim.windowEnd)
        }
        val deadline = System.currentTimeMillis() +
            if (background) BACKGROUND_WAIT_MS else OWNER_WAIT_MS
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

            // Superseded by a newer foreground reader (a seek): this
            // connection is abandoned. Leave now — returning empty
            // ends the HTTP response — instead of re-targeting the
            // one download back to this stale position.
            if (!arbiter.isCurrent(observedGeneration)) {
                return ByteArray(0)
            }
            val now = System.currentTimeMillis()
            if (now >= deadline) return ByteArray(0)

            if (claim != null && !info.isDownloadingCompleted) {
                val progressBytes = info.downloadedPrefixSize
                if (progressBytes != lastProgressBytes) {
                    lastProgressBytes = progressBytes
                    lastProgressAt = now
                }
                val stalled = now - lastProgressAt >= STALL_RECHECK_MS
                if (stalled || !info.isDownloadingActive) {
                    // Keep-alive by the owner only, for the window it
                    // already owns: revives a dead download without
                    // ever moving it to a stale position.
                    if (arbiter.isCurrent(claim.generation)) {
                        requestWindow(claim.windowOffset, claim.windowEnd)
                    }
                    if (stalled) lastProgressAt = now
                }
            }

            // Wake on the next file update that covers the read, or
            // after a short interval to re-check superseded/closed.
            withTimeoutOrNull(RECHECK_INTERVAL_MS.milliseconds) {
                telegramClient.fileUpdates(fileId)
                    .firstOrNull { covers(it, position, toRead) }
            }
            // If the update flow ever completes instantly, this
            // keeps the wait a wait instead of a busy spin.
            delay(25L)
        }
        return ByteArray(0)
    }

    /**
     * Starvation recovery: re-request the live window once, in
     * place. The window does not move, so this cannot fight the
     * live reader; it only revives a download that died under it.
     */
    override suspend fun recoverWindow() {
        if (closed || fileId == 0) return
        val (offset, end) = arbiter.currentWindow() ?: return
        val info = runCatching { telegramClient.getFileInfo(fileId) }.getOrNull()
        if (info?.isDownloadingCompleted == true) return
        requestWindow(offset, end)
    }

    private suspend fun requestWindow(offset: Long, end: Long) {
        if (closed) return
        val limit = (end - offset).coerceAtLeast(0L)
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
        const val RECHECK_INTERVAL_MS = 250L

        /** No prefix growth for this long = stalled; owner re-requests. */
        const val STALL_RECHECK_MS = 4_000L

        /**
         * A live foreground read waits at most this long, then
         * returns empty so the player reconnects (http-reconnect)
         * and claims again — bounded, never a zombie connection
         * fighting for the window forever.
         */
        const val OWNER_WAIT_MS = 30_000L

        /** Background read-ahead gives up quickly; foreground refetches. */
        const val BACKGROUND_WAIT_MS = 8_000L
    }
}
