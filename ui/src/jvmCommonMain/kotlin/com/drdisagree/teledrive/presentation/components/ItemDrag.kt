package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.abs

/**
 * Drag a file/folder onto a tab, a folder, the other split pane, or
 * a sidebar place (audit item 54, field test #21). Plain drag moves;
 * Ctrl+drag copies (Explorer semantics); the ghost names the
 * operation while dragging so the drop never surprises.
 *
 * This is an in-window drag, not OS drag-and-drop: the payload never
 * leaves the app, so it carries the copy/move/trash callbacks of the
 * screen the drag started on. Sources are mouse-only — a touch drag
 * keeps its scroll/drag-select meaning — and the whole mechanism is
 * inert where no [ItemDragState] is provided (Android has no tab
 * strip).
 */
enum class DragOperation { MOVE, COPY }

/**
 * Only a plain primary-button mouse press starts an item drag.
 * A right-click press plus a slight move used to start one too,
 * and releasing the right button dropped the item on whatever
 * folder/tab was under it — the accidental move during the
 * 2.1.5 sharing test (Undo saved it). Ctrl/Shift+drag stays
 * rubber-band selection.
 */
fun dragSourceAccepts(
    isMouse: Boolean,
    isPrimaryPressed: Boolean,
    modified: Boolean
): Boolean = isMouse && isPrimaryPressed && !modified

/** Explorer modifier semantics: Ctrl copies, everything else moves. */
fun dragOperationFor(ctrlPressed: Boolean, shiftPressed: Boolean): DragOperation =
    if (ctrlPressed) DragOperation.COPY else DragOperation.MOVE

class DragPayload(
    val label: String,
    val count: Int,
    val onDropFolder: (targetFolderId: String?, operation: DragOperation) -> Unit,
    val onDropTrash: () -> Unit
)

class ItemDropTarget(
    val id: String,
    val bounds: Rect,
    val onDrop: (DragPayload) -> Unit
)

class ItemDragState {

    var payload by mutableStateOf<DragPayload?>(null)
        private set

    var pointer by mutableStateOf(Offset.Zero)
        private set

    var hoverTargetId by mutableStateOf<String?>(null)
        private set

    /** Copy or move, following the modifiers held right now. */
    var operation by mutableStateOf(DragOperation.MOVE)
        private set

    fun updateOperation(operation: DragOperation) {
        this.operation = operation
    }

    private val targets = mutableStateMapOf<String, ItemDropTarget>()

    fun register(target: ItemDropTarget) {
        targets[target.id] = target
        refreshHover()
    }

    fun unregister(id: String) {
        targets.remove(id)
        refreshHover()
    }

    fun begin(payload: DragPayload, pointer: Offset) {
        this.payload = payload
        this.pointer = pointer
        this.operation = DragOperation.MOVE
        refreshHover()
    }

    fun move(pointer: Offset) {
        this.pointer = pointer
        refreshHover()
    }

    /**
     * Ends the drag, delivering the payload to the hovered target if
     * any. Targets read [operation] inside their drop callback, so
     * the operation held at release must survive until delivery is
     * done; it resets afterwards (unless delivery started a new drag).
     */
    fun drop() {
        val current = payload
        val target = hoverTargetId?.let { targets[it] }
        payload = null
        hoverTargetId = null
        try {
            if (current != null && target != null) {
                target.onDrop(current)
            }
        } finally {
            if (payload == null) {
                operation = DragOperation.MOVE
            }
        }
    }

    fun clear() {
        payload = null
        hoverTargetId = null
        operation = DragOperation.MOVE
    }

    private fun refreshHover() {
        hoverTargetId = if (payload == null) {
            null
        } else {
            // Smallest containing target wins: a folder row inside a
            // pane must beat the pane's own drop target.
            targets.values
                .filter { it.bounds.contains(pointer) }
                .minByOrNull { it.bounds.width * it.bounds.height }
                ?.id
        }
    }
}

