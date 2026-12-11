package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.drdisagree.teledrive.desktop.media.MpvSeekThumbnailGrabber
import com.drdisagree.teledrive.desktop.media.SeekThumbnailWorker
import com.drdisagree.teledrive.desktop.media.player.mpv.HeavyShaderGate
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvEngine
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlaybackState
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvTrack
import com.drdisagree.teledrive.desktop.media.player.mpv.PlaybackOrder
import com.drdisagree.teledrive.desktop.media.player.mpv.RepeatMode
import com.drdisagree.teledrive.desktop.media.player.mpv.ShaderPreset
import com.drdisagree.teledrive.desktop.media.player.mpv.buildShaderPlan
import com.drdisagree.teledrive.desktop.media.player.mpv.listCustomShaders
import com.drdisagree.teledrive.desktop.resources.Res
import com.drdisagree.teledrive.desktop.resources.player_apply
import com.drdisagree.teledrive.desktop.resources.player_aspect
import com.drdisagree.teledrive.desktop.resources.player_audio
import com.drdisagree.teledrive.desktop.resources.player_audio_subtitles
import com.drdisagree.teledrive.desktop.resources.player_audio_sync
import com.drdisagree.teledrive.desktop.resources.player_auto_hide_brightness_slider
import com.drdisagree.teledrive.desktop.resources.player_auto_hide_player_buttons
import com.drdisagree.teledrive.desktop.resources.player_auto_hide_volume_slider
import com.drdisagree.teledrive.desktop.resources.player_auto_next
import com.drdisagree.teledrive.desktop.resources.player_background_opacity
import com.drdisagree.teledrive.desktop.resources.player_background_playback
import com.drdisagree.teledrive.desktop.resources.player_back_seconds
import com.drdisagree.teledrive.desktop.resources.player_brightness
import com.drdisagree.teledrive.desktop.resources.player_brightness_monitor
import com.drdisagree.teledrive.desktop.resources.player_brightness_monitor_unavailable
import com.drdisagree.teledrive.desktop.resources.player_brightness_value
import com.drdisagree.teledrive.desktop.resources.player_brightness_video
import com.drdisagree.teledrive.desktop.resources.player_choose_subtitle
import com.drdisagree.teledrive.desktop.resources.player_close
import com.drdisagree.teledrive.desktop.resources.player_controls_auto_hide
import com.drdisagree.teledrive.desktop.resources.player_custom_shaders
import com.drdisagree.teledrive.desktop.resources.player_decoder_status
import com.drdisagree.teledrive.desktop.resources.player_drag_subtitle_hint
import com.drdisagree.teledrive.desktop.resources.player_ends_at
import com.drdisagree.teledrive.desktop.resources.player_forward_seconds
import com.drdisagree.teledrive.desktop.resources.player_fullscreen
import com.drdisagree.teledrive.desktop.resources.player_hide_controls
import com.drdisagree.teledrive.desktop.resources.player_minutes_value
import com.drdisagree.teledrive.desktop.resources.player_mirror
import com.drdisagree.teledrive.desktop.resources.player_next
import com.drdisagree.teledrive.desktop.resources.player_no_audio_tracks
import com.drdisagree.teledrive.desktop.resources.player_now_playing
import com.drdisagree.teledrive.desktop.resources.player_off
import com.drdisagree.teledrive.desktop.resources.player_play_pause
import com.drdisagree.teledrive.desktop.resources.player_playback_settings
import com.drdisagree.teledrive.desktop.resources.player_playback_settings_title
import com.drdisagree.teledrive.desktop.resources.player_playlist
import com.drdisagree.teledrive.desktop.resources.player_position
import com.drdisagree.teledrive.desktop.resources.player_previous
import com.drdisagree.teledrive.desktop.resources.player_quality
import com.drdisagree.teledrive.desktop.resources.player_queue_count
import com.drdisagree.teledrive.desktop.resources.player_queue_empty
import com.drdisagree.teledrive.desktop.resources.player_rate_value
import com.drdisagree.teledrive.desktop.resources.player_remember_volume
import com.drdisagree.teledrive.desktop.resources.player_repeat
import com.drdisagree.teledrive.desktop.resources.player_restart
import com.drdisagree.teledrive.desktop.resources.player_resumed_at
import com.drdisagree.teledrive.desktop.resources.player_rotate_90
import com.drdisagree.teledrive.desktop.resources.player_save_snapshot
import com.drdisagree.teledrive.desktop.resources.player_seconds_value
import com.drdisagree.teledrive.desktop.resources.player_seek_step
import com.drdisagree.teledrive.desktop.resources.player_shader_needs_headroom
import com.drdisagree.teledrive.desktop.resources.player_shaders_applied
import com.drdisagree.teledrive.desktop.resources.player_shaders_drop_hint
import com.drdisagree.teledrive.desktop.resources.player_shaders_missing
import com.drdisagree.teledrive.desktop.resources.player_shaders_off
import com.drdisagree.teledrive.desktop.resources.player_show_controls
import com.drdisagree.teledrive.desktop.resources.player_show_player_controls
import com.drdisagree.teledrive.desktop.resources.player_shuffle
import com.drdisagree.teledrive.desktop.resources.player_sleep_custom
import com.drdisagree.teledrive.desktop.resources.player_sleep_end_of_video
import com.drdisagree.teledrive.desktop.resources.player_sleep_timer
import com.drdisagree.teledrive.desktop.resources.player_slider_settings
import com.drdisagree.teledrive.desktop.resources.player_snapshot_failed
import com.drdisagree.teledrive.desktop.resources.player_snapshot_saved
import com.drdisagree.teledrive.desktop.resources.player_speed
import com.drdisagree.teledrive.desktop.resources.player_starting
import com.drdisagree.teledrive.desktop.resources.player_stats_overlay
import com.drdisagree.teledrive.desktop.resources.player_subtitle_appearance
import com.drdisagree.teledrive.desktop.resources.player_subtitles
import com.drdisagree.teledrive.desktop.resources.player_tab_filters
import com.drdisagree.teledrive.desktop.resources.player_tab_general
import com.drdisagree.teledrive.desktop.resources.player_tab_video
import com.drdisagree.teledrive.desktop.resources.player_text_size
import com.drdisagree.teledrive.desktop.resources.player_toggle
import com.drdisagree.teledrive.desktop.resources.player_upload_subtitle
import com.drdisagree.teledrive.desktop.resources.player_use_defaults
import com.drdisagree.teledrive.desktop.resources.player_video_unplayable
import com.drdisagree.teledrive.desktop.resources.player_volume
import com.drdisagree.teledrive.desktop.resources.player_volume_hint
import com.drdisagree.teledrive.desktop.resources.player_volume_leveling
import com.drdisagree.teledrive.desktop.resources.player_window_color
import com.drdisagree.teledrive.desktop.resources.player_window_opacity
import com.drdisagree.teledrive.desktop.resources.player_zoom_suffix
import com.drdisagree.teledrive.desktop.resources.player_zoom_value
import com.drdisagree.teledrive.desktop.resources.subtitle_ass_note
import com.drdisagree.teledrive.desktop.resources.subtitle_background_color
import com.drdisagree.teledrive.desktop.resources.subtitle_color_black
import com.drdisagree.teledrive.desktop.resources.subtitle_color_blue
import com.drdisagree.teledrive.desktop.resources.subtitle_color_cyan
import com.drdisagree.teledrive.desktop.resources.subtitle_color_lime
import com.drdisagree.teledrive.desktop.resources.subtitle_color_orange
import com.drdisagree.teledrive.desktop.resources.subtitle_color_pink
import com.drdisagree.teledrive.desktop.resources.subtitle_color_red
import com.drdisagree.teledrive.desktop.resources.subtitle_color_white
import com.drdisagree.teledrive.desktop.resources.subtitle_color_yellow
import com.drdisagree.teledrive.desktop.resources.subtitle_edge
import com.drdisagree.teledrive.desktop.resources.subtitle_edge_depressed
import com.drdisagree.teledrive.desktop.resources.subtitle_edge_none
import com.drdisagree.teledrive.desktop.resources.subtitle_edge_outline
import com.drdisagree.teledrive.desktop.resources.subtitle_edge_raised
import com.drdisagree.teledrive.desktop.resources.subtitle_edge_shadow
import com.drdisagree.teledrive.desktop.resources.subtitle_font
import com.drdisagree.teledrive.desktop.resources.subtitle_outline_color
import com.drdisagree.teledrive.desktop.resources.subtitle_outline_opacity
import com.drdisagree.teledrive.desktop.resources.subtitle_reset
import com.drdisagree.teledrive.desktop.resources.subtitle_text_color
import com.drdisagree.teledrive.desktop.resources.subtitle_text_opacity
import com.drdisagree.teledrive.desktop.ui.LocalFullscreenController
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import java.awt.BorderLayout
import java.awt.Canvas
import java.awt.GraphicsEnvironment
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseMotionAdapter
import java.awt.event.MouseWheelEvent
import java.awt.image.BufferedImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import javax.swing.JFileChooser
import javax.swing.JPanel
import javax.swing.SwingUtilities
import javax.swing.Timer
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private enum class PlayerPanel { NONE, TRACKS, SETTINGS, QUEUE }
private enum class PlayerCard { NONE, SPEED, ASPECT, BRIGHTNESS, SLIDER_SETTINGS, SUBTITLE }

/** CloudStream-face glass: dark translucent pills, one amber accent. */
private val GlassBackground = Color(0xE614161A)
private val GlassBorder = Color.White.copy(alpha = 0.10f)
private val PlayerAmber = Color(0xFFF59E0B)
private val PlayerColorScheme = darkColorScheme(
    primary = PlayerAmber,
    onPrimary = Color.Black,
    surface = Color(0xFF1C1C1E),
    onSurface = Color.White
)

