package com.drdisagree.teledrive.desktop.ui.image

import com.drdisagree.teledrive.desktop.ui.ViewerTextInputFocus
import com.drdisagree.teledrive.desktop.ui.imageLoadingPillVisible
import com.drdisagree.teledrive.desktop.ui.imageNavDirection
import com.drdisagree.teledrive.desktop.ui.selectImageBitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import java.awt.Cursor
import java.awt.Point
import java.awt.Toolkit
import java.awt.image.BufferedImage
import java.util.prefs.Preferences
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.SuccessResult
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.drdisagree.teledrive.core.media.ThumbnailModel
import com.drdisagree.teledrive.desktop.resources.image_actual_size
import com.drdisagree.teledrive.desktop.resources.image_fill
import com.drdisagree.teledrive.desktop.resources.image_fit
import com.drdisagree.teledrive.desktop.resources.image_flip_horizontal
import com.drdisagree.teledrive.desktop.resources.image_flip_vertical
import com.drdisagree.teledrive.desktop.resources.image_fullscreen
import com.drdisagree.teledrive.desktop.resources.image_info_aperture
import com.drdisagree.teledrive.desktop.resources.image_info_camera
import com.drdisagree.teledrive.desktop.resources.image_info_dimensions
import com.drdisagree.teledrive.desktop.resources.image_info_dimensions_value
import com.drdisagree.teledrive.desktop.resources.image_info_exposure
import com.drdisagree.teledrive.desktop.resources.image_info_focal_length
import com.drdisagree.teledrive.desktop.resources.image_info_iso
import com.drdisagree.teledrive.desktop.resources.image_info_lens
import com.drdisagree.teledrive.desktop.resources.image_info_location
import com.drdisagree.teledrive.desktop.resources.image_info_size
import com.drdisagree.teledrive.desktop.resources.image_info_software
import com.drdisagree.teledrive.desktop.resources.image_info_taken
import com.drdisagree.teledrive.desktop.resources.image_info_title
import com.drdisagree.teledrive.desktop.resources.image_info_type
import com.drdisagree.teledrive.desktop.resources.image_rotate_left
import com.drdisagree.teledrive.desktop.resources.image_rotate_right
import com.drdisagree.teledrive.desktop.resources.image_slideshow_interval
import com.drdisagree.teledrive.desktop.resources.image_slideshow_loop
import com.drdisagree.teledrive.desktop.resources.image_slideshow_seconds
import com.drdisagree.teledrive.desktop.resources.image_slideshow_shuffle
import com.drdisagree.teledrive.desktop.resources.image_slideshow_start
import com.drdisagree.teledrive.desktop.resources.image_slideshow_stop
import com.drdisagree.teledrive.desktop.resources.image_zoom_in
import com.drdisagree.teledrive.desktop.resources.image_zoom_out
import com.drdisagree.teledrive.desktop.resources.image_zoom_percent
import com.drdisagree.teledrive.desktop.ui.FullscreenSource
import com.drdisagree.teledrive.desktop.ui.LocalFullscreenController
import com.drdisagree.teledrive.desktop.ui.ViewerControlsState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.preview_image_undecodable
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes
import com.drdisagree.teledrive.presentation.components.CompactMenuItem
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

/** The image area's current size in pixels, shared with the toolbar and the key handler. */
private class ViewportTracker {
    var width: Float by mutableFloatStateOf(0f)
    var height: Float by mutableFloatStateOf(0f)
}

