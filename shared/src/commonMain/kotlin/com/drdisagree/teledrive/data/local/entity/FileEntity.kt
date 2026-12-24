package com.drdisagree.teledrive.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory

@Entity(
    tableName = "files",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("folderId"),
        Index("name"),
        Index("category"),
        Index("backupState"),
        Index("trashedAt"),
        Index("remoteUniqueId"),
        Index(value = ["localPath"], unique = false),
        Index(value = ["contentHash"]),
        Index("pendingPublish"),
        // 2026-12-24 section CPU report §4: every section query filters
        // chatId + trashedAt and sorts; without these the scan-and-sort
        // ran over the whole library on every entry.
        Index(value = ["chatId", "trashedAt", "addedAt"]),
        Index(value = ["chatId", "trashedAt", "modifiedAt"]),
        Index(value = ["chatId", "category", "trashedAt", "addedAt"]),
        Index(value = ["chatId", "isFavorite", "trashedAt"]),
        Index(value = ["chatId", "isAvailableOffline", "trashedAt"]),
        Index(value = ["chatId", "isHidden", "trashedAt"]),
        Index(value = ["chatId", "isArchived", "trashedAt"]),
        Index(value = ["folderId", "trashedAt", "name"]),
        // 2.1.15 folder-open fix: covering index for the recursive
        // folder-totals CTE join + direct child counts
        // (chatId, folderId, trashedAt, sizeBytes) — index-only.
        Index(value = ["chatId", "folderId", "trashedAt", "sizeBytes"]),
        // Q2: one index per offered in-folder sort, matching the page
        // query exactly (chatId, folderId, trashedAt, isHidden,
        // isArchived, sort, id). The flags must be inside: without
        // them the planner prefers index_files_chatId_isArchived_*
        // plus a temp b-tree (CI FolderOpenPlanTest, run 51671261934).
        Index(value = ["chatId", "folderId", "trashedAt", "isHidden", "isArchived", "name", "id"]),
        Index(value = ["chatId", "folderId", "trashedAt", "isHidden", "isArchived", "modifiedAt", "id"]),
        Index(value = ["chatId", "folderId", "trashedAt", "isHidden", "isArchived", "addedAt", "id"]),
        Index(value = ["chatId", "folderId", "trashedAt", "isHidden", "isArchived", "sizeBytes", "id"])
    ]
)
data class FileEntity(
    @PrimaryKey val id: String,
    val folderId: String?,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val category: FileCategory,
    val localPath: String?,
    val contentHash: String?,
    val chatId: Long?,
    val messageId: Long?,
    val remoteFileId: String?,
    val remoteUniqueId: String?,
    val backupState: BackupState,
    val isHidden: Boolean = false,
    val isArchived: Boolean = false,
    val isFavorite: Boolean = false,
    val isAvailableOffline: Boolean = false,
    val isEncrypted: Boolean = false,
    val width: Int? = null,
    val height: Int? = null,
    val durationMs: Long? = null,
    val trashedAt: Long? = null,
    val preTrashFolderId: String? = null,
    val pendingPublish: Boolean = false,
    /**
     * PC-37: the row's Telegram copy is unrecoverable (its stored
     * message is gone or not editable, no channel message carries its
     * manifest, and no local copy exists to re-upload). The row is
     * kept — with its pending intent recorded by the repair ladder's
     * surfacing — but excluded from the publish retry cycle so drains
     * stop re-attempting a binding that can never succeed.
     */
    val remoteMissing: Boolean = false,
    val partCount: Int = 0,
    val iconFileId: String? = null,
    val createdAt: Long,
    val modifiedAt: Long,
    val addedAt: Long,
    val manifestExtra: String? = null,
    val remoteBase: String? = null,
    /**
     * Search ranking (spec §3.2): how often the user has opened this
     * file, and when most recently. Local-only usage data — it is never
     * published; the search surface ranks frequently opened items first
     * (a setting, and clearable, which resets both columns).
     */
    val openCount: Int = 0,
    val lastOpenedAt: Long = 0
)
