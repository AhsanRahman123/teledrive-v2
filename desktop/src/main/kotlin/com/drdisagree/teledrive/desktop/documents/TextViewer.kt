package com.drdisagree.teledrive.desktop.documents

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
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TooltipIconButton(
                tooltip = stringResource(DesktopRes.string.image_zoom_out),
                onClick = { zoom = textZoomStep(zoom, -1) },
                enabled = zoom > TEXT_SCALE_MIN
            ) {
                Icon(
                    Icons.Filled.Remove,
                    contentDescription = stringResource(DesktopRes.string.image_zoom_out)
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
                onClick = { zoom = 1f },
                enabled = zoom != 1f
            ) {
                Text("Reset 100%")
            }
            TooltipIconButton(
                tooltip = stringResource(DesktopRes.string.image_zoom_in),
                onClick = { zoom = textZoomStep(zoom, 1) },
                enabled = zoom < TEXT_SCALE_MAX
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(DesktopRes.string.image_zoom_in)
                )
            }
        }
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
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                val linkColor = MaterialTheme.colorScheme.primary
                val annotated = remember(text, linkColor) {
                    annotateTextLinks(text, linkColor, onOpenUrl)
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
