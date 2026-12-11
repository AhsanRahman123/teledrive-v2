package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.resources.player_resumed_at
import com.drdisagree.teledrive.desktop.resources.player_restart
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.ui.LocalFullscreenController
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.player_audio_track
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
import com.drdisagree.teledrive.resources.player_unmute
import java.awt.Point
import java.awt.Toolkit
import java.awt.image.BufferedImage
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import uk.co.caprica.vlcj.media.TrackType
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import kotlin.time.Duration.Companion.milliseconds
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DesktopMediaPlayer(
    mrl: String,
    isAudio: Boolean,
    modifier: Modifier = Modifier,
    title: String = "",
    preferredAudioLanguage: String = "",
    preferredSubtitleLanguage: String = "",
    onPreferredAudioLanguage: (String) -> Unit = {},
    onPreferredSubtitleLanguage: (String) -> Unit = {},
    backgroundPlayback: Boolean = false,
    onBackgroundPlaybackChange: (Boolean) -> Unit = {},
    onControlsVisibilityChange: (Boolean) -> Unit = {},
    fileId: String = "",
    queueItems: List<AudioQueueItem> = emptyList(),
    startIndex: Int = 0,
    mrlResolver: (suspend (fileId: String, preload: Boolean) -> String?)? = null,
    videoPlaylist: List<String> = emptyList(),
    videoStartIndex: Int = 0,
    seekPreviewFile: java.io.File? = null,
    onDelete: (() -> Unit)? = null
) {
    // Phase 5 engine decision (Option A): video plays on libmpv's native
    // GPU surface, and audio plays on the headless libmpv engine owned
    // by AudioPlaybackService (gapless + the filter surface are libmpv
    // strengths; the service outlives this surface, which is what makes
    // background playback work). Both fall back to libVLC wherever
    // libmpv is unavailable (e.g. macOS, which has no wid path).
    if (isAudio && com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback.available &&
        fileId.isNotBlank()
    ) {
        val service = AudioPlaybackService.instance
        // Registered during composition so it is in place before the
        // player surface's effects ask the service to load anything.
        // Without a host resolver, only this file itself can be
        // addressed (its mrl is already known here).
        remember(mrlResolver, mrl, fileId) {
            service.mrlResolver = mrlResolver ?: { id, _ -> if (id == fileId) mrl else null }
        }
        MpvAudioPlayer(
            fileId = fileId,
            title = title,
            queueItems = queueItems.ifEmpty {
                listOf(
                    AudioQueueItem(
                        fileId, title,
                        localPath = mrl.takeIf { java.io.File(it).isFile }
                    )
                )
            },
            startIndex = startIndex,
            modifier = modifier,
            onControlsVisibilityChange = onControlsVisibilityChange
        )
        return
    }
    if (!isAudio && com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback.available) {
        MpvVideoPlayer(
            mrl = mrl,
            title = title,
            modifier = modifier,
            playlist = videoPlaylist.ifEmpty { listOf(mrl) },
            startIndex = videoStartIndex,
            preferredAudioLanguage = preferredAudioLanguage,
            preferredSubtitleLanguage = preferredSubtitleLanguage,
            onPreferredAudioLanguage = onPreferredAudioLanguage,
            onPreferredSubtitleLanguage = onPreferredSubtitleLanguage,
            backgroundPlayback = backgroundPlayback,
            onBackgroundPlaybackChange = onBackgroundPlaybackChange,
            onControlsVisibilityChange = onControlsVisibilityChange,
            seekPreviewFile = seekPreviewFile,
            resumeKey = fileId,
            onDelete = onDelete
        )
        return
    }
    val factory = VlcPlayback.factory ?: return
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    var playing by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var timeMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var muted by remember { mutableStateOf(false) }
    var rate by remember { mutableStateOf(1.0f) }
    var repeatOne by remember { mutableStateOf(false) }
    var trackTick by remember { mutableIntStateOf(0) }
    var scaling by remember { mutableStateOf(VideoScaling.FIT) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }

    val player = remember {
        factory.mediaPlayers().newEmbeddedMediaPlayer().apply {
            if (!isAudio) videoSurface().set(composeVideoSurface { frame = it })
            events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
                override fun playing(mediaPlayer: MediaPlayer) {
                    playing = true
                    finished = false
                    buffering = false
                    trackTick++
                }

                override fun elementaryStreamAdded(
                    mediaPlayer: MediaPlayer,
                    type: TrackType,
                    id: Int
                ) {
                    trackTick++
                }

                override fun paused(mediaPlayer: MediaPlayer) {
                    playing = false
                }

                override fun finished(mediaPlayer: MediaPlayer) {
                    playing = false
                    finished = true
                }

                override fun buffering(mediaPlayer: MediaPlayer, newCache: Float) {
                    buffering = newCache < 100f
                }

                override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                    timeMs = newTime
                }

                override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                    durationMs = newLength
                }

                override fun error(mediaPlayer: MediaPlayer) {
                    playing = false
                    finished = true
                    buffering = false
                }
            })
        }
    }

    DisposableEffect(playing, isAudio) {
        ScreenAwake.keepAwake(playing && !isAudio)
        onDispose { ScreenAwake.keepAwake(false) }
    }

    val fullscreenController = LocalFullscreenController.current
    val resumeIdentity = fileId.ifBlank { mrl }
    var vlcResumeApplied by remember(mrl) { mutableStateOf(false) }
    var vlcResumedNoticeMs by remember(mrl) { mutableStateOf<Long?>(null) }
    LaunchedEffect(durationMs) {
        if (!vlcResumeApplied && durationMs > 0) {
            vlcResumeApplied = true
            PlaybackPositions.load(resumeIdentity)?.let { target ->
                if (target < durationMs) {
                    player.controls().setTime(target)
                    vlcResumedNoticeMs = target
                }
            }
        }
    }
    LaunchedEffect(timeMs) {
        if (timeMs > 0) {
            PlaybackPositions.save(resumeIdentity, timeMs, durationMs)
        }
    }
    val latestTimeMs by rememberUpdatedState(timeMs)
    val latestDurationMs by rememberUpdatedState(durationMs)
    DisposableEffect(mrl) {
        player.media().play(mrl)
        onDispose {
            if (latestTimeMs > 0) {
                PlaybackPositions.save(resumeIdentity, latestTimeMs, latestDurationMs)
            }
            runCatching {
                player.controls().stop()
                player.release()
            }
            fullscreenController?.let { controller ->
                if (controller.isFullscreen()) controller.toggle()
            }
        }
    }

    val trackWord = stringResource(Res.string.player_track)
    var languagesApplied by remember(mrl) { mutableStateOf(false) }
    LaunchedEffect(mrl, trackTick, preferredAudioLanguage, preferredSubtitleLanguage) {
        if (languagesApplied || trackTick == 0) return@LaunchedEffect
        val audio = player.audioTracks(trackWord)
        val text = player.textTracks(trackWord)
        if (audio.isEmpty() && text.isEmpty()) return@LaunchedEffect
        languagesApplied = true
        if (preferredAudioLanguage.isNotEmpty()) {
            audio.firstOrNull { it.language == preferredAudioLanguage }
                ?.let { player.audio().setTrack(it.id) }
        }
        if (preferredSubtitleLanguage.isNotEmpty()) {
            text.firstOrNull { it.language == preferredSubtitleLanguage }
                ?.let { player.subpictures().setTrack(it.id) }
        }
        trackTick++
    }

    LaunchedEffect(playing, interactionTick) {
        if (!playing) {
            controlsVisible = true
            onControlsVisibilityChange(true)
            return@LaunchedEffect
        }
        controlsVisible = true
        onControlsVisibilityChange(true)
        delay(CONTROLS_HIDE_DELAY_MS.milliseconds)
        controlsVisible = false
        onControlsVisibilityChange(false)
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
    val vlcFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { vlcFocusRequester.requestFocus() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(vlcFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                interactionTick++
                when (event.key) {
                    Key.Spacebar, Key.K, Key.MediaPlayPause -> {
                        if (playing) player.controls().pause() else player.controls().play()
                        true
                    }
                    Key.DirectionRight, Key.L ->
                        { player.controls().setTime(timeMs + 10_000); true }
                    Key.DirectionLeft, Key.J ->
                        { player.controls().setTime((timeMs - 10_000).coerceAtLeast(0)); true }
                    Key.M -> {
                        muted = !muted
                        player.audio().isMute = muted
                        true
                    }
                    Key.F -> { fullscreenController?.toggle(); true }
                    Key.Plus, Key.Equals, Key.NumPadAdd, Key.DirectionUp -> {
                        player.audio().setVolume(
                            (player.audio().volume() + 5).coerceAtMost(200)
                        )
                        true
                    }
                    Key.Minus, Key.NumPadSubtract, Key.DirectionDown -> {
                        player.audio().setVolume(
                            (player.audio().volume() - 5).coerceAtLeast(0)
                        )
                        true
                    }
                    Key.LeftBracket -> {
                        rate = (rate / 1.1f).coerceAtLeast(0.25f)
                        player.controls().setRate(rate)
                        true
                    }
                    Key.RightBracket -> {
                        rate = (rate * 1.1f).coerceAtMost(3f)
                        player.controls().setRate(rate)
                        true
                    }
                    Key.MediaStop -> { player.controls().pause(); true }
                    else -> false
                }
            }
            .pointerHoverIcon(if (controlsVisible) PointerIcon.Default else blankCursor)
            .pointerInput(Unit) {
                var lastPosition = Offset.Unspecified
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val position = event.changes.firstOrNull()?.position ?: continue
                        when (event.type) {
                            PointerEventType.Press -> interactionTick++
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
            Icon(
                imageVector = Icons.Filled.Audiotrack,
                contentDescription = null,
                modifier = Modifier.size(96.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            frame?.let { current ->
                Image(
                    bitmap = current,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = scaling.contentScale
                )
            }
        }

        if (buffering && !finished) {
            CircularWavyProgressIndicator(modifier = Modifier.size(56.dp))
        }

        vlcResumedNoticeMs?.let { resumedAt ->
            Row(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp)
                    .background(Color.Black.copy(alpha = 0.75f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        DesktopRes.string.player_resumed_at,
                        com.drdisagree.teledrive.presentation.common.Formatters
                            .duration(resumedAt)
                    ),
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge
                )
                TextButton(onClick = {
                    PlaybackPositions.clear(resumeIdentity)
                    player.controls().setTime(0)
                    vlcResumedNoticeMs = null
                }) {
                    Text(
                        stringResource(DesktopRes.string.player_restart),
                        color = Color.White
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible || isAudio,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            PlayerControlsBar(
                player = player,
                isAudio = isAudio,
                playing = playing,
                finished = finished,
                timeMs = timeMs,
                durationMs = durationMs,
                muted = muted,
                rate = rate,
                repeatOne = repeatOne,
                trackTick = trackTick,
                scaling = scaling,
                onSelectAudioTrack = { track ->
                    player.audio().setTrack(track.id)
                    onPreferredAudioLanguage(track.language)
                    trackTick++
                },
                onSelectTextTrack = { track ->
                    player.subpictures().setTrack(track?.id ?: VLC_TRACK_DISABLED)
                    onPreferredSubtitleLanguage(track?.language.orEmpty())
                    trackTick++
                },
                onInteraction = { interactionTick++ },
                onPlayPause = {
                    when {
                        finished -> {
                            finished = false
                            player.controls().play()
                        }

                        playing -> player.controls().pause()
                        else -> player.controls().play()
                    }
                },
                onSeekTo = { millis -> player.controls().setTime(millis) },
                onToggleMute = {
                    muted = !muted
                    player.audio().isMute = muted
                },
                onRate = { value ->
                    rate = value
                    player.controls().setRate(value)
                },
                onToggleRepeat = {
                    repeatOne = !repeatOne
                    player.controls().repeat = repeatOne
                },
                onScaling = { scaling = it }
            )
        }
    }
}

@Composable
private fun PlayerControlsBar(
    player: MediaPlayer,
    isAudio: Boolean,
    playing: Boolean,
    finished: Boolean,
    timeMs: Long,
    durationMs: Long,
    muted: Boolean,
    rate: Float,
    repeatOne: Boolean,
    trackTick: Int,
    scaling: VideoScaling,
    onInteraction: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleMute: () -> Unit,
    onRate: (Float) -> Unit,
    onToggleRepeat: () -> Unit,
    onSelectAudioTrack: (VlcTrack) -> Unit,
    onSelectTextTrack: (VlcTrack?) -> Unit,
    onScaling: (VideoScaling) -> Unit
) {
    var showRateMenu by remember { mutableStateOf(false) }
    var showAudioMenu by remember { mutableStateOf(false) }
    var showSubtitleMenu by remember { mutableStateOf(false) }
    var scrubTarget by remember { mutableStateOf<Float?>(null) }
    val fullscreen = LocalFullscreenController.current
    val trackWord = stringResource(Res.string.player_track)
    val audioTracks = remember(player, trackTick) { player.audioTracks(trackWord) }
    val textTracks = remember(player, trackTick) { player.textTracks(trackWord) }
    val subtitlesOn = textTracks.any { it.selected }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Slider(
            value = scrubTarget ?: if (durationMs > 0) timeMs.toFloat() else 0f,
            onValueChange = { value ->
                onInteraction()
                scrubTarget = value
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
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TooltipIconButton(
                tooltip = stringResource(Res.string.player_skip_back),
                onClick = {
                onInteraction()
                onSeekTo((timeMs - SKIP_MS).coerceAtLeast(0))
            }) {
                Icon(
                    Icons.Filled.Replay10,
                    contentDescription = stringResource(Res.string.player_skip_back),
                    tint = Color.White
                )
            }
            TooltipIconButton(
                tooltip = stringResource(
                    when {
                        finished -> Res.string.player_replay
                        playing -> Res.string.player_pause
                        else -> Res.string.player_play
                    }
                ),
                onClick = {
                onInteraction()
                onPlayPause()
            }) {
                Icon(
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
                    tint = Color.White
                )
            }
            TooltipIconButton(
                tooltip = stringResource(Res.string.player_skip_forward),
                onClick = {
                onInteraction()
                onSeekTo((timeMs + SKIP_MS).coerceAtMost(durationMs))
            }) {
                Icon(
                    Icons.Filled.Forward10,
                    contentDescription = stringResource(Res.string.player_skip_forward),
                    tint = Color.White
                )
            }
            Text(
                text = Formatters.duration(scrubTarget?.toLong() ?: timeMs) +
                        " / " + Formatters.duration(durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
            Box(modifier = Modifier.weight(1f))
            Box {
                TextButton(onClick = {
                    onInteraction()
                    showRateMenu = true
                }) {
                    Text(text = "${rate}x", color = Color.White)
                }
                DropdownMenu(
                    expanded = showRateMenu,
                    onDismissRequest = { showRateMenu = false }
                ) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { value ->
                        DropdownMenuItem(
                            text = { Text("${value}x") },
                            onClick = {
                                showRateMenu = false
                                onRate(value)
                            }
                        )
                    }
                }
            }
            TooltipIconButton(
                tooltip = stringResource( if (repeatOne) Res.string.player_repeat_one else Res.string.player_repeat_off ),
                onClick = {
                onInteraction()
                onToggleRepeat()
            }) {
                Icon(
                    imageVector = if (repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    contentDescription = stringResource(
                        if (repeatOne) Res.string.player_repeat_one else Res.string.player_repeat_off
                    ),
                    tint = if (repeatOne) MaterialTheme.colorScheme.primary else Color.White
                )
            }
            if (!isAudio) {
                Box {
                    TooltipIconButton(
                        tooltip = stringResource( if (subtitlesOn) { Res.string.player_hide_subtitles } else { Res.string.player_show_subtitles } ),
                        onClick = {
                            onInteraction()
                            showSubtitleMenu = true
                        },
                        enabled = textTracks.isNotEmpty()
                    ) {
                        Icon(
                            imageVector = if (subtitlesOn) {
                                Icons.Filled.Subtitles
                            } else {
                                Icons.Filled.SubtitlesOff
                            },
                            contentDescription = stringResource(
                                if (subtitlesOn) {
                                    Res.string.player_hide_subtitles
                                } else {
                                    Res.string.player_show_subtitles
                                }
                            ),
                            tint = if (textTracks.isEmpty()) {
                                Color.White.copy(alpha = 0.4f)
                            } else {
                                Color.White
                            }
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
                    }
                }
            }
            Box {
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_audio_track),
                    onClick = {
                        onInteraction()
                        showAudioMenu = true
                    },
                    enabled = audioTracks.isNotEmpty()
                ) {
                    Icon(
                        Icons.Filled.Audiotrack,
                        contentDescription = stringResource(Res.string.player_audio_track),
                        tint = if (audioTracks.isEmpty()) {
                            Color.White.copy(alpha = 0.4f)
                        } else {
                            Color.White
                        }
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
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_scaling),
                    onClick = {
                    onInteraction()
                    onScaling(scaling.next())
                }) {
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
            }
            TooltipIconButton(
                tooltip = stringResource( if (muted) Res.string.player_unmute else Res.string.player_mute ),
                onClick = {
                onInteraction()
                onToggleMute()
            }) {
                Icon(
                    imageVector = if (muted) {
                        Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = stringResource(
                        if (muted) Res.string.player_unmute else Res.string.player_mute
                    ),
                    tint = Color.White
                )
            }
            fullscreen?.let { controller ->
                TooltipIconButton(
                    tooltip = stringResource( if (controller.isFullscreen()) { Res.string.player_exit_full_screen } else { Res.string.player_full_screen } ),
                    onClick = {
                    onInteraction()
                    controller.toggle()
                }) {
                    Icon(
                        imageVector = if (controller.isFullscreen()) {
                            Icons.Filled.FullscreenExit
                        } else {
                            Icons.Filled.Fullscreen
                        },
                        contentDescription = stringResource(
                            if (controller.isFullscreen()) {
                                Res.string.player_exit_full_screen
                            } else {
                                Res.string.player_full_screen
                            }
                        ),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackMenuItem(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { RadioButton(selected = selected, onClick = null) },
        onClick = onClick
    )
}

private const val CONTROLS_HIDE_DELAY_MS = 3_000L
private const val MOVE_THRESHOLD_PX = 4f
private const val SKIP_MS = 10_000L
private val THUMB_WIDTH = 5.dp
private val THUMB_HEIGHT = 26.dp
