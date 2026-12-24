package com.drdisagree.teledrive.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.RoomRawQuery
import androidx.room.Update
import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.data.local.entity.AlbumSummary
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.data.local.entity.HomeAggregates
import com.drdisagree.teledrive.data.local.entity.KindCountRow
import com.drdisagree.teledrive.data.local.entity.LocalCopyRef
import com.drdisagree.teledrive.domain.model.BackupState
import kotlinx.coroutines.flow.Flow

@Dao
interface FileDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(file: FileEntity)

    @Update
    suspend fun update(file: FileEntity)

    @Query(
        """SELECT * FROM files
            WHERE sizeBytes = :sizeBytes AND chatId IS :chatId
              AND trashedAt IS NULL AND contentHash IS NOT NULL
              AND messageId IS NOT NULL"""
    )
    suspend fun liveMatchesBySize(sizeBytes: Long, chatId: Long?): List<FileEntity>

    // Drive usage counts only what Telegram actually holds
    // (messageId set): a still-preparing/uploading file was
    // counted in drive totals before a byte moved, then dropped
    // out on cancel (D26). Folder counts still include it — the
    // tile is right there in the folder, uploading.
    @Query(
        """SELECT category, COUNT(*) AS fileCount, SUM(sizeBytes) AS totalBytes
             FROM files
            WHERE chatId IS :chatId AND trashedAt IS NULL
              AND messageId IS NOT NULL
              AND isHidden = 0 AND isArchived = 0
            GROUP BY category
            ORDER BY totalBytes DESC"""
    )
    fun observeUsageByCategory(chatId: Long?): Flow<List<CategoryUsage>>

    /** One-shot twin for upstream-coalesced Home query (WAL fix). */
    @Query(
        """SELECT category, COUNT(*) AS fileCount, SUM(sizeBytes) AS totalBytes
             FROM files
            WHERE chatId IS :chatId AND trashedAt IS NULL
              AND messageId IS NOT NULL
              AND isHidden = 0 AND isArchived = 0
            GROUP BY category
            ORDER BY totalBytes DESC"""
    )
    suspend fun usageByCategoryOnce(chatId: Long?): List<CategoryUsage>

    /** Item 22: per-channel kind usage with the trash split out. */
    @Query(
        """SELECT chatId AS chatId, category AS category,
                  SUM(CASE WHEN trashedAt IS NULL THEN 1 ELSE 0 END) AS fileCount,
                  COALESCE(SUM(CASE WHEN trashedAt IS NULL THEN sizeBytes ELSE 0 END), 0) AS totalBytes,
                  SUM(CASE WHEN trashedAt IS NOT NULL THEN 1 ELSE 0 END) AS trashedCount,
                  COALESCE(SUM(CASE WHEN trashedAt IS NOT NULL THEN sizeBytes ELSE 0 END), 0) AS trashedBytes
             FROM files
            WHERE messageId IS NOT NULL
            GROUP BY chatId, category"""
    )
    fun observeChannelKindUsage(): Flow<List<ChannelKindUsageRow>>

    @Query("UPDATE files SET pendingPublish = 1 WHERE id IN (:ids)")
    suspend fun markPendingPublish(ids: List<String>)

    @Query("UPDATE files SET partCount = :partCount WHERE id = :id")
    suspend fun setPartCount(id: String, partCount: Int)

    /** Duration learned by probing/playing a file that carried
     *  none (2026-12-24); never overwrites a known duration. */
    @Query(
        "UPDATE files SET durationMs = :durationMs WHERE id = :id " +
            "AND (durationMs IS NULL OR durationMs <= 0)"
    )
    suspend fun setDurationIfMissing(id: String, durationMs: Long)

    /** Search ranking (§3.2): one more recorded open of this file. */
    @Query("UPDATE files SET openCount = openCount + 1, lastOpenedAt = :openedAt WHERE id = :id")
    suspend fun recordOpened(id: String, openedAt: Long)

    /** The clearable half of the ranking setting (§3.2): forget all open history. */
    @Query("UPDATE files SET openCount = 0, lastOpenedAt = 0")
    suspend fun resetOpenHistory()

    @Query("UPDATE files SET pendingPublish = 0 WHERE id = :id")
    suspend fun clearPendingPublish(id: String)

    /**
     * Rows still owed a publish. Remote-missing rows (PC-37) are out
     * of the publish cycle for good; counting them would pin the Home
     * banner at "N files left" forever for work that can never drain.
     */
    @Query("SELECT COUNT(*) FROM files WHERE pendingPublish = 1 AND remoteMissing = 0")
    suspend fun pendingPublishCount(): Int

    @Query("UPDATE files SET folderId = :to WHERE folderId = :from")
    suspend fun moveAllBetweenFolders(from: String, to: String)

    @Query("UPDATE files SET preTrashFolderId = :to WHERE preTrashFolderId = :from")
    suspend fun retargetTrashedBetweenFolders(from: String, to: String)

    @Query("SELECT COUNT(*) FROM files WHERE pendingPublish = 1 AND remoteMissing = 0")
    fun observePendingPublishCount(): Flow<Int>

    @Query("SELECT * FROM files WHERE pendingPublish = 1 AND remoteMissing = 0 LIMIT :limit")
    suspend fun pendingPublish(limit: Int): List<FileEntity>

    /**
     * vc253 quarantine scan: pending rows as capped projections, keyset
     * paged by (addedAt, id) so sealing a batch never shifts the scan.
     */
    @Query(
        """SELECT id, name, folderId, preTrashFolderId, isHidden, isArchived,
                  isFavorite, trashedAt, chatId, messageId, partCount,
                  remoteBase, addedAt
             FROM files
            WHERE pendingPublish = 1 AND remoteMissing = 0
              AND (addedAt > :afterAddedAt
                   OR (addedAt = :afterAddedAt AND id > :afterId))
            ORDER BY addedAt ASC, id ASC
            LIMIT :limit"""
    )
    suspend fun pendingPublishRefs(
        afterAddedAt: Long,
        afterId: String,
        limit: Int
    ): List<PendingPublishRef>

    @Query("UPDATE files SET pendingPublish = 0 WHERE id IN (:ids)")
    suspend fun clearPendingPublishBatch(ids: List<String>)

    /**
     * PC-37: the repair ladder's terminal mark for a row whose Telegram
     * copy is unrecoverable and which has no local copy to re-upload.
     * The pending flag is cleared ONLY together with this durable mark
     * (never silently): the row stays in the library with its state
     * intact, is named in the sync outcome, and — via the
     * `remoteMissing = 0` filters on the publish fetches and counts —
     * leaves the retry cycle permanently. The stored (dead) mapping is
     * deliberately kept on the row as the record of what was bound.
     */
    @Query("UPDATE files SET remoteMissing = 1, pendingPublish = 0 WHERE id = :id")
    suspend fun markRemoteMissing(id: String)

    /** Every row carrying the durable remote-missing mark, by name. */
    @Query("SELECT * FROM files WHERE remoteMissing = 1 ORDER BY name COLLATE NOCASE ASC")
    suspend fun remoteMissingRows(): List<FileEntity>

    /** Live count of remote-missing rows, for the operation centre's attention line. */
    @Query("SELECT COUNT(*) FROM files WHERE remoteMissing = 1")
    fun observeRemoteMissingCount(): Flow<Int>

    /** Rows bound to exact channel messages — the primary identity sync matches on. */
    @Query("SELECT * FROM files WHERE chatId = :chatId AND messageId IN (:messageIds)")
    suspend fun byMessageIds(chatId: Long, messageIds: List<Long>): List<FileEntity>

    @Query("SELECT * FROM files WHERE id = :id")
    suspend fun byId(id: String): FileEntity?

    @Query("SELECT * FROM files WHERE id = :id")
    fun observeById(id: String): Flow<FileEntity?>

    @Query("SELECT * FROM files WHERE id IN (:ids)")
    suspend fun byIds(ids: List<String>): List<FileEntity>

    @Query("SELECT * FROM files WHERE id IN (:ids)")
    fun observeByIds(ids: List<String>): Flow<List<FileEntity>>

    /**
     * True selection totals (slice 9, D23): distinct live files the
     * selection covers — loose ids plus everything inside the
     * selected folder trees, each file once even when both. Callers
     * pass a sentinel id instead of an empty list.
     */
    @Query(
        """WITH RECURSIVE tree(id) AS (
               SELECT id FROM folders WHERE id IN (:folderIds)
               UNION
               SELECT child.id FROM folders AS child
               JOIN tree ON child.parentId = tree.id
               WHERE child.trashedAt IS NULL
           )
           SELECT COUNT(*) AS fileCount,
                  COALESCE(SUM(sizeBytes), 0) AS totalBytes
             FROM files
            WHERE trashedAt IS NULL
              AND (id IN (:fileIds)
                   OR folderId IN (SELECT id FROM tree))"""
    )
    fun observeSelectionTotals(
        fileIds: List<String>,
        folderIds: List<String>
    ): Flow<SelectionTotalsRow>

    /**
     * Universal Properties rows: distinct live files the selection
     * covers, projected to name/size/category/type only — the fat
     * manifest/baseline columns never enter this read.
     */
    @Query(
        """WITH RECURSIVE tree(id) AS (
               SELECT id FROM folders WHERE id IN (:folderIds)
               UNION
               SELECT child.id FROM folders AS child
               JOIN tree ON child.parentId = tree.id
               WHERE child.trashedAt IS NULL
           )
           SELECT name, sizeBytes, category, mimeType
             FROM files
            WHERE trashedAt IS NULL
              AND (id IN (:fileIds)
                   OR folderId IN (SELECT id FROM tree))"""
    )
    suspend fun selectionPropertyFiles(
        fileIds: List<String>,
        folderIds: List<String>
    ): List<SelectionPropertyFileRow>

    /** Deep folder count: selected folders plus live descendants, once. */
    @Query(
        """WITH RECURSIVE tree(id) AS (
               SELECT id FROM folders
                WHERE id IN (:folderIds) AND trashedAt IS NULL
               UNION
               SELECT child.id FROM folders AS child
               JOIN tree ON child.parentId = tree.id
               WHERE child.trashedAt IS NULL
           )
           SELECT COUNT(*) FROM tree"""
    )
    suspend fun selectionPropertyFolderCount(folderIds: List<String>): Int

    /**
     * Trash selection totals (guardian F2): the trashed twin of
     * [observeSelectionTotals]. Trashing nulls folderId/parentId and
     * records the original parent in preTrashFolderId /
     * preTrashParentId, so the tree walk follows those links and
     * only trashed rows count — a live file can never inflate a
     * trash selection, and the live queries above can never serve
     * Trash (they filter trashedAt IS NULL and would read 0).
     */
    @Query(
        """WITH RECURSIVE tree(id) AS (
               SELECT id FROM folders
                WHERE id IN (:folderIds) AND trashedAt IS NOT NULL
               UNION
               SELECT child.id FROM folders AS child
               JOIN tree ON child.preTrashParentId = tree.id
               WHERE child.trashedAt IS NOT NULL
           )
           SELECT COUNT(*) AS fileCount,
                  COALESCE(SUM(sizeBytes), 0) AS totalBytes
             FROM files
            WHERE trashedAt IS NOT NULL
              AND (id IN (:fileIds)
                   OR preTrashFolderId IN (SELECT id FROM tree))"""
    )
    fun observeTrashedSelectionTotals(
        fileIds: List<String>,
        folderIds: List<String>
    ): Flow<SelectionTotalsRow>

    /** Trash Properties rows: trashed twin of [selectionPropertyFiles]. */
    @Query(
        """WITH RECURSIVE tree(id) AS (
               SELECT id FROM folders
                WHERE id IN (:folderIds) AND trashedAt IS NOT NULL
               UNION
               SELECT child.id FROM folders AS child
               JOIN tree ON child.preTrashParentId = tree.id
               WHERE child.trashedAt IS NOT NULL
           )
           SELECT name, sizeBytes, category, mimeType
             FROM files
            WHERE trashedAt IS NOT NULL
              AND (id IN (:fileIds)
                   OR preTrashFolderId IN (SELECT id FROM tree))"""
    )
    suspend fun trashedSelectionPropertyFiles(
        fileIds: List<String>,
        folderIds: List<String>
    ): List<SelectionPropertyFileRow>

    /** Deep trashed folder count: selected plus trashed descendants, once. */
    @Query(
        """WITH RECURSIVE tree(id) AS (
               SELECT id FROM folders
                WHERE id IN (:folderIds) AND trashedAt IS NOT NULL
               UNION
               SELECT child.id FROM folders AS child
               JOIN tree ON child.preTrashParentId = tree.id
               WHERE child.trashedAt IS NOT NULL
           )
           SELECT COUNT(*) FROM tree"""
    )
    suspend fun trashedSelectionPropertyFolderCount(
        folderIds: List<String>
    ): Int

    /**
     * Local copies on EVERY drive (slice 9, D36): a copy whose
     * Telegram original exists, whichever channel owns it. The
     * active-drive scope hid other drives' copies entirely.
     */
    @Query(
"""SELECT id, folderId, name, sizeBytes, mimeType, category, localPath, contentHash, chatId, messageId, remoteFileId, remoteUniqueId, backupState, isHidden, isArchived, isFavorite, isAvailableOffline, isEncrypted, width, height, durationMs, trashedAt, preTrashFolderId, pendingPublish, remoteMissing, partCount, iconFileId, createdAt, modifiedAt, addedAt, openCount, lastOpenedAt FROM files
            WHERE localPath IS NOT NULL
              AND messageId IS NOT NULL
              AND chatId IS NOT NULL
              AND trashedAt IS NULL"""
    )
    fun observeLocalCopiesAllDrives(): Flow<List<FileEntity>>

    @Query("SELECT * FROM files WHERE localPath = :path AND chatId IS :chatId LIMIT 1")
    suspend fun byLocalPath(path: String, chatId: Long?): FileEntity?

    @Query(
        """SELECT * FROM files
           WHERE trashedAt IS NOT NULL AND name = :name AND sizeBytes = :sizeBytes
             AND chatId IS :chatId"""
    )
    suspend fun trashedMatches(
        name: String,
        sizeBytes: Long,
        chatId: Long?
    ): List<FileEntity>

    @RawQuery(observedEntities = [FileEntity::class, FolderEntity::class])
    fun pagingSource(query: RoomRawQuery): PagingSource<Int, FileEntity>

    @RawQuery(observedEntities = [FileEntity::class, FolderEntity::class])
    fun observeList(query: RoomRawQuery): Flow<List<FileEntity>>

    @RawQuery
    suspend fun idList(query: RoomRawQuery): List<String>

    @RawQuery(observedEntities = [FileEntity::class, FolderEntity::class])
    fun observeCount(query: RoomRawQuery): Flow<Int>

    @RawQuery(observedEntities = [FileEntity::class, FolderEntity::class])
    fun observeKindCounts(query: RoomRawQuery): Flow<List<KindCountRow>>

    /** One-shot twins for coalesced decoration (2.1.15): the expensive
     * aggregate runs only after an invalidation burst goes quiet. */
    @RawQuery(observedEntities = [FileEntity::class, FolderEntity::class])
    suspend fun countOnce(query: RoomRawQuery): Int

    @RawQuery(observedEntities = [FileEntity::class, FolderEntity::class])
    suspend fun kindCountsOnce(query: RoomRawQuery): List<KindCountRow>

    /**
     * Cheap invalidation trigger (2.1.15): Room re-runs this on any
     * files/folders write; the constant result costs nothing, and the
     * debounced consumer decides when the real decoration query runs.
     */
    @Query(
        "SELECT EXISTS(SELECT 1 FROM files) OR EXISTS(SELECT 1 FROM folders)"
    )
    fun observeDecorationInvalidation(): Flow<Int>

    @Query(
"""SELECT id, folderId, name, sizeBytes, mimeType, category, localPath, contentHash, chatId, messageId, remoteFileId, remoteUniqueId, backupState, isHidden, isArchived, isFavorite, isAvailableOffline, isEncrypted, width, height, durationMs, trashedAt, preTrashFolderId, pendingPublish, remoteMissing, partCount, iconFileId, createdAt, modifiedAt, addedAt, openCount, lastOpenedAt FROM files
           WHERE trashedAt IS NULL AND chatId IS :chatId AND isHidden = 0 AND isArchived = 0
           ORDER BY MAX(lastOpenedAt, addedAt) DESC, id ASC LIMIT :limit"""
    )
    fun observeRecent(limit: Int, chatId: Long?): Flow<List<FileEntity>>

    /** One-shot twin for upstream-coalesced Home query (WAL fix). */
    @Query(
"""SELECT id, folderId, name, sizeBytes, mimeType, category, localPath, contentHash, chatId, messageId, remoteFileId, remoteUniqueId, backupState, isHidden, isArchived, isFavorite, isAvailableOffline, isEncrypted, width, height, durationMs, trashedAt, preTrashFolderId, pendingPublish, remoteMissing, partCount, iconFileId, createdAt, modifiedAt, addedAt, openCount, lastOpenedAt FROM files
           WHERE trashedAt IS NULL AND chatId IS :chatId AND isHidden = 0 AND isArchived = 0
           ORDER BY MAX(lastOpenedAt, addedAt) DESC, id ASC LIMIT :limit"""
    )
    suspend fun recentOnce(limit: Int, chatId: Long?): List<FileEntity>

    @Query(
"""SELECT id, folderId, name, sizeBytes, mimeType, category, localPath, contentHash, chatId, messageId, remoteFileId, remoteUniqueId, backupState, isHidden, isArchived, isFavorite, isAvailableOffline, isEncrypted, width, height, durationMs, trashedAt, preTrashFolderId, pendingPublish, remoteMissing, partCount, iconFileId, createdAt, modifiedAt, addedAt, openCount, lastOpenedAt FROM files
           WHERE trashedAt IS NULL AND isFavorite = 1 AND chatId IS :chatId
           ORDER BY name COLLATE NOCASE ASC"""
    )
    fun observeFavorites(chatId: Long?): Flow<List<FileEntity>>

    @Query("UPDATE files SET chatId = :chatId WHERE chatId IS NULL")
    suspend fun claimUnownedRows(chatId: Long)

    @Query(
        """SELECT folderId AS folderId, chatId AS chatId FROM files
           WHERE folderId IS NOT NULL AND chatId IS NOT NULL AND trashedAt IS NULL
           GROUP BY folderId, chatId"""
    )
    suspend fun folderOwners(): List<FolderOwner>

    @Query("SELECT COUNT(*) FROM files WHERE trashedAt IS NULL AND chatId IS :chatId")
    suspend fun fileCount(chatId: Long?): Int

    @Query("DELETE FROM files WHERE chatId = :chatId AND localPath IS NULL")
    suspend fun deleteRemoteOnlyInChat(chatId: Long): Int

    @Query(
        """UPDATE files SET chatId = NULL, messageId = NULL, remoteFileId = NULL,
           remoteUniqueId = NULL, backupState = 'NONE' WHERE chatId = :chatId"""
    )
    suspend fun detachChat(chatId: Long): Int

    @Query(
        """SELECT * FROM files
           WHERE name = :name AND sizeBytes = :sizeBytes AND chatId IS :chatId
             AND messageId IS NOT NULL AND localPath IS NULL AND trashedAt IS NULL"""
    )
    suspend fun unlinkedRemoteMatches(
        name: String,
        sizeBytes: Long,
        chatId: Long?
    ): List<FileEntity>

    @Query("SELECT * FROM files WHERE remoteUniqueId IN (:uniqueIds)")
    suspend fun byRemoteUniqueIds(uniqueIds: List<String>): List<FileEntity>

    /**
     * One pass for every home screen number: separate observed queries each rescan the table on any
     * write.
     */
    @Query(
        """WITH RECURSIVE offline_folders(id) AS (
               SELECT id FROM folders WHERE isAvailableOffline = 1
               UNION
               SELECT folders.id FROM folders
               JOIN offline_folders ON folders.parentId = offline_folders.id
           )
           SELECT COUNT(*) AS total,
                  COALESCE(SUM(CASE WHEN messageId IS NOT NULL THEN sizeBytes END), 0)
                      AS remoteBytes,
                  COALESCE(SUM(CASE WHEN backupState = 'BACKED_UP' THEN 1 END), 0)
                      AS backedUp,
                  COALESCE(SUM(CASE WHEN backupState = 'QUEUED' THEN 1 END), 0) AS queued,
                  COALESCE(SUM(CASE WHEN backupState = 'FAILED' THEN 1 END), 0) AS failed,
                  COALESCE(SUM(
                      CASE WHEN localPath IS NOT NULL AND messageId IS NULL
                                AND backupState IN ('NONE', 'FAILED') THEN 1 END
                  ), 0) AS localOnly,
                  COALESCE(SUM(
                      CASE WHEN localPath IS NOT NULL
                                AND (isAvailableOffline = 1
                                     OR folderId IN (SELECT id FROM offline_folders))
                           THEN sizeBytes END
                  ), 0) AS offlineBytes
           FROM files
           WHERE trashedAt IS NULL AND chatId IS :chatId"""
    )
    fun observeHomeAggregates(chatId: Long?): Flow<HomeAggregates>

    /** One-shot twin for upstream-coalesced Home query (WAL fix). */
    @Query(
        """WITH RECURSIVE offline_folders(id) AS (
               SELECT id FROM folders WHERE isAvailableOffline = 1
               UNION
               SELECT folders.id FROM folders
               JOIN offline_folders ON folders.parentId = offline_folders.id
           )
           SELECT COUNT(*) AS total,
                  COALESCE(SUM(CASE WHEN messageId IS NOT NULL THEN sizeBytes END), 0)
                      AS remoteBytes,
                  COALESCE(SUM(CASE WHEN backupState = 'BACKED_UP' THEN 1 END), 0)
                      AS backedUp,
                  COALESCE(SUM(CASE WHEN backupState = 'QUEUED' THEN 1 END), 0) AS queued,
                  COALESCE(SUM(CASE WHEN backupState = 'FAILED' THEN 1 END), 0) AS failed,
                  COALESCE(SUM(
                      CASE WHEN localPath IS NOT NULL AND messageId IS NULL
                                AND backupState IN ('NONE', 'FAILED') THEN 1 END
                  ), 0) AS localOnly,
                  COALESCE(SUM(
                      CASE WHEN localPath IS NOT NULL
                                AND (isAvailableOffline = 1
                                     OR folderId IN (SELECT id FROM offline_folders))
                           THEN sizeBytes END
                  ), 0) AS offlineBytes
           FROM files
           WHERE trashedAt IS NULL AND chatId IS :chatId"""
    )
    suspend fun homeAggregatesOnce(chatId: Long?): HomeAggregates

    @Query("UPDATE files SET name = :name, modifiedAt = :modifiedAt WHERE id = :id")
    suspend fun rename(id: String, name: String, modifiedAt: Long)

    @Query("UPDATE files SET folderId = :folderId, modifiedAt = :modifiedAt WHERE id IN (:ids)")
    suspend fun move(ids: List<String>, folderId: String?, modifiedAt: Long)

    @Query("UPDATE files SET isFavorite = :favorite WHERE id IN (:ids)")
    suspend fun setFavorite(ids: List<String>, favorite: Boolean)

    @Query(
        """WITH RECURSIVE offline_folders(id) AS (
               SELECT id FROM folders WHERE isAvailableOffline = 1
               UNION
               SELECT folders.id FROM folders
               JOIN offline_folders ON folders.parentId = offline_folders.id
           )
           SELECT EXISTS(
               SELECT 1 FROM files
               WHERE id = :id
                 AND (isAvailableOffline = 1
                      OR (folderId IS NOT NULL
                          AND folderId IN (SELECT id FROM offline_folders)))
           )"""
    )
    suspend fun isKeptOffline(id: String): Boolean

    @Query(
        """WITH RECURSIVE offline_folders(id) AS (
               SELECT id FROM folders WHERE isAvailableOffline = 1
               UNION
               SELECT folders.id FROM folders
               JOIN offline_folders ON folders.parentId = offline_folders.id
           )
           SELECT id FROM files
           WHERE id IN (:ids)
             AND (isAvailableOffline = 1
                  OR (folderId IS NOT NULL
                      AND folderId IN (SELECT id FROM offline_folders)))"""
    )
    suspend fun keptOfflineIds(ids: List<String>): List<String>

    @Query(
        """WITH RECURSIVE offline_folders(id) AS (
               SELECT id FROM folders WHERE isAvailableOffline = 1
               UNION
               SELECT folders.id FROM folders
               JOIN offline_folders ON folders.parentId = offline_folders.id
           )
           SELECT id FROM files
           WHERE localPath IS NULL
             AND messageId IS NOT NULL
             AND trashedAt IS NULL
             AND chatId IS :chatId
             AND (isAvailableOffline = 1
                  OR (folderId IS NOT NULL
                      AND folderId IN (SELECT id FROM offline_folders)))"""
    )
    fun observeAvailableOfflineMissingIds(chatId: Long?): Flow<List<String>>

    @Query("UPDATE files SET contentHash = :contentHash WHERE id = :id")
    suspend fun setContentHash(id: String, contentHash: String)

    @Query("UPDATE files SET isAvailableOffline = :available WHERE id IN (:ids)")
    suspend fun setAvailableOffline(ids: List<String>, available: Boolean)

    @Query("UPDATE files SET isHidden = :hidden WHERE id IN (:ids)")
    suspend fun setHidden(ids: List<String>, hidden: Boolean)

    @Query("UPDATE files SET isArchived = :archived WHERE id IN (:ids)")
    suspend fun setArchived(ids: List<String>, archived: Boolean)

    @Query("UPDATE files SET backupState = :state WHERE id = :id")
    suspend fun setBackupState(id: String, state: BackupState)

    @Query("UPDATE files SET backupState = :state WHERE id IN (:ids)")
    suspend fun setBackupStates(ids: List<String>, state: BackupState)

    /**
     * Only local-only rows are downgraded, so a file is never shown unsaved while its copy is in
     * the channel.
     */
    @Query("UPDATE files SET backupState = :state WHERE id = :id AND messageId IS NULL")
    suspend fun setBackupStateIfLocalOnly(id: String, state: BackupState)

    @Query(
        """UPDATE files SET backupState = 'BACKED_UP'
           WHERE messageId IS NOT NULL
             AND backupState NOT IN ('BACKED_UP', 'UPLOADING')"""
    )
    suspend fun repairBackedUpStates(): Int

    @Query(
        """UPDATE files SET backupState = 'NONE'
           WHERE backupState IN ('QUEUED', 'UPLOADING')
             AND id NOT IN (
                 SELECT fileId FROM transfers
                  WHERE fileId IS NOT NULL
                    AND state IN ('QUEUED', 'RUNNING', 'PAUSED')
             )"""
    )
    suspend fun clearStaleQueuedStates(): Int

    @Query(
        """UPDATE files SET backupState = 'NONE'
           WHERE backupState = 'FAILED'
             AND id NOT IN (
                 SELECT fileId FROM transfers
                  WHERE fileId IS NOT NULL AND state = 'FAILED'
             )"""
    )
    suspend fun clearStaleFailedStates(): Int

    // Cancelled upload/backup entries never land (2.1.5 widget
    // verdict: the cancelled 679 MB MKV stayed listed and the
    // folder count grew). This used to require a backup session,
    // so a plain upload cancel kept its phantom row. A file with
    // a remote copy (messageId) or another live transfer is kept.
    @Query(
        """DELETE FROM files
           WHERE messageId IS NULL AND trashedAt IS NULL
             AND id IN (
                 SELECT fileId FROM transfers
                  WHERE fileId IS NOT NULL
                    AND type IN ('UPLOAD', 'BACKUP')
                    AND state = 'CANCELLED'
             )
             AND id NOT IN (
                 SELECT fileId FROM transfers
                  WHERE fileId IS NOT NULL AND state != 'CANCELLED'
             )"""
    )
    suspend fun deleteCancelledBackupEntries(): Int

    @Query(
        """UPDATE files SET chatId = :chatId, messageId = :messageId,
           remoteFileId = :remoteFileId, remoteUniqueId = :remoteUniqueId,
           iconFileId = COALESCE(:iconFileId, iconFileId),
           backupState = :state, remoteMissing = 0 WHERE id = :id"""
    )
    suspend fun setRemoteMapping(
        id: String,
        chatId: Long?,
        messageId: Long?,
        remoteFileId: String?,
        remoteUniqueId: String?,
        state: BackupState,
        iconFileId: String? = null
    )

    /**
     * [setRemoteMapping] with the write logged (PC-37). The 144
     * mis-bound rows of the 2026-11-21 meltdown could never be traced
     * to the write that bound them because no mapping write was ever
     * logged; every production binding write now leaves exactly one
     * line carrying the file uuid and the message it binds, so a
     * future mis-binding is joinable from the log alone.
     */
    suspend fun setRemoteMappingLogged(
        id: String,
        chatId: Long?,
        messageId: Long?,
        remoteFileId: String?,
        remoteUniqueId: String?,
        state: BackupState,
        iconFileId: String? = null
    ) {
        SafeLog.w(
            "FileDao",
            "setRemoteMapping: file=$id chatId=$chatId messageId=$messageId " +
                "remoteUniqueId=$remoteUniqueId"
        )
        setRemoteMapping(
            id, chatId, messageId, remoteFileId, remoteUniqueId, state,
            iconFileId
        )
    }

    @Query(
        """UPDATE files
           SET messageId = NULL, remoteFileId = NULL, remoteUniqueId = NULL,
               backupState = 'NONE'
           WHERE id = :id"""
    )
    suspend fun detachRemote(id: String)

    @Query("UPDATE files SET remoteBase = :remoteBase WHERE id = :id")
    suspend fun setRemoteBase(id: String, remoteBase: String?)

    @Query("UPDATE files SET localPath = :localPath WHERE id = :id")
    suspend fun setLocalPath(id: String, localPath: String?)

    @Query(
        """UPDATE files SET trashedAt = :trashedAt, preTrashFolderId = folderId, folderId = NULL
           WHERE id IN (:ids)"""
    )
    suspend fun moveToTrash(ids: List<String>, trashedAt: Long)

    // The recorded original folder is resolved through a subquery: when
    // it has been permanently deleted, the restore lands at the root
    // (NULL) instead of pointing folderId at a row that no longer exists
    // — which the foreign key would reject, failing the whole restore
    // (failure class 9, found by TrashRestoreIntegrityTest).
    @Query(
        """UPDATE files
           SET folderId = (SELECT id FROM folders WHERE id = files.preTrashFolderId),
               trashedAt = NULL, preTrashFolderId = NULL
           WHERE id IN (:ids)"""
    )
    suspend fun restoreFromTrash(ids: List<String>)

    @Query(
"""SELECT id, folderId, name, sizeBytes, mimeType, category, localPath, contentHash, chatId, messageId, remoteFileId, remoteUniqueId, backupState, isHidden, isArchived, isFavorite, isAvailableOffline, isEncrypted, width, height, durationMs, trashedAt, preTrashFolderId, pendingPublish, remoteMissing, partCount, iconFileId, createdAt, modifiedAt, addedAt, openCount, lastOpenedAt FROM files
           WHERE trashedAt IS NOT NULL AND chatId IS :chatId
             AND (preTrashFolderId IS NULL
                  OR preTrashFolderId NOT IN
                     (SELECT id FROM folders WHERE trashedAt IS NOT NULL))
           ORDER BY trashedAt DESC"""
    )
    fun observeTrashRoots(chatId: Long?): Flow<List<FileEntity>>

    @Query(
        """SELECT * FROM files
           WHERE trashedAt IS NOT NULL AND preTrashFolderId IN (:folderIds)
             AND (chatId IS :chatId OR chatId IS NULL)"""
    )
    suspend fun trashedInFolders(folderIds: List<String>, chatId: Long?): List<FileEntity>

    @Query(
        """SELECT preTrashFolderId AS parentId, COUNT(*) AS childCount FROM files
           WHERE trashedAt IS NOT NULL AND preTrashFolderId IN (:folderIds)
             AND (chatId IS :chatId OR chatId IS NULL)
           GROUP BY preTrashFolderId"""
    )
    suspend fun trashedFileCounts(folderIds: List<String>, chatId: Long?): List<TrashChildCount>

    @Query("SELECT * FROM files WHERE trashedAt IS NOT NULL AND trashedAt < :threshold")
    suspend fun trashOlderThan(threshold: Long): List<FileEntity>

    @Query("SELECT * FROM files WHERE trashedAt IS NOT NULL AND chatId IS :chatId")
    suspend fun trashInChat(chatId: Long?): List<FileEntity>

    @Query("DELETE FROM files WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query(
        """SELECT * FROM files
           WHERE folderId = :folderId AND trashedAt IS NULL
             AND (chatId IS :chatId OR chatId IS NULL)"""
    )
    suspend fun filesInFolder(folderId: String, chatId: Long?): List<FileEntity>

    @Query(
        """SELECT files.* FROM files
           JOIN folders ON folders.id = COALESCE(files.folderId, files.preTrashFolderId)
           WHERE files.chatId IS NOT NULL AND folders.chatId IS NOT NULL
             AND files.chatId != folders.chatId"""
    )
    suspend fun strayFiles(): List<FileEntity>

    @Query("UPDATE files SET preTrashFolderId = :folderId WHERE id = :id")
    suspend fun setPreTrashFolder(id: String, folderId: String?)

    @Query("SELECT COUNT(*) FROM files WHERE folderId = :folderId OR preTrashFolderId = :folderId")
    suspend fun countInFolder(folderId: String): Int

    @Query("SELECT * FROM files WHERE messageId IS NOT NULL")
    suspend fun filesWithRemote(): List<FileEntity>

    /** Whole index for settings inventories (parity items 33/36); no schema change. */
    @Query("SELECT * FROM files")
    suspend fun allFiles(): List<FileEntity>

    @Query("SELECT localPath FROM files WHERE localPath IS NOT NULL")
    suspend fun allLocalPaths(): List<String>

    @Query(
        """WITH RECURSIVE offline_folders(id) AS (
               SELECT id FROM folders WHERE isAvailableOffline = 1
               UNION
               SELECT folders.id FROM folders
               JOIN offline_folders ON folders.parentId = offline_folders.id
           )
           SELECT COALESCE(SUM(sizeBytes), 0) FROM files
           WHERE localPath IS NOT NULL
             AND messageId IS NOT NULL
             AND backupState = 'BACKED_UP'
             AND chatId IS :chatId
             AND isAvailableOffline = 0
             AND (folderId IS NULL OR folderId NOT IN (SELECT id FROM offline_folders))"""
    )
    fun observeReclaimableBytes(chatId: Long?): Flow<Long>

    @Query(
        """WITH RECURSIVE offline_folders(id) AS (
               SELECT id FROM folders WHERE isAvailableOffline = 1
               UNION
               SELECT folders.id FROM folders
               JOIN offline_folders ON folders.parentId = offline_folders.id
           )
           SELECT id FROM files
           WHERE localPath IS NOT NULL
             AND messageId IS NOT NULL
             AND backupState = 'BACKED_UP'
             AND chatId IS :chatId
             AND isAvailableOffline = 0
             AND (folderId IS NULL OR folderId NOT IN (SELECT id FROM offline_folders))"""
    )
    suspend fun reclaimableFileIds(chatId: Long?): List<String>

    @Query(
        """WITH RECURSIVE offline_folders(id) AS (
               SELECT id FROM folders WHERE isAvailableOffline = 1
               UNION
               SELECT folders.id FROM folders
               JOIN offline_folders ON folders.parentId = offline_folders.id
           )
           SELECT id, localPath FROM files
           WHERE localPath IS NOT NULL
             AND messageId IS NOT NULL
             AND backupState = 'BACKED_UP'
             AND isAvailableOffline = 0
             AND (folderId IS NULL OR folderId NOT IN (SELECT id FROM offline_folders))"""
    )
    suspend fun reclaimableLocalCopies(): List<LocalCopyRef>

    /** A backup scan only walks device folders, so these need queueing by id.
     *  Zero-byte placeholder rows stay out: Telegram cannot
     *  store a 0-byte file, they exist for structure only. */
    @Query(
        """SELECT id FROM files
           WHERE trashedAt IS NULL
             AND localPath IS NOT NULL
             AND messageId IS NULL
             AND sizeBytes > 0
             AND backupState IN ('NONE', 'FAILED')
             AND chatId IS :chatId"""
    )
    suspend fun localOnlyFileIds(chatId: Long?): List<String>

    @Query(
        """SELECT id FROM files
           WHERE trashedAt IS NULL
             AND messageId IS NULL
             AND sizeBytes > 0
             AND backupState = 'QUEUED'
             AND chatId IS :chatId
             AND id NOT IN (
               SELECT fileId FROM transfers
               WHERE state IN ('QUEUED', 'RUNNING', 'PAUSED')
             )"""
    )
    suspend fun queuedWithoutTransferFileIds(chatId: Long?): List<String>

    @Query(
        """SELECT f.folderId AS folderId,
                  fo.name AS name,
                  COUNT(*) AS itemCount,
                  MAX(f.modifiedAt) AS latestAt,
                  SUM(f.sizeBytes) AS totalBytes,
                  MAX(f.addedAt) AS latestAddedAt,
                  (SELECT c.id FROM files c
                     WHERE c.folderId IS f.folderId
                       AND c.chatId IS :chatId
                       AND c.trashedAt IS NULL
                       AND c.category IN (:categories)
                       AND (:showHidden = 1 OR c.isHidden = 0)
                       AND (:showArchived = 1 OR c.isArchived = 0)
                     ORDER BY c.modifiedAt DESC, c.id ASC LIMIT 1) AS coverFileId
           FROM files f
           LEFT JOIN folders fo ON fo.id = f.folderId
           WHERE f.trashedAt IS NULL AND f.chatId IS :chatId
             AND f.category IN (:categories)
             AND (:showHidden = 1 OR f.isHidden = 0)
             AND (:showArchived = 1 OR f.isArchived = 0)
           GROUP BY f.folderId
           ORDER BY latestAt DESC"""
    )
    fun observeAlbumsScoped(
        showHidden: Boolean,
        showArchived: Boolean,
        chatId: Long?,
        categories: List<String>
    ): Flow<List<AlbumSummary>>

    @Query("SELECT name FROM files WHERE folderId IS :folderId AND trashedAt IS NULL")
    suspend fun namesInFolder(folderId: String?): List<String>

    @Query(
        """SELECT name FROM files
           WHERE folderId IS :folderId AND trashedAt IS NULL AND id != :excludeId"""
    )
    suspend fun namesInFolderExcluding(folderId: String?, excludeId: String): List<String>

    /** Live items in a folder already wearing [name] (case-insensitive), minus one id. */
    @Query(
        """SELECT * FROM files
           WHERE folderId IS :folderId AND trashedAt IS NULL
             AND name = :name COLLATE NOCASE AND id != :excludeId"""
    )
    suspend fun liveInFolderByName(
        folderId: String?,
        name: String,
        excludeId: String
    ): List<FileEntity>
}
