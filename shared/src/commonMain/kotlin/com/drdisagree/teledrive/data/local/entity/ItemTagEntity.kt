package com.drdisagree.teledrive.data.local.entity

import androidx.room.Entity
import androidx.room.Index

/**
 * The one colour tag an item wears (spec §3.6). The composite primary
 * key IS the one-tag-per-item rule: a second tag for the same item
 * replaces the first, it can never sit beside it. [kind] is the
 * [com.drdisagree.teledrive.domain.model.TagItemKind] name ("FILE" or
 * "FOLDER"); [colourKey] is the
 * [com.drdisagree.teledrive.domain.model.TagColour] key. Tags live in
 * TeleDrive's own catalogue only — never in NTFS side-streams or any
 * foreign store.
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
 * The user-renamed name of a colour (spec §3.6: Red = "Urgent"). Only
 * colours the user has renamed have a row; the rest use the colour's
 * default name. Items never store the name, so a rename reaches every
 * tagged item at once.
 */
@Entity(tableName = "tag_colours")
data class TagColourEntity(
    @androidx.room.PrimaryKey val colourKey: String,
    val name: String
)
