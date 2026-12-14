package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastFirstOrNull

/**
 * Selection by dragging, both ways a hand can do it:
 *
 * **Mouse — rubber band (Explorer semantics).** Press and drag draws a
 * rectangle; every item it overlaps is in the band. The exact rules:
 * - Plain drag from empty space: the band *replaces* the selection.
 *   A plain click on empty space (no drag) clears the selection.
 * - Plain drag from an item: on a surface with item-drag
 *   ([itemDragEnabled], Files' drag-to-tab) the drag belongs to
 *   item-drag, never the band. Where there is no item-drag, it bands:
 *   replacing when nothing is selected, *adding* when a selection
 *   already exists (checkbox picks are never wiped by starting a
 *   band on a row).
 * - Ctrl+drag from anywhere (item or empty): *toggles* the band
 *   against the selection as it was at press — dragging over selected
 *   items deselects them, retreating restores them exactly.
 * - Shift+drag from empty space (or from an item where there is no
 *   item-drag): *adds* the band to the selection at press.
 * - The band is a pure function of (snapshot at press, rectangle):
 *   shrinking it unselects what falls out, in every mode. Holding
 *   the pointer near an edge auto-scrolls and the band keeps
 *   covering items that scroll under it, including ones that have
 *   scrolled out of view.
 *
 * **Touch — long-press paint (unchanged).** Long-press an item to
 * anchor, slide to paint the contiguous range, edge auto-scroll
 * extends it. [onStart]/[onRange]/[onEnd] serve this path only.
 *
 * [onBandStart] fires at mouse press, before the row's own
 * Ctrl/Shift+click handling, so the snapshot it captures is the
 * pre-click selection; if the press turns out to be a click, no
 * [onBandHits] ever fires and [onBandEnd] just drops the snapshot.
 */
enum class BandSelectMode { REPLACE, ADD, TOGGLE }

/** The band's effect on the snapshot taken at press. Pure; two-way. */
fun combineBandSelection(
    base: Set<String>,
    hits: Set<String>,
    mode: BandSelectMode
): Set<String> = when (mode) {
    BandSelectMode.REPLACE -> hits
    BandSelectMode.ADD -> base + hits
    BandSelectMode.TOGGLE -> (base - hits) + (hits - base)
}

/** Invert against the full id set of the surface. */
fun invertSelection(selected: Set<String>, all: Set<String>): Set<String> = all - selected

/**
 * Which band a mouse press starts, or null when the press belongs to
 * something else (item-drag). See the file doc for the rules.
 */
fun classifyBandStart(
    onItem: Boolean,
    ctrl: Boolean,
    shift: Boolean,
    selectionMode: Boolean,
    itemDragEnabled: Boolean,
    // Press landed on an item but outside its move zone: the band
    // starts (never yields to item-drag) and, like a band from an
    // item, adds to existing picks instead of wiping them.
    bandZone: Boolean = false
): BandSelectMode? = when {
    ctrl -> BandSelectMode.TOGGLE
    onItem && itemDragEnabled && !bandZone -> null
    shift -> BandSelectMode.ADD
    (onItem || bandZone) && selectionMode -> BandSelectMode.ADD
    else -> BandSelectMode.REPLACE
}

/**
 * Where a plain drag on an item means "move this" rather than
 * "start a rubber band".
 *
 * Arke behaviour (Pranto's recording, 2026-12-12): the band starts
 * from the LEFT SIDE of the rows — press on the left of a row and
 * sweep across rows, the count growing live — without hunting for
 * tiny empty space. So a row's left strip and its trailing space
 * start the band; the row body (name/details middle) drags the
 * file. A grid tile's centre moves; its edges band. Ctrl+drag
 * bands from anywhere regardless of zone, Shift+drag adds.
 *
 * This is the shared mechanism every destination uses through
 * [rememberDragSelect] / [columnRubberBand]: pass itemDragEnabled
 * and this moveZone, and left-side band + body move-drag both work.
 */
fun isRowMoveZone(local: Offset, size: Size): Boolean =
    size.width > 0f &&
        local.x >= size.width * ROW_BAND_LEFT_FRACTION &&
        local.x < size.width * 0.72f

/** Left strip of a row that always starts the rubber band. */
const val ROW_BAND_LEFT_FRACTION = 0.16f

