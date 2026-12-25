package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * The transfer-widget family on PC, 2.1.16 redo (parity with
 * Android vc263). One coordinator owns all three widgets
 * (Clean Card, Capsule, Pranto Island): the safe rect is the
 * desktop content window the host hands us (sidebar, tab strip
 * and status bar are outside its territory by construction),
 * clamped on every resize; collision arbitration so faces,
 * tabs and the panel never rest on each other; a single open
 * panel; the host gate already keeps widgets out of viewers,
 * mini-player and fullscreen. Idle is a quiet minimal form
 * (never the big "Nothing moving" card, never fully gone);
 * paused/failed stay findable; the chosen colour paints the
 * face; the morph is one opaque shape — background alpha is 1
 * at every frame, words only after the shape settles, no text
 * scale or crossfade, interruptible spring. Hide is a separate
 * 48dp target inside the widget bounds; the corner tab carries
 * status identity and unhide also lives in Settings and in
 * re-enabling. Hiding never pauses a transfer. Facts/counts
 * pipeline, panel contents, colour model and persistence
 * encodings are the shipped ones, kept.
 */
/**
 * Widget session state that must survive suppression (guardian
 * HOLD 2026-12-25). The overlay host does not compose the
 * widget faces while a viewer/route/split-pane suppression
 * holds, so anything remembered inside the family — the batch
 * session honesty baseline, announce/done deadlines, the open
 * panel — used to reset on every viewer visit: done counts
 * fell back to the all-time baseline, a batch finishing inside
 * a viewer never flashed All done, and an open panel closed.
 * This holder lives ABOVE the host; a non-visual observer
 * keeps it fed while suppressed, and the faces only paint.
 */
class TransferWidgetSessionState {
    val honesty = TransferSessionHonesty()

    var data by mutableStateOf<TransferWidgetData?>(null)
        private set
    var announceUntilMs by mutableLongStateOf(0L)
        private set
    var doneUntilMs by mutableLongStateOf(0L)
        private set
    var panelOpenKinds by mutableStateOf<Set<TransferWidgetKind>>(
        emptySet()
    )
        private set
    var hoverOpenedKinds by mutableStateOf<Set<TransferWidgetKind>>(
        emptySet()
    )
        private set

    private var previousActive = 0
    private var pendingAnnounce = false
    private var pendingDone = false

    fun setPanelOpen(kind: TransferWidgetKind, open: Boolean) {
        panelOpenKinds = if (open) {
            panelOpenKinds + kind
        } else {
            panelOpenKinds - kind
        }
    }

    fun setHoverOpened(kind: TransferWidgetKind, opened: Boolean) {
        hoverOpenedKinds = if (opened) {
            hoverOpenedKinds + kind
        } else {
            hoverOpenedKinds - kind
        }
    }

    /**
     * One observed summary, suppressed or not. Transitions
     * while suppressed become pending and flash on return
     * instead of expiring unseen inside a viewer; the latest
     * transition wins (finished-then-restarted announces,
     * started-then-finished says All done).
     */
    fun observe(
        next: TransferWidgetData,
        suppressed: Boolean,
        nowMs: Long
    ) {
        data = next
        val summary = next.summary
        if (!suppressed) {
            if (pendingAnnounce && summary.activeCount > 0) {
                announceUntilMs = nowMs + ANNOUNCE_MS
            }
            if (pendingDone && summary.activeCount == 0 &&
                summary.completedCount > 0
            ) {
                doneUntilMs = nowMs + DONE_MS
            }
            pendingAnnounce = false
            pendingDone = false
        }
        if (activityStarted(previousActive, summary.activeCount)) {
            if (suppressed) {
                pendingAnnounce = true
                pendingDone = false
            } else {
                announceUntilMs = nowMs + ANNOUNCE_MS
            }
        }
        if (activityFinished(
                previousActive, summary.activeCount,
                summary.completedCount
            )
        ) {
            if (suppressed) {
                pendingDone = true
                pendingAnnounce = false
            } else {
                doneUntilMs = nowMs + DONE_MS
            }
        }
        previousActive = summary.activeCount
    }

    private companion object {
        const val ANNOUNCE_MS = 2_600L
        const val DONE_MS = 3_200L
    }
}

@Composable
internal fun rememberTransferWidgetSession():
    TransferWidgetSessionState = remember {
    TransferWidgetSessionState()
}

/**
 * Non-visual session observer: collects the one snapshot and
 * feeds the session holder whether or not the faces are
 * suppressed. It paints nothing, takes no input and exposes
 * no semantics, so composing it above the overlay host never
 * puts a widget over a viewer — it only keeps the session
 * truth (baseline, deadlines, panel) alive across suppression.
 */
@Composable
internal fun TransferWidgetSessionObserver(
    session: TransferWidgetSessionState,
    suppressed: Boolean,
    transferRepository: TransferRepository = koinInject()
) {
    val data = rememberTransferWidgetData(
        transferRepository, session.honesty,
        initialData = session.data
    )
    LaunchedEffect(data, suppressed) {
        session.observe(
            data, suppressed, System.currentTimeMillis()
        )
    }
}