/**
 * The full image viewer (spec Part 5, on the ImageGlass model): smooth
 * zoom to the cursor (wheel, Ctrl+wheel, keys, double-click), pan when
 * zoomed, rotate, mirror, fit/fill/actual-size modes, a labelled toolbar
 * on top, the folder-scoped filmstrip along the bottom, a slideshow that
 * pauses on any interaction, neighbouring images pre-decoded, and an info
 * panel with the file facts and whatever EXIF the file really carries.
 *
 * The viewer's whole world is [scopeImages] — the images of the folder /
 * channel / album it was opened from (see FolderImageScope). It composes
 * only while its pane owns the shell's viewer session, like every viewer.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ImageViewer(
    file: DriveFile,
    model: Any,
    scopeImages: List<DriveFile>,
    slideshow: SlideshowState,
    onOpenImage: (String) -> Unit,
    /** Arrow/Page next-previous (2.1.23): keyboard navigation
     *  lives in the viewer itself, so it cannot die when focus
     *  sits on the slider/toolbar or on the failure screen. */
    onNavigate: (Int) -> Unit = {},
    onControlsVisibilityChange: (Boolean) -> Unit = {},
    /** Filmstrip bitmaps the caller already holds (archive entry
     *  thumbnails); gallery images resolve through ThumbnailModel. */
    filmstripBitmaps: Map<String, ImageBitmap?> = emptyMap(),
    /** Chrome overlaying the top of this viewer (the preview header);
     *  the fit safe area starts below it. In-archive the entry nav row
     *  already paid that inset, so the caller passes 0 there. */
    topChromeInset: Dp = 72.dp,
    modifier: Modifier = Modifier
) {
    // Controls discipline (field-test problem 12): one shared
    // state machine — auto-hide off keeps controls up, H/click
    // hides and stays hidden through mouse moves, mouse move
    // revives only an auto-hide. Both toggles persist; only a
    // manual hide is remembered as a preference.
    val viewerPrefs = remember {
        Preferences.userNodeForPackage(ImageTransformState::class.java)
    }
    var controlsState by remember {
        mutableStateOf(
            ViewerControlsState.restored(
                autoHide = viewerPrefs.getBoolean("image_auto_hide_controls", true),
                showControlsPreference =
                    viewerPrefs.getBoolean("image_show_controls", true),
                nowMs = System.currentTimeMillis()
            )
        )
    }
    val controlsVisible = controlsState.visible
    fun applyControls(next: ViewerControlsState, persistPreference: Boolean = false) {
        controlsState = next
        if (persistPreference) {
            viewerPrefs.putBoolean(
                "image_show_controls", next.showControlsPreference
            )
        }
    }
    fun toggleControlsManual() {
        applyControls(
            controlsState.onToggleManual(System.currentTimeMillis()),
            persistPreference = true
        )
    }
    fun pokeControls() {
        val now = System.currentTimeMillis()
        // Throttle: state writes on every mouse-move would recompose
        // the whole viewer; 250 ms granularity is plenty for a 3 s
        // timer. A manual hide ignores the move entirely — the
        // state machine returns itself unchanged.
        if (controlsState.mode == ViewerControlsState.Mode.AUTO_HIDDEN ||
            now - controlsState.lastInteractionMs > 250
        ) {
            applyControls(controlsState.onPointerMove(now))
        }
    }
    LaunchedEffect(controlsState) {
        val now = System.currentTimeMillis()
        val deadline = controlsState.nextHideDeadlineMs(now)
            ?: return@LaunchedEffect
        delay((deadline - now).coerceAtLeast(0L))
        applyControls(controlsState.onIdleCheck(System.currentTimeMillis()))
    }
    LaunchedEffect(controlsVisible) {
        onControlsVisibilityChange(controlsVisible)
    }
    val transform = remember(file.id) {
        ImageTransformState().apply { resetToFit() }
    }
    val clickToggle = remember(file.id) { ImageClickToggle() }
    val viewport = remember { ViewportTracker() }
    var loadState by remember(file.id) {
        mutableStateOf(ImageLoadState.start(System.currentTimeMillis()))
    }
    var retryTick by remember(file.id) { mutableIntStateOf(0) }
    var infoOpen by remember(file.id) { mutableStateOf(false) }
    var exif by remember(file.id) { mutableStateOf<List<ImageInfoEntry>?>(null) }

    // Pixel dimensions: the catalogue's recorded size first, then the
    // format header. Transforms stay off until a real size is known.
    val recordedWidth = file.width
    val recordedHeight = file.height
    var dims by remember(file.id) {
        mutableStateOf(
            if (recordedWidth != null && recordedHeight != null) {
                recordedWidth to recordedHeight
            } else {
                null
            }
        )
    }
    LaunchedEffect(model) {
        if (dims == null) {
            dims = withContext(Dispatchers.IO) { ImageSizeReader.read(model) }
        }
    }

    // Animated GIFs (field-test problem 13): the still-image path
    // decodes one sub-rectangle frame — static, small, off-centre.
    // A GIF instead plays through GifFrameSource, each frame
    // composited onto the logical canvas and swapped inside the
    // same transform box, so it opens centred at fit and keeps
    // animating while zoomed, like the phone. Decode failure
    // falls back to the still path below.
    val isGif = remember(file.id, model) {
        GifFrameSource.looksLikeGif(file.mimeType, file.name, model)
    }
    // Retained across switches (2.1.11): the prior picture stays
    // up until the next decode lands — no blank/loading flash
    // on W/E. shownForId/gifForId say which file it belongs to.
    var gifBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var gifForId by remember { mutableStateOf<String?>(null) }
    var shownBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var shownForId by remember { mutableStateOf<String?>(null) }
    var sharpening by remember(file.id) { mutableStateOf(false) }
    // Vector decodes (SVG) have no bitmap to hold; they render through
    // AsyncImage and scale losslessly at any zoom.
    var vectorFallback by remember(file.id) { mutableStateOf(false) }
    var dimsFromBitmap by remember(file.id) { mutableStateOf(false) }
    var decodeBound by remember(file.id) { mutableIntStateOf(0) }
    LaunchedEffect(file.id, model, isGif, retryTick) {
        if (!isGif) return@LaunchedEffect
        withContext(Dispatchers.Default) {
            val source = GifFrameSource.forModel(model)
            if (source == null) {
                // No silent infinite loading for a GIF either.
                loadState = loadState.onFailure(
                    "This picture could not be opened"
                )
                return@withContext
            }
            try {
                while (isActive) {
                    var frame = source.nextFrame()
                    if (frame == null) {
                        if (source.knownFrameCount <= 1) break
                        source.reset()
                        frame = source.nextFrame() ?: break
                    }
                    if (source.canvasWidth > 0 && source.canvasHeight > 0) {
                        // The logical canvas is the true size; any
                        // recorded size that disagrees is a thumbnail's.
                        dims = source.canvasWidth to source.canvasHeight
                    }
                    gifBitmap = frame.image.toComposeImageBitmap()
                    gifForId = file.id
                    // Ready GIF replaces a prior still outright
                    // (F1): drop the stale retained bitmap.
                    if (shownForId != file.id) {
                        shownBitmap = null
                        shownForId = null
                    }
                    loadState = loadState.onSuccess()
                    delay(frame.delayMs)
                }
            } finally {
                source.close()
                if (gifForId != file.id) {
                    loadState = loadState.onFailure(
                        "This picture could not be opened"
                    )
                }
            }
        }
    }
    LaunchedEffect(file.id, infoOpen) {
        if (infoOpen && exif == null) {
            exif = withContext(Dispatchers.IO) {
                when (model) {
                    is File -> ImageExifReader.read(model)
                    is ByteArray -> ImageExifReader.read(model)
                    is String -> ImageExifReader.read(File(model))
                    else -> emptyList()
                }
            }
        }
    }

    // Full-resolution decode (problem 7): the bound follows the zoom
    // (ImageDecodePlan), only ever rises within one image, and the new
    // bitmap replaces the old only once decoded — zooming never flashes
    // blank or crossfades. The sharp bitmap is held by this viewer only
    // (outside Coil's capped memory cache) and dropped on switch/exit.
    val wantedBound = run {
        val size = dims
        val percent = if (size != null && viewport.width > 0f) {
            transform.zoomPercent(viewport.width, viewport.height, size.first, size.second)
        } else {
            (transform.zoom * 100).toInt()
        }
        ImageDecodePlan.boundFor(
            viewportLongEdge = maxOf(viewport.width, viewport.height).toInt()
                .coerceAtLeast(1024),
            zoomPercent = percent,
            naturalWidth = if (dimsFromBitmap) null else dims?.first,
            naturalHeight = if (dimsFromBitmap) null else dims?.second
        )
    }
    val context = LocalPlatformContext.current
    // Neighbouring images pre-decoded (2.1.11 instant switch):
    // the two scope neighbours warm the capped Coil memory
    // cache at the EXACT bound + cache key the switch decode
    // will request (the old 1600 prefetch missed the decode
    // bound's cache key, so every switch re-decoded and
    // flashed). Bounded: two neighbours, local copies up to
    // the plan's size cap, bound capped at the base bound.
    // Archive entries ride their extracted local copy when the
    // archive neighbour extraction has landed it.
    LaunchedEffect(scopeImages, file.id) {
        val index = scopeImages.indexOfFirst { it.id == file.id }
        if (index < 0) return@LaunchedEffect
        val loader = SingletonImageLoader.get(context)
        val bound = wantedBound.coerceAtMost(BASE_DECODE_BOUND)
        val plan = neighbourPrefetchPlan(index, scopeImages.size) { i ->
            scopeImages.getOrNull(i)?.takeIf { it.localPath != null }?.sizeBytes
        }
        for (step in plan) {
            val neighbour = scopeImages[step.index]
            if (!neighbour.id.startsWith("archive-entry:")) {
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(ThumbnailModel(neighbour.id)).build()
                )
            }
            if (step.fullDecode) {
                neighbour.localPath?.let { path ->
                    loader.enqueue(
                        ImageRequest.Builder(context)
                            .data(File(path))
                            .size(bound, bound)
                            .memoryCacheKey(
                                imageDecodeCacheKey(neighbour.id, bound)
                            )
                            .diskCachePolicy(CachePolicy.DISABLED)
                            .build()
                    )
                }
            }
        }
    }
    LaunchedEffect(wantedBound) {
        if (wantedBound > decodeBound) {
            // First decode lands immediately at the wanted bound;
            // later bound rises (zoom steps) settle first, so a
            // zoom gesture does not restart a full Coil decode
            // per step and stall sharpening forever (viewer
            // overhaul). The shown bitmap stays up meanwhile.
            if (shownBitmap != null) delay(DECODE_BOUND_SETTLE_MS)
            if (wantedBound > decodeBound) decodeBound = wantedBound
        }
    }
    // Memory trim (2.1.2 memory verdict: growth with use only partly
    // fell back): the bound only ever rose, so one deep zoom held a
    // full-resolution bitmap for the rest of the viewing session even
    // back at fit. When the wanted bound has stayed well below the
    // held one, re-decode at the smaller bound and let the big bitmap
    // go. The swap happens only once the smaller decode lands, so
    // nothing flashes; zooming in again re-sharpens as before.
    LaunchedEffect(wantedBound, decodeBound) {
        if (decodeBound > 0 && wantedBound * 2 < decodeBound) {
            delay(DECODE_SHRINK_DELAY_MS)
            if (wantedBound * 2 < decodeBound) decodeBound = wantedBound
        }
    }
    LaunchedEffect(file.id, model, decodeBound, isGif, retryTick) {
        if (isGif || decodeBound <= 0) return@LaunchedEffect
        // Only a decode larger than what is shown is "sharpening";
        // the memory-trim shrink decode stays silent.
        sharpening = if (shownForId == file.id) {
            shownBitmap?.let {
                decodeBound > maxOf(it.width, it.height)
            } ?: false
        } else {
            false
        }
        val loader = SingletonImageLoader.get(context)
        // A first decode that never answers must not pin
        // "Loading picture…" forever (2.1.5 archives verdict:
        // next image stuck loading). Bounded only while nothing
        // is shown; a sharpening decode over a shown bitmap may
        // take its time.
        val result = withTimeoutOrNull(
            if (shownBitmap == null) ImageLoadState.DEFAULT_DEADLINE_MS
            else Long.MAX_VALUE
        ) {
            loader.execute(
            ImageRequest.Builder(context)
                .data(model)
                .size(decodeBound, decodeBound)
                .memoryCacheKey(
                    imageDecodeCacheKey(file.id, decodeBound)
                )
                .diskCachePolicy(CachePolicy.DISABLED)
                .memoryCachePolicy(
                    if (decodeBound <= BASE_DECODE_BOUND) {
                        CachePolicy.ENABLED
                    } else {
                        CachePolicy.DISABLED
                    }
                )
                .build()
            )
        }
        sharpening = false
        val image = (result as? SuccessResult)?.image
        if (image is BitmapImage) {
            loadState = loadState.onSuccess()
            shownBitmap = image.bitmap.asComposeImageBitmap()
            shownForId = file.id
            // Ready still replaces a prior GIF outright (F1):
            // the old GIF frame must never paint over it.
            if (gifForId != file.id) {
                gifBitmap = null
                gifForId = null
            }
            if (dims == null && image.width > 0 && image.height > 0) {
                // Header never answered (AVIF/RAW-class): the decoded
                // size still gives true aspect, so every control works;
                // the bound keeps growing with zoom from here.
                dims = image.width to image.height
                dimsFromBitmap = maxOf(image.width, image.height) >= decodeBound
            }
        } else if (image != null) {
            loadState = loadState.onSuccess()
            vectorFallback = true
            // Ready SVG replaces any prior bitmap (F1).
            if (gifForId != file.id) {
                gifBitmap = null
                gifForId = null
            }
            if (shownForId != file.id) {
                shownBitmap = null
                shownForId = null
            }
        } else if (shownForId != file.id) {
            // Bounded, honest, retryable — never "Loading picture…"
            // forever (the state machine has no such transition).
            // A prior picture kept up during the switch does not
            // hide a real failure of the new one.
            loadState = loadState.onFailure(
                if (result == null) {
                    "This picture did not finish loading"
                } else {
                    "This picture could not be opened"
                }
            )
        }
    }
    // No dispose-clear on switch: the retained bitmap is the
    // keep-prior picture until the next file is ready, when the
    // ready path clears the stale one (F1). It is dropped when
    // this viewer leaves composition entirely.
    // Dimensions landing late must pull any pre-dimension pan/zoom
    // back inside the real framing.
    LaunchedEffect(dims) {
        val size = dims ?: return@LaunchedEffect
        if (viewport.width > 0f) {
            transform.clampOffsets(
                viewport.width, viewport.height, size.first, size.second
            )
        }
    }

    val failedLoad = loadState as? ImageLoadState.Failed
    if (failedLoad != null && gifForId != file.id) {
        // Failure never kills keyboard navigation (2.1.23): the
        // old early return dropped focus and every key handler,
        // so one rapid-nav fetch failure stranded the viewer.
        val failureFocus = remember { FocusRequester() }
        LaunchedEffect(file.id) { failureFocus.requestFocus() }
        Box(
            modifier = modifier.fillMaxSize()
                .focusRequester(failureFocus)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown ||
                        ViewerTextInputFocus.isTextInputFocused
                    ) {
                        return@onPreviewKeyEvent false
                    }
                    val direction = imageNavDirection(
                        imageNavKeyName(event.key)
                    )
                    if (direction != 0) {
                        slideshow.onUserInteraction()
                        onNavigate(direction)
                        true
                    } else {
                        false
                    }
                }
        ) {
        EmptyState(
            icon = Icons.Filled.BrokenImage,
            title = stringResource(Res.string.preview_image_undecodable),
            description = failedLoad.reason + " — " + file.name +
                " (" + Formatters.bytes(file.sizeBytes) + ")",
            actionLabel = "Try again",
            onAction = {
                loadState = loadState.onRetry(System.currentTimeMillis())
                retryTick++
            },
            modifier = Modifier.fillMaxSize()
        )
        }
        return
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(file.id) { focusRequester.requestFocus() }
    val fullscreen = LocalFullscreenController.current
    // Escape ladder layer: info panel closes before fullscreen
    // exits. Registered with the one holder; the AWT dispatcher
    // asks it before any Compose key handler.
    val currentInfoOpen by androidx.compose.runtime.rememberUpdatedState(infoOpen)
    DisposableEffect(fullscreen) {
        val unregister = fullscreen?.registerEscapeHandler {
            if (currentInfoOpen) {
                infoOpen = false
                true
            } else {
                false
            }
        }
        onDispose { unregister?.invoke() }
    }
    val density = LocalDensity.current
    // F1: ready bitmap by matching file id; prior bitmap only
    // while the next is not ready/failed (selectImageBitmap).
    val displayedBitmap = selectImageBitmap(
        currentFileId = file.id,
        gifForId = gifForId,
        gifBitmap = gifBitmap,
        shownForId = shownForId,
        shownBitmap = shownBitmap,
        vectorReady = vectorFallback,
        failed = failedLoad != null,
        filmstripBitmap = filmstripBitmaps[file.id]
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerHoverIcon(
                if (controlsVisible) PointerIcon.Default else PointerIcon(BLANK_CURSOR)
            )
            .onPointerEvent(PointerEventType.Move) { pokeControls() }
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // Typing owns its keys everywhere (2.1.10),
                // same shared guard as W/E at the window route.
                if (ViewerTextInputFocus.isTextInputFocused) {
                    return@onPreviewKeyEvent false
                }
                val size = dims
                // Arrow/Page navigation (2.1.23), preview phase so
                // it wins over a focused slider/toolbar: keyboard
                // nav must not stop after touching the controls.
                val navDirection = imageNavDirection(imageNavKeyName(event.key))
                if (navDirection != 0) {
                    slideshow.onUserInteraction()
                    onNavigate(navDirection)
                    return@onPreviewKeyEvent true
                }
                when (event.key) {
                    Key.Plus, Key.Equals -> {
                        slideshow.onUserInteraction()
                        if (size != null) {
                            transform.zoomInCentre(
                                viewport.width, viewport.height, size.first, size.second
                            )
                        } else {
                            transform.zoomStepCentre(1.25f)
                        }
                        true
                    }

                    Key.Minus -> {
                        slideshow.onUserInteraction()
                        if (size != null) {
                            transform.zoomOutCentre(
                                viewport.width, viewport.height, size.first, size.second
                            )
                        } else {
                            transform.zoomStepCentre(1f / 1.25f)
                        }
                        true
                    }

                    Key.Zero -> {
                        slideshow.onUserInteraction()
                        if (size != null) {
                            transform.setMode(
                                ImageFitMode.ACTUAL,
                                viewport.width, viewport.height, size.first, size.second
                            )
                        } else {
                            transform.setModeOnly(ImageFitMode.ACTUAL)
                        }
                        true
                    }

                    Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six -> {
                        slideshow.onUserInteraction()
                        val mode = when (event.key) {
                            Key.One -> ImageFitMode.AUTO
                            Key.Three -> ImageFitMode.WIDTH
                            Key.Four -> ImageFitMode.HEIGHT
                            Key.Six -> ImageFitMode.FILL
                            else -> ImageFitMode.FIT
                        }
                        if (size != null) {
                            transform.setMode(
                                mode, viewport.width, viewport.height,
                                size.first, size.second
                            )
                        } else {
                            transform.setModeOnly(mode)
                        }
                        true
                    }

                    Key.R -> {
                        slideshow.onUserInteraction()
                        transform.rotate(clockwise = !event.isShiftPressed)
                        // Rotated framing re-clamps into the safe
                        // area: never bleeding under toolbar/strip.
                        size?.let { (w, h) ->
                            transform.clampOffsets(
                                viewport.width, viewport.height, w, h
                            )
                        }
                        true
                    }

                    Key.H -> {
                        if (event.isShiftPressed) {
                            slideshow.onUserInteraction()
                            transform.flipHorizontal()
                        } else {
                            // Old app: H hides/shows the controls.
                            // A manual hide holds through mouse
                            // moves until H or a click shows them.
                            toggleControlsManual()
                        }
                        true
                    }

                    // F11 and Escape are owned by the window host
                    // alone (one state holder): handling them here
                    // too risks a double toggle that lands back
                    // where it started. The info panel is an Escape
                    // layer registered above.

                    Key.V -> {
                        slideshow.onUserInteraction()
                        transform.flipVertical()
                        true
                    }

                    Key.I -> {
                        infoOpen = !infoOpen
                        true
                    }

                    Key.F -> {
                        fullscreen?.toggle(FullscreenSource.F_KEY)
                        fullscreen != null
                    }

                    else -> false
                }
            }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val fullWidth = constraints.maxWidth.toFloat()
            val fullHeight = constraints.maxHeight.toFloat()
            // One fit rule everywhere: the whole image inside the
            // safe area between the overlaying header and the
            // toolbar/filmstrip, centred there — chrome never
            // covers it, rotated or not, Gallery or in-archive.
            // The reserve is stable while chrome auto-hides, so the
            // picture never jumps when controls come and go.
            val bottomChrome = if (scopeImages.size > 1) 160.dp else 84.dp
            val safe = ImageSafeArea.of(
                viewportWidth = fullWidth,
                viewportHeight = fullHeight,
                topChromePx = with(density) { (topChromeInset + 8.dp).toPx() },
                bottomChromePx = with(density) { bottomChrome.toPx() }
            )
            val viewportWidth = safe.width
            val viewportHeight = safe.height
            val centreShiftY = safe.centreShiftY
            viewport.width = viewportWidth
            viewport.height = viewportHeight
            val size = dims
            if (size == null) {
                // No trustworthy dimensions yet: plain centred fit
                // until the header probe lands. Click still toggles
                // the controls here — hide/show must not depend on
                // whether dimensions arrived.
                Box(
                    modifier = Modifier.fillMaxSize()
                        .padding(
                            top = topChromeInset + 8.dp,
                            bottom = bottomChrome
                        )
                        .onPointerEvent(PointerEventType.Scroll) { event ->
                            val change = event.changes.firstOrNull()
                                ?: return@onPointerEvent
                            slideshow.onUserInteraction()
                            transform.zoomWheelStepsOnly(
                                steps = -change.scrollDelta.y,
                                cursorX = change.position.x - fullWidth / 2f,
                                cursorY = change.position.y +
                                    with(density) {
                                        (topChromeInset + 8.dp).toPx()
                                    } - (fullHeight / 2f + centreShiftY)
                            )
                            change.consume()
                        }
                        .imageClickAndPan(
                            key = file.id,
                            clickToggle = clickToggle,
                            onInteraction = { slideshow.onUserInteraction() },
                            onPan = { dx, dy -> transform.panByOnly(dx, dy) },
                            onToggleControls = { toggleControlsManual() },
                            onDoubleTap = {
                                if (transform.zoom > 1.01f) {
                                    transform.resetToFit()
                                } else {
                                    transform.zoomStepCentre(2f)
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val bitmap = displayedBitmap
                    val imageModifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = transform.zoom *
                            if (transform.flippedHorizontally) -1f else 1f
                        scaleY = transform.zoom *
                            if (transform.flippedVertically) -1f else 1f
                        rotationZ = transform.rotationDegrees
                        translationX = transform.offsetX
                        translationY = transform.offsetY
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = file.name,
                            modifier = imageModifier,
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        // Instant thumbnail while the real decode runs:
                        // never a blank flash, never dead controls.
                        AsyncImage(
                            // An archive entry has no thumbnail-store
                            // row: ThumbnailModel(entry id) resolved
                            // to nothing, so the picture stayed blank
                            // and zoom looked dead (2.1.6 verdict).
                            // Its extracted local file is the model.
                            model = when {
                                vectorFallback -> model
                                file.localPath != null -> File(file.localPath)
                                else -> ThumbnailModel(file.id)
                            },
                            contentDescription = file.name,
                            modifier = imageModifier,
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            } else {
                val (imageWidth, imageHeight) = size
                val fit = transform.fitScale(viewportWidth, viewportHeight, imageWidth, imageHeight)
                val (rotatedWidth, rotatedHeight) = transform.rotatedDims(imageWidth, imageHeight)
                val total = transform.totalScale(viewportWidth, viewportHeight, imageWidth, imageHeight)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onPointerEvent(PointerEventType.Scroll) { event ->
                            val change = event.changes.firstOrNull()
                                ?: return@onPointerEvent
                            slideshow.onUserInteraction()
                            transform.zoomByWheelSteps(
                                steps = -change.scrollDelta.y,
                                cursorX = change.position.x - fullWidth / 2f,
                                cursorY = change.position.y -
                                    (fullHeight / 2f + centreShiftY),
                                viewportWidth = viewportWidth,
                                viewportHeight = viewportHeight,
                                imageWidth = imageWidth,
                                imageHeight = imageHeight
                            )
                            change.consume()
                        }
                        .imageClickAndPan(
                            key = Triple(file.id, imageWidth, imageHeight),
                            clickToggle = clickToggle,
                            onInteraction = { slideshow.onUserInteraction() },
                            onPan = { dx, dy ->
                                transform.panBy(
                                    dx, dy,
                                    viewportWidth, viewportHeight,
                                    imageWidth, imageHeight
                                )
                            },
                            // Left-click toggles controls (old app),
                            // manual-hide rules apply, every click.
                            onToggleControls = { toggleControlsManual() },
                            onDoubleTap = { offset ->
                                val percent = transform.zoomPercent(
                                    viewportWidth, viewportHeight,
                                    imageWidth, imageHeight
                                )
                                if (!transform.isFitBase) {
                                    // Any zoom/pan/rotate -> back to the
                                    // one fit framing.
                                    transform.resetToFit()
                                } else {
                                    // Fit base -> exactly 100% at cursor
                                    // (in or out: a small picture fit
                                    // above 100% steps down to actual).
                                    transform.zoomAt(
                                        cursorX = offset.x - fullWidth / 2f,
                                        cursorY = offset.y -
                                            (fullHeight / 2f + centreShiftY),
                                        factor = 100f / percent.coerceAtLeast(1),
                                        viewportWidth = viewportWidth,
                                        viewportHeight = viewportHeight,
                                        imageWidth = imageWidth,
                                        imageHeight = imageHeight
                                    )
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(
                                with(density) { (rotatedWidth * fit).toDp() },
                                with(density) { (rotatedHeight * fit).toDp() }
                            )
                            .graphicsLayer {
                                scaleX = total
                                scaleY = total
                                translationX = transform.offsetX
                                translationY = transform.offsetY + centreShiftY
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val imageModifier = Modifier
                            .requiredSize(
                                with(density) { (imageWidth * fit).toDp() },
                                with(density) { (imageHeight * fit).toDp() }
                            )
                            .graphicsLayer {
                                rotationZ = transform.rotationDegrees
                                scaleX = if (transform.flippedHorizontally) -1f else 1f
                                scaleY = if (transform.flippedVertically) -1f else 1f
                            }
                        val bitmap = displayedBitmap
                        if (bitmap != null) {
                            // Animated GIF frame or the held decode,
                            // swapped in place: zoom/pan/rotate keep
                            // working while a sharper decode runs.
                            Image(
                                bitmap = bitmap,
                                contentDescription = file.name,
                                modifier = imageModifier,
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            AsyncImage(
                                model = if (vectorFallback) model else ThumbnailModel(file.id),
                                contentDescription = file.name,
                                modifier = imageModifier,
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
            }
        }

        if (imageLoadingPillVisible(
                isLoading = loadState.isLoading && !isGif &&
                    !vectorFallback,
                hasDisplayedBitmap = displayedBitmap != null
            )
        ) {
            // One honest loading line, only while nothing is on
            // screen: name + true size. A keep-prior picture and
            // sharpening over a shown picture stay silent — no
            // Opening/Sharpening flash between photos (2.1.23).
            Text(
                text = "Loading picture\u2026 " + file.name +
                    " (" + Formatters.bytes(file.sizeBytes) + ")",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topChromeInset + 8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f)
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (scopeImages.size > 1) 92.dp else 16.dp)
        ) {
            ImageToolbar(
                transform = transform,
                viewport = viewport,
                dims = dims,
                slideshow = slideshow,
                infoOpen = infoOpen,
                autoHideControls = controlsState.autoHide,
                onToggleAutoHide = {
                    val next = controlsState.onSetAutoHide(
                        enabled = !controlsState.autoHide,
                        nowMs = System.currentTimeMillis()
                    )
                    viewerPrefs.putBoolean(
                        "image_auto_hide_controls", next.autoHide
                    )
                    applyControls(next)
                },
                onToggleControls = { toggleControlsManual() },
                onToggleInfo = { infoOpen = !infoOpen },
                onRefocus = { focusRequester.requestFocus() }
            )
        }

        AnimatedVisibility(
            visible = scopeImages.size > 1 && controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Filmstrip(
                images = scopeImages,
                bitmaps = filmstripBitmaps,
                currentId = file.id,
                onOpenImage = { id ->
                    slideshow.onUserInteraction()
                    onOpenImage(id)
                },
                modifier = Modifier
            )
        }

        // Modal, centred, with a scrim — never a card floating over
        // the picture pretending to be a sheet (2.1.6 verdict).
        if (infoOpen) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { infoOpen = false }
            ) {
                ImageInfoPanel(file = file, dims = dims, exif = exif) {
                    infoOpen = false
                }
            }
        }
    }
}

@Composable
private fun ImageToolbar(
    transform: ImageTransformState,
    viewport: ViewportTracker,
    dims: Pair<Int, Int>?,
    slideshow: SlideshowState,
    infoOpen: Boolean,
    autoHideControls: Boolean = true,
    onToggleAutoHide: () -> Unit = {},
    onToggleControls: () -> Unit = {},
    onToggleInfo: () -> Unit,
    onRefocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSlideshowMenu by remember { mutableStateOf(false) }
    val fullscreen = LocalFullscreenController.current
    fun act(action: () -> Unit) {
        action()
        onRefocus()
    }
    fun setMode(mode: ImageFitMode) {
        act {
            slideshow.onUserInteraction()
            val size = dims
            if (size != null) {
                transform.setMode(
                    mode, viewport.width, viewport.height, size.first, size.second
                )
            } else {
                transform.setModeOnly(mode)
            }
        }
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        ToolButton(
            icon = Icons.Filled.ZoomOut,
            label = stringResource(DesktopRes.string.image_zoom_out),
            onClick = {
                act {
                    slideshow.onUserInteraction()
                    val size = dims
                    if (size != null) {
                        transform.zoomOutCentre(
                            viewport.width, viewport.height, size.first, size.second
                        )
                    } else {
                        transform.zoomStepCentre(1f / 1.25f)
                    }
                }
            }
        )
        // Item 13: horizontal zoom bar in the same band. Dragging
        // zooms about the centre both ways; wheel/pinch/button
        // zoom moves the thumb because it reads transform.zoom.
        Slider(
            value = ImageTransformState.zoomBarFraction(transform.zoom),
            onValueChange = { fraction ->
                slideshow.onUserInteraction()
                transform.setZoomCentre(
                    ImageTransformState.zoomForBarFraction(fraction)
                )
                val size = dims
                if (size != null) {
                    transform.clampOffsets(
                        viewport.width, viewport.height, size.first, size.second
                    )
                }
            },
            valueRange = 0f..1f,
            modifier = Modifier.width(150.dp)
        )
        val percent = dims?.let { (w, h) ->
            transform.zoomPercent(viewport.width, viewport.height, w, h)
        }
        if (percent != null) {
            Text(
                text = stringResource(DesktopRes.string.image_zoom_percent, percent),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clickable {
                        act {
                            slideshow.onUserInteraction()
                            transform.resetToFit()
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            )
        } else {
            Text(
                text = transform.mode.name.lowercase()
                    .replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clickable {
                        act {
                            slideshow.onUserInteraction()
                            transform.resetToFit()
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            )
        }
        ToolButton(
            icon = Icons.Filled.ZoomIn,
            label = stringResource(DesktopRes.string.image_zoom_in),
            onClick = {
                act {
                    slideshow.onUserInteraction()
                    val size = dims
                    if (size != null) {
                        transform.zoomInCentre(
                            viewport.width, viewport.height, size.first, size.second
                        )
                    } else {
                        transform.zoomStepCentre(1.25f)
                    }
                }
            }
        )
        ToolbarDivider()
        ModeButton(
            label = "Auto",
            selected = transform.mode == ImageFitMode.AUTO,
            onClick = { setMode(ImageFitMode.AUTO) }
        )
        ModeButton(
            label = stringResource(DesktopRes.string.image_fit),
            selected = transform.mode == ImageFitMode.FIT,
            onClick = { setMode(ImageFitMode.FIT) }
        )
        ModeButton(
            label = stringResource(DesktopRes.string.image_fill),
            selected = transform.mode == ImageFitMode.FILL,
            onClick = { setMode(ImageFitMode.FILL) }
        )
        ModeButton(
            label = stringResource(DesktopRes.string.image_actual_size),
            selected = transform.mode == ImageFitMode.ACTUAL,
            onClick = { setMode(ImageFitMode.ACTUAL) }
        )
        ToolbarDivider()
        ToolButton(
            icon = Icons.Filled.RotateLeft,
            label = stringResource(DesktopRes.string.image_rotate_left),
            onClick = {
                act {
                    slideshow.onUserInteraction()
                    transform.rotate(clockwise = false)
                    dims?.let { (w, h) ->
                        transform.clampOffsets(
                            viewport.width, viewport.height, w, h
                        )
                    }
                }
            }
        )
        ToolButton(
            icon = Icons.Filled.RotateRight,
            label = stringResource(DesktopRes.string.image_rotate_right),
            onClick = {
                act {
                    slideshow.onUserInteraction()
                    transform.rotate(clockwise = true)
                    dims?.let { (w, h) ->
                        transform.clampOffsets(
                            viewport.width, viewport.height, w, h
                        )
                    }
                }
            }
        )
        ToolButton(
            icon = Icons.Filled.Flip,
            label = stringResource(DesktopRes.string.image_flip_horizontal),
            selected = transform.flippedHorizontally,
            onClick = {
                act {
                    slideshow.onUserInteraction()
                    transform.flipHorizontal()
                }
            }
        )
        ToolButton(
            icon = Icons.Filled.Flip,
            label = stringResource(DesktopRes.string.image_flip_vertical),
            selected = transform.flippedVertically,
            iconModifier = Modifier.rotate(90f),
            onClick = {
                act {
                    slideshow.onUserInteraction()
                    transform.flipVertical()
                }
            }
        )
        ToolbarDivider()
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToolButton(
                    icon = if (slideshow.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    label = stringResource(
                        if (slideshow.playing) {
                            DesktopRes.string.image_slideshow_stop
                        } else {
                            DesktopRes.string.image_slideshow_start
                        }
                    ),
                    selected = slideshow.playing,
                    onClick = { act { slideshow.toggle() } }
                )
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.image_slideshow_interval),
                    onClick = { showSlideshowMenu = true }) {
                    Icon(
                        Icons.Filled.ArrowDropDown,
                        contentDescription = stringResource(DesktopRes.string.image_slideshow_interval)
                    )
                }
            }
            DropdownMenu(
                expanded = showSlideshowMenu,
                onDismissRequest = { showSlideshowMenu = false },
                modifier = Modifier.widthIn(min = 220.dp, max = 320.dp)
                    .heightIn(max = 480.dp)
            ) {
                SlideshowState.INTERVAL_CHOICES_MS.forEach { interval ->
                    CompactMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    DesktopRes.string.image_slideshow_seconds,
                                    (interval / 1000).toInt()
                                )
                            )
                        },
                        icon = if (slideshow.intervalMs == interval) Icons.Filled.Check else null,
                        onClick = {
                            slideshow.setInterval(interval)
                            showSlideshowMenu = false
                            onRefocus()
                        }
                    )
                }
                HorizontalDivider()
                CompactMenuItem(
                    text = { Text(stringResource(DesktopRes.string.image_slideshow_loop)) },
                    icon = if (slideshow.loop) Icons.Filled.Check else null,
                    onClick = {
                        slideshow.loop = !slideshow.loop
                        onRefocus()
                    }
                )
                CompactMenuItem(
                    text = { Text(stringResource(DesktopRes.string.image_slideshow_shuffle)) },
                    icon = if (slideshow.shuffle) Icons.Filled.Check else null,
                    onClick = {
                        slideshow.shuffle = !slideshow.shuffle
                        onRefocus()
                    }
                )
            }
        }
        ToolButton(
            icon = Icons.Filled.Info,
            label = stringResource(DesktopRes.string.image_info_title),
            selected = infoOpen,
            onClick = { act { onToggleInfo() } }
        )
        ToolButton(
            icon = if (autoHideControls) Icons.Filled.VisibilityOff
            else Icons.Filled.Visibility,
            label = if (autoHideControls) "Auto-hide on" else "Auto-hide off",
            selected = autoHideControls,
            onClick = { act { onToggleAutoHide() } }
        )
        ToolButton(
            icon = Icons.Filled.VisibilityOff,
            label = "Hide (H)",
            onClick = { act { onToggleControls() } }
        )
        if (fullscreen != null) {
            val inFullscreen = fullscreen.isFullscreen()
            ToolButton(
                icon = if (inFullscreen) Icons.Filled.FullscreenExit
                else Icons.Filled.Fullscreen,
                label = if (inFullscreen) "Exit fullscreen"
                else stringResource(DesktopRes.string.image_fullscreen),
                selected = inFullscreen,
                // No immediate refocus: activation is part of the
                // holder's transition, identical for every door
                // (the old refocus raced the native transition
                // and F11 then never arrived).
                onClick = { fullscreen.toggle(FullscreenSource.BUTTON) }
            )
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
    iconModifier: Modifier = Modifier
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0f)
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = iconModifier.size(20.dp),
            tint = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            }
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun ModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0f)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    )
}

@Composable
private fun ToolbarDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .size(width = 1.dp, height = 32.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    ExperimentalComposeUiApi::class
)
@Composable
private fun Filmstrip(
    images: List<DriveFile>,
    bitmaps: Map<String, ImageBitmap?> = emptyMap(),
    currentId: String,
    onOpenImage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val stripScope = rememberCoroutineScope()
    val currentIndex = images.indexOfFirst { it.id == currentId }
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) listState.animateScrollToItem(currentIndex)
    }
    LazyRow(
        state = listState,
        modifier = modifier
            .onPointerEvent(PointerEventType.Scroll) { event ->
                val change = event.changes.firstOrNull()
                    ?: return@onPointerEvent
                // Wheel over the strip scrolls the strip, never zooms
                // the picture behind it.
                val delta = (change.scrollDelta.y + change.scrollDelta.x) * 160f
                if (delta != 0f) {
                    stripScope.launch { listState.scrollBy(delta) }
                    change.consume()
                }
            }
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(images, key = { _, image -> image.id }) { _, image ->
            val isCurrent = image.id == currentId
            val held = bitmaps[image.id]
            val thumbModifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (isCurrent) {
                            Modifier.border(
                                2.dp,
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(8.dp)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onOpenImage(image.id) }
            if (held != null) {
                Image(
                    bitmap = held,
                    contentDescription = image.name,
                    contentScale = ContentScale.Crop,
                    modifier = thumbModifier
                )
            } else {
                AsyncImage(
                    model = image.localPath?.let { File(it) }
                        ?: ThumbnailModel(image.id),
                    contentDescription = image.name,
                    contentScale = ContentScale.Crop,
                    modifier = thumbModifier
                )
            }
        }
    }
}