fun isTileMoveZone(local: Offset, size: Size): Boolean =
    size.width > 0f && size.height > 0f &&
        local.x >= size.width * 0.2f && local.x <= size.width * 0.8f &&
        local.y < size.height * 0.75f

/** Normalised rectangle between the press point and the pointer. */
fun bandRect(anchor: Offset, current: Offset): Rect = Rect(
    left = minOf(anchor.x, current.x),
    top = minOf(anchor.y, current.y),
    right = maxOf(anchor.x, current.x),
    bottom = maxOf(anchor.y, current.y)
)

/** Items whose bounds the band genuinely overlaps (edge-touch is not a hit). */
fun bandHits(band: Rect, itemRects: Map<Int, Rect>): Set<Int> =
    itemRects.filterValues { rect ->
        rect.left < band.right && rect.right > band.left &&
            rect.top < band.bottom && rect.bottom > band.top
    }.keys

/**
 * Snapshot helper for surfaces whose selection is a local
 * `Set<String>` state: capture at press, combine on every band
 * move, drop at release. [extendRange] is the Shift+arrow path:
 * [reset] captures a fresh snapshot on the first press of a run.
 */
class LocalBandSelection internal constructor(
    private val get: () -> Set<String>,
    private val set: (Set<String>) -> Unit
) {
    private var base: Set<String>? = null
    private var mode = BandSelectMode.ADD

    fun start(mode: BandSelectMode) {
        base = get()
        this.mode = mode
    }

    fun hits(ids: Set<String>) {
        val snapshot = base ?: return
        set(combineBandSelection(snapshot, ids, mode))
    }

    fun end() {
        base = null
    }

    fun extendRange(ids: Set<String>, reset: Boolean) {
        if (reset || base == null) start(BandSelectMode.ADD)
        hits(ids)
    }
}

@Composable
fun rememberLocalBandSelection(
    selected: Set<String>,
    onChange: (Set<String>) -> Unit
): LocalBandSelection {
    val currentSelected by rememberUpdatedState(selected)
    val currentOnChange by rememberUpdatedState(onChange)
    return remember {
        LocalBandSelection(get = { currentSelected }, set = { currentOnChange(it) })
    }
}

@Composable
fun rememberDragSelect(
    gridState: LazyGridState,
    onStart: () -> Unit,
    onRange: (IntRange) -> Unit,
    onEnd: () -> Unit,
    edgeSize: Dp = EDGE_SIZE,
    scrollPerFrame: Dp = SCROLL_PER_FRAME,
    selectionMode: Boolean = false,
    itemDragEnabled: Boolean = false,
    isItem: (Int) -> Boolean = { true },
    onBandStart: (BandSelectMode) -> Unit = {},
    onBandHits: (Set<Int>) -> Unit = {},
    onBandEnd: () -> Unit = {},
    onEmptyClick: () -> Unit = {},
    yieldZones: () -> List<Rect> = { emptyList() },
    moveZone: ((Int, Offset, Size) -> Boolean)? = null
): Modifier = dragSelect(
    scrollable = gridState,
    horizontal = false,
    itemRects = {
        gridState.layoutInfo.visibleItemsInfo.associate { item ->
            item.index to Rect(
                left = item.offset.x.toFloat(),
                top = item.offset.y.toFloat(),
                right = (item.offset.x + item.size.width).toFloat(),
                bottom = (item.offset.y + item.size.height).toFloat()
            )
        }
    },
    onStart = onStart,
    onRange = onRange,
    onEnd = onEnd,
    edgeSize = edgeSize,
    scrollPerFrame = scrollPerFrame,
    selectionMode = selectionMode,
    itemDragEnabled = itemDragEnabled,
    isItem = isItem,
    onBandStart = onBandStart,
    onBandHits = onBandHits,
    onBandEnd = onBandEnd,
    onEmptyClick = onEmptyClick,
    yieldZones = yieldZones,
    moveZone = moveZone
)

