package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.TransferByteTotals
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferWidgetStyle
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.bubble_cancel
import com.drdisagree.teledrive.resources.bubble_cancel_all
import com.drdisagree.teledrive.resources.bubble_close_panel
import com.drdisagree.teledrive.resources.bubble_hide
import com.drdisagree.teledrive.resources.bubble_open_transfers
import com.drdisagree.teledrive.resources.bubble_overall
import com.drdisagree.teledrive.resources.bubble_pause
import com.drdisagree.teledrive.resources.bubble_pause_all
import com.drdisagree.teledrive.resources.bubble_queue_waiting
import com.drdisagree.teledrive.resources.bubble_resume
import com.drdisagree.teledrive.resources.bubble_resume_all
import com.drdisagree.teledrive.resources.bubble_retrying
import com.drdisagree.teledrive.resources.bubble_show
import com.drdisagree.teledrive.resources.bubble_show_transfers
import com.drdisagree.teledrive.resources.bubble_stalled
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The transfer widget, rebuilt to the mobile/version-one behaviour
 * (2.1.5): tap opens a summary panel (never straight to Transfers,
 * never inside a player), overall percent includes the queue,
 * hide collapses to an edge tab, new work un-hides, and the bubble
 * drags live through graphicsLayer with the position persisted
 * exactly once on release.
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
    /** Fresh upload speed only (Island shows up and down apart). */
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

/** Which face the widget shows; panel and bubble never together. */
enum class WidgetFace {
    BUBBLE,
    PANEL,
    STRIP,
    STRIP_WITH_PANEL,
    EDGE_TAB
}

fun widgetFace(
    style: TransferWidgetStyle,
    hidden: Boolean,
    panelOpen: Boolean
): WidgetFace = when {
    hidden -> WidgetFace.EDGE_TAB
    style == TransferWidgetStyle.BUBBLE ->
        if (panelOpen) WidgetFace.PANEL else WidgetFace.BUBBLE

    else -> if (panelOpen) WidgetFace.STRIP_WITH_PANEL else WidgetFace.STRIP
}

/**
 * Panel rows in a stable order (createdAt, id) — never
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
    max: Float
): Float = (start + (currentLocal + currentTranslation) - (grabLocal + start))
    .coerceIn(min, max.coerceAtLeast(min))

/** Where the bubble docks on release: the nearer side edge.
 * Kept only for old tests/callers; 2.1.10 free position does
 * not snap (see [freeWidgetOffset]). */
fun bubbleSnapTargetX(offset: Float, margin: Float, max: Float): Float =
    if (offset < (margin + max) / 2f) margin else max.coerceAtLeast(margin)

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
    return parts[0].coerceIn(0f, 1f) to parts[1].coerceIn(0f, 1f)
}


/**
 * One widget, one anchor (2.1.12): strip, Show pill, bubble
 * and panel are faces of a single widget sharing a CENTRE
 * anchor (fractions of the container). Hiding/showing/panel
 * therefore never jumps to another face's old spot: each
 * face centres itself on the same anchor, clamped on screen.
 * On drag end the face snaps to the nearest edge (animated
 * by the caller) so it never parks mid-screen over controls.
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
    margin: Float
): Float {
    val max = (container - size - margin).coerceAtLeast(margin)
    return (centreFraction.coerceIn(0f, 1f) * container - size / 2f)
        .coerceIn(margin, max)
}

/** Snapped top-left offset: nearest edge wins, other axis clamped. */
fun snapWidgetOffsetToNearestEdge(
    offsetX: Float,
    offsetY: Float,
    width: Float,
    height: Float,
    containerWidth: Float,
    containerHeight: Float,
    margin: Float
): Pair<Float, Float> {
    val maxX = (containerWidth - width - margin)
        .coerceAtLeast(margin)
    val maxY = (containerHeight - height - margin)
        .coerceAtLeast(margin)
    val centreX = offsetX + width / 2f
    val centreY = offsetY + height / 2f
    val distances = listOf(
        centreX, containerWidth - centreX,
        centreY, containerHeight - centreY
    )
    return when (distances.indices.minByOrNull { distances[it] }) {
        0 -> margin to offsetY.coerceIn(margin, maxY)
        1 -> maxX to offsetY.coerceIn(margin, maxY)
        2 -> offsetX.coerceIn(margin, maxX) to margin
        else -> offsetX.coerceIn(margin, maxX) to maxY
    }
}

/**
 * Release position (Q4 drag): clamp inside the content rect,
 * snap to an edge only when dropped within [snapWithinPx] of
 * it (24 dp at the call site) — a widget dropped mid-screen
 * rests where it was dropped instead of jumping to the nearest
 * edge. Each axis snaps independently.
 */
fun settleWidgetOffset(
    offsetX: Float,
    offsetY: Float,
    width: Float,
    height: Float,
    containerWidth: Float,
    containerHeight: Float,
    margin: Float,
    snapWithinPx: Float
): Pair<Float, Float> {
    val maxX = (containerWidth - width - margin).coerceAtLeast(margin)
    val maxY = (containerHeight - height - margin).coerceAtLeast(margin)
    var x = offsetX.coerceIn(margin, maxX)
    var y = offsetY.coerceIn(margin, maxY)
    if (x - margin <= snapWithinPx) x = margin
    if (maxX - x <= snapWithinPx) x = maxX
    if (y - margin <= snapWithinPx) y = margin
    if (maxY - y <= snapWithinPx) y = maxY
    return x to y
}