@Composable
private fun ImageInfoPanel(
    file: DriveFile,
    dims: Pair<Int, Int>?,
    exif: List<ImageInfoEntry>?,
    onClose: () -> Unit
) {
    Card(
        modifier = Modifier.widthIn(min = 320.dp, max = 460.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f)
        )
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(DesktopRes.string.image_info_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.image_info_title),
                    onClick = onClose) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(DesktopRes.string.image_info_title)
                    )
                }
            }
            Text(
                text = file.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            val recordedWidth = file.width
            val recordedHeight = file.height
            val shownDims = dims ?: if (recordedWidth != null && recordedHeight != null) {
                recordedWidth to recordedHeight
            } else {
                null
            }
            shownDims?.let { (width, height) ->
                InfoRow(
                    label = stringResource(DesktopRes.string.image_info_dimensions),
                    value = stringResource(
                        DesktopRes.string.image_info_dimensions_value,
                        width,
                        height
                    )
                )
            }
            InfoRow(
                label = stringResource(DesktopRes.string.image_info_size),
                value = Formatters.bytes(file.sizeBytes)
            )
            InfoRow(
                label = stringResource(DesktopRes.string.image_info_type),
                value = file.mimeType
            )
            if (!exif.isNullOrEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                exif.forEach { entry ->
                    InfoRow(label = infoLabel(entry.kind), value = entry.value)
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        TooltipIconButton(
            tooltip = "Copy",
            onClick = {
                clipboard.setText(
                    androidx.compose.ui.text.AnnotatedString(value)
                )
            }
        ) {
            Icon(
                Icons.Filled.ContentCopy,
                contentDescription = "Copy",
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun infoLabel(kind: ImageInfoKind): String = stringResource(
    when (kind) {
        ImageInfoKind.CAMERA -> DesktopRes.string.image_info_camera
        ImageInfoKind.LENS -> DesktopRes.string.image_info_lens
        ImageInfoKind.TAKEN -> DesktopRes.string.image_info_taken
        ImageInfoKind.EXPOSURE -> DesktopRes.string.image_info_exposure
        ImageInfoKind.APERTURE -> DesktopRes.string.image_info_aperture
        ImageInfoKind.ISO -> DesktopRes.string.image_info_iso
        ImageInfoKind.FOCAL_LENGTH -> DesktopRes.string.image_info_focal_length
        ImageInfoKind.LOCATION -> DesktopRes.string.image_info_location
        ImageInfoKind.SOFTWARE -> DesktopRes.string.image_info_software
    }
)

/** At/below this bound the decode may sit in Coil's capped memory cache. */
private const val BASE_DECODE_BOUND = 2048

/**
 * One memory-cache key for a switch decode and its neighbour
 * prefetch (2.1.11): same file + same bound = cache hit on
 * switch, whatever model object carries the bytes.
 */
internal fun imageDecodeCacheKey(fileId: String, bound: Int): String =
    "image-decode:$fileId:$bound"

private const val DECODE_SHRINK_DELAY_MS = 4_000L
private const val DECODE_BOUND_SETTLE_MS = 180L
private const val DOUBLE_TAP_ZOOM = 2f
private const val DOUBLE_TAP_THRESHOLD = 1.05f
// Lazy, never eager: this top-level property shares the file
// class with pure helpers (imageDecodeCacheKey), so an eager
// Toolkit call ran on first touch of any of them and threw
// HeadlessException on display-less hosts (Linux CI,
// 2026-12-24) before the helper itself executed. The cursor
// is only needed once the real viewer hides its controls.
private val BLANK_CURSOR: Cursor by lazy {
    Toolkit.getDefaultToolkit().createCustomCursor(
        BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB),
        Point(0, 0), "blank"
    )
}

/**
 * One gesture for click-toggle, double-tap zoom and pan (2.1.2
 * verdict problem 3). The old pair of competing detectors made
 * clicks intermittent when zoomed: tap detection waited out the
 * double-tap window before toggling (so the impatient second click
 * became a zoom), and mouse jitter while pressing let the drag
 * detector claim the gesture and cancel the tap. Here a click
 * toggles on release, immediately, jitter included; a second click
 * inside the window restores the toggle and zooms instead
 * ([ImageClickToggle]); movement past the click allowance is a pan
 * and never toggles on release. Secondary buttons are left alone.
 */
private fun Modifier.imageClickAndPan(
    key: Any,
    clickToggle: ImageClickToggle,
    onInteraction: () -> Unit,
    onPan: (Float, Float) -> Unit,
    onToggleControls: () -> Unit,
    onDoubleTap: (androidx.compose.ui.geometry.Offset) -> Unit
): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!currentEvent.buttons.isPrimaryPressed &&
            down.type == androidx.compose.ui.input.pointer.PointerType.Mouse
        ) {
            return@awaitEachGesture
        }
        onInteraction()
        var last = down.position
        var maxDisplacement = 0f
        var panning = false
        var up = down
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id }
                ?: break
            up = change
            if (!change.pressed) break
            val displacement = (change.position - down.position).getDistance()
            if (displacement > maxDisplacement) maxDisplacement = displacement
            if (!panning &&
                maxDisplacement > ImageClickToggle.CLICK_SLOP_PX
            ) {
                panning = true
                clickToggle.onPan()
                // Replay the movement spent crossing the click
                // allowance, so the picture does not lag the hand.
                last = down.position
            }
            if (panning) {
                val delta = change.position - last
                if (delta.x != 0f || delta.y != 0f) onPan(delta.x, delta.y)
                change.consume()
            }
            last = change.position
        }
        if (!panning && ImageClickToggle.isClick(
                displacementPx = maxDisplacement,
                durationMs = up.uptimeMillis - down.uptimeMillis
            )
        ) {
            when (clickToggle.onClick(
                nowMs = up.uptimeMillis,
                x = down.position.x,
                y = down.position.y
            )) {
                ImageClickToggle.Action.TOGGLE -> onToggleControls()
                ImageClickToggle.Action.DOUBLE_TAP -> {
                    // Undo the first click's toggle, then zoom: the
                    // same end state as the old delayed tap.
                    onToggleControls()
                    onDoubleTap(down.position)
                }
            }
        }
    }
}

/** Compose Key -> the pure nav-name table (2.1.23). */
private fun imageNavKeyName(key: Key): String = when (key) {
    Key.DirectionLeft -> "DirectionLeft"
    Key.DirectionRight -> "DirectionRight"
    Key.PageUp -> "PageUp"
    Key.PageDown -> "PageDown"
    else -> ""
}
