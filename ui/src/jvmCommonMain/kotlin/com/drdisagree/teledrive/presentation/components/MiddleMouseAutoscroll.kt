package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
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

/**
 * Click the wheel, move the mouse, the list scrolls; click again
 * (any button) or scroll the wheel to stop. Attach to the
 * scrollable surface; [state] is the list/grid/column state it
 * drives. Inert on touch layouts.
 */
@Composable
fun Modifier.middleMouseAutoscroll(state: ScrollableState): Modifier {
    val scope = rememberCoroutineScope()
    if (LocalPlatformCapabilities.current.supportsTouchSelectionActionBar) return this
    val currentState by rememberUpdatedState(state)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            var anchor: Offset? = null
            var pointer: Offset = Offset.Zero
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
                        val elapsedSec = ((frameMs - lastFrameMs).coerceIn(1L, 64L)) / 1000f
                        lastFrameMs = frameMs
                        val currentAnchor = anchor ?: break
                        val velocity =
                            autoscrollVelocityPxPerSec(pointer.y - currentAnchor.y)
                        if (velocity != 0f) {
                            currentState.dispatchRawDelta(velocity * elapsedSec)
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
}
