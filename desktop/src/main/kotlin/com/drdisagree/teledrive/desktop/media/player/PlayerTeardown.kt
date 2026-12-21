package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.common.SafeLog
import java.util.IdentityHashMap
import java.util.concurrent.Executors
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer

/**
 * Per-player gate + detach registry and the one tracked
 * teardown path (2.1.9 crash C1), shared by [PlayerSession]
 * and [BackgroundPlayback] so a parked player's release obeys
 * exactly the same rules as a viewer's.
 *
 * Entries are tombstones: they stay after teardown with
 * released=true, so a late event-callback status read finds
 * the released gate and skips, instead of minting a fresh
 * unreleased gate for a freed player. One small entry per
 * native player ever created.
 */
internal object PlayerNativeGates {
    private class Entry(
        val gate: PlayerNativeGate,
        val detach: (EmbeddedMediaPlayer) -> Unit
    )

    private val entries = IdentityHashMap<MediaPlayer, Entry>()

    @Synchronized
    fun register(
        player: EmbeddedMediaPlayer,
        detach: (EmbeddedMediaPlayer) -> Unit
    ): PlayerNativeGate {
        val existing = entries[player]
        if (existing != null) return existing.gate
        val gate = PlayerNativeGate()
        entries[player] = Entry(gate, detach)
        return gate
    }

    @Synchronized
    fun gateFor(player: MediaPlayer): PlayerNativeGate =
        entries.getOrPut(player) {
            Entry(PlayerNativeGate()) {}
        }.gate

    @Synchronized
    internal fun detachFor(
        player: MediaPlayer
    ): ((EmbeddedMediaPlayer) -> Unit)? = entries[player]?.detach

    /** Bounded status read for event callbacks; null when busy/released. */
    fun <T> tryRead(player: MediaPlayer, block: () -> T): T? =
        gateFor(player).tryWithNative(EVENT_READ_TIMEOUT_MS, block)

    private const val EVENT_READ_TIMEOUT_MS = 100L
}

/**
 * Serialized, tracked native teardown on one dedicated thread:
 * detach listener + video surface first, then stop, then
 * release — all inside the player's gate, so release never
 * overlaps a gated native call and no callback can enter a
 * released player through the listener/surface. Completion is
 * registered with [PlayerTeardownTracker] before the work is
 * queued, so a new session's bounded wait sees it. If the gate
 * stays busy past the bound the player (and its dedicated
 * factory, via [VlcFactoryLifecycle] never hearing about it)
 * is leaked, never freed under live calls.
 */
internal object PlayerTeardown {
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "PlayerTeardown").apply { isDaemon = true }
    }

    private const val GATE_TIMEOUT_MS = 5_000L
    private const val TAG = "PlayerTeardown"

    fun retire(player: MediaPlayer, dedicatedFactory: MediaPlayerFactory?) {
        val gate = PlayerNativeGates.gateFor(player)
        val detach = PlayerNativeGates.detachFor(player)
        val tracked = PlayerTeardownTracker.register()
        SafeLog.d(TAG, "retire queued")
        runCatching {
            executor.execute {
                val freed = gate.teardown(GATE_TIMEOUT_MS) {
                    val embedded = player as? EmbeddedMediaPlayer
                    if (embedded != null && detach != null) {
                        runCatching { detach(embedded) }
                        SafeLog.d(TAG, "listener+surface detached")
                    }
                    runCatching { player.controls().stop() }
                    runCatching { player.release() }
                    SafeLog.d(TAG, "player released")
                }
                if (freed) {
                    if (dedicatedFactory != null) {
                        VlcFactoryLifecycle.onPlayerReleased(
                            dedicatedFactory, player
                        )
                    }
                } else {
                    SafeLog.w(
                        TAG,
                        "teardown gate busy past bound; " +
                            "leaking player instead of freeing it"
                    )
                }
                tracked.complete(freed)
            }
        }.onFailure {
            gate.markReleased()
            tracked.complete(false)
        }
        if (dedicatedFactory != null) {
            VlcFactoryLifecycle.retire(dedicatedFactory)
        }
    }
}
