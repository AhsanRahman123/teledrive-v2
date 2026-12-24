package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.ScrollbarAdapter
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.InvertColors
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfAnnotationRecord
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfOutlineEntry
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRenderRequest
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRenderedPage
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfSizeF
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfTextPage
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfiumDocument
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfiumLibrary
import com.drdisagree.teledrive.desktop.resources.image_rotate_left
import com.drdisagree.teledrive.desktop.resources.image_rotate_right
import com.drdisagree.teledrive.desktop.resources.image_zoom_in
import com.drdisagree.teledrive.desktop.resources.image_zoom_out
import com.drdisagree.teledrive.desktop.resources.image_zoom_percent
import com.drdisagree.teledrive.desktop.resources.pdf_add_favorite
import com.drdisagree.teledrive.desktop.resources.pdf_annotated_save_failed
import com.drdisagree.teledrive.desktop.resources.pdf_annotated_uploading
import com.drdisagree.teledrive.desktop.resources.pdf_clear_selection
import com.drdisagree.teledrive.desktop.resources.pdf_close
import com.drdisagree.teledrive.desktop.resources.pdf_copy
import com.drdisagree.teledrive.desktop.resources.pdf_copied
import com.drdisagree.teledrive.desktop.resources.pdf_favorites
import com.drdisagree.teledrive.desktop.resources.pdf_find
import com.drdisagree.teledrive.desktop.resources.pdf_find_hint
import com.drdisagree.teledrive.desktop.resources.pdf_find_matches
import com.drdisagree.teledrive.desktop.resources.pdf_find_next
import com.drdisagree.teledrive.desktop.resources.pdf_find_none
import com.drdisagree.teledrive.desktop.resources.pdf_find_previous
import com.drdisagree.teledrive.desktop.resources.pdf_fit
import com.drdisagree.teledrive.desktop.resources.pdf_fit_actual
import com.drdisagree.teledrive.desktop.resources.pdf_fit_custom
import com.drdisagree.teledrive.desktop.resources.pdf_fit_height
import com.drdisagree.teledrive.desktop.resources.pdf_fit_page
import com.drdisagree.teledrive.desktop.resources.pdf_fit_width
import com.drdisagree.teledrive.desktop.resources.pdf_hide_annotations
import com.drdisagree.teledrive.desktop.resources.pdf_highlight
import com.drdisagree.teledrive.desktop.resources.pdf_invert_colours
import com.drdisagree.teledrive.desktop.resources.pdf_layout
import com.drdisagree.teledrive.desktop.resources.pdf_layout_book
import com.drdisagree.teledrive.desktop.resources.pdf_layout_continuous
import com.drdisagree.teledrive.desktop.resources.pdf_layout_facing
import com.drdisagree.teledrive.desktop.resources.pdf_layout_single
import com.drdisagree.teledrive.desktop.resources.pdf_next_page
import com.drdisagree.teledrive.desktop.resources.pdf_no_favorites
import com.drdisagree.teledrive.desktop.resources.pdf_no_outline
import com.drdisagree.teledrive.desktop.resources.pdf_no_text_layer
import com.drdisagree.teledrive.desktop.resources.pdf_open_failed
import com.drdisagree.teledrive.desktop.resources.pdf_outline
import com.drdisagree.teledrive.desktop.resources.pdf_page_label
import com.drdisagree.teledrive.desktop.resources.pdf_page_of
import com.drdisagree.teledrive.desktop.resources.pdf_page_render_failed
import com.drdisagree.teledrive.desktop.resources.pdf_pages
import com.drdisagree.teledrive.desktop.resources.pdf_previous_page
import com.drdisagree.teledrive.desktop.resources.pdf_remove_favorite
import com.drdisagree.teledrive.desktop.resources.pdf_retry
import com.drdisagree.teledrive.desktop.resources.pdf_save_annotated_copy
import com.drdisagree.teledrive.desktop.resources.pdf_show_annotations
import com.drdisagree.teledrive.desktop.resources.pdf_underline
import com.drdisagree.teledrive.desktop.ui.OpenExternallyState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.presentation.components.LoadingState
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import com.drdisagree.teledrive.core.common.SafeLog
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes
import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

private data class FindHit(val page: Int, val range: IntRange)

private enum class PanelTab { OUTLINE, PAGES, FAVORITES }

/** Framing saved on Slide Show entry, restored exactly on exit. */
private data class PdfSlideShowSaved(
    val page: Int,
    val zoom: Float,
    val fitMode: PdfFitMode,
    val continuous: Boolean,
    val spreadMode: PdfSpreadMode,
    val continuousDouble: Boolean,
    val scrollX: Float,
    val scrollY: Float,
    val panX: Float,
    val panY: Float,
    val chromeVisible: Boolean,
    val enteredFullscreen: Boolean
)

/** Hard open timeout: named failure, late open closed unpublished. */
private const val OPEN_TIMEOUT_MS = 45_000L

/**
 * Background page-size census bound. The census no longer gates
 * the opening stage (guardian F2): this timeout only bounds how
 * long the sparse placeholder sizes may stand before the census
 * state settles as incomplete.
 */
private const val SIZES_TIMEOUT_MS = 20_000L

private val HIGHLIGHT_COLOR: Int = 0xFFFFFF00.toInt()
private val UNDERLINE_COLOR: Int = 0xFFD32F2F.toInt()

private val INVERT_FILTER = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

/**
 * Re-clicking Highlight/Underline on the same selection cancels it
 * (two-way doors, 2.1.2 verdict): same page, same kind, rects equal
 * within a point. Returns the matching index or -1.
 */
internal object PdfAnnotationToggle {
    fun matchIndex(
        existing: List<PdfAnnotationRecord>,
        candidate: PdfAnnotationRecord
    ): Int = existing.indexOfFirst { other ->
        other.pageIndex == candidate.pageIndex &&
            other.underline == candidate.underline &&
            other.rects.size == candidate.rects.size &&
            other.rects.zip(candidate.rects).all { (a, b) ->
                kotlin.math.abs(a.left - b.left) <= 1f &&
                    kotlin.math.abs(a.top - b.top) <= 1f &&
                    kotlin.math.abs(a.right - b.right) <= 1f &&
                    kotlin.math.abs(a.bottom - b.bottom) <= 1f
            }
    }
}

/** Bounded LIFO undo stack for PDF changes (annotations, favorites, view toggles). */
internal class PdfUndoStack<T>(private val cap: Int = 50) {
    private val entries = ArrayDeque<T>()
    val canUndo: Boolean get() = entries.isNotEmpty()
    fun push(entry: T) {
        entries.addLast(entry)
        while (entries.size > cap) entries.removeFirst()
    }
    fun pop(): T? = if (entries.isEmpty()) null else entries.removeLast()
}

