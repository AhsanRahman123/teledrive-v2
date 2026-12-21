package com.drdisagree.teledrive.desktop.media.player

import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock

/**
 * One native-call gate per native player (2.1.9 crash C1).
 *
 * Native calls for one player used to run inside libvlc/JNA
 * concurrently from the commands FIFO, the transport thread,
 * the audio thread, the swap executor, vlcj's teardown
 * executor, and event callbacks reading status — with the
 * released flag checked only at enqueue time. Reopening a
 * starved MKV at a resume point died in jna.dll when the old
 * player's async stop/release completed under the new session.
 *
 * Every native call now contends on this gate for the call
 * itself only: the separate audio/transport queues keep their
 * responsiveness (they never queue behind a blocking start or
 * seek — only behind the native call in flight), and
 * [released] is checked inside the gate, so a call that queued
 * before teardown can never touch a freed player.
 *
 * Teardown acquires the gate, marks released, and runs
 * detach/stop/release inside it: release therefore never
 * overlaps a gated call, and no gated call starts after it.
 * If the gate cannot be acquired within the bound, the player
 * is leaked, never freed under live calls.
 */
internal class PlayerNativeGate(
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) }
) {
    private val lock = ReentrantLock(true)

    @Volatile
    var released: Boolean = false
        private set

    /**
     * Last setVolume/mute/readback native call on this player
     * (2.1.11 crash fix): teardown waits a quiet window after
     * it before stop(), so libVLC's audio output is not being
     * re-gained while stop/release unwinds it.
     */
    @Volatile
    var lastAudioNativeCallMs: Long = 0L
        private set

    /** Records an audio native call; call inside the gate. */
    fun markAudioNativeCall() {
        lastAudioNativeCallMs = clockMs()
    }

    /**
     * Waits until no audio native call has landed for
     * [quietMs], at most [maxWaitMs]. True when the window is
     * quiet. Called by teardown inside the gate after
     * released=true, so no new gated call can land meanwhile;
     * the wait only lets libVLC's own audio threads settle.
     */
    fun awaitAudioQuietWindow(quietMs: Long, maxWaitMs: Long): Boolean {
        var waited = 0L
        while (true) {
            val quietFor = clockMs() - lastAudioNativeCallMs
            if (quietFor >= quietMs) return true
            if (waited >= maxWaitMs) return false
            val nap = minOf(quietMs - quietFor, maxWaitMs - waited, 25L)
                .coerceAtLeast(1L)
            runCatching { sleeper(nap) }
            waited += nap
        }
    }

    /** Runs [block] under the gate; null when already released. */
    fun <T> withNative(block: () -> T): T? {
        lock.lock()
        try {
            if (released) return null
            return block()
        } finally {
            lock.unlock()
        }
    }

    /**
     * Bounded variant for event-callback status reads: the vlcj
     * event thread must never stall behind a long stop(), so a
     * busy gate skips the read instead of queueing for it.
     */
    fun <T> tryWithNative(timeoutMs: Long, block: () -> T): T? {
        val acquired = runCatching {
            lock.tryLock(timeoutMs, TimeUnit.MILLISECONDS)
        }.getOrDefault(false)
        if (!acquired) return null
        try {
            if (released) return null
            return block()
        } finally {
            lock.unlock()
        }
    }

    /**
     * Tracked teardown: acquires the gate within [timeoutMs],
     * marks released, and runs [block] (detach, stop, release)
     * inside the gate. False when the gate stayed busy past the
     * bound or teardown already ran — the caller then leaks the
     * player instead of freeing it under live calls. The
     * released flag is set either way, so no new native call
     * can start on a player whose teardown was attempted.
     */
    fun teardown(timeoutMs: Long, block: () -> Unit): Boolean {
        val acquired = runCatching {
            lock.tryLock(timeoutMs, TimeUnit.MILLISECONDS)
        }.getOrDefault(false)
        if (!acquired) {
            released = true
            return false
        }
        try {
            if (released) return false
            released = true
            block()
            return true
        } finally {
            lock.unlock()
        }
    }

    /** Marks released without freeing (leak path). */
    fun markReleased() {
        released = true
    }
}

/**
 * Process-wide registry of in-flight player teardowns (2.1.9):
 * dispose/stopParked used to be fire-and-forget, so the next
 * session created and played its player while the previous
 * release was still unwinding a starved stream. A new session
 * now waits a bounded time for prior teardowns before it
 * starts; past the bound it proceeds and the old player is
 * leaked-not-freed by its own teardown path, never freed
 * under the new session's calls.
 */
internal object PlayerTeardownTracker {
    private val pending =
        java.util.Collections.synchronizedSet(
            mutableSetOf<CompletableFuture<Boolean>>()
        )

    fun register(): CompletableFuture<Boolean> {
        val future = CompletableFuture<Boolean>()
        pending += future
        future.whenComplete { _, _ -> pending -= future }
        return future
    }

    fun pendingCount(): Int = pending.size

    /**
     * Waits up to [timeoutMs] for every teardown registered so
     * far. True when all completed (or none were pending).
     */
    fun awaitPrior(timeoutMs: Long): Boolean {
        val snapshot = synchronized(pending) { pending.toList() }
        if (snapshot.isEmpty()) return true
        val deadline = System.currentTimeMillis() + timeoutMs
        for (future in snapshot) {
            val remaining = deadline - System.currentTimeMillis()
            if (remaining <= 0L) return false
            val done = runCatching {
                future.get(remaining, TimeUnit.MILLISECONDS)
                true
            }.getOrDefault(false)
            if (!done) return false
        }
        return true
    }
}
