package com.drdisagree.teledrive.desktop.media.player.audio

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.desktop.media.player.MediaKeyHub
import com.drdisagree.teledrive.desktop.media.player.PlaybackPositions
import com.drdisagree.teledrive.desktop.media.player.SleepTimer
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvEngine
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlaybackState
import com.drdisagree.teledrive.desktop.media.player.mpv.PlaybackOrder
import com.drdisagree.teledrive.desktop.media.player.mpv.RepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** One playable entry of the audio queue: a TeleDrive file. The actual
 *  stream/local address is resolved lazily through [AudioPlaybackService
 *  .mrlResolver] — the stream server serves one file at a time, so
 *  addresses are only minted for the current and the next track. */
data class AudioQueueItem(
    val fileId: String,
    val title: String,
    val durationMs: Long = 0L,
    /** The downloaded local copy's path, when this song is on the
     *  PC's disk — the vocal separator works from local copies and
     *  reports streamed-only songs honestly instead of pretending. */
    val localPath: String? = null
)

/** What a next/previous press actually did — never a silent
 *  no-op (slice 5, D10): queue ends are named outcomes with a
 *  notice the face/mini player shows. */
enum class AudioSwitchOutcome { SWITCHED, RESTARTED, QUEUE_END, NO_SESSION }

/** One transient word for the user (queue end / first song). */
data class AudioNotice(val seq: Long, val message: String)

/**
 * Play/pause toggle decision (2.1.9), pure for tests. The old
 * toggle flipped from the derived `playing` flag, which is false
 * while buffering/seeking/wedged — pressing pause un-paused, and
 * on an idle (failed-load) engine it no-opped forever. Now: flip
 * from the user's last intent when there is one (double presses
 * inside one 250 ms poll alternate), else from mpv's real `pause`
 * property; an idle/failed/finished engine reloads the track.
 */
internal enum class AudioToggleAction { PAUSE, RESUME, RELOAD }

internal fun audioToggleDecision(
    finished: Boolean,
    idle: Boolean,
    failed: Boolean,
    paused: Boolean,
    intendedPaused: Boolean?,
    loadInFlight: Boolean
): AudioToggleAction = when {
    finished || failed -> AudioToggleAction.RELOAD
    // Idle with no load on its way = the load died; reload. Idle
    // while a load is still resolving/starting is not death yet:
    // flip intent and let the load land with that intent.
    idle && !loadInFlight -> AudioToggleAction.RELOAD
    (intendedPaused ?: paused) -> AudioToggleAction.RESUME
    else -> AudioToggleAction.PAUSE
}

/**
 * Load watchdog decision (2.1.9, reshaped 2.1.10), pure for
 * tests. A load that never confirms is a failed track, in
 * either phase: the stream address never resolves
 * ([issuedElapsedMs] still null past the resolve deadline —
 * the old watchdog was armed only after the load was issued,
 * so a hanging resolve wedged on "Loading…" forever while
 * lyrics, resolving independently, loaded fine), or the
 * issued load goes idle / never confirms by its deadline.
 * Failure feeds [audioLoadRecoveryDecision]: bounded fresh
 * retries of the same song, then a plain error with Retry /
 * Skip — never an endless Loading, never a silent skip loop.
 */
internal enum class AudioLoadWatchdogAction { WAIT, CONFIRMED, FAILED }

// 6 s, not 2.5 (2.1.10 video evidence): a streamed switch
// sits idle in mpv while the HTTP stream primes, and the old
// grace declared playable tracks failed — "Couldn't play —
// skipping", then the same track played on retry.
internal const val AUDIO_LOAD_IDLE_GRACE_MS = 6_000L
internal const val AUDIO_LOAD_DEADLINE_MS = 15_000L
internal const val AUDIO_RESOLVE_DEADLINE_MS = 25_000L
internal const val AUDIO_RESOLVE_TIMEOUT_MS = 20_000L
internal const val AUDIO_PRELOAD_RESOLVE_TIMEOUT_MS = 5_000L
internal const val AUDIO_STALL_TIMEOUT_MS = 25_000L

internal fun audioLoadWatchdogDecision(
    confirmed: Boolean,
    idle: Boolean,
    intendedPaused: Boolean,
    resolveElapsedMs: Long,
    issuedElapsedMs: Long?
): AudioLoadWatchdogAction = when {
    confirmed -> AudioLoadWatchdogAction.CONFIRMED
    // The user paused the loading track: never fail away from a
    // song they are holding; wait for their play press.
    intendedPaused -> AudioLoadWatchdogAction.WAIT
    issuedElapsedMs == null ->
        if (resolveElapsedMs >= AUDIO_RESOLVE_DEADLINE_MS) {
            AudioLoadWatchdogAction.FAILED
        } else {
            AudioLoadWatchdogAction.WAIT
        }
    idle && issuedElapsedMs >= AUDIO_LOAD_IDLE_GRACE_MS ->
        AudioLoadWatchdogAction.FAILED
    issuedElapsedMs >= AUDIO_LOAD_DEADLINE_MS ->
        AudioLoadWatchdogAction.FAILED
    else -> AudioLoadWatchdogAction.WAIT
}

/** Why a song would not load, named for the log and the error
 *  card's plain words. */
internal enum class AudioLoadFailureKind {
    RESOLVE_FAILED, LOAD_TIMEOUT, STALLED,
    ENGINE_UNAVAILABLE, NO_RESOLVER
}

internal enum class AudioLoadRecoveryAction { RETRY_FRESH, SHOW_ERROR }

/** Fresh-resolve retries of the same song before the error
 *  card: attempts 1..3 total, then the user decides. */
internal const val AUDIO_MAX_LOAD_RETRIES = 2

internal fun audioLoadRecoveryDecision(
    failedAttempt: Int,
    kind: AudioLoadFailureKind
): AudioLoadRecoveryAction = when (kind) {
    // Retrying cannot conjure an engine or a host resolver;
    // the error card's Retry is the door once one exists.
    AudioLoadFailureKind.ENGINE_UNAVAILABLE,
    AudioLoadFailureKind.NO_RESOLVER ->
        AudioLoadRecoveryAction.SHOW_ERROR
    else ->
        if (failedAttempt <= AUDIO_MAX_LOAD_RETRIES) {
            AudioLoadRecoveryAction.RETRY_FRESH
        } else {
            AudioLoadRecoveryAction.SHOW_ERROR
        }
}

/**
 * Stall attempt after sustained progress (G5): a song that
 * played 30 s+ is plainly playable, so a later stall restarts
 * the bounded attempts instead of inheriting the original
 * load's attempt count toward the error card.
 */
internal fun audioStallAttempt(
    attempt: Int,
    progressSinceConfirmMs: Long
): Int = if (progressSinceConfirmMs >= 30_000L) 1 else attempt

/** The plain error the face shows instead of Loading forever. */
internal data class AudioLoadError(
    val fileId: String,
    val title: String,
    val message: String,
    val hasNext: Boolean
)

internal fun audioLoadErrorMessage(
    title: String,
    kind: AudioLoadFailureKind
): String = when (kind) {
    AudioLoadFailureKind.ENGINE_UNAVAILABLE ->
        "The music player engine is not available on this PC, " +
            "so \"$title\" cannot play here."
    AudioLoadFailureKind.NO_RESOLVER ->
        "\"$title\" could not be opened from here. " +
            "Open the song again, or skip to the next one."
    else ->
        "\"$title\" could not be loaded. Check your connection, " +
            "then try again — or skip to the next song."
}

