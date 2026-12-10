package com.drdisagree.teledrive.presentation.files

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.model.TrashItem
import com.drdisagree.teledrive.domain.repository.TrashRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileClipboardAndTrashUndoTest {

    @Test
    fun `a copy stays on the clipboard and a cut is taken once`() {
        val clipboard = FileClipboard()

        clipboard.copy(CutItems(listOf("a"), emptyList()))
        assertFalse(clipboard.peek()!!.isCut)
        // Paste reads a copy without clearing it, so it pastes again.
        assertEquals(listOf("a"), clipboard.peek()!!.fileIds)
        assertEquals(listOf("a"), clipboard.peek()!!.fileIds)

        clipboard.cut(CutItems(listOf("b"), listOf("folder")))
        assertTrue(clipboard.peek()!!.isCut)
        assertEquals(listOf("b"), clipboard.take()!!.fileIds)
        assertNull(clipboard.peek())
    }

    @Test
    fun `undo restores the last trashed batch and redo re-trashes it`() = runBlocking {
        val trash = FakeTrashRepository()
        val history = TrashUndoHistory(trash)

        assertFalse(history.undo())
        history.recordTrashed(listOf("a", "b"), listOf("folder"))
        assertTrue(history.undo())
        assertEquals(listOf(listOf("a", "b")), trash.restoredFiles)
        assertEquals(listOf("folder"), trash.restoredFolders)

        assertTrue(history.redo())
        assertEquals(listOf(listOf("a", "b")), trash.trashedFiles)
        assertEquals(listOf("folder"), trash.trashedFolders)

        // A fresh batch clears the redo stack.
        assertTrue(history.undo())
        history.recordTrashed(listOf("c"))
        assertFalse(history.redo())
    }

    @Test
    fun `undo of a restore re-trashes and redo restores again`() = runBlocking {
        val trash = FakeTrashRepository()
        val history = TrashUndoHistory(trash)

        history.recordRestored(listOf("a"))
        assertTrue(history.undo())
        assertEquals(listOf(listOf("a")), trash.trashedFiles)
        assertTrue(history.redo())
        assertEquals(listOf(listOf("a")), trash.restoredFiles)
    }

    private class FakeTrashRepository : TrashRepository {
        val trashedFiles = mutableListOf<List<String>>()
        val trashedFolders = mutableListOf<String>()
        val restoredFiles = mutableListOf<List<String>>()
        val restoredFolders = mutableListOf<String>()

        override fun observeTrash(): Flow<List<TrashItem>> = flowOf(emptyList())
        override suspend fun repairTrashTree() = Unit
        override suspend fun trashedChildCounts(folderIds: List<String>) =
            emptyMap<String, Int>()

        override suspend fun trashedChildren(folderId: String) = emptyList<TrashItem>()

        override suspend fun moveFilesToTrash(ids: List<String>): AppResult<Unit> {
            trashedFiles += ids
            return AppResult.Success(Unit)
        }

        override suspend fun moveFolderToTrash(id: String): AppResult<Unit> {
            trashedFolders += id
            return AppResult.Success(Unit)
        }

        override suspend fun restoreFiles(ids: List<String>): AppResult<Unit> {
            restoredFiles += ids
            return AppResult.Success(Unit)
        }

        override suspend fun restoreFolder(id: String): AppResult<Unit> {
            restoredFolders += id
            return AppResult.Success(Unit)
        }

        override suspend fun restoreFilesTo(
            ids: List<String>,
            targetFolderId: String?
        ): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun restoreFolderTo(
            id: String,
            targetFolderId: String?
        ): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun restoreAll(): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun deleteFilesPermanently(
            ids: List<String>
        ): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun deleteFolderPermanently(id: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun emptyTrash(): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun clearExpired(days: Int): AppResult<Int> =
            AppResult.Success(0)
    }
}
