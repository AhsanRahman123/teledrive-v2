package com.drdisagree.teledrive.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The bar is drawn over the screen, so a plain host would sit behind it. The inset animates,
 * because swapping the host would rebuild the snackbar mid-flight.
 *
 * Toasts are small wrap-content pills (2.1.5 share verdict: the
 * default full-width black bar covered the bottom row and read
 * as a second transfer bar beside the widget). Same pill shape
 * the PDF Copied toast already uses.
 *
 * 2.1.10: every snackbar in the PC app renders through here and
 * can be dismissed the Android way — mouse drag/swipe either
 * direction past [SNACKBAR_DISMISS_THRESHOLD_DP], or Esc while
 * it is showing. A short drag snaps back. The action button
 * (Undo) keeps its click: drag detection only claims movement
 * past touch slop, so a click starting on Undo still clicks,
 * and a drag starting on Undo dismisses without firing Undo.
 * Auto-timeout is untouched (SnackbarHostState owns it).
 */
@Composable
fun BottomBarSnackbarHost(
    hostState: SnackbarHostState,
    applyInset: Boolean = true,
    modifier: Modifier = Modifier
) {
    val target = if (applyInset) LocalBottomBarInset.current else 0.dp
    val inset by androidx.compose.animation.core.animateDpAsState(
        targetValue = target, label = "snackbarInset"
    )

    SnackbarHost(
        hostState = hostState,
        modifier = Modifier
            .padding(bottom = inset)
            .wrapContentWidth()
            .then(modifier)
    ) { data ->
        var dragX by remember(data) { mutableFloatStateOf(0f) }
        var dragging by remember(data) {
            androidx.compose.runtime.mutableStateOf(false)
        }
        val density = LocalDensity.current
        val thresholdPx = with(density) {
            SNACKBAR_DISMISS_THRESHOLD_DP.dp.toPx()
        }
        val shownX by animateFloatAsState(
            targetValue = if (dragging) dragX else 0f,
            label = "snackbarDrag"
        )
        val focusRequester = remember(data) { FocusRequester() }
        LaunchedEffect(data) {
            // Esc dismisses the showing card. Focus is taken
            // only by the card itself, never from a text field
            // the user is typing in (typing guard upstream
            // keeps its own focus; this request is best-effort).
            runCatching { focusRequester.requestFocus() }
        }
        Snackbar(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = SNACKBAR_PILL_MAX_WIDTH_DP.dp)
                .wrapContentWidth()
                .offset { IntOffset(shownX.roundToInt(), 0) }
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        event.key == Key.Escape
                    ) {
                        data.dismiss()
                        true
                    } else {
                        false
                    }
                }
                .pointerInput(data) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            if (snackbarDragDismisses(dragX, thresholdPx)) {
                                data.dismiss()
                            }
                            dragX = 0f
                        },
                        onDragCancel = {
                            dragging = false
                            dragX = 0f
                        },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            dragX += amount
                        }
                    )
                },
            shape = RoundedCornerShape(50),
            action = data.visuals.actionLabel?.let { label ->
                {
                    TextButton(onClick = { data.performAction() }) {
                        Text(label)
                    }
                }
            },
            dismissAction = if (data.visuals.withDismissAction) {
                {
                    TextButton(onClick = { data.dismiss() }) {
                        Text("Dismiss")
                    }
                }
            } else {
                null
            }
        ) {
            Text(data.visuals.message)
        }
    }
}

/** Toast pill cap: wraps its text, never spans the window. */
const val SNACKBAR_PILL_MAX_WIDTH_DP = 520

/** Drag distance (either direction) that dismisses the card. */
const val SNACKBAR_DISMISS_THRESHOLD_DP = 72

/**
 * Pure dismiss decision: a drag whose total horizontal travel
 * reaches the threshold dismisses, whichever direction; a
 * shorter drag snaps back and the card stays.
 */
fun snackbarDragDismisses(dragXPx: Float, thresholdPx: Float): Boolean =
    thresholdPx > 0f && abs(dragXPx) >= thresholdPx
