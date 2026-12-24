package com.drdisagree.teledrive.desktop.directlook

import com.drdisagree.teledrive.desktop.window.PreviewSwitchKeys
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.mutableIntStateOf
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.drdisagree.teledrive.desktop.ui.image.GifFrameSource
import com.drdisagree.teledrive.desktop.ui.image.ImageDecodePlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import coil3.compose.AsyncImagePainter
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import com.drdisagree.teledrive.desktop.archive.ArchiveExtractionQueue
import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.core.media.PartedMediaByteSource
import com.drdisagree.teledrive.core.media.TelegramMediaByteSource
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.FilePartDao
import com.drdisagree.teledrive.desktop.archive.ArchiveFormat
import com.drdisagree.teledrive.desktop.archive.ArchiveFormats
import com.drdisagree.teledrive.desktop.documents.ApkRemotePreview
import com.drdisagree.teledrive.desktop.ui.ArchiveEscapeAction
import com.drdisagree.teledrive.desktop.ui.archiveEscapeAction
import com.drdisagree.teledrive.desktop.ui.ArchiveBrowserPane
import com.drdisagree.teledrive.desktop.ui.ArchiveBrowserState
import com.drdisagree.teledrive.desktop.ui.ArchiveEntryBackChip
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.PdfEngine
import java.io.File
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.files.DocumentKind
import com.drdisagree.teledrive.desktop.documents.BookViewer
import com.drdisagree.teledrive.desktop.documents.ComicViewer
import com.drdisagree.teledrive.desktop.documents.DocumentUnavailableState
import com.drdisagree.teledrive.desktop.documents.PdfViewer
import com.drdisagree.teledrive.desktop.documents.HtmlViewer
import com.drdisagree.teledrive.desktop.media.MediaStreamServer
import com.drdisagree.teledrive.desktop.media.player.DesktopMediaPlayer
import com.drdisagree.teledrive.desktop.media.player.rememberBackgroundToggleState
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.media.player.VlcPlayback
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback
import com.drdisagree.teledrive.desktop.resources.directlook_close
import com.drdisagree.teledrive.desktop.resources.directlook_download_failed
import com.drdisagree.teledrive.desktop.resources.directlook_open_full
import com.drdisagree.teledrive.desktop.resources.directlook_position
import com.drdisagree.teledrive.desktop.ui.DownloadState
import com.drdisagree.teledrive.desktop.ui.InlineStreamPlayer
import com.drdisagree.teledrive.desktop.ui.streamByteSource
import com.drdisagree.teledrive.desktop.ui.OpenExternallyState
import com.drdisagree.teledrive.desktop.ui.StreamState
import com.drdisagree.teledrive.desktop.ui.viewerKind
import com.drdisagree.teledrive.desktop.ui.serveAudioStream
import com.drdisagree.teledrive.desktop.ui.streamedAudioFallback
import kotlinx.coroutines.CoroutineScope
import com.drdisagree.teledrive.desktop.viewer.ViewerKind
import com.drdisagree.teledrive.desktop.viewer.ViewerSession
import com.drdisagree.teledrive.desktop.viewer.ViewerSessionManager
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.LinkedText
import com.drdisagree.teledrive.presentation.common.MarkdownText
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.ErrorState
import com.drdisagree.teledrive.presentation.components.LoadingState
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.presentation.platform.LocalUrlOpener
import com.drdisagree.teledrive.presentation.preview.DirectLookRequest
import com.drdisagree.teledrive.presentation.preview.toQuerySpec
import com.drdisagree.teledrive.presentation.preview.ApkPreview
import com.drdisagree.teledrive.presentation.preview.PreviewContent
import com.drdisagree.teledrive.presentation.preview.PreviewContentResolver
import com.drdisagree.teledrive.presentation.preview.PreviewFetchPolicy
import com.drdisagree.teledrive.presentation.preview.isResolveOnlyVideoWarmable
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.message_download_queued
import com.drdisagree.teledrive.resources.preview_image_undecodable
import com.drdisagree.teledrive.resources.preview_no_preview
import com.drdisagree.teledrive.resources.preview_preparing
import com.drdisagree.teledrive.resources.preview_progress_bytes
import com.drdisagree.teledrive.resources.preview_truncated_download_view
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

/**
 * DirectLook's fetch policy (spec Part 4): a Space preview is judged on
 * being instant from Telegram, so media always streams (the byte-source
 * seam), archives are fetched for their listing, and the auto-fetch cap
 * is larger than the full-screen preview's. Beyond the cap the overlay
 * says so plainly instead of starting a large transfer unasked.
 */
private val DIRECT_LOOK_POLICY = PreviewFetchPolicy(
    autoFetchLimitBytes = Long.MAX_VALUE,
    streamMediaWithoutPreference = true,
    autoFetchArchives = true,
    openDirectly = true,
    // Same ranged archive/comic/APK browsing as the full preview:
    // a Space preview must not download a whole archive to list it.
    deferArchivesToSurface = true
)

/** Owns the open DirectLook request for the desktop shell. */
class DirectLookHostState {

    var current: DirectLookRequest? by mutableStateOf(null)
        private set

    private var sessionToken by mutableStateOf(0)

    /** A token that changes on every open, so each open is a fresh overlay session. */
    val token: Int get() = sessionToken

    fun open(request: DirectLookRequest) {
        current = request
        sessionToken++
    }

    fun close() {
        val closing = current ?: return
        current = null
        closing.onClosed()
    }
}

/**
 * The DirectLook host: resolves the request's folder scope (exactly that
 * folder's files, in the list's sort order — §0.6) and renders the
 * overlay above the shell. Rendered by the desktop entry point; the
 * Files list underneath is never navigated away from, so closing the
 * overlay returns to the exact list position by construction.
 */
@Composable
fun DirectLookHost(
    hostState: DirectLookHostState,
    viewerOpenState: com.drdisagree.teledrive.presentation
        .platform.ViewerOpenState
) {
    val request = hostState.current ?: return
    // Widget gate (guardian HOLD 2026-12-24): this overlay is a
    // viewer — Space preview and back-to-video expand — so it
    // raises the viewer-open signal for its whole composed
    // span, loading scrim included. It used to raise nothing
    // and sat outside TeleDriveApp's provider, leaving the
    // transfer widgets visible dimmed through the scrim. The
    // state is Main's hoisted instance, the same one the
    // widget gate inside TeleDriveApp reads.
    com.drdisagree.teledrive.presentation.platform
        .ClaimViewerOpen(viewerOpenState, owner = "directlook")
    val token = hostState.token
    val fileRepository = koinInject<FileRepository>()
    var files by remember(token) { mutableStateOf<List<DriveFile>?>(null) }
    LaunchedEffect(token) {
        val target = request.file
        // Scope is where the file was opened from: the section/list
        // sequence when the caller gave one, else its folder.
        val sequence = request.sequence
        val siblings = runCatching {
            when {
                sequence == null -> fileRepository.observeFiles(
                    FileQuerySpec(
                        folderId = target.folderId,
                        filterByFolder = true,
                        showHidden = target.isHidden,
                        showArchived = target.isArchived,
                        sortField = request.sortField,
                        sortDirection = request.sortDirection
                    )
                ).first()
                sequence.fileIds.isNotEmpty() -> {
                    val byId = fileRepository.observeFilesByIds(sequence.fileIds)
                        .first().associateBy { it.id }
                    sequence.fileIds.mapNotNull { byId[it] }
                }
                else -> fileRepository.observeFiles(
                    sequence.toQuerySpec(target)
                ).first()
            }
        }.getOrDefault(emptyList())
        files = if (siblings.any { it.id == target.id }) siblings else listOf(target)
    }
    val resolved = files
    if (resolved == null) {
        // The loading scrim is itself dismissable: a scrim with no
        // way out is how the list stayed greyed behind the
        // back-to-video error (2026-12-24).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { hostState.close() }
        ) {
            LoadingState()
        }
        return
    }
    // No try/catch error boundary here: Compose forbids catching
    // around composable invocation, so the video slice's boundary
    // could not compile. The stuck-scrim root cause (UrlOpener
    // provider scope) is fixed, and the loading scrim above is
    // dismissable, so a failure can no longer grey the list with
    // no way out.
    DirectLookOverlay(
        request = request,
        files = resolved,
        onClose = { hostState.close() }
    )
}