@Composable
fun TransferWidgetFamily(
    prefs: UserPreferences,
    onPrefsChange: ((UserPreferences) -> UserPreferences) -> Unit,
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier,
    transferRepository: TransferRepository = koinInject(),
    /** Session holder above the overlay host (survives
     *  suppression); null keeps a family-local session. */
    session: TransferWidgetSessionState? = null
) {
    val ownSession = remember {
        if (session == null) TransferWidgetSessionState() else null
    }
    val effectiveSession = session ?: ownSession!!
    if (session == null) {
        TransferWidgetSessionObserver(
            effectiveSession, suppressed = false, transferRepository
        )
    }
    val data = effectiveSession.data ?: TransferWidgetData(
        TransferStripSummary(0, 0, 0, 0, 0, 0, 0),
        emptyList()
    )
    val summary = data.summary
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
    if (enabled.isEmpty()) return
    val legacyColour = legacyWidgetColourSpec(
        prefs.transferWidgetColor, prefs.transferWidgetCustomColorArgb
    )
    val appDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val facts = summary.toWidgetFacts()
    val actions = rememberWidgetActions(data, transferRepository)
    val placements = TransferWidgetKind.entries.associateWith { kind ->
        widgetPlacementFor(
            prefs.transferWidgetPlacements, kind,
            legacyAnchor = legacyAnchor,
            legacyHidden = prefs.transferWidgetHidden,
            legacyKind = legacyKind
        )
    }
    fun savePlacement(kind: TransferWidgetKind, next: WidgetPlacement) {
        onPrefsChange { current ->
            // Seed the legacy widget's placement before clearing
            // its hidden flag, so persisting one widget never
            // un-hides another hidden pre-family.
            var encoded = current.transferWidgetPlacements
            if (kind != legacyKind &&
                legacyKind !in decodeWidgetPlacements(encoded)
            ) {
                encoded = withWidgetPlacement(
                    encoded, legacyKind,
                    WidgetPlacement(
                        legacyAnchor.first, legacyAnchor.second,
                        prefs.transferWidgetHidden
                    )
                )
            }
            current.copy(
                transferWidgetPlacements = withWidgetPlacement(
                    encoded, kind, next
                ),
                transferWidgetHidden = false
            )
        }
    }

    // Panel/hover/announce/done live in the session holder
    // above the overlay host: suppression disposes the faces,
    // never this state. One open panel (coordinator rule):
    // opening a kind closes any other in the session set.
    val openPanel = effectiveSession.panelOpenKinds.firstOrNull()
    fun setOpenPanel(kind: TransferWidgetKind?) {
        for (other in TransferWidgetKind.entries) {
            effectiveSession.setPanelOpen(other, other == kind)
        }
    }
    val openedByHover = effectiveSession.hoverOpenedKinds.isNotEmpty()
    fun setOpenedByHover(kind: TransferWidgetKind, opened: Boolean) {
        effectiveSession.setHoverOpened(kind, opened)
    }
    val announceUntil = effectiveSession.announceUntilMs
    val doneUntil = effectiveSession.doneUntilMs
    var clockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(announceUntil, doneUntil) {
        while (System.currentTimeMillis() < maxOf(announceUntil, doneUntil)) {
            delay(200L)
            clockMs = System.currentTimeMillis()
        }
        clockMs = System.currentTimeMillis()
    }
    val doneTransient = clockMs < doneUntil && facts.doneCount > 0
    val announcing = clockMs < announceUntil && facts.activeCount > 0
    fun formFor(kind: TransferWidgetKind): WidgetForm = widgetFormFor(
        active = facts.activeCount + summary.enqueueingCount,
        paused = facts.pausedCount,
        failed = facts.failedCount,
        done = facts.doneCount,
        panelOpen = openPanel == kind,
        hidden = placements.getValue(kind).hidden,
        doneTransient = doneTransient
    )
    val forms = enabled.associateWith { formFor(it) }
    LaunchedEffect(forms) { WidgetChromePresence.publishForms(forms) }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .zIndex(10f)
    ) {
        // Safe rect: content window minus shell chrome. The top
        // bar/title zone is reserved (guardian: Island covered the
        // Files title when this was the whole window); resize
        // re-clamps every widget inside before the next frame.
        val safe = widgetSafeRect(
            windowWidthDp = maxWidth.value,
            windowHeightDp = maxHeight.value,
            insetLeftDp = 0f, insetTopDp = 0f,
            insetRightDp = 0f, insetBottomDp = 0f,
            chromeTopDp = PC_WIDGET_TOP_CHROME_DP
        )
        val measuredFace = remember {
            mutableStateMapOf<TransferWidgetKind, Pair<Float, Float>>()
        }
        val measuredPanel = remember {
            mutableStateMapOf<TransferWidgetKind, Pair<Float, Float>>()
        }
        fun sizeFor(kind: TransferWidgetKind, form: WidgetForm): Pair<Float, Float> {
            val width = widgetFaceWidthDp(kind, form, safe.width)
            val estimatedHeight = when (form) {
                WidgetForm.PANEL -> minOf(460f, safe.height - 24f)
                WidgetForm.HIDDEN -> 52f
                WidgetForm.IDLE_MINIMAL -> 56f
                WidgetForm.ACTIVE -> when (kind) {
                    TransferWidgetKind.CLEAN_CARD -> 112f
                    TransferWidgetKind.CAPSULE -> 80f
                    TransferWidgetKind.ISLAND -> 76f
                }
                else -> 68f
            }
            val known = if (form == WidgetForm.PANEL) {
                measuredPanel[kind]
            } else {
                measuredFace[kind]
            }
            return if (known != null) {
                width to known.second.coerceIn(48f, safe.height)
            } else {
                width to estimatedHeight
            }
        }
        val requested = enabled.associateWith { kind ->
            val form = forms.getValue(kind)
            val (width, height) = sizeFor(kind, form)
            val placement = placements.getValue(kind)
            if (form == WidgetForm.HIDDEN) {
                // 2.1.18 hide corner: the tab tucks into the
                // nearest corner, not the resting anchor.
                hiddenCornerRect(
                    placement.centreX, placement.centreY,
                    width, height, safe
                )
            } else {
                val anchor = widgetAnchorFor(
                    kind, placement.centreX, placement.centreY
                )
                val (x, y) = widgetTopLeftForAnchor(
                    kind, anchor, width, height, safe
                )
                WidgetRectDp(x, y, x + width, y + height)
            }
        }
        val priority = buildList {
            openPanel?.let { add(it) }
            add(TransferWidgetKind.ISLAND)
            add(TransferWidgetKind.CAPSULE)
            add(TransferWidgetKind.CLEAN_CARD)
        }.distinct()
        val placed = arbitrateWidgetRects(
            requested = requested,
            safe = safe,
            obstacles = emptyList(),
            priority = priority
        )
        for (kind in TransferWidgetKind.entries) {
            if (kind !in enabled) continue
            key(kind) {
                val spec = widgetColourFor(
                    prefs.transferWidgetColours, kind,
                    legacyColour, legacyKind
                )
                val placement = placements.getValue(kind)
                WidgetSurface(
                    kind = kind,
                    data = data,
                    facts = facts,
                    colours = remember(spec, appDark) {
                        widgetFaceColours(spec, appDark)
                    },
                    form = forms.getValue(kind),
                    announcing = announcing &&
                        kind == TransferWidgetKind.ISLAND,
                    rect = placed.getValue(kind),
                    safe = safe,
                    panelOpen = openPanel == kind,
                    actions = actions,
                    onHoverChange = if (
                        kind == TransferWidgetKind.ISLAND
                    ) {
                        { hovering ->
                            if (hovering && openPanel == null) {
                                setOpenedByHover(kind, true)
                                setOpenPanel(kind)
                            } else if (!hovering && openedByHover &&
                                openPanel == kind
                            ) {
                                setOpenedByHover(kind, false)
                                setOpenPanel(null)
                            }
                        }
                    } else {
                        null
                    },
                    onMeasured = { widthDp, heightDp ->
                        val next = widthDp to heightDp
                        val target = if (openPanel == kind) {
                            measuredPanel
                        } else {
                            measuredFace
                        }
                        if (target[kind] != next) target[kind] = next
                    },
                    onTogglePanel = {
                        setOpenedByHover(kind, false)
                        setOpenPanel(toggleWidgetPanel(openPanel, kind))
                    },
                    onClosePanel = {
                        if (openPanel == kind) setOpenPanel(null)
                    },
                    onHide = {
                        if (openPanel == kind) setOpenPanel(null)
                        savePlacement(kind, placement.copy(hidden = true))
                    },
                    onShow = {
                        savePlacement(kind, placement.copy(hidden = false))
                    },
                    onPersistCentre = { centreX, centreY ->
                        savePlacement(
                            kind,
                            WidgetPlacement(
                                centreX, centreY,
                                hidden = placement.hidden
                            )
                        )
                    },
                    arbitrate = { candidate ->
                        val siblings = placed.filterKeys { it != kind }
                            .values.toList()
                        arbitrateWidgetRects(
                            requested = mapOf(kind to candidate),
                            safe = safe,
                            obstacles = siblings,
                            priority = listOf(kind)
                        ).getValue(kind)
                    },
                    onOpenTransfers = {
                        setOpenPanel(null)
                        onOpenTransfers()
                    }
                )
            }
        }
    }
}

