package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.drdisagree.teledrive.desktop.resources.Res
import com.drdisagree.teledrive.desktop.resources.player_close_player
import com.drdisagree.teledrive.desktop.resources.player_next
import com.drdisagree.teledrive.desktop.resources.player_open_player
import com.drdisagree.teledrive.desktop.resources.player_play_pause
import com.drdisagree.teledrive.desktop.resources.player_previous
import com.drdisagree.teledrive.desktop.resources.player_stop_playback
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.desktop.media.player.audio.CoverArtStore
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.audioGlyphPlaying
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * The shell's mini player (spec §7.4): while a song is playing in the
 * background, this bar is how the user reaches it again — title and
 * cover, play/pause, next/previous, instant volume, an expand action
 * that reopens the full player surface, and the explicit stop that
 * ends the session. It renders nothing when no session exists.
 */
@Composable
fun MiniAudioPlayer(modifier: Modifier = Modifier) {
    val service = AudioPlaybackService.instance
    val session by service.session.collectAsState()
    val engineState by service.engineState.collectAsState()
    val intendedPaused by service.intendedPaused.collectAsState()
    // Queue-end / first-song word in the subtitle slot (slice
    // 5): a dead next press here says why, same as the face.
    val audioNotice by service.notice.collectAsState()
    var shownNotice by remember { mutableStateOf<String?>(null) }
    // A notice from before this surface mounted is stale news.
    var seenNoticeSeq by remember {
        androidx.compose.runtime.mutableLongStateOf(
            audioNotice?.seq ?: 0L
        )
    }
    LaunchedEffect(audioNotice?.seq) {
        val notice = audioNotice ?: return@LaunchedEffect
        if (notice.seq == seenNoticeSeq) return@LaunchedEffect
        seenNoticeSeq = notice.seq
        shownNotice = notice.message
        kotlinx.coroutines.delay(2_500)
        if (shownNotice == notice.message) shownNotice = null
    }
    // One control set at a time (field-test problem 20): while a
    // full player surface is open, this pill stands down instead
    // of overlapping its bottom bar.
    val fullPlayerSurfaces by service.fullPlayerSurfaces.collectAsState()
    val current = session.currentItem
    var expanded by remember { mutableStateOf(false) }
    var volumeUi by remember { mutableIntStateOf(100) }
    var volumeDragging by remember { mutableStateOf(false) }
    // Local drag Float (2.1.12 flicker + release snap): the
    // thumb follows this while dragging and after release
    // until the engine echo reaches the released value, so
    // letting go never snaps back to a stale engine Int.
    var volumeDrag by remember { mutableStateOf<Float?>(null) }
    var volumeLastEmitted by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(engineState.volume, volumeDragging) {
        if (!volumeDragging) {
            volumeUi = engineState.volume
            val released = volumeLastEmitted
            if (released == null ||
                engineState.volume == released
            ) {
                volumeDrag = null
                volumeLastEmitted = null
            }
        }
    }
    // Safety: a lost echo must not pin the thumb forever.
    LaunchedEffect(volumeDragging) {
        if (!volumeDragging && volumeDrag != null) {
            kotlinx.coroutines.delay(1_500L)
            if (!volumeDragging) {
                volumeDrag = null
                volumeLastEmitted = null
                volumeUi = engineState.volume
            }
        }
    }
    val thumbnailStore = koinInject<ThumbnailStore>()
    val storagePaths = koinInject<AppStoragePaths>()
    val coverBytes by produceState<ByteArray?>(null, current?.fileId) {
        // Never keep the previous song's art under the new title
        // while this song's art loads.
        value = null
        value = current?.fileId?.let { fileId ->
            withContext(Dispatchers.IO) {
                CoverArtStore(storagePaths.filesDir).load(fileId)
                    ?: runCatching { thumbnailStore.thumbnailBytes(fileId) }.getOrNull()
            }
        }
    }

    // Same one token set as the full face and the video player
    // (2.1.11): the Player look drives panel/icon/accent here
    // too; text stays neutral, the cover never recolours
    // controls.
    val settingsRepository = koinInject<SettingsRepository>()
    val lookPrefs by settingsRepository.preferences
        .collectAsState(initial = null)
    // F5: expanded-from-mini toggle reads/writes local state
    // synchronously; closing immediately cannot read stale OFF.
    val backgroundToggle = rememberBackgroundToggleState(
        lookPrefs?.backgroundPlayback ?: false
    )
    val appDark = MaterialTheme.colorScheme.background.let {
        (0.299f * it.red + 0.587f * it.green + 0.114f * it.blue) < 0.5f
    }
    val tokens = AudioPlayerTokens.from(
        MaterialTheme.colorScheme,
        com.drdisagree.teledrive.domain.model.playerChromeTokens(
            theme = lookPrefs?.playerTheme
                ?: com.drdisagree.teledrive.domain.model
                    .PlayerTheme.AUTO,
            iconColor = lookPrefs?.playerIconColor
                ?: com.drdisagree.teledrive.domain.model
                    .PlayerIconColor.THEME_DEFAULT,
            customIconArgb = com.drdisagree.teledrive.domain.model
                .PlayerCustomColorsCodec.parse(
                    lookPrefs?.playerCustomColors.orEmpty()
                )["dark.icon"],
            backing = lookPrefs?.playerBackingStrength
                ?: com.drdisagree.teledrive.domain.model
                    .PlayerBackingStrength.SOFT,
            appDark = appDark
        )
    )

    if (session.hasSession && current != null &&
        fullPlayerSurfaces == 0 && !expanded
    ) {
      // R1 audit: hover/default colour = panel foreground.
      androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.material3.LocalContentColor provides
            tokens.content
      ) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tokens.sheetContainer)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (coverBytes != null) {
                    AsyncImage(
                        model = coverBytes,
                        contentDescription = current.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    ChromeIcon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = tokens.iconMuted, halo = tokens.halo
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // Engine tags/position/duration only dress this
                // song once the engine has proven it switched to
                // it (same atomic rule as the full face).
                val engineOwnsSong = session.engineConfirmed &&
                    session.engineFileId == current.fileId
                val loadError = session.loadError
                Text(
                    text = loadError?.message ?: shownNotice ?: ((if (engineOwnsSong) {
                        engineState.mediaArtist
                    } else {
                        ""
                    }).takeIf { it.isNotBlank() }?.plus(" · ") ?: "") +
                        "${Formatters.duration(
                            if (engineOwnsSong) {
                                engineState.positionMs
                            } else {
                                0L
                            }
                        )} / " +
                            Formatters.duration(
                                (if (engineOwnsSong) {
                                    engineState.durationMs
                                } else {
                                    0L
                                }).takeIf { it > 0 } ?: current.durationMs
                            ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (loadError != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        tokens.muted
                    },
                    maxLines = if (loadError != null) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (loadError != null) {
                    Row {
                        TextButton(
                            onClick = { service.retryFailedTrack() }
                        ) { Text("Retry", color = tokens.accentText) }
                        if (loadError.hasNext) {
                            TextButton(
                                onClick = {
                                    service.skipFailedTrack()
                                }
                            ) {
                                Text("Skip", color = tokens.accentText)
                            }
                        }
                    }
                }
                // Armed sleep timer stays visible here too,
                // counting down (Android behaviour).
                if (session.sleepTimer != SleepTimer.Off) {
                    var sleepNowMs by remember(session.sleepDeadlineMs) {
                        androidx.compose.runtime.mutableLongStateOf(
                            System.currentTimeMillis()
                        )
                    }
                    LaunchedEffect(session.sleepDeadlineMs) {
                        while (true) {
                            sleepNowMs = System.currentTimeMillis()
                            kotlinx.coroutines.delay(1_000)
                        }
                    }
                    SleepTimerDisplay.label(
                        session.sleepTimer,
                        session.sleepDeadlineMs,
                        sleepNowMs
                    )?.let { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accentText,
                            maxLines = 1
                        )
                    }
                }
            }
            SlimIconButton(
                tooltip = stringResource(Res.string.player_previous),
                onClick = { service.previous() }) {
                ChromeIcon(Icons.Filled.SkipPrevious, contentDescription = stringResource(Res.string.player_previous), tint = tokens.icon, halo = tokens.halo)
            }
            PlayCircleButton(
                playing = audioGlyphPlaying(
                        paused = engineState.paused,
                        idle = engineState.idle,
                        intendedPaused = intendedPaused,
                        finished = session.finished
                    ),
                loading = !session.finished &&
                    (!(session.engineConfirmed &&
                        session.engineFileId == current.fileId) ||
                        engineState.pausedForCache),
                accent = tokens.accent,
                onAccent = tokens.onAccent,
                accentEdge = tokens.accentEdge,
                tooltip = stringResource(Res.string.player_play_pause),
                onClick = { service.togglePlay() }
            )
            SlimIconButton(
                tooltip = stringResource(Res.string.player_next),
                onClick = { service.next() }) {
                ChromeIcon(Icons.Filled.SkipNext, contentDescription = stringResource(Res.string.player_next), tint = tokens.icon, halo = tokens.halo)
            }
            Slider(
                value = sliderDisplayValue(
                    volumeDrag, volumeUi.toFloat()
                ),
                onValueChange = { value ->
                    volumeDragging = true
                    volumeDrag = value
                    val quantized = quantizeSliderEmission(
                        value, volumeLastEmitted,
                        0f..MAX_PLAYER_VOLUME.toFloat()
                    )
                    if (quantized != null) {
                        volumeLastEmitted = quantized
                        volumeUi = quantized
                        service.setVolume(quantized)
                    }
                },
                onValueChangeFinished = {
                    // Keep volumeDrag until the engine echo
                    // lands (release snap fix above).
                    volumeDragging = false
                },
                valueRange = 0f..MAX_PLAYER_VOLUME.toFloat(),
                thumb = {
                    ChromeSliderThumb(tokens.accent, tokens.accentEdge)
                },
                track = { sliderState ->
                    ChromeSliderTrack(
                        fraction = sliderFillFraction(
                            sliderState.value,
                            sliderState.valueRange.start,
                            sliderState.valueRange.endInclusive
                        ),
                        accent = tokens.accent,
                        edge = tokens.accentEdge,
                        trackColor = tokens.seekTrack
                    )
                },
                modifier = Modifier.width(120.dp).height(24.dp)
            )
            Text(
                text = "${sliderDisplayValue(volumeDrag, volumeUi.toFloat()).let { kotlin.math.round(it).toInt() }}%",
                style = MaterialTheme.typography.labelMedium,
                color = tokens.content,
                modifier = Modifier.width(48.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            SlimIconButton(
                tooltip = stringResource(Res.string.player_open_player),
                onClick = { expanded = true }) {
                ChromeIcon(Icons.Filled.OpenInFull, contentDescription = stringResource(Res.string.player_open_player), tint = tokens.icon, halo = tokens.halo)
            }
            SlimIconButton(
                tooltip = stringResource(Res.string.player_stop_playback),
                onClick = { service.stop() }) {
                ChromeIcon(Icons.Filled.Close, contentDescription = stringResource(Res.string.player_stop_playback), tint = tokens.icon, halo = tokens.halo)
            }
        }
      }
    }

    if (expanded && current != null) {
        Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                MpvAudioPlayer(
                    fileId = current.fileId,
                    title = current.title,
                    queueItems = session.queue,
                    startIndex = session.currentIndex,
                    modifier = Modifier.fillMaxSize(),
                    // The shared background-playback toggle
                    // (2.1.11 fix): without this the expanded
                    // face defaulted to OFF, so closing it
                    // stopped the song even with the toggle ON
                    // and the bottom bar still standing. ON +
                    // close keeps playing in the bottom bar;
                    // only closing the bar itself (or OFF +
                    // close) stops.
                    backgroundPlayback =
                        backgroundToggle.effective,
                    onBackgroundPlaybackChange = { enabled ->
                        // F5: local state first, synchronously.
                        backgroundToggle.onToggle(enabled)
                        kotlinx.coroutines.CoroutineScope(
                            kotlinx.coroutines.Dispatchers.IO
                        ).launch {
                            settingsRepository.update {
                                it.copy(
                                    backgroundPlayback = enabled
                                )
                            }
                        }
                    },
                    // The dialog's close button owns the top strip;
                    // the face reserves it like the preview header.
                    topReserveDp = 56
                )
                SlimIconButton(
                    tooltip = stringResource(Res.string.player_close_player),
                    onClick = { expanded = false },
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                ) {
                    ChromeIcon(Icons.Filled.Close, contentDescription = stringResource(Res.string.player_close_player), tint = tokens.icon, halo = tokens.halo)
                }
            }
        }
    }
}
