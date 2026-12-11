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

internal data class AudioSessionState(
    val queue: List<AudioQueueItem> = emptyList(),
    val currentIndex: Int = -1,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val finished: Boolean = false,
    /** Effects (spec §7.1), composed into one filter chain. */
    val effectPreset: AudioEffectPreset = AudioEffectPreset.FLAT,
    val savedPresetName: String? = null,
    val loudnessNormalization: Boolean = false,
    val karaokeQuick: Boolean = false,
    val pitchPercent: Int = 100,
    val podcastMode: Boolean = false,
    /** Sleep timer (parity 165): minutes or end-of-track. */
    val sleepTimer: SleepTimer = SleepTimer.Off,
    /** Set when playback resumed mid-track (parity 145), for the restart offer. */
    val resumedPositionMs: Long? = null
) {
    val currentItem: AudioQueueItem? get() = queue.getOrNull(currentIndex)
    val hasSession: Boolean get() = queue.isNotEmpty() && currentIndex >= 0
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

    private var engine: MpvEngine? = null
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
        val item = _session.value.currentItem ?: return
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
        _session.value = _session.value.copy(sleepTimer = timer)
        when (timer) {
            SleepTimer.Off -> {
                ensureEngine()?.setLoopFile(
                    _session.value.repeatMode == RepeatMode.ONE
                )
                scope.launch { refreshNext() }
            }
            is SleepTimer.Minutes -> {
                sleepJob = scope.launch {
                    delay(timer.minutes * 60_000L)
                    ensureEngine()?.setPaused(true)
                    _session.value = _session.value.copy(sleepTimer = SleepTimer.Off)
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

    fun playQueue(items: List<AudioQueueItem>, startIndex: Int) {
        if (items.isEmpty()) return
        val start = startIndex.coerceIn(0, items.lastIndex)
        val previous = _session.value
        order = PlaybackOrder(items.size).also {
            it.shuffle = previous.shuffle
            it.repeatMode = previous.repeatMode
        }
        _session.value = previous.copy(
            queue = items,
            currentIndex = start,
            finished = false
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
        scope.launch { loadWindow(start) }
    }

    /** Keeps the session (same queue) but restarts at [index] — a
     *  click on a queue row. */
    fun jumpTo(index: Int) {
        val state = _session.value
        if (index !in state.queue.indices) return
        order.resetShuffleHistory()
        _session.value = state.copy(currentIndex = index, finished = false)
        scope.launch { loadWindow(index) }
    }

    fun next() {
        val state = _session.value
        if (!state.hasSession) return
        val target = order.onNext(state.currentIndex) ?: return
        if (target == pendingNextIndex) {
            // Already loaded behind the current track: just advance.
            ensureEngine()?.playlistPlayIndex(1)
        } else {
            jumpTo(target)
        }
    }

    fun previous() {
        val state = _session.value
        if (!state.hasSession) return
        // Past the first few seconds, "previous" restarts the song —
        // the standard player behaviour.
        if (_engineState.value.positionMs > 3_000) {
            ensureEngine()?.seekTo(0)
            return
        }
        val target = order.onPrevious(state.currentIndex) ?: run {
            ensureEngine()?.seekTo(0)
            return
        }
        jumpTo(target)
    }

    fun moveItem(from: Int, to: Int) {
        val state = _session.value
        if (from !in state.queue.indices || to !in state.queue.indices || from == to) return
        val queue = state.queue.toMutableList()
        val item = queue.removeAt(from)
        queue.add(to, item)
        val newCurrent = when {
            state.currentIndex == from -> to
            from < state.currentIndex && to >= state.currentIndex -> state.currentIndex - 1
            from > state.currentIndex && to <= state.currentIndex -> state.currentIndex + 1
            else -> state.currentIndex
        }
        order = PlaybackOrder(queue.size).also {
            it.shuffle = state.shuffle
            it.repeatMode = state.repeatMode
        }
        _session.value = state.copy(queue = queue, currentIndex = newCurrent)
        // Reordering never restarts the playing track: only the
        // preloaded next entry is rebuilt.
        resyncNext()
    }

    fun removeItem(index: Int) {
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
        _session.value = state.copy(queue = queue, currentIndex = newCurrent)
        if (index == state.currentIndex) {
            scope.launch { loadWindow(newCurrent) }
        } else {
            resyncNext()
        }
    }

    /** Drops the preloaded next entry (it may no longer be the right
     *  one after a queue edit) and preloads the correct one. */
    private fun resyncNext() {
        val engine = engine ?: return
        if (_engineState.value.playlistCount > 1 && _engineState.value.playlistPos == 0) {
            engine.playlistRemove(1)
            pendingNextIndex = null
        }
        scope.launch { refreshNext() }
    }

    fun appendItem(item: AudioQueueItem) {
        val state = _session.value
        val queue = state.queue + item
        order = PlaybackOrder(queue.size).also {
            it.shuffle = state.shuffle
            it.repeatMode = state.repeatMode
        }
        _session.value = state.copy(queue = queue)
        scope.launch { refreshNext() }
    }

    fun setShuffle(shuffle: Boolean) {
        order.shuffle = shuffle
        _session.value = _session.value.copy(shuffle = shuffle)
        scope.launch { refreshNext() }
    }

    fun setRepeatMode(mode: RepeatMode) {
        order.repeatMode = mode
        _session.value = _session.value.copy(repeatMode = mode)
        ensureEngine()?.setLoopFile(
            mode == RepeatMode.ONE &&
                _session.value.sleepTimer != SleepTimer.EndOfTrack
        )
        scope.launch { refreshNext() }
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
        val item = _session.value.currentItem
        val state = _engineState.value
        if (item != null && state.positionMs > 0) {
            PlaybackPositions.save(item.fileId, state.positionMs, state.durationMs)
        }
        sleepJob?.cancel()
        sleepJob = null
        pendingResume = null
        unregisterMediaKeys?.invoke()
        unregisterMediaKeys = null
        ensureEngine()?.stopPlayback()
        currentMrl = null
        pendingNextIndex = null
        _session.value = AudioSessionState(
            shuffle = _session.value.shuffle,
            repeatMode = _session.value.repeatMode
        )
    }

    fun isPlayingFile(fileId: String): Boolean =
        _session.value.currentItem?.fileId == fileId && !_session.value.finished

    // -- Transport (instant controls: every call submits at once). --

    fun togglePlay() {
        val engine = ensureEngine() ?: return
        if (_session.value.finished) {
            val index = _session.value.currentIndex
            _session.value = _session.value.copy(finished = false)
            scope.launch { loadWindow(index) }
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
                loudnessNormalization = state.loudnessNormalization,
                karaokeQuick = state.karaokeQuick,
                pitchPercent = state.pitchPercent
            )
        )
    }

    // -- The gapless window. --

    private suspend fun loadWindow(index: Int) {
        val engine = ensureEngine() ?: return
        val resolver = mrlResolver ?: run {
            SafeLog.w(TAG, "No MRL resolver registered; cannot play index $index")
            return
        }
        val state = _session.value
        val item = state.queue.getOrNull(index) ?: return
        val mrl = resolver(item.fileId, false) ?: run {
            // Unresolvable track: skip forward rather than wedging.
            val fallback = order.onNext(index)
            if (fallback != null && fallback != index) {
                _session.value = _session.value.copy(currentIndex = fallback)
                loadWindow(fallback)
            }
            return
        }
        engine.setLoopFile(
            state.repeatMode == RepeatMode.ONE &&
                state.sleepTimer != SleepTimer.EndOfTrack
        )
        // Resume where this file was left (parity 145); the seek
        // lands once the engine reports the duration.
        pendingResume = PlaybackPositions.load(item.fileId)?.let { item.fileId to it }
        if (_session.value.resumedPositionMs != null) {
            _session.value = _session.value.copy(resumedPositionMs = null)
        }
        val nextIndex = computeNext(index)
        val nextMrl = nextIndex?.let { next ->
            state.queue.getOrNull(next)?.let { resolver(it.fileId, true) }
        }
        currentMrl = mrl
        pendingNextMrl = nextMrl
        pendingNextIndex = if (nextMrl != null) nextIndex else null
        if (nextMrl != null) {
            engine.loadPlaylist(listOf(mrl, nextMrl), startPos = 0)
        } else {
            engine.load(mrl)
        }
        applyEffects()
    }

    /** Recomputes only the preloaded next entry after a queue edit. */
    private suspend fun refreshNext() {
        val engine = engine ?: return
        val state = _session.value
        if (!state.hasSession || state.repeatMode == RepeatMode.ONE) return
        if (_engineState.value.playlistCount > 1) return // window already full
        val resolver = mrlResolver ?: return
        val nextIndex = computeNext(state.currentIndex) ?: return
        val nextMrl = state.queue.getOrNull(nextIndex)?.let { resolver(it.fileId, true) } ?: return
        pendingNextMrl = nextMrl
        pendingNextIndex = nextIndex
        engine.playlistAppend(nextMrl)
    }

    private fun computeNext(index: Int): Int? {
        if (_session.value.repeatMode == RepeatMode.ONE) return null
        if (_session.value.sleepTimer == SleepTimer.EndOfTrack) return null
        return order.onEnded(index)
    }

    private fun onGaplessAdvance() {
        val next = pendingNextIndex ?: return
        val state = _session.value
        _session.value = state.copy(currentIndex = next, finished = false)
        currentMrl = pendingNextMrl
        pendingNextMrl = null
        pendingNextIndex = null
        val engine = engine ?: return
        engine.playlistRemove(0)
        scope.launch {
            val following = computeNext(next)
            val resolver = mrlResolver ?: return@launch
            val nextItem = following?.let { _session.value.queue.getOrNull(it) } ?: return@launch
            val mrl = resolver(nextItem.fileId, true) ?: return@launch
            pendingNextMrl = mrl
            pendingNextIndex = following
            engine.playlistAppend(mrl)
        }
    }

    private fun onEngineEnded() {
        // A preloaded next track owns this transition (the gapless
        // watcher advances the session); the engine's end-of-file
        // signal also fires during that handover, so re-check after a
        // beat: only a track that is still ended then has truly run
        // out — a streamed track with no preload, whose next track is
        // loaded now (Repeat all / auto-next still hold, just without
        // the gapless blend).
        if (pendingNextIndex != null) return
        scope.launch {
            delay(ENDED_RECHECK_MS)
            val state = _session.value
            if (!state.hasSession || state.finished) return@launch
            if (pendingNextIndex != null) return@launch
            if (!_engineState.value.ended) return@launch
            if (state.sleepTimer == SleepTimer.EndOfTrack) {
                _session.value = state.copy(
                    finished = true,
                    sleepTimer = SleepTimer.Off
                )
                return@launch
            }
            val next = order.onEnded(state.currentIndex)
            if (next == null) {
                _session.value = state.copy(finished = true)
            } else {
                _session.value = state.copy(currentIndex = next, finished = false)
                loadWindow(next)
            }
        }
    }

    private fun onEngineRecovered() {
        // The watchdog reloaded the current file as a single load; the
        // preloaded next entry is gone, so refill the window.
        scope.launch { refreshNext() }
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