/**
 * The video player face: floating dark-glass pills over the libmpv
 * surface (CloudStream form), TeleDrive features inside it — Shuffle,
 * Repeat all/one, Background playback, seek-interval setting, manual
 * brightness (video + physical monitor), sleep timer with end-of-track
 * and custom durations, resume position, subtitle appearance.
 *
 * The face does not live in the main window's Compose tree: libmpv
 * paints natively into a heavyweight AWT canvas above that tree, which
 * buried the controls in the 2.0 field test. It lives in
 * [VideoOverlayWindow], a transparent heavyweight window synced to the
 * canvas, so the pills render over the video and take pointer input
 * first. If the overlay cannot be created, the same face renders
 * inline as a fallback.
 *
 * Instant-controls rule: every slider writes to the engine in its
 * onValueChange — volume, seek, speed and brightness act while the
 * hand is still moving, including a paused seek drag.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MpvVideoPlayer(
    mrl: String,
    title: String,
    modifier: Modifier = Modifier,
    playlist: List<String> = listOf(mrl),
    startIndex: Int = 0,
    preferredAudioLanguage: String = "",
    preferredSubtitleLanguage: String = "",
    onPreferredAudioLanguage: (String) -> Unit = {},
    onPreferredSubtitleLanguage: (String) -> Unit = {},
    backgroundPlayback: Boolean = false,
    onBackgroundPlaybackChange: (Boolean) -> Unit = {},
    onControlsVisibilityChange: (Boolean) -> Unit = {},
    seekPreviewFile: File? = null,
    resumeKey: String = "",
    onDelete: (() -> Unit)? = null
) {
    val lib = MpvPlayback.library() ?: return
    val engine = remember { MpvEngine(lib) }
    val state by engine.state.collectAsState()
    val canvas = remember {
        Canvas().apply {
            background = java.awt.Color.BLACK
            // Focus stays with the main window's Compose tree, which
            // owns the key map; the canvas only reports pointer input.
            isFocusable = false
        }
    }
    val swingHost = remember {
        JPanel(BorderLayout()).apply {
            isFocusable = false
            add(canvas, BorderLayout.CENTER)
        }
    }
    val overlay = remember { VideoOverlayWindow(canvas) }
    var overlayAttached by remember { mutableStateOf(false) }
    var overlayFailed by remember { mutableStateOf(false) }

    var currentIndex by remember(playlist) {
        mutableIntStateOf(startIndex.coerceIn(0, playlist.lastIndex.coerceAtLeast(0)))
    }
    val order = remember(playlist.size) { PlaybackOrder(playlist.size) }
    var shuffle by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableStateOf(RepeatMode.OFF) }
    var autoNext by remember { mutableStateOf(PlayerSettings.autoNext) }
    var scrubMs by remember { mutableStateOf<Long?>(null) }

    // Old-app control preferences (slider settings, show-controls,
    // remember-volume), carried over from the old app's prefs node.
    var controlPrefs by remember { mutableStateOf(PlayerControlPreferencesStore.load()) }
    val volumeUiState = remember {
        mutableIntStateOf(
            if (controlPrefs.rememberVolume) controlPrefs.volume else 100
        )
    }
    var volumeUi by volumeUiState
    fun persistControlPrefs(updated: PlayerControlPreferences) {
        // Always carry the live volume: a stale snapshot in
        // controlPrefs must never revert a newer volume value.
        val synced = updated.copy(volume = volumeUiState.intValue)
        controlPrefs = synced
        PlayerControlPreferencesStore.save(synced)
    }
    var brightnessUi by remember { mutableIntStateOf(PlayerSettings.videoBrightness) }
    var monitorBrightness by remember { mutableStateOf<Float?>(null) }
    var monitorName by remember { mutableStateOf("") }
    var scalePreset by remember { mutableStateOf(VideoScalePreset.BEST_FIT) }
    var zoom by remember { mutableDoubleStateOf(1.0) }
    var stageWidthPx by remember { mutableIntStateOf(0) }
    var stageHeightPx by remember { mutableIntStateOf(0) }
    var videoRotate by remember { mutableIntStateOf(0) }
    var videoMirror by remember { mutableStateOf(false) }
    var snapshotMessage by remember { mutableStateOf<String?>(null) }
    var activePanel by remember { mutableStateOf(PlayerPanel.NONE) }
    var activeCard by remember { mutableStateOf(PlayerCard.NONE) }
    var seekInterval by remember { mutableIntStateOf(PlayerSettings.seekIntervalSeconds) }
    var sleepTimer by remember { mutableStateOf<SleepTimer>(SleepTimer.Off) }
    var sleepDeadlineMs by remember { mutableLongStateOf(0L) }
    var resumedNoticeMs by remember { mutableStateOf<Long?>(null) }
    var resumeAppliedFor by remember { mutableStateOf<String?>(null) }
    val reclaimedPositionMs = remember(mrl) { VideoBackgroundSession.claim(mrl) }
    var languagesAppliedFor by remember { mutableStateOf<String?>(null) }
    var appearance by remember { mutableStateOf(SubtitleAppearanceStore.load()) }
    var audioDelaySeconds by remember { mutableDoubleStateOf(0.0) }
    var subtitleDelaySeconds by remember { mutableDoubleStateOf(0.0) }
    var lastSubtitleTrackId by remember { mutableStateOf<Int?>(null) }
    var volumeFlashUntilMs by remember { mutableLongStateOf(0L) }
    val focusRequester = remember { FocusRequester() }
    val fullscreen = LocalFullscreenController.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val currentMrl = playlist.getOrElse(currentIndex) { mrl }

    // -- Control visibility (old-app system + CloudStream rules). --
    var pinned by remember { mutableStateOf(false) }
    var manuallyHidden by remember { mutableStateOf(false) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var seekFeedbackUntilMs by remember { mutableLongStateOf(0L) }
    var visibilityNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val panelOpen = activePanel != PlayerPanel.NONE || activeCard != PlayerCard.NONE
    val visibilityState = ControlsVisibilityState(
        showControlsPref = controlPrefs.showPlayerControls,
        autoHide = controlPrefs.autoHidePlayerControls,
        hideDelayMs = controlPrefs.hideDelayMillis,
        pinned = pinned,
        panelOpen = panelOpen,
        playing = state.playing,
        manuallyHidden = manuallyHidden,
        lastInteractionMs = lastInteractionMs,
        seekFeedbackUntilMs = seekFeedbackUntilMs
    )
    val controlsVisible = visibilityState.visibleAt(visibilityNowMs)
    val hideDeadlineMs = visibilityState.nextHideDeadlineMs(visibilityNowMs)
    LaunchedEffect(hideDeadlineMs) {
        val deadline = hideDeadlineMs ?: return@LaunchedEffect
        delay((deadline - System.currentTimeMillis()).coerceAtLeast(0L))
        visibilityNowMs = System.currentTimeMillis()
    }
    LaunchedEffect(controlsVisible) {
        onControlsVisibilityChange(controlsVisible)
        overlay.setCursorBlank(!controlsVisible && controlPrefs.showPlayerControls)
    }
    fun interaction() {
        val now = System.currentTimeMillis()
        lastInteractionMs = now
        visibilityNowMs = now
        if (manuallyHidden) manuallyHidden = false
    }
    fun toggleControls() {
        // H / left-click / hide-show button (old app): flips the actual
        // visibility and persists it as the Show-player-controls
        // preference, so the choice survives file changes and restarts.
        val show = !controlsVisible
        persistControlPrefs(controlPrefs.copy(showPlayerControls = show))
        pinned = false
        manuallyHidden = false
        interaction()
        runCatching { focusRequester.requestFocus() }
    }
    fun revealForSeek() {
        // Seek-feedback reveal: a keyboard seek flashes the controls
        // briefly even when they were hidden.
        val now = System.currentTimeMillis()
        seekFeedbackUntilMs = now + SEEK_FEEDBACK_MS
        visibilityNowMs = now
    }

    // Seek-preview thumbnails: only a real local file gets frame grabs —
    // a streamed MRL would make the worker's second mpv instance fight
    // the single-stream server for the same bytes.
    val activeSeekPreviewFile = remember(currentMrl, seekPreviewFile) {
        File(currentMrl).takeIf { it.isFile }
            ?: seekPreviewFile?.takeIf { it.isFile && it.absolutePath == currentMrl }
    }
    val seekThumbnailWorker = remember(activeSeekPreviewFile) {
        activeSeekPreviewFile?.let { SeekThumbnailWorker(MpvSeekThumbnailGrabber()) }
    }
    var hoverSeekMs by remember { mutableStateOf<Long?>(null) }
    var seekPreviewImage by remember { mutableStateOf<BufferedImage?>(null) }
    val seekPreviewBitmap = remember(seekPreviewImage) { seekPreviewImage?.toComposeImageBitmap() }
    val seekPreviewTargetMs = scrubMs ?: hoverSeekMs

    fun requestSeekPreview(targetMs: Long) {
        val worker = seekThumbnailWorker ?: return
        val file = activeSeekPreviewFile ?: return
        if (state.durationMs <= 0L) return
        val target = targetMs.coerceIn(0L, state.durationMs)
        seekPreviewImage = worker.cachedFrame(file, target)
        worker.request(file, target) { position, image ->
            SwingUtilities.invokeLater {
                if ((scrubMs ?: hoverSeekMs) == position) {
                    seekPreviewImage = image
                }
            }
        }
    }

    fun clearSeekPreview(cancelWork: Boolean) {
        hoverSeekMs = null
        seekPreviewImage = null
        if (cancelWork) seekThumbnailWorker?.cancel()
    }

    DisposableEffect(seekThumbnailWorker) {
        onDispose { seekThumbnailWorker?.close() }
    }
    LaunchedEffect(seekThumbnailWorker, activeSeekPreviewFile, state.durationMs) {
        val worker = seekThumbnailWorker ?: return@LaunchedEffect
        val file = activeSeekPreviewFile ?: return@LaunchedEffect
        val duration = state.durationMs
        if (duration > 0L) {
            worker.prewarm(file, (1..9).map { step -> duration * step / 10 })
        }
    }

    fun resumeIdentity(forMrl: String): String =
        if (forMrl == mrl && resumeKey.isNotBlank()) resumeKey else forMrl

    val latestState by rememberUpdatedState(state)
    val latestBackground by rememberUpdatedState(backgroundPlayback)
    val latestIndex by rememberUpdatedState(currentIndex)
    val latestSleep by rememberUpdatedState(sleepTimer)
    val latestSleepDeadline by rememberUpdatedState(sleepDeadlineMs)
    val latestVolume by rememberUpdatedState(volumeUi)
    DisposableEffect(Unit) {
        onDispose {
            val leaving = latestState
            val leavingMrl = playlist.getOrElse(latestIndex) { mrl }
            if (leaving.positionMs > 0) {
                PlaybackPositions.save(
                    resumeIdentity(leavingMrl),
                    leaving.positionMs,
                    leaving.durationMs
                )
            }
            // Background playback: leaving with the toggle on hands the
            // video to the background session, which keeps it playing
            // (mini bar in the shell); otherwise the pipeline ends here
            // and the next viewer acquires a clean one.
            if (latestBackground && !leaving.ended && !leaving.failed &&
                leaving.positionMs > 0
            ) {
                VideoBackgroundSession.park(
                    ParkedVideo(
                        title = title,
                        playlist = playlist,
                        index = latestIndex,
                        positionMs = leaving.positionMs,
                        volume = latestVolume,
                        rate = leaving.rate,
                        resumeKey = resumeIdentity(leavingMrl),
                        sleepTimer = latestSleep,
                        sleepDeadlineMs = latestSleepDeadline
                    )
                )
            }
            overlay.dispose()
            engine.destroy()
            ScreenAwake.keepAwake(false)
        }
    }

    fun goToIndex(index: Int, manualJump: Boolean = false) {
        if (index !in playlist.indices) return
        if (manualJump) order.onManualJump(index)
        currentIndex = index
        interaction()
    }
    fun nextTrack() {
        order.onNext(currentIndex)?.let { goToIndex(it) }
    }
    fun previousTrack() {
        order.onPrevious(currentIndex)?.let { goToIndex(it) }
    }
    val latestNext by rememberUpdatedState(::nextTrack)
    val latestPrevious by rememberUpdatedState(::previousTrack)

    // Media keys reach this player while it is on screen.
    DisposableEffect(engine) {
        val unregister = MediaKeyHub.register(
            engine,
            MediaKeyHub.Handlers(
                onPlayPause = { engine.setPaused(latestState.playing) },
                onNext = { latestNext() },
                onPrevious = { latestPrevious() },
                onStop = { engine.setPaused(true) }
            )
        )
        onDispose { unregister() }
    }

    // Persist the position as it moves (resume), throttled.
    var lastSavedPositionMs by remember { mutableLongStateOf(-1L) }
    LaunchedEffect(state.positionMs, currentMrl) {
        if (state.positionMs > 0 &&
            abs(state.positionMs - lastSavedPositionMs) >= 5_000L
        ) {
            lastSavedPositionMs = state.positionMs
            PlaybackPositions.save(
                resumeIdentity(currentMrl),
                state.positionMs,
                state.durationMs
            )
        }
    }
    // Resume on open: a reclaimed background position wins over the
    // saved one; the Restart offer rides along.
    LaunchedEffect(currentMrl, state.durationMs) {
        if (state.durationMs <= 0L || resumeAppliedFor == currentMrl) {
            return@LaunchedEffect
        }
        resumeAppliedFor = currentMrl
        val target = (if (currentMrl == mrl) reclaimedPositionMs else null)
            ?: PlaybackPositions.load(resumeIdentity(currentMrl))
        if (target != null && target in 1 until state.durationMs) {
            engine.seekTo(target)
            resumedNoticeMs = target
        }
    }
    LaunchedEffect(resumedNoticeMs) {
        if (resumedNoticeMs != null) {
            delay(10_000L)
            resumedNoticeMs = null
        }
    }

    fun applyScale() {
        val settings = mpvScaleSettings(
            preset = scalePreset,
            stageWidth = stageWidthPx,
            stageHeight = stageHeightPx,
            videoWidth = state.videoWidth,
            videoHeight = state.videoHeight,
            userZoom = zoom
        )
        engine.setAspectZoom(settings.aspectOverride, settings.zoomLog2, settings.panscan)
    }
    val latestApplyScale by rememberUpdatedState(::applyScale)

    LaunchedEffect(Unit) {
        engine.start(canvas)
        focusRequester.requestFocus()
    }
    LaunchedEffect(currentMrl) {
        clearSeekPreview(cancelWork = true)
        engine.load(currentMrl)
        // The viewer's choices for this sitting are re-asserted per
        // file so a load never silently drops them.
        engine.setVideoRotate(videoRotate)
        engine.setVideoMirror(videoMirror)
        engine.setVolume(volumeUi)
        engine.setBrightness((brightnessUi - 50) * 2)
        engine.applyAppearance(appearance)
        audioDelaySeconds = 0.0
        subtitleDelaySeconds = 0.0
        engine.setAudioDelay(0.0)
        engine.setSubtitleDelay(0.0)
        languagesAppliedFor = null
        latestApplyScale()
    }
    LaunchedEffect(scalePreset, zoom, stageWidthPx, stageHeightPx, state.videoWidth, state.videoHeight) {
        if (state.videoWidth > 0) latestApplyScale()
    }
    // Preferred track languages, applied once per file when tracks exist.
    LaunchedEffect(currentMrl, state.audioTracks, state.subtitleTracks) {
        if (languagesAppliedFor == currentMrl) return@LaunchedEffect
        if (state.audioTracks.isEmpty() && state.subtitleTracks.isEmpty()) return@LaunchedEffect
        languagesAppliedFor = currentMrl
        if (preferredAudioLanguage.isNotEmpty()) {
            state.audioTracks.firstOrNull { it.language == preferredAudioLanguage }
                ?.let { engine.setAudioTrack(it.id) }
        }
        if (preferredSubtitleLanguage.isNotEmpty()) {
            state.subtitleTracks.firstOrNull { it.language == preferredSubtitleLanguage }
                ?.let { engine.setSubtitleTrack(it.id) }
        }
    }
    LaunchedEffect(shuffle) { order.shuffle = shuffle }
    LaunchedEffect(repeatMode, sleepTimer) {
        order.repeatMode = repeatMode
        engine.setLoopFile(
            repeatMode == RepeatMode.ONE && sleepTimer != SleepTimer.EndOfTrack
        )
    }
    val latestRepeatMode by rememberUpdatedState(repeatMode)
    val latestAutoNext by rememberUpdatedState(autoNext)
    DisposableEffect(engine) {
        engine.onEnded = {
            when {
                latestSleep == SleepTimer.EndOfTrack -> {
                    sleepTimer = SleepTimer.Off
                    engine.setPaused(true)
                }
                latestRepeatMode == RepeatMode.ONE -> Unit // loop-file replays
                latestRepeatMode == RepeatMode.ALL || latestAutoNext ->
                    order.onEnded(latestIndex)?.let { next ->
                        SwingUtilities.invokeLater { currentIndex = next }
                    }
                else -> Unit // auto-next off: stay on the ended frame
            }
        }
        onDispose { engine.onEnded = null }
    }
    LaunchedEffect(sleepTimer) {
        val timer = sleepTimer
        if (timer is SleepTimer.Minutes) {
            sleepDeadlineMs = System.currentTimeMillis() + timer.minutes * 60_000L
            delay(timer.minutes * 60_000L)
            engine.setPaused(true)
            sleepTimer = SleepTimer.Off
        }
    }
    DisposableEffect(state.playing) {
        ScreenAwake.keepAwake(state.playing)
        onDispose { ScreenAwake.keepAwake(false) }
    }
    // Remember-volume: persist debounced, only when the toggle is on.
    LaunchedEffect(volumeUi, controlPrefs.rememberVolume) {
        if (!controlPrefs.rememberVolume) return@LaunchedEffect
        delay(400L)
        if (controlPrefs.volume != volumeUi) {
            val updated = controlPrefs.copy(volume = volumeUi)
            controlPrefs = updated
            PlayerControlPreferencesStore.save(updated)
        }
    }

    fun setVolume(value: Int) {
        val next = value.coerceIn(0, MAX_PLAYER_VOLUME)
        volumeUi = next
        engine.setVolume(next)
        if (next > 0 && state.muted) engine.setMuted(false)
    }
    fun togglePlay() {
        interaction()
        if (state.ended) {
            engine.seekTo(0)
            engine.setPaused(false)
        } else {
            engine.setPaused(state.playing)
        }
    }
    fun seekBy(deltaMs: Long, feedback: Boolean = true) {
        engine.seekBy(deltaMs)
        if (feedback) revealForSeek() else interaction()
    }
    fun saveSnapshot() {
        interaction()
        val target = SnapshotPath.next(title)
        engine.saveSnapshot(target.absolutePath) { saved ->
            SwingUtilities.invokeLater {
                snapshotMessage = if (saved) target.absolutePath else ""
            }
        }
    }
    LaunchedEffect(volumeFlashUntilMs) {
        if (volumeFlashUntilMs > 0L) {
            delay((volumeFlashUntilMs - System.currentTimeMillis()).coerceAtLeast(0L))
            visibilityNowMs = System.currentTimeMillis()
        }
    }
    LaunchedEffect(snapshotMessage) {
        if (snapshotMessage != null) {
            delay(3_500)
            snapshotMessage = null
        }
    }
    fun cycleAudioTrack() {
        val tracks = state.audioTracks
        if (tracks.isEmpty()) return
        val current = tracks.indexOfFirst { it.selected }
        val next = tracks[(current + 1).mod(tracks.size)]
        engine.setAudioTrack(next.id)
        onPreferredAudioLanguage(next.language)
        interaction()
    }
    fun cycleSubtitleTrack(reverse: Boolean = false) {
        // Cycle through Off + tracks, VLC-style.
        val tracks = state.subtitleTracks
        if (tracks.isEmpty()) return
        val selectedIndex = tracks.indexOfFirst { it.selected }
        val step = if (reverse) -1 else 1
        val nextIndex = selectedIndex + step
        when {
            nextIndex < 0 -> {
                lastSubtitleTrackId = tracks.firstOrNull { it.selected }?.id
                engine.setSubtitleTrack(null)
                onPreferredSubtitleLanguage("")
            }
            nextIndex >= tracks.size -> {
                lastSubtitleTrackId = tracks.firstOrNull { it.selected }?.id
                engine.setSubtitleTrack(null)
                onPreferredSubtitleLanguage("")
            }
            else -> {
                val next = tracks[nextIndex]
                lastSubtitleTrackId = next.id
                engine.setSubtitleTrack(next.id)
                onPreferredSubtitleLanguage(next.language)
            }
        }
        interaction()
    }
    fun toggleSubtitles() {
        val selected = state.subtitleTracks.firstOrNull { it.selected }
        if (selected != null) {
            lastSubtitleTrackId = selected.id
            engine.setSubtitleTrack(null)
        } else {
            val restore = state.subtitleTracks.firstOrNull { it.id == lastSubtitleTrackId }
                ?: state.subtitleTracks.firstOrNull()
            restore?.let { engine.setSubtitleTrack(it.id) }
        }
        interaction()
    }

    fun handleKeyAction(action: PlayerKeyAction): Boolean {
        when (action) {
            PlayerKeyAction.TOGGLE_PLAY -> togglePlay()
            PlayerKeyAction.PLAY -> { engine.setPaused(false); interaction() }
            PlayerKeyAction.PAUSE -> { engine.setPaused(true); interaction() }
            PlayerKeyAction.STOP -> { engine.stop(); interaction() }
            PlayerKeyAction.DELETE -> {
                val delete = onDelete ?: return false
                delete(); interaction()
            }
            PlayerKeyAction.TOGGLE_CONTROLS -> toggleControls()
            PlayerKeyAction.PIN_CONTROLS -> {
                // Old app C: flips Show-player-controls and pins to match.
                val show = !controlPrefs.showPlayerControls
                persistControlPrefs(controlPrefs.copy(showPlayerControls = show))
                pinned = show
                manuallyHidden = false
                interaction()
            }
            PlayerKeyAction.TOGGLE_FULLSCREEN -> {
                val controller = fullscreen ?: return false
                controller.toggle(); interaction()
            }
            PlayerKeyAction.EXIT_FULLSCREEN_OR_CLOSE -> {
                // Esc layers: card, then sheet, then fullscreen, then
                // the preview screen's own back handling.
                when {
                    activeCard != PlayerCard.NONE -> activeCard = PlayerCard.NONE
                    activePanel != PlayerPanel.NONE -> activePanel = PlayerPanel.NONE
                    fullscreen?.isFullscreen() == true -> fullscreen.toggle()
                    else -> return false
                }
                interaction()
            }
            PlayerKeyAction.NEXT -> nextTrack()
            PlayerKeyAction.PREVIOUS -> previousTrack()
            PlayerKeyAction.VOLUME_UP -> {
                setVolume(volumeUi + PlayerKeySteps.VOLUME_STEP); interaction()
            }
            PlayerKeyAction.VOLUME_DOWN -> {
                setVolume(volumeUi - PlayerKeySteps.VOLUME_STEP); interaction()
            }
            PlayerKeyAction.TOGGLE_MUTE -> {
                engine.setMuted(!state.muted); interaction()
            }
            PlayerKeyAction.SPEED_UP_COARSE -> {
                engine.setRate(
                    (state.rate * PlayerKeySteps.COARSE_RATE_FACTOR)
                        .coerceAtMost(PlayerKeySteps.MAX_RATE)
                ); interaction()
            }
            PlayerKeyAction.SPEED_DOWN_COARSE -> {
                engine.setRate(
                    (state.rate / PlayerKeySteps.COARSE_RATE_FACTOR)
                        .coerceAtLeast(PlayerKeySteps.MIN_RATE)
                ); interaction()
            }
            PlayerKeyAction.SPEED_UP_FINE -> {
                engine.setRate(
                    (state.rate + PlayerKeySteps.FINE_RATE_STEP)
                        .coerceAtMost(PlayerKeySteps.MAX_RATE)
                ); interaction()
            }
            PlayerKeyAction.SPEED_DOWN_FINE -> {
                engine.setRate(
                    (state.rate - PlayerKeySteps.FINE_RATE_STEP)
                        .coerceAtLeast(PlayerKeySteps.MIN_RATE)
                ); interaction()
            }
            PlayerKeyAction.SPEED_RESET -> { engine.setRate(1f); interaction() }
            PlayerKeyAction.SEEK_SHORT_BACK -> seekBy(-PlayerKeySteps.SHORT_SEEK_MS)
            PlayerKeyAction.SEEK_SHORT_FORWARD -> seekBy(PlayerKeySteps.SHORT_SEEK_MS)
            PlayerKeyAction.SEEK_INTERVAL_BACK -> seekBy(-seekInterval * 1000L)
            PlayerKeyAction.SEEK_INTERVAL_FORWARD -> seekBy(seekInterval * 1000L)
            PlayerKeyAction.SEEK_3S_BACK -> seekBy(-3_000L)
            PlayerKeyAction.SEEK_3S_FORWARD -> seekBy(3_000L)
            PlayerKeyAction.SEEK_10S_BACK -> seekBy(-10_000L)
            PlayerKeyAction.SEEK_10S_FORWARD -> seekBy(10_000L)
            PlayerKeyAction.SEEK_60S_BACK -> seekBy(-60_000L)
            PlayerKeyAction.SEEK_60S_FORWARD -> seekBy(60_000L)
            PlayerKeyAction.SEEK_300S_BACK -> seekBy(-300_000L)
            PlayerKeyAction.SEEK_300S_FORWARD -> seekBy(300_000L)
            PlayerKeyAction.REPEAT_ALL_TOGGLE -> {
                repeatMode = if (repeatMode == RepeatMode.ALL) {
                    RepeatMode.OFF
                } else {
                    RepeatMode.ALL
                }
                interaction()
            }
            PlayerKeyAction.REPEAT_ONE_TOGGLE -> {
                repeatMode = if (repeatMode == RepeatMode.ONE) {
                    RepeatMode.OFF
                } else {
                    RepeatMode.ONE
                }
                interaction()
            }
            PlayerKeyAction.SHUFFLE_TOGGLE -> { shuffle = !shuffle; interaction() }
            PlayerKeyAction.CYCLE_AUDIO_TRACK -> cycleAudioTrack()
            PlayerKeyAction.CYCLE_SUBTITLE_TRACK -> cycleSubtitleTrack()
            PlayerKeyAction.CYCLE_SUBTITLE_TRACK_REVERSE -> cycleSubtitleTrack(reverse = true)
            PlayerKeyAction.TOGGLE_SUBTITLES -> toggleSubtitles()
            PlayerKeyAction.AUDIO_DELAY_DOWN -> {
                audioDelaySeconds -= PlayerKeySteps.SYNC_STEP_SECONDS
                engine.setAudioDelay(audioDelaySeconds); interaction()
            }
            PlayerKeyAction.AUDIO_DELAY_UP -> {
                audioDelaySeconds += PlayerKeySteps.SYNC_STEP_SECONDS
                engine.setAudioDelay(audioDelaySeconds); interaction()
            }
            PlayerKeyAction.SUBTITLE_DELAY_DOWN -> {
                subtitleDelaySeconds -= PlayerKeySteps.SYNC_STEP_SECONDS
                engine.setSubtitleDelay(subtitleDelaySeconds); interaction()
            }
            PlayerKeyAction.SUBTITLE_DELAY_UP -> {
                subtitleDelaySeconds += PlayerKeySteps.SYNC_STEP_SECONDS
                engine.setSubtitleDelay(subtitleDelaySeconds); interaction()
            }
            PlayerKeyAction.SNAPSHOT -> saveSnapshot()
            PlayerKeyAction.SUBTITLE_SETTINGS -> {
                activePanel = PlayerPanel.NONE
                activeCard = PlayerCard.SUBTITLE
                interaction()
            }
            PlayerKeyAction.ASPECT_ZOOM -> {
                scalePreset = VideoScalePreset.FIT_SCREEN; interaction()
            }
            PlayerKeyAction.ASPECT_FIT -> {
                scalePreset = VideoScalePreset.BEST_FIT; interaction()
            }
            PlayerKeyAction.ASPECT_CYCLE -> {
                scalePreset = scalePreset.next(); interaction()
            }
            PlayerKeyAction.ASPECT_FIT_FILL_TOGGLE -> {
                scalePreset = if (scalePreset == VideoScalePreset.BEST_FIT) {
                    VideoScalePreset.FILL
                } else {
                    VideoScalePreset.BEST_FIT
                }
                interaction()
            }
            PlayerKeyAction.ROTATE -> {
                videoRotate = (videoRotate + 90) % 360
                engine.setVideoRotate(videoRotate)
                interaction()
            }
        }
        return true
    }
    val latestKeyHandler by rememberUpdatedState(::handleKeyAction)
    var hKeyPressed by remember { mutableStateOf(false) }

    // Pointer input on the native surface itself: the canvas is the
    // heavyweight window mpv paints into, so AWT listeners on it are
    // the one path that always hears the mouse over the bare video —
    // move reveals, left-click toggles controls, double-click
    // fullscreen, wheel is volume.
    var lastClickAtMs by remember { mutableLongStateOf(0L) }
    var lastClickX by remember { mutableIntStateOf(-1) }
    var lastClickY by remember { mutableIntStateOf(-1) }
    val clickTimer = remember {
        Timer(280) { }.apply { isRepeats = false }
    }
    val latestToggleControls by rememberUpdatedState(::toggleControls)
    val latestInteraction by rememberUpdatedState(::interaction)
    fun handleVideoClick(x: Int, y: Int, clickCount: Int) {
        val now = System.currentTimeMillis()
        // The same physical click can be reported by both the canvas
        // and the overlay background where alpha hit-testing does not
        // pass it through; that is one click, not a double-click.
        if (now - lastClickAtMs < 80L && abs(x - lastClickX) < 4 && abs(y - lastClickY) < 4) {
            return
        }
        lastClickAtMs = now
        lastClickX = x
        lastClickY = y
        if (clickCount >= 2) {
            clickTimer.stop()
            fullscreen?.toggle()
            interaction()
        } else {
            // Single click toggles the controls, delayed just enough
            // that a double-click for fullscreen does not also toggle
            // them twice on the way.
            clickTimer.stop()
            clickTimer.addActionListener(object : java.awt.event.ActionListener {
                override fun actionPerformed(event: java.awt.event.ActionEvent) {
                    clickTimer.removeActionListener(this)
                    latestToggleControls()
                }
            })
            clickTimer.start()
        }
    }
    val latestVideoClick by rememberUpdatedState(::handleVideoClick)
    fun handleWheel(notches: Int) {
        if (notches == 0) return
        setVolume(volumeUi - notches * PlayerKeySteps.VOLUME_STEP)
        volumeFlashUntilMs = System.currentTimeMillis() + 1_200L
        visibilityNowMs = System.currentTimeMillis()
        interaction()
    }
    val latestWheel by rememberUpdatedState(::handleWheel)

    DisposableEffect(canvas) {
        var lastMoveX = -1
        var lastMoveY = -1
        val motion = object : MouseMotionAdapter() {
            override fun mouseMoved(event: MouseEvent) {
                if (lastMoveX >= 0 &&
                    abs(event.x - lastMoveX) + abs(event.y - lastMoveY) >
                    CONTROLS_MOVE_THRESHOLD_PX
                ) {
                    latestInteraction()
                }
                lastMoveX = event.x
                lastMoveY = event.y
            }
        }
        val mouse = object : MouseAdapter() {
            override fun mouseClicked(event: MouseEvent) {
                if (event.button == MouseEvent.BUTTON1) {
                    latestVideoClick(event.x, event.y, event.clickCount)
                }
            }
        }
        val wheel = java.awt.event.MouseWheelListener { event: MouseWheelEvent ->
            latestWheel(event.wheelRotation)
        }
        canvas.addMouseMotionListener(motion)
        canvas.addMouseListener(mouse)
        canvas.addMouseWheelListener(wheel)
        onDispose {
            canvas.removeMouseMotionListener(motion)
            canvas.removeMouseListener(mouse)
            canvas.removeMouseWheelListener(wheel)
            clickTimer.stop()
        }
    }
    @Composable
    fun GlassCard(
        title: String,
        modifier: Modifier = Modifier,
        content: @Composable () -> Unit
    ) {
        Column(
            modifier = modifier.widthIn(min = 300.dp, max = 360.dp)
                .background(GlassBackground, RoundedCornerShape(18.dp))
                .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                GlassIconButton(
                    icon = Icons.Filled.Close,
                    description = stringResource(Res.string.player_close),
                    onClick = { activeCard = PlayerCard.NONE; interaction() }
                )
            }
            content()
        }
    }

    @Composable
    fun StepperButton(label: String, onClick: () -> Unit) {
        Box(
            modifier = Modifier.size(32.dp)
                .background(Color.White.copy(alpha = 0.10f), CircleShape)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Text(text = label, color = Color.White)
        }
    }

    @Composable
    fun CustomSleepTimerRow() {
        var hours by remember { mutableIntStateOf(0) }
        var minutes by remember { mutableIntStateOf(30) }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(Res.string.player_sleep_custom),
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelLarge
            )
            StepperButton(label = "-", onClick = { hours = (hours - 1).coerceAtLeast(0) })
            Text(text = "${hours}h", color = Color.White)
            StepperButton(label = "+", onClick = { hours = (hours + 1).coerceAtMost(12) })
            StepperButton(label = "-", onClick = { minutes = (minutes - 5).coerceAtLeast(0) })
            Text(text = "${minutes}m", color = Color.White)
            StepperButton(label = "+", onClick = { minutes = (minutes + 5).coerceAtMost(55) })
            TextButton(
                onClick = {
                    val total = hours * 60 + minutes
                    if (total > 0) {
                        sleepTimer = SleepTimer.Minutes(total)
                        interaction()
                    }
                }
            ) {
                Text(stringResource(Res.string.player_apply), color = PlayerAmber)
            }
        }
    }

    @Composable
    fun SliderSettingsToggles() {
        ToggleRow(
            label = stringResource(Res.string.player_auto_hide_volume_slider),
            checked = controlPrefs.autoHideVolumeSlider,
            onCheckedChange = { value ->
                persistControlPrefs(controlPrefs.copy(autoHideVolumeSlider = value))
                interaction()
            }
        )
        ToggleRow(
            label = stringResource(Res.string.player_auto_hide_brightness_slider),
            checked = controlPrefs.autoHideBrightnessSlider,
            onCheckedChange = { value ->
                persistControlPrefs(
                    controlPrefs.copy(autoHideBrightnessSlider = value)
                )
                interaction()
            }
        )
        ToggleRow(
            label = stringResource(Res.string.player_auto_hide_player_buttons),
            checked = controlPrefs.autoHidePlayerControls,
            onCheckedChange = { value ->
                persistControlPrefs(
                    controlPrefs.copy(autoHidePlayerControls = value)
                )
                interaction()
            }
        )
        ToggleRow(
            label = stringResource(Res.string.player_show_player_controls),
            checked = controlPrefs.showPlayerControls,
            onCheckedChange = { value ->
                persistControlPrefs(controlPrefs.copy(showPlayerControls = value))
                interaction()
            }
        )
        ToggleRow(
            label = stringResource(Res.string.player_remember_volume),
            checked = controlPrefs.rememberVolume,
            onCheckedChange = { value ->
                persistControlPrefs(controlPrefs.copy(rememberVolume = value))
                interaction()
            }
        )
        Text(
            text = stringResource(Res.string.player_controls_auto_hide),
            color = Color.White,
            style = MaterialTheme.typography.labelLarge
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PlayerControlPreferences.HIDE_DELAY_CHOICES_MS.forEach { delayMs ->
                FilterChip(
                    selected = controlPrefs.hideDelayMillis == delayMs,
                    onClick = {
                        persistControlPrefs(
                            controlPrefs.copy(hideDelayMillis = delayMs)
                        )
                        interaction()
                    },
                    label = {
                        Text(
                            stringResource(
                                Res.string.player_seconds_value,
                                (delayMs / 1000).toInt()
                            )
                        )
                    }
                )
            }
        }
    }

    @Composable
    fun SpeedCard(modifier: Modifier = Modifier) {
        GlassCard(
            title = stringResource(Res.string.player_speed),
            modifier = modifier
        ) {
            Text(
                text = stringResource(Res.string.player_rate_value, state.rate),
                color = PlayerAmber,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Slider(
                value = state.rate,
                onValueChange = { value ->
                    // Instant while dragging.
                    engine.setRate(value)
                    interaction()
                },
                valueRange = PlayerKeySteps.MIN_RATE..PlayerKeySteps.MAX_RATE
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
                    .forEach { value ->
                        FilterChip(
                            selected = abs(state.rate - value) < 0.01f,
                            onClick = { engine.setRate(value); interaction() },
                            label = {
                                Text(stringResource(Res.string.player_rate_value, value))
                            }
                        )
                    }
            }
            TextButton(onClick = { engine.setRate(1f); interaction() }) {
                Text(
                    stringResource(Res.string.player_rate_value, 1.0f),
                    color = Color.White
                )
            }
        }
    }

    @Composable
    fun AspectCard(modifier: Modifier = Modifier) {
        GlassCard(
            title = stringResource(Res.string.player_aspect),
            modifier = modifier
        ) {
            Text(
                text = scalePreset.label,
                color = PlayerAmber,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Column(
                modifier = Modifier.heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                VideoScalePreset.entries.forEach { preset ->
                    TickRow(
                        label = preset.label,
                        selected = scalePreset == preset,
                        onClick = { scalePreset = preset; interaction() }
                    )
                }
            }
            Text(
                text = stringResource(Res.string.player_zoom_value, zoom),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge
            )
            Slider(
                value = zoom.toFloat(),
                onValueChange = { value ->
                    zoom = value.toDouble()
                    interaction()
                },
                valueRange = 0.5f..3.0f
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1.0, 1.25, 1.5, 2.0, 3.0).forEach { value ->
                    FilterChip(
                        selected = abs(zoom - value) < 0.01,
                        onClick = { zoom = value; interaction() },
                        label = {
                            Text(stringResource(Res.string.player_zoom_suffix, value))
                        }
                    )
                }
            }
            TickRow(
                label = stringResource(Res.string.player_rotate_90) +
                    if (videoRotate != 0) " ($videoRotate°)" else "",
                selected = videoRotate != 0,
                onClick = {
                    videoRotate = (videoRotate + 90) % 360
                    engine.setVideoRotate(videoRotate)
                    interaction()
                }
            )
            TickRow(
                label = stringResource(Res.string.player_mirror),
                selected = videoMirror,
                onClick = {
                    videoMirror = !videoMirror
                    engine.setVideoMirror(videoMirror)
                    interaction()
                }
            )
            TickRow(
                label = stringResource(Res.string.player_save_snapshot),
                selected = false,
                onClick = { saveSnapshot() }
            )
        }
    }

    @Composable
    fun BrightnessCard(modifier: Modifier = Modifier) {
        // Physical monitor brightness (DDC/CI) is read off the UI
        // thread; writes while dragging are throttled to the latest
        // value because DDC is slow.
        LaunchedEffect(Unit) {
            val reading = withContext(Dispatchers.IO) {
                WindowsMonitorBrightness.read()
            }
            monitorBrightness = reading?.percent
            monitorName = reading?.monitorDescription.orEmpty()
        }
        var pendingMonitorWrite by remember { mutableStateOf<Float?>(null) }
        LaunchedEffect(pendingMonitorWrite) {
            val target = pendingMonitorWrite ?: return@LaunchedEffect
            delay(150L)
            withContext(Dispatchers.IO) {
                WindowsMonitorBrightness.setPercent(target)
            }
        }
        GlassCard(
            title = stringResource(Res.string.player_brightness),
            modifier = modifier
        ) {
            Text(
                text = stringResource(Res.string.player_brightness_video) +
                    " · " + stringResource(Res.string.player_brightness_value, brightnessUi),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge
            )
            Slider(
                value = brightnessUi.toFloat(),
                onValueChange = { value ->
                    brightnessUi = value.roundToInt()
                    // Instant while dragging.
                    engine.setBrightness((brightnessUi - 50) * 2)
                    interaction()
                },
                onValueChangeFinished = {
                    PlayerSettings.videoBrightness = brightnessUi
                },
                valueRange = 0f..100f
            )
            val monitor = monitorBrightness
            if (monitor != null) {
                Text(
                    text = stringResource(Res.string.player_brightness_monitor) +
                        (if (monitorName.isNotBlank()) " · $monitorName" else "") +
                        " · ${monitor.roundToInt()}%",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = monitor,
                    onValueChange = { value ->
                        monitorBrightness = value
                        pendingMonitorWrite = value
                        interaction()
                    },
                    valueRange = 0f..100f
                )
            } else {
                Text(
                    text = stringResource(
                        Res.string.player_brightness_monitor_unavailable
                    ),
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            TextButton(onClick = {
                brightnessUi = 50
                engine.setBrightness(0)
                PlayerSettings.videoBrightness = 50
                interaction()
            }) {
                Text(stringResource(Res.string.subtitle_reset), color = Color.White)
            }
        }
    }

    @Composable
    fun SliderSettingsCard(modifier: Modifier = Modifier) {
        GlassCard(
            title = stringResource(Res.string.player_slider_settings),
            modifier = modifier
        ) {
            SliderSettingsToggles()
        }
    }

    @Composable
    fun SubtitleCard(modifier: Modifier = Modifier) {
        GlassCard(
            title = stringResource(Res.string.player_subtitle_appearance),
            modifier = modifier.widthIn(min = 340.dp, max = 400.dp)
        ) {
            Text(
                text = stringResource(Res.string.player_drag_subtitle_hint),
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.labelMedium
            )
            Column(
                modifier = Modifier.heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                SubtitleAppearanceSection(
                    appearance = appearance,
                    onAppearance = { updated ->
                        appearance = updated
                        SubtitleAppearanceStore.save(updated)
                        engine.applyAppearance(updated)
                        interaction()
                    }
                )
            }
        }
    }

    @Composable
    fun SubtitleDragPreview() {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val heightPx = with(density) { maxHeight.toPx() }
            val previewY = (appearance.verticalPosition * heightPx).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, previewY) }
                    .align(Alignment.TopCenter)
                    .background(GlassBackground, RoundedCornerShape(8.dp))
                    .border(1.dp, PlayerAmber, RoundedCornerShape(8.dp))
                    .padding(horizontal = 18.dp, vertical = 8.dp)
                    .pointerInput(heightPx) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            if (heightPx > 0f) {
                                val next = (appearance.verticalPosition +
                                    dragAmount.y / heightPx)
                                    .coerceIn(0.08f, 0.92f)
                                val updated = appearance.copy(
                                    verticalPosition = next,
                                    useSystemDefaults = false
                                )
                                appearance = updated
                                SubtitleAppearanceStore.save(updated)
                                engine.applyAppearance(updated)
                            }
                            interaction()
                        }
                    }
            ) {
                Text(
                    text = stringResource(Res.string.player_subtitles),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }

    @Composable
    fun SeekBarRow() {
        val durationMs = state.durationMs
        val positionMs = scrubMs ?: state.positionMs
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
                .background(GlassBackground, RoundedCornerShape(50))
                .border(1.dp, GlassBorder, RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Text(
                text = Formatters.duration(positionMs),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium
            )
            Box(
                modifier = Modifier.weight(1f).height(28.dp)
                    .pointerInput(durationMs) {
                        if (durationMs <= 0L) return@pointerInput
                        var lastSeekAtMs = 0L
                        fun targetAt(x: Float): Long {
                            val fraction = (x / size.width.toFloat()).coerceIn(0f, 1f)
                            return (fraction * durationMs).toLong()
                        }
                        detectDragGestures(
                            onDragStart = { offset ->
                                val target = targetAt(offset.x)
                                scrubMs = target
                                requestSeekPreview(target)
                                engine.seekTo(target)
                                lastSeekAtMs = System.currentTimeMillis()
                                interaction()
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val target = targetAt(change.position.x)
                                scrubMs = target
                                requestSeekPreview(target)
                                // Instant while dragging, throttled only
                                // enough to keep the engine queue sane;
                                // the label and preview are live on
                                // every move, paused included.
                                val now = System.currentTimeMillis()
                                if (now - lastSeekAtMs >= 80L) {
                                    engine.seekTo(target)
                                    lastSeekAtMs = now
                                }
                                interaction()
                            },
                            onDragEnd = {
                                scrubMs?.let { engine.seekTo(it) }
                                scrubMs = null
                                clearSeekPreview(cancelWork = true)
                                interaction()
                            },
                            onDragCancel = {
                                scrubMs = null
                                clearSeekPreview(cancelWork = true)
                            }
                        )
                    }
                    .pointerInput(durationMs) {
                        if (durationMs <= 0L) return@pointerInput
                        detectTapGestures { offset ->
                            val fraction = (offset.x / size.width.toFloat())
                                .coerceIn(0f, 1f)
                            engine.seekTo((fraction * durationMs).toLong())
                            interaction()
                        }
                    }
                    .pointerInput(durationMs, seekThumbnailWorker) {
                        if (durationMs <= 0L) return@pointerInput
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull() ?: continue
                                when (event.type) {
                                    PointerEventType.Move -> {
                                        if (scrubMs == null && size.width > 0) {
                                            val fraction = (change.position.x / size.width)
                                                .coerceIn(0f, 1f)
                                            val target = (fraction * durationMs).toLong()
                                            hoverSeekMs = target
                                            requestSeekPreview(target)
                                        }
                                    }
                                    PointerEventType.Exit -> {
                                        if (scrubMs == null) {
                                            clearSeekPreview(cancelWork = true)
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
            ) {
                val playedFraction = if (durationMs > 0) {
                    (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val bufferedFraction = if (durationMs > 0) {
                    (state.bufferedMs.toFloat() / durationMs).coerceIn(0f, 1f)
                } else {
                    0f
                }
                // Track: unbuffered, buffered (honest cache reach),
                // played (amber), chapter ticks, thumb.
                Box(
                    modifier = Modifier.fillMaxWidth().height(4.dp)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.22f))
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(bufferedFraction)
                            .height(4.dp)
                            .background(Color.White.copy(alpha = 0.45f))
                    )
                    Box(
                        modifier = Modifier.fillMaxWidth(playedFraction)
                            .height(4.dp)
                            .background(PlayerAmber)
                    )
                }
                if (durationMs > 0L) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val trackWidth = maxWidth
                        state.chapters.forEach { chapter ->
                            if (chapter.timeMs in 1 until durationMs) {
                                val fraction = chapter.timeMs.toFloat() / durationMs
                                Box(
                                    modifier = Modifier
                                        .offset(x = trackWidth * fraction - 1.dp)
                                        .width(2.dp).height(12.dp)
                                        .align(Alignment.CenterStart)
                                        .background(Color.White.copy(alpha = 0.7f))
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .offset(x = trackWidth * playedFraction - 7.dp)
                                .size(14.dp)
                                .align(Alignment.CenterStart)
                                .background(Color.White, CircleShape)
                                .border(3.dp, PlayerAmber, CircleShape)
                        )
                        val previewTarget = seekPreviewTargetMs
                        if (previewTarget != null) {
                            val fraction = (previewTarget.toFloat() / durationMs)
                                .coerceIn(0f, 1f)
                            val bubbleWidth = 176.dp
                            val bubbleX = (trackWidth * fraction - bubbleWidth / 2)
                                .coerceIn(0.dp, (trackWidth - bubbleWidth).coerceAtLeast(0.dp))
                            val chapter = state.chapters
                                .lastOrNull { it.timeMs <= previewTarget }
                            Column(
                                modifier = Modifier.width(bubbleWidth)
                                    .offset(
                                        x = bubbleX,
                                        y = if (seekPreviewBitmap != null) {
                                            (-168).dp
                                        } else {
                                            (-64).dp
                                        }
                                    )
                                    .background(GlassBackground, RoundedCornerShape(12.dp))
                                    .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                                    .padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                seekPreviewBitmap?.let { bitmap ->
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = null,
                                        modifier = Modifier.width(164.dp).height(92.dp),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Text(
                                    text = Formatters.duration(previewTarget),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                if (chapter != null && chapter.title.isNotBlank()) {
                                    Text(
                                        text = chapter.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Text(
                text = Formatters.duration(durationMs),
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }

    @Composable
    fun TracksSheet() {
        MaterialTheme(colorScheme = PlayerColorScheme) {
        val chooseSubtitleTitle = stringResource(Res.string.player_choose_subtitle)
        Dialog(onDismissRequest = { activePanel = PlayerPanel.NONE }) {
            Column(
                modifier = Modifier
                    .background(Color(0xFF14161A), RoundedCornerShape(18.dp))
                    .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                    .padding(20.dp)
                    .widthIn(min = 420.dp, max = 760.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(Res.string.player_audio_subtitles),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    GlassIconButton(
                        icon = Icons.Filled.Close,
                        description = stringResource(Res.string.player_close),
                        onClick = { activePanel = PlayerPanel.NONE }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.heightIn(max = 420.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = stringResource(Res.string.player_audio),
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (state.audioTracks.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.player_no_audio_tracks),
                                color = Color.White.copy(alpha = 0.6f)
                            )
                        }
                        state.audioTracks.forEach { track ->
                            TickRow(
                                label = track.label,
                                selected = track.selected,
                                onClick = {
                                    engine.setAudioTrack(track.id)
                                    onPreferredAudioLanguage(track.language)
                                    interaction()
                                }
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(Res.string.player_subtitles),
                                color = Color.White.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                SwingUtilities.invokeLater {
                                    val chooser = JFileChooser().apply {
                                        dialogTitle = chooseSubtitleTitle
                                    }
                                    if (chooser.showOpenDialog(swingHost) ==
                                        JFileChooser.APPROVE_OPTION
                                    ) {
                                        engine.addExternalSubtitle(
                                            chooser.selectedFile.absolutePath
                                        )
                                    }
                                }
                                interaction()
                            }) {
                                Text(
                                    stringResource(Res.string.player_upload_subtitle),
                                    color = PlayerAmber
                                )
                            }
                        }
                        TickRow(
                            label = stringResource(Res.string.player_off),
                            selected = state.subtitleTracks.none { it.selected },
                            onClick = {
                                engine.setSubtitleTrack(null)
                                onPreferredSubtitleLanguage("")
                                interaction()
                            }
                        )
                        state.subtitleTracks.forEach { track ->
                            TickRow(
                                label = track.label,
                                selected = track.selected,
                                onClick = {
                                    engine.setSubtitleTrack(track.id)
                                    lastSubtitleTrackId = track.id
                                    onPreferredSubtitleLanguage(track.language)
                                    interaction()
                                }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(onClick = {
                        activePanel = PlayerPanel.NONE
                        activeCard = PlayerCard.SUBTITLE
                        interaction()
                    }) {
                        Text(
                            stringResource(Res.string.player_subtitle_appearance),
                            color = Color.White
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { activePanel = PlayerPanel.NONE }) {
                        Text(stringResource(Res.string.player_close), color = Color.White)
                    }
                }
            }
        }
        }
    }

    @Composable
    fun QueueSheet() {
        MaterialTheme(colorScheme = PlayerColorScheme) {
        Dialog(onDismissRequest = { activePanel = PlayerPanel.NONE }) {
            Column(
                modifier = Modifier
                    .background(Color(0xFF14161A), RoundedCornerShape(18.dp))
                    .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                    .padding(20.dp)
                    .widthIn(min = 420.dp, max = 720.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(Res.string.player_playlist),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    GlassIconButton(
                        icon = Icons.Filled.Close,
                        description = stringResource(Res.string.player_close),
                        onClick = { activePanel = PlayerPanel.NONE }
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = autoNext,
                        onClick = {
                            autoNext = !autoNext
                            PlayerSettings.autoNext = autoNext
                            interaction()
                        },
                        label = { Text(stringResource(Res.string.player_auto_next)) }
                    )
                    FilterChip(
                        selected = shuffle,
                        onClick = { shuffle = !shuffle; interaction() },
                        label = { Text(stringResource(Res.string.player_shuffle)) }
                    )
                    FilterChip(
                        selected = repeatMode != RepeatMode.OFF,
                        onClick = {
                            repeatMode = when (repeatMode) {
                                RepeatMode.OFF -> RepeatMode.ALL
                                RepeatMode.ALL -> RepeatMode.ONE
                                RepeatMode.ONE -> RepeatMode.OFF
                            }
                            interaction()
                        },
                        label = {
                            Text(
                                stringResource(
                                    Res.string.player_repeat, repeatMode.name
                                )
                            )
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (playlist.size <= 1) {
                    Text(
                        text = stringResource(Res.string.player_queue_empty),
                        color = Color.White.copy(alpha = 0.6f)
                    )
                }
                // The panel shows the order that will actually play:
                // current first, then the live shuffle permutation.
                val displayOrder = remember(
                    playlist, currentIndex, shuffle, repeatMode
                ) {
                    order.upcomingOrder(currentIndex)
                }
                Column(
                    modifier = Modifier.heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    displayOrder.forEach { index ->
                        val entry = playlist[index]
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (index == currentIndex) {
                                        Color.White.copy(alpha = 0.10f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable {
                                    goToIndex(index, manualJump = true)
                                    activePanel = PlayerPanel.NONE
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "${index + 1}",
                                color = Color.White.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.width(36.dp)
                            )
                            Text(
                                text = entry.substringAfterLast('/')
                                    .substringAfterLast('\\')
                                    .ifBlank { entry },
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (index == currentIndex) {
                                Text(
                                    text = stringResource(Res.string.player_now_playing),
                                    color = PlayerAmber,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Row(modifier = Modifier.padding(top = 12.dp)) {
                    Text(
                        text = stringResource(
                            Res.string.player_queue_count, playlist.size
                        ),
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { activePanel = PlayerPanel.NONE }) {
                        Text(stringResource(Res.string.player_close), color = Color.White)
                    }
                }
            }
        }
        }
    }

    @Composable
    fun AudioTab() {
        var leveling by remember { mutableStateOf(false) }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ToggleRow(
                label = stringResource(Res.string.player_volume_leveling),
                checked = leveling,
                onCheckedChange = { enabled ->
                    leveling = enabled
                    engine.setLoudnessNormalization(enabled)
                    interaction()
                }
            )
            Text(
                text = stringResource(Res.string.player_volume_hint),
                color = Color.White.copy(alpha = 0.7f)
            )
            Text(
                text = stringResource(
                    Res.string.player_audio_sync,
                    "%.2f".format(audioDelaySeconds)
                ),
                color = Color.White
            )
            Slider(
                value = audioDelaySeconds.toFloat(),
                onValueChange = { value ->
                    audioDelaySeconds = value.toDouble()
                    engine.setAudioDelay(audioDelaySeconds)
                    interaction()
                },
                valueRange = -2f..2f
            )
        }
    }

    @Composable
    fun FiltersTab() {
        val userShadersDir = remember {
            File(
                System.getenv("APPDATA") ?: System.getProperty("user.home"),
                "Pranto Drive v2/shaders"
            ).apply { mkdirs() }
        }
        val bundledShadersDir = remember {
            System.getProperty("compose.application.resources.dir")
                ?.let { File(it, "mpv/shaders") }
        }
        val dirs = remember(userShadersDir, bundledShadersDir) {
            listOfNotNull(userShadersDir, bundledShadersDir)
        }
        var preset by remember { mutableStateOf(ShaderPreset.NONE) }
        val customFiles = remember { listCustomShaders(userShadersDir) }
        val selectedCustom = remember { mutableStateOf(setOf<String>()) }
        var status by remember { mutableStateOf<ShaderStatus>(ShaderStatus.None) }
        val gate = remember { HeavyShaderGate() }
        val heavyAllowed = gate.evaluate(
            state.hwdecEngaged, state.framesPresented, state.framesDropped
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ShaderPreset.entries.forEach { candidate ->
                val enabled = !candidate.heavy || heavyAllowed
                TickRow(
                    label = candidate.label +
                        if (candidate.heavy && !heavyAllowed) {
                            stringResource(Res.string.player_shader_needs_headroom)
                        } else {
                            ""
                        },
                    selected = preset == candidate,
                    enabled = enabled,
                    onClick = { preset = candidate; interaction() }
                )
            }
            if (customFiles.isNotEmpty()) {
                Text(
                    text = stringResource(Res.string.player_custom_shaders),
                    color = Color.White.copy(alpha = 0.7f)
                )
                customFiles.forEach { name ->
                    ToggleRow(
                        label = name,
                        checked = name in selectedCustom.value,
                        onCheckedChange = { checked ->
                            selectedCustom.value = if (checked) {
                                selectedCustom.value + name
                            } else {
                                selectedCustom.value - name
                            }
                            interaction()
                        }
                    )
                }
            }
            Text(
                text = stringResource(
                    Res.string.player_shaders_drop_hint, userShadersDir.absolutePath
                ),
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelMedium
            )
            Row {
                TextButton(onClick = {
                    val plan = buildShaderPlan(preset, selectedCustom.value.sorted(), dirs)
                    engine.applyShaders(plan)
                    status = when {
                        plan.missing.isNotEmpty() ->
                            ShaderStatus.Missing(plan.missing.joinToString())
                        plan.isEmpty -> ShaderStatus.Off
                        else -> ShaderStatus.Applied(plan.files.size)
                    }
                    interaction()
                }) {
                    Text(stringResource(Res.string.player_apply), color = PlayerAmber)
                }
                val statusText = when (val current = status) {
                    ShaderStatus.None -> ""
                    is ShaderStatus.Missing ->
                        stringResource(Res.string.player_shaders_missing, current.names)
                    ShaderStatus.Off -> stringResource(Res.string.player_shaders_off)
                    is ShaderStatus.Applied ->
                        stringResource(Res.string.player_shaders_applied, current.count)
                }
                if (statusText.isNotBlank()) {
                    Text(
                        text = statusText,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        }
    }
    @Composable
    fun SettingsSheet() {
        MaterialTheme(colorScheme = PlayerColorScheme) {
        var tab by remember { mutableIntStateOf(0) }
        Dialog(onDismissRequest = { activePanel = PlayerPanel.NONE }) {
            Column(
                modifier = Modifier
                    .background(Color(0xFF14161A), RoundedCornerShape(18.dp))
                    .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                    .padding(20.dp)
                    .widthIn(min = 440.dp, max = 820.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(Res.string.player_playback_settings_title),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    GlassIconButton(
                        icon = Icons.Filled.Close,
                        description = stringResource(Res.string.player_close),
                        onClick = { activePanel = PlayerPanel.NONE }
                    )
                }
                TabRow(selectedTabIndex = tab) {
                    listOf(
                        stringResource(Res.string.player_tab_general),
                        stringResource(Res.string.player_tab_video),
                        stringResource(Res.string.player_audio),
                        stringResource(Res.string.player_tab_filters)
                    ).forEachIndexed { index, label ->
                        Tab(
                            selected = tab == index,
                            onClick = { tab = index },
                            text = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                when (tab) {
                    0 -> Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.heightIn(max = 560.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = stringResource(Res.string.player_seek_step),
                            color = Color.White
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PlayerSettings.SEEK_INTERVAL_CHOICES.forEach { seconds ->
                                FilterChip(
                                    selected = seekInterval == seconds,
                                    onClick = {
                                        seekInterval = seconds
                                        PlayerSettings.seekIntervalSeconds = seconds
                                        interaction()
                                    },
                                    label = {
                                        Text(
                                            stringResource(
                                                Res.string.player_seconds_value, seconds
                                            )
                                        )
                                    }
                                )
                            }
                        }
                        Text(
                            text = stringResource(Res.string.player_sleep_timer),
                            color = Color.White
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SleepTimer.CHOICES.forEach { choice ->
                                FilterChip(
                                    selected = sleepTimer == choice,
                                    onClick = { sleepTimer = choice; interaction() },
                                    label = {
                                        Text(
                                            when (choice) {
                                                SleepTimer.Off ->
                                                    stringResource(Res.string.player_off)
                                                is SleepTimer.Minutes -> stringResource(
                                                    Res.string.player_minutes_value,
                                                    choice.minutes
                                                )
                                                SleepTimer.EndOfTrack -> stringResource(
                                                    Res.string.player_sleep_end_of_video
                                                )
                                            }
                                        )
                                    }
                                )
                            }
                        }
                        CustomSleepTimerRow()
                        ToggleRow(
                            label = stringResource(Res.string.player_background_playback),
                            checked = backgroundPlayback,
                            onCheckedChange = { value ->
                                onBackgroundPlaybackChange(value)
                                interaction()
                            }
                        )
                        ToggleRow(
                            label = stringResource(Res.string.player_auto_next),
                            checked = autoNext,
                            onCheckedChange = { value ->
                                autoNext = value
                                PlayerSettings.autoNext = value
                                interaction()
                            }
                        )
                        Text(
                            text = stringResource(Res.string.player_slider_settings),
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        SliderSettingsToggles()
                    }
                    1 -> Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.heightIn(max = 560.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = stringResource(
                                Res.string.player_decoder_status,
                                state.hwdec.ifBlank {
                                    stringResource(Res.string.player_starting)
                                },
                                "${state.videoWidth}x${state.videoHeight} ${state.videoCodec}"
                            ),
                            color = Color.White
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(Res.string.player_stats_overlay),
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { engine.toggleStats(); interaction() }) {
                                Text(stringResource(Res.string.player_toggle))
                            }
                        }
                        SubtitleAppearanceSection(
                            appearance = appearance,
                            onAppearance = { updated ->
                                appearance = updated
                                SubtitleAppearanceStore.save(updated)
                                engine.applyAppearance(updated)
                                interaction()
                            }
                        )
                    }
                    2 -> AudioTab()
                    3 -> FiltersTab()
                }
                Row {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { activePanel = PlayerPanel.NONE }) {
                        Text(stringResource(Res.string.player_close), color = Color.White)
                    }
                }
            }
        }
        }
    }

    @Composable
    fun PlayerFace() {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        var lastX = -1f
                        var lastY = -1f
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull() ?: continue
                            when (event.type) {
                                PointerEventType.Move -> {
                                    if (lastX >= 0 &&
                                        abs(change.position.x - lastX) +
                                        abs(change.position.y - lastY) >
                                        CONTROLS_MOVE_THRESHOLD_PX
                                    ) {
                                        latestInteraction()
                                    }
                                    lastX = change.position.x
                                    lastY = change.position.y
                                }
                                PointerEventType.Scroll -> {
                                    val delta = change.scrollDelta.y
                                    if (delta != 0f) {
                                        latestWheel(if (delta > 0) 1 else -1)
                                    }
                                }
                                else -> Unit
                            }
                        }
                    }
                }
        ) {
            // Centre tap layer, behind the controls: left-click
            // toggles the controls, double-click fullscreen. It sits
            // clear of the pill rows and side buttons so a click on a
            // control can never also toggle the chrome. (Where the
            // overlay's transparent pixels are click-through, the
            // canvas listener takes the same click instead.)
            Box(
                modifier = Modifier.fillMaxSize()
                    .padding(horizontal = 96.dp, vertical = 150.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { offset ->
                                latestVideoClick(offset.x.toInt(), offset.y.toInt(), 1)
                            },
                            onDoubleTap = { offset ->
                                latestVideoClick(offset.x.toInt(), offset.y.toInt(), 2)
                            }
                        )
                    }
            )
            val widthDp = maxWidth
            val narrow = widthDp < 950.dp
            val veryNarrow = widthDp < 720.dp
            val margin = if (veryNarrow) 12.dp else 20.dp

            if ((state.pausedForCache || state.seeking) && !state.ended) {
                CircularProgressIndicator(
                    modifier = Modifier.size(56.dp).align(Alignment.Center),
                    color = Color.White
                )
            }
            if (state.failed) {
                Text(
                    text = stringResource(Res.string.player_video_unplayable),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.align(Alignment.Center)
                        .background(GlassBackground, RoundedCornerShape(12.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                )
            }
            if (visibilityNowMs < volumeFlashUntilMs) {
                Text(
                    text = stringResource(Res.string.player_volume) + " $volumeUi%",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.align(Alignment.Center)
                        .offset(y = (-72).dp)
                        .background(GlassBackground, RoundedCornerShape(50))
                        .border(1.dp, GlassBorder, RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            snapshotMessage?.let { message ->
                Text(
                    text = if (message.isEmpty()) {
                        stringResource(Res.string.player_snapshot_failed)
                    } else {
                        stringResource(Res.string.player_snapshot_saved, message)
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 176.dp)
                        .background(GlassBackground, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            resumedNoticeMs?.let { resumedAt ->
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 176.dp)
                        .background(GlassBackground, RoundedCornerShape(50))
                        .border(1.dp, GlassBorder, RoundedCornerShape(50))
                        .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            Res.string.player_resumed_at,
                            Formatters.duration(resumedAt)
                        ),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                    TextButton(onClick = {
                        PlaybackPositions.clear(resumeIdentity(currentMrl))
                        engine.seekTo(0)
                        resumedNoticeMs = null
                        interaction()
                    }) {
                        Text(
                            stringResource(Res.string.player_restart),
                            color = PlayerAmber
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Filled.Close,
                        description = stringResource(Res.string.player_close),
                        onClick = { resumedNoticeMs = null }
                    )
                }
            }

            // Side-corner previous/next: always reachable, even when
            // the rest of the controls have hidden (dim until hover).
            if (playlist.size > 1) {
                SideTrackButton(
                    icon = Icons.Filled.ChevronLeft,
                    description = stringResource(Res.string.player_previous),
                    enabled = order.onPrevious(currentIndex) != null,
                    controlsVisible = controlsVisible,
                    modifier = Modifier.align(Alignment.CenterStart)
                        .padding(start = 10.dp),
                    onClick = { previousTrack() }
                )
                SideTrackButton(
                    icon = Icons.Filled.ChevronRight,
                    description = stringResource(Res.string.player_next),
                    enabled = order.onNextPeek(currentIndex) != null,
                    controlsVisible = controlsVisible,
                    modifier = Modifier.align(Alignment.CenterEnd)
                        .padding(end = 10.dp),
                    onClick = { nextTrack() }
                )
            }

            // The show-controls button remains when everything else is
            // hidden (old app), so the way back is always visible.
            if (!controlsVisible) {
                Box(
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .padding(end = margin, bottom = margin)
                        .size(44.dp)
                        .alpha(0.55f)
                        .background(GlassBackground, CircleShape)
                        .border(1.dp, GlassBorder, CircleShape)
                        .clickable { toggleControls() }
                        .semantics {
                            contentDescription = "Show player controls"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Visibility,
                        contentDescription = stringResource(Res.string.player_show_controls),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top row: identity left, labelled action pills right.
                    Row(
                        modifier = Modifier.align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = margin, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IdentityPill(
                            title = title,
                            state = state,
                            modifier = Modifier.weight(1f, fill = false)
                                .widthIn(max = 460.dp)
                        )
                        Spacer(Modifier.weight(1f))
                        if (!narrow) {
                            ClockPill(state = state)
                        }
                        if (!veryNarrow) {
                            GlassPillButton(
                                label = qualityLabel(state),
                                description = stringResource(Res.string.player_quality),
                                onClick = {
                                    activePanel = PlayerPanel.SETTINGS
                                    interaction()
                                }
                            )
                        }
                        GlassPillButton(
                            icon = Icons.Filled.Subtitles,
                            label = if (veryNarrow) {
                                null
                            } else {
                                stringResource(Res.string.player_audio_subtitles)
                            },
                            description = stringResource(Res.string.player_audio_subtitles),
                            onClick = {
                                activePanel = PlayerPanel.TRACKS
                                interaction()
                            }
                        )
                        if (playlist.size > 1 && !veryNarrow) {
                            GlassPillButton(
                                icon = Icons.Filled.SkipPrevious,
                                label = stringResource(Res.string.player_previous),
                                description = stringResource(Res.string.player_previous),
                                enabled = order.onPrevious(currentIndex) != null,
                                onClick = { previousTrack() }
                            )
                            GlassPillButton(
                                icon = Icons.Filled.SkipNext,
                                label = stringResource(Res.string.player_next),
                                description = stringResource(Res.string.player_next),
                                enabled = order.onNextPeek(currentIndex) != null,
                                onClick = { nextTrack() }
                            )
                        }
                    }

                    // Bottom: seek bar on its own line, then the
                    // three-zone row (volume | transport | playlist +
                    // toolbar), zones far apart, centre optically centred.
                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = margin, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SeekBarRow()
                        Box(modifier = Modifier.fillMaxWidth()) {
                            // Left zone: volume pill.
                            Row(
                                modifier = Modifier.align(Alignment.CenterStart)
                                    .background(GlassBackground, RoundedCornerShape(50))
                                    .border(1.dp, GlassBorder, RoundedCornerShape(50))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlayerAutoHideSlider(
                                    icon = if (state.muted || volumeUi == 0) {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = stringResource(Res.string.player_volume),
                                    value = volumeUi.toFloat(),
                                    valueRange = 0f..MAX_PLAYER_VOLUME.toFloat(),
                                    autoHide = controlPrefs.autoHideVolumeSlider,
                                    hideDelayMillis = controlPrefs.hideDelayMillis,
                                    onButtonClick = {
                                        engine.setMuted(!state.muted)
                                        interaction()
                                    },
                                    onValueChange = { value ->
                                        setVolume(value.roundToInt())
                                        interaction()
                                    }
                                )
                                Text(
                                    text = "$volumeUi%",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.width(42.dp)
                                )
                            }
                            // Centre zone: transport cluster.
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                TransportButton(
                                    label = "-${seekInterval}s",
                                    description = stringResource(
                                        Res.string.player_back_seconds, seekInterval
                                    ),
                                    size = 52.dp,
                                    onClick = { seekBy(-seekInterval * 1000L, feedback = false) }
                                )
                                Box(
                                    modifier = Modifier.size(68.dp)
                                        .background(GlassBackground, CircleShape)
                                        .border(1.dp, GlassBorder, CircleShape)
                                        .clickable { togglePlay() }
                                        .semantics {
                                            contentDescription = "Play or pause"
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when {
                                            state.ended -> Icons.Filled.Replay
                                            state.playing -> Icons.Filled.Pause
                                            else -> Icons.Filled.PlayArrow
                                        },
                                        contentDescription = stringResource(
                                            Res.string.player_play_pause
                                        ),
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                                TransportButton(
                                    label = "+${seekInterval}s",
                                    description = stringResource(
                                        Res.string.player_forward_seconds, seekInterval
                                    ),
                                    size = 52.dp,
                                    onClick = { seekBy(seekInterval * 1000L, feedback = false) }
                                )
                            }
                            // Right zone: playlist pill + icon toolbar pill.
                            Row(
                                modifier = Modifier.align(Alignment.CenterEnd),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlassPillButton(
                                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                                    label = if (narrow) {
                                        null
                                    } else {
                                        stringResource(Res.string.player_playlist)
                                    },
                                    description = stringResource(Res.string.player_playlist),
                                    onClick = {
                                        activePanel = PlayerPanel.QUEUE
                                        interaction()
                                    }
                                )
                                Row(
                                    modifier = Modifier
                                        .background(GlassBackground, RoundedCornerShape(50))
                                        .border(1.dp, GlassBorder, RoundedCornerShape(50))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GlassIconButton(
                                        icon = Icons.Filled.PictureInPictureAlt,
                                        description = stringResource(
                                            Res.string.player_background_playback
                                        ),
                                        active = backgroundPlayback,
                                        onClick = {
                                            onBackgroundPlaybackChange(!backgroundPlayback)
                                            interaction()
                                        }
                                    )
                                    GlassIconButton(
                                        icon = Icons.Filled.Speed,
                                        description = stringResource(Res.string.player_speed) +
                                            " " + stringResource(
                                                Res.string.player_rate_value, state.rate
                                            ),
                                        active = activeCard == PlayerCard.SPEED,
                                        onClick = {
                                            activeCard = if (activeCard == PlayerCard.SPEED) {
                                                PlayerCard.NONE
                                            } else {
                                                PlayerCard.SPEED
                                            }
                                            interaction()
                                        }
                                    )
                                    GlassIconButton(
                                        icon = Icons.Filled.AspectRatio,
                                        description = stringResource(Res.string.player_aspect) +
                                            " " + scalePreset.label,
                                        active = activeCard == PlayerCard.ASPECT,
                                        onClick = {
                                            activeCard = if (activeCard == PlayerCard.ASPECT) {
                                                PlayerCard.NONE
                                            } else {
                                                PlayerCard.ASPECT
                                            }
                                            interaction()
                                        }
                                    )
                                    if (!narrow) {
                                        GlassIconButton(
                                            icon = Icons.Filled.Brightness6,
                                            description = stringResource(
                                                Res.string.player_brightness
                                            ),
                                            active = activeCard == PlayerCard.BRIGHTNESS,
                                            onClick = {
                                                activeCard =
                                                    if (activeCard == PlayerCard.BRIGHTNESS) {
                                                        PlayerCard.NONE
                                                    } else {
                                                        PlayerCard.BRIGHTNESS
                                                    }
                                                interaction()
                                            }
                                        )
                                    }
                                    if (!veryNarrow) {
                                        GlassIconButton(
                                            icon = Icons.Filled.Shuffle,
                                            description = stringResource(Res.string.player_shuffle),
                                            active = shuffle,
                                            onClick = { shuffle = !shuffle; interaction() }
                                        )
                                        GlassIconButton(
                                            icon = if (repeatMode == RepeatMode.ONE) {
                                                Icons.Filled.RepeatOne
                                            } else {
                                                Icons.Filled.Repeat
                                            },
                                            description = stringResource(
                                                Res.string.player_repeat, repeatMode.name
                                            ),
                                            active = repeatMode != RepeatMode.OFF,
                                            onClick = {
                                                repeatMode = when (repeatMode) {
                                                    RepeatMode.OFF -> RepeatMode.ALL
                                                    RepeatMode.ALL -> RepeatMode.ONE
                                                    RepeatMode.ONE -> RepeatMode.OFF
                                                }
                                                interaction()
                                            }
                                        )
                                    }
                                    if (!narrow) {
                                        GlassIconButton(
                                            icon = Icons.Filled.Tune,
                                            description = stringResource(
                                                Res.string.player_slider_settings
                                            ),
                                            active = activeCard == PlayerCard.SLIDER_SETTINGS,
                                            onClick = {
                                                activeCard =
                                                    if (activeCard == PlayerCard.SLIDER_SETTINGS) {
                                                        PlayerCard.NONE
                                                    } else {
                                                        PlayerCard.SLIDER_SETTINGS
                                                    }
                                                interaction()
                                            }
                                        )
                                    }
                                    GlassIconButton(
                                        icon = Icons.Filled.Settings,
                                        description = stringResource(
                                            Res.string.player_playback_settings
                                        ),
                                        onClick = {
                                            activePanel = PlayerPanel.SETTINGS
                                            interaction()
                                        }
                                    )
                                    GlassIconButton(
                                        icon = Icons.Filled.VisibilityOff,
                                        description = stringResource(
                                            Res.string.player_hide_controls
                                        ),
                                        onClick = { toggleControls() }
                                    )
                                    fullscreen?.let { controller ->
                                        GlassIconButton(
                                            icon = if (controller.isFullscreen()) {
                                                Icons.Filled.FullscreenExit
                                            } else {
                                                Icons.Filled.Fullscreen
                                            },
                                            description = stringResource(
                                                Res.string.player_fullscreen
                                            ),
                                            onClick = {
                                                controller.toggle()
                                                interaction()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Anchored glass cards above the toolbar.
                    when (activeCard) {
                        PlayerCard.SPEED -> SpeedCard(
                            modifier = Modifier.align(Alignment.BottomEnd)
                                .padding(end = margin, bottom = 168.dp)
                        )
                        PlayerCard.ASPECT -> AspectCard(
                            modifier = Modifier.align(Alignment.BottomEnd)
                                .padding(end = margin, bottom = 168.dp)
                        )
                        PlayerCard.BRIGHTNESS -> BrightnessCard(
                            modifier = Modifier.align(Alignment.BottomEnd)
                                .padding(end = margin, bottom = 168.dp)
                        )
                        PlayerCard.SLIDER_SETTINGS -> SliderSettingsCard(
                            modifier = Modifier.align(Alignment.BottomEnd)
                                .padding(end = margin, bottom = 168.dp)
                        )
                        PlayerCard.SUBTITLE -> SubtitleCard(
                            modifier = Modifier.align(Alignment.CenterEnd)
                                .padding(end = margin)
                        )
                        PlayerCard.NONE -> Unit
                    }

                    // Drag-on-video subtitle positioning: the preview
                    // line sits where the subtitles will sit; dragging
                    // it vertically moves them, live.
                    if (activeCard == PlayerCard.SUBTITLE) {
                        SubtitleDragPreview()
                    }
                }
            }
        }
    }



    // The face, as a lambda the overlay window's ComposePanel renders.
    // rememberUpdatedState keeps it pointing at the latest composition,
    // so state and handlers are never the stale first-frame captures.
    val faceContent by rememberUpdatedState<@Composable () -> Unit> {
        CompositionLocalProvider(
            LocalDensity provides density,
            LocalFullscreenController provides fullscreen
        ) {
            MaterialTheme(colorScheme = PlayerColorScheme) {
                PlayerFace()
            }
        }
    }
    LaunchedEffect(Unit) {
        // The canvas needs an owner window and a showing peer before
        // the overlay can sync to it; retry briefly, then fall back to
        // the inline face rather than showing nothing.
        repeat(60) {
            if (overlay.attach { faceContent() }) {
                overlayAttached = true
                return@LaunchedEffect
            }
            delay(50L)
        }
        overlayFailed = true
    }
    // The overlay window is shaped to the control zones; keep the
    // shape matched to the face density and to what is actually
    // showing, so cards and centre messages are inside the window
    // while they are up and the bare-video centre is outside it the
    // rest of the time.
    val overlayCardsShowing = activeCard != PlayerCard.NONE
    val overlayCentreShowing = state.failed ||
        ((state.pausedForCache || state.seeking) && !state.ended) ||
        visibilityNowMs < volumeFlashUntilMs ||
        activeCard == PlayerCard.SUBTITLE
    LaunchedEffect(density.density, overlayCardsShowing, overlayCentreShowing) {
        overlay.setDensity(density.density)
        overlay.setExpandedZones(
            cards = overlayCardsShowing,
            centre = overlayCentreShowing
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp) {
                    if (event.key == Key.H) hKeyPressed = false
                    return@onPreviewKeyEvent false
                }
                if (event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }
                val action = playerKeyAction(
                    key = event.key,
                    ctrl = event.isCtrlPressed,
                    alt = event.isAltPressed,
                    shift = event.isShiftPressed
                ) ?: return@onPreviewKeyEvent false
                // H is repeat-guarded (old app): holding it must not
                // strobe the controls.
                if (action == PlayerKeyAction.TOGGLE_CONTROLS) {
                    if (hKeyPressed) return@onPreviewKeyEvent true
                    hKeyPressed = true
                }
                latestKeyHandler(action)
            }
    ) {
        SwingPanel(
            factory = { swingHost },
            modifier = Modifier.fillMaxSize().onSizeChanged { size ->
                stageWidthPx = size.width
                stageHeightPx = size.height
            }
        )

        // Fallback only: if the overlay window could not be created,
        // the same face renders inline (buried under the native
        // surface, but no worse than the shipped behaviour).
        if (overlayFailed && !overlayAttached) {
            MaterialTheme(colorScheme = PlayerColorScheme) {
                PlayerFace()
            }
        }

        if (activePanel == PlayerPanel.TRACKS) {
            TracksSheet()
        }
        if (activePanel == PlayerPanel.QUEUE) {
            QueueSheet()
        }
        if (activePanel == PlayerPanel.SETTINGS) {
            SettingsSheet()
        }
    }

}

private fun qualityLabel(state: MpvPlaybackState): String = when {
    state.videoHeight >= 2000 -> "4K"
    state.videoHeight >= 1000 -> "1080p"
    state.videoHeight >= 700 -> "720p"
    state.videoHeight > 0 -> "${state.videoHeight}p"
    else -> "—"
}

@Composable
private fun IdentityPill(
    title: String,
    state: MpvPlaybackState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(GlassBackground, RoundedCornerShape(20.dp))
            .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        if (title.isNotBlank()) {
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val meta = listOf(
            qualityLabel(state).takeIf { state.videoHeight > 0 },
            state.videoCodec.ifBlank { null },
            state.hwdec.ifBlank { null }
        ).filterNotNull().joinToString(" · ")
        if (meta.isNotBlank()) {
            Text(
                text = meta,
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ClockPill(state: MpvPlaybackState) {
    var clock by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val format = SimpleDateFormat("h:mm a")
        while (true) {
            clock = format.format(Date())
            delay(10_000)
        }
    }
    val endsAt = remember(state.positionMs, state.durationMs, state.rate) {
        val remainingMs = ((state.durationMs - state.positionMs) /
            state.rate.coerceAtLeast(0.1f)).toLong()
        if (state.durationMs > 0 && remainingMs > 0) {
            SimpleDateFormat("h:mm a")
                .format(Date(System.currentTimeMillis() + remainingMs))
        } else {
            ""
        }
    }
    if (clock.isBlank()) return
    Row(
        modifier = Modifier
            .background(GlassBackground, RoundedCornerShape(50))
            .border(1.dp, GlassBorder, RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = clock,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge
        )
        if (endsAt.isNotBlank()) {
            Box(
                modifier = Modifier.width(1.dp).height(16.dp)
                    .background(Color.White.copy(alpha = 0.3f))
            )
            Text(
                text = stringResource(Res.string.player_ends_at, endsAt),
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun GlassPillButton(
    label: String?,
    description: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .background(GlassBackground, RoundedCornerShape(50))
            .border(1.dp, GlassBorder, RoundedCornerShape(50))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        if (label != null) {
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit
) {
    TooltipIconButton(
        tooltip = description,
        onClick = onClick,
        modifier = modifier.size(42.dp)
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (active) PlayerAmber else Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun TransportButton(
    label: String,
    description: String,
    size: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier.size(size)
            .background(GlassBackground, CircleShape)
            .border(1.dp, GlassBorder, CircleShape)
            .clickable { onClick() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SideTrackButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    controlsVisible: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    Box(
        modifier = modifier.size(48.dp)
            .alpha(
                when {
                    !enabled -> 0.25f
                    controlsVisible || hovered -> 1f
                    else -> 0.45f
                }
            )
            .hoverable(interactionSource)
            .background(GlassBackground, CircleShape)
            .border(1.dp, GlassBorder, CircleShape)
            .clickable(enabled = enabled) { onClick() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(28.dp)
        )
    }
}

/** A selectable row in a glass sheet: amber tick marks the current value. */
@Composable
private fun TickRow(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) Color.White.copy(alpha = 0.10f) else Color.Transparent
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = PlayerAmber,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** The shader-apply outcome, rendered through resources at composition time. */
private sealed interface ShaderStatus {
    data object None : ShaderStatus
    data class Missing(val names: String) : ShaderStatus
    data object Off : ShaderStatus
    data class Applied(val count: Int) : ShaderStatus
}

