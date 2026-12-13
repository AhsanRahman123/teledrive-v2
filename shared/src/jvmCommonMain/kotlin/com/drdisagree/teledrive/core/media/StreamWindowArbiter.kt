package com.drdisagree.teledrive.core.media

/**
 * Single owner for Telegram's one download window per file (2.1.4).
 *
 * 2.1.3 let every concurrent reader re-target the window: VLC's main
 * range, its probes, two read-ahead chunks, and the abandoned
 * connection from before a seek each called requestFileRange for
 * their own position, plus a 4 s stall watchdog per reader forced
 * the window back to itself. TDLib runs one download per file, so
 * the prefix kept resetting, no chunk ever became covered, reads
 * waited forever and the network collapsed to ~19 KB/s while the
 * picture froze (both 2.1.3 recordings).
 *
 * The arbiter restores one owner without serializing reads:
 *
 * - A foreground read inside the live window shares it and never
 *   re-targets. Sequential playback and same-area connections
 *   coexist.
 * - A foreground read outside the window (a seek, a probe, the
 *   window edge) claims a new generation and is the only reader
 *   allowed to request the new window. Every older reader whose
 *   range is not covered is superseded: it must stop waiting and
 *   return empty promptly instead of fighting for the window.
 *   Returning empty ends its HTTP response; if the player still
 *   wants those bytes it reconnects and claims as the newest
 *   reader.
 * - A background read (read-ahead) outside the window never claims
 *   and never re-targets. It may only wait briefly for coverage
 *   the foreground window happens to provide, then give up. The
 *   foreground reader fetches the chunk itself when it arrives.
 * - Only the current generation may force re-request a stalled
 *   window (keep-alive / recovery), and only for the window it
 *   already owns — never a re-target to a stale position.
 */
internal class StreamWindowArbiter {

    /** One reader's right to use (and possibly request) the window. */
    data class Claim(
        val generation: Long,
        /** True when this claim moved the window; caller must request it once. */
        val mustRequest: Boolean,
        val windowOffset: Long,
        val windowEnd: Long
    )

    private val lock = Any()
    private var generation = 0L
    private var windowOffset = -1L
    private var windowEnd = -1L

    /**
     * Claims the window for a read of [count] bytes at [position].
     * Null means a background read outside the window: it must not
     * re-target the download, only wait for coverage or give up.
     */
    fun claim(
        position: Long,
        count: Long,
        totalSize: Long,
        background: Boolean
    ): Claim? = synchronized(lock) {
        if (windowOffset >= 0L &&
            position >= windowOffset &&
            position + count <= windowEnd
        ) {
            return Claim(generation, mustRequest = false, windowOffset, windowEnd)
        }
        if (background) return null
        val (offset, limit) = streamDownloadWindow(position, count, totalSize)
        generation++
        windowOffset = offset
        windowEnd = if (limit == 0L) totalSize else offset + limit
        Claim(generation, mustRequest = true, windowOffset, windowEnd)
    }

    /** True while no newer foreground reader has claimed the window. */
    fun isCurrent(claimGeneration: Long): Boolean =
        synchronized(lock) { claimGeneration == generation }

    /** The live window, or null before the first claim. */
    fun currentWindow(): Pair<Long, Long>? = synchronized(lock) {
        if (windowOffset < 0L) null else windowOffset to windowEnd
    }

    /** Current generation, for readers that only observe (recovery). */
    fun currentGeneration(): Long = synchronized(lock) { generation }
}
