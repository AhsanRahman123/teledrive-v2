package com.drdisagree.teledrive.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.SelectionPropertyFile
import com.drdisagree.teledrive.domain.model.selectionPropertiesOf
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionPropertiesTest {

    @Test
    fun `breakdowns exact bytes and top twenty`() {
        val files = (1..25).map { i ->
            SelectionPropertyFile(
                name = "movie$i.MP4",
                sizeBytes = i * 100L,
                category = FileCategory.VIDEO,
                mimeType = "video/mp4"
            )
        } + SelectionPropertyFile(
            "notes", 50L, FileCategory.DOCUMENT, "text/plain"
        )
        val properties = selectionPropertiesOf(files, folderCount = 3)
        assertEquals(26, properties.fileCount)
        assertEquals(3, properties.folderCount)
        assertEquals(25 * 26 / 2 * 100L + 50L, properties.totalBytes)
        assertEquals("VIDEO", properties.byCategory.first().label)
        assertEquals(25, properties.byCategory.first().fileCount)
        assertEquals(".mp4", properties.byType.first().label)
        assertEquals(20, properties.largest.size)
        assertEquals("movie25.MP4", properties.largest.first().name)
        assertEquals(2500L, properties.largest.first().sizeBytes)
        assertTrue(properties.byType.any { it.label == "text/plain" })
    }

    @Test
    fun `dao counts distinct deep files and folders once`(): Unit = runBlocking {
        val dbFile = File.createTempFile("teledrive", ".db")
        val database = Room.databaseBuilder<TeleDriveDatabase>(
            name = dbFile.absolutePath
        ).setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        try {
            val folders = database.folderDao()
            val files = database.fileDao()
            fun folder(id: String, parentId: String?) = FolderEntity(
                id = id, chatId = -1001, parentId = parentId, name = id,
                createdAt = 1L, modifiedAt = 1L
            )
            fun file(id: String, folderId: String?, size: Long) = FileEntity(
                id = id, folderId = folderId, name = "$id.mkv",
                sizeBytes = size, mimeType = "video/x-matroska",
                category = FileCategory.VIDEO, localPath = null,
                contentHash = null, chatId = -1001, messageId = 9L,
                remoteFileId = null, remoteUniqueId = null,
                backupState = BackupState.BACKED_UP,
                createdAt = 1L, modifiedAt = 1L, addedAt = 1L
            )
            folders.upsert(folder("root", null))
            folders.upsert(folder("child", "root"))
            folders.upsert(folder("empty", "child"))
            files.upsert(file("loose", null, 100))
            files.upsert(file("inRoot", "root", 200))
            files.upsert(file("inChild", "child", 400))

            // inRoot selected loose AND inside root: once. Nested
            // root+child selection: folders counted once, deep.
            val rows = files.selectionPropertyFiles(
                fileIds = listOf("loose", "inRoot"),
                folderIds = listOf("root", "child")
            )
            val folderCount = files.selectionPropertyFolderCount(
                listOf("root", "child")
            )
            val properties = selectionPropertiesOf(
                rows.map {
                    SelectionPropertyFile(
                        it.name, it.sizeBytes, it.category, it.mimeType
                    )
                },
                folderCount
            )
            assertEquals(3, properties.fileCount)
            assertEquals(700L, properties.totalBytes)
            assertEquals(3, properties.folderCount)
            assertEquals(".mkv", properties.byType.single().label)
        } finally {
            database.close()
            dbFile.delete()
        }
    }
}
