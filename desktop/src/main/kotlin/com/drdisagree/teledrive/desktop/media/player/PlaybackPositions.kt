package com.drdisagree.teledrive.desktop.media.player

import java.security.MessageDigest
import java.util.prefs.Preferences

/**
 * Resume-where-you-left-off per file (parity 145), for video and
 * audio alike. Positions live in a desktop prefs node keyed by a hash
 * of the file identity (TeleDrive file id when known, else the local
 * path), so streamed files resume across sessions too.
 *
 * A position is only worth resuming when it is past the opening
 * seconds and not effectively the end: near the end the entry is
 * cleared, so a finished file starts from the beginning next time.
 */
internal object PlaybackPositions {

    private val preferences: Preferences by lazy {
        Preferences.userRoot().node("com/drdisagree/teledrive/v2/playback-positions")
    }

    /** Saved position for [identity], or null when there is none worth resuming. */
    fun load(identity: String): Long? {
        if (identity.isBlank()) return null
        val raw = runCatching { preferences.get(keyOf(identity), null) }.getOrNull()
            ?: return null
        val parts = raw.split(':')
        val position = parts.getOrNull(0)?.toLongOrNull() ?: return null
        val duration = parts.getOrNull(1)?.toLongOrNull() ?: 0L
        return resumePositionMs(position, duration)
    }

    /**
     * Records [positionMs]. Opening seconds are ignored (never erase a
     * saved resume just because a track started), and reaching the
     * end clears the entry.
     */
    fun save(identity: String, positionMs: Long, durationMs: Long) {
        if (identity.isBlank()) return
        runCatching {
            when {
                positionMs < MIN_RESUME_MS -> Unit
                isEffectivelyEnded(positionMs, durationMs) -> {
                    preferences.remove(keyOf(identity))
                    preferences.flush()
                }
                else -> {
                    preferences.put(keyOf(identity), "$positionMs:$durationMs")
                    preferences.flush()
                }
            }
        }
    }

    /** Explicit restart: forget the saved position. */
    fun clear(identity: String) {
        if (identity.isBlank()) return
        runCatching {
            preferences.remove(keyOf(identity))
            preferences.flush()
        }
    }

    private fun keyOf(identity: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(identity.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    const val MIN_RESUME_MS = 5_000L
    const val END_MARGIN_MS = 10_000L
}

/** The position to seek to on open, or null to start from the beginning. */
internal fun resumePositionMs(positionMs: Long, durationMs: Long): Long? =
    positionMs.takeIf {
        it >= PlaybackPositions.MIN_RESUME_MS &&
            !isEffectivelyEnded(it, durationMs)
    }

internal fun isEffectivelyEnded(positionMs: Long, durationMs: Long): Boolean =
    durationMs > 0 && positionMs >= durationMs - PlaybackPositions.END_MARGIN_MS