/**
 * Stall decision (2.1.10), pure for tests: a confirmed load
 * whose position has not moved for [AUDIO_STALL_TIMEOUT_MS]
 * while the user wants it playing is wedged (mpv cache-paused
 * on a starved stream at 0:00 read as "Loading…" forever —
 * the old watchdog stood down at confirmation). Near the end
 * of the track the ended handler owns the transition.
 */
internal fun audioStallDecision(
    msSinceProgress: Long,
    intendedPaused: Boolean,
    finished: Boolean,
    positionMs: Long,
    durationMs: Long
): Boolean =
    !intendedPaused && !finished &&
        msSinceProgress >= AUDIO_STALL_TIMEOUT_MS &&
        (durationMs <= 0L || positionMs < durationMs - 1_500L)

/**
 * Play/pause glyph truth (2.1.9): intent first (a press shows at
 * once), else mpv's real pause property; never the derived
 * `playing` flag, which read false while buffering and made the
 * icon disagree with the engine. Idle/finished always show play
 * (the spinner-while-loading rule in the button is unchanged).
 */
internal fun audioGlyphPlaying(
    paused: Boolean,
    idle: Boolean,
    intendedPaused: Boolean?,
    finished: Boolean
): Boolean = !finished && !idle && !(intendedPaused ?: paused)

internal data class AudioSessionState(
    val queue: List<AudioQueueItem> = emptyList(),
    val currentIndex: Int = -1,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val finished: Boolean = false,
    /** Effects (spec §7.1), composed into one filter chain. */
    val effectPreset: AudioEffectPreset = AudioEffectPreset.FLAT,
    val savedPresetName: String? = null,
    val karaokeQuick: Boolean = false,
    val pitchPercent: Int = 100,
    /** Sleep timer (parity 165): minutes or end-of-track. */
    val sleepTimer: SleepTimer = SleepTimer.Off,
    /** Wall-clock deadline for a minutes sleep timer, so the
     *  player can show the remaining time counting down (his
     *  2.1.6 verdict: the timer was set but nowhere visible).
     *  Null for Off / EndOfTrack. */
    val sleepDeadlineMs: Long? = null,
    /** Set when playback resumed mid-track (parity 145), for the restart offer. */
    val resumedPositionMs: Long? = null,
    /**
     * Song identity generation (2.1.3): bumped in the same state
     * write as every current-song change. Async work carries a
     * [SongToken] of (generation, fileId) and discards its result
     * when the token no longer matches — a slow stream resolve,
     * cover fetch or lyrics search for the previous song can
     * never dress or cache under the song now playing.
     */
    val generation: Long = 0L,
    /**
     * The file the engine has actually loaded. Engine tags,
     * duration and position belong to this file, which lags the
     * current song while its address resolves; they may only be
     * shown for the current song when the two agree. Null while
     * a load is in flight.
     */
    val engineFileId: String? = null,
    /**
     * The engine signature captured when the identity last
     * advanced, and whether the engine has since proven it is
     * reporting THIS song (see [EngineIdentity.engineConfirmed]).
     * Tags/duration/position may only dress the current song
     * when [engineConfirmed] is true; until then the queue
     * item's own name/duration show, so a next press switches
     * every surface in one frame instead of straddling two
     * songs (2.1.6).
     */
    val engineSnapshot: EngineIdentity.EngineSnapshot? = null,
    val engineConfirmed: Boolean = true,
    /**
     * Set when the current song exhausted its bounded fresh
     * retries (2.1.10): the face shows this plain error with
     * Retry / Skip instead of Loading forever. Cleared by any
     * identity advance; lyrics keep showing beside it — they
     * never mask the failure.
     */
    val loadError: AudioLoadError? = null
) {
    val currentItem: AudioQueueItem? get() = queue.getOrNull(currentIndex)
    val hasSession: Boolean get() = queue.isNotEmpty() && currentIndex >= 0
    val token: SongToken? get() = currentItem?.let { SongToken(generation, it.fileId) }
}

/**
 * The desktop audio player session (Phase 5 workstream B).
 *
 * This service — not a composable — owns the headless libmpv engine,
 * so the song keeps playing when the player surface closes
 * (background playback, spec §7.1) and the mini player in the shell
 * can always reach it again. It is a process-lifetime singleton: the
 * §0.7 viewer-session seam still governs the *preview surface*, but
 * the audio pipeline's owner is this service, and a surface closing
 * never destroys it. Only an explicit stop (the mini player's close
 * button) ends the session.
 *
 * Gapless: the engine's playlist always holds [current, next], where
 * "next" is chosen by the same [PlaybackOrder] the video player uses
 * (queue order reuse). When mpv advances to position 1 by itself, the
 * service shifts the window: the finished head is removed and the
 * following track is appended — the advance itself never reloads.
 */