fun encodeWidgetAnchor(centreX: Float, centreY: Float): String =
    "${centreX.coerceIn(0f, 1f)},${centreY.coerceIn(0f, 1f)}"

/**
 * Legacy migration to the single anchor: the anchor key
 * itself first, then the old strip/show/bubble positions,
 * then the old bottom-strip fraction. Legacy values were
 * travel-range fractions; treating them as centre fractions
 * is approximate for one restart, then the first drag/snap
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
        ?: (stripXFraction.coerceIn(0f, 1f) to 1f)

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
    userMoved: Boolean
): Pair<Float, Float>? {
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
 * of the travel range, anywhere along the bottom, NO snap to a
 * side (the bubble keeps its side snap; the strip does not).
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
 * Idle form (slice 9, D29 decision): the widget is always visible
 * on shell routes, small and out of the way while nothing moves —
 * compact bubble / compact strip — and full-size while work runs
 * or the panel is open. Failed-only still counts as idle; its
 * count rides on the compact form.
 */
fun widgetIdleCompact(
    summary: TransferStripSummary,
    panelOpen: Boolean
): Boolean = !panelOpen && !summary.visible

internal data class TransferWidgetData(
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
        // lists only fill the panel and never feed a count.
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
 * The floating transfer widget in the user's chosen shape: bottom
 * strip or draggable bubble. The host gates it to shell routes
 * (see [transferWidgetVisible]). It is always visible there
 * (slice 9, D29 decision, Android parity): full-size while work
 * exists, a small compact form while idle that stays out of the
 * way of controls, tap opens the summary panel, hide leaves a
 * visible Show tab, and new work un-hides. One widget only — the
 * Appearance settings show this live one, no preview duplicate.
 */
@Composable
fun TransferWidget(
    style: TransferWidgetStyle,
    colorIndex: Int,
    position: String,
    customColorArgb: Int = 0,
    onPositionChange: (String) -> Unit,
    stripXFraction: Float = 1f,
    onStripXFractionChange: (Float) -> Unit = {},
    showTabPosition: String = "",
    onShowTabPositionChange: (String) -> Unit = {},
    hidden: Boolean = false,
    onHiddenChange: (Boolean) -> Unit = {},
    stripPosition: String = "",
    onStripPositionChange: (String) -> Unit = {},
    /** Single shared centre anchor (2.1.12); legacy positions
     *  above are migration inputs only. */
    anchorPosition: String = "",
    onAnchorPositionChange: (String) -> Unit = {},
    onOpenTransfers: () -> Unit,
    /**
     * Width of the shell sidebar the widget must never draw over
     * (2026-12-24: the Show pill clamped only to the full-shell
     * container, so its left anchor legitimately sat on the
     * sidebar). Every face's anchor/drag/snap maths runs inside
     * the inset container, so no face can cross into it.
     */
    leftInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
    transferRepository: TransferRepository = koinInject()
) {
    val honesty = remember { TransferSessionHonesty() }
    val data = rememberTransferWidgetData(transferRepository, honesty)
    val summary = data.summary
    // Hidden state is the persisted preference (2.1.11):
    // permanent across restart, navigation and any app
    // behaviour until the user clicks Show. No effect in this
    // widget may clear it — new work included.
    var panelOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // One shared centre anchor for every face (2.1.12):
    // strip, Show, bubble and panel centre on it, so hide/
    // show/panel never jump between old per-face spots.
    // Local resting state owns the spot; persisted emissions
    // are adopted only while resting (prefs-echo guard), and
    // exactly one key is written (onAnchorPositionChange).
    var anchor by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var lastPersistedAnchor by remember { mutableStateOf<String?>(null) }
    var userMovedAnchor by remember { mutableStateOf(false) }
    LaunchedEffect(
        anchorPosition, stripPosition, showTabPosition,
        position, stripXFraction
    ) {
        anchor = if (anchor == null) {
            migrateWidgetAnchor(
                anchorPosition, stripPosition, showTabPosition,
                position, stripXFraction
            )
        } else {
            widgetAnchorOnPersistedEmission(
                anchor, lastPersistedAnchor,
                anchorPosition, userMovedAnchor
            )
        }
    }
    fun persistAnchor(centre: Pair<Float, Float>) {
        anchor = centre
        userMovedAnchor = true
        val encoded = encodeWidgetAnchor(centre.first, centre.second)
        lastPersistedAnchor = encoded
        onAnchorPositionChange(encoded)
    }
    val effectiveAnchor = anchor ?: (1f to 1f)
    // Live strip drag offset in px; null = resting at anchor.
    var stripDragOffsetPx by remember { mutableStateOf<Float?>(null) }
    var stripDragOffsetYPx by remember { mutableStateOf<Float?>(null) }
    var stripColumnWidthPx by remember { mutableFloatStateOf(0f) }
    var stripColumnHeightPx by remember { mutableFloatStateOf(0f) }
    var panelWidthPx by remember { mutableFloatStateOf(0f) }
    var panelHeightPx by remember { mutableFloatStateOf(0f) }

    val compactIdle = widgetIdleCompact(summary, panelOpen)

    BoxWithConstraints(modifier = modifier.padding(start = leftInset)) {
        when (widgetFace(style, hidden, panelOpen)) {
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
                    compactIdle = compactIdle,
                    colorIndex = colorIndex,
                    customColorArgb = customColorArgb,
                    anchor = effectiveAnchor,
                    onTap = { panelOpen = true },
                    onAnchorChange = { persistAnchor(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            WidgetFace.PANEL -> {
                val density = LocalDensity.current
                val marginPx = with(density) { 12.dp.toPx() }
                val panelOffsetX = widgetOffsetForCentre(
                    effectiveAnchor.first,
                    constraints.maxWidth.toFloat(),
                    panelWidthPx, marginPx
                )
                val panelOffsetY = widgetOffsetForCentre(
                    effectiveAnchor.second,
                    constraints.maxHeight.toFloat(),
                    panelHeightPx, marginPx
                )
                TransferPanel(
                    data = data,
                    colorIndex = colorIndex,
                    customColorArgb = customColorArgb,
                    onClose = { panelOpen = false },
                    onHide = {
                        // Panel state stands: Show restores the
                        // exact face he hid, in one tap.
                        if (widgetHideAllowed(summary.activeCount)) {
                            onHiddenChange(true)
                        }
                    },
                    onOpenTransfers = {
                        panelOpen = false
                        onOpenTransfers()
                    },
                    transferRepository = transferRepository,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .onSizeChanged {
                            panelWidthPx = it.width.toFloat()
                            panelHeightPx = it.height.toFloat()
                        }
                        .graphicsLayer {
                            translationX = panelOffsetX
                            translationY = panelOffsetY
                        }
                )
            }

            WidgetFace.STRIP, WidgetFace.STRIP_WITH_PANEL -> {
                // Anywhere in the window like the bubble
                // (2.1.11): drag/snap/place the strip freely,
                // clamped fully inside with margin, position
                // persisted as x/y fractions across restart.
                // Legacy installs rest at the bottom fraction.
                val density = LocalDensity.current
                val marginPx = with(density) { 12.dp.toPx() }
                val containerWidthPx = constraints.maxWidth.toFloat()
                val containerHeightPx =
                    constraints.maxHeight.toFloat()
                val maxOffsetPx = (containerWidthPx -
                    stripColumnWidthPx - marginPx)
                    .coerceAtLeast(marginPx)
                val maxOffsetYPx = (containerHeightPx -
                    stripColumnHeightPx - marginPx)
                    .coerceAtLeast(marginPx)
                val restingOffsetPx = widgetOffsetForCentre(
                    effectiveAnchor.first, containerWidthPx,
                    stripColumnWidthPx, marginPx
                )
                val restingOffsetYPx = widgetOffsetForCentre(
                    effectiveAnchor.second, containerHeightPx,
                    stripColumnHeightPx, marginPx
                )
                val liveOffsetPx = stripDragOffsetPx?.let {
                    clampStripOffset(
                        it, marginPx, containerWidthPx,
                        stripColumnWidthPx
                    )
                } ?: restingOffsetPx
                val liveOffsetYPx = stripDragOffsetYPx?.let {
                    clampStripOffset(
                        it, marginPx, containerHeightPx,
                        stripColumnHeightPx
                    )
                } ?: restingOffsetYPx
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .onSizeChanged {
                            stripColumnWidthPx = it.width.toFloat()
                            stripColumnHeightPx =
                                it.height.toFloat()
                        }
                        .graphicsLayer {
                            translationX = liveOffsetPx
                            translationY = liveOffsetYPx
                        },
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (panelOpen) {
                        TransferPanel(
                            data = data,
                            colorIndex = colorIndex,
                            customColorArgb = customColorArgb,
                            onClose = { panelOpen = false },
                            onHide = {
                                if (widgetHideAllowed(
                                        summary.activeCount
                                    )
                                ) {
                                    onHiddenChange(true)
                                }
                            },
                            onOpenTransfers = {
                                panelOpen = false
                                onOpenTransfers()
                            },
                            transferRepository = transferRepository
                        )
                    }
                    TransferStrip(
                        summary = summary,
                        compactIdle = compactIdle,
                        colorIndex = colorIndex,
                        customColorArgb = customColorArgb,
                        onTap = { panelOpen = !panelOpen },
                        onHide = {
                            if (widgetHideAllowed(summary.activeCount)) {
                                onHiddenChange(true)
                            }
                        },
                        currentOffsetPx = liveOffsetPx,
                        currentOffsetYPx = liveOffsetYPx,
                        marginPx = marginPx,
                        maxOffsetPx = maxOffsetPx,
                        maxOffsetYPx = maxOffsetYPx,
                        onDragOffset = { offsetX, offsetY ->
                            stripDragOffsetPx = offsetX
                            stripDragOffsetYPx = offsetY
                        },
                        onDragEnd = { offsetX, offsetY ->
                            // Snap to nearest edge, animated,
                            // then persist the shared centre
                            // anchor once (single key).
                            val snapped =
                                snapWidgetOffsetToNearestEdge(
                                    offsetX, offsetY,
                                    stripColumnWidthPx,
                                    stripColumnHeightPx,
                                    containerWidthPx,
                                    containerHeightPx,
                                    marginPx
                                )
                            scope.launch {
                                val animX = Animatable(offsetX)
                                val animY = Animatable(offsetY)
                                launch {
                                    animX.animateTo(
                                        snapped.first,
                                        tween(
                                            180,
                                            easing =
                                                FastOutSlowInEasing
                                        )
                                    ) {
                                        stripDragOffsetPx = value
                                    }
                                }
                                animY.animateTo(
                                    snapped.second,
                                    tween(
                                        180,
                                        easing = FastOutSlowInEasing
                                    )
                                ) {
                                    stripDragOffsetYPx = value
                                }
                                persistAnchor(
                                    widgetCentreFraction(
                                        snapped.first,
                                        stripColumnWidthPx,
                                        containerWidthPx
                                    ) to widgetCentreFraction(
                                        snapped.second,
                                        stripColumnHeightPx,
                                        containerHeightPx
                                    )
                                )
                                stripDragOffsetPx = null
                                stripDragOffsetYPx = null
                            }
                        },
                        onDragCancel = {
                            stripDragOffsetPx = null
                            stripDragOffsetYPx = null
                        },
                        onPauseAll = {
                            scope.launch { transferRepository.pauseAll() }
                        },
                        onResumeAll = {
                            scope.launch { transferRepository.resumeAll() }
                        },
                        onCancelAll = {
                            scope.launch { transferRepository.cancelAll() }
                        }
                    )
                }
            }
        }
    }
}

/**
 * Hide collapses to this Show pill; tap restores (two-way).
 * Same widget, same centre anchor as the strip (2.1.12):
 * it appears centred where the strip was, drags 1:1, snaps
 * to the nearest edge on release (animated), and Show
 * reopens the strip at that same anchor.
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
    val count = summary.activeCount + summary.pausedCount
    val density = LocalDensity.current
    val currentOnRestore by rememberUpdatedState(onRestore)
    val currentOnAnchor by rememberUpdatedState(onAnchorChange)
    val scope = rememberCoroutineScope()
    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var tabHeightPx by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragOffset by remember {
        mutableStateOf<Pair<Float, Float>?>(null)
    }
    BoxWithConstraints(modifier = modifier) {
        val marginPx = with(density) { 12.dp.toPx() }
        val containerW = constraints.maxWidth.toFloat()
        val containerH = constraints.maxHeight.toFloat()
        val widthPx = if (tabWidthPx > 0f) {
            tabWidthPx
        } else {
            with(density) { 92.dp.toPx() }
        }
        val heightPx = if (tabHeightPx > 0f) {
            tabHeightPx
        } else {
            with(density) { 48.dp.toPx() }
        }
        val maxXPx = (containerW - widthPx - marginPx)
            .coerceAtLeast(marginPx)
        val maxYPx = (containerH - heightPx - marginPx)
            .coerceAtLeast(marginPx)
        val restingX = widgetOffsetForCentre(
            anchor.first, containerW, widthPx, marginPx
        )
        val restingY = widgetOffsetForCentre(
            anchor.second, containerH, heightPx, marginPx
        )
        val liveX = dragOffset?.first ?: restingX
        val liveY = dragOffset?.second ?: restingY
        val currentMaxX by rememberUpdatedState(maxXPx)
        val currentMaxY by rememberUpdatedState(maxYPx)
        val currentLiveX by rememberUpdatedState(liveX)
        val currentLiveY by rememberUpdatedState(liveY)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = transferWidgetColor(colorIndex, customColorArgb),
            contentColor = transferWidgetContentColor(colorIndex),
            shadowElevation = if (dragging) 0.dp else 6.dp,
            modifier = Modifier
                .onSizeChanged {
                    tabWidthPx = it.width.toFloat()
                    tabHeightPx = it.height.toFloat()
                }
                .graphicsLayer {
                    translationX = liveX
                    translationY = liveY
                }
                .widthIn(min = 76.dp)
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
                                    liveOffsetX =
                                        dragOffsetFromLocal(
                                            start = startX,
                                            grabLocal = grabX,
                                            currentLocal =
                                                change.position.x,
                                            currentTranslation =
                                                liveOffsetX,
                                            min = marginPx,
                                            max = currentMaxX
                                        )
                                    liveOffsetY =
                                        dragOffsetFromLocal(
                                            start = startY,
                                            grabLocal = grabY,
                                            currentLocal =
                                                change.position.y,
                                            currentTranslation =
                                                liveOffsetY,
                                            min = marginPx,
                                            max = currentMaxY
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
                                    val snapped =
                                        snapWidgetOffsetToNearestEdge(
                                            liveOffsetX, liveOffsetY,
                                            widthPx, heightPx,
                                            containerW, containerH,
                                            marginPx
                                        )
                                    scope.launch {
                                        val animX =
                                            Animatable(liveOffsetX)
                                        val animY =
                                            Animatable(liveOffsetY)
                                        launch {
                                            animX.animateTo(
                                                snapped.first,
                                                tween(
                                                    180,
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
                                                180,
                                                easing =
                                                    FastOutSlowInEasing
                                            )
                                        ) {
                                            dragOffset =
                                                (dragOffset?.first
                                                    ?: snapped.first) to
                                                    value
                                        }
                                        currentOnAnchor(
                                            widgetCentreFraction(
                                                snapped.first,
                                                widthPx, containerW
                                            ) to widgetCentreFraction(
                                                snapped.second,
                                                heightPx, containerH
                                            )
                                        )
                                        dragOffset = null
                                    }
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
                modifier = Modifier.padding(
                    start = 12.dp, end = 10.dp,
                    top = 12.dp, bottom = 12.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Filled.SwapVert,
                    contentDescription =
                        stringResource(Res.string.bubble_show),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (count > 0) "Show · $count" else "Show",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * The mobile summary panel: overall percent (queue included),
 * queue totals on one line, per-transfer rows with their own
 * controls, pause/resume/cancel all, Hide, and a full-width
 * Open Transfers button.
 */
@Composable
private fun TransferPanel(
    data: TransferWidgetData,
    colorIndex: Int,
    customColorArgb: Int,
    onClose: () -> Unit,
    onHide: () -> Unit,
    onOpenTransfers: () -> Unit,
    transferRepository: TransferRepository,
    modifier: Modifier = Modifier
) {
    val summary = data.summary
    val scope = rememberCoroutineScope()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 10.dp,
        modifier = modifier.widthIn(min = 320.dp, max = 400.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transferHeadline(summary),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = when {
                            summary.totalBytes > 0 ->
                                "${summary.percent}% " +
                                    stringResource(Res.string.bubble_overall) +
                                    " · " +
                                    Formatters.bytes(summary.transferredBytes) +
                                    " of " +
                                    Formatters.bytes(summary.totalBytes) +
                                    if (summary.speedBytesPerSecond > 0) {
                                        " · " + Formatters.speed(
                                            summary.speedBytesPerSecond
                                        )
                                    } else {
                                        ""
                                    }

                            else -> idleSummaryLine(summary)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TooltipIconButton(
                    onClick = onClose,
                    tooltip = stringResource(Res.string.bubble_close_panel)
                ) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription =
                            stringResource(Res.string.bubble_close_panel)
                    )
                }
            }
            if (summary.totalBytes > 0) {
                LinearProgressIndicator(
                    progress = { summary.percent / 100f },
                    color = transferWidgetColor(colorIndex, customColorArgb),
                    // No stop dot: at 0% it sat at the track end
                    // like progress that had not happened.
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth()
                )
            }
            // Queue totals, one line, ellipsis (mobile lesson: a
            // wrapped totals line reshaped the whole panel).
            Text(
                text = buildString {
                    if (summary.queuedCount > 0) {
                        append(
                            stringResource(
                                Res.string.bubble_queue_waiting,
                                summary.queuedCount
                            )
                        )
                    }
                    if (summary.uploadedBytes > 0 ||
                        summary.downloadedBytes > 0
                    ) {
                        if (isNotEmpty()) append(" · ")
                        append("↑ ")
                        append(Formatters.bytes(summary.uploadedBytes))
                        append(" · ↓ ")
                        append(Formatters.bytes(summary.downloadedBytes))
                    }
                    if (summary.retryingCount > 0) {
                        if (isNotEmpty()) append(" · ")
                        append(
                            stringResource(
                                Res.string.bubble_retrying,
                                summary.retryingCount
                            )
                        )
                    } else if (summary.stalledCount > 0) {
                        if (isNotEmpty()) append(" · ")
                        append(stringResource(Res.string.bubble_stalled))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (data.rows.isNotEmpty()) {
                HorizontalDivider()
                LazyColumn(
                    modifier = Modifier.heightIn(max = 264.dp)
                ) {
                    items(data.rows, key = { it.id }) { task ->
                        PanelRow(
                            task = task,
                            onPause = {
                                scope.launch {
                                    transferRepository.pause(task.id)
                                }
                            },
                            onResume = {
                                scope.launch {
                                    transferRepository.resume(task.id)
                                }
                            },
                            onCancel = {
                                scope.launch {
                                    transferRepository.cancel(task.id)
                                }
                            }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (summary.activeCount > 0) {
                    TextButton(onClick = {
                        scope.launch { transferRepository.pauseAll() }
                    }) {
                        Text(stringResource(Res.string.bubble_pause_all))
                    }
                }
                if (summary.pausedCount > 0) {
                    TextButton(onClick = {
                        scope.launch { transferRepository.resumeAll() }
                    }) {
                        Text(stringResource(Res.string.bubble_resume_all))
                    }
                }
                if (summary.visible) {
                    TextButton(onClick = {
                        scope.launch { transferRepository.cancelAll() }
                    }) {
                        Text(stringResource(Res.string.bubble_cancel_all))
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onHide,
                    enabled = widgetHideAllowed(summary.activeCount)
                ) {
                    Text(stringResource(Res.string.bubble_hide))
                }
            }
            Button(onClick = onOpenTransfers, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.bubble_open_transfers))
            }
        }
    }
}

@Composable
private fun PanelRow(
    task: TransferTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (task.type.isIncoming) {
                Icons.Filled.ArrowDownward
            } else {
                Icons.Filled.ArrowUpward
            },
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.displayName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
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

                    TransferState.QUEUED -> "Queued · " +
                        Formatters.bytes(task.sizeBytes)

                    TransferState.PAUSED -> "Paused · " +
                        "${(task.progress * 100).toInt()}%"

                    else -> task.state.name.lowercase()
                        .replaceFirstChar { it.uppercase() }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        when (task.state) {
            TransferState.RUNNING -> TooltipIconButton(
                onClick = onPause,
                tooltip = stringResource(Res.string.bubble_pause)
            ) {
                Icon(
                    Icons.Filled.Pause,
                    contentDescription = stringResource(Res.string.bubble_pause)
                )
            }

            TransferState.PAUSED -> TooltipIconButton(
                onClick = onResume,
                tooltip = stringResource(Res.string.bubble_resume)
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = stringResource(Res.string.bubble_resume)
                )
            }

            else -> Unit
        }
        TooltipIconButton(
            onClick = onCancel,
            tooltip = stringResource(Res.string.bubble_cancel)
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(Res.string.bubble_cancel)
            )
        }
    }
}

/**
 * The bottom strip: overall percent once, queue line, all-controls,
 * hide to the edge tab. Tap opens the panel; drag docks it to the
 * left or right bottom corner instead of sitting fixed over
 * content (2.1.4: "not draggable and it sits there all the time").
 */
@Composable
private fun TransferStrip(
    summary: TransferStripSummary,
    compactIdle: Boolean = false,
    colorIndex: Int,
    customColorArgb: Int,
    onTap: () -> Unit,
    onHide: () -> Unit,
    currentOffsetPx: Float,
    currentOffsetYPx: Float,
    marginPx: Float,
    maxOffsetPx: Float,
    maxOffsetYPx: Float,
    onDragOffset: (Float, Float) -> Unit,
    onDragEnd: (Float, Float) -> Unit,
    onDragCancel: () -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onCancelAll: () -> Unit
) {
    val content = transferWidgetContentColor(colorIndex)
    val muted = content.copy(alpha = 0.82f)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOffset by rememberUpdatedState(currentOffsetPx)
    val currentOffsetY by rememberUpdatedState(currentOffsetYPx)
    val currentMargin by rememberUpdatedState(marginPx)
    val currentMaxOffset by rememberUpdatedState(maxOffsetPx)
    val currentMaxOffsetY by rememberUpdatedState(maxOffsetYPx)
    val currentOnDragOffset by rememberUpdatedState(onDragOffset)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = transferWidgetColor(colorIndex, customColorArgb),
        contentColor = content,
        shadowElevation = 8.dp,
        modifier = Modifier
            // Idle strip is small and out of the way; full width
            // only while work runs (bottom-strip behaviour itself
            // — dock, tap-for-panel, hide — is unchanged).
            .widthIn(
                min = if (compactIdle) 208.dp else 300.dp,
                max = if (compactIdle) 320.dp else 440.dp
            )
            // Drag from the WHOLE strip body (2.1.9), observed in
            // the Initial pass so the buttons inside stay buttons:
            // a press that never passes slop is left for the
            // tap/click handling; a real drag consumes and moves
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
                                released = true
                                break
                            }
                            if (tracker.move(
                                    change.position.x,
                                    change.position.y
                                )
                            ) {
                                change.consume()
                                liveOffset = dragOffsetFromLocal(
                                    start = startOffset,
                                    grabLocal = down.position.x,
                                    currentLocal = change.position.x,
                                    currentTranslation = liveOffset,
                                    min = currentMargin,
                                    max = currentMaxOffset
                                )
                                liveOffsetY = dragOffsetFromLocal(
                                    start = startOffsetY,
                                    grabLocal = down.position.y,
                                    currentLocal = change.position.y,
                                    currentTranslation = liveOffsetY,
                                    min = currentMargin,
                                    max = currentMaxOffsetY
                                )
                                currentOnDragOffset(
                                    liveOffset, liveOffsetY
                                )
                            }
                        }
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
        Column(
            modifier = Modifier
                .clickable(
                    interactionSource = remember {
                        MutableInteractionSource()
                    },
                    indication = null,
                    role = Role.Button,
                    onClick = { currentOnTap() }
                )
                .padding(
                    start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp
                )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            when {
                                summary.movingDownloadingCount > 0 &&
                                    summary.movingUploadingCount == 0 ->
                                    Icons.Filled.ArrowDownward

                                summary.movingUploadingCount > 0 &&
                                    summary.movingDownloadingCount == 0 ->
                                    Icons.Filled.ArrowUpward

                                else -> Icons.Filled.SwapVert
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = content
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = transferHeadline(summary),
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (summary.totalBytes > 0) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                // The overall percent, once (2.1.2
                                // showed it twice: "27%·%").
                                text = "${summary.percent}%",
                                style = MaterialTheme.typography.titleSmall,
                                color = muted
                            )
                        }
                    }
                    Text(
                        text = when {
                            summary.stageLabel != null &&
                                summary.speedBytesPerSecond <= 0 ->
                                summary.stageLabel + " · " +
                                    Formatters.bytes(summary.transferredBytes) +
                                    " of " +
                                    Formatters.bytes(summary.totalBytes) +
                                    if (summary.queuedCount > 0) {
                                        " · ${summary.queuedCount} waiting"
                                    } else {
                                        ""
                                    }

                            summary.totalBytes > 0 ->
                                Formatters.bytes(summary.transferredBytes) +
                                    " of " +
                                    Formatters.bytes(summary.totalBytes) +
                                    if (summary.speedBytesPerSecond > 0) {
                                        " · " + Formatters.speed(
                                            summary.speedBytesPerSecond
                                        )
                                    } else {
                                        ""
                                    } +
                                    if (summary.preparingCount > 0 &&
                                        summary.movingCount > 0
                                    ) {
                                        " · " + summary.preparingCount +
                                            " preparing"
                                    } else {
                                        ""
                                    }

                            summary.queuedCount > 0 -> stringResource(
                                Res.string.bubble_queue_waiting,
                                summary.queuedCount
                            )

                            summary.pausedCount > 0 ->
                                "${summary.pausedCount} paused"

                            else -> idleSummaryLine(summary)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (summary.retryingCount > 0) {
                        Text(
                            text = stringResource(
                                Res.string.bubble_retrying,
                                summary.retryingCount
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = muted
                        )
                    } else if (summary.stalledCount > 0) {
                        Text(
                            text = stringResource(Res.string.bubble_stalled),
                            style = MaterialTheme.typography.bodySmall,
                            color = muted
                        )
                    }
                    if (summary.queuedCount > 0 &&
                        summary.runningCount > 0
                    ) {
                        Text(
                            text = stringResource(
                                Res.string.bubble_queue_waiting,
                                summary.queuedCount
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = muted
                        )
                    }
                }
                if (summary.activeCount > 0) {
                    TooltipIconButton(
                        onClick = onPauseAll,
                        tooltip = stringResource(Res.string.bubble_pause_all)
                    ) {
                        Icon(
                            Icons.Filled.Pause,
                            contentDescription =
                                stringResource(Res.string.bubble_pause_all)
                        )
                    }
                }
                if (summary.pausedCount > 0) {
                    TooltipIconButton(
                        onClick = onResumeAll,
                        tooltip = stringResource(Res.string.bubble_resume_all)
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription =
                                stringResource(Res.string.bubble_resume_all)
                        )
                    }
                }
                if (summary.visible) {
                    TooltipIconButton(
                        onClick = onCancelAll,
                        tooltip = stringResource(Res.string.bubble_cancel_all)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription =
                                stringResource(Res.string.bubble_cancel_all)
                        )
                    }
                }
                TooltipIconButton(
                    onClick = onHide,
                    tooltip = stringResource(Res.string.bubble_hide),
                    enabled = widgetHideAllowed(summary.activeCount)
                ) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription =
                            stringResource(Res.string.bubble_hide)
                    )
                }
            }
            if (summary.totalBytes > 0) {
                LinearProgressIndicator(
                    progress = { summary.percent / 100f },
                    color = content,
                    trackColor = content.copy(alpha = 0.28f),
                    drawStopIndicator = {},
                    modifier = Modifier
                        .padding(end = 10.dp, top = 8.dp)
                        .fillMaxWidth()
                )
            }
        }
    }
}

