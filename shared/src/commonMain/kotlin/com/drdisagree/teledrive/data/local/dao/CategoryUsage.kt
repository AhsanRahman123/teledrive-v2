package com.drdisagree.teledrive.data.local.dao

import com.drdisagree.teledrive.domain.model.FileCategory

data class CategoryUsage(
    val category: FileCategory,
    val fileCount: Int,
    val totalBytes: Long
)

/** Item 22 raw row: one channel (null = local-only), one kind, trash split. */
data class ChannelKindUsageRow(
    val chatId: Long?,
    val category: com.drdisagree.teledrive.domain.model.FileCategory,
    val fileCount: Int,
    val totalBytes: Long,
    val trashedCount: Int,
    val trashedBytes: Long
)
