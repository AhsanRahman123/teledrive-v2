package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.drdisagree.teledrive.desktop.resources.Res
import com.drdisagree.teledrive.desktop.resources.player_kind_instrumental
import com.drdisagree.teledrive.desktop.resources.player_looking_lyrics
import com.drdisagree.teledrive.desktop.resources.player_no_lyrics_yet
import com.drdisagree.teledrive.desktop.resources.player_song_unplayable
import com.drdisagree.teledrive.desktop.resources.player_track_instrumental
import com.drdisagree.teledrive.desktop.resources.player_back
import com.drdisagree.teledrive.desktop.resources.player_delete_named
import com.drdisagree.teledrive.desktop.resources.player_delete_preset
import com.drdisagree.teledrive.desktop.resources.player_earlier
import com.drdisagree.teledrive.desktop.resources.player_effects_karaoke
import com.drdisagree.teledrive.desktop.resources.player_forward
import com.drdisagree.teledrive.desktop.resources.player_karaoke
import com.drdisagree.teledrive.desktop.resources.player_karaoke_cache
import com.drdisagree.teledrive.desktop.resources.player_later
import com.drdisagree.teledrive.desktop.resources.player_loudness
import com.drdisagree.teledrive.desktop.resources.player_lyrics
import com.drdisagree.teledrive.desktop.resources.player_lyrics_improve
import com.drdisagree.teledrive.desktop.resources.player_lyrics_nudge
import com.drdisagree.teledrive.desktop.resources.player_lyrics_searching
import com.drdisagree.teledrive.desktop.resources.player_move_down
import com.drdisagree.teledrive.desktop.resources.player_move_up
import com.drdisagree.teledrive.desktop.resources.player_next
import com.drdisagree.teledrive.desktop.resources.player_no_playlists
import com.drdisagree.teledrive.desktop.resources.player_pitch
import com.drdisagree.teledrive.desktop.resources.player_play_pause
import com.drdisagree.teledrive.desktop.resources.player_playlist_name
import com.drdisagree.teledrive.desktop.resources.player_playlists
import com.drdisagree.teledrive.desktop.resources.player_podcast_controls
import com.drdisagree.teledrive.desktop.resources.player_prepare_karaoke
import com.drdisagree.teledrive.desktop.resources.player_previous
import com.drdisagree.teledrive.desktop.resources.player_queue
import com.drdisagree.teledrive.desktop.resources.player_quick_karaoke
import com.drdisagree.teledrive.desktop.resources.player_rate_value
import com.drdisagree.teledrive.desktop.resources.player_remove_from_queue
import com.drdisagree.teledrive.desktop.resources.player_off
import com.drdisagree.teledrive.desktop.resources.player_minutes_value
import com.drdisagree.teledrive.desktop.resources.player_repeat
import com.drdisagree.teledrive.desktop.resources.player_restart
import com.drdisagree.teledrive.desktop.resources.player_resumed_at
import com.drdisagree.teledrive.desktop.resources.player_sleep_end_of_track
import com.drdisagree.teledrive.desktop.resources.player_sleep_timer
import com.drdisagree.teledrive.desktop.resources.player_save
import com.drdisagree.teledrive.desktop.resources.player_save_queue
import com.drdisagree.teledrive.desktop.resources.player_save_sound_as
import com.drdisagree.teledrive.desktop.resources.player_shuffle
import com.drdisagree.teledrive.desktop.resources.player_sound
import com.drdisagree.teledrive.desktop.resources.player_uvr_explainer
import com.drdisagree.teledrive.desktop.resources.player_vocal_tier_balanced
import com.drdisagree.teledrive.desktop.resources.player_vocal_tier_light
import com.drdisagree.teledrive.desktop.resources.player_vocal_tier_quality
import com.drdisagree.teledrive.desktop.resources.player_volume
import com.drdisagree.teledrive.desktop.resources.player_wrong_song
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.desktop.media.player.audio.AudioEffectPreset
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaylistStore
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPresetStore
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.media.player.audio.LyricLine
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsDocument
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsKind
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsParser
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsResolution
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSelector
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsService
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSourceIds
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsStore
import com.drdisagree.teledrive.desktop.media.player.audio.TrackMetadata
import com.drdisagree.teledrive.desktop.media.player.audio.VocalCache
import com.drdisagree.teledrive.desktop.media.player.audio.VocalRemovalService
import com.drdisagree.teledrive.desktop.media.player.audio.VocalTier
import com.drdisagree.teledrive.desktop.media.player.audio.estimateWordTimings
import com.drdisagree.teledrive.desktop.media.player.mpv.RepeatMode
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

