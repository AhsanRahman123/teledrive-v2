package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.drdisagree.teledrive.core.files.Urls
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes
import com.drdisagree.teledrive.desktop.resources.image_zoom_in
import com.drdisagree.teledrive.desktop.resources.image_zoom_out
import com.drdisagree.teledrive.desktop.resources.image_zoom_percent
import com.drdisagree.teledrive.desktop.ui.ViewerTextInputFocus
import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Text zoom limits, shared by buttons and Ctrl+wheel. */
internal const val TEXT_SCALE_MIN = 0.6f
internal const val TEXT_SCALE_MAX = 3.0f

internal fun zoomTextScale(current: Float, factor: Float): Float =
    (current * factor).coerceIn(TEXT_SCALE_MIN, TEXT_SCALE_MAX)

/** One text zoom step: five points on the percent grid (2.1.7). */
internal fun textZoomStep(current: Float, direction: Int): Float {
    val percent = kotlin.math.round(current * 100f).toInt()
    val snapped = (percent / 5) * 5
    val next = when {
        direction > 0 -> snapped + 5
        direction < 0 -> if (snapped < percent) snapped else snapped - 5
        else -> percent
    }
    return (next / 100f).coerceIn(TEXT_SCALE_MIN, TEXT_SCALE_MAX)
}

/**
 * The one place text zoom becomes a style: font size AND line height
 * scale together (2.1.1: scaling the font alone left the line height
 * at its 100% value, so zoomed lines rendered on top of each other).
 * Line height never drops below 1.4x the scaled font, whatever the
 * base style declared.
 */
internal fun scaledTextStyle(base: TextStyle, scale: Float): TextStyle {
    val fontSize = base.fontSize * scale
    val declaredLineHeight = if (base.lineHeight.isSpecified) {
        base.lineHeight * scale
    } else {
        fontSize * 1.4f
    }
    return base.copy(
        fontSize = fontSize,
        lineHeight = if (declaredLineHeight.value >= (fontSize * 1.4f).value) {
            declaredLineHeight
        } else {
            fontSize * 1.4f
        }
    )
}

/** Case-insensitive find matches, capped so a 1-letter query on
 * a huge file cannot build an unbounded highlight list. */
internal fun textFindMatches(
    text: String,
    query: String,
    cap: Int = 2000
): List<IntRange> =
    // Bengali-safe normalised matching (2.1.19), same rules
    // as HTML/PDF find; ranges cover the original text.
    normalizedFindRanges(text, query, cap = cap)

/** Next/previous match index with wraparound; -1 when none. */
internal fun textFindStep(
    current: Int,
    matchCount: Int,
    direction: Int
): Int {
    if (matchCount <= 0) return -1
    if (current !in 0 until matchCount) {
        return if (direction < 0) matchCount - 1 else 0
    }
    return (current + direction).mod(matchCount)
}

/**
 * Viewer keyboard actions (2.1.12), decided purely so the guard
 * rules are unit-tested: while typing in Find (or any text field)
 * only Esc is ours, so W/E, Ctrl+A/C and arrows belong to the
 * field and never switch files or select the document. Plain
 * letters are never ours: W/E stay with the shell's switch route.
 */
internal enum class TextViewerKeyAction {
    SELECT_ALL, COPY_ALL, OPEN_FIND, CLOSE_FIND,
    ZOOM_IN, ZOOM_OUT, ZOOM_RESET,
    SCROLL_TOP, SCROLL_BOTTOM, PAGE_UP, PAGE_DOWN,
    LINE_UP, LINE_DOWN, LINE_LEFT, LINE_RIGHT,
    CLEAR_SELECT_ALL
}

