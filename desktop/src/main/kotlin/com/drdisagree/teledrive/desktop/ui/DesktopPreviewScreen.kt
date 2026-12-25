package com.drdisagree.teledrive.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.FilePartDao
import com.drdisagree.teledrive.core.media.PartedMediaByteSource
import com.drdisagree.teledrive.core.media.TelegramMediaByteSource
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.files.DocumentKind
import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import com.drdisagree.teledrive.desktop.archive.ArchiveExtractionQueue
import com.drdisagree.teledrive.desktop.archive.ArchiveFormats
import com.drdisagree.teledrive.desktop.documents.BookViewer
import com.drdisagree.teledrive.desktop.documents.ComicViewer
import com.drdisagree.teledrive.desktop.documents.DocumentUnavailableState
import com.drdisagree.teledrive.desktop.documents.PdfViewer
import com.drdisagree.teledrive.desktop.documents.books.BookBlock
import com.drdisagree.teledrive.desktop.documents.books.HtmlTextParser
import com.drdisagree.teledrive.desktop.media.ExternalMediaPlayer
import com.drdisagree.teledrive.desktop.media.MediaStreamServer
import com.drdisagree.teledrive.desktop.media.player.AudioFaceIdentity
import com.drdisagree.teledrive.desktop.media.player.AudioFaceLayout
import com.drdisagree.teledrive.desktop.media.player.AudioPlayerTokens
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.media.player.DesktopMediaPlayer
import com.drdisagree.teledrive.desktop.media.player.PlayerQueueItem
import com.drdisagree.teledrive.desktop.media.player.neighbourVideoIds
import com.drdisagree.teledrive.desktop.media.player.previewHeaderCountParts
import com.drdisagree.teledrive.desktop.media.player.previewHeaderPosition
import com.drdisagree.teledrive.desktop.media.player.previewSideArrowsVisible
import com.drdisagree.teledrive.desktop.ui.image.FolderImageScope
import com.drdisagree.teledrive.desktop.ui.image.ImageViewer
import com.drdisagree.teledrive.desktop.ui.image.SlideshowState
import com.drdisagree.teledrive.desktop.viewer.ViewerKind
import com.drdisagree.teledrive.desktop.viewer.ViewerSession
import com.drdisagree.teledrive.desktop.viewer.ViewerSessionManager
import com.drdisagree.teledrive.desktop.media.player.VlcPlayback
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback
import com.drdisagree.teledrive.desktop.resources.pdf_copy_upload_failed
import com.drdisagree.teledrive.desktop.resources.pdf_copy_upload_queued
import com.drdisagree.teledrive.desktop.resources.preview_open_externally
import com.drdisagree.teledrive.desktop.resources.preview_open_with
import com.drdisagree.teledrive.desktop.resources.preview_open_failed
import com.drdisagree.teledrive.desktop.resources.preview_stream
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.PdfEngine
import com.drdisagree.teledrive.domain.model.PreviewBackgroundMode
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.MarkdownText
import com.drdisagree.teledrive.presentation.common.load
import com.drdisagree.teledrive.presentation.common.rememberFolderLocation
import com.drdisagree.teledrive.presentation.components.CompactMenuItem
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.TooltipAnchor
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.ErrorState
import com.drdisagree.teledrive.presentation.components.FileInfoSheet
import com.drdisagree.teledrive.presentation.components.LoadingState
import com.drdisagree.teledrive.presentation.components.RenameDialog
import com.drdisagree.teledrive.presentation.files.FolderPickerHost
import com.drdisagree.teledrive.presentation.platform.LocalFileRevealer
import com.drdisagree.teledrive.presentation.platform.LocalUrlOpener
import com.drdisagree.teledrive.presentation.preview.PreviewContent
import com.drdisagree.teledrive.presentation.preview.ApkPreview
import com.drdisagree.teledrive.presentation.preview.PreviewContentResolver
import com.drdisagree.teledrive.presentation.preview.PreviewViewModel
import com.drdisagree.teledrive.presentation.preview.PreviewFetchPolicy
import com.drdisagree.teledrive.presentation.preview.isResolveOnlyVideoWarmable
import com.drdisagree.teledrive.desktop.documents.HtmlViewer
import com.drdisagree.teledrive.desktop.media.player.BackgroundPlayback
import com.drdisagree.teledrive.desktop.media.player.viewerClaimBelongsTo
import com.drdisagree.teledrive.desktop.media.player.viewerClaimTargetId
import com.drdisagree.teledrive.desktop.media.player.audio.AudioSwitchOutcome
import com.drdisagree.teledrive.desktop.window.PreviewArrowAction
import com.drdisagree.teledrive.desktop.window.PreviewSwitchKeys
import com.drdisagree.teledrive.desktop.window.previewArrowAction
import com.drdisagree.teledrive.desktop.window.SwitchKeyOutcome
import com.drdisagree.teledrive.desktop.window.switchKeyConsumed
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_content_description_available_offline
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.common_download_again
import com.drdisagree.teledrive.resources.common_free_space
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.common_rename_file
import com.drdisagree.teledrive.resources.common_share
import com.drdisagree.teledrive.resources.files_share_copied
import com.drdisagree.teledrive.resources.common_upload
import com.drdisagree.teledrive.resources.files_copy_here
import com.drdisagree.teledrive.core.telegram.TelegramMessageLink
import com.drdisagree.teledrive.resources.files_copy_files
import com.drdisagree.teledrive.resources.files_copy_files_none
import com.drdisagree.teledrive.resources.files_copy_link
import com.drdisagree.teledrive.resources.files_share_copied_count
import com.drdisagree.teledrive.resources.preview_share_chooser_title
import com.drdisagree.teledrive.resources.files_copy_to
import com.drdisagree.teledrive.resources.files_link_copied
import com.drdisagree.teledrive.resources.files_link_unavailable
import com.drdisagree.teledrive.resources.files_hide
import com.drdisagree.teledrive.resources.files_move_here
import com.drdisagree.teledrive.resources.files_move_to
import com.drdisagree.teledrive.resources.note_edit_action
import com.drdisagree.teledrive.resources.files_show_in_file_manager
import com.drdisagree.teledrive.resources.files_unhide
import com.drdisagree.teledrive.resources.preview_add_favorites
import com.drdisagree.teledrive.resources.preview_archive
import com.drdisagree.teledrive.resources.preview_confirm_trash_file_message
import com.drdisagree.teledrive.resources.preview_download_view
import com.drdisagree.teledrive.resources.preview_file_info
import com.drdisagree.teledrive.resources.preview_move_to_trash
import com.drdisagree.teledrive.resources.preview_next
import com.drdisagree.teledrive.resources.preview_no_preview
import com.drdisagree.teledrive.resources.preview_preparing
import com.drdisagree.teledrive.resources.preview_previous
import com.drdisagree.teledrive.resources.preview_progress_bytes
import com.drdisagree.teledrive.resources.preview_remove_favorites
import com.drdisagree.teledrive.resources.preview_requires_download
import com.drdisagree.teledrive.resources.preview_truncated_download_view
import com.drdisagree.teledrive.resources.preview_unarchive
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import java.awt.Desktop
import java.io.File
import kotlinx.coroutines.delay
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes
import com.drdisagree.teledrive.desktop.resources.archive_first_entry
import com.drdisagree.teledrive.desktop.resources.archive_previous_entry
import com.drdisagree.teledrive.desktop.resources.archive_entry_position
import com.drdisagree.teledrive.desktop.resources.archive_next_entry
import com.drdisagree.teledrive.desktop.resources.archive_last_entry
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

