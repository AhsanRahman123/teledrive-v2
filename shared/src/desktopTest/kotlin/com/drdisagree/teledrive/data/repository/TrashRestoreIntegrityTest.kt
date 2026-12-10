package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.crypto.SecureFileDeleter
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.data.local.FileQueryBuilder
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.TrashItem
import com.drdisagree.teledrive.domain.repository.TransferRepository
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Failure classes 8 and 9 as regression tests (spec Part 10.1): putting
 * files in trash must never break the catalogue (the index every listing
 * and search reads), and restore must land items exactly back — including
 * the force-close shape of the 2026-12-03 device gate, where a cold
 * repository over the persisted database restores a mixed trash cleanly.
 */
class TrashRestoreIntegrityTest {

    private val harness = SyncHarness()
    private val db = harness.database
    private val trash = newTrashRepository()

    @After
    fun tearDown() = harness.close()

    private fun newTrashRepository(): TrashRepositoryImpl {
        val transferStub = Proxy.newProxyInstance(
            TransferRepository::class.java.classLoader,
            arrayOf(TransferRepository::class.java)
        ) { _, method, _ ->
            if (method.name == "cancelForFiles") Unit
            else throw UnsupportedOperationException(method.name)
        } as TransferRepository
        return TrashRepositoryImpl(
            storagePaths = harness.storagePaths,
            fileDao = db.fileDao(),
            folderDao = db.folderDao(),
            backupDao = db.backupDao(),
            thumbnailDao = db.thumbnailDao(),
            telegramClient = harness.telegram,
            secureFileDeleter = SecureFileDeleter(),
            publishScheduler = harness.scheduler,
            pendingDeleteDao = db.pendingDeleteDao(),
            filePartDao = db.filePartDao(),
            activeChannel = harness.activeChannel,
            transferRepository = transferStub,
            tombstoneDao = db.folderTombstoneDao()
        )
    }

    private suspend fun folder(id: String, parentId: String? = null, name: String = id) {
        db.folderDao().upsert(
            FolderEntity(
                id = id,
                chatId = TEST_CHAT,
                parentId = parentId,
                name = name,
                createdAt = 1,
                modifiedAt = 1
            )
        )
    }

    private suspend fun file(id: String, folderId: String?, name: String = "$id.txt") {
        db.fileDao().upsert(
            FileEntity(
                id = id,
                folderId = folderId,
                name = name,
                sizeBytes = 10,
                mimeType = "text/plain",
                category = FileCategory.DOCUMENT,
                localPath = null,
                contentHash = null,
                chatId = TEST_CHAT,
                messageId = null,
                remoteFileId = null,
                remoteUniqueId = null,
                backupState = BackupState.BACKED_UP,
                createdAt = 1,
                modifiedAt = 1,
                addedAt = 1
            )
        )
    }

    /** The catalogue read every listing and search is built on. */
    private suspend fun catalogueIds(folderId: String?): List<String> =
        db.fileDao().idList(
            FileQueryBuilder.buildIds(
                FileQuerySpec(
                    chatId = TEST_CHAT,
                    folderId = folderId,
                    filterByFolder = true
                )
            )
        )

    private suspend fun everywhereIds(): List<String> =
        db.fileDao().idList(FileQueryBuilder.buildIds(FileQuerySpec(chatId = TEST_CHAT)))

    @Test
    fun `trashing a file hides it from the catalogue and restore lands it back exactly`() =
        runBlocking {
            folder("fold", name = "Documents")
            file("f1", "fold")
            file("f2", "fold")
            assertEquals(listOf("f1", "f2"), catalogueIds("fold").sorted())

            assertTrue(trash.moveFilesToTrash(listOf("f1")) is AppResult.Success)

            // Class 8: the catalogue (folder listing + everywhere search)
            // no longer surfaces the file, and its sibling is untouched.
            assertEquals(listOf("f2"), catalogueIds("fold"))
            assertEquals(listOf("f2"), everywhereIds())
            // The trash names the original location (Part 10.1).
            val roots = trash.observeTrash().first()
            val trashed = roots.single() as TrashItem.File
            assertEquals("f1", trashed.id)
            assertEquals("Documents", trashed.originalFolderName)
            // The change is marked for publish, so sync carries it.
            assertTrue(db.fileDao().byId("f1")!!.pendingPublish)

            assertTrue(trash.restoreFiles(listOf("f1")) is AppResult.Success)

            // Class 9: back in exactly the folder it came from.
            val restored = db.fileDao().byId("f1")!!
            assertEquals("fold", restored.folderId)
            assertNull(restored.trashedAt)
            assertNull(restored.preTrashFolderId)
            assertEquals(listOf("f1", "f2"), catalogueIds("fold").sorted())
            assertTrue(trash.observeTrash().first().isEmpty())
        }

