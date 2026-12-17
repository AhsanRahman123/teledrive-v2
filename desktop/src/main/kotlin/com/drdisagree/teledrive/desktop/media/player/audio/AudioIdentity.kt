package com.drdisagree.teledrive.desktop.media.player.audio

/**
 * One song identity, one source of truth (2.1.3 field test: art,
 * title, lyrics and the queue highlight each belonged to a
 * different song, and clicking Lyrics switched the song).
 *
 * The identity is the playback session's (queue, current index,
 * generation). Every identity change bumps the generation in the
 * same state write, so any async work — a stream address being
 * resolved, cover art being fetched, lyrics being searched — can
 * carry a [SongToken] and discard its result when the token no
 * longer matches the session. Stale results never dress, cache
 * under, or evict anything for the song now playing.
 */
data class SongToken(val generation: Long, val fileId: String) {
    fun isCurrent(generation: Long, currentFileId: String?): Boolean =
        this.generation == generation && fileId == currentFileId
}

/**
 * What a player surface that (re)mounts carrying an "opened song"
 * may do to the session. A remount, a recomposition (the Lyrics
 * tab click), the mini player expanding, or the folder list
 * refreshing underneath must never restart or switch the playing
 * song; only clicking a different song is an explicit open.
 */
object AudioQueueReconcile {

    sealed interface Decision {
        /** Keep playing the current song; touch nothing. */
        data object KeepCurrent : Decision

        /** Keep the current song, adopt the refreshed queue,
         *  current index remapped to [newCurrentIndex]. */
        data class KeepCurrentWithQueue(val newCurrentIndex: Int) : Decision

        /** Explicit open: start the queue at [index]. */
        data class StartAt(val index: Int) : Decision
    }

    fun decide(
        sessionQueueIds: List<String>,
        sessionCurrentId: String?,
        lastOpenedId: String?,
        incomingQueueIds: List<String>,
        openedId: String,
        startIndex: Int,
        sessionQueueIsExplicit: Boolean = false
    ): Decision {
        if (incomingQueueIds.isEmpty()) return Decision.KeepCurrent
        val openedIndex = incomingQueueIds.indexOf(openedId)
            .takeIf { it >= 0 } ?: startIndex.coerceIn(0, incomingQueueIds.lastIndex)
        if (sessionCurrentId == null || sessionQueueIds.isEmpty()) {
            return Decision.StartAt(openedIndex)
        }
        // The surface is showing the song already playing (mini
        // expand, remount after next): never restart it.
        if (openedId == sessionCurrentId) {
            return if (incomingQueueIds == sessionQueueIds) {
                Decision.KeepCurrent
            } else {
                Decision.KeepCurrentWithQueue(
                    incomingQueueIds.indexOf(sessionCurrentId)
                )
            }
        }
        if (openedId == lastOpenedId) {
            // Same open as before, but playback has moved on
            // (next/previous/queue click). A remount or a folder
            // refresh must not drag it back to the opened song.
            // A playlist the user started from the queue panel is
            // not the folder queue: a folder refresh underneath
            // must not kill it either.
            if (sessionQueueIsExplicit &&
                incomingQueueIds != sessionQueueIds
            ) {
                return Decision.KeepCurrent
            }
            return if (incomingQueueIds == sessionQueueIds) {
                Decision.KeepCurrent
            } else if (sessionCurrentId in incomingQueueIds) {
                Decision.KeepCurrentWithQueue(
                    incomingQueueIds.indexOf(sessionCurrentId)
                )
            } else {
                Decision.StartAt(openedIndex)
            }
        }
        // A different song was clicked: that is the explicit open.
        return Decision.StartAt(openedIndex)
    }
}

/**
 * Engine state (embedded tags, duration, position) belongs to the
 * file the engine actually loaded, which lags the session while
 * the next song's address resolves. It may only dress the current
 * song when the two identities agree; otherwise the queue item's
 * own name and duration are the truth on screen.
 */
object EngineIdentity {

    fun tagsBelong(engineFileId: String?, currentFileId: String?): Boolean =
        engineFileId != null && engineFileId == currentFileId