/** One named subtitle colour choice; [argb] is what gets persisted. */
private data class SubtitleColorChoice(val argb: Int, val color: Color)

@Composable
private fun SubtitleAppearanceSection(
    appearance: SubtitleAppearance,
    onAppearance: (SubtitleAppearance) -> Unit
) {
    // Every change goes through onAppearance, which persists it and
    // applies it to the running libmpv player immediately.
    fun custom(updated: SubtitleAppearance) =
        onAppearance(updated.copy(useSystemDefaults = false))

    Text(
        text = stringResource(Res.string.player_subtitle_appearance),
        color = Color.White,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold
    )
    ToggleRow(
        label = stringResource(Res.string.player_use_defaults),
        checked = appearance.useSystemDefaults,
        onCheckedChange = { onAppearance(appearance.copy(useSystemDefaults = it)) }
    )
    Text(
        text = stringResource(
            Res.string.player_text_size, (appearance.textScale * 100).toInt()
        ),
        color = Color.White
    )
    Slider(
        value = appearance.textScale,
        onValueChange = { onAppearance(appearance.copy(textScale = it)) },
        valueRange = 0.5f..2.5f
    )
    Text(
        text = stringResource(Res.string.player_position),
        color = Color.White
    )
    Slider(
        value = appearance.verticalPosition,
        onValueChange = { onAppearance(appearance.copy(verticalPosition = it)) },
        valueRange = 0.08f..0.92f
    )
    Text(
        text = stringResource(Res.string.subtitle_font),
        color = Color.White
    )
    val fontLibrary = remember(appearance.fontFamily) {
        val installed = runCatching {
            GraphicsEnvironment.getLocalGraphicsEnvironment()
                .availableFontFamilyNames.toList()
        }.getOrDefault(emptyList())
        resolveSubtitleFontLibrary(installed, appearance.fontFamily)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        fontLibrary.chunked(3).forEach { chunk ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                chunk.forEach { family ->
                    FilterChip(
                        selected = appearance.fontFamily == family,
                        onClick = { custom(appearance.copy(fontFamily = family)) },
                        label = { Text(family) }
                    )
                }
            }
        }
    }
    SubtitleColorRow(
        label = stringResource(Res.string.subtitle_text_color),
        selectedArgb = appearance.textColor,
        onSelect = { custom(appearance.copy(textColor = it)) }
    )
    Text(
        text = stringResource(
            Res.string.subtitle_text_opacity, (appearance.textOpacity * 100).toInt()
        ),
        color = Color.White
    )
    Slider(
        value = appearance.textOpacity,
        onValueChange = { custom(appearance.copy(textOpacity = it)) },
        valueRange = 0f..1f
    )
    SubtitleColorRow(
        label = stringResource(Res.string.subtitle_background_color),
        selectedArgb = appearance.backgroundColor,
        onSelect = { custom(appearance.copy(backgroundColor = it)) }
    )
    Text(
        text = stringResource(
            Res.string.player_background_opacity,
            (appearance.backgroundOpacity * 100).toInt()
        ),
        color = Color.White
    )
    Slider(
        value = appearance.backgroundOpacity,
        onValueChange = { custom(appearance.copy(backgroundOpacity = it)) },
        valueRange = 0f..1f
    )
    SubtitleColorRow(
        label = stringResource(Res.string.player_window_color),
        selectedArgb = appearance.windowColor,
        onSelect = { custom(appearance.copy(windowColor = it)) }
    )
    Text(
        text = stringResource(
            Res.string.player_window_opacity,
            (appearance.windowOpacity * 100).toInt()
        ),
        color = Color.White
    )
    Slider(
        value = appearance.windowOpacity,
        onValueChange = { custom(appearance.copy(windowOpacity = it)) },
        valueRange = 0f..1f
    )
    Text(
        text = stringResource(Res.string.subtitle_edge),
        color = Color.White
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            EDGE_NONE to Res.string.subtitle_edge_none,
            EDGE_OUTLINE to Res.string.subtitle_edge_outline,
            EDGE_SHADOW to Res.string.subtitle_edge_shadow,
            EDGE_RAISED to Res.string.subtitle_edge_raised,
            EDGE_DEPRESSED to Res.string.subtitle_edge_depressed
        ).forEach { (edge, label) ->
            FilterChip(
                selected = appearance.edgeType == edge,
                onClick = { custom(appearance.copy(edgeType = edge)) },
                label = { Text(stringResource(label)) }
            )
        }
    }
    SubtitleColorRow(
        label = stringResource(Res.string.subtitle_outline_color),
        selectedArgb = appearance.edgeColor,
        onSelect = { custom(appearance.copy(edgeColor = it)) }
    )
    Text(
        text = stringResource(
            Res.string.subtitle_outline_opacity,
            (appearance.edgeOpacity * 100).toInt()
        ),
        color = Color.White
    )
    Slider(
        value = appearance.edgeOpacity,
        onValueChange = { custom(appearance.copy(edgeOpacity = it)) },
        valueRange = 0f..1f
    )
    Text(
        text = stringResource(Res.string.subtitle_ass_note),
        color = Color.White.copy(alpha = 0.6f),
        style = MaterialTheme.typography.labelMedium
    )
    TextButton(onClick = { onAppearance(SubtitleAppearance()) }) {
        Text(stringResource(Res.string.subtitle_reset), color = PlayerAmber)
    }
}