/** The plain facts every widget face renders (PC mapping). */
private data class WidgetSummaryFacts(
    val activeCount: Int = 0,
    val runningCount: Int = 0,
    val queuedCount: Int = 0,
    val pausedCount: Int = 0,
    val failedCount: Int = 0,
    val doneCount: Int = 0,
    val uploadingRunning: Int = 0,
    val downloadingRunning: Int = 0,
    /** Bytes actually moving, by direction (active truth). */
    val movingUploading: Int = 0,
    val movingDownloading: Int = 0,
    val movingCount: Int = 0,
    val preparingCount: Int = 0,
    val stalledCount: Int = 0,
    val percentValue: Int = 0,
    val progress: Float = 0f,
    val hasProgress: Boolean = false,
    val transferredBytes: Long = 0,
    val totalBytes: Long = 0,
    val speedBytesPerSecond: Long = 0,
    val uploadSpeedBytesPerSecond: Long = 0,
    val downloadSpeedBytesPerSecond: Long = 0,
    val stageLabel: String? = null
) {
    val percent: Int get() = percentValue
    val anyCancellable: Boolean
        get() = activeCount > 0 || pausedCount > 0
}

/** Summary -> the face facts every widget renders (PC mapping). */
private fun TransferStripSummary.toWidgetFacts(): WidgetSummaryFacts =
    WidgetSummaryFacts(
        activeCount = activeCount,
        runningCount = runningCount,
        queuedCount = queuedCount,
        pausedCount = pausedCount,
        failedCount = failedCount,
        doneCount = completedCount,
        uploadingRunning = uploadingCount,
        downloadingRunning = downloadingCount,
        movingUploading = movingUploadingCount,
        movingDownloading = movingDownloadingCount,
        movingCount = movingCount,
        preparingCount = preparingCount + enqueueingCount,
        stalledCount = stalledCount,
        percentValue = percent,
        progress = progress,
        hasProgress = totalBytes > 0,
        transferredBytes = transferredBytes,
        totalBytes = totalBytes,
        speedBytesPerSecond = speedBytesPerSecond,
        uploadSpeedBytesPerSecond = uploadSpeedBytesPerSecond,
        downloadSpeedBytesPerSecond = downloadSpeedBytesPerSecond,
        stageLabel = stageLabel
    )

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
 * One widget surface: opaque morphing shape, drag/snap, hide
 * inside bounds, corner tab when hidden. The coordinator owns
 * where it rests; this owns how it moves and reads.
 */