    @Test
    fun `trashing and restoring a folder tree keeps the whole tree intact`() = runBlocking {
        folder("a")
        folder("b", parentId = "a")
        file("f1", "b")
        file("f2", "a")

        assertTrue(trash.moveFolderToTrash("a") is AppResult.Success)
        assertTrue(everywhereIds().isEmpty())
        assertEquals(setOf("a"), trash.observeTrash().first().map { it.id }.toSet())

        assertTrue(trash.restoreFolder("a") is AppResult.Success)

        val b = db.folderDao().byId("b")!!
        assertEquals("a", b.parentId)
        assertNull(b.trashedAt)
        assertEquals("b", db.fileDao().byId("f1")!!.folderId)
        assertEquals(listOf("f1"), catalogueIds("b"))
        assertEquals(listOf("f2"), catalogueIds("a"))
        assertTrue(trash.observeTrash().first().isEmpty())
    }

    @Test
    fun `restore lands at the root when the original folder is gone for good`() = runBlocking {
        folder("fold")
        file("f1", "fold")
        trash.moveFilesToTrash(listOf("f1"))
        db.folderDao().delete("fold")

        assertTrue(trash.restoreFiles(listOf("f1")) is AppResult.Success)

        val restored = db.fileDao().byId("f1")!!
        assertNull(restored.folderId)
        assertNull(restored.trashedAt)
        assertEquals(listOf("f1"), catalogueIds(null))
    }

    @Test
    fun `restoring a folder lands at the root when its parent is gone for good`() = runBlocking {
        folder("parent")
        folder("child", parentId = "parent")
        file("f1", "child")
        // The child becomes a trash root of its own (detached, with its
        // original parent recorded). The parent row then goes away for
        // good — arranged at the DAO level, as the file case above,
        // because the repository's permanent delete rightly takes a
        // trashed folder's whole recorded tree with it.
        trash.moveFolderToTrash("child")
        db.folderDao().delete("parent")

        assertTrue(trash.restoreFolder("child") is AppResult.Success)

        val child = db.folderDao().byId("child")!!
        assertNull(child.parentId)
        assertNull(child.trashedAt)
        assertEquals(listOf("f1"), catalogueIds("child"))
    }

    @Test
    fun `restoring a file brings its trashed ancestors back with it`() = runBlocking {
        folder("parent")
        folder("child", parentId = "parent")
        file("f1", "child")
        trash.moveFolderToTrash("parent")
        assertTrue(db.folderDao().byId("child")!!.trashedAt != null)

        assertTrue(trash.restoreFiles(listOf("f1")) is AppResult.Success)

        assertNull(db.folderDao().byId("parent")!!.trashedAt)
        assertNull(db.folderDao().byId("child")!!.trashedAt)
        assertEquals("child", db.fileDao().byId("f1")!!.folderId)
        assertEquals(listOf("f1"), catalogueIds("child"))
    }

    @Test
    fun `a cold repository restores a mixed trash after a force close`() = runBlocking {
        // The §10.1 gate case shape: 8 items trashed, the app dies, and a
        // cold start (startup repair + a fresh repository, no in-memory
        // state) restores everything with the banner state consistent.
        folder("fold")
        file("inside", "fold")
        (1..6).forEach { file("root$it", null) }
        file("loose", null)
        trash.moveFilesToTrash(listOf("loose", "root1", "root2", "root3", "root4", "root5", "root6"))
        trash.moveFolderToTrash("fold")
        assertEquals(8, trash.observeTrash().first().size)
        assertTrue(everywhereIds().isEmpty())

        val cold = newTrashRepository()
        cold.repairTrashTree()
        assertTrue(cold.restoreAll() is AppResult.Success)

        assertTrue(cold.observeTrash().first().isEmpty())
        assertEquals("fold", db.fileDao().byId("inside")!!.folderId)
        assertEquals(
            ((1..6).map { "root$it" } + listOf("loose")).sorted(),
            catalogueIds(null).sorted()
        )
        assertEquals(listOf("inside"), catalogueIds("fold"))
    }

    @Test
    fun `restore to a chosen folder lands the items there instead`() = runBlocking {
        folder("origin")
        folder("destination")
        file("f1", "origin")
        folder("sub", parentId = "origin")
        file("inside", "sub")
        trash.moveFilesToTrash(listOf("f1"))
        trash.moveFolderToTrash("sub")

        assertTrue(trash.restoreFilesTo(listOf("f1"), "destination") is AppResult.Success)
        assertTrue(trash.restoreFolderTo("sub", "destination") is AppResult.Success)

        assertEquals("destination", db.fileDao().byId("f1")!!.folderId)
        assertEquals("destination", db.folderDao().byId("sub")!!.parentId)
        assertEquals("sub", db.fileDao().byId("inside")!!.folderId)
        assertEquals(listOf("f1"), catalogueIds("destination"))
        assertEquals(listOf("inside"), catalogueIds("sub"))
        assertTrue(trash.observeTrash().first().isEmpty())
    }

    @Test
    fun `restoreAll restores files and folders together`() = runBlocking {
        folder("fold")
        file("inside", "fold")
        file("loose", null)
        trash.moveFilesToTrash(listOf("loose"))
        trash.moveFolderToTrash("fold")

        assertTrue(trash.restoreAll() is AppResult.Success)

        assertTrue(trash.observeTrash().first().isEmpty())
        assertEquals(listOf("loose"), catalogueIds(null))
        assertEquals(listOf("inside"), catalogueIds("fold"))
    }
}
