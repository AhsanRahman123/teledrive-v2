package com.drdisagree.teledrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.drdisagree.teledrive.data.local.entity.StorageChannelEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StorageChannelDao {

    @Query("SELECT * FROM storage_channels ORDER BY lastOpenedAt DESC")
    fun observeAll(): Flow<List<StorageChannelEntity>>

    @Query("SELECT * FROM storage_channels ORDER BY lastOpenedAt DESC")
    suspend fun all(): List<StorageChannelEntity>

    @Query("SELECT * FROM storage_channels WHERE chatId = :chatId")
    suspend fun byId(chatId: Long): StorageChannelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(channel: StorageChannelEntity)

    @Query("UPDATE storage_channels SET title = :title WHERE chatId = :chatId")
    suspend fun setTitle(chatId: Long, title: String)

    @Query("UPDATE storage_channels SET backupFolders = :folders WHERE chatId = :chatId")
    suspend fun setBackupFolders(chatId: Long, folders: String)

    @Query("UPDATE storage_channels SET remoteFileCount = :count WHERE chatId = :chatId")
    suspend fun setRemoteFileCount(chatId: Long, count: Int)

    @Query("UPDATE storage_channels SET defaultsSeeded = 1 WHERE chatId = :chatId")
    suspend fun markDefaultsSeeded(chatId: Long)

    @Query("UPDATE storage_channels SET photoPath = :path WHERE chatId = :chatId")
    suspend fun setPhotoPath(chatId: Long, path: String?)

    @Query("UPDATE storage_channels SET lastOpenedAt = :openedAt WHERE chatId = :chatId")
    suspend fun touch(chatId: Long, openedAt: Long)

    @Query("DELETE FROM storage_channels WHERE chatId = :chatId")
    suspend fun delete(chatId: Long)

    @Query("DELETE FROM files WHERE chatId = :chatId")
    suspend fun deleteFiles(chatId: Long)

    @Query("DELETE FROM folders WHERE chatId = :chatId")
    suspend fun deleteFolders(chatId: Long)

    @Query("SELECT COUNT(*) FROM files WHERE chatId = :chatId AND trashedAt IS NULL")
    suspend fun fileCount(chatId: Long): Int

    @Query(
        """SELECT COALESCE(SUM(sizeBytes), 0) FROM files
           WHERE chatId = :chatId AND trashedAt IS NULL AND messageId IS NOT NULL"""
    )
    suspend fun storedBytes(chatId: Long): Long

    /** Files whose bytes are not in [storedBytes] yet: still waiting to publish. */
    @Query(
        "SELECT COUNT(*) FROM files WHERE chatId = :chatId AND trashedAt IS NULL AND pendingPublish = 1"
    )
    suspend fun pendingCount(chatId: Long): Int

    /** Files the catalogue holds whose Telegram copy is known lost (PC-37 mark). */
    @Query(
        "SELECT COUNT(*) FROM files WHERE chatId = :chatId AND trashedAt IS NULL AND remoteMissing = 1"
    )
    suspend fun missingCount(chatId: Long): Int

    /**
     * Every drive's numbers in one grouped pass over the files table,
     * observed: a file landing, preparing, trashing or going missing
     * moves its drive's counts on the same collection (D13/D35 — the
     * channel flow never watched files, so counts were a snapshot that
     * only settled after a restart). Stored bytes keep the slice-2
     * gate: only rows Telegram holds (messageId set) count, so a
     * preparing file climbs the file count and pending count, never
     * the byte total. One pass for all drives replaces five suspend
     * queries per drive per emission; the collector throttles bursts
     * so a sync inserting in batches cannot turn this into a rescan
     * per row.
     */
    @Query(DRIVE_COUNTS_SQL)
    fun observeDriveCounts(): Flow<List<DriveCountsRow>>

    /** One-shot [observeDriveCounts] for refresh/create return values. */
    @Query(DRIVE_COUNTS_SQL)
    suspend fun driveCounts(): List<DriveCountsRow>
}

private const val DRIVE_COUNTS_SQL = """
    SELECT chatId AS chatId,
           SUM(CASE WHEN trashedAt IS NULL THEN 1 ELSE 0 END) AS fileCount,
           COALESCE(SUM(CASE WHEN trashedAt IS NULL AND messageId IS NOT NULL
                             THEN sizeBytes ELSE 0 END), 0) AS storedBytes,
           SUM(CASE WHEN trashedAt IS NULL AND pendingPublish = 1
                    THEN 1 ELSE 0 END) AS pendingFiles,
           SUM(CASE WHEN trashedAt IS NULL AND remoteMissing = 1
                    THEN 1 ELSE 0 END) AS missingFiles
      FROM files
     WHERE chatId IS NOT NULL
     GROUP BY chatId
"""

/** One drive's live numbers; a drive with no rows has no row here (true zeros). */
data class DriveCountsRow(
    val chatId: Long,
    val fileCount: Int,
    val storedBytes: Long,
    val pendingFiles: Int,
    val missingFiles: Int
)