/**
 * Media never plays in the window; anything the shared resolver cannot render inline opens in the
 * system viewer.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DesktopPreviewScreen(
    onBack: () -> Unit,
    onEditNote: (String, String) -> Unit = { _, _ -> },
    viewModel: PreviewViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val targetCategory by viewModel.targetCategory.collectAsState()
    LaunchedEffect(state.closed) { if (state.closed) onBack() }

    // Leaving the preview ends every stream's data (2.1.2 verdict:
    // "it is still using data, which it shouldn't") — including
    // prefetched neighbours. Background playback is the one chosen
    // exception: its parked player keeps its stream by design.
    val exitStreamServer = koinInject<MediaStreamServer>()
    val exitBackgroundPlayback by viewModel.backgroundPlayback.collectAsState()
    val latestExitBackgroundPlayback =
        androidx.compose.runtime.rememberUpdatedState(exitBackgroundPlayback)
    DisposableEffect(Unit) {
        onDispose {
            if (!latestExitBackgroundPlayback.value) {
                exitStreamServer.shutdownActive()
            }
        }
    }

    var index by remember(state.ready) { mutableStateOf(state.initialIndex) }
    val file = state.files.getOrNull(index.coerceIn(0, (state.files.size - 1).coerceAtLeast(0)))

    // 2.1.19 video-switch fix: claim the file this viewer shows —
    // route target before the queue is ready, switch target the
    // moment the index moves — in this same composition pass,
    // ahead of the old player's disposal. The switched-away
    // player is then superseded and releases instead of parking
    // into the mini bar over the resolving target, and the mini
    // stays hidden while any viewer claim stands (re-expand
    // included). See BackgroundPlayback.viewerClaim.
    //
    // 2.1.22 HIGH-1 (Android H6 mirror): claim ONLY audio/video
    // targets (or the parked playback being expanded). Opening
    // a photo/PDF/text/archive over a parked video must keep
    // the mini bar and its return pill composed as the way
    // back, not hide both while playback continues. While an
    // archive entry is open the pane claims the entry id under
    // the same gate, and this screen claim must not fight it:
    // an archive target claims nothing here, and only a target
    // move releases a claim belonging to the previous target.
    var claimedFileId by remember { mutableStateOf<String?>(null) }
    val latestClaimedFileId =
        androidx.compose.runtime.rememberUpdatedState(claimedFileId)
    val claimTargetId = file?.id ?: viewModel.routeFileId
    val latestClaimTargetId =
        androidx.compose.runtime.rememberUpdatedState(claimTargetId)
    val claimCategory = file?.category ?: targetCategory
    val claimMimeType = file?.mimeType
    var lastScreenClaimTarget by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.SideEffect {
        // Read the parked id here, not by collecting its flow:
        // the parked state polls position twice a second and
        // must not recompose the whole preview with it. Entry,
        // switch and category arrival all recompose this screen,
        // so the read is current at every claim decision.
        val desiredClaim = viewerClaimTargetId(
            targetId = claimTargetId,
            category = claimCategory,
            mimeType = claimMimeType,
            parkedMediaId = BackgroundPlayback.state.value?.mediaId
        )
        val previousTarget = lastScreenClaimTarget
        if (previousTarget != claimTargetId) {
            lastScreenClaimTarget = claimTargetId
            if (desiredClaim == null) {
                // Switching to a non-media target releases the
                // previous target's claim (its own, or an
                // archive entry's under it) so the parked
                // surface returns over the new viewer. A media
                // target simply overwrites the claim below.
                val claim = BackgroundPlayback.viewerClaim.value
                if (claim != null &&
                    (claim == claimedFileId ||
                        viewerClaimBelongsTo(claim, previousTarget))
                ) {
                    BackgroundPlayback.clearViewerClaim(claim)
                }
            }
        }
        if (claimedFileId != desiredClaim) {
            if (desiredClaim != null) {
                claimedFileId = desiredClaim
                BackgroundPlayback.claimViewer(desiredClaim)
            } else {
                claimedFileId?.let(BackgroundPlayback::clearViewerClaim)
                claimedFileId = null
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            // Clear this viewer's claim, including an archive
            // entry claim the pane made under this screen's file
            // (exact owner prefix, never substring — M10). The
            // archive target itself claimed nothing at screen
            // level, so ownership is judged against the target,
            // not only against this screen's own claim.
            val claim = BackgroundPlayback.viewerClaim.value
            if (claim != null &&
                (claim == latestClaimedFileId.value ||
                    viewerClaimBelongsTo(claim, latestClaimTargetId.value))
            ) {
                BackgroundPlayback.clearViewerClaim(claim)
            }
        }
    }

    // The image viewer's slideshow (spec Part 5) lives here, above the
    // per-file panes, so it survives page changes. Its whole world is the
    // folder-scoped image scope of the opened sequence.
    val slideshow = remember { SlideshowState() }
    val imageScope = remember(state.files) { FolderImageScope.imagesIn(state.files) }
    val currentImageIndex = imageScope.indexOfFirst { it.id == file?.id }
    LaunchedEffect(slideshow.playing, file?.id, slideshow.intervalMs) {
        if (!slideshow.playing) return@LaunchedEffect
        if (currentImageIndex < 0) {
            slideshow.pause()
            return@LaunchedEffect
        }
        delay(slideshow.intervalMs)
        val next = slideshow.nextIndex(currentImageIndex, imageScope.size)
        if (next == null) {
            slideshow.pause()
        } else {
            val targetId = imageScope[next].id
            index = state.files.indexOfFirst { it.id == targetId }.coerceAtLeast(0)
        }
    }
    LaunchedEffect(file?.id) {
        val current = file
        if (current != null && !MimeTypes.isImage(current.mimeType)) slideshow.pause()
    }
    LaunchedEffect(file?.id, imageScope) {
        val current = file ?: return@LaunchedEffect
        if (!MimeTypes.isImage(current.mimeType)) return@LaunchedEffect
        val at = imageScope.indexOfFirst { it.id == current.id }
        if (at < 0) return@LaunchedEffect
        for (neighbour in listOfNotNull(
            imageScope.getOrNull(at + 1),
            imageScope.getOrNull(at - 1)
        )) {
            val local = neighbour.localPath?.takeIf { File(it).exists() }
            if (local != null || !neighbour.hasRemoteCopy) continue
            if (neighbour.sizeBytes !in
                1..neighbourPrefetchMaxBytes(isDocument = false)
            ) continue
            runCatching {
                // Background priority: warming a neighbour must never
                // starve the photo actually on screen.
                viewModel.contentFor(
                    neighbour,
                    PreviewFetchPolicy.DESKTOP_VIEWER.copy(
                        downloadPriority =
                            com.drdisagree.teledrive.core.telegram.TelegramClient
                                .PRIORITY_BACKGROUND
                    )
                )
                    .first {
                        it is PreviewContent.Image ||
                            it is PreviewContent.Failed ||
                            it is PreviewContent.RequiresDownload ||
                            it is PreviewContent.Unsupported
                    }
            }
        }
    }
    // Document neighbours prefetch like image neighbours: switching
    // to the next HTML/PDF must not sit on a Preparing/fetch screen
    // for a file that could already be in the preview cache.
    LaunchedEffect(file?.id, state.files) {
        val current = file ?: return@LaunchedEffect
        if (!isDocumentPreviewFile(current)) return@LaunchedEffect
        for (neighbour in listOfNotNull(
            state.files.getOrNull(index + 1),
            state.files.getOrNull(index - 1)
        )) {
            if (!isDocumentPreviewFile(neighbour)) continue
            if (neighbour.localPath?.let { File(it).exists() } == true) continue
            if (!neighbour.hasRemoteCopy) continue
            if (neighbour.sizeBytes !in
                1..neighbourPrefetchMaxBytes(isDocument = true)
            ) continue
            runCatching {
                // Background priority (2.1.9): warming a 64 MB
                // document neighbour must never starve the file
                // on screen.
                viewModel.contentFor(
                    neighbour,
                    PreviewFetchPolicy.DESKTOP_VIEWER.copy(
                        downloadPriority =
                            com.drdisagree.teledrive.core.telegram
                                .TelegramClient.PRIORITY_BACKGROUND
                    )
                )
                    .first {
                        it is PreviewContent.HtmlDocument ||
                            it is PreviewContent.Pdf ||
                            it is PreviewContent.PlainText ||
                            it is PreviewContent.Document ||
                            it is PreviewContent.Failed ||
                            it is PreviewContent.RequiresDownload ||
                            it is PreviewContent.Unsupported
                    }
            }
        }
    }
    // Next/previous VIDEO resolve-only warm-up (2026-12-24):
    // switching videos cold-opened every time (resolve + serve +
    // prime + first frame behind black Preparing). Warming the
    // neighbours' RESOLVE only — same policy the pane will use,
    // so the cached StateFlow is reused on switch — pays the
    // metadata cost (prefs/parts/key) while the current video
    // plays. isResolveOnlyVideoWarmable guarantees the resolver
    // cannot fetch bytes for these files; serving/priming the
    // next stream (byte warm-up) stays held back: it enters the
    // locked one-stream loading path and needs his word.
    LaunchedEffect(file?.id, state.files) {
        val current = file ?: return@LaunchedEffect
        if (!isResolveOnlyVideoWarmable(current.mimeType, current.name)) {
            return@LaunchedEffect
        }
        for (neighbour in listOfNotNull(
            state.files.getOrNull(index + 1),
            state.files.getOrNull(index - 1)
        )) {
            if (!isResolveOnlyVideoWarmable(
                    neighbour.mimeType, neighbour.name
                )
            ) continue
            runCatching {
                viewModel.contentFor(
                    neighbour,
                    PreviewFetchPolicy.DESKTOP_VIEWER
                ).first {
                    it is PreviewContent.StreamedMedia ||
                        it is PreviewContent.LocalMedia ||
                        it is PreviewContent.Failed ||
                        it is PreviewContent.RequiresDownload ||
                        it is PreviewContent.Unsupported
                }
            }
        }
    }
    val infoTarget by viewModel.infoTarget.collectAsState()
    val previewBackgroundMode by viewModel.previewBackgroundMode.collectAsState()
    var showOverflow by remember { mutableStateOf(false) }
    var showEntryInfo by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DriveFile?>(null) }
    var trashTarget by remember { mutableStateOf<DriveFile?>(null) }
    var copyTarget by remember { mutableStateOf<DriveFile?>(null) }
    var moveTarget by remember { mutableStateOf<DriveFile?>(null) }
    var playerChromeVisible by remember { mutableStateOf(true) }
    // While an archive entry is open, next/previous walk the entries
    // inside that archive — never the archive files outside it. The
    // pane registers its entry navigation here; null = file paging.
    var entryNavigation by remember { mutableStateOf<EntryNavigation?>(null) }
    // Keep-prior header identity (2.1.12): while the pane keeps
    // the prior viewer up for a loading switch (and no archive
    // entry is open), the header names the file actually on
    // screen, not the one still opening. The pane reports it;
    // null = header follows the current file.
    var displayedPriorFile by remember { mutableStateOf<DriveFile?>(null) }
    // Archive browser states hoisted above the per-file panes
    // (2.1.12): switching files and back returns to the same
    // listing/folder/search/selection instead of disposing the
    // browser with its pane. They live for the whole preview
    // session and are disposed once, when it ends; the pane
    // caps how many readers stay parked (see PreviewPane).
    val archiveStates = remember {
        mutableMapOf<String, ArchiveBrowserState>()
    }
    DisposableEffect(Unit) {
        val held = archiveStates
        onDispose {
            held.values.forEach { it.dispose() }
            held.clear()
        }
    }
    // 2.1.23 image restore: chrome resets visible only on first
    // open / kind change. Image-to-image next/previous keeps the
    // viewer's hide/show state — the old per-file reset popped
    // header + side arrows back over every next picture while
    // toolbar/filmstrip stayed hidden.
    var prevChromeIsImage by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(file?.id) {
        val nextIsImage = file?.let { MimeTypes.isImage(it.mimeType) }
            ?: false
        if (previewChromeResetOnSwitch(prevChromeIsImage, nextIsImage)) {
            playerChromeVisible = true
        }
        prevChromeIsImage = nextIsImage
    }
    // One owner of "current song" (2.1.5): on an audio page the
    // header, its share/info/more targets and the side arrows
    // follow the audio session's current item — the same
    // identity the stage, bar, queue and lyrics read — instead
    // of the file that was opened while transport next/previous
    // moved the queue underneath a stuck title.
    val audioService = AudioPlaybackService.instance
    val audioSession by audioService.session.collectAsState()
    val audioFacePanel by audioService.audioFacePanel.collectAsState()
    val isAudioPage = file != null && entryNavigation == null &&
        MimeTypes.isAudio(file.mimeType)
    // Video pages seek with Left/Right exactly like audio (2.1.9);
    // W/E still switch. Archive-entry media reports its kind
    // through EntryNavigation below.
    val isVideoPage = file != null && entryNavigation == null &&
        MimeTypes.isVideo(file.mimeType, file.name)
    // The session owns this page only when its queue contains
    // the opened file. A stale session from an earlier page (or
    // background playback of another folder) must not rename
    // this header or steal its arrows.
    val audioSessionOwnsPage = isAudioPage &&
        audioSession.queue.any { it.fileId == file?.id }
    val playingFile = if (audioSessionOwnsPage) {
        state.files.firstOrNull {
            it.id == audioSession.currentItem?.fileId
        }
    } else {
        null
    }
    val headerFile = playingFile
        ?: displayedPriorFile?.takeIf { entryNavigation == null }
        ?: file
    // 2.1.24 point 6: header file count "1/168 Tina Kitsune"
    // beside the filename, every viewer/player opened from an
    // album/files folder (and truthfully, count-only, where a
    // sequence has no folder context). Live by construction:
    // archive entries read sibling position, an audio page
    // reads the queue position next/previous actually walks
    // (shuffled explicit ids are the queue order; the shuffle
    // toggle keeps folder position), every other viewer reads
    // the displayed file's place in the sequence the arrows
    // walk — filtered totals are the filtered sequence total.
    val entryNavForCount = entryNavigation
    val headerCountParts = when {
        entryNavForCount != null -> previewHeaderCountParts(
            positionIndex = entryNavForCount.entryPosition - 1,
            total = entryNavForCount.entryTotal,
            contextName = entryNavForCount.archiveName
        )
        audioSessionOwnsPage -> previewHeaderCountParts(
            positionIndex = audioSession.currentIndex,
            total = audioSession.queue.size,
            contextName = state.contextFolderName
        )
        else -> previewHeaderCountParts(
            positionIndex = previewHeaderPosition(
                displayedFileId = headerFile?.id,
                sequenceFileIds = state.files.map { it.id },
                fallbackIndex = index
            ),
            total = state.files.size,
            contextName = state.contextFolderName
        )
    }
    // Any Compose menu/dialog above the viewer: the HTML heavyweight
    // surface stands down while one is up (see HtmlViewer).
    val overlayOpen = showOverflow || infoTarget != null ||
        showEntryInfo ||
        renameTarget != null || trashTarget != null ||
        copyTarget != null || moveTarget != null
    val snackbarHostState = remember { SnackbarHostState() }
    val previewScope = rememberCoroutineScope()
    fun showSwitchEnd(message: String) {
        previewScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }
    /**
     * One switch door for arrows and W/E, answering what it did
     * (slice 5, D10): an end is a named outcome with a word on
     * screen, never a silent dead press.
     */
    fun switchFile(direction: Int): SwitchKeyOutcome {
        val nav = entryNavigation
        return when {
            nav != null -> {
                when {
                    direction < 0 && nav.canPrevious -> {
                        nav.onPrevious()
                        SwitchKeyOutcome.SWITCHED
                    }
                    direction > 0 && nav.canNext -> {
                        nav.onNext()
                        SwitchKeyOutcome.SWITCHED
                    }
                    else -> {
                        showSwitchEnd(
                            if (direction < 0) {
                                "First entry in this archive"
                            } else {
                                "Last entry in this archive"
                            }
                        )
                        SwitchKeyOutcome.QUEUE_END
                    }
                }
            }
            // One "next" meaning on an audio page: the arrows
            // and transport next/previous move within the audio
            // queue and the header follows the playing song. The
            // service publishes the queue-end notice itself.
            audioSessionOwnsPage && audioSession.hasSession -> {
                when (
                    if (direction < 0) {
                        audioService.previous()
                    } else {
                        audioService.next()
                    }
                ) {
                    AudioSwitchOutcome.SWITCHED ->
                        SwitchKeyOutcome.SWITCHED
                    AudioSwitchOutcome.RESTARTED ->
                        SwitchKeyOutcome.RESTARTED
                    AudioSwitchOutcome.QUEUE_END ->
                        SwitchKeyOutcome.QUEUE_END
                    AudioSwitchOutcome.NO_SESSION ->
                        SwitchKeyOutcome.NO_HANDLER
                }
            }
            else -> {
                val target = index + direction
                if (target !in state.files.indices) {
                    showSwitchEnd(
                        if (direction < 0) {
                            "First file here"
                        } else {
                            "Last file here"
                        }
                    )
                    SwitchKeyOutcome.QUEUE_END
                } else {
                    index = target
                    SwitchKeyOutcome.SWITCHED
                }
            }
        }
    }
    // W/E route at the window level (WindowKeyShortcut), not
    // through this shell's focus: focus competition with the
    // audio face and clicks on header/menus/dialogs killed the
    // keys with no reclaim on song switches (D10). The handler
    // owns the guards — typing and overlays keep their letters —
    // and answers a named outcome for the field log. No focus
    // reclaiming is added for W/E; the existing reclaim below
    // still serves arrows/Delete/Esc only.
    val switchKeyHandler by androidx.compose.runtime.rememberUpdatedState(
        { direction: Int ->
            when {
                ViewerTextInputFocus.isTextInputFocused ->
                    SwitchKeyOutcome.GUARD_BLOCKED
                overlayOpen -> SwitchKeyOutcome.OVERLAY_OPEN
                else -> switchFile(direction)
            }
        }
    )
    DisposableEffect(Unit) {
        val handler: (Int) -> SwitchKeyOutcome = { direction ->
            switchKeyHandler(direction)
        }
        // Fresh preview session: no field of this session is
        // focused yet, so any text-input token still held was
        // leaked by a previous session/viewer and must not
        // keep W/E guard-blocked here (viewer overhaul).
        ViewerTextInputFocus.guard.reset()
        PreviewSwitchKeys.register(handler)
        onDispose { PreviewSwitchKeys.unregister(handler) }
    }

    // Through the shared collector, not a raw showSnackbar: transfer
    // messages ("Download queued") carry the View downloads action
    // the old app had (2.1.2 image verdict problem 4), wired to
    // Transfers by LocalOpenTransfers in AppNavHost.
    com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages(
        viewModel.messages, snackbarHostState
    )
    // The heavyweight HTML surface also stands down while a
    // snackbar is up: Share copied the file but its confirmation
    // painted behind the page, so Share looked dead (2.1.5).
    // Focus reclaim keeps using overlayOpen alone, so a toast
    // never steals the page's keyboard focus.
    // Slice 4 (D08/D34): EVERY overlay stands the HTML
    // heavyweight surface down — overflow menu, snackbar, file
    // info, rename, trash, copy/move pickers, entry info. The
    // 2.1.7 exclusion of dialog windows rested on "separate
    // top-level windows sit above the page", which his recording
    // falsified: the info card painted BEHIND the page (the
    // stand-down flipping as the menu closed re-raised the
    // WebView2 child window over the dialog). Since 2.1.18 the
    // heavyweight surface leaves the page rect entirely while
    // a dialog is open (no grey "paused" stage painting over
    // the sheet); the dialog scrim dims the page area, exactly
    // like the PDF File info sheet.
    // Snackbar never stands the page down (2026-12-24): it
    // greyed the page with "while a dialog is open" and no
    // dialog anywhere, following him across files. Only a
    // real dialog/menu (overlayOpen) stands it down; a toast
    // may paint behind the heavyweight page, which is the
    // smaller wrong than a stuck grey stage.
    val htmlPopupStandDown = com.drdisagree.teledrive.desktop
        .documents.htmlStandDownFor(
            dialogOrMenuOpen = overlayOpen,
            snackbarOpen =
                snackbarHostState.currentSnackbarData != null
        )

    // Parity item 45: black background behind image/video previews
    // when chosen in Appearance; everything else follows the theme.
    val blackPreview = previewBackgroundMode == PreviewBackgroundMode.BLACK &&
        file != null &&
        (MimeTypes.isImage(file.mimeType) || MimeTypes.isVideo(file.mimeType))
    Scaffold(
        snackbarHost = {
            // Small wrap pill, never the full-width black bar.
            com.drdisagree.teledrive.presentation.components
                .BottomBarSnackbarHost(
                    snackbarHostState, applyInset = false,
                    // Toast never covers thumbnails/controls: on an
                    // image page it rides above toolbar + filmstrip.
                    modifier = Modifier.padding(
                        bottom = imageToastBottomDp(
                            isImage = (file != null &&
                                MimeTypes.isImage(file.mimeType)) ||
                                entryNavigation?.entryIsImage == true,
                            chromeVisible = playerChromeVisible,
                            hasFilmstrip = state.files.size > 1 ||
                                entryNavigation != null
                        ).dp
                    )
                )
        },
        containerColor = if (blackPreview) {
            Color.Black
        } else {
            MaterialTheme.colorScheme.background
        }
    ) { padding ->
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(state.ready) { if (state.ready) focusRequester.requestFocus() }
        // Keyboard navigation must not silently die (2.1.6): focus
        // was requested once at open, so a click on the header, a
        // menu or a dialog left arrows/W/E with nowhere to land
        // until it mysteriously revived. Reclaim focus on every
        // file switch and when an overlay closes — never while
        // typing in a text box.
        LaunchedEffect(index, overlayOpen) {
            if (!overlayOpen && !ViewerTextInputFocus.isTextInputFocused) {
                runCatching { focusRequester.requestFocus() }
            }
        }
        @Composable
        fun PreviewTopBar() {
            TopAppBar(
                title = {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    // The row fills the title slot and the title
                    // weight fills its share (2.1.10): a long song
                    // name on a switch ellipsizes inside its own
                    // space instead of pushing the label/icon
                    // over the header actions.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val entryNav = entryNavigation
                        headerCountParts?.let { countParts ->
                            PreviewHeaderCountText(
                                parts = countParts,
                                modifier = Modifier.weight(
                                    0.45f, fill = false
                                )
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = AudioFaceIdentity.headerTitle(
                                entryName = entryNav?.entryName,
                                openedName = headerFile?.name.orEmpty(),
                                isAudioPage = isAudioPage,
                                currentItemTitle = if (
                                    audioSessionOwnsPage
                                ) {
                                    audioSession.currentItem?.title
                                } else {
                                    null
                                }
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (entryNav != null && entryNav.entryTypeLabel.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = entryNav.entryTypeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        // The viewer marker (Part 10.4): this file is
                        // available offline, shown wherever the state is
                        // known — here, beside the name in the viewer.
                        if (headerFile?.isAvailableOffline == true) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.OfflinePin,
                                contentDescription = stringResource(
                                    Res.string.common_content_description_available_offline
                                ),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    // His header design order (2.1.5 image test): the
                    // storage drive/folder name and the date sit with
                    // the title, in the empty header space; size was
                    // already known, extension rides in the title.
                    headerFile?.takeIf {
                        MimeTypes.isImage(it.mimeType) && entryNavigation == null
                    }?.let { imageFile ->
                        val driveName = rememberFolderLocation(
                            imageFile.folderId, viewModel::folderPath
                        )
                        Text(
                            text = listOfNotNull(
                                driveName,
                                Formatters.date(
                                    imageFile.modifiedAt.takeIf { it > 0 }
                                        ?: imageFile.addedAt
                                ).takeIf { it.isNotBlank() },
                                Formatters.bytes(imageFile.sizeBytes)
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                  }
                },
                navigationIcon = {
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.common_back),
                        // Exactly one step: entry -> archive listing
                        // -> section. Never two at once.
                        onClick = {
                            val nav = entryNavigation
                            if (nav != null) nav.onBackToArchive() else onBack()
                        }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.common_back)
                        )
                    }
                },
                actions = {
                    // Share/info/more act on the playing song on
                    // an audio page, not the opened file.
                    headerFile?.let { currentFile ->
                        // HTML switching lives in the header, before
                        // Share / File info / More, with a little
                        // spacing (his design, 2.1.2: side arrows
                        // clash with the page content itself).
                        if (isHtmlPreviewFile(currentFile) &&
                            (entryNavigation != null || state.files.size > 1)
                        ) {
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.preview_previous),
                                onClick = { switchFile(-1) },
                                enabled = entryNavigation?.canPrevious ?: (index > 0)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = stringResource(
                                        Res.string.preview_previous
                                    )
                                )
                            }
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.preview_next),
                                onClick = { switchFile(1) },
                                enabled = entryNavigation?.canNext
                                    ?: (index < state.files.lastIndex)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = stringResource(
                                        Res.string.preview_next
                                    )
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        // His header buttons (2.1.5 image test,
                        // 2.1.6 audio test): Download, Add to
                        // favourites and Copy link live in the
                        // header itself, not only inside the
                        // overflow menu — on the audio player
                        // exactly like everywhere else. They act
                        // on the playing song (headerFile).
                        if ((MimeTypes.isImage(currentFile.mimeType) ||
                                isAudioPage) &&
                            entryNavigation == null
                        ) {
                            val headerClipboard = LocalClipboardManager.current
                            val headerScope = rememberCoroutineScope()
                            if (currentFile.hasRemoteCopy) {
                                TooltipIconButton(
                                    tooltip = stringResource(
                                        if (currentFile.hasLocalCopy) {
                                            Res.string.common_download_again
                                        } else {
                                            Res.string.common_download
                                        }
                                    ),
                                    onClick = { viewModel.download(currentFile) }
                                ) {
                                    Icon(
                                        Icons.Filled.Download,
                                        contentDescription = stringResource(
                                            Res.string.common_download
                                        )
                                    )
                                }
                            }
                            TooltipIconButton(
                                tooltip = stringResource(
                                    if (currentFile.isFavorite) {
                                        Res.string.preview_remove_favorites
                                    } else {
                                        Res.string.preview_add_favorites
                                    }
                                ),
                                onClick = {
                                    viewModel.setFavorite(
                                        currentFile, !currentFile.isFavorite
                                    )
                                }
                            ) {
                                Icon(
                                    if (currentFile.isFavorite) {
                                        Icons.Filled.Favorite
                                    } else {
                                        Icons.Filled.FavoriteBorder
                                    },
                                    contentDescription = stringResource(
                                        Res.string.preview_add_favorites
                                    )
                                )
                            }
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.files_copy_link),
                                onClick = {
                                    val link = TelegramMessageLink.of(currentFile)
                                    if (link != null) {
                                        headerClipboard.setText(
                                            AnnotatedString(link)
                                        )
                                    }
                                    headerScope.launch {
                                        snackbarHostState.showSnackbar(
                                            getString(
                                                if (link != null) {
                                                    Res.string.files_link_copied
                                                } else {
                                                    Res.string.files_link_unavailable
                                                }
                                            )
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Filled.Link,
                                    contentDescription = stringResource(
                                        Res.string.files_copy_link
                                    )
                                )
                            }
                            if (!isAudioPage) TooltipIconButton(
                                tooltip = stringResource(
                                    Res.string.preview_move_to_trash
                                ),
                                onClick = { trashTarget = currentFile }
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = stringResource(
                                        Res.string.preview_move_to_trash
                                    )
                                )
                            }
                        }
                        val entryNavForButtons = entryNavigation
                        // Entry header buttons for EVERY entry
                        // kind (2.1.12), not only images: the
                        // entry downloads/copies as itself;
                        // favourite and copy-link act on the
                        // archive and say so.
                        if (entryNavForButtons != null) {
                            TooltipIconButton(
                                tooltip = stringResource(
                                    Res.string.common_download
                                ),
                                onClick = {
                                    entryNavForButtons.onDownloadEntry
                                        ?.invoke()
                                }
                            ) {
                                Icon(
                                    Icons.Filled.Download,
                                    contentDescription = stringResource(
                                        Res.string.common_download
                                    )
                                )
                            }
                            TooltipIconButton(
                                tooltip = if (
                                    entryNavForButtons.archiveIsFavourite
                                ) {
                                    "Remove archive from favourites"
                                } else {
                                    "Add archive to favourites"
                                },
                                onClick = {
                                    entryNavForButtons
                                        .onToggleArchiveFavourite?.invoke()
                                }
                            ) {
                                Icon(
                                    if (entryNavForButtons.archiveIsFavourite) {
                                        Icons.Filled.Favorite
                                    } else {
                                        Icons.Filled.FavoriteBorder
                                    },
                                    contentDescription = "Favourite archive"
                                )
                            }
                            TooltipIconButton(
                                tooltip = "Copy entry file",
                                onClick = {
                                    entryNavForButtons.onCopyEntryFile
                                        ?.invoke()
                                }
                            ) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = "Copy entry file"
                                )
                            }
                            TooltipIconButton(
                                tooltip = stringResource(
                                    Res.string.files_copy_link
                                ) + " (archive)",
                                onClick = {
                                    entryNavForButtons.onCopyArchiveLink
                                        ?.invoke()
                                }
                            ) {
                                Icon(
                                    Icons.Filled.Link,
                                    contentDescription = stringResource(
                                        Res.string.files_copy_link
                                    )
                                )
                            }
                        }
                        val topClipboard = LocalClipboardManager.current
                        val topScope = rememberCoroutineScope()
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.common_share) +
                                if (entryNavigation != null) {
                                    " (archive)"
                                } else {
                                    ""
                                },
                            onClick = {
                                // Share ALWAYS copies the link (his
                                // rule, 2.1.6 verdict): never the local
                                // file, never "download before sharing".
                                val link = TelegramMessageLink.of(currentFile)
                                val action = shareActionFor(link)
                                if (action == ShareAction.COPY_LINK && link != null) {
                                    topClipboard.setText(AnnotatedString(link))
                                }
                                topScope.launch {
                                    snackbarHostState.showSnackbar(
                                        getString(
                                            if (action == ShareAction.COPY_LINK) {
                                                Res.string.files_link_copied
                                            } else {
                                                Res.string.files_link_unavailable
                                            }
                                        )
                                    )
                                }
                            }) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = stringResource(Res.string.common_share)
                            )
                        }
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.preview_file_info),
                            onClick = {
                                // Inside an archive, info is the
                                // ENTRY's, not the outer archive's.
                                if (entryNavigation != null) {
                                    showEntryInfo = true
                                } else {
                                    viewModel.showInfo(currentFile)
                                }
                            }) {
                            Icon(
                                Icons.Filled.Info,
                                contentDescription = stringResource(Res.string.preview_file_info)
                            )
                        }
                        Box {
                            TooltipIconButton(
                                tooltip = stringResource(Res.string.common_actions),
                                onClick = { showOverflow = true }) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = stringResource(Res.string.common_actions)
                                )
                            }
                            PreviewOverflowMenu(
                                expanded = showOverflow,
                                file = currentFile,
                                entryNavigation = entryNavigation,
                                viewModel = viewModel,
                                snackbarHostState = snackbarHostState,
                                onDismiss = { showOverflow = false },
                                onRename = { renameTarget = it },
                                onTrash = { trashTarget = it },
                                onCopy = { copyTarget = it },
                                onMove = { moveTarget = it },
                                onEditNote = onEditNote
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    // Opaque theme surface on the audio face: the
                    // player reserves this header's height and
                    // nothing shows through it. Other viewers keep
                    // the translucent chrome over their content.
                    // Opaque everywhere (live F9 ghost title):
                    // the old 0.92 alpha let the previous
                    // file's title show through on switch.
                    containerColor =
                        MaterialTheme.colorScheme.surface
                )
            )
        }
        // Header reserve (viewer overhaul): the top bar overlays
        // this Box; media pages want that (chrome over picture),
        // document/archive/text pages do not — their own
        // toolbars sat under the header (overlap in every
        // viewer). Reserve the bar's height for non-media
        // CONTENT only (2.1.18): the reserve used to pad the
        // whole Box, top bar included, so the header floated a
        // full bar-height below the window top with empty space
        // above the title and the content pushed down twice —
        // his PDF screenshot's huge empty title row. 2.1.19:
        // the reserve is the title row's MEASURED height, not
        // a guessed 64dp — PDF/HTML/TXT toolbars sit directly
        // under the share/info/3-dot row, no empty band, and
        // the page keeps the reclaimed height.
        var measuredHeaderHeightDp by remember {
            mutableStateOf<Float?>(null)
        }
        val headerDensity = androidx.compose.ui.platform
            .LocalDensity.current
        val headerReserve = previewHeaderReserveDp(
            mediaPage = isAudioPage || isVideoPage ||
                (file != null &&
                    MimeTypes.isImage(file.mimeType)) ||
                entryNavigation?.entryIsImage == true ||
                entryNavigation?.entryIsVideo == true ||
                entryNavigation?.entryIsAudio == true,
            measuredHeaderHeightDp = measuredHeaderHeightDp
        ).dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    // Typing in find/search/page boxes: arrows move
                    // the text cursor, never switch files.
                    if (ViewerTextInputFocus.isTextInputFocused) {
                        return@onPreviewKeyEvent false
                    }
                    // W/E Compose fallback (viewer overhaul): the
                    // AWT dispatcher is the first route and a
                    // claimed press never reaches Compose, so this
                    // cannot double-switch. It catches presses the
                    // AWT route never saw (focus owner is a native
                    // child / belongs-check rejected) after the
                    // user clicked the page, list or canvas in
                    // image/PDF/MD/TXT/archive viewers — video
                    // worked, the others did not. Same one
                    // dispatch, same guards: typing/overlay
                    // outcomes are not consumed, the letter
                    // proceeds to its field/menu.
                    if (!event.isCtrlPressed && !event.isAltPressed &&
                        !event.isMetaPressed &&
                        (event.key == Key.W || event.key == Key.E)
                    ) {
                        val outcome = PreviewSwitchKeys.dispatch(
                            if (event.key == Key.W) -1 else 1,
                            "compose"
                        )
                        return@onPreviewKeyEvent switchKeyConsumed(outcome)
                    }
                    // On audio/video pages (archive-entry media
                    // included) Left/Right are the player's seek
                    // keys; W/E walk files/entries. Returning
                    // false lets the player's own preview handler
                    // take them. Other pages keep arrow switching.
                    val arrowAction = previewArrowAction(
                        isAudioPage = isAudioPage,
                        isVideoPage = isVideoPage,
                        entryIsAudio =
                            entryNavigation?.entryIsAudio == true,
                        entryIsVideo =
                            entryNavigation?.entryIsVideo == true,
                        typing = false
                    )
                    when (event.key) {
                        Key.DirectionLeft -> {
                            if (arrowAction == PreviewArrowAction.SEEK) {
                                false
                            } else {
                                slideshow.onUserInteraction()
                                switchFile(-1)
                                true
                            }
                        }

                        Key.DirectionRight -> {
                            if (arrowAction == PreviewArrowAction.SEEK) {
                                false
                            } else {
                                slideshow.onUserInteraction()
                                switchFile(1)
                                true
                            }
                        }

                        else -> false
                    }
                }
                .onKeyEvent { event ->
                    // W/E/Delete/Esc never fire while typing in a
                    // search/find box (2.1.2 PDF verdict); the box's
                    // own handlers (Esc closes find) already ran.
                    if (ViewerTextInputFocus.isTextInputFocused) {
                        return@onKeyEvent false
                    }
                    // Esc layering, innermost first: PDF find/selection
                    // and image fullscreen consume Esc in their preview
                    // handlers; only an unconsumed Esc reaches here and
                    // leaves the viewer.
                    if (event.type != KeyEventType.KeyDown) {
                        false
                    } else when (event.key) {
                        Key.Escape -> {
                            val nav = entryNavigation
                            if (nav != null) nav.onBackToArchive() else onBack()
                            true
                        }
                        // W/E previous/next route at the window
                        // level now (PreviewSwitchKeys, D10) — one
                        // owner only, so a press can never switch
                        // twice. Delete trash stays here.
                        Key.Delete -> {
                            // Inside an archive entry Delete must
                            // never trash the archive holding it
                            // (2.1.12): the entry is synthetic,
                            // there is nothing to trash.
                            if (entryNavigation == null &&
                                headerFile != null && trashTarget == null
                            ) {
                                trashTarget = headerFile
                            }
                            entryNavigation == null && headerFile != null
                        }
                        else -> false
                    }
                }
        ) {
            when {
                !state.ready || file == null -> if (
                    targetCategory == FileCategory.VIDEO
                ) {
                    // 2.1.19: video open/re-expand on the dark
                    // stage, never a white Opening screen.
                    Box(
                        modifier = Modifier.fillMaxSize()
                            .background(Color.Black)
                    ) {
                        LoadingState()
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = headerReserve)
                    ) { LoadingState() }
                }
                else -> AnimatedContent(
                    targetState = index to file,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = headerReserve),
                    transitionSpec = {
                        // No fade/overlap for any switch (2.1.5
                        // ghosting verdict): slide+fade kept both
                        // panes composed together — the double/
                        // smear frames on image, audio and archive
                        // switches, and two heavyweight surfaces
                        // fighting on documents. Old leaves, new
                        // lands, in one frame.
                        EnterTransition.None togetherWith
                            ExitTransition.None
                    },
                    contentKey = { it.second.id }
                ) { (_, pageFile) ->
                    Box(
                        modifier = Modifier.fillMaxSize().then(
                            if (pageFile.id == file?.id) {
                                Modifier
                            } else {
                                Modifier.pointerInput(pageFile.id) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent().changes
                                                .forEach { it.consume() }
                                        }
                                    }
                                }
                            }
                        )
                    ) {
                    PreviewPane(
                        viewModel = viewModel,
                        file = pageFile,
                        isCurrent = pageFile.id == file?.id,
                        snackbarHostState = snackbarHostState,
                        folderFiles = state.files,
                        imageScope = imageScope,
                        slideshow = slideshow,
                        onOpenImage = { targetId ->
                            index = state.files.indexOfFirst { it.id == targetId }
                                .coerceAtLeast(0)
                        },
                        onPlayerControlsVisibilityChange = { playerChromeVisible = it },
                        // The video player's Delete key lands here: the
                        // same trash confirm the preview's own Delete
                        // opens, never replacing one already up.
                        onTrashFile = { target ->
                            if (trashTarget == null) trashTarget = target
                        },
                        onBack = onBack,
                        onEntryNavigationChanged = { entryNavigation = it },
                        onDisplayFileChanged = { displayedPriorFile = it },
                        archiveStates = archiveStates,
                        archiveScope = previewScope,
                        onExitArchive = onBack,
                        overlayOpen = htmlPopupStandDown,
                        onSwitchFile = { direction -> switchFile(direction) }
                    )
                    }
                }
            }
            AnimatedVisibility(
                visible = playerChromeVisible,
                enter = EnterTransition.None,
                exit = ExitTransition.None,
                modifier = Modifier.align(Alignment.TopCenter)
                    .onSizeChanged {
                        size ->
                        val heightDp = with(headerDensity) {
                            size.height.toDp().value
                        }
                        if (heightDp > 0f &&
                            measuredHeaderHeightDp != heightDp
                        ) {
                            measuredHeaderHeightDp = heightDp
                        }
                    }
            ) {
                // Keyed by file: no previous title node survives
                // a switch frame (live F9).
                androidx.compose.runtime.key(file?.id) {
                    PreviewTopBar()
                }
            }
            // Next/previous live at the left/right side corners,
            // vertically centred on the edges (ImageGlass; field-
            // test problem 14) — never in the top area — and they
            // are part of the viewer chrome: when the controls are
            // hidden (H, click, auto-hide) the arrows hide too.
            // On an audio page they obey the face's calculated
            // layout instead: queue previous/next (the same
            // "next" as transport), centred in the stage region,
            // the right arrow ending 16 dp left of the lyrics/
            // queue panel so it can never sit on its text, and
            // standing down while the panel is a modal sheet.
            val nav = entryNavigation
            // HTML pages get header arrows instead of side arrows.
            // Audio pages get NO corner arrows at all (2.1.19,
            // Pranto: they covered the lyrics card edges and
            // changed songs by accident; transport prev/next,
            // W/E and cover swipe remain, space reclaimed, no
            // dead tap zones). Video/image/archive unchanged.
            if (previewSideArrowsVisible(isAudioPage) &&
                (nav != null || (state.files.size > 1 &&
                    file?.let { !isArchivePreviewFile(it) } == true) ||
                    (audioSessionOwnsPage && audioSession.queue.size > 1)) &&
                file?.let { !isHtmlPreviewFile(it) } != false
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val audioPlan = if (isAudioPage) {
                        AudioFaceLayout.plan(
                            widthDp = maxWidth.value.toInt(),
                            heightDp = maxHeight.value.toInt(),
                            panelOpen = audioFacePanel.open
                        )
                    } else {
                        null
                    }
                    val tokens = if (isAudioPage) {
                        AudioPlayerTokens.from(MaterialTheme.colorScheme)
                    } else {
                        null
                    }
                    val arrowCentreOffsetY = if (audioPlan != null) {
                        (audioPlan.leftArrow.top + AudioFaceLayout.ARROW_DP / 2 -
                            maxHeight.value.toInt() / 2).dp
                    } else {
                        0.dp
                    }
                    if (audioPlan?.arrowsVisible != false) {
                        AnimatedVisibility(
                            visible = playerChromeVisible,
                            enter = EnterTransition.None,
                            exit = ExitTransition.None,
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            Box(
                                modifier = Modifier.offset(
                                    x = (audioPlan?.leftArrow?.left
                                        ?: AudioFaceLayout.ARROW_EDGE_DP).dp,
                                    y = arrowCentreOffsetY
                                )
                            ) {
                                PreviewPagerButton(
                                    icon = Icons.AutoMirrored.Filled
                                        .KeyboardArrowLeft,
                                    contentDescription = stringResource(
                                        Res.string.preview_previous
                                    ),
                                    enabled = when {
                                        nav != null -> nav.canPrevious
                                        audioSessionOwnsPage ->
                                            audioSession.queue.size > 1
                                        else -> index > 0
                                    },
                                    onClick = {
                                        slideshow.onUserInteraction()
                                        switchFile(-1)
                                    },
                                    containerColor = tokens?.discSurface,
                                    contentColor = tokens?.content,
                                    borderColor = tokens?.border
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = playerChromeVisible,
                            enter = EnterTransition.None,
                            exit = ExitTransition.None,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            Box(
                                modifier = Modifier.offset(
                                    x = -((maxWidth.value.toInt() -
                                        (audioPlan?.rightArrow?.right
                                            ?: (maxWidth.value.toInt() -
                                                AudioFaceLayout
                                                    .ARROW_EDGE_DP)))).dp,
                                    y = arrowCentreOffsetY
                                )
                            ) {
                                PreviewPagerButton(
                                    icon = Icons.AutoMirrored.Filled
                                        .KeyboardArrowRight,
                                    contentDescription = stringResource(
                                        Res.string.preview_next
                                    ),
                                    enabled = when {
                                        nav != null -> nav.canNext
                                        audioSessionOwnsPage ->
                                            audioSession.queue.size > 1
                                        else -> index < state.files.lastIndex
                                    },
                                    onClick = {
                                        slideshow.onUserInteraction()
                                        switchFile(1)
                                    },
                                    containerColor = tokens?.discSurface,
                                    contentColor = tokens?.content,
                                    borderColor = tokens?.border
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEntryInfo) {
        entryNavigation?.let { nav ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showEntryInfo = false },
                title = { Text(nav.entryName) },
                text = {
                    val infoClipboard = LocalClipboardManager.current
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Type: ${nav.entryTypeLabel}")
                        Text(
                            "Size: " +
                                com.drdisagree.teledrive.presentation.common
                                    .Formatters.bytes(nav.entrySizeBytes)
                        )
                        Text("Inside archive: ${nav.archiveName}")
                        if (nav.entryPath.isNotBlank()) {
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                Text(
                                    "Path in archive: ${nav.entryPath}",
                                    modifier = Modifier.weight(1f)
                                )
                                TooltipIconButton(
                                    tooltip = "Copy path",
                                    onClick = {
                                        infoClipboard.setText(
                                            AnnotatedString(nav.entryPath)
                                        )
                                    }
                                ) {
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = "Copy path",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        onClick = { showEntryInfo = false }
                    ) { Text("Close") }
                }
            )
        }
    }

    renameTarget?.let { target ->
        RenameDialog(
            title = stringResource(Res.string.common_rename_file),
            initialValue = target.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = {
                viewModel.rename(target, it)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }
    trashTarget?.let { target ->
        ConfirmDialog(
            title = stringResource(Res.string.preview_move_to_trash),
            message = stringResource(Res.string.preview_confirm_trash_file_message, target.name),
            confirmLabel = stringResource(Res.string.common_move_trash),
            destructive = true,
            onConfirm = {
                viewModel.moveToTrash(target)
                trashTarget = null
            },
            onDismiss = { trashTarget = null }
        )
    }
    copyTarget?.let { target ->
        FolderPickerHost(
            title = stringResource(Res.string.files_copy_to),
            confirmLabel = stringResource(Res.string.files_copy_here),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            onConfirm = { destination ->
                viewModel.copyTo(target, destination)
                copyTarget = null
            },
            onDismiss = { copyTarget = null }
        )
    }
    moveTarget?.let { target ->
        FolderPickerHost(
            title = stringResource(Res.string.files_move_to),
            confirmLabel = stringResource(Res.string.files_move_here),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            onConfirm = { destination ->
                viewModel.moveTo(target, destination)
                moveTarget = null
            },
            onDismiss = { moveTarget = null }
        )
    }
    infoTarget?.let { target ->
        FileInfoSheet(
            file = target,
            folderPath = rememberFolderLocation(target.folderId, viewModel::folderPath),
            onDismiss = viewModel::dismissInfo
        )
    }
}

@Composable
private fun PreviewOverflowMenu(
    expanded: Boolean,
    file: DriveFile,
    // Non-null while an archive entry is open: archive-mutating
    // items hide (the entry is not the archive), favourite stays
    // (it acts on the archive, labelled so), and entry items
    // take their place (2.1.12).
    entryNavigation: EntryNavigation? = null,
    viewModel: PreviewViewModel,
    snackbarHostState: SnackbarHostState,
    onDismiss: () -> Unit,
    onRename: (DriveFile) -> Unit,
    onTrash: (DriveFile) -> Unit,
    onCopy: (DriveFile) -> Unit,
    onMove: (DriveFile) -> Unit,
    onEditNote: (String, String) -> Unit
) {
    val fileRevealer = LocalFileRevealer.current
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val entryOpen = entryNavigation != null
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(min = 240.dp, max = 340.dp)
            .heightIn(max = 560.dp)
    ) {
        CompactMenuItem(
            icon = if (file.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            text = {
                Text(
                    (if (file.isFavorite) stringResource(Res.string.preview_remove_favorites)
                    else stringResource(Res.string.preview_add_favorites)) +
                        if (entryOpen) " (archive)" else ""
                )
            },
            onClick = {
                onDismiss()
                viewModel.setFavorite(file, !file.isFavorite)
            }
        )
        val localPath = file.localPath
        // Share ALWAYS copies the link (his rule): whatever the file,
        // downloaded or not — never "download before sharing".
        // CompactMenuItem (slice C 40dp icon menu) carries it.
        CompactMenuItem(
            icon = Icons.Filled.Share,
            text = {
                Text(
                    stringResource(Res.string.common_share) +
                        if (entryOpen) " (archive)" else ""
                )
            },
            onClick = {
                onDismiss()
                val link = TelegramMessageLink.of(file)
                val action = shareActionFor(link)
                if (action == ShareAction.COPY_LINK && link != null) {
                    clipboardManager.setText(AnnotatedString(link))
                }
                scope.launch {
                    snackbarHostState.showSnackbar(
                        getString(
                            if (action == ShareAction.COPY_LINK) {
                                Res.string.files_link_copied
                            } else {
                                Res.string.files_link_unavailable
                            }
                        )
                    )
                }
            }
        )
        if (entryNavigation != null) {
            CompactMenuItem(
                icon = Icons.Filled.Download,
                text = { Text("Download entry") },
                onClick = {
                    onDismiss()
                    entryNavigation.onDownloadEntry?.invoke()
                }
            )
            CompactMenuItem(
                icon = Icons.Filled.ContentCopy,
                text = { Text("Copy entry file") },
                onClick = {
                    onDismiss()
                    entryNavigation.onCopyEntryFile?.invoke()
                }
            )
        }
        // Copy files: the local copy itself, separate from Share
        // above (which copies the link). Shown only with a local
        // copy; the toast stays honest if it vanished meanwhile.
        if (!entryOpen && localPath != null) {
            val fileSharer = LocalFileSharer.current
            val chooserTitle = stringResource(Res.string.preview_share_chooser_title)
            CompactMenuItem(
                icon = Icons.Filled.ContentCopy,
                text = { Text(stringResource(Res.string.files_copy_files)) },
                onClick = {
                    onDismiss()
                    val result = if (File(localPath).isFile) {
                        fileSharer.share(listOf(localPath), file.mimeType, chooserTitle)
                    } else {
                        com.drdisagree.teledrive.presentation.platform
                            .FileShareResult.Empty
                    }
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            when (result) {
                                is com.drdisagree.teledrive.presentation
                                    .platform.FileShareResult.Copied ->
                                    getString(
                                        Res.string.files_share_copied_count,
                                        result.count
                                    )
                                com.drdisagree.teledrive.presentation
                                    .platform.FileShareResult.Empty ->
                                    getString(
                                        Res.string.files_copy_files_none
                                    )
                                com.drdisagree.teledrive.presentation
                                    .platform.FileShareResult.Failed ->
                                    "Couldn't copy file — " +
                                        "clipboard unavailable"
                            }
                        )
                    }
                }
            )
        }
        if (!entryOpen && fileRevealer != null && localPath != null) {
            CompactMenuItem(
            icon = Icons.Filled.FolderOpen,
                text = { Text(stringResource(Res.string.files_show_in_file_manager)) },
                enabled = remember(localPath) { File(localPath).exists() },
                onClick = {
                    onDismiss()
                    fileRevealer.reveal(localPath)
                }
            )
        }
        if (!entryOpen && localPath != null) {
            // Open with: hand the local copy to the system default app
            // for its type (the old app's preview overflow entry).
            CompactMenuItem(
            icon = Icons.Filled.OpenInNew,
                text = { Text(stringResource(DesktopRes.string.preview_open_with)) },
                enabled = remember(localPath) { File(localPath).exists() },
                onClick = {
                    onDismiss()
                    if (!openExternally(localPath)) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                getString(DesktopRes.string.preview_open_failed)
                            )
                        }
                    }
                }
            )
        }
        if (!entryOpen && file.hasRemoteCopy) {
            // Always offered, local copy or not: re-downloading a
            // file you already have is allowed (duplicate copies
            // land beside the first, never over it).
            CompactMenuItem(
            icon = Icons.Filled.Download,
                text = {
                    Text(
                        stringResource(
                            if (file.hasLocalCopy) {
                                Res.string.common_download_again
                            } else {
                                Res.string.common_download
                            }
                        )
                    )
                },
                onClick = {
                    onDismiss()
                    viewModel.download(file)
                }
            )
        }
        CompactMenuItem(
            icon = Icons.Filled.Link,
            text = {
                Text(
                    stringResource(Res.string.files_copy_link) +
                        if (entryOpen) " (archive)" else ""
                )
            },
            onClick = {
                onDismiss()
                val link = TelegramMessageLink.of(file)
                if (link != null) {
                    clipboardManager.setText(AnnotatedString(link))
                }
                scope.launch {
                    snackbarHostState.showSnackbar(
                        getString(
                            if (link != null) Res.string.files_link_copied
                            else Res.string.files_link_unavailable
                        )
                    )
                }
            }
        )
        if (!entryOpen) {
        CompactMenuItem(
            icon = Icons.Filled.ContentCopy,
            text = { Text(stringResource(Res.string.files_copy_to)) },
            onClick = {
                onDismiss()
                onCopy(file)
            }
        )
        CompactMenuItem(
            icon = Icons.Filled.DriveFileMove,
            text = { Text(stringResource(Res.string.files_move_to)) },
            onClick = {
                onDismiss()
                onMove(file)
            }
        )
        if (MimeTypes.isText(file.mimeType)) {
            CompactMenuItem(
            icon = Icons.Filled.EditNote,
                text = { Text(stringResource(Res.string.note_edit_action)) },
                onClick = {
                    onDismiss()
                    onEditNote(file.id, file.name.substringBeforeLast('.'))
                }
            )
        }
        if (!file.hasRemoteCopy) {
            CompactMenuItem(
            icon = Icons.Filled.FileUpload,
                text = { Text(stringResource(Res.string.common_upload)) },
                onClick = {
                    onDismiss()
                    viewModel.upload(file)
                }
            )
        }
        if (file.hasRemoteCopy && file.hasLocalCopy) {
            CompactMenuItem(
            icon = Icons.Filled.CleaningServices,
                text = { Text(stringResource(Res.string.common_free_space)) },
                onClick = {
                    onDismiss()
                    viewModel.freeUpSpace(file)
                }
            )
        }
        CompactMenuItem(
            icon = if (file.isHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
            text = {
                Text(
                    if (file.isHidden) stringResource(Res.string.files_unhide)
                    else stringResource(Res.string.files_hide)
                )
            },
            onClick = {
                onDismiss()
                viewModel.setHidden(file, !file.isHidden)
            }
        )
        CompactMenuItem(
            icon = Icons.Filled.Archive,
            text = {
                Text(
                    if (file.isArchived) stringResource(Res.string.preview_unarchive)
                    else stringResource(Res.string.preview_archive)
                )
            },
            onClick = {
                onDismiss()
                viewModel.setArchived(file, !file.isArchived)
            }
        )
        CompactMenuItem(
            icon = Icons.Filled.DriveFileRenameOutline,
            text = { Text(stringResource(Res.string.common_rename)) },
            onClick = {
                onDismiss()
                onRename(file)
            }
        )
        CompactMenuItem(
            icon = Icons.Filled.Delete,
            text = { Text(stringResource(Res.string.common_move_trash)) },
            onClick = {
                onDismiss()
                onTrash(file)
            }
        )
        }
    }
}

@Composable
private fun PreviewPagerButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    contentColor: Color? = null,
    borderColor: Color? = null
) {
    TooltipAnchor(tooltip = contentDescription, modifier = modifier) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp).border(
            1.dp,
            borderColor ?: Color.White.copy(alpha = 0.4f),
            CircleShape
        ),
        colors = IconButtonDefaults.filledIconButtonColors(
            // Default: dark scrim + white glyph, visible over
            // white pages and bright pictures alike. On the
            // audio face the caller passes the token glass disc
            // (discSurface + border + content) instead — no
            // foreign hard-coded colour on the tinted stage.
            containerColor = containerColor
                ?: Color.Black.copy(alpha = 0.78f),
            contentColor = contentColor ?: Color.White,
            disabledContainerColor = (containerColor
                ?: Color.Black.copy(alpha = 0.78f)).copy(alpha = 0.45f),
            disabledContentColor = (contentColor ?: Color.White)
                .copy(alpha = 0.55f)
        )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(30.dp)
        )
    }
    }
}

