package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.TransferByteTotals
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferWidgetStyle
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.bubble_show
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The transfer widget: the phone's old stable pair (2.1.20;
 * 2.1.18 restored the PC's own old faces by mistake — the
 * large filled strip/bubble Pranto rejected on 2026-12-25).
 * Faces match the phone known-good (vc260/vc264): surface
 * face, accent ring/tick/icons/badge, slim 36dp strip, 68x36
 * Show pill. Circular
 * tick-mark/% bubble or bottom strip, one shared anchor,
 * drag anywhere and rest exactly where dropped (no snap),
 * tap/click opens the full Transfers screen directly, hide
 * collapses to a draggable Show pill and stays hidden until
 * Show is clicked. Never inside a player/viewer (host gate).
 * Dragging is live through graphicsLayer with the position
 * persisted exactly once on release.
 */

/** What the widget renders, derived purely so it can be pinned by tests. */
data class TransferStripSummary(
    val activeCount: Int,
    val pausedCount: Int,
    val runningCount: Int,
    val uploadingCount: Int,
    val downloadingCount: Int,
    /** Overall transferred bytes, queue included. */
    val transferredBytes: Long,
    /** Overall total bytes, queue included. */
    val totalBytes: Long,
    val speedBytesPerSecond: Long = 0,
    val retryingCount: Int = 0,
    val stalledCount: Int = 0,
    val completedCount: Int = 0,
    val failedCount: Int = 0,
    val uploadedBytes: Long = 0,
    val downloadedBytes: Long = 0,
    /** Plain stage word of the running work ("Preparing…",
     *  "Sealing…") while no bytes move yet — the widget must
     *  say what stage it is in instead of sitting on 0%
     *  (Android bubble behaviour, 2.1.6). */
    val stageLabel: String? = null,
    /** Running tasks whose bytes are actually moving: fresh
     *  progress and no stage holding them. Stale unstaged rows
     *  are stalled, staged rows are preparing — neither is
     *  active (guardian HOLD 2026-12-25). */
    val movingCount: Int = 0,
    /** Moving rows by direction; only these name the headline
     *  direction. [uploadingCount]/[downloadingCount] count
     *  every running row in that direction, staged and stale
     *  included, and must never headline on their own. */
    val movingUploadingCount: Int = 0,
    val movingDownloadingCount: Int = 0,
    /** Running tasks still in a stage (preparing, sealing…)
     *  with no bytes moving yet. "2 running" while one file
     *  moves and one prepares read as a lie (2.1.6 addendum);
     *  the counts say which is which. */
    val preparingCount: Int = 0,
    /** Running rows committing (post landed, mapping landing);
     *  never also counted as preparing. */
    val committingCount: Int = 0,
    /** Fresh upload speed only (up/down shown apart). */
    val uploadSpeedBytesPerSecond: Long = 0,
    /** Fresh download speed only. */
    val downloadSpeedBytesPerSecond: Long = 0,
    /** Files picked and still being prepared/enqueued, not yet
     *  transfer rows (2026-12-24): the widget must never read
     *  "Transfers idle" while an import is queueing work. */
    val enqueueingCount: Int = 0,
    /** Monotonic display percent for this batch session: the
     *  shown percent never goes backwards when new work joins
     *  mid-batch (bytes stay the true batch bytes). */
    val percentFloor: Int = 0
) {
    val visible: Boolean
        get() = activeCount > 0 || pausedCount > 0 ||
            enqueueingCount > 0
    val queuedCount: Int get() = (activeCount - runningCount).coerceAtLeast(0)
    val progress: Float
        get() = if (totalBytes > 0) {
            (transferredBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
        } else {
            0f
        }
    val percent: Int
        get() {
            val raw = maxOf((progress * 100).toInt(), percentFloor)
                .coerceIn(0, 100)
            // Never 100 while anything is active/committing (Q5):
            // bytes landed is not done until the commit lands.
            return if (activeCount > 0) raw.coerceAtMost(99) else raw
        }
}

/**
 * The widget headline, truthful counts only (2026-12-24):
 * "running" is rows actually running (his 1-6 setting caps
 * them), never queued+running relabelled "active" — 28
 * "active" with 24 waiting read as 28 uploads at once.
 * "Transfers idle" appears only when nothing is running,
 * waiting, paused or being prepared.
 */
fun transferHeadline(summary: TransferStripSummary): String = when {
    summary.runningCount > 0 && summary.queuedCount > 0 ->
        "${summary.runningCount} running · " +
            "${summary.queuedCount} waiting"
    summary.runningCount > 0 -> "${summary.runningCount} running"
    summary.queuedCount > 0 -> "${summary.queuedCount} waiting"
    summary.enqueueingCount > 0 ->
        "Preparing ${summary.enqueueingCount}…"
    summary.pausedCount > 0 -> "${summary.pausedCount} paused"
    else -> "Transfers idle"
}

/**
 * Session honesty for the widget (2026-12-24), pure and
 * idempotent per emission: completed/failed counts are this
 * batch session's, never the all-time table (7,005
 * "completed" meant nothing), and the displayed percent
 * never goes backwards inside a session. Idle after a
 * session keeps that session's done count; idle at app start
 * shows none.
 */
class TransferSessionHonesty {
    private var inSession = false
    private var baselineCompleted = 0
    private var baselineFailed = 0
    private var sessionDone = 0
    private var sessionFailed = 0
    private var peakPercent = 0

    @Synchronized
    fun apply(summary: TransferStripSummary): TransferStripSummary {
        val busy = summary.activeCount > 0 ||
            summary.pausedCount > 0 || summary.enqueueingCount > 0
        if (busy && !inSession) {
            inSession = true
            baselineCompleted = summary.completedCount
            baselineFailed = summary.failedCount
            sessionDone = 0
            sessionFailed = 0
            peakPercent = 0
        }
        if (busy) {
            sessionDone = maxOf(
                sessionDone,
                summary.completedCount - baselineCompleted
            ).coerceAtLeast(0)
            sessionFailed = maxOf(
                sessionFailed,
                summary.failedCount - baselineFailed
            ).coerceAtLeast(0)
            peakPercent = maxOf(peakPercent, summary.percent)
            return summary.copy(
                completedCount = sessionDone,
                failedCount = sessionFailed,
                percentFloor = peakPercent
            )
        }
        if (inSession) {
            // Session just ended. The final completion lands
            // in this same idle emission (active empties as
            // completed increments), so capture it before
            // freezing — otherwise the last files of every
            // batch vanish from the done count and a batch
            // finishing inside a viewer never says All done.
            sessionDone = maxOf(
                sessionDone,
                summary.completedCount - baselineCompleted
            ).coerceAtLeast(0)
            sessionFailed = maxOf(
                sessionFailed,
                summary.failedCount - baselineFailed
            ).coerceAtLeast(0)
            inSession = false
            peakPercent = 0
        }
        return summary.copy(
            completedCount = sessionDone,
            failedCount = sessionFailed,
            percentFloor = 0
        )
    }
}

/**
 * Files being prepared/enqueued right now (import copying
 * before transfer rows exist). Importers adjust this so the
 * widget never claims idle mid-enqueue (2026-12-24).
 */
object TransferEnqueueingState {
    private val _count =
        kotlinx.coroutines.flow.MutableStateFlow(0)
    val count: kotlinx.coroutines.flow.StateFlow<Int> = _count

    fun add(delta: Int) {
        _count.value = (_count.value + delta).coerceAtLeast(0)
    }
}

/**
 * Counts come from the repository's true section counts; byte
 * totals are the repository's overall totals (queue included, one
 * aggregate query — never summed from a capped list). Without
 * [totals] (pure tests) the given tasks are summed as-is, queued
 * included. Speed counts only fresh tasks: a stalled task's last
 * speed is not live information.
 */
fun transferStripSummary(
    activeTasks: List<TransferTask>,
    activeCount: Int,
    pausedCount: Int,
    nowMs: Long = System.currentTimeMillis(),
    completedCount: Int = 0,
    failedCount: Int = 0,
    totals: TransferByteTotals? = null,
    enqueueingCount: Int = 0
): TransferStripSummary {
    val running = activeTasks.filter { it.state == TransferState.RUNNING }
    val fresh = running.filter { nowMs - it.updatedAt <= STRIP_STALE_MS }
    val overall = totals ?: TransferByteTotals(
        transferredBytes = activeTasks.sumOf { it.transferredBytes },
        totalBytes = activeTasks.sumOf { it.sizeBytes },
        uploadedBytes = activeTasks
            .filter { !it.type.isIncoming }
            .sumOf { it.transferredBytes },
        downloadedBytes = activeTasks
            .filter { it.type.isIncoming }
            .sumOf { it.transferredBytes }
    )
    return TransferStripSummary(
        activeCount = activeCount,
        pausedCount = pausedCount,
        runningCount = running.size,
        uploadingCount = running.count { !it.type.isIncoming },
        downloadingCount = running.count { it.type.isIncoming },
        transferredBytes = overall.transferredBytes,
        totalBytes = overall.totalBytes,
        speedBytesPerSecond = fresh.sumOf { it.speedBytesPerSecond },
        retryingCount = running.count {
            it.stage == com.drdisagree.teledrive.domain.model.TransferStage.RETRYING
        },
        stalledCount = running.count {
            it.stage == null && nowMs - it.updatedAt > STRIP_STALE_MS
        },
        completedCount = completedCount,
        failedCount = failedCount,
        uploadedBytes = overall.uploadedBytes,
        downloadedBytes = overall.downloadedBytes,
        stageLabel = transferStageLabel(running),
        movingCount = transferMovingCount(running, nowMs),
        movingUploadingCount = running.count {
            it.stage == null && !it.type.isIncoming &&
                nowMs - it.updatedAt <= STRIP_STALE_MS
        },
        movingDownloadingCount = running.count {
            it.stage == null && it.type.isIncoming &&
                nowMs - it.updatedAt <= STRIP_STALE_MS
        },
        // Preparing excludes retrying/committing (own counts,
        // never double-counted); stale unstaged rows are
        // stalled, not preparing, so the counts partition.
        preparingCount = running.count {
            it.stage != null &&
                it.stage != com.drdisagree.teledrive.domain.model
                    .TransferStage.RETRYING &&
                it.stage != com.drdisagree.teledrive.domain.model
                    .TransferStage.COMMITTING
        },
        committingCount = running.count {
            it.stage == com.drdisagree.teledrive.domain.model
                .TransferStage.COMMITTING
        },
        uploadSpeedBytesPerSecond = fresh
            .filter { !it.type.isIncoming }
            .sumOf { it.speedBytesPerSecond },
        downloadSpeedBytesPerSecond = fresh
            .filter { it.type.isIncoming }
            .sumOf { it.speedBytesPerSecond },
        enqueueingCount = enqueueingCount
    )
}

// A speed older than this is not live information. 15 s let a
// frozen upload keep showing its last burst speed (2.1.2).
private const val STRIP_STALE_MS = 3_000L

/**
 * A running task is "moving" only when no stage is holding it
 * back AND its progress is fresh: preparing/sealing/joining/
 * verifying/retrying tasks are working but their bytes are not
 * moving, and a stale unstaged row has shown no progress
 * inside the stale window — neither may count as active.
 */
fun transferMovingCount(
    running: List<TransferTask>,
    nowMs: Long = System.currentTimeMillis()
): Int = running.count {
    it.stage == null && nowMs - it.updatedAt <= STRIP_STALE_MS
}

/** Why the widgets are suppressed right now (Q4 overlay host). */
enum class WidgetSuppression {
    VIEWER_OPEN,
    /** The split pane is on a non-shell route (viewer,
     *  Transfers, Gallery…) or its route is not known yet:
     *  the overlay spans both panes, so either pane can
     *  suppress (guardian HOLD 2026-12-25). */
    SPLIT_PANE,
    PREFERENCES_LOADING,
    DISABLED,
    MINI_PLAYER,
    FULLSCREEN,
    ROUTE
}

/** Routes the widgets may paint over (shell/file-list only). */
fun isWidgetShellRoute(route: Route?): Boolean = when (route) {
    // Never Gallery either (2.1.5 verdict): the widget lives
    // on file-list/shell routes, not over media surfaces.
    is Route.Home, is Route.Files,
    is Route.Trash, is Route.Channels,
    is Route.Settings, is Route.SettingsSection,
    is Route.Collection, is Route.Search,
    is Route.DuplicateManager, is Route.EmptyItems,
    is Route.Exclusions, is Route.Proxy -> true

    else -> false
}

/**
 * The suppression set for the overlay host: empty means the
 * widgets may compose. Any reason at all means the widget
 * subtree is NOT composed — it cannot paint, take input, or
 * sit over a heavyweight viewer surface (WebView2/video).
 */
fun widgetSuppressions(
    route: Route?,
    enabled: Boolean,
    miniPlayerActive: Boolean,
    fullscreen: Boolean,
    preferencesLoaded: Boolean,
    viewerOpen: Boolean = false,
    splitOpen: Boolean = false,
    paneRoute: Route? = null
): Set<WidgetSuppression> {
    val reasons = mutableSetOf<WidgetSuppression>()
    // Never inside any viewer (2026-12-24 rule): video, photo,
    // PDF, HTML, TXT and archive viewers all raise a suppression
    // token (or live on the Preview/Gallery routes below); the
    // widgets wait outside and return when the viewer closes.
    if (viewerOpen) reasons += WidgetSuppression.VIEWER_OPEN
    // Cold start (guardian F6): render nothing until the
    // persisted preferences have loaded. Default preferences
    // say hidden=false at the bottom, so a first frame from
    // defaults flashed the wide strip before jumping to the
    // saved Show pill / position. No frame beats a wrong frame.
    if (!preferencesLoaded) {
        reasons += WidgetSuppression.PREFERENCES_LOADING
    }
    if (!enabled) reasons += WidgetSuppression.DISABLED
    if (miniPlayerActive) reasons += WidgetSuppression.MINI_PLAYER
    if (fullscreen) reasons += WidgetSuppression.FULLSCREEN
    if (!isWidgetShellRoute(route)) reasons += WidgetSuppression.ROUTE
    // Split view: the overlay host spans BOTH panes, so the
    // pane's route suppresses exactly like the main route. A
    // Preview/Transfers/Gallery in the pane while the main
    // pane sits in Files used to leave the widgets painting
    // over it (the pane Preview's viewer token covered only
    // Preview). An unknown pane route (split just opened, its
    // first entry not composed yet) suppresses too — no frame
    // beats a frame over an unknown surface. A closed split
    // ignores the pane controller's stale route entirely.
    if (splitOpen && !isWidgetShellRoute(paneRoute)) {
        reasons += WidgetSuppression.SPLIT_PANE
    }
    return reasons
}

/**
 * The widget's hard gate (his 2.1.4 rule): shell/file-list routes
 * only — never Preview (every player lives there), never
 * Transfers itself, never over a mini player, never fullscreen.
 */
fun transferWidgetVisible(
    route: Route?,
    enabled: Boolean,
    miniPlayerActive: Boolean,
    fullscreen: Boolean,
    preferencesLoaded: Boolean,
    viewerOpen: Boolean = false,
    splitOpen: Boolean = false,
    paneRoute: Route? = null
): Boolean = widgetSuppressions(
    route, enabled, miniPlayerActive, fullscreen,
    preferencesLoaded, viewerOpen, splitOpen, paneRoute
).isEmpty()

/**
 * The one overlay host (Q4): above screens, below dialogs,
 * menus and toasts (those compose in their own windows/popups
 * after this host). While any suppression reason holds, the
 * widget content lambda is never invoked — not composed at
 * all, so no semantics, no input, no paint over a viewer.
 */
@Composable
fun WidgetOverlayHost(
    suppressions: Set<WidgetSuppression>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (suppressions.isEmpty()) {
        Box(modifier = modifier) { content() }
    }
}

/**
 * Hide always hides (2.1.6 verdict: "hide-transfer-widget
 * doesn't work"). The 2.1.5 lock — hide disabled while a
 * transfer ran, plus a force-unhide effect — made the button
 * dead exactly when he wanted the widget out of the way. The
 * edge tab keeps the count visible and one tap restores;
 * genuinely new work still un-hides.
 */
fun widgetHideAllowed(activeCount: Int): Boolean = true

/** The stage word for the running set, or null while bytes move. */
fun transferStageLabel(
    running: List<TransferTask>
): String? {
    val staged = running.firstOrNull { it.stage != null } ?: return null
    // Bytes moving on any running task outrank a stage word.
    if (running.any { it.stage == null && it.speedBytesPerSecond > 0 }) {
        return null
    }
    return when (staged.stage) {
        com.drdisagree.teledrive.domain.model.TransferStage.PREPARING ->
            "Preparing…"
        com.drdisagree.teledrive.domain.model.TransferStage.CHECKING ->
            "Checking file…"
        com.drdisagree.teledrive.domain.model.TransferStage.THUMBNAIL ->
            "Making thumbnail…"
        com.drdisagree.teledrive.domain.model.TransferStage.WAITING_TELEGRAM ->
            "Waiting for Telegram…"
        com.drdisagree.teledrive.domain.model.TransferStage.WAITING_DISK ->
            "Waiting for disk space…"
        com.drdisagree.teledrive.domain.model.TransferStage.SEALING ->
            "Sealing…"
        com.drdisagree.teledrive.domain.model.TransferStage.JOINING ->
            "Joining parts…"
        com.drdisagree.teledrive.domain.model.TransferStage.VERIFYING ->
            "Verifying…"
        com.drdisagree.teledrive.domain.model.TransferStage.RETRYING ->
            "Retrying…"
        com.drdisagree.teledrive.domain.model.TransferStage.COMMITTING ->
            "Committing…"
        null -> null
    }
}

/** Which face the widget shows; exactly one at a time. */
enum class WidgetFace {
    BUBBLE,
    STRIP,
    EDGE_TAB
}

fun widgetFace(
    style: TransferWidgetStyle,
    hidden: Boolean
): WidgetFace = when {
    hidden -> WidgetFace.EDGE_TAB
    style == TransferWidgetStyle.BUBBLE -> WidgetFace.BUBBLE
    else -> WidgetFace.STRIP
}

/** What a tap/click on a face does (2.1.18): both faces open
 *  the full Transfers screen directly — no summary panel in
 *  between; the Show pill restores the hidden widget. */
enum class WidgetTapAction {
    OPEN_TRANSFERS,
    RESTORE
}

fun widgetTapAction(face: WidgetFace): WidgetTapAction = when (face) {
    WidgetFace.BUBBLE, WidgetFace.STRIP -> WidgetTapAction.OPEN_TRANSFERS
    WidgetFace.EDGE_TAB -> WidgetTapAction.RESTORE
}

/** What kind of moment the widget is describing. */
enum class WidgetMoment {
    UPLOADING, DOWNLOADING, BOTH_WAYS, WAITING_STAGE, STALLED,
    WAITING_QUEUE, PREPARING, PAUSED, ALL_DONE, FAILED, IDLE
}

fun widgetMoment(summary: TransferStripSummary): WidgetMoment = when {
    summary.stageLabel != null && summary.runningCount > 0 &&
        summary.movingCount == 0 -> WidgetMoment.WAITING_STAGE
    summary.movingUploadingCount > 0 &&
        summary.movingDownloadingCount > 0 -> WidgetMoment.BOTH_WAYS
    summary.movingUploadingCount > 0 -> WidgetMoment.UPLOADING
    summary.movingDownloadingCount > 0 -> WidgetMoment.DOWNLOADING
    summary.stalledCount > 0 -> WidgetMoment.STALLED
    summary.queuedCount > 0 -> WidgetMoment.WAITING_QUEUE
    summary.enqueueingCount > 0 -> WidgetMoment.PREPARING
    summary.failedCount > 0 && summary.activeCount == 0 ->
        WidgetMoment.FAILED
    summary.pausedCount > 0 -> WidgetMoment.PAUSED
    summary.completedCount > 0 && summary.activeCount == 0 ->
        WidgetMoment.ALL_DONE
    else -> WidgetMoment.IDLE
}

/**
 * Tick on the bubble (Android-old parity): shown when work
 * finished this session and nothing is unfinished — no
 * active, paused, failed or still-enqueueing transfers.
 * While transferring the bubble shows the percent instead.
 */
fun bubbleShowsTick(summary: TransferStripSummary): Boolean =
    summary.completedCount > 0 &&
        summary.activeCount == 0 &&
        summary.pausedCount == 0 &&
        summary.failedCount == 0 &&
        summary.enqueueingCount == 0

/**
 * Phone known-good face geometry (vc260 1be2281d, restored
 * vc264): the standard for both platforms (Pranto
 * 2026-12-25). PC adapts only mouse input and window bounds
 * (12dp widget margin, 68dp title-chrome top margin).
 */
object PhoneWidgetFace {
    const val BUBBLE_SIZE_DP = 64f
    const val RING_INSET_DP = 3f
    const val RING_STROKE_DP = 4f
    const val BADGE_HEIGHT_DP = 20f
    const val BADGE_BORDER_DP = 2f
    const val BADGE_OVERHANG_DP = 10f
    const val TICK_SIZE_DP = 26f
    const val STRIP_HEIGHT_DP = 36f
    const val STRIP_MAX_WIDTH_DP = 560f
    const val SHOW_WIDTH_DP = 68f
    const val SHOW_HEIGHT_DP = 36f
}

/** Phone strip width: min(560, window minus both margins). */
fun phoneStripWidthDp(containerWidthDp: Float): Float = minOf(
    PhoneWidgetFace.STRIP_MAX_WIDTH_DP,
    (containerWidthDp - 2f * WIDGET_MARGIN_DP).coerceAtLeast(0f)
)

/**
 * Widget shadow (2.1.24 stability): no face keeps its shadow
 * while dragging. The bubble and Show pill already dropped
 * theirs (ghost/trail source); the strip kept 8dp through
 * every drag, painting a shadow trail behind the moving bar.
 */
fun widgetShadowElevationDp(
    dragging: Boolean,
    restingDp: Float
): Float = if (dragging) 0f else restingDp

/**
 * Strip size on the first frame (2.1.24): width is
 * deterministic (phoneStripWidthDp) and height is the fixed
 * 36dp face, so the strip is seeded exact. The old 0-size
 * seed painted the first frame at a wrong offset, then
 * jumped when onSizeChanged landed — a flicker on every
 * mount, face switch and suppression return.
 */
fun stripSeedSizePx(
    containerWidthPx: Float,
    density: Float
): Pair<Float, Float> {
    val safeDensity = if (density > 0f) density else 1f
    val containerWidthDp = containerWidthPx / safeDensity
    return phoneStripWidthDp(containerWidthDp) * safeDensity to
        PhoneWidgetFace.STRIP_HEIGHT_DP * safeDensity
}

/** What the bubble centre shows, phone decision order. */
enum class PhoneBubbleFace { TICK, COUNTS, PAUSED, FAILED }

fun phoneBubbleFace(summary: TransferStripSummary): PhoneBubbleFace =
    when {
        summary.activeCount > 0 || summary.enqueueingCount > 0 ->
            PhoneBubbleFace.COUNTS
        summary.pausedCount > 0 -> PhoneBubbleFace.PAUSED
        summary.failedCount > 0 -> PhoneBubbleFace.FAILED
        else -> PhoneBubbleFace.TICK
    }

/**
 * Phone strip headline: stage word leads, exact
 * running/waiting/paused/failed follow, empty is
 * "No active transfers" (never "Transfers idle").
 */
fun phoneStripHeadline(summary: TransferStripSummary): String {
    val parts = mutableListOf<String>()
    if (summary.runningCount > 0) {
        parts += "${summary.runningCount} running"
    }
    if (summary.queuedCount > 0) {
        parts += "${summary.queuedCount} waiting"
    }
    if (summary.pausedCount > 0) {
        parts += "${summary.pausedCount} paused"
    }
    if (summary.failedCount > 0) {
        parts += "${summary.failedCount} failed"
    }
    val counts = when {
        parts.isNotEmpty() -> parts.joinToString(" · ")
        summary.enqueueingCount > 0 ->
            "Preparing ${summary.enqueueingCount}…"
        else -> "No active transfers"
    }
    val stage = summary.stageLabel ?: return counts
    return if (parts.isEmpty()) stage else "$stage · $counts"
}

/** Badge count: running + waiting, phone form, never capped. */
fun phoneBadgeCount(summary: TransferStripSummary): Int =
    summary.activeCount

/**
 * Done/total for the strip and bubble, PC-truthful: session
 * completed over completed + active + paused. Null when
 * there is no work to count (phone hides it then too).
 */
fun phoneDoneTotal(summary: TransferStripSummary): Pair<Int, Int>? {
    val total = summary.completedCount + summary.activeCount +
        summary.pausedCount
    if (summary.activeCount == 0 && summary.pausedCount == 0) {
        return null
    }
    return summary.completedCount to total
}

/**
 * Bubble count lines, phone form: "done of total" then
 * "left - percent" (percent once, monotonic, never 100
 * while work is active).
 */
fun phoneBubbleCountLines(summary: TransferStripSummary): List<String> {
    val doneTotal = phoneDoneTotal(summary)
    val left = summary.activeCount + summary.enqueueingCount
    return if (doneTotal != null) {
        listOf(
            "${doneTotal.first} of ${doneTotal.second}",
            "$left left - ${summary.percent}%"
        )
    } else {
        listOf("Preparing…")
    }
}

/**
 * Phone bubble text fit: shrink the count column so every
 * line sits inside the ring chord at its own height.
 * Lines are (widthDp, centreOffsetDp) before scaling.
 */
fun phoneBubbleFitScale(
    lines: List<Pair<Float, Float>>
): Float {
    val ringRadius = PhoneWidgetFace.BUBBLE_SIZE_DP / 2f -
        PhoneWidgetFace.RING_INSET_DP -
        PhoneWidgetFace.RING_STROKE_DP / 2f
    var scale = 1f
    for ((width, centreOffset) in lines) {
        if (width <= 0f) continue
        // Phone chord: inner width minus 2dp safety each side,
        // no floor — counts stay exact and whole.
        val chord = if (kotlin.math.abs(centreOffset) >= ringRadius) {
            0f
        } else {
            (2f * kotlin.math.sqrt(
                ringRadius * ringRadius -
                    centreOffset * centreOffset
            ) - 4f).coerceAtLeast(0f)
        }
        scale = minOf(scale, chord / width)
    }
    return scale
}

/**
 * Strip count lines, truthful and said once: the headline
 * carries running/waiting; the second line never repeats
 * "waiting" (the old strip said it two or three times).
 */
fun stripCountLines(summary: TransferStripSummary): List<String> {
    val lines = mutableListOf(transferHeadline(summary))
    when {
        summary.retryingCount > 0 ->
            lines += "${summary.retryingCount} retrying"
        summary.stalledCount > 0 -> lines += "Stalled"
    }
    return lines
}

/** Show-pill count: everything unfinished, enqueueing included. */
fun showTabCount(summary: TransferStripSummary): Int =
    summary.activeCount + summary.pausedCount +
        summary.enqueueingCount

/**
 * Rows in a stable order (createdAt, id) — never
 * progress-sorted, which shuffled rows under the user's finger
 * on mobile.
 */
fun panelRows(
    active: List<TransferTask>,
    paused: List<TransferTask>
): List<TransferTask> =
    (active + paused)
        .distinctBy { it.id }
        .sortedWith(compareBy({ it.createdAt }, { it.id }))

/** Idle counts as short lines that fit the bubble circle. */
fun idleCountLines(summary: TransferStripSummary): List<String> {
    val lines = mutableListOf<String>()
    if (summary.completedCount > 0) lines += "${summary.completedCount} done"
    if (summary.failedCount > 0) lines += "${summary.failedCount} failed"
    if (summary.pausedCount > 0) lines += "${summary.pausedCount} paused"
    return lines
}

/** Idle strip second line: the same counts mobile shows. */
fun idleSummaryLine(summary: TransferStripSummary): String {
    val parts = mutableListOf<String>()
    if (summary.completedCount > 0) {
        parts += "${summary.completedCount} completed"
    }
    if (summary.failedCount > 0) parts += "${summary.failedCount} failed"
    if (summary.pausedCount > 0) parts += "${summary.pausedCount} paused"
    return if (parts.isEmpty()) {
        "No active transfers"
    } else {
        parts.joinToString(" · ")
    }
}

enum class WidgetDragOutcome {
    TAP,
    PERSIST,
    RESTORE,
    NONE
}

/**
 * Click-vs-drag by slop, persist exactly once, cancel restores —
 * the phantom-drag defences from mobile, as pure logic. A second
 * [finish] (release and cancel racing) does nothing.
 */
class WidgetDragTracker(
    private val startX: Float,
    private val startY: Float,
    private val slopPx: Float = 16f
) {
    var moved: Boolean = false
        private set
    private var finished = false

    /** True once the drag is live (past slop). */
    fun move(x: Float, y: Float): Boolean {
        if (!moved &&
            kotlin.math.abs(x - startX) + kotlin.math.abs(y - startY) > slopPx
        ) {
            moved = true
        }
        return moved
    }

    /**
     * Slop to subtract along the drag direction (fix round
     * 2026-12-25): without it the widget jumps the whole
     * ~16px slop the frame the drag goes live. The returned
     * vector has Manhattan magnitude [slopPx], split along
     * the current drag direction, so at crossing the widget
     * moves only the overshoot and afterwards trails the
     * pointer by exactly the slop while tracking 1:1.
     */
    fun slopCompensation(x: Float, y: Float): Pair<Float, Float> {
        val dx = x - startX
        val dy = y - startY
        val manhattan = kotlin.math.abs(dx) + kotlin.math.abs(dy)
        if (!moved || manhattan <= 0f) return 0f to 0f
        val scale = slopPx / manhattan
        return dx * scale to dy * scale
    }

    fun finish(cancelled: Boolean): WidgetDragOutcome {
        if (finished) return WidgetDragOutcome.NONE
        finished = true
        return when {
            cancelled && moved -> WidgetDragOutcome.RESTORE
            cancelled -> WidgetDragOutcome.NONE
            moved -> WidgetDragOutcome.PERSIST
            else -> WidgetDragOutcome.TAP
        }
    }
}

/** Bubble offset clamped fully inside the window with its margin. */
fun clampBubbleOffset(value: Dp, margin: Dp, max: Dp): Dp =
    value.coerceIn(margin, max.coerceAtLeast(margin))

/**
 * 1:1 drag offset from a pointer position reported in the dragged
 * surface's LOCAL coordinates (slice 9, D21/D41). The surface is
 * translated by the offset itself, so local = screen - translation:
 * feeding the local position straight back (the old maths) made the
 * bubble chase the pointer at half speed and clip at edges.
 * Rebuilding the screen position first — local + current
 * translation — makes the surface follow the pointer exactly.
 * [start] is the offset where the drag began, [grabLocal] the local
 * grab point; the result is clamped to [min]..[max].
 */
fun dragOffsetFromLocal(
    start: Float,
    grabLocal: Float,
    currentLocal: Float,
    currentTranslation: Float,
    min: Float,
    max: Float,
    /** This axis' share of the drag slop, subtracted along
     *  the drag direction so crossing slop never jumps. */
    slopCompensation: Float = 0f
): Float = (start + (currentLocal + currentTranslation) -
    (grabLocal + start) - slopCompensation)
    .coerceIn(min, max.coerceAtLeast(min))

/**
 * Free widget position (2.1.10): the bubble and the Show tab
 * rest exactly where they are dropped — anywhere on screen,
 * corners or centre, NO snap to any side. Positions persist
 * as fractions of the travel range so a window resize keeps
 * the same relative spot, always clamped fully on screen.
 */
fun freeWidgetOffset(fraction: Float, margin: Float, max: Float): Float {
    val hi = max.coerceAtLeast(margin)
    return margin + (hi - margin) * fraction.coerceIn(0f, 1f)
}

fun freeWidgetFraction(offset: Float, margin: Float, max: Float): Float {
    val hi = max.coerceAtLeast(margin)
    if (hi <= margin) return 0f
    return ((offset.coerceIn(margin, hi) - margin) / (hi - margin))
        .coerceIn(0f, 1f)
}

fun clampFreeWidgetOffset(offset: Float, margin: Float, max: Float): Float =
    offset.coerceIn(margin, max.coerceAtLeast(margin))

/**
 * Show-tab seed before first measurement (G1): the tab must
 * compose on first hide, so its first offset comes from the
 * saved fraction (or right-edge/middle default) against the
 * container alone — never from a measurement the un-composed
 * tab cannot make.
 */
fun showTabSeedOffset(
    savedPosition: String,
    margin: Float,
    maxX: Float,
    maxY: Float
): Pair<Float, Float> {
    val saved = decodeFreeWidgetPosition(savedPosition)
    return if (saved != null) {
        freeWidgetOffset(saved.first, margin, maxX) to
            freeWidgetOffset(saved.second, margin, maxY)
    } else {
        maxX.coerceAtLeast(margin) to
            freeWidgetOffset(0.5f, margin, maxY)
    }
}

/** Resize: same fraction of the new range, clamped on screen. */
fun rescaleFreeWidgetOffset(
    offset: Float,
    margin: Float,
    previousMax: Float,
    newMax: Float
): Float = freeWidgetOffset(
    freeWidgetFraction(offset, margin, previousMax), margin, newMax
)

fun encodeFreeWidgetPosition(
    x: Float, y: Float,
    margin: Float, maxX: Float, maxY: Float
): String = "${freeWidgetFraction(x, margin, maxX)}," +
    "${freeWidgetFraction(y, margin, maxY)}"

/** Saved "xFraction,yFraction" or null when absent/malformed. */
fun decodeFreeWidgetPosition(saved: String): Pair<Float, Float>? {
    val parts = saved.split(',').mapNotNull { it.toFloatOrNull() }
    if (parts.size != 2) return null
    // NaN/Infinity parse as floats and coerceIn(NaN) stays
    // NaN, which would poison the anchor forever.
    if (!parts[0].isFinite() || !parts[1].isFinite()) return null
    return parts[0].coerceIn(0f, 1f) to parts[1].coerceIn(0f, 1f)
}


/**
 * One widget, one anchor (2.1.12): strip, Show pill and
 * bubble are faces of a single widget sharing a CENTRE
 * anchor (fractions of the container). Hiding/showing
 * therefore never jumps to another face's old spot: each
 * face centres itself on the same anchor, clamped inside
 * the content rect. On drag end the face rests exactly
 * where it was dropped (2.1.18: NO snap to any edge).
 */
fun widgetCentreFraction(
    offset: Float, size: Float, container: Float
): Float = if (container <= 0f) {
    0.5f
} else {
    ((offset + size / 2f) / container).coerceIn(0f, 1f)
}

fun widgetOffsetForCentre(
    centreFraction: Float,
    container: Float,
    size: Float,
    margin: Float,
    /** Top clamp: below the title chrome, never over it. */
    topMargin: Float = margin
): Float {
    val max = (container - size - margin).coerceAtLeast(topMargin)
    return (centreFraction.coerceIn(0f, 1f) * container - size / 2f)
        .coerceIn(topMargin, max)
}

/** Side/bottom margin inside the content rect. */
const val WIDGET_MARGIN_DP = 12f

/**
 * Top margin: the content rect still carries the screen
 * title/controls row, so no face may park over it (the
 * family reserved the same 56 dp chrome + margin).
 */
const val WIDGET_TOP_MARGIN_DP = 68f

/**
 * Release position (2.1.18): clamp inside the content rect
 * (below the top chrome) and rest EXACTLY there — no snap
 * to any edge, however near an edge the drop was.
 */
fun freeWidgetSettleOffset(
    offsetX: Float,
    offsetY: Float,
    width: Float,
    height: Float,
    containerWidth: Float,
    containerHeight: Float,
    margin: Float,
    topMargin: Float = margin
): Pair<Float, Float> {
    val maxX = (containerWidth - width - margin).coerceAtLeast(margin)
    val maxY = (containerHeight - height - margin)
        .coerceAtLeast(topMargin)
    return offsetX.coerceIn(margin, maxX) to
        offsetY.coerceIn(topMargin, maxY)
}

/** Default anchor: bottom-right, the old dock. */
val DEFAULT_WIDGET_ANCHOR: Pair<Float, Float> = 1f to 1f

fun encodeWidgetAnchor(centreX: Float, centreY: Float): String {
    // A poisoned centre writes the finite default, never
    // "NaN" back into prefs.
    val x = if (centreX.isFinite()) centreX else DEFAULT_WIDGET_ANCHOR.first
    val y = if (centreY.isFinite()) centreY else DEFAULT_WIDGET_ANCHOR.second
    return "${x.coerceIn(0f, 1f)},${y.coerceIn(0f, 1f)}"
}

/**
 * Legacy migration to the single anchor: the anchor key
 * itself first, then the old strip/show/bubble positions,
 * then the old bottom-strip fraction. Legacy values were
 * travel-range fractions; treating them as centre fractions
 * is approximate for one restart, then the first drag
 * writes an exact centre.
 */
fun migrateWidgetAnchor(
    anchorPosition: String,
    stripPosition: String,
    showTabPosition: String,
    bubblePosition: String,
    stripXFraction: Float
): Pair<Float, Float> =
    decodeFreeWidgetPosition(anchorPosition)
        ?: decodeFreeWidgetPosition(stripPosition)
        ?: decodeFreeWidgetPosition(showTabPosition)
        ?: decodeFreeWidgetPosition(bubblePosition)
        ?: ((if (stripXFraction.isFinite()) {
            stripXFraction
        } else {
            1f
        }).coerceIn(0f, 1f) to 1f)

/**
 * Prefs-echo guard: adopt an incoming persisted anchor only
 * while resting (never dragged, or resting exactly at the
 * last persisted value). Our own persist echo and late
 * emissions never move a widget the user just placed.
 */
fun widgetAnchorOnPersistedEmission(
    current: Pair<Float, Float>?,
    lastPersisted: String?,
    incoming: String,
    userMoved: Boolean,
    /**
     * True when the legacy per-face positions are also
     * cleared. Settings "Reset place" clears the anchor AND
     * every legacy key, so blank+cleared is an explicit
     * reset; blank with a legacy place still saved is the
     * never-written anchor key of a legacy-seeded widget
     * (viewer return must not jump it to default).
     */
    legacyCleared: Boolean = true
): Pair<Float, Float>? {
    if (incoming.isBlank()) {
        // Explicit reset: default anchor immediately, even
        // after a drag. (Before this, blank was undecodable
        // and Reset place did nothing.)
        return if (legacyCleared) DEFAULT_WIDGET_ANCHOR else current
    }
    val decoded = decodeFreeWidgetPosition(incoming)
        ?: return current
    if (incoming == lastPersisted) return current
    val restingAtPersisted = current != null &&
        lastPersisted != null &&
        decodeFreeWidgetPosition(lastPersisted) == current
    return if (!userMoved || restingAtPersisted) decoded else current
}

/**
 * Hidden is permanent (2.1.11, Pranto's rule): once hidden
 * behind the Show pill, NOTHING resurrects the wide bar or
 * bubble by itself — not new uploads/downloads, navigation,
 * viewers, settings (incl. style switch), search, music, or
 * restart. Only the user clicking Show restores it. The
 * style choice still applies, behind the pill, and Show
 * reveals the widget in the chosen style.
 */
fun widgetStyleSwitchUnhides(
    previous: TransferWidgetStyle?,
    current: TransferWidgetStyle,
    hidden: Boolean
): Boolean = false

/**
 * Bubble text plan (2.1.9): the lines that may paint inside the
 * circle, decided pure so worst cases are testable. Content is
 * constrained to the inscribed square (size/√2 — ~62 dp at 88 dp,
 * ~40 dp at 56 dp); the old unconstrained column painted stage
 * words, large counts and speeds outside the circle. Full bubble:
 * at most 3 text lines under the icon. Compact: exactly one line,
 * failed count first (it is the one that needs him).
 */
data class BubbleTextPlan(
    val headline: String,
    val lines: List<String> = emptyList()
) {
    val allLines: List<String> get() = listOf(headline) + lines
}

fun bubbleInscribedSquareDp(sizeDp: Float): Float =
    sizeDp / kotlin.math.sqrt(2f)

fun bubbleTextPlan(
    summary: TransferStripSummary,
    compact: Boolean,
    overallLabel: String,
    speedLabel: String?
): BubbleTextPlan {
    if (summary.activeCount == 0 && summary.enqueueingCount == 0) {
        // Idle (paused-only counts as idle here, even though the
        // strip itself stays visible for paused work): counts are
        // the headline when there are any (the
        // word "Idle" plus three count lines never fit), failed
        // first; the panel carries anything dropped here.
        val counts = buildList {
            if (summary.failedCount > 0) {
                add("${summary.failedCount} failed")
            }
            if (summary.pausedCount > 0) {
                add("${summary.pausedCount} paused")
            }
            if (summary.completedCount > 0) {
                add("${summary.completedCount} done")
            }
        }
        return when {
            counts.isEmpty() -> BubbleTextPlan("Idle")
            compact -> BubbleTextPlan(counts.first())
            else -> BubbleTextPlan(
                headline = counts.first(),
                lines = counts.drop(1).take(2)
            )
        }
    }
    val headline = when {
        summary.stageLabel != null && summary.speedBytesPerSecond <= 0 &&
            summary.percent == 0 -> summary.stageLabel
        summary.totalBytes > 0 -> "${summary.percent}%"
        summary.enqueueingCount > 0 && summary.runningCount == 0 ->
            "Preparing…"
        else -> "${summary.runningCount} running"
    }
    if (compact) return BubbleTextPlan(headline)
    val lines = buildList {
        if (summary.totalBytes > 0) add(overallLabel)
        when {
            speedLabel != null -> add(speedLabel)
            summary.queuedCount > 0 -> add("${summary.queuedCount} waiting")
        }
    }
    return BubbleTextPlan(headline, lines.take(2))
}

/**
 * Strip position along the bottom (2.1.9): a persisted fraction
 * of the travel range, anywhere along the bottom, NO snap.
 * Fraction 0 = left margin, 1 = right margin (the old default
 * dock), 0.5 = centre. Offsets clamp fully inside the window.
 */
fun stripOffsetForFraction(
    fraction: Float,
    marginPx: Float,
    maxOffsetPx: Float
): Float {
    val max = maxOffsetPx.coerceAtLeast(marginPx)
    return marginPx + (max - marginPx) * fraction.coerceIn(0f, 1f)
}

fun stripFractionForOffset(
    offsetPx: Float,
    marginPx: Float,
    maxOffsetPx: Float
): Float {
    val max = maxOffsetPx.coerceAtLeast(marginPx)
    if (max <= marginPx) return 1f
    return ((offsetPx.coerceIn(marginPx, max) - marginPx) /
        (max - marginPx)).coerceIn(0f, 1f)
}

fun clampStripOffset(
    offsetPx: Float,
    marginPx: Float,
    containerWidthPx: Float,
    stripWidthPx: Float
): Float {
    val max = (containerWidthPx - stripWidthPx - marginPx)
        .coerceAtLeast(marginPx)
    return offsetPx.coerceIn(marginPx, max)
}

/**
 * Cold-start seeding for the strip fraction (guardian F1). The
 * caller collects preferences with a default initial value
 * (fraction 1f) and the widget is visible under defaults, so the
 * first composition always sees 1f before DataStore emits the
 * saved fraction; seeding once from that first value pinned the
 * strip to the right margin on every cold start. Like the bubble's
 * -1f sentinel beside it, the strip starts unseeded (-1f) and
 * adopts each persisted emission while it is still resting where
 * the last emission put it ([current] == [previousPersisted]) —
 * the default 1f is replaced by the saved fraction when it lands,
 * and a settings reset moves an idle strip. Once a drag moves
 * [current] away from the last persisted value, emissions (the
 * saved value arriving late, the drag's own persist echo) never
 * fight the user's hand.
 */
fun stripFractionOnPersistedEmission(
    current: Float,
    previousPersisted: Float?,
    incoming: Float
): Float =
    if (current < 0f || previousPersisted == null ||
        current == previousPersisted
    ) {
        incoming.coerceIn(0f, 1f)
    } else {
        current
    }

/**
 * Idle form: the widget is always visible on shell routes,
 * small and out of the way while nothing moves — compact
 * bubble / compact strip — and full-size while work runs.
 * Failed-only still counts as idle; its count rides on the
 * compact form.
 */
fun widgetIdleCompact(
    summary: TransferStripSummary
): Boolean = !summary.visible

data class TransferWidgetData(
    val summary: TransferStripSummary,
    val rows: List<TransferTask>,
    /** Failed rows (bounded) so Retry is one tap on the widget. */
    val failedRows: List<TransferTask> = emptyList()
)

/**
 * Summary from the one snapshot (Q4): counts/totals/speeds all
 * describe the same database moment. Speeds zero out once the
 * clock passes the snapshot's freshness deadline, so a stalled
 * transfer never keeps its last burst speed on screen.
 */
fun transferStripSummary(
    snapshot: com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot,
    nowMs: Long = System.currentTimeMillis(),
    enqueueingCount: Int = 0
): TransferStripSummary {
    val fresh = nowMs <= snapshot.speedFreshUntilMs
    // Active truth ages with the clock (guardian HOLD
    // 2026-12-25): each moving row carries its freshness
    // expiry from the one snapshot read, so a row that stops
    // progressing drops out of active (into stalled) on the
    // next clock tick without another database read, and its
    // direction stops headlining. Constructed snapshots
    // without expiries fall back to their read-time counts
    // while their speed window is still fresh.
    fun movingFresh(expiries: List<Long>, readTimeCount: Int): Int =
        if (expiries.isNotEmpty()) {
            expiries.count { nowMs <= it }
        } else if (fresh) {
            readTimeCount
        } else {
            0
        }
    val movingUploading = movingFresh(
        snapshot.movingUploadFreshUntilMs,
        snapshot.movingUploadingCount
    )
    val movingDownloading = movingFresh(
        snapshot.movingDownloadFreshUntilMs,
        snapshot.movingDownloadingCount
    )
    val moving = movingUploading + movingDownloading
    val unstagedRunning = (snapshot.runningCount -
        snapshot.stagedCount).coerceAtLeast(0)
    return TransferStripSummary(
        activeCount = snapshot.activeCount,
        pausedCount = snapshot.pausedCount,
        runningCount = snapshot.runningCount,
        uploadingCount = snapshot.uploadingCount,
        downloadingCount = snapshot.downloadingCount,
        transferredBytes = snapshot.transferredBytes,
        totalBytes = snapshot.totalBytes,
        speedBytesPerSecond = if (fresh) {
            snapshot.speedBytesPerSecond
        } else {
            0
        },
        retryingCount = snapshot.retryingCount,
        // Stalled grows as moving rows age out, so active +
        // preparing + stalled + waiting always partitions.
        stalledCount = maxOf(
            snapshot.stalledCount,
            (unstagedRunning - moving).coerceAtLeast(0)
        ),
        completedCount = snapshot.completedCount,
        failedCount = snapshot.failedCount,
        uploadedBytes = snapshot.uploadedBytes,
        downloadedBytes = snapshot.downloadedBytes,
        stageLabel = transferStageLabel(snapshot.stage, fresh &&
            snapshot.speedBytesPerSecond > 0),
        movingCount = moving,
        movingUploadingCount = movingUploading,
        movingDownloadingCount = movingDownloading,
        preparingCount = snapshot.preparingCount,
        committingCount = snapshot.committingCount,
        uploadSpeedBytesPerSecond = if (fresh) {
            snapshot.uploadSpeedBytesPerSecond
        } else {
            0
        },
        downloadSpeedBytesPerSecond = if (fresh) {
            snapshot.downloadSpeedBytesPerSecond
        } else {
            0
        },
        enqueueingCount = enqueueingCount
    )
}

/** Stage word for a snapshot stage, or null while bytes move. */
fun transferStageLabel(
    stage: com.drdisagree.teledrive.domain.model.TransferStage?,
    bytesMoving: Boolean
): String? {
    if (stage == null || bytesMoving) return null
    return when (stage) {
        com.drdisagree.teledrive.domain.model.TransferStage.PREPARING ->
            "Preparing…"
        com.drdisagree.teledrive.domain.model.TransferStage.CHECKING ->
            "Checking file…"
        com.drdisagree.teledrive.domain.model.TransferStage.THUMBNAIL ->
            "Making thumbnail…"
        com.drdisagree.teledrive.domain.model.TransferStage
            .WAITING_TELEGRAM -> "Waiting for Telegram…"
        com.drdisagree.teledrive.domain.model.TransferStage.WAITING_DISK ->
            "Waiting for disk space…"
        com.drdisagree.teledrive.domain.model.TransferStage.SEALING ->
            "Sealing…"
        com.drdisagree.teledrive.domain.model.TransferStage.JOINING ->
            "Joining parts…"
        com.drdisagree.teledrive.domain.model.TransferStage.VERIFYING ->
            "Verifying…"
        com.drdisagree.teledrive.domain.model.TransferStage.RETRYING ->
            "Retrying…"
        com.drdisagree.teledrive.domain.model.TransferStage.COMMITTING ->
            "Committing…"
    }
}

@Composable
internal fun rememberTransferWidgetData(
    transferRepository: TransferRepository,
    honesty: TransferSessionHonesty,
    /**
     * Last session data when collection restarts (the overlay
     * moves between shell branches on a viewer route): the
     * placeholder all-zero summary must never poison the
     * session's transition tracking.
     */
    initialData: TransferWidgetData? = null
): TransferWidgetData {
    val dataFlow: Flow<TransferWidgetData> = remember(transferRepository) {
        // The clock tick matters: without it the summary only
        // recomputes when the database changes, so a stalled
        // transfer kept its last speed on screen forever.
        val clock = kotlinx.coroutines.flow.flow {
            while (true) {
                emit(System.currentTimeMillis())
                kotlinx.coroutines.delay(1_000)
            }
        }
        // One snapshot for every number (Q4); the bounded row
        // lists never feed a count.
        combine(
            transferRepository.observeWidgetSnapshot(),
            transferRepository.observeSection(
                TransferSection.ACTIVE, PANEL_TASK_LIMIT
            ),
            transferRepository.observeSection(
                TransferSection.PAUSED, PANEL_TASK_LIMIT
            ),
            transferRepository.observeSection(
                TransferSection.FAILED, PANEL_TASK_LIMIT
            ),
            clock,
            TransferEnqueueingState.count
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val active = values[1] as List<TransferTask>
            @Suppress("UNCHECKED_CAST")
            val paused = values[2] as List<TransferTask>
            TransferWidgetData(
                summary = transferStripSummary(
                    snapshot = values[0] as com.drdisagree.teledrive
                        .domain.model.TransferWidgetSnapshot,
                    nowMs = values[4] as Long,
                    enqueueingCount = values[5] as Int
                ),
                rows = panelRows(active, paused),
                failedRows = values[3] as List<TransferTask>
            )
        }
    }
    val data by dataFlow.collectAsStateWithLifecycle(
        initialValue = initialData ?: TransferWidgetData(
            TransferStripSummary(0, 0, 0, 0, 0, 0, 0),
            emptyList()
        )
    )
    // Session honesty: batch done counts + monotonic percent.
    // The holder lives in the session state ABOVE the overlay
    // host, so suppression (which disposes the widget faces)
    // can never reset the batch baseline (guardian HOLD
    // 2026-12-25).
    return data.copy(summary = honesty.apply(data.summary))
}

private const val PANEL_TASK_LIMIT = 50

/**
 * Widget colours: index 0 follows the appearance accent the user
 * set (2.1.2: "these widget colors should also be like the actual
 * appearance colors that I have set"), -1 is their custom colour,
 * the rest are fixed presets.
 */
@Composable
fun transferWidgetColor(
    colorIndex: Int,
    customColorArgb: Int = 0
): androidx.compose.ui.graphics.Color =
    when (colorIndex) {
        -1 -> if (customColorArgb != 0) {
            androidx.compose.ui.graphics.Color(customColorArgb)
        } else {
            MaterialTheme.colorScheme.primary
        }
        1 -> androidx.compose.ui.graphics.Color(0xFF2F6FDE)
        2 -> androidx.compose.ui.graphics.Color(0xFF1E7A46)
        3 -> androidx.compose.ui.graphics.Color(0xFFD97706)
        4 -> androidx.compose.ui.graphics.Color(0xFF7C3AED)
        5 -> androidx.compose.ui.graphics.Color(0xFFC62828)
        6 -> androidx.compose.ui.graphics.Color(0xFF00838F)
        else -> MaterialTheme.colorScheme.primary
    }

/** Pure colour choice, pinned by tests (accent / custom / preset). */
fun transferWidgetColorArgb(
    colorIndex: Int,
    customColorArgb: Int,
    accentArgb: Int
): Int = when (colorIndex) {
    -1 -> if (customColorArgb != 0) customColorArgb else accentArgb
    1 -> 0xFF2F6FDE.toInt()
    2 -> 0xFF1E7A46.toInt()
    3 -> 0xFFD97706.toInt()
    4 -> 0xFF7C3AED.toInt()
    5 -> 0xFFC62828.toInt()
    6 -> 0xFF00838F.toInt()
    else -> accentArgb
}

const val TRANSFER_WIDGET_COLOR_COUNT = 7

/**
 * Readable content on the widget: white on the fixed colour
 * presets, theme content on the theme-following preset. Without
 * this the count/icon stayed dark-on-blue when a colour was picked.
 */
@Composable
fun transferWidgetContentColor(colorIndex: Int): androidx.compose.ui.graphics.Color =
    if (colorIndex == 0) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        androidx.compose.ui.graphics.Color.White
    }