@Composable
fun rememberDragSelect(
    listState: LazyListState,
    onStart: () -> Unit,
    onRange: (IntRange) -> Unit,
    onEnd: () -> Unit,
    edgeSize: Dp = EDGE_SIZE,
    scrollPerFrame: Dp = SCROLL_PER_FRAME,
    selectionMode: Boolean = false,
    itemDragEnabled: Boolean = false,
    horizontal: Boolean = false,
    isItem: (Int) -> Boolean = { true },
    onBandStart: (BandSelectMode) -> Unit = {},
    onBandHits: (Set<Int>) -> Unit = {},
    onBandEnd: () -> Unit = {},
    onEmptyClick: () -> Unit = {},
    yieldZones: () -> List<Rect> = { emptyList() },
    moveZone: ((Int, Offset, Size) -> Boolean)? = null
): Modifier = dragSelect(
    scrollable = listState,
    horizontal = horizontal,
    itemRects = {
        val viewport = listState.layoutInfo.viewportSize
        listState.layoutInfo.visibleItemsInfo.associate { item ->
            item.index to if (horizontal) {
                Rect(
                    left = item.offset.toFloat(),
                    top = 0f,
                    right = (item.offset + item.size).toFloat(),
                    bottom = viewport.height.toFloat()
                )
            } else {
                Rect(
                    left = 0f,
                    top = item.offset.toFloat(),
                    right = viewport.width.toFloat(),
                    bottom = (item.offset + item.size).toFloat()
                )
            }
        }
    },
    onStart = onStart,
    onRange = onRange,
    onEnd = onEnd,
    edgeSize = edgeSize,
    scrollPerFrame = scrollPerFrame,
    selectionMode = selectionMode,
    itemDragEnabled = itemDragEnabled,
    isItem = isItem,
    onBandStart = onBandStart,
    onBandHits = onBandHits,
    onBandEnd = onBandEnd,
    onEmptyClick = onEmptyClick,
    yieldZones = yieldZones,
    moveZone = moveZone
)

/**
 * The whole selection wiring for a plain list whose selection is a
 * local `Set<String>`: rubber band, Ctrl/Shift+click, Shift+arrow
 * extension, Ctrl+A, Esc, Space toggle — the same rules as the
 * file surfaces, in one call. [idAt] maps a lazy index to its id
 * (null for headers/folders/anything unselectable); [allIds] is
 * what Ctrl+A and Invert range over.
 */
class ListSelection internal constructor(
    val bandModifier: Modifier,
    private val band: LocalBandSelection,
    private val anchor: SelectionAnchor,
    private val toggleAt: (Int) -> Unit,
    private val idAt: (Int) -> String?,
    private val selected: () -> Set<String>,
    private val onChange: (Set<String>) -> Unit,
    private val allIds: () -> Set<String>
) {
    fun shortcuts(onPreview: ((Int) -> Unit)? = null): CollectionShortcuts =
        CollectionShortcuts(
        onToggleSelect = toggleAt,
        onPreview = onPreview,
        onSelectAll = {
            val all = allIds()
            onChange(if (all.isNotEmpty() && selected().containsAll(all)) {
                selected() - all
            } else {
                selected() + all
            })
        },
        onClear = if (selected().isNotEmpty()) {
            { onChange(emptySet()) }
        } else {
            null
        },
        onExtendSelection = { range, reset ->
            band.extendRange(range.mapNotNull(idAt).toSet(), reset)
        }
    )

    /** Ctrl+click toggles, Shift+click ranges — attach to each row. */
    @Composable
    fun rowModifier(index: Int): Modifier = Modifier.selectionClick(
        onToggle = { anchor.toggle(index, toggleAt) },
        onRange = {
            anchor.range(index, toggleAt) { range ->
                band.extendRange(range.mapNotNull(idAt).toSet(), reset = true)
                band.end()
            }
        }
    )

    fun invert() {
        val all = allIds()
        onChange(invertSelection(selected().intersect(all), all))
    }
}