@Composable
private fun WidgetSurface(
    kind: TransferWidgetKind,
    data: TransferWidgetData,
    facts: WidgetSummaryFacts,
    colours: WidgetFaceColours,
    form: WidgetForm,
    announcing: Boolean,
    rect: WidgetRectDp,
    safe: WidgetRectDp,
    panelOpen: Boolean,
    actions: WidgetActions,
    onHoverChange: ((Boolean) -> Unit)? = null,
    onMeasured: (Float, Float) -> Unit,
    onTogglePanel: () -> Unit,
    onClosePanel: () -> Unit,
    onHide: () -> Unit,
    onShow: () -> Unit,
    onPersistCentre: (Float, Float) -> Unit,
    arbitrate: (WidgetRectDp) -> WidgetRectDp,
    onOpenTransfers: () -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val morph = remember(kind) { Animatable(if (panelOpen) 1f else 0f) }
    LaunchedEffect(panelOpen) {
        val target = if (panelOpen) 1f else 0f
        // Interruptible spring: a tap mid-morph reverses with
        // velocity continuity, never a jump cut.
        morph.animateTo(
            target,
            spring(dampingRatio = 0.85f, stiffness = 500f)
        )
    }
    val progress = morph.value.coerceIn(0f, 1f)

    var dragOffset by remember(kind) {
        mutableStateOf<Pair<Float, Float>?>(null)
    }
    var settleJob by remember(kind) {
        mutableStateOf<kotlinx.coroutines.Job?>(null)
    }
    var measuredWidthDp by remember(kind) { mutableFloatStateOf(rect.width) }
    var measuredHeightDp by remember(kind) { mutableFloatStateOf(rect.height) }
    val currentRect by rememberUpdatedState(rect)
    val currentSafe by rememberUpdatedState(safe)
    val currentArbitrate by rememberUpdatedState(arbitrate)
    val currentPersist by rememberUpdatedState(onPersistCentre)

    fun settleDrag(fromX: Float, fromY: Float) {
        val width = measuredWidthDp
        val height = measuredHeightDp
        val snapped = snapWidgetToZone(
            kind, fromX, fromY, width, height, currentSafe
        )
        val candidate = WidgetRectDp(
            snapped.first, snapped.second,
            snapped.first + width, snapped.second + height
        )
        val placedRect = currentArbitrate(candidate)
        settleJob?.cancel()
        settleJob = scope.launch {
            // One driver for both axes: two springs writing the
            // same offset raced and the face jumped/ghosted.
            val anim = Animatable(0f)
            anim.animateTo(
                1f, spring(dampingRatio = 0.9f, stiffness = 700f)
            ) {
                dragOffset = (fromX + (placedRect.left - fromX) * value) to
                    (fromY + (placedRect.top - fromY) * value)
            }
            val centre = widgetCentreFractions(
                placedRect.left, placedRect.top,
                placedRect.width, placedRect.height, currentSafe
            )
            currentPersist(centre.first, centre.second)
            dragOffset = null
        }
    }

    // Resting top-left interpolates face rect -> panel rect with
    // the morph, clamped so the measured shape never leaves the
    // safe rect mid-flight. No per-frame re-centring drift: the
    // anchor edge the coordinator chose stays the anchor.
    val liveX = dragOffset?.first ?: rect.left
    val liveY = dragOffset?.second ?: rect.top
    val clamped = clampWidgetTopLeft(
        liveX, liveY, measuredWidthDp, measuredHeightDp, safe, margin = 0f
    )
    val description = widgetContentDescription(
        kind = kind,
        form = form,
        active = facts.movingCount,
        paused = facts.pausedCount,
        failed = facts.failedCount,
        percent = facts.percent,
        hasProgress = facts.hasProgress,
        waiting = facts.queuedCount,
        preparing = facts.preparingCount,
        stalled = facts.stalledCount,
        done = facts.doneCount
    )
    val hideLabel = "Hide"
    val customActions = buildList {
        if (form == WidgetForm.HIDDEN) {
            add(CustomAccessibilityAction("Show ${widgetKindDisplayName(kind)}") {
                onShow(); true
            })
        } else {
            add(
                CustomAccessibilityAction(
                    if (panelOpen) "Close panel" else "Open panel"
                ) { onTogglePanel(); true }
            )
            add(CustomAccessibilityAction(hideLabel) { onHide(); true })
            when {
                facts.activeCount > 0 -> add(
                    CustomAccessibilityAction("Pause all") {
                        actions.pauseAll(); true
                    }
                )
                facts.pausedCount > 0 -> add(
                    CustomAccessibilityAction("Resume all") {
                        actions.resumeAll(); true
                    }
                )
                facts.failedCount > 0 -> add(
                    CustomAccessibilityAction("Retry failed") {
                        actions.retryFailed(); true
                    }
                )
            }
            add(CustomAccessibilityAction("Move to start of its zone") {
                val anchor = widgetAnchorFor(kind, 0f, 0f)
                val (x, y) = widgetTopLeftForAnchor(
                    kind, anchor, measuredWidthDp, measuredHeightDp, safe
                )
                settleDrag(x, y); true
            })
            add(CustomAccessibilityAction("Move to end of its zone") {
                val anchor = widgetAnchorFor(kind, 1f, 1f)
                val (x, y) = widgetTopLeftForAnchor(
                    kind, anchor, measuredWidthDp, measuredHeightDp, safe
                )
                settleDrag(x, y); true
            })
            add(CustomAccessibilityAction("Cancel all transfers") {
                actions.cancelAll(); true
            })
            add(CustomAccessibilityAction("Open Transfers") {
                onOpenTransfers(); true
            })
        }
    }

    val cornerRadius = when {
        form == WidgetForm.PANEL -> 26.dp
        kind == TransferWidgetKind.CLEAN_CARD -> 24.dp
        else -> 999.dp
    }
    val hoverSource = remember(kind) { MutableInteractionSource() }
    val hovering by hoverSource.collectIsHoveredAsState()
    LaunchedEffect(hovering) { onHoverChange?.invoke(hovering) }
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = Color(colours.faceArgb),
        contentColor = Color(colours.textArgb),
        shadowElevation = 10.dp,
        modifier = Modifier
            .hoverable(hoverSource)
            .offset {
                IntOffset(
                    with(density) { clamped.first.dp.roundToPx() },
                    with(density) { clamped.second.dp.roundToPx() }
                )
            }
            .onSizeChanged { size ->
                measuredWidthDp = with(density) { size.width.toDp().value }
                measuredHeightDp = with(density) { size.height.toDp().value }
                onMeasured(measuredWidthDp, measuredHeightDp)
            }
            .pointerInput(kind) {
                if (panelOpen) return@pointerInput
                val slopPx = with(density) { 12.dp.toPx() }
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type != PointerEventType.Press) continue
                        if (!event.buttons.isPrimaryPressed) continue
                        val down = event.changes.firstOrNull() ?: continue
                        settleJob?.cancel()
                        val grabX = down.position.x
                        val grabY = down.position.y
                        val startX = dragOffset?.first ?: currentRect.left
                        val startY = dragOffset?.second ?: currentRect.top
                        var liveOffsetX = startX
                        var liveOffsetY = startY
                        val tracker = WidgetDragTracker(grabX, grabY, slopPx)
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
                                change.consume()
                                // Pointer positions are local to the
                                // moving surface; rebuild the screen
                                // position so tracking stays 1:1.
                                val nextX = dragOffsetFromLocal(
                                    start = startX,
                                    grabLocal = with(density) {
                                        grabX.toDp().value
                                    },
                                    currentLocal = with(density) {
                                        change.position.x.toDp().value
                                    },
                                    currentTranslation = liveOffsetX,
                                    min = currentSafe.left,
                                    max = currentSafe.right - measuredWidthDp
                                )
                                val nextY = dragOffsetFromLocal(
                                    start = startY,
                                    grabLocal = with(density) {
                                        grabY.toDp().value
                                    },
                                    currentLocal = with(density) {
                                        change.position.y.toDp().value
                                    },
                                    currentTranslation = liveOffsetY,
                                    min = currentSafe.top,
                                    max = currentSafe.bottom - measuredHeightDp
                                )
                                val next = clampWidgetTopLeft(
                                    nextX, nextY,
                                    measuredWidthDp, measuredHeightDp,
                                    currentSafe, margin = 0f
                                )
                                liveOffsetX = next.first
                                liveOffsetY = next.second
                                dragOffset = liveOffsetX to liveOffsetY
                            }
                        }
                        when (tracker.finish(cancelled = !released)) {
                            WidgetDragOutcome.PERSIST ->
                                settleDrag(liveOffsetX, liveOffsetY)
                            else -> dragOffset = null
                        }
                    }
                }
            }
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick {
                    if (form == WidgetForm.HIDDEN) onShow() else onTogglePanel()
                    true
                }
                this.customActions = customActions
            }
    ) {
        // Painted face gradient, opaque at every frame. Alpha is
        // applied to words only, sequenced by the morph.
        Box(
            Modifier.background(
                Brush.horizontalGradient(
                    listOf(
                        Color(colours.faceArgb),
                        Color(colours.faceFadeArgb)
                    )
                )
            )
        ) {
            when {
                form == WidgetForm.HIDDEN -> CornerTabContent(
                    kind = kind,
                    facts = facts,
                    colours = colours,
                    safeWidthDp = safe.width,
                    onReturn = onShow
                )
                panelOpen -> Box(
                    Modifier.graphicsLayer {
                        alpha = widgetMorphWordsAlpha(progress)
                    }.pointerInput(progress < 0.99f) {
                        // Bug hunt: invisible morph words must not
                        // swallow taps meant for what is under them.
                        if (progress < 0.99f) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent().changes
                                        .forEach { it.consume() }
                                }
                            }
                        }
                    }
                ) {
                    SpaciousPanel(
                        data = data, facts = facts,
                        colours = colours,
                        safe = safe,
                        actions = actions,
                        onHeaderDrag = { dxPx, dyPx ->
                            val current = dragOffset
                                ?: (currentRect.left to currentRect.top)
                            val next = clampWidgetTopLeft(
                                current.first + with(density) {
                                    dxPx.toDp().value
                                },
                                current.second + with(density) {
                                    dyPx.toDp().value
                                },
                                measuredWidthDp, measuredHeightDp,
                                currentSafe, margin = 0f
                            )
                            dragOffset = next
                        },
                        onHeaderDragEnd = {
                            val end = dragOffset
                            if (end != null) {
                                settleDrag(end.first, end.second)
                            }
                        },
                        onHeaderDragCancel = { dragOffset = null },
                        onClose = onClosePanel,
                        onHide = onHide,
                        onOpenTransfers = onOpenTransfers
                    )
                }
                else -> Box(
                    Modifier.graphicsLayer {
                        alpha = widgetMorphFaceWordsAlpha(progress)
                    }
                ) {
                    WidgetFace(
                        showHide = hovering || form != WidgetForm.IDLE_MINIMAL,
                        kind = kind,
                        form = form,
                        facts = facts,
                        colours = colours,
                        safeWidthDp = safe.width,
                        announcing = announcing,
                        actions = actions,
                        onTap = onTogglePanel,
                        onHide = onHide
                    )
                }
            }
        }
    }
}