/** One open archive entry: its synthetic file + the archive state that owns it. */
private data class ArchiveEntryFrame(val ownerKey: String, val driveFile: DriveFile)

/** Entry-to-entry paging registered by a pane while an entry is open. */
internal data class EntryNavigation(
    val canPrevious: Boolean,
    val canNext: Boolean,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    /** Back exactly one step: entry -> archive listing. */
    val onBackToArchive: () -> Unit = {},
    /** The open entry's own identity for title/info (not the outer archive). */
    val entryName: String = "",
    val entryTypeLabel: String = "",
    val entrySizeBytes: Long = 0L,
    val archiveName: String = "",
    /** 2.1.24 header count inside an archive: 1-based sibling
     *  position and sibling total, "3/42 Archive.zip". */
    val entryPosition: Int = 0,
    val entryTotal: Int = 0,
    val entryPath: String = "",
    val entryIsImage: Boolean = false,
    /** Entry media kinds: arrows seek inside entry audio/video. */
    val entryIsAudio: Boolean = false,
    val entryIsVideo: Boolean = false,
    /** Header buttons like everywhere (his repeated ask): the entry
     *  downloads as itself; favourite and copy-link act on the
     *  archive that holds it, and say so in their tooltips. Share
     *  always copies the link (his rule), so there is no entry
     *  file-share path. */
    val archiveIsFavourite: Boolean = false,
    val onDownloadEntry: (() -> Unit)? = null,
    /** Copy the entry file itself (real name) to the clipboard. */
    val onCopyEntryFile: (() -> Unit)? = null,
    val onCopyArchiveLink: (() -> Unit)? = null,
    val onToggleArchiveFavourite: (() -> Unit)? = null
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PreviewPane(
    viewModel: PreviewViewModel,
    file: DriveFile,
    isCurrent: Boolean,
    snackbarHostState: SnackbarHostState,
    folderFiles: List<DriveFile> = emptyList(),
    imageScope: List<DriveFile> = emptyList(),
    slideshow: SlideshowState? = null,
    onOpenImage: (String) -> Unit = {},
    onTrashFile: (DriveFile) -> Unit = {},
    onEntryNavigationChanged: (EntryNavigation?) -> Unit = {},
    /** Keep-prior header identity: the prior file while it is
     *  the one on screen (no entry open), else null. */
    onDisplayFileChanged: (DriveFile?) -> Unit = {},
    /** Archive browser states hoisted by the preview shell so
     *  they survive file switches (2.1.12). */
    archiveStates: MutableMap<String, ArchiveBrowserState> =
        mutableMapOf(),
    archiveScope: CoroutineScope? = null,
    onExitArchive: () -> Unit = {},
    onPlayerControlsVisibilityChange: (Boolean) -> Unit,
    // Esc forwarded from inside a heavyweight viewer (HTML page owns
    // the key); the pane pops an archive entry first, then this.
    onBack: () -> Unit = {},
    overlayOpen: Boolean = false,
    onSwitchFile: (Int) -> Unit = {}
) {
    var retryTick by remember(file.id) { mutableIntStateOf(0) }
    val content by remember(file.id, retryTick) {
        viewModel.contentFor(file, PreviewFetchPolicy.DESKTOP_VIEWER)
    }.collectAsState()
    // A failed fetch retries itself twice while the pane is current
    // (2.1.6): the same photo loaded fine moments later in his test,
    // so "Could not fetch file" is the last resort, not the first.
    var autoRetryCount by remember(file.id) { mutableIntStateOf(0) }
    LaunchedEffect(content, isCurrent) {
        if (isCurrent && content is PreviewContent.Failed &&
            autoRetryCount < 2
        ) {
            delay(1_000L)
            autoRetryCount++
            viewModel.invalidateContent(file.id)
            retryTick++
        }
    }
    val urlOpener = LocalUrlOpener.current
    val preferredAudioLanguage by viewModel.preferredAudioLanguage.collectAsState()
    val preferredSubtitleLanguage by viewModel.preferredSubtitleLanguage.collectAsState()
    val backgroundPlayback by viewModel.backgroundPlayback.collectAsState()
    val latestBackgroundPlayback =
        androidx.compose.runtime.rememberUpdatedState(backgroundPlayback)
    val pdfEngine by viewModel.pdfEngine.collectAsState()
    val textScale by viewModel.textScale.collectAsState()

    // The folder's media sequences (workstream A remainder): opening a
    // song hands the audio player every song in this folder, in order,
    // and opening a local video hands the video player the folder's
    // local videos — so shuffle / repeat / auto-next work across the
    // folder for both players. Streamed videos keep the single served
    // address: the stream server serves one file at a time.
    val audioQueueFiles = remember(folderFiles) {
        folderFiles.filter { MimeTypes.isAudio(it.mimeType) }
    }
    // The document viewer's folder scope: exactly this folder's PDFs, in
    // the folder's order — its tab strip never reaches into other folders.
    val folderPdfFiles = remember(folderFiles) {
        folderFiles.filter { MimeTypes.isPdf(it.mimeType) }
    }
    val fileRepository = koinInject<FileRepository>()
    val transferRepository = koinInject<TransferRepository>()
    val paneScope = rememberCoroutineScope()

    // Phase 8 (Archives): an archive opens as a virtual folder in this
    // pane, and an entry opened from inside it becomes the pane's file —
    // a stack, so Back walks out one archive at a time. Entry files are
    // synthetic DriveFiles over the extracted temp copy; they resolve
    // through the same PreviewContentResolver, so an entry gets exactly
    // the viewer it would get standalone (Gate G7 host parity), and the
    // session seam below keys on the effective file, so switching from
    // the archive to an entry (or between entries) is an ordinary
    // release-then-acquire handover.
    val storagePaths = koinInject<AppStoragePaths>()
    val contentResolver = koinInject<PreviewContentResolver>()
    val extractionQueue = koinInject<ArchiveExtractionQueue>()
    var entryStack by remember(file.id) {
        mutableStateOf<List<ArchiveEntryFrame>>(emptyList())
    }
    val entryFrame = entryStack.lastOrNull()
    val entryFile = entryFrame?.driveFile
    val effectiveFile = entryFile ?: file
    // Delete inside the video player trashes this pane's file through
    // the preview's trash confirm (old-app parity). Only the current
    // pane may trash, and an archive entry is a synthetic file with
    // nothing to trash, so it gets no handler and the key falls
    // through to the preview's own Delete handling.
    val onDeleteVideo: (() -> Unit)? =
        if (isCurrent && entryFile == null) ({ onTrashFile(file) }) else null
    var entryContent by remember(file.id) { mutableStateOf<PreviewContent?>(null) }
    // Failed entry retry (2.1.12): bumping re-resolves the entry
    // in place instead of retrying the outer archive file.
    var entryRetryTick by remember(file.id) { mutableIntStateOf(0) }
    LaunchedEffect(entryFile?.id, entryRetryTick) {
        entryContent = null
        val target = entryFile ?: return@LaunchedEffect
        contentResolver.resolve(target, PreviewFetchPolicy.DESKTOP_VIEWER).collect { entryContent = it }
    }
    val effectiveContent: PreviewContent =
        if (entryFile == null) content else (entryContent ?: PreviewContent.Loading)
    // Viewer session seam state, declared here (not below the
    // archive block) so keep-prior below can see whether the
    // incoming same-kind session is still acquiring.
    val sessionManager = koinInject<ViewerSessionManager>()
    val streamServer = koinInject<MediaStreamServer>()
    // Stream tokens recorded at serve time, keyed by file id
    // (2.1.12): release shuts a stream down only with the token
    // of the serving this pane started, never unguarded — a
    // replacement stream of the same file is never killed by
    // the viewer it replaced.
    val streamTokens = remember { mutableMapOf<String, String?>() }
    val kind = effectiveContent.viewerKind()
    var session by remember { mutableStateOf<ViewerSession?>(null) }
    val activeSession by sessionManager.active.collectAsState()
    // Keep-prior switching (2.1.11): while the next image /
    // archive entry / HTML / PDF / MD / TXT is still loading,
    // the prior ready viewer stays on screen instead of a
    // split-second loading flash on every W/E switch. It is
    // replaced only when the next content is ready; first open
    // (no prior) shows the honest loading stage as before.
    var priorReadyViewer by remember {
        mutableStateOf<Pair<DriveFile, PreviewContent>?>(null)
    }
    LaunchedEffect(effectiveContent, effectiveFile.id) {
        if (effectiveContent.isKeepPriorViewerContent()) {
            priorReadyViewer = effectiveFile to effectiveContent
        }
    }
    // Keep-prior also covers the session handover itself
    // (2.1.12): the next document/image is ready but its
    // same-kind session is still acquiring — the prior viewer
    // stays up until this pane's session is the active one,
    // instead of a Preparing flash. Media never keep-priors:
    // its player handover is its own discipline.
    val sessionPendingKeepPrior = priorReadyViewer != null &&
        priorReadyViewer!!.first.id != effectiveFile.id &&
        effectiveContent.isKeepPriorViewerContent() &&
        kind != null && kind != ViewerKind.VIDEO &&
        kind != ViewerKind.AUDIO &&
        session?.kind == kind && activeSession !== session
    val keepPriorViewer = shouldKeepPriorViewer(
        nextContent = effectiveContent,
        priorFileId = priorReadyViewer?.first?.id,
        nextFileId = effectiveFile.id
    ) || sessionPendingKeepPrior
    val displayFile =
        if (keepPriorViewer) priorReadyViewer!!.first else effectiveFile
    val displayContent =
        if (keepPriorViewer) priorReadyViewer!!.second else effectiveContent
    // This pane's own viewer claim (2.1.22 HIGH-1): tracked so
    // the pane releases exactly what it claimed — entry switch
    // to a non-media entry, back to the archive list, becoming
    // the outgoing pane, or disposal — and never a newer claim
    // another surface has since stood (identity-checked clear).
    var paneClaimedFileId by remember(file.id) {
        mutableStateOf<String?>(null)
    }
    val latestPaneClaimedFileId =
        androidx.compose.runtime.rememberUpdatedState(paneClaimedFileId)
    DisposableEffect(file.id) {
        onDispose {
            latestPaneClaimedFileId.value
                ?.let(BackgroundPlayback::clearViewerClaim)
        }
    }
    // Header identity follows the displayed file while
    // keep-prior holds and no entry is open (2.1.12). Only the
    // current pane reports: the outgoing pane must not rename
    // the header back during the switch frame.
    androidx.compose.runtime.SideEffect {
        if (isCurrent) {
            onDisplayFileChanged(
                if (keepPriorViewer && entryFile == null) {
                    displayFile
                } else {
                    null
                }
            )
            // 2.1.19: the pane claims the effective file (archive
            // entry included) so an entry switch supersedes the
            // old entry's player instead of parking it.
            // 2.1.22 HIGH-1: only audio/video effective files
            // claim; a photo/PDF/text entry (or the archive list
            // itself) releases this pane's claim so the parked
            // mini bar / return pill stays visible over it.
            val desiredClaim = viewerClaimTargetId(
                targetId = effectiveFile.id,
                category = effectiveFile.category,
                mimeType = effectiveFile.mimeType,
                parkedMediaId = BackgroundPlayback.state.value?.mediaId
            )
            if (paneClaimedFileId != desiredClaim) {
                if (desiredClaim != null) {
                    paneClaimedFileId = desiredClaim
                    BackgroundPlayback.claimViewer(desiredClaim)
                } else {
                    paneClaimedFileId
                        ?.let(BackgroundPlayback::clearViewerClaim)
                    paneClaimedFileId = null
                }
            }
        } else if (paneClaimedFileId != null) {
            // Outgoing pane: release only its own claim. On a
            // media switch the incoming claim already stands and
            // the identity check protects it; on a switch to a
            // non-media target this returns the parked surface.
            paneClaimedFileId?.let(BackgroundPlayback::clearViewerClaim)
            paneClaimedFileId = null
        }
    }

    // The local bytes of the archive the pane should browse, if any: the
    // file's own local copy, else the preview-cache copy the resolver
    // fetched. A file only counts as an archive when it is not a document
    // in disguise (a .cbz is a comic, never the archive browser).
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
    // Remote ZIP browsing (parity 188): a ZIP that only lives on
    // Telegram opens from its central directory over the ranged byte
    // source — listing first, entry bytes on open, never the whole
    // file just to look inside.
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
    val telegramClientForArchive = koinInject<TelegramClient>()
    val streamCryptoForArchive = koinInject<StreamCrypto>()
    val wrappedKeysForArchive = koinInject<WrappedKeyRepository>()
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
    // One ranged source factory for archive / comic / APK browsing.
    val remoteSourceFactory: (() -> MediaByteSource)? =
        if ((isRemoteZip || isRemoteComic || isRemoteApk) && remoteParts != null) {
            val parts = remoteParts.orEmpty()
            val remoteFileId = effectiveFile.remoteFileId.orEmpty()
            val encrypted = effectiveFile.isEncrypted
            val sizeBytes = effectiveFile.sizeBytes
            val factory: () -> MediaByteSource = {
                when {
                    parts.isNotEmpty() -> PartedMediaByteSource(
                        telegramClient = telegramClientForArchive,
                        streamCrypto = streamCryptoForArchive,
                        parts = parts,
                        encrypted = encrypted,
                        contentKey = if (encrypted) {
                            wrappedKeysForArchive.get(CryptoKeys.CONTENT)
                        } else {
                            null
                        }
                    )
                    encrypted -> PartedMediaByteSource(
                        telegramClient = telegramClientForArchive,
                        streamCrypto = streamCryptoForArchive,
                        parts = listOf(MediaPart(remoteFileId, 0, sizeBytes)),
                        encrypted = true,
                        contentKey = wrappedKeysForArchive.get(CryptoKeys.CONTENT)
                    )
                    else -> TelegramMediaByteSource(
                        telegramClientForArchive,
                        remoteFileId,
                        // Range-only archive reader: never prime a
                        // whole-file download from byte 0.
                        primeFromStart = false
                    )
                }
            }
            factory
        } else {
            null
        }
    // A Failed archive-shaped file still opens the browser
    // (2.1.12): the resolver failing to fetch/list must not
    // strand an archive on an error card when the browser can
    // list it from its local copy or ranged source. The
    // browser names its own failure if it cannot.
    val showArchiveBrowser = (effectiveArchivePath != null &&
        (effectiveContent is PreviewContent.Archive ||
            effectiveContent is PreviewContent.Unsupported ||
            effectiveContent is PreviewContent.Failed)) ||
        (isRemoteZip && remoteParts != null &&
            (effectiveContent is PreviewContent.RequiresDownload ||
                effectiveContent is PreviewContent.Unsupported ||
                effectiveContent is PreviewContent.Failed))
    // Archive states are hoisted by the shell (2.1.12), keyed by
    // the archive's own file id: opening an entry does NOT throw
    // the browser away, and neither does switching files — Back
    // (or switching back) returns to the same listing, folder,
    // search and selection. Disposal is the shell's, once, at
    // preview exit; the cap below bounds parked readers.
    val archiveState = remember(effectiveFile.id, effectiveArchivePath, isRemoteZip, remoteParts) {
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
                scope = archiveScope ?: paneScope,
                cacheKey = effectiveFile.id + "|" + effectiveFile.sizeBytes
            )
            isRemoteZip && remoteSourceFactory != null -> {
                ArchiveBrowserState(
                    archivePath = effectiveFile.name,
                    tempRoot = tempRoot,
                    queue = extractionQueue,
                    scope = archiveScope ?: paneScope,
                    cacheKey = effectiveFile.id + "|" + effectiveFile.sizeBytes,
                    remoteFormat = remoteArchiveFormat ?: when (effectiveFile.mimeType) {
                        "application/x-7z-compressed" ->
                            com.drdisagree.teledrive.desktop.archive.ArchiveFormat.SEVEN_ZIP
                        "application/vnd.rar", "application/x-rar-compressed" ->
                            com.drdisagree.teledrive.desktop.archive.ArchiveFormat.RAR
                        "application/x-tar" ->
                            com.drdisagree.teledrive.desktop.archive.ArchiveFormat.TAR
                        else -> com.drdisagree.teledrive.desktop.archive.ArchiveFormat.ZIP
                    },
                    remoteSizeBytes = effectiveFile.sizeBytes,
                    remoteSourceFactory = remoteSourceFactory
                )
            }
            else -> null
        }
        }.also { created ->
            if (created != null) {
                archiveStates[effectiveFile.id] = created
                // Bound parked readers across a long preview
                // session: evict eldest browsers that are not
                // the current archive and do not own an open
                // entry. Evicted state disposes (its reader
                // parks in the index cache for instant re-open).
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

    fun pushEntry(
        entry: ArchiveEntryInfo,
        extracted: File,
        ownerKey: String,
        replaceTop: Boolean = false
    ) {
        val entryName = entry.path.substringAfterLast('/')
        val mime = MimeTypes.fromFileName(entryName)
        val frame = ArchiveEntryFrame(ownerKey, DriveFile(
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
    val localVideoPaths = remember(folderFiles) {
        folderFiles.filter { MimeTypes.isVideo(it.mimeType) }.mapNotNull { it.localPath }
    }
    // Transport next/previous walk the folder's videos — streamed
    // and local alike (2.1.2: those buttons were blank/inactive for
    // every streamed video because only the local playlist fed
    // them). An archive entry stands alone, like its image scope.
    val folderVideos = remember(folderFiles) {
        folderFiles.filter { MimeTypes.isVideo(it.mimeType) }
    }
    val (previousVideoId, nextVideoId) = remember(folderFiles, file.id, entryFile) {
        if (entryFile != null) {
            null to null
        } else {
            neighbourVideoIds(
                folderFiles.map { it.id to MimeTypes.isVideo(it.mimeType) },
                file.id
            )
        }
    }
    val videoQueueItems = remember(folderVideos, entryFile) {
        if (entryFile == null && folderVideos.size > 1) {
            folderVideos.map { PlayerQueueItem(it.id, it.name) }
        } else {
            emptyList()
        }
    }
    // The audio queue for this folder + the resolver the background
    // audio service uses to address any queued song (see
    // AudioPlaybackService.mrlResolver). Streamed preloads answer null:
    // the stream server serves one file at a time and the playing
    // track's stream is never disturbed for a preload.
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
    val streamServerForAudio = koinInject<MediaStreamServer>()
    val telegramClientForAudio = koinInject<TelegramClient>()
    val streamCryptoForAudio = koinInject<StreamCrypto>()
    val wrappedKeysForAudio = koinInject<WrappedKeyRepository>()
    val audioResolver: suspend (String, Boolean, Boolean) -> String? =
        remember(viewModel, audioQueueFiles) {
            { fileId, preload, forceFresh ->
                val target = audioQueueFiles.firstOrNull { it.id == fileId }
                if (target == null) {
                    null
                } else {
                    resolveAudioMrl(
                        viewModel = viewModel,
                        target = target,
                        preload = preload,
                        forceFresh = forceFresh,
                        streamServer = streamServerForAudio,
                        telegramClient = telegramClientForAudio,
                        streamCrypto = streamCryptoForAudio,
                        wrappedKeyRepository = wrappedKeysForAudio,
                        filePartDao = filePartDao,
                        streamTokens = streamTokens,
                        audioQueueIds = audioQueueFiles
                            .map { it.id }.toSet()
                    )
                }
            }
        }
    // Load-watchdog progress (2.1.12): downloaded bytes moving
    // counts as load progress, so a priming song is never
    // failed for sitting idle while its bytes flow.
    androidx.compose.runtime.SideEffect {
        AudioPlaybackService.instance.streamProgressProvider =
            { fileId -> streamServerForAudio.progressFor(fileId) }
    }
    // Persist a duration the engine learned for a song that
    // carried none (2026-12-24), so its face/queue row never
    // sits on 0:00 again.
    val fileDaoForAudio = koinInject<FileDao>()
    val audioDurationScope = androidx.compose.runtime.rememberCoroutineScope()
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

    // Spec §0.7 resource handover: this pane's heavy content (player, image,
    // document hand-off, text, archive) may only live while the pane owns the
    // shell's one viewer session. Acquiring the session first completes the
    // previous viewer's release (see ViewerSessionManager); losing the
    // session drops the heavy content in the same recomposition, which is
    // what triggers the outgoing viewer's own dispose-time teardown.
    // The effective content decides (kind, above): an archive
    // entry's viewer (video, audio, image...) owns the session
    // while it is open, not the archive browser it was opened
    // from. Session state is not keyed by file: resetting it on
    // every W/E switch flashed "Preparing…" while the same-kind
    // acquire completed (2.1.11); acquire replaces it.
    LaunchedEffect(effectiveFile.id, kind, isCurrent) {
        if (!isCurrent) return@LaunchedEffect
        if (kind == null) {
            sessionManager.releaseCurrent()
            session = null
        } else {
            val acquired = sessionManager.acquire(kind, effectiveFile.id)
            if (kind == ViewerKind.VIDEO || kind == ViewerKind.AUDIO) {
                // No suspension between acquire and this registration, so the
                // release step cannot be missed: a switched-away stream stops
                // pulling from Telegram the moment its session is released.
                // The one exception is background audio playback (the
                // settled preference): when the audio service is playing
                // this file and the preference is on, the song keeps its
                // stream — the service, not this pane, owns it now.
                // Decide at RELEASE time from the latest toggle
                // value (guardian F5): capturing it at acquire
                // meant toggle-ON after opening still shut the
                // stream down on leave. The toggle state itself
                // is synchronous (PreviewViewModel override).
                val releaseKind = kind
                val releaseFileId = file.id
                val releaseEffectiveId = effectiveFile.id
                acquired.onRelease {
                    val keepAudioStream =
                        releaseKind == ViewerKind.AUDIO &&
                            latestBackgroundPlayback.value &&
                            AudioPlaybackService.instance
                                .isPlayingFile(releaseFileId)
                    // Background video (parity 141) likewise
                    // keeps its stream: the parked player keeps
                    // playing the same served address.
                    val keepVideoStream =
                        releaseKind == ViewerKind.VIDEO &&
                            latestBackgroundPlayback.value
                    if (!keepAudioStream && !keepVideoStream) {
                        // Token-guarded (2.1.12): only the
                        // serving this pane recorded at serve
                        // time ends; a replacement stream of
                        // the same file keeps playing.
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
    DisposableEffect(session) {
        val held = session
        onDispose { held?.close() }
    }
    // Heavy content composes only under this pane's own active
    // session (2.1.12). Media kinds always require
    // activeSession === session — a same-kind media session
    // still acquiring must not compose a second player. The
    // one allowance is document/image keep-prior: while the
    // prior viewer is the display (keepPriorViewer), its
    // same-kind session may stay up during the handover.
    val heavyReady = kind == null || (session != null &&
        (activeSession === session ||
            (keepPriorViewer && session?.kind == kind &&
                kind != ViewerKind.VIDEO &&
                kind != ViewerKind.AUDIO)))

    // Entry-to-entry switching: the owner archive state knows the
    // sibling list; switching replaces the top frame, so Back still
    // returns to the archive list in one step.
    val ownerState = entryFrame?.let { archiveStates[it.ownerKey] }
    // Owner-scoped entry identity (2.1.12): entry ids carry the
    // owning archive's key, so the same entry path in two
    // archives (or nested archives) never collides.
    val entryOwnerKey = entryFrame?.ownerKey ?: file.id
    val entryFileSharer = LocalFileSharer.current
    fun switchEntry(target: ArchiveEntryInfo?) {
        val owner = ownerState ?: return
        val frame = entryFrame ?: return
        if (target == null) return
        if (target.path == owner.openedEntryPath &&
            owner.openingEntry == null
        ) return
        owner.openEntry(target) { extracted ->
            pushEntry(target, extracted, frame.ownerKey, replaceTop = true)
        }
    }
    // Esc inside an HTML page (bridge) runs the same ladder as
    // Esc outside it (2.1.9): cancel an opening entry first,
    // never close the entry and let the pending open
    // resurrect it.
    fun htmlEscape() {
        when (archiveEscapeAction(
            entryOpen = entryStack.isNotEmpty(),
            query = "",
            currentFolder = "",
            openingEntry = (ownerState ?: archiveState)
                ?.openingEntry != null
        )) {
            ArchiveEscapeAction.CANCEL_OPENING ->
                (ownerState ?: archiveState)?.cancelOpeningEntry()
            ArchiveEscapeAction.CLOSE_ENTRY ->
                entryStack = entryStack.dropLast(1)
            else -> onBack()
        }
    }
    val siblingIndex = ownerState?.openedSiblingIndex() ?: -1
    val siblingCount = ownerState?.openedSiblings?.size ?: 0
    val entryClipboard = LocalClipboardManager.current
    val entryNavPublishKey = listOf(
        isCurrent, entryFile?.id, siblingIndex, siblingCount,
        ownerState?.openingEntry, ownerState?.openedEntryPath,
        entryStack.size
    )
    val lastEntryNavKey = remember { arrayOfNulls<List<Any?>>(1) }
    androidx.compose.runtime.SideEffect {
        // Publish only on a real change (viewer overhaul): a
        // fresh EntryNavigation with fresh lambdas every
        // recomposition is never equal, so publishing in a
        // SideEffect re-triggered the parent forever while an
        // entry was open — churn that starved the entry
        // viewer and could leave stale navigation swallowing
        // W/E. The key carries everything the lambdas read.
        if (lastEntryNavKey[0] == entryNavPublishKey) {
            return@SideEffect
        }
        lastEntryNavKey[0] = entryNavPublishKey
        // Only the current pane publishes entry navigation. The
        // outgoing pane stays composed during the switch
        // transition, and its SideEffect used to run after the
        // current pane's and wipe the registration with null —
        // no nav buttons, E did nothing inside archives (2.1.5).
        if (!isCurrent) return@SideEffect
        onEntryNavigationChanged(
            if (entryFile != null && ownerState != null) {
                EntryNavigation(
                    canPrevious = siblingIndex > 0,
                    canNext = siblingIndex in 0 until siblingCount - 1,
                    onPrevious = { switchEntry(ownerState.siblingEntry(-1)) },
                    onNext = { switchEntry(ownerState.siblingEntry(1)) },
                    onBackToArchive = {
                        // Back leaves the entry; an opening in flight
                        // must not land afterwards and resurrect it.
                        ownerState?.cancelOpeningEntry()
                        entryStack = entryStack.dropLast(1)
                    },
                    entryName = entryFile.name,
                    entryTypeLabel = entryFile.name
                        .substringAfterLast('.', "")
                        .uppercase()
                        .ifEmpty { entryFile.mimeType },
                    entrySizeBytes = entryFile.sizeBytes,
                    archiveName = file.name,
                    entryPosition = siblingIndex + 1,
                    entryTotal = siblingCount,
                    // Info names the current entry: the opening
                    // target while a switch is in flight, else
                    // the opened entry (2.1.9).
                    entryPath = ownerState.openingEntry
                        ?: ownerState.openedEntryPath.orEmpty(),
                    entryIsImage = MimeTypes.isImage(entryFile.mimeType),
                    entryIsAudio = MimeTypes.isAudio(entryFile.mimeType),
                    entryIsVideo = MimeTypes.isVideo(
                        entryFile.mimeType, entryFile.name
                    ),
                    archiveIsFavourite = file.isFavorite,
                    onDownloadEntry = {
                        val path = ownerState.openedEntryPath
                        if (path != null) {
                            ownerState.extract(
                                listOf(path),
                                File(
                                    System.getProperty("user.home"),
                                    "Downloads"
                                ),
                                file.name
                            )
                            paneScope.launch {
                                snackbarHostState.showSnackbar(
                                    "Downloading " + entryFile.name +
                                        " to Downloads"
                                )
                            }
                        }
                    },
                    onCopyEntryFile = {
                        val entryInfo = ownerState.openedSiblings
                            .firstOrNull {
                                it.path == ownerState.openedEntryPath
                            } ?: ownerState.lastOpenEntry?.takeIf {
                                it.path == ownerState.openedEntryPath
                            }
                        if (entryInfo == null) {
                            paneScope.launch {
                                snackbarHostState.showSnackbar(
                                    "Entry is not ready to copy yet"
                                )
                            }
                        } else {
                            ownerState.entryFileForSharing(entryInfo) { shared ->
                                val result = entryFileSharer.share(
                                    listOf(shared.absolutePath),
                                    MimeTypes.fromFileName(shared.name),
                                    shared.name
                                )
                                paneScope.launch {
                                    snackbarHostState.showSnackbar(
                                        when (result) {
                                            is com.drdisagree.teledrive
                                                .presentation.platform
                                                .FileShareResult.Copied ->
                                                "Copied " + shared.name +
                                                    " — paste it anywhere"
                                            com.drdisagree.teledrive
                                                .presentation.platform
                                                .FileShareResult.Empty ->
                                                "Nothing to copy for " +
                                                    shared.name
                                            com.drdisagree.teledrive
                                                .presentation.platform
                                                .FileShareResult.Failed ->
                                                "Couldn't copy " +
                                                    shared.name
                                        }
                                    )
                                }
                            }
                        }
                    },
                    onCopyArchiveLink = {
                        val link = TelegramMessageLink.of(file)
                        if (link != null) {
                            entryClipboard.setText(AnnotatedString(link))
                        }
                        paneScope.launch {
                            snackbarHostState.showSnackbar(
                                getString(
                                    if (link != null) {
                                        Res.string.files_link_copied
                                    } else {
                                        Res.string.files_link_unavailable
                                    }
                                )
                            )
                        }
                    },
                    onToggleArchiveFavourite = {
                        viewModel.setFavorite(file, !file.isFavorite)
                    }
                )
            } else {
                null
            }
        )
    }
    DisposableEffect(file.id) {
        onDispose { onEntryNavigationChanged(null) }
    }

    val edgeToEdge = when (displayContent) {
        is PreviewContent.Image,
        is PreviewContent.LocalMedia,
        is PreviewContent.StreamedMedia -> true

        else -> false
    }
    Column(
        modifier = Modifier.fillMaxSize().onKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || event.key != Key.Escape) {
                false
            } else {
                when (archiveEscapeAction(
                    entryOpen = entryFile != null,
                    query = if (showArchiveBrowser) archiveState?.query.orEmpty() else "",
                    currentFolder = if (showArchiveBrowser) {
                        archiveState?.currentFolder.orEmpty()
                    } else {
                        ""
                    },
                    openingEntry = (ownerState ?: archiveState)
                        ?.openingEntry != null
                )) {
                    ArchiveEscapeAction.CANCEL_OPENING -> {
                        (ownerState ?: archiveState)?.cancelOpeningEntry()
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
            // in its own row above the viewer, never over it.
            Row(
                modifier = Modifier.fillMaxWidth()
                    // Below the overlaying top bar, in the empty row
                    // space: at top=8 the back chip and the
                    // first/previous/next/last buttons sat hidden
                    // under the header (2.1.5: "I don't see the
                    // buttons… to switching. They're not here").
                    .padding(
                        start = 16.dp,
                        top = TOP_BAR_INSET + 8.dp,
                        bottom = 4.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ArchiveEntryBackChip(
                    archiveName = file.name,
                    onBack = {
                        ownerState?.cancelOpeningEntry()
                        entryStack = entryStack.dropLast(1)
                    }
                )
                // Honest entry-open state in the nav row itself: the
                // picture being fetched is named with its true size,
                // and a failed open offers retry here — never a
                // silent stuck "Loading picture…" over the old image.
                ownerState?.openProgress?.let { progress ->
                    Text(
                        text = archiveOpenProgressText(progress) {
                            Formatters.bytes(it)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    androidx.compose.material3.TextButton(
                        onClick = { ownerState.cancelOpeningEntry() }
                    ) { Text("Cancel") }
                }
                ownerState?.openError?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    androidx.compose.material3.TextButton(
                        onClick = {
                            ownerState.retryLastOpen { extracted ->
                                ownerState.lastOpenEntry?.let { target ->
                                    pushEntry(
                                        target, extracted,
                                        entryFrame?.ownerKey ?: file.id,
                                        replaceTop = true
                                    )
                                }
                            }
                        }
                    ) { Text("Try again") }
                }
                if (ownerState != null && siblingCount > 1) {
                    TooltipIconButton(
                        tooltip = stringResource(
                            DesktopRes.string.archive_first_entry
                        ),
                        onClick = { switchEntry(ownerState.firstSiblingEntry()) },
                        enabled = siblingIndex > 0
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = null
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = null,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    TooltipIconButton(
                        tooltip = stringResource(
                            DesktopRes.string.archive_previous_entry
                        ),
                        onClick = { switchEntry(ownerState.siblingEntry(-1)) },
                        enabled = siblingIndex > 0
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = null
                        )
                    }
                    Text(
                        text = stringResource(
                            DesktopRes.string.archive_entry_position,
                            siblingIndex + 1,
                            siblingCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TooltipIconButton(
                        tooltip = stringResource(
                            DesktopRes.string.archive_next_entry
                        ),
                        onClick = { switchEntry(ownerState.siblingEntry(1)) },
                        enabled = siblingIndex in 0 until siblingCount - 1
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null
                        )
                    }
                    TooltipIconButton(
                        tooltip = stringResource(
                            DesktopRes.string.archive_last_entry
                        ),
                        onClick = { switchEntry(ownerState.lastSiblingEntry()) },
                        enabled = siblingIndex in 0 until siblingCount - 1
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null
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
                .weight(1f)
                .fillMaxWidth()
                // An open entry already paid the top-bar inset in
                // its nav row above; paying it again here pushed
                // entry images/PDFs down and cut them off.
                .padding(
                    top = if (edgeToEdge || entryFile != null) {
                        0.dp
                    } else {
                        TOP_BAR_INSET
                    }
                )
        ) {
        if (!heavyReady) {
            // Handover in progress: the previous viewer's release is
            // completing before this pane's heavy content may compose.
            // Named stage on the viewer's own ground (2.1.7
            // addendum): black only for image/video, where the
            // stage is black; a document/MD/HTML/PDF opens on the
            // theme surface — no black full-screen flash.
            val mediaStage = MimeTypes.isImage(effectiveFile.mimeType) ||
                MimeTypes.isVideo(effectiveFile.mimeType)
            val stageBackground = if (mediaStage) {
                Color.Black
            } else {
                MaterialTheme.colorScheme.surface
            }
            val stageContent = if (mediaStage) {
                Color.White
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(stageBackground),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    CircularWavyProgressIndicator(modifier = Modifier.size(56.dp))
                    Text(
                        text = "Preparing ${effectiveFile.name}…",
                        color = stageContent,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Opening viewer…",
                        color = stageContent.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (showArchiveBrowser && archiveState != null) {
            // The archive as a virtual folder; opening an entry pushes it
            // onto the entry stack and this pane re-renders as that
            // entry's viewer (through the session seam above).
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
                        onExitArchive()
                    }
                }
            )
        } else when (val current = displayContent) {
            is PreviewContent.Loading -> {
                // The good fetching language everywhere (slice C for
                // image/archive, slice B for HTML/PDF/documents):
                // named stage + true size, one indicator — never a
                // bare spinner for any preview kind.
                // 2.1.19: image/video load on the black stage (as
                // the handover branch above), so switching videos
                // never flashes a white Opening screen.
                val mediaStage = MimeTypes.isImage(displayFile.mimeType) ||
                    MimeTypes.isVideo(displayFile.mimeType)
                Column(
                    modifier = Modifier.fillMaxSize()
                        .background(
                            if (mediaStage) Color.Black
                            else MaterialTheme.colorScheme.surface
                        )
                        .padding(horizontal = 48.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularWavyProgressIndicator(
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "Opening " + displayFile.name + "\u2026",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (mediaStage) Color.White
                        else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                    Text(
                        text = Formatters.bytes(displayFile.sizeBytes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (mediaStage) Color.White.copy(alpha = 0.75f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            is PreviewContent.DownloadProgress -> {
                // Measured speed/ETA (2.1.9): first true sample
                // anchors the rate; nothing shows until a second
                // of real byte movement proves it.
                val fetchAnchor = remember(displayFile.id) {
                    longArrayOf(
                        System.currentTimeMillis(), current.transferred
                    )
                }
                if (current.transferred < fetchAnchor[1]) {
                    fetchAnchor[0] = System.currentTimeMillis()
                    fetchAnchor[1] = current.transferred
                }
                val fetchRate = if (current.finishing) {
                    null
                } else {
                    previewFetchRate(
                        startMs = fetchAnchor[0],
                        startBytes = fetchAnchor[1],
                        nowMs = System.currentTimeMillis(),
                        nowBytes = current.transferred,
                        totalBytes = current.total
                    )
                }
                Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 48.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(Res.string.preview_preparing, displayFile.name),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 20.dp)
                )
                // Honest progress: a percent only while bytes are
                // truly moving against a known total. Once they land
                // (finishing: copy/decrypt/cache, then render) the bar
                // goes indeterminate and the stage is named — never a
                // percent pinned at 99/100 while work remains.
                if (current.total > 0 && !current.finishing) {
                    LinearWavyProgressIndicator(
                        progress = {
                            (current.transferred.toFloat() / current.total).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                // True counts and a named stage, never a percent
                // number: bookmarks.html sat pinned at "99%" while
                // the last bytes and the copy finished (2.1.1 field
                // test). Fetching X of Y, then finishing, then the
                // viewer's own rendering stage — each stage named,
                // none invented.
                Text(
                    text = when {
                        current.finishing && current.total > 0 ->
                            "Fetched " + stringResource(
                                Res.string.preview_progress_bytes,
                                Formatters.bytes(current.transferred),
                                Formatters.bytes(current.total)
                            ) + " · finishing…"
                        current.total > 0 ->
                            "Fetching… " + stringResource(
                                Res.string.preview_progress_bytes,
                                Formatters.bytes(current.transferred),
                                Formatters.bytes(current.total)
                            )
                        else -> "Fetching… " +
                            Formatters.bytes(current.transferred) + " so far"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp)
                )
                if (fetchRate != null) {
                    Text(
                        text = Formatters.bytes(
                            fetchRate.bytesPerSecond
                        ) + "/s" + (fetchRate.etaSeconds?.let {
                            " · " + previewEtaText(it)
                        } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                }
            }

            is PreviewContent.Image -> {
                // Inside an archive the scope is the archive's image
                // entries, like Gallery: filmstrip, neighbour
                // prefetch and tap-to-open all work there too.
                val entryImageSiblings = if (entryFile != null &&
                    ownerState != null
                ) {
                    ownerState.openedSiblings.filter {
                        MimeTypes.isImage(MimeTypes.fromFileName(it.path))
                    }
                } else {
                    emptyList()
                }
                val entryScope = entryImageSiblings.map { sibling ->
                    DriveFile(
                        id = "archive-entry:$entryOwnerKey:${sibling.path}",
                        folderId = null,
                        name = sibling.path.substringAfterLast('/'),
                        sizeBytes = sibling.sizeBytes,
                        mimeType = MimeTypes.fromFileName(sibling.path),
                        category = FileCategory.fromMimeType(
                            MimeTypes.fromFileName(sibling.path)
                        ),
                        localPath = ownerState
                            ?.cachedEntryFile(sibling)?.absolutePath,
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
                        modifiedAt = sibling.modifiedAtMillis ?: 0,
                        addedAt = 0
                    )
                }
                val currentEntryIndex = entryImageSiblings.indexOfFirst {
                    it.path == ownerState?.openedEntryPath
                }
                val filmstripBitmaps = if (ownerState != null &&
                    currentEntryIndex >= 0
                ) {
                    entryImageSiblings
                        .subList(
                            (currentEntryIndex - 6).coerceAtLeast(0),
                            (currentEntryIndex + 7)
                                .coerceAtMost(entryImageSiblings.size)
                        )
                        .associate { sibling ->
                            "archive-entry:$entryOwnerKey:${sibling.path}" to
                                ownerState.thumbnailFor(sibling)
                        }
                } else {
                    emptyMap()
                }
                ImageViewer(
                    file = displayFile,
                    model = current.model,
                    scopeImages = if (entryFile == null) {
                        imageScope
                    } else {
                        entryScope.ifEmpty { listOf(displayFile) }
                    },
                    slideshow = slideshow ?: remember { SlideshowState() },
                    onOpenImage = if (entryFile == null) {
                        onOpenImage
                    } else {
                        { targetId ->
                            val target = entryImageSiblings.firstOrNull {
                                "archive-entry:$entryOwnerKey:${it.path}" ==
                                    targetId
                            }
                            if (target != null) switchEntry(target)
                        }
                    },
                    onNavigate = onSwitchFile,
                    onControlsVisibilityChange =
                        onPlayerControlsVisibilityChange,
                    filmstripBitmaps = filmstripBitmaps,
                    // The entry nav row already sits below the header.
                    topChromeInset = if (entryFile == null) 72.dp else 0.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }

            is PreviewContent.LocalMedia -> if (true) {
                DesktopMediaPlayer(
                    mrl = current.path,
                    isAudio = current.isAudio,
                    title = displayFile.name,
                    preferredAudioLanguage = preferredAudioLanguage,
                    preferredSubtitleLanguage = preferredSubtitleLanguage,
                    onPreferredAudioLanguage = viewModel::setPreferredAudioLanguage,
                    onPreferredSubtitleLanguage = viewModel::setPreferredSubtitleLanguage,
                    backgroundPlayback = backgroundPlayback,
                    onBackgroundPlaybackChange = viewModel::setBackgroundPlayback,
                    onControlsVisibilityChange = onPlayerControlsVisibilityChange,
                    fileId = displayFile.id,
                    // An archive entry plays alone: no folder queue is
                    // built for it, the archive is not a folder.
                    queueItems = if (current.isAudio && entryFile == null) {
                        audioQueueItems
                    } else {
                        emptyList()
                    },
                    startIndex = if (entryFile == null) audioStartIndex else 0,
                    mrlResolver = if (current.isAudio && entryFile == null) {
                        audioResolver
                    } else {
                        null
                    },
                    videoPlaylist = if (!current.isAudio && current.path in localVideoPaths) {
                        localVideoPaths
                    } else {
                        emptyList()
                    },
                    videoStartIndex = if (!current.isAudio) {
                        localVideoPaths.indexOf(current.path).coerceAtLeast(0)
                    } else {
                        0
                    },
                    // Seek-preview frames (§6.3) are grabbed only for
                    // local media; streamed media leaves this null and
                    // its preview shows time/chapter without a frame.
                    seekPreviewFile = if (!current.isAudio) {
                        java.io.File(current.path).takeIf { it.isFile }
                    } else {
                        null
                    },
                    onDelete = onDeleteVideo,
                    onClose = onBack,
                    onPreviousVideo = if (!current.isAudio && entryFile == null) {
                        { previousVideoId?.let(onOpenImage) }
                    } else {
                        null
                    },
                    onNextVideo = if (!current.isAudio && entryFile == null) {
                        { nextVideoId?.let(onOpenImage) }
                    } else {
                        null
                    },
                    hasPreviousVideo = previousVideoId != null,
                    hasNextVideo = nextVideoId != null,
                    videoQueueItems = if (!current.isAudio) videoQueueItems else emptyList(),
                    currentVideoQueueItemId = file.id,
                    onSelectVideoQueueItem = if (!current.isAudio && entryFile == null) {
                        { id -> onOpenImage(id) }
                    } else {
                        null
                    }
                )
            } else {
                OpenExternallyState(
                    icon = if (current.isAudio) Icons.Filled.Audiotrack else Icons.Filled.Movie,
                    file = displayFile,
                    path = current.path,
                    snackbarHostState = snackbarHostState
                )
            }

            is PreviewContent.Pdf -> if (pdfEngine == PdfEngine.SYSTEM) {
                OpenExternallyState(
                    icon = Icons.Filled.PictureAsPdf,
                    file = displayFile,
                    path = current.path,
                    snackbarHostState = snackbarHostState
                )
            } else {
                PdfViewer(
                    file = displayFile,
                    path = current.path,
                    folderDocuments = if (entryFile == null) folderPdfFiles else emptyList(),
                    onOpenDocument = if (entryFile == null) {
                        { opened -> onOpenImage(opened.id) }
                    } else {
                        { }
                    },
                    onUploadCopy = { copy ->
                        paneScope.launch {
                            val taken = fileRepository.fileNamesIn(file.folderId)
                                .mapTo(mutableSetOf()) { it.lowercase() }
                            var displayName = copy.name
                            if (displayName.lowercase() in taken) {
                                displayName =
                                    com.drdisagree.teledrive.core.files.FileNameUtils
                                        .uniqueName(displayName) {
                                            it.lowercase() in taken
                                        }
                            }
                            val imported = fileRepository.importLocalFileAsNew(
                                copy.absolutePath, file.folderId, displayName
                            )
                            val message = when (imported) {
                                is AppResult.Success -> when (
                                    transferRepository.enqueueUpload(imported.value.id)
                                ) {
                                    is AppResult.Success -> getString(
                                        DesktopRes.string.pdf_copy_upload_queued
                                    )

                                    is AppResult.Failure -> getString(
                                        DesktopRes.string.pdf_copy_upload_failed
                                    )
                                }

                                is AppResult.Failure -> getString(
                                    DesktopRes.string.pdf_copy_upload_failed
                                )
                            }
                            snackbarHostState.showSnackbar(message)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            is PreviewContent.Document -> when (current.kind) {
                DocumentKind.EPUB, DocumentKind.FB2 -> BookViewer(
                    file = displayFile,
                    path = current.path,
                    kind = current.kind,
                    modifier = Modifier.fillMaxSize()
                )

                DocumentKind.CBZ, DocumentKind.CBR, DocumentKind.CBT,
                DocumentKind.CB7 -> ComicViewer(
                    file = displayFile,
                    path = current.path,
                    modifier = Modifier.fillMaxSize()
                )

                else -> DocumentUnavailableState(
                    file = displayFile,
                    path = current.path,
                    kind = current.kind,
                    snackbarHostState = snackbarHostState,
                    modifier = Modifier.fillMaxSize()
                )
            }

            is PreviewContent.StreamedMedia -> if (true) {
                InlineStreamPlayer(
                    file = file,
                    content = current,
                    streamTokens = streamTokens,
                    preferredAudioLanguage = preferredAudioLanguage,
                    preferredSubtitleLanguage = preferredSubtitleLanguage,
                    onPreferredAudioLanguage = viewModel::setPreferredAudioLanguage,
                    onPreferredSubtitleLanguage = viewModel::setPreferredSubtitleLanguage,
                    backgroundPlayback = backgroundPlayback,
                    onBackgroundPlaybackChange = viewModel::setBackgroundPlayback,
                    onControlsVisibilityChange = onPlayerControlsVisibilityChange,
                    queueItems = if (current.isAudio) audioQueueItems else emptyList(),
                    startIndex = audioStartIndex,
                    mrlResolver = if (current.isAudio) audioResolver else null,
                    onDelete = onDeleteVideo,
                    onClose = onBack,
                    onPreviousVideo = if (!current.isAudio && entryFile == null) {
                        { previousVideoId?.let(onOpenImage) }
                    } else {
                        null
                    },
                    onNextVideo = if (!current.isAudio && entryFile == null) {
                        { nextVideoId?.let(onOpenImage) }
                    } else {
                        null
                    },
                    hasPreviousVideo = previousVideoId != null,
                    hasNextVideo = nextVideoId != null,
                    videoQueueItems = if (!current.isAudio) videoQueueItems else emptyList(),
                    currentVideoQueueItemId = file.id,
                    onSelectVideoQueueItem = if (!current.isAudio && entryFile == null) {
                        { id -> onOpenImage(id) }
                    } else {
                        null
                    }
                )
            } else {
                StreamState(
                    file = file,
                    content = current,
                    onDownload = { viewModel.download(file) },
                    snackbarHostState = snackbarHostState
                )
            }

            is PreviewContent.HtmlDocument -> HtmlViewer(
                file = displayFile,
                path = current.path,
                textScale = textScale,
                onTextScaleChange = viewModel::setTextScale,
                onOpenUrl = { url -> urlOpener.open(url) },
                modifier = Modifier.fillMaxSize(),
                overlayOpen = overlayOpen,
                onSwitchFile = onSwitchFile,
                // Esc inside the page (WebView owns the key) behaves
                // like Esc outside it: pop an archive entry first,
                // otherwise leave the viewer.
                onEscape = { htmlEscape() }
            )

            is PreviewContent.PlainText -> {
                val isHtml = displayFile.mimeType == "text/html" ||
                        displayFile.name.endsWith(".html", ignoreCase = true) ||
                        displayFile.name.endsWith(".htm", ignoreCase = true)
                when {
                    MimeTypes.isMarkdown(displayFile.mimeType) ->
                        com.drdisagree.teledrive.desktop.documents.MarkdownViewer(
                            text = current.text,
                            onOpenUrl = { url -> urlOpener.open(url) },
                            fileKey = displayFile.id,
                            sideInsetDp = if (folderFiles.size > 1) 56 else 0,
                            modifier = Modifier.fillMaxSize()
                        )
                    // HTML is a page for the browser engine on every
                    // surface, never unstyled text as the main path
                    // (2.1.1 field test: study HTML rendered plain).
                    // The resolver normally routes HTML to
                    // HtmlDocument; if a flattened copy ever arrives
                    // here and the file is on this PC, the engine
                    // still renders it. Text blocks remain only as
                    // the named fallback when no local file exists.
                    isHtml -> {
                        val localHtmlPath = displayFile.localPath
                            ?.takeIf { File(it).exists() }
                        if (localHtmlPath != null) {
                            HtmlViewer(
                                file = displayFile,
                                path = localHtmlPath,
                                textScale = textScale,
                                onTextScaleChange = viewModel::setTextScale,
                                onOpenUrl = { url -> urlOpener.open(url) },
                                modifier = Modifier.fillMaxSize(),
                                overlayOpen = overlayOpen,
                                onSwitchFile = onSwitchFile,
                                onEscape = { htmlEscape() }
                            )
                        } else {
                            SelectionContainer {
                                Column(
                                    modifier = Modifier.fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(24.dp)
                                ) {
                                    Text(
                                        text = "Showing text only — the page file is " +
                                            "not on this PC yet, so its styling and " +
                                            "scripts cannot run. Download it to see " +
                                            "the page as designed.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 16.dp)
                                    )
                                    HtmlTextBlocks(
                                        text = current.text,
                                        // Per-file reset (2.1.7):
                                        // never the global scale
                                        // another viewer set.
                                        textScale = 1f
                                    )
                                }
                            }
                        }
                    }
                    else -> com.drdisagree.teledrive.desktop.documents.TextViewer(
                        text = current.text,
                        textScale = textScale,
                        onTextScaleChange = viewModel::setTextScale,
                        onOpenUrl = { url -> urlOpener.open(url) },
                        fileKey = displayFile.id,
                        // Side arrows overlay the edges when a
                        // sequence exists; inset text past them
                        // (measured overlap was 40dp per side).
                        sideInsetDp = if (folderFiles.size > 1) 56 else 0,
                        truncated = current.truncated,
                        truncatedNote = stringResource(
                            Res.string.preview_truncated_download_view
                        ),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            is PreviewContent.Archive -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
            ) {
                items(current.entries) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.width(44.dp),
                            contentAlignment = Alignment.Center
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
                                        category = com.drdisagree
                                            .teledrive.domain.model
                                            .FileCategory
                                            .fromMimeType(mime),
                                        tileDp = 44f
                                    )
                            }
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
                fallbackName = displayFile.name
            )

            is PreviewContent.RequiresDownload -> when {
                isRemoteApk && remoteSourceFactory != null ->
                    com.drdisagree.teledrive.desktop.documents.ApkRemotePreview(
                        file = displayFile,
                        sourceFactory = remoteSourceFactory,
                        modifier = Modifier.fillMaxSize()
                    )
                isRemoteComic && remoteSourceFactory != null -> ComicViewer(
                    file = displayFile,
                    path = "",
                    modifier = Modifier.fillMaxSize(),
                    remoteSourceFactory = remoteSourceFactory,
                    remoteFormat = when (effectiveDocumentKind) {
                        DocumentKind.CBR ->
                            com.drdisagree.teledrive.desktop.archive.ArchiveFormat.RAR
                        DocumentKind.CBT ->
                            com.drdisagree.teledrive.desktop.archive.ArchiveFormat.TAR
                        DocumentKind.CB7 ->
                            com.drdisagree.teledrive.desktop.archive.ArchiveFormat.SEVEN_ZIP
                        else ->
                            com.drdisagree.teledrive.desktop.archive.ArchiveFormat.ZIP
                    }
                )
                else -> DownloadState(
                    sizeBytes = current.sizeBytes,
                    onDownload = { viewModel.download(file) }
                )
            }

            is PreviewContent.Unsupported -> {
                // Item 13 kind card: the kind in words, honest facts,
                // and the doors that work. Showing this card never
                // downloads the file.
                val kindTitle = com.drdisagree.teledrive.core.files.FileKind
                    .placeholderTitle(
                        displayFile.name, displayFile.mimeType,
                        displayFile.category
                    )
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = com.drdisagree.teledrive.presentation
                            .components.iconForFile(
                                displayFile.name, displayFile.category
                            ),
                        contentDescription = null,
                        modifier = Modifier.size(88.dp),
                        tint = com.drdisagree.teledrive.presentation
                            .components.fileIconColorFor(displayFile)
                    )
                    Spacer(Modifier.height(6.dp))
                    com.drdisagree.teledrive.presentation.components
                        .FileTypeLabelBadge(
                            label = com.drdisagree.teledrive.core.files
                                .fileTypeLabel(
                                    displayFile.name, displayFile.mimeType
                                ),
                            tileDp = 88f
                        )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = kindTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = displayFile.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = listOfNotNull(
                            displayFile.extension.takeIf { it.isNotBlank() }
                                ?.let { "." + it.lowercase() },
                            Formatters.bytes(displayFile.sizeBytes),
                            if (displayFile.hasLocalCopy) {
                                "Downloaded on this PC"
                            } else {
                                "Not downloaded yet"
                            }
                        ).joinToString(" \u00b7 "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(current.reasonRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (entryFile != null && ownerState != null) {
                            // Entry download extracts the entry
                            // itself (2.1.12), never downloads
                            // the whole archive again.
                            Button(onClick = {
                                val path = ownerState.openedEntryPath
                                if (path != null) {
                                    ownerState.extract(
                                        listOf(path),
                                        File(
                                            System.getProperty("user.home"),
                                            "Downloads"
                                        ),
                                        file.name
                                    )
                                    paneScope.launch {
                                        snackbarHostState.showSnackbar(
                                            "Downloading " +
                                                displayFile.name +
                                                " to Downloads"
                                        )
                                    }
                                }
                            }) {
                                Text(stringResource(Res.string.common_download))
                            }
                        } else if (!displayFile.hasLocalCopy) {
                            Button(onClick = {
                                viewModel.download(displayFile)
                            }) {
                                Text(stringResource(Res.string.common_download))
                            }
                        }
                        displayFile.localPath?.takeIf { File(it).exists() }
                            ?.let { path ->
                            Button(onClick = { openExternally(path) }) {
                                Text("Open with")
                            }
                        }
                    }
                }
            }

            is PreviewContent.Failed -> ErrorState(
                message = stringResource(current.messageRes),
                onRetry = {
                    if (entryFile != null) {
                        // Retry the entry, not the archive.
                        entryRetryTick++
                    } else {
                        viewModel.invalidateContent(file.id)
                        retryTick++
                    }
                }
            )
        }
        if (keepPriorViewer) {
            // Prior viewer stays up (no loading flash); this
            // small chip names what is opening meanwhile.
            Text(
                text = "Opening " + effectiveFile.name + "\u2026",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = TOP_BAR_INSET + 8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceContainer
                            .copy(alpha = 0.94f)
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        }
    }
}

/** An HTML file rendered as parsed blocks (headings, paragraphs, list items) instead of raw markup. */
@Composable
private fun HtmlTextBlocks(text: String, textScale: Float) {
    val blocks = remember(text) { HtmlTextParser.parse(text) }
    val body = MaterialTheme.typography.bodyMedium
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is BookBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(
                        text = block.text,
                        style = com.drdisagree.teledrive.desktop.documents.scaledTextStyle(style, textScale)
                    )
                }

                is BookBlock.Paragraph -> Text(
                    text = block.text,
                    style = body.copy(
                        fontSize = body.fontSize * textScale,
                        lineHeight = body.lineHeight * textScale
                    )
                )

                is BookBlock.ListItem -> Text(
                    text = "•  ${block.text}",
                    style = body.copy(
                        fontSize = body.fontSize * textScale,
                        lineHeight = body.lineHeight * textScale
                    ),
                    modifier = Modifier.padding(start = 12.dp)
                )

                is BookBlock.ImageRef -> Text(
                    text = "[${block.source.substringAfterLast('/')}]",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val TOP_BAR_INSET = 72.dp

@Composable
internal fun OpenExternallyState(
    icon: ImageVector,
    file: DriveFile,
    path: String,
    snackbarHostState: SnackbarHostState
) {
    var openFailed by remember(path) { mutableStateOf(false) }
    if (openFailed) {
        LaunchedEffect(path) {
            snackbarHostState.showSnackbar(getString(DesktopRes.string.preview_open_failed))
            openFailed = false
        }
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = com.drdisagree.teledrive.presentation.components
                .colorForFamily(
                    com.drdisagree.teledrive.core.files.fileIconFamily(
                        file.name, file.mimeType, file.category
                    )
                )
        )
        com.drdisagree.teledrive.presentation.components
            .FileTypeLabelBadge(
                label = com.drdisagree.teledrive.core.files
                    .fileTypeLabel(file.name, file.mimeType),
                tileDp = 64f
            )
        Text(
            text = Formatters.bytes(file.sizeBytes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = { if (!openExternally(path)) openFailed = true }) {
            Text(stringResource(DesktopRes.string.preview_open_externally))
        }
    }
}

/** The byte source behind a streamed file: the whole remote file, or
 *  its parts (decrypted on the fly when the file is encrypted). */
internal fun streamByteSource(
    telegramClient: TelegramClient,
    streamCrypto: StreamCrypto,
    wrappedKeyRepository: WrappedKeyRepository,
    content: PreviewContent.StreamedMedia
): MediaByteSource = if (content.parts.isEmpty()) {
    TelegramMediaByteSource(
        telegramClient, content.remoteFileId,
        audioCoordinator = content.isAudio
    )
} else {
    PartedMediaByteSource(
        telegramClient = telegramClient,
        streamCrypto = streamCrypto,
        parts = content.parts,
        encrypted = content.encrypted,
        contentKey = if (content.encrypted) {
            wrappedKeyRepository.get(CryptoKeys.CONTENT)
        } else {
            null
        }
    )
}

/**
 * The audio service's address lookup for one queued file: a local copy
 * answers its path (preloadable — local queues are truly gapless); a
 * streamed file is served on demand, and a streamed *preload* answers
 * null so the playing track's single stream is never disturbed.
 */
private suspend fun resolveAudioMrl(
    viewModel: PreviewViewModel,
    target: DriveFile,
    preload: Boolean,
    forceFresh: Boolean = false,
    streamServer: MediaStreamServer,
    telegramClient: TelegramClient,
    streamCrypto: StreamCrypto,
    wrappedKeyRepository: WrappedKeyRepository,
    filePartDao: FilePartDao? = null,
    streamTokens: MutableMap<String, String?>? = null,
    audioQueueIds: Set<String> = emptySet()
): String? {
    val content = withTimeoutOrNull(AUDIO_RESOLVE_TIMEOUT_MS) {
        viewModel.contentFor(target).first { resolved ->
            resolved is PreviewContent.LocalMedia ||
                    resolved is PreviewContent.StreamedMedia ||
                    resolved is PreviewContent.Failed ||
                    resolved is PreviewContent.Unsupported ||
                    resolved is PreviewContent.RequiresDownload
        }
    } ?: return null
    return when (content) {
        is PreviewContent.LocalMedia -> {
            // Force-fresh retry (2.1.12): the local copy just
            // failed the engine (or is missing/empty), so serve
            // the streamed copy instead of handing back the
            // same unusable path. Encrypted/parted files only
            // stream when their parts and key check out;
            // otherwise the local path (if usable) or null.
            val localUsable = File(content.path).let {
                it.isFile && it.length() > 0L
            }
            if (forceFresh && !preload) {
                val streamed = streamedAudioFallback(
                    target, filePartDao, wrappedKeyRepository
                )
                if (streamed != null) {
                    serveAudioStream(
                        target, streamed, streamServer,
                        telegramClient, streamCrypto,
                        wrappedKeyRepository, streamTokens,
                        audioQueueIds
                    )
                } else if (localUsable) {
                    content.path
                } else {
                    null
                }
            } else if (localUsable) {
                content.path
            } else {
                null
            }
        }
        is PreviewContent.StreamedMedia -> if (preload) {
            null
        } else {
            // Fresh retry (2.1.10): drop the wedged/expired
            // stream so serve mints a new byte source and URL
            // instead of reusing the failed attempt's. The
            // shutdown is token-guarded (2.1.12).
            if (forceFresh) {
                streamServer.shutdownStream(
                    target.id, streamServer.streamTokenFor(target.id)
                )
            }
            serveAudioStream(
                target, content, streamServer, telegramClient,
                streamCrypto, wrappedKeyRepository, streamTokens,
                audioQueueIds
            )
        }

        else -> null
    }
}

/**
 * Serves [target]'s audio stream, unless a foreign stream owns
 * the server (2.1.12): a non-preload serve must never tear
 * down a different file's active stream (e.g. a playing video)
 * when a background audio queue advances. Serving over a
 * queued song's stream is the queue advancing (the service
 * has already moved currentItem to [target] when it resolves,
 * so the outgoing song is identified by queue membership, not
 * by currentItem) and stays allowed. Records the serving's
 * token for the token-guarded release.
 */
internal fun serveAudioStream(
    target: DriveFile,
    content: PreviewContent.StreamedMedia,
    streamServer: MediaStreamServer,
    telegramClient: TelegramClient,
    streamCrypto: StreamCrypto,
    wrappedKeyRepository: WrappedKeyRepository,
    streamTokens: MutableMap<String, String?>? = null,
    audioQueueIds: Set<String> = emptySet()
): String? {
    val activeKey = streamServer.activeKey()
    val currentAudioId = AudioPlaybackService.instance
        .session.value.currentItem?.fileId
    if (activeKey != null && activeKey != target.id &&
        activeKey != currentAudioId && activeKey !in audioQueueIds
    ) {
        return null
    }
    val url = streamServer.serve(
        target.id, target.name,
        MimeTypes.audioMimeType(target.name, target.mimeType)
    ) {
        streamByteSource(
            telegramClient, streamCrypto, wrappedKeyRepository, content
        )
    }
    streamTokens?.put(target.id, streamServer.streamTokenFor(target.id))
    return url
}

/**
 * The streamed form of [target] for a force-fresh retry whose
 * local copy is unusable, or null when streaming cannot be
 * built safely: no remote copy, part rows that do not all
 * resolve, or an encrypted file without its content key.
 * Mirrors PreviewContentResolver's streamed construction.
 */
internal suspend fun streamedAudioFallback(
    target: DriveFile,
    filePartDao: FilePartDao?,
    wrappedKeyRepository: WrappedKeyRepository
): PreviewContent.StreamedMedia? {
    val remoteFileId = target.remoteFileId ?: return null
    if (!target.hasRemoteCopy) return null
    val parts = filePartDao?.let {
        runCatching { it.partsOf(target.id) }.getOrNull()
    } ?: return null
    if (parts.isNotEmpty()) {
        val mediaParts = parts.mapNotNull { part ->
            part.remoteFileId?.let {
                MediaPart(it, part.plainOffset, part.plainSize)
            }
        }
        if (mediaParts.size != parts.size) return null
        if (target.isEncrypted &&
            !wrappedKeyRepository.exists(CryptoKeys.CONTENT)
        ) {
            return null
        }
        return PreviewContent.StreamedMedia(
            remoteFileId = remoteFileId,
            isAudio = true,
            parts = mediaParts,
            encrypted = target.isEncrypted
        )
    }
    if (!target.isEncrypted) {
        return PreviewContent.StreamedMedia(
            remoteFileId = remoteFileId,
            isAudio = true
        )
    }
    if (!wrappedKeyRepository.exists(CryptoKeys.CONTENT)) return null
    return PreviewContent.StreamedMedia(
        remoteFileId = remoteFileId,
        isAudio = true,
        parts = listOf(MediaPart(remoteFileId, 0, target.sizeBytes)),
        encrypted = true
    )
}

private const val AUDIO_RESOLVE_TIMEOUT_MS = 30_000L

@Composable
internal fun InlineStreamPlayer(
    file: DriveFile,
    content: PreviewContent.StreamedMedia,
    /** Serve-time token record for token-guarded release. */
    streamTokens: MutableMap<String, String?>? = null,
    preferredAudioLanguage: String,
    preferredSubtitleLanguage: String,
    onPreferredAudioLanguage: (String) -> Unit,
    onPreferredSubtitleLanguage: (String) -> Unit,
    backgroundPlayback: Boolean = false,
    onBackgroundPlaybackChange: (Boolean) -> Unit = {},
    onControlsVisibilityChange: (Boolean) -> Unit,
    queueItems: List<AudioQueueItem> = emptyList(),
    startIndex: Int = 0,
    mrlResolver: (suspend (fileId: String, preload: Boolean, forceFresh: Boolean) -> String?)? = null,
    onDelete: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    onPreviousVideo: (() -> Unit)? = null,
    onNextVideo: (() -> Unit)? = null,
    hasPreviousVideo: Boolean = false,
    hasNextVideo: Boolean = false,
    videoQueueItems: List<PlayerQueueItem> = emptyList(),
    currentVideoQueueItemId: String? = null,
    onSelectVideoQueueItem: ((String) -> Unit)? = null
) {
    val streamServer = koinInject<MediaStreamServer>()
    val telegramClient = koinInject<TelegramClient>()
    val streamCrypto = koinInject<StreamCrypto>()
    val wrappedKeyRepository = koinInject<WrappedKeyRepository>()
    // One active stream, the old way: serving this file replaces
    // whatever was served before; serving it again reuses it.
    val url = remember(file.id) {
        streamServer.serve(
            file.id, file.name,
            if (content.isAudio) {
                MimeTypes.audioMimeType(file.name, file.mimeType)
            } else {
                file.mimeType
            }
        ) {
            streamByteSource(telegramClient, streamCrypto, wrappedKeyRepository, content)
        }.also {
            streamTokens?.put(
                file.id, streamServer.streamTokenFor(file.id)
            )
        }
    }
    // This file is already served at [url]; the audio service keeps
    // using that address for it instead of re-serving (which would
    // restart its byte source mid-play). A force-fresh retry
    // (2.1.10) goes upstream for a new stream and becomes the
    // address later resolves return — the old URL is dead once
    // its stream was shut down for the fresh one.
    val playerResolver: (suspend (String, Boolean, Boolean) -> String?)? =
        remember(mrlResolver, url, file.id) {
            val upstream = mrlResolver ?: return@remember null
            val latestUrl = arrayOf(url)
            val resolver: suspend (String, Boolean, Boolean) -> String? =
                { fileId, preload, forceFresh ->
                    when {
                        fileId == file.id && !preload && !forceFresh ->
                            latestUrl[0]
                        fileId == file.id && !preload -> {
                            val fresh = upstream(fileId, false, true)
                            if (fresh != null) latestUrl[0] = fresh
                            fresh
                        }
                        else -> upstream(fileId, preload, forceFresh)
                    }
                }
            resolver
        }
    DesktopMediaPlayer(
        mrl = url,
        isAudio = content.isAudio,
        title = file.name,
        preferredAudioLanguage = preferredAudioLanguage,
        preferredSubtitleLanguage = preferredSubtitleLanguage,
        onPreferredAudioLanguage = onPreferredAudioLanguage,
        onPreferredSubtitleLanguage = onPreferredSubtitleLanguage,
        backgroundPlayback = backgroundPlayback,
        onBackgroundPlaybackChange = onBackgroundPlaybackChange,
        onControlsVisibilityChange = onControlsVisibilityChange,
        fileId = file.id,
        queueItems = queueItems,
        startIndex = startIndex,
        mrlResolver = playerResolver,
        onDelete = onDelete,
        onClose = onClose,
        onPreviousVideo = onPreviousVideo,
        onNextVideo = onNextVideo,
        hasPreviousVideo = hasPreviousVideo,
        hasNextVideo = hasNextVideo,
        videoQueueItems = videoQueueItems,
        currentVideoQueueItemId = currentVideoQueueItemId,
        onSelectVideoQueueItem = onSelectVideoQueueItem,
        streamProgress = { streamServer.progressFor(file.id) }
    )
}

@Composable
internal fun StreamState(
    file: DriveFile,
    content: PreviewContent.StreamedMedia,
    onDownload: () -> Unit,
    snackbarHostState: SnackbarHostState
) {
    val streamServer = koinInject<MediaStreamServer>()
    val player = koinInject<ExternalMediaPlayer>()
    val telegramClient = koinInject<TelegramClient>()
    val streamCrypto = koinInject<StreamCrypto>()
    val wrappedKeyRepository = koinInject<WrappedKeyRepository>()

    var playFailed by remember(file.id) { mutableStateOf(false) }
    if (playFailed) {
        LaunchedEffect(file.id) {
            snackbarHostState.showSnackbar(getString(DesktopRes.string.preview_open_failed))
            playFailed = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (content.isAudio) Icons.Filled.Audiotrack else Icons.Filled.Movie,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = Formatters.bytes(file.sizeBytes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = {
            val url = streamServer.serve(
                file.name,
                if (content.isAudio) {
                    MimeTypes.audioMimeType(file.name, file.mimeType)
                } else {
                    file.mimeType
                }
            ) {
                streamByteSource(telegramClient, streamCrypto, wrappedKeyRepository, content)
            }
            if (!player.play(url)) playFailed = true
        }) {
            Text(stringResource(DesktopRes.string.preview_stream))
        }
        OutlinedButton(onClick = onDownload) {
            Text(stringResource(Res.string.common_download))
        }
    }
}

@Composable
internal fun DownloadState(sizeBytes: Long, onDownload: () -> Unit) {
    EmptyState(
        icon = Icons.Filled.Download,
        title = stringResource(Res.string.preview_download_view),
        description = stringResource(
            Res.string.preview_requires_download,
            Formatters.bytes(sizeBytes)
        ),
        actionLabel = stringResource(Res.string.common_download),
        onAction = onDownload
    )
}

/**
 * The viewer family a resolved content belongs to, for the §0.7 handover.
 * Transient states (loading, download progress, prompts, errors) own no
 * pipeline and return null — a pane showing one releases the session instead.
 * HTML and Markdown both arrive as [PreviewContent.PlainText] today and are
 * the TEXT family; PDF is the DOCUMENT family (system hand-off for now).
 */
internal fun PreviewContent.viewerKind(): ViewerKind? = when (this) {
    is PreviewContent.LocalMedia -> if (isAudio) ViewerKind.AUDIO else ViewerKind.VIDEO
    is PreviewContent.StreamedMedia -> if (isAudio) ViewerKind.AUDIO else ViewerKind.VIDEO
    is PreviewContent.Image -> ViewerKind.IMAGE
    is PreviewContent.Pdf -> ViewerKind.DOCUMENT
    is PreviewContent.Document -> ViewerKind.DOCUMENT
    is PreviewContent.PlainText -> ViewerKind.TEXT
    is PreviewContent.HtmlDocument -> ViewerKind.TEXT
    is PreviewContent.Archive -> ViewerKind.ARCHIVE
    is PreviewContent.Apk -> ViewerKind.IMAGE
    else -> null
}

/**
 * Open with the system app, with fallbacks (2.1.5 archives
 * verdict: "It's not registering in system app to open it
 * up"). Desktop.open silently does nothing for some
 * associations/paths on Windows; the shell handler is tried
 * next, then Explorer's start. True only when a route ran.
 */
internal fun openExternally(path: String): Boolean {
    val target = File(path)
    if (!target.exists()) return false
    val desktopOpened = runCatching {
        check(Desktop.isDesktopSupported())
        Desktop.getDesktop().open(target)
    }.isSuccess
    if (desktopOpened) return true
    val os = System.getProperty("os.name").orEmpty().lowercase()
    return runCatching {
        when {
            os.contains("win") -> ProcessBuilder(
                "rundll32", "url.dll,FileProtocolHandler",
                target.absolutePath
            ).start()
            os.contains("mac") -> ProcessBuilder(
                "open", target.absolutePath
            ).start()
            else -> ProcessBuilder(
                "xdg-open", target.absolutePath
            ).start()
        }
        true
    }.getOrDefault(false)
}

/** Archive files browse as a virtual folder; no side pager over the list. */
internal fun isArchivePreviewFile(file: DriveFile): Boolean =
    ArchiveFormats.detectName(file.name) != null ||
        MimeTypes.isArchive(file.mimeType)



/** HTML by mime or extension — the header-arrow / no-side-arrow rule keys on this. */
internal fun isHtmlPreviewFile(file: DriveFile?): Boolean =
    file != null && (file.mimeType == "text/html" ||
        file.name.endsWith(".html", ignoreCase = true) ||
        file.name.endsWith(".htm", ignoreCase = true))

/**
 * Documents (HTML/PDF/text/books) switch with a plain fade: sliding
 * a heavyweight WebView or a full page bitmap across the window
 * repainted the whole surface every frame and ghosted the outgoing
 * page over the incoming one (2.1.2 HTML/PDF verdicts).
 */
internal fun isDocumentPreviewFile(file: DriveFile?): Boolean =
    file != null && (isHtmlPreviewFile(file) ||
        MimeTypes.isPdf(file.mimeType) ||
        MimeTypes.isText(file.mimeType) ||
        MimeTypes.documentKindOf(file.mimeType, file.name) != null)

/** What Share does, everywhere in the viewer (2.1.7). */
internal enum class ShareAction { COPY_LINK, LINK_UNAVAILABLE }

/**
 * Share always copies the link — downloaded or not, whatever the
 * file. There is no "download before sharing" state; a file with no
 * Telegram link (local-only) says the link is unavailable instead.
 */
internal fun shareActionFor(link: String?): ShareAction =
    if (link.isNullOrBlank()) ShareAction.LINK_UNAVAILABLE else ShareAction.COPY_LINK
