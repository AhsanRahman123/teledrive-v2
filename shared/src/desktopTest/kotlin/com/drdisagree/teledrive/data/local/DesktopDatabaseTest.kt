package com.drdisagree.teledrive.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.telegram.TelegramProxyType
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.data.local.entity.ProxyEntity
import com.drdisagree.teledrive.data.local.entity.ThumbnailJobEntity
import com.drdisagree.teledrive.data.local.entity.ThumbnailPolicyEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopDatabaseTest {

    private fun openDatabase(file: File): TeleDriveDatabase =
        Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    @Test
    fun `proxy row survives a round trip`() = runBlocking {
        val file = File.createTempFile("teledrive", ".db")
        val database = openDatabase(file)
        try {
            val proxy = ProxyEntity(
                id = "p1",
                label = "Test",
                type = TelegramProxyType.SOCKS5,
                host = "127.0.0.1",
                port = 1080,
                addedAt = 42L
            )
            database.proxyDao().upsert(proxy)
            assertEquals(listOf(proxy), database.proxyDao().all())
        } finally {
            database.close()
            file.delete()
        }
    }

    @Test
    fun `raw file query runs against an empty database`() = runBlocking {
        val file = File.createTempFile("teledrive", ".db")
        val database = openDatabase(file)
        try {
            val ids = database.fileDao().idList(FileQueryBuilder.buildIds(FileQuerySpec()))
            assertTrue(ids.isEmpty())
        } finally {
            database.close()
            file.delete()
        }
    }

    @Test
    fun `thumbnail policy chooses the nearest folder rule and then file override`() = runBlocking {
        val file = File.createTempFile("teledrive", ".db")
        val database = openDatabase(file)
        try {
            database.folderDao().upsert(
                FolderEntity(
                    id = "parent",
                    chatId = 7L,
                    parentId = null,
                    name = "Parent",
                    createdAt = 1L,
                    modifiedAt = 1L
                )
            )
            database.folderDao().upsert(
                FolderEntity(
                    id = "child",
                    chatId = 7L,
                    parentId = "parent",
                    name = "Child",
                    createdAt = 1L,
                    modifiedAt = 1L
                )
            )
            database.fileDao().upsert(
                FileEntity(
                    id = "photo",
                    folderId = "child",
                    name = "photo.jpg",
                    sizeBytes = 1024L,
                    mimeType = "image/jpeg",
                    category = FileCategory.IMAGE,
                    localPath = null,
                    contentHash = null,
                    chatId = 7L,
                    messageId = null,
                    remoteFileId = null,
                    remoteUniqueId = null,
                    backupState = BackupState.NONE,
                    createdAt = 1L,
                    modifiedAt = 1L,
                    addedAt = 1L
                )
            )
            val policies = database.thumbnailPolicyDao()
            policies.upsert(
                ThumbnailPolicyEntity("FOLDER", "parent", "AUTOMATIC", 1L)
            )
            assertEquals("AUTOMATIC", policies.effectivePolicy("photo"))

            policies.upsert(
                ThumbnailPolicyEntity("FOLDER", "child", "MANUAL_ONLY", 2L)
            )
            assertEquals("MANUAL_ONLY", policies.effectivePolicy("photo"))

            policies.upsert(
                ThumbnailPolicyEntity("FILE", "photo", "AUTOMATIC", 3L)
            )
            assertEquals("AUTOMATIC", policies.effectivePolicy("photo"))
        } finally {
            database.close()
            file.delete()
        }
    }

    @Test
    fun `thumbnail jobs are durable database rows`() = runBlocking {
        val file = File.createTempFile("teledrive", ".db")
        val database = openDatabase(file)
        try {
            val job = ThumbnailJobEntity(
                fileId = "photo",
                queuedAt = 123L,
                attempts = 1,
                force = true
            )
            database.thumbnailJobDao().enqueue(job)

            assertEquals(listOf(job), database.thumbnailJobDao().next(10))
            assertEquals(1, database.thumbnailJobDao().count())

            database.thumbnailJobDao().recordAttempt("photo", 456L)
            assertEquals(2, database.thumbnailJobDao().next(1).single().attempts)
            database.thumbnailJobDao().delete("photo")
            assertEquals(0, database.thumbnailJobDao().count())
        } finally {
            database.close()
            file.delete()
        }
    }
}
