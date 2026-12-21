package com.drdisagree.teledrive.desktop.media.player.mpv

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.desktop.media.player.MAX_PLAYER_VOLUME
import com.sun.jna.Native
import com.sun.jna.Pointer
import java.awt.Canvas
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class MpvTrack(
    val id: Int,
    val type: String,
    val title: String,
    val language: String,
    val selected: Boolean
) {
    val label: String
        get() = when {
            title.isNotBlank() && language.isNotBlank() -> "$title ($language)"
            title.isNotBlank() -> title
            language.isNotBlank() -> language
            else -> "Track $id"
        }
}

internal data class MpvChapter(
    val title: String,
    val timeMs: Long
)

/**
 * The single-load command plan, pure so the pause intent is pinned
 * by tests (slice 5, D11/D37): mpv's `pause` is a core property
 * carried across `loadfile` unchanged, so a load that does not
 * state its pause intent inherits whatever the previous song left
 * — pause a song, switch to a streamed song (always this single
 * load; streamed tracks never preload), and the new song loaded
 * paused. Every load path now states autoplay explicitly; the
 * playlist paths already did. `set` entries are property writes,
 * the rest are mpv commands.
 */
internal fun mpvLoadCommands(
    mrl: String,
    startMs: Long,
    autoplay: Boolean
): List<List<String>> = buildList {
    add(listOf("loadfile", mrl, "replace"))
    if (startMs > 0) {
        add(listOf("seek", (startMs / 1000.0).toString(), "absolute"))
    }
    add(listOf("set", "pause", if (autoplay) "no" else "yes"))
}

/** The watchdog-recovery plan: reopen at the frozen position and
 *  play — recovery only fires while playing, and the reopened
 *  stream must not inherit a pause either (D37 symmetry). */
internal fun mpvRecoverCommands(
    mrl: String,
    positionMs: Long
): List<List<String>> = buildList {
    add(listOf("stop"))
    add(listOf("loadfile", mrl, "replace"))
    if (positionMs > 0) {
        add(listOf("seek", (positionMs / 1000.0).toString(), "absolute"))
    }
    add(listOf("set", "pause", "no"))
}

internal data class MpvPlaybackState(
    val ready: Boolean = false,
    val failed: Boolean = false,
    val playing: Boolean = false,
    /** mpv's real `pause` property (2.1.9): [playing] is derived
     *  (position known, not EOF) and reads false while buffering,
     *  seeking or wedged — the play/pause toggle must flip from
     *  this, never from the derived flag. */
    val paused: Boolean = false,
    /** mpv has nothing loaded (`idle-active`, or no playlist
     *  position): a failed loadfile lands here silently, so the
     *  audio service's load watchdog and toggle read this to
     *  skip/reload instead of no-opping on an empty engine. */
    val idle: Boolean = true,
    val pausedForCache: Boolean = false,
    val seeking: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    /** How far the demuxer cache reaches, as an absolute position:
     *  position + cached seconds. The seek bar's buffered portion is
     *  drawn from this and nothing else — honest progress, never an
     *  invented denominator. */
    val bufferedMs: Long = 0L,
    /** Demuxer cache reach in seconds and its fill speed — the
     *  true counts behind any buffering readout, never a percent
     *  against an invented total. */
    val cacheSeconds: Double = 0.0,
    val cacheSpeedBytesPerSec: Long = 0L,
    val volume: Int = 100,
    val muted: Boolean = false,
    val rate: Float = 1f,
    val brightness: Int = 0,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val videoCodec: String = "",
    val hwdec: String = "",
    val hwdecEngaged: Boolean = false,
    val framesPresented: Long = 0L,
    val framesDropped: Long = 0L,
    val audioTracks: List<MpvTrack> = emptyList(),
    val subtitleTracks: List<MpvTrack> = emptyList(),
    /** Container chapters (openings/endings where the file carries
     *  them), used by the seek preview in spec §6.5. */
    val chapters: List<MpvChapter> = emptyList(),
    val ended: Boolean = false,
    val recoveries: Int = 0,
    /** Position inside the mpv playlist (-1 when no playlist is loaded).
     *  The audio service keeps a two-entry playlist — current + the
     *  PlaybackOrder-chosen next — so the advance is gapless and a move
     *  to position 1 is the service's cue to refill the tail. */
    val playlistPos: Int = -1,
    val playlistCount: Int = 0,
    /** Embedded tag metadata of the playing file, when the file has any. */
    val mediaTitle: String = "",
    val mediaArtist: String = "",
    val mediaAlbum: String = ""
)

