package com.drdisagree.teledrive.domain.repository

import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.TagColour
import com.drdisagree.teledrive.domain.model.TagItemKind
import com.drdisagree.teledrive.domain.model.TagItemRef
import kotlinx.coroutines.flow.Flow

/**
 * Colour tags (spec §3.6, final form): one colour per item, colours
 * renameable, sidebar click gathers a colour's items across the whole
 * catalogue. Nothing else — no multi-tag, no management page, no
 * search syntax.
 */
interface TagRepository {

    /** Every tag in the catalogue, keyed by the item wearing it. */
    fun observeTags(): Flow<Map<TagItemRef, TagColour>>

    /** The display name of every colour (its rename, or its default). */
    fun observeColourNames(): Flow<Map<TagColour, String>>

    /** How many items wear each colour; colours with none are absent. */
    fun observeColourCounts(): Flow<Map<TagColour, Int>>

    fun observeFilesWithColour(colour: TagColour): Flow<List<DriveFile>>

    fun observeFoldersWithColour(colour: TagColour): Flow<List<DriveFolder>>

    /** Sets the item's one tag; a null [colour] removes it. */
    suspend fun setTag(kind: TagItemKind, itemId: String, colour: TagColour?)

    /** Renames a colour everywhere it appears. Blank names are ignored. */
    suspend fun renameColour(colour: TagColour, name: String)
}
