package com.drdisagree.teledrive.desktop.media.player.mpv

/**
 * The P3 binding rule, as a pure decision unit.
 *
 * P3 proved the current app can wedge under rapid seeking: the time label
 * responds and the streamer keeps downloading (~3 MB/s), but the picture
 * never advances, and only quitting the video recovered it. The new player
 * must recover by itself. This watchdog is fed periodic playback samples and
 * decides when the stream is wedged: the player says it is playing, data is
 * demonstrably flowing (read speed or a filled demuxer cache), yet the
 * position has not advanced for a sustained window.
 *
 * Recovery is bounded: at most [maxRecoveries] automatic reopens per loaded
 * file, so a genuinely broken file fails honestly instead of looping
 * forever. Buffering (paused-for-cache) is not a wedge — a player waiting
 * for data with an empty cache is the normal refill case P3 also measured.
 */
internal class WedgeWatchdog(
    private val stallWindowMs: Long = DEFAULT_STALL_WINDOW_MS,
    private val maxRecoveries: Int = DEFAULT_MAX_RECOVERIES
) {

    data class Sample(
        val positionMs: Long,
        val playing: Boolean,
        val pausedForCache: Boolean,
        val cacheSpeedBytesPerSec: Long,
        val demuxerCacheSeconds: Double,
        val atMs: Long
    )

    enum class Decision { NONE, RECOVER }

    private var lastPositionMs: Long = -1L
    private var lastAdvanceAtMs: Long = -1L
    private var recoveriesUsed: Int = 0
    private var recovering: Boolean = false

    /** A new file was loaded: all wedge state resets. */
    fun onLoadStarted() {
        lastPositionMs = -1L
        lastAdvanceAtMs = -1L
        recoveriesUsed = 0
        recovering = false
    }

    /** The engine performed a recovery reopen; the next advance clears it. */
    fun onRecoveryStarted() {
        recovering = true
    }

    fun onSample(sample: Sample): Decision {
        if (sample.positionMs >= 0 && sample.positionMs != lastPositionMs) {
            val advanced = lastPositionMs >= 0 && sample.positionMs > lastPositionMs
            lastPositionMs = sample.positionMs
            if (advanced) {
                lastAdvanceAtMs = sample.atMs
                recovering = false
            } else if (lastAdvanceAtMs < 0) {
                lastAdvanceAtMs = sample.atMs
            }
        }

        if (recovering) return Decision.NONE
        if (!sample.playing || sample.pausedForCache) {
            // Not playing (or honestly waiting on an empty cache): the
            // stall clock restarts from the next playing sample.
            lastAdvanceAtMs = sample.atMs
            return Decision.NONE
        }
        val dataFlowing = sample.cacheSpeedBytesPerSec > 0 || sample.demuxerCacheSeconds > 0.0
        if (!dataFlowing) {
            lastAdvanceAtMs = sample.atMs
            return Decision.NONE
        }
        if (lastAdvanceAtMs < 0) {
            lastAdvanceAtMs = sample.atMs
            return Decision.NONE
        }
        if (sample.atMs - lastAdvanceAtMs < stallWindowMs) return Decision.NONE
        if (recoveriesUsed >= maxRecoveries) return Decision.NONE

        recoveriesUsed++
        return Decision.RECOVER
    }

    fun recoveriesUsed(): Int = recoveriesUsed

    companion object {
        const val DEFAULT_STALL_WINDOW_MS = 4_000L
        const val DEFAULT_MAX_RECOVERIES = 3
    }
}
