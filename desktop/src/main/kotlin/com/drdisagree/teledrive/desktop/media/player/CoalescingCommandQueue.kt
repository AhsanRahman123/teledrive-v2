package com.drdisagree.teledrive.desktop.media.player

import java.util.concurrent.LinkedBlockingQueue

/**
 * The video player's native command queue (2.1.4).
 *
 * 2.1.3 used an unbounded FIFO executor: scrubbing enqueued a
 * native setTime every 80 ms, every stale seek executed in order,
 * and the release commit plus play/pause waited behind the whole
 * backlog — presses committing ~20 s late in his recordings.
 *
 * Here seeks coalesce in place: at most one seek entry is ever
 * pending, and a newer scrub/commit simply rewrites its target
 * (latest seek wins, stale scrubs are dropped, never executed).
 * The entry keeps its queue position, so ordering against media
 * start and other commands is preserved, while a transport press
 * submitted after a scrub waits behind at most one seek — the
 * latest one — instead of seconds of stale ones. The queue is
 * therefore bounded by construction: normal commands plus one seek.
 */
internal class CoalescingCommandQueue(threadName: String) {

    private sealed interface Entry

    private class Task(val run: () -> Unit) : Entry

    private class Seek(
        var targetMs: Long,
        val action: (Long) -> Unit
    ) : Entry

    private val queue = LinkedBlockingQueue<Entry>()
    private val lock = Any()
    private var pendingSeek: Seek? = null

    @Volatile
    private var shutdown = false

    private val worker = Thread({
        while (!shutdown) {
            val entry = try {
                queue.take()
            } catch (interrupted: InterruptedException) {
                if (shutdown) break else continue
            }
            when (entry) {
                is Task -> runCatching { entry.run() }
                is Seek -> {
                    val target = synchronized(lock) {
                        if (pendingSeek === entry) pendingSeek = null
                        entry.targetMs
                    }
                    runCatching { entry.action(target) }
                }
            }
        }
    }, threadName).apply {
        isDaemon = true
        start()
    }

    /** A normal command, in submission order. */
    fun submit(task: () -> Unit) {
        if (shutdown) return
        queue.offer(Task(task))
    }

    /**
     * A seek (scrub tick or release/click commit). If a seek is
     * already pending, only its target is rewritten — the stale
     * target never executes. A commit therefore lands as soon as
     * the one in-flight command finishes, never behind a backlog.
     */
    fun submitSeek(targetMs: Long, action: (Long) -> Unit) {
        if (shutdown) return
        synchronized(lock) {
            val pending = pendingSeek
            if (pending != null) {
                pending.targetMs = targetMs
            } else {
                val seek = Seek(targetMs, action)
                pendingSeek = seek
                queue.offer(seek)
            }
        }
    }

    /** Pending entries (normal commands + at most one seek). */
    fun pendingCount(): Int = queue.size

    fun shutdownNow() {
        shutdown = true
        synchronized(lock) { pendingSeek = null }
        queue.clear()
        worker.interrupt()
    }
}
