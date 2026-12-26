package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.runtime.remember
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.common.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer

internal data class BackgroundVideoState(
    val title: String = "",
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    /** Island volume (2.1.25), same 0..150 cap as players. */
    val volume: Int = 100,
    /** File id of the parked video; the return door's key. */
    val mediaId: String = "",
    /** Native player identity: same media re-parked on a new
     *  player is a new mini, never the dead player's sink. */
    val playerIdentity: Int = 0
)

/**
 * The parked player handed over for adoption (2.1.12 return
 * door): the SAME native player/factory, still playing at
 * [positionMs] — adopting it reopens the full player with no
 * reload and no position jump. Ownership passes to the
 * adopter; [BackgroundPlayback] will not retire it.
 */
internal data class ParkedVideo(
    val player: MediaPlayer,
    val factory: MediaPlayerFactory?,
    val mediaId: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val playing: Boolean
)

/**
 * Return-door callback Main/DesktopPreviewScreen registers
 * (2.1.12): reopen the full player for [mediaId]. The
 * preview then calls [BackgroundPlayback.takeParked] and
 * PlayerSession adopts that player (see report snippet) so
 * playback continues at the same position, no reload.
 */
internal fun interface BackgroundVideoReturn {
    fun returnToVideo(mediaId: String)
}

/**
 * The parked native player behind the Background playback setting —
 * the old app's mechanism, with the 2.1.1 mini bar kept on top so
 * the parked video stays visible and controllable (play/pause,
 * seek, stop: two-way doors, never a hidden stream).
 *
 * When the user leaves a preview with the setting on and media
 * playing, the restored player hands its VLC player here instead of
 * releasing it, so playback continues with no preview on screen.
 * Replacement semantics: creating the next preview player stops and
 * releases the parked one first. At most one player is ever parked,
 * and stopping it releases the decode pipeline — data never flows
 * for a video nobody can see or stop.
 */
internal object BackgroundPlayback {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow<BackgroundVideoState?>(null)
    val state: StateFlow<BackgroundVideoState?> = _state.asStateFlow()

    /**
     * 2.1.19 video-switch fix: the file the full viewer currently
     * claims (route target on entry, switch target the moment the
     * index moves), or null when no viewer is open. The disposing
     * player's park decision and the mini bar's visibility key off
     * it — see viewerClaimAllowsPark / miniVideoVisible. Claiming
     * never stops a parked player: re-expanding claims its own
     * file and then adopts it; opening another audio/video file
     * claims that file while the parked one keeps playing
     * hidden, so Back during the resolve returns to the mini
     * bar untouched. 2.1.22 HIGH-1: a non-media viewer claims
     * nothing (viewerClaimTargetId), so the mini bar and its
     * return pill stay visible over a photo/PDF/text instead
     * of hiding while playback continues.
     */
    private val _viewerClaim = MutableStateFlow<String?>(null)
    val viewerClaim: StateFlow<String?> = _viewerClaim.asStateFlow()

    fun claimViewer(fileId: String) {
        _viewerClaim.value = fileId
    }

    /** Identity-checked: a stale viewer never clears a newer claim. */
    fun clearViewerClaim(fileId: String) {
        if (_viewerClaim.value == fileId) _viewerClaim.value = null
    }

    private var parkedPlayer: MediaPlayer? = null
    private var parkedFactory: MediaPlayerFactory? = null
    private var parkedMediaId: String = ""
    private var pollJob: Job? = null
    private var unregisterMediaKeys: (() -> Unit)? = null

    /**
     * Registered by Main/preview host; null = no return door
     * wired yet, so the bar shows no dead expand button.
     */
    val returnHandler =
        MutableStateFlow<BackgroundVideoReturn?>(null)

