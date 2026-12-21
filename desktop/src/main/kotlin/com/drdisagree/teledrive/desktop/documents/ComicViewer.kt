package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.ui.ViewerTextInputFocus
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.drdisagree.teledrive.desktop.ui.image.ImageDecodePlan
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.desktop.archive.ArchiveEngine
import com.drdisagree.teledrive.desktop.archive.ArchiveReader
import com.drdisagree.teledrive.desktop.archive.ArchiveFormat
import com.drdisagree.teledrive.desktop.archive.RemoteArchiveReader
import com.drdisagree.teledrive.core.media.MediaByteSource
import androidx.compose.runtime.mutableLongStateOf
import com.drdisagree.teledrive.desktop.documents.books.ComicPages
import com.drdisagree.teledrive.desktop.resources.comic_next_page
import com.drdisagree.teledrive.desktop.resources.comic_no_pages
import com.drdisagree.teledrive.desktop.resources.comic_page_of
import com.drdisagree.teledrive.desktop.resources.comic_previous_page
import com.drdisagree.teledrive.desktop.resources.comic_rtl
import com.drdisagree.teledrive.desktop.resources.image_actual_size
import com.drdisagree.teledrive.desktop.resources.image_auto
import com.drdisagree.teledrive.desktop.resources.image_fill
import com.drdisagree.teledrive.desktop.resources.image_fit
import com.drdisagree.teledrive.desktop.resources.image_fit_height
import com.drdisagree.teledrive.desktop.resources.image_fit_width
import com.drdisagree.teledrive.desktop.ui.image.ImageFitMode
import com.drdisagree.teledrive.desktop.ui.image.ImageSizeReader
import com.drdisagree.teledrive.desktop.ui.image.ImageTransformState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.LoadingState
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

