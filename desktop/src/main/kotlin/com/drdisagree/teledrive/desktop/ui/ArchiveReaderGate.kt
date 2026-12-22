package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.desktop.archive.ArchiveAbortedException
import com.drdisagree.teledrive.desktop.archive.ArchiveGuard
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Who is using the one archive reader, in grant order (slice 8,
 * D19/D45). The reader is not thread-safe, so exactly one job holds
 * it — but a plain FIFO mutex made a jumped-to picture queue behind
 * every thumbnail job launched before the click, with a bare
 * "Loading" and a 180 s timeout as the only honesty. Grant order is
 * now by who asked: the entry the user just opened first, then a
 * user extraction, then neighbour prefetch, then thumbnails.
 */
enum class ArchiveReaderWork {
    USER_OPEN,
    USER_EXTRACT,
    PREFETCH,
    THUMBNAIL
}

/**
 * One holder/waiter on the reader. [label] is the entry path.
 * [rank] orders waiters inside one work kind (2.1.9 thumbnail
 * visible priority: distance from the viewport, nearest
 * first); lower grants first, token breaks ties.
 */
data class ArchiveReaderWaiter(
    val token: Long,
    val work: ArchiveReaderWork,
    val label: String,
    val rank: Int = 0
)

/** True state of the reader queue, for named progress. */
data class ArchiveReaderSnapshot(
    val holder: ArchiveReaderWaiter?,
    val waiting: List<ArchiveReaderWaiter>
)

/**
 * How many jobs truly run before [token]: the holder (unless it is
 * [token] itself) plus every waiter that grants earlier. -1 when
 * [token] is neither holding nor waiting.
 */
internal fun archiveQueueAhead(
    snapshot: ArchiveReaderSnapshot,
    token: Long
): Int {
    if (snapshot.holder?.token == token) return 0
    val self = snapshot.waiting.firstOrNull { it.token == token }
        ?: return -1
    val waitersAhead = snapshot.waiting.count { other ->
        other.token != token &&
            (other.work.ordinal < self.work.ordinal ||
                (other.work == self.work &&
                    (other.rank < self.rank ||
                        (other.rank == self.rank &&
                            other.token < self.token))))
    }
    return waitersAhead + if (snapshot.holder != null) 1 else 0
}

/** Where an entry open is, in words the UI can name honestly. */
enum class ArchiveOpenStage {
    /** Listing shown from cache; the reader itself still opening. */
    WAITING_ARCHIVE,

    /** Queued on the reader behind [ArchiveOpenProgress.ahead] jobs. */
    QUEUED,

    /** Extracting now; bytes are the true written count. */
    EXTRACTING
}

/** Live, honest state of one entry open (D45: queue + bytes). */
data class ArchiveOpenProgress(
    val entryPath: String,
    val stage: ArchiveOpenStage,
    val ahead: Int,
    val holderWork: ArchiveReaderWork?,
    val holderLabel: String?,
    val writtenBytes: Long,
    val totalBytes: Long,
    /**
     * Named format cost (2.1.12): rescan formats (tar.gz family,
     * password 7z) re-read from the start per entry, so a slow
     * open says why instead of looking stuck.
     */
    val costNote: String? = null
)

/**
 * Percent only against the entry's own listed size, and only while
 * the written count is within it — never invented, never past 100.
 */
internal fun archiveOpenPercent(writtenBytes: Long, totalBytes: Long): Int? =
    if (totalBytes <= 0L || writtenBytes < 0L || writtenBytes > totalBytes) {
        null
    } else {
        (writtenBytes * 100L / totalBytes).toInt()
    }