@Composable
private fun DirectLookOverlay(
    request: DirectLookRequest,
    files: List<DriveFile>,
    onClose: () -> Unit
) {
    val state = remember(request) {
        DirectLookState(
            files = files,
            initialIndex = files.indexOfFirst { it.id == request.file.id }.coerceAtLeast(0)
        )
    }
    val file = state.current
    // W/E never switches the preview behind this overlay
    // (slice 5): suspend the window switch route while open.
    val switchKeySuspender = remember {
        com.drdisagree.teledrive.desktop.window.SwitchKeySuspender()
    }
    DisposableEffect(Unit) {
        switchKeySuspender.setOpen(true)
        onDispose { switchKeySuspender.close() }
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    // Effective page is audio/video (archive-entry media reports
    // through the pane): arrows seek there, never switch (2.1.9).
    var seekPage by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    // Archive browser states hoisted above the per-file pane
    // (2.1.12), as in the full preview: switching files inside
    // the overlay and back keeps listing/folder/search; they
    // dispose once when the overlay closes.
    val archiveStates = remember {
        mutableMapOf<String, ArchiveBrowserState>()
    }
    val archiveScope = rememberCoroutineScope()
    DisposableEffect(Unit) {
        val held = archiveStates
        onDispose {
            held.values.forEach { it.dispose() }
            held.clear()
        }
    }
    // Null when the request has no full-preview nav target
    // (background-video return): no header button, Enter ignored
    // below — never a dead control that only closes the overlay.
    val openFull: (() -> Unit)? = request.onOpenFull?.let { handler ->
        {
            val target = state.current
            onClose()
            if (target != null) handler(target)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f))
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                // Esc bubbles: PDF find/selection and the archive
                // one-level handler consume it first; only an
                // unconsumed Esc closes the overlay.
                if (event.type == KeyEventType.KeyDown &&
                    event.key == Key.Escape
                ) {
                    onClose()
                    true
                } else {
                    false
                }
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (event.key == Key.Escape) return@onPreviewKeyEvent false
                // Typing in search/find/rename inside the overlay
                // keeps its letters (W/E included).
                if (com.drdisagree.teledrive.desktop.ui.ViewerTextInputFocus
                        .isTextInputFocused
                ) {
                    return@onPreviewKeyEvent false
                }
                when (val action = DirectLookKeys.decide(
                        event.toDirectLookEvent(), seekPage = seekPage
                    )) {
                    DirectLookAction.CLOSE -> {
                        onClose()
                        true
                    }

                    DirectLookAction.OPEN_FULL -> {
                        // No nav target: Enter is not consumed
                        // here and the overlay stays open.
                        val open = openFull
                        if (open != null) {
                            open()
                            true
                        } else {
                            false
                        }
                    }

                    else -> state.apply(action)
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClose() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(20.dp)
        ) {
            DirectLookHeader(
                file = file,
                position = if (files.isEmpty()) 0 else state.index + 1,
                count = files.size,
                onOpenFull = openFull,
                onClose = onClose
            )
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (file != null) {
                    DirectLookPane(
                        file = file,
                        archiveStates = archiveStates,
                        archiveScope = archiveScope,
                        zoomFactor = state.zoomFactor,
                        onWheelZoom = { steps -> state.zoomBySteps(steps) },
                        snackbarHostState = snackbarHostState,
                        folderFiles = files,
                        onClose = onClose,
                        onSeekPageChange = { seekPage = it },
                        onSwitchFile = { direction ->
                            if (direction < 0) state.previous()
                            else state.next()
                        }
                    )
                }
            }
            // Image zoom readout only: documents carry their own
            // per-file zoom in their toolbar (2.1.7), and showing
            // the image percent over an HTML/PDF page read as a
            // second, contradictory zoom.
            if (state.zoomFactor != 1f && file != null &&
                MimeTypes.isImage(file.mimeType)
            ) {
                Text(
                    text = "${(state.zoomFactor * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End).padding(top = 8.dp)
                )
            }
        }
        com.drdisagree.teledrive.presentation.components
            .BottomBarSnackbarHost(
            hostState = snackbarHostState,
            applyInset = false,
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        )
    }
}

@Composable
private fun DirectLookHeader(
    file: DriveFile?,
    position: Int,
    count: Int,
    onOpenFull: (() -> Unit)?,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file?.name.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val metadata = file?.let { metadataLine(it, position, count) }
            if (metadata != null) {
                Text(
                    text = metadata,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onOpenFull != null) {
            TooltipIconButton(
                tooltip = stringResource(DesktopRes.string.directlook_open_full),
                onClick = onOpenFull) {
                Icon(
                    Icons.Filled.OpenInFull,
                    contentDescription = stringResource(DesktopRes.string.directlook_open_full)
                )
            }
        }
        TooltipIconButton(
            tooltip = stringResource(DesktopRes.string.directlook_close),
            onClick = onClose) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(DesktopRes.string.directlook_close)
            )
        }
    }
}

/** Header metadata (spec Part 4): size always; resolution/length for media that carries them. */
@Composable
private fun metadataLine(file: DriveFile, position: Int, count: Int): String {
    val parts = mutableListOf(Formatters.bytes(file.sizeBytes))
    val width = file.width
    val height = file.height
    if (width != null && height != null) parts += "$width × $height"
    file.durationMs?.let { parts += Formatters.duration(it) }
    if (count > 1) {
        parts += stringResource(DesktopRes.string.directlook_position, position, count)
    }
    return parts.joinToString("  ·  ")
}

