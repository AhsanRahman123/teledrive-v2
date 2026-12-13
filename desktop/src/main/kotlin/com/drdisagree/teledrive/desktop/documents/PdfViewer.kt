package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.ScrollbarAdapter
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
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
import com.drdisagree.teledrive.desktop.resources.pdf_percent_read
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
import kotlinx.coroutines.async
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
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        return
    }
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
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val densityObj = LocalDensity.current
    val dpiScale = densityObj.density * (96f / 72f)
    val snackbarHostState = remember { SnackbarHostState() }
    val cache = remember(file.id) { PdfRenderCache() }
    val initialState = remember(file.id) { stateStore.stateFor(file.id) }

    var document by remember(file.id) { mutableStateOf<PdfiumDocument?>(null) }
    var opening by remember(file.id) { mutableStateOf(true) }
    var openFailed by remember(file.id) { mutableStateOf(false) }
    var pageSizes by remember(file.id) { mutableStateOf<List<PdfSizeF>>(emptyList()) }
    var outline by remember(file.id) { mutableStateOf<List<PdfOutlineEntry>>(emptyList()) }

    var currentPage by remember(file.id) {
        mutableIntStateOf(initialState.page.coerceAtLeast(0))
    }
    var zoom by remember(file.id) { mutableFloatStateOf(initialState.zoom) }
    var fitMode by remember(file.id) {
        mutableStateOf(
            runCatching { PdfFitMode.valueOf(initialState.fitMode) }
                .getOrDefault(PdfFitMode.ACTUAL)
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
    var findFieldFocused by remember { mutableStateOf(false) }
    var pageFieldFocused by remember { mutableStateOf(false) }
    var pageFieldText by remember(file.id) { mutableStateOf("") }
    var selectionPage by remember(file.id) { mutableIntStateOf(-1) }
    var selectionRange by remember(file.id) { mutableStateOf<IntRange?>(null) }
    // Ctrl+drag rectangle (scanned pages too): copy-as-image area.
    var rectPage by remember(file.id) { mutableIntStateOf(-1) }
    var rectSelection by remember(file.id) { mutableStateOf<PdfRectF?>(null) }
    var saveCopyConfirm by remember(file.id) { mutableStateOf(false) }
    // Middle-mouse autoscroll anchor/current (SumatraPDF discipline).
    var autoscrollAnchor by remember(file.id) { mutableStateOf<Offset?>(null) }
    var autoscrollPos by remember(file.id) { mutableStateOf(Offset.Zero) }

    val textPages = remember(file.id) { mutableStateMapOf<Triple<Int, Int, Int>, PdfTextPage>() }
    val horizontalScrollState = rememberScrollState()
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialState.page.coerceAtLeast(0),
        initialFirstVisibleItemScrollOffset = initialState.scrollOffsetPx.coerceAtLeast(0)
    )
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

    // ---- geometry helpers (composition-time, snapshot reads) ----

    fun rotatedSize(page: Int): PdfSizeF {
        val size = pageSizes.getOrNull(page) ?: return PdfSizeF(612f, 792f)
        return if (rotationQuarter % 2 != 0) {
            PdfSizeF(size.height, size.width)
        } else {
            size
        }
    }

    fun scaleForPage(page: Int): Float {
        val size = rotatedSize(page)
        // Facing/book: both pages share the viewport width, so the
        // spread fits instead of each page running off both edges.
        val pagesAcross = if (continuous) {
            1
        } else {
            spreads.firstOrNull { page in it }?.size ?: 1
        }
        val fit = PdfViewerMath.spreadFitScale(
            fitMode, size.width, size.height,
            viewport.width.toFloat(), viewport.height.toFloat(), dpiScale,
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

    fun textKey(page: Int): Triple<Int, Int, Int> =
        Triple(page, rotationQuarter, scaleForPage(page).toBits())

    fun currentTextPage(page: Int): PdfTextPage? {
        textPages[textKey(page)]?.let { return it }
        // While the text layer for the new scale is still extracting,
        // scale the previous one instead of dropping it: selection and
        // find highlights stay glued to the glyphs at every zoom
        // instead of flickering out or sitting at the old size.
        val scale = scaleForPage(page)
        val previous = textPages.entries
            .filter { it.key.first == page && it.key.second == rotationQuarter }
            .maxByOrNull { it.key.third }
            ?: return null
        val previousScale = Float.fromBits(previous.key.third)
        if (previousScale <= 0f) return previous.value
        return previous.value.scaled(scale / previousScale)
    }

    fun ensureTextPage(page: Int) {
        val doc = document ?: return
        val key = textKey(page)
        if (textPages.containsKey(key)) return
        val scale = scaleForPage(page)
        val rotation = rotationQuarter
        scope.launch {
            val extracted = withContext(Dispatchers.Default) {
                doc.textPage(page, rotation, scale)
            }
            if (extracted != null) {
                textPages[key] = extracted
                // Capped (memory rule): keep the newest layers only.
                while (textPages.size > 24) {
                    val eldest = textPages.keys.firstOrNull { it != key }
                        ?: break
                    textPages.remove(eldest)
                }
            }
        }
    }

    // ---- state persistence ----

    class SnapshotHolder {
        var snapshot: DocumentViewState = DocumentViewState()
    }

    val holder = remember(file.id) { SnapshotHolder() }
    holder.snapshot = initialState
    SideEffect {
        holder.snapshot = DocumentViewState(
            page = currentPage,
            firstVisiblePage = currentPage,
            scrollOffsetPx = if (continuous) listState.firstVisibleItemScrollOffset else 0,
            zoom = zoom,
            rotationQuarter = rotationQuarter,
            continuous = continuous,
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
                currentPage, zoom, rotationQuarter, continuous, spreadMode.name,
                fitMode.name,
                invertColours, favorites, annotations
            )
        }.collectLatest {
            delay(600)
            stateStore.save(file.id, holder.snapshot)
        }
    }
    val latestDocument by rememberUpdatedState(document)
    DisposableEffect(file.id) {
        onDispose {
            stateStore.save(file.id, holder.snapshot)
            runCatching { latestDocument?.close() }
            cache.clear()
        }
    }

    // ---- open the document ----

    LaunchedEffect(file.id, path) {
        focusRequester.requestFocus()
        opening = true
        openFailed = false
        val opened = withContext(Dispatchers.IO) { PdfiumDocument.open(path) }
        if (opened == null) {
            openFailed = true
            opening = false
            return@LaunchedEffect
        }
        // Saved annotations go back onto the freshly opened engine document
        // before the first render, so they show exactly as they were left.
        if (initialState.annotations.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                initialState.annotations.forEach { opened.addAnnotation(it.toModel()) }
            }
        }
        document = opened
        currentPage = currentPage.coerceIn(0, (opened.pageCount - 1).coerceAtLeast(0))
        opening = false
        val sizes = withContext(Dispatchers.IO) {
            (0 until opened.pageCount).map { opened.pageSizePoints(it) }
        }
        pageSizes = sizes
        outline = withContext(Dispatchers.IO) { opened.outline() }
    }

    // Track the visible page in continuous mode.
    LaunchedEffect(listState, continuous) {
        if (!continuous) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }.collect { currentPage = it }
    }

    LaunchedEffect(currentPage) {
        if (!pageFieldFocused) pageFieldText = (currentPage + 1).toString()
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
                    listState.scrollBy(stepY)
                    horizontalScrollState.scrollBy(stepX)
                } else {
                    val spread = spreads.getOrNull(spreadIndex) ?: emptyList()
                    val displays = spread.map { displayFor(it) }
                    val spreadWidth = displays.sumOf { it.second } +
                        (spread.size - 1).coerceAtLeast(0) * 16
                    val spreadHeight = displays.maxOfOrNull { it.third } ?: 0
                    val maxPanX = max(0f, (spreadWidth - viewport.width) / 2f)
                    val maxPanY = max(0f, (spreadHeight - viewport.height) / 2f)
                    panX = (panX - stepX).coerceIn(-maxPanX, maxPanX)
                    panY = (panY - stepY).coerceIn(-maxPanY, maxPanY)
                }
            }
            delay(16)
        }
    }
    // Pan belongs to one framing: a new page, fit or rotation recentres.
    LaunchedEffect(currentPage, fitMode, rotationQuarter, continuous) {
        panX = 0f
        panY = 0f
    }

    // ---- navigation / zoom actions ----

    fun goToPage(page: Int) {
        if (pageCount <= 0) return
        val target = page.coerceIn(0, pageCount - 1)
        currentPage = target
        if (continuous) {
            scope.launch { listState.scrollToItem(target) }
        }
    }

    fun stepSpread(delta: Int) {
        if (continuous) {
            scope.launch {
                listState.animateScrollBy(delta * viewport.height * 0.9f)
            }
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
        if (clamped == oldScale) return
        val ratio = clamped / oldScale
        fitMode = PdfFitMode.CUSTOM
        zoom = clamped / dpiScale
        if (!continuous && cursor != null && viewport.width > 0) {
            // Keep the page point under the cursor under the cursor.
            val cx = cursor.x - viewport.width / 2f
            val cy = cursor.y - viewport.height / 2f
            panX = cx - (cx - panX) * ratio
            panY = cy - (cy - panY) * ratio
        }
        if (continuous) {
            val anchorPage = listState.firstVisibleItemIndex
            val anchorOffset = listState.firstVisibleItemScrollOffset
            val horizontal = horizontalScrollState.value
            val cursorX = cursor?.x ?: (viewport.width / 2f)
            scope.launch {
                listState.scrollToItem(anchorPage, (anchorOffset * ratio).toInt())
                horizontalScrollState.scrollTo(
                    ((horizontal + cursorX) * ratio - cursorX).toInt().coerceAtLeast(0)
                )
            }
        }
    }

    fun zoomStep(factor: Float, cursor: Offset? = null) =
        applyZoom(scaleForPage(currentPage) * factor, cursor)

    fun resetZoomToFit() {
        // Ctrl+0 = actual size, the default framing (2.1.2 verdict).
        fitMode = PdfFitMode.ACTUAL
        zoom = 1f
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

    LaunchedEffect(findOpen, findQuery, document, rotationQuarter) {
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
            val scale = scaleForPage(page)
            val extracted = withContext(Dispatchers.Default) {
                doc.textPage(page, rotationQuarter, scale)
            } ?: continue
            textPages[Triple(page, rotationQuarter, scale.toBits())] = extracted
            if (extracted.text.isNotEmpty()) anyText = true
            val pageHits = extracted.findAll(findQuery).map { FindHit(page, it) }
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

    fun annotateSelection(underline: Boolean) {
        val range = selectionRange ?: return
        val page = selectionPage
        val textPage = currentTextPage(page) ?: return
        val size = pageSizes.getOrNull(page) ?: return
        val scale = scaleForPage(page)
        val rects = textPage.rectsFor(range).map {
            PdfViewerMath.displayRectToPagePoints(
                it, scale, rotationQuarter, size.width, size.height
            )
        }
        if (rects.isEmpty()) return
        val record = PdfAnnotationRecord(
            pageIndex = page,
            rects = rects,
            underline = underline,
            colorArgb = if (underline) UNDERLINE_COLOR else HIGHLIGHT_COLOR
        )
        val doc = document ?: return
        // Two-way door: the same button on the same selection
        // cancels the annotation instead of stacking a second one.
        val existingIndex = PdfAnnotationToggle.matchIndex(
            annotations.map { it.toModel() }, record
        )
        if (existingIndex >= 0) {
            val existing = annotations[existingIndex]
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    doc.removeAnnotation(existing.toModel())
                }
                if (ok) {
                    annotations = annotations - existing
                    annotationVersion++
                    selectionRange = null
                    pushUndo {
                        scope.launch {
                            val restored = withContext(Dispatchers.IO) {
                                doc.addAnnotation(existing.toModel())
                            }
                            if (restored) {
                                annotations = annotations + existing
                                annotationVersion++
                            }
                        }
                    }
                }
            }
            return
        }
        scope.launch {
            val ok = withContext(Dispatchers.IO) { doc.addAnnotation(record) }
            if (ok) {
                val saved = SerializablePdfAnnotation.fromModel(record)
                annotations = annotations + saved
                annotationVersion++
                selectionRange = null
                pushUndo {
                    scope.launch {
                        val removed = withContext(Dispatchers.IO) {
                            doc.removeAnnotation(record)
                        }
                        if (removed) {
                            annotations = annotations - saved
                            annotationVersion++
                        }
                    }
                }
            }
        }
    }

    fun copySelection() {
        val range = selectionRange ?: return
        val textPage = currentTextPage(selectionPage) ?: return
        val text = PdfTextPage.reflow(textPage.textFor(range))
        if (text.isNotEmpty()) {
            clipboard.setText(AnnotatedString(text))
            scope.launch {
                snackbarHostState.showSnackbar(getString(DesktopRes.string.pdf_copied))
            }
        }
    }

    fun annotatedCopyName(): String =
        file.name.substringBeforeLast('.', file.name) + " (annotated).pdf"

    fun copyRectAsImage() {
        val doc = document ?: return
        val rect = rectSelection ?: return
        val page = rectPage
        if (page < 0) return
        val (scale, pixelW, pixelH) = displayFor(page)
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val rendered = doc.render(
                        PdfRenderRequest(pageIndex = page, pixelWidth = pixelW, pixelHeight = pixelH, rotationQuarter = rotationQuarter, renderAnnotations = true)
                    ) { false } ?: return@runCatching false
                    val x0 = rect.left.toInt().coerceIn(0, pixelW - 1)
                    val y0 = rect.top.toInt().coerceIn(0, pixelH - 1)
                    val w = rect.width.toInt().coerceIn(1, pixelW - x0)
                    val h = rect.height.toInt().coerceIn(1, pixelH - y0)
                    val image = java.awt.image.BufferedImage(
                        w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB
                    )
                    for (y in 0 until h) {
                        for (x in 0 until w) {
                            val at = ((y0 + y) * pixelW + (x0 + x)) * 4
                            val b = rendered.bgra[at].toInt() and 0xFF
                            val g = rendered.bgra[at + 1].toInt() and 0xFF
                            val r = rendered.bgra[at + 2].toInt() and 0xFF
                            image.setRGB(x, y, (0xFF shl 24) or (r shl 16) or (g shl 8) or b)
                        }
                    }
                    val transferable = object :
                        java.awt.datatransfer.Transferable {
                        override fun getTransferDataFlavors() =
                            arrayOf(java.awt.datatransfer.DataFlavor.imageFlavor)
                        override fun isDataFlavorSupported(
                            flavor: java.awt.datatransfer.DataFlavor?
                        ) = flavor == java.awt.datatransfer.DataFlavor.imageFlavor
                        override fun getTransferData(
                            flavor: java.awt.datatransfer.DataFlavor?
                        ): Any = image
                    }
                    java.awt.Toolkit.getDefaultToolkit().systemClipboard
                        .setContents(transferable, null)
                    true
                }.getOrDefault(false)
            }
            snackbarHostState.showSnackbar(
                if (ok) "Rectangle copied as image" else "Could not copy that area"
            )
        }
    }

    fun saveAnnotatedCopy() {
        val doc = document ?: return
        scope.launch {
            val base = file.name.substringBeforeLast('.', file.name)
            val target = File(
                System.getProperty("java.io.tmpdir"),
                annotatedCopyName()
            )
            val ok = withContext(Dispatchers.IO) { doc.saveCopyTo(target) }
            if (ok) {
                onUploadCopy(target)
                snackbarHostState.showSnackbar(
                    getString(DesktopRes.string.pdf_annotated_uploading)
                )
            } else {
                snackbarHostState.showSnackbar(
                    getString(DesktopRes.string.pdf_annotated_save_failed)
                )
            }
        }
    }

    // ---- root ----

    val fullscreen = com.drdisagree.teledrive.desktop.ui
        .LocalFullscreenController.current
    // Escape ladder layer: find, then selection, then the save
    // dialog close before fullscreen exits.
    val pdfEscapeState by rememberUpdatedState(
        Triple(findOpen, selectionRange != null, saveCopyConfirm)
    )
    DisposableEffect(fullscreen) {
        val unregister = fullscreen?.registerEscapeHandler {
            val (find, selection, save) = pdfEscapeState
            when {
                find -> {
                    closeFind()
                    true
                }

                selection -> {
                    selectionRange = null
                    rectSelection = null
                    true
                }

                save -> {
                    saveCopyConfirm = false
                    true
                }

                else -> false
            }
        }
        onDispose { unregister?.invoke() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (event.isCtrlPressed && event.key == Key.F) {
                    chromeVisible = true
                    findOpen = true
                    return@onPreviewKeyEvent true
                }
                if (event.key == Key.Escape && findOpen) {
                    closeFind()
                    return@onPreviewKeyEvent true
                }
                if (event.key == Key.Escape && selectionRange != null) {
                    selectionRange = null
                    rectSelection = null
                    return@onPreviewKeyEvent true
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
                    ensureTextPage(currentPage)
                    val textPage = currentTextPage(currentPage)
                    if (textPage != null && textPage.chars.isNotEmpty()) {
                        selectionPage = currentPage
                        selectionRange = 0..textPage.chars.lastIndex
                    }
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

                    Key.Spacebar -> {
                        stepSpread(if (event.isShiftPressed) -1 else 1)
                        true
                    }

                    Key.DirectionDown -> {
                        if (continuous) {
                            scope.launch { listState.animateScrollBy(120f) }
                        } else {
                            stepSpread(1)
                        }
                        true
                    }

                    Key.DirectionUp -> {
                        if (continuous) {
                            scope.launch { listState.animateScrollBy(-120f) }
                        } else {
                            stepSpread(-1)
                        }
                        true
                    }

                    Key.DirectionRight -> {
                        if (!continuous) stepSpread(1)
                        !continuous
                    }

                    Key.DirectionLeft -> {
                        if (!continuous) stepSpread(-1)
                        !continuous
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
                        zoomStep(1.25f)
                        true
                    }

                    Key.Minus, Key.NumPadSubtract -> {
                        zoomStep(1f / 1.25f)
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
            if (folderDocuments.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    folderDocuments.forEach { docFile ->
                        FilterChip(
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
            }

            // ---- toolbar ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TextButton(
                    onClick = {
                        panelTab = if (panelTab == PanelTab.OUTLINE) null else PanelTab.OUTLINE
                    }
                ) { Text(stringResource(DesktopRes.string.pdf_outline)) }
                TextButton(
                    onClick = {
                        panelTab = if (panelTab == PanelTab.PAGES) null else PanelTab.PAGES
                    }
                ) { Text(stringResource(DesktopRes.string.pdf_pages)) }
                TextButton(
                    onClick = {
                        panelTab =
                            if (panelTab == PanelTab.FAVORITES) null else PanelTab.FAVORITES
                    }
                ) { Text(stringResource(DesktopRes.string.pdf_favorites)) }
                Spacer(Modifier.width(8.dp))
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.pdf_previous_page),
                    onClick = { stepSpread(-1) },
                    enabled = if (continuous) true else spreadIndex > 0
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(DesktopRes.string.pdf_previous_page)
                    )
                }
                OutlinedTextField(
                    value = pageFieldText,
                    onValueChange = { pageFieldText = it.filter { ch -> ch.isDigit() }.take(6) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        pageFieldText.toIntOrNull()?.let { goToPage(it - 1) }
                    }),
                    modifier = Modifier
                        .width(64.dp)
                        .onFocusChanged { pageFieldFocused = it.isFocused }
                        .reportTextInputFocus()
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown &&
                                (event.key == Key.Enter || event.key == Key.NumPadEnter)
                            ) {
                                pageFieldText.toIntOrNull()?.let { goToPage(it - 1) }
                                true
                            } else {
                                false
                            }
                        }
                )
                Text(
                    text = if (pageCount > 0) {
                        stringResource(DesktopRes.string.pdf_page_of, pageCount)
                    } else {
                        ""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.pdf_next_page),
                    onClick = { stepSpread(1) },
                    enabled = if (continuous) true else spreadIndex < spreads.lastIndex
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(DesktopRes.string.pdf_next_page)
                    )
                }
                if (pageCount > 0) {
                    Text(
                        text = stringResource(
                            DesktopRes.string.pdf_percent_read,
                            (currentPage + 1) * 100 / pageCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box {
                    var layoutMenuOpen by remember { mutableStateOf(false) }
                    TextButton(onClick = { layoutMenuOpen = true }) {
                        Text(
                            stringResource(
                                when {
                                    continuous ->
                                        DesktopRes.string.pdf_layout_continuous
                                    spreadMode == PdfSpreadMode.FACING ->
                                        DesktopRes.string.pdf_layout_facing
                                    spreadMode == PdfSpreadMode.BOOK ->
                                        DesktopRes.string.pdf_layout_book
                                    else -> DesktopRes.string.pdf_layout_single
                                }
                            )
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = layoutMenuOpen,
                        onDismissRequest = { layoutMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(DesktopRes.string.pdf_layout_continuous))
                            },
                            onClick = {
                                continuous = true
                                layoutMenuOpen = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(DesktopRes.string.pdf_layout_single)) },
                            onClick = {
                                continuous = false
                                spreadMode = PdfSpreadMode.SINGLE
                                layoutMenuOpen = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(DesktopRes.string.pdf_layout_facing)) },
                            onClick = {
                                continuous = false
                                spreadMode = PdfSpreadMode.FACING
                                layoutMenuOpen = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(DesktopRes.string.pdf_layout_book)) },
                            onClick = {
                                continuous = false
                                spreadMode = PdfSpreadMode.BOOK
                                layoutMenuOpen = false
                            }
                        )
                    }
                }
                Box {
                    var fitMenuOpen by remember { mutableStateOf(false) }
                    TextButton(onClick = { fitMenuOpen = true }) {
                        Text(
                            stringResource(
                                when (fitMode) {
                                    PdfFitMode.PAGE -> DesktopRes.string.pdf_fit_page
                                    PdfFitMode.WIDTH, PdfFitMode.CONTENT ->
                                        DesktopRes.string.pdf_fit_width
                                    PdfFitMode.HEIGHT -> DesktopRes.string.pdf_fit_height
                                    PdfFitMode.ACTUAL -> DesktopRes.string.pdf_fit_actual
                                    PdfFitMode.CUSTOM -> DesktopRes.string.pdf_fit_custom
                                }
                            )
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = fitMenuOpen,
                        onDismissRequest = { fitMenuOpen = false }
                    ) {
                        val modes = listOf(
                            PdfFitMode.PAGE to DesktopRes.string.pdf_fit_page,
                            PdfFitMode.WIDTH to DesktopRes.string.pdf_fit_width,
                            PdfFitMode.HEIGHT to DesktopRes.string.pdf_fit_height,
                            PdfFitMode.ACTUAL to DesktopRes.string.pdf_fit_actual
                        )
                        modes.forEach { (mode, label) ->
                            DropdownMenuItem(
                                text = { Text(stringResource(label)) },
                                onClick = {
                                    fitMode = mode
                                    zoom = 1f
                                    fitMenuOpen = false
                                }
                            )
                        }
                        if (fitMode == PdfFitMode.CUSTOM) {
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(DesktopRes.string.pdf_fit_custom))
                                },
                                onClick = { fitMenuOpen = false }
                            )
                        }
                    }
                }
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.image_zoom_out),
                    onClick = { zoomStep(1f / 1.25f) }) {
                    Icon(
                        Icons.Filled.Remove,
                        contentDescription = stringResource(DesktopRes.string.image_zoom_out)
                    )
                }
                // The percent is also the actual-size button: click
                // it for 100%, where a higher percent always means a
                // bigger page.
                TextButton(
                    onClick = {
                        fitMode = PdfFitMode.ACTUAL
                        zoom = 1f
                    }
                ) {
                    Text(
                        text = stringResource(
                            DesktopRes.string.image_zoom_percent,
                            PdfGeometry.zoomPercent(scaleForPage(currentPage), dpiScale)
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.image_zoom_in),
                    onClick = { zoomStep(1.25f) }) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = stringResource(DesktopRes.string.image_zoom_in)
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.image_rotate_left),
                    onClick = {
                        val before = rotationQuarter
                        rotationQuarter = PdfViewerMath.rotateQuarter(rotationQuarter, clockwise = false)
                        pushUndo { rotationQuarter = before }
                    }) {
                    Icon(
                        Icons.Filled.RotateLeft,
                        contentDescription = stringResource(DesktopRes.string.image_rotate_left)
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.image_rotate_right),
                    onClick = {
                        val before = rotationQuarter
                        rotationQuarter = PdfViewerMath.rotateQuarter(rotationQuarter, clockwise = true)
                        pushUndo { rotationQuarter = before }
                    }) {
                    Icon(
                        Icons.Filled.RotateRight,
                        contentDescription = stringResource(DesktopRes.string.image_rotate_right)
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.pdf_invert_colours),
                    onClick = {
                        invertColours = !invertColours
                        pushUndo { invertColours = !invertColours }
                    }) {
                    Icon(
                        Icons.Filled.InvertColors,
                        contentDescription = stringResource(DesktopRes.string.pdf_invert_colours),
                        tint = if (invertColours) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource( if (showAnnotations) { DesktopRes.string.pdf_hide_annotations } else { DesktopRes.string.pdf_show_annotations } ),
                    onClick = { showAnnotations = !showAnnotations }) {
                    Icon(
                        if (showAnnotations) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        tint = if (showAnnotations) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentDescription = stringResource(
                            if (showAnnotations) {
                                DesktopRes.string.pdf_hide_annotations
                            } else {
                                DesktopRes.string.pdf_show_annotations
                            }
                        )
                    )
                }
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
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.pdf_find),
                    onClick = { findOpen = true }) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = stringResource(DesktopRes.string.pdf_find)
                    )
                }
                TooltipIconButton(
                    tooltip = "Hide controls (H)",
                    onClick = { chromeVisible = false }) {
                    Icon(
                        Icons.Filled.KeyboardArrowUp,
                        contentDescription = "Hide controls"
                    )
                }
                if (fullscreen != null) {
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
                if (showSaveAnnotatedCopy && annotations.isNotEmpty()) {
                    TextButton(onClick = { saveCopyConfirm = true }) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(DesktopRes.string.pdf_save_annotated_copy))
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
                    OutlinedTextField(
                        value = findQuery,
                        onValueChange = { findQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text(stringResource(DesktopRes.string.pdf_find_hint))
                        },
                        modifier = Modifier
                            .width(280.dp)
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
                    if (docHasText == false && findSearched) {
                        Text(
                            text = stringResource(DesktopRes.string.pdf_no_text_layer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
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
                    text = stringResource(DesktopRes.string.pdf_no_text_layer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }

            // Updated-state holders for the pointer handlers below,
            // whose pointerInput never restarts.
            val currentZoomStep = rememberUpdatedState { factor: Float, cursor: Offset? ->
                zoomStep(factor, cursor)
            }
            val currentContinuous = rememberUpdatedState(continuous)
            val currentPanBy = rememberUpdatedState { dx: Float, dy: Float ->
                if (continuous) {
                    scope.launch {
                        listState.scrollBy(-dy)
                        horizontalScrollState.scrollBy(-dx)
                    }
                } else {
                    val spread = spreads.getOrNull(spreadIndex) ?: emptyList()
                    val displays = spread.map { displayFor(it) }
                    val spreadWidth = displays.sumOf { it.second } +
                        (spread.size - 1).coerceAtLeast(0) * 16
                    val spreadHeight = displays.maxOfOrNull { it.third } ?: 0
                    val maxPanX = max(0f, (spreadWidth - viewport.width) / 2f)
                    val maxPanY = max(0f, (spreadHeight - viewport.height) / 2f)
                    panX = (panX + dx).coerceIn(-maxPanX, maxPanX)
                    panY = (panY + dy).coerceIn(-maxPanY, maxPanY)
                }
            }

            // ---- body: pages + optional side panel ----
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .onSizeChanged { viewport = it }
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
                                    if (event.keyboardModifiers.isCtrlPressed) {
                                        change.consume()
                                        val factor = if (change.scrollDelta.y < 0) {
                                            1.1f
                                        } else {
                                            1f / 1.1f
                                        }
                                        currentZoomStep.value(factor, change.position)
                                    } else if (event.keyboardModifiers.isShiftPressed) {
                                        val dx = -change.scrollDelta.y * 60f
                                        if (dx != 0f) {
                                            currentPanBy.value(dx, 0f)
                                            change.consume()
                                        }
                                    } else if (!currentContinuous.value) {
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
                ) {
                    when {
                        opening -> LoadingState()
                        openFailed -> {
                            OpenExternallyState(
                                icon = Icons.Filled.PictureAsPdf,
                                file = file,
                                path = path,
                                snackbarHostState = snackbarHostState
                            )
                            Text(
                                text = stringResource(DesktopRes.string.pdf_open_failed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.align(Alignment.TopCenter).padding(16.dp)
                            )
                        }

                        document == null || pageCount == 0 -> LoadingState()
                        continuous -> {
                            val widest = (0 until pageCount)
                                .maxOfOrNull { displayFor(it).second } ?: 0
                            val contentWidthPx = max(viewport.width, widest)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .horizontalScroll(horizontalScrollState)
                            ) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .width(with(densityObj) { contentWidthPx.toDp() })
                                        .fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = androidx.compose.foundation.layout
                                        .PaddingValues(vertical = 12.dp)
                                ) {
                                    items(pageCount, key = { it }) { page ->
                                        val (scale, pixelW, pixelH) = displayFor(page)
                                        PdfPage(
                                            document = document!!,
                                            cache = cache,
                                            documentKey = documentKey,
                                            pageIndex = page,
                                            pixelWidth = pixelW,
                                            pixelHeight = pixelH,
                                            scale = scale,
                                            rotationQuarter = rotationQuarter,
                                            showAnnotations = showAnnotations,
                                            invertColours = invertColours,
                                            textPage = currentTextPage(page),
                                            findRanges = findHits.filter { it.page == page }.map { it.range },
                                            currentFindRange = findHits.getOrNull(currentHit)
                                                ?.takeIf { it.page == page }?.range,
                                            selectionRange = if (selectionPage == page) selectionRange else null,
                                            onEnsureTextPage = { ensureTextPage(page) },
                                            onSelectionChange = { range ->
                                                selectionPage = page
                                                selectionRange = range
                                            },
                                            rectSelection = if (rectPage == page) {
                                                rectSelection
                                            } else {
                                                null
                                            },
                                            onRectSelectionChange = { rect ->
                                                rectPage = page
                                                rectSelection = rect
                                            },
                                            onPanDelta = { dx, dy ->
                                                currentPanBy.value(dx, dy)
                                            },
                                            hasSelection = selectionRange != null,
                                            onCopySelection = { copySelection() },
                                            onHighlightSelection = {
                                                annotateSelection(underline = false)
                                            },
                                            onUnderlineSelection = {
                                                annotateSelection(underline = true)
                                            },
                                            onClearSelection = {
                                                selectionRange = null
                                                rectSelection = null
                                            },
                                            onCopyRect = { copyRectAsImage() }
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            val spread = spreads.getOrNull(spreadIndex) ?: emptyList()
                            val spreadDisplays = spread.map { displayFor(it) }
                            val spreadWidth = spreadDisplays.sumOf { it.second } +
                                    (spread.size - 1).coerceAtLeast(0) * 16
                            val spreadHeight = spreadDisplays.maxOfOrNull { it.third } ?: 0
                            val maxPanX = max(0f, (spreadWidth - viewport.width) / 2f)
                            val maxPanY = max(0f, (spreadHeight - viewport.height) / 2f)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(spreadIndex, maxPanX, maxPanY) {
                                        detectDragGestures { _, drag ->
                                            panX = (panX + drag.x).coerceIn(-maxPanX, maxPanX)
                                            panY = (panY + drag.y).coerceIn(-maxPanY, maxPanY)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .offset {
                                            IntOffset(panX.roundToInt(), panY.roundToInt())
                                        },
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    spread.forEachIndexed { i, page ->
                                        val (scale, pixelW, pixelH) = spreadDisplays[i]
                                        PdfPage(
                                            document = document!!,
                                            cache = cache,
                                            documentKey = documentKey,
                                            pageIndex = page,
                                            pixelWidth = pixelW,
                                            pixelHeight = pixelH,
                                            scale = scale,
                                            rotationQuarter = rotationQuarter,
                                            showAnnotations = showAnnotations,
                                            invertColours = invertColours,
                                            textPage = currentTextPage(page),
                                            findRanges = findHits.filter { it.page == page }.map { it.range },
                                            currentFindRange = findHits.getOrNull(currentHit)
                                                ?.takeIf { it.page == page }?.range,
                                            selectionRange = if (selectionPage == page) selectionRange else null,
                                            onEnsureTextPage = { ensureTextPage(page) },
                                            onSelectionChange = { range ->
                                                selectionPage = page
                                                selectionRange = range
                                            },
                                            rectSelection = if (rectPage == page) {
                                                rectSelection
                                            } else {
                                                null
                                            },
                                            onRectSelectionChange = { rect ->
                                                rectPage = page
                                                rectSelection = rect
                                            },
                                            onPanDelta = { dx, dy ->
                                                currentPanBy.value(dx, dy)
                                            },
                                            hasSelection = selectionRange != null,
                                            onCopySelection = { copySelection() },
                                            onHighlightSelection = {
                                                annotateSelection(underline = false)
                                            },
                                            onUnderlineSelection = {
                                                annotateSelection(underline = true)
                                            },
                                            onClearSelection = {
                                                selectionRange = null
                                                rectSelection = null
                                            },
                                            onCopyRect = { copyRectAsImage() }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // Scrollbars / pan sliders: every part of a
                    // zoomed page is reachable and visibly so.
                    if (document != null && continuous) {
                        VerticalScrollbar(
                            adapter = rememberScrollbarAdapter(listState),
                            modifier = Modifier.align(Alignment.CenterEnd)
                                .fillMaxHeight()
                        )
                        HorizontalScrollbar(
                            adapter = rememberScrollbarAdapter(
                                horizontalScrollState
                            ),
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .fillMaxWidth()
                        )
                    } else if (document != null) {
                        val spread = spreads.getOrNull(spreadIndex)
                            ?: emptyList()
                        val displays = spread.map { displayFor(it) }
                        val spreadWidth = displays.sumOf { it.second } +
                            (spread.size - 1).coerceAtLeast(0) * 16
                        val spreadHeight =
                            displays.maxOfOrNull { it.third } ?: 0
                        val maxPanX =
                            max(0f, (spreadWidth - viewport.width) / 2f)
                        val maxPanY =
                            max(0f, (spreadHeight - viewport.height) / 2f)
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
                                                scale = thumbScale,
                                                rotationQuarter = rotationQuarter,
                                                showAnnotations = showAnnotations,
                                                invertColours = false,
                                                textPage = null,
                                                onEnsureTextPage = {},
                                                onSelectionChange = {}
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
        if (!chromeVisible) {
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
        SnackbarHost(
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

/**
 * One page with its overlays. The page box is [requiredSize] at the
 * true displayed size — a plain width/height modifier was clamped by
 * the LazyColumn/viewport constraints, so zooming past fit-height
 * squeezed the bitmap into the viewport box and the page SHRANK as
 * the percent grew (the 725% field-test bug). At high zoom the page
 * renders as visible tiles instead of one giant bitmap (which failed
 * to a blank placeholder); tiles outside the window do not render.
 * A pending render shows a numbered placeholder and a failed render
 * a plain message with Retry — never a silent white box.
 */
@Composable
private fun PdfPage(
    document: PdfiumDocument,
    cache: PdfRenderCache,
    documentKey: String,
    pageIndex: Int,
    pixelWidth: Int,
    pixelHeight: Int,
    scale: Float,
    rotationQuarter: Int,
    showAnnotations: Boolean,
    invertColours: Boolean,
    textPage: PdfTextPage?,
    findRanges: List<IntRange> = emptyList(),
    currentFindRange: IntRange? = null,
    selectionRange: IntRange? = null,
    onEnsureTextPage: () -> Unit,
    onSelectionChange: (IntRange?) -> Unit,
    rectSelection: PdfRectF? = null,
    onRectSelectionChange: (PdfRectF?) -> Unit = {},
    onPanDelta: (Float, Float) -> Unit = { _, _ -> },
    hasSelection: Boolean = false,
    onCopySelection: () -> Unit = {},
    onHighlightSelection: () -> Unit = {},
    onUnderlineSelection: () -> Unit = {},
    onClearSelection: () -> Unit = {},
    onCopyRect: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val densityObj = LocalDensity.current
    LaunchedEffect(pageIndex, rotationQuarter, scale) { onEnsureTextPage() }
    val selectionColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val hitColor = Color(0xFFFFEB3B).copy(alpha = 0.45f)
    val currentHitColor = Color(0xFFFF9800).copy(alpha = 0.6f)
    val currentTextPage by rememberUpdatedState(textPage)
    val currentOnSelection by rememberUpdatedState(onSelectionChange)
    val currentOnRect by rememberUpdatedState(onRectSelectionChange)
    val currentOnPan by rememberUpdatedState(onPanDelta)
    var menuAt by remember(pageIndex) { mutableStateOf<Offset?>(null) }
    val currentHasSelection by rememberUpdatedState(hasSelection)
    val currentRectSelection by rememberUpdatedState(rectSelection)
    // Rects derive once per (text layer, range) change, not on every
    // recomposition of the whole viewer during a drag.
    val highlightRects = remember(textPage, findRanges) {
        findRanges.flatMap { textPage?.rectsFor(it) ?: emptyList() }
    }
    val currentHighlightRects = remember(textPage, currentFindRange) {
        currentFindRange?.let { textPage?.rectsFor(it) } ?: emptyList()
    }
    val selectionRects = remember(textPage, selectionRange) {
        selectionRange?.let { textPage?.rectsFor(it) } ?: emptyList()
    }

    Box(
        modifier = modifier
            .requiredSize(
                with(densityObj) { pixelWidth.toDp() },
                with(densityObj) { pixelHeight.toDp() }
            )
            .background(Color.White)
            .pointerInput(pageIndex) {
                // SumatraPDF selection discipline, glued to glyphs:
                // plain drag = text-flow char by char; double-click =
                // word; double-click-drag = word by word; Ctrl+drag =
                // rectangle (also on scanned pages, copy-as-image);
                // right-drag pans; plain click clears. The handler is
                // keyed on the page only and reads the text layer
                // through updated state, so a zoom mid-drag cannot
                // restart it and lose the anchor (selection flicker).
                var anchorIndex: Int? = null
                var anchorWord: IntRange? = null
                var rectStart: Offset? = null
                var pressPos: Offset? = null
                var lastMovePos: Offset? = null
                var panning = false
                var lastPressMs = 0L
                var lastPressPos: Offset? = null
                var dragged = false
                var wordMode = false
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        when (event.type) {
                            PointerEventType.Press -> {
                                if (event.buttons.isSecondaryPressed) {
                                    // Right-drag pans; a right-click
                                    // without drag opens the menu on
                                    // release (decided there).
                                    panning = true
                                    pressPos = change.position
                                    lastMovePos = change.position
                                    dragged = false
                                    change.consume()
                                    continue
                                }
                                if (!event.buttons.isPrimaryPressed) continue
                                panning = false
                                val now = System.currentTimeMillis()
                                val prev = lastPressPos
                                val isDouble = prev != null &&
                                    now - lastPressMs < 400 &&
                                    (change.position - prev).getDistance() < 24f
                                lastPressMs = now
                                lastPressPos = change.position
                                pressPos = change.position
                                dragged = false
                                wordMode = isDouble
                                val page = currentTextPage
                                if (event.keyboardModifiers.isCtrlPressed) {
                                    rectStart = change.position
                                    anchorIndex = null
                                    anchorWord = null
                                } else if (page != null && page.chars.isNotEmpty()) {
                                    // Anchor only near real glyphs: a
                                    // margin press pans instead of
                                    // anchoring far away and selecting
                                    // everything on a small drag.
                                    val lineHeight = page.chars
                                        .firstOrNull {
                                            it.bounds.height > 0f
                                        }?.bounds?.height ?: 12f
                                    val index = page.charIndexAtNear(
                                        change.position.x, change.position.y,
                                        maxDistance = lineHeight * 1.5f
                                    )
                                    anchorIndex = index
                                    anchorWord = if (isDouble && index != null) {
                                        page.wordRangeAt(index)
                                    } else {
                                        null
                                    }
                                    if (isDouble && anchorWord != null) {
                                        currentOnSelection(anchorWord)
                                    } else if (!isDouble) {
                                        // Plain press clears the old
                                        // selection immediately: a click
                                        // never leaves "everything"
                                        // selected behind it.
                                        currentOnSelection(null)
                                        currentOnRect(null)
                                        if (index == null) {
                                            panning = true
                                            lastMovePos = change.position
                                        }
                                    }
                                } else {
                                    // No text layer: left-drag pans.
                                    panning = true
                                    lastMovePos = change.position
                                }
                                change.consume()
                            }
                            PointerEventType.Move -> {
                                val start = pressPos ?: continue
                                if (!change.pressed) continue
                                if ((change.position - start).getDistance() > 6f) {
                                    dragged = true
                                }
                                if (panning) {
                                    val last = lastMovePos ?: change.position
                                    val delta = change.position - last
                                    lastMovePos = change.position
                                    if (delta != Offset.Zero) {
                                        currentOnPan(delta.x, delta.y)
                                    }
                                    change.consume()
                                    continue
                                }
                                if (!dragged) continue
                                val rectAnchor = rectStart
                                val page = currentTextPage
                                if (rectAnchor != null) {
                                    currentOnRect(
                                        PdfViewerMath.dragRect(
                                            rectAnchor.x, rectAnchor.y,
                                            change.position.x, change.position.y
                                        )
                                    )
                                } else if (page != null && page.chars.isNotEmpty()) {
                                    val focus = page.charIndexAt(
                                        change.position.x, change.position.y
                                    )
                                    if (focus != null) {
                                        currentOnSelection(
                                            if (wordMode && anchorWord != null) {
                                                page.wordFlowRange(anchorWord!!, focus)
                                            } else {
                                                anchorIndex?.let { anchor ->
                                                    page.flowRange(anchor, focus)
                                                }
                                            }
                                        )
                                    }
                                }
                                change.consume()
                            }
                            PointerEventType.Release -> {
                                if (panning && !dragged &&
                                    pressPos != null &&
                                    (currentHasSelection ||
                                        currentRectSelection != null)
                                ) {
                                    // Right-click (no drag) with a
                                    // selection: Copy / Highlight /
                                    // Underline menu at the pointer.
                                    menuAt = change.position
                                } else if (!panning && !dragged &&
                                    !wordMode && rectStart == null
                                ) {
                                    currentOnSelection(null)
                                    currentOnRect(null)
                                }
                                pressPos = null
                                lastMovePos = null
                                panning = false
                                rectStart = null
                                anchorIndex = null
                                // Keep anchorWord until next press so a
                                // double-click selection survives release.
                                change.consume()
                            }
                            else -> Unit
                        }
                    }
                }
            }
    ) {
        if (PdfGeometry.needsTiles(pixelWidth, pixelHeight)) {
            PdfGeometry.tilesFor(pixelWidth, pixelHeight).forEach { tile ->
                PdfPageTile(
                    document = document,
                    cache = cache,
                    documentKey = documentKey,
                    pageIndex = pageIndex,
                    tile = tile,
                    displayWidth = pixelWidth,
                    displayHeight = pixelHeight,
                    rotationQuarter = rotationQuarter,
                    showAnnotations = showAnnotations,
                    invertColours = invertColours,
                    modifier = Modifier.offset {
                        IntOffset(tile.x, tile.y)
                    }
                )
            }
        } else {
            PdfPageTile(
                document = document,
                cache = cache,
                documentKey = documentKey,
                pageIndex = pageIndex,
                tile = PdfGeometry.PdfTile(0, 0, pixelWidth, pixelHeight),
                displayWidth = pixelWidth,
                displayHeight = pixelHeight,
                rotationQuarter = rotationQuarter,
                showAnnotations = showAnnotations,
                invertColours = invertColours,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (highlightRects.isNotEmpty() || currentHighlightRects.isNotEmpty() ||
            selectionRects.isNotEmpty() || rectSelection != null
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                highlightRects.forEach { rect ->
                    drawRect(
                        color = hitColor,
                        topLeft = Offset(rect.left, rect.top),
                        size = Size(rect.width, rect.height)
                    )
                }
                currentHighlightRects.forEach { rect ->
                    drawRect(
                        color = currentHitColor,
                        topLeft = Offset(rect.left, rect.top),
                        size = Size(rect.width, rect.height)
                    )
                }
                selectionRects.forEach { rect ->
                    drawRect(
                        color = selectionColor,
                        topLeft = Offset(rect.left, rect.top),
                        size = Size(rect.width, rect.height)
                    )
                }
                rectSelection?.let { rect ->
                    drawRect(
                        color = selectionColor,
                        topLeft = Offset(rect.left, rect.top),
                        size = Size(rect.width, rect.height)
                    )
                }
            }
        }
        menuAt?.let { at ->
            Box(
                modifier = Modifier.offset {
                    IntOffset(at.x.roundToInt(), at.y.roundToInt())
                }
            ) {
                DropdownMenu(
                    expanded = true,
                    onDismissRequest = { menuAt = null }
                ) {
                    if (hasSelection) {
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(DesktopRes.string.pdf_copy))
                            },
                            onClick = {
                                menuAt = null
                                onCopySelection()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        DesktopRes.string.pdf_highlight
                                    )
                                )
                            },
                            onClick = {
                                menuAt = null
                                onHighlightSelection()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        DesktopRes.string.pdf_underline
                                    )
                                )
                            },
                            onClick = {
                                menuAt = null
                                onUnderlineSelection()
                            }
                        )
                    }
                    if (rectSelection != null) {
                        DropdownMenuItem(
                            text = { Text("Copy area as image") },
                            onClick = {
                                menuAt = null
                                onCopyRect()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    DesktopRes.string.pdf_clear_selection
                                )
                            )
                        },
                        onClick = {
                            menuAt = null
                            onClearSelection()
                        }
                    )
                }
            }
        }
    }
}

/**
 * One rendered tile of a page (the whole page when it fits the caps).
 * Tiles render only while they intersect the window, so a 725% page
 * costs the visible screenful, not a 180 MB bitmap.
 */
@Composable
private fun PdfPageTile(
    document: PdfiumDocument,
    cache: PdfRenderCache,
    documentKey: String,
    pageIndex: Int,
    tile: PdfGeometry.PdfTile,
    displayWidth: Int,
    displayHeight: Int,
    rotationQuarter: Int,
    showAnnotations: Boolean,
    invertColours: Boolean,
    modifier: Modifier = Modifier
) {
    val densityObj = LocalDensity.current
    val windowSize = LocalWindowInfo.current.containerSize
    var visible by remember(tile, displayWidth, displayHeight) {
        mutableStateOf(false)
    }
    val cacheKey = remember(
        documentKey, pageIndex, tile, displayWidth, displayHeight,
        rotationQuarter, showAnnotations
    ) {
        PdfCacheKey(
            // Display size in the key: a 1024px tile at (0,0) is a
            // different bitmap at every zoom.
            documentKey = "$documentKey|${displayWidth}x$displayHeight",
            pageIndex = pageIndex,
            pixelWidth = tile.w,
            pixelHeight = tile.h,
            startX = -tile.x,
            startY = -tile.y,
            rotationQuarter = ((rotationQuarter % 4) + 4) % 4,
            annotations = showAnnotations
        )
    }
    // Stale-while-revalidate: the previous bitmap stays on screen
    // (stretched to the new size by fillMaxSize) while the new zoom
    // renders. Dropping it to a white placeholder on every zoom
    // step was the ghosting/double-render and the readout-vs-page
    // size mismatch in the 2.1.2 verdict.
    var rendered by remember(pageIndex, tile.x, tile.y) {
        mutableStateOf(cache.get(cacheKey))
    }
    var failed by remember(cacheKey) { mutableStateOf(false) }
    var retry by remember(cacheKey) { mutableIntStateOf(0) }
    val wholePage = tile.x == 0 && tile.y == 0 &&
        tile.w == displayWidth && tile.h == displayHeight

    LaunchedEffect(cacheKey, retry, visible, wholePage) {
        if (!wholePage && !visible) return@LaunchedEffect
        val cached = cache.get(cacheKey)
        if (cached != null) {
            rendered = cached
            failed = false
            return@LaunchedEffect
        }
        failed = false
        // Debounce: rapid zoom steps must not queue a full render
        // per step on the single PDFium thread — only the settled
        // size renders. The stale bitmap covers the wait.
        delay(70)
        cache.get(cacheKey)?.let {
            rendered = it
            return@LaunchedEffect
        }
        val cancelled = AtomicBoolean(false)
        val request = PdfRenderRequest(
            pageIndex = pageIndex,
            pixelWidth = tile.w,
            pixelHeight = tile.h,
            startX = -tile.x,
            startY = -tile.y,
            displayWidth = displayWidth,
            displayHeight = displayHeight,
            rotationQuarter = rotationQuarter,
            renderAnnotations = showAnnotations
        )
        try {
            val deferred = async(Dispatchers.Default) {
                document.render(request) { cancelled.get() }
            }
            val result: PdfRenderedPage? = deferred.await()
            if (result != null) {
                cache.put(cacheKey, result)
                rendered = result
            } else if (isActive && rendered == null) {
                // A cancelled render (zoom/scroll churn) is not a
                // failure; only a render that ran and produced
                // nothing shows the retry state — never a silent
                // white tile (the blank entry-PDF page). With a
                // stale bitmap up, a failed re-render keeps it.
                failed = true
            }
        } finally {
            cancelled.set(true)
        }
    }

    val bitmap = remember(rendered) { rendered?.toImageBitmap() }
    Box(
        modifier = modifier
            .requiredSize(
                with(densityObj) { tile.w.toDp() },
                with(densityObj) { tile.h.toDp() }
            )
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                visible = bounds.right > 0f && bounds.bottom > 0f &&
                    bounds.left < windowSize.width &&
                    bounds.top < windowSize.height
            }
    ) {
        when {
            bitmap != null -> Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                colorFilter = if (invertColours) INVERT_FILTER else null
            )
            failed -> Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(
                        DesktopRes.string.pdf_page_render_failed, pageIndex + 1
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { retry++ }) {
                    Text(stringResource(DesktopRes.string.pdf_retry))
                }
            }
            wholePage -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(DesktopRes.string.pdf_page_label, pageIndex + 1),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
            }
            else -> Box(modifier = Modifier.fillMaxSize().background(Color.White))
        }
    }
}

private fun rangeForDrag(
    textPage: PdfTextPage,
    start: Offset,
    end: Offset,
    pixelWidth: Int,
    pixelHeight: Int
): IntRange? {
    val (sx, sy) = PdfViewerMath.pointerToPageDisplayPx(
        start.x, start.y, pixelWidth.toFloat(), pixelHeight.toFloat()
    )
    val (ex, ey) = PdfViewerMath.pointerToPageDisplayPx(
        end.x, end.y, pixelWidth.toFloat(), pixelHeight.toFloat()
    )
    return textPage.charsInRect(PdfViewerMath.dragRect(sx, sy, ex, ey))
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
