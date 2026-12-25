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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.Button
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.drdisagree.teledrive.desktop.media.player.audio.audioGlyphPlaying
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaylistStore
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPresetStore
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.media.player.audio.CoverArtLookup
import com.drdisagree.teledrive.desktop.media.player.audio.CoverSearchStage
import com.drdisagree.teledrive.desktop.media.player.audio.CoverArtStore
import com.drdisagree.teledrive.desktop.media.player.audio.EngineIdentity
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsDocumentMerge
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSearchDecision
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSearchPolicy
import com.drdisagree.teledrive.desktop.media.player.audio.filterPlaylistNames
import com.drdisagree.teledrive.desktop.media.player.audio.filterQueueIndices
import com.drdisagree.teledrive.desktop.media.player.audio.queuePageTarget
import com.drdisagree.teledrive.desktop.window.SwitchKeySuspender
import com.drdisagree.teledrive.desktop.ui.ViewerTextInputFocus
import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
import com.drdisagree.teledrive.desktop.media.player.audio.SongToken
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
import com.drdisagree.teledrive.desktop.resources.player_back
import com.drdisagree.teledrive.desktop.resources.player_close_player
import com.drdisagree.teledrive.desktop.resources.player_delete_named
import com.drdisagree.teledrive.desktop.resources.player_delete_preset
import com.drdisagree.teledrive.desktop.resources.player_earlier
import com.drdisagree.teledrive.desktop.resources.player_effects_karaoke
import com.drdisagree.teledrive.desktop.resources.player_forward
import com.drdisagree.teledrive.desktop.resources.player_karaoke
import com.drdisagree.teledrive.desktop.resources.player_karaoke_cache
import com.drdisagree.teledrive.desktop.resources.player_later
import com.drdisagree.teledrive.desktop.resources.player_search_again
import com.drdisagree.teledrive.desktop.resources.player_searching_lyrics_source
import com.drdisagree.teledrive.desktop.resources.player_looking_lyrics
import com.drdisagree.teledrive.desktop.resources.player_lyrics
import com.drdisagree.teledrive.desktop.resources.player_lyrics_from
import com.drdisagree.teledrive.desktop.resources.player_lyrics_improve
import com.drdisagree.teledrive.desktop.resources.player_lyrics_nudge
import com.drdisagree.teledrive.desktop.resources.player_lyrics_source_title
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
import com.drdisagree.teledrive.desktop.resources.player_up_next_count
import com.drdisagree.teledrive.desktop.resources.player_now_playing_row
import com.drdisagree.teledrive.desktop.resources.player_save_playlist_explain
import com.drdisagree.teledrive.desktop.resources.player_playlist_name_hint
import com.drdisagree.teledrive.desktop.resources.player_playlist_exists
import com.drdisagree.teledrive.desktop.resources.player_playlist_saved
import com.drdisagree.teledrive.desktop.resources.player_playlist_play
import com.drdisagree.teledrive.desktop.resources.player_playlist_song_count
import com.drdisagree.teledrive.desktop.resources.player_playlist_deleted
import com.drdisagree.teledrive.desktop.resources.player_undo
import com.drdisagree.teledrive.desktop.resources.player_save_queue
import com.drdisagree.teledrive.desktop.resources.player_save_sound_as
import com.drdisagree.teledrive.desktop.resources.player_shuffle
import com.drdisagree.teledrive.desktop.resources.player_sleep_end_of_track
import com.drdisagree.teledrive.desktop.resources.player_background_playback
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
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollbar
import com.drdisagree.teledrive.presentation.components.TooltipAnchor
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private enum class AudioPanel { NONE, LYRICS, QUEUE, EFFECTS }

private enum class CoverStatus { LOADING, FOUND, NONE }

/**
 * The audio player face: the Android stock player's design at
 * PC screen size (2.1.5), keeping only the Limusic bottom-bar
 * button layout he likes ([AudioBarLayout], frozen). Calculated
 * regions from [AudioFaceLayout] — reserved header, artwork
 * card anchored to the top of its region, title/artist/album,
 * plain space, opaque lyrics/queue panel region, resume row,
 * bottom bar — never overlays, so the pill cannot sit under
 * the header and the side arrows cannot sit on the lyrics.
 * One token set ([AudioPlayerTokens], accent = theme primary);
 * the cover's only job is the quiet average-colour stage
 * gradient (0.16 light / 0.32 dark). No blurred cover, no
 * lyrics on the main screen, no current-lyric line under the
 * title. The panel opens by default at wide windows and
 * becomes a modal sheet below 900 dp; the bar never hides.
 *
 * Playback lives in [AudioPlaybackService]. Leaving this
 * surface follows the shared background-playback setting
 * (same toggle as the video player, one persisted value):
 * on keeps the song playing in the mini player, off stops
 * it. The toggle lives in the 3-dot options panel.
 * H and a left-click on the artwork toggle the panel — visible,
 * two-way, and play/pause stays put.
 */
