package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.drdisagree.teledrive.desktop.resources.Res
import com.drdisagree.teledrive.desktop.resources.player_choose_subtitle
import com.drdisagree.teledrive.desktop.resources.player_apply
import com.drdisagree.teledrive.desktop.resources.player_aspect_fill
import com.drdisagree.teledrive.desktop.resources.player_aspect_fit
import com.drdisagree.teledrive.desktop.resources.player_aspect_stretch
import com.drdisagree.teledrive.desktop.resources.player_audio
import com.drdisagree.teledrive.desktop.resources.player_audio_subtitles
import com.drdisagree.teledrive.desktop.resources.player_audio_sync
import com.drdisagree.teledrive.desktop.resources.player_back_seconds
import com.drdisagree.teledrive.desktop.resources.player_background_opacity
import com.drdisagree.teledrive.desktop.resources.player_background_playback
import com.drdisagree.teledrive.desktop.resources.player_brightness
import com.drdisagree.teledrive.desktop.resources.player_brightness_value
import com.drdisagree.teledrive.desktop.resources.player_close
import com.drdisagree.teledrive.desktop.resources.player_custom_shaders
import com.drdisagree.teledrive.desktop.resources.player_decoder_status
import com.drdisagree.teledrive.desktop.resources.player_ends_at
import com.drdisagree.teledrive.desktop.resources.player_forward_seconds
import com.drdisagree.teledrive.desktop.resources.player_fullscreen
import com.drdisagree.teledrive.desktop.resources.player_minutes_value
import com.drdisagree.teledrive.desktop.resources.player_no_audio_tracks
import com.drdisagree.teledrive.desktop.resources.player_off
import com.drdisagree.teledrive.desktop.resources.player_play_pause
import com.drdisagree.teledrive.desktop.resources.player_playback_settings
import com.drdisagree.teledrive.desktop.resources.player_playback_settings_title
import com.drdisagree.teledrive.desktop.resources.player_position
import com.drdisagree.teledrive.desktop.resources.player_rate_value
import com.drdisagree.teledrive.desktop.resources.player_repeat
import com.drdisagree.teledrive.desktop.resources.player_seconds_value
import com.drdisagree.teledrive.desktop.resources.player_seek_step
import com.drdisagree.teledrive.desktop.resources.player_shader_needs_headroom
import com.drdisagree.teledrive.desktop.resources.player_shaders_applied
import com.drdisagree.teledrive.desktop.resources.player_shaders_drop_hint
import com.drdisagree.teledrive.desktop.resources.player_shaders_missing
import com.drdisagree.teledrive.desktop.resources.player_shaders_off
import com.drdisagree.teledrive.desktop.resources.player_shuffle
import com.drdisagree.teledrive.desktop.resources.player_restart
import com.drdisagree.teledrive.desktop.resources.player_resumed_at
import com.drdisagree.teledrive.desktop.resources.player_sleep_end_of_video
import com.drdisagree.teledrive.desktop.resources.player_sleep_timer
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
import com.drdisagree.teledrive.desktop.resources.player_controls_auto_hide
import com.drdisagree.teledrive.desktop.resources.player_controls_auto_hide_never
import com.drdisagree.teledrive.desktop.resources.player_queue
import com.drdisagree.teledrive.desktop.resources.player_queue_count
import com.drdisagree.teledrive.desktop.resources.player_queue_empty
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
import com.drdisagree.teledrive.desktop.resources.player_volume
import com.drdisagree.teledrive.desktop.resources.player_volume_hint
import com.drdisagree.teledrive.desktop.resources.player_volume_leveling
import com.drdisagree.teledrive.desktop.resources.player_zoom_suffix
import com.drdisagree.teledrive.desktop.resources.player_mirror
import com.drdisagree.teledrive.desktop.resources.player_rotate_90
import com.drdisagree.teledrive.desktop.resources.player_save_snapshot
import com.drdisagree.teledrive.desktop.resources.player_snapshot_failed
import com.drdisagree.teledrive.desktop.resources.player_snapshot_saved
import com.drdisagree.teledrive.desktop.resources.player_zoom_value
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.drdisagree.teledrive.desktop.media.MpvSeekThumbnailGrabber
import com.drdisagree.teledrive.desktop.media.SeekThumbnailWorker
import com.drdisagree.teledrive.desktop.media.player.mpv.HeavyShaderGate
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvChapter
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvEngine
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvTrack
import com.drdisagree.teledrive.desktop.media.player.mpv.PlaybackOrder
import com.drdisagree.teledrive.desktop.media.player.mpv.RepeatMode
import com.drdisagree.teledrive.desktop.media.player.mpv.ShaderPreset
import com.drdisagree.teledrive.desktop.media.player.mpv.buildShaderPlan
import com.drdisagree.teledrive.desktop.media.player.mpv.listCustomShaders
import com.drdisagree.teledrive.desktop.ui.LocalFullscreenController
import com.drdisagree.teledrive.presentation.common.Formatters
import java.awt.BorderLayout
import java.awt.Canvas
import java.awt.image.BufferedImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import javax.swing.JFileChooser
import javax.swing.JPanel
import javax.swing.SwingUtilities
import kotlinx.coroutines.delay
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

private enum class PlayerPanel { NONE, TRACKS, SETTINGS, QUEUE }
private enum class AspectMode(val label: String) { FIT("Fit"), FILL("Fill"), STRETCH("Stretch"), RATIO_16_9("16:9"), RATIO_4_3("4:3") }