@Composable
private fun SubtitleColorRow(
    label: String,
    selectedArgb: Int,
    onSelect: (Int) -> Unit
) {
    val choices = listOf(
        SubtitleColorChoice(0xFFFFFFFF.toInt(), Color.White) to Res.string.subtitle_color_white,
        SubtitleColorChoice(0xFFFFFF00.toInt(), Color.Yellow) to Res.string.subtitle_color_yellow,
        SubtitleColorChoice(0xFF00FFFF.toInt(), Color.Cyan) to Res.string.subtitle_color_cyan,
        SubtitleColorChoice(0xFF00FF00.toInt(), Color.Green) to Res.string.subtitle_color_lime,
        SubtitleColorChoice(0xFFFFA500.toInt(), Color(0xFFFFA500)) to Res.string.subtitle_color_orange,
        SubtitleColorChoice(0xFFFFC0CB.toInt(), Color(0xFFFFC0CB)) to Res.string.subtitle_color_pink,
        SubtitleColorChoice(0xFFFF0000.toInt(), Color.Red) to Res.string.subtitle_color_red,
        SubtitleColorChoice(0xFF0000FF.toInt(), Color.Blue) to Res.string.subtitle_color_blue,
        SubtitleColorChoice(0xFF000000.toInt(), Color.Black) to Res.string.subtitle_color_black
    )
    Text(text = label, color = Color.White)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { (choice, name) ->
            val nameText = stringResource(name)
            Box(
                modifier = Modifier.size(28.dp)
                    .background(choice.color, CircleShape)
                    .border(1.dp, GlassBorder, CircleShape)
                    .clickable { onSelect(choice.argb) }
                    .semantics { contentDescription = nameText },
                contentAlignment = Alignment.Center
            ) {
                if (selectedArgb == choice.argb) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = if (choice.argb == 0xFFFFFFFF.toInt() ||
                            choice.argb == 0xFFFFFF00.toInt() ||
                            choice.argb == 0xFFFFC0CB.toInt()
                        ) {
                            Color.Black
                        } else {
                            Color.White
                        },
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
