package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferWidgetKind
import com.drdisagree.teledrive.domain.model.TransferWidgetStyle
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.model.WidgetPlacement
import com.drdisagree.teledrive.domain.model.decodeEnabledWidgets
import com.drdisagree.teledrive.domain.model.decodeWidgetPlacements
import com.drdisagree.teledrive.domain.model.legacyWidgetColourSpec
import com.drdisagree.teledrive.domain.model.widgetColourFor
import com.drdisagree.teledrive.domain.model.widgetPlacementFor
import com.drdisagree.teledrive.domain.model.withWidgetPlacement
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * The transfer-widget family (2026-12-24, Pranto's approved
 * picks): Clean Card (wide flat card, progress bar + chips, tap
 * grows upward Calm Grow), Capsule (round pill, ring + percent,
 * drag snaps to edge, tap blooms Dynamic-Island style Calm
 * Fade) and Pranto Island (top-centre pill, idle dot, stretch
 * announce, live percent/speed, All done, melt to dot). All
 * three share one spacious panel, are draggable with the place
 * remembered, hide by a separate button to a corner tab (tap
 * returns, hiding never pauses anything), and never paint
 * inside a viewer — the host gate decides that before this
 * composable is even called. The host also decides the content
 * rect: on PC this is hosted inside the content column, so the
 * sidebar, tab strip and status bar are outside its territory
 * by construction. Widgets only read state and call the
 * existing pause/resume/cancel/retry controls.
 */
@Composable
fun TransferWidgetFamily(
    prefs: UserPreferences,
    onPrefsChange: ((UserPreferences) -> UserPreferences) -> Unit,
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier,
    transferRepository: TransferRepository = koinInject()
) {
    val data = rememberTransferWidgetData(transferRepository)
    val legacyKind = when (prefs.transferWidgetStyle) {
        TransferWidgetStyle.STRIP -> TransferWidgetKind.CLEAN_CARD
        TransferWidgetStyle.BUBBLE -> TransferWidgetKind.CAPSULE
    }
    val legacyAnchor = remember(
        prefs.transferStripPosition, prefs.transferShowTabPosition,
        prefs.transferWidgetPosition, prefs.transferStripXFraction
    ) {
        migrateWidgetAnchor(
            prefs.transferStripPosition, prefs.transferStripPosition,
            prefs.transferShowTabPosition, prefs.transferWidgetPosition,
            prefs.transferStripXFraction
        )
    }
    val enabled = decodeEnabledWidgets(
        prefs.transferWidgetsEnabled, prefs.transferWidgetStyle
    )
    val legacyColour = legacyWidgetColourSpec(
        prefs.transferWidgetColor, prefs.transferWidgetCustomColorArgb
    )
    val appDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    BoxWithConstraints(modifier = modifier) {
        val contentWidthDp = maxWidth.value
        for (kind in TransferWidgetKind.entries) {
            if (kind !in enabled) continue
            key(kind) {
                val spec = widgetColourFor(
                    prefs.transferWidgetColours, kind, legacyColour, legacyKind
                )
                val colours = widgetFaceColours(spec, appDark)
                val placement = widgetPlacementFor(
                    prefs.transferWidgetPlacements, kind,
                    legacyAnchor = legacyAnchor,
                    legacyHidden = prefs.transferWidgetHidden,
                    legacyKind = legacyKind
                )
                WidgetHost(
                    kind = kind,
                    data = data,
                    colours = colours,
                    placement = placement,
                    contentWidthDp = contentWidthDp,
                    containerWidthPx = constraints.maxWidth.toFloat(),
                    containerHeightPx = constraints.maxHeight.toFloat(),
                    onPlacementChange = { next ->
                        onPrefsChange { current ->
                            // Seed the legacy widget's placement
                            // before clearing its hidden flag, so
                            // persisting one widget never un-hides
                            // another that was hidden pre-family.
                            var encoded = current.transferWidgetPlacements
                            if (kind != legacyKind &&
                                legacyKind !in decodeWidgetPlacements(encoded)
                            ) {
                                encoded = withWidgetPlacement(
                                    encoded, legacyKind,
                                    WidgetPlacement(
                                        legacyAnchor.first,
                                        legacyAnchor.second,
                                        prefs.transferWidgetHidden
                                    )
                                )
                            }
                            current.copy(
                                transferWidgetPlacements = withWidgetPlacement(
                                    encoded, kind, next
                                ),
                                // The family placement is the truth
                                // now; clear the legacy hidden flag
                                // so it can never resurrect a face.
                                transferWidgetHidden = false
                            )
                        }
                    },
                    onOpenTransfers = onOpenTransfers,
                    transferRepository = transferRepository
                )
            }
        }
    }
}

