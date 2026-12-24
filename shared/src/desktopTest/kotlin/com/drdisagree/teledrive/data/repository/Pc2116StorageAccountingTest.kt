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
import com.drdisagree.teledrive.data.local.entity.ThumbnailEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.testing.unused
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * pc2116 storage parity fixtures: planted files in every pile must
 * land inside one reconciling headline, measured = clearable, caps
 * and stranded-copy listing honest, protected files untouched.
 */
class Pc2116StorageAccountingTest {

    private class TestPaths(root: File) : AppStoragePaths {
        override val filesDir: File = File(root, "files").apply { mkdirs() }
        override val cacheDir: File = File(root, "cache").apply { mkdirs() }
        override val externalCacheDir: File? =
            File(root, "external-cache").apply { mkdirs() }
        override val externalStorageRoot: File? = null
    }

    private fun openDatabase(file: File): TeleDriveDatabase =
        Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    private fun plant(parent: File, name: String, bytes: Int): File =
        File(parent, name).apply {
            parentFile.mkdirs()
            writeBytes(ByteArray(bytes))
        }

    @Test
    fun `planted piles reconcile and clear frees measured scope`() = runBlocking {
        val root = Files.createTempDirectory("pc2116-storage-test").toFile()
        val database = openDatabase(File(root, "test.db"))
        try {
            val paths = TestPaths(root)
            var telegramCleared = false
            val repository = CacheRepositoryImpl(
                storagePaths = paths,
                telegramClient = object : TelegramClient by unused() {
                    override suspend fun clearDownloadedFiles() {
                        telegramCleared = true
                        File(paths.filesDir, "tdlib/files")
                            .deleteRecursively()
                    }
                },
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
                thumbnailPolicyDao = database.thumbnailPolicyDao(),
                transferDao = database.transferDao()
            )
            // Protected: database, keys, notes, local original copy.
            val protectedDb = plant(paths.filesDir, "teledrive.db", 5_000)
            val protectedKey = plant(paths.filesDir, "keys/master.key", 300)
            val protectedNote = plant(paths.filesDir, "notes/note.txt", 200)
            val localCopy = plant(paths.filesDir, "local-copies/original.mp4", 7_000)
            localCopy.setLastModified(System.currentTimeMillis() - 8L * 24 * 3600 * 1000)
            // Piles.
            val preview = plant(paths.cacheDir, "previews/p.jpg", 1_000)
            database.cacheDao().upsert(
                CacheEntryEntity(
                    path = preview.absolutePath, fileId = null,
                    type = CacheEntryType.PREVIEW, sizeBytes = 999_999L,
                    encrypted = false, createdAt = 1L, lastAccessAt = 1L
                )
            )
            val thumb = plant(paths.cacheDir, "thumbnails/t.jpg", 500)
            database.thumbnailDao().upsert(
                ThumbnailEntity(
                    fileId = "f1", path = thumb.absolutePath,
                    encrypted = false, width = 1, height = 1,
                    sizeBytes = 999_999L, generatedAt = 1L, lastAccessAt = 1L
                )
            )
            plant(paths.cacheDir, "archive-thumbs/a.jpg", 400)
            plant(paths.cacheDir, "staging/part.bin", 2_000)
            val stream = plant(paths.cacheDir, "stream/video.part", 3_000)
            database.cacheDao().upsert(
                CacheEntryEntity(
                    path = stream.absolutePath, fileId = null,
                    type = CacheEntryType.STREAM, sizeBytes = 999_999L,
                    encrypted = false, createdAt = 1L, lastAccessAt = 1L
                )
            )
            // Other cache: forgotten piles + loose aged root temp + external.
            plant(paths.cacheDir, "local-archive-thumbs/l.jpg", 600)
            plant(paths.cacheDir, "edited-preview/e.jpg", 700)
            plant(paths.cacheDir, "lyrics/song.lrc", 100)
            plant(paths.cacheDir, "upload-thumbs/u.jpg", 250)
            val rootTemp = plant(paths.cacheDir, "zip-entry-old.bin", 800)
            rootTemp.setLastModified(System.currentTimeMillis() - 2L * 3600 * 1000)
            plant(paths.externalCacheDir!!, "ext.bin", 900)
            // Downloaded pile.
            plant(paths.filesDir, "tdlib/files/video.mp4", 4_000)

            val summary = repository.cacheManagerSummary()
            // Measured, not DB-recorded (999_999 lies ignored).
            assertEquals(1_000L, summary.previewBytes)
            assertEquals(900L, summary.thumbnailBytes)
            assertEquals(2_000L, summary.tempBytes)
            assertEquals(3_000L, summary.streamBytes)
            assertEquals(4_000L, summary.downloadedAllocatedBytes)
            assertEquals(4_000L, summary.downloadedLogicalBytes)
            val otherExpected = 600L + 700 + 100 + 250 + 800 + 900
            assertEquals(otherExpected, summary.otherCacheBytes)
            assertEquals(
                1_000L + 3_000 + 2_000 + 900 + 4_000, summary.totalBytes
            )
            assertEquals(
                summary.totalBytes + otherExpected, summary.clearableCacheBytes
            )
            assertEquals(7_000L, summary.localCopiesBytes)
            // Total on computer covers everything under the data root.
            assertTrue(summary.totalOnComputerBytes >= summary.clearableCacheBytes + 7_000L)
            // Stranded copy listed, never deleted.
            assertEquals(1, summary.strandedLocalCopyCount)
            assertEquals(7_000L, summary.strandedLocalCopyBytes)
            assertTrue(localCopy.exists())

            // Clear other/untracked scope frees measured, protected stay.
            val result = repository.clearUntrackedCache()
            assertTrue(telegramCleared)
            assertTrue(result.removedBytes >= otherExpected)
            assertFalse(File(paths.cacheDir, "local-archive-thumbs/l.jpg").exists())
            assertFalse(rootTemp.exists())
            assertTrue(protectedDb.exists())
            assertTrue(protectedKey.exists())
            assertTrue(protectedNote.exists())
            assertTrue(localCopy.exists())
            assertTrue(preview.exists())
            assertTrue(thumb.exists())
        } finally {
            database.close()
            root.deleteRecursively()
        }
    }