internal fun textViewerKeyAction(
    keyName: String,
    ctrl: Boolean,
    findOpen: Boolean,
    textInputFocused: Boolean,
    selectAllActive: Boolean
): TextViewerKeyAction? {
    if (textInputFocused) {
        return if (keyName == "Escape" && findOpen) {
            TextViewerKeyAction.CLOSE_FIND
        } else {
            null
        }
    }
    if (ctrl) {
        return when (keyName) {
            "A" -> TextViewerKeyAction.SELECT_ALL
            // Ctrl+C only when our explicit select-all is up;
            // otherwise the native drag selection owns copy.
            "C" -> if (selectAllActive) {
                TextViewerKeyAction.COPY_ALL
            } else {
                null
            }
            "F" -> TextViewerKeyAction.OPEN_FIND
            "Plus", "Equals", "NumPadAdd" ->
                TextViewerKeyAction.ZOOM_IN
            "Minus", "NumPadSubtract" ->
                TextViewerKeyAction.ZOOM_OUT
            "Zero", "NumPad0" -> TextViewerKeyAction.ZOOM_RESET
            else -> null
        }
    }
    return when (keyName) {
        "Escape" -> when {
            findOpen -> TextViewerKeyAction.CLOSE_FIND
            selectAllActive -> TextViewerKeyAction.CLEAR_SELECT_ALL
            else -> null
        }
        "Home" -> TextViewerKeyAction.SCROLL_TOP
        "End" -> TextViewerKeyAction.SCROLL_BOTTOM
        "PageUp" -> TextViewerKeyAction.PAGE_UP
        "PageDown" -> TextViewerKeyAction.PAGE_DOWN
        "DirectionUp" -> TextViewerKeyAction.LINE_UP
        "DirectionDown" -> TextViewerKeyAction.LINE_DOWN
        "DirectionLeft" -> TextViewerKeyAction.LINE_LEFT
        "DirectionRight" -> TextViewerKeyAction.LINE_RIGHT
        else -> null
    }
}

/** Ctrl+F opens find; plain keys pass through untouched. */
internal fun Modifier.documentFindShortcut(
    onOpenFind: () -> Unit
): Modifier = onPreviewKeyEvent { event ->
    if (event.type == KeyEventType.KeyDown &&
        event.isCtrlPressed && event.key == Key.F
    ) {
        onOpenFind()
        true
    } else {
        false
    }
}

/**
 * One rendered document: the annotated text plus, for Markdown,
 * a raw-offset to rendered-offset map so find matches computed
 * on the source highlight and scroll to the right rendered line.
 * Null map means identity (plain text).
 */
internal class RenderedDocument(
    val annotated: AnnotatedString,
    val rawToRendered: IntArray?
)

/** Rendered range for a raw find match, or null when the match
 * sits entirely inside stripped Markdown markers. */
internal fun renderedRangeForRaw(
    rawToRendered: IntArray?,
    rawRange: IntRange
): IntRange? {
    if (rawToRendered == null) return rawRange
    var start = -1
    var end = -1
    for (raw in rawRange) {
        val rendered = rawToRendered.getOrNull(raw) ?: -1
        if (rendered >= 0) {
            if (start < 0) start = rendered
            end = rendered
        }
    }
    return if (start < 0) null else start..end
}

/**
 * Plain-text viewer (2.1.12 surface): selectable text with links,
 * Select all / Copy, right-click menu, word-wrap toggle, find
 * with layout-true scrolling, and the full keyboard set.
 */
@Composable
fun TextViewer(
    text: String,
    textScale: Float,
    onTextScaleChange: (Float) -> Unit,
    onOpenUrl: (String) -> Unit,
    truncated: Boolean = false,
    truncatedNote: String? = null,
    modifier: Modifier = Modifier,
    fileKey: String = "",
    // Extra side inset when previous/next arrows overlay the
    // page edges (16dp edge + 48dp disc = text must start past
    // 64dp; base padding is 24dp, so callers pass 56).
    sideInsetDp: Int = 0
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val bodySmall = MaterialTheme.typography.bodySmall
    PlainDocumentViewer(
        text = text,
        fileKey = fileKey,
        zoomKeyPrefix = "txt",
        onOpenUrl = onOpenUrl,
        modifier = modifier,
        sideInsetDp = sideInsetDp,
        truncatedNote = if (truncated) truncatedNote else null,
        rebuildDocumentOnZoom = false,
        baseStyle = { zoom ->
            scaledTextStyle(
                bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    color = onSurface
                ),
                zoom
            )
        },
        buildDocument = { linkColor, openUrl, _ ->
            RenderedDocument(
                annotateTextLinks(text, linkColor, openUrl), null
            )
        }
    )
}

/**
 * Markdown viewer (2.1.12): ONE Text with link annotations, so
 * selection spans lines, find highlights the rendered match and
 * scrolls by layout line, and wrap-off is a real softWrap=false.
 * The old per-line ClickableText column could do none of those.
 */
@Composable
fun MarkdownViewer(
    text: String,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    fileKey: String = "",
    sideInsetDp: Int = 0
) {
    val typography = MaterialTheme.typography
    val onSurface = MaterialTheme.colorScheme.onSurface
    val quoteColor = MaterialTheme.colorScheme.onSurfaceVariant
    PlainDocumentViewer(
        text = text,
        fileKey = fileKey,
        zoomKeyPrefix = "md",
        onOpenUrl = onOpenUrl,
        modifier = modifier,
        sideInsetDp = sideInsetDp,
        truncatedNote = null,
        rebuildDocumentOnZoom = true,
        baseStyle = { zoom ->
            scaledTextStyle(
                typography.bodyMedium.copy(color = onSurface), zoom
            )
        },
        buildDocument = { linkColor, openUrl, zoom ->
            buildMarkdownDocument(
                text = text,
                linkColor = linkColor,
                quoteColor = quoteColor,
                headingSizes = listOf(
                    typography.titleLarge.fontSize * zoom,
                    typography.titleMedium.fontSize * zoom,
                    typography.titleSmall.fontSize * zoom
                ),
                onOpenUrl = openUrl
            )
        }
    )
}