@Composable
fun rememberListSelection(
    listState: LazyListState,
    selected: Set<String>,
    onChange: (Set<String>) -> Unit,
    idAt: (Int) -> String?,
    allIds: () -> Set<String>,
    horizontal: Boolean = false,
    // Rows that are items for band-start purposes but carry no
    // selectable id (manager folder rows): a band may start on them
    // and a plain click on them must not clear the selection.
    bandItemAt: ((Int) -> Boolean)? = null,
    // Rows that stand for many ids (a manager folder/location row
    // stands for every file in its tree): banding over the row
    // selects exactly what its checkbox selects. Without this the
    // band drew over folder rows and selected nothing (B5).
    idsAt: ((Int) -> Set<String>)? = null
): ListSelection {
    val band = rememberLocalBandSelection(selected, onChange)
    val anchor = rememberSelectionAnchor()
    val currentIdAt by rememberUpdatedState(idAt)
    val currentSelected by rememberUpdatedState(selected)
    val currentOnChange by rememberUpdatedState(onChange)
    val currentAllIds by rememberUpdatedState(allIds)
    val currentBandItemAt by rememberUpdatedState(bandItemAt)
    val currentIdsAt by rememberUpdatedState(idsAt)
    val toggleAt: (Int) -> Unit = { index ->
        currentIdAt(index)?.let { id ->
            currentOnChange(
                if (id in currentSelected) currentSelected - id else currentSelected + id
            )
        }
    }
    val bandModifier = rememberDragSelect(
        listState = listState,
        onStart = { band.start(BandSelectMode.ADD) },
        onRange = { range ->
            band.hits(range.flatMap { index ->
                currentIdsAt?.invoke(index) ?: listOfNotNull(currentIdAt(index))
            }.toSet())
        },
        onEnd = band::end,
        selectionMode = selected.isNotEmpty(),
        horizontal = horizontal,
        isItem = {
            currentIdAt(it) != null || currentBandItemAt?.invoke(it) == true ||
                currentIdsAt?.invoke(it)?.isNotEmpty() == true
        },
        onBandStart = band::start,
        onBandHits = { hits ->
            band.hits(hits.flatMap { index ->
                currentIdsAt?.invoke(index) ?: listOfNotNull(currentIdAt(index))
            }.toSet())
        },
        onBandEnd = band::end,
        onEmptyClick = { currentOnChange(emptySet()) }
    )
    return remember(bandModifier) {
        ListSelection(
            bandModifier = bandModifier,
            band = band,
            anchor = anchor,
            toggleAt = toggleAt,
            idAt = { currentIdAt(it) },
            selected = { currentSelected },
            onChange = { currentOnChange(it) },
            allIds = { currentAllIds() }
        )
    }
}

/** Live band geometry, shared between the pointer loop and the auto-scroller. */
private class BandState {
    var active = false
    var anchor = Offset.Zero
    var pointer = Offset.Zero

    /** Scroll applied since press, so the band lives in content coordinates. */
    var accumulatedScroll = 0f

    /** Every item rect seen during the drag, in content coordinates. */
    val seenRects = HashMap<Int, Rect>()
}

