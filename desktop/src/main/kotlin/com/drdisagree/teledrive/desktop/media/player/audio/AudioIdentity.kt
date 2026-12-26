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
     * Whether a (re)search is worth running at all. Delegates to
     * [LyricsSearchPolicy] (slice 5): the old rule let every
     * identity refinement re-search plain/no lyrics forever.
     */
    fun shouldSearch(
        existing: LyricsDocument?,
        searchedIdentities: Set<String>,
        identity: String,
        forceRetry: Boolean
    ): Boolean = LyricsSearchPolicy.decide(
        existing = existing,
        searchedIdentities = searchedIdentities,
        identity = identity,
        forceRetry = forceRetry,
        settled = null
    ) == LyricsSearchDecision.SEARCH
}

/**
 * The settled lyrics verdict for one file, persisted per fileId
 * (slice 5, D12/D43): what the search concluded, under which
 * identity, and whether the one refinement upgrade has been
 * spent. A revisit reads this instead of re-searching; manual
 * retry ("Search again") is the only door back to the network.
 */
data class LyricsSettledVerdict(
    val kind: Kind,
    val identity: String,
    val upgradeUsed: Boolean
) {
    enum class Kind { SYNCED, INSTRUMENTAL, PLAIN, NONE }

    /**
     * The single upgrade search: only a none/plain verdict, only
     * once, only when the identity genuinely refined (embedded
     * tags arriving after the filename-only pass). Synced and
     * instrumental verdicts are already the best answer.
     */
    fun canUpgradeTo(newIdentity: String): Boolean =
        !upgradeUsed &&
            (kind == Kind.NONE || kind == Kind.PLAIN) &&
            LyricsSearchPolicy.isRefinement(identity, newIdentity)

    companion object {
        fun of(
            document: LyricsDocument?,
            identity: String,
            upgradeUsed: Boolean
        ): LyricsSettledVerdict = LyricsSettledVerdict(
            kind = when {
                document == null -> Kind.NONE
                document.instrumental -> Kind.INSTRUMENTAL
                document.lines.isEmpty() -> Kind.NONE
                document.isSynced -> Kind.SYNCED
                else -> Kind.PLAIN
            },
            identity = identity,
            upgradeUsed = upgradeUsed
        )
    }
}

enum class LyricsSearchDecision { SEARCH, CACHE_ONLY, SKIP }

/**
 * When lyrics may be searched (slice 5, D12/D43). The identity
 * starts filename-derived and refines when embedded tags land;
 * the old rule treated every refinement as a fresh search, so
 * plain/no lyrics re-searched (and flashed "Searching…") on
 * every refinement and every revisit. Now: one search on the
 * first identity, at most one upgrade search on a genuine
 * refinement while the verdict is still none/plain, then the
 * verdict settles per fileId. Duration jitter (179s → 180s as
 * the engine settles) is not a refinement; duration becoming
 * known after an unknown-duration pass is, because matching is
 * keyed on length.
 */
object LyricsSearchPolicy {

    /** Identities are `normalize(title)|normalize(artist)|durationSec`. */
    fun isRefinement(previousIdentity: String, identity: String): Boolean {
        if (previousIdentity == identity) return false
        val before = previousIdentity.split('|')
        val after = identity.split('|')
        if (before.size < 3 || after.size < 3) {
            // Not the stamped shape: any change counts, once —
            // the budget in decide() still caps the total.
            return true
        }
        if (before[0] != after[0] || before[1] != after[1]) return true
        val beforeDuration = before[2].toLongOrNull() ?: 0L
        val afterDuration = after[2].toLongOrNull() ?: 0L
        return beforeDuration <= 0L && afterDuration > 0L
    }

    fun decide(
        existing: LyricsDocument?,
        searchedIdentities: Set<String>,
        identity: String,
        forceRetry: Boolean,
        settled: LyricsSettledVerdict?
    ): LyricsSearchDecision {
        if (forceRetry) return LyricsSearchDecision.SEARCH
        if (existing != null &&
            (existing.isSynced || existing.instrumental)
        ) {
            return LyricsSearchDecision.SKIP
        }
        if (settled != null) {
            // Settled synced/instrumental: network door shut.
            // A PLAIN verdict (2.1.25) is only a fallback: one
            // synced search per face session stays owed, with
            // the missed-cache stopping true-miss refetches.
            return if ((settled.canUpgradeTo(identity) ||
                settled.kind == LyricsSettledVerdict.Kind.PLAIN) &&
                identity !in searchedIdentities
            ) {
                LyricsSearchDecision.SEARCH
            } else if (existing == null) {
                LyricsSearchDecision.CACHE_ONLY
            } else {
                LyricsSearchDecision.SKIP
            }
        }
        if (identity in searchedIdentities) {
            return LyricsSearchDecision.SKIP
        }
        return when (searchedIdentities.size) {
            0 -> LyricsSearchDecision.SEARCH
            1 -> if (isRefinement(searchedIdentities.first(), identity)) {
                LyricsSearchDecision.SEARCH
            } else {
                LyricsSearchDecision.SKIP
            }
            // First search + one upgrade already ran this visit.
            else -> LyricsSearchDecision.SKIP
        }
    }

    /**
     * "Searching…" may only stand where no lyrics are showing:
     * an upgrade search runs silently behind the plain lyrics
     * already on screen and upgrades them in place.
     */
    fun showSearching(existing: LyricsDocument?): Boolean =
        existing == null ||
            (existing.lines.isEmpty() && !existing.instrumental)
}

/** What a previous press means (plan decision, slice 5). */
enum class PreviousAction { RESTART, GO_PREVIOUS, RESTART_AT_START }

/**
 * Previous past the first few seconds restarts the song; at or
 * under them it goes to the previous track. The position only
 * counts when the engine is confirmed to be reporting THIS
 * song — while the next address resolves, the position is the
 * old song's and must not turn W into a restart.
 */
fun audioPreviousAction(
    positionMs: Long,
    engineOwnsConfirmed: Boolean,
    hasPrevious: Boolean
): PreviousAction = when {
    engineOwnsConfirmed && positionMs > PREVIOUS_RESTART_MS ->
        PreviousAction.RESTART
    hasPrevious -> PreviousAction.GO_PREVIOUS
    else -> PreviousAction.RESTART_AT_START
}

const val PREVIOUS_RESTART_MS: Long = 3_000L