    /**
     * The engine's tag/duration/position signature at the moment
     * the identity advanced. [engineFileId] is set optimistically
     * on a gapless/manual next (the entry is already loaded
     * behind the current track), but the engine keeps reporting
     * the PREVIOUS song's tags, duration and position until mpv
     * actually switches — trusting the flag alone dressed the
     * new song's centre title/album/bottom bar/lyrics in the old
     * song (2.1.6 next-track verdict: header and art advanced,
     * everything else stayed). The engine state only belongs to
     * the new song once its signature has moved off this
     * snapshot: different tags, a different duration, or the
     * position restarting near zero. Until then the queue
     * item's own name/duration are the truth on screen, exactly
     * like the not-yet-loaded case — one atomic switch, never a
     * straddle. A duplicate song with identical tags/duration
     * simply keeps its filename metadata, which is still its
     * own; the position restart confirms it in practice.
     */
    data class EngineSnapshot(
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val durationMs: Long = 0L,
        val positionMs: Long = 0L
    )

    fun engineConfirmed(
        snapshot: EngineSnapshot?,
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        positionMs: Long
    ): Boolean {
        // No snapshot: nothing was playing before, so whatever
        // the engine reports is this song's.
        val before = snapshot ?: return true
        if (title != before.title || artist != before.artist ||
            album != before.album
        ) {
            return true
        }
        if (durationMs > 0 && durationMs != before.durationMs) return true
        // The new track starts at its own beginning: a clear
        // position drop is the switch landing, even when tags and
        // duration match (a duplicate). The drop bar is small: with
        // the old 2s bar, Next pressed 1s into a duplicate never
        // confirmed and the position readout froze (bug hunt). A
        // resume point far ahead of the snapshot is likewise the
        // new track, not the old one continuing.
        if (before.positionMs > RESTART_DROP_MS &&
            positionMs < before.positionMs - RESTART_DROP_MS
        ) {
            return true
        }
        if (positionMs > before.positionMs + RESUME_JUMP_MS) {
            return true
        }
        // First load ever: the snapshot was empty and the engine
        // now knows a duration or is playing from the start.
        if (before.durationMs == 0L && before.title.isBlank() &&
            (durationMs > 0 || positionMs > 0)
        ) {
            return true
        }
        return false
    }

    private const val RESTART_DROP_MS = 500L
    private const val RESUME_JUMP_MS = 5_000L

    fun displayDurationMs(
        engineFileId: String?,
        currentFileId: String?,
        engineDurationMs: Long,
        queueDurationMs: Long
    ): Long = if (tagsBelong(engineFileId, currentFileId) &&
        engineDurationMs > 0
    ) {
        engineDurationMs
    } else {
        queueDurationMs
    }

    fun displayPositionMs(
        engineFileId: String?,
        currentFileId: String?,
        enginePositionMs: Long,
        resumedPositionMs: Long? = null
    ): Long = if (tagsBelong(engineFileId, currentFileId)) {
        enginePositionMs
    } else {
        // Before the engine owns the song, the session already
        // knows where it resumes: show that, matching the
        // "Resumed at …" banner, not 0:00 for a second (2.1.5).
        resumedPositionMs?.coerceAtLeast(0L) ?: 0L
    }
}

/**
 * Lyrics already found are never lost to a later, worse verdict
 * (2.1.3: synced lyrics showed, then "No lyrics found" replaced
 * them). A re-search may only upgrade what is showing.
 */
object LyricsDocumentMerge {

    private fun rank(document: LyricsDocument?): Int = when {
        document == null -> 0
        document.instrumental -> 3
        document.kind == LyricsKind.WORD -> 4
        document.kind == LyricsKind.LINE -> 3
        document.lines.isEmpty() -> 0
        else -> 1
    }

    fun keepBest(
        existing: LyricsDocument?,
        candidate: LyricsDocument?
    ): LyricsDocument? =
        if (rank(candidate) >= rank(existing)) candidate ?: existing else existing

    /**
     * Whether a (re)search is worth running at all. Synced lyrics
     * already showing end the matter until the user asks again;
     * plain lyrics may be upgraded once per new identity (tags
     * arriving after the filename-only pass); an identity already
     * searched is not searched again.
     */
    fun shouldSearch(
        existing: LyricsDocument?,
        searchedIdentities: Set<String>,
        identity: String,
        forceRetry: Boolean
    ): Boolean {
        if (forceRetry) return true
        if (existing != null && existing.isSynced) return false
        if (existing?.instrumental == true) return false
        return identity !in searchedIdentities
    }
}