/**
 * The Phase 5 video player face (CloudStream form, TeleDrive features):
 * glass top bar (title, clock, ENDS AT, quality) and bottom bar over the
 * libmpv GPU surface, with the six features CloudStream lacks — Shuffle,
 * Repeat all, Repeat one (distinct visible states), Background playback,
 * seek-interval setting, manual brightness — plus subtitle appearance,
 * the 4-tab Playback Settings (General / Video / Audio / Custom Filters)
 * and the Anime4K/FSR/custom-GLSL shader surface.
 *
 * Instant-controls rule (Part 1): every slider writes to the engine in
 * its onValueChange — volume, seek, speed, brightness act the moment
 * they are moved. While paused, the seek drag's target time is shown
 * live (the P3 correction).
 */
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
    resumeKey: String = ""
) {
    val lib = MpvPlayback.library() ?: return
    val engine = remember { MpvEngine(lib) }
    val state by engine.state.collectAsState()
    val canvas = remember { Canvas().apply { background = java.awt.Color.BLACK } }
    val swingHost = remember { JPanel(BorderLayout()).apply { add(canvas, BorderLayout.CENTER) } }

    var currentIndex by remember(playlist) { mutableIntStateOf(startIndex.coerceIn(0, playlist.lastIndex.coerceAtLeast(0))) }
    val order = remember(playlist.size) { PlaybackOrder(playlist.size) }
    var shuffle by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableStateOf(RepeatMode.OFF) }
    var scrubMs by remember { mutableStateOf<Long?>(null) }
    // Remembered across sessions (parity item 44): start where the last
    // session left the volume, and keep the engine's own report from
    // overriding that choice before it is applied.
    var volumeUi by remember { mutableIntStateOf(PlayerSettings.videoVolume) }
    var volumeTouched by remember { mutableStateOf(true) }
    var controlsAutoHideSeconds by remember {
        mutableIntStateOf(PlayerSettings.controlsAutoHideSeconds)
    }
    var brightnessUi by remember { mutableIntStateOf(50) }
    var aspectMode by remember { mutableStateOf(AspectMode.FIT) }
    var videoRotate by remember { mutableIntStateOf(0) }
    var videoMirror by remember { mutableStateOf(false) }
    var snapshotMessage by remember { mutableStateOf<String?>(null) }
    var zoom by remember { mutableStateOf(1.0) }
    var surfaceAspect by remember { mutableStateOf(16.0 / 9.0) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var activePanel by remember { mutableStateOf(PlayerPanel.NONE) }
    var showSpeed by remember { mutableStateOf(false) }
    var showAspect by remember { mutableStateOf(false) }
    var showBrightness by remember { mutableStateOf(false) }
    var seekInterval by remember { mutableIntStateOf(PlayerSettings.seekIntervalSeconds) }
    var sleepTimer by remember { mutableStateOf<SleepTimer>(SleepTimer.Off) }
    var sleepDeadlineMs by remember { mutableLongStateOf(0L) }
    var resumedNoticeMs by remember { mutableStateOf<Long?>(null) }
    var resumeAppliedFor by remember { mutableStateOf<String?>(null) }
    // Reclaim a background video of this same file (parity 141): its
    // live position wins over the saved resume position.
    val reclaimedPositionMs = remember(mrl) { VideoBackgroundSession.claim(mrl) }
    var languagesAppliedFor by remember { mutableStateOf<String?>(null) }
    var appearance by remember { mutableStateOf(SubtitleAppearanceStore.load()) }
    val focusRequester = remember { FocusRequester() }
    val fullscreen = LocalFullscreenController.current

    val currentMrl = playlist.getOrElse(currentIndex) { mrl }

    // Seek-preview thumbnails (§6.3/§6.5): only a real local file
    // gets frame grabs — a streamed MRL would make the worker's
    // second mpv instance fight the single-stream server for the
    // same bytes, so streamed playback shows time/chapter only.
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
    var seekBarWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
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
            // Background playback (parity 141): leaving with the
            // toggle on hands the video to the background session,
            // which keeps it playing; otherwise the pipeline ends.
            if (latestBackground && !leaving.ended && !leaving.failed &&
                leaving.positionMs > 0
            ) {
                VideoBackgroundSession.park(
                    ParkedVideo(
                        title = title,
                        playlist = playlist,
                        index = latestIndex,
                        positionMs = leaving.positionMs,
                        volume = volumeUi,
                        rate = leaving.rate,
                        resumeKey = resumeIdentity(leavingMrl),
                        sleepTimer = latestSleep,
                        sleepDeadlineMs = latestSleepDeadline
                    )
                )
            }
            engine.destroy()
            ScreenAwake.keepAwake(false)
        }
    }
    // Media keys reach this player while it is on screen (parity 156).
    DisposableEffect(engine) {
        val unregister = MediaKeyHub.register(
            engine,
            MediaKeyHub.Handlers(
                onPlayPause = {
                    engine.setPaused(latestState.playing)
                },
                onNext = {
                    if (latestIndex < playlist.lastIndex) currentIndex = latestIndex + 1
                },
                onPrevious = {
                    if (latestIndex > 0) currentIndex = latestIndex - 1
                },
                onStop = { engine.setPaused(true) }
            )
        )
        onDispose { unregister() }
    }
    // Persist the position as it moves (parity 145), throttled.
    var lastSavedPositionMs by remember { mutableLongStateOf(-1L) }
    LaunchedEffect(state.positionMs, currentMrl) {
        if (state.positionMs > 0 &&
            kotlin.math.abs(state.positionMs - lastSavedPositionMs) >= 5_000L
        ) {
            lastSavedPositionMs = state.positionMs
            PlaybackPositions.save(
                resumeIdentity(currentMrl),
                state.positionMs,
                state.durationMs
            )
        }
    }
    // Resume on open (parity 145): reclaim position first, then the
    // saved one; the restart offer rides along.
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
    LaunchedEffect(Unit) {
        engine.start(canvas)
        focusRequester.requestFocus()
    }
    LaunchedEffect(currentMrl) {
        clearSeekPreview(cancelWork = true)
        engine.load(currentMrl)
        // Rotation/mirror are the viewer's choice for this sitting;
        // re-assert them per file so a load never silently drops them.
        engine.setVideoRotate(videoRotate)
        engine.setVideoMirror(videoMirror)
        engine.setVolume(volumeUi)
        engine.applyAppearance(appearance)
        languagesAppliedFor = null
    }
    // Preferred track languages, applied once per file when tracks exist —
    // the same discipline as the VLC player.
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
    LaunchedEffect(state.volume) {
        if (!volumeTouched) volumeUi = state.volume
    }
    LaunchedEffect(shuffle) { order.shuffle = shuffle }
    LaunchedEffect(repeatMode, sleepTimer) {
        order.repeatMode = repeatMode
        engine.setLoopFile(
            repeatMode == RepeatMode.ONE && sleepTimer != SleepTimer.EndOfTrack
        )
    }
    val latestSleepTimer by rememberUpdatedState(sleepTimer)
    DisposableEffect(engine) {
        engine.onEnded = {
            when {
                latestSleepTimer == SleepTimer.EndOfTrack -> {
                    sleepTimer = SleepTimer.Off
                    engine.setPaused(true)
                }
                repeatMode != RepeatMode.ONE ->
                    order.onEnded(currentIndex)?.let { next -> currentIndex = next }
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
    LaunchedEffect(state.playing, interactionTick, controlsAutoHideSeconds) {
        controlsVisible = true
        onControlsVisibilityChange(true)
        if (!state.playing || controlsAutoHideSeconds <= 0) return@LaunchedEffect
        delay(controlsAutoHideSeconds * 1_000L)
        controlsVisible = false
        onControlsVisibilityChange(false)
    }

    val togglePlay = {
        interactionTick++
        if (state.ended) {
            engine.seekTo(0)
            engine.setPaused(false)
        } else {
            engine.setPaused(state.playing)
        }
    }

    fun saveSnapshot() {
        interactionTick++
        val target = SnapshotPath.next(title)
        engine.saveSnapshot(target.absolutePath) { saved ->
            SwingUtilities.invokeLater {
                snapshotMessage = if (saved) target.absolutePath else ""
            }
        }
    }
    LaunchedEffect(snapshotMessage) {
        if (snapshotMessage != null) {
            delay(3_500)
            snapshotMessage = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Spacebar, Key.K -> { togglePlay(); true }
                    Key.DirectionRight -> { engine.seekBy(5_000); interactionTick++; true }
                    Key.DirectionLeft -> { engine.seekBy(-5_000); interactionTick++; true }
                    Key.DirectionUp -> {
                        val next = (volumeUi + 5).coerceAtMost(150)
                        volumeUi = next; volumeTouched = true; engine.setVolume(next)
                        PlayerSettings.videoVolume = next; true
                    }
                    Key.DirectionDown -> {
                        val next = (volumeUi - 5).coerceAtLeast(0)
                        volumeUi = next; volumeTouched = true; engine.setVolume(next)
                        PlayerSettings.videoVolume = next; true
                    }
                    Key.J -> { engine.seekBy(-seekInterval * 1000L); interactionTick++; true }
                    Key.L -> { engine.seekBy(seekInterval * 1000L); interactionTick++; true }
                    Key.M -> { engine.setMuted(!state.muted); true }
                    Key.F -> { fullscreen?.toggle(); true }
                    Key.Plus, Key.Equals, Key.NumPadAdd -> {
                        val next = (volumeUi + 5).coerceAtMost(150)
                        volumeUi = next; volumeTouched = true; engine.setVolume(next)
                        PlayerSettings.videoVolume = next; interactionTick++; true
                    }
                    Key.Minus, Key.NumPadSubtract -> {
                        val next = (volumeUi - 5).coerceAtLeast(0)
                        volumeUi = next; volumeTouched = true; engine.setVolume(next)
                        PlayerSettings.videoVolume = next; interactionTick++; true
                    }
                    Key.LeftBracket -> {
                        engine.setRate((state.rate / 1.1f).coerceAtLeast(0.25f))
                        interactionTick++; true
                    }
                    Key.RightBracket -> {
                        engine.setRate((state.rate * 1.1f).coerceAtMost(3f))
                        interactionTick++; true
                    }
                    Key.MediaPlayPause -> { togglePlay(); true }
                    Key.MediaNext -> {
                        if (currentIndex < playlist.lastIndex) currentIndex++
                        true
                    }
                    Key.MediaPrevious -> {
                        if (currentIndex > 0) currentIndex--
                        true
                    }
                    Key.MediaStop -> { engine.setPaused(true); true }
                    Key.R -> {
                        videoRotate = (videoRotate +
                            if (event.isShiftPressed) 270 else 90) % 360
                        engine.setVideoRotate(videoRotate)
                        interactionTick++
                        true
                    }
                    Key.H -> {
                        videoMirror = !videoMirror
                        engine.setVideoMirror(videoMirror)
                        interactionTick++
                        true
                    }
                    else -> false
                }
            }
            .pointerInput(Unit) {
                var lastX = -1f
                var lastY = -1f
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        when (event.type) {
                            PointerEventType.Press -> interactionTick++
                            PointerEventType.Move -> {
                                if (lastX >= 0 && kotlin.math.abs(change.position.x - lastX) +
                                    kotlin.math.abs(change.position.y - lastY) > 4f
                                ) interactionTick++
                                lastX = change.position.x
                                lastY = change.position.y
                            }
                            else -> Unit
                        }
                    }
                }
            }
    ) {
        SwingPanel(
            factory = { swingHost },
            modifier = Modifier.fillMaxSize().onSizeChanged { size ->
                if (size.height > 0) surfaceAspect = size.width.toDouble() / size.height
            }
        )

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
                modifier = Modifier.align(Alignment.Center).padding(24.dp)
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
                    .padding(bottom = 96.dp)
                    .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        resumedNoticeMs?.let { resumedAt ->
            Row(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp)
                    .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp),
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
                }) {
                    Text(stringResource(Res.string.player_restart), color = Color.White)
                }
                IconButton(onClick = { resumedNoticeMs = null }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(Res.string.player_close),
                        tint = Color.White
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            PlayerTopBar(
                title = title,
                state = state,
                onTracks = { activePanel = PlayerPanel.TRACKS },
                onSettings = { activePanel = PlayerPanel.SETTINGS }
            )
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = Formatters.duration(scrubMs ?: state.positionMs),
                        style = MaterialTheme.typography.labelMedium, color = Color.White
                    )
                    Box(
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                            .onSizeChanged { seekBarWidthPx = it.width }
                            .pointerInput(state.durationMs, seekThumbnailWorker, activeSeekPreviewFile) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull() ?: continue
                                        when (event.type) {
                                            PointerEventType.Move -> {
                                                val duration = state.durationMs
                                                if (duration > 0L && size.width > 0) {
                                                    val insetPx = with(density) { 20.dp.toPx() }
                                                    val usablePx = (size.width - insetPx * 2).coerceAtLeast(1f)
                                                    val fraction = ((change.position.x - insetPx) / usablePx)
                                                        .coerceIn(0f, 1f)
                                                    val target = (fraction * duration).toLong()
                                                    hoverSeekMs = target
                                                    requestSeekPreview(target)
                                                }
                                            }
                                            PointerEventType.Exit -> {
                                                if (scrubMs == null) clearSeekPreview(cancelWork = true)
                                            }
                                            else -> Unit
                                        }
                                    }
                                }
                            }
                    ) {
                        Slider(
                            value = (scrubMs ?: state.positionMs).toFloat(),
                            onValueChange = { value ->
                                interactionTick++
                                scrubMs = value.toLong()
                                requestSeekPreview(value.toLong())
                                // Instant seek: the engine seeks as the hand
                                // moves, and the label above already shows the
                                // target — including while paused (P3).
                                engine.seekTo(value.toLong())
                            },
                            onValueChangeFinished = {
                                scrubMs = null
                                // §6.3: preview work is cancelled on seek end.
                                clearSeekPreview(cancelWork = true)
                            },
                            valueRange = 0f..state.durationMs.coerceAtLeast(1).toFloat(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (state.durationMs > 0L && seekBarWidthPx > 0) {
                            val insetPx = with(density) { 20.dp.toPx() }
                            val usablePx = (seekBarWidthPx - insetPx * 2).coerceAtLeast(1f)
                            state.chapters.forEach { chapter ->
                                if (chapter.timeMs in 1 until state.durationMs) {
                                    val fraction = chapter.timeMs.toFloat() / state.durationMs.toFloat()
                                    val tickX = insetPx + fraction * usablePx - 1f
                                    Box(
                                        modifier = Modifier.align(Alignment.CenterStart)
                                            .offset(x = with(density) { tickX.toDp() })
                                            .width(2.dp).height(18.dp)
                                            .background(Color.White.copy(alpha = 0.65f))
                                    )
                                }
                            }
                        }
                        val previewTarget = seekPreviewTargetMs
                        if (previewTarget != null && state.durationMs > 0L && seekBarWidthPx > 0) {
                            val insetPx = with(density) { 20.dp.toPx() }
                            val usablePx = (seekBarWidthPx - insetPx * 2).coerceAtLeast(1f)
                            val fraction = (previewTarget.toFloat() / state.durationMs.toFloat())
                                .coerceIn(0f, 1f)
                            val bubbleWidthPx = with(density) { 176.dp.toPx() }
                            val pointPx = insetPx + fraction * usablePx
                            val bubbleXPx = (pointPx - bubbleWidthPx / 2f)
                                .coerceIn(0f, (seekBarWidthPx - bubbleWidthPx).coerceAtLeast(0f))
                            val chapter = state.chapters.lastOrNull { it.timeMs <= previewTarget }
                            Column(
                                modifier = Modifier.width(176.dp)
                                    .offset(
                                        x = with(density) { bubbleXPx.toDp() },
                                        y = if (seekPreviewBitmap != null) (-168).dp else (-64).dp
                                    )
                                    .background(Color.Black.copy(alpha = 0.84f), RoundedCornerShape(8.dp))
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
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = Formatters.duration(state.durationMs),
                        style = MaterialTheme.typography.labelMedium, color = Color.White
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_volume),
                        onClick = { engine.setMuted(!state.muted) }) {
                        Icon(
                            imageVector = if (state.muted || volumeUi == 0) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = stringResource(Res.string.player_volume),
                            tint = Color.White
                        )
                    }
                    Slider(
                        value = volumeUi.toFloat(),
                        onValueChange = { value ->
                            volumeUi = value.toInt()
                            volumeTouched = true
                            engine.setVolume(value.toInt())
                        },
                        onValueChangeFinished = { PlayerSettings.videoVolume = volumeUi },
                        valueRange = 0f..150f,
                        modifier = Modifier.width(110.dp)
                    )
                    Text(
                        text = "$volumeUi%",
                        style = MaterialTheme.typography.labelMedium, color = Color.White,
                        modifier = Modifier.width(40.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_back_seconds, seekInterval),
                        onClick = { engine.seekBy(-seekInterval * 1000L); interactionTick++ }) {
                        Icon(Icons.Filled.Replay10, contentDescription = stringResource(Res.string.player_back_seconds, seekInterval), tint = Color.White)
                    }
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_play_pause),
                        onClick = togglePlay) {
                        Icon(
                            imageVector = when {
                                state.ended -> Icons.Filled.Replay
                                state.playing -> Icons.Filled.Pause
                                else -> Icons.Filled.PlayArrow
                            },
                            contentDescription = stringResource(Res.string.player_play_pause),
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_forward_seconds, seekInterval),
                        onClick = { engine.seekBy(seekInterval * 1000L); interactionTick++ }) {
                        Icon(Icons.Filled.Forward10, contentDescription = stringResource(Res.string.player_forward_seconds, seekInterval), tint = Color.White)
                    }
                    Spacer(Modifier.weight(1f))
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_shuffle),
                        onClick = { shuffle = !shuffle; interactionTick++ }) {
                        Icon(
                            Icons.Filled.Shuffle, contentDescription = stringResource(Res.string.player_shuffle),
                            tint = if (shuffle) MaterialTheme.colorScheme.primary else Color.White
                        )
                    }
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_repeat, repeatMode),
                        onClick = {
                        repeatMode = when (repeatMode) {
                            RepeatMode.OFF -> RepeatMode.ALL
                            RepeatMode.ALL -> RepeatMode.ONE
                            RepeatMode.ONE -> RepeatMode.OFF
                        }
                        interactionTick++
                    }) {
                        Icon(
                            imageVector = if (repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            contentDescription = stringResource(Res.string.player_repeat, repeatMode),
                            tint = if (repeatMode == RepeatMode.OFF) Color.White else MaterialTheme.colorScheme.primary
                        )
                    }
                    Box {
                        TextButton(onClick = { showSpeed = true; interactionTick++ }) {
                            Text(stringResource(Res.string.player_rate_value, state.rate), color = Color.White)
                        }
                        DropdownMenu(expanded = showSpeed, onDismissRequest = { showSpeed = false }) {
                            listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f).forEach { value ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.player_rate_value, value)) },
                                    onClick = { showSpeed = false; engine.setRate(value) }
                                )
                            }
                        }
                    }
                    Box {
                        TextButton(onClick = { showAspect = true; interactionTick++ }) {
                            Text(aspectModeText(aspectMode), color = Color.White)
                        }
                        DropdownMenu(expanded = showAspect, onDismissRequest = { showAspect = false }) {
                            AspectMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(aspectModeText(mode)) },
                                    onClick = {
                                        showAspect = false
                                        aspectMode = mode
                                        applyAspect(engine, mode, zoom, surfaceAspect)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.player_zoom_value, zoom)) },
                                onClick = { }
                            )
                            listOf(1.0, 1.25, 1.5, 2.0, 3.0).forEach { value ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.player_zoom_suffix, value)) },
                                    onClick = {
                                        showAspect = false
                                        zoom = value
                                        applyAspect(engine, aspectMode, zoom, surfaceAspect)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(Res.string.player_rotate_90) +
                                            if (videoRotate != 0) " ($videoRotate°)" else ""
                                    )
                                },
                                onClick = {
                                    videoRotate = (videoRotate + 90) % 360
                                    engine.setVideoRotate(videoRotate)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(Res.string.player_mirror) +
                                            if (videoMirror) " ✓" else ""
                                    )
                                },
                                onClick = {
                                    videoMirror = !videoMirror
                                    engine.setVideoMirror(videoMirror)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(Res.string.player_save_snapshot))
                                },
                                onClick = {
                                    showAspect = false
                                    saveSnapshot()
                                }
                            )
                        }
                    }
                    Box {
                        TextButton(onClick = { showBrightness = true; interactionTick++ }) {
                            Text(stringResource(Res.string.player_brightness), color = Color.White)
                        }
                        DropdownMenu(expanded = showBrightness, onDismissRequest = { showBrightness = false }) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(stringResource(Res.string.player_brightness_value, brightnessUi), style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = brightnessUi.toFloat(),
                                    onValueChange = { value ->
                                        brightnessUi = value.toInt()
                                        engine.setBrightness((brightnessUi - 50) * 2)
                                    },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.width(180.dp)
                                )
                            }
                        }
                    }
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_queue),
                        onClick = { activePanel = PlayerPanel.QUEUE; interactionTick++ }) {
                        Icon(
                            Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = stringResource(Res.string.player_queue),
                            tint = Color.White
                        )
                    }
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_playback_settings),
                        onClick = { activePanel = PlayerPanel.SETTINGS; interactionTick++ }) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(Res.string.player_playback_settings), tint = Color.White)
                    }
                    fullscreen?.let { controller ->
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.player_fullscreen),
                            onClick = { controller.toggle(); interactionTick++ }) {
                            Icon(
                                imageVector = if (controller.isFullscreen()) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = stringResource(Res.string.player_fullscreen),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Resolved in composition; the Swing chooser below runs off it.
        val chooseSubtitleTitle = stringResource(Res.string.player_choose_subtitle)
        if (activePanel == PlayerPanel.TRACKS) {
            TracksPanel(
                state = state,
                onDismiss = { activePanel = PlayerPanel.NONE },
                onSelectAudio = { track ->
                    engine.setAudioTrack(track.id)
                    onPreferredAudioLanguage(track.language)
                },
                onSelectSubtitle = { track ->
                    engine.setSubtitleTrack(track?.id)
                    onPreferredSubtitleLanguage(track?.language.orEmpty())
                },
                onUploadSubtitle = {
                    SwingUtilities.invokeLater {
                        val chooser = JFileChooser().apply {
                            dialogTitle = chooseSubtitleTitle
                        }
                        if (chooser.showOpenDialog(swingHost) == JFileChooser.APPROVE_OPTION) {
                            engine.addExternalSubtitle(chooser.selectedFile.absolutePath)
                        }
                    }
                },
                onAppearance = { activePanel = PlayerPanel.SETTINGS }
            )
        }

        if (activePanel == PlayerPanel.QUEUE) {
            QueuePanel(
                playlist = playlist,
                currentIndex = currentIndex,
                onSelect = { index ->
                    currentIndex = index
                    activePanel = PlayerPanel.NONE
                },
                onDismiss = { activePanel = PlayerPanel.NONE }
            )
        }

        if (activePanel == PlayerPanel.SETTINGS) {
            SettingsPanel(
                state = state,
                seekInterval = seekInterval,
                onSeekInterval = { value ->
                    seekInterval = value
                    PlayerSettings.seekIntervalSeconds = value
                },
                sleepTimer = sleepTimer,
                onSleepTimer = { sleepTimer = it },
                backgroundPlayback = backgroundPlayback,
                onBackgroundPlaybackChange = onBackgroundPlaybackChange,
                controlsAutoHideSeconds = controlsAutoHideSeconds,
                onControlsAutoHideSeconds = { value ->
                    controlsAutoHideSeconds = value
                    PlayerSettings.controlsAutoHideSeconds = value
                },
                appearance = appearance,
                onAppearance = { updated ->
                    appearance = updated
                    SubtitleAppearanceStore.save(updated)
                    engine.applyAppearance(updated)
                },
                engine = engine,
                onDismiss = { activePanel = PlayerPanel.NONE }
            )
        }
    }
}