@Composable
private fun DirectLookPane(
    file: DriveFile,
    archiveStates: MutableMap<String, ArchiveBrowserState> =
        mutableMapOf(),
    archiveScope: CoroutineScope? = null,
    zoomFactor: Float,
    onWheelZoom: (Float) -> Unit,
    snackbarHostState: SnackbarHostState,
    folderFiles: List<DriveFile> = emptyList(),
    // Esc forwarded from inside the HTML page (WebView owns the key).
    onClose: () -> Unit = {},
    onSeekPageChange: (Boolean) -> Unit = {},
    onSwitchFile: (Int) -> Unit = {}
) {
    val audioQueueFiles = remember(folderFiles) {
        folderFiles.filter { MimeTypes.isAudio(it.mimeType) }
    }
    val localVideoPaths = remember(folderFiles) {
        folderFiles.filter { MimeTypes.isVideo(it.mimeType) }.mapNotNull { it.localPath }
    }
    val resolver = koinInject<PreviewContentResolver>()
    // Failed retry tick (2.1.12): entry and file alike.
    var retryTick by remember(file.id) { mutableIntStateOf(0) }
    val content by remember(file.id, retryTick) {
        resolver.resolve(file, DIRECT_LOOK_POLICY)
    }.collectAsState(PreviewContent.Loading)
    // Neighbour video resolve-only warm-up (2026-12-24), same
    // seam as the full preview: metadata resolve for next/prev
    // videos while this one plays; the guard guarantees no byte
    // fetch, and byte warm-up stays held back (locked loading).
    LaunchedEffect(file.id, folderFiles) {
        if (!isResolveOnlyVideoWarmable(file.mimeType, file.name)) {
            return@LaunchedEffect
        }
        val at = folderFiles.indexOfFirst { it.id == file.id }
        if (at < 0) return@LaunchedEffect
        for (neighbour in listOfNotNull(
            folderFiles.getOrNull(at + 1),
            folderFiles.getOrNull(at - 1)
        )) {
            if (!isResolveOnlyVideoWarmable(
                    neighbour.mimeType, neighbour.name
                )
            ) continue
            runCatching {
                resolver.resolve(neighbour, DIRECT_LOOK_POLICY)
                    .first {
                        it is PreviewContent.StreamedMedia ||
                            it is PreviewContent.LocalMedia ||
                            it is PreviewContent.Failed ||
                            it is PreviewContent.RequiresDownload ||
                            it is PreviewContent.Unsupported
                    }
            }
        }
    }
    // Serve-time stream tokens for token-guarded release.
    val streamTokens = remember { mutableMapOf<String, String?>() }

    // The folder's audio sequence + resolver, same contract as the full
    // preview (see DesktopPreviewScreen): local paths preload for
    // gapless; streamed preloads answer null to protect the one stream.
    val audioQueueItems = remember(audioQueueFiles) {
        audioQueueFiles.map {
            AudioQueueItem(
                it.id, it.name, it.durationMs ?: 0L,
                localPath = it.localPath, sizeBytes = it.sizeBytes
            )
        }
    }
    val audioStartIndex = remember(audioQueueFiles, file.id) {
        audioQueueFiles.indexOfFirst { it.id == file.id }.coerceAtLeast(0)
    }
    val audioStreamServer = koinInject<MediaStreamServer>()
    val audioTelegramClient = koinInject<TelegramClient>()
    val audioStreamCrypto = koinInject<StreamCrypto>()
    val audioWrappedKeys = koinInject<WrappedKeyRepository>()
    val audioFilePartDao = koinInject<FilePartDao>()
    val audioResolver: suspend (String, Boolean, Boolean) -> String? =
        remember(resolver, audioQueueFiles) {
            { fileId, preload, forceFresh ->
                val target = audioQueueFiles.firstOrNull { it.id == fileId }
                if (target == null) {
                    null
                } else {
                    val resolved = withTimeoutOrNull(30_000L) {
                        resolver.resolve(target, DIRECT_LOOK_POLICY).first { candidate ->
                            candidate is PreviewContent.LocalMedia ||
                                    candidate is PreviewContent.StreamedMedia ||
                                    candidate is PreviewContent.Failed ||
                                    candidate is PreviewContent.Unsupported ||
                                    candidate is PreviewContent.RequiresDownload
                        }
                    }
                    when (resolved) {
                        is PreviewContent.LocalMedia -> {
                            // Force-fresh local unusable ->
                            // streamed (2.1.12), same rule as
                            // the full preview host.
                            val localUsable = File(resolved.path).let {
                                it.isFile && it.length() > 0L
                            }
                            if (forceFresh && !preload) {
                                val streamed = streamedAudioFallback(
                                    target, audioFilePartDao,
                                    audioWrappedKeys
                                )
                                if (streamed != null) {
                                    serveAudioStream(
                                        target, streamed,
                                        audioStreamServer,
                                        audioTelegramClient,
                                        audioStreamCrypto,
                                        audioWrappedKeys,
                                        streamTokens,
                                        audioQueueFiles
                                            .map { it.id }.toSet()
                                    )
                                } else if (localUsable) {
                                    resolved.path
                                } else {
                                    null
                                }
                            } else if (localUsable) {
                                resolved.path
                            } else {
                                null
                            }
                        }
                        is PreviewContent.StreamedMedia -> if (preload) {
                            null
                        } else {
                            // Fresh retry (2.1.10): drop the
                            // wedged stream so serve mints a new
                            // byte source instead of reusing it.
                            // Token-guarded (2.1.12); serve
                            // refuses over a foreign active
                            // stream and records its token.
                            if (forceFresh) {
                                audioStreamServer.shutdownStream(
                                    target.id,
                                    audioStreamServer
                                        .streamTokenFor(target.id)
                                )
                            }
                            serveAudioStream(
                                target, resolved, audioStreamServer,
                                audioTelegramClient, audioStreamCrypto,
                                audioWrappedKeys, streamTokens,
                                audioQueueFiles.map { it.id }.toSet()
                            )
                        }

                        else -> null
                    }
                }
            }
        }
    // Load-watchdog progress (2.1.12), as in the full preview.
    androidx.compose.runtime.SideEffect {
        AudioPlaybackService.instance.streamProgressProvider =
            { fileId -> audioStreamServer.progressFor(fileId) }
    }
    val fileDaoForAudio = koinInject<FileDao>()
    val audioDurationScope = rememberCoroutineScope()
    androidx.compose.runtime.SideEffect {
        AudioPlaybackService.instance.onDurationLearned =
            { fileId, durationMs ->
                audioDurationScope.launch {
                    runCatching {
                        fileDaoForAudio.setDurationIfMissing(
                            fileId, durationMs
                        )
                    }
                }
            }
    }
    val settingsRepository = koinInject<SettingsRepository>()
    val preferences by settingsRepository.preferences.collectAsState(initial = null)
    // F5: synchronous local toggle state; leave/stream-keep
    // decisions read effective, persistence catches up behind.
    val backgroundToggle = rememberBackgroundToggleState(
        preferences?.backgroundPlayback ?: false
    )
    val backgroundPlayback = backgroundToggle.effective
    val latestBackgroundPlayback =
        androidx.compose.runtime.rememberUpdatedState(backgroundPlayback)
    val paneScope = rememberCoroutineScope()
    val onBackgroundToggle: (Boolean) -> Unit = { enabled ->
        backgroundToggle.onToggle(enabled)
        paneScope.launch {
            settingsRepository.update {
                it.copy(backgroundPlayback = enabled)
            }
        }
    }
    val pdfEngine = preferences?.pdfEngine ?: PdfEngine.BUILT_IN
    val urlOpener = LocalUrlOpener.current
    val transferRepository = koinInject<TransferRepository>()
    val scope = rememberCoroutineScope()
    val onDownload: () -> Unit = {
        scope.launch {
            val message = when (transferRepository.enqueueDownload(file.id)) {
                is AppResult.Success -> getString(Res.string.message_download_queued)
                is AppResult.Failure -> getString(DesktopRes.string.directlook_download_failed)
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    // Phase 9 (closing the Phase 8 gap): DirectLook browses archives with
    // the same browser as the full preview instead of the flat listing —
    // an opened entry is extracted and pushed as a synthetic file, and
    // this pane re-renders as that entry's viewer through the same
    // resolver and the session seam below (which keys on the pane's
    // file, exactly as in DesktopPreviewScreen). Back walks out one
    // archive at a time via the chip row above the viewer.
    val storagePaths = koinInject<AppStoragePaths>()
    val extractionQueue = koinInject<ArchiveExtractionQueue>()
    var entryStack by remember(file.id) {
        mutableStateOf<List<DirectLookEntryFrame>>(emptyList())
    }
    val entryFrame = entryStack.lastOrNull()
    val entryFile = entryFrame?.driveFile
    val effectiveFile = entryFile ?: file
    androidx.compose.runtime.SideEffect {
        onSeekPageChange(
            MimeTypes.isAudio(effectiveFile.mimeType) ||
                MimeTypes.isVideo(effectiveFile.mimeType, effectiveFile.name)
        )
    }
    var entryContent by remember(file.id) { mutableStateOf<PreviewContent?>(null) }
    LaunchedEffect(entryFile?.id, retryTick) {
        entryContent = null
        val target = entryFile ?: return@LaunchedEffect
        resolver.resolve(target, DIRECT_LOOK_POLICY).collect { entryContent = it }
    }
    val effectiveContent: PreviewContent =
        if (entryFile == null) content else (entryContent ?: PreviewContent.Loading)
    val effectiveArchivePath = remember(effectiveFile.id, effectiveFile.localPath) {
        val candidate = effectiveFile.localPath?.takeIf { File(it).exists() }
            ?: if (entryFile == null) {
                File(File(storagePaths.cacheDir, "previews"), "${file.id}-${file.name}")
                    .takeIf { it.exists() }?.absolutePath
            } else {
                null
            }
        val isArchive = candidate != null &&
            MimeTypes.documentKindOf(effectiveFile.mimeType, effectiveFile.name) == null &&
            (ArchiveFormats.detectName(effectiveFile.name) != null ||
                MimeTypes.isArchive(effectiveFile.mimeType))
        if (isArchive) candidate else null
    }
    val remoteArchiveFormat = ArchiveFormats.detectName(effectiveFile.name)
    val effectiveDocumentKind =
        MimeTypes.documentKindOf(effectiveFile.mimeType, effectiveFile.name)
    val isRemoteComic = entryFile == null &&
        effectiveFile.localPath?.let { File(it).exists() } != true &&
        effectiveFile.hasRemoteCopy && effectiveFile.remoteFileId != null &&
        (effectiveDocumentKind == DocumentKind.CBZ ||
            effectiveDocumentKind == DocumentKind.CBR ||
            effectiveDocumentKind == DocumentKind.CBT ||
            effectiveDocumentKind == DocumentKind.CB7)
    val isRemoteApk = entryFile == null &&
        effectiveFile.localPath?.let { File(it).exists() } != true &&
        effectiveFile.hasRemoteCopy && effectiveFile.remoteFileId != null &&
        MimeTypes.isApk(effectiveFile.mimeType, effectiveFile.name)
    val isRemoteZip = entryFile == null && effectiveArchivePath == null &&
        effectiveFile.hasRemoteCopy && effectiveFile.remoteFileId != null &&
        effectiveDocumentKind == null &&
        (remoteArchiveFormat != null || MimeTypes.isArchive(effectiveFile.mimeType))
    val filePartDao = koinInject<FilePartDao>()
    var remoteParts by remember(effectiveFile.id) {
        mutableStateOf<List<MediaPart>?>(null)
    }
    LaunchedEffect(isRemoteZip || isRemoteComic || isRemoteApk, effectiveFile.id) {
        if (!isRemoteZip && !isRemoteComic && !isRemoteApk) return@LaunchedEffect
        remoteParts = runCatching {
            filePartDao.partsOf(effectiveFile.id).mapNotNull { part ->
                part.remoteFileId?.let { MediaPart(it, part.plainOffset, part.plainSize) }
            }
        }.getOrDefault(emptyList())
    }
    val remoteSourceFactory: (() -> MediaByteSource)? =
        if ((isRemoteZip || isRemoteComic || isRemoteApk) && remoteParts != null) {
            val parts = remoteParts.orEmpty()
            val remoteFileId = effectiveFile.remoteFileId.orEmpty()
            val encrypted = effectiveFile.isEncrypted
            val sizeBytes = effectiveFile.sizeBytes
            val factory: () -> MediaByteSource = {
                when {
                    parts.isNotEmpty() -> PartedMediaByteSource(
                        telegramClient = audioTelegramClient,
                        streamCrypto = audioStreamCrypto,
                        parts = parts,
                        encrypted = encrypted,
                        contentKey = if (encrypted) {
                            audioWrappedKeys.get(CryptoKeys.CONTENT)
                        } else {
                            null
                        }
                    )
                    encrypted -> PartedMediaByteSource(
                        telegramClient = audioTelegramClient,
                        streamCrypto = audioStreamCrypto,
                        parts = listOf(MediaPart(remoteFileId, 0, sizeBytes)),
                        encrypted = true,
                        contentKey = audioWrappedKeys.get(CryptoKeys.CONTENT)
                    )
                    else -> TelegramMediaByteSource(
                        audioTelegramClient,
                        remoteFileId
                    )
                }
            }
            factory
        } else {
            null
        }
    // Failed archive-shaped -> browser (2.1.12), as in the
    // full preview: the browser lists from local/ranged bytes
    // and names its own failure if it cannot.
    val showArchiveBrowser = (effectiveArchivePath != null &&
        (effectiveContent is PreviewContent.Archive ||
            effectiveContent is PreviewContent.Unsupported ||
            effectiveContent is PreviewContent.Failed)) ||
        (isRemoteZip && remoteParts != null &&
            (effectiveContent is PreviewContent.RequiresDownload ||
                effectiveContent is PreviewContent.Unsupported ||
                effectiveContent is PreviewContent.Failed))
    // Archive states hoisted by the overlay (2.1.12), cached
    // per archive (nested included): Back and file switches
    // return to the same listing/folder/search/selection.
    val archiveState = remember(
        effectiveFile.id, effectiveArchivePath, isRemoteZip, remoteParts
    ) {
        archiveStates[effectiveFile.id] ?: run {
            val tempRoot = File(
                storagePaths.cacheDir,
                "archive-entries/" +
                com.drdisagree.teledrive.desktop.archive.ArchiveIndexDiskCache
                    .cacheDirName(effectiveFile.id)
            )
            when {
                effectiveArchivePath != null -> ArchiveBrowserState(
                    archivePath = effectiveArchivePath,
                    tempRoot = tempRoot,
                    queue = extractionQueue,
                    scope = archiveScope ?: scope,
                    cacheKey = effectiveFile.id + "|" + effectiveFile.sizeBytes
                )
                isRemoteZip && remoteSourceFactory != null ->
                    ArchiveBrowserState(
                        archivePath = effectiveFile.name,
                        tempRoot = tempRoot,
                        queue = extractionQueue,
                        scope = archiveScope ?: scope,
                        cacheKey = effectiveFile.id + "|" +
                            effectiveFile.sizeBytes,
                        remoteSizeBytes = effectiveFile.sizeBytes,
                        remoteFormat = remoteArchiveFormat
                            ?: when (effectiveFile.mimeType) {
                                "application/x-7z-compressed" ->
                                    ArchiveFormat.SEVEN_ZIP
                                "application/vnd.rar",
                                "application/x-rar-compressed" ->
                                    ArchiveFormat.RAR
                                "application/x-tar" -> ArchiveFormat.TAR
                                else -> ArchiveFormat.ZIP
                            },
                        remoteSourceFactory = remoteSourceFactory
                    )
                else -> null
            }
        }.also { created ->
            if (created != null) {
                archiveStates[effectiveFile.id] = created
                // Bound parked readers (see full preview).
                val protectedKeys = entryStack.map { it.ownerKey }
                    .toSet() + effectiveFile.id
                while (archiveStates.size > 4) {
                    val eldest = archiveStates.keys.firstOrNull {
                        it !in protectedKeys
                    } ?: break
                    archiveStates.remove(eldest)?.dispose()
                }
            }
        }
    }
    LaunchedEffect(archiveState, showArchiveBrowser) {
        if (showArchiveBrowser) archiveState?.start()
    }
    // The archive state owning the open entry, by owner key —
    // nested archives each own their entries (2.1.12).
    val entryOwner = entryFrame?.let { archiveStates[it.ownerKey] }

    fun pushEntry(
        entry: ArchiveEntryInfo,
        extracted: File,
        ownerKey: String,
        replaceTop: Boolean = false
    ) {
        val entryName = entry.path.substringAfterLast('/')
        val mime = MimeTypes.fromFileName(entryName)
        val frame = DirectLookEntryFrame(ownerKey, DriveFile(
            id = "archive-entry:$ownerKey:${entry.path}",
            folderId = null,
            name = entryName,
            sizeBytes = entry.sizeBytes,
            mimeType = mime,
            category = FileCategory.fromMimeType(mime),
            localPath = extracted.absolutePath,
            contentHash = null,
            chatId = null,
            messageId = null,
            remoteFileId = null,
            remoteUniqueId = null,
            backupState = BackupState.NONE,
            isHidden = false,
            isArchived = false,
            isFavorite = false,
            isEncrypted = false,
            width = null,
            height = null,
            durationMs = null,
            trashedAt = null,
            createdAt = 0,
            modifiedAt = entry.modifiedAtMillis ?: 0,
            addedAt = 0
        ))
        entryStack = if (replaceTop && entryStack.isNotEmpty()) {
            entryStack.dropLast(1) + frame
        } else {
            entryStack + frame
        }
    }

    fun switchEntry(target: ArchiveEntryInfo?) {
        val owner = entryOwner ?: return
        val frame = entryFrame ?: return
        if (target == null || target.path == owner.openedEntryPath) return
        owner.openEntry(target) { extracted ->
            pushEntry(target, extracted, frame.ownerKey, replaceTop = true)
        }
    }


    // Spec §0.7 resource handover, same discipline as the full preview
    // destination: heavy content lives only while this pane owns the
    // shell's one viewer session, and acquiring the session first
    // completes the previous viewer's release. Closing the overlay
    // disposes the pane, which closes the session — the decoder and
    // the stream are fully released on close, never left running
    // behind the file list.
    val sessionManager = koinInject<ViewerSessionManager>()
    val streamServer = koinInject<MediaStreamServer>()
    // The effective content decides: an archive entry's viewer owns
    // the session while it is open, not the archive browser.
    val kind = effectiveContent.viewerKind()
    var session by remember(file.id) { mutableStateOf<ViewerSession?>(null) }
    LaunchedEffect(effectiveFile.id, kind) {
        if (kind == null) {
            sessionManager.releaseCurrent()
            session = null
        } else {
            val acquired = sessionManager.acquire(kind, effectiveFile.id)
            if (kind == ViewerKind.VIDEO || kind == ViewerKind.AUDIO) {
                // No suspension between acquire and this registration, so
                // the release step cannot be missed. Background audio
                // playback is the one exception, as in the full preview:
                // a song the audio service is playing keeps its stream.
                // Decide at RELEASE time from the latest
                // synchronous toggle value (F5), not the
                // acquire-time capture.
                val releaseKind = kind
                val releaseFileId = file.id
                val releaseEffectiveId = effectiveFile.id
                acquired.onRelease {
                    val keepAudioStream =
                        releaseKind == ViewerKind.AUDIO &&
                            latestBackgroundPlayback.value &&
                            AudioPlaybackService.instance
                                .isPlayingFile(releaseFileId)
                    val keepVideoStream =
                        releaseKind == ViewerKind.VIDEO &&
                            latestBackgroundPlayback.value
                    if (!keepAudioStream && !keepVideoStream) {
                        // Token-guarded (2.1.12), as in the
                        // full preview.
                        streamServer.shutdownStream(
                            releaseEffectiveId,
                            streamTokens[releaseEffectiveId]
                        )
                    }
                }
            }
            session = acquired
        }
    }
    DisposableEffect(file.id, session) {
        val held = session
        onDispose { held?.close() }
    }
    val activeSession by sessionManager.active.collectAsState()
    // DirectLook has no keep-prior viewer, so heavy content
    // always requires this pane's session to be the active one
    // (2.1.12) — media and document/image alike.
    val heavyReady = kind == null || (session != null && activeSession === session)

    Column(
        modifier = Modifier.fillMaxSize().onKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown ||
                event.key != Key.Escape
            ) {
                false
            } else {
                when (archiveEscapeAction(
                    entryOpen = entryFile != null,
                    query = if (showArchiveBrowser) {
                        archiveState?.query.orEmpty()
                    } else {
                        ""
                    },
                    currentFolder = if (showArchiveBrowser) {
                        archiveState?.currentFolder.orEmpty()
                    } else {
                        ""
                    },
                    openingEntry = (entryOwner ?: archiveState)
                        ?.openingEntry != null
                )) {
                    ArchiveEscapeAction.CANCEL_OPENING -> {
                        (entryOwner ?: archiveState)?.cancelOpeningEntry()
                        true
                    }
                    ArchiveEscapeAction.CLOSE_ENTRY -> {
                        entryStack = entryStack.dropLast(1)
                        true
                    }
                    ArchiveEscapeAction.CLEAR_SEARCH -> {
                        archiveState?.updateQuery("")
                        true
                    }
                    ArchiveEscapeAction.UP_FOLDER -> {
                        archiveState?.goUpFolder()
                        true
                    }
                    ArchiveEscapeAction.EXIT_ARCHIVE -> false
                }
            }
        }
    ) {
        if (entryFile != null) {
            // Viewing an entry from inside an archive: the way back sits
            // in its own row above the viewer, never over it (the full
            // preview's chip, same rule).
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
            ) {
                ArchiveEntryBackChip(
                    archiveName = file.name,
                    onBack = {
                        entryOwner?.cancelOpeningEntry()
                        entryStack = entryStack.dropLast(1)
                    }
                )
                // Entry buttons for every entry kind (2.1.12),
                // as in the full preview header: download and
                // copy act on the entry itself.
                val entrySharer = LocalFileSharer.current
                TooltipIconButton(
                    tooltip = "Download entry",
                    onClick = {
                        val owner = entryOwner
                        val path = owner?.openedEntryPath
                        if (owner != null && path != null) {
                            owner.extract(
                                listOf(path),
                                File(
                                    System.getProperty("user.home"),
                                    "Downloads"
                                ),
                                file.name
                            )
                        }
                    }
                ) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = "Download entry"
                    )
                }
                TooltipIconButton(
                    tooltip = "Copy entry file",
                    onClick = {
                        val owner = entryOwner
                        val entryInfo = owner?.openedSiblings
                            ?.firstOrNull {
                                it.path == owner.openedEntryPath
                            } ?: owner?.lastOpenEntry?.takeIf {
                                it.path == owner.openedEntryPath
                            }
                        if (owner != null && entryInfo != null) {
                            owner.entryFileForSharing(entryInfo) { shared ->
                                entrySharer.share(
                                    listOf(shared.absolutePath),
                                    MimeTypes.fromFileName(shared.name),
                                    shared.name
                                )
                            }
                        }
                    }
                ) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = "Copy entry file"
                    )
                }
                val progressOwner = entryOwner
                progressOwner?.openProgress?.let { progress ->
                    Text(
                        text = com.drdisagree.teledrive.desktop.ui
                            .archiveOpenProgressText(progress) {
                                com.drdisagree.teledrive.presentation
                                    .common.Formatters.bytes(it)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style
                            .TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    TextButton(
                        onClick = { progressOwner.cancelOpeningEntry() }
                    ) { Text("Cancel") }
                }
                val owner = entryOwner
                val siblingCount = owner?.openedSiblings?.size ?: 0
                val siblingIndex = owner?.openedSiblingIndex() ?: -1
                if (owner != null && siblingCount > 1) {
                    TooltipIconButton(
                        tooltip = "First entry",
                        onClick = { switchEntry(owner.firstSiblingEntry()) },
                        enabled = siblingIndex > 0
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "First entry"
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = null,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    TooltipIconButton(
                        tooltip = "Previous entry",
                        onClick = { switchEntry(owner.siblingEntry(-1)) },
                        enabled = siblingIndex > 0
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous entry"
                        )
                    }
                    Text(
                        text = "${siblingIndex + 1} / $siblingCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TooltipIconButton(
                        tooltip = "Next entry",
                        onClick = { switchEntry(owner.siblingEntry(1)) },
                        enabled = siblingIndex in 0 until siblingCount - 1
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next entry"
                        )
                    }
                    TooltipIconButton(
                        tooltip = "Last entry",
                        onClick = { switchEntry(owner.lastSiblingEntry()) },
                        enabled = siblingIndex in 0 until siblingCount - 1
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Last entry"
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .wheelZoom(
                    imageContent = effectiveContent is PreviewContent.Image,
                    onWheelZoom = onWheelZoom
                )
        ) {
            if (!heavyReady) {
                Box(modifier = Modifier.fillMaxSize())
            } else if (showArchiveBrowser && archiveState != null) {
                // The archive as a virtual folder; opening an entry pushes
                // it onto the entry stack and this pane re-renders as that
                // entry's viewer. The flat listing below remains only as
                // the fallback for an archive whose bytes are not local.
                ArchiveBrowserPane(
                    archiveName = effectiveFile.name,
                    state = archiveState,
                    queue = extractionQueue,
                    onOpenEntryFile = { entry, extracted ->
                        pushEntry(entry, extracted, effectiveFile.id)
                    },
                    modifier = Modifier.fillMaxSize(),
                    onExitArchive = {
                        if (entryStack.isNotEmpty()) {
                            entryStack = entryStack.dropLast(1)
                        } else {
                            onClose()
                        }
                    }
                )
            } else when (val current = effectiveContent) {
            is PreviewContent.Loading -> LoadingState()

            is PreviewContent.DownloadProgress -> Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(Res.string.preview_preparing, effectiveFile.name),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 20.dp)
                )
                if (current.total > 0 && !current.finishing) {
                    LinearProgressIndicator(
                        progress = (current.transferred.toFloat() / current.total)
                            .coerceIn(0f, 1f),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                // True counts and a named stage, never a percent
                // pinned at 99 while work remains.
                Text(
                    text = (if (current.finishing) "Fetched " else "Fetching… ") +
                        stringResource(
                            Res.string.preview_progress_bytes,
                            Formatters.bytes(current.transferred),
                            Formatters.bytes(current.total)
                        ) + if (current.finishing) " · finishing…" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            is PreviewContent.Image -> DirectLookImage(
                model = current.model,
                fileName = effectiveFile.name,
                zoomFactor = zoomFactor
            )

            is PreviewContent.LocalMedia -> if (true) { // native load happens off-thread in the player wrapper
                TrackLanguagePlayer(
                    mrl = current.path,
                    isAudio = current.isAudio,
                    title = effectiveFile.name,
                    fileId = effectiveFile.id,
                    queueItems = if (current.isAudio && entryFile == null) {
                        audioQueueItems
                    } else {
                        emptyList()
                    },
                    startIndex = audioStartIndex,
                    mrlResolver = if (current.isAudio && entryFile == null) audioResolver else null,
                    videoPlaylist = if (!current.isAudio && entryFile == null &&
                        current.path in localVideoPaths) {
                        localVideoPaths
                    } else {
                        emptyList()
                    },
                    videoStartIndex = if (!current.isAudio) {
                        localVideoPaths.indexOf(current.path).coerceAtLeast(0)
                    } else {
                        0
                    },
                    backgroundPlayback = backgroundPlayback,
                    onBackgroundPlaybackChange = onBackgroundToggle
                )
            } else {
                OpenExternallyState(
                    icon = if (current.isAudio) Icons.Filled.Audiotrack else Icons.Filled.Movie,
                    file = effectiveFile,
                    path = current.path,
                    snackbarHostState = snackbarHostState
                )
            }

            is PreviewContent.StreamedMedia -> if (true) { // native load happens off-thread in the player wrapper
                TrackLanguageStreamPlayer(
                    file = effectiveFile,
                    content = current,
                    streamTokens = streamTokens,
                    queueItems = if (current.isAudio && entryFile == null) {
                        audioQueueItems
                    } else {
                        emptyList()
                    },
                    startIndex = audioStartIndex,
                    mrlResolver = if (current.isAudio) audioResolver else null,
                    backgroundPlayback = backgroundPlayback,
                    onBackgroundPlaybackChange = onBackgroundToggle
                )
            } else {
                StreamState(
                    file = effectiveFile,
                    content = current,
                    onDownload = onDownload,
                    snackbarHostState = snackbarHostState
                )
            }

            // PDF renders in-app with the same document viewer as the full
            // preview. The annotated-copy upload is hidden here
            // (showSaveAnnotatedCopy = false): the overlay cannot import a
            // catalogue file with its current injections, and the full
            // viewer — which can — is one open-full away. With the system
            // PDF engine chosen (Part 11.2), the open-externally state
            // takes its place, as in the full preview.
            is PreviewContent.Pdf -> if (pdfEngine == PdfEngine.SYSTEM) {
                OpenExternallyState(
                    icon = Icons.Filled.PictureAsPdf,
                    file = effectiveFile,
                    path = current.path,
                    snackbarHostState = snackbarHostState
                )
            } else {
                PdfViewer(
                    file = effectiveFile,
                    path = current.path,
                    showSaveAnnotatedCopy = false,
                    modifier = Modifier.fillMaxSize()
                )
            }

            is PreviewContent.Document -> when (current.kind) {
                DocumentKind.EPUB, DocumentKind.FB2 -> BookViewer(
                    file = effectiveFile,
                    path = current.path,
                    kind = current.kind,
                    modifier = Modifier.fillMaxSize()
                )

                DocumentKind.CBZ, DocumentKind.CBR, DocumentKind.CBT, DocumentKind.CB7 -> ComicViewer(
                    file = effectiveFile,
                    path = current.path,
                    modifier = Modifier.fillMaxSize()
                )

                else -> DocumentUnavailableState(
                    file = effectiveFile,
                    path = current.path,
                    kind = current.kind,
                    snackbarHostState = snackbarHostState,
                    modifier = Modifier.fillMaxSize()
                )
            }

            is PreviewContent.HtmlDocument -> HtmlViewer(
                file = effectiveFile,
                path = current.path,
                textScale = zoomFactor,
                onTextScaleChange = {},
                onOpenUrl = { url -> urlOpener.open(url) },
                modifier = Modifier.fillMaxSize(),
                // Snackbar is an in-window popup: stand the
                // heavyweight HTML surface down while it is up.
                overlayOpen =
                    snackbarHostState.currentSnackbarData != null,
                switchKeysLocal = true,
                onSwitchFile = { direction ->
                    val owner = entryOwner
                    if (entryStack.isNotEmpty() && owner != null) {
                        switchEntry(owner.siblingEntry(direction))
                    } else {
                        onSwitchFile(direction)
                    }
                },
                onEscape = {
                    if (entryStack.isNotEmpty()) {
                        entryStack = entryStack.dropLast(1)
                    } else {
                        onClose()
                    }
                }
            )

            // HTML renders in the browser engine here too, exactly
            // as in the full preview — every surface, same behaviour.
            // A flattened copy with the file on this PC still goes
            // to the engine; only a file that is not local yet falls
            // through to the named text view below.
            is PreviewContent.PlainText -> {
                val isHtml = effectiveFile.mimeType == "text/html" ||
                    effectiveFile.name.endsWith(".html", ignoreCase = true) ||
                    effectiveFile.name.endsWith(".htm", ignoreCase = true)
                val localHtmlPath = if (isHtml) {
                    effectiveFile.localPath?.takeIf { File(it).exists() }
                } else {
                    null
                }
                if (localHtmlPath != null) {
                    HtmlViewer(
                        file = effectiveFile,
                        path = localHtmlPath,
                        textScale = zoomFactor,
                        onTextScaleChange = {},
                        onOpenUrl = { url -> urlOpener.open(url) },
                        modifier = Modifier.fillMaxSize(),
                        overlayOpen =
                            snackbarHostState.currentSnackbarData != null,
                        switchKeysLocal = true,
                        onSwitchFile = { direction ->
                            val owner = entryOwner
                            if (entryStack.isNotEmpty() && owner != null) {
                                switchEntry(owner.siblingEntry(direction))
                            } else {
                                onSwitchFile(direction)
                            }
                        },
                        onEscape = {
                            if (entryStack.isNotEmpty()) {
                                entryStack = entryStack.dropLast(1)
                            } else {
                                onClose()
                            }
                        }
                    )
                } else if (MimeTypes.isMarkdown(effectiveFile.mimeType)) {
                    com.drdisagree.teledrive.desktop.documents.MarkdownViewer(
                        text = current.text,
                        onOpenUrl = { url -> urlOpener.open(url) },
                        fileKey = effectiveFile.id,
                        modifier = Modifier.fillMaxSize()
                    )
                } else SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp)
                ) {
                    if (isHtml) {
                        Text(
                            text = "Showing text only — the page file is not on " +
                                "this PC yet, so its styling and scripts cannot " +
                                "run. Download it to see the page as designed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                    }
                    run {
                        LinkedText(
                            text = current.text,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            linkColor = MaterialTheme.colorScheme.primary,
                            onOpenUrl = { url -> urlOpener.open(url) }
                        )
                    }
                    if (current.truncated) {
                        Text(
                            text = stringResource(Res.string.preview_truncated_download_view),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                }
            }

            is PreviewContent.Archive -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp)
            ) {
                items(current.entries) { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (entry.isDirectory) {
                            Icon(
                                imageVector = Icons.Filled.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = com.drdisagree.teledrive
                                    .presentation.components
                                    .FolderIconColor
                            )
                        } else {
                            val mime = com.drdisagree.teledrive
                                .core.files.MimeTypes
                                .fromFileName(entry.name)
                            com.drdisagree.teledrive.presentation
                                .components.FileTypeIcon(
                                    name = entry.name,
                                    mimeType = mime,
                                    category = com.drdisagree.teledrive
                                        .domain.model.FileCategory
                                        .fromMimeType(mime),
                                    tileDp = 44f
                                )
                        }
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!entry.isDirectory) {
                            Text(
                                text = Formatters.bytes(entry.sizeBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is PreviewContent.Apk -> ApkPreview(
                content = current,
                fallbackName = effectiveFile.name
            )

            is PreviewContent.RequiresDownload -> when {
                isRemoteApk && remoteSourceFactory != null ->
                    ApkRemotePreview(
                        file = effectiveFile,
                        sourceFactory = remoteSourceFactory,
                        modifier = Modifier.fillMaxSize()
                    )
                isRemoteComic && remoteSourceFactory != null -> ComicViewer(
                    file = effectiveFile,
                    path = "",
                    modifier = Modifier.fillMaxSize(),
                    remoteSourceFactory = remoteSourceFactory,
                    remoteFormat = when (effectiveDocumentKind) {
                        DocumentKind.CBR -> ArchiveFormat.RAR
                        DocumentKind.CBT -> ArchiveFormat.TAR
                        DocumentKind.CB7 -> ArchiveFormat.SEVEN_ZIP
                        else -> ArchiveFormat.ZIP
                    }
                )
                else -> DownloadState(
                    sizeBytes = current.sizeBytes,
                    onDownload = onDownload
                )
            }

            is PreviewContent.Unsupported -> EmptyState(
                icon = Icons.Outlined.Description,
                title = stringResource(Res.string.preview_no_preview),
                description = stringResource(current.reasonRes),
                // Entry download extracts the entry itself
                // (2.1.12); otherwise the file download door.
                actionLabel = if (entryFile != null ||
                    !effectiveFile.hasLocalCopy
                ) {
                    stringResource(Res.string.common_download)
                } else {
                    null
                },
                onAction = when {
                    entryFile != null && entryOwner != null -> ({
                        val path = entryOwner?.openedEntryPath
                        if (path != null) {
                            entryOwner?.extract(
                                listOf(path),
                                File(
                                    System.getProperty("user.home"),
                                    "Downloads"
                                ),
                                file.name
                            )
                        }
                    })
                    !effectiveFile.hasLocalCopy -> onDownload
                    else -> null
                }
            )

            is PreviewContent.Failed -> ErrorState(
                message = stringResource(current.messageRes),
                onRetry = { retryTick++ }
            )
            }
        }
    }
}

/** One open archive entry: its synthetic file + owning archive key. */
private data class DirectLookEntryFrame(
    val ownerKey: String,
    val driveFile: DriveFile
)

@Composable
private fun DirectLookImage(model: Any, fileName: String, zoomFactor: Float) {
    var undecodable by remember(model) { mutableStateOf(false) }
    var pan by remember(model) { mutableStateOf(Offset.Zero) }
    if (undecodable) {
        EmptyState(
            icon = Icons.Filled.BrokenImage,
            title = stringResource(Res.string.preview_image_undecodable)
        )
        return
    }
    // Same full-resolution rule as the image viewer: the decode bound
    // follows the wheel zoom (only rises), so zooming sharpens instead
    // of stretching the fit-size bitmap.
    // GIFs animate here too, same frame source as the full viewer.
    val isGif = remember(model, fileName) {
        GifFrameSource.looksLikeGif("", fileName, model)
    }
    var gifBitmap by remember(model) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(model, isGif) {
        if (!isGif) return@LaunchedEffect
        withContext(Dispatchers.Default) {
            val source = GifFrameSource.forModel(model)
                ?: return@withContext
            try {
                while (isActive) {
                    var frame = source.nextFrame()
                    if (frame == null) {
                        if (source.knownFrameCount <= 1) break
                        source.reset()
                        frame = source.nextFrame() ?: break
                    }
                    gifBitmap = frame.image.toComposeImageBitmap()
                    delay(frame.delayMs)
                }
            } finally {
                source.close()
            }
        }
    }
    val context = LocalPlatformContext.current
    var decodeBound by remember(model) { mutableIntStateOf(0) }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wanted = ImageDecodePlan.boundFor(
            viewportLongEdge = maxOf(constraints.maxWidth, constraints.maxHeight),
            zoomPercent = (zoomFactor * 100).toInt(),
            naturalWidth = null,
            naturalHeight = null
        )
        LaunchedEffect(wanted) {
            if (wanted > decodeBound) decodeBound = wanted
        }
        val request = remember(model, decodeBound) {
            ImageRequest.Builder(context)
                .data(model)
                .size(decodeBound.coerceAtLeast(1024), decodeBound.coerceAtLeast(1024))
                .diskCachePolicy(CachePolicy.DISABLED)
                .memoryCachePolicy(
                    if (decodeBound <= 2048) CachePolicy.ENABLED
                    else CachePolicy.DISABLED
                )
                .build()
        }
    val animated = gifBitmap
    if (animated != null) {
        Image(
            bitmap = animated,
            contentDescription = fileName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomFactor
                    scaleY = zoomFactor
                    translationX = pan.x
                    translationY = pan.y
                }
                .pointerInput(model) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        pan += dragAmount
                    }
                }
        )
    } else AsyncImage(
        model = request,
        contentDescription = fileName,
        contentScale = ContentScale.Fit,
        onState = { state ->
            if (state is AsyncImagePainter.State.Error) undecodable = true
        },
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = zoomFactor
                scaleY = zoomFactor
                translationX = pan.x
                translationY = pan.y
            }
            .pointerInput(model) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    pan += dragAmount
                }
            }
    )
    }
}

