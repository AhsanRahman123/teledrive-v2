package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.media.StreamProgress
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.media.player.mpv.PlaybackOrder
import com.drdisagree.teledrive.desktop.media.player.mpv.RepeatMode
import java.io.File
import kotlinx.coroutines.delay

/**
 * Routes media to its engine and owns the queue-level behaviour
 * around the restored old-app video player:
 *
 * - Audio plays on the headless libmpv engine owned by
 *   [AudioPlaybackService] (gapless + effects; background playback).
 * - Video plays on the restored old player ([RestoredVideoPlayer]:
 *   libVLC callback surface + overlaid Compose controls), with this
 *   wrapper supplying what the old preview screen supplied it —
 *   queue order (shuffle/repeat-all/auto-next), sleep timer, and
 *   the seek-interval setting.
 *
 * libVLC is loaded off the UI thread: the first video open shows a
 * named preparing state with Cancel instead of freezing the window
 * on a blank surface while the native library loads.
 */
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
    mrlResolver: (suspend (fileId: String, preload: Boolean, forceFresh: Boolean) -> String?)? = null,
    videoPlaylist: List<String> = emptyList(),
    videoStartIndex: Int = 0,
    seekPreviewFile: File? = null,
    onDelete: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    /**
     * Folder-level video navigation from the preview shell. When
     * supplied, transport next/previous walk the folder's videos —
     * streamed and local alike — instead of the local-file playlist
     * that left those buttons blank/inactive for streamed video.
     */
    onPreviousVideo: (() -> Unit)? = null,
    onNextVideo: (() -> Unit)? = null,
    hasPreviousVideo: Boolean = false,
    hasNextVideo: Boolean = false,
    videoQueueItems: List<PlayerQueueItem> = emptyList(),
    currentVideoQueueItemId: String? = null,
    onSelectVideoQueueItem: ((String) -> Unit)? = null,
    /** True stream progress for the Preparing readout. */
    streamProgress: (suspend () -> StreamProgress?)? = null
) {
    if (isAudio && com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback.available &&
        fileId.isNotBlank()
    ) {
        val service = AudioPlaybackService.instance
        androidx.compose.runtime.SideEffect {
            service.mrlResolver =
                mrlResolver ?: { id, _, _ -> if (id == fileId) mrl else null }
        }
        MpvAudioPlayer(
            fileId = fileId,
            title = title,
            queueItems = queueItems.ifEmpty {
                listOf(
                    AudioQueueItem(
                        fileId, title,
                        localPath = mrl.takeIf { File(it).isFile }
                    )
                )
            },
            startIndex = startIndex,
            modifier = modifier,
            backgroundPlayback = backgroundPlayback,
            onBackgroundPlaybackChange = onBackgroundPlaybackChange,
            onControlsVisibilityChange = onControlsVisibilityChange
        )
        return
    }

    // -- Video (and audio fallback when libmpv is unavailable). --
    // Engine creation runs off the UI thread (2.1.7): the old
    // synchronous check created libVLC inside composition on first
    // open, freezing the window on a black Preparing screen while
    // nothing else could proceed. Now the named stage shows only
    // until the factory lands (parallel with the stream prime);
    // every later open is instant because the factory is cached.
    var engineReady by remember {
        mutableStateOf<Boolean?>(if (VlcPlayback.isFactoryReady) {
            VlcPlayback.available
        } else {
            null
        })
    }
    LaunchedEffect(Unit) {
        if (engineReady == null) {
            engineReady = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO
            ) { VlcPlayback.available }
        }
    }
    if (engineReady == null) {
        Box(
            modifier = modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                Text(
                    text = if (title.isBlank()) {
                        "Preparing video…"
                    } else {
                        "Preparing $title…"
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Starting the video engine…",
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                onClose?.let { close ->
                    TextButton(onClick = close) {
                        Text("Cancel", color = Color.White)
                    }
                }
            }
        }
        return
    }
    if (engineReady == false) {
        Box(
            modifier = modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                Text(
                    text = "The built-in video player could not start on this PC.",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                onClose?.let { close ->
                    TextButton(onClick = close) {
                        Text("Close", color = Color.White)
                    }
                }
            }
        }
        return
    }

    val playlist = remember(videoPlaylist, mrl) {
        videoPlaylist.ifEmpty { listOf(mrl) }
    }
    var currentIndex by remember(playlist) {
        mutableIntStateOf(
            videoStartIndex.coerceIn(0, playlist.lastIndex.coerceAtLeast(0))
        )
    }
    val order = remember(playlist.size) { PlaybackOrder(playlist.size) }
    var shuffle by remember { mutableStateOf(false) }
    var repeatAll by remember { mutableStateOf(false) }
    var seekIntervalSeconds by remember {
        mutableIntStateOf(PlayerSettings.seekIntervalSeconds)
    }

    // Sleep timer: a deadline, end-of-track, or off — every state
    // reachable and reversible from the player's sleep menu.
    var sleepDeadlineMs by remember { mutableLongStateOf(0L) }
    var sleepAtTrackEnd by remember { mutableStateOf(false) }
    var sleepStopRequest by remember { mutableIntStateOf(0) }
    var sleepLabel by remember { mutableStateOf("Sleep timer") }
    LaunchedEffect(sleepDeadlineMs) {
        val deadline = sleepDeadlineMs
        if (deadline <= 0L) return@LaunchedEffect
        while (true) {
            val remainingMs = deadline - System.currentTimeMillis()
            if (remainingMs <= 0L) break
            val totalSeconds = (remainingMs + 999L) / 1_000L
            sleepLabel = "Sleep in ${totalSeconds / 60}:${(totalSeconds % 60)
                .toString().padStart(2, '0')}"
            delay(1_000L)
        }
        sleepDeadlineMs = 0L
        sleepLabel = "Sleep timer"
        sleepStopRequest++
    }

    val currentMrl = playlist.getOrElse(currentIndex) { mrl }
    val currentTitle = if (currentMrl == mrl) {
        title
    } else {
        File(currentMrl).name
    }

    RestoredVideoPlayer(
        mrl = currentMrl,
        isAudio = isAudio,
        mediaId = if (currentMrl == mrl && fileId.isNotBlank()) {
            fileId
        } else {
            currentMrl
        },
        modifier = modifier,
        preferredAudioLanguage = preferredAudioLanguage,
        preferredSubtitleLanguage = preferredSubtitleLanguage,
        onPreferredAudioLanguage = onPreferredAudioLanguage,
        onPreferredSubtitleLanguage = onPreferredSubtitleLanguage,
        onPrevious = {
            if (onPreviousVideo != null) {
                onPreviousVideo()
            } else {
                order.onPrevious(currentIndex)?.let { target ->
                    order.commitPrevious(currentIndex, target)
                    currentIndex = target
                }
            }
        },
        onNext = {
            if (onNextVideo != null) {
                onNextVideo()
            } else {
                order.onNext(currentIndex)?.let { currentIndex = it }
            }
        },
        hasPrevious = if (onPreviousVideo != null) {
            hasPreviousVideo
        } else {
            order.onPrevious(currentIndex) != null
        },
        hasNext = if (onNextVideo != null) {
            hasNextVideo
        } else {
            order.onNextPeek(currentIndex) != null
        },
        repeatAll = repeatAll,
        shuffle = shuffle,
        queueItems = if (videoQueueItems.isNotEmpty()) {
            videoQueueItems
        } else if (playlist.size > 1) {
            playlist.mapIndexed { index, path ->
                PlayerQueueItem(
                    id = index.toString(),
                    name = if (path == mrl && title.isNotBlank()) {
                        title
                    } else {
                        File(path).name
                    }
                )
            }
        } else {
            emptyList()
        },
        // Highlight must equal now-playing (2.1.7): the folder
        // queue is keyed by file id, the local playlist by index;
        // passing the file id into an index-keyed queue (or the
        // reverse) highlighted the wrong row.
        currentQueueItemId = if (videoQueueItems.isNotEmpty()) {
            currentVideoQueueItemId ?: currentIndex.toString()
        } else {
            currentIndex.toString()
        },
        sleepTimerLabel = sleepLabel,
        sleepStopRequest = sleepStopRequest,
        sleepAtTrackEnd = sleepAtTrackEnd,
        onToggleRepeatAll = {
            repeatAll = !repeatAll
            order.repeatMode = if (repeatAll) RepeatMode.ALL else RepeatMode.OFF
        },
        onToggleShuffle = {
            shuffle = !shuffle
            order.shuffle = shuffle
        },
        onSelectQueueItem = { id ->
            if (onSelectVideoQueueItem != null) {
                onSelectVideoQueueItem(id)
            } else {
                id.toIntOrNull()?.takeIf { it in playlist.indices }?.let { index ->
                    order.onManualJump(index)
                    currentIndex = index
                }
            }
        },
        onSetSleepTimer = { durationMs ->
            sleepAtTrackEnd = false
            sleepDeadlineMs = System.currentTimeMillis() + durationMs
        },
        onSleepAtTrackEnd = {
            sleepDeadlineMs = 0L
            sleepAtTrackEnd = true
            sleepLabel = "Sleep at end of track"
        },
        onClearSleepTimer = {
            sleepDeadlineMs = 0L
            sleepAtTrackEnd = false
            sleepLabel = "Sleep timer"
        },
        onPlaybackFinished = {
            when {
                sleepAtTrackEnd -> {
                    sleepAtTrackEnd = false
                    sleepLabel = "Sleep timer"
                }
                repeatAll || PlayerSettings.autoNext ->
                    if (onNextVideo != null) {
                        when {
                            hasNextVideo -> onNextVideo()
                            // Loop all wraps the folder queue to its
                            // first video; without this the last item
                            // just froze on Finished (2.1.7).
                            repeatAll && videoQueueItems.size > 1 ->
                                onSelectVideoQueueItem
                                    ?.invoke(videoQueueItems.first().id)
                        }
                    } else {
                        order.onEnded(currentIndex)?.let { currentIndex = it }
                    }
                else -> Unit
            }
        },
        onControlsVisibilityChange = onControlsVisibilityChange,
        onDelete = { onDelete?.invoke() },
        backgroundPlayback = backgroundPlayback,
        onBackgroundPlaybackChange = onBackgroundPlaybackChange,
        mediaTitle = currentTitle,
        seekIntervalSeconds = seekIntervalSeconds,
        onSeekIntervalChange = { seconds ->
            seekIntervalSeconds = seconds
            PlayerSettings.seekIntervalSeconds = seconds
        },
        seekPreviewFile = File(currentMrl).takeIf { it.isFile }
            ?: seekPreviewFile?.takeIf { it.absolutePath == currentMrl },
        onClose = onClose,
        streamProgress = streamProgress
    )
}

