package com.drdisagree.teledrive.desktop.documents

import kotlinx.coroutines.launch
import com.drdisagree.teledrive.presentation.common.MarkdownText
import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
import androidx.compose.ui.text.SpanStyle as FindSpanStyle
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.drdisagree.teledrive.core.files.Urls
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes
import com.drdisagree.teledrive.desktop.resources.image_zoom_in
import com.drdisagree.teledrive.desktop.resources.image_zoom_out
import com.drdisagree.teledrive.desktop.resources.image_zoom_percent
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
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
 * scale together (2.1.1 — scaling the font alone left the line height
 * at its 100% value, so zoomed lines rendered on top of each other).
 * Line height never drops below 1.4× the scaled font, whatever the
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
        // TextUnit is not Comparable, so maxOf cannot pick; compare
        // the raw values and keep the larger unit.
        lineHeight = if (declaredLineHeight.value >= (fontSize * 1.4f).value) {
            declaredLineHeight
        } else {
            fontSize * 1.4f
        }
    )
}

/**
 * Plain-text viewer: selectable text (emoji included — a plain
 * [Text] in a [SelectionContainer], not the deprecated ClickableText
 * whose selection offsets broke around surrogate pairs), links that
 * still open, and zoom by buttons or Ctrl+wheel with the line height
 * scaling with the font.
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
    // Per-file zoom identity (2.1.7 addendum): a new TXT starts
    // at 100% and remembers its own zoom; the global text scale
    // (shared with HTML/MD) is deliberately not read or written,
    // so 186% in HTML no longer opens TXT at 127%-style carry.
    fileKey: String = ""
) {
    var zoom by remember(fileKey) {
        mutableStateOf(
            if (fileKey.isEmpty()) {
                1f
            } else {
                HtmlZoomStore.zoomFor("txt:$fileKey")
                    .coerceIn(TEXT_SCALE_MIN, TEXT_SCALE_MAX)
            }
        )
    }
    LaunchedEffect(zoom, fileKey) {
        if (fileKey.isNotEmpty()) {
            HtmlZoomStore.remember("txt:$fileKey", zoom)
        }
    }
    val currentScale by rememberUpdatedState(zoom)
    var findOpen by remember(fileKey) { mutableStateOf(false) }
    var findQuery by remember(fileKey) { mutableStateOf("") }
    var currentMatch by remember(fileKey) { mutableStateOf(-1) }
    val matches = remember(text, findQuery) {
        textFindMatches(text, findQuery)
    }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    fun stepFind(direction: Int) {
        currentMatch = textFindStep(currentMatch, matches.size, direction)
        val match = matches.getOrNull(currentMatch) ?: return
        if (text.isNotEmpty()) {
            scope.launch {
                scrollState.animateScrollTo(
                    (scrollState.maxValue.toFloat() *
                        match.first / text.length).toInt()
                )
            }
        }
    }
    Column(
        modifier = modifier.fillMaxSize()
            .documentFindShortcut { findOpen = true }
    ) {
        DocumentZoomFindBar(
            zoom = zoom,
            onZoomChange = { zoom = it },
            findOpen = findOpen,
            onFindOpenChange = { findOpen = it },
            findQuery = findQuery,
            onFindQueryChange = {
                findQuery = it
                currentMatch = -1
            },
            matchCount = matches.size,
            currentMatch = currentMatch,
            onFindStep = ::stepFind
        )
        SelectionContainer {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type != PointerEventType.Scroll) continue
                                val change = event.changes.firstOrNull() ?: continue
                                if (event.keyboardModifiers.isCtrlPressed) {
                                    change.consume()
                                    // Smooth, proportional to the
                                    // wheel delta; read the CURRENT
                                    // scale every notch.
                                    val factor = kotlin.math.exp(
                                        -change.scrollDelta.y
                                            .coerceIn(-6f, 6f) * 0.12f
                                    )
                                    zoom = zoomTextScale(
                                        currentScale, factor
                                    )
                                }
                            }
                        }
                    }
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                val linkColor = MaterialTheme.colorScheme.primary
                val baseAnnotated = remember(text, linkColor) {
                    annotateTextLinks(text, linkColor, onOpenUrl)
                }
                val annotated = remember(
                    baseAnnotated, matches, currentMatch
                ) {
                    if (matches.isEmpty()) {
                        baseAnnotated
                    } else {
                        buildAnnotatedString {
                            append(baseAnnotated)
                            matches.forEachIndexed { index, range ->
                                addStyle(
                                    FindSpanStyle(
                                        background = if (
                                            index == currentMatch
                                        ) {
                                            Color(0xFFFF9800).copy(alpha = 0.65f)
                                        } else {
                                            Color(0xFFFFEB3B).copy(alpha = 0.5f)
                                        }
                                    ),
                                    range.first,
                                    range.last + 1
                                )
                            }
                        }
                    }
                }
                Text(
                    text = annotated,
                    style = scaledTextStyle(
                        MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        zoom
                    )
                )
                if (truncated && truncatedNote != null) {
                    Text(
                        text = truncatedNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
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
                (annotation as? LinkAnnotation.Url)?.let { onOpenUrl(it.url) }
            },
            start = match.range.first,
            end = match.range.first + url.length
        )
    }
}

/** Case-insensitive find matches, capped so a 1-letter query on
 * a huge file cannot build an unbounded highlight list. */