/** Separate hide button inside the bounds: 48dp target, attached. */
@Composable
private fun HideButton(
    colours: WidgetFaceColours,
    onHide: () -> Unit,
    visible: Boolean = true
) {
    if (!visible) {
        // Quiet idle: keep the 48dp slot so hover never shifts
        // layout, paint nothing, take no clicks.
        Box(Modifier.size(48.dp))
        return
    }
    val description = "Hide"
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clickable(role = Role.Button, onClick = onHide)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(colours.faceArgb))
                .border(
                    1.dp,
                    Color(colours.mutedArgb).copy(alpha = 0.55f),
                    CircleShape
                )
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = description,
                tint = Color(colours.textArgb),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Hidden state: corner tab with status identity (direction,
 * count, percent / paused / failed), one tap returns, drag
 * moves it along its zone. Hiding never touches transfers.
 */
@Composable
private fun CornerTabContent(
    kind: TransferWidgetKind,
    facts: WidgetSummaryFacts,
    colours: WidgetFaceColours,
    safeWidthDp: Float,
    onReturn: () -> Unit
) {
    val label = widgetTabLabel(
        kind = kind,
        active = facts.activeCount,
        paused = facts.pausedCount,
        failed = facts.failedCount,
        done = facts.doneCount,
        percent = facts.percent,
        hasProgress = facts.hasProgress,
        uploading = facts.uploadingRunning > 0,
        downloading = facts.downloadingRunning > 0
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .width(widgetFaceWidthDp(kind, WidgetForm.HIDDEN, safeWidthDp).dp)
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onReturn)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Box(
            Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(colours.accentGraphicArgb),
                            Color(colours.fadeGraphicArgb)
                        )
                    )
                )
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(colours.textArgb),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
                            Color(colours.accentGraphicArgb),
                            Color(colours.fadeGraphicArgb)
                        )
                    )
                )
        )
    }
}

