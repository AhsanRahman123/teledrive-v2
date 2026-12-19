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
    val engineConfirmed: Boolean = true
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
    var mrlResolver: (suspend (fileId: String, preload: Boolean) -> String?)? = null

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
            resumedPositionMs = null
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
        val state = _session.value
        val generation = state.generation + 1
        _session.value = state.copy(
            currentIndex = index,
            finished = false,
            generation = generation,
            engineFileId = engineFileId,
            engineSnapshot = engineSnapshotNow(),
            engineConfirmed = false,
            resumedPositionMs = null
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
            val target = order.onNext(state.currentIndex) ?: run {
                // Queue end with repeat off: say so, never a
                // silent dead press (D10).
                publishNotice("Last song in the queue")
                return AudioSwitchOutcome.QUEUE_END
            }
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
                shiftWindowLocked(target, token)
            } else {
                order.resetShuffleHistory()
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
                jumpTo(target!!)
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
        if (_session.value.finished) {
            val index = _session.value.currentIndex
            _session.value = _session.value.copy(
                finished = false, engineFileId = null,
                engineSnapshot = engineSnapshotNow(),
                engineConfirmed = false
            )
            val token = _session.value.token ?: return
            scope.launch { loadWindow(index, token) }
        } else {
            engine.setPaused(_engineState.value.playing)
        }
    }

    fun setPaused(paused: Boolean) = ensureEngine()?.setPaused(paused)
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
    private suspend fun loadWindow(index: Int, token: SongToken) {
        val engine = ensureEngine() ?: return
        val resolver = mrlResolver ?: run {
            SafeLog.w(TAG, "No MRL resolver registered; cannot play index $index")
            return
        }
        val item = synchronized(identityLock) {
            if (!isCurrent(token)) return
            _session.value.queue.getOrNull(index)
        } ?: return
        val mrl = resolver(item.fileId, false)
        if (mrl == null) {
            // Unresolvable track: skip forward rather than wedging,
            // but only if this song is still the current one.
            val fallbackToken = synchronized(identityLock) {
                if (!isCurrent(token)) return
                val fallback = order.onNext(index)
                if (fallback == null || fallback == index) return
                pendingNextIndex = null
                pendingNextMrl = null
                fallback to advanceIdentityLocked(fallback)
            }
            loadWindow(fallbackToken.first, fallbackToken.second)
            return
        }
        if (!isCurrent(token)) return
        val state = _session.value
        engine.setLoopFile(
            state.repeatMode == RepeatMode.ONE &&
                state.sleepTimer != SleepTimer.EndOfTrack
        )
        val nextIndex = synchronized(identityLock) {
            if (!isCurrent(token)) return
            computeNext(index)
        }
        val nextMrl = nextIndex?.let { next ->
            state.queue.getOrNull(next)?.let { resolver(it.fileId, true) }
        }
        synchronized(identityLock) {
            if (!isCurrent(token)) return
            // Resume where this file was left (parity 145); the seek
            // lands once the engine reports the duration.
            pendingResume = PlaybackPositions.load(item.fileId)
                ?.let { item.fileId to it }
            currentMrl = mrl
            currentMrlFileId = item.fileId
            pendingNextMrl = nextMrl
            pendingNextIndex = if (nextMrl != null) nextIndex else null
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
                    "resolveMs=${System.currentTimeMillis() - switchStartedAtMs}"
            )
            // Explicit autoplay (D11/D37): a switch lands playing
            // on every path, streamed single-load included.
            if (nextMrl != null) {
                engine.loadPlaylist(
                    listOf(mrl, nextMrl), startPos = 0, autoplay = true
                )
            } else {
                engine.load(mrl, autoplay = true)
            }
        }
        applyEffects()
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
        val nextMrl = resolver(nextItem.fileId, true) ?: return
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
        return order.onEnded(index)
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
            currentMrl = pendingNextMrl
            currentMrlFileId = targetItem.fileId
            pendingNextMrl = null
            pendingNextIndex = null
            val token = advanceIdentityLocked(
                next, engineFileId = targetItem.fileId
            )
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
        val endedToken = synchronized(identityLock) {
            if (pendingNextIndex != null) return
            _session.value.token
        } ?: return
        scope.launch {
            delay(ENDED_RECHECK_MS)
            val load = synchronized(identityLock) {
                val state = _session.value
                if (!isCurrent(endedToken) || !state.hasSession ||
                    state.finished
                ) return@launch
                if (pendingNextIndex != null) return@launch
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
        private const val POSITION_SAVE_STEP_MS = 5_000L

        /** The one process-lifetime instance. */
        val instance: AudioPlaybackService by lazy {
            AudioPlaybackService(engineFactory = {
                MpvPlayback.library()?.let { lib -> MpvEngine(lib) }
            })
        }
    }
}