/** One widget: drag/snap/hide machinery around its face/panel. */
@Composable
private fun WidgetHost(
    kind: TransferWidgetKind,
    data: TransferWidgetData,
    colours: WidgetFaceColours,
    placement: WidgetPlacement,
    contentWidthDp: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
    onPlacementChange: (WidgetPlacement) -> Unit,
    onOpenTransfers: () -> Unit,
    transferRepository: TransferRepository
) {
    val summary = data.summary
    val scope = rememberCoroutineScope()
    var panelOpen by remember(kind) { mutableStateOf(false) }
    var openedByHover by remember(kind) { mutableStateOf(false) }

    // Local anchor owns the resting spot; persisted emissions are
    // adopted only while resting (prefs-echo guard), so a late
    // echo never moves a widget he just placed.
    var anchor by remember(kind) {
        mutableStateOf(placement.centreX to placement.centreY)
    }
    var userMoved by remember(kind) { mutableStateOf(false) }
    var lastPersisted by remember(kind) { mutableStateOf<String?>(null) }
    LaunchedEffect(placement.centreX, placement.centreY) {
        val incoming = encodeWidgetAnchor(placement.centreX, placement.centreY)
        anchor = widgetAnchorOnPersistedEmission(
            anchor, lastPersisted, incoming, userMoved
        ) ?: anchor
    }
    fun persist(next: WidgetPlacement) {
        anchor = next.centreX to next.centreY
        userMoved = true
        lastPersisted = encodeWidgetAnchor(next.centreX, next.centreY)
        onPlacementChange(next)
    }

    // Island announce/done deadlines (stretch on activity start,
    // All done then melt). Other kinds ignore these.
    var announceUntil by remember(kind) { mutableLongStateOf(0L) }
    var doneUntil by remember(kind) { mutableLongStateOf(0L) }
    var previousActive by remember(kind) { mutableStateOf(summary.activeCount) }
    var nowMs by remember(kind) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(summary.activeCount, summary.completedCount) {
        val now = System.currentTimeMillis()
        if (activityStarted(previousActive, summary.activeCount)) {
            announceUntil = now + 2_600L
        }
        if (activityFinished(
                previousActive, summary.activeCount, summary.completedCount
            )
        ) {
            doneUntil = now + 3_200L
        }
        previousActive = summary.activeCount
        nowMs = now
    }
    LaunchedEffect(announceUntil, doneUntil) {
        while (System.currentTimeMillis() <
            maxOf(announceUntil, doneUntil)
        ) {
            delay(200L)
            nowMs = System.currentTimeMillis()
        }
        nowMs = System.currentTimeMillis()
    }
    val island = islandFace(summary, panelOpen, announceUntil, doneUntil, nowMs)

    val actions = rememberWidgetActions(data, transferRepository)

    if (placement.hidden) {
        CornerTab(
            kind = kind,
            summary = summary,
            colours = colours,
            corner = tuckedCorner(placement),
            containerWidthPx = containerWidthPx,
            containerHeightPx = containerHeightPx,
            onReturn = { persist(placement.copy(hidden = false)) }
        )
        return
    }

    DraggableWidget(
        anchor = anchor,
        containerWidthPx = containerWidthPx,
        containerHeightPx = containerHeightPx,
        // Clean Card panel grows UPWARD from the card: the card
        // (face) keeps its anchored centre, the panel stacks
        // above it, so the thing he tapped never jumps (D6).
        anchorAtFaceCentre = kind == TransferWidgetKind.CLEAN_CARD,
        onAnchorPersist = { centre ->
            persist(
                WidgetPlacement(centre.first, centre.second, hidden = false)
            )
        },
        onTap = {
            openedByHover = false
            panelOpen = !panelOpen
        },
        onHoverChange = if (kind == TransferWidgetKind.ISLAND) {
            { hovering ->
                if (hovering && !panelOpen) {
                    openedByHover = true
                    panelOpen = true
                } else if (!hovering && openedByHover) {
                    openedByHover = false
                    panelOpen = false
                }
            }
        } else {
            null
        },
        hideButton = {
            HideButton(colours) {
                panelOpen = false
                persist(placement.copy(
                    centreX = anchor.first, centreY = anchor.second,
                    hidden = true
                ))
            }
        }
    ) { faceMeasured ->
        when (kind) {
            TransferWidgetKind.CLEAN_CARD -> Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = panelOpen,
                    enter = expandVertically(
                        expandFrom = Alignment.Bottom,
                        animationSpec = tween(320, easing = FastOutSlowInEasing)
                    ) + fadeIn(tween(220, delayMillis = 160)),
                    exit = shrinkVertically(
                        shrinkTowards = Alignment.Bottom,
                        animationSpec = tween(240, easing = FastOutSlowInEasing)
                    ) + fadeOut(tween(120))
                ) {
                    SpaciousPanel(
                        data = data, colours = colours,
                        contentWidthDp = contentWidthDp,
                        contentHeightDp = containerHeightPx /
                            LocalDensity.current.density,
                        actions = actions,
                        onClose = { panelOpen = false },
                        onHide = {
                            panelOpen = false
                            persist(placement.copy(
                                centreX = anchor.first,
                                centreY = anchor.second, hidden = true
                            ))
                        },
                        onOpenTransfers = {
                            panelOpen = false
                            onOpenTransfers()
                        }
                    )
                }
                Box(Modifier.onSizeChanged { faceMeasured(it.height.toFloat()) }) {
                    CleanCardFace(
                        summary = summary, colours = colours,
                        contentWidthDp = contentWidthDp, actions = actions
                    )
                }
            }

            TransferWidgetKind.CAPSULE -> Box(
                Modifier.animateContentSize(
                    tween(320, easing = FastOutSlowInEasing)
                )
            ) {
                if (panelOpen) {
                    SettledWords {
                    SpaciousPanel(
                        data = data, colours = colours,
                        contentWidthDp = contentWidthDp,
                        contentHeightDp = containerHeightPx /
                            LocalDensity.current.density,
                        actions = actions,
                        onClose = { panelOpen = false },
                        onHide = {
                            panelOpen = false
                            persist(placement.copy(
                                centreX = anchor.first,
                                centreY = anchor.second, hidden = true
                            ))
                        },
                        onOpenTransfers = {
                            panelOpen = false
                            onOpenTransfers()
                        }
                    )
                    }
                } else {
                    CapsuleFace(
                        summary = summary, colours = colours,
                        contentWidthDp = contentWidthDp, actions = actions
                    )
                }
            }

            TransferWidgetKind.ISLAND -> Box(
                Modifier.animateContentSize(
                    tween(340, easing = FastOutSlowInEasing)
                )
            ) {
                when (island) {
                    IslandFace.PANEL -> SettledWords {
                    SpaciousPanel(
                        data = data, colours = colours,
                        contentWidthDp = contentWidthDp,
                        contentHeightDp = containerHeightPx /
                            LocalDensity.current.density,
                        actions = actions,
                        onClose = { panelOpen = false },
                        onHide = {
                            panelOpen = false
                            persist(placement.copy(
                                centreX = anchor.first,
                                centreY = anchor.second, hidden = true
                            ))
                        },
                        onOpenTransfers = {
                            panelOpen = false
                            onOpenTransfers()
                        }
                    )
                    }
                    IslandFace.DOT -> IslandDot(colours, summary)
                    IslandFace.ANNOUNCE, IslandFace.LIVE, IslandFace.DONE ->
                        IslandPill(
                            summary = summary, colours = colours,
                            contentWidthDp = contentWidthDp,
                            done = island == IslandFace.DONE,
                            announce = island == IslandFace.ANNOUNCE
                        )
                }
            }
        }
    }
}

