package com.drdisagree.teledrive.desktop.directlook

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.drdisagree.teledrive.domain.model.DriveFile
import kotlin.math.pow

/**
 * DirectLook's navigation and zoom state (spec Part 4), kept free of
 * composables so the folder-scope and key rules are unit-testable.
 *
 * The scope is exactly the folder's file list handed in at open time
 * (§0.6): [next]/[previous] clamp at both ends and never leave it.
 * The zoom factor is one value for the whole overlay session — it
 * persists while moving between items, as the spec requires — and is
 * shared by the image transform and the text scale.
 */
class DirectLookState(
    val files: List<DriveFile>,
    initialIndex: Int
) {

    var index by mutableIntStateOf(
        if (files.isEmpty()) 0 else initialIndex.coerceIn(0, files.lastIndex)
    )
        private set

    val current: DriveFile? get() = files.getOrNull(index)

    var zoomFactor by mutableFloatStateOf(1f)
        private set

    /** Move to the next file in the folder; false when already at the last one. */
    fun next(): Boolean {
        if (index >= files.lastIndex) return false
        index++
        return true
    }

    /** Move to the previous file in the folder; false when already at the first one. */
    fun previous(): Boolean {
        if (index <= 0) return false
        index--
        return true
    }

    fun zoomIn() = zoomBySteps(1f)

    fun zoomOut() = zoomBySteps(-1f)

    /** Wheel zoom: positive [steps] zoom in, negative out; fractional steps allowed. */
    fun zoomBySteps(steps: Float) {
        zoomFactor = (zoomFactor * ZOOM_STEP.pow(steps)).coerceIn(MIN_ZOOM, MAX_ZOOM)
    }

    fun zoomReset() {
        zoomFactor = 1f
    }

    /** Apply a decided key action; returns true when the action was consumed. */
    fun apply(action: DirectLookAction): Boolean = when (action) {
        DirectLookAction.NEXT -> {
            next()
            true
        }

        DirectLookAction.PREVIOUS -> {
            previous()
            true
        }

        DirectLookAction.ZOOM_IN -> {
            zoomIn()
            true
        }

        DirectLookAction.ZOOM_OUT -> {
            zoomOut()
            true
        }

        DirectLookAction.ZOOM_RESET -> {
            zoomReset()
            true
        }

        else -> false
    }

    companion object {
        const val MIN_ZOOM = 0.25f
        const val MAX_ZOOM = 8f
        const val ZOOM_STEP = 1.25f
    }
}

/** The keys the overlay's command layer understands, translated from real key events. */
enum class DirectLookKey {
    SPACE,
    ESCAPE,
    LEFT,
    RIGHT,
    W,
    E,
    ENTER,
    EQUALS,
    MINUS,
    ZERO,
    OTHER
}

data class DirectLookKeyEvent(
    val key: DirectLookKey,
    val ctrl: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
    val meta: Boolean = false
)

enum class DirectLookAction {
    CLOSE,
    NEXT,
    PREVIOUS,
    ZOOM_IN,
    ZOOM_OUT,
    ZOOM_RESET,
    OPEN_FULL,
    NONE
}

/**
 * The overlay's key discipline (spec Part 4):
 *
 * - Esc closes; Space again closes; ←/→ walk the folder EXCEPT on
 *   audio/video pages (archive-entry media included), where they
 *   are the player's seek keys and pass through (2.1.9, same rule
 *   as the full preview; W/E switching is suspended here); Enter opens
 *   the full viewer; Ctrl+= / Ctrl+− / Ctrl+0 zoom.
 * - Everything else is [DirectLookAction.NONE] — **not consumed**.
 *   Plain typing, and the media keys the embedded player owns (K, F,
 *   volume, …), pass through to the focused content and can never leak
 *   into the list behind the overlay, because focus lives inside the
 *   overlay while it is open.
 */
object DirectLookKeys {

    fun decide(
        event: DirectLookKeyEvent,
        seekPage: Boolean = false
    ): DirectLookAction {
        val plain = !event.ctrl && !event.alt && !event.meta
        return when {
            event.key == DirectLookKey.ESCAPE && plain -> DirectLookAction.CLOSE
            event.key == DirectLookKey.SPACE && plain && !event.shift -> DirectLookAction.CLOSE
            // Seek page: arrows belong to the player, never folder
            // switching. NONE = not consumed here.
            seekPage && (event.key == DirectLookKey.LEFT ||
                event.key == DirectLookKey.RIGHT) -> DirectLookAction.NONE
            event.key == DirectLookKey.LEFT && plain && !event.shift -> DirectLookAction.PREVIOUS
            event.key == DirectLookKey.RIGHT && plain && !event.shift -> DirectLookAction.NEXT
            // W/E walk files/entries here too (viewer overhaul):
            // the preview route is suspended behind this overlay,
            // so the overlay owns W/E itself; Shift (capital)
            // still switches, Ctrl/Alt/Meta never do. Typing is
            // guarded by the host before decide() is consulted.
            event.key == DirectLookKey.W && plain -> DirectLookAction.PREVIOUS
            event.key == DirectLookKey.E && plain -> DirectLookAction.NEXT
            event.key == DirectLookKey.ENTER && plain && !event.shift -> DirectLookAction.OPEN_FULL
            event.ctrl && !event.alt && !event.meta && event.key == DirectLookKey.EQUALS ->
                DirectLookAction.ZOOM_IN

            event.ctrl && !event.alt && !event.meta && !event.shift &&
                    event.key == DirectLookKey.MINUS -> DirectLookAction.ZOOM_OUT

            event.ctrl && !event.alt && !event.meta && !event.shift &&
                    event.key == DirectLookKey.ZERO -> DirectLookAction.ZOOM_RESET

            else -> DirectLookAction.NONE
        }
    }
}