internal class AudioPlaybackService internal constructor(
    private val engineFactory: () -> MpvEngine?
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _session = MutableStateFlow(AudioSessionState())
    val session: StateFlow<AudioSessionState> = _session.asStateFlow()

    private val _engineState = MutableStateFlow(MpvPlaybackState())
    val engineState: StateFlow<MpvPlaybackState> = _engineState.asStateFlow()

    private val _notice = MutableStateFlow<AudioNotice?>(null)
    val notice: StateFlow<AudioNotice?> = _notice.asStateFlow()
    private var noticeSeq = 0L

    private var lastNoticeAtMs = 0L
    private var lastNoticeMessage: String? = null

    private fun publishNotice(message: String) {
        // Holding E at the queue end auto-repeats: the word
        // stands, it does not re-publish ten times a second.
        val now = System.currentTimeMillis()
        if (message == lastNoticeMessage &&
            now - lastNoticeAtMs < 1_000L
        ) {
            return
        }
        lastNoticeAtMs = now
        lastNoticeMessage = message
        noticeSeq++
        _notice.value = AudioNotice(noticeSeq, message)
        SafeLog.d(TAG, "notice: $message")
    }

    // Switch→playing instrumentation (slice 5): identity advance
    // stamps the start; the first engine state that is both
    // confirmed as this song and playing logs the elapsed time
    // and whether the address was streamed or local, so his PC
    // test produces numbers instead of impressions.
    @Volatile
    private var switchStartedAtMs: Long = 0L
    @Volatile
    private var switchToken: SongToken? = null
    @Volatile
    private var switchKind: String = "unknown"

    private fun stampSwitch(token: SongToken) {
        switchStartedAtMs = System.currentTimeMillis()
        switchToken = token
        switchKind = "unknown"
    }

    private fun noteSwitchPlaying(state: MpvPlaybackState) {
        val token = switchToken ?: return
        if (!state.playing) return
        val session = _session.value
        if (!session.engineConfirmed) return
        if (!token.isCurrent(session.generation, session.currentItem?.fileId)) {
            return
        }
        val elapsed = System.currentTimeMillis() - switchStartedAtMs
        SafeLog.d(
            TAG,
            "switch->playing ${elapsed}ms kind=$switchKind " +
                "file=${token.fileId}"
        )
        switchToken = null
    }

    private var engine: MpvEngine? = null
    /** Guards every identity transition (queue/current/generation/
     *  pending-next) so UI clicks, the gapless watcher and the
     *  ended callback can never interleave into two songs. */
    private val identityLock = Any()
    /** The song the player surface last explicitly opened; a
     *  remount carrying the same open must not reset playback. */
    private var lastOpenedId: String? = null
    /** The queue came from an explicit play (a saved playlist),
     *  not from the folder the surface is showing. */
    private var explicitQueue = false
    private var order: PlaybackOrder = PlaybackOrder(0)
    private var pendingNextIndex: Int? = null
    private var pendingNextMrl: String? = null
    private var watchersStarted = false
    /** The user's last play/pause intent; null = follow mpv's real
     *  pause property. Reset to playing on every track advance. */
    private val _intendedPaused = MutableStateFlow<Boolean?>(null)
    val intendedPaused: StateFlow<Boolean?> = _intendedPaused.asStateFlow()
    private var loadWatchdogJob: Job? = null
    /** When the current load was handed to the engine (0 = none),
     *  so toggle can tell a dying load from one still starting. */
    @Volatile
    private var loadIssuedAtMs: Long = 0L
    /** Which song's load was last handed to the engine, so the
     *  watchdog can tell the resolve phase from the load phase. */
    @Volatile
    private var loadIssuedToken: SongToken? = null
    private var sleepJob: Job? = null
    private var unregisterMediaKeys: (() -> Unit)? = null
    /** Resume seek waiting for the engine to know the track's duration. */
    private var pendingResume: Pair<String, Long>? = null
    private var lastSavedPosition: Pair<String, Long>? = null

    /**
     * Resolves a queued file's playable address. The host (preview /
     * DirectLook) registers this: local files resolve to their path,
     * streamed files to a freshly served stream-server URL. Kept after
     * the host surface closes — that is what lets a background queue
     * advance to its next track.
     *
     * [preload] marks the gapless next-track lookup: the stream server
     * serves one file at a time, so a host must answer null for a
     * streamed preload rather than disturb the playing track's stream;
     * the service then advances at the track's end instead (a short
     * reload, not true gapless). Local files answer their path either
     * way, so local queues are truly gapless.
     *
     * [forceFresh] marks a load-failure retry (2.1.10): a streamed
     * host must mint a fresh stream (new byte source), not reuse
     * the wedged/expired one the failed attempt was handed.
     */
    /** Address of the track now loaded, for stream-head cover art. */
    @Volatile
    var currentMrl: String? = null
        private set

    /** Which song [currentMrl] addresses; cover art from the
     *  stream head is only read when this is the current song. */
    @Volatile
    var currentMrlFileId: String? = null
        private set

    @Volatile
    var mrlResolver: (suspend (fileId: String, preload: Boolean, forceFresh: Boolean) -> String?)? = null

    val available: Boolean get() = MpvPlayback.available

    /**
     * How many full player surfaces are on screen right now
     * (preview pane, expanded dialog). The shell's mini player
     * must stand down while one is: field-test problem 20 was
     * the mini pill rendering over the full player's own bottom
     * bar — two control sets at one place, overlapping and
     * cutting each other. Controls live in exactly one place at
     * a time: the full face while it is open, the mini bar
     * otherwise. Counted, not boolean, so overlapping surfaces
     * (dialog over preview) cannot unregister each other.
     */
    private val _fullPlayerSurfaces = MutableStateFlow(0)
    val fullPlayerSurfaces: StateFlow<Int> = _fullPlayerSurfaces.asStateFlow()

    fun registerFullPlayerSurface() {
        _fullPlayerSurfaces.value += 1
    }

    fun unregisterFullPlayerSurface() {
        _fullPlayerSurfaces.value =
            (_fullPlayerSurfaces.value - 1).coerceAtLeast(0)
    }

    /**
     * Leave-stop with a handover grace (G6): replace-order
     * navigation disposes the old surface before the new one
     * mounts, so an immediate stop killed the song the new
     * surface was opening. Wait briefly; if a surface is back,
     * it owns playback and nothing stops.
     */
    fun scheduleStopIfNoSurface() {
        scope.launch {
            delay(700L)
            if (_fullPlayerSurfaces.value == 0) stop()
        }
    }

    /**
     * The full face's lyrics/queue panel geometry, published by
     * the face so the preview shell can keep its side arrows out
     * of the panel region (2.1.5: the right arrow sat on the
     * lyrics column for many builds because the shell knew
     * nothing about the panel). The shell only reads this on an
     * audio page; the face republishes on mount and on every
     * panel change, so a stale value never outlives the page.
     */
    data class AudioFacePanelState(
        val open: Boolean = true,
        val modal: Boolean = false,
        val widthDp: Int = 400
    )

    private val _audioFacePanel = MutableStateFlow(AudioFacePanelState())
    val audioFacePanel: StateFlow<AudioFacePanelState> =
        _audioFacePanel.asStateFlow()

    fun publishAudioFacePanel(open: Boolean, modal: Boolean, widthDp: Int) {
        _audioFacePanel.value = AudioFacePanelState(open, modal, widthDp)
    }

    private fun ensureEngine(): MpvEngine? {
        engine?.let { return it }
        val created = engineFactory() ?: return null
        engine = created
        created.onEnded = { onEngineEnded() }
        created.startHeadless()
        if (!watchersStarted) {
            watchersStarted = true
            scope.launch {
                created.state.collect { state ->
                    _engineState.value = state
                    confirmEngineIdentity(state)
                    noteSwitchPlaying(state)
                    onEngineStateForResume(state)
                }
            }
            scope.launch {
                created.state.map { it.playlistPos }.distinctUntilChanged()
                    .collect { pos -> if (pos == 1) onGaplessAdvance() }
            }
            scope.launch {
                created.state.map { it.recoveries }.distinctUntilChanged()
                    .collect { count -> if (count > 0) onEngineRecovered() }
            }
        }
        return created
    }

    /**
     * Resume bookkeeping (parity 145): persist the playing position
     * as it moves (throttled), and apply a pending resume seek once
     * the engine knows the duration.
     */
    private fun onEngineStateForResume(state: MpvPlaybackState) {
        val session = _session.value
        val item = session.currentItem ?: return
        // The engine may still be playing the previous song while
        // the next address resolves: its position is not this
        // song's position and must never be saved under it.
        if (session.engineFileId != item.fileId) return
        if (!session.engineConfirmed) return
        val pending = pendingResume
        if (pending != null && pending.first == item.fileId) {
            if (state.durationMs > 0) {
                pendingResume = null
                if (pending.second < state.durationMs) {
                    engine?.seekTo(pending.second)
                    _session.value = _session.value.copy(
                        resumedPositionMs = pending.second
                    )
                }
            }
            return
        }
        if (state.positionMs <= 0) return
        val last = lastSavedPosition
        if (last != null && last.first == item.fileId &&
            kotlin.math.abs(state.positionMs - last.second) < POSITION_SAVE_STEP_MS &&
            !state.ended
        ) {
            return
        }
        lastSavedPosition = item.fileId to state.positionMs
        PlaybackPositions.save(item.fileId, state.positionMs, state.durationMs)
    }

    /** Restart offer accepted: back to the beginning, resume forgotten. */
    fun restartCurrent() {
        val item = _session.value.currentItem ?: return
        PlaybackPositions.clear(item.fileId)
        pendingResume = null
        lastSavedPosition = null
        _session.value = _session.value.copy(resumedPositionMs = null)
        ensureEngine()?.seekTo(0)
    }

    fun dismissResumeNotice() {
        _session.value = _session.value.copy(resumedPositionMs = null)
    }

    /**
     * Arms/clears the sleep timer. Minutes pause after the delay;
     * end-of-track drops the preloaded next track and the repeat-one
     * loop so playback truly stops at this track's end.
     */
    fun setSleepTimer(timer: SleepTimer) {
        sleepJob?.cancel()
        sleepJob = null
        _session.value = _session.value.copy(
            sleepTimer = timer,
            sleepDeadlineMs = (timer as? SleepTimer.Minutes)?.let {
                System.currentTimeMillis() + it.minutes * 60_000L
            }
        )
        when (timer) {
            SleepTimer.Off -> {
                ensureEngine()?.setLoopFile(
                    _session.value.repeatMode == RepeatMode.ONE
                )
                _session.value.token?.let { token ->
                    scope.launch { refreshNext(token) }
                }
            }
            is SleepTimer.Minutes -> {
                sleepJob = scope.launch {
                    delay(timer.minutes * 60_000L)
                    _intendedPaused.value = true
                    ensureEngine()?.setPaused(true)
                    _session.value = _session.value.copy(
                        sleepTimer = SleepTimer.Off,
                        sleepDeadlineMs = null
                    )
                }
            }
            SleepTimer.EndOfTrack -> {
                ensureEngine()?.setLoopFile(false)
                val engine = engine
                if (engine != null && _engineState.value.playlistCount > 1 &&
                    _engineState.value.playlistPos == 0
                ) {
                    engine.playlistRemove(1)
                    pendingNextIndex = null
                }
            }
        }
    }

    // -- Queue control. --

    /**
     * A player surface (re)mounted carrying [openedFileId] and the
     * folder queue. This is the only entry a surface may use: it
     * decides under the identity lock whether this is an explicit
     * open of a different song or merely a remount / recomposition
     * / folder refresh, which must never switch or restart the
     * playing song (2.1.3: clicking Lyrics switched the song, and
     * next/previous were dragged back to the opened song).
     */
    fun ensureQueue(
        items: List<AudioQueueItem>,
        startIndex: Int,
        openedFileId: String
    ) {
        if (items.isEmpty()) return
        synchronized(identityLock) {
            val state = _session.value
            when (val decision = AudioQueueReconcile.decide(
                sessionQueueIds = state.queue.map { it.fileId },
                sessionCurrentId = state.currentItem?.fileId,
                lastOpenedId = lastOpenedId,
                incomingQueueIds = items.map { it.fileId },
                openedId = openedFileId,
                startIndex = startIndex,
                sessionQueueIsExplicit = explicitQueue
            )) {
                AudioQueueReconcile.Decision.KeepCurrent -> {
                    if (openedFileId == state.currentItem?.fileId) {
                        lastOpenedId = openedFileId
                    }
                }
                is AudioQueueReconcile.Decision.KeepCurrentWithQueue -> {
                    // Same song, refreshed folder: adopt the queue,
                    // remap the index, keep the generation — art,
                    // lyrics and the engine load stay valid. Only
                    // the preloaded next entry may be wrong now.
                    order = PlaybackOrder(items.size).also {
                        it.shuffle = state.shuffle
                        it.repeatMode = state.repeatMode
                    }
                    _session.value = state.copy(
                        queue = items,
                        currentIndex = decision.newCurrentIndex
                    )
                    if (openedFileId == state.currentItem?.fileId) {
                        lastOpenedId = openedFileId
                    }
                    resyncNextLocked()
                }
                is AudioQueueReconcile.Decision.StartAt -> {
                    lastOpenedId = openedFileId
                    explicitQueue = false
                    startQueueLocked(items, decision.index)
                }
            }
        }
    }

    /** Explicit play of a whole queue (a saved playlist). */
    fun playQueue(items: List<AudioQueueItem>, startIndex: Int) {
        if (items.isEmpty()) return
        synchronized(identityLock) {
            explicitQueue = true
            startQueueLocked(
                items, startIndex.coerceIn(0, items.lastIndex)
            )
        }
    }

    /** Caller holds [identityLock]. */
    private fun startQueueLocked(items: List<AudioQueueItem>, start: Int) {
        _intendedPaused.value = false
        val previous = _session.value
        order = PlaybackOrder(items.size).also {
            it.shuffle = previous.shuffle
            it.repeatMode = previous.repeatMode
        }
        pendingNextIndex = null
        pendingNextMrl = null
        val generation = previous.generation + 1
        _session.value = previous.copy(
            queue = items,
            currentIndex = start,
            finished = false,
            generation = generation,
            engineFileId = null,
            engineSnapshot = engineSnapshotNow(),
            engineConfirmed = false,
            resumedPositionMs = null,
            loadError = null
        )
        if (unregisterMediaKeys == null) {
            unregisterMediaKeys = MediaKeyHub.register(
                this,
                MediaKeyHub.Handlers(
                    onPlayPause = { togglePlay() },
                    onNext = { next() },
                    onPrevious = { previous() },
                    onStop = { stop() }
                )
            )
        }
        val token = SongToken(generation, items[start].fileId)
        stampSwitch(token)
        scope.launch { loadWindow(start, token) }
    }

    /**
     * Moves the identity to [index] in one state write: index,
     * generation and engine ownership change together, so the
     * title, queue highlight, art and lyrics can never straddle
     * two songs. Caller holds [identityLock]; returns the token
     * async work for the new song must carry.
     */
    private fun advanceIdentityLocked(
        index: Int,
        engineFileId: String? = null
    ): SongToken {
        // A switch lands playing (D11/D37): intent follows.
        _intendedPaused.value = false
        val state = _session.value
        val generation = state.generation + 1
        _session.value = state.copy(
            currentIndex = index,
            finished = false,
            generation = generation,
            engineFileId = engineFileId,
            engineSnapshot = engineSnapshotNow(),
            engineConfirmed = false,
            resumedPositionMs = null,
            loadError = null
        )
        return SongToken(generation, state.queue[index].fileId)
            .also { stampSwitch(it) }
    }

    /** Keeps the session (same queue) but restarts at [index] — a
     *  click on a queue row. */
    fun jumpTo(index: Int) {
        synchronized(identityLock) {
            val state = _session.value
            if (index !in state.queue.indices) return
            order.resetShuffleHistory()
            pendingNextIndex = null
            pendingNextMrl = null
            val token = advanceIdentityLocked(index)
            scope.launch { loadWindow(index, token) }
        }
    }

    fun next(): AudioSwitchOutcome {
        synchronized(identityLock) {
            val state = _session.value
            if (!state.hasSession) return AudioSwitchOutcome.NO_SESSION
            // Peek first: the preloaded entry was peeked, not
            // consumed, so manual next lands on that same track;
            // commit exactly once below (2.1.9 shuffle-skip fix).
            val target = order.onNextPeek(state.currentIndex) ?: run {
                // Queue end with repeat off: say so, never a
                // silent dead press (D10).
                publishNotice("Last song in the queue")
                return AudioSwitchOutcome.QUEUE_END
            }
            order.commitAdvance(state.currentIndex, target)
            if (target == pendingNextIndex) {
                // Already loaded behind the current track. The
                // identity moves NOW, in the same write as the
                // generation — never left for the playlist-position
                // watcher, whose distinct-until-changed stream can
                // miss the move and leave the title on the old song
                // while the audio moved on (2.1.3). The watcher
                // then finds no pending entry and stands down.
                val targetItem = state.queue[target]
                currentMrl = pendingNextMrl
                currentMrlFileId = targetItem.fileId
                pendingNextIndex = null
                pendingNextMrl = null
                val token = advanceIdentityLocked(
                    target, engineFileId = targetItem.fileId
                )
                switchKind = if (
                    currentMrl?.startsWith("http") == true
                ) {
                    "streamed"
                } else {
                    "local-preloaded"
                }
                ensureEngine()?.playlistPlayIndex(1)
                loadIssuedAtMs = System.currentTimeMillis()
                loadIssuedToken = token
                armLoadWatchdog(token, targetItem, target, attempt = 1)
                shiftWindowLocked(target, token)
            } else {
                pendingNextIndex = null
                pendingNextMrl = null
                val token = advanceIdentityLocked(target)
                scope.launch { loadWindow(target, token) }
            }
            return AudioSwitchOutcome.SWITCHED
        }
    }

    fun previous(): AudioSwitchOutcome {
        val state = _session.value
        if (!state.hasSession) return AudioSwitchOutcome.NO_SESSION
        // Past the first few seconds, "previous" restarts the
        // song; at or under them it goes back (plan decision).
        // The position only counts when the engine is confirmed
        // to be reporting THIS song — while the next address
        // resolves it is still the old song's position, and
        // reading it turned W into a restart instead of a switch.
        val target = synchronized(identityLock) {
            order.onPrevious(_session.value.currentIndex)
        }
        return when (
            audioPreviousAction(
                positionMs = _engineState.value.positionMs,
                engineOwnsConfirmed = state.engineConfirmed &&
                    state.engineFileId == state.currentItem?.fileId,
                hasPrevious = target != null
            )
        ) {
            PreviousAction.RESTART -> {
                ensureEngine()?.seekTo(0)
                AudioSwitchOutcome.RESTARTED
            }
            PreviousAction.GO_PREVIOUS -> {
                // Not jumpTo: that resets the shuffle history,
                // so W in shuffle forgot what played before and
                // the next E could not return (2.1.10).
                // commitPrevious unwinds exactly one step.
                synchronized(identityLock) {
                    val current = _session.value
                    if (target!! in current.queue.indices) {
                                    order.commitPrevious(
                            current.currentIndex, target
                        )
                        pendingNextIndex = null
                        pendingNextMrl = null
                        val token = advanceIdentityLocked(target)
                        scope.launch { loadWindow(target, token) }
                    }
                }
                AudioSwitchOutcome.SWITCHED
            }
            PreviousAction.RESTART_AT_START -> {
                ensureEngine()?.seekTo(0)
                publishNotice("First song in the queue")
                AudioSwitchOutcome.RESTARTED
            }
        }
    }

    fun moveItem(from: Int, to: Int) {
        synchronized(identityLock) {
            val state = _session.value
            if (from !in state.queue.indices ||
                to !in state.queue.indices || from == to
            ) return
            val queue = state.queue.toMutableList()
            val item = queue.removeAt(from)
            queue.add(to, item)
            val newCurrent = when {
                state.currentIndex == from -> to
                from < state.currentIndex && to >= state.currentIndex ->
                    state.currentIndex - 1
                from > state.currentIndex && to <= state.currentIndex ->
                    state.currentIndex + 1
                else -> state.currentIndex
            }
            order = PlaybackOrder(queue.size).also {
                it.shuffle = state.shuffle
                it.repeatMode = state.repeatMode
            }
            // Same song: generation and engine ownership stand.
            _session.value = state.copy(
                queue = queue, currentIndex = newCurrent
            )
            // Reordering never restarts the playing track: only the
            // preloaded next entry is rebuilt.
            resyncNextLocked()
        }
    }

    fun removeItem(index: Int) {
        synchronized(identityLock) {
            val state = _session.value
            if (index !in state.queue.indices) return
            val queue = state.queue.filterIndexed { i, _ -> i != index }
            if (queue.isEmpty()) {
                stop()
                return
            }
            val newCurrent = when {
                index < state.currentIndex -> state.currentIndex - 1
                index == state.currentIndex -> minOf(index, queue.lastIndex)
                else -> state.currentIndex
            }
            order = PlaybackOrder(queue.size).also {
                it.shuffle = state.shuffle
                it.repeatMode = state.repeatMode
            }
            if (index == state.currentIndex) {
                pendingNextIndex = null
                pendingNextMrl = null
                _session.value = state.copy(queue = queue)
                val token = advanceIdentityLocked(newCurrent)
                scope.launch { loadWindow(newCurrent, token) }
            } else {
                _session.value = state.copy(
                    queue = queue, currentIndex = newCurrent
                )
                resyncNextLocked()
            }
        }
    }

    /** Drops the preloaded next entry (it may no longer be the right
     *  one after a queue edit) and preloads the correct one.
     *  Caller holds [identityLock]. */
    private fun resyncNextLocked() {
        pendingNextIndex = null
        pendingNextMrl = null
        val engine = engine ?: return
        if (_engineState.value.playlistCount > 1 &&
            _engineState.value.playlistPos == 0
        ) {
            engine.playlistRemove(1)
        }
        val token = _session.value.token ?: return
        scope.launch { refreshNext(token) }
    }

    fun appendItem(item: AudioQueueItem) {
        synchronized(identityLock) {
            val state = _session.value
            val queue = state.queue + item
            order = PlaybackOrder(queue.size).also {
                it.shuffle = state.shuffle
                it.repeatMode = state.repeatMode
            }
            _session.value = state.copy(queue = queue)
            val token = _session.value.token ?: return
            scope.launch { refreshNext(token) }
        }
    }

    fun setShuffle(shuffle: Boolean) {
        synchronized(identityLock) {
            order.shuffle = shuffle
            _session.value = _session.value.copy(shuffle = shuffle)
            resyncNextLocked()
        }
    }

    fun setRepeatMode(mode: RepeatMode) {
        synchronized(identityLock) {
            order.repeatMode = mode
            _session.value = _session.value.copy(repeatMode = mode)
            ensureEngine()?.setLoopFile(
                mode == RepeatMode.ONE &&
                    _session.value.sleepTimer != SleepTimer.EndOfTrack
            )
            resyncNextLocked()
        }
    }

    fun cycleRepeatMode() {
        val next = when (_session.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        setRepeatMode(next)
    }

    /** Explicit close: stops the engine and clears the session. */
    fun stop() {
        synchronized(identityLock) {
            val session = _session.value
            val item = session.currentItem
            val state = _engineState.value
            // Only the engine's own song's position is saved.
            if (item != null && session.engineFileId == item.fileId &&
                state.positionMs > 0
            ) {
                PlaybackPositions.save(
                    item.fileId, state.positionMs, state.durationMs
                )
            }
            sleepJob?.cancel()
            sleepJob = null
            loadWatchdogJob?.cancel()
            loadWatchdogJob = null
            _intendedPaused.value = null
            loadIssuedAtMs = 0L
            pendingResume = null
            unregisterMediaKeys?.invoke()
            unregisterMediaKeys = null
            ensureEngine()?.stopPlayback()
            currentMrl = null
            currentMrlFileId = null
            pendingNextIndex = null
            pendingNextMrl = null
            switchToken = null
            lastOpenedId = null
            explicitQueue = false
            _session.value = AudioSessionState(
                shuffle = session.shuffle,
                repeatMode = session.repeatMode,
                engineSnapshot = null,
                engineConfirmed = true,
                // Invalidate every token still in flight.
                generation = session.generation + 1
            )
        }
    }

    fun isPlayingFile(fileId: String): Boolean =
        _session.value.currentItem?.fileId == fileId && !_session.value.finished

    // -- Transport (instant controls: every call submits at once). --

    fun togglePlay() {
        val engine = ensureEngine() ?: return
        synchronized(identityLock) {
            val session = _session.value
            if (!session.hasSession) return
            val state = _engineState.value
            val loadInFlight = loadIssuedAtMs > 0L &&
                System.currentTimeMillis() - loadIssuedAtMs <
                AUDIO_LOAD_IDLE_GRACE_MS && !session.engineConfirmed
            when (
                audioToggleDecision(
                    finished = session.finished,
                    idle = state.idle,
                    failed = state.failed,
                    paused = state.paused,
                    intendedPaused = _intendedPaused.value,
                    loadInFlight = loadInFlight
                )
            ) {
                AudioToggleAction.PAUSE -> {
                    _intendedPaused.value = true
                    engine.setPaused(true)
                }
                AudioToggleAction.RESUME -> {
                    _intendedPaused.value = false
                    engine.setPaused(false)
                }
                AudioToggleAction.RELOAD -> {
                    // Idle/failed/finished: setPaused on an empty
                    // engine is a no-op forever (his stuck
                    // play/pause). Reload the current track —
                    // fresh stream when it is the error card's
                    // song (mini-player play is its Retry).
                    val index = session.currentIndex
                    val fresh = session.loadError != null
                    val token = advanceIdentityLocked(index)
                    scope.launch {
                        loadWindow(index, token, forceFresh = fresh)
                    }
                }
            }
        }
    }

    fun setPaused(paused: Boolean) {
        _intendedPaused.value = paused
        ensureEngine()?.setPaused(paused)
    }
    fun seekTo(positionMs: Long) = ensureEngine()?.seekTo(positionMs)
    fun seekBy(deltaMs: Long) = ensureEngine()?.seekBy(deltaMs)
    fun setVolume(volume: Int) = ensureEngine()?.setVolume(volume)
    fun setMuted(muted: Boolean) = ensureEngine()?.setMuted(muted)
    fun setRate(rate: Float) = ensureEngine()?.setRate(rate)

    // -- Effects. --

    fun updateEffects(transform: (AudioSessionState) -> AudioSessionState) {
        _session.value = transform(_session.value)
        applyEffects()
    }

    fun applyEffects(savedChain: String? = null) {
        val state = _session.value
        ensureEngine()?.setAudioFilterChain(
            AudioFilterChain.build(
                preset = state.effectPreset,
                savedChain = savedChain,
                karaokeQuick = state.karaokeQuick,
                pitchPercent = state.pitchPercent
            )
        )
    }

    // -- The gapless window. --

    /** The engine's current tag/duration/position signature. */
    private fun engineSnapshotNow(): EngineIdentity.EngineSnapshot {
        val state = _engineState.value
        return EngineIdentity.EngineSnapshot(
            title = state.mediaTitle,
            artist = state.mediaArtist,
            album = state.mediaAlbum,
            durationMs = state.durationMs,
            positionMs = state.positionMs
        )
    }

    /**
     * The engine has moved off the pre-advance snapshot: its
     * tags/duration/position now belong to the current song and
     * may dress it. One write, so every surface switches in the
     * same frame the proof lands.
     */
    private fun confirmEngineIdentity(state: MpvPlaybackState) {
        val session = _session.value
        if (session.engineConfirmed || !session.hasSession) return
        if (session.engineFileId != session.currentItem?.fileId) return
        if (EngineIdentity.engineConfirmed(
                snapshot = session.engineSnapshot,
                title = state.mediaTitle,
                artist = state.mediaArtist,
                album = state.mediaAlbum,
                durationMs = state.durationMs,
                positionMs = state.positionMs
            )
        ) {
            synchronized(identityLock) {
                val current = _session.value
                if (!current.engineConfirmed &&
                    current.generation == session.generation
                ) {
                    _session.value = current.copy(engineConfirmed = true)
                }
            }
        }
    }

    private fun isCurrent(token: SongToken): Boolean {
        val state = _session.value
        return token.isCurrent(state.generation, state.currentItem?.fileId)
    }

    /**
     * Loads [index] and preloads its next entry. Every suspension
     * is followed by a token check: if the user has already moved
     * to another song, this load is discarded whole — the engine
     * is never handed the previous song's address after the new
     * song's, which is how audio, tags and art used to belong to
     * a different song than the title (2.1.3).
     */
    /**
     * Loads [index] and preloads its next entry. Every suspension
     * is followed by a token check: if the user has already moved
     * to another song, this load is discarded whole — the engine
     * is never handed the previous song's address after the new
     * song's, which is how audio, tags and art used to belong to
     * a different song than the title (2.1.3).
     *
     * Failure is bounded and honest (2.1.10): the watchdog is
     * armed BEFORE the address resolves (a hanging resolve used
     * to wedge on Loading forever), the resolve itself times
     * out, the preload resolve can never block the current song,
     * and every failure feeds [onLoadFailed] — fresh retries of
     * this song, then a plain error with Retry / Skip.
     * [attempt] is 1-based; [forceFresh] asks the host for a
     * fresh stream instead of the wedged one.
     */
    private suspend fun loadWindow(
        index: Int,
        token: SongToken,
        attempt: Int = 1,
        forceFresh: Boolean = false
    ) {
        val item = synchronized(identityLock) {
            if (!isCurrent(token)) return
            _session.value.queue.getOrNull(index)
        } ?: return
        // Armed first, resolve included: no phase of a load is
        // unwatched.
        armLoadWatchdog(token, item, index, attempt)
        val engine = ensureEngine()
        if (engine == null) {
            onLoadFailed(
                index, token, item,
                AudioLoadFailureKind.ENGINE_UNAVAILABLE, attempt
            )
            return
        }
        val resolver = mrlResolver
        if (resolver == null) {
            SafeLog.w(TAG, "No MRL resolver registered; cannot play index $index")
            onLoadFailed(
                index, token, item,
                AudioLoadFailureKind.NO_RESOLVER, attempt
            )
            return
        }
        val mrl = runCatching {
            withTimeoutOrNull(AUDIO_RESOLVE_TIMEOUT_MS) {
                resolver(item.fileId, false, forceFresh)
            }
        }.getOrNull()
        if (mrl == null) {
            onLoadFailed(
                index, token, item,
                AudioLoadFailureKind.RESOLVE_FAILED, attempt
            )
            return
        }
        if (!isCurrent(token)) return
        val state = _session.value
        engine.setLoopFile(
            state.repeatMode == RepeatMode.ONE &&
                state.sleepTimer != SleepTimer.EndOfTrack
        )
        // Current load first, preload after (G5): awaiting the
        // next-track resolve before issuing this load kept the
        // old song audible up to the preload timeout and ate
        // the watchdog's resolve deadline. The preload resolves
        // in parallel after the load is issued and appends via
        // refreshNext (token-guarded, bounded).
        var loadThrew = false
        synchronized(identityLock) {
            if (!isCurrent(token)) return
            // Resume where this file was left (parity 145); the seek
            // lands once the engine reports the duration.
            pendingResume = PlaybackPositions.load(item.fileId)
                ?.let { item.fileId to it }
            currentMrl = mrl
            currentMrlFileId = item.fileId
            pendingNextMrl = null
            pendingNextIndex = null
            _session.value = _session.value.copy(
                engineFileId = item.fileId,
                engineSnapshot = engineSnapshotNow(),
                engineConfirmed = false
            )
            switchKind = if (mrl.startsWith("http")) {
                "streamed"
            } else {
                "local"
            }
            SafeLog.d(
                TAG,
                "load issued kind=$switchKind file=${item.fileId} " +
                    "attempt=$attempt fresh=$forceFresh " +
                    "resolveMs=${System.currentTimeMillis() - switchStartedAtMs}"
            )
            // Explicit autoplay (D11/D37): a switch lands playing
            // on every path, streamed single-load included — unless
            // the user paused while this load was resolving, in
            // which case their intent lands with it.
            val autoplay = _intendedPaused.value != true
            loadIssuedAtMs = System.currentTimeMillis()
            loadIssuedToken = token
            loadThrew = runCatching {
                engine.load(mrl, autoplay = autoplay)
            }.isFailure
        }
        if (loadThrew) {
            onLoadFailed(
                index, token, item,
                AudioLoadFailureKind.LOAD_TIMEOUT, attempt
            )
            return
        }
        applyEffects()
        // Preload the next entry behind the issued load.
        scope.launch { refreshNext(token) }
    }

    /**
     * One failed attempt (2.1.10): retry this same song with a
     * fresh resolve while attempts remain, else stop on a plain
     * error the face shows with Retry / Skip. Token-guarded: a
     * user switch in the meantime wins and this stands down.
     * Shuffle never wedges on one bad track — Skip is named on
     * the error card, and every track gets its own bounded
     * attempts, so a queue of bad tracks cannot loop either.
     */
    private fun onLoadFailed(
        index: Int,
        token: SongToken,
        item: AudioQueueItem,
        kind: AudioLoadFailureKind,
        attempt: Int
    ) {
        val retry = synchronized(identityLock) {
            if (!isCurrent(token)) return
            if (_session.value.loadError?.fileId == item.fileId) return
            SafeLog.w(
                TAG,
                "load failed file=${item.fileId} kind=$kind " +
                    "attempt=$attempt"
            )
            when (audioLoadRecoveryDecision(attempt, kind)) {
                AudioLoadRecoveryAction.RETRY_FRESH -> {
                    // Silent (2.1.10): a transient stream race on
                    // switch is not a failure the user should be
                    // told about — the old "Couldn't play —
                    // skipping" fired on tracks that then played.
                    // Only the exhausted error card speaks.
                    true
                }
                AudioLoadRecoveryAction.SHOW_ERROR -> {
                    val message = audioLoadErrorMessage(item.title, kind)
                    _session.value = _session.value.copy(
                        finished = true,
                        loadError = AudioLoadError(
                            fileId = item.fileId,
                            title = item.title,
                            message = message,
                            hasNext = order.onNextPeek(index)
                                ?.let { it != index } == true
                        )
                    )
                    // A wedged stream must not suddenly blast
                    // later; the error card owns what happens next.
                    engine?.setPaused(true)
                    if (kind != AudioLoadFailureKind.ENGINE_UNAVAILABLE &&
                        kind != AudioLoadFailureKind.NO_RESOLVER
                    ) {
                        publishNotice(message)
                    }
                    false
                }
            }
        }
        if (!retry) return
        scope.launch {
            delay(LOAD_RETRY_DELAY_MS)
            val retryToken = synchronized(identityLock) {
                if (!isCurrent(token)) return@launch
                if (_session.value.loadError != null) return@launch
                // A retry keeps the user's pause intent; only a
                // user switch lands playing.
                val wasPaused = _intendedPaused.value
                val next = advanceIdentityLocked(index)
                if (wasPaused == true) _intendedPaused.value = true
                next
            }
            loadWindow(
                index, retryToken,
                attempt = attempt + 1, forceFresh = true
            )
        }
    }

    /** Error-card Retry: this song again, fresh stream, full
     *  bounded attempts. False when no error is showing. */
    fun retryFailedTrack(): Boolean {
        val load = synchronized(identityLock) {
            val state = _session.value
            if (state.loadError == null || !state.hasSession) {
                return false
            }
            state.currentIndex to advanceIdentityLocked(state.currentIndex)
        }
        scope.launch {
            loadWindow(load.first, load.second, forceFresh = true)
        }
        return true
    }

    /** Error-card Skip: the named way past a bad track,
     *  shuffle order included. */
    fun skipFailedTrack(): AudioSwitchOutcome {
        if (_session.value.loadError == null) {
            return AudioSwitchOutcome.NO_SESSION
        }
        return next()
    }


    /** Recomputes only the preloaded next entry after a queue edit.
     *  A refill resolved for a song that is no longer current is
     *  discarded, never appended behind the new song. */
    private suspend fun refreshNext(token: SongToken) {
        val engine = engine ?: return
        val nextIndex = synchronized(identityLock) {
            val state = _session.value
            if (!isCurrent(token) || !state.hasSession ||
                state.repeatMode == RepeatMode.ONE ||
                pendingNextIndex != null
            ) return
            // No playlist-count guard: after a window shift the
            // count still reads 2 until the removal lands, and
            // the engine executor applies remove-then-append in
            // submission order. The pending entry + token are
            // the real guards against a double refill.
            computeNext(state.currentIndex)
        } ?: return
        val resolver = mrlResolver ?: return
        val nextItem = _session.value.queue.getOrNull(nextIndex) ?: return
        val nextMrl = runCatching {
            withTimeoutOrNull(AUDIO_PRELOAD_RESOLVE_TIMEOUT_MS) {
                resolver(nextItem.fileId, true, false)
            }
        }.getOrNull() ?: return
        synchronized(identityLock) {
            if (!isCurrent(token) || pendingNextIndex != null) return
            // The queue may have been edited while resolving: the
            // entry at nextIndex must still be the resolved song.
            if (_session.value.queue.getOrNull(nextIndex)?.fileId !=
                nextItem.fileId
            ) return
            pendingNextMrl = nextMrl
            pendingNextIndex = nextIndex
            engine.playlistAppend(nextMrl)
        }
    }

    private fun computeNext(index: Int): Int? {
        if (_session.value.repeatMode == RepeatMode.ONE) return null
        if (_session.value.sleepTimer == SleepTimer.EndOfTrack) return null
        // Peek, never consume (2.1.9): preload/refresh are called on
        // every switch, queue edit and shuffle/repeat toggle, and a
        // consuming call here removed tracks from the shuffle
        // cycle that then never played. The real advance commits.
        return order.peekEnded(index)
    }

    /**
     * Arms the per-token load watchdog (2.1.9, extended
     * 2.1.10): it now covers every phase — resolve (armed
     * before the address is minted), issued load (idle grace /
     * confirm deadline), and confirmed playback (position
     * stall: cache-paused at 0:00 on a starved stream used to
     * read Loading forever because confirmation stood the old
     * watchdog down). A failure feeds [onLoadFailed]: bounded
     * fresh retries, then the plain error card. Token-guarded
     * like every async path: a user switch wins.
     */
    private fun armLoadWatchdog(
        token: SongToken,
        item: AudioQueueItem,
        index: Int,
        attempt: Int
    ) {
        loadWatchdogJob?.cancel()
        val startedAt = System.currentTimeMillis()
        loadWatchdogJob = scope.launch {
            var confirmed = false
            var confirmPositionMs = -1L
            var lastPositionMs = -1L
            var lastProgressAt = System.currentTimeMillis()
            while (true) {
                delay(LOAD_WATCHDOG_POLL_MS)
                val failure = synchronized(identityLock) {
                    if (!isCurrent(token)) return@launch
                    val session = _session.value
                    if (session.finished || session.loadError != null) {
                        return@launch
                    }
                    val state = _engineState.value
                    val now = System.currentTimeMillis()
                    val issuedAt = if (loadIssuedToken == token) {
                        loadIssuedAtMs
                    } else {
                        null
                    }
                    if (!confirmed) {
                        // A duplicate song (identical tags/duration,
                        // snapshot near zero) may never move the
                        // identity signature, yet it is plainly
                        // playing: sustained playing/non-idle after
                        // the load was issued is confirmation too —
                        // a failed loadfile goes idle, it does not
                        // keep playing the old track.
                        val issuedElapsed = issuedAt?.let { now - it }
                        val sustained = issuedElapsed != null &&
                            issuedElapsed >= LOAD_CONFIRM_SUSTAIN_MS &&
                            !state.idle &&
                            (state.playing || state.durationMs > 0)
                        val identityConfirmed =
                            session.engineConfirmed &&
                                session.engineFileId == item.fileId &&
                                (state.playing || state.positionMs > 0 ||
                                    state.durationMs > 0)
                        // Paused intent with a confirmed duration is
                        // a landed load held by the user.
                        val landedPaused = session.engineConfirmed &&
                            session.engineFileId == item.fileId &&
                            state.durationMs > 0
                        when (
                            audioLoadWatchdogDecision(
                                confirmed = sustained ||
                                    identityConfirmed || landedPaused,
                                idle = state.idle,
                                intendedPaused =
                                    _intendedPaused.value == true,
                                resolveElapsedMs = now - startedAt,
                                issuedElapsedMs = issuedElapsed
                            )
                        ) {
                            AudioLoadWatchdogAction.WAIT -> null
                            AudioLoadWatchdogAction.CONFIRMED -> {
                                confirmed = true
                                confirmPositionMs = state.positionMs
                                lastPositionMs = state.positionMs
                                lastProgressAt = now
                                null
                            }
                            AudioLoadWatchdogAction.FAILED ->
                                AudioLoadFailureKind.LOAD_TIMEOUT
                        }
                    } else {
                        if (state.positionMs != lastPositionMs) {
                            lastPositionMs = state.positionMs
                            lastProgressAt = now
                        }
                        if (audioStallDecision(
                                msSinceProgress = now - lastProgressAt,
                                intendedPaused =
                                    _intendedPaused.value == true,
                                finished = session.finished,
                                positionMs = state.positionMs,
                                durationMs = state.durationMs
                            )
                        ) {
                            AudioLoadFailureKind.STALLED
                        } else {
                            null
                        }
                    }
                }
                if (failure != null) {
                    val effectiveAttempt = if (
                        failure == AudioLoadFailureKind.STALLED
                    ) {
                        audioStallAttempt(
                            attempt,
                            (lastPositionMs - confirmPositionMs)
                                .coerceAtLeast(0L)
                        )
                    } else {
                        attempt
                    }
                    onLoadFailed(
                        index, token, item, failure, effectiveAttempt
                    )
                    return@launch
                }
            }
        }
    }


    /**
     * The engine advanced into the preloaded entry by itself
     * (gapless) or a manual next already moved the identity and
     * this is the watcher's echo. Only a still-pending entry is
     * a real advance; the echo finds none and stands down.
     */
    private fun onGaplessAdvance() {
        synchronized(identityLock) {
            val next = pendingNextIndex ?: return
            val state = _session.value
            val targetItem = state.queue.getOrNull(next) ?: return
            // The one consuming step for the peeked preload.
            order.commitAdvance(state.currentIndex, next)
            currentMrl = pendingNextMrl
            currentMrlFileId = targetItem.fileId
            pendingNextMrl = null
            pendingNextIndex = null
            val token = advanceIdentityLocked(
                next, engineFileId = targetItem.fileId
            )
            loadIssuedAtMs = System.currentTimeMillis()
            loadIssuedToken = token
            armLoadWatchdog(token, targetItem, next, attempt = 1)
            switchKind = if (currentMrl?.startsWith("http") == true) {
                "streamed"
            } else {
                "local-gapless"
            }
            shiftWindowLocked(next, token)
        }
    }

    /**
     * After an advance into the preloaded entry: drop the finished
     * head and refill the tail for the new current song.
     * Caller holds [identityLock].
     */
    private fun shiftWindowLocked(index: Int, token: SongToken) {
        val engine = engine ?: return
        engine.playlistRemove(0)
        scope.launch { refreshNext(token) }
    }

    private fun onEngineEnded() {
        // A preloaded next track owns this transition (the gapless
        // watcher advances the session); the engine's end-of-file
        // signal also fires during that handover, so re-check after a
        // beat: only a track that is still ended then has truly run
        // out — a streamed track with no preload, whose next track is
        // loaded now (Repeat all / auto-next still hold, just without
        // the gapless blend). The token pins the re-check to the
        // song that ended: a user skip in the meantime wins.
        // Even with a preloaded entry pending, re-check: if that
        // entry failed to load, mpv drops it, playlistPos never
        // becomes 1, and standing down here wedged the queue at
        // track end ("playback stopped itself", 2.1.9).
        val endedToken = synchronized(identityLock) {
            _session.value.token
        } ?: return
        scope.launch {
            delay(ENDED_RECHECK_MS)
            val load = synchronized(identityLock) {
                val state = _session.value
                if (!isCurrent(endedToken) || !state.hasSession ||
                    state.finished
                ) return@launch
                val pending = pendingNextIndex
                if (pending != null) {
                    // Gapless handover still owns it while the
                    // preloaded entry exists in the playlist; a
                    // dropped (failed) preload leaves count <= 1
                    // and this advance loads it directly instead.
                    if (_engineState.value.playlistCount > 1) {
                        return@launch
                    }
                    if (!_engineState.value.ended &&
                        !_engineState.value.idle
                    ) {
                        return@launch
                    }
                    order.commitAdvance(state.currentIndex, pending)
                    pendingNextIndex = null
                    pendingNextMrl = null
                    return@synchronized pending to
                        advanceIdentityLocked(pending)
                }
                if (!_engineState.value.ended) return@launch
                if (state.sleepTimer == SleepTimer.EndOfTrack) {
                    _session.value = state.copy(
                        finished = true,
                        sleepTimer = SleepTimer.Off,
                        sleepDeadlineMs = null
                    )
                    return@launch
                }
                val next = order.onEnded(state.currentIndex)
                if (next == null) {
                    _session.value = state.copy(finished = true)
                    return@launch
                }
                pendingNextIndex = null
                pendingNextMrl = null
                next to advanceIdentityLocked(next)
            }
            loadWindow(load.first, load.second)
        }
    }

    private fun onEngineRecovered() {
        // The watchdog reloaded the current file as a single load; the
        // preloaded next entry is gone, so refill the window.
        synchronized(identityLock) {
            pendingNextIndex = null
            pendingNextMrl = null
            val token = _session.value.token ?: return
            scope.launch { refreshNext(token) }
        }
    }

    companion object {
        private const val TAG = "AudioPlayback"
        private const val ENDED_RECHECK_MS = 600L
        private const val LOAD_WATCHDOG_POLL_MS = 500L
        private const val LOAD_CONFIRM_SUSTAIN_MS = 3_000L
        private const val LOAD_RETRY_DELAY_MS = 800L
        private const val POSITION_SAVE_STEP_MS = 5_000L

        /** The one process-lifetime instance. */
        val instance: AudioPlaybackService by lazy {
            AudioPlaybackService(engineFactory = {
                MpvPlayback.library()?.let { lib -> MpvEngine(lib) }
            })
        }
    }
}
