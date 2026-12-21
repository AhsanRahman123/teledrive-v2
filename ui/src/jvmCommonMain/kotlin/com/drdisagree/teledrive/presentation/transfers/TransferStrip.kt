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
import com.drdisagree.teledrive.resources.bubble_active_count
import com.drdisagree.teledrive.resources.bubble_cancel
import com.drdisagree.teledrive.resources.bubble_cancel_all
import com.drdisagree.teledrive.resources.bubble_close_panel
import com.drdisagree.teledrive.resources.bubble_hide
import com.drdisagree.teledrive.resources.bubble_idle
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
    /** Running tasks whose bytes are actually moving. */
    val movingCount: Int = 0,
    /** Running tasks still in a stage (preparing, sealing…)
     *  with no bytes moving yet. "2 running" while one file
     *  moves and one prepares read as a lie (2.1.6 addendum);
     *  the counts say which is which. */
    val preparingCount: Int = 0
) {
    val visible: Boolean get() = activeCount > 0 || pausedCount > 0
    val queuedCount: Int get() = (activeCount - runningCount).coerceAtLeast(0)
    val progress: Float
        get() = if (totalBytes > 0) {
            (transferredBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
        } else {
            0f
        }
    val percent: Int get() = (progress * 100).toInt()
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
    totals: TransferByteTotals? = null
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
        movingCount = transferMovingCount(running),
        preparingCount = running.size - transferMovingCount(running)
    )
}

// A speed older than this is not live information. 15 s let a
// frozen upload keep showing its last burst speed (2.1.2).
private const val STRIP_STALE_MS = 3_000L

/**
 * A running task is "moving" only when no stage is holding it
 * back: preparing/sealing/joining/verifying/retrying tasks are
 * working, but their bytes are not moving, and the counts must
 * not claim they are.
 */
