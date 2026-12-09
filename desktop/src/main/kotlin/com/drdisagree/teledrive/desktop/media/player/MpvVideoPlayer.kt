package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Forward10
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.drdisagree.teledrive.desktop.media.player.mpv.HeavyShaderGate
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
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import javax.swing.JFileChooser
import javax.swing.JPanel
import javax.swing.SwingUtilities
import kotlinx.coroutines.delay

private enum class PlayerPanel { NONE, TRACKS, SETTINGS }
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
    onControlsVisibilityChange: (Boolean) -> Unit = {}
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
    var volumeUi by remember { mutableIntStateOf(100) }
    var volumeTouched by remember { mutableStateOf(false) }
    var brightnessUi by remember { mutableIntStateOf(50) }
    var aspectMode by remember { mutableStateOf(AspectMode.FIT) }
    var zoom by remember { mutableStateOf(1.0) }
    var surfaceAspect by remember { mutableStateOf(16.0 / 9.0) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var activePanel by remember { mutableStateOf(PlayerPanel.NONE) }
    var showSpeed by remember { mutableStateOf(false) }
    var showAspect by remember { mutableStateOf(false) }
    var showBrightness by remember { mutableStateOf(false) }
    var seekInterval by remember { mutableIntStateOf(PlayerSettings.seekIntervalSeconds) }
    var sleepMinutes by remember { mutableIntStateOf(0) }
    var languagesAppliedFor by remember { mutableStateOf<String?>(null) }
    var appearance by remember { mutableStateOf(SubtitleAppearanceStore.load()) }
    val focusRequester = remember { FocusRequester() }
    val fullscreen = LocalFullscreenController.current

    val currentMrl = playlist.getOrElse(currentIndex) { mrl }

    DisposableEffect(Unit) {
        onDispose {
            engine.destroy()
            ScreenAwake.keepAwake(false)
        }
    }
    LaunchedEffect(Unit) {
        engine.start(canvas)
        focusRequester.requestFocus()
    }
    LaunchedEffect(currentMrl) {
        engine.load(currentMrl)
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
    LaunchedEffect(repeatMode) {
        order.repeatMode = repeatMode
        engine.setLoopFile(repeatMode == RepeatMode.ONE)
    }
    DisposableEffect(engine) {
        engine.onEnded = {
            if (repeatMode != RepeatMode.ONE) {
                order.onEnded(currentIndex)?.let { next -> currentIndex = next }
            }
        }
        onDispose { engine.onEnded = null }
    }
    LaunchedEffect(sleepMinutes) {
        if (sleepMinutes > 0) {
            delay(sleepMinutes * 60_000L)
            engine.setPaused(true)
        }
    }
    DisposableEffect(state.playing) {
        ScreenAwake.keepAwake(state.playing)
        onDispose { ScreenAwake.keepAwake(false) }
    }
    LaunchedEffect(state.playing, interactionTick) {
        if (!state.playing) {
            controlsVisible = true
            onControlsVisibilityChange(true)
            return@LaunchedEffect
        }
        controlsVisible = true
        onControlsVisibilityChange(true)
        delay(3_000)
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
                        volumeUi = next; volumeTouched = true; engine.setVolume(next); true
                    }
                    Key.DirectionDown -> {
                        val next = (volumeUi - 5).coerceAtLeast(0)
                        volumeUi = next; volumeTouched = true; engine.setVolume(next); true
                    }
                    Key.J -> { engine.seekBy(-seekInterval * 1000L); interactionTick++; true }
                    Key.L -> { engine.seekBy(seekInterval * 1000L); interactionTick++; true }
                    Key.M -> { engine.setMuted(!state.muted); true }
                    Key.F -> { fullscreen?.toggle(); true }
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
                text = "This video could not be played by the built-in player.",
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.align(Alignment.Center).padding(24.dp)
            )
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
                    Slider(
                        value = (scrubMs ?: state.positionMs).toFloat(),
                        onValueChange = { value ->
                            interactionTick++
                            scrubMs = value.toLong()
                            // Instant seek: the engine seeks as the hand
                            // moves, and the label above already shows the
                            // target — including while paused (P3).
                            engine.seekTo(value.toLong())
                        },
                        onValueChangeFinished = { scrubMs = null },
                        valueRange = 0f..state.durationMs.coerceAtLeast(1).toFloat(),
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                    Text(
                        text = Formatters.duration(state.durationMs),
                        style = MaterialTheme.typography.labelMedium, color = Color.White
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { engine.setMuted(!state.muted) }) {
                        Icon(
                            imageVector = if (state.muted || volumeUi == 0) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Volume",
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
                        valueRange = 0f..150f,
                        modifier = Modifier.width(110.dp)
                    )
                    Text(
                        text = "$volumeUi%",
                        style = MaterialTheme.typography.labelMedium, color = Color.White,
                        modifier = Modifier.width(40.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { engine.seekBy(-seekInterval * 1000L); interactionTick++ }) {
                        Icon(Icons.Filled.Replay10, contentDescription = "Back $seekInterval seconds", tint = Color.White)
                    }
                    IconButton(onClick = togglePlay) {
                        Icon(
                            imageVector = when {
                                state.ended -> Icons.Filled.Replay
                                state.playing -> Icons.Filled.Pause
                                else -> Icons.Filled.PlayArrow
                            },
                            contentDescription = "Play or pause",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    IconButton(onClick = { engine.seekBy(seekInterval * 1000L); interactionTick++ }) {
                        Icon(Icons.Filled.Forward10, contentDescription = "Forward $seekInterval seconds", tint = Color.White)
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { shuffle = !shuffle; interactionTick++ }) {
                        Icon(
                            Icons.Filled.Shuffle, contentDescription = "Shuffle",
                            tint = if (shuffle) MaterialTheme.colorScheme.primary else Color.White
                        )
                    }
                    IconButton(onClick = {
                        repeatMode = when (repeatMode) {
                            RepeatMode.OFF -> RepeatMode.ALL
                            RepeatMode.ALL -> RepeatMode.ONE
                            RepeatMode.ONE -> RepeatMode.OFF
                        }
                        interactionTick++
                    }) {
                        Icon(
                            imageVector = if (repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            contentDescription = "Repeat: $repeatMode",
                            tint = if (repeatMode == RepeatMode.OFF) Color.White else MaterialTheme.colorScheme.primary
                        )
                    }
                    Box {
                        TextButton(onClick = { showSpeed = true; interactionTick++ }) {
                            Text("${state.rate}x", color = Color.White)
                        }
                        DropdownMenu(expanded = showSpeed, onDismissRequest = { showSpeed = false }) {
                            listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f).forEach { value ->
                                DropdownMenuItem(
                                    text = { Text("${value}x") },
                                    onClick = { showSpeed = false; engine.setRate(value) }
                                )
                            }
                        }
                    }
                    Box {
                        TextButton(onClick = { showAspect = true; interactionTick++ }) {
                            Text(aspectMode.label, color = Color.White)
                        }
                        DropdownMenu(expanded = showAspect, onDismissRequest = { showAspect = false }) {
                            AspectMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.label) },
                                    onClick = {
                                        showAspect = false
                                        aspectMode = mode
                                        applyAspect(engine, mode, zoom, surfaceAspect)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Zoom ${zoom}x") },
                                onClick = { }
                            )
                            listOf(1.0, 1.25, 1.5, 2.0, 3.0).forEach { value ->
                                DropdownMenuItem(
                                    text = { Text("${value}x zoom") },
                                    onClick = {
                                        showAspect = false
                                        zoom = value
                                        applyAspect(engine, aspectMode, zoom, surfaceAspect)
                                    }
                                )
                            }
                        }
                    }
                    Box {
                        TextButton(onClick = { showBrightness = true; interactionTick++ }) {
                            Text("Brightness", color = Color.White)
                        }
                        DropdownMenu(expanded = showBrightness, onDismissRequest = { showBrightness = false }) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Brightness $brightnessUi", style = MaterialTheme.typography.labelMedium)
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
                    IconButton(onClick = { activePanel = PlayerPanel.SETTINGS; interactionTick++ }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Playback settings", tint = Color.White)
                    }
                    fullscreen?.let { controller ->
                        IconButton(onClick = { controller.toggle(); interactionTick++ }) {
                            Icon(
                                imageVector = if (controller.isFullscreen()) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = "Fullscreen",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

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
                            dialogTitle = "Choose a subtitle file"
                        }
                        if (chooser.showOpenDialog(swingHost) == JFileChooser.APPROVE_OPTION) {
                            engine.addExternalSubtitle(chooser.selectedFile.absolutePath)
                        }
                    }
                },
                onAppearance = { activePanel = PlayerPanel.SETTINGS }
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
                sleepMinutes = sleepMinutes,
                onSleepMinutes = { sleepMinutes = it },
                backgroundPlayback = backgroundPlayback,
                onBackgroundPlaybackChange = onBackgroundPlaybackChange,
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
            GlassPill("ENDS AT $endsAt")
        }
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = onTracks) {
            Icon(Icons.Filled.Subtitles, contentDescription = null, tint = Color.White)
            Spacer(Modifier.width(4.dp))
            Text("Audio & Subtitles", color = Color.White)
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Filled.Settings, contentDescription = "Playback settings", tint = Color.White)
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
            Text("Audio & Subtitles", color = Color.White, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(12.dp))
            Text("Audio", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
            state.audioTracks.forEach { track ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = track.selected, onClick = { onSelectAudio(track) })
                    Text(track.label, color = Color.White)
                }
            }
            if (state.audioTracks.isEmpty()) {
                Text("No audio tracks", color = Color.White.copy(alpha = 0.6f))
            }
            Spacer(Modifier.size(12.dp))
            Text("Subtitles", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = state.subtitleTracks.none { it.selected },
                    onClick = { onSelectSubtitle(null) }
                )
                Text("Off", color = Color.White)
            }
            state.subtitleTracks.forEach { track ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = track.selected, onClick = { onSelectSubtitle(track) })
                    Text(track.label, color = Color.White)
                }
            }
            Row(modifier = Modifier.padding(top = 12.dp)) {
                TextButton(onClick = onUploadSubtitle) { Text("Upload subtitle file") }
                TextButton(onClick = onAppearance) { Text("Subtitle appearance") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    }
}