/** Saved track-language preferences, shared by the local and streamed player forms. */
@Composable
private fun rememberTrackLanguages(): TrackLanguages {
    val settingsRepository = koinInject<SettingsRepository>()
    val scope = rememberCoroutineScope()
    val audio by remember {
        settingsRepository.preferences.map { it.preferredAudioLanguage }
    }.collectAsState("")
    val subtitle by remember {
        settingsRepository.preferences.map { it.preferredSubtitleLanguage }
    }.collectAsState("")
    return TrackLanguages(
        audio = audio,
        subtitle = subtitle,
        onAudio = { language ->
            scope.launch {
                settingsRepository.update { it.copy(preferredAudioLanguage = language) }
            }
        },
        onSubtitle = { language ->
            scope.launch {
                settingsRepository.update { it.copy(preferredSubtitleLanguage = language) }
            }
        }
    )
}

private class TrackLanguages(
    val audio: String,
    val subtitle: String,
    val onAudio: (String) -> Unit,
    val onSubtitle: (String) -> Unit
)

@Composable
private fun TrackLanguagePlayer(
    mrl: String,
    isAudio: Boolean,
    title: String = "",
    fileId: String = "",
    queueItems: List<AudioQueueItem> = emptyList(),
    startIndex: Int = 0,
    mrlResolver: (suspend (fileId: String, preload: Boolean, forceFresh: Boolean) -> String?)? = null,
    videoPlaylist: List<String> = emptyList(),
    videoStartIndex: Int = 0,
    backgroundPlayback: Boolean = false,
    onBackgroundPlaybackChange: (Boolean) -> Unit = {}
) {
    val languages = rememberTrackLanguages()
    DesktopMediaPlayer(
        mrl = mrl,
        isAudio = isAudio,
        backgroundPlayback = backgroundPlayback,
        onBackgroundPlaybackChange = onBackgroundPlaybackChange,
        title = title,
        preferredAudioLanguage = languages.audio,
        preferredSubtitleLanguage = languages.subtitle,
        onPreferredAudioLanguage = languages.onAudio,
        onPreferredSubtitleLanguage = languages.onSubtitle,
        onControlsVisibilityChange = {},
        fileId = fileId,
        queueItems = queueItems,
        startIndex = startIndex,
        mrlResolver = mrlResolver,
        videoPlaylist = videoPlaylist,
        videoStartIndex = videoStartIndex
    )
}

