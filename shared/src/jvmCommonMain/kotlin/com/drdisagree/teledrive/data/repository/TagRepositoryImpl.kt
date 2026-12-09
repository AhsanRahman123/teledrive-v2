package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.data.local.dao.ItemTagDao
import com.drdisagree.teledrive.data.local.entity.ItemTagEntity
import com.drdisagree.teledrive.data.local.entity.TagColourEntity
import com.drdisagree.teledrive.data.mapper.toDomain
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.TagColour
import com.drdisagree.teledrive.domain.model.TagItemKind
import com.drdisagree.teledrive.domain.model.TagItemRef
import com.drdisagree.teledrive.domain.repository.TagRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TagRepositoryImpl(
    private val itemTagDao: ItemTagDao
) : TagRepository {

    override fun observeTags(): Flow<Map<TagItemRef, TagColour>> =
        itemTagDao.observeAllTags().map { rows ->
            rows.mapNotNull { row ->
                val colour = TagColour.fromKey(row.colourKey) ?: return@mapNotNull null
                val kind = runCatching { TagItemKind.valueOf(row.kind) }
                    .getOrNull() ?: return@mapNotNull null
                TagItemRef(kind, row.itemId) to colour
            }.toMap()
        }

    override fun observeColourNames(): Flow<Map<TagColour, String>> =
        itemTagDao.observeColourNames().map { rows ->
            val renamed = rows.mapNotNull { row ->
                TagColour.fromKey(row.colourKey)?.let { it to row.name }
            }.toMap()
            TagColour.entries.associateWith { renamed[it] ?: it.defaultName }
        }

    override fun observeColourCounts(): Flow<Map<TagColour, Int>> =
        itemTagDao.observeColourCounts().map { rows ->
            rows.mapNotNull { row ->
                TagColour.fromKey(row.colourKey)?.let { it to row.count }
            }.toMap()
        }

    override fun observeFilesWithColour(colour: TagColour): Flow<List<DriveFile>> =
        itemTagDao.observeFilesWithColour(colour.key).map { rows -> rows.map { it.toDomain() } }

    override fun observeFoldersWithColour(colour: TagColour): Flow<List<DriveFolder>> =
        itemTagDao.observeFoldersWithColour(colour.key).map { rows -> rows.map { it.toDomain() } }

    override suspend fun setTag(kind: TagItemKind, itemId: String, colour: TagColour?) {
        if (colour == null) {
            itemTagDao.deleteTag(kind.name, itemId)
        } else {
            itemTagDao.upsertTag(
                ItemTagEntity(
                    kind = kind.name,
                    itemId = itemId,
                    colourKey = colour.key,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun renameColour(colour: TagColour, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        itemTagDao.upsertColourName(TagColourEntity(colourKey = colour.key, name = trimmed))
    }
}