/** Direction icon chip in the widget's accent (gradient if fade). */
@Composable
private fun DirectionChip(
    facts: WidgetSummaryFacts,
    colours: WidgetFaceColours,
    sizeDp: Int = 42
) {
    val icon = when {
        facts.movingDownloading > 0 && facts.movingUploading == 0 ->
            Icons.Filled.ArrowDownward
        facts.doneCount > 0 && facts.activeCount == 0 ->
            Icons.Filled.Check
        facts.movingUploading > 0 && facts.movingDownloading > 0 ->
            Icons.Filled.SwapVert
        facts.failedCount > 0 && facts.activeCount == 0 ->
            Icons.Filled.Refresh
        facts.pausedCount > 0 && facts.activeCount == 0 ->
            Icons.Filled.Pause
        facts.activeCount == 0 -> Icons.Filled.SwapVert
        else -> Icons.Filled.ArrowUpward
    }
    val accent = Color(colours.accentArgb)
    val onAccent = Color(colours.onAccentArgb)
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
            .background(
                (if (colours.onAccentArgb == 0xFFFFFFFF.toInt()) {
                    Color.Black
                } else {
                    Color.White
                }).copy(alpha = colours.accentScrimAlpha)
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

/** Pause / play / retry: one tap, 48dp, only what applies. */
@Composable
private fun PrimaryControl(
    facts: WidgetSummaryFacts,
    colours: WidgetFaceColours,
    actions: WidgetActions
) {
    when {
        facts.activeCount > 0 -> IconButton(
            onClick = actions.pauseAll,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                Icons.Filled.Pause,
                contentDescription = "Pause",
                tint = Color(colours.textArgb)
            )
        }
        facts.pausedCount > 0 -> IconButton(
            onClick = actions.resumeAll,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = "Resume",
                tint = Color(colours.textArgb)
            )
        }
        facts.failedCount > 0 -> IconButton(
            onClick = actions.retryFailed,
            modifier = Modifier.size(48.dp)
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

private fun headlineFor(facts: WidgetSummaryFacts): WidgetHeadline {
    val percent = "${facts.percent}%"
    fun moving(): String = listOfNotNull(
        percent.takeIf { facts.hasProgress },
        if (facts.speedBytesPerSecond > 0) {
            Formatters.speed(facts.speedBytesPerSecond)
        } else {
            null
        }
    ).joinToString(" · ").ifEmpty { "Starting…" }
    return when {
        facts.movingUploading > 0 && facts.movingDownloading > 0 ->
            WidgetHeadline("Upload + Download", moving())
        facts.movingUploading > 0 -> WidgetHeadline("Uploading", moving())
        facts.movingDownloading > 0 ->
            WidgetHeadline("Downloading", moving())
        facts.stageLabel != null && facts.runningCount > 0 &&
            facts.movingCount == 0 ->
            WidgetHeadline(facts.stageLabel, "Starts again by itself")
        facts.stalledCount > 0 -> WidgetHeadline(
            "No recent progress",
            "${facts.stalledCount} stalled · ${facts.percent}%"
        )
        facts.queuedCount > 0 -> WidgetHeadline(
            "Waiting to start",
            "${facts.queuedCount} waiting · starts by itself"
        )
        facts.pausedCount > 0 -> WidgetHeadline(
            "Paused",
            "Tap play to continue"
        )
        facts.failedCount > 0 -> WidgetHeadline(
            if (facts.failedCount == 1) {
                "1 file could not finish"
            } else {
                "${facts.failedCount} files could not finish"
            },
            "Tap Retry to try again"
        )
        facts.doneCount > 0 -> WidgetHeadline(
            "All done", "${facts.doneCount} done · nothing waiting"
        )
        else -> WidgetHeadline("Transfers", "Nothing moving right now")
    }
}

/** Count chips: labelled facts only, wrapping, never truncated. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CountChips(
    facts: WidgetSummaryFacts,
    colours: WidgetFaceColours
) {
    val chips = buildList {
        if (facts.movingCount > 0) add("${facts.movingCount} active")
        if (facts.preparingCount > 0) {
            add("${facts.preparingCount} preparing")
        }
        if (facts.stalledCount > 0) add("${facts.stalledCount} stalled")
        if (facts.queuedCount > 0) add("${facts.queuedCount} waiting")
        if (facts.pausedCount > 0) add("${facts.pausedCount} paused")
        if (facts.doneCount > 0) add("${facts.doneCount} done")
        if (facts.failedCount > 0) add("${facts.failedCount} failed")
    }
    if (chips.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (chip in chips) {
            val isDone = chip.endsWith(" done")
            val isFailed = chip.endsWith(" failed")
            val bg = when {
                isDone -> Color(colours.doneChipBackgroundArgb)
                isFailed -> Color(colours.failedChipBackgroundArgb)
                else -> Color(colours.accentArgb).copy(alpha = 0.14f)
            }
            val fg = when {
                isDone -> Color(colours.doneChipTextArgb)
                isFailed -> Color(colours.failedChipTextArgb)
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
 * The face for every form. Idle-minimal is small and quiet with
 * the colour visible; active shows ring/bar + honest percent +
 * counts on the face itself; paused/failed are minimal but
 * findable with their control. Hide rides inside the bounds.
 */
@Composable
private fun WidgetFace(
    showHide: Boolean = true,
    kind: TransferWidgetKind,
    form: WidgetForm,
    facts: WidgetSummaryFacts,
    colours: WidgetFaceColours,
    safeWidthDp: Float,
    announcing: Boolean,
    actions: WidgetActions,
    onTap: () -> Unit,
    onHide: () -> Unit
) {
    val headline = headlineFor(facts)
    val width = widgetFaceWidthDp(kind, form, safeWidthDp).dp
    Box(
        Modifier
            .width(width)
            .clickable(role = Role.Button, onClick = onTap)
    ) {
        when {
            form == WidgetForm.IDLE_MINIMAL &&
                kind == TransferWidgetKind.ISLAND -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(start = 2.dp, end = 2.dp)
            ) {
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(colours.accentGraphicArgb),
                                    Color(colours.fadeGraphicArgb)
                                )
                            )
                        )
                )
                Spacer(Modifier.weight(1f))
                HideButton(colours, onHide, visible = showHide)
            }

            form == WidgetForm.IDLE_MINIMAL -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(start = 12.dp, end = 2.dp)
            ) {
                DirectionChip(facts, colours, sizeDp = 36)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Transfers",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(colours.textArgb),
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                HideButton(colours, onHide, visible = showHide)
            }

            kind == TransferWidgetKind.CLEAN_CARD -> Column(
                modifier = Modifier.padding(
                    start = 16.dp, end = 6.dp, top = 8.dp, bottom = 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DirectionChip(facts, colours)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (form == WidgetForm.DONE) {
                                "All done"
                            } else {
                                headline.title
                            },
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(colours.textArgb),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            headline.subtitle,
                            fontSize = 14.sp,
                            color = Color(colours.mutedArgb),
                            maxLines = 2
                        )
                    }
                    PrimaryControl(facts, colours, actions)
                    HideButton(colours, onHide)
                }
                if (facts.hasProgress || facts.activeCount > 0) {
                    GradientProgress(facts.progress, colours)
                }
                CountChips(facts, colours)
            }

            kind == TransferWidgetKind.CAPSULE -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
            ) {
                ProgressRing(facts, colours)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (form == WidgetForm.DONE) {
                            "All done"
                        } else {
                            headline.title
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(colours.textArgb),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        headline.subtitle,
                        fontSize = 13.sp,
                        color = Color(colours.mutedArgb),
                        maxLines = 2
                    )
                }
                PrimaryControl(facts, colours, actions)
                HideButton(colours, onHide)
            }

            else -> Column(
                modifier = Modifier.padding(
                    start = 14.dp, end = 6.dp, top = 6.dp, bottom = 10.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DirectionChip(facts, colours, sizeDp = 38)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = when {
                                form == WidgetForm.DONE -> "All done"
                                announcing -> headline.title + " started"
                                else -> headline.title
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(colours.textArgb),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                form == WidgetForm.DONE ->
                                    "${facts.doneCount} done"
                                facts.uploadSpeedBytesPerSecond > 0 &&
                                    facts.downloadSpeedBytesPerSecond > 0 ->
                                    "Up " + Formatters.speed(
                                        facts.uploadSpeedBytesPerSecond
                                    ) + " · Down " + Formatters.speed(
                                        facts.downloadSpeedBytesPerSecond
                                    )
                                else -> headline.subtitle
                            },
                            fontSize = 13.sp,
                            color = Color(colours.mutedArgb),
                            maxLines = 2
                        )
                    }
                    if (facts.hasProgress && form != WidgetForm.DONE && !announcing) {
                        Text(
                            "${facts.percent}%",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(colours.accentTextArgb)
                        )
                    }
                    HideButton(colours, onHide)
                }
                if (form != WidgetForm.DONE &&
                    (facts.hasProgress || facts.activeCount > 0)
                ) {
                    GradientProgress(facts.progress, colours, heightDp = 6)
                }
            }
        }
    }
}