private fun applyAspect(engine: MpvEngine, mode: AspectMode, zoom: Double, surfaceAspect: Double) {
    val zoomLog2 = kotlin.math.log2(zoom.coerceAtLeast(0.01))
    when (mode) {
        AspectMode.FIT -> engine.setAspectZoom("-1", zoomLog2, 0.0)
        AspectMode.FILL -> engine.setAspectZoom("-1", zoomLog2, 1.0)
        AspectMode.STRETCH -> engine.setAspectZoom(surfaceAspect.toString(), zoomLog2, 0.0)
        AspectMode.RATIO_16_9 -> engine.setAspectZoom("16:9", zoomLog2, 0.0)
        AspectMode.RATIO_4_3 -> engine.setAspectZoom("4:3", zoomLog2, 0.0)
    }
}

@Composable
private fun PlayerTopBar(
    title: String,
    state: com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlaybackState,
    onTracks: () -> Unit,
    onSettings: () -> Unit
) {
    var clock by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val format = SimpleDateFormat("h:mm a")
        while (true) {
            clock = format.format(Date())
            delay(10_000)
        }
    }
    val endsAt = remember(state.positionMs, state.durationMs, state.rate) {
        val remainingMs = ((state.durationMs - state.positionMs) / state.rate.coerceAtLeast(0.1f)).toLong()
        if (state.durationMs > 0 && remainingMs > 0) {
            SimpleDateFormat("h:mm a").format(Date(System.currentTimeMillis() + remainingMs))
        } else ""
    }
    val quality = when {
        state.videoHeight >= 2000 -> "4K"
        state.videoHeight >= 1000 -> "1080p"
        state.videoHeight >= 700 -> "720p"
        state.videoHeight > 0 -> "${state.videoHeight}p"
        else -> ""
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (title.isNotBlank()) {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
            val meta = listOf(quality, state.videoCodec, state.hwdec.ifBlank { null })
                .filterNotNull().joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(meta, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium)
            }
        }
        if (clock.isNotBlank()) GlassPill(clock)
        if (endsAt.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            GlassPill(stringResource(Res.string.player_ends_at, endsAt))
        }
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = onTracks) {
            Icon(Icons.Filled.Subtitles, contentDescription = null, tint = Color.White)
            Spacer(Modifier.width(4.dp))
            Text(stringResource(Res.string.player_audio_subtitles), color = Color.White)
        }
        TooltipIconButton(
            tooltip = stringResource(Res.string.player_playback_settings),
            onClick = onSettings) {
            Icon(Icons.Filled.Settings, contentDescription = stringResource(Res.string.player_playback_settings), tint = Color.White)
        }
    }
}

