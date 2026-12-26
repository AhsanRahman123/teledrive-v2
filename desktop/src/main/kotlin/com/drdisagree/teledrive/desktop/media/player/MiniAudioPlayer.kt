package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Pause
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
 * 2.1.16 mini seek honesty: the bar may seek only once the engine
 * has proven it switched to this song (seeking earlier would seek
 * the previous song), and only with a known duration — the item's
 * duration backs up a not-yet-reported engine total, as the
 * subtitle already shows.
 */
internal fun miniAudioSeekDurationMs(
    engineOwnsSong: Boolean,
    engineDurationMs: Long,
    itemDurationMs: Long
): Long = when {
    engineOwnsSong && engineDurationMs > 0L -> engineDurationMs
    itemDurationMs > 0L -> itemDurationMs
    else -> 0L
}

internal fun miniAudioSeekEnabled(
    engineOwnsSong: Boolean,
    engineDurationMs: Long,
    itemDurationMs: Long
): Boolean = engineOwnsSong &&
    miniAudioSeekDurationMs(engineOwnsSong, engineDurationMs, itemDurationMs) > 0L

/**
 * The shell's mini player (spec §7.4): while a song is playing in the
 * background, this bar is how the user reaches it again — title and
 * cover, play/pause, next/previous, a draggable seek bar (2.1.16,
 * replacing the volume slider on Pranto's order; the full player
 * keeps volume), an expand action that reopens the full player
 * surface, and the explicit stop that ends the session. It renders
 * nothing when no session exists.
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
    // (x) hide (2.1.24, vc269): hides only this bar for the
    // session; playback continues and the Now Playing pill
    // below is the clear way back. Distinct from Stop, which
    // ends the session. A new session (stop, then play again)
    // starts with the bar shown.
    var sessionHidden by remember { mutableStateOf(false) }
    LaunchedEffect(session.hasSession) {
        if (!session.hasSession) sessionHidden = false
    }
    // Dynamic island (2.1.24): collapsed pill by default, tap
    // expands the card, auto-collapse after idle. Session end
    // resets to the pill.
    var islandExpanded by remember { mutableStateOf(false) }
    // 2.1.25: any island control touch restarts the
    // auto-collapse clock — the card must not fold away
    // mid-use 6 s after expanding while he is clicking.
    var islandTouched by remember {
        androidx.compose.runtime.mutableIntStateOf(0)
    }
    LaunchedEffect(session.hasSession) {
        if (!session.hasSession) islandExpanded = false
    }
    // Point 9: expanded-from-mini never outlives its session.
    LaunchedEffect(session.hasSession, current?.fileId) {
        if (miniExpandedResets(
                hasSession = session.hasSession,
                hasCurrent = current != null
            )
        ) {
            expanded = false
        }
    }
    // 2.1.16 mini seek: the full player's drag contract — drag
    // moves thumb/readout only, release issues one seek, Esc
    // cancels. Reset per song so a drag never carries over.
    val seekDrag = remember(current?.fileId) { SeekDragController() }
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

    // Same one token set as the full face (2.1.11/2.1.19):
    // cover accent when adapt-to-artwork is on, text neutral.
    val coverAverage = remember(coverBytes) {
        coverBytes?.let { CoverColour.average(it) }
    }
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
        ),
        coverAverage = coverAverage,
        adaptToArtwork =
            lookPrefs?.adaptColorsToArtwork != false
    )

    val settingsShown = lookPrefs?.showAudioMiniBar ?: true
    val face = miniBarFace(
        settingsShown = settingsShown,
        sessionHidden = sessionHidden,
        hasSession = session.hasSession && current != null,
        fullPlayerOpen = fullPlayerSurfaces > 0 || expanded
    )
    if (face == MiniBarFace.RETURN_PILL && current != null) {
        // Audio mini bar hidden in Settings: the song keeps
        // playing and this small pill is the obvious way back.
        Row(
            modifier = modifier.fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End
        ) {
            Row(
                modifier = Modifier.clip(RoundedCornerShape(999.dp))
                    .background(tokens.sheetContainer)
                    .heightIn(min = 44.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Now playing"
                    }
                    .clickable(role = Role.Button) {
                        if (miniReturnPillRestoresBar(
                                settingsShown, sessionHidden
                            )
                        ) {
                            sessionHidden = false
                        } else {
                            expanded = true
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChromeIcon(
                    Icons.Filled.PlayArrow, contentDescription = null,
                    tint = tokens.accent, halo = tokens.halo
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Now Playing",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.content, maxLines = 1
                )
            }
        }
    }
    if (face == MiniBarFace.BAR && current != null) {
      // R1 audit: hover/default colour = panel foreground.
      androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.material3.LocalContentColor provides
            tokens.content
      ) {
        // Engine tags/position/duration only dress this song once
        // the engine has proven it switched to it (same atomic
        // rule as the full face); the seek bar obeys it too.
        val engineOwnsSong = session.engineConfirmed &&
            session.engineFileId == current.fileId
        val seekDurationMs = miniAudioSeekDurationMs(
            engineOwnsSong = engineOwnsSong,
            engineDurationMs = engineState.durationMs,
            itemDurationMs = current.durationMs
        )
        val seekEnabled = miniAudioSeekEnabled(
            engineOwnsSong = engineOwnsSong,
            engineDurationMs = engineState.durationMs,
            itemDurationMs = current.durationMs
        )
        val livePositionMs = if (engineOwnsSong) {
            engineState.positionMs
        } else {
            0L
        }
        // Auto-collapse the expanded card after idle; a seek
        // drag in flight holds it open.
        LaunchedEffect(
            islandExpanded, seekDrag.dragging, islandTouched
        ) {
            if (islandExpanded && !seekDrag.dragging) {
                kotlinx.coroutines.delay(ISLAND_AUTO_COLLAPSE_MS)
                islandExpanded = false
            }
        }
        if (!islandExpanded) {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(tokens.sheetContainer)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Expand island"
                    }
                    .clickable(role = Role.Button) {
                        islandTouched++
                        islandExpanded = true
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(28.dp)
                        .clip(RoundedCornerShape(999.dp)),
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
                            Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = tokens.iconMuted,
                            halo = tokens.halo
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                // Sleep timer counts down on the island pill
                // too, like in the app.
                if (session.sleepTimer != SleepTimer.Off) {
                    var pillSleepNowMs by remember(
                        session.sleepDeadlineMs
                    ) {
                        androidx.compose.runtime
                            .mutableLongStateOf(
                                System.currentTimeMillis()
                            )
                    }
                    LaunchedEffect(session.sleepDeadlineMs) {
                        while (true) {
                            pillSleepNowMs =
                                System.currentTimeMillis()
                            kotlinx.coroutines.delay(1_000)
                        }
                    }
                    SleepTimerDisplay.label(
                        session.sleepTimer,
                        session.sleepDeadlineMs,
                        pillSleepNowMs
                    )?.let { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography
                                .labelSmall,
                            color = tokens.accentText,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                }
                val pillPlaying = audioGlyphPlaying(
                    paused = engineState.paused,
                    idle = engineState.idle,
                    intendedPaused = intendedPaused,
                    finished = session.finished
                )
                if (pillPlaying) {
                    IslandEqBars(color = tokens.accent)
                    Spacer(Modifier.width(8.dp))
                }
                SlimIconButton(
                    tooltip = stringResource(
                        Res.string.player_play_pause
                    ),
                    onClick = {
                        islandTouched++
                        service.togglePlay()
                    }
                ) {
                    ChromeIcon(
                        if (pillPlaying) {
                            Icons.Filled.Pause
                        } else {
                            Icons.Filled.PlayArrow
                        },
                        contentDescription = stringResource(
                            Res.string.player_play_pause
                        ),
                        tint = tokens.icon, halo = tokens.halo
                    )
                }
            }
        } else BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
          // 2.1.25 compact card: below 520dp (narrow window /
          // interface scale) the fixed transport row squeezed
          // the title to garble and clipped buttons off the
          // right edge. Transport moves to its own centred
          // row; title keeps readable width at every size.
          val islandCompact = maxWidth < 520.dp
          Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(tokens.sheetContainer)
                .padding(horizontal = 12.dp, vertical = 6.dp)
          ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Open player"
                    }
                    .clickable(role = Role.Button) {
                        islandTouched++
                        expanded = true
                    },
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
                        Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = tokens.iconMuted, halo = tokens.halo
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Open player"
                    }
                    .clickable(role = Role.Button) {
                        islandTouched++
                        expanded = true
                    }
            ) {
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.content,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val loadError = session.loadError
                Text(
                    text = loadError?.message ?: shownNotice ?: ((if (engineOwnsSong) {
                        engineState.mediaArtist
                    } else {
                        ""
                    }).takeIf { it.isNotBlank() }?.plus(" · ") ?: "") +
                        "${Formatters.duration(
                            // Dragging: the readout follows the
                            // finger, like the full player.
                            seekDrag.targetMs ?: livePositionMs
                        )} / " +
                            if (seekDurationMs > 0L) {
                                Formatters.duration(seekDurationMs)
                            } else {
                                "--:--"
                            },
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
            if (!islandCompact) {
            SlimIconButton(
                tooltip = stringResource(Res.string.player_previous),
                onClick = { islandTouched++; service.previous() }) {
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
                onClick = { islandTouched++; service.togglePlay() }
            )
            SlimIconButton(
                tooltip = stringResource(Res.string.player_next),
                onClick = { islandTouched++; service.next() }) {
                ChromeIcon(Icons.Filled.SkipNext, contentDescription = stringResource(Res.string.player_next), tint = tokens.icon, halo = tokens.halo)
            }
            SlimIconButton(
                tooltip = stringResource(Res.string.player_open_player),
                onClick = { islandTouched++; expanded = true }) {
                ChromeIcon(Icons.Filled.OpenInFull, contentDescription = stringResource(Res.string.player_open_player), tint = tokens.icon, halo = tokens.halo)
            }
            }
            SlimIconButton(
                tooltip = "Collapse island",
                onClick = { islandExpanded = false }) {
                ChromeIcon(Icons.Filled.ExpandLess, contentDescription = "Collapse island", tint = tokens.icon, halo = tokens.halo)
            }
            SlimIconButton(
                tooltip = "Hide mini player",
                onClick = {
                    sessionHidden = true
                    islandExpanded = false
                }) {
                ChromeIcon(Icons.Filled.VisibilityOff, contentDescription = "Hide mini player", tint = tokens.icon, halo = tokens.halo)
            }
            SlimIconButton(
                tooltip = stringResource(Res.string.player_stop_playback),
                onClick = { service.stop() }) {
                ChromeIcon(Icons.Filled.Close, contentDescription = stringResource(Res.string.player_stop_playback), tint = tokens.icon, halo = tokens.halo)
            }
          }
          if (islandCompact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    androidx.compose.foundation.layout.Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SlimIconButton(
                    tooltip = stringResource(Res.string.player_previous),
                    onClick = { islandTouched++; service.previous() }) {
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
                    onClick = { islandTouched++; service.togglePlay() }
                )
                SlimIconButton(
                    tooltip = stringResource(Res.string.player_next),
                    onClick = { islandTouched++; service.next() }) {
                    ChromeIcon(Icons.Filled.SkipNext, contentDescription = stringResource(Res.string.player_next), tint = tokens.icon, halo = tokens.halo)
                }
                SlimIconButton(
                    tooltip = stringResource(Res.string.player_open_player),
                    onClick = { islandTouched++; expanded = true }) {
                    ChromeIcon(Icons.Filled.OpenInFull, contentDescription = stringResource(Res.string.player_open_player), tint = tokens.icon, halo = tokens.halo)
                }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Slider(
                value = (seekDrag.targetMs ?: livePositionMs)
                    .coerceIn(0L, seekDurationMs.coerceAtLeast(0L))
                    .toFloat(),
                onValueChange = { value ->
                    // Drag: thumb/readout only, no scrub seeks
                    // (the full player's 2.1.11 contract).
                    islandTouched++
                    if (seekEnabled) seekDrag.onDrag(value.toLong())
                },
                onValueChangeFinished = {
                    // Release: one seek to the released position;
                    // a cancelled drag seeks nowhere. Tap is
                    // change+finish, landing at the tapped spot.
                    seekDrag.onRelease()?.let {
                        service.seekTo(it)
                    }
                },
                valueRange = 0f..seekDurationMs.coerceAtLeast(1L).toFloat(),
                enabled = seekEnabled,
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
                modifier = Modifier.weight(1f).height(24.dp)
                    .semantics { contentDescription = "Seek" }
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            event.key == Key.Escape &&
                            seekDrag.dragging
                        ) {
                            seekDrag.onCancel()
                            true
                        } else {
                            false
                        }
                    }
            )
            Slider(
                value = engineState.volume
                    .coerceIn(0, MAX_PLAYER_VOLUME).toFloat(),
                onValueChange = { value ->
                    islandTouched++
                    service.setVolume(
                        value.toInt()
                            .coerceIn(0, MAX_PLAYER_VOLUME)
                    )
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
                modifier = Modifier.width(90.dp).height(24.dp)
                    .semantics { contentDescription = "Volume" }
            )
          }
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
                // Header count parity (2.1.25): expanded from
                // the island, the queue position stays visible
                // like every preview header.
                if (session.queue.size > 1) {
                    Text(
                        text = "${session.currentIndex + 1}/" +
                            "${session.queue.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.content,
                        modifier = Modifier.align(Alignment.TopStart)
                            .padding(16.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(tokens.sheetContainer)
                            .padding(
                                horizontal = 10.dp, vertical = 4.dp
                            )
                    )
                }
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