/**
 * The single embedded libmpv pipeline (Phase 5, Option A).
 *
 * Rendering: libmpv draws into a heavyweight AWT [Canvas] through the
 * `wid` option — a native GPU surface (vo=gpu, hwdec=auto-safe, the exact
 * configuration the P1 probe measured on Pranto's PC). No frame ever
 * crosses into the JVM: the CPU callback copy that made the libVLC path
 * heavy does not exist here.
 *
 * Threading: every native call runs on one executor thread. The UI sends
 * commands (fire-and-forget submits — a control acts the moment it is
 * moved, Part 1 instant-controls rule) and reads [state], which a 250 ms
 * poll refreshes from mpv properties.
 *
 * Lifecycle: one engine per player composable. [destroy] stops playback
 * and terminates the mpv context; the preview/DirectLook session seam
 * disposes the composable on handover, so the pipeline is fully released
 * before the next viewer acquires — the §0.7 rule, same as the VLC path.
 *
 * Self-recovery: the poll feeds [WedgeWatchdog]; on its RECOVER decision
 * the engine reopens the same stream at the frozen position by itself
 * (P3's binding rule — the user never quits a video to unstick it).
 */
internal class MpvEngine(
    private val lib: LibMpv,
    private val watchdog: WedgeWatchdog = WedgeWatchdog()
) {

    private val executor: ScheduledExecutorService =
        Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "MpvEngine").apply { isDaemon = true }
        }

    private val _state = MutableStateFlow(MpvPlaybackState())
    val state: StateFlow<MpvPlaybackState> = _state.asStateFlow()

    /** Invoked (on the engine thread) when playback reaches the end. */
    @Volatile
    var onEnded: (() -> Unit)? = null

    @Volatile
    private var ctx: Pointer? = null
    @Volatile
    private var destroyed = false
    // Latest-wins coalescing for continuous controls (volume,
    // brightness, speed, aspect/zoom): a slider drag must never
    // queue dozens of stale native writes ahead of the value the
    // hand is on now — that queue is what made controls lag.
    private val coalescedProperties =
        java.util.concurrent.ConcurrentHashMap<String, String>()
    private val coalescedDrainScheduled =
        java.util.concurrent.atomic.AtomicBoolean(false)
    private var pendingMrl: String? = null
    private var pendingStartMs: Long = 0L
    private var pendingAutoplay: Boolean = true
    private var currentMrl: String? = null
    /** Addresses of the mpv playlist entries, in playlist order, so
     *  [currentMrl] can follow a gapless/`playlist-pos` advance
     *  (2.1.9: it used to stay on the previous track, and watchdog
     *  recovery after a gapless advance reopened that track). */
    private var playlistMrls: List<String> = emptyList()
    private var wasEnded = false
    private var lastPollAtMs = 0L
    private var presentedAccum = 0.0
    private var cachedChapterCount = -1
    private var cachedChapters: List<MpvChapter> = emptyList()
    // Track list cache: the poll runs 4x/s and re-reading every
    // track's five properties through JNA each time is pure waste —
    // the list only changes with the file or the selection, both
    // visible in (count, aid, sid).
    private var cachedTrackKey: String? = null
    private var cachedTracks: List<MpvTrack> = emptyList()

    /**
     * Creates the mpv context with no video output at all — the audio
     * player's form (Phase 5 workstream B). No window handle is needed:
     * the engine lives in the process-lifetime audio service, so playback
     * survives the player surface being closed (background playback).
     * `gapless-audio` is on: with the two-entry playlist the service
     * maintains, track changes are gapless (spec §7.1).
     */
    fun startHeadless() {
        executor.execute {
            if (destroyed || ctx != null) return@execute
            val created = lib.mpv_create()
            if (created == null) {
                _state.value = _state.value.copy(failed = true)
                return@execute
            }
            lib.mpv_set_option_string(created, "vo", "null")
            lib.mpv_set_option_string(created, "vid", "no")
            lib.mpv_set_option_string(created, "gapless-audio", "yes")
            finishInit(created)
        }
    }

    /** Creates the mpv context bound to [canvas]'s native window. */
    fun start(canvas: Canvas) {
        executor.execute {
            if (destroyed || ctx != null) return@execute
            val wid = awaitWid(canvas)
            if (wid == 0L) {
                SafeLog.w(TAG, "Canvas never produced a native handle")
                _state.value = _state.value.copy(failed = true)
                return@execute
            }
            val created = lib.mpv_create()
            if (created == null) {
                _state.value = _state.value.copy(failed = true)
                return@execute
            }
            lib.mpv_set_option_string(created, "wid", wid.toString())
            lib.mpv_set_option_string(created, "hwdec", "auto-safe")
            lib.mpv_set_option_string(created, "vo", "gpu")
            finishInit(created)
        }
    }

    /** Shared tail of [start] / [startHeadless]: options that must be set
     *  before initialise, then the pending-load drain and the poll loop. */
    private fun finishInit(created: Pointer) {
        lib.mpv_set_option_string(created, "msg-level", "all=warn")
        lib.mpv_set_option_string(created, "osd-level", "0")
        lib.mpv_set_option_string(created, "input-default-bindings", "no")
        lib.mpv_set_option_string(created, "input-vo-keyboard", "no")
        lib.mpv_set_option_string(created, "cache", "yes")
        // Bounded demuxer cache: enough to ride out network dips,
        // never a memory resident movie on an 8 GB PC. Released
        // whole on destroy; nothing survives into the next viewer.
        lib.mpv_set_option_string(created, "demuxer-max-bytes", "64MiB")
        lib.mpv_set_option_string(created, "demuxer-max-back-bytes", "16MiB")
        // 200, not 150: the audio player boosts above 100% (spec
        // §7.1, Pranto's demonstration video). The video UI still
        // caps its own slider at 150.
        lib.mpv_set_option_string(created, "volume-max", MAX_PLAYER_VOLUME.toString())
        lib.mpv_set_option_string(created, "keep-open", "no")
        if (lib.mpv_initialize(created) != 0) {
            SafeLog.w(TAG, "mpv_initialize failed")
            _state.value = _state.value.copy(failed = true)
            return
        }
        ctx = created
        _state.value = _state.value.copy(ready = true)
        pendingMrl?.let { mrl ->
            loadNow(mrl, pendingStartMs, pendingAutoplay)
            pendingMrl = null
            pendingStartMs = 0L
            pendingAutoplay = true
        }
        executor.scheduleAtFixedRate(
            { runCatching { poll() } },
            POLL_MS, POLL_MS, TimeUnit.MILLISECONDS
        )
    }

    private fun awaitWid(canvas: Canvas): Long {
        val deadline = System.currentTimeMillis() + WID_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            if (canvas.isShowing) {
                val pointer = runCatching { Native.getComponentPointer(canvas) }.getOrNull()
                val value = pointer?.let { Pointer.nativeValue(it) } ?: 0L
                if (value != 0L) return value
            }
            Thread.sleep(50)
        }
        return 0L
    }

    /**
     * Single load with explicit [autoplay] intent (D11/D37): a
     * switch always lands playing unless the caller says
     * otherwise — the previous song's pause never carries over.
     * The pending-before-init path carries the same flag.
     */
    fun load(mrl: String, startMs: Long = 0L, autoplay: Boolean = true) {
        executor.execute {
            if (destroyed) return@execute
            if (ctx == null) {
                pendingMrl = mrl
                pendingStartMs = startMs
                pendingAutoplay = autoplay
            } else {
                loadNow(mrl, startMs, autoplay)
            }
        }
    }

    private fun loadNow(mrl: String, startMs: Long, autoplay: Boolean) {
        val context = ctx ?: return
        currentMrl = mrl
        playlistMrls = listOf(mrl)
        wasEnded = false
        presentedAccum = 0.0
        cachedChapterCount = -1
        cachedChapters = emptyList()
        cachedTrackKey = null
        cachedTracks = emptyList()
        watchdog.onLoadStarted()
        runPlan(context, mpvLoadCommands(mrl, startMs, autoplay))
        _state.value = _state.value.copy(ended = false, recoveries = 0)
    }

    /** Executes a pure command plan: `set` rows are property
     *  writes, every other row is an mpv command. */
    private fun runPlan(context: Pointer, plan: List<List<String>>) {
        plan.forEach { row ->
            if (row.firstOrNull() == "set" && row.size == 3) {
                setProperty(context, row[1], row[2])
            } else {
                command(context, *row.toTypedArray())
            }
        }
    }

    // -- Instant controls: each submits its native call immediately. --

    fun setPaused(paused: Boolean) = submit { context ->
        setProperty(context, "pause", if (paused) "yes" else "no")
    }

    /** Stop playback and unload the file (S key / media stop). The
     *  engine stays alive; loading again starts from the beginning. */
    fun stop() = submit { context ->
        command(context, "stop")
    }

    fun seekTo(positionMs: Long) = submit { context ->
        command(context, "seek", (positionMs / 1000.0).toString(), "absolute")
    }

    fun seekBy(deltaMs: Long) = submit { context ->
        command(context, "seek", (deltaMs / 1000.0).toString(), "relative")
    }

    fun setVolume(volume: Int) =
        submitCoalesced("volume", volume.coerceIn(0, MAX_PLAYER_VOLUME).toString())

    // -- Playlist (audio service): the service keeps [current, next] in
    //    the mpv playlist so the advance between them is gapless, while
    //    PlaybackOrder — not mpv — decides what "next" is. --

    /** Replaces the whole playlist with [mrls] and starts at
     *  [startPos], stating its pause intent like every load. */
    fun loadPlaylist(
        mrls: List<String>,
        startPos: Int = 0,
        autoplay: Boolean = true
    ) {
        executor.execute {
            if (destroyed) return@execute
            val context = ctx ?: run {
                // Headless engines initialise fast; if a load raced the
                // init, keep the first entry as the pending single load.
                pendingMrl = mrls.getOrNull(startPos) ?: mrls.firstOrNull()
                pendingStartMs = 0L
                pendingAutoplay = autoplay
                return@execute
            }
            if (mrls.isEmpty()) return@execute
            playlistMrls = mrls
            currentMrl = mrls.getOrElse(startPos) { mrls.first() }
            wasEnded = false
            presentedAccum = 0.0
            watchdog.onLoadStarted()
            mrls.forEachIndexed { index, mrl ->
                command(context, "loadfile", mrl, if (index == 0) "replace" else "append")
            }
            if (startPos > 0) {
                setProperty(context, "playlist-pos", startPos.toString())
            }
            setProperty(context, "pause", if (autoplay) "no" else "yes")
            _state.value = _state.value.copy(ended = false, recoveries = 0)
        }
    }

    /** Appends one entry to the playlist tail (the gapless refill). */
    fun playlistAppend(mrl: String) = submit { context ->
        playlistMrls = playlistMrls + mrl
        command(context, "loadfile", mrl, "append")
    }

    /** Removes the playlist entry at [index] (the finished head entry,
     *  after a gapless advance shifted the window forward). */
    fun playlistRemove(index: Int) = submit { context ->
        if (index in playlistMrls.indices) {
            playlistMrls = playlistMrls.filterIndexed { i, _ -> i != index }
        }
        command(context, "playlist-remove", index.toString())
    }

    /** Jumps to the playlist entry at [index] and plays it. */
    fun playlistPlayIndex(index: Int) = submit { context ->
        // The address follows the jump at once, not at the next
        // poll, so a recovery in between reopens this track.
        playlistMrls.getOrNull(index)?.let { currentMrl = it }
        setProperty(context, "playlist-pos", index.toString())
        setProperty(context, "pause", "no")
    }

    /** Stops playback and clears the playlist (explicit close from the
     *  mini player — the engine itself stays alive for the next song). */
    fun stopPlayback() = submit { context ->
        playlistMrls = emptyList()
        currentMrl = null
        command(context, "stop")
    }

    /** Replaces the whole audio-filter chain in one property write —
     *  effects and the karaoke reducer compose into one chain
     *  (see AudioFilterChain). An empty chain clears all filters. */
    fun setAudioFilterChain(chain: String) = submit { context ->
        setProperty(context, "af", chain)
    }

    fun setMuted(muted: Boolean) = submit { context ->
        setProperty(context, "mute", if (muted) "yes" else "no")
    }

    fun setRate(rate: Float) = submitCoalesced("speed", rate.toString())

    fun setBrightness(brightness: Int) =
        submitCoalesced("brightness", brightness.coerceIn(-100, 100).toString())

    fun setLoopFile(loop: Boolean) = submit { context ->
        setProperty(context, "loop-file", if (loop) "inf" else "no")
    }

    /** Aspect & zoom popup: override is a ratio string ("16:9") or "-1"
     *  for the source's own; zoom is log2 scale (0 = 1x, 1 = 2x). */
    fun setAspectZoom(aspectOverride: String, zoomLog2: Double, panscan: Double) {
        submitCoalesced("video-aspect-override", aspectOverride)
        submitCoalesced("video-zoom", zoomLog2.toString())
        submitCoalesced("panscan", panscan.toString())
    }

    /** Quarter-turn rotation of the video (0/90/180/270 degrees). */
    fun setVideoRotate(degrees: Int) = submit { context ->
        setProperty(context, "video-rotate", (((degrees % 360) + 360) % 360).toString())
    }

    /** Horizontal mirror of the video picture (hflip filter toggle). */
    fun setVideoMirror(mirrored: Boolean) = submit { context ->
        // vf add/remove by name, so other video filters are untouched
        // and re-applying the same state is harmless.
        if (mirrored) {
            command(context, "vf", "add", "@mirror:hflip")
        } else {
            command(context, "vf", "remove", "@mirror")
        }
    }

    /**
     * Saves the current frame (with subtitles, as shown) to [path] as
     * PNG. [onResult] runs on the engine thread with whether the file
     * actually landed — mpv's command is synchronous, so the check
     * after it is truthful.
     */
    fun saveSnapshot(path: String, onResult: (Boolean) -> Unit) = submit { context ->
        val result = lib.mpv_command(
            context,
            mpvArgs("screenshot-to-file", path, "subtitles")
        )
        val saved = result == 0 && java.io.File(path).let { it.isFile && it.length() > 0 }
        onResult(saved)
    }

    fun setAudioTrack(id: Int) = submit { context ->
        setProperty(context, "aid", if (id < 0) "no" else id.toString())
    }

    fun setSubtitleTrack(id: Int?) = submit { context ->
        setProperty(context, "sid", id?.toString() ?: "no")
    }

    fun addExternalSubtitle(path: String) = submit { context ->
        command(context, "sub-add", path, "select")
    }

    fun setSubtitleDelay(seconds: Double) = submit { context ->
        setProperty(context, "sub-delay", seconds.toString())
    }

    fun setAudioDelay(seconds: Double) = submit { context ->
        setProperty(context, "audio-delay", seconds.toString())
    }

    fun toggleStats() = submit { context ->
        command(context, "script-binding", "stats/display-stats-toggle")
    }

    /** One transaction on the engine thread: clear, then append in plan
     *  order — the UI never observes a half-applied shader set. */
    fun applyShaders(plan: ShaderPlan) = submit { context ->
        command(context, "change-list", "glsl-shaders", "clr")
        plan.files.forEach { file ->
            command(context, "change-list", "glsl-shaders", "append", file.path)
        }
    }

    /**
     * Releases the pipeline now, not whenever the command queue
     * drains: a load wedged on the network must not keep the
     * stream (and its data) alive after the viewer has left.
     * libmpv's client API is thread-safe, so terminate runs on its
     * own thread while a wedged command unwinds on the executor.
     */
    fun destroy() {
        if (destroyed) return
        destroyed = true
        coalescedProperties.clear()
        val context = ctx
        ctx = null
        executor.shutdown()
        if (context != null) {
            // Terminate directly: a "stop" command first could
            // itself wedge behind the load it is meant to kill.
            // mpv_terminate_destroy stops playback and releases
            // every buffer and the network stream with it.
            Thread({
                runCatching { lib.mpv_terminate_destroy(context) }
            }, "MpvEngine-destroy").apply { isDaemon = true }.start()
        }
    }

    private fun submitCoalesced(name: String, value: String) {
        if (destroyed) return
        coalescedProperties[name] = value
        if (!coalescedDrainScheduled.compareAndSet(false, true)) return
        runCatching {
            executor.execute {
                try {
                    while (true) {
                        val pending = coalescedProperties.entries
                            .map { it.key to it.value }
                        if (pending.isEmpty()) break
                        pending.forEach { (key, latest) ->
                            // Only drain the value still current;
                            // a newer drag value stays for the
                            // next pass instead of being overwritten
                            // by this stale snapshot.
                            if (coalescedProperties.remove(key, latest)) {
                                val context = ctx
                                if (context != null && !destroyed) {
                                    runCatching { setProperty(context, key, latest) }
                                }
                            }
                        }
                    }
                } finally {
                    coalescedDrainScheduled.set(false)
                    if (coalescedProperties.isNotEmpty() && !destroyed) {
                        // A value landed between the last pass and
                        // clearing the flag; drain it too.
                        val first = coalescedProperties.entries.firstOrNull()
                        if (first != null) submitCoalesced(first.key, first.value)
                    }
                }
            }
        }.onFailure { coalescedDrainScheduled.set(false) }
    }

    // -- Poll / state / watchdog. --

    private fun poll() {
        val context = ctx ?: return
        val now = System.currentTimeMillis()
        val positionSec = property(context, "time-pos")?.toDoubleOrNull()
        val durationSec = property(context, "duration")?.toDoubleOrNull() ?: 0.0
        val paused = property(context, "pause") == "yes"
        val pausedForCache = property(context, "paused-for-cache") == "yes"
        val seeking = property(context, "seeking") == "yes"
        val eof = property(context, "eof-reached") == "yes"
        val fps = property(context, "estimated-vf-fps")?.toDoubleOrNull() ?: 0.0
        val dropped = property(context, "frame-drop-count")?.toLongOrNull() ?: 0L
        val cacheSpeed = property(context, "cache-speed")?.toLongOrNull() ?: 0L
        val cacheSeconds = property(context, "demuxer-cache-duration")?.toDoubleOrNull() ?: 0.0
        val hwdec = property(context, "hwdec-current").orEmpty()

        val playlistPos = property(context, "playlist-pos")?.toIntOrNull() ?: -1
        val idle = property(context, "idle-active") == "yes" ||
            (playlistPos == -1 && positionSec == null)
        // currentMrl follows the playlist position (gapless advance
        // included), so watchdog recovery reopens the track that is
        // actually playing.
        playlistMrls.getOrNull(playlistPos)?.let { currentMrl = it }
        val playing = !paused && !eof && !idle && positionSec != null
        if (playing && fps > 0 && lastPollAtMs > 0) {
            presentedAccum += fps * ((now - lastPollAtMs) / 1000.0)
        }
        lastPollAtMs = now

        val positionMs = ((positionSec ?: 0.0) * 1000).toLong()
        val decision = watchdog.onSample(
            WedgeWatchdog.Sample(
                positionMs = positionMs,
                playing = playing && !seeking,
                pausedForCache = pausedForCache,
                cacheSpeedBytesPerSec = cacheSpeed,
                demuxerCacheSeconds = cacheSeconds,
                atMs = now
            )
        )
        if (decision == WedgeWatchdog.Decision.RECOVER) {
            recover(context, positionMs)
        }

        val tracks = readTracks(context)
        _state.value = MpvPlaybackState(
            ready = true,
            failed = false,
            playing = playing,
            paused = paused,
            idle = idle,
            pausedForCache = pausedForCache,
            seeking = seeking,
            positionMs = positionMs,
            durationMs = (durationSec * 1000).toLong(),
            bufferedMs = positionMs + (cacheSeconds * 1000).toLong(),
            cacheSeconds = cacheSeconds,
            cacheSpeedBytesPerSec = cacheSpeed,
            volume = property(context, "volume")?.toDoubleOrNull()?.toInt() ?: 100,
            muted = property(context, "mute") == "yes",
            rate = property(context, "speed")?.toFloatOrNull() ?: 1f,
            brightness = property(context, "brightness")?.toIntOrNull() ?: 0,
            videoWidth = property(context, "video-params/w")?.toIntOrNull() ?: 0,
            videoHeight = property(context, "video-params/h")?.toIntOrNull() ?: 0,
            videoCodec = property(context, "video-codec").orEmpty(),
            hwdec = hwdec,
            hwdecEngaged = hwdec.isNotBlank() && hwdec != "no",
            framesPresented = presentedAccum.toLong(),
            framesDropped = dropped,
            audioTracks = tracks.filter { it.type == "audio" },
            subtitleTracks = tracks.filter { it.type == "sub" },
            chapters = readChapters(context),
            ended = eof,
            recoveries = watchdog.recoveriesUsed(),
            playlistPos = playlistPos,
            playlistCount = property(context, "playlist-count")?.toIntOrNull() ?: 0,
            mediaTitle = property(context, "metadata/title").orEmpty(),
            mediaArtist = property(context, "metadata/artist").orEmpty(),
            mediaAlbum = property(context, "metadata/album").orEmpty()
        )

        if (eof && !wasEnded) {
            wasEnded = true
            onEnded?.invoke()
        } else if (!eof) {
            wasEnded = false
        }
    }

    /** The P3 self-recovery: reopen the same stream at the frozen
     *  position. The stream server serves the file again from that
     *  offset; playback continues without the user leaving the video. */
    private fun recover(context: Pointer, positionMs: Long) {
        val mrl = currentMrl ?: return
        SafeLog.w(TAG, "Wedged stream detected at ${positionMs}ms; reopening")
        watchdog.onRecoveryStarted()
        runPlan(context, mpvRecoverCommands(mrl, positionMs))
        _state.value = _state.value.copy(recoveries = watchdog.recoveriesUsed())
    }

    /** Chapters change only when the loaded file does, so the list
     *  is rebuilt only when mpv's chapter count changes. */
    private fun readChapters(context: Pointer): List<MpvChapter> {
        val count = property(context, "chapter-list/count")?.toIntOrNull() ?: 0
        if (count == cachedChapterCount) return cachedChapters
        cachedChapterCount = count
        cachedChapters = (0 until count).mapNotNull { index ->
            val seconds = property(context, "chapter-list/$index/time")?.toDoubleOrNull()
                ?: return@mapNotNull null
            MpvChapter(
                title = property(context, "chapter-list/$index/title").orEmpty(),
                timeMs = (seconds * 1000).toLong()
            )
        }
        return cachedChapters
    }

    private fun readTracks(context: Pointer): List<MpvTrack> {
        val count = property(context, "track-list/count")?.toIntOrNull() ?: return emptyList()
        val key = count.toString() + "/" +
            property(context, "aid").orEmpty() + "/" +
            property(context, "sid").orEmpty()
        if (key == cachedTrackKey) return cachedTracks
        cachedTrackKey = key
        cachedTracks = (0 until count).mapNotNull { index ->
            val type = property(context, "track-list/$index/type") ?: return@mapNotNull null
            MpvTrack(
                id = property(context, "track-list/$index/id")?.toIntOrNull() ?: return@mapNotNull null,
                type = type,
                title = property(context, "track-list/$index/title").orEmpty(),
                language = property(context, "track-list/$index/lang").orEmpty(),
                selected = property(context, "track-list/$index/selected") == "yes"
            )
        }
        return cachedTracks
    }

    // -- Native helpers (engine thread only, except submit itself). --

    private fun submit(action: (Pointer) -> Unit) {
        if (destroyed) return
        executor.execute {
            val context = ctx ?: return@execute
            runCatching { action(context) }
                .onFailure { SafeLog.w(TAG, "mpv call failed: ${it.message}") }
        }
    }

    private fun command(context: Pointer, vararg args: String) {
        // A failed loadfile used to vanish here (return code
        // discarded, no event loop): the track simply never
        // played and nothing said why. Log the command name and
        // code; the audio load watchdog acts on the idle state.
        val result = lib.mpv_command(context, mpvArgs(*args))
        if (result != 0) {
            SafeLog.w(
                TAG,
                "mpv_command ${args.firstOrNull()} failed rc=$result"
            )
        }
    }

    private fun setProperty(context: Pointer, name: String, value: String) {
        val result = lib.mpv_set_property_string(context, name, value)
        if (result != 0) {
            SafeLog.w(TAG, "mpv_set_property $name failed rc=$result")
        }
    }

    private fun property(context: Pointer, name: String): String? {
        val pointer = lib.mpv_get_property_string(context, name) ?: return null
        val value = pointer.getString(0, "UTF-8")
        lib.mpv_free(pointer)
        return value
    }

    private companion object {
        const val POLL_MS = 250L
        const val WID_TIMEOUT_MS = 5_000L
        const val TAG = "MpvEngine"
    }
}