@Composable
private fun ProgressRing(
    facts: WidgetSummaryFacts,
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
            val sweep = 360f * facts.progress.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color(colours.accentGraphicArgb),
                            Color(colours.fadeGraphicArgb)
                        )
                    ),
                    startAngle = -90f, sweepAngle = sweep,
                    useCenter = false, style = stroke
                )
            }
        }
        Text(
            text = when {
                facts.hasProgress -> "${facts.percent}%"
                facts.failedCount > 0 && facts.activeCount == 0 ->
                    "${facts.failedCount}"
                facts.pausedCount > 0 -> "${facts.pausedCount}"
                else -> "0%"
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color(colours.textArgb),
            maxLines = 1
        )
        if (facts.failedCount > 0 && facts.activeCount > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFDC2626))
            ) {
                Text(
                    "${facts.failedCount}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * The one spacious panel inside all three widgets (contents kept
 * from vc261): roomy rows with a progress bar under each row's
 * words, counts as chips, bottom actions as separated pill
 * buttons that wrap. Panel bounds are clamped into the safe
 * rect by the coordinator before the morph starts; the header
 * is the drag handle while the panel is open.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpaciousPanel(
    data: TransferWidgetData,
    facts: WidgetSummaryFacts,
    colours: WidgetFaceColours,
    safe: WidgetRectDp,
    actions: WidgetActions,
    onHeaderDrag: (Float, Float) -> Unit,
    onHeaderDragEnd: () -> Unit,
    onHeaderDragCancel: () -> Unit,
    onClose: () -> Unit,
    onHide: () -> Unit,
    onOpenTransfers: () -> Unit
) {
    val headline = headlineFor(facts)
    Column(
        modifier = Modifier
            .width(widgetPanelWidthDp(safe.width).dp)
            .heightIn(max = (safe.height - 24f).coerceAtLeast(240f).dp)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = when {
                    facts.uploadingRunning > 0 &&
                        facts.downloadingRunning > 0 ->
                        "Uploads + Downloads"
                    facts.uploadingRunning > 0 -> "Uploads"
                    facts.downloadingRunning > 0 -> "Downloads"
                    else -> "Transfers"
                },
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(colours.textArgb),
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = onHeaderDragEnd,
                            onDragCancel = onHeaderDragCancel,
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onHeaderDrag(dragAmount.x, dragAmount.y)
                            }
                        )
                    }
            )
            if (facts.hasProgress) {
                Text(
                    "${facts.percent}%",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(colours.accentTextArgb)
                )
                Spacer(Modifier.width(6.dp))
            }
            TooltipIconButton(
                onClick = onClose,
                tooltip = "Close panel",
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Close panel",
                    tint = Color(colours.mutedArgb)
                )
            }
        }
        if (facts.hasProgress || facts.totalBytes > 0) {
            GradientProgress(facts.progress, colours, heightDp = 10)
            Text(
                text = buildString {
                    if (facts.totalBytes > 0) {
                        append(Formatters.bytes(facts.transferredBytes))
                        append(" of ")
                        append(Formatters.bytes(facts.totalBytes))
                    }
                    if (facts.speedBytesPerSecond > 0) {
                        if (isNotEmpty()) append(" · ")
                        append(Formatters.speed(facts.speedBytesPerSecond))
                    }
                    facts.stageLabel?.let {
                        if (isNotEmpty()) append(" · ")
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
        CountChips(facts, colours)
        val listed = data.rows
        if (listed.isNotEmpty()) {
            HorizontalDivider(
                color = Color(colours.mutedArgb).copy(alpha = 0.25f)
            )
            val totalRows = facts.activeCount + facts.pausedCount
            LazyColumn(
                modifier = Modifier.heightIn(
                    max = minOf(
                        380f,
                        (safe.height - 360f).coerceAtLeast(120f)
                    ).dp
                ),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(listed, key = { it.id }) { task ->
                    PanelTaskRow(task, colours, actions)
                }
            }
            val extra = totalRows - listed.size
            if (extra > 0) {
                Text(
                    text = "+$extra more in Transfers",
                    fontSize = 13.sp,
                    color = Color(colours.mutedArgb)
                )
            }
        } else if (facts.activeCount == 0 && facts.pausedCount == 0) {
            Text(
                text = "No active transfers",
                fontSize = 14.sp,
                color = Color(colours.mutedArgb)
            )
        }
        HorizontalDivider(
            color = Color(colours.mutedArgb).copy(alpha = 0.25f)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (facts.activeCount > 0) {
                PillAction("Pause all", colours, filled = false) {
                    actions.pauseAll()
                }
            }
            if (facts.pausedCount > 0) {
                PillAction("Resume all", colours, filled = false) {
                    actions.resumeAll()
                }
            }
            if (facts.failedCount > 0) {
                PillAction(
                    "Retry ${facts.failedCount} failed",
                    colours, filled = false
                ) { actions.retryFailed() }
            }
            if (facts.doneCount > 0 &&
                facts.activeCount == 0 && facts.pausedCount == 0
            ) {
                PillAction("Clear done", colours, filled = false) {
                    actions.clearDone()
                }
            }
            if (facts.anyCancellable) {
                PillAction("Cancel all", colours, filled = false) {
                    actions.cancelAll()
                }
            }
            PillAction("Hide", colours, filled = false) { onHide() }
            PillAction(
                "Open Transfers", colours, filled = true
            ) { onOpenTransfers() }
        }
    }
}

/** Separated pill button below the panel divider, 48dp tall. */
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
            Color(colours.onAccentArgb)
        } else {
            Color(colours.textArgb)
        },
        modifier = Modifier
            .heightIn(min = 48.dp)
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
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
            )
        }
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
                text = panelTaskSublabel(task),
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
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Filled.Pause,
                    contentDescription = "Pause",
                    tint = Color(colours.textArgb)
                )
            }
            // QUEUED rows get a real resume action too — resume(id)
            // kicks the worker for them, the recovery path when a
            // worker died with rows still queued.
            TransferState.PAUSED, TransferState.QUEUED -> TooltipIconButton(
                onClick = { actions.resumeOne(task.id) },
                tooltip = "Resume",
                modifier = Modifier.size(48.dp)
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
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Cancel",
                tint = Color(colours.mutedArgb)
            )
        }
    }
}

private fun panelTaskSublabel(task: TransferTask): String =
    when (task.state) {
        TransferState.RUNNING -> {
            val stage = transferStageLabel(listOf(task))
            buildString {
                if (stage != null) append("$stage · ")
                append("${(task.progress * 100).toInt()}% · ")
                append(Formatters.bytes(task.transferredBytes))
                append(" of ")
                append(Formatters.bytes(task.sizeBytes))
                if (task.speedBytesPerSecond > 0) {
                    append(" · ")
                    append(Formatters.speed(task.speedBytesPerSecond))
                }
            }
        }
        TransferState.QUEUED ->
            "Waiting · starts by itself · " +
                Formatters.bytes(task.sizeBytes)
        TransferState.PAUSED ->
            "Paused · ${(task.progress * 100).toInt()}%"
        else -> task.state.name.lowercase()
            .replaceFirstChar { it.uppercase() }
    }

private const val PC_WIDGET_TOP_CHROME_DP = 56f