/**
 * The floating transfer widget in the user's chosen shape:
 * bottom strip or draggable bubble (the old stable pair,
 * restored 2.1.18). The host gates it to shell routes (see
 * [transferWidgetVisible]) and owns the session holder above
 * the overlay host, so suppression (viewer/player/gallery)
 * disposes the faces but never resets the batch honesty.
 * Always visible on shell routes: full-size while work
 * exists, compact while idle, tap/click opens Transfers
 * directly, hide leaves the draggable Show pill and stays
 * hidden until Show — style changes apply immediately,
 * behind the pill if hidden. Drag rests exactly where
 * dropped (no snap), clamped inside the content rect below
 * the title chrome. One widget only — Appearance settings
 * style this live one, no preview duplicate.
 */
@Composable
fun TransferWidget(
    style: TransferWidgetStyle,
    colorIndex: Int,
    customColorArgb: Int = 0,
    hidden: Boolean = false,
    onHiddenChange: (Boolean) -> Unit = {},
    /** Single shared centre anchor; legacy per-face positions
     *  below are migration inputs only. */
    anchorPosition: String = "",
    onAnchorPositionChange: (String) -> Unit = {},
    legacyStripPosition: String = "",
    legacyShowTabPosition: String = "",
    legacyBubblePosition: String = "",
    legacyStripXFraction: Float = 1f,
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier,
    transferRepository: TransferRepository = koinInject(),
    /** Session holder above the overlay host (survives
     *  suppression); null keeps a widget-local session. */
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
    // One shared centre anchor for every face: strip, Show
    // and bubble centre on it, so hide/show/style-switch
    // never jump between old per-face spots. Local resting
    // state owns the spot; persisted emissions are adopted
    // only while resting (prefs-echo guard), and exactly one
    // key is written (onAnchorPositionChange).
    // Anchor state lives in the session holder above the
    // overlay host, so suppression (viewer/player) disposing
    // this composition never reseeds or jumps the widget.
    LaunchedEffect(
        anchorPosition, legacyStripPosition, legacyShowTabPosition,
        legacyBubblePosition, legacyStripXFraction
    ) {
        val sessionAnchor = effectiveSession.anchor
        effectiveSession.anchor = if (sessionAnchor == null) {
            migrateWidgetAnchor(
                anchorPosition, legacyStripPosition,
                legacyShowTabPosition, legacyBubblePosition,
                legacyStripXFraction
            )
        } else {
            widgetAnchorOnPersistedEmission(
                sessionAnchor, effectiveSession.lastPersistedAnchor,
                anchorPosition, effectiveSession.userMovedAnchor,
                legacyCleared = legacyStripPosition.isBlank() &&
                    legacyShowTabPosition.isBlank() &&
                    legacyBubblePosition.isBlank() &&
                    legacyStripXFraction == 1f
            )
        }
        if (anchorPosition.isBlank() &&
            effectiveSession.anchor == DEFAULT_WIDGET_ANCHOR
        ) {
            // Reset (or fresh default): forget the drag so a
            // later emission is adopted while resting again.
            effectiveSession.lastPersistedAnchor = null
            effectiveSession.userMovedAnchor = false
        }
    }
    fun persistAnchor(centre: Pair<Float, Float>) {
        effectiveSession.anchor = centre
        effectiveSession.userMovedAnchor = true
        val encoded = encodeWidgetAnchor(centre.first, centre.second)
        effectiveSession.lastPersistedAnchor = encoded
        onAnchorPositionChange(encoded)
    }
    val effectiveAnchor = effectiveSession.anchor ?: DEFAULT_WIDGET_ANCHOR
    var stripDragOffsetPx by remember { mutableStateOf<Float?>(null) }
    var stripDragOffsetYPx by remember { mutableStateOf<Float?>(null) }

    fun hide() {
        if (widgetHideAllowed(summary.activeCount)) {
            onHiddenChange(true)
        }
    }

    BoxWithConstraints(modifier = modifier) {
        when (widgetFace(style, hidden)) {
            WidgetFace.EDGE_TAB -> {
                EdgeTab(
                    summary = summary,
                    colorIndex = colorIndex,
                    customColorArgb = customColorArgb,
                    anchor = effectiveAnchor,
                    onRestore = { onHiddenChange(false) },
                    onAnchorChange = { persistAnchor(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            WidgetFace.BUBBLE -> {
                TransferBubble(
                    summary = summary,
                    colorIndex = colorIndex,
                    customColorArgb = customColorArgb,
                    anchor = effectiveAnchor,
                    onTap = onOpenTransfers,
                    onHide = { hide() },
                    onAnchorChange = { persistAnchor(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            WidgetFace.STRIP -> {
                val density = LocalDensity.current
                val marginPx = with(density) { WIDGET_MARGIN_DP.dp.toPx() }
                val topMarginPx = with(density) {
                    WIDGET_TOP_MARGIN_DP.dp.toPx()
                }
                val containerWidthPx = constraints.maxWidth.toFloat()
                val containerHeightPx = constraints.maxHeight.toFloat()
                // Seeded exact (stripSeedSizePx): the first
                // frame already rests at the anchor.
                val (stripWidthPx, stripHeightPx) = stripSeedSizePx(
                    containerWidthPx, density.density
                )
                val maxOffsetPx = (containerWidthPx -
                    stripWidthPx - marginPx).coerceAtLeast(marginPx)
                val maxOffsetYPx = (containerHeightPx -
                    stripHeightPx - marginPx).coerceAtLeast(topMarginPx)
                val restingOffsetPx = widgetOffsetForCentre(
                    effectiveAnchor.first, containerWidthPx,
                    stripWidthPx, marginPx
                )
                val restingOffsetYPx = widgetOffsetForCentre(
                    effectiveAnchor.second, containerHeightPx,
                    stripHeightPx, marginPx, topMarginPx
                )
                val liveOffsetPx = stripDragOffsetPx?.let {
                    it.coerceIn(marginPx, maxOffsetPx)
                } ?: restingOffsetPx
                val liveOffsetYPx = stripDragOffsetYPx?.let {
                    it.coerceIn(topMarginPx, maxOffsetYPx)
                } ?: restingOffsetYPx
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .width(
                            phoneStripWidthDp(
                                with(density) {
                                    containerWidthPx.toDp().value
                                }
                            ).dp
                        )
                        .graphicsLayer {
                            translationX = liveOffsetPx
                            translationY = liveOffsetYPx
                        }
                ) {
                    TransferStrip(
                        summary = summary,
                        colorIndex = colorIndex,
                        customColorArgb = customColorArgb,
                        onTap = onOpenTransfers,
                        onHide = { hide() },
                        currentOffsetPx = liveOffsetPx,
                        currentOffsetYPx = liveOffsetYPx,
                        marginPx = marginPx,
                        topMarginPx = topMarginPx,
                        maxOffsetPx = maxOffsetPx,
                        maxOffsetYPx = maxOffsetYPx,
                        onDragOffset = { offsetX, offsetY ->
                            stripDragOffsetPx = offsetX
                            stripDragOffsetYPx = offsetY
                        },
                        onDragEnd = { offsetX, offsetY ->
                            // Rest exactly where dropped (no
                            // snap), persist the shared centre
                            // anchor once.
                            val settled = freeWidgetSettleOffset(
                                offsetX, offsetY,
                                stripWidthPx, stripHeightPx,
                                containerWidthPx, containerHeightPx,
                                marginPx, topMarginPx
                            )
                            persistAnchor(
                                widgetCentreFraction(
                                    settled.first, stripWidthPx,
                                    containerWidthPx
                                ) to widgetCentreFraction(
                                    settled.second, stripHeightPx,
                                    containerHeightPx
                                )
                            )
                            stripDragOffsetPx = null
                            stripDragOffsetYPx = null
                        },
                        onDragCancel = {
                            stripDragOffsetPx = null
                            stripDragOffsetYPx = null
                        },
                        containerWidthPx = containerWidthPx,
                    )
                }
            }
        }
    }
}

/**
 * Hide collapses to this Show pill (phone 68x36 surface
 * pill, eye + Show, no count); tap restores (two-way).
 * Same widget, same centre anchor as the strip/bubble: it
 * appears centred where the widget was, drags 1:1 and rests
 * exactly where dropped (no snap), and Show reopens the
 * widget in the chosen style at that same anchor.
 */
@Composable
private fun EdgeTab(
    summary: TransferStripSummary,
    colorIndex: Int,
    customColorArgb: Int,
    anchor: Pair<Float, Float>,
    onRestore: () -> Unit,
    onAnchorChange: (Pair<Float, Float>) -> Unit,
    modifier: Modifier = Modifier
) {
    val count = showTabCount(summary)
    val density = LocalDensity.current
    val currentOnRestore by rememberUpdatedState(onRestore)
    val currentOnAnchor by rememberUpdatedState(onAnchorChange)
    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var tabHeightPx by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragOffset by remember {
        mutableStateOf<Pair<Float, Float>?>(null)
    }
    BoxWithConstraints(modifier = modifier) {
        val marginPx = with(density) { WIDGET_MARGIN_DP.dp.toPx() }
        val topMarginPx = with(density) {
            WIDGET_TOP_MARGIN_DP.dp.toPx()
        }
        val containerW = constraints.maxWidth.toFloat()
        val containerH = constraints.maxHeight.toFloat()
        val widthPx = if (tabWidthPx > 0f) {
            tabWidthPx
        } else {
            with(density) { PhoneWidgetFace.SHOW_WIDTH_DP.dp.toPx() }
        }
        val heightPx = if (tabHeightPx > 0f) {
            tabHeightPx
        } else {
            with(density) { PhoneWidgetFace.SHOW_HEIGHT_DP.dp.toPx() }
        }
        val maxXPx = (containerW - widthPx - marginPx)
            .coerceAtLeast(marginPx)
        val maxYPx = (containerH - heightPx - marginPx)
            .coerceAtLeast(topMarginPx)
        val restingX = widgetOffsetForCentre(
            anchor.first, containerW, widthPx, marginPx
        )
        val restingY = widgetOffsetForCentre(
            anchor.second, containerH, heightPx, marginPx,
            topMarginPx
        )
        val liveX = dragOffset?.first ?: restingX
        val liveY = dragOffset?.second ?: restingY
        val currentMaxX by rememberUpdatedState(maxXPx)
        val currentMaxY by rememberUpdatedState(maxYPx)
        val currentLiveX by rememberUpdatedState(liveX)
        val currentLiveY by rememberUpdatedState(liveY)
        // pointerInput(Unit) never restarts: every geometry
        // value it reads must be updated-state, or a resize /
        // size change drags against the old container.
        val currentMargin by rememberUpdatedState(marginPx)
        val currentTopMargin by rememberUpdatedState(topMarginPx)
        val currentWidth by rememberUpdatedState(widthPx)
        val currentHeight by rememberUpdatedState(heightPx)
        val currentContainerW by rememberUpdatedState(containerW)
        val currentContainerH by rememberUpdatedState(containerH)
        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = widgetShadowElevationDp(dragging, 6f).dp,
            modifier = Modifier
                .onSizeChanged {
                    tabWidthPx = it.width.toFloat()
                    tabHeightPx = it.height.toFloat()
                }
                .graphicsLayer {
                    translationX = liveX
                    translationY = liveY
                }
                .size(
                    PhoneWidgetFace.SHOW_WIDTH_DP.dp,
                    PhoneWidgetFace.SHOW_HEIGHT_DP.dp
                )
                .focusable()
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = if (count > 0) {
                        "Show transfer widget, $count unfinished"
                    } else {
                        "Show transfer widget"
                    }
                    onClick(label = "Show transfer widget") {
                        currentOnRestore(); true
                    }
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val downEvent = awaitPointerEvent(
                                PointerEventPass.Initial
                            )
                            if (downEvent.type !=
                                PointerEventType.Press ||
                                !downEvent.buttons.isPrimaryPressed
                            ) {
                                continue
                            }
                            val down = downEvent.changes
                                .firstOrNull() ?: continue
                            val grabX = down.position.x
                            val grabY = down.position.y
                            val startX = currentLiveX
                            val startY = currentLiveY
                            var liveOffsetX = startX
                            var liveOffsetY = startY
                            val tracker =
                                WidgetDragTracker(grabX, grabY)
                            var released = false
                            while (!released) {
                                val event = awaitPointerEvent(
                                    PointerEventPass.Initial
                                )
                                val change = event.changes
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
                                    val slop = tracker.slopCompensation(
                                        change.position.x,
                                        change.position.y
                                    )
                                    liveOffsetX =
                                        dragOffsetFromLocal(
                                            start = startX,
                                            grabLocal = grabX,
                                            currentLocal =
                                                change.position.x,
                                            currentTranslation =
                                                liveOffsetX,
                                            min = currentMargin,
                                            max = currentMaxX,
                                            slopCompensation = slop.first
                                        )
                                    liveOffsetY =
                                        dragOffsetFromLocal(
                                            start = startY,
                                            grabLocal = grabY,
                                            currentLocal =
                                                change.position.y,
                                            currentTranslation =
                                                liveOffsetY,
                                            min = currentTopMargin,
                                            max = currentMaxY,
                                            slopCompensation = slop.second
                                        )
                                    dragOffset =
                                        liveOffsetX to liveOffsetY
                                }
                            }
                            dragging = false
                            when (
                                tracker.finish(cancelled = !released)
                            ) {
                                WidgetDragOutcome.TAP -> {
                                    dragOffset = null
                                    currentOnRestore()
                                }
                                WidgetDragOutcome.PERSIST -> {
                                    val settled =
                                        freeWidgetSettleOffset(
                                            liveOffsetX, liveOffsetY,
                                            currentWidth, currentHeight,
                                            currentContainerW,
                                            currentContainerH,
                                            currentMargin, currentTopMargin
                                        )
                                    currentOnAnchor(
                                        widgetCentreFraction(
                                            settled.first,
                                            currentWidth, currentContainerW
                                        ) to widgetCentreFraction(
                                            settled.second,
                                            currentHeight, currentContainerH
                                        )
                                    )
                                    dragOffset = null
                                }
                                WidgetDragOutcome.RESTORE,
                                WidgetDragOutcome.NONE ->
                                    dragOffset = null
                            }
                        }
                    }
                }
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Filled.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = transferWidgetColor(
                        colorIndex, customColorArgb
                    )
                )
                Text(
                    text = stringResource(Res.string.bubble_show),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
    }
}

/**
 * The bottom strip, phone face: slim 36dp surface bar,
 * extraLarge shape, one row — upload speed, download speed,
 * headline counts, done/total, hide eye. No progress bar,
 * no percent, no pause/cancel buttons (phone has none;
 * Transfers keeps them). Click body opens Transfers
 * directly; drag rests exactly where dropped (no snap).
 * Colour setting is the accent (icons), face stays surface.
 */
@Composable
private fun TransferStrip(
    summary: TransferStripSummary,
    colorIndex: Int,
    customColorArgb: Int,
    onTap: () -> Unit,
    onHide: () -> Unit,
    currentOffsetPx: Float,
    currentOffsetYPx: Float,
    marginPx: Float,
    topMarginPx: Float,
    maxOffsetPx: Float,
    maxOffsetYPx: Float,
    onDragOffset: (Float, Float) -> Unit,
    onDragEnd: (Float, Float) -> Unit,
    onDragCancel: () -> Unit,
    /** Container width so the strip never exceeds it
     *  (480px minimum window, sidebar beside it). */
    containerWidthPx: Float = Float.MAX_VALUE
) {
    val accent = transferWidgetColor(colorIndex, customColorArgb)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOffset by rememberUpdatedState(currentOffsetPx)
    val currentOffsetY by rememberUpdatedState(currentOffsetYPx)
    val currentMargin by rememberUpdatedState(marginPx)
    val currentTopMargin by rememberUpdatedState(topMarginPx)
    val currentMaxOffset by rememberUpdatedState(maxOffsetPx)
    val currentMaxOffsetY by rememberUpdatedState(maxOffsetYPx)
    val currentOnDragOffset by rememberUpdatedState(onDragOffset)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    val density = LocalDensity.current
    val stripWidthDp = phoneStripWidthDp(
        with(density) { containerWidthPx.toDp().value }
    )
    var stripDragging by remember { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        // No shadow while dragging, like the bubble and Show
        // pill: the 8dp shadow trailed a ghost behind the
        // moving strip (2.1.24).
        shadowElevation = widgetShadowElevationDp(
            stripDragging, 8f
        ).dp,
        modifier = Modifier
            .width(stripWidthDp.dp)
            .height(PhoneWidgetFace.STRIP_HEIGHT_DP.dp)
            // Drag from the WHOLE strip body, observed in the
            // Initial pass so the hide button inside stays a
            // button: a press that never passes slop is left
            // for tap/click; a real drag consumes and moves
            // the strip 1:1, clamped, with no snap on release.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val downEvent = awaitPointerEvent(
                            PointerEventPass.Initial
                        )
                        if (downEvent.type != PointerEventType.Press ||
                            !downEvent.buttons.isPrimaryPressed
                        ) {
                            continue
                        }
                        val down = downEvent.changes.firstOrNull()
                            ?: continue
                        val tracker = WidgetDragTracker(
                            down.position.x, down.position.y
                        )
                        val startOffset = currentOffset
                        val startOffsetY = currentOffsetY
                        var liveOffset = startOffset
                        var liveOffsetY = startOffsetY
                        var released = false
                        while (!released) {
                            val event = awaitPointerEvent(
                                PointerEventPass.Initial
                            )
                            val change = event.changes
                                .firstOrNull { it.id == down.id }
                                ?: break
                            if (!change.pressed) {
                                // A drag release is not a click:
                                // consume it so the hide button
                                // or body clickable cannot also
                                // fire.
                                if (tracker.moved) change.consume()
                                released = true
                                break
                            }
                            if (tracker.move(
                                    change.position.x,
                                    change.position.y
                                )
                            ) {
                                stripDragging = true
                                change.consume()
                                val slop = tracker.slopCompensation(
                                    change.position.x,
                                    change.position.y
                                )
                                liveOffset = dragOffsetFromLocal(
                                    start = startOffset,
                                    grabLocal = down.position.x,
                                    currentLocal = change.position.x,
                                    currentTranslation = liveOffset,
                                    min = currentMargin,
                                    max = currentMaxOffset,
                                    slopCompensation = slop.first
                                )
                                liveOffsetY = dragOffsetFromLocal(
                                    start = startOffsetY,
                                    grabLocal = down.position.y,
                                    currentLocal = change.position.y,
                                    currentTranslation = liveOffsetY,
                                    min = currentTopMargin,
                                    max = currentMaxOffsetY,
                                    slopCompensation = slop.second
                                )
                                currentOnDragOffset(
                                    liveOffset, liveOffsetY
                                )
                            }
                        }
                        stripDragging = false
                        when (tracker.finish(cancelled = !released)) {
                            WidgetDragOutcome.PERSIST ->
                                currentOnDragEnd(
                                    liveOffset, liveOffsetY
                                )
                            WidgetDragOutcome.RESTORE ->
                                currentOnDragCancel()
                            else -> Unit
                        }
                    }
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember {
                        MutableInteractionSource()
                    },
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "Open Transfers",
                    onClick = { currentOnTap() }
                )
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // A stage word means no bytes are moving yet, so
            // both speeds read 0 B/s; dropping them gives the
            // stage + counts label room to stay whole
            // (phone behaviour).
            if (summary.stageLabel == null) {
                Icon(
                    Icons.Filled.ArrowUpward,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = accent
                )
                Text(
                    text = Formatters.speed(
                        summary.uploadSpeedBytesPerSecond
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    Icons.Filled.ArrowDownward,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = Formatters.speed(
                        summary.downloadSpeedBytesPerSecond
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = phoneStripHeadline(summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            phoneDoneTotal(summary)?.let { (done, total) ->
                Text(
                    text = "$done/$total",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            // Hide button: its own click, consumed before the
            // strip's tap/drag can claim the press, so hiding
            // never opens Transfers.
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Hide transfer widget"
                        role = Role.Button
                    }
                    .clickable(onClick = onHide),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.VisibilityOff,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * The draggable bubble, phone face: 64dp surface circle,
 * accent progress ring (track surfaceVariant), tick when
 * idle/done, paused/failed icon+count, count lines while
 * transferring, accent count badge straddling the top-end.
 * Position is pixel state applied through graphicsLayer
 * translation only; clamping is a display value and the
 * stored anchor is written exactly once, on release.
 * Right-click hides (mouse form of long-press, kept too).
 */
@Composable
private fun TransferBubble(
    summary: TransferStripSummary,
    colorIndex: Int,
    customColorArgb: Int,
    anchor: Pair<Float, Float>,
    onTap: () -> Unit,
    onHide: () -> Unit,
    onAnchorChange: (Pair<Float, Float>) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnHide by rememberUpdatedState(onHide)
    val currentOnAnchor by rememberUpdatedState(onAnchorChange)
    var dragOffset by remember {
        mutableStateOf<Pair<Float, Float>?>(null)
    }
    val scope = rememberCoroutineScope()
    var bubbleDragging by remember { mutableStateOf(false) }
    // One size in every state, like the phone (no compact
    // idle shrink); the shared centre anchor keeps its place.
    val bubbleSize = PhoneWidgetFace.BUBBLE_SIZE_DP.dp

    BoxWithConstraints(modifier = modifier) {
        val bubbleSizePx = with(density) { bubbleSize.toPx() }
        val marginPx = with(density) { WIDGET_MARGIN_DP.dp.toPx() }
        val topMarginPx = with(density) {
            WIDGET_TOP_MARGIN_DP.dp.toPx()
        }
        val maxXPx = (constraints.maxWidth - bubbleSizePx - marginPx)
            .coerceAtLeast(marginPx)
        val maxYPx = (constraints.maxHeight - bubbleSizePx - marginPx)
            .coerceAtLeast(topMarginPx)

        // Resting spot = shared centre anchor.
        val restingX = widgetOffsetForCentre(
            anchor.first, constraints.maxWidth.toFloat(),
            bubbleSizePx, marginPx
        )
        val restingY = widgetOffsetForCentre(
            anchor.second, constraints.maxHeight.toFloat(),
            bubbleSizePx, marginPx, topMarginPx
        )
        val liveX = dragOffset?.first ?: restingX
        val liveY = dragOffset?.second ?: restingY
        val currentLiveX by rememberUpdatedState(liveX)
        val currentLiveY by rememberUpdatedState(liveY)
        val containerW = constraints.maxWidth.toFloat()
        val containerH = constraints.maxHeight.toFloat()

        val currentMaxX by rememberUpdatedState(maxXPx)
        val currentMaxY by rememberUpdatedState(maxYPx)
        // pointerInput(Unit) never restarts: geometry must be
        // updated-state or resize drags use the old container.
        val currentMargin by rememberUpdatedState(marginPx)
        val currentTopMargin by rememberUpdatedState(topMarginPx)
        val currentBubbleSizePx by rememberUpdatedState(bubbleSizePx)
        val currentContainerW by rememberUpdatedState(containerW)
        val currentContainerH by rememberUpdatedState(containerH)

        val accent = transferWidgetColor(colorIndex, customColorArgb)
        val surface = MaterialTheme.colorScheme.surfaceContainerHigh
        val face = phoneBubbleFace(summary)
        // Outer Box owns translation/size/gestures; the badge
        // is a sibling of the circular Surface (inside,
        // CircleShape would clip it), straddling the top-end
        // perimeter. Its 10dp overhang fits the 12dp widget
        // margin, so bubble + badge stay inside the window.
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = liveX
                    translationY = liveY
                }
                .size(bubbleSize)
                .focusable()
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription =
                        "Transfer widget bubble, " +
                            phoneStripHeadline(summary) +
                            ". Click to open Transfers. " +
                            "Right-click or long-press to hide."
                    onClick(label = "Open Transfers") {
                        currentOnTap(); true
                    }
                    customActions = listOf(
                        CustomAccessibilityAction(
                            "Hide transfer widget"
                        ) { currentOnHide(); true }
                    )
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val downEvent = awaitPointerEvent(
                                PointerEventPass.Initial
                            )
                            if (downEvent.type !=
                                PointerEventType.Press
                            ) {
                                continue
                            }
                            // Right-click hides the bubble (the
                            // strip has its hide button; settings
                            // text and the accessibility action
                            // say the same).
                            if (downEvent.buttons
                                    .isSecondaryPressed
                            ) {
                                downEvent.changes.forEach {
                                    it.consume()
                                }
                                currentOnHide()
                                continue
                            }
                            if (!downEvent.buttons
                                    .isPrimaryPressed
                            ) {
                                continue
                            }
                            val down = downEvent.changes.firstOrNull()
                                ?: continue
                            val grabX = down.position.x
                            val grabY = down.position.y
                            val startX = currentLiveX
                            val startY = currentLiveY
                            var liveOffsetX = startX
                            var liveOffsetY = startY
                            val tracker = WidgetDragTracker(grabX, grabY)
                            var released = false
                            var longPressed = false
                            // Long-press hides too; a drag or a
                            // release before the deadline cancels
                            // it, and the release after a long
                            // press never also opens Transfers.
                            val longPressJob = scope.launch {
                                kotlinx.coroutines.delay(550)
                                if (!released && !tracker.moved) {
                                    longPressed = true
                                    currentOnHide()
                                }
                            }
                            while (!released) {
                                val event = awaitPointerEvent(
                                    PointerEventPass.Initial
                                )
                                val change = event.changes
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
                                    bubbleDragging = true
                                    change.consume()
                                    // 1:1 tracking: the pointer
                                    // position is local to the
                                    // translated bubble, so the
                                    // screen position is rebuilt
                                    // before applying the delta.
                                    val slop = tracker.slopCompensation(
                                        change.position.x,
                                        change.position.y
                                    )
                                    liveOffsetX = dragOffsetFromLocal(
                                        start = startX,
                                        grabLocal = grabX,
                                        currentLocal = change.position.x,
                                        currentTranslation = liveOffsetX,
                                        min = currentMargin,
                                        max = currentMaxX,
                                        slopCompensation = slop.first
                                    )
                                    liveOffsetY = dragOffsetFromLocal(
                                        start = startY,
                                        grabLocal = grabY,
                                        currentLocal = change.position.y,
                                        currentTranslation = liveOffsetY,
                                        min = currentTopMargin,
                                        max = currentMaxY,
                                        slopCompensation = slop.second
                                    )
                                    dragOffset =
                                        liveOffsetX to liveOffsetY
                                }
                            }
                            when (tracker.finish(cancelled = !released)) {
                                WidgetDragOutcome.TAP -> {
                                    longPressJob.cancel()
                                    bubbleDragging = false
                                    dragOffset = null
                                    if (!longPressed) currentOnTap()
                                }
                                WidgetDragOutcome.PERSIST -> {
                                    longPressJob.cancel()
                                    bubbleDragging = false
                                    val settled =
                                        freeWidgetSettleOffset(
                                            liveOffsetX, liveOffsetY,
                                            currentBubbleSizePx,
                                            currentBubbleSizePx,
                                            currentContainerW,
                                            currentContainerH,
                                            currentMargin, currentTopMargin
                                        )
                                    currentOnAnchor(
                                        widgetCentreFraction(
                                            settled.first,
                                            currentBubbleSizePx,
                                            currentContainerW
                                        ) to widgetCentreFraction(
                                            settled.second,
                                            currentBubbleSizePx,
                                            currentContainerH
                                        )
                                    )
                                    dragOffset = null
                                }

                                WidgetDragOutcome.RESTORE -> {
                                    longPressJob.cancel()
                                    bubbleDragging = false
                                    dragOffset = null
                                }

                                WidgetDragOutcome.NONE ->
                                    longPressJob.cancel()
                            }
                        }
                    }
                }
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = CircleShape,
                color = surface,
                // No shadow while dragging (ghost/trail
                // source); graphicsLayer translation only.
                shadowElevation = widgetShadowElevationDp(
                    bubbleDragging, 6f
                ).dp
            ) {
                Box(Modifier.fillMaxSize()) {
                    val track = MaterialTheme.colorScheme.surfaceVariant
                    Canvas(
                        Modifier.fillMaxSize()
                            .padding(PhoneWidgetFace.RING_INSET_DP.dp)
                    ) {
                        val stroke = Stroke(
                            width = PhoneWidgetFace.RING_STROKE_DP.dp
                                .toPx(),
                            cap = StrokeCap.Round
                        )
                        drawArc(
                            color = track,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke
                        )
                        if (face == PhoneBubbleFace.COUNTS) {
                            drawArc(
                                color = accent,
                                startAngle = -90f,
                                sweepAngle = 360f *
                                    (summary.percent / 100f)
                                        .coerceIn(0f, 1f),
                                useCenter = false,
                                style = stroke
                            )
                        }
                    }
                    when (face) {
                        PhoneBubbleFace.TICK -> Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(PhoneWidgetFace.TICK_SIZE_DP.dp),
                            tint = accent
                        )
                        PhoneBubbleFace.PAUSED -> PhoneBubbleStatus(
                            icon = Icons.Filled.Pause,
                            text = "${summary.pausedCount} paused",
                            color = accent
                        )
                        PhoneBubbleFace.FAILED -> PhoneBubbleStatus(
                            icon = Icons.Filled.Warning,
                            text = "${summary.failedCount} failed",
                            color = MaterialTheme.colorScheme.error
                        )
                        PhoneBubbleFace.COUNTS ->
                            PhoneBubbleCounts(summary, accent)
                    }
                }
            }
            if (phoneBadgeCount(summary) > 0) {
                // A pill, not a fixed circle — width grows
                // with the label so the full number fits
                // whole, one line, never capped (phone form).
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .graphicsLayer {
                            translationX =
                                PhoneWidgetFace.BADGE_OVERHANG_DP.dp
                                    .toPx()
                            translationY =
                                -PhoneWidgetFace.BADGE_OVERHANG_DP.dp
                                    .toPx()
                        }
                        .wrapContentWidth(unbounded = true)
                        .height(PhoneWidgetFace.BADGE_HEIGHT_DP.dp)
                        .widthIn(
                            min = PhoneWidgetFace.BADGE_HEIGHT_DP.dp
                        )
                        .background(
                            surface, RoundedCornerShape(percent = 50)
                        )
                        .padding(PhoneWidgetFace.BADGE_BORDER_DP.dp)
                        .background(
                            accent, RoundedCornerShape(percent = 50)
                        )
                        .padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        // Uncapped, phone form: the full
                        // number, never "99+".
                        text = phoneBadgeCount(summary).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (accent.luminance() > 0.6f) {
                            androidx.compose.ui.graphics.Color.Black
                        } else {
                            transferWidgetContentColor(colorIndex)
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Paused/failed bubble centre: icon over one count line,
 * measured and shrunk as one column inside the ring
 * (phone form), so "1000 paused" stays whole.
 */
@Composable
private fun PhoneBubbleStatus(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: androidx.compose.ui.graphics.Color
) {
    val style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.Bold
    )
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val measured = textMeasurer.measure(
        text = AnnotatedString(text),
        style = style,
        maxLines = 1,
        softWrap = false
    )
    val textWidthDp = measured.size.width / density.density
    val textHeightDp = measured.size.height / density.density
    val totalHeight = 20f + 2f + textHeightDp
    val scale = phoneBubbleFitScale(
        listOf(
            20f to (-totalHeight / 2f + 10f),
            textWidthDp to
                (-totalHeight / 2f + 22f + textHeightDp / 2f)
        )
    )
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size((20f * scale).dp),
            tint = color
        )
        Text(
            text = text,
            style = style.copy(
                fontSize = style.fontSize * scale,
                lineHeight = style.lineHeight * scale
            ),
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(top = (2f * scale).dp)
        )
    }
}

private data class PhoneBubbleLine(
    val text: String,
    val style: androidx.compose.ui.text.TextStyle,
    val color: androidx.compose.ui.graphics.Color?,
    val icon: androidx.compose.ui.graphics.vector.ImageVector?,
    val iconSizeDp: Float,
    val iconTint: androidx.compose.ui.graphics.Color?
)

/**
 * Bubble count centre, phone form: direction arrow +
 * "done of total" (labelLarge Bold), "left - percent"
 * under it (labelSmall, onSurfaceVariant), measured and
 * fit-scaled inside the ring chord. Both directions
 * moving shows one line per direction plus percent.
 */
@Composable
private fun PhoneBubbleCounts(
    summary: TransferStripSummary,
    accent: androidx.compose.ui.graphics.Color
) {
    val secondary = MaterialTheme.colorScheme.secondary
    val subColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelLarge = MaterialTheme.typography.labelLarge
    val labelMedium = MaterialTheme.typography.labelMedium
    val labelSmall = MaterialTheme.typography.labelSmall
    val lines: List<PhoneBubbleLine> = when {
        summary.uploadingCount > 0 && summary.downloadingCount > 0 -> {
            val doneTotal = phoneDoneTotal(summary)
            listOf(
                PhoneBubbleLine(
                    text = if (doneTotal != null) {
                        "${doneTotal.first} of ${doneTotal.second}"
                    } else {
                        "Preparing…"
                    },
                    style = labelMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = null,
                    icon = Icons.Filled.ArrowUpward,
                    iconSizeDp = 11f,
                    iconTint = accent
                ),
                PhoneBubbleLine(
                    text = "${summary.downloadingCount} down",
                    style = labelMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = null,
                    icon = Icons.Filled.ArrowDownward,
                    iconSizeDp = 11f,
                    iconTint = secondary
                ),
                PhoneBubbleLine(
                    text = "${summary.percent}%",
                    style = labelSmall,
                    color = subColor,
                    icon = null, iconSizeDp = 0f, iconTint = null
                )
            )
        }
        else -> {
            val texts = phoneBubbleCountLines(summary)
            listOf(
                PhoneBubbleLine(
                    text = texts.first(),
                    style = labelLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = null,
                    icon = if (summary.downloadingCount > 0 &&
                        summary.uploadingCount == 0
                    ) {
                        Icons.Filled.ArrowDownward
                    } else {
                        Icons.Filled.ArrowUpward
                    },
                    iconSizeDp = 12f,
                    iconTint = if (summary.downloadingCount > 0 &&
                        summary.uploadingCount == 0
                    ) {
                        secondary
                    } else {
                        accent
                    }
                )
            ) + texts.drop(1).map { text ->
                PhoneBubbleLine(
                    text = text,
                    style = labelSmall,
                    color = subColor,
                    icon = null, iconSizeDp = 0f, iconTint = null
                )
            }
        }
    }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val measured = lines.map { line ->
        val result = textMeasurer.measure(
            text = AnnotatedString(line.text),
            style = line.style,
            maxLines = 1,
            softWrap = false
        )
        (result.size.width / density.density + line.iconSizeDp) to
            (result.size.height / density.density)
    }
    val totalHeight = measured.sumOf { it.second.toDouble() }.toFloat()
    var cursor = -totalHeight / 2f
    val fitLines = measured.map { (width, height) ->
        val centreOffset = cursor + height / 2f
        cursor += height
        width to centreOffset
    }
    val scale = phoneBubbleFitScale(fitLines)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            for (line in lines) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (line.icon != null) {
                        Icon(
                            line.icon,
                            contentDescription = null,
                            modifier = Modifier.size(
                                (line.iconSizeDp * scale)
                                    .coerceAtLeast(7f).dp
                            ),
                            tint = line.iconTint ?: accent
                        )
                    }
                    Text(
                        text = line.text,
                        style = line.style.copy(
                            fontSize = line.style.fontSize * scale,
                            lineHeight = line.style.lineHeight * scale
                        ),
                        color = line.color
                            ?: androidx.compose.ui.graphics.Color
                                .Unspecified,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
