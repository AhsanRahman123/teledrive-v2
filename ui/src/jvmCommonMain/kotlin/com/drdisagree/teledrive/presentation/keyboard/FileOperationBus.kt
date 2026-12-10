package com.drdisagree.teledrive.presentation.keyboard

/**
 * Lets shell-level commands (palette, custom commands) reach the
 * Files screen's undo/redo stacks, which live in its view model.
 * The composed Files screen registers its handlers; the most recent
 * registration wins. Returns false when no Files screen is alive.
 */
object FileOperationBus {

    private var undoHandler: (() -> Unit)? = null
    private var redoHandler: (() -> Unit)? = null
    private var owner: Any? = null

    @Synchronized
    fun register(owner: Any, undo: () -> Unit, redo: () -> Unit): () -> Unit {
        this.owner = owner
        undoHandler = undo
        redoHandler = redo
        return {
            synchronized(this) {
                if (this.owner === owner) {
                    this.owner = null
                    undoHandler = null
                    redoHandler = null
                }
            }
        }
    }

    fun undo(): Boolean {
        val handler = synchronized(this) { undoHandler } ?: return false
        handler()
        return true
    }

    fun redo(): Boolean {
        val handler = synchronized(this) { redoHandler } ?: return false
        handler()
        return true
    }
}