/** The one progress line for an entry open; [bytes] formats counts. */
internal fun archiveOpenProgressText(
    progress: ArchiveOpenProgress,
    bytes: (Long) -> String
): String {
    val name = progress.entryPath.substringAfterLast('/')
    return when (progress.stage) {
        ArchiveOpenStage.WAITING_ARCHIVE ->
            "Opening the archive first, then $name…"
        ArchiveOpenStage.QUEUED -> when {
            progress.ahead <= 1 && progress.holderWork ==
                ArchiveReaderWork.THUMBNAIL ->
                "Waiting for a thumbnail to finish — $name is next"
            progress.ahead <= 1 && progress.holderWork ==
                ArchiveReaderWork.PREFETCH ->
                "Waiting for the next picture to prepare — $name is next"
            progress.ahead <= 1 ->
                "Waiting for the current archive job — $name is next"
            else ->
                "Queued behind ${progress.ahead} archive jobs — " +
                    "opening $name"
        }
        ArchiveOpenStage.EXTRACTING -> {
            val percent = archiveOpenPercent(
                progress.writtenBytes, progress.totalBytes
            )
            val cost = progress.costNote?.let { " · $it" }.orEmpty()
            when {
                progress.writtenBytes > 0L && percent != null ->
                    "Opening $name — ${bytes(progress.writtenBytes)} of " +
                        "${bytes(progress.totalBytes)} ($percent%)$cost"
                progress.writtenBytes > 0L ->
                    "Opening $name — ${bytes(progress.writtenBytes)} so far$cost"
                progress.totalBytes > 0L ->
                    "Opening $name (${bytes(progress.totalBytes)})…$cost"
                else -> "Opening $name…$cost"
            }
        }
    }
}

/**
 * Priority gate for the one archive reader. A user open/extract
 * arriving while thumbnail or prefetch work holds the reader aborts
 * that work through its [ArchiveGuard] (readers check it on every
 * write), so the open waits for at most one write chunk, not a whole
 * remote thumbnail fetch. No same-entry exception (viewer overhaul):
 * even a prefetch extracting exactly the entry being opened is
 * preempted — waiting for it stalled the open behind the whole
 * queue; if the prefetch already landed, the cache hit is taken
 * inside the open instead.
 *
 * [block] runs on the caller's thread (call from IO); it is the
 * blocking reader work itself.
 */
class ArchiveReaderGate {

    private class Waiter(
        val info: ArchiveReaderWaiter,
        val guard: ArchiveGuard?,
        var continuation: CancellableContinuation<Unit>? = null,
        var resumed: Boolean = false,
        var cancelledByRetire: Boolean = false
    )

    private val lock = Any()
    private val tokens = AtomicLong(0)
    private var holder: Waiter? = null
    private val waiting = mutableListOf<Waiter>()

    /**
     * Reader ownership (2.1.9): the gate travels WITH the
     * reader (parked in the index cache, adopted on reopen),
     * so work queued by a disposed browser and work from the
     * reopened one still serialize on one gate. Retiring is
     * the close path: no new work, queued work cancelled,
     * holder aborted through its guard, and the native close
     * runs only once the gate is idle — never concurrently
     * with an in-flight extract.
     */
    private var retired = false
    private val idleCallbacks = mutableListOf<() -> Unit>()

    fun isIdle(): Boolean = synchronized(lock) {
        holder == null && waiting.isEmpty()
    }

    fun isRetired(): Boolean = synchronized(lock) { retired }

    /**
     * Runs [block] once no holder/waiter remains (immediately
     * when already idle, on the releasing thread otherwise).
     * For load-replace closes, where the gate itself lives on
     * for the next reader.
     */
    fun runWhenIdle(block: () -> Unit) {
        val runNow = synchronized(lock) {
            if (holder == null && waiting.isEmpty()) {
                true
            } else {
                idleCallbacks += block
                false
            }
        }
        if (runNow) runCatching { block() }
    }

