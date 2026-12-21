package com.drdisagree.teledrive.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Slice 9 DAO truth: selection totals union loose files with folder
 * trees (each file once), and Local Copies reads every drive.
 */
class SelectionTotalsDaoTest {

    private fun openDatabase(file: File): TeleDriveDatabase =
        Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    private fun folder(
        id: String,
        parentId: String?,
        chatId: Long,
        trashedAt: Long? = null,
        preTrashParentId: String? = null
    ) = FolderEntity(
        id = id,
        chatId = chatId,
        parentId = parentId,
        name = id,
        createdAt = 1L,
        modifiedAt = 1L,
        trashedAt = trashedAt,
        preTrashParentId = preTrashParentId
    )

    private fun file(
        id: String,
        folderId: String?,
        size: Long,
        chatId: Long?,
        localPath: String? = null,
        messageId: Long? = 9L,
        trashedAt: Long? = null,
        preTrashFolderId: String? = null
    ) = FileEntity(
        id = id,
        folderId = folderId,
        name = id,
        sizeBytes = size,
        mimeType = "video/mp4",
        category = FileCategory.VIDEO,
        localPath = localPath,
        contentHash = null,
        chatId = chatId,
        messageId = messageId,
        remoteFileId = null,
        remoteUniqueId = null,
        backupState = BackupState.BACKED_UP,
        trashedAt = trashedAt,
        preTrashFolderId = preTrashFolderId,
        createdAt = 1L,
        modifiedAt = 1L,
        addedAt = 1L
    )

    @Test
    fun `selection totals union loose files and folder trees once`() =
        runBlocking {
            val dbFile = File.createTempFile("teledrive", ".db")
            val database = openDatabase(dbFile)
            try {
                val folders = database.folderDao()
                val files = database.fileDao()
                folders.upsert(folder("root", null, -1001))
                folders.upsert(folder("child", "root", -1001))
                files.upsert(file("loose", null, 100, -1001))
                files.upsert(file("inRoot", "root", 200, -1001))
                files.upsert(file("inChild", "child", 400, -1001))
                files.upsert(file("trashed", "child", 800, -1001, trashedAt = 5L))
                files.upsert(file("elsewhere", null, 1600, -1001))

                // Loose + folder, with inRoot also selected loose:
                // counted once. Trashed and unselected excluded.
                val totals = files.observeSelectionTotals(
                    fileIds = listOf("loose", "inRoot"),
                    folderIds = listOf("root")
                ).first()
                assertEquals(3, totals.fileCount)
                assertEquals(700L, totals.totalBytes)

                // Folders only (sentinel for the empty file list).
                val folderOnly = files.observeSelectionTotals(
                    fileIds = listOf(""),
                    folderIds = listOf("child")
                ).first()
                assertEquals(1, folderOnly.fileCount)
                assertEquals(400L, folderOnly.totalBytes)
            } finally {
                database.close()
                dbFile.delete()
            }
        }

    @Test
    fun `local copies read every drive, local only and trashed excluded`() =
        runBlocking {
            val dbFile = File.createTempFile("teledrive", ".db")
            val database = openDatabase(dbFile)
            try {
                val files = database.fileDao()
                files.upsert(
                    file("a", null, 10, -1001, localPath = "C:/a")
                )
                files.upsert(
                    file("b", null, 10, -1002, localPath = "C:/b")
                )
                files.upsert(
                    file(
                        "localOnly", null, 10, null,
                        localPath = "C:/c", messageId = null
                    )
                )
                files.upsert(
                    file(
                        "trashed", null, 10, -1001,
                        localPath = "C:/d", trashedAt = 5L
                    )
                )
                files.upsert(file("noCopy", null, 10, -1002))

                val copies = files.observeLocalCopiesAllDrives().first()
                assertEquals(
                    listOf("a", "b"),
                    copies.map { it.id }.sorted()
                )
            } finally {
                database.close()
                dbFile.delete()
            }
        }

    @Test
    fun `trashed selection totals and properties walk pre-trash links`() =
        runBlocking {
            // Guardian F2: Trash Properties + live bar size. Trashing
            // nulls folderId/parentId and records the original parent
            // in preTrashFolderId/preTrashParentId, so the trashed
            // queries must walk those links and count trashed rows
            // only — the live queries read 0 here by design.
            val dbFile = File.createTempFile("teledrive", ".db")
            val database = openDatabase(dbFile)
            try {
                val folders = database.folderDao()
                val files = database.fileDao()
                // Trashed tree: root -> child, as moveFolderToTrash
                // leaves it (parentId null, preTrashParentId set).
                folders.upsert(
                    folder("troot", null, -1001, trashedAt = 5L)
                )
                folders.upsert(
                    folder(
                        "tchild", null, -1001,
                        trashedAt = 5L, preTrashParentId = "troot"
                    )
                )
                folders.upsert(folder("liveRoot", null, -1001))
                files.upsert(
                    file(
                        "looseTrashed", null, 100, -1001, trashedAt = 5L
                    )
                )
                files.upsert(
                    file(
                        "inRoot", null, 200, -1001, trashedAt = 5L,
                        preTrashFolderId = "troot"
                    )
                )
                files.upsert(
                    file(
                        "inChild", null, 400, -1001, trashedAt = 5L,
                        preTrashFolderId = "tchild"
                    )
                )
                // A live file must never inflate a trash selection,
                // even with a stale pre-trash link.
                files.upsert(
                    file(
                        "liveInTree", "liveRoot", 800, -1001,
                        preTrashFolderId = "tchild"
                    )
                )
                files.upsert(
                    file("elsewhereTrashed", null, 1600, -1001, trashedAt = 5L)
                )

                // Loose + folder tree, inRoot also selected loose:
                // counted once. Live and unselected excluded.
                val totals = files.observeTrashedSelectionTotals(
                    fileIds = listOf("looseTrashed", "inRoot"),
                    folderIds = listOf("troot")
                ).first()
                assertEquals(3, totals.fileCount)
                assertEquals(700L, totals.totalBytes)

                // Properties rows + deep folder count agree.
                val rows = files.trashedSelectionPropertyFiles(
                    fileIds = listOf("looseTrashed", "inRoot"),
                    folderIds = listOf("troot")
                )
                assertEquals(
                    listOf("inChild", "inRoot", "looseTrashed"),
                    rows.map { it.name }.sorted()
                )
                assertEquals(
                    700L, rows.sumOf { it.sizeBytes }
                )
                assertEquals(
                    2,
                    files.trashedSelectionPropertyFolderCount(
                        listOf("troot")
                    )
                )

                // A live folder id seeds nothing in Trash.
                val liveSeed = files.observeTrashedSelectionTotals(
                    fileIds = listOf(""),
                    folderIds = listOf("liveRoot")
                ).first()
                assertEquals(0, liveSeed.fileCount)
                assertEquals(0L, liveSeed.totalBytes)
                assertEquals(
                    0,
                    files.trashedSelectionPropertyFolderCount(
                        listOf("liveRoot")
                    )
                )
            } finally {
                database.close()
                dbFile.delete()
            }
        }
}