internal fun textFindMatches(
    text: String,
    query: String,
    cap: Int = 2000
): List<IntRange> {
    if (query.isEmpty() || text.isEmpty()) return emptyList()
    val haystack = text.lowercase()
    val needle = query.lowercase()
    val matches = mutableListOf<IntRange>()
    var from = 0
    while (matches.size < cap) {
        val at = haystack.indexOf(needle, from)
        if (at < 0) break
        matches += at until at + needle.length
        from = at + needle.length.coerceAtLeast(1)
    }
    return matches
}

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
 * Shared zoom + find bar for TXT and Markdown (viewer overhaul):
 * MD previously had no zoom controls at all and neither had
 * find. One bar, both viewers, standalone and inside archives.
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
    onFindStep: (Int) -> Unit
) {
    val findFocus = remember { FocusRequester() }
    LaunchedEffect(findOpen) {
        if (findOpen) runCatching { findFocus.requestFocus() }
    }
    Row(
        modifier = Modifier.fillMaxWidth()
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
        TooltipIconButton(
            tooltip = "Find in document (Ctrl+F)",
            onClick = { onFindOpenChange(!findOpen) }
        ) {
            Icon(Icons.Filled.Search, contentDescription = "Find")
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
 * Markdown viewer with the same zoom/find/select/copy surface
 * as TXT (viewer overhaul). Per-file zoom identity like TXT.
 */
@Composable
fun MarkdownViewer(
    text: String,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    fileKey: String = ""
) {
    var zoom by remember(fileKey) {
        mutableStateOf(
            if (fileKey.isEmpty()) {
                1f
            } else {
                HtmlZoomStore.zoomFor("md:$fileKey")
                    .coerceIn(TEXT_SCALE_MIN, TEXT_SCALE_MAX)
            }
        )
    }
    LaunchedEffect(zoom, fileKey) {
        if (fileKey.isNotEmpty()) HtmlZoomStore.remember("md:$fileKey", zoom)
    }
    var findOpen by remember(fileKey) { mutableStateOf(false) }
    var findQuery by remember(fileKey) { mutableStateOf("") }
    var currentMatch by remember(fileKey) { mutableStateOf(-1) }
    val matches = remember(text, findQuery) {
        textFindMatches(text, findQuery)
    }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    fun step(direction: Int) {
        currentMatch = textFindStep(currentMatch, matches.size, direction)
        val match = matches.getOrNull(currentMatch) ?: return
        if (text.isNotEmpty()) {
            scope.launch {
                scrollState.animateScrollTo(
                    (scrollState.maxValue.toFloat() *
                        match.first / text.length).toInt()
                )
            }
        }
    }
    val currentScale by rememberUpdatedState(zoom)
    Column(
        modifier = modifier.fillMaxSize()
            .documentFindShortcut { findOpen = true }
    ) {
        DocumentZoomFindBar(
            zoom = zoom,
            onZoomChange = { zoom = it },
            findOpen = findOpen,
            onFindOpenChange = { findOpen = it },
            findQuery = findQuery,
            onFindQueryChange = {
                findQuery = it
                currentMatch = -1
            },
            matchCount = matches.size,
            currentMatch = currentMatch,
            onFindStep = ::step
        )
        SelectionContainer {
            Column(
                modifier = Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type != PointerEventType.Scroll) {
                                    continue
                                }
                                val change = event.changes
                                    .firstOrNull() ?: continue
                                if (event.keyboardModifiers.isCtrlPressed) {
                                    change.consume()
                                    val factor = kotlin.math.exp(
                                        -change.scrollDelta.y
                                            .coerceIn(-6f, 6f) * 0.12f
                                    )
                                    zoom = zoomTextScale(currentScale, factor)
                                }
                            }
                        }
                    }
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                MarkdownText(
                    text = text,
                    onOpenUrl = onOpenUrl,
                    textScale = zoom
                )
            }
        }
    }
}