/** Existing controls only — the engine is never touched here. */
private class WidgetActions(
    val pauseAll: () -> Unit,
    val resumeAll: () -> Unit,
    val cancelAll: () -> Unit,
    val retryFailed: () -> Unit,
    val clearDone: () -> Unit,
    val pauseOne: (String) -> Unit,
    val resumeOne: (String) -> Unit,
    val cancelOne: (String) -> Unit
)

@Composable
private fun rememberWidgetActions(
    data: TransferWidgetData,
    transferRepository: TransferRepository
): WidgetActions {
    val scope = rememberCoroutineScope()
    val failedIds = data.failedRows.map { it.id }
    return remember(failedIds) {
        WidgetActions(
            pauseAll = { scope.launch { transferRepository.pauseAll() } },
            resumeAll = { scope.launch { transferRepository.resumeAll() } },
            cancelAll = { scope.launch { transferRepository.cancelAll() } },
            retryFailed = {
                scope.launch {
                    failedIds.forEach { transferRepository.retry(it) }
                }
            },
            clearDone = { scope.launch { transferRepository.clearFinished() } },
            pauseOne = { id -> scope.launch { transferRepository.pause(id) } },
            resumeOne = { id -> scope.launch { transferRepository.resume(id) } },
            cancelOne = { id -> scope.launch { transferRepository.cancel(id) } }
        )
    }
}

/**
 * Drag machinery shared by all three widgets: 1:1 tracking in
 * the Initial pass (buttons inside stay buttons, a press that
 * never passes slop is a tap), clamped inside the CONTENT rect
 * the host gave us, snap to the nearest content edge on
 * release, position persisted exactly once. The separate hide
 * button rides at the top-end corner, outside the drag/tap
 * surface, so hiding is never a mis-tap on the face.
 */
