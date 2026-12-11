package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.desktop.media.EmbeddedCoverArt
import com.drdisagree.teledrive.desktop.media.player.audio.AudioEffectPreset
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaylistStore
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPresetStore
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.media.player.audio.CoverArtLookup
import com.drdisagree.teledrive.desktop.media.player.audio.CoverSearchStage
import com.drdisagree.teledrive.desktop.media.player.audio.CoverArtStore
import com.drdisagree.teledrive.desktop.media.player.audio.LyricLine
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsDocument
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsKind
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsMatch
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
import com.drdisagree.teledrive.desktop.resources.Res
import com.drdisagree.teledrive.desktop.ui.ViewerControlsState
import com.drdisagree.teledrive.desktop.resources.player_auto_hide_controls
import com.drdisagree.teledrive.desktop.resources.player_back
import com.drdisagree.teledrive.desktop.resources.player_close_player
import com.drdisagree.teledrive.desktop.resources.player_delete_named
import com.drdisagree.teledrive.desktop.resources.player_delete_preset
import com.drdisagree.teledrive.desktop.resources.player_earlier
import com.drdisagree.teledrive.desktop.resources.player_effects_karaoke
import com.drdisagree.teledrive.desktop.resources.player_forward
import com.drdisagree.teledrive.desktop.resources.player_karaoke
import com.drdisagree.teledrive.desktop.resources.player_karaoke_cache
import com.drdisagree.teledrive.desktop.resources.player_kind_instrumental
import com.drdisagree.teledrive.desktop.resources.player_later
import com.drdisagree.teledrive.desktop.resources.player_checking_cover
import com.drdisagree.teledrive.desktop.resources.player_search_again
import com.drdisagree.teledrive.desktop.resources.player_searching_lyrics_source
import com.drdisagree.teledrive.desktop.resources.player_searching_cover_deezer
import com.drdisagree.teledrive.desktop.resources.player_searching_cover_itunes
import com.drdisagree.teledrive.desktop.resources.player_looking_lyrics
import com.drdisagree.teledrive.desktop.resources.player_loudness
import com.drdisagree.teledrive.desktop.resources.player_lyrics
import com.drdisagree.teledrive.desktop.resources.player_lyrics_from
import com.drdisagree.teledrive.desktop.resources.player_lyrics_improve
import com.drdisagree.teledrive.desktop.resources.player_lyrics_nudge
import com.drdisagree.teledrive.desktop.resources.player_lyrics_searching
import com.drdisagree.teledrive.desktop.resources.player_minutes_value
import com.drdisagree.teledrive.desktop.resources.player_more_controls
import com.drdisagree.teledrive.desktop.resources.player_move_down
import com.drdisagree.teledrive.desktop.resources.player_move_up
import com.drdisagree.teledrive.desktop.resources.player_next
import com.drdisagree.teledrive.desktop.resources.player_no_cover
import com.drdisagree.teledrive.desktop.resources.player_no_lyrics_yet
import com.drdisagree.teledrive.desktop.resources.player_no_playlists
import com.drdisagree.teledrive.desktop.resources.player_off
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
import com.drdisagree.teledrive.desktop.resources.player_repeat
import com.drdisagree.teledrive.desktop.resources.player_restart
import com.drdisagree.teledrive.desktop.resources.player_resumed_at
import com.drdisagree.teledrive.desktop.resources.player_save
import com.drdisagree.teledrive.desktop.resources.player_save_queue
import com.drdisagree.teledrive.desktop.resources.player_save_sound_as
import com.drdisagree.teledrive.desktop.resources.player_show_controls
import com.drdisagree.teledrive.desktop.resources.player_shuffle
import com.drdisagree.teledrive.desktop.resources.player_sleep_end_of_track
import com.drdisagree.teledrive.desktop.resources.player_sleep_timer
import com.drdisagree.teledrive.desktop.resources.player_song_unplayable
import com.drdisagree.teledrive.desktop.resources.player_sound
import com.drdisagree.teledrive.desktop.resources.player_speed
import com.drdisagree.teledrive.desktop.resources.player_track_instrumental
import com.drdisagree.teledrive.desktop.resources.player_uvr_explainer
import com.drdisagree.teledrive.desktop.resources.player_vocal_tier_balanced
import com.drdisagree.teledrive.desktop.resources.player_vocal_tier_light
import com.drdisagree.teledrive.desktop.resources.player_vocal_tier_quality
import com.drdisagree.teledrive.desktop.resources.player_volume
import com.drdisagree.teledrive.desktop.resources.player_wrong_song
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.TooltipAnchor
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private enum class AudioPanel { NONE, LYRICS, QUEUE, EFFECTS }

private enum class CoverStatus { LOADING, FOUND, NONE }

/**
 * The audio player face (Limusic form, behaviour study §8):
 * artwork left over a blurred-cover background, one right column
 * (360–400 dp) shared by Queue | Lyrics, and a slim fixed 72 dp
 * bottom bar in three zones. Play is the only filled circle
 * (36 dp); every other control is an 18 dp glyph in a 32 dp target;
 * nothing exceeds 40 dp, zones truncate or drop to overflow in a set
 * order, and nothing overlaps or wraps.
 *
 * Playback lives in [AudioPlaybackService]; closing this surface
 * never stops the song (background playback + mini player).
 * Old-app parity on this face: H and a left-click on the artwork
 * toggle the controls, with auto-hide / show-controls toggles in
 * the overflow menu (both two-way, both remembered).
 */
