package com.drdisagree.teledrive.data.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.StorageInspector
import com.drdisagree.teledrive.core.media.ThumbnailMemoryCache
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.CacheEntryEntity
import com.drdisagree.teledrive.data.local.entity.CacheEntryType
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.data.local.entity.ThumbnailEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.ThumbnailPolicy
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.ThumbnailTargetType
import com.drdisagree.teledrive.testing.unused
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Parity items 33-36: the restored settings tools run on the existing
 * cache/thumbnail tables — inventory, policies, queue and the Storage
 * Explorer delete allowlist.
 */
class SettingsToolsRepositoryTest {

    private class TestPaths(root: File) : AppStoragePaths {
        override val filesDir: File = File(root, "files").apply { mkdirs() }
        override val cacheDir: File = File(root, "cache").apply { mkdirs() }
        override val externalCacheDir: File? = null
        override val externalStorageRoot: File? = null
    }

    private fun openDatabase(file: File): TeleDriveDatabase =
        Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    private fun imageFile(id: String, folderId: String?) = FileEntity(
        id = id,
        folderId = folderId,
        name = "$id.jpg",
        sizeBytes = 1_000L,
        mimeType = "image/jpeg",
        category = FileCategory.IMAGE,
        localPath = null,
        contentHash = null,
        chatId = 7L,
        messageId = 1L,
        remoteFileId = null,
        remoteUniqueId = null,
        backupState = BackupState.BACKED_UP,
        createdAt = 1L,
        modifiedAt = 1L,
        addedAt = 1L
    )

