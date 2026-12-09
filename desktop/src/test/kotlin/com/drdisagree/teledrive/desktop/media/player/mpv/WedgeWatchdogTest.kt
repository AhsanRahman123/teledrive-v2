package com.drdisagree.teledrive.desktop.media.player.mpv

import org.junit.Assert.assertEquals
import org.junit.Test

class WedgeWatchdogTest {

    private fun sample(
        positionMs: Long,
        atMs: Long,
        playing: Boolean = true,
        pausedForCache: Boolean = false,
        cacheSpeed: Long = 3_000_000L,
        cacheSeconds: Double = 5.0
    ) = WedgeWatchdog.Sample(
        positionMs = positionMs,
        playing = playing,
        pausedForCache = pausedForCache,
        cacheSpeedBytesPerSec = cacheSpeed,
        demuxerCacheSeconds = cacheSeconds,
        atMs = atMs
    )

    @Test
    fun `wedged stream - data flowing, position frozen - recovers`() {
        val watchdog = WedgeWatchdog(stallWindowMs = 4_000L)
        watchdog.onLoadStarted()
        assertEquals(WedgeWatchdog.Decision.NONE, watchdog.onSample(sample(10_000, 0)))
        assertEquals(WedgeWatchdog.Decision.NONE, watchdog.onSample(sample(11_000, 1_000)))
        // Position freezes at 11_000 while data keeps flowing.
        assertEquals(WedgeWatchdog.Decision.NONE, watchdog.onSample(sample(11_000, 3_000)))
        assertEquals(WedgeWatchdog.Decision.RECOVER, watchdog.onSample(sample(11_000, 5_500)))
    }

    @Test
    fun `honest buffering is not a wedge`() {
        val watchdog = WedgeWatchdog(stallWindowMs = 4_000L)
        watchdog.onLoadStarted()
        watchdog.onSample(sample(10_000, 0))
        watchdog.onSample(sample(11_000, 1_000))
        // Paused-for-cache with an empty cache: a refill wait, not a wedge.
        val buffering = sample(
            11_000, 30_000,
            pausedForCache = true, cacheSpeed = 0L, cacheSeconds = 0.0
        )
        assertEquals(WedgeWatchdog.Decision.NONE, watchdog.onSample(buffering))
    }

    @Test
    fun `no data flowing is not the P3 wedge`() {
        val watchdog = WedgeWatchdog(stallWindowMs = 4_000L)
        watchdog.onLoadStarted()
        watchdog.onSample(sample(10_000, 0))
        val starved = sample(10_000, 60_000, cacheSpeed = 0L, cacheSeconds = 0.0)
        assertEquals(WedgeWatchdog.Decision.NONE, watchdog.onSample(starved))
    }

    @Test
    fun `paused playback never recovers`() {
        val watchdog = WedgeWatchdog(stallWindowMs = 4_000L)
        watchdog.onLoadStarted()
        watchdog.onSample(sample(10_000, 0, playing = false))
        assertEquals(
            WedgeWatchdog.Decision.NONE,
            watchdog.onSample(sample(10_000, 60_000, playing = false))
        )
    }

    @Test
    fun `recoveries are bounded per file`() {
        val watchdog = WedgeWatchdog(stallWindowMs = 1_000L, maxRecoveries = 2)
        watchdog.onLoadStarted()
        watchdog.onSample(sample(5_000, 0))
        watchdog.onSample(sample(6_000, 100))
        assertEquals(WedgeWatchdog.Decision.RECOVER, watchdog.onSample(sample(6_000, 2_000)))
        watchdog.onRecoveryStarted()
        // Still frozen after the first recovery: position advance clears
        // the recovering flag only when playback actually moves.
        watchdog.onSample(sample(6_000, 3_000))
        watchdog.onSample(sample(7_000, 3_100))
        assertEquals(WedgeWatchdog.Decision.RECOVER, watchdog.onSample(sample(7_000, 5_000)))
        watchdog.onRecoveryStarted()
        watchdog.onSample(sample(7_000, 7_000))
        watchdog.onSample(sample(8_000, 7_100))
        // Third wedge: budget exhausted, the file fails honestly.
        assertEquals(WedgeWatchdog.Decision.NONE, watchdog.onSample(sample(8_000, 30_000)))
        assertEquals(2, watchdog.recoveriesUsed())
    }

    @Test
    fun `new load resets the recovery budget`() {
        val watchdog = WedgeWatchdog(stallWindowMs = 1_000L, maxRecoveries = 1)
        watchdog.onLoadStarted()
        watchdog.onSample(sample(5_000, 0))
        watchdog.onSample(sample(6_000, 100))
        assertEquals(WedgeWatchdog.Decision.RECOVER, watchdog.onSample(sample(6_000, 2_000)))
        watchdog.onLoadStarted()
        watchdog.onSample(sample(1_000, 10_000))
        watchdog.onSample(sample(2_000, 10_100))
        assertEquals(WedgeWatchdog.Decision.RECOVER, watchdog.onSample(sample(2_000, 12_000)))
    }
}