@Composable
internal fun MpvAudioPlayer(
    fileId: String,
    title: String,
    queueItems: List<AudioQueueItem>,
    startIndex: Int,
    modifier: Modifier = Modifier,
    backgroundPlayback: Boolean = false,
    onBackgroundPlaybackChange: (Boolean) -> Unit = {},
    onControlsVisibilityChange: (Boolean) -> Unit = {},
    /** Height the shell header owns above this face; the stage
     *  starts below it, never under it (Android top reserve). */
    topReserveDp: Int = AudioFaceLayout.HEADER_DP
) {
    val service = AudioPlaybackService.instance
    // F5: toggle writes local state synchronously; the leave
    // decision below reads it, never the async persisted echo.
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
    // While this full face is on screen the shell mini pill
    // stands down (one control set at one place, problem 20).
    // Leaving (back/close) with background playback off stops
    // the song; on keeps it in the mini player. A switch that
    // already opened a new full surface supersedes this leave.
    DisposableEffect(service) {
        service.registerFullPlayerSurface()
        onDispose {
            service.unregisterFullPlayerSurface()
            val session = service.session.value
            val action = backgroundLeaveAction(
                backgroundPlaybackEnabled =
                    latestBackgroundPlayback.value,
                hasSession = session.hasSession,
                finished = session.finished,
                supersededByNewSurface =
                    service.fullPlayerSurfaces.value > 0
            )
            if (action == BackgroundLeaveAction.STOP) {
                service.scheduleStopIfNoSurface()
            }
        }
    }
    val session by service.session.collectAsState()
    val engineState by service.engineState.collectAsState()
    val intendedPaused by service.intendedPaused.collectAsState()
    // Queue-end / first-song word (slice 5): shown as a pill
    // above the bar for a few seconds, then gone. Seq-keyed so
    // a repeat press re-shows it.
    val audioNotice by service.notice.collectAsState()
    var shownNotice by remember { mutableStateOf<String?>(null) }
    // A notice from before this surface mounted is stale news.
    var seenNoticeSeq by remember {
        mutableLongStateOf(audioNotice?.seq ?: 0L)
    }
    LaunchedEffect(audioNotice?.seq) {
        val notice = audioNotice ?: return@LaunchedEffect
        if (notice.seq == seenNoticeSeq) return@LaunchedEffect
        seenNoticeSeq = notice.seq
        shownNotice = notice.message
        delay(2_500)
        if (shownNotice == notice.message) shownNotice = null
    }
    val storagePaths = koinInject<AppStoragePaths>()
    val thumbnailStore = koinInject<ThumbnailStore>()
    val settingsRepository = koinInject<SettingsRepository>()
    val fileRepository = koinInject<
        com.drdisagree.teledrive.domain.repository.FileRepository>()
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
    // The surface only ever *ensures* its queue: the service
    // decides whether this mount is an explicit open of a
    // different song or a remount/recomposition/folder refresh,
    // which must never switch or restart the playing song
    // (2.1.3: clicking Lyrics switched the song).
    LaunchedEffect(queueItems.map { it.fileId }, fileId) {
        service.ensureQueue(queueItems, startIndex, fileId)
    }

    val currentItem = session.currentItem
    val currentFileId = currentItem?.fileId ?: fileId
    val currentTitle = currentItem?.title ?: title
    // The one identity every async result must still match.
    val songToken = SongToken(session.generation, currentFileId)

    // Track identity beyond the filename: embedded tags from the
    // engine win where they exist (#3) — but only when the engine
    // has actually loaded THIS song. While the next song's
    // address resolves, the engine still reports the previous
    // song's tags; merging those dressed the new title with the
    // old song's art and lyrics and cached them under the new
    // song (2.1.3 mismatch chaos). Until the engine owns this
    // song, the queue item's own name/duration are the truth.
    // Ownership is proven, not assumed: on a next press the
    // engine still reports the previous song's tags/duration/
    // position for a beat, and dressing the new song in them
    // was the 2.1.6 straddle (header+art advanced, centre and
    // bottom bar stayed). Until the service confirms the engine
    // moved off its pre-advance snapshot, the queue item's own
    // name/duration are the truth — every surface switches in
    // the same frame.
    val engineOwnsSong = session.engineConfirmed &&
        EngineIdentity.tagsBelong(session.engineFileId, currentFileId)
    val confirmedEngineFileId =
        if (engineOwnsSong) session.engineFileId else null
    val displayDurationMs = EngineIdentity.displayDurationMs(
        engineFileId = confirmedEngineFileId,
        currentFileId = currentFileId,
        engineDurationMs = engineState.durationMs,
        queueDurationMs = currentItem?.durationMs ?: 0L
    )
    val displayEnginePositionMs = EngineIdentity.displayPositionMs(
        engineFileId = confirmedEngineFileId,
        currentFileId = currentFileId,
        enginePositionMs = engineState.positionMs,
        // The readout agrees with the "Resumed at …" banner from
        // the first frame instead of sitting on 0:00 (2.1.5).
        resumedPositionMs = session.resumedPositionMs
    )
    val fileNameMeta = remember(currentTitle, currentItem?.durationMs) {
        TrackMetadata.fromFileName(currentTitle, durationMs = currentItem?.durationMs ?: 0L)
    }
    val meta = remember(
        fileNameMeta, engineOwnsSong, engineState.mediaTitle,
        engineState.mediaArtist, engineState.mediaAlbum, displayDurationMs
    ) {
        val merged = if (engineOwnsSong) {
            TrackMetadata.merge(
                fileNameMeta,
                engineState.mediaTitle, engineState.mediaArtist,
                engineState.mediaAlbum
            )
        } else {
            fileNameMeta
        }
        merged.copy(
            durationMs = when {
                fileNameMeta.durationMs > 0 -> fileNameMeta.durationMs
                else -> displayDurationMs
            }
        )
    }

    // Cover art (#19): cached art, Telegram/local thumbnail, embedded
    // art from the stream head, then a validated online lookup. The
    // face says which state it is in; the placeholder is last resort.
    // Each identity is searched at most once per song visit and
    // every write is token-checked: art found for a song the user
    // already left is discarded, never shown or cached under the
    // song now playing, and found art is never re-checked or
    // blanked by a metadata refinement (2.1.3).
    var coverBytes by remember(currentFileId) { mutableStateOf<ByteArray?>(null) }
    var coverStatus by remember(currentFileId) { mutableStateOf(CoverStatus.LOADING) }
    var coverStage by remember(currentFileId) {
        mutableStateOf<CoverSearchStage?>(null)
    }
    var coverRetryTick by remember(currentFileId) { mutableIntStateOf(0) }
    var coverHandledRetryTick by remember(currentFileId) {
        mutableIntStateOf(0)
    }
    val coverSearchedIdentities = remember(currentFileId) {
        mutableSetOf<String>()
    }
    var coverStreamHeadTried by remember(currentFileId) {
        mutableStateOf(false)
    }
    val coverIdentity = listOf(
        LyricsMatch.normalize(meta.title),
        LyricsMatch.normalize(meta.artist),
        (meta.durationMs / 1000).toString()
    ).joinToString("|")
    // Stream-head cover read is deferred (2.1.12) until the
    // engine owns this song AND playback is past the opening
    // seconds: reading the head earlier competes with the
    // stream prime that is still feeding the first audio.
    val coverStreamHeadReady = engineOwnsSong &&
        engineState.positionMs > 2_000L
    LaunchedEffect(
        songToken, coverIdentity, coverRetryTick, engineOwnsSong,
        coverStreamHeadReady
    ) {
        if (coverBytes != null) {
            coverStatus = CoverStatus.FOUND
            return@LaunchedEffect
        }
        if (coverRetryTick == coverHandledRetryTick &&
            coverIdentity in coverSearchedIdentities &&
            // Embedded art in the stream head can only be read
            // once the engine owns this song and playback is
            // past the defer window: that one re-check is
            // allowed, then the state settles for good.
            (!coverStreamHeadReady || coverStreamHeadTried)
        ) {
            // Already searched this exact identity: keep the
            // settled state instead of flashing "checking" again.
            return@LaunchedEffect
        }
        coverSearchedIdentities += coverIdentity
        coverHandledRetryTick = coverRetryTick
        coverStatus = CoverStatus.LOADING
        coverStage = null
        val token = songToken
        val localPath = currentItem?.localPath
        // The stream head is only read when it addresses this
        // song and the defer window has passed. The tried flag
        // stays unset until the head is actually read (below),
        // so an earlier cached/local hit or a not-yet-ready
        // pass never burns the one stream-head attempt.
        val streamMrl = if (coverStreamHeadReady) {
            service.currentMrl
                ?.takeIf { service.currentMrlFileId == currentFileId }
        } else {
            null
        }
        var searchedOnline = false
        val found = withContext(Dispatchers.IO) {
            coverArtStore.load(currentFileId)
                ?: runCatching {
                    thumbnailStore.thumbnailBytes(currentFileId)
                }.getOrNull()
                ?: localPath?.let { EmbeddedCoverArt.extract(File(it)) }
                ?: streamMrl?.let {
                    coverStreamHeadTried = true
                    EmbeddedCoverArt.extractFromStreamHead(it)
                }
                ?: if (coverArtStore.recentlyMissed(
                        currentFileId, coverIdentity
                    )
                ) {
                    null
                } else {
                    searchedOnline = true
                    CoverArtLookup.fetch(meta) { stage ->
                        if (service.session.value.token == token) {
                            coverStage = stage
                        }
                    }
                }
        }
        // Stale result for a song already left: discard whole.
        if (service.session.value.token != token) return@LaunchedEffect
        if (found != null) {
            coverBytes = found
            coverStatus = CoverStatus.FOUND
            withContext(Dispatchers.IO) {
                coverArtStore.save(currentFileId, found)
            }
        } else {
            coverStatus = CoverStatus.NONE
            if (searchedOnline) {
                withContext(Dispatchers.IO) {
                    coverArtStore.markMissed(currentFileId, coverIdentity)
                }
            }
        }
    }
    // The cover's average colour: stage gradient plus, when
    // adapt-to-artwork is on, the control accent (2.1.19). Per song: a new song's stage is plain theme
    // surface until its own art lands, never the last song's tint.
    var coverAverage by remember(currentFileId) { mutableStateOf<Color?>(null) }
    LaunchedEffect(songToken, coverBytes) {
        val bytes = coverBytes ?: return@LaunchedEffect
        val token = songToken
        val average = withContext(Dispatchers.Default) {
            CoverColour.average(bytes)
        }
        if (service.session.value.token == token && average != null) {
            coverAverage = average
        }
    }

    // Lyrics for the playing song. One search plus at most one
    // refinement upgrade, then settled per file (slice 5);
    // synced lyrics already showing are never re-searched or
    // replaced by a worse verdict; a result for a song already
    // left is discarded whole (2.1.3: endless searching, and
    // found lyrics lost to "No lyrics found").
    var resolution by remember(currentFileId) { mutableStateOf<LyricsResolution?>(null) }
    var chosenDocument by remember(currentFileId) { mutableStateOf<LyricsDocument?>(null) }
    var lyricsSearchingSource by remember(currentFileId) {
        mutableStateOf<String?>(null)
    }
    var lyricsRetryTick by remember(currentFileId) { mutableIntStateOf(0) }
    var lyricsHandledRetryTick by remember(currentFileId) {
        mutableIntStateOf(0)
    }
    val lyricsSearchedIdentities = remember(currentFileId) {
        mutableSetOf<String>()
    }
    var nudgeMs by remember(currentFileId) {
        mutableLongStateOf(lyricsStore.timingOffsetMs(currentFileId))
    }
    val lyricsIdentity = listOf(
        LyricsMatch.normalize(meta.title),
        LyricsMatch.normalize(meta.artist),
        (meta.durationMs / 1000).toString()
    ).joinToString("|")
    LaunchedEffect(songToken, lyricsIdentity, lyricsRetryTick) {
        val forceRetry = lyricsRetryTick != lyricsHandledRetryTick
        // Slice 5 (D12/D43): one search, at most one upgrade on
        // identity refinement, then the per-file settled verdict
        // answers revisits from cache. Manual retry is the only
        // door back to the network.
        val settled = withContext(Dispatchers.IO) {
            lyricsStore.settledVerdict(currentFileId)
        }
        val decision = LyricsSearchPolicy.decide(
            existing = chosenDocument,
            searchedIdentities = lyricsSearchedIdentities,
            identity = lyricsIdentity,
            forceRetry = forceRetry,
            settled = settled
        )
        if (decision == LyricsSearchDecision.SKIP) {
            lyricsSearchingSource = null
            // A skipped first look (settled synced/instrumental
            // already showing is impossible here, but a settled
            // verdict with nothing loaded must not sit on
            // "Looking…" forever): mark the panel decided.
            if (resolution == null && chosenDocument != null) {
                resolution = LyricsResolution(
                    document = chosenDocument,
                    perSource = emptyMap(),
                    statuses = emptyMap()
                )
            }
            return@LaunchedEffect
        }
        if (decision == LyricsSearchDecision.SEARCH) {
            lyricsSearchedIdentities += lyricsIdentity
        }
        lyricsHandledRetryTick = lyricsRetryTick
        val token = songToken
        val resolved = try {
            withContext(Dispatchers.IO) {
                lyricsService.resolve(
                    currentFileId, meta,
                    forceRetry = forceRetry,
                    onProgress = { sourceId ->
                        // Never "Searching…" over lyrics already
                        // showing: an upgrade search is silent and
                        // upgrades in place.
                        if (service.session.value.token == token &&
                            LyricsSearchPolicy.showSearching(
                                chosenDocument
                            )
                        ) {
                            lyricsSearchingSource = sourceId
                        }
                    },
                    onPlainFound = { plain ->
                        // Plain shown instantly (2.1.24); the
                        // race keeps running silently and a
                        // synced cut upgrades in place.
                        if (service.session.value.token == token) {
                            chosenDocument =
                                LyricsDocumentMerge.keepBest(
                                    chosenDocument, plain
                                )
                            lyricsSearchingSource = null
                        }
                    }
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            null
        }
        if (service.session.value.token != token) return@LaunchedEffect
        lyricsSearchingSource = null
        if (resolved != null) {
            resolution = resolved
            chosenDocument = LyricsDocumentMerge.keepBest(
                chosenDocument, resolved.document
            )
        }
    }
    // Next-song warm-up (2.1.5 audio verdict: rapid-next sat on
    // placeholder art + "Searching … for lyrics"; real art and
    // lyrics landed only when he dwelled). After a short dwell
    // on this song, the next queue item's cover and lyrics are
    // fetched into their stores only — never shown for the
    // current song — so pressing next lands on real art.
    LaunchedEffect(currentFileId, session.currentIndex) {
        delay(800)
        val nextItem = session.queue
            .getOrNull(session.currentIndex + 1) ?: return@LaunchedEffect
        if (nextItem.fileId == currentFileId) return@LaunchedEffect
        val nextMeta = TrackMetadata.fromFileName(
            nextItem.title, durationMs = nextItem.durationMs
        )
        withContext(Dispatchers.IO) {
            runCatching {
                if (coverArtStore.load(nextItem.fileId) == null) {
                    val found = runCatching {
                        thumbnailStore.thumbnailBytes(nextItem.fileId)
                    }.getOrNull()
                        ?: nextItem.localPath?.let {
                            EmbeddedCoverArt.extract(File(it))
                        }
                        ?: CoverArtLookup.fetch(nextMeta) { }
                    if (found != null) {
                        coverArtStore.save(nextItem.fileId, found)
                    }
                }
            }
            runCatching {
                lyricsService.resolve(nextItem.fileId, nextMeta)
            }
        }
    }
    val rawDocument = chosenDocument
    val displayDocument = remember(rawDocument, displayDurationMs) {
        rawDocument?.let { doc ->
            if (doc.kind == LyricsKind.LINE) {
                estimateWordTimings(doc, displayDurationMs)
            } else {
                doc
            }
        }
    }
    val effectiveOffsetMs = (rawDocument?.fileOffsetMs ?: 0L) + nudgeMs +
        (maxCacheMb?.lyricsSyncOffsetMs ?: 0L)
    val currentFile by remember(currentFileId) {
        fileRepository.observeFile(currentFileId)
    }.collectAsState(initial = null)
    val isFavourite = currentFile?.isFavorite == true
    // The engine polls position every 250 ms; rendering lyrics
    // straight off the poll makes every line land up to a
    // quarter-second late and the word sweep jump in steps.
    // Interpolate between polls on the frame clock while playing.
    var displayPositionMs by remember(currentFileId) {
        mutableLongStateOf(displayEnginePositionMs)
    }
    LaunchedEffect(
        displayEnginePositionMs, engineState.playing, engineState.rate
    ) {
        val anchorPosition = displayEnginePositionMs
        // Animated-sync clock (2.1.24): interpolate between
        // polls, cap the lead so a stalled poll never runs the
        // sweep ahead of the sound, never run backwards on
        // poll jitter; a real seek snaps past 250 ms. The old
        // loop overwrote the held position with anchor+elapsed
        // every frame, so a jittered poll pulled the sweep
        // back and a buffering stall ran it seconds ahead.
        displayPositionMs = lyricsDisplayPositionMs(
            previousMs = displayPositionMs,
            anchorMs = anchorPosition,
            elapsedMs = 0L,
            rate = engineState.rate,
            playing = engineState.playing
        )
        if (!engineState.playing) return@LaunchedEffect
        val anchorFrame = withFrameMillis { it }
        while (true) {
            val frame = withFrameMillis { it }
            displayPositionMs = lyricsDisplayPositionMs(
                previousMs = displayPositionMs,
                anchorMs = anchorPosition,
                elapsedMs = frame - anchorFrame,
                rate = engineState.rate,
                playing = true
            )
        }
    }

    // Null = undecided: the panel opens by default where the
    // window has the room (wide), closed below it, until the
    // user touches it — then their choice sticks.
    var panel by remember { mutableStateOf<AudioPanel?>(null) }
    var panelClosedByUser by remember { mutableStateOf(false) }
    var faceWidthDp by remember { mutableFloatStateOf(0f) }
    fun effectivePanelFor(widthDp: Float): AudioPanel = when {
        panelClosedByUser -> AudioPanel.NONE
        panel != null -> panel!!
        AudioFaceLayout.panelOpenByDefault(widthDp.toInt()) ->
            AudioPanel.LYRICS
        else -> AudioPanel.NONE
    }
    var showSourcePicker by remember { mutableStateOf(false) }
    var showRematch by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    val seekDrag = remember { SeekDragController() }
    var volumeUi by remember { mutableIntStateOf(100) }
    var volumeDragging by remember { mutableStateOf(false) }
    // Local drag Float (2.1.12 flicker): thumb/readout follow
    // this while dragging, never the engine Int echo.
    var volumeDrag by remember { mutableStateOf<Float?>(null) }
    var volumeLastEmitted by remember { mutableStateOf<Int?>(null) }
    var showOverflow by remember { mutableStateOf(false) }
    val fullscreen = com.drdisagree.teledrive.desktop.ui
        .LocalFullscreenController.current
    // Escape ladder layer: overflow/dialogs close before
    // fullscreen exits. Playback is untouched by transitions.
    val audioLayerOpen by rememberUpdatedState(
        showOverflow || showSourcePicker || showRematch || showEditor
    )
    // W/E must never switch songs behind this face's own
    // dialogs or overflow menu (slice 5): suspend the window
    // switch route while any layer is open. The lease owns the
    // suspend/resume pairing (2.1.10): the old
    // DisposableEffect(audioLayerOpen) read the
    // rememberUpdatedState delegate at dispose time — already
    // false after the layer closed — so resume never ran and
    // W/E stayed dead in every viewer after the first menu or
    // dialog closed here.
    val switchKeySuspender = remember { SwitchKeySuspender() }
    SideEffect { switchKeySuspender.setOpen(audioLayerOpen) }
    DisposableEffect(Unit) {
        onDispose { switchKeySuspender.close() }
    }
    DisposableEffect(fullscreen) {
        val unregister = fullscreen?.registerEscapeHandler {
            if (audioLayerOpen) {
                showOverflow = false
                showSourcePicker = false
                showRematch = false
                showEditor = false
                true
            } else {
                false
            }
        }
        onDispose { unregister?.invoke() }
    }

    // The bar never hides on this face (see the class doc): the
    // shell is told controls are visible, once, and they stay.
    LaunchedEffect(Unit) { onControlsVisibilityChange(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    val toggleSideColumn = {
        if (effectivePanelFor(faceWidthDp) == AudioPanel.NONE) {
            panelClosedByUser = false
            panel = AudioPanel.LYRICS
        } else {
            panelClosedByUser = true
            panel = AudioPanel.NONE
        }
        interactionTick++
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    // Resync from the engine whenever not dragging (2.1.12):
    // the old volumeTouched latch blocked resync forever after
    // the first touch, so mini/keyboard changes never showed.
    LaunchedEffect(engineState.volume, volumeDragging) {
        if (!volumeDragging && volumeDrag == null) {
            volumeUi = engineState.volume
                .coerceIn(0, MAX_PLAYER_VOLUME)
        }
    }

    val seekStepMs = PlayerSettings.seekIntervalSeconds * 1000L
    val togglePlay = { service.togglePlay() }
    fun setVolume(value: Int) {
        volumeUi = value.coerceIn(0, MAX_PLAYER_VOLUME)
        service.setVolume(volumeUi)
    }
    fun onVolumeDrag(value: Float) {
        volumeDragging = true
        volumeDrag = value
        val quantized = quantizeSliderEmission(
            value, volumeLastEmitted,
            0f..MAX_PLAYER_VOLUME.toFloat()
        )
        if (quantized != null) {
            volumeLastEmitted = quantized
            setVolume(quantized)
        }
    }
    fun onVolumeDragEnd() {
        volumeDragging = false
        volumeDrag = null
        volumeLastEmitted = null
    }

    // One token set for the whole face; accent is the theme
    // primary and never changes with the song. The Player look
    // (theme/icon colour/backing) drives content + sheet exactly
    // as on the video face (2.1.10).
    val lookPrefs by settingsRepository.preferences
        .collectAsState(initial = null)
    val appDark = MaterialTheme.colorScheme.background.let {
        (0.299f * it.red + 0.587f * it.green + 0.114f * it.blue) < 0.5f
    }
    val chromeTokens = com.drdisagree.teledrive.domain.model
        .playerChromeTokens(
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
    val tokens = AudioPlayerTokens.from(
        MaterialTheme.colorScheme, chromeTokens,
        coverAverage = coverAverage,
        adaptToArtwork =
            lookPrefs?.adaptColorsToArtwork != false
    )

    // Flat chrome (2.1.12): no halo drawn; provider kept.
    androidx.compose.runtime.CompositionLocalProvider(
        LocalChromeHalo provides tokens.halo,
        // R1 audit: default text/glyph/hover colour on the
        // whole face is the panel foreground, never the app
        // theme's (Light panel in a dark app and vice versa).
        androidx.compose.material3.LocalContentColor provides
            tokens.content
    ) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.stageBackground)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // Typing owns its keys (2.1.10): this preview
                // handler runs before the focused field, so
                // without the guard K/H/M/F/J/L, Space and the
                // arrows were stolen from the queue search,
                // playlist-name, preset-name and lyrics fields
                // inside this face. W/E are guarded the same
                // way at the window route.
                if (ViewerTextInputFocus.isTextInputFocused) {
                    return@onPreviewKeyEvent false
                }
                interactionTick++
                when (event.key) {
                    Key.Spacebar, Key.K -> { togglePlay(); true }
                    Key.H -> { toggleSideColumn(); true }
                    Key.DirectionRight -> { service.seekBy(seekStepMs); true }
                    Key.DirectionLeft -> { service.seekBy(-seekStepMs); true }
                    Key.DirectionUp -> { setVolume(volumeUi + 5); true }
                    Key.DirectionDown -> { setVolume(volumeUi - 5); true }
                    Key.M -> { service.setMuted(!engineState.muted); true }
                    Key.F -> {
                        fullscreen?.toggle(
                            com.drdisagree.teledrive.desktop.ui
                                .FullscreenSource.F_KEY
                        )
                        fullscreen != null
                    }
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
    ) {
        val widthDp = maxWidth
        SideEffect { faceWidthDp = widthDp.value }
        // The Android stage: a soft vertical gradient of the
        // artwork's average colour at 0.16/0.32, fading into the
        // stage surface. No blurred cover image behind text.
        // Cover-colour wash, with its off switch (2.1.19).
        coverAverage?.takeIf {
            lookPrefs?.adaptColorsToArtwork != false
        }?.let { average ->
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(
                            CoverColour.stageTint(average, tokens.darkTheme),
                            Color.Transparent
                        )
                    )
                )
            )
        }
        val effectivePanel = effectivePanelFor(widthDp.value)
        val plan = AudioFaceLayout.plan(
            widthDp = widthDp.value.toInt(),
            heightDp = maxHeight.value.toInt(),
            panelOpen = effectivePanel != AudioPanel.NONE,
            resumeShown = session.resumedPositionMs != null,
            topReserveDp = topReserveDp
        )
        // The shell keeps its side arrows out of the panel
        // region from this geometry.
        LaunchedEffect(effectivePanel, plan.panelModal, plan.panel?.width) {
            service.publishAudioFacePanel(
                open = effectivePanel != AudioPanel.NONE,
                modal = plan.panelModal,
                widthDp = plan.panel?.width ?: 0
            )
        }
        val openPanel = { target: AudioPanel ->
            if (effectivePanel == target) {
                panelClosedByUser = true
                panel = AudioPanel.NONE
            } else {
                panelClosedByUser = false
                panel = target
            }
            interactionTick++
        }

        @Composable
        fun SidePanel(modifier: Modifier = Modifier) {
            AudioSideColumn(
                panel = effectivePanel,
                tokens = tokens,
                onPanel = { openPanel(it) },
                onClose = {
                    panelClosedByUser = true
                    panel = AudioPanel.NONE
                },
                lyricsContent = {
                    if (maxCacheMb?.showLyrics == false) {
                        Text(
                            text = "Lyrics are off. Turn them on in " +
                                "Settings \u2192 Playback \u2192 Lyrics.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.content,
                            modifier = Modifier.padding(12.dp)
                        )
                    } else LyricsPanel(
                        document = displayDocument,
                        rawDocument = rawDocument,
                        resolution = resolution,
                        searchingSource = lyricsSearchingSource,
                        onRetrySearch = {
                            // A retry clears the old verdict first:
                            // searching XOR none-found, never both.
                            resolution = null
                            lyricsRetryTick++
                        },
                        positionMs = displayPositionMs,
                        effectiveOffsetMs = effectiveOffsetMs,
                        nudgeMs = nudgeMs,
                        onNudge = { delta ->
                            nudgeMs = (nudgeMs + delta)
                                .coerceIn(-30_000, 30_000)
                            lyricsStore.setTimingOffsetMs(currentFileId, nudgeMs)
                        },
                        onResetNudge = {
                            nudgeMs = 0
                            lyricsStore.setTimingOffsetMs(currentFileId, 0)
                        },
                        onSeekLine = { line ->
                            // Click a line = play that part
                            // (2.1.24): timed lines seek and
                            // play; plain/untimed lines are
                            // inert and never seek.
                            lyricSeekTargetMs(
                                lineStartMs = line.startMs,
                                offsetMs = effectiveOffsetMs,
                                durationMs = displayDurationMs
                            )?.let { target ->
                                service.seekToLineAndPlay(target)
                            }
                        },
                        textScale = maxCacheMb?.lyricsTextScale ?: 1f,
                        onTextScale = { scale ->
                            scope.launch {
                                settingsRepository.update {
                                    it.copy(lyricsTextScale = scale)
                                }
                            }
                        },
                        onOpenSourcePicker = { showSourcePicker = true },
                        onOpenRematch = { showRematch = true },
                        onOpenEditor = { showEditor = true },
                        accent = tokens.accentText,
                        tokens = tokens,
                        showRomanisation =
                            maxCacheMb?.lyricsRomanizationLanguages
                                ?.isNotEmpty() != false,
                        modifier = Modifier.fillMaxSize()
                    )
                },
                queueContent = {
                    QueuePanel(
                        service = service,
                        playlistStore = playlistStore,
                        accent = tokens.accentText,
                        tokens = tokens,
                        modifier = Modifier.fillMaxSize()
                    )
                },
                effectsContent = {
                    EffectsPanel(
                        service = service,
                        presetStore = presetStore,
                        vocalService = vocalService,
                        accent = tokens.accent,
                        tokens = tokens,
                        // Live local path: the session item is a
                        // snapshot from when the queue started, so
                        // a download landing mid-song would leave
                        // karaoke gated forever. The surface's
                        // queue items refresh from the file list.
                        currentItem = currentItem?.let { item ->
                            val livePath = queueItems
                                .firstOrNull { it.fileId == item.fileId }
                                ?.localPath
                            if (livePath != null) {
                                item.copy(localPath = livePath)
                            } else {
                                item
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                },
                modifier = modifier
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Reserved header region: the stage starts below the
            // shell header, never under it.
            Spacer(Modifier.height(topReserveDp.dp))
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                // -- Stage: artwork card, title, artist, album,
                // plain space. Anchored to the top of its region
                // and centred in the stage span the plan decided,
                // so the panel opening re-centres it and nothing
                // can push it under the header or the arrows.
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    // Scrollable + clipped to the stage region
                    // (2.1.10): a long two-line title plus artist
                    // and album on a switch used to overflow the
                    // column over the bottom bar / header. Now it
                    // scrolls inside its own region, with the
                    // visible scrollbar beside it.
                    val stageScrollState = rememberScrollState()
                    Box(modifier = Modifier.fillMaxHeight()) {
                    Column(
                        modifier = Modifier
                            .width(plan.artworkBlock.width.dp)
                            .fillMaxHeight()
                            .verticalScroll(stageScrollState)
                            .padding(
                                top = AudioFaceLayout.ARTWORK_TOP_PAD_DP.dp,
                                end = 14.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(plan.cardEdgeDp.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(
                                    tokens.content
                                        .copy(alpha = 0.08f)
                                )
                                .semantics {
                                    contentDescription = "Album artwork"
                                }
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { toggleSideColumn() },
                                        onDoubleTap = { togglePlay() }
                                    )
                                }
                                // Swipe the cover to change song
                                // (2.1.19, replaces corner arrows):
                                // horizontal only, so stage scroll
                                // and lyrics scroll never switch.
                                .pointerInput(Unit) {
                                    var totalDx = 0f
                                    var totalDy = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            totalDx = 0f; totalDy = 0f
                                        },
                                        onHorizontalDrag = { change, drag ->
                                            totalDx += drag
                                            change.consume()
                                        },
                                        onDragEnd = {
                                            when (audioSwipeDirection(
                                                totalDx, totalDy
                                            )) {
                                                1 -> service.next()
                                                -1 -> service.previous()
                                            }
                                        }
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
                                ChromeIcon(
                                    Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(
                                        (plan.cardEdgeDp * 0.4f).dp
                                    ),
                                    tint = tokens.iconMuted
                                )
                            }
                        }
                        // Current lyric line under the cover
                        // (Limusic Now Playing, 2.1.19).
                        val stageLyric = displayDocument?.let { doc ->
                            val idx = doc.activeLineIndex(
                                displayPositionMs, effectiveOffsetMs
                            )
                            doc.lines.getOrNull(idx)?.text
                                ?.takeIf { it.isNotBlank() }
                        }
                        if (stageLyric != null) {
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = stageLyric,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.accentText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                                    .semantics {
                                        contentDescription =
                                            "Current lyric line"
                                    }
                            )
                        }
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = meta.title.ifBlank { currentTitle },
                            style = MaterialTheme.typography.headlineMedium,
                            color = tokens.content,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (meta.artist.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = meta.artist,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (meta.album.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = meta.album,
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        IconButton(
                            onClick = {
                                scope.launch {
                                    fileRepository.setFilesFavorite(
                                        listOf(currentFileId),
                                        !isFavourite
                                    )
                                }
                            },
                            modifier = Modifier.semantics {
                                contentDescription = if (isFavourite) {
                                    "Remove from favourites"
                                } else {
                                    "Add to favourites"
                                }
                            }
                        ) {
                            ChromeIcon(
                                if (isFavourite) Icons.Filled.Favorite
                                else Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isFavourite) tokens.accent
                                else tokens.iconMuted,
                                halo = tokens.halo
                            )
                        }
                        if (engineState.failed) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(
                                    Res.string.player_song_unplayable
                                ),
                                color = AudioPlayerTokens.guarded(
                                    MaterialTheme.colorScheme.error,
                                    tokens.stageBackground
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    DesktopVerticalScrollbar(
                        state = stageScrollState,
                        modifier = Modifier.align(Alignment.CenterEnd)
                            .fillMaxHeight()
                    )
                    }
                }

                // -- Panel region: Queue | Lyrics | Effects, one
                // at a time, opaque, beside the stage. --
                if (effectivePanel != AudioPanel.NONE && !plan.panelModal) {
                    SidePanel(
                        modifier = Modifier
                            .width((plan.panel?.width ?: 0).dp)
                            .fillMaxHeight()
                    )
                }
            }

            // Sleep timer, visible while armed with its
            // remaining time and a clear door (Android shows it
            // in the player; PC hid it, 2.1.6).
            if (session.sleepTimer != SleepTimer.Off) {
                var sleepNowMs by remember(session.sleepDeadlineMs) {
                    mutableLongStateOf(System.currentTimeMillis())
                }
                LaunchedEffect(session.sleepDeadlineMs) {
                    while (true) {
                        sleepNowMs = System.currentTimeMillis()
                        delay(1_000)
                    }
                }
                val sleepLabel = SleepTimerDisplay.label(
                    session.sleepTimer, session.sleepDeadlineMs, sleepNowMs
                )
                if (sleepLabel != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(tokens.sheetContainer)
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        ChromeIcon(
                            Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = tokens.accent,
                            halo = tokens.halo,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = sleepLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.accentText
                        )
                        SlimIconButton(
                            tooltip = stringResource(Res.string.player_off),
                            onClick = { service.setSleepTimer(SleepTimer.Off) }
                        ) {
                            ChromeIcon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(
                                    Res.string.player_off
                                ),
                                tint = tokens.iconMuted
                            )
                        }
                    }
                }
            }

            session.resumedPositionMs?.let { resumedAt ->
                Box(
                    Modifier.fillMaxWidth().height(1.dp)
                        .background(tokens.divider)
                )
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .height(AudioFaceLayout.RESUME_DP.dp)
                        .background(tokens.sheetContainer)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(
                            Res.string.player_resumed_at,
                            Formatters.duration(resumedAt)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.muted
                    )
                    TextButton(onClick = { service.restartCurrent() }) {
                        Text(
                            stringResource(Res.string.player_restart),
                            color = tokens.accentText
                        )
                    }
                    SlimIconButton(
                        tooltip = stringResource(Res.string.player_restart),
                        onClick = { service.dismissResumeNotice() }
                    ) {
                        ChromeIcon(
                            Icons.Filled.Close,
                            contentDescription = null,
                            tint = tokens.iconMuted
                        )
                    }
                }
            }

            // -- Bottom bar: the kept Limusic layout,
            // three fixed zones (AudioBarLayout frozen). Only its
            // colours join the token set: opaque sheet surface,
            // divider above, accent play disc.
            if (session.resumedPositionMs == null) {
                Box(
                    Modifier.fillMaxWidth().height(1.dp)
                        .background(tokens.divider)
                )
            }
            val barLayout = AudioBarLayout.forWidth(widthDp.value)
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .height(AudioBarLayout.BAR_HEIGHT_DP.dp)
                        .background(tokens.sheetContainer)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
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
                                .background(
                                    tokens.content
                                        .copy(alpha = 0.08f)
                                ),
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
                                ChromeIcon(
                                    Icons.Filled.Audiotrack,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = tokens.iconMuted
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
                                    color = tokens.content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                // No artist line here: the stage
                                // already shows artist and album,
                                // and saying it twice was a named
                                // 2.1.6 duplicate.
                                // Loading says so (2.1.5: after fast
                                // switching it "appears stopped" with
                                // no word why).
                                if (session.loadError != null) {
                                    // The error card below owns the
                                    // words; never "Loading…" over a
                                    // song that already failed.
                                    Text(
                                        text = "Couldn't load",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.accentText,
                                        maxLines = 1
                                    )
                                } else if (!engineOwnsSong ||
                                    engineState.pausedForCache ||
                                    engineState.seeking
                                ) {
                                    Text(
                                        text = "Loading…",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.accentText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (fullscreen != null) {
                            val inFullscreen = fullscreen.isFullscreen()
                            SlimIconButton(
                                tooltip = if (inFullscreen) {
                                    "Exit fullscreen"
                                } else {
                                    "Fullscreen"
                                },
                                onClick = {
                                    fullscreen.toggle(
                                        com.drdisagree.teledrive.desktop
                                            .ui.FullscreenSource.BUTTON
                                    )
                                }
                            ) {
                                ChromeIcon(
                                    if (inFullscreen) {
                                        Icons.Filled.FullscreenExit
                                    } else {
                                        Icons.Filled.Fullscreen
                                    },
                                    tint = tokens.iconMuted,
                                    contentDescription = if (inFullscreen) {
                                        "Exit fullscreen"
                                    } else {
                                        "Fullscreen"
                                    }
                                )
                            }
                        }
                        Box {
                            SlimIconButton(
                                tooltip = stringResource(Res.string.player_more_controls),
                                onClick = { showOverflow = true }
                            ) {
                                ChromeIcon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = null,
                                    tint = tokens.iconMuted
                                )
                            }
                            AudioOverflowMenu(
                                expanded = showOverflow,
                                onDismiss = { showOverflow = false },
                                widthDp = widthDp.value,
                                rate = engineState.rate,
                                sleepTimer = session.sleepTimer,
                                shuffle = session.shuffle,
                                repeatMode = session.repeatMode,
                                volumeUi = volumeUi,
                                onRate = { service.setRate(it) },
                                onSleep = { service.setSleepTimer(it) },
                                onShuffle = { service.setShuffle(it) },
                                onRepeat = { service.cycleRepeatMode() },
                                onEffects = { openPanel(AudioPanel.EFFECTS) },
                                onQueue = { openPanel(AudioPanel.QUEUE) },
                                onSeekBy = { service.seekBy(it) },
                                seekStepMs = seekStepMs,
                                onVolume = { setVolume(it) },
                                backgroundPlayback =
                                    effectiveBackgroundPlayback,
                                onBackgroundPlaybackChange =
                                    onBackgroundToggle,
                                showCoverRetry =
                                    coverStatus == CoverStatus.NONE,
                                onCoverRetry = {
                                    coverArtStore.clearMiss(currentFileId)
                                    coverRetryTick++
                                }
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (barLayout.showShuffleRepeat) {
                                SlimIconButton(
                                    tooltip = stringResource(Res.string.player_shuffle),
                                    onClick = { service.setShuffle(!session.shuffle) },
                                    // Vibrant when on (2.1.5: shuffle
                                    // state was unreadable): a filled
                                    // accent disc, not a faint tint.
                                    active = session.shuffle,
                                    activeColor = tokens.accent
                                ) {
                                    ChromeIcon(
                                        Icons.Filled.Shuffle,
                                        contentDescription = stringResource(Res.string.player_shuffle),
                                        tint = if (session.shuffle) {
                                            tokens.onAccent
                                        } else {
                                            tokens.muted
                                        }
                                    )
                                }
                            }
                            SlimIconButton(
                                tooltip = stringResource(Res.string.player_previous),
                                onClick = { service.previous() }
                            ) {
                                ChromeIcon(
                                    Icons.Filled.SkipPrevious,
                                    contentDescription = stringResource(Res.string.player_previous),
                                    tint = tokens.icon, halo = tokens.halo
                                )
                            }
                            PlayCircleButton(
                                playing = audioGlyphPlaying(
                                    paused = engineState.paused,
                                    idle = engineState.idle,
                                    intendedPaused = intendedPaused,
                                    finished = session.finished
                                ),
                                loading = !session.finished &&
                                    (!engineOwnsSong ||
                                        engineState.pausedForCache),
                                accent = tokens.accent,
                                onAccent = tokens.onAccent,
                                accentEdge = tokens.accentEdge,
                                tooltip = stringResource(Res.string.player_play_pause),
                                onClick = togglePlay
                            )
                            SlimIconButton(
                                tooltip = stringResource(Res.string.player_next),
                                onClick = { service.next() }
                            ) {
                                ChromeIcon(
                                    Icons.Filled.SkipNext,
                                    contentDescription = stringResource(Res.string.player_next),
                                    tint = tokens.icon, halo = tokens.halo
                                )
                            }
                            if (barLayout.showShuffleRepeat) {
                                SlimIconButton(
                                    tooltip = stringResource(
                                        Res.string.player_repeat, session.repeatMode
                                    ),
                                    onClick = { service.cycleRepeatMode() },
                                    active = session.repeatMode != RepeatMode.OFF,
                                    activeColor = tokens.accent
                                ) {
                                    ChromeIcon(
                                        imageVector = if (session.repeatMode == RepeatMode.ONE) {
                                            Icons.Filled.RepeatOne
                                        } else {
                                            Icons.Filled.Repeat
                                        },
                                        contentDescription = null,
                                        tint = if (
                                            session.repeatMode == RepeatMode.OFF
                                        ) {
                                            tokens.muted
                                        } else {
                                            tokens.onAccent
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(
                            Modifier.height(
                                AudioBarLayout.TRANSPORT_SEEK_GAP_DP.dp
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = Formatters.duration(seekDrag.targetMs ?: displayEnginePositionMs),
                                fontSize = 11.sp,
                                color = tokens.muted,
                                modifier = Modifier.width(44.dp),
                                textAlign = TextAlign.End
                            )
                            Slider(
                                value = (seekDrag.targetMs
                                    ?: displayEnginePositionMs).toFloat(),
                                onValueChange = { value ->
                                    // 2.1.11: dragging only moves the
                                    // thumb/readout; the song keeps
                                    // playing normally, no scrub seeks
                                    // (they made CD-skip flicker noise).
                                    seekDrag.onDrag(value.toLong())
                                },
                                onValueChangeFinished = {
                                    // Release: one seek, instantly to
                                    // the released position. A
                                    // cancelled drag seeks nowhere.
                                    seekDrag.onRelease()?.let {
                                        service.seekTo(it)
                                    }
                                },
                                valueRange = 0f..displayDurationMs
                                    .coerceAtLeast(1).toFloat(),
thumb = {
                                    ChromeSliderThumb(
                                        tokens.accent, tokens.accentEdge
                                    )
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
                                    .padding(horizontal = 8.dp)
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
                            if (barLayout.showSeekTotalTime) {
                                Text(
                                    text = Formatters.duration(displayDurationMs),
                                    fontSize = 11.sp,
                                    color = tokens.muted,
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (barLayout.showVolumeIcon) SlimIconButton(
                            tooltip = stringResource(Res.string.player_volume),
                            onClick = { service.setMuted(!engineState.muted) }
                        ) {
                            ChromeIcon(
                                imageVector = if (engineState.muted || volumeUi == 0) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = null,
                                tint = tokens.iconMuted
                            )
                        }
                        if (barLayout.showVolumeSlider) {
                            Slider(
                                value = sliderDisplayValue(
                                    volumeDrag, volumeUi.toFloat()
                                ),
                                onValueChange = { value ->
                                    // Volume acts while dragging,
                                    // past 100%, emitted on rounded
                                    // Int change only (2.1.12).
                                    onVolumeDrag(value)
                                },
                                onValueChangeFinished = {
                                    onVolumeDragEnd()
                                },
                                valueRange = 0f..MAX_PLAYER_VOLUME.toFloat(),
                                thumb = {
                                    ChromeSliderThumb(
                                        tokens.accent, tokens.accentEdge
                                    )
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
                                modifier = Modifier.width(
                                    AudioBarLayout.VOLUME_SLIDER_DP.dp
                                ).height(24.dp)
                            )
                            Text(
                                text = "${sliderDisplayValue(volumeDrag, volumeUi.toFloat()).let { kotlin.math.round(it).toInt() }}%",
                                fontSize = 11.sp,
                                fontWeight = if (volumeDragging) FontWeight.Bold
                                else FontWeight.Normal,
                                color = if (volumeDragging) tokens.accentText
                                else tokens.muted,
                                modifier = Modifier.width(
                                    AudioBarLayout.VOLUME_READOUT_DP.dp
                                ),
                                textAlign = TextAlign.Center
                            )
                        }
                        if (barLayout.showEffects) {
                            SlimIconButton(
                                tooltip = stringResource(Res.string.player_effects_karaoke),
                                onClick = { openPanel(AudioPanel.EFFECTS) }
                            ) {
                                ChromeIcon(
                                    Icons.Filled.Tune, contentDescription = null,
                                    tint = if (
                                        effectivePanel == AudioPanel.EFFECTS
                                    ) {
                                        tokens.accentText
                                    } else {
                                        tokens.muted
                                    }
                                )
                            }
                        }
                        SlimIconButton(
                            tooltip = stringResource(Res.string.player_lyrics),
                            onClick = { openPanel(AudioPanel.LYRICS) }
                        ) {
                            ChromeIcon(
                                Icons.Filled.Lyrics,
                                    contentDescription = stringResource(Res.string.player_lyrics),
                                tint = if (
                                    effectivePanel == AudioPanel.LYRICS
                                ) {
                                    tokens.accentText
                                } else {
                                    tokens.muted
                                }
                            )
                        }
                        if (barLayout.showQueueButton) SlimIconButton(
                            tooltip = stringResource(Res.string.player_queue),
                            onClick = { openPanel(AudioPanel.QUEUE) }
                        ) {
                            ChromeIcon(
                                Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = stringResource(Res.string.player_queue),
                                tint = if (
                                    effectivePanel == AudioPanel.QUEUE
                                ) {
                                    tokens.accentText
                                } else {
                                    tokens.muted
                                }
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
                            ChromeIcon(
                                imageVector = if (effectivePanel == AudioPanel.NONE) {
                                    Icons.Filled.KeyboardArrowLeft
                                } else {
                                    Icons.Filled.KeyboardArrowRight
                                },
                                contentDescription = null,
                                tint = tokens.iconMuted
                            )
                        }
                    }
                }
        }

        // Narrow window: Android's modal sheet — opaque panel
        // over a scrim, right anchored, between the reserved
        // header and the bar. The scrim closes it; the header
        // and bar stay usable and are never covered.
        if (effectivePanel != AudioPanel.NONE && plan.panelModal) {
            Box(
                modifier = Modifier.fillMaxSize().padding(
                    top = topReserveDp.dp,
                    bottom = (AudioBarLayout.BAR_HEIGHT_DP +
                        if (session.resumedPositionMs != null) {
                            AudioFaceLayout.RESUME_DP
                        } else {
                            0
                        }).dp
                )
            ) {
                Box(
                    Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.32f))
                        .clickable {
                            panelClosedByUser = true
                            panel = AudioPanel.NONE
                        }
                )
                SidePanel(
                    modifier = Modifier.align(Alignment.CenterEnd)
                        .width((plan.panel?.width ?: 0).dp)
                        .fillMaxHeight()
                )
            }
        }

        // Transient notice pill: centred above the bar (and the
        // resume row when it stands), never over the controls.
        shownNotice?.let { message ->
            Box(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(
                        bottom = (AudioBarLayout.BAR_HEIGHT_DP +
                            if (session.resumedPositionMs != null) {
                                AudioFaceLayout.RESUME_DP
                            } else {
                                0
                            } + 12).dp,
                        start = 16.dp,
                        end = 16.dp
                    )
                    .clip(RoundedCornerShape(50))
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Load-failure card (2.1.10): the song exhausted its
        // bounded fresh retries. Plain words, Retry and the
        // named Skip — never Loading forever, and the lyrics
        // panel beside it stays readable; the failure is not
        // masked by lyrics that loaded fine.
        session.loadError?.let { error ->
            Column(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(
                        bottom = (AudioBarLayout.BAR_HEIGHT_DP + 12).dp,
                        start = 16.dp,
                        end = 16.dp
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = error.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    if (error.hasNext) {
                        TextButton(
                            onClick = { service.skipFailedTrack() }
                        ) {
                            Text("Skip to next song")
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Button(
                        onClick = { service.retryFailedTrack() }
                    ) {
                        Text("Retry")
                    }
                }
            }
        }
    }

    if (showSourcePicker) {
        LyricsSourcePickerDialog(
            resolution = resolution,
            currentSourceId = lyricsStore.sourceOverride(currentFileId),
            showingSourceId = rawDocument?.sourceId,
            trackDurationMs = displayDurationMs,
            nudgeMs = nudgeMs,
            onNudge = { delta ->
                nudgeMs = (nudgeMs + delta).coerceIn(-30_000, 30_000)
                lyricsStore.setTimingOffsetMs(currentFileId, nudgeMs)
            },
            onWrongSong = {
                showSourcePicker = false
                showRematch = true
            },
            onPick = { sourceId ->
                showSourcePicker = false
                // A hand-picked source starts from zero offset:
                // the old nudge belonged to the old timestamps.
                nudgeMs = 0
                lyricsStore.setTimingOffsetMs(currentFileId, 0)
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

}

/** 18 dp glyph in a 32 dp target — the player bar's only button shape. */
@Composable
internal fun SlimIconButton(
    tooltip: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    activeColor: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    TooltipAnchor(tooltip = tooltip, modifier = modifier) {
        Box(
            modifier = Modifier.size(AudioBarLayout.ICON_TARGET_DP.dp)
                .clip(CircleShape)
                .background(
                    when {
                        active -> activeColor
                        // Hover wash follows the surface's
                        // provided content colour (panel
                        // foreground on the player, app colour
                        // elsewhere), never a fixed app pole.
                        hovered -> androidx.compose.material3
                            .LocalContentColor.current
                            .copy(alpha = 0.10f)
                        else -> Color.Transparent
                    }
                )
                .hoverable(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(AudioBarLayout.ICON_GLYPH_DP.dp)
                    .graphicsLayer { alpha = if (enabled) 1f else 0.35f },
                contentAlignment = Alignment.Center
            ) {
                content()
            }
        }
    }
}

/** The one filled circle: 44 dp accent disc, guarded glyph. */
@Composable
internal fun PlayCircleButton(
    playing: Boolean,
    accent: Color,
    tooltip: String,
    onClick: () -> Unit,
    onAccent: Color? = null,
    loading: Boolean = false,
    @Suppress("UNUSED_PARAMETER") accentEdge: Color? = null
) {
    TooltipAnchor(tooltip = tooltip) {
        Box(
            modifier = Modifier.size(AudioBarLayout.PLAY_BUTTON_DP.dp)
                .clip(CircleShape)
                .background(accent)
                .clickable(role = Role.Button, onClick = onClick)
                // The disc keeps its name while the loading
                // spinner stands in for the glyph (slice 5):
                // without this the control vanishes from
                // semantics/accessibility exactly while loading.
                .semantics { contentDescription = tooltip },
            contentAlignment = Alignment.Center
        ) {
            // Honest loading on switch at every width (slice 5):
            // while the new song resolves/buffers the disc spins
            // instead of wearing a Play glyph that reads as
            // stopped. The "Loading…" word in the left zone says
            // the same where that zone is shown.
            if (loading && !playing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = onAccent ?: MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp
                )
            } else {
                Icon(
                    imageVector = if (playing) {
                        Icons.Filled.Pause
                    } else {
                        Icons.Filled.PlayArrow
                    },
                    contentDescription = tooltip,
                    tint = onAccent ?: MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun AudioSideColumn(
    panel: AudioPanel,
    tokens: AudioPlayerTokens,
    onPanel: (AudioPanel) -> Unit,
    onClose: () -> Unit,
    lyricsContent: @Composable () -> Unit,
    queueContent: @Composable () -> Unit,
    effectsContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    // Android's sheet, PC form: an opaque surfaceContainerLow
    // region with a divider — text never sits on artwork, tint
    // or alpha, and the pill row lives inside the region below
    // the reserved header.
    Row(
        modifier = modifier
            .background(tokens.sheetContainer)
            .semantics { contentDescription = "Lyrics and queue panel" }
    ) {
        Box(
            Modifier.width(1.dp).fillMaxHeight()
                .background(tokens.divider)
        )
        // Default text/glyph colour inside the sheet is the
        // panel foreground (F3), never the app theme's.
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides
                tokens.content
        ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Queue | Lyrics pill: one panel at a time.
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(tokens.content.copy(alpha = 0.12f))
                        .padding(3.dp)
                ) {
                    listOf(
                        AudioPanel.QUEUE to
                            stringResource(Res.string.player_queue),
                        AudioPanel.LYRICS to
                            stringResource(Res.string.player_lyrics)
                    ).forEach { (target, label) ->
                        val selected = panel == target
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) {
                                        tokens.accent
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable(role = Role.Button) {
                                    onPanel(target)
                                }
                                .padding(horizontal = 16.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                },
                                color = if (selected) {
                                    tokens.onAccent
                                } else {
                                    tokens.muted
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                SlimIconButton(
                    tooltip = stringResource(
                        Res.string.player_effects_karaoke
                    ),
                    onClick = { onPanel(AudioPanel.EFFECTS) }
                ) {
                    ChromeIcon(
                        Icons.Filled.Tune, contentDescription = null,
                        tint = if (panel == AudioPanel.EFFECTS) {
                            tokens.accentText
                        } else {
                            tokens.muted
                        }
                    )
                }
                SlimIconButton(
                    tooltip = stringResource(Res.string.player_close_player),
                    onClick = onClose
                ) {
                    ChromeIcon(
                        Icons.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = tokens.iconMuted
                    )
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
        }

}

/**
 * Everything that does not earn bar space lives here, one click
 * away: speed, sleep timer, seek step, volume steps, and
 * whatever the narrow-width overflow order dropped.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun AudioOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    widthDp: Float,
    rate: Float,
    sleepTimer: SleepTimer,
    shuffle: Boolean,
    repeatMode: RepeatMode,
    volumeUi: Int,
    onRate: (Float) -> Unit,
    onSleep: (SleepTimer) -> Unit,
    onShuffle: (Boolean) -> Unit,
    onRepeat: () -> Unit,
    onEffects: () -> Unit,
    onQueue: () -> Unit = {},
    onSeekBy: (Long) -> Unit,
    seekStepMs: Long,
    onVolume: (Int) -> Unit,
    backgroundPlayback: Boolean = false,
    onBackgroundPlaybackChange: (Boolean) -> Unit = {},
    showCoverRetry: Boolean = false,
    onCoverRetry: () -> Unit = {}
) {
    // Compact, sectioned, icon-led (2.1.6: the old menu was a
    // tall plain list that covered the title/art, ran off the
    // bottom of the window, and stepped volume by 5% taps).
    // Speed and sleep are chip rows, volume is a slider, and
    // the whole menu is height-capped with its own scroll, so
    // it always fits the window and every control is reachable.
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(320.dp)
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showCoverRetry) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(Res.string.player_no_cover) +
                                " — " +
                                stringResource(Res.string.player_search_again)
                        )
                    },
                    onClick = { onDismiss(); onCoverRetry() }
                )
            }
            // Volume: a slider, acting while it moves. Local
            // drag Float + quantized emission (2.1.12 flicker).
            var overflowVolumeDrag by remember {
                mutableStateOf<Float?>(null)
            }
            var overflowVolumeEmitted by remember {
                mutableStateOf<Int?>(null)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(Res.string.player_volume),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${sliderDisplayValue(overflowVolumeDrag, volumeUi.toFloat()).let { kotlin.math.round(it).toInt() }}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(52.dp)
                )
            }
            Slider(
                value = sliderDisplayValue(
                    overflowVolumeDrag, volumeUi.toFloat()
                ),
                onValueChange = { value ->
                    overflowVolumeDrag = value
                    val quantized = quantizeSliderEmission(
                        value, overflowVolumeEmitted,
                        0f..MAX_PLAYER_VOLUME.toFloat()
                    )
                    if (quantized != null) {
                        overflowVolumeEmitted = quantized
                        onVolume(quantized)
                    }
                },
                onValueChangeFinished = {
                    overflowVolumeDrag = null
                    overflowVolumeEmitted = null
                },
                valueRange = 0f..MAX_PLAYER_VOLUME.toFloat(),
                modifier = Modifier.fillMaxWidth().height(28.dp)
            )
            // Seek step, shuffle/repeat (narrow widths), panels.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    border = null,
                    selected = false,
                    onClick = { onSeekBy(-seekStepMs) },
                    label = { Text(stringResource(Res.string.player_back)) }
                )
                FilterChip(
                    border = null,
                    selected = false,
                    onClick = { onSeekBy(seekStepMs) },
                    label = { Text(stringResource(Res.string.player_forward)) }
                )
                if (widthDp < 700f) {
                    FilterChip(
                    border = null,
                        selected = shuffle,
                        onClick = { onShuffle(!shuffle) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Shuffle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(stringResource(Res.string.player_shuffle))
                        }
                    )
                    FilterChip(
                    border = null,
                        selected = repeatMode != RepeatMode.OFF,
                        onClick = { onRepeat() },
                        leadingIcon = {
                            Icon(
                                if (repeatMode == RepeatMode.ONE) {
                                    Icons.Filled.RepeatOne
                                } else {
                                    Icons.Filled.Repeat
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                stringResource(
                                    Res.string.player_repeat, repeatMode
                                )
                            )
                        }
                    )
                }
                if (widthDp < 1100f) {
                    FilterChip(
                    border = null,
                        selected = false,
                        onClick = { onDismiss(); onEffects() },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                stringResource(
                                    Res.string.player_effects_karaoke
                                )
                            )
                        }
                    )
                }
                if (widthDp < 400f) {
                    FilterChip(
                    border = null,
                        selected = false,
                        onClick = { onDismiss(); onQueue() },
                        leadingIcon = {
                            Icon(
                                Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(stringResource(Res.string.player_queue))
                        }
                    )
                }
            }
            // Speed as one chip row, current value marked.
            Text(
                stringResource(Res.string.player_speed) + "  " +
                    stringResource(Res.string.player_rate_value, rate),
                style = MaterialTheme.typography.bodyMedium
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
                    .forEach { value ->
                        FilterChip(
                    border = null,
                            selected = value == rate,
                            onClick = { onRate(value) },
                            label = {
                                Text(
                                    stringResource(
                                        Res.string.player_rate_value, value
                                    )
                                )
                            }
                        )
                    }
            }
            // Background playback: same shared setting and
            // behaviour as the video player's toggle — on
            // keeps the song playing in the mini player when
            // leaving, off stops it.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.PictureInPictureAlt,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(Res.string.player_background_playback),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = backgroundPlayback,
                    onCheckedChange = onBackgroundPlaybackChange,
                    colors = SwitchDefaults.colors(
                        checkedBorderColor = Color.Transparent,
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }
            // Sleep timer as one chip row; the armed timer also
            // shows in the player with its remaining time.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Bedtime,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(Res.string.player_sleep_timer),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SleepTimer.CHOICES.forEach { choice ->
                    FilterChip(
                    border = null,
                        selected = choice == sleepTimer,
                        onClick = { onSleep(choice) },
                        label = {
                            Text(
                                when (choice) {
                                    SleepTimer.Off -> stringResource(
                                        Res.string.player_off
                                    )
                                    is SleepTimer.Minutes -> stringResource(
                                        Res.string.player_minutes_value,
                                        choice.minutes
                                    )
                                    SleepTimer.EndOfTrack -> stringResource(
                                        Res.string.player_sleep_end_of_track
                                    )
                                }
                            )
                        }
                    )
                }
            }
        }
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
    accent: Color,
    tokens: AudioPlayerTokens,
    textScale: Float = 1f,
    onTextScale: (Float) -> Unit = {},
    searchingSource: String? = null,
    onRetrySearch: () -> Unit = {},
    showRomanisation: Boolean = true,
    modifier: Modifier = Modifier
) {
    // One honest state at a time: searching XOR instrumental
    // XOR found XOR none-found-with-retry. The screenshots
    // showed "No lyrics found" and "Searching…" together.
    val hasLyrics = document != null && document.lines.isNotEmpty() &&
        rawDocument?.instrumental != true
    val searching = !hasLyrics && rawDocument?.instrumental != true &&
        (searchingSource != null || resolution == null)
    Column(modifier = modifier.padding(horizontal = 4.dp)) {
        Box(modifier = Modifier.weight(1f)) {
            when {
                rawDocument?.instrumental == true -> Text(
                    text = stringResource(Res.string.player_track_instrumental),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.content,
                    modifier = Modifier.padding(8.dp)
                )
                searching -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = accent
                    )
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
                        color = tokens.muted
                    )
                }
                !hasLyrics -> Column(
                    modifier = Modifier.padding(8.dp)
                ) {
                    Text(
                        text = stringResource(
                            Res.string.player_no_lyrics_yet
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.muted
                    )
                    TextButton(
            colors = ButtonDefaults.textButtonColors(
                contentColor = tokens.accentText
            ),
            onClick = onRetrySearch) {
                        Text(
                            stringResource(Res.string.player_search_again),
                            color = accent
                        )
                    }
                }
                else -> {
                    // hasLyrics above guarantees the document.
                    val document = requireNotNull(document)
                    val listState = remember(
                        document.sourceId,
                        document.lines.firstOrNull()?.text,
                        document.lines.size
                    ) { LazyListState() }
                    var lastUserScrollAt by remember { mutableLongStateOf(0L) }
                    // animateScrollToItem also reports
                    // isScrollInProgress; counting our own glide
                    // as a user scroll paused following for 4 s
                    // after every line change.
                    var following by remember { mutableStateOf(false) }
                    val activeIndex = document.activeLineIndex(
                        positionMs, effectiveOffsetMs
                    )
                    val latestActive by rememberUpdatedState(activeIndex)
                    LaunchedEffect(listState.isScrollInProgress) {
                        if (listState.isScrollInProgress && !following) {
                            lastUserScrollAt = System.currentTimeMillis()
                        }
                    }
                    var lastFollowedIndex by remember {
                        mutableIntStateOf(-1)
                    }
                    suspend fun glideTo(index: Int) {
                        following = true
                        try {
                            val viewport =
                                listState.layoutInfo.viewportSize.height
                            val line = document.lines
                                .getOrNull(index)
                            val lineDurationMs = if (line != null &&
                                line.endMs > line.startMs
                            ) {
                                line.endMs - line.startMs
                            } else {
                                0L
                            }
                            // Fast verse / seek jump: snap to
                            // the same resting offset instead
                            // of piling up overlapping glides
                            // that ghost lines over each other
                            // (2.1.24). Normal lines glide.
                            when (
                                lyricsFollowMode(
                                    activeIndex = index,
                                    lastFollowedIndex =
                                        lastFollowedIndex,
                                    lineDurationMs = lineDurationMs
                                )
                            ) {
                                LyricsFollowMode.SNAP ->
                                    listState.scrollToItem(
                                        index,
                                        scrollOffset =
                                            -(viewport / 3)
                                    )
                                LyricsFollowMode.GLIDE ->
                                    listState.animateScrollToItem(
                                        index,
                                        scrollOffset =
                                            -(viewport / 3)
                                    )
                            }
                            lastFollowedIndex = index
                        } finally {
                            following = false
                        }
                    }
                    // Glide-follow: active line rests above middle.
                    // Free scroll pauses following; after a few
                    // seconds it glides back, never fighting the wheel.
                    LaunchedEffect(activeIndex) {
                        if (activeIndex >= 0 &&
                            System.currentTimeMillis() - lastUserScrollAt > 4_000
                        ) {
                            glideTo(activeIndex)
                        }
                    }
                    LaunchedEffect(lastUserScrollAt) {
                        if (lastUserScrollAt == 0L) return@LaunchedEffect
                        delay(4_000)
                        val target = latestActive
                        if (target >= 0 && !listState.isScrollInProgress) {
                            glideTo(target)
                        }
                    }
                    DesktopVerticalScrollContainer(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        showEdgeControls = false
                    ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(end = 14.dp)
                    ) {
                        itemsIndexed(
                            document.lines,
                            key = { index, line ->
                                "$index-${line.startMs}-${line.text}"
                            }
                        ) { index, line ->
                            LyricsLineRow(
                                line = line,
                                accent = accent,
                                tokens = tokens,
                                textScale = textScale,
                                positionMs = positionMs,
                                effectiveOffsetMs = effectiveOffsetMs,
                                showRomanisation = showRomanisation,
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
        }

        // Footer: source (click = per-song picker), timing nudge,
        // wrong-song re-match, editor. Small, always reachable.
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
            colors = ButtonDefaults.textButtonColors(
                contentColor = tokens.accentText
            ),
            onClick = onOpenSourcePicker, modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        rawDocument != null && hasLyrics -> stringResource(
                            Res.string.player_lyrics_from,
                            lyricsSourceText(rawDocument.sourceId),
                            lyricsKindText(LyricsSelector.kindKey(rawDocument))
                        )
                        // Searching is said once, in the panel
                        // body; the footer repeating it was the
                        // duplicated "Searching LRCLIB…" line.
                        // The footer button opens the source
                        // picker, so it says that — a bare
                        // "Lyrics" duplicated the panel pill.
                        else -> stringResource(
                            Res.string.player_lyrics_source_title
                        )
                    },
                    fontSize = 12.sp,
                    color = if (rawDocument != null && hasLyrics) {
                        accent
                    } else {
                        tokens.muted
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Aa text size (2.1.19): live, persisted, fixed in
            // the footer cluster with source/seek/transport.
            SlimIconButton(
                tooltip = "Lyrics text smaller",
                onClick = {
                    onTextScale(nextLyricsTextScale(textScale, false))
                }
            ) {
                Text("A-", fontSize = 12.sp, color = tokens.muted)
            }
            Text(
                text = "${(textScale * 100).toInt()}%",
                fontSize = 12.sp, color = tokens.muted, maxLines = 1
            )
            SlimIconButton(
                tooltip = "Lyrics text larger",
                onClick = {
                    onTextScale(nextLyricsTextScale(textScale, true))
                }
            ) {
                Text("A+", fontSize = 14.sp, color = tokens.muted)
            }
            SlimIconButton(
                tooltip = stringResource(Res.string.player_lyrics_improve),
                onClick = onOpenEditor
            ) {
                ChromeIcon(
                    Icons.Filled.Edit,
                    contentDescription = null,
                    tint = tokens.muted
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.player_lyrics_nudge),
                fontSize = 12.sp,
                color = tokens.muted,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            SlimIconButton(
                tooltip = stringResource(Res.string.player_earlier),
                onClick = { onNudge(-250) }
            ) {
                ChromeIcon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = tokens.muted
                )
            }
            TextButton(
            colors = ButtonDefaults.textButtonColors(
                contentColor = tokens.accentText
            ),
            onClick = onResetNudge) {
                Text(
                    "%+.2f s".format(lyricsOffsetDisplayMs(nudgeMs) / 1000.0),
                    fontSize = 12.sp,
                    color = accent
                )
            }
            SlimIconButton(
                tooltip = stringResource(Res.string.player_later),
                onClick = { onNudge(250) }
            ) {
                ChromeIcon(
                    Icons.Filled.KeyboardArrowUp,
                    contentDescription = null,
                    tint = tokens.muted
                )
            }
        }
        TextButton(
            colors = ButtonDefaults.textButtonColors(
                contentColor = tokens.accentText
            ),
            onClick = onOpenRematch) {
            Text(
                stringResource(Res.string.player_wrong_song),
                fontSize = 12.sp,
                color = accent
            )
        }
    }
}

@Composable
private fun LyricsLineRow(
    line: LyricLine,
    accent: Color,
    tokens: AudioPlayerTokens,
    isActive: Boolean,
    activeWordIndex: Int,
    onClick: () -> Unit,
    showRomanisation: Boolean = true,
    textScale: Float = 1f,
    positionMs: Long = 0L,
    effectiveOffsetMs: Long = 0L
) {
    // Android lyrics sheet style at PC size: 18 sp lines,
    // regular weight, active line SemiBold onSurface, inactive
    // at 0.45 alpha on the opaque panel, sung words accent,
    // current word accent SemiBold — no background box on the
    // current word (that grey box was a PC invention).
    val base = tokens.content
    // Solid muted grey, never translucent text: translucent
    // outgoing lines ghosted over incoming ones (2.1.19).
    val dim = tokens.muted
    val fontSize = (18f * textScale).sp
    val lineHeight = (26f * textScale).sp
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .then(
                // Only timed lines are click-to-play; plain
                // lines carry no stamp and stay inert
                // (2.1.24) instead of seeking nowhere.
                if (line.startMs >= 0L) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        line.singer?.let { singer ->
            Text(
                text = singer,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.muted
            )
        }
        val words = line.words
        if (words.isEmpty()) {
            Text(
                text = line.text,
                fontSize = fontSize,
                lineHeight = lineHeight,
                // Same weight every line: emphasis never re-wraps
                // or changes height (no ghosting, 2.1.19).
                fontWeight = FontWeight.SemiBold,
                color = if (isActive) base else dim
            )
        } else {
            // Word-by-word sweep (real or estimated timings):
            // sung words accent, current word accent SemiBold,
            // ahead onSurface on the active line, dim elsewhere.
            Text(
                text = buildAnnotatedString {
                    words.forEachIndexed { index, word ->
                        when {
                            !isActive -> withStyle(
                                SpanStyle(color = dim)
                            ) { append(word.text) }
                            index < activeWordIndex -> withStyle(
                                SpanStyle(color = accent)
                            ) { append(word.text) }
                            index == activeWordIndex -> {
                                // Partial-word sweep: the sung
                                // part fills accent, the rest
                                // stays base — same metrics, so
                                // the line never re-wraps.
                                val fraction = wordSweepFraction(
                                    word, positionMs, effectiveOffsetMs
                                )
                                val split = (word.text.length *
                                    fraction).toInt()
                                    .coerceIn(0, word.text.length)
                                withStyle(SpanStyle(color = accent)) {
                                    append(word.text.substring(0, split))
                                }
                                withStyle(SpanStyle(color = base)) {
                                    append(word.text.substring(split))
                                }
                            }
                            else -> withStyle(
                                SpanStyle(color = base)
                            ) { append(word.text) }
                        }
                        if (index < words.lastIndex &&
                            !word.text.endsWith(" ") &&
                            !words[index + 1].text.startsWith(" ")
                        ) {
                            append(" ")
                        }
                    }
                },
                fontSize = fontSize,
                lineHeight = lineHeight,
                fontWeight = FontWeight.SemiBold
            )
        }
        line.translation?.let { translation ->
            Text(
                text = translation,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.muted
            )
        }
        if (showRomanisation) line.romanisation?.let { romanisation ->
            Text(
                text = romanisation,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.muted
            )
        }
    }
}

/**
 * Queue row cover (2.1.19): cached art for THIS row's file only,
 * music-note placeholder until it lands, equalizer bars over the
 * playing row. Fixed 32 dp inside the row's old number slot.
 */
@Composable
private fun QueueCoverThumb(
    fileId: String,
    isCurrent: Boolean,
    playing: Boolean,
    tokens: AudioPlayerTokens,
    modifier: Modifier = Modifier
) {
    val storagePaths = koinInject<AppStoragePaths>()
    val thumbnailStore = koinInject<ThumbnailStore>()
    var bytes by remember(fileId) { mutableStateOf<ByteArray?>(null) }
    LaunchedEffect(fileId) {
        bytes = withContext(Dispatchers.IO) {
            runCatching {
                CoverArtStore(storagePaths.filesDir).load(fileId)
            }.getOrNull() ?: runCatching {
                thumbnailStore.thumbnailBytes(fileId)
            }.getOrNull()
        }
    }
    Box(
        modifier = modifier.size(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(tokens.content.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center
    ) {
        if (bytes != null) {
            AsyncImage(
                model = bytes,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            ChromeIcon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = tokens.iconMuted
            )
        }
        if (isCurrent) {
            // Equalizer bars over the cover; still when paused.
            Row(
                modifier = Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                val heights = if (playing) {
                    listOf(10.dp, 16.dp, 7.dp, 13.dp)
                } else {
                    listOf(6.dp, 6.dp, 6.dp, 6.dp)
                }
                heights.forEach { height ->
                    Box(
                        Modifier.width(3.dp).height(height)
                            .background(
                                tokens.accent, RoundedCornerShape(2.dp)
                            )
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Queue panel

@Composable
private fun QueuePanel(
    service: com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService,
    playlistStore: AudioPlaylistStore,
    accent: Color,
    tokens: AudioPlayerTokens,
    modifier: Modifier = Modifier
) {
    val session by service.session.collectAsState()
    // F3 panel colours for fields/buttons on the themed sheet.
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = tokens.content,
        unfocusedTextColor = tokens.content,
        focusedBorderColor = tokens.accentText,
        unfocusedBorderColor = tokens.muted,
        focusedLabelColor = tokens.accentText,
        unfocusedLabelColor = tokens.muted,
        focusedPlaceholderColor = tokens.muted,
        unfocusedPlaceholderColor = tokens.muted,
        cursorColor = tokens.accentText
    )
    var playlistName by remember { mutableStateOf("") }
    var playlistNames by remember { mutableStateOf(playlistStore.names()) }
    // Plain confirmation of what just happened, in place — the
    // old flow answered a save with an unexplained popup menu
    // (2.1.3: "save queue what is that I don't understand").
    var savedMessage by remember { mutableStateOf<String?>(null) }
    var deletedPlaylist by remember {
        mutableStateOf<Pair<String, List<AudioQueueItem>>?>(null)
    }
    val queueListState = rememberLazyListState()
    val queueScope = rememberCoroutineScope()
    // Keyboard paging focus (guardian F4): list takes focus
    // on open and after Clear/header jumps, so PgUp/PgDn/
    // Home/End work without hunting for the container.
    val queueFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { queueFocusRequester.requestFocus() }
    // Search + following (2.1.9): filtering carries ORIGINAL queue
    // indices (rows jump/move/remove by index); auto-scroll only
    // follows the playing song while `following` holds — a manual
    // scroll, go-top/bottom or a search clears it, the now-playing
    // button (or reopening the panel) restores it. Lyrics are a
    // sibling panel and are untouched by any of this.
    // Save-as-playlist + saved playlists are secondary: one
    // compact collapsed row at the bottom, expanded on demand,
    // so the queue list owns the panel height (2.1.11: the
    // save box squeezed 2,295 songs into 1-3 visible rows).
    var saveSectionOpen by remember { mutableStateOf(false) }
    // Queue lock (2.1.19): editing stands down, playing and
    // scrolling never do.
    var queueLocked by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var following by remember { mutableStateOf(true) }
    var programmaticScroll by remember { mutableStateOf(false) }
    val visibleIndices = remember(session.queue, searchQuery) {
        filterQueueIndices(session.queue.map { it.title }, searchQuery)
    }
    val visiblePlaylistNames = remember(playlistNames, searchQuery) {
        filterPlaylistNames(playlistNames, searchQuery)
    }
    LaunchedEffect(queueListState) {
        snapshotFlow { queueListState.isScrollInProgress }
            .collect { scrolling ->
                if (scrolling && !programmaticScroll) following = false
            }
    }
    // Open scrolled to the song actually playing; the highlight
    // and the title are the same identity by construction.
    LaunchedEffect(
        session.currentIndex, session.queue.size, following, searchQuery
    ) {
        if (following && searchQuery.isBlank() &&
            session.currentIndex > 0 &&
            !queueListState.isScrollInProgress
        ) {
            programmaticScroll = true
            try {
                queueListState.scrollToItem(session.currentIndex, -112)
            } finally {
                programmaticScroll = false
            }
        }
    }
    fun scrollQueueTo(position: Int) {
        if (visibleIndices.isEmpty()) return
        queueScope.launch {
            programmaticScroll = true
            try {
                queueListState.scrollToItem(
                    position.coerceIn(0, visibleIndices.lastIndex)
                )
            } finally {
                programmaticScroll = false
            }
        }
    }
    Column(modifier = modifier.padding(horizontal = 4.dp)) {
        // Header row in-flow (never a floating overlay over rows):
        // title, search toggle, go-top/bottom, now-playing restore.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(
                    Res.string.player_up_next_count, session.queue.size
                ),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            // Autoplay + lock (Limusic queue header, 2.1.19),
            // inside the existing header row: search, list,
            // scrollbar and save section do not move or resize.
            Text(
                text = "Autoplay",
                style = MaterialTheme.typography.labelMedium,
                color = tokens.muted, maxLines = 1
            )
            Switch(
                checked = session.autoplay,
                onCheckedChange = { service.setAutoplay(it) },
                colors = SwitchDefaults.colors(
                    checkedBorderColor = Color.Transparent,
                    uncheckedBorderColor = Color.Transparent
                ),
                modifier = Modifier.semantics {
                    contentDescription = "Autoplay"
                }
            )
            SlimIconButton(
                tooltip = if (queueLocked) {
                    "Unlock queue"
                } else {
                    "Lock queue"
                },
                onClick = { queueLocked = !queueLocked }
            ) {
                ChromeIcon(
                    if (queueLocked) Icons.Filled.Lock
                    else Icons.Filled.LockOpen,
                    contentDescription = if (queueLocked) {
                        "Unlock queue"
                    } else {
                        "Lock queue"
                    },
                    tint = if (queueLocked) accent else tokens.muted
                )
            }
            if (!following) {
                // Now Playing pill: one tap back to the song.
                TextButton(
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = tokens.accentText
                    ),
                    onClick = {
                        following = true
                        searchQuery = ""
                        if (session.currentIndex > 0) {
                            queueScope.launch {
                                programmaticScroll = true
                                try {
                                    queueListState.scrollToItem(
                                        session.currentIndex
                                    )
                                } finally {
                                    programmaticScroll = false
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .background(
                            tokens.accent.copy(alpha = 0.18f),
                            RoundedCornerShape(999.dp)
                        )
                        .semantics {
                            contentDescription = "Now Playing"
                        }
                ) {
                    Text("Now Playing", maxLines = 1)
                }
                SlimIconButton(
                    tooltip = "Go to playing song",
                    onClick = {
                        following = true
                        searchQuery = ""
                        if (session.currentIndex > 0) {
                            queueScope.launch {
                                programmaticScroll = true
                                try {
                                    queueListState.scrollToItem(
                                        session.currentIndex
                                    )
                                } finally {
                                    programmaticScroll = false
                                }
                            }
                        }
                    }
                ) {
                    ChromeIcon(
                        Icons.Filled.MusicNote,
                        contentDescription = "Go to playing song",
                        tint = accent
                    )
                }
            }
            SlimIconButton(
                tooltip = "Go to top",
                enabled = visibleIndices.isNotEmpty(),
                onClick = {
                    following = false
                    scrollQueueTo(0)
                    queueFocusRequester.requestFocus()
                }
            ) {
                ChromeIcon(
                    Icons.Filled.VerticalAlignTop,
                    contentDescription = "Go to top",
                    tint = tokens.muted
                )
            }
            SlimIconButton(
                tooltip = "Go to bottom",
                enabled = visibleIndices.isNotEmpty(),
                onClick = {
                    following = false
                    scrollQueueTo(visibleIndices.lastIndex)
                    queueFocusRequester.requestFocus()
                }
            ) {
                ChromeIcon(
                    Icons.Filled.VerticalAlignBottom,
                    contentDescription = "Go to bottom",
                    tint = tokens.muted
                )
            }
        }
        run {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                com.drdisagree.teledrive.presentation.components
                    .AppSearchField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        following = false
                    },
                    placeholder = "Search queue",
                    label = "Search queue",
                    colors = fieldColors,
                    // Typing W/E/Space here must never switch songs.
                    modifier = Modifier.weight(1f).reportTextInputFocus()
                )
                if (searchQuery.isNotEmpty()) {
                    SlimIconButton(
                        tooltip = "Clear search",
                        onClick = {
                            searchQuery = ""
                            following = true
                            queueFocusRequester.requestFocus()
                        }
                    ) {
                        ChromeIcon(
                            Icons.Filled.Close,
                            contentDescription = "Clear search",
                            tint = tokens.muted
                        )
                    }
                }
            }
            if (visibleIndices.isEmpty()) {
                Text(
                    text = "No songs match \"$searchQuery\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.muted,
                    modifier = Modifier.padding(
                        horizontal = 8.dp, vertical = 4.dp
                    )
                )
            }
        }
        DesktopVerticalScrollContainer(
            state = queueListState,
            modifier = Modifier.fillMaxWidth().weight(1f)
                .focusRequester(queueFocusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) {
                        false
                    } else {
                        val page = queueListState.layoutInfo
                            .visibleItemsInfo.size.coerceAtLeast(1)
                        val first = queueListState
                            .firstVisibleItemIndex
                        when (event.key) {
                            Key.PageDown -> {
                                following = false
                                scrollQueueTo(
                                    queuePageTarget(
                                        first, page,
                                        visibleIndices.lastIndex,
                                        down = true
                                    )
                                ); true
                            }
                            Key.PageUp -> {
                                following = false
                                scrollQueueTo(
                                    queuePageTarget(
                                        first, page,
                                        visibleIndices.lastIndex,
                                        down = false
                                    )
                                ); true
                            }
                            Key.MoveHome -> {
                                following = false
                                scrollQueueTo(0); true
                            }
                            Key.MoveEnd -> {
                                following = false
                                scrollQueueTo(
                                    visibleIndices.lastIndex
                                ); true
                            }
                            else -> false
                        }
                    }
                },
            showEdgeControls = false
        ) {
        LazyColumn(
            state = queueListState,
            modifier = Modifier.fillMaxSize(),
            // Row buttons end before the scrollbar strip, never
            // under it.
            contentPadding = PaddingValues(end = 14.dp)
        ) {
            // Keyed rows: unkeyed rows are reused by position, so
            // scrolling painted one song's row over another's
            // (the queue ghosting in the 2.1.3 recording).
            itemsIndexed(
                visibleIndices,
                key = { _, index ->
                    "$index-${session.queue[index].fileId}"
                }
            ) { _, index ->
                val item = session.queue[index]
                val isCurrent = index == session.currentIndex &&
                    item.fileId == session.currentItem?.fileId
                val rowInteraction = remember {
                    MutableInteractionSource()
                }
                val rowHovered by rowInteraction.collectIsHoveredAsState()
                Row(
                    modifier = Modifier.fillMaxWidth()
                        // Fixed height: title + detail can never
                        // grow into the next row or under the
                        // buttons on a switch (2.1.10 overlap).
                        .height(52.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when {
                                isCurrent ->
                                    tokens.accent.copy(alpha = 0.18f)
                                rowHovered ->
                                    tokens.content.copy(alpha = 0.12f)
                                else -> Color.Transparent
                            }
                        )
                        .hoverable(rowInteraction)
                        .clickable { service.jumpTo(index) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Cover thumbnail in the number's old 40 dp
                    // slot: row height and list space unchanged.
                    QueueCoverThumb(
                        fileId = item.fileId,
                        isCurrent = isCurrent,
                        playing = isCurrent &&
                            !session.finished,
                        tokens = tokens,
                        modifier = Modifier.width(40.dp)
                            .padding(end = 8.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f)
                            .padding(end = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isCurrent) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                            color = if (isCurrent) {
                                accent
                            } else {
                                tokens.content
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val rowArtist = remember(item.title) {
                            TrackMetadata.fromFileName(item.title)
                                .artist
                        }
                        val detail = listOfNotNull(
                            if (isCurrent) {
                                stringResource(
                                    Res.string.player_now_playing_row
                                )
                            } else {
                                null
                            },
                            rowArtist.takeIf { it.isNotBlank() },
                            if (item.durationMs > 0) {
                                Formatters.duration(item.durationMs)
                            } else {
                                null
                            }
                        ).joinToString(" · ")
                        if (detail.isNotEmpty()) {
                            Text(
                                text = detail,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrent) {
                                    accent
                                } else {
                                    tokens.muted
                                }
                            )
                        }
                    }
                    SlimIconButton(
                        tooltip = stringResource(Res.string.player_move_up),
                        enabled = index > 0 && !queueLocked,
                        onClick = { service.moveItem(index, index - 1) }) {
                        ChromeIcon(
                            Icons.Filled.KeyboardArrowUp,
                            contentDescription = stringResource(
                                Res.string.player_move_up
                            ),
                            tint = tokens.muted
                        )
                    }
                    SlimIconButton(
                        tooltip = stringResource(Res.string.player_move_down),
                        enabled = index < session.queue.lastIndex &&
                            !queueLocked,
                        onClick = { service.moveItem(index, index + 1) }) {
                        ChromeIcon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(
                                Res.string.player_move_down
                            ),
                            tint = tokens.muted
                        )
                    }
                    SlimIconButton(
                        tooltip = stringResource(Res.string.player_remove_from_queue),
                        enabled = !queueLocked,
                        onClick = { service.removeItem(index) }) {
                        ChromeIcon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(
                                Res.string.player_remove_from_queue
                            ),
                            tint = tokens.muted
                        )
                    }
                }
            }
        }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { saveSectionOpen = !saveSectionOpen }
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(Res.string.player_playlists) +
                    if (playlistNames.isEmpty()) {
                        ""
                    } else {
                        " (" + playlistNames.size + ")"
                    },
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (saveSectionOpen) {
                    "Hide"
                } else {
                    stringResource(Res.string.player_save_queue)
                },
                style = MaterialTheme.typography.labelLarge,
                color = accent
            )
            ChromeIcon(
                imageVector = if (saveSectionOpen) {
                    Icons.Filled.KeyboardArrowUp
                } else {
                    Icons.Filled.KeyboardArrowDown
                },
                contentDescription = null,
                tint = accent
            )
        }
        if (saveSectionOpen) {
        Column(modifier = Modifier.fillMaxWidth()
            .heightIn(max = 280.dp)) {
        // Save-as-playlist, in plain words: what it does, the one
        // step (type a name), and what happened after saving.
        Text(
            text = stringResource(
                Res.string.player_save_playlist_explain,
                session.queue.size
            ),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.muted,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                colors = fieldColors,
                value = playlistName,
                onValueChange = {
                    playlistName = it
                    savedMessage = null
                },
                label = { Text(stringResource(Res.string.player_playlist_name)) },
                singleLine = true,
                modifier = Modifier.weight(1f).reportTextInputFocus()
            )
            Spacer(Modifier.width(8.dp))
            Button(
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.accent,
                    contentColor = tokens.onAccent
                ),
                enabled = playlistName.isNotBlank() &&
                    session.queue.isNotEmpty(),
                onClick = {
                    val name = playlistName.trim()
                    playlistStore.save(name, session.queue)
                    playlistNames = playlistStore.names()
                    savedMessage = name
                    deletedPlaylist = null
                    playlistName = ""
                }
            ) { Text(stringResource(Res.string.player_save_queue)) }
        }
        val trimmedName = playlistName.trim()
        when {
            savedMessage != null -> Text(
                text = stringResource(
                    Res.string.player_playlist_saved,
                    savedMessage.orEmpty(), session.queue.size
                ),
                style = MaterialTheme.typography.bodySmall,
                color = accent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            trimmedName.isNotEmpty() && trimmedName in playlistNames ->
                Text(
                    text = stringResource(
                        Res.string.player_playlist_exists, trimmedName
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.muted,
                    modifier = Modifier.padding(
                        horizontal = 8.dp, vertical = 4.dp
                    )
                )
            trimmedName.isEmpty() -> Text(
                text = stringResource(Res.string.player_playlist_name_hint),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.muted,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(Res.string.player_playlists),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
        deletedPlaylist?.let { (name, items) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Text(
                    text = stringResource(
                        Res.string.player_playlist_deleted, name
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
            colors = ButtonDefaults.textButtonColors(
                contentColor = tokens.accentText
            ),
            onClick = {
                    playlistStore.save(name, items)
                    playlistNames = playlistStore.names()
                    deletedPlaylist = null
                }) { Text(stringResource(Res.string.player_undo)) }
            }
        }
        if (playlistNames.isEmpty() && deletedPlaylist == null) {
            Text(
                text = stringResource(Res.string.player_no_playlists),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.muted,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        // Playlists are listed in place with plain Play / Delete
        // actions — no popup menu to decode. Visible draggable
        // scrollbar (2.1.10); rows end before its strip.
        val playlistScrollState = rememberScrollState()
        Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .heightIn(max = 120.dp)
                .verticalScroll(playlistScrollState)
                .padding(end = 14.dp)
        ) {
            visiblePlaylistNames.forEach { name ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                Res.string.player_playlist_song_count,
                                remember(name, playlistNames) {
                                    playlistStore.load(name).size
                                }
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.muted
                        )
                    }
                    TextButton(
            colors = ButtonDefaults.textButtonColors(
                contentColor = tokens.accentText
            ),
            onClick = {
                        val items = playlistStore.load(name)
                        if (items.isNotEmpty()) {
                            service.playQueue(items, 0)
                        }
                    }) {
                        Text(stringResource(Res.string.player_playlist_play))
                    }
                    TextButton(
            colors = ButtonDefaults.textButtonColors(
                contentColor = tokens.accentText
            ),
            onClick = {
                        deletedPlaylist = name to playlistStore.load(name)
                        playlistStore.delete(name)
                        playlistNames = playlistStore.names()
                        savedMessage = null
                    }) {
                        Text(
                            stringResource(
                                Res.string.player_delete_named, name
                            )
                        )
                    }
                }
            }
        }
        DesktopVerticalScrollbar(
            state = playlistScrollState,
            modifier = Modifier.align(Alignment.CenterEnd)
                .heightIn(max = 120.dp)
        )
        }
        }
        }
    }
}

// ---------------------------------------------------------------- Effects panel

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun EffectsPanel(
    service: com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService,
    presetStore: AudioPresetStore,
    vocalService: VocalRemovalService,
    accent: Color,
    tokens: AudioPlayerTokens,
    currentItem: AudioQueueItem? = null,
    modifier: Modifier = Modifier
) {
    val session by service.session.collectAsState()
    val jobs by vocalService.jobs.collectAsState()
    // F3: chips/switch/buttons/fields in player tokens.
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = tokens.accent,
        selectedLabelColor = tokens.onAccent,
        selectedLeadingIconColor = tokens.onAccent,
        containerColor = tokens.content.copy(alpha = 0.08f),
        labelColor = tokens.content,
        iconColor = tokens.muted
    )
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = tokens.content,
        unfocusedTextColor = tokens.content,
        focusedBorderColor = tokens.accentText,
        unfocusedBorderColor = tokens.muted,
        focusedLabelColor = tokens.accentText,
        unfocusedLabelColor = tokens.muted,
        focusedPlaceholderColor = tokens.muted,
        unfocusedPlaceholderColor = tokens.muted,
        cursorColor = tokens.accentText
    )
    val transferRepository = koinInject<TransferRepository>()
    val effectsScope = rememberCoroutineScope()
    var downloadMessage by remember(currentItem?.fileId) {
        mutableStateOf<String?>(null)
    }
    // Karaoke honesty (2.1.6): quality separation works from a
    // downloaded copy only. The panel says so up front, with a
    // Download button, and the tier/prepare controls stay
    // disabled until the song is on this PC — never
    // pretend-enabled into a failure.
    val songDownloaded = com.drdisagree.teledrive.desktop.media
        .player.audio.KaraokeGate.prepareEnabled(
            com.drdisagree.teledrive.desktop.media.player.audio
                .KaraokeGate.state(
                    currentItem?.localPath,
                    currentItem?.localPath?.let { File(it).isFile } == true
                )
        )
    var savedPresets by remember { mutableStateOf(presetStore.all()) }
    var newPresetName by remember { mutableStateOf("") }
    var tier by remember { mutableStateOf(VocalTier.BALANCED) }
    var pitchUi by remember(session.pitchPercent) { mutableIntStateOf(session.pitchPercent) }
    // Own roomy panel, scrollable: the equalizer/effects were
    // squeezed inside the card with content clipped off the
    // bottom (field-test problem 9). Limusic gives effects its
    // own window/panel; here it is the side column, full height.
    // Visible draggable scrollbar (2.1.10), content clear of it.
    val effectsScrollState = rememberScrollState()
    Box(modifier = modifier) {
    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(effectsScrollState)
            .padding(start = 4.dp, end = 18.dp, top = 4.dp, bottom = 4.dp)
    ) {
        Text(stringResource(Res.string.player_sound), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AudioEffectPreset.entries.forEach { preset ->
                FilterChip(
                    border = null,
                    colors = chipColors,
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
                    border = null,
                    colors = chipColors,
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
                    ChromeIcon(Icons.Filled.Close, contentDescription = stringResource(Res.string.player_delete_preset, name), tint = tokens.muted)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                colors = fieldColors,
                value = newPresetName,
                onValueChange = { newPresetName = it },
                label = { Text(stringResource(Res.string.player_save_sound_as)) },
                singleLine = true,
                modifier = Modifier.weight(1f).reportTextInputFocus()
            )
            Spacer(Modifier.width(8.dp))
            Button(
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.accent,
                    contentColor = tokens.onAccent
                ),
                onClick = {
                val chain = com.drdisagree.teledrive.desktop.media.player.audio.AudioFilterChain.build(
                    preset = session.effectPreset,
                    pitchPercent = session.pitchPercent
                )
                if (newPresetName.isNotBlank() && chain.isNotBlank()) {
                    presetStore.save(newPresetName, chain)
                    savedPresets = presetStore.all()
                    newPresetName = ""
                }
            }) { Text(stringResource(Res.string.player_save)) }
        }
        Text(stringResource(Res.string.player_pitch, pitchUi), style = MaterialTheme.typography.bodyMedium)
        Slider(
            value = pitchUi.toFloat(),
            onValueChange = { pitchUi = it.toInt() },
            onValueChangeFinished = {
                // Effects commit on release (Part 1 frame-budget rule).
                service.updateEffects { it.copy(pitchPercent = pitchUi) }
            },
            valueRange = 50f..150f,
            thumb = {
                ChromeSliderThumb(accent, tokens.accentEdge)
            },
            track = { sliderState ->
                ChromeSliderTrack(
                    fraction = sliderFillFraction(
                        sliderState.value,
                        sliderState.valueRange.start,
                        sliderState.valueRange.endInclusive
                    ),
                    accent = accent,
                    edge = tokens.accentEdge,
                    trackColor = tokens.content.copy(alpha = 0.35f)
                )
            }
        )

        Spacer(Modifier.height(16.dp))
        Text(stringResource(Res.string.player_karaoke), style = MaterialTheme.typography.titleMedium)
        if (!songDownloaded) {
            Text(
                text = "This song is not downloaded on this PC yet. " +
                    "High-quality karaoke needs the downloaded file; " +
                    "quick karaoke below works while it streams.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.content
            )
            Spacer(Modifier.height(8.dp))
            Button(
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.accent,
                    contentColor = tokens.onAccent
                ),
                enabled = currentItem != null,
                onClick = {
                    val item = currentItem ?: return@Button
                    effectsScope.launch {
                        val result =
                            transferRepository.enqueueDownload(item.fileId)
                        downloadMessage = when (result) {
                            is com.drdisagree.teledrive.core.common
                                .AppResult.Success ->
                                "Download queued. When it lands, " +
                                    "prepare karaoke here."
                            is com.drdisagree.teledrive.core.common
                                .AppResult.Failure ->
                                "The download could not be queued."
                        }
                    }
                }
            ) { Text("Download this song") }
            downloadMessage?.let { message ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = accent
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChromeIcon(Icons.Filled.Mic, contentDescription = null, tint = tokens.muted)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.player_quick_karaoke), modifier = Modifier.weight(1f))
            Switch(
                colors = SwitchDefaults.colors(
                    checkedThumbColor = tokens.onAccent,
                    checkedTrackColor = tokens.accent,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = tokens.muted,
                    uncheckedTrackColor = tokens.content.copy(alpha = 0.12f),
                    uncheckedBorderColor = Color.Transparent
                ),
                checked = session.karaokeQuick,
                onCheckedChange = { on ->
                    service.updateEffects { it.copy(karaokeQuick = on) }
                }
            )
        }
        Text(
            text = stringResource(Res.string.player_uvr_explainer),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.muted
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VocalTier.entries.forEach { candidate ->
                FilterChip(
                    border = null,
                    colors = chipColors,
                    selected = tier == candidate,
                    enabled = songDownloaded,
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
        OutlinedButton(
            enabled = songDownloaded,
            onClick = {
            vocalService.prepare(
                queue = session.queue.map { it.fileId to it.title },
                currentIndex = session.currentIndex,
                tier = tier
            )
            }
        ) { Text(stringResource(Res.string.player_prepare_karaoke)) }
        jobs.values.forEach { job ->
            val failed = job.state ==
                com.drdisagree.teledrive.desktop.media.player.audio
                    .VocalJobState.FAILED ||
                job.state ==
                com.drdisagree.teledrive.desktop.media.player.audio
                    .VocalJobState.UNAVAILABLE
            Text(
                text = "${job.title}: ${job.message}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (failed) {
                    AudioPlayerTokens.guarded(
                        MaterialTheme.colorScheme.error,
                        tokens.sheetContainer
                    )
                } else {
                    tokens.content
                },
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
            )
        }
        Text(
            text = stringResource(Res.string.player_karaoke_cache, Formatters.bytes(vocalService.cacheBytes())),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.muted
        )
    }
    DesktopVerticalScrollbar(
        state = effectsScrollState,
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
    )
    }
}