@Composable
private fun GlassPill(text: String) {
    Text(
        text = text,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun TracksPanel(
    state: com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlaybackState,
    onDismiss: () -> Unit,
    onSelectAudio: (MpvTrack) -> Unit,
    onSelectSubtitle: (MpvTrack?) -> Unit,
    onUploadSubtitle: () -> Unit,
    onAppearance: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.background(Color(0xFF1C1C1E), RoundedCornerShape(16.dp))
                .padding(20.dp)
        ) {
            Text(stringResource(Res.string.player_audio_subtitles), color = Color.White, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(12.dp))
            Text(stringResource(Res.string.player_audio), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
            state.audioTracks.forEach { track ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = track.selected, onClick = { onSelectAudio(track) })
                    Text(track.label, color = Color.White)
                }
            }
            if (state.audioTracks.isEmpty()) {
                Text(stringResource(Res.string.player_no_audio_tracks), color = Color.White.copy(alpha = 0.6f))
            }
            Spacer(Modifier.size(12.dp))
            Text(stringResource(Res.string.player_subtitles), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = state.subtitleTracks.none { it.selected },
                    onClick = { onSelectSubtitle(null) }
                )
                Text(stringResource(Res.string.player_off), color = Color.White)
            }
            state.subtitleTracks.forEach { track ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = track.selected, onClick = { onSelectSubtitle(track) })
                    Text(track.label, color = Color.White)
                }
            }
            Row(modifier = Modifier.padding(top = 12.dp)) {
                TextButton(onClick = onUploadSubtitle) { Text(stringResource(Res.string.player_upload_subtitle)) }
                TextButton(onClick = onAppearance) { Text(stringResource(Res.string.player_subtitle_appearance)) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.player_close)) }
            }
        }
    }
}

