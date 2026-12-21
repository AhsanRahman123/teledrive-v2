package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Seek-bar drag contract (2.1.11, song + video): while the
 * thumb is dragged the media keeps playing normally and NO
 * scrub seeks are issued — issuing a seek per drag step made
 * songs flicker with CD-skip noise. On release exactly one
 * seek jumps to the released position. Cancelling the drag
 * (Esc) issues no seek and the thumb returns to the live
 * position. Keyboard seek never passes through here.
 */
internal class SeekDragController {
    /** Dragged position while dragging; null when not dragging. */
    var targetMs by mutableStateOf<Long?>(null)
        private set

    private var cancelled = false

    val dragging: Boolean get() = targetMs != null

    /** Drag step: move thumb/readout only, never seek. */
    fun onDrag(valueMs: Long) {
        cancelled = false
        targetMs = valueMs
    }

    /** Cancel: no seek; thumb returns to the live position. */
    fun onCancel() {
        cancelled = true
        targetMs = null
    }

    /**
     * Release: returns the single seek target, or null when the
     * drag was cancelled / never started.
     */
    fun onRelease(): Long? {
        val target = if (cancelled) null else targetMs
        targetMs = null
        cancelled = false
        return target
    }
}
