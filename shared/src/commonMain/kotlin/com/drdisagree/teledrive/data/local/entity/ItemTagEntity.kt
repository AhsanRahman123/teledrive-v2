package com.drdisagree.teledrive.data.local.entity

import androidx.room.Entity
import androidx.room.Index

/**
 * Legacy colour-tag row, kept for migration safety: colour tagging was
 * removed from the UI (2026-12-11) but the table stays so existing
 * databases open unchanged. The composite primary key was the
 * one-tag-per-item rule. [kind] is "FILE" or "FOLDER"; [colourKey]
 * names the colour the item wore.
 */
@Entity(
    tableName = "item_tags",
    primaryKeys = ["kind", "itemId"],
    indices = [Index("colourKey")]
)
data class ItemTagEntity(
    val kind: String,
    val itemId: String,
    val colourKey: String,
    val updatedAt: Long
)

/**
 * Legacy user-renamed colour name, kept with [ItemTagEntity] for
 * migration safety after colour tagging left the UI (2026-12-11).
 */
@Entity(tableName = "tag_colours")
data class TagColourEntity(
    @androidx.room.PrimaryKey val colourKey: String,
    val name: String
)