@Composable
private fun dragSelect(
    scrollable: ScrollableState,
    horizontal: Boolean,
    itemRects: () -> Map<Int, Rect>,
    onStart: () -> Unit,
    onRange: (IntRange) -> Unit,
    onEnd: () -> Unit,
    edgeSize: Dp,
    scrollPerFrame: Dp,
    selectionMode: Boolean,
    itemDragEnabled: Boolean,
    isItem: (Int) -> Boolean,
    onBandStart: (BandSelectMode) -> Unit,
    onBandHits: (Set<Int>) -> Unit,
    onBandEnd: () -> Unit,
    onEmptyClick: () -> Unit,
    yieldZones: () -> List<Rect>,
    moveZone: ((Int, Offset, Size) -> Boolean)? = null
): Modifier {
    val density = LocalDensity.current
    val edgePx = with(density) { edgeSize.toPx() }
    val maxScrollPx = with(density) { scrollPerFrame.toPx() }
    val bandColor = MaterialTheme.colorScheme.primary
    var autoScroll by remember { mutableFloatStateOf(0f) }
    var bandViewportRect by remember { mutableStateOf<Rect?>(null) }
    val band = remember { BandState() }

    val currentItemRects by rememberUpdatedState(itemRects)
    val currentOnStart by rememberUpdatedState(onStart)
    val currentOnRange by rememberUpdatedState(onRange)
    val currentOnEnd by rememberUpdatedState(onEnd)
    val currentSelectionMode by rememberUpdatedState(selectionMode)
    val currentItemDragEnabled by rememberUpdatedState(itemDragEnabled)
    val currentIsItem by rememberUpdatedState(isItem)
    val currentOnBandStart by rememberUpdatedState(onBandStart)
    val currentOnBandHits by rememberUpdatedState(onBandHits)
    val currentOnBandEnd by rememberUpdatedState(onBandEnd)
    val currentOnEmptyClick by rememberUpdatedState(onEmptyClick)
    val currentYieldZones by rememberUpdatedState(yieldZones)
    val currentMoveZone by rememberUpdatedState(moveZone)

    fun shift(offset: Offset, scroll: Float): Offset =
        if (horizontal) Offset(offset.x + scroll, offset.y)
        else Offset(offset.x, offset.y + scroll)

    fun recomputeBand() {
        if (!band.active) return
        // Record where items are in content coordinates, so items
        // that scroll out of view stay correctly in/out of the band.
        for ((index, rect) in currentItemRects()) {
            val topLeft = shift(rect.topLeft, band.accumulatedScroll)
            band.seenRects[index] = Rect(topLeft, rect.size)
        }
        val contentBand = bandRect(
            anchor = band.anchor,
            current = shift(band.pointer, band.accumulatedScroll)
        )
        bandViewportRect = bandRect(
            anchor = shift(band.anchor, -band.accumulatedScroll),
            current = band.pointer
        )
        currentOnBandHits(bandHits(contentBand, band.seenRects))
    }

    val scrolling = autoScroll != 0f
    LaunchedEffect(scrolling, scrollable) {
        while (scrolling) {
            withFrameNanos { }
            val consumed = scrollable.scrollBy(autoScroll)
            if (band.active && consumed != 0f) {
                band.accumulatedScroll += consumed
                recomputeBand()
            }
        }
    }

    return Modifier
        .pointerInput(scrollable) {
            awaitEachGesture {
                // Wait for the press itself so modifiers and button
                // are known; hover moves before it mean nothing.
                var down: PointerInputChange? = null
                var ctrl = false
                var shiftKey = false
                var primary = false
                while (down == null) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Press) continue
                    val change = event.changes.fastFirstOrNull { it.pressed } ?: continue
                    down = change
                    ctrl = event.keyboardModifiers.isCtrlPressed ||
                        event.keyboardModifiers.isMetaPressed
                    shiftKey = event.keyboardModifiers.isShiftPressed
                    primary = event.buttons.isPrimaryPressed
                }
                val press = down ?: return@awaitEachGesture
                if (press.type == PointerType.Mouse) {
                    if (!primary) return@awaitEachGesture
                    // A plain press on a reorder handle keeps its
                    // own drag; Ctrl/Shift+drag there still bands.
                    if (!ctrl && !shiftKey &&
                        currentYieldZones().any { it.contains(press.position) }
                    ) {
                        return@awaitEachGesture
                    }
                    val hit = currentItemRects().entries.firstOrNull { (index, rect) ->
                        currentIsItem(index) && rect.contains(press.position)
                    }
                    // On an item but outside its move zone (row
                    // background / tile edge): the band starts here
                    // just like empty space, but a plain click there
                    // must not clear the selection — it landed on an
                    // item, not on empty space.
                    val onAnyItem = hit != null
                    val onItem = hit != null && (!currentItemDragEnabled ||
                        currentMoveZone == null ||
                        currentMoveZone!!.invoke(
                            hit.key,
                            press.position - hit.value.topLeft,
                            hit.value.size
                        ))
                    val mode = classifyBandStart(
                        onItem = onItem,
                        ctrl = ctrl,
                        shift = shiftKey,
                        selectionMode = currentSelectionMode,
                        itemDragEnabled = currentItemDragEnabled,
                        bandZone = onAnyItem && !onItem
                    ) ?: return@awaitEachGesture
                    currentOnBandStart(mode)
                    band.active = true
                    band.anchor = press.position
                    band.pointer = press.position
                    band.accumulatedScroll = 0f
                    band.seenRects.clear()
                    var dragged = false
                    while (true) {
                        // Initial pass, consuming past slop: the band
                        // must win over the list's own mouse-drag
                        // scrolling. Drag handles that must keep their
                        // drag are excluded up front via yieldZones.
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.fastFirstOrNull { it.id == press.id }
                            ?: break
                        if (!change.pressed) {
                            // A band drag must not end as a row click:
                            // the release toggled the start row back
                            // off (managers: "sticky" selection).
                            if (dragged) change.consume()
                            break
                        }
                        // Mouse band starts almost immediately: the
                        // touch slop made split-pane drag-selection
                        // feel stuck/not moving (field test A22).
                        if (!dragged &&
                            (change.position - press.position).getDistance() >
                            bandSlopPx(ctrl, shiftKey)
                        ) {
                            dragged = true
                        }
                        if (dragged) {
                            change.consume()
                            band.pointer = change.position
                            autoScroll = edgeScroll(
                                position = if (horizontal) change.position.x
                                else change.position.y,
                                viewport = if (horizontal) size.width else size.height,
                                edgePx = edgePx,
                                maxScrollPx = maxScrollPx
                            )
                            recomputeBand()
                        }
                    }
                    autoScroll = 0f
                    band.active = false
                    bandViewportRect = null
                    currentOnBandEnd()
                    if (!dragged && !onAnyItem && mode == BandSelectMode.REPLACE) {
                        currentOnEmptyClick()
                    }
                    return@awaitEachGesture
                }

                // Touch: the long-press paint, exactly as before.
                if (!awaitLongPress(press)) return@awaitEachGesture
                var anchor = indexAt(currentItemRects(), press.position)
                currentOnStart()
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.fastFirstOrNull { it.id == press.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    val current = indexAt(currentItemRects(), change.position)
                    if (current != null) {
                        val start = anchor ?: current.also { anchor = it }
                        currentOnRange(minOf(start, current)..maxOf(start, current))
                    }
                    autoScroll = edgeScroll(
                        position = if (horizontal) change.position.x else change.position.y,
                        viewport = if (horizontal) size.width else size.height,
                        edgePx = edgePx,
                        maxScrollPx = maxScrollPx
                    )
                }
                autoScroll = 0f
                currentOnEnd()
            }
        }
        .drawWithContent {
            drawContent()
            val rect = bandViewportRect ?: return@drawWithContent
            drawRect(color = bandColor.copy(alpha = 0.16f), topLeft = rect.topLeft, size = rect.size)
            drawRect(
                color = bandColor.copy(alpha = 0.75f),
                topLeft = rect.topLeft,
                size = rect.size,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
            )
        }
}

