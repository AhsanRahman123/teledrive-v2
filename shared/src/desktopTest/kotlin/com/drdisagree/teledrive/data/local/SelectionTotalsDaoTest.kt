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

    private fun folder(id: String, parentId: String?, chatId: Long) =
        FolderEntity(
            id = id,
            chatId = chatId,
            parentId = parentId,
            name = id,
            createdAt = 1L,
            modifiedAt = 1L
        )

    private fun file(
        id: String,
        folderId: String?,
        size: Long,
        chatId: Long?,
        localPath: String? = null,
        messageId: Long? = 9L,
        trashedAt: Long? = null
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
}
