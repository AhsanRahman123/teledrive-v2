package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Compact video-player level control. Hovering or keyboard-focusing
 * the control reveals its slider and its value readout; the slider
 * remains visible while dragging and hides after the configured
 * delay. It can also be kept expanded by disabling auto-hide, or
 * (for brightness) by clicking the icon.
 *
 * 2.1.2 field test: hovering a slider made its value increase with
 * no number shown to set it by. Two changes answer that: the value
 * is always read out beside the slider ("72%"), and a value change
 * is only accepted from a real press, drag, or keyboard focus —
 * hover alone can never move it. The reveal also no longer animates
 * the slider's width, so its geometry never slides under a
 * stationary pointer.
 */
@Composable
internal fun PlayerAutoHideSlider(
    icon: ImageVector,
    contentDescription: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    autoHide: Boolean,
    hideDelayMillis: Long,
    onButtonClick: () -> Unit,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    onDraggingChange: (Boolean) -> Unit = {},
    onActiveChange: (Boolean) -> Unit = {},
    expandOnClick: Boolean = false,
    valueLabel: String = ""
) {
    val groupInteraction = remember { MutableInteractionSource() }
    val isHovered by groupInteraction.collectIsHoveredAsState()
    val sliderInteraction = remember { MutableInteractionSource() }
    val isDragging by sliderInteraction.collectIsDraggedAsState()

    var hasFocus by remember { mutableStateOf(false) }
    var pointerPressed by remember { mutableStateOf(false) }
    var sliderVisible by remember { mutableStateOf(!autoHide) }
    var manuallyExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(autoHide, isHovered, isDragging, hasFocus, manuallyExpanded, hideDelayMillis) {
        if (!autoHide || isHovered || isDragging || hasFocus || manuallyExpanded) {
            sliderVisible = true
        } else if (sliderVisible) {
            delay(hideDelayMillis.coerceIn(500L, 10_000L))
            sliderVisible = false
        }
    }

    LaunchedEffect(isDragging) {
        onDraggingChange(isDragging)
    }

    LaunchedEffect(isHovered, isDragging, hasFocus, manuallyExpanded, sliderVisible, autoHide) {
        // Keep the player chrome visible until an auto-hiding slider has
        // completed its own delay. A permanently expanded slider must not
        // disable the player's separate control-bar auto-hide.
        onActiveChange(
            isHovered || isDragging || hasFocus || manuallyExpanded ||
                (autoHide && sliderVisible)
        )
    }

    DisposableEffect(Unit) {
        onDispose { onActiveChange(false) }
    }

    val readout = "${value.roundToInt()}%"
    Row(
        modifier = Modifier.hoverable(groupInteraction),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                if (expandOnClick) manuallyExpanded = !manuallyExpanded
                onButtonClick()
            },
            modifier = Modifier
                .size(38.dp)
                .onFocusChanged { hasFocus = it.isFocused }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White
            )
        }

        AnimatedVisibility(
            visible = sliderVisible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Slider(
                    value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                    onValueChange = { next ->
                        if (sliderChangeAllowed(
                                pointerPressed = pointerPressed,
                                dragging = isDragging,
                                focused = hasFocus
                            )
                        ) {
                            onValueChange(next)
                        }
                    },
                    onValueChangeFinished = onValueChangeFinished,
                    valueRange = valueRange,
                    interactionSource = sliderInteraction,
                    modifier = Modifier
                        .width(108.dp)
                        .height(40.dp)
                        .onFocusChanged { hasFocus = it.isFocused }
                        .semantics {
                            this.contentDescription =
                                if (valueLabel.isBlank()) readout
                                else "$valueLabel $readout"
                        }
                        .pointerInput(Unit) {
                            // Initial pass: observe the press before the
                            // slider acts on it, without consuming it.
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    when (event.type) {
                                        PointerEventType.Press -> pointerPressed = true
                                        PointerEventType.Release,
                                        PointerEventType.Exit -> pointerPressed = false
                                        else -> Unit
                                    }
                                }
                            }
                        },
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                    )
                )
                Text(
                    text = readout,
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.width(44.dp)
                )
            }
        }
    }
}

/**
 * A slider value may only change from an intentional input: pointer
 * pressed on it, an active drag, or keyboard focus (arrow keys).
 * Hover is deliberately not enough (2.1.2 hover-creep verdict).
 */
internal fun sliderChangeAllowed(
    pointerPressed: Boolean,
    dragging: Boolean,
    focused: Boolean
): Boolean = pointerPressed || dragging || focused