@Composable
private fun TrackLanguageStreamPlayer(
    file: DriveFile,
    content: PreviewContent.StreamedMedia,
    streamTokens: MutableMap<String, String?>? = null,
    queueItems: List<AudioQueueItem> = emptyList(),
    startIndex: Int = 0,
    mrlResolver: (suspend (fileId: String, preload: Boolean, forceFresh: Boolean) -> String?)? = null,
    backgroundPlayback: Boolean = false,
    onBackgroundPlaybackChange: (Boolean) -> Unit = {}
) {
    val languages = rememberTrackLanguages()
    InlineStreamPlayer(
        backgroundPlayback = backgroundPlayback,
        onBackgroundPlaybackChange = onBackgroundPlaybackChange,
        file = file,
        content = content,
        streamTokens = streamTokens,
        preferredAudioLanguage = languages.audio,
        preferredSubtitleLanguage = languages.subtitle,
        onPreferredAudioLanguage = languages.onAudio,
        onPreferredSubtitleLanguage = languages.onSubtitle,
        onControlsVisibilityChange = {},
        queueItems = queueItems,
        startIndex = startIndex,
        mrlResolver = mrlResolver
    )
}

/**
 * Wheel zoom (spec Part 4): plain wheel zooms images; Ctrl+wheel zooms
 * every content type (the text scale / image transform). Wheel events
 * the zoom does not claim are left unconsumed, so scrollable content
 * still scrolls.
 */