/**
 * Rubber band for a plain (non-lazy) column of rows — Home's
 * favourite folders. Same classify/combine rules as the lazy
 * surfaces; [itemRects] are row bounds in this modifier's own
 * coordinates. No edge auto-scroll: the column is short and lives
 * inside the page scroll. A plain press left of [yieldStartX]
 * (the reorder-handle strip) keeps its own drag.
 */
@Composable
fun Modifier.columnRubberBand(
    itemRects: () -> Map<Int, Rect>,
    selectionMode: Boolean,
    onBandStart: (BandSelectMode) -> Unit,
    onBandHits: (Set<Int>) -> Unit,
    onBandEnd: () -> Unit,
    onEmptyClick: () -> Unit,
    yieldStartX: Float = 0f
): Modifier {
    val bandColor = MaterialTheme.colorScheme.primary
    var bandRectState by remember { mutableStateOf<Rect?>(null) }
    val currentItemRects by rememberUpdatedState(itemRects)
    val currentSelectionMode by rememberUpdatedState(selectionMode)
    val currentOnBandStart by rememberUpdatedState(onBandStart)
    val currentOnBandHits by rememberUpdatedState(onBandHits)
    val currentOnBandEnd by rememberUpdatedState(onBandEnd)
    val currentOnEmptyClick by rememberUpdatedState(onEmptyClick)
    val currentYieldStartX by rememberUpdatedState(yieldStartX)
    return this
        .pointerInput(Unit) {
            awaitEachGesture {
                var down: PointerInputChange? = null
                var ctrl = false
                var shiftKey = false
                var primary = false
                while (down == null) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Press) continue
                    val change = event.changes.fastFirstOrNull { it.pressed } ?: continue
                    down = change
                    ctrl = event.keyboardModifiers.isCtrlPressed ||
                        event.keyboardModifiers.isMetaPressed
                    shiftKey = event.keyboardModifiers.isShiftPressed
                    primary = event.buttons.isPrimaryPressed
                }
                val press = down ?: return@awaitEachGesture
                if (press.type != PointerType.Mouse || !primary) {
                    return@awaitEachGesture
                }
                if (!ctrl && !shiftKey && press.position.x < currentYieldStartX) {
                    return@awaitEachGesture
                }
                val onItem = currentItemRects().values.any { it.contains(press.position) }
                val mode = classifyBandStart(
                    onItem = onItem,
                    ctrl = ctrl,
                    shift = shiftKey,
                    selectionMode = currentSelectionMode,
                    itemDragEnabled = false
                ) ?: return@awaitEachGesture
                currentOnBandStart(mode)
                var dragged = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.fastFirstOrNull { it.id == press.id }
                        ?: break
                    if (!change.pressed) {
                        if (dragged) change.consume()
                        break
                    }
                    if (!dragged &&
                        (change.position - press.position).getDistance() >
                        bandSlopPx(ctrl, shiftKey)
                    ) {
                        dragged = true
                    }
                    if (dragged) {
                        change.consume()
                        val rect = bandRect(press.position, change.position)
                        bandRectState = rect
                        currentOnBandHits(bandHits(rect, currentItemRects()))
                    }
                }
                bandRectState = null
                currentOnBandEnd()
                if (!dragged && !onItem && mode == BandSelectMode.REPLACE) {
                    currentOnEmptyClick()
                }
            }
        }
        .drawWithContent {
            drawContent()
            val rect = bandRectState ?: return@drawWithContent
            drawRect(
                color = bandColor.copy(alpha = 0.16f),
                topLeft = rect.topLeft,
                size = rect.size
            )
            drawRect(
                color = bandColor.copy(alpha = 0.75f),
                topLeft = rect.topLeft,
                size = rect.size,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
            )
        }
}

