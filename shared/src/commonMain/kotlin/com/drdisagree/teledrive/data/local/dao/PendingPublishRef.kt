package com.drdisagree.teledrive.data.local.dao

/**
 * Capped projection of a pending-publish row (vc253 parity): only the
 * columns the path-only quarantine compares against the last-published
 * baseline, never the full row (unbounded text columns included).
 */
data class PendingPublishRef(
    val id: String,
    val name: String,
    val folderId: String?,
    val preTrashFolderId: String?,
    val isHidden: Boolean,
    val isArchived: Boolean,
    val isFavorite: Boolean,
    val trashedAt: Long?,
    val chatId: Long?,
    val messageId: Long?,
    val partCount: Int,
    val remoteBase: String?,
    val addedAt: Long
)