@Composable
private fun PlainDocumentViewer(
    text: String,
    fileKey: String,
    zoomKeyPrefix: String,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier,
    sideInsetDp: Int = 0,
    truncatedNote: String?,
    rebuildDocumentOnZoom: Boolean,
    baseStyle: (Float) -> TextStyle,
    buildDocument: (Color, (String) -> Unit, Float) -> RenderedDocument
) {
    val zoomStoreKey = "$zoomKeyPrefix:$fileKey"
    var zoom by remember(fileKey, zoomKeyPrefix) {
        mutableFloatStateOf(
            if (fileKey.isEmpty()) {
                1f
            } else {
                HtmlZoomStore.zoomFor(zoomStoreKey)
                    .coerceIn(TEXT_SCALE_MIN, TEXT_SCALE_MAX)
            }
        )
    }
    var findOpen by remember(fileKey) { mutableStateOf(false) }
    var findQuery by remember(fileKey) { mutableStateOf("") }
    var currentMatch by remember(fileKey) { mutableIntStateOf(-1) }
    // Explicit select-all (2.1.12): SelectionContainer has no
    // programmatic select-all, so ours highlights the whole
    // document and Copy copies the full text. Cleared on file
    // change, click, Esc, or a new drag selection.
    var selectAllActive by remember(fileKey) { mutableStateOf(false) }
    var copyResult by remember(fileKey) { mutableStateOf<String?>(null) }
    var wordWrap by remember(fileKey) { mutableStateOf(true) }
    var menuAt by remember(fileKey) { mutableStateOf<Offset?>(null) }
    // Scroll/selection state keyed by file: a switch never
    // carries the previous document's offset or selection.
    val scrollState = remember(fileKey) { ScrollState(0) }
    val horizontalScrollState = remember(fileKey) { ScrollState(0) }
    var viewportHeightPx by remember(fileKey) { mutableIntStateOf(0) }
    val layoutHolder = remember(fileKey) {
        arrayOfNulls<TextLayoutResult>(1)
    }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current
    val focusRequester = remember { FocusRequester() }
    val currentOnOpenUrl by rememberUpdatedState(onOpenUrl)
    val currentZoom by rememberUpdatedState(zoom)
    val stableOpenUrl = remember { { url: String -> currentOnOpenUrl(url) } }
    val matches = remember(text, findQuery) {
        textFindMatches(text, findQuery)
    }
    // Zoom anchor: scroll fraction captured before the change,
    // restored after the new layout, so zooming keeps your place
    // instead of jumping to a pixel offset in the old layout.
    var pendingScrollFraction by remember(fileKey) {
        mutableStateOf<Float?>(null)
    }
    fun applyZoom(next: Float) {
        val clamped = next.coerceIn(TEXT_SCALE_MIN, TEXT_SCALE_MAX)
        if (clamped == zoom) return
        if (scrollState.maxValue > 0) {
            pendingScrollFraction =
                scrollState.value.toFloat() / scrollState.maxValue
        }
        zoom = clamped
        // Persist only on an actual user zoom change, never on
        // open (which minted a stored zoom for every file seen).
        if (fileKey.isNotEmpty()) {
            HtmlZoomStore.remember(zoomStoreKey, clamped)
        }
    }
    LaunchedEffect(zoom, fileKey) {
        val fraction = pendingScrollFraction ?: return@LaunchedEffect
        withFrameNanos { }
        if (scrollState.maxValue > 0) {
            scrollState.scrollTo(
                (scrollState.maxValue * fraction).roundToInt()
            )
        }
        pendingScrollFraction = null
    }
    LaunchedEffect(fileKey) {
        runCatching { focusRequester.requestFocus() }
    }
    val linkColor = MaterialTheme.colorScheme.primary
    val document = remember(
        text, linkColor, if (rebuildDocumentOnZoom) zoom else 1f
    ) {
        buildDocument(linkColor, stableOpenUrl, zoom)
    }
    fun scrollToMatch(index: Int) {
        val match = matches.getOrNull(index) ?: return
        val rendered = renderedRangeForRaw(
            document.rawToRendered, match
        ) ?: return
        val layout = layoutHolder[0]
        scope.launch {
            if (layout != null &&
                rendered.first in 0 until layout.layoutInput.text.length
            ) {
                val line = layout.getLineForOffset(rendered.first)
                val target = (layout.getLineTop(line) -
                    viewportHeightPx / 3f).roundToInt()
                scrollState.animateScrollTo(
                    target.coerceIn(0, scrollState.maxValue)
                )
            } else if (text.isNotEmpty()) {
                scrollState.animateScrollTo(
                    (scrollState.maxValue.toFloat() *
                        match.first / text.length).toInt()
                )
            }
        }
    }
    fun stepFind(direction: Int) {
        currentMatch = textFindStep(currentMatch, matches.size, direction)
        scrollToMatch(currentMatch)
    }
    fun copyAll() {
        clipboard.setText(AnnotatedString(text))
        copyResult = "Copied all"
    }
    fun copySelectionOrHint() {
        if (selectAllActive) {
            copyAll()
        } else {
            copyResult = "Drag to select, then Ctrl+C"
        }
    }
    fun handleKeyAction(action: TextViewerKeyAction): Boolean {
        val pageStep = (viewportHeightPx * 0.9f).roundToInt()
            .coerceAtLeast(1)
        val lineStep = with(density) { 48.dp.roundToPx() }
        when (action) {
            TextViewerKeyAction.SELECT_ALL -> {
                selectAllActive = true
                copyResult = null
            }
            TextViewerKeyAction.COPY_ALL -> copyAll()
            TextViewerKeyAction.OPEN_FIND -> findOpen = true
            TextViewerKeyAction.CLOSE_FIND -> {
                findOpen = false
                currentMatch = -1
                runCatching { focusRequester.requestFocus() }
            }
            TextViewerKeyAction.CLEAR_SELECT_ALL ->
                selectAllActive = false
            TextViewerKeyAction.ZOOM_IN ->
                applyZoom(textZoomStep(zoom, 1))
            TextViewerKeyAction.ZOOM_OUT ->
                applyZoom(textZoomStep(zoom, -1))
            TextViewerKeyAction.ZOOM_RESET -> applyZoom(1f)
            TextViewerKeyAction.SCROLL_TOP ->
                scope.launch { scrollState.animateScrollTo(0) }
            TextViewerKeyAction.SCROLL_BOTTOM -> scope.launch {
                scrollState.animateScrollTo(scrollState.maxValue)
            }
            TextViewerKeyAction.PAGE_UP -> scope.launch {
                scrollState.animateScrollTo(
                    (scrollState.value - pageStep).coerceAtLeast(0)
                )
            }
            TextViewerKeyAction.PAGE_DOWN -> scope.launch {
                scrollState.animateScrollTo(
                    (scrollState.value + pageStep)
                        .coerceAtMost(scrollState.maxValue)
                )
            }
            TextViewerKeyAction.LINE_UP -> scope.launch {
                scrollState.animateScrollTo(
                    (scrollState.value - lineStep).coerceAtLeast(0)
                )
            }
            TextViewerKeyAction.LINE_DOWN -> scope.launch {
                scrollState.animateScrollTo(
                    (scrollState.value + lineStep)
                        .coerceAtMost(scrollState.maxValue)
                )
            }
            TextViewerKeyAction.LINE_LEFT -> scope.launch {
                horizontalScrollState.animateScrollTo(
                    (horizontalScrollState.value - lineStep)
                        .coerceAtLeast(0)
                )
            }
            TextViewerKeyAction.LINE_RIGHT -> scope.launch {
                horizontalScrollState.animateScrollTo(
                    (horizontalScrollState.value + lineStep)
                        .coerceAtMost(horizontalScrollState.maxValue)
                )
            }
        }
        return true
    }
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize()
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) {
                        return@onPreviewKeyEvent false
                    }
                    val keyName = when (event.key) {
                        Key.A -> "A"
                        Key.C -> "C"
                        Key.F -> "F"
                        Key.Plus -> "Plus"
                        Key.Equals -> "Equals"
                        Key.Minus -> "Minus"
                        Key.Zero -> "Zero"
                        Key.NumPad0 -> "NumPad0"
                        Key.NumPadAdd -> "NumPadAdd"
                        Key.NumPadSubtract -> "NumPadSubtract"
                        Key.Escape -> "Escape"
                        Key.MoveHome -> "Home"
                        Key.MoveEnd -> "End"
                        Key.PageUp -> "PageUp"
                        Key.PageDown -> "PageDown"
                        Key.DirectionUp -> "DirectionUp"
                        Key.DirectionDown -> "DirectionDown"
                        Key.DirectionLeft -> "DirectionLeft"
                        Key.DirectionRight -> "DirectionRight"
                        else -> return@onPreviewKeyEvent false
                    }
                    val action = textViewerKeyAction(
                        keyName = keyName,
                        ctrl = event.isCtrlPressed,
                        findOpen = findOpen,
                        textInputFocused =
                            ViewerTextInputFocus.isTextInputFocused,
                        selectAllActive = selectAllActive
                    ) ?: return@onPreviewKeyEvent false
                    handleKeyAction(action)
                }
        ) {
            DocumentZoomFindBar(
                zoom = zoom,
                onZoomChange = { applyZoom(it) },
                findOpen = findOpen,
                onFindOpenChange = { open ->
                    findOpen = open
                    if (!open) currentMatch = -1
                },
                findQuery = findQuery,
                onFindQueryChange = {
                    findQuery = it
                    currentMatch = -1
                },
                matchCount = matches.size,
                currentMatch = currentMatch,
                onFindStep = ::stepFind,
                onSelectAll = {
                    selectAllActive = true
                    copyResult = null
                },
                onCopy = ::copySelectionOrHint,
                wordWrap = wordWrap,
                onWordWrapChange = { wordWrap = it },
                copyResult = copyResult
            )
            SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { viewportHeightPx = it.height }
                        .pointerInput(fileKey) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(
                                        PointerEventPass.Initial
                                    )
                                    if (event.type ==
                                        PointerEventType.Scroll
                                    ) {
                                        val change = event.changes
                                            .firstOrNull() ?: continue
                                        if (event.keyboardModifiers
                                                .isCtrlPressed
                                        ) {
                                            change.consume()
                                            val factor =
                                                kotlin.math.exp(
                                                    -change.scrollDelta.y
                                                        .coerceIn(-6f, 6f) *
                                                        0.12f
                                                )
                                            applyZoom(
                                                zoomTextScale(currentZoom, factor)
                                            )
                                        }
                                        continue
                                    }
                                    if (event.type !=
                                        PointerEventType.Press
                                    ) {
                                        continue
                                    }
                                    val change = event.changes
                                        .firstOrNull() ?: continue
                                    when {
                                        event.buttons
                                            .isSecondaryPressed -> {
                                            menuAt = change.position
                                            change.consume()
                                        }
                                        event.buttons
                                            .isPrimaryPressed -> {
                                            selectAllActive = false
                                            runCatching {
                                                focusRequester
                                                    .requestFocus()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        .verticalScroll(scrollState)
                        .then(
                            if (wordWrap) {
                                Modifier
                            } else {
                                Modifier.horizontalScroll(
                                    horizontalScrollState
                                )
                            }
                        )
                        .padding(
                            horizontal = (24 + sideInsetDp).dp,
                            vertical = 12.dp
                        )
                ) {
                    val annotated = remember(
                        document, matches, currentMatch, selectAllActive
                    ) {
                        buildAnnotatedString {
                            append(document.annotated)
                            if (selectAllActive &&
                                document.annotated.isNotEmpty()
                            ) {
                                addStyle(
                                    SpanStyle(
                                        background = linkColor
                                            .copy(alpha = 0.30f)
                                    ),
                                    0, document.annotated.length
                                )
                            }
                            matches.forEachIndexed { index, range ->
                                val rendered = renderedRangeForRaw(
                                    document.rawToRendered, range
                                ) ?: return@forEachIndexed
                                addStyle(
                                    SpanStyle(
                                        background = if (
                                            index == currentMatch
                                        ) {
                                            Color(0xFFFF9800)
                                                .copy(alpha = 0.65f)
                                        } else {
                                            Color(0xFFFFEB3B)
                                                .copy(alpha = 0.5f)
                                        }
                                    ),
                                    rendered.first,
                                    (rendered.last + 1).coerceAtMost(
                                        document.annotated.length
                                    )
                                )
                            }
                        }
                    }
                    Text(
                        text = annotated,
                        style = baseStyle(zoom),
                        softWrap = wordWrap,
                        onTextLayout = { layoutHolder[0] = it }
                    )
                    if (truncatedNote != null) {
                        Text(
                            text = truncatedNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }
        }
        // Right-click menu (2.1.12): the same doors as the bar.
        menuAt?.let { at ->
            Box(
                modifier = Modifier.offset {
                    // at is text-area local; root also holds
                    // the bar above it.
                    androidx.compose.ui.unit.IntOffset(
                        at.x.roundToInt(),
                        at.y.roundToInt() +
                            with(density) { 52.dp.roundToPx() }
                    )
                }
            ) {
                DropdownMenu(
                    expanded = true,
                    onDismissRequest = { menuAt = null },
                    offset = DpOffset(0.dp, 0.dp)
                ) {
                    DropdownMenuItem(
                        text = { Text("Select all") },
                        onClick = {
                            menuAt = null
                            selectAllActive = true
                            copyResult = null
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Copy") },
                        onClick = {
                            menuAt = null
                            copySelectionOrHint()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Find (Ctrl+F)") },
                        onClick = {
                            menuAt = null
                            findOpen = true
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (wordWrap) {
                                    "Word wrap: on"
                                } else {
                                    "Word wrap: off"
                                }
                            )
                        },
                        onClick = {
                            menuAt = null
                            wordWrap = !wordWrap
                        }
                    )
                }
            }
        }
    }
}

private fun annotateTextLinks(
    text: String,
    linkColor: Color,
    onOpenUrl: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    append(text)
    Urls.PATTERN.findAll(text).forEach { match ->
        val url = match.value.trimEnd('.', ',', ';', ':')
        if (url.isEmpty()) return@forEach
        addLink(
            LinkAnnotation.Url(
                url = Urls.normalize(url),
                styles = TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline
                    )
                )
            ) { annotation ->
                (annotation as? LinkAnnotation.Url)?.let {
                    onOpenUrl(it.url)
                }
            },
            start = match.range.first,
            end = match.range.first + url.length
        )
    }
}

/**
 * Markdown to ONE annotated string (2.1.12) with a raw-to-rendered
 * offset map. Headings, bullets, quotes, bold/italic/strike/code
 * and links keep the old MarkdownText look as closely as one Text
 * allows; anything unrecognized stays as written.
 */
internal fun buildMarkdownDocument(
    text: String,
    linkColor: Color,
    quoteColor: Color,
    headingSizes: List<TextUnit>,
    onOpenUrl: (String) -> Unit
): RenderedDocument {
    val builder = MarkdownBuilder(linkColor, onOpenUrl)
    var rawStart = 0
    val lines = text.split('\n')
    lines.forEachIndexed { index, line ->
        builder.appendLine(line, rawStart, quoteColor, headingSizes)
        rawStart += line.length + 1
        if (index < lines.lastIndex) builder.appendSynthetic("\n")
    }
    return builder.build(text.length)
}

private class MarkdownBuilder(
    private val linkColor: Color,
    private val onOpenUrl: (String) -> Unit
) {
    private val out = AnnotatedString.Builder()
    private val map = mutableListOf<Int>()
    private val links = mutableListOf<Triple<Int, Int, String>>()

    fun appendSynthetic(text: String) {
        out.append(text)
        repeat(text.length) { map += -1 }
    }

    private fun appendMapped(text: String, rawStart: Int) {
        out.append(text)
        for (i in text.indices) map += rawStart + i
    }

    fun appendLine(
        line: String,
        rawStart: Int,
        quoteColor: Color,
        headingSizes: List<TextUnit>
    ) {
        if (line.isBlank()) return
        var content = line
        var contentRaw = rawStart
        var quoted = false
        // Quote markers nest; strip them all, style once.
        while (true) {
            val trimmed = content.trimStart()
            val indent = content.length - trimmed.length
            if (trimmed.startsWith("> ")) {
                quoted = true
                content = trimmed.removePrefix("> ")
                contentRaw += indent + 2
            } else {
                break
            }
        }
        if (quoted) {
            val barIndex = out.pushStyle(
                SpanStyle(color = linkColor, fontWeight = FontWeight.Bold)
            )
            appendSynthetic("\u2502 ")
            out.pop(barIndex)
        }
        val trimmed = content.trimStart()
        val indent = content.length - trimmed.length
        val heading = HEADING_PATTERN.find(trimmed)
        val quoteStyle = if (quoted) {
            SpanStyle(
                fontStyle = FontStyle.Italic, color = quoteColor
            )
        } else {
            null
        }
        when {
            heading != null -> {
                val level = heading.groupValues[1].length
                val size = headingSizes.getOrElse(
                    (level - 1).coerceAtMost(2)
                ) { TextUnit.Unspecified }
                val styleIndex = out.pushStyle(
                    SpanStyle(
                        fontSize = size,
                        fontWeight = FontWeight.Bold
                    )
                )
                val bodyStart = indent + heading.range.last + 1
                appendInline(
                    content.substring(bodyStart),
                    contentRaw + bodyStart, 0
                )
                out.pop(styleIndex)
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                val depth = (indent / 2).coerceAtMost(6)
                appendSynthetic("  ".repeat(depth) + "\u2022 ")
                val bodyStart = indent + 2
                val styleIndex = quoteStyle?.let { out.pushStyle(it) }
                appendInline(
                    content.substring(bodyStart),
                    contentRaw + bodyStart, 0
                )
                if (styleIndex != null) out.pop(styleIndex)
            }
            else -> {
                val styleIndex = quoteStyle?.let { out.pushStyle(it) }
                appendInline(trimmed, contentRaw + indent, 0)
                if (styleIndex != null) out.pop(styleIndex)
            }
        }
    }

    private fun appendInline(
        segment: String,
        rawStart: Int,
        depth: Int
    ) {
        if (depth >= 6) {
            appendPlain(segment, rawStart)
            return
        }
        var cursor = 0
        INLINE_PATTERN.findAll(segment).forEach { match ->
            if (match.range.first > cursor) {
                appendPlain(
                    segment.substring(cursor, match.range.first),
                    rawStart + cursor
                )
            }
            val label = match.groups[1]
            val url = match.groups[2]
            val bold = match.groups[3]
            val strike = match.groups[4]
            val code = match.groups[5]
            val italic = match.groups[6]
            val starred = match.groups[7]
            when {
                label != null && url != null -> {
                    val linkStart = map.size
                    appendInline(
                        label.value, rawStart + label.range.first,
                        depth + 1
                    )
                    if (map.size > linkStart) {
                        links += Triple(
                            linkStart, map.size,
                            Urls.normalize(url.value)
                        )
                    }
                }
                bold != null -> styled(
                    SpanStyle(fontWeight = FontWeight.Bold)
                ) {
                    appendInline(
                        bold.value, rawStart + bold.range.first,
                        depth + 1
                    )
                }
                strike != null -> styled(
                    SpanStyle(
                        textDecoration = TextDecoration.LineThrough
                    )
                ) {
                    appendInline(
                        strike.value, rawStart + strike.range.first,
                        depth + 1
                    )
                }
                code != null -> styled(
                    SpanStyle(fontFamily = FontFamily.Monospace)
                ) {
                    appendMapped(
                        code.value, rawStart + code.range.first
                    )
                }
                italic != null -> styled(
                    SpanStyle(fontStyle = FontStyle.Italic)
                ) {
                    appendInline(
                        italic.value, rawStart + italic.range.first,
                        depth + 1
                    )
                }
                starred != null -> styled(
                    SpanStyle(fontStyle = FontStyle.Italic)
                ) {
                    appendInline(
                        starred.value,
                        rawStart + starred.range.first, depth + 1
                    )
                }
                else -> appendPlain(
                    match.value, rawStart + match.range.first
                )
            }
            cursor = match.range.last + 1
        }
        if (cursor < segment.length) {
            appendPlain(
                segment.substring(cursor), rawStart + cursor
            )
        }
    }

    private inline fun styled(style: SpanStyle, block: () -> Unit) {
        val index = out.pushStyle(style)
        block()
        out.pop(index)
    }

    private fun appendPlain(segment: String, rawStart: Int) {
        var cursor = 0
        Urls.PATTERN.findAll(segment).forEach { match ->
            if (match.range.first > cursor) {
                appendMapped(
                    segment.substring(cursor, match.range.first),
                    rawStart + cursor
                )
            }
            val url = match.value.trimEnd('.', ',', ';', ':')
            val linkStart = map.size
            appendMapped(url, rawStart + match.range.first)
            if (url.isNotEmpty()) {
                links += Triple(
                    linkStart, map.size, Urls.normalize(url)
                )
            }
            val trailing = match.value.substring(url.length)
            if (trailing.isNotEmpty()) {
                appendMapped(
                    trailing,
                    rawStart + match.range.first + url.length
                )
            }
            cursor = match.range.last + 1
        }
        if (cursor < segment.length) {
            appendMapped(
                segment.substring(cursor), rawStart + cursor
            )
        }
    }

    fun build(rawLength: Int): RenderedDocument {
        val base = out.toAnnotatedString()
        val annotated = buildAnnotatedString {
            append(base)
            links.forEach { (start, end, url) ->
                if (start < end && end <= base.length) {
                    addLink(
                        LinkAnnotation.Url(
                            url = url,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    textDecoration =
                                        TextDecoration.Underline
                                )
                            )
                        ) { annotation ->
                            (annotation as? LinkAnnotation.Url)?.let {
                                onOpenUrl(it.url)
                            }
                        },
                        start = start,
                        end = end
                    )
                }
            }
        }
        val rawToRendered = IntArray(rawLength) { -1 }
        map.forEachIndexed { rendered, raw ->
            if (raw in 0 until rawLength) {
                rawToRendered[raw] = rendered
            }
        }
        return RenderedDocument(annotated, rawToRendered)
    }
}