fun transferMovingCount(running: List<TransferTask>): Int =
    running.count { it.stage == null }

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
    preferencesLoaded: Boolean
): Boolean {
    // Cold start (guardian F6): render nothing until the
    // persisted preferences have loaded. Default preferences
    // say hidden=false at the bottom, so a first frame from
    // defaults flashed the wide strip before jumping to the
    // saved Show pill / position. No frame beats a wrong frame.
    if (!preferencesLoaded) return false
    if (!enabled || miniPlayerActive || fullscreen) return false
    return when (route) {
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
    if (summary.activeCount == 0) {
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
        else -> "${summary.activeCount + summary.pausedCount} active"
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

private data class TransferWidgetData(
    val summary: TransferStripSummary,
    val rows: List<TransferTask>
)

@Composable
private fun rememberTransferWidgetData(
    transferRepository: TransferRepository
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
        combine(
            transferRepository.observeSection(TransferSection.ACTIVE, PANEL_TASK_LIMIT),
            transferRepository.observeSection(TransferSection.PAUSED, PANEL_TASK_LIMIT),
            transferRepository.observeSectionCount(TransferSection.ACTIVE),
            transferRepository.observeSectionCount(TransferSection.PAUSED),
            transferRepository.observeSectionCount(TransferSection.COMPLETED),
            transferRepository.observeSectionCount(TransferSection.FAILED),
            transferRepository.observeByteTotals(),
            clock
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val active = values[0] as List<TransferTask>
            @Suppress("UNCHECKED_CAST")
            val paused = values[1] as List<TransferTask>
            TransferWidgetData(
                summary = transferStripSummary(
                    activeTasks = active,
                    activeCount = values[2] as Int,
                    pausedCount = values[3] as Int,
                    nowMs = values[7] as Long,
                    completedCount = values[4] as Int,
                    failedCount = values[5] as Int,
                    totals = values[6] as TransferByteTotals
                ),
                rows = panelRows(active, paused)
            )
        }
    }
    val data by dataFlow.collectAsStateWithLifecycle(
        initialValue = TransferWidgetData(
            TransferStripSummary(0, 0, 0, 0, 0, 0, 0),
            emptyList()
        )
    )
    return data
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
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier,
    transferRepository: TransferRepository = koinInject()
) {
    val data = rememberTransferWidgetData(transferRepository)
    val summary = data.summary
    // Hidden state is the persisted preference (2.1.11):
    // permanent across restart, navigation and any app
    // behaviour until the user clicks Show. No effect in this
    // widget may clear it — new work included.
    var panelOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Bubble position lives here, seeded once from the saved
    // fractions, so panel/hide switches never lose it and the
    // prefs emission after a persist never resets the drag.
    val bubbleXPx = remember { mutableFloatStateOf(-1f) }
    val bubbleYPx = remember { mutableFloatStateOf(-1f) }
    // Strip position hoisted beside the bubble's (2.1.9), with the
    // bubble's -1f sentinel (guardian F1): unseeded until the
    // persisted fraction lands, because the caller's preferences
    // flow starts at the default 1f and the saved value arrives a
    // frame later — seeding from that first value pinned the strip
    // to the right margin on every cold start. Emissions are
    // adopted while the strip rests where the last one put it;
    // a drag moves it away and later emissions never reset it, so
    // hide/show and panel switches still return the exact spot.
    var stripFraction by remember { mutableFloatStateOf(-1f) }
    var lastPersistedStripFraction by remember {
        mutableStateOf<Float?>(null)
    }
    LaunchedEffect(stripXFraction) {
        stripFraction = stripFractionOnPersistedEmission(
            stripFraction, lastPersistedStripFraction, stripXFraction
        )
        lastPersistedStripFraction = stripXFraction.coerceIn(0f, 1f)
    }
    // Live drag offset in px; null = resting at stripFraction.
    var stripDragOffsetPx by remember { mutableStateOf<Float?>(null) }
    var stripDragOffsetYPx by remember { mutableStateOf<Float?>(null) }
    var stripColumnWidthPx by remember { mutableFloatStateOf(0f) }
    var stripColumnHeightPx by remember { mutableFloatStateOf(0f) }
    // Show-tab free position, hoisted like the bubble's so
    // hide/show restores the exact spot (2.1.10).
    val showTabXPx = remember { mutableFloatStateOf(-1f) }
    val showTabYPx = remember { mutableFloatStateOf(-1f) }
    // Style switch while hidden stays hidden (2.1.11): the
    // new style waits behind the Show pill.

    val compactIdle = widgetIdleCompact(summary, panelOpen)

    BoxWithConstraints(modifier = modifier) {
        when (widgetFace(style, hidden, panelOpen)) {
            WidgetFace.EDGE_TAB -> {
                EdgeTab(
                    summary = summary,
                    colorIndex = colorIndex,
                    customColorArgb = customColorArgb,
                    savedPosition = showTabPosition,
                    offsetXPx = showTabXPx,
                    offsetYPx = showTabYPx,
                    onRestore = { onHiddenChange(false) },
                    onPositionChange = onShowTabPositionChange,
                    modifier = Modifier.fillMaxSize()
                )
            }

            WidgetFace.BUBBLE -> {
                TransferBubble(
                    summary = summary,
                    compactIdle = compactIdle,
                    colorIndex = colorIndex,
                    customColorArgb = customColorArgb,
                    savedPosition = position,
                    offsetXPx = bubbleXPx,
                    offsetYPx = bubbleYPx,
                    onTap = { panelOpen = true },
                    onPositionChange = onPositionChange,
                    modifier = Modifier.fillMaxSize()
                )
            }

            WidgetFace.PANEL -> {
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
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 16.dp)
                )
            }

            WidgetFace.STRIP, WidgetFace.STRIP_WITH_PANEL -> {
                // Anywhere in the window like the bubble
                // (2.1.11): drag/snap/place the strip freely,
                // clamped fully inside with margin, position
                // persisted as x/y fractions across restart.
                // Legacy installs rest at the bottom fraction.
                val density = LocalDensity.current
                val marginPx = with(density) { 16.dp.toPx() }
                val containerWidthPx = constraints.maxWidth.toFloat()
                val containerHeightPx =
                    constraints.maxHeight.toFloat()
                val maxOffsetPx = (containerWidthPx -
                    stripColumnWidthPx - marginPx)
                    .coerceAtLeast(marginPx)
                val maxOffsetYPx = (containerHeightPx -
                    stripColumnHeightPx - marginPx)
                    .coerceAtLeast(marginPx)
                val savedStrip = decodeFreeWidgetPosition(stripPosition)
                val restingFractionX = savedStrip?.first
                    ?: if (stripFraction < 0f) {
                        stripXFraction
                    } else {
                        stripFraction
                    }
                val restingFractionY = savedStrip?.second ?: 1f
                val restingOffsetPx = stripOffsetForFraction(
                    restingFractionX, marginPx, maxOffsetPx
                )
                val restingOffsetYPx = stripOffsetForFraction(
                    restingFractionY, marginPx, maxOffsetYPx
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
                            val fractionX = stripFractionForOffset(
                                offsetX, marginPx, maxOffsetPx
                            )
                            val fractionY = stripFractionForOffset(
                                offsetY, marginPx, maxOffsetYPx
                            )
                            stripFraction = fractionX
                            stripDragOffsetPx = null
                            stripDragOffsetYPx = null
                            onStripXFractionChange(fractionX)
                            onStripPositionChange(
                                fractionX.toString() + "," +
                                    fractionY.toString()
                            )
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
 * Hide collapses to this Show tab; tap restores (two-way). It is a
 * real labelled tab anchored to the right edge — the old 16 dp
 * icon in 6 dp padding was a barely visible clipped sliver (D27).
 * Same widget colour/accent as the bubble and strip, so the three
 * forms read as one thing in every theme.
 */
@Composable
private fun EdgeTab(
    summary: TransferStripSummary,
    colorIndex: Int,
    customColorArgb: Int,
    savedPosition: String,
    offsetXPx: androidx.compose.runtime.MutableFloatState,
    offsetYPx: androidx.compose.runtime.MutableFloatState,
    onRestore: () -> Unit,
    onPositionChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val count = summary.activeCount + summary.pausedCount
    val density = LocalDensity.current
    val currentOnRestore by rememberUpdatedState(onRestore)
    val currentOnPosition by rememberUpdatedState(onPositionChange)
    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var tabHeightPx by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    BoxWithConstraints(modifier = modifier) {
        val marginPx = with(density) { 8.dp.toPx() }
        val maxXPx = (constraints.maxWidth - tabWidthPx - marginPx)
            .coerceAtLeast(marginPx)
        val maxYPx = (constraints.maxHeight - tabHeightPx - marginPx)
            .coerceAtLeast(marginPx)
        var prevMaxX by remember { mutableFloatStateOf(-1f) }
        var prevMaxY by remember { mutableFloatStateOf(-1f) }
        // Seed before measurement (G1): offsets start at -1 and
        // the old early return kept the Surface from composing,
        // so onSizeChanged never fired and the Show tab never
        // appeared on first hide. Seed from constraints +
        // saved/default now; measurement only refines clamps.
        if (offsetXPx.floatValue < 0f && constraints.maxWidth > 0) {
            val nominalTabPx = with(density) { 92.dp.toPx() }
            val seedMaxX = (constraints.maxWidth - nominalTabPx - marginPx)
                .coerceAtLeast(marginPx)
            val seedMaxY = (constraints.maxHeight -
                with(density) { 48.dp.toPx() } - marginPx)
                .coerceAtLeast(marginPx)
            val seed = showTabSeedOffset(
                savedPosition, marginPx, seedMaxX, seedMaxY
            )
            offsetXPx.floatValue = seed.first
            offsetYPx.floatValue = seed.second
        }
        LaunchedEffect(maxXPx, maxYPx, tabWidthPx, tabHeightPx) {
            if (tabWidthPx <= 0f || constraints.maxWidth <= 0) {
                return@LaunchedEffect
            }
            if (prevMaxX > 0f &&
                (prevMaxX != maxXPx || prevMaxY != maxYPx)
            ) {
                // Resize clamp: same fraction, fully on screen.
                offsetXPx.floatValue = rescaleFreeWidgetOffset(
                    offsetXPx.floatValue, marginPx, prevMaxX, maxXPx
                )
                offsetYPx.floatValue = rescaleFreeWidgetOffset(
                    offsetYPx.floatValue, marginPx, prevMaxY, maxYPx
                )
            }
            prevMaxX = maxXPx
            prevMaxY = maxYPx
        }
        val currentMaxX by rememberUpdatedState(maxXPx)
        val currentMaxY by rememberUpdatedState(maxYPx)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = transferWidgetColor(colorIndex, customColorArgb),
            contentColor = transferWidgetContentColor(colorIndex),
            // No shadow while dragging: shadow redraw is the
            // ghost/trail source; translation only, one layer.
            shadowElevation = if (dragging) 0.dp else 6.dp,
            modifier = Modifier
                .onSizeChanged {
                    tabWidthPx = it.width.toFloat()
                    tabHeightPx = it.height.toFloat()
                }
                .graphicsLayer {
                    translationX = clampFreeWidgetOffset(
                        offsetXPx.floatValue, marginPx, maxXPx
                    )
                    translationY = clampFreeWidgetOffset(
                        offsetYPx.floatValue, marginPx, maxYPx
                    )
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
                            val startX = clampFreeWidgetOffset(
                                offsetXPx.floatValue,
                                marginPx, currentMaxX
                            )
                            val startY = clampFreeWidgetOffset(
                                offsetYPx.floatValue,
                                marginPx, currentMaxY
                            )
                            offsetXPx.floatValue = startX
                            offsetYPx.floatValue = startY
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
                                    offsetXPx.floatValue =
                                        dragOffsetFromLocal(
                                            start = startX,
                                            grabLocal = grabX,
                                            currentLocal =
                                                change.position.x,
                                            currentTranslation =
                                                offsetXPx.floatValue,
                                            min = marginPx,
                                            max = currentMaxX
                                        )
                                    offsetYPx.floatValue =
                                        dragOffsetFromLocal(
                                            start = startY,
                                            grabLocal = grabY,
                                            currentLocal =
                                                change.position.y,
                                            currentTranslation =
                                                offsetYPx.floatValue,
                                            min = marginPx,
                                            max = currentMaxY
                                        )
                                }
                            }
                            dragging = false
                            when (
                                tracker.finish(cancelled = !released)
                            ) {
                                WidgetDragOutcome.TAP ->
                                    currentOnRestore()
                                WidgetDragOutcome.PERSIST ->
                                    currentOnPosition(
                                        encodeFreeWidgetPosition(
                                            offsetXPx.floatValue,
                                            offsetYPx.floatValue,
                                            marginPx,
                                            currentMaxX,
                                            currentMaxY
                                        )
                                    )
                                WidgetDragOutcome.RESTORE -> {
                                    offsetXPx.floatValue = startX
                                    offsetYPx.floatValue = startY
                                }
                                WidgetDragOutcome.NONE -> Unit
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
                        text = if (summary.visible) {
                            stringResource(
                                Res.string.bubble_active_count,
                                summary.activeCount + summary.pausedCount
                            )
                        } else {
                            stringResource(Res.string.bubble_idle)
                        },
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
                    progress = { summary.progress },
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
                                summary.downloadingCount > 0 &&
                                    summary.uploadingCount == 0 ->
                                    Icons.Filled.ArrowDownward

                                summary.uploadingCount > 0 &&
                                    summary.downloadingCount == 0 ->
                                    Icons.Filled.ArrowUpward

                                else -> Icons.Filled.SwapVert
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = content
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (summary.visible) {
                                stringResource(
                                    Res.string.bubble_active_count,
                                    summary.activeCount + summary.pausedCount
                                )
                            } else {
                                stringResource(Res.string.bubble_idle)
                            },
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
                    progress = { summary.progress },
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
    savedPosition: String,
    offsetXPx: androidx.compose.runtime.MutableFloatState,
    offsetYPx: androidx.compose.runtime.MutableFloatState,
    onTap: () -> Unit,
    onPositionChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val idle = !summary.visible
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnPosition by rememberUpdatedState(onPositionChange)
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

        // Seed once from the saved fractions (margined range, never
        // the raw window edge); later prefs emissions must not
        // reset a live position. When the window or the idle/full
        // size changes the range, a bubble docked at an edge stays
        // docked at that edge instead of floating off it.
        var prevMaxX by remember { mutableFloatStateOf(-1f) }
        var prevMaxY by remember { mutableFloatStateOf(-1f) }
        LaunchedEffect(maxXPx, maxYPx) {
            if (offsetXPx.floatValue >= 0f && prevMaxX > 0f &&
                (prevMaxX != maxXPx || prevMaxY != maxYPx)
            ) {
                // Resize clamp (2.1.10 free position): same
                // fraction of the new range, fully on screen —
                // no edge dock, no snap.
                offsetXPx.floatValue = rescaleFreeWidgetOffset(
                    offsetXPx.floatValue, marginPx, prevMaxX, maxXPx
                )
                offsetYPx.floatValue = rescaleFreeWidgetOffset(
                    offsetYPx.floatValue, marginPx, prevMaxY, maxYPx
                )
            }
            prevMaxX = maxXPx
            prevMaxY = maxYPx
            if (offsetXPx.floatValue < 0f && constraints.maxWidth > 0) {
                val saved = decodeFreeWidgetPosition(savedPosition)
                offsetXPx.floatValue = if (saved != null) {
                    freeWidgetOffset(saved.first, marginPx, maxXPx)
                } else {
                    maxXPx
                }
                offsetYPx.floatValue = if (saved != null) {
                    freeWidgetOffset(saved.second, marginPx, maxYPx)
                } else {
                    maxYPx
                }
            }
        }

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
                    translationX = clampFreeWidgetOffset(
                        offsetXPx.floatValue, marginPx, maxXPx
                    )
                    translationY = clampFreeWidgetOffset(
                        offsetYPx.floatValue, marginPx, maxYPx
                    )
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
                            val startX = offsetXPx.floatValue
                                .coerceIn(marginPx, currentMaxX)
                            val startY = offsetYPx.floatValue
                                .coerceIn(marginPx, currentMaxY)
                            offsetXPx.floatValue = startX
                            offsetYPx.floatValue = startY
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
                                    offsetXPx.floatValue = dragOffsetFromLocal(
                                        start = startX,
                                        grabLocal = grabX,
                                        currentLocal = change.position.x,
                                        currentTranslation =
                                            offsetXPx.floatValue,
                                        min = marginPx,
                                        max = currentMaxX
                                    )
                                    offsetYPx.floatValue = dragOffsetFromLocal(
                                        start = startY,
                                        grabLocal = grabY,
                                        currentLocal = change.position.y,
                                        currentTranslation =
                                            offsetYPx.floatValue,
                                        min = marginPx,
                                        max = currentMaxY
                                    )
                                }
                            }
                            when (tracker.finish(cancelled = !released)) {
                                WidgetDragOutcome.TAP -> {
                                    bubbleDragging = false
                                    currentOnTap()
                                }
                                WidgetDragOutcome.PERSIST -> {
                                    // Free position (2.1.10): rest
                                    // exactly where dropped,
                                    // anywhere, NO snap to any
                                    // side. Persist fractions
                                    // exactly once on release.
                                    bubbleDragging = false
                                    if (currentMaxX > marginPx &&
                                        currentMaxY > marginPx
                                    ) {
                                        currentOnPosition(
                                            encodeFreeWidgetPosition(
                                                offsetXPx.floatValue,
                                                offsetYPx.floatValue,
                                                marginPx,
                                                currentMaxX,
                                                currentMaxY
                                            )
                                        )
                                    }
                                }

                                WidgetDragOutcome.RESTORE -> {
                                    bubbleDragging = false
                                    val fromX = offsetXPx.floatValue
                                    val fromY = offsetYPx.floatValue
                                    snapJob = scope.launch {
                                        val animX = Animatable(fromX)
                                        val animY = Animatable(fromY)
                                        launch {
                                            animX.animateTo(
                                                startX,
                                                tween(
                                                    durationMillis = 180,
                                                    easing = FastOutSlowInEasing
                                                )
                                            ) {
                                                offsetXPx.floatValue = value
                                            }
                                        }
                                        animY.animateTo(
                                            startY,
                                            tween(
                                                durationMillis = 180,
                                                easing = FastOutSlowInEasing
                                            )
                                        ) {
                                            offsetYPx.floatValue = value
                                        }
                                    }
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
                        progress = { summary.progress },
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
                            summary.downloadingCount > 0 &&
                                summary.uploadingCount == 0 ->
                                Icons.Filled.ArrowDownward

                            summary.uploadingCount > 0 &&
                                summary.downloadingCount == 0 ->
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