    @Test
    fun `cache and thumbnail inventories, policies and queue round trip`() = runBlocking {
        val root = Files.createTempDirectory("teledrive-tools-test").toFile()
        val database = openDatabase(File(root, "test.db"))
        try {
            val paths = TestPaths(root)
            val repository = CacheRepositoryImpl(
                storagePaths = paths,
                telegramClient = object : TelegramClient by unused() {},
                cacheDao = database.cacheDao(),
                thumbnailDao = database.thumbnailDao(),
                storageInspector = StorageInspector(paths),
                thumbnailMemoryCache = object : ThumbnailMemoryCache {
                    override fun remove(fileId: String) = Unit
                    override fun clear() = Unit
                },
                fileDao = database.fileDao(),
                folderDao = database.folderDao(),
                thumbnailJobDao = database.thumbnailJobDao(),
                thumbnailPolicyDao = database.thumbnailPolicyDao()
            )
            database.folderDao().upsert(
                FolderEntity(
                    id = "folder",
                    chatId = 7L,
                    parentId = null,
                    name = "Photos",
                    createdAt = 1L,
                    modifiedAt = 1L
                )
            )
            database.fileDao().upsert(imageFile("cached", "folder"))
            database.fileDao().upsert(imageFile("missing", "folder"))
            val thumbnailFile = File(paths.cacheDir, "thumbnails/cached.jpg")
                .apply { parentFile.mkdirs(); writeBytes(ByteArray(40)) }
            database.thumbnailDao().upsert(
                ThumbnailEntity(
                    fileId = "cached",
                    path = thumbnailFile.absolutePath,
                    encrypted = false,
                    width = 10,
                    height = 10,
                    sizeBytes = 40L,
                    generatedAt = 2L,
                    lastAccessAt = 3L
                )
            )
            val previewFile = File(paths.cacheDir, "previews/missing.jpg")
                .apply { parentFile.mkdirs(); writeBytes(ByteArray(60)) }
            database.cacheDao().upsert(
                CacheEntryEntity(
                    path = previewFile.absolutePath,
                    fileId = "missing",
                    type = CacheEntryType.PREVIEW,
                    sizeBytes = 60L,
                    encrypted = false,
                    createdAt = 2L,
                    lastAccessAt = 3L
                )
            )

            val summary = repository.cacheManagerSummary()
            assertEquals(60L, summary.previewBytes)
            assertEquals(40L, summary.thumbnailBytes)
            assertEquals(1, summary.entryCount)

            // The ALL chip covers thumbnails too; each type chip
            // narrows folder totals and the entry list to its own rows.
            val folderRows = repository.cacheFolders(null)
            assertEquals(100L, folderRows.single().totalBytes)
            assertEquals(2, folderRows.single().entryCount)
            assertEquals(
                60L,
                repository.cacheFolders(null, typeFilter = "PREVIEW")
                    .single().totalBytes
            )
            assertEquals(
                40L,
                repository.cacheFolders(null, typeFilter = "THUMBNAIL")
                    .single().totalBytes
            )
            val entries = repository.cacheEntries("folder", 0, 10)
            assertEquals(
                listOf("missing.jpg", "cached.jpg"),
                entries.map { it.name }
            )
            assertEquals(
                listOf("cached.jpg"),
                repository.cacheEntries("folder", 0, 10, typeFilter = "THUMBNAIL")
                    .map { it.name }
            )

            val thumbSummary = repository.thumbnailManagerSummary()
            assertEquals(1, thumbSummary.cachedFiles)
            assertEquals(0, thumbSummary.pendingJobs)
            val thumbFolders = repository.thumbnailFolders(null)
            assertEquals(1, thumbFolders.single().generatedFiles)
            assertEquals(1, thumbFolders.single().missingFiles)

            // Folder policy is inherited by files; file override wins.
            repository.setThumbnailPolicy(
                ThumbnailTargetType.FOLDER, "folder", ThumbnailPolicy.AUTOMATIC
            )
            var rows = repository.thumbnailFiles("folder", 0, 10)
            assertTrue(rows.all { it.effectivePolicy == ThumbnailPolicy.AUTOMATIC })
            repository.setThumbnailPolicies(
                listOf("missing"), ThumbnailPolicy.MANUAL_ONLY
            )
            rows = repository.thumbnailFiles("folder", 0, 10)
            assertEquals(
                ThumbnailPolicy.MANUAL_ONLY,
                rows.single { it.fileId == "missing" }.effectivePolicy
            )

            // Generate queues only the missing thumbnail, once.
            val first = repository.generateAllThumbnails()
            assertEquals(1, first.newlyQueued)
            val second = repository.generateAllThumbnails()
            assertEquals(0, second.newlyQueued)
            assertEquals(1, second.alreadyQueued)
            assertEquals(1, repository.thumbnailQueueCount())
            val queue = repository.thumbnailQueue(0, 10)
            assertEquals("missing.jpg", queue.single().name)
            assertTrue(queue.single().isForced)

            repository.pauseThumbnailJobs(listOf("missing"))
            assertTrue(repository.thumbnailQueue(0, 10).single().isPaused)
            repository.resumeThumbnailJobs(listOf("missing"))
            assertFalse(repository.thumbnailQueue(0, 10).single().isPaused)
            repository.cancelAllThumbnailJobs()
            assertEquals(0, repository.thumbnailQueueCount())

            // Removing cache entries deletes the file and the row.
            val removed = repository.removeCacheEntries(listOf(previewFile.absolutePath))
            assertEquals(1, removed.removedEntries)
            assertFalse(previewFile.exists())
            assertTrue(
                repository.cacheEntries("folder", 0, 10, typeFilter = "PREVIEW")
                    .isEmpty()
            )
            // The thumbnail row is untouched by removing the preview.
            assertEquals(
                listOf("cached.jpg"),
                repository.cacheEntries("folder", 0, 10).map { it.name }
            )
        } finally {
            database.close()
            root.deleteRecursively()
        }
    }

    @Test
    fun `storage explorer deletes only inside cache roots`() = runBlocking {
        val root = Files.createTempDirectory("teledrive-explorer-test").toFile()
        try {
            val paths = TestPaths(root)
            val settings = object : SettingsRepository by unused() {
                override val preferences: Flow<UserPreferences> =
                    flowOf(UserPreferences())
            }
            val explorer = StorageExplorerRepositoryImpl(
                storagePaths = paths,
                telegramClient = object : TelegramClient by unused() {},
                settingsRepository = settings
            )
            val cacheFile = File(paths.cacheDir, "junk.bin")
                .apply { writeBytes(ByteArray(10)) }
            val dataFile = File(paths.filesDir, "keep.bin")
                .apply { writeBytes(ByteArray(10)) }

            val snapshot = explorer.scan()
            assertTrue(snapshot.roots.any { it.name == "App cache" && it.canDeleteContents })
            assertTrue(snapshot.entries.any { it.path == cacheFile.absolutePath && it.canDelete })
            assertTrue(
                snapshot.entries.any { it.path == dataFile.absolutePath && !it.canDelete }
            )

            val result = explorer.delete(
                listOf(cacheFile.absolutePath, dataFile.absolutePath, paths.cacheDir.absolutePath)
            )
            assertEquals(1, result.deletedFiles)
            assertFalse(cacheFile.exists())
            assertTrue(dataFile.exists())
            assertTrue(paths.cacheDir.exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