private enum class AudioPanel { NONE, LYRICS, QUEUE, EFFECTS }

/**
 * The Phase 5 audio player (Limusic form, spec Part 7): cover-adaptive
 * face, the current lyric line under the cover, full word-by-word
 * lyrics a click away, queue panel, effects, and the instant-controls
 * rule throughout — volume (to 200%, with the percentage shown), seek
 * and speed act the moment they are moved.
 *
 * Playback itself lives in [AudioPlaybackService]; this surface is a
 * view onto it, so closing the surface never stops the song.
 */
@Composable
internal fun MpvAudioPlayer(
    fileId: String,
    title: String,
    queueItems: List<AudioQueueItem>,
    startIndex: Int,
    modifier: Modifier = Modifier
) {
    val service = AudioPlaybackService.instance
    val session by service.session.collectAsState()
    val engineState by service.engineState.collectAsState()
    val storagePaths = koinInject<AppStoragePaths>()
    val thumbnailStore = koinInject<ThumbnailStore>()
    val settingsRepository = koinInject<SettingsRepository>()
    val scope = rememberCoroutineScope()

    val lyricsStore = remember { LyricsStore(storagePaths.filesDir) }
    val lyricsService = remember { LyricsService(lyricsStore) }
    val presetStore = remember { AudioPresetStore() }
    val playlistStore = remember { AudioPlaylistStore() }
    val maxCacheMb by remember {
        settingsRepository.preferences
    }.collectAsState(initial = null)
    val vocalService = remember(maxCacheMb) {
        VocalRemovalService(
            cache = VocalCache(
                File(storagePaths.cacheDir, "vocal"),
                capBytes = (maxCacheMb?.maxCacheSizeMb ?: 1024).toLong() * 1024 * 1024
            ),
            modelsDir = File(storagePaths.filesDir, "uvr-models")
        )
    }
    // The separator works from downloaded local copies: hand it the
    // queue's local paths (streamed-only songs answer null and their
    // jobs say they need downloading first).
    LaunchedEffect(queueItems) {
        val localPaths = queueItems.associate { it.fileId to it.localPath }
        vocalService.localFileResolver = { fileId ->
            localPaths[fileId]?.let(::File)?.takeIf { it.isFile }
        }
    }

    // Hand the folder sequence to the service (workstream A remainder):
    // opening a song from a folder plays the folder's songs, in order.
    LaunchedEffect(queueItems.map { it.fileId }, fileId) {
        val current = session.currentItem
        val sameQueue = session.queue.map { it.fileId } == queueItems.map { it.fileId }
        if (!sameQueue || current?.fileId != fileId) {
            service.playQueue(queueItems, startIndex)
        }
    }

    val currentItem = session.currentItem
    val currentFileId = currentItem?.fileId ?: fileId
    val currentTitle = currentItem?.title ?: title

    // Cover bytes + the adaptive colour drawn from them (Part 11.3:
    // cover-adaptive presentation, computed once per cover).
    val coverBytes by produceState<ByteArray?>(null, currentFileId) {
        value = withContext(Dispatchers.IO) {
            runCatching { thumbnailStore.thumbnailBytes(currentFileId) }.getOrNull()
        }
    }
    val coverColor by produceState<Color?>(null, coverBytes) {
        value = withContext(Dispatchers.Default) { CoverColour.dominant(coverBytes) }
    }

    // Lyrics for the playing song.
    var resolution by remember(currentFileId) { mutableStateOf<LyricsResolution?>(null) }
    var chosenDocument by remember(currentFileId) { mutableStateOf<LyricsDocument?>(null) }
    var nudgeMs by remember(currentFileId) { mutableLongStateOf(lyricsStore.timingOffsetMs(currentFileId)) }
    LaunchedEffect(currentFileId) {
        resolution = null
        chosenDocument = null
        val meta = TrackMetadata.fromFileName(
            currentTitle,
            durationMs = currentItem?.durationMs ?: 0L
        )
        val resolved = withContext(Dispatchers.IO) {
            runCatching { lyricsService.resolve(currentFileId, meta) }.getOrNull()
        }
        resolution = resolved
        chosenDocument = resolved?.document
    }
    val rawDocument = chosenDocument
    val displayDocument = remember(rawDocument, engineState.durationMs) {
        rawDocument?.let { doc ->
            if (doc.kind == LyricsKind.LINE) {
                estimateWordTimings(doc, engineState.durationMs)
            } else {
                doc
            }
        }
    }
    val effectiveOffsetMs = (rawDocument?.fileOffsetMs ?: 0L) + nudgeMs
    val activeLineIndex = displayDocument?.activeLineIndex(
        engineState.positionMs, effectiveOffsetMs
    ) ?: -1
    val activeLine = displayDocument?.lines?.getOrNull(activeLineIndex)

    var panel by remember { mutableStateOf(AudioPanel.NONE) }
    var showSourcePicker by remember { mutableStateOf(false) }
    var showRematch by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableStateOf<Long?>(null) }
    var volumeUi by remember { mutableIntStateOf(100) }
    var volumeTouched by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    LaunchedEffect(engineState.volume) { if (!volumeTouched) volumeUi = engineState.volume }

    val seekStepMs = if (session.podcastMode) 15_000L else PlayerSettings.seekIntervalSeconds * 1000L
    val togglePlay = { service.togglePlay() }

    val coverTint = coverColor?.let {
        CoverColour.backgroundTint(
            it,
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.onSurface
        )
    }
    val coverAccent = coverColor?.let {
        CoverColour.accent(it, MaterialTheme.colorScheme.surface)
    } ?: MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        coverTint ?: MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Spacebar, Key.K -> { togglePlay(); true }
                    Key.DirectionRight -> { service.seekBy(seekStepMs); true }
                    Key.DirectionLeft -> { service.seekBy(-seekStepMs); true }
                    Key.DirectionUp -> {
                        val next = (volumeUi + 5).coerceAtMost(200)
                        volumeUi = next; volumeTouched = true; service.setVolume(next); true
                    }
                    Key.DirectionDown -> {
                        val next = (volumeUi - 5).coerceAtLeast(0)
                        volumeUi = next; volumeTouched = true; service.setVolume(next); true
                    }
                    Key.M -> { service.setMuted(!engineState.muted); true }
                    Key.J -> { service.seekBy(-seekStepMs); true }
                    Key.L -> { service.seekBy(seekStepMs); true }
                    Key.Plus, Key.Equals, Key.NumPadAdd -> {
                        val next = (volumeUi + 5).coerceAtMost(200)
                        volumeUi = next; volumeTouched = true; service.setVolume(next); true
                    }
                    Key.Minus, Key.NumPadSubtract -> {
                        val next = (volumeUi - 5).coerceAtLeast(0)
                        volumeUi = next; volumeTouched = true; service.setVolume(next); true
                    }
                    Key.LeftBracket -> {
                        service.setRate((engineState.rate / 1.1f).coerceAtLeast(0.25f)); true
                    }
                    Key.RightBracket -> {
                        service.setRate((engineState.rate * 1.1f).coerceAtMost(3f)); true
                    }
                    Key.MediaPlayPause -> { togglePlay(); true }
                    Key.MediaNext -> { service.next(); true }
                    Key.MediaPrevious -> { service.previous(); true }
                    Key.MediaStop -> { service.stop(); true }
                    else -> false
                }
            }
    ) {
        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
            // -- Left: cover, title, the lyric line under the cover. --
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(240.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    if (coverBytes != null) {
                        AsyncImage(
                            model = coverBytes,
                            contentDescription = currentTitle,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            Icons.Filled.Audiotrack,
                            contentDescription = null,
                            modifier = Modifier.size(96.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = currentTitle,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val tagLine = listOf(engineState.mediaArtist, engineState.mediaAlbum)
                    .filter { it.isNotBlank() }.joinToString(" · ")
                if (tagLine.isNotBlank()) {
                    Text(
                        text = tagLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
                // The lyric line under the cover (spec §7.2): click
                // opens the full lyrics.
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { panel = AudioPanel.LYRICS }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            rawDocument?.instrumental == true -> stringResource(Res.string.player_kind_instrumental)
                            activeLine != null -> activeLine.text
                            rawDocument != null -> rawDocument.lines.firstOrNull()?.text.orEmpty()
                            else -> stringResource(Res.string.player_lyrics)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (activeLine != null) {
                            coverAccent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (engineState.failed) {
                    Text(
                        text = stringResource(Res.string.player_song_unplayable),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // -- Right: the open panel. --
            when (panel) {
                AudioPanel.LYRICS -> LyricsPanel(
                    document = displayDocument,
                    rawDocument = rawDocument,
                    resolution = resolution,
                    positionMs = engineState.positionMs,
                    effectiveOffsetMs = effectiveOffsetMs,
                    nudgeMs = nudgeMs,
                    onNudge = { delta ->
                        nudgeMs = (nudgeMs + delta).coerceIn(-30_000, 30_000)
                        lyricsStore.setTimingOffsetMs(currentFileId, nudgeMs)
                    },
                    onResetNudge = {
                        nudgeMs = 0
                        lyricsStore.setTimingOffsetMs(currentFileId, 0)
                    },
                    onSeekLine = { line ->
                        service.seekTo(line.startMs + effectiveOffsetMs)
                    },
                    onOpenSourcePicker = { showSourcePicker = true },
                    onOpenRematch = { showRematch = true },
                    onOpenEditor = { showEditor = true },
                    modifier = Modifier.width(420.dp).fillMaxHeight()
                )

                AudioPanel.QUEUE -> QueuePanel(
                    service = service,
                    playlistStore = playlistStore,
                    modifier = Modifier.width(420.dp).fillMaxHeight()
                )

                AudioPanel.EFFECTS -> EffectsPanel(
                    service = service,
                    presetStore = presetStore,
                    vocalService = vocalService,
                    modifier = Modifier.width(420.dp).fillMaxHeight()
                )

                AudioPanel.NONE -> Unit
            }
        }

        // -- Transport bar. --
        session.resumedPositionMs?.let { resumedAt ->
            Row(
                modifier = Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(
                        Res.string.player_resumed_at,
                        Formatters.duration(resumedAt)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { service.restartCurrent() }) {
                    Text(stringResource(Res.string.player_restart))
                }
                IconButton(onClick = { service.dismissResumeNotice() }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(Res.string.player_restart)
                    )
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = Formatters.duration(scrubMs ?: engineState.positionMs),
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = (scrubMs ?: engineState.positionMs).toFloat(),
                    onValueChange = { value ->
                        // Instant seek (Part 1): the engine seeks as
                        // the hand moves; the label already shows it.
                        scrubMs = value.toLong()
                        service.seekTo(value.toLong())
                    },
                    onValueChangeFinished = { scrubMs = null },
                    valueRange = 0f..engineState.durationMs.coerceAtLeast(1).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = coverAccent,
                        activeTrackColor = coverAccent
                    ),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                Text(
                    text = Formatters.duration(engineState.durationMs),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_volume),
                    onClick = { service.setMuted(!engineState.muted) }) {
                    Icon(
                        imageVector = if (engineState.muted || volumeUi == 0) {
                            Icons.AutoMirrored.Filled.VolumeOff
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = stringResource(Res.string.player_volume)
                    )
                }
                Slider(
                    value = volumeUi.toFloat(),
                    onValueChange = { value ->
                        volumeUi = value.toInt()
                        volumeTouched = true
                        service.setVolume(value.toInt())
                    },
                    valueRange = 0f..200f,
                    modifier = Modifier.width(120.dp)
                )
                Text(
                    text = "$volumeUi%",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.width(44.dp)
                )
                Spacer(Modifier.weight(1f))
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_previous),
                    onClick = { service.previous() }) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(Res.string.player_previous))
                }
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_back),
                    onClick = { service.seekBy(-seekStepMs) }) {
                    Icon(Icons.Filled.Replay10, contentDescription = stringResource(Res.string.player_back))
                }
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_play_pause),
                    onClick = togglePlay) {
                    Icon(
                        imageVector = if (engineState.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(Res.string.player_play_pause),
                        modifier = Modifier.size(36.dp)
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_forward),
                    onClick = { service.seekBy(seekStepMs) }) {
                    Icon(Icons.Filled.Forward10, contentDescription = stringResource(Res.string.player_forward))
                }
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_next),
                    onClick = { service.next() }) {
                    Icon(Icons.Filled.SkipNext, contentDescription = stringResource(Res.string.player_next))
                }
                Spacer(Modifier.weight(1f))
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_shuffle),
                    onClick = { service.setShuffle(!session.shuffle) }) {
                    Icon(
                        Icons.Filled.Shuffle, contentDescription = stringResource(Res.string.player_shuffle),
                        tint = if (session.shuffle) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_repeat, session.repeatMode),
                    onClick = { service.cycleRepeatMode() }) {
                    Icon(
                        imageVector = if (session.repeatMode == RepeatMode.ONE) {
                            Icons.Filled.RepeatOne
                        } else {
                            Icons.Filled.Repeat
                        },
                        contentDescription = stringResource(Res.string.player_repeat, session.repeatMode),
                        tint = if (session.repeatMode == RepeatMode.OFF) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
                Box {
                    TextButton(onClick = { showSpeed = true }) {
                        Text(stringResource(Res.string.player_rate_value, engineState.rate))
                    }
                    DropdownMenu(expanded = showSpeed, onDismissRequest = { showSpeed = false }) {
                        val speeds = if (session.podcastMode) {
                            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
                        } else {
                            listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
                        }
                        speeds.forEach { value ->
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.player_rate_value, value)) },
                                onClick = { showSpeed = false; service.setRate(value) }
                            )
                        }
                    }
                }
                Box {
                    IconButton(onClick = { showSleep = true }) {
                        Icon(
                            Icons.Filled.Bedtime,
                            contentDescription = stringResource(Res.string.player_sleep_timer),
                            tint = if (session.sleepTimer != SleepTimer.Off) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                    DropdownMenu(
                        expanded = showSleep,
                        onDismissRequest = { showSleep = false }
                    ) {
                        SleepTimer.CHOICES.forEach { choice ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        when (choice) {
                                            SleepTimer.Off ->
                                                stringResource(Res.string.player_off)
                                            is SleepTimer.Minutes -> stringResource(
                                                Res.string.player_minutes_value,
                                                choice.minutes
                                            )
                                            SleepTimer.EndOfTrack -> stringResource(
                                                Res.string.player_sleep_end_of_track
                                            )
                                        }
                                    )
                                },
                                onClick = {
                                    showSleep = false
                                    service.setSleepTimer(choice)
                                }
                            )
                        }
                    }
                }
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_lyrics),
                    onClick = {
                    panel = if (panel == AudioPanel.LYRICS) AudioPanel.NONE else AudioPanel.LYRICS
                }) {
                    Icon(
                        Icons.Filled.Lyrics, contentDescription = stringResource(Res.string.player_lyrics),
                        tint = if (panel == AudioPanel.LYRICS) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_queue),
                    onClick = {
                    panel = if (panel == AudioPanel.QUEUE) AudioPanel.NONE else AudioPanel.QUEUE
                }) {
                    Icon(
                        Icons.AutoMirrored.Filled.QueueMusic, contentDescription = stringResource(Res.string.player_queue),
                        tint = if (panel == AudioPanel.QUEUE) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_effects_karaoke),
                    onClick = {
                    panel = if (panel == AudioPanel.EFFECTS) AudioPanel.NONE else AudioPanel.EFFECTS
                }) {
                    Icon(
                        Icons.Filled.Tune, contentDescription = stringResource(Res.string.player_effects_karaoke),
                        tint = if (panel == AudioPanel.EFFECTS) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    if (showSourcePicker) {
        LyricsSourcePickerDialog(
            resolution = resolution,
            currentSourceId = rawDocument?.sourceId,
            onPick = { sourceId ->
                showSourcePicker = false
                if (sourceId == null) {
                    lyricsStore.setSourceOverride(currentFileId, null)
                    chosenDocument = resolution?.document
                } else {
                    lyricsStore.setSourceOverride(currentFileId, sourceId)
                    chosenDocument = if (sourceId == LyricsSourceIds.LOCAL) {
                        lyricsStore.loadLocal(currentFileId)
                    } else {
                        resolution?.perSource?.get(sourceId)
                    }
                }
            },
            onDismiss = { showSourcePicker = false }
        )
    }
    if (showRematch) {
        LyricsRematchDialog(
            initialQuery = currentTitle,
            service = lyricsService,
            onPick = { document ->
                showRematch = false
                lyricsStore.saveCached(currentFileId, document)
                lyricsStore.setSourceOverride(currentFileId, document.sourceId)
                chosenDocument = document
            },
            onDismiss = { showRematch = false }
        )
    }
    if (showEditor) {
        LyricsEditorDialog(
            initialDocument = rawDocument,
            service = service,
            onSave = { document ->
                showEditor = false
                lyricsStore.saveLocal(currentFileId, document)
                if (document.instrumental) lyricsStore.setInstrumental(currentFileId, true)
                chosenDocument = document
            },
            onDismiss = { showEditor = false }
        )
    }
}


// ---------------------------------------------------------------- Lyrics panel

@Composable
private fun LyricsPanel(
    document: LyricsDocument?,
    rawDocument: LyricsDocument?,
    resolution: LyricsResolution?,
    positionMs: Long,
    effectiveOffsetMs: Long,
    nudgeMs: Long,
    onNudge: (Long) -> Unit,
    onResetNudge: () -> Unit,
    onSeekLine: (LyricLine) -> Unit,
    onOpenSourcePicker: () -> Unit,
    onOpenRematch: () -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.player_lyrics), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            TooltipIconButton(
                tooltip = stringResource(Res.string.player_lyrics_improve),
                onClick = onOpenEditor) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(Res.string.player_lyrics_improve))
            }
        }
        // Source line: name + kind; clicking opens the per-song picker.
        val sourceLabel = when {
            rawDocument == null -> stringResource(Res.string.player_lyrics_searching)
            else -> "${lyricsSourceText(rawDocument.sourceId)} · " +
                    lyricsKindText(LyricsSelector.kindKey(rawDocument))
        }
        TextButton(onClick = onOpenSourcePicker) { Text(sourceLabel) }

        // Per-song timing nudge (Pranto's video: "Lyrics ahead of the
        // singer? Move them later").
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.player_lyrics_nudge),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            TooltipIconButton(
                tooltip = stringResource(Res.string.player_earlier),
                onClick = { onNudge(-100) }) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(Res.string.player_earlier))
            }
            TextButton(onClick = onResetNudge) {
                Text("%+.2f s".format(nudgeMs / 1000.0))
            }
            TooltipIconButton(
                tooltip = stringResource(Res.string.player_later),
                onClick = { onNudge(100) }) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(Res.string.player_later))
            }
        }
        TextButton(onClick = onOpenRematch) { Text(stringResource(Res.string.player_wrong_song)) }

        when {
            resolution == null -> Text(
                text = stringResource(Res.string.player_looking_lyrics),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            rawDocument?.instrumental == true -> Text(
                text = stringResource(Res.string.player_track_instrumental),
                style = MaterialTheme.typography.bodyMedium
            )
            document == null || document.lines.isEmpty() -> Text(
                text = stringResource(Res.string.player_no_lyrics_yet),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> {
                val listState = rememberLazyListState()
                var lastUserScrollAt by remember { mutableLongStateOf(0L) }
                LaunchedEffect(listState.isScrollInProgress) {
                    if (listState.isScrollInProgress) {
                        lastUserScrollAt = System.currentTimeMillis()
                    }
                }
                val activeIndex = document.activeLineIndex(positionMs, effectiveOffsetMs)
                // Free scroll while playing: auto-follow pauses while
                // the user is scrolling and for a few seconds after.
                LaunchedEffect(activeIndex) {
                    if (activeIndex >= 0 &&
                        System.currentTimeMillis() - lastUserScrollAt > 2_500
                    ) {
                        listState.animateScrollToItem(maxOf(0, activeIndex - 2))
                    }
                }
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(document.lines) { index, line ->
                        LyricsLineRow(
                            line = line,
                            isActive = index == activeIndex,
                            activeWordIndex = if (index == activeIndex) {
                                document.activeWordIndex(line, positionMs, effectiveOffsetMs)
                            } else {
                                -1
                            },
                            onClick = { onSeekLine(line) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsLineRow(
    line: LyricLine,
    isActive: Boolean,
    activeWordIndex: Int,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val base = MaterialTheme.colorScheme.onSurface
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        line.singer?.let { singer ->
            Text(
                text = singer,
                style = MaterialTheme.typography.labelSmall,
                color = dim
            )
        }
        val words = line.words
        val estimatedOnly = words.isNotEmpty() && words.all { it.estimated }
        if (words.isEmpty() || estimatedOnly) {
            // Estimated timings highlight the line, not fake words.
            Text(
                text = line.text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                color = if (isActive) primary else base
            )
        } else {
            Text(
                text = buildAnnotatedString {
                    words.forEachIndexed { index, word ->
                        val style = when {
                            !isActive -> SpanStyle(color = base)
                            index < activeWordIndex -> SpanStyle(color = primary.copy(alpha = 0.65f))
                            index == activeWordIndex -> SpanStyle(
                                color = primary, fontWeight = FontWeight.Bold
                            )
                            else -> SpanStyle(color = base)
                        }
                        withStyle(style) { append(word.text) }
                        if (index < words.lastIndex) append(" ")
                    }
                },
                style = MaterialTheme.typography.bodyLarge
            )
        }
        line.translation?.let { translation ->
            Text(
                text = translation,
                style = MaterialTheme.typography.bodyMedium,
                color = dim
            )
        }
        line.romanisation?.let { romanisation ->
            Text(
                text = romanisation,
                style = MaterialTheme.typography.bodySmall,
                color = dim
            )
        }
    }
}

// ---------------------------------------------------------------- Queue panel

@Composable
private fun QueuePanel(
    service: com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService,
    playlistStore: AudioPlaylistStore,
    modifier: Modifier = Modifier
) {
    val session by service.session.collectAsState()
    var playlistName by remember { mutableStateOf("") }
    var playlistNames by remember { mutableStateOf(playlistStore.names()) }
    var showPlaylists by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            .padding(16.dp)
    ) {
        Text(stringResource(Res.string.player_queue), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            itemsIndexed(session.queue) { index, item ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (index == session.currentIndex) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable { service.jumpTo(index) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.durationMs > 0) {
                            Text(
                                text = Formatters.duration(item.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_move_up),
                        onClick = { service.moveItem(index, index - 1) }) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(Res.string.player_move_up))
                    }
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_move_down),
                        onClick = { service.moveItem(index, index + 1) }) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(Res.string.player_move_down))
                    }
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.player_remove_from_queue),
                        onClick = { service.removeItem(index) }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(Res.string.player_remove_from_queue))
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = playlistName,
                onValueChange = { playlistName = it },
                label = { Text(stringResource(Res.string.player_playlist_name)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (playlistName.isNotBlank() && session.queue.isNotEmpty()) {
                        playlistStore.save(playlistName, session.queue)
                        playlistNames = playlistStore.names()
                        playlistName = ""
                    }
                }
            ) { Text(stringResource(Res.string.player_save_queue)) }
        }
        Box {
            TextButton(onClick = { showPlaylists = true }) { Text(stringResource(Res.string.player_playlists)) }
            DropdownMenu(expanded = showPlaylists, onDismissRequest = { showPlaylists = false }) {
                if (playlistNames.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.player_no_playlists)) },
                        onClick = { showPlaylists = false }
                    )
                }
                playlistNames.forEach { name ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = {
                            showPlaylists = false
                            val items = playlistStore.load(name)
                            if (items.isNotEmpty()) service.playQueue(items, 0)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.player_delete_named, name)) },
                        onClick = {
                            showPlaylists = false
                            playlistStore.delete(name)
                            playlistNames = playlistStore.names()
                        }
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Effects panel

