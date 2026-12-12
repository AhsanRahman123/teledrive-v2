package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val DEAD_ZONE_PX = 12f
private const val MAX_VELOCITY_PX_PER_SEC = 4000f

/**
 * Middle-mouse autoscroll speed for a pointer [offsetFromAnchorPx]
 * pixels from where the wheel was clicked: still inside a small
 * dead zone, then growing with distance (Windows behaviour, field
 * test #22). Sign follows the offset.
 */
fun autoscrollVelocityPxPerSec(offsetFromAnchorPx: Float): Float {
    val distance = abs(offsetFromAnchorPx) - DEAD_ZONE_PX
    if (distance <= 0f) return 0f
    // Quadratic-ish ramp: gentle near the anchor, fast far away.
    val velocity = distance * 6f + distance * distance * 0.04f
    return velocity.coerceAtMost(MAX_VELOCITY_PX_PER_SEC) * sign(offsetFromAnchorPx)
}

/** Which way the autoscroll puck's arrows point right now. */
enum class AutoscrollDirection { NONE, UP, DOWN }

fun autoscrollDirection(offsetFromAnchorPx: Float): AutoscrollDirection = when {
    offsetFromAnchorPx > DEAD_ZONE_PX -> AutoscrollDirection.DOWN
    offsetFromAnchorPx < -DEAD_ZONE_PX -> AutoscrollDirection.UP
    else -> AutoscrollDirection.NONE
}

/**
 * Click the wheel, move the mouse, the list scrolls; click again
 * (any button) or scroll the wheel to stop. Attach to the
 * scrollable surface; [state] is the list/grid/column state it
 * drives. Inert on touch layouts.
 *
 * While active it draws the standard puck at the click point —
 * a circle with up/down arrows, the live direction filled
 * (2.1.2: middle-mouse scrolling worked in Files but showed no
 * indicator, unlike Arke and other apps). The puck is drawn by
 * this same modifier, so every surface that autoscrolls shows it.
 */
@Composable
fun Modifier.middleMouseAutoscroll(state: ScrollableState): Modifier {
    val scope = rememberCoroutineScope()
    if (LocalPlatformCapabilities.current.supportsTouchSelectionActionBar) return this
    val currentState by rememberUpdatedState(state)
    var anchor by remember { mutableStateOf<Offset?>(null) }
    var pointer by remember { mutableStateOf(Offset.Zero) }
    val puckBackground = MaterialTheme.colorScheme.surfaceContainerHigh
    val puckBorder = MaterialTheme.colorScheme.outline
    val puckArrow = MaterialTheme.colorScheme.onSurface
    val puckActive = MaterialTheme.colorScheme.primary

    return this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                var scrollJob: Job? = null

                fun stop() {
                    anchor = null
                    scrollJob?.cancel()
                    scrollJob = null
                }

                fun start(at: Offset) {
                    anchor = at
                    pointer = at
                    scrollJob?.cancel()
                    scrollJob = scope.launch {
                        var lastFrameMs = withFrameMillis { it }
                        while (isActive && anchor != null) {
                            val frameMs = withFrameMillis { it }
                            val elapsedSec =
                                ((frameMs - lastFrameMs).coerceIn(1L, 64L)) / 1000f
                            lastFrameMs = frameMs
                            val currentAnchor = anchor ?: break
                            val velocity = autoscrollVelocityPxPerSec(
                                pointer.y - currentAnchor.y
                            )
                            if (velocity != 0f) {
                                currentState.dispatchRawDelta(
                                    velocity * elapsedSec
                                )
                            }
                        }
                    }
                }

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull() ?: continue
                    when {
                        event.type == PointerEventType.Press &&
                            event.buttons.isTertiaryPressed -> {
                            if (anchor == null) start(change.position) else stop()
                            change.consume()
                        }

                        anchor != null && event.type == PointerEventType.Press -> {
                            stop()
                            change.consume()
                        }

                        anchor != null && event.type == PointerEventType.Scroll -> stop()

                        anchor != null && event.type == PointerEventType.Move -> {
                            pointer = change.position
                        }
                    }
                }
            }
        }
        .drawWithContent {
            drawContent()
            val center = anchor ?: return@drawWithContent
            val radius = 17.dp.toPx()
            drawCircle(
                color = puckBackground.copy(alpha = 0.96f),
                radius = radius,
                center = center
            )
            drawCircle(
                color = puckBorder,
                radius = radius,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            val direction = autoscrollDirection(pointer.y - center.y)
            drawAutoscrollArrow(
                center = Offset(center.x, center.y - radius * 0.42f),
                pointingUp = true,
                sizePx = radius * 0.42f,
                color = if (direction == AutoscrollDirection.UP) {
                    puckActive
                } else {
                    puckArrow
                }
            )
            drawAutoscrollArrow(
                center = Offset(center.x, center.y + radius * 0.42f),
                pointingUp = false,
                sizePx = radius * 0.42f,
                color = if (direction == AutoscrollDirection.DOWN) {
                    puckActive
                } else {
                    puckArrow
                }
            )
            drawCircle(
                color = puckArrow,
                radius = 1.8.dp.toPx(),
                center = center
            )
        }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAutoscrollArrow(
    center: Offset,
    pointingUp: Boolean,
    sizePx: Float,
    color: Color
) {
    val tipY = if (pointingUp) center.y - sizePx / 2 else center.y + sizePx / 2
    val baseY = if (pointingUp) center.y + sizePx / 2 else center.y - sizePx / 2
    val path = Path().apply {
        moveTo(center.x, tipY)
        lineTo(center.x - sizePx / 2, baseY)
        lineTo(center.x + sizePx / 2, baseY)
        close()
    }
    drawPath(path = path, color = color)
}