@Composable
private fun DraggableWidget(
    anchor: Pair<Float, Float>,
    containerWidthPx: Float,
    containerHeightPx: Float,
    anchorAtFaceCentre: Boolean,
    onAnchorPersist: (Pair<Float, Float>) -> Unit,
    onTap: () -> Unit,
    onHoverChange: ((Boolean) -> Unit)?,
    hideButton: @Composable () -> Unit,
    content: @Composable (faceMeasured: (Float) -> Unit) -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var contentWidthPx by remember { mutableFloatStateOf(0f) }
    var contentHeightPx by remember { mutableFloatStateOf(0f) }
    var faceHeightPx by remember { mutableFloatStateOf(0f) }
    var dragOffset by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var dragging by remember { mutableStateOf(false) }
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnPersist by rememberUpdatedState(onAnchorPersist)
    val currentHover by rememberUpdatedState(onHoverChange)

    val marginPx = with(density) { 12.dp.toPx() }
    // Room reserved at top/end so the hide button never covers
    // the face's own words or controls.
    val reservePx = with(density) { 14.dp.toPx() }
    val totalWidthPx = contentWidthPx + reservePx
    val totalHeightPx = contentHeightPx + reservePx
    val maxXPx = (containerWidthPx - totalWidthPx - marginPx)
        .coerceAtLeast(marginPx)
    val maxYPx = (containerHeightPx - totalHeightPx - marginPx)
        .coerceAtLeast(marginPx)
    // Anchor point inside the content: face centre for the card
    // (panel grows above a stationary card), content centre for
    // the pill/island bloom.
    val anchorPointY = if (anchorAtFaceCentre && faceHeightPx > 0f) {
        totalHeightPx - faceHeightPx / 2f
    } else {
        totalHeightPx / 2f
    }
    val restingX = (anchor.first * containerWidthPx - totalWidthPx / 2f)
        .coerceIn(marginPx, maxXPx)
    val restingY = (anchor.second * containerHeightPx - anchorPointY)
        .coerceIn(marginPx, maxYPx)
    val liveX = dragOffset?.first ?: restingX
    val liveY = dragOffset?.second ?: restingY
    val currentLiveX by rememberUpdatedState(liveX)
    val currentLiveY by rememberUpdatedState(liveY)
    val currentMaxX by rememberUpdatedState(maxXPx)
    val currentMaxY by rememberUpdatedState(maxYPx)
    val currentTotalW by rememberUpdatedState(totalWidthPx)
    val currentTotalH by rememberUpdatedState(totalHeightPx)
    val currentAnchorPointY by rememberUpdatedState(anchorPointY)

    Box(
        modifier = Modifier
            .graphicsLayer {
                translationX = liveX
                translationY = liveY
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        when (event.type) {
                            PointerEventType.Enter ->
                                currentHover?.invoke(true)
                            PointerEventType.Exit ->
                                currentHover?.invoke(false)
                            PointerEventType.Press -> {
                                if (!event.buttons.isPrimaryPressed) continue
                                val down = event.changes.firstOrNull()
                                    ?: continue
                                val grabX = down.position.x
                                val grabY = down.position.y
                                val startX = currentLiveX
                                val startY = currentLiveY
                                var liveOffsetX = startX
                                var liveOffsetY = startY
                                val tracker = WidgetDragTracker(grabX, grabY)
                                var released = false
                                while (!released) {
                                    val moveEvent = awaitPointerEvent(
                                        PointerEventPass.Initial
                                    )
                                    val change = moveEvent.changes
                                        .firstOrNull { it.id == down.id }
                                        ?: break
                                    if (!change.pressed) {
                                        released = true
                                        break
                                    }
                                    if (tracker.move(
                                            change.position.x,
                                            change.position.y
                                        )
                                    ) {
                                        dragging = true
                                        change.consume()
                                        liveOffsetX = dragOffsetFromLocal(
                                            start = startX,
                                            grabLocal = grabX,
                                            currentLocal = change.position.x,
                                            currentTranslation = liveOffsetX,
                                            min = marginPx,
                                            max = currentMaxX
                                        )
                                        liveOffsetY = dragOffsetFromLocal(
                                            start = startY,
                                            grabLocal = grabY,
                                            currentLocal = change.position.y,
                                            currentTranslation = liveOffsetY,
                                            min = marginPx,
                                            max = currentMaxY
                                        )
                                        dragOffset = liveOffsetX to liveOffsetY
                                    }
                                }
                                dragging = false
                                when (tracker.finish(cancelled = !released)) {
                                    WidgetDragOutcome.TAP -> {
                                        dragOffset = null
                                        // Buttons inside consume their
                                        // own clicks in the Main pass;
                                        // a tap on empty face reaches
                                        // here only via the face's own
                                        // clickable below.
                                    }
                                    WidgetDragOutcome.PERSIST -> {
                                        val snapped =
                                            snapWidgetOffsetToNearestEdge(
                                                liveOffsetX, liveOffsetY,
                                                currentTotalW, currentTotalH,
                                                containerWidthPx,
                                                containerHeightPx,
                                                marginPx
                                            )
                                        scope.launch {
                                            val animX = Animatable(liveOffsetX)
                                            val animY = Animatable(liveOffsetY)
                                            launch {
                                                animX.animateTo(
                                                    snapped.first,
                                                    tween(
                                                        200,
                                                        easing =
                                                            FastOutSlowInEasing
                                                    )
                                                ) {
                                                    dragOffset = value to
                                                        (dragOffset?.second
                                                            ?: snapped.second)
                                                }
                                            }
                                            animY.animateTo(
                                                snapped.second,
                                                tween(
                                                    200,
                                                    easing = FastOutSlowInEasing
                                                )
                                            ) {
                                                dragOffset =
                                                    (dragOffset?.first
                                                        ?: snapped.first) to
                                                        value
                                            }
                                            currentOnPersist(
                                                widgetCentreFraction(
                                                    snapped.first,
                                                    currentTotalW,
                                                    containerWidthPx
                                                ) to (
                                                    (snapped.second +
                                                        currentAnchorPointY) /
                                                        containerHeightPx
                                                            .coerceAtLeast(1f)
                                                    ).coerceIn(0f, 1f)
                                            )
                                            dragOffset = null
                                        }
                                    }
                                    WidgetDragOutcome.RESTORE,
                                    WidgetDragOutcome.NONE ->
                                        dragOffset = null
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .padding(top = 14.dp, end = 14.dp)
                .onSizeChanged {
                    contentWidthPx = it.width.toFloat()
                    contentHeightPx = it.height.toFloat()
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = { currentOnTap() }
                )
        ) {
            content { height -> faceHeightPx = height }
        }
        Box(modifier = Modifier.align(Alignment.TopEnd)) {
            hideButton()
        }
    }
}

/** Separate round hide button — never part of the face tap. */
@Composable
private fun HideButton(colours: WidgetFaceColours, onHide: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color(colours.textArgb),
        contentColor = Color(colours.faceArgb),
        shadowElevation = 4.dp,
        modifier = Modifier.size(28.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clickable(role = Role.Button, onClick = onHide)
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Hide widget to corner",
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Hidden state: a small tab tucked into the nearest content
 * corner. One tap brings the widget back to its anchor.
 * Hiding never pauses, cancels or otherwise touches transfers.
 */
@Composable
private fun CornerTab(
    kind: TransferWidgetKind,
    summary: TransferStripSummary,
    colours: WidgetFaceColours,
    corner: Pair<Float, Float>,
    containerWidthPx: Float,
    containerHeightPx: Float,
    onReturn: () -> Unit
) {
    val density = LocalDensity.current
    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var tabHeightPx by remember { mutableFloatStateOf(0f) }
    val marginPx = with(density) { 12.dp.toPx() }
    val widthPx = if (tabWidthPx > 0f) tabWidthPx else with(density) { 110.dp.toPx() }
    val heightPx = if (tabHeightPx > 0f) tabHeightPx else with(density) { 44.dp.toPx() }
    val offsetX = widgetOffsetForCentre(
        corner.first, containerWidthPx, widthPx, marginPx
    )
    // Several hidden widgets tuck to the same corner: stack
    // their tabs toward the centre instead of overlapping.
    val stackPx = with(density) { (kind.ordinal * 54).dp.toPx() }
    val offsetY = widgetOffsetForCentre(
        corner.second, containerHeightPx, heightPx, marginPx
    ) + if (corner.second < 0.5f) stackPx else -stackPx
    val label = when (kind) {
        TransferWidgetKind.CLEAN_CARD -> "Card"
        TransferWidgetKind.CAPSULE -> "Capsule"
        TransferWidgetKind.ISLAND -> "Island"
    }
    val count = summary.activeCount + summary.pausedCount +
        summary.enqueueingCount
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(colours.faceArgb),
        contentColor = Color(colours.textArgb),
        shadowElevation = 6.dp,
        modifier = Modifier
            .onSizeChanged {
                tabWidthPx = it.width.toFloat()
                tabHeightPx = it.height.toFloat()
            }
            .graphicsLayer {
                translationX = offsetX
                translationY = offsetY
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onReturn)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(colours.accentArgb))
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (count > 0) "$label · $count" else label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * Words appear only when the shape has settled: panel content
 * fades in after the bloom morph is mostly done (Calm Fade
 * sequencing), never mid-stretch.
 */
@Composable
private fun SettledWords(content: @Composable () -> Unit) {
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { settled = true }
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (settled) 1f else 0f,
        animationSpec = tween(240, delayMillis = 170),
        label = "settledWords"
    )
    Box(Modifier.graphicsLayer { this.alpha = settledTextAlpha(
        0.55f + 0.45f * alpha
    ) }) {
        content()
    }
}

/** Gradient progress bar: accent into fade colour, rounded. */
@Composable
private fun GradientProgress(
    progress: Float,
    colours: WidgetFaceColours,
    heightDp: Int = 8
) {
    val track = Color(colours.mutedArgb).copy(alpha = 0.25f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(track)
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(heightDp.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(colours.accentArgb),
                            Color(colours.fadeArgb)
                        )
                    )
                )
        )
    }
}

/** Direction icon chip in the widget's accent (gradient if fade). */
@Composable
private fun DirectionChip(
    summary: TransferStripSummary,
    colours: WidgetFaceColours,
    sizeDp: Int = 42
) {
    val moment = widgetMoment(summary)
    val icon = when (moment) {
        WidgetMoment.DOWNLOADING -> Icons.Filled.ArrowDownward
        WidgetMoment.ALL_DONE -> Icons.Filled.Check
        WidgetMoment.BOTH_WAYS, WidgetMoment.IDLE -> Icons.Filled.SwapVert
        else -> Icons.Filled.ArrowUpward
    }
    val accent = Color(colours.accentArgb)
    val onAccent = if (accent.luminance() > 0.45f) {
        Color(0xFF14202E)
    } else {
        Color.White
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(accent, Color(colours.fadeArgb))
                )
            )
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = onAccent,
            modifier = Modifier.size((sizeDp * 0.55f).dp)
        )
    }
}

