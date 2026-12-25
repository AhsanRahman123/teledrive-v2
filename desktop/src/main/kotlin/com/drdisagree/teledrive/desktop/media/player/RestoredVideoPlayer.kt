package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.ui.ViewerTextInputFocus
import com.drdisagree.teledrive.desktop.media.player.audio.filterQueueIndices
import com.drdisagree.teledrive.desktop.media.player.audio.queueInitialPosition
import com.drdisagree.teledrive.desktop.media.player.audio.queuePageTarget
import com.drdisagree.teledrive.desktop.media.player.audio.queueRestorePosition
import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material.icons.filled.Palette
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalWindowInfo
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
import com.drdisagree.teledrive.desktop.ui.FullscreenSource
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import com.drdisagree.teledrive.domain.model.PlayerIconColor
import com.drdisagree.teledrive.domain.model.PlayerTheme
import com.drdisagree.teledrive.domain.model.SpeedVerify
import com.drdisagree.teledrive.domain.model.PlayerBackingStrength
import com.drdisagree.teledrive.domain.model.PlayerCustomColorsCodec
import com.drdisagree.teledrive.domain.model.playerChromeTokens
import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import org.koin.compose.koinInject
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

/**
 * The old-app player, restored faithfully in 2.1.5 at Pranto's
 * order: libVLC through vlcj's callback surface, frames conflated
 * into Compose, controls overlaid in the same Compose tree, media
 * started with v1's bounded start proof and no options, transport /
 * seek / volume all on the session's one FIFO executor, seek
 * committed once on release. Approved tweaks kept: black overlay,
 * resume, subtitles, speed, next/prev, custom seek interval,
 * instant controls (intent toggle, latest-wins volume), brightness,
 * volume past 100%, honest Preparing numbers. The 2.1.3/2.1.4
 * layers (bounded stream windows, watchdog restarts, scrub-while-
 * dragging, coalescing queue, separate audio thread) are removed.
 * libmpv remains the audio engine only.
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
    streamProgress: (suspend () -> StreamProgress?)? = null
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
    // Ambient backdrop for pillarboxed portrait video
    // (2.1.16): tiny sampled frame, refreshed ~2x/s, drawn
    // stretched behind the picture so the sides carry the
    // picture's colours instead of huge flat black.
    var backdropFrame by remember {
        mutableStateOf<ImageBitmap?>(null)
    }
    var backdropUpdatedAtMs by remember { mutableLongStateOf(0L) }
    var hasCurrentMediaFrame by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var bufferCachePercent by remember { mutableStateOf<Float?>(null) }
    // Preparing readout: when this media started preparing and the
    // last true download progress, so the state names its reason
    // and fetched numbers instead of spinning alone.
    var preparingSinceMs by remember(mrl) { mutableLongStateOf(System.currentTimeMillis()) }
    var preparingElapsedMs by remember(mrl) { mutableLongStateOf(0L) }
    var streamProgressSnapshot by remember(mrl) { mutableStateOf<StreamProgress?>(null) }
    var streamSpeedBps by remember(mrl) { mutableLongStateOf(0L) }
    // Replay from finished/errored restarts the media through the
    // same start effect; nothing else bumps this.
    var restartTick by remember(mrl) { mutableIntStateOf(0) }
    var timeMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var muted by remember { mutableStateOf(false) }
    var controlPreferences by remember { mutableStateOf(PlayerControlPreferencesStore.load()) }
    // Volume persists like brightness (2.1.7): his value, every
    // video, every restart — no drift between items (85 -> 120 ->
    // 107 in the recording) and no toggle that silently resets it.
    var volume by remember(mrl) {
        mutableIntStateOf(RememberedPlayerVolume.currentVolume())
    }
    // His last set brightness, restored exactly (0% stays 0% across
    // videos and restarts); 100 only when he never set one, until the
    // first monitor read syncs it.
    var brightness by remember {
        mutableIntStateOf(
            RememberedPlayerBrightness.currentBrightness() ?: 100
        )
    }
    var brightnessSetByUser by remember {
        mutableStateOf(RememberedPlayerBrightness.currentBrightness() != null)
    }
    var rate by remember(mrl) { mutableStateOf(1.0f) }
    var repeatOne by remember { mutableStateOf(false) }
    var trackTick by remember { mutableIntStateOf(0) }
    // Per-video resume: the saved position is loaded when a media starts, applied
    // once its duration is known, and only trusted for further saving once playback
    // is observed near it (a seek that lands elsewhere is a manual seek and ends
    // the restoration). See VideoResumeStore for the position rules.
    var showSubtitleSettings by remember { mutableStateOf(false) }
    var subtitleTrackActive by remember { mutableStateOf(false) }
    // Fill/zoom persists per user (2026-12-24): his last choice
    // opens every video, instead of resetting to Best fit/FIT
    // per video. Setters below write it back on every change.
    var scalePreset by remember {
        mutableStateOf(PlayerSettings.videoScalePreset)
    }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    // Playback intent (2.1.4): every press toggles what the user
    // asked for, even before the engine event returns; the icon
    // shows the intent and events reconcile it.
    val playbackIntent = remember(isAudio) { PlaybackIntent() }
    var intendedPlaying by remember { mutableStateOf<Boolean?>(null) }
    var appliedVolume by remember { mutableIntStateOf(-1) }
    var resumeSavedPosition by remember(mrl) { mutableStateOf<Long?>(null) }
    var resumeTarget by remember(mrl) { mutableStateOf<Long?>(null) }
    var resumeSettled by remember(mrl) { mutableStateOf(false) }
    var resumeSeekRetried by remember(mrl) { mutableStateOf(false) }
    var lastObservedTimeMs by remember(mrl) { mutableLongStateOf(0L) }
    // Last manual seek target, for the stall watchdog's one re-seek.
    var seekTargetMs by remember(mrl) { mutableStateOf<Long?>(null) }
    var scaling by remember {
        mutableStateOf(PlayerSettings.videoScaling)
    }
    fun applyScaling(mode: VideoScaling) {
        scaling = mode
        PlayerSettings.videoScaling = mode
    }
    fun applyScalePreset(preset: VideoScalePreset) {
        scalePreset = preset
        PlayerSettings.videoScalePreset = preset
    }
    var controlsVisible by remember { mutableStateOf(true) }
    var pipOpen by remember { mutableStateOf(false) }
    // Measured tray (+ open look-panel) height in px, reported by
    // the controls bar: the subtitle-safe picture inset. While
    // controls are up and subtitles are on, the picture renders
    // into the area above the tray so burned-in white cues never
    // sit under the (possibly white Light/Strong) tray unreadable
    // (2026-12-24). The inset ANIMATES, so showing/hiding the
    // controls glides the picture instead of the instant jump
    // PC-14 rejected; with subtitles off it stays zero and the
    // picture never moves.
    var chromeInsetPx by remember { mutableIntStateOf(0) }
    // Brightness honesty (2026-12-24): what the monitor actually
    // did with his saved value, verified by readback after each
    // write. His saved value itself is never overridden.
    var brightnessApplyState by remember {
        mutableStateOf(BrightnessApplyState.UNKNOWN)
    }
    // Items 14/16 player customisation + contrast guard, live from
    // Settings -> Playback. Auto follows the app theme; the tint is
    // guarded to read on white and black scenes alike.
    val settingsRepository = koinInject<SettingsRepository>()
    val playerPrefs by settingsRepository.preferences.collectAsState(initial = null)
    val appDark = MaterialTheme.colorScheme.background.let {
        (0.299f * it.red + 0.587f * it.green + 0.114f * it.blue) < 0.5f
    }
    // One token decision shared with the Settings preview
    // (playerChromeTokens): what he picks there is exactly what
    // renders here, every combination readable on bright and dark
    // scenes. Before 2.1.7 the two surfaces computed different
    // alphas and Transparent/Auto diverged — customisation that
    // looked like it did nothing.
    val chromeTokens = playerChromeTokens(
        theme = playerPrefs?.playerTheme ?: PlayerTheme.AUTO,
        iconColor = playerPrefs?.playerIconColor ?: PlayerIconColor.THEME_DEFAULT,
        customIconArgb = PlayerCustomColorsCodec.parse(
            playerPrefs?.playerCustomColors.orEmpty()
        )["dark.icon"],
        backing = playerPrefs?.playerBackingStrength ?: PlayerBackingStrength.SOFT,
        appDark = appDark
    )
    // Independent controls (2.1.11): tint = exact icon colour,
    // text = neutral panel foreground, accent = tint (or panel
    // foreground for Theme) for seek/chips/active toggles,
    // halo = contrasting glyph edge. No fixed app primary.
    val chromeTint = Color(chromeTokens.tintArgb)
    val chromeText = Color(chromeTokens.textArgb)
    val chromeAccent = Color(chromeTokens.accentArgb)
    val chromeOnAccent = Color(chromeTokens.onAccentArgb)
    // F3 same-pole edge + readable accent words.
    val chromeAccentEdge = Color(chromeTokens.accentEdgeArgb)
    val chromeAccentText = Color(chromeTokens.accentTextArgb)
    val chromeHalo = Color(chromeTokens.haloArgb)
        .copy(alpha = chromeTokens.haloAlpha)
    val chromeScrim = Color(chromeTokens.scrimArgb)
        .copy(alpha = chromeTokens.scrimAlpha)
    val chromeBacking = Color(chromeTokens.backingArgb)
        .copy(alpha = chromeTokens.backingAlpha)
    var speedToast by remember { mutableStateOf<String?>(null) }
    // Activity clock for show-on-move / hide-after-idle: a plain
    // holder, never snapshot state (2.1.19 flicker fix). The old
    // per-move tick recomposed the whole player and restarted
    // the idle timer on every mouse-move event.
    val controlsActivity = remember {
        VideoControlsActivity(System.currentTimeMillis())
    }
    var controlsPinned by remember { mutableStateOf(false) }
    var seekFeedbackVisible by remember { mutableStateOf(false) }
    var seekFeedbackTick by remember { mutableIntStateOf(0) }
    // Tray ends the video area (2.1.16 spec): whenever the
    // tray is visible the picture renders above its top edge,
    // so subtitles — external cues AND burned-in text the app
    // cannot detect — are never under the tray. The old
    // subtitle-track-only inset left burned-in cues covered.
    // Tray hidden restores full height; the inset animates
    // and the surface layout never resizes (PC-8).
    val subtitleInsetTargetPx = if (
        !isAudio &&
        (controlsVisible || seekFeedbackVisible)
    ) {
        chromeInsetPx.toFloat()
    } else {
        0f
    }
    val subtitleInsetPx by animateFloatAsState(
        targetValue = subtitleInsetTargetPx,
        animationSpec = tween(durationMillis = 220),
        label = "subtitleInset"
    )
    var hKeyPressed by remember { mutableStateOf(false) }
    // MediaPlayerEventAdapter outlives individual recompositions; use updated state so
    // a play/resume event cannot reapply the initial 100% / unmuted values.
    val latestVolume = rememberUpdatedState(volume)
    val latestMuted = rememberUpdatedState(muted)
    val latestRepeatOne = rememberUpdatedState(repeatOne)
    val latestSleepAtTrackEnd = rememberUpdatedState(sleepAtTrackEnd)
    val latestOnPlaybackFinished = rememberUpdatedState(onPlaybackFinished)
    val latestOnControlsVisibilityChange = rememberUpdatedState(onControlsVisibilityChange)
    // F5: synchronous local toggle state; park/stop on leave
    // reads this, not the async persisted echo.
    val backgroundToggle = rememberBackgroundToggleState(
        backgroundPlayback
    )
    val effectiveBackgroundPlayback = backgroundToggle.effective
    val latestBackgroundPlayback = rememberUpdatedState(
        effectiveBackgroundPlayback
    )
    val onBackgroundToggle: (Boolean) -> Unit = { enabled ->
        backgroundToggle.onToggle(enabled)
        onBackgroundPlaybackChange(enabled)
    }
    val latestPlaying = rememberUpdatedState(playing)
    val latestDurationMs = rememberUpdatedState(durationMs)
    val latestBuffering = rememberUpdatedState(buffering)
    val latestFinished = rememberUpdatedState(finished)
    val playerScope = rememberCoroutineScope()
    // Which player's events and frames may touch this viewer's state. The gate
    // outlives individual players on purpose: an appearance Apply recreates
    // the player, and the retired player's late events must be rejected by
    // identity, not by guard flags the retired teardown itself maintained
    // (see PlayerEventGate). Render callbacks can also finish copying after
    // a media switch, so frames are tagged with the gate's generation.
    val eventGate = remember(isAudio) { PlayerEventGate<MediaPlayer>() }

    // Volume discipline (2.1.10): chosen gain present from the
    // first audible frame on open/switch/resume/restart, live
    // increases above 100% ramped gradually with no sudden jump.
    // See VolumeStartGuard for the mode rules and the VLC-parity
    // per-media :volume option.
    val volumeGuard = remember(isAudio) { VolumeStartGuard() }

    // VLC calls its render callback from a native thread.
    // Frames land in the session-owned pooled latest-frame
    // slot (superseded dropped before copy, see
    // ComposeVideoSurface); this conflated channel is only
    // the wakeup, tagged with generation + emitting player.
    // Each ImageBitmap owns an independent pixel buffer.
    val frameUpdates = remember(isAudio) {
        Channel<Pair<Long, MediaPlayer>>(
            capacity = Channel.CONFLATED
        )
    }
    LaunchedEffect(frameUpdates) {
        for ((generation, emitter) in frameUpdates) {
            if (generation != eventGate.generation()) continue
            if (!eventGate.isCurrent(emitter)) continue
            val nextFrame = VideoFrameSinkRegistry
                .takeFrame(emitter) ?: continue
            // Bitmap installation can be expensive for full-resolution frames. Keep that work
            // off the UI dispatcher; only publish a frame if it still belongs to this MRL.
            val image = withContext(Dispatchers.Default) {
                nextFrame.toImageBitmap()
            } ?: continue
            if (generation == eventGate.generation()) {
                frame = image
                hasCurrentMediaFrame = true
                buffering = false
                val nowMs = System.currentTimeMillis()
                if (nowMs - backdropUpdatedAtMs >= 500L) {
                    backdropUpdatedAtMs = nowMs
                    backdropFrame = withContext(
                        Dispatchers.Default
                    ) {
                        sampleFramePixels(nextFrame)
                            ?.toImageBitmap()
                    }
                }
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
                        val reportedLength = PlayerNativeGates
                            .tryRead(mediaPlayer) {
                                runCatching { mediaPlayer.status().length() }
                                    .getOrNull()
                            }
                        if (reportedLength != null && reportedLength > 0L) {
                            durationMs = reportedLength
                        }
                        val reportedTime = PlayerNativeGates
                            .tryRead(mediaPlayer) {
                                runCatching { mediaPlayer.status().time() }
                                    .getOrNull()
                            }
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
                        val reportedLength = PlayerNativeGates
                            .tryRead(mediaPlayer) {
                                runCatching { mediaPlayer.status().length() }
                                    .getOrNull()
                            }
                        if (reportedLength != null && reportedLength > 0L) {
                            durationMs = reportedLength
                        }
                        val reportedTime = PlayerNativeGates
                            .tryRead(mediaPlayer) {
                                runCatching { mediaPlayer.status().time() }
                                    .getOrNull()
                            }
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
    // Native operations for the volume guard runners. Every call
    // is gated on the current native player and re-checks the
    // guard generation/token INSIDE the gate: a stale runner
    // either applies before the new start's gated mute/play
    // (harmless, on the outgoing media) or sees the new
    // generation inside the gate and aborts — it can never
    // unmute or raise the new media. Sleeps live in the runners,
    // outside the gate. No native call runs on the UI thread.
    val volumeOps = remember {
        object : VolumeNativeOps {
            private fun gatedApply(
                volume: Int,
                muted: Boolean,
                stillValid: () -> Boolean
            ): Boolean {
                val session = sessionRef.get() ?: return false
                val nativePlayer = session.currentPlayerOrNull()
                    ?: return false
                val gate = PlayerNativeGates.gateFor(nativePlayer)
                return gate.withNative {
                        if (session.currentPlayerOrNull() !== nativePlayer ||
                            !stillValid()
                        ) {
                            false
                        } else {
                            gate.markAudioNativeCall()
                            runCatching {
                                if (muted) {
                                    nativePlayer.audio().isMute = true
                                    nativePlayer.audio()
                                        .setVolume(volume)
                                } else {
                                    nativePlayer.audio()
                                        .setVolume(volume)
                                    nativePlayer.audio().isMute = false
                                }
                            }
                            true
                        }
                    } ?: false
            }

            private fun gatedReadback(
                stillValid: () -> Boolean
            ): Int? {
                val session = sessionRef.get() ?: return null
                val nativePlayer = session.currentPlayerOrNull()
                    ?: return null
                val gate = PlayerNativeGates.gateFor(nativePlayer)
                return gate.withNative {
                        if (session.currentPlayerOrNull() !== nativePlayer ||
                            !stillValid()
                        ) {
                            null
                        } else {
                            gate.markAudioNativeCall()
                            runCatching {
                                nativePlayer.audio().volume()
                            }.getOrNull()
                        }
                    }
            }

            override fun applyStart(
                generation: Long,
                volume: Int,
                muted: Boolean
            ): Boolean = gatedApply(volume, muted) {
                volumeGuard.isCurrent(generation)
            }

            override fun readbackStart(generation: Long): Int? =
                gatedReadback { volumeGuard.isCurrent(generation) }

            override fun applyLive(
                volume: Int,
                muted: Boolean
            ): Boolean = gatedApply(volume, muted) {
                // F2: never land a gain while disposing or
                // while an in-viewer stop is quiescing audio.
                val snapshot = volumeGuard.snapshot()
                !volumeGuard.isDisposing() &&
                    !volumeGuard.isStopQuiesced() &&
                    snapshot.mode == VolumeStartGuard.Mode.NONE &&
                    snapshot.target.muted == muted &&
                    (muted || snapshot.target.volume == volume)
            }

            override fun applyRamp(
                token: Long,
                volume: Int,
                muted: Boolean
            ): Boolean = gatedApply(volume, muted) {
                volumeGuard.isRampCurrent(token)
            }

            override fun readbackLive(): Int? = gatedReadback { true }

            override fun onApplied(volume: Int) {
                playerScope.launch { appliedVolume = volume }
            }

            override fun logStartReadback(
                generation: Long,
                chosenVolume: Int,
                readbackVolume: Int?,
                mode: VolumeStartGuard.Mode
            ) {
                // Warn level on purpose: this one line per start
                // is the his-PC proof of the immediate-apply
                // start (chosen vs first readback), and it must
                // survive non-verbose logging.
                SafeLog.w(
                    "VolumeStartGuard",
                    "start gen=$generation mode=$mode " +
                        "chosen=$chosenVolume " +
                        "firstReadback=$readbackVolume"
                )
            }
        }
    }
    val volumeSleep: (Long) -> Unit = { Thread.sleep(it) }

    val player = remember(isAudio) {
        PlayerSession(
            eventGate = eventGate,
            configurePlayer = { nativePlayer ->
                if (!isAudio) {
                    // One surface per native player for its
                    // whole life (2.1.16): set only on first
                    // configuration. On mini-bar expand the
                    // adopted player is already playing and
                    // libVLC never renegotiates a swapped
                    // callback surface — frames kept flowing
                    // to the old viewer's dead channel and the
                    // expanded player was black. Adoption now
                    // only repoints the sink/providers.
                    val firstSurface = VideoFrameSinkRegistry.attach(
                        player = nativePlayer,
                        stageSize = {
                            stageSize.width to stageSize.height
                        },
                        scaling = { scaling to scalePreset }
                    ) { emitter ->
                        val generation = eventGate.generation()
                        // Frames count only from the player the gate
                        // calls current: a swap candidate renders
                        // into its own slot until the facade flips
                        // to it; its wakeups are gated out here.
                        if (eventGate.isCurrent(emitter) &&
                            eventGate.acceptsFrames()
                        ) {
                            frameUpdates.trySend(
                                generation to emitter
                            )
                        }
                    }
                    if (firstSurface) {
                        nativePlayer.videoSurface().set(
                            // Stage-capped frame copy (2026-12-24):
                            // VLC scales into the picture's on-stage
                            // size before the copy, not full source
                            // resolution. Providers read the
                            // registry, so an adopting viewer
                            // supplies its own stage/scaling;
                            // loading/streaming itself untouched.
                            composeVideoSurface(
                                stageSize = {
                                    VideoFrameSinkRegistry
                                        .stageSize(nativePlayer)
                                },
                                scaling = {
                                    VideoFrameSinkRegistry
                                        .scaling(nativePlayer)
                                },
                                offerFrame = {
                                    emitter, source,
                                    width, height, rowBytes ->
                                    VideoFrameSinkRegistry
                                        .offerFrame(
                                            emitter, source,
                                            width, height,
                                            rowBytes
                                        )
                                },
                                onFrameReady = { emitter ->
                                    VideoFrameSinkRegistry
                                        .wake(emitter)
                                }
                            )
                        )
                    }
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
            },
            volumeGuard = volumeGuard,
            volumeOps = volumeOps,
            latestAudioState = {
                latestVolume.value.coerceIn(0, MAX_VOLUME) to
                    latestMuted.value
            },
            // Teardown detaches listener + surface inside the
            // player's gate, before release (2.1.9 C1).
            detachPlayer = { nativePlayer ->
                runCatching {
                    nativePlayer.events()
                        .removeMediaPlayerEventListener(playerEventListener)
                }
                runCatching { nativePlayer.videoSurface().set(null) }
                VideoFrameSinkRegistry.detach(nativePlayer)
            }
        ).also { session -> sessionRef.set(session) }
    }
    var sessionStarted by remember(player) { mutableStateOf(false) }
    // Background return adoption (2.1.12): when this viewer
    // opens the parked video, it adopts the parked player
    // instead of starting a new one — same stream, same
    // position, no reload. The media-start effect below
    // consumes this and seeds time/duration/playing.
    var adoptedParked by remember(player) {
        mutableStateOf<ParkedVideo?>(null)
    }
    LaunchedEffect(player) {
        val parkedState = BackgroundPlayback.state.value
        val adopted = if (!isAudio && mediaId.isNotBlank() &&
            parkedState?.mediaId == mediaId
        ) {
            val parked = BackgroundPlayback.takeParked()
            when {
                parked == null -> null
                parked.mediaId != mediaId -> {
                    // Raced a different park: hand it back;
                    // start() below replaces it, as a new
                    // preview always has.
                    BackgroundPlayback.park(
                        parked.player, parked.factory,
                        parked.title, parked.mediaId
                    )
                    null
                }
                else -> withContext(Dispatchers.IO) {
                    if (player.adoptParked(parked, subtitleAppearance)) {
                        parked
                    } else {
                        BackgroundPlayback.park(
                            parked.player, parked.factory,
                            parked.title, parked.mediaId
                        )
                        null
                    }
                }
            }
        } else {
            null
        }
        if (adopted == null) {
            withContext(Dispatchers.IO) {
                player.start(subtitleAppearance)
            }
        } else {
            adoptedParked = adopted
        }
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
            // Once he has set a brightness, his value wins forever:
            // polling syncs only a never-set slider. A monitor that
            // ignores or resets DDC must not resurrect 100% over his
            // 0% on the next video (2.1.6 verdict).
            val shouldRead = !brightnessSetByUser && !brightnessDragging &&
                System.currentTimeMillis() - brightnessLastInputAt >= BRIGHTNESS_READ_GUARD_MS
            if (shouldRead) {
                val reading = withContext(Dispatchers.IO) {
                    WindowsMonitorBrightness.read()
                }
                val stillIdle = !brightnessSetByUser && !brightnessDragging &&
                    System.currentTimeMillis() - brightnessLastInputAt >= BRIGHTNESS_READ_GUARD_MS
                if (stillIdle && reading != null) {
                    // Once DDC/CI has been detected for this video, keep the slider visible
                    // through temporary monitor-read failures (sleep/wake, focus, hot-plug).
                    brightnessAvailable = true
                    // Auto (never set): a readback is never
                    // shown as his choice and never persisted;
                    // a DDC read of 0 (unsupported/ignored DDC
                    // reporting minimum) must not paint the
                    // slider 0% — Auto keeps the last sane
                    // display value until he sets one (2.1.16).
                    brightness = autoBrightnessDisplay(
                        currentDisplay = brightness,
                        readbackPercent = reading.percent
                            .roundToInt()
                    )
                    brightnessMonitor = reading.monitorDescription
                }
            }
            delay(BRIGHTNESS_POLL_INTERVAL_MS)
        }
    }

    // Latest-value-wins DDC/CI writes avoid flooding the monitor while dragging.
    // The slider itself updates immediately; polling is paused until the write settles.
    LaunchedEffect(mrl, isAudio) {
        if (!isAudio && brightnessSetByUser) {
            brightnessUpdates.trySend(brightness.toFloat())
        }
    }
    LaunchedEffect(brightnessUpdates) {
        for (requested in brightnessUpdates) {
            // Write, then READ BACK and say what happened: his
            // saved value stays exactly as he set it (0% stays
            // 0%), but the label no longer pretends an ignored
            // DDC write landed (2026-12-24).
            val (applied, readback) = withContext(Dispatchers.IO) {
                val wrote = WindowsMonitorBrightness.setPercent(requested)
                val reading = if (wrote) {
                    WindowsMonitorBrightness.read()
                } else {
                    null
                }
                wrote to reading?.percent?.roundToInt()
            }
            if (applied) brightnessAvailable = true
            brightnessApplyState = resolveBrightnessApplyState(
                requestedPercent = requested.roundToInt(),
                writeSucceeded = applied,
                readbackPercent = readback
            )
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
        // Adopted parked player (2.1.12): it is already playing
        // this media at its position — skip the media start and
        // the resume seek entirely, seed the readouts from the
        // parked snapshot, and let time/length/frame events
        // (gate already open) take over. Consumed once: a later
        // switch back to this MRL starts normally.
        val adopted = adoptedParked
        if (adopted != null && adopted.mediaId == mediaId &&
            restartTick == 0
        ) {
            adoptedParked = null
            playbackIntent.set(adopted.playing)
            intendedPlaying = adopted.playing
            playing = adopted.playing
            finished = false
            buffering = false
            bufferCachePercent = null
            timeMs = adopted.positionMs.coerceAtLeast(0L)
            durationMs = adopted.durationMs.coerceAtLeast(0L)
            // Picture at once on expand (2.1.16): seed the
            // newest frame the parked player rendered (waiting
            // slot first, else retained last frame — the same
            // frame the mini bar was drawing), so a paused
            // adoption is not black until play/seek.
            (VideoFrameSinkRegistry.takeFrame(adopted.player)
                ?: VideoFrameSinkRegistry
                    .lastFrame(adopted.player))
                ?.toImageBitmap()?.let { seeded ->
                    frame = seeded
                    hasCurrentMediaFrame = true
                }
            resumeSavedPosition = null
            resumeTarget = null
            resumeSettled = true
            resumeSeekRetried = false
            lastObservedTimeMs = timeMs
            trackTick++
            return@LaunchedEffect
        }
        // Reuse the session's current player for every MRL of this viewer.
        // Recreating native VLC and its render/event channels for every MRL
        // caused the previously-fixed flash/black frame when moving to the
        // next video. Close the event gate while swapping sources so late
        // callbacks from the outgoing item cannot update the incoming item's
        // state. The subtitle appearance does NOT ride on this start: it is
        // instance configuration, already built into the current player's
        // instance (see PlayerSession).
        //
        // Start with v1's bounded start proof restored
        // (2026-12-19 slice 1): 2.1.6 made play() non-blocking
        // and dropped BoundedMediaStart, so a source that errored
        // or wedged before Playing had no timeout and its
        // error/finished was dropped by the event gate — black
        // Preparing forever. startMediaBoundedOutcome caps the
        // proof wait at 10 s; failure lands in the branch below
        // and surfaces honestly. Volume and play/pause keep their
        // own threads (the minor v1 fixes), so they never queue
        // behind this wait; seek and rate queue at most the
        // bound, exactly as in v1. The only media option is the
        // per-media :volume gain (2.1.10, see VolumeStartGuard);
        // no :network-caching/:http-reconnect options ride along.
        val isRestart = restartTick > 0
        playbackIntent.reset()
        intendedPlaying = null
        val mediaGeneration = eventGate.beginMedia()
        hasCurrentMediaFrame = false
        if (!isRestart) {
            // Different media: a waiting frame from the
            // outgoing item must never be taken as the
            // incoming item's first frame. Replay (restart)
            // keeps it — same media, picture stays.
            player.currentPlayerOrNull()?.let { current ->
                VideoFrameSinkRegistry.clearWaiting(current)
            }
        }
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
        timeMs = 0L
        durationMs = 0L
        if (isRestart) {
            // Replay from finished: start over, no resume.
            resumeSavedPosition = null
            resumeTarget = null
            resumeSettled = true
            resumeSeekRetried = false
            lastObservedTimeMs = 0L
        } else {
            val savedResume = VideoResumeStore.loadPosition(mediaId)
            resumeSavedPosition = if (savedResume > 0L) savedResume else null
            resumeTarget = null
            resumeSettled = savedResume <= 0L
            resumeSeekRetried = false
            lastObservedTimeMs = 0L
        }
        trackTick++
        // Engine volume is per-media in libVLC. 2.1.11 start:
        // mute + setVolume(chosen) gated before play, play with
        // NO per-media option (dropped: first readback was -1
        // on every start on his PC, so it only bought a ramp),
        // then setVolume(chosen) + unmute synchronously the
        // moment play() returns — before the new media can be
        // audible, so a switch at the 150 cap starts at cap
        // immediately with no ramp delay and no snap. The
        // guard runner after STARTED only verifies; below-100%
        // /muted holds muted until verified, exactly 100%
        // stays seamless.
        val rememberedVolume = RememberedPlayerVolume.currentVolume()
        val rememberedMuted = muted
        volumeGuard.begin(mediaGeneration, rememberedVolume, rememberedMuted)
        player.submitStart {
            // A newer selection can arrive while this command is waiting in the session's
            // serial executor. Never start an obsolete MRL after a newer generation was
            // requested. The native player is snapshotted at execution time: an appearance
            // swap that flipped the facade while this command waited must not be stopped
            // or started over — the generation checks below abandon this command instead.
            if (eventGate.generation() == mediaGeneration) {
                val nativePlayer = player.currentPlayerOrNull()
                if (nativePlayer != null) {
                    // Stop the outgoing source before attaching
                    // another item — with the dispose discipline
                    // (F2): cancel ramp, join the audio runner,
                    // quiet window after the last gain change,
                    // generation re-checked, then stop(). A bare
                    // stop could land <200 ms after a ramp step.
                    player.stopCurrentQuietly {
                        eventGate.generation() == mediaGeneration
                    }
                }
                if (eventGate.generation() == mediaGeneration && nativePlayer != null) {
                    eventGate.expectGeneration(mediaGeneration)
                    // stop() has completed the outgoing native transition; only now allow
                    // this source's render callbacks into the generation-tagged frame channel.
                    eventGate.setAcceptsFrames(true)
                    // Mute + set the chosen gain before play
                    // (every mode except seamless 100), so the
                    // new media can never open at the ~100
                    // default and then jump, nor louder than
                    // chosen below 100.
                    val startTarget = volumeGuard
                        .snapshot(mediaGeneration)?.target
                    if (volumeGuard.needsPreMute(mediaGeneration) &&
                        startTarget != null
                    ) {
                        player.withNativeCurrent {
                            PlayerNativeGates.gateFor(nativePlayer)
                                .markAudioNativeCall()
                            runCatching {
                                nativePlayer.audio().isMute = true
                                nativePlayer.audio()
                                    .setVolume(startTarget.volume)
                            }
                        }
                    }
                    // Bounded start (v1 1.6.26 P4, restored): caps
                    // the proof wait so one wedged source cannot
                    // block every later switch/control, and an
                    // error/timeout surfaces within 10 s instead of
                    // black forever. No media options: the
                    // :volume option was dropped in 2.1.11.
                    val outcome = startMediaBoundedOutcome(
                        nativePlayer,
                        mrl,
                        onPlayIssued = {
                            // Immediate apply (2.1.11): the
                            // moment play() returns, on this
                            // start thread and before the proof
                            // wait, set the chosen gain and
                            // unmute (above-100) — the gain is
                            // in place before the media is
                            // audible, so switching at cap has
                            // no ramp, no lag, no snap. HOLD
                            // stays muted; its runner unmutes
                            // after verification. Latest target
                            // wins over the begin-time capture.
                            val target = volumeGuard
                                .snapshot(mediaGeneration)?.target
                            if (target != null &&
                                !volumeGuard.isDisposing() &&
                                volumeGuard.needsPreMute(
                                    mediaGeneration
                                ) &&
                                !target.muted &&
                                target.volume > 100
                            ) {
                                player.withNativeCurrent {
                                    PlayerNativeGates
                                        .gateFor(nativePlayer)
                                        .markAudioNativeCall()
                                    runCatching {
                                        nativePlayer.audio()
                                            .setVolume(target.volume)
                                        nativePlayer.audio()
                                            .isMute = false
                                    }
                                }
                                volumeGuard.noteEngine(target.volume)
                            }
                        }
                    )
                    val stillCurrent = eventGate.generation() == mediaGeneration
                    // FAILED/FINISHED/stale: the media is inaudible,
                    // so restoring the chosen volume/mute cannot
                    // snap. finishStart returns null when a newer
                    // start already owns the guard — then nothing
                    // here may touch the audio state.
                    fun restoreVolumeAfterStart() {
                        val target = volumeGuard
                            .finishStart(mediaGeneration) ?: return
                        if (eventGate.isCurrent(nativePlayer)) {
                            player.withNativeCurrent {
                                PlayerNativeGates.gateFor(nativePlayer)
                                    .markAudioNativeCall()
                                runCatching {
                                    nativePlayer.audio()
                                        .setVolume(target.volume)
                                    nativePlayer.audio().isMute =
                                        target.muted
                                }
                            }
                        }
                        volumeGuard.noteEngine(target.volume)
                    }
                    if (!stillCurrent) {
                        // The generation moved on while the start was
                        // waiting. Clean up ONLY when this task's
                        // player still owns the gate (v1 PC-11 trap:
                        // an appearance swap candidate owns it then).
                        if (eventGate.isCurrent(nativePlayer)) {
                            eventGate.closeEvents()
                            eventGate.setAcceptsFrames(false)
                            eventGate.clearExpected(mediaGeneration)
                            // Same quiet stop (F2); identity
                            // re-checked inside the session.
                            player.stopCurrentQuietly {
                                eventGate.isCurrent(nativePlayer)
                            }
                        }
                        restoreVolumeAfterStart()
                    } else if (outcome == MediaStartOutcome.FAILED) {
                        restoreVolumeAfterStart()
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
                    } else if (outcome == MediaStartOutcome.FINISHED &&
                        !eventGate.eventsOpen()
                    ) {
                        // Finished before Playing: the event gate
                        // dropped that report (closeEvents guard),
                        // so this branch is the one place the
                        // completed playback is surfaced — finished
                        // state plus the same auto-next door the
                        // finished event uses. If playing opened the
                        // gate first, the event handler owns it and
                        // this does not run twice.
                        eventGate.closeEvents()
                        restoreVolumeAfterStart()
                        playerScope.launch {
                            playing = false
                            finished = true
                            buffering = false
                            if (!latestRepeatOne.value ||
                                latestSleepAtTrackEnd.value
                            ) {
                                latestOnPlaybackFinished.value()
                            }
                        }
                    } else {
                        // STARTED (or finished after playing opened
                        // the gate): verify/ramp the gain on the
                        // audio executor. The commands FIFO is free
                        // immediately; transport keeps its own
                        // thread; a user volume change during the
                        // runner updates the guard target and wins.
                        player.submitAudioTask {
                            runVolumeStart(
                                volumeGuard,
                                mediaGeneration,
                                volumeOps,
                                volumeSleep
                            )
                        }
                    }
                }
            }
        }
    }

    // Preparing readout: while buffering, poll the stream's true
    // progress (fetched bytes, speed) so the named Preparing state
    // tells the truth instead of spinning alone. No watchdog, no
    // restart — the old player simply starts.
    LaunchedEffect(mrl, buffering, restartTick) {
        if (!buffering || isAudio) return@LaunchedEffect
        var lastBytes = -1L
        var lastAt = 0L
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
            delay(500L)
        }
    }

    // Stall watchdog (2.1.6): position frozen while the user asked
    // for play is buffering, named truthfully with fetched numbers —
    // never a Pause icon claiming playing over a frozen frame for
    // 38 s. One re-seek to the target he clicked is the way out if
    // the first seek's data never lands; the stream layer's
    // newest-reader rule does the rest.
    LaunchedEffect(mrl, restartTick, isAudio) {
        if (isAudio) return@LaunchedEffect
        var lastTime = -1L
        var lastChangeAtMs = System.currentTimeMillis()
        var reseekDoneFor: Long? = null
        while (isActive) {
            delay(1_000L)
            val wantsPlay = intendedPlaying ?: playing
            if (!wantsPlay || finished || !hasCurrentMediaFrame) {
                lastTime = timeMs
                lastChangeAtMs = System.currentTimeMillis()
                continue
            }
            if (timeMs != lastTime) {
                lastTime = timeMs
                lastChangeAtMs = System.currentTimeMillis()
                if (buffering) buffering = false
                continue
            }
            val frozenMs = System.currentTimeMillis() - lastChangeAtMs
            if (frozenMs >= STALL_BUFFERING_MS && !buffering) {
                preparingSinceMs = System.currentTimeMillis()
                preparingElapsedMs = 0L
                buffering = true
            }
            val target = seekTargetMs
            if (frozenMs >= STALL_RESEEK_MS && target != null &&
                reseekDoneFor != target
            ) {
                reseekDoneFor = target
                lastChangeAtMs = System.currentTimeMillis()
                player.submit {
                    runCatching { player.controls().setTime(target) }
                }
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
            val action = backgroundLeaveAction(
                backgroundPlaybackEnabled =
                    latestBackgroundPlayback.value,
                hasSession = videoHasSession(
                    playing = latestPlaying.value,
                    durationMs = latestDurationMs.value,
                    buffering = latestBuffering.value
                ),
                finished = latestFinished.value,
                // 2.1.19: a switch inside the viewer claims the
                // target before this player disposes — superseded,
                // so it releases instead of parking into the mini
                // bar over the resolving target. A deliberate leave
                // still parks (claim names this file, or the
                // preview already cleared it).
                supersededByNewSurface = !viewerClaimAllowsPark(
                    claimFileId = BackgroundPlayback.viewerClaim.value,
                    mediaId = mediaId
                )
            )
            if (action == BackgroundLeaveAction.KEEP_PLAYING) {
                player.parkCurrent(mediaTitle, mediaId)
            }
        }
    }

    // Resume the old way: once duration is known, one setTime to
    // the saved position. Until restoration settles, no early
    // position may overwrite the stored one.
    LaunchedEffect(player, durationMs) {
        if (durationMs <= 0L) return@LaunchedEffect
        val saved = resumeSavedPosition ?: return@LaunchedEffect
        resumeSavedPosition = null
        val target = videoResumeTarget(saved, durationMs)
        if (target == null) {
            resumeSettled = true
        } else {
            resumeTarget = target
            SafeLog.d("RestoredVideoPlayer", "resume seek submitted targetMs=$target")
            player.submit { runCatching { player.controls().setTime(target) } }
        }
    }

    LaunchedEffect(timeMs) {
        val target = resumeTarget
        if (target != null) {
            // A manual seek clears the target at the seek site; here
            // only confirm, or retry once if playback is running well
            // below the target (the resume seek did not land).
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
                    SafeLog.d("RestoredVideoPlayer", "resume seek landed")
                    resumeTarget = null
                    resumeSettled = true
                }

                ResumeDecision.RETRY -> {
                    resumeSeekRetried = true
                    player.submit { runCatching { player.controls().setTime(target) } }
                }

                ResumeDecision.WAIT -> Unit
            }
        }
        lastObservedTimeMs = timeMs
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
            player.submitTransport { runCatching { player.controls().pause() } }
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
                restartTick++
            }
            else -> {
                // Toggle the intent, not the last engine event:
                // pressing again before the event returns must
                // toggle again, never re-send the same command and
                // swallow the press (truthful play/pause, kept).
                val next = playbackIntent.toggle(playing)
                intendedPlaying = next
                // Dedicated transport thread: play/pause never queue
                // behind a blocking stop/seek on the command FIFO.
                if (next) {
                    player.submitTransport { runCatching { player.controls().play() } }
                } else {
                    player.submitTransport { runCatching { player.controls().pause() } }
                }
            }
        }
    }
    // The one loop door (button + R/L keys): off -> all -> one.
    val cycleLoop: () -> Unit = {
        val next = LoopMode.of(repeatAll, repeatOne).next()
        repeatOne = next == LoopMode.ONE
        if ((next == LoopMode.ALL) != repeatAll) onToggleRepeatAll()
        player.submit { runCatching { player.controls().repeat = repeatOne } }
    }
    // Pause-then-won't-resume guard: intent says play, engine still
    // paused after 2s, not buffering — re-issue play once.
    var intentSinceMs by remember(mrl) { mutableLongStateOf(0L) }
    var playReissued by remember(mrl) { mutableStateOf(false) }
    LaunchedEffect(intendedPlaying) {
        intentSinceMs = System.currentTimeMillis()
        playReissued = false
    }
    // Finished watchdog (2.1.7): if the engine never delivers its
    // finished event (streamed source, generation race), the last
    // frame froze with no up-next. Position at the end, intent to
    // play, and no movement for 2.5s = finished; route through the
    // same door as the real event, once.
    LaunchedEffect(mrl, finished) {
        if (finished) return@LaunchedEffect
        var lastSeenTime = -1L
        var frozenSinceMs = 0L
        while (true) {
            delay(500)
            val atEnd = shouldTreatAsFinished(
                timeMs = timeMs,
                durationMs = durationMs,
                intendedPlaying = intendedPlaying,
                buffering = buffering,
                finished = finished
            )
            if (!atEnd) {
                lastSeenTime = timeMs
                frozenSinceMs = 0L
                continue
            }
            if (timeMs != lastSeenTime) {
                lastSeenTime = timeMs
                frozenSinceMs = System.currentTimeMillis()
                continue
            }
            if (frozenSinceMs == 0L) {
                frozenSinceMs = System.currentTimeMillis()
                continue
            }
            if (System.currentTimeMillis() - frozenSinceMs >= 2_500L) {
                playing = false
                finished = true
                if (!repeatOne || sleepAtTrackEnd) {
                    latestOnPlaybackFinished.value()
                }
                break
            }
        }
    }
    LaunchedEffect(mrl, intendedPlaying, playing, buffering, finished) {
        if (intendedPlaying != true || playing) return@LaunchedEffect
        delay(2_100L)
        if (shouldReissuePlay(
                intendedPlaying = intendedPlaying,
                enginePlaying = playing,
                finished = finished,
                buffering = buffering,
                msSinceIntent = System.currentTimeMillis() - intentSinceMs,
                alreadyReissued = playReissued
            )
        ) {
            playReissued = true
            SafeLog.d("RestoredVideoPlayer", "re-issuing play: intent unmet")
            player.submitTransport { runCatching { player.controls().play() } }
        }
    }
    val audioDispatcher = remember(player) {
        LatestAudioStateDispatcher(
            // Dedicated audio thread, the brightness model (2.1.6):
            // volume never queues behind start/stop/seek on the
            // transport FIFO. Latest-wins means a drag applies only
            // its newest value instead of queueing every tick.
            // The apply itself is guard-aware (2.1.10): it decides
            // from the guard's latest target at execution time —
            // direct for lowering/mute/at-or-below-100/small steps,
            // a gradual readback-paced ramp for a large live
            // increase above 100% (no sudden jump), muted apply
            // during a start hold, defer during an option start.
            // The submitted values only wake the drain; the guard
            // target, updated synchronously at submit time, is
            // the truth a queued task applies.
            enqueue = { task -> player.submitAudioTask { task() } },
            apply = { _, _ ->
                runAudioApply(volumeGuard, volumeOps, volumeSleep)
            }
        )
    }
    fun submitAudioState(requestedVolume: Int, requestedMuted: Boolean) {
        // Synchronous target update: a start/ramp runner already
        // occupying the audio thread reads the new target on its
        // next step, so the user's change wins without waiting
        // for this drain to run.
        volumeGuard.submitTarget(requestedVolume, requestedMuted)
        audioDispatcher.submit(requestedVolume, requestedMuted)
    }
    // Volume/mute restoration is submitted to the audio executor.
    // Never call AudioApi directly from an event callback or the Compose UI thread: audio
    // device hot-plug on Windows can temporarily hold native LibVLC audio locks.
    // Re-apply submissions flag a readback check (2.1.10): an
    // audio-device change can reset the output to the default
    // while the tracked gain still says the cap, and re-applying in
    // one step would snap — with the readback it ramps instead.
    // During a start hold/option these submissions only refresh
    // the guard target; the runner owns verification.
    LaunchedEffect(player, mrl, playing, trackTick) {
        if (playing) {
            repeat(AUDIO_OUTPUT_REAPPLY_ATTEMPTS) {
                delay(AUDIO_OUTPUT_REAPPLY_INTERVAL_MS)
                if (!playing) return@LaunchedEffect
                val reapplyVolume =
                    latestVolume.value.coerceIn(0, MAX_VOLUME)
                volumeGuard.submitReapply(
                    reapplyVolume,
                    latestMuted.value
                )
                audioDispatcher.submit(reapplyVolume, latestMuted.value)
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
        val synced = updated.copy(
            volume = volume,
            brightness = if (brightnessSetByUser) brightness else updated.brightness
        )
        controlPreferences = synced
        PlayerControlPreferencesStore.save(synced)
    }
    // One activity note for keys, buttons, scroll and presses:
    // stamps the clock and reveals an auto-hidden bar. A manual
    // hide (preference off) is never revived by activity — the
    // 1.6.26 discipline, unchanged.
    fun noteControlsActivity() {
        controlsActivity.onActivity(System.currentTimeMillis())
        if (!controlsVisible && controlPreferences.showPlayerControls) {
            controlsVisible = true
            latestOnControlsVisibilityChange.value(true)
        }
    }
    val toggleControlsVisibility: () -> Unit = {
        val showControls = !(controlsVisible || seekFeedbackVisible)
        persistControlPreferences(controlPreferences.copy(showPlayerControls = showControls))
        controlsPinned = false
        seekFeedbackVisible = false
        controlsVisible = showControls
        latestOnControlsVisibilityChange.value(showControls)
        noteControlsActivity()
        // The surface tap is also a keyboard interaction point. Keep the stable player
        // target focused after the chrome visibility state changes.
        playerFocusRequester.requestFocus()
    }
    val revealControlsForSeek: () -> Unit = {
        seekFeedbackVisible = true
        controlsVisible = true
        latestOnControlsVisibilityChange.value(true)
        noteControlsActivity()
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
        RememberedPlayerVolume.update(nextVolume, persist = true)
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
        noteControlsActivity()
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
    fun setPlaybackRate(value: Float) {
        val requestedRate = normalizePlaybackRate(value)
        val previousRate = rate
        rate = requestedRate
        noteControlsActivity()
        // Item 17 speed verify: commit, read the engine's real
        // rate back, retry once, and if it still did not take,
        // revert the readout and say so — never show a speed the
        // engine is not playing.
        player.submit {
            fun readBack(): Float? = runCatching { player.status().rate() }.getOrNull()
            runCatching { player.controls().setRate(requestedRate) }
            var actual = readBack()
            if (actual == null || !SpeedVerify.tookEffect(requestedRate, actual)) {
                runCatching { player.controls().setRate(requestedRate) }
                actual = readBack()
            }
            if (actual == null || !SpeedVerify.tookEffect(requestedRate, actual)) {
                System.err.println(
                    "SpeedVerify: requested $requestedRate, engine reports $actual; reverting"
                )
                playerScope.launch {
                    rate = previousRate
                    speedToast = "Speed did not change — still " +
                        formatPlaybackRate(previousRate) + "x"
                }
            }
        }
    }
    // Dexter check (2.1.9): subtitle selection is sequenced with a
    // readback instead of fire-and-forget. The pre-disable stays (it
    // stops VLC's auto track doubling the chosen one), but disable and
    // set in one submit can race inside VLC's async SPU handling: if
    // the disable lands last, the chosen track reads back unselected.
    // So: log the track list + request, disable-then-set, wait, read
    // back; if the chosen id is not selected, set it once more with NO
    // pre-disable and read back again. Every step is logged so the
    // next field report settles file-vs-app from evidence. This is a
    // check row, not a claimed fix, until it is seen on his PC.
    fun describeTextTracks(tracks: List<VlcTrack>): String =
        tracks.joinToString(", ") {
            "id=${it.id} lang=${it.language} selected=${it.selected}"
        }.ifEmpty { "(none)" }
    fun selectSubtitleTrackSequenced(
        trackId: Int,
        source: String,
        // Guardian F4: the media load this request belongs to.
        // Callers that picked the track inside a native submit pass
        // the generation they read there; the picker captures at
        // click time. A file switch (W/E) inside the readback wait
        // abandons readback + retry instead of applying the
        // previous file's track id to the new file.
        mediaGeneration: Long = eventGate.generation()
    ) {
        SafeLog.d(
            "SubtitleSelect",
            "request source=$source trackId=$trackId media=$mediaTitle"
        )
        player.submit {
            if (!eventGate.isGenerationCurrent(mediaGeneration)) {
                SafeLog.d(
                    "SubtitleSelect",
                    "abandoned source=$source trackId=$trackId: " +
                        "media changed before set"
                )
                return@submit
            }
            val before = runCatching {
                player.textTracks(trackWord)
            }.getOrDefault(emptyList())
            SafeLog.d(
                "SubtitleSelect",
                "before source=$source tracks=[${describeTextTracks(before)}]"
            )
            if (trackId != VLC_TRACK_DISABLED) {
                runCatching {
                    player.subpictures().setTrack(VLC_TRACK_DISABLED)
                }.onFailure {
                    SafeLog.d("SubtitleSelect", "pre-disable failed: $it")
                }
            }
            runCatching {
                player.subpictures().setTrack(trackId)
            }.onFailure {
                SafeLog.d("SubtitleSelect", "setTrack($trackId) failed: $it")
            }
        }
        playerScope.launch {
            delay(500)
            if (!eventGate.isGenerationCurrent(mediaGeneration)) {
                SafeLog.d(
                    "SubtitleSelect",
                    "abandoned source=$source trackId=$trackId: " +
                        "media changed during readback wait"
                )
                return@launch
            }
            val first = CompletableDeferred<List<VlcTrack>>()
            player.submit {
                // Re-check at execution: the switch can land while
                // this submit sits in the native queue.
                first.complete(
                    if (eventGate.isGenerationCurrent(mediaGeneration)) {
                        runCatching { player.textTracks(trackWord) }
                            .getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                )
            }
            val readback = withTimeoutOrNull(PLAYER_NATIVE_CALL_TIMEOUT_MS) {
                first.await()
            }
            val selectedId = readback?.firstOrNull { it.selected }?.id
            SafeLog.d(
                "SubtitleSelect",
                "readback source=$source wanted=$trackId " +
                    "selected=$selectedId tracks=[" +
                    describeTextTracks(readback.orEmpty()) + "]"
            )
            if (!eventGate.isGenerationCurrent(mediaGeneration)) {
                SafeLog.d(
                    "SubtitleSelect",
                    "abandoned source=$source trackId=$trackId: " +
                        "media changed before retry"
                )
                return@launch
            }
            if (trackId != VLC_TRACK_DISABLED && selectedId != trackId) {
                SafeLog.d(
                    "SubtitleSelect",
                    "readback mismatch source=$source: re-setting " +
                        "$trackId without pre-disable"
                )
                player.submit {
                    if (!eventGate.isGenerationCurrent(mediaGeneration)) {
                        SafeLog.d(
                            "SubtitleSelect",
                            "abandoned retry source=$source " +
                                "trackId=$trackId: media changed"
                        )
                        return@submit
                    }
                    runCatching {
                        player.subpictures().setTrack(trackId)
                    }.onFailure {
                        SafeLog.d(
                            "SubtitleSelect",
                            "retry setTrack($trackId) failed: $it"
                        )
                    }
                }
                delay(500)
                if (!eventGate.isGenerationCurrent(mediaGeneration)) {
                    return@launch
                }
                val second = CompletableDeferred<List<VlcTrack>>()
                player.submit {
                    second.complete(
                        if (eventGate.isGenerationCurrent(mediaGeneration)) {
                            runCatching { player.textTracks(trackWord) }
                                .getOrDefault(emptyList())
                        } else {
                            emptyList()
                        }
                    )
                }
                val retryReadback =
                    withTimeoutOrNull(PLAYER_NATIVE_CALL_TIMEOUT_MS) {
                        second.await()
                    }
                SafeLog.d(
                    "SubtitleSelect",
                    "retry readback source=$source wanted=$trackId " +
                        "selected=" +
                        "${retryReadback?.firstOrNull { it.selected }?.id} " +
                        "tracks=[" +
                        describeTextTracks(retryReadback.orEmpty()) + "]"
                )
            }
            trackTick++
        }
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
                val pickedGeneration = eventGate.generation()
                playerScope.launch {
                    onPreferredSubtitleLanguage(next.language)
                    selectSubtitleTrackSequenced(
                        next.id, "cycle", pickedGeneration
                    )
                }
            }
        }
    }
    fun toggleSubtitles() {
        player.submit {
            val tracks = runCatching { player.textTracks(trackWord) }.getOrDefault(emptyList())
            if (tracks.isNotEmpty()) {
                val selected = tracks.firstOrNull { it.selected }
                val pickedGeneration = eventGate.generation()
                if (selected != null) {
                    playerScope.launch {
                        selectSubtitleTrackSequenced(
                            VLC_TRACK_DISABLED, "toggle-off",
                            pickedGeneration
                        )
                    }
                } else {
                    val next = tracks.firstOrNull { it.language == preferredSubtitleLanguage }
                        ?: tracks.first()
                    playerScope.launch {
                        onPreferredSubtitleLanguage(next.language)
                        selectSubtitleTrackSequenced(
                            next.id, "toggle-on", pickedGeneration
                        )
                    }
                }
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
                                // Sequenced set with readback (Dexter
                                // check): the helper keeps the
                                // pre-disable that stops doubled
                                // subtitles and logs the result.
                                val pickedGeneration =
                                    eventGate.generation()
                                playerScope.launch {
                                    selectSubtitleTrackSequenced(
                                        chosen.id, "preferred",
                                        pickedGeneration
                                    )
                                }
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

    // Idle hide (restored discipline): the effect restarts only
    // on real state changes (media, pin, preferences, seek
    // feedback, visibility) — never on mouse movement. Movement
    // stamps the plain activity clock; this loop wakes at the
    // deadline (at most 4x/s while visible) and hides once the
    // pointer has truly been still for the whole delay.
    LaunchedEffect(
        mrl,
        controlsVisible,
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
        if (!controlsVisible) {
            latestOnControlsVisibilityChange.value(false)
            return@LaunchedEffect
        }
        latestOnControlsVisibilityChange.value(true)
        // A restart for a non-move reason (new media, unpin,
        // auto-hide switched on, seek feedback) grants a full
        // delay, exactly as the old keyed timer did.
        controlsActivity.onActivity(System.currentTimeMillis())
        if (!controlPreferences.autoHidePlayerControls || controlsPinned) {
            return@LaunchedEffect
        }
        val hideDelayMs = if (seekFeedbackVisible) {
            SEEK_FEEDBACK_DURATION_MS
        } else {
            controlPreferences.hideDelayMillis
        }
        while (true) {
            val remainingMs = controlsActivity.remainingMs(
                System.currentTimeMillis(), hideDelayMs
            )
            if (remainingMs <= 0L) {
                if (!controlsPinned) {
                    controlsVisible = false
                    latestOnControlsVisibilityChange.value(false)
                }
                break
            }
            delay(remainingMs.coerceAtMost(250L))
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
                // Typing owns its keys (2.1.10): delay/subtitle
                // fields inside this face report focus to the
                // shared guard; plain letters, Space, Delete
                // and arrows belong to the field, never to
                // transport. W/E are guarded the same way at
                // the window route.
                if (ViewerTextInputFocus.isTextInputFocused) {
                    return@onPreviewKeyEvent false
                }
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
                        noteControlsActivity()
                        true
                    }
                    key == Key.Spacebar && !ctrl && !alt && !shift -> {
                        togglePlayback()
                        noteControlsActivity()
                        true
                    }
                    key == Key.MediaPlayPause -> {
                        togglePlayback()
                        noteControlsActivity()
                        true
                    }
                    key == Key.MediaPlay -> {
                        player.submit { runCatching { player.controls().play() } }
                        noteControlsActivity()
                        true
                    }
                    key == Key.MediaPause -> {
                        player.submit { runCatching { player.controls().pause() } }
                        noteControlsActivity()
                        true
                    }
                    key == Key.S && ctrl && shift && !alt -> {
                        showSubtitleSettings = true
                        noteControlsActivity()
                        true
                    }
                    key == Key.S && shift && !ctrl && !alt -> {
                        saveVideoSnapshot()
                        noteControlsActivity()
                        true
                    }
                    key == Key.MediaStop || (key == Key.S && !shift && !ctrl && !alt) -> {
                        eventGate.closeEvents()
                        eventGate.setAcceptsFrames(false)
                        // Quiet stop (F2) on the ungated
                        // commands FIFO: submit() would hold the
                        // native gate across the runner join and
                        // quiet window, stalling the runner it
                        // waits for.
                        player.submitStart {
                            player.stopCurrentQuietly()
                        }
                        playing = false
                        finished = true
                        timeMs = 0L
                        noteControlsActivity()
                        true
                    }
                    key == Key.C && !ctrl && !alt && !shift -> {
                        val updated = controlPreferences.copy(
                            showPlayerControls = !controlPreferences.showPlayerControls
                        )
                        persistControlPreferences(updated)
                        controlsPinned = updated.showPlayerControls
                        noteControlsActivity()
                        true
                    }
                    key == Key.R && !ctrl && !alt && !shift -> {
                        cycleLoop()
                        noteControlsActivity()
                        true
                    }
                    key == Key.U && !ctrl && !alt && !shift -> {
                        onToggleShuffle()
                        noteControlsActivity()
                        true
                    }
                    key == Key.F && !ctrl && !alt && !shift -> {
                        fullscreenController?.toggle(FullscreenSource.F_KEY)
                        noteControlsActivity()
                        fullscreenController != null
                    }
                    // Escape is owned by the one holder's ladder
                    // (menus first, then fullscreen exit) at the
                    // AWT level; no duplicate branch here.
                    key == Key.MediaNext -> {
                        onNext()
                        noteControlsActivity()
                        true
                    }
                    key == Key.MediaPrevious -> {
                        onPrevious()
                        noteControlsActivity()
                        true
                    }
                    // W/E are handled by the preview screen so mixed image/video folders
                    // are navigated as one sequence. Player transport buttons stay queue-scoped.
                    !alt && !shift && key == Key.DirectionUp -> {
                        adjustPlayerVolume(VOLUME_STEP)
                        noteControlsActivity()
                        true
                    }
                    !alt && !shift && key == Key.DirectionDown -> {
                        adjustPlayerVolume(-VOLUME_STEP)
                        noteControlsActivity()
                        true
                    }
                    key == Key.M && !ctrl && !alt && !shift -> {
                        toggleMute()
                        noteControlsActivity()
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
                        cycleLoop()
                        noteControlsActivity()
                        true
                    }
                    key == Key.B && !ctrl && !alt && !shift -> {
                        cycleAudioTrack()
                        noteControlsActivity()
                        true
                    }
                    key == Key.V && shift && !ctrl && !alt -> {
                        toggleSubtitles()
                        noteControlsActivity()
                        true
                    }
                    key == Key.V && alt && !ctrl && !shift -> {
                        cycleSubtitleTrack(reverse = true)
                        noteControlsActivity()
                        true
                    }
                    key == Key.V && !ctrl && !alt && !shift -> {
                        cycleSubtitleTrack()
                        noteControlsActivity()
                        true
                    }
                    key == Key.J && !ctrl && !alt && !shift -> {
                        player.submit {
                            runCatching { player.audio().setDelay(player.audio().delay() - SYNC_STEP_US) }
                        }
                        noteControlsActivity()
                        true
                    }
                    key == Key.K && !ctrl && !alt && !shift -> {
                        player.submit {
                            runCatching { player.audio().setDelay(player.audio().delay() + SYNC_STEP_US) }
                        }
                        noteControlsActivity()
                        true
                    }
                    key == Key.G && !ctrl && !alt && !shift -> {
                        player.submit {
                            runCatching {
                                player.subpictures().setDelay(player.subpictures().delay() - SYNC_STEP_US)
                            }
                        }
                        noteControlsActivity()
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
                        noteControlsActivity()
                        true
                    }
                    key == Key.H && ctrl && !alt && !shift -> {
                        player.submit {
                            runCatching {
                                player.subpictures().setDelay(player.subpictures().delay() + SYNC_STEP_US)
                            }
                        }
                        noteControlsActivity()
                        true
                    }
                    key == Key.Z && shift && !ctrl && !alt -> {
                        applyScaling(VideoScaling.FIT)
                        noteControlsActivity()
                        true
                    }
                    key == Key.Z && !ctrl && !alt && !shift -> {
                        applyScaling(VideoScaling.ZOOM)
                        noteControlsActivity()
                        true
                    }
                    // VLC uses A to cycle aspect ratio. The embedded Compose player
                    // exposes the matching fit/zoom/fill display modes.
                    key == Key.A && !ctrl && !alt && !shift -> {
                        applyScaling(scaling.next())
                        noteControlsActivity()
                        true
                    }
                    // VLC's O shortcut toggles automatic scaling.
                    key == Key.O && !ctrl && !alt && !shift -> {
                        applyScaling(
                            if (scaling == VideoScaling.FIT) {
                                VideoScaling.FILL
                            } else {
                                VideoScaling.FIT
                            }
                        )
                        noteControlsActivity()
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
                                noteControlsActivity()
                            }
                        }
                    }
                }
            }
            .pointerInput(Unit) {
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
                                noteControlsActivity()
                            }
                            PointerEventType.Move -> {
                                // Counted moves stamp the plain
                                // activity clock (distance
                                // accumulates, so a slow mouse
                                // counts too); no state write, no
                                // recomposition per move. Reveal
                                // happens once, on the transition.
                                if (controlsActivity.onPointerMove(
                                        position.x, position.y,
                                        System.currentTimeMillis()
                                    ) && !controlsVisible &&
                                    controlPreferences.showPlayerControls
                                ) {
                                    controlsVisible = true
                                    latestOnControlsVisibilityChange
                                        .value(true)
                                }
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
                chromeText = chromeText,
                fallbackTitle = mediaTitle.ifBlank {
                    queueItems.firstOrNull { it.id == currentQueueItemId }?.name
                        ?: queueItems.firstOrNull()?.name
                        ?: ""
                }
            )
        } else if (pipOpen) {
            // PiP single copy (2026-12-24): while the PiP window
            // shows the frame, the main stage shows a placeholder
            // instead of drawing the same frame (and the same
            // burned-in subtitles) a second time behind it. One
            // engine, one stream, one visible copy; Return brings
            // the picture back here. Playback itself never pauses.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                ChromeIcon(
                    imageVector = Icons.Filled.PictureInPictureAlt,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Playing in picture-in-picture",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = { pipOpen = false }) {
                    Text("Return to player", color = Color.White)
                }
            }
        } else {
            // Ambient sides (2.1.16): only while the fitted
            // picture leaves bars and no fill/zoom preset is
            // covering the stage anyway.
            val backdrop = backdropFrame
            val currentForBars = frame
            if (backdrop != null && currentForBars != null &&
                scaling == VideoScaling.FIT &&
                scalePreset == VideoScalePreset.BEST_FIT &&
                stageHasBars(
                    stageSize.width, stageSize.height,
                    currentForBars.width, currentForBars.height
                )
            ) {
                Image(
                    bitmap = backdrop,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier.fillMaxSize()
                        .background(
                            Color.Black.copy(alpha = 0.45f)
                        )
                )
            }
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
                        .pointerInput(
                            subtitleTrackActive,
                            subtitleAppearance.verticalPosition,
                            subtitleInsetTargetPx.roundToInt()
                        ) {
                            var dragActive = false
                            var startY = 0f
                            var lastY = 0f
                            var startPosition = 0f
                            detectVerticalDragGestures(
                                onDragStart = { offset ->
                                    dragActive = false
                                    if (subtitleTrackActive && size.height > 0) {
                                        val bandHalf = 21.dp.toPx()
                                        // Cue line inside the draw
                                        // area above the tray inset.
                                        val centreY =
                                            subtitleAppearance.verticalPosition *
                                                (size.height - subtitleInsetPx)
                                                    .coerceAtLeast(0f)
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
                            // Subtitle-safe inset (2026-12-24): the
                            // old permanently-zero inset (PC-14's
                            // instant shift read as a jump) left
                            // white cues under the white Light tray
                            // unreadable. The inset now ANIMATES
                            // (subtitleInsetPx) and only applies
                            // while subtitles are actually on, so
                            // the picture glides above the tray and
                            // cues stay readable on every backing;
                            // subtitles off = zero inset, picture
                            // never moves.
                            val insetPx = subtitleInsetPx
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
                    // Honest progress (2.1.7): a determinate bar only
                    // from true fetched/total bytes; indeterminate
                    // only while the stream has not reported yet —
                    // never a looping bar pretending to be progress.
                    val snapshot = streamProgressSnapshot
                    if (snapshot != null && snapshot.totalBytes > 0L &&
                        snapshot.windowOffset == 0L
                    ) {
                        LinearProgressIndicator(
                            progress = {
                                (snapshot.downloadedBytes.toFloat() /
                                    snapshot.totalBytes.toFloat())
                                    .coerceIn(0f, 1f)
                            },
                            modifier = Modifier.fillMaxWidth(0.6f).height(6.dp)
                        )
                    } else {
                        CircularWavyProgressIndicator(modifier = Modifier.size(48.dp))
                    }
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

        // End of video (2.1.7): never a frozen last frame with no
        // way forward. Replay always; up-next named when the queue
        // has one. Auto-advance already fired above when enabled;
        // this is the visible landing when it did not (last item,
        // auto-next off, or a missed finished event).
        if (finished && !isAudio) {
            val currentQueueIndex = queueItems.indexOfFirst {
                it.id == currentQueueItemId
            }
            val upNext = queueItems.getOrNull(currentQueueIndex + 1)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(chromeBacking)
                    .padding(horizontal = 28.dp, vertical = 20.dp)
            ) {
                Text(
                    text = "Finished",
                    color = chromeText,
                    style = MaterialTheme.typography.titleMedium
                )
                if (upNext != null) {
                    Text(
                        text = "Up next: ${upNext.name}",
                        color = chromeText.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { togglePlayback() },
                        colors = androidx.compose.material3
                            .ButtonDefaults.buttonColors(
                                containerColor = chromeAccent,
                                contentColor = chromeOnAccent
                            ),
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Replay")
                    }
                    if (hasNext) {
                        Button(
                            onClick = { onNext() },
                            colors = androidx.compose.material3
                                .ButtonDefaults.buttonColors(
                                    containerColor = chromeAccent,
                                    contentColor = chromeOnAccent
                                ),
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Next video")
                        }
                    }
                }
            }
        }

        if (pipOpen && !isAudio) {
            PipWindow(
                frame = frame,
                title = mediaTitle,
                playing = intendedPlaying ?: playing,
                seekIntervalSeconds = seekIntervalSeconds,
                onPlayPause = togglePlayback,
                onSeekBy = { deltaMs ->
                    val target = (timeMs + deltaMs).coerceIn(
                        0L, durationMs.coerceAtLeast(0L)
                    )
                    timeMs = target
                    player.submit {
                        runCatching {
                            player.controls().setTime(target)
                        }
                    }
                },
                onCloseReturn = { pipOpen = false }
            )
        }

        // The black overlay/shadow he likes, as a settings option:
        // a gradient scrim behind the controls, switchable off and
        // back on from the player settings sheet. Restored to the
        // known-good form (2.1.19 flicker fix): full width, fixed
        // height — nothing in the controls layer is sized from
        // the animated subtitle inset any more.
        if (controlPreferences.showBlackOverlay &&
            (controlsVisible || seekFeedbackVisible)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.35f)
                            )
                        )
                    )
            )
        }

        AnimatedVisibility(
            visible = controlsVisible || seekFeedbackVisible,
            // Known-good fade and full-width tray (1.6.26),
            // restored 2.1.19: the 2026-12-24 picture-width tray
            // was derived from the animated subtitle inset in
            // composition, so every animation frame recomposed
            // the player, resized the tray, and fed tray height
            // back into the inset — the flicker.
            enter = fadeIn(),
            exit = fadeOut(),
            // Anchor the complete control surface to the player viewport, independent of
            // window focus changes, top-bar visibility, and responsive FlowRow wrapping.
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalChromeHalo provides chromeHalo
            ) {
            PlayerControlsBar(
                player = player,
                isAudio = isAudio,
                // Icon shows intent until the engine settles it;
                // buffering shows as buffering, not fake playing.
                playing = intendedPlaying ?: playing,
                buffering = buffering && hasCurrentMediaFrame,
                appliedVolume = appliedVolume,
                finished = finished,
                timeMs = timeMs,
                durationMs = durationMs,
                muted = muted,
                volume = volume,
                brightness = brightness,
                brightnessSetByUser = brightnessSetByUser,
                brightnessAvailable = brightnessAvailable,
                brightnessMonitor = brightnessMonitor,
                brightnessApplyState = brightnessApplyState,
                rate = rate,
                repeatOne = repeatOne,
                repeatAll = repeatAll,
                shuffle = shuffle,
                queueItems = queueItems,
                currentQueueItemId = currentQueueItemId,
                sleepTimerLabel = sleepTimerLabel,
                trackTick = trackTick,
                scaling = scaling,
                backgroundPlayback = effectiveBackgroundPlayback,
                onBackgroundPlaybackChange = onBackgroundToggle,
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
                    selectSubtitleTrackSequenced(trackId, "picker")
                    onPreferredSubtitleLanguage(track?.language.orEmpty())
                },
                onInteraction = { noteControlsActivity() },
                onPlayPause = togglePlayback,
                onSeekTo = { millis ->
                    // One setTime when the slider is released or
                    // clicked. A manual seek ends resume restoration
                    // truthfully. The readout moves to the clicked
                    // point at once and buffering names the wait
                    // until frames land there (2.1.6) — a seek is a
                    // way out of a freeze, not another frozen state.
                    if (resumeTarget != null) {
                        resumeTarget = null
                        resumeSettled = true
                    }
                    seekTargetMs = millis
                    timeMs = millis
                    if ((intendedPlaying ?: playing) && !finished) {
                        preparingSinceMs = System.currentTimeMillis()
                        preparingElapsedMs = 0L
                        buffering = true
                    }
                    player.submit { runCatching { player.controls().setTime(millis) } }
                },
                seekIntervalSeconds = seekIntervalSeconds,
                onSeekIntervalChange = onSeekIntervalChange,
                seekPreviewFile = seekPreviewFile,
                onToggleMute = toggleMute,
                onVolumeChange = { setPlayerVolume(it) },
                onBrightnessChange = {
                    val requested = it.coerceIn(0, MAX_BRIGHTNESS)
                    brightness = requested
                    brightnessSetByUser = true
                    RememberedPlayerBrightness.update(requested)
                    brightnessLastInputAt = System.currentTimeMillis()
                    brightnessUpdates.trySend(requested.toFloat())
                    noteControlsActivity()
                },
                onBrightnessDragging = { dragging ->
                    brightnessDragging = dragging
                    if (!dragging) brightnessLastInputAt = System.currentTimeMillis()
                },
                onControlsKeepVisible = { controlsPinned = it },
                onChromeInsetChange = { chromeInsetPx = it },
                onToggleControlsVisibility = {
                    persistControlPreferences(
                        controlPreferences.copy(showPlayerControls = false)
                    )
                    controlsPinned = false
                    controlsVisible = false
                    latestOnControlsVisibilityChange.value(false)
                },
                onRate = ::setPlaybackRate,
                onCycleLoop = cycleLoop,
                onToggleShuffle = onToggleShuffle,
                onSelectQueueItem = onSelectQueueItem,
                pipOpen = pipOpen,
                onTogglePip = { pipOpen = !pipOpen },
                onSetSleepTimer = onSetSleepTimer,
                onSleepAtTrackEnd = onSleepAtTrackEnd,
                onClearSleepTimer = onClearSleepTimer,
                onScaling = { applyScaling(it) },
                controlPreferences = controlPreferences,
                onControlPreferencesChange = { updated ->
                    // Setting changes are infrequent, so persist them normally. Enabling
                    // memory captures the current slider value for future media/app launches.
                    persistControlPreferences(updated)
                    if (controlPreferences.rememberVolume) {
                        RememberedPlayerVolume.update(volume, persist = true)
                    }
                    noteControlsActivity()
                },
                subtitleSettingsOpen = showSubtitleSettings,
                onOpenSubtitleSettings = { showSubtitleSettings = true },
                onSubtitlesOnChange = { subtitleTrackActive = it },
                scalePreset = scalePreset,
                onScalePresetChange = { applyScalePreset(it) },
                chromeTint = chromeTint,
                chromeText = chromeText,
                chromeAccent = chromeAccent,
                chromeOnAccent = chromeOnAccent,
                chromeAccentEdge = chromeAccentEdge,
                chromeAccentText = chromeAccentText,
                chromeScrim = chromeScrim,
                chromeBacking = chromeBacking,
                playerTheme = playerPrefs?.playerTheme ?: PlayerTheme.AUTO,
                playerIconColor = playerPrefs?.playerIconColor
                    ?: PlayerIconColor.THEME_DEFAULT,
                playerBacking = playerPrefs?.playerBackingStrength
                    ?: PlayerBackingStrength.SOFT,
                customIconArgb = PlayerCustomColorsCodec.parse(
                    playerPrefs?.playerCustomColors.orEmpty()
                )["dark.icon"],
                onPlayerThemeChange = { theme ->
                    playerScope.launch {
                        settingsRepository.update { it.copy(playerTheme = theme) }
                    }
                },
                onPlayerIconColorChange = { color ->
                    playerScope.launch {
                        settingsRepository.update {
                            it.copy(
                                playerIconColor = color,
                                playerCustomColors =
                                    PlayerCustomColorsCodec.withValue(
                                        it.playerCustomColors, "dark.icon", null
                                    )
                            )
                        }
                    }
                },
                onPlayerBackingChange = { strength ->
                    playerScope.launch {
                        settingsRepository.update {
                            it.copy(playerBackingStrength = strength)
                        }
                    }
                },
                onCustomIconColorChange = { argb ->
                    playerScope.launch {
                        settingsRepository.update {
                            it.copy(
                                playerCustomColors =
                                    PlayerCustomColorsCodec.withValue(
                                        it.playerCustomColors, "dark.icon", argb
                                    )
                            )
                        }
                    }
                }
            )
            }
        }

        speedToast?.let { toast ->
            LaunchedEffect(toast) {
                delay(2600)
                speedToast = null
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
                    .background(chromeBacking, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(toast, color = chromeText)
            }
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
    appliedVolume: Int = -1,
    finished: Boolean,
    timeMs: Long,
    durationMs: Long,
    muted: Boolean,
    volume: Int,
    brightness: Int,
    brightnessSetByUser: Boolean = true,
    brightnessAvailable: Boolean,
    brightnessMonitor: String,
    brightnessApplyState: BrightnessApplyState =
        BrightnessApplyState.UNKNOWN,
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
    seekIntervalSeconds: Int,
    onSeekIntervalChange: (Int) -> Unit,
    seekPreviewFile: File?,
    onToggleMute: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onBrightnessDragging: (Boolean) -> Unit,
    onControlsKeepVisible: (Boolean) -> Unit,
    /** Tray (+ open look panel) height px, for the subtitle inset. */
    onChromeInsetChange: (Int) -> Unit = {},
    onToggleControlsVisibility: () -> Unit,
    onRate: (Float) -> Unit,
    onCycleLoop: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSelectQueueItem: (String) -> Unit,
    pipOpen: Boolean = false,
    onTogglePip: () -> Unit = {},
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
    onScalePresetChange: (VideoScalePreset) -> Unit,
    chromeTint: Color = Color.White,
    chromeText: Color = Color.White,
    chromeAccent: Color = Color.White,
    chromeOnAccent: Color = Color.Black,
    chromeAccentEdge: Color = Color.Black,
    chromeAccentText: Color = Color.White,
    chromeScrim: Color = Color.Transparent,
    chromeBacking: Color = Color.Black.copy(alpha = 0.90f),
    // Player look, changeable inside the player (2.1.7): he made
    // ~5 Settings round trips to compare looks; the same choices
    // live here and write the same preferences.
    playerTheme: PlayerTheme = PlayerTheme.AUTO,
    playerIconColor: PlayerIconColor = PlayerIconColor.THEME_DEFAULT,
    playerBacking: PlayerBackingStrength = PlayerBackingStrength.SOFT,
    customIconArgb: Long? = null,
    onPlayerThemeChange: (PlayerTheme) -> Unit = {},
    onPlayerIconColorChange: (PlayerIconColor) -> Unit = {},
    onPlayerBackingChange: (PlayerBackingStrength) -> Unit = {},
    onCustomIconColorChange: (Long?) -> Unit = {}
) {
    // Halo for every glyph in this bar: LocalChromeHalo is
    // provided at the call site (2.1.11).
    var showRateMenu by remember { mutableStateOf(false) }
    var showAudioMenu by remember { mutableStateOf(false) }
    var showSubtitleMenu by remember { mutableStateOf(false) }
    var showScaleMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showQueueMenu by remember { mutableStateOf(false) }
    var showLookPanel by remember { mutableStateOf(false) }
    var showSleepMenu by remember { mutableStateOf(false) }
    var showCustomSleepDialog by remember { mutableStateOf(false) }
    var showCustomSeekDialog by remember { mutableStateOf(false) }
    var customSeekText by remember { mutableStateOf("") }
    var customSeekError by remember { mutableStateOf(false) }
    var customSleepHours by remember { mutableStateOf("0") }
    var customSleepMinutes by remember { mutableStateOf("30") }
    val seekDrag = remember { SeekDragController() }
    val fullscreen = LocalFullscreenController.current
    // Escape ladder layer: an open menu/dialog closes before
    // fullscreen exits (the AWT dispatcher asks the holder first).
    val menuLayerState by rememberUpdatedState(
        listOf(
            showCustomSleepDialog, showCustomSeekDialog, showRateMenu,
            showAudioMenu, showSubtitleMenu, showScaleMenu, showMoreMenu,
            showQueueMenu, showSleepMenu, showLookPanel
        )
    )
    DisposableEffect(fullscreen) {
        val unregister = fullscreen?.registerEscapeHandler {
            if (menuLayerState.any { it }) {
                showCustomSleepDialog = false
                showCustomSeekDialog = false
                showRateMenu = false
                showAudioMenu = false
                showSubtitleMenu = false
                showScaleMenu = false
                showMoreMenu = false
                showQueueMenu = false
                showSleepMenu = false
                showLookPanel = false
                true
            } else {
                false
            }
        }
        onDispose { unregister?.invoke() }
    }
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
            SafeLog.d(
                "SubtitleSelect",
                "track list read tick=$trackTick text=[" +
                    tracks.second.joinToString(", ") {
                        "id=${it.id} lang=${it.language} " +
                            "selected=${it.selected}"
                    } + "]"
            )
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
                            .reportTextInputFocus()
                    )
                    OutlinedTextField(
                        value = customSleepMinutes,
                        onValueChange = { customSleepMinutes = it.filter(Char::isDigit).take(2) },
                        label = { Text("Minutes") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                            .reportTextInputFocus()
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
                        },
                        modifier = Modifier.reportTextInputFocus()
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

    // Measured chrome heights for the subtitle-safe inset: tray
    // alone, or tray + look panel while it is open above it.
    var trayHeightPx by remember { mutableIntStateOf(0) }
    var trayWidthPx by remember { mutableIntStateOf(0) }
    var lookPanelHeightPx by remember { mutableIntStateOf(0) }
    val barDensity = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(trayHeightPx, lookPanelHeightPx, showLookPanel) {
        val panelPx = if (showLookPanel) {
            lookPanelHeightPx + with(barDensity) { 8.dp.roundToPx() }
        } else {
            0
        }
        if (trayHeightPx > 0) {
            // + the tray's vertical padding around the bar.
            onChromeInsetChange(
                trayHeightPx + panelPx +
                    with(barDensity) { 12.dp.roundToPx() }
            )
        }
    }
    // Player look as a bounded overlay ABOVE the tray
    // (2026-12-24): it used to be extra rows INSIDE the tray, so
    // opening it grew the tray over the lower half of the picture
    // and over the subtitles. Now the tray height never changes;
    // the panel floats above it, width/height capped and
    // scrollable, and the subtitle inset grows by its height so
    // cues clear it too.
    if (showLookPanel) {
        androidx.compose.ui.window.Popup(
            alignment = Alignment.BottomEnd,
            offset = androidx.compose.ui.unit.IntOffset(
                x = 0,
                y = -(trayHeightPx +
                    with(barDensity) { 14.dp.roundToPx() })
            ),
            onDismissRequest = { showLookPanel = false },
            properties = androidx.compose.ui.window.PopupProperties(
                focusable = false
            )
        ) {
            Box(
                modifier = Modifier
                    .width(340.dp)
                    .heightIn(max = 300.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(chromeBacking)
                    .onSizeChanged {
                        lookPanelHeightPx = it.height
                    }
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                PlayerLookPanel(
                    chromeTint = chromeTint,
                    chromeText = chromeText,
                    chromeAccent = chromeAccent,
                    chromeOnAccent = chromeOnAccent,
                    chromeAccentEdge = chromeAccentEdge,
                    playerTheme = playerTheme,
                    playerIconColor = playerIconColor,
                    playerBacking = playerBacking,
                    customIconArgb = customIconArgb,
                    onPlayerThemeChange = onPlayerThemeChange,
                    onPlayerIconColorChange = onPlayerIconColorChange,
                    onPlayerBackingChange = onPlayerBackingChange,
                    onCustomIconColorChange = onCustomIconColorChange,
                    onClose = { showLookPanel = false }
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged {
                trayHeightPx = it.height
                trayWidthPx = it.width
            }
            .clip(RoundedCornerShape(14.dp))
            // One fill layer only (guardian F3): Transparent's
            // backing alpha IS the effective alpha (0.45/0.65);
            // the old scrim gradient under it double-counted
            // to a near-opaque panel.
            .background(chromeBacking)
            .padding(horizontal = 10.dp, vertical = 2.dp)
    ) {
        // Queue panel INSIDE the tray (2.1.7): the old dropdown
        // overlayed the top bar/taskbar with clipped rows. This
        // panel is bounded, scrolls, and highlights the item that
        // is actually playing.
        if (showQueueMenu && queueItems.isNotEmpty()) {
            // Queue redesign (2.1.11): search on top, list
            // dominant (420dp), wide draggable scrollbar,
            // keyboard paging, current item visible on open.
            var queueSearch by remember { mutableStateOf("") }
            val visibleQueueIndices = remember(queueItems, queueSearch) {
                filterQueueIndices(
                    queueItems.map { it.name }, queueSearch
                )
            }
            val currentIndex = queueItems.indexOfFirst {
                it.id == currentQueueItemId
            }
            // Current with context above, not pinned to the
            // very top (F4).
            val queueScroll = androidx.compose.foundation.lazy
                .rememberLazyListState(
                    initialFirstVisibleItemIndex =
                        queueInitialPosition(
                            visibleQueueIndices, currentIndex
                        )
                )
            val queueScope = rememberCoroutineScope()
            // Keyboard paging focus (F4): the list container
            // takes focus on open and after Clear, so
            // PgUp/PgDn/Home/End work without a prior click
            // landing exactly on the container.
            val queueFocusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                queueFocusRequester.requestFocus()
            }
            fun scrollQueueTo(position: Int) {
                if (visibleQueueIndices.isEmpty()) return
                queueScope.launch {
                    queueScroll.scrollToItem(
                        position.coerceIn(
                            0, visibleQueueIndices.lastIndex
                        )
                    )
                }
            }
            // Clear re-scrolls AFTER the unfiltered indices
            // restore (F4): scrolling in the Clear click itself
            // coerced against the still-filtered list.
            var restoreCurrentPending by remember {
                mutableStateOf(false)
            }
            LaunchedEffect(
                visibleQueueIndices, restoreCurrentPending
            ) {
                if (restoreCurrentPending &&
                    queueSearch.isEmpty()
                ) {
                    restoreCurrentPending = false
                    queueRestorePosition(
                        visibleQueueIndices, currentIndex
                    )?.let { position ->
                        // Two rows of context above current.
                        queueScroll.scrollToItem(position, -88)
                    }
                }
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Queue (${queueItems.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = chromeText,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { showQueueMenu = false }) {
                        Text("Close", color = chromeText)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    com.drdisagree.teledrive.presentation.components
                        .AppSearchField(
                        value = queueSearch,
                        onValueChange = { queueSearch = it },
                        placeholder = "Search queue",
                        label = "Search queue",
                        colors = androidx.compose.material3
                            .OutlinedTextFieldDefaults.colors(
                                focusedTextColor = chromeText,
                                unfocusedTextColor = chromeText,
                                focusedBorderColor = chromeAccentText,
                                unfocusedBorderColor =
                                    chromeText.copy(alpha = 0.65f),
                                focusedLabelColor = chromeAccentText,
                                unfocusedLabelColor =
                                    chromeText.copy(alpha = 0.65f),
                                focusedPlaceholderColor =
                                    chromeText.copy(alpha = 0.65f),
                                unfocusedPlaceholderColor =
                                    chromeText.copy(alpha = 0.65f),
                                cursorColor = chromeAccentText
                            ),
                        modifier = Modifier.weight(1f)
                            .reportTextInputFocus()
                    )
                    if (queueSearch.isNotEmpty()) {
                        TextButton(onClick = {
                            queueSearch = ""
                            restoreCurrentPending = true
                            queueFocusRequester.requestFocus()
                        }) {
                            Text("Clear", color = chromeText)
                        }
                    }
                }
                if (visibleQueueIndices.isEmpty()) {
                    Text(
                        text = "No videos match \"" + queueSearch + "\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = chromeText,
                        modifier = Modifier.padding(
                            horizontal = 8.dp, vertical = 16.dp
                        )
                    )
                } else {
                com.drdisagree.teledrive.presentation.components
                    .DesktopVerticalScrollContainer(
                    state = queueScroll,
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .focusRequester(queueFocusRequester)
                        .focusable()
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) {
                                false
                            } else {
                                val page = queueScroll.layoutInfo
                                    .visibleItemsInfo.size
                                    .coerceAtLeast(1)
                                val first = queueScroll
                                    .firstVisibleItemIndex
                                when (event.key) {
                                    Key.PageDown -> {
                                        scrollQueueTo(
                                            queuePageTarget(
                                                first, page,
                                                visibleQueueIndices
                                                    .lastIndex,
                                                down = true
                                            )
                                        )
                                        true
                                    }
                                    Key.PageUp -> {
                                        scrollQueueTo(
                                            queuePageTarget(
                                                first, page,
                                                visibleQueueIndices
                                                    .lastIndex,
                                                down = false
                                            )
                                        )
                                        true
                                    }
                                    Key.MoveHome -> {
                                        scrollQueueTo(0); true
                                    }
                                    Key.MoveEnd -> {
                                        scrollQueueTo(
                                            visibleQueueIndices
                                                .lastIndex
                                        ); true
                                    }
                                    else -> false
                                }
                            }
                        },
                    showEdgeControls = false
                ) {
                androidx.compose.foundation.lazy.LazyColumn(
                    state = queueScroll,
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(max = 420.dp),
                    contentPadding = androidx.compose.foundation
                        .layout.PaddingValues(end = 16.dp)
                ) {
                    itemsIndexed(
                        visibleQueueIndices,
                        key = { _, index -> queueItems[index].id }
                    ) { _, index ->
                        val item = queueItems[index]
                        val isCurrent = item.id == currentQueueItemId
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isCurrent) {
                                        chromeAccent
                                            .copy(alpha = 0.28f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable {
                                    showQueueMenu = false
                                    onSelectQueueItem(item.id)
                                    onInteraction()
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = chromeText.copy(alpha = 0.7f),
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                modifier = Modifier.width(40.dp)
                            )
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = chromeText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isCurrent) {
                                Text(
                                    text = "Now playing",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = chromeAccentText,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                }
                }
            }
        }
        val displayedTimeMs = (seekDrag.targetMs ?: timeMs)
            .coerceAtLeast(0L)
            .let { position -> if (durationMs > 0L) position.coerceAtMost(durationMs) else position }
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
                            chromeBacking,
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
                        color = chromeText,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = Formatters.duration(displayedTimeMs),
                style = MaterialTheme.typography.labelMedium,
                color = chromeText
            )
        Slider(
            value = seekDrag.targetMs?.toFloat()
                ?: if (durationMs > 0) timeMs.toFloat() else 0f,
            onValueChange = { value ->
                // Dragging only moves the thumb and readout; the
                // video keeps playing, no scrub seeks. The engine
                // seek commits once, on release or click
                // (onValueChangeFinished below). Hover never
                // touches the value — it shows the chip only.
                onInteraction()
                seekDrag.onDrag(value.toLong())
            },
            onValueChangeFinished = {
                seekDrag.onRelease()?.let { target -> onSeekTo(target) }
            },
            valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
            thumb = {
                ChromeSliderThumb(chromeAccent, chromeAccentEdge)
            },
            track = { sliderState ->
                // Exact fill (2.1.7) with same-pole edge (F3).
                ChromeSliderTrack(
                    fraction = sliderFillFraction(
                        sliderState.value,
                        sliderState.valueRange.start,
                        sliderState.valueRange.endInclusive
                    ),
                    accent = chromeAccent,
                    edge = chromeAccentEdge,
                    trackColor = chromeText.copy(alpha = 0.35f)
                )
            },
            modifier = Modifier.weight(1f).height(30.dp)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        event.key == Key.Escape && seekDrag.dragging
                    ) {
                        seekDrag.onCancel()
                        true
                    } else {
                        false
                    }
                }
                .pointerInput(durationMs, seekPreviewFile) {
                    if (durationMs <= 0L) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull() ?: continue
                            when (event.type) {
                                PointerEventType.Move, PointerEventType.Press -> {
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
            Text(
                text = if (durationMs > 0L) {
                    "-${Formatters.duration((durationMs - displayedTimeMs).coerceAtLeast(0L))}"
                } else {
                    "--:--"
                },
                style = MaterialTheme.typography.labelMedium,
                color = chromeText
            )
        }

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
            showMoreMenu,
            showLookPanel
        ) {
            onControlsKeepVisible(
                showSliderSettings || showRateMenu || showAudioMenu || showSubtitleMenu ||
                    showQueueMenu || showSleepMenu || showCustomSleepDialog ||
                    showCustomSeekDialog ||
                    volumeSliderActive || brightnessSliderActive || subtitleSettingsOpen ||
                    showScaleMenu || showMoreMenu || showLookPanel
            )
        }
        DisposableEffect(Unit) {
            onDispose { onControlsKeepVisible(false) }
        }
        // Menu timeout (2026-12-24): an open dropdown used to pin
        // the tray over the video forever (audio menu left open
        // across the recording, grey-washed player). Dropdowns
        // now dismiss themselves after MENU_AUTO_DISMISS_MS;
        // panels he browses (queue, look) and dialogs stay until
        // he closes them, and any menu choice closes at once as
        // before. Reopening restarts the clock.
        val anyDropdownOpen = showSliderSettings || showRateMenu ||
            showAudioMenu || showSubtitleMenu || showScaleMenu ||
            showMoreMenu || showSleepMenu
        LaunchedEffect(anyDropdownOpen) {
            if (!anyDropdownOpen) return@LaunchedEffect
            delay(MENU_AUTO_DISMISS_MS)
            showSliderSettings = false
            showRateMenu = false
            showAudioMenu = false
            showSubtitleMenu = false
            showScaleMenu = false
            showMoreMenu = false
            showSleepMenu = false
        }

        // Sleep menu contents shared between the wide control row and the
        // narrow row's "More" overflow menu. (Queue lives in the
        // in-tray panel, never a dropdown — 2.1.7.)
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

        // Narrow (portrait picture-width) tray: compact sliders
        // so the row fits without clipping (2026-12-24).
        val compactSliders = trayWidthPx > 0 &&
            trayWidthPx < with(barDensity) { 700.dp.roundToPx() }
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
                // Readout is honest while a ramp/hold is still
                // climbing (2.1.10): the thumb shows the chosen
                // target, the label names the gain actually
                // applied so far ("Vol 130% of 200%"). Settled,
                // it is the plain label again.
                valueLabel = if (appliedVolume in 0..MAX_VOLUME &&
                    appliedVolume != volume
                ) {
                    "Vol $appliedVolume% of"
                } else {
                    "Volume"
                },
                tint = chromeTint,
                textColor = chromeText,
                accent = chromeAccent,
                accentEdge = chromeAccentEdge,
                compact = compactSliders
            )

            if (!isAudio && brightnessAvailable) {
                PlayerAutoHideSlider(
                    icon = Icons.Filled.Brightness6,
                    contentDescription = brightnessValueLabel(
                        brightnessApplyState
                    ) + if (brightnessMonitor.isBlank()) {
                        ""
                    } else {
                        ": $brightnessMonitor"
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
                    valueLabel = brightnessValueLabel(
                        brightnessApplyState
                    ),
                    readoutOverride = brightnessReadout(
                        setByUser = brightnessSetByUser,
                        value = brightness
                    ),
                    tint = chromeTint,
                    textColor = chromeText,
                    accent = chromeAccent,
                    accentEdge = chromeAccentEdge,
                    compact = compactSliders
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
                    ChromeIcon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Player slider settings",
                        tint = chromeTint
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
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TooltipIconButton(
                    tooltip = "Previous video",
                    onClick = { onInteraction(); onPrevious() },
                    enabled = hasPrevious,
                    modifier = Modifier.size(38.dp)
                ) {
                    ChromeIcon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(Res.string.preview_previous),
                        tint = if (hasPrevious) chromeTint else chromeText.copy(alpha = 0.45f)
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
                    ChromeIcon(
                        imageVector = Icons.Filled.Replay10,
                        contentDescription = stringResource(Res.string.player_skip_back),
                        tint = chromeTint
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
                    } else ChromeIcon(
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
                        // Neutral panel foreground, not the
                        // chosen tint: a same-pole tint (white
                        // on Light, black on Dark) is invisible
                        // in flat chrome; play/pause must read
                        // on every backing (2.1.19).
                        tint = chromeText,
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
                    ChromeIcon(
                        imageVector = Icons.Filled.Forward10,
                        contentDescription = stringResource(Res.string.player_skip_forward),
                        tint = chromeTint
                    )
                }
                TooltipIconButton(
                    tooltip = "Next video",
                    onClick = { onInteraction(); onNext() },
                    enabled = hasNext,
                    modifier = Modifier.size(38.dp)
                ) {
                    ChromeIcon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(Res.string.preview_next),
                        tint = if (hasNext) chromeTint else chromeText.copy(alpha = 0.45f)
                    )
                }
            }
            // Item 15: one right-aligned row at full button size;
            // when it does not fit it scrolls sideways and starts
            // scrolled to the right end (never left-packed, never
            // shrunk). More stays available at every width.
            val topRowScroll = rememberScrollState()
            LaunchedEffect(topRowScroll.maxValue) {
                if (topRowScroll.maxValue > 0 && topRowScroll.value == 0) {
                    topRowScroll.scrollTo(topRowScroll.maxValue)
                }
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .horizontalScroll(topRowScroll),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                // Edge breathing room: the first visible icon is
                // never half-clipped against the tray edge (the
                // ghost-row look, 2026-12-24).
                Spacer(Modifier.width(8.dp))
                Box {
                    TextButton(onClick = {
                        onInteraction()
                        showRateMenu = true
                    }) {
                        Text(text = "${formatPlaybackRate(rate)}x", color = chromeText)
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
                // ONE loop button, three states (off/all/one) —
                // Android parity; the state is named in the tooltip
                // and the icon, never two look-alike buttons.
                val loopMode = LoopMode.of(repeatAll, repeatOne)
                TooltipIconButton(
                    tooltip = when (loopMode) {
                        LoopMode.OFF -> "Loop off — tap for loop all"
                        LoopMode.ALL -> "Loop all — tap for loop one"
                        LoopMode.ONE -> "Loop one — tap for loop off"
                    },
                    onClick = { onInteraction(); onCycleLoop() },
                    modifier = Modifier.size(38.dp)
                ) {
                    ChromeIcon(
                        imageVector = if (loopMode == LoopMode.ONE) {
                            Icons.Filled.RepeatOne
                        } else {
                            Icons.Filled.Repeat
                        },
                        contentDescription = when (loopMode) {
                            LoopMode.OFF -> "Loop off"
                            LoopMode.ALL -> "Loop all"
                            LoopMode.ONE -> "Loop one"
                        },
                        tint = if (loopMode == LoopMode.OFF) {
                            chromeTint.copy(alpha = 0.65f)
                        } else {
                            chromeAccent
                        }
                    )
                }
                TooltipIconButton(
                    tooltip = "Shuffle playback queue",
                    onClick = { onInteraction(); onToggleShuffle() },
                    modifier = Modifier.size(38.dp)
                ) {
                    ChromeIcon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Shuffle queue",
                        tint = if (shuffle) chromeAccent else chromeTint
                    )
                }
                TooltipIconButton(
                    tooltip = "Player look",
                    onClick = { onInteraction(); showLookPanel = !showLookPanel },
                    modifier = Modifier.size(38.dp)
                ) {
                    ChromeIcon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = "Player look",
                        tint = if (showLookPanel) {
                            chromeAccent
                        } else {
                            chromeTint
                        }
                    )
                }
                TooltipIconButton(
                    tooltip = "Open playback queue (${queueItems.size} items)",
                    onClick = { onInteraction(); showQueueMenu = !showQueueMenu },
                    enabled = queueItems.isNotEmpty(),
                    modifier = Modifier.size(38.dp)
                ) {
                    ChromeIcon(
                        imageVector = Icons.Filled.QueueMusic,
                        contentDescription = "Open playback queue (${queueItems.size} items)",
                        tint = when {
                            queueItems.isEmpty() -> chromeTint.copy(alpha = 0.5f)
                            showQueueMenu -> chromeAccent
                            else -> chromeTint
                        }
                    )
                }
                Box {
                    TextButton(
                        onClick = { onInteraction(); showSleepMenu = true }
                    ) {
                        ChromeIcon(Icons.Filled.Timer, contentDescription = null, tint = chromeTint)
                        Text(
                            sleepTimerLabel,
                            color = if (sleepTimerLabel == "Sleep timer") chromeTint
                            else chromeAccent
                        )
                    }
                    DropdownMenu(
                        expanded = showSleepMenu,
                        onDismissRequest = { showSleepMenu = false }
                    ) {
                        sleepMenuItems { showSleepMenu = false }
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
                            ChromeIcon(
                                imageVector = if (subtitlesOn) Icons.Filled.Subtitles else Icons.Filled.SubtitlesOff,
                                contentDescription = stringResource(
                                    if (subtitlesOn) Res.string.player_hide_subtitles
                                    else Res.string.player_show_subtitles
                                ),
                                tint = if (textTracks.isEmpty()) chromeTint.copy(alpha = 0.5f) else chromeTint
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
                                    ChromeIcon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = null,
                                        tint = chromeTint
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
                        ChromeIcon(
                            imageVector = Icons.Filled.Audiotrack,
                            contentDescription = stringResource(Res.string.player_audio_track),
                            tint = if (audioTracks.isEmpty()) chromeTint.copy(alpha = 0.5f) else chromeTint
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
                            ChromeIcon(
                                imageVector = when (scaling) {
                                    VideoScaling.FIT -> Icons.Filled.FitScreen
                                    VideoScaling.ZOOM -> Icons.Filled.ZoomOutMap
                                    VideoScaling.FILL -> Icons.Filled.Fullscreen
                                },
                                contentDescription = stringResource(Res.string.player_scaling),
                                tint = chromeTint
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
                run {
                    Box {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.player_more_actions),
                            onClick = { onInteraction(); showMoreMenu = true },
                            modifier = Modifier.size(38.dp)
                        ) {
                            ChromeIcon(
                                imageVector = Icons.Filled.MoreHoriz,
                                contentDescription = stringResource(
                                    Res.string.player_more_actions
                                ),
                                tint = chromeTint
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Loop")
                                        Text(
                                            when (LoopMode.of(repeatAll, repeatOne)) {
                                                LoopMode.OFF -> "Off"
                                                LoopMode.ALL -> "All"
                                                LoopMode.ONE -> "One"
                                            }
                                        )
                                    }
                                },
                                leadingIcon = {
                                    ChromeIcon(
                                        imageVector = if (repeatOne) {
                                            Icons.Filled.RepeatOne
                                        } else {
                                            Icons.Filled.Repeat
                                        },
                                        contentDescription = null,
                                        tint = chromeTint
                                    )
                                },
                                onClick = {
                                    onCycleLoop()
                                    onInteraction()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Shuffle playback queue")
                                        Text(if (shuffle) "On" else "Off")
                                    }
                                },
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
                                text = {
                                    Text(
                                        stringResource(Res.string.player_queue) +
                                            " (${queueItems.size})"
                                    )
                                },
                                enabled = queueItems.isNotEmpty(),
                                onClick = {
                                    showMoreMenu = false
                                    showQueueMenu = true
                                    onInteraction()
                                }
                            )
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
                    ChromeIcon(
                        imageVector = Icons.Filled.VisibilityOff,
                        contentDescription = "Hide player controls",
                        tint = chromeTint
                    )
                }
                if (!isAudio) {
                    TooltipIconButton(
                        tooltip = if (pipOpen) {
                            "Close picture-in-picture"
                        } else {
                            "Picture-in-picture"
                        },
                        onClick = { onInteraction(); onTogglePip() },
                        modifier = Modifier.size(38.dp)
                    ) {
                        ChromeIcon(
                            imageVector =
                                Icons.Filled.PictureInPictureAlt,
                            contentDescription =
                                "Picture-in-picture",
                            tint = chromeTint
                        )
                    }
                }
                fullscreen?.let { controller ->
                    TooltipIconButton(
                        tooltip = stringResource(if (controller.isFullscreen()) Res.string.player_exit_full_screen else Res.string.player_full_screen),
                        onClick = { onInteraction(); controller.toggle(FullscreenSource.BUTTON) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        ChromeIcon(
                            imageVector = if (controller.isFullscreen()) {
                                Icons.Filled.FullscreenExit
                            } else {
                                Icons.Filled.Fullscreen
                            },
                            contentDescription = stringResource(
                                if (controller.isFullscreen()) Res.string.player_exit_full_screen
                                else Res.string.player_full_screen
                            ),
                            tint = chromeTint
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

private const val SHORT_KEY_SEEK_STEP_MS = 5_000L
private const val SEEK_FEEDBACK_DURATION_MS = 1_500L
private const val VOLUME_STEP = 5
private const val MAX_VOLUME = MAX_PLAYER_VOLUME
private const val MAX_BRIGHTNESS = 100

/** Open dropdown menus dismiss themselves after this long. */
private const val MENU_AUTO_DISMISS_MS = 20_000L
private const val BRIGHTNESS_POLL_INTERVAL_MS = 2_500L
private const val BRIGHTNESS_READ_GUARD_MS = 1_800L
private const val STALL_BUFFERING_MS = 4_000L
private const val STALL_RESEEK_MS = 9_000L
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
    fallbackTitle: String,
    chromeText: Color = Color.White
) {
    var metaTitle by remember(mediaId) { mutableStateOf("") }
    var artist by remember(mediaId) { mutableStateOf("") }
    var album by remember(mediaId) { mutableStateOf("") }
    LaunchedEffect(player, mediaId) {
        // Metadata lands shortly after playback starts; poll briefly for it.
        repeat(12) {
            val meta = player.withNativeCurrent {
                runCatching { player.media().meta() }.getOrNull()
            }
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
                    ChromeIcon(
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
            color = chromeText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (artist.isNotBlank()) {
            Text(
                text = artist,
                style = MaterialTheme.typography.bodyLarge,
                color = chromeText.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        if (album.isNotBlank()) {
            Text(
                text = album,
                style = MaterialTheme.typography.bodyMedium,
                color = chromeText.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * In-player look picker (2.1.7): theme, icon colour, backing and
 * custom colour, writing the same preferences as Settings ->
 * Playback, applied live to this tray. No Settings round trips.
 */
@Composable
private fun PlayerLookPanel(
    chromeTint: Color,
    chromeText: Color,
    chromeAccent: Color,
    chromeOnAccent: Color,
    chromeAccentEdge: Color = Color.Black,
    playerTheme: PlayerTheme,
    playerIconColor: PlayerIconColor,
    playerBacking: PlayerBackingStrength,
    customIconArgb: Long?,
    onPlayerThemeChange: (PlayerTheme) -> Unit,
    onPlayerIconColorChange: (PlayerIconColor) -> Unit,
    onPlayerBackingChange: (PlayerBackingStrength) -> Unit,
    onCustomIconColorChange: (Long?) -> Unit,
    onClose: () -> Unit
) {
    @Composable
    fun LookRow(label: String, content: @Composable () -> Unit) {
        // FlowRow: the Icons row (chips + 8 swatches) clipped in a
        // narrow player window (bug hunt).
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = chromeText.copy(alpha = 0.8f),
                modifier = Modifier.width(64.dp)
            )
            content()
        }
    }
    @Composable
    fun LookChip(label: String, selected: Boolean, onClick: () -> Unit) {
        // Selected chip = chosen tint (accent), readable text on
        // it; unselected = neutral foreground wash. Never the
        // fixed app green (2.1.11).
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(
                    if (selected) chromeAccent
                    else chromeText.copy(alpha = 0.12f)
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    chromeOnAccent
                } else {
                    // Neutral text, never the tint: white tint
                    // on a Light panel was invisible here.
                    chromeText
                }
            )
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Player look",
                style = MaterialTheme.typography.titleSmall,
                color = chromeText,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onClose) {
                Text("Close", color = chromeText)
            }
        }
        LookRow("Theme") {
            PlayerTheme.entries.forEach { theme ->
                LookChip(
                    label = theme.name.lowercase()
                        .replaceFirstChar { it.uppercase() },
                    selected = playerTheme == theme,
                    onClick = { onPlayerThemeChange(theme) }
                )
            }
        }
        LookRow("Icons") {
            LookChip(
                "Theme",
                playerIconColor == PlayerIconColor.THEME_DEFAULT &&
                    customIconArgb == null
            ) { onPlayerIconColorChange(PlayerIconColor.THEME_DEFAULT) }
            LookChip(
                "Black",
                playerIconColor == PlayerIconColor.BLACK &&
                    customIconArgb == null
            ) { onPlayerIconColorChange(PlayerIconColor.BLACK) }
            LookChip(
                "White",
                playerIconColor == PlayerIconColor.WHITE &&
                    customIconArgb == null
            ) { onPlayerIconColorChange(PlayerIconColor.WHITE) }
            PLAYER_LOOK_SWATCHES.forEach { argb ->
                // Flat (2.1.12): no ring; selected shows a
                // centre dot fill instead.
                Box(
                    modifier = Modifier.size(26.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color(argb))
                        .clickable { onCustomIconColorChange(argb) },
                    contentAlignment = Alignment.Center
                ) {
                    if (customIconArgb == argb) {
                        Box(
                            modifier = Modifier.size(9.dp)
                                .clip(
                                    androidx.compose.foundation.shape
                                        .CircleShape
                                )
                                .background(chromeOnAccent)
                        )
                    }
                }
            }
        }
        LookRow("Backing") {
            PlayerBackingStrength.entries.forEach { strength ->
                LookChip(
                    label = strength.name.lowercase()
                        .replaceFirstChar { it.uppercase() },
                    selected = playerBacking == strength,
                    onClick = { onPlayerBackingChange(strength) }
                )
            }
        }
    }
}


/**
 * Picture-in-picture (2.1.12, reworked 2026-12-24): a second
 * always-on-top, undecorated window rendering the SAME frame
 * state as the main player — one engine, one stream. The main
 * stage shows a placeholder while PiP is open, so the frame
 * (and its burned-in subtitles) is drawn exactly once.
 *
 * Placement: bottom-right of the screen WORK AREA (taskbar
 * excluded) when never placed — not the platform-default
 * top-left over the title bar; a saved spot is clamped into
 * the work area on open. Size is bounded by the work area so
 * a portrait video cannot open taller than the screen.
 *
 * Drag: position follows the pointer, but preferences persist
 * ONCE on drag/resize end — the old per-event LaunchedEffect
 * flushed three preference writes per move step while the CPU
 * was already saturated, feeding the ghost trails.
 *
 * Hover controls sit at the TOP, clear of the burned-in cue
 * line at the picture bottom.
 */
@Composable
private fun PipWindow(
    frame: ImageBitmap?,
    title: String,
    playing: Boolean,
    seekIntervalSeconds: Int,
    onPlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onCloseReturn: () -> Unit
) {
    val aspect = frame?.let {
        if (it.height > 0) it.width.toFloat() / it.height else null
    } ?: (16f / 9f)
    // Work area (screen minus taskbar) of the default display.
    val workArea = remember {
        runCatching {
            java.awt.GraphicsEnvironment
                .getLocalGraphicsEnvironment()
                .maximumWindowBounds
        }.getOrNull()
    }
    val initialSize = remember(aspect, workArea) {
        pipSizeForWidth(
            width = PlayerSettings.pipWidth,
            aspect = aspect,
            workWidth = workArea?.width ?: 0,
            workHeight = workArea?.height ?: 0
        )
    }
    val initialPosition = remember(initialSize, workArea) {
        val savedX = PlayerSettings.pipX
        val savedY = PlayerSettings.pipY
        val (x, y) = if (workArea != null && savedX >= 0 && savedY >= 0) {
            clampPipToWorkArea(
                savedX, savedY,
                initialSize.first, initialSize.second,
                workArea.x, workArea.y,
                workArea.width, workArea.height
            )
        } else if (workArea != null) {
            pipDefaultPosition(
                workArea.x, workArea.y,
                workArea.width, workArea.height,
                initialSize.first, initialSize.second
            )
        } else {
            24 to 24
        }
        WindowPosition(x.dp, y.dp)
    }
    val windowState = rememberWindowState(
        width = initialSize.first.dp,
        height = initialSize.second.dp,
        position = initialPosition
    )
    fun persistPipSpot() {
        val pos = windowState.position
        if (pos is WindowPosition.Absolute) {
            PlayerSettings.pipX = pos.x.value.toInt()
            PlayerSettings.pipY = pos.y.value.toInt()
        }
        PlayerSettings.pipWidth =
            windowState.size.width.value.toInt()
    }
    Window(
        onCloseRequest = {
            persistPipSpot()
            onCloseReturn()
        },
        title = title.ifBlank { "Picture-in-picture" },
        alwaysOnTop = true,
        undecorated = true,
        resizable = false,
        state = windowState
    ) {
        val hoverSource = remember { MutableInteractionSource() }
        val hovered by hoverSource.collectIsHoveredAsState()
        Box(
            modifier = Modifier.fillMaxSize()
                .background(Color.Black)
                .hoverable(hoverSource)
                .pointerInput(workArea) {
                    // Drag anywhere moves the window, clamped
                    // fully inside the work area. No preference
                    // writes during the drag — persist on end.
                    var startX = 0
                    var startY = 0
                    var totalX = 0f
                    var totalY = 0f
                    detectDragGestures(
                        onDragStart = {
                            val pos = windowState.position
                            startX = if (
                                pos is WindowPosition.Absolute
                            ) {
                                pos.x.value.toInt()
                            } else {
                                0
                            }
                            startY = if (
                                pos is WindowPosition.Absolute
                            ) {
                                pos.y.value.toInt()
                            } else {
                                0
                            }
                            totalX = 0f
                            totalY = 0f
                        },
                        onDrag = { change, drag ->
                            change.consume()
                            totalX += drag.x / density
                            totalY += drag.y / density
                            val clamped = if (workArea != null) {
                                clampPipToWorkArea(
                                    x = startX + totalX.toInt(),
                                    y = startY + totalY.toInt(),
                                    width = windowState.size.width
                                        .value.toInt(),
                                    height = windowState.size.height
                                        .value.toInt(),
                                    workX = workArea.x,
                                    workY = workArea.y,
                                    workWidth = workArea.width,
                                    workHeight = workArea.height
                                )
                            } else {
                                val screen = Toolkit.getDefaultToolkit()
                                    .screenSize
                                clampPipPosition(
                                    x = startX + totalX.toInt(),
                                    y = startY + totalY.toInt(),
                                    width = windowState.size.width
                                        .value.toInt(),
                                    height = windowState.size.height
                                        .value.toInt(),
                                    screenWidth = screen.width,
                                    screenHeight = screen.height
                                )
                            }
                            windowState.position = WindowPosition(
                                clamped.first.dp, clamped.second.dp
                            )
                        },
                        onDragEnd = { persistPipSpot() },
                        onDragCancel = { persistPipSpot() }
                    )
                }
        ) {
            frame?.let { current ->
                Image(
                    bitmap = current,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
            if (hovered) {
                // Top, not bottom: the cue line lives at the
                // picture bottom and controls must never sit
                // on the subtitles.
                Row(
                    modifier = Modifier.align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(onClick = {
                        onSeekBy(-seekIntervalSeconds * 1000L)
                    }) {
                        Text(
                            "-${seekIntervalSeconds}s",
                            color = Color.White
                        )
                    }
                    IconButton(onClick = onPlayPause) {
                        Icon(
                            imageVector = if (playing) {
                                Icons.Filled.Pause
                            } else {
                                Icons.Filled.PlayArrow
                            },
                            contentDescription = "Play or pause",
                            tint = Color.White
                        )
                    }
                    TextButton(onClick = {
                        onSeekBy(seekIntervalSeconds * 1000L)
                    }) {
                        Text(
                            "+${seekIntervalSeconds}s",
                            color = Color.White
                        )
                    }
                    IconButton(onClick = {
                        persistPipSpot()
                        onCloseReturn()
                    }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription =
                                "Close picture-in-picture, " +
                                    "return to player",
                            tint = Color.White
                        )
                    }
                }
            }
            // Right-edge resize strip: horizontal drag,
            // aspect locked, bounded by the work area,
            // persisted once on drag end.
            Box(
                modifier = Modifier.align(Alignment.CenterEnd)
                    .width(14.dp)
                    .fillMaxHeight()
                    .pointerInput(aspect, workArea) {
                        var startWidth = 0
                        var totalX = 0f
                        detectDragGestures(
                            onDragStart = {
                                startWidth = windowState.size.width
                                    .value.toInt()
                                totalX = 0f
                            },
                            onDrag = { change, drag ->
                                change.consume()
                                totalX += drag.x / density
                                val (newWidth, newHeight) =
                                    pipSizeForWidth(
                                        width = pipResizeWidth(
                                            startWidth, totalX.toInt()
                                        ),
                                        aspect = aspect,
                                        workWidth = workArea?.width ?: 0,
                                        workHeight = workArea?.height ?: 0
                                    )
                                windowState.size =
                                    androidx.compose.ui.unit.DpSize(
                                        newWidth.dp, newHeight.dp
                                    )
                            },
                            onDragEnd = { persistPipSpot() },
                            onDragCancel = { persistPipSpot() }
                        )
                    }
            )
        }
    }
}

private val PLAYER_LOOK_SWATCHES = listOf(
    0xFFFFC107L, 0xFFFF5722L, 0xFFE91E63L, 0xFF9C27B0L,
    0xFF2196F3L, 0xFF00BCD4L, 0xFF4CAF50L, 0xFFFFEB3BL
)
