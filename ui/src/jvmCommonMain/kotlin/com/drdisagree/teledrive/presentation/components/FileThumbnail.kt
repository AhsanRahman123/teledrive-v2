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
    pillNumber: Int? = null
) {
    // Text can carry one too: a note holding a link previews as that link.
    val supportsThumbnail = file.category == FileCategory.IMAGE ||
            file.category == FileCategory.VIDEO ||
            MimeTypes.isText(file.mimeType) ||
            MimeTypes.isApk(file.mimeType, file.name)
    var failed by remember(file.id) { mutableStateOf(false) }
    var loading by remember(file.id) { mutableStateOf(true) }
    var attempt by remember(file.id) { mutableStateOf(0) }
    // A thumbnail that fails once (generation raced a download, the
    // queue was busy) retries instead of sitting grey forever while
    // the tile stays on screen (2.1.6 gallery placeholders).
    LaunchedEffect(failed, file.id) {
        if (failed && attempt < 3) {
            delay(2_500L)
            attempt++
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
                model = ImageRequest.Builder(context)
                    .data(ThumbnailModel(file.id))
                    .memoryCacheKey("thumb-${file.id}-$attempt")
                    .build(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                onLoading = { loading = true },
                onSuccess = { loading = false },
                onError = {
                    loading = false
                    failed = true
                }
            )
            if (loading) {
                // Say it is loading; a silent grey tile reads as broken.
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(iconColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                // Type word on the placeholder icon itself, always
                // (HTML/PDF/TXT/DOCX…), pills on or off; sized by
                // the tile so small list thumbs still carry it.
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement =
                        androidx.compose.foundation.layout.Arrangement
                            .spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 2.dp)
                ) {
                    Icon(
                        imageVector = iconForFile(file.name, file.category),
                        contentDescription = contentDescription,
                        modifier = Modifier.size(
                            if (shortestSide < 48.dp) 18.dp else 28.dp
                        ),
                        tint = iconColor
                    )
                    FileTypeLabelBadge(
                        label = com.drdisagree.teledrive.core.files
                            .fileTypeLabel(file.name, file.mimeType),
                        tileDp = shortestSide.value
                    )
                }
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