val LocalItemDragState = staticCompositionLocalOf<ItemDragState?> { null }

/**
 * Makes this item a drag source. [payload] is built when the drag
 * actually starts, so it can capture the live selection. A press that
 * never passes the touch slop stays an ordinary click.
 */
fun Modifier.itemDragSource(
    state: ItemDragState?,
    moveZone: ((Offset, Size) -> Boolean)? = null,
    payload: () -> DragPayload
): Modifier {
    if (state == null) return this
    return composed {
        val currentPayload by rememberUpdatedState(payload)
        var bounds by remember { mutableStateOf(Rect.Zero) }
        Modifier
            .onGloballyPositioned { coordinates ->
                bounds = coordinates.boundsInWindow()
            }
            .pointerInput(state) {
                awaitEachGesture {
                    // Ctrl/Shift+drag is rubber-band selection, never
                    // item-drag; the modifiers are only on the press
                    // event, so wait for the press itself.
                    var down: androidx.compose.ui.input.pointer.PointerInputChange? = null
                    var modified = false
                    var primaryPressed = false
                    while (down == null) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type != PointerEventType.Press) continue
                        down = event.changes.firstOrNull { it.pressed } ?: continue
                        modified = event.keyboardModifiers.isCtrlPressed ||
                            event.keyboardModifiers.isMetaPressed ||
                            event.keyboardModifiers.isShiftPressed
                        primaryPressed = event.buttons.isPrimaryPressed
                    }
                    val press = down ?: return@awaitEachGesture
                    if (!dragSourceAccepts(
                            isMouse = press.type == PointerType.Mouse,
                            isPrimaryPressed = primaryPressed,
                            modified = modified
                        )
                    ) {
                        return@awaitEachGesture
                    }
                    // Outside the icon/name move zone the drag belongs
                    // to the rubber band (see isRowMoveZone/isTileMoveZone);
                    // starting a move there too made band selection
                    // nearly impossible to start in Files.
                    if (moveZone != null && !moveZone(press.position, bounds.size)) {
                        return@awaitEachGesture
                    }
                    var dragging = false
                    var total = Offset.Zero
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes
                            .firstOrNull { it.id == press.id } ?: break
                        if (!change.pressed) {
                            if (dragging) state.drop()
                            break
                        }
                        total += change.positionChange()
                        if (!dragging &&
                            (abs(total.x) > viewConfiguration.touchSlop ||
                                abs(total.y) > viewConfiguration.touchSlop)
                        ) {
                            dragging = true
                            state.begin(
                                currentPayload(),
                                bounds.topLeft + change.position
                            )
                        }
                        if (dragging) {
                            change.consume()
                            state.updateOperation(
                                dragOperationFor(
                                    ctrlPressed = event.keyboardModifiers.isCtrlPressed,
                                    shiftPressed = event.keyboardModifiers.isShiftPressed
                                )
                            )
                            state.move(bounds.topLeft + change.position)
                        }
                    }
                    if (dragging && state.payload != null) state.clear()
                }
            }
    }
}

/** Registers this element as a drop target while it is composed. */
@Composable
fun Modifier.itemDropTarget(
    state: ItemDragState?,
    id: String,
    onDrop: (DragPayload) -> Unit
): Modifier {
    if (state == null) return this
    val currentOnDrop by rememberUpdatedState(onDrop)
    var bounds by remember { mutableStateOf(Rect.Zero) }
    SideEffect {
        if (bounds != Rect.Zero) {
            state.register(ItemDropTarget(id, bounds) { currentOnDrop(it) })
        }
    }
    DisposableEffect(state, id) {
        onDispose { state.unregister(id) }
    }
    return this.onGloballyPositioned { coordinates ->
        bounds = coordinates.boundsInWindow()
        state.register(ItemDropTarget(id, bounds) { currentOnDrop(it) })
    }
}