    @Synchronized
    fun park(
        player: MediaPlayer,
        factory: MediaPlayerFactory?,
        title: String,
        mediaId: String
    ) {
        stopParkedLocked()
        parkedPlayer = player
        parkedFactory = factory
        parkedMediaId = mediaId
        _state.value = BackgroundVideoState(
            title = title, playing = true, mediaId = mediaId,
            volume = PlayerControlPreferencesStore.load().volume,
            playerIdentity = System.identityHashCode(player)
        )
        unregisterMediaKeys = MediaKeyHub.register(
            this,
            MediaKeyHub.Handlers(
                onPlayPause = { togglePlay() },
                onStop = { stopParked() }
            )
        )
        pollJob = scope.launch {
            while (isActive) {
                val current = synchronized(this@BackgroundPlayback) { parkedPlayer }
                    ?: break
                // Bounded gated read (2.1.9): never race a
                // teardown release on the parked player.
                val snapshot = PlayerNativeGates.tryRead(current) {
                    runCatching {
                        BackgroundVideoState(
                            title = title,
                            mediaId = mediaId,
                            playerIdentity =
                                System.identityHashCode(current),
                            playing = current.status().isPlaying,
                            positionMs = current.status().time().coerceAtLeast(0L),
                            durationMs = current.status().length().coerceAtLeast(0L),
                            volume = runCatching {
                                current.audio().volume()
                            }.getOrDefault(-1).let { read ->
                                if (read >= 0) {
                                    read.coerceIn(0, MAX_PLAYER_VOLUME)
                                } else {
                                    _state.value?.volume ?: 100
                                }
                            }
                        )
                    }.getOrNull()
                }
                if (snapshot != null) {
                    _state.value = snapshot
                    if (snapshot.positionMs > 0L) {
                        VideoResumeStore.savePosition(
                            mediaId,
                            snapshot.positionMs,
                            snapshot.durationMs
                        )
                    }
                    if (snapshot.durationMs > 0L &&
                        snapshot.positionMs >= snapshot.durationMs - 1_000L &&
                        !snapshot.playing
                    ) {
                        stopParked()
                        break
                    }
                }
                delay(500L)
            }
        }
    }