/** Pause / play / retry: one tap, only the control that applies. */
@Composable
private fun PrimaryControl(
    summary: TransferStripSummary,
    colours: WidgetFaceColours,
    actions: WidgetActions
) {
    when {
        summary.activeCount > 0 -> TooltipIconButton(
            onClick = actions.pauseAll,
            tooltip = "Pause all",
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                Icons.Filled.Pause,
                contentDescription = "Pause all",
                tint = Color(colours.textArgb)
            )
        }
        summary.pausedCount > 0 -> TooltipIconButton(
            onClick = actions.resumeAll,
            tooltip = "Resume all",
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = "Resume all",
                tint = Color(colours.textArgb)
            )
        }
        summary.failedCount > 0 -> TooltipIconButton(
            onClick = actions.retryFailed,
            tooltip = "Retry failed",
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                Icons.Filled.Refresh,
                contentDescription = "Retry failed",
                tint = Color(colours.accentArgb)
            )
        }
        else -> Unit
    }
}

private fun headlineFor(summary: TransferStripSummary): WidgetHeadline =
    widgetHeadline(
        summary = summary,
        speedLabel = if (summary.speedBytesPerSecond > 0) {
            Formatters.speed(summary.speedBytesPerSecond)
        } else {
            null
        },
        etaLabel = etaPlainWords(widgetEtaSeconds(summary))
    )

