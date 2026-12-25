package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.media.thumbnailCacheKey
import com.drdisagree.teledrive.core.media.ThumbnailModel
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.presentation.common.Formatters

@Composable
fun FileThumbnail(
    file: DriveFile,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = file.name,
    /**
     * False while Gallery's "No thumbnail" filter is on: loading
     * would generate and save a thumbnail, defeating the filter
     * being viewed (field test #28). The placeholder shows instead.
     */
    generateThumbnail: Boolean = true,
    /** Item 15: 1-based position in the current listing; null = no pill. */
    pillNumber: Int? = null,
    /** Test/preview loader override; null = app singleton. */
    imageLoader: coil3.ImageLoader? = null
) {
    // Text can carry one too: a note holding a link previews as that link.
    // Audio cards show the embedded cover (2.1.19): the
    // store already extracts/caches it for the player; the
    // grid/list tile was the one surface still painting the
    // generic MP3/OPUS icon. Generic icon is the fallback
    // only when a song truly has no cover.
    val supportsThumbnail = file.category == FileCategory.IMAGE ||
            file.category == FileCategory.VIDEO ||
            file.category == FileCategory.AUDIO ||
            MimeTypes.isText(file.mimeType) ||
            MimeTypes.isApk(file.mimeType, file.name)
    var failed by remember(file.id) { mutableStateOf(false) }
    var loading by remember(file.id) { mutableStateOf(true) }
    // Retry budget is process-wide per file, not per composition:
    // switching away and back used to reset the 12-retry cycle, so a
    // screen of missing thumbnails sustained generation work ~30s on
    // every visit (2026-12-24 section CPU report §6).
    var attempt by remember(file.id) {
        mutableStateOf(ThumbnailRetryBudget.attemptsFor(file.id))
    }
    // A thumbnail that fails once (generation raced a download, the
    // queue was busy) retries instead of sitting grey forever while
    // the tile stays on screen (2.1.6 gallery placeholders).
    LaunchedEffect(failed, file.id) {
        // Audio budget (2.1.19, light scroll): a coverless
        // song settles on the generic icon after two tries,
        // never a retry storm across a grid of songs. The
        // shared Coil memory cache is the hard size budget.
        val audioBudgetSpent = file.category ==
            FileCategory.AUDIO && attempt >= 2
        if (failed && !audioBudgetSpent &&
            ThumbnailRetryBudget.canRetry(file.id)
        ) {
            delay(ThumbnailRetryBudget.backoffMs(file.id))
            attempt = ThumbnailRetryBudget.recordAttempt(file.id)
            failed = false
            loading = true
        }
    }

    BoxWithConstraints(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        val shortestSide = minOf(maxWidth, maxHeight)
        val badgeSize = (shortestSide * BADGE_RATIO).coerceIn(18.dp, 44.dp)
        val showDuration = shortestSide >= DURATION_MIN_SIDE
        val showPills = LocalShowThumbnailPills.current && pillNumber != null
        val realThumbnail = generateThumbnail && supportsThumbnail &&
            (file.hasLocalCopy || file.hasRemoteCopy) && !failed
        val iconColor = fileIconColorFor(file)

        if (generateThumbnail && supportsThumbnail && (file.hasLocalCopy || file.hasRemoteCopy) && !failed) {
            val context = LocalPlatformContext.current
            AsyncImage(
                imageLoader = imageLoader
                    ?: coil3.SingletonImageLoader.get(context),
                model = ImageRequest.Builder(context)
                    .data(ThumbnailModel(file.id))
                    // One cache key shared with album/transfer covers
                    // (the old thumb-<id>-<attempt> key decoded and
                    // retained the same image twice in the 64MB cache);
                    // only a retry busts it.
                    .memoryCacheKey(
                        if (attempt == 0) thumbnailCacheKey(file.id)
                        else "${thumbnailCacheKey(file.id)}#$attempt"
                    )
                    .build(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                onLoading = { loading = true },
                onSuccess = {
                    loading = false
                    ThumbnailRetryBudget.clear(file.id)
                },
                onError = {
                    loading = false
                    failed = true
                }
            )
            if (loading && file.category != FileCategory.AUDIO) {
                // Type icon under the spinner: never a silent
                // grey tile while generation queues (live F4).
                // Audio tiles keep the plain icon until the
                // cover lands — no spinner per song.
                FileTypeIcon(
                    name = file.name,
                    mimeType = file.mimeType,
                    category = file.category,
                    tileDp = shortestSide.value,
                    iconColor = iconColor,
                    contentDescription = null
                )
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp
                )
            } else if (loading) {
                FileTypeIcon(
                    name = file.name,
                    mimeType = file.mimeType,
                    category = file.category,
                    tileDp = shortestSide.value,
                    iconColor = iconColor,
                    contentDescription = null
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(iconColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                // Distinct icon per type + type word on the
                // icon itself, always (HTML/PDF/TXT/DOCX…),
                // pills on or off; sized by the tile so small
                // list thumbs still carry it whole.
                FileTypeIcon(
                    name = file.name,
                    mimeType = file.mimeType,
                    category = file.category,
                    tileDp = shortestSide.value,
                    iconColor = iconColor,
                    contentDescription = contentDescription
                )
            }
        }

        if (file.category == FileCategory.VIDEO) {
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .background(color = SCRIM, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(badgeSize * 0.66f),
                    tint = Color.White
                )
            }
            // The pill carries duration; don't say it twice.
            file.durationMs?.takeIf { it > 0 && showDuration && !showPills }?.let { duration ->
                Text(
                    text = Formatters.duration(duration),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(color = SCRIM, shape = RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }

        if (showPills) {
            val spec = thumbnailPillSpec(
                number = pillNumber!!,
                file = file,
                tileDp = shortestSide.value,
                realThumbnail = realThumbnail
            )
            ThumbnailPill(
                spec = spec,
                modifier = Modifier
                    .align(if (realThumbnail) Alignment.BottomStart else Alignment.TopStart)
                    .padding(spec.insetDp.dp)
            )
            if (file.isAvailableOffline && shortestSide >= 64.dp) {
                OfflinePill(
                    tileDp = shortestSide.value,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                )
            }
        }
    }
}

private val SCRIM = Color.Black.copy(alpha = 0.45f)
private const val BADGE_RATIO = 0.34f
private val DURATION_MIN_SIDE = 72.dp

/**
 * Negative cache for thumbnail generation failures: at most
 * [MAX_ATTEMPTS] retries per file per [WINDOW_MS], with growing
 * backoff, shared across compositions and section switches. A tile
 * that exhausts the budget keeps its type placeholder until the
 * window passes or a load succeeds.
 */
internal object ThumbnailRetryBudget {
    const val MAX_ATTEMPTS = 12
    const val WINDOW_MS = 10L * 60 * 1000

    private data class Entry(var attempts: Int, var firstAttemptAt: Long)

    private val entries = mutableMapOf<String, Entry>()

    @Synchronized
    fun attemptsFor(fileId: String, now: Long = System.currentTimeMillis()): Int {
        val entry = entries[fileId] ?: return 0
        if (now - entry.firstAttemptAt > WINDOW_MS) {
            entries.remove(fileId)
            return 0
        }
        return entry.attempts
    }

    @Synchronized
    fun canRetry(fileId: String, now: Long = System.currentTimeMillis()): Boolean =
        attemptsFor(fileId, now) < MAX_ATTEMPTS

    @Synchronized
    fun recordAttempt(fileId: String, now: Long = System.currentTimeMillis()): Int {
        val entry = entries[fileId]
        if (entry == null || now - entry.firstAttemptAt > WINDOW_MS) {
            entries[fileId] = Entry(attempts = 1, firstAttemptAt = now)
            return 1
        }
        entry.attempts += 1
        return entry.attempts
    }

    /** 2.5s, 5s, 10s … capped at 30s. */
    @Synchronized
    fun backoffMs(fileId: String, now: Long = System.currentTimeMillis()): Long {
        val attempts = attemptsFor(fileId, now)
        return (2_500L shl attempts.coerceAtMost(4)).coerceAtMost(30_000L)
    }

    @Synchronized
    fun clear(fileId: String) {
        entries.remove(fileId)
    }
}