private fun indexAt(itemRects: Map<Int, Rect>, position: Offset): Int? =
    itemRects.entries.firstOrNull { it.value.contains(position) }?.key

/**
 * Consumes nothing while waiting, so the item still gets its long press; moving past touch slop
 * means a scroll.
 */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.awaitLongPress(
    down: PointerInputChange
): Boolean =
    try {
        withTimeout(viewConfiguration.longPressTimeoutMillis) {
            var held = true
            while (held) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.fastFirstOrNull { it.id == down.id }
                held = change != null && change.pressed &&
                    (change.position - down.position).getDistance() <= viewConfiguration.touchSlop
            }
            false
        }
    } catch (_: PointerEventTimeoutCancellationException) {
        true
    }

/**
 * Edge auto-scroll rate: gentle at the zone's inner edge, fastest at
 * the very edge (depth ratio squared), so parking the pointer creeps
 * and pushing it to the edge runs.
 */
private fun edgeScroll(position: Float, viewport: Int, edgePx: Float, maxScrollPx: Float): Float {
    val zone = minOf(edgePx, viewport * EDGE_ZONE_FRACTION)
    if (zone <= 0f) return 0f
    return when {
        position < zone -> {
            val depth = ((zone - position) / zone).coerceIn(0f, 1f)
            -depth * depth * maxScrollPx
        }
        position > viewport - zone -> {
            val depth = ((position - (viewport - zone)) / zone).coerceIn(0f, 1f)
            depth * depth * maxScrollPx
        }
        else -> 0f
    }
}

private val EDGE_SIZE = 88.dp
private val SCROLL_PER_FRAME = 16.dp
private const val EDGE_ZONE_FRACTION = 0.125f
// 18px, not 6 (2.1.6): a plain click with a few pixels of mouse
// drift crossed 6px, started a REPLACE band and selected the tile
// instead of opening it — "why is it selecting?". A deliberate
// band drag crosses 18px immediately; a click never does.
private const val MOUSE_BAND_SLOP_PX = 18f
private const val MODIFIED_BAND_SLOP_PX = 6f

/**
 * A plain press must travel 18px before it bands, so click drift
 * opens instead of selecting (IMG-6). A Ctrl/Shift press is never
 * a click-to-open — it is deliberate selection — so it bands at
 * the old 6px and a short Ctrl+drag inside one row still toggles.
 */
internal fun bandSlopPx(ctrl: Boolean, shift: Boolean): Float =
    if (ctrl || shift) MODIFIED_BAND_SLOP_PX else MOUSE_BAND_SLOP_PX