/**
 * The draggable bubble. Position is pixel state applied through
 * graphicsLayer translation only — no relayout or redraw of the
 * tree per mouse-move (the old Modifier.offset Dp state did both,
 * which is why it "behaved very badly"). Clamping is a display
 * value; the stored position is written exactly once, on release.
 */
@Composable
private fun TransferBubble(
    summary: TransferStripSummary,
    compactIdle: Boolean = false,
    colorIndex: Int,
    customColorArgb: Int,
    anchor: Pair<Float, Float>,
    onTap: () -> Unit,
    onAnchorChange: (Pair<Float, Float>) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val idle = !summary.visible
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnAnchor by rememberUpdatedState(onAnchorChange)
    var dragOffset by remember {
        mutableStateOf<Pair<Float, Float>?>(null)
    }
    val scope = rememberCoroutineScope()
    var snapJob by remember { mutableStateOf<Job?>(null) }
    var bubbleDragging by remember { mutableStateOf(false) }
    // Idle bubble is small and out of the way; full circle while
    // work runs. Docked edges stay docked across the size change.
    val bubbleSize = if (compactIdle) 56.dp else 88.dp

    BoxWithConstraints(modifier = modifier) {
        val bubbleSizePx = with(density) { bubbleSize.toPx() }
        val marginPx = with(density) { 12.dp.toPx() }
        val maxXPx = (constraints.maxWidth - bubbleSizePx - marginPx)
            .coerceAtLeast(marginPx)
        val maxYPx = (constraints.maxHeight - bubbleSizePx - marginPx)
            .coerceAtLeast(marginPx)

        // Resting spot = shared centre anchor (2.1.12).
        val restingX = widgetOffsetForCentre(
            anchor.first, constraints.maxWidth.toFloat(),
            bubbleSizePx, marginPx
        )
        val restingY = widgetOffsetForCentre(
            anchor.second, constraints.maxHeight.toFloat(),
            bubbleSizePx, marginPx
        )
        val liveX = dragOffset?.first ?: restingX
        val liveY = dragOffset?.second ?: restingY
        val currentLiveX by rememberUpdatedState(liveX)
        val currentLiveY by rememberUpdatedState(liveY)
        val containerW = constraints.maxWidth.toFloat()
        val containerH = constraints.maxHeight.toFloat()

        val currentMaxX by rememberUpdatedState(maxXPx)
        val currentMaxY by rememberUpdatedState(maxYPx)

        Surface(
            shape = CircleShape,
            color = transferWidgetColor(colorIndex, customColorArgb),
            contentColor = transferWidgetContentColor(colorIndex),
            // No shadow while dragging (ghost/trail source);
            // graphicsLayer translation only, one layer.
            shadowElevation = if (bubbleDragging) 0.dp else 8.dp,
            modifier = Modifier
                .graphicsLayer {
                    translationX = liveX
                    translationY = liveY
                    alpha = if (idle) 0.92f else 1f
                }
                .size(bubbleSize)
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
                            // A grab mid-snap takes over instantly.
                            snapJob?.cancel()
                            snapJob = null
                            val grabX = down.position.x
                            val grabY = down.position.y
                            val startX = currentLiveX
                            val startY = currentLiveY
                            var liveOffsetX = startX
                            var liveOffsetY = startY
                            val tracker = WidgetDragTracker(grabX, grabY)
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
                                    bubbleDragging = true
                                    change.consume()
                                    // 1:1 tracking (slice 9): the
                                    // pointer position is local to
                                    // the translated bubble, so the
                                    // screen position is rebuilt
                                    // before applying the delta.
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
                                    dragOffset =
                                        liveOffsetX to liveOffsetY
                                }
                            }
                            when (tracker.finish(cancelled = !released)) {
                                WidgetDragOutcome.TAP -> {
                                    bubbleDragging = false
                                    dragOffset = null
                                    currentOnTap()
                                }
                                WidgetDragOutcome.PERSIST -> {
                                    bubbleDragging = false
                                    val snapped =
                                        snapWidgetOffsetToNearestEdge(
                                            liveOffsetX, liveOffsetY,
                                            bubbleSizePx, bubbleSizePx,
                                            containerW, containerH,
                                            marginPx
                                        )
                                    snapJob = scope.launch {
                                        val animX =
                                            Animatable(liveOffsetX)
                                        val animY =
                                            Animatable(liveOffsetY)
                                        launch {
                                            animX.animateTo(
                                                snapped.first,
                                                tween(
                                                    180,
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
                                                180,
                                                easing =
                                                    FastOutSlowInEasing
                                            )
                                        ) {
                                            dragOffset =
                                                (dragOffset?.first
                                                    ?: snapped.first) to
                                                    value
                                        }
                                        currentOnAnchor(
                                            widgetCentreFraction(
                                                snapped.first,
                                                bubbleSizePx,
                                                containerW
                                            ) to widgetCentreFraction(
                                                snapped.second,
                                                bubbleSizePx,
                                                containerH
                                            )
                                        )
                                        dragOffset = null
                                    }
                                }

                                WidgetDragOutcome.RESTORE -> {
                                    bubbleDragging = false
                                    dragOffset = null
                                }

                                WidgetDragOutcome.NONE -> Unit
                            }
                        }
                    }
                }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                if (summary.totalBytes > 0 && !compactIdle) {
                    CircularProgressIndicator(
                        progress = { summary.percent / 100f },
                        modifier = Modifier.size(72.dp),
                        color = transferWidgetContentColor(colorIndex),
                        trackColor = transferWidgetContentColor(colorIndex)
                            .copy(alpha = 0.3f)
                    )
                }
                // Inscribed-square content (2.1.9): one shared
                // max width/height (size/√2), ellipsis on EVERY
                // line, line count decided by bubbleTextPlan — no
                // text can paint outside the circle at any count,
                // stage word, speed or font scale.
                val plan = bubbleTextPlan(
                    summary = summary,
                    compact = compactIdle,
                    overallLabel = stringResource(Res.string.bubble_overall),
                    speedLabel = if (summary.speedBytesPerSecond > 0) {
                        Formatters.speed(summary.speedBytesPerSecond)
                    } else {
                        null
                    }
                )
                val inscribed = bubbleInscribedSquareDp(
                    if (compactIdle) 56f else 88f
                ).dp
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.size(inscribed)
                ) {
                    Icon(
                        when {
                            idle -> Icons.Filled.SwapVert
                            summary.movingDownloadingCount > 0 &&
                                summary.movingUploadingCount == 0 ->
                                Icons.Filled.ArrowDownward

                            summary.movingUploadingCount > 0 &&
                                summary.movingDownloadingCount == 0 ->
                                Icons.Filled.ArrowUpward

                            else -> Icons.Filled.SwapVert
                        },
                        contentDescription =
                            stringResource(Res.string.bubble_show_transfers),
                        modifier = Modifier.size(
                            if (compactIdle) 16.dp else 18.dp
                        )
                    )
                    Text(
                        text = plan.headline,
                        style = if (compactIdle) {
                            MaterialTheme.typography.labelSmall
                        } else {
                            MaterialTheme.typography.labelMedium
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    plan.lines.forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