@Composable
internal fun MpvAudioPlayer(
    fileId: String,
    title: String,
    queueItems: List<AudioQueueItem>,
    startIndex: Int,
    modifier: Modifier = Modifier,
    onControlsVisibilityChange: (Boolean) -> Unit = {}
) {
    val service = AudioPlaybackService.instance
    // While this full face is on screen the shell mini pill
    // stands down (one control set at one place, problem 20).
    DisposableEffect(service) {
        service.registerFullPlayerSurface()
        onDispose { service.unregisterFullPlayerSurface() }
    }
    val session by service.session.collectAsState()
    val engineState by service.engineState.collectAsState()
    val storagePaths = koinInject<AppStoragePaths>()
    val thumbnailStore = koinInject<ThumbnailStore>()
    val settingsRepository = koinInject<SettingsRepository>()
    val scope = rememberCoroutineScope()

    val lyricsStore = remember { LyricsStore(storagePaths.filesDir) }
    val lyricsService = remember { LyricsService(lyricsStore) }
    val coverArtStore = remember { CoverArtStore(storagePaths.filesDir) }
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
    LaunchedEffect(queueItems) {
        val localPaths = queueItems.associate { it.fileId to it.localPath }
        vocalService.localFileResolver = { fileId ->
            localPaths[fileId]?.let(::File)?.takeIf { it.isFile }
        }
    }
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

    // Track identity beyond the filename: embedded tags from the
    // engine win where they exist (#3). Lyrics and cover lookup key
    // on this merged identity, never on the filename alone.
    val fileNameMeta = remember(currentTitle, currentItem?.durationMs) {
        TrackMetadata.fromFileName(currentTitle, durationMs = currentItem?.durationMs ?: 0L)
    }
    val meta = remember(
        fileNameMeta, engineState.mediaTitle, engineState.mediaArtist,
        engineState.mediaAlbum, engineState.durationMs
    ) {
        TrackMetadata.merge(
            fileNameMeta,
            engineState.mediaTitle, engineState.mediaArtist, engineState.mediaAlbum
        ).copy(
            durationMs = when {
                fileNameMeta.durationMs > 0 -> fileNameMeta.durationMs
                else -> engineState.durationMs
            }
        )
    }

    // Cover art (#19): cached art, Telegram/local thumbnail, embedded
    // art from the stream head, then a validated online lookup. The
    // face says which state it is in; the placeholder is last resort.
    var coverBytes by remember(currentFileId) { mutableStateOf<ByteArray?>(null) }
    var coverStatus by remember(currentFileId) { mutableStateOf(CoverStatus.LOADING) }
    var coverStage by remember(currentFileId) {
        mutableStateOf<CoverSearchStage?>(null)
    }
    var coverRetryTick by remember(currentFileId) { mutableIntStateOf(0) }
    LaunchedEffect(currentFileId, meta.title, meta.artist, coverRetryTick) {
        if (coverBytes != null) return@LaunchedEffect
        coverStatus = CoverStatus.LOADING
        coverStage = null
        val identity = listOf(
            LyricsMatch.normalize(meta.title),
            LyricsMatch.normalize(meta.artist)
        ).joinToString("|")
        val found = withContext(Dispatchers.IO) {
            coverArtStore.load(currentFileId)
                ?: runCatching { thumbnailStore.thumbnailBytes(currentFileId) }.getOrNull()
                ?: currentItem?.localPath?.let { EmbeddedCoverArt.extract(File(it)) }
                ?: service.currentMrl?.let { EmbeddedCoverArt.extractFromStreamHead(it) }
                ?: if (coverArtStore.recentlyMissed(currentFileId, identity)) {
                    null
                } else {
                    CoverArtLookup.fetch(meta) { stage -> coverStage = stage }
                        .also { bytes ->
                            // Remember the miss against the identity
                            // actually searched; a better identity
                            // (tags arriving) searches again, and
                            // "Search again" clears it outright.
                            if (bytes == null) {
                                coverArtStore.markMissed(currentFileId, identity)
                            }
                        }
                }
        }
        if (found != null) {
            coverBytes = found
            coverStatus = CoverStatus.FOUND
            withContext(Dispatchers.IO) { coverArtStore.save(currentFileId, found) }
        } else {
            coverStatus = CoverStatus.NONE
        }
    }
    var coverColor by remember(currentFileId) { mutableStateOf<Color?>(null) }
    LaunchedEffect(coverBytes) {
        coverColor = withContext(Dispatchers.Default) { CoverColour.dominant(coverBytes) }
    }

    // Lyrics for the playing song. When embedded tags arrive after
    // the filename-only pass, resolve again with the true identity;
    // validation evicts any wrong match the first pass cached.
    var resolution by remember(currentFileId) { mutableStateOf<LyricsResolution?>(null) }
    var chosenDocument by remember(currentFileId) { mutableStateOf<LyricsDocument?>(null) }
    var lyricsSearchingSource by remember(currentFileId) {
        mutableStateOf<String?>(null)
    }
    var lyricsRetryTick by remember(currentFileId) { mutableIntStateOf(0) }
    var nudgeMs by remember(currentFileId) {
        mutableLongStateOf(lyricsStore.timingOffsetMs(currentFileId))
    }
    LaunchedEffect(currentFileId, meta.title, meta.artist, lyricsRetryTick) {
        val forceRetry = lyricsRetryTick > 0
        val resolved = withContext(Dispatchers.IO) {
            runCatching {
                lyricsService.resolve(
                    currentFileId, meta,
                    forceRetry = forceRetry,
                    onProgress = { sourceId -> lyricsSearchingSource = sourceId }
                )
            }.getOrNull()
        }
        lyricsSearchingSource = null
        resolution = resolved
        // Keep showing the previous document while a re-match runs;
        // only replace it with the new verdict.
        if (resolved != null) chosenDocument = resolved.document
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

    var panel by remember { mutableStateOf(AudioPanel.LYRICS) }
    var panelClosedByUser by remember { mutableStateOf(false) }
    var showSourcePicker by remember { mutableStateOf(false) }
    var showRematch by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableStateOf<Long?>(null) }
    var volumeUi by remember { mutableIntStateOf(100) }
    var volumeTouched by remember { mutableStateOf(false) }
    var volumeDragging by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }

    // Controls visibility: the same shared state machine as the
    // image viewer (field-test problem 12). Auto-hide off keeps
    // the bar up; H / left-click hides it and it stays hidden
    // through mouse moves; a mouse move revives only an
    // auto-hide. Auto-hide runs only while playing, and a
    // 0-second setting means never.
    var controlsState by remember {
        mutableStateOf(
            ViewerControlsState.restored(
                autoHide = PlayerSettings.audioAutoHideControls &&
                    PlayerSettings.controlsAutoHideSeconds > 0,
                showControlsPreference = PlayerSettings.audioShowControls,
                nowMs = System.currentTimeMillis(),
                hideDelayMs =
                    PlayerSettings.controlsAutoHideSeconds
                        .takeIf { it > 0 }?.times(1_000L)
                        ?: ViewerControlsState.DEFAULT_HIDE_DELAY_MS
            )
        )
    }
    val controlsVisible = controlsState.visible
    val autoHideControls = controlsState.autoHide
    var interactionTick by remember { mutableIntStateOf(0) }
    fun applyControls(next: ViewerControlsState, persistPreference: Boolean = false) {
        controlsState = next
        if (persistPreference) {
            PlayerSettings.audioShowControls = next.showControlsPreference
        }
    }
    val toggleControls = {
        applyControls(
            controlsState.onToggleManual(System.currentTimeMillis()),
            persistPreference = true
        )
        interactionTick++
    }
    LaunchedEffect(controlsState, engineState.playing) {
        if (!engineState.playing) return@LaunchedEffect
        val now = System.currentTimeMillis()
        val deadline = controlsState.nextHideDeadlineMs(now)
            ?: return@LaunchedEffect
        delay((deadline - now).coerceAtLeast(0L))
        applyControls(controlsState.onIdleCheck(System.currentTimeMillis()))
    }
    LaunchedEffect(controlsVisible) {
        onControlsVisibilityChange(controlsVisible)
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    LaunchedEffect(engineState.volume) { if (!volumeTouched) volumeUi = engineState.volume }

    val seekStepMs = if (session.podcastMode) 15_000L
    else PlayerSettings.seekIntervalSeconds * 1000L
    val togglePlay = { service.togglePlay() }
    fun setVolume(value: Int) {
        volumeUi = value.coerceIn(0, 200)
        volumeTouched = true
        service.setVolume(volumeUi)
    }

    val coverTint = coverColor?.let {
        CoverColour.backgroundTint(
            it, MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface
        )
    }
    val coverAccent = coverColor?.let {
        CoverColour.accent(it, MaterialTheme.colorScheme.surface)
    } ?: MaterialTheme.colorScheme.primary

    BoxWithConstraints(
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
                applyControls(
                    controlsState.onActivity(System.currentTimeMillis())
                )
                interactionTick++
                when (event.key) {
                    Key.Spacebar, Key.K -> { togglePlay(); true }
                    Key.H -> { toggleControls(); true }
                    Key.DirectionRight -> { service.seekBy(seekStepMs); true }
                    Key.DirectionLeft -> { service.seekBy(-seekStepMs); true }
                    Key.DirectionUp -> { setVolume(volumeUi + 5); true }
                    Key.DirectionDown -> { setVolume(volumeUi - 5); true }
                    Key.M -> { service.setMuted(!engineState.muted); true }
                    Key.J -> { service.seekBy(-seekStepMs); true }
                    Key.L -> { service.seekBy(seekStepMs); true }
                    Key.Plus, Key.Equals, Key.NumPadAdd -> { setVolume(volumeUi + 5); true }
                    Key.Minus, Key.NumPadSubtract -> { setVolume(volumeUi - 5); true }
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
            .pointerInput(Unit) {
                var lastX = -1f
                var lastY = -1f
                var lastTickAt = 0L
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        if (event.type == PointerEventType.Move) {
                            val moved = lastX >= 0 &&
                                kotlin.math.abs(change.position.x - lastX) +
                                kotlin.math.abs(change.position.y - lastY) > 4f
                            val now = System.currentTimeMillis()
                            if (moved && now - lastTickAt > 600) {
                                lastTickAt = now
                                // Revives an auto-hide only; a
                                // manual H/click hide holds.
                                applyControls(controlsState.onPointerMove(now))
                                interactionTick++
                            }
                            lastX = change.position.x
                            lastY = change.position.y
                        }
                    }
                }
            }
    ) {
        val widthDp = maxWidth
        // Blurred-cover background; artwork and text sit over a scrim.
        if (coverBytes != null) {
            AsyncImage(
                model = coverBytes,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().blur(64.dp),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            )
        }
        val panelWidth = when {
            widthDp >= 1250.dp -> 400.dp
            widthDp >= 900.dp -> 360.dp
            else -> 320.dp
        }
        val effectivePanel = when {
            panelClosedByUser -> AudioPanel.NONE
            panel == AudioPanel.NONE && widthDp < 700.dp -> AudioPanel.NONE
            panel == AudioPanel.NONE -> AudioPanel.LYRICS
            else -> panel
        }
        val openPanel = { target: AudioPanel ->
            panelClosedByUser = false
            panel = if (panel == target && effectivePanel == target) {
                panelClosedByUser = true
                AudioPanel.NONE
            } else {
                target
            }
            interactionTick++
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                // -- Left: artwork, title, current lyric line. --
                BoxWithConstraints(
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    val artSize = minOf(
                        maxWidth - 16.dp,
                        maxHeight * 0.56f
                    ).coerceIn(120.dp, 560.dp)
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier.size(artSize)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { toggleControls() },
                                        onDoubleTap = { togglePlay() }
                                    )
                                },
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
                                    modifier = Modifier.size(72.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = meta.title.ifBlank { currentTitle },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        val tagLine = listOf(meta.artist, meta.album)
                            .filter { it.isNotBlank() }.joinToString(" · ")
                        if (tagLine.isNotBlank()) {
                            Text(
                                text = tagLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (coverStatus != CoverStatus.FOUND) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (coverStatus == CoverStatus.LOADING) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 1.5.dp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    text = stringResource(
                                        when {
                                            coverStatus == CoverStatus.NONE ->
                                                Res.string.player_no_cover
                                            coverStage == CoverSearchStage.ITUNES ->
                                                Res.string.player_searching_cover_itunes
                                            coverStage == CoverSearchStage.DEEZER ->
                                                Res.string.player_searching_cover_deezer
                                            else ->
                                                Res.string.player_checking_cover
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (coverStatus == CoverStatus.NONE) {
                                    TextButton(
                                        onClick = {
                                            coverArtStore.clearMiss(currentFileId)
                                            coverRetryTick++
                                        }
                                    ) {
                                        Text(
                                            stringResource(Res.string.player_search_again),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { openPanel(AudioPanel.LYRICS) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    rawDocument?.instrumental == true ->
                                        stringResource(Res.string.player_kind_instrumental)
                                    activeLine != null -> activeLine.text
                                    rawDocument != null ->
                                        rawDocument.lines.firstOrNull()?.text.orEmpty()
                                    resolution == null ->
                                        stringResource(Res.string.player_looking_lyrics)
                                    else -> stringResource(Res.string.player_lyrics)
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (activeLine != null) coverAccent
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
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
                }

                // -- Right column: Queue | Lyrics (one at a time). --
                if (effectivePanel != AudioPanel.NONE && widthDp >= 700.dp) {
                    AudioSideColumn(
                        panel = effectivePanel,
                        onPanel = { openPanel(it) },
                        onClose = {
                            panelClosedByUser = true
                            panel = AudioPanel.NONE
                        },
                        lyricsContent = {
                            LyricsPanel(
                                document = displayDocument,
                                rawDocument = rawDocument,
                                resolution = resolution,
                        searchingSource = lyricsSearchingSource,
                        onRetrySearch = { lyricsRetryTick++ },
                                searchingSource = lyricsSearchingSource,
                                onRetrySearch = { lyricsRetryTick++ },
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
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        queueContent = {
                            QueuePanel(
                                service = service,
                                playlistStore = playlistStore,
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        effectsContent = {
                            EffectsPanel(
                                service = service,
                                presetStore = presetStore,
                                vocalService = vocalService,
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        modifier = Modifier.width(panelWidth).fillMaxHeight()
                    )
                }
            }

            session.resumedPositionMs?.let { resumedAt ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(
                            Res.string.player_resumed_at, Formatters.duration(resumedAt)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { service.restartCurrent() }) {
                        Text(stringResource(Res.string.player_restart))
                    }
                    SlimIconButton(
                        tooltip = stringResource(Res.string.player_restart),
                        onClick = { service.dismissResumeNotice() }
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null)
                    }
                }
            }

            // -- Slim bottom bar: 72 dp, three fixed zones. Zone
            // pieces drop to overflow in AudioBarLayout's set
            // order as width shrinks; nothing overlaps or wraps.
            val barLayout = AudioBarLayout.forWidth(widthDp.value)
            if (controlsVisible) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .height(AudioBarLayout.BAR_HEIGHT_DP.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left zone: thumb + title/artist (truncates) + overflow.
                    Row(
                        modifier = Modifier.width(barLayout.leftZoneWidthDp.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (barLayout.showCoverThumb) Box(
                            modifier = Modifier.size(AudioBarLayout.COVER_THUMB_DP.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            if (coverBytes != null) {
                                AsyncImage(
                                    model = coverBytes,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    Icons.Filled.Audiotrack,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (barLayout.showLeftTitle) {
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = meta.title.ifBlank { currentTitle },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = meta.artist,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Box {
                            SlimIconButton(
                                tooltip = stringResource(Res.string.player_more_controls),
                                onClick = { showOverflow = true }
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = null)
                            }
                            AudioOverflowMenu(
                                expanded = showOverflow,
                                onDismiss = { showOverflow = false },
                                widthDp = widthDp.value,
                                rate = engineState.rate,
                                podcastMode = session.podcastMode,
                                sleepTimer = session.sleepTimer,
                                autoHideControls = autoHideControls,
                                controlsVisible = controlsVisible,
                                shuffle = session.shuffle,
                                repeatMode = session.repeatMode,
                                volumeUi = volumeUi,
                                onRate = { service.setRate(it) },
                                onSleep = { service.setSleepTimer(it) },
                                onAutoHide = { value ->
                                    PlayerSettings.audioAutoHideControls = value
                                    applyControls(
                                        controlsState.onSetAutoHide(
                                            enabled = value &&
                                                PlayerSettings
                                                    .controlsAutoHideSeconds > 0,
                                            nowMs = System.currentTimeMillis()
                                        )
                                    )
                                    interactionTick++
                                },
                                onShowControls = { value ->
                                    applyControls(
                                        if (value) {
                                            controlsState.onShow(
                                                System.currentTimeMillis()
                                            )
                                        } else {
                                            controlsState.onHideManual(
                                                System.currentTimeMillis()
                                            )
                                        },
                                        persistPreference = true
                                    )
                                    interactionTick++
                                },
                                onShuffle = { service.setShuffle(it) },
                                onRepeat = { service.cycleRepeatMode() },
                                onEffects = { openPanel(AudioPanel.EFFECTS) },
                                onQueue = { openPanel(AudioPanel.QUEUE) },
                                onSeekBy = { service.seekBy(it) },
                                seekStepMs = seekStepMs,
                                onVolume = { setVolume(it) }
                            )
                        }
                    }

                    // Centre zone: transport over the seek line.
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (barLayout.showShuffleRepeat) {
                                SlimIconButton(
                                    tooltip = stringResource(Res.string.player_shuffle),
                                    onClick = { service.setShuffle(!session.shuffle) }
                                ) {
                                    Icon(
                                        Icons.Filled.Shuffle,
                                        contentDescription = stringResource(Res.string.player_shuffle),
                                        tint = if (session.shuffle) coverAccent
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            SlimIconButton(
                                tooltip = stringResource(Res.string.player_previous),
                                onClick = { service.previous() }
                            ) {
                                Icon(
                                    Icons.Filled.SkipPrevious,
                                    contentDescription = stringResource(Res.string.player_previous)
                                )
                            }
                            if (session.podcastMode) {
                                SlimIconButton(
                                    tooltip = stringResource(Res.string.player_back),
                                    onClick = { service.seekBy(-seekStepMs) }
                                ) {
                                    Icon(Icons.Filled.Replay10, contentDescription = null)
                                }
                            }
                            PlayCircleButton(
                                playing = engineState.playing,
                                accent = coverAccent,
                                tooltip = stringResource(Res.string.player_play_pause),
                                onClick = togglePlay
                            )
                            if (session.podcastMode) {
                                SlimIconButton(
                                    tooltip = stringResource(Res.string.player_forward),
                                    onClick = { service.seekBy(seekStepMs) }
                                ) {
                                    Icon(Icons.Filled.Forward10, contentDescription = null)
                                }
                            }
                            SlimIconButton(
                                tooltip = stringResource(Res.string.player_next),
                                onClick = { service.next() }
                            ) {
                                Icon(
                                    Icons.Filled.SkipNext,
                                    contentDescription = stringResource(Res.string.player_next)
                                )
                            }
                            if (barLayout.showShuffleRepeat) {
                                SlimIconButton(
                                    tooltip = stringResource(
                                        Res.string.player_repeat, session.repeatMode
                                    ),
                                    onClick = { service.cycleRepeatMode() }
                                ) {
                                    Icon(
                                        imageVector = if (session.repeatMode == RepeatMode.ONE) {
                                            Icons.Filled.RepeatOne
                                        } else {
                                            Icons.Filled.Repeat
                                        },
                                        contentDescription = null,
                                        tint = if (session.repeatMode == RepeatMode.OFF) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            coverAccent
                                        }
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = Formatters.duration(scrubMs ?: engineState.positionMs),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(38.dp),
                                textAlign = TextAlign.End
                            )
                            Slider(
                                value = (scrubMs ?: engineState.positionMs).toFloat(),
                                onValueChange = { value ->
                                    // Seek acts while dragging, paused or not.
                                    scrubMs = value.toLong()
                                    service.seekTo(value.toLong())
                                },
                                onValueChangeFinished = { scrubMs = null },
                                valueRange = 0f..engineState.durationMs
                                    .coerceAtLeast(1).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = coverAccent,
                                    activeTrackColor = coverAccent
                                ),
                                modifier = Modifier.weight(1f).height(20.dp)
                                    .padding(horizontal = 6.dp)
                            )
                            if (barLayout.showSeekTotalTime) {
                                Text(
                                    text = Formatters.duration(engineState.durationMs),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(38.dp)
                                )
                            }
                        }
                    }

                    // Right zone: volume, effects, lyrics, queue, panel.
                    // Overflow order as width shrinks: effects first,
                    // then the volume slider collapses to its icon.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        SlimIconButton(
                            tooltip = stringResource(Res.string.player_volume),
                            onClick = { service.setMuted(!engineState.muted) }
                        ) {
                            Icon(
                                imageVector = if (engineState.muted || volumeUi == 0) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = null
                            )
                        }
                        if (barLayout.showVolumeSlider) {
                            Slider(
                                value = volumeUi.toFloat(),
                                onValueChange = { value ->
                                    // Volume acts while dragging, past 100%.
                                    volumeDragging = true
                                    setVolume(value.toInt())
                                },
                                onValueChangeFinished = { volumeDragging = false },
                                valueRange = 0f..200f,
                                colors = SliderDefaults.colors(
                                    thumbColor = coverAccent,
                                    activeTrackColor = coverAccent
                                ),
                                modifier = Modifier.width(72.dp).height(20.dp)
                            )
                            Text(
                                text = "$volumeUi%",
                                fontSize = 11.sp,
                                fontWeight = if (volumeDragging) FontWeight.Bold
                                else FontWeight.Normal,
                                color = if (volumeDragging) coverAccent
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(40.dp)
                            )
                        }
                        if (barLayout.showEffects) {
                            SlimIconButton(
                                tooltip = stringResource(Res.string.player_effects_karaoke),
                                onClick = { openPanel(AudioPanel.EFFECTS) }
                            ) {
                                Icon(
                                    Icons.Filled.Tune, contentDescription = null,
                                    tint = if (effectivePanel == AudioPanel.EFFECTS) {
                                        coverAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                        SlimIconButton(
                            tooltip = stringResource(Res.string.player_lyrics),
                            onClick = { openPanel(AudioPanel.LYRICS) }
                        ) {
                            Icon(
                                Icons.Filled.Lyrics,
                                    contentDescription = stringResource(Res.string.player_lyrics),
                                tint = if (effectivePanel == AudioPanel.LYRICS) coverAccent
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (barLayout.showQueueButton) SlimIconButton(
                            tooltip = stringResource(Res.string.player_queue),
                            onClick = { openPanel(AudioPanel.QUEUE) }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = stringResource(Res.string.player_queue),
                                tint = if (effectivePanel == AudioPanel.QUEUE) coverAccent
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (barLayout.showPanelChevron) SlimIconButton(
                            tooltip = stringResource(Res.string.player_close_player),
                            onClick = {
                                if (effectivePanel == AudioPanel.NONE) {
                                    openPanel(AudioPanel.LYRICS)
                                } else {
                                    panelClosedByUser = true
                                    panel = AudioPanel.NONE
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (effectivePanel == AudioPanel.NONE) {
                                    Icons.Filled.KeyboardArrowLeft
                                } else {
                                    Icons.Filled.KeyboardArrowRight
                                },
                                contentDescription = null
                            )
                        }
                    }
                }
            }
        }

        // Narrow window: the side column overlays the artwork instead
        // of squeezing it; the bar below is never overlapped.
        if (effectivePanel != AudioPanel.NONE && widthDp < 700.dp) {
            AudioSideColumn(
                panel = effectivePanel,
                onPanel = { openPanel(it) },
                onClose = {
                    panelClosedByUser = true
                    panel = AudioPanel.NONE
                },
                lyricsContent = {
                    LyricsPanel(
                        document = displayDocument,
                        rawDocument = rawDocument,
                        resolution = resolution,
                        searchingSource = lyricsSearchingSource,
                        onRetrySearch = { lyricsRetryTick++ },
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
                        modifier = Modifier.fillMaxSize()
                    )
                },
                queueContent = {
                    QueuePanel(
                        service = service,
                        playlistStore = playlistStore,
                        modifier = Modifier.fillMaxSize()
                    )
                },
                effectsContent = {
                    EffectsPanel(
                        service = service,
                        presetStore = presetStore,
                        vocalService = vocalService,
                        modifier = Modifier.fillMaxSize()
                    )
                },
                modifier = Modifier.align(Alignment.CenterEnd)
                    .width(minOf(360.dp, widthDp * 0.92f))
                    .fillMaxHeight()
                    .padding(bottom = if (controlsVisible) 72.dp else 0.dp)
            )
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
            initialQuery = listOf(meta.artist, meta.title)
                .filter { it.isNotBlank() }.joinToString(" "),
            service = lyricsService,
            onPick = { document ->
                showRematch = false
                // The user's pick replaces the wrong match in cache
                // and sticks as this song's source.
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

/** 18 dp glyph in a 32 dp target — the player bar's only button shape. */
@Composable
internal fun SlimIconButton(
    tooltip: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    TooltipAnchor(tooltip = tooltip, modifier = modifier) {
        Box(
            modifier = Modifier.size(AudioBarLayout.ICON_TARGET_DP.dp)
                .clip(CircleShape)
                .background(
                    if (hovered) MaterialTheme.colorScheme.surfaceContainerHigh
                    else Color.Transparent
                )
                .hoverable(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(AudioBarLayout.ICON_GLYPH_DP.dp),
                contentAlignment = Alignment.Center
            ) {
                content()
            }
        }
    }
}

/** The one filled circle: 36 dp, hierarchy by fill, not size. */
@Composable
internal fun PlayCircleButton(
    playing: Boolean,
    accent: Color,
    tooltip: String,
    onClick: () -> Unit
) {
    TooltipAnchor(tooltip = tooltip) {
        Box(
            modifier = Modifier.size(AudioBarLayout.PLAY_BUTTON_DP.dp)
                .clip(CircleShape)
                .background(accent)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = tooltip,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AudioSideColumn(
    panel: AudioPanel,
    onPanel: (AudioPanel) -> Unit,
    onClose: () -> Unit,
    lyricsContent: @Composable () -> Unit,
    queueContent: @Composable () -> Unit,
    effectsContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Queue | Lyrics pill: one column, one panel at a time.
            Row(
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(3.dp)
            ) {
                listOf(
                    AudioPanel.QUEUE to stringResource(Res.string.player_queue),
                    AudioPanel.LYRICS to stringResource(Res.string.player_lyrics)
                ).forEach { (target, label) ->
                    val selected = panel == target
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else Color.Transparent
                            )
                            .clickable(role = Role.Button) { onPanel(target) }
                            .padding(horizontal = 16.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold
                            else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            SlimIconButton(
                tooltip = stringResource(Res.string.player_effects_karaoke),
                onClick = { onPanel(AudioPanel.EFFECTS) }
            ) {
                Icon(
                    Icons.Filled.Tune, contentDescription = null,
                    tint = if (panel == AudioPanel.EFFECTS) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
            SlimIconButton(
                tooltip = stringResource(Res.string.player_close_player),
                onClick = onClose
            ) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(modifier = Modifier.weight(1f)) {
            when (panel) {
                AudioPanel.LYRICS -> lyricsContent()
                AudioPanel.QUEUE -> queueContent()
                AudioPanel.EFFECTS -> effectsContent()
                AudioPanel.NONE -> Unit
            }
        }
    }
}

/**
 * Everything that does not earn bar space lives here, one click
 * away: speed, sleep timer, seek step, volume steps, the controls
 * toggles, and whatever the narrow-width overflow order dropped.
 */
@Composable
private fun AudioOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    widthDp: Float,
    rate: Float,
    podcastMode: Boolean,
    sleepTimer: SleepTimer,
    autoHideControls: Boolean,
    controlsVisible: Boolean,
    shuffle: Boolean,
    repeatMode: RepeatMode,
    volumeUi: Int,
    onRate: (Float) -> Unit,
    onSleep: (SleepTimer) -> Unit,
    onAutoHide: (Boolean) -> Unit,
    onShowControls: (Boolean) -> Unit,
    onShuffle: (Boolean) -> Unit,
    onRepeat: () -> Unit,
    onEffects: () -> Unit,
    onQueue: () -> Unit = {},
    onSeekBy: (Long) -> Unit,
    seekStepMs: Long,
    onVolume: (Int) -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (widthDp < 700f) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.player_shuffle)) },
                leadingIcon = {
                    if (shuffle) Icon(Icons.Filled.Check, contentDescription = null)
                },
                onClick = { onShuffle(!shuffle) }
            )
            DropdownMenuItem(
                text = {
                    Text(stringResource(Res.string.player_repeat, repeatMode))
                },
                onClick = { onRepeat() }
            )
        }
        if (widthDp < 1100f) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.player_effects_karaoke)) },
                onClick = { onDismiss(); onEffects() }
            )
        }
        if (widthDp < 400f) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.player_queue)) },
                onClick = { onDismiss(); onQueue() }
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.player_back)) },
            onClick = { onSeekBy(-seekStepMs) }
        )
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.player_forward)) },
            onClick = { onSeekBy(seekStepMs) }
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(Res.string.player_volume) + "  $volumeUi%"
                )
            },
            onClick = {}
        )
        DropdownMenuItem(
            text = { Text("− 5%") },
            onClick = { onVolume(volumeUi - 5) }
        )
        DropdownMenuItem(
            text = { Text("+ 5%") },
            onClick = { onVolume(volumeUi + 5) }
        )
        val speeds = if (podcastMode) {
            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        } else {
            listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
        }
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(Res.string.player_speed) + "  " +
                        stringResource(Res.string.player_rate_value, rate)
                )
            },
            onClick = {}
        )
        speeds.forEach { value ->
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.player_rate_value, value)) },
                leadingIcon = {
                    if (value == rate) Icon(Icons.Filled.Check, contentDescription = null)
                },
                onClick = { onDismiss(); onRate(value) }
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.player_sleep_timer)) },
            leadingIcon = { Icon(Icons.Filled.Bedtime, contentDescription = null) },
            onClick = {}
        )
        SleepTimer.CHOICES.forEach { choice ->
            DropdownMenuItem(
                text = {
                    Text(
                        when (choice) {
                            SleepTimer.Off -> stringResource(Res.string.player_off)
                            is SleepTimer.Minutes -> stringResource(
                                Res.string.player_minutes_value, choice.minutes
                            )
                            SleepTimer.EndOfTrack ->
                                stringResource(Res.string.player_sleep_end_of_track)
                        }
                    )
                },
                leadingIcon = {
                    if (choice == sleepTimer) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                    }
                },
                onClick = { onDismiss(); onSleep(choice) }
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.player_auto_hide_controls)) },
            leadingIcon = {
                if (autoHideControls) Icon(Icons.Filled.Check, contentDescription = null)
            },
            onClick = { onAutoHide(!autoHideControls) }
        )
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.player_show_controls)) },
            leadingIcon = {
                if (controlsVisible) Icon(Icons.Filled.Check, contentDescription = null)
            },
            onClick = { onShowControls(!controlsVisible) }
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
    searchingSource: String? = null,
    onRetrySearch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(horizontal = 4.dp)) {
        Box(modifier = Modifier.weight(1f)) {
            when {
                resolution == null && document == null -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (searchingSource != null) {
                            stringResource(
                                Res.string.player_searching_lyrics_source,
                                LyricsSourceIds.label(searchingSource)
                            )
                        } else {
                            stringResource(Res.string.player_looking_lyrics)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                rawDocument?.instrumental == true -> Text(
                    text = stringResource(Res.string.player_track_instrumental),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(8.dp)
                )
                document == null || document.lines.isEmpty() -> Column(
                    modifier = Modifier.padding(8.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.player_no_lyrics_yet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onRetrySearch) {
                        Text(stringResource(Res.string.player_search_again))
                    }
                }
                else -> {
                    val listState = rememberLazyListState()
                    var lastUserScrollAt by remember { mutableLongStateOf(0L) }
                    val activeIndex = document.activeLineIndex(
                        positionMs, effectiveOffsetMs
                    )
                    val latestActive by rememberUpdatedState(activeIndex)
                    LaunchedEffect(listState.isScrollInProgress) {
                        if (listState.isScrollInProgress) {
                            lastUserScrollAt = System.currentTimeMillis()
                        }
                    }
                    // Glide-follow: active line rests above middle.
                    // Free scroll pauses following; after a few
                    // seconds it glides back, never fighting the wheel.
                    LaunchedEffect(activeIndex) {
                        if (activeIndex >= 0 &&
                            System.currentTimeMillis() - lastUserScrollAt > 4_000
                        ) {
                            val viewport = listState.layoutInfo.viewportSize.height
                            listState.animateScrollToItem(
                                activeIndex, scrollOffset = -(viewport / 3)
                            )
                        }
                    }
                    LaunchedEffect(lastUserScrollAt) {
                        if (lastUserScrollAt == 0L) return@LaunchedEffect
                        delay(4_000)
                        val target = latestActive
                        if (target >= 0 && !listState.isScrollInProgress) {
                            val viewport = listState.layoutInfo.viewportSize.height
                            listState.animateScrollToItem(
                                target, scrollOffset = -(viewport / 3)
                            )
                        }
                    }
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(document.lines) { index, line ->
                            LyricsLineRow(
                                line = line,
                                isActive = index == activeIndex,
                                activeWordIndex = if (index == activeIndex) {
                                    document.activeWordIndex(
                                        line, positionMs, effectiveOffsetMs
                                    )
                                } else {
                                    -1
                                },
                                onClick = {
                                    lastUserScrollAt = 0L
                                    onSeekLine(line)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Footer: source (click = per-song picker), timing nudge,
        // wrong-song re-match, editor. Small, always reachable.
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onOpenSourcePicker, modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        rawDocument == null && searchingSource != null ->
                            stringResource(
                                Res.string.player_searching_lyrics_source,
                                LyricsSourceIds.label(searchingSource)
                            )
                        rawDocument == null ->
                            stringResource(Res.string.player_lyrics_searching)
                        else -> stringResource(
                            Res.string.player_lyrics_from,
                            lyricsSourceText(rawDocument.sourceId),
                            lyricsKindText(LyricsSelector.kindKey(rawDocument))
                        )
                    },
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SlimIconButton(
                tooltip = stringResource(Res.string.player_lyrics_improve),
                onClick = onOpenEditor
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.player_lyrics_nudge),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            SlimIconButton(
                tooltip = stringResource(Res.string.player_earlier),
                onClick = { onNudge(-100) }
            ) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
            }
            TextButton(onClick = onResetNudge) {
                Text("%+.2f s".format(nudgeMs / 1000.0), fontSize = 12.sp)
            }
            SlimIconButton(
                tooltip = stringResource(Res.string.player_later),
                onClick = { onNudge(100) }
            ) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
            }
        }
        TextButton(onClick = onOpenRematch) {
            Text(stringResource(Res.string.player_wrong_song), fontSize = 12.sp)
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
    val accent = MaterialTheme.colorScheme.primary
    val base = MaterialTheme.colorScheme.onSurface
    val dim = base.copy(alpha = 0.45f)
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        line.singer?.let { singer ->
            Text(
                text = singer,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val words = line.words
        if (words.isEmpty()) {
            Text(
                text = line.text,
                fontSize = 20.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                color = if (isActive) base else dim
            )
        } else {
            // Word-by-word sweep (real or estimated timings): sung
            // words full, current word accent, ahead dim.
            Text(
                text = buildAnnotatedString {
                    words.forEachIndexed { index, word ->
                        val style = when {
                            !isActive -> SpanStyle(color = dim)
                            index < activeWordIndex -> SpanStyle(color = base)
                            index == activeWordIndex -> SpanStyle(
                                color = accent, fontWeight = FontWeight.ExtraBold
                            )
                            else -> SpanStyle(color = dim)
                        }
                        withStyle(style) { append(word.text) }
                        if (index < words.lastIndex &&
                            !word.text.endsWith(" ") &&
                            !words[index + 1].text.startsWith(" ")
                        ) {
                            append(" ")
                        }
                    }
                },
                fontSize = 20.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold
            )
        }
        line.translation?.let { translation ->
            Text(
                text = translation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        line.romanisation?.let { romanisation ->
            Text(
                text = romanisation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
    Column(modifier = modifier.padding(horizontal = 4.dp)) {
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
                    SlimIconButton(
                        tooltip = stringResource(Res.string.player_move_up),
                        onClick = { service.moveItem(index, index - 1) }) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(Res.string.player_move_up))
                    }
                    SlimIconButton(
                        tooltip = stringResource(Res.string.player_move_down),
                        onClick = { service.moveItem(index, index + 1) }) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(Res.string.player_move_down))
                    }
                    SlimIconButton(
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
    Column(modifier = modifier.padding(horizontal = 4.dp)) {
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
                SlimIconButton(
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
