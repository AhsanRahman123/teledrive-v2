package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.media.StreamProgress
import com.drdisagree.teledrive.desktop.ui.LocalFullscreenController
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.player_audio_track
import com.drdisagree.teledrive.resources.player_more_actions
import com.drdisagree.teledrive.resources.player_queue
import com.drdisagree.teledrive.resources.player_resize_fill
import com.drdisagree.teledrive.resources.player_resize_fit
import com.drdisagree.teledrive.resources.player_resize_mode
import com.drdisagree.teledrive.resources.player_resize_zoom
import com.drdisagree.teledrive.resources.player_subtitle_appearance
import com.drdisagree.teledrive.resources.player_video_scale
import com.drdisagree.teledrive.resources.player_exit_full_screen
import com.drdisagree.teledrive.resources.player_full_screen
import com.drdisagree.teledrive.resources.player_hide_subtitles
import com.drdisagree.teledrive.resources.player_mute
import com.drdisagree.teledrive.resources.player_pause
import com.drdisagree.teledrive.resources.player_play
import com.drdisagree.teledrive.resources.player_repeat_off
import com.drdisagree.teledrive.resources.player_repeat_one
import com.drdisagree.teledrive.resources.player_replay
import com.drdisagree.teledrive.resources.player_scaling
import com.drdisagree.teledrive.resources.player_show_subtitles
import com.drdisagree.teledrive.resources.player_skip_back
import com.drdisagree.teledrive.resources.player_skip_forward
import com.drdisagree.teledrive.resources.player_subtitles_off
import com.drdisagree.teledrive.resources.player_track
import com.drdisagree.teledrive.resources.preview_next
import com.drdisagree.teledrive.resources.preview_previous
import com.drdisagree.teledrive.resources.player_unmute
import java.awt.Point
import java.awt.Toolkit
import java.awt.image.BufferedImage
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import uk.co.caprica.vlcj.media.TrackType
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/**
 * The restored old-app player (2.1.2, Pranto's order): libVLC through
 * vlcj's callback surface, frames conflated into Compose, controls
 * overlaid in the same Compose tree — the mechanism that worked in
 * the first app, with its named issues fixed (instant volume via the
 * latest-wins dispatcher the old code left unwired, preparing state
 * with cancel instead of a blank freeze, seek that acts while
 * dragging, the seek-interval setting). The 2.1.1 libmpv deck player
 * is retired; libmpv remains the audio engine only.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RestoredVideoPlayer(
    mrl: String,
    isAudio: Boolean,
    mediaId: String = mrl,
    modifier: Modifier = Modifier,
    preferredAudioLanguage: String = "",
    preferredSubtitleLanguage: String = "",
    onPreferredAudioLanguage: (String) -> Unit = {},
    onPreferredSubtitleLanguage: (String) -> Unit = {},
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    hasPrevious: Boolean = false,
    hasNext: Boolean = false,
    repeatAll: Boolean = false,
    shuffle: Boolean = false,
    queueItems: List<PlayerQueueItem> = emptyList(),
    currentQueueItemId: String? = null,
    sleepTimerLabel: String = "Sleep timer",
    sleepStopRequest: Int = 0,
    sleepAtTrackEnd: Boolean = false,
    onToggleRepeatAll: () -> Unit = {},
    onToggleShuffle: () -> Unit = {},
    onSelectQueueItem: (String) -> Unit = {},
    onSetSleepTimer: (Long) -> Unit = {},
    onSleepAtTrackEnd: () -> Unit = {},
    onClearSleepTimer: () -> Unit = {},
    onPlaybackFinished: () -> Unit = {},
    onControlsVisibilityChange: (Boolean) -> Unit = {},
    onDelete: () -> Unit = {},
    backgroundPlayback: Boolean = false,
    onBackgroundPlaybackChange: (Boolean) -> Unit = {},
    mediaTitle: String = "",
    seekIntervalSeconds: Int = PlayerSettings.DEFAULT_SEEK_INTERVAL_SECONDS,
    onSeekIntervalChange: (Int) -> Unit = {},
    seekPreviewFile: File? = null,
    onClose: (() -> Unit)? = null,
    /**
     * True download progress for a streamed file, polled while
     * Preparing/buffering so the state names its reason, fetched
     * bytes and speed instead of spinning alone (2.1.2 verdict).
     */
    streamProgress: (suspend () -> StreamProgress?)? = null,
    /**
     * Starvation recovery (2.1.4): re-request the live stream
     * window once, in place, when playback stalls after the first
     * frame. Never moves the window, so it cannot fight readers.
     */
    onStreamRecovery: (() -> Unit)? = null
) {
    // Subtitle appearance (PC-19, report 20): appearance is LibVLC
    // instance configuration — the only channel that demonstrably reaches
    // the Windows freetype renderer (1.6.1 proved instance arguments
    // work; 1.6.3 proved per-media options inert; libVLC has no live
    // variable API). It is therefore applied by swapping the native
    // instance behind the stable PlayerSession facade: the session,
    // its event listener, the render surface and every control binding
    // never change, a candidate instance is proven live before the
    // facade flips to it, and a failed candidate is discarded with the
    // current player untouched. (The 1.6.1/1.6.2 design recreated the
    // player in the open and wedged the controls; the facade exists so
    // that can never happen again.)
    var subtitleAppearance by remember { mutableStateOf(SubtitleAppearanceStore.load()) }
    // Bumped by applySubtitleAppearance: resets the preferred-language
    // track application below, so after an instance swap the chosen
    // audio/subtitle tracks are re-applied on the new player as a
    // backstop to the session's own track restoration.
    var appearanceReloadTick by remember { mutableIntStateOf(0) }
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    var hasCurrentMediaFrame by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var bufferCachePercent by remember { mutableStateOf<Float?>(null) }
    // Preparing readout + watchdog + decoder fallback (2.1.3): when
    // this media started preparing, the last true download progress,
    // and whether the one software-decode restart has been spent.
    var preparingSinceMs by remember(mrl) { mutableLongStateOf(System.currentTimeMillis()) }
    var preparingElapsedMs by remember(mrl) { mutableLongStateOf(0L) }
    var streamProgressSnapshot by remember(mrl) { mutableStateOf<StreamProgress?>(null) }
    var streamSpeedBps by remember(mrl) { mutableLongStateOf(0L) }
    var softwareDecode by remember(mrl) { mutableStateOf(false) }
    var decoderRestartSpent by remember(mrl) { mutableStateOf(false) }
    var restartTick by remember(mrl) { mutableIntStateOf(0) }
    var restartPositionMs by remember(mrl) { mutableLongStateOf(0L) }
    var firstFrameWidth by remember(mrl) { mutableIntStateOf(0) }
    var firstFrameHeight by remember(mrl) { mutableIntStateOf(0) }
    var timeMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var muted by remember { mutableStateOf(false) }
    var controlPreferences by remember { mutableStateOf(PlayerControlPreferencesStore.load()) }
    var volume by remember(mrl) {
        mutableIntStateOf(
            if (controlPreferences.rememberVolume) {
                RememberedPlayerVolume.currentVolume()
            } else {
                100
            }
        )
    }
    var brightness by remember { mutableIntStateOf(100) }
    var rate by remember(mrl) { mutableStateOf(1.0f) }
    var repeatOne by remember { mutableStateOf(false) }
    var trackTick by remember { mutableIntStateOf(0) }
    // Per-video resume: the saved position is loaded when a media starts, applied
    // once its duration is known, and only trusted for further saving once playback
    // is observed near it (a seek that lands elsewhere is a manual seek and ends
    // the restoration). See VideoResumeStore for the position rules.
    var showSubtitleSettings by remember { mutableStateOf(false) }
    var subtitleTrackActive by remember { mutableStateOf(false) }
    var scalePreset by remember(mrl) { mutableStateOf(VideoScalePreset.BEST_FIT) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    // Playback intent (2.1.4): every press toggles what the user
    // asked for, even before the engine event returns; the icon
    // shows the intent and events reconcile it.
    val playbackIntent = remember(isAudio) { PlaybackIntent() }
    var intendedPlaying by remember { mutableStateOf<Boolean?>(null) }
    // Latest seek target not yet confirmed by the position readout,
    // so the readout names where playback is heading instead of
    // lying frozen at the old position while a seek fetches.
    var pendingSeekMs by remember { mutableStateOf<Long?>(null) }
    var appliedVolume by remember { mutableIntStateOf(-1) }
    var resumeSavedPosition by remember(mrl) { mutableStateOf<Long?>(null) }
    var resumeTarget by remember(mrl) { mutableStateOf<Long?>(null) }
    var resumeSettled by remember(mrl) { mutableStateOf(false) }
    var resumeSeekRetried by remember(mrl) { mutableStateOf(false) }
    var lastObservedTimeMs by remember(mrl) { mutableLongStateOf(0L) }
    var scaling by remember { mutableStateOf(VideoScaling.FIT) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var controlsPinned by remember { mutableStateOf(false) }
    var seekFeedbackVisible by remember { mutableStateOf(false) }
    var seekFeedbackTick by remember { mutableIntStateOf(0) }
    var hKeyPressed by remember { mutableStateOf(false) }
    var lastVisibilityInteractionTick by remember { mutableIntStateOf(0) }
    // MediaPlayerEventAdapter outlives individual recompositions; use updated state so
    // a play/resume event cannot reapply the initial 100% / unmuted values.
    val latestVolume = rememberUpdatedState(volume)
    val latestMuted = rememberUpdatedState(muted)
    val latestRepeatOne = rememberUpdatedState(repeatOne)
    val latestSleepAtTrackEnd = rememberUpdatedState(sleepAtTrackEnd)
    val latestOnPlaybackFinished = rememberUpdatedState(onPlaybackFinished)
    val latestOnControlsVisibilityChange = rememberUpdatedState(onControlsVisibilityChange)
    val latestBackgroundPlayback = rememberUpdatedState(backgroundPlayback)
    val latestPlaying = rememberUpdatedState(playing)
    val latestFinished = rememberUpdatedState(finished)
    val playerScope = rememberCoroutineScope()
    // Which player's events and frames may touch this viewer's state. The gate
    // outlives individual players on purpose: an appearance Apply recreates
    // the player, and the retired player's late events must be rejected by
    // identity, not by guard flags the retired teardown itself maintained
    // (see PlayerEventGate). Render callbacks can also finish copying after
    // a media switch, so frames are tagged with the gate's generation.
    val eventGate = remember(isAudio) { PlayerEventGate<MediaPlayer>() }

    // VLC calls its render callback from a native thread. Conflate pending frames before
    // publishing them to Compose so a slow UI frame cannot build an unbounded render backlog.
    // Each ImageBitmap already owns an independent pixel buffer (see ComposeVideoSurface).
    val frameUpdates = remember(isAudio) {
        Channel<Pair<Long, VideoFramePixels>>(capacity = Channel.CONFLATED)
    }
    // Consecutive corrupt/shrunken frames before the decoder fallback
    // restart is spent; a single odd frame during a seek is not a
    // verdict on the decoder.
    val frameStreaks = remember(mrl) { intArrayOf(0, 0) }
    LaunchedEffect(frameUpdates) {
        for ((generation, nextFrame) in frameUpdates) {
            if (generation != eventGate.generation()) continue
            if (!isAudio && !softwareDecode && !decoderRestartSpent) {
                val green = isGreenCorruptionFrame(
                    nextFrame.pixels, nextFrame.width,
                    nextFrame.height, nextFrame.rowBytes
                )
                val shrunken = firstFrameWidth > 0 && isShrunkenFrame(
                    firstFrameWidth, firstFrameHeight,
                    nextFrame.width, nextFrame.height
                )
                frameStreaks[0] = if (green) frameStreaks[0] + 1 else 0
                frameStreaks[1] = if (shrunken) frameStreaks[1] + 1 else 0
                if (green) {
                    // Never publish the green frame: keep the last
                    // good picture while the fallback restart runs.
                    if (frameStreaks[0] >= CORRUPT_FRAME_LIMIT) {
                        decoderRestartSpent = true
                        softwareDecode = true
                        restartPositionMs = timeMs
                        restartTick++
                    }
                    continue
                }
                if (frameStreaks[1] >= SHRUNKEN_FRAME_LIMIT) {
                    decoderRestartSpent = true
                    softwareDecode = true
                    restartPositionMs = timeMs
                    restartTick++
                    frameStreaks[1] = 0
                }
            }
            // Bitmap installation can be expensive for full-resolution frames. Keep that work
            // off the UI dispatcher; only publish a frame if it still belongs to this MRL.
            val image = withContext(Dispatchers.Default) {
                nextFrame.toImageBitmap()
            } ?: continue
            if (generation == eventGate.generation()) {
                if (firstFrameWidth == 0) {
                    firstFrameWidth = nextFrame.width
                    firstFrameHeight = nextFrame.height
                }
                frame = image
                hasCurrentMediaFrame = true
                buffering = false
            }
        }
    }
    DisposableEffect(frameUpdates) {
        onDispose { frameUpdates.close() }
    }

    // Keep high-frequency playback position notifications bounded as well.
    val timeUpdates = remember(isAudio) {
        Channel<Long>(capacity = Channel.CONFLATED)
    }
    LaunchedEffect(timeUpdates) {
        for (position in timeUpdates) timeMs = position
    }
    DisposableEffect(timeUpdates) {
        onDispose { timeUpdates.close() }
    }

    // The viewer's ONE event listener, attached by the session to every
    // native player it creates — the initial player and every appearance
    // swap candidate. Every callback is identity-gated through the
    // viewer-scoped PlayerEventGate: a retired player's listener can still
    // fire during its async teardown, and a swap candidate reports its
    // start before it owns the session; both must be rejected by identity,
    // never by guard flags the emitter itself maintains.
    val playerEventListener = remember(isAudio) {
        object : MediaPlayerEventAdapter() {
                // vlcj event callbacks run on native/event threads. Compose state is only
                // mutated from the player scope, never directly from those callback threads.
                override fun playing(mediaPlayer: MediaPlayer) {
                    if (!eventGate.isCurrent(mediaPlayer)) return
                    if (!eventGate.isExpectedGeneration()) return
                    eventGate.openEvents()
                    playerScope.launch {
                        playing = true
                        playbackIntent.onEngine(true)
                        intendedPlaying = playbackIntent.intended
                        finished = false
                        // VLC's playing event can precede its first video frame. Keep the old
                        // frame covered until the new source has actually rendered a frame.
                        buffering = !isAudio && !hasCurrentMediaFrame
                        // VLC can report the media length before the first playing event. Read
                        // the status here as a fallback so the remaining-time label and seekbar
                        // are initialized even when lengthChanged arrived during opening.
                        val reportedLength = runCatching { mediaPlayer.status().length() }
                            .getOrNull()
                        if (reportedLength != null && reportedLength > 0L) {
                            durationMs = reportedLength
                        }
                        val reportedTime = runCatching { mediaPlayer.status().time() }
                            .getOrNull()
                        if (reportedTime != null && reportedTime >= 0L) {
                            timeMs = reportedTime
                        }
                        trackTick++
                    }
                }

                override fun audioDeviceChanged(mediaPlayer: MediaPlayer, audioDevice: String) {
                    if (!eventGate.isCurrent(mediaPlayer)) return
                    // Windows can replace the default output when USB/Bluetooth earphones are
                    // attached. Re-apply audio state from the Compose scope.
                    playerScope.launch { trackTick++ }
                }

                override fun elementaryStreamAdded(
                    mediaPlayer: MediaPlayer,
                    type: TrackType,
                    id: Int
                ) {
                    if (!eventGate.isCurrent(mediaPlayer)) return
                    playerScope.launch { trackTick++ }
                }

                override fun paused(mediaPlayer: MediaPlayer) {
                    if (!eventGate.isCurrent(mediaPlayer)) return
                    if (!eventGate.isExpectedGeneration()) return
                    if (latestFinished.value) return
                    // A :start-paused load (subtitle Apply while paused) may
                    // never emit a playing event in libVLC, so this paused
                    // report is what opens the event gate for it — under the
                    // same identity + generation checks as playing(). Without
                    // it, the live player's time/length reports were dropped
                    // forever and the transport controls desynced (PC-11).
                    eventGate.openEvents()
                    playerScope.launch {
                        playing = false
                        playbackIntent.onEngine(false)
                        intendedPlaying = playbackIntent.intended
                        // Mirror the playing() fallbacks so a start-paused
                        // load still gets its duration (the seek bar and the
                        // resume seek both key off it) and position.
                        val reportedLength = runCatching { mediaPlayer.status().length() }
                            .getOrNull()
                        if (reportedLength != null && reportedLength > 0L) {
                            durationMs = reportedLength
                        }
                        val reportedTime = runCatching { mediaPlayer.status().time() }
                            .getOrNull()
                        if (reportedTime != null && reportedTime >= 0L) {
                            timeMs = reportedTime
                        }
                        if (isAudio) buffering = false
                    }
                }

                override fun finished(mediaPlayer: MediaPlayer) {
                    if (!eventGate.isCurrent(mediaPlayer)) return
                    if (!eventGate.isExpectedGeneration()) return
                    if (!eventGate.closeEvents()) return
                    playerScope.launch {
                        playing = false
                        finished = true
                        if (!latestRepeatOne.value || latestSleepAtTrackEnd.value) {
                            latestOnPlaybackFinished.value()
                        }
                    }
                }

                override fun buffering(mediaPlayer: MediaPlayer, newCache: Float) {
                    if (
                        eventGate.isCurrent(mediaPlayer) &&
                        eventGate.isExpectedGeneration() &&
                        eventGate.eventsOpen()
                    ) {
                        playerScope.launch {
                            // Once a frame of the current media has been
                            // accepted, the video is by definition rendering:
                            // a streamed source reports cache < 100 for its
                            // whole session, and letting those events
                            // re-raise the spinner left it spinning over a
                            // playing video (PC-16). Cache events may only
                            // drive the spinner before the first frame.
                            if (!hasCurrentMediaFrame) {
                                buffering = newCache < 100f || !isAudio
                                bufferCachePercent =
                                    newCache.takeIf { it > 0f && it < 100f }
                            } else {
                                // Post-first-frame cache reports feed
                                // the starvation readout; the
                                // buffering state itself is raised by
                                // position stall, not by cache noise.
                                bufferCachePercent =
                                    newCache.takeIf { it > 0f && it < 100f }
                            }
                        }
                    }
                }

                override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                    if (eventGate.isCurrent(mediaPlayer) && eventGate.eventsOpen()) {
                        timeUpdates.trySend(newTime)
                    }
                }

                override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                    if (eventGate.isCurrent(mediaPlayer) && eventGate.eventsOpen()) {
                        playerScope.launch { durationMs = newLength }
                    }
                }

                override fun error(mediaPlayer: MediaPlayer) {
                    // Errors before the incoming item reaches playing are returned by
                    // MediaApi.start(); ignore late errors from the outgoing source.
                    if (!eventGate.isCurrent(mediaPlayer)) return
                    if (!eventGate.isExpectedGeneration()) return
                    if (!eventGate.closeEvents()) return
                    eventGate.setAcceptsFrames(false)
                    playerScope.launch {
                        playing = false
                        finished = true
                        buffering = false
                    }
                }
        }
    }

    // The stable player facade (PC-19): created once for this viewer and
    // never replaced. It builds the first native player on the saved
    // appearance's instance and swaps instances behind itself when an
    // appearance is applied, so everything below — controls, effects,
    // the render surface — binds to the session, never to a native
    // player that an Apply could retire.
    val sessionRef = remember {
        java.util.concurrent.atomic.AtomicReference<PlayerSession?>(null)
    }
    val player = remember(isAudio) {
        PlayerSession(
            eventGate = eventGate,
            configurePlayer = { nativePlayer ->
                if (!isAudio) {
                    nativePlayer.videoSurface().set(
                        composeVideoSurface { emitter, image ->
                            val generation = eventGate.generation()
                            // Frames count only from the player the gate
                            // calls current: a swap candidate renders
                            // into the void until the facade flips to it.
                            if (eventGate.isCurrent(emitter) &&
                                eventGate.acceptsFrames()
                            ) {
                                frameUpdates.trySend(generation to image)
                            }
                        }
                    )
                }
                nativePlayer.events().addMediaPlayerEventListener(playerEventListener)
            },
            onSwapSettled = {
                // A swap (or its rollback) completed. Refresh the
                // track-derived state against the now-current player; if
                // the user paused while the swap was in flight, the
                // candidate came up playing — put it back to paused.
                playerScope.launch {
                    trackTick++
                    val session = sessionRef.get()
                    if (session != null &&
                        !latestPlaying.value && !latestFinished.value
                    ) {
                        session.submit {
                            runCatching { session.controls().pause() }
                        }
                    }
                }
            }
        ).also { session -> sessionRef.set(session) }
    }
    var sessionStarted by remember(player) { mutableStateOf(false) }
    LaunchedEffect(player) {
        withContext(Dispatchers.IO) { player.start(subtitleAppearance) }
        sessionStarted = true
    }

    // Render the physical brightness control immediately for video. A successful DDC/CI
    // read will synchronize its value, but an initial transient read failure must not hide it.
    var brightnessAvailable by remember(mrl, isAudio) { mutableStateOf(!isAudio) }
    var brightnessMonitor by remember { mutableStateOf("") }
    var brightnessDragging by remember(mrl) { mutableStateOf(false) }
    var brightnessLastInputAt by remember(mrl) { mutableLongStateOf(0L) }
    val brightnessUpdates = remember(mrl) { Channel<Float>(Channel.CONFLATED) }

    // Mirror Monitorian: read physical monitor brightness, but never let a polling
    // result overwrite an in-progress drag or a value just sent to the monitor.
    LaunchedEffect(mrl, isAudio) {
        if (isAudio) return@LaunchedEffect
        while (isActive) {
            val shouldRead = !brightnessDragging &&
                System.currentTimeMillis() - brightnessLastInputAt >= BRIGHTNESS_READ_GUARD_MS
            if (shouldRead) {
                val reading = withContext(Dispatchers.IO) {
                    WindowsMonitorBrightness.read()
                }
                val stillIdle = !brightnessDragging &&
                    System.currentTimeMillis() - brightnessLastInputAt >= BRIGHTNESS_READ_GUARD_MS
                if (stillIdle && reading != null) {
                    // Once DDC/CI has been detected for this video, keep the slider visible
                    // through temporary monitor-read failures (sleep/wake, focus, hot-plug).
                    brightnessAvailable = true
                    brightness = reading.percent.roundToInt().coerceIn(0, MAX_BRIGHTNESS)
                    brightnessMonitor = reading.monitorDescription
                }
            }
            delay(BRIGHTNESS_POLL_INTERVAL_MS)
        }
    }

    // Latest-value-wins DDC/CI writes avoid flooding the monitor while dragging.
    // The slider itself updates immediately; polling is paused until the write settles.
    LaunchedEffect(brightnessUpdates) {
        for (requested in brightnessUpdates) {
            val applied = withContext(Dispatchers.IO) {
                WindowsMonitorBrightness.setPercent(requested)
            }
            if (applied) brightnessAvailable = true
        }
    }
    DisposableEffect(brightnessUpdates) {
        onDispose { brightnessUpdates.cancel() }
    }

    DisposableEffect(playing, isAudio) {
        ScreenAwake.keepAwake(playing && !isAudio)
        onDispose { ScreenAwake.keepAwake(false) }
    }

    val fullscreenController = LocalFullscreenController.current
    LaunchedEffect(player, mrl, sessionStarted, restartTick) {
        if (!sessionStarted) return@LaunchedEffect
        // Reuse the session's current player for every MRL of this viewer.
        // Recreating native VLC and its render/event channels for every MRL
        // caused the previously-fixed flash/black frame when moving to the
        // next video. Close the event gate while swapping sources so late
        // callbacks from the outgoing item cannot update the incoming item's
        // state. The subtitle appearance does NOT ride on this start: it is
        // instance configuration, already built into the current player's
        // instance (see PlayerSession).
        //
        // The start itself is non-blocking (media().play, not
        // media().start): start() waits for the playing report on the
        // session's one command thread, so on a slow stream every
        // transport, seek and volume command queued behind it for
        // seconds — the dead buttons he recorded on small MP4s.
        // play() returns at once; the event gate, the Preparing
        // readout and the watchdog own the wait from here.
        val isRestart = restartTick > 0
        playbackIntent.reset()
        intendedPlaying = null
        pendingSeekMs = null
        val mediaGeneration = eventGate.beginMedia()
        hasCurrentMediaFrame = false
        while (frameUpdates.tryReceive().isSuccess) Unit
        while (timeUpdates.tryReceive().isSuccess) Unit
        // Keep the last completed frame visible under the buffering overlay until the
        // incoming source produces its first accepted frame; clearing it here caused a flash.
        playing = false
        finished = false
        buffering = true
        bufferCachePercent = null
        preparingSinceMs = System.currentTimeMillis()
        preparingElapsedMs = 0L
        if (isRestart) {
            // Decoder-fallback restart: same media, same position,
            // resume already settled — only the decoder changes.
            timeMs = restartPositionMs
            resumeSavedPosition = null
            resumeTarget = null
            resumeSettled = true
            firstFrameWidth = 0
            firstFrameHeight = 0
        } else {
            durationMs = 0L
            val savedResume = VideoResumeStore.loadPosition(mediaId)
            resumeSavedPosition = if (savedResume > 0L) savedResume else null
            // Resume rides the start (2.1.4): the saved position is
            // the media's start time on first open and reopen alike,
            // instead of a post-start seek racing duration events,
            // the command queue and the stream window (2.1.3 started
            // at 0:00 despite a stored position). The target stays
            // armed for confirmation; until it settles, no early
            // position may overwrite the stored one.
            resumeTarget = if (savedResume > 0L) savedResume else null
            resumeSettled = savedResume <= 0L
            resumeSeekRetried = false
            lastObservedTimeMs = 0L
            timeMs = if (savedResume > 0L) savedResume else 0L
        }
        trackTick++
        val options = videoStartOptions(
            mrl = mrl,
            softwareDecode = softwareDecode,
            startTimeMs = if (isRestart) {
                restartPositionMs
            } else {
                resumeTarget ?: 0L
            }
        )
        player.submit {
            // A newer selection can arrive while this command is waiting in the session's
            // serial executor. Never start an obsolete MRL after a newer generation was
            // requested. The native player is snapshotted at execution time: an appearance
            // swap that flipped the facade while this command waited must not be stopped
            // or started over — the generation checks below abandon this command instead.
            if (eventGate.generation() == mediaGeneration) {
                val nativePlayer = player.currentPlayerOrNull()
                if (nativePlayer != null) {
                    runCatching { nativePlayer.controls().stop() }
                }
                if (eventGate.generation() == mediaGeneration && nativePlayer != null) {
                    eventGate.expectGeneration(mediaGeneration)
                    // stop() has completed the outgoing native transition; only now allow
                    // this source's render callbacks into the generation-tagged frame channel.
                    eventGate.setAcceptsFrames(true)
                    val started = runCatching {
                        nativePlayer.media().play(mrl, *options.toTypedArray())
                    }.getOrDefault(false)
                    val stillCurrent = eventGate.generation() == mediaGeneration
                    if (!started || !stillCurrent) {
                        if (!stillCurrent) {
                            // The generation moved on. Clean up ONLY when
                            // this task's player still owns the gate: if an
                            // appearance swap flipped the facade to a
                            // candidate meanwhile, the gate belongs to the
                            // candidate now and a stale task must never
                            // close it — that was the PC-11 trap.
                            if (eventGate.isCurrent(nativePlayer)) {
                                eventGate.closeEvents()
                                eventGate.setAcceptsFrames(false)
                                eventGate.clearExpected(mediaGeneration)
                                runCatching { nativePlayer.controls().stop() }
                            }
                        } else {
                            eventGate.closeEvents()
                            // Keep this generation associated with the selected MRL so the
                            // user can retry playback with the normal Play control. Its render
                            // callbacks must remain accepted during that retry.
                            eventGate.setAcceptsFrames(true)
                            playerScope.launch {
                                playing = false
                                finished = true
                                buffering = false
                            }
                        }
                    }
                    // No initial volume submit here (2.1.4): a native
                    // setVolume queued before an audio output exists
                    // could block the single audio thread and delay
                    // every later volume change behind it. The
                    // playing-event reapply (latest-wins dispatcher)
                    // restores volume as soon as audio exists.
                }
            }
        }
    }

    // Preparing readout + watchdog: while no frame has arrived, poll
    // the stream's true progress (fetched bytes, speed) for the
    // named Preparing state, and spend the one software-decode
    // restart if the start is genuinely stuck — the small MP4 that
    // would not start until poked. Commands stay live throughout
    // because nothing here blocks the command thread.
    LaunchedEffect(mrl, buffering, restartTick) {
        if (!buffering || isAudio) return@LaunchedEffect
        var lastBytes = -1L
        var lastAt = 0L
        // Poll while Preparing AND while starved after the first
        // frame: both states show honest fetched numbers/speed.
        while (isActive && buffering) {
            val now = System.currentTimeMillis()
            preparingElapsedMs = now - preparingSinceMs
            val progress = streamProgress?.let { runCatching { it() }.getOrNull() }
            if (progress != null) {
                if (lastBytes >= 0L) {
                    streamSpeedBps = streamSpeedBytesPerSecond(
                        lastBytes, lastAt, progress.downloadedBytes, now
                    )
                }
                lastBytes = progress.downloadedBytes
                lastAt = now
                streamProgressSnapshot = progress
            }
            if (!hasCurrentMediaFrame && preparingWatchdogAction(
                    elapsedMs = preparingElapsedMs,
                    hasFrame = hasCurrentMediaFrame,
                    playing = playing,
                    finished = finished,
                    alreadyRestarted = decoderRestartSpent
                ) == PreparingWatchdogAction.RESTART_SOFTWARE_DECODE
            ) {
                decoderRestartSpent = true
                softwareDecode = true
                restartPositionMs = timeMs
                restartTick++
                break
            }
            delay(500L)
        }
    }

    // Post-first-frame buffering truth (2.1.4): when playback is
    // wanted but the position stops advancing (starved seek,
    // pause-resume into a dead window), raise the buffering state
    // with fetched numbers and spend one in-place window recovery
    // per episode. 2.1.3 showed a frozen frame with a Pause icon,
    // no numbers and no recovery, indefinitely.
    val starvationDetector = remember(mrl) { StarvationDetector() }
    LaunchedEffect(mrl, restartTick) {
        if (isAudio) return@LaunchedEffect
        var lastSeenTimeMs = -1L
        while (isActive) {
            delay(500L)
            if (!hasCurrentMediaFrame || finished) continue
            val wantsPlay = intendedPlaying ?: playing
            val advanced = lastSeenTimeMs >= 0L && timeMs != lastSeenTimeMs
            lastSeenTimeMs = timeMs
            val starved = starvationDetector.sample(
                nowMs = System.currentTimeMillis(),
                timeMs = timeMs,
                wantsPlay = wantsPlay,
                finished = finished,
                durationMs = durationMs
            )
            if (starved) {
                if (!buffering) {
                    preparingSinceMs = System.currentTimeMillis()
                    preparingElapsedMs = 0L
                    buffering = true
                }
                if (starvationDetector.consumeRecovery()) {
                    onStreamRecovery?.invoke()
                }
            } else if (buffering && (advanced || !wantsPlay)) {
                // Position is advancing again (or pause was asked):
                // the buffering state has told its truth and ends.
                // A seek that just raised buffering is not cleared
                // until its position actually moves.
                buffering = false
            }
        }
    }

    DisposableEffect(player) {
        onDispose {
            // The session releases its current native player (and any
            // in-flight swap candidate) with serialized native teardown,
            // and retires dedicated appearance instances through
            // VlcFactoryLifecycle — never under a live player. A player
            // parked for background playback by the effect below is
            // excluded: BackgroundPlayback owns its release.
            player.disposeViewer()
        }
    }

    // Background playback: declared after the session effect so it is
    // disposed first when the whole viewer leaves (navigation). It hands
    // the session's current player to BackgroundPlayback instead of
    // letting the teardown above release it.
    DisposableEffect(Unit) {
        onDispose {
            if (latestBackgroundPlayback.value && latestPlaying.value && !latestFinished.value) {
                player.parkCurrent(mediaTitle, mediaId)
            }
        }
    }

    LaunchedEffect(player, durationMs) {
        if (durationMs <= 0L) return@LaunchedEffect
        val saved = resumeSavedPosition ?: return@LaunchedEffect
        resumeSavedPosition = null
        // Resume already rode the start as :start-time. This effect
        // is only the backstop for a saved position that turns out
        // to be at/past the end once duration is known.
        if (videoResumeTarget(saved, durationMs) == null &&
            saved >= durationMs - 1_500L
        ) {
            resumeTarget = null
            resumeSettled = true
            player.submitSeek(0L)
        }
    }

    LaunchedEffect(timeMs) {
        val target = resumeTarget
        if (target != null) {
            // No abandonment on position jumps (2.1.4): delayed or
            // conflated time events legitimately jump >2 s, and
            // 2.1.3 read that as a manual seek, abandoned the
            // resume and overwrote the stored position with the
            // early one. A real manual seek clears the target at
            // the seek site instead.
            when (
                resumeDecision(
                    timeMs = timeMs,
                    targetMs = target,
                    wantsPlay = intendedPlaying ?: playing,
                    elapsedSinceStartMs =
                        System.currentTimeMillis() - preparingSinceMs,
                    alreadyRetried = resumeSeekRetried
                )
            ) {
                ResumeDecision.CONFIRMED -> {
                    resumeTarget = null
                    resumeSettled = true
                }

                ResumeDecision.RETRY -> {
                    resumeSeekRetried = true
                    player.submitSeek(target)
                }

                ResumeDecision.WAIT -> Unit
            }
        }
        lastObservedTimeMs = timeMs
        val pending = pendingSeekMs
        if (pending != null &&
            kotlin.math.abs(timeMs - pending) < 1_500L
        ) {
            pendingSeekMs = null
        }
        if (shouldSaveResumePosition(resumeSettled, timeMs)) {
            VideoResumeStore.savePosition(mediaId, timeMs, durationMs)
        }
    }

    LaunchedEffect(playing) {
        if (!playing && resumeSettled && timeMs > 0L) {
            VideoResumeStore.savePosition(mediaId, timeMs, durationMs, force = true)
        }
    }

    val latestTimeMs = rememberUpdatedState(timeMs)
    val latestDurationMs = rememberUpdatedState(durationMs)
    val latestResumeSettled = rememberUpdatedState(resumeSettled)
    DisposableEffect(mediaId) {
        onDispose {
            // Never overwrite a stored resume with an early or
            // abandoned position from a session where restoration
            // never landed (2.1.4).
            if (shouldSaveResumePosition(
                    latestResumeSettled.value,
                    latestTimeMs.value
                )
            ) {
                VideoResumeStore.savePosition(
                    mediaId,
                    latestTimeMs.value,
                    latestDurationMs.value,
                    force = true
                )
            }
        }
    }

    var lastSleepStopRequest by remember(mrl) {
        mutableIntStateOf(sleepStopRequest)
    }
    LaunchedEffect(player, sleepStopRequest) {
        if (sleepStopRequest > lastSleepStopRequest) {
            lastSleepStopRequest = sleepStopRequest
            playbackIntent.set(false)
            intendedPlaying = false
            player.submit { runCatching { player.controls().pause() } }
            playing = false
        }
    }

    LaunchedEffect(player, repeatAll, sleepAtTrackEnd) {
        // Repeat-current and repeat-all are mutually exclusive. End-of-track sleep
        // must override VLC's native repeat flag so the timer can stop playback.
        if (repeatAll || sleepAtTrackEnd) {
            repeatOne = false
            player.submit { runCatching { player.controls().repeat = false } }
        }
    }

    val trackWord = stringResource(Res.string.player_track)
    val playerFocusRequester = remember { FocusRequester() }
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(mrl) { playerFocusRequester.requestFocus() }
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (!windowInfo.isWindowFocused) {
            // A key release may be delivered to another application during Alt+Tab.
            hKeyPressed = false
        } else {
            playerFocusRequester.requestFocus()
        }
    }

    val togglePlayback: () -> Unit = {
        when {
            finished -> {
                // Replay means restarting the media, not poking
                // play() on a finished/errored player that has no
                // media loaded any more (dead transport, 2.1.2).
                finished = false
                playbackIntent.set(true)
                intendedPlaying = true
                restartPositionMs = 0L
                restartTick++
            }
            else -> {
                // Toggle the intent, not the last engine event
                // (2.1.4): pressing again before the event returns
                // must toggle again, never re-send the same command
                // and swallow the press. Play/pause also never wait
                // behind stale seeks — the command queue coalesces
                // seeks to at most one pending entry.
                val next = playbackIntent.toggle(playing)
                intendedPlaying = next
                if (next) {
                    player.submit { runCatching { player.controls().play() } }
                } else {
                    player.submit { runCatching { player.controls().pause() } }
                }
            }
        }
    }
    val audioDispatcher = remember(player) {
        LatestAudioStateDispatcher(
            // The audio thread, never the command queue: volume must
            // land instantly even while a start/seek occupies the
            // commands (2.1.2: brightness instant, volume seconds late).
            enqueue = { task -> player.submitAudio { task() } },
            apply = { requestedVolume, requestedMuted ->
                runCatching {
                    player.audio().setVolume(requestedVolume)
                    player.audio().isMute = requestedMuted
                }
            },
            onApplied = { applied, _, _ ->
                // Measured submit→applied, on the audio thread;
                // publish for the readout/reconciliation.
                playerScope.launch { appliedVolume = applied }
            }
        )
    }
    fun submitAudioState(requestedVolume: Int, requestedMuted: Boolean) {
        audioDispatcher.submit(requestedVolume, requestedMuted)
    }
    // Volume/mute restoration is submitted to vlcj's serialized player executor.
    // Never call AudioApi directly from an event callback or the Compose UI thread: audio
    // device hot-plug on Windows can temporarily hold native LibVLC audio locks.
    LaunchedEffect(player, mrl, playing, trackTick) {
        if (playing) {
            repeat(AUDIO_OUTPUT_REAPPLY_ATTEMPTS) {
                delay(AUDIO_OUTPUT_REAPPLY_INTERVAL_MS)
                if (!playing) return@LaunchedEffect
                audioDispatcher.submit(
                    latestVolume.value.coerceIn(0, MAX_VOLUME),
                    latestMuted.value
                )
            }
        }
    }

    val toggleMute: () -> Unit = {
        muted = !muted
        submitAudioState(volume, muted)
    }
    // A full save rewrites every preference key, including the volume. Always
    // carry the live volume into it: the snapshot in controlPreferences can be
    // older than the value the debounced volume writer already persisted (or
    // is about to), and an unrelated toggle must never revert it.
    fun persistControlPreferences(updated: PlayerControlPreferences) {
        val synced = updated.copy(volume = volume)
        controlPreferences = synced
        PlayerControlPreferencesStore.save(synced)
    }
    val toggleControlsVisibility: () -> Unit = {
        val showControls = !(controlsVisible || seekFeedbackVisible)
        persistControlPreferences(controlPreferences.copy(showPlayerControls = showControls))
        controlsPinned = false
        seekFeedbackVisible = false
        controlsVisible = showControls
        latestOnControlsVisibilityChange.value(showControls)
        interactionTick++
        lastVisibilityInteractionTick = interactionTick
        // The surface tap is also a keyboard interaction point. Keep the stable player
        // target focused after the chrome visibility state changes.
        playerFocusRequester.requestFocus()
    }
    val revealControlsForSeek: () -> Unit = {
        seekFeedbackVisible = true
        controlsVisible = true
        latestOnControlsVisibilityChange.value(true)
        interactionTick++
        seekFeedbackTick++
    }
    fun setPlayerVolume(value: Int, unmute: Boolean = true) {
        val nextVolume = value.coerceIn(0, MAX_VOLUME)
        volume = nextVolume
        if (nextVolume == 0) {
            muted = true
        } else if (unmute) {
            muted = false
        }
        // Update the shared in-memory volume immediately so a fast media switch uses
        // the latest value; disk persistence is debounced on an IO thread.
        RememberedPlayerVolume.update(
            nextVolume,
            persist = controlPreferences.rememberVolume
        )
        submitAudioState(nextVolume, muted)
    }
    fun adjustPlayerVolume(delta: Int) {
        setPlayerVolume(volume + delta, unmute = delta > 0)
    }

    fun applySubtitleAppearance(next: SubtitleAppearance) {
        val normalized = next.normalized()
        if (normalized == subtitleAppearance) {
            showSubtitleSettings = false
            return
        }
        if (shouldSaveResumePosition(resumeSettled, timeMs)) {
            VideoResumeStore.savePosition(mediaId, timeMs, durationMs, force = true)
        }
        SubtitleAppearanceStore.save(normalized)
        subtitleAppearance = normalized
        // Appearance is instance configuration: the session builds a
        // candidate instance with the new appearance, proves it live on
        // this same media at this same position, and only then flips the
        // facade to it. The controls, the listener and the surface stay
        // bound to the session throughout, and on any failure the current
        // player simply keeps playing with the old appearance (PC-19).
        // The retained frame bitmap is deliberately left alone so the
        // flip does not flash black.
        player.requestAppearance(
            normalized,
            PlayerSession.Capture(
                mrl = mrl,
                positionMs = timeMs,
                wasPlaying = playing,
                wasFinished = finished,
                rate = rate,
                volume = volume,
                muted = muted,
                repeatOne = repeatOne
            )
        )
        // Reset the preferred-language application so the chosen tracks
        // are re-applied on the new player as a backstop to the session's
        // own track restoration.
        appearanceReloadTick++
        showSubtitleSettings = false
        interactionTick++
    }
    fun saveVideoSnapshot() {
        if (isAudio) return
        val snapshotDirectory = File(
            File(System.getProperty("user.home"), "Pictures"),
            "TeleDrive"
        )
        if (!snapshotDirectory.exists() && !snapshotDirectory.mkdirs()) return
        player.submit {
            runCatching {
                player.snapshots().setSnapshotDirectory(snapshotDirectory.absolutePath)
                player.snapshots().save()
            }
        }
    }
    val seekUpdates = remember(player) { Channel<Long>(Channel.CONFLATED) }
    LaunchedEffect(seekUpdates) {
        for (target in seekUpdates) {
            // Drag scrub: throttled, latest-only engine seek. The
            // queue coalesces further, so a slow native setTime can
            // never build a backlog of stale targets (2.1.4).
            player.submitSeek(target)
            delay(SEEK_DRAG_THROTTLE_MS)
        }
    }
    DisposableEffect(seekUpdates) {
        onDispose { seekUpdates.cancel() }
    }
    fun setPlaybackRate(value: Float) {
        val requestedRate = normalizePlaybackRate(value)
        rate = requestedRate
        player.submit { runCatching { player.controls().setRate(requestedRate) } }
        interactionTick++
    }
    fun cycleAudioTrack() {
        player.submit {
            val tracks = runCatching { player.audioTracks(trackWord) }.getOrDefault(emptyList())
            if (tracks.isNotEmpty()) {
                val selected = tracks.indexOfFirst { it.selected }
                val next = tracks[(selected + 1).coerceAtLeast(0) % tracks.size]
                runCatching { player.audio().setTrack(next.id) }
                playerScope.launch {
                    onPreferredAudioLanguage(next.language)
                    trackTick++
                }
            }
        }
    }
    fun cycleSubtitleTrack(reverse: Boolean = false) {
        player.submit {
            val tracks = runCatching { player.textTracks(trackWord) }.getOrDefault(emptyList())
            if (tracks.isNotEmpty()) {
                val selected = tracks.indexOfFirst { it.selected }
                val nextIndex = if (reverse) {
                    if (selected <= 0) tracks.lastIndex else selected - 1
                } else {
                    (selected + 1) % tracks.size
                }
                val next = tracks[nextIndex]
                runCatching { player.subpictures().setTrack(next.id) }
                playerScope.launch {
                    onPreferredSubtitleLanguage(next.language)
                    trackTick++
                }
            }
        }
    }
    fun toggleSubtitles() {
        player.submit {
            val tracks = runCatching { player.textTracks(trackWord) }.getOrDefault(emptyList())
            if (tracks.isNotEmpty()) {
                val selected = tracks.firstOrNull { it.selected }
                if (selected != null) {
                    runCatching { player.subpictures().setTrack(VLC_TRACK_DISABLED) }
                } else {
                    val next = tracks.firstOrNull { it.language == preferredSubtitleLanguage }
                        ?: tracks.first()
                    runCatching { player.subpictures().setTrack(next.id) }
                    playerScope.launch { onPreferredSubtitleLanguage(next.language) }
                }
                playerScope.launch { trackTick++ }
            }
        }
    }

    var languagesApplied by remember(mrl, player, appearanceReloadTick) { mutableStateOf(false) }
    LaunchedEffect(mrl, trackTick, preferredAudioLanguage, preferredSubtitleLanguage) {
        if (languagesApplied || trackTick == 0) return@LaunchedEffect
        val applied = CompletableDeferred<Boolean>()
        runCatching {
            player.submit {
                val audio = runCatching { player.audioTracks(trackWord) }.getOrDefault(emptyList())
                val text = runCatching { player.textTracks(trackWord) }.getOrDefault(emptyList())
                if (audio.isEmpty() && text.isEmpty()) {
                    applied.complete(false)
                } else {
                    if (preferredAudioLanguage.isNotEmpty()) {
                        audio.firstOrNull { it.language == preferredAudioLanguage }
                            ?.let { runCatching { player.audio().setTrack(it.id) } }
                    }
                    if (preferredSubtitleLanguage.isNotEmpty()) {
                        text.firstOrNull { it.language == preferredSubtitleLanguage }
                            ?.let { chosen ->
                                // Clear VLC's auto-selected SPU first, or the
                                // auto track and the chosen track can render
                                // together (doubled subtitles).
                                runCatching {
                                    player.subpictures().setTrack(VLC_TRACK_DISABLED)
                                }
                                runCatching { player.subpictures().setTrack(chosen.id) }
                            }
                    }
                    applied.complete(true)
                }
            }
        }.onFailure { applied.complete(false) }
        if (withTimeoutOrNull(PLAYER_NATIVE_CALL_TIMEOUT_MS) { applied.await() } != true) {
            return@LaunchedEffect
        }
        languagesApplied = true
        trackTick++
    }

    LaunchedEffect(
        mrl,
        playing,
        interactionTick,
        controlsPinned,
        controlPreferences.autoHidePlayerControls,
        controlPreferences.showPlayerControls,
        controlPreferences.hideDelayMillis,
        seekFeedbackVisible
    ) {
        if (!controlPreferences.showPlayerControls) {
            if (controlsVisible) controlsVisible = false
            latestOnControlsVisibilityChange.value(false)
            return@LaunchedEffect
        }
        // Media changes restart this timer but do not reveal controls hidden by the user.
        // Only a real keyboard/pointer interaction may reveal an auto-hidden control bar.
        if (interactionTick != lastVisibilityInteractionTick) {
            lastVisibilityInteractionTick = interactionTick
            if (!controlsVisible) controlsVisible = true
        }
        if (!controlsVisible) {
            latestOnControlsVisibilityChange.value(false)
            return@LaunchedEffect
        }
        latestOnControlsVisibilityChange.value(true)
        if (!controlPreferences.autoHidePlayerControls || controlsPinned) {
            return@LaunchedEffect
        }
        val hideDelay = if (seekFeedbackVisible) {
            SEEK_FEEDBACK_DURATION_MS.milliseconds
        } else {
            controlPreferences.hideDelayMillis.milliseconds
        }
        delay(hideDelay)
        if (!controlsPinned && interactionTick == lastVisibilityInteractionTick) {
            controlsVisible = false
            latestOnControlsVisibilityChange.value(false)
        }
    }

    LaunchedEffect(seekFeedbackTick) {
        if (seekFeedbackTick == 0) return@LaunchedEffect
        seekFeedbackVisible = true
        delay(SEEK_FEEDBACK_DURATION_MS)
        seekFeedbackVisible = false
        if (!controlPreferences.showPlayerControls && !controlsVisible) {
            latestOnControlsVisibilityChange.value(false)
        }
    }

    val latestTogglePlayback by rememberUpdatedState(togglePlayback)
    val latestOnNext by rememberUpdatedState(onNext)
    val latestOnPrevious by rememberUpdatedState(onPrevious)
    DisposableEffect(player) {
        val unregister = MediaKeyHub.register(
            player,
            MediaKeyHub.Handlers(
                onPlayPause = { latestTogglePlayback() },
                onNext = { latestOnNext() },
                onPrevious = { latestOnPrevious() },
                onStop = {
                    player.submit { runCatching { player.controls().pause() } }
                }
            )
        )
        onDispose { unregister() }
    }
    val blankCursor = remember {
        PointerIcon(
            Toolkit.getDefaultToolkit().createCustomCursor(
                BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB),
                Point(0, 0),
                "blank"
            )
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            // Oversized pictures (Fit screen / Center presets) crop at the
            // stage edge, never past it onto the surrounding chrome (PC-8).
            .clipToBounds()
            .onSizeChanged { stageSize = it }
            .focusRequester(playerFocusRequester)
            .onPreviewKeyEvent { event ->
                if (showSubtitleSettings) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyUp) {
                    if (event.key == Key.H) {
                        hKeyPressed = false
                        return@onPreviewKeyEvent true
                    }
                    if (event.key == Key.Delete) return@onPreviewKeyEvent true
                    return@onPreviewKeyEvent false
                }
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val key = event.key
                val ctrl = event.isCtrlPressed
                val alt = event.isAltPressed
                val shift = event.isShiftPressed

                when {
                    key == Key.Delete && !ctrl && !alt && !shift -> {
                        onDelete()
                        interactionTick++
                        true
                    }
                    key == Key.Spacebar && !ctrl && !alt && !shift -> {
                        togglePlayback()
                        interactionTick++
                        true
                    }
                    key == Key.MediaPlayPause -> {
                        togglePlayback()
                        interactionTick++
                        true
                    }
                    key == Key.MediaPlay -> {
                        player.submit { runCatching { player.controls().play() } }
                        interactionTick++
                        true
                    }
                    key == Key.MediaPause -> {
                        player.submit { runCatching { player.controls().pause() } }
                        interactionTick++
                        true
                    }
                    key == Key.S && ctrl && shift && !alt -> {
                        showSubtitleSettings = true
                        interactionTick++
                        true
                    }
                    key == Key.S && shift && !ctrl && !alt -> {
                        saveVideoSnapshot()
                        interactionTick++
                        true
                    }
                    key == Key.MediaStop || (key == Key.S && !shift && !ctrl && !alt) -> {
                        eventGate.closeEvents()
                        eventGate.setAcceptsFrames(false)
                        player.submit { runCatching { player.controls().stop() } }
                        playing = false
                        finished = true
                        timeMs = 0L
                        interactionTick++
                        true
                    }
                    key == Key.C && !ctrl && !alt && !shift -> {
                        val updated = controlPreferences.copy(
                            showPlayerControls = !controlPreferences.showPlayerControls
                        )
                        persistControlPreferences(updated)
                        controlsPinned = updated.showPlayerControls
                        interactionTick++
                        true
                    }
                    key == Key.R && !ctrl && !alt && !shift -> {
                        onToggleRepeatAll()
                        interactionTick++
                        true
                    }
                    key == Key.U && !ctrl && !alt && !shift -> {
                        onToggleShuffle()
                        interactionTick++
                        true
                    }
                    key == Key.F && !ctrl && !alt && !shift -> {
                        fullscreenController?.toggle()
                        interactionTick++
                        fullscreenController != null
                    }
                    key == Key.Escape && !ctrl && !alt && !shift && fullscreenController?.isFullscreen() == true -> {
                        fullscreenController.toggle()
                        true
                    }
                    key == Key.MediaNext -> {
                        onNext()
                        interactionTick++
                        true
                    }
                    key == Key.MediaPrevious -> {
                        onPrevious()
                        interactionTick++
                        true
                    }
                    // W/E are handled by the preview screen so mixed image/video folders
                    // are navigated as one sequence. Player transport buttons stay queue-scoped.
                    !alt && !shift && key == Key.DirectionUp -> {
                        adjustPlayerVolume(VOLUME_STEP)
                        interactionTick++
                        true
                    }
                    !alt && !shift && key == Key.DirectionDown -> {
                        adjustPlayerVolume(-VOLUME_STEP)
                        interactionTick++
                        true
                    }
                    key == Key.M && !ctrl && !alt && !shift -> {
                        toggleMute()
                        interactionTick++
                        true
                    }
                    (key == Key.Plus && !ctrl && !alt) || (key == Key.Equals && shift && !ctrl && !alt) -> {
                        setPlaybackRate(rate * 1.5f)
                        true
                    }
                    key == Key.RightBracket && !ctrl && !alt && !shift -> {
                        setPlaybackRate(rate + FINE_RATE_STEP)
                        true
                    }
                    key == Key.Minus && !ctrl && !alt && !shift -> {
                        setPlaybackRate(rate / 1.5f)
                        true
                    }
                    key == Key.LeftBracket && !ctrl && !alt && !shift -> {
                        setPlaybackRate(rate - FINE_RATE_STEP)
                        true
                    }
                    key == Key.Equals && !shift && !ctrl && !alt -> {
                        setPlaybackRate(1f)
                        true
                    }
                    // Short, dedicated seek shortcuts requested for keyboard users.
                    key == Key.P && !ctrl && !alt && !shift -> {
                        player.submit { runCatching { player.controls().skipTime(-SHORT_KEY_SEEK_STEP_MS) } }
                        revealControlsForSeek()
                        true
                    }
                    key == Key.N && !ctrl && !alt && !shift -> {
                        player.submit { runCatching { player.controls().skipTime(SHORT_KEY_SEEK_STEP_MS) } }
                        revealControlsForSeek()
                        true
                    }
                    key == Key.DirectionLeft && !ctrl && !alt && !shift -> {
                        player.submit { runCatching { player.controls().skipTime(-seekIntervalSeconds * 1_000L) } }
                        revealControlsForSeek()
                        true
                    }
                    key == Key.DirectionRight && !ctrl && !alt && !shift -> {
                        player.submit { runCatching { player.controls().skipTime(seekIntervalSeconds * 1_000L) } }
                        revealControlsForSeek()
                        true
                    }
                    key == Key.DirectionLeft || key == Key.DirectionRight -> {
                        val jumpMs = when {
                            ctrl && alt && !shift -> 300_000L
                            ctrl && !alt && !shift -> 60_000L
                            alt && !ctrl && !shift -> 10_000L
                            shift && !ctrl && !alt -> 3_000L
                            else -> 0L
                        }
                        if (jumpMs == 0L) {
                            false
                        } else {
                            val direction = if (key == Key.DirectionRight) 1L else -1L
                            player.submit {
                                runCatching { player.controls().skipTime(direction * jumpMs) }
                            }
                            revealControlsForSeek()
                            true
                        }
                    }
                    key == Key.L && !ctrl && !alt && !shift -> {
                        repeatOne = !repeatOne
                        if (repeatOne && repeatAll) onToggleRepeatAll()
                        player.submit { runCatching { player.controls().repeat = repeatOne } }
                        interactionTick++
                        true
                    }
                    key == Key.B && !ctrl && !alt && !shift -> {
                        cycleAudioTrack()
                        interactionTick++
                        true
                    }
                    key == Key.V && shift && !ctrl && !alt -> {
                        toggleSubtitles()
                        interactionTick++
                        true
                    }
                    key == Key.V && alt && !ctrl && !shift -> {
                        cycleSubtitleTrack(reverse = true)
                        interactionTick++
                        true
                    }
                    key == Key.V && !ctrl && !alt && !shift -> {
                        cycleSubtitleTrack()
                        interactionTick++
                        true
                    }
                    key == Key.J && !ctrl && !alt && !shift -> {
                        player.submit {
                            runCatching { player.audio().setDelay(player.audio().delay() - SYNC_STEP_US) }
                        }
                        interactionTick++
                        true
                    }
                    key == Key.K && !ctrl && !alt && !shift -> {
                        player.submit {
                            runCatching { player.audio().setDelay(player.audio().delay() + SYNC_STEP_US) }
                        }
                        interactionTick++
                        true
                    }
                    key == Key.G && !ctrl && !alt && !shift -> {
                        player.submit {
                            runCatching {
                                player.subpictures().setDelay(player.subpictures().delay() - SYNC_STEP_US)
                            }
                        }
                        interactionTick++
                        true
                    }
                    key == Key.H && !ctrl && !alt && !shift && !hKeyPressed -> {
                        hKeyPressed = true
                        // Toggle the actual visibility, not only the saved preference:
                        // controls can also be hidden by the auto-hide timer.
                        val showControls = !controlsVisible
                        persistControlPreferences(
                            controlPreferences.copy(showPlayerControls = showControls)
                        )
                        controlsPinned = false
                        controlsVisible = showControls
                        latestOnControlsVisibilityChange.value(showControls)
                        interactionTick++
                        lastVisibilityInteractionTick = interactionTick
                        true
                    }
                    key == Key.H && ctrl && !alt && !shift -> {
                        player.submit {
                            runCatching {
                                player.subpictures().setDelay(player.subpictures().delay() + SYNC_STEP_US)
                            }
                        }
                        interactionTick++
                        true
                    }
                    key == Key.Z && shift && !ctrl && !alt -> {
                        scaling = VideoScaling.FIT
                        interactionTick++
                        true
                    }
                    key == Key.Z && !ctrl && !alt && !shift -> {
                        scaling = VideoScaling.ZOOM
                        interactionTick++
                        true
                    }
                    // VLC uses A to cycle aspect ratio. The embedded Compose player
                    // exposes the matching fit/zoom/fill display modes.
                    key == Key.A && !ctrl && !alt && !shift -> {
                        scaling = scaling.next()
                        interactionTick++
                        true
                    }
                    // VLC's O shortcut toggles automatic scaling.
                    key == Key.O && !ctrl && !alt && !shift -> {
                        scaling = if (scaling == VideoScaling.FIT) {
                            VideoScaling.FILL
                        } else {
                            VideoScaling.FIT
                        }
                        interactionTick++
                        true
                    }
                    else -> false
                }
            }
            .focusable()
            .pointerHoverIcon(
                if (controlsVisible || !controlPreferences.showPlayerControls) {
                    PointerIcon.Default
                } else {
                    blankCursor
                }
            )
            .pointerInput(player, playing, finished, isAudio) {
                detectTapGestures(
                    onTap = { toggleControlsVisibility() }
                )
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Scroll) {
                            val delta = event.changes.firstOrNull()
                                ?.scrollDelta?.y ?: 0f
                            if (delta != 0f) {
                                adjustPlayerVolume(
                                    if (delta < 0) VOLUME_STEP else -VOLUME_STEP
                                )
                                interactionTick++
                            }
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                var lastPosition = Offset.Unspecified
                awaitPointerEventScope {
                    while (true) {
                        // Final pass runs after child buttons/sliders process the
                        // click. Reclaim focus here so Space and the player's other shortcuts
                        // continue working even when a control was just clicked.
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val position = event.changes.firstOrNull()?.position ?: continue
                        when (event.type) {
                            PointerEventType.Press -> {
                                playerFocusRequester.requestFocus()
                                interactionTick++
                            }
                            PointerEventType.Move -> {
                                if (lastPosition != Offset.Unspecified &&
                                    (position - lastPosition).getDistance() > MOVE_THRESHOLD_PX
                                ) {
                                    interactionTick++
                                }
                                lastPosition = position
                            }

                            else -> Unit
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isAudio) {
            AudioStage(
                player = player,
                mediaId = mediaId,
                fallbackTitle = mediaTitle.ifBlank {
                    queueItems.firstOrNull { it.id == currentQueueItemId }?.name
                        ?: queueItems.firstOrNull()?.name
                        ?: ""
                }
            )
        } else {
            frame?.let { current ->
                Image(
                    bitmap = current,
                    contentDescription = null,
                    modifier = Modifier
                        // The video surface fills the fixed stage region and
                        // NEVER changes layout size: showing/hiding the
                        // controls must not resize or move it (PC-8). The
                        // subtitle safe area is applied purely as a layer
                        // transform below (see videoPictureTransform), in the
                        // same pass that knows the controls are visible — no
                        // measured size can lag behind and overflow the stage.
                        .fillMaxSize()
                        .pointerInput(subtitleTrackActive, subtitleAppearance.verticalPosition) {
                            var dragActive = false
                            var startY = 0f
                            var lastY = 0f
                            var startPosition = 0f
                            detectVerticalDragGestures(
                                onDragStart = { offset ->
                                    dragActive = false
                                    if (subtitleTrackActive && size.height > 0) {
                                        val bandHalf = 21.dp.toPx()
                                        val centreY =
                                            subtitleAppearance.verticalPosition * size.height
                                        if (kotlin.math.abs(offset.y - centreY) <= bandHalf) {
                                            dragActive = true
                                            startY = offset.y
                                            lastY = offset.y
                                            startPosition = subtitleAppearance.verticalPosition
                                        }
                                    }
                                },
                                onVerticalDrag = { change, _ ->
                                    if (dragActive) {
                                        lastY = change.position.y
                                        change.consume()
                                    }
                                },
                                onDragEnd = {
                                    if (dragActive && size.height > 0) {
                                        val moved = (startPosition +
                                            (lastY - startY) / size.height)
                                            .coerceIn(0.08f, 0.92f)
                                        if (kotlin.math.abs(
                                                moved - subtitleAppearance.verticalPosition
                                            ) > 0.004f
                                        ) {
                                            applySubtitleAppearance(
                                                subtitleAppearance.copy(
                                                    verticalPosition = moved
                                                )
                                            )
                                        }
                                    }
                                    dragActive = false
                                },
                                onDragCancel = { dragActive = false }
                            )
                        }
                        .graphicsLayer {
                            // Manual scale presets (the VLC-style replacement for
                            // the removed pinch zoom), composed with the
                            // FIT/ZOOM/FILL mode and with the subtitle safe
                            // area: while the controls are visible the picture
                            // is rendered into the area above them, so cues
                            // painted into the frame are never hidden behind
                            // the bar — but the surface itself is the full
                            // fixed stage, and the transform is computed
                            // analytically from the stage size (see
                            // videoPictureTransform), so it cannot jump or
                            // spill over the stage edge when the bar toggles.
                            // The transform NEVER depends on the controls'
                            // visibility (PC-14): the bar overlays the
                            // picture, and the picture stays exactly where
                            // it is when the bar shows or hides. (An earlier
                            // design shifted the picture up by a subtitle
                            // safe area while the bar was visible; on
                            // screen that shift IS the jump the user
                            // recorded, so the inset is permanently zero.)
                            val insetPx = 0f
                            val transform = videoPictureTransform(
                                preset = scalePreset,
                                stageWidth = stageSize.width,
                                stageHeight = stageSize.height,
                                bottomInsetPx = insetPx.roundToInt(),
                                videoWidth = current.width,
                                videoHeight = current.height,
                                resizeMode = scaling
                            )
                            scaleX = transform.scaleX
                            scaleY = transform.scaleY
                            translationY = transform.translationYPx
                        },
                    contentScale = scaling.contentScale
                )
            }
        }

        if (buffering && !finished) {
            if (!hasCurrentMediaFrame && !isAudio) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    CircularWavyProgressIndicator(modifier = Modifier.size(56.dp))
                    Text(
                        text = if (mediaTitle.isBlank()) {
                            "Preparing video…"
                        } else {
                            "Preparing $mediaTitle…"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Never spinner-only: the reason, the true
                    // fetched bytes/percent, the speed, and how
                    // long it has been preparing.
                    Text(
                        text = preparingStatusText(
                            progress = streamProgressSnapshot,
                            bufferCachePercent = bufferCachePercent,
                            speedBytesPerSecond = streamSpeedBps,
                            elapsedMs = preparingElapsedMs
                        ),
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    onClose?.let { close ->
                        TextButton(onClick = close) {
                            Text("Cancel", color = Color.White)
                        }
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularWavyProgressIndicator(modifier = Modifier.size(56.dp))
                    Text(
                        text = preparingStatusText(
                            progress = streamProgressSnapshot,
                            bufferCachePercent = bufferCachePercent,
                            speedBytesPerSecond = streamSpeedBps,
                            elapsedMs = preparingElapsedMs
                        ),
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // The black overlay/shadow he likes, as a settings option:
        // a gradient scrim behind the controls, switchable off and
        // back on from the player settings sheet.
        if (controlPreferences.showBlackOverlay &&
            (controlsVisible || seekFeedbackVisible)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(190.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.55f)
                            )
                        )
                    )
            )
        }

        AnimatedVisibility(
            visible = controlsVisible || seekFeedbackVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            // Anchor the complete control surface to the player viewport, independent of
            // window focus changes, top-bar visibility, and responsive FlowRow wrapping.
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            PlayerControlsBar(
                player = player,
                isAudio = isAudio,
                // Icon shows intent until the engine settles it;
                // buffering shows as buffering, not fake playing.
                playing = intendedPlaying ?: playing,
                buffering = buffering && hasCurrentMediaFrame,
                pendingSeekMs = pendingSeekMs,
                appliedVolume = appliedVolume,
                finished = finished,
                timeMs = timeMs,
                durationMs = durationMs,
                muted = muted,
                volume = volume,
                brightness = brightness,
                brightnessAvailable = brightnessAvailable,
                brightnessMonitor = brightnessMonitor,
                rate = rate,
                repeatOne = repeatOne,
                repeatAll = repeatAll,
                shuffle = shuffle,
                queueItems = queueItems,
                currentQueueItemId = currentQueueItemId,
                sleepTimerLabel = sleepTimerLabel,
                trackTick = trackTick,
                scaling = scaling,
                backgroundPlayback = backgroundPlayback,
                onBackgroundPlaybackChange = onBackgroundPlaybackChange,
                onPrevious = onPrevious,
                onNext = onNext,
                hasPrevious = hasPrevious,
                hasNext = hasNext,
                onSelectAudioTrack = { track ->
                    player.submit { runCatching { player.audio().setTrack(track.id) } }
                    onPreferredAudioLanguage(track.language)
                    trackTick++
                },
                onSelectTextTrack = { track ->
                    val trackId = track?.id ?: VLC_TRACK_DISABLED
                    player.submit {
                        if (trackId != VLC_TRACK_DISABLED) {
                            runCatching {
                                player.subpictures().setTrack(VLC_TRACK_DISABLED)
                            }
                        }
                        runCatching { player.subpictures().setTrack(trackId) }
                    }
                    onPreferredSubtitleLanguage(track?.language.orEmpty())
                    trackTick++
                },
                onInteraction = { interactionTick++ },
                onPlayPause = togglePlayback,
                onSeekTo = { millis ->
                    // A manual seek ends resume restoration truthfully
                    // (instead of the old >2 s jump guess) and commits
                    // at once through the coalescing queue.
                    if (resumeTarget != null) {
                        resumeTarget = null
                        resumeSettled = true
                    }
                    pendingSeekMs = millis
                    if ((intendedPlaying ?: playing) &&
                        kotlin.math.abs(millis - timeMs) > 2_000L
                    ) {
                        preparingSinceMs = System.currentTimeMillis()
                        preparingElapsedMs = 0L
                        buffering = true
                    }
                    player.submitSeek(millis)
                },
                onSeekScrub = { millis ->
                    if (resumeTarget != null) {
                        resumeTarget = null
                        resumeSettled = true
                    }
                    pendingSeekMs = millis
                    seekUpdates.trySend(millis)
                },
                seekIntervalSeconds = seekIntervalSeconds,
                onSeekIntervalChange = onSeekIntervalChange,
                seekPreviewFile = seekPreviewFile,
                onToggleMute = toggleMute,
                onVolumeChange = { setPlayerVolume(it) },
                onBrightnessChange = {
                    val requested = it.coerceIn(0, MAX_BRIGHTNESS)
                    brightness = requested
                    brightnessLastInputAt = System.currentTimeMillis()
                    brightnessUpdates.trySend(requested.toFloat())
                    interactionTick++
                },
                onBrightnessDragging = { dragging ->
                    brightnessDragging = dragging
                    if (!dragging) brightnessLastInputAt = System.currentTimeMillis()
                },
                onControlsKeepVisible = { controlsPinned = it },
                onToggleControlsVisibility = {
                    persistControlPreferences(
                        controlPreferences.copy(showPlayerControls = false)
                    )
                    controlsPinned = false
                    controlsVisible = false
                    latestOnControlsVisibilityChange.value(false)
                    lastVisibilityInteractionTick = interactionTick
                },
                onRate = ::setPlaybackRate,
                onToggleRepeat = {
                    repeatOne = !repeatOne
                    if (repeatOne && repeatAll) onToggleRepeatAll()
                    player.submit { runCatching { player.controls().repeat = repeatOne } }
                },
                onToggleRepeatAll = onToggleRepeatAll,
                onToggleShuffle = onToggleShuffle,
                onSelectQueueItem = onSelectQueueItem,
                onSetSleepTimer = onSetSleepTimer,
                onSleepAtTrackEnd = onSleepAtTrackEnd,
                onClearSleepTimer = onClearSleepTimer,
                onScaling = { scaling = it },
                controlPreferences = controlPreferences,
                onControlPreferencesChange = { updated ->
                    // Setting changes are infrequent, so persist them normally. Enabling
                    // memory captures the current slider value for future media/app launches.
                    persistControlPreferences(updated)
                    if (controlPreferences.rememberVolume) {
                        RememberedPlayerVolume.update(volume, persist = true)
                    }
                    interactionTick++
                },
                subtitleSettingsOpen = showSubtitleSettings,
                onOpenSubtitleSettings = { showSubtitleSettings = true },
                onSubtitlesOnChange = { subtitleTrackActive = it },
                scalePreset = scalePreset,
                onScalePresetChange = { scalePreset = it }
            )
        }

        if (showSubtitleSettings) {
            SubtitleAppearanceDialog(
                appearance = subtitleAppearance,
                onDismiss = { showSubtitleSettings = false },
                onApply = { applySubtitleAppearance(it) }
            )
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun PlayerControlsBar(
    player: PlayerSession,
    isAudio: Boolean,
    playing: Boolean,
    buffering: Boolean = false,
    pendingSeekMs: Long? = null,
    appliedVolume: Int = -1,
    finished: Boolean,
    timeMs: Long,
    durationMs: Long,
    muted: Boolean,
    volume: Int,
    brightness: Int,
    brightnessAvailable: Boolean,
    brightnessMonitor: String,
    rate: Float,
    repeatOne: Boolean,
    repeatAll: Boolean,
    shuffle: Boolean,
    queueItems: List<PlayerQueueItem>,
    currentQueueItemId: String?,
    sleepTimerLabel: String,
    trackTick: Int,
    scaling: VideoScaling,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onInteraction: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekScrub: (Long) -> Unit,
    seekIntervalSeconds: Int,
    onSeekIntervalChange: (Int) -> Unit,
    seekPreviewFile: File?,
    onToggleMute: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onBrightnessDragging: (Boolean) -> Unit,
    onControlsKeepVisible: (Boolean) -> Unit,
    onToggleControlsVisibility: () -> Unit,
    onRate: (Float) -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleRepeatAll: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSelectQueueItem: (String) -> Unit,
    onSetSleepTimer: (Long) -> Unit,
    onSleepAtTrackEnd: () -> Unit,
    onClearSleepTimer: () -> Unit,
    onSelectAudioTrack: (VlcTrack) -> Unit,
    onSelectTextTrack: (VlcTrack?) -> Unit,
    onScaling: (VideoScaling) -> Unit,
    controlPreferences: PlayerControlPreferences,
    onControlPreferencesChange: (PlayerControlPreferences) -> Unit,
    backgroundPlayback: Boolean = false,
    onBackgroundPlaybackChange: (Boolean) -> Unit = {},
    subtitleSettingsOpen: Boolean,
    onOpenSubtitleSettings: () -> Unit,
    onSubtitlesOnChange: (Boolean) -> Unit,
    scalePreset: VideoScalePreset,
    onScalePresetChange: (VideoScalePreset) -> Unit
) {
    var showRateMenu by remember { mutableStateOf(false) }
    var showAudioMenu by remember { mutableStateOf(false) }
    var showSubtitleMenu by remember { mutableStateOf(false) }
    var showScaleMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showQueueMenu by remember { mutableStateOf(false) }
    var showSleepMenu by remember { mutableStateOf(false) }
    var showCustomSleepDialog by remember { mutableStateOf(false) }
    var showCustomSeekDialog by remember { mutableStateOf(false) }
    var customSeekText by remember { mutableStateOf("") }
    var customSeekError by remember { mutableStateOf(false) }
    var customSleepHours by remember { mutableStateOf("0") }
    var customSleepMinutes by remember { mutableStateOf("30") }
    var scrubTarget by remember { mutableStateOf<Float?>(null) }
    val fullscreen = LocalFullscreenController.current
    val trackWord = stringResource(Res.string.player_track)
    var audioTracks by remember(player) { mutableStateOf(emptyList<VlcTrack>()) }
    var textTracks by remember(player) { mutableStateOf(emptyList<VlcTrack>()) }

    // Track enumeration crosses the native LibVLC boundary. Keep it off the Compose
    // thread and serialize it with the rest of this player's native operations.
    LaunchedEffect(player, trackTick, trackWord) {
        val result = CompletableDeferred<Pair<List<VlcTrack>, List<VlcTrack>>>()
        runCatching {
            player.submit {
                val audio = runCatching { player.audioTracks(trackWord) }.getOrDefault(emptyList())
                val text = runCatching { player.textTracks(trackWord) }.getOrDefault(emptyList())
                result.complete(audio to text)
            }
        }.onFailure {
            result.complete(emptyList<VlcTrack>() to emptyList())
        }
        withTimeoutOrNull(PLAYER_NATIVE_CALL_TIMEOUT_MS) { result.await() }?.let { tracks ->
            audioTracks = tracks.first
            textTracks = tracks.second
        }
    }
    val subtitlesOn = textTracks.any { it.selected }
    LaunchedEffect(subtitlesOn) { onSubtitlesOnChange(subtitlesOn) }

    if (showCustomSleepDialog) {
        AlertDialog(
            onDismissRequest = { showCustomSleepDialog = false },
            title = { Text("Custom sleep timer") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customSleepHours,
                        onValueChange = { customSleepHours = it.filter(Char::isDigit).take(3) },
                        label = { Text("Hours") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customSleepMinutes,
                        onValueChange = { customSleepMinutes = it.filter(Char::isDigit).take(2) },
                        label = { Text("Minutes") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val hours = customSleepHours.toLongOrNull() ?: 0L
                        val minutes = customSleepMinutes.toLongOrNull() ?: 0L
                        val durationMs = (hours * 60L + minutes) * 60_000L
                        if (durationMs > 0L) {
                            onSetSleepTimer(durationMs)
                            showCustomSleepDialog = false
                            onInteraction()
                        }
                    }
                ) { Text("Start timer") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomSleepDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCustomSeekDialog) {
        AlertDialog(
            onDismissRequest = { showCustomSeekDialog = false },
            title = { Text("Custom seek interval") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Seconds for the −/+ buttons and arrow keys " +
                            "(${PlayerSettings.MIN_SEEK_INTERVAL_SECONDS}–" +
                            "${PlayerSettings.MAX_SEEK_INTERVAL_SECONDS}, " +
                            "or minutes:seconds like 1:30)."
                    )
                    OutlinedTextField(
                        value = customSeekText,
                        onValueChange = {
                            customSeekText = it.filter { ch ->
                                ch.isDigit() || ch == ':'
                            }.take(6)
                            customSeekError = false
                        },
                        label = { Text("Seek interval") },
                        singleLine = true,
                        isError = customSeekError,
                        supportingText = if (customSeekError) {
                            { Text("Enter seconds, for example 7 or 1:30") }
                        } else {
                            null
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = parseCustomSeekIntervalSeconds(customSeekText)
                        if (parsed == null) {
                            customSeekError = true
                        } else {
                            onSeekIntervalChange(parsed)
                            showCustomSeekDialog = false
                            onInteraction()
                        }
                    }
                ) { Text("Set interval") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomSeekDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (controlPreferences.showBlackOverlay) {
                    Color.Black.copy(alpha = 0.72f)
                } else {
                    Color.Transparent
                },
                RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        val displayedTimeMs = (scrubTarget?.toLong() ?: pendingSeekMs ?: timeMs)
            .coerceAtLeast(0L)
            .let { position -> if (durationMs > 0L) position.coerceAtMost(durationMs) else position }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = Formatters.duration(displayedTimeMs),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
            Text(
                text = if (durationMs > 0L) {
                    "-${Formatters.duration((durationMs - displayedTimeMs).coerceAtLeast(0L))}"
                } else {
                    "--:--"
                },
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
        }
        var hoverFraction by remember { mutableStateOf<Float?>(null) }
        var hoverPreview by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
        val seekWorker = remember(seekPreviewFile) {
            seekPreviewFile?.takeIf { it.isFile }?.let {
                com.drdisagree.teledrive.desktop.media.SeekThumbnailWorker(
                    com.drdisagree.teledrive.desktop.media.MpvSeekThumbnailGrabber()
                )
            }
        }
        DisposableEffect(seekWorker) {
            onDispose { seekWorker?.close() }
        }
        LaunchedEffect(seekWorker, seekPreviewFile, durationMs) {
            val worker = seekWorker ?: return@LaunchedEffect
            val file = seekPreviewFile ?: return@LaunchedEffect
            if (durationMs > 0L) {
                worker.prewarm(file, (1..9).map { step -> durationMs * step / 10 })
            }
        }
        // Zero-height overlay: the chip floats above the bar without
        // taking layout height, so hovering never jumps the bar.
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().height(0.dp)
        ) {
            val fraction = hoverFraction
            if (fraction != null && durationMs > 0L) {
                val targetMs = (fraction * durationMs).toLong()
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset {
                            val bubbleWidthPx = 124.dp.roundToPx()
                            val maxX = (maxWidth.roundToPx() - bubbleWidthPx)
                                .coerceAtLeast(0)
                            IntOffset(
                                x = (fraction * maxWidth.roundToPx() -
                                    bubbleWidthPx / 2).toInt()
                                    .coerceIn(0, maxX),
                                y = seekChipOffsetDp(
                                    hasPreview = hoverPreview != null
                                ).dp.roundToPx()
                            )
                        }
                        .background(
                            Color.Black.copy(alpha = 0.85f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(6.dp)
                ) {
                    hoverPreview?.let { bitmap ->
                        Image(
                            bitmap = bitmap,
                            contentDescription = null,
                            modifier = Modifier.size(width = 112.dp, height = 63.dp),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Text(
                        text = Formatters.duration(targetMs),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
        var seekPointerPressed by remember { mutableStateOf(false) }
        var seekFocused by remember { mutableStateOf(false) }
        Slider(
            value = scrubTarget ?: pendingSeekMs?.toFloat()
                ?: if (durationMs > 0) timeMs.toFloat() else 0f,
            onValueChange = { value ->
                // Hover isolation (2.1.4): only an actual press/drag
                // or keyboard focus may scrub the engine. Hover
                // shows the chip only, never seeks.
                if (!seekScrubAllowed(seekPointerPressed, seekFocused)) {
                    return@Slider
                }
                onInteraction()
                scrubTarget = value
                // Throttled latest-only while dragging (coalesced
                // in the parent and the command queue), commit on
                // release at once.
                onSeekScrub(value.toLong())
            },
            onValueChangeFinished = {
                scrubTarget?.let { target -> onSeekTo(target.toLong()) }
                scrubTarget = null
            },
            valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
            thumb = {
                Box(
                    modifier = Modifier
                        .size(width = THUMB_WIDTH, height = THUMB_HEIGHT)
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        )
                )
            },
            modifier = Modifier.fillMaxWidth()
                .onFocusChanged { seekFocused = it.isFocused }
                .pointerInput(durationMs, seekPreviewFile) {
                    if (durationMs <= 0L) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull() ?: continue
                            when (event.type) {
                                PointerEventType.Move, PointerEventType.Press -> {
                                    if (event.type == PointerEventType.Press) {
                                        seekPointerPressed = true
                                    }
                                    if (size.width > 0) {
                                        val fraction = (change.position.x / size.width)
                                            .coerceIn(0f, 1f)
                                        hoverFraction = fraction
                                        val file = seekPreviewFile
                                        val worker = seekWorker
                                        if (file != null && worker != null) {
                                            val target =
                                                (fraction * durationMs).toLong()
                                            hoverPreview = worker.cachedFrame(file, target)
                                                ?.toComposeImageBitmap()
                                            worker.request(file, target) { position, image ->
                                                javax.swing.SwingUtilities.invokeLater {
                                                    if (hoverFraction != null &&
                                                        kotlin.math.abs(
                                                            (hoverFraction!! * durationMs)
                                                                .toLong() - position
                                                        ) <= 250L
                                                    ) {
                                                        hoverPreview = image.toComposeImageBitmap()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                PointerEventType.Exit, PointerEventType.Release -> {
                                    seekPointerPressed = false
                                    hoverFraction = null
                                    hoverPreview = null
                                    seekWorker?.cancel()
                                }
                                else -> Unit
                            }
                        }
                    }
                }
        )

        var showSliderSettings by remember { mutableStateOf(false) }
        var volumeSliderActive by remember { mutableStateOf(false) }
        var brightnessSliderActive by remember { mutableStateOf(false) }

        LaunchedEffect(
            showSliderSettings,
            showRateMenu,
            showAudioMenu,
            showSubtitleMenu,
            showQueueMenu,
            showSleepMenu,
            showCustomSleepDialog,
            showCustomSeekDialog,
            volumeSliderActive,
            brightnessSliderActive,
            subtitleSettingsOpen,
            showScaleMenu,
            showMoreMenu
        ) {
            onControlsKeepVisible(
                showSliderSettings || showRateMenu || showAudioMenu || showSubtitleMenu ||
                    showQueueMenu || showSleepMenu || showCustomSleepDialog ||
                    showCustomSeekDialog ||
                    volumeSliderActive || brightnessSliderActive || subtitleSettingsOpen ||
                    showScaleMenu || showMoreMenu
            )
        }
        DisposableEffect(Unit) {
            onDispose { onControlsKeepVisible(false) }
        }

        // Menu contents shared between the wide control row's own menus and the
        // narrow row's "More" overflow menu.
        val queueMenuItems: @Composable (onChosen: () -> Unit) -> Unit = { onChosen ->
            queueItems.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.name, maxLines = 1) },
                    leadingIcon = {
                        RadioButton(
                            selected = item.id == currentQueueItemId,
                            onClick = null
                        )
                    },
                    onClick = {
                        onChosen()
                        onSelectQueueItem(item.id)
                        onInteraction()
                    }
                )
            }
        }
        val sleepMenuItems: @Composable (onChosen: () -> Unit) -> Unit = { onChosen ->
            listOf(15L, 30L, 45L, 60L).forEach { minutes ->
                DropdownMenuItem(
                    text = { Text("$minutes minutes") },
                    onClick = {
                        onChosen()
                        onSetSleepTimer(minutes * 60_000L)
                        onInteraction()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text("Custom duration\u2026") },
                onClick = {
                    onChosen()
                    showCustomSleepDialog = true
                }
            )
            DropdownMenuItem(
                text = { Text("End of current track") },
                onClick = {
                    onChosen()
                    onSleepAtTrackEnd()
                    onInteraction()
                }
            )
            if (sleepTimerLabel != "Sleep timer") {
                DropdownMenuItem(
                    text = { Text("Turn off sleep timer") },
                    onClick = {
                        onChosen()
                        onClearSleepTimer()
                        onInteraction()
                    }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerAutoHideSlider(
                icon = if (muted) Icons.AutoMirrored.Filled.VolumeOff
                else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = if (muted) "Unmute video" else "Mute video",
                value = volume.toFloat(),
                valueRange = 0f..MAX_VOLUME.toFloat(),
                autoHide = controlPreferences.autoHideVolumeSlider,
                hideDelayMillis = controlPreferences.hideDelayMillis,
                onButtonClick = {
                    onInteraction()
                    onToggleMute()
                },
                onValueChange = { value ->
                    onInteraction()
                    onVolumeChange(value.roundToInt())
                },
                onActiveChange = { volumeSliderActive = it },
                // Readout names the applied volume, measured at the
                // native call, not only the requested one.
                valueLabel = if (appliedVolume >= 0) {
                    "Volume applied $appliedVolume%"
                } else {
                    "Volume"
                }
            )

            if (!isAudio && brightnessAvailable) {
                PlayerAutoHideSlider(
                    icon = Icons.Filled.Brightness6,
                    contentDescription = if (brightnessMonitor.isBlank()) {
                        "Display brightness"
                    } else {
                        "Display brightness: $brightnessMonitor"
                    },
                    value = brightness.toFloat(),
                    valueRange = 0f..MAX_BRIGHTNESS.toFloat(),
                    autoHide = controlPreferences.autoHideBrightnessSlider,
                    hideDelayMillis = controlPreferences.hideDelayMillis,
                    onButtonClick = onInteraction,
                    onValueChange = { value ->
                        onInteraction()
                        onBrightnessChange(value.roundToInt())
                    },
                    onDraggingChange = onBrightnessDragging,
                    onActiveChange = { brightnessSliderActive = it },
                    expandOnClick = true,
                    valueLabel = "Brightness"
                )
            }

            Box {
                TooltipIconButton(
                    tooltip = "Player slider settings",
                    onClick = {
                        onInteraction()
                        showSliderSettings = true
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Player slider settings",
                        tint = Color.White
                    )
                }
                DropdownMenu(
                    expanded = showSliderSettings,
                    onDismissRequest = { showSliderSettings = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Auto-hide volume slider") },
                        leadingIcon = {
                            Checkbox(
                                checked = controlPreferences.autoHideVolumeSlider,
                                onCheckedChange = null
                            )
                        },
                        onClick = {
                            onControlPreferencesChange(
                                controlPreferences.copy(
                                    autoHideVolumeSlider = !controlPreferences.autoHideVolumeSlider
                                )
                            )
                            onInteraction()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Auto-hide brightness slider") },
                        leadingIcon = {
                            Checkbox(
                                checked = controlPreferences.autoHideBrightnessSlider,
                                onCheckedChange = null
                            )
                        },
                        onClick = {
                            onControlPreferencesChange(
                                controlPreferences.copy(
                                    autoHideBrightnessSlider = !controlPreferences.autoHideBrightnessSlider
                                )
                            )
                            onInteraction()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Auto-hide player buttons") },
                        leadingIcon = {
                            Checkbox(
                                checked = controlPreferences.autoHidePlayerControls,
                                onCheckedChange = null
                            )
                        },
                        onClick = {
                            onControlPreferencesChange(
                                controlPreferences.copy(
                                    autoHidePlayerControls = !controlPreferences.autoHidePlayerControls
                                )
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Show player controls") },
                        leadingIcon = {
                            Checkbox(
                                checked = controlPreferences.showPlayerControls,
                                onCheckedChange = null
                            )
                        },
                        onClick = {
                            onControlPreferencesChange(
                                controlPreferences.copy(
                                    showPlayerControls = !controlPreferences.showPlayerControls
                                )
                            )
                            onControlsKeepVisible(!controlPreferences.showPlayerControls)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Remember volume across media and restarts") },
                        leadingIcon = {
                            Checkbox(
                                checked = controlPreferences.rememberVolume,
                                onCheckedChange = null
                            )
                        },
                        onClick = {
                            onControlPreferencesChange(
                                controlPreferences.copy(
                                    rememberVolume = !controlPreferences.rememberVolume
                                )
                            )
                            onInteraction()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Black overlay behind controls") },
                        leadingIcon = {
                            Checkbox(
                                checked = controlPreferences.showBlackOverlay,
                                onCheckedChange = null
                            )
                        },
                        onClick = {
                            onControlPreferencesChange(
                                controlPreferences.copy(
                                    showBlackOverlay = !controlPreferences.showBlackOverlay
                                )
                            )
                            onInteraction()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Seek interval (−/+ buttons and arrow keys)") },
                        enabled = false,
                        onClick = {}
                    )
                    PlayerSettings.SEEK_INTERVAL_CHOICES.forEach { seconds ->
                        DropdownMenuItem(
                            text = { Text("$seconds seconds") },
                            leadingIcon = {
                                RadioButton(
                                    selected = seekIntervalSeconds == seconds,
                                    onClick = null
                                )
                            },
                            onClick = {
                                onSeekIntervalChange(seconds)
                                onInteraction()
                            }
                        )
                    }
                    // His custom value (2.1.2): any interval, shown
                    // selected when it is not one of the presets.
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (seekIntervalSeconds in
                                    PlayerSettings.SEEK_INTERVAL_CHOICES
                                ) {
                                    "Custom…"
                                } else {
                                    "Custom: $seekIntervalSeconds seconds"
                                }
                            )
                        },
                        leadingIcon = {
                            RadioButton(
                                selected = seekIntervalSeconds !in
                                    PlayerSettings.SEEK_INTERVAL_CHOICES,
                                onClick = null
                            )
                        },
                        onClick = {
                            customSeekText = seekIntervalSeconds.toString()
                            customSeekError = false
                            showSliderSettings = false
                            showCustomSeekDialog = true
                            onInteraction()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Background playback") },
                        leadingIcon = {
                            Checkbox(
                                checked = backgroundPlayback,
                                onCheckedChange = null
                            )
                        },
                        onClick = {
                            onBackgroundPlaybackChange(!backgroundPlayback)
                            onInteraction()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Auto-hide delay (all enabled controls)") },
                        enabled = false,
                        onClick = {}
                    )
                    listOf(1_000L, 2_000L, 3_000L, 5_000L, 10_000L).forEach { delay ->
                        val selected = controlPreferences.hideDelayMillis == delay
                        DropdownMenuItem(
                            text = { Text("${delay / 1_000L} ${if (delay == 1_000L) "second" else "seconds"}") },
                            leadingIcon = {
                                RadioButton(selected = selected, onClick = null)
                            },
                            onClick = {
                                onControlPreferencesChange(
                                    controlPreferences.copy(hideDelayMillis = delay)
                                )
                                onInteraction()
                            }
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TooltipIconButton(
                    tooltip = "Previous video",
                    onClick = { onInteraction(); onPrevious() },
                    enabled = hasPrevious,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(Res.string.preview_previous),
                        tint = if (hasPrevious) Color.White else Color.White.copy(alpha = 0.35f)
                    )
                }
                TooltipIconButton(
                    tooltip = "Rewind $seekIntervalSeconds seconds",
                    onClick = {
                        onInteraction()
                        onSeekTo(
                            (timeMs - seekIntervalSeconds * 1_000L)
                                .coerceAtLeast(0)
                        )
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Replay10,
                        contentDescription = stringResource(Res.string.player_skip_back),
                        tint = Color.White
                    )
                }
                TooltipIconButton(
                    tooltip = if (buffering && playing && !finished) {
                        "Buffering"
                    } else {
                        stringResource(if (finished) Res.string.player_replay else if (playing) Res.string.player_pause else Res.string.player_play)
                    },
                    onClick = { onInteraction(); onPlayPause() },
                    modifier = Modifier.size(44.dp)
                ) {
                    if (buffering && playing && !finished) {
                        // Starved, not playing: say so on the button
                        // itself instead of a fake Pause icon over a
                        // frozen frame (2.1.4).
                        CircularWavyProgressIndicator(
                            modifier = Modifier.size(26.dp)
                        )
                    } else Icon(
                        imageVector = when {
                            finished -> Icons.Filled.Replay
                            playing -> Icons.Filled.Pause
                            else -> Icons.Filled.PlayArrow
                        },
                        contentDescription = stringResource(
                            when {
                                finished -> Res.string.player_replay
                                playing -> Res.string.player_pause
                                else -> Res.string.player_play
                            }
                        ),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                TooltipIconButton(
                    tooltip = "Forward $seekIntervalSeconds seconds",
                    onClick = {
                        onInteraction()
                        onSeekTo(
                            (timeMs + seekIntervalSeconds * 1_000L)
                                .coerceAtMost(durationMs)
                        )
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forward10,
                        contentDescription = stringResource(Res.string.player_skip_forward),
                        tint = Color.White
                    )
                }
                TooltipIconButton(
                    tooltip = "Next video",
                    onClick = { onInteraction(); onNext() },
                    enabled = hasNext,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(Res.string.preview_next),
                        tint = if (hasNext) Color.White else Color.White.copy(alpha = 0.35f)
                    )
                }
            }
            // One stable row at desktop widths; below ~720dp the secondary
            // actions move into a "More" overflow menu instead of wrapping
            // (the wrapping FlowRow made the bar reflow while in use).
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wideControls = maxWidth >= 720.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                Box {
                    TextButton(onClick = {
                        onInteraction()
                        showRateMenu = true
                    }) {
                        Text(text = "${formatPlaybackRate(rate)}x", color = Color.White)
                    }
                    DropdownMenu(
                        expanded = showRateMenu,
                        onDismissRequest = { showRateMenu = false }
                    ) {
                        PLAYBACK_RATE_PRESETS.forEach { value ->
                            DropdownMenuItem(
                                text = { Text("${formatPlaybackRate(value)}x") },
                                onClick = {
                                    showRateMenu = false
                                    onRate(value)
                                }
                            )
                        }
                    }
                }
                TooltipIconButton(
                    tooltip = stringResource(if (repeatOne) Res.string.player_repeat_one else Res.string.player_repeat_off),
                    onClick = { onInteraction(); onToggleRepeat() },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = if (repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        contentDescription = stringResource(
                            if (repeatOne) Res.string.player_repeat_one else Res.string.player_repeat_off
                        ),
                        tint = if (repeatOne) MaterialTheme.colorScheme.primary else Color.White
                    )
                }
                if (wideControls) {
                TooltipIconButton(
                    tooltip = "Repeat all videos",
                    onClick = { onInteraction(); onToggleRepeatAll() },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = "Repeat all videos",
                        tint = if (repeatAll) MaterialTheme.colorScheme.primary else Color.White
                    )
                }
                TooltipIconButton(
                    tooltip = "Shuffle playback queue",
                    onClick = { onInteraction(); onToggleShuffle() },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Shuffle queue",
                        tint = if (shuffle) MaterialTheme.colorScheme.primary else Color.White
                    )
                }
                Box {
                    TooltipIconButton(
                        tooltip = "Open playback queue (${queueItems.size} items)",
                        onClick = { onInteraction(); showQueueMenu = true },
                        enabled = queueItems.isNotEmpty(),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QueueMusic,
                            contentDescription = "Open playback queue (${queueItems.size} items)",
                            tint = if (queueItems.isEmpty()) Color.White.copy(alpha = 0.4f) else Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = showQueueMenu,
                        onDismissRequest = { showQueueMenu = false },
                        modifier = Modifier.heightIn(max = 420.dp)
                    ) {
                        queueMenuItems { showQueueMenu = false }
                    }
                }
                Box {
                    TextButton(
                        onClick = { onInteraction(); showSleepMenu = true }
                    ) {
                        Icon(Icons.Filled.Timer, contentDescription = null, tint = Color.White)
                        Text(
                            sleepTimerLabel,
                            color = if (sleepTimerLabel == "Sleep timer") Color.White
                            else MaterialTheme.colorScheme.primary
                        )
                    }
                    DropdownMenu(
                        expanded = showSleepMenu,
                        onDismissRequest = { showSleepMenu = false }
                    ) {
                        sleepMenuItems { showSleepMenu = false }
                    }
                }
                }
                if (!isAudio) {
                    Box {
                        TooltipIconButton(
                            tooltip = stringResource(if (subtitlesOn) Res.string.player_hide_subtitles else Res.string.player_show_subtitles),
                            onClick = { onInteraction(); showSubtitleMenu = true },
                            enabled = textTracks.isNotEmpty(),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = if (subtitlesOn) Icons.Filled.Subtitles else Icons.Filled.SubtitlesOff,
                                contentDescription = stringResource(
                                    if (subtitlesOn) Res.string.player_hide_subtitles
                                    else Res.string.player_show_subtitles
                                ),
                                tint = if (textTracks.isEmpty()) Color.White.copy(alpha = 0.4f) else Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showSubtitleMenu,
                            onDismissRequest = { showSubtitleMenu = false }
                        ) {
                            TrackMenuItem(
                                label = stringResource(Res.string.player_subtitles_off),
                                selected = !subtitlesOn,
                                onClick = {
                                    showSubtitleMenu = false
                                    onSelectTextTrack(null)
                                }
                            )
                            textTracks.forEach { track ->
                                TrackMenuItem(
                                    label = track.label,
                                    selected = track.selected,
                                    onClick = {
                                        showSubtitleMenu = false
                                        onSelectTextTrack(track)
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(Res.string.player_subtitle_appearance))
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showSubtitleMenu = false
                                    onOpenSubtitleSettings()
                                }
                            )
                        }
                    }
                }
                Box {
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_audio_track),
                        onClick = { onInteraction(); showAudioMenu = true },
                        enabled = audioTracks.isNotEmpty(),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Audiotrack,
                            contentDescription = stringResource(Res.string.player_audio_track),
                            tint = if (audioTracks.isEmpty()) Color.White.copy(alpha = 0.4f) else Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = showAudioMenu,
                        onDismissRequest = { showAudioMenu = false }
                    ) {
                        audioTracks.forEach { track ->
                            TrackMenuItem(
                                label = track.label,
                                selected = track.selected,
                                onClick = {
                                    showAudioMenu = false
                                    onSelectAudioTrack(track)
                                }
                            )
                        }
                    }
                }
                if (!isAudio) {
                    Box {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.player_scaling),
                            onClick = { onInteraction(); showScaleMenu = true },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = when (scaling) {
                                    VideoScaling.FIT -> Icons.Filled.FitScreen
                                    VideoScaling.ZOOM -> Icons.Filled.ZoomOutMap
                                    VideoScaling.FILL -> Icons.Filled.Fullscreen
                                },
                                contentDescription = stringResource(Res.string.player_scaling),
                                tint = Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showScaleMenu,
                            onDismissRequest = { showScaleMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.player_video_scale)) },
                                enabled = false,
                                onClick = {}
                            )
                            VideoScalePreset.entries.forEach { preset ->
                                TrackMenuItem(
                                    label = preset.label,
                                    selected = scalePreset == preset,
                                    onClick = {
                                        showScaleMenu = false
                                        onScalePresetChange(preset)
                                        onInteraction()
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.player_resize_mode)) },
                                enabled = false,
                                onClick = {}
                            )
                            TrackMenuItem(
                                label = stringResource(Res.string.player_resize_fit),
                                selected = scaling == VideoScaling.FIT,
                                onClick = {
                                    showScaleMenu = false
                                    onScaling(VideoScaling.FIT)
                                    onInteraction()
                                }
                            )
                            TrackMenuItem(
                                label = stringResource(Res.string.player_resize_zoom),
                                selected = scaling == VideoScaling.ZOOM,
                                onClick = {
                                    showScaleMenu = false
                                    onScaling(VideoScaling.ZOOM)
                                    onInteraction()
                                }
                            )
                            TrackMenuItem(
                                label = stringResource(Res.string.player_resize_fill),
                                selected = scaling == VideoScaling.FILL,
                                onClick = {
                                    showScaleMenu = false
                                    onScaling(VideoScaling.FILL)
                                    onInteraction()
                                }
                            )
                        }
                    }
                }
                if (!wideControls) {
                    Box {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.player_more_actions),
                            onClick = { onInteraction(); showMoreMenu = true },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreHoriz,
                                contentDescription = stringResource(
                                    Res.string.player_more_actions
                                ),
                                tint = Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Repeat all videos") },
                                leadingIcon = {
                                    Checkbox(checked = repeatAll, onCheckedChange = null)
                                },
                                onClick = {
                                    onToggleRepeatAll()
                                    onInteraction()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Shuffle playback queue") },
                                leadingIcon = {
                                    Checkbox(checked = shuffle, onCheckedChange = null)
                                },
                                onClick = {
                                    onToggleShuffle()
                                    onInteraction()
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.player_queue)) },
                                enabled = false,
                                onClick = {}
                            )
                            queueMenuItems { showMoreMenu = false }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(sleepTimerLabel) },
                                enabled = false,
                                onClick = {}
                            )
                            sleepMenuItems { showMoreMenu = false }
                        }
                    }
                }
                TooltipIconButton(
                    tooltip = "Hide player controls",
                    onClick = { onToggleControlsVisibility() },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VisibilityOff,
                        contentDescription = "Hide player controls",
                        tint = Color.White
                    )
                }
                fullscreen?.let { controller ->
                    TooltipIconButton(
                        tooltip = stringResource(if (controller.isFullscreen()) Res.string.player_exit_full_screen else Res.string.player_full_screen),
                        onClick = { onInteraction(); controller.toggle() },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (controller.isFullscreen()) {
                                Icons.Filled.FullscreenExit
                            } else {
                                Icons.Filled.Fullscreen
                            },
                            contentDescription = stringResource(
                                if (controller.isFullscreen()) Res.string.player_exit_full_screen
                                else Res.string.player_full_screen
                            ),
                            tint = Color.White
                        )
                    }
                }
                }
            }
        }
    }
}

data class PlayerQueueItem(
    val id: String,
    val name: String
)

@Composable
private fun TrackMenuItem(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { RadioButton(selected = selected, onClick = null) },
        onClick = onClick
    )
}

private val PLAYBACK_RATE_PRESETS = listOf(
    0.5f, 0.6f, 0.7f, 0.8f, 0.9f,
    1.0f, 1.15f, 1.2f, 1.25f, 1.3f, 1.4f, 1.5f, 1.75f,
    2.0f, 2.5f, 3.0f, 4.0f
)

private const val PLAYER_NATIVE_CALL_TIMEOUT_MS = 2_500L

/** Consecutive green frames before the software-decode restart. */
private const val CORRUPT_FRAME_LIMIT = 3

/** Consecutive shrunken frames before the software-decode restart. */
private const val SHRUNKEN_FRAME_LIMIT = 5
private const val MOVE_THRESHOLD_PX = 4f
private const val SHORT_KEY_SEEK_STEP_MS = 5_000L
private const val SEEK_DRAG_THROTTLE_MS = 250L
private const val SEEK_FEEDBACK_DURATION_MS = 1_500L
private const val VOLUME_STEP = 5
private const val MAX_VOLUME = 200
private const val MAX_BRIGHTNESS = 100
private const val BRIGHTNESS_POLL_INTERVAL_MS = 2_500L
private const val BRIGHTNESS_READ_GUARD_MS = 1_800L
private const val AUDIO_OUTPUT_REAPPLY_INTERVAL_MS = 250L
private const val AUDIO_OUTPUT_REAPPLY_ATTEMPTS = 3
internal fun normalizePlaybackRate(value: Float): Float =
    (value.coerceIn(0.25f, 4f) * 20f).roundToInt() / 20f

internal fun formatPlaybackRate(value: Float): String =
    String.format(java.util.Locale.ROOT, "%.2f", normalizePlaybackRate(value))
        .trimEnd('0')
        .trimEnd('.')

private const val FINE_RATE_STEP = 0.05f
private const val SYNC_STEP_US = 50_000L
private val THUMB_WIDTH = 5.dp
private val THUMB_HEIGHT = 26.dp

/**
 * Desktop port of Android's AudioStage: album artwork (the file's thumbnail,
 * which for audio is the embedded cover) above title / artist / album lines
 * read from the playing media's metadata, falling back to the file name.
 * Mouse/keyboard behaviour is unchanged — this is layout only; the shared
 * control bar below remains the transport.
 */
@Composable
private fun AudioStage(
    player: PlayerSession,
    mediaId: String,
    fallbackTitle: String
) {
    var metaTitle by remember(mediaId) { mutableStateOf("") }
    var artist by remember(mediaId) { mutableStateOf("") }
    var album by remember(mediaId) { mutableStateOf("") }
    LaunchedEffect(player, mediaId) {
        // Metadata lands shortly after playback starts; poll briefly for it.
        repeat(12) {
            val meta = runCatching { player.media().meta() }.getOrNull()
            if (meta != null) {
                metaTitle = runCatching { meta.get(uk.co.caprica.vlcj.media.Meta.TITLE) }
                    .getOrNull().orEmpty()
                artist = runCatching { meta.get(uk.co.caprica.vlcj.media.Meta.ARTIST) }
                    .getOrNull().orEmpty()
                album = runCatching { meta.get(uk.co.caprica.vlcj.media.Meta.ALBUM) }
                    .getOrNull().orEmpty()
                if (metaTitle.isNotBlank() || artist.isNotBlank()) return@LaunchedEffect
            }
            delay(500)
        }
    }
    var artworkFailed by remember(mediaId) { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(horizontal = 24.dp)
    ) {
        Surface(
            modifier = Modifier.size(260.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            if (!artworkFailed) {
                coil3.compose.AsyncImage(
                    model = com.drdisagree.teledrive.core.media.ThumbnailModel(mediaId),
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onError = { artworkFailed = true }
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Audiotrack,
                        contentDescription = null,
                        modifier = Modifier.size(96.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Text(
            text = metaTitle.ifBlank { fallbackTitle },
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (artist.isNotBlank()) {
            Text(
                text = artist,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        if (album.isNotBlank()) {
            Text(
                text = album,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
