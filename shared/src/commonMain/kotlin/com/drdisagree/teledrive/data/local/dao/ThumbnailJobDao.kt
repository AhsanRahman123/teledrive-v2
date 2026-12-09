package com.drdisagree.teledrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.drdisagree.teledrive.data.local.entity.ThumbnailJobEntity

/**
 * Durable thumbnail job queue (Phase 1 item 3 substrate, ported from
 * the modified line). The queue-screen paging query (the quarry's
 * page(), returning the system-layer ThumbnailQueueItem) is not part
 * of the substrate and lands with the thumbnail system itself.
 */
@Dao
interface ThumbnailJobDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(job: ThumbnailJobEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(jobs: List<ThumbnailJobEntity>)

    @Query("SELECT * FROM thumbnail_jobs ORDER BY queuedAt ASC, fileId ASC LIMIT :limit")
    suspend fun next(limit: Int): List<ThumbnailJobEntity>

    @Query("SELECT * FROM thumbnail_jobs WHERE fileId = :fileId LIMIT 1")
    suspend fun byFileId(fileId: String): ThumbnailJobEntity?


    @Query(
        """SELECT * FROM thumbnail_jobs
            WHERE queuedAt <= :now AND attempts < :maxAttempts
              AND NOT EXISTS (
                  SELECT 1 FROM thumbnail_policies p
                   WHERE p.targetType = 'QUEUE_ITEM'
                     AND p.targetId = thumbnail_jobs.fileId
                     AND p.policy = 'PAUSED'
              )
            ORDER BY force DESC, queuedAt ASC, fileId ASC LIMIT :limit"""
    )
    suspend fun nextReady(
        limit: Int,
        now: Long,
        maxAttempts: Int
    ): List<ThumbnailJobEntity>

    @Query(
        """SELECT MIN(j.queuedAt) FROM thumbnail_jobs j
            WHERE j.attempts < :maxAttempts
              AND NOT EXISTS (
                  SELECT 1 FROM thumbnail_policies p
                   WHERE p.targetType = 'QUEUE_ITEM'
                     AND p.targetId = j.fileId
                     AND p.policy = 'PAUSED'
              )"""
    )
    suspend fun nextQueuedAt(maxAttempts: Int): Long?

    @Query(
        "UPDATE thumbnail_jobs SET attempts = attempts + 1, queuedAt = :retryAt WHERE fileId = :fileId"
    )
    suspend fun recordAttempt(fileId: String, retryAt: Long)

    @Query(
        """SELECT fileId FROM thumbnail_jobs
            ORDER BY queuedAt ASC, fileId ASC
            LIMIT :limit OFFSET :offset"""
    )
    suspend fun fileIdsPage(offset: Int, limit: Int): List<String>

    /** Return selected IDs that already have a durable queue row. */
    @Query("SELECT fileId FROM thumbnail_jobs WHERE fileId IN (:fileIds)")
    suspend fun existingFileIds(fileIds: List<String>): List<String>

    /** A single read gives Select all one consistent queue snapshot. */
    @Query("SELECT fileId FROM thumbnail_jobs ORDER BY fileId ASC")
    suspend fun allFileIds(): List<String>

    @Query("SELECT fileId FROM thumbnail_jobs WHERE attempts >= 5")
    suspend fun failedFileIds(): List<String>

    /**
     * Failed non-media rows cannot produce gallery thumbnails. Prune only after all retries
     * are exhausted; valid image/video jobs and supported APK icon jobs remain untouched.
     */
    @Query(
        """SELECT j.fileId
             FROM thumbnail_jobs j
             LEFT JOIN files f ON f.id = j.fileId
            WHERE j.attempts >= 5
              AND (
                    f.id IS NULL
                    OR NOT (
                        f.category IN ('IMAGE', 'VIDEO')
                        OR f.mimeType = 'application/vnd.android.package-archive'
                    )
                  )
            ORDER BY j.fileId ASC"""
    )
    suspend fun failedUnsupportedFileIds(): List<String>


    @Query("UPDATE thumbnail_jobs SET attempts = 0, queuedAt = :now WHERE fileId IN (:fileIds)")
    suspend fun retry(fileIds: List<String>, now: Long)

    @Query("DELETE FROM thumbnail_jobs WHERE fileId = :fileId")
    suspend fun delete(fileId: String)

    @Query("DELETE FROM thumbnail_jobs WHERE fileId IN (:fileIds)")
    suspend fun delete(fileIds: List<String>)

    @Query(
        """WITH RECURSIVE child_folders(id) AS (
               SELECT id FROM folders WHERE id = :folderId
               UNION ALL
               SELECT folders.id FROM folders
               JOIN child_folders ON folders.parentId = child_folders.id
           )
           DELETE FROM thumbnail_jobs
            WHERE fileId IN (
                SELECT id FROM files WHERE COALESCE(folderId, preTrashFolderId) IN (SELECT id FROM child_folders)
            )"""
    )
    suspend fun deleteInFolderTree(folderId: String): Int

    @Query(
        """WITH RECURSIVE child_folders(id) AS (
               SELECT id FROM folders WHERE id = :folderId
               UNION ALL
               SELECT folders.id FROM folders
               JOIN child_folders ON folders.parentId = child_folders.id
           )
           SELECT j.fileId FROM thumbnail_jobs j
           JOIN files f ON f.id = j.fileId
           WHERE COALESCE(f.folderId, f.preTrashFolderId) IN (SELECT id FROM child_folders)
             AND (:afterFileId IS NULL OR j.fileId > :afterFileId)
           ORDER BY j.fileId ASC
           LIMIT :limit"""
    )
    suspend fun queuedFileIdsInFolderTreePage(
        folderId: String,
        afterFileId: String?,
        limit: Int
    ): List<String>

    @Query("DELETE FROM thumbnail_jobs")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM thumbnail_jobs")
    suspend fun count(): Int
}
