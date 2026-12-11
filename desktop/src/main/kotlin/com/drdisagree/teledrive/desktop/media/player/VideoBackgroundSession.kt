package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvEngine
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlaybackState
import com.drdisagree.teledrive.desktop.resources.Res
import com.drdisagree.teledrive.desktop.resources.player_background_video
import com.drdisagree.teledrive.desktop.resources.player_play_pause
import com.drdisagree.teledrive.desktop.resources.player_stop_background
import com.drdisagree.teledrive.presentation.common.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** What the video player hands over when it leaves the screen. */
internal data class ParkedVideo(
    val title: String,
    val playlist: List<String>,
    val index: Int,
    val positionMs: Long,
    val volume: Int,
    val rate: Float,
    /** Identity for resume-position saving (file id or path). */
    val resumeKey: String,
    val sleepTimer: SleepTimer = SleepTimer.Off,
    /** Epoch millis the sleep timer fires at, for Minutes timers. */
    val sleepDeadlineMs: Long = 0L
) {
    val mrl: String get() = playlist.getOrElse(index) { playlist.firstOrNull().orEmpty() }
}

internal data class BackgroundVideoState(
    val parked: ParkedVideo? = null,
    val engineState: MpvPlaybackState = MpvPlaybackState()
)

/**
 * Background video playback (parity 141): when the background
 * toggle is on and the user navigates away, the video keeps playing
 * here on a headless engine — sound and position continue, a mini
 * bar in the shell controls it, media keys reach it, and reopening
 * the same video reclaims the live position instead of restarting.
 * Opening a different video stops the background one: one video
 * pipeline at a time, as everywhere else.
 */
internal object VideoBackgroundSession {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(BackgroundVideoState())
    val state: StateFlow<BackgroundVideoState> = _state.asStateFlow()

    private var engine: MpvEngine? = null
    private var sleepJob: Job? = null
    private var unregisterMediaKeys: (() -> Unit)? = null
    private var lastSavedPositionMs: Long = -1L

    @Synchronized
    fun park(parked: ParkedVideo) {
        stopLocked(savePosition = false)
        val lib = MpvPlayback.library() ?: return
        val created = MpvEngine(lib)
        engine = created
        _state.value = BackgroundVideoState(parked = parked)
        created.onEnded = { onEnded() }
        created.startHeadless()
        created.load(parked.mrl, startMs = parked.positionMs)
        created.setVolume(parked.volume)
        created.setRate(parked.rate)
        scope.launch {
            created.state.collect { engineState ->
                if (engine === created) {
                    _state.value = _state.value.copy(engineState = engineState)
                    val current = _state.value.parked ?: return@collect
                    if (engineState.positionMs > 0 &&
                        kotlin.math.abs(engineState.positionMs - lastSavedPositionMs) >= 5_000L
                    ) {
                        lastSavedPositionMs = engineState.positionMs
                        PlaybackPositions.save(
                            current.resumeKey,
                            engineState.positionMs,
                            engineState.durationMs
                        )
                    }
                }
            }
        }
        unregisterMediaKeys = MediaKeyHub.register(
            this,
            MediaKeyHub.Handlers(
                onPlayPause = { togglePlay() },
                onNext = { step(1) },
                onPrevious = { step(-1) },
                onStop = { stop() }
            )
        )
        armSleepLocked(parked)
    }

    /**
     * The full player is opening [mrl]: if that is the background
     * video, hand back its live position (and stop the background
     * engine); any other background video is stopped.
     */
    @Synchronized
    fun claim(mrl: String): Long? {
        val parked = _state.value.parked ?: return null
        val position = if (parked.mrl == mrl) {
            _state.value.engineState.positionMs.takeIf { it > 0 } ?: parked.positionMs
        } else {
            null
        }
        stopLocked(savePosition = true)
        return position
    }

    fun togglePlay() {
        val engine = engine ?: return
        engine.setPaused(_state.value.engineState.playing)
    }

    fun seekTo(positionMs: Long) {
        engine?.seekTo(positionMs)
    }

    fun step(direction: Int) {
        val parked = _state.value.parked ?: return
        val nextIndex = parked.index + direction
        if (nextIndex !in parked.playlist.indices) return
        val updated = parked.copy(index = nextIndex, positionMs = 0L)
        _state.value = _state.value.copy(parked = updated)
        lastSavedPositionMs = -1L
        engine?.load(updated.mrl)
    }

    @Synchronized
    fun stop() = stopLocked(savePosition = true)

    private fun onEnded() {
        val parked = _state.value.parked ?: return
        if (parked.sleepTimer == SleepTimer.EndOfTrack) {
            stop()
            return
        }
        if (parked.index < parked.playlist.lastIndex) {
            step(1)
        } else {
            stop()
        }
    }

    private fun armSleepLocked(parked: ParkedVideo) {
        sleepJob?.cancel()
        sleepJob = null
        val timer = parked.sleepTimer
        if (timer is SleepTimer.Minutes) {
            val remaining = parked.sleepDeadlineMs - System.currentTimeMillis()
            sleepJob = scope.launch {
                delay(remaining.coerceAtLeast(0L))
                engine?.setPaused(true)
                _state.value.parked?.let { current ->
                    _state.value = _state.value.copy(
                        parked = current.copy(sleepTimer = SleepTimer.Off)
                    )
                }
            }
        }
    }

    private fun stopLocked(savePosition: Boolean) {
        val parked = _state.value.parked
        val engineState = _state.value.engineState
        if (savePosition && parked != null && engineState.positionMs > 0) {
            PlaybackPositions.save(
                parked.resumeKey,
                engineState.positionMs,
                engineState.durationMs
            )
        }
        sleepJob?.cancel()
        sleepJob = null
        unregisterMediaKeys?.invoke()
        unregisterMediaKeys = null
        engine?.destroy()
        engine = null
        lastSavedPositionMs = -1L
        _state.value = BackgroundVideoState()
    }
}

/** The shell's mini bar for a video playing in the background. */
@Composable
fun MiniVideoPlayer(modifier: Modifier = Modifier) {
    val background by VideoBackgroundSession.state.collectAsState()
    val parked = background.parked ?: return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.Movie,
            contentDescription = stringResource(Res.string.player_background_video),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = parked.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${Formatters.duration(background.engineState.positionMs)} / " +
                Formatters.duration(background.engineState.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IconButton(onClick = { VideoBackgroundSession.togglePlay() }) {
            Icon(
                imageVector = if (background.engineState.playing) {
                    Icons.Filled.Pause
                } else {
                    Icons.Filled.PlayArrow
                },
                contentDescription = stringResource(Res.string.player_play_pause)
            )
        }
        IconButton(onClick = { VideoBackgroundSession.stop() }) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(Res.string.player_stop_background)
            )
        }
    }
    if (background.engineState.durationMs > 0L) {
        Slider(
            value = background.engineState.positionMs.toFloat(),
            onValueChange = { value ->
                VideoBackgroundSession.seekTo(value.toLong())
            },
            valueRange = 0f..background.engineState.durationMs.toFloat()
        )
    }
    }
}