    @Test
    fun `pure rules caps stranded and bound`() {
        assertEquals(64L * 1024 * 1024, LOCAL_ARCHIVE_THUMB_CAP_BYTES)
        assertEquals(64L * 1024 * 1024, EDITED_PREVIEW_CAP_BYTES)
        val now = 100L * 24 * 3600 * 1000
        val listed = planStrandedLocalCopies(
            listOf(
                LocalCopyCandidate("a", 10, now, confirmedUpload = true, liveTransfer = false),
                LocalCopyCandidate("b", 20, now - 8L * 24 * 3600 * 1000, confirmedUpload = false, liveTransfer = false),
                LocalCopyCandidate("c", 30, now - 8L * 24 * 3600 * 1000, confirmedUpload = false, liveTransfer = true),
                LocalCopyCandidate("d", 40, now, confirmedUpload = false, liveTransfer = false)
            ),
            now
        )
        assertEquals(listOf("a", "b"), listed.map { it.path })
        // Bound in TDLib ruler when stats available, allocated fallback.
        assertEquals(600L, telegramBoundBytes(1_000L, 800L, 400L))
        assertEquals(400L, telegramBoundBytes(null, 800L, 400L))
        // Bug hunt: tiny stats reading is distrusted, allocated ruler wins
        assertEquals(400L, telegramBoundBytes(100L, 800L, 400L))
        assertEquals(400L, telegramBoundBytes(0L, 800L, 400L))
    }

    @Test
    fun `root temp clearable scope age and transfers`() {
        val root = Files.createTempDirectory("pc2116-temp-test").toFile()
        try {
            val now = System.currentTimeMillis()
            val freshKnown = plant(root, "zip-entry-new.bin", 10)
            val freshUnknown = plant(root, "mystery.bin", 10)
            val agedUnknown = plant(root, "old.bin", 10)
            agedUnknown.setLastModified(now - 2L * 3600 * 1000)
            assertTrue(isClearableCacheRootTemp(freshKnown, now, transfersActive = false))
            assertFalse(isClearableCacheRootTemp(freshKnown, now, transfersActive = true))
            assertFalse(isClearableCacheRootTemp(freshUnknown, now, transfersActive = false))
            assertTrue(isClearableCacheRootTemp(agedUnknown, now, transfersActive = true))
            // Startup sweep: zip-entry immediate, others age-gated.
            assertTrue(isStartupSweepTemp(freshKnown, now))
            val freshLocal = plant(root, "local-entry-new.bin", 10)
            assertFalse(isStartupSweepTemp(freshLocal, now))
            freshLocal.setLastModified(now - 2L * 3600 * 1000)
            assertTrue(isStartupSweepTemp(freshLocal, now))
        } finally {
            root.deleteRecursively()
        }
    }
}