private val HEADING_PATTERN = Regex("""^(#{1,6})\s+""")
private val INLINE_PATTERN = Regex(
    """\[([^\]]+)\]\(([^)]+)\)|\*\*(.+?)\*\*|~~(.+?)~~|`([^`]+)`|_(.+?)_|\*([^*]+)\*"""
)

/**
 * Shared zoom + find + select/copy/wrap bar for TXT and Markdown.
 * The find field reports text-input focus, so typing W/E in it
 * never switches files; Esc closes find (two-way door).
 */
@Composable
internal fun DocumentZoomFindBar(
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    findOpen: Boolean,
    onFindOpenChange: (Boolean) -> Unit,
    findQuery: String,
    onFindQueryChange: (String) -> Unit,
    matchCount: Int,
    currentMatch: Int,
    onFindStep: (Int) -> Unit,
    onSelectAll: () -> Unit = {},
    onCopy: () -> Unit = {},
    wordWrap: Boolean = true,
    onWordWrapChange: (Boolean) -> Unit = {},
    copyResult: String? = null
) {
    val findFocus = remember { FocusRequester() }
    LaunchedEffect(findOpen) {
        if (findOpen) runCatching { findFocus.requestFocus() }
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .horizontalScroll(remember { ScrollState(0) })
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TooltipIconButton(
            tooltip = stringResource(DesktopRes.string.image_zoom_out),
            onClick = { onZoomChange(textZoomStep(zoom, -1)) },
            enabled = zoom > TEXT_SCALE_MIN
        ) {
            Icon(
                Icons.Filled.Remove,
                contentDescription = stringResource(
                    DesktopRes.string.image_zoom_out
                )
            )
        }
        Text(
            stringResource(
                DesktopRes.string.image_zoom_percent,
                (zoom * 100).roundToInt()
            ),
            style = MaterialTheme.typography.bodyMedium
        )
        TextButton(
            onClick = { onZoomChange(1f) },
            enabled = zoom != 1f
        ) { Text("Reset 100%") }
        TooltipIconButton(
            tooltip = stringResource(DesktopRes.string.image_zoom_in),
            onClick = { onZoomChange(textZoomStep(zoom, 1)) },
            enabled = zoom < TEXT_SCALE_MAX
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = stringResource(
                    DesktopRes.string.image_zoom_in
                )
            )
        }
        Spacer(Modifier.width(12.dp))
        // Labelled Find (2.1.19): an unlabelled search icon
        // read as no Find option at all.
        TextButton(onClick = { onFindOpenChange(!findOpen) }) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text("Find")
        }
        TextButton(onClick = onSelectAll) { Text("Select all") }
        TextButton(onClick = onCopy) { Text("Copy") }
        TextButton(
            onClick = { onWordWrapChange(!wordWrap) }
        ) {
            Text(if (wordWrap) "Wrap: on" else "Wrap: off")
        }
        copyResult?.let { result ->
            Text(
                text = result,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (findOpen) {
            OutlinedTextField(
                value = findQuery,
                onValueChange = onFindQueryChange,
                placeholder = { Text("Find") },
                singleLine = true,
                modifier = Modifier.width(240.dp)
                    .focusRequester(findFocus)
                    .reportTextInputFocus()
                    .onPreviewKeyEvent { event ->
                        when {
                            event.type == KeyEventType.KeyDown &&
                                event.key == Key.Escape -> {
                                onFindOpenChange(false)
                                true
                            }
                            event.type == KeyEventType.KeyDown &&
                                event.key == Key.Enter -> {
                                onFindStep(
                                    if (event.isShiftPressed) -1 else 1
                                )
                                true
                            }
                            else -> false
                        }
                    }
            )
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    findQuery.isEmpty() -> ""
                    matchCount == 0 -> "No matches"
                    currentMatch < 0 ->
                        if (matchCount == 1) "1 match"
                        else "$matchCount matches"
                    else -> "${currentMatch + 1} of $matchCount"
                },
                style = MaterialTheme.typography.bodyMedium
            )
            TooltipIconButton(
                tooltip = "Previous match",
                onClick = { onFindStep(-1) },
                enabled = matchCount > 0
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowUp,
                    contentDescription = "Previous match"
                )
            }
            TooltipIconButton(
                tooltip = "Next match",
                onClick = { onFindStep(1) },
                enabled = matchCount > 0
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Next match"
                )
            }
            TooltipIconButton(
                tooltip = "Close find",
                onClick = { onFindOpenChange(false) }
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close find")
            }
        }
    }
}
