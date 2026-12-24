package com.drdisagree.teledrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.data.local.entity.FolderPathRow
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Update
    suspend fun update(folder: FolderEntity)

    @Query("UPDATE folders SET pendingPublish = 1")
    suspend fun markPendingPublish()

    @Query("UPDATE folders SET pendingPublish = 0")
    suspend fun clearPendingPublish()

    @Query("SELECT COUNT(*) FROM folders WHERE pendingPublish = 1")
    suspend fun pendingPublishCount(): Int

    @Query("UPDATE folders SET parentId = :to, changedAt = :changedAt WHERE parentId = :from")
    suspend fun reparentChildren(from: String, to: String, changedAt: Long)

    @Query(
        """UPDATE folders SET preTrashParentId = :to, changedAt = :changedAt
           WHERE preTrashParentId = :from"""
    )
    suspend fun retargetTrashedChildren(from: String, to: String, changedAt: Long)

    @Query("SELECT COUNT(*) FROM folders WHERE pendingPublish = 1")
    fun observePendingPublishCount(): Flow<Int>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun byId(id: String): FolderEntity?

    @Query("SELECT * FROM folders WHERE id IN (:ids)")
    suspend fun byIds(ids: List<String>): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id")
    fun observeById(id: String): Flow<FolderEntity?>

    /**
     * Folder-open rows (Q2): direct children only, no per-child COUNT
     * on the open path. Counts + recursive size arrive as coalesced
     * decoration (see childCountsOnce); until then they are unknown.
     */
    @Query(
        """SELECT * FROM folders
            WHERE parentId IS :parentId AND chatId IS :chatId AND trashedAt IS NULL
              AND (:showHidden = 1 OR isHidden = 0)
              AND (:showArchived = 1 OR isArchived = 0)
            ORDER BY name COLLATE NOCASE ASC"""
    )
    fun observeChildrenScoped(
        parentId: String?,
        chatId: Long?,
        showHidden: Boolean,
        showArchived: Boolean
    ): Flow<List<FolderEntity>>

    /** Direct child counts for the folders on screen; decoration only. */
    @Query(
        """SELECT folders.id AS folderId,
                  (SELECT COUNT(*) FROM files
                    WHERE files.folderId = folders.id AND files.trashedAt IS NULL
                      AND files.chatId IS :chatId
                      AND (:showHidden = 1 OR files.isHidden = 0)
                      AND (:showArchived = 1 OR files.isArchived = 0)) AS fileCount,
                  (SELECT COUNT(*) FROM folders AS child
                    WHERE child.parentId = folders.id AND child.trashedAt IS NULL
                      AND child.chatId IS :chatId
                      AND (:showHidden = 1 OR child.isHidden = 0)
                      AND (:showArchived = 1 OR child.isArchived = 0)) AS folderCount
             FROM folders WHERE id IN (:ids)"""
    )
    suspend fun childCountsOnce(
        ids: List<String>,
        chatId: Long?,
        showHidden: Boolean,
        showArchived: Boolean
    ): List<FolderChildCounts>

    @Query(
        """SELECT folders.*,
                  (SELECT COUNT(*) FROM files
                    WHERE files.folderId = folders.id AND files.trashedAt IS NULL
                      AND files.chatId IS :chatId
                      AND (:showHidden = 1 OR files.isHidden = 0)
                      AND (:showArchived = 1 OR files.isArchived = 0)) AS fileCount,
                  (SELECT COUNT(*) FROM folders AS child
                    WHERE child.parentId = folders.id AND child.trashedAt IS NULL
                      AND child.chatId IS :chatId
                      AND (:showHidden = 1 OR child.isHidden = 0)
                      AND (:showArchived = 1 OR child.isArchived = 0)) AS folderCount
             FROM folders
            WHERE chatId IS :chatId AND trashedAt IS NULL
              AND name LIKE :pattern ESCAPE '\'
              AND (:showHidden = 1 OR isHidden = 0)
              AND (:showArchived = 1 OR isArchived = 0)
            ORDER BY name COLLATE NOCASE ASC
            LIMIT :limit"""
    )
    fun observeMatchingWithCountsScoped(
        pattern: String,
        chatId: Long?,
        showHidden: Boolean,
        showArchived: Boolean,
        limit: Int
    ): Flow<List<FolderWithCount>>

    @Query("UPDATE folders SET chatId = :chatId WHERE chatId IS NULL")
    suspend fun claimUnownedRows(chatId: Long)

    @Query(
        """SELECT * FROM folders
           WHERE parentId IS :parentId AND chatId IS :chatId AND trashedAt IS NULL"""
    )
    suspend fun childrenOf(parentId: String?, chatId: Long?): List<FolderEntity>

    @Query(
        """WITH RECURSIVE covering_folders(id) AS (
               SELECT id FROM folders WHERE isFavorite = 1
               UNION
               SELECT folders.id FROM folders
               JOIN covering_folders ON folders.parentId = covering_folders.id
           )
           SELECT folders.*,
                  (SELECT COUNT(*) FROM files
                    WHERE files.folderId = folders.id AND files.trashedAt IS NULL
                      AND files.isHidden = 0 AND files.isArchived = 0) AS fileCount,
                  (SELECT COUNT(*) FROM folders AS child
                    WHERE child.parentId = folders.id AND child.trashedAt IS NULL) AS folderCount
             FROM folders
            WHERE trashedAt IS NULL AND isFavorite = 1 AND chatId IS :chatId
              AND (parentId IS NULL OR parentId NOT IN (SELECT id FROM covering_folders))
            ORDER BY name COLLATE NOCASE ASC"""
    )
    fun observeFavorites(chatId: Long?): Flow<List<FolderWithCount>>

    @Query(
        """WITH RECURSIVE covering_folders(id) AS (
               SELECT id FROM folders WHERE isAvailableOffline = 1
               UNION
               SELECT folders.id FROM folders
               JOIN covering_folders ON folders.parentId = covering_folders.id
           )
           SELECT folders.*,
                  (SELECT COUNT(*) FROM files
                    WHERE files.folderId = folders.id AND files.trashedAt IS NULL
                      AND files.isHidden = 0 AND files.isArchived = 0) AS fileCount,
                  (SELECT COUNT(*) FROM folders AS child
                    WHERE child.parentId = folders.id AND child.trashedAt IS NULL) AS folderCount
             FROM folders
            WHERE trashedAt IS NULL AND isAvailableOffline = 1 AND chatId IS :chatId
              AND (parentId IS NULL OR parentId NOT IN (SELECT id FROM covering_folders))
            ORDER BY name COLLATE NOCASE ASC"""
    )
    fun observeAvailableOffline(chatId: Long?): Flow<List<FolderWithCount>>
    @Query(
        """WITH RECURSIVE covering_folders(id) AS (
               SELECT id FROM folders WHERE isArchived = 1
               UNION
               SELECT folders.id FROM folders
               JOIN covering_folders ON folders.parentId = covering_folders.id
           )
           SELECT folders.*,
                  (SELECT COUNT(*) FROM files
                    WHERE files.folderId = folders.id AND files.trashedAt IS NULL) AS fileCount,
                  (SELECT COUNT(*) FROM folders AS child
                    WHERE child.parentId = folders.id AND child.trashedAt IS NULL) AS folderCount
             FROM folders
            WHERE trashedAt IS NULL AND isArchived = 1 AND chatId IS :chatId
              AND (parentId IS NULL OR parentId NOT IN (SELECT id FROM covering_folders))
            ORDER BY name COLLATE NOCASE ASC"""
    )
    fun observeArchived(chatId: Long?): Flow<List<FolderWithCount>>
    @Query(
        """WITH RECURSIVE covering_folders(id) AS (
               SELECT id FROM folders WHERE isHidden = 1
               UNION
               SELECT folders.id FROM folders
               JOIN covering_folders ON folders.parentId = covering_folders.id
           )
           SELECT folders.*,
                  (SELECT COUNT(*) FROM files
                    WHERE files.folderId = folders.id AND files.trashedAt IS NULL) AS fileCount,
                  (SELECT COUNT(*) FROM folders AS child
                    WHERE child.parentId = folders.id AND child.trashedAt IS NULL) AS folderCount
             FROM folders
            WHERE trashedAt IS NULL AND isHidden = 1 AND chatId IS :chatId
              AND (parentId IS NULL OR parentId NOT IN (SELECT id FROM covering_folders))
            ORDER BY name COLLATE NOCASE ASC"""
    )
    fun observeHidden(chatId: Long?): Flow<List<FolderWithCount>>

    @Query(
        """SELECT name FROM folders
           WHERE parentId IS :parentId AND chatId IS :chatId AND trashedAt IS NULL"""
    )
    suspend fun namesIn(parentId: String?, chatId: Long?): List<String>

    @Query(
        """SELECT name FROM folders
           WHERE parentId IS :parentId AND chatId IS :chatId
             AND trashedAt IS NULL AND id != :excludeId"""
    )
    suspend fun namesInExcluding(
        parentId: String?,
        chatId: Long?,
        excludeId: String
    ): List<String>

    @Query(
        "UPDATE folders SET name = :name, modifiedAt = :modifiedAt, changedAt = :modifiedAt WHERE id = :id"
    )
    suspend fun rename(id: String, name: String, modifiedAt: Long)

    @Query(
        """UPDATE folders SET parentId = :parentId, modifiedAt = :modifiedAt, changedAt = :modifiedAt
           WHERE id = :id"""
    )
    suspend fun move(id: String, parentId: String?, modifiedAt: Long)

    @Query("UPDATE folders SET isFavorite = :favorite, changedAt = :changedAt WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean, changedAt: Long)

    @Query("UPDATE folders SET isAvailableOffline = :available WHERE id = :id")
    suspend fun setAvailableOffline(id: String, available: Boolean)

    @Query("UPDATE folders SET isHidden = :hidden, changedAt = :changedAt WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean, changedAt: Long)

    @Query("UPDATE folders SET isArchived = :archived, changedAt = :changedAt WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean, changedAt: Long)

    @Query(
        """UPDATE folders SET trashedAt = :trashedAt, preTrashParentId = parentId, parentId = NULL,
                  changedAt = :trashedAt
           WHERE id = :id"""
    )
    suspend fun moveToTrash(id: String, trashedAt: Long)

    // Same root-fallback rule as the file restore: a pre-trash parent
    // that has been permanently deleted resolves to NULL (the drive
    // root) rather than failing the foreign key (failure class 9).
    @Query(
        """UPDATE folders
           SET parentId = (SELECT p.id FROM folders p WHERE p.id = folders.preTrashParentId),
               trashedAt = NULL, preTrashParentId = NULL,
               changedAt = :changedAt
           WHERE id = :id"""
    )
    suspend fun restoreFromTrash(id: String, changedAt: Long)

    @Query(
        """SELECT * FROM folders
           WHERE trashedAt IS NOT NULL AND chatId IS :chatId
             AND (preTrashParentId IS NULL
                  OR preTrashParentId NOT IN
                     (SELECT id FROM folders WHERE trashedAt IS NOT NULL))
           ORDER BY trashedAt DESC"""
    )
    fun observeTrashRoots(chatId: Long?): Flow<List<FolderEntity>>

    @Query(
        """SELECT * FROM folders
           WHERE trashedAt IS NOT NULL AND preTrashParentId IN (:parentIds)
             AND chatId IS :chatId"""
    )
    suspend fun trashedChildrenOf(parentIds: List<String>, chatId: Long?): List<FolderEntity>

    @Query(
        """SELECT preTrashParentId AS parentId, COUNT(*) AS childCount FROM folders
           WHERE trashedAt IS NOT NULL AND preTrashParentId IN (:parentIds)
             AND chatId IS :chatId
           GROUP BY preTrashParentId"""
    )
    suspend fun trashedFolderCounts(parentIds: List<String>, chatId: Long?): List<TrashChildCount>

    @Query(
        """SELECT child.* FROM folders AS child
           JOIN folders AS parent ON child.parentId = parent.id
           WHERE child.trashedAt IS NULL AND parent.trashedAt IS NOT NULL
             AND child.chatId IS :chatId"""
    )
    suspend fun untrashedChildrenOfTrashed(chatId: Long?): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE trashedAt IS NOT NULL AND trashedAt < :threshold")
    suspend fun trashOlderThan(threshold: Long): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE trashedAt IS NOT NULL AND chatId IS :chatId")
    suspend fun trashInChat(chatId: Long?): List<FolderEntity>

    @Query("SELECT COUNT(*) FROM folders WHERE parentId = :id OR preTrashParentId = :id")
    suspend fun childCount(id: String): Int

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM folders WHERE chatId IS :chatId")
    suspend fun allFolders(chatId: Long?): List<FolderEntity>

    @Query("SELECT * FROM folders")
    suspend fun allFoldersAnyOwner(): List<FolderEntity>

    @Query("UPDATE folders SET chatId = :chatId WHERE id = :id")
    suspend fun setChatId(id: String, chatId: Long?)

    /**
     * Recursive total sizes rooted ONLY at [rootIds] — the folders actually
     * on screen (ported from the previous PC line, parity restore
     * 2026-12-10). Callers must not pass an empty [rootIds].
     */
    @Query(
        """WITH RECURSIVE folder_tree(rootId, id) AS (
               SELECT id, id FROM folders
                WHERE chatId IS :chatId AND trashedAt IS NULL AND id IN (:rootIds)
               UNION
               SELECT folder_tree.rootId, child.id FROM folders AS child
               JOIN folder_tree ON child.parentId = folder_tree.id
               WHERE child.trashedAt IS NULL
           )
           SELECT folder_tree.rootId AS folderId,
                  COALESCE(SUM(files.sizeBytes), 0) AS totalBytes
             FROM folder_tree
             LEFT JOIN files ON files.folderId = folder_tree.id
               AND files.trashedAt IS NULL AND files.chatId IS :chatId
            GROUP BY folder_tree.rootId"""
    )
    fun observeFolderTotalSizesForRoots(chatId: Long?, rootIds: List<String>): Flow<List<FolderTotalSize>>

    /** One-shot twin of [observeFolderTotalSizesForRoots] for coalesced decoration (2.1.15). */
    @Query(
        """WITH RECURSIVE folder_tree(rootId, id) AS (
               SELECT id, id FROM folders
                WHERE chatId IS :chatId AND trashedAt IS NULL AND id IN (:rootIds)
               UNION
               SELECT folder_tree.rootId, child.id FROM folders AS child
               JOIN folder_tree ON child.parentId = folder_tree.id
               WHERE child.trashedAt IS NULL
           )
           SELECT folder_tree.rootId AS folderId,
                  COALESCE(SUM(files.sizeBytes), 0) AS totalBytes
             FROM folder_tree
             LEFT JOIN files ON files.folderId = folder_tree.id
               AND files.trashedAt IS NULL AND files.chatId IS :chatId
            GROUP BY folder_tree.rootId"""
    )
    suspend fun folderTotalSizesForRootsOnce(chatId: Long?, rootIds: List<String>): List<FolderTotalSize>

    /** Every live folder's (id, parent, name) in one query, for path maps. */
    @Query(
        "SELECT id, parentId, name FROM folders " +
            "WHERE chatId IS :chatId AND trashedAt IS NULL"
    )
    fun observePathRows(chatId: Long?): Flow<List<FolderPathRow>>

    /** One-shot twin of [observePathRows] for coalesced decoration (2.1.15). */
    @Query(
        "SELECT id, parentId, name FROM folders " +
            "WHERE chatId IS :chatId AND trashedAt IS NULL"
    )
    suspend fun pathRowsOnce(chatId: Long?): List<FolderPathRow>

    /** vc263/2.1.16: whole folder structure of the active drive, for the
     * in-memory audio-folder tree (one read, no recursive CTE). */
    @Query(
        "SELECT * FROM folders " +
            "WHERE chatId IS :chatId AND trashedAt IS NULL"
    )
    fun observeAllInChat(chatId: Long?): Flow<List<FolderEntity>>
}