@Composable
private fun SettingsPanel(
    state: com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlaybackState,
    seekInterval: Int,
    onSeekInterval: (Int) -> Unit,
    sleepMinutes: Int,
    onSleepMinutes: (Int) -> Unit,
    backgroundPlayback: Boolean,
    onBackgroundPlaybackChange: (Boolean) -> Unit,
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
            Text("Playback Settings", color = Color.White, style = MaterialTheme.typography.titleMedium)
            TabRow(selectedTabIndex = tab) {
                listOf("General", "Video", "Audio", "Custom Filters").forEachIndexed { index, label ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) })
                }
            }
            Spacer(Modifier.size(12.dp))
            when (tab) {
                0 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Seek step (the −/+ buttons and J/L keys)", color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlayerSettings.SEEK_INTERVAL_CHOICES.forEach { seconds ->
                            FilterChip(
                                selected = seekInterval == seconds,
                                onClick = { onSeekInterval(seconds) },
                                label = { Text("${seconds}s") }
                            )
                        }
                    }
                    Text("Sleep timer", color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 15, 30, 45, 60).forEach { minutes ->
                            FilterChip(
                                selected = sleepMinutes == minutes,
                                onClick = { onSleepMinutes(minutes) },
                                label = { Text(if (minutes == 0) "Off" else "${minutes}m") }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Background playback", color = Color.White, modifier = Modifier.weight(1f))
                        Switch(checked = backgroundPlayback, onCheckedChange = onBackgroundPlaybackChange)
                    }
                }
                1 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Decoder: ${state.hwdec.ifBlank { "starting" }} · " +
                            "${state.videoWidth}x${state.videoHeight} ${state.videoCodec}",
                        color = Color.White
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Stats overlay", color = Color.White, modifier = Modifier.weight(1f))
                        TextButton(onClick = { engine.toggleStats() }) { Text("Toggle") }
                    }
                    Text(
                        "Subtitle appearance",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Use player defaults", color = Color.White, modifier = Modifier.weight(1f))
                        Switch(
                            checked = appearance.useSystemDefaults,
                            onCheckedChange = { onAppearance(appearance.copy(useSystemDefaults = it)) }
                        )
                    }
                    Text("Text size ${(appearance.textScale * 100).toInt()}%", color = Color.White)
                    Slider(
                        value = appearance.textScale,
                        onValueChange = { onAppearance(appearance.copy(textScale = it)) },
                        valueRange = 0.5f..2.5f
                    )
                    Text("Background opacity ${(appearance.backgroundOpacity * 100).toInt()}%", color = Color.White)
                    Slider(
                        value = appearance.backgroundOpacity,
                        onValueChange = {
                            onAppearance(appearance.copy(backgroundOpacity = it, useSystemDefaults = false))
                        },
                        valueRange = 0f..1f
                    )
                    Text("Position", color = Color.White)
                    Slider(
                        value = appearance.verticalPosition,
                        onValueChange = { onAppearance(appearance.copy(verticalPosition = it)) },
                        valueRange = 0.08f..0.92f
                    )
                }
                2 -> AudioTab(engine = engine)
                3 -> FiltersTab(state = state, engine = engine)
            }
            Row {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Close") }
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
            Text("Volume leveling (loudnorm)", color = Color.White, modifier = Modifier.weight(1f))
            Switch(
                checked = leveling,
                onCheckedChange = { enabled ->
                    leveling = enabled
                    engine.setLoudnessNormalization(enabled)
                }
            )
        }
        Text("Volume can be raised to 150% from the volume slider.", color = Color.White.copy(alpha = 0.7f))
        Text("Audio sync ${"%.2f".format(audioDelay)}s", color = Color.White)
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
    var status by remember { mutableStateOf("") }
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
                        " (needs measured hardware-decode headroom)"
                    } else "",
                    color = if (enabled) Color.White else Color.White.copy(alpha = 0.45f)
                )
            }
        }
        if (customFiles.isNotEmpty()) {
            Text("Custom shaders in your shaders folder", color = Color.White.copy(alpha = 0.7f))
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
            "Drop .glsl files into ${userShadersDir.absolutePath} to add your own.",
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.labelMedium
        )
        Row {
            TextButton(onClick = {
                val plan = buildShaderPlan(preset, selectedCustom.value.sorted(), dirs)
                engine.applyShaders(plan)
                status = when {
                    plan.missing.isNotEmpty() ->
                        "Not installed, skipped: ${plan.missing.joinToString()}"
                    plan.isEmpty -> "Shaders off"
                    else -> "Applied ${plan.files.size} shader(s)"
                }
            }) { Text("Apply") }
            if (status.isNotBlank()) {
                Text(status, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}
