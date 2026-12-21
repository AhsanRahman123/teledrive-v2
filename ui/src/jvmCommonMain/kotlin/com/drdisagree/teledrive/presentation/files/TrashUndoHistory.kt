package com.drdisagree.teledrive.presentation.files

import com.drdisagree.teledrive.core.common.runGuarded
import com.drdisagree.teledrive.domain.repository.TrashRepository

/**
 * One destination's undo/redo for trashing (Ctrl+Z / Ctrl+Shift+Z):
 * the last batch this destination sent to the trash can be restored,
 * and restoring it can itself be undone by re-trashing. Files has its
 * own richer history (move/copy/trash); every other destination that
 * trashes shares this, so Ctrl+Z means the same thing everywhere.
 * Permanent deletion is deliberately not recorded — it cannot be undone.
 */
class TrashUndoHistory(private val trashRepository: TrashRepository) {

    private data class Batch(val fileIds: List<String>, val folderIds: List<String>, val trashed: Boolean)

    private val undoStack = ArrayDeque<Batch>()
    private val redoStack = ArrayDeque<Batch>()

    fun recordTrashed(fileIds: List<String>, folderIds: List<String> = emptyList()) {
        if (fileIds.isEmpty() && folderIds.isEmpty()) return
        undoStack.addLast(Batch(fileIds, folderIds, trashed = true))
        redoStack.clear()
    }

    /** A restore done in Trash is undoable the other way: undo re-trashes it. */
    fun recordRestored(fileIds: List<String>, folderIds: List<String> = emptyList()) {
        if (fileIds.isEmpty() && folderIds.isEmpty()) return
        undoStack.addLast(Batch(fileIds, folderIds, trashed = false))
        redoStack.clear()
    }

    suspend fun undo(): Boolean {
        val batch = undoStack.removeLastOrNull() ?: return false
        val done = runGuarded(onFailure = {}) {
            apply(batch, toTrash = !batch.trashed)
            true
        } ?: false
        if (!done) {
            undoStack.addLast(batch)
            return false
        }
        redoStack.addLast(batch)
        return true
    }

    suspend fun redo(): Boolean {
        val batch = redoStack.removeLastOrNull() ?: return false
        val done = runGuarded(onFailure = {}) {
            apply(batch, toTrash = batch.trashed)
            true
        } ?: false
        if (!done) {
            redoStack.addLast(batch)
            return false
        }
        undoStack.addLast(batch)
        return true
    }

    private suspend fun apply(batch: Batch, toTrash: Boolean) {
        if (toTrash) {
            if (batch.fileIds.isNotEmpty()) trashRepository.moveFilesToTrash(batch.fileIds)
            batch.folderIds.forEach { trashRepository.moveFolderToTrash(it) }
        } else {
            if (batch.fileIds.isNotEmpty()) trashRepository.restoreFiles(batch.fileIds)
            batch.folderIds.forEach { trashRepository.restoreFolder(it) }
        }
    }
}