/** Count chips: labelled facts only, wrapping, never truncated. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CountChips(
    summary: TransferStripSummary,
    colours: WidgetFaceColours
) {
    val chips = widgetChips(summary)
    if (chips.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (chip in chips) {
            val isDone = chip.endsWith(" done")
            val isFailed = chip.endsWith(" failed")
            val bg = when {
                isDone -> Color(0xFF16A34A).copy(alpha = 0.16f)
                isFailed -> Color(0xFFDC2626).copy(alpha = 0.16f)
                else -> Color(colours.accentArgb).copy(alpha = 0.14f)
            }
            val fg = when {
                isDone -> if (colours.darkFace) {
                    Color(0xFF4ADE80)
                } else {
                    Color(0xFF15803D)
                }
                isFailed -> if (colours.darkFace) {
                    Color(0xFFF87171)
                } else {
                    Color(0xFFB91C1C)
                }
                else -> Color(colours.textArgb)
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(bg)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    chip,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = fg,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Clean Card: wide flat card — icon, plain title/subtitle,
 * gradient progress bar, active/waiting/done chips. Tap grows
 * the panel upward (host stacks it above this card).
 */
@Composable
private fun CleanCardFace(
    summary: TransferStripSummary,
    colours: WidgetFaceColours,
    contentWidthDp: Float,
    actions: WidgetActions
) {
    val headline = headlineFor(summary)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(colours.faceArgb),
        contentColor = Color(colours.textArgb),
        shadowElevation = 10.dp,
        modifier = Modifier.width(cleanCardWidthDp(contentWidthDp).dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DirectionChip(summary, colours)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        headline.title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(colours.textArgb)
                    )
                    Text(
                        headline.subtitle,
                        fontSize = 14.sp,
                        color = Color(colours.mutedArgb)
                    )
                }
                PrimaryControl(summary, colours, actions)
            }
            if (summary.totalBytes > 0 || summary.activeCount > 0) {
                GradientProgress(summary.progress, colours)
            }
            CountChips(summary, colours)
        }
    }
}

/**
 * Capsule: round pill with progress ring + percent and plain
 * words beside it — a rectangle for text, so nothing truncates
 * the way the old circle did. Drag snaps to the nearest edge;
 * tap blooms into the shared panel.
 */
@Composable
private fun CapsuleFace(
    summary: TransferStripSummary,
    colours: WidgetFaceColours,
    contentWidthDp: Float,
    actions: WidgetActions
) {
    val headline = headlineFor(summary)
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(colours.faceArgb),
        contentColor = Color(colours.textArgb),
        shadowElevation = 10.dp,
        modifier = Modifier.width(pillWidthDp(contentWidthDp).dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp
            )
        ) {
            ProgressRing(summary, colours)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    headline.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(colours.textArgb)
                )
                Text(
                    headline.subtitle,
                    fontSize = 13.sp,
                    color = Color(colours.mutedArgb)
                )
            }
            PrimaryControl(summary, colours, actions)
        }
    }
}