    /**
     * Retires the gate and runs [close] when idle. Queued
     * waiters are cancelled with [ArchiveAbortedException];
     * the holder's guard is tripped so its next write aborts.
     * Idempotent: only the first retire closes.
     */
    fun retireAndCloseWhenIdle(close: () -> Unit) {
        var abortHolder: ArchiveGuard? = null
        var cancelledWaiters: List<Waiter> = emptyList()
        var runNow = false
        synchronized(lock) {
            if (retired) return
            retired = true
            abortHolder = holder?.guard
            cancelledWaiters = waiting.toList()
            cancelledWaiters.forEach { it.cancelledByRetire = true }
            waiting.clear()
            if (holder == null) {
                runNow = true
            } else {
                idleCallbacks += close
            }
        }
        abortHolder?.let { it.cancelled = true }
        cancelledWaiters.forEach { waiter ->
            waiter.continuation?.resumeWith(
                Result.failure(
                    ArchiveAbortedException("Archive reader closed")
                )
            )
        }
        if (runNow) runCatching { close() }
        publish()
    }

    /**
     * Drop every queued thumbnail/prefetch waiter (viewer
     * overhaul): a user open must never queue behind background
     * work launched before the click, and fast entry switching
     * must not accumulate stale background jobs that each new
     * open then waits behind. Waiters resume with
     * [ArchiveAbortedException]; their owners treat that as
     * "yielded, re-ask when visible", never as a failure.
     * Returns how many were dropped. The holder is untouched
     * here — a USER waiter arriving aborts a background holder
     * through its guard in [acquire].
     */
    fun cancelQueuedBackground(): Int {
        val dropped: List<Waiter>
        synchronized(lock) {
            dropped = waiting.filter {
                it.info.work == ArchiveReaderWork.THUMBNAIL ||
                    it.info.work == ArchiveReaderWork.PREFETCH
            }
            dropped.forEach { it.cancelledByRetire = true }
            waiting.removeAll(dropped.toSet())
        }
        dropped.forEach { waiter ->
            waiter.guard?.cancelled = true
            waiter.continuation?.resumeWith(
                Result.failure(
                    ArchiveAbortedException(
                        "Background archive work yielded to an open"
                    )
                )
            )
        }
        if (dropped.isNotEmpty()) {
            drainIdleCallbacks()
            publish()
        }
        return dropped.size
    }

    /** Called (outside the lock) whenever holder/queue changes. */
    @Volatile
    var onSnapshot: ((ArchiveReaderSnapshot) -> Unit)? = null

    fun snapshot(): ArchiveReaderSnapshot = synchronized(lock) {
        ArchiveReaderSnapshot(
            holder = holder?.info,
            waiting = waiting.map { it.info }
        )
    }

    private fun publish() {
        onSnapshot?.invoke(snapshot())
    }

    suspend fun <T> withReader(
        work: ArchiveReaderWork,
        label: String,
        guard: ArchiveGuard? = null,
        onQueued: ((token: Long) -> Unit)? = null,
        rank: Int = 0,
        block: () -> T
    ): T {
        if (isRetired()) {
            throw ArchiveAbortedException("Archive reader closed")
        }
        val waiter = Waiter(
            ArchiveReaderWaiter(tokens.incrementAndGet(), work, label, rank),
            guard
        )
        acquire(waiter, onQueued)
        try {
            // Cancelled in the grant race: never run the work.
            currentCoroutineContext().ensureActive()
            return block()
        } finally {
            release(waiter)
        }
    }

