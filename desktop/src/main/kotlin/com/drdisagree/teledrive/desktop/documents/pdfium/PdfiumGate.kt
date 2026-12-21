package com.drdisagree.teledrive.desktop.documents.pdfium

import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import java.util.concurrent.PriorityBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * What a queued PDFium task is, for grant order inside one
 * priority rank and for queue-bound eviction (2.1.9 crash round).
 * Close first, then open, then the user's text/annotation work,
 * then renders, then background census/thumbnail work: a switch
 * to a new PDF must not wait behind a fast-scroll render flood
 * from the document being left.
 */
internal enum class PdfiumTaskKind {
    CLOSE,
    OPEN,
    USER_WORK,
    RENDER,
    BACKGROUND_WORK
}

/**
 * The one process-wide PDFium native gate (2.1.9, crash C4).
 *
 * PDFium is not thread-safe globally, but each document used to
 * own a private executor and open/close ran on IO threads outside
 * any executor — so switching PDF-to-PDF during fast scroll ran
 * FPDF_LoadDocument / FPDF_CloseDocument concurrently with the
 * previous document's in-flight render inside one pdfium.dll.
 * That heap corruption is the 0xc0000409 fast-fail shape.
 *
 * Every native call from every document — open, close, render,
 * text, outline, annotations, save — now runs on this single
 * thread. The per-document priority lanes survive as ranks
 * inside the gate (user work ahead of background), so the 2.1.7
 * responsiveness ordering is unchanged; only the concurrency is
 * gone.
 *
 * The queue is bounded: fast scroll can queue renders far faster
 * than one native thread drains them, and hundreds of queued
 * 1024² tile renders ahead of a close were both the freeze and
 * memory churn. Past [maxQueued], the oldest queued background
 * work is cancelled first, then the oldest queued render (a
 * scrolled-away tile nobody is waiting to see); a new background
 * or render task that still cannot fit is itself cancelled
 * instead of growing the queue. Open/close are never dropped.
 * Cancelled callers see the same null/false they already handle
 * for a closed document.
 */
internal const val PDFIUM_MAX_QUEUED_TASKS: Int = 96

internal class PdfiumGate(
    private val maxQueued: Int = PDFIUM_MAX_QUEUED_TASKS
) {
    private val sequence = AtomicLong(0)

    internal class GateTask<T>(
        val owner: Any?,
        val rank: Int,
        val kind: PdfiumTaskKind,
        val sequence: Long,
        callable: Callable<T>
    ) : FutureTask<T>(callable), Comparable<GateTask<*>> {
        override fun compareTo(other: GateTask<*>): Int = when {
            rank != other.rank -> rank - other.rank
            kind.ordinal != other.kind.ordinal ->
                kind.ordinal - other.kind.ordinal
            else -> sequence.compareTo(other.sequence)
        }
    }

    private val executor = ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS,
        PriorityBlockingQueue<Runnable>()
    ) { runnable ->
        Thread(runnable, "pdfium-native").apply { isDaemon = true }
    }

    /**
     * Queues [block] on the one native thread. [rank] is the
     * caller's priority lane (lower grants earlier; user 0,
     * background 1, close -1). [owner] tags the document so its
     * queued work can be cancelled wholesale on close.
     */
    fun <T> submit(
        owner: Any?,
        rank: Int,
        kind: PdfiumTaskKind,
        block: () -> T
    ): FutureTask<T> {
        val task = GateTask(owner, rank, kind, sequence.incrementAndGet(), Callable { block() })
        synchronized(this) {
            if (!makeRoomLocked(kind)) {
                // No room and this kind may be dropped: cancel
                // before enqueue so the caller's get() fails the
                // same way a closed document's does.
                task.cancel(false)
                return task
            }
            executor.execute(task)
        }
        return task
    }

    /** Caller holds the gate lock. True when [kind] may enqueue. */
    private fun makeRoomLocked(kind: PdfiumTaskKind): Boolean {
        while (executor.queue.size >= maxQueued) {
            val victim = oldestQueuedLocked(PdfiumTaskKind.BACKGROUND_WORK)
                ?: oldestQueuedLocked(PdfiumTaskKind.RENDER)
                ?: return kind == PdfiumTaskKind.CLOSE ||
                    kind == PdfiumTaskKind.OPEN
            if (executor.queue.remove(victim)) {
                victim.cancel(false)
            } else {
                // Started running between scan and remove; the
                // queue shrank by itself, re-check the bound.
                if (executor.queue.size < maxQueued) return true
            }
        }
        return true
    }

    private fun oldestQueuedLocked(kind: PdfiumTaskKind): GateTask<*>? =
        executor.queue
            .filterIsInstance<GateTask<*>>()
            .filter { it.kind == kind }
            .minByOrNull { it.sequence }

    /**
     * Cancels every queued (not yet running) task owned by
     * [owner]. The running task is untouched: renders abandon
     * through their cancellation callback, which also checks
     * the document's closed flag.
     */
    fun cancelQueued(owner: Any) {
        synchronized(this) {
            val queued = ArrayList<Runnable>()
            executor.queue.drainTo(queued)
            queued.forEach { runnable ->
                val task = runnable as? GateTask<*>
                if (task != null && task.owner === owner) {
                    task.cancel(false)
                } else {
                    executor.execute(runnable)
                }
            }
        }
    }

    fun queuedCount(): Int = executor.queue.size
}

/** The shared gate every [PdfiumDocument] submits to. */
internal object PdfiumNativeGate {
    val gate = PdfiumGate()
}

/**
 * Hard bitmap cap, checked with Long math before any native
 * allocation (2.1.9): the copy-rect-as-image path rendered the
 * whole page at display size with no tile cap, so max zoom on a
 * large page asked PDFium for a giant bitmap and a ByteArray
 * sized by overflowing Int arithmetic. Tiles are 1024² and a
 * whole page at fit zoom is far below this; only the uncapped
 * path can reach it, and it now fails as a plain null.
 */
internal const val PDFIUM_MAX_BITMAP_PIXELS: Long = 16_777_216L
internal const val PDFIUM_MAX_BITMAP_DIMENSION: Int = 16_384

internal fun pdfiumBitmapAllowed(pixelWidth: Int, pixelHeight: Int): Boolean {
    if (pixelWidth <= 0 || pixelHeight <= 0) return false
    if (pixelWidth > PDFIUM_MAX_BITMAP_DIMENSION) return false
    if (pixelHeight > PDFIUM_MAX_BITMAP_DIMENSION) return false
    return pixelWidth.toLong() * pixelHeight.toLong() <=
        PDFIUM_MAX_BITMAP_PIXELS
}
