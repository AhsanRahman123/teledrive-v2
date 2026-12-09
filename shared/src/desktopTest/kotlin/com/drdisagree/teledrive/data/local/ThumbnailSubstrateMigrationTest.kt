package com.drdisagree.teledrive.data.local

import com.drdisagree.teledrive.data.local.entity.ThumbnailJobEntity
import com.drdisagree.teledrive.data.local.entity.ThumbnailPolicyEntity
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbnailSubstrateMigrationTest {

    @Test
    fun `version 19 database upgrades with empty thumbnail substrate tables`() = runBlocking {
        val file = File.createTempFile("teledrive-v19", ".db")
        file.delete()
        createLegacyDatabase(
            file,
            version = 19,
            """INSERT INTO files (id, folderId, name, sizeBytes, mimeType, category,
               localPath, contentHash, chatId, messageId, remoteFileId, remoteUniqueId,
               backupState, isHidden, isArchived, isFavorite, isAvailableOffline,
               isEncrypted, width, height, durationMs, trashedAt, preTrashFolderId,
               pendingPublish, remoteMissing, partCount, iconFileId, createdAt,
               modifiedAt, addedAt, manifestExtra, remoteBase)
               VALUES ('f1', NULL, 'photo.jpg', 1024, 'image/jpeg', 'IMAGE',
               NULL, NULL, 7, 42, 'remote-1', 'unique-1',
               'BACKED_UP', 0, 0, 0, 0,
               0, NULL, NULL, NULL, NULL, NULL,
               0, 0, 0, NULL, 1000, 1000, 1000,
               NULL, NULL)"""
        )

        val database = openMigrated(file)
        try {
            // The v19 row survives the upgrade untouched.
            assertEquals("photo.jpg", database.fileDao().byId("f1")!!.name)

            // Both substrate tables exist and start empty.
            val policies = database.thumbnailPolicyDao()
            val jobs = database.thumbnailJobDao()
            assertEquals(0, jobs.count())
            assertEquals(null, policies.policy("FILE", "f1"))

            // And they work: a policy row and a durable job row round-trip.
            policies.upsert(ThumbnailPolicyEntity("FILE", "f1", "AUTOMATIC", 5L))
            assertEquals("AUTOMATIC", policies.policy("FILE", "f1"))

            val job = ThumbnailJobEntity(fileId = "f1", queuedAt = 9L)
            jobs.enqueue(job)
            assertEquals(listOf(job), jobs.next(10))
            assertEquals(1, jobs.count())
        } finally {
            database.close()
            file.delete()
        }
    }
}