@Composable
private fun ProgressRing(
    summary: TransferStripSummary,
    colours: WidgetFaceColours
) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(54.dp)) {
        Canvas(Modifier.size(54.dp)) {
            val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = Color(colours.mutedArgb).copy(alpha = 0.25f),
                startAngle = -90f, sweepAngle = 360f, useCenter = false,
                style = stroke
            )
            val sweep = 360f * summary.progress.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color(colours.accentArgb),
                            Color(colours.fadeArgb)
                        )
                    ),
                    startAngle = -90f, sweepAngle = sweep,
                    useCenter = false, style = stroke
                )
            }
        }
        Text(
            text = when {
                summary.totalBytes > 0 -> "${summary.percent}%"
                summary.failedCount > 0 && summary.activeCount == 0 ->
                    "${summary.failedCount}"
                else -> "0%"
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color(colours.textArgb),
            maxLines = 1
        )
        if (summary.failedCount > 0 && summary.activeCount > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFDC2626))
            ) {
                Text(
                    "${summary.failedCount}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

/** Island at rest: a tiny dot. Tap (or hover) blooms the panel. */
@Composable
private fun IslandDot(
    colours: WidgetFaceColours,
    summary: TransferStripSummary
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(colours.faceArgb),
        contentColor = Color(colours.textArgb),
        shadowElevation = 6.dp
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(colours.accentArgb),
                                Color(colours.fadeArgb)
                            )
                        )
                    )
            )
        }
    }
}

/**
 * Island live/announce/done pill: stretch announcement on
 * activity start, live percent + up/down speeds together while
 * work moves, All done before melting back to the dot.
 */
@Composable
private fun IslandPill(
    summary: TransferStripSummary,
    colours: WidgetFaceColours,
    contentWidthDp: Float,
    done: Boolean,
    announce: Boolean
) {
    val headline = headlineFor(summary)
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(colours.faceArgb),
        contentColor = Color(colours.textArgb),
        shadowElevation = 10.dp,
        modifier = Modifier.width(pillWidthDp(contentWidthDp).dp)
    ) {
        Column(
            modifier = Modifier.padding(
                start = 14.dp, end = 18.dp, top = 12.dp, bottom = 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DirectionChip(summary, colours, sizeDp = 38)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = when {
                            done -> "All done"
                            announce -> headline.title + " started"
                            else -> headline.title
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(colours.textArgb)
                    )
                    Text(
                        text = when {
                            done -> "${summary.completedCount} done"
                            summary.uploadSpeedBytesPerSecond > 0 &&
                                summary.downloadSpeedBytesPerSecond > 0 ->
                                "Up " + Formatters.speed(
                                    summary.uploadSpeedBytesPerSecond
                                ) + " · Down " + Formatters.speed(
                                    summary.downloadSpeedBytesPerSecond
                                )
                            else -> headline.subtitle
                        },
                        fontSize = 13.sp,
                        color = Color(colours.mutedArgb)
                    )
                }
                if (summary.totalBytes > 0 && !done) {
                    Text(
                        "${summary.percent}%",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(colours.accentArgb)
                    )
                }
            }
            if (!done && summary.totalBytes > 0) {
                GradientProgress(summary.progress, colours, heightDp = 6)
            }
        }
    }
}