private fun Modifier.wheelZoom(
    imageContent: Boolean,
    onWheelZoom: (Float) -> Unit
): Modifier = pointerInput(imageContent) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            if (event.type != PointerEventType.Scroll) continue
            val change = event.changes.firstOrNull() ?: continue
            val ctrl = event.keyboardModifiers.isCtrlPressed
            if (imageContent || ctrl) {
                change.consume()
                onWheelZoom(if (change.scrollDelta.y < 0) 1f else -1f)
            }
        }
    }
}

private fun KeyEvent.toDirectLookEvent(): DirectLookKeyEvent = DirectLookKeyEvent(
    key = when (key) {
        Key.Spacebar -> DirectLookKey.SPACE
        Key.Escape -> DirectLookKey.ESCAPE
        Key.DirectionLeft -> DirectLookKey.LEFT
        Key.DirectionRight -> DirectLookKey.RIGHT
        Key.W -> DirectLookKey.W
        Key.E -> DirectLookKey.E
        Key.Enter, Key.NumPadEnter -> DirectLookKey.ENTER
        Key.Equals -> DirectLookKey.EQUALS
        Key.Minus -> DirectLookKey.MINUS
        Key.Zero -> DirectLookKey.ZERO
        else -> DirectLookKey.OTHER
    },
    ctrl = isCtrlPressed,
    shift = isShiftPressed,
    alt = isAltPressed,
    meta = isMetaPressed
)
