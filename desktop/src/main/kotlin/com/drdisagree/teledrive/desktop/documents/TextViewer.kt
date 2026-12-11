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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
    modifier: Modifier = Modifier
) {
    val currentScale by rememberUpdatedState(textScale)
    val currentOnScale by rememberUpdatedState(onTextScaleChange)
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TooltipIconButton(
                tooltip = stringResource(DesktopRes.string.image_zoom_out),
                onClick = { onTextScaleChange(zoomTextScale(textScale, 1f / 1.15f)) },
                enabled = textScale > TEXT_SCALE_MIN
            ) {
                Icon(
                    Icons.Filled.Remove,
                    contentDescription = stringResource(DesktopRes.string.image_zoom_out)
                )
            }
            TextButton(onClick = { onTextScaleChange(1f) }) {
                Text(
                    stringResource(
                        DesktopRes.string.image_zoom_percent,
                        (textScale * 100).roundToInt()
                    )
                )
            }
            TooltipIconButton(
                tooltip = stringResource(DesktopRes.string.image_zoom_in),
                onClick = { onTextScaleChange(zoomTextScale(textScale, 1.15f)) },
                enabled = textScale < TEXT_SCALE_MAX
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
                                    val factor = if (change.scrollDelta.y < 0) {
                                        1.1f
                                    } else {
                                        1f / 1.1f
                                    }
                                    // Read the CURRENT scale every notch:
                                    // capturing it in the pointerInput
                                    // closure made every notch recompute
                                    // from the first scale.
                                    currentOnScale(
                                        zoomTextScale(currentScale, factor)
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
                        textScale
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