    fun togglePlay() {
        val player = synchronized(this) { parkedPlayer } ?: return
        // Optimistic island state: icon flips on the click,
        // the 500ms poll then confirms the native truth.
        _state.value = _state.value?.let {
            it.copy(playing = !it.playing)
        }
        runCatching {
            player.submit {
                PlayerNativeGates.gateFor(player).withNative {
                    runCatching {
                        if (player.status().isPlaying) {
                            player.controls().pause()
                        } else {
                            player.controls().play()
                        }
                    }
                }
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val player = synchronized(this) { parkedPlayer } ?: return
        _state.value = _state.value?.copy(
            positionMs = positionMs.coerceAtLeast(0L)
        )
        runCatching {
            player.submit {
                PlayerNativeGates.gateFor(player).withNative {
                    runCatching { player.controls().setTime(positionMs) }
                }
            }
        }
    }

    /**
     * Island volume (2.1.25): same gated submit path as
     * seek, same 0..150 cap, persisted through the player
     * volume store so returning to the full player keeps
     * the island's level instead of snapping back.
     */
    fun setVolume(volume: Int) {
        val clamped = volume.coerceIn(0, MAX_PLAYER_VOLUME)
        _state.value = _state.value?.copy(volume = clamped)
        PlayerControlPreferencesStore.saveVolume(clamped)
        val player = synchronized(this) { parkedPlayer } ?: return
        runCatching {
            player.submit {
                PlayerNativeGates.gateFor(player).withNative {
                    runCatching {
                        player.audio().setVolume(clamped)
                    }
                }
            }
        }
    }

    /** The parked native player, for the mini bar's frame. */
    @Synchronized
    fun parkedPlayerOrNull(): MediaPlayer? = parkedPlayer

    /** True while [factory] belongs to the parked player and must not be released yet. */
    @Synchronized
    fun ownsFactory(factory: MediaPlayerFactory?): Boolean =
        factory != null && parkedFactory === factory

    /** True while [player] is the parked one (its preview teardown must not release it). */
    @Synchronized
    fun isParked(player: MediaPlayer): Boolean = parkedPlayer === player

    /**
     * Adoption hand-over (2.1.12): removes the parked player
     * WITHOUT retiring it and returns it for PlayerSession to
     * adopt. Null when nothing is parked. After this call the
     * adopter owns stop/release; the mini bar clears.
     */
    @Synchronized
    fun takeParked(): ParkedVideo? {
        val player = parkedPlayer ?: return null
        val last = _state.value
        val parked = ParkedVideo(
            player = player,
            factory = parkedFactory,
            mediaId = parkedMediaId,
            title = last?.title.orEmpty(),
            positionMs = last?.positionMs ?: 0L,
            durationMs = last?.durationMs ?: 0L,
            playing = last?.playing ?: false
        )
        parkedPlayer = null
        parkedFactory = null
        parkedMediaId = ""
        pollJob?.cancel()
        pollJob = null
        unregisterMediaKeys?.invoke()
        unregisterMediaKeys = null
        _state.value = null
        return parked
    }

    @Synchronized
    fun stopParked() = stopParkedLocked()

    private fun stopParkedLocked() {
        val player = parkedPlayer ?: run {
            _state.value = null
            return
        }
        val factory = parkedFactory
        val mediaId = parkedMediaId
        val last = _state.value
        parkedPlayer = null
        parkedFactory = null
        parkedMediaId = ""
        pollJob?.cancel()
        pollJob = null
        unregisterMediaKeys?.invoke()
        unregisterMediaKeys = null
        _state.value = null
        if (last != null && last.positionMs > 0L && mediaId.isNotBlank()) {
            VideoResumeStore.savePosition(mediaId, last.positionMs, last.durationMs, force = true)
        }
        // Same tracked gated teardown the preview itself uses
        // (2.1.9): detach, stop, release inside the player's
        // gate; a new session waits bounded for it.
        PlayerTeardown.retire(player, factory)
    }
}

/** The shell's mini bar for a video playing in the background. */
@Composable
fun MiniVideoPlayer(
    modifier: Modifier = Modifier,
    onReturn: ((String) -> Unit)? = null
) {
    val background by BackgroundPlayback.state.collectAsState()
    val parked = background ?: return
    val settingsRepository = org.koin.compose.koinInject<
        com.drdisagree.teledrive.domain.repository.SettingsRepository>()
    val lookPrefs by settingsRepository.preferences
        .collectAsState(initial = null)
    val settingsShown = lookPrefs?.showVideoFloatingBar ?: true
    // Hide (2.1.24): same contract as the audio mini — bar
    // hides for the session, playback continues, the Now
    // Playing pill brings it back. Stop stays distinct.
    var sessionHidden by remember { mutableStateOf(false) }
    // Dynamic island (2.1.24): collapsed pill, tap expands
    // the card with the playing video surface.
    var islandExpanded by remember { mutableStateOf(false) }
    // 2.1.25: control touches restart auto-collapse; a seek
    // drag in flight holds the card open (audio parity).
    var islandTouched by remember {
        androidx.compose.runtime.mutableIntStateOf(0)
    }
    val face = miniBarFace(
        settingsShown = settingsShown,
        sessionHidden = sessionHidden,
        hasSession = true,
        fullPlayerOpen = false
    )
    val registeredReturn by BackgroundPlayback.returnHandler
        .collectAsState()
    val returnAction: ((String) -> Unit)? = onReturn
        ?: registeredReturn?.let { handler ->
            { mediaId: String -> handler.returnToVideo(mediaId) }
        }
    // 2.1.16: hoisted out of the duration check so a duration
    // flicker mid-drag cannot drop the scrub state.
    val miniKey = miniVideoPlayerKey(
        parked.mediaId, parked.playerIdentity
    )
    val seekDrag = remember(miniKey) { SeekDragController() }
    LaunchedEffect(islandExpanded, seekDrag.dragging, islandTouched) {
        if (islandExpanded && !seekDrag.dragging) {
            delay(ISLAND_AUTO_COLLAPSE_MS)
            islandExpanded = false
        }
    }
    // Mini and full draw the same frame state (2.1.16): one
    // surface for the player's whole life, the wakeup sink
    // repoints full -> mini on park and mini -> full on
    // expand. Seed from the retained last frame so the mini
    // shows the picture at once, paused included; live
    // frames then take from the same pooled slot the full
    // player uses. Providers stay the full viewer's
    // (attachMini), so the buffer cap never shrinks.
    val parkedPlayer = remember(miniKey) {
        BackgroundPlayback.parkedPlayerOrNull()
    }
    var miniFrame by remember(miniKey) {
        mutableStateOf<ImageBitmap?>(
            parkedPlayer?.let { player ->
                (VideoFrameSinkRegistry.takeFrame(player)
                    ?: VideoFrameSinkRegistry
                        .lastFrame(player))
                    ?.toMiniImageBitmap()
            }
        )
    }
    val miniWakeups = remember(miniKey) {
        Channel<Unit>(Channel.CONFLATED)
    }
    LaunchedEffect(parkedPlayer, miniWakeups) {
        val player = parkedPlayer ?: return@LaunchedEffect
        VideoFrameSinkRegistry.attachMini(player) {
            miniWakeups.trySend(Unit)
        }
        // Drain anything that waited while the sink moved.
        miniWakeups.trySend(Unit)
        for (wakeup in miniWakeups) {
            val next = VideoFrameSinkRegistry
                .takeFrame(player) ?: continue
            // Sample down before the bitmap: full stage-size
            // conversion per frame to draw 96x54 dp froze the
            // mini picture like a thumbnail on his PC.
            val image = withContext(Dispatchers.Default) {
                next.toMiniImageBitmap()
            }
            if (image != null) miniFrame = image
        }
    }
    DisposableEffect(miniWakeups) {
        onDispose { miniWakeups.close() }
    }
    if (face == MiniBarFace.RETURN_PILL) {
        // Video floating bar hidden in Settings: playback keeps
        // going and this pill is the obvious way back.
        Row(
            modifier = modifier.fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement =
                androidx.compose.foundation.layout.Arrangement.End
        ) {
            Row(
                modifier = Modifier.clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .heightIn(min = 44.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Now playing video"
                    }
                    .clickable(
                        enabled = returnAction != null ||
                            miniReturnPillRestoresBar(
                                settingsShown, sessionHidden
                            )
                    ) {
                        if (miniReturnPillRestoresBar(
                                settingsShown, sessionHidden
                            )
                        ) {
                            sessionHidden = false
                        } else {
                            returnAction?.invoke(parked.mediaId)
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Movie, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Now Playing",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
        return
    }
    if (!islandExpanded) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHigh
                )
                .semantics(mergeDescendants = true) {
                    contentDescription = "Expand island"
                }
                .clickable(role = Role.Button) {
                    islandTouched++
                    islandExpanded = true
                }
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val pillThumb = miniFrame
            if (pillThumb != null) {
                Image(
                    bitmap = pillThumb,
                    contentDescription = "Background video",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 48.dp, height = 27.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            androidx.compose.ui.graphics.Color.Black
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 27.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            androidx.compose.ui.graphics.Color.Black
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Movie,
                        contentDescription = "Background video",
                        tint = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = parked.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (parked.durationMs > 0L) {
                Text(
                    text = "-" + Formatters.duration(
                        (parked.durationMs - parked.positionMs)
                            .coerceAtLeast(0L)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme
                        .onSurfaceVariant
                )
                Spacer(Modifier.width(4.dp))
            }
            IconButton(
                onClick = {
                    islandTouched++
                    BackgroundPlayback.togglePlay()
                }
            ) {
                Icon(
                    imageVector = if (parked.playing) {
                        Icons.Filled.Pause
                    } else {
                        Icons.Filled.PlayArrow
                    },
                    contentDescription =
                        "Play or pause background video",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        return
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
      // 2.1.25 compact card: below 560dp the fixed row
      // (96dp thumb + time + five 48dp buttons) squeezed the
      // title and clipped controls; buttons move to their
      // own centred row and the thumb shrinks.
      val islandCompact = maxWidth < 560.dp
      val canReturn = returnAction != null &&
          parked.mediaId.isNotBlank()
      Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 8.dp)
      ) {
        // Expanded card: the playing video surface itself
        // (same parked player, frames from its one sink —
        // never a second player, never a restart). Width
        // capped so the card never swallows the app.
        val cardFrame = miniFrame
        if (cardFrame != null) {
            Image(
                bitmap = cardFrame,
                contentDescription = "Background video",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        androidx.compose.ui.graphics.Color.Black
                    )
                    .then(
                        if (canReturn) {
                            Modifier
                                .semantics(mergeDescendants = true) {
                                    contentDescription =
                                        "Return to full video player"
                                }
                                .clickable(role = Role.Button) {
                                    islandTouched++
                                    returnAction?.invoke(parked.mediaId)
                                }
                        } else {
                            Modifier
                        }
                    )
            )
            Spacer(Modifier.height(8.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val thumb = miniFrame
            val thumbWidth = if (islandCompact) 72.dp else 96.dp
            val thumbHeight = if (islandCompact) 40.dp else 54.dp
            if (thumb != null) {
                Image(
                    bitmap = thumb,
                    contentDescription = "Background video",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(width = thumbWidth, height = thumbHeight)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            androidx.compose.ui.graphics.Color.Black
                        )
                        .then(
                            if (canReturn) {
                                Modifier
                                    .semantics(
                                        mergeDescendants = true
                                    ) {
                                        contentDescription =
                                            "Return to full video player"
                                    }
                                    .clickable(role = Role.Button) {
                                        islandTouched++
                                        returnAction?.invoke(parked.mediaId)
                                    }
                            } else {
                                Modifier
                            }
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(width = thumbWidth, height = thumbHeight)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            androidx.compose.ui.graphics.Color.Black
                        )
                        .then(
                            if (canReturn) {
                                Modifier
                                    .semantics(
                                        mergeDescendants = true
                                    ) {
                                        contentDescription =
                                            "Return to full video player"
                                    }
                                    .clickable(role = Role.Button) {
                                        islandTouched++
                                        returnAction?.invoke(parked.mediaId)
                                    }
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Movie,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = parked.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (canReturn) {
                        Modifier
                            .semantics(mergeDescendants = true) {
                                contentDescription =
                                    "Return to full video player"
                            }
                            .clickable(role = Role.Button) {
                                islandTouched++
                                returnAction?.invoke(parked.mediaId)
                            }
                    } else {
                        Modifier
                    }
                )
                Text(
                    // Dragging: the readout follows the finger,
                    // like the full player; unknown total reads
                    // honestly.
                    text = "${Formatters.duration(
                        seekDrag.targetMs ?: parked.positionMs
                    )} / " +
                        if (parked.durationMs > 0L) {
                            Formatters.duration(parked.durationMs)
                        } else {
                            "--:--"
                        },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (!islandCompact) {
                IslandVideoButtons(
                    playing = parked.playing,
                    canReturn = canReturn,
                    onToggle = {
                        islandTouched++
                        BackgroundPlayback.togglePlay()
                    },
                    onReturn = {
                        islandTouched++
                        returnAction?.invoke(parked.mediaId)
                    },
                    onCollapse = { islandExpanded = false },
                    onHide = {
                        sessionHidden = true
                        islandExpanded = false
                    },
                    onStop = { BackgroundPlayback.stopParked() }
                )
            }
        }
        if (islandCompact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IslandVideoButtons(
                    playing = parked.playing,
                    canReturn = canReturn,
                    onToggle = {
                        islandTouched++
                        BackgroundPlayback.togglePlay()
                    },
                    onReturn = {
                        islandTouched++
                        returnAction?.invoke(parked.mediaId)
                    },
                    onCollapse = { islandExpanded = false },
                    onHide = {
                        sessionHidden = true
                        islandExpanded = false
                    },
                    onStop = { BackgroundPlayback.stopParked() }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Always rendered (disabled while duration is
            // unknown) so the bar height never jumps when
            // the total arrives.
            Slider(
                value = (seekDrag.targetMs ?: parked.positionMs)
                    .coerceIn(0L, parked.durationMs.coerceAtLeast(0L))
                    .toFloat(),
                onValueChange = { value ->
                    islandTouched++
                    // Drag: thumb only, no scrub seeks (2.1.11).
                    if (parked.durationMs > 0L) {
                        seekDrag.onDrag(value.toLong())
                    }
                },
                onValueChangeFinished = {
                    seekDrag.onRelease()?.let {
                        BackgroundPlayback.seekTo(it)
                    }
                },
                valueRange = 0f..parked.durationMs
                    .coerceAtLeast(1L).toFloat(),
                enabled = parked.durationMs > 0L,
                modifier = Modifier.weight(1f)
                    .semantics { contentDescription = "Seek" }
                    .onPreviewKeyEvent { event ->
                        if (event.type ==
                            androidx.compose.ui.input.key
                                .KeyEventType.KeyDown &&
                            event.key ==
                            androidx.compose.ui.input.key.Key.Escape &&
                            seekDrag.dragging
                        ) {
                            seekDrag.onCancel()
                            true
                        } else {
                            false
                        }
                    }
            )
            // Volume (2.1.25): the video island had none.
            Slider(
                value = parked.volume
                    .coerceIn(0, MAX_PLAYER_VOLUME).toFloat(),
                onValueChange = { value ->
                    islandTouched++
                    BackgroundPlayback.setVolume(
                        value.toInt()
                            .coerceIn(0, MAX_PLAYER_VOLUME)
                    )
                },
                valueRange = 0f..MAX_PLAYER_VOLUME.toFloat(),
                modifier = Modifier.width(90.dp)
                    .semantics { contentDescription = "Volume" }
            )
        }
      }
    }
}

@Composable
private fun IslandVideoButtons(
    playing: Boolean,
    canReturn: Boolean,
    onToggle: () -> Unit,
    onReturn: () -> Unit,
    onCollapse: () -> Unit,
    onHide: () -> Unit,
    onStop: () -> Unit
) {
    val tint = MaterialTheme.colorScheme.onSurface
    IconButton(onClick = onToggle) {
        Icon(
            imageVector = if (playing) {
                Icons.Filled.Pause
            } else {
                Icons.Filled.PlayArrow
            },
            contentDescription = "Play or pause background video",
            tint = tint
        )
    }
    if (canReturn) {
        IconButton(onClick = onReturn) {
            Icon(
                Icons.Filled.OpenInFull,
                contentDescription = "Return to full video player",
                tint = tint
            )
        }
    }
    IconButton(onClick = onCollapse) {
        Icon(
            Icons.Filled.ExpandLess,
            contentDescription = "Collapse island",
            tint = tint
        )
    }
    IconButton(onClick = onHide) {
        Icon(
            Icons.Filled.VisibilityOff,
            contentDescription = "Hide mini player",
            tint = tint
        )
    }
    IconButton(onClick = onStop) {
        Icon(
            Icons.Filled.Close,
            contentDescription = "Stop background video",
            tint = tint
        )
    }
}

/**
 * Mini-size bitmap from a full stage-size frame: sampled to
 * [miniVideoSampleSize] first, so the mini bar draws the
 * video actually playing at a cost its 96x54 dp picture
 * needs — never a full-resolution conversion per frame.
 */
internal fun VideoFramePixels.toMiniImageBitmap(): ImageBitmap? {
    val (sampleWidth, sampleHeight) = miniVideoSampleSize(
        width, height
    )
    if (sampleWidth <= 0 || sampleHeight <= 0) return null
    if (sampleWidth == width && sampleHeight == height) {
        return toImageBitmap()
    }
    return sampleFramePixels(this, sampleWidth, sampleHeight)
        ?.toImageBitmap()
}
