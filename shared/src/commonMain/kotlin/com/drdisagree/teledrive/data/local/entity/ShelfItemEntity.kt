package com.drdisagree.teledrive.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * The Shelf (spec §3.4): files collected from different folders so they
 * can be moved or copied together. A shelf row is only a reference to a
 * catalogue file — the file itself is never copied or moved by being
 * shelved, and a row whose file disappears is simply skipped (and
 * pruned on read).
 */
@Entity(tableName = "shelf_items")
data class ShelfItemEntity(
    @PrimaryKey val fileId: String,
    val addedAt: Long
)