@Composable
private fun QueuePanel(
    playlist: List<String>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.background(Color(0xFF1C1C1E), RoundedCornerShape(16.dp))
                .padding(20.dp)
                .fillMaxWidth(0.85f)
        ) {
            Text(
                stringResource(Res.string.player_queue_count, playlist.size),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.size(12.dp))
            if (playlist.size <= 1) {
                Text(
                    stringResource(Res.string.player_queue_empty),
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
            Column(
                modifier = Modifier.heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                playlist.forEachIndexed { index, entry ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RadioButton(
                            selected = index == currentIndex,
                            onClick = { onSelect(index) }
                        )
                        TextButton(onClick = { onSelect(index) }) {
                            Text(
                                text = entry.substringAfterLast('/').substringAfterLast('\\')
                                    .ifBlank { entry },
                                color = if (index == currentIndex) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.padding(top = 12.dp)) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.player_close)) }
            }
        }
    }
}

@Composable
private fun SettingsPanel(
    state: com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlaybackState,
    seekInterval: Int,
    onSeekInterval: (Int) -> Unit,
    sleepTimer: SleepTimer,
    onSleepTimer: (SleepTimer) -> Unit,
    backgroundPlayback: Boolean,
    onBackgroundPlaybackChange: (Boolean) -> Unit,
    controlsAutoHideSeconds: Int,
    onControlsAutoHideSeconds: (Int) -> Unit,
    appearance: SubtitleAppearance,
    onAppearance: (SubtitleAppearance) -> Unit,
    engine: MpvEngine,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.background(Color(0xFF1C1C1E), RoundedCornerShape(16.dp))
                .padding(20.dp)
                .fillMaxWidth(0.85f)
        ) {
            Text(stringResource(Res.string.player_playback_settings_title), color = Color.White, style = MaterialTheme.typography.titleMedium)
            TabRow(selectedTabIndex = tab) {
                listOf(stringResource(Res.string.player_tab_general), stringResource(Res.string.player_tab_video), stringResource(Res.string.player_audio), stringResource(Res.string.player_tab_filters)).forEachIndexed { index, label ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) })
                }
            }
            Spacer(Modifier.size(12.dp))
            when (tab) {
                0 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(Res.string.player_seek_step), color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlayerSettings.SEEK_INTERVAL_CHOICES.forEach { seconds ->
                            FilterChip(
                                selected = seekInterval == seconds,
                                onClick = { onSeekInterval(seconds) },
                                label = { Text(stringResource(Res.string.player_seconds_value, seconds)) }
                            )
                        }
                    }
                    Text(stringResource(Res.string.player_sleep_timer), color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SleepTimer.CHOICES.forEach { choice ->
                            FilterChip(
                                selected = sleepTimer == choice,
                                onClick = { onSleepTimer(choice) },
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(Res.string.player_background_playback), color = Color.White, modifier = Modifier.weight(1f))
                        Switch(checked = backgroundPlayback, onCheckedChange = onBackgroundPlaybackChange)
                    }
                    Text(stringResource(Res.string.player_controls_auto_hide), color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlayerSettings.AUTO_HIDE_CHOICES.forEach { seconds ->
                            FilterChip(
                                selected = controlsAutoHideSeconds == seconds,
                                onClick = { onControlsAutoHideSeconds(seconds) },
                                label = {
                                    Text(
                                        if (seconds == 0) {
                                            stringResource(Res.string.player_controls_auto_hide_never)
                                        } else {
                                            stringResource(Res.string.player_seconds_value, seconds)
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
                1 -> Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        stringResource(
                            Res.string.player_decoder_status,
                            state.hwdec.ifBlank { stringResource(Res.string.player_starting) },
                            "${state.videoWidth}x${state.videoHeight} ${state.videoCodec}"
                        ),
                        color = Color.White
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(Res.string.player_stats_overlay), color = Color.White, modifier = Modifier.weight(1f))
                        TextButton(onClick = { engine.toggleStats() }) { Text(stringResource(Res.string.player_toggle)) }
                    }
                    SubtitleAppearanceSection(
                        appearance = appearance,
                        onAppearance = onAppearance
                    )
                }
                2 -> AudioTab(engine = engine)
                3 -> FiltersTab(state = state, engine = engine)
            }
            Row {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.player_close)) }
            }
        }
    }
}