@Composable
private fun EffectsPanel(
    service: com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService,
    presetStore: AudioPresetStore,
    vocalService: VocalRemovalService,
    modifier: Modifier = Modifier
) {
    val session by service.session.collectAsState()
    val jobs by vocalService.jobs.collectAsState()
    var savedPresets by remember { mutableStateOf(presetStore.all()) }
    var newPresetName by remember { mutableStateOf("") }
    var tier by remember { mutableStateOf(VocalTier.BALANCED) }
    var pitchUi by remember(session.pitchPercent) { mutableIntStateOf(session.pitchPercent) }
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            .padding(16.dp)
    ) {
        Text(stringResource(Res.string.player_sound), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AudioEffectPreset.entries.forEach { preset ->
                FilterChip(
                    selected = session.savedPresetName == null && session.effectPreset == preset,
                    onClick = {
                        service.updateEffects {
                            it.copy(effectPreset = preset, savedPresetName = null)
                        }
                    },
                    label = { Text(preset.label) }
                )
            }
        }
        savedPresets.forEach { (name, chain) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = session.savedPresetName == name,
                    onClick = {
                        service.updateEffects { it.copy(savedPresetName = name) }
                        service.applyEffects(savedChain = chain)
                    },
                    label = { Text(name) },
                    modifier = Modifier.weight(1f)
                )
                TooltipIconButton(
                    tooltip = stringResource(Res.string.player_delete_preset, name),
                    onClick = {
                    presetStore.delete(name)
                    savedPresets = presetStore.all()
                }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(Res.string.player_delete_preset, name))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newPresetName,
                onValueChange = { newPresetName = it },
                label = { Text(stringResource(Res.string.player_save_sound_as)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                val chain = com.drdisagree.teledrive.desktop.media.player.audio.AudioFilterChain.build(
                    preset = session.effectPreset,
                    loudnessNormalization = session.loudnessNormalization,
                    pitchPercent = session.pitchPercent
                )
                if (newPresetName.isNotBlank() && chain.isNotBlank()) {
                    presetStore.save(newPresetName, chain)
                    savedPresets = presetStore.all()
                    newPresetName = ""
                }
            }) { Text(stringResource(Res.string.player_save)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.player_loudness), modifier = Modifier.weight(1f))
            Switch(
                checked = session.loudnessNormalization,
                onCheckedChange = { on ->
                    service.updateEffects { it.copy(loudnessNormalization = on) }
                }
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.player_podcast_controls), modifier = Modifier.weight(1f))
            Switch(
                checked = session.podcastMode,
                onCheckedChange = { on ->
                    service.updateEffects { it.copy(podcastMode = on) }
                }
            )
        }
        Text(stringResource(Res.string.player_pitch, pitchUi), style = MaterialTheme.typography.bodyMedium)
        Slider(
            value = pitchUi.toFloat(),
            onValueChange = { pitchUi = it.toInt() },
            onValueChangeFinished = {
                // Effects commit on release (Part 1 frame-budget rule).
                service.updateEffects { it.copy(pitchPercent = pitchUi) }
            },
            valueRange = 50f..150f
        )

        Spacer(Modifier.height(16.dp))
        Text(stringResource(Res.string.player_karaoke), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Mic, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.player_quick_karaoke), modifier = Modifier.weight(1f))
            Switch(
                checked = session.karaokeQuick,
                onCheckedChange = { on ->
                    service.updateEffects { it.copy(karaokeQuick = on) }
                }
            )
        }
        Text(
            text = stringResource(Res.string.player_uvr_explainer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            VocalTier.entries.forEach { candidate ->
                FilterChip(
                    selected = tier == candidate,
                    onClick = { tier = candidate },
                    label = {
                        Text(
                            stringResource(
                                when (candidate) {
                                    VocalTier.LIGHT -> Res.string.player_vocal_tier_light
                                    VocalTier.BALANCED -> Res.string.player_vocal_tier_balanced
                                    VocalTier.QUALITY -> Res.string.player_vocal_tier_quality
                                }
                            )
                        )
                    }
                )
            }
        }
        OutlinedButton(onClick = {
            vocalService.prepare(
                queue = session.queue.map { it.fileId to it.title },
                currentIndex = session.currentIndex,
                tier = tier
            )
        }) { Text(stringResource(Res.string.player_prepare_karaoke)) }
        jobs.values.forEach { job ->
            Text(
                text = "${job.title}: ${job.state} — ${job.message}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = stringResource(Res.string.player_karaoke_cache, Formatters.bytes(vocalService.cacheBytes())),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
