package com.drdisagree.teledrive.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "folders",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("parentId"),
        Index("name"),
        Index("chatId"),
        // Recursive hidden/archived/covering tree CTEs seed on these
        // flags and join on parentId (section CPU report §4).
        Index(value = ["chatId", "parentId", "trashedAt"]),
        Index(value = ["isHidden", "parentId"]),
        Index(value = ["isArchived", "parentId"]),
        Index(value = ["isFavorite", "parentId"]),
        Index(value = ["isAvailableOffline", "parentId"]),
        // Q2: index matches the children query + name sort exactly.
        Index(value = ["chatId", "parentId", "trashedAt", "isHidden", "isArchived", "name", "id"])
    ]
)
data class FolderEntity(
    @PrimaryKey val id: String,
    val chatId: Long?,
    val parentId: String?,
    val name: String,
    val isHidden: Boolean = false,
    val isArchived: Boolean = false,
    val isFavorite: Boolean = false,
    val isAvailableOffline: Boolean = false,
    val trashedAt: Long? = null,
    val preTrashParentId: String? = null,
    val pendingPublish: Boolean = false,
    val createdAt: Long,
    val modifiedAt: Long,
    val changedAt: Long = 0,
    val extra: String? = null
)
