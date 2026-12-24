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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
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
    valueLabel: String = "",
    /**
     * Readout text replacing the percent (2.1.16 brightness
     * Auto: never-set shows "Auto", never a readback 0%).
     * Null = the usual percent readout.
     */
    readoutOverride: String? = null,
    /** Exact chosen icon colour (2.1.11 independent controls). */
    tint: Color = Color.White,
    /** Neutral panel foreground for label/readout text. */
    textColor: Color = Color.White,
    /** Chosen tint for slider fill/thumb; never fixed primary. */
    accent: Color = Color.White,
    /** Contrasting edge for a same-pole accent (F3). */
    accentEdge: Color = Color.Black,
    /**
     * Narrow-tray form (2026-12-24 portrait tray): the word
     * label drops (the readout % stays) and the slider shortens,
     * so volume + brightness + settings fit a picture-width tray
     * without clipping. The full form is unchanged.
     */
    compact: Boolean = false
) {
    val groupInteraction = remember { MutableInteractionSource() }
    val isHovered by groupInteraction.collectIsHoveredAsState()
    val sliderInteraction = remember { MutableInteractionSource() }
    val isDragging by sliderInteraction.collectIsDraggedAsState()

    var hasFocus by remember { mutableStateOf(false) }
    // Local drag value (2.1.12 volume flicker): while dragging
    // the thumb/readout follow this Float, never the parent's
    // Int echo (which lagged/rounded and made the thumb jump
    // back and forth). Parent value syncs only when not
    // dragging, i.e. whenever dragValue is null.
    var dragValue by remember { mutableStateOf<Float?>(null) }
    var lastEmitted by remember { mutableStateOf<Int?>(null) }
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

    // A click/keyboard step may never fire finished: once no
    // pointer/drag is active the parent value owns display.
    LaunchedEffect(isDragging, pointerPressed) {
        if (!isDragging && !pointerPressed) {
            dragValue = null
            lastEmitted = null
        }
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

    val displayedValue = dragValue ?: value
    val readout = readoutOverride
        ?: "${displayedValue.roundToInt()}%"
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
            ChromeIcon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint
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
                if (valueLabel.isNotBlank() && !compact) {
                    // Fixed-width slot: the applied readout
                    // ("Vol 120% of" vs "Volume") must never
                    // resize the row mid-drag (2.1.12 flicker).
                    Text(
                        text = valueLabel,
                        color = textColor,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        modifier = Modifier.width(96.dp)
                    )
                }
                Slider(
                    value = displayedValue.coerceIn(
                        valueRange.start, valueRange.endInclusive
                    ),
                    onValueChange = { next ->
                        if (sliderChangeAllowed(
                                pointerPressed = pointerPressed,
                                dragging = isDragging,
                                focused = hasFocus
                            )
                        ) {
                            dragValue = next
                            // Emit only on a rounded Int change:
                            // sub-integer drag motion moves the
                            // thumb smoothly without spamming the
                            // engine/prefs with identical values.
                            val quantized = quantizeSliderEmission(
                                next, lastEmitted, valueRange
                            )
                            if (quantized != null) {
                                lastEmitted = quantized
                                onValueChange(quantized.toFloat())
                            }
                        }
                    },
                    onValueChangeFinished = {
                        dragValue = null
                        lastEmitted = null
                        onValueChangeFinished()
                    },
                    valueRange = valueRange,
                    interactionSource = sliderInteraction,
                    modifier = Modifier
                        .width(if (compact) 84.dp else 108.dp)
                        .height(36.dp)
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
                    // Custom thin track: the expressive default track
                    // insets its fill from the thumb (detached fill +
                    // grey second pill, 2.1.6 verdict). Fill fraction
                    // is exact: 0% = empty, 100% = full, thumb centred
                    // on the fill edge.
                    thumb = {
                        ChromeSliderThumb(accent, accentEdge)
                    },
                    track = { sliderState ->
                        ChromeSliderTrack(
                            fraction = sliderFillFraction(
                                sliderState.value,
                                sliderState.valueRange.start,
                                sliderState.valueRange.endInclusive
                            ),
                            accent = accent,
                            edge = accentEdge,
                            trackColor = textColor.copy(alpha = 0.35f)
                        )
                    }
                )
                Text(
                    text = readout,
                    color = textColor,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    modifier = Modifier.width(
                        if (compact) 44.dp else 48.dp
                    )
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


/** Exact slider fill: 0 at the start, 1 at the end, linear between. */
internal fun sliderFillFraction(value: Float, start: Float, end: Float): Float =
    if (end <= start) 0f else ((value - start) / (end - start)).coerceIn(0f, 1f)

/**
 * Quantizer for slider emissions (2.1.12): the rounded Int to
 * emit for a raw drag [value], or null when it equals the
 * last emitted Int (no change worth sending). Clamped to
 * [range] first so an out-of-range drag never emits outside.
 */
internal fun quantizeSliderEmission(
    value: Float,
    lastEmitted: Int?,
    range: ClosedFloatingPointRange<Float>
): Int? {
    val quantized = value.coerceIn(range.start, range.endInclusive)
        .roundToInt()
    return quantized.takeIf { it != lastEmitted }
}

/** Displayed slider value: local drag wins, else parent. */
internal fun sliderDisplayValue(dragValue: Float?, parentValue: Float): Float =
    dragValue ?: parentValue