/**
 * The in-app PDF viewer (Phase 7 Slice B) over the Slice A PDFium engine.
 *
 * When the engine is unavailable the viewer is the existing open-externally
 * state — never a dead white page. All page bitmaps go through one
 * [PdfRenderCache] per viewer instance; every render is a cancellable job
 * whose cancellation flag reaches the engine's progressive renderer.
 * Reading state (page, scroll, zoom, rotation, layout, fit, invert,
 * favorites, annotations) is restored from and saved back to
 * [DocumentStateStore], keyed by the file id.
 *
 * [showSaveAnnotatedCopy] is false in DirectLook: the overlay cannot import
 * a catalogue file with its current injections, so the annotated-copy
 * upload lives only in the full viewer — which is one Esc / open-full away.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PdfViewer(
    file: DriveFile,
    path: String,
    folderDocuments: List<DriveFile> = emptyList(),
    onOpenDocument: (DriveFile) -> Unit = {},
    onUploadCopy: (java.io.File) -> Unit = {},
    showSaveAnnotatedCopy: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (!PdfiumLibrary.available) {
        val snackbarHostState = remember { SnackbarHostState() }
        Box(modifier = modifier.fillMaxSize()) {
            OpenExternallyState(
                icon = Icons.Filled.PictureAsPdf,
                file = file,
                path = path,
                snackbarHostState = snackbarHostState
            )
            PdfToastHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        return
    }
    // key(file.id): switching PDF->PDF (or archive entry to entry)
    // disposes the old document, render cache, selection and
    // scroll offsets atomically instead of carrying them into the
    // next file; the open-generation guard inside drops any late
    // open result for the previous file (slice 7).
    key(file.id) {
        PdfViewerContent(
            file = file,
            path = path,
            folderDocuments = folderDocuments,
            onOpenDocument = onOpenDocument,
            onUploadCopy = onUploadCopy,
            showSaveAnnotatedCopy = showSaveAnnotatedCopy,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PdfViewerContent(
    file: DriveFile,
    path: String,
    folderDocuments: List<DriveFile>,
    onOpenDocument: (DriveFile) -> Unit,
    onUploadCopy: (java.io.File) -> Unit,
    showSaveAnnotatedCopy: Boolean,
    modifier: Modifier = Modifier
) {
    val stateStore = koinInject<DocumentStateStore>()
    val fullscreen = com.drdisagree.teledrive.desktop.ui
        .LocalFullscreenController.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val densityObj = LocalDensity.current
    val dpiScale = densityObj.density * (96f / 72f)
    val snackbarHostState = remember { SnackbarHostState() }
    val cache = remember(file.id) { PdfRenderCache() }
    val initialState = remember(file.id) { stateStore.stateFor(file.id) }
    val hasSavedState = remember(file.id) {
        stateStore.hasState(file.id)
    }

    var document by remember(file.id) { mutableStateOf<PdfiumDocument?>(null) }
    var opening by remember(file.id) { mutableStateOf(true) }
    var openFailed by remember(file.id) { mutableStateOf(false) }
    // Named open error (password / corrupt / incomplete fetch)
    // and the honest opening stage text (2.1.12).
    var openErrorMessage by remember(file.id) {
        mutableStateOf<String?>(null)
    }
    var openStageText by remember(file.id) {
        mutableStateOf("Opening ${file.name}\u2026")
    }
    var pageSizes by remember(file.id) { mutableStateOf<List<PdfSizeF>>(emptyList()) }
    var outline by remember(file.id) { mutableStateOf<List<PdfOutlineEntry>>(emptyList()) }

    var currentPage by remember(file.id) {
        mutableIntStateOf(initialState.page.coerceAtLeast(0))
    }
    var fitMode by remember(file.id) {
        mutableStateOf(
            // First open fits page/width; a saved choice wins
            // (2.1.12). Actual-size first open arrived cut off.
            pdfFirstOpenFitMode(
                hasSavedState = hasSavedState,
                savedFitMode = runCatching {
                    PdfFitMode.valueOf(initialState.fitMode)
                }.getOrDefault(PdfFitMode.ACTUAL),
                continuous = initialState.continuous
            )
        )
    }
    // Single zoom truth: fit XOR custom, never fit x stale zoom
    // (first-open forcing a fit kept the saved zoom product).
    var zoom by remember(file.id) {
        mutableFloatStateOf(
            PdfGear213.normalizedZoom(fitMode, initialState.zoom)
        )
    }
    var rotationQuarter by remember(file.id) {
        mutableIntStateOf(((initialState.rotationQuarter % 4) + 4) % 4)
    }
    var continuous by remember(file.id) { mutableStateOf(initialState.continuous) }
    var spreadMode by remember(file.id) {
        mutableStateOf(
            runCatching { PdfSpreadMode.valueOf(initialState.spreadMode) }
                .getOrDefault(PdfSpreadMode.SINGLE)
        )
    }
    var continuousDouble by remember(file.id) {
        mutableStateOf(initialState.continuousDouble)
    }
    var chromeVisible by remember(file.id) { mutableStateOf(true) }
    var invertColours by remember(file.id) { mutableStateOf(initialState.invertColours) }
    var showAnnotations by remember(file.id) { mutableStateOf(true) }
    var favorites by remember(file.id) { mutableStateOf(initialState.favorites) }
    var annotations by remember(file.id) { mutableStateOf(initialState.annotations) }
    var annotationVersion by remember(file.id) { mutableIntStateOf(0) }
    // Undo for every change made in the viewer (2.1.2 verdict:
    // "any changes that I make in this app should have an undo").
    val undoStack = remember(file.id) { PdfUndoStack<() -> Unit>() }
    var undoAvailable by remember(file.id) { mutableStateOf(false) }
    fun pushUndo(action: () -> Unit) {
        undoStack.push(action)
        undoAvailable = true
    }
    fun performUndo() {
        val action = undoStack.pop() ?: return
        undoAvailable = undoStack.canUndo
        action()
    }

    var viewport by remember { mutableStateOf(IntSize.Zero) }
    // Viewport bounds in window coordinates, updated by layout;
    // tile visibility intersects THIS, not the whole window
    // (2.1.12: header/panel-covered tiles rendered as visible).
    val viewportBoundsHolder =
        remember(file.id) { arrayOfNulls<PdfPageBounds>(1) }
    var panX by remember(file.id) { mutableFloatStateOf(0f) }
    var panY by remember(file.id) { mutableFloatStateOf(0f) }
    var panelTab by remember(file.id) { mutableStateOf<PanelTab?>(null) }

    // Find + selection.
    var findOpen by remember(file.id) { mutableStateOf(false) }
    var findQuery by remember(file.id) { mutableStateOf("") }
    var findHits by remember(file.id) { mutableStateOf<List<FindHit>>(emptyList()) }
    var currentHit by remember(file.id) { mutableIntStateOf(-1) }
    var findSearched by remember(file.id) { mutableStateOf(false) }
    var docHasText by remember(file.id) { mutableStateOf<Boolean?>(null) }
    var findCaseSensitive by remember(file.id) { mutableStateOf(false) }
    var findWholeWord by remember(file.id) { mutableStateOf(false) }
    var findFieldFocused by remember { mutableStateOf(false) }
    var pageFieldFocused by remember { mutableStateOf(false) }
    var pageFieldText by remember(file.id) { mutableStateOf("") }
    var selectionPage by remember(file.id) { mutableIntStateOf(-1) }
    var selectionRange by remember(file.id) { mutableStateOf<IntRange?>(null) }
    // Cross-page selection (2.1.9): one segment per page the
    // drag covers; selectionPage/selectionRange keep the
    // anchor segment for the existing single-page doors.
    var selectionSegments by remember(file.id) {
        mutableStateOf<Map<Int, IntRange>>(emptyMap())
    }
    // Hand tool + space-held drag-pan (2.1.9).
    var handPanMode by remember(file.id) { mutableStateOf(false) }
    var spaceHeld by remember(file.id) { mutableStateOf(false) }
    val spaceDragged = remember(file.id) { booleanArrayOf(false) }
    // Page the right-click menu's Select all acts on: the page
    // under the pointer, or the current page from the surround.
    var menuPage by remember(file.id) { mutableIntStateOf(-1) }
    // Select-all asked before its text model landed.
    val pendingSelectAll = remember(file.id) { intArrayOf(-1) }

    // Ctrl+drag rectangle (scanned pages too): copy-as-image area.
    var rectPage by remember(file.id) { mutableIntStateOf(-1) }
    var rectSelection by remember(file.id) { mutableStateOf<PdfRectF?>(null) }
    // Screenshot mode (2.1.13): armed = next drag is a rectangle;
    // ready = rectangle drawn, Copy/Save/Cancel bar is showing.
    var screenshotArmed by remember(file.id) { mutableStateOf(false) }
    var screenshotReady by remember(file.id) { mutableStateOf(false) }
    // Copy/Save bar only for a Screenshot-armed rectangle,
    // never for a plain Ctrl+drag selection rectangle.
    var rectFromScreenshot by remember(file.id) {
        mutableStateOf(false)
    }
    // Auto Scroll (2.1.13): button-driven, beside middle-mouse.
    var autoScrollRunning by remember(file.id) { mutableStateOf(false) }
    var autoScrollSpeed by remember(file.id) {
        mutableStateOf(PdfAutoScrollSpeed.NORMAL)
    }
    // Slide Show (2.1.13): presentation over the same viewer;
    // the saved framing is restored exactly on exit.
    var slideShow by remember(file.id) { mutableStateOf(false) }
    val slideShowSaved = remember(file.id) {
        arrayOfNulls<PdfSlideShowSaved>(1)
    }
    // While Slide Show exit restores the saved scroll, the
    // continuous-landing effect must not overwrite it with
    // the page top (bug hunt, 2.1.13).
    var suppressContinuousLand by remember(file.id) {
        mutableStateOf(false)
    }
    // Same guard for the pan-reset effect: Slide Show exit
    // restores the saved pan, the effect must not zero it
    // when page/continuous changed during the show
    // (guardian HOLD-3, 2.1.13).
    var suppressPanReset by remember(file.id) {
        mutableStateOf(false)
    }
    fun clearTextSelection() {
        selectionRange = null
        selectionSegments = emptyMap()
    }

    fun setTextSelection(
        anchorPage: Int,
        segments: Map<Int, IntRange>
    ) {
        selectionPage = anchorPage
        selectionSegments = segments
        selectionRange = segments[anchorPage]
            ?: segments.values.firstOrNull()
        rectSelection = null
    }
    var saveCopyConfirm by remember(file.id) { mutableStateOf(false) }
    // Middle-mouse autoscroll anchor/current (SumatraPDF discipline).
    var autoscrollAnchor by remember(file.id) { mutableStateOf<Offset?>(null) }
    var autoscrollPos by remember(file.id) { mutableStateOf(Offset.Zero) }
    // Right-click menu in viewport coordinates (one gesture owner
    // for the whole viewport, Android vc227 pattern).
    var menuAt by remember(file.id) { mutableStateOf<Offset?>(null) }
    val menuActionChosen = remember(file.id) { booleanArrayOf(false) }
    val dragState = remember(file.id) { PdfDragState() }
    var dragActive by remember(file.id) { mutableStateOf(false) }
    val toastJob = remember(file.id) { arrayOfNulls<Job>(1) }

    val textPages = remember(file.id) { mutableStateMapOf<PdfTextModelKey, PdfTextPage>() }
    // One in-flight extraction per page/rotation (2.1.7): duplicate
    // requests used to queue duplicate native extractions.
    val textExtractionGate = remember(file.id) { PdfTextExtractionGate() }
    // Slice 7: ONE viewport owns the continuous scroll offsets
    // (Sumatra/Chrome shell). The nested LazyColumn +
    // horizontalScroll containers and their gesture arbitration
    // with the selection handler are gone; page geometry is
    // arithmetic over these offsets (PdfContinuousLayout).
    // Keyed by file as before, so a switch never carries the
    // previous PDF's offset into the next one.
    var scrollX by remember(file.id) { mutableFloatStateOf(0f) }
    var scrollY by remember(file.id) { mutableFloatStateOf(0f) }
    // Resume applies once, when document, page sizes and viewport
    // are all known; before that the derived current page must
    // not overwrite the saved page.
    var resumeApplied by remember(file.id) { mutableStateOf(false) }
    var sizesSettled by remember(file.id) { mutableStateOf(false) }
    val openGeneration = remember(file.id) { PdfOpenGeneration() }
    val focusRequester = remember { FocusRequester() }
    val findFocusRequester = remember { FocusRequester() }

    val pageCount = document?.pageCount ?: 0
    val documentKey = "${file.id}|v$annotationVersion|annot=$showAnnotations"
    val spreads = remember(pageCount, spreadMode) {
        PdfViewerMath.spreads(pageCount, spreadMode)
    }
    val spreadIndex = if (spreads.isEmpty()) 0 else {
        PdfViewerMath.spreadIndexForPage(spreads, currentPage).coerceAtLeast(0)
    }
    // Updated-state holders: the pointerInput(Unit) gesture
    // owner never restarts, so plain vals captured at first
    // composition (document == null, spreads empty) made paged
    // selection dead for the viewer's life (2026-12-24).
    val currentSpreads by rememberUpdatedState(spreads)
    val currentSpreadIndex by rememberUpdatedState(spreadIndex)
    val currentPageCount by rememberUpdatedState(pageCount)

    // ---- geometry helpers (composition-time, snapshot reads) ----

    fun rotatedSize(page: Int): PdfSizeF {
        val size = pageSizes.getOrNull(page) ?: return PdfSizeF(612f, 792f)
        return if (rotationQuarter % 2 != 0) {
            PdfSizeF(size.height, size.width)
        } else {
            size
        }
    }

    // Surround padding (2.1.16): fit/framed edges keep
    // this much grey visible, never flush under toolbar.
    fun pagePaddingPx(): Int =
        with(densityObj) { 12.dp.roundToPx() }

    /** Viewport size a fit mode may use: the real viewport
     * minus the surround padding on both sides. */
    fun fitViewportWidth(): Float =
        if (viewport.width <= 0) {
            0f
        } else {
            (viewport.width - pagePaddingPx() * 2)
                .coerceAtLeast(1).toFloat()
        }

    fun fitViewportHeight(): Float =
        if (viewport.height <= 0) {
            0f
        } else {
            (viewport.height - pagePaddingPx() * 2)
                .coerceAtLeast(1).toFloat()
        }

    fun scaleForPage(page: Int): Float {
        val size = rotatedSize(page)
        // Facing/book: both pages share the viewport width, so the
        // spread fits instead of each page running off both edges.
        val pagesAcross = if (continuous) {
            if (continuousDouble) 2 else 1
        } else {
            currentSpreads.firstOrNull { page in it }?.size ?: 1
        }
        val fit = PdfViewerMath.spreadFitScale(
            fitMode, size.width, size.height,
            fitViewportWidth(), fitViewportHeight(), dpiScale,
            pagesAcross = pagesAcross
        )
        return (fit * zoom).coerceAtLeast(0.01f)
    }

    fun displayFor(page: Int): Triple<Float, Int, Int> {
        val size = rotatedSize(page)
        val scale = scaleForPage(page)
        return Triple(
            scale,
            (size.width * scale).roundToInt().coerceAtLeast(1),
            (size.height * scale).roundToInt().coerceAtLeast(1)
        )
    }

    /** Continuous layout from the CURRENT zoom/fit/rotation/
     * viewport — recomputed on demand for actions, remembered in
     * the body for composition. */
    fun continuousLayoutNow(): PdfContinuousLayout =
        PdfContinuousLayout(
            pageSizes = (0 until currentPageCount).map { page ->
                val (_, pixelW, pixelH) = displayFor(page)
                PdfPageDisplaySize(pixelW, pixelH)
            },
            viewportWidth = viewport.width,
            viewportHeight = viewport.height,
            gapPx = pagePaddingPx(),
            paddingPx = pagePaddingPx(),
            columns = if (continuousDouble) 2 else 1
        )

    fun pagedLayoutFor(spread: List<Int>): PdfPagedSpreadLayout {
        return PdfPagedSpreadLayout(
            pageSizes = spread.map { page ->
                val (_, pixelW, pixelH) = displayFor(page)
                PdfPageDisplaySize(pixelW, pixelH)
            },
            viewportWidth = viewport.width,
            viewportHeight = viewport.height,
            gapPx = with(densityObj) { 16.dp.roundToPx() },
            paddingPx = pagePaddingPx()
        )
    }

    /** Paged spread geometry from the CURRENT zoom/fit — the
     * one offset arithmetic every paged surface reads (2.1.9). */
    fun pagedLayoutNow(): PdfPagedSpreadLayout =
        pagedLayoutFor(
            currentSpreads.getOrNull(currentSpreadIndex)
                ?: emptyList()
        )

    /**
     * Frame the paged spread from its top-left (2026-12-24):
     * pan = +maxPan puts the page top (and left) in view.
     * Centre framing (pan 0) cropped the first lines at fit
     * width / saved zoom until he zoomed out. Computed with
     * the TARGET spread + pages-across so a layout switch
     * frames correctly before recomposition catches up.
     */
    fun framePagedTopLeft(
        spread: List<Int> = currentSpreads
            .getOrNull(currentSpreadIndex) ?: emptyList(),
        pagesAcross: Int = spread.size.coerceAtLeast(1)
    ) {
        if (spread.isEmpty() || viewport.width <= 0) {
            panX = 0f
            panY = 0f
            return
        }
        val sizes = spread.map { page ->
            val size = rotatedSize(page)
            val fit = PdfViewerMath.spreadFitScale(
                fitMode, size.width, size.height,
                fitViewportWidth(),
                fitViewportHeight(), dpiScale,
                pagesAcross = pagesAcross
            )
            val scale = (fit * zoom).coerceAtLeast(0.01f)
            PdfPageDisplaySize(
                (size.width * scale).roundToInt()
                    .coerceAtLeast(1),
                (size.height * scale).roundToInt()
                    .coerceAtLeast(1)
            )
        }
        val layout = PdfPagedSpreadLayout(
            pageSizes = sizes,
            viewportWidth = viewport.width,
            viewportHeight = viewport.height,
            gapPx = with(densityObj) { 16.dp.roundToPx() },
            paddingPx = pagePaddingPx()
        )
        panX = layout.maxPanX
        panY = layout.maxPanY
    }

    /** Select/Hand disarm Screenshot (2026-12-24). */
    fun disarmScreenshot() {
        screenshotArmed = false
        screenshotReady = false
        rectSelection = null
    }

    fun currentTextPage(page: Int): PdfTextPage? =
        textPages[PdfTextModelKey.of(page, rotationQuarter)]

    // Small pill, short life, never queued: a new message replaces
    // the one on screen instead of lining up full-width bars.
    fun showToast(message: String) {
        toastJob[0]?.cancel()
        snackbarHostState.currentSnackbarData?.dismiss()
        toastJob[0] = scope.launch {
            val timer = launch {
                delay(PdfToastSpec.DURATION_MS)
                snackbarHostState.currentSnackbarData?.dismiss()
            }
            snackbarHostState.showSnackbar(
                message,
                duration = SnackbarDuration.Indefinite
            )
            timer.cancel()
        }
    }

    fun ensureTextPage(page: Int, background: Boolean = false) {
        val doc = document ?: return
        if (page !in 0 until doc.pageCount) return
        val key = PdfTextModelKey.of(page, rotationQuarter)
        if (textPages.containsKey(key)) return
        if (!textExtractionGate.tryStart(key)) return
        val rotation = rotationQuarter
        scope.launch {
            try {
                val extracted = withContext(Dispatchers.Default) {
                    doc.textPage(page, rotation, background)
                }
                if (extracted != null) {
                    textPages[key] = extracted
                    // Capped (memory rule): one model per
                    // page/rotation, keep the newest only. Zoom
                    // mints no copies.
                    while (textPages.size > 24) {
                        val eldest = textPages.keys.firstOrNull {
                            it != key
                        } ?: break
                        textPages.remove(eldest)
                    }
                    // A drag that finished before this model landed
                    // resolves now, exactly as if the model had
                    // been there at press time (2.1.7).
                    if (pendingSelectAll[0] == page) {
                        pendingSelectAll[0] = -1
                        pdfSelectAllRange(extracted.charCount)?.let {
                            setTextSelection(page, mapOf(page to it))
                        }
                    }
                    val pending = dragState.pendingSelection
                    if (pending != null && pending.first == page) {
                        dragState.pendingSelection = null
                        val range = pdfResolvePendingSelection(
                            pending.second, pending.third,
                            nearestCell = { x, y ->
                                extracted.nearestCell(x, y)
                            },
                            flowRange = { a, b ->
                                extracted.flowRange(a, b)
                            }
                        )
                        if (range != null) {
                            setTextSelection(page, mapOf(page to range))
                        } else if (extracted.isEmpty) {
                            showToast(
                                if (extracted.hasTextWithoutGeometry) {
                                    "This page's text has no " +
                                        "selectable positions — " +
                                        "Screenshot copies an area"
                                } else {
                                    "This page has no text layer " +
                                        "(scanned) — Ctrl+drag " +
                                        "copies an area"
                                }
                            )
                        }
                    }
                }
            } finally {
                textExtractionGate.finish(key)
            }
        }
    }

    // ---- state persistence ----

    // Built fresh at save time: scrolling moves offsets in the
    // layout phase without recomposing, so a snapshot cached in
    // composition could save a stale resume offset.
    fun currentSnapshot(): DocumentViewState {
        // Honest resume (2.1.12): page is the centre page the
        // indicator shows; firstVisiblePage + fraction is where
        // the viewport top actually rests. They differ mid-page.
        val resume = if (continuous && pageCount > 0) {
            continuousLayoutNow().resumeSnapshot(scrollY)
        } else {
            PdfResumeSnapshot(currentPage, 0f)
        }
        val paged = if (!continuous && pageCount > 0) {
            pagedLayoutNow()
        } else {
            null
        }
        val cont = if (continuous && pageCount > 0) {
            continuousLayoutNow()
        } else {
            null
        }
        return DocumentViewState(
        page = currentPage,
        firstVisiblePage = resume.firstVisiblePage,
        scrollOffsetPx = if (continuous) {
            continuousLayoutNow().offsetInFirstVisiblePage(scrollY)
        } else {
            0
        },
        scrollOffsetFraction = resume.offsetFraction,
        // Persist the invariant, never a fit x zoom product.
        zoom = PdfGear213.normalizedZoom(fitMode, zoom),
        panXFraction = paged?.let {
            if (it.maxPanX > 0f) {
                (panX / it.maxPanX).coerceIn(-1f, 1f)
            } else {
                0f
            }
        },
        panYFraction = paged?.let {
            if (it.maxPanY > 0f) {
                (panY / it.maxPanY).coerceIn(-1f, 1f)
            } else {
                0f
            }
        },
        scrollXFraction = cont?.let {
            if (it.maxScrollX > 0f) {
                (scrollX / it.maxScrollX).coerceIn(0f, 1f)
            } else {
                0f
            }
        },
        rotationQuarter = rotationQuarter,
        continuous = continuous,
        continuousDouble = continuousDouble,
        spreadMode = spreadMode.name,
        fitMode = fitMode.name,
        invertColours = invertColours,
        favorites = favorites,
        annotations = annotations
        )
    }

    LaunchedEffect(file.id) {
        snapshotFlow {
            listOf<Any?>(
                currentPage, zoom, rotationQuarter, continuous, continuousDouble, spreadMode.name,
                fitMode.name,
                invertColours, favorites, annotations,
                // Resume offset follows scrolling too (debounced
                // by the delay below, bucketed to whole pixels).
                if (continuous) scrollY.toInt() else 0,
                if (continuous) scrollX.toInt() else panX.toInt(),
                if (continuous) 0 else panY.toInt()
            )
        }.collectLatest {
            delay(600)
            // No write on open (2.1.12): persisting defaults
            // before the document/resume settle minted a saved
            // state that then overrode first-open framing and
            // could overwrite the real resume with page 0.
            if (document != null && resumeApplied) {
                stateStore.save(file.id, currentSnapshot())
            }
        }
    }
    val latestDocument by rememberUpdatedState(document)
    DisposableEffect(file.id) {
        onDispose {
            // A late open for this file must never paint after
            // the switch away from it.
            openGeneration.invalidate()
            if (latestDocument != null && resumeApplied) {
                stateStore.save(file.id, currentSnapshot())
            }
            runCatching { latestDocument?.close() }
            cache.clear()
        }
    }

    // ---- open the document ----

    LaunchedEffect(file.id, path) {
        focusRequester.requestFocus()
        opening = true
        sizesSettled = false
        openFailed = false
        openErrorMessage = null
        openStageText = pdfOpeningStageText(file.name, 0L, file.sizeBytes)
        val token = openGeneration.begin()
        // Fetched-size verification (2.1.12): a truncated preview
        // copy is named before the engine spins on it. The user's
        // own local file is exempt: its recorded size may be stale.
        val fetchedFile = File(path)
        val actualBytes = if (fetchedFile.isFile) {
            fetchedFile.length()
        } else {
            -1L
        }
        if (path != file.localPath &&
            pdfFetchedSizeVerdict(file.sizeBytes, actualBytes) ==
            PdfFetchedSizeVerdict.INCOMPLETE
        ) {
            SafeLog.w(
                "PdfViewer",
                "incomplete fetch expected=${file.sizeBytes} " +
                    "actual=$actualBytes name=${file.name}"
            )
            openErrorMessage = pdfIncompleteFetchMessage(
                file.sizeBytes, actualBytes.coerceAtLeast(0L)
            )
            openFailed = true
            opening = false
            return@LaunchedEffect
        }
        // Open with honest stage text while it waits (gate queue
        // or a large parse), and a hard named timeout instead of
        // an 18 s spinner into a generic failure.
        val openStartedMs = System.currentTimeMillis()
        val openDeferred = async(Dispatchers.IO) {
            com.drdisagree.teledrive.desktop.documents.pdfium
                .PdfiumDocument.openDetailed(path)
        }
        var outcome: com.drdisagree.teledrive.desktop.documents
            .pdfium.PdfOpenOutcome? = null
        while (outcome == null) {
            outcome = withTimeoutOrNull(1_000L) { openDeferred.await() }
            if (outcome == null) {
                val elapsed =
                    System.currentTimeMillis() - openStartedMs
                openStageText = pdfOpeningStageText(
                    file.name, elapsed, file.sizeBytes
                )
                if (elapsed > OPEN_TIMEOUT_MS) {
                    SafeLog.w(
                        "PdfViewer",
                        "open timeout afterMs=$elapsed " +
                            "size=${file.sizeBytes} name=${file.name}"
                    )
                    openErrorMessage =
                        "This PDF is taking too long to open " +
                            "(${file.name}). It may be damaged, " +
                            "or the PDF engine is busy. Try " +
                            "again, or open it in your PDF reader."
                    openFailed = true
                    opening = false
                    // The late open, if it ever lands, is closed
                    // unpublished: never paint after the timeout.
                    scope.launch {
                        runCatching { openDeferred.await() }
                            .getOrNull()?.document?.close()
                    }
                    return@LaunchedEffect
                }
            }
        }
        val finalOutcome = outcome ?: return@LaunchedEffect
        if (!openGeneration.isCurrent(token)) {
            runCatching { finalOutcome.document?.close() }
            return@LaunchedEffect
        }
        val opened = finalOutcome.document
        if (opened == null) {
            openErrorMessage = finalOutcome.error?.message
            openFailed = true
            opening = false
            return@LaunchedEffect
        }
        if (initialState.annotations.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                initialState.annotations.forEach {
                    opened.addAnnotation(it.toModel())
                }
            }
        }
        // Do not publish the document or clear opening until the
        // resume page's true size is known (2.1.12): publishing
        // first laid the page out at a guessed 612x792, then the
        // census landed and the page jumped/cut off.
        val resumePage = initialState.page
            .coerceIn(0, (opened.pageCount - 1).coerceAtLeast(0))
        openStageText = "Reading page sizes\u2026"
        val resumeSize = withContext(Dispatchers.IO) {
            opened.pageSizePoints(resumePage, background = false)
        }
        if (!openGeneration.isCurrent(token)) {
            runCatching { opened.close() }
            return@LaunchedEffect
        }
        if (resumeSize.width <= 0f || resumeSize.height <= 0f) {
            SafeLog.w(
                "PdfViewer",
                "resume page size unknown page=$resumePage " +
                    "name=${file.name}"
            )
            runCatching { opened.close() }
            openErrorMessage =
                "This PDF's pages could not be read. It may be " +
                    "damaged or incomplete. Download it again."
            openFailed = true
            opening = false
            return@LaunchedEffect
        }
        document = opened
        currentPage = resumePage
        // Sparse sizes: the resume page's true size, placeholders
        // elsewhere. Every layout consumer clamps/coerces over
        // these (PdfContinuousLayout, displayFor), so resume and
        // scrolling are safe before the census lands.
        pageSizes = List(opened.pageCount) { index ->
            if (index == resumePage) {
                resumeSize
            } else {
                com.drdisagree.teledrive.desktop.documents
                    .pdfium.PdfSizeF(612f, 792f)
            }
        }
        ensureTextPage(currentPage)
        // Opening clears as soon as the resume page's true size
        // is known and the document is published (guardian F2);
        // the full census continues in the background instead of
        // pinning the opening stage for up to SIZES_TIMEOUT_MS.
        opening = false
        scope.launch {
            val sizes = withTimeoutOrNull(SIZES_TIMEOUT_MS) {
                withContext(Dispatchers.IO) {
                    opened.pageSizesPoints()
                }
            }
            if (!openGeneration.isCurrent(token)) {
                return@launch
            }
            if (!sizes.isNullOrEmpty()) {
                // Anchor the continuous scroll by page+fraction
                // across the size swap: the absolute offset was
                // computed in placeholder space and would land
                // on a different page once true heights arrive.
                // Capture and re-apply in one Main-thread block
                // so no scroll event can interleave.
                val anchor = if (continuous && resumeApplied &&
                    document === opened
                ) {
                    continuousLayoutNow().resumeSnapshot(scrollY)
                } else {
                    null
                }
                pageSizes = sizes
                if (anchor != null) {
                    scrollY = continuousLayoutNow()
                        .scrollYForResume(anchor)
                }
            } else {
                // Timeout/empty census: the sparse sizes stand;
                // only the census state settles, opening already
                // cleared above.
                SafeLog.w(
                    "PdfViewer",
                    "page size census incomplete pages=" +
                        "${opened.pageCount} name=${file.name}"
                )
            }
            sizesSettled = true
        }
        // Outline loads beside the census, not behind it: a slow
        // census must not leave the outline panel empty.
        scope.launch {
            val loadedOutline = withContext(Dispatchers.IO) {
                opened.outline()
            }
            if (!openGeneration.isCurrent(token)) return@launch
            outline = loadedOutline
        }
    }

    LaunchedEffect(currentPage) {
        if (!pageFieldFocused) pageFieldText = (currentPage + 1).toString()
    }
    // Keep the current page's text model (and neighbours) ready so
    // a press anchors on a loaded model, not a pending one.
    LaunchedEffect(currentPage, document, rotationQuarter) {
        if (document == null) return@LaunchedEffect
        ensureTextPage(currentPage)
        // Neighbours warm in the background: they must never
        // queue ahead of the current page's render/text.
        ensureTextPage(currentPage - 1, background = true)
        ensureTextPage(currentPage + 1, background = true)
    }
    LaunchedEffect(findOpen) {
        if (findOpen) runCatching { findFocusRequester.requestFocus() }
    }
    LaunchedEffect(autoscrollAnchor) {
        if (autoscrollAnchor == null) return@LaunchedEffect
        while (autoscrollAnchor != null) {
            val anchor = autoscrollAnchor ?: break
            val dx = autoscrollPos.x - anchor.x
            val dy = autoscrollPos.y - anchor.y
            fun axisStep(delta: Float): Float =
                if (kotlin.math.abs(delta) > 12f) {
                    (delta - 12f * kotlin.math.sign(delta)) * 0.35f
                } else {
                    0f
                }
            val stepX = axisStep(dx)
            val stepY = axisStep(dy)
            if (stepX != 0f || stepY != 0f) {
                if (continuous) {
                    val layout = continuousLayoutNow()
                    scrollX = layout.clampScrollX(scrollX + stepX)
                    scrollY = layout.clampScrollY(scrollY + stepY)
                } else {
                    val layout = pagedLayoutNow()
                    panX = layout.clampPanX(panX - stepX)
                    panY = layout.clampPanY(panY - stepY)
                }
            }
            delay(16)
        }
    }
    // Pan belongs to one framing: a new page, rotation or mode
    // recentres. NOT fitMode (2.1.9): the first zoom notch
    // flips fit to CUSTOM and used to reset the pan the
    // cursor/centre anchor had just computed.
    LaunchedEffect(currentPage, rotationQuarter, continuous) {
        if (!suppressPanReset && resumeApplied) {
            // New page/rotation frames from the top, never
            // centre-cropped (2026-12-24). Before resume the
            // saved pan restore owns framing.
            framePagedTopLeft()
        }
    }

    // ---- navigation / zoom actions ----

    fun goToPage(page: Int) {
        if (pageCount <= 0) return
        if (screenshotArmed || screenshotReady) {
            screenshotArmed = false
            screenshotReady = false
            rectSelection = null
        }
        val target = page.coerceIn(0, pageCount - 1)
        currentPage = target
        if (continuous) {
            val layout = continuousLayoutNow()
            scrollY = layout.scrollYForPageTop(target)
            scrollX = layout.clampScrollX(scrollX)
        }
    }

    fun stepSpread(delta: Int) {
        if (screenshotArmed || screenshotReady) {
            screenshotArmed = false
            screenshotReady = false
            rectSelection = null
        }
        if (continuous) {
            val layout = continuousLayoutNow()
            scrollY = layout.clampScrollY(
                scrollY + delta * viewport.height * 0.9f
            )
            return
        }
        if (spreads.isEmpty()) return
        val next = (spreadIndex + delta).coerceIn(0, spreads.lastIndex)
        spreads.getOrNull(next)?.firstOrNull()?.let { currentPage = it }
    }

    fun applyZoom(newScale: Float, cursor: Offset? = null) {
        if (pageCount <= 0) return
        val oldScale = scaleForPage(currentPage)
        val clamped = newScale.coerceIn(0.05f, dpiScale * PdfGeometry.MAX_ZOOM)
        // Epsilon, not exact equality: a percent step that
        // lands on the current scale in Float must not flip
        // a fit mode to CUSTOM for no visible change.
        if (kotlin.math.abs(clamped - oldScale) < 0.0001f) return
        val ratio = clamped / oldScale
        if (!continuous) {
            fitMode = PdfFitMode.CUSTOM
            zoom = clamped / dpiScale
        }
        if (!continuous && viewport.width > 0) {
            // Cursor zoom keeps the cursor's page point; toolbar
            // /key zoom anchors the viewport centre (2.1.9).
            // Either way pan is then clamped to the new spread.
            if (cursor != null) {
                val cx = cursor.x - viewport.width / 2f
                val cy = cursor.y - viewport.height / 2f
                panX = pdfCursorZoomPan(cx, panX, ratio)
                panY = pdfCursorZoomPan(cy, panY, ratio)
            } else {
                panX = pdfCentreZoomPan(panX, ratio)
                panY = pdfCentreZoomPan(panY, ratio)
            }
            val layout = pagedLayoutNow()
            panX = layout.clampPanX(panX)
            panY = layout.clampPanY(panY)
        }
        if (continuous) {
            // Anchor the page point under the cursor (or viewport
            // centre) synchronously in the new layout — no launched
            // scroll coroutine racing the next drag or wheel notch.
            val cursorX = cursor?.x ?: (viewport.width / 2f)
            val cursorY = cursor?.y ?: (viewport.height / 2f)
            val anchor = continuousLayoutNow()
                .anchorAt(scrollX, scrollY, cursorX, cursorY)
            fitMode = PdfFitMode.CUSTOM
            zoom = clamped / dpiScale
            val (anchoredX, anchoredY) = continuousLayoutNow()
                .scrollForAnchor(anchor, cursorX, cursorY)
            scrollX = anchoredX
            scrollY = anchoredY
            return
        }
    }

    fun zoomStep(factor: Float, cursor: Offset? = null) =
        applyZoom(scaleForPage(currentPage) * factor, cursor)

    /** Toolbar/key zoom: 10-point steps on the percent grid. */
    fun zoomStepDirection(direction: Int, cursor: Offset? = null) {
        autoScrollRunning = false
        val current = PdfGeometry.zoomPercent(
            scaleForPage(currentPage), dpiScale
        )
        val next = PdfViewerMath.zoomStepPercent(current, direction)
        applyZoom(PdfGeometry.scaleForPercent(next, dpiScale), cursor)
    }

    /**
     * Actual size, landed deterministically first time (2.1.5:
     * "Actual size? Nope… Okay, it came, but what the hell?").
     * Changing only fit/zoom left the continuous scroll offset in
     * old-zoom pixels, so the page jumped away and the new size
     * seemed not to arrive until scrolling settled. One door for
     * the fit menu, the percent button and Ctrl+0: 100% AND the
     * current page re-anchored at its top, pan cleared.
     */
    fun actualSize() {
        fitMode = PdfFitMode.ACTUAL
        zoom = 1f
        if (!continuous) framePagedTopLeft()
        if (continuous && pageCount > 0) {
            val target = currentPage.coerceIn(0, pageCount - 1)
            scrollY = continuousLayoutNow().scrollYForPageTop(target)
            scrollX = 0f
        }
    }

    /** Fit modes re-anchor the same way, so no fit choice jumps. */
    fun applyFitMode(mode: PdfFitMode) {
        if (mode == PdfFitMode.ACTUAL) {
            actualSize()
            return
        }
        fitMode = mode
        zoom = 1f
        if (!continuous) framePagedTopLeft()
        if (continuous && pageCount > 0) {
            val target = currentPage.coerceIn(0, pageCount - 1)
            scrollY = continuousLayoutNow().scrollYForPageTop(target)
            scrollX = 0f
        }
    }

    fun resetZoomToFit() {
        // Ctrl+0 = actual size, the default framing (2.1.2 verdict).
        actualSize()
    }

    // ---- 2.1.13 PDFGear actions ----

    fun stopAutoScroll() {
        autoScrollRunning = false
    }

    /** Layout switch keeps the reader's page (never page 1). */
    fun applyLayoutChoice(choice: PdfLayoutChoice) {
        if (choice == PdfGear213.layoutChoice(
                continuous, spreadMode, continuousDouble
            )
        ) {
            return
        }
        // Pin the displayed percent across the switch: a fit
        // percent is derived from pages-across, so Single ->
        // Double used to jump 27% -> 104% with no zoom action.
        // The reader's chosen size wins; fit can be re-picked.
        val pinnedScale = if (pageCount > 0 &&
            fitMode != PdfFitMode.CUSTOM &&
            fitMode != PdfFitMode.ACTUAL
        ) {
            scaleForPage(currentPage)
        } else {
            null
        }
        val (newContinuous, newSpread, newDouble) =
            PdfGear213.layoutStateFor(choice)
        // Auto Scroll is continuous-only motion: switching to
        // a paged layout stops it instead of rolling offsets
        // behind the paged view.
        if (!newContinuous) stopAutoScroll()
        continuous = newContinuous
        spreadMode = newSpread
        continuousDouble = newDouble
        if (pinnedScale != null) {
            fitMode = PdfFitMode.CUSTOM
            zoom = PdfGear213.normalizedZoom(
                PdfFitMode.CUSTOM, pinnedScale / dpiScale
            )
        }
        if (newContinuous && pageCount > 0) {
            val layout = continuousLayoutNow()
            scrollY = layout.scrollYForPageTop(
                currentPage.coerceIn(0, pageCount - 1)
            )
            scrollX = 0f
        } else if (pageCount > 0) {
            val newSpreads = PdfViewerMath.spreads(
                pageCount, newSpread
            )
            val spread = newSpreads.firstOrNull {
                currentPage in it
            } ?: emptyList()
            framePagedTopLeft(spread, spread.size)
        }
    }

    fun currentLayoutChoice(): PdfLayoutChoice =
        PdfGear213.layoutChoice(continuous, spreadMode, continuousDouble)

    fun zoomToPercent(percent: Int) {
        stopAutoScroll()
        applyZoom(PdfGeometry.scaleForPercent(percent, dpiScale))
    }

    fun startAutoScroll(speed: PdfAutoScrollSpeed) {
        autoScrollSpeed = speed
        if (!continuous) {
            // Auto Scroll is a continuous-reading motion; land
            // on the same page in Continuous, then roll.
            applyLayoutChoice(
                if (spreadMode == PdfSpreadMode.FACING) {
                    PdfLayoutChoice.DOUBLE_CONTINUOUS
                } else {
                    PdfLayoutChoice.CONTINUOUS
                }
            )
        }
        autoScrollRunning = true
    }

    // Auto Scroll roll: frame-stepped, stops at the document
    // end. Wheel/drag/page keys pause it (handlers below).
    LaunchedEffect(autoScrollRunning, autoScrollSpeed) {
        if (!autoScrollRunning) return@LaunchedEffect
        var lastMs = System.currentTimeMillis()
        while (autoScrollRunning) {
            delay(16)
            val nowMs = System.currentTimeMillis()
            val frameMs = (nowMs - lastMs).toFloat()
                .coerceIn(1f, 100f)
            lastMs = nowMs
            val layout = continuousLayoutNow()
            if (PdfGear213.autoScrollAtEnd(scrollY, layout.maxScrollY)) {
                autoScrollRunning = false
                showToast("Auto Scroll finished — end of document")
                break
            }
            scrollY = layout.clampScrollY(
                scrollY + PdfGear213.autoScrollStepPx(
                    autoScrollSpeed, frameMs
                )
            )
        }
    }

    fun startSlideShow() {
        if (slideShow || pageCount <= 0) return
        stopAutoScroll()
        slideShowSaved[0] = PdfSlideShowSaved(
            page = currentPage,
            zoom = zoom,
            fitMode = fitMode,
            continuous = continuous,
            spreadMode = spreadMode,
            continuousDouble = continuousDouble,
            scrollX = scrollX,
            scrollY = scrollY,
            panX = panX,
            panY = panY,
            chromeVisible = chromeVisible,
            enteredFullscreen = fullscreen != null &&
                !fullscreen.isFullscreen()
        )
        slideShow = true
        chromeVisible = false
        continuous = false
        continuousDouble = false
        spreadMode = PdfSpreadMode.SINGLE
        fitMode = PdfFitMode.PAGE
        zoom = 1f
        panX = 0f
        panY = 0f
        if (slideShowSaved[0]?.enteredFullscreen == true) {
            fullscreen?.toggle(
                com.drdisagree.teledrive.desktop.ui
                    .FullscreenSource.BUTTON
            )
        }
    }

    fun exitSlideShow() {
        if (!slideShow) return
        slideShow = false
        val saved = slideShowSaved[0]
        slideShowSaved[0] = null
        if (saved != null) {
            suppressPanReset = true
            currentPage = saved.page
            zoom = saved.zoom
            fitMode = saved.fitMode
            continuous = saved.continuous
            spreadMode = saved.spreadMode
            continuousDouble = saved.continuousDouble
            panX = saved.panX
            panY = saved.panY
            chromeVisible = saved.chromeVisible
            scope.launch {
                delay(64)
                panX = saved.panX
                panY = saved.panY
                suppressPanReset = false
            }
            if (saved.continuous && pageCount > 0) {
                // Restore after the layout state lands: the
                // offsets were saved in that exact layout.
                // suppressContinuousLand stops the landing
                // effect racing this restore.
                suppressContinuousLand = true
                scope.launch {
                    delay(64)
                    val layout = continuousLayoutNow()
                    scrollX = layout.clampScrollX(saved.scrollX)
                    scrollY = layout.clampScrollY(saved.scrollY)
                    suppressContinuousLand = false
                }
            }
            if (saved.enteredFullscreen &&
                fullscreen?.isFullscreen() == true
            ) {
                fullscreen.toggle(
                    com.drdisagree.teledrive.desktop.ui
                        .FullscreenSource.BUTTON
                )
            }
        }
        runCatching { focusRequester.requestFocus() }
    }

    fun slideShowStep(delta: Int) {
        if (pageCount <= 0) return
        currentPage = (currentPage + delta)
            .coerceIn(0, pageCount - 1)
        panX = 0f
        panY = 0f
    }

    fun armScreenshot() {
        screenshotArmed = true
        screenshotReady = false
        rectSelection = null
        clearTextSelection()
        handPanMode = false
        showToast("Screenshot: drag a rectangle on the page")
    }

    fun cancelScreenshot() {
        screenshotArmed = false
        screenshotReady = false
        rectSelection = null
    }

    fun jumpToHit(index: Int) {
        val hit = findHits.getOrNull(index) ?: return
        currentHit = index
        goToPage(hit.page)
    }

    fun cycleHit(delta: Int) {
        if (findHits.isEmpty()) return
        jumpToHit(PdfViewerMath.cycleIndex(currentHit, delta, findHits.size))
    }

    // ---- find ----

    LaunchedEffect(findOpen, findQuery, document, rotationQuarter, findCaseSensitive, findWholeWord) {
        if (!findOpen) return@LaunchedEffect
        val doc = document ?: return@LaunchedEffect
        if (findQuery.isEmpty()) {
            findHits = emptyList()
            currentHit = -1
            findSearched = false
            return@LaunchedEffect
        }
        // As-you-type: short debounce, hits publish page by page so
        // the n/m count is live while a big document is still scanned.
        delay(120)
        findSearched = false
        val hits = mutableListOf<FindHit>()
        var anyText = false
        var jumped = false
        for (page in 0 until doc.pageCount) {
            val extracted = withContext(Dispatchers.Default) {
                doc.textPage(page, rotationQuarter, background = true)
            } ?: continue
            // Bounded like ensureTextPage (2.1.13): a find scan
            // over a 500-page book must not retain every page's
            // text model for the life of the viewer.
            val findKey = PdfTextModelKey.of(page, rotationQuarter)
            textPages[findKey] = extracted
            while (textPages.size > 24) {
                val eldest = textPages.keys.firstOrNull {
                    it != findKey
                } ?: break
                textPages.remove(eldest)
            }
            if (extracted.text.isNotEmpty()) anyText = true
            val pageHits = extracted.findAll(
                    findQuery, findCaseSensitive, findWholeWord
                ).map { FindHit(page, it) }
            if (pageHits.isNotEmpty()) {
                hits += pageHits
                findHits = hits.toList()
                if (!jumped) {
                    jumped = true
                    jumpToHit(0)
                }
            }
        }
        docHasText = anyText
        findHits = hits
        findSearched = true
        if (hits.isEmpty()) currentHit = -1
    }

    fun closeFind() {
        findOpen = false
        findHits = emptyList()
        currentHit = -1
        findSearched = false
        // Focus returns to the page so W/E and the other viewer keys
        // work again immediately (the reverse confusion in the
        // 2.1.2 verdict: outside the box switching did nothing).
        runCatching { focusRequester.requestFocus() }
    }

    // ---- selection actions ----

    /** Select all text on [page]; pending if its model is
     * still extracting, resolved on landing (2.1.9). */
    fun selectAllPage(page: Int) {
        if (page !in 0 until pageCount) return
        ensureTextPage(page)
        val textPage = currentTextPage(page)
        val range = textPage?.let { pdfSelectAllRange(it.charCount) }
        if (range != null) {
            setTextSelection(page, mapOf(page to range))
        } else if (textPage == null) {
            pendingSelectAll[0] = page
        } else {
            showToast("This page has no text layer (scanned)")
        }
    }

    fun annotateSelection(underline: Boolean) {
        // Every segment annotates (2.1.9 cross-page): one record
        // per page, toggled as a set — re-clicking the same
        // selection removes them all instead of stacking.
        val segments = selectionSegments.ifEmpty {
            val range = selectionRange ?: return
            mapOf(selectionPage to range)
        }
        val records = segments.entries.sortedBy { it.key }
            .mapNotNull { (page, range) ->
                val textPage = currentTextPage(page) ?: return@mapNotNull null
                val size = pageSizes.getOrNull(page)
                    ?: return@mapNotNull null
                val rects = textPage.rectsFor(range).map {
                    PdfViewerMath.fractionRectToPagePoints(
                        it, rotationQuarter, size.width, size.height
                    )
                }
                if (rects.isEmpty()) {
                    null
                } else {
                    PdfAnnotationRecord(
                        pageIndex = page,
                        rects = rects,
                        underline = underline,
                        colorArgb = if (underline) {
                            UNDERLINE_COLOR
                        } else {
                            HIGHLIGHT_COLOR
                        }
                    )
                }
            }
        if (records.isEmpty()) return
        val doc = document ?: return
        val existing = records.map { record ->
            val index = PdfAnnotationToggle.matchIndex(
                annotations.map { it.toModel() }, record
            )
            if (index >= 0) annotations[index] else null
        }
        if (existing.all { it != null }) {
            val removing = existing.filterNotNull()
            scope.launch {
                var ok = true
                for (item in removing) {
                    ok = withContext(Dispatchers.IO) {
                        doc.removeAnnotation(item.toModel())
                    } && ok
                }
                if (ok) {
                    annotations = annotations - removing.toSet()
                    annotationVersion++
                    clearTextSelection()
                    pushUndo {
                        scope.launch {
                            for (item in removing) {
                                withContext(Dispatchers.IO) {
                                    doc.addAnnotation(item.toModel())
                                }
                            }
                            annotations = annotations + removing
                            annotationVersion++
                        }
                    }
                }
            }
            return
        }
        scope.launch {
            val saved = mutableListOf<SerializablePdfAnnotation>()
            for ((record, already) in records.zip(existing)) {
                if (already != null) continue
                val ok = withContext(Dispatchers.IO) {
                    doc.addAnnotation(record)
                }
                if (ok) saved += SerializablePdfAnnotation.fromModel(record)
            }
            if (saved.isNotEmpty()) {
                annotations = annotations + saved
                annotationVersion++
                clearTextSelection()
                pushUndo {
                    scope.launch {
                        for (item in saved) {
                            withContext(Dispatchers.IO) {
                                doc.removeAnnotation(item.toModel())
                            }
                        }
                        annotations = annotations - saved.toSet()
                        annotationVersion++
                    }
                }
            }
        }
    }

    fun copySelection() {
        // Cross-page: segment texts in reading order, reflowed
        // as one passage (2.1.9).
        val segments = selectionSegments.ifEmpty {
            val range = selectionRange ?: return
            mapOf(selectionPage to range)
        }
        val text = PdfTextPage.reflow(
            segments.entries.sortedBy { it.key }
                .mapNotNull { (page, range) ->
                    currentTextPage(page)?.textFor(range)
                }
                .joinToString("\n")
        )
        if (text.isNotEmpty()) {
            clipboard.setText(AnnotatedString(text))
            scope.launch {
                showToast(getString(DesktopRes.string.pdf_copied))
            }
        }
    }

    fun annotatedCopyName(): String =
        file.name.substringBeforeLast('.', file.name) + " (annotated).pdf"

    /**
     * Sharp screenshot render (2.1.13): the page re-renders at
     * max(current zoom, 200%) bounded, then crops — never a
     * blurry screen grab, and a fit-zoom crop of a scanned page
     * stays readable. Null on any failure (named by caller).
     */
    suspend fun renderRectImage(): java.awt.image.BufferedImage? {
        val doc = document ?: return null
        val rect = rectSelection ?: return null
        val page = rectPage
        if (page < 0 || !PdfGear213.isUsableScreenshotRect(rect)) {
            return null
        }
        val size = rotatedSize(page)
        val renderScale = PdfGear213.screenshotRenderScale(
            currentScale = scaleForPage(page),
            dpiScale = dpiScale,
            pageWidthPoints = size.width,
            pageHeightPoints = size.height
        )
        val pixelW = (size.width * renderScale).toInt()
            .coerceAtLeast(1)
        val pixelH = (size.height * renderScale).toInt()
            .coerceAtLeast(1)
        return withContext(Dispatchers.IO) {
            runCatching {
                val rendered = doc.render(
                    PdfRenderRequest(
                        pageIndex = page,
                        pixelWidth = pixelW,
                        pixelHeight = pixelH,
                        rotationQuarter = rotationQuarter,
                        renderAnnotations = true
                    )
                ) { false } ?: return@runCatching null
                val crop = PdfGear213.screenshotCropPx(
                    rect, pixelW, pixelH
                )
                val image = java.awt.image.BufferedImage(
                    crop.w, crop.h,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB
                )
                for (y in 0 until crop.h) {
                    for (x in 0 until crop.w) {
                        val at = ((crop.y + y) * pixelW +
                            (crop.x + x)) * 4
                        val b = rendered.bgra[at].toInt() and 0xFF
                        val g = rendered.bgra[at + 1].toInt() and 0xFF
                        val r = rendered.bgra[at + 2].toInt() and 0xFF
                        image.setRGB(
                            x, y,
                            (0xFF shl 24) or (r shl 16) or
                                (g shl 8) or b
                        )
                    }
                }
                image
            }.getOrNull()
        }
    }

    fun copyRectAsImage() {
        scope.launch {
            val image = renderRectImage()
            val ok = image != null && withContext(Dispatchers.IO) {
                runCatching {
                    val transferable = object :
                        java.awt.datatransfer.Transferable {
                        override fun getTransferDataFlavors() =
                            arrayOf(
                                java.awt.datatransfer.DataFlavor
                                    .imageFlavor
                            )
                        override fun isDataFlavorSupported(
                            flavor: java.awt.datatransfer.DataFlavor?
                        ) = flavor == java.awt.datatransfer.DataFlavor
                            .imageFlavor
                        override fun getTransferData(
                            flavor: java.awt.datatransfer.DataFlavor?
                        ): Any = image
                    }
                    java.awt.Toolkit.getDefaultToolkit()
                        .systemClipboard
                        .setContents(transferable, null)
                    true
                }.getOrDefault(false)
            }
            if (ok) {
                screenshotReady = false
                rectSelection = null
            }
            showToast(
                if (ok) {
                    "Screenshot copied as image"
                } else {
                    "Could not copy that area"
                }
            )
        }
    }

    fun saveRectAsPng() {
        scope.launch {
            val image = renderRectImage()
            if (image == null) {
                showToast("Could not save that area")
                return@launch
            }
            val base = file.name.substringBeforeLast('.', file.name)
            val suggested = "$base page ${rectPage + 1}.png"
            val target = withContext(Dispatchers.IO) {
                val picked = com.drdisagree.teledrive.desktop.ui
                    .WindowsFolderDialog.saveFile(
                        owner = null,
                        extensions = setOf("png"),
                        startDirectory = null,
                        suggestedName = suggested
                    )?.firstOrNull()
                if (picked != null) {
                    java.io.File(picked)
                } else if (System.getProperty("os.name")
                        .orEmpty().lowercase().contains("win")
                ) {
                    null // Windows dialog cancelled: stay cancelled
                } else {
                    var chosen: java.io.File? = null
                    javax.swing.SwingUtilities.invokeAndWait {
                        val dialog = java.awt.FileDialog(
                            null as java.awt.Frame?,
                            "Save screenshot",
                            java.awt.FileDialog.SAVE
                        )
                        dialog.file = suggested
                        dialog.isVisible = true
                        val name = dialog.file
                        if (name != null) {
                            chosen = java.io.File(dialog.directory, name)
                        }
                    }
                    chosen
                }
            } ?: return@launch
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val out = if (target.name.lowercase()
                            .endsWith(".png")
                    ) {
                        target
                    } else {
                        java.io.File(
                            target.parentFile, target.name + ".png"
                        )
                    }
                    javax.imageio.ImageIO.write(image, "png", out)
                }.getOrDefault(false)
            }
            if (ok) {
                screenshotReady = false
                rectSelection = null
            }
            showToast(
                if (ok) {
                    "Screenshot saved as PNG"
                } else {
                    "Could not save that area"
                }
            )
        }
    }

    fun saveAnnotatedCopy() {
        val doc = document ?: return
        scope.launch {
            val base = file.name.substringBeforeLast('.', file.name)
            // Unique staging path per copy: a second annotated copy
            // must never overwrite the local file an earlier row
            // still points at while its upload is pending.
            val staging = File(
                System.getProperty("java.io.tmpdir"),
                "td-annotated-" + java.util.UUID.randomUUID()
            ).apply { mkdirs() }
            val target = File(staging, annotatedCopyName())
            val ok = withContext(Dispatchers.IO) { doc.saveCopyTo(target) }
            if (ok) {
                onUploadCopy(target)
                showToast(getString(DesktopRes.string.pdf_annotated_uploading))
            } else {
                showToast(getString(DesktopRes.string.pdf_annotated_save_failed))
            }
        }
    }

    // ---- root ----

    // Escape ladder (spec order): find -> selection/menu ->
    // screenshot -> auto-scroll -> slide show -> save dialog,
    // then fullscreen/back. One function for both the key
    // handler and the fullscreen host, so they cannot drift.
    fun handlePdfEscape(): Boolean = when {
        findOpen -> {
            closeFind()
            true
        }
        menuAt != null || selectionRange != null -> {
            menuAt = null
            clearTextSelection()
            true
        }
        screenshotArmed || screenshotReady ||
            rectSelection != null -> {
            cancelScreenshot()
            true
        }
        autoScrollRunning || autoscrollAnchor != null -> {
            stopAutoScroll()
            autoscrollAnchor = null
            true
        }
        slideShow -> {
            exitSlideShow()
            true
        }
        saveCopyConfirm -> {
            saveCopyConfirm = false
            true
        }
        else -> false
    }
    val pdfEscapeHandler by rememberUpdatedState { handlePdfEscape() }
    // Switching files mid-Slide-Show (W/E, sibling pills)
    // disposes this viewer: never strand the window in a
    // fullscreen Slide Show entered (bug hunt, 2.1.13).
    val latestSlideShow by rememberUpdatedState(slideShow)
    DisposableEffect(file.id) {
        onDispose {
            if (latestSlideShow &&
                slideShowSaved[0]?.enteredFullscreen == true &&
                fullscreen?.isFullscreen() == true
            ) {
                fullscreen.toggle(
                    com.drdisagree.teledrive.desktop.ui
                        .FullscreenSource.BUTTON
                )
            }
        }
    }
    DisposableEffect(fullscreen) {
        val unregister = fullscreen?.registerEscapeHandler {
            pdfEscapeHandler()
        }
        onDispose { unregister?.invoke() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                // Slide Show keys own the keyboard while presenting.
                if (slideShow && event.type == KeyEventType.KeyDown) {
                    when {
                        event.key == Key.Escape -> {
                            handlePdfEscape()
                            return@onPreviewKeyEvent true
                        }
                        event.key == Key.Spacebar ||
                            event.key == Key.PageDown ||
                            event.key == Key.DirectionRight ||
                            event.key == Key.DirectionDown -> {
                            slideShowStep(
                                if (event.isShiftPressed) -1 else 1
                            )
                            return@onPreviewKeyEvent true
                        }
                        event.key == Key.PageUp ||
                            event.key == Key.DirectionLeft ||
                            event.key == Key.DirectionUp -> {
                            slideShowStep(-1)
                            return@onPreviewKeyEvent true
                        }
                        event.key == Key.MoveHome -> {
                            slideShowStep(-pageCount)
                            return@onPreviewKeyEvent true
                        }
                        event.key == Key.MoveEnd -> {
                            slideShowStep(pageCount)
                            return@onPreviewKeyEvent true
                        }
                        else -> return@onPreviewKeyEvent true
                    }
                }
                if (slideShow) return@onPreviewKeyEvent true
                // Space held = drag-pan (2.1.9); a space tap with
                // no drag still pages, on release.
                if (event.key == Key.Spacebar &&
                    ((!findFieldFocused && !pageFieldFocused) ||
                        (spaceHeld &&
                            event.type == KeyEventType.KeyUp))
                ) {
                    if (event.type == KeyEventType.KeyDown) {
                        if (!spaceHeld) {
                            spaceHeld = true
                            spaceDragged[0] = false
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (event.type == KeyEventType.KeyUp) {
                        val wasHeld = spaceHeld
                        spaceHeld = false
                        if (wasHeld && !spaceDragged[0]) {
                            stepSpread(
                                if (event.isShiftPressed) -1 else 1
                            )
                        }
                        spaceDragged[0] = false
                        return@onPreviewKeyEvent wasHeld
                    }
                }
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (event.isCtrlPressed && event.key == Key.F) {
                    chromeVisible = true
                    findOpen = true
                    return@onPreviewKeyEvent true
                }
                if (event.key == Key.Escape) {
                    if (handlePdfEscape()) {
                        return@onPreviewKeyEvent true
                    }
                }
                // Page keys pause Auto Scroll (reader took over).
                if (autoScrollRunning && event.key in setOf(
                        Key.PageDown, Key.PageUp, Key.DirectionDown,
                        Key.DirectionUp, Key.DirectionLeft,
                        Key.DirectionRight, Key.MoveHome, Key.MoveEnd
                    )
                ) {
                    stopAutoScroll()
                }
                if (event.key == Key.F3) {
                    cycleHit(if (event.isShiftPressed) -1 else 1)
                    return@onPreviewKeyEvent true
                }
                if (findFieldFocused || pageFieldFocused) return@onPreviewKeyEvent false
                if (event.key == Key.F && !event.isCtrlPressed &&
                    !event.isAltPressed
                ) {
                    fullscreen?.toggle(
                        com.drdisagree.teledrive.desktop.ui
                            .FullscreenSource.F_KEY
                    )
                    return@onPreviewKeyEvent fullscreen != null
                }
                if (event.isCtrlPressed && event.key == Key.Z) {
                    performUndo()
                    return@onPreviewKeyEvent true
                }
                if (event.isCtrlPressed && event.key == Key.A) {
                    selectAllPage(currentPage)
                    return@onPreviewKeyEvent true
                }
                if (event.isCtrlPressed && event.key == Key.C) {
                    copySelection()
                    return@onPreviewKeyEvent true
                }
                when (event.key) {
                    Key.PageDown -> {
                        stepSpread(1)
                        true
                    }

                    Key.PageUp -> {
                        stepSpread(-1)
                        true
                    }

                    Key.DirectionDown -> {
                        if (continuous) {
                            val layout = continuousLayoutNow()
                            scrollY = layout.clampScrollY(scrollY + 120f)
                        } else {
                            stepSpread(1)
                        }
                        true
                    }

                    Key.DirectionUp -> {
                        if (continuous) {
                            val layout = continuousLayoutNow()
                            scrollY = layout.clampScrollY(scrollY - 120f)
                        } else {
                            stepSpread(-1)
                        }
                        true
                    }

                    Key.DirectionRight -> {
                        if (continuous) {
                            val layout = continuousLayoutNow()
                            scrollX = layout.clampScrollX(scrollX + 120f)
                        } else {
                            stepSpread(1)
                        }
                        true
                    }

                    Key.DirectionLeft -> {
                        if (continuous) {
                            val layout = continuousLayoutNow()
                            scrollX = layout.clampScrollX(scrollX - 120f)
                        } else {
                            stepSpread(-1)
                        }
                        true
                    }

                    Key.MoveHome -> {
                        goToPage(0)
                        true
                    }

                    Key.MoveEnd -> {
                        goToPage(pageCount - 1)
                        true
                    }

                    Key.Equals, Key.NumPadAdd -> {
                        zoomStepDirection(1)
                        true
                    }

                    Key.Minus, Key.NumPadSubtract -> {
                        zoomStepDirection(-1)
                        true
                    }

                    Key.H -> {
                        chromeVisible = !chromeVisible
                        true
                    }

                    Key.A -> {
                        if (selectionRange != null) annotateSelection(underline = false)
                        selectionRange != null
                    }

                    Key.U -> {
                        if (selectionRange != null) annotateSelection(underline = true)
                        selectionRange != null
                    }

                    Key.Zero -> {
                        if (event.isCtrlPressed) {
                            resetZoomToFit()
                            true
                        } else {
                            false
                        }
                    }

                    else -> false
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Slim chrome, hideable for reading space (H or the
            // hide button; a small floating button brings it back).
            if (chromeVisible) {
            // Sibling documents: a scrollable pill row WITH a
            // visible scrollbar when it overflows, so pills running
            // off the right edge read as scrollable, not clipped.
            if (folderDocuments.size > 1) {
                val siblingScroll = rememberScrollState()
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(siblingScroll)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        folderDocuments.forEach { docFile ->
                            FilterChip(
                                modifier = Modifier
                                    .widthIn(max = 220.dp),
                                selected = docFile.id == file.id,
                                onClick = { onOpenDocument(docFile) },
                                label = {
                                    Text(
                                        text = docFile.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                    if (siblingScroll.maxValue > 0) {
                        HorizontalScrollbar(
                            adapter = rememberScrollbarAdapter(
                                siblingScroll
                            ),
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = 8.dp)
                        )
                    }
                }
            }

            // ---- toolbar (2.1.7) ----
            // No horizontal-scroll strip wider than the window (the
            // clipped "Save annotated…" of 2.1.6): groups that do
            // not fit move into the More menu. Page nav, the zoom
            // cluster with its labelled 100% reset, and More are
            // always in the row; alignment is fixed-height groups.
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val hasSave = showSaveAnnotatedCopy &&
                    annotations.isNotEmpty()
                // Measured group widths feed the plan: groups
                // report their true laid-out width below, so
                // overflow is decided from the real row.
                val measuredWidths = remember {
                    mutableStateMapOf<PdfToolbarGroup, Int>()
                }
                val plan = pdfToolbarPlan(
                    maxWidth.value.toInt(),
                    hasFullscreen = fullscreen != null,
                    hasSave = hasSave,
                    measuredWidthsDp = measuredWidths.toMap()
                )
                var moreMenuOpen by remember { mutableStateOf(false) }
                val toolbarWidthDp = maxWidth.value
                val displayPercent = PdfGear213.displayPercent(
                    fitMode = fitMode,
                    zoom = zoom,
                    scale = scaleForPage(currentPage),
                    dpiScale = dpiScale,
                    viewportKnown = viewport.width > 0 &&
                        viewport.height > 0,
                    pageSizeKnown = document != null &&
                        pageSizes.isNotEmpty()
                )
                fun measured(group: PdfToolbarGroup): Modifier =
                    Modifier.onSizeChanged { size ->
                        val dp = with(densityObj) {
                            size.width.toDp().value.toInt()
                        }
                        if (dp > 0 &&
                            measuredWidths[group] != dp
                        ) {
                            measuredWidths[group] = dp
                        }
                    }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (PdfToolbarGroup.PANELS in plan.inRow) {
                        // Segmented panel tabs: real buttons with a
                        // selected state, not orange text links.
                        Row(
                            modifier = Modifier
                                .then(
                                    measured(
                                        PdfToolbarGroup.PANELS
                                    )
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme
                                            .outlineVariant
                                    ),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            PdfPanelTabButton(
                                text = stringResource(
                                    DesktopRes.string.pdf_outline
                                ),
                                selected = panelTab == PanelTab.OUTLINE
                            ) {
                                panelTab = if (
                                    panelTab == PanelTab.OUTLINE
                                ) {
                                    null
                                } else {
                                    PanelTab.OUTLINE
                                }
                            }
                            PdfPanelTabButton(
                                text = stringResource(
                                    DesktopRes.string.pdf_pages
                                ),
                                selected = panelTab == PanelTab.PAGES
                            ) {
                                panelTab = if (
                                    panelTab == PanelTab.PAGES
                                ) {
                                    null
                                } else {
                                    PanelTab.PAGES
                                }
                            }
                            PdfPanelTabButton(
                                text = stringResource(
                                    DesktopRes.string.pdf_favorites
                                ),
                                selected = panelTab == PanelTab.FAVORITES
                            ) {
                                panelTab = if (
                                    panelTab == PanelTab.FAVORITES
                                ) {
                                    null
                                } else {
                                    PanelTab.FAVORITES
                                }
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    // Page navigation: fixed-size box, same height
                    // as every other group.
                    TooltipIconButton(
                        tooltip = stringResource(
                            DesktopRes.string.pdf_previous_page
                        ),
                        onClick = { stepSpread(-1) },
                        enabled = if (continuous) {
                            true
                        } else {
                            spreadIndex > 0
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(
                                DesktopRes.string.pdf_previous_page
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(36.dp)
                            .border(
                                BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant
                                ),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicTextField(
                            value = pageFieldText,
                            onValueChange = {
                                pageFieldText = it.filter { ch ->
                                    ch.isDigit()
                                }.take(6)
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium
                                .copy(
                                    color = MaterialTheme.colorScheme
                                        .onSurface,
                                    textAlign = TextAlign.Center
                                ),
                            cursorBrush = SolidColor(
                                MaterialTheme.colorScheme.primary
                            ),
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(onGo = {
                                pageFieldText.toIntOrNull()
                                    ?.let { goToPage(it - 1) }
                            }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged {
                                    pageFieldFocused = it.isFocused
                                    if (!it.isFocused) {
                                        pageFieldText =
                                            (currentPage + 1)
                                                .toString()
                                    }
                                }
                                .reportTextInputFocus()
                                .onPreviewKeyEvent { event ->
                                    if (event.type ==
                                        KeyEventType.KeyDown &&
                                        (event.key == Key.Enter ||
                                            event.key == Key.NumPadEnter)
                                    ) {
                                        pageFieldText.toIntOrNull()
                                            ?.let { goToPage(it - 1) }
                                        true
                                    } else {
                                        false
                                    }
                                }
                        )
                    }
                    if (toolbarWidthDp >= 560f) {
                        Text(
                            text = if (pageCount > 0) {
                                stringResource(
                                    DesktopRes.string.pdf_page_of,
                                    pageCount
                                )
                            } else {
                                ""
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1
                        )
                    }
                    TooltipIconButton(
                        tooltip = stringResource(
                            DesktopRes.string.pdf_next_page
                        ),
                        onClick = { stepSpread(1) },
                        enabled = if (continuous) {
                            true
                        } else {
                            spreadIndex < spreads.lastIndex
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(
                                DesktopRes.string.pdf_next_page
                            )
                        )
                    }
                    // Distribution: panels/nav left, layout
                    // centre, tools right — leftover width is
                    // shared, never one empty strip (2026-12-24).
                    Spacer(Modifier.weight(1f))
                    if (PdfToolbarGroup.LAYOUT in plan.inRow) {
                        // Layout segments: one per layout
                        // choice, exactly one lit.
                        Row(
                            modifier = Modifier
                                .then(
                                    measured(
                                        PdfToolbarGroup.LAYOUT
                                    )
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme
                                            .outlineVariant
                                    ),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(2.dp),
                            horizontalArrangement =
                                Arrangement.spacedBy(2.dp),
                            verticalAlignment =
                                Alignment.CenterVertically
                        ) {
                            // Exactly one segment lit: the
                            // layout enum itself (2026-12-24).
                            // Single+Continuous both-lit and
                            // dead lit buttons are gone; Book
                            // is a segment too, not menu-only.
                            PdfLayoutChoice.entries.forEach {
                                choice ->
                                PdfPanelTabButton(
                                    text = when (choice) {
                                        PdfLayoutChoice
                                            .DOUBLE_CONTINUOUS ->
                                            "Double+Cont."
                                        else -> choice.label
                                    },
                                    selected = PdfGear213
                                        .layoutSegmentSelected(
                                            currentLayoutChoice(),
                                            choice
                                        )
                                ) {
                                    applyLayoutChoice(choice)
                                }
                            }
                            Box {
                                var layoutMenuOpen by remember {
                                    mutableStateOf(false)
                                }
                                TooltipIconButton(
                                    tooltip = "All layouts",
                                    onClick = {
                                        layoutMenuOpen = true
                                    }
                                ) {
                                    Icon(
                                        Icons.Filled.ArrowDropDown,
                                        contentDescription =
                                            "All layouts"
                                    )
                                }
                                DropdownMenu(
                                    expanded = layoutMenuOpen,
                                    onDismissRequest = {
                                        layoutMenuOpen = false
                                    }
                                ) {
                                    PdfLayoutChoice.entries
                                        .forEach { choice ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(choice.label)
                                                },
                                                leadingIcon = {
                                                    if (choice ==
                                                        currentLayoutChoice()
                                                    ) {
                                                        Icon(
                                                            Icons.Filled
                                                                .Check,
                                                            contentDescription =
                                                                null
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    applyLayoutChoice(
                                                        choice
                                                    )
                                                    layoutMenuOpen =
                                                        false
                                                }
                                            )
                                        }
                                }
                            }
                        }
                    }
                    if (PdfToolbarGroup.FIT in plan.inRow) {
                        Box {
                            var fitMenuOpen by remember {
                                mutableStateOf(false)
                            }
                            PdfToolbarTextButton(
                                text = stringResource(
                                    when (fitMode) {
                                        PdfFitMode.PAGE -> DesktopRes.string
                                            .pdf_fit_page
                                        PdfFitMode.WIDTH,
                                        PdfFitMode.CONTENT ->
                                            DesktopRes.string.pdf_fit_width
                                        PdfFitMode.HEIGHT ->
                                            DesktopRes.string.pdf_fit_height
                                        PdfFitMode.ACTUAL ->
                                            DesktopRes.string.pdf_fit_actual
                                        PdfFitMode.CUSTOM ->
                                            DesktopRes.string.pdf_fit_custom
                                    }
                                )
                            ) { fitMenuOpen = true }
                            DropdownMenu(
                                expanded = fitMenuOpen,
                                onDismissRequest = { fitMenuOpen = false }
                            ) {
                                val modes = listOf(
                                    PdfFitMode.PAGE to
                                        DesktopRes.string.pdf_fit_page,
                                    PdfFitMode.WIDTH to
                                        DesktopRes.string.pdf_fit_width,
                                    PdfFitMode.HEIGHT to
                                        DesktopRes.string.pdf_fit_height,
                                    PdfFitMode.ACTUAL to
                                        DesktopRes.string.pdf_fit_actual
                                )
                                modes.forEach { (mode, label) ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(stringResource(label))
                                        },
                                        onClick = {
                                            applyFitMode(mode)
                                            fitMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    // Zoom cluster: the % opens PDFGear presets
                    // + fit choices (2.1.13); reset stays labelled
                    // and always reachable.
                    Row(
                        modifier = Modifier
                            .then(measured(PdfToolbarGroup.ZOOM))
                            .border(
                                BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant
                                ),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TooltipIconButton(
                            tooltip = stringResource(
                                DesktopRes.string.image_zoom_out
                            ),
                            onClick = { zoomStepDirection(-1) }
                        ) {
                            Icon(
                                Icons.Filled.Remove,
                                contentDescription = stringResource(
                                    DesktopRes.string.image_zoom_out
                                )
                            )
                        }
                        PdfZoomPercentButton(
                            percent = displayPercent,
                            fitMode = fitMode,
                            onPreset = { zoomToPercent(it) },
                            onFit = { applyFitMode(it) }
                        )
                        TooltipIconButton(
                            tooltip = stringResource(
                                DesktopRes.string.image_zoom_in
                            ),
                            onClick = { zoomStepDirection(1) }
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = stringResource(
                                    DesktopRes.string.image_zoom_in
                                )
                            )
                        }
                        // Reset hides below 760dp so the core
                        // row fits the 480dp minimum window;
                        // Actual size stays in the % menu.
                        if (toolbarWidthDp >= 760f) {
                            PdfToolbarTextButton(
                                text = "Reset 100%",
                                enabled = fitMode !=
                                    PdfFitMode.ACTUAL || zoom != 1f
                            ) { actualSize() }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    // Select | Hand pair (PDFGear, 2.1.13):
                    // tinted segment is the state, reverse path
                    // is clicking the other segment. Below 560dp
                    // the pair lives in More (HOLD-2).
                    if (PdfToolbarGroup.TOOLS in plan.inRow) Row(
                        modifier = Modifier
                            .then(measured(PdfToolbarGroup.TOOLS))
                            .border(
                                BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme
                                        .outlineVariant
                                ),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(2.dp),
                        horizontalArrangement =
                            Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TooltipIconButton(
                            tooltip = "Select tool — drag to " +
                                "select text",
                            onClick = {
                                handPanMode = false
                                disarmScreenshot()
                            }
                        ) {
                            Icon(
                                Icons.Filled.TextFields,
                                contentDescription = "Select tool",
                                tint = if (!handPanMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                }
                            )
                        }
                        TooltipIconButton(
                            tooltip = if (handPanMode) {
                                "Hand tool on — drag to pan " +
                                    "(space+drag / right-drag " +
                                    "also pan)"
                            } else {
                                "Hand tool — drag to pan at " +
                                    "zoom (or hold Space, or " +
                                    "right-drag)"
                            },
                            onClick = {
                                handPanMode = true
                                disarmScreenshot()
                            }
                        ) {
                            Icon(
                                Icons.Filled.PanTool,
                                contentDescription = "Hand tool",
                                tint = if (handPanMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                }
                            )
                        }
                    }
                    if (PdfToolbarGroup.SCREENSHOT in plan.inRow) {
                        TooltipIconButton(
                            tooltip = "Screenshot — drag a " +
                                "rectangle, then copy or save PNG",
                            onClick = { armScreenshot() }
                        ) {
                            Icon(
                                Icons.Filled.Crop,
                                contentDescription = "Screenshot",
                                tint = if (screenshotArmed) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                }
                            )
                        }
                    }
                    if (PdfToolbarGroup.AUTOSCROLL in plan.inRow) {
                        Box {
                            var autoScrollMenuOpen by remember {
                                mutableStateOf(false)
                            }
                            TooltipIconButton(
                                tooltip = if (autoScrollRunning) {
                                    "Auto Scroll on — click to stop"
                                } else {
                                    "Auto Scroll"
                                },
                                onClick = {
                                    if (autoScrollRunning) {
                                        stopAutoScroll()
                                    } else {
                                        autoScrollMenuOpen = true
                                    }
                                }
                            ) {
                                Icon(
                                    if (autoScrollRunning) {
                                        Icons.Filled.Pause
                                    } else {
                                        Icons.Filled.SwapVert
                                    },
                                    contentDescription = "Auto Scroll",
                                    tint = if (autoScrollRunning) {
                                        MaterialTheme.colorScheme
                                            .primary
                                    } else {
                                        MaterialTheme.colorScheme
                                            .onSurfaceVariant
                                    }
                                )
                            }
                            DropdownMenu(
                                expanded = autoScrollMenuOpen,
                                onDismissRequest = {
                                    autoScrollMenuOpen = false
                                }
                            ) {
                                PdfAutoScrollSpeed.entries
                                    .forEach { speed ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "Auto Scroll: " +
                                                        speed.label
                                                )
                                            },
                                            leadingIcon = {
                                                if (speed ==
                                                    autoScrollSpeed
                                                ) {
                                                    Icon(
                                                        Icons.Filled
                                                            .Check,
                                                        contentDescription =
                                                            null
                                                    )
                                                }
                                            },
                                            onClick = {
                                                autoScrollMenuOpen =
                                                    false
                                                startAutoScroll(speed)
                                            }
                                        )
                                    }
                            }
                        }
                    }
                    if (PdfToolbarGroup.SLIDESHOW in plan.inRow) {
                        TooltipIconButton(
                            tooltip = "Slide Show — present " +
                                "from this page (Esc exits)",
                            onClick = { startSlideShow() }
                        ) {
                            Icon(
                                Icons.Filled.Slideshow,
                                contentDescription = "Slide Show"
                            )
                        }
                    }
                    if (PdfToolbarGroup.ROTATE in plan.inRow) {
                        TooltipIconButton(
                            tooltip = stringResource(
                                DesktopRes.string.image_rotate_left
                            ),
                            onClick = {
                                val before = rotationQuarter
                                rotationQuarter = PdfViewerMath
                                    .rotateQuarter(
                                        rotationQuarter,
                                        clockwise = false
                                    )
                                pushUndo { rotationQuarter = before }
                            }
                        ) {
                            Icon(
                                Icons.Filled.RotateLeft,
                                contentDescription = stringResource(
                                    DesktopRes.string.image_rotate_left
                                )
                            )
                        }
                        TooltipIconButton(
                            tooltip = stringResource(
                                DesktopRes.string.image_rotate_right
                            ),
                            onClick = {
                                val before = rotationQuarter
                                rotationQuarter = PdfViewerMath
                                    .rotateQuarter(
                                        rotationQuarter,
                                        clockwise = true
                                    )
                                pushUndo { rotationQuarter = before }
                            }
                        ) {
                            Icon(
                                Icons.Filled.RotateRight,
                                contentDescription = stringResource(
                                    DesktopRes.string.image_rotate_right
                                )
                            )
                        }
                    }
                    if (PdfToolbarGroup.INVERT in plan.inRow) {
                        TooltipIconButton(
                            tooltip = stringResource(
                                DesktopRes.string.pdf_invert_colours
                            ),
                            onClick = {
                                invertColours = !invertColours
                                pushUndo {
                                    invertColours = !invertColours
                                }
                            }
                        ) {
                            Icon(
                                Icons.Filled.InvertColors,
                                contentDescription = stringResource(
                                    DesktopRes.string.pdf_invert_colours
                                ),
                                tint = if (invertColours) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                }
                            )
                        }
                    }
                    if (PdfToolbarGroup.ANNOTATIONS in plan.inRow) {
                        TooltipIconButton(
                            tooltip = stringResource(
                                if (showAnnotations) {
                                    DesktopRes.string
                                        .pdf_hide_annotations
                                } else {
                                    DesktopRes.string
                                        .pdf_show_annotations
                                }
                            ),
                            onClick = {
                                showAnnotations = !showAnnotations
                            }
                        ) {
                            Icon(
                                if (showAnnotations) {
                                    Icons.Filled.Visibility
                                } else {
                                    Icons.Filled.VisibilityOff
                                },
                                tint = if (showAnnotations) {
                                    MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                contentDescription = stringResource(
                                    if (showAnnotations) {
                                        DesktopRes.string
                                            .pdf_hide_annotations
                                    } else {
                                        DesktopRes.string
                                            .pdf_show_annotations
                                    }
                                )
                            )
                        }
                    }
                    if (PdfToolbarGroup.UNDO in plan.inRow) {
                        TooltipIconButton(
                            tooltip = "Undo (Ctrl+Z)",
                            onClick = { performUndo() },
                            enabled = undoAvailable
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo"
                            )
                        }
                    }
                    if (PdfToolbarGroup.FIND in plan.inRow) {
                        TooltipIconButton(
                            tooltip = stringResource(
                                DesktopRes.string.pdf_find
                            ),
                            onClick = { findOpen = true }
                        ) {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = stringResource(
                                    DesktopRes.string.pdf_find
                                )
                            )
                        }
                    }
                    if (PdfToolbarGroup.HIDE in plan.inRow) {
                        TooltipIconButton(
                            tooltip = "Hide controls (H)",
                            onClick = { chromeVisible = false }
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Hide controls"
                            )
                        }
                    }
                    if (PdfToolbarGroup.FULLSCREEN in plan.inRow &&
                        fullscreen != null
                    ) {
                        val inFullscreen = fullscreen.isFullscreen()
                        TooltipIconButton(
                            tooltip = if (inFullscreen) {
                                "Exit fullscreen"
                            } else {
                                "Fullscreen"
                            },
                            onClick = {
                                fullscreen.toggle(
                                    com.drdisagree.teledrive.desktop.ui
                                        .FullscreenSource.BUTTON
                                )
                            }
                        ) {
                            Icon(
                                if (inFullscreen) {
                                    Icons.Filled.FullscreenExit
                                } else {
                                    Icons.Filled.Fullscreen
                                },
                                contentDescription = if (inFullscreen) {
                                    "Exit fullscreen"
                                } else {
                                    "Fullscreen"
                                }
                            )
                        }
                    }
                    if (PdfToolbarGroup.SAVE in plan.inRow && hasSave) {
                        PdfToolbarTextButton(
                            text = stringResource(
                                DesktopRes.string.pdf_save_annotated_copy
                            )
                        ) { saveCopyConfirm = true }
                    }
                    // More: every group not in the row, fully
                    // working — overflow, never clipping.
                    if (plan.inOverflow.isNotEmpty()) {
                        Box {
                            TooltipIconButton(
                                tooltip = "More tools",
                                onClick = { moreMenuOpen = true }
                            ) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = "More tools"
                                )
                            }
                            DropdownMenu(
                                expanded = moreMenuOpen,
                                onDismissRequest = {
                                    moreMenuOpen = false
                                }
                            ) {
                                if (PdfToolbarGroup.TOOLS in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (!handPanMode) {
                                                    "Select tool (on)"
                                                } else {
                                                    "Select tool"
                                                }
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            handPanMode = false
                                            disarmScreenshot()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (handPanMode) {
                                                    "Hand tool (on)"
                                                } else {
                                                    "Hand tool"
                                                }
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            handPanMode = true
                                            disarmScreenshot()
                                        }
                                    )
                                    HorizontalDivider()
                                }
                                if (PdfToolbarGroup.PANELS in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    DesktopRes.string
                                                        .pdf_outline
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            panelTab = if (
                                                panelTab ==
                                                PanelTab.OUTLINE
                                            ) {
                                                null
                                            } else {
                                                PanelTab.OUTLINE
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    DesktopRes.string
                                                        .pdf_pages
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            panelTab = if (
                                                panelTab == PanelTab.PAGES
                                            ) {
                                                null
                                            } else {
                                                PanelTab.PAGES
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    DesktopRes.string
                                                        .pdf_favorites
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            panelTab = if (
                                                panelTab ==
                                                PanelTab.FAVORITES
                                            ) {
                                                null
                                            } else {
                                                PanelTab.FAVORITES
                                            }
                                        }
                                    )
                                    HorizontalDivider()
                                }
                                if (PdfToolbarGroup.LAYOUT in
                                    plan.inOverflow
                                ) {
                                    PdfLayoutChoice.entries
                                        .forEach { choice ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        "Layout: " +
                                                            choice.label
                                                    )
                                                },
                                                leadingIcon = {
                                                    if (choice ==
                                                        currentLayoutChoice()
                                                    ) {
                                                        Icon(
                                                            Icons.Filled
                                                                .Check,
                                                            contentDescription =
                                                                null
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    moreMenuOpen = false
                                                    applyLayoutChoice(
                                                        choice
                                                    )
                                                }
                                            )
                                        }
                                    HorizontalDivider()
                                }
                                if (PdfToolbarGroup.SCREENSHOT in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Screenshot") },
                                        onClick = {
                                            moreMenuOpen = false
                                            armScreenshot()
                                        }
                                    )
                                }
                                if (PdfToolbarGroup.AUTOSCROLL in
                                    plan.inOverflow
                                ) {
                                    if (autoScrollRunning) {
                                        DropdownMenuItem(
                                            text = {
                                                Text("Stop Auto Scroll")
                                            },
                                            onClick = {
                                                moreMenuOpen = false
                                                stopAutoScroll()
                                            }
                                        )
                                    } else {
                                        PdfAutoScrollSpeed.entries
                                            .forEach { speed ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            "Auto Scroll: " +
                                                                speed.label
                                                        )
                                                    },
                                                    onClick = {
                                                        moreMenuOpen =
                                                            false
                                                        startAutoScroll(
                                                            speed
                                                        )
                                                    }
                                                )
                                            }
                                    }
                                }
                                if (PdfToolbarGroup.SLIDESHOW in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Slide Show") },
                                        onClick = {
                                            moreMenuOpen = false
                                            startSlideShow()
                                        }
                                    )
                                }
                                if (PdfToolbarGroup.FIT in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Fit: " + stringResource(
                                                    DesktopRes.string
                                                        .pdf_fit_page
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            applyFitMode(PdfFitMode.PAGE)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Fit: " + stringResource(
                                                    DesktopRes.string
                                                        .pdf_fit_width
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            applyFitMode(PdfFitMode.WIDTH)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Fit: " + stringResource(
                                                    DesktopRes.string
                                                        .pdf_fit_height
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            applyFitMode(PdfFitMode.HEIGHT)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Fit: " + stringResource(
                                                    DesktopRes.string
                                                        .pdf_fit_actual
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            applyFitMode(PdfFitMode.ACTUAL)
                                        }
                                    )
                                    HorizontalDivider()
                                }
                                if (PdfToolbarGroup.ROTATE in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    DesktopRes.string
                                                        .image_rotate_left
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            val before = rotationQuarter
                                            rotationQuarter = PdfViewerMath
                                                .rotateQuarter(
                                                    rotationQuarter,
                                                    clockwise = false
                                                )
                                            pushUndo {
                                                rotationQuarter = before
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    DesktopRes.string
                                                        .image_rotate_right
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            val before = rotationQuarter
                                            rotationQuarter = PdfViewerMath
                                                .rotateQuarter(
                                                    rotationQuarter,
                                                    clockwise = true
                                                )
                                            pushUndo {
                                                rotationQuarter = before
                                            }
                                        }
                                    )
                                }
                                if (PdfToolbarGroup.INVERT in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    DesktopRes.string
                                                        .pdf_invert_colours
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            invertColours = !invertColours
                                            pushUndo {
                                                invertColours =
                                                    !invertColours
                                            }
                                        }
                                    )
                                }
                                if (PdfToolbarGroup.ANNOTATIONS in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    if (showAnnotations) {
                                                        DesktopRes.string
                                                            .pdf_hide_annotations
                                                    } else {
                                                        DesktopRes.string
                                                            .pdf_show_annotations
                                                    }
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            showAnnotations =
                                                !showAnnotations
                                        }
                                    )
                                }
                                if (PdfToolbarGroup.UNDO in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Undo (Ctrl+Z)") },
                                        onClick = {
                                            moreMenuOpen = false
                                            performUndo()
                                        },
                                        enabled = undoAvailable
                                    )
                                }
                                if (PdfToolbarGroup.FIND in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    DesktopRes.string
                                                        .pdf_find
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            findOpen = true
                                        }
                                    )
                                }
                                if (PdfToolbarGroup.HIDE in
                                    plan.inOverflow
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text("Hide controls (H)")
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            chromeVisible = false
                                        }
                                    )
                                }
                                if (PdfToolbarGroup.FULLSCREEN in
                                    plan.inOverflow &&
                                    fullscreen != null
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (fullscreen
                                                        .isFullscreen()
                                                ) {
                                                    "Exit fullscreen"
                                                } else {
                                                    "Fullscreen"
                                                }
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            fullscreen.toggle(
                                                com.drdisagree.teledrive
                                                    .desktop.ui
                                                    .FullscreenSource.BUTTON
                                            )
                                        }
                                    )
                                }
                                if (PdfToolbarGroup.SAVE in
                                    plan.inOverflow && hasSave
                                ) {
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    DesktopRes.string
                                                        .pdf_save_annotated_copy
                                                )
                                            )
                                        },
                                        onClick = {
                                            moreMenuOpen = false
                                            saveCopyConfirm = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---- find bar ----
            if (findOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    com.drdisagree.teledrive.presentation
                        .components.AppSearchField(
                        value = findQuery,
                        onValueChange = { findQuery = it },
                        placeholder = stringResource(
                            DesktopRes.string.pdf_find_hint
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 640.dp)
                            .focusRequester(findFocusRequester)
                            .onFocusChanged { findFieldFocused = it.isFocused }
                            .reportTextInputFocus()
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) {
                                    false
                                } else if (event.key == Key.Enter ||
                                    event.key == Key.NumPadEnter
                                ) {
                                    cycleHit(if (event.isShiftPressed) -1 else 1)
                                    true
                                } else {
                                    false
                                }
                            }
                    )
                    FilterChip(
                        selected = findCaseSensitive,
                        onClick = {
                            findCaseSensitive = !findCaseSensitive
                        },
                        label = { Text("Aa") }
                    )
                    FilterChip(
                        selected = findWholeWord,
                        onClick = {
                            findWholeWord = !findWholeWord
                        },
                        label = { Text("Whole word") }
                    )
                    if (docHasText == false && findSearched) {
                        Text(
                            text = "Scanned PDF: no text layer, " +
                                "so find cannot search it. " +
                                "Use Screenshot to copy a part " +
                                "as an image.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        PdfToolbarTextButton(text = "Screenshot") {
                            closeFind()
                            armScreenshot()
                        }
                    } else {
                        Text(
                            text = when {
                                findHits.isNotEmpty() -> stringResource(
                                    DesktopRes.string.pdf_find_matches,
                                    currentHit + 1,
                                    findHits.size
                                )

                                findSearched && findQuery.isNotEmpty() ->
                                    stringResource(DesktopRes.string.pdf_find_none)

                                else -> ""
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        TooltipIconButton(
                            tooltip = stringResource( DesktopRes.string.pdf_find_previous ),
                            onClick = { cycleHit(-1) },
                            enabled = findHits.isNotEmpty()
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowUp,
                                contentDescription = stringResource(
                                    DesktopRes.string.pdf_find_previous
                                )
                            )
                        }
                        TooltipIconButton(
                            tooltip = stringResource( DesktopRes.string.pdf_find_next ),
                            onClick = { cycleHit(1) },
                            enabled = findHits.isNotEmpty()
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = stringResource(
                                    DesktopRes.string.pdf_find_next
                                )
                            )
                        }
                    }
                    TooltipIconButton(
                        tooltip = stringResource(DesktopRes.string.pdf_close),
                        onClick = { closeFind() }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(DesktopRes.string.pdf_close)
                        )
                    }
                }
            }

            } // chromeVisible

            // Selection actions live in the right-click menu on the
            // page (Copy / Highlight / Underline), not in a top bar
            // eating reading space.

            // A scanned page cannot be searched or selected; say so plainly
            // instead of letting selection silently do nothing.
            val currentText = currentTextPage(currentPage)
            if (document != null && currentText != null && currentText.text.isEmpty()) {
                Text(
                    text = if (currentText.hasTextWithoutGeometry) {
                        "This page has text, but no selectable " +
                            "positions — Screenshot copies an area."
                    } else {
                        stringResource(DesktopRes.string.pdf_no_text_layer)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }

            // Continuous layout for composition: recomputed only
            // when page sizes, zoom/fit, rotation or the viewport
            // change — never per scroll frame.
            val continuousLayout = remember(
                pageCount, pageSizes, zoom, fitMode,
                rotationQuarter, viewport, continuous,
                continuousDouble
            ) { continuousLayoutNow() }
            val currentLayout = rememberUpdatedState(continuousLayout)

            // Offsets stay inside the content when the layout
            // shrinks under them (zoom out, resize, rotation).
            LaunchedEffect(continuousLayout, continuous) {
                if (!continuous) return@LaunchedEffect
                scrollX = continuousLayout.clampScrollX(scrollX)
                scrollY = continuousLayout.clampScrollY(scrollY)
            }
            // Viewport resize (bottom bar appears, panel,
            // window) keeps the framed page edge (2.1.16).
            val previousViewport = remember(file.id) {
                arrayOfNulls<IntSize>(1)
            }
            LaunchedEffect(viewport, continuous) {
                val previous = previousViewport[0]
                previousViewport[0] = viewport
                if (previous != null && !continuous &&
                    resumeApplied && document != null &&
                    previous.width > 0 && previous.height > 0 &&
                    viewport.width > 0 && viewport.height > 0 &&
                    previous != viewport
                ) {
                    val layout = pagedLayoutNow()
                    panX = layout.clampPanX(
                        pdfPanForViewportResize(
                            panX, previous.width, viewport.width
                        )
                    )
                    panY = layout.clampPanY(
                        pdfPanForViewportResize(
                            panY, previous.height, viewport.height
                        )
                    )
                }
            }
            // Resume once: saved page + in-page offset, applied
            // when the document and viewport are known, and only
            // if the reader has not already moved. It does NOT
            // wait for the page-size census (guardian F2): the
            // resume page's true size is already published, the
            // sparse placeholder layout clamps safely, and the
            // census landing re-anchors by page+fraction so the
            // reader stays on the resumed page.
            LaunchedEffect(document, viewport, continuous) {
                if (resumeApplied || document == null) {
                    return@LaunchedEffect
                }
                if (!continuous) {
                    if (viewport.width > 0 &&
                        viewport.height > 0
                    ) {
                        val layout = pagedLayoutNow()
                        val savedX = initialState.panXFraction
                        val savedY = initialState.panYFraction
                        if (savedX != null && savedY != null) {
                            // A saved pan is the reader's place,
                            // mid-page-1 included: restore it
                            // exactly, never re-frame the top
                            // over it (guardian HOLD, 2.1.16).
                            panX = layout.clampPanX(
                                savedX * layout.maxPanX
                            )
                            panY = layout.clampPanY(
                                savedY * layout.maxPanY
                            )
                        } else {
                            // Fresh open / legacy save with no
                            // pan: frame the page top, never
                            // centre-crop at saved zoom.
                            framePagedTopLeft()
                        }
                        resumeApplied = true
                    }
                    return@LaunchedEffect
                }
                if (viewport.width <= 0 || viewport.height <= 0) {
                    return@LaunchedEffect
                }
                initialState.scrollXFraction?.let { fraction ->
                    val layout = continuousLayoutNow()
                    scrollX = layout.clampScrollX(
                        fraction * layout.maxScrollX
                    )
                }
                if (scrollY == 0f) {
                    scrollY = if (
                        initialState.scrollOffsetFraction >= 0f
                    ) {
                        continuousLayoutNow().scrollYForResume(
                            PdfResumeSnapshot(
                                initialState.firstVisiblePage,
                                initialState.scrollOffsetFraction
                            )
                        )
                    } else if (initialState.page <= 0) {
                        scrollX = 0f
                        continuousLayoutNow().scrollYForPageTop(0)
                    } else {
                        // Legacy save: centre page + pixel offset.
                        continuousLayoutNow().scrollYForPage(
                            initialState.page.coerceAtLeast(0),
                            initialState.scrollOffsetPx
                        )
                    }
                }
                resumeApplied = true
            }
            // Toggling into continuous lands on the current page,
            // not wherever the offsets were left.
            LaunchedEffect(continuous) {
                if (continuous && resumeApplied && document != null &&
                    !suppressContinuousLand
                ) {
                    scrollY = continuousLayoutNow()
                        .scrollYForPageTop(currentPage)
                }
            }
            // Current page derives from the scroll offset (never
            // before resume, so it cannot overwrite the saved page).
            LaunchedEffect(continuous, resumeApplied) {
                if (!continuous || !resumeApplied) {
                    return@LaunchedEffect
                }
                snapshotFlow {
                    currentLayout.value.currentPageAt(
                        scrollX, scrollY, currentPage
                    )
                }.collect { page ->
                    if (page >= 0 && page != currentPage) {
                        currentPage = page
                    }
                }
            }

            // Updated-state holders for the pointer handlers below,
            // whose pointerInput never restarts.
            val currentZoomStep = rememberUpdatedState { factor: Float, cursor: Offset? ->
                zoomStep(factor, cursor)
            }
            val currentContinuous = rememberUpdatedState(continuous)
            val currentPanBy = rememberUpdatedState { dx: Float, dy: Float ->
                if (continuous) {
                    val layout = continuousLayoutNow()
                    scrollX = layout.clampScrollX(scrollX - dx)
                    scrollY = layout.clampScrollY(scrollY - dy)
                } else {
                    val layout = pagedLayoutNow()
                    panX = layout.clampPanX(panX + dx)
                    panY = layout.clampPanY(panY + dy)
                }
            }

            // Wheel in continuous mode scrolls the one viewport:
            // plain = vertical (+ trackpad horizontal), Shift =
            // horizontal, Ctrl = zoom at the pointer (below).
            val currentWheelScroll =
                rememberUpdatedState { dx: Float, dy: Float ->
                    val layout = continuousLayoutNow()
                    scrollX = layout.clampScrollX(scrollX + dx)
                    scrollY = layout.clampScrollY(scrollY + dy)
                }

            val findRangesByPage = remember(findHits) {
                findHits.groupBy({ it.page }, { it.range })
            }

            // Drag focus from the pointer's CURRENT viewport
            // position: continuous fractions come from the scroll
            // offsets (arithmetic, never stale), paged fractions
            // from the page bounds. Recomputed on move, on scroll
            // and on edge-autoscroll ticks, so scrolling under a
            // still mouse extends the selection and the bands
            // never smear off glyphs. Cross-page (2.1.9): the
            // focus page is wherever the pointer now is — the
            // nearest continuous page, or the other spread page
            // — and the selection is one segment per page.
            fun updateDragFocus(pointer: Offset) {
                val page = dragState.page
                if (page < 0) return
                val focusPage: Int
                val fx: Float
                val fy: Float
                if (continuous) {
                    focusPage = continuousLayout
                        .pageNearest(
                            scrollX, scrollY,
                            pointer.x, pointer.y
                        )
                        .takeIf { it >= 0 } ?: page
                    val fraction = continuousLayout.fractionAt(
                        focusPage, scrollX, scrollY,
                        pointer.x, pointer.y
                    )
                    fx = fraction.first
                    fy = fraction.second
                } else {
                    // Paged fractions from spread arithmetic too
                    // (2.1.9): bounds-registry rects went stale
                    // after zoom/pan and misplaced bands.
                    val layout = pagedLayoutNow()
                    val spread = spreads.getOrNull(spreadIndex)
                        ?: emptyList()
                    val index = layout.pageAt(
                        panX, panY, pointer.x, pointer.y
                    )
                    focusPage = index?.let { spread.getOrNull(it) }
                        ?: page
                    val focusIndex = spread.indexOf(focusPage)
                    if (focusIndex < 0) return
                    val fraction = layout.fractionAt(
                        focusIndex, panX, panY,
                        pointer.x, pointer.y
                    )
                    fx = fraction.first
                    fy = fraction.second
                }
                when (dragState.kind) {
                    PdfDragKind.TEXT -> {
                        val model = currentTextPage(page)
                        if (model == null) {
                            // Press beat extraction: keep asking,
                            // the anchor resolves when it lands.
                            ensureTextPage(page)
                            return
                        }
                        if (model.isEmpty) {
                            // Known scanned page after all: the
                            // rest of this drag pans.
                            dragState.kind = PdfDragKind.PAN
                            return
                        }
                        if (dragState.anchorCell == null) {
                            val anchorFraction = dragState.anchorFraction
                                ?: return
                            dragState.anchorCell = model.nearestCell(
                                anchorFraction.first, anchorFraction.second
                            )
                        }
                        val anchorCell = dragState.anchorCell ?: return
                        // Focus page model at user priority: the
                        // drag is waiting on it. Middle pages
                        // warm the same way; segments omit any
                        // page not landed yet and fill in on
                        // the next tick.
                        if (focusPage != page) ensureTextPage(focusPage)
                        val focusModel = currentTextPage(focusPage)
                        if (focusModel == null) return
                        if (focusModel.isEmpty && focusPage != page) {
                            return
                        }
                        val focus = focusModel.nearestCell(fx, fy)
                            ?: return
                        if (focusPage == page) {
                            val range = if (dragState.wordMode &&
                                dragState.anchorWord != null
                            ) {
                                model.wordFlowRange(
                                    dragState.anchorWord!!, focus
                                )
                            } else {
                                model.flowRange(anchorCell, focus)
                            }
                            if (range != null) {
                                setTextSelection(
                                    page, mapOf(page to range)
                                )
                            }
                            return
                        }
                        val forward = focusPage > page
                        val anchorEdge = if (dragState.wordMode &&
                            dragState.anchorWord != null
                        ) {
                            if (forward) {
                                dragState.anchorWord!!.first
                            } else {
                                dragState.anchorWord!!.last
                            }
                        } else {
                            anchorCell
                        }
                        val focusEdge = if (dragState.wordMode) {
                            val word = focusModel.wordRangeAt(focus)
                            if (word != null) {
                                if (forward) word.last else word.first
                            } else {
                                focus
                            }
                        } else {
                            focus
                        }
                        val segments = pdfCrossPageSegments(
                            anchorPage = page,
                            anchorCell = anchorEdge,
                            focusPage = focusPage,
                            focusCell = focusEdge
                        ) { segmentPage ->
                            val segmentModel =
                                currentTextPage(segmentPage)
                            if (segmentModel == null) {
                                ensureTextPage(segmentPage)
                                null
                            } else {
                                segmentModel.charCount
                            }
                        }
                        if (segments.isNotEmpty()) {
                            setTextSelection(page, segments)
                        }
                    }
                    PdfDragKind.RECT -> {
                        val anchor = dragState.rectAnchor ?: return
                        // Rect stays on its anchor page.
                        val rectFraction = if (continuous) {
                            continuousLayout.fractionAt(
                                page, scrollX, scrollY,
                                pointer.x, pointer.y
                            )
                        } else {
                            val layout = pagedLayoutNow()
                            val spread = spreads.getOrNull(spreadIndex)
                                ?: emptyList()
                            val index = spread.indexOf(page)
                            if (index < 0) return
                            layout.fractionAt(
                                index, panX, panY,
                                pointer.x, pointer.y
                            )
                        }
                        rectPage = page
                        clearTextSelection()
                        rectSelection = PdfViewerMath.dragRect(
                            anchor.first.coerceIn(0f, 1f),
                            anchor.second.coerceIn(0f, 1f),
                            rectFraction.first.coerceIn(0f, 1f),
                            rectFraction.second.coerceIn(0f, 1f)
                        )
                    }
                    else -> Unit
                }
            }
            val currentUpdateDragFocus = rememberUpdatedState { pointer: Offset ->
                updateDragFocus(pointer)
            }

            // While drag-selecting: edge autoscroll + focus recompute
            // every tick (wheel-scroll under a still mouse included).
            LaunchedEffect(dragActive) {
                if (!dragActive) return@LaunchedEffect
                while (dragActive) {
                    val pointer = dragState.lastPointer
                    val edge = with(densityObj) { 48.dp.toPx() }
                    val stepY = pdfEdgeAutoscrollStep(
                        pointer.y, viewport.height.toFloat(), edge, 28f
                    )
                    val stepX = pdfEdgeAutoscrollStep(
                        pointer.x, viewport.width.toFloat(), edge, 28f
                    )
                    if (stepX != 0f || stepY != 0f) {
                        if (continuous) {
                            val layout = continuousLayoutNow()
                            scrollX = layout.clampScrollX(scrollX + stepX)
                            scrollY = layout.clampScrollY(scrollY + stepY)
                        } else {
                            currentPanBy.value(-stepX, -stepY)
                        }
                    }
                    currentUpdateDragFocus.value(pointer)
                    delay(16)
                }
            }

            // ---- body: pages + optional side panel ----
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .pointerHoverIcon(
                            when {
                                screenshotArmed -> PointerIcon.Crosshair
                                handPanMode || spaceHeld ->
                                    PointerIcon.Hand
                                else -> PointerIcon.Text
                            }
                        )
                        .onSizeChanged { viewport = it }
                        .onGloballyPositioned { coordinates ->
                            val rect = coordinates.boundsInWindow()
                            viewportBoundsHolder[0] = PdfPageBounds(
                                rect.left, rect.top,
                                rect.right, rect.bottom
                            )
                        }
                        .pointerInput(Unit) {
                            // Ctrl+wheel must work EVERY notch: the
                            // handler reads the current zoom/pan through
                            // updated-state holders instead of capturing
                            // the values from when pointerInput was
                            // first created (that made wheel zoom apply
                            // once, then recompute from the same base).
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (event.type != PointerEventType.Scroll) continue
                                    val change = event.changes.firstOrNull() ?: continue
                                    if (autoScrollRunning) {
                                        stopAutoScroll()
                                    }
                                    if (event.keyboardModifiers.isCtrlPressed) {
                                        change.consume()
                                        val factor = PdfViewerMath
                                            .wheelZoomFactor(
                                                change.scrollDelta.y
                                            )
                                        currentZoomStep.value(factor, change.position)
                                    } else if (currentContinuous.value) {
                                        // Continuous: the viewport
                                        // owns the wheel. Shift (or
                                        // trackpad-x) scrolls
                                        // horizontally.
                                        val shift =
                                            event.keyboardModifiers
                                                .isShiftPressed
                                        val dx = if (shift) {
                                            change.scrollDelta.y * 60f
                                        } else {
                                            change.scrollDelta.x * 60f
                                        }
                                        val dy = if (shift) {
                                            0f
                                        } else {
                                            change.scrollDelta.y * 60f
                                        }
                                        if (dx != 0f || dy != 0f) {
                                            currentWheelScroll.value(dx, dy)
                                            change.consume()
                                        }
                                    } else if (event.keyboardModifiers.isShiftPressed) {
                                        val dx = -change.scrollDelta.y * 60f
                                        if (dx != 0f) {
                                            currentPanBy.value(dx, 0f)
                                            change.consume()
                                        }
                                    } else {
                                        // Paged mode: the wheel pans the
                                        // oversized page.
                                        val dy = -change.scrollDelta.y * 60f
                                        if (dy != 0f) {
                                            currentPanBy.value(0f, dy)
                                            change.consume()
                                        }
                                    }
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            // Middle-mouse autoscroll: click wheel to
                            // anchor, move to scroll, click again / any
                            // other button to stop.
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull() ?: continue
                                    when {
                                        event.type == PointerEventType.Press &&
                                            event.buttons.isTertiaryPressed -> {
                                            autoscrollAnchor =
                                                if (autoscrollAnchor == null) {
                                                    change.position
                                                } else {
                                                    null
                                                }
                                            autoscrollPos = change.position
                                            change.consume()
                                        }
                                        event.type == PointerEventType.Move &&
                                            autoscrollAnchor != null -> {
                                            autoscrollPos = change.position
                                        }
                                        event.type == PointerEventType.Press &&
                                            autoscrollAnchor != null -> {
                                            autoscrollAnchor = null
                                        }
                                    }
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            // ONE gesture owner for the whole viewport
                            // (Android vc227): press/move/release are
                            // arbitrated here, hit-tested through page
                            // fractions, so a tap ANYWHERE — text,
                            // margin, other page, grey surround, gap,
                            // scanned page — dismisses the selection,
                            // and right-click outside dismisses with
                            // no menu. Decided on release: a drag
                            // replaces the selection instead of
                            // flickering it away on press.
                            val slop = viewConfiguration.touchSlop
                            var pressPos: Offset? = null
                            var lastPos: Offset? = null
                            var dragged = false
                            var secondary = false
                            var ctrl = false
                            var location = PdfTapLocation.SURROUND
                            var lastPressMs = 0L
                            var lastPressPos: Offset? = null

                            // Hit-testing is offset arithmetic in
                            // both modes (2.1.9 paged too): no
                            // stale bounds registry after zoom/pan.
                            fun pageAt(pointer: Offset): Int? =
                                if (currentContinuous.value) {
                                    currentLayout.value.pageAt(
                                        scrollX, scrollY,
                                        pointer.x, pointer.y
                                    )
                                } else {
                                    val spread = currentSpreads
                                        .getOrNull(
                                            currentSpreadIndex
                                        )
                                        ?: emptyList()
                                    pagedLayoutNow().pageAt(
                                        panX, panY,
                                        pointer.x, pointer.y
                                    )?.let { spread.getOrNull(it) }
                                }

                            fun fractionAt(
                                page: Int,
                                pointer: Offset
                            ): Pair<Float, Float>? =
                                if (currentContinuous.value) {
                                    currentLayout.value.fractionAt(
                                        page, scrollX, scrollY,
                                        pointer.x, pointer.y
                                    )
                                } else {
                                    val spread = currentSpreads
                                        .getOrNull(
                                            currentSpreadIndex
                                        )
                                        ?: emptyList()
                                    val index = spread.indexOf(page)
                                    if (index < 0) {
                                        null
                                    } else {
                                        pagedLayoutNow().fractionAt(
                                            index, panX, panY,
                                            pointer.x, pointer.y
                                        )
                                    }
                                }

                            fun insideSelection(pointer: Offset): Boolean {
                                val segments = selectionSegments.ifEmpty {
                                    val range = selectionRange
                                    if (range != null &&
                                        selectionPage >= 0
                                    ) {
                                        mapOf(selectionPage to range)
                                    } else {
                                        emptyMap()
                                    }
                                }
                                for ((segmentPage, range) in segments) {
                                    val model =
                                        currentTextPage(segmentPage)
                                    val fraction = fractionAt(
                                        segmentPage, pointer
                                    )
                                    if (model != null && fraction != null &&
                                        model.rectsFor(range).any {
                                            it.containsPoint(
                                                fraction.first, fraction.second
                                            )
                                        }
                                    ) {
                                        return true
                                    }
                                }
                                val rect = rectSelection
                                if (rect != null && rectPage >= 0) {
                                    val fraction = fractionAt(rectPage, pointer)
                                    if (fraction != null &&
                                        rect.containsPoint(
                                            fraction.first, fraction.second
                                        )
                                    ) {
                                        return true
                                    }
                                }
                                return false
                            }

                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(
                                        PointerEventPass.Initial
                                    )
                                    val change = event.changes
                                        .firstOrNull() ?: continue
                                    // One bad event must never kill
                                    // this handler for the session: an
                                    // exception here silently ends the
                                    // pointerInput coroutine and every
                                    // later drag is dead with no sign.
                                    try {
                                    when (event.type) {
                                        PointerEventType.Press -> {
                                            // The press-time decision
                                            // (PdfViewport, shared by
                                            // continuous and paged):
                                            // SELECT/RECT consume the
                                            // press itself so no other
                                            // handler can claim the
                                            // drag — the old code only
                                            // consumed after slop,
                                            // while scroll containers
                                            // arbitrated (D17).
                                            // A press/drag pauses
                                            // Auto Scroll: the
                                            // reader took over.
                                            if (autoScrollRunning) {
                                                stopAutoScroll()
                                            }
                                            val page = pageAt(change.position)
                                            val model = page?.let {
                                                currentTextPage(it)
                                            }
                                            val decision = pdfPressDecision(
                                                PdfPressInput(
                                                    primary = event.buttons
                                                        .isPrimaryPressed,
                                                    secondary = event.buttons
                                                        .isSecondaryPressed,
                                                    tertiary = event.buttons
                                                        .isTertiaryPressed,
                                                    ctrl = event
                                                        .keyboardModifiers
                                                        .isCtrlPressed,
                                                    onPage = page != null,
                                                    modelLoaded =
                                                        model != null,
                                                    modelEmpty =
                                                        model?.isEmpty == true,
                                                    inScrollbarStrip =
                                                        change.position.x >
                                                            size.width - 18 ||
                                                            change.position.y >
                                                            size.height - 18,
                                                    handPan = handPanMode,
                                                    spaceHeld = spaceHeld,
                                                    screenshotArmed =
                                                        screenshotArmed
                                                )
                                            )
                                            when (decision) {
                                                PdfPressDecision.SCROLLBAR,
                                                PdfPressDecision.AUTOSCROLL,
                                                PdfPressDecision.IGNORE ->
                                                    continue
                                                else -> Unit
                                            }
                                            if (pdfPressConsumes(decision)) {
                                                change.consume()
                                            }
                                            runCatching {
                                                focusRequester.requestFocus()
                                            }
                                            pressPos = change.position
                                            lastPos = change.position
                                            dragged = false
                                            secondary = decision ==
                                                PdfPressDecision
                                                    .MENU_OR_DISMISS
                                            if (secondary) {
                                                // Menu Select all acts
                                                // on this page, or the
                                                // current page from
                                                // the surround.
                                                menuPage = page
                                                    ?: currentPage
                                            }
                                            ctrl = event.keyboardModifiers
                                                .isCtrlPressed
                                            dragState.lastPointer =
                                                change.position
                                            dragState.kind = PdfDragKind.PAN
                                            dragState.page = -1
                                            dragState.anchorCell = null
                                            dragState.anchorFraction = null
                                            dragState.anchorWord = null
                                            dragState.wordMode = false
                                            dragState.rectAnchor = null
                                            location = when {
                                                page == null ->
                                                    PdfTapLocation.SURROUND
                                                page != selectionPage &&
                                                    selectionRange != null ->
                                                    PdfTapLocation.OTHER_PAGE
                                                else -> PdfTapLocation.MARGIN
                                            }
                                            if (page != null &&
                                                decision !=
                                                PdfPressDecision
                                                    .MENU_OR_DISMISS
                                            ) {
                                                ensureTextPage(page)
                                                val fraction = fractionAt(
                                                    page, change.position
                                                )
                                                when (decision) {
                                                    PdfPressDecision.RECT -> {
                                                        rectFromScreenshot =
                                                            screenshotArmed &&
                                                            !event
                                                                .keyboardModifiers
                                                                .isCtrlPressed
                                                        clearTextSelection()
                                                        dragState.kind =
                                                            PdfDragKind.RECT
                                                        dragState.page = page
                                                        dragState.rectAnchor =
                                                            fraction
                                                        location =
                                                            PdfTapLocation.TEXT
                                                    }
                                                    PdfPressDecision.PAN -> {
                                                        // Scanned page,
                                                        // hand tool or
                                                        // space+drag:
                                                        // drag pans; only
                                                        // a scanned page
                                                        // says why on
                                                        // release.
                                                        dragState.page = page
                                                        location =
                                                            if (model
                                                                    ?.isEmpty ==
                                                                true
                                                            ) {
                                                                PdfTapLocation
                                                                    .SCANNED_PAGE
                                                            } else {
                                                                PdfTapLocation
                                                                    .MARGIN
                                                            }
                                                    }
                                                    PdfPressDecision.SELECT -> {
                                                        // Anchor on ANY
                                                        // press on the
                                                        // page (2.1.6):
                                                        // nearest cell
                                                        // when the model
                                                        // is loaded, the
                                                        // press fraction
                                                        // pending when it
                                                        // is not.
                                                        location =
                                                            PdfTapLocation.TEXT
                                                        dragState.kind =
                                                            PdfDragKind.TEXT
                                                        dragState.page = page
                                                        dragState
                                                            .anchorFraction =
                                                            fraction
                                                        if (model != null &&
                                                            fraction != null
                                                        ) {
                                                            dragState
                                                                .anchorCell =
                                                                model
                                                                    .nearestCell(
                                                                        fraction
                                                                            .first,
                                                                        fraction
                                                                            .second
                                                                    )
                                                            // Double-click
                                                            // word only
                                                            // when the
                                                            // press truly
                                                            // hit a glyph.
                                                            val hit = model
                                                                .hitCell(
                                                                    fraction
                                                                        .first,
                                                                    fraction
                                                                        .second
                                                                )
                                                            val now = System
                                                                .currentTimeMillis()
                                                            val prev =
                                                                lastPressPos
                                                            val isDouble =
                                                                hit != null &&
                                                                    prev != null &&
                                                                    now -
                                                                    lastPressMs <
                                                                    400 &&
                                                                    pdfSameSpot(
                                                                        change
                                                                            .position
                                                                            .x -
                                                                            prev.x,
                                                                        change
                                                                            .position
                                                                            .y -
                                                                            prev.y,
                                                                        slop * 1.5f
                                                                    )
                                                            if (isDouble) {
                                                                val word =
                                                                    model
                                                                        .wordRangeAt(
                                                                            hit
                                                                        )
                                                                if (word != null) {
                                                                    dragState
                                                                        .wordMode =
                                                                        true
                                                                    dragState
                                                                        .anchorWord =
                                                                        word
                                                                    setTextSelection(
                                                                        page,
                                                                        mapOf(
                                                                            page to word
                                                                        )
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            if (!secondary) {
                                                lastPressMs = System
                                                    .currentTimeMillis()
                                                lastPressPos =
                                                    change.position
                                            }
                                        }
                                        PointerEventType.Move -> {
                                            val start = pressPos ?: continue
                                            if (!change.pressed) continue
                                            dragState.lastPointer =
                                                change.position
                                            if (!pdfIsTap(
                                                    (change.position - start)
                                                        .getDistance(),
                                                    slop
                                                )
                                            ) {
                                                dragged = true
                                                if (spaceHeld) {
                                                    spaceDragged[0] = true
                                                }
                                            }
                                            if (!dragged) continue
                                            when (dragState.kind) {
                                                PdfDragKind.TEXT,
                                                PdfDragKind.RECT -> {
                                                    if (!secondary) {
                                                        dragActive = true
                                                        currentUpdateDragFocus
                                                            .value(
                                                                change.position
                                                            )
                                                    }
                                                }
                                                else -> {
                                                    val last = lastPos
                                                        ?: change.position
                                                    val delta =
                                                        change.position - last
                                                    if (delta != Offset.Zero) {
                                                        currentPanBy.value(
                                                            delta.x, delta.y
                                                        )
                                                    }
                                                }
                                            }
                                            lastPos = change.position
                                            change.consume()
                                        }
                                        PointerEventType.Release -> {
                                            if (pressPos == null) continue
                                            dragActive = false
                                            // Drag beat text extraction:
                                            // keep press+release
                                            // fractions; the model
                                            // resolves the selection
                                            // when it lands (2.1.7).
                                            if (!secondary && dragged &&
                                                dragState.kind ==
                                                PdfDragKind.TEXT &&
                                                dragState.anchorCell ==
                                                null &&
                                                dragState.page >= 0 &&
                                                dragState.anchorFraction !=
                                                null
                                            ) {
                                                val focusFraction =
                                                    fractionAt(
                                                        dragState.page,
                                                        change.position
                                                    )
                                                if (focusFraction != null) {
                                                    dragState
                                                        .pendingSelection =
                                                        Triple(
                                                            dragState.page,
                                                            dragState
                                                                .anchorFraction!!,
                                                            focusFraction
                                                        )
                                                    ensureTextPage(
                                                        dragState.page
                                                    )
                                                }
                                            }
                                            // Screenshot rectangle
                                            // finished: show Copy /
                                            // Save PNG / Cancel.
                                            if (!secondary && dragged &&
                                                dragState.kind ==
                                                PdfDragKind.RECT
                                            ) {
                                                val usable =
                                                    rectSelection != null &&
                                                    PdfGear213
                                                        .isUsableScreenshotRect(
                                                            rectSelection!!
                                                        )
                                                // Any completed
                                                // rectangle drag
                                                // disarms: a
                                                // too-small rect
                                                // must not leave
                                                // Screenshot armed
                                                // for the next
                                                // selection drag.
                                                screenshotArmed = false
                                                screenshotReady =
                                                    usable &&
                                                    rectFromScreenshot
                                                if (!usable) {
                                                    rectSelection = null
                                                }
                                            }
                                            // Scanned/no-geometry drag:
                                            // say why it panned instead
                                            // of silent nothing.
                                            if (!secondary && dragged &&
                                                location ==
                                                PdfTapLocation.SCANNED_PAGE
                                            ) {
                                                val model = dragState.page
                                                    .takeIf { it >= 0 }
                                                    ?.let {
                                                        currentTextPage(it)
                                                    }
                                                showToast(
                                                    if (model
                                                            ?.hasTextWithoutGeometry ==
                                                        true
                                                    ) {
                                                        "This page's text " +
                                                            "has no selectable " +
                                                            "positions — " +
                                                            "Screenshot copies " +
                                                            "an area"
                                                    } else {
                                                        "This page has no " +
                                                            "text layer " +
                                                            "(scanned) — " +
                                                            "Screenshot copies " +
                                                            "an area"
                                                    }
                                                )
                                            }
                                            val action = if (secondary) {
                                                pdfSecondaryReleaseAction(
                                                    dragged = dragged,
                                                    insideSelection =
                                                        insideSelection(
                                                            change.position
                                                        )
                                                )
                                            } else {
                                                pdfPrimaryReleaseAction(
                                                    location = location,
                                                    dragged = dragged,
                                                    wordMode =
                                                        dragState.wordMode,
                                                    ctrl = ctrl
                                                )
                                            }
                                            when (action) {
                                                PdfReleaseAction
                                                    .CLEAR_SELECTION -> {
                                                    menuAt = null
                                                    clearTextSelection()
                                                    rectSelection = null
                                                }
                                                PdfReleaseAction.OPEN_MENU ->
                                                    menuAt = change.position
                                                else -> Unit
                                            }
                                            pressPos = null
                                            lastPos = null
                                            dragged = false
                                            secondary = false
                                            ctrl = false
                                            dragState.kind = PdfDragKind.NONE
                                            dragState.page = -1
                                            change.consume()
                                        }
                                        else -> Unit
                                    }
                                    } catch (failure: Exception) {
                                        pressPos = null
                                        lastPos = null
                                        dragged = false
                                        dragActive = false
                                        dragState.kind = PdfDragKind.NONE
                                        dragState.page = -1
                                    }
                                }
                            }
                        }
                ) {
                    when {
                        opening -> PdfOpeningState(
                            file.name, openStageText
                        )
                        openFailed -> {
                            OpenExternallyState(
                                icon = Icons.Filled.PictureAsPdf,
                                file = file,
                                path = path,
                                snackbarHostState = snackbarHostState
                            )
                            Text(
                                text = openErrorMessage
                                    ?: stringResource(
                                        DesktopRes.string.pdf_open_failed
                                    ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.align(Alignment.TopCenter).padding(16.dp)
                            )
                        }

                        document == null || pageCount == 0 ->
                            PdfOpeningState(file.name, openStageText)
                        continuous -> {
                            // One viewport: only the visible pages
                            // plus one buffer page each side are
                            // composed, positioned by offset from
                            // the scroll state. The window is a
                            // derived state (recomposes only when
                            // the page window changes) and page
                            // offsets read scroll in the layout
                            // phase, so scrolling never recomposes
                            // the viewer per frame.
                            val window by remember(continuousLayout) {
                                derivedStateOf {
                                    continuousLayout.visibleWindow(
                                        scrollY, buffer = 1
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clipToBounds()
                            ) {
                                for (page in window) {
                                    key(page) {
                                        val (_, pixelW, pixelH) =
                                            displayFor(page)
                                        Box(
                                            modifier = Modifier.offset {
                                                IntOffset(
                                                    (continuousLayout
                                                        .pageLeft(page) -
                                                        scrollX)
                                                        .roundToInt(),
                                                    (continuousLayout
                                                        .pageTop(page) -
                                                        scrollY)
                                                        .roundToInt()
                                                )
                                            }
                                        ) {
                                            PdfPage(
                                                document = document!!,
                                                cache = cache,
                                                documentKey = documentKey,
                                                pageIndex = page,
                                                pixelWidth = pixelW,
                                                pixelHeight = pixelH,
                                                rotationQuarter =
                                                    rotationQuarter,
                                                showAnnotations =
                                                    showAnnotations,
                                                invertColours =
                                                    invertColours,
                                                textPage =
                                                    currentTextPage(page),
                                                findRanges =
                                                    findRangesByPage[page]
                                                        ?: emptyList(),
                                                currentFindRange = findHits
                                                    .getOrNull(currentHit)
                                                    ?.takeIf {
                                                        it.page == page
                                                    }?.range,
                                                // Providers read in the
                                                // overlay draw phase: a
                                                // drag redraws one
                                                // Canvas, it does not
                                                // recompose the viewer.
                                                selectionProvider = {
                                                    selectionSegments[page]
                                                        ?: if (
                                                            selectionPage ==
                                                            page
                                                        ) {
                                                            selectionRange
                                                        } else {
                                                            null
                                                        }
                                                },
                                                rectProvider = {
                                                    if (rectPage == page) {
                                                        rectSelection
                                                    } else {
                                                        null
                                                    }
                                                },
                                                onEnsureTextPage = {
                                                    ensureTextPage(page)
                                                },
                                                // Continuous hit-testing
                                                // is offset arithmetic;
                                                // no bounds registry.
                                                onBounds = null,
                                                onBoundsDispose = null,
                                                viewportBoundsProvider = {
                                                    viewportBoundsHolder[0]
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            // Paged spread by explicit offset
                            // arithmetic (2.1.9): centred, pan
                            // range exact. The old Row-in-Box
                            // coerced its width to the viewport
                            // and laid pages out from x=0.
                            val spread = spreads.getOrNull(spreadIndex)
                                ?: emptyList()
                            val spreadDisplays = spread.map { displayFor(it) }
                            val pagedLayout = pagedLayoutNow()
                            Box(
                                modifier = Modifier.fillMaxSize()
                                    .clipToBounds()
                            ) {
                                spread.forEachIndexed { i, page ->
                                    val (_, pixelW, pixelH) =
                                        spreadDisplays[i]
                                    Box(
                                        modifier = Modifier.offset {
                                            IntOffset(
                                                pagedLayout.pageLeft(
                                                    i, panX
                                                ).roundToInt(),
                                                pagedLayout.pageTop(
                                                    i, panY
                                                ).roundToInt()
                                            )
                                        }
                                    ) {
                                        PdfPage(
                                            document = document!!,
                                            cache = cache,
                                            documentKey = documentKey,
                                            pageIndex = page,
                                            pixelWidth = pixelW,
                                            pixelHeight = pixelH,
                                            rotationQuarter = rotationQuarter,
                                            showAnnotations = showAnnotations,
                                            invertColours = invertColours,
                                            textPage = currentTextPage(page),
                                            findRanges = findRangesByPage[page]
                                                ?: emptyList(),
                                            currentFindRange = findHits
                                                .getOrNull(currentHit)
                                                ?.takeIf { it.page == page }
                                                ?.range,
                                            selectionProvider = {
                                                selectionSegments[page]
                                                    ?: if (
                                                        selectionPage == page
                                                    ) {
                                                        selectionRange
                                                    } else {
                                                        null
                                                    }
                                            },
                                            rectProvider = {
                                                if (rectPage == page) {
                                                    rectSelection
                                                } else {
                                                    null
                                                }
                                            },
                                            onEnsureTextPage = {
                                                ensureTextPage(page)
                                            },
                                            // Offset arithmetic in
                                            // both modes; no bounds
                                            // registry to go stale.
                                            onBounds = null,
                                            onBoundsDispose = null,
                                            viewportBoundsProvider = {
                                                viewportBoundsHolder[0]
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // Scrollbars / pan sliders: every part of a
                    // zoomed page is reachable and visibly so.
                    if (document != null && continuous) {
                        // Adapters over the same scroll offsets the
                        // viewport owns — dragging a thumb and
                        // wheel/drag scrolling can never disagree.
                        VerticalScrollbar(
                            adapter = remember(continuousLayout) {
                                PdfOffsetScrollbarAdapter(
                                    maxScroll =
                                        continuousLayout.maxScrollY,
                                    offset = { scrollY },
                                    onScroll = {
                                        scrollY = continuousLayout
                                            .clampScrollY(it)
                                    }
                                )
                            },
                            modifier = Modifier.align(Alignment.CenterEnd)
                                .fillMaxHeight()
                        )
                        HorizontalScrollbar(
                            adapter = remember(continuousLayout) {
                                PdfOffsetScrollbarAdapter(
                                    maxScroll =
                                        continuousLayout.maxScrollX,
                                    offset = { scrollX },
                                    onScroll = {
                                        scrollX = continuousLayout
                                            .clampScrollX(it)
                                    }
                                )
                            },
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .fillMaxWidth()
                        )
                    } else if (document != null) {
                        val pagedLayout = pagedLayoutNow()
                        val maxPanX = pagedLayout.maxPanX
                        val maxPanY = pagedLayout.maxPanY
                        if (maxPanX > 0f) {
                            HorizontalScrollbar(
                                adapter = PanScrollbarAdapter(
                                    maxPan = maxPanX,
                                    pan = panX,
                                    onPan = { panX = it }
                                ),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                            )
                        }
                        if (maxPanY > 0f) {
                            VerticalScrollbar(
                                adapter = PanScrollbarAdapter(
                                    maxPan = maxPanY,
                                    pan = panY,
                                    onPan = { panY = it }
                                ),
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight()
                            )
                        }
                    }
                    // Middle-mouse autoscroll pressed-state indicator:
                    // anchor ring + direction line to the pointer.
                    autoscrollAnchor?.let { anchor ->
                        val indicatorColor =
                            MaterialTheme.colorScheme.primary
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = indicatorColor,
                                radius = 14f,
                                center = anchor,
                                style = androidx.compose.ui.graphics
                                    .drawscope.Stroke(width = 2.5f)
                            )
                            drawCircle(
                                color = indicatorColor,
                                radius = 3f,
                                center = anchor
                            )
                            drawLine(
                                color = indicatorColor,
                                start = anchor,
                                end = autoscrollPos,
                                strokeWidth = 2f
                            )
                            drawCircle(
                                color = indicatorColor,
                                radius = 5f,
                                center = autoscrollPos
                            )
                        }
                    }
                    // Right-click menu anywhere (2.1.9): Copy /
                    // Highlight / Underline only with a selection,
                    // Select all for the page under the pointer
                    // (current page from the surround), Clear
                    // only when something is selected. Dismissing
                    // the menu keeps the selection.
                    menuAt?.let { at ->
                        val items = pdfMenuItems(
                            hasSelection = selectionRange != null,
                            hasRect = rectSelection != null
                        )
                        Box(
                            modifier = Modifier.offset {
                                IntOffset(
                                    at.x.roundToInt(), at.y.roundToInt()
                                )
                            }
                        ) {
                            DropdownMenu(
                                expanded = true,
                                onDismissRequest = {
                                    menuAt = null
                                    menuActionChosen[0] = false
                                }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                DesktopRes.string.pdf_copy
                                            )
                                        )
                                    },
                                    enabled = items.copy,
                                    onClick = {
                                        menuActionChosen[0] = true
                                        menuAt = null
                                        copySelection()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Select all page") },
                                    enabled = items.selectAll,
                                    onClick = {
                                        menuActionChosen[0] = true
                                        menuAt = null
                                        selectAllPage(
                                            if (menuPage >= 0) {
                                                menuPage
                                            } else {
                                                currentPage
                                            }
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                DesktopRes.string
                                                    .pdf_highlight
                                            )
                                        )
                                    },
                                    enabled = items.highlight,
                                    onClick = {
                                        menuActionChosen[0] = true
                                        menuAt = null
                                        annotateSelection(
                                            underline = false
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                DesktopRes.string
                                                    .pdf_underline
                                            )
                                        )
                                    },
                                    enabled = items.underline,
                                    onClick = {
                                        menuActionChosen[0] = true
                                        menuAt = null
                                        annotateSelection(
                                            underline = true
                                        )
                                    }
                                )
                                if (rectSelection != null) {
                                    DropdownMenuItem(
                                        text = {
                                            Text("Copy area as image")
                                        },
                                        onClick = {
                                            menuActionChosen[0] = true
                                            menuAt = null
                                            copyRectAsImage()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                DesktopRes.string
                                                    .pdf_clear_selection
                                            )
                                        )
                                    },
                                    enabled = items.clear,
                                    onClick = {
                                        menuActionChosen[0] = true
                                        menuAt = null
                                        clearTextSelection()
                                        rectSelection = null
                                    }
                                )
                            }
                        }
                    }
                }

                // ---- side panel ----
                val tab = panelTab
                if (tab != null && document != null) {
                    Column(
                        modifier = Modifier
                            .width(264.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    when (tab) {
                                        PanelTab.OUTLINE -> DesktopRes.string.pdf_outline
                                        PanelTab.PAGES -> DesktopRes.string.pdf_pages
                                        PanelTab.FAVORITES -> DesktopRes.string.pdf_favorites
                                    }
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            TooltipIconButton(
                                tooltip = stringResource( DesktopRes.string.pdf_close ),
                                onClick = { panelTab = null }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(
                                        DesktopRes.string.pdf_close
                                    )
                                )
                            }
                        }
                        when (tab) {
                            PanelTab.OUTLINE -> {
                                val flat = remember(outline) { flattenOutline(outline) }
                                if (flat.isEmpty()) {
                                    Text(
                                        text = stringResource(
                                            DesktopRes.string.pdf_no_outline
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                                        items(flat) { (entry, level) ->
                                            Text(
                                                text = entry.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable(enabled = entry.pageIndex >= 0) {
                                                        goToPage(entry.pageIndex)
                                                    }
                                                    .padding(
                                                        start = (8 + level * 16).dp,
                                                        top = 6.dp,
                                                        bottom = 6.dp,
                                                        end = 8.dp
                                                    )
                                            )
                                        }
                                    }
                                }
                            }

                            PanelTab.PAGES -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(pageCount, key = { it }) { page ->
                                        val size = rotatedSize(page)
                                        val thumbScale = 132f / size.width.coerceAtLeast(1f)
                                        val thumbW = 132
                                        val thumbH = (size.height * thumbScale)
                                            .roundToInt().coerceAtLeast(1)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .then(
                                                    if (page == currentPage) {
                                                        Modifier.border(
                                                            2.dp,
                                                            MaterialTheme.colorScheme.primary,
                                                            RoundedCornerShape(4.dp)
                                                        )
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .clickable { goToPage(page) }
                                                .padding(4.dp)
                                        ) {
                                            PdfPage(
                                                document = document!!,
                                                cache = cache,
                                                documentKey = documentKey,
                                                pageIndex = page,
                                                pixelWidth = thumbW,
                                                pixelHeight = thumbH,
                                                rotationQuarter = rotationQuarter,
                                                showAnnotations = showAnnotations,
                                                invertColours = false,
                                                textPage = null,
                                                onEnsureTextPage = {},
                                                backgroundRender = true
                                            )
                                            Text(
                                                text = stringResource(
                                                    DesktopRes.string.pdf_page_label,
                                                    page + 1
                                                ),
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }

                            PanelTab.FAVORITES -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    LazyColumn(modifier = Modifier.weight(1f)) {
                                        items(favorites) { favorite ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { goToPage(favorite.page) }
                                                    .padding(
                                                        horizontal = 8.dp,
                                                        vertical = 6.dp
                                                    ),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Filled.Star,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = favorite.label,
                                                    style = MaterialTheme
                                                        .typography.bodyMedium,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(horizontal = 8.dp)
                                                )
                                                TooltipIconButton(
                                                    tooltip = stringResource( DesktopRes.string.pdf_remove_favorite ),
                                                    onClick = {
                                                        favorites = favorites - favorite
                                                        pushUndo {
                                                            favorites = favorites + favorite
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Close,
                                                        contentDescription = stringResource(
                                                            DesktopRes.string.pdf_remove_favorite
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (favorites.isEmpty()) {
                                        Text(
                                            text = stringResource(
                                                DesktopRes.string.pdf_no_favorites
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                    val addFavoriteLabel = stringResource(
                                        DesktopRes.string.pdf_page_label,
                                        currentPage + 1
                                    )
                                    Button(
                                        onClick = {
                                            val added = DocumentFavorite(
                                                page = currentPage,
                                                label = addFavoriteLabel
                                            )
                                            favorites = favorites + added
                                            pushUndo { favorites = favorites - added }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            stringResource(
                                                DesktopRes.string.pdf_add_favorite
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // ---- bottom bar (PDFGear, 2.1.13) ----
            // first/prev, editable page x/y, next/last, zoom
            // slider + %. Narrow windows move the slider to
            // More; nothing overlaps or clips.
            if (chromeVisible && !slideShow && document != null) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val bottomPlan = PdfGear213.bottomBarPlan(
                        maxWidth.value.toInt()
                    )
                    var bottomMoreOpen by remember {
                        mutableStateOf(false)
                    }
                    val bottomPercent = PdfGear213
                        .displayPercent(
                            fitMode = fitMode,
                            zoom = zoom,
                            scale = scaleForPage(currentPage),
                            dpiScale = dpiScale,
                            viewportKnown = viewport.width > 0 &&
                                viewport.height > 0,
                            pageSizeKnown = pageSizes.isNotEmpty()
                        )
                    // Slider thumb is locally owned while
                    // dragging: the derived percent recomposing
                    // under the thumb fought the pointer
                    // (72/37/23/27). Applied live, thumb local.
                    var sliderDrag by remember {
                        mutableStateOf<Float?>(null)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement =
                            Arrangement.spacedBy(4.dp)
                    ) {
                        TooltipIconButton(
                            tooltip = "First page",
                            onClick = { goToPage(0) },
                            enabled = currentPage > 0
                        ) {
                            Icon(
                                Icons.Filled.FirstPage,
                                contentDescription = "First page"
                            )
                        }
                        TooltipIconButton(
                            tooltip = stringResource(
                                DesktopRes.string.pdf_previous_page
                            ),
                            onClick = { stepSpread(-1) },
                            enabled = if (continuous) {
                                currentPage > 0
                            } else {
                                spreadIndex > 0
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled
                                    .KeyboardArrowLeft,
                                contentDescription = stringResource(
                                    DesktopRes.string
                                        .pdf_previous_page
                                )
                            )
                        }
                        // One page indicator truth: static
                        // text from currentPage here, the
                        // editable field only in the top bar.
                        // Two editable fields sharing one
                        // focus flag flipped/disagreed.
                        Text(
                            text = if (pageCount > 0) {
                                "${currentPage + 1} / $pageCount"
                            } else {
                                ""
                            },
                            style = MaterialTheme.typography
                                .bodyMedium,
                            maxLines = 1,
                            modifier = Modifier
                                .widthIn(min = 72.dp),
                            textAlign = TextAlign.Center
                        )
                        TooltipIconButton(
                            tooltip = stringResource(
                                DesktopRes.string.pdf_next_page
                            ),
                            onClick = { stepSpread(1) },
                            enabled = if (continuous) {
                                currentPage < pageCount - 1
                            } else {
                                spreadIndex < spreads.lastIndex
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled
                                    .KeyboardArrowRight,
                                contentDescription = stringResource(
                                    DesktopRes.string.pdf_next_page
                                )
                            )
                        }
                        TooltipIconButton(
                            tooltip = "Last page",
                            onClick = { goToPage(pageCount - 1) },
                            enabled = currentPage < pageCount - 1
                        ) {
                            Icon(
                                Icons.Filled.LastPage,
                                contentDescription = "Last page"
                            )
                        }
                        if (PdfBottomGroup.ZOOM_SLIDER in
                            bottomPlan.inRow
                        ) {
                            TooltipIconButton(
                                tooltip = stringResource(
                                    DesktopRes.string.image_zoom_out
                                ),
                                onClick = { zoomStepDirection(-1) }
                            ) {
                                Icon(
                                    Icons.Filled.Remove,
                                    contentDescription =
                                        stringResource(
                                            DesktopRes.string
                                                .image_zoom_out
                                        )
                                )
                            }
                            Slider(
                                value = sliderDrag ?: PdfGear213
                                    .zoomSliderFraction(
                                        bottomPercent ?: 100
                                    ),
                                onValueChange = { fraction ->
                                    sliderDrag = fraction
                                    zoomToPercent(
                                        PdfGear213
                                            .zoomPercentForSlider(
                                                fraction
                                            )
                                    )
                                },
                                onValueChangeFinished = {
                                    sliderDrag = null
                                },
                                valueRange = 0f..1f,
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(max = 560.dp)
                            )
                            TooltipIconButton(
                                tooltip = stringResource(
                                    DesktopRes.string.image_zoom_in
                                ),
                                onClick = { zoomStepDirection(1) }
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription =
                                        stringResource(
                                            DesktopRes.string
                                                .image_zoom_in
                                        )
                                )
                            }
                        }
                        if (PdfBottomGroup.ZOOM_SLIDER !in
                            bottomPlan.inRow
                        ) {
                            Spacer(Modifier.weight(1f))
                        }
                        PdfZoomPercentButton(
                            percent = bottomPercent,
                            fitMode = fitMode,
                            onPreset = { zoomToPercent(it) },
                            onFit = { applyFitMode(it) }
                        )
                        if (bottomPlan.inOverflow.isNotEmpty()) {
                            Box {
                                TooltipIconButton(
                                    tooltip = "More zoom tools",
                                    onClick = {
                                        bottomMoreOpen = true
                                    }
                                ) {
                                    Icon(
                                        Icons.Filled.MoreVert,
                                        contentDescription =
                                            "More zoom tools"
                                    )
                                }
                                DropdownMenu(
                                    expanded = bottomMoreOpen,
                                    onDismissRequest = {
                                        bottomMoreOpen = false
                                    }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(260.dp)
                                            .padding(
                                                horizontal = 16.dp,
                                                vertical = 8.dp
                                            )
                                    ) {
                                        Text(
                                            text = "Zoom " +
                                                "${bottomPercent ?: "—"}%",
                                            style = MaterialTheme
                                                .typography.bodyMedium
                                        )
                                        Slider(
                                            value = sliderDrag
                                                ?: PdfGear213
                                                    .zoomSliderFraction(
                                                        bottomPercent
                                                            ?: 100
                                                    ),
                                            onValueChange = { fraction ->
                                                sliderDrag = fraction
                                                zoomToPercent(
                                                    PdfGear213
                                                        .zoomPercentForSlider(
                                                            fraction
                                                        )
                                                )
                                            },
                                            onValueChangeFinished = {
                                                sliderDrag = null
                                            },
                                            valueRange = 0f..1f,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (saveCopyConfirm) {
            AlertDialog(
                onDismissRequest = { saveCopyConfirm = false },
                title = { Text("Save annotated copy?") },
                text = {
                    Text(
                        "Telegram files cannot be edited in place. Your highlights " +
                            "will be saved as a new file named \"${annotatedCopyName()}\" " +
                            "and uploaded beside the original. The original stays untouched."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        saveCopyConfirm = false
                        saveAnnotatedCopy()
                    }) { Text("Save as \"${annotatedCopyName()}\"") }
                },
                dismissButton = {
                    TextButton(onClick = { saveCopyConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
        // Screenshot armed hint + Copy/Save/Cancel bar (2.1.13).
        if (screenshotArmed) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Screenshot: drag a rectangle on the page",
                    style = MaterialTheme.typography.bodyMedium
                )
                TextButton(onClick = { cancelScreenshot() }) {
                    Text("Cancel")
                }
            }
        }
        if (screenshotReady && rectSelection != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 64.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(onClick = { copyRectAsImage() }) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Copy image")
                }
                OutlinedButton(onClick = { saveRectAsPng() }) {
                    Icon(
                        Icons.Filled.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Save PNG")
                }
                TextButton(onClick = { cancelScreenshot() }) {
                    Text("Cancel")
                }
            }
        }
        // Slide Show overlay (2.1.13): click advances, page
        // pill shows where he is, Esc exits to saved framing.
        if (slideShow) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type ==
                                    PointerEventType.Press
                                ) {
                                    val change = event.changes
                                        .firstOrNull()
                                    if (change != null) {
                                        slideShowStep(
                                            if (change.position.x <
                                                size.width / 3f
                                            ) {
                                                -1
                                            } else {
                                                1
                                            }
                                        )
                                        change.consume()
                                    }
                                }
                            }
                        }
                    }
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh
                            .copy(alpha = 0.9f),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Slide Show  ${currentPage + 1} / " +
                        "$pageCount",
                    style = MaterialTheme.typography.bodyMedium
                )
                TextButton(onClick = { exitSlideShow() }) {
                    Text("Exit (Esc)")
                }
            }
        }
        if (!chromeVisible && !slideShow) {
            TooltipIconButton(
                tooltip = "Show controls (H)",
                onClick = { chromeVisible = true },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
            ) {
                Icon(
                    Icons.Filled.Visibility,
                    contentDescription = "Show controls"
                )
            }
        }
        PdfToastHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
        )
    }
}

private fun flattenOutline(
    entries: List<PdfOutlineEntry>
): List<Pair<PdfOutlineEntry, Int>> {
    val result = mutableListOf<Pair<PdfOutlineEntry, Int>>()
    fun walk(list: List<PdfOutlineEntry>, level: Int) {
        for (entry in list) {
            result += entry to level
            walk(entry.children, level + 1)
        }
    }
    walk(entries, 0)
    return result
}

private enum class PdfDragKind { NONE, TEXT, RECT, PAN }

/** Drag-select state owned by the viewport gesture handler; lives
 * at viewer level, so page-window changes mid-drag cannot kill it. */
private class PdfDragState {
    var kind: PdfDragKind = PdfDragKind.NONE
    var page: Int = -1
    var anchorCell: Int? = null
    /** Press fraction, kept so a press that beat text extraction
     * resolves its anchor cell when the model lands (2.1.6). */
    var anchorFraction: Pair<Float, Float>? = null
    var anchorWord: IntRange? = null
    var wordMode: Boolean = false
    var rectAnchor: Pair<Float, Float>? = null
    var lastPointer: Offset = Offset.Zero
    /** Drag finished before its text model landed: page to
     * press/release fractions, resolved on extraction (2.1.7). */
    var pendingSelection:
        Triple<Int, Pair<Float, Float>, Pair<Float, Float>>? = null
}

/**
 * The Copied confirmation: a small wrap-content pill (max 280 dp),
 * bottom-centre — never the default full-width Material bar.
 */
@Composable
private fun PdfToastHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    // Same swipe/Esc-dismiss pill as every other snackbar
    // (2.1.10); the 520dp shared cap still wraps short text.
    com.drdisagree.teledrive.presentation.components
        .BottomBarSnackbarHost(
        hostState = hostState,
        applyInset = false,
        modifier = modifier.wrapContentWidth()
    )
}

/**
 * One page with its overlays. The page box is [requiredSize] at the
 * true displayed size — a plain width/height modifier was clamped by
 * the LazyColumn/viewport constraints, so zooming past fit-height
 * squeezed the bitmap into the viewport box and the page SHRANK as
 * the percent grew (the 725% field-test bug). At high zoom the page
 * renders as visible tiles instead of one giant bitmap (which failed
 * to a blank placeholder); tiles outside the window do not render.
 *
 * One glued layer (2.1.5): every bitmap is geometry-tagged and drawn
 * only on exact match. On zoom the previous tile set stays as ONE
 * uniformly scaled underlay (FillBounds, top-left, clipped) while
 * the new visible tiles render, then the page swaps atomically —
 * per-tile stale drawing, the ghosting mechanism, is impossible.
 * Bands are page fractions mapped in the overlay draw phase, so a
 * drag redraws one Canvas instead of recomposing the viewer.
 */
@Composable
private fun PdfPage(
    document: PdfiumDocument,
    cache: PdfRenderCache,
    documentKey: String,
    pageIndex: Int,
    pixelWidth: Int,
    pixelHeight: Int,
    rotationQuarter: Int,
    showAnnotations: Boolean,
    invertColours: Boolean,
    textPage: PdfTextPage?,
    findRanges: List<IntRange> = emptyList(),
    currentFindRange: IntRange? = null,
    selectionProvider: () -> IntRange? = { null },
    rectProvider: () -> PdfRectF? = { null },
    onEnsureTextPage: () -> Unit,
    backgroundRender: Boolean = false,
    onBounds: ((PdfPageBounds) -> Unit)? = null,
    onBoundsDispose: ((PdfPageBounds?) -> Unit)? = null,
    // Live viewport bounds (window coords) for tile visibility;
    // null (thumbnails) falls back to the window.
    viewportBoundsProvider: () -> PdfPageBounds? = { null },
    modifier: Modifier = Modifier
) {
    val densityObj = LocalDensity.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(pageIndex, rotationQuarter) { onEnsureTextPage() }
    // This instance's last registered bounds: dispose removes only
    // its own rect, never a newer instance's (2.1.6 dead gesture).
    val lastBounds = remember(pageIndex) { arrayOfNulls<PdfPageBounds>(1) }
    DisposableEffect(pageIndex) {
        onDispose { onBoundsDispose?.invoke(lastBounds[0]) }
    }
    val selectionColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val hitColor = Color(0xFFFFEB3B).copy(alpha = 0.45f)
    val currentHitColor = Color(0xFFFF9800).copy(alpha = 0.6f)

    val geometry = PdfTileGeometry(
        documentKey = documentKey,
        pageIndex = pageIndex,
        displayWidth = pixelWidth,
        displayHeight = pixelHeight,
        rotationQuarter = rotationQuarter,
        annotations = showAnnotations
    )
    val swap = remember(documentKey, pageIndex) { PdfPageSwap<PdfRenderedPage>() }
    val generation = remember(documentKey, pageIndex) { PdfRenderGeneration() }
    val visibleTiles = remember(pageIndex) {
        HashSet<PdfGeometry.PdfTile>()
    }
    // Geometry moves during composition (guarded, idempotent) so the
    // very first frame at a new zoom already draws the underlay —
    // never one frame of old tiles at new offsets.
    if (swap.currentGeometry() != geometry) {
        swap.setGeometry(geometry)
        generation.advance()
        visibleTiles.clear()
    }
    var swapVersion by remember(pageIndex) { mutableIntStateOf(0) }
    var visibleVersion by remember(pageIndex) { mutableIntStateOf(0) }
    var retryTick by remember(pageIndex) { mutableIntStateOf(0) }
    // This page's window bounds, as state: the visible tile
    // set is DERIVED from page-vs-viewport geometry each time
    // (2026-12-24), never a remembered HashSet intersected
    // with a new grid after zoom (stale subset = blank/ghost).
    var pageBounds by remember(pageIndex) {
        mutableStateOf<PdfPageBounds?>(null)
    }
    val inFlight = remember(pageIndex) { HashSet<PdfCacheKey>() }

    val tiles = remember(pixelWidth, pixelHeight) {
        if (PdfGeometry.needsTiles(pixelWidth, pixelHeight)) {
            PdfGeometry.tilesFor(pixelWidth, pixelHeight)
        } else {
            listOf(PdfGeometry.PdfTile(0, 0, pixelWidth, pixelHeight))
        }
    }
    val wholePage = tiles.size == 1

    // Render work: visible tiles only, cache first, 70 ms debounce,
    // generation-checked before native work so superseded zoom steps
    // are dropped from the queue instead of running ahead of the
    // current geometry. Jobs are scope-owned: scrolling (visible set
    // change) never cancels a render that is still wanted.
    // Derived visible set: viewport-intersecting tiles + a
    // one-tile prefetch ring, from live bounds. Bounds not yet
    // reported (first frame / just zoomed) falls back to the
    // reported-visible set, then centre tiles — and bounds
    // reporting re-runs this effect via visibleVersion.
    fun derivedVisible(): Set<PdfGeometry.PdfTile> {
        if (wholePage) return tiles.toSet()
        val bounds = pageBounds
        val viewport = viewportBoundsProvider()
        if (bounds != null && viewport != null &&
            bounds.width > 0f && bounds.height > 0f &&
            viewport.width > 0f && viewport.height > 0f
        ) {
            val sx = pixelWidth / bounds.width
            val sy = pixelHeight / bounds.height
            val derived = PdfGear213.viewportTiles(
                tiles,
                viewLeft = (viewport.left - bounds.left) * sx,
                viewTop = (viewport.top - bounds.top) * sy,
                viewRight = (viewport.right - bounds.left) * sx,
                viewBottom = (viewport.bottom - bounds.top) * sy
            )
            if (derived.isNotEmpty()) return derived
        }
        return visibleTiles.intersect(tiles.toSet()).ifEmpty {
            PdfGear213.visibleFallbackTiles(
                tiles, pixelWidth, pixelHeight
            ).toSet()
        }
    }

    LaunchedEffect(
        geometry, visibleVersion, retryTick, pageBounds
    ) {
        val visible = derivedVisible()
        for (tile in visible) {
            cache.get(geometry.cacheKey(tile))?.let { cached ->
                swap.offer(geometry, tile, cached, visible)
            }
        }
        swap.trySwap(visible)
        swapVersion++
        val boundsNow = pageBounds
        val viewportNow = viewportBoundsProvider()
        val centreX = if (boundsNow != null &&
            viewportNow != null && boundsNow.width > 0f
        ) {
            ((viewportNow.left + viewportNow.right) / 2f -
                boundsNow.left) * pixelWidth / boundsNow.width
        } else {
            pixelWidth / 2f
        }
        val centreY = if (boundsNow != null &&
            viewportNow != null && boundsNow.height > 0f
        ) {
            ((viewportNow.top + viewportNow.bottom) / 2f -
                boundsNow.top) * pixelHeight / boundsNow.height
        } else {
            pixelHeight / 2f
        }
        val missing = PdfGear213.tilesCentreFirst(
            swap.missingTiles(visible)
                .filter { geometry.cacheKey(it) !in inFlight },
            centreX, centreY
        )
        if (missing.isEmpty()) return@LaunchedEffect
        val gen = generation.current()
        for (tile in missing) {
            val cacheKey = geometry.cacheKey(tile)
            inFlight += cacheKey
            scope.launch {
                try {
                    // First paint never waits; the debounce only
                    // covers zoom re-renders behind an underlay.
                    delay(
                        PdfGear213.tileRenderDelayMs(
                            swap.underlayTiles().isNotEmpty()
                        )
                    )
                    if (!generation.isCurrent(gen)) return@launch
                    val cached = cache.get(cacheKey)
                    if (cached != null) {
                        swap.offer(
                            geometry, tile, cached,
                            derivedVisible()
                        )
                        swapVersion++
                        return@launch
                    }
                    val request = PdfRenderRequest(
                        pageIndex = pageIndex,
                        pixelWidth = tile.w,
                        pixelHeight = tile.h,
                        startX = -tile.x,
                        startY = -tile.y,
                        displayWidth = pixelWidth,
                        displayHeight = pixelHeight,
                        rotationQuarter = rotationQuarter,
                        renderAnnotations = showAnnotations
                    )
                    val result = withContext(Dispatchers.Default) {
                        document.render(
                            request,
                            isCancelled = {
                                !generation.isCurrent(gen)
                            },
                            background = backgroundRender
                        )
                    }
                    val visibleNow = derivedVisible()
                    if (result != null) {
                        cache.put(cacheKey, result)
                        swap.offer(geometry, tile, result, visibleNow)
                    } else if (generation.isCurrent(gen)) {
                        // Ran and produced nothing: placeholder with
                        // Retry, never a silent white tile. A
                        // superseded render is not a failure.
                        swap.markFailed(geometry, tile, visibleNow)
                    }
                    swapVersion++
                } finally {
                    inFlight -= cacheKey
                }
            }
        }
    }

    // Keyed on swapVersion so tile offers redraw the page.
    val drawn = remember(swapVersion, geometry) { swap.drawnTiles() }
    val underlayGeometry = remember(swapVersion, geometry) {
        swap.underlayGeometry()
    }
    val underlay = remember(swapVersion, geometry) { swap.underlayTiles() }
    val failed = remember(swapVersion, geometry) { swap.failedTiles() }

    val highlightRects = remember(textPage, findRanges) {
        findRanges.flatMap { textPage?.rectsFor(it) ?: emptyList() }
    }
    val currentHighlightRects = remember(textPage, currentFindRange) {
        currentFindRange?.let { textPage?.rectsFor(it) } ?: emptyList()
    }

    Box(
        modifier = modifier
            // Root cause shots 43-48: requiredSize centres
            // content when parent coerces layout size, so a
            // page taller than viewport shifted up by
            // (pageH-viewportH)/2 — top cut, selection bands
            // off the hit-test transform. TopStart unbounded
            // pins the page rectangle to its offset.
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .requiredSize(
                with(densityObj) { pixelWidth.toDp() },
                with(densityObj) { pixelHeight.toDp() }
            )
            .background(Color.White)
            .clipToBounds()
            .onGloballyPositioned { coordinates ->
                val rect = coordinates.boundsInWindow()
                val bounds = PdfPageBounds(
                    rect.left, rect.top, rect.right, rect.bottom
                )
                lastBounds[0] = bounds
                if (pageBounds != bounds) pageBounds = bounds
                onBounds?.invoke(bounds)
            }
    ) {
        // Underlay: the previous geometry scaled by page
        // fractions onto this box (pdfUnderlayTileRect), so the
        // glyph under the zoom anchor stays under it: the box is
        // positioned by the anchored scroll/pan and fractions
        // inside it are preserved, never a top-left drift.
        // Per-tile retire (2.1.12): a tile fully covered by
        // landed exact tiles is dropped, and the rest is clipped
        // out from under exact tiles so no stretched ghost sliver
        // shows at tile borders while the set completes.
        val underlayNeeded = if (
            underlayGeometry != null && underlay.isNotEmpty()
        ) {
            pdfUnderlayTilesStillNeeded(
                underlay, underlayGeometry,
                pixelWidth, pixelHeight, drawn.keys
            )
        } else {
            emptyMap()
        }
        if (underlayGeometry != null && underlayNeeded.isNotEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().drawWithContent {
                    val contentScope = this
                    if (drawn.isEmpty()) {
                        drawContent()
                    } else {
                        val exactPath = Path().apply {
                            drawn.keys.forEach { tile ->
                                addRect(
                                    androidx.compose.ui.geometry.Rect(
                                        tile.x.toFloat(),
                                        tile.y.toFloat(),
                                        (tile.x + tile.w).toFloat(),
                                        (tile.y + tile.h).toFloat()
                                    )
                                )
                            }
                        }
                        clipPath(exactPath, ClipOp.Difference) {
                            contentScope.drawContent()
                        }
                    }
                }
            ) {
                underlayNeeded.forEach { (tile, rendered) ->
                    val rect = pdfUnderlayTileRect(
                        tile,
                        underlayGeometry.displayWidth,
                        underlayGeometry.displayHeight,
                        pixelWidth, pixelHeight
                    )
                    key("underlay", tile.x, tile.y, tile.w, tile.h) {
                        PdfTileImage(
                            rendered = rendered,
                            invertColours = invertColours,
                            modifier = Modifier
                                .offset {
                                    IntOffset(rect.left, rect.top)
                                }
                                .requiredSize(
                                    with(densityObj) {
                                        rect.width.toDp()
                                    },
                                    with(densityObj) {
                                        rect.height.toDp()
                                    }
                                )
                        )
                    }
                }
            }
        }
        // Exact-geometry tiles, keyed by tile + display size so tile
        // state can never be reused across a grid shape change.
        tiles.forEach { tile ->
            key(tile.x, tile.y, pixelWidth, pixelHeight) {
                PdfTileBox(
                    tile = tile,
                    rendered = drawn[tile],
                    failed = tile in failed,
                    hasUnderlay = underlay.isNotEmpty(),
                    wholePage = wholePage,
                    pageIndex = pageIndex,
                    invertColours = invertColours,
                    onVisibleChange = { isVisible ->
                        val changed = if (isVisible) {
                            visibleTiles.add(tile)
                        } else {
                            visibleTiles.remove(tile)
                        }
                        if (changed) visibleVersion++
                    },
                    onRetry = {
                        swap.clearFailed(tile)
                        retryTick++
                    },
                    viewportBoundsProvider =
                        viewportBoundsProvider,
                    modifier = Modifier.offset {
                        IntOffset(tile.x, tile.y)
                    }
                )
            }
        }
        // Selection / find overlay: fraction rects mapped to this
        // box in the draw phase. Selection state is read here, so a
        // mouse-move redraws this Canvas only.
        Canvas(modifier = Modifier.fillMaxSize()) {
            fun drawFractionRect(rect: PdfRectF, color: Color) {
                val px = PdfViewerMath.fractionRectToPx(
                    rect, size.width.toInt(), size.height.toInt()
                )
                drawRect(
                    color = color,
                    topLeft = Offset(px.left, px.top),
                    size = Size(px.width, px.height)
                )
            }
            highlightRects.forEach { drawFractionRect(it, hitColor) }
            currentHighlightRects.forEach {
                drawFractionRect(it, currentHitColor)
            }
            val range = selectionProvider()
            if (range != null && textPage != null) {
                textPage.rectsFor(range).forEach {
                    drawFractionRect(it, selectionColor)
                }
            }
            rectProvider()?.let { drawFractionRect(it, selectionColor) }
        }
        // Blank-white page with no sign (2.1.7 addendum): while
        // the first bitmap renders, the page says so with a
        // spinner and its page number. Thumbnails stay quiet.
        if (drawn.isEmpty() && underlay.isEmpty() && failed.isEmpty() &&
            pixelWidth > 200
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    strokeWidth = 3.dp
                )
                Text(
                    text = "Loading page ${pageIndex + 1}…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
            }
        }
    }
}

/** Named opening stage: spinner + file, never blank white. */
@Composable
private fun PdfOpeningState(
    fileName: String,
    stageText: String = "Opening $fileName\u2026"
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(
            12.dp, Alignment.CenterVertically
        )
    ) {
        CircularProgressIndicator(modifier = Modifier.size(44.dp))
        Text(
            text = stageText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/** One tile slot: exact bitmap, failed placeholder, or transparent
 * (the underlay / white page shows through while rendering). */
@Composable
private fun PdfTileBox(
    tile: PdfGeometry.PdfTile,
    rendered: PdfRenderedPage?,
    failed: Boolean,
    hasUnderlay: Boolean = false,
    wholePage: Boolean,
    pageIndex: Int,
    invertColours: Boolean,
    onVisibleChange: (Boolean) -> Unit,
    onRetry: () -> Unit,
    viewportBoundsProvider: () -> PdfPageBounds? = { null },
    modifier: Modifier = Modifier
) {
    val densityObj = LocalDensity.current
    val windowSize = LocalWindowInfo.current.containerSize
    // Dispose removes this tile from the visible set: a tile
    // box keyed to an old grid must not linger as "visible"
    // for the new geometry (2026-12-24 stale bookkeeping).
    DisposableEffect(tile) {
        onDispose { onVisibleChange(false) }
    }
    Box(
        modifier = modifier
            .requiredSize(
                with(densityObj) { tile.w.toDp() },
                with(densityObj) { tile.h.toDp() }
            )
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                // Visible = intersects the VIEWPORT (2.1.12),
                // not merely the window: tiles under the header
                // or beside a panel are not visible work.
                val viewport = viewportBoundsProvider()
                onVisibleChange(
                    if (viewport != null &&
                        viewport.width > 0f && viewport.height > 0f
                    ) {
                        bounds.right > viewport.left &&
                            bounds.left < viewport.right &&
                            bounds.bottom > viewport.top &&
                            bounds.top < viewport.bottom
                    } else {
                        bounds.right > 0f && bounds.bottom > 0f &&
                            bounds.left < windowSize.width &&
                            bounds.top < windowSize.height
                    }
                )
            }
    ) {
        when {
            rendered != null -> PdfTileImage(
                rendered = rendered,
                invertColours = invertColours,
                modifier = Modifier.fillMaxSize()
            )
            failed -> Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(
                        DesktopRes.string.pdf_page_render_failed,
                        pageIndex + 1
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onRetry) {
                    Text(stringResource(DesktopRes.string.pdf_retry))
                }
            }
            wholePage && !hasUnderlay -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(
                        DesktopRes.string.pdf_page_label, pageIndex + 1
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
            }
            else -> Unit
        }
    }
}

/** A tile bitmap filling its box exactly: FillBounds, top-left —
 * never the centred letterbox that offset stale glyphs. */
@Composable
private fun PdfTileImage(
    rendered: PdfRenderedPage,
    invertColours: Boolean,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(rendered) { rendered.toImageBitmap() }
    Image(
        bitmap = bitmap,
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.FillBounds,
        alignment = Alignment.TopStart,
        colorFilter = if (invertColours) INVERT_FILTER else null
    )
}

/**
 * Scrollbar over a continuous-mode scroll offset: the thumb
 * reads the same state the viewport scrolls by, and dragging it
 * writes that state (clamped by the layout).
 */
@OptIn(ExperimentalFoundationApi::class)
private class PdfOffsetScrollbarAdapter(
    private val maxScroll: Float,
    private val offset: () -> Float,
    private val onScroll: (Float) -> Unit
) : ScrollbarAdapter {
    override val scrollOffset: Float
        get() = offset().coerceIn(0f, maxScroll.coerceAtLeast(0f))

    override fun maxScrollOffset(containerSize: Int): Float =
        maxScroll.coerceAtLeast(0f)

    override suspend fun scrollTo(containerSize: Int, scrollOffset: Float) {
        onScroll(scrollOffset)
    }
}

/**
 * Scrollbar over paged-mode pan: offset 0 = left/top edge in view
 * (pan = +maxPan), max offset = right/bottom edge (pan = -maxPan).
 */
@OptIn(ExperimentalFoundationApi::class)
private class PanScrollbarAdapter(
    private val maxPan: Float,
    private val pan: Float,
    private val onPan: (Float) -> Unit
) : ScrollbarAdapter {
    override val scrollOffset: Float
        get() = (maxPan - pan.coerceIn(-maxPan, maxPan)).coerceAtLeast(0f)

    override fun maxScrollOffset(containerSize: Int): Float =
        (2f * maxPan).coerceAtLeast(0f)

    override suspend fun scrollTo(containerSize: Int, scrollOffset: Float) {
        onPan((maxPan - scrollOffset).coerceIn(-maxPan, maxPan))
    }
}

/**
 * One grouped PDF toolbar button (2.1.7): real outlined button,
 * neutral colours, fixed 36dp height so every group aligns.
 */
/**
 * Zoom % as a control (PDFGear, 2.1.13): click opens presets
 * 25-600% plus Fit page / Fit width / Actual size, with the
 * current choice checked. Used in the top cluster and the
 * bottom bar so both stay in sync by construction.
 */
@Composable
private fun PdfZoomPercentButton(
    percent: Int?,
    fitMode: PdfFitMode,
    onPreset: (Int) -> Unit,
    onFit: (PdfFitMode) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        // Fixed-width readout: 2<->3 digit changes must not
        // resize the cluster and shift neighbours (garbled %).
        PdfToolbarTextButton(
            text = if (percent != null) "$percent%" else "—%",
            modifier = Modifier.widthIn(min = 68.dp)
        ) { menuOpen = true }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false }
        ) {
            PdfGear213.ZOOM_PRESETS.forEach { preset ->
                DropdownMenuItem(
                    text = { Text("$preset%") },
                    leadingIcon = {
                        if (fitMode == PdfFitMode.CUSTOM &&
                            percent == preset
                        ) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null
                            )
                        }
                    },
                    onClick = {
                        menuOpen = false
                        onPreset(preset)
                    }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Fit page") },
                leadingIcon = {
                    if (fitMode == PdfFitMode.PAGE) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null
                        )
                    }
                },
                onClick = {
                    menuOpen = false
                    onFit(PdfFitMode.PAGE)
                }
            )
            DropdownMenuItem(
                text = { Text("Fit width") },
                leadingIcon = {
                    if (fitMode == PdfFitMode.WIDTH) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null
                        )
                    }
                },
                onClick = {
                    menuOpen = false
                    onFit(PdfFitMode.WIDTH)
                }
            )
            DropdownMenuItem(
                text = { Text("Actual size (100%)") },
                leadingIcon = {
                    if (fitMode == PdfFitMode.ACTUAL) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null
                        )
                    }
                },
                onClick = {
                    menuOpen = false
                    onFit(PdfFitMode.ACTUAL)
                }
            )
        }
    }
}

@Composable
private fun PdfToolbarTextButton(
    text: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp, MaterialTheme.colorScheme.outlineVariant
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        modifier = modifier.height(36.dp)
    ) {
        Text(
            text = text,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

/** One segment of the Outline/Pages/Favorites tab group. */
@Composable
private fun PdfPanelTabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        modifier = Modifier.height(32.dp)
    ) {
        Text(text = text, maxLines = 1)
    }
}