    private suspend fun acquire(
        waiter: Waiter,
        onQueued: ((token: Long) -> Unit)?
    ) {
        var abortHolder: ArchiveGuard? = null
        val grantedNow = synchronized(lock) {
            if (retired) {
                throw ArchiveAbortedException("Archive reader closed")
            }
            if (holder == null && waiting.isEmpty()) {
                holder = waiter
                waiter.resumed = true
                waiter.guard?.restart()
                true
            } else {
                waiting += waiter
                val current = holder
                if (current != null &&
                    (waiter.info.work == ArchiveReaderWork.USER_OPEN ||
                        waiter.info.work == ArchiveReaderWork.USER_EXTRACT) &&
                    (current.info.work == ArchiveReaderWork.PREFETCH ||
                        current.info.work == ArchiveReaderWork.THUMBNAIL)
                ) {
                    // No same-label exception (viewer overhaul):
                    // an open that waits for a same-entry prefetch
                    // never reaches this gate, so the thumbnail
                    // holding the reader is never aborted and the
                    // open stalls behind the whole queue. The
                    // open preempts; if the prefetch already
                    // landed, the cache hit is taken inside.
                    abortHolder = current.guard
                }
                false
            }
        }
        // Abort outside the lock: the holder's next write throws,
        // it releases, and grant order puts this waiter next.
        abortHolder?.let { it.cancelled = true }
        publish()
        if (grantedNow) return
        onQueued?.invoke(waiter.info.token)
        try {
            suspendCancellableCoroutine<Unit> { continuation ->
                var resumeNow = false
                var retireNow = false
                synchronized(lock) {
                    if (waiter.cancelledByRetire) {
                        retireNow = true
                    } else if (holder === waiter) {
                        // Granted between enqueue and suspension.
                        waiter.resumed = true
                        resumeNow = true
                    } else {
                        waiter.continuation = continuation
                    }
                }
                if (retireNow) {
                    continuation.resumeWith(
                        Result.failure(
                            ArchiveAbortedException(
                                "Archive reader closed"
                            )
                        )
                    )
                } else if (resumeNow) {
                    continuation.resume(Unit)
                } else {
                    continuation.invokeOnCancellation {
                        var next: Waiter? = null
                        synchronized(lock) {
                            if (waiting.remove(waiter)) {
                                // Left the queue; nothing to grant.
                            } else if (holder === waiter && !waiter.resumed) {
                                // Granted but never resumed: hand the
                                // reader straight to the next waiter.
                                holder = null
                                next = grantNextLocked()
                                next?.resumed = true
                            }
                        }
                        next?.continuation?.resume(Unit)
                        drainIdleCallbacks()
                        publish()
                    }
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            // Granted and cancelled in the same breath: the
            // suspension threw before withReader's finally could
            // release, so hand the reader on here or it strands.
            var next: Waiter? = null
            synchronized(lock) {
                waiting.remove(waiter)
                if (holder === waiter) {
                    holder = null
                    next = grantNextLocked()
                    next?.resumed = true
                }
            }
            next?.continuation?.resume(Unit)
            drainIdleCallbacks()
            publish()
            throw cancelled
        }
        publish()
    }

    /** Caller holds [lock]; holder must already be null. */
    private fun grantNextLocked(): Waiter? {
        if (holder != null || waiting.isEmpty()) return null
        val next = waiting.minWithOrNull(
            compareBy<Waiter> { it.info.work.ordinal }
                .thenBy { it.info.rank }
                .thenBy { it.info.token }
        ) ?: return null
        waiting.remove(next)
        holder = next
        next.guard?.restart()
        return next
    }

    /** Runs queued idle callbacks when the gate just went idle. */
    private fun drainIdleCallbacks() {
        val idle = synchronized(lock) {
            if (holder == null && waiting.isEmpty() &&
                idleCallbacks.isNotEmpty()
            ) {
                val callbacks = idleCallbacks.toList()
                idleCallbacks.clear()
                callbacks
            } else {
                emptyList()
            }
        }
        idle.forEach { runCatching { it() } }
    }

    private fun release(waiter: Waiter) {
        var next: Waiter? = null
        var idle: List<() -> Unit> = emptyList()
        synchronized(lock) {
            if (holder === waiter) {
                holder = null
                next = grantNextLocked()
            }
            if (holder == null && waiting.isEmpty() &&
                idleCallbacks.isNotEmpty()
            ) {
                idle = idleCallbacks.toList()
                idleCallbacks.clear()
            }
        }
        val granted = next
        if (granted != null) {
            synchronized(lock) { granted.resumed = true }
            granted.continuation?.resume(Unit)
        }
        // Close-when-idle callbacks run outside the lock, on
        // the thread that finished the last reader work.
        idle.forEach { runCatching { it() } }
        publish()
    }
}