@Composable
private fun AudioTab(engine: MpvEngine) {
    var leveling by remember { mutableStateOf(false) }
    var audioDelay by remember { mutableStateOf(0.0) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.player_volume_leveling), color = Color.White, modifier = Modifier.weight(1f))
            Switch(
                checked = leveling,
                onCheckedChange = { enabled ->
                    leveling = enabled
                    engine.setLoudnessNormalization(enabled)
                }
            )
        }
        Text(stringResource(Res.string.player_volume_hint), color = Color.White.copy(alpha = 0.7f))
        Text(stringResource(Res.string.player_audio_sync, "%.2f".format(audioDelay)), color = Color.White)
        Slider(
            value = audioDelay.toFloat(),
            onValueChange = { value ->
                audioDelay = value.toDouble()
                engine.setAudioDelay(audioDelay)
            },
            valueRange = -2f..2f
        )
    }
}

@Composable
private fun FiltersTab(
    state: com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlaybackState,
    engine: MpvEngine
) {
    val userShadersDir = remember {
        File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "Pranto Drive v2/shaders")
            .apply { mkdirs() }
    }
    val bundledShadersDir = remember {
        System.getProperty("compose.application.resources.dir")?.let { File(it, "mpv/shaders") }
    }
    val dirs = remember(userShadersDir, bundledShadersDir) {
        listOfNotNull(userShadersDir, bundledShadersDir)
    }
    var preset by remember { mutableStateOf(ShaderPreset.NONE) }
    val customFiles = remember { listCustomShaders(userShadersDir) }
    val selectedCustom = remember { mutableStateOf(setOf<String>()) }
    var status by remember { mutableStateOf<ShaderStatus>(ShaderStatus.None) }
    val gate = remember { HeavyShaderGate() }
    val heavyAllowed = gate.evaluate(state.hwdecEngaged, state.framesPresented, state.framesDropped)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ShaderPreset.entries.forEach { candidate ->
            val enabled = !candidate.heavy || heavyAllowed
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = preset == candidate,
                    onClick = { preset = candidate },
                    enabled = enabled
                )
                Text(
                    text = candidate.label + if (candidate.heavy && !heavyAllowed) {
                        stringResource(Res.string.player_shader_needs_headroom)
                    } else "",
                    color = if (enabled) Color.White else Color.White.copy(alpha = 0.45f)
                )
            }
        }
        if (customFiles.isNotEmpty()) {
            Text(stringResource(Res.string.player_custom_shaders), color = Color.White.copy(alpha = 0.7f))
            customFiles.forEach { name ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = name in selectedCustom.value,
                        onCheckedChange = { checked ->
                            selectedCustom.value = if (checked) {
                                selectedCustom.value + name
                            } else {
                                selectedCustom.value - name
                            }
                        }
                    )
                    Text(name, color = Color.White)
                }
            }
        }
        Text(
            stringResource(Res.string.player_shaders_drop_hint, userShadersDir.absolutePath),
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
            }) { Text(stringResource(Res.string.player_apply)) }
            val statusText = when (val current = status) {
                ShaderStatus.None -> ""
                is ShaderStatus.Missing ->
                    stringResource(Res.string.player_shaders_missing, current.names)
                ShaderStatus.Off -> stringResource(Res.string.player_shaders_off)
                is ShaderStatus.Applied ->
                    stringResource(Res.string.player_shaders_applied, current.count)
            }
            if (statusText.isNotBlank()) {
                Text(statusText, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}

/** Aspect-mode display text; the ratio entries are numerals in every language. */
@Composable
private fun aspectModeText(mode: AspectMode): String = when (mode) {
    AspectMode.FIT -> stringResource(Res.string.player_aspect_fit)
    AspectMode.FILL -> stringResource(Res.string.player_aspect_fill)
    AspectMode.STRETCH -> stringResource(Res.string.player_aspect_stretch)
    AspectMode.RATIO_16_9 -> mode.label
    AspectMode.RATIO_4_3 -> mode.label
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
    // applies it to the running libmpv player immediately
    // (MpvSubtitleProperties maps the whole set: font, text/background/
    // outline colours with opacity, edge style, size, position).
    fun custom(updated: SubtitleAppearance) =
        onAppearance(updated.copy(useSystemDefaults = false))

    Text(
        stringResource(Res.string.player_subtitle_appearance),
        color = Color.White,
        style = MaterialTheme.typography.labelLarge
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(Res.string.player_use_defaults), color = Color.White, modifier = Modifier.weight(1f))
        Switch(
            checked = appearance.useSystemDefaults,
            onCheckedChange = { onAppearance(appearance.copy(useSystemDefaults = it)) }
        )
    }
    Text(stringResource(Res.string.player_text_size, (appearance.textScale * 100).toInt()), color = Color.White)
    Slider(
        value = appearance.textScale,
        onValueChange = { onAppearance(appearance.copy(textScale = it)) },
        valueRange = 0.5f..2.5f
    )
    Text(stringResource(Res.string.player_position), color = Color.White)
    Slider(
        value = appearance.verticalPosition,
        onValueChange = { onAppearance(appearance.copy(verticalPosition = it)) },
        valueRange = 0.08f..0.92f
    )
    Text(stringResource(Res.string.subtitle_font), color = Color.White)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SUBTITLE_FONT_LIBRARY.chunked(3).forEach { chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
        stringResource(Res.string.subtitle_text_opacity, (appearance.textOpacity * 100).toInt()),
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
    Text(stringResource(Res.string.player_background_opacity, (appearance.backgroundOpacity * 100).toInt()), color = Color.White)
    Slider(
        value = appearance.backgroundOpacity,
        onValueChange = { custom(appearance.copy(backgroundOpacity = it)) },
        valueRange = 0f..1f
    )
    Text(stringResource(Res.string.subtitle_edge), color = Color.White)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
        stringResource(Res.string.subtitle_outline_opacity, (appearance.edgeOpacity * 100).toInt()),
        color = Color.White
    )
    Slider(
        value = appearance.edgeOpacity,
        onValueChange = { custom(appearance.copy(edgeOpacity = it)) },
        valueRange = 0f..1f
    )
    Text(
        stringResource(Res.string.subtitle_ass_note),
        color = Color.White.copy(alpha = 0.6f),
        style = MaterialTheme.typography.labelMedium
    )
    TextButton(onClick = { onAppearance(SubtitleAppearance()) }) {
        Text(stringResource(Res.string.subtitle_reset))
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
    Text(label, color = Color.White)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { (choice, name) ->
            val nameText = stringResource(name)
            Box(
                modifier = Modifier.size(28.dp)
                    .background(choice.color, CircleShape)
                    .semantics { contentDescription = nameText }
            ) {
                TextButton(
                    onClick = { onSelect(choice.argb) },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(
                        text = if (selectedArgb == choice.argb) "✓" else "",
                        color = if (choice.argb == 0xFFFFFFFF.toInt() ||
                            choice.argb == 0xFFFFFF00.toInt() ||
                            choice.argb == 0xFFFFC0CB.toInt()
                        ) {
                            Color.Black
                        } else {
                            Color.White
                        }
                    )
                }
            }
        }
    }
}
