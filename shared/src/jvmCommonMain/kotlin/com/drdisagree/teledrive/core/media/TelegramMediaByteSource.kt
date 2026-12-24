package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import com.drdisagree.teledrive.core.telegram.TelegramException
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One streamed Telegram file, read by range — the old (1.6.26)
 * player's mechanism, faithfully restored 2026-12-19 (slice 1).
 *
 * Exactly as v1 did it: resolving primes an unlimited download
 * from byte 0; a read returns EXACTLY the requested bytes once
 * the whole range is downloaded, waiting (bounded, 30 s) and
 * re-requesting only when the current window cannot reach the
 * range. Reads are serialized by the caller (the stream server's
 * read lock), so this source never has competing readers.
 *
 * 2.1.6 changed the wait to return on ANY bytes at the position;
 * ReadFilePart is all-or-nothing, so the following read threw
 * "not enough downloaded bytes" inside the HTTP response body,
 * the connection died, and VLC never reached Playing — small
 * videos sat on black Preparing. Its stall/outside-window
 * re-requests also re-targeted the one download window on
 * nearly every chunk, resetting the prefix it was waiting for.
 * Both are removed; progress reporting and close-cancels stay.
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
    private val primeFromStart: Boolean = true,
    /**
     * Audio only (guardian HOLD): the coordinator's probe
     * restore / frontier claim is an audio behaviour. Video
     * (the default) keeps the pre-slice path exactly — a video
     * seek chunk is never classified as a demuxer probe and
     * restored to the head, and never claims the frontier.
     * mainReader=false alone cannot tell an audio probe from
     * a video seek, so the source itself carries the kind.
     */
    private val audioCoordinator: Boolean = false
) : MediaByteSource {

    @Volatile
    private var closed = false

    @Volatile
    private var fileId: Int = 0

    @Volatile
    private var totalSize: Long = -1

    private val resolveLock = Mutex()

    /** This source's latest download-request generation for
     *  [fileId] (see companion): close only cancels while it
     *  is still the newest requester of that file. */
    @Volatile
    private var primeGeneration: Long = 0L

    /**
     * Playback frontier/window for the probe guard (2026-12-24):
     * [mainWindowOffset] is where the sequential (playback)
     * download window belongs, [mainFrontier] the furthest
     * sequential byte served. An isolated small read far from
     * the frontier is a demuxer probe (e.g. MP3 EOF/ID3v1 check
     * on a long recording with no TLEN): serving it re-targets
     * the one download window to the tail, and without a
     * restore the head prime starves behind it — Loading at
     * 0:00 while the window sits at EOF. After a probe read the
     * window is requested back to [mainWindowOffset]. A seek's
     * first chunk looks like a probe and pays one extra
     * re-target; its continuation chunk re-aims the window and
     * moves the frontier, so playback from there is untouched.
     */
    /**
     * The one coordinator for this file (audio coordinator
     * slice, 2026-12-24): frontier, probe state and the
     * requested-offset history live per TDLib fileId in the
     * companion, shared across source instances, so a
     * replacement source inherits the playback window instead
     * of resetting it to 0 and flip-flopping against the
     * download it replaced. Range-only consumers keep an
     * unregistered coordinator: their windows are their own
     * and never move playback state.
     */
    @Volatile
    private var coordinator = FileCoordinator()

    /** FileId under which [coordinator] is registered in the
     *  shared map (0 = unregistered); close evicts at refcount 0
     *  so the map cannot grow for the process lifetime. */
    @Volatile
    private var registeredCoordinatorFileId: Int = 0

    private val mainWindowOffset: Long
        get() = coordinator.mainWindowOffset
    private val mainFrontier: Long
        get() = coordinator.mainFrontier

    override suspend fun size(): Long {
        resolve()
        return totalSize
    }

    override suspend fun progress(): StreamProgress? {
        if (closed) return null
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
        read(position, count, mainReader = false)

    override suspend fun read(
        position: Long,
        count: Int,
        mainReader: Boolean
    ): ByteArray {
        val startedAtMs = System.currentTimeMillis()
        if (closed) return ByteArray(0)
        resolve()
        if (closed) return ByteArray(0)
        val toRead = minOf(count.toLong(), totalSize - position)
        if (toRead <= 0) {
            logRange(position, count.toLong(), 0, startedAtMs, "eof")
            return ByteArray(0)
        }
        // v1 read loop: exactly the requested bytes or a typed
        // failure. The try-first read is the range-only fast path
        // (bytes from an earlier window are readable even when the
        // current prefix does not cover them); a coverage failure
        // falls into the bounded wait below. Empty is returned
        // only at real EOF (above) or when closed — never for
        // "no bytes yet", which waits or throws instead.
        // Probe guard classification, taken before the read
        // moves anything: far from the sequential frontier and
        // small, and not the main reader. A main reader's far
        // jump is a seek and claims the frontier at once (the
        // old shape restored a seek's first chunk back to the
        // head, then re-aimed on its continuation: a flip-flop).
        // Range-only consumers (archive reader) own their
        // windows exactly and are never second-guessed.
        val coord = coordinator
        val probeJump = audioCoordinator && primeFromStart && !mainReader &&
            position != coord.lastProbeEnd &&
            toRead <= PROBE_READ_MAX_BYTES &&
            (position > mainFrontier + PROBE_JUMP_BYTES ||
                position + toRead < mainWindowOffset - PROBE_JUMP_BYTES)
        var attempt = 0
        while (true) {
            attempt++
            val part = runCatching {
                telegramClient.readFilePart(fileId, position, toRead)
            }.getOrNull()
            if (part != null && part.size.toLong() == toRead) {
                if (probeJump) {
                    coord.lastProbeEnd = position + toRead
                    // Hand the window back to playback at once;
                    // the probe's bytes are already served.
                    if (!closed) {
                        requestRange(mainWindowOffset, 0, "probe-restore")
                    }
                } else {
                    coord.lastProbeEnd = -1L
                    val farJump = position > mainFrontier + PROBE_JUMP_BYTES ||
                        position + toRead < mainWindowOffset - PROBE_JUMP_BYTES
                    if (farJump && audioCoordinator && (mainReader || primeFromStart)) {
                        // A seek (or a restart far behind the old
                        // window): playback lives here now.
                        coord.mainWindowOffset = position
                        coord.mainFrontier = position + toRead
                    } else if (position <= mainFrontier + toRead &&
                        position + toRead > mainFrontier
                    ) {
                        coord.mainFrontier = position + toRead
                    }
                }
                logRange(
                    position, toRead, part.size, startedAtMs,
                    if (probeJump) "probe" else "data"
                )
                return part
            }
            if (closed) {
                logRange(position, toRead, 0, startedAtMs, "closed")
                return ByteArray(0)
            }
            if (attempt >= MAX_READ_ATTEMPTS) {
                logRange(position, toRead, 0, startedAtMs, "error")
                throw TelegramException(
                    INCOMPLETE_READ_CODE,
                    "Telegram returned incomplete data at offset $position " +
                        "($toRead bytes requested)"
                )
            }
            if (!awaitAvailable(position, toRead, forceRequest = attempt > 1)) {
                logRange(position, toRead, 0, startedAtMs, "closed")
                return ByteArray(0)
            }
        }
    }

    /**
     * One range-vs-available line per read (Q1 logging):
     * requested offset/length against total, the coordinator's
     * download window and the last known available prefix end,
     * bytes returned, wait and outcome. Verbose-gated; no extra
     * TDLib call — availEnd is the prefix end last seen in
     * [awaitAvailable], raised to the served end on data (a
     * served range was by definition available).
     */
    private fun logRange(
        position: Long,
        length: Long,
        returned: Int,
        startedAtMs: Long,
        outcome: String
    ) {
        val coord = coordinator
        val availEnd = maxOf(
            coord.lastAvailEnd,
            if (returned > 0) position + returned else 0L
        )
        SafeLog.d(
            TAG,
            "RANGE file=$fileId offset=$position len=$length " +
                "total=$totalSize dlOffset=${coord.lastRequestedOffset} " +
                "availEnd=$availEnd frontier=${coord.mainFrontier} " +
                "returned=$returned " +
                "waitMs=${System.currentTimeMillis() - startedAtMs} " +
                "outcome=$outcome flips=${coord.flipFlops}"
        )
    }

    private suspend fun resolve() {
        if (totalSize >= 0 || closed) return
        resolveLock.withLock {
            if (totalSize >= 0 || closed) return
            val info = telegramClient.resolveFile(remoteFileId)
            fileId = info.fileId
            totalSize = info.sizeBytes
            // Close-vs-prime race (2.1.12): close() may have run
            // while resolveFile was in flight, when fileId was
            // still 0 and its cancel had nothing to cancel.
            // Priming now would resurrect a download nobody
            // owns; instead cancel what resolve may have
            // started (generation-guarded, so a replacement
            // source that already primed this file keeps its
            // download) and prime nothing.
            if (closed) {
                cancelIfLatestRequester()
                return
            }
            if (primeFromStart && audioCoordinator &&
                registeredCoordinatorFileId == 0
            ) {
                val shared = coordinators.computeIfAbsent(info.fileId) {
                    FileCoordinator()
                }
                synchronized(shared) { shared.users++ }
                coordinator = shared
                registeredCoordinatorFileId = info.fileId
            }
            if (primeFromStart && !info.isDownloadingCompleted) {
                // Priming is start-from-head intent: reset the
                // coordinator's playback window to the head, or
                // a stale seek frontier from an earlier session
                // makes the restart's first head chunk look like
                // a probe and restores it away. Flip-flop
                // history is kept for the log.
                if (audioCoordinator) {
                    coordinator.mainWindowOffset = 0L
                    coordinator.mainFrontier = 0L
                    coordinator.lastProbeEnd = -1L
                }
                requestRange(0, 0, "prime")
            }
        }
    }

    /**
     * One download request, generation-registered (2.1.12).
     * Registering under the per-file lock serializes against
     * another source's close-cancel for the same TDLib file:
     * either the cancel completes first and this request then
     * starts the download afresh, or this generation is
     * already registered and the stale close skips its cancel
     * entirely. A close that lands while the request itself
     * is in flight is caught by the re-check after it.
     */
    private suspend fun requestRange(
        offset: Long,
        limit: Long,
        reason: String
    ) {
        val id = fileId
        if (id == 0 || closed) return
        // The coordinator owns the offset: every re-target is
        // recorded with its reason, and an A->B->A return is
        // counted as a flip-flop (Q1 pass mark: 0 on cold start).
        val coord = coordinator
        synchronized(coord) {
            val previous = coord.lastRequestedOffset
            if (offset != previous) {
                if (offset == coord.previousDistinctOffset) {
                    coord.flipFlops++
                }
                coord.previousDistinctOffset = previous
                coord.lastRequestedOffset = offset
            }
            SafeLog.d(
                TAG,
                "REQUEST file=$id offset $previous->$offset " +
                    "limit=$limit reason=$reason flips=${coord.flipFlops}"
            )
        }
        synchronized(fileLock(id)) {
            if (closed) return
            val generation = (primeGenerations[id] ?: 0L) + 1L
            primeGenerations[id] = generation
            primeGeneration = generation
        }
        telegramClient.requestFileRange(id, offset, limit)
        if (closed) cancelIfLatestRequester()
    }

    /**
     * Cancels this file's download only while this source is
     * still its newest requester. A force-fresh replacement
     * source primes the same TDLib fileId; the outgoing
     * source's late close must not cancel the replacement's
     * download out from under it.
     */
    private fun cancelIfLatestRequester() {
        val id = fileId
        if (id == 0) return
        synchronized(fileLock(id)) {
            val latest = primeGenerations[id]
            val mine = primeGeneration != 0L && latest == primeGeneration ||
                primeGeneration == 0L && latest == null
            if (mine) {
                runCatching {
                    runBlocking { telegramClient.cancelFileDownload(id) }
                }
            }
        }
    }

    /**
     * Waits until [covers] reports the full range local (v1
     * semantics), re-requesting the window only when waiting on
     * the current one cannot reach the range: no download active,
     * the range starts before the window, or [forceRequest] after
     * a verified read came back short anyway. Streaming requests
     * the unbounded window; range-only consumers request exactly
     * their window. Returns false only when the source closed;
     * a 30 s no-coverage wait throws the typed 408 so the failure
     * surfaces instead of hanging the connection forever.
     */
    private suspend fun awaitAvailable(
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
                coordinator.lastAvailEnd = prefixEnd
                val windowCannotReach =
                    !info.isDownloadingActive && !info.isDownloadingCompleted ||
                        readPosition < info.downloadOffset ||
                        readPosition > prefixEnd + count
                if (forced || windowCannotReach) {
                    if (closed) return@withTimeoutOrNull false
                    SafeLog.d(
                        TAG,
                        "RE-TARGET file=$fileId requested=$readPosition+$count " +
                            "available=${info.downloadOffset}..$prefixEnd " +
                            "active=${info.isDownloadingActive} forced=$forced"
                    )
                    requestRange(
                        readPosition,
                        if (primeFromStart) 0 else count,
                        if (forced) "forced" else "seek/wait"
                    )
                    if (closed) return@withTimeoutOrNull false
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
        cancelIfLatestRequester()
        // Evict the shared coordinator when its last user closes
        // (guardian HOLD: map was never evicted). A replacement
        // source still holding it keeps users > 0, so its
        // frontier survives this close.
        val registered = registeredCoordinatorFileId
        if (registered != 0) {
            registeredCoordinatorFileId = 0
            val shared = coordinator
            val lastUser = synchronized(shared) { --shared.users <= 0 }
            if (lastUser) coordinators.remove(registered, shared)
        }
    }

    private companion object {
        /**
         * Per-TDLib-file request generations, shared across
         * source instances (2.1.12): an outgoing and a
         * force-fresh incoming source address the same fileId,
         * and cancel-vs-prime between them is serialized on
         * the per-file lock with the generation deciding who
         * may cancel. Entries are two small map slots per
         * streamed file for the process lifetime — removing
         * them would reopen the race they close.
         */
        val primeGenerations = ConcurrentHashMap<Int, Long>()

        /** One coordinator per TDLib fileId (see [coordinator]). */
        val coordinators = ConcurrentHashMap<Int, FileCoordinator>()

        const val TAG = "AudioCoord"
        private val fileLocks = ConcurrentHashMap<Int, Any>()

        fun fileLock(fileId: Int): Any =
            fileLocks.computeIfAbsent(fileId) { Any() }

        /** Probe guard (2026-12-24): an isolated read this
         *  small, this far from the playback frontier, is a
         *  demuxer probe, not playback. */
        const val PROBE_READ_MAX_BYTES = 1024L * 1024L
        const val PROBE_JUMP_BYTES = 2L * 1024L * 1024L
        const val BUFFER_TIMEOUT_MS = 30_000L
        const val RECHECK_INTERVAL_MS = 500L
        const val MAX_READ_ATTEMPTS = 3
        const val BUFFER_TIMEOUT_CODE = 408
        const val INCOMPLETE_READ_CODE = 400
    }

    /** Per-file download-window truth, shared across sources. */
    private class FileCoordinator {
        /** Live sources sharing this coordinator; guarded by
         *  synchronized(this). Evicted from the map at zero. */
        var users: Int = 0
        @Volatile var mainWindowOffset: Long = 0L
        @Volatile var mainFrontier: Long = 0L
        /** End of the last probe-jump read: a read continuing
         *  exactly there is a seek's second chunk, not a probe. */
        @Volatile var lastProbeEnd: Long = -1L
        @Volatile var lastRequestedOffset: Long = -1L
        @Volatile var previousDistinctOffset: Long = -1L
        @Volatile var flipFlops: Int = 0
        @Volatile var lastAvailEnd: Long = 0L
    }
}