/**
 * The one spacious panel inside all three widgets: roomy rows
 * with a progress bar under each row's words, counts as chips,
 * and bottom actions as separated pill buttons below a divider
 * that wrap instead of cramming. No blank lines when idle, no
 * ellipsised totals, "+N more" instead of a silent row cap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpaciousPanel(
    data: TransferWidgetData,
    colours: WidgetFaceColours,
    contentWidthDp: Float,
    contentHeightDp: Float = 900f,
    actions: WidgetActions,
    onClose: () -> Unit,
    onHide: () -> Unit,
    onOpenTransfers: () -> Unit
) {
    val summary = data.summary
    val headline = headlineFor(summary)
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color(colours.faceArgb),
        contentColor = Color(colours.textArgb),
        shadowElevation = 14.dp,
        modifier = Modifier.width(widgetPanelWidthDp(contentWidthDp).dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when (widgetMoment(summary)) {
                        WidgetMoment.UPLOADING -> "Uploads"
                        WidgetMoment.DOWNLOADING -> "Downloads"
                        WidgetMoment.BOTH_WAYS -> "Uploads + Downloads"
                        else -> "Transfers"
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(colours.textArgb),
                    modifier = Modifier.weight(1f)
                )
                if (summary.totalBytes > 0) {
                    Text(
                        "${summary.percent}%",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(colours.accentArgb)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                TooltipIconButton(
                    onClick = onClose,
                    tooltip = "Close panel",
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Close panel",
                        tint = Color(colours.mutedArgb)
                    )
                }
            }
            if (summary.totalBytes > 0) {
                GradientProgress(summary.progress, colours, heightDp = 10)
                Text(
                    text = buildString {
                        append(Formatters.bytes(summary.transferredBytes))
                        append(" of ")
                        append(Formatters.bytes(summary.totalBytes))
                        if (summary.speedBytesPerSecond > 0) {
                            append(" · ")
                            append(Formatters.speed(summary.speedBytesPerSecond))
                        }
                        etaPlainWords(widgetEtaSeconds(summary))?.let {
                            append(" · ")
                            append(it)
                        }
                        summary.stageLabel?.let {
                            append(" · ")
                            append(it)
                        }
                    },
                    fontSize = 14.sp,
                    color = Color(colours.mutedArgb)
                )
            } else {
                Text(
                    headline.subtitle,
                    fontSize = 14.sp,
                    color = Color(colours.mutedArgb)
                )
            }
            CountChips(summary, colours)
            if (data.rows.isNotEmpty()) {
                HorizontalDivider(
                    color = Color(colours.mutedArgb).copy(alpha = 0.25f)
                )
                val totalRows = summary.activeCount + summary.pausedCount
                LazyColumn(
                    modifier = Modifier.heightIn(
                        max = minOf(
                            380f,
                            (contentHeightDp - 360f).coerceAtLeast(120f)
                        ).dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(data.rows, key = { it.id }) { task ->
                        PanelTaskRow(task, colours, actions)
                    }
                }
                if (totalRows > data.rows.size) {
                    Text(
                        "+${totalRows - data.rows.size} more in Transfers",
                        fontSize = 13.sp,
                        color = Color(colours.mutedArgb)
                    )
                }
            }
            HorizontalDivider(
                color = Color(colours.mutedArgb).copy(alpha = 0.25f)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (summary.activeCount > 0) {
                    PillAction("Pause all", colours, filled = false) {
                        actions.pauseAll()
                    }
                }
                if (summary.pausedCount > 0) {
                    PillAction("Resume all", colours, filled = false) {
                        actions.resumeAll()
                    }
                }
                if (summary.failedCount > 0) {
                    PillAction(
                        "Retry ${summary.failedCount} failed",
                        colours, filled = false
                    ) { actions.retryFailed() }
                }
                if (summary.completedCount > 0 && summary.activeCount == 0) {
                    PillAction("Clear done", colours, filled = false) {
                        actions.clearDone()
                    }
                }
                if (summary.activeCount > 0 || summary.pausedCount > 0) {
                    PillAction("Cancel all", colours, filled = false) {
                        actions.cancelAll()
                    }
                }
                PillAction("Hide", colours, filled = false) { onHide() }
                PillAction("Open Transfers", colours, filled = true) {
                    onOpenTransfers()
                }
            }
        }
    }
}

/** Separated pill button below the panel divider. */
@Composable
private fun PillAction(
    label: String,
    colours: WidgetFaceColours,
    filled: Boolean,
    onClick: () -> Unit
) {
    val accent = Color(colours.accentArgb)
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (filled) accent else Color.Transparent,
        contentColor = if (filled) {
            if (accent.luminance() > 0.45f) Color(0xFF14202E) else Color.White
        } else {
            Color(colours.textArgb)
        },
        modifier = Modifier
            .then(
                if (filled) {
                    Modifier
                } else {
                    Modifier.border(
                        1.dp,
                        Color(colours.mutedArgb).copy(alpha = 0.45f),
                        RoundedCornerShape(999.dp)
                    )
                }
            )
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Text(
            label,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
        )
    }
}

/** One roomy panel row: words first, its own bar underneath. */
@Composable
private fun PanelTaskRow(
    task: TransferTask,
    colours: WidgetFaceColours,
    actions: WidgetActions
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(colours.accentArgb).copy(alpha = 0.14f))
        ) {
            Icon(
                if (task.type.isIncoming) {
                    Icons.Filled.ArrowDownward
                } else {
                    Icons.Filled.ArrowUpward
                },
                contentDescription = null,
                tint = Color(colours.accentArgb),
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                task.displayName,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(colours.textArgb),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when (task.state) {
                    TransferState.RUNNING -> {
                        val stage = transferStageLabel(listOf(task))
                        (if (stage != null) "$stage · " else "") +
                            "${(task.progress * 100).toInt()}% · " +
                            Formatters.bytes(task.transferredBytes) +
                            " of " + Formatters.bytes(task.sizeBytes) +
                            if (task.speedBytesPerSecond > 0) {
                                " · " +
                                    Formatters.speed(task.speedBytesPerSecond)
                            } else {
                                ""
                            }
                    }
                    TransferState.QUEUED ->
                        "Waiting · starts by itself · " +
                            Formatters.bytes(task.sizeBytes)
                    TransferState.PAUSED ->
                        "Paused · ${(task.progress * 100).toInt()}%"
                    else -> task.state.name.lowercase()
                        .replaceFirstChar { it.uppercase() }
                },
                fontSize = 13.sp,
                color = Color(colours.mutedArgb)
            )
            if (task.sizeBytes > 0) {
                GradientProgress(task.progress, colours, heightDp = 6)
            }
        }
        Spacer(Modifier.width(6.dp))
        when (task.state) {
            TransferState.RUNNING -> TooltipIconButton(
                onClick = { actions.pauseOne(task.id) },
                tooltip = "Pause",
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Filled.Pause,
                    contentDescription = "Pause",
                    tint = Color(colours.textArgb)
                )
            }
            TransferState.PAUSED -> TooltipIconButton(
                onClick = { actions.resumeOne(task.id) },
                tooltip = "Resume",
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "Resume",
                    tint = Color(colours.textArgb)
                )
            }
            else -> Unit
        }
        TooltipIconButton(
            onClick = { actions.cancelOne(task.id) },
            tooltip = "Cancel",
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Cancel",
                tint = Color(colours.mutedArgb)
            )
        }
    }
}