/**
 * The comic reader (CBZ/CBR/CBT/CB7, spec Part 8.2): image entries are
 * extracted in natural order to a temp dir under the cache through the
 * archive engine (which sniffs the container, so every comic format
 * opens the same way), then shown one page at a time with the image
 * viewer's zoom/pan transform, fit modes, prev/next (buttons and arrow
 * keys) and an RTL toggle that reverses the page order. The temp dir
 * is deleted when the viewer goes away.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ComicViewer(
    file: DriveFile,
    path: String,
    modifier: Modifier = Modifier,
    /** Online comic: list over ranged reads, fetch pages on demand. */
    remoteSourceFactory: (() -> MediaByteSource)? = null,
    remoteFormat: ArchiveFormat? = null
) {
    val storagePaths = koinInject<AppStoragePaths>()
    val tempDir = remember(file.id) {
        File(
            storagePaths.cacheDir,
            "comic-" + file.id.filter { it.isLetterOrDigit() || it == '-' }
        )
    }
    var pages by remember(file.id) { mutableStateOf<List<File>?>(null) }
    var pageEntries by remember(file.id) { mutableStateOf<List<String>>(emptyList()) }
    var remoteReader by remember(file.id) { mutableStateOf<RemoteArchiveReader?>(null) }
    var localReader by remember(file.id) { mutableStateOf<ArchiveReader?>(null) }
    var errorMessage by remember(file.id) { mutableStateOf<String?>(null) }
    var loadStage by remember(file.id) { mutableStateOf("") }
    var reloadTick by remember(file.id) { mutableIntStateOf(0) }
    var pageError by remember(file.id) { mutableStateOf<String?>(null) }
    var fetchedBytes by remember(file.id) { mutableLongStateOf(0L) }
    var extractedTick by remember(file.id) { mutableIntStateOf(0) }
    var failed by remember(file.id) { mutableStateOf(false) }
    var displayIndex by remember(file.id) { mutableIntStateOf(0) }
    var rtl by remember(file.id) { mutableStateOf(false) }
    val transform = remember(file.id) { ImageTransformState() }
    var viewportWidthPx by remember { mutableStateOf(0f) }
    var viewportHeightPx by remember { mutableStateOf(0f) }

    LaunchedEffect(file.id, path, reloadTick) {
        pages = null
        errorMessage = null
        failed = false
        loadStage = if (remoteSourceFactory != null) {
            "Listing ${file.name} online"
        } else {
            "Opening ${file.name}"
        }
        // One path for local and online comics (wholeness): list the
        // entries, take named image pages, sniff extensionless
        // candidates by magic bytes, and extract pages on demand
        // (current +/- 1) instead of unpacking the whole chapter.
        // A listing failure is reported as itself — never as the
        // misleading "no readable pages" (field-test B11).
        val listed = withContext(Dispatchers.IO) {
            runCatching {
                runCatching { remoteReader?.close() }
                runCatching { localReader?.close() }
                remoteReader = null
                localReader = null
                tempDir.deleteRecursively()
                tempDir.mkdirs()
                val reader: ArchiveReader = if (
                    remoteSourceFactory != null && remoteFormat != null
                ) {
                    RemoteArchiveReader.open(
                        source = remoteSourceFactory(),
                        format = remoteFormat,
                        onBytesFetched = { fetchedBytes = it }
                    ).also { remoteReader = it }
                } else {
                    ArchiveEngine.open(File(path), null)
                        .also { localReader = it }
                }
                val names = reader.entries
                    .filter { !it.isDirectory && it.sizeBytes != 0L }
                    .map { it.path }
                val named = ComicPages.sortedEntries(names)
                val candidates = ComicPages.sortedCandidates(names)
                val sniffed = mutableListOf<String>()
                candidates.forEachIndexed { index, name ->
                    loadStage = "Checking possible page ${index + 1} " +
                        "of ${candidates.size} in ${file.name}"
                    val probe = File(tempDir, "probe-$index")
                    val isImage = runCatching {
                        reader.extract(name, probe)
                        val head = ByteArray(16)
                        val read = probe.inputStream().use { it.read(head) }
                        read > 0 && ComicPages.hasImageMagic(head.copyOf(read))
                    }.getOrDefault(false)
                    probe.delete()
                    if (isImage) sniffed += name
                }
                ComicPages.mergeSorted(named + sniffed)
            }
        }
        listed.fold(
            onSuccess = { names ->
                pageEntries = names
                pages = names.mapIndexed { index, name ->
                    File(
                        tempDir,
                        "%05d-%s".format(
                            index,
                            name.replace('\\', '/').substringAfterLast('/')
                        )
                    )
                }
            },
            onFailure = { failure ->
                failed = true
                errorMessage = failure.message
                    ?: "This comic could not be opened"
            }
        )
    }
    DisposableEffect(file.id) {
        onDispose {
            runCatching { remoteReader?.close() }
            runCatching { localReader?.close() }
            runCatching { tempDir.deleteRecursively() }
        }
    }

    val pageFiles = pages
    if (pageFiles == null && !failed) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LoadingState()
                if (loadStage.isNotEmpty()) {
                    Text(
                        text = loadStage + if (remoteSourceFactory != null) {
                            " — ${com.drdisagree.teledrive.presentation.common.Formatters.bytes(fetchedBytes)} fetched so far"
                        } else {
                            ""
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }
    if (failed) {
        EmptyState(
            icon = Icons.Outlined.Description,
            title = "This comic could not be opened",
            description = errorMessage,
            actionLabel = "Try again",
            onAction = { reloadTick++ },
            modifier = modifier.fillMaxSize()
        )
        return
    }
    if (pageFiles.isNullOrEmpty()) {
        EmptyState(
            icon = Icons.Outlined.Description,
            title = stringResource(DesktopRes.string.comic_no_pages),
            description = "No image pages were found inside ${file.name}, " +
                "including extensionless entries checked by content.",
            actionLabel = "Try again",
            onAction = { reloadTick++ },
            modifier = modifier.fillMaxSize()
        )
        return
    }

    val count = pageFiles.size
    val safeDisplay = displayIndex.coerceIn(0, count - 1)
    val actualIndex = if (rtl) count - 1 - safeDisplay else safeDisplay
    val pageFile = pageFiles[actualIndex]
    LaunchedEffect(actualIndex, pageEntries, remoteReader, localReader) {
        val reader: ArchiveReader = remoteReader ?: localReader
            ?: return@LaunchedEffect
        val failure = withContext(Dispatchers.IO) {
            var currentFailure: String? = null
            for (index in (actualIndex - 1)..(actualIndex + 1)) {
                val entry = pageEntries.getOrNull(index) ?: continue
                val target = pageFiles.getOrNull(index) ?: continue
                if (!target.isFile || target.length() == 0L) {
                    val result = runCatching { reader.extract(entry, target) }
                    if (index == actualIndex &&
                        (result.isFailure || !target.isFile ||
                            target.length() == 0L)
                    ) {
                        currentFailure = result.exceptionOrNull()?.message
                            ?: "This page could not be unpacked"
                    }
                }
            }
            currentFailure
        }
        pageError = failure
        extractedTick++
    }
    var dims by remember(pageFile.absolutePath) { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(pageFile.absolutePath, extractedTick) {
        dims = withContext(Dispatchers.IO) {
            if (pageFile.isFile) ImageSizeReader.read(pageFile) else null
        }
    }
    LaunchedEffect(actualIndex) { transform.reset() }

    fun step(delta: Int) {
        displayIndex = (safeDisplay + delta).coerceIn(0, count - 1)
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(file.id) { focusRequester.requestFocus() }
    val density = LocalDensity.current

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            TooltipIconButton(
                tooltip = stringResource(DesktopRes.string.comic_previous_page),
                onClick = { step(-1) }, enabled = safeDisplay > 0) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(DesktopRes.string.comic_previous_page)
                )
            }
            Text(
                text = stringResource(DesktopRes.string.comic_page_of, safeDisplay + 1, count),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            TooltipIconButton(
                tooltip = stringResource(DesktopRes.string.comic_next_page),
                onClick = { step(1) }, enabled = safeDisplay < count - 1) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(DesktopRes.string.comic_next_page)
                )
            }
            TextButton(onClick = {
                val modes = ImageFitMode.entries
                val next = modes[(modes.indexOf(transform.mode) + 1) % modes.size]
                val size = dims
                if (size != null && viewportWidthPx > 0f && viewportHeightPx > 0f) {
                    transform.setMode(
                        next, viewportWidthPx, viewportHeightPx, size.first, size.second
                    )
                }
            }) {
                Text(
                    stringResource(
                        // Cycling walks every ImageFitMode entry and
                        // ImageTransformState.setMode already implements
                        // each one (AUTO/WIDTH/HEIGHT included), so the
                        // label just names the current mode.
                        when (transform.mode) {
                            ImageFitMode.AUTO -> DesktopRes.string.image_auto
                            ImageFitMode.FIT -> DesktopRes.string.image_fit
                            ImageFitMode.WIDTH -> DesktopRes.string.image_fit_width
                            ImageFitMode.HEIGHT -> DesktopRes.string.image_fit_height
                            ImageFitMode.FILL -> DesktopRes.string.image_fill
                            ImageFitMode.ACTUAL -> DesktopRes.string.image_actual_size
                        }
                    )
                )
            }
            TextButton(onClick = { rtl = !rtl }) {
                Text(
                    text = stringResource(DesktopRes.string.comic_rtl),
                    color = if (rtl) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        if (count > 1) {
            Slider(
                value = safeDisplay.toFloat(),
                onValueChange = { displayIndex = it.toInt().coerceIn(0, count - 1) },
                valueRange = 0f..(count - 1).toFloat(),
                steps = (count - 2).coerceAtLeast(0),
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    // Typing owns its keys everywhere (2.1.10),
                    // same shared guard as W/E at the window
                    // route: arrows/Home/End move the text
                    // cursor while a field is focused.
                    if (ViewerTextInputFocus.isTextInputFocused) {
                        return@onPreviewKeyEvent false
                    }
                    when (event.key) {
                        Key.DirectionRight -> {
                            step(if (rtl) -1 else 1)
                            true
                        }

                        Key.DirectionLeft -> {
                            step(if (rtl) 1 else -1)
                            true
                        }

                        Key.PageDown -> {
                            step(1)
                            true
                        }

                        Key.PageUp -> {
                            step(-1)
                            true
                        }

                        Key.MoveHome -> {
                            displayIndex = 0
                            true
                        }

                        Key.MoveEnd -> {
                            displayIndex = count - 1
                            true
                        }

                        else -> false
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val viewportWidth = constraints.maxWidth.toFloat()
            val viewportHeight = constraints.maxHeight.toFloat()
            viewportWidthPx = viewportWidth
            viewportHeightPx = viewportHeight
            val size = dims
            // Page decode bound follows zoom (full resolution when
            // zoomed, capped), only rising within one page.
            val pageContext = LocalPlatformContext.current
            var decodeBound by remember(pageFile.absolutePath) {
                mutableIntStateOf(0)
            }
            val wantedBound = ImageDecodePlan.boundFor(
                viewportLongEdge = maxOf(viewportWidth, viewportHeight).toInt()
                    .coerceAtLeast(1024),
                zoomPercent = if (size != null) {
                    transform.zoomPercent(
                        viewportWidth, viewportHeight, size.first, size.second
                    )
                } else {
                    (transform.zoom * 100).toInt()
                },
                naturalWidth = size?.first,
                naturalHeight = size?.second
            )
            LaunchedEffect(wantedBound) {
                if (wantedBound > decodeBound) decodeBound = wantedBound
            }
            val pageRequest = remember(pageFile.absolutePath, decodeBound) {
                ImageRequest.Builder(pageContext)
                    .data(pageFile)
                    .size(
                        decodeBound.coerceAtLeast(1024),
                        decodeBound.coerceAtLeast(1024)
                    )
                        .diskCachePolicy(CachePolicy.DISABLED)
                    .memoryCachePolicy(
                        if (decodeBound <= 2048) CachePolicy.ENABLED
                        else CachePolicy.DISABLED
                    )
                    .build()
            }
            if (size == null && pageError != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Page ${safeDisplay + 1} could not be opened",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = pageError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { reloadTick++ }) {
                        Text("Try again")
                    }
                }
            } else if (size == null) {
                AsyncImage(
                    model = pageRequest,
                    contentDescription = file.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val (imageWidth, imageHeight) = size
                val fit = transform.fitScale(
                    viewportWidth, viewportHeight, imageWidth, imageHeight
                )
                val (rotatedWidth, rotatedHeight) = transform.rotatedDims(imageWidth, imageHeight)
                val total = transform.totalScale(
                    viewportWidth, viewportHeight, imageWidth, imageHeight
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onPointerEvent(PointerEventType.Scroll) { event ->
                            val change = event.changes.firstOrNull()
                                ?: return@onPointerEvent
                            transform.zoomByWheelSteps(
                                steps = -change.scrollDelta.y,
                                cursorX = change.position.x - viewportWidth / 2f,
                                cursorY = change.position.y - viewportHeight / 2f,
                                viewportWidth = viewportWidth,
                                viewportHeight = viewportHeight,
                                imageWidth = imageWidth,
                                imageHeight = imageHeight
                            )
                            change.consume()
                        }
                        .pointerInput(pageFile.absolutePath) {
                            detectDragGestures { change, dragAmount ->
                                transform.panBy(
                                    dragAmount.x, dragAmount.y,
                                    viewportWidth, viewportHeight,
                                    imageWidth, imageHeight
                                )
                                change.consume()
                            }
                        }
                        .pointerInput(pageFile.absolutePath) {
                            detectTapGestures(
                                onDoubleTap = { transform.reset() }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .requiredSize(
                                with(density) { (rotatedWidth * fit).toDp() },
                                with(density) { (rotatedHeight * fit).toDp() }
                            )
                            .graphicsLayer {
                                scaleX = total
                                scaleY = total
                                translationX = transform.offsetX
                                translationY = transform.offsetY
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = pageRequest,
                            contentDescription = file.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.requiredSize(
                                with(density) { (imageWidth * fit).toDp() },
                                with(density) { (imageHeight * fit).toDp() }
                            )
                        )
                    }
                }
            }
        }
    }
}
